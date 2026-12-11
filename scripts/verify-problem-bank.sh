#!/usr/bin/env bash
# Verifies the seeded problem bank with the local JDK (no Docker needed):
#   * every reference/Main.java compiles and reproduces every tests/NNN.out exactly
#     (after normalising CRLF, trailing whitespace and trailing blank lines),
#   * every starter/Main.java compiles,
#   * every starter/main.py parses (when a Python interpreter is available).
#
# Usage:
#   scripts/verify-problem-bank.sh                 verify all problems
#   scripts/verify-problem-bank.sh --write         regenerate every .out from the reference solution
#   scripts/verify-problem-bank.sh [--write] slug  limit to the given problem slugs
#
# Only our own reference solutions are executed here; untrusted user code only ever runs in the sandbox.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BANK="$ROOT/backend/interview-service/src/main/resources/problems"
WRITE=0
SLUGS=()
for arg in "$@"; do
  case "$arg" in
    --write) WRITE=1 ;;
    -h|--help) sed -n '2,13p' "$0"; exit 0 ;;
    *) SLUGS+=("$arg") ;;
  esac
done

# Java on Windows cannot read MSYS paths like /tmp/..., so convert when running under Git Bash.
native() { if command -v cygpath >/dev/null 2>&1; then cygpath -m "$1"; else printf '%s' "$1"; fi; }

# "py -3" is the Windows Python launcher; the bare "python" on Windows may be a Store stub that fails.
PYTHON=""
for candidate in "python3" "python" "py -3"; do
  # shellcheck disable=SC2086  # word splitting is intended for "py -3"
  if command -v ${candidate%% *} >/dev/null 2>&1 && $candidate -c "import ast" >/dev/null 2>&1; then
    PYTHON="$candidate"; break
  fi
done

normalise() {
  awk '{ sub(/[ \t\r]+$/, ""); lines[NR] = $0 }
       END { n = NR; while (n > 0 && lines[n] == "") n--; for (i = 1; i <= n; i++) print lines[i] }' "$1"
}

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

if [ ${#SLUGS[@]} -eq 0 ]; then
  for dir in "$BANK"/*/; do SLUGS+=("$(basename "$dir")"); done
fi

failures=0
total_tests=0
for slug in "${SLUGS[@]}"; do
  dir="$BANK/$slug"
  status="OK"
  detail=""
  if [ ! -f "$dir/problem.json" ] || [ ! -f "$dir/reference/Main.java" ]; then
    printf '%-28s FAIL  missing problem.json or reference/Main.java\n' "$slug"
    failures=$((failures + 1)); continue
  fi

  ref_out="$WORK/$slug/ref"; starter_out="$WORK/$slug/starter"
  mkdir -p "$ref_out" "$starter_out"
  if ! javac -nowarn -encoding UTF-8 -d "$(native "$ref_out")" "$(native "$dir/reference/Main.java")" 2>"$WORK/$slug/javac.log"; then
    printf '%-28s FAIL  reference does not compile\n' "$slug"; cat "$WORK/$slug/javac.log"
    failures=$((failures + 1)); continue
  fi
  if [ -f "$dir/starter/Main.java" ] && \
     ! javac -nowarn -encoding UTF-8 -d "$(native "$starter_out")" "$(native "$dir/starter/Main.java")" 2>"$WORK/$slug/starter.log"; then
    status="FAIL"; detail="$detail starter/Main.java does not compile;"
    cat "$WORK/$slug/starter.log"
  fi
  if [ -f "$dir/starter/main.py" ]; then
    if [ -n "$PYTHON" ]; then
      # shellcheck disable=SC2086
      if ! $PYTHON -c "import ast,sys; ast.parse(open(sys.argv[1], encoding='utf-8').read())" "$(native "$dir/starter/main.py")"; then
        status="FAIL"; detail="$detail starter/main.py does not parse;"
      fi
    else
      detail="$detail (python not found: main.py not checked);"
    fi
  fi

  count=0; mismatches=0; slowest=0
  for input in "$dir"/tests/*.in; do
    [ -e "$input" ] || continue
    expected="${input%.in}.out"
    actual="$WORK/$slug/$(basename "${input%.in}").actual"
    start_ms=$(date +%s%3N)
    if ! java -Xss64m -XX:+UseSerialGC -cp "$(native "$ref_out")" Main < "$input" > "$actual" 2>"$actual.err"; then
      status="FAIL"; detail="$detail $(basename "$input") crashed;"; cat "$actual.err" | head -5
      mismatches=$((mismatches + 1)); continue
    fi
    elapsed=$(( $(date +%s%3N) - start_ms ))
    [ "$elapsed" -gt "$slowest" ] && slowest=$elapsed
    count=$((count + 1))
    if [ "$WRITE" -eq 1 ]; then
      normalise "$actual" > "$expected"
    elif [ ! -f "$expected" ] || ! diff -q <(normalise "$expected") <(normalise "$actual") >/dev/null; then
      status="FAIL"; detail="$detail $(basename "$expected") mismatch;"
      mismatches=$((mismatches + 1))
    fi
  done
  total_tests=$((total_tests + count))
  if [ "$count" -eq 0 ]; then status="FAIL"; detail="$detail no tests;"; fi
  [ "$status" = "FAIL" ] && failures=$((failures + 1))
  mode="verified"; [ "$WRITE" -eq 1 ] && mode="written"
  printf '%-28s %-4s  %2d tests %s, slowest %5d ms%s\n' "$slug" "$status" "$count" "$mode" "$slowest" "${detail:+  -- $detail}"
done

echo "----"
echo "${#SLUGS[@]} problems, $total_tests tests, $failures failing"
[ "$failures" -eq 0 ]
