#!/bin/bash
# CI only (.github/workflows/ui-probe.yml): the skill pages in a real Minecraft 1.21.1 client. Starts a Paper 1.21.1
# test server with the probe plugin (src/), the vanilla client under a virtual display (software OpenGL) with the
# repo's resource pack (make_pack.py), joins and lets drive.py work the client. The client's own screenshot of every
# page, pages/<index>_<name>.png; a recording (probe.mp4); and of every page named move_* the frames of its transition
# (frames/<index>_<name>/ and, side by side, frames/<index>_<name>.png). Everything lands in build/ui-probe/
# (publish-out.sh hands it over).
#   UI_W, UI_H, UI_SCALE   window size and GUI scale (default 1280 x 720 at 3)
#   UI_SAMPLES             page titles (default build/ui-probe/samples.txt, written by the tests, see the workflow)
set -u
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
HERE=$ROOT/ci/ui-probe
OUT=$ROOT/build/ui-probe
WORK=${RUNNER_TEMP:-/tmp}/uiprobe
SRV=$WORK/server
GAME=$WORK/game
MAIN=${UI_MC_DIR:-$HOME/.uimc}
W=${UI_W:-1280}
H=${UI_H:-720}
SCALE=${UI_SCALE:-3}
SAMPLES=${UI_SAMPLES:-$OUT/samples.txt}
mkdir -p "$OUT" "$SRV/plugins/UiProbe" "$GAME/resourcepacks" "$MAIN"
[ -f "$SAMPLES" ] && cp "$SAMPLES" "$SRV/plugins/UiProbe/samples.txt"
cp "$ROOT/AetherionItems/src/main/resources/skilltree-art.json" "$SRV/plugins/UiProbe/art.json"
cp "$ROOT/AetherionItems/src/main/resources/journal-art.json" "$SRV/plugins/UiProbe/journal-art.json"
fail() { echo "::error title=ui-probe::$1"; echo "$1" >> "$OUT/errors.txt"; }
# wait_for <file> <regex> <seconds>
wait_for() {
  local end=$(( $(date +%s) + $3 ))
  while [ "$(date +%s)" -lt "$end" ]; do
    grep -qE "$2" "$1" 2>/dev/null && return 0
    sleep 0.5
  done
  return 1
}

# ---------------------------------------------------------------------------------------------------- server
python3 "$HERE/fetch_paper.py" 1.21.1 "$SRV/paper.jar" > "$OUT/paper-fetch.log" 2>&1 || { cat "$OUT/paper-fetch.log"; fail "paper download"; exit 1; }
(cd "$SRV" && java -Dpaperclip.patchonly=true -jar paper.jar > "$OUT/paperclip.log" 2>&1) || { tail -20 "$OUT/paperclip.log"; fail "paperclip"; exit 1; }
CP=$(find "$SRV/libraries" "$SRV/versions" -name '*.jar' | tr '\n' ':')
mkdir -p "$WORK/probe/classes"
# The real wire for the pages named *wire_* (Wire.java): the classes of the built Core and Items jars go into the
# probe's jar (their plugins are not loaded).
for J in "$ROOT"/AetherionCore/target/AetherionCore-*.jar "$ROOT"/AetherionItems/target/AetherionItems-*.jar; do
  [ -f "$J" ] && (cd "$WORK/probe/classes" && unzip -qo "$J" -x plugin.yml config.yml 'META-INF/*') || true
done
# ProtocolLib: the release jar (Maven's artifact lacks the libraries the release shades in), the version of the poms.
PLIB_VERSION=$(grep -A1 '<artifactId>ProtocolLib</artifactId>' "$ROOT/AetherionCore/pom.xml" | grep -o '[0-9][0-9.]*' | head -1)
PLIB_URL="https://github.com/dmulloy2/ProtocolLib/releases/download/${PLIB_VERSION:-5.4.0}/ProtocolLib.jar"
if ! curl -fsSL --retry 3 -o "$SRV/plugins/ProtocolLib.jar" "$PLIB_URL"; then
  rm -f "$SRV/plugins/ProtocolLib.jar"
  echo "::warning title=ui-probe::no ProtocolLib jar: the wire pages stay unmarked"
