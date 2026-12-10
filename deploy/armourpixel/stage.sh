#!/bin/bash
# stage.sh [--go]
# go.sh --dry checks the bundle and the pack. With --go and a clean dry run, go.sh starts in the background
# (go.log; it keeps running if this connection drops) and waitdone.sh follows it.
set -u
ST=$(cd "$(dirname "$0")" && pwd)
cd "$ST" || exit 1
. "$ST/lib.sh"
GO=0
for arg in "$@"; do
  case "$arg" in
    --go) GO=1 ;;
    *) echo "usage: stage.sh [--go]"; exit 2 ;;
  esac
done
bash "$ST/go.sh" --dry 2>&1 | san
[ "${PIPESTATUS[0]}" = 0 ] || { echo "STAGE: the dry run failed - nothing started"; exit 1; }
[ "$GO" = 1 ] || { echo "STAGE: dry run only"; exit 0; }
[ -e "$ST/go.log" ] && { echo "STAGE: go.log exists already (go.sh ran before?) - nothing started"; exit 1; }
setsid nohup bash "$ST/go.sh" > "$ST/go.log" 2>&1 < /dev/null &
echo "STAGE: go.sh started $(date +%T)"
exec bash "$ST/waitdone.sh" 300
