#!/usr/bin/env bash
# =============================================================================
# run_all_test.sh — dépôt entier, testeurs existants appelés en isolation
#
# Les sélections --only / --skip / --enable ne changent aucun fichier de projet.
# Chaque test tourne dans un sous-shell avec les options de compilation,
# Make, Python, pytest et sanitizers héritées neutralisées. Elles retrouvent
# automatiquement leur valeur dès la fin du sous-shell; l'environnement du
# terminal appelant n'est jamais modifié.
# =============================================================================

set -uo pipefail

if [[ "${BASH_SOURCE[0]}" != "$0" ]]; then
	printf 'Erreur: exécutez ce script, ne le sourcez pas.\n' >&2
	return 2 2>/dev/null || exit 2
fi

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"
CALLER_DIR="$PWD"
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
CACHE_VERSION=1
# Keep this outside the checkout so `git pull` cannot replace the cache.
CACHE_FILE="${XDG_CACHE_HOME:-${HOME:-/tmp}/.cache}/my_42_cursus/run_all_test.json"
DRY_RUN=0
RERUN_ALL=0
FAIL_FAST=0
STRICT_SKIPS=0
VERBOSE=0
WITH_VM=0
WITH_QUARKUS=0
WITH_EXTERNAL=1
ONLY_SET=0
ENABLE_ALL=0

ONLY_IDS=()
SKIP_IDS=()
ENABLE_IDS=()

KNOWN_IDS=(
	born2beroot born2beroot-vm libft exam_rank02-libft minishell-libft
	push_swap-libft so_long-libft so_long-libft-nested get_next_line ft_printf
	minitalk piscine42 fdf fract-ol push_swap minishell philosophers pipex so_long codexion-build
	codexion piscine_python piscine_python_reference a_maze_ing fly_in inception
	ft_services ft_irc webserv django_pool exam_rank02 exam_rank_03 exam_rank_04
	cub3d netpratice miniRT cpp_modules ft_containers exam_rank_05 exam_rank_06
	ft_transcendence pacman agent_smith rag call_me_maybe the_answer_protocol
	piscine_java fwa_cinema fwa_community quarkus-q00 quarkus-q01 quarkus-q02 quarkus-q03 quarkus-q04
)

PASS_COUNT=0
FAIL_COUNT=0
SKIP_COUNT=0
CACHE_COUNT=0
PLAN_COUNT=0
RUN_COUNT=0
PROGRESS_DONE=0
PROGRESS_TOTAL=0
FAILED_IDS=()
SKIPPED_IDS=()
RUN_DIR=''

if [[ -t 1 && -z "${NO_COLOR:-}" ]]; then
	C_INFO=$'\033[36m'
	C_OK=$'\033[32m'
	C_WARN=$'\033[33m'
	C_ERR=$'\033[31m'
	C_DIM=$'\033[2m'
	C_RESET=$'\033[0m'
else
	C_INFO=''; C_OK=''; C_WARN=''; C_ERR=''; C_DIM=''; C_RESET=''
fi

info() { printf '%b[run_all_test]%b %s\n' "$C_INFO" "$C_RESET" "$*"; }
warn() { printf '%b[run_all_test] SKIP:%b %s\n' "$C_WARN" "$C_RESET" "$*"; }
error() { printf '%b[run_all_test] ERROR:%b %s\n' "$C_ERR" "$C_RESET" "$*" >&2; }

usage() {
	cat <<'USAGE'
Usage: ./run_all_test.sh [options]  (alias: ./test_all.sh [options])

Lance séquentiellement les suites de tests connues du dépôt. Par défaut, aucun
paquet n'est installé et aucun service n'est démarré. Les options --with-vm et
--with-quarkus peuvent respectivement lancer une VM temporaire ou des Dev Services
qui utilisent Docker/Podman. Le checker de référence Piscine Python (00–08)
est fourni dans le dépôt et lancé par défaut. Le testeur externe Codexion est
configuré par install_all.sh, ou via CODEXION_TESTER. Les journaux sont conservés dans /tmp.

Sélection (uniquement pour cette exécution; relancer sans filtre réactive tout):
  --only LISTE          N'exécuter que ces identifiants (séparés par des virgules)
  --skip LISTE          Désactiver temporairement ces identifiants
  --enable LISTE        Réactiver ces identifiants malgré --skip; avec --only,
                        les ajouter également à la sélection
  --only all            Revenir à la sélection complète
  --skip all            Désactiver toutes les suites
  --enable all          Réactiver toutes les suites

Options:
  --with-vm             Ajouter les tests Born2BeRoot en VM émulée (longs)
  --with-quarkus        Ajouter les tests Maven Q00 à Q04 (Q02/Q04 demandent
                        un runtime de conteneurs opérationnel)
  --with-external       Activer les suites externes (actives par défaut), dont FWA communautaire
  --no-external         Désactiver le checker Python, les tests FWA communautaires et Codexion
  --dry-run             Afficher le plan sans lancer les tests ni toucher au cache
  --verbose             Afficher la sortie complète de chaque projet (force la relance)
  --rerun-all           Relancer même les suites déjà validées proprement en cache
  --fail-fast           Arrêter après le premier échec
  --strict-skips        Retourner un code non nul si au moins une suite est ignorée
  --list                Lister les identifiants de suites
  -h, --help            Afficher cette aide

Exemples:
  ./run_all_test.sh
  ./run_all_test.sh --only ft_services,libft
  ./run_all_test.sh --skip ft_printf,push_swap
  ./run_all_test.sh --skip ft_services --enable ft_services
  ./run_all_test.sh --with-vm --with-quarkus --dry-run
  ./test_all.sh --only fwa_cinema,fwa_community --rerun-all

Les tests sont toujours séquentiels. Pendant une exécution réelle, une progression
globale en pourcentage indique les suites terminées; Django Pool affiche aussi
l'avancement de chacun de ses checkers d00 à d08. Les scripts de projet peuvent
créer leurs binaires et fichiers de test ignorés par Git; aucun `clean` général n'est lancé.
Les tests Born2BeRoot en VM et Maven/Dev Services restent optionnels. Le checker
Piscine Python 00–08 est embarqué et actif par défaut; PISCINE_PYTHON_TESTER peut
le remplacer. Les suites FWA locales (`fwa_cinema`) et communautaires
(`fwa_community`) sont aussi actives par défaut quand Java/Maven sont disponibles.
La suite communautaire clone temporairement `somethingthaticantdecide/FWA` au commit
17c7b8a04aa378967482d3f2dfd15ecd3a2e6fb8; elle n'est ni officielle ni une suite de tests
de notre code. Le testeur externe Codexion s'exécute si CODEXION_TESTER est défini.
Utiliser --no-external pour désactiver le checker Python, FWA communautaire et Codexion.
Les suites non disponibles sont signalées comme SKIP, pas comme PASS.
Une suite réussie sans avertissement, erreur ni skip de test est mémorisée dans le
cache JSON (~/.cache/my_42_cursus/run_all_test.json, ou
$XDG_CACHE_HOME/my_42_cursus/run_all_test.json), hors du dépôt: il survit à
`git pull`. Les deux diagnostics informatifs « skipped from being wired in via Service
Loaders » de `fwa_community` sont explicitement ignorés par le vérificateur; les autres
avertissements, erreurs et skips réels continuent à interdire le cache. Les mises à jour
du runner n'invalident pas les autres suites; une suite n'est relancée que si ses propres
fichiers ou sa commande changent.
Utiliser --rerun-all pour forcer une nouvelle exécution.
USAGE
}

contains_id() {
	local sought="$1" item
	shift
	for item in "$@"; do
		[[ "$item" == "$sought" ]] && return 0
	done
	return 1
}

append_unique() {
	local array_name="$1" value="$2" item
	case "$array_name" in
		ONLY_IDS)
			for item in "${ONLY_IDS[@]}"; do [[ "$item" == "$value" ]] && return 0; done
			ONLY_IDS+=("$value")
			;;
		SKIP_IDS)
			for item in "${SKIP_IDS[@]}"; do [[ "$item" == "$value" ]] && return 0; done
			SKIP_IDS+=("$value")
			;;
		ENABLE_IDS)
			for item in "${ENABLE_IDS[@]}"; do [[ "$item" == "$value" ]] && return 0; done
			ENABLE_IDS+=("$value")
			;;
	esac
}

