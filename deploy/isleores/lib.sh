# Mining Isle ore rework (2026-12-03): what go.sh, rollback.sh, stage.sh and waitdone.sh share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
A=mmor
# the four region files under the isle footprint (x -104..198, z 410..710)
REGIONS="r.-1.0.mca r.0.0.mca r.-1.1.mca r.0.1.mca"
MARK=.isle-ores-2026-12-03.done
shopt -s nullglob

dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
world_of() { local w; w=$(grep -E '^level-name=' "$1/server.properties" 2>/dev/null | cut -d= -f2 | tr -d '\r'); echo "${w:-world}"; }
java_all() {
  local x
  for x in $(pgrep -x java); do [ "$(readlink -f /proc/$x/cwd 2>/dev/null)" = "$1" ] && echo "$x"; done
}
java_of() { local x; x=$(java_all "$1" | head -1); [ -n "$x" ] && echo "$x"; }
short() { sha256sum < "$1" | cut -c1-8; }
rcon() { timeout 15 python3 "$OPS/ae-rcon.py" "$1" "$2" 2>&1 | sed 's/\xc2\xa7.//g; s/§.//g'; }
players() { rcon "$1" list | head -1 | cut -c1-120; }
count() { players "$1" | grep -oE '[0-9]+' | head -1; }
nodir() { sed -E 's#dir=[^ ]+ ?##'; }
san() {
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)]*[^ ,):]#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#:[0-9]{4,5}([^0-9]|$)#:<port>\1#g'
}
snap() { local L="$1/logs/latest.log"; echo "$(stat -c %i "$L" 2>/dev/null || echo 0) $(wc -l < "$L" 2>/dev/null || echo 0)"; }
boot_log() {
  local L="$1/logs/latest.log"
  [ -f "$L" ] || return 0
  if [ "$(stat -c %i "$L")" != "$2" ] || [ "$(wc -l < "$L")" -lt "$3" ]; then cat "$L"; else tail -n +"$(( $3 + 1 ))" "$L"; fi
}
wait_boot() {
  local end=$((SECONDS + $4))
  while (( SECONDS < end )); do
    boot_log "$1" "$2" "$3" | grep -q 'Done (' && return 0
    sleep 1
  done
  return 1
}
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
stop_server() {
  local i
  bash "$OPS/ae-stop.sh" "$1" 2>&1 | tail -1 | nodir
  for i in $(seq 1 90); do java_of "$2" >/dev/null || return 0; sleep 1; done
  return 1
}
wait_empty() {
  local empty=0 i n
  for i in $(seq 1 $(($2 * 3))); do
    n=$(count "$1"); n=${n:-x}
    if [ "$n" = 0 ]; then empty=$((empty + 1)); else empty=0; fi
    [ "$empty" -ge 3 ] && return 0
    sleep 20
  done
  return 1
}
# boot_check <dir> <inode> <lines>: BOOT_OK=1 when the boot logged Done and AetherionMining came up
boot_check() {
  local d=$1 B
  BOOT_OK=0
  wait_boot "$d" "$2" "$3" 240 || { echo "!! mmor: no Done ( within 240 s"; return 0; }
  sleep 8
  B=$(mktemp)
  boot_log "$d" "$2" "$3" > "$B"
  grep -E "Done \(" "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-160 | head -2
  echo "  ERROR/SEVERE: $(grep -cE '(ERROR|SEVERE)\]:' "$B"), chunk/region errors: $(grep -ciE 'chunk.*(corrupt|fail|error)|region.*(corrupt|error)|Couldn.t load chunk' "$B")"
  grep -iE 'chunk.*(corrupt|fail|error)|region.*(corrupt|error)|Couldn.t load chunk' "$B" | san | cut -c1-200 | head -5
  BOOT_OK=1
  grep -q "Enabling AetherionMining v" "$B" || { echo "!! AetherionMining was not enabled"; BOOT_OK=0; }
  rm -f "${B:?}"
}
