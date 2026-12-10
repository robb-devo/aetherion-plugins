#!/bin/bash
# The Exile rebuilt on its own world goes live (2026-12-10, PR 376), one round, no pack:
#   world: while mmo-c is down for its jar, swap.py lays the patch into the Exile's world (2,699,888 cells in 528
#          chunks; only the cells the forge changed, everything else stays as the server has it; backup first).
#          If the patch does not go in, or mmo-c does not come up right, its old jar AND the old world go back.
#   jar:   Items (story-sites.json: the 131 street lamps that were blocks are lamps/post props; StorySites reads
#          their size and draws them from far). The six MMO backends load it; each keeps its live file name.
#          No Core, no BossEngine, no Quests, no pack, no config.
# mmo-c goes first. A server restarts once it has been empty for a minute; one with players goes last, after
# LAST_WAIT minutes with ae-stop's countdown. A server that does not come up right gets its old jar back on its own
# and the run stops (rollback.sh does the same by hand). Backups: backups/<this folder's name>.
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
IJ=$(new_jar AetherionItems)
need() { echo "!! $1"; fail=1; }
# what is live since the rounds before must still be in it
has_class "$IJ" 'de/aetherion/items/hud/WeaponVfx.class' || need "the Items jar has no WeaponVfx (round bosscomplete)"
has_class "$IJ" 'de/aetherion/items/world/PatrolWrecks$Find.class' || need "the Items jar's wrecks have no finds (PR 361)"
has_class "$IJ" 'de/aetherion/items/listener/GrapplingHookListener$Cast.class' || need "the Items jar's grappling hook is the old one (PR 362)"
has_class "$IJ" 'de/aetherion/items/world/ExileRifts.class' || need "the Items jar has no ExileRifts (PR 364)"
has_class "$IJ" 'de/aetherion/items/story/StorySites.class' || need "the Items jar has no StorySites (PR 369)"
names "$IJ" 'de/aetherion/items/world/BorderlandsGround.class' 'Borderlands quiet place: ' || need "the Items jar's quiet place is older than PR 371"
# PR 376, this round: the lamp posts in the jar's story data are the ones the world patch leaves barrier and light for
python3 - "$IJ" "$ST/posts.json" <<'PY' || need "the Items jar's story-sites.json does not hold this round's 131 lamp posts"
import json, sys, zipfile
doc = json.loads(zipfile.ZipFile(sys.argv[1]).read("story-sites.json").decode("utf-8"))
posts = sorted([f[0], f[1], f[2], f[5]] for f in doc["exile"]["fixtures"] if f[3] == "lamps/post" and len(f) > 5)
want = sorted(json.load(open(sys.argv[2])))
sys.exit(0 if posts == want and len(posts) == 131 and len(doc["exile"]["fixtures"]) == 565 else 1)
PY
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/swap.py" || need "swap.py is broken"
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
  [ "$a" = "$EXILE_HOST" ] && TODO[$a]=1          # the world patch is this server's part of the round whatever its jar
done
# the Exile's world: there, not swapped before by this round, the patch's dry run is clean (read only; the server
# may write a chunk while it is read, so it gets three tries)
XD=$(dir_of "$EXILE_HOST"); XW="$XD/$EXILE_WORLD"
if [ -z "$XD" ] || [ ! -d "$XW/region" ]; then
  echo "!! exile: no $EXILE_WORLD/region on $EXILE_HOST"; fail=1
else
  [ -e "$(exile_bk)/swap-backup.json" ] && { echo "!! exile: $(exile_bk) holds a swap backup already (the swap ran before?)"; fail=1; }
  ok=0
  for try in 1 2 3; do
    exile_swap "$XD" > "$ST/world-dry.txt" 2>&1 && grep -q '^dry run: nothing was changed' "$ST/world-dry.txt" && { ok=1; break; }
    sleep 5
  done
  [ "$ok" = 1 ] || { echo "!! exile: swap.py's dry run failed:"; tail -5 "$ST/world-dry.txt" | san; fail=1; }
  free=$(df -Pm "$XW" | awk 'NR==2 {print $4}')
  [ "${free:-0}" -ge 500 ] || { echo "!! exile: only ${free:-?} MB free where the world lies"; fail=1; }
fi
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  [ -n "${PLS[$a]}" ] || { echo "  $a: loads none of this round's plugins - left alone"; continue; }
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "already this round's" ) | $(players "$a")"
done
# what the world patch will do, read only
grep -vE '^dry run' "$ST/world-dry.txt" | san | sed "s/^/  exile world: /"
echo "  exile world now: $(exile_fingerprint "$XD")"
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"
WORLD_RESULT="not reached"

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
  grep -aq "\\[Proof\\] Story props: 52 modelled props in 6 sets" "$B" \
    || echo "!! $a: no '[Proof] Story props: 52 modelled props in 6 sets' line in this start"
  if grep -aq "\\[Proof\\] Story sites:" "$B"; then
    grep -aq "\\[Proof\\] Story sites: Exile 106 lamps in place of lanterns, 565 wall and hanging lamps" "$B" \
      || echo "!! $a: the '[Proof] Story sites' line does not count 565 fixtures (106 lamps, 434 house lamps, 131 street lamps)"
    if [ "$a" = "$EXILE_HOST" ]; then
      grep -a "\\[Proof\\] Story sites:" "$B" | grep -q "Here: Exile yes" \
        || echo "!! $a: the story layer did not find the Exile's world - no lamp, no street lamp, no Faded shows there"
    fi
  else
    echo "  note $a: no '[Proof] Story sites' line yet (it comes five seconds after the start; see the log later)"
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
    cp "$(new_jar "$pl")" "$p/$live.exilerebuild-tmp" && chown --reference="$BK/$a/$live" "$p/$live.exilerebuild-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.exilerebuild-tmp" && mv -f "$p/$live.exilerebuild-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  if [ "$a" = "$EXILE_HOST" ]; then
    echo "=== $a world patch $(date +%T)"
    if exile_swap "$d" --apply > "$ST/world-apply.txt" 2>&1 && grep -q '^APPLIED' "$ST/world-apply.txt" \
        && grep -q '^PROOF exile swap: 2699888 of 2699888 cells in place' "$ST/world-apply.txt"; then
      san < "$ST/world-apply.txt" | sed 's/^/  /'
      echo "  exile world now: $(exile_fingerprint "$d")"
      WORLD_RESULT="OK (2699888 cells in 528 chunks; backup in backups/$NAME/world)"
    else
      echo "!! the world patch did not go in - the old world and the old jar go back, $a starts as it was"
      tail -8 "$ST/world-apply.txt" | san
      WORLD_RESULT="FAILED, rolled back"
      restore_server "$a" "$d"
      s=$(snap "$d")
      start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
      if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the world patch failed; old jar and old world run)"; else RESULT[$a]="DOWN - needs a hand"; fi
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
  [ "$a" = "$EXILE_HOST" ] && WORLD_RESULT="rolled back with $a's jar"
  echo "!! $a did not come up right - its old jar goes back$( [ "$a" = "$EXILE_HOST" ] && echo ', and the old world' )"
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
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "  exile world ($EXILE_HOST): $WORLD_RESULT"
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
