#!/bin/bash
# The summit bell and the notes under the compass (2026-12-02) go live.
#   pack:  the served pack built on the PC from the live one (served.zip): the bell's frame and the bell as world
#          props (turtle_scute 8445, 8446). pack.path names the served zip, the proxy's url must serve exactly that
#          file, live.sha1 is the sha1 of the zip the PC built from (no swap over any other: another thread's swap
#          stays). Goes first; the jars do not need it (without it the two props show as a plain scute).
#   jars:  AetherionCore (HudNotes), AetherionItems (the notes drawn under the compass), AetherionQuests (small
#          cards become notes) on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m; AetherionTutorial (the summit bell) on
#          mmo-t and mmo-r. The hub keeps its jars. Each jar keeps the live file name.
#   world: no swap. mmo-t's morningbell/decor.json gets the frame appended (decor_patch.py, while it is down; every
#          other prop stays as it is, hand edits included), and after its boot check the old vanilla bell and its
#          frame on the summit go cell by cell (cells.txt, rcon, each cell only while it is still as round 5 left it;
#          a cell someone changed by hand is reported and left).
# A backend restarts once it has been empty for a minute; one with players goes last after LAST_WAIT minutes with
# ae-stop's countdown. mmo-t goes first: if the isle does not come up right, nothing else is touched. A backend that
# does not come up right gets its old jars (and decor.json) back on its own and the run stops there (rollback.sh does
# the same by hand). Backups: backups/<this folder's name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
FIRST_WAIT_MINUTES=2
LAST_WAIT_MINUTES=8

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
in_list() { local x; for x in $2; do [ "$x" = "$1" ] && return 0; done; return 1; }

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || { echo "!! bundle files damaged (SHA256SUMS)"; fail=1; }
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = 4 ] || { echo "!! jars.sha256 should name 4 jars"; fail=1; }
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
# the summit: the frame's decor entry and the cells
python3 -c 'import json,sys; f=json.load(open(sys.argv[1])); assert f["cmd"] == 8445 and f["item"].endswith("turtle_scute")' \
  "$ST/frame.json" 2>/dev/null || { echo "!! frame.json is not the bell frame"; fail=1; }
[ "$(grep -v '^#' "$ST/cells.txt" | grep -c .)" = 28 ] || { echo "!! cells.txt should name 28 cells"; fail=1; }
# the served pack: pack.path must be the file the proxy's url serves, the PC built from it, only the bell's props change
PACK=$(pack_file); U=$(pack_url); PACK_TODO=1
if [ -z "$PACK" ] || [ ! -f "$PACK" ]; then
  echo "!! pack: pack.path is missing or names no file"; fail=1
elif [ -z "$U" ]; then
  echo "!! pack: no url in the proxy's pack.properties"; fail=1
else
  us=$(url_sha1 "$U"); fs=$(sha1_of "$PACK"); ls=$(live_sha1); ns=$(sha1_of "$ST/served.zip" 2>/dev/null)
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
# every backend: running, each plugin of the round exactly once, live = the build before this round (or this one)
declare -A LIVE TODO
for a in $ORDER; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { echo "!! $a server dir not resolved"; fail=1; continue; }
  n=$(java_all "$d" | grep -c .)
  [ "$n" = 1 ] || { echo "!! $a: $n java processes (expected 1)"; fail=1; }
  TODO[$a]=0
  for pl in $(plugins_of "$a"); do
    js=$(jars_named "$d" "$pl")
    c=$(printf '%s' "$js" | grep -c .)
    [ "$c" = 1 ] || { echo "!! $a has $c $pl jars ($(echo $js))"; fail=1; continue; }
    LIVE[$a.$pl]=$js
    now=$(short "$d/plugins/$js")
    if [ "$now" = "${NEW[$pl]:-}" ]; then
      :
    elif in_list "$now" "$(before_of "$pl")"; then
      TODO[$a]=1
    else
      echo "!! $a $pl is $now, expected $(before_of "$pl") (live differs from main before this round)"; fail=1
    fi
  done
  if [ "$a" = mmot ]; then
    W="$d/morningbell"
    [ -d "$W/region" ] && [ -f "$W/isle.json" ] && [ -f "$W/level.dat" ] && [ -f "$W/decor.json" ] \
      || { echo "!! mmo-t world folder not as expected"; fail=1; }
    DECOR_OLD=$(sha256sum < "$W/decor.json" 2>/dev/null | cut -c1-8)
    DECOR_IN=$(python3 "$ST/decor_patch.py" check "$W/decor.json" "$ST/frame.json"); dc=$?
    case $dc in
      0) DECOR_TODO=0 ;;
      3) DECOR_TODO=1; TODO[$a]=1
         if python3 -c 'import json,sys; r=json.load(open(sys.argv[1])); p=r["props"] if isinstance(r,dict) else r
