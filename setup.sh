#!/usr/bin/env bash
# =============================================================================
# setup.sh — repository host setup/orchestrator
#
# Targets Debian/Ubuntu Linux. It chooses exactly one VM provider per run in
# this order: QEMU, VirtualBox, libvirt/virt-install, then other detected
# providers. For containers it uses Docker only when the current user can reach
# its daemon; otherwise it selects rootless Podman as the fallback. It never
# creates the Born2beRoot VM on more than one provider.
#
# By default this is a read-only inventory. Use --install to install host and
# project requirements; --vm --iso ... to create/start the one Born2beRoot VM;
# --containers to inspect the one chosen container runtime; or --all to install
# everything and check containers (and create the VM only if --iso is supplied).
# Container stacks are not started automatically: their ports, credentials and
# persistence are project-specific and some stacks conflict on ports 80/443.
# =============================================================================

set -Eeuo pipefail

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"
VM_CONFIG="$ROOT_DIR/born2beroot/config/vm.conf"
[[ -r "$VM_CONFIG" ]] || { printf 'Missing VM configuration: %s\n' "$VM_CONFIG" >&2; exit 1; }
# shellcheck disable=SC1090
. "$VM_CONFIG"

VM_NAME="${VM_HOSTNAME:-jojo8356}"
VM_MEM_MB="${VM_RAM_MB:-2048}"
VM_VCPUS="${VM_VCPUS:-1}"
VM_DISK_GB="${VM_DISK_GB:-20}"
VM_SSH_PORT="${SSH_PORT:-4242}"
VM_DATA_ROOT="${XDG_DATA_HOME:-$HOME/.local/share}/my_42_cursus/vms"

DRY_RUN=0
ASSUME_YES=0
DO_INSTALL=0
DO_VM=0
DO_CONTAINERS=0
ISO_PATH=''

log()  { printf '\033[36m[setup]\033[0m %s\n' "$*"; }
warn() { printf '\033[33m[setup] WARN:\033[0m %s\n' "$*" >&2; }
die()  { printf '\033[31m[setup] ERROR:\033[0m %s\n' "$*" >&2; exit 1; }

usage() {
	cat <<'USAGE'
Usage: ./setup.sh [options]

Default (no options): detect and report available providers without changing anything.

Actions:
  --check                 Read-only host/provider inventory
  --install               Run ./install_all.sh
  --vm                    Create or start the single Born2beRoot VM
  --containers            Check container runtime/Compose/Kubernetes readiness
  --all                   Install requirements and check containers; with --iso,
                          also create/start the Born2beRoot VM

Options:
  --iso PATH              Debian 12 netinst ISO for a new Born2beRoot VM
  --name NAME             VM name (default from born2beroot/config/vm.conf)
  --dry-run               Print planned changes; never install or create a VM
  --yes                   Approve package installation without a prompt
  -h, --help              Show this help

When --install/--all is used and Docker is installed but inaccessible, the
script asks whether you have root or docker-group access; answering no selects
rootless Podman. In that fallback case, --yes, --dry-run and non-interactive
runs select Podman automatically.

VM provider selection (one provider only): QEMU > VirtualBox > libvirt > other
detected tools. Container selection: Docker reachable by this user, otherwise
rootless Podman (installed as the fallback when --install is used).
The QEMU VM image and setup ownership marker live outside the Git checkout at
$HOME/.local/share/my_42_cursus/vms/<name>/.

A Born2beRoot VM boots a Debian installer ISO and still requires manual
partitioning with the project's encrypted-LVM layout. This script does not
install Debian unattended. It also does not launch Inception, ft_services or
ft_transcendence automatically; use each project's documented deployment steps.
USAGE
}

while (($#)); do
	case "$1" in
		--check) ;;
		--install) DO_INSTALL=1 ;;
		--vm) DO_VM=1 ;;
		--containers) DO_CONTAINERS=1 ;;
		--all) DO_INSTALL=1; DO_CONTAINERS=1 ;;
		--iso)
			(($# >= 2)) || die '--iso requires a path.'
			ISO_PATH="$2"
			shift
			;;
		--name)
			(($# >= 2)) || die '--name requires a VM name.'
			VM_NAME="$2"
			shift
			;;
		--dry-run) DRY_RUN=1 ;;
		--yes) ASSUME_YES=1 ;;
		-h|--help) usage; exit 0 ;;
		*) die "Unknown option: $1 (use --help)." ;;
	esac
	shift
