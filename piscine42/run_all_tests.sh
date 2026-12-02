#!/bin/sh
# Lance la batterie de tests du workspace piscine42.
# Usage : ./run_all_tests.sh [cible...]   (ex: ./run_all_tests.sh c00 rush01)
# Sans argument : lance tout.

ROOT="$(cd "$(dirname "$0")" && pwd)"
FAILED=0
FAILED_DRIVERS=""
RAN=0
DRIVER_TOTAL=0
DRIVER_PASSED=0
CHECKS_PASSED=0
CHECKS_FAILED=0
CHECKS_SKIPPED=0

percentage()
{
	LC_ALL=C awk -v passed="$1" -v total="$2" \
		'BEGIN { if (total > 0) printf "%.1f", passed * 100 / total; else printf "n/a" }'
}

read_driver_counts()
{
	awk '
	{
		line = $0
		gsub(/\033\[[0-9;]*m/, "", line)
		if (line ~ /:[[:space:]]*[0-9]+[[:space:]]+reussi\(s\),[[:space:]]*[0-9]+[[:space:]]+echec\(s\)/)
		{
			counts = line
			sub(/^.*:[[:space:]]*/, "", counts)
			passed = counts
			sub(/[^0-9].*$/, "", passed)
			sub(/^[0-9]+[[:space:]]+reussi\(s\),[[:space:]]*/, "", counts)
			failed = counts
			sub(/[^0-9].*$/, "", failed)
			summary_passed += passed
			summary_failed += failed
			has_summary = 1
		}
		if (line ~ /^[[:space:]]*PASS([[:space:]]|$)/)
			line_passed++
		if (line ~ /^[[:space:]]*FAIL([[:space:]]|$)/)
			line_failed++
		}
	END {
		if (has_summary)
			printf "%d %d\n", summary_passed, summary_failed
		else
			printf "%d %d\n", line_passed, line_failed
	}' "$1"
}

count_driver_skips()
{
	awk '
	{
		line = $0
		gsub(/\033\[[0-9;]*m/, "", line)
		if (line ~ /^[[:space:]]*SKIP([[:space:]]|$)/)
			count++
	}
	END { print count + 0 }' "$1"
}

print_progress()
{
	current_total_checks=$(($3 + $4))
	total_checks=$((CHECKS_PASSED + CHECKS_FAILED))
	current_percent="$(percentage "$3" "$current_total_checks")"
	driver_percent="$(percentage "$DRIVER_PASSED" "$RAN")"
	check_percent="$(percentage "$CHECKS_PASSED" "$total_checks")"
	suite_percent="$(percentage "$RAN" "$DRIVER_TOTAL")"
	printf 'PISCINE42_PROGRESS: [%d/%d] %s — %s; ce driver %d/%d (%s%%), cumul %d/%d (%s%%), drivers confirmés %d/%d (%s%%), parcours %d/%d (%s%%), SKIP: %d\n' \
		"$RAN" "$DRIVER_TOTAL" "$1" "$2" "$3" "$current_total_checks" \
		"$current_percent" "$CHECKS_PASSED" "$total_checks" "$check_percent" \
		"$DRIVER_PASSED" "$RAN" "$driver_percent" "$RAN" "$DRIVER_TOTAL" \
		"$suite_percent" "$CHECKS_SKIPPED"
}

print_driver_start()
{
	completed_drivers=$((RAN - 1))
	completed_percent="$(percentage "$completed_drivers" "$DRIVER_TOTAL")"
	printf 'PISCINE42_PROGRESS: [%d/%d] %s — démarrage; parcours %d/%d (%s%%), étape en cours 0%%\n' \
		"$RAN" "$DRIVER_TOTAL" "$1" "$completed_drivers" "$DRIVER_TOTAL" \
		"$completed_percent"
}

run_driver()
{
	driver="$1"
	if [ ! -f "$driver" ]; then
		return
	fi
	RAN=$((RAN + 1))
	log="$LOG_DIR/driver_$RAN.log"
	driver_name="$(basename "$driver" .sh | sed 's/^test_//')"
	print_driver_start "$driver_name"
	if [ "$(basename "$driver")" = "test_rush02.sh" ]; then
		# Stream Rush02's detailed progress while preserving its complete driver log.
		status_file="$LOG_DIR/driver_$RAN.status"
		(
			sh "$driver"
			driver_rc=$?
			printf '%s\n' "$driver_rc" >"$status_file"
			exit "$driver_rc"
		) 2>&1 | tee "$log"
		tee_rc=$?
		if [ -r "$status_file" ]; then
			rc="$(cat "$status_file")"
		else
			rc=125
		fi
		if [ "$tee_rc" -ne 0 ] && [ "$rc" -eq 0 ]; then
			rc=$tee_rc
		fi
	else
		if sh "$driver" >"$log" 2>&1; then
			rc=0
		else
			rc=$?
		fi
		cat "$log"
	fi

	counts="$(read_driver_counts "$log")"
	set -- $counts
	driver_checks_passed=${1:-0}
	driver_checks_failed=${2:-0}
	CHECKS_PASSED=$((CHECKS_PASSED + driver_checks_passed))
	CHECKS_FAILED=$((CHECKS_FAILED + driver_checks_failed))
	CHECKS_SKIPPED=$((CHECKS_SKIPPED + $(count_driver_skips "$log")))
	if [ "$driver_checks_failed" -gt 0 ] && [ "$rc" -eq 0 ]; then
		rc=1
	fi

	if [ "$rc" -eq 0 ]; then
		DRIVER_PASSED=$((DRIVER_PASSED + 1))
		status="PASS"
	else
		FAILED=$((FAILED + 1))
		if [ -n "$FAILED_DRIVERS" ]; then
			FAILED_DRIVERS="$FAILED_DRIVERS; "
		fi
		FAILED_DRIVERS="${FAILED_DRIVERS}${driver_name} (code $rc)"
		status="FAIL (code $rc)"
	fi
	print_progress "$driver_name" "$status" \
		"$driver_checks_passed" "$driver_checks_failed"
}

if [ $# -eq 0 ]; then
	set -- shell00 shell01 c00 c01 c02 c03 c04 c05 c06 c07 c08 c09 \
		c10 c11 c12 c13 rush00 rush01 rush02 bsq exam00 exam01 exam02 exam03
fi

for target in "$@"; do
	if [ -f "$ROOT/tests/test_${target}.sh" ]; then
		DRIVER_TOTAL=$((DRIVER_TOTAL + 1))
	fi
done

if [ "$DRIVER_TOTAL" -eq 0 ]; then
	echo "Aucun driver trouve pour: $*"
	exit 2
fi

LOG_DIR="$(mktemp -d "${TMPDIR:-/tmp}/piscine42-tests.XXXXXX")" || {
	echo "Impossible de creer le dossier temporaire pour les journaux." >&2
	exit 2
}
trap 'rm -rf "$LOG_DIR"' 0

for target in "$@"; do
	run_driver "$ROOT/tests/test_${target}.sh"
done

echo "=========================================="
total_checks=$((CHECKS_PASSED + CHECKS_FAILED))
driver_percent="$(percentage "$DRIVER_PASSED" "$RAN")"
check_percent="$(percentage "$CHECKS_PASSED" "$total_checks")"
printf 'PISCINE42_PROGRESS: Bilan — drivers confirmés %d/%d (%s%%), contrôles réussis %d/%d (%s%%), SKIP: %d\n' \
	"$DRIVER_PASSED" "$RAN" "$driver_percent" "$CHECKS_PASSED" \
	"$total_checks" "$check_percent" "$CHECKS_SKIPPED"
if [ "$FAILED" -eq 0 ]; then
	echo "TOUS LES DRIVERS SONT AU VERT ($DRIVER_PASSED/$RAN; confirmation ${driver_percent}%)"
	exit 0
fi
printf 'PISCINE42_PROGRESS: Drivers en échec: %s\n' "$FAILED_DRIVERS"
echo "$FAILED driver(s) en echec sur $RAN ($DRIVER_PASSED/$RAN confirmes; ${driver_percent}%)"
exit 1