fi
CP="$CP$WORK/probe/classes"
javac --release 21 -nowarn -cp "$CP" -d "$WORK/probe/classes" $(find "$HERE/src" -name '*.java') > "$OUT/javac.log" 2>&1 \
  || { cat "$OUT/javac.log"; fail "probe plugin does not compile"; exit 1; }
cp "$HERE/plugin.yml" "$WORK/probe/classes/"
(cd "$WORK/probe/classes" && jar cf "$SRV/plugins/UiProbe.jar" .)
echo "eula=true" > "$SRV/eula.txt"
cat > "$SRV/server.properties" <<'EOF'
online-mode=false
enforce-secure-profile=false
level-type=minecraft\:flat
generate-structures=false
spawn-protection=0
spawn-monsters=false
spawn-animals=false
spawn-npcs=false
difficulty=peaceful
gamemode=adventure
view-distance=3
simulation-distance=3
motd=ui probe
server-port=25565
network-compression-threshold=-1
EOF
(cd "$SRV" && java -Xms1G -Xmx2G -jar paper.jar --nogui < /dev/null > "$OUT/server.log" 2>&1) &
SERVER=$!

# ---------------------------------------------------------------------------------------------------- client
python3 -m pip install --quiet --user portablemc==4.4.1 || { fail "portablemc install"; exit 1; }
export PATH="$HOME/.local/bin:$PATH"
portablemc --main-dir "$MAIN" --work-dir "$GAME" start --dry 1.21.1 > "$OUT/client-install.log" 2>&1 \
  || { tail -20 "$OUT/client-install.log"; fail "client install"; exit 1; }
JAR="$MAIN/versions/1.21.1/1.21.1.jar"
[ -f "$JAR" ] || { find "$MAIN/versions" -maxdepth 2 | head; fail "no client jar at $JAR"; exit 1; }
python3 "$HERE/make_pack.py" "$JAR" "$GAME/resourcepacks/aetherion.zip" > "$OUT/pack.log" 2>&1 \
  || { tail -20 "$OUT/pack.log"; fail "pack"; exit 1; }
cat > "$GAME/options.txt" <<EOF
version:3955
lang:en_us
guiScale:$SCALE
fullscreen:false
resourcePacks:["vanilla","file/aetherion.zip"]
incompatibleResourcePacks:[]
renderDistance:2
simulationDistance:5
maxFps:60
enableVsync:false
graphicsMode:0
renderClouds:"false"
particles:2
entityShadows:false
chatVisibility:2
onboardAccessibility:false
joinedFirstServer:true
skipMultiplayerWarning:true
tutorialStep:none
pauseOnLostFocus:false
notificationDisplayTime:0.5
narrator:0
soundCategory_master:0.0
EOF

wait_for "$OUT/server.log" 'Done \(' 240 || { tail -30 "$OUT/server.log"; fail "server did not start"; kill $SERVER; exit 1; }
grep -q "\[probe\] ready" "$OUT/server.log" || { fail "probe plugin did not enable"; }

Xvfb :99 -screen 0 "${W}x${H}x24" -nolisten tcp > "$OUT/xvfb.log" 2>&1 &
XVFB=$!
sleep 2
export DISPLAY=:99
export LIBGL_ALWAYS_SOFTWARE=1
export MESA_GL_VERSION_OVERRIDE=4.5
export MESA_GLSL_VERSION_OVERRIDE=450
glxinfo -B > "$OUT/glxinfo.txt" 2>&1 || true
timeout 1500 portablemc --main-dir "$MAIN" --work-dir "$GAME" start 1.21.1 -u Probe --resolution "${W}x${H}" \
  -s 127.0.0.1 -p 25565 --jvm "$JAVA_HOME/bin/java" --jvm-args "-Xms1G -Xmx2G" > "$OUT/game-stdout.log" 2>&1 &
GAMEPID=$!

