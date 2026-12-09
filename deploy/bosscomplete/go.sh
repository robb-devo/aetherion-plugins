#!/bin/bash
# The whole boss fight goes live (2026-12-09, PR 358, with the boss weapons' effects of PR 356), one round:
#   pack:  the served pack built on the PC from the live one (served.zip): the boss plates (three images in
#          font/bar and their providers in the default font, glyphs E958..E96A) and the weapon effects' glyphs
#          (E520..E52C in the font aetherion:vfx, five older glyphs made small enough for the client). pack.path
#          names the served zip, the proxy's url must serve exactly that file, live.sha1 is the sha1 of the zip the
#          PC built from.
#   jars:  the Core (boss plates, the sky clock, quiet places for particles), Items (weapon effects, the altar's
#          light pillar, the Borderlands as a quiet place), Quests (Egon's quest and every gate before the mainland
#          are gone), BossEngine (entrances, turning points, ends, a sky per fight, a leaving boss takes its body),
#          Hub (no FIND EGON card) and Foraging (one line). Each server gets exactly those it already loads, each
#          keeps its live file name; all of a server's jars go in one stop.
# The pack goes first: the new jars with the old pack would draw missing-glyph boxes, the old jars with the new
# pack change nothing anyone sees. A server restarts once it has been empty for a minute; one with players goes
# last, after LAST_WAIT minutes with ae-stop's countdown. A server that does not come up right gets its old jars
# back on its own and the run stops (rollback.sh does the same by hand). Backups: backups/<this folder's name>.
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
IJ=$(new_jar AetherionItems); QJ=$(new_jar AetherionQuests); CJ=$(new_jar AetherionCore)
BJ=$(new_jar BossEngine); HJ=$(new_jar AetherionHub); FJ=$(new_jar AetherionForaging)
need() { echo "!! $1"; fail=1; }
# the weapon effects (PR 356, merged but never live)
has_class "$IJ" 'de/aetherion/items/hud/WeaponVfx.class' || need "the Items jar has no WeaponVfx (the effect kit)"
has_class "$IJ" 'de/aetherion/items/combat/system/BossWeaponStrike.class' || need "the Items jar has no BossWeaponStrike"
names "$IJ" 'de/aetherion/items/hud/WeaponVfx.class' 'Weapon effects: ' || need "the Items jar's WeaponVfx has no start-up proof line (an older tree?)"
# what is live since the round combatroad must still be in it
has_class "$IJ" 'de/aetherion/items/world/BorderlandsGround.class' || need "the Items jar has no BorderlandsGround (round combatroad)"
has_class "$IJ" 'de/aetherion/items/world/PatrolWrecks.class' || need "the Items jar has no PatrolWrecks (round combatroad)"
names "$IJ" 'de/aetherion/items/item/BossWeaponLook.class' 'gravwell_cleaver' || need "the Items jar's BossWeaponLook has no weapon models"
has_class "$QJ" 'de/aetherion/quests/listener/FightRoad.class' || need "the Quests jar has no FightRoad (round combatroad)"
has_class "$BJ" 'de/aetherion/bossengine/body/BossBody.class' || need "the BossEngine jar has no BossBody (round combatroad)"
# PR 358, the Core: boss plates, the sky clock, quiet places; the Hub's starter hint is out of the interface
has_class "$CJ" 'de/aetherion/core/api/BarChrome$Plate.class' || need "the Core jar has no BarChrome.Plate (the boss plates)"
has_class "$CJ" 'de/aetherion/core/api/SkyClock.class' || need "the Core jar has no SkyClock"
names "$CJ" 'de/aetherion/core/api/ParticleDiet.class' 'Vanilla particles OFF in ' || need "the Core jar's ParticleDiet knows no quiet places"
names "$CJ" 'de/aetherion/core/api/HubAccess.class' 'sendStarterHint' && need "the Core jar's HubAccess still has sendStarterHint (an older tree?)"
# Items: the Borderlands are a quiet place, the altar's mark is the light pillar, nobody is sent to Egon
names "$IJ" 'de/aetherion/items/world/BorderlandsGround.class' 'the Borderlands' || need "the Items jar's BorderlandsGround names no quiet place"
names "$IJ" 'de/aetherion/items/world/BorderlandsRiteService.class' 'LightPillar' || need "the Items jar's altar has no light pillar"
names "$IJ" 'de/aetherion/items/guide/DiscordGuideHook.class' 'Egon' && need "the Items jar's guide still names Egon"
# Quests: Egon's quest and its gates are gone
has_class "$QJ" 'de/aetherion/quests/ui/LedgerBriefingGUI.class' || need "the Quests jar has no LedgerBriefingGUI"
has_class "$QJ" 'de/aetherion/quests/listener/GraduateLanding.class' || need "the Quests jar has no GraduateLanding"
for gone in ui/EgonBriefingGUI listener/HarbourArrival ui/EgonHintParticles; do
  has_class "$QJ" "de/aetherion/quests/$gone.class" && need "the Quests jar still has ${gone##*/} (Egon's quest)"
