#!/bin/bash
# Lullvane title panorama (2026-12-01). Run on the game server box:
#   ssh <alias> LV_PANO_PACK_DIR=<folder of the served pack zips> bash -s < lv-pano.sh
# (the folder is an ops detail, see aetherion-ops; without it the tutorial rig's copy of the pack is used)
#
# Makes a private copy of the live hub (own folder /root/lv-pano, own ports 25641/25642, own display :93; it never
# touches the live hub or the hub5/tutorial rigs), starts a real vanilla 1.21.1 client (the tutorial rig's client
# files, software GL) with the served Lullvane pack, and takes six 90-degree square faces per camera spot: the cube
# map the title screen turns. Then it stops everything, deletes the copy and leaves /root/lv-pano/shots.tgz.
# Faces follow Minecraft's panorama order: 0 front, 1 right (+90), 2 back, 3 left (-90), 4 up, 5 down.
set -u
. /root/aetherion-ops/ae-lib.sh
H=$(ae_resolve hub)
ST=/root/lv-pano
T=/root/lv-pano/server
GAME=/root/lv-pano/game
SHOTS=/root/lv-pano/shots
LIB=/root/tut-stage/client
JAVA=/usr/lib/jvm/java-21-openjdk-amd64/bin/java
PORT=25641
RPORT=25642
export DISPLAY=:93
NAME=PanoCam
SIZE=${LV_PANO_SIZE:-2048}

say() { echo "[lv-pano $(date +%H:%M:%S)] $*"; }
die() { say "FAILED: $*"; cleanup; exit 1; }

rc() {  # rc "command" ...  (own small RCON client: password in $T/rcon.pw)
  python3 - "$RPORT" "$T/rcon.pw" "$@" <<'PY'
import socket, struct, sys
port, pwfile, cmds = int(sys.argv[1]), sys.argv[2], sys.argv[3:]
pw = open(pwfile).read().strip()
s = socket.create_connection(("127.0.0.1", port), timeout=10)
def send(i, t, body):
    data = struct.pack("<ii", i, t) + body.encode("utf-8") + b"\x00\x00"
    s.sendall(struct.pack("<i", len(data)) + data)
def recv():
    raw = b""
    while len(raw) < 4: raw += s.recv(4 - len(raw))
    n = struct.unpack("<i", raw)[0]; data = b""
    while len(data) < n: data += s.recv(n - len(data))
    i, t = struct.unpack("<ii", data[:8]); return i, data[8:-2].decode("utf-8", "replace")
send(1, 3, pw); i, _ = recv()
if i == -1: print("rcon auth failed"); sys.exit(1)
for k, c in enumerate(cmds):
    send(10 + k, 2, c); _, out = recv(); print(out)
PY
}

client_alive() { [ -f "$ST/client.pid" ] && kill -0 "$(cat "$ST/client.pid")" 2>/dev/null; }

cleanup() {
  client_alive && kill "$(cat "$ST/client.pid")" 2>/dev/null
  sleep 2
  pkill -f "Xvfb :93" 2>/dev/null
  if [ -f "$T/test.pid" ] && kill -0 "$(cat "$T/test.pid")" 2>/dev/null; then
    kill "$(cat "$T/test.pid")"
    for i in $(seq 1 40); do kill -0 "$(cat "$T/test.pid")" 2>/dev/null || break; sleep 1; done
    kill -9 "$(cat "$T/test.pid")" 2>/dev/null
  fi
  # belt and braces: any java still running inside the copy's folder (never a live server: those run elsewhere)
  for p in $(pgrep -f 'paper.jar nogui'); do
    case "$(readlink "/proc/$p/cwd" 2>/dev/null)" in
      /root/lv-pano/server*) kill -9 "$p" 2>/dev/null ;;
    esac
  done
  rm -rf /root/lv-pano/server /root/lv-pano/game
}

