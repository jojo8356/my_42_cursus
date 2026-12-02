#!/usr/bin/env bash
# =============================================================================
# Run every in-repository test suite in a managed Debian VM without host root.
# Host packages are never installed. The Debian guest and its test toolchains
# are created/updated by install_all.sh inside the VM.
# =============================================================================

set -Eeuo pipefail
umask 077

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)"
VM_BACKEND="${MY42_TEST_VM_BACKEND:-virtualbox}"
case "$VM_BACKEND" in
	virtualbox|qemu) ;;
	*) printf '[vm-tests] ERROR: MY42_TEST_VM_BACKEND must be virtualbox or qemu (got %s).\n' "$VM_BACKEND" >&2; exit 2 ;;
esac
VM_NAME="${MY42_TEST_VM_NAME:-my42-cursus-tests-$(id -u)}"
VM_HOSTNAME="${MY42_TEST_VM_HOSTNAME:-${VM_NAME//[^A-Za-z0-9-]/-}}"
VM_DOMAIN="${MY42_TEST_VM_DOMAIN:-test}"
VM_FQDN="$VM_HOSTNAME.$VM_DOMAIN"
VM_USER="${MY42_TEST_VM_USER:-my42test}"
VM_RAM_MB="${MY42_TEST_VM_RAM_MB:-4096}"
VM_CPUS="${MY42_TEST_VM_CPUS:-2}"
VM_DISK_MB="${MY42_TEST_VM_DISK_MB:-81920}"
INSTALL_TIMEOUT="${MY42_TEST_VM_TIMEOUT_SECONDS:-5400}"
VM_STATE_ROOT="${MY42_TEST_VM_STATE_DIR:-${XDG_DATA_HOME:-$HOME/.local/share}/my_42_cursus/test-vm}"
[[ "$VM_STATE_ROOT" == /* ]] || VM_STATE_ROOT="$PWD/$VM_STATE_ROOT"
if [[ "$VM_BACKEND" == qemu ]]; then
	STATE_DIR="$VM_STATE_ROOT/qemu"
	VM_BASE="$STATE_DIR/vm"
	RESULTS_DIR="${XDG_STATE_HOME:-$HOME/.local/state}/my_42_cursus/qemu-tests"
	LOG_TAG='qemu-tests'
else
	STATE_DIR="$VM_STATE_ROOT"
	VM_BASE="$STATE_DIR/vbox"
	RESULTS_DIR="${XDG_STATE_HOME:-$HOME/.local/state}/my_42_cursus/virtualbox-tests"
	LOG_TAG='vbox-tests'
fi
HOST_CACHE_HOME="${XDG_CACHE_HOME:-${HOME:-/tmp}/.cache}"
[[ "$HOST_CACHE_HOME" == /* ]] || HOST_CACHE_HOME="$PWD/$HOST_CACHE_HOME"
# Share the exact cache used by run_all_test.sh on the host. The VM-specific
# directory remains for ISO files and as a read-only migration fallback.
HOST_PROJECT_CACHE_DIR="$HOST_CACHE_HOME/my_42_cursus"
CACHE_DIR="$HOST_PROJECT_CACHE_DIR/debian-test-vm"
HOST_RUN_CACHE_FILE="$HOST_PROJECT_CACHE_DIR/run_all_test.json"
LEGACY_HOST_RUN_CACHE_FILE="$CACHE_DIR/run_all_test.json"
REMOTE_CACHE_HOME="/home/$VM_USER/.cache"
REMOTE_RUN_CACHE_DIR="$REMOTE_CACHE_HOME/my_42_cursus"
REMOTE_RUN_CACHE_FILE="$REMOTE_RUN_CACHE_DIR/run_all_test.json"
RERUN_ALL="${MY42_TEST_VM_RERUN_ALL:-0}"
SSH_KEY="$STATE_DIR/ssh/id_ed25519"
GUEST_PASSWORD_FILE="$STATE_DIR/guest-password"
VM_UUID_FILE="$STATE_DIR/vm.uuid"
VM_READY_FILE="$STATE_DIR/vm.ready"
SSH_PORT_FILE="$STATE_DIR/ssh-port"
VM_STORAGE_DIR="$VM_BASE/$VM_NAME"
QEMU_DISK="$VM_STORAGE_DIR/$VM_NAME.qcow2"
QEMU_PID_FILE="$VM_STORAGE_DIR/$VM_NAME.pid"
QEMU_SERIAL_LOG="$VM_STORAGE_DIR/serial.log"
QEMU_INSTALLER_DIR="$VM_STORAGE_DIR/installer"
QEMU_INSTALLING_FILE="$STATE_DIR/vm.installing"
QEMU_INSTALL_DONE_FILE="$STATE_DIR/vm.install.done"
QEMU_KERNEL_PATH=""
QEMU_INITRD_PATH=""
QMP_SOCKET=""
LOCK_DIR="$VM_STATE_ROOT/.run.lock"
REMOTE_ROOT="/home/$VM_USER/my_42_cursus"
REMOTE_VENV_STORE="/home/$VM_USER/.my42-test-venvs"
REMOTE_EXTERNAL_DIR="/home/$VM_USER/.my42-external-testers"
CODEXION_TESTER="${CODEXION_TESTER:-}"
CODEXION_TESTER_CONFIG_FILE="${XDG_CONFIG_HOME:-${HOME:-$ROOT_DIR}/.config}/my_42_cursus/codexion_tester"
CODEXION_TESTER_DATA_HOME="${XDG_DATA_HOME:-${HOME:-$ROOT_DIR}/.local/share}"
CODEXION_TESTER_DEFAULT="$CODEXION_TESTER_DATA_HOME/my_42_cursus/testers/Testeur-Codexion/run_all_tests.sh"
if [[ -z "$CODEXION_TESTER" && -r "$CODEXION_TESTER_CONFIG_FILE" ]]; then
	IFS= read -r CODEXION_TESTER < "$CODEXION_TESTER_CONFIG_FILE" || CODEXION_TESTER=''
fi
if [[ -z "$CODEXION_TESTER" && -r "$CODEXION_TESTER_DEFAULT" ]]; then
	CODEXION_TESTER="$CODEXION_TESTER_DEFAULT"
fi
CALLER_DIR="$PWD"
EXTERNAL_STAGING_DIR=""
CODEXION_TESTER_STAGED=0
PISCINE_PYTHON_TESTER_STAGED=0

DRY_RUN=0
DESTROY=0
VBOX_BIN=""
QEMU_BIN=""
QEMU_IMG_BIN=""
ISO_PATH=""
TEMPLATE_PATH=""
RUN_DIR=""
RUN_LOG=""
HOST_PORT=""
VM_CREATED_THIS_RUN=0
VM_PROVISION_COMPLETE=0
KEEP_FAILED_VM=0
LOCK_HELD=0
HOST_CACHE_RESTORED=0
HOST_CACHE_SOURCE_FILE=''
CACHE_SYNC_ATTEMPTED=0
GUEST_SSH_READY=0
# Sticky safety flags: cleanup must not touch a VM after a lock/unknown-state result.
VBOX_SESSION_LOCKED=0
VBOX_SESSION_BLOCKED=0
VBOX_VM_STARTED_THIS_RUN=0
VBOX_LAST_OUTPUT=''

log() {
	local message="[$LOG_TAG] $*"
	printf '%s\n' "$message"
	[[ -z "$RUN_LOG" ]] || printf '%s\n' "$message" >> "$RUN_LOG"
}

warn() {
	local message="[$LOG_TAG] WARN: $*"
	printf '%s\n' "$message" >&2
	[[ -z "$RUN_LOG" ]] || printf '%s\n' "$message" >> "$RUN_LOG"
}

die() {
	local message="[$LOG_TAG] ERROR: $*"
	printf '%s\n' "$message" >&2
	[[ -z "$RUN_LOG" ]] || printf '%s\n' "$message" >> "$RUN_LOG"
	exit 1
}

usage() {
	cat <<'USAGE'
Usage: ./scripts/run_tests_virtualbox.sh [--dry-run | --destroy]

Create or reuse a Debian VM, install the repository's test prerequisites
inside that guest, copy the current checkout, and run the full repository test
orchestrator (including its VM-backed and Quarkus suites). No apt packages are
installed on the host.

Backends:
  virtualbox  VirtualBox 7+ (default)
  qemu        QEMU/KVM (opt in with MY42_TEST_VM_BACKEND=qemu; requires
              qemu-system-x86_64, qemu-img, and read/write access to /dev/kvm)

Options:
  --dry-run  Show the plan without downloading an ISO or creating a VM
  --destroy  Shut down and remove this script's VM and its guest credentials
  -h, --help Show this help

The VM is retained (powered off) after each run so installed dependencies can
be reused. Remove it with --destroy. Debian ISO and run logs are kept separately.
All per-suite logs are downloaded to the host under the run's results directory
as suite-logs.tar.gz; the temporary guest run directory is removed after a
successful copy. Successful suite results are mirrored to the host cache and
restored as soon as SSH is available on the next run. Set MY42_TEST_VM_RERUN_ALL=1
to ignore that cache and force every suite to run again.

Environment overrides:
  MY42_TEST_VM_BACKEND      virtualbox (default) or qemu (QEMU/KVM backend)
  MY42_TEST_VM_ISO          Use a local Debian amd64 netinst ISO
  MY42_TEST_VM_NAME         Managed VM name (default: my42-cursus-tests-<uid>)
  MY42_TEST_VM_HOSTNAME     Guest Debian hostname label (default: VM name, sanitized)
  MY42_TEST_VM_DOMAIN       Guest DNS domain (default: test; used to form the guest FQDN)
  MY42_TEST_VM_RAM_MB       Guest RAM in MiB (default: 4096)
  MY42_TEST_VM_CPUS         Guest vCPUs (default: 2)
  MY42_TEST_VM_DISK_MB      Dynamic guest disk size in MiB (default: 81920)
  MY42_TEST_VM_TIMEOUT_SECONDS  Unattended-install/SSH wait (default: 5400)
  MY42_TEST_VM_RERUN_ALL    Set to 1 to force all suites, ignoring cached successes
  INSTALL_ALL_REFRESH_PYTHON Set to 1 to force Python dependency refresh in the guest
  MY42_TEST_VM_STATE_DIR    VM state root; QEMU data is isolated in its qemu/ subdirectory
  XDG_CACHE_HOME            Host cache root; suite JSON is shared at my_42_cursus/run_all_test.json
                            (Debian ISO files remain under my_42_cursus/debian-test-vm/)
  MY42_TEST_QEMU_BIN        Override the QEMU system-emulator executable
  MY42_TEST_QEMU_IMG        Override the qemu-img executable
  MY42_TEST_VBOX_PRESEED_TEMPLATE  Override VirtualBox's Debian preseed template
  CODEXION_TESTER           Optional host path; otherwise reads install_all.sh config
  PISCINE_PYTHON_TESTER     Optional checker.py or directory override (bundled copy is the default)

The Piscine Python reference checker is bundled in the checkout. Configured
external checker files are copied into the private guest VM. With --strict-skips,
a missing Codexion checker makes the aggregate run fail instead of being counted
as a success.
USAGE
}

while (($#)); do
	case "$1" in
		--dry-run) DRY_RUN=1 ;;
		--destroy) DESTROY=1 ;;
		-h|--help) usage; exit 0 ;;
		*) printf '[%s] ERROR: unknown option: %s\n' "$LOG_TAG" "$1" >&2; usage >&2; exit 2 ;;
	esac
	shift
done

if ((DRY_RUN && DESTROY)); then
	printf '[%s] ERROR: --dry-run and --destroy cannot be combined.\n' "$LOG_TAG" >&2
	exit 2
fi
case "$RERUN_ALL" in
	0|1) ;;
	*) printf '[%s] ERROR: MY42_TEST_VM_RERUN_ALL must be 0 or 1.\n' "$LOG_TAG" >&2; exit 2 ;;
esac
case "${INSTALL_ALL_REFRESH_PYTHON:-0}" in
	0|1) ;;
	*) printf '[%s] ERROR: INSTALL_ALL_REFRESH_PYTHON must be 0 or 1.\n' "$LOG_TAG" >&2; exit 2 ;;
esac

if [[ ! "$VM_NAME" =~ ^[A-Za-z0-9][A-Za-z0-9._-]*$ ]]; then
	printf '[%s] ERROR: invalid VM name: %s\n' "$LOG_TAG" "$VM_NAME" >&2
	exit 2
fi
if [[ ! "$VM_HOSTNAME" =~ ^[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?$ ]]; then
	printf '[%s] ERROR: invalid Debian guest hostname label: %s\n' "$LOG_TAG" "$VM_HOSTNAME" >&2
	exit 2
fi
if [[ ! "$VM_DOMAIN" =~ ^[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?(\.[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*$ ]]; then
	printf '[%s] ERROR: invalid Debian guest DNS domain: %s\n' "$LOG_TAG" "$VM_DOMAIN" >&2
	exit 2
fi
if ((${#VM_FQDN} > 253)); then
	printf '[%s] ERROR: guest FQDN is longer than 253 characters: %s\n' "$LOG_TAG" "$VM_FQDN" >&2
	exit 2
fi
if [[ ! "$VM_USER" =~ ^[a-z_][a-z0-9_-]{0,31}$ ]]; then
	printf '[%s] ERROR: invalid guest username: %s\n' "$LOG_TAG" "$VM_USER" >&2
	exit 2
fi
for value_name in VM_RAM_MB VM_CPUS VM_DISK_MB INSTALL_TIMEOUT; do
	value="${!value_name}"
	if [[ ! "$value" =~ ^[1-9][0-9]*$ ]]; then
		printf '[%s] ERROR: %s must be a positive integer.\n' "$LOG_TAG" "$value_name" >&2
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
	if [[ "$VM_BACKEND" == qemu ]]; then
		[[ -s "$VM_UUID_FILE" ]] && cat -- "$VM_UUID_FILE"
		return 0
	fi
	info="$("$VBOX_BIN" showvminfo "$VM_NAME" --machinereadable 2>/dev/null)" || return 0
	sed -n 's/^UUID="\([^"]*\)"$/\1/p' <<< "$info" | head -n 1
}

vm_state() {
	local info state
	if [[ "$VM_BACKEND" == qemu ]]; then
		qemu_vm_state
		return
	fi
	if ! info="$("$VBOX_BIN" showvminfo "$VM_NAME" --machinereadable 2>/dev/null)"; then
		printf 'unknown\n'
		return 0
	fi
	state="$(sed -n 's/^VMState="\([^"]*\)"$/\1/p' <<< "$info" | head -n 1)"
	printf '%s\n' "${state:-unknown}"
}

check_managed_vm() {
	local expected actual state
	[[ -s "$VM_UUID_FILE" ]] || die "Virtual machine '$VM_NAME' exists but is not managed by this script; refusing to modify it."
	expected="$(<"$VM_UUID_FILE")"
	actual="$(vm_uuid)"
	if [[ -z "$actual" ]]; then
		if [[ "$VM_BACKEND" == virtualbox ]]; then
			die "VBoxManage could not read the identity of VM '$VM_NAME'. It may be locked by another session or in transition; wait for that session and rerun. Refusing to modify the VM."
		fi
		die "Could not read the identity of managed VM '$VM_NAME'; inspect $STATE_DIR before continuing."
	fi
	[[ "$actual" == "$expected" ]] || die "The saved VM identity does not match '$VM_NAME'; inspect $STATE_DIR before continuing."
	if [[ "$VM_BACKEND" == qemu ]]; then
		[[ "$expected" =~ ^[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}$ ]] || die "Invalid QEMU VM identity marker in $VM_UUID_FILE."
		if ((!DESTROY)); then
			[[ -d "$VM_STORAGE_DIR" && ! -L "$VM_STORAGE_DIR" ]] || die "Managed QEMU storage directory is missing or unsafe: $VM_STORAGE_DIR"
			[[ -f "$QEMU_DISK" && ! -L "$QEMU_DISK" && -s "$QEMU_DISK" ]] \
				|| die "Managed QEMU disk is missing or unsafe: $QEMU_DISK"
		fi
		state="$(qemu_vm_state)"
		[[ "$state" != invalid ]] || die "The QEMU PID file does not identify this managed VM; inspect $VM_STORAGE_DIR before continuing."
		if [[ -e "$QEMU_INSTALLING_FILE" ]]; then
			[[ -s "$QEMU_INSTALLING_FILE" && "$(<"$QEMU_INSTALLING_FILE")" == "$expected" ]] \
				|| die 'QEMU installer-stage marker is empty or does not match the managed VM identity.'
		fi
		if [[ -e "$QEMU_INSTALL_DONE_FILE" ]]; then
			[[ -s "$QEMU_INSTALL_DONE_FILE" && "$(<"$QEMU_INSTALL_DONE_FILE")" == "$expected" ]] \
				|| die 'QEMU installer-complete marker is empty or does not match the managed VM identity.'
		fi
		if [[ -s "$VM_READY_FILE" ]]; then
			[[ "$(<"$VM_READY_FILE")" == "$expected" ]] || die 'QEMU ready marker does not match the managed VM identity.'
		elif [[ -e "$VM_READY_FILE" ]]; then
			die "Invalid QEMU ready marker: $VM_READY_FILE"
		fi
	fi
}

acquire_lock() {
	mkdir -p -- "$VM_STATE_ROOT" "$STATE_DIR"
	chmod 700 "$VM_STATE_ROOT" "$STATE_DIR"
	if ! mkdir -- "$LOCK_DIR" 2>/dev/null; then
		die "Another $VM_BACKEND test run appears to be using $LOCK_DIR (or a stale lock remains)."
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

find_qemu() {
	if [[ -n "${MY42_TEST_QEMU_BIN:-}" ]]; then
		QEMU_BIN="$MY42_TEST_QEMU_BIN"
	elif command -v qemu-system-x86_64 >/dev/null 2>&1; then
		QEMU_BIN="$(command -v qemu-system-x86_64)"
	else
		return 1
	fi
	[[ -f "$QEMU_BIN" && -x "$QEMU_BIN" ]]
}

find_qemu_img() {
	if [[ -n "${MY42_TEST_QEMU_IMG:-}" ]]; then
		QEMU_IMG_BIN="$MY42_TEST_QEMU_IMG"
	elif command -v qemu-img >/dev/null 2>&1; then
		QEMU_IMG_BIN="$(command -v qemu-img)"
	else
		return 1
	fi
	[[ -f "$QEMU_IMG_BIN" && -x "$QEMU_IMG_BIN" ]]
}

ensure_qemu() {
	local version qmp_token
	[[ "$(uname -m)" == x86_64 || "$(uname -m)" == amd64 ]] \
		|| die 'The QEMU/KVM backend currently requires an x86_64 host.'
	find_qemu || die 'QEMU system emulator (qemu-system-x86_64) is not installed or is not available to this user. No host packages were changed.'
	QEMU_BIN="$(readlink -f -- "$QEMU_BIN" 2>/dev/null || printf '%s' "$QEMU_BIN")"
	if ((!DESTROY)); then
		find_qemu_img || die 'qemu-img is not installed or is not available to this user. No host packages were changed.'
		QEMU_IMG_BIN="$(readlink -f -- "$QEMU_IMG_BIN" 2>/dev/null || printf '%s' "$QEMU_IMG_BIN")"
		[[ -c /dev/kvm ]] || die 'QEMU/KVM requires /dev/kvm; this rootless workflow will not load kernel modules or install packages.'
		[[ -r /dev/kvm && -w /dev/kvm ]] \
			|| die 'This user cannot read and write /dev/kvm. Ask an administrator to grant KVM access (commonly via the kvm group); the workflow will not use sudo or change host permissions.'
	fi
	version="$("$QEMU_BIN" --version 2>/dev/null | head -n 1)" || die 'QEMU could not report its version.'
	log "Using QEMU/KVM: $version; hardware acceleration will be required (no TCG fallback)."
	qmp_token="$(python3 -c 'import hashlib, sys; print(hashlib.sha256(sys.argv[1].encode()).hexdigest()[:20])' "$STATE_DIR/$VM_NAME")" \
		|| die 'Could not derive a private QMP socket name.'
	QMP_SOCKET="/tmp/my42-qemu-$(id -u)-$qmp_token.sock"
}

ensure_backend() {
	case "$VM_BACKEND" in
		virtualbox) ensure_vbox ;;
		qemu) ensure_qemu ;;
	esac
}

qemu_process_matches() {
	local pid="$1" uuid
	uuid="$(<"$VM_UUID_FILE")"
	python3 - "$pid" "$QEMU_BIN" "$VM_NAME" "$uuid" "$QEMU_DISK" "$QMP_SOCKET" <<'PY'
import os
import sys

pid, qemu, name, uuid, disk, qmp = sys.argv[1:]
try:
    executable = os.path.realpath(f"/proc/{pid}/exe")
    expected_executable = os.path.realpath(qemu)
    argv = [os.fsdecode(part) for part in open(f"/proc/{pid}/cmdline", "rb").read().split(b"\0") if part]
except OSError:
    raise SystemExit(1)
if executable != expected_executable:
    raise SystemExit(1)
def option_value(option):
    try:
        return argv[argv.index(option) + 1]
    except (ValueError, IndexError):
        return None
if option_value("-name") != name or option_value("-uuid") != uuid:
    raise SystemExit(1)
if not any(disk in arg for arg in argv) or not any(qmp in arg for arg in argv):
    raise SystemExit(1)
PY
}

qemu_vm_state() {
	local pid status_json status
	if [[ ! -s "$QEMU_PID_FILE" ]]; then
		printf 'poweroff\n'
		return 0
	fi
	pid="$(<"$QEMU_PID_FILE")"
	if [[ ! "$pid" =~ ^[1-9][0-9]*$ ]]; then
		printf 'invalid\n'
		return 0
	fi
	if [[ ! -d "/proc/$pid" ]]; then
		printf 'poweroff\n'
		return 0
	fi
	if ! qemu_process_matches "$pid"; then
		printf 'invalid\n'
		return 0
	fi
	if [[ ! -S "$QMP_SOCKET" ]]; then
		printf 'starting\n'
		return 0
	fi
	if ! status_json="$(qmp_command query-status 2>/dev/null)"; then
		printf 'starting\n'
		return 0
	fi
	status="$(python3 -c 'import json,sys; print(json.load(sys.stdin).get("status", "unknown"))' <<< "$status_json" 2>/dev/null)" || status=unknown
	case "$status" in
		running|paused|prelaunch|shutdown|suspended|internal-error) printf '%s\n' "$status" ;;
		*) printf 'unknown\n' ;;
	esac
}

qmp_command() {
	local command="$1"
	python3 - "$QMP_SOCKET" "$command" <<'PY'
import json
import socket
import sys

path, command = sys.argv[1:]
def read_response(stream, wanted_id):
    while True:
        line = stream.readline()
        if not line:
            raise RuntimeError("QMP closed before replying")
        response = json.loads(line)
        if response.get("id") == wanted_id:
            if "error" in response:
                raise RuntimeError(response["error"].get("desc", "QMP command failed"))
            return response.get("return")

try:
    sock = socket.socket(socket.AF_UNIX, socket.SOCK_STREAM)
    sock.settimeout(5)
    sock.connect(path)
    with sock, sock.makefile("rwb") as stream:
        greeting = json.loads(stream.readline())
        if "QMP" not in greeting:
            raise RuntimeError("invalid QMP greeting")
        stream.write(json.dumps({"execute": "qmp_capabilities", "id": 0}).encode() + b"\r\n")
        stream.flush()
        read_response(stream, 0)
        stream.write(json.dumps({"execute": command, "id": 1}).encode() + b"\r\n")
        stream.flush()
        result = read_response(stream, 1)
        print(json.dumps(result, separators=(",", ":")))
except (OSError, ValueError, RuntimeError) as error:
    print(f"QMP {command}: {error}", file=sys.stderr)
    raise SystemExit(1)
PY
}

qemu_wait_until_stopped() {
	local attempts="$1" attempt state
	for ((attempt = 0; attempt < attempts; attempt++)); do
		state="$(qemu_vm_state)"
		case "$state" in
			poweroff)
				rm -f -- "$QEMU_PID_FILE"
				[[ ! -S "$QMP_SOCKET" || ! -O "$QMP_SOCKET" ]] || rm -f -- "$QMP_SOCKET"
				return 0
				;;
			invalid) warn 'QEMU PID identity changed while stopping the VM; refusing to signal an unrelated process.'; return 1 ;;
		esac
		sleep 1
	done
	return 1
}

qemu_stop() {
	local force="${1:-0}" state pid
	state="$(qemu_vm_state)"
	case "$state" in
		poweroff)
			rm -f -- "$QEMU_PID_FILE"
			[[ ! -S "$QMP_SOCKET" || ! -O "$QMP_SOCKET" ]] || rm -f -- "$QMP_SOCKET"
			return 0
			;;
		invalid)
			warn 'QEMU PID file does not identify the managed emulator; refusing to stop it.'
			return 1
			;;
	esac
	pid="$(<"$QEMU_PID_FILE")"
	if [[ "$force" != 1 ]]; then
		qmp_command system_powerdown >/dev/null 2>&1 || true
		if qemu_wait_until_stopped 15; then return 0; fi
	fi
	qmp_command quit >/dev/null 2>&1 || true
	if qemu_wait_until_stopped 10; then return 0; fi
	if qemu_process_matches "$pid"; then
		kill -TERM "$pid" 2>/dev/null || true
		if qemu_wait_until_stopped 10; then return 0; fi
	fi
	warn "Could not stop managed QEMU process $pid; leaving its disk and ownership metadata untouched."
	return 1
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
	[[ "$(uname -m)" == x86_64 || "$(uname -m)" == amd64 ]] || die 'The unattended Debian VM workflow currently requires an x86_64 host.'
}

make_ssh_key() {
	mkdir -p -- "$(dirname -- "$SSH_KEY")"
	chmod 700 "$(dirname -- "$SSH_KEY")"
	if [[ ! -s "$SSH_KEY" ]]; then
		[[ ! -e "$SSH_KEY.pub" ]] || die "Public key exists without its private key: $SSH_KEY.pub"
		ssh-keygen -q -t ed25519 -N '' -C 'my42-cursus-vm-tests' -f "$SSH_KEY" \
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
		warn "CODEXION_TESTER is unset and no installed checker was found; run ./install_all.sh --codexion-tester-only before starting the VM."
	fi

	if [[ -n "${PISCINE_PYTHON_TESTER:-}" ]]; then
		candidate="$PISCINE_PYTHON_TESTER"
		[[ "$candidate" == /* ]] || candidate="$CALLER_DIR/$candidate"
		[[ ! -d "$candidate" ]] || candidate="$candidate/checker.py"
		if resolved="$(resolve_host_file "$candidate")"; then
			local checker_source_dir
			checker_source_dir="$(dirname -- "$resolved")"
			mkdir -m 700 -- "$EXTERNAL_STAGING_DIR/piscine_python"
			cp -- "$resolved" "$EXTERNAL_STAGING_DIR/piscine_python/checker.py"
			chmod 600 "$EXTERNAL_STAGING_DIR/piscine_python/checker.py"
			if [[ -f "$checker_source_dir/LICENSE" ]]; then
				cp -- "$checker_source_dir/LICENSE" "$EXTERNAL_STAGING_DIR/piscine_python/LICENSE"
			fi
			if [[ -f "$checker_source_dir/tracing.py" ]]; then
				cp -- "$checker_source_dir/tracing.py" "$EXTERNAL_STAGING_DIR/piscine_python/tracing.py"
			fi
			if [[ -d "$checker_source_dir/modules" ]]; then
				cp -R -- "$checker_source_dir/modules" "$EXTERNAL_STAGING_DIR/piscine_python/modules"
			fi
			PISCINE_PYTHON_TESTER_STAGED=1
			log 'Staged the configured Piscine Python checker and its local support files for the Debian guest.'
		else
			warn 'PISCINE_PYTHON_TESTER is not a readable checker.py file or directory; Piscine Python reference checks will be reported as skipped.'
		fi
	else
		log 'Using the Piscine Python reference checker bundled in the repository; no host checker path is needed.'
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

vbox_session_lock_error() {
	grep -Eqi 'already locked .*session|locked .*session|being (locked|unlocked)|VBOX_E_INVALID_OBJECT_STATE' <<< "$1"
}

vbox_session_lock_diagnostic() {
	printf "VirtualBox reports that VM '%s' is locked by another session (or is being unlocked). The owning process cannot be identified safely. Stopping here: no further SSH/cache operation, boot-order change, power-off, or unregister will be attempted. Close the owning VirtualBox session or wait for its operation to finish, then rerun. No session was forcibly unlocked." "$VM_NAME"
}

vbox_state_unavailable_diagnostic() {
	printf "VirtualBox did not return a reliable state for VM '%s'. It may be busy or in a session transition; refusing to start or modify it. Check the VM in VirtualBox, wait for any operation to finish, and rerun. No further SSH or cache synchronization will be initiated." "$VM_NAME"
}

vbox_try() {
	local rc
	if VBOX_LAST_OUTPUT="$("$VBOX_BIN" "$@" 2>&1)"; then
		rc=0
	else
		rc=$?
	fi
	if [[ -n "$VBOX_LAST_OUTPUT" ]]; then
		if ((rc == 0)); then
			printf '%s\n' "$VBOX_LAST_OUTPUT"
		else
			printf '%s\n' "$VBOX_LAST_OUTPUT" >&2
		fi
		[[ -z "$RUN_LOG" ]] || printf '%s\n' "$VBOX_LAST_OUTPUT" >> "$RUN_LOG"
	fi
	if ((rc != 0)) && vbox_session_lock_error "$VBOX_LAST_OUTPUT"; then
		VBOX_SESSION_LOCKED=1
		VBOX_SESSION_BLOCKED=1
	fi
	return "$rc"
}

run_vbox() {
	local rc
	if vbox_try "$@"; then
		return 0
	else
		rc=$?
	fi
	if ((VBOX_SESSION_LOCKED)); then
		die "$(vbox_session_lock_diagnostic)"
	fi
	return "$rc"
}

start_vm_or_explain() {
	local failure_message="$1" state rc output
	state="$(vm_state)"
	case "$state" in
		running)
			if ((VBOX_VM_STARTED_THIS_RUN)); then
				log "VM '$VM_NAME' was started by this run and is already running."
				return 0
			fi
			VBOX_SESSION_BLOCKED=1
			die "VM '$VM_NAME' is already running in VirtualBox, so it may belong to another session. The runner will not attach over SSH or shut it down; close that session or power off the VM yourself, then rerun."
			;;
		poweroff|aborted) ;;
		unknown|'')
			VBOX_SESSION_BLOCKED=1
			die "$(vbox_state_unavailable_diagnostic)"
			;;
		*)
			VBOX_SESSION_BLOCKED=1
			die "VirtualBox VM '$VM_NAME' is in state '$state'; refusing to change or start it while that session state is unresolved. Stop or wait for the VM in VirtualBox, then rerun."
			;;
	esac
	if vbox_try startvm "$VM_NAME" --type headless; then
		VBOX_SESSION_LOCKED=0
		VBOX_SESSION_BLOCKED=0
		VBOX_VM_STARTED_THIS_RUN=1
		return 0
	else
		rc=$?
	fi
	if ((VBOX_SESSION_LOCKED)); then
		die "$(vbox_session_lock_diagnostic)"
	fi
	output="$VBOX_LAST_OUTPUT"
	if grep -Eqi 'VERR_VMX_IN_VMX_ROOT_MODE|VT-x is being used by another hypervisor|AMD-V is being used by another hypervisor' <<< "$output"; then
		die 'VirtualBox cannot start because KVM or another hypervisor owns VT-x/AMD-V on this host. This rootless workflow will not change host kernel modules; stop the conflicting hypervisor and ask an administrator to unload the matching KVM module (kvm_intel or kvm_amd, then kvm), or use a host where VirtualBox can access hardware virtualization.'
	fi
	((rc == 0)) || die "$failure_message"
}

set_vm_disk_first_boot_order() {
	local state
	[[ "$VM_BACKEND" == virtualbox ]] || return 0
	[[ -f "$VM_READY_FILE" ]] || return 0
	state="$(vm_state)"
	case "$state" in
		running|starting)
			if ((VBOX_VM_STARTED_THIS_RUN)); then return 0; fi
			VBOX_SESSION_BLOCKED=1
			warn "VM '$VM_NAME' is already active; leaving its boot order untouched."
			return 1
			;;
		poweroff|aborted) ;;
		unknown|'')
			VBOX_SESSION_BLOCKED=1
			warn "$(vbox_state_unavailable_diagnostic)"
			return 1
			;;
		*)
			VBOX_SESSION_BLOCKED=1
			warn "VirtualBox VM '$VM_NAME' is in state '$state'; leaving its boot order untouched."
			return 1
			;;
	esac
	if vbox_try modifyvm "$VM_NAME" --boot1 disk --boot2 none --boot3 none --boot4 none; then
		return 0
	fi
	if ((VBOX_SESSION_LOCKED)); then
		warn "$(vbox_session_lock_diagnostic)"
		return 1
	fi
	warn 'Could not set the installed Debian disk as the VM first-boot device.'
	return 0
}

run_vbox_unattended() {
	local rc output redacted
	if output="$("$VBOX_BIN" "$@" 2>&1)"; then
		rc=0
	else
		rc=$?
	fi
	if [[ -n "$output" ]]; then
		redacted="$(sed -E 's/^([[:space:]]*(user[-_]?password|admin[-_]?password|password)[[:space:]]*=[[:space:]]*).*/\1[redacted]/I' <<< "$output")"
		if ((rc == 0)); then
			printf '%s\n' "$redacted"
		else
			printf '%s\n' "$redacted" >&2
		fi
		printf '%s\n' "$redacted" >> "$RUN_LOG"
	fi
	if ((rc != 0)) && vbox_session_lock_error "$output"; then
		VBOX_SESSION_LOCKED=1
		VBOX_SESSION_BLOCKED=1
	fi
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

render_qemu_preseed() {
	local output="$1"
	python3 - "$GUEST_PASSWORD_FILE" "$SSH_KEY.pub" "$VM_USER" "$VM_HOSTNAME" "$VM_DOMAIN" "$output" <<'PY'
import re
import shlex
import sys
from pathlib import Path

password_file, public_key_file, user, hostname, domain, output = sys.argv[1:]
password = Path(password_file).read_text(encoding="ascii").strip()
public_key = Path(public_key_file).read_text(encoding="ascii").strip()
if not re.fullmatch(r"[A-Za-z0-9_-]{32,}", password):
    raise SystemExit("The private guest password is missing or has an unsupported format.")
if not public_key.startswith(("ssh-ed25519 ", "ssh-rsa ", "ecdsa-sha2-")) or "\n" in public_key:
    raise SystemExit("The generated SSH public key has an unsupported format.")
if not re.fullmatch(r"[a-z_][a-z0-9_-]{0,31}", user):
    raise SystemExit("Invalid Debian guest username.")

commands = [
    f"mkdir -p /target/home/{user}/.ssh /target/etc/ssh/sshd_config.d /target/etc/sudoers.d",
    f"printf '%s\\n' {shlex.quote(public_key)} > /target/home/{user}/.ssh/authorized_keys",
    f"chown -R 1000:1000 /target/home/{user}/.ssh",
    f"chmod 700 /target/home/{user}/.ssh",
    f"chmod 600 /target/home/{user}/.ssh/authorized_keys",
    f"printf '%s\\n' {shlex.quote(user + ' ALL=(ALL) NOPASSWD: ALL')} > /target/etc/sudoers.d/90-my42-cursus-test",
    "chmod 0440 /target/etc/sudoers.d/90-my42-cursus-test",
    "printf '%s\\n' 'PasswordAuthentication no' 'KbdInteractiveAuthentication no' 'PermitRootLogin no' > /target/etc/ssh/sshd_config.d/99-my42-cursus-test.conf",
]
lines = [
    "d-i debian-installer/locale string en_US",
    "d-i localechooser/supported-locales multiselect en_US.UTF-8",
    "d-i keyboard-configuration/xkb-keymap select us",
    "d-i netcfg/choose_interface select auto",
    f"d-i netcfg/get_hostname string {hostname}",
    f"d-i netcfg/get_domain string {domain}",
    "d-i mirror/country string manual",
    "d-i mirror/http/hostname string deb.debian.org",
    "d-i mirror/http/directory string /debian",
    "d-i mirror/http/proxy string",
    "d-i clock-setup/utc boolean true",
    "d-i time/zone string UTC",
    "d-i partman-auto/method string regular",
    "d-i partman-auto/disk string /dev/vda",
    "d-i partman-auto/choose_recipe select atomic",
    "d-i partman/confirm_write_new_label boolean true",
    "d-i partman/choose_partition select finish",
    "d-i partman/confirm boolean true",
    "d-i partman/confirm_nooverwrite boolean true",
    "d-i passwd/root-login boolean false",
    "d-i passwd/make-user boolean true",
    "d-i passwd/user-fullname string 42 repository test runner",
    f"d-i passwd/username string {user}",
    "d-i passwd/user-uid string 1000",
    f"d-i passwd/user-password password {password}",
    f"d-i passwd/user-password-again password {password}",
    "d-i apt-setup/use_mirror boolean true",
    "d-i pkgsel/upgrade select full-upgrade",
    "d-i pkgsel/include string openssh-server sudo ca-certificates python3 python3-venv",
    "tasksel tasksel/first multiselect standard, ssh-server",
    "d-i grub-installer/only_debian boolean true",
    "d-i grub-installer/bootdev string /dev/vda",
    "d-i finish-install/reboot_in_progress note",
    "d-i preseed/late_command string " + " && ".join(commands),
]
Path(output).write_text("\n".join(lines) + "\n", encoding="utf-8")
Path(output).chmod(0o600)
PY
}

extract_debian_installer() {
	local kernel_out="$1" initrd_out="$2"
	python3 - "$ISO_PATH" "$kernel_out" "$initrd_out" <<'PY'
import os
import sys
from pathlib import Path

iso_path, kernel_out, initrd_out = sys.argv[1:]
block = 2048

def record_fields(record):
    if len(record) < 34:
        raise ValueError("truncated ISO9660 directory record")
    extent = int.from_bytes(record[2:6], "little") + record[1]
    size = int.from_bytes(record[10:14], "little")
    flags = record[25]
    id_length = record[32]
    identifier = record[33:33 + id_length]
    if len(identifier) != id_length:
        raise ValueError("truncated ISO9660 filename")
    if identifier in (b"\0", b"\1"):
        name = "." if identifier == b"\0" else ".."
    else:
        name = identifier.decode("ascii", errors="strict").split(";", 1)[0].upper()
    return extent, size, bool(flags & 0x02), bool(flags & 0x80), name

def records(data):
    offset = 0
    while offset < len(data):
        length = data[offset]
        if length == 0:
            offset = ((offset // block) + 1) * block
            continue
        record = data[offset:offset + length]
        if len(record) != length:
            raise ValueError("truncated ISO9660 record")
        yield record_fields(record)
        offset += length

with open(iso_path, "rb") as stream:
    pvd = None
    for sector in range(16, 64):
        stream.seek(sector * block)
        descriptor = stream.read(block)
        if len(descriptor) != block or descriptor[1:6] != b"CD001":
            break
        if descriptor[0] == 1:
            pvd = descriptor
            break
        if descriptor[0] == 255:
            break
    if pvd is None:
        raise SystemExit("Debian ISO has no primary ISO9660 volume descriptor.")
    volume_block = int.from_bytes(pvd[128:130], "little")
    if volume_block != block:
        raise SystemExit(f"Unsupported ISO9660 block size: {volume_block}")
    root_extent, root_size, root_is_dir, _, _ = record_fields(pvd[156:190])
    if not root_is_dir:
        raise SystemExit("Invalid ISO9660 root directory.")

    def read_directory(extent, size):
        stream.seek(extent * block)
        data = stream.read(size)
        if len(data) != size:
            raise ValueError("truncated ISO9660 directory")
        return list(records(data))

    def find_entry(directory, wanted, must_be_dir=None):
        for entry in read_directory(*directory):
            extent, size, is_dir, multi_extent, name = entry
            if name == wanted and (must_be_dir is None or is_dir == must_be_dir):
                if multi_extent:
                    raise ValueError(f"multi-extent ISO entry is unsupported: {wanted}")
                return extent, size
        raise ValueError(f"ISO entry not found: {wanted}")

    try:
        installer_dir = find_entry((root_extent, root_size), "INSTALL.AMD", True)
        files = [
            (find_entry(installer_dir, "VMLINUZ", False), kernel_out),
            (find_entry(installer_dir, "INITRD.GZ", False), initrd_out),
        ]
        for (extent, size), destination in files:
            stream.seek(extent * block)
            data = stream.read(size)
            if len(data) != size or not data:
                raise ValueError(f"truncated ISO file: {destination}")
            Path(destination).write_bytes(data)
            os.chmod(destination, 0o600)
    except (ValueError, UnicodeError) as error:
        raise SystemExit(f"Could not extract Debian installer kernel/initrd: {error}")
PY
}

embed_preseed_in_initrd() {
	local initrd_in="$1" preseed_file="$2" initrd_out="$3"
	python3 - "$initrd_in" "$preseed_file" "$initrd_out" <<'PY'
import gzip
import os
import shutil
import sys
from pathlib import Path

source, preseed, destination = map(Path, sys.argv[1:])
payload = preseed.read_bytes()

def newc_entry(name, data=b"", mode=0o100600, inode=1):
    encoded_name = name.encode("ascii") + b"\0"
    values = [inode, mode, 0, 0, 1, 0, len(data), 0, 0, 0, 0, len(encoded_name), 0]
    result = bytearray(b"070701" + b"".join(f"{value:08x}".encode("ascii") for value in values))
    result.extend(encoded_name)
    result.extend(b"\0" * ((-len(result)) % 4))
    result.extend(data)
    result.extend(b"\0" * ((-len(data)) % 4))
    return bytes(result)

archive = newc_entry("preseed.cfg", payload, mode=0o100600, inode=1)
archive += newc_entry("TRAILER!!!", mode=0, inode=0)
with source.open("rb") as raw_input, destination.open("wb") as raw_output:
    if raw_input.read(2) != b"\x1f\x8b":
        raise SystemExit("Debian installer initrd is not gzip-compressed.")
    raw_input.seek(0)
    with gzip.GzipFile(fileobj=raw_input, mode="rb") as input_stream:
        with gzip.GzipFile(fileobj=raw_output, mode="wb", compresslevel=9, mtime=0) as output_stream:
            shutil.copyfileobj(input_stream, output_stream, length=1024 * 1024)
            output_stream.write(archive)
os.chmod(destination, 0o600)
PY
}

create_qemu_vm() {
	local uuid marker
	[[ "$VM_STATE_ROOT" != *','* ]] || die 'The QEMU state path cannot contain a comma; set MY42_TEST_VM_STATE_DIR to a path without commas.'
	[[ ! -e "$VM_STORAGE_DIR" ]] || die "QEMU VM storage already exists without a managed marker: $VM_STORAGE_DIR"
	for marker in "$VM_UUID_FILE" "$VM_READY_FILE" "$SSH_PORT_FILE" "$QEMU_INSTALLING_FILE" "$QEMU_INSTALL_DONE_FILE"; do
		[[ ! -e "$marker" ]] || die "Found orphaned QEMU metadata without a VM storage directory: $marker"
	done
	mkdir -m 700 -p -- "$VM_STORAGE_DIR"
	VM_CREATED_THIS_RUN=1
	uuid="$(python3 -c 'import uuid; print(uuid.uuid4())')" || die 'Could not generate a QEMU VM identity.'
	HOST_PORT="$(choose_host_port)" || die 'Could not allocate a localhost SSH forwarding port.'
	printf '%s\n' "$uuid" > "$VM_UUID_FILE"
	printf '%s\n' "$HOST_PORT" > "$SSH_PORT_FILE"
	chmod 600 "$VM_UUID_FILE" "$SSH_PORT_FILE"
	log "Creating managed QEMU/KVM VM '$VM_NAME' (Debian stable, ${VM_RAM_MB} MiB RAM, $VM_CPUS vCPU, ${VM_DISK_MB} MiB dynamic disk)."
	if ! "$QEMU_IMG_BIN" create -q -f qcow2 "$QEMU_DISK" "${VM_DISK_MB}M" >> "$RUN_LOG" 2>&1; then
		tail -n 20 "$RUN_LOG" >&2 || true
		die 'qemu-img could not create the dynamic QEMU disk.'
	fi
}

prepare_qemu_installer() {
	local kernel_original initrd_original preseed
	mkdir -m 700 -p -- "$QEMU_INSTALLER_DIR"
	kernel_original="$QEMU_INSTALLER_DIR/vmlinuz"
	initrd_original="$QEMU_INSTALLER_DIR/initrd.gz"
	QEMU_KERNEL_PATH="$QEMU_INSTALLER_DIR/vmlinuz"
	QEMU_INITRD_PATH="$QEMU_INSTALLER_DIR/initrd-preseed.gz"
	preseed="$QEMU_INSTALLER_DIR/preseed.cfg"
	extract_debian_installer "$kernel_original" "$initrd_original" \
		|| die 'Could not extract the Debian installer kernel/initrd from the verified ISO.'
	render_qemu_preseed "$preseed" || die 'Could not prepare the QEMU unattended Debian preseed.'
	embed_preseed_in_initrd "$initrd_original" "$preseed" "$QEMU_INITRD_PATH" \
		|| die 'Could not embed the private preseed into the Debian installer initrd.'
}

start_qemu_vm() {
	local boot_mode="$1" uuid state attempt
	local -a args=()
	HOST_PORT="$(<"$SSH_PORT_FILE")"
	uuid="$(<"$VM_UUID_FILE")"
	[[ "$HOST_PORT" =~ ^[0-9]+$ ]] || die "Invalid SSH forwarding port in $SSH_PORT_FILE."
	state="$(qemu_vm_state)"
	[[ "$state" == poweroff ]] || die "Cannot start QEMU VM '$VM_NAME' while its state is '$state'."
	if [[ -e "$QMP_SOCKET" || -S "$QMP_SOCKET" ]]; then
		[[ -S "$QMP_SOCKET" && -O "$QMP_SOCKET" && ! -L "$QMP_SOCKET" ]] \
			|| die "Refusing to remove an unexpected file at QEMU monitor socket $QMP_SOCKET."
		rm -f -- "$QMP_SOCKET"
	fi
	args=(
		-name "$VM_NAME"
		-uuid "$uuid"
		-machine pc,accel=kvm
		-cpu host
		-smp "$VM_CPUS"
		-m "$VM_RAM_MB"
		-rtc base=utc
		-nodefaults
		-drive "file=$QEMU_DISK,if=virtio,format=qcow2"
		-netdev "user,id=net0,hostfwd=tcp:127.0.0.1:$HOST_PORT-:22"
		-device e1000,netdev=net0
		-qmp "unix:$QMP_SOCKET,server=on,wait=off"
		-pidfile "$QEMU_PID_FILE"
		-daemonize
		-display none
		-monitor none
		-serial "file:$QEMU_SERIAL_LOG"
	)
	if [[ "$boot_mode" == installer ]]; then
		[[ -s "$QEMU_KERNEL_PATH" && -s "$QEMU_INITRD_PATH" ]] || die 'QEMU installer kernel or initrd is missing.'
		args+=(
			-cdrom "$ISO_PATH"
			-kernel "$QEMU_KERNEL_PATH"
			-initrd "$QEMU_INITRD_PATH"
			-append 'auto=true priority=critical preseed/file=/preseed.cfg --- console=ttyS0,115200n8'
			-no-reboot
		)
	else
		args+=(-boot order=c)
	fi
	log "Starting managed QEMU/KVM VM '$VM_NAME' in $boot_mode mode (SSH forwarded to 127.0.0.1:$HOST_PORT)."
	if ! "$QEMU_BIN" "${args[@]}" >> "$RUN_LOG" 2>&1; then
		tail -n 25 "$RUN_LOG" >&2 || true
		die 'QEMU could not start the VM; see the host run log for details.'
	fi
	for ((attempt = 0; attempt < 10; attempt++)); do
		state="$(qemu_vm_state)"
		case "$state" in
			running|paused) return 0 ;;
			invalid) die 'QEMU started with an unexpected PID identity.' ;;
		esac
		sleep 1
	done
	state="$(qemu_vm_state)"
	[[ "$state" == running || "$state" == paused ]] || {
		tail -n 25 "$RUN_LOG" >&2 || true
		die "QEMU did not enter a running state (current state: $state)."
	}
}

start_qemu_installer() {
	prepare_qemu_installer
	rm -f -- "$QEMU_INSTALL_DONE_FILE"
	printf '%s\n' "$(<"$VM_UUID_FILE")" > "$QEMU_INSTALLING_FILE"
	chmod 600 "$QEMU_INSTALLING_FILE"
	start_qemu_vm installer
}

finish_qemu_installer_stage() {
	printf '%s\n' "$(<"$VM_UUID_FILE")" > "$QEMU_INSTALL_DONE_FILE"
	chmod 600 "$QEMU_INSTALL_DONE_FILE"
	rm -f -- "$QEMU_INSTALLING_FILE"
	rm -rf -- "$QEMU_INSTALLER_DIR"
}

wait_for_qemu_installer_reboot() {
	local deadline=$((SECONDS + INSTALL_TIMEOUT)) next_notice=0 state
	log "Waiting for the unattended Debian installer to reboot the QEMU guest (timeout ${INSTALL_TIMEOUT}s)."
	while ((SECONDS < deadline)); do
		state="$(qemu_vm_state)"
		case "$state" in
			poweroff)
				finish_qemu_installer_stage
				log 'The Debian installer has finished its first boot; switching QEMU to boot from the installed disk.'
				return 0
				;;
			invalid) die 'QEMU PID identity changed during the unattended Debian installation.' ;;
			shutdown)
				qmp_command quit >/dev/null 2>&1 || true
				if qemu_wait_until_stopped 10; then
					finish_qemu_installer_stage
					return 0
				fi
				;;
			running|paused|prelaunch|starting) ;;
			*) die "Unexpected QEMU state during unattended installation: $state" ;;
		esac
		if ((SECONDS >= next_notice)); then
			log 'Debian unattended installation is still running inside QEMU/KVM.'
			next_notice=$((SECONDS + 60))
		fi
		sleep 5
	done
	KEEP_FAILED_VM=1
	die "Timed out waiting for the unattended Debian installer to reboot after ${INSTALL_TIMEOUT}s. The QEMU disk is retained for diagnosis; see $QEMU_SERIAL_LOG and $RUN_LOG."
}

