# The Exile polished on the island itself (2026-12-10, PR 378): what go.sh, rollback.sh, stage.sh, prep.sh and
# waitdone.sh share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# the six MMO backends, then the hub (every one of them loads the Core). mmo-c first: it carries the Exile, and if
# its world patch does not go in, no other server has been touched yet.
ORDER="${ORDER:-mmoc mmot mmor mmoi mmod mmom hub}"
# the jars of this round; a server gets exactly those it already loads (never a plugin it does not run): the Core
# on all seven, Items on the six MMO backends. No BossEngine, no Quests, no pack.
ALL_PLUGINS="AetherionCore AetherionItems"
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
  if [ "$a" = "$EXILE_HOST" ]; then exile_restore "$d"; decor_restore "$d"; fi
  return 0
}

# ---- the Exile's world (mmo-c): the patch goes in with swap.py while that backend is down
EXILE_HOST=mmoc
EXILE_WORLD=aetherion_exile
exile_bk() { echo "$BK/world"; }
# exile_files <server dir>: the files of the world the swap writes (the patched region files and their poi files)
exile_files() {
  local w="$1/$EXILE_WORLD" n side
  for n in $(python3 -c 'import json,sys; print(" ".join(json.load(open(sys.argv[1]))["regions"]))' "$ST/stage/manifest.json"); do
    for side in region poi; do [ -f "$w/$side/$n" ] && echo "$w/$side/$n"; done
  done
}
# exile_swap <server dir> [--apply]: swap.py's dry run (read only), or the swap itself (server down). swap.py gives
# every file it writes the owner and mode of the file it replaces; that is checked here and put right if it did not
# hold (a file the server's user cannot write is a world that cannot be saved).
exile_swap() {
  local w="$1/$EXILE_WORLD" b f before rc; b=$(exile_bk)
  if [ "${2:-}" != --apply ]; then
    python3 "$ST/swap.py" --world "$w" --stage "$ST/stage" --backup "$b"
    return
  fi
  before=$(mktemp)
  exile_files "$1" | while read -r f; do echo "$(stat -c '%u:%g %a' "$f") $f"; done > "$before"
  mkdir -p "$b"
  python3 "$ST/swap.py" --world "$w" --stage "$ST/stage" --backup "$b" --apply; rc=$?
  while read -r own mode f; do
    [ -f "$f" ] || continue
    if [ "$(stat -c '%u:%g %a' "$f")" != "$own $mode" ]; then
      chown "$own" "$f" && chmod "$mode" "$f" && echo "owner and mode put right: ${f#$w/}"
    fi
  done < "$before"
  rm -f "$before"
  return $rc
}
# exile_restore <server dir>: the world's files from before the swap (server down); nothing to do when the swap
# never ran
exile_restore() {
  local w="$1/$EXILE_WORLD" b; b=$(exile_bk)
  [ -f "$b/swap-backup.json" ] || return 0
  python3 "$ST/swap.py" --world "$w" --backup "$b" --rollback 2>&1 | tail -1 | sed 's/^/  exile world: /'
  mv "$b/swap-backup.json" "$b/swap-backup.rolled-back-$(date +%H%M%S).json"
}
# exile_fingerprint <server dir>: the sha256 of the patched region files as they lie in the world
exile_fingerprint() {
  local f
  exile_files "$1" | grep '/region/' | while read -r f; do echo "$(basename "$f") $(short "$f")"; done | tr '\n' ' '
}

# ---- the Exile's props (mmo-c): decor.json in the world's folder (the Core's WorldDecor reads it when the world
# loads: bollards, benches, planters, the cog's and the customs lane's ropes). It goes in with the world patch and
# comes out with it.
decor_file() { echo "$1/$EXILE_WORLD/decor.json"; }
# decor_install <server dir>: the file that lies there (or the note that none did) into the backup, then the
# round's file in its place, owned like the world's level.dat (server down)
decor_install() {
  local f b ref; f=$(decor_file "$1"); b=$(exile_bk)
  mkdir -p "$b"
  if [ ! -e "$b/decor.was-there" ] && [ ! -e "$b/decor.was-absent" ]; then
    if [ -f "$f" ]; then cp -p "$f" "$b/decor.json.before" && touch "$b/decor.was-there"; else touch "$b/decor.was-absent"; fi
  fi
  ref="$1/$EXILE_WORLD/level.dat"; [ -e "$ref" ] || ref="$1/$EXILE_WORLD/region"
  cp "$ST/decor.json" "$f.tmp" && chown --reference="$ref" "$f.tmp" && chmod 644 "$f.tmp" && mv -f "$f.tmp" "$f" \
    && [ "$(full "$f")" = "$(full "$ST/decor.json")" ]
}
# decor_restore <server dir>: what was there before the round (server down); nothing to do when it never went in
decor_restore() {
  local f b; f=$(decor_file "$1"); b=$(exile_bk)
  if [ -e "$b/decor.was-there" ]; then
    cp -p "$b/decor.json.before" "$f" && echo "  exile props: the decor.json from before is back"
    mv "$b/decor.was-there" "$b/decor.rolled-back-$(date +%H%M%S)"
  elif [ -e "$b/decor.was-absent" ]; then
    rm -f "$f" && echo "  exile props: decor.json taken out again (there was none before)"
    mv "$b/decor.was-absent" "$b/decor.rolled-back-$(date +%H%M%S)"
  fi
}