snap() {  # snap NAME: F2, wait for the file, move it to shots/NAME.png
  local before latest a b
  before=$(ls "$GAME/screenshots" 2>/dev/null | wc -l)
  xdotool key F2
  latest=""
  for i in $(seq 1 120); do
    if [ "$(ls "$GAME/screenshots" 2>/dev/null | wc -l)" -gt "$before" ]; then
      latest=$(ls -t "$GAME"/screenshots/*.png | head -1)
      a=$(stat -c %s "$latest"); sleep 0.8; b=$(stat -c %s "$latest")
      [ "$a" -gt 0 ] && [ "$a" = "$b" ] && break
    fi
    sleep 0.5
  done
  [ -n "$latest" ] && mv "$latest" "$SHOTS/$1.png" && echo "  $1.png $(stat -c %s "$SHOTS/$1.png")"
}

look() { rc "minecraft:tp $NAME $1 $2 $3 $4 $5" >/dev/null; }

cube() {  # cube NAME x y z yaw0: warm every direction once, then take the six faces
  local n=$1 x=$2 y=$3 z=$4 w=$5
  local yaws=("$w" "$(( (w + 90) % 360 ))" "$(( (w + 180) % 360 ))" "$(( (w + 270) % 360 ))" "$w" "$w")
  local pitches=(0 0 0 0 -90 90)
  say "spot $n at $x $y $z, front yaw $w"
  for k in 0 1 2 3 4 5; do look "$x" "$y" "$z" "${yaws[$k]}" "${pitches[$k]}"; sleep 7; done
  for k in 0 1 2 3 4 5; do look "$x" "$y" "$z" "${yaws[$k]}" "${pitches[$k]}"; sleep 5; snap "${n}_${k}"; done
}

# ---- checks (and a way out: whatever ends this script - done, error, a dropped ssh - stops the copy and the client)
trap 'cleanup' EXIT
trap 'exit 1' HUP INT TERM
[ -d "$H/world" ] || { say "FAILED: live hub not found"; exit 1; }
[ -f "$LIB/classpath.txt" ] && [ -f "$LIB/launch.json" ] || { say "FAILED: client files missing in $LIB"; exit 1; }
command -v Xvfb >/dev/null && command -v xdotool >/dev/null || { say "FAILED: Xvfb/xdotool missing"; exit 1; }
if ss -ltn | grep -qE ":($PORT|$RPORT)\b"; then say "FAILED: port $PORT or $RPORT in use"; exit 1; fi
pgrep -f "Xvfb :93" >/dev/null && { say "FAILED: display :93 in use"; exit 1; }
cleanup
mkdir -p "$T" "$GAME/resourcepacks" "$SHOTS" "$ST/shared/transfer" "$ST/shared/lang"
find /root/lv-pano/shots -maxdepth 1 -name '*.png' -delete
rm -f /root/lv-pano/shots.tgz

# ---- the private hub copy (like hub5 mkstage.sh live)
say "copying the live hub"
rsync -a --exclude='/world*' --exclude='/aether_*' --exclude='/helios_requiem' --exclude='/logs' --exclude='/crash-reports' \
  --exclude='/*.tgz' --exclude='/*.zip' --exclude='/playerdata-keep' --exclude='/plugins/.paper-remapped' \
  --exclude='/plugins/_deploy-bak' --exclude='/plugins/_disabled_not_for_hub' --exclude='*.bak*' --exclude='*.broken*' \
  --exclude='*.disabled*' "$H"/ "$T"/
rm -rf /root/lv-pano/server/plugins/AetherionHelm /root/lv-pano/server/plugins/AetherionHelm.jar /root/lv-pano/server/plugins/FancyAnalytics
mkdir -p "$T/world"
rsync -a --exclude='session.lock' "$H"/world/ "$T"/world/
rm -rf /root/lv-pano/server/world/playerdata /root/lv-pano/server/world/advancements /root/lv-pano/server/world/stats
PW=$(head -c 18 /dev/urandom | base64 | tr -dc A-Za-z0-9 | head -c 20); echo "$PW" > "$T/rcon.pw"; chmod 600 "$T/rcon.pw"
python3 - "$T" "$PW" "$ST" "$NAME" <<'PY'
import re, sys, os, uuid, hashlib
T, pw, ST, name = sys.argv[1:5]
def setk(s, k, v):
    line = k + "=" + v
    pat = re.compile(r"^" + re.escape(k) + r"=.*$", re.M)
    return pat.sub(lambda m: line, s) if pat.search(s) else s.rstrip("\n") + "\n" + line + "\n"
p = T + "/server.properties"; s = open(p).read()
for k, v in [("server-port", "25641"), ("server-ip", "127.0.0.1"), ("enable-rcon", "true"), ("rcon.port", "25642"),
             ("rcon.password", pw), ("online-mode", "false"), ("resource-pack", ""), ("resource-pack-sha1", ""),
             ("require-resource-pack", "false"), ("max-players", "4"), ("enable-query", "false"), ("motd", "lv-pano")]:
    s = setk(s, k, v)
open(p, "w").write(s)
p = T + "/config/paper-global.yml"; s = open(p).read()
i = s.index("  velocity:"); j = s.index("enabled:", i); k = s.index("\n", j)
open(p, "w").write(s[:j] + "enabled: false" + s[k:])
p = T + "/spigot.yml"; s = open(p).read(); open(p, "w").write(re.sub(r"bungeecord: true", "bungeecord: false", s))
p = T + "/plugins/AetherionCore/config.yml"; s = open(p).read()
if "shared-dir" in s:
    s = re.sub(r"(?m)^(\s+shared-dir:).*$", r"\1 " + ST + "/shared/transfer", s)
else:
    s = re.sub(r"(?m)^network:\s*$", "network:\n  shared-dir: " + ST + "/shared/transfer", s, count=1)
s = re.sub(r"(?m)^(\s+shared-root:).*$", r"\1 " + ST + "/shared", s)
open(p, "w").write(s)
p = T + "/plugins/bStats/config.yml"
if os.path.exists(p):
    s = open(p).read(); open(p, "w").write(re.sub(r"enabled: true", "enabled: false", s))
# the camera has chosen its language already, so no picker opens over the view
h = bytearray(hashlib.md5(("OfflinePlayer:" + name).encode()).digest())
h[6] = h[6] & 0x0f | 0x30; h[8] = h[8] & 0x3f | 0x80
open(ST + "/shared/lang/%s.txt" % uuid.UUID(bytes=bytes(h)), "w").write("en")
PY
say "starting the copy on 127.0.0.1:$PORT"
# exec: the subshell becomes setsid -> nohup -> java, so $! is the PID of java itself (not of a helper shell)
(cd "$T" && exec setsid nohup "$JAVA" -Xms1G -Xmx3G -jar paper.jar nogui > "$T/console.log" 2>&1 < /dev/null) &
echo $! > "$T/test.pid"
for i in $(seq 1 150); do grep -q 'Done (' "$T/console.log" 2>/dev/null && break; sleep 2; done
grep -q 'Done (' "$T/console.log" || die "test server did not start: $(tail -5 "$T/console.log")"
say "$(grep 'Done (' "$T/console.log" | tail -1 | cut -c1-120)"

# ---- the client
PACK=""
[ -n "${LV_PANO_PACK_DIR:-}" ] && PACK=$(ls -t "$LV_PANO_PACK_DIR"/*.zip 2>/dev/null | grep -v -i -E 'bak|pre-' | head -1)
[ -z "$PACK" ] && PACK="$LIB/game/resourcepacks/aetherion.zip"
cp "$PACK" "$GAME/resourcepacks/lullvane.zip" || die "no resource pack"
say "pack: $(basename "$PACK") $(sha1sum "$PACK" | cut -c1-8)"
cat > "$GAME/options.txt" <<'OPT'
onboardAccessibility:false
skipMultiplayerWarning:true
joinedFirstServer:true
tutorialStep:none
pauseOnLostFocus:false
renderDistance:16
simulationDistance:8
maxFps:30
graphicsMode:1
renderClouds:"true"
fov:0.5
fovEffectScale:0.0
darknessEffectScale:0.0
guiScale:2
narrator:0
soundCategory_master:0.0
fullscreen:false
entityShadows:true
particles:0
ao:true
biomeBlendRadius:5
mipmapLevels:4
gamma:0.5
bobView:false
autoJump:false
chatVisibility:2
entityDistanceScaling:3.0
resourcePacks:["vanilla","file/lullvane.zip"]
incompatibleResourcePacks:[]
OPT
nohup Xvfb :93 -screen 0 "${SIZE}x${SIZE}x24" +extension GLX +render -noreset > "$ST/xvfb.log" 2>&1 &
sleep 2
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe LP_NUM_THREADS=8
cd "$LIB" || die "no client dir"
AI=$(python3 -c 'import json;print(json.load(open("launch.json"))["assetIndex"])')
nohup nice -n 10 "$JAVA" -Xmx3G -XX:+UseG1GC -cp "$(cat classpath.txt)" net.minecraft.client.main.Main \
  --username $NAME --version 1.21.1 --gameDir "$GAME" --assetsDir assets --assetIndex "$AI" \
  --accessToken 0 --userType legacy --width "$SIZE" --height "$SIZE" --quickPlayMultiplayer 127.0.0.1:$PORT \
  > "$ST/client.log" 2>&1 &
echo $! > "$ST/client.pid"
cd "$ST" || die "no stage dir"
joined=""
for i in $(seq 1 300); do
  rc list 2>/dev/null | grep -q "$NAME" && { joined=1; say "joined after ${i}s"; break; }
  client_alive || die "client died: $(tail -5 "$ST/client.log")"
  sleep 1
done
[ -n "$joined" ] || die "client did not join"
rc "op $NAME" "minecraft:gamemode spectator $NAME" "minecraft:effect clear $NAME" "minecraft:weather clear" >/dev/null
sleep 25
xdotool mousemove $((SIZE / 2)) $((SIZE / 2))
xdotool key F1
sleep 2

# ---- the spots: the spawn as players arrive (front = west, the arch and the moon gate), a little higher, further back
cube spawn 25.5 65.0 0.5 90
cube high 25.5 68.5 0.5 90
cube back 34.5 66.5 0.5 90
say "paper lanterns for one more set"
rc "pit event lanterns" >/dev/null
sleep 12
cube lanterns 25.5 66.0 0.5 90
rc "pit event stop" >/dev/null

say "time: $(rc 'time query daytime' | tr -d '\n')"
cleanup
(cd "$ST" && tar czf shots.tgz shots)
say "faces: $(ls "$SHOTS" | wc -l), archive $(stat -c %s "$ST/shots.tgz") bytes"
say "PANO DONE"
