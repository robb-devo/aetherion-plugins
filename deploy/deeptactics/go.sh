#!/bin/bash
# Round deeptactics (2026-12-18, PR 493 on top of round hollow / PR 492): the Deep's room monsters move with sense
# between their moves (fan out, pack hit-and-run, ranged keep distance, alarm, dodge, a short readable rush), and the
# Deep's ladder after Robb's word (floor bosses and room monsters re-tuned: F1 Combat II-III, F2 Combat IV-V, F3 more).
# Dungeons, BossEngine and Items (the dungeon gear ladder) change; every other jar is rebuilt from the same main.
#   jars:   all 17 of the reactor built from one main. Each server gets exactly those it already loads. Before anything
#           is touched: every live jar must still be one that a recent round deployed (PREVS in lib.sh) and, held
#           against its new one, may miss only numbered inner classes.
#   pack:   unchanged.
#   config: unchanged (floors.yml's new tactics.*, ladder.* and recommend.* keys come from the jar's defaults; the
#           floor bosses' numbers are code values in BossEngine unless a live config sets curve.health.<id>).
# One chat line on every server first, then each backend restarts at once, players or not (Robb 2026-12-11): mmo-d and
# its floor servers first, then mmo-r, the hub last; the proxy keeps running. A backend that does not come up right
# gets its old jars back on its own and the backends after it are left as they are. Backups: backups/<name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
need() { echo "!! $1"; fail=1; }
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || need "bundle files damaged (SHA256SUMS)"
n_all=$(echo $ALL_PLUGINS | wc -w)
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = "$n_all" ] || need "jars.sha256 should name $n_all jars"
  ( cd "$ST/jars" 2>/dev/null && sha256sum -c --quiet ../jars.sha256 ) || need "a staged jar differs from the PC build"
else
  need "jars.sha256 missing"
fi
declare -A NEW
for pl in $ALL_PLUGINS; do
  j=$(new_jar "$pl")
  [ "$(plugname "$j")" = "$pl" ] || { need "jars/$pl.jar: plugin.yml name is '$(plugname "$j")'"; continue; }
  NEW[$pl]=$(short "$j")
done
# the jars must be this main's (PR 482 on top of rounds liftfix and hubmap) and hold what is live since the rounds before
has_class() { unzip -l "$1" 2>/dev/null | grep -qF " $2"; }
has_file() { unzip -l "$1" 2>/dev/null | awk '{print $4}' | grep -qxF "$2"; }
names() { unzip -p "$1" "$2" 2>/dev/null | grep -aqF "$3"; }
J() { new_jar "$1"; }
# live since earlier rounds: must still be in (or still be out)
has_class "$(J AetherionMining)" 'de/aetherion/mining/MinesPassThrough.class' || need "the Mining jar has no MinesPassThrough (older than PR 436)"
has_class "$(J AetherionCore)" 'de/aetherion/core/world/PropSpin.class' || need "the Core jar has no PropSpin (older than PR 419)"
[ "$(unzip -l "$(J AetherionCore)" font/advances-1.21.1.bin 2>/dev/null | awk '$4=="font/advances-1.21.1.bin"{print $1}')" = 65536 ] \
  || need "the Core jar's font/advances-1.21.1.bin is not 65,536 bytes (deploy clone checked out before PR 425? delete it, git checkout it, build again)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/ParticleDiet.class' || need "the Core jar has no ParticleDiet (older than PR 441)"
