#!/bin/bash
# ============================================================================ #
#  ft_services — setup.sh (42 School)                                        #
#                                                                              #
#  Orchestrates the full Kubernetes cluster:                               #
#    - vm        : install one container runtime + minikube + kubectl         #
#    - minikube  : start the local cluster with that runtime's driver         #
#    - img       : build all custom images with the selected runtime          #
#    - dep       : load images into minikube + apply manifests               #
#    - svc       : (alias) deploy everything                                #
#                                                                              #
#  Docker is preferred. If only Podman is available, use CONTAINER_ENGINE=podman;
#  the script then uses Minikube's Podman driver and never calls Docker.       #
# ============================================================================ #
set -e

# --- Project paths -----------------------------------------------------------
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SRC_DIR="${SCRIPT_DIR}/srcs"
YAML_DIR="${SCRIPT_DIR}/yaml"

# Services (name : Dockerfile dir : manifest)
SERVICES="nginx ftp wordpress mysql phpmyadmin grafana influxdb telegraf ssh"
MANDATORY="nginx ftp wordpress mysql phpmyadmin"
BONUS="grafana influxdb telegraf ssh"
CONTAINER_ENGINE="${CONTAINER_ENGINE:-auto}"

# Colored logging
log()  { printf "\033[36m>>\033[0m %s\n" "$*"; }
ok()   { printf "\033[32m  OK\033[0m %s\n" "$*"; }
warn() { printf "\033[33m  WARN\033[0m %s\n" "$*"; }
die()  { printf "\033[31m  ERROR\033[0m %s\n" "$*" >&2; exit 1; }

require_cmd() {
    command -v "$1" >/dev/null 2>&1 || die "required command not found: $1"
}

# Choose exactly one engine per invocation. A reachable Docker daemon wins;
# otherwise use a reachable Podman service, then an installed CLI to be started.
select_container_engine() {
    case "$CONTAINER_ENGINE" in
        auto)
            if command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1; then
                CONTAINER_ENGINE=docker
            elif command -v podman >/dev/null 2>&1 && podman info >/dev/null 2>&1; then
                CONTAINER_ENGINE=podman
            elif command -v docker >/dev/null 2>&1; then
                CONTAINER_ENGINE=docker
            elif command -v podman >/dev/null 2>&1; then
                CONTAINER_ENGINE=podman
            else
                CONTAINER_ENGINE=docker
            fi
            ;;
        docker|podman) ;;
        *) die "CONTAINER_ENGINE must be auto, docker or podman (got '$CONTAINER_ENGINE')." ;;
    esac
}

# --- Stage: runtime + Kubernetes prerequisites -------------------------------
stage_vm() {
    log "Stage VM: installing prerequisites for ${CONTAINER_ENGINE} + minikube + kubectl..."
    require_cmd apt-get
    apt-get update
    apt-get install -y curl ca-certificates
    if ! command -v "$CONTAINER_ENGINE" >/dev/null 2>&1; then
        if [ "$CONTAINER_ENGINE" = docker ]; then
            apt-get install -y docker.io
        else
            apt-get install -y podman uidmap slirp4netns fuse-overlayfs
        fi
    fi
    if [ "$CONTAINER_ENGINE" = docker ]; then
        systemctl enable --now docker 2>/dev/null || true
    fi

    # Install only missing minikube/kubectl binaries, matched to host arch.
    local arch kubectl_version
    case "$(uname -m)" in
        x86_64) arch=amd64 ;;
        aarch64|arm64) arch=arm64 ;;
        *) die "unsupported host architecture for minikube: $(uname -m)" ;;
    esac
    if ! command -v minikube >/dev/null 2>&1; then
        curl -fsSL "https://storage.googleapis.com/minikube/releases/latest/minikube-linux-${arch}" \
            -o /usr/local/bin/minikube
        chmod +x /usr/local/bin/minikube
    fi
    if ! command -v kubectl >/dev/null 2>&1; then
        kubectl_version="$(curl -fsSL https://dl.k8s.io/release/stable.txt)"
        curl -fsSL "https://dl.k8s.io/release/${kubectl_version}/bin/linux/${arch}/kubectl" \
            -o /usr/local/bin/kubectl
        chmod +x /usr/local/bin/kubectl
    fi
    ok "prerequisites installed (one runtime: ${CONTAINER_ENGINE}, minikube, kubectl)"
}

# --- Stage: start minikube ----------------------------------------------------
stage_minikube() {
    log "Stage minikube: starting cluster with driver '${CONTAINER_ENGINE}'..."
    require_cmd minikube
    require_cmd "$CONTAINER_ENGINE"
    if minikube status >/dev/null 2>&1; then
        log "minikube already running."
    else
        minikube start --driver="$CONTAINER_ENGINE" --cpus=2 --memory=4096
    fi
    # Docker's driver can build directly into Minikube's image store. For
    # Podman, images are built in Podman's store and imported in stage_dep.
    if [ "$CONTAINER_ENGINE" = docker ]; then
        eval "$(minikube docker-env)"
    fi
    ok "minikube cluster ready (driver: ${CONTAINER_ENGINE})"
}

