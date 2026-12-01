#!/bin/bash
# stage.sh <AetherionPit sha256> <AetherionProxy sha256> [--go]
# The PC's hashes of the two jars go into jars.sha256, then go.sh --dry. With --go and a clean dry run, go.sh starts
# in the background (go.log; it keeps running if this connection drops) and waitdone.sh follows it.
set -u
ST=$(cd "$(dirname "$0")" && pwd)
cd "$ST" || exit 1
[ $# -ge 2 ] || { echo "usage: stage.sh <pit sha256> <proxy sha256> [--go]"; exit 2; }
printf '%s  %s\n%s  %s\n' "$(echo "$1" | tr 'A-F' 'a-f')" AetherionPit-1.0.0.jar \
  "$(echo "$2" | tr 'A-F' 'a-f')" AetherionProxy-1.0.0.jar > "$ST/jars.sha256"
. "$ST/lib.sh"
bash "$ST/go.sh" --dry 2>&1 | san
[ "${PIPESTATUS[0]}" = 0 ] || { echo "STAGE: the dry run failed - nothing started"; exit 1; }
[ "${3:-}" = --go ] || { echo "STAGE: dry run only"; exit 0; }
[ -e "$ST/go.log" ] && { echo "STAGE: go.log exists already (go.sh ran before?) - nothing started"; exit 1; }
setsid nohup bash "$ST/go.sh" > "$ST/go.log" 2>&1 < /dev/null &
echo "STAGE: go.sh started $(date +%T)"
exec bash "$ST/waitdone.sh" 540