create_vm() {
	local vm_dir public_key template_out uuid
	local -a unattended_args=()
	if [[ "$VM_BACKEND" == qemu ]]; then
		create_qemu_vm
		return 0
	fi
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
	if ! run_vbox_unattended "${unattended_args[@]}"; then
		if ((VBOX_SESSION_LOCKED)); then
			die "$(vbox_session_lock_diagnostic)"
		fi
		die 'VBoxManage unattended install failed.'
	fi
	start_vm_or_explain 'Could not start the unattended Debian installation.'
}

ensure_port_forwarding() {
	local state old_port
	HOST_PORT="$(<"$SSH_PORT_FILE")"
	[[ "$HOST_PORT" =~ ^[0-9]+$ ]] || die "Invalid SSH forwarding port in $SSH_PORT_FILE."
	state="$(vm_state)"
	if [[ "$VM_BACKEND" == qemu ]]; then
		case "$state" in
			running|paused|prelaunch|starting) return 0 ;;
			invalid) die 'QEMU PID file does not identify the managed emulator.' ;;
			poweroff) ;;
			*) die "Unsupported QEMU VM state '$state'." ;;
		esac
		if ! port_is_free "$HOST_PORT"; then
			old_port="$HOST_PORT"
			HOST_PORT="$(choose_host_port)" || die 'Could not allocate a replacement localhost SSH port.'
			printf '%s\n' "$HOST_PORT" > "$SSH_PORT_FILE"
			log "SSH port $old_port was busy; the stopped QEMU VM will forward to localhost:$HOST_PORT."
		fi
		return 0
	fi
	case "$state" in
		running|starting)
			if ((VBOX_VM_STARTED_THIS_RUN)); then return 0; fi
			VBOX_SESSION_BLOCKED=1
			die "VM '$VM_NAME' is already active in VirtualBox and was not started by this run. Refusing to attach over SSH or change its NAT settings; close that session or power off the VM yourself, then rerun."
			;;
		poweroff|aborted)
			if ((VBOX_VM_STARTED_THIS_RUN)); then
				VBOX_SESSION_BLOCKED=1
				die "VM '$VM_NAME' stopped unexpectedly after this run started it; refusing to change its NAT settings."
			fi
			;;
		unknown|'')
			VBOX_SESSION_BLOCKED=1
			die "$(vbox_state_unavailable_diagnostic)"
			;;
		*)
			VBOX_SESSION_BLOCKED=1
			die "VirtualBox VM '$VM_NAME' is in state '$state'; refusing to power it off or change its NAT settings. Resolve the VM state in VirtualBox, then rerun."
			;;
	esac
	if ! port_is_free "$HOST_PORT"; then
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
	local state attempt
	state="$(vm_state)"
	if [[ "$VM_BACKEND" == qemu ]]; then
		case "$state" in
			running) log "QEMU VM '$VM_NAME' is already running."; return 0 ;;
			paused)
				qmp_command cont >/dev/null || die "Could not resume paused QEMU VM '$VM_NAME'."
				return 0
				;;
			poweroff) start_qemu_vm disk; return 0 ;;
			starting)
				for ((attempt = 0; attempt < 10; attempt++)); do
					state="$(vm_state)"
					[[ "$state" != starting ]] && break
					sleep 1
				done
				[[ "$state" == running || "$state" == paused ]] || die "QEMU VM '$VM_NAME' did not finish starting (state: $state)."
				return 0
				;;
			invalid) die 'QEMU PID file does not identify the managed emulator.' ;;
			*) die "Unsupported QEMU VM state '$state'." ;;
		esac
	fi
	case "$state" in
		running)
			if ((VBOX_VM_STARTED_THIS_RUN)); then
				log "VM '$VM_NAME' is running after being started by this run."
				return 0
			fi
			VBOX_SESSION_BLOCKED=1
			die "VM '$VM_NAME' is already running in VirtualBox and was not started by this run. Refusing to attach over SSH or shut it down; close that session or power off the VM yourself, then rerun."
			;;
		starting)
			if ((!VBOX_VM_STARTED_THIS_RUN)); then
				VBOX_SESSION_BLOCKED=1
				die "VM '$VM_NAME' is already starting in VirtualBox and was not started by this run. Wait for the session to finish, then rerun."
			fi
			for ((attempt = 0; attempt < 30; attempt++)); do
				state="$(vm_state)"
				case "$state" in
					running) return 0 ;;
					starting) sleep 1 ;;
					unknown|'')
						VBOX_SESSION_BLOCKED=1
						die "$(vbox_state_unavailable_diagnostic)"
						;;
					*)
						VBOX_SESSION_BLOCKED=1
						die "VM '$VM_NAME' changed to state '$state' while starting; refusing further operations."
						;;
				esac
			done
			VBOX_SESSION_BLOCKED=1
			die "VM '$VM_NAME' did not reach the running state after starting. No SSH or cache synchronization will be attempted."
			;;
		poweroff|aborted)
			if ((VBOX_VM_STARTED_THIS_RUN)); then
				VBOX_SESSION_BLOCKED=1
				die "VM '$VM_NAME' stopped unexpectedly after this run started it; refusing to start it a second time."
			fi
			start_vm_or_explain "Could not start VM '$VM_NAME'."
			;;
		unknown|'')
			VBOX_SESSION_BLOCKED=1
			die "$(vbox_state_unavailable_diagnostic)"
			;;
		saved|paused)
			VBOX_SESSION_BLOCKED=1
			die "VM '$VM_NAME' is in state '$state'. The runner will not power it off or discard its state; resolve it in VirtualBox, then rerun."
			;;
		*)
			VBOX_SESSION_BLOCKED=1
			die "Unsupported VirtualBox VM state '$state'; refusing to change it or attempt SSH."
			;;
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
			GUEST_SSH_READY=1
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

