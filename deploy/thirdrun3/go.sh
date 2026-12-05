#!/bin/bash
# Robb's third run, round 3 goes live (2026-12-05): what was still open on his lists, in one round.
#   jars:  Core, Items, Quests, AetherMobs, Pit (the small stores a player wipe did not reach, /wipe's paths):
#          each server gets exactly those it already loads, each keeps its live file name, all in one stop.
#   hub:   ProtocolLib (the very jar mmo-r runs) so that the chat net works there too; the moon gate at five wide:
#          everything of the hub's middle (ring, shrine with the moon, gate, bridge, stairs, great arch) from z 0
#          northwards moves one block north, so its walk is five wide with the spawn's block in the middle; the
#          Pit config's lines for that half (gate box, lamp, lantern, duckling, way) move along (gate_config.py).
#          The world is checked block by block against the survey before the step and against the plan after it
#          (gate.py); if the step does not hold, the hub's world and config go back by themselves.
#   mmo-r: the Surveyor's chunk is loaded once after the start, so that the log says where his table stands.
# A server restarts once it has been empty for a minute; one with players goes last, after LAST_WAIT minutes with
# ae-stop's countdown. A server that does not come up right gets its old jars back on its own and the run stops
# (rollback.sh does the same by hand). Backups: backups/<this folder's name>.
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
# the jars must carry what this round is about, and what went live before it (the third run, the second run)
has_class() { unzip -l "$1" 2>/dev/null | grep -qF "$2"; }
names() { unzip -p "$1" "$2" 2>/dev/null | grep -aqF "$3"; }
CJ=$(new_jar AetherionCore); IJ=$(new_jar AetherionItems); QJ=$(new_jar AetherionQuests)
MJ=$(new_jar AetherMobs); PJ=$(new_jar AetherionPit)
has_class "$CJ" 'de/aetherion/core/api/Spoken.class' || { echo "!! the Core jar has no Spoken (round 2 missing)"; fail=1; }
names "$CJ" 'de/aetherion/core/api/ChatGate.class' onTyped || { echo "!! the Core jar's ChatGate does not keep typed chat (round 2 missing)"; fail=1; }
has_class "$CJ" 'de/aetherion/core/exile/CineCamGuard.class' || { echo "!! the Core jar has no CineCamGuard (round 2 missing)"; fail=1; }
names "$CJ" 'de/aetherion/core/api/HudStage.class' title || { echo "!! the Core jar's HudStage has no title door (round 2 missing)"; fail=1; }
names "$CJ" 'de/aetherion/core/network/ExileArrival.class' forget || { echo "!! the Core jar's wipe does not reach the Exile arrivals"; fail=1; }
names "$CJ" 'de/aetherion/core/wipe/BetaWipe.class' 'de/aetherion/core/wipe/PlayerWipes' || { echo "!! the Core jar's /wipe has the old paths"; fail=1; }
names "$IJ" 'de/aetherion/items/world/CryptDiscoverListener.class' forget || { echo "!! the Items jar's wipe does not reach the crypts"; fail=1; }
names "$IJ" 'de/aetherion/items/recipe/FirstCraft.class' FirstCraft || { echo "!! the Items jar has no FirstCraft (round 2 missing)"; fail=1; }
names "$QJ" 'de/aetherion/quests/isle/IsleErrands.class' forget || { echo "!! the Quests jar's wipe does not reach the isle errands"; fail=1; }
names "$QJ" 'de/aetherion/quests/npc/NpcProps.class' 'table stands at' || { echo "!! the Quests jar has the old Surveyor's table placing"; fail=1; }
names "$MJ" 'de/aetherion/aethermobs/listener/HabitatDiscovery.class' forget || { echo "!! the AetherMobs jar's wipe does not reach the habitats"; fail=1; }
names "$MJ" 'de/aetherion/aethermobs/mount/MountService.class' 'gallop started by itself' || { echo "!! the AetherMobs jar has the old gallop (round 2 missing)"; fail=1; }
names "$PJ" 'de/aetherion/pit/hub/HubSecrets.class' forget || { echo "!! the Pit jar's wipe does not reach the ducklings"; fail=1; }
names "$PJ" 'de/aetherion/pit/hub/HubParkour.class' forget || { echo "!! the Pit jar's wipe does not reach the Sky Path times"; fail=1; }
# the gate step's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/gate.py" "$ST/gate_config.py" || { echo "!! gate.py or gate_config.py broken"; fail=1; }
[ "$(grep -c '^R ' "$ST/gate_old.txt")" -gt 400 ] || { echo "!! gate_old.txt incomplete"; fail=1; }
# every jar must be built against this Core's one door for screen text (else it came from another tree)
for pl in $ALL_PLUGINS; do
  [ "$pl" = AetherionCore ] && continue
  unzip -p "$(new_jar "$pl")" 2>/dev/null | grep -aqE 'de/aetherion/core/api/(HudStage|Spoken)' || { echo "!! the $pl jar does not use the Core's screen text (another tree?)"; fail=1; }
