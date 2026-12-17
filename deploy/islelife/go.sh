#!/bin/bash
# Round islelife goes live (2026-12-17, the main island comes to life after Robb's second walk, Robb's typed go).
#   island: mmo-r's main world takes the island's changed chunks (a delta stage of 237 chunks, graft.py: their blocks,
#           entities and points of interest; every other chunk, the other isles and the Foraging Isle stay byte for
#           byte) with the props in decor.json and the scenes and lamps in scenes.json. Before it, with the server
#           stopped, rescue.py sends every player who logged out where the island now has a new block to the spawn.
#           After it, cfg.py changes two Quests files: npcs.yml (the 21 quest NPCs who move into their own building,
#           value by value) and merchant-chest.yml (the merchant's sample chest row follows him into his hall).
#   jars:   all 17 of the reactor built from one main. Each server gets exactly those it already loads (the Deep's
#           floor servers too, where the host has them). Before anything is touched: every live jar must still be one
#           that a recent round deployed (PREVS) and, held against its new one, may miss only what main removed
#           (expected_missing.txt) and renumbered inner classes.
#   pack:   the served pack built on the PC from the live one and the same main (the scenes' and lamps' models, the
#           signpost boards, the cart horse). It goes first; pack.path names the served zip, the proxy's url must
#           serve it, and live.sha1 (the zip the PC built from) must still be the served one.
# One clickable chat line on every server first, then each backend restarts at once, players or not (Robb 2026-12-11):
# mmo-r first, the hub last; the proxy keeps running. A backend that does not come up right gets its old jars (on mmo-r
# also the old island chunks, configs and player files) back on its own and the backends after it are left as they
# are. Backups: backups/<name>.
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
# round deepway (PR 477, live since 2026-12-17 15:04): the door that stays open for its party, the arrows that end
# with it, the props drawn as far as their room
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/hub/HubDoor.class' || need "the Dungeons jar has no HubDoor (older than PR 477, round deepway)"
names "$(J AetherionDungeons)" 'de/aetherion/dungeons/run/Run.class' 'held' || need "the Dungeons jar's Run cannot be held by the door"
names "$(J AetherionDungeons)" 'config.yml' 'door-hold-seconds: 300' || need "the Dungeons jar's config.yml has no hub.door-hold-seconds: 300"
names "$(J AetherionDungeons)" 'config.yml' 'door-wait-seconds:' && need "the Dungeons jar's config.yml still sets hub.door-wait-seconds"
names "$(J AetherionDungeons)" 'structures/floor1/f1_panopticon.props.json' '"view":' || need "the Dungeons jar's Floor 1 props carry no view range (older export)"
names "$(J AetherionDungeons)" 'structures/floor3/f3_throne.props.json' '"view":' || need "the Dungeons jar's Floor 3 props carry no view range (older export)"
names "$(J AetherionCore)" 'de/aetherion/core/api/TalkAccess.class' 'unguide' || need "the Core jar's TalkAccess has no unguide"
names "$(J AetherionQuests)" 'de/aetherion/quests/ui/HintTrail.class' 'unpin' || need "the Quests jar's HintTrail has no unpin"
names "$(J AetherionQuests)" 'de/aetherion/quests/api/TalkAccessImpl.class' 'unguide' || need "the Quests jar's TalkAccess does not end the hub's arrows"
# this round: the scene engine, the errands on the tracker, the people in their rooms, the miners' look
has_class "$(J AetherionCore)" 'de/aetherion/core/world/scene/SceneEngine.class' || need "the Core jar has no SceneEngine (not this round's main, PR 479)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/SceneAccess.class' || need "the Core jar has no SceneAccess"
names "$(J AetherionCore)" 'config.yml' 'max-displays: 150' || need "the Core jar's config.yml has no scenes section"
has_class "$(J AetherionQuests)" 'de/aetherion/quests/isle/ErrandTrack.class' || need "the Quests jar has no ErrandTrack (the errands on the tracker)"
has_class "$(J AetherionQuests)" 'de/aetherion/quests/npc/StageRoom.class' || need "the Quests jar has no StageRoom"
has_class "$(J AetherionQuests)" 'de/aetherion/quests/npc/LifePoses.class' || need "the Quests jar has no LifePoses"
names "$(J AetherionQuests)" 'life/quests-life.json' '"journeyman"' || need "the Quests jar's quests-life.json is not this round's (no journeyman)"
names "$(J AetherionQuests)" 'life/quests-life.json' '"scene_roles"' || need "the Quests jar's quests-life.json has no scene_roles"
has_file "$(J AetherionQuests)" 'skins/cast/life_lamplighter.png' || need "the Quests jar has no skins/cast/life_lamplighter.png"
[ "$(unzip -p "$(J AetherionMining)" skins/cast/mine_bryn.png 2>/dev/null | sha256sum | cut -c1-64)" = 73b85eec7c68c513f35e3dab84842911442c0241f054286dc6c2968df12581c5 ] \
  || need "the Mining jar's skins/cast/mine_bryn.png is not the miner of this round"
