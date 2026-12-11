#!/bin/bash
# Round monsterforge goes live (2026-12-11, PR 387 + 388; PR 386's arena quiet rides along, it is live already):
#   pack:   the served pack built on the PC from the live one (served.zip): the monsters' bodies (boss/mob_*), the
#           Exile's modelled gates (story/), the ten Exile weapons (weapon/, codes 9008-9017) and 154 new
#           CustomModelData rows (crossbow and the potions at 9100: what a monster holds shows nothing). pack.path
#           names the served zip, the proxy's url must serve exactly that file, live.sha1 is the sha1 of the zip the
#           PC built from. It goes first: the old jars with the new pack change nothing anyone sees (nothing old asks
#           for the new codes); the new jars with the old pack would draw the monsters out of the wrong models.
#   jars:   Core (BossSpawnAccess, the gates' look in ExileDoors) on all seven; Items (monster bodies + /monsters,
#           the Exile's modelled gates, the ten weapons' models and effects) and Quests (the Little Usher opens the
#           grille, Orrin outside) on the six MMO backends; BossEngine (the monsters' bodies, Helios fair, the
#           Herald in English) where it runs; Fishing (the drowned and the guardians in bodies) and Tutorial (the
#           graveyard's sleeper) where they run. Each keeps its live file name. No world patch, no config.
# mmo-c first, mmo-r second, the hub last. A server restarts once it has been empty for a minute; one with players
# goes last, after LAST_WAIT minutes with ae-stop's countdown. A server that does not come up right gets its old
# jars back on its own and the run stops (rollback.sh does the same by hand). Backups: backups/<name>.
# The modelled gates on mmo-c: the new Items jar lays barriers under the drawn gates while it runs and puts the map's
# own bars back when it stops (PR 388), so the old jars always find the map's gates.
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
CJ=$(new_jar AetherionCore); IJ=$(new_jar AetherionItems); QJ=$(new_jar AetherionQuests); BJ=$(new_jar BossEngine)
FJ=$(new_jar AetherionFishing); TJ=$(new_jar AetherionTutorial)
need() { echo "!! $1"; fail=1; }
# what is live since the rounds before must still be in it (up to exileroad, PR 384, and arenaquiet, PR 386)
has_class "$CJ" 'de/aetherion/core/world/WorldDecor.class' || need "the Core jar has no WorldDecor (the Exile's props)"
has_class "$CJ" 'de/aetherion/core/exile/ExileLift$Phase.class' || need "the Core jar's Exile lift is older than PR 378"
names "$CJ" 'de/aetherion/core/network/ExileArrival.class' "The King's Quay" || need "the Core jar's crossing is older than PR 378"
names "$CJ" 'de/aetherion/core/exile/ExileDoors.class' 'PlayerUseUnknownEntityEvent' || need "the Core jar's ExileDoors is older than PR 384"
has_class "$CJ" 'de/aetherion/core/api/BossGrounds.class' || need "the Core jar has no BossGrounds (PR 386)"
has_class "$IJ" 'de/aetherion/items/hud/WeaponVfx.class' || need "the Items jar has no WeaponVfx"
has_class "$IJ" 'de/aetherion/items/story/StorySites.class' || need "the Items jar has no StorySites"
names "$IJ" 'de/aetherion/items/world/BorderlandsGround.class' 'Borderlands quiet place: ' || need "the Items jar's quiet place is older than PR 371"
names "$IJ" 'de/aetherion/items/world/ExileRifts.class' 'Exile vial circles' || need "the Items jar's ExileRifts is older than PR 384"
names "$IJ" 'de/aetherion/items/combat/system/CombatConfig.class' 'swing-ring-hud' || need "the Items jar's combat config is older than PR 384"
names "$IJ" 'de/aetherion/items/world/NaturalSpawnGuard.class' 'BossGrounds' || need "the Items jar's NaturalSpawnGuard is older than PR 386"
python3 - "$IJ" <<'PY' || need "the Items jar's story-sites.json is not the live one's (105 lamps, 594 fixtures)"
import json, sys, zipfile
doc = json.loads(zipfile.ZipFile(sys.argv[1]).read("story-sites.json").decode("utf-8"))
sys.exit(0 if len(doc["exile"]["fixtures"]) == 594 and len(doc["exile"]["lamps"]) == 105 else 1)
PY
has_class "$QJ" 'de/aetherion/quests/story/ExileRoad.class' || need "the Quests jar has no ExileRoad"
names "$QJ" 'lang/de.yml' 'door_vial' || need "the Quests jar's de.yml has no Exile road"
has_class "$BJ" 'de/aetherion/bossengine/instance/rite/Beats.class' || need "the BossEngine jar has no Beats (PR 367)"
names "$BJ" 'boss-blocks.json' 'saint/needle@iron_block' || need "the BossEngine jar's boss-blocks.json is older than PR 367"
names "$BJ" 'de/aetherion/bossengine/instance/PathwardenDirector.class' 'DROP_FROM' \
  || names "$BJ" 'de/aetherion/bossengine/instance/PathwardenDirector.class' 'Sprung' || need "the BossEngine jar's Pathwarden is older than PR 384"
