package com.lullvane.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Reads which shader Iris runs, by reflection so the mod also runs without Iris, and opens Iris's own shader menu.
 * Lullvane never changes shader settings: Complementary Reimagined runs exactly as the player set it up in
 * Complementary's own menu (its defaults on a fresh install).
 */
public final class LvShaders {
    /** OTHER: a pack the player picked in Iris's own shader menu (it is on, but not Complementary). */
    public enum Pack { OFF, COMPLEMENTARY, OTHER }

    private static final String COMPLEMENTARY_PREFIX = "complementaryreimagined";
    private static final long LIST_CACHE_MS = 2000L;
    private static final long STATE_CACHE_MS = 500L;
    private static long listedAt = -1L;
    private static String[] listed = new String[0];
    private static long stateAt = -1L;
    private static Pack state = Pack.OFF;

    private LvShaders() {
    }

    /** Forgets cached state after a change. */
    public static void invalidate() {
        listedAt = -1L;
        stateAt = -1L;
    }

    private static String[] listPacks() {
        long now = System.currentTimeMillis();
        if (listedAt >= 0L && now - listedAt < LIST_CACHE_MS) {
            return listed;
        }
        listedAt = now;
        if (!Files.isDirectory(packsDir())) {
            return listed = new String[0];
        }
        try (Stream<Path> files = Files.list(packsDir())) {
            listed = files.map(p -> p.getFileName().toString())
                .filter(n -> !n.toLowerCase(Locale.ROOT).endsWith(".txt"))
                .toArray(String[]::new);
        } catch (IOException e) {
            listed = new String[0];
        }
        return listed;
    }

    public static boolean irisLoaded() {
        return FabricLoader.getInstance().isModLoaded("iris");
    }

    public static Path packsDir() {
        return FabricLoader.getInstance().getGameDir().resolve("shaderpacks");
    }

    /** The installed pack file for a choice, or null. The one Iris runs wins; otherwise the newest Complementary. */
    @Nullable
    public static String packFile(Pack pack) {
        if (pack != Pack.COMPLEMENTARY) {
            return null;
        }
        String[] files = listPacks();
        String current = currentPackName();
        if (current != null && current.toLowerCase(Locale.ROOT).startsWith(COMPLEMENTARY_PREFIX)) {
            for (String f : files) {
                if (f.equals(current)) {
                    return current;
                }
            }
        }
        String best = null;
        for (String f : files) {
            if (f.toLowerCase(Locale.ROOT).startsWith(COMPLEMENTARY_PREFIX) && (best == null || f.compareToIgnoreCase(best) > 0)) {
                best = f;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ Iris state

    private static Object irisConfig() throws ReflectiveOperationException {
        Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
        return iris.getMethod("getIrisConfig").invoke(null);
    }

    public static boolean enabled() {
        if (!irisLoaded()) {
            return false;
        }
        try {
            Object cfg = irisConfig();
            return (Boolean) cfg.getClass().getMethod("areShadersEnabled").invoke(cfg);
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * True while Iris really renders with a pack: false with shaders off, and also when the pack failed to compile and
     * Iris fell back to plain rendering.
     */
    public static boolean packInUse() {
        if (!irisLoaded()) {
            return false;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            return (Boolean) api.getMethod("isShaderPackInUse").invoke(inst);
        } catch (Throwable e) {
            return false;
        }
    }

    @Nullable
    public static String currentPackName() {
        if (!irisLoaded()) {
            return null;
        }
        try {
            Object cfg = irisConfig();
            Object name = cfg.getClass().getMethod("getShaderPackName").invoke(cfg);
            if (name instanceof Optional<?> opt) {
                return opt.map(Object::toString).orElse(null);
            }
            return name == null ? null : name.toString();
        } catch (Throwable e) {
            return null;
        }
    }

    public static Pack current() {
        long now = System.currentTimeMillis();
        if (stateAt >= 0L && now - stateAt < STATE_CACHE_MS) {
            return state;
        }
        stateAt = now;
        state = Pack.OFF;
        if (enabled()) {
            String name = currentPackName();
            String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
            if (n.startsWith(COMPLEMENTARY_PREFIX)) {
                state = Pack.COMPLEMENTARY;
            } else if (!n.isEmpty()) {
                state = Pack.OTHER;
            }
        }
        return state;
    }

    /** Iris's own shader screen (packs and every option), or null without Iris. */
    @Nullable
    public static Screen irisScreen(Screen parent) {
        if (!irisLoaded()) {
            return null;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            Method open = api.getMethod("openMainIrisScreenObj", Object.class);
            Object screen = open.invoke(inst, parent);
            return screen instanceof Screen s ? s : null;
        } catch (Throwable e) {
            LullvaneClient.LOG.warn("Could not open the Iris shader screen", e);
            return null;
        }
    }

}