run_cache_file_is_valid() {
	python3 - "$1" <<'PY'
import json
import sys
from pathlib import Path

try:
    data = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
except (OSError, json.JSONDecodeError):
    raise SystemExit(1)
if (
    not isinstance(data, dict)
    or type(data.get("version")) is not int
    or data.get("version") != 1
):
    raise SystemExit(1)
if not isinstance(data.get("suites"), dict):
    raise SystemExit(1)
PY
}

sync_suite_cache_to_guest() {
	local remote_tmp source_file bootstrap_tmp
	if ((!GUEST_SSH_READY)); then
		warn 'Guest SSH has not been verified; refusing to synchronize the host cache.'
		return 1
	fi
	if ((VBOX_SESSION_BLOCKED)); then
		warn 'VirtualBox session access is blocked; refusing to synchronize the host cache.'
		return 1
	fi
	if [[ -e "$HOST_RUN_CACHE_FILE" || -L "$HOST_RUN_CACHE_FILE" ]]; then
		source_file="$HOST_RUN_CACHE_FILE"
	elif [[ -e "$LEGACY_HOST_RUN_CACHE_FILE" || -L "$LEGACY_HOST_RUN_CACHE_FILE" ]]; then
		source_file="$LEGACY_HOST_RUN_CACHE_FILE"
		log "The shared host cache is not present yet; migrating the previous VM cache from $source_file."
	else
		source_file=''
		if ! mkdir -p -- "$HOST_PROJECT_CACHE_DIR" || ! chmod 700 "$HOST_PROJECT_CACHE_DIR"; then
			warn 'Could not prepare the shared host project-cache directory.'
			return 0
		fi
		bootstrap_tmp="$(mktemp "$HOST_PROJECT_CACHE_DIR/.run_all_test.bootstrap.XXXXXX")" || {
			warn 'Could not create a temporary cache file to import existing guest progress.'
			return 0
		}
		if ssh_guest "cat -- '$REMOTE_RUN_CACHE_FILE'" > "$bootstrap_tmp" 2>/dev/null \
			&& run_cache_file_is_valid "$bootstrap_tmp" && chmod 600 "$bootstrap_tmp" \
			&& mv -f -- "$bootstrap_tmp" "$HOST_RUN_CACHE_FILE"; then
			source_file="$HOST_RUN_CACHE_FILE"
			log "Bootstrapped the shared host cache from the guest's existing progress file: $HOST_RUN_CACHE_FILE."
		else
			rm -f -- "$bootstrap_tmp"
			log "No host cache exists at $HOST_RUN_CACHE_FILE and no valid guest cache could be imported; this is a fresh cache run."
			return 0
		fi
	fi
	if [[ -L "$source_file" || ! -f "$source_file" || ! -r "$source_file" ]] \
		|| ! run_cache_file_is_valid "$source_file"; then
		warn "The host project-result cache is invalid or unreadable: $source_file; leaving the guest cache untouched."
		return 0
	fi
	if ! mkdir -p -- "$HOST_PROJECT_CACHE_DIR" || ! chmod 700 "$HOST_PROJECT_CACHE_DIR"; then
		warn 'Could not secure the host project-cache directory; the guest cache will be used as-is.'
		return 0
	fi
	remote_tmp="$REMOTE_RUN_CACHE_FILE.tmp.$$"
	log "Transferring the host project-result cache from $source_file to the guest before copying the checkout."
	if ssh_guest "umask 077 && mkdir -p -- '$REMOTE_RUN_CACHE_DIR' && chmod 700 -- '$REMOTE_RUN_CACHE_DIR' && cat > '$remote_tmp' && chmod 600 -- '$remote_tmp' && mv -f -- '$remote_tmp' '$REMOTE_RUN_CACHE_FILE'" \
		< "$source_file"; then
		HOST_CACHE_RESTORED=1
		HOST_CACHE_SOURCE_FILE="$source_file"
		log 'Restored the host project-result cache in the Debian guest.'
	else
		warn 'Could not restore the host project-result cache; the guest will use any cache already there.'
	fi
}

