# Ground arrows on any flight of steps (2026-12-02 night): what go.sh, rollback.sh, stage.sh and waitdone.sh share.
# Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
CORE_JAR=AetherionCore-1.0.0.jar
# the order of the round: the game servers first, the hub last
NET="mmot mmor mmoi mmod mmoc mmom hub"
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
# the one jar of plugin $2 in server folder $1 (its file name), empty when there is none or more than one
jar_of() {
  local j c=0 f=""
  for j in "$1/plugins"/*.jar; do [ "$(plugname "$j")" = "$2" ] && { c=$((c + 1)); f=$(basename "$j"); }; done
  [ "$c" = 1 ] && echo "$f"
}
jar_count() {
  local j c=0
  for j in "$1/plugins"/*.jar; do [ "$(plugname "$j")" = "$2" ] && c=$((c + 1)); done
  echo "$c"
}
short() { sha256sum < "$1" | cut -c1-8; }
rcon() { timeout 15 python3 "$OPS/ae-rcon.py" "$1" "$2" 2>&1 | sed 's/\xc2\xa7.//g; s/§.//g'; }
players() { rcon "$1" list | head -1; }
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
  # a new inode, or the same inode with fewer lines (rotated and reused): the whole log is the new boot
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
# stop_server <alias> <dir>: ae-stop.sh (rcon stop; with players its countdown), then no java there within 60 s
stop_server() {
  local i
  bash "$OPS/ae-stop.sh" "$1" 2>&1 | tail -1 | nodir
  for i in $(seq 1 60); do java_of "$2" >/dev/null || return 0; sleep 1; done
  return 1
}
# restore <alias> <dir>: its old jars back from the backup (the server must be down)
restore() {
  local p="$2/plugins" f j plug
  [ -d "$BK/$1" ] || { echo "!! no backup in $BK/$1"; return 1; }
  for f in $(cd "$BK/$1" && ls *.jar 2>/dev/null); do
    plug=$(plugname "$BK/$1/$f")
    for j in "$p"/*.jar; do [ "$(plugname "$j")" = "$plug" ] && rm -f "$j"; done
    cp -p "$BK/$1/$f" "$p/$f"
    rm -f "$p/.paper-remapped/$f"
    echo "  $1/$f back ($(short "$p/$f"))"
  done
}
