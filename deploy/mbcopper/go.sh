#!/bin/bash
# Copper in the Morningbell quarry (2026-12-02) goes live.
#   jar:   AetherionTutorial (Grett explains the way to iron: Mining Pickaxe for copper, the copper's Mining Armour
#          for iron, the real numbers; a swing that breaks the iron is praised instead of "didn't budge") on mmo-t and
#          mmo-r. It keeps the live file name. No other plugin, no pack, no config.
#   world: no swap. After mmo-t's boot check the east end of the quarry's north face becomes copper ore, cell by
#          cell (cells.txt, rcon, each cell only while it is still as the summit bell round left it, or sealed in
#          bedrock; a cell someone changed by hand is reported and left).
# A backend restarts once it has been empty for a minute; one with players goes last after LAST_WAIT minutes with
# ae-stop's countdown. mmo-t goes first: if the isle does not come up right, mmo-r is not touched. A backend that does
# not come up right gets its old jar back on its own and the run stops there (rollback.sh does the same by hand).
# Backups: backups/<this folder's name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
FIRST_WAIT_MINUTES=2
LAST_WAIT_MINUTES=8
CELL_COUNT=9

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
in_list() { local x; for x in $2; do [ "$x" = "$1" ] && return 0; done; return 1; }

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || { echo "!! bundle files damaged (SHA256SUMS)"; fail=1; }
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = 1 ] || { echo "!! jars.sha256 should name 1 jar"; fail=1; }
  ( cd "$ST/jars" 2>/dev/null && sha256sum -c --quiet ../jars.sha256 ) || { echo "!! the staged jar differs from the PC build"; fail=1; }
else
  echo "!! jars.sha256 missing"; fail=1
fi
declare -A NEW
for pl in $ALL_PLUGINS; do
  j=$(new_jar "$pl")
  [ "$(plugname "$j")" = "$pl" ] || { echo "!! jars/$pl.jar: plugin.yml name is '$(plugname "$j")'"; fail=1; continue; }
  NEW[$pl]=$(short "$j")
done
[ "$(grep -v '^#' "$ST/cells.txt" | grep -c .)" = "$CELL_COUNT" ] || { echo "!! cells.txt should name $CELL_COUNT cells"; fail=1; }
# every backend: running, the Tutorial exactly once, live = the build before this round (or this one)
declare -A LIVE TODO
for a in $ORDER; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { echo "!! $a server dir not resolved"; fail=1; continue; }
  n=$(java_all "$d" | grep -c .)
  [ "$n" = 1 ] || { echo "!! $a: $n java processes (expected 1)"; fail=1; }
  TODO[$a]=0
  for pl in $(plugins_of "$a"); do
    js=$(jars_named "$d" "$pl")
    c=$(printf '%s' "$js" | grep -c .)
    [ "$c" = 1 ] || { echo "!! $a has $c $pl jars ($(echo $js))"; fail=1; continue; }
    LIVE[$a.$pl]=$js
    now=$(short "$d/plugins/$js")
    if [ "$now" = "${NEW[$pl]:-}" ]; then
      :
    elif in_list "$now" "$(before_of "$pl")"; then
      TODO[$a]=1
    else
      echo "!! $a $pl is $now, expected $(before_of "$pl") (live differs from main before this round)"; fail=1
    fi
  done
  if [ "$a" = mmot ]; then
    W="$d/morningbell"
    [ -d "$W/region" ] && [ -f "$W/isle.json" ] && [ -f "$W/level.dat" ] && [ -f "$W/decor.json" ] \
      || { echo "!! mmo-t world folder not as expected"; fail=1; }
    CELLS_PROBE=$(cells_probe "$d")
  fi
done
# no other backend loads the Tutorial
for a in hub mmoi mmod mmoc mmom; do
  d=$(dir_of "$a"); [ -n "$d" ] && [ -d "$d/plugins" ] || continue
  t=$(jars_named "$d" AetherionTutorial | tr '\n' ' ')
  [ -n "$t" ] && { echo "!! $a loads AetherionTutorial too ($t)"; fail=1; }
done
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
echo "  quarry: ${CELLS_PROBE:-?}"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in $(plugins_of "$a"); do line="$line $pl=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "already this round's" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"

# ------------------------------------------------------------------ the backends, mmo-t first
declare -A RESULT
deploy_one() { # deploy_one <alias> <why>
  local a=$1 why=$2 d p pl live s out
  d=$(dir_of "$a"); p="$d/plugins"
  echo "=== $a stop $(date +%T) ($why)"
  stop_server "$a" "$d" || { echo "!! $a java still running after the stop - nothing swapped"; RESULT[$a]="NOT SWAPPED (did not stop)"; return 1; }
  mkdir -p "$BK/$a"
  for pl in $(plugins_of "$a"); do
    live=${LIVE[$a.$pl]}
    if [ "$(short "$p/$live")" = "${NEW[$pl]}" ]; then echo "  $pl already ${NEW[$pl]}"; continue; fi
    [ -e "$BK/$a/$live" ] || cp -p "$p/$live" "$BK/$a/$live"
    cp "$(new_jar "$pl")" "$p/$live.mbcopper-tmp" && chown --reference="$BK/$a/$live" "$p/$live.mbcopper-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.mbcopper-tmp" && mv -f "$p/$live.mbcopper-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  if [ "$BOOT_OK" = 1 ]; then
    RESULT[$a]=OK
    if [ "$a" = mmot ]; then
      echo "=== mmo-t quarry $(date +%T): the copper seam"
      out=$(cells "$d" forward); echo "$out"
      RESULT[$a]="OK, quarry: $(echo "$out" | tail -1)"
    fi
    echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jar goes back"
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
  elif [ "$a" = mmot ]; then
    echo "=== mmo-t has players ($(players mmot)) - waiting up to $LAST_WAIT_MINUTES min more (the isle goes first)"
    if wait_empty mmot "$LAST_WAIT_MINUTES"; then deploy_one mmot "empty for a minute" || stopped=1
    else echo "!! mmo-t never emptied - no backend touched"; RESULT[mmot]="NOT SWAPPED (players stayed)"; stopped=1; fi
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

# mmo-t ran this round's jar already, but the quarry still has cells to set: only those
if [ "${RESULT[mmot]:-}" = "already this round's" ] && echo "${CELLS_PROBE:-}" | grep -qE 'to set=[1-9]'; then
  echo "=== mmo-t quarry $(date +%T): the copper seam (the jar was in already)"
  out=$(cells "$(dir_of mmot)" forward); echo "$out"
  RESULT[mmot]="already this round's, quarry: $(echo "$out" | tail -1)"
fi

echo "=== summary $(date +%T)"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
