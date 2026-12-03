#!/bin/bash
# stage.sh <Plugin=sha256> ... [--go]
# The PC's hashes of the round's jars (staged as jars/<Plugin>.jar, one argument per plugin of ALL_PLUGINS) go
# into jars.sha256, then go.sh --dry. With --go and a clean dry run, go.sh starts in the background (go.log; it
# keeps running if this connection drops) and waitdone.sh follows it.
set -u
ST=$(cd "$(dirname "$0")" && pwd)
cd "$ST" || exit 1
. "$ST/lib.sh"
GO=0
: > "$ST/jars.sha256"
for arg in "$@"; do
  case "$arg" in
    --go) GO=1 ;;
    *=*) printf '%s  %s\n' "$(echo "${arg#*=}" | tr 'A-F' 'a-f')" "${arg%%=*}.jar" >> "$ST/jars.sha256" ;;
    *) echo "usage: stage.sh <Plugin=sha256>... [--go]"; exit 2 ;;
  esac
done
bash "$ST/go.sh" --dry 2>&1 | san
[ "${PIPESTATUS[0]}" = 0 ] || { echo "STAGE: the dry run failed - nothing started"; exit 1; }
[ "$GO" = 1 ] || { echo "STAGE: dry run only"; exit 0; }
[ -e "$ST/go.log" ] && { echo "STAGE: go.log exists already (go.sh ran before?) - nothing started"; exit 1; }
setsid nohup bash "$ST/go.sh" > "$ST/go.log" 2>&1 < /dev/null &
echo "STAGE: go.sh started $(date +%T)"
exec bash "$ST/waitdone.sh" 3000
