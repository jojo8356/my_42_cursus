#!/usr/bin/env bash
# =============================================================================
# install_all.sh — install the host toolchains and project dependencies
#
# Supported hosts: Debian and Ubuntu Linux (apt).  Python packages are kept in
# project-local .venv directories; nothing is pip-installed into system Python.
# This script installs one container runtime only: Docker (preferred for this
# repository) or Podman.  It installs QEMU only if no supported VM provider is
# already present, so setup.sh can keep its QEMU > VirtualBox > other priority.
# =============================================================================

set -Eeuo pipefail

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"
CALLER_DIR="$PWD"
CODEXION_TESTER="${CODEXION_TESTER:-}"
CODEXION_TESTER_REPOSITORY="https://github.com/enadeaud/Testeur-Codexion.git"
CODEXION_TESTER_DATA_HOME="${XDG_DATA_HOME:-${HOME:-$ROOT_DIR}/.local/share}"
CODEXION_TESTER_DIR="$CODEXION_TESTER_DATA_HOME/my_42_cursus/testers/Testeur-Codexion"
CODEXION_TESTER_CONFIG_FILE="${XDG_CONFIG_HOME:-${HOME:-$ROOT_DIR}/.config}/my_42_cursus/codexion_tester"
CODEXION_TESTER_ONLY=0
DRY_RUN=0
ASSUME_YES=0
SKIP_PYTHON=0

if [[ -z "$CODEXION_TESTER" && -r "$CODEXION_TESTER_CONFIG_FILE" ]]; then
	IFS= read -r CODEXION_TESTER < "$CODEXION_TESTER_CONFIG_FILE" || CODEXION_TESTER=''
fi
REFRESH_PYTHON="${INSTALL_ALL_REFRESH_PYTHON:-0}"
PYTHON_ENV_STATE_VERSION=1
SKIP_VM=0
SKIP_CONTAINERS=0
SKIP_KUBERNETES=0
SKIP_MLX=0
RUNTIME_REQUEST="auto"

log()  { printf '\033[36m[install_all]\033[0m %s\n' "$*"; }
warn() { printf '\033[33m[install_all] WARN:\033[0m %s\n' "$*" >&2; }
die()  { printf '\033[31m[install_all] ERROR:\033[0m %s\n' "$*" >&2; exit 1; }

usage() {
	cat <<'USAGE'
Usage: ./install_all.sh [options]

Install host packages and project dependencies on Debian/Ubuntu Linux.
Run as your normal user; sudo is used only for apt, services and /usr/local/bin.
Before installation, the script asks whether root/sudo access is available.
A no/blank answer—or a non-interactive run without --yes—runs all repository
test suites in an unattended Debian VM; no packages are installed on the host.
The default backend is VirtualBox. Set MY42_TEST_VM_BACKEND=qemu to opt in to
QEMU/KVM (requires qemu-system-x86_64, qemu-img, and access to /dev/kvm).

Options:
  --yes                 Assume root/sudo access and skip interactive confirmations
  --dry-run             Print the planned packages/downloads/venvs; make no changes
  --runtime auto|docker|podman
                        Select exactly one container runtime (default: auto)
  --skip-python         Do not create/update project Python virtual environments
  --refresh-python      Force pip refresh; bypass the fast venv validation cache
  --skip-vm             Do not install QEMU when no VM provider is present
  --skip-containers     Do not install Docker or Podman
  --skip-kubernetes     Do not install minikube and kubectl
  --skip-mlx            Do not clone/build/install MiniLibX for graphics projects
  --codexion-tester-only Install/configure the Codexion checker without apt packages
  -h, --help            Show this help

The full install includes C/C++ build and X11/MLX development packages,
MiniLibX (cloned to the existing git-ignored ./mlx path and installed under
/usr/local), Python 3 tooling, JDK 17+ / Maven, QEMU (only if needed), one
container runtime, minikube and kubectl, plus isolated project Python venvs. Docker
uses Docker's official APT repository and Engine/CLI packages; the selected user is
added to the docker group (root-equivalent access; a new login is required). Python
venvs use a fast local validation cache (manifest hashes + installed-package
snapshot + pip check); pip installs are skipped when the environment is unchanged.
Use --refresh-python to force a pip refresh. The Call Me Maybe environment includes
PyTorch/Transformers and can be a large download. Model weights are not downloaded
by this script.

The external Codexion checker is cloned from Testeur-Codexion into
$XDG_DATA_HOME/my_42_cursus/testers/Testeur-Codexion (or
~/.local/share/my_42_cursus/testers/Testeur-Codexion). Its path is saved under
$XDG_CONFIG_HOME/my_42_cursus/codexion_tester so run_all_test.sh can find it in
later shells. Set CODEXION_TESTER=/path/to/run_all_tests.sh to use an existing
checker instead, or run ./install_all.sh --codexion-tester-only to configure it
without installing system packages.

Rootless VM example (answer n at the prompt):
  MY42_TEST_VM_BACKEND=qemu ./install_all.sh

Successful project-test results use the shared host cache at
$XDG_CACHE_HOME/my_42_cursus/run_all_test.json (or
~/.cache/my_42_cursus/run_all_test.json), the same file used by run_all_test.sh.
Each VM run restores that file to the guest as soon as SSH is available and
mirrors the updated JSON back after testing. An existing legacy VM cache under
my_42_cursus/debian-test-vm/run_all_test.json is used if the shared cache is not
present. Set MY42_TEST_VM_RERUN_ALL=1 to force a complete rerun.
USAGE
}

