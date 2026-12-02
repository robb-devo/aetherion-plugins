#!/bin/bash
# No rising lanterns in the hub sky (2026-12-02 evening, PR #240) goes live: AetherionPit on the hub, the lanterns
# out of the sky's rotation (Robb: with the ship and the dragon at once far too much). Nothing else changes: no
# config, no data pack, no resource pack, no proxy.
# The hub restarts once it has been empty for a minute (players still there after HUB_WAIT_MINUTES: ae-stop's
# countdown). If it does not come up right, its old jar goes back on its own (rollback.sh does the same by hand).
# The old jar: backups/<this folder's name>/hub.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the hub (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
HUB_WAIT_MINUTES=5
# the AetherionPit that runs on the hub since 2026-12-02 12:59 CET (arrows round; sha256, first 8): no other is replaced
PIT_WAS=02032320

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
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-hub}"
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = 1 ] || { echo "!! jars.sha256 should name 1 jar"; fail=1; }
  while read -r sum name; do
    j="$ST/jars/$name"
    [ -f "$j" ] || { echo "!! $name missing"; fail=1; continue; }
    [ "$(sha256sum < "$j" | cut -c1-64)" = "$sum" ] || { echo "!! $name sha256 differs from the PC build"; fail=1; }
  done < "$ST/jars.sha256"
else
  echo "!! jars.sha256 missing"; fail=1
