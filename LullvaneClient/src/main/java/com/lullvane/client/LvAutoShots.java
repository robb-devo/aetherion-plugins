package com.lullvane.client;

import com.lullvane.client.ui.LvSettingsScreen;
import com.lullvane.client.ui.LvTitleScreen;
import com.lullvane.client.ui.LvWelcomeScreen;
import net.fabricmc.loader.api.FabricLoader;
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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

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
    private static String shaderBefore = "";

    static {
        if (ON) {
            // a fresh install starts with Minecraft's accessibility screen, then the welcome screen
            STEPS.add(new Step(60, mc -> shot(mc, "00_accessibility")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new TitleScreen(true))));
            STEPS.add(new Step(80, mc -> shot(mc, "01_first_screen")));
            // Lullvane never touches shaders: the start left Iris's settings as the modpack brought them
            STEPS.add(new Step(1, mc -> shaderBefore = shaderState()));
            STEPS.add(new Step(1, mc -> {
                // the first start finished as a player does it: Balanced picked, "Let's go"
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
            // a real world: every profile, and none of them may change a shader setting
            STEPS.add(new Step(1, LvAutoShots::cancelConnecting));
            STEPS.add(new Step(10, mc -> mc.setScreen(new net.minecraft.client.gui.screens.DisconnectedScreen(new LvTitleScreen(false),
                net.minecraft.network.chat.Component.translatable("connect.failed"),
                net.minecraft.network.chat.Component.translatable("disconnect.timeout")))));
            STEPS.add(new Step(30, mc -> shot(mc, "16b_disconnected")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new LvTitleScreen(false))));
            STEPS.add(new Step(20, LvAutoShots::createWorld));
            STEPS.add(new Step(20, false, mc -> mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null,
                6000, mc -> {
                    mc.options.hideGui = true;
                    mc.player.connection.sendCommand("gamerule doDaylightCycle false");
                    mc.player.connection.sendCommand("gamerule doWeatherCycle false");
                    mc.player.connection.sendCommand("weather clear");
                    mc.player.connection.sendCommand("time set 2000");
                    mc.player.setXRot(12f);
                }));
            STEPS.add(new Step(SETTLE, mc -> worldShot(mc, "17_world_start", LvProfile.BALANCED)));
            int n = 18;
            for (LvProfile p : new LvProfile[] {LvProfile.PERFORMANCE, LvProfile.CINEMATIC, LvProfile.MAX_FPS, LvProfile.BALANCED}) {
                String name = n++ + "_world_" + p.id;
                STEPS.add(new Step(1, mc -> {
                    LullvaneClient.LOG.info("[autoshots] applying profile {}", p.id);
                    p.apply();
                }));
                STEPS.add(new Step(SETTLE, mc -> worldShot(mc, name, p)));
            }
            STEPS.add(new Step(40, mc -> {
                // ci/shots.sh checks this line: the walk-through got to the end, and how many files it must find
                LullvaneClient.LOG.info("[autoshots] done {} shots, {} failed steps", shots, failures);
                mc.stop();
            }));
        }
    }

    private LvAutoShots() {
    }

    /** The recommended profile the walk-through asks for (-Dlullvane.autoshots.recommend), or null. */
    @Nullable
    static LvProfile recommendation() {
        return ON ? LvProfile.byId(RECOMMEND) : null;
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


    /** Counted like a failed step, which fails the CI job (ci/shots.sh looks for this line). */
    private static void fail(String name, String why) {
        failures++;
        LullvaneClient.LOG.error("[autoshots] step {} failed: {}", name, why);
    }

    /** Iris's settings and the options of every shader pack, as text: Lullvane must never change any of it. */
    private static String shaderState() {
        StringBuilder sb = new StringBuilder();
        Path iris = FabricLoader.getInstance().getConfigDir().resolve("iris.properties");
        try {
            if (Files.isRegularFile(iris)) {
                // without Iris's own date line, which it writes on every save
                Files.readAllLines(iris, StandardCharsets.ISO_8859_1).stream().filter(l -> !l.startsWith("#"))
                    .forEach(l -> sb.append(l).append('\n'));
            }
            if (Files.isDirectory(LvShaders.packsDir())) {
                try (Stream<Path> files = Files.list(LvShaders.packsDir())) {
                    for (Path f : files.filter(f -> f.toString().endsWith(".txt")).sorted().toList()) {
                        sb.append(f.getFileName()).append(":\n");
                        Files.readAllLines(f, StandardCharsets.ISO_8859_1).stream().filter(l -> !l.startsWith("#"))
                            .forEach(l -> sb.append(l).append('\n'));
                    }
                }
            }
        } catch (IOException e) {
            sb.append("unreadable: ").append(e);
        }
        return sb.toString();
    }

    /** A screenshot in the world, after checking that the profile is shown as active and no shader setting changed. */
    private static void worldShot(Minecraft mc, String name, LvProfile profile) {
        String now = shaderState();
        LullvaneClient.LOG.info("[autoshots] {}: shader {} ({}), profile {} active {}", name, LvShaders.current(),
            LvShaders.currentPackName(), profile.id, profile.isActive());
        List<String> wrong = new ArrayList<>();
        if (!now.equals(shaderBefore)) {
            wrong.add("shader settings changed from [" + shaderBefore.replace('\n', ' ') + "] to [" + now.replace('\n', ' ') + "]");
        }
        if (!profile.isActive()) {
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