parse_ids() {
	local destination="$1" list="$2" item
	local -a parsed=()
	IFS=',' read -r -a parsed <<< "$list"
	for item in "${parsed[@]}"; do
		item="${item//[[:space:]]/}"
		[[ -n "$item" ]] || continue
		case "$destination:$item" in
			only:all)
				ONLY_SET=0
				ONLY_IDS=()
				;;
			skip:all)
				local known
				for known in "${KNOWN_IDS[@]}"; do append_unique SKIP_IDS "$known"; done
				;;
			enable:all)
				ENABLE_ALL=1
				;;
			only:*)
				ONLY_SET=1
				append_unique ONLY_IDS "$item"
				;;
			skip:*) append_unique SKIP_IDS "$item" ;;
			enable:*) append_unique ENABLE_IDS "$item" ;;
		esac
	done
}

remove_skip_id() {
	local remove="$1" item
	local -a remaining=()
	for item in "${SKIP_IDS[@]}"; do
		[[ "$item" == "$remove" ]] || remaining+=("$item")
	done
	SKIP_IDS=("${remaining[@]}")
}

while (($#)); do
	case "$1" in
		--only|-o)
			(($# >= 2)) || { error "$1 demande une liste."; exit 2; }
			parse_ids only "$2"; shift
			;;
		--skip)
			(($# >= 2)) || { error '--skip demande une liste.'; exit 2; }
			parse_ids skip "$2"; shift
			;;
		--enable)
			(($# >= 2)) || { error '--enable demande une liste.'; exit 2; }
			parse_ids enable "$2"; shift
			;;
		--with-vm) WITH_VM=1 ;;
		--with-quarkus) WITH_QUARKUS=1 ;;
		--with-external) WITH_EXTERNAL=1 ;;
		--no-external) WITH_EXTERNAL=0 ;;
		--dry-run) DRY_RUN=1 ;;
		--verbose) VERBOSE=1 ;;
		--rerun-all) RERUN_ALL=1 ;;
		--fail-fast) FAIL_FAST=1 ;;
		--strict-skips) STRICT_SKIPS=1 ;;
		--list)
			printf '%s\n' 'Suites disponibles:'
			for id in "${KNOWN_IDS[@]}"; do
				case "$id" in
					born2beroot-vm) printf '  %-25s %s\n' "$id" '[optionnel: --with-vm]' ;;
					codexion) printf '  %-25s %s\n' "$id" '[actif par défaut: CODEXION_TESTER requis]' ;;
					piscine_python_reference) printf '  %-25s %s\n' "$id" '[checker embarqué; override facultatif]' ;;
					fwa_cinema) printf '  %-25s %s\n' "$id" '[tests locaux ex00–ex02; JDK + Maven]' ;;
					fwa_community) printf '  %-25s %s\n' "$id" '[tests externes épinglés; réseau + JDK + Maven]' ;;
					quarkus-*) printf '  %-25s %s\n' "$id" '[optionnel: --with-quarkus]' ;;
					*) printf '  %s\n' "$id" ;;
				esac
			done
			exit 0
			;;
		-h|--help) usage; exit 0 ;;
		*) error "option inconnue: $1 (voir --help)."; exit 2 ;;
	esac
	shift
done

if ((ENABLE_ALL)); then
	ONLY_SET=0
	ONLY_IDS=()
	SKIP_IDS=()
fi
for id in "${ENABLE_IDS[@]}"; do
	remove_skip_id "$id"
	if ((ONLY_SET)); then append_unique ONLY_IDS "$id"; fi
done

validate_ids() {
	local id array_name="$1"
	shift
	for id in "$@"; do
		contains_id "$id" "${KNOWN_IDS[@]}" || {
			error "identifiant inconnu dans --$array_name: '$id' (voir --list)."
			exit 2
		}
	done
}
validate_ids only "${ONLY_IDS[@]}"
validate_ids skip "${SKIP_IDS[@]}"
validate_ids enable "${ENABLE_IDS[@]}"

is_selected() {
	local id="$1"
	((ONLY_SET == 0)) || contains_id "$id" "${ONLY_IDS[@]}"
}

initialize_run_progress() {
	local id
	PROGRESS_DONE=0
	PROGRESS_TOTAL=0
	for id in "${KNOWN_IDS[@]}"; do
		if is_selected "$id"; then PROGRESS_TOTAL=$((PROGRESS_TOTAL + 1)); fi
	done
	if ((PROGRESS_TOTAL > 0)); then
		info "Progression globale: 0% (0/${PROGRESS_TOTAL} suites terminées)."
	fi
}

progress_start_suite() {
	local id="$1" percent current
	((PROGRESS_TOTAL > 0)) || return 0
	percent=$((PROGRESS_DONE * 100 / PROGRESS_TOTAL))
	current=$((PROGRESS_DONE + 1))
	info "Progression globale: ${percent}% (${PROGRESS_DONE}/${PROGRESS_TOTAL} terminées; ${current}/${PROGRESS_TOTAL} en cours) — $id."
}

progress_finish_suite() {
	local id="$1" result="$2" percent
	((PROGRESS_TOTAL > 0)) || return 0
	if ((PROGRESS_DONE < PROGRESS_TOTAL)); then
		PROGRESS_DONE=$((PROGRESS_DONE + 1))
	fi
	percent=$((PROGRESS_DONE * 100 / PROGRESS_TOTAL))
	info "Progression globale: ${percent}% (${PROGRESS_DONE}/${PROGRESS_TOTAL}) — $id: $result."
}

begin_suite() {
	local id="$1" label="$2"
	is_selected "$id" || return 1
	if contains_id "$id" "${SKIP_IDS[@]}"; then
		SKIP_COUNT=$((SKIP_COUNT + 1))
		SKIPPED_IDS+=("$id: --skip")
		warn "$id — désactivé pour cette exécution (--skip)."
		progress_finish_suite "$id" 'SKIP (--skip)'
		return 1
	fi
	if ((FAIL_FAST && FAIL_COUNT > 0)); then return 1; fi
	printf '\n%b=== %s [%s] ===%b\n' "$C_INFO" "$label" "$id" "$C_RESET"
	progress_start_suite "$id"
	return 0
}

skip_suite() {
	local id="$1" label="$2" reason="$3"
	begin_suite "$id" "$label" || return 0
	SKIP_COUNT=$((SKIP_COUNT + 1))
	SKIPPED_IDS+=("$id: $reason")
	warn "$label — $reason"
	progress_finish_suite "$id" 'SKIP'
}

print_command() {
	local cwd="$1"; shift
	printf '  cd %q &&' "$cwd"
	printf ' %q' "$@"
	printf '\n'
}

