#!/bin/bash
# waitdone.sh [seconds]: waits at most that long (default 1500) for go.sh to end, then prints go.log for the report
# (without server ids, urls, addresses or ports). If it says go.sh is still running, run it once more.
set -u
ST=$(cd "$(dirname "$0")" && pwd)
. "$ST/lib.sh"
end=$((SECONDS + ${1:-1500}))
sleep 3
while (( SECONDS < end )); do
  grep -q '^ALL DONE' "$ST/go.log" 2>/dev/null && break
  pgrep -f "bash $ST/go.sh" > /dev/null || break
  sleep 5
done
san < "$ST/go.log"
if ! grep -q '^ALL DONE' "$ST/go.log"; then
  if pgrep -f "bash $ST/go.sh" > /dev/null; then
    echo "WAITDONE: go.sh is still running $(date +%T) - run waitdone.sh again"
  else
    echo "WAITDONE: go.sh ended without ALL DONE $(date +%T)"
  fi
fi
