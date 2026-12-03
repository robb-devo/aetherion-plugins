#!/bin/bash
# CI only. Starts the real Minecraft 1.21.1 client with the pack installed by install_pack.py under a virtual display.
#   run_game.sh title   <game dir> <out dir>   plain start as a friend would do it, waits at the title screen
#   run_game.sh server  <game dir> <out dir>   quick-play connect to play.lullvane.com, offline test name
#   run_game.sh world   <game dir> <out dir>   the mod's own walk-through (singleplayer world, every graphics profile)
set -u
MODE=$1; GAME=$2; OUT=$3
MAIN=${LV_MC_DIR:-$HOME/.lvmc}
mkdir -p "$OUT" "$MAIN"
LOADER=$(python3 -c "import json,sys;print(json.load(open(sys.argv[1]))['dependencies']['fabric-loader'])" "${LV_INDEX:-/tmp/t/index.json}")
export PATH="$HOME/.local/bin:$PATH"
Xvfb :99 -screen 0 1920x1080x24 -nolisten tcp > "$OUT/xvfb.log" 2>&1 &
XVFB=$!
sleep 2
export DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1 MESA_GL_VERSION_OVERRIDE=4.5 MESA_GLSL_VERSION_OVERRIDE=450
# llvmpipe reports a made-up 30 MB of video memory through these two extensions and Iris believes it; real cards do not
export MESA_EXTENSION_OVERRIDE="-GL_NVX_gpu_memory_info -GL_ATI_meminfo"
glxinfo -B > "$OUT/glxinfo.txt" 2>&1 || true
LOG="$OUT/game.log"; : > "$LOG"
EXTRA=(); JVMX=""
case "$MODE" in
  server) NAME=LvPackTest
    # a friend after the first-start screens: accessibility onboarding done, the mod's setup done
    mkdir -p "$GAME/config"
    printf 'onboardAccessibility:false\njoinedFirstServer:true\ntutorialStep:none\nlang:en_us\nsoundCategory_master:0.0\n' > "$GAME/options.txt"
    printf '{\n  "version": 1,\n  "setupDone": true,\n  "titleScreen": true,\n  "hubPanorama": true,\n  "loadingScreen": true,\n  "loadingTips": true,\n  "profile": "balanced"\n}\n' > "$GAME/config/lullvane.json" ;;
  world)  # something to connect to that accepts and then stays silent, as the mod's walk-through expects (port 25599)
    python3 - <<'PY' &
import socket, threading, time
s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
s.bind(("127.0.0.1", 25599)); s.listen(4)
keep = []
threading.Thread(target=lambda: [keep.append(s.accept()[0]) for _ in iter(int, 1)], daemon=True).start()
time.sleep(1500)
PY
    JVMX="-Dlullvane.autoshots=true -Dlullvane.autoshots.recommend=performance"; NAME=LvPackTest ;;
  *)      NAME=LvPackTest ;;
esac
shot() { # screenshot, its text (OCR) and a small copy in the job log so the screen can be looked at afterwards
  import -window root "$OUT/$1.png" 2>/dev/null || { echo "screenshot $1 FAILED"; return; }
  echo "::group::screen $1 (text on screen)"; tesseract "$OUT/$1.png" - --psm 11 2>/dev/null | grep -v '^\s*$' | head -40; echo "::endgroup::"
  convert "$OUT/$1.png" -resize 800x450 -quality 45 "$OUT/$1.jpg" 2>/dev/null
  echo "::group::screen $1 (jpg base64)"; base64 -w0 "$OUT/$1.jpg"; echo; echo "::endgroup::"
}
clicktext() { # clicktext "Join" -> clicks the middle of the first word on screen that matches (OCR positions)
  import -window root "$OUT/click.png" 2>/dev/null
  local xy; xy=$(tesseract "$OUT/click.png" - --psm 11 tsv 2>/dev/null | awk -F'\t' -v w="$1" 'NR>1 && tolower($12)==tolower(w) {printf "%d %d\n", $7+$9/2, $8+$10/2; exit}')
  [ -n "$xy" ] || { echo "no '$1' on screen"; return 1; }
  echo "clicking '$1' at $xy"; xdotool mousemove $xy; sleep 1; xdotool click 1
}
waitfor() { # waitfor <regex> <seconds>
  local i=0
  while [ $i -lt "$2" ]; do grep -qE "$1" "$LOG" && return 0; kill -0 "$PID" 2>/dev/null || return 2; sleep 2; i=$((i + 2)); done
  return 1
}
START=$(date +%s)
setsid timeout 1700 portablemc --main-dir "$MAIN" --work-dir "$GAME" start "fabric:1.21.1:$LOADER" -u "$NAME" \
  --resolution 1920x1080 --jvm "$JAVA_HOME/bin/java" "${EXTRA[@]}" \
  --jvm-args "-Xms1G -Xmx3G $JVMX" > "$LOG" 2>&1 &
PID=$!
RESULT=""
case "$MODE" in
  title)
    # the game is up when the resource reload is done and the mod has drawn its title screen
    waitfor 'Created: .*atlas' 420; echo "atlas wait: $?"
    sleep 90; shot title-1; sleep 45; shot title-2
    kill -0 "$PID" 2>/dev/null && RESULT="alive" || RESULT="exited early"
    ;;
  server)
    waitfor 'Created: .*atlas' 420; echo "atlas wait: $?"
    sleep 75; shot server-title
    clicktext "Join" || clicktext "Lullvane"
    waitfor 'Connecting to play\.lullvane\.com' 60; echo "connect wait: $?"
    sleep 20; shot server-after-click; sleep 25; shot server-later
    kill -0 "$PID" 2>/dev/null && RESULT="alive" || RESULT="exited early"
    ;;
  world)
    waitfor '\[autoshots\] done' 1500; echo "autoshots wait: $?"
    RESULT="walk-through ended"
    ;;
esac
echo "state after wait: $RESULT ($(( $(date +%s) - START )) s)"
pkill -TERM -f "net.minecraft.client.main.Main" 2>/dev/null; sleep 5; pkill -KILL -f "net.minecraft.client.main.Main" 2>/dev/null
kill "$PID" "$XVFB" 2>/dev/null
cp "$GAME/logs/latest.log" "$OUT/latest.log" 2>/dev/null || true
cp -r "$GAME/crash-reports" "$OUT/" 2>/dev/null || true
cp -r "$GAME/screenshots" "$OUT/" 2>/dev/null || true
cp "$GAME/config/lullvane.json" "$GAME/config/iris.properties" "$OUT/" 2>/dev/null || true
echo "$RESULT" > "$OUT/result.txt"