suite_fingerprint() {
	local id="$1" cwd="$2"
	shift 2
	python3 - "$ROOT_DIR" "$id" "$cwd" "$@" <<'PY'
import hashlib
import os
import re
import subprocess
import sys
from pathlib import Path

root = Path(sys.argv[1]).resolve()
suite_id = sys.argv[2]
cwd = Path(sys.argv[3]).resolve()
command = sys.argv[4:]
fingerprint_mode = os.environ.get('RUN_ALL_TEST_FINGERPRINT_MODE', 'current')
legacy_ref = os.environ.get('RUN_ALL_TEST_LEGACY_REF', '')
if not cwd.is_dir():
    raise SystemExit(2)

ignored_dirs = {
    '.git', '.venv', 'venv', '__pycache__', '.pytest_cache', '.mypy_cache',
    '.ruff_cache', '.nox', '.tox', '.cache', 'node_modules', '.next', '.nuxt',
    '.svelte-kit', '.turbo', '.parcel-cache', '.gradle', '.idea', 'target',
    'build', 'dist', 'out', 'coverage', 'obj', '.vm-base',
}
ignored_suffixes = {
    '.o', '.a', '.so', '.dylib', '.dll', '.class', '.pyc', '.pyo', '.log',
    '.gcda', '.gcno', '.profraw', '.profdata', '.tmp', '.swp',
}
digest = hashlib.sha256()

def add_text(value):
    digest.update(value.encode('utf-8', errors='surrogateescape'))
    digest.update(b'\0')

def add_file(path, label):
    add_text(label)
    add_text('mode:' + oct(path.stat().st_mode & 0o777))
    with path.open('rb') as source:
        while True:
            block = source.read(1024 * 1024)
            if not block:
                break
            digest.update(block)
    digest.update(b'\0')

def add_legacy_runner(ref):
    listing = subprocess.run(
        ['git', '-C', str(root), 'ls-tree', ref, '--', 'run_all_test.sh'],
        check=True, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True,
    ).stdout.strip()
    if not listing:
        raise SystemExit(2)
    mode_field = listing.split(None, 1)[0]
    mode = oct(int(mode_field, 8) & 0o777)
    previous = subprocess.run(
        ['git', '-C', str(root), 'show', f'{ref}:run_all_test.sh'],
        stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
    )
    if previous.returncode != 0:
        raise SystemExit(2)
    runner = root / 'run_all_test.sh'
    add_text('runner:' + str(runner))
    add_text('mode:' + mode)
    digest.update(previous.stdout)
    digest.update(b'\0')

def fingerprint_value(value):
    # Some suites use state or a temporary project copy under the random /tmp
    # run directory. Normalize it so unchanged suites can reuse their cache.
    if suite_id in {'born2beroot-vm', 'so_long'}:
        return re.sub(r'/tmp/run_all_test\.[^/]+', '/tmp/run_all_test.<RUN>', value)
    return value

if fingerprint_mode == 'legacy':
    add_text('run_all_test_cache_v1')
elif fingerprint_mode == 'current':
    add_text('run_all_test_cache_v2')
else:
    raise SystemExit(2)
add_text(suite_id)
add_text(str(root))
add_text(fingerprint_value(str(cwd)))
add_text('\0'.join(fingerprint_value(arg) for arg in command))
if fingerprint_mode == 'legacy':
    if not legacy_ref:
        raise SystemExit(2)
    add_legacy_runner(legacy_ref)

scope = cwd
for index, arg in enumerate(command[:-1]):
    if arg in ('-f', '--file'):
        candidate = Path(command[index + 1])
        if not candidate.is_absolute():
            candidate = cwd / candidate
        if candidate.is_file():
            scope = candidate.resolve().parent
            break
if scope.name.lower() == 'tests':
    scope = scope.parent

file_entries = []
try:
    scope_rel = scope.relative_to(root)
    pathspec = str(scope_rel) if str(scope_rel) != '.' else '.'
    listing = subprocess.run(
        ['git', '-C', str(root), 'ls-files', '-z', '--cached', '--others',
         '--exclude-standard', '--', pathspec],
        check=True, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
    ).stdout
    for raw_path in listing.split(b'\0'):
        if not raw_path:
            continue
        repo_rel = Path(os.fsdecode(raw_path))
        try:
            relative = repo_rel.relative_to(scope_rel)
        except ValueError:
            continue
        if any(part in ignored_dirs or part.endswith('.dSYM') for part in repo_rel.parts):
            continue
        if repo_rel.suffix.lower() in ignored_suffixes or repo_rel.name.startswith('bin_test_'):
            continue
        file_entries.append((root / repo_rel, relative))
except (ValueError, subprocess.CalledProcessError):
    # Temporary/external test projects are not in this repository's Git index.
    for directory, dirs, files in os.walk(scope, topdown=True, followlinks=False):
        base = Path(directory)
        kept_dirs = []
        for name in sorted(dirs):
            child = base / name
            if name in ignored_dirs or name.endswith('.dSYM'):
                continue
            if child.is_symlink():
                file_entries.append((child, child.relative_to(scope)))
                continue
            kept_dirs.append(name)
        dirs[:] = kept_dirs
        for name in sorted(files):
            path = base / name
            if path.suffix.lower() not in ignored_suffixes and not name.startswith('bin_test_'):
                file_entries.append((path, path.relative_to(scope)))

for path, relative in sorted(file_entries, key=lambda item: str(item[1])):
    label = str(relative)
    if path.is_symlink():
        add_text('link:' + label)
        add_text(os.readlink(path))
    elif path.is_file():
        add_file(path, 'file:' + label)
    elif path.is_dir():
        try:
            revision = subprocess.run(
                ['git', '-C', str(path), 'rev-parse', 'HEAD'], check=True,
                stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True,
            ).stdout.strip()
        except subprocess.CalledProcessError:
            add_text('directory:' + label)
        else:
            add_text('submodule:' + label)
            add_text(revision)
    else:
        add_text('missing:' + label)

# External tester scripts passed as arguments are part of the result too.
for arg in command:
    candidate = Path(arg)
    if not candidate.is_absolute():
        candidate = cwd / candidate
    if not candidate.is_file():
        continue
    resolved = candidate.resolve()
    try:
        resolved.relative_to(scope)
    except ValueError:
        add_file(resolved, 'external:' + str(resolved))

print(digest.hexdigest())
PY
}

cache_log_is_clean() {
	local log_file="$1" suite_id="$2"
	python3 - "$log_file" "$suite_id" <<'PY'
import re
import sys
from pathlib import Path

text = Path(sys.argv[1]).read_text(encoding='utf-8', errors='replace')
suite_id = sys.argv[2]
text = re.sub(r'\x1b\[[0-?]*[ -/]*[@-~]', '', text)
severity_line = re.compile(
    r'^\s*\[(?:warn(?:ing)?|error|fatal)\]\s*'
    r'|^\s*(?:warn(?:ing)?|error|fatal)\b'
    r'|\b(?:warn(?:ing)?|error|fatal)\s*:'
    r'|^\s*warnings?\s+summary\b'
    r'|^\s*(?:npm|yarn|pnpm)\s+(?:warn(?:ing)?|error)\b',
    re.IGNORECASE,
)
warning_type = re.compile(r'\b[A-Za-z_][A-Za-z0-9_]*Warning\b')
failure_line = re.compile(
    r'^\s*\[(?:fail(?:ed|ure)?)\]\s*'
    r'|^\s*(?:fail(?:ed|ure)?)\b',
    re.IGNORECASE,
)
zero_failure_summary = re.compile(
    r'^\s*(?:failed|failures?)\s*[:=]\s*0(?:\s*/\s*\d+)?\s*$',
    re.IGNORECASE,
)
explicit_skip = re.compile(
    r'^\s*(?:\[\s*SKIP(?:PED)?\s*\]|SKIP(?:PED)?\b)'
    r'|^\s*\[(?:INFO|WARN)\]\s+(?:tests?|test execution)\s+'
    r'(?:are\s+)?skip(?:ped|ping)\b',
    re.IGNORECASE,
)
zero_skip = re.compile(
    r'\b0\s+(?:(?:tests?|checks?)\s+)?(?:skip(?:s|ped)?|ignored)\b'
    r'|\b(?:skip(?:s|ped)?|ignored)\s*[:=]\s*0\b'
    r'|\b(?:skip(?:s|ped)?|ignored)\s+0\s+(?:tests?|checks?)\b'
    r'|\b(?:tests?|checks?)\s+(?:skipped|ignored)\s*[:=]\s*0\b',
    re.IGNORECASE,
)
positive_skip = re.compile(
    r'\b([1-9]\d*)\s+(?:(?:tests?|checks?)\s+)?(?:skip(?:s|ped)?|ignored)\b'
    r'(?!\s*[:=]?\s*0(?:\s*/\s*\d+)?\b)'
    r'|\b(?:skip(?:s|ped)?|ignored)\s*[:=]\s*([1-9]\d*)\b'
    r'|\b(?:tests?|checks?)\s+(?:skipped|ignored)\s*[:=]\s*([1-9]\d*)\b'
    r'|\b(?:skipped|ignored)\s+([1-9]\d*)\s+(?:tests?|checks?)\b',
    re.IGNORECASE,
)
positive_count = re.compile(
    r'\b(?:warnings?|errors?|failed|failures?)\s*[:=]?\s*([1-9]\d*)\b'
    # In summaries such as "Passed: 3408 Failed: 0", do not read the passed
    # count as a failure count merely because the next label is "Failed".
    r'|\b([1-9]\d*)\s+(?:warnings?|errors?|failures?|skips?|skipped|ignored|failed)\b'
    r'(?!\s*[:=]?\s*0(?:\s*/\s*\d+)?\b)'
    r'|\b([1-9]\d*)\s+tests?\s+failed\b',
    re.IGNORECASE,
)
passing_assertion = re.compile(r'^\s*\[PASS\](?:\s|$)', re.IGNORECASE)
fwa_service_loader_note = re.compile(
    r'\bskipped from being wired in via Service Loaders\b', re.IGNORECASE,
)
test_summary_or_skip_count = re.compile(
    r'\btests?\s+run\s*:\s*\d+'
    r'|\b(?:tests?|checks?)\s+(?:skipped|ignored)\s*[:=]\s*[1-9]\d*',
    re.IGNORECASE,
)
rejected = []
for line_number, line in enumerate(text.splitlines(), start=1):
    # The pinned community project emits these two informational ServiceLoader
    # notes; they are not skipped JUnit tests. Keep this exception scoped to
    # that suite and never ignore a warning/error or a test-result/count line.
    if (
        suite_id == 'fwa_community'
        and fwa_service_loader_note.search(line)
        and not severity_line.search(line)
        and not test_summary_or_skip_count.search(line)
    ):
        continue
    is_passing_assertion = passing_assertion.match(line) is not None
    has_zero_skip = zero_skip.search(line) is not None
    has_nonzero_skip = positive_skip.search(line) is not None or (
        explicit_skip.search(line) is not None and not has_zero_skip
    )
    reasons = []
    # Passing assertions may quote expected stderr from negative tests (for example, "Error:").
    if severity_line.search(line) and not is_passing_assertion:
        reasons.append('warning/error severity')
    if warning_type.search(line):
        reasons.append('Python warning type')
    if failure_line.search(line) and not zero_failure_summary.match(line):
        reasons.append('failure marker')
    if has_nonzero_skip:
        reasons.append('skip marker')
    if positive_count.search(line):
        reasons.append('positive warning/error/failure/skip count')
    if reasons:
        rejected.append((line_number, ', '.join(reasons), line.strip()))

if rejected:
    for line_number, reason, line in rejected[:5]:
        excerpt = line if len(line) <= 300 else line[:297] + '...'
        print(f'  Cache refusé — ligne {line_number} ({reason}): {excerpt}', file=sys.stderr)
    if len(rejected) > 5:
        print(f'  ... {len(rejected) - 5} autre(s) ligne(s) correspondante(s).', file=sys.stderr)
    raise SystemExit(1)
raise SystemExit(0)
PY
}

