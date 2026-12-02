# The first minutes on MMO-R (2026-12-02, PR #234): what go.sh, rollback.sh, stage.sh and waitdone.sh share.
# Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
ORDER="${ORDER:-mmot mmor mmoi mmod mmoc mmom}"
ALL_PLUGINS="AetherionItems AetherionQuests AetherMobs AetherionTutorial"
# what each backend gets: Items (camels out, the casino pages), Quests (the quest dialog) and AetherMobs (no camel
# pets) everywhere, the Tutorial (the arrival film, Temper takes iron) where it runs (mmo-t, mmo-r). Core, the hub
# and the proxy are not touched.
plugins_of() { case "$1" in mmot|mmor) echo "$ALL_PLUGINS" ;; *) echo "AetherionItems AetherionQuests AetherMobs" ;; esac; }
# Items of the console wipe round (main d2c6fdbc, 2026-12-02 ~19:50 CET): the sha256 (first 8) its staging folder
# recorded in jars.sha256
wipe_items() {
  local f
  for f in "$OPS"/staging/playerwipe-*/jars.sha256; do grep -E ' AetherionItems\.jar$' "$f" | cut -c1-8; done | sort -u | tr '\n' ' '
}
# the builds live before this round (sha256, first 8; PROJECT_STATE "Live plugin builds"): Items of the console wipe
# (or of the summit bell, dc617471, if that round never ran), Quests of the summit bell (14:15), AetherMobs of round
# 5 (11:21), Tutorial of the copper round (17:36)
before_of() {
  case "$1" in
    AetherionItems) echo "dc617471 $(wipe_items)" ;;
    AetherionQuests) echo "67b5c010" ;;
    AetherMobs) echo "781b8bcc" ;;
    AetherionTutorial) echo "87c5f495" ;;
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
  t="$live.mmorfix-tmp"
  cp -p "$BK/pack/$f" "$t" && mv -f "$t" "$live" || { echo "!! the old pack could not be put back"; return 1; }
  echo "  served pack back: sha1 $(sha1_of "$live" | cut -c1-8)"
}
