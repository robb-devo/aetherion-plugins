# Small points round (2026-12-04, PR #285 and #286): what go.sh, rollback.sh, stage.sh and waitdone.sh share.
# Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# the six MMO backends (the hub loads none of this round's plugins)
ORDER="${ORDER:-mmot mmor mmoi mmod mmoc mmom}"
# every jar of this round; a backend gets exactly those it already loads (never a plugin it does not run)
ALL_PLUGINS="AetherionItems AetherionQuests AetherionMining"
shopt -s nullglob

dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
# plugins_of <alias>: the round's plugins this backend already loads (Mining only where it runs today)
plugins_of() {
  local d pl out=""
  d=$(dir_of "$1"); [ -n "$d" ] || return 0
  for pl in $ALL_PLUGINS; do
    [ -n "$(jars_named "$d" "$pl")" ] && out="$out $pl"
  done
  echo $out
}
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
  # a new inode, or the same inode (reused) with fewer lines than at the snap: a new log, all of it
  if [ "$(stat -c %i "$L")" != "$2" ] || [ "$(wc -l < "$L")" -lt "$3" ]; then cat "$L"; else tail -n +"$(( $3 + 1 ))" "$L"; fi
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
  grep -E "Done \(|Error occurred while enabling|Could not load" "$B" \
    | sed 's/^\[[0-9:]* //' | san | cut -c1-160 | head -10
  BOOT_ERRS="$(grep -cE '(ERROR|SEVERE)\]:' "$B") ERROR/SEVERE, $(grep -cE 'at de\.aetherion\.' "$B") stack lines at de.aetherion (this start only)"
  echo "  $BOOT_ERRS"
  grep -E '(ERROR|SEVERE)\]:' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -6
  grep -E 'at de\.aetherion\.' "$B" | san | cut -c1-200 | head -4
  BOOT_OK=1
  grep -q 'Done (' "$B" || BOOT_OK=0
  grep -qE "Error occurred while enabling|Could not load '?plugins/Aether" "$B" && BOOT_OK=0
  grep -q "Enabling AetherionCore v" "$B" || { echo "!! $a: AetherionCore was not enabled"; BOOT_OK=0; }
  grep -qE "NoSuchMethodError|NoClassDefFoundError|IncompatibleClassChangeError" "$B" && { echo "!! $a: a linkage error in the boot"; BOOT_OK=0; }
  for pl in $(plugins_of "$a"); do
    grep -qE "Enabling $pl v" "$B" || { echo "!! $a: $pl was not enabled"; BOOT_OK=0; }
    grep -qE "Disabling $pl v" "$B" && { echo "!! $a: $pl disabled itself"; BOOT_OK=0; }
  done
  if [ "$a" = mmor ]; then
    grep -iE "lullveins" "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -4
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