has_class "$(J BossEngine)" 'de/aetherion/bossengine/hush/HushModule.class' && need "the BossEngine jar still has The Hush (older than PR 448)"
unzip -l "$(J BossEngine)" 2>/dev/null | grep -qE ' hush\.yml$' && need "the BossEngine jar still carries hush.yml (stale target/ - build with mvn clean install)"
has_class "$(J AetherionTutorial)" 'de/aetherion/tutorial/isle/Way.class' || need "the Tutorial jar has no Way (older than PR 451)"
names "$(J BossEngine)" 'de/aetherion/bossengine/body/BossBody.class' 'shownHeading' || need "the BossEngine jar's bodies still turn inside the matrix (older than PR 455)"
has_class "$(J AetherionItems)" 'de/aetherion/items/stash/StashService.class' || need "the Items jar has no StashService (older than PR 461)"
has_class "$(J AetherionItems)" 'de/aetherion/items/item/CombatCurve.class' || need "the Items jar has no CombatCurve (older than PR 462)"
has_class "$(J BossEngine)" 'de/aetherion/bossengine/combat/BossCurve.class' || need "the BossEngine jar has no BossCurve (older than PR 462)"
# round mainisle (the new main island, live since 2026-12-16) and the fishing fix after it
names "$(J AetherionItems)" 'de/aetherion/items/world/MobZoneService.class' 'containsBorderlands' || need "the Items jar does not know the new island's Borderlands (older than round mainisle)"
names "$(J AetherionFishing)" 'de/aetherion/fishing/FishingController.class' 'SPECTATOR' || need "the Fishing jar still refuses casts outside Survival (older than the fishing fix)"
# round deep (PR 469, live since 2026-12-17 01:47)
has_class "$(J AetherionCore)" 'de/aetherion/core/api/DeepAccess.class' || need "the Core jar has no DeepAccess (older than PR 469, round deep)"
has_class "$(J AetherionItems)" 'de/aetherion/items/dungeon/DungeonLadder.class' || need "the Items jar has no DungeonLadder (older than PR 469)"
has_class "$(J BossEngine)" 'de/aetherion/bossengine/instance/deep/SovereignScript.class' || need "the BossEngine jar has no SovereignScript (older than PR 469)"
has_file "$(J BossEngine)" 'bosses/dungeon_sovereign.yml' || need "the BossEngine jar carries no bosses/dungeon_sovereign.yml (older than PR 469)"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/run/plan/RunPlanner.class' || need "the Dungeons jar has no RunPlanner (older than PR 469)"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/bridge/HubPortalBridge.class' && need "the Dungeons jar still has HubPortalBridge (the old engine)"
for f in 1 2 3; do
  has_file "$(J AetherionDungeons)" "structures/floor$f/pool.yml" || need "the Dungeons jar has no structures/floor$f/pool.yml"