fi
[ "$(plugname "$ST/jars/$PIT_JAR")" = AetherionPit ] || { echo "!! $PIT_JAR: plugin.yml name is not AetherionPit"; fail=1; }
PIT_LIVE=""
if [ -n "$HUB" ] && [ -d "$HUB/plugins" ]; then
  n=$(java_all "$HUB" | grep -c .)
  [ "$n" = 1 ] || { echo "!! hub: $n java processes (expected 1)"; fail=1; }
  c=0; for j in "$HUB/plugins"/*.jar; do [ "$(plugname "$j")" = AetherionPit ] && { c=$((c + 1)); PIT_LIVE=$(basename "$j"); }; done
  [ "$c" = 1 ] || { echo "!! hub: $c AetherionPit jars (expected 1)"; fail=1; }
  if [ "$c" = 1 ]; then
    was=$(short "$HUB/plugins/$PIT_LIVE")
    [ "$was" = "$PIT_WAS" ] || { echo "!! hub: AetherionPit $was runs, not $PIT_WAS (the arrows round's build) - changed since? nothing replaced"; fail=1; }
  fi
else
  echo "!! hub: server folder not found"; fail=1
fi
[ -e "$BK/hub" ] && { echo "!! $BK/hub exists already (go.sh ran before?)"; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
echo "   hub $PIT_LIVE $(short "$HUB/plugins/$PIT_LIVE") -> $(short "$ST/jars/$PIT_JAR")"
echo "   hub: $(players hub)"
[ "$MODE" = --dry ] && { echo "DRY RUN OK $(date +%T) - nothing touched"; exit 0; }
[ -z "$MODE" ] || { echo "!! unknown mode $MODE - nothing touched"; exit 2; }
mkdir -p "$BK/hub"
cp "$ST/jars.sha256" "$BK/"

# hub_check <inode> <lines>: the boot since that snap; prints its lines, HUB_OK=1 when nothing of ours broke
hub_check() {
  local B bad=0 dl
  B=$(mktemp); boot_log "$HUB" "$1" "$2" > "$B"
  echo "=== hub check $(date +%T)"
  echo "-- $(grep -m1 -E 'Done \(' "$B" | sed 's/^.*INFO\]: //')"
  echo "-- enabled: $(grep -oE 'Enabling [A-Za-z]+ v' "$B" | awk '{print $2}' | grep -E '^(Aetherion[A-Za-z]*|BossEngine|TAB|PlaceholderAPI)$' | sort | tr '\n' ' ')"
  echo "-- enable errors / linkage:"
  grep -E "Error occurred while enabling|Disabling (Aetherion[A-Za-z]*|TAB|PlaceholderAPI) v|NoSuchMethodError|NoClassDefFoundError|NoSuchFieldError|AbstractMethodError|IncompatibleClassChangeError|LinkageError|ClassNotFoundException|Could not load" "$B" \
    | sed 's/^.*\]: //' | san | cut -c1-220 | head -12
  echo "-- ERROR/SEVERE lines: $(grep -cE '(ERROR|SEVERE)\]:' "$B")"
  grep -E '(ERROR|SEVERE)\]:' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | sort | uniq -c | sort -rn | head -10
  echo "-- stack lines at de.aetherion.pit: $(grep -cE 'at de\.aetherion\.pit\.' "$B")"
  grep -E 'at de\.aetherion\.pit\.' "$B" | sort | uniq -c | sort -rn | head -8
  echo "-- WARN from AetherionPit: $(grep -cE 'WARN\]: \[AetherionPit\]' "$B")"
  grep -E 'WARN\]: \[AetherionPit\]' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -8
  dl=$(rcon hub 'datapack list enabled' | head -3 | tr '\n' ' ' | cut -c1-400)
  echo "-- datapack list enabled: $dl"
  echo "-- Pit jar $(short "$HUB/plugins/$PIT_LIVE") (built $(short "$ST/jars/$PIT_JAR")), java $(java_all "$HUB" | tr '\n' ' ')"
  echo "-- mspt: $(rcon hub mspt | grep -v '^$' | head -4 | tr '\n' ' ')"
  echo "-- pit event check: $(rcon hub 'pit event check' | head -3 | tr '\n' ' ' | cut -c1-700)"
  echo "-- players: $(players hub)"
  grep -q 'Done (' "$B" || { echo "!! no Done"; bad=1; }
  grep -q 'Enabling AetherionPit v' "$B" || { echo "!! AetherionPit did not enable"; bad=1; }
  grep -qE 'Error occurred while enabling AetherionPit|Disabling AetherionPit v' "$B" && { echo "!! AetherionPit failed"; bad=1; }
  grep -qE 'at de\.aetherion\.pit\.' "$B" && { echo "!! a stack trace in AetherionPit"; bad=1; }
  [ "$(short "$HUB/plugins/$PIT_LIVE")" = "$(short "$ST/jars/$PIT_JAR")" ] || { echo "!! the hub's Pit jar is not the new build"; bad=1; }
  case "$dl" in *"${MUSIC_DP%.zip}"*) MUSIC_ON=1 ;; *) MUSIC_ON=0; echo "!! the hub music data pack is not enabled (no music on the hub) - not this jar's doing, kept" ;; esac
  rm -f "$B"
  if [ "$bad" = 0 ]; then HUB_OK=1; else HUB_OK=0; fi
}
hub_back() {
  local s
  echo "=== hub stop $(date +%T) (back to the old jar)"
  stop_hub || { echo "!! the hub did not stop - rollback.sh by hand"; HUB_RESULT="BROKEN, did not stop for the way back"; return 1; }
  hub_restore || { HUB_RESULT="BROKEN, nothing to put back"; return 1; }
  s=$(snap "$HUB")
  echo "=== hub start $(date +%T)"
  start_server hub "$HUB" || echo "!! no hub java after the start"
  if wait_boot "$HUB" $s 180; then HUB_RESULT="ROLLED BACK (the old jar runs)"; else HUB_RESULT="ROLLED BACK, but no Done within 180 s"; fi
  echo "hub java=$(java_of "$HUB" || echo NONE)"
}
hub_go() {
  local p="$HUB/plugins" s r c j
  echo "=== hub stop $(date +%T) ($1)"
  stop_hub || { echo "!! hub java still running after the stop - nothing changed on the hub"; HUB_RESULT="NOT CHANGED (did not stop)"; return 1; }
  echo "backup hub/$PIT_LIVE ($(short "$p/$PIT_LIVE"))"
  mv -f "$p/$PIT_LIVE" "$BK/hub/$PIT_LIVE"
  r=$(bash "$OPS/ae-deploy-jar.sh" hub "$ST/jars/$PIT_JAR" "$PIT_LIVE" 2>&1 < /dev/null | grep -E "DEPLOYED|cleared|missing" | nodir | san | tr '\n' ' ')
  echo "  $r-> now hub/$PIT_LIVE $(short "$p/$PIT_LIVE")"
  c=0; for j in "$p"/*.jar; do [ "$(plugname "$j")" = AetherionPit ] && c=$((c + 1)); done
  [ "$c" = 1 ] || echo "  !! AetherionPit jars on the hub now: $c"
  s=$(snap "$HUB")
  echo "=== hub start $(date +%T)"
  start_server hub "$HUB" || echo "!! no hub java after the start"
  echo "hub java=$(java_of "$HUB" || echo NONE)"
  if wait_boot "$HUB" $s 180; then echo "hub Done $(date +%T)"; else echo "!! hub: no Done within 180 s"; fi
  sleep 20
  hub_check $s
  if [ "$HUB_OK" = 1 ]; then HUB_RESULT=OK; return 0; fi
  echo "!! the hub did not come up right - its old jar goes back"
  hub_back
}
HUB_RESULT="not run"
MUSIC_ON=0
if wait_empty hub "$HUB_WAIT_MINUTES"; then why="empty for a minute"; else why="players online ($(players hub)): ae-stop's countdown"; fi
hub_go "$why"
echo "RESULT hub: $HUB_RESULT (music data pack $( [ "$MUSIC_ON" = 1 ] && echo enabled || echo 'NOT enabled'))"
echo "ALL DONE $(date +%T)"