# ------------------------------------------------------------------ the forge on the Mining Isle (mmo-r), read only
# The anvil block of Brann's forge: 51 90 499. The house stands round it (posts 3.35 out, chimney top near y 97).
FORGE_X=51; FORGE_Y=90; FORGE_Z=499
FORGE_CHUNKS="46 494 57 505"
# Kalle's chain shaft on Lantern Row's square
SHAFT_X=18; SHAFT_Y=90; SHAFT_Z=590
SHAFT_CHUNKS="15 587 21 593"
# dim_of <server dir> <world>: the dimension id of that world on this server
dim_of() {
  local lv
  lv=$(grep -E '^level-name=' "$1/server.properties" 2>/dev/null | head -1 | cut -d= -f2- | tr -d '\r')
  if [ "$lv" = "$2" ]; then echo minecraft:overworld; else echo "minecraft:$2"; fi
}
rq() { rcon mmor "$1" < /dev/null | head -1; }
num_of() { case "$1" in *"count: "*) echo "$1" | sed -E 's/.*count: ([0-9]+).*/\1/' ;; *"Test passed"*) echo 1 ;; *"Test failed"*) echo 0 ;; *) echo "?" ;; esac; }
# forge_probe <server dir> <seconds to wait after loading>: the anvil block and the display entities within 8 blocks
# of the middle of the house. Sets FORGE_ANVIL (yes/no/?), FORGE_BLOCKS and FORGE_TEXTS (counts). The chunks are
# force-loaded for the look and released again.
forge_probe() {
  local d=$1 D a
  D=$(dim_of "$d" world)
  rq "execute in $D run forceload add $FORGE_CHUNKS" > /dev/null
  sleep "${2:-4}"
  a=$(rq "execute in $D if block $FORGE_X $FORGE_Y $FORGE_Z #minecraft:anvil")
  case "$a" in *"Test passed"*) FORGE_ANVIL=yes ;; *"Test failed"*) FORGE_ANVIL=no ;; *) FORGE_ANVIL="? ($(echo "$a" | cut -c1-50))" ;; esac
  FORGE_BLOCKS=$(num_of "$(rq "execute in $D positioned $FORGE_X.5 92.5 $FORGE_Z.5 if entity @e[type=minecraft:block_display,distance=..8]")")
  FORGE_TEXTS=$(num_of "$(rq "execute in $D positioned $FORGE_X.5 92.5 $FORGE_Z.5 if entity @e[type=minecraft:text_display,distance=..8]")")
  rq "execute in $D run forceload remove $FORGE_CHUNKS" > /dev/null
}
# shaft_parts <server dir> <seconds>: how many parts of the chain shaft stand on the square
shaft_parts() {
  local D
  D=$(dim_of "$1" world)
  rq "execute in $D run forceload add $SHAFT_CHUNKS" > /dev/null
  sleep "${2:-4}"
  SHAFT_PARTS=$(num_of "$(rq "execute in $D positioned $SHAFT_X.5 $SHAFT_Y $SHAFT_Z.5 if entity @e[tag=lull_shaft,distance=..9]")")
  rq "execute in $D run forceload remove $SHAFT_CHUNKS" > /dev/null
}

# ------------------------------------------------------------------ the three new hands' spots on mmo-r, read only
# "name x y z": the block cell each stands in (feet). Ground under it must be solid, feet and head must be passable.
HANDS="pip 51 90 496
marta 21 90 590
hanne 27 90 585"
HANDS_CHUNKS="20 584 52 591"
# hands_probe <server dir>: one line per hand; sets HANDS_BAD=1 when one would stand in a block or over a hole
hands_probe() {
  local d=$1 D name x y z g f h line
  HANDS_BAD=0
  D=$(dim_of "$d" world)
  rq "execute in $D run forceload add $FORGE_CHUNKS" > /dev/null
  rq "execute in $D run forceload add $HANDS_CHUNKS" > /dev/null
  sleep 4
  while read -r name x y z; do
    [ -n "$name" ] || continue
    g=$(rq "execute in $D if block $x $((y - 1)) $z #minecraft:replaceable")
    f=$(rq "execute in $D if blocks $x $y $z $x $((y + 1)) $z $x 300 $z all")
    h=$(rq "execute in $D if block $x $y $z #minecraft:replaceable")
    case "$g" in *"Test failed"*) g=solid ;; *"Test passed"*) g="NOT solid" ;; *) g="?" ;; esac
    case "$f" in *"Test passed"*) f="air" ;; *) case "$h" in *"Test passed"*) f="a plant at the feet" ;; *) f="BLOCKED" ;; esac ;; esac
    line="    $name at $x $y $z: ground $g, body space $f"
    echo "$line"
    case "$line" in *"NOT solid"*|*BLOCKED*|*"?"*) HANDS_BAD=1 ;; esac
  done <<< "$HANDS"
  rq "execute in $D run forceload remove $HANDS_CHUNKS" > /dev/null
  rq "execute in $D run forceload remove $FORGE_CHUNKS" > /dev/null
}
