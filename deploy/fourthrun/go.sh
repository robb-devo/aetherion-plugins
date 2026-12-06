#!/bin/bash
# Robb's fourth run goes live (2026-12-06, PR #327), one round for all of it:
#   pack:  the served pack built on the PC from the live one (served.zip): the wall map (world prop 8463), the gear
#          stall (isle prop 8326), the clear sprites of the vanilla XP bar, the arrival film's white overlay, the
#          sound events of the level-up and the NPC voices. pack.path names the served zip, the proxy's url must
#          serve exactly that file, live.sha1 is the sha1 of the zip the PC built from (no swap over any other).
#   jars:  Core, Items, Quests, Tutorial, Mining, Farming, Fishing, Foraging, Hub, AetherMobs, Pit: each server
#          gets exactly those it already loads, each keeps its live file name. All of a server's jars go in one
#          stop (the new plugins need the new Core; the Core only grew, so the plugins that stay keep working).
#   mmo-t: while it is down, the ferry's first mooring line gets its end at the hull (one rope of Morningbell's
#          decor.json), and Dobb's signed skin goes into the Tutorial's skins-signed.yml (only when the PC staged
#          dobb.skin; without it he stays bare and the log says so).
#   mmo-r: while it is down, the gear trader moves to his stall (four lines of the Quests npcs.yml), the wall
#          map is added to the main world's decor.json, the Mining config gets the lift's rope-top line, and the
#          Mining Isle's 400 chunks are swapped for the repaired isle (isle/swap.py, as in the rounds isleswap and
#          islepolish: every other chunk of the four region files is carried over byte for byte; 251 blocks differ:
#          Kip's hut out of the Haul Road, the rope dormer, the chain over the cage).
#   Every patched file has its copy from before in backups/<round>/<alias>/files, the isle in .../mmor/swap. A file
#   that is not as surveyed is left alone and the round goes on (files.py says SKIP).
# A server restarts once it has been empty for a minute; one with players goes last, after LAST_WAIT minutes with
# ae-stop's countdown. A server that does not come up right gets its old jars, files and (mmo-r) isle back on its
# own and the run stops (rollback.sh does the same by hand). Backups: backups/<this folder's name>.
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
CJ=$(new_jar AetherionCore); IJ=$(new_jar AetherionItems); QJ=$(new_jar AetherionQuests); TJ=$(new_jar AetherionTutorial)
NJ=$(new_jar AetherionMining); FJ=$(new_jar AetherionForaging)
has_class "$CJ" 'de/aetherion/core/api/ScreenRide.class' || { echo "!! the Core jar has no ScreenRide"; fail=1; }
names "$CJ" 'de/aetherion/core/api/ChatGate.class' 'chat>note' || { echo "!! the Core jar's chat gate has no quiet notes"; fail=1; }
names "$CJ" 'de/aetherion/core/exile/CineCam.class' coverUntilAttached || { echo "!! the Core jar's film lens has no cover"; fail=1; }
has_class "$CJ" 'de/aetherion/core/exile/CineCamGuard.class' || { echo "!! the Core jar has no CineCamGuard (third run missing)"; fail=1; }
names "$IJ" 'de/aetherion/items/skill/AetherionXpBarSync.class' 'vanilla-xp-bar' || { echo "!! the Items jar still mirrors the level on the vanilla XP bar"; fail=1; }
has_class "$QJ" 'de/aetherion/quests/npc/NpcStalls.class' || { echo "!! the Quests jar has no NpcStalls"; fail=1; }
names "$TJ" 'de/aetherion/tutorial/isle/Skins.class' 'no signed texture yet' || { echo "!! the Tutorial jar has the old Skins"; fail=1; }
names "$NJ" 'de/aetherion/mining/isle/MineLift.class' 'rope-top' || { echo "!! the Mining jar's lift has no rope"; fail=1; }
has_class "$FJ" 'de/aetherion/foraging/AxeRhythm.class' || { echo "!! the Foraging jar has no AxeRhythm"; fail=1; }
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/files.py" "$ST/pack_check.py" "$ST/isle/swap.py" || { echo "!! a bundle script is broken"; fail=1; }
[ -s "$ST/isle/manifest.json" ] && [ -s "$ST/isle/decor.json" ] && [ "$(ls "$ST/isle/region" 2>/dev/null | grep -c '\.mca$')" = 4 ] || { echo "!! the isle's stage is incomplete"; fail=1; }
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
# every server: running, each of the round's jars it loads exactly once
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
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
# what the round will do to files, read only (the same looks are taken again once the server is down)
look() { # look <alias> <what> <path under the server dir> [more args]
  local a=$1 what=$2 rel=$3 d; shift 3
  d=$(dir_of "$a")
  if [ -f "$d/$rel" ]; then python3 "$ST/files.py" "$what" "$d/$rel" "$@" --check 2>&1 | tail -1 | sed "s/^/  $a /"
  else echo "  $a $what: no $rel - will be left out"; fi
}
if echo " $ORDER " | grep -q ' mmot '; then
  look mmot rope "$MMOT_DECOR"
  if [ -s "$ST/dobb.skin" ]; then look mmot skin "$MMOT_SKINS" "$ST/dobb.skin"; else echo "  mmot skin: no dobb.skin staged - Dobb stays bare this round"; fi
