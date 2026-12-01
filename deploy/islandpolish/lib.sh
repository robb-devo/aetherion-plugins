# The private island round of 2026-12-01 (AetherionGuilds on mmo-i only): what go.sh, rollback.sh, stage.sh and
# waitdone.sh share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
SRV=mmoi
PLUGIN=AetherionGuilds
JAR=AetherionGuilds-1.0.0.jar
# every game backend: the preflight makes sure no other one loads Guilds (it is parked on mmo-r and mmo-d)
NET="hub mmor mmot mmoi mmoc mmod mmom"
D=$(readlink -f "$(ae_resolve "$SRV" 2>/dev/null)" 2>/dev/null)
STARTERS="starter_grove starter_quarry starter_tide"
shopt -s nullglob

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
# guilds_jars <server dir>: the jars directly in its plugins folder that are AetherionGuilds (the ones Paper loads)
guilds_jars() { local j; for j in "$1"/plugins/*.jar; do [ "$(plugname "$j")" = "$PLUGIN" ] && basename "$j"; done; }
short() { sha256sum < "$1" | cut -c1-8; }
full() { sha256sum < "$1" | cut -c1-64; }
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
  if [ "$(stat -c %i "$L")" != "$2" ]; then cat "$L"; else tail -n +"$(( $3 + 1 ))" "$L"; fi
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
# start_srv: ae-start.sh, then its java within 20 s (a stale bash wrapper is removed once)
start_srv() {
  local i x
  bash "$OPS/ae-start.sh" "$SRV" 2>&1 | tail -1 | nodir
  for i in $(seq 1 20); do java_of "$D" >/dev/null && return 0; sleep 1; done
  echo "no java for $SRV after 20 s - removing a stale wrapper, starting again"
  for x in $(pgrep -f 'java.*(paper|velocity)\.jar'); do
    [ "$(readlink -f /proc/$x/cwd 2>/dev/null)" = "$D" ] && [ "$(ps -o comm= -p "$x")" != java ] \
      && { echo "  kill stale $x ($(ps -o comm= -p "$x"))"; kill "$x"; }
  done
  sleep 2
  bash "$OPS/ae-start.sh" "$SRV" 2>&1 | tail -1 | nodir
  for i in $(seq 1 20); do java_of "$D" >/dev/null && return 0; sleep 1; done
  return 1
}
# stop_srv: ae-stop.sh (rcon stop), then no java of mmo-i within 90 s
stop_srv() {
  local i
  bash "$OPS/ae-stop.sh" "$SRV" 2>&1 | tail -1 | nodir
  for i in $(seq 1 90); do java_of "$D" >/dev/null || return 0; sleep 1; done
  return 1
}
# starter_sum <file>: its sha256, or "none"
starter_sum() { if [ -f "$1" ]; then full "$1"; else echo none; fi; }
# bundled_sum <jar> <id>: the sha256 of the template the jar carries (templates/<id>.schem), or "none"
bundled_sum() {
  python3 -c '
import sys, zipfile, hashlib
try:
    print(hashlib.sha256(zipfile.ZipFile(sys.argv[1]).read("templates/" + sys.argv[2] + ".schem")).hexdigest())
except Exception:
    print("none")' "$1" "$2"
}
# jar_restore: the old Guilds jar from the backup back in place, every other Guilds jar out (mmo-i must be down)
jar_restore() {
  local p="$D/plugins" f j
  f=$(cd "$BK" 2>/dev/null && ls *.jar 2>/dev/null | head -1)
  [ -n "$f" ] || { echo "!! no Guilds jar in the backup $BK"; return 1; }
  for j in $(guilds_jars "$D"); do rm -f "$p/$j"; rm -f "$p/.paper-remapped/$j"; done
  cp -p "$BK/$f" "$p/$f"
  rm -f "$p/.paper-remapped/$f"
  echo "  $SRV/$f back ($(short "$p/$f"))"
}
# data_restore: plugins/AetherionGuilds as it was at the swap (mmo-i must be down); the new one is kept beside the
# backup as guilds-data-after.tgz
data_restore() {
  local p="$D/plugins"
  [ -s "$BK/guilds-data.tgz" ] || { echo "!! no data backup $BK/guilds-data.tgz"; return 1; }
  tar -czf "$BK/guilds-data-after.tgz" -C "$p" AetherionGuilds 2>/dev/null
  rm -rf "$p/AetherionGuilds.rollback-tmp"
  mv "$p/AetherionGuilds" "$p/AetherionGuilds.rollback-tmp" || { echo "!! could not move the data folder aside"; return 1; }
  if tar -xzpf "$BK/guilds-data.tgz" -C "$p"; then
    rm -rf "$p/AetherionGuilds.rollback-tmp"
    echo "  plugins/AetherionGuilds back as it was at the swap (the newer one: guilds-data-after.tgz)"
  else
    rm -rf "$p/AetherionGuilds"; mv "$p/AetherionGuilds.rollback-tmp" "$p/AetherionGuilds"
    echo "!! the data backup could not be unpacked - the data folder stays as it was"; return 1
  fi
}