sync_suite_cache_from_guest() {
	local tmp_file
	if ((!GUEST_SSH_READY)); then
		warn 'Guest SSH was not verified; skipping guest-to-host cache synchronization.'
		return 0
	fi
	if ((VBOX_SESSION_BLOCKED)); then
		warn 'VirtualBox session access is blocked; skipping guest-to-host cache synchronization.'
		return 0
	fi
	CACHE_SYNC_ATTEMPTED=1
	if ! mkdir -p -- "$HOST_PROJECT_CACHE_DIR" || ! chmod 700 "$HOST_PROJECT_CACHE_DIR"; then
		warn 'Could not prepare the shared host project-cache directory; guest results were not mirrored.'
		return 0
	fi
	tmp_file="$(mktemp "$HOST_PROJECT_CACHE_DIR/.run_all_test.json.XXXXXX")" || {
		warn 'Could not create a temporary host cache file; guest results were not mirrored.'
		return 0
	}
	if ! ssh_guest "cat -- '$REMOTE_RUN_CACHE_FILE'" > "$tmp_file"; then
		rm -f -- "$tmp_file"
		warn 'The guest project-result cache could not be downloaded; the previous host cache was kept.'
		return 0
	fi
	if ! run_cache_file_is_valid "$tmp_file"; then
		rm -f -- "$tmp_file"
		warn 'The guest project-result cache was invalid; the previous host cache was kept.'
		return 0
	fi
	if ! chmod 600 "$tmp_file"; then
		rm -f -- "$tmp_file"
		warn 'Could not secure the downloaded cache file; the previous host cache was kept.'
		return 0
	fi
	if mv -f -- "$tmp_file" "$HOST_RUN_CACHE_FILE"; then
		log "Saved the updated project-result cache on the host: $HOST_RUN_CACHE_FILE"
	else
		rm -f -- "$tmp_file"
		warn 'Could not atomically save the guest project-result cache on the host.'
	fi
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

diagnose_guest_docker() {
	log 'Collecting Docker group, socket, service, and daemon diagnostics from the Debian guest.'
	ssh_guest 'bash -s' 2>&1 <<'REMOTE_DIAGNOSTICS' | tee -a "$RUN_LOG" || true
set +e
PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:${PATH:-}"
export PATH
printf 'Guest PATH: %s\n' "$PATH"
printf '\n=== Docker CLI package and executable ===\n'
command -v docker
ls -l /usr/bin/docker /usr/local/bin/docker /usr/sbin/docker 2>&1
dpkg-query -W docker.io docker-cli docker-ce-cli 2>&1
printf '\n=== Guest identity and Docker group ===\n'
id
getent group docker
printf '\n=== Docker socket ===\n'
for socket in /run/docker.sock /var/run/docker.sock; do
	if [[ -e "$socket" ]]; then
		stat -Lc '%A %a %U:%G %n' "$socket"
	else
		printf 'Missing: %s\n' "$socket"
	fi
done
printf '\n=== Docker service state ===\n'
sudo -n systemctl status docker --no-pager -l
printf '\n=== Docker daemon as the guest user ===\n'
docker info
printf '\n=== Docker daemon with the docker group ===\n'
sg docker -c 'docker info'
printf '\n=== Docker daemon via sudo ===\n'
sudo -n docker info
printf '\n=== Recent Docker service journal ===\n'
sudo -n journalctl -u docker -n 50 --no-pager
REMOTE_DIAGNOSTICS
}

install_guest_dependencies() {
	local refresh_python_flag=''
	case "${INSTALL_ALL_REFRESH_PYTHON:-0}" in
		0) ;;
		1)
			refresh_python_flag=' --refresh-python'
			log 'Forcing Python dependency refresh in the Debian guest.'
			;;
		*) die 'INSTALL_ALL_REFRESH_PYTHON must be 0 or 1.' ;;
	esac
	log 'Installing or fast-validating the complete test toolchain inside Debian.'
	local command="cd '$REMOTE_ROOT' && PATH=\"\$HOME/.local/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\" bash ./install_all.sh --yes --runtime docker --skip-vm${refresh_python_flag}"
	run_ssh_logged "$command" || die "Guest dependency installation failed; see $RUN_LOG."

	# Docker is needed by the repository's Quarkus tests. Make it reachable from
	# the ordinary SSH login, then open a fresh SSH connection to pick up groups.
	ssh_guest "sudo -n usermod -aG docker '$VM_USER'" \
		|| die 'Could not grant the guest test account access to the Docker group.'
	ssh_guest 'sudo -n systemctl enable --now docker || sudo -n service docker start' \
		|| die 'Could not start Docker inside the Debian guest.'
	local attempt
	for ((attempt = 0; attempt < 24; attempt++)); do
		if ssh_guest 'PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:$PATH; export PATH; docker info >/dev/null 2>&1'; then
			log 'Docker daemon is reachable by the guest test account.'
			return 0
		fi
		sleep 5
	done
	diagnose_guest_docker
	die "Docker is not reachable from the guest test account; see $RUN_LOG for guest diagnostics. Quarkus container-backed suites cannot run."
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
	local rerun_flag=''
	if ((CODEXION_TESTER_STAGED)); then
		env_prefix+=" CODEXION_TESTER='$REMOTE_EXTERNAL_DIR/codexion/codexion_tester'"
	fi
	if ((PISCINE_PYTHON_TESTER_STAGED)); then
		env_prefix+=" PISCINE_PYTHON_TESTER='$REMOTE_EXTERNAL_DIR/piscine_python'"
	fi
	if ((RERUN_ALL)); then
		rerun_flag=' --rerun-all'
		log 'MY42_TEST_VM_RERUN_ALL=1: forcing every suite to run despite cached successes.'
	elif ((HOST_CACHE_RESTORED)); then
		log "Reusing unchanged successful suites from the host cache at $HOST_CACHE_SOURCE_FILE."
	else
		log "No host cache was restored from $HOST_RUN_CACHE_FILE; any compatible guest cache will be used and copied to the shared host cache after this run."
	fi
	local command="cd '$REMOTE_ROOT' && umask 077 && XDG_CACHE_HOME='$REMOTE_CACHE_HOME' PATH=\"\$HOME/.local/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"${env_prefix} bash ./run_all_test.sh --with-vm --with-quarkus --with-external --strict-skips${rerun_flag}"
	log 'Running all repository suites, including Born2BeRoot VM tests, Quarkus modules, the bundled Piscine Python checker, and any configured Codexion checker.'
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
	log 'Downloading all per-suite project logs from the guest before shutting the VM down.'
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
		log "All per-suite logs archived on the host: $RUN_DIR/suite-logs.tar.gz"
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
	if [[ "$VM_BACKEND" == qemu ]]; then
		state="$(vm_state)"
		case "$state" in
			poweroff) return 0 ;;
			invalid) warn 'QEMU VM PID identity is invalid; leaving its process and disk untouched.'; return 1 ;;
		esac
		log "Shutting down QEMU VM '$VM_NAME' (the guest disk and installed dependencies are retained)."
		ssh_guest 'sudo -n systemctl poweroff' >/dev/null 2>&1 || true
		for ((attempt = 0; attempt < 30; attempt++)); do
			state="$(vm_state)"
			[[ "$state" == poweroff ]] && return 0
			sleep 2
		done
		qemu_stop 0 || warn "The QEMU VM remains running; shut it down before removing it with MY42_TEST_VM_BACKEND=qemu ./scripts/run_tests_virtualbox.sh --destroy."
		return 0
	fi
	[[ -n "$VBOX_BIN" ]] || return 0
	if ((VBOX_SESSION_BLOCKED)); then
		warn 'VirtualBox access is blocked; leaving the VM and its session untouched.'
		return 1
	fi
	if ((!VBOX_VM_STARTED_THIS_RUN)); then
		log "Leaving VM '$VM_NAME' running because this run did not start its VirtualBox session."
		return 0
	fi
	state="$(vm_state)"
	case "$state" in
		poweroff|aborted)
			set_vm_disk_first_boot_order || warn 'Could not safely set the VM boot order during cleanup.'
			return 0
			;;
		running) ;;
		unknown|'')
			VBOX_SESSION_BLOCKED=1
			warn "$(vbox_state_unavailable_diagnostic)"
			return 1
			;;
		*)
			VBOX_SESSION_BLOCKED=1
			warn "VM '$VM_NAME' is in state '$state'; cleanup will not change its power or boot order."
			return 1
			;;
	esac
	log "Shutting down VM '$VM_NAME' (the VM disk and installed dependencies are retained)."
	ssh_guest 'sudo -n systemctl poweroff' >/dev/null 2>&1 || true
	for ((attempt = 0; attempt < 30; attempt++)); do
		state="$(vm_state)"
		case "$state" in
			poweroff|aborted)
				set_vm_disk_first_boot_order || warn 'Could not safely set the VM boot order after shutdown.'
				return 0
				;;
			running|stopping) sleep 2 ;;
			unknown|'')
				VBOX_SESSION_BLOCKED=1
				warn "$(vbox_state_unavailable_diagnostic)"
				return 1
				;;
			*)
				VBOX_SESSION_BLOCKED=1
				warn "VM '$VM_NAME' entered state '$state' while shutting down; leaving it untouched."
				return 1
				;;
		esac
	done
	if ((VBOX_SESSION_BLOCKED)); then return 1; fi
	if ! vbox_try controlvm "$VM_NAME" acpipowerbutton; then
		if ((VBOX_SESSION_LOCKED)); then
			warn "$(vbox_session_lock_diagnostic)"
		else
			warn 'Could not request a VirtualBox ACPI shutdown; leaving the VM running.'
		fi
		return 1
	fi
	for ((attempt = 0; attempt < 15; attempt++)); do
		state="$(vm_state)"
		case "$state" in
			poweroff|aborted)
				set_vm_disk_first_boot_order || warn 'Could not safely set the VM boot order after shutdown.'
				return 0
				;;
			running|stopping) sleep 2 ;;
			unknown|'')
				VBOX_SESSION_BLOCKED=1
				warn "$(vbox_state_unavailable_diagnostic)"
				return 1
				;;
			*)
				VBOX_SESSION_BLOCKED=1
				warn "VM '$VM_NAME' entered state '$state' while shutting down; leaving it untouched."
				return 1
				;;
		esac
	done
	warn "The VM remains running; shut it down in VirtualBox when convenient."
}