done
names "$QJ" 'de/aetherion/quests/util/QuestStoryGate.class' 'kitFiled' && need "the Quests jar's QuestStoryGate still has kitFiled (the closed PR 357)"
unzip -p "$QJ" lang/de.yml 2>/dev/null | grep -aq 'gather_wood' && need "the Quests jar's German file still has gather_wood"
# BossEngine: the fights
has_class "$BJ" 'de/aetherion/bossengine/fx/FightSky.class' || need "the BossEngine jar has no FightSky"
names "$BJ" 'de/aetherion/bossengine/body/BodyMoves.class' 'kneel' || need "the BossEngine jar's BodyMoves has no entrance moves"
names "$BJ" 'de/aetherion/bossengine/body/BossBody.class' 'shed' || need "the BossEngine jar's BossBody cannot shed a part"
names "$BJ" 'de/aetherion/bossengine/hud/BossBarHud.class' 'bridge_troll' || need "the BossEngine jar's BossBarHud knows no plates"
names "$BJ" 'de/aetherion/bossengine/instance/PathwardenDirector.class' 'kneel' || need "the BossEngine jar's Pathwarden has no entrance"
# Hub and Foraging: no pointer to Egon
names "$HJ" 'de/aetherion/hub/command/HubAdminCommand.class' 'EGON' && need "the Hub jar still has the FIND EGON card"
unzip -p "$HJ" config.yml 2>/dev/null | grep -aq 'starter-hint' && need "the Hub jar's config still has starter-hint"
names "$FJ" 'de/aetherion/foraging/ForagerChopDemo.class' 'Egon' && need "the Foraging jar's chop demo still names Egon"
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/pack_check.py" || { echo "!! a bundle script is broken"; fail=1; }
[ -n "$PX" ] && [ -d "$PX/plugins" ] || { echo "!! proxy: server folder not found (the pack url is read there)"; fail=1; }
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
      t="$PACK.bosscomplete-tmp"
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
# proof <alias> <dir> <inode> <lines>: what this start itself says about the round (the rest shows after a test).
# A line that is missing where it belongs is named with "!!" (the server itself runs, so nothing is rolled back).
proof() {
  local a=$1 d=$2 B
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  grep -aE "\\[Proof\\]|\\[Startup\\]" "$B" \
    | sed -E 's/^\[[0-9:]+ [A-Z]+\]: //' | san | cut -c1-220 | head -30 | sed "s/^/  proof $a: /"
  grep -aq "\\[Proof\\] Vanilla particles" "$B" \
    || echo "  note $a: no '[Proof] Vanilla particles' line in this start (no ProtocolLib on this server)"
  if [ "$a" = mmor ]; then
    grep -aq "Vanilla particles OFF in the Borderlands" "$B" \
      || echo "!! $a: the Borderlands are not a quiet place in this start - vanilla particles still show there"
  fi
  if [[ " ${PLS[$a]} " == *" AetherionItems "* ]]; then
    grep -aq "Weapon effects: kit ready" "$B" \
      || echo "!! $a: no 'Weapon effects: kit ready' line in this start - the boss weapons draw nothing there"
  fi
  if [[ " ${PLS[$a]} " == *" BossEngine "* ]]; then
    grep -aq "\\[Proof\\] Boss bodies" "$B" \
      || echo "!! $a: no '[Proof] Boss bodies' line in this start - the bosses show their old dressed mobs there"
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
    cp "$(new_jar "$pl")" "$p/$live.bosscomplete-tmp" && chown --reference="$BK/$a/$live" "$p/$live.bosscomplete-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.bosscomplete-tmp" && mv -f "$p/$live.bosscomplete-tmp" "$p/$live"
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
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jar runs)"; else RESULT[$a]="DOWN - needs a hand"; fi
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
