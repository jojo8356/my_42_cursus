#!/usr/bin/env bash
# Run the full verification suite for ft_printf.
#   ./run_tests.sh          -> norm + differential + valgrind + sanitizers
#   ./run_tests.sh --full   -> also run the Tripouille reference tester (m + b)
set -euo pipefail
cd "$(dirname "$0")"

FULL=0
[ "${1:-}" = "--full" ] && FULL=1
TOTAL_STAGES=5
[ "$FULL" = "1" ] && TOTAL_STAGES=6
progress() { printf 'FTPRINTF_PROGRESS: %s\n' "$*"; }
stage_progress() { progress "[$1/$TOTAL_STAGES] $2"; }

tripouille_section() {
    local group="$1" section_index="$2" section_total="$3" tester="$4"
    local group_percent global_percent rc

    group_percent=$(((section_index - 1) * 100 / section_total))
    global_percent=$((TRIPOUILLE_DONE * 100 / TRIPOUILLE_TOTAL))
    stage_progress 6 "Tripouille ${group}: section ${section_index}/${section_total} ${tester} — démarrage; groupe ${group_percent}%, global ${global_percent}% (${TRIPOUILLE_DONE}/${TRIPOUILLE_TOTAL})"
    if make -C printfTester "$tester"; then
        TRIPOUILLE_DONE=$((TRIPOUILLE_DONE + 1))
        group_percent=$((section_index * 100 / section_total))
        global_percent=$((TRIPOUILLE_DONE * 100 / TRIPOUILLE_TOTAL))
        stage_progress 6 "Tripouille ${group}: section ${section_index}/${section_total} ${tester} — terminée; groupe ${group_percent}%, global ${global_percent}% (${TRIPOUILLE_DONE}/${TRIPOUILLE_TOTAL})"
    else
        rc=$?
        stage_progress 6 "Tripouille ${group}: section ${section_index}/${section_total} ${tester} — ÉCHEC (code ${rc}); global ${global_percent}% (${TRIPOUILLE_DONE}/${TRIPOUILLE_TOTAL})"
        return "$rc"
    fi
}

progress "Suite ft_printf démarrée (mode $([ "$FULL" = "1" ] && echo full || echo standard), 0%)"

echo "============================================================"
stage_progress 1 "Norminette: démarrage"
echo " 1. Norminette"
echo "============================================================"
if command -v norminette >/dev/null 2>&1; then
    if norminette --version >/dev/null 2>&1; then
        norminette src include
        stage_progress 1 "Norminette: terminée"
    else
        echo "norminette command found but broken -> skipped (reinstall with: python3 -m pip install --user --upgrade norminette)"
        stage_progress 1 "Norminette: ignorée (installation cassée)"
    fi
else
    echo "norminette not installed -> skipped (pip install norminette)"
    stage_progress 1 "Norminette: ignorée (non installée)"
fi

echo
echo "============================================================"
stage_progress 2 "Compilation mandatory + bonus: démarrage"
echo " 2. Build (mandatory then bonus), strict flags"
echo "============================================================"
make fclean
make
make bonus
stage_progress 2 "Compilation mandatory + bonus: terminée"

echo
echo "============================================================"
stage_progress 3 "Tests différentiels: démarrage (progression en pourcentage dans la boucle)"
echo " 3. Differential tests (~27 000 cases)"
echo "============================================================"
make -C tests run
stage_progress 3 "Tests différentiels: terminés"

echo
echo "============================================================"
stage_progress 4 "Valgrind: démarrage"
echo " 4. valgrind (leaks + memory errors)"
echo "============================================================"
if command -v valgrind >/dev/null 2>&1; then
    make -C tests valgrind
    stage_progress 4 "Valgrind: terminé"
else
    echo "valgrind not installed -> skipped"
    stage_progress 4 "Valgrind: ignoré (non installé)"
fi

echo
echo "============================================================"
stage_progress 5 "ASan + UBSan: démarrage"
echo " 5. AddressSanitizer + UBSan"
echo "============================================================"
make -C tests sanitize
stage_progress 5 "ASan + UBSan: terminés"

if [ "$FULL" = "1" ]; then
    echo
    echo "============================================================"
    echo " 6. Tripouille reference tester (mandatory + bonus)"
    echo "============================================================"
    if [ -d printfTester ]; then
        # Tripouille uses tput; run it with a known terminfo entry rather than
        # inheriting TERM=dumb from a non-interactive test runner.
        export TERM=xterm
        if ! command -v valgrind >/dev/null 2>&1; then
            echo "valgrind not installed -> Tripouille runs without its optional leak checker"
        fi
        mandatory_tests=(c s p d i u x upperx percent mix)
        bonus_tests=(minus 0 dot sharp space +)
        TRIPOUILLE_TOTAL=$((${#mandatory_tests[@]} + ${#bonus_tests[@]}))
        TRIPOUILLE_DONE=0
        stage_progress 6 "Tripouille: démarrage, 0% (0/${TRIPOUILLE_TOTAL} sections)"

        test_index=0
        stage_progress 6 "Tripouille mandatory: démarrage, 0% (0/${#mandatory_tests[@]})"
        for tester in "${mandatory_tests[@]}"; do
            test_index=$((test_index + 1))
            tripouille_section "mandatory" "$test_index" "${#mandatory_tests[@]}" "$tester"
        done
        stage_progress 6 "Tripouille mandatory: terminé, 100% (${#mandatory_tests[@]}/${#mandatory_tests[@]}); global $((TRIPOUILLE_DONE * 100 / TRIPOUILLE_TOTAL))% (${TRIPOUILLE_DONE}/${TRIPOUILLE_TOTAL})"

        test_index=0
        stage_progress 6 "Tripouille bonus: démarrage, 0% (0/${#bonus_tests[@]}); global $((TRIPOUILLE_DONE * 100 / TRIPOUILLE_TOTAL))% (${TRIPOUILLE_DONE}/${TRIPOUILLE_TOTAL})"
        for tester in "${bonus_tests[@]}"; do
            test_index=$((test_index + 1))
            tripouille_section "bonus" "$test_index" "${#bonus_tests[@]}" "$tester"
        done
        stage_progress 6 "Tripouille terminée: 100% (${TRIPOUILLE_DONE}/${TRIPOUILLE_TOTAL} sections)"
    else
        echo "printfTester/ not present -> skipped"
        stage_progress 6 "Tripouille: ignoré (dossier absent)"
    fi
fi

echo
echo "============================================================"
echo " ALL CHECKS COMPLETED"
echo "============================================================"
progress "Suite ft_printf terminée (100%)"
