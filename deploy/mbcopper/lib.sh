# Copper in the Morningbell quarry (2026-12-02): what go.sh, rollback.sh, stage.sh and waitdone.sh share.
# Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
ORDER="${ORDER:-mmot mmor}"
ALL_PLUGINS="AetherionTutorial"
# the Tutorial runs on mmo-t (role isle) and mmo-r (role main); nothing else changes this round
plugins_of() { echo "$ALL_PLUGINS"; }
# the build live before this round (sha256, first 8; PROJECT_STATE "Live plugin builds"): the summit bell's
# (2026-12-02 14:15, main 3fae8ec4)
before_of() {
  case "$1" in
    AetherionTutorial) echo "a5b0c46b" ;;
  esac
}
shopt -s nullglob

dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
# every java process whose working directory is $1
java_all() {
  local x
  for x in $(pgrep -x java); do [ "$(readlink -f /proc/$x/cwd 2>/dev/null)" = "$1" ] && echo "$x"; done
}
java_of() { local x; x=$(java_all "$1" | head -1); [ -n "$x" ] && echo "$x"; }
plugname() {
  python3 -c '
import sys, zipfile, re
try:
    t = zipfile.ZipFile(sys.argv[1]).read("plugin.yml").decode("utf-8", "replace")
    m = re.search(r"^name:\s*[\x27\x22]?([^\x27\x22\s]+)", t, re.M)
    print(m.group(1) if m else "")
except Exception:
    print("")' "$1"
}
# jars_named <server dir> <plugin>: the jars directly in its plugins folder whose plugin.yml has that name
jars_named() { local j; for j in "$1"/plugins/*.jar; do [ "$(plugname "$j")" = "$2" ] && basename "$j"; done; }
short() { sha256sum < "$1" | cut -c1-8; }
full() { sha256sum < "$1" | cut -c1-64; }
sha1_of() { sha1sum < "$1" | cut -c1-40; }
rcon() { timeout 15 python3 "$OPS/ae-rcon.py" "$1" "$2" 2>&1 | sed 's/\xc2\xa7.//g; s/§.//g'; }
players() { rcon "$1" list | head -1 | cut -c1-120; }
count() { players "$1" | grep -oE '[0-9]+' | head -1; }
nodir() { sed -E 's#dir=[^ ]+ ?##'; }
# what may leave the server in a report: no server ids, urls, addresses or ports
san() {
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)]*[^ ,):]#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#:[0-9]{4,5}([^0-9]|$)#:<port>\1#g'
}

# snap <dir>: "<inode> <lines>" of its latest.log, taken before a start
snap() { local L="$1/logs/latest.log"; echo "$(stat -c %i "$L" 2>/dev/null || echo 0) $(wc -l < "$L" 2>/dev/null || echo 0)"; }
# boot_log <dir> <inode> <lines>: what the log got since that snap (all of it when the log was rotated)
boot_log() {
  local L="$1/logs/latest.log"
  [ -f "$L" ] || return 0
  if [ "$(stat -c %i "$L")" != "$2" ]; then cat "$L"; else tail -n +"$(( $3 + 1 ))" "$L"; fi
}
# wait_boot <dir> <inode> <lines> <seconds>: the boot since that snap logged Done
wait_boot() {
  local end=$((SECONDS + $4))
  while (( SECONDS < end )); do
    boot_log "$1" "$2" "$3" | grep -q 'Done (' && return 0
    sleep 1
  done
  return 1
}
# start_server <alias> <dir>: ae-start.sh, then its java within 20 s (a stale bash wrapper is removed once)
start_server() {
  local a=$1 d=$2 i x
  bash "$OPS/ae-start.sh" "$a" 2>&1 | tail -1 | nodir
  for i in $(seq 1 20); do java_of "$d" >/dev/null && return 0; sleep 1; done
  echo "no java for $a after 20 s - removing a stale wrapper, starting again"
  for x in $(pgrep -f 'java.*paper\.jar'); do
    [ "$(readlink -f /proc/$x/cwd 2>/dev/null)" = "$d" ] && [ "$(ps -o comm= -p "$x")" != java ] \
      && { echo "  kill stale $x ($(ps -o comm= -p "$x"))"; kill "$x"; }
  done
  sleep 2
  bash "$OPS/ae-start.sh" "$a" 2>&1 | tail -1 | nodir
  for i in $(seq 1 20); do java_of "$d" >/dev/null && return 0; sleep 1; done
  return 1
}
# stop_server <alias> <dir>: ae-stop.sh (rcon stop; with players its countdown), then no java within 90 s
stop_server() {
  local i
  bash "$OPS/ae-stop.sh" "$1" 2>&1 | tail -1 | nodir
  for i in $(seq 1 90); do java_of "$2" >/dev/null || return 0; sleep 1; done
  return 1
}


# boot_check <alias> <dir> <inode> <lines>: BOOT_OK=1 when this boot came up with every plugin of the round
boot_check() {
  local a=$1 d=$2 B pl
  BOOT_OK=0
  wait_boot "$d" "$3" "$4" 240 || { echo "!! $a: no Done ( within 240 s"; return 0; }
  sleep 8
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  grep -E "Done \(|WorldDecor|Morningbell is open|summit bell|hidden chests|role (isle|main)|AetherMobs has been enabled|Error occurred while enabling|Could not load" "$B" \
    | sed 's/^\[[0-9:]* //' | san | cut -c1-160 | head -10
  echo "  ERROR/SEVERE: $(grep -cE '(ERROR|SEVERE)\]:' "$B"), stack at de.aetherion: $(grep -cE 'at de\.aetherion\.' "$B")"
  grep -E '(ERROR|SEVERE)\]:' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -6
  grep -E 'at de\.aetherion\.' "$B" | san | cut -c1-200 | head -4
  BOOT_OK=1
  grep -q 'Done (' "$B" || BOOT_OK=0
  grep -qE "Error occurred while enabling|Could not load '?plugins/Aether" "$B" && BOOT_OK=0
  grep -qE "Disabling (AetherionTutorial|AetherMobs|AetherionCore|AetherionQuests|AetherionItems) v" "$B" && BOOT_OK=0
  grep -qE "NoSuchMethodError|NoClassDefFoundError|IncompatibleClassChangeError" "$B" && { echo "!! $a: a linkage error in the boot"; BOOT_OK=0; }
  for pl in $(plugins_of "$a"); do
    grep -qE "Enabling $pl v" "$B" || { echo "!! $a: $pl was not enabled"; BOOT_OK=0; }
  done
  grep -q "AetherMobs has been enabled" "$B" || BOOT_OK=0
  if [ "$a" = mmot ]; then
    grep -q "Morningbell is open" "$B" || { echo "!! mmo-t: Morningbell is not open"; BOOT_OK=0; }
    grep -q "role isle" "$B" || { echo "!! mmo-t: no 'role isle'"; BOOT_OK=0; }
    grep -qE "WorldDecor: [0-9]+ props in 'morningbell'" "$B" || { echo "!! mmo-t: WorldDecor did not load the isle's props"; BOOT_OK=0; }
    grep -q "The summit bell hangs at" "$B" || { echo "!! mmo-t: the bell found no frame in decor.json"; BOOT_OK=0; }
  else
    grep -q "role main" "$B" || { echo "!! $a: no 'role main'"; BOOT_OK=0; }
  fi
  rm -f "$B"
}

# restore_server <alias> <dir>: the jars from the backup back in place (server down)
restore_server() {
  local a=$1 d=$2 p="$2/plugins" f pl j
  [ -d "$BK/$a" ] || { echo "!! no backup $BK/$a"; return 1; }
  for f in "$BK/$a"/*.jar; do
    pl=$(plugname "$f")
    [ -n "$pl" ] || { echo "!! $(basename "$f"): no plugin.yml name"; continue; }
    for j in $(jars_named "$d" "$pl"); do rm -f "$p/$j" "$p/.paper-remapped/$j"; done
    cp -p "$f" "$p/$(basename "$f")"
    rm -f "$p/.paper-remapped/$(basename "$f")"
    echo "  $a/$(basename "$f") back ($(short "$p/$(basename "$f")"))"
  done
}

# ------------------------------------------------------------------ the quarry, cell by cell (no world swap)
# All cells lie in one chunk (x -32..-17, z -32..-17); the crane's hanging barrels over the seam (one at -20 82 -29)
# say the dimension is the island's and the chunk is loaded.
AREA="-24 -29 -19 -28"
LANDMARK="-20 82 -29 minecraft:barrel"
# isle_dim <server dir>: the dimension of the world morningbell (the main world's is minecraft:overworld)
isle_dim() {
  local lv
  lv=$(grep -E '^level-name=' "$1/server.properties" 2>/dev/null | head -1 | cut -d= -f2- | tr -d '\r')
  if [ "$lv" = morningbell ]; then echo minecraft:overworld; else echo minecraft:morningbell; fi
}
# cells <server dir> forward|back: each cell of cells.txt that is still as the other side left it is set (rcon,
# conditional), the rest is reported and left as it is (a hand edit stays). Bedrock counts as the other side: it is a
# block Mining sealed for its regrowth and that a restart left sealed (the regrowth is not kept over a restart), never
# a build. Prints one line per cell that was not plain, then a tally: CELLS set=<n> already=<n> differs=<n>.
cells() {
  local d=$1 dir=$2 D x y z from to t set=0 already=0 differs=0 out
  rc() { rcon mmot "$1" < /dev/null; }
  D=$(isle_dim "$d")
  rc "execute in $D run forceload add $AREA" | head -1 | cut -c1-80 | sed 's/^/  forceload: /'
  sleep 4
  if ! rc "execute in $D if block $LANDMARK" | grep -q 'Test passed'; then
    echo "!! cells: no crane barrel at ${LANDMARK% *} in $D ($(rc "execute in $D if block $LANDMARK" | head -1 | cut -c1-60)) - no cell touched"
    rc "execute in $D run forceload remove $AREA" > /dev/null
    echo "CELLS none"
    return 1
  fi
  rm -f "$ST/cells.$dir.tally"
  grep -v '^#' "$ST/cells.txt" | while read -r x y z from to; do
    [ -n "$z" ] || continue
    if [ "$dir" = back ]; then t=$from; from=$to; to=$t; fi
    if rc "execute in $D if block $x $y $z $to" | grep -q 'Test passed'; then
      already=$((already + 1))
    elif rc "execute in $D if block $x $y $z ${from%%\[*}" | grep -q 'Test passed' \
        || rc "execute in $D if block $x $y $z minecraft:bedrock" | grep -q 'Test passed'; then
      out=$(rc "execute in $D run setblock $x $y $z $to" | head -1)
      if rc "execute in $D if block $x $y $z $to" | grep -q 'Test passed'; then set=$((set + 1))
      else differs=$((differs + 1)); echo "  !! $x $y $z: could not set ${to#minecraft:} ($(echo "$out" | cut -c1-60))"; fi
    else
      differs=$((differs + 1)); echo "  $x $y $z: neither ${from#minecraft:} nor ${to#minecraft:} (a hand edit?) - left as it is"
    fi
    echo "CELLS set=$set already=$already differs=$differs" > "$ST/cells.$dir.tally"
  done
  rc "execute in $D run forceload remove $AREA" > /dev/null
  cat "$ST/cells.$dir.tally" 2>/dev/null || echo "CELLS none"
}

# cells_probe <server dir>: read only (no forceload, nothing set): how many cells of cells.txt are still the summit
# bell's (to set; bedrock counts), this round's already, neither (a hand edit: left as it is), or not loaded right
# now. One line.
cells_probe() {
  local d=$1 D x y z from to set=0 already=0 differs=0 unloaded=0 r
  D=$(isle_dim "$d")
  r=$(rcon mmot "execute in $D if block $LANDMARK" < /dev/null | head -1)
  case "$r" in
    *"Test passed"*) ;;
    *"not loaded"*) echo "the quarry is not loaded right now (checked when mmo-t is up again)"; return 0 ;;
    *) echo "!! no crane barrel at ${LANDMARK% *} in $D ($(echo "$r" | cut -c1-60))"; return 0 ;;
  esac
  while read -r x y z from to; do
    [ -n "$z" ] || continue
    if rcon mmot "execute in $D if block $x $y $z $to" < /dev/null | grep -q 'Test passed'; then already=$((already + 1))
    elif r=$(rcon mmot "execute in $D if block $x $y $z ${from%%\[*}" < /dev/null); echo "$r" | grep -q 'Test passed'; then set=$((set + 1))
    elif echo "$r" | grep -q 'not loaded'; then unloaded=$((unloaded + 1))
    elif rcon mmot "execute in $D if block $x $y $z minecraft:bedrock" < /dev/null | grep -q 'Test passed'; then set=$((set + 1))
    else differs=$((differs + 1)); echo "  $x $y $z is neither ${from#minecraft:} nor ${to#minecraft:} (a hand edit?)" >&2
    fi
  done < <(grep -v '^#' "$ST/cells.txt")
  echo "cells to set=$set, this round's already=$already, changed by hand=$differs, not loaded=$unloaded ($D)"
}
