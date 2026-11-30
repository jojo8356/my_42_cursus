#!/usr/bin/env bash
# =============================================================================
# Run every in-repository test suite in a managed VirtualBox VM without host root.
# Host packages are never installed. The Debian guest and its test toolchains
# are created/updated by install_all.sh inside the VM.
# =============================================================================

set -Eeuo pipefail
umask 077

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)"
VM_NAME="${MY42_TEST_VM_NAME:-my42-cursus-tests-$(id -u)}"
VM_HOSTNAME="${MY42_TEST_VM_HOSTNAME:-${VM_NAME//[^A-Za-z0-9-]/-}}"
VM_DOMAIN="${MY42_TEST_VM_DOMAIN:-test}"
VM_FQDN="$VM_HOSTNAME.$VM_DOMAIN"
VM_USER="${MY42_TEST_VM_USER:-my42test}"
VM_RAM_MB="${MY42_TEST_VM_RAM_MB:-4096}"
VM_CPUS="${MY42_TEST_VM_CPUS:-2}"
VM_DISK_MB="${MY42_TEST_VM_DISK_MB:-81920}"
INSTALL_TIMEOUT="${MY42_TEST_VM_TIMEOUT_SECONDS:-5400}"
STATE_DIR="${MY42_TEST_VM_STATE_DIR:-${XDG_DATA_HOME:-$HOME/.local/share}/my_42_cursus/test-vm}"
CACHE_DIR="${XDG_CACHE_HOME:-$HOME/.cache}/my_42_cursus/debian-test-vm"
RESULTS_DIR="${XDG_STATE_HOME:-$HOME/.local/state}/my_42_cursus/virtualbox-tests"
VM_BASE="$STATE_DIR/vbox"
SSH_KEY="$STATE_DIR/ssh/id_ed25519"
GUEST_PASSWORD_FILE="$STATE_DIR/guest-password"
VM_UUID_FILE="$STATE_DIR/vm.uuid"
VM_READY_FILE="$STATE_DIR/vm.ready"
SSH_PORT_FILE="$STATE_DIR/ssh-port"
LOCK_DIR="$STATE_DIR/.run.lock"
REMOTE_ROOT="/home/$VM_USER/my_42_cursus"
REMOTE_VENV_STORE="/home/$VM_USER/.my42-test-venvs"
REMOTE_EXTERNAL_DIR="/home/$VM_USER/.my42-external-testers"
CALLER_DIR="$PWD"
EXTERNAL_STAGING_DIR=""
CODEXION_TESTER_STAGED=0
PISCINE_PYTHON_TESTER_STAGED=0

DRY_RUN=0
DESTROY=0
VBOX_BIN=""
ISO_PATH=""
TEMPLATE_PATH=""
RUN_DIR=""
RUN_LOG=""
HOST_PORT=""
VM_CREATED_THIS_RUN=0
VM_PROVISION_COMPLETE=0
KEEP_FAILED_VM=0
LOCK_HELD=0

log() {
	local message="[vbox-tests] $*"
	printf '%s\n' "$message"
	[[ -z "$RUN_LOG" ]] || printf '%s\n' "$message" >> "$RUN_LOG"
}

warn() {
	local message="[vbox-tests] WARN: $*"
	printf '%s\n' "$message" >&2
	[[ -z "$RUN_LOG" ]] || printf '%s\n' "$message" >> "$RUN_LOG"
}

die() {
	local message="[vbox-tests] ERROR: $*"
	printf '%s\n' "$message" >&2
	[[ -z "$RUN_LOG" ]] || printf '%s\n' "$message" >> "$RUN_LOG"
	exit 1
}

usage() {
	cat <<'USAGE'
Usage: ./scripts/run_tests_virtualbox.sh [--dry-run | --destroy]

Create or reuse a Debian VM in VirtualBox, install the repository's test
prerequisites inside that guest, copy the current checkout, and run the full
repository test orchestrator (including its VM-backed and Quarkus suites).
No apt packages are installed on the host.

Options:
  --dry-run  Show the plan without downloading an ISO or creating a VM
  --destroy  Shut down and remove this script's VM and its guest credentials
  -h, --help Show this help

The VM is retained (powered off) after each run so installed dependencies can
be reused. Remove it with --destroy. Debian ISO and run logs are kept separately.

Environment overrides:
  MY42_TEST_VM_ISO          Use a local Debian amd64 netinst ISO
  MY42_TEST_VM_NAME         Managed VM name (default: my42-cursus-tests-<uid>)
  MY42_TEST_VM_HOSTNAME     Guest Debian hostname label (default: VM name, sanitized)
  MY42_TEST_VM_DOMAIN       Guest DNS domain (default: test; VirtualBox needs an FQDN)
  MY42_TEST_VM_RAM_MB       Guest RAM in MiB (default: 4096)
  MY42_TEST_VM_CPUS         Guest vCPUs (default: 2)
  MY42_TEST_VM_DISK_MB      Dynamic guest disk size in MiB (default: 81920)
  MY42_TEST_VM_TIMEOUT_SECONDS  Unattended-install/SSH wait (default: 5400)
  MY42_TEST_VM_STATE_DIR    VM, SSH private key, and guest password directory
  MY42_TEST_VBOX_PRESEED_TEMPLATE  Override VirtualBox's Debian preseed template
  CODEXION_TESTER           Optional host path to the Codexion external checker
  PISCINE_PYTHON_TESTER     Optional host path to checker.py or its directory

External checker files are copied into the private guest VM. If either checker
is missing, --strict-skips makes the aggregate test run fail instead of silently
counting the omitted suite as success.
USAGE
}

while (($#)); do
	case "$1" in
		--dry-run) DRY_RUN=1 ;;
		--destroy) DESTROY=1 ;;
		-h|--help) usage; exit 0 ;;
		*) printf '[vbox-tests] ERROR: unknown option: %s\n' "$1" >&2; usage >&2; exit 2 ;;
	esac
	shift
done

if ((DRY_RUN && DESTROY)); then
	printf '[vbox-tests] ERROR: --dry-run and --destroy cannot be combined.\n' >&2
	exit 2
fi

if [[ ! "$VM_NAME" =~ ^[A-Za-z0-9][A-Za-z0-9._-]*$ ]]; then
	printf '[vbox-tests] ERROR: invalid VM name: %s\n' "$VM_NAME" >&2
	exit 2
