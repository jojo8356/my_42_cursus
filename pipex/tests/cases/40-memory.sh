#!/usr/bin/env bash
# Memory: "your program mustn't have memory leaks" (III.2).
#
# AddressSanitizer + LeakSanitizer always check both binaries and catch
# out-of-bounds access. When available, Valgrind adds a separate check for
# still-reachable allocations on the execve error path. Both binaries are
# rebuilt with sanitizers so the check does not silently test an old build.

set -uo pipefail
cd "$(dirname "$0")/../.." || exit 1

TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
PASS=0
FAIL=0
ok() { PASS=$((PASS + 1)); }
ko() { FAIL=$((FAIL + 1)); printf '  \033[31m[KO]\033[0m %s\n' "$1"; }

CFLAGS="-Wall -Wextra -Werror -g -fsanitize=address,undefined"
MAND="src/main.c src/pipex_error.c src/pipex_split.c src/pipex_path.c src/pipex_exec.c src/pipex_run.c"
BONS="src/main_bonus.c src/pipex_error.c src/pipex_split.c src/pipex_path.c src/pipex_exec.c src/bonus/pipex_run_bonus.c src/bonus/pipex_child_bonus.c src/bonus/pipex_here_doc_bonus.c"

if ! make -C libft >"$TMP/libft.log" 2>&1; then
	ko "libft build failed"
	sed -n '1,8p' "$TMP/libft.log"
	printf '\n  \033[1;34mmemory\033[0m: %d passed, %d failed\n' "$PASS" "$FAIL"
	exit 1
fi

echo "== 1. Sanitizer builds =="
if cc $CFLAGS -I include $MAND libft/libft.a -o "$TMP/pipex_m" 2>"$TMP/err"; then ok
else ko "sanitizer build of the mandatory part failed"; head -5 "$TMP/err"; fi
if cc $CFLAGS -I include $BONS libft/libft.a -o "$TMP/pipex_b" 2>"$TMP/err"; then ok
else ko "sanitizer build of the bonus part failed"; head -5 "$TMP/err"; fi
[ -x "$TMP/pipex_m" ] && [ -x "$TMP/pipex_b" ] || { printf '\n  memory: 0 passed, 2 failed\n'; exit 1; }

printf 'a1\nb2\na3\n' > "$TMP/in"
printf 'x\ny\nEND\n' > "$TMP/here"
export ASAN_OPTIONS=detect_leaks=1:abort_on_error=0:exitcode=99
export UBSAN_OPTIONS=halt_on_error=0:exitcode=98

# clean_run <label> <binary> <args...>  -- stdin can be redirected by the caller
clean_run() {
	local label=$1; shift
	local rc
	timeout 60 "$@" >/dev/null 2>"$TMP/log"
	rc=$?
	if [ "$rc" -eq 99 ]; then
		ko "$label: leak detected"
		grep -E "SUMMARY|leaked" "$TMP/log" | head -2
	elif [ "$rc" -eq 98 ]; then
		ko "$label: undefined behaviour"
		head -3 "$TMP/log"
	elif grep -qE "ERROR: (AddressSanitizer|LeakSanitizer)|runtime error" "$TMP/log"; then
		ko "$label: sanitizer report"
		head -3 "$TMP/log"
	else
		ok
	fi
}

echo "== 2. Mandatory part, success paths =="
clean_run "nominal pipeline"     "$TMP/pipex_m" "$TMP/in" "grep a" "wc -w" "$TMP/o"
clean_run "empty stream"         "$TMP/pipex_m" "$TMP/in" "grep zzz" "wc -l" "$TMP/o"
clean_run "90 KB through a pipe" "$TMP/pipex_m" /etc/services cat "wc -c" "$TMP/o"

echo "== 3. Mandatory part, error paths (where leaks hide) =="
mkdir "$TMP/outdir"
touch "$TMP/unreadable"
chmod 000 "$TMP/unreadable"
clean_run "missing infile"       "$TMP/pipex_m" "$TMP/nope" cat cat "$TMP/o"
clean_run "unreadable infile"    "$TMP/pipex_m" "$TMP/unreadable" cat cat "$TMP/o"
clean_run "unwritable outfile"   "$TMP/pipex_m" "$TMP/in" cat cat "$TMP/outdir"
clean_run "missing input + output" "$TMP/pipex_m" "$TMP/nope" cat cat "$TMP/outdir"
clean_run "unknown cmd1"         "$TMP/pipex_m" "$TMP/in" "not-a-command" cat "$TMP/o"
clean_run "unknown cmd2"         "$TMP/pipex_m" "$TMP/in" cat "not-a-command" "$TMP/o"
clean_run "wrong arg count"      "$TMP/pipex_m" "$TMP/in" cat
clean_run "empty first command"  "$TMP/pipex_m" "$TMP/in" "" cat "$TMP/o"
clean_run "empty last command"   "$TMP/pipex_m" "$TMP/in" cat "" "$TMP/o"
clean_run "command with spaces"  "$TMP/pipex_m" "$TMP/in" "   " "  cat  " "$TMP/o"