while (($#)); do
	case "$1" in
		--yes) ASSUME_YES=1 ;;
		--dry-run) DRY_RUN=1 ;;
		--runtime)
			(($# >= 2)) || die '--runtime requires auto, docker or podman.'
			RUNTIME_REQUEST="$2"
			shift
			;;
		--skip-python) SKIP_PYTHON=1 ;;
		--refresh-python) REFRESH_PYTHON=1 ;;
		--skip-vm) SKIP_VM=1 ;;
		--skip-containers) SKIP_CONTAINERS=1 ;;
		--skip-kubernetes) SKIP_KUBERNETES=1 ;;
		--skip-mlx) SKIP_MLX=1 ;;
		--codexion-tester-only) CODEXION_TESTER_ONLY=1 ;;
		-h|--help) usage; exit 0 ;;
		*) die "Unknown option: $1 (use --help)." ;;
	esac
	shift
done

case "$REFRESH_PYTHON" in
	0|1) ;;
	*) die 'INSTALL_ALL_REFRESH_PYTHON must be 0 or 1.' ;;
esac
if ((REFRESH_PYTHON)); then export INSTALL_ALL_REFRESH_PYTHON=1; fi

case "$RUNTIME_REQUEST" in
	auto|docker|podman) ;;
	*) die "Unsupported runtime '$RUNTIME_REQUEST' (choose auto, docker or podman)." ;;
esac

require_supported_host() {
	[[ -r /etc/os-release ]] || die 'Cannot identify this host: /etc/os-release is missing.'
	# shellcheck disable=SC1091
	. /etc/os-release
	case "${ID:-}" in
		debian|ubuntu) ;;
		*) die "Unsupported host '${PRETTY_NAME:-${ID:-unknown}}'. This installer supports Debian and Ubuntu only." ;;
	esac
	command -v apt-get >/dev/null 2>&1 || die 'apt-get was not found.'
	command -v python3 >/dev/null 2>&1 || die 'python3 is required to prepare the Python environments.'
}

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

detect_hypervisor() {
	if [[ -n "$(qemu_binary_for_host)" ]]; then
		printf 'qemu'
	elif command -v VBoxManage >/dev/null 2>&1 || command -v vboxmanage >/dev/null 2>&1; then
		printf 'virtualbox'
	elif command -v virt-install >/dev/null 2>&1 && command -v virsh >/dev/null 2>&1; then
		# These providers can boot a Debian installer ISO for Born2beRoot.
		printf 'libvirt'
	else
		# Image-only/general-purpose tools (for example Multipass) cannot run the
		# project's manual Debian ISO + encrypted-LVM installation workflow.
		printf 'none'
	fi
}

runtime_usable() {
	local runtime="$1"
	case "$runtime" in
		docker) command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1 ;;
		podman) command -v podman >/dev/null 2>&1 && podman info >/dev/null 2>&1 ;;
		*) return 1 ;;
	esac
}

detect_runtime() {
	if [[ "$RUNTIME_REQUEST" != auto ]]; then
		printf '%s' "$RUNTIME_REQUEST"
	elif runtime_usable docker; then
		printf 'docker'
	elif runtime_usable podman; then
		printf 'podman'
	elif command -v docker >/dev/null 2>&1; then
		printf 'docker'
	elif command -v podman >/dev/null 2>&1; then
		printf 'podman'
	else
		# Docker is the default for this repository's Compose, Minikube and
		# Quarkus Dev Services workflows.
		printf 'docker'
	fi
}

if [[ $EUID -eq 0 && -n "${SUDO_USER:-}" ]]; then
	die 'Do not launch the whole installer with sudo: run it as your user; it elevates only system operations.'
fi

require_supported_host
SELECTED_HYPERVISOR="$(detect_hypervisor)"
if [[ $SKIP_CONTAINERS -eq 1 ]]; then
	[[ "$RUNTIME_REQUEST" == auto ]] || die '--runtime cannot be combined with --skip-containers.'
	SELECTED_RUNTIME='none'
else
	SELECTED_RUNTIME="$(detect_runtime)"
fi

case "$SELECTED_RUNTIME" in
	docker)
		RUNTIME_PACKAGES=(docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin)
		;;
	podman)
		RUNTIME_PACKAGES=(podman uidmap slirp4netns fuse-overlayfs)
		;;
	none)
		RUNTIME_PACKAGES=()
		;;
	*) die "Internal error: unexpected runtime '$SELECTED_RUNTIME'." ;;
esac

if [[ $SKIP_VM -eq 0 && "$SELECTED_HYPERVISOR" == none ]]; then
	case "$(dpkg --print-architecture 2>/dev/null || uname -m)" in
		amd64|x86_64)
			VM_PACKAGES=(qemu-system-x86 qemu-utils qemu-system-gui qemu-kvm ovmf)
			;;
		arm64|aarch64)
			VM_PACKAGES=(qemu-system-arm qemu-utils qemu-system-gui qemu-efi-aarch64)
			;;
		*)
			warn 'No QEMU package set is defined for this architecture; VM setup will need a provider installed separately.'
			VM_PACKAGES=()
			;;
	esac
