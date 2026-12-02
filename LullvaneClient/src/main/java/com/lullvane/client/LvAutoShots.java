package com.lullvane.client;

import com.lullvane.client.ui.LvSettingsScreen;
import com.lullvane.client.ui.LvTitleScreen;
import com.lullvane.client.ui.LvWelcomeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Test helper for CI only (-Dlullvane.autoshots=true): walks through the Lullvane screens in a real client and saves a
 * screenshot of each into screenshots/, then opens a singleplayer world and switches through the graphics profiles
 * (checking that each one really runs Complementary in its quality with the network's look, or no shader), plays a
 * modpack update that brings a new Complementary, then quits. Does nothing in normal play.
 */
public final class LvAutoShots {
    private static final boolean ON = Boolean.getBoolean("lullvane.autoshots");
    private static final String CONNECT_TO = System.getProperty("lullvane.autoshots.connect", "127.0.0.1:25599");

    /**
     * {@code overlay}: the step may run while the loading screen is up (all others wait for it to end). {@code until}:
     * after the wait the step also waits for this, at most {@code maxTicks} more (then it counts as failed).
     */
    private record Step(int waitTicks, boolean overlay, @Nullable Predicate<Minecraft> until, int maxTicks, Consumer<Minecraft> action) {
        Step(int waitTicks, Consumer<Minecraft> action) {
            this(waitTicks, false, null, 0, action);
        }

        Step(int waitTicks, boolean overlay, Consumer<Minecraft> action) {
            this(waitTicks, overlay, null, 0, action);
        }
    }

    /** Ticks a world shot waits after a profile change: Iris rebuilds Complementary first, slowly on CI's software GL. */
    private static final int SETTLE = 300;

    private static final List<Step> STEPS = new ArrayList<>();
    private static int step = -1;
    private static int wait;
    private static int startupTicks;
    private static int shots;
    private static int failures;
    private static int waited;

    static {
        if (ON) {
            // a fresh install starts with Minecraft's accessibility screen, then the welcome screen
            STEPS.add(new Step(60, mc -> shot(mc, "00_accessibility")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new TitleScreen(true))));
            STEPS.add(new Step(80, mc -> shot(mc, "01_first_screen")));
            STEPS.add(new Step(1, mc -> {
                // the first start finished as a player does it: Balanced picked, "Let's go". The modpack ships no shader
                // settings, so this is what switches Complementary on with the network's start values.
                if (!(mc.screen instanceof LvWelcomeScreen welcome)) {
                    throw new IllegalStateException("the first start shows "
                        + (mc.screen == null ? "no screen" : mc.screen.getClass().getSimpleName()) + ", not the welcome screen");
                }
                welcome.finishWith(LvProfile.BALANCED);
            }));
            STEPS.add(new Step(60, mc -> shot(mc, "02_title")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new LvSettingsScreen(mc.screen, LvSettingsScreen.Tab.PROFILE))));
            STEPS.add(new Step(30, mc -> shot(mc, "03_settings_profile")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new LvSettingsScreen(new LvTitleScreen(false), LvSettingsScreen.Tab.SHADER))));
            STEPS.add(new Step(30, mc -> shot(mc, "04_settings_shader")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new LvSettingsScreen(new LvTitleScreen(false), LvSettingsScreen.Tab.DISPLAY))));
            STEPS.add(new Step(30, mc -> shot(mc, "05_settings_display")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new LvSettingsScreen(new LvTitleScreen(false), LvSettingsScreen.Tab.MENU))));
            STEPS.add(new Step(30, mc -> shot(mc, "06_settings_menu")));
            STEPS.add(new Step(1, mc -> {
                L.force("de_de");
                mc.setScreen(new LvTitleScreen(false));
            }));
            STEPS.add(new Step(40, mc -> shot(mc, "07_title_de")));
            STEPS.add(new Step(1, mc -> {
                // the welcome screen previews the game's language and would undo L.force, so set that instead (only
                // the code: Minecraft's own texts stay English, the layout check is about ours)
                mc.options.languageCode = "de_de";
                mc.setScreen(new LvWelcomeScreen(false));
            }));
            STEPS.add(new Step(40, mc -> shot(mc, "08_welcome_de")));
            STEPS.add(new Step(1, mc -> {
                mc.options.languageCode = "en_us";
                L.force(null);
                mc.options.guiScale().set(1);
                mc.setScreen(new LvTitleScreen(false));
            }));
            STEPS.add(new Step(40, mc -> shot(mc, "09_title_guiscale1")));
            STEPS.add(new Step(1, mc -> mc.options.guiScale().set(4)));
            STEPS.add(new Step(40, mc -> shot(mc, "10_title_guiscale4")));
            STEPS.add(new Step(1, mc -> {
                mc.options.guiScale().set(0);
                GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1280, 720);
            }));
            STEPS.add(new Step(40, mc -> shot(mc, "11_title_1280x720")));
            STEPS.add(new Step(1, mc -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 854, 480)));
            STEPS.add(new Step(40, mc -> shot(mc, "12_title_854x480")));
            STEPS.add(new Step(1, mc -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1920, 1080)));
            STEPS.add(new Step(30, mc -> mc.setScreen(new ReceivingLevelScreen(() -> false, ReceivingLevelScreen.Reason.OTHER))));
            STEPS.add(new Step(30, mc -> shot(mc, "13_loading_terrain")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new LvTitleScreen(false))));
            STEPS.add(new Step(20, mc -> mc.reloadResourcePacks()));
            STEPS.add(new Step(14, true, mc -> shot(mc, "14_loading_overlay")));
            STEPS.add(new Step(60, mc -> mc.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(mc.screen))));
            STEPS.add(new Step(40, mc -> shot(mc, "15_multiplayer")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new LvTitleScreen(false))));
            STEPS.add(new Step(20, mc -> {
                ServerData data = new ServerData("Autoshots", CONNECT_TO, ServerData.Type.OTHER);
                ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(CONNECT_TO), data, false, null);
            }));
            STEPS.add(new Step(40, mc -> shot(mc, "16_connecting")));
            // the shader in a real world: first as the welcome screen set it up, then every profile as the mod switches it
            STEPS.add(new Step(1, LvAutoShots::cancelConnecting));
            STEPS.add(new Step(20, LvAutoShots::createWorld));
            STEPS.add(new Step(20, false, mc -> mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null,
                6000, mc -> {
                    mc.options.hideGui = true;
                    mc.player.connection.sendCommand("gamerule doDaylightCycle false");
                    mc.player.connection.sendCommand("gamerule doWeatherCycle false");
                    mc.player.connection.sendCommand("weather clear");
                    mc.player.connection.sendCommand("time set 2000");
                    mc.player.setXRot(12f);
                    LullvaneClient.LOG.info("[autoshots] in the world, shader {} ({}), quality {}", LvShaders.current(),
                        LvShaders.currentPackName(), LvShaders.currentQuality());
                }));
            STEPS.add(new Step(SETTLE, mc -> worldShot(mc, "17_world_start", LvProfile.BALANCED)));
            int n = 18;
            for (LvProfile p : new LvProfile[] {LvProfile.PERFORMANCE, LvProfile.CINEMATIC, LvProfile.MAX_FPS, LvProfile.BALANCED}) {
                String name = n++ + "_world_" + p.id;
                STEPS.add(new Step(1, mc -> {
                    LullvaneClient.LOG.info("[autoshots] applying profile {}", p.id);
                    p.apply();
                    LvShaders.invalidate();
                }));
                STEPS.add(new Step(SETTLE, mc -> worldShot(mc, name, p)));
            }
            // a modpack update that brings a new Complementary: the old file is gone, but Iris still names it and the
            // player's settings are in its options file. On the next start the mod switches over and takes them along.
            String afterUpdate = n + "_world_after_update";
            STEPS.add(new Step(1, LvAutoShots::fakeComplementaryUpdate));
            STEPS.add(new Step(SETTLE, mc -> worldShot(mc, afterUpdate, LvProfile.BALANCED)));
            STEPS.add(new Step(40, mc -> {
                // ci/shots.sh checks this line: the walk-through got to the end, and how many files it must find
                LullvaneClient.LOG.info("[autoshots] done {} shots, {} failed steps", shots, failures);
                mc.stop();
            }));
        }
    }

    private LvAutoShots() {
    }

    /** Leaves "Connecting" the way its Cancel button does (the test server never answers). */
    private static void cancelConnecting(Minecraft mc) {
        if (!(mc.screen instanceof ConnectScreen screen)) {
            throw new IllegalStateException("not on the connect screen but " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()));
        }
        for (GuiEventListener child : screen.children()) {
            if (child instanceof Button b) {
                b.onPress();
                return;
            }
        }
        throw new IllegalStateException("the connect screen has no cancel button");
    }

    private static void createWorld(Minecraft mc) {
        LevelSettings settings = new LevelSettings("lvshots", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(),
            WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("lvshots", settings, new WorldOptions(7_321_904L, false, false),
            WorldPresets::createNormalWorldDimensions, mc.screen);
    }

    /**
     * What happens on the first start after such an update, with Iris pointed at a Complementary file that is not
     * installed. Its options file is the one the installed Complementary had, which is moved away for that.
     */
    private static void fakeComplementaryUpdate(Minecraft mc) {
        String file = LvShaders.packFile(LvShaders.Pack.COMPLEMENTARY);
        if (file == null) {
            throw new IllegalStateException("no Complementary installed");
        }
        String gone = "ComplementaryReimagined_r0.0.1.zip";
        try {
            Files.move(LvShaders.optionsFile(file), LvShaders.optionsFile(gone), StandardCopyOption.REPLACE_EXISTING);
            LvShaders.nameInIris(gone);
        } catch (IOException | ReflectiveOperationException e) {
            throw new IllegalStateException("could not set up the update", e);
        }
        LullvaneClient.LOG.info("[autoshots] Iris now names {}, which is not installed; the settings of {} are in its options file",
            gone, file);
        LvShaders.followUpdate();
    }

    /**
     * A screenshot in the world, after checking what the profile should have switched: Complementary on in the
     * profile's quality with the network's look, from an installed file and really rendering, or no shader.
     */
    private static void worldShot(Minecraft mc, String name, LvProfile profile) {
        LvShaders.invalidate();
        LvShaders.Quality want = profile.shader;
        LvShaders.Pack pack = LvShaders.current();
        LvShaders.Quality quality = LvShaders.currentQuality();
        boolean inUse = LvShaders.packInUse();
        boolean active = profile.isActive();
        LullvaneClient.LOG.info("[autoshots] {}: shader {} ({}), quality {}, rendering with a pack {}, profile {} active {}", name, pack,
            LvShaders.currentPackName(), quality, inUse, profile.id, active);
        String file = LvShaders.packFile(LvShaders.Pack.COMPLEMENTARY);
        if (file != null) {
            Path options = LvShaders.optionsFile(file);
            try {
                String text = Files.isRegularFile(options) ? Files.readString(options, StandardCharsets.UTF_8) : "(no file)";
                LullvaneClient.LOG.info("[autoshots] {}: options file {}", name, text.replace('\n', ' ').replace('\r', ' ').trim());
            } catch (IOException e) {
                LullvaneClient.LOG.warn("[autoshots] could not read {}", options, e);
            }
        }
        List<String> wrong = new ArrayList<>();
        if (want == null) {
            if (LvShaders.enabled() || inUse) {
                wrong.add("shaders should be off");
            }
        } else {
            if (pack != LvShaders.Pack.COMPLEMENTARY) {
                wrong.add("Complementary should be on, not " + pack);
            }
            if (quality != want) {
                wrong.add("quality should be " + want + ", not " + quality);
            }
            if (!inUse) {
                wrong.add("Iris renders without a pack (Complementary did not load, see Iris's lines above)");
            }
            String named = LvShaders.currentPackName();
            if (named == null || !Files.exists(LvShaders.packsDir().resolve(named))) {
                wrong.add("Iris names " + named + ", which is not installed");
            }
            if (file != null) {
                Properties options = LvShaders.readOptions(file);
                LvShaders.LOOK.forEach((k, v) -> {
                    if (!v.equals(options.getProperty(k))) {
                        wrong.add(k + " should be " + v + ", not " + options.getProperty(k));
                    }
                });
            }
        }
        if (!active) {
            wrong.add("profile " + profile.id + " is not shown as active");
        }
        shot(mc, name);
        if (!wrong.isEmpty()) {
            // counted like a failed step, which fails the CI job
            failures++;
            LullvaneClient.LOG.error("[autoshots] step {} failed: {}", name, String.join("; ", wrong));
        }
    }

    private static void shot(Minecraft mc, String name) {
        shots++;
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), msg -> LullvaneClient.LOG.info("[autoshots] {}", msg.getString()));
        LullvaneClient.LOG.info("[autoshots] {} ({}x{}, gui scale {}, screen {})", name, mc.getWindow().getWidth(), mc.getWindow().getHeight(),
            mc.getWindow().getGuiScale(), mc.screen == null ? "none" : mc.screen.getClass().getSimpleName());
    }

    public static void tick(Minecraft mc) {
        if (!ON) {
            return;
        }
        if (step < 0) {
            // one picture of the loading screen of the start itself
            if (mc.getOverlay() != null && !mc.isGameLoadFinished()) {
                if (++startupTicks == 30) {
                    shot(mc, "00_startup_loading");
                }
                return;
            }
            // start once the game has loaded and the first screen is up
            if (mc.getOverlay() != null || mc.screen == null || !mc.isGameLoadFinished()) {
                return;
            }
            step = 0;
            wait = STEPS.get(0).waitTicks;
            LullvaneClient.LOG.info("[autoshots] starting with {}", mc.screen.getClass().getSimpleName());
        }
        if (step >= STEPS.size()) {
            return;
        }
        Step s = STEPS.get(step);
        if (mc.getOverlay() != null && !s.overlay) {
            return;
        }
        if (--wait > 0) {
            return;
        }
        if (s.until != null && !s.until.test(mc)) {
            if (++waited < s.maxTicks) {
                return;
            }
            failures++;
            LullvaneClient.LOG.error("[autoshots] step {} failed: still waiting after {} ticks", step, waited);
        }
        waited = 0;
        try {
            s.action.accept(mc);
        } catch (Throwable e) {
            failures++;
            LullvaneClient.LOG.error("[autoshots] step {} failed", step, e);
        }
        step++;
        if (step < STEPS.size()) {
            wait = STEPS.get(step).waitTicks;
        }
    }
}