echo "== 4. Bonus part, multiple pipes =="
clean_run "3 commands"           "$TMP/pipex_b" "$TMP/in" cat cat "wc -l" "$TMP/o"
clean_run "8 commands"           "$TMP/pipex_b" "$TMP/in" cat cat cat cat cat cat cat "wc -c" "$TMP/o"
clean_run "unknown in the middle" "$TMP/pipex_b" "$TMP/in" cat "not-a-command" cat "$TMP/o"
clean_run "missing infile (bonus)" "$TMP/pipex_b" "$TMP/nope" cat cat "$TMP/o"
clean_run "bonus redirection failure" "$TMP/pipex_b" "$TMP/in" "sleep 0" cat "$TMP/outdir"
clean_run "unknown first command (bonus)" "$TMP/pipex_b" "$TMP/in" "not-a-command" cat "$TMP/o"
clean_run "unknown last command (bonus)" "$TMP/pipex_b" "$TMP/in" cat "not-a-command" "$TMP/o"
clean_run "empty first command (bonus)" "$TMP/pipex_b" "$TMP/in" "" cat "$TMP/o"
clean_run "empty last command (bonus)" "$TMP/pipex_b" "$TMP/in" cat "" "$TMP/o"

echo "== 5. Bonus part, here_doc =="
clean_run "here_doc nominal"     "$TMP/pipex_b" here_doc END cat "wc -l" "$TMP/h" < "$TMP/here"
clean_run "here_doc no limiter"  "$TMP/pipex_b" here_doc END cat "wc -l" "$TMP/h" < /dev/null
clean_run "here_doc chain"       "$TMP/pipex_b" here_doc END grep x "tr a-z A-Z" cat "wc -c" "$TMP/h" < "$TMP/here"
clean_run "here_doc bad command" "$TMP/pipex_b" here_doc END "not-a-command" cat "$TMP/h" < "$TMP/here"

echo "== 6. Valgrind: inherited heap on early child exits =="
if command -v valgrind >/dev/null 2>&1; then
	if cc -Wall -Wextra -Werror -g -I include $BONS libft/libft.a -o "$TMP/pipex_b_valgrind" 2>"$TMP/valgrind-build.log"; then
		valgrind_case() {
			local label=$1
			local rc
			shift
			timeout 60 valgrind --quiet --leak-check=full --show-leak-kinds=all --errors-for-leak-kinds=all --error-exitcode=99 "$TMP/pipex_b_valgrind" "$@" > /dev/null 2>"$TMP/valgrind.log"
			rc=$?
			if [ "$rc" -eq 99 ] || [ "$rc" -eq 124 ] || [ "$rc" -ge 128 ] || grep -qE 'ERROR SUMMARY: [1-9]' "$TMP/valgrind.log"; then
				ko "$label: Valgrind reported an error"
				grep -E 'lost:|still reachable:|ERROR SUMMARY:' "$TMP/valgrind.log" | tail -8
			else
				ok
			fi
		}
		valgrind_case "unwritable outfile (#14)" "$TMP/in" "cat -e" "cat -e" "$TMP/outdir"
		valgrind_case "unwritable outfile after sleep (#15)" "$TMP/in" "sleep 0" "cat -e" "$TMP/outdir"
		valgrind_case "missing infile and outfile (#16)" "$TMP/nope" "cat -e" "cat -e" "$TMP/outdir"
		valgrind_case "unknown first command (#17)" "$TMP/in" "not-a-command" "cat -e" "$TMP/o"
		valgrind_case "unknown last command (#18)" "$TMP/in" "cat -e" "not-a-command" "$TMP/o"
		valgrind_case "empty first command (#24)" "$TMP/in" "" "cat -e" "$TMP/o"
		valgrind_case "empty last command (#25)" "$TMP/in" "cat -e" "" "$TMP/o"
	else
		ko "could not build the normal bonus binary for Valgrind"
		head -8 "$TMP/valgrind-build.log"
	fi
else
	printf '  [INFO] Valgrind unavailable; ASan/LSan checks above remain active.\n'
fi

printf '\n  \033[1;34mmemory\033[0m: %d passed, %d failed\n' "$PASS" "$FAIL"
[ "$FAIL" -eq 0 ]
