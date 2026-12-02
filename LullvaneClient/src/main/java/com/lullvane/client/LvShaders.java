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
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Shaders through Iris (shipped with the Lullvane modpack), by reflection so the mod also runs without it: which pack
 * is on, switching packs, and the Lullvane Shader's quality profiles, which are written to the pack's options file the
 * same way Iris's own shader menu does. The Lullvane Shader was called AetherionLight before 2.0; an old copy is still
 * recognised.
 */
public final class LvShaders {
    /** OTHER: a pack the player picked in Iris's own shader menu (it is on, but none of ours). */
    public enum Pack { OFF, LULLVANE, COMPLEMENTARY, OTHER }

    /** The Lullvane Shader's profiles in its shaders.properties, lightest first (legacyId: the AetherionLight name). */
    public enum AlProfile {
        PERF("Lullvane_Perf", "Aetherion_Perf", "shader.alprofile.perf"),
        BALANCED("Lullvane_Balanced", "Aetherion_Balanced", "shader.alprofile.balanced"),
        CINEMATIC("Lullvane_Cinematic", "Aetherion_Cinematic", "shader.alprofile.cinematic"),
        BOSS("Lullvane_Boss", "Aetherion_Boss", "shader.alprofile.boss");

        public final String id;
        public final String legacyId;
        public final String key;

        AlProfile(String id, String legacyId, String key) {
            this.id = id;
            this.legacyId = legacyId;
            this.key = key;
        }
    }

    /** File name starts of the Lullvane Shader, current name first. */
    private static final String[] LULLVANE_PREFIXES = {"lullvaneshader", "aetherionlight"};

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