done

if [[ $DO_INSTALL -eq 0 && $DO_VM -eq 0 && $DO_CONTAINERS -eq 0 ]]; then
	# No action requested: deliberately default to a safe, read-only check.
	DO_CONTAINERS=1
fi

if [[ ! -r /etc/os-release ]]; then
	die 'Cannot identify this host: /etc/os-release is missing.'
fi
# shellcheck disable=SC1091
. /etc/os-release
case "${ID:-}" in
	debian|ubuntu) ;;
	*) die "Unsupported host '${PRETTY_NAME:-${ID:-unknown}}'. This setup script supports Debian and Ubuntu only." ;;
esac
command -v apt-get >/dev/null 2>&1 || die 'apt-get was not found.'

qemu_binary_for_host() {
	case "$(uname -m)" in
		x86_64|amd64)
			command -v qemu-system-x86_64 || command -v qemu-system-x || true
			;;
		aarch64|arm64)
			command -v qemu-system-aarch64 || command -v qemu-system-arm || true
			;;
		*)
			command -v qemu-system-x86_64 || command -v qemu-system-aarch64 || true
			;;
	esac
}

hypervisor_available() {
	local provider="$1"
	case "$provider" in
		qemu) [[ -n "$(qemu_binary_for_host)" ]] ;;
		virtualbox) command -v VBoxManage >/dev/null 2>&1 || command -v vboxmanage >/dev/null 2>&1 ;;
		libvirt) command -v virt-install >/dev/null 2>&1 && command -v virsh >/dev/null 2>&1 ;;
		multipass) command -v multipass >/dev/null 2>&1 ;;
		vmware) command -v vmrun >/dev/null 2>&1 ;;
		parallels) command -v prlctl >/dev/null 2>&1 ;;
		utm) command -v utmctl >/dev/null 2>&1 ;;
		*) return 1 ;;
	esac
}

declare -a AVAILABLE_HYPERVISORS=()
SELECTED_HYPERVISOR='none'
detect_hypervisors() {
	local provider
	AVAILABLE_HYPERVISORS=()
	for provider in qemu virtualbox libvirt multipass vmware parallels utm; do
		if hypervisor_available "$provider"; then
			AVAILABLE_HYPERVISORS+=("$provider")
		fi
	done
	if ((${#AVAILABLE_HYPERVISORS[@]})); then
		# The array is ordered to enforce QEMU > VirtualBox > other providers.
		SELECTED_HYPERVISOR="${AVAILABLE_HYPERVISORS[0]}"
	else
		SELECTED_HYPERVISOR='none'
	fi
}

runtime_usable() {
	case "$1" in
		docker) command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1 ;;
		podman) command -v podman >/dev/null 2>&1 && podman info >/dev/null 2>&1 ;;
		*) return 1 ;;
	esac
}

SELECTED_RUNTIME='none'
RUNTIME_FALLBACK_REASON=''
detect_container_runtime() {
	RUNTIME_FALLBACK_REASON=''
	# Docker is preferred only if this user can reach its daemon. A Docker
	# CLI that requires root access is not usable here, so select rootless
	# Podman—even if it must be installed by the requested --install action.
	if command -v docker >/dev/null 2>&1; then
		if runtime_usable docker; then
			SELECTED_RUNTIME='docker'
			return 0
		fi
		SELECTED_RUNTIME='podman'
		RUNTIME_FALLBACK_REASON='Docker is installed but its daemon is not accessible to this user (permissions or service); Podman is the automatic fallback.'
	elif command -v podman >/dev/null 2>&1; then
		SELECTED_RUNTIME='podman'
	else
		SELECTED_RUNTIME='none'
	fi
}

format_list() {
	local IFS=', '
	printf '%s' "$*"
}

