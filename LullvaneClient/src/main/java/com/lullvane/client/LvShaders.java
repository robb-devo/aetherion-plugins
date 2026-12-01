package com.lullvane.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Shaders through Iris (shipped with the Lullvane modpack), by reflection so the mod also runs without it: which pack
 * is on, switching packs, and AetherionLight's quality profiles, which are written to the pack's options file the same
 * way Iris's own shader menu does.
 */
public final class LvShaders {
    public enum Pack { OFF, AETHERION, COMPLEMENTARY }

    /** AetherionLight's profiles in its shaders.properties, lightest first. */
    public enum AlProfile {
        PERF("Aetherion_Perf", "shader.alprofile.perf"),
        BALANCED("Aetherion_Balanced", "shader.alprofile.balanced"),
        CINEMATIC("Aetherion_Cinematic", "shader.alprofile.cinematic"),
        BOSS("Aetherion_Boss", "shader.alprofile.boss");

        public final String id;
        public final String key;

        AlProfile(String id, String key) {
            this.id = id;
            this.key = key;
        }
    }

    private static final long LIST_CACHE_MS = 2000L;
    private static final long STATE_CACHE_MS = 500L;
    private static long listedAt = -1L;
    private static String[] listed = new String[0];
    private static long stateAt = -1L;
    private static Pack state = Pack.OFF;
    private static long alAt = -1L;
    private static AlProfile alState;

    private LvShaders() {
    }