sys.exit(1 if any(x.get("cmd")==8445 and str(x.get("item","")).endswith("turtle_scute") for x in p) else 0)' "$W/decor.json"
         then :; else echo "!! mmo-t decor.json has another bell frame (cmd 8445) - left alone"; fail=1; fi ;;
      *) echo "!! mmo-t decor.json unreadable: $DECOR_IN"; fail=1 ;;
    esac
    [ "$DECOR_OLD" = 5f2b4b02 ] && DECOR_NOTE="round 5's" || DECOR_NOTE="changed since round 5 (kept as it is)"
    [ "${DECOR_TODO:-1}" = 0 ] && DECOR_NOTE="the frame is in already"
    DECOR_NOTE="decor.json $DECOR_OLD, $DECOR_NOTE; $DECOR_IN"
    CELLS_PROBE=$(cells_probe "$d")
  fi
done
# no other backend loads the Tutorial
for a in hub mmoi mmod mmoc mmom; do
  d=$(dir_of "$a"); [ -n "$d" ] && [ -d "$d/plugins" ] || continue
  t=$(jars_named "$d" AetherionTutorial | tr '\n' ' ')
  [ -n "$t" ] && { echo "!! $a loads AetherionTutorial too ($t)"; fail=1; }
done
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
echo "  mmo-t: ${DECOR_NOTE:-?}"
echo "  summit: ${CELLS_PROBE:-?}"
[ "$PACK_TODO" = 1 ] && sed 's/^/  /' "$ST/pack-check.txt"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in $(plugins_of "$a"); do line="$line $pl=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "already this round's" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"

# ------------------------------------------------------------------ 1. the pack
PACK_RESULT="already this round's"
if [ "$PACK_TODO" = 1 ]; then
  echo "=== pack swap $(date +%T)"
  if [ "$(sha1_of "$PACK")" != "$(live_sha1)" ]; then
    echo "!! the served zip changed since the PC built from it (another swap?) - not swapped"
    PACK_RESULT="NOT SWAPPED (the served zip changed since the build)"
  else
    mkdir -p "$BK/pack"
    PACK_OLD=$(sha1_of "$PACK")
    if cp -p "$PACK" "$BK/pack/"; then
      t="$PACK.summitbell-tmp"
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