print_inventory() {
	detect_hypervisors
	detect_container_runtime
	local available='none'
	if ((${#AVAILABLE_HYPERVISORS[@]})); then
		available="$(format_list "${AVAILABLE_HYPERVISORS[@]}")"
	fi
	log "Host: ${PRETTY_NAME:-Debian/Ubuntu Linux}"
	log "Hypervisors detected (priority order): $available"
	if [[ "$SELECTED_HYPERVISOR" == none ]]; then
		warn 'No supported hypervisor is installed. ./install_all.sh installs QEMU if no provider is detected.'
	else
		log "Selected hypervisor for this run: $SELECTED_HYPERVISOR"
		case "$SELECTED_HYPERVISOR" in
			multipass|vmware|parallels|utm)
				warn "$SELECTED_HYPERVISOR is detected, but its current integration cannot boot the required manual Debian installer/encrypted-LVM VM; ./install_all.sh will add QEMU if no ISO-capable provider is present."
				;;
		esac
	fi
	if [[ "$SELECTED_RUNTIME" == none ]]; then
		warn 'Neither Docker nor Podman is installed. ./install_all.sh installs one runtime (Docker by default).'
	else
		log "Selected container runtime for this run: $SELECTED_RUNTIME"
		[[ -z "$RUNTIME_FALLBACK_REASON" ]] || warn "$RUNTIME_FALLBACK_REASON"
		if ! command -v "$SELECTED_RUNTIME" >/dev/null 2>&1; then
			warn "$SELECTED_RUNTIME is not installed yet; ./setup.sh --install will install the selected fallback."
		fi
	fi
}

COMPOSE_AVAILABLE=0
COMPOSE_COMMAND=''
check_compose() {
	COMPOSE_AVAILABLE=0
	COMPOSE_COMMAND=''
	case "$SELECTED_RUNTIME" in
		docker)
			if docker compose version >/dev/null 2>&1; then
				COMPOSE_AVAILABLE=1
				COMPOSE_COMMAND='docker compose'
				log 'Docker Compose plugin: available.'
			elif command -v docker-compose >/dev/null 2>&1; then
				COMPOSE_AVAILABLE=1
				COMPOSE_COMMAND='docker-compose'
				warn 'Only standalone docker-compose is available; pass COMPOSE=docker-compose to Makefiles that default to the Compose v2 plugin.'
			else
				warn 'Docker Compose is not available.'
			fi
			;;
		podman)
			if podman compose version >/dev/null 2>&1; then
				COMPOSE_AVAILABLE=1
				COMPOSE_COMMAND='podman compose'
				log 'Podman Compose provider: available.'
			elif command -v podman-compose >/dev/null 2>&1; then
				COMPOSE_AVAILABLE=1
				COMPOSE_COMMAND='podman-compose'
				log 'podman-compose: available.'
			else
				warn 'No Podman Compose provider is installed.'
			fi
			;;
		none) ;;
	esac
}

check_container_projects() {
	log 'Containerized/dependent project readiness (no services are started):'
	if [[ "$SELECTED_RUNTIME" == none ]]; then
		warn 'Inception, ft_transcendence, ft_services and Quarkus Dev Services need a container runtime.'
		return 0
	fi

	if ! command -v "$SELECTED_RUNTIME" >/dev/null 2>&1; then
		warn "$SELECTED_RUNTIME is selected but not installed; run ./setup.sh --install to install it."
	elif runtime_usable "$SELECTED_RUNTIME"; then
		log "$SELECTED_RUNTIME daemon/API: reachable."
	else
		warn "$SELECTED_RUNTIME is installed but its daemon/API is not reachable; start it or fix user permissions."
	fi
	check_compose
	if command -v minikube >/dev/null 2>&1; then
		log 'minikube: installed.'
	else
		warn 'minikube: missing (install_all.sh installs it for ft_services).'
	fi
	if command -v kubectl >/dev/null 2>&1; then
		log 'kubectl: installed.'
	else
		warn 'kubectl: missing (install_all.sh installs it for ft_services).'
	fi

	case "$SELECTED_RUNTIME" in
		docker)
			if [[ $COMPOSE_AVAILABLE -eq 1 ]]; then
				log "Compose command available: $COMPOSE_COMMAND."
				log 'Inception and ft_transcendence can use the selected Docker Compose runtime.'
			fi
			log 'ft_services and Quarkus PostgreSQL Dev Services use Docker-compatible workflows.'
			;;
		podman)
			if [[ $COMPOSE_AVAILABLE -eq 1 ]]; then
				log "Compose command available: $COMPOSE_COMMAND."
				log 'ft_transcendence can use a compatible Podman Compose provider.'
			fi
			warn 'Inception uses Docker secrets; validate Podman Compose support before deployment.'
			log 'ft_services uses minikube with the Podman driver when CONTAINER_ENGINE=podman is passed.'
			warn 'Quarkus Dev Services with Podman may require a Docker-compatible Podman socket.'
			;;
	esac
}