# the round's own files and the stage (prep.sh checked the tarball's sha256 and unpacked it)
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/surface.py" "$ST/pack_check.py" \
  "$ST/cfg.py" "$ST/deep_patch.py" "$ST/rescue.py" "$SG/graft.py" "$SG/farmgraft.py" "$SG/swap.py" || need "a bundle script is broken"
for f in lib.sh go.sh rollback.sh stage.sh prep.sh waitdone.sh; do bash -n "$ST/$f" || need "$f is broken"; done
[ -s "$ST/expected_missing.txt" ] || need "expected_missing.txt is empty"
python3 - "$SG/manifest.json" "$ST/stage.expect" <<'PY' || need "the stage is not this round's (manifest against stage.expect)"
import json, sys
m = json.load(open(sys.argv[1]))
want = dict(l.split(None, 1) for l in open(sys.argv[2]).read().split("\n") if l.strip())
got = {"isle": m["isle"], "blocks_sha256": m["blocks_sha256"], "props": str(m["props"]), "seats": str(m["seats"]),
       "staged_chunks": str(m["staged_chunks"]), "scenes": str(m.get("scenes")), "delta_of": str(m.get("delta_of"))}
bad = [k for k in want if got.get(k) != want[k].strip()]
print("  stage: %s, %s chunks (a delta of the island %s), %s props, %s seats, %s scenes, blocks %s" % (got["isle"],
      got["staged_chunks"], got["delta_of"][:8], got["props"], got["seats"], got["scenes"], got["blocks_sha256"][:8]))
if bad:
    print("!! stage: %s" % ", ".join("%s is %s, want %s" % (k, got.get(k), want[k].strip()) for k in bad))
sys.exit(1 if bad else 0)
PY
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
# ---- the island on mmo-r: the graft's own dry run on the live files (reads only), who would wake up in a block, the
# config values
ISLE_TXT=$(mktemp)
ISLE_TODO=0
D_ISLE=$(dir_of "$ISLE")
W_ISLE=$(world_of "$D_ISLE")
if [ ! -f "$W_ISLE/level.dat" ]; then
  need "$ISLE: no world at the level-name of server.properties"
elif [ -e "$W_ISLE/$GRAFTED_MARK" ]; then
  echo "  $ISLE: the island is in already ($GRAFTED_MARK, an earlier run of this round)" >> "$ISLE_TXT"
else
  ISLE_TODO=1
  # the live files are read while the server runs: a chunk it is writing just then can look broken, so a refusal
  # gets one more try 15 s later (with the server stopped, the graft checks every chunk once more before it writes)
  for try in 1 2; do
    graft_dry "$W_ISLE" > "$ST/graft-dry.txt" 2>&1
    grep -q '^dry run: nothing was changed' "$ST/graft-dry.txt" && break
    [ "$try" = 1 ] && { echo "  $ISLE graft (dry): refused once ($(tail -1 "$ST/graft-dry.txt" | san | cut -c1-120)) - again in 15 s" >> "$ISLE_TXT"; sleep 15; }
  done
  graft_lines "$ST/graft-dry.txt" | sed "s/^/  $ISLE graft (dry): /" >> "$ISLE_TXT"
  grep -q '^dry run: nothing was changed' "$ST/graft-dry.txt" \
    || need "$ISLE: the graft's dry run refuses: $(tail -1 "$ST/graft-dry.txt" | san | cut -c1-200) (all of it: graft-dry.txt)"
  rescue_run "$D_ISLE" "$W_ISLE" > "$ST/rescue-dry.txt" 2>&1 || need "$ISLE: rescue.py failed: $(tail -1 "$ST/rescue-dry.txt" | san | cut -c1-200)"
  san < "$ST/rescue-dry.txt" | cut -c1-200 | sed "s/^/  $ISLE /" >> "$ISLE_TXT"