if ! wait_for "$OUT/server.log" '\[probe\] start' 300; then
  fail "the client did not join (or the probe did not start)"
else
  date +%s.%N > "$OUT/record-start.txt"
  ffmpeg -nostdin -y -loglevel error -f x11grab -draw_mouse 1 -framerate 60 -video_size "${W}x${H}" -i :99 \
    -c:v libx264 -preset ultrafast -qp 0 "$WORK/probe.mkv" > "$OUT/ffmpeg.log" 2>&1 &
  FF=$!
  sleep 1
  python3 "$HERE/drive.py" "$W" "$H" "$SCALE" "$OUT" "$OUT/server.log" > "$OUT/drive.log" 2>&1 || fail "drive.py failed"
  kill -INT $FF 2>/dev/null
  wait $FF 2>/dev/null
fi
xdotool key Escape 2>/dev/null || true
sleep 1
kill $GAMEPID 2>/dev/null || true
sleep 2
kill $SERVER $XVFB 2>/dev/null || true

# ---------------------------------------------------------------------------------------------------- pages
cp "$GAME/logs/latest.log" "$OUT/client-latest.log" 2>/dev/null || true
cp -r "$GAME/crash-reports" "$OUT/" 2>/dev/null || true
# drive.py pressed F2 once per page, in order (shots.txt); the client names its screenshots by the time
mkdir -p "$OUT/pages"
find "$GAME/screenshots" -maxdepth 1 -name '*.png' 2>/dev/null | sort > "$WORK/shot-files.txt"
touch "$OUT/shots.txt"
paste -d ' ' "$OUT/shots.txt" "$WORK/shot-files.txt" | while read -r idx name file; do
  [ -n "${file:-}" ] && [ -n "${name:-}" ] && cp "$file" "$OUT/pages/$(printf '%02d' "$idx")_$name.png"
done
WANT=$(grep -c $'\t' "$SRV/plugins/UiProbe/samples.txt" 2>/dev/null)
WANT=${WANT:-0}
GOT=$(find "$OUT/pages" -name '*.png' | wc -l)
echo "::notice title=ui-probe::$GOT of $WANT pages as screenshots"
[ "$GOT" -eq "$WANT" ] && [ "$WANT" -gt 0 ] || fail "screenshots: $GOT of $WANT pages ($(wc -l < "$WORK/shot-files.txt") files)"

# ---------------------------------------------------------------------------------------------------- frames
if [ -f "$WORK/probe.mkv" ]; then
  ffprobe -v error -count_frames -show_entries stream=nb_read_frames,r_frame_rate,avg_frame_rate,start_time:format=duration \
    -of default=nw=1 "$WORK/probe.mkv" > "$OUT/mkv-probe.txt" 2>&1 || true
  python3 "$HERE/cut_frames.py" "$WORK/probe.mkv" "$OUT/record-start.txt" "$OUT/actions.txt" "$OUT/frames" > "$OUT/cut.log" 2>&1 \
    || { tail -20 "$OUT/cut.log"; fail "cutting frames"; }
  ffmpeg -nostdin -y -loglevel error -i "$WORK/probe.mkv" -c:v libx264 -preset medium -crf 20 -pix_fmt yuv420p "$OUT/probe.mp4" || true
fi

# ---------------------------------------------------------------------------------------------------- verdict
grep -iE "shader|GLSL|error compiling|Couldn't compile" "$OUT/client-latest.log" "$OUT/game-stdout.log" 2>/dev/null \
  | grep -v "^.*DEBUG" | head -20 > "$OUT/shader-lines.txt" || true
while read -r l; do echo "::notice title=client::${l:0:400}"; done < "$OUT/shader-lines.txt"
grep -E "\[probe\]" "$OUT/server.log" | head -40 | while read -r l; do echo "::notice title=probe::${l:0:300}"; done
N=$(find "$OUT/frames" -mindepth 2 -name '*.png' 2>/dev/null | wc -l)
echo "::notice title=ui-probe::$N transition frames"
[ -f "$OUT/errors.txt" ] && exit 1
exit 0
