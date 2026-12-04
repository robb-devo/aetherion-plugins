#!/bin/bash
# Place names top right go live (2026-12-04, PR #302): the Farming and Fishing Isles name themselves (the Fishing
# Isle by its waters), and on mmo-r Origin's mainland gets names from where its NPCs and spawns stand (Capital,
# Harbour, Borderlands, Farm, Shabby Mine, Timber Yard, Ore Ridge, Skyreach Summit, Whisperwood Shrine). Area Tool
# disks still win. No world change, no YAML.
#   pack:  no change this round: served.zip is the live zip itself, so the pack part reports "already this round's".
#   jars:  Core, Items, Quests, Mining, Hub, AetherMobs, Tutorial, Farming, Fishing, Foraging, Guilds: each backend gets exactly those it
#          already loads, each keeps its live file name. The hub is not touched (it keeps its own Core and Hub).
#          No YAML by hand, no world change.
#   isle:  on mmo-r the forge house's parts and the chain shaft's parts are counted before and after.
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
MJ=$(new_jar AetherionMining); QJ=$(new_jar AetherionQuests); CJ=$(new_jar AetherionCore); IJ=$(new_jar AetherionItems)
unzip -p "$MJ" 'de/aetherion/mining/isle/KipLine.class' 2>/dev/null | grep -aq 'leftSeat' || { echo "!! the Mining jar has no ride on Kip's line"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/isle/MineProps$Piece.class' 2>/dev/null | grep -aq 'FORGE_HOUSE' || { echo "!! the Mining jar has no forge house"; fail=1; }
unzip -l "$MJ" 2>/dev/null | grep -q 'lullveins/LullShaft' || { echo "!! the Mining jar has no LullShaft"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/isle/MineCast.class' 2>/dev/null | grep -aq 'wick-landing' || { echo "!! the Mining jar has no Wick at the landing"; fail=1; }
unzip -p "$MJ" lullveins.yml 2>/dev/null | grep -qE '^open: false' \
  || { echo "!! the Mining jar's lullveins.yml does not default to open: false"; fail=1; }
unzip -p "$QJ" 'de/aetherion/quests/listener/MountChain.class' 2>/dev/null | grep -aq 'CMD_SHOES' || { echo "!! the Quests jar has no look for the horseshoes"; fail=1; }
unzip -l "$QJ" 2>/dev/null | grep -q 'quests/npc/LandingMerge' || { echo "!! the Quests jar has no LandingMerge"; fail=1; }
unzip -p "$QJ" 'de/aetherion/quests/listener/Strands.class' 2>/dev/null | grep -aq 'chain_shaft' || { echo "!! the Quests jar has no M8 step"; fail=1; }
unzip -p "$CJ" 'de/aetherion/core/npc/FancyBody.class' 2>/dev/null | grep -aq 'consumeClick' || { echo "!! the Core jar has no consumeClick"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/combat/system/WeaponTempo.class' 2>/dev/null | grep -aq 'announce' || { echo "!! the Items jar looks wrong (WeaponTempo)"; fail=1; }
AJ=$(new_jar AetherMobs); TJ=$(new_jar AetherionTutorial); HJ=$(new_jar AetherionHub)
unzip -l "$MJ" 2>/dev/null | grep -q 'mining/isle/GotoCommand' || { echo "!! the Mining jar has no /goto"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/isle/MineIsle.class' 2>/dev/null | grep -aq 'nameplaces' || { echo "!! the Mining jar names no isle places"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/lullveins/LullCast.class' 2>/dev/null | grep -aq 'guideToYsolde' || { echo "!! the Mining jar has no guide to Ysolde"; fail=1; }
unzip -p "$MJ" plugin.yml 2>/dev/null | grep -q 'gotootto' || { echo "!! the Mining plugin.yml has no /gotootto"; fail=1; }
unzip -l "$QJ" 2>/dev/null | grep -q 'quests/ui/HintTrail' || { echo "!! the Quests jar has no hint arrows"; fail=1; }
unzip -l "$CJ" 2>/dev/null | grep -q 'core/api/GhostRecipe' || { echo "!! the Core jar has no ghost recipe"; fail=1; }
unzip -p "$CJ" 'de/aetherion/core/api/ChromePage.class' 2>/dev/null | grep -aq 'playerSlot' || { echo "!! the Core jar has no ring under the chest"; fail=1; }
unzip -l "$IJ" 2>/dev/null | grep -q 'listener/VanillaBookListener' || { echo "!! the Items jar has no recipe book rule"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/item/AccessoryItems.class' 2>/dev/null | grep -aq 'charm_press' || { echo "!! the Items jar has no Pocket Press"; fail=1; }
unzip -p "$AJ" 'de/aetherion/aethermobs/pet/PetExpTreat.class' 2>/dev/null | grep -aq 'pet_biscuit' || { echo "!! the AetherMobs jar has no Pet Biscuit"; fail=1; }
unzip -p "$TJ" 'de/aetherion/tutorial/isle/Director.class' 2>/dev/null | grep -aq 'biscuitMakings' || { echo "!! the Tutorial jar still gives Hob's apple"; fail=1; }
# round 3
unzip -l "$MJ" 2>/dev/null | grep -q 'mining/isle/SpecimenSatchel' || { echo "!! the Mining jar has no Specimen Satchel"; fail=1; }
unzip -p "$MJ" plugin.yml 2>/dev/null | grep -q '^  satchel:' || { echo "!! the Mining plugin.yml has no /satchel"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/lullveins/LullCast.class' 2>/dev/null | grep -aq 'spawnScaffold' || { echo "!! the Mining jar has no shaft scaffold"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/lullveins/LullLift.class' 2>/dev/null | grep -aq 'arrivalStart' || { echo "!! the Mining jar has no lift arrival"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/isle/MineDistricts.class' 2>/dev/null | grep -aq 'deep_forge' || { echo "!! the Mining jar does not retire the Deep Forge"; fail=1; }
unzip -p "$TJ" 'de/aetherion/tutorial/isle/Director.class' 2>/dev/null | grep -aq 'sparDummy' || { echo "!! the Tutorial jar still gives visitors an iron golem"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/combat/system/TrainingDummy.class' 2>/dev/null | grep -aq 'clearOf' || { echo "!! the Items jar lets dummies overlap"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/listener/LoadoutListener.class' 2>/dev/null | grep -aq 'mergeInto' || { echo "!! the Items jar has the old loadouts, not the wardrobe"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/blueprint/BlueprintForgeStation.class' 2>/dev/null | grep -aq 'writeFrameSurvey' || { echo "!! the Items jar writes no forge frame survey"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/blueprint/SurveyorGui.class' 2>/dev/null | grep -aq 'header' || { echo "!! the Items jar has the old Surveyor desk"; fail=1; }
unzip -p "$HJ" 'de/aetherion/hub/menu/SpawnMenu.class' 2>/dev/null | grep -aq 'lineName' || { echo "!! the Hub jar has the old Teleports page"; fail=1; }
# Brann's anvil
unzip -p "$IJ" 'de/aetherion/items/blueprint/BlueprintForgeStation.class' 2>/dev/null | grep -aq 'clearOldFrame' || { echo "!! the Items jar has no frame removal"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/blueprint/BlueprintForgeStation.class' 2>/dev/null | grep -aq 'chainAnchorY' || { echo "!! the Items jar has the old hanging anvil"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/isle/MineProps.class' 2>/dev/null | grep -aq 'The Eldervale Forge' && { echo "!! the Mining jar still floats the name plate over the anvil"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/listener/LoadoutListener.class' 2>/dev/null | grep -aq 'wipePlayer' || { echo "!! the Items jar moves old loadouts over instead of wiping them"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/isle/MineCompass.class' 2>/dev/null | grep -aq 'Tour · ' && { echo "!! the Mining jar still sends the Tour line"; fail=1; }
unzip -p "$CJ" 'de/aetherion/core/api/MiningAccess.class' 2>/dev/null | grep -aq 'forgeSay' || { echo "!! the Core jar has no forgeSay"; fail=1; }
unzip -p "$MJ" 'de/aetherion/mining/api/MiningAccessImpl.class' 2>/dev/null | grep -aq 'contractsReady' || { echo "!! the Mining jar does not count Otto's ready contracts"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/blueprint/BlueprintForgeRitual.class' 2>/dev/null | grep -aq 'forgeSay' || { echo "!! the Items jar still has Brann in chat"; fail=1; }
unzip -p "$QJ" 'de/aetherion/quests/listener/Strands.class' 2>/dev/null | grep -aq 'm3_ready' || { echo "!! the Quests jar has no Otto card"; fail=1; }
# place names
unzip -p "$IJ" 'de/aetherion/items/world/AreaService.class' 2>/dev/null | grep -aq 'namedByFallback' || { echo "!! the Items jar has no fallback place names"; fail=1; }
unzip -l "$HJ" 2>/dev/null | grep -q 'hub/place/MainlandNames' || { echo "!! the Hub jar has no mainland names"; fail=1; }
FIJ=$(new_jar AetherionFishing); FAJ=$(new_jar AetherionFarming)
unzip -p "$FIJ" 'de/aetherion/fishing/isle/FishIsle.class' 2>/dev/null | grep -aq 'nameplaces' || { echo "!! the Fishing jar does not name its isle"; fail=1; }
unzip -p "$FAJ" 'de/aetherion/farming/isle/FarmIsle.class' 2>/dev/null | grep -aq 'nameplaces' || { echo "!! the Farming jar does not name its isle"; fail=1; }
# drawn places (/place)
unzip -l "$IJ" 2>/dev/null | grep -q 'items/world/PlaceMap' || { echo "!! the Items jar has no PlaceMap"; fail=1; }
unzip -l "$IJ" 2>/dev/null | grep -q 'items/command/PlaceCommand' || { echo "!! the Items jar has no /place"; fail=1; }
unzip -p "$IJ" plugin.yml 2>/dev/null | grep -q '^  place:' || { echo "!! the Items plugin.yml has no place command"; fail=1; }
unzip -p "$IJ" 'de/aetherion/items/world/AreaService.class' 2>/dev/null | grep -aq 'sourceAt' || { echo "!! the Items jar has no place source lookup"; fail=1; }
# the served pack: pack.path must be the file the proxy's url serves, and the PC built from exactly that zip
PACK=$(pack_file); U=$(pack_url); PACK_TODO=1
if [ -z "$PACK" ] || [ ! -f "$PACK" ]; then
  echo "!! pack: pack.path is missing or names no file"; fail=1
elif [ -z "$U" ]; then
  echo "!! pack: no url in the proxy's pack.properties"; fail=1
elif [ ! -s "$ST/served.zip" ]; then
  echo "!! pack: served.zip is missing"; fail=1
else
  us=$(url_sha1 "$U"); fs=$(sha1_of "$PACK"); ls=$(live_sha1); ns=$(sha1_of "$ST/served.zip")
  [ "$us" = "$fs" ] || { echo "!! pack: the url serves ${us:0:8}, pack.path holds ${fs:0:8} - not the served file"; fail=1; }
  if [ "$fs" = "$ns" ]; then
    echo "pack: the served zip is this round's already (${ns:0:8})"; PACK_TODO=0
  elif [ -z "$ls" ]; then
    echo "!! pack: live.sha1 (the served zip the PC built from) is missing"; fail=1
  elif [ "$fs" != "$ls" ]; then
    echo "!! pack: the served zip is ${fs:0:8}, the PC built from ${ls:0:8} - swapped since? build again"; fail=1
  else
    python3 "$ST/pack_check.py" "$PACK" "$ST/served.zip" > "$ST/pack-check.txt" 2>&1 \
      || { echo "!! served pack:"; cat "$ST/pack-check.txt"; fail=1; }
  fi
fi
[ "$PACK_TODO" = 1 ] && [ -e "$BK/pack" ] && { echo "!! $BK/pack exists already (the pack part ran before?)"; fail=1; }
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
    case "$pl" in AetherionCore|AetherionHub) continue ;; esac  # the hub keeps its own builds of these two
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
[ "$PACK_TODO" = 1 ] && sed 's/^/  /' "$ST/pack-check.txt"
echo "  forge on mmo-r: anvil at $FORGE_X $FORGE_Y $FORGE_Z $FORGE_ANVIL | block displays within 8 now: $BEFORE_BLOCKS, text displays: $BEFORE_TEXTS"
echo "  mmo-r config.yml forge-prop: $HOUSE_NOW"
echo "  chain shaft parts on Lantern Row now: $SHAFT_BEFORE | lullveins.yml: ${LV_NOW:-?}"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "already this round's" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"

# ------------------------------------------------------------------ 1. the pack
PACK_RESULT="already this round's"
if [ "$PACK_TODO" = 1 ]; then
  echo "=== pack swap $(date +%T)"
  if [ "$(sha1_of "$PACK")" != "$(live_sha1)" ]; then
    echo "!! the served zip changed since the PC built from it (another swap?) - not swapped, no backend touched"
    PACK_RESULT="NOT SWAPPED (the served zip changed since the build)"
  else
    mkdir -p "$BK/pack"
    PACK_OLD=$(sha1_of "$PACK")
    if cp -p "$PACK" "$BK/pack/"; then
      t="$PACK.placetool-tmp"
      if cp "$ST/served.zip" "$t" && chown --reference="$PACK" "$t" && chmod --reference="$PACK" "$t" && mv -f "$t" "$PACK"; then
        want=$(sha1_of "$ST/served.zip")
        for i in 1 2 3 4 5; do got=$(url_sha1 "$(pack_url)"); [ "$got" = "$want" ] && break; sleep 3; done
        echo "  served zip now sha1 ${want:0:8}, the url serves ${got:0:8} (old ${PACK_OLD:0:8}); the proxy reads the hash within a minute"
        if [ "$got" = "$want" ]; then PACK_RESULT="OK (sha1 ${want:0:8}, was ${PACK_OLD:0:8})"
        else echo "!! the url does not serve the new pack - the old one goes back"; pack_restore; PACK_RESULT="ROLLED BACK (the url did not serve it)"; fi
      else
        rm -f "$t"; echo "!! the new pack could not be put in place - the old one stays"; PACK_RESULT="NOT SWAPPED (copy failed)"
      fi
    else
      echo "!! no backup of the served pack - not swapped"; PACK_RESULT="NOT SWAPPED (no backup)"
    fi
  fi
fi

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
    cp "$(new_jar "$pl")" "$p/$live.placetool-tmp" && chown --reference="$BK/$a/$live" "$p/$live.placetool-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.placetool-tmp" && mv -f "$p/$live.placetool-tmp" "$p/$live"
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
case "$PACK_RESULT" in OK*|"already this round's") ;; *) stopped=1; echo "!! the pack is not this round's - no backend touched" ;; esac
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
    echo "  mmo-r lullveins.yml: $(grep -E '^(open|host|shaft-isle|shaft):' "$LV" 2>/dev/null | tr '\n' ';' | cut -c1-200)"
    grep -h "Mainland place names\|Items has no fallback place names\|places.yml" "$RD/logs/latest.log" 2>/dev/null | tail -2 | sed 's/^/    log: /'
    ;;
esac

echo "=== summary $(date +%T)"
echo "  pack: $PACK_RESULT"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
