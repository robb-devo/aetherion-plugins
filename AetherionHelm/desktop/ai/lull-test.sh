#!/bin/bash
# lull-test.sh v1 - Lulls Testserver-Sandkasten auf Hetzner (Lullvane Bridge, Seite Lokal).
# Nur /opt/lull-tests, Ports 25600-25619, laeuft als User crafty mit RAM-Deckel, hoechstens 4 gleichzeitig.
# Die Live-Server (Proxy, Hub, mmo-*, Vanilla) fasst das nie an. Die Bridge spielt die Datei selbst ein (ssh stdin).
set -uo pipefail
BASE=/opt/lull-tests
PORTS_FROM=25600
PORTS_TO=25619
MAXRUN=4
J21=/usr/lib/jvm/java-21-openjdk-amd64/bin/java
J25=/usr/lib/jvm/temurin-25-jre-amd64/bin/java

cmd=${1:-list}
shift || true
fail() { echo "$*"; exit 2; }
name_ok() { [[ "${1:-}" =~ ^[a-z0-9][a-z0-9-]{1,30}$ ]] || fail "Name: nur a-z, 0-9 und -, 2 bis 31 Zeichen."; }
dir() { echo "$BASE/servers/$1"; }
unit() { echo "lull-test-$1"; }
running() { systemctl is-active --quiet "$(unit "$1")"; }
port_of() { grep -E '^server-port=' "$(dir "$1")/server.properties" 2>/dev/null | cut -d= -f2; }
ip() { hostname -I | awk '{print $1}'; }

case "$cmd" in
setup)
  mkdir -p "$BASE/servers"
  chown crafty:crafty "$BASE/servers"
  ufw allow $PORTS_FROM:$PORTS_TO/tcp comment 'Lull Testserver' >/dev/null && echo "Firewall: Ports $PORTS_FROM-$PORTS_TO offen."
  echo "Sandkasten bereit: $BASE"
  ;;
list)
  found=0
  for d in "$BASE"/servers/*/; do
    [ -d "$d" ] || continue
    found=1
    n=$(basename "$d")
    if running "$n"; then st=online; else st=aus; fi
    echo "$n | $(cat "$d/.lull-type" 2>/dev/null) | $(ip):$(port_of "$n") | $st | $(cat "$d/.lull-mem" 2>/dev/null) MB"
  done
  [ $found = 1 ] || echo "Keine Testserver auf Hetzner."
  ;;
create)
  name=${1:-}; type=${2:-paper}; mc=${3:-1.21.1}; mem=${4:-3072}
  name_ok "$name"
  [[ "$mc" =~ ^[0-9][0-9.a-z-]{1,15}$ ]] || fail "Version?"
  [[ "$mem" =~ ^[0-9]+$ ]] && [ "$mem" -ge 1024 ] && [ "$mem" -le 8192 ] || fail "RAM 1024 bis 8192 MB."
  d=$(dir "$name")
  [ -e "$d" ] && fail "Gibt es schon: $name"
  used=$(grep -hE '^server-port=' "$BASE"/servers/*/server.properties 2>/dev/null | cut -d= -f2)
  port=""
  for p in $(seq $PORTS_FROM $PORTS_TO); do
    echo "$used" | grep -qx "$p" && continue
    ss -ltn | grep -q ":$p " && continue
    port=$p
    break
  done
  [ -n "$port" ] || fail "Kein Port frei (25600-25619)."
  mkdir -p "$d/plugins"
  case "$type" in
  paper)
    url=$(curl -fsSL "https://fill.papermc.io/v3/projects/paper/versions/$mc/builds/latest" 2>/dev/null | python3 -c 'import sys,json;print(json.load(sys.stdin)["downloads"]["server:default"]["url"])' 2>/dev/null)
    if [ -z "$url" ]; then
      b=$(curl -fsSL "https://api.papermc.io/v2/projects/paper/versions/$mc/builds" | python3 -c 'import sys,json;b=json.load(sys.stdin)["builds"][-1];print(b["build"],b["downloads"]["application"]["name"])') || fail "Paper $mc nicht gefunden."
      url="https://api.papermc.io/v2/projects/paper/versions/$mc/builds/${b% *}/downloads/${b#* }"
    fi
    ;;
  vanilla)
    vurl=$(curl -fsSL https://piston-meta.mojang.com/mc/game/version_manifest_v2.json | python3 -c "import sys,json;m=json.load(sys.stdin);print(next(v['url'] for v in m['versions'] if v['id']=='$mc'))" 2>/dev/null) || fail "Vanilla $mc nicht gefunden."
    url=$(curl -fsSL "$vurl" | python3 -c 'import sys,json;print(json.load(sys.stdin)["downloads"]["server"]["url"])')
    ;;
  *) rm -rf "$d"; fail "Typ: paper oder vanilla." ;;
  esac
  curl -fsSL -o "$d/server.jar" "$url" || { rm -rf "$d"; fail "Download ging nicht: $url"; }
  echo "eula=true" >"$d/eula.txt"
  printf 'server-port=%s\nmotd=Lull Test: %s\nmax-players=5\ngamemode=creative\ndifficulty=easy\nonline-mode=true\nenable-command-block=true\nview-distance=8\nsimulation-distance=6\nspawn-protection=0\n' "$port" "$name" >"$d/server.properties"
  echo "$type $mc" >"$d/.lull-type"
  echo "$mem" >"$d/.lull-mem"
  chown -R crafty:crafty "$d"
  echo "Angelegt: $name ($type $mc, $mem MB). Adresse: $(ip):$port"
  ;;