cleanup() {
	local exit_code=$? state
	trap - EXIT
	if [[ "$VM_BACKEND" == qemu ]]; then
		if ((VM_CREATED_THIS_RUN && ! VM_PROVISION_COMPLETE && ! KEEP_FAILED_VM)); then
			if qemu_stop 1; then
				rm -rf -- "$QEMU_INSTALLER_DIR" "$VM_STORAGE_DIR"
				rm -f -- "$VM_UUID_FILE" "$VM_READY_FILE" "$SSH_PORT_FILE" "$GUEST_PASSWORD_FILE" "$QEMU_INSTALLING_FILE" "$QEMU_INSTALL_DONE_FILE"
				log "Removed incomplete QEMU VM '$VM_NAME' after the setup failure; the verified Debian ISO and run logs were retained."
			else
				warn "Could not stop the incomplete QEMU VM '$VM_NAME'; disk, ownership metadata, and credentials were kept under $STATE_DIR."
			fi
		elif ((VM_CREATED_THIS_RUN && KEEP_FAILED_VM)); then
			if qemu_stop 1; then rm -rf -- "$QEMU_INSTALLER_DIR"; fi
			warn "Keeping incomplete QEMU VM '$VM_NAME' for diagnosis; rerun with MY42_TEST_VM_BACKEND=qemu to resume it or use that setting with --destroy to remove it."
		elif ((VM_PROVISION_COMPLETE)); then
			# A completed install no longer needs any private installer initrd.
			rm -rf -- "$QEMU_INSTALLER_DIR"
		fi
	else
		if ((VBOX_SESSION_BLOCKED)); then
			warn 'Skipping VirtualBox cleanup, guest access, cache synchronization, and power changes to preserve the existing VM session.'
		elif ((VM_CREATED_THIS_RUN && ! VM_PROVISION_COMPLETE && ! KEEP_FAILED_VM)); then
			if [[ -z "$VBOX_BIN" ]]; then
				warn "Could not clean up incomplete VM '$VM_NAME' because VBoxManage is unavailable; inspect $STATE_DIR."
			else
				state="$(vm_state)"
				case "$state" in
					poweroff|aborted) ;;
					running)
						if ! vbox_try controlvm "$VM_NAME" poweroff; then
							VBOX_SESSION_BLOCKED=1
							if ((VBOX_SESSION_LOCKED)); then
								warn "$(vbox_session_lock_diagnostic)"
							else
								warn "Could not stop incomplete VM '$VM_NAME'; leaving its files and ownership metadata intact."
							fi
						fi
						;;
					unknown|'')
						VBOX_SESSION_BLOCKED=1
						warn "$(vbox_state_unavailable_diagnostic)"
						;;
					*)
						VBOX_SESSION_BLOCKED=1
						warn "VM '$VM_NAME' is in state '$state'; leaving it registered and untouched."
						;;
				esac
				if ((!VBOX_SESSION_BLOCKED)); then
					if vbox_try unregistervm "$VM_NAME" --delete; then
						rm -f -- "$VM_UUID_FILE" "$VM_READY_FILE" "$SSH_PORT_FILE" "$GUEST_PASSWORD_FILE"
						log "Removed incomplete VM '$VM_NAME' after the setup failure; the verified Debian ISO and run logs were retained."
					else
						if ((VBOX_SESSION_LOCKED)); then
							warn "$(vbox_session_lock_diagnostic)"
						else
							warn "Could not unregister incomplete VM '$VM_NAME'; ownership metadata and guest credentials were kept under $STATE_DIR so --destroy can retry."
						fi
					fi
				fi
			fi
		elif ((VM_CREATED_THIS_RUN && KEEP_FAILED_VM)); then
			if [[ -n "$VBOX_BIN" ]]; then
				state="$(vm_state)"
				case "$state" in
					running)
						if ! vbox_try controlvm "$VM_NAME" poweroff; then
							VBOX_SESSION_BLOCKED=1
							if ((VBOX_SESSION_LOCKED)); then
								warn "$(vbox_session_lock_diagnostic)"
							else
								warn "Could not power off the incomplete VM '$VM_NAME'; leaving it for diagnosis."
							fi
						fi
						;;
					poweroff|aborted) ;;
					unknown|'')
						VBOX_SESSION_BLOCKED=1
						warn "$(vbox_state_unavailable_diagnostic)"
						;;
					*)
						VBOX_SESSION_BLOCKED=1
						warn "VM '$VM_NAME' is in state '$state'; leaving it untouched for diagnosis."
						;;
				esac
			fi
			warn "Keeping the incomplete managed VM '$VM_NAME' for diagnosis; rerun this script to resume it or use --destroy to remove it."
		fi
	fi
	if ((VM_PROVISION_COMPLETE && GUEST_SSH_READY && ! CACHE_SYNC_ATTEMPTED && ! VBOX_SESSION_BLOCKED)); then
		sync_suite_cache_from_guest
	fi
	if ((VM_PROVISION_COMPLETE && GUEST_SSH_READY)); then
		if [[ "$VM_BACKEND" == virtualbox ]] && ((VBOX_SESSION_BLOCKED)); then
			warn 'Skipping VM shutdown because its VirtualBox session is not safe to manage.'
		else
			shutdown_vm || true
		fi
	fi
	release_lock
	exit "$exit_code"
}