fi
[ "$ISLE_TODO" = 1 ] && [ -e "$BK/graft-$ISLE" ] && need "$BK/graft-$ISLE exists already (the graft ran before?)"
# LifeDirector reads plugins/AetherionQuests/quests-life.json before the jar's plan: one there would hide this round's
[ -e "$D_ISLE/plugins/AetherionQuests/quests-life.json" ] \
  && need "$ISLE: plugins/AetherionQuests/quests-life.json would hide the jar's new plan (NPC days) - move it away first"
if [ -e "$BK/$ISLE/cfg/.taken" ]; then
  echo "  $ISLE config: patched in an earlier run of this round" >> "$ISLE_TXT"
else
  python3 "$ST/cfg.py" plan "$D_ISLE" > "$ST/cfg-dry.txt" 2>&1 || need "$ISLE: the config values cannot be written (see cfg-dry.txt)"
  san < "$ST/cfg-dry.txt" | cut -c1-200 | sed "s/^/  $ISLE config: /; s/^  $ISLE config: !! /!! $ISLE config: /" >> "$ISLE_TXT"
  ISLE_TODO=1
fi
[ "$ISLE_TODO" = 1 ] && TODO[$ISLE]=1
# ---- the served pack: pack.path must be the file the proxy's url serves, and the PC built from exactly that zip
PACK=$(pack_file); U=$(pack_url); PACK_TODO=1
if [ -z "$PACK" ] || [ ! -f "$PACK" ]; then
  need "pack: pack.path is missing or names no file"
elif [ -z "$U" ]; then
  need "pack: no url in the proxy's pack.properties"
elif [ ! -f "$ST/served.zip" ]; then
  need "pack: served.zip is missing"
else
  us=$(url_sha1 "$U"); fs=$(sha1_of "$PACK"); ls=$(live_sha1); ns=$(sha1_of "$ST/served.zip")
  [ "$us" = "$fs" ] || need "pack: the url serves ${us:0:8}, pack.path holds ${fs:0:8} - not the served file"
  if [ "$fs" = "$ns" ]; then
    echo "pack: the served zip is this round's already (${ns:0:8})"; PACK_TODO=0
  elif [ -z "$ls" ]; then
    need "pack: live.sha1 (the served zip the PC built from) is missing"
  elif [ "$fs" != "$ls" ]; then
    need "pack: the served zip is ${fs:0:8}, the PC built from ${ls:0:8} - swapped since? build again"
  else
    python3 "$ST/pack_check.py" "$PACK" "$ST/served.zip" "$ST/pack_expected.json" > "$ST/pack-check.txt" 2>&1 \
      || { echo "!! served pack:"; cat "$ST/pack-check.txt"; fail=1; }
  fi
fi
[ "$PACK_TODO" = 1 ] && [ -e "$BK/pack" ] && need "$BK/pack exists already (the pack part ran before?)"
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|brand\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|graft\.py|rescue\.py|cfg\.py|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
cat "$SURF_TXT"; rm -f "$SURF_TXT"
cat "$ISLE_TXT"; rm -f "$ISLE_TXT"
[ "$PACK_TODO" = 1 ] && [ -f "$ST/pack-check.txt" ] && sed 's/^/  /' "$ST/pack-check.txt"
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "this round's already" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"; date '+%F %T' > "$BK/go.started"

