package com.lullvane.client;

import com.lullvane.client.ui.LvSettingsScreen;
import com.lullvane.client.ui.LvTitleScreen;
import com.lullvane.client.ui.LvWelcomeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Test helper for CI only (-Dlullvane.autoshots=true): walks through the Lullvane screens in a real client and saves a
 * screenshot of each into screenshots/, then quits. Does nothing in normal play.
 */
public final class LvAutoShots {
    private static final boolean ON = Boolean.getBoolean("lullvane.autoshots");
    private static final String CONNECT_TO = System.getProperty("lullvane.autoshots.connect", "127.0.0.1:25599");

    /** {@code overlay}: the step may run while the loading screen is up (all others wait for it to end). */
    private record Step(int waitTicks, boolean overlay, Consumer<Minecraft> action) {
        Step(int waitTicks, Consumer<Minecraft> action) {
            this(waitTicks, false, action);
        }
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static int step = -1;
    private static int wait;
    private static int startupTicks;
    private static int shots;
    private static int failures;

    static {
        if (ON) {
            // a fresh install starts with Minecraft's accessibility screen, then the welcome screen
            STEPS.add(new Step(60, mc -> shot(mc, "00_accessibility")));
            STEPS.add(new Step(1, mc -> mc.setScreen(new TitleScreen(true))));
            STEPS.add(new Step(80, mc -> shot(mc, "01_first_screen")));
            STEPS.add(new Step(1, mc -> {
                LvConfig.get().setupDone = true;
                mc.setScreen(new LvTitleScreen(false));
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
            STEPS.add(new Step(40, mc -> {
                // ci/shots.sh checks this line: the walk-through got to the end, and how many files it must find
                LullvaneClient.LOG.info("[autoshots] done {} shots, {} failed steps", shots, failures);
                mc.stop();
            }));
        }
    }

    private LvAutoShots() {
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