remove_managed_vm() {
	local state
	[[ -d "$STATE_DIR" && -s "$VM_UUID_FILE" ]] || die "No managed test VM was found under $STATE_DIR."
	check_managed_vm
	if [[ "$VM_BACKEND" == qemu ]]; then
		state="$(vm_state)"
		if [[ "$state" != poweroff ]]; then log "Stopping QEMU VM '$VM_NAME' before removal."; fi
		qemu_stop 0 || die "Could not stop the managed QEMU VM '$VM_NAME'; its disk was left in place."
		release_lock
		rm -rf -- "$VM_STORAGE_DIR"
		rm -f -- "$SSH_KEY" "$SSH_KEY.pub" "$GUEST_PASSWORD_FILE" \
			"$VM_UUID_FILE" "$VM_READY_FILE" "$SSH_PORT_FILE" "$QEMU_INSTALLING_FILE" "$QEMU_INSTALL_DONE_FILE"
		rmdir -- "$(dirname -- "$SSH_KEY")" 2>/dev/null || true
		rmdir -- "$VM_BASE" 2>/dev/null || true
		if ! rmdir -- "$STATE_DIR" 2>/dev/null; then
			warn "Left $STATE_DIR in place because it contains additional files or other managed VMs."
		fi
		log 'Managed QEMU/KVM VM and its guest credentials were removed. Debian ISO cache and run logs were kept.'
		return 0
	fi
	state="$(vm_state)"
	case "$state" in
		poweroff|aborted) ;;
		running|paused|saved)
			log "Stopping managed VM '$VM_NAME' before removal."
			run_vbox controlvm "$VM_NAME" poweroff \
				|| die "Could not stop managed VM '$VM_NAME'; it was not removed."
			state="$(vm_state)"
			[[ "$state" == poweroff || "$state" == aborted ]] \
				|| die "Managed VM '$VM_NAME' did not reach a powered-off state; it was not removed."
			;;
		unknown|'')
			VBOX_SESSION_BLOCKED=1
			die "$(vbox_state_unavailable_diagnostic)"
			;;
		*)
			VBOX_SESSION_BLOCKED=1
			die "Managed VM '$VM_NAME' is in state '$state'; refusing to remove it while that session state is unresolved."
			;;
	esac
	run_vbox unregistervm "$VM_NAME" --delete || die "Could not unregister/delete VM '$VM_NAME'."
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
	local backend_plan rerun_flag='' refresh_python_flag=''
	local codexion_plan='not configured (run ./install_all.sh --codexion-tester-only)'
	if [[ -n "$CODEXION_TESTER" ]]; then
		if [[ -f "$CODEXION_TESTER" && -r "$CODEXION_TESTER" ]]; then
			codexion_plan="configured: $CODEXION_TESTER"
		else
			codexion_plan="configured path is not readable: $CODEXION_TESTER"
		fi
	fi
	if ((RERUN_ALL)); then rerun_flag=' --rerun-all'; fi
	if [[ "${INSTALL_ALL_REFRESH_PYTHON:-0}" == 1 ]]; then refresh_python_flag=' --refresh-python'; fi
	if [[ "$VM_BACKEND" == qemu ]]; then
		backend_plan='QEMU/KVM: Debian unattended guest (qemu-system-x86_64 + qemu-img; /dev/kvm access required)'
	else
		backend_plan='VirtualBox: Debian unattended guest (VirtualBox 7+ on x86_64)'
	fi
	cat <<PLAN
