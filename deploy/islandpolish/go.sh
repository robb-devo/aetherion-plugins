#!/bin/bash
# The private island round of 2026-12-01 goes live: AetherionGuilds on mmo-i, nothing else (no pack, no config, no
# other server). Corin's talk is never cut or buried under a card, a Shift+scroll lesson for the Build Tool, faint
# suggested spots for the first production line, the island menu rings what the tour wants, a small model of each
# starter island in its Isle Dock gate, the starter islands without hut, tent, boat, pier and house (the extracted
# templates are still the old bundled ones, so the first start replaces them), quarries 16/min at level 1 and rising,
# the Dock's first stage gives the second quarry's parts, the airship hovers clear of the Dock, thrown Catch Spheres
# come back on the island server, "Workyard" for "Werkhof" in English.
# mmo-i restarts once it has been empty for a minute; with players on it for WAIT_MINUTES nothing is touched. If Guilds
# does not come up right, the old jar and the data folder go back on their own (rollback.sh does it by hand).
# Backups: backups/<this folder's name> (the old jar, plugins/AetherionGuilds as it was at the swap).
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the swap (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
WAIT_MINUTES=10
TPL="$D/plugins/AetherionGuilds/templates"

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

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-swap}"
SUM=""
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = 1 ] || { echo "!! jars.sha256 should name 1 jar"; fail=1; }
  read -r SUM name < "$ST/jars.sha256"
  [ "$name" = "$JAR" ] || { echo "!! jars.sha256 names '$name', not $JAR"; fail=1; }
  if [ -f "$ST/jars/$JAR" ]; then
    [ "$(full "$ST/jars/$JAR")" = "$SUM" ] || { echo "!! jars/$JAR sha256 differs from the PC build"; fail=1; }
  else
    echo "!! jars/$JAR missing"; fail=1
  fi
else
  echo "!! jars.sha256 missing"; fail=1
fi
[ "$(plugname "$ST/jars/$JAR")" = "$PLUGIN" ] || { echo "!! jars/$JAR: plugin.yml name is not $PLUGIN"; fail=1; }
[ "$(plugname "$ST/base/$JAR")" = "$PLUGIN" ] || { echo "!! base/$JAR (the build of main before the merge) missing or not $PLUGIN"; fail=1; }
LIVE=""
if [ -n "$D" ] && [ -d "$D/plugins" ]; then
  n=$(java_all "$D" | grep -c .)
  [ "$n" = 1 ] || { echo "!! $SRV: $n java processes (expected 1)"; fail=1; }
  LIVE_ALL=$(guilds_jars "$D")
  c=$(printf '%s' "$LIVE_ALL" | grep -c .)
  [ "$c" = 1 ] || { echo "!! $SRV: $c $PLUGIN jars (expected 1): $(echo $LIVE_ALL)"; fail=1; }
  LIVE=$(printf '%s\n' "$LIVE_ALL" | head -1)
  [ -d "$D/plugins/AetherionGuilds" ] || { echo "!! $SRV: no plugins/AetherionGuilds data folder"; fail=1; }
else
  echo "!! $SRV: server folder not found"; fail=1
fi
: > "$ST/drift.txt"
if [ -n "$LIVE" ] && [ -f "$ST/base/$JAR" ] && [ -f "$ST/jars/$JAR" ]; then
  python3 "$ST/drift.py" "$D/plugins/$LIVE" "$ST/base/$JAR" "$ST/jars/$JAR" > "$ST/drift.txt" 2>&1
  grep -q '^drift: none' "$ST/drift.txt" \
    || { echo "!! the live Guilds is not the build of main before the merge:"; head -40 "$ST/drift.txt"; fail=1; }
fi
# this round is for mmo-i only: no other backend may load Guilds (mmo-r and mmo-d keep theirs parked)
for a in $NET; do
  [ "$a" = "$SRV" ] && continue
  d=$(readlink -f "$(ae_resolve "$a" 2>/dev/null)" 2>/dev/null)
  [ -n "$d" ] && [ -d "$d/plugins" ] || continue
  o=$(guilds_jars "$d" | tr '\n' ' ')
  [ -n "$o" ] && { echo "!! $a loads $PLUGIN too ($o) - this round is for mmo-i only"; fail=1; }
