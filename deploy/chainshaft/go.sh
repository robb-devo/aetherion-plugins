#!/bin/bash
# Kalle's chain shaft goes live (2026-12-04, PR #279 with its default spot from PR #281).
#   jar:   AetherionMining on the four backends that load it (mmo-t, mmo-r, mmo-c, mmo-m). It keeps the live file
#          name. Nothing else changes: no pack, no world, no YAML (the new default shaft-isle comes out of the jar).
#   spot:  read only. On mmo-r the field on Lantern Row's square (x 15..21, z 587..593) must be paved, level and
#          free, as the schematic's survey saw it; who stands near it is listed. After mmo-r's restart the shaft's
#          parts are counted there.
# The Lullveins stay closed (open: false is not touched).
# A backend restarts once it has been empty for a minute; one with players goes last, after LAST_WAIT minutes with
# ae-stop's countdown. A backend that does not come up right gets its old jar back on its own and the run stops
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
  [ "$(grep -c . "$ST/jars.sha256")" = "$n_all" ] || { echo "!! jars.sha256 should name $n_all jar"; fail=1; }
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
# the Mining jar must carry the shaft and its default spot
unzip -l "$(new_jar AetherionMining)" 2>/dev/null | grep -q 'lullveins/LullShaft' || { echo "!! the Mining jar has no LullShaft"; fail=1; }
unzip -p "$(new_jar AetherionMining)" lullveins.yml 2>/dev/null | grep -qE '^shaft-isle: "18\.5 90 590\.5 180"' \
  || { echo "!! the Mining jar's lullveins.yml has no shaft-isle default"; fail=1; }
unzip -p "$(new_jar AetherionMining)" lullveins.yml 2>/dev/null | grep -qE '^open: false' \
  || { echo "!! the Mining jar's lullveins.yml does not default to open: false"; fail=1; }
# every backend: running, the Mining jar exactly once
declare -A LIVE TODO PLS
for a in $ORDER; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { echo "!! $a server dir not resolved"; fail=1; continue; }
  n=$(java_all "$d" | grep -c .)
  [ "$n" = 1 ] || { echo "!! $a: $n java processes (expected 1)"; fail=1; }
  PLS[$a]=$(plugins_of "$a")
  [ -n "${PLS[$a]}" ] || { echo "!! $a loads no AetherionMining"; fail=1; }
  [ -n "$(jars_named "$d" AetherionCore)" ] || { echo "!! $a loads no AetherionCore"; fail=1; }
  TODO[$a]=0
  for pl in ${PLS[$a]}; do
    js=$(jars_named "$d" "$pl")
    c=$(printf '%s' "$js" | grep -c .)
    [ "$c" = 1 ] || { echo "!! $a has $c $pl jars ($(echo $js))"; fail=1; continue; }
    LIVE[$a.$pl]=$js
    [ "$(short "$d/plugins/$js")" = "${NEW[$pl]:-}" ] || TODO[$a]=1
  done
done
# every other backend must not load Mining unnoticed (a jar it loads would stay old)
for a in mmoi mmod hub; do
  d=$(dir_of "$a"); [ -n "$d" ] || continue
  [ -z "$(jars_named "$d" AetherionMining)" ] || { echo "!! $a loads AetherionMining too, but is not in this round"; fail=1; }
done
# the spot on mmo-r, read only
RD=$(dir_of mmor)
SPOT_LINE=$(spot_probe "$RD")
echo "$SPOT_LINE" | grep -q 'paving 49 of 49' || { echo "!! the field on Lantern Row's square is not as the survey saw it:"; echo "$SPOT_LINE"; fail=1; }
echo "$SPOT_LINE" | grep -q 'air over it: Test passed' || { echo "!! something stands over the field:"; echo "$SPOT_LINE"; fail=1; }
NEAR=$(npcs_near "$RD" | san)
LV="$RD/plugins/AetherionMining/lullveins.yml"
LV_NOW=$(grep -E '^(open|host|shaft-isle|shaft):' "$LV" 2>/dev/null | tr '\n' ';' | cut -c1-200)
grep -qE '^shaft:' "$LV" 2>/dev/null && SHAFT_BY_HAND=1 || SHAFT_BY_HAND=0
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.sh|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
echo "$SPOT_LINE"
echo "  near the spot (within 9 blocks): ${NEAR:-nobody and nothing saved}"
echo "  mmo-r lullveins.yml now: ${LV_NOW:-?}$([ "$SHAFT_BY_HAND" = 1 ] && echo ' (a hand-placed shaft: it wins over the default)')"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "already this round's" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"

# ------------------------------------------------------------------ the backends
declare -A RESULT ERRS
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
    cp "$(new_jar "$pl")" "$p/$live.chainshaft-tmp" && chown --reference="$BK/$a/$live" "$p/$live.chainshaft-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.chainshaft-tmp" && mv -f "$p/$live.chainshaft-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  ERRS[$a]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then RESULT[$a]=OK; echo "$a OK $(date +%T)"; return 0; fi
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
  for pl in $ALL_PLUGINS AetherionCore; do
    for j in $(jars_named "$d" "$pl"); do line="$line ${pl#Aetherion}=$(short "$d/plugins/$j")"; done
  done
  echo "--- $a:$line | ${ERRS[$a]:-not restarted}"
done
# read only: the shaft's parts on the square (the chunks are loaded for the look; the shaft draws itself within 5 s)
case "${RESULT[mmor]:-}" in
  OK|"already this round's")
    D=$(dim_of "$RD" world)
    rq "execute in $D run forceload add $FIELD" > /dev/null
    sleep 12
    parts=$(rq "execute in $D positioned $SPOT_X.5 $SPOT_Y $SPOT_Z.5 if entity @e[tag=lull_shaft,distance=..9]" | cut -c1-60)
    rq "execute in $D run forceload remove $FIELD" > /dev/null
    echo "  shaft parts on the square: $parts"
    echo "  mmo-r lullveins.yml: $(grep -E '^(open|host|shaft-isle|shaft):' "$LV" 2>/dev/null | tr '\n' ';' | cut -c1-200)"
    ;;
esac

echo "=== summary $(date +%T)"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
