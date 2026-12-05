# Robb's third run (2026-12-05, PR #314): what go.sh, rollback.sh, stage.sh and waitdone.sh share.
# Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# the six MMO backends, then the hub (every one of them loads the Core: the wipe marks, the film caption)
ORDER="${ORDER:-mmot mmor mmoi mmod mmoc mmom hub}"
# every jar of this round; a server gets exactly those it already loads (never a plugin it does not run)
ALL_PLUGINS="AetherionCore AetherionItems AetherionQuests AetherionTutorial AetherionMining AetherionFarming AetherionFishing AetherionHub AetherMobs AetherionPit"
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
  files_restore "$a" "$d"
}

# ---- the two files this round patches while a server is down (their copies from before lie in the backup)
FANCY=plugins/FancyNpcs/config.yml
# fancy_quiet <alias> <dir>: FancyNpcs stops saying "You're currently on cooldown" (its own switch)
fancy_quiet() {
  local f="$2/$FANCY"
  [ -f "$f" ] || { echo "  FancyNpcs: no config (nothing to switch)"; return 0; }
  if grep -qE '^disable_interaction_cooldown_message:[[:space:]]*true' "$f"; then echo "  FancyNpcs: cooldown line already off"; return 0; fi
  grep -qE '^disable_interaction_cooldown_message:' "$f" || { echo "  FancyNpcs: no cooldown switch in its config (the Core quiets it at start)"; return 0; }
  [ -e "$BK/$1/FancyNpcs-config.yml" ] || cp -p "$f" "$BK/$1/FancyNpcs-config.yml"
  sed -i -E 's/^(disable_interaction_cooldown_message:)[[:space:]]*false/\1 true/' "$f"
  grep -qE '^disable_interaction_cooldown_message:[[:space:]]*true' "$f" && echo "  FancyNpcs: cooldown line off" || echo "  !! FancyNpcs: the switch did not take"
}
files_restore() {
  local a=$1 d=$2 w
  if [ -f "$BK/$a/FancyNpcs-config.yml" ]; then cp -p "$BK/$a/FancyNpcs-config.yml" "$d/$FANCY" && echo "  $a FancyNpcs config back"; fi
  if [ -f "$BK/$a/decor.json" ]; then w=$(isle_world "$d"); cp -p "$BK/$a/decor.json" "$w/decor.json" && echo "  $a decor.json back"; fi
}

# ---- Morningbell's ferry: two mooring lines (mmo-t). Rows of chain blocks become a bollard and a hanging line.
MOOR_Y=65
MOOR_ZS="90 94"
MOOR_X0=28          # the first cell off the pier's edge (the pier's last plank is x 27)
MOOR_X1=33
MOOR_AREA="24 88 34 96"
isle_world() { echo "$1/morningbell"; }
# isle_dim <server dir>: the dimension of the world morningbell (the main world's is minecraft:overworld)
isle_dim() {
  local lv
  lv=$(grep -E '^level-name=' "$1/server.properties" 2>/dev/null | head -1 | cut -d= -f2- | tr -d '\r')
  if [ "$lv" = morningbell ]; then echo minecraft:overworld; else echo minecraft:morningbell; fi
}
# moor_probe <server dir>: read only. Writes moorings.txt: one line "z x_hull" per line that is still chain (x_hull =
# the first cell after the chain, the ship's side), and prints what it found. Returns 1 when nothing can be said.
moor_probe() {
  local d=$1 D z x n r
  D=$(isle_dim "$d")
  : > "$ST/moorings.txt"
  rcon mmot "execute in $D run forceload add $MOOR_AREA" < /dev/null > /dev/null
  sleep 3
  r=$(rcon mmot "execute in $D if block 27 $((MOOR_Y - 1)) 90 minecraft:air" < /dev/null | head -1)
  case "$r" in *"not loaded"*|"") rcon mmot "execute in $D run forceload remove $MOOR_AREA" < /dev/null > /dev/null
    echo "moorings: the pier is not loaded right now ($D) - looked at again when mmo-t is up"; return 1 ;; esac
  for z in $MOOR_ZS; do
    n=0
    for x in $(seq $MOOR_X0 $MOOR_X1); do
      rcon mmot "execute in $D if block $x $MOOR_Y $z minecraft:chain[axis=x]" < /dev/null | grep -q 'Test passed' || break
      n=$((n + 1))
    done
    if [ "$n" -gt 0 ]; then
      if rcon mmot "execute in $D if block 27 $MOOR_Y $z #minecraft:replaceable" < /dev/null | grep -q 'Test passed' \
         || rcon mmot "execute in $D if block 27 $MOOR_Y $z minecraft:air" < /dev/null | grep -q 'Test passed'; then
        echo "$z $((MOOR_X0 + n))" >> "$ST/moorings.txt"
        echo "moorings: row z $z: $n chain blocks from x $MOOR_X0, the ship's side at x $((MOOR_X0 + n))"
      else
        echo "moorings: row z $z: $n chain blocks, but the pier's edge 27 $MOOR_Y $z is not free - left as it is"
      fi
    else
      echo "moorings: row z $z: no chain at x $MOOR_X0 (this round's already, or a hand edit) - left as it is"
    fi
  done
  rcon mmot "execute in $D run forceload remove $MOOR_AREA" < /dev/null > /dev/null
  return 0
}
# moor_cells <server dir> forward|back: the chain rows of moorings.txt to air (or back to chain), cell by cell, only
# where the cell still holds what the other side left
moor_cells() {
  local d=$1 dir=$2 D z xh x from to set=0 skip=0
  [ -s "$ST/moorings.txt" ] || { echo "  moorings: nothing to set"; return 0; }
  D=$(isle_dim "$d")
  if [ "$dir" = forward ]; then from='minecraft:chain[axis=x]'; to=minecraft:air; else from=minecraft:air; to='minecraft:chain[axis=x]'; fi
  rcon mmot "execute in $D run forceload add $MOOR_AREA" < /dev/null > /dev/null
  sleep 4
  while read -r z xh; do
    [ -n "$xh" ] || continue
    for x in $(seq $MOOR_X0 $((xh - 1))); do
      if rcon mmot "execute in $D if block $x $MOOR_Y $z $from" < /dev/null | grep -q 'Test passed'; then
        rcon mmot "execute in $D run setblock $x $MOOR_Y $z $to" < /dev/null > /dev/null; set=$((set + 1))
      else skip=$((skip + 1)); fi
    done
  done < "$ST/moorings.txt"
  rcon mmot "execute in $D run forceload remove $MOOR_AREA" < /dev/null > /dev/null
  echo "  moorings: $set cells set to ${to#minecraft:}, $skip left as they were"
}

# pack_restore: the served pack from before this round back over the served zip (the proxy notices within a minute)
pack_restore() {
  local f t live
  live=$(pack_file)
  f=$(cd "$BK/pack" 2>/dev/null && ls *.zip 2>/dev/null | head -1)
  [ -n "$f" ] && [ -n "$live" ] || { echo "!! no pack backup in $BK/pack or no pack.path"; return 1; }
  t="$live.thirdrun-tmp"
  cp -p "$BK/pack/$f" "$t" && mv -f "$t" "$live" || { echo "!! the old pack could not be put back"; return 1; }
  echo "  served pack back: sha1 $(sha1_of "$live" | cut -c1-8)"
}