done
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
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "already this round's" ) | $(players "$a")"
done
# the hub's extras: ProtocolLib and the moon gate (read only here)
HUBD=$(dir_of hub); MMORD=$(dir_of mmor)
PL_SRC=""
for j in $(jars_named "$MMORD" ProtocolLib); do PL_SRC="$MMORD/plugins/$j"; done
if [ -n "$(jars_named "$HUBD" ProtocolLib)" ]; then
  echo "  hub: ProtocolLib is there already"
elif [ -n "$PL_SRC" ]; then
  echo "  hub: no ProtocolLib yet - mmo-r's $(short "$PL_SRC") ($(stat -c %s "$PL_SRC") bytes) goes in"; TODO[hub]=1
else
  echo "!! hub: no ProtocolLib, and none on mmo-r to copy - the hub stays without the chat net"
fi
echo "  hub level: $(level_of "$HUBD"), mmo-r level: $(level_of "$MMORD")"
GATE_STATE=$(python3 "$ST/gate.py" state "$HUBD" "$ST/gate_old.txt" 2>&1); echo "$GATE_STATE" | sed 's/^/  hub /'
GATE_CFG=$(python3 "$ST/gate_config.py" check "$HUBD/plugins/AetherionPit/config.yml" 2>&1); echo "$GATE_CFG" | sed 's/^/  hub /'
case "$(echo "$GATE_STATE" | tail -1) $(echo "$GATE_CFG" | tail -1)" in
  "STATE NEW CONFIG NEW") echo "  hub: the moon gate is five wide already" ;;
  "STATE OLD CONFIG OLD"|"STATE OLD CONFIG NEW"|"STATE NEW CONFIG OLD") echo "  hub: the moon gate step is to do"; TODO[hub]=1 ;;
  *) echo "!! hub: the world or the config is not as surveyed - the moon gate step will be SKIPPED, the rest goes ahead" ;;
esac
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"

