#!/bin/bash
# The mining road straight down goes live (2026-12-09 evening, PR 351), one round, no pack:
#   jars:  Core, Quests, Mining: each server gets exactly those it already loads, each keeps its live file name.
#          All of a server's jars go in one stop (Quests and Mining need the new Core's MiningAccess).
#   files: plugins/AetherionMining/lullveins.yml on every Mining server: open: false -> true (the Lullveins open for
#          players), patched while that server is down, its copy from before in the backup.
# A server restarts once it has been empty for a minute; one with players goes last, after LAST_WAIT minutes with
# ae-stop's countdown. A server that does not come up right gets its old jars back on its own and the run stops
# (rollback.sh does the same by hand). Backups: backups/<this folder's name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
FIRST_WAIT_MINUTES=2
LAST_WAIT_MINUTES=6

# wait_empty <alias> <minutes>: 0 once it showed 0 players three times in a row, 20 s apart
wait_empty() {
  local empty=0 i n
  for i in $(seq 1 $(($2 * 3))); do
    n=$(count "$1"); n=${n:-x}
    if [ "$n" = 0 ]; then empty=$((empty + 1)); else empty=0; fi
    [ "$empty" -ge 3 ] && return 0
    sleep 20
  done
  return 1
}
new_jar() { echo "$ST/jars/$1.jar"; }

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || { echo "!! bundle files damaged (SHA256SUMS)"; fail=1; }
n_all=$(echo $ALL_PLUGINS | wc -w)
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = "$n_all" ] || { echo "!! jars.sha256 should name $n_all jars"; fail=1; }
  ( cd "$ST/jars" 2>/dev/null && sha256sum -c --quiet ../jars.sha256 ) || { echo "!! a staged jar differs from the PC build"; fail=1; }
else
  echo "!! jars.sha256 missing"; fail=1
fi
declare -A NEW
for pl in $ALL_PLUGINS; do
  j=$(new_jar "$pl")
  [ "$(plugname "$j")" = "$pl" ] || { echo "!! jars/$pl.jar: plugin.yml name is '$(plugname "$j")'"; fail=1; continue; }
  NEW[$pl]=$(short "$j")
done
# the jars must carry what this round is about (else they came from another tree)
has_class() { unzip -l "$1" 2>/dev/null | grep -qF "$2"; }
names() { unzip -p "$1" "$2" 2>/dev/null | grep -aqF "$3"; }
CJ=$(new_jar AetherionCore); QJ=$(new_jar AetherionQuests); MNJ=$(new_jar AetherionMining)
has_class "$CJ" 'de/aetherion/core/api/ClientKeys.class' || { echo "!! the Core jar is older than round miningfinal"; fail=1; }
names "$CJ" 'de/aetherion/core/api/MiningAccess.class' 'rangStationBell' || { echo "!! the Core jar's MiningAccess has no station bells"; fail=1; }
names "$CJ" 'de/aetherion/core/api/MiningAccess.class' 'lullveinsDrillMade' || { echo "!! the Core jar's MiningAccess has no drill"; fail=1; }
names "$QJ" 'de/aetherion/quests/listener/Strands.class' 'mine_bell_' || { echo "!! the Quests jar's strand does not go down the station bells"; fail=1; }
names "$QJ" 'de/aetherion/quests/listener/Strands.class' 'rangStationBell' || { echo "!! the Quests jar's strand does not ask the bells"; fail=1; }
has_class "$MNJ" 'de/aetherion/mining/isle/LostMiner.class' || { echo "!! the Mining jar is older than round miningfinal"; fail=1; }
names "$MNJ" 'de/aetherion/mining/lullveins/Lullveins.class' 'lull_drill_made' || { echo "!! the Mining jar has no drill mark"; fail=1; }
names "$MNJ" 'de/aetherion/mining/isle/MineLift.class' 'bellOf' || { echo "!! the Mining jar's lift names no bells"; fail=1; }
unzip -p "$MNJ" lullveins.yml 2>/dev/null | grep -qE '^open:[[:space:]]*true' || { echo "!! the Mining jar's lullveins.yml is not open: true"; fail=1; }
# every server: running, each of the round's jars it loads exactly once
declare -A LIVE TODO PLS LS
for a in $ORDER; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { echo "!! $a server dir not resolved"; fail=1; continue; }
  n=$(java_all "$d" | grep -c .)
  [ "$n" = 1 ] || { echo "!! $a: $n java processes (expected 1)"; fail=1; }
  PLS[$a]=$(plugins_of "$a")
  [ -n "${PLS[$a]}" ] || { echo "!! $a loads none of this round's plugins"; fail=1; }
  [ -n "$(jars_named "$d" AetherionCore)" ] || { echo "!! $a loads no AetherionCore"; fail=1; }
  TODO[$a]=0
  for pl in ${PLS[$a]}; do
    js=$(jars_named "$d" "$pl")
    c=$(printf '%s' "$js" | grep -c .)
    [ "$c" = 1 ] || { echo "!! $a has $c $pl jars ($(echo $js))"; fail=1; continue; }
    LIVE[$a.$pl]=$js
    [ "$(short "$d/plugins/$js")" = "${NEW[$pl]:-}" ] || TODO[$a]=1
  done
  if [[ " ${PLS[$a]} " == *" AetherionMining "* ]]; then
    LS[$a]=$(lull_state "$d")
    [ "${LS[$a]}" = "?" ] && { echo "!! $a: $LULL_YML has no plain top-level open: line"; fail=1; }
    [ "${LS[$a]}" = closed ] && TODO[$a]=1
  fi
