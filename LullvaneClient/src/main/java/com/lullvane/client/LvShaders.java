package com.lullvane.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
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
 * is on, switching packs, and the quality levels of Complementary Reimagined, Lullvane's shader. Complementary is used
 * unchanged (its licence allows nothing else): a quality level only writes option values into the pack's options file,
 * the same way Iris's own shader menu does.
 *
 * <p>The modpack ships no shader settings: launchers put a pack's files back on every update, which would undo the
 * player's choices. The profile picked on the welcome screen switches Complementary on instead (before that, or when a
 * launcher's quick play skips it, {@link #firstStart} does), and this class writes the start values when Complementary
 * was never set up: {@link #LOOK} plus the chosen quality, Balanced when none was chosen.
 */
public final class LvShaders {
    /** OTHER: a pack the player picked in Iris's own shader menu (it is on, but not Complementary). */
    public enum Pack { OFF, COMPLEMENTARY, OTHER }

    /**
     * Lullvane's quality levels for Complementary, lightest first: one of Complementary's own profiles (a
     * "profile.NAME" line of its shaders.properties) plus a few values on top. Balanced is Complementary's default (HIGH)
     * with coloured light from lamps (COLORED_LIGHTING=256), the network's chosen look, and the level a Complementary
     * never set up starts in when it is switched on without one.
     */
    public enum Quality {
        LIGHT("LOW", Map.of(), "shader.quality.light"),
        BALANCED("HIGH", Map.of("COLORED_LIGHTING", "256"), "shader.quality.balanced"),
        CINEMATIC("ULTRA", Map.of(), "shader.quality.cinematic");

        /** Complementary's profile the level starts from. */
        public final String base;
        /** Values on top of that profile. */
        public final Map<String, String> extra;
        public final String key;

        Quality(String base, Map<String, String> extra, String key) {
            this.base = base;
            this.extra = extra;
            this.key = key;
        }
    }

    /**
     * The network's look in Complementary, on top of any quality level: colour saturation of lamp light, the night sky
     * (nebulae, stars, aurora), overall saturation and glowing ores. Part of the start values, written only into a
     * Complementary that was never set up (see {@link #prepareOptions}).
     */
    static final Map<String, String> LOOK = Map.of(
        "COLORED_LIGHT_SATURATION", "125",
        "NIGHT_NEBULAE", "1",
        "NIGHT_NEBULA_I", "180",
        "NIGHT_STAR_AMOUNT", "3",
        "AURORA_STYLE_DEFINE", "2",
        "T_SATURATION", "1.10",
        "GLOWING_ORE_MULT", "1.30");

    private static final String COMPLEMENTARY_PREFIX = "complementaryreimagined";

    private static final long LIST_CACHE_MS = 2000L;
    private static final long STATE_CACHE_MS = 500L;
    private static long listedAt = -1L;
    private static String[] listed = new String[0];
    private static long stateAt = -1L;
    private static Pack state = Pack.OFF;
    private static long qualityAt = -1L;
    private static Quality qualityState;

    private LvShaders() {
    }

    /** Forgets cached state after a change. */
    public static void invalidate() {
        listedAt = -1L;
        stateAt = -1L;
        qualityAt = -1L;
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

    /**
     * Turns shaders off or switches to a pack, optionally with a Complementary quality level, then reloads Iris. Returns
     * false when Iris is missing or refused; the caller keeps its old state then. Complementary without a quality level
     * keeps the values it has; one that was never set up starts with the network's start values (look and Balanced).
     */
    public static boolean apply(Pack pack, @Nullable Quality quality) {
        if (!irisLoaded()) {
            return false;
        }
        try {
            String file = pack == Pack.OFF ? null : packFile(pack);
            if (pack != Pack.OFF && file == null) {
                return false;
            }
            if (file != null && pack == Pack.COMPLEMENTARY) {
                Quality level = quality;
                if (prepareOptions(file) && level == null) {
                    // never set up and no level picked (Complementary switched on in the Shaders tab): the start values
                    level = Quality.BALANCED;
                }
                if (level != null) {
                    writeQuality(file, level);
                }
            }
            Object cfg = irisConfig();
            Class<?> c = cfg.getClass();
            if (file != null) {
                c.getMethod("setShaderPackName", String.class).invoke(cfg, file);
            }
            c.getMethod("setShadersEnabled", boolean.class).invoke(cfg, pack != Pack.OFF);
            c.getMethod("save").invoke(cfg);
            reloadIris();
            invalidate();
            return true;
        } catch (Throwable e) {
            invalidate();
            LullvaneClient.LOG.warn("Could not change shaders through Iris", e);
            return false;
        }
    }

    /** Sets the pack Iris names in its settings, without loading it (the CI walk-through's Complementary update). */
    static void nameInIris(String file) throws ReflectiveOperationException {
        Object cfg = irisConfig();
        cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, file);
        cfg.getClass().getMethod("save").invoke(cfg);
        invalidate();
    }

    /** Iris reads its settings again and loads the pack they name (or none). */
    static void reloadIris() throws ReflectiveOperationException {
        Class.forName("net.irisshaders.iris.Iris").getMethod("reload").invoke(null);
    }

    /**
     * Once per start after the game has loaded. When a modpack update brought a new Complementary, the old file is gone
     * but Iris still names it and renders without a shader: this switches Iris to the installed Complementary, and the
     * player's settings move along ({@link #prepareOptions}). With shaders off nothing happens; the settings move when
     * Lullvane switches Complementary on.
     */
    public static void followUpdate() {
        if (!irisLoaded() || !enabled()) {
            return;
        }
        String named = currentPackName();
        if (!isComplementary(named) || installed(named)) {
            return;
        }
        invalidate();
        String file = packFile(Pack.COMPLEMENTARY);
        if (file != null) {
            LullvaneClient.LOG.info("Complementary {} is gone, switching to {}", named, file);
            apply(Pack.COMPLEMENTARY, null);
        }
    }

    /**
     * At the start, until Lullvane has set Complementary up ({@link LullvaneClient#afterGameLoad}): when Iris names no
     * pack at all, Complementary starts in this quality with the start values. Values Complementary already has (a
     * shaderpacks folder kept from another install) stay as they are. Null: shaders stay off.
     */
    public static void firstStart(@Nullable Quality quality) {
        if (!irisLoaded() || quality == null || currentPackName() != null) {
            return;
        }
        String file = packFile(Pack.COMPLEMENTARY);
        if (file == null) {
            return;
        }
        LullvaneClient.LOG.info("Iris has no shader pack yet: Complementary on ({})", quality);
        apply(Pack.COMPLEMENTARY, Files.exists(optionsFile(file)) ? null : quality);
    }

    private static boolean isComplementary(@Nullable String file) {
        return file != null && file.toLowerCase(Locale.ROOT).startsWith(COMPLEMENTARY_PREFIX);
    }

    /** The pack is in the shaderpacks folder (false also for a name that is no valid path, which Iris refuses too). */
    private static boolean installed(String file) {
        try {
            return Files.exists(packsDir().resolve(file));
        } catch (RuntimeException e) {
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

    // ------------------------------------------------------------------ Complementary quality levels

    /**
     * The quality level Complementary runs with, or null for own values. An option missing from the pack's options file
     * has its default value: Iris keeps only changed values there, and a fresh install has no file at all.
     */
    @Nullable
    public static Quality currentQuality() {
        long now = System.currentTimeMillis();
        if (qualityAt >= 0L && now - qualityAt < LIST_CACHE_MS) {
            return qualityState;
        }
        qualityAt = now;
        qualityState = readQuality();
        return qualityState;
    }

    @Nullable
    private static Quality readQuality() {
        String file = packFile(Pack.COMPLEMENTARY);
        PackInfo info = file == null ? null : packInfo(file);
        if (info == null) {
            return null;
        }
        Properties set = readOptions(file);
        for (Quality q : Quality.values()) {
            Properties want = info.levels.get(q);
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
                return q;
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

    /** The pack's options file, where Iris keeps the values changed from the pack's defaults. */
    static Path optionsFile(String packFile) {
        return packsDir().resolve(packFile + ".txt");
    }

    /** Read and written the way Iris does (properties in ISO-8859-1), so both always agree on the file. */
    static Properties readOptions(String packFile) {
        Properties p = new Properties();
        Path f = optionsFile(packFile);
        if (Files.isRegularFile(f)) {
            try (InputStream in = Files.newInputStream(f)) {
                p.load(in);
            } catch (IOException | IllegalArgumentException e) {
                LullvaneClient.LOG.warn("Could not read {}", f, e);
            }
        }
        return p;
    }

    static void storeOptions(String packFile, Properties p) throws IOException {
        Path f = optionsFile(packFile);
        Files.createDirectories(f.getParent());
        try (OutputStream out = Files.newOutputStream(f)) {
            p.store(out, null);
        }
    }

    /**
     * Before Lullvane switches Complementary on; target is the installed file it switches to. Two cases, each at most
     * once, and nothing else:
     * <ul>
     * <li>Iris still names a Complementary file that is gone (a modpack update replaced it): that file's options move to
     * the target, so the player's settings come along. Moved, not copied, so they can never come back later.</li>
     * <li>Complementary was never set up (Iris names no Complementary, the target has no options and Lullvane never
     * switched it on before): the network's look is written and true is returned, so the caller adds Balanced unless a
     * quality level was picked.</li>
     * </ul>
     * Otherwise a missing options file means Complementary's defaults (Iris deletes the file when every value is at its
     * default, for example after Reset in its shader menu) and stays missing. A failure is logged and the switch goes
     * ahead.
     */
    private static boolean prepareOptions(String target) {
        Path f = optionsFile(target);
        try {
            String named = currentPackName();
            boolean namedComplementary = isComplementary(named);
            if (namedComplementary && !installed(named) && !Files.exists(f)) {
                Path old = optionsFile(named);
                if (Files.isRegularFile(old)) {
                    Files.move(old, f);
                    LullvaneClient.LOG.info("Complementary settings of {} moved over to {}", named, target);
                }
            }
            LvConfig c = LvConfig.get();
            if (c.complementarySetUp) {
                return false;
            }
            boolean fresh = !namedComplementary && !Files.exists(f);
            if (fresh) {
                Properties p = new Properties();
                LOOK.forEach(p::setProperty);
                storeOptions(target, p);
            }
            c.complementarySetUp = true;
            c.save();
            return fresh;
        } catch (IOException | RuntimeException e) {
            LullvaneClient.LOG.warn("Could not prepare {}", f, e);
            return false;
        }
    }

    /**
     * What is read from a pack once (again only when the file changes): the values of each quality level (from the
     * pack's own profiles) and those options' defaults.
     */
    private record PackInfo(String file, long stamp, Map<Quality, Properties> levels, Map<String, String> defaults) {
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
        Map<Quality, Properties> levels = new EnumMap<>(Quality.class);
        Set<String> keys = new HashSet<>();
        if (properties != null) {
            for (Quality q : Quality.values()) {
                String line = findProfile(properties, q.base);
                if (line != null) {
                    Properties values = parseProfile(line);
                    q.extra.forEach(values::setProperty);
                    levels.put(q, values);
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
        PackInfo info = new PackInfo(packFile, stamp, levels, defaults);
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

    private static void writeQuality(String packFile, Quality quality) throws IOException {
        PackInfo info = packInfo(packFile);
        Properties want = info == null ? null : info.levels.get(quality);
        if (want == null) {
            throw new IOException("Profile " + quality.base + " not found in " + packFile);
        }
        Properties p = readOptions(packFile);
        for (String k : want.stringPropertyNames()) {
            p.setProperty(k, want.getProperty(k));
        }
        storeOptions(packFile, p);
    }

    /** Short name of a quality level for the profile cards and the Shaders tab. */
    public static String qualityName(Quality q) {
        return L.t(q.key);
    }

    /** True while Minecraft has a world loaded (shader reloads then take a few seconds). */
    public static boolean inWorld() {
        return Minecraft.getInstance().level != null;
    }
}
