# Round exileroad (2026-12-11, PR 384): the Exile's red thread, the vial circles, the Hollow Sun's way, the combat
# feel, the altar arena on mmo-r, the Pathwarden. What go.sh, rollback.sh, stage.sh, prep.sh and waitdone.sh share.
# Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# mmo-c first (the Exile's world patch), mmo-r second (the altar arena's patch): if a world does not go in, few or no
# other servers have been touched. Then the other four MMO backends, the hub last.
ORDER="${ORDER:-mmoc mmor mmot mmoi mmod mmom hub}"
# the jars of this round; a server gets exactly those it already loads (never a plugin it does not run): the Core on
# all seven, Items and Quests on the six MMO backends, BossEngine where it runs (hub, mmo-t/r/d/c).
ALL_PLUGINS="AetherionCore AetherionItems AetherionQuests BossEngine"
shopt -s nullglob

dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
# plugins_of <alias>: the round's plugins this backend already loads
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
  for x in $(pgrep -f 'java.*(paper|velocity)\.jar'); do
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
  world_restore "$a" "$d"
  return 0
}


# ---- the two world patches: <alias> -> its world folder and the patch in this bundle. Each goes in with swap.py
# while that backend is down for its jars, backup first; it comes out together with the jars.
#   mmoc  aetherion_exile  exile/   the Hollow Sun's way: stair and rim walk (647 cells in 6 chunks)
#   mmor  world            arena/   the powder altar's arena (1,245 cells in 6 chunks)
WORLD_HOSTS="mmoc mmor"
world_name() { case "$1" in mmoc) echo aetherion_exile ;; mmor) echo world ;; esac; }
world_stage() { case "$1" in mmoc) echo "$ST/exile" ;; mmor) echo "$ST/arena" ;; esac; }
world_cells() { case "$1" in mmoc) echo 647 ;; mmor) echo 1245 ;; esac; }
has_world() { case " $WORLD_HOSTS " in *" $1 "*) return 0 ;; esac; return 1; }
world_bk() { echo "$BK/world-$1"; }
# world_files <alias> <server dir>: the files the swap writes (the patched region files and their poi files)
world_files() {
  local w n side; w="$2/$(world_name "$1")"
  for n in $(python3 -c 'import json,sys; print(" ".join(json.load(open(sys.argv[1]))["regions"]))' "$(world_stage "$1")/manifest.json"); do
    for side in region poi; do [ -f "$w/$side/$n" ] && echo "$w/$side/$n"; done
  done
}
# world_swap <alias> <server dir> [--apply]: swap.py's dry run (read only), or the swap itself (server down). The
# owner and mode of every file it writes are checked afterwards and put right if they did not hold.
world_swap() {
  local a=$1 w b f before rc; w="$2/$(world_name "$a")"; b=$(world_bk "$a")
  if [ "${3:-}" != --apply ]; then
    python3 "$ST/swap.py" --world "$w" --stage "$(world_stage "$a")" --backup "$b"
    return
  fi
  before=$(mktemp)
  world_files "$a" "$2" | while read -r f; do echo "$(stat -c '%u:%g %a' "$f") $f"; done > "$before"
  mkdir -p "$b"
  python3 "$ST/swap.py" --world "$w" --stage "$(world_stage "$a")" --backup "$b" --apply; rc=$?
  while read -r own mode f; do
    [ -f "$f" ] || continue
    if [ "$(stat -c '%u:%g %a' "$f")" != "$own $mode" ]; then
      chown "$own" "$f" && chmod "$mode" "$f" && echo "owner and mode put right: ${f#$w/}"
    fi
  done < "$before"
  rm -f "$before"
  return $rc
}
# world_restore <alias> <server dir>: the world's files from before the swap (server down); nothing to do when this
# server has no patch or the swap never ran
world_restore() {
  local a=$1 w b
  has_world "$a" || return 0
  w="$2/$(world_name "$a")"; b=$(world_bk "$a")
  [ -f "$b/swap-backup.json" ] || return 0
  python3 "$ST/swap.py" --world "$w" --backup "$b" --rollback 2>&1 | tail -1 | sed "s/^/  $a world: /"
  mv "$b/swap-backup.json" "$b/swap-backup.rolled-back-$(date +%H%M%S).json"
}
# world_fingerprint <alias> <server dir>: the sha256 of the patched region files as they lie in the world
world_fingerprint() {
  local f
  world_files "$1" "$2" | grep '/region/' | while read -r f; do echo "$(basename "$f") $(short "$f")"; done | tr '\n' ' '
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

# pack_restore: the served pack from before this round back over the served zip (the proxy notices within a minute)
pack_restore() {
  local f t live
  live=$(pack_file)
  f=$(cd "$BK/pack" 2>/dev/null && ls *.zip 2>/dev/null | head -1)
  [ -n "$f" ] && [ -n "$live" ] || { echo "!! no pack backup in $BK/pack or no pack.path"; return 1; }
  t="$live.$NAME-tmp"
  cp -p "$BK/pack/$f" "$t" && mv -f "$t" "$live" || { echo "!! the old pack could not be put back"; return 1; }
  echo "  served pack back: sha1 $(sha1_of "$live" | cut -c1-8)"
}