done
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  [ -n "${LS[$a]:-}" ] && line="$line lullveins=${LS[$a]}"
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "already this round's" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"

# ------------------------------------------------------------------ the backends
declare -A RESULT ERRS
# proof <alias> <dir> <inode> <lines>: what this start itself says about the round (the rest shows after a test)
proof() {
  local a=$1 d=$2
  boot_log "$d" "$3" "$4" | grep -aE "\\[Proof\\]|Lullveins ready|Quest NPCs|quest NPCs" \
    | sed 's/^\\[[0-9:]* //' | san | cut -c1-200 | head -14 | sed "s/^/  proof $a: /"
  echo "  proof $a: $(boot_log "$d" "$3" "$4" | grep -c 'Could not restore quest NPC') lines 'Could not restore quest NPC' in this start (mmo-m had about 60)"
}
deploy_one() { # deploy_one <alias> <why>
  local a=$1 why=$2 d p pl live s
  d=$(dir_of "$a"); p="$d/plugins"
  echo "=== $a stop $(date +%T) ($why)"
  stop_server "$a" "$d" || { echo "!! $a java still running after the stop - nothing swapped"; RESULT[$a]="NOT SWAPPED (did not stop)"; return 1; }
  mkdir -p "$BK/$a"
  for pl in ${PLS[$a]}; do
    live=${LIVE[$a.$pl]}
    if [ "$(short "$p/$live")" = "${NEW[$pl]}" ]; then echo "  $pl already ${NEW[$pl]}"; continue; fi
    [ -e "$BK/$a/$live" ] || cp -p "$p/$live" "$BK/$a/$live"
    cp "$(new_jar "$pl")" "$p/$live.miningstraight-tmp" && chown --reference="$BK/$a/$live" "$p/$live.miningstraight-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.miningstraight-tmp" && mv -f "$p/$live.miningstraight-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  if [[ " ${PLS[$a]} " == *" AetherionMining "* ]]; then lull_open "$a" "$d" || echo "!! $a: the Lullveins stay as they were there"; fi
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  ERRS[$a]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then
    proof "$a" "$d" $s
    RESULT[$a]=OK; echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jars and files go back"
  stop_server "$a" "$d" || echo "!! $a java still running"
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jar runs)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}

LATER=""
stopped=0
for a in $ORDER; do
  [ "$stopped" = 1 ] && { RESULT[$a]="not touched (the run stopped earlier)"; continue; }
  if [ "${TODO[$a]}" != 1 ]; then RESULT[$a]="already this round's"; echo "=== $a: already this round's"; continue; fi
  if wait_empty "$a" "$FIRST_WAIT_MINUTES"; then
    deploy_one "$a" "empty for a minute" || stopped=1
  else
    echo "=== $a has players ($(players "$a")) - goes last"; LATER="$LATER $a"
  fi
done
for a in $LATER; do
  [ "$stopped" = 1 ] && { RESULT[$a]="not touched (the run stopped earlier)"; continue; }
  if wait_empty "$a" "$LAST_WAIT_MINUTES"; then
    deploy_one "$a" "empty for a minute" || stopped=1
  else
    echo "=== $a still has players after $LAST_WAIT_MINUTES min ($(players "$a")) - restart with the countdown"
    deploy_one "$a" "players online, ae-stop's countdown" || stopped=1
  fi
done

echo "=== after the round $(date +%T)"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in $ALL_PLUGINS; do
    for j in $(jars_named "$d" "$pl"); do line="$line ${pl#Aetherion}=$(short "$d/plugins/$j")"; done
  done
  [ -n "${LS[$a]:-}" ] && line="$line lullveins=$(lull_state "$d")"
  echo "--- $a:$line | ${ERRS[$a]:-not restarted}"
done
echo "=== summary $(date +%T)"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
