#!/bin/bash
# The plan's small points go live (2026-12-04): PR #285 (Recipe Book: all armour under Armor with a shelf per skill;
# Temper's arm comes down in the horseshoe scene) and PR #286 (three more hands on the Mining Isle: Pip, Marta, Hanne).
#   jars:  AetherionItems and AetherionQuests on the six MMO backends, AetherionMining on the four that load it.
#          Each keeps its live file name; a backend only gets a jar it already loads. No pack, no world, no YAML by
#          hand (the hands' spots come out of the Mining jar's config defaults).
#   isle:  read only. On mmo-r the three cells the new hands stand in are looked at (ground, body space); the forge
#          house's parts and the chain shaft's parts are counted before the round and after mmo-r's restart.
# The Lullveins stay closed (open: false is not touched).
# A backend restarts once it has been empty for a minute; one with players goes last, after LAST_WAIT minutes with
# ae-stop's countdown. A backend that does not come up right gets its old jars back on its own and the run stops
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
# the jars must carry what this round is about, and what went live before
MJ=$(new_jar AetherionMining); IJ=$(new_jar AetherionItems); QJ=$(new_jar AetherionQuests)
unzip -l "$MJ" 2>/dev/null | grep -q 'skins/cast/mine_pip.png' || { echo "!! the Mining jar has no skin for Pip"; fail=1; }
unzip -l "$MJ" 2>/dev/null | grep -q 'skins/cast/mine_marta.png' || { echo "!! the Mining jar has no skin for Marta"; fail=1; }
unzip -l "$MJ" 2>/dev/null | grep -q 'skins/cast/mine_hanne.png' || { echo "!! the Mining jar has no skin for Hanne"; fail=1; }
unzip -p "$MJ" config.yml 2>/dev/null | grep -qE '^    hanne: "27\.5 90 585\.5 -90"' || { echo "!! the Mining jar's config has no spot for Hanne"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/isle/MineProps$Piece.class' 2>/dev/null | grep -aq 'FORGE_HOUSE' || { echo "!! the Mining jar has no forge house"; fail=1; }
unzip -l "$MJ" 2>/dev/null | grep -q 'lullveins/LullShaft' || { echo "!! the Mining jar has no LullShaft"; fail=1; }
unzip -p "$MJ" lullveins.yml 2>/dev/null | grep -qE '^open: false' \
  || { echo "!! the Mining jar's lullveins.yml does not default to open: false"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/recipe/RecipeCategory.class' 2>/dev/null | grep -aq 'shelf' || { echo "!! the Items jar has no armour shelf"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/util/ManagerChrome$Page.class' 2>/dev/null | grep -aq 'RECIPES_SHELVES' || { echo "!! the Items jar has no shelf page"; fail=1; }
unzip -p "$QJ" 'de/aetherion/quests/npc/LivingNpcLife.class' 2>/dev/null | grep -aq 'strike' || { echo "!! the Quests jar has no strike for Temper"; fail=1; }
# every backend: running, each of the round's jars it loads exactly once
declare -A LIVE TODO PLS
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
done
# the hub must not load one of them unnoticed (a jar it loads would stay old)
d=$(dir_of hub)
if [ -n "$d" ]; then
  for pl in $ALL_PLUGINS; do
    [ -z "$(jars_named "$d" "$pl")" ] || { echo "!! hub loads $pl too, but is not in this round"; fail=1; }
  done
fi
# the forge on mmo-r, read only
RD=$(dir_of mmor)
forge_probe "$RD" 4
BEFORE_BLOCKS=$FORGE_BLOCKS; BEFORE_TEXTS=$FORGE_TEXTS
[ "$FORGE_ANVIL" = yes ] || { echo "!! no anvil block at $FORGE_X $FORGE_Y $FORGE_Z on mmo-r ($FORGE_ANVIL): the house would not be drawn"; fail=1; }
shaft_parts "$RD" 6
SHAFT_BEFORE=$SHAFT_PARTS
HANDS_LINES=$(hands_probe "$RD")
echo "$HANDS_LINES" | grep -qE 'NOT solid|BLOCKED|\?' && { echo "!! a new hand's spot on mmo-r is not free:"; echo "$HANDS_LINES"; fail=1; }
CREW_NOW=$(python3 - "$RD/plugins/AetherionMining/config.yml" <<'PY'
import re, sys
try:
    t = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except OSError:
    print('config.yml not readable'); raise SystemExit
m = re.search(r'^  crew:\n((?:    .*\n?)*)', t, re.M)
keys = re.findall(r'^    ([a-z_-]+):', m.group(1), re.M) if m else []
print(' '.join(keys) or 'no crew section')
PY
)
MC="$RD/plugins/AetherionMining/config.yml"
HOUSE_NOW=$(python3 - "$MC" <<'PY'
import re, sys
try:
    t = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except OSError:
    print('config.yml not readable'); raise SystemExit
m = re.search(r'^forge-prop:\n((?:[ \t]+.*\n?)*)', t, re.M)
keys = re.findall(r'^[ \t]+([a-z_-]+):\s*(.*)$', m.group(1), re.M) if m else []
print('; '.join('%s: %s' % (k, v.strip()) for k, v in keys) or 'no forge-prop section')
PY
)
LV="$RD/plugins/AetherionMining/lullveins.yml"
LV_NOW=$(grep -E '^(open|host|shaft-isle|shaft):' "$LV" 2>/dev/null | tr '\n' ';' | cut -c1-200)
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.sh|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
echo "  forge on mmo-r: anvil at $FORGE_X $FORGE_Y $FORGE_Z $FORGE_ANVIL | block displays within 8 now: $BEFORE_BLOCKS, text displays: $BEFORE_TEXTS"
echo "  mmo-r config.yml forge-prop: $HOUSE_NOW"
echo "  chain shaft parts on Lantern Row now: $SHAFT_BEFORE | lullveins.yml: ${LV_NOW:-?}"
echo "  the new hands' spots on mmo-r:"
echo "$HANDS_LINES"
echo "  mmo-r config.yml crew now: $CREW_NOW"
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
    cp "$(new_jar "$pl")" "$p/$live.smallpoints-tmp" && chown --reference="$BK/$a/$live" "$p/$live.smallpoints-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.smallpoints-tmp" && mv -f "$p/$live.smallpoints-tmp" "$p/$live"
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
# read only: the house, the shaft and the crew in the config (the chunks are loaded for the look)
case "${RESULT[mmor]:-}" in
  OK|"already this round's")
    forge_probe "$RD" 12
    echo "  forge house: block displays within 8 of the anvil $BEFORE_BLOCKS -> $FORGE_BLOCKS, text displays $BEFORE_TEXTS -> $FORGE_TEXTS"
    shaft_parts "$RD" 12
    echo "  chain shaft parts on Lantern Row: $SHAFT_BEFORE -> $SHAFT_PARTS"
    echo "  mmo-r config.yml crew: $(grep -E '^    (bors|edda|jory|pip|marta|hanne):' "$MC" 2>/dev/null | sed 's/^ *//' | tr '\n' ';' | cut -c1-260)"
    echo "  mmo-r scenes: $(rq 'mineisle dev scene:status' | cut -c1-200)"
    echo "  mmo-r lullveins.yml: $(grep -E '^(open|host|shaft-isle|shaft):' "$LV" 2>/dev/null | tr '\n' ';' | cut -c1-200)"
    ;;
esac

echo "=== summary $(date +%T)"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