cache_db() {
	local action="$1" id="$2" fingerprint="$3" duration="${4:-0}"
	shift 4
	python3 - "$CACHE_FILE" "$CACHE_VERSION" "$action" "$id" \
		"$fingerprint" "$duration" "$@" <<'PY'
import json
import os
import sys
from datetime import datetime, timezone
from pathlib import Path

cache_path = Path(sys.argv[1])
version = int(sys.argv[2])
action = sys.argv[3]
suite_id = sys.argv[4]
fingerprint = sys.argv[5]
duration = int(sys.argv[6])
extra_args = sys.argv[7:]
legacy_fingerprint = extra_args[0] if action == 'check' and extra_args else ''
command = extra_args

def empty_cache():
    return {'version': version, 'suites': {}}

def load_cache():
    try:
        data = json.loads(cache_path.read_text(encoding='utf-8'))
    except (OSError, json.JSONDecodeError):
        return empty_cache()
    if not isinstance(data, dict) or data.get('version') != version:
        return empty_cache()
    if not isinstance(data.get('suites'), dict):
        return empty_cache()
    return data

def save_cache(data):
    cache_path.parent.mkdir(parents=True, exist_ok=True)
    temporary = cache_path.with_name(cache_path.name + f'.tmp.{os.getpid()}')
    temporary.write_text(json.dumps(data, indent=2, sort_keys=True) + '\n', encoding='utf-8')
    os.replace(temporary, cache_path)

cache = load_cache()
if action == 'fingerprint':
    entry = cache['suites'].get(suite_id, {})
    if isinstance(entry, dict) and entry.get('clean') is True:
        value = entry.get('fingerprint')
        if isinstance(value, str) and value:
            print(value)
            raise SystemExit(0)
    raise SystemExit(1)
if action == 'check':
    entry = cache['suites'].get(suite_id, {})
    if isinstance(entry, dict) and entry.get('clean') is True:
        if entry.get('fingerprint') == fingerprint:
            print(entry.get('duration_seconds', 0))
            raise SystemExit(0)
        if legacy_fingerprint and entry.get('fingerprint') == legacy_fingerprint:
            entry['fingerprint'] = fingerprint
            save_cache(cache)
            print(entry.get('duration_seconds', 0))
            raise SystemExit(0)
    raise SystemExit(1)
if action == 'remove':
    if suite_id in cache['suites']:
        del cache['suites'][suite_id]
        save_cache(cache)
    raise SystemExit(0)
if action == 'store':
    cache['suites'][suite_id] = {
        'fingerprint': fingerprint,
        'command': command,
        'clean': True,
        'duration_seconds': duration,
        'passed_at': datetime.now(timezone.utc).isoformat(timespec='seconds'),
    }
    save_cache(cache)
    raise SystemExit(0)
raise SystemExit(2)
PY
}

reset_test_environment() {
	# Ces variables sont seulement neutralisées dans le sous-processus courant.
	# Ni `export` ni `unset` ne fuit vers le shell qui a appelé run_all_test.sh.
	unset MAKE MAKEFLAGS MFLAGS GNUMAKEFLAGS MAKEOVERRIDES
	unset PYTHON PYTHONPATH PYTHONHOME PYTHONSTARTUP PYTEST_ADDOPTS PYTEST_PLUGINS
	unset CFLAGS CPPFLAGS CXXFLAGS LDFLAGS CC CXX
	unset ASAN_OPTIONS UBSAN_OPTIONS LSAN_OPTIONS MSAN_OPTIONS
	unset CONTAINER_ENGINE COMPOSE SOLONG_STATE SAMPLES QUICK
	# Prevent host B2BR_* overrides from changing the test VM's provisioning.
	unset B2BR_IMAGE B2BR_DRY_RUN B2BR_QUIET B2BR_BONUS B2BR_ROOT B2BR_CONFIG B2BR_SCRIPTS
	unset B2BR_DISK B2BR_PROVIDER B2BR_EMULATED B2BR_SYSPATH B2BR_IN_VM
	unset B2BR_VM_DIR B2BR_VM_CMD B2BR_VM_PROJECT B2BR_VM_LOGIN B2BR_VM_HOSTNAME
	unset B2BR_VM_STAGE B2BR_HOST_SSL_CNF B2BR_VM_PERSIST
	unset B2BR_PROGRESS_ENABLED B2BR_PROGRESS_TOTAL B2BR_PROGRESS_DONE
	unset JAVA_TOOL_OPTIONS JDK_JAVA_OPTIONS MAVEN_OPTS MAVEN_ARGS
	unset UV_PROJECT_ENVIRONMENT UV_CACHE_DIR BASH_ENV ENV
	unset GIT_DIR GIT_WORK_TREE GIT_INDEX_FILE GIT_COMMON_DIR GIT_OBJECT_DIRECTORY
	unset DJANGO_SETTINGS_MODULE
	export LC_ALL=C
	export PYTHONDONTWRITEBYTECODE=1
}

codexion_progress_filter() {
	local expected_total="$1" verbose="$2"
	awk -v expected_total="$expected_total" -v verbose="$verbose" '
	function report(percent, completed, total) {
		if (percent > last_percent) {
			printf "[run_all_test] Codexion: %d%% (%d/%d contrôles terminés).\n", percent, completed, total
			fflush()
			last_percent = percent
		}
	}
	BEGIN {
		completed = 0
		last_percent = -1
		actual_total = 0
	}
	{
		if (verbose) print
		line = $0
		sub(/^[[:space:]]+/, "", line)
		if (substr(line, 1, 6) == "[ OK ]" || substr(line, 1, 6) == "[WARN]" || substr(line, 1, 6) == "[FAIL]") {
			completed++
			percent = int((completed * 100 + expected_total - 1) / expected_total)
			if (percent > 99) percent = 99
			report(percent, completed, expected_total)
		}
		if ($1 == "Total" && $2 == ":" && $3 ~ /^[0-9]+$/)
			actual_total = $3 + 0
	}
	END {
		if (actual_total > 0) {
			if (completed >= actual_total) percent = 100
			else percent = int(completed * 100 / actual_total)
			report(percent, completed, actual_total)
		}
	}'
}

