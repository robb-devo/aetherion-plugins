#!/bin/bash
# CI only: starts the real Minecraft 1.21.1 client with the Lullvane modpack, the freshly built mod and the freshly built
# Lullvane Shader under a virtual display (software OpenGL), lets the mod's scenes helper (LvAutoScenes) build a test
# site in a new world and photograph it with the Lullvane Shader and with Complementary Reimagined, and collects the
# pictures, the frame rates and the logs in build/scenes/. Run from LullvaneClient/ after `gradle build` and
# LullvaneShader/tools/build_pack.py.
set -u
ROOT=$PWD
OUT=$ROOT/build/scenes
GAME=${RUNNER_TEMP:-/tmp}/lvscenes
MAIN=${LV_MC_DIR:-$HOME/.lvmc}
mkdir -p "$OUT" "$GAME" "$MAIN"

LOADER=$(python3 -c "import json;print(json.load(open('modpack/modrinth.index.json'))['dependencies']['fabric-loader'])")
python3 -m pip install --quiet --user portablemc==4.4.1 || { echo "::error title=scenes::portablemc install failed"; exit 1; }
export PATH="$HOME/.local/bin:$PATH"

python3 ci/fetch_pack.py modpack "$GAME" > "$OUT/fetch.log" 2>&1 || { cat "$OUT/fetch.log"; echo "::error title=scenes::modpack download failed"; exit 1; }
JAR=$(ls build/libs/*.jar | grep -v -- '-sources' | head -1)
cp "$JAR" "$GAME/mods/"
SHADER=$(ls ../LullvaneShader/dist/LullvaneShader_v*.zip | head -1)
cp "$SHADER" "$GAME/shaderpacks/"
printf 'shaderPack=%s\nenableShaders=true\n' "$(basename "$SHADER")" > "$GAME/config/iris.properties"
# Complementary with the settings Robb uses (more coloured light, nebulae, aurora), so the comparison is fair
cat > "$GAME/shaderpacks/ComplementaryReimagined_r5.9.3.zip.txt" <<'TXT'
COLORED_LIGHTING=256
COLORED_LIGHT_SATURATION=125
NIGHT_NEBULAE=1
NIGHT_NEBULA_I=180
NIGHT_STAR_AMOUNT=3
AURORA_STYLE_DEFINE=2
T_SATURATION=1.10
GLOWING_ORE_MULT=1.30
TXT
ls -la "$GAME/mods" "$GAME/shaderpacks" > "$OUT/files.txt"

cat > "$GAME/options.txt" <<'TXT'
version:3955
onboardAccessibility:false
lang:en_us
guiScale:2
fullscreen:false
joinedFirstServer:true
tutorialStep:none
soundCategory_master:0.0
renderDistance:8
simulationDistance:5
graphicsMode:1
fov:0.0
maxFps:260
enableVsync:false
gamma:0.5
entityShadows:true
TXT

Xvfb :98 -screen 0 1280x720x24 -nolisten tcp > "$OUT/xvfb.log" 2>&1 &
XVFB=$!
sleep 2
export DISPLAY=:98
export LIBGL_ALWAYS_SOFTWARE=1
export MESA_GL_VERSION_OVERRIDE=4.5
export MESA_GLSL_VERSION_OVERRIDE=450
export LP_NUM_THREADS=$(nproc)
glxinfo -B > "$OUT/glxinfo.txt" 2>&1 || true

START=$(date +%s)
timeout 2700 portablemc --main-dir "$MAIN" --work-dir "$GAME" start "fabric:1.21.1:$LOADER" -u LvScenes \
  --resolution 1280x720 --jvm "$JAVA_HOME/bin/java" \
  --jvm-args "-Xms2G -Xmx4G -Dlullvane.scenes=true ${LV_SCENES_ARGS:-}" > "$OUT/game-stdout.log" 2>&1
CODE=$?
echo "game exited with $CODE after $(( $(date +%s) - START )) s" | tee "$OUT/exit.txt"

kill $XVFB 2>/dev/null || true
cp -r "$GAME/screenshots" "$OUT/" 2>/dev/null || true
cp "$GAME/logs/latest.log" "$OUT/" 2>/dev/null || true
cp -r "$GAME/crash-reports" "$OUT/" 2>/dev/null || true
cp "$GAME/shaderpacks/"*.txt "$OUT/" 2>/dev/null || true
N=$(ls "$OUT/screenshots" 2>/dev/null | wc -l)
echo "::notice title=scenes::$N screenshots, game exit $CODE"
grep -E "\[scenes\] (shot|done|starting|in the world|lv|cr)" "$OUT/latest.log" 2>/dev/null | head -40 | while read -r l; do
  echo "::notice title=scene::${l:0:300}"
done
# Iris reports a shader that does not compile with the driver's message and falls back to no shader at all
grep -nE "Failed to create shader rendering pipeline|Shader compilation failed|error: |Error linking program|ShaderCompileException" "$OUT/latest.log" > "$OUT/shader-errors.txt" 2>/dev/null
head -20 "$OUT/shader-errors.txt" | while read -r l; do echo "::error title=shader::${l:0:500}"; done

WANT=$(grep -oE '\[scenes\] done [0-9]+' "$OUT/latest.log" 2>/dev/null | tail -1 | grep -oE '[0-9]+$')
FAILED=$(grep -c '\[scenes\] step .* failed' "$OUT/latest.log" 2>/dev/null)
OK=1
[ "$CODE" -eq 124 ] && { echo "::error title=scenes::the game did not finish within 45 minutes"; OK=0; }
[ -z "$WANT" ] && { echo "::error title=scenes::the run did not reach its end (no '[scenes] done' in the log)"; OK=0; }
[ -n "$WANT" ] && [ "$N" -lt "$WANT" ] && { echo "::error title=scenes::only $N of $WANT screenshots saved"; OK=0; }
[ "${FAILED:-0}" -gt 0 ] && { echo "::error title=scenes::$FAILED steps failed (see latest.log)"; OK=0; }
[ -s "$OUT/shader-errors.txt" ] && { echo "::error title=scenes::a shader did not compile (shader-errors.txt)"; OK=0; }
[ -d "$OUT/crash-reports" ] && { echo "::error title=scenes::the game wrote a crash report"; OK=0; }
[ "$OK" -eq 1 ]