fi
ISLE=0
if echo " $ORDER " | grep -q ' mmor '; then
  RD=$(dir_of mmor)
  look mmor npc "$MMOR_NPCS"; look mmor map "$MMOR_DECOR"; look mmor lift "$MMOR_MINING"
  if [ -f "$RD/$MMOR_WORLD/level.dat" ]; then
    if [ -e "$BK/mmor/swap/swap-backup.json" ]; then
      echo "  mmor isle: swapped by this round already (backup there) - not again"
    elif python3 "$ST/isle/swap.py" --world "$RD/$MMOR_WORLD" --stage "$ST/isle" --backup "$BK/mmor/swap" > "$ST/swap-dry.txt" 2>&1; then
      sed 's/^/  mmor isle: /' "$ST/swap-dry.txt" | san; ISLE=1
      echo "  mmor isle region files: $(owners "$RD/$MMOR_WORLD")"
    else
      echo "!! mmor isle: the swap's dry run failed - the isle stays as it is: $(tail -1 "$ST/swap-dry.txt" | cut -c1-160)"
    fi
  else
    echo "!! mmor: no world folder '$MMOR_WORLD' - the isle and the map stay as they are"
  fi
fi
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
[ "$PACK_TODO" = 1 ] && sed 's/^/  /' "$ST/pack-check.txt"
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
      t="$PACK.fourthrun-tmp"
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
ISLE_RESULT="not touched"
# proof <alias> <dir> <inode> <lines>: what this start itself says about the round (the rest shows after a test)
proof() {
  local a=$1 d=$2
  boot_log "$d" "$3" "$4" | grep -aE "\\[Proof\\]|WorldDecor: |Mining Isle: |The chat is for people|Cast skin signed" \
    | sed 's/^\\[[0-9:]* //' | san | cut -c1-200 | head -14 | sed "s/^/  proof $a: /"
}
deploy_one() { # deploy_one <alias> <why>
  local a=$1 why=$2 d p pl live s out own
  d=$(dir_of "$a"); p="$d/plugins"
  echo "=== $a stop $(date +%T) ($why)"
  stop_server "$a" "$d" || { echo "!! $a java still running after the stop - nothing swapped"; RESULT[$a]="NOT SWAPPED (did not stop)"; return 1; }
  mkdir -p "$BK/$a"
  for pl in ${PLS[$a]}; do
    live=${LIVE[$a.$pl]}
    if [ "$(short "$p/$live")" = "${NEW[$pl]}" ]; then echo "  $pl already ${NEW[$pl]}"; continue; fi
    [ -e "$BK/$a/$live" ] || cp -p "$p/$live" "$BK/$a/$live"
    cp "$(new_jar "$pl")" "$p/$live.fourthrun-tmp" && chown --reference="$BK/$a/$live" "$p/$live.fourthrun-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.fourthrun-tmp" && mv -f "$p/$live.fourthrun-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  if [ "$a" = mmot ]; then
    patch mmot "$d" rope "$MMOT_DECOR"
    if [ -s "$ST/dobb.skin" ]; then patch mmot "$d" skin "$MMOT_SKINS" "$ST/dobb.skin"; else echo "  skin: no dobb.skin staged - Dobb stays bare"; fi
  fi
  if [ "$a" = mmor ]; then
    patch mmor "$d" npc "$MMOR_NPCS"
    patch mmor "$d" map "$MMOR_DECOR"
    patch mmor "$d" lift "$MMOR_MINING"
    if [ "$ISLE" = 1 ]; then
      own=$(owners "$d/$MMOR_WORLD")
      if out=$(python3 "$ST/isle/swap.py" --world "$d/$MMOR_WORLD" --stage "$ST/isle" --backup "$BK/mmor/swap" --apply 2>&1) \
         && echo "$out" | tail -1 | grep -q '^APPLIED'; then
        echo "$out" | grep -vE '^backup ' | sed 's/^/  isle: /' | san
        ISLE_RESULT="swapped"
        [ "$(owners "$d/$MMOR_WORLD")" = "$own" ] || { echo "  !! isle: owner or mode of the region files changed: $(owners "$d/$MMOR_WORLD") (was $own)"; ISLE_RESULT="swapped, but look at the region files' owner"; }
      else
        echo "  !! isle: the swap failed - the isle goes back as it was: $(echo "$out" | tail -1 | cut -c1-160)"
        [ -f "$BK/mmor/swap/swap-backup.json" ] && python3 "$ST/isle/swap.py" --world "$d/$MMOR_WORLD" --backup "$BK/mmor/swap" --rollback 2>&1 | tail -1 | sed 's/^/  isle: /'
        [ -f "$BK/mmor/swap/swap-backup.json" ] && mv "$BK/mmor/swap" "$BK/mmor/swap-failed-$(date +%H%M%S)"
        ISLE_RESULT="NOT swapped (the swap failed, the old isle stands)"
      fi
    fi
  fi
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
  [ "$a" = mmor ] && [ "$ISLE_RESULT" != "not touched" ] && ISLE_RESULT="back as it was (mmo-r was rolled back)"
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
echo "=== summary $(date +%T)"
echo "  pack: $PACK_RESULT"
echo "  Mining Isle on mmo-r: $ISLE_RESULT"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