names "$BJ" 'de/aetherion/bossengine/instance/rite/WardenFx$Sword.class' 'keepFlat' || need "the BossEngine jar's swords still roll"
names "$BJ" 'de/aetherion/bossengine/manager/BossManager.class' 'publishLive' || need "the BossEngine jar's BossManager is older than PR 386"
# PR 387 + 388, this round
has_class "$CJ" 'de/aetherion/core/api/BossSpawnAccess.class' || need "the Core jar has no BossSpawnAccess (the monsters' bodies)"
has_class "$CJ" 'de/aetherion/core/exile/ExileGateLook.class' || need "the Core jar has no ExileGateLook (the modelled gates)"
names "$CJ" 'de/aetherion/core/exile/ExileDoors.class' 'ExileGateLook' || need "the Core jar's ExileDoors does not know the modelled gates"
has_class "$IJ" 'de/aetherion/items/world/MonsterLooks.class' || need "the Items jar has no MonsterLooks (the monsters' bodies)"
names "$IJ" 'plugin.yml' 'monsters:' || need "the Items jar's plugin.yml has no /monsters"
names "$IJ" 'de/aetherion/items/story/ExileGates.class' 'put back for the stop' || need "the Items jar's ExileGates is older than PR 388 (the map's gates would not go back on a stop)"
names "$IJ" 'de/aetherion/items/item/BossWeaponLook.class' 'world_splitter' || need "the Items jar's BossWeaponLook has no models for the Exile weapons"
names "$IJ" 'de/aetherion/items/combat/system/BossWeaponStrike.class' 'echo_blade' || need "the Items jar's BossWeaponStrike has no Exile weapons"
nw=0
for c in HeliosGearListener WorldEaterGearListener SeraphineGearListener EchoBladeAfterimage WorldSplitterRift StormcallerTempest \
         CycloneRodTempest VesperBellBasilica CataclysmRodNova MeteorMaceCrash; do
  for f in $(unzip -l "$IJ" 2>/dev/null | awk '{print $4}' | grep -E "^de/aetherion/items/listener/$c(\\\$[^/]*)?\\.class\$"); do
    nw=$((nw + 1))
    names "$IJ" "$f" 'org/bukkit/Particle' && need "the Items jar's $f still names a vanilla particle"
  done
done
[ "$nw" -ge 10 ] || need "the Items jar holds only $nw classes of the ten Exile weapons"
names "$QJ" 'de/aetherion/quests/story/ExileStory.class' 'exile_usher.desk.letin.label' || need "the Quests jar's Little Usher does not open the grille"
has_class "$BJ" 'de/aetherion/bossengine/api/BossSpawnAccessImpl.class' || need "the BossEngine jar has no BossSpawnAccessImpl"
names "$BJ" 'de/aetherion/bossengine/body/Wardrobe.class' 'wardrobe.far' || need "the BossEngine jar's Wardrobe has no far step"
names "$BJ" 'de/aetherion/bossengine/helios/herald/HeraldScript.class' '&6&lTHE HERALD' || need "the BossEngine jar's Herald is not English"
python3 - "$BJ" <<'PY' || need "the BossEngine jar's boss-bodies.json is not this round's (38 bodies, the 15 monster kinds and their 6 shots)"
import json, sys, zipfile
bodies = json.loads(zipfile.ZipFile(sys.argv[1]).read("boss-bodies.json").decode("utf-8"))["bodies"]
kinds = ["hollow_patrolman", "toll_slinger", "wall_crawler", "lampwretch", "ash_warden", "ash_warden_t3", "veil_choir",
         "crypt_sexton", "bone_reliquary", "lost_collier", "slag_tosser", "dock_dredger", "dock_dredger_deep",
         "current_wretch", "restless_sleeper", "shot_bone", "shot_lure", "shot_orb", "shot_slag", "shot_spike", "shot_stone"]
sys.exit(0 if len(bodies) == 38 and all("mob_" + k in bodies for k in kinds) else 1)
PY
names "$FJ" 'de/aetherion/fishing/FishingEncounterListener.class' 'de/aetherion/items/world/MonsterLooks' || need "the Fishing jar does not dress its monsters"
names "$TJ" 'de/aetherion/tutorial/isle/Graveyard.class' 'mob_restless_sleeper' || need "the Tutorial jar's graveyard has no sleeper body"
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/pack_check.py" || need "a bundle script is broken"
python3 -c 'import json,sys; sys.exit(0 if len(json.load(open(sys.argv[1]))) == 154 else 1)' "$ST/overrides.json" || need "overrides.json does not name 154 rows"
[ -n "$PX" ] && [ -d "$PX/plugins" ] || need "proxy: server folder not found (the pack url is read there)"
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
    python3 "$ST/pack_check.py" "$PACK" "$ST/served.zip" "$ST/expected.sha256" "$ST/overrides.json" > "$ST/pack-check.txt" 2>&1 \
      || { echo "!! served pack:"; cat "$ST/pack-check.txt"; fail=1; }
  fi