[$LOG_TAG] Dry-run plan:
  Host:              no apt/sudo/package installation
  Backend:           $backend_plan
  VM name:           $VM_NAME
  Guest hostname:    $VM_FQDN
  VM storage:        $STATE_DIR
  Guest account:     $VM_USER (dedicated ed25519 SSH key, key-only SSH)
  Guest resources:   ${VM_RAM_MB} MiB RAM, $VM_CPUS vCPU, ${VM_DISK_MB} MiB dynamic disk
  Guest setup:       install_all.sh --yes --runtime docker --skip-vm$refresh_python_flag
  Test command:      run_all_test.sh --with-vm --with-quarkus --with-external --strict-skips$rerun_flag
  Host test cache:   $HOST_RUN_CACHE_FILE
  Guest test cache:  $REMOTE_RUN_CACHE_FILE (restored immediately after SSH starts)
  External checks:   Bundled Piscine Python checker; Codexion $codexion_plan
  Debian ISO cache:  $CACHE_DIR
  Results/logs:      $RESULTS_DIR
  Suite logs:        downloaded to <run>/suite-logs.tar.gz; temporary guest logs removed after copy
PLAN
}

main() {
	local state installing_marker done_marker
	if ((DRY_RUN)); then
		print_dry_run
		return 0
	fi
	ensure_backend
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
		if [[ ! -s "$VM_READY_FILE" ]]; then
			warn 'Resuming a previously interrupted unattended Debian installation or first boot.'
			VM_CREATED_THIS_RUN=1
		else
			VM_PROVISION_COMPLETE=1
			log "Reusing managed Debian VM '$VM_NAME'."
		fi
		[[ -s "$SSH_PORT_FILE" ]] || die "SSH forwarding port is missing: $SSH_PORT_FILE"
	else
		if [[ "$VM_BACKEND" == virtualbox ]] && "$VBOX_BIN" showvminfo "$VM_NAME" >/dev/null 2>&1; then
			die "A VirtualBox VM named '$VM_NAME' exists but has no ownership marker in $STATE_DIR; refusing to touch it. Set MY42_TEST_VM_NAME to another name."
		fi
		if [[ "$VM_BACKEND" == virtualbox ]]; then find_preseed_template; fi
		make_guest_password
		download_debian_iso
		create_vm
	fi

	ensure_port_forwarding
	if [[ "$VM_BACKEND" == qemu ]]; then
		if [[ ! -s "$VM_READY_FILE" ]]; then
			state="$(qemu_vm_state)"
			installing_marker=''
			done_marker=''
			[[ ! -s "$QEMU_INSTALLING_FILE" ]] || installing_marker="$(<"$QEMU_INSTALLING_FILE")"
			[[ ! -s "$QEMU_INSTALL_DONE_FILE" ]] || done_marker="$(<"$QEMU_INSTALL_DONE_FILE")"
			[[ -z "$installing_marker" || "$installing_marker" == "$(<"$VM_UUID_FILE")" ]] \
				|| die 'QEMU installer-stage marker does not match the managed VM identity.'
			[[ -z "$done_marker" || "$done_marker" == "$(<"$VM_UUID_FILE")" ]] \
				|| die 'QEMU installer-complete marker does not match the managed VM identity.'
			if [[ "$state" == running || "$state" == starting || "$state" == paused ]]; then
				if [[ -n "$installing_marker" ]]; then
					[[ "$state" != paused ]] || qmp_command cont >/dev/null || die 'Could not resume the paused QEMU installer.'
					wait_for_qemu_installer_reboot
				elif [[ -n "$done_marker" ]]; then
					log 'Resuming the installed QEMU guest first boot.'
				else
					die "QEMU VM '$VM_NAME' is running without an installer-stage or completion marker; refusing to guess its boot state."
				fi
			elif [[ "$state" == poweroff ]]; then
				if [[ -n "$done_marker" ]]; then
					log 'The Debian installer already completed; starting the guest from its virtual disk.'
				else
					[[ -n "$ISO_PATH" ]] || download_debian_iso
					start_qemu_installer
					wait_for_qemu_installer_reboot
				fi
			else
				die "Unsupported QEMU VM state '$state' before first boot."
			fi
		fi
		start_vm_if_needed
	else
		if ! set_vm_disk_first_boot_order; then
			if ((VBOX_SESSION_LOCKED)); then
				die "$(vbox_session_lock_diagnostic)"
			fi
			die "Could not verify that VirtualBox VM '$VM_NAME' is safe to start; no SSH or cache synchronization will be attempted."
		fi
		start_vm_if_needed
	fi
	wait_for_ssh
	sync_suite_cache_to_guest

	copy_repository
	install_guest_dependencies

	local test_rc=0
	if run_all_suites; then
		test_rc=0
	else
		test_rc=$?
	fi
	sync_suite_cache_from_guest
	fetch_suite_logs
	if ((test_rc == 0)); then
		log 'Aggregate test runner completed with exit code 0.'
	else
		warn "Aggregate test runner returned exit code $test_rc."
	fi
	log "Host-side run log: $RUN_LOG"
	log "Managed VM: $VM_NAME (powered off after this run; remove with MY42_TEST_VM_BACKEND=$VM_BACKEND ./scripts/run_tests_virtualbox.sh --destroy)."
	return "$test_rc"
}

trap cleanup EXIT
main "$@"