    /** Forgets cached state after a change. */
    public static void invalidate() {
        listedAt = -1L;
        stateAt = -1L;
        alAt = -1L;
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

    /** The installed pack file for a choice, or null. The newest AetherionLight wins when there are several. */
    @Nullable
    public static String packFile(Pack pack) {
        String prefix = switch (pack) {
            case AETHERION -> "aetherionlight";
            case COMPLEMENTARY -> "complementaryreimagined";
            default -> null;
        };
        if (prefix == null) {
            return null;
        }
        String[] files = listPacks();
        String current = currentPackName();
        if (current != null && current.toLowerCase(Locale.ROOT).startsWith(prefix)) {
            for (String f : files) {
                if (f.equals(current)) {
                    return current;
                }
            }
        }
        String best = null;
        for (String f : files) {
            if (f.toLowerCase(Locale.ROOT).startsWith(prefix) && (best == null || f.compareToIgnoreCase(best) > 0)) {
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
            if (n.startsWith("aetherionlight")) {
                state = Pack.AETHERION;
            } else if (n.startsWith("complementaryreimagined")) {
                state = Pack.COMPLEMENTARY;
            }
        }
        return state;
    }

    /**
     * Turns shaders off or switches to a pack, optionally with an AetherionLight profile, then reloads Iris. Returns
     * false when Iris is missing or refused; the caller keeps its old state then.
     */
    public static boolean apply(Pack pack, @Nullable AlProfile profile) {
        if (!irisLoaded()) {
            return false;
        }
        try {
            String file = pack == Pack.OFF ? null : packFile(pack);
            if (pack != Pack.OFF && file == null) {
                return false;
            }
            if (file != null && pack == Pack.AETHERION && profile != null) {
                writeProfile(file, profile);
            }
            Object cfg = irisConfig();
            Class<?> c = cfg.getClass();
            if (file != null) {
                c.getMethod("setShaderPackName", String.class).invoke(cfg, file);
            }
            c.getMethod("setShadersEnabled", boolean.class).invoke(cfg, pack != Pack.OFF);
            c.getMethod("save").invoke(cfg);
            Class.forName("net.irisshaders.iris.Iris").getMethod("reload").invoke(null);
            invalidate();
            return true;
        } catch (Throwable e) {
            invalidate();
            LullvaneClient.LOG.warn("Could not change shaders through Iris", e);
            return false;
        }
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

    // ------------------------------------------------------------------ AetherionLight profiles

    /** The AetherionLight profile whose values are set in the pack's options file, or null. */
    @Nullable
    public static AlProfile currentAlProfile() {
        long now = System.currentTimeMillis();
        if (alAt >= 0L && now - alAt < LIST_CACHE_MS) {
            return alState;
        }
        alAt = now;
        alState = readAlProfile();
        return alState;
    }

    @Nullable
    private static AlProfile readAlProfile() {
        String file = packFile(Pack.AETHERION);
        if (file == null) {
            return null;
        }
        Properties set = readOptions(file);
        for (AlProfile p : AlProfile.values()) {
            Properties want = profileValues(file, p);
            if (want == null || want.isEmpty()) {
                continue;
            }
            boolean all = true;
            for (String k : want.stringPropertyNames()) {
                String have = set.getProperty(k);
                if (have == null || !same(have, want.getProperty(k))) {
                    all = false;
                    break;
                }
            }
            if (all) {
                return p;
            }
        }
        return null;
    }

    private static boolean same(String a, String b) {
        if (a.equalsIgnoreCase(b)) {
            return true;
        }
        try {
            return Double.parseDouble(a) == Double.parseDouble(b);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static Path optionsFile(String packFile) {
        return packsDir().resolve(packFile + ".txt");
    }

    private static Properties readOptions(String packFile) {
        Properties p = new Properties();
        Path f = optionsFile(packFile);
        if (Files.isRegularFile(f)) {
            try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException e) {
                LullvaneClient.LOG.warn("Could not read {}", f, e);
            }
        }
        return p;
    }

    /** A profile line of the pack's shaders.properties as option values ("!X" is X=false, a bare "X" is X=true). */
    @Nullable
    static Properties profileValues(String packFile, AlProfile profile) {
        Path pack = packsDir().resolve(packFile);
        String line = null;
        try {
            if (Files.isDirectory(pack)) {
                Path props = pack.resolve("shaders/shaders.properties");
                if (Files.isRegularFile(props)) {
                    line = findProfile(Files.readString(props, StandardCharsets.ISO_8859_1), profile.id);
                }
            } else if (Files.isRegularFile(pack)) {
                try (ZipFile zip = new ZipFile(pack.toFile())) {
                    ZipEntry e = zip.getEntry("shaders/shaders.properties");
                    if (e != null) {
                        try (InputStream in = zip.getInputStream(e)) {
                            line = findProfile(new String(in.readAllBytes(), StandardCharsets.ISO_8859_1), profile.id);
                        }
                    }
                }
            }
        } catch (IOException e) {
            LullvaneClient.LOG.warn("Could not read the profiles of {}", packFile, e);
        }
        if (line == null) {
            return null;
        }
        Properties out = new Properties();
        for (String tok : line.trim().split("\\s+")) {
            if (tok.isEmpty() || tok.startsWith("profile.")) {
                continue;
            }
            int eq = tok.indexOf('=');
            if (eq > 0) {
                out.setProperty(tok.substring(0, eq), tok.substring(eq + 1));
            } else if (tok.startsWith("!")) {
                out.setProperty(tok.substring(1), "false");
            } else {
                out.setProperty(tok, "true");
            }
        }
        return out;
    }

    @Nullable
    private static String findProfile(String text, String id) {
        String key = "profile." + id;
        StringBuilder joined = new StringBuilder();
        String[] lines = text.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i].trim();
            if (!l.startsWith(key)) {
                continue;
            }
            String rest = l.substring(key.length()).trim();
            if (!rest.startsWith("=")) {
                continue;
            }
            joined.append(rest.substring(1));
            // properties continuation lines
            while (joined.length() > 0 && joined.charAt(joined.length() - 1) == '\\' && i + 1 < lines.length) {
                joined.setLength(joined.length() - 1);
                joined.append(' ').append(lines[++i].trim());
            }
            return joined.toString();
        }
        return null;
    }

    private static void writeProfile(String packFile, AlProfile profile) throws IOException {
        Properties want = profileValues(packFile, profile);
        if (want == null) {
            throw new IOException("Profile " + profile.id + " not found in " + packFile);
        }
        Properties p = readOptions(packFile);
        for (String k : want.stringPropertyNames()) {
            p.setProperty(k, want.getProperty(k));
        }
        Path f = optionsFile(packFile);
        Files.createDirectories(f.getParent());
        try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
            p.store(w, null);
        }
    }

    /** Short name of the active choice for the profile cards. */
    public static String alProfileName(AlProfile p) {
        return L.t(p.key);
    }

    /** True while Minecraft has a world loaded (shader reloads then take a few seconds). */
    public static boolean inWorld() {
        return Minecraft.getInstance().level != null;
    }
}