print_codexion_failure_details() {
	local project_dir="$1" summary_file
	local failed_log found=0
	summary_file="$project_dir/test_logs/SUMMARY.txt"
	[[ -r "$summary_file" ]] || return 0
	while IFS= read -r failed_log; do
		failed_log="${failed_log##*-> }"
		failed_log="${failed_log#"${failed_log%%[![:space:]]*}"}"
		[[ -n "$failed_log" && -r "$project_dir/test_logs/$failed_log" ]] || continue
		if ((found == 0)); then
			printf '  Détails du testeur Codexion:\n'
		fi
		found=1
		printf '  %s\n' "$failed_log"
		awk '/^=== VERDICT: FAIL ===$/ { show = 1; next } show { print "    " $0 }' \
			"$project_dir/test_logs/$failed_log"
	done < <(awk '$1 == "[FAIL]" { print }' "$summary_file")
}

run_suite() {
	local id="$1" label="$2" cwd="$3"
	shift 3
	local command_name="$1"
	local fingerprint='' cached_elapsed='' post_fingerprint=''
	local legacy_ref='' legacy_fingerprint='' cached_fingerprint=''
	local cache_hit=0
	local -a legacy_refs=()
	begin_suite "$id" "$label" || return 0

	if [[ ! -d "$cwd" ]]; then
		SKIP_COUNT=$((SKIP_COUNT + 1))
		SKIPPED_IDS+=("$id: dossier absent")
		warn "$label — dossier absent: $cwd"
		progress_finish_suite "$id" 'SKIP (dossier absent)'
		return 0
	fi
	if ((DRY_RUN)); then
		PLAN_COUNT=$((PLAN_COUNT + 1))
		print_command "$cwd" "$@"
		return 0
	fi
	if ! command -v "$command_name" >/dev/null 2>&1; then
		SKIP_COUNT=$((SKIP_COUNT + 1))
		SKIPPED_IDS+=("$id: commande absente ($command_name)")
		warn "$label — commande absente: $command_name"
		progress_finish_suite "$id" 'SKIP (commande absente)'
		return 0
	fi

	if ! fingerprint="$(suite_fingerprint "$id" "$cwd" "$@" 2>/dev/null)"; then
		warn "$label — empreinte impossible; la suite sera exécutée sans cache."
		fingerprint=''
	fi
	if [[ -n "$fingerprint" ]] && ((RERUN_ALL == 0 && VERBOSE == 0)); then
		if cached_elapsed="$(cache_db check "$id" "$fingerprint" 0 2>/dev/null)"; then
			cache_hit=1
		elif cached_fingerprint="$(cache_db fingerprint "$id" "" 0 2>/dev/null)"; then
			# v1 included the global runner in every suite key. Search its Git
			# history only for an existing stale entry, then migrate the match.
			mapfile -t legacy_refs < <(git -C "$ROOT_DIR" log --all --format=%H -- run_all_test.sh 2>/dev/null)
			for legacy_ref in "${legacy_refs[@]}"; do
				[[ -n "$legacy_ref" ]] || continue
				if ! legacy_fingerprint="$(RUN_ALL_TEST_FINGERPRINT_MODE=legacy RUN_ALL_TEST_LEGACY_REF="$legacy_ref" suite_fingerprint "$id" "$cwd" "$@" 2>/dev/null)"; then
					continue
				fi
				[[ "$legacy_fingerprint" == "$cached_fingerprint" ]] || continue
				if cached_elapsed="$(cache_db check "$id" "$fingerprint" 0 "$legacy_fingerprint" 2>/dev/null)"; then
					cache_hit=1
					break
				fi
			done
		fi
		if ((cache_hit)); then
			CACHE_COUNT=$((CACHE_COUNT + 1))
			if [[ "$id" == "piscine42" ]]; then
				info "CACHE HIT $id — dernière confirmation propre: 100% (suite inchangée; tests non relancés, dernier run: ${cached_elapsed}s)."
			else
				info "CACHE HIT $id — réussite propre inchangée (dernier run: ${cached_elapsed}s)."
			fi
			progress_finish_suite "$id" 'CACHE HIT'
			return 0
		fi
	fi
	if [[ -n "$fingerprint" ]] && ! cache_db remove "$id" "$fingerprint" 0 >/dev/null 2>&1; then
		warn "$label — impossible d'invalider son entrée de cache; la suite sera exécutée."
	fi

	local log_file="$RUN_DIR/logs/$id.log" start_time end_time elapsed rc
	local codexion_expected_total=158 previous_codexion_total=''
	if [[ "$id" == "codexion" && -r "$cwd/test_logs/SUMMARY.txt" ]]; then
		previous_codexion_total="$(awk '$1 == "Total" && $2 == ":" { print $3; exit }' "$cwd/test_logs/SUMMARY.txt")"
		if [[ "$previous_codexion_total" =~ ^[1-9][0-9]*$ ]]; then
			codexion_expected_total="$previous_codexion_total"
		fi
	fi
	RUN_COUNT=$((RUN_COUNT + 1))
	start_time=$SECONDS
	if [[ "$id" == "codexion" ]]; then
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file" | codexion_progress_filter "$codexion_expected_total" "$VERBOSE"
		rc=${PIPESTATUS[0]}
	elif ((VERBOSE)); then
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file"
		rc=${PIPESTATUS[0]}
	elif [[ "$id" == "born2beroot-vm" ]]; then
		# Relay the end-to-end Born2BeRoot VM/setup/test percentages without
		# flooding the terminal with every assertion and community-test line.
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file" | grep --line-buffered '^B2BR_PROGRESS:'
		rc=${PIPESTATUS[0]}
	elif [[ "$id" == "push_swap" ]]; then
		# Relay push_swap layer percentages while preserving the complete log.
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file" | grep --line-buffered '^PUSHSWAP_PROGRESS:'
		rc=${PIPESTATUS[0]}
	elif [[ "$id" == "pipex" ]]; then
		# Relay Pipex's layer/tester percentages while preserving full logs.
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file" | grep --line-buffered '^PIPEX_PROGRESS:'
		rc=${PIPESTATUS[0]}
	elif [[ "$id" == "ft_printf" ]]; then
		# Keep the full output in the log, but show only progress markers live.
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file" | grep --line-buffered '^FTPRINTF_PROGRESS:'
		rc=${PIPESTATUS[0]}
	elif [[ "$id" == "get_next_line" ]]; then
		# Relay phase percentages while keeping verbose tester output in the log.
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file" | grep --line-buffered '^GNL_PROGRESS:'
		rc=${PIPESTATUS[0]}
	elif [[ "$id" == "piscine42" ]]; then
		# Relay per-driver confirmation percentages without flooding the terminal.
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file" | grep --line-buffered '^PISCINE42_PROGRESS:'
		rc=${PIPESTATUS[0]}
	elif [[ "$id" == "ft_transcendence" ]]; then
		# Relay periodic Django test progress while retaining the complete suite log.
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file" | grep --line-buffered '^FTTRANSCENDENCE_PROGRESS:'
		rc=${PIPESTATUS[0]}
	elif [[ "$id" == "django_pool" ]]; then
		# Show d00–d08 checker progress while retaining every checker line in the suite log.
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) 2>&1 | tee "$log_file" | grep --line-buffered '^DJANGO_POOL_PROGRESS:'
		rc=${PIPESTATUS[0]}
	else
		(
			cd -- "$cwd" || exit 125
			reset_test_environment
			[[ ! -x .venv/bin/python ]] || PATH="$PWD/.venv/bin:$PATH"
			"$@"
		) >"$log_file" 2>&1
		rc=$?
	fi
	end_time=$SECONDS
	elapsed=$((end_time - start_time))
	if ((rc == 0)); then
		PASS_COUNT=$((PASS_COUNT + 1))
		printf '%bPASS%b %s (%ss) — log: %s\n' "$C_OK" "$C_RESET" "$id" "$elapsed" "$log_file"
		if [[ -n "$fingerprint" ]]; then
			if ! cache_log_is_clean "$log_file" "$id"; then
				info "$id — réussite non mise en cache: avertissement, erreur, échec ou skip détecté."
			elif ! post_fingerprint="$(suite_fingerprint "$id" "$cwd" "$@" 2>/dev/null)"; then
				warn "$id — empreinte finale impossible; résultat non mis en cache."
			elif [[ "$post_fingerprint" != "$fingerprint" ]]; then
				info "$id — fichiers modifiés pendant les tests; résultat non mis en cache."
			elif ! cache_db store "$id" "$fingerprint" "$elapsed" "$@" >/dev/null 2>&1; then
				warn "$id — impossible d'enregistrer la réussite dans le cache JSON."
			else
				info "$id — réussite propre enregistrée dans le cache JSON."
			fi
		fi
	else
		FAIL_COUNT=$((FAIL_COUNT + 1))
		FAILED_IDS+=("$id (code $rc)")
		printf '%bFAIL%b %s (code %s, %ss) — log: %s\n' "$C_ERR" "$C_RESET" "$id" "$rc" "$elapsed" "$log_file"
		if ((!VERBOSE)); then
			printf '%s\n' '  --- fin du journal ---'
			tail -n 35 "$log_file" | sed 's/^/  /'
			printf '%s\n' '  --- fin ---'
		fi
		if [[ "$id" == "codexion" ]]; then
			print_codexion_failure_details "$cwd"
		fi
	fi
	if ((rc == 0)); then
		progress_finish_suite "$id" 'PASS'
	else
		progress_finish_suite "$id" "FAIL (code $rc)"
	fi
}

