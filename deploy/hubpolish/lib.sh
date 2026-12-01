# The hub polish round of 2026-12-01: what go.sh, rollback.sh, stage.sh and waitdone.sh share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
NET="hub mmor mmot mmoi mmoc mmod mmom"
PIT_JAR=AetherionPit-1.0.0.jar
PX_JAR=AetherionProxy-1.0.0.jar
MUSIC_DP=aetherion_hub_music.zip
HUB=$(readlink -f "$(ae_resolve hub 2>/dev/null)" 2>/dev/null)
PX=$(readlink -f "$(ae_resolve proxy 2>/dev/null)" 2>/dev/null)
shopt -s nullglob

# the hub's world folder name (server.properties level-name, default world) and its data pack folder
hub_level() { local l; l=$(grep -E '^level-name=' "$HUB/server.properties" 2>/dev/null | head -1 | cut -d= -f2- | tr -d '\r'); echo "${l:-world}"; }
hub_dp() { echo "$HUB/$(hub_level)/datapacks"; }
# the served pack: its file on disk (pack.path, from the PC's ops docs) and the url the proxy hands out
pack_file() { [ -s "$ST/pack.path" ] && readlink -f "$(head -1 "$ST/pack.path" | tr -d '\r')"; }
pack_url() {
  local f; f=$(ls "$PX"/plugins/*/pack.properties 2>/dev/null | head -1)
  [ -n "$f" ] && grep -E '^url=' "$f" | head -1 | cut -d= -f2- | sed 's/\\//g' | tr -d '\r'
}
sha1_of() { sha1sum < "$1" | cut -c1-40; }
# the sha1 of the served zip the PC built served.zip from (live.sha1): a swap only over exactly that zip
live_sha1() { [ -s "$ST/live.sha1" ] && head -1 "$ST/live.sha1" | tr -d '\r\n ' | tr 'A-F' 'a-f' | cut -c1-40; }
url_sha1() { curl -sfL -m 40 "$1" 2>/dev/null | sha1sum | cut -c1-40; }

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
velocity_id() {
  python3 -c '
import sys, zipfile, json
try:
    print(json.loads(zipfile.ZipFile(sys.argv[1]).read("velocity-plugin.json").decode("utf-8")).get("id", ""))
except Exception:
    print("")' "$1"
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
  if [ "$(stat -c %i "$L")" != "$2" ]; then cat "$L"; else tail -n +"$(( $3 + 1 ))" "$L"; fi
}
# wait_boot <dir> <inode> <lines> <seconds>: the boot since that snap logged Done (Paper and Velocity alike)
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
# stop_hub: ae-stop.sh (rcon stop; with players its countdown), then no hub java within 60 s
stop_hub() {
  local i
  bash "$OPS/ae-stop.sh" hub 2>&1 | tail -1 | nodir
  for i in $(seq 1 60); do java_of "$HUB" >/dev/null || return 0; sleep 1; done
  return 1
}
# stop_proxy: SIGTERM to every proxy java (ae_pid can name the bash wrapper; and on 2026-11-29 two ran at once),
# then none left within 30 s
stop_proxy() {
  local i x
  for x in $(java_all "$PX"); do kill -15 "$x"; done
  for i in $(seq 1 30); do java_of "$PX" >/dev/null || return 0; sleep 1; done
  return 1
}
# proxy_up <pattern>: starts the proxy, then (at most 90 s) Done and <pattern> in the new boot's log
proxy_up() {
  local i
  PX_SNAP=$(snap "$PX")
  echo "=== proxy start $(date +%T)"
  start_server proxy "$PX" || { echo "!! no proxy java after the start"; return 1; }
  echo "proxy java=$(java_all "$PX" | tr '\n' ' ')"
  for i in $(seq 1 45); do
    if boot_log "$PX" $PX_SNAP | grep -q 'Done (' && boot_log "$PX" $PX_SNAP | grep -q -- "$1"; then return 0; fi
    sleep 2
  done
  return 1
}
proxy_lines() {
  boot_log "$PX" $PX_SNAP | grep -E 'Booting up|Done \(|aetherion-proxy|ERROR|SEVERE|Exception|Caused by' \
    | san | cut -c1-220 | head -20
}
# hub_restore: the hub's old AetherionPit jar and TAB files back from the backup (the hub must be down)
hub_restore() {
  local p="$HUB/plugins" f j
  f=$(cd "$BK/hub" 2>/dev/null && ls *.jar 2>/dev/null | head -1)
  [ -n "$f" ] || { echo "!! no AetherionPit jar in the backup $BK/hub"; return 1; }
  for j in "$p"/*.jar; do [ "$(plugname "$j")" = AetherionPit ] && rm -f "$j"; done
  cp -p "$BK/hub/$f" "$p/$f"
  rm -f "$p/.paper-remapped/$f"
  [ -f "$BK/hub/TAB/config.yml" ] && cp -p "$BK/hub/TAB/config.yml" "$p/TAB/config.yml"
  [ -f "$BK/hub/TAB/groups.yml" ] && cp -p "$BK/hub/TAB/groups.yml" "$p/TAB/groups.yml"
  [ -f "$BK/hub/AetherionCore-config.yml" ] && cp -p "$BK/hub/AetherionCore-config.yml" "$p/AetherionCore/config.yml"
  # the hub music data pack did not exist before this round (go.sh checks that), so going back removes it
  rm -f "$(hub_dp)/$MUSIC_DP"
  echo "  hub/$f back ($(short "$p/$f")), TAB config.yml and groups.yml and AetherionCore config.yml back, hub music data pack removed"
}
# pack_restore: the served pack from before this round back over the served zip (the proxy notices within a minute)
pack_restore() {
  local f t live
  live=$(pack_file)
  f=$(cd "$BK/pack" 2>/dev/null && ls *.zip 2>/dev/null | head -1)
  [ -n "$f" ] && [ -n "$live" ] || { echo "!! no pack backup in $BK/pack or no pack.path"; return 1; }
  t="$live.hubpolish-tmp"
  cp -p "$BK/pack/$f" "$t" && mv -f "$t" "$live" || { echo "!! the old pack could not be put back"; return 1; }
  echo "  served pack back: sha1 $(sha1_of "$live" | cut -c1-8)"
}
# proxy_restore: the proxy's old AetherionProxy jar back from the backup (the proxy must be down)
proxy_restore() {
  local p="$PX/plugins" f j
  f=$(cd "$BK/proxy" 2>/dev/null && ls *.jar 2>/dev/null | head -1)
  [ -n "$f" ] || { echo "!! no AetherionProxy jar in the backup $BK/proxy"; return 1; }
  for j in "$p"/*.jar; do [ "$(velocity_id "$j")" = aetherion-proxy ] && rm -f "$j"; done
  cp -p "$BK/proxy/$f" "$p/$f"
  echo "  proxy/$f back ($(short "$p/$f"))"
}
