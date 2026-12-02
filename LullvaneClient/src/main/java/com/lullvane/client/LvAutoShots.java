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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Test helper for CI only (-Dlullvane.autoshots=true): checks the start code (a Max FPS PC keeps shaders off, the
 * recommended profile switches Complementary on before the welcome screen, a pack the player picked stays), walks
 * through the Lullvane screens in a real client and saves a screenshot of each into screenshots/, then opens a
 * singleplayer world and switches through the graphics profiles
 * (checking that each one really runs Complementary in its quality with the network's look, or no shader), makes a
 * player's own changes in the shader settings, plays a modpack update that brings a new Complementary (the changes must
 * come along), then quits. Does nothing in normal play.
 */
public final class LvAutoShots {
    private static final boolean ON = Boolean.getBoolean("lullvane.autoshots");
    /** CI's software rendering would always be recommended Max FPS; the walk-through picks the recommendation instead. */
    private static final String RECOMMEND = System.getProperty("lullvane.autoshots.recommend", "");
    private static final String CONNECT_TO = System.getProperty("lullvane.autoshots.connect", "127.0.0.1:25599");
    /** {@code sky}: only the sky walk-through (LvSky's bodies and LvWeather's mist and snow under Complementary). */
    private static final String ONLY = System.getProperty("lullvane.autoshots.only", "");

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

    /**
     * A player's own changes in Iris's shader menu on top of the network's look: one look value back at its default
     * (Iris then keeps no line for it, so null) and one other option changed. Lullvane must never write over them.
     */
    private static final Map<String, String> OWN = ownSettings();
    /** The Complementary version a pretend modpack update replaced. */
    private static final String GONE = "ComplementaryReimagined_r0.0.1.zip";
    /** A pack a player picked in Iris's own menu (only its name matters here, it is never loaded). */
    private static final String OTHER = "SomeOtherPack.zip";
    /**
     * An option that Complementary's quality levels set (Light: -1). The player turns it back to its default before the
     * update; writing the quality again would undo that.
     */
    private static final String QUALITY_KEY = "ENTITY_SHADOW";

    private static final List<Step> STEPS = new ArrayList<>();
    private static int step = -1;
    private static int wait;
    private static int startupTicks;
    private static int shots;
    private static int failures;
    private static int waited;
    private static boolean maxFpsChecked;

