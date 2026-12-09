# The big mining design items (2026-12-09, PR 346): what go.sh, rollback.sh, stage.sh, prep.sh and waitdone.sh
# share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# the six MMO backends, then the hub (every one of them loads the Core: one place for each screen info)
ORDER="${ORDER:-mmot mmor mmoi mmod mmoc mmom hub}"
# every jar of this round; a server gets exactly those it already loads (never a plugin it does not run):
# Core on all seven, Items on the six MMO, Mining on mmo-t/r/c/m, Hub where it runs (mmo-r)
ALL_PLUGINS="AetherionCore AetherionItems AetherionMining AetherionHub"
# every backend the proxy sends players to (the network is empty when all of them are)
NET="mmot mmor mmoi mmod mmoc mmom hub"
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
  files_restore "$a" "$d"
  [ "$a" = "$ISLE_HOST" ] && isle_restore "$d"
  return 0
}

# ---- the Mining Isle (mmo-r's main world): the new stage goes in with swap.py while that backend is down
ISLE_HOST=mmor
ISLE_WORLD=world
ISLE_BK() { echo "$BK/isle"; }
# isle_files <server dir>: the files of the world the swap writes (the isle's region files, their entities and
# points of interest, the prop list)
isle_files() {
  local w="$1/$ISLE_WORLD" n side
  for n in $(cd "$ST/stage/region" && ls *.mca); do
    for side in region entities poi; do [ -f "$w/$side/$n" ] && echo "$w/$side/$n"; done
  done
  [ -f "$w/decor.json" ] && echo "$w/decor.json"
}
# isle_swap <server dir> [--apply]: swap.py's dry run, or the swap itself (server down). swap.py gives every file
# it writes the owner and mode of the file it replaces; that is checked here and put right if it did not hold
# (a file the server's user cannot write is a world that cannot be saved).
isle_swap() {
  local w="$1/$ISLE_WORLD" b f before rc; b=$(ISLE_BK)
  if [ "${2:-}" != --apply ]; then
    python3 "$ST/swap.py" --world "$w" --stage "$ST/stage" --backup "$b"
    return
  fi
  before=$(mktemp)
  isle_files "$1" | while read -r f; do echo "$(stat -c '%u:%g %a' "$f") $f"; done > "$before"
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
# isle_restore <server dir>: the isle's chunks and props from before the swap (server down); nothing to do when the
# swap never ran
isle_restore() {
  local w="$1/$ISLE_WORLD" b; b=$(ISLE_BK)
  [ -f "$b/swap-backup.json" ] || return 0
  python3 "$ST/swap.py" --world "$w" --backup "$b" --rollback 2>&1 | tail -1 | sed 's/^/  isle: /'
  mv "$b/swap-backup.json" "$b/swap-backup.rolled-back-$(date +%H%M%S).json"
}
# isle_fingerprint <server dir>: the sha256 of the isle's four region files as they lie in the world
isle_fingerprint() {
  local n
  for n in $(cd "$ST/stage/region" && ls *.mca); do
    [ -f "$1/$ISLE_WORLD/region/$n" ] && echo "$n $(short "$1/$ISLE_WORLD/region/$n")"
  done | tr '\n' ' '
}

# ---- the files this round patches: their copies from before lie in backups/<round>/<alias>/files
# The proxy's ViaVersion config (C2 / R26: "You are sending too many packets!" kicks after a client hitch).
VIA_CONF=plugins/viaversion/config.yml
# keep_file <alias> <dir> <path under the server dir>: one copy from before the round (the first copy wins)
keep_file() {
  local to="$BK/$1/files/$3"
  [ -f "$2/$3" ] || return 1
  [ -e "$to" ] && return 0
  mkdir -p "$(dirname "$to")" && cp -p "$2/$3" "$to"
}
# patch <alias> <dir> <what> <path under the server dir> [more args for files.py]: one of files.py's patches, with
# the copy from before; a file that is not as surveyed is left alone and the round goes on
patch() {
  local a=$1 d=$2 what=$3 rel=$4 out; shift 4
  [ -f "$d/$rel" ] || { echo "  $what: no $rel on $a - left out"; return 0; }
  out=$(python3 "$ST/files.py" "$what" "$d/$rel" "$@" --check 2>&1 | tail -1)
  case "$out" in
    *" TODO "*) keep_file "$a" "$d" "$rel" || { echo "  $what: no copy could be made - left out"; return 0; }
                python3 "$ST/files.py" "$what" "$d/$rel" "$@" 2>&1 | tail -1 | sed 's/^/  /' ;;
    *) echo "  $out" ;;
  esac
}
# files_restore <alias> <dir>: every file of that backend the round patched, back as it was
files_restore() {
  local a=$1 d=$2 f rel
  [ -d "$BK/$a/files" ] || return 0
  ( cd "$BK/$a/files" && find . -type f | sed 's#^\./##' ) | while read -r rel; do
    cp -p "$BK/$a/files/$rel" "$d/$rel" && echo "  $a $rel back"
  done
}

# pack_restore: the served pack from before this round back over the served zip (the proxy notices within a minute)
pack_restore() {
  local f t live
  live=$(pack_file)
  f=$(cd "$BK/pack" 2>/dev/null && ls *.zip 2>/dev/null | head -1)
  [ -n "$f" ] && [ -n "$live" ] || { echo "!! no pack backup in $BK/pack or no pack.path"; return 1; }
  t="$live.bigdesign-tmp"
  cp -p "$BK/pack/$f" "$t" && mv -f "$t" "$live" || { echo "!! the old pack could not be put back"; return 1; }
  echo "  served pack back: sha1 $(sha1_of "$live" | cut -c1-8)"
}

# ---- the proxy (only touched when the whole network has been empty for a minute)
# net_count: the players on every backend that runs (one that is down holds nobody); x when one does not answer
net_count() {
  local a d n sum=0
  for a in $NET; do
    d=$(dir_of "$a")
    [ -n "$d" ] && java_of "$d" >/dev/null || continue
    n=$(count "$a")
    [ -n "$n" ] || { echo x; return; }
    sum=$((sum + n))
  done
  echo "$sum"
}
# wait_net_empty <minutes>: 0 once the network showed 0 players three times in a row, 20 s apart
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
# stop_proxy: SIGTERM to every proxy java, then none left within 30 s
stop_proxy() {
  local i x
  for x in $(java_all "$PX"); do kill -15 "$x"; done
  for i in $(seq 1 30); do java_of "$PX" >/dev/null || return 0; sleep 1; done
  return 1
}
# proxy_up: starts the proxy, then (at most 90 s) Done in the new boot's log
proxy_up() {
  local i
  PX_SNAP=$(snap "$PX")
  echo "=== proxy start $(date +%T)"
  start_server proxy "$PX" || { echo "!! no proxy java after the start"; return 1; }
  for i in $(seq 1 45); do
    boot_log "$PX" $PX_SNAP | grep -q 'Done (' && return 0
    sleep 2
  done
  return 1
}
proxy_lines() {
  boot_log "$PX" $PX_SNAP | grep -E 'Booting up|Done \(|ViaVersion|ERROR|SEVERE|Exception|Caused by' \
    | san | cut -c1-200 | head -14
}