done
names "$(J AetherionDungeons)" 'config.yml' 'x: 56.5' || need "the Dungeons jar's config.yml does not name the Deepgate"
# round islepolish (PR 471, live since 2026-12-17 10:46) and round forageisle (PR 473, live since 2026-12-17 12:01)
has_class "$(J AetherionQuests)" 'de/aetherion/quests/npc/LifeDirector.class' || need "the Quests jar has no LifeDirector (older than PR 471, round islepolish)"
names "$(J AetherionQuests)" 'life/quests-life.json' 'stall_honey' || need "the Quests jar's quests-life.json is not the polished island's (older than PR 471)"
has_class "$(J AetherionItems)" 'de/aetherion/items/world/LandAnimals.class' || need "the Items jar has no LandAnimals (older than PR 471)"
has_class "$(J AetherMobs)" 'de/aetherion/aethermobs/pet/PetGround.class' || need "the AetherMobs jar has no PetGround (older than PR 471)"
has_file "$(J AetherionMining)" 'skins/cast/mine_bryn.png' || need "the Mining jar has no Shabby Mine crew (older than PR 471)"
has_class "$(J AetherionForaging)" 'de/aetherion/foraging/isle/ForageGates.class' || need "the Foraging jar has no ForageGates (older than PR 473, round forageisle)"
has_class "$(J AetherionForaging)" 'de/aetherion/foraging/isle/EmberLift.class' || need "the Foraging jar has no EmberLift (older than PR 473)"
has_class "$(J AetherionForaging)" 'de/aetherion/foraging/island/ForageIslePaste.class' && need "the Foraging jar still has ForageIslePaste (older than PR 473)"
names "$(J AetherionForaging)" 'forage-isle.yml' 'heart_keeper' || need "the Foraging jar's forage-isle.yml is not the new isle's (older than PR 473)"
names "$(J AetherionItems)" 'minimaps.json' 'forage_top' || need "the Items jar's minimaps.json has no forage_top sheet (older than PR 473)"
# round deeppolish (PR 475, live since 2026-12-17 13:13): the Deep after Robb's first run
has_class "$(J AetherionCore)" 'de/aetherion/core/api/HudMap.class' || need "the Core jar has no HudMap (older than PR 475, round deeppolish)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/PartyFrames.class' || need "the Core jar has no PartyFrames"
has_class "$(J AetherionItems)" 'de/aetherion/items/hud/PartyPlate.class' || need "the Items jar has no PartyPlate"
names "$(J AetherionItems)" 'de/aetherion/items/hud/MiniMap.class' 'HudMap' || need "the Items jar's MiniMap does not draw a HudMap plan"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/ui/Desk.class' || need "the Dungeons jar has no Desk"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/hub/HubTalk.class' || need "the Dungeons jar has no HubTalk"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/run/hud/RunMap$Glyphs.class' && need "the Dungeons jar still has the old run map's glyphs"
names "$(J AetherionDungeons)" 'config.yml' 'secret-sight-value: 48.0' || need "the Dungeons jar's config.yml does not say secret-sight-value: 48.0"
names "$(J AetherionDungeons)" 'config.yml' 'sight-glow-rgb' || need "the Dungeons jar's config.yml has no casket.sight-glow-rgb"
# round deepway (PR 477) and deepsplit (PR 478): must still be in
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/hub/HubDoor.class' || need "the Dungeons jar has no HubDoor (older than PR 477)"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/floors/FloorHost.class' || need "the Dungeons jar has no FloorHost (older than PR 478, round deepsplit)"
names "$(J AetherionCore)" 'de/aetherion/core/api/TalkAccess.class' 'unguide' || need "the Core jar's TalkAccess has no unguide"
# round liftfix (PR 480, live since 2026-12-17 21:11): the shaft's door, the landing, the isle lift's net, the Deep's names and map, Beta, the chat noise
names "$(J AetherionMining)" 'de/aetherion/mining/lullveins/Lullveins.class' 'refuse' || need "the Mining jar's Lullveins has no refuse (not this round's main)"
names "$(J AetherionMining)" 'de/aetherion/mining/lullveins/LullShaft.class' 'onJoin' || need "the Mining jar's LullShaft has no onJoin"
names "$(J AetherionMining)" 'de/aetherion/mining/isle/MineLift.class' 'fallingInShaft' || need "the Mining jar's MineLift has no fallingInShaft"
names "$(J AetherionItems)" 'de/aetherion/items/world/AreaService.class' 'The Undercroft' || need "the Items jar's AreaService does not name the Undercroft"
names "$(J AetherionItems)" 'de/aetherion/items/farm/RootCellarCrafts.class' 'you have' || need "the Items jar's root cellar does not name what is missing"
names "$(J AetherionDungeons)" 'de/aetherion/dungeons/hub/HubService.class' 'AetherionDungeons:undercroft' || need "the Dungeons jar has no Undercroft map"
names "$(J AetherionBeta)" 'de/aetherion/beta/listener/SessionListener.class' 'clearedAFloor' || need "the Beta jar does not count a cleared floor"
names "$(J AetherionCore)" 'de/aetherion/core/api/ChatGate.class' 'Update checking disabled' || need "the Core jar's ChatGate does not drop Essentials' join noise"
# round hubmap (PR 481, live on the hub since 2026-12-17 21:22): must still be in
has_class "$(J AetherionPit)" 'de/aetherion/pit/hub/HubMap.class' || need "the Pit jar has no HubMap (older than PR 481, round hubmap)"
has_file "$(J AetherionPit)" 'hubmap.json' || need "the Pit jar carries no hubmap.json"
# this round (PR 482): the network's party, presence and friends, no join/leave lines, own chests, ghosts, open rooms,
# the floor bosses and the Hollow Sun
has_class "$(J AetherionCore)" 'de/aetherion/core/social/Presence.class' || need "the Core jar has no Presence (not this round's main)"
has_class "$(J AetherionCore)" 'de/aetherion/core/social/PartyBook.class' || need "the Core jar has no PartyBook"
has_class "$(J AetherionCore)" 'de/aetherion/core/social/Mailbox.class' || need "the Core jar has no Mailbox"
has_class "$(J AetherionCore)" 'de/aetherion/core/social/FriendNotices.class' || need "the Core jar has no FriendNotices"
has_class "$(J AetherionCore)" 'de/aetherion/core/social/QuietComings.class' || need "the Core jar has no QuietComings"
names "$(J AetherionCore)" 'de/aetherion/core/wipe/BetaWipe.class' 'friends.yml' && need "the Core jar's BetaWipe still wipes friends.yml"
has_class "$(J AetherionCore)" 'de/aetherion/core/social/PartyService.class' || need "the Core jar has no PartyService (older than PR 485)"
has_class "$(J AetherionItems)" 'de/aetherion/items/social/PartyService.class' && need "the Items jar still has its own PartyService (older than PR 485)"
names "$(J AetherionDungeons)" 'de/aetherion/dungeons/run/loot/Caskets.class' 'placeEach' || need "the Dungeons jar's caskets are not one per player"
names "$(J AetherionDungeons)" 'de/aetherion/dungeons/run/feature/Shades.class' 'deep_ghost_mode' || need "the Dungeons jar has no ghosts"
names "$(J AetherionDungeons)" 'floors.yml' 'monster-health-x' || need "the Dungeons jar's floors.yml has no monster-health-x"
names "$(J AetherionDungeons)" 'config.yml' 'revive-seconds: 4.5' || need "the Dungeons jar's config.yml does not say revive-seconds: 4.5"
has_class "$(J BossEngine)" 'de/aetherion/bossengine/instance/deep/Rubble.class' || need "the BossEngine jar has no Rubble (arenas do not break)"
names "$(J BossEngine)" 'de/aetherion/bossengine/instance/deep/SentinelScript.class' 'beginCharge' || need "the BossEngine jar's Sentinel has no charge"
names "$(J BossEngine)" 'de/aetherion/bossengine/instance/HollowSunDirector.class' 'clampToReach' || need "the BossEngine jar's Hollow Sun does not aim past its ring"
# this round (PR 489 + PR 488)
names "$(J AetherionItems)" 'de/aetherion/items/dungeon/CallingAbilities.class' 'onCallingKey' || need "the Items jar has no Sneak+F calling (not this round's main)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/AetherionManagerListener.class' 'dungeonMapOrFallback' && need "the Items jar still swaps the journal for the Dungeon Map"
names "$(J AetherionDungeons)" 'de/aetherion/dungeons/run/Run.class' 'deathScreen' || need "the Dungeons jar has no death screen"
has_class "$(J AetherionCore)" 'de/aetherion/core/social/FriendCommands.class' || need "the Core jar has no FriendCommands (older than the islewalk round)"
# round deepgear (PR 491)
names "$(J AetherionItems)" 'de/aetherion/items/dungeon/DungeonLadder.class' 'dungeonItemBuff' || need "the Items jar has no Dungeon Item buff (not this round's main)"
names "$(J AetherionItems)" 'de/aetherion/items/hud/StatusPanel.class' 'HudFocus' || need "the Items jar's StatusPanel does not draw for ghosts"
names "$(J AetherionItems)" 'de/aetherion/items/manager/ActiveEquipmentStats.class' 'capInside' && need "the Items jar still caps surface gear inside a run"
# round hollow (PR 492)
names "$(J AetherionItems)" 'de/aetherion/items/world/HollowPlace.class' 'hollow.cols' || need "the Items jar has no HollowPlace (older than PR 492, round hollow)"
has_file "$(J AetherionItems)" 'hollow.cols' || need "the Items jar carries no hollow.cols"
names "$(J AetherMobs)" 'de/aetherion/aethermobs/listener/HabitatDiscovery.class' 'HollowPlace' || need "the AetherMobs jar's habitat discovery does not skip the Hollow"
# this round (PR 493): the monsters' tactics
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/run/mob/Tactics.class' || need "the Dungeons jar has no Tactics (not this round's main)"
names "$(J AetherionDungeons)" 'floors.yml' 'slot-spread-degrees' || need "the Dungeons jar's floors.yml has no tactics section"
names "$(J AetherionDungeons)" 'floors.yml' 'ladder: {health-x: 5.2, hit-x: 6.3}' || need "the Dungeons jar's floors.yml has not Robb's ladder (2026-12-18)"
names "$(J BossEngine)" 'de/aetherion/bossengine/combat/BossCurve.class' 'dungeon_sovereign' || need "the BossEngine jar has no BossCurve entry for the Sovereign"
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/surface.py" \
  || need "a bundle script is broken"
