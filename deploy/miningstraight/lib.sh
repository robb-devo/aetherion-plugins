# The mining road straight down (2026-12-09 evening, PR 351): what go.sh, rollback.sh, stage.sh, prep.sh and
# waitdone.sh share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# the six MMO backends, then the hub (every one of them loads the Core: one place for each screen info)
ORDER="${ORDER:-mmot mmor mmoi mmod mmoc mmom hub}"
# every jar of this round; a server gets exactly those it already loads (never a plugin it does not run):
# Core on all seven, Quests on the six MMO, Mining on mmo-t/r/c/m
ALL_PLUGINS="AetherionCore AetherionQuests AetherionMining"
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

PX=$(dir_of proxy)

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
  return 0
}

# ---- files this round patches: their copies from before lie in backups/<round>/<alias>/files
# keep_file <alias> <dir> <path under the server dir>: one copy from before the round (the first copy wins)
keep_file() {
  local to="$BK/$1/files/$3"
  [ -f "$2/$3" ] || return 1
  [ -e "$to" ] && return 0
  mkdir -p "$(dirname "$to")" && cp -p "$2/$3" "$to"
}
LULL_YML=plugins/AetherionMining/lullveins.yml
# lull_state <dir>: open | closed | none (no file) | ? (no top-level open: line)
lull_state() {
  local f="$1/$LULL_YML" v
  [ -f "$f" ] || { echo none; return; }
  v=$(grep -E '^open:[[:space:]]*' "$f" | head -1 | sed -E 's/^open:[[:space:]]*//; s/[[:space:]]*(#.*)?$//' | tr -d '\r\042\047')
  case "$v" in true) echo open ;; false) echo closed ;; *) echo "?" ;; esac
}
# lull_open <alias> <dir>: the Lullveins open for players (top-level open: false -> true), with the copy from before;
# the rest of the file stays as it is. Only while the server is down (the plugin reads the file at its start).
lull_open() {
  local a=$1 d=$2 f="$2/$LULL_YML" st
  st=$(lull_state "$d")
  case "$st" in
    open) echo "  lullveins.yml: open already"; return 0 ;;
    none) echo "  lullveins.yml: none on $a (the plugin writes it with open: true at its start)"; return 0 ;;
    "?") echo "!! lullveins.yml on $a has no plain top-level open: line - left alone"; return 1 ;;
  esac
  keep_file "$a" "$d" "$LULL_YML" || { echo "!! lullveins.yml on $a: no copy could be made - left alone"; return 1; }
  sed -i -E '0,/^open:[[:space:]]*false/s//open: true/' "$f"
  chown --reference="$BK/$a/files/$LULL_YML" "$f"; chmod --reference="$BK/$a/files/$LULL_YML" "$f"
  [ "$(lull_state "$d")" = open ] && echo "  lullveins.yml: open: false -> true" || { echo "!! lullveins.yml on $a still not open"; return 1; }
}
# files_restore <alias> <dir>: every file of that backend the round patched, back as it was
files_restore() {
  local a=$1 d=$2 f rel
  [ -d "$BK/$a/files" ] || return 0
  ( cd "$BK/$a/files" && find . -type f | sed 's#^\./##' ) | while read -r rel; do
    cp -p "$BK/$a/files/$rel" "$d/$rel" && echo "  $a $rel back"
  done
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
