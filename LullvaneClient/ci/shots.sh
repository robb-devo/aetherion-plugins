#!/bin/bash
# CI only: starts the real Minecraft 1.21.1 client with the Lullvane modpack and the freshly built mod under a virtual
# display (software OpenGL), lets the mod's autoshots helper walk through its screens, and collects the screenshots and
# logs in build/shots/. Run from LullvaneClient/ after `gradle build`.
set -u
ROOT=$PWD
OUT=$ROOT/build/shots
GAME=${RUNNER_TEMP:-/tmp}/lvgame
MAIN=${LV_MC_DIR:-$HOME/.lvmc}
mkdir -p "$OUT" "$GAME" "$MAIN"

LOADER=$(python3 -c "import json;print(json.load(open('modpack/modrinth.index.json'))['dependencies']['fabric-loader'])")
echo "fabric loader $LOADER"

python3 -m pip install --quiet --user portablemc==4.4.1 || { echo "::error title=shots::portablemc install failed"; exit 1; }
export PATH="$HOME/.local/bin:$PATH"

python3 ci/fetch_pack.py modpack "$GAME" > "$OUT/fetch.log" 2>&1 || { cat "$OUT/fetch.log"; echo "::error title=shots::modpack download failed"; exit 1; }
JAR=$(ls build/libs/*.jar | grep -v -- '-sources' | head -1)
cp "$JAR" "$GAME/mods/"
ls -la "$GAME/mods" > "$OUT/mods.txt"

# a fresh install as a new player would have it (accessibility screen first), minus sound
cat > "$GAME/options.txt" <<'EOF'
version:3955
onboardAccessibility:true
lang:en_us
guiScale:0
fullscreen:false
joinedFirstServer:true
tutorialStep:none
soundCategory_master:0.0
EOF

# something to connect to that accepts and then stays silent, so "Connecting" / "Logging in" stays on screen
python3 - <<'PY' &
import socket, threading, time
s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
s.bind(("127.0.0.1", 25599)); s.listen(4)
keep = []
def run():
    while True:
        c, _ = s.accept(); keep.append(c)
threading.Thread(target=run, daemon=True).start()
time.sleep(1500)
PY
FAKE=$!

Xvfb :99 -screen 0 1920x1080x24 -nolisten tcp > "$OUT/xvfb.log" 2>&1 &
XVFB=$!
sleep 2
export DISPLAY=:99
export LIBGL_ALWAYS_SOFTWARE=1
export MESA_GL_VERSION_OVERRIDE=4.5
export MESA_GLSL_VERSION_OVERRIDE=450
# llvmpipe reports a made-up "currently available video memory" of about 30 MB through these two extensions. Iris checks
# shader storage buffers against it and refused Complementary's Cinematic quality (its world-space reflections ask for a
# 194 MB buffer). Real graphics cards report their real memory there, so the two are hidden for the test.
export MESA_EXTENSION_OVERRIDE="-GL_NVX_gpu_memory_info -GL_ATI_meminfo"
glxinfo -B > "$OUT/glxinfo.txt" 2>&1 || true

# software rendering would always be recommended Max FPS (no shader); Performance lets the first start switch
# Complementary on before the welcome screen, as on a player's graphics card
START=$(date +%s)
timeout 1500 portablemc --main-dir "$MAIN" --work-dir "$GAME" start "fabric:1.21.1:$LOADER" -u LvShots \
  --resolution 1920x1080 --jvm "$JAVA_HOME/bin/java" \
  --jvm-args "-Xms1G -Xmx3G -Dlullvane.autoshots=true -Dlullvane.autoshots.recommend=performance -Dlullvane.autoshots.only=${LV_SHOTS_ONLY:-}" > "$OUT/game-stdout.log" 2>&1
CODE=$?
echo "game exited with $CODE after $(( $(date +%s) - START )) s" | tee "$OUT/exit.txt"

kill $XVFB $FAKE 2>/dev/null || true
cp -r "$GAME/screenshots" "$OUT/" 2>/dev/null || true
cp "$GAME/logs/latest.log" "$OUT/" 2>/dev/null || true
cp -r "$GAME/crash-reports" "$OUT/" 2>/dev/null || true
cp "$GAME/config/lullvane.json" "$OUT/" 2>/dev/null || true
# the shader settings as the mod and Iris left them
mkdir -p "$OUT/shader-settings"
cp "$GAME/config/iris.properties" "$GAME"/shaderpacks/*.txt "$OUT/shader-settings/" 2>/dev/null || true
N=$(ls "$OUT/screenshots" 2>/dev/null | wc -l)
echo "::notice title=shots::$N screenshots, game exit $CODE"

# The game's log lines as portablemc printed them: every line of the run is there, while logs/latest.log starts over
# at midnight (UTC on the runner) and would lose what came before.
LOG="$OUT/game-stdout.log"
grep -q '\[autoshots\] done' "$LOG" 2>/dev/null || LOG="$OUT/latest.log"
grep -E "\[autoshots\]|Lullvane|ERROR|Exception|Mixin" "$LOG" 2>/dev/null | grep -v "DEBUG" | head -60 | while read -r l; do
  echo "::notice title=log::${l:0:400}"
done

# The verdict. portablemc exits 0 even when the game crashed (only the timeout shows, as 124), so this goes by the
# game's own log: the walk-through must reach its end ("[autoshots] done <n> shots, <m> failed steps"), every shot must
# be on disk, no step may have failed (counted by the done line and by the failure lines) and no crash report may exist.
DONE=$(grep -oE '\[autoshots\] done [0-9]+ shots, [0-9]+ failed' "$LOG" 2>/dev/null | tail -1)
WANT=$(echo "$DONE" | grep -oE 'done [0-9]+' | grep -oE '[0-9]+')
FAILED=$(grep -c '\[autoshots\] step .* failed' "$LOG" 2>/dev/null)
DONE_FAILED=$(echo "$DONE" | grep -oE '[0-9]+ failed' | grep -oE '[0-9]+')
[ "${DONE_FAILED:-0}" -gt "${FAILED:-0}" ] && FAILED=$DONE_FAILED
OK=1
[ "$CODE" -eq 124 ] && { echo "::error title=shots::the game did not finish within 25 minutes"; OK=0; }
[ -z "$WANT" ] && { echo "::error title=shots::the walk-through did not reach its end (no '[autoshots] done' in the log)"; OK=0; }
[ -n "$WANT" ] && [ "$N" -lt "$WANT" ] && { echo "::error title=shots::only $N of $WANT screenshots saved"; OK=0; }
[ "${FAILED:-0}" -gt 0 ] && { echo "::error title=shots::$FAILED steps failed (see $(basename "$LOG"))"; OK=0; }
[ -d "$OUT/crash-reports" ] && { echo "::error title=shots::the game wrote a crash report"; OK=0; }
[ "$OK" -eq 1 ]
