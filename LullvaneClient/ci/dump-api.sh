#!/bin/bash
# Writes the member signatures (and the bytecode of a few classes) of the Mojang-mapped Minecraft 1.21.1 client
# that the mod's mixins target, so mixin targets can be checked without a local Minecraft install.
# Output: build/api-dump/. CI only; the dump is a short-lived artifact and never committed.
set -u
OUT=build/api-dump
mkdir -p "$OUT"
JAR=""
for j in $(find "$HOME/.gradle/caches/fabric-loom" .gradle/loom-cache -name '*.jar' 2>/dev/null | grep -E 'minecraft-(merged|client|clientOnly|common)' | grep -v -- '-sources' ); do
  if unzip -l "$j" 2>/dev/null | grep -q 'net/minecraft/client/gui/screens/TitleScreen.class'; then JAR="$j"; break; fi
done
echo "mapped jar: $JAR" | tee "$OUT/jar.txt"
[ -z "$JAR" ] && { find "$HOME/.gradle/caches/fabric-loom" -name '*.jar' | head -40 >> "$OUT/jar.txt"; exit 1; }
CP="$JAR"
for d in $(find "$HOME/.gradle/caches/modules-2" -name '*.jar' 2>/dev/null | grep -E 'blaze3d|brigadier|datafixerupper|joml|lwjgl|guava|authlib|logging|fastutil|gson' ); do CP="$CP:$d"; done
SIG=(
 net.minecraft.client.Minecraft net.minecraft.client.Options net.minecraft.client.OptionInstance
 net.minecraft.client.GraphicsStatus net.minecraft.client.CloudStatus net.minecraft.client.PrioritizeChunkUpdates
 net.minecraft.server.level.ParticleStatus net.minecraft.client.ParticleStatus net.minecraft.client.Screenshot
 net.minecraft.client.gui.GuiGraphics net.minecraft.client.gui.Font net.minecraft.client.gui.Gui
 net.minecraft.client.gui.screens.Screen net.minecraft.client.gui.screens.TitleScreen
 net.minecraft.client.gui.screens.LoadingOverlay 'net.minecraft.client.gui.screens.LoadingOverlay$LogoTexture'
 net.minecraft.client.gui.screens.Overlay net.minecraft.client.gui.screens.ConnectScreen
 net.minecraft.client.gui.screens.ReceivingLevelScreen 'net.minecraft.client.gui.screens.ReceivingLevelScreen$Reason'
 net.minecraft.client.gui.screens.LevelLoadingScreen net.minecraft.client.gui.screens.GenericMessageScreen
 net.minecraft.client.gui.screens.ProgressScreen net.minecraft.client.gui.screens.DisconnectedScreen
 net.minecraft.client.gui.screens.ConfirmLinkScreen net.minecraft.client.gui.screens.ConfirmScreen
 net.minecraft.client.gui.screens.AccessibilityOnboardingScreen net.minecraft.client.gui.screens.GenericWaitingScreen
 net.minecraft.client.gui.screens.options.OptionsScreen net.minecraft.client.gui.screens.OptionsScreen
 net.minecraft.client.gui.screens.options.LanguageSelectScreen net.minecraft.client.gui.screens.LanguageSelectScreen
 net.minecraft.client.gui.screens.worldselection.SelectWorldScreen
 net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
 net.minecraft.client.gui.screens.CreditsAndAttributionScreen
 net.minecraft.client.gui.components.AbstractWidget net.minecraft.client.gui.components.AbstractButton
 net.minecraft.client.gui.components.Button 'net.minecraft.client.gui.components.Button$Builder'
 net.minecraft.client.gui.components.LogoRenderer net.minecraft.client.gui.components.SplashRenderer
 net.minecraft.client.gui.components.PlainTextButton net.minecraft.client.gui.components.Tooltip
 net.minecraft.client.gui.components.Renderable net.minecraft.client.gui.components.events.GuiEventListener
 net.minecraft.client.gui.components.events.AbstractContainerEventHandler
 net.minecraft.client.gui.narration.NarratableEntry net.minecraft.client.gui.narration.NarrationElementOutput
 net.minecraft.client.gui.components.toasts.SystemToast net.minecraft.client.gui.components.toasts.ToastComponent
 net.minecraft.client.renderer.PanoramaRenderer net.minecraft.client.renderer.CubeMap net.minecraft.client.renderer.GameRenderer
 net.minecraft.client.renderer.RenderType net.minecraft.client.renderer.texture.TextureManager
 net.minecraft.client.renderer.texture.AbstractTexture net.minecraft.client.renderer.texture.SimpleTexture
 net.minecraft.client.renderer.texture.DynamicTexture
 com.mojang.blaze3d.platform.NativeImage com.mojang.blaze3d.platform.Window com.mojang.blaze3d.systems.RenderSystem
 com.mojang.blaze3d.platform.GlUtil com.mojang.blaze3d.pipeline.RenderTarget
 net.minecraft.client.multiplayer.ServerData 'net.minecraft.client.multiplayer.ServerData$ServerPackStatus'
 'net.minecraft.client.multiplayer.ServerData$Type' net.minecraft.client.multiplayer.ServerList
 net.minecraft.client.multiplayer.ServerStatusPinger net.minecraft.client.multiplayer.resolver.ServerAddress
 net.minecraft.client.multiplayer.TransferState net.minecraft.client.multiplayer.ClientLevel
 net.minecraft.client.sounds.MusicManager net.minecraft.client.sounds.SoundManager
 net.minecraft.sounds.Music net.minecraft.sounds.Musics net.minecraft.sounds.SoundEvent net.minecraft.sounds.SoundEvents
 net.minecraft.client.resources.sounds.SimpleSoundInstance
 net.minecraft.client.resources.language.LanguageManager net.minecraft.client.resources.language.I18n
 net.minecraft.client.resources.server.DownloadedPackSource
 net.minecraft.server.packs.resources.ReloadInstance net.minecraft.network.chat.Component
 net.minecraft.resources.ResourceLocation net.minecraft.util.Mth net.minecraft.Util net.minecraft.SharedConstants
 net.minecraft.client.gui.navigation.ScreenRectangle net.minecraft.client.KeyMapping
 net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent
 net.minecraft.client.MouseHandler net.minecraft.client.renderer.LevelRenderer
 net.minecraft.client.server.IntegratedServer net.minecraft.client.gui.screens.PauseScreen
 net.minecraft.server.level.progress.StoringChunkProgressListener
 net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
 net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition
)
: > "$OUT/signatures.txt"
for c in "${SIG[@]}"; do
  javap -p -cp "$CP" "$c" >> "$OUT/signatures.txt" 2>/dev/null || echo "# missing: $c" >> "$OUT/signatures.txt"