# ------------------------------------------------------------------ the backends
declare -A RESULT ERRS
# proof <alias> <dir> <inode> <lines>: what this start itself says about the round (the rest shows after a test)
proof() {
  local a=$1 d=$2
  boot_log "$d" "$3" "$4" | grep -aE "The chat is for people|Enabling ProtocolLib|\[Proof\]|Surveyor's table|Way to the moon gate" \
    | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -8 | sed "s/^/  proof $a: /"
}
GATE_PLAN=skip
GATE_RESULT="not touched"
CHATNET_RESULT="not touched"
TABLE_RESULT="not looked at"
# in_level <dir>: the prefix a console command needs to act in the world called "world"
in_level() { [ "$(level_of "$1")" = world ] && echo "" || echo "execute in minecraft:world run "; }
# hub_before_start <hub dir>: ProtocolLib in, the gate's files saved, the Pit config's lines moved (server down)
hub_before_start() {
  local d=$1 p="$1/plugins" cfg="$1/plugins/AetherionPit/config.yml" st cs core
  mkdir -p "$BK/hub"
  if [ -n "$(jars_named "$d" ProtocolLib)" ]; then
    echo "  ProtocolLib is there already"
  elif [ -n "$PL_SRC" ] && [ "$(plugname "$PL_SRC")" = ProtocolLib ]; then
    core="$p/${LIVE[hub.AetherionCore]}"
    cp "$PL_SRC" "$p/ProtocolLib.jar" && chown --reference="$core" "$p/ProtocolLib.jar" && chmod --reference="$core" "$p/ProtocolLib.jar" \
      && touch "$BK/hub/protocollib-added" && echo "  ProtocolLib $(short "$p/ProtocolLib.jar") in (mmo-r's jar)"
  else
    echo "!! no ProtocolLib to copy - the hub stays without the chat net"
  fi
  GATE_PLAN=skip
  if [ "$(level_of "$d")" != world ]; then echo "!! gate: the hub's level is not 'world' - step skipped"; GATE_RESULT="SKIPPED (level name)"; return 0; fi
  st=$(python3 "$ST/gate.py" state "$d" "$ST/gate_old.txt" 2>&1); echo "$st" | sed 's/^/  /'
  cs=$(python3 "$ST/gate_config.py" check "$cfg" 2>&1); echo "$cs" | sed 's/^/  /'
  case "$(echo "$st" | tail -1) $(echo "$cs" | tail -1)" in
    "STATE NEW CONFIG NEW") GATE_PLAN=done; GATE_RESULT="five wide already" ;;
    "STATE OLD CONFIG OLD"|"STATE OLD CONFIG NEW")
      if gate_backup "$d" && python3 "$ST/gate_config.py" apply "$cfg" | sed 's/^/  /'; then GATE_PLAN=clone
      else echo "!! gate: backup or config failed - step skipped"; gate_restore "$d"; GATE_RESULT="SKIPPED (backup failed)"; fi ;;
    "STATE NEW CONFIG OLD")
      gate_backup "$d"; python3 "$ST/gate_config.py" apply "$cfg" | sed 's/^/  /'; GATE_PLAN=done; GATE_RESULT="five wide already, config lines moved" ;;
    *) echo "!! gate: world or config not as surveyed - step skipped"; GATE_RESULT="SKIPPED (world or config not as surveyed)" ;;
  esac
}
# gate_undo <hub dir> <why>: the hub's world and Pit config as before the step, one more restart
gate_undo() {
  local d=$1 s
  echo "!! gate: $2 - the hub's world and config go back"
  stop_server hub "$d" || echo "!! hub java still running"
  gate_restore "$d"
  s=$(snap "$d")
  start_server hub "$d" || echo "!! no java for hub after the start"
  wait_boot "$d" $s 240 && echo "  hub up again $(date +%T)" || echo "!! hub: no Done ( within 240 s"
  GATE_RESULT="NOT widened ($2); world and config as before"
}
# hub_after_boot <hub dir> <inode> <lines>: the chat net's line, then the world step with its checks
hub_after_boot() {
  local d=$1 B out="" lim q i post pre o1 o2 n1 n2
  pre=$(in_level "$d")
  B=$(boot_log "$d" "$2" "$3")
  if echo "$B" | grep -aq "The chat is for people"; then CHATNET_RESULT="on (the hub's start log says so)"
  else CHATNET_RESULT="NOT on (no line in the hub's start log)"; echo "!! hub: the chat net did not come on"; fi
  echo "  chat net on the hub: $CHATNET_RESULT"
  if [ "$GATE_PLAN" != clone ]; then echo "  gate: $GATE_RESULT"; return 0; fi
  q=$(rcon hub "${pre}forceload query")
  rcon hub "${pre}forceload add $GATE_FORCE" | head -1 | sed 's/^/  /'
  sleep 6
  lim=$(rcon hub "gamerule commandModificationBlockLimit" | grep -oE '[0-9]+' | tail -1)
  rcon hub "gamerule commandModificationBlockLimit 60000" | head -1 | sed 's/^/  /'
  for i in 1 2 3 4 5 6 7 8; do
    out=$(rcon hub "${pre}$GATE_CLONE" | head -1)
    echo "  clone: $out"
    echo "$out" | grep -q "Successfully cloned" && break
    echo "$out" | grep -qi "too many" && break
    sleep 5
  done
  if echo "$out" | grep -qi "too many"; then
    # the limit did not move: the same step in two parts, cut where nothing hangs across (x -23 | -22)
    o1=$(rcon hub "${pre}clone -45 64 0 -23 112 20 -45 64 1 replace force" | head -1); echo "  clone part 1: $o1"
    o2=$(rcon hub "${pre}clone -22 64 0 -3 112 20 -22 64 1 replace force" | head -1); echo "  clone part 2: $o2"
    if echo "$o1" | grep -q "Successfully cloned" && echo "$o2" | grep -q "Successfully cloned"; then
      n1=$(echo "$o1" | grep -oE '[0-9]+' | head -1); n2=$(echo "$o2" | grep -oE '[0-9]+' | head -1)
      out="Successfully cloned $(( ${n1:-0} + ${n2:-0} )) blocks (in two parts)"
    else
      out="two parts: $o1 / $o2"
    fi
  fi
  rcon hub "gamerule commandModificationBlockLimit ${lim:-32768}" | head -1 | sed 's/^/  /'
  if echo "$out" | grep -q "Successfully cloned"; then
    # the two things with a seam in their middle get a real middle
    rcon hub "${pre}setblock -33 71 0 minecraft:sandstone_slab[type=top]" | head -1 | sed 's/^/  /'
    rcon hub "${pre}setblock -5 110 0 minecraft:birch_stairs[facing=east,half=top]" >/dev/null
    rcon hub "${pre}setblock -4 110 0 minecraft:birch_stairs[facing=west,half=top]" >/dev/null
    rcon hub "${pre}setblock -5 111 0 minecraft:birch_stairs[facing=east,half=bottom]" >/dev/null
    rcon hub "${pre}setblock -4 111 0 minecraft:birch_stairs[facing=west,half=bottom]" >/dev/null
    rcon hub "save-all flush" | tail -1 | sed 's/^/  /'
    sleep 5
    post=$(python3 "$ST/gate.py" post "$d" "$ST/gate_old.txt" 2>&1); echo "$post" | sed 's/^/  /'
    if [ "$(echo "$post" | tail -1)" = "POST OK" ]; then
      GATE_RESULT="five wide ($(echo "$out" | grep -oE '[0-9]+' | head -1) blocks moved; $(echo "$post" | head -1 | sed 's/^gate after the move: //'))"
    fi
  fi
  echo "$q" | grep -q "No force loaded" && rcon hub "${pre}forceload remove $GATE_FORCE" | head -1 | sed 's/^/  /'
  case "$GATE_RESULT" in
    "five wide"*) echo "  gate: $GATE_RESULT" ;;
    *) if echo "$out" | grep -q "Successfully cloned"; then gate_undo "$d" "the check after the move did not hold"
       else gate_undo "$d" "the move did not run: $(echo "$out" | cut -c1-80)"; fi ;;
  esac
}
# surveyor_proof <mmor dir> <inode> <lines>: his chunk loaded once, so that the log says where his table stands
surveyor_proof() {
  local d=$1 line q i pre
  pre=$(in_level "$d")
  line=$(boot_log "$d" "$2" "$3" | grep -a "Surveyor's table" | tail -1)
  if [ -z "$line" ]; then
    q=$(rcon mmor "${pre}forceload query -79 266")
    rcon mmor "${pre}forceload add -79 266" >/dev/null
    for i in $(seq 1 14); do
      sleep 5
      line=$(boot_log "$d" "$2" "$3" | grep -a "Surveyor's table" | tail -1)
      [ -n "$line" ] && break
    done
    echo "$q" | grep -q "is marked" || rcon mmor "${pre}forceload remove -79 266" >/dev/null
  fi
  if [ -n "$line" ]; then
    TABLE_RESULT=$(echo "$line" | sed -E 's/^.*(INFO|WARN)\]: //' | san | cut -c1-160)
    echo "  proof mmor: $TABLE_RESULT"
  else
    TABLE_RESULT="NO line within 70 s of loading his chunk"
    echo "!! mmor: no Surveyor's table line"
  fi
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
    cp "$(new_jar "$pl")" "$p/$live.thirdrun3-tmp" && chown --reference="$BK/$a/$live" "$p/$live.thirdrun3-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.thirdrun3-tmp" && mv -f "$p/$live.thirdrun3-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  [ "$a" = hub ] && hub_before_start "$d"
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  ERRS[$a]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then
    proof "$a" "$d" $s
    [ "$a" = mmor ] && surveyor_proof "$d" $s
    [ "$a" = hub ] && hub_after_boot "$d" $s
    RESULT[$a]=OK; echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jars go back"
  stop_server "$a" "$d" || echo "!! $a java still running"
  restore_server "$a" "$d"
  [ "$a" = hub ] && { hub_extra_back "$d"; GATE_RESULT="not widened (the hub went back to its old jars, world and config)"; CHATNET_RESULT="not on the hub (rolled back)"; }
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jar runs)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}

LATER=""
stopped=0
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
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "  moon gate: $GATE_RESULT"
echo "  chat net on the hub: $CHATNET_RESULT"
echo "  Surveyor's table: $TABLE_RESULT"
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