start)
  name=${1:-}; name_ok "$name"; d=$(dir "$name")
  [ -d "$d" ] || fail "Gibt es nicht: $name"
  running "$name" && { echo "Laeuft schon: $(ip):$(port_of "$name")"; exit 0; }
  n=$(systemctl list-units --type=service --state=active 'lull-test-*' --no-legend | wc -l)
  [ "$n" -ge $MAXRUN ] && fail "Schon $MAXRUN Testserver an. Erst einen stoppen."
  mem=$(cat "$d/.lull-mem" 2>/dev/null || echo 3072)
  mc=$(cut -d' ' -f2 "$d/.lull-type")
  java=$J21
  [[ "$mc" =~ ^2[0-9]\. ]] && java=$J25
  rm -f "$d/.console"
  mkfifo "$d/.console"
  chown crafty:crafty "$d/.console"
  systemd-run --quiet --unit="$(unit "$name")" --uid=crafty --gid=crafty --working-directory="$d" --collect \
    -p MemoryMax=$((mem + 1024))M -p CPUQuota=400% \
    /bin/bash -c "exec 3<>.console; exec $java -Xms512M -Xmx${mem}M -jar server.jar nogui <.console" || fail "Start ging nicht."
  echo "Startet: $name, Adresse $(ip):$(port_of "$name")"
  ;;
stop)
  name=${1:-}; name_ok "$name"
  running "$name" || { echo "Ist schon aus: $name"; exit 0; }
  echo stop >"$(dir "$name")/.console" 2>/dev/null || true
  for _ in $(seq 1 40); do running "$name" || break; sleep 1; done
  running "$name" && systemctl stop "$(unit "$name")"
  echo "Gestoppt: $name"
  ;;
cmd)
  name=${1:-}; shift || true; name_ok "$name"
  running "$name" || fail "Ist aus: $name"
  echo "$*" >"$(dir "$name")/.console"
  sleep 2
  tail -n 10 "$(dir "$name")/logs/latest.log"
  ;;
logs)
  name=${1:-}; n=${2:-80}; name_ok "$name"
  [[ "$n" =~ ^[0-9]+$ ]] || n=80
  if [ -f "$(dir "$name")/logs/latest.log" ]; then tail -n "$n" "$(dir "$name")/logs/latest.log"; else journalctl -u "$(unit "$name")" -n "$n" --no-pager; fi
  ;;
install)
  name=${1:-}; file=${2:-}; name_ok "$name"
  [[ "$file" =~ ^[A-Za-z0-9._-]+\.jar$ ]] || fail "Dateiname der Jar?"
  [ -d "$(dir "$name")/plugins" ] || fail "Gibt es nicht: $name"
  cat >"$(dir "$name")/plugins/$file"
  chown crafty:crafty "$(dir "$name")/plugins/$file"
  echo "Installiert: plugins/$file ($(stat -c %s "$(dir "$name")/plugins/$file") Bytes). Neu starten, damit es laedt."
  ;;
delete)
  name=${1:-}; name_ok "$name"
  [ -d "$(dir "$name")" ] || fail "Gibt es nicht: $name"
  running "$name" && systemctl stop "$(unit "$name")"
  rm -rf --one-file-system "$(dir "$name")"
  echo "Geloescht: $name"
  ;;
*) fail "list | create <name> [paper|vanilla] [version] [MB] | start | stop | cmd <name> <befehl> | logs <name> [n] | install <name> <datei.jar> | delete | setup" ;;
esac
