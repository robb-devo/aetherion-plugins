# Morningbell evening fixes (2026-12-02, PR #239): what go.sh, rollback.sh, stage.sh and waitdone.sh share.
# Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
ORDER="${ORDER:-mmot mmor mmoi mmod mmoc mmom}"
ALL_PLUGINS="AetherionCore AetherionItems AetherionTutorial"
# what each backend gets: Core (ground arrows on stairs) and Items (notes glide in, the path on Morningbell) on all
# six, the Tutorial (animals, signs, the ferry film) where it runs (mmo-t, mmo-r). The hub (its own older Core on
# purpose) and the proxy are not touched.
plugins_of() { case "$1" in mmot|mmor) echo "$ALL_PLUGINS" ;; *) echo "AetherionCore AetherionItems" ;; esac; }
# the builds live before this round (sha256, first 8): Core of the summit bell (14:15), Items and Tutorial of the
# MMO-R first minutes (20:24)
before_of() {
  case "$1" in
    AetherionCore) echo "ab34d567" ;;
    AetherionItems) echo "12e307ab" ;;
    AetherionTutorial) echo "e4fbfd1d" ;;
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

# the served pack: its file on disk (pack.path, from the PC's ops docs) and the url the proxy hands out
PX=$(dir_of proxy)
pack_file() { [ -s "$ST/pack.path" ] && readlink -f "$(head -1 "$ST/pack.path" | tr -d '\r')"; }
pack_url() {
  local f; f=$(ls "$PX"/plugins/*/pack.properties 2>/dev/null | head -1)
  [ -n "$f" ] && grep -E '^url=' "$f" | head -1 | cut -d= -f2- | sed 's/\\//g' | tr -d '\r'
}
# the sha1 of the served zip the PC built served.zip from (live.sha1): a swap only over exactly that zip
live_sha1() { [ -s "$ST/live.sha1" ] && head -1 "$ST/live.sha1" | tr -d '\r\n ' | tr 'A-F' 'a-f' | cut -c1-40; }
url_sha1() { curl -sfL -m 40 "$1" 2>/dev/null | sha1sum | cut -c1-40; }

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
  grep -E "Done \(|WorldDecor|Morningbell is open|summit bell|role (isle|main)|AetherMobs has been enabled|Error occurred while enabling|Could not load" "$B" \
    | sed 's/^\[[0-9:]* //' | san | cut -c1-160 | head -10
  echo "  ERROR/SEVERE: $(grep -cE '(ERROR|SEVERE)\]:' "$B"), stack at de.aetherion: $(grep -cE 'at de\.aetherion\.' "$B")"
  grep -E '(ERROR|SEVERE)\]:' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -6
  grep -E 'at de\.aetherion\.' "$B" | san | cut -c1-200 | head -4
  BOOT_OK=1
  grep -q 'Done (' "$B" || BOOT_OK=0
  grep -qE "Error occurred while enabling|Could not load '?plugins/Aether" "$B" && BOOT_OK=0
  grep -qE "Disabling (AetherionTutorial|AetherMobs|AetherionCore|AetherionQuests|AetherionItems) v" "$B" && BOOT_OK=0
  grep -q "Enabling AetherionCore v" "$B" || { echo "!! $a: AetherionCore was not enabled"; BOOT_OK=0; }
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
  fi
  if [ "$a" = mmor ]; then
    grep -q "Morningbell tutorial: role main" "$B" || { echo "!! mmo-r: the Tutorial did not take the role main (no arrival)"; BOOT_OK=0; }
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
# pack_restore: the served pack from before this round back over the served zip (the proxy notices within a minute)
pack_restore() {
  local f t live
  live=$(pack_file)
  f=$(cd "$BK/pack" 2>/dev/null && ls *.zip 2>/dev/null | head -1)
  [ -n "$f" ] && [ -n "$live" ] || { echo "!! no pack backup in $BK/pack or no pack.path"; return 1; }
  t="$live.mbevening-tmp"
  cp -p "$BK/pack/$f" "$t" && mv -f "$t" "$live" || { echo "!! the old pack could not be put back"; return 1; }
  echo "  served pack back: sha1 $(sha1_of "$live" | cut -c1-8)"
}

# ------------------------------------------------------------------ the masons' lodge, cell by cell (no world swap)
# The lodge's cells lie in x -21..-12, z -9..-4; the crane's hanging barrel over the seam (-20 82 -29) says the
# dimension is the island's and the quarry is loaded. Both chunks rows are force-loaded while the cells are set.
AREA="-21 -29 -12 -4"
LANDMARK="-20 82 -29 minecraft:barrel"
# isle_dim <server dir>: the dimension of the world morningbell (the main world's is minecraft:overworld)
isle_dim() {
  local lv
  lv=$(grep -E '^level-name=' "$1/server.properties" 2>/dev/null | head -1 | cut -d= -f2- | tr -d '\r')
  if [ "$lv" = morningbell ]; then echo minecraft:overworld; else echo minecraft:morningbell; fi
}
# ordered <forward|back>: cells.txt as "x y z from to" for that way; blocks top down first (a hanging lantern gets
# its roof before itself), then the cells that become air bottom up (nothing loses its hold before it goes)
ordered() {
  grep -v '^#' "$ST/cells.txt" | awk -v dir="$1" 'NF == 5 {
      from = $4; to = $5; if (dir == "back") { t = from; from = to; to = t }
      if (to == "minecraft:air") key = sprintf("1 %06d", $2 + 1000); else key = sprintf("0 %06d", 100000 - $2)
      print key, $1, $2, $3, from, to }' | sort -k1,1n -k2,2 | cut -d' ' -f3-
}
# cells <server dir> forward|back: each cell that is still as the other side left it is set (rcon, conditional),
# the rest is reported and left as it is (a hand edit stays). Prints one line per cell that was not plain, then a
# tally: CELLS set=<n> already=<n> differs=<n>.
cells() {
  local d=$1 dir=$2 D x y z from to set=0 already=0 differs=0 out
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
  ordered "$dir" | while read -r x y z from to; do
    [ -n "$to" ] || continue
    if rc "execute in $D if block $x $y $z $to" | grep -q 'Test passed'; then
      already=$((already + 1))
    elif rc "execute in $D if block $x $y $z ${from%%\[*}" | grep -q 'Test passed'; then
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
# cells_probe <server dir>: read only (nothing set): how many cells are still the old lodge's (to set), this round's
# already, neither (a hand edit: left as it is), or not loaded right now. One line.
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
    [ -n "$to" ] || continue
    if rcon mmot "execute in $D if block $x $y $z $to" < /dev/null | grep -q 'Test passed'; then already=$((already + 1))
    elif r=$(rcon mmot "execute in $D if block $x $y $z ${from%%\[*}" < /dev/null); echo "$r" | grep -q 'Test passed'; then set=$((set + 1))
    elif echo "$r" | grep -q 'not loaded'; then unloaded=$((unloaded + 1))
    else differs=$((differs + 1)); echo "  $x $y $z is neither ${from#minecraft:} nor ${to#minecraft:} (a hand edit?)" >&2
    fi
  done < <(ordered forward)
  echo "lodge cells to set=$set, this round's already=$already, changed by hand=$differs, not loaded=$unloaded ($D)"
}