    static {
        if (ON && "sky".equals(ONLY)) {
            skySteps();
        } else if (ON) {
            // a fresh install starts with Minecraft's accessibility screen, then the welcome screen
            STEPS.add(new Step(60, mc -> shot(mc, "00_accessibility")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new TitleScreen(true))));
            STEPS.add(new Step(80, mc -> shot(mc, "01_first_screen")));
            // the start code already ran: with Performance recommended, Complementary is on in Light with the start values
            STEPS.add(new Step(1, LvAutoShots::checkFirstStart));
            // a pack the player picked stays; Complementary switched on in the Shaders tab before it was set up
            STEPS.add(new Step(1, LvAutoShots::checkPickedPack));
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
            STEPS.add(new Step(SETTLE, mc -> worldShot(mc, "17_world_start", LvProfile.BALANCED, LvShaders.LOOK)));
            int n = 18;
            for (LvProfile p : new LvProfile[] {LvProfile.PERFORMANCE, LvProfile.CINEMATIC, LvProfile.MAX_FPS, LvProfile.BALANCED}) {
                String name = n++ + "_world_" + p.id;
                STEPS.add(new Step(1, mc -> {
                    LullvaneClient.LOG.info("[autoshots] applying profile {}", p.id);
                    p.apply();
                    LvShaders.invalidate();
                }));
                STEPS.add(new Step(SETTLE, mc -> worldShot(mc, name, p, LvShaders.LOOK)));
            }
            // the player's own changes, then a profile picked again: the look is not written over them
            String own = n++ + "_world_own_settings";
            STEPS.add(new Step(1, LvAutoShots::changeOwnSettings));
            STEPS.add(new Step(SETTLE, mc -> worldShot(mc, own, LvProfile.PERFORMANCE, OWN)));
            // a modpack update that brings a new Complementary: the old file is gone, but Iris still names it and the
            // player's settings are in its options file. The next start switches over and takes them along.
            String afterUpdate = n + "_world_after_update";
            STEPS.add(new Step(1, LvAutoShots::fakeComplementaryUpdate));
            STEPS.add(new Step(SETTLE, mc -> worldShot(mc, afterUpdate, LvProfile.PERFORMANCE, OWN)));
            STEPS.add(new Step(40, mc -> {
                // ci/shots.sh checks this line: the walk-through got to the end, and how many files it must find
                LullvaneClient.LOG.info("[autoshots] done {} shots, {} failed steps", shots, failures);
                mc.stop();
            }));
        }
    }

    private LvAutoShots() {
    }

    /**
     * The sky under Complementary (Balanced, as a player's first start sets it up): each Lullvane body at night, the giant
     * by day and at dusk, then the same view of the land clear, in mist and in snow. Fails if Complementary is not
     * rendering or the bodies did not load.
     */
    private static void skySteps() {
        STEPS.add(new Step(60, mc -> mc.setScreen(new TitleScreen(true))));
        STEPS.add(new Step(80, mc -> {
            if (!(mc.screen instanceof LvWelcomeScreen welcome)) {
                throw new IllegalStateException("the first start shows "
                    + (mc.screen == null ? "no screen" : mc.screen.getClass().getSimpleName()) + ", not the welcome screen");
            }
            welcome.finishWith(LvProfile.BALANCED);
        }));
        STEPS.add(new Step(60, LvAutoShots::createWorld));
        STEPS.add(new Step(20, false, mc -> mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null,
            6000, mc -> {
                mc.options.hideGui = true;
                mc.player.connection.sendCommand("gamerule doDaylightCycle false");
                mc.player.connection.sendCommand("gamerule doWeatherCycle false");
                mc.player.connection.sendCommand("weather clear");
                mc.player.connection.sendCommand("time set 18000");
                LullvaneClient.LOG.info("[autoshots] sky: in the world, shader {} ({}), quality {}, {} sky bodies", LvShaders.current(),
                    LvShaders.currentPackName(), LvShaders.currentQuality(), com.lullvane.client.render.LvSky.count());
            }));
        STEPS.add(new Step(SETTLE, mc -> {
            if (!LvShaders.packInUse()) {
                fail("sky_shader", "Complementary is not rendering (Iris uses no pack)");
            }
            if (com.lullvane.client.render.LvSky.count() != 3) {
                fail("sky_bodies", com.lullvane.client.render.LvSky.count() + " sky bodies loaded, not 3");
            }
            lookAtBody(mc, 2, 0f);
        }));
        STEPS.add(new Step(40, mc -> shot(mc, "sky_01_night_giant")));
        STEPS.add(new Step(1, mc -> lookAtBody(mc, 1, 0f)));
        STEPS.add(new Step(40, mc -> shot(mc, "sky_02_night_ember")));
        STEPS.add(new Step(1, mc -> lookAtBody(mc, 0, 0f)));
        STEPS.add(new Step(40, mc -> shot(mc, "sky_03_night_pale")));
        STEPS.add(new Step(1, mc -> mc.player.connection.sendCommand("time set 6000")));
        STEPS.add(new Step(100, mc -> lookAtBody(mc, 2, 0f)));
        STEPS.add(new Step(40, mc -> shot(mc, "sky_04_day_giant")));
        STEPS.add(new Step(1, mc -> mc.player.connection.sendCommand("time set 12600")));
        STEPS.add(new Step(100, mc -> lookAtBody(mc, 2, 0f)));
        STEPS.add(new Step(40, mc -> shot(mc, "sky_05_dusk_giant")));
        // the land: clear, then Lullvane mist, then snow (the same view each time)
        STEPS.add(new Step(1, mc -> {
            mc.player.connection.sendCommand("time set 3000");
            lookAtBody(mc, 2, 8f);
        }));
        STEPS.add(new Step(100, mc -> {
            lookAtBody(mc, 2, 8f);
            shot(mc, "sky_06_land_clear");
        }));
        STEPS.add(new Step(1, mc -> LvWeather.set(LvWeather.Kind.MIST, 1f, 2f)));
        STEPS.add(new Step(200, mc -> {
            LullvaneClient.LOG.info("[autoshots] sky: mist, rain level {}, biome counts as {}", mc.level.getRainLevel(1f), LvWeather.precipitation());
            shot(mc, "sky_07_land_mist");
        }));
        STEPS.add(new Step(1, mc -> LvWeather.set(LvWeather.Kind.MIST, 0.5f, 1f)));
        STEPS.add(new Step(160, mc -> shot(mc, "sky_08_land_mist_half")));
        STEPS.add(new Step(1, mc -> LvWeather.set(LvWeather.Kind.SNOW, 1f, 1f)));
        STEPS.add(new Step(220, mc -> shot(mc, "sky_09_land_snow")));
        STEPS.add(new Step(1, mc -> {
            LvWeather.set(LvWeather.Kind.MIST, 1f, 1f);
            mc.player.connection.sendCommand("time set 18000");
        }));
        STEPS.add(new Step(220, mc -> shot(mc, "sky_10_night_mist")));
        STEPS.add(new Step(40, mc -> {
            LullvaneClient.LOG.info("[autoshots] done {} shots, {} failed steps", shots, failures);
            mc.stop();
        }));
    }

    /**
     * Turns the camera toward sky body {@code i} (LvSky), {@code below} degrees lower (positive looks down toward the land
     * under it).
     */
    private static void lookAtBody(Minecraft mc, int i, float below) {
        float[] d = com.lullvane.client.render.LvSky.direction(i);
        if (d == null || mc.player == null) {
            throw new IllegalStateException("no sky body " + i);
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-d[0], d[2]));
        float pitch = (float) -Math.toDegrees(Math.asin(Math.max(-1f, Math.min(1f, d[1])))) + below;
        if (below > 0f) {
            pitch = below;
        }
        mc.player.setYRot(yaw);
        mc.player.yRotO = yaw;
        mc.player.setYHeadRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.xRotO = pitch;
    }

    /** The recommended profile the walk-through asks for (-Dlullvane.autoshots.recommend), or null. */
    @Nullable
    static LvProfile recommendation() {
        return ON ? LvProfile.byId(RECOMMEND) : null;
    }

    private static void checkFirstStart(Minecraft mc) {
        LvShaders.invalidate();
        LvProfile rec = LvProfile.recommended();
        LvShaders.Quality quality = LvShaders.currentQuality();
        LullvaneClient.LOG.info("[autoshots] first start, recommended {}: shader {} ({}), quality {}, set up {}", rec.id, LvShaders.current(),
            LvShaders.currentPackName(), quality, LvConfig.get().complementarySetUp);
        List<String> wrong = new ArrayList<>();
        if (rec.shader == null) {
            wrong.add("the walk-through needs a recommended profile with a shader (-Dlullvane.autoshots.recommend)");
        } else {
            if (LvShaders.current() != LvShaders.Pack.COMPLEMENTARY) {
                wrong.add("Complementary should be on before the welcome screen is done, not " + LvShaders.current());
            }
            if (quality != rec.shader) {
                wrong.add("quality should be " + rec.shader + ", not " + quality);
            }
            if (!LvConfig.get().complementarySetUp) {
                wrong.add("Complementary should count as set up");
            }
            String file = LvShaders.packFile(LvShaders.Pack.COMPLEMENTARY);
            if (file != null) {
                Properties options = LvShaders.readOptions(file);
                LvShaders.LOOK.forEach((k, v) -> {
                    if (!v.equals(options.getProperty(k))) {
                        wrong.add(k + " should be " + v + ", not " + options.getProperty(k));
                    }
                });
            }
        }
        if (!wrong.isEmpty()) {
            fail("first_start", String.join("; ", wrong));
        }
    }

    /**
     * While the game still loads, before the start code: a fresh install names no shader pack, and a PC recommended Max
     * FPS (no shader) keeps it that way.
     */
    private static void checkMaxFpsStart() {
        String before = LvShaders.currentPackName();
        LvShaders.firstStart(LvProfile.MAX_FPS.shader);
        LvShaders.invalidate();
        String after = LvShaders.currentPackName();
        LullvaneClient.LOG.info("[autoshots] fresh install: Iris names {}; after the start code for Max FPS {}", before, after);
        if (before != null || after != null || LvConfig.get().complementarySetUp) {
            fail("max_fps_start", "a fresh install should name no shader pack and keep it so for Max FPS, but Iris named " + before
                + ", then " + after + " (set up " + LvConfig.get().complementarySetUp + ")");
        }
    }

    /**
     * A player who picked another pack in Iris's own menu before Lullvane ever set up Complementary: the start code leaves
     * that pack alone. When they then switch Complementary on in Lullvane's Shaders tab, it starts with the network's
     * start values in Balanced. Afterwards the state is the first start's again.
     */
    private static void checkPickedPack(Minecraft mc) {
        String name = "picked_pack";
        LvConfig c = LvConfig.get();
        String file = LvShaders.packFile(LvShaders.Pack.COMPLEMENTARY);
        if (file == null) {
            throw new IllegalStateException("no Complementary installed");
        }
        Path options = LvShaders.optionsFile(file);
        // a name that is no Complementary file (anything starting with its name would count as an installed pack)
        Path kept = options.resolveSibling("lvshots-kept-options");
        List<String> wrong = new ArrayList<>();
        try {
            if (Files.exists(options)) {
                Files.move(options, kept, StandardCopyOption.REPLACE_EXISTING);
            }
            LvShaders.nameInIris(OTHER);
            c.complementarySetUp = false;
            LullvaneClient.afterGameLoad();
            LvShaders.invalidate();
            if (!OTHER.equals(LvShaders.currentPackName())) {
                wrong.add("the start code replaced the pack the player picked (" + OTHER + ") with " + LvShaders.currentPackName());
            }
            if (Files.exists(options)) {
                wrong.add("the start code wrote Complementary options although another pack was picked");
            }
            // what the Shaders tab's Complementary button does
            LvShaders.apply(LvShaders.Pack.COMPLEMENTARY, null);
            LvShaders.invalidate();
            LvShaders.Quality quality = LvShaders.currentQuality();
            LullvaneClient.LOG.info("[autoshots] another pack picked, then Complementary in the Shaders tab: shader {} ({}), quality {}, set up {}",
                LvShaders.current(), LvShaders.currentPackName(), quality, c.complementarySetUp);
            if (LvShaders.current() != LvShaders.Pack.COMPLEMENTARY) {
                wrong.add("the Shaders tab should switch Complementary on, not " + LvShaders.current());
            }
            if (quality != LvShaders.Quality.BALANCED) {
                wrong.add("a Complementary never set up should start in Balanced, not " + quality);
            }
            Properties set = LvShaders.readOptions(file);
            LvShaders.LOOK.forEach((k, v) -> {
                if (!v.equals(set.getProperty(k))) {
                    wrong.add(k + " should be " + v + ", not " + set.getProperty(k));
                }
            });
            if (!c.complementarySetUp) {
                wrong.add("Complementary should count as set up");
            }
        } catch (IOException | ReflectiveOperationException e) {
            throw new IllegalStateException("could not set up the picked pack", e);
        } finally {
            c.complementarySetUp = true;
            try {
                if (Files.exists(kept)) {
                    Files.move(kept, options, StandardCopyOption.REPLACE_EXISTING);
                }
                LvShaders.nameInIris(file);
            } catch (IOException | ReflectiveOperationException e) {
                LullvaneClient.LOG.error("[autoshots] could not restore the first start's shader state", e);
            }
            LvShaders.invalidate();
        }
        if (!wrong.isEmpty()) {
            fail(name, String.join("; ", wrong));
        }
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

    private static Map<String, String> ownSettings() {
        Map<String, String> own = new HashMap<>(LvShaders.LOOK);
        own.put("NIGHT_STAR_AMOUNT", null);
        own.put("SELECT_OUTLINE", "3");
        return own;
    }

    /** Counted like a failed step, which fails the CI job (ci/shots.sh looks for this line). */
    private static void fail(String name, String why) {
        failures++;
        LullvaneClient.LOG.error("[autoshots] step {} failed: {}", name, why);
    }

    /** As if the player changed {@link #OWN} in Iris's shader menu and then picked the profile Performance. */
    private static void changeOwnSettings(Minecraft mc) {
        String file = LvShaders.packFile(LvShaders.Pack.COMPLEMENTARY);
        if (file == null) {
            throw new IllegalStateException("no Complementary installed");
        }
        Properties p = LvShaders.readOptions(file);
        OWN.forEach((k, v) -> {
            if (v == null) {
                p.remove(k);
            } else {
                p.setProperty(k, v);
            }
        });
        try {
            LvShaders.storeOptions(file, p);
        } catch (IOException e) {
            throw new IllegalStateException("could not write " + file + ".txt", e);
        }
        LullvaneClient.LOG.info("[autoshots] own settings in the shader options, then applying profile performance");
        LvProfile.PERFORMANCE.apply();
        LvShaders.invalidate();
    }

    /**
     * The first start after such an update, as it really happens: Iris names a Complementary file that is not installed
     * any more and renders without a shader, and the player's settings are in that file's options. Then the mod's own
     * start code runs.
     */
    private static void fakeComplementaryUpdate(Minecraft mc) {
        String name = "update";
        String file = LvShaders.packFile(LvShaders.Pack.COMPLEMENTARY);
        if (file == null) {
            throw new IllegalStateException("no Complementary installed");
        }
        Properties before;
        String light;
        try {
            // the player also turned one of the quality options back to its default (Iris then keeps no line for it)
            Properties own = LvShaders.readOptions(file);
            light = own.getProperty(QUALITY_KEY);
            if (light == null) {
                throw new IllegalStateException(QUALITY_KEY + " should be set by Performance");
            }
            own.remove(QUALITY_KEY);
            LvShaders.storeOptions(file, own);
            before = LvShaders.readOptions(file);
            Files.move(LvShaders.optionsFile(file), LvShaders.optionsFile(GONE), StandardCopyOption.REPLACE_EXISTING);
            LvShaders.nameInIris(GONE);
            LvShaders.reloadIris();
        } catch (IOException | ReflectiveOperationException e) {
            throw new IllegalStateException("could not set up the update", e);
        }
        LvShaders.invalidate();
        if (LvShaders.packInUse() || !GONE.equals(LvShaders.currentPackName())) {
            fail(name, "after the pretend update Iris should name " + GONE + " and render without a pack, but names "
                + LvShaders.currentPackName() + ", rendering with a pack " + LvShaders.packInUse());
        }
        LullvaneClient.LOG.info("[autoshots] Iris names {}, which is not installed, and renders without a pack; the settings of {} are"
            + " in its options file. Running the start code as for a player who never finished the welcome screen.", GONE, file);
        // quick play can keep a player from ever seeing the welcome screen; the update must be followed all the same
        LvConfig.get().setupDone = false;
        LullvaneClient.afterGameLoad();
        LvConfig.get().setupDone = true;
        if (Files.exists(LvShaders.optionsFile(GONE)) || !Files.exists(LvShaders.optionsFile(file))) {
            fail(name, "the options of " + GONE + " should have moved to " + file);
        } else {
            // moved as they were: no start values, no quality written over the player's own changes
            Map<Object, Object> was = new TreeMap<>(before);
            Map<Object, Object> now = new TreeMap<>(LvShaders.readOptions(file));
            if (!was.equals(now)) {
                fail(name, "the options should arrive exactly as they were: before " + was + ", after " + now);
            }
        }
        // Performance's value back, so the picture below checks the profile as before
        try {
            Properties p = LvShaders.readOptions(file);
            p.setProperty(QUALITY_KEY, light);
            LvShaders.storeOptions(file, p);
            LvShaders.reloadIris();
        } catch (IOException | ReflectiveOperationException e) {
            throw new IllegalStateException("could not put " + QUALITY_KEY + " back", e);
        }
        LvShaders.invalidate();
    }

    /**
     * A screenshot in the world, after checking what the profile should have switched: Complementary on in the
     * profile's quality, from an installed file and really rendering, with these option values (null: no line, the
     * default), or no shader.
     */
    private static void worldShot(Minecraft mc, String name, LvProfile profile, Map<String, String> expect) {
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
                expect.forEach((k, v) -> {
                    String have = options.getProperty(k);
                    if (!Objects.equals(v, have)) {
                        wrong.add(k + " should be " + (v == null ? "unset" : v) + ", not " + (have == null ? "unset" : have));
                    }
                });
            }
        }
        if (!active) {
            wrong.add("profile " + profile.id + " is not shown as active");
        }
        shot(mc, name);
        if (!wrong.isEmpty()) {
            fail(name, String.join("; ", wrong));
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
                if (!maxFpsChecked) {
                    maxFpsChecked = true;
                    checkMaxFpsStart();
                }
                if (++startupTicks == 30) {
                    shot(mc, "00_startup_loading");
                }
                return;
            }
            // start once the game has loaded and the first screen is up
            if (mc.getOverlay() != null || mc.screen == null || !mc.isGameLoadFinished()) {
                return;
            }
            if (!maxFpsChecked) {
                maxFpsChecked = true;
                fail("max_fps_start", "never ran: the game had loaded before the walk-through's first tick");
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