# ------------------------------------------------------------------ 0. the pack (first: the new jars show its models)
PACK_RESULT="already this round's"
if [ "$PACK_TODO" = 1 ]; then
  echo "=== pack swap $(date +%T)"
  if [ "$(sha1_of "$PACK")" != "$(live_sha1)" ]; then
    echo "!! the served zip changed since the dry run - not swapped"
    PACK_RESULT="NOT SWAPPED (the served zip changed since the build)"
  else
    mkdir -p "$BK/pack"
    PACK_OLD=$(sha1_of "$PACK")
    if cp -p "$PACK" "$BK/pack/"; then
      t="$PACK.$NAME-tmp"
      if cp "$ST/served.zip" "$t" && chown --reference="$PACK" "$t" && chmod --reference="$PACK" "$t" && mv -f "$t" "$PACK"; then
        want=$(sha1_of "$PACK"); got=""
        for i in 1 2 3 4 5; do got=$(url_sha1 "$(pack_url)"); [ "$got" = "$want" ] && break; sleep 3; done
        echo "  served zip now sha1 ${want:0:8}, the url serves ${got:0:8} (old ${PACK_OLD:0:8}); the proxy picks the hash up within a minute"
        if [ "$got" = "$want" ]; then PACK_RESULT="OK (sha1 ${want:0:8}, was ${PACK_OLD:0:8})"
        else echo "!! the url does not serve the new pack - the old one goes back"; pack_restore; PACK_RESULT="ROLLED BACK (the url did not serve it)"; fi
      else
        rm -f "$t"; echo "!! the new pack could not be put in place - the old one stays"; PACK_RESULT="NOT SWAPPED (copy failed)"
      fi
    else
      rmdir "$BK/pack" 2>/dev/null
      echo "!! no backup of the served pack - not swapped"; PACK_RESULT="NOT SWAPPED (no backup)"
    fi
  fi
fi
case "$PACK_RESULT" in
  OK*|"already this round's") ;;
  *) echo "!! the pack is not this round's - no server touched"
     echo "=== summary $(date +%T)"; echo "  pack: $PACK_RESULT"; echo "ALL DONE $(date +%T)"; exit 1 ;;
esac

# ------------------------------------------------------------------ 1. one chat line on every server
NOTICED=0
echo "=== chat notice on every server $(date +%T)"
for a in $ORDER; do [ "${TODO[$a]}" = 1 ] && notice "$a"; done
[ "$NOTICED" = 0 ] || sleep 5

# ------------------------------------------------------------------ 2. the backends, one after the other
declare -A RESULT ERRS
# proof <alias> <dir> <inode> <lines>: what this start says about the island (only printed, never a rollback)
proof() {
  local B
  B=$(mktemp)
  boot_log "$2" "$3" "$4" > "$B"
  grep -E "WorldDecor: [0-9]+ props in 'world'|Scenes: [0-9]+ scenes|NPC days:|Island cast:|pad [a-z_]+: arc|\[Proof\] Land animals|crew" "$B" \
    | grep -vE "(ERROR|SEVERE|WARN)\]:" | sed 's/^\[[0-9:]* //; s/^\[[^]]*\]: //' | san | cut -c1-220 | head -24 | sed 's/^/  proof: /'
  grep -qE "WorldDecor: [0-9]+ props in 'world'" "$B" || echo "  NOTE $1: no \"WorldDecor: ... props in 'world'\" line in this start"
  grep -qE "Scenes: 7 scenes .* in 'world'" "$B" || echo "  NOTE $1: no \"Scenes: 7 scenes ... in 'world'\" line in this start"
  grep -qE "NPC days: [0-9]+ NPCs" "$B" || echo "  NOTE $1: no \"NPC days: ... NPCs\" line in this start"
  grep -qE "pad [a-z_]+: arc" "$B" || echo "  NOTE $1: no pad arc lines in this start"
  rm -f "$B"
}
# deploy_one <alias>: stop, jars (on mmo-r also the island and its config), start, check; back to the old
# jars (and the old island) when the start is not right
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
  local isle_ok=1
  if [ "$a" = "$ISLE" ]; then island_in "$d"; isle_ok=$ISLAND_OK; fi
  if [ "$isle_ok" = 1 ]; then
    s=$(snap "$d")
    echo "=== $a start $(date +%T)"
    start_server "$a" "$d" || echo "!! no java for $a after the start"
    boot_check "$a" "$d" $s
    ERRS[$a]=${BOOT_ERRS:-?}
    if [ "$BOOT_OK" = 1 ]; then
      [ "$a" = "$ISLE" ] && proof "$a" "$d" $s
      RESULT[$a]=OK
      echo "$a OK $(date +%T)"; return 0
    fi
    echo "!! $a did not come up right - its old jars go back"
    stop_server "$a" "$d" || echo "!! $a java still running"
  else
    echo "!! $a: the island could not go in - its old jars go back"
  fi
  restore_server "$a" "$d"
  [ "$a" = "$ISLE" ] && island_out "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jars run)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}

jars_on=1
for a in $ORDER; do
  if [ "${TODO[$a]}" != 1 ]; then echo "=== $a: this round's already"; RESULT[$a]="this round's already"; continue; fi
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
echo "  pack: $PACK_RESULT"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