vm_dir_for_name() {
	printf '%s/%s' "$VM_DATA_ROOT" "$VM_NAME"
}

vm_owner_file() {
	printf '%s/provider' "$(vm_dir_for_name)"
}

qemu_disk_for_name() {
	printf '%s/%s.qcow2' "$(vm_dir_for_name)" "$VM_NAME"
}

valid_vm_name() {
	[[ "$VM_NAME" =~ ^[A-Za-z0-9][A-Za-z0-9._-]*$ ]]
}

external_vm_artifact_exists() {
	local vbox_dir="$HOME/VirtualBox VMs/$VM_NAME"
	local candidate
	for candidate in "$vbox_dir"/*.vbox "$vbox_dir"/*.vdi \
		"$HOME/$VM_NAME.qcow2" "$ROOT_DIR/born2beroot/$VM_NAME.qcow2" \
		"/var/lib/libvirt/images/$VM_NAME.qcow2"; do
		[[ -e "$candidate" ]] && return 0
	done
	return 1
}

provider_vm_exists() {
	case "$1" in
		qemu) [[ -f "$(qemu_disk_for_name)" ]] ;;
		virtualbox)
			local vbox_bin
			vbox_bin="$(command -v VBoxManage || command -v vboxmanage || true)"
			[[ -n "$vbox_bin" ]] && "$vbox_bin" showvminfo "$VM_NAME" >/dev/null 2>&1
			;;
		libvirt) virsh dominfo "$VM_NAME" >/dev/null 2>&1 ;;
		multipass) multipass info "$VM_NAME" >/dev/null 2>&1 ;;
		*) return 1 ;;
	esac
}

record_vm_owner() {
	local provider="$1"
	local vm_dir temp_file
	vm_dir="$(vm_dir_for_name)"
	mkdir -p -- "$vm_dir"
	temp_file="$vm_dir/.provider.$$"
	printf '%s\n' "$provider" > "$temp_file"
	mv -f -- "$temp_file" "$(vm_owner_file)"
	printf '%s\n' "$ISO_PATH" > "$vm_dir/installer-iso.path"
}

VM_LOCK_DIR=''
cleanup_vm_lock() {
	if [[ -n "$VM_LOCK_DIR" && -d "$VM_LOCK_DIR" ]]; then
		rmdir -- "$VM_LOCK_DIR" 2>/dev/null || true
	fi
}
trap cleanup_vm_lock EXIT

start_existing_vm() {
	local provider="$1"
	log "Starting existing VM '$VM_NAME' with its recorded provider '$provider'; no new VM will be created."
	case "$provider" in
		qemu)
			local qemu_bin qemu_disk machine net_device firmware
			qemu_bin="$(qemu_binary_for_host)"
			qemu_disk="$(qemu_disk_for_name)"
			[[ -n "$qemu_bin" && -f "$qemu_disk" ]] || die 'Recorded QEMU VM files are missing.'
			machine='q35'
			net_device='e1000'
			firmware=''
			case "$(uname -m)" in
				aarch64|arm64)
					machine='virt'
					net_device='virtio-net-device'
					for candidate in /usr/share/AAVMF/AAVMF_CODE.fd /usr/share/qemu-efi-aarch64/QEMU_EFI.fd /usr/share/edk2/aarch64/QEMU_EFI.fd; do
						if [[ -r "$candidate" ]]; then firmware="$candidate"; break; fi
					done
					[[ -n "$firmware" ]] || die 'AArch64 QEMU EFI firmware was not found; install qemu-efi-aarch64.'
					;;
			esac
			local -a args=(-name "$VM_NAME" -machine "$machine" -m "$VM_MEM_MB" -smp "$VM_VCPUS"
				-drive "file=$qemu_disk,if=virtio,format=qcow2"
				-netdev "user,id=net0,hostfwd=tcp:127.0.0.1:${VM_SSH_PORT}-:${VM_SSH_PORT}"
				-device "$net_device,netdev=net0" -monitor stdio)
			if [[ -n "$ISO_PATH" && -f "$ISO_PATH" ]]; then
				args+=(-cdrom "$(readlink -f -- "$ISO_PATH")" -boot order=d)
			else
				args+=(-boot order=c)
			fi
			if [[ -c /dev/kvm && -r /dev/kvm && -w /dev/kvm ]]; then
					args+=(-accel kvm -cpu host)
				else
					args+=(-accel tcg,thread=multi -cpu max)
				fi
				[[ -n "$firmware" ]] && args+=(-bios "$firmware")
				if [[ -n "${DISPLAY:-}${WAYLAND_DISPLAY:-}" ]]; then
					args+=(-display gtk)
				else
					args+=(-display none -vnc 127.0.0.1:1)
					log 'No desktop display detected; QEMU VNC is listening on 127.0.0.1:5901.'
				fi
			"$qemu_bin" "${args[@]}"
			;;
		virtualbox)
			local vbox_bin
			vbox_bin="$(command -v VBoxManage || command -v vboxmanage || true)"
			[[ -n "$vbox_bin" ]] || die 'VBoxManage is missing.'
			"$vbox_bin" startvm "$VM_NAME" --type gui
			;;
		libvirt)
			virsh start "$VM_NAME"
			if command -v virt-viewer >/dev/null 2>&1; then
				virt-viewer "$VM_NAME" >/dev/null 2>&1 &
			else
				log "Connect with 'virsh console $VM_NAME' or install virt-viewer for the graphical installer."
			fi
			;;
		multipass) multipass start "$VM_NAME" ;;
		*) die "Cannot start an existing VM recorded under unsupported provider '$provider'." ;;
	esac
}

create_qemu_vm() {
	local qemu_bin qemu_img qemu_disk vm_dir machine net_device firmware accel
	qemu_bin="$(qemu_binary_for_host)"
	qemu_img="$(command -v qemu-img || true)"
	[[ -n "$qemu_bin" ]] || die 'QEMU system emulator is not installed.'
	[[ -n "$qemu_img" ]] || die 'qemu-img is missing; install qemu-utils.'
	machine='q35'
	net_device='e1000'
	firmware=''
	case "$(uname -m)" in
		aarch64|arm64)
			machine='virt'
			net_device='virtio-net-device'
			for candidate in /usr/share/AAVMF/AAVMF_CODE.fd /usr/share/qemu-efi-aarch64/QEMU_EFI.fd /usr/share/edk2/aarch64/QEMU_EFI.fd; do
				if [[ -r "$candidate" ]]; then firmware="$candidate"; break; fi
			done
			[[ -n "$firmware" ]] || die 'AArch64 QEMU EFI firmware was not found; install qemu-efi-aarch64.'
			;;
	esac
	vm_dir="$(vm_dir_for_name)"
	qemu_disk="$(qemu_disk_for_name)"
	mkdir -p -- "$vm_dir"
	[[ ! -e "$qemu_disk" ]] || die "Refusing to overwrite existing VM disk: $qemu_disk"
	"$qemu_img" create -f qcow2 "$qemu_disk" "${VM_DISK_GB}G"
	record_vm_owner qemu

	local -a args=(-name "$VM_NAME" -machine "$machine" -m "$VM_MEM_MB" -smp "$VM_VCPUS"
		-drive "file=$qemu_disk,if=virtio,format=qcow2" -cdrom "$ISO_PATH" -boot order=d
		-netdev "user,id=net0,hostfwd=tcp:127.0.0.1:${VM_SSH_PORT}-:${VM_SSH_PORT}"
		-device "$net_device,netdev=net0" -monitor stdio)
	if [[ -c /dev/kvm && -r /dev/kvm && -w /dev/kvm ]]; then
		args+=(-accel kvm -cpu host)
		accel='KVM'
	else
		args+=(-accel tcg,thread=multi -cpu max)
		accel='software emulation (TCG)'
		warn 'KVM is unavailable to this user; QEMU will use slower software emulation.'
	fi
	[[ -n "$firmware" ]] && args+=(-bios "$firmware")
	if [[ -n "${DISPLAY:-}${WAYLAND_DISPLAY:-}" ]]; then
		args+=(-display gtk)
	else
		args+=(-display none -vnc 127.0.0.1:1)
		log 'No desktop display detected; QEMU VNC is listening on 127.0.0.1:5901.'
	fi

	log "Created '$VM_NAME' on QEMU ($VM_MEM_MB MiB RAM, $VM_VCPUS vCPU, ${VM_DISK_GB} GiB disk, $accel)."
	log 'Install Debian interactively; use the Born2beRoot encrypted-LVM partition layout documented in born2beroot/config/partitions.layout.'
	log "SSH host forwarding is configured on 127.0.0.1:${VM_SSH_PORT}; enable SSH on that port inside the guest after setup."
	"$qemu_bin" "${args[@]}"
}

create_virtualbox_vm() {
	local vbox_bin
	vbox_bin="$(command -v VBoxManage || command -v vboxmanage || true)"
	[[ -n "$vbox_bin" ]] || die 'VBoxManage is missing.'
	log "Creating '$VM_NAME' using VirtualBox only."
	record_vm_owner virtualbox
	"$ROOT_DIR/born2beroot/scripts/launch.sh" --provider virtualbox --iso "$ISO_PATH" \
		--name "$VM_NAME" --mem "$VM_MEM_MB" --disk "$VM_DISK_GB"
	"$vbox_bin" startvm "$VM_NAME" --type gui
}

create_libvirt_vm() {
	local vm_dir disk
	command -v virt-install >/dev/null 2>&1 || die 'virt-install is missing.'
	command -v virsh >/dev/null 2>&1 || die 'virsh is missing.'
	vm_dir="$(vm_dir_for_name)"
	disk="$vm_dir/$VM_NAME.qcow2"
	mkdir -p -- "$vm_dir"
	[[ ! -e "$disk" ]] || die "Refusing to overwrite existing VM disk: $disk"
	record_vm_owner libvirt
	virt-install --name "$VM_NAME" --memory "$VM_MEM_MB" --vcpus "$VM_VCPUS" \
		--disk "path=$disk,size=$VM_DISK_GB,format=qcow2,bus=virtio" \
		--cdrom "$ISO_PATH" --os-variant debian12 \
		--network network=default,model=virtio --graphics spice --noautoconsole
	log "Created '$VM_NAME' on libvirt only. Connect with virt-viewer '$VM_NAME' (if installed)."
}

create_or_start_vm() {
	local recorded_provider='' lock_path
	valid_vm_name || die "Invalid VM name '$VM_NAME'; use letters, digits, dot, underscore or hyphen."
	detect_hypervisors
	if [[ "$SELECTED_HYPERVISOR" == none && $DRY_RUN -eq 1 && $DO_INSTALL -eq 1 ]]; then
		SELECTED_HYPERVISOR='qemu'
		log 'Dry-run plan: install_all.sh would add QEMU because no VM provider is installed.'
	fi
	[[ "$SELECTED_HYPERVISOR" != none ]] || die 'No supported hypervisor is installed. Run ./install_all.sh or install QEMU/VirtualBox/libvirt first.'
	log "VM provider selected by priority: $SELECTED_HYPERVISOR (only this provider will be used)."

	if [[ $DRY_RUN -eq 1 ]]; then
		if [[ -n "$ISO_PATH" ]]; then
			log "Dry-run: would create/start one '$VM_NAME' Born2beRoot VM with $SELECTED_HYPERVISOR from $ISO_PATH."
		else
			log "Dry-run: would start the existing '$VM_NAME' VM if it is recorded on $SELECTED_HYPERVISOR; no new VM would be created."
		fi
		return 0
	fi

	mkdir -p -- "$VM_DATA_ROOT"
	lock_path="$VM_DATA_ROOT/.${VM_NAME}.lock"
	if ! mkdir -- "$lock_path" 2>/dev/null; then
		die "Another setup process holds $lock_path (or a stale lock remains)."
	fi
	VM_LOCK_DIR="$lock_path"

	if [[ -f "$(vm_owner_file)" ]]; then
		recorded_provider="$(<"$(vm_owner_file)")"
		[[ "$recorded_provider" == "$SELECTED_HYPERVISOR" ]] || \
			die "VM '$VM_NAME' is already owned by '$recorded_provider'; refusing to create a duplicate on '$SELECTED_HYPERVISOR'."
		start_existing_vm "$recorded_provider"
		return 0
	fi

	if provider_vm_exists "$SELECTED_HYPERVISOR"; then
		warn "A VM named '$VM_NAME' already exists on '$SELECTED_HYPERVISOR'; recording its owner and starting it instead of creating another."
		record_vm_owner "$SELECTED_HYPERVISOR"
		start_existing_vm "$SELECTED_HYPERVISOR"
		return 0
	fi
	if external_vm_artifact_exists; then
		die "VM artifacts for '$VM_NAME' already exist outside the selected provider. Refusing to create a duplicate; inspect the existing VM first."
	fi

	[[ -n "$ISO_PATH" ]] || die "No existing '$VM_NAME' VM was found. Supply --iso /path/to/debian-12-netinst.iso to create it."
	[[ -f "$ISO_PATH" ]] || die "ISO file not found: $ISO_PATH"
	case "$ISO_PATH" in
		*.iso|*.ISO) ;;
		*) warn "ISO path does not end in .iso: $ISO_PATH" ;;
	esac
	ISO_PATH="$(readlink -f -- "$ISO_PATH")"

	case "$SELECTED_HYPERVISOR" in
		qemu) create_qemu_vm ;;
		virtualbox) create_virtualbox_vm ;;
		libvirt) create_libvirt_vm ;;
		multipass|vmware|parallels|utm)
			die "'$SELECTED_HYPERVISOR' is detected but cannot create the required manual Debian ISO/encrypted-LVM VM through this orchestrator. No fallback hypervisor was used; install QEMU, VirtualBox or libvirt/virt-install."
			;;
		*) die "Unsupported selected hypervisor: $SELECTED_HYPERVISOR" ;;
	esac
}

run_installer() {
	local runtime_target
	local answer=''
	local -a args=()

	if [[ -n "$RUNTIME_FALLBACK_REASON" && $DRY_RUN -eq 0 \
		&& $ASSUME_YES -eq 0 && -t 0 ]]; then
		printf '[setup] Docker is installed but inaccessible. Do you have root or docker-group access to use it? [y/N] '
		IFS= read -r answer || answer=''
		case "${answer,,}" in
			y|yes|o|oui)
				SELECTED_RUNTIME='docker'
				log 'Docker selected by your answer; verify daemon/group access after installation.'
				;;
			*)
				SELECTED_RUNTIME='podman'
				log 'No Docker root/group access confirmed; proceeding with rootless Podman.'
				;;
		esac
	fi

	runtime_target="$SELECTED_RUNTIME"
	if [[ "$runtime_target" == none ]]; then runtime_target='docker'; fi
	args+=(--runtime "$runtime_target")
	[[ $ASSUME_YES -eq 1 ]] && args+=(--yes)
	[[ $DRY_RUN -eq 1 ]] && args+=(--dry-run)
	log "Running install_all.sh with the single selected runtime: $runtime_target."
	"$ROOT_DIR/install_all.sh" "${args[@]}"
	# Keep the runtime selected for this run instead of switching to a second
	# engine after installation (also makes --dry-run output deterministic).
	SELECTED_RUNTIME="$runtime_target"
}

main() {
	print_inventory
	if [[ $DO_INSTALL -eq 1 ]]; then
		run_installer
		if [[ $DRY_RUN -eq 0 ]]; then
			detect_hypervisors
			if [[ "$SELECTED_HYPERVISOR" == none ]]; then
				warn 'No hypervisor was detected after installation; VM creation is unavailable.'
			fi
		fi
	fi
	if [[ $DO_CONTAINERS -eq 1 ]]; then
		if [[ $DO_INSTALL -eq 1 && $DRY_RUN -eq 0 && "$SELECTED_RUNTIME" == none ]]; then
			SELECTED_RUNTIME='docker'
		fi
		check_container_projects
	fi
	if [[ $DO_VM -eq 1 ]]; then
		create_or_start_vm
	elif [[ $DO_INSTALL -eq 1 && $ISO_PATH != '' ]]; then
		# --all plus an ISO explicitly opts in to creating/starting the single VM.
		DO_VM=1
		create_or_start_vm
	elif [[ $DO_INSTALL -eq 1 && $ISO_PATH == '' ]]; then
		if [[ $DRY_RUN -eq 1 ]]; then
			log 'Dry-run: no ISO supplied, so no VM would be created.'
		else
			log 'No ISO supplied; the host and project toolchains are installed, but no VM was created.'
			log 'When ready: ./setup.sh --vm --iso /path/to/debian-12-amd64-netinst.iso'
		fi
	fi
	if [[ $DRY_RUN -eq 1 ]]; then
		log 'Dry-run complete: no packages, environments, VMs or containers were changed.'
	fi
}

main
