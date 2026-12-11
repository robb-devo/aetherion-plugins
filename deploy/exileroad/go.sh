#!/bin/bash
# Round exileroad goes live (2026-12-11, PR 384), Robb's Exile test (mmo-c) and combat test (mmo-r) in one round:
#   pack:   the served pack built on the PC from the live one (served.zip): the parry/dodge glyphs half size, the
#           game's attack indicator retextured (our swing ring is gone from the jar), the burning overlay lower and
#           paler. pack.path names the served zip, the proxy's url must serve exactly that file, live.sha1 is the
#           sha1 of the zip the PC built from. It goes first: the old jars with the new pack change nothing anyone
#           minds; the new Items jar with the old pack shows no ring and the old indicator.
#   worlds: while mmo-c is down for its jars, swap.py lays the Hollow Sun's way into the Exile (647 cells); while
#           mmo-r is down, the powder altar's arena into its main world (1,245 cells). Only the cells of each patch,
#           everything else stays as the server has it; backup first. If a patch does not go in, or the server does
#           not come up right, its old jars and its old world go back together.
#   jars:   Core (gate clicks, gate pass on a place card) on all seven; Items (vial circles, combat feel, hook,
#           story-sites.json 594 fixtures; also carries PR 383's booster refusal page) and Quests (the Exile road,
#           German overlay) on the six MMO backends; BossEngine (calmer rite bosses, Unbroken/Nihil smooth, the
#           Pathwarden) where it runs. Each keeps its live file name. No config.
# mmo-c first, mmo-r second, the hub last. A server restarts once it has been empty for a minute; one with players
# goes last, after LAST_WAIT minutes with ae-stop's countdown. A server that does not come up right gets its old
# jars (and world) back on its own and the run stops (rollback.sh does the same by hand). Backups: backups/<name>.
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
need() { echo "!! $1"; fail=1; }
# what is live since the rounds before must still be in it
has_class "$CJ" 'de/aetherion/core/world/WorldDecor.class' || need "the Core jar has no WorldDecor (the Exile's props)"
has_class "$CJ" 'de/aetherion/core/exile/ExileLift$Phase.class' || need "the Core jar's Exile lift is older than PR 378"
names "$CJ" 'de/aetherion/core/network/ExileArrival.class' "The King's Quay" || need "the Core jar's crossing is older than PR 378"
has_class "$IJ" 'de/aetherion/items/hud/WeaponVfx.class' || need "the Items jar has no WeaponVfx"
has_class "$IJ" 'de/aetherion/items/story/StorySites.class' || need "the Items jar has no StorySites"
names "$IJ" 'de/aetherion/items/world/BorderlandsGround.class' 'Borderlands quiet place: ' || need "the Items jar's quiet place is older than PR 371"
has_class "$BJ" 'de/aetherion/bossengine/instance/rite/Beats.class' || need "the BossEngine jar has no Beats (PR 367)"
names "$BJ" 'boss-blocks.json' 'saint/needle@iron_block' || need "the BossEngine jar's boss-blocks.json is older than PR 367"
# PR 384, this round
names "$CJ" 'de/aetherion/core/exile/ExileDoors.class' 'PlayerUseUnknownEntityEvent' || need "the Core jar's ExileDoors has no click guard"
names "$CJ" 'de/aetherion/core/exile/ExileDoors.class' 'org/bukkit/Particle' && need "the Core jar's ExileDoors still names a vanilla particle"
names "$IJ" 'de/aetherion/items/world/ExileRifts.class' 'Exile vial circles' || need "the Items jar's ExileRifts is the old rifts"
names "$IJ" 'de/aetherion/items/combat/system/CombatConfig.class' 'swing-ring-hud' || need "the Items jar's combat config has no swing-ring-hud switch"
python3 - "$IJ" "$ST/fixtures3.json" <<'PY' || need "the Items jar's story-sites.json is not this round's (105 lamps, 594 fixtures, the 3 new posts)"
import json, sys, zipfile
doc = json.loads(zipfile.ZipFile(sys.argv[1]).read("story-sites.json").decode("utf-8"))
fix = doc["exile"]["fixtures"]
want = json.load(open(sys.argv[2]))
sys.exit(0 if len(want) == 3 and all(f in fix for f in want) and len(fix) == 594 and len(doc["exile"]["lamps"]) == 105 else 1)
PY
has_class "$QJ" 'de/aetherion/quests/story/ExileRoad.class' || need "the Quests jar has no ExileRoad"
names "$QJ" 'lang/de.yml' 'door_vial' || need "the Quests jar's de.yml has no Exile road"
names "$BJ" 'de/aetherion/bossengine/instance/PathwardenDirector.class' 'DROP_FROM' \
  || names "$BJ" 'de/aetherion/bossengine/instance/PathwardenDirector.class' 'Sprung' || need "the BossEngine jar's Pathwarden is older than PR 384"