elif [[ $SKIP_VM -eq 0 && "$SELECTED_HYPERVISOR" == qemu ]]; then
	VM_PACKAGES=(qemu-system-x86 qemu-utils qemu-system-gui qemu-kvm)
else
	VM_PACKAGES=()
fi

apt_prefix() {
	if [[ $EUID -eq 0 ]]; then
		printf ''
	elif command -v sudo >/dev/null 2>&1; then
		printf 'sudo'
	else
		die 'System packages require root or sudo.'
	fi
}

run_as_root() {
	local prefix
	prefix="$(apt_prefix)"
	if [[ -n "$prefix" ]]; then
		"$prefix" "$@"
	else
		"$@"
	fi
}

print_command() {
	printf '+'
	printf ' %q' "$@"
	printf '\n'
}

resolve_codexion_tester() {
	local candidate="$1" parent
	[[ "$candidate" == /* ]] || candidate="$CALLER_DIR/$candidate"
	[[ -f "$candidate" && -r "$candidate" ]] || return 1
	parent="$(cd -- "$(dirname -- "$candidate")" && pwd -P)" || return 1
	printf '%s/%s\n' "$parent" "$(basename -- "$candidate")"
}

persist_codexion_tester() {
	((DRY_RUN)) && return 0
	local config_dir temporary
	config_dir="$(dirname -- "$CODEXION_TESTER_CONFIG_FILE")"
	mkdir -p -- "$config_dir" || return 1
	temporary="$CODEXION_TESTER_CONFIG_FILE.tmp.$$"
	if ! (umask 077; printf '%s\n' "$CODEXION_TESTER" > "$temporary"); then
		rm -f -- "$temporary"
		return 1
	fi
	if ! mv -f -- "$temporary" "$CODEXION_TESTER_CONFIG_FILE"; then
		rm -f -- "$temporary"
		return 1
	fi
	return 0
}

install_codexion_tester() {
	local selected='' parent staging_dir

	if [[ -n "$CODEXION_TESTER" ]]; then
		selected="$(resolve_codexion_tester "$CODEXION_TESTER")" \
			|| die "CODEXION_TESTER must point to a readable script: $CODEXION_TESTER"
	elif [[ -f "$CODEXION_TESTER_DIR/run_all_tests.sh" && \
		-r "$CODEXION_TESTER_DIR/run_all_tests.sh" ]]; then
		selected="$CODEXION_TESTER_DIR/run_all_tests.sh"
	elif ((DRY_RUN)); then
		log "Would clone $CODEXION_TESTER_REPOSITORY into $CODEXION_TESTER_DIR and save CODEXION_TESTER for future run_all_test.sh invocations."
		CODEXION_TESTER="$CODEXION_TESTER_DIR/run_all_tests.sh"
		export CODEXION_TESTER
		return 0
	else
		if [[ -e "$CODEXION_TESTER_DIR" ]]; then
			die "Codexion tester directory exists but has no readable run_all_tests.sh: $CODEXION_TESTER_DIR"
		fi
		parent="$(dirname -- "$CODEXION_TESTER_DIR")"
		mkdir -p -- "$parent" || die "Cannot create Codexion tester directory: $parent"
		staging_dir="$(mktemp -d "$parent/.Testeur-Codexion.XXXXXX")" \
			|| die 'Could not create a temporary directory for the Codexion tester.'
		rmdir -- "$staging_dir"
		if ! GIT_TERMINAL_PROMPT=0 git clone --depth 1 --branch main \
			"$CODEXION_TESTER_REPOSITORY" "$staging_dir"; then
			rm -rf -- "$staging_dir"
			warn 'Could not download Testeur-Codexion; the external Codexion suite will remain skipped.'
			CODEXION_TESTER=''
			return 0
		fi
		if [[ ! -f "$staging_dir/run_all_tests.sh" || ! -r "$staging_dir/run_all_tests.sh" ]]; then
			rm -rf -- "$staging_dir"
			die 'The Testeur-Codexion checkout does not contain a readable run_all_tests.sh.'
		fi
		chmod u+x "$staging_dir/run_all_tests.sh" || {
			rm -rf -- "$staging_dir"
			die 'Could not make the Codexion external checker executable.'
		}
		if ! mv -- "$staging_dir" "$CODEXION_TESTER_DIR"; then
			rm -rf -- "$staging_dir"
			die "Could not install Testeur-Codexion at $CODEXION_TESTER_DIR"
		fi
		selected="$CODEXION_TESTER_DIR/run_all_tests.sh"
	fi

	CODEXION_TESTER="$selected"
	export CODEXION_TESTER
	if persist_codexion_tester; then
		log "Codexion external checker configured: $CODEXION_TESTER"
	else
		warn "Could not persist CODEXION_TESTER in $CODEXION_TESTER_CONFIG_FILE; export it when running run_all_test.sh."
	fi
}

confirm_root_access() {
	local reply

	if [[ $DRY_RUN -eq 1 ]]; then
		log 'Dry-run: root/sudo access check skipped.'
		return 0
	fi
	if [[ $EUID -eq 0 ]]; then
		log 'Root access is available (running as root).'
		return 0
	fi
	if [[ $ASSUME_YES -eq 1 ]]; then
		log 'Assuming root/sudo access is available (--yes).'
		return 0
	fi
	if [[ ! -t 0 ]]; then
		log "Non-interactive run defaults the root/sudo question to no; starting the rootless VM test workflow (backend: ${MY42_TEST_VM_BACKEND:-virtualbox})."
		[[ -x "$ROOT_DIR/scripts/run_tests_virtualbox.sh" ]] || die 'The rootless VM test runner is missing or not executable.'
		install_codexion_tester
		exec "$ROOT_DIR/scripts/run_tests_virtualbox.sh"
	fi
	while true; do
		printf '\nRoot/sudo access available for this installation? [y/N] '
		IFS= read -r reply || reply=''
		case "$reply" in
			[yY]|[yY][eE][sS]) return 0 ;;
			[nN]|[nN][oO]|'')
				log 'Root/sudo access was declined; no host packages will be installed before starting the rootless VM test workflow.'
				[[ -x "$ROOT_DIR/scripts/run_tests_virtualbox.sh" ]] || die 'The rootless VM test runner is missing or not executable.'
				install_codexion_tester
				exec "$ROOT_DIR/scripts/run_tests_virtualbox.sh"
				;;
			*) warn 'Please answer y or n.' ;;
		esac
	done
}

confirm_install() {
	[[ $DRY_RUN -eq 1 || $ASSUME_YES -eq 1 ]] && return 0
	if [[ ! -t 0 ]]; then
		die 'Non-interactive install: pass --yes to approve the package and Python dependency installation.'
	fi
	printf '\nThis installs apt packages/upstream tools, builds MiniLibX and creates or updates project .venv directories. If Docker is selected, the current user may be added to the docker group (root-equivalent privileges). Continue? [y/N] '
	local reply
	IFS= read -r reply
	[[ "$reply" =~ ^[Yy]([Ee][Ss])?$ ]] || die 'Installation cancelled.'
}

JAVA_PACKAGES=()

CORE_PACKAGES=(
	build-essential gcc g++ clang make cmake ninja-build pkg-config
	autoconf automake libtool git curl wget ca-certificates unzip zip xz-utils jq file
	gdb valgrind shellcheck lsof netcat-openbsd socat expect
	python3 python3-dev python3-venv python3-pip pipx python3-tk
	maven
	libssl-dev zlib1g-dev libffi-dev libreadline-dev libbz2-dev liblzma-dev
	libsqlite3-dev libpq-dev libncurses-dev
	libx11-dev libxext-dev libxpm-dev libbsd-dev libxrandr-dev libxinerama-dev
	libxcursor-dev libxfixes-dev libxi-dev libxrender-dev libgl1-mesa-dev
	libglu1-mesa-dev libasound2-dev libpng-dev libjpeg-dev
	xvfb xauth python3-yaml python3-requests
)

apt_has_package() {
	command -v apt-cache >/dev/null 2>&1 && apt-cache show "$1" >/dev/null 2>&1
}

select_java_packages() {
	local candidate
	JAVA_PACKAGES=()
	for candidate in openjdk-17-jdk openjdk-21-jdk; do
		if apt_has_package "$candidate"; then
			JAVA_PACKAGES=("$candidate")
			log "Selected Java development package: $candidate."
			return 0
		fi
	done
	die 'No supported OpenJDK development package (17 or 21) is available in the configured apt repositories.'
}

docker_ce_packages_available() {
	local package
	for package in "${RUNTIME_PACKAGES[@]}"; do
		apt_has_package "$package" || return 1
	done
	return 0
}

ensure_docker_apt_repository() {
	[[ "$SELECTED_RUNTIME" == docker ]] || return 0
	local distribution="${ID:-}" codename="${VERSION_CODENAME:-}"
	local architecture repository_url key_file source_file

	if docker_ce_packages_available; then
		log 'Docker CE packages are available from the configured APT repositories.'
		return 0
	fi
	if ((DRY_RUN)); then
		log "Would configure Docker's official APT repository for ${distribution:-Debian/Ubuntu} ${codename:-this release}."
		return 0
	fi
	[[ -n "$codename" ]] || die 'Cannot determine this Debian/Ubuntu release codename for Docker’s APT repository.'
	architecture="$(dpkg --print-architecture)" || die 'Could not determine the host APT architecture.'
	repository_url="https://download.docker.com/linux/$distribution"
	key_file=/etc/apt/keyrings/docker.asc
	source_file=/etc/apt/sources.list.d/my42-docker.list

	if ! grep -RqsF "$repository_url" /etc/apt/sources.list /etc/apt/sources.list.d 2>/dev/null; then
		log 'Adding Docker’s official APT repository and signing key.'
		run_as_root apt-get install -y --no-install-recommends ca-certificates curl
		run_as_root install -m 0755 -d /etc/apt/keyrings
		if [[ ! -s "$key_file" ]]; then
			curl -fsSL "$repository_url/gpg" | run_as_root tee "$key_file" >/dev/null
		fi
		run_as_root chmod a+r "$key_file"
		printf 'deb [arch=%s signed-by=%s] %s %s stable\n' \
			"$architecture" "$key_file" "$repository_url" "$codename" \
			| run_as_root tee "$source_file" >/dev/null
	else
		log 'Docker’s official APT repository is already configured; refreshing its package index.'
	fi
	run_as_root apt-get update
	docker_ce_packages_available \
		|| die "Docker CE packages are unavailable for $distribution/$codename ($architecture); check the Docker APT repository and supported architecture."
}

select_runtime_packages() {
	if [[ "$SELECTED_RUNTIME" == podman ]] && apt_has_package podman-compose; then
		RUNTIME_PACKAGES+=(podman-compose)
	fi
	return 0
}

install_apt_packages() {
	local -a all_packages=()
	log "Selected container runtime: $SELECTED_RUNTIME (no second runtime will be installed by this script)."
	if [[ $SKIP_VM -eq 0 ]]; then
		log "VM provider available before installation: $SELECTED_HYPERVISOR"
		[[ "$SELECTED_HYPERVISOR" == none ]] && log 'No provider found; QEMU is the only hypervisor family this installer will add.'
	fi
	if [[ $DRY_RUN -eq 1 ]]; then
		print_command apt-get update
		ensure_docker_apt_repository
		select_runtime_packages
		select_java_packages
		all_packages=("${CORE_PACKAGES[@]}" "${JAVA_PACKAGES[@]}" "${VM_PACKAGES[@]}" "${RUNTIME_PACKAGES[@]}")
		print_command apt-get install -y --no-install-recommends "${all_packages[@]}"
		return 0
	fi
	run_as_root apt-get update
	ensure_docker_apt_repository
	select_runtime_packages
	select_java_packages
	all_packages=("${CORE_PACKAGES[@]}" "${JAVA_PACKAGES[@]}" "${VM_PACKAGES[@]}" "${RUNTIME_PACKAGES[@]}")
	run_as_root apt-get install -y --no-install-recommends "${all_packages[@]}"
}

verify_docker_cli() {
	[[ "$SELECTED_RUNTIME" == docker && $DRY_RUN -eq 0 ]] || return 0
	command -v docker >/dev/null 2>&1 \
		|| die 'Docker CE was installed without the docker CLI executable.'
}

start_docker_service_if_possible() {
	[[ "$SELECTED_RUNTIME" == docker ]] || return 0
	if ((DRY_RUN)); then
		log 'Would enable and start docker.service after installing Docker Engine.'
		return 0
	fi
	if command -v systemctl >/dev/null 2>&1 && [[ -d /run/systemd/system ]]; then
		if ! run_as_root systemctl enable --now docker; then
			warn 'Could not start Docker automatically. Start docker.service and verify the current user can access the daemon.'
		fi
	elif command -v service >/dev/null 2>&1; then
		if ! run_as_root service docker start; then
			warn 'Could not start Docker with the service command; start the daemon manually if needed.'
		fi
	fi
}

add_current_user_to_docker_group() {
	[[ "$SELECTED_RUNTIME" == docker ]] || return 0
	local target_user
	if [[ $EUID -eq 0 ]]; then
		target_user="${SUDO_USER:-}"
	else
		target_user="$(id -un)"
	fi
	if [[ -z "$target_user" || "$target_user" == root ]]; then
		warn 'Could not identify a non-root account for Docker group access; add your account to the docker group manually if needed.'
		return 0
	fi
	if id -nG "$target_user" | tr ' ' '\n' | grep -Fxq docker; then
		log "User '$target_user' already belongs to the docker group."
		if ! id -nG | tr ' ' '\n' | grep -Fxq docker; then
			warn 'This shell has not picked up the docker group yet; log out and back in before running Docker without sudo.'
		fi
		return 0
	fi
	if ((DRY_RUN)); then
		log "Would add '$target_user' to the docker group; a new login is required for the membership to take effect."
		return 0
	fi
	warn "Adding '$target_user' to the docker group grants root-equivalent privileges."
	run_as_root usermod -aG docker "$target_user"
	warn "Added '$target_user' to the docker group; log out and back in before running Docker without sudo."
}

install_minilibx() {
	[[ $SKIP_MLX -eq 0 ]] || { log 'MiniLibX installation skipped by request.'; return 0; }
	local mlx_dir="$ROOT_DIR/mlx"
	if [[ $DRY_RUN -eq 1 ]]; then
		if [[ -d "$mlx_dir" ]]; then
			log "Would build/update the existing MiniLibX checkout at $mlx_dir and install its library/header under /usr/local."
		else
			log "Would clone 42Paris/minilibx-linux into the git-ignored $mlx_dir, build it and install its library/header under /usr/local."
		fi
		return 0
	fi
	if [[ ! -d "$mlx_dir" ]]; then
		git clone --depth 1 https://github.com/42Paris/minilibx-linux.git "$mlx_dir"
	elif [[ ! -f "$mlx_dir/Makefile" || ! -f "$mlx_dir/configure" ]]; then
		die "Found $mlx_dir, but it is not a MiniLibX checkout. Move it aside or pass --skip-mlx."
	fi
	make -C "$mlx_dir"
	[[ -f "$mlx_dir/libmlx.a" ]] || die 'MiniLibX build did not produce libmlx.a.'
	run_as_root install -D -m 0644 "$mlx_dir/libmlx.a" /usr/local/lib/libmlx.a
	run_as_root install -D -m 0644 "$mlx_dir/mlx.h" /usr/local/include/mlx.h
	if command -v ldconfig >/dev/null 2>&1; then
		run_as_root ldconfig
	fi
	log 'MiniLibX is built in ./mlx (used by FdF/Fract-ol) and installed under /usr/local for the other X11 graphics projects.'
}

install_pipx_app() {
	local app="$1"
	local bin_dir="${PIPX_BIN_DIR:-$HOME/.local/bin}"
	local app_path="$bin_dir/$app"
	local backup_path

	# A stale ~/.local/bin launcher can remain after its Python module has been
	# removed. Check that the CLI actually runs; command -v alone is not enough.
	export PATH="$bin_dir:$PATH"
	if command -v "$app" >/dev/null 2>&1 && "$app" --version >/dev/null 2>&1; then
		log "Python CLI already available: $app"
		return 0
	fi
	if command -v "$app" >/dev/null 2>&1 || [[ -e "$app_path" || -L "$app_path" ]]; then
		warn "$app command exists but is not usable; reinstalling it with pipx."
	fi
	if [[ $DRY_RUN -eq 1 ]]; then
		if [[ -e "$app_path" || -L "$app_path" ]]; then
			log "Would move the broken launcher $app_path aside before reinstalling."
		fi
		log "Would run: pipx install --force $app"
		return 0
	fi
	command -v pipx >/dev/null 2>&1 || die 'pipx is missing after the apt package install.'
	if [[ -e "$app_path" || -L "$app_path" ]] && ! "$app_path" --version >/dev/null 2>&1; then
		backup_path="$app_path.broken.$(date +%Y%m%d%H%M%S).$$"
		mv -- "$app_path" "$backup_path"
		warn "Saved the unusable $app launcher as $backup_path."
	fi
	pipx install --force "$app"
	"$app" --version >/dev/null 2>&1 || die "pipx installed $app, but its command still cannot run; check PATH and the pipx installation."
	log "Python CLI installed/repaired with pipx: $app"
}

python_venv_fingerprint() {
	local python_bin="$1" extra_specs="$2"
	shift 2
	local fingerprint_input file file_digest python_details interpreter_details
	python_details="$("$python_bin" -VV 2>&1)" || return 1
	interpreter_details="$("$python_bin" -c 'import sys; print(sys.implementation.name); print(sys.prefix); print(sys.base_prefix)' 2>/dev/null)" || return 1
	fingerprint_input="install_all_python_state:$PYTHON_ENV_STATE_VERSION"$'\n'
	fingerprint_input+='packages:pytest coverage flake8 mypy'
	[[ -z "$extra_specs" ]] || fingerprint_input+=" $extra_specs"
	fingerprint_input+=$'\n'
	fingerprint_input+="$python_details"$'\n'"$interpreter_details"$'\n'
	for file in "$@"; do
		[[ -f "$file" ]] || return 1
		file_digest="$(sha256sum -- "$file")" || return 1
		fingerprint_input+="manifest:${file#"$ROOT_DIR"/}:${file_digest%% *}"$'\n'
	done
	file_digest="$(printf '%s' "$fingerprint_input" | sha256sum)" || return 1
	printf '%s\n' "${file_digest%% *}"
}

python_venv_state_is_current() {
	local venv_dir="$1" expected_fingerprint="$2"
	local python_bin="$venv_dir/bin/python" state_file="$venv_dir/.install_all_python_state"
	local saved_fingerprint saved_inventory current_inventory current_hash
	[[ -x "$python_bin" && -r "$state_file" ]] || return 1
	read -r saved_fingerprint saved_inventory < "$state_file" || return 1
	[[ "$saved_fingerprint" == "$expected_fingerprint" && -n "$saved_inventory" ]] || return 1
	current_inventory="$("$python_bin" -m pip freeze --all 2>/dev/null)" || return 1
	current_hash="$(printf '%s\n' "$current_inventory" | sha256sum)" || return 1
	[[ "${current_hash%% *}" == "$saved_inventory" ]] || return 1
	"$python_bin" -m pip check >/dev/null 2>&1 || return 1
	return 0
}

python_venv_record_state() {
	local venv_dir="$1" fingerprint="$2"
	local python_bin="$venv_dir/bin/python" state_file="$venv_dir/.install_all_python_state"
	local current_inventory current_hash temporary_file
	if ! "$python_bin" -m pip check >/dev/null 2>&1; then
		rm -f -- "$state_file"
		warn "pip check found an inconsistent environment in $venv_dir; its fast-install marker was not saved."
		return 0
	fi
	if ! current_inventory="$("$python_bin" -m pip freeze --all 2>/dev/null)"; then
		rm -f -- "$state_file"
		warn "Could not snapshot installed packages in $venv_dir; pip will be checked again next time."
		return 0
	fi
	current_hash="$(printf '%s\n' "$current_inventory" | sha256sum)" || return 1
	current_hash="${current_hash%% *}"
	temporary_file="$state_file.tmp.$$"
	printf '%s %s\n' "$fingerprint" "$current_hash" > "$temporary_file"
	chmod 600 "$temporary_file"
	mv -- "$temporary_file" "$state_file"
}

install_python_venv_for_project() {
	local project_dir="$1" extra_specs="$2"
	shift 2
	local venv_dir="$project_dir/.venv"
	local python_bin fingerprint='' package_specs='pytest coverage flake8 mypy'
	local file manifest_summary=''
	local -a requirements=("$@") install_args=(pytest coverage flake8 mypy) extra_packages=()
	if [[ -n "$extra_specs" ]]; then
		read -r -a extra_packages <<< "$extra_specs"
		install_args+=("${extra_packages[@]}")
		package_specs+=" $extra_specs"
	fi
	for file in "${requirements[@]}"; do
		[[ -f "$file" ]] || die "Python requirements file is missing: $file"
		install_args+=(-r "$file")
		manifest_summary+=" ${file#"$ROOT_DIR"/}"
	done

	if [[ $DRY_RUN -eq 1 ]]; then
		if ((REFRESH_PYTHON)); then
			log "Would force pip to refresh $venv_dir (requirements:$manifest_summary; packages: $package_specs)."
		else
			log "Would validate $venv_dir (requirements:$manifest_summary; packages: $package_specs) and skip pip install/update when manifests and installed packages are unchanged."
		fi
		return 0
	fi
	[[ -x "$venv_dir/bin/python" ]] || python3 -m venv "$venv_dir"
	python_bin="$venv_dir/bin/python"
	if ! fingerprint="$(python_venv_fingerprint "$python_bin" "$extra_specs" "${requirements[@]}")"; then
		warn "Could not fingerprint Python requirements for $project_dir; this environment will not use the fast-install cache."
	fi
	if ((REFRESH_PYTHON == 0)) && [[ -n "$fingerprint" ]] && \
		python_venv_state_is_current "$venv_dir" "$fingerprint"; then
		log "Python dependencies are unchanged and verified in $venv_dir; skipping pip install."
		return 0
	fi
	if ((REFRESH_PYTHON)); then
		log "Refreshing Python dependencies in $venv_dir (--refresh-python)."
	else
		log "Installing/updating Python dependencies in $venv_dir (requirements or installed packages changed)."
	fi
	rm -f -- "$venv_dir/.install_all_python_state"
	"$python_bin" -m pip install --disable-pip-version-check --upgrade pip setuptools wheel
	"$python_bin" -m pip install --disable-pip-version-check "${install_args[@]}"
	if [[ -n "$fingerprint" ]]; then
		python_venv_record_state "$venv_dir" "$fingerprint"
	else
		rm -f -- "$venv_dir/.install_all_python_state"
	fi
}

install_django_pool_environment() {
	local django_root="$ROOT_DIR/django_pool"
	local file
	local -a files=()
	mapfile -d '' -t files < <(find "$django_root" -type f -name 'requirements*.txt' \
		-not -path '*/.git/*' -not -path '*/.venv/*' -not -path '*/venv/*' -print0 | sort -z)
	# d04/ex02 and ex03 use singular requirement.txt manifests. Include them
	# explicitly so the shared venv installs and fingerprints BeautifulSoup.
	for file in "$django_root/d04_lib/ex02/requirement.txt" \
		"$django_root/d04_lib/ex03/requirement.txt"; do
		[[ ! -f "$file" ]] || files+=("$file")
	done
	[[ ${#files[@]} -gt 0 ]] || return 0
	# d04/ex04's psycopg2 source requirement is intentionally replaced by the
	# binary distribution below to avoid requiring PostgreSQL build headers.
	install_python_venv_for_project "$django_root" 'requests beautifulsoup4 html5lib psycopg2-binary' "${files[@]}"
}

install_python_dependencies() {
	local -a requirements=()
	mapfile -d '' -t requirements < <(find "$ROOT_DIR" -type f -name 'requirements*.txt' \
		-not -path '*/.git/*' -not -path '*/.venv/*' -not -path '*/venv/*' \
		-not -path '*/node_modules/*' -not -path '*/.cache/*' -print0 | sort -z)
	log "Found ${#requirements[@]} Python requirements file(s)."
	local file project_dir extra_specs has_requirements
	local -a project_dirs=() project_files=()
	mapfile -d '' -t project_dirs < <(
		for file in "${requirements[@]}"; do printf '%s\0' "$(dirname -- "$file")"; done | sort -zu
	)
	for project_dir in "${project_dirs[@]}"; do
		project_files=()
		for file in "${requirements[@]}"; do
			[[ "$(dirname -- "$file")" == "$project_dir" ]] && project_files+=("$file")
		done
		case "$project_dir" in
			"$ROOT_DIR/inception"|"$ROOT_DIR/ft_services") extra_specs=PyYAML ;;
			*) extra_specs='' ;;
		esac
		install_python_venv_for_project "$project_dir" "$extra_specs" "${project_files[@]}"
	done

	# Static YAML suites have no requirements file, so prepare their venvs too.
	for project_dir in "$ROOT_DIR/inception" "$ROOT_DIR/ft_services"; do
		has_requirements=0
		for file in "${project_dirs[@]}"; do
			if [[ "$file" == "$project_dir" ]]; then has_requirements=1; break; fi
		done
		if ((has_requirements == 0)); then
			install_python_venv_for_project "$project_dir" PyYAML
		fi
	done
	install_django_pool_environment

	# Call Me Maybe uses a local path dependency (llm_sdk) and uv's source
	# mapping, so use its declared uv workflow instead of pip -e. This installs
	# the PyTorch/Transformers runtime but does not download model weights.
	local call_me_maybe="$ROOT_DIR/call_me_maybe"
	if [[ -f "$call_me_maybe/pyproject.toml" ]]; then
		if [[ $DRY_RUN -eq 1 ]]; then
			log "Would run uv sync --all-groups in $call_me_maybe (PyTorch/Transformers included)."
		else
			local uv_bin
			uv_bin="$(command -v uv || true)"
			[[ -n "$uv_bin" ]] || uv_bin="${PIPX_BIN_DIR:-$HOME/.local/bin}/uv"
			[[ -x "$uv_bin" ]] || die 'uv is unavailable; pipx install uv did not produce an executable.'
			UV_PROJECT_ENVIRONMENT="$call_me_maybe/.venv" "$uv_bin" sync --all-groups --project "$call_me_maybe"
		fi
	fi
}

install_kubernetes_tools() {
	[[ $SKIP_KUBERNETES -eq 0 ]] || return 0
	local architecture kubectl_version temp_dir kubectl_url minikube_url cleanup_trap
	case "$(dpkg --print-architecture 2>/dev/null || uname -m)" in
		amd64|x86_64) architecture=amd64 ;;
		arm64|aarch64) architecture=arm64 ;;
		*) warn 'Skipping minikube/kubectl: unsupported architecture.'; return 0 ;;
	esac
	if [[ $DRY_RUN -eq 1 ]]; then
		log "Would install minikube and kubectl for linux/$architecture under /usr/local/bin (official upstream releases)."
		return 0
	fi

	temp_dir="$(mktemp -d)"
	printf -v cleanup_trap 'rm -rf -- %q' "$temp_dir"
	trap "$cleanup_trap" EXIT
	if ! command -v minikube >/dev/null 2>&1; then
		minikube_url="https://storage.googleapis.com/minikube/releases/latest/minikube-linux-${architecture}"
		curl -fsSL "$minikube_url" -o "$temp_dir/minikube"
		local expected actual
		expected="$(curl -fsSL "${minikube_url}.sha256" | tr -d '[:space:]')"
		actual="$(sha256sum "$temp_dir/minikube" | awk '{print $1}')"
		[[ "$expected" == "$actual" ]] || die 'minikube SHA-256 verification failed.'
		chmod 0755 "$temp_dir/minikube"
		run_as_root install -m 0755 "$temp_dir/minikube" /usr/local/bin/minikube
	else
		log 'minikube is already installed; leaving it unchanged.'
	fi

	if ! command -v kubectl >/dev/null 2>&1; then
		kubectl_version="$(curl -fsSL https://dl.k8s.io/release/stable.txt | tr -d '\r\n')"
		[[ "$kubectl_version" =~ ^v[0-9]+\.[0-9]+\.[0-9]+([+-][[:alnum:].-]+)?$ ]] || die "Unexpected kubectl version string: $kubectl_version"
		kubectl_url="https://dl.k8s.io/release/${kubectl_version}/bin/linux/${architecture}/kubectl"
		curl -fsSL "$kubectl_url" -o "$temp_dir/kubectl"
		local expected actual
		expected="$(curl -fsSL "${kubectl_url}.sha256" | tr -d '[:space:]')"
		actual="$(sha256sum "$temp_dir/kubectl" | awk '{print $1}')"
		[[ "$expected" == "$actual" ]] || die 'kubectl SHA-256 verification failed.'
		chmod 0755 "$temp_dir/kubectl"
		run_as_root install -m 0755 "$temp_dir/kubectl" /usr/local/bin/kubectl
	else
		log 'kubectl is already installed; leaving it unchanged.'
	fi
	rm -rf -- "$temp_dir"
	trap - EXIT
}

main() {
	if ((CODEXION_TESTER_ONLY)); then
		install_codexion_tester
		log 'Codexion tester-only setup complete.'
		return 0
	fi

	confirm_root_access
	log "Host: ${PRETTY_NAME:-Debian/Ubuntu Linux}"
	log "Hypervisor available before installation: $SELECTED_HYPERVISOR"
	log "Container runtime selected for this run: $SELECTED_RUNTIME"
	confirm_install
	install_apt_packages
	verify_docker_cli
	start_docker_service_if_possible
	add_current_user_to_docker_group
	install_minilibx
	install_codexion_tester

	if [[ $DRY_RUN -eq 1 ]]; then
		log 'Python CLI plan: pipx install uv; pipx install norminette.'
		if [[ $SKIP_PYTHON -eq 0 ]]; then
			install_pipx_app uv
			install_pipx_app norminette
			install_python_dependencies
		fi
		install_kubernetes_tools
		log 'Dry-run complete: no files, packages or services were changed.'
		return 0
	fi

	if [[ $SKIP_PYTHON -eq 0 ]]; then
		install_pipx_app uv
		install_pipx_app norminette
		install_python_dependencies
	else
		log 'Python project dependencies skipped by request.'
	fi
	install_kubernetes_tools

	log 'Installation complete.'
	log 'Project Python dependencies are isolated in each project .venv (activate the relevant one before running its Python commands).'
	log 'Next: ./setup.sh --check; create the Born2beRoot VM with ./setup.sh --vm --iso /path/to/debian-12-amd64-netinst.iso.'
}

main
