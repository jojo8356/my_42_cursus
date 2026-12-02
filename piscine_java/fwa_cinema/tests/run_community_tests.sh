#!/usr/bin/env bash
set -euo pipefail

REPOSITORY_URL="https://github.com/somethingthaticantdecide/FWA.git"
REFERENCE_COMMIT="17c7b8a04aa378967482d3f2dfd15ecd3a2e6fb8"

for tool in git java javac mvn; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        printf 'FWA community tests require %s (JDK 8+ and Maven).\n' "$tool" >&2
        exit 2
    fi
done

work_dir="$(mktemp -d "${TMPDIR:-/tmp}/fwa-community-tests.XXXXXX")"
trap 'rm -rf -- "$work_dir"' EXIT
repo_dir="$work_dir/FWA"

printf 'Cloning community FWA tests at %s\n' "$REFERENCE_COMMIT"
git clone --quiet --no-checkout "$REPOSITORY_URL" "$repo_dir"
git -C "$repo_dir" checkout --quiet --detach "$REFERENCE_COMMIT"
actual_commit="$(git -C "$repo_dir" rev-parse HEAD)"
if [[ "$actual_commit" != "$REFERENCE_COMMIT" ]]; then
    printf 'Expected community commit %s, got %s.\n' "$REFERENCE_COMMIT" "$actual_commit" >&2
    exit 1
fi

cd "$repo_dir"
LC_ALL=C.UTF-8 mvn -B -DskipTests=false clean test