# --- Stage: build images ------------------------------------------------------
stage_img() {
    log "Stage img: building custom images with ${CONTAINER_ENGINE} (Alpine base)..."
    require_cmd "$CONTAINER_ENGINE"
    for svc in $SERVICES; do
        df="${SRC_DIR}/${svc}/Dockerfile"
        if [ ! -f "$df" ]; then
            warn "no Dockerfile for '${svc}', skipping image build"
            continue
        fi
        log "building image ${svc}:ft_services ..."
        "$CONTAINER_ENGINE" build -t "${svc}:ft_services" "${SRC_DIR}/${svc}"
        ok "image ${svc}:ft_services built"
    done
}

# --- Stage: load images + deploy manifests -----------------------------------
stage_dep() {
    log "Stage dep: loading images into minikube + applying manifests..."
    require_cmd kubectl
    require_cmd "$CONTAINER_ENGINE"
    for svc in $SERVICES; do
        if "$CONTAINER_ENGINE" image inspect "${svc}:ft_services" >/dev/null 2>&1; then
            if [ "$CONTAINER_ENGINE" = docker ]; then
                minikube image load "${svc}:ft_services"
            else
                local image_tar
                image_tar="$(mktemp)"
                if ! "$CONTAINER_ENGINE" save -o "$image_tar" "${svc}:ft_services"; then
                    rm -f "$image_tar"
                    die "could not export Podman image ${svc}:ft_services"
                fi
                if ! minikube image load "$image_tar"; then
                    rm -f "$image_tar"
                    die "could not import Podman image ${svc}:ft_services into minikube"
                fi
                rm -f "$image_tar"
            fi
        fi
    done
    # Base resources
    apply_yaml "${YAML_DIR}/metallb.yaml"
    apply_yaml "${YAML_DIR}/configmap.yaml"
    apply_yaml "${YAML_DIR}/pvc.yaml"
    # Secret (generated or user-provided)
    if [ -f "${YAML_DIR}/secret.yaml" ]; then
        apply_yaml "${YAML_DIR}/secret.yaml"
    else
        warn "no yaml/secret.yaml found — run 'make secrets' or copy the example"
    fi
    ok "base resources applied"
}

apply_yaml() {
    local file="$1"
    [ -f "$file" ] || { warn "manifest not found: ${file}"; return 0; }
    log "applying ${file}"
    kubectl apply -f "$file"
}

# --- Stage: deploy services (full or selected) -------------------------------
stage_svc() {
    log "Stage svc: deploying services..."
    require_cmd kubectl
    local to_deploy="$1"
    [ -z "$to_deploy" ] && to_deploy="$SERVICES"
    for svc in $to_deploy; do
        local manifest="${YAML_DIR}/${svc}.yaml"
        [ -f "$manifest" ] || manifest="${YAML_DIR}/bonus/${svc}.yaml"
        apply_yaml "$manifest"
        ok "deployed ${svc}"
    done
}

# --- Argument parsing ---------------------------------------------------------
main() {
    local args=("$@")
    local skip_vm=0
    local stages=""
    local services=""

    for a in "${args[@]}"; do
        case "$a" in
            x) skip_vm=1 ;;
            vm|minikube|img|dep|svc) stages="${stages} ${a}" ;;
            nginx|ftp|wordpress|mysql|phpmyadmin|grafana|influxdb|telegraf|ssh)
                services="${services} ${a}" ;;
            *) warn "unknown argument: ${a} (ignored)" ;;
        esac
    done

    select_container_engine
    log "Selected container runtime for this run: ${CONTAINER_ENGINE} (no other runtime will be used)."

    # Default: full sequence
    if [ -z "$stages" ] && [ -z "$services" ]; then
        stages=" vm minikube img dep svc"
    fi

    # If only services are given, ensure the cluster + images are ready first
    if [ -z "$stages" ] && [ -n "$services" ]; then
        [ "$skip_vm" -eq 1 ] || stage_vm
        stage_minikube
        stage_img
        stage_dep
        stage_svc "$services"
        return 0
    fi

    # Run requested stages in order
    for stage in $stages; do
        case "$stage" in
            vm)       [ "$skip_vm" -eq 1 ] || stage_vm ;;
            minikube) stage_minikube ;;
            img)      stage_img ;;
            dep)      stage_dep ;;
            svc)      stage_svc "" ;;
        esac
    done

    log "All requested stages complete."
    log "Cluster access:"
    local ip
    ip="$(minikube ip 2>/dev/null || echo '<minikube-ip>')"
    log "  WordPress : http://${ip}:5050"
    log "  phpMyAdmin: https://${ip}/phpmyadmin"
    log "  Grafana   : http://${ip}:3000"
}

main "$@"
