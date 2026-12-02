#!/bin/bash
# stage.sh <Tutorial sha256> [--go]
# The PC's hash of the jar (staged as jars/AetherionTutorial.jar) goes into jars.sha256, then go.sh --dry. With --go
# and a clean dry run, go.sh starts in the background (go.log; it keeps running if this connection drops) and
# waitdone.sh follows it.
set -u
ST=$(cd "$(dirname "$0")" && pwd)
cd "$ST" || exit 1
[ $# -ge 1 ] || { echo "usage: stage.sh <tutorial sha256> [--go]"; exit 2; }
printf '%s  %s\n' "$(echo "$1" | tr 'A-F' 'a-f')" "AetherionTutorial.jar" > "$ST/jars.sha256"
. "$ST/lib.sh"
bash "$ST/go.sh" --dry 2>&1 | san
[ "${PIPESTATUS[0]}" = 0 ] || { echo "STAGE: the dry run failed - nothing started"; exit 1; }
[ "${2:-}" = --go ] || { echo "STAGE: dry run only"; exit 0; }
[ -e "$ST/go.log" ] && { echo "STAGE: go.log exists already (go.sh ran before?) - nothing started"; exit 1; }
setsid nohup bash "$ST/go.sh" > "$ST/go.log" 2>&1 < /dev/null &
echo "STAGE: go.sh started $(date +%T)"
exec bash "$ST/waitdone.sh" 900
