#!/bin/bash
# Undo this round on one server by hand (go.sh does the same on its own when a server does not come up right): its
# old jars back from backups/<this folder's name>/<alias>, one restart.
#   rollback.sh <alias>       e.g. rollback.sh hub, rollback.sh mmor
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
a=${1:-}
[ -n "$a" ] || { echo "usage: rollback.sh <alias>"; exit 2; }
d=$(dir_of "$a")
[ -n "$d" ] || { echo "no server folder for $a"; exit 1; }
[ -d "$BK/$a" ] || { echo "nothing of this round on $a ($BK/$a missing)"; exit 1; }
echo "=== $a stop $(date +%T)"
stop_server "$a" "$d" || { echo "!! $a is still running - nothing changed"; exit 1; }
restore "$a" "$d" || exit 1
s=$(snap "$d")
echo "=== $a start $(date +%T)"
start_server "$a" "$d" || echo "!! no java for $a after the start"
if wait_boot "$d" $s 180; then echo "$a Done $(date +%T)"; else echo "!! $a: no Done within 180 s"; fi
echo "ROLLBACK DONE $(date +%T)"