done
# the starter templates: the extracted copies must be the old bundled ones (then the new jar replaces them)
: > "$ST/starters.txt"
if [ -f "$ST/jars/$JAR" ] && [ -f "$ST/base/$JAR" ]; then
  for id in $STARTERS; do
    l=$(starter_sum "$TPL/$id.schem"); b=$(bundled_sum "$ST/base/$JAR" "$id"); w=$(bundled_sum "$ST/jars/$JAR" "$id")
    [ "$w" = none ] && { echo "!! the new jar has no templates/$id.schem"; fail=1; }
    if [ "$l" = "$w" ]; then s="already the new one"
    elif [ "$l" = "$b" ]; then s="the old bundled one: replaced at the start"
    elif [ "$l" = none ]; then s="not extracted yet: written at the start"
    else s="NOT the old bundled one (re-authored?): kept, the cleaned island would not show"; fi
    echo "$id live ${l:0:8}, new ${w:0:8}: $s" >> "$ST/starters.txt"
  done
fi
[ -e "$BK" ] && { echo "!! $BK exists already (this round ran before?)"; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
echo "   $SRV $LIVE $(short "$D/plugins/$LIVE") -> $(short "$ST/jars/$JAR")"
sed 's/^/   /' "$ST/drift.txt"
sed 's/^/   /' "$ST/starters.txt"
echo "   plugins/AetherionGuilds: $(du -sh "$D/plugins/AetherionGuilds" 2>/dev/null | cut -f1), free for the backup: $(df -h "$OPS" | awk 'NR==2 {print $4}')"
echo "   $SRV: $(players "$SRV")"
[ "$MODE" = --dry ] && { echo "DRY RUN OK $(date +%T) - nothing touched"; exit 0; }
[ -n "$MODE" ] && { echo "!! unknown mode '$MODE' - nothing touched"; exit 2; }

# ------------------------------------------------------------------ the swap
# check <inode> <lines>: the boot since that snap; prints its lines, OK=1 when Guilds came up right
check() {
  local B bad=0 id l w
  B=$(mktemp); boot_log "$D" "$1" "$2" > "$B"
  echo "=== $SRV check $(date +%T)"
  echo "-- $(grep -m1 -E 'Done \(' "$B" | sed 's/^.*INFO\]: //')"
  echo "-- ours enabled: $(grep -oE 'Enabling (Aetherion[A-Za-z]*|AetherMobs|BossEngine) v' "$B" | awk '{print $2}' | sort | tr '\n' ' ')"
  echo "-- enable errors / linkage:"
  grep -E "Error occurred while enabling|Disabling (Aetherion[A-Za-z]*|AetherMobs) v|NoSuchMethodError|NoClassDefFoundError|NoSuchFieldError|AbstractMethodError|IncompatibleClassChangeError|LinkageError|ClassNotFoundException|Could not load" "$B" \
    | sed 's/^.*\]: //' | san | cut -c1-220 | head -12
  echo "-- ERROR/SEVERE lines: $(grep -cE '(ERROR|SEVERE)\]:' "$B")"
  grep -E '(ERROR|SEVERE)\]:' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | sort | uniq -c | sort -rn | head -10
  echo "-- stack lines at de.aetherion.guilds: $(grep -cE 'at de\.aetherion\.guilds\.' "$B")"
  grep -E 'at de\.aetherion\.guilds\.' "$B" | sort | uniq -c | sort -rn | head -8
  echo "-- WARN from AetherionGuilds: $(grep -cE 'WARN\]: \[AetherionGuilds\]' "$B")"
  grep -E 'WARN\]: \[AetherionGuilds\]' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | sort | uniq -c | sort -rn | head -8
  echo "-- the round's lines:"
  grep -E 'island templates|Isle Dock preview|starter gate' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -8
  echo "-- starters now:"
  for id in $STARTERS; do
    l=$(starter_sum "$TPL/$id.schem"); w=$(bundled_sum "$ST/jars/$JAR" "$id")
    if [ "$l" = "$w" ]; then echo "   $id ${l:0:8}: the new one"; else echo "   $id ${l:0:8}: not the new one (${w:0:8})"; fi
  done
  echo "-- Guilds jar $(short "$D/plugins/$LIVE") (built $(short "$ST/jars/$JAR")), $(guilds_jars "$D" | grep -c .) Guilds jar(s), java $(java_all "$D" | tr '\n' ' ')"
  echo "-- mspt: $(rcon "$SRV" mspt | grep -v '^$' | head -4 | tr '\n' ' ')"
  echo "-- players: $(players "$SRV")"
  grep -q 'Done (' "$B" || { echo "!! no Done"; bad=1; }
  grep -q 'Enabling AetherionGuilds v' "$B" || { echo "!! AetherionGuilds did not enable"; bad=1; }
  grep -qE 'Error occurred while enabling AetherionGuilds|Disabling AetherionGuilds v' "$B" && { echo "!! AetherionGuilds failed"; bad=1; }
  grep -qE 'at de\.aetherion\.guilds\.' "$B" && { echo "!! a stack trace in AetherionGuilds"; bad=1; }
  [ "$(full "$D/plugins/$LIVE")" = "$SUM" ] || { echo "!! the Guilds jar on $SRV is not the PC build"; bad=1; }
  rm -f "$B"
  if [ "$bad" = 0 ]; then OK=1; else OK=0; fi
}
# back: the old jar and the data folder from the swap back, one restart
back() {
  local s
  echo "=== $SRV stop $(date +%T) (back to the old jar and data)"
  stop_srv || { echo "!! $SRV did not stop - rollback.sh --data by hand"; RESULT="BROKEN, did not stop for the way back"; return 1; }
  jar_restore || { RESULT="BROKEN, no jar to put back"; return 1; }
  data_restore || echo "!! the data folder was not put back (the old jar is)"
  s=$(snap "$D")
  echo "=== $SRV start $(date +%T)"
  start_srv || echo "!! no $SRV java after the start"
  if wait_boot "$D" $s 300; then RESULT="ROLLED BACK (the old jar runs)"; else RESULT="ROLLED BACK, but no Done within 300 s"; fi
  echo "$SRV java=$(java_of "$D" || echo NONE)"
}
swap() {
  local p="$D/plugins" s r c
  echo "=== $SRV stop $(date +%T) ($1)"
  if ! stop_srv; then
    echo "!! $SRV java still running 90 s after the stop - nothing changed (it may still be saving: look at $SRV)"
    RESULT="NOT CHANGED (did not stop)"; return 1
  fi
  mkdir -p "$BK"
  cp "$ST/jars.sha256" "$ST/drift.txt" "$ST/starters.txt" "$BK/"
  if ! tar -czf "$BK/guilds-data.tgz" -C "$p" AetherionGuilds; then
    echo "!! the backup of plugins/AetherionGuilds failed - nothing changed, starting $SRV as it was"
    rm -f "$BK/guilds-data.tgz"
    start_srv || echo "!! no $SRV java after the start"
    RESULT="NOT CHANGED (data backup failed)"; return 1
  fi
  echo "backup $SRV/$LIVE ($(short "$p/$LIVE")) and plugins/AetherionGuilds ($(du -sh "$BK/guilds-data.tgz" | cut -f1) packed)"
  mv -f "$p/$LIVE" "$BK/$LIVE"
  r=$(bash "$OPS/ae-deploy-jar.sh" "$SRV" "$ST/jars/$JAR" "$LIVE" 2>&1 < /dev/null | grep -E "DEPLOYED|cleared|missing" | nodir | san | tr '\n' ' ')
  if [ "$(full "$p/$LIVE" 2>/dev/null)" != "$SUM" ]; then
    install -o "$(stat -c %U "$BK/$LIVE")" -g "$(stat -c %G "$BK/$LIVE")" -m 664 "$ST/jars/$JAR" "$p/$LIVE"
    rm -f "$p/.paper-remapped/$LIVE"
    r="$r(put in place by hand) "
  fi
  echo "  $r-> now $SRV/$LIVE $(short "$p/$LIVE")"
  if [ "$(full "$p/$LIVE" 2>/dev/null)" != "$SUM" ]; then
    echo "!! the new jar could not be put in place - the old one goes back"
    jar_restore
    start_srv || echo "!! no $SRV java after the start"
    RESULT="NOT CHANGED (the new jar could not be put in place)"; return 1
  fi
  c=$(guilds_jars "$D" | grep -c .)
  [ "$c" = 1 ] || echo "  !! $PLUGIN jars on $SRV now: $c"
  s=$(snap "$D")
  echo "=== $SRV start $(date +%T)"
  start_srv || echo "!! no $SRV java after the start"
  echo "$SRV java=$(java_of "$D" || echo NONE)"
  if wait_boot "$D" $s 300; then echo "$SRV Done $(date +%T)"; else echo "!! $SRV: no Done within 300 s"; fi
  sleep 20
  check $s
  if [ "$OK" = 1 ]; then RESULT=OK; return 0; fi
  echo "!! Guilds did not come up right - the old jar and the data folder go back"
  back
}
RESULT="not run"
if wait_empty "$SRV" "$WAIT_MINUTES"; then
  swap "empty for a minute"
else
  RESULT="NOT CHANGED (players on $SRV for $WAIT_MINUTES minutes: $(players "$SRV"))"
  echo "=== $SRV was not empty for a minute within $WAIT_MINUTES minutes - nothing touched"
fi
echo "RESULT $SRV: $RESULT"
echo "ALL DONE $(date +%T)"