done
BODY=(
 net.minecraft.client.gui.screens.TitleScreen net.minecraft.client.gui.screens.LoadingOverlay
 net.minecraft.client.renderer.PanoramaRenderer net.minecraft.client.renderer.CubeMap
 net.minecraft.client.gui.screens.ConnectScreen net.minecraft.client.gui.screens.ReceivingLevelScreen
 net.minecraft.client.gui.screens.LevelLoadingScreen net.minecraft.client.gui.screens.Screen
 net.minecraft.client.sounds.MusicManager net.minecraft.client.gui.screens.GenericMessageScreen
 net.minecraft.client.gui.screens.ProgressScreen net.minecraft.client.gui.screens.DisconnectedScreen
)
for c in "${BODY[@]}"; do
  javap -c -p -cp "$CP" "$c" > "$OUT/code-$(echo "$c" | sed 's/.*\.//').txt" 2>&1
done
# Minecraft is large: keep only the methods the mod hooks
javap -c -p -cp "$CP" net.minecraft.client.Minecraft > "$OUT/minecraft-full.txt" 2>&1
python3 - "$OUT/minecraft-full.txt" "$OUT/code-Minecraft.txt" <<'PY'
import re, sys
src = open(sys.argv[1]).read().split("\n")
keep = ("setScreen(", "getSituationalMusic(", "grabPanoramixScreenshot(", "setOverlay(", "reloadResourcePacks(",
        "onGameLoadFinished(", "setInitialScreens(", "addInitialScreens(", "buildInitialScreens(", "disconnect(",
        "onResourceLoadFinished(", "runTick(", "isMultiplayerServer(", "getVersionType(", "createTitle(", "updateTitle(")
out, on = [], False
for line in src:
    if re.match(r"^  \S.*\);$", line) or re.match(r"^  [a-z].*\(.*\).*;$", line) or (line.startswith("  ") and not line.startswith("    ") and line.rstrip().endswith(";")):
        on = any(k in line for k in keep)
    if on: out.append(line)
open(sys.argv[2], "w").write("\n".join(out))
PY
rm -f "$OUT/minecraft-full.txt"
# vanilla panorama and logo sizes
mkdir -p "$OUT/tex"
unzip -o -q "$JAR" 'assets/minecraft/textures/gui/title/background/panorama_0.png' 'assets/minecraft/textures/gui/title/mojangstudios.png' 'assets/minecraft/textures/gui/title/minecraft.png' -d "$OUT/tex" 2>/dev/null || true
CLIENT=$(find "$HOME/.gradle/caches/fabric-loom" -name 'minecraft-client.jar' | head -1)
[ -n "$CLIENT" ] && unzip -o -q "$CLIENT" 'assets/minecraft/textures/gui/title/background/panorama_0.png' 'assets/minecraft/textures/gui/title/mojangstudios.png' -d "$OUT/tex" 2>/dev/null
file $(find "$OUT/tex" -name '*.png') > "$OUT/tex-sizes.txt" 2>&1
rm -rf "$OUT/tex"
ls -la "$OUT"
