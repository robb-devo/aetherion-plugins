#!/bin/bash
# The hub polish round of 2026-12-01 (main 951741b0, PR #219) goes live.
#   hub:   AetherionPit (smoother dragon and ship, the dragon greets newcomers through the moon gate, the welcome
#          after the resource pack and the language, arrows on the ground and a bar to the moon gate,
#          %aetherion_tab_sort%), the hub's config (patch_hub_config.py: TAB sorted like the game servers with the
#          badges in the list; Core's network.language-picker off, Pit asks once the pack is in) and the hub music
#          data pack (hub_music.zip into <world>/datapacks: Hall of Realms is the music of the hub's biomes).
#   pack:  the served pack built on the PC from the live one (served.zip: the music file and its event); swapped only
#          when the hub came up right. pack.path names the served zip; the proxy's url must serve exactly that file.
#          live.sha1 is the sha1 of the zip the PC built from: no swap over any other (another thread's swap stays).
#   proxy: AetherionProxy (tells the backend a player stands on how far their resource pack is: aetherion:pack).
# The hub restarts once it has been empty for a minute (players still there after HUB_WAIT minutes: ae-stop's
# countdown). The proxy restarts only when the whole network has been empty for a minute; otherwise its jar stays
# and the hub welcomes after the first step instead, as before. Whatever does not come up right goes back on its own
# (rollback.sh does the same by hand). Old jars, config files and pack: backups/<this folder's name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            hub, pack, then proxy (stage.sh starts it in the background, go.log)
#   bash go.sh --proxy    the proxy only (a later try when the network was not empty)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
HUB_WAIT_MINUTES=5
NET_WAIT_MINUTES=5
DO_HUB=1
[ "$MODE" = --proxy ] && DO_HUB=0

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
# net_count: the players on every backend that runs (one that is down holds nobody); x when one does not answer
net_count() {
  local a d n sum=0
  for a in $NET; do
    d=$(readlink -f "$(ae_resolve "$a" 2>/dev/null)" 2>/dev/null)
    [ -n "$d" ] && java_of "$d" >/dev/null || continue
    n=$(count "$a")
    [ -n "$n" ] || { echo x; return; }
    sum=$((sum + n))
  done
  echo "$sum"
}
wait_net_empty() {
  local empty=0 i n
  for i in $(seq 1 $(($1 * 3))); do
    n=$(net_count)
    if [ "$n" = 0 ]; then empty=$((empty + 1)); else empty=0; fi
    [ "$empty" -ge 3 ] && return 0
    sleep 20
  done
  return 1
}

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-hub+pack+proxy}"
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = 2 ] || { echo "!! jars.sha256 should name 2 jars"; fail=1; }
  while read -r sum name; do
    j="$ST/jars/$name"
    [ -f "$j" ] || { echo "!! $name missing"; fail=1; continue; }
    [ "$(sha256sum < "$j" | cut -c1-64)" = "$sum" ] || { echo "!! $name sha256 differs from the PC build"; fail=1; }
  done < "$ST/jars.sha256"
else
  echo "!! jars.sha256 missing"; fail=1