skip_if_dependency_missing() {
	local id="$1" label="$2" cwd="$3" module="$4" reason="$5"
	if ((DRY_RUN)); then return 1; fi
	local python_bin=python3
	[[ ! -x "$cwd/.venv/bin/python" ]] || python_bin="$cwd/.venv/bin/python"
	if ! command -v "$python_bin" >/dev/null 2>&1 || \
		! env -u PYTHONPATH -u PYTHONHOME "$python_bin" -c "import $module" >/dev/null 2>&1; then
		skip_suite "$id" "$label" "$reason"
		return 0
	fi
	return 1
}

ports_in_use() {
	python3 - "$@" <<'PY'
import socket
import sys
busy = []
for value in sys.argv[1:]:
    port = int(value)
    sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    try:
        sock.bind(("127.0.0.1", port))
    except OSError:
        busy.append(str(port))
    finally:
        sock.close()
print(",".join(busy))
PY
}

runtime_reachable() {
	if command -v docker >/dev/null 2>&1 && docker info >/dev/null 2>&1; then return 0; fi
	if command -v podman >/dev/null 2>&1 && podman info >/dev/null 2>&1; then return 0; fi
	return 1
}

main() {
	info "Dépôt: $ROOT_DIR"
	if ((DRY_RUN)); then
		info 'Mode dry-run: aucune suite ne sera lancée et aucun fichier temporaire ou cache ne sera créé.'
	else
		info "Cache JSON des réussites propres: $CACHE_FILE"
		if ((RERUN_ALL)); then
			info 'Option --rerun-all active: les suites en cache seront relancées.'
		fi
		RUN_DIR="$(mktemp -d "/tmp/run_all_test.XXXXXX")" || {
			error 'impossible de créer le dossier temporaire des journaux.'
			return 2
		}
		mkdir -p "$RUN_DIR/logs" "$RUN_DIR/work"
		# Les données temporaires VM/so_long sont dans ce sous-dossier unique;
		# seules ces données à nous seront supprimées, jamais le dépôt.
		trap '[[ -z "${RUN_DIR:-}" || ! -d "$RUN_DIR/work" ]] || rm -rf -- "$RUN_DIR/work"' EXIT
	fi
	if ((!DRY_RUN)); then initialize_run_progress; fi

	# Projets C/C++ et systèmes.
	run_suite born2beroot 'Born2BeRoot (contrôles statiques)' "$ROOT_DIR/born2beroot" \
		bash tests/run_tests.sh --static
	if ((WITH_VM)); then
		if ((DRY_RUN)); then
			run_suite born2beroot-vm 'Born2BeRoot (VM émulée, cas + communauté)' "$ROOT_DIR/born2beroot" bash tests/run_tests.sh --bonus --cases --community --image /tmp/run_all_test_vm
			info 'Lors de l’exécution réelle, born2beroot/ est copié dans /tmp avant ces tests; son .vm-base du dépôt reste intact.'
		elif command -v unshare >/dev/null 2>&1 && command -v tar >/dev/null 2>&1 && unshare --user --map-root-user true >/dev/null 2>&1; then
			local b2br_copy="$RUN_DIR/work/born2beroot-project"
			local b2br_verbose_args=()
			if ((VERBOSE)); then b2br_verbose_args+=(--verbose); fi
			mkdir -p "$b2br_copy"
			if tar -C "$ROOT_DIR/born2beroot" --exclude='./tests/.vm-base' --exclude='.git' -cf - . | tar -C "$b2br_copy" -xf -; then
				run_suite born2beroot-vm 'Born2BeRoot (VM émulée, cas + communauté)' "$b2br_copy" env B2BR_IMAGE="$RUN_DIR/work/born2beroot-image" bash tests/run_tests.sh --bonus --cases --community --image "$RUN_DIR/work/born2beroot-image" "${b2br_verbose_args[@]}"
			else
				FAIL_COUNT=$((FAIL_COUNT + 1))
				FAILED_IDS+=("born2beroot-vm (copie temporaire impossible)")
				error 'copie temporaire de born2beroot impossible.'
			fi
		else
			skip_suite born2beroot-vm 'Born2BeRoot (VM émulée, cas + communauté)' 'unshare ou tar indisponible; espaces de noms utilisateurs interdits par le noyau.'
		fi
	else
		skip_suite born2beroot-vm 'Born2BeRoot (VM émulée, cas + communauté)' 'option désactivée; utiliser --with-vm.'
	fi

	run_suite libft 'Libft' "$ROOT_DIR/libft/tests" make test
	run_suite exam_rank02-libft 'Exam Rank 02 / libft embarquée' "$ROOT_DIR/exam_rank02/libft/tests" make test
	run_suite minishell-libft 'Minishell / libft embarquée' "$ROOT_DIR/minishell/libft/tests" make test
	run_suite push_swap-libft 'Push_swap / libft embarquée' "$ROOT_DIR/push_swap/libft/tests" make test
	run_suite so_long-libft 'so_long / libft' "$ROOT_DIR/so_long/libft/tests" make test
	run_suite so_long-libft-nested 'so_long / libft imbriquée' "$ROOT_DIR/so_long/libft/libft/tests" make test
	run_suite get_next_line 'get_next_line (strict + testeurs)' "$ROOT_DIR/get_next_line" \
		bash run_tests.sh --strict
	run_suite ft_printf 'ft_printf (avec testeur de référence)' "$ROOT_DIR/ft_printf" \
		bash run_tests.sh --full
	run_suite minitalk 'Minitalk' "$ROOT_DIR/minitalk" \
		python3 tests/minitalk_full_test.py
	run_suite piscine42 'Piscine 42' "$ROOT_DIR/piscine42" bash run_all_tests.sh
	run_suite fdf 'FdF (tests headless)' "$ROOT_DIR/fdf" bash tests/run_tests.sh
	run_suite fract-ol "Fract'ol (tests headless)" "$ROOT_DIR/fract-ol" bash tests/run_tests.sh
	run_suite push_swap 'Push_swap (suite complète)' "$ROOT_DIR/push_swap" \
		bash run_tests.sh
	run_suite minishell 'Minishell' "$ROOT_DIR/minishell" bash tests/run_tests.sh
	run_suite philosophers 'Philosophers (mandatory + bonus)' "$ROOT_DIR/philosophers" \
		python3 tests/test_philo.py
	run_suite pipex 'Pipex (mandatory + bonus + mémoire + communauté)' "$ROOT_DIR/pipex" \
		bash run_tests.sh
	if ((DRY_RUN)); then
		run_suite so_long 'so_long (toutes les couches)' "$ROOT_DIR/so_long" \
			bash run_tests.sh
	else
		run_suite so_long 'so_long (toutes les couches)' "$ROOT_DIR/so_long" \
			env SOLONG_STATE="$RUN_DIR/work/so_long" bash run_tests.sh
	fi
	run_suite codexion-build 'Codexion (compilation, aucun test local fourni)' "$ROOT_DIR/codexion" make all

	# Suites Python/statique; les dépendances manquantes sont indiquées en SKIP.
	if skip_if_dependency_missing piscine_python 'Piscine Python (suite maison)' \
		"$ROOT_DIR/piscine_python" pytest 'pytest absent du Python système et de .venv.'; then :
	else
		run_suite piscine_python 'Piscine Python (suite maison)' "$ROOT_DIR/piscine_python" \
			python3 run_tests.py
	fi
	if ((WITH_EXTERNAL)); then
		local_python_reference
	else
		skip_suite piscine_python_reference 'Piscine Python (checker de référence 00–08)' \
			'option désactivée avec --no-external.'
	fi
	if skip_if_dependency_missing a_maze_ing 'A-Maze-ing' "$ROOT_DIR/a_maze_ing" \
		pytest 'pytest absent du Python système et de .venv.'; then :
	else
		run_suite a_maze_ing 'A-Maze-ing' "$ROOT_DIR/a_maze_ing" \
			python3 -m pytest tests/ -q
	fi
	if skip_if_dependency_missing fly_in 'Fly-In' "$ROOT_DIR/fly_in" \
		pytest 'pytest absent du Python système et de .venv.'; then :
	else
		run_suite fly_in 'Fly-In' "$ROOT_DIR/fly_in" make test
	fi
	if skip_if_dependency_missing inception 'Inception (suite statique)' "$ROOT_DIR/inception" yaml \
		'PyYAML absent du Python système et de .venv.'; then :
	else
		run_suite inception 'Inception (suite statique)' "$ROOT_DIR/inception" make test
	fi
	if skip_if_dependency_missing ft_services 'ft_services (suite statique)' "$ROOT_DIR/ft_services" yaml \
		'PyYAML absent du Python système et de .venv.'; then :
	else
		run_suite ft_services 'ft_services (suite statique)' "$ROOT_DIR/ft_services" \
			python3 tests/run_tests.py
	fi
	if ((DRY_RUN)); then
		run_suite ft_irc 'ft_irc (statique + intégration sockets)' "$ROOT_DIR/ft_irc" \
			bash -c 'make --no-print-directory && python3 tests/run_tests.py'
	else
		local -a irc_ports=()
		local port busy_ports
		for ((port=17001; port<=17030; port++)); do irc_ports+=("$port"); done
		busy_ports="$(ports_in_use "${irc_ports[@]}")"
		if [[ -n "$busy_ports" ]]; then
			skip_suite ft_irc 'ft_irc (statique + intégration sockets)' \
				"ports déjà utilisés: $busy_ports"
		else
			run_suite ft_irc 'ft_irc (statique + intégration sockets)' "$ROOT_DIR/ft_irc" \
				bash -c 'make --no-print-directory && python3 tests/run_tests.py'
		fi
	fi
	if ((DRY_RUN)); then
		run_suite webserv 'Webserv (intégration HTTP)' "$ROOT_DIR/webserv" \
			bash -c 'make --no-print-directory && python3 tests/run_tests.py'
	else
		busy_ports="$(ports_in_use 8080 8081)"
		if [[ -n "$busy_ports" ]]; then
			skip_suite webserv 'Webserv (intégration HTTP)' \
				"ports déjà utilisés: $busy_ports"
		else
			run_suite webserv 'Webserv (intégration HTTP)' "$ROOT_DIR/webserv" \
				bash -c 'make --no-print-directory && python3 tests/run_tests.py'
		fi
	fi
	run_suite django_pool 'Django Pool (checkers d00–d08)' "$ROOT_DIR/django_pool" \
		python3 tests/run_all.py

	run_suite exam_rank02 'Exam Rank 02' "$ROOT_DIR/exam_rank02" make test
	run_suite exam_rank_03 'Exam Rank 03' "$ROOT_DIR/exam_rank_03" \
		python3 tests/test_exam_rank_03.py
	run_suite exam_rank_04 'Exam Rank 04 / microshell' "$ROOT_DIR/exam_rank_04" make test
	run_suite cub3d 'Cub3d (tests headless)' "$ROOT_DIR/cub3d" bash tests/run_tests.sh
	run_suite netpratice 'NetPratice' "$ROOT_DIR/netpratice" make test
	run_suite miniRT 'MiniRT (tests headless)' "$ROOT_DIR/miniRT" bash tests/run_tests.sh
	run_suite cpp_modules 'CPP Modules 00–09' "$ROOT_DIR/cpp_modules" \
		python3 tests/test_cpp_modules.py
	run_suite ft_containers 'FT_Containers (suite + testeurs du dépôt)' "$ROOT_DIR/ft_containers" \
		make re
	run_suite exam_rank_05 'Exam Rank 05' "$ROOT_DIR/exam_rank_05" \
		python3 tests/run_tests.py
	run_suite exam_rank_06 'Exam Rank 06' "$ROOT_DIR/exam_rank_06" \
		python3 tests/run_tests.py
	if skip_if_dependency_missing ft_transcendence 'FT_Transcendence (tests Django)' \
		"$ROOT_DIR/ft_transcendence" django 'Django absent du Python système et de .venv.'; then :
	else
		run_suite ft_transcendence 'FT_Transcendence (tests Django)' "$ROOT_DIR/ft_transcendence" \
			python3 tests/run_tests.py
	fi
	if skip_if_dependency_missing pacman 'Pacman' "$ROOT_DIR/pacman" \
		pytest 'pytest absent du Python système et de .venv.'; then :
	else
		run_suite pacman 'Pacman' "$ROOT_DIR/pacman" python3 -m pytest tests/ -q
	fi
	if skip_if_dependency_missing agent_smith 'Agent Smith' "$ROOT_DIR/agent_smith" \
		pytest 'pytest absent du Python système et de .venv.'; then :
	else
		run_suite agent_smith 'Agent Smith' "$ROOT_DIR/agent_smith" \
			python3 -m pytest tests/ -q
	fi
	if skip_if_dependency_missing rag 'RAG' "$ROOT_DIR/rag" \
		pytest 'pytest absent du Python système et de .venv.'; then :
	else
		run_suite rag 'RAG' "$ROOT_DIR/rag" python3 -m pytest tests/ -q
	fi

	if [[ -x "$ROOT_DIR/call_me_maybe/.venv/bin/python" ]]; then
		if skip_if_dependency_missing call_me_maybe 'Call Me Maybe (venv existant, sans installation)' \
			"$ROOT_DIR/call_me_maybe" pytest 'pytest absent du .venv de Call Me Maybe.'; then :
		else
			run_suite call_me_maybe 'Call Me Maybe (venv existant, sans installation)' \
				"$ROOT_DIR/call_me_maybe" "$ROOT_DIR/call_me_maybe/.venv/bin/python" -m pytest -q
		fi
	else
		skip_suite call_me_maybe 'Call Me Maybe' \
			'aucun .venv de projet; pour éviter un téléchargement implicite, créer son environnement avant le runner.'
	fi
	if skip_if_dependency_missing the_answer_protocol 'The Answer Protocol' \
		"$ROOT_DIR/the_answer_protocol" pytest 'pytest absent du Python système et de .venv.'; then :
	else
		run_suite the_answer_protocol 'The Answer Protocol' "$ROOT_DIR/the_answer_protocol" make test
	fi
	run_suite piscine_java 'Piscine Java (suite standard)' "$ROOT_DIR/piscine_java" \
		python3 tests/run_tests.py

	if ((DRY_RUN)); then
		run_suite fwa_cinema 'FWA Cinema (tests locaux ex00–ex02)' \
			"$ROOT_DIR/piscine_java/fwa_cinema" \
			env LC_ALL=C.UTF-8 mvn -B clean verify
	elif ! command -v java >/dev/null 2>&1 || ! command -v javac >/dev/null 2>&1 \
		|| ! command -v mvn >/dev/null 2>&1; then
		skip_suite fwa_cinema 'FWA Cinema (tests locaux ex00–ex02)' \
			'JDK (java + javac) et Maven sont requis.'
	else
		run_suite fwa_cinema 'FWA Cinema (tests locaux ex00–ex02)' \
			"$ROOT_DIR/piscine_java/fwa_cinema" \
			env LC_ALL=C.UTF-8 mvn -B clean verify
	fi

	if ((WITH_EXTERNAL)); then
		if ((DRY_RUN)); then
			run_suite fwa_community 'FWA Cinema (tests communautaires épinglés)' \
				"$ROOT_DIR/piscine_java/fwa_cinema" \
				env LC_ALL=C.UTF-8 bash tests/run_community_tests.sh
		elif ! command -v git >/dev/null 2>&1; then
			skip_suite fwa_community 'FWA Cinema (tests communautaires épinglés)' \
				'git est requis pour cloner la référence.'
		elif ! command -v java >/dev/null 2>&1 || ! command -v javac >/dev/null 2>&1 \
			|| ! command -v mvn >/dev/null 2>&1; then
			skip_suite fwa_community 'FWA Cinema (tests communautaires épinglés)' \
				'JDK (java + javac) et Maven sont requis.'
		else
			run_suite fwa_community 'FWA Cinema (tests communautaires épinglés)' \
				"$ROOT_DIR/piscine_java/fwa_cinema" \
				env LC_ALL=C.UTF-8 bash tests/run_community_tests.sh
		fi
	else
		skip_suite fwa_community 'FWA Cinema (tests communautaires épinglés)' \
			'option désactivée avec --no-external.'
	fi

	if ((WITH_QUARKUS)); then
		if ! command -v mvn >/dev/null 2>&1; then
			local qid
			for qid in quarkus-q00 quarkus-q01 quarkus-q02 quarkus-q03 quarkus-q04; do
				skip_suite "$qid" "Quarkus ${qid#quarkus-}" 'Maven (mvn) n’est pas installé.'
			done
		else
			# Maven/JVM must keep UTF-8 path decoding even though the general test
			# environment is normalized to LC_ALL=C.
			run_suite quarkus-q00 'Quarkus Q00-REST' "$ROOT_DIR" \
				env LC_ALL=C.UTF-8 mvn -B -f piscine_java/quarkus/Q00-REST/pom.xml test
			run_suite quarkus-q01 'Quarkus Q01-CDI' "$ROOT_DIR" \
				env LC_ALL=C.UTF-8 mvn -B -f piscine_java/quarkus/Q01-CDI/pom.xml test
			if runtime_reachable; then
				run_suite quarkus-q02 'Quarkus Q02-Reactive (runtime requis)' "$ROOT_DIR" \
					env LC_ALL=C.UTF-8 mvn -B -f piscine_java/quarkus/Q02-Reactive/pom.xml test
			else
				skip_suite quarkus-q02 'Quarkus Q02-Reactive' 'Docker/Podman joignable requis pour les services de test.'
			fi
			run_suite quarkus-q03 'Quarkus Q03-Mutiny' "$ROOT_DIR" \
				env LC_ALL=C.UTF-8 mvn -B -f piscine_java/quarkus/Q03-Mutiny/pom.xml test
			if runtime_reachable; then
				run_suite quarkus-q04 'Quarkus Q04-Transactions (runtime requis)' "$ROOT_DIR" \
					env LC_ALL=C.UTF-8 mvn -B -f piscine_java/quarkus/Q04-Transactions/pom.xml test
			else
				skip_suite quarkus-q04 'Quarkus Q04-Transactions' 'Docker/Podman joignable requis pour les services de test.'
			fi
		fi
	else
		local qid
		for qid in quarkus-q00 quarkus-q01 quarkus-q02 quarkus-q03 quarkus-q04; do
			skip_suite "$qid" "Quarkus ${qid#quarkus-}" 'option désactivée; utiliser --with-quarkus.'
		done
	fi

	if ((WITH_EXTERNAL)); then
		if [[ -n "${CODEXION_TESTER:-}" ]]; then
			codexion_external
		else
			skip_suite codexion 'Codexion (testeur externe)' \
				'CODEXION_TESTER absent; lancer ./install_all.sh --codexion-tester-only ou définir cette variable.'
		fi
	else
		skip_suite codexion 'Codexion (testeur externe)' 'option désactivée avec --no-external.'
	fi

	if ((DRY_RUN)); then
		printf '\n%bPlan: %d suite(s) sélectionnée(s). Aucun test exécuté.%b\n' \
			"$C_INFO" "$PLAN_COUNT" "$C_RESET"
		return 0
	fi

	printf '\n%b================ RÉSUMÉ ================%b\n' "$C_INFO" "$C_RESET"
	printf '  Exécutées : %d\n  Réussies  : %d\n  Échouées  : %d\n  Ignorées  : %d\n  Cache hits: %d\n' \
		"$RUN_COUNT" "$PASS_COUNT" "$FAIL_COUNT" "$SKIP_COUNT" "$CACHE_COUNT"
	if ((${#FAILED_IDS[@]})); then
		printf '\nÉchecs:\n'
		printf '  - %s\n' "${FAILED_IDS[@]}"
	fi
	if ((${#SKIPPED_IDS[@]})); then
		printf '\nSuites ignorées:\n'
		printf '  - %s\n' "${SKIPPED_IDS[@]}"
	fi
	if ((PROGRESS_TOTAL > 0)); then
		if ((PROGRESS_DONE == PROGRESS_TOTAL)); then
			info "Progression finale: 100% (${PROGRESS_DONE}/${PROGRESS_TOTAL} suites traitées)."
		else
			info "Progression finale: $((PROGRESS_DONE * 100 / PROGRESS_TOTAL))% (${PROGRESS_DONE}/${PROGRESS_TOTAL}); exécution interrompue avant les suites restantes."
		fi
	fi
	printf '\nJournaux complets: %s/logs\n' "$RUN_DIR"
	if ((FAIL_COUNT > 0)); then return 1; fi
	if ((STRICT_SKIPS && SKIP_COUNT > 0)); then return 1; fi
	return 0
}

local_python_reference() {
	local student_root="$ROOT_DIR/piscine_python"
	local trace_root="$student_root/.reference-checker-traces"
	local tester="${PISCINE_PYTHON_TESTER:-$student_root/reference_checker/checker.py}"
	[[ "$tester" == /* ]] || tester="$CALLER_DIR/$tester"
	if [[ -d "$tester" ]]; then tester="$tester/checker.py"; fi
	if [[ ! -f "$tester" ]]; then
		skip_suite piscine_python_reference 'Piscine Python (checker de référence 00–08)' "checker introuvable: $tester"
		return 0
	fi
	run_suite piscine_python_reference 'Piscine Python (checker de référence 00–08)' "$student_root" \
		bash -c '
			set -u
			tester=$1
			root=$2
			trace_root=$3
			status=0
			for number in 0 1 2 3 4 5 6 7 8; do
				module_dir=$(printf "%02d" "$number")
				if ! python3 "$tester" \
					--student-dir "$root/module$module_dir" \
					--module "$number" \
					--trace-dir "$trace_root/module$module_dir"; then
					status=1
				fi
			done
			exit "$status"
		' _ "$tester" "$student_root" "$trace_root"
}

codexion_external() {
	local tester="${CODEXION_TESTER:-}"
	[[ "$tester" == /* ]] || tester="$CALLER_DIR/$tester"
	if [[ ! -f "$tester" ]]; then
		skip_suite codexion 'Codexion (testeur externe)' \
			'CODEXION_TESTER doit pointer vers un script externe existant.'
		return 0
	fi
	run_suite codexion 'Codexion (testeur externe)' "$ROOT_DIR/codexion" \
		bash -c 'set -e; make --no-print-directory; bash "$1" "$PWD" --no-valgrind' _ "$tester"
}

main