    /**
     * The installed pack file for a choice, or null. The one Iris runs wins; otherwise the newest Lullvane Shader (an old
     * AetherionLight copy only when no Lullvane Shader is installed).
     */
    @Nullable
    public static String packFile(Pack pack) {
        String[] prefixes = switch (pack) {
            case LULLVANE -> LULLVANE_PREFIXES;
            case COMPLEMENTARY -> new String[] {"complementaryreimagined"};
            default -> null;
        };
        if (prefixes == null) {
            return null;
        }
        String[] files = listPacks();
        String current = currentPackName();
        if (current != null && startsWithAny(current, prefixes)) {
            for (String f : files) {
                if (f.equals(current)) {
                    return current;
                }
            }
        }
        for (String prefix : prefixes) {
            String best = null;
            for (String f : files) {
                if (f.toLowerCase(Locale.ROOT).startsWith(prefix) && (best == null || f.compareToIgnoreCase(best) > 0)) {
                    best = f;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    private static boolean startsWithAny(String name, String[] prefixes) {
        String n = name.toLowerCase(Locale.ROOT);
        for (String p : prefixes) {
            if (n.startsWith(p)) {
                return true;
            }
        }
        return false;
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
            if (startsWithAny(n, LULLVANE_PREFIXES)) {
                state = Pack.LULLVANE;
            } else if (n.startsWith("complementaryreimagined")) {
                state = Pack.COMPLEMENTARY;
            } else if (!n.isEmpty()) {
                state = Pack.OTHER;
            }
        }
        return state;
    }

    /**
     * Turns shaders off or switches to a pack, optionally with a Lullvane Shader profile, then reloads Iris. Returns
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
            if (file != null && pack == Pack.LULLVANE && profile != null) {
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

    // ------------------------------------------------------------------ Lullvane Shader profiles

    /**
     * The Lullvane Shader profile the pack runs with, or null for own values. An option missing from the pack's options
     * file has its default value: Iris keeps only changed values there, and a fresh install has no file at all.
     */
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
        String file = packFile(Pack.LULLVANE);
        PackInfo info = file == null ? null : packInfo(file);
        if (info == null) {
            return null;
        }
        Properties set = readOptions(file);
        for (AlProfile p : AlProfile.values()) {
            Properties want = info.profiles.get(p);
            if (want == null || want.isEmpty()) {
                continue;
            }
            boolean all = true;
            for (String k : want.stringPropertyNames()) {
                String have = set.getProperty(k, info.defaults.get(k));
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
        if (a.trim().equalsIgnoreCase(b.trim())) {
            return true;
        }
        try {
            return Double.parseDouble(a.trim()) == Double.parseDouble(b.trim());
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Test runs only (LvAutoScenes): sets one option in a pack's options file, or removes it with null. */
    static void setOptionForTests(Pack pack, String key, @Nullable String value) throws IOException {
        String file = packFile(pack);
        if (file == null) {
            throw new IOException("no " + pack + " pack installed");
        }
        Properties p = readOptions(file);
        if (value == null) {
            p.remove(key);
        } else {
            p.setProperty(key, value);
        }
        Path f = optionsFile(file);
        Files.createDirectories(f.getParent());
        try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
            p.store(w, null);
        }
    }

    /** Test runs only (LvAutoScenes): writes a profile's values into the pack's options file without reloading. */
    static void writeProfileForTests(Pack pack, AlProfile profile) throws IOException {
        String file = packFile(pack);
        if (file == null) {
            throw new IOException("no " + pack + " pack installed");
        }
        writeProfile(file, profile);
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

    /** What is read from a pack once (again only when the file changes): its profiles and their options' defaults. */
    private record PackInfo(String file, long stamp, Map<AlProfile, Properties> profiles, Map<String, String> defaults) {
    }

    private static PackInfo packInfo;

    private static final Pattern DEFINE = Pattern.compile("^(//)?\\s*#define\\s+([A-Za-z_]\\w*)(.*)$");
    private static final Pattern CONST = Pattern.compile("^const\\s+\\w+\\s+([A-Za-z_]\\w*)\\s*=\\s*([^;]+);.*$");

    @Nullable
    private static PackInfo packInfo(String packFile) {
        Path pack = packsDir().resolve(packFile);
        long stamp;
        try {
            Path probe = Files.isDirectory(pack) ? pack.resolve("shaders/shaders.properties") : pack;
            stamp = Files.getLastModifiedTime(probe).toMillis() * 31L + Files.size(probe);
        } catch (IOException e) {
            return null;
        }
        PackInfo cached = packInfo;
        if (cached != null && cached.file.equals(packFile) && cached.stamp == stamp) {
            return cached;
        }
        String properties = null;
        List<String> sources = new ArrayList<>();
        try {
            if (Files.isDirectory(pack)) {
                Path shaders = pack.resolve("shaders");
                Path props = shaders.resolve("shaders.properties");
                if (Files.isRegularFile(props)) {
                    properties = Files.readString(props, StandardCharsets.ISO_8859_1);
                }
                try (Stream<Path> walk = Files.walk(shaders)) {
                    for (Path f : (Iterable<Path>) walk::iterator) {
                        if (Files.isRegularFile(f) && isShaderSource(f.getFileName().toString())) {
                            sources.add(Files.readString(f, StandardCharsets.ISO_8859_1));
                        }
                    }
                }
            } else if (Files.isRegularFile(pack)) {
                try (ZipFile zip = new ZipFile(pack.toFile())) {
                    Enumeration<? extends ZipEntry> entries = zip.entries();
                    while (entries.hasMoreElements()) {
                        ZipEntry e = entries.nextElement();
                        String name = e.getName();
                        if (e.isDirectory() || !name.startsWith("shaders/")) {
                            continue;
                        }
                        boolean props = name.equals("shaders/shaders.properties");
                        if (props || isShaderSource(name)) {
                            try (InputStream in = zip.getInputStream(e)) {
                                String text = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
                                if (props) {
                                    properties = text;
                                } else {
                                    sources.add(text);
                                }
                            }
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            LullvaneClient.LOG.warn("Could not read the profiles of {}", packFile, e);
            return null;
        }
        Map<AlProfile, Properties> profiles = new EnumMap<>(AlProfile.class);
        Set<String> keys = new HashSet<>();
        if (properties != null) {
            for (AlProfile p : AlProfile.values()) {
                String line = findProfile(properties, p.id);
                if (line == null) {
                    line = findProfile(properties, p.legacyId);
                }
                if (line != null) {
                    Properties values = parseProfile(line);
                    profiles.put(p, values);
                    keys.addAll(values.stringPropertyNames());
                }
            }
        }
        Map<String, String> defaults = new HashMap<>();
        for (String text : sources) {
            for (String raw : text.split("\\r?\\n")) {
                readDefault(raw.trim(), keys, defaults);
            }
        }
        PackInfo info = new PackInfo(packFile, stamp, profiles, defaults);
        packInfo = info;
        return info;
    }

    private static boolean isShaderSource(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".glsl") || n.endsWith(".fsh") || n.endsWith(".vsh") || n.endsWith(".gsh") || n.endsWith(".csh")
            || n.endsWith(".tcs") || n.endsWith(".tes");
    }

    /**
     * One source line, the way shader packs declare options: "#define X" is on by default, "//#define X" off,
     * "#define X 2 // [..]" and "const float X = 2.0; // [..]" have the default 2. The first declaration counts.
     */
    private static void readDefault(String line, Set<String> keys, Map<String, String> out) {
        Matcher d = DEFINE.matcher(line);
        if (d.matches()) {
            String name = d.group(2);
            if (!keys.contains(name) || out.containsKey(name)) {
                return;
            }
            String rest = d.group(3);
            int comment = rest.indexOf("//");
            String value = (comment >= 0 ? rest.substring(0, comment) : rest).trim();
            boolean commented = d.group(1) != null;
            if (value.isEmpty()) {
                out.put(name, commented ? "false" : "true");
            } else if (!commented) {
                out.put(name, value.split("\\s+")[0]);
            }
            return;
        }
        Matcher c = CONST.matcher(line);
        if (c.matches()) {
            String name = c.group(1);
            if (keys.contains(name) && !out.containsKey(name)) {
                out.put(name, c.group(2).trim());
            }
        }
    }

    /** A profile line of the pack's shaders.properties as option values ("!X" is X=false, a bare "X" is X=true). */
    private static Properties parseProfile(String line) {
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
        PackInfo info = packInfo(packFile);
        Properties want = info == null ? null : info.profiles.get(profile);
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