fi
[ "$(plugname "$ST/jars/$PIT_JAR")" = AetherionPit ] || { echo "!! $PIT_JAR: plugin.yml name is not AetherionPit"; fail=1; }
[ "$(velocity_id "$ST/jars/$PX_JAR")" = aetherion-proxy ] || { echo "!! $PX_JAR: velocity id is not aetherion-proxy"; fail=1; }
PIT_LIVE=""
PACK=""
if [ "$DO_HUB" = 1 ]; then
  if [ -n "$HUB" ] && [ -d "$HUB/plugins" ]; then
    n=$(java_all "$HUB" | grep -c .)
    [ "$n" = 1 ] || { echo "!! hub: $n java processes (expected 1)"; fail=1; }
    c=0; for j in "$HUB/plugins"/*.jar; do [ "$(plugname "$j")" = AetherionPit ] && { c=$((c + 1)); PIT_LIVE=$(basename "$j"); }; done
    [ "$c" = 1 ] || { echo "!! hub: $c AetherionPit jars (expected 1)"; fail=1; }
    python3 "$ST/patch_hub_config.py" "$HUB/plugins" --check > "$ST/cfg-check.txt" 2>&1 \
      || { echo "!! hub config:"; cat "$ST/cfg-check.txt"; fail=1; }
    # the hub music data pack: a clean build, and the world has none of ours yet
    python3 "$ST/hub_music_datapack.py" --check "$ST/hub_music.zip" > "$ST/dp-check.txt" 2>&1 \
      || { echo "!! hub music data pack:"; cat "$ST/dp-check.txt"; fail=1; }
    [ -f "$HUB/$(hub_level)/level.dat" ] || { echo "!! hub: no level.dat in the world folder '$(hub_level)'"; fail=1; }
    [ -e "$(hub_dp)/$MUSIC_DP" ] && { echo "!! hub: $MUSIC_DP is in the world's datapacks already"; fail=1; }
  else
    echo "!! hub: server folder not found"; fail=1
  fi
  [ -e "$BK/hub" ] && { echo "!! $BK/hub exists already (the hub part ran before?)"; fail=1; }
  # the served pack: pack.path must be the file the proxy's url serves, and the new zip only adds to it
  PACK=$(pack_file)
  U=$(pack_url)
  if [ -z "$PACK" ] || [ ! -f "$PACK" ]; then
    echo "!! pack: pack.path is missing or names no file"; fail=1
  elif [ -z "$U" ]; then
    echo "!! pack: no url in the proxy's pack.properties"; fail=1
  else
    us=$(url_sha1 "$U"); fs=$(sha1_of "$PACK"); ls=$(live_sha1)
    [ "$us" = "$fs" ] || { echo "!! pack: the url serves ${us:0:8}, pack.path holds ${fs:0:8} - not the served file"; fail=1; }
    if [ "${#ls}" != 40 ]; then
      echo "!! pack: live.sha1 (the served zip the PC built from) is missing"; fail=1
    elif [ "$ls" != "$fs" ]; then
      echo "!! pack: the served zip is ${fs:0:8}, the PC built from ${ls:0:8} - swapped since? build again"; fail=1
    fi
    python3 "$ST/pack_check.py" "$PACK" "$ST/served.zip" > "$ST/pack-check.txt" 2>&1 \
      || { echo "!! served pack:"; cat "$ST/pack-check.txt"; fail=1; }
  fi
  [ -e "$BK/pack" ] && { echo "!! $BK/pack exists already (the pack part ran before?)"; fail=1; }
fi
PX_LIVE=""
if [ -n "$PX" ] && [ -d "$PX/plugins" ]; then
  n=$(java_all "$PX" | grep -c .)
  [ "$n" -ge 1 ] || { echo "!! proxy is not running"; fail=1; }
  [ "$n" -le 1 ] || echo "note: $n proxy java processes run (the restart stops them all and starts one)"
  c=0; for j in "$PX/plugins"/*.jar; do [ "$(velocity_id "$j")" = aetherion-proxy ] && { c=$((c + 1)); PX_LIVE=$(basename "$j"); }; done
  [ "$c" = 1 ] || { echo "!! proxy: $c aetherion-proxy jars (expected 1)"; fail=1; }
else
  echo "!! proxy: server folder not found"; fail=1
fi
[ -e "$BK/proxy" ] && { echo "!! $BK/proxy exists already (the proxy part ran before?)"; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
if [ "$DO_HUB" = 1 ]; then
  echo "   hub   $PIT_LIVE $(short "$HUB/plugins/$PIT_LIVE") -> $(short "$ST/jars/$PIT_JAR")"
  sed 's/^/   /' "$ST/cfg-check.txt"
  sed 's/^/   /' "$ST/dp-check.txt"
  others=$(cd "$(hub_dp)" 2>/dev/null && ls -1 2>/dev/null | tr '\n' ' ')
  echo "   hub world '$(hub_level)', its data packs now: ${others:-none}"
  sed 's/^/   /' "$ST/pack-check.txt"
fi
echo "   proxy $PX_LIVE $(short "$PX/plugins/$PX_LIVE") -> $(short "$ST/jars/$PX_JAR")"
for a in $NET; do
  d=$(readlink -f "$(ae_resolve "$a" 2>/dev/null)" 2>/dev/null)
  if [ -n "$d" ] && java_of "$d" >/dev/null; then echo "   $a: $(players "$a")"; else echo "   $a: not running"; fi
done
[ "$MODE" = --dry ] && { echo "DRY RUN OK $(date +%T) - nothing touched"; exit 0; }
mkdir -p "$BK"
cp "$ST/jars.sha256" "$BK/"

# ------------------------------------------------------------------ 1. the hub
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
  echo "-- the round's lines:"
  grep -E 'Way to the moon gate|Arrival: |Greeter: |PlaceholderAPI: %aetherion|Hub badges failed' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -8
  echo "-- TAB:"
  grep -E '\[TAB\]' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -8
  if grep -q 'Network language: asked once' "$B"; then echo "-- Core still asks the language by itself (language-picker not off?)"; else echo "-- Core leaves the language question to Pit"; fi
  echo "-- data packs in the boot log:"
  grep -iE 'data ?pack|worldgen/biome|(failed|errors?) .*registr|registr(y|ies) .*(error|fail)' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-220 | head -8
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
  grep -q 'Way to the moon gate: [0-9]' "$B" || echo "!! no way to the moon gate (newcomers get no arrows) - kept, look at guide-path"
  grep -q 'Arrival: the resource pack first' "$B" || echo "!! the arrival does not hear the proxy (it waits for the first step) - kept"
  case "$dl" in *aetherion_hub_music*) MUSIC_ON=1 ;; *) MUSIC_ON=0; echo "!! the hub music data pack is not enabled (no music on the hub) - kept" ;; esac
  rm -f "$B"
  if [ "$bad" = 0 ]; then HUB_OK=1; else HUB_OK=0; fi
}
hub_back() {
  local s
  echo "=== hub stop $(date +%T) (back to the old jar)"
  stop_hub || { echo "!! the hub did not stop - rollback.sh --hub by hand"; HUB_RESULT="BROKEN, did not stop for the way back"; return 1; }
  hub_restore || { HUB_RESULT="BROKEN, nothing to put back"; return 1; }
  MUSIC_ON=0
  s=$(snap "$HUB")
  echo "=== hub start $(date +%T)"
  start_server hub "$HUB" || echo "!! no hub java after the start"
  if wait_boot "$HUB" $s 180; then HUB_RESULT="ROLLED BACK (the old jar runs)"; else HUB_RESULT="ROLLED BACK, but no Done within 180 s"; fi
  echo "hub java=$(java_of "$HUB" || echo NONE)"
}
hub_go() {
  local p="$HUB/plugins" s r c j w dp
  echo "=== hub stop $(date +%T) ($1)"
  stop_hub || { echo "!! hub java still running after the stop - nothing changed on the hub"; HUB_RESULT="NOT CHANGED (did not stop)"; return 1; }
  cp -p "$p/TAB/config.yml" "$p/TAB/groups.yml" "$BK/hub/TAB/"
  cp -p "$p/AetherionCore/config.yml" "$BK/hub/AetherionCore-config.yml"
  echo "backup hub/$PIT_LIVE ($(short "$p/$PIT_LIVE")), TAB config.yml and groups.yml, AetherionCore config.yml"
  mv -f "$p/$PIT_LIVE" "$BK/hub/$PIT_LIVE"
  r=$(bash "$OPS/ae-deploy-jar.sh" hub "$ST/jars/$PIT_JAR" "$PIT_LIVE" 2>&1 < /dev/null | grep -E "DEPLOYED|cleared|missing" | nodir | san | tr '\n' ' ')
  echo "  $r-> now hub/$PIT_LIVE $(short "$p/$PIT_LIVE")"
  c=0; for j in "$p"/*.jar; do [ "$(plugname "$j")" = AetherionPit ] && c=$((c + 1)); done
  [ "$c" = 1 ] || echo "  !! AetherionPit jars on the hub now: $c"
  python3 "$ST/patch_hub_config.py" "$p" --apply 2>&1 | sed 's/^/  /'
  # the music data pack, owned like the world folder (the server's user reads it)
  w="$HUB/$(hub_level)"; dp=$(hub_dp)
  [ -d "$dp" ] || install -d -o "$(stat -c %U "$w")" -g "$(stat -c %G "$w")" -m 755 "$dp"
  install -o "$(stat -c %U "$w")" -g "$(stat -c %G "$w")" -m 644 "$ST/hub_music.zip" "$dp/$MUSIC_DP" \
    && echo "  hub music data pack in place ($(short "$dp/$MUSIC_DP"))" || echo "  !! the hub music data pack could not be placed"
  s=$(snap "$HUB")
  echo "=== hub start $(date +%T)"
  start_server hub "$HUB" || echo "!! no hub java after the start"
  echo "hub java=$(java_of "$HUB" || echo NONE)"
  if wait_boot "$HUB" $s 180; then echo "hub Done $(date +%T)"; else echo "!! hub: no Done within 180 s"; fi
  sleep 20
  hub_check $s
  if [ "$HUB_OK" = 1 ]; then HUB_RESULT=OK; return 0; fi
  echo "!! the hub did not come up right - its old jar, config files and no music data pack go back"
  hub_back
}
HUB_RESULT="not part of this run"
MUSIC_ON=0
if [ "$DO_HUB" = 1 ]; then
  mkdir -p "$BK/hub/TAB"
  if wait_empty hub "$HUB_WAIT_MINUTES"; then why="empty for a minute"; else why="players online ($(players hub)): ae-stop's countdown"; fi
  hub_go "$why"
fi

# ------------------------------------------------------------------ 2. the served pack, only after a good hub
# pack_go: the old zip into the backup, the new one over the served zip in one step, then the url must serve it
pack_go() {
  local t want got i
  echo "=== pack swap $(date +%T)"
  # another thread may have swapped the pack while the hub restarted: never put an older build over theirs
  if [ "$(sha1_of "$PACK")" != "$(live_sha1)" ]; then
    echo "!! the served zip changed since the PC built from it (another swap?) - not swapped"
    PACK_RESULT="NOT SWAPPED (the served zip changed since the build)"; return 1
  fi
  mkdir -p "$BK/pack"
  cp -p "$PACK" "$BK/pack/" || { echo "!! no backup of the served pack - not swapped"; PACK_RESULT="NOT SWAPPED (no backup)"; return 1; }
  t="$PACK.hubpolish-tmp"
  cp "$ST/served.zip" "$t" && chown --reference="$PACK" "$t" && chmod --reference="$PACK" "$t" && mv -f "$t" "$PACK" \
    || { rm -f "$t"; echo "!! the new pack could not be put in place - the old one stays"; PACK_RESULT="NOT SWAPPED (copy failed)"; return 1; }
  want=$(sha1_of "$ST/served.zip")
  for i in 1 2 3 4 5; do
    got=$(url_sha1 "$(pack_url)")
    [ "$got" = "$want" ] && break
    sleep 3
  done
  echo "  served zip now sha1 ${want:0:8}, the url serves ${got:0:8} (old ${PACK_OLD:0:8})"
  if [ "$got" = "$want" ]; then PACK_RESULT="OK (sha1 ${want:0:8})"; return 0; fi
  echo "!! the url does not serve the new pack - the old one goes back"
  pack_restore
  PACK_RESULT="ROLLED BACK (the url did not serve it)"
}
PACK_RESULT="not part of this run"
if [ "$DO_HUB" = 1 ]; then
  if [ "$HUB_RESULT" = OK ]; then
    PACK_OLD=$(sha1_of "$PACK")
    pack_go
  else
    PACK_RESULT="NOT SWAPPED (the hub is not OK: $HUB_RESULT)"
    echo "=== pack: not swapped, the hub is not OK"
  fi
fi

# ------------------------------------------------------------------ 3. the proxy, only with the network empty
proxy_go() {
  local p="$PX/plugins"
  echo "=== proxy stop $(date +%T) (java $(java_all "$PX" | tr '\n' ' '), SIGTERM)"
  stop_proxy || { echo "!! proxy java still running after 30 s - jar not swapped"; PX_RESULT="NOT SWAPPED (did not stop)"; return 1; }
  echo "backup proxy/$PX_LIVE ($(short "$p/$PX_LIVE"))"
  mv -f "$p/$PX_LIVE" "$BK/proxy/$PX_LIVE"
  cp "$ST/jars/$PX_JAR" "$p/$PX_LIVE"
  chown --reference="$BK/proxy/$PX_LIVE" "$p/$PX_LIVE"
  chmod --reference="$BK/proxy/$PX_LIVE" "$p/$PX_LIVE"
  echo "  now proxy/$PX_LIVE $(short "$p/$PX_LIVE")"
  if proxy_up 'Pack status: '; then
    proxy_lines
    PX_RESULT=OK
    echo "PROXY OK $(date +%T)"
    return 0
  fi
  proxy_lines
  echo "!! the new proxy did not come up right within 90 s - its old jar goes back"
  stop_proxy || echo "!! proxy java still running"
  proxy_restore
  if proxy_up 'Done ('; then PX_RESULT="ROLLED BACK (the old jar runs)"; else PX_RESULT="DOWN - needs a hand"; fi
  proxy_lines
}
PX_RESULT="not swapped"
if wait_net_empty "$NET_WAIT_MINUTES"; then
  mkdir -p "$BK/proxy"
  proxy_go
else
  PX_RESULT="NOT SWAPPED (players online: $(net_count)) - later: bash go.sh --proxy"
  echo "=== proxy: the network was not empty for a minute within $NET_WAIT_MINUTES min - jar not swapped"
fi

# ------------------------------------------------------------------ 4. the proxy hands out the new pack
# A restarted proxy reads the pack at its start; one that kept running re-reads it within a minute.
if [ "${PACK_RESULT:0:2}" = OK ]; then
  want=$(sha1_of "$ST/served.zip")
  for i in $(seq 1 25); do
    grep -q "sha1 $want" "$PX/logs/latest.log" 2>/dev/null && break
    sleep 3
  done
  if grep -q "sha1 $want" "$PX/logs/latest.log" 2>/dev/null; then
    echo "=== the proxy hands out the new pack: $(grep "sha1 $want" "$PX/logs/latest.log" | tail -1 | sed 's/^\[[0-9:]* //' | san | cut -c1-160)"
  else
    echo "!! the proxy has not logged the new pack's sha1 within 75 s (aepack reload on the proxy console checks it)"
  fi
fi
echo "RESULT hub: $HUB_RESULT (music data pack $( [ "$MUSIC_ON" = 1 ] && echo enabled || echo 'NOT enabled')) / pack: $PACK_RESULT / proxy: $PX_RESULT"
echo "ALL DONE $(date +%T)"
