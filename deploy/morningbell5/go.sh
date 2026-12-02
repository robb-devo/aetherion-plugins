#!/bin/bash
# Morningbell round 5 (2026-12-02) goes live.
#   pack:  the served pack built on the PC from the live one (served.zip): the weapon rack model without flicker.
#          pack.path names the served zip, the proxy's url must serve exactly that file, live.sha1 is the sha1 of
#          the zip the PC built from (no swap over any other: another thread's swap stays). Goes first; the jars do
#          not need it.
#   jars:  AetherionCore (JournalCall with a focus), AetherionItems (recipe book guidance, journal path),
#          AetherionQuests (mark: milestones), AetherMobs (spheres: a miss rolls back onto its stack, a hit is spent;
#          pets) on mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m; AetherionTutorial on mmo-t and mmo-r. The hub keeps
#          its Core (nothing there asks the journal for a focus). Each jar keeps the live file name.
#   world: mmo-t gets the regenerated island (region.tgz: region, datapacks/morningbell, isle.json, decor.json;
#          entities and poi start empty; level.dat, player data and the aetherion-armor data pack stay).
# A backend restarts once it has been empty for a minute; one with players goes last after LAST_WAIT minutes with
# ae-stop's countdown. mmo-t goes first: if the isle does not come up right, nothing else is touched. A backend that
# does not come up right gets its old jars (and world) back on its own and the run stops there (rollback.sh does the
# same by hand). Backups: backups/<this folder's name>.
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
  [ "$(grep -c . "$ST/jars.sha256")" = 5 ] || { echo "!! jars.sha256 should name 5 jars"; fail=1; }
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
# the island world: the archive holds what the isle needs and nothing else
tar tzf "$ST/region.tgz" > "$ST/region.list" 2>/dev/null || { echo "!! region.tgz unreadable"; fail=1; }
for f in region/r.0.0.mca datapacks/morningbell/pack.mcmeta isle.json decor.json; do
  grep -qx "$f" "$ST/region.list" || grep -qx "./$f" "$ST/region.list" || { echo "!! region.tgz has no $f"; fail=1; }
done
ISLE_ONLY='^(\./)?(region(/|$)|datapacks/?$|datapacks/morningbell(/|$)|isle\.json$|decor\.json$)'
grep -vE "$ISLE_ONLY" "$ST/region.list" | grep -q . \
  && { echo "!! region.tgz holds more than the isle: $(grep -vE "$ISLE_ONLY" "$ST/region.list" | head -3 | tr '\n' ' ')"; fail=1; }
NEW_DECOR=$(tar xzOf "$ST/region.tgz" decor.json 2>/dev/null | sha256sum | cut -c1-8)
# the served pack: pack.path must be the file the proxy's url serves, the PC built from it, only the rack changes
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
    [ -d "$W/region" ] && [ -d "$W/datapacks/aetherion-armor" ] && [ -f "$W/isle.json" ] && [ -f "$W/level.dat" ] \
      || { echo "!! mmo-t world folder not as expected"; fail=1; }
    [ "$(sha256sum < "$W/decor.json" 2>/dev/null | cut -c1-8)" = "$NEW_DECOR" ] || TODO[$a]=1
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
echo "  new island: $(grep -c '^\(\./\)\?region/r\.' "$ST/region.list") region files, decor.json $NEW_DECOR"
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
      t="$PACK.morningbell5-tmp"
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
    cp "$(new_jar "$pl")" "$p/$live.morningbell5-tmp" && chown --reference="$BK/$a/$live" "$p/$live.morningbell5-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.morningbell5-tmp" && mv -f "$p/$live.morningbell5-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  if [ "$a" = mmot ]; then
    W="$d/morningbell"
    if [ "$(sha256sum < "$W/decor.json" 2>/dev/null | cut -c1-8)" = "$NEW_DECOR" ]; then
      echo "  world: this round's island is in place already"
    else
      [ -e "$BK/$a/morningbell" ] || cp -a "$W" "$BK/$a/morningbell" || { echo "!! no backup of the island world - world not swapped"; }
      if [ -d "$BK/$a/morningbell/region" ]; then
        rm -rf "$W/region" "$W/entities" "$W/poi" "$W/datapacks/morningbell" "$W/isle.json" "$W/decor.json"
        tar xzf "$ST/region.tgz" -C "$W" && chown -R --reference="$W/level.dat" "$W/region" "$W/datapacks/morningbell" "$W/isle.json" "$W/decor.json"
        echo "  world: $(ls "$W/region" | wc -l) region files, data packs: $(ls "$W/datapacks" | tr '\n' ' '), decor.json $(sha256sum < "$W/decor.json" | cut -c1-8)"
      fi
    fi
  fi
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  if [ "$BOOT_OK" = 1 ]; then RESULT[$a]=OK; echo "$a OK $(date +%T)"; return 0; fi
  echo "!! $a did not come up right - its old jars$( [ "$a" = mmot ] && echo " and world") go back"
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

echo "=== summary $(date +%T)"
echo "  pack: $PACK_RESULT"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
