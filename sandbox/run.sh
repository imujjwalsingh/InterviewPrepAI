#!/bin/sh
# Runs ONE test case inside a sandbox container. Invoked by the execution worker as:
#
#   docker exec -i <container> /opt/sandbox/run.sh <timeLimitMs> <command...>
#
# stdin  -> the test input, inherited by the program
# stdout -> the program's stdout (compared by the worker, outside the container)
# stderr -> the program's stderr, then one metadata line written by this script:
#           __SANDBOX_META__ exit=<code> timeMs=<wall ms> memKb=<peak RSS KB>
#
# Exit codes seen in the meta line: 137 = SIGKILL (time limit via `timeout -s KILL`, or the cgroup OOM killer;
# the worker tells them apart by elapsed time), anything else is the program's own exit code.
LIMIT_MS="$1"
shift

# Kill everything a previous test may have left running (background threads/processes). kill(-1) never signals
# PID 1 (tini) or this shell itself.
kill -9 -1 2>/dev/null

LIMIT_S="$((LIMIT_MS / 1000)).$(printf '%03d' $((LIMIT_MS % 1000)))"
START=$(date +%s%N)
/usr/bin/time -f '%M' -o /tmp/.rss timeout -s KILL "${LIMIT_S}s" "$@"
CODE=$?
END=$(date +%s%N)
RSS=$(tail -n 1 /tmp/.rss 2>/dev/null)
case "$RSS" in
  ''|*[!0-9]*) RSS=0 ;;
esac
printf '\n__SANDBOX_META__ exit=%s timeMs=%s memKb=%s\n' "$CODE" "$(((END - START) / 1000000))" "$RSS" >&2
exit 0