names "$BJ" 'de/aetherion/bossengine/instance/rite/WardenFx$Sword.class' 'keepFlat' || need "the BossEngine jar's swords still roll"
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/swap.py" "$ST/pack_check.py" || need "a bundle script is broken"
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
    python3 "$ST/pack_check.py" "$PACK" "$ST/served.zip" "$ST/expected.sha256" > "$ST/pack-check.txt" 2>&1 \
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
  has_world "$a" && TODO[$a]=1          # the world patch is this server's part of the round whatever its jars
done
# the worlds: there, not swapped before by this round, each patch's dry run clean (read only; the server may write a
# chunk while it is read, so three tries)
for a in $WORLD_HOSTS; do
  d=$(dir_of "$a"); w="$d/$(world_name "$a")"
  if [ -z "$d" ] || [ ! -d "$w/region" ]; then
    echo "!! $a: no $(world_name "$a")/region"; fail=1; continue
  fi
  [ -e "$(world_bk "$a")/swap-backup.json" ] && { echo "!! $a: $(world_bk "$a") holds a swap backup already (the swap ran before?)"; fail=1; }
  ok=0
  for try in 1 2 3; do
    world_swap "$a" "$d" > "$ST/world-dry-$a.txt" 2>&1 && grep -q '^dry run: nothing was changed' "$ST/world-dry-$a.txt" && { ok=1; break; }
    sleep 5
  done
  [ "$ok" = 1 ] || { echo "!! $a: swap.py's dry run failed:"; tail -5 "$ST/world-dry-$a.txt" | san; fail=1; }
  free=$(df -Pm "$w" | awk 'NR==2 {print $4}')
  [ "${free:-0}" -ge 500 ] || { echo "!! $a: only ${free:-?} MB free where the world lies"; fail=1; }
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
for a in $WORLD_HOSTS; do
  grep -vE '^dry run' "$ST/world-dry-$a.txt" | san | sed "s/^/  $a world: /"
  echo "  $a world now: $(world_fingerprint "$a" "$(dir_of "$a")")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"
declare -A WORLD_RESULT
for a in $WORLD_HOSTS; do WORLD_RESULT[$a]="not reached"; done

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
# A line that is missing where it belongs is named with "!!" (the server itself runs, so nothing is rolled back).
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
    fi ;;
  esac
  if [[ " ${PLS[$a]} " == *" BossEngine "* ]]; then
    grep -aq "\\[Proof\\] Boss matter: 782 modelled pieces in 7 sets" "$B" \
      || echo "!! $a: no '[Proof] Boss matter: 782 modelled pieces in 7 sets' line in this start"
  fi
  if [ "$a" = mmoc ]; then
    grep -aq "\\[Proof\\] Exile vial circles: 4 on aetherion_exile" "$B" \
      || echo "  note $a: no '[Proof] Exile vial circles' line yet (it comes a few seconds after the Exile world is loaded)"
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
  if has_world "$a"; then
    echo "=== $a world patch $(date +%T)"
    if world_swap "$a" "$d" --apply > "$ST/world-apply-$a.txt" 2>&1 && grep -q '^APPLIED' "$ST/world-apply-$a.txt" \
        && grep -q "^PROOF exile swap: $(world_cells "$a") of $(world_cells "$a") cells in place" "$ST/world-apply-$a.txt"; then
      san < "$ST/world-apply-$a.txt" | sed 's/^/  /'
      echo "  $a world now: $(world_fingerprint "$a" "$d")"
      WORLD_RESULT[$a]="OK ($(world_cells "$a") cells; backup in backups/$NAME/world-$a)"
    else
      echo "!! the world patch did not go in - the old world and the old jars go back, $a starts as it was"
      tail -8 "$ST/world-apply-$a.txt" | san
      WORLD_RESULT[$a]="FAILED, rolled back"
      restore_server "$a" "$d"
      s=$(snap "$d")
      start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
      if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the world patch failed; old jars and old world run)"; else RESULT[$a]="DOWN - needs a hand"; fi
      return 1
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
  has_world "$a" && WORLD_RESULT[$a]="rolled back with $a's jars"
  echo "!! $a did not come up right - its old jars go back$(has_world "$a" && echo ', and the old world')"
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
for a in $WORLD_HOSTS; do echo "  world ($a, $(world_name "$a")): ${WORLD_RESULT[$a]}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