fi
if [[ ! "$VM_HOSTNAME" =~ ^[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?$ ]]; then
	printf '[vbox-tests] ERROR: invalid Debian guest hostname label: %s\n' "$VM_HOSTNAME" >&2
	exit 2
fi
if [[ ! "$VM_DOMAIN" =~ ^[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?(\.[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*$ ]]; then
	printf '[vbox-tests] ERROR: invalid Debian guest DNS domain: %s\n' "$VM_DOMAIN" >&2
	exit 2
fi
if ((${#VM_FQDN} > 253)); then
	printf '[vbox-tests] ERROR: guest FQDN is longer than 253 characters: %s\n' "$VM_FQDN" >&2
	exit 2
fi
if [[ ! "$VM_USER" =~ ^[a-z_][a-z0-9_-]{0,31}$ ]]; then
	printf '[vbox-tests] ERROR: invalid guest username: %s\n' "$VM_USER" >&2
	exit 2
fi
for value_name in VM_RAM_MB VM_CPUS VM_DISK_MB INSTALL_TIMEOUT; do
	value="${!value_name}"
	if [[ ! "$value" =~ ^[1-9][0-9]*$ ]]; then
		printf '[vbox-tests] ERROR: %s must be a positive integer.\n' "$value_name" >&2
		exit 2
	fi
done

find_vboxmanage() {
	if [[ -n "${MY42_TEST_VBOXMANAGE:-}" ]]; then
		VBOX_BIN="$MY42_TEST_VBOXMANAGE"
	elif command -v VBoxManage >/dev/null 2>&1; then
		VBOX_BIN="$(command -v VBoxManage)"
	elif command -v vboxmanage >/dev/null 2>&1; then
		VBOX_BIN="$(command -v vboxmanage)"
	else
		return 1
	fi
	[[ -x "$VBOX_BIN" ]]
}

vm_uuid() {
	local info
	info="$("$VBOX_BIN" showvminfo "$VM_NAME" --machinereadable 2>/dev/null)" || return 0
	sed -n 's/^UUID="\([^"]*\)"$/\1/p' <<< "$info" | head -n 1
}

vm_state() {
	local info
	info="$("$VBOX_BIN" showvminfo "$VM_NAME" --machinereadable 2>/dev/null)" || return 0
	sed -n 's/^VMState="\([^"]*\)"$/\1/p' <<< "$info" | head -n 1
}

check_managed_vm() {
	local expected actual
	[[ -s "$VM_UUID_FILE" ]] || die "Virtual machine '$VM_NAME' exists but is not managed by this script; refusing to modify it."
	expected="$(<"$VM_UUID_FILE")"
	actual="$(vm_uuid)"
	[[ -n "$actual" && "$actual" == "$expected" ]] || die "The saved VM identity does not match '$VM_NAME'; inspect $STATE_DIR before continuing."
}

acquire_lock() {
	mkdir -p -- "$STATE_DIR"
	chmod 700 "$STATE_DIR"
	if ! mkdir -- "$LOCK_DIR" 2>/dev/null; then
		die "Another VirtualBox test run appears to be using $STATE_DIR (or a stale lock remains)."
	fi
	LOCK_HELD=1
}

release_lock() {
	if ((LOCK_HELD)); then
		rmdir -- "$LOCK_DIR" 2>/dev/null || true
		LOCK_HELD=0
	fi
}

port_is_free() {
	python3 - "$1" <<'PY'
import socket
import sys
sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
try:
    sock.bind(("127.0.0.1", int(sys.argv[1])))
except OSError:
    raise SystemExit(1)
finally:
    sock.close()
PY
}

choose_host_port() {
	python3 - <<'PY'
import socket
sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
sock.bind(("127.0.0.1", 0))
print(sock.getsockname()[1])
sock.close()
PY
}

ensure_vbox() {
	local version major
	find_vboxmanage || die 'VirtualBox (VBoxManage) is not installed or is not available to this user. No host packages were changed.'
	version="$("$VBOX_BIN" --version 2>/dev/null)" || die 'VBoxManage could not report its version.'
	version="${version%%r*}"
	major="${version%%.*}"
	[[ "$major" =~ ^[0-9]+$ ]] || die "Could not parse VBoxManage version: ${version:-unknown}."
	((major >= 7)) || die "VirtualBox 7 or newer is required for unattended Debian installation (found ${version})."
}

find_preseed_template() {
	local candidate resolved vbox_dir
	if [[ -n "${MY42_TEST_VBOX_PRESEED_TEMPLATE:-}" ]]; then
		[[ -r "$MY42_TEST_VBOX_PRESEED_TEMPLATE" ]] || die "Preseed template is unreadable: $MY42_TEST_VBOX_PRESEED_TEMPLATE"
		TEMPLATE_PATH="$MY42_TEST_VBOX_PRESEED_TEMPLATE"
		return 0
	fi
	resolved="$(readlink -f -- "$VBOX_BIN" 2>/dev/null || printf '%s' "$VBOX_BIN")"
	vbox_dir="$(dirname -- "$resolved")"
	for candidate in \
		/usr/share/virtualbox/UnattendedTemplates/debian_preseed.cfg \
		/usr/lib/virtualbox/UnattendedTemplates/debian_preseed.cfg \
		/opt/VirtualBox/UnattendedTemplates/debian_preseed.cfg \
		"$vbox_dir/UnattendedTemplates/debian_preseed.cfg" \
		"$vbox_dir/../share/virtualbox/UnattendedTemplates/debian_preseed.cfg"; do
		if [[ -r "$candidate" ]]; then
			TEMPLATE_PATH="$candidate"
			return 0
		fi
	done
	die 'VirtualBox is missing UnattendedTemplates/debian_preseed.cfg. Install a complete VirtualBox 7+ package or set MY42_TEST_VBOX_PRESEED_TEMPLATE.'
}

require_host_tools() {
	local tool
	for tool in python3 tar ssh ssh-keygen sha512sum; do
		command -v "$tool" >/dev/null 2>&1 || die "Required host tool '$tool' is missing. Install it before running the VM workflow; this script will not use host sudo/apt."
	done
	if ! command -v curl >/dev/null 2>&1 && ! command -v wget >/dev/null 2>&1; then
		die 'curl or wget is required to download the official Debian installer ISO.'
	fi
	[[ "$(uname -m)" == x86_64 || "$(uname -m)" == amd64 ]] || die 'The unattended Debian VM workflow currently requires an x86_64 VirtualBox host.'
}

make_ssh_key() {
	mkdir -p -- "$(dirname -- "$SSH_KEY")"
	chmod 700 "$(dirname -- "$SSH_KEY")"
	if [[ ! -s "$SSH_KEY" ]]; then
		[[ ! -e "$SSH_KEY.pub" ]] || die "Public key exists without its private key: $SSH_KEY.pub"
		ssh-keygen -q -t ed25519 -N '' -C 'my42-cursus-vbox-tests' -f "$SSH_KEY" \
			|| die 'Could not generate the dedicated SSH key for the test VM.'
	fi
	if [[ ! -s "$SSH_KEY.pub" ]]; then
		ssh-keygen -y -P '' -f "$SSH_KEY" > "$SSH_KEY.pub" \
			|| die "Could not derive the public key from $SSH_KEY."
	fi
	chmod 600 "$SSH_KEY"
	chmod 644 "$SSH_KEY.pub"
}

make_guest_password() {
	if [[ ! -s "$GUEST_PASSWORD_FILE" ]]; then
		python3 -c 'import secrets, sys; sys.stdout.write(secrets.token_urlsafe(32))' > "$GUEST_PASSWORD_FILE"
	fi
	chmod 600 "$GUEST_PASSWORD_FILE"
}

resolve_host_file() {
	local candidate="$1" parent
	[[ "$candidate" == /* ]] || candidate="$CALLER_DIR/$candidate"
	[[ -f "$candidate" && -r "$candidate" ]] || return 1
	parent="$(cd -- "$(dirname -- "$candidate")" && pwd -P)" || return 1
	printf '%s/%s\n' "$parent" "$(basename -- "$candidate")"
}

prepare_external_testers() {
	local candidate resolved
	if [[ -n "${CODEXION_TESTER:-}" || -n "${PISCINE_PYTHON_TESTER:-}" ]]; then
		EXTERNAL_STAGING_DIR="$RUN_DIR/external-testers"
		mkdir -m 700 -- "$EXTERNAL_STAGING_DIR"
	fi

	if [[ -n "${CODEXION_TESTER:-}" ]]; then
		if resolved="$(resolve_host_file "$CODEXION_TESTER")"; then
			mkdir -m 700 -- "$EXTERNAL_STAGING_DIR/codexion"
			cp -- "$resolved" "$EXTERNAL_STAGING_DIR/codexion/codexion_tester"
			chmod 600 "$EXTERNAL_STAGING_DIR/codexion/codexion_tester"
			CODEXION_TESTER_STAGED=1
			log 'Staged the configured Codexion external checker for the Debian guest.'
		else
			warn 'CODEXION_TESTER is not a readable file; Codexion external tests will be reported as skipped.'
		fi
	else
		warn 'CODEXION_TESTER is unset; Codexion external tests will be reported as skipped.'
	fi

	if [[ -n "${PISCINE_PYTHON_TESTER:-}" ]]; then
		candidate="$PISCINE_PYTHON_TESTER"
		[[ "$candidate" == /* ]] || candidate="$CALLER_DIR/$candidate"
		[[ ! -d "$candidate" ]] || candidate="$candidate/checker.py"
		if resolved="$(resolve_host_file "$candidate")"; then
			mkdir -m 700 -- "$EXTERNAL_STAGING_DIR/piscine_python"
			cp -- "$resolved" "$EXTERNAL_STAGING_DIR/piscine_python/checker.py"
			chmod 600 "$EXTERNAL_STAGING_DIR/piscine_python/checker.py"
			PISCINE_PYTHON_TESTER_STAGED=1
			log 'Staged the configured Piscine Python external checker for the Debian guest.'
		else
			warn 'PISCINE_PYTHON_TESTER is not a readable checker.py file or directory; Piscine Python external tests will be reported as skipped.'
		fi
	else
		warn 'PISCINE_PYTHON_TESTER is unset; Piscine Python external tests will be reported as skipped.'
	fi
}

download_file() {
	local url="$1" destination="$2"
	if command -v curl >/dev/null 2>&1; then
		curl --fail --location --retry 3 --retry-delay 2 --show-error --progress-bar \
			--output "$destination" "$url"
	else
		wget --tries=3 --output-document="$destination" "$url"
	fi
}

iso_checksum_for_name() {
	python3 - "$1" "$2" <<'PY'
import re
import sys
from pathlib import Path
wanted = sys.argv[2]
for line in Path(sys.argv[1]).read_text(encoding="ascii", errors="replace").splitlines():
    fields = line.split()
    if len(fields) < 2:
        continue
    name = fields[-1].lstrip("*")
    if name.startswith("./"):
        name = name[2:]
    if name == wanted and re.fullmatch(r"[0-9a-fA-F]{128}", fields[0]):
        print(fields[0].lower())
        raise SystemExit(0)
raise SystemExit(1)
PY
}

verify_iso() {
	local iso_file="$1" expected="$2" actual
	actual="$(sha512sum "$iso_file" | awk '{print $1}')"
	[[ "$actual" == "$expected" ]] || return 1
}

download_debian_iso() {
	local base_url sums_file iso_name expected iso_file partial
	if [[ -n "${MY42_TEST_VM_ISO:-}" ]]; then
		ISO_PATH="$(cd -- "$(dirname -- "$MY42_TEST_VM_ISO")" && pwd -P)/$(basename -- "$MY42_TEST_VM_ISO")"
		[[ -f "$ISO_PATH" ]] || die "Debian ISO not found: $ISO_PATH"
		log "Using caller-supplied Debian ISO: $ISO_PATH"
		return 0
	fi

	base_url="${MY42_TEST_DEBIAN_ISO_BASE:-https://cdimage.debian.org/debian-cd/current/amd64/iso-cd}"
	mkdir -p -- "$CACHE_DIR"
	chmod 700 "$CACHE_DIR"
	sums_file="$CACHE_DIR/SHA512SUMS"
	partial="$CACHE_DIR/.SHA512SUMS.$$"
	log 'Fetching Debian stable ISO checksums from the official Debian CD image mirror.'
	download_file "$base_url/SHA512SUMS" "$partial" || die 'Could not download Debian SHA512SUMS.'
	mv -f -- "$partial" "$sums_file"
	iso_name="$(python3 - "$sums_file" <<'PY'
import re
import sys
from pathlib import Path
for line in Path(sys.argv[1]).read_text(encoding="ascii", errors="replace").splitlines():
    fields = line.split()
    if len(fields) < 2:
        continue
    name = fields[-1].lstrip("*")
    if name.startswith("./"):
        name = name[2:]
    if re.fullmatch(r"debian-[^/\s]+-amd64-netinst\.iso", name):
        print(name)
        raise SystemExit(0)
raise SystemExit(1)
PY
)" || die 'The current Debian checksum list did not contain an amd64 netinst ISO.'
	expected="$(iso_checksum_for_name "$sums_file" "$iso_name")" || die "No SHA-512 checksum found for $iso_name."
	iso_file="$CACHE_DIR/$iso_name"
	if [[ -f "$iso_file" ]] && verify_iso "$iso_file" "$expected"; then
		log "Reusing verified Debian installer ISO: $iso_file"
		ISO_PATH="$iso_file"
		return 0
	fi
	[[ ! -e "$iso_file" ]] || rm -f -- "$iso_file"
	partial="$iso_file.part.$$"
	log "Downloading Debian netinst ISO: $iso_name"
	download_file "$base_url/$iso_name" "$partial" || { rm -f -- "$partial"; die 'Debian ISO download failed.'; }
	if ! verify_iso "$partial" "$expected"; then
		rm -f -- "$partial"
		die "SHA-512 verification failed for $iso_name; the incomplete download was removed."
	fi
	mv -f -- "$partial" "$iso_file"
	ISO_PATH="$iso_file"
	log "Debian ISO downloaded and verified: $ISO_PATH"
}

render_unattended_template() {
	local public_key="$1" output="$2"
	python3 - "$TEMPLATE_PATH" "$output" "$VM_USER" "$public_key" <<'PY'
import re
import shlex
import sys
from pathlib import Path

source = Path(sys.argv[1])
destination = Path(sys.argv[2])
user = sys.argv[3]
public_key = sys.argv[4].strip()
text = source.read_text(encoding="utf-8")
if not public_key.startswith(("ssh-ed25519 ", "ssh-rsa ", "ecdsa-sha2-")):
    raise SystemExit("The generated SSH public key has an unsupported format.")
if "\n" in public_key or "\r" in public_key:
    raise SystemExit("The SSH public key must be a single line.")

# Ensure SSH and sudo are selected after any conditional package list in the
# VirtualBox template, so the ordinary unattended install always gets both.
users_anchor = "# Users"
if users_anchor not in text:
    raise SystemExit("VirtualBox Debian preseed template has no user-section anchor.")
text = text.replace(
    users_anchor,
    "d-i pkgsel/include string openssh-server sudo\n\n" + users_anchor,
    1,
)

username_pattern = re.compile(r"(?m)^d-i\s+passwd/username\s+string\s+.*$")
if not username_pattern.search(text):
    raise SystemExit("VirtualBox Debian preseed template has no user-name setting.")
text, uid_count = re.subn(r"(?m)^d-i\s+passwd/user-uid\s+string\s+.*$", "d-i passwd/user-uid string 1000", text)
if not uid_count:
    text = username_pattern.sub("d-i passwd/user-uid string 1000\n\\g<0>", text, count=1)
text, group_count = re.subn(
    r"(?m)^d-i\s+passwd/user-default-groups\s+string\s+.*$",
    "d-i passwd/user-default-groups string sudo",
    text,
)
if not group_count:
    text = username_pattern.sub("d-i passwd/user-default-groups string sudo\n\\g<0>", text, count=1)

# Add a key-only SSH login and passwordless sudo for this isolated test guest.
# The password used by the installer remains random, local, and mode 0600.
lines = text.splitlines()
late_start = next(
    (index for index, line in enumerate(lines)
     if re.match(r"^\s*d-i\s+preseed/late_command\s+string\s+", line)),
    None,
)
if late_start is None:
    raise SystemExit("VirtualBox Debian preseed template has no late-command post-install hook.")
late_end = late_start
while lines[late_end].rstrip().endswith("\\"):
    if late_end + 1 >= len(lines):
        raise SystemExit("VirtualBox Debian preseed late-command ends with an incomplete continuation.")
    late_end += 1
late_command = "\n".join(lines[late_start:late_end + 1])
if "vboxpostinstall.sh" not in late_command:
    raise SystemExit("VirtualBox Debian preseed template has no post-install hook.")
key_q = shlex.quote(public_key)
user_home = f"/target/home/{user}"
commands = [
    f"mkdir -p {user_home}/.ssh /target/etc/ssh/sshd_config.d /target/etc/sudoers.d",
    f"printf '%s\\n' {key_q} > {user_home}/.ssh/authorized_keys",
    f"chown -R 1000:1000 {user_home}/.ssh",
    f"chmod 700 {user_home}/.ssh",
    f"chmod 600 {user_home}/.ssh/authorized_keys",
    f"printf '%s\\n' {shlex.quote(user + ' ALL=(ALL) NOPASSWD: ALL')} > /target/etc/sudoers.d/90-my42-cursus-test",
    "chmod 0440 /target/etc/sudoers.d/90-my42-cursus-test",
    "printf '%s\\n' 'PasswordAuthentication no' 'KbdInteractiveAuthentication no' 'PermitRootLogin no' > /target/etc/ssh/sshd_config.d/99-my42-cursus-test.conf",
]
lines[late_end] = lines[late_end].rstrip() + " && " + " && ".join(commands)
text = "\n".join(lines) + "\n"
destination.write_text(text, encoding="utf-8")
destination.chmod(0o600)
PY
}

run_vbox() {
	local rc
	set +e
	"$VBOX_BIN" "$@" 2>&1 | tee -a "$RUN_LOG"
	rc=${PIPESTATUS[0]}
	set -e
	return "$rc"
}

start_vm_or_explain() {
	local failure_message="$1"
	if run_vbox startvm "$VM_NAME" --type headless; then
		return 0
	fi
	if grep -Eqi 'VERR_VMX_IN_VMX_ROOT_MODE|VT-x is being used by another hypervisor|AMD-V is being used by another hypervisor' "$RUN_LOG"; then
		die 'VirtualBox cannot start because KVM or another hypervisor owns VT-x/AMD-V on this host. This rootless workflow will not change host kernel modules; stop the conflicting hypervisor and ask an administrator to unload the matching KVM module (kvm_intel or kvm_amd, then kvm), or use a host where VirtualBox can access hardware virtualization.'
	fi
	die "$failure_message"
}

set_vm_disk_first_boot_order() {
	[[ -f "$VM_READY_FILE" ]] || return 0
	[[ "$(vm_state)" != running ]] || return 0
	run_vbox modifyvm "$VM_NAME" --boot1 disk --boot2 none --boot3 none --boot4 none \
		|| warn 'Could not set the installed Debian disk as the VM first-boot device.'
}

run_vbox_unattended() {
	local rc
	set +e
	"$VBOX_BIN" "$@" 2>&1 \
		| sed -E 's/^([[:space:]]*(user[-_]?password|admin[-_]?password|password)[[:space:]]*=[[:space:]]*).*/\1[redacted]/I' \
		| tee -a "$RUN_LOG"
	rc=${PIPESTATUS[0]}
	set -e
	return "$rc"
}

select_password_file_flags() {
	local help_text
	help_text="$("$VBOX_BIN" unattended install --help 2>&1 || true)"
	if grep -q -- '--user-password-file' <<< "$help_text"; then
		UNATTENDED_PASSWORD_FLAGS=("--user-password-file=$GUEST_PASSWORD_FILE")
		if grep -q -- '--admin-password-file' <<< "$help_text"; then
			UNATTENDED_PASSWORD_FLAGS+=("--admin-password-file=$GUEST_PASSWORD_FILE")
		elif grep -q -- '--admin-password=' <<< "$help_text"; then
			# The password-file variant should be supported by current releases;
			# fail closed rather than putting a secret in argv if it is not.
			die 'VBoxManage advertises admin-password but not admin-password-file; refusing to expose the guest password in process arguments.'
		fi
	else
		grep -q -- '--password-file' <<< "$help_text" || die 'VBoxManage does not advertise a password-file option for unattended installs.'
		UNATTENDED_PASSWORD_FLAGS=("--password-file=$GUEST_PASSWORD_FILE")
	fi
}

create_vm() {
	local vm_dir public_key template_out uuid
	local -a unattended_args=()
	vm_dir="$VM_BASE/$VM_NAME"
	mkdir -p -- "$VM_BASE"
	public_key="$(<"$SSH_KEY.pub")"
	template_out="$RUN_DIR/debian_preseed.cfg"
	render_unattended_template "$public_key" "$template_out" || die 'Could not prepare the unattended Debian preseed template.'
	select_password_file_flags

	HOST_PORT="$(choose_host_port)" || die 'Could not allocate a localhost SSH forwarding port.'
	log "Creating managed VirtualBox VM '$VM_NAME' (Debian stable, ${VM_RAM_MB} MiB RAM, $VM_CPUS vCPU, ${VM_DISK_MB} MiB dynamic disk)."
	run_vbox createvm --name "$VM_NAME" --ostype Debian_64 --basefolder "$VM_BASE" --register \
		|| die 'VBoxManage could not create/register the test VM.'
	VM_CREATED_THIS_RUN=1
	uuid="$(vm_uuid)"
	[[ -n "$uuid" ]] || die 'VBoxManage created a VM but did not return its UUID.'
	printf '%s\n' "$uuid" > "$VM_UUID_FILE"
	printf '%s\n' "$HOST_PORT" > "$SSH_PORT_FILE"
	chmod 600 "$VM_UUID_FILE" "$SSH_PORT_FILE"

	run_vbox modifyvm "$VM_NAME" \
		--memory "$VM_RAM_MB" --cpus "$VM_CPUS" --ioapic on \
		--nic1 nat --cableconnected1 on \
		--natpf1 "ssh,tcp,127.0.0.1,$HOST_PORT,,22" \
		--boot1 dvd --boot2 disk --boot3 none --boot4 none \
		|| die 'Could not configure VM memory, CPU, boot order, or localhost-only SSH forwarding.'
	run_vbox createmedium disk --filename "$vm_dir/$VM_NAME.vdi" --size "$VM_DISK_MB" --format VDI \
		|| die 'Could not create the dynamic VirtualBox disk.'
	run_vbox storagectl "$VM_NAME" --name 'SATA Controller' --add sata --controller IntelAhci \
		|| die 'Could not add the VirtualBox SATA controller.'
	run_vbox storageattach "$VM_NAME" --storagectl 'SATA Controller' --port 0 --device 0 \
		--type hdd --medium "$vm_dir/$VM_NAME.vdi" || die 'Could not attach the VM disk.'
	run_vbox storagectl "$VM_NAME" --name 'IDE Controller' --add ide \
		|| die 'Could not add the VirtualBox optical controller.'
	run_vbox storageattach "$VM_NAME" --storagectl 'IDE Controller' --port 0 --device 0 \
		--type dvddrive --medium "$ISO_PATH" || die 'Could not attach the Debian installer ISO.'

	unattended_args=(
		unattended install "$VM_NAME"
		"--iso=$ISO_PATH"
		"--user=$VM_USER"
		"--full-user-name=42 repository test runner"
		"--hostname=$VM_FQDN"
		--locale=en_US
		--country=FR
		--time-zone=UTC
		"--script-template=$template_out"
		"--auxiliary-base-path=$vm_dir/unattended"
		--no-install-additions
		"${UNATTENDED_PASSWORD_FLAGS[@]}"
	)
	log 'Preparing the unattended Debian installation. The guest password is passed through a private file and is not printed.'
	run_vbox_unattended "${unattended_args[@]}" || die 'VBoxManage unattended install failed.'
	start_vm_or_explain 'Could not start the unattended Debian installation.'
}

ensure_port_forwarding() {
	local state
	HOST_PORT="$(<"$SSH_PORT_FILE")"
	[[ "$HOST_PORT" =~ ^[0-9]+$ ]] || die "Invalid SSH forwarding port in $SSH_PORT_FILE."
	state="$(vm_state)"
	if [[ "$state" == saved || "$state" == paused ]]; then
		"$VBOX_BIN" controlvm "$VM_NAME" poweroff >/dev/null 2>&1 || true
		state="$(vm_state)"
	fi
	if [[ "$state" != running ]] && ! port_is_free "$HOST_PORT"; then
		local old_port="$HOST_PORT"
		HOST_PORT="$(choose_host_port)" || die 'Could not allocate a replacement localhost SSH port.'
		run_vbox modifyvm "$VM_NAME" --natpf1 delete ssh \
			|| die 'Could not replace the stale SSH forwarding rule on the stopped VM.'
		run_vbox modifyvm "$VM_NAME" --natpf1 "ssh,tcp,127.0.0.1,$HOST_PORT,,22" \
			|| die 'Could not set a replacement localhost SSH forwarding rule.'
		printf '%s\n' "$HOST_PORT" > "$SSH_PORT_FILE"
		log "SSH port $old_port was busy; forwarding moved to localhost:$HOST_PORT."
	fi
}

start_vm_if_needed() {
	local state
	state="$(vm_state)"
	case "$state" in
		running)
			log "VM '$VM_NAME' is already running."
			;;
		poweroff|aborted|'')
			start_vm_or_explain "Could not start VM '$VM_NAME'."
			;;
		saved|paused)
			warn "VM was in state '$state'; powering it off before a clean boot."
			run_vbox controlvm "$VM_NAME" poweroff || true
			start_vm_or_explain "Could not restart VM '$VM_NAME'."
			;;
		*) die "Unsupported VirtualBox VM state '$state'." ;;
	esac
}

ssh_guest() {
	local options=()
	options+=( -T -i "$SSH_KEY" -p "$HOST_PORT" )
	options+=( -o BatchMode=yes -o PreferredAuthentications=publickey -o PasswordAuthentication=no )
	options+=( -o ConnectTimeout=10 -o ServerAliveInterval=30 -o ServerAliveCountMax=4 )
	options+=( -o StrictHostKeyChecking=accept-new -o "UserKnownHostsFile=$RUN_DIR/known_hosts" )
	ssh "${options[@]}" "$VM_USER@127.0.0.1" "$@"
}

wait_for_ssh() {
	local deadline=$((SECONDS + INSTALL_TIMEOUT)) next_notice=0
	log "Waiting for the Debian guest's key-only SSH service (timeout ${INSTALL_TIMEOUT}s)."
	while ((SECONDS < deadline)); do
		if ssh_guest 'sudo -n true' >/dev/null 2>&1; then
			log 'The Debian guest is reachable over the localhost-only SSH forward.'
			VM_PROVISION_COMPLETE=1
			printf '%s\n' "$(vm_uuid)" > "$VM_READY_FILE"
			chmod 600 "$VM_READY_FILE"
			return 0
		fi
		if ((SECONDS >= next_notice)); then
			log 'Debian installation is still running; waiting for first boot and SSH key setup.'
			next_notice=$((SECONDS + 60))
		fi
		sleep 5
	done
	KEEP_FAILED_VM=1
	die "Timed out waiting for Debian/SSH after ${INSTALL_TIMEOUT}s. The managed VM is retained for diagnosis; see $RUN_LOG."
}

preserve_guest_venvs() {
	if ! ssh_guest "bash -s -- '$REMOTE_ROOT' '$REMOTE_VENV_STORE'" <<'REMOTE_SCRIPT'
set -euo pipefail
root="$1"
store="$2"
mkdir -p -- "$store"
if [[ -d "$root" ]]; then
	while IFS= read -r -d '' venv; do
		relative="${venv#"$root"/}"
		saved="$store/$relative"
		mkdir -p -- "$(dirname -- "$saved")"
		[[ ! -e "$saved" ]] || rm -rf -- "$saved"
		mv -- "$venv" "$saved"
	done < <(find "$root" -type d \( -name .git -o -name node_modules -o -name target -o -name build -o -name dist \) -prune -o -type d -name .venv -prune -print0)
fi
REMOTE_SCRIPT
	then
		die 'Could not preserve the guest project virtual environments before refreshing the checkout.'
	fi
}

restore_guest_venvs() {
	if ! ssh_guest "bash -s -- '$REMOTE_ROOT' '$REMOTE_VENV_STORE'" <<'REMOTE_SCRIPT'
set -euo pipefail
root="$1"
store="$2"
if [[ -d "$store" ]]; then
	while IFS= read -r -d '' saved; do
		relative="${saved#"$store"/}"
		destination="$root/$relative"
		parent="$(dirname -- "$destination")"
		if [[ -d "$parent" ]]; then
			[[ ! -e "$destination" ]] || rm -rf -- "$destination"
			mv -- "$saved" "$destination"
		else
			rm -rf -- "$saved"
		fi
	done < <(find "$store" -type d -name .venv -prune -print0)
	find "$store" -mindepth 1 -depth -type d -empty -delete
fi
REMOTE_SCRIPT
	then
		die 'Could not restore the guest project virtual environments after refreshing the checkout.'
	fi
}

copy_repository() {
	log 'Copying the current working tree into the Debian guest (excluding local virtual environments and caches).'
	preserve_guest_venvs
	local -a pipeline_status=()
	set +e
	tar -C "$ROOT_DIR" \
		--exclude='./.git/config' --exclude='./.git/credentials' --exclude='./.git-credentials' \
		--exclude='./.venv' --exclude='*/.venv' --exclude='*/.venv/*' \
		--exclude='./venv' --exclude='*/venv' --exclude='*/venv/*' \
		--exclude='*/__pycache__' --exclude='*/.pytest_cache' --exclude='*/.mypy_cache' \
		--exclude='*/.ruff_cache' --exclude='*/.tox' --exclude='*/.nox' \
		--exclude='*/node_modules' --exclude='*/.next' --exclude='*/.cache' \
		--exclude='*/target' --exclude='*/build' --exclude='*/dist' \
		-cf - . \
		| ssh_guest "rm -rf -- '$REMOTE_ROOT' && mkdir -p -- '$REMOTE_ROOT' && tar -xf - -C '$REMOTE_ROOT'"
	pipeline_status=("${PIPESTATUS[@]}")
	set -e
	((${#pipeline_status[@]} == 2 && pipeline_status[0] == 0 && pipeline_status[1] == 0)) \
		|| die 'Could not copy the working tree to the Debian guest.'
	restore_guest_venvs
	copy_external_testers
}

copy_external_testers() {
	local -a pipeline_status=()
	ssh_guest "rm -rf -- '$REMOTE_EXTERNAL_DIR' && mkdir -m 700 -- '$REMOTE_EXTERNAL_DIR'" \
		|| die 'Could not prepare the private external-checker directory in the guest.'
	if ((CODEXION_TESTER_STAGED == 0 && PISCINE_PYTHON_TESTER_STAGED == 0)); then
		return 0
	fi
	log 'Copying configured external checker scripts into the private Debian guest.'
	set +e
	tar -C "$EXTERNAL_STAGING_DIR" -cf - . \
		| ssh_guest "tar -xf - -C '$REMOTE_EXTERNAL_DIR'"
	pipeline_status=("${PIPESTATUS[@]}")
	set -e
	((${#pipeline_status[@]} == 2 && pipeline_status[0] == 0 && pipeline_status[1] == 0)) \
		|| die 'Could not copy configured external checker scripts into the Debian guest.'
}

install_guest_dependencies() {
	log 'Installing the complete test toolchain inside Debian. This can take a while on the first run.'
	local command="cd '$REMOTE_ROOT' && PATH=\"\$HOME/.local/bin:\$PATH\" bash ./install_all.sh --yes --runtime docker --skip-vm"
	run_ssh_logged "$command" || die "Guest dependency installation failed; see $RUN_LOG."

	# Docker is needed by the repository's Quarkus tests. Make it reachable from
	# the ordinary SSH login, then open a fresh SSH connection to pick up groups.
	ssh_guest "sudo -n usermod -aG docker '$VM_USER'" \
		|| die 'Could not grant the guest test account access to the Docker group.'
	ssh_guest 'sudo -n systemctl enable --now docker || sudo -n service docker start' \
		|| die 'Could not start Docker inside the Debian guest.'
	local attempt
	for ((attempt = 0; attempt < 24; attempt++)); do
		if ssh_guest 'docker info >/dev/null 2>&1'; then
			log 'Docker daemon is reachable by the guest test account.'
			return 0
		fi
		sleep 5
	done
	die 'Docker is not reachable from the guest test account; Quarkus container-backed suites cannot run.'
}

run_ssh_logged() {
	local remote_command="$1" rc
	set +e
	ssh_guest "$remote_command" 2>&1 | tee -a "$RUN_LOG"
	rc=${PIPESTATUS[0]}
	set -e
	return "$rc"
}

run_all_suites() {
	local env_prefix=''
	if ((CODEXION_TESTER_STAGED)); then
		env_prefix+=" CODEXION_TESTER='$REMOTE_EXTERNAL_DIR/codexion/codexion_tester'"
	fi
	if ((PISCINE_PYTHON_TESTER_STAGED)); then
		env_prefix+=" PISCINE_PYTHON_TESTER='$REMOTE_EXTERNAL_DIR/piscine_python'"
	fi
	local command="cd '$REMOTE_ROOT' && PATH=\"\$HOME/.local/bin:\$PATH\"${env_prefix} bash ./run_all_test.sh --with-vm --with-quarkus --with-external --strict-skips --rerun-all"
	log 'Running all repository suites, including Born2BeRoot VM tests, Quarkus modules, and configured external checkers.'
	log 'Strict skip handling is enabled: any omitted suite or missing prerequisite makes the aggregate run fail.'
	run_ssh_logged "$command"
}

fetch_suite_logs() {
	local remote_logs remote_base
	local -a pipeline_status=()
	remote_logs="$(sed -n 's/^Journaux complets: //p' "$RUN_LOG" | tail -n 1)"
	[[ -n "$remote_logs" ]] || {
		warn 'The aggregate test runner did not report its guest log directory; the VM run log is still available on the host.'
		return 0
	}
	[[ "$remote_logs" =~ ^/tmp/run_all_test\.[A-Za-z0-9]+/logs$ ]] || {
		warn "Ignoring unexpected guest log path: $remote_logs"
		return 0
	}
	remote_base="${remote_logs%/logs}"
	mkdir -p -- "$RUN_DIR/suite-logs"
	log 'Downloading per-suite logs from the guest before shutting the VM down.'
	set +e
	ssh_guest "tar -C '$remote_base' -cf - logs" \
		| tar -C "$RUN_DIR/suite-logs" -xf -
	pipeline_status=("${PIPESTATUS[@]}")
	set -e
	if ((${#pipeline_status[@]} != 2 || pipeline_status[0] != 0 || pipeline_status[1] != 0)); then
		warn 'Could not download all per-suite logs; consult the persistent VM or the host run log.'
		return 0
	fi
	if tar -C "$RUN_DIR/suite-logs" -czf "$RUN_DIR/suite-logs.tar.gz" logs; then
		rm -rf -- "$RUN_DIR/suite-logs/logs"
		log "Per-suite logs saved to $RUN_DIR/suite-logs.tar.gz"
		if ssh_guest "rm -rf -- '$remote_base'"; then
			log 'Removed the copied per-suite logs from the guest to reclaim VM disk space.'
		else
			warn 'Could not remove the copied per-suite logs from the guest.'
		fi
	else
		warn 'Could not compress downloaded per-suite logs.'
	fi
}

shutdown_vm() {
	local state attempt
	[[ -n "$VBOX_BIN" ]] || return 0
	state="$(vm_state)"
	if [[ "$state" != running ]]; then
		set_vm_disk_first_boot_order
		return 0
	fi
	log "Shutting down VM '$VM_NAME' (the VM disk and installed dependencies are retained)."
	ssh_guest 'sudo -n systemctl poweroff' >/dev/null 2>&1 || true
	for ((attempt = 0; attempt < 30; attempt++)); do
		state="$(vm_state)"
		if [[ "$state" != running ]]; then
			set_vm_disk_first_boot_order
			return 0
		fi
		sleep 2
	done
	"$VBOX_BIN" controlvm "$VM_NAME" acpipowerbutton >/dev/null 2>&1 || true
	for ((attempt = 0; attempt < 15; attempt++)); do
		state="$(vm_state)"
		if [[ "$state" != running ]]; then
			set_vm_disk_first_boot_order
			return 0
		fi
		sleep 2
	done
	warn "The VM remains running; shut it down in VirtualBox when convenient."
}

cleanup() {
	local exit_code=$?
	trap - EXIT
	if ((VM_CREATED_THIS_RUN && ! VM_PROVISION_COMPLETE && ! KEEP_FAILED_VM)); then
		# Remove an incomplete first-boot VM after setup errors, but never remove
		# a VM explicitly retained for diagnosis after an SSH timeout.
		if [[ -n "$VBOX_BIN" ]]; then
			"$VBOX_BIN" controlvm "$VM_NAME" poweroff >/dev/null 2>&1 || true
			if "$VBOX_BIN" unregistervm "$VM_NAME" --delete >/dev/null 2>&1; then
				rm -f -- "$VM_UUID_FILE" "$VM_READY_FILE" "$SSH_PORT_FILE" "$GUEST_PASSWORD_FILE"
				log "Removed incomplete VM '$VM_NAME' after the setup failure; the verified Debian ISO and run logs were retained."
			else
				warn "Could not unregister incomplete VM '$VM_NAME'; ownership metadata and guest credentials were kept under $STATE_DIR so --destroy can retry."
			fi
		else
			warn "Could not clean up incomplete VM '$VM_NAME' because VBoxManage is unavailable; inspect $STATE_DIR."
		fi
	elif ((VM_CREATED_THIS_RUN && KEEP_FAILED_VM)); then
		"$VBOX_BIN" controlvm "$VM_NAME" poweroff >/dev/null 2>&1 || true
		warn "Keeping the incomplete managed VM '$VM_NAME' for diagnosis; rerun this script to resume it or use --destroy to remove it."
	fi
	if ((VM_PROVISION_COMPLETE)); then
		shutdown_vm || true
	fi
	release_lock
	exit "$exit_code"
}

remove_managed_vm() {
	local state
	[[ -d "$STATE_DIR" && -s "$VM_UUID_FILE" ]] || die "No managed test VM was found under $STATE_DIR."
	check_managed_vm
	state="$(vm_state)"
	if [[ "$state" == running || "$state" == paused || "$state" == saved ]]; then
		log "Stopping managed VM '$VM_NAME' before removal."
		"$VBOX_BIN" controlvm "$VM_NAME" poweroff >/dev/null 2>&1 || true
	fi
	"$VBOX_BIN" unregistervm "$VM_NAME" --delete || die "Could not unregister/delete VM '$VM_NAME'."
	release_lock
	rm -f -- "$SSH_KEY" "$SSH_KEY.pub" "$GUEST_PASSWORD_FILE" \
		"$VM_UUID_FILE" "$VM_READY_FILE" "$SSH_PORT_FILE"
	rmdir -- "$(dirname -- "$SSH_KEY")" 2>/dev/null || true
	rmdir -- "$VM_BASE" 2>/dev/null || true
	if ! rmdir -- "$STATE_DIR" 2>/dev/null; then
		warn "Left $STATE_DIR in place because it contains additional files or other managed VMs."
	fi
	log 'Managed VM and its guest credentials were removed. Debian ISO cache and run logs were kept.'
}

print_dry_run() {
	cat <<PLAN
[vbox-tests] Dry-run plan:
  Host:              no apt/sudo/package installation
  VirtualBox:        Debian unattended guest (VirtualBox 7+ on x86_64)
  VM name:           $VM_NAME
  Guest hostname:    $VM_FQDN
  VM storage:        $STATE_DIR
  Guest account:     $VM_USER (dedicated ed25519 SSH key, key-only SSH)
  Guest resources:   ${VM_RAM_MB} MiB RAM, $VM_CPUS vCPU, ${VM_DISK_MB} MiB dynamic disk
  Guest setup:       install_all.sh --yes --runtime docker --skip-vm
  Test command:      run_all_test.sh --with-vm --with-quarkus --with-external --strict-skips --rerun-all
  External checks:   CODEXION_TESTER and PISCINE_PYTHON_TESTER (optional host paths copied into guest)
  Debian ISO cache:  $CACHE_DIR
  Results/logs:      $RESULTS_DIR
PLAN
}

main() {
	if ((DRY_RUN)); then
		print_dry_run
		return 0
	fi
	ensure_vbox
	if ((DESTROY)); then
		acquire_lock
		remove_managed_vm
		return 0
	fi
	require_host_tools
	acquire_lock
	mkdir -p -- "$RESULTS_DIR"
	RUN_DIR="$RESULTS_DIR/$(date -u +%Y%m%dT%H%M%SZ)-$$"
	mkdir -m 700 -- "$RUN_DIR"
	RUN_LOG="$RUN_DIR/run.log"
	: > "$RUN_LOG"
	chmod 600 "$RUN_LOG"

	prepare_external_testers
	make_ssh_key
	if [[ -f "$GUEST_PASSWORD_FILE" ]]; then chmod 600 "$GUEST_PASSWORD_FILE"; fi

	if [[ -f "$VM_UUID_FILE" ]]; then
		check_managed_vm
		[[ -s "$GUEST_PASSWORD_FILE" ]] || die "Guest password file is missing: $GUEST_PASSWORD_FILE"
		[[ -s "$SSH_KEY" && -s "$SSH_KEY.pub" ]] || die "Managed SSH key is missing: $SSH_KEY"
		if [[ ! -f "$VM_READY_FILE" ]]; then
			warn 'Resuming a previously interrupted unattended Debian installation.'
			VM_CREATED_THIS_RUN=1
		else
			VM_PROVISION_COMPLETE=1
			log "Reusing managed Debian VM '$VM_NAME'."
		fi
		[[ -s "$SSH_PORT_FILE" ]] || die "SSH forwarding port is missing: $SSH_PORT_FILE"
	else
		if "$VBOX_BIN" showvminfo "$VM_NAME" >/dev/null 2>&1; then
			die "A VirtualBox VM named '$VM_NAME' exists but has no ownership marker in $STATE_DIR; refusing to touch it. Set MY42_TEST_VM_NAME to another name."
		fi
		find_preseed_template
		make_guest_password
		download_debian_iso
		create_vm
	fi

	ensure_port_forwarding
	set_vm_disk_first_boot_order
	start_vm_if_needed
	wait_for_ssh

	copy_repository
	install_guest_dependencies

	local test_rc=0
	if run_all_suites; then
		test_rc=0
	else
		test_rc=$?
	fi
	fetch_suite_logs
	if ((test_rc == 0)); then
		log 'Aggregate test runner completed with exit code 0.'
	else
		warn "Aggregate test runner returned exit code $test_rc."
	fi
	log "Host-side run log: $RUN_LOG"
	log "Managed VM: $VM_NAME (powered off after this run; remove with ./scripts/run_tests_virtualbox.sh --destroy)."
	return "$test_rc"
}

trap cleanup EXIT
main "$@"