fi
[ "$PACK_TODO" = 1 ] && [ -e "$BK/pack" ] && { echo "!! $BK/pack exists already (the pack part ran before?)"; fail=1; }
# every server: running, each of the round's jars it loads exactly once; one that loads none of them is left alone
declare -A LIVE TODO PLS
for a in $ORDER; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { echo "!! $a server dir not resolved"; fail=1; continue; }
  n=$(java_all "$d" | grep -c .)
  [ "$n" = 1 ] || { echo "!! $a: $n java processes (expected 1)"; fail=1; }
  PLS[$a]=$(plugins_of "$a")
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
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
[ "$PACK_TODO" = 1 ] && sed 's/^/  /' "$ST/pack-check.txt"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  [ -n "${PLS[$a]}" ] || { echo "  $a: loads none of this round's plugins - left alone"; continue; }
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
      t="$PACK.$NAME-tmp"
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
      rmdir "$BK/pack" 2>/dev/null
      echo "!! no backup of the served pack - not swapped"; PACK_RESULT="NOT SWAPPED (no backup)"
    fi
  fi
fi

# ------------------------------------------------------------------ 2. the backends
declare -A RESULT ERRS
# proof <alias> <dir> <inode> <lines>: what this start itself says about the round (the rest shows after a test).
# A line that is wrong where it belongs is named with "!!", one that has not come yet with "note" (the server itself
# runs, so nothing is rolled back for either).
proof() {
  local a=$1 d=$2 B
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  grep -aE "\\[Proof\\]|\\[Startup\\]" "$B" \
    | sed -E 's/^\[[0-9:]+ [A-Z]+\]: //' | san | cut -c1-220 | head -40 | sed "s/^/  proof $a: /"
  case " ${PLS[$a]} " in *" AetherionItems "*)
    if grep -aq "\\[Proof\\] Story sites:" "$B"; then
      grep -aq "\\[Proof\\] Story sites: Exile 105 lamps in place of lanterns, 594 wall and hanging lamps" "$B" \
        || echo "!! $a: the '[Proof] Story sites' line does not count 105 lamps and 594 fixtures"
    else
      echo "  note $a: no '[Proof] Story sites' line yet (it comes five seconds after the start; see the log later)"
    fi
    if grep -aq "\\[Proof\\] Monster bodies:" "$B"; then
      if [[ " ${PLS[$a]} " == *" BossEngine "* ]]; then
        grep -aq "\\[Proof\\] Monster bodies: on, 15 of 15 kinds in the catalog" "$B" \
          || echo "!! $a: the '[Proof] Monster bodies' line does not say 'on, 15 of 15 kinds' (BossEngine runs here)"
      else
        grep -aq "\\[Proof\\] Monster bodies: no BossEngine on this backend" "$B" \
          || echo "  note $a: the '[Proof] Monster bodies' line is not the 'no BossEngine on this backend' one"
      fi
    else
      echo "  note $a: no '[Proof] Monster bodies' line yet (it comes three seconds after the start; see the log later)"
    fi ;;
  esac
  if [[ " ${PLS[$a]} " == *" BossEngine "* ]]; then
    grep -aq "\\[Proof\\] Boss matter: 782 modelled pieces in 7 sets" "$B" \
      || echo "!! $a: no '[Proof] Boss matter: 782 modelled pieces in 7 sets' line in this start"
    grep -aq "\\[Proof\\] Boss bodies: 38 modelled: " "$B" \
      || echo "!! $a: no '[Proof] Boss bodies: 38 modelled' line in this start (17 bosses + 21 monster bodies and shots)"
  fi
  if [ "$a" = mmoc ]; then
    grep -aq "\\[Proof\\] Exile vial circles: 4 on aetherion_exile" "$B" \
      || echo "  note $a: no '[Proof] Exile vial circles' line yet (it comes a few seconds after the Exile world is loaded)"
    if grep -aq "\\[Proof\\] Exile gates:" "$B"; then
      grep -aq "\\[Proof\\] Exile gates: 4 of 4 gates modelled" "$B" \
        || echo "!! $a: the '[Proof] Exile gates' line does not say '4 of 4 gates modelled'"
    else
      echo "  note $a: no '[Proof] Exile gates' line yet (it comes four seconds after the start; see the log later)"
    fi
  fi
  rm -f "$B"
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
    RESULT[$a]=OK; echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jars go back"
  stop_server "$a" "$d" || echo "!! $a java still running"
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jars run)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}

LATER=""
stopped=0
case "$PACK_RESULT" in OK*|"already this round's") ;; *) stopped=1; echo "!! the pack is not this round's - no backend touched" ;; esac
for a in $ORDER; do
  [ "$stopped" = 1 ] && { RESULT[$a]="not touched (the run stopped earlier)"; continue; }
  if [ -z "${PLS[$a]}" ]; then RESULT[$a]="not part of this round"; continue; fi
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
  echo "--- $a:$line | ${ERRS[$a]:-not restarted}"
done
echo "=== summary $(date +%T)"
echo "  pack: $PACK_RESULT"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
