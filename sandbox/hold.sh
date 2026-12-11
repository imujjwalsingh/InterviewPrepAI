#!/bin/sh
# PID 1 of every sandbox container:  hold.sh <ttlSeconds>
#
# - Dead-man switch: the container lives at most <ttl> seconds even if the worker that started it dies
#   (the container runs with --rm, so it is also deleted).
# - Being PID 1 it is immune to `kill -9 -1` from run.sh: the kernel never delivers signals sent with kill(-1),
#   or SIGKILL from inside the namespace, to the namespace's init process. A plain `sleep` started under
#   `--init` would be killed by that purge, taking the whole container down with it.
# - The shell waits for any child, so orphaned processes left behind by a test are reaped instead of
#   piling up as zombies against --pids-limit.
ttl=${1:-60}
i=0
while [ "$i" -lt "$ttl" ]; do
  sleep 1
  i=$((i + 1))
done