# ------------------------------------------------------------------ 2. the backends, mmo-t first
declare -A RESULT
deploy_one() { # deploy_one <alias> <why>
  local a=$1 why=$2 d p pl live W s
  d=$(dir_of "$a"); p="$d/plugins"
  echo "=== $a stop $(date +%T) ($why)"
  stop_server "$a" "$d" || { echo "!! $a java still running after the stop - nothing swapped"; RESULT[$a]="NOT SWAPPED (did not stop)"; return 1; }
  mkdir -p "$BK/$a"
  for pl in $(plugins_of "$a"); do
    live=${LIVE[$a.$pl]}
    if [ "$(short "$p/$live")" = "${NEW[$pl]}" ]; then echo "  $pl already ${NEW[$pl]}"; continue; fi
    [ -e "$BK/$a/$live" ] || cp -p "$p/$live" "$BK/$a/$live"
    cp "$(new_jar "$pl")" "$p/$live.summitbell-tmp" && chown --reference="$BK/$a/$live" "$p/$live.summitbell-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.summitbell-tmp" && mv -f "$p/$live.summitbell-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  if [ "$a" = mmot ]; then
    W="$d/morningbell"
    if python3 "$ST/decor_patch.py" check "$W/decor.json" "$ST/frame.json" > /dev/null; then
      echo "  decor.json: the frame is in already"
    else
      # a copy of the file as it is now (a second run whose old copy differs keeps both), then the frame goes in
      b="$BK/$a/decor.json"
      [ -e "$b" ] && ! cmp -s "$b" "$W/decor.json" && b="$BK/$a/decor.json.$(date +%H%M%S)"
      [ -e "$b" ] || cp -p "$W/decor.json" "$b"
      out="no backup"
      if cmp -s "$b" "$W/decor.json" && out=$(python3 "$ST/decor_patch.py" add "$W/decor.json" "$ST/frame.json" 2>&1) \
          && python3 "$ST/decor_patch.py" check "$W/decor.json" "$ST/frame.json" > /dev/null; then
        echo "  $out (copy before: backups/$NAME/$a/$(basename "$b"))"
      else
        echo "!! decor.json: $(echo "$out" | tail -1) - the frame is not in, the old jars go back (not started new)"
        restore_server "$a" "$d"
        s=$(snap "$d")
        start_server "$a" "$d" || echo "!! no java for $a after the start"
        if wait_boot "$d" $s 240; then RESULT[$a]="NOT SWAPPED (decor.json; the old jars run)"; else RESULT[$a]="DOWN - needs a hand"; fi
        return 1
      fi
    fi
  fi
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  if [ "$BOOT_OK" = 1 ]; then
    RESULT[$a]=OK
    if [ "$a" = mmot ]; then
      echo "=== mmo-t summit $(date +%T): the old bell and its frame go"
      out=$(cells "$d" forward); echo "$out"
      RESULT[$a]="OK, summit: $(echo "$out" | tail -1)"
    fi
    echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jars go back$( [ "$a" = mmot ] && echo ", the frame leaves decor.json")"
  stop_server "$a" "$d" || echo "!! $a java still running"
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jars run)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}

LATER=""
stopped=0
for a in $ORDER; do
  [ "$stopped" = 1 ] && { RESULT[$a]="not touched (the run stopped earlier)"; continue; }
  if [ "${TODO[$a]}" != 1 ]; then RESULT[$a]="already this round's"; echo "=== $a: already this round's"; continue; fi
  if wait_empty "$a" "$FIRST_WAIT_MINUTES"; then
    deploy_one "$a" "empty for a minute" || stopped=1
  elif [ "$a" = mmot ]; then
    echo "=== mmo-t has players ($(players mmot)) - waiting up to $LAST_WAIT_MINUTES min more (the isle goes first)"
    if wait_empty mmot "$LAST_WAIT_MINUTES"; then deploy_one mmot "empty for a minute" || stopped=1
    else echo "!! mmo-t never emptied - no backend touched"; RESULT[mmot]="NOT SWAPPED (players stayed)"; stopped=1; fi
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

# mmo-t ran this round's jars and decor already, but the summit still has cells of the old bell: only those
if [ "${RESULT[mmot]:-}" = "already this round's" ] && echo "${CELLS_PROBE:-}" | grep -qE 'to set=[1-9]'; then
  echo "=== mmo-t summit $(date +%T): the old bell and its frame go (the jars were in already)"
  out=$(cells "$(dir_of mmot)" forward); echo "$out"
  RESULT[mmot]="already this round's, summit: $(echo "$out" | tail -1)"
fi

echo "=== summary $(date +%T)"
echo "  pack: $PACK_RESULT"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
