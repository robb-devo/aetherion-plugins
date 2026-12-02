#!/bin/bash
# stage.sh <Core sha256> <Items sha256> <Quests sha256> <AetherMobs sha256> <Tutorial sha256> [--go]
# The PC's hashes of the five jars (staged as jars/AetherionCore.jar, jars/AetherionItems.jar, jars/AetherionQuests.jar,
# jars/AetherMobs.jar, jars/AetherionTutorial.jar) go into jars.sha256, then go.sh --dry. With --go and a clean dry run,
# go.sh starts in the background (go.log; it keeps running if this connection drops) and waitdone.sh follows it.
set -u
ST=$(cd "$(dirname "$0")" && pwd)
cd "$ST" || exit 1
[ $# -ge 5 ] || { echo "usage: stage.sh <core> <items> <quests> <aethermobs> <tutorial> sha256 [--go]"; exit 2; }
: > "$ST/jars.sha256"
i=1
for pl in AetherionCore AetherionItems AetherionQuests AetherMobs AetherionTutorial; do
  printf '%s  %s\n' "$(echo "${!i}" | tr 'A-F' 'a-f')" "$pl.jar" >> "$ST/jars.sha256"
  i=$((i + 1))
done
. "$ST/lib.sh"
bash "$ST/go.sh" --dry 2>&1 | san
[ "${PIPESTATUS[0]}" = 0 ] || { echo "STAGE: the dry run failed - nothing started"; exit 1; }
[ "${6:-}" = --go ] || { echo "STAGE: dry run only"; exit 0; }
[ -e "$ST/go.log" ] && { echo "STAGE: go.log exists already (go.sh ran before?) - nothing started"; exit 1; }
setsid nohup bash "$ST/go.sh" > "$ST/go.log" 2>&1 < /dev/null &
echo "STAGE: go.sh started $(date +%T)"
exec bash "$ST/waitdone.sh" 1500
