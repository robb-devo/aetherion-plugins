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
  server) EXTRA=(-s play.lullvane.com -p 25565); NAME=LvPackTest ;;
  world)  JVMX="-Dlullvane.autoshots=true -Dlullvane.autoshots.recommend=performance"; NAME=LvPackTest ;;
  *)      NAME=LvPackTest ;;
esac
shot() { import -window root "$OUT/$1.png" 2>/dev/null && echo "screenshot $1 taken"; }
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
    waitfor 'Connecting to play\.lullvane\.com' 480; echo "connect wait: $?"
    sleep 25; shot server-1; sleep 20; shot server-2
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