for f in lib.sh go.sh rollback.sh stage.sh prep.sh waitdone.sh; do bash -n "$ST/$f" || need "$f is broken"; done
[ -s "$ST/expected_missing.txt" ] || need "expected_missing.txt is empty"
[ -n "$(prev_sums)" ] || need "no jars.sha256 of the rounds $PREVS found (staging/<round> or backups/<round>) - cannot tell what is live"
[ -e "$BK/go.started" ] && [ "$MODE" != --dry ] && need "$BK/go.started exists (the round ran before?)"
# every backend: running, each of the round's jars it loads exactly once and still a recent round's, no other plugin
# there leans on them; then the surface check once per live jar
declare -A LIVE TODO PLS SURF
SURF_TXT=$(mktemp)
for a in $ORDER; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { need "$a server dir not resolved"; continue; }
  n=$(java_all "$d" | grep -c .)
  [ "$n" = 1 ] || need "$a: $n java processes (expected 1)"
  PLS[$a]=$(plugins_of "$a")
  [ -n "$(jars_named "$d" AetherionCore)" ] || need "$a loads no AetherionCore"
  TODO[$a]=0
  for pl in ${PLS[$a]}; do
    js=$(jars_named "$d" "$pl")
    c=$(printf '%s' "$js" | grep -c .)
    [ "$c" = 1 ] || { need "$a has $c $pl jars ($(echo $js))"; continue; }
    LIVE[$a.$pl]=$js
    s=$(short "$d/plugins/$js")
    if [ "$s" != "${NEW[$pl]:-}" ]; then
      TODO[$a]=1
      prev_round "$pl" "$(full "$d/plugins/$js")" > /dev/null \
        || need "$a $pl live $s is not a jar any recent round deployed ($PREVS) - changed by hand? look first"
    fi
    k="$pl.$s"
    if [ -z "${SURF[$k]:-}" ]; then
      SURF[$k]=1
      out=$(python3 "$ST/surface.py" "$d/plugins/$js" "$(new_jar "$pl")" "$ST/expected_missing.txt" 2>&1)
      first=$(echo "$out" | head -1)
      echo "  surface $pl live $s: $first" >> "$SURF_TXT"
      echo "$out" | grep '^!!' | sed "s/^!! /!! $pl live $s: /" >> "$SURF_TXT"
      # what this round removes is in expected_missing.txt (main's own removals since the jars of round deeppolish);
      # beyond that a jar may miss only numbered inner classes (Outer$1), which javac numbers anew whenever the outer
      # class changes
      if [ "$s" != "${NEW[$pl]:-}" ]; then
        re="^MISSING [0-9]+ = [0-9]+ expected \+ 0 removed earlier in main \+ [0-9]+ anonymous;"
        [[ "$first" =~ $re ]] || echo "!! $pl live $s: expected \"MISSING <n> = <k> expected + 0 removed earlier in main + <m> anonymous;\"" >> "$SURF_TXT"
      fi
    fi
  done
  for j in "$d"/plugins/*.jar; do
    pn=$(plugname "$j")
    [[ " $ALL_PLUGINS " == *" $pn "* ]] && continue
    for dep in $(plugdeps "$j"); do
      [[ " $ALL_PLUGINS " == *" $dep "* ]] && need "$a: $pn ($(basename "$j")) leans on $dep and is not built in this round"
    done
  done
done
grep -q '^!!' "$SURF_TXT" && fail=1
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|brand\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
cat "$SURF_TXT"; rm -f "$SURF_TXT"
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "jars already this round's" ) | $(players "$a")"
done
# read only: a live override would keep the old floor boss numbers (the jar's defaults count only where no key is set)
for a in $ORDER; do
  d=$(dir_of "$a")
  y="$d/plugins/BossEngine/config.yml"
  if [ -f "$y" ]; then
    o=$(grep -nE 'dungeon_(sentinel|frostbound|sovereign)' "$y" | tr -d '\r' | tr '\n' ' ' | cut -c1-160)
    [ -n "$o" ] && echo "  info $a BossEngine config names a floor boss: $o"
  fi
  y="$d/plugins/AetherionDungeons/floors.yml"
  [ -f "$y" ] && echo "  info $a live floors.yml: $(grep -cE 'monster-(health|hit)-x' "$y") monster factor lines (0 = the jar's count)"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"; date '+%F %T' > "$BK/go.started"

# ------------------------------------------------------------------ 1. one chat line on every server
NOTICED=0
echo "=== chat notice on every server $(date +%T)"
for a in $ORDER; do [ "${TODO[$a]}" = 1 ] && notice "$a"; done
[ "$NOTICED" = 0 ] || sleep 5

# ------------------------------------------------------------------ 2. the backends, one after the other
declare -A RESULT ERRS
# proof <alias> <dir> <inode> <lines>: what this start itself says (only printed, never a rollback): the Deep's role
# and floors (Dungeons), the Undercroft on mmo-d, and whether the live config sets the door's hold (it should not)
proof() {
  local a=$1 d=$2 B pl v
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  grep -E 'Presence: |Parties: ' "$B" | sed 's/^\[[0-9:]* //' | nodir | san | cut -c1-160 | head -2 | sed 's/^/  proof: /'
  for pl in $(plugins_of "$a"); do
    case "$pl" in
      AetherionDungeons)
        grep -E 'Dungeon role=|The Deep runs on|Floor [0-9]+: [0-9]+ rooms|Floor [0-9]+ has no pool|Floor [0-9]+ is not loaded|The Undercroft (stands|was pasted)|floors\.yml: ' "$B" \
          | sed 's/^\[[0-9:]* //' | nodir | san | cut -c1-220 | head -8 | sed 's/^/  proof: /'
        grep -q 'AetherionDungeons enabled' "$B" || echo "  NOTE $a: no \"AetherionDungeons enabled\" line in this start"
        ;;
    esac
  done
  rm -f "$B"
}
# deploy_one <alias>: stop, jars, start, check; back to the old jars when the start is not right
deploy_one() {
  local a=$1 d p pl live s
  d=$(dir_of "$a"); p="$d/plugins"
  clear_of_midnight "$a"
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running after the stop - nothing changed there"; RESULT[$a]="NOT TOUCHED (did not stop)"; return 1; }
  mkdir -p "$BK/$a"
  for pl in ${PLS[$a]}; do
    live=${LIVE[$a.$pl]}
    if [ "$(short "$p/$live")" = "${NEW[$pl]}" ]; then echo "  $pl already ${NEW[$pl]}"; continue; fi
    [ -e "$BK/$a/$live" ] || cp -p "$p/$live" "$BK/$a/$live"
    cp "$(new_jar "$pl")" "$p/$live.$NAME-tmp" && chown --reference="$BK/$a/$live" "$p/$live.$NAME-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.$NAME-tmp" && mv -f "$p/$live.$NAME-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  ERRS[$a]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then
    proof "$a" "$d" $s
    RESULT[$a]=OK
    echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jars go back"
  stop_server "$a" "$d" || echo "!! $a java still running"
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jars run)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}

jars_on=1
for a in $ORDER; do
  if [ "${TODO[$a]}" != 1 ]; then echo "=== $a: jars already this round's"; RESULT[$a]="jars already this round's"; continue; fi
  if [ "$jars_on" = 0 ]; then echo "=== $a: left as it was (a backend before it did not come up right)"; RESULT[$a]="NOT TOUCHED (old jars, still running)"; continue; fi
  deploy_one "$a" || jars_on=0
done

echo "=== after the round $(date +%T)"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in $ALL_PLUGINS; do
    for j in $(jars_named "$d" "$pl"); do line="$line ${pl#Aetherion}=$(short "$d/plugins/$j")"; done
  done
  echo "--- $a:$line | ${ERRS[$a]:-not restarted}"
done
echo "=== summary $(date +%T)"
echo "  pack: unchanged (not part of this round)"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
