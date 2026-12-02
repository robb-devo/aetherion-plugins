package com.lullvane.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Test helper for CI only (-Dlullvane.scenes=true): creates a singleplayer world with a fixed seed, builds a small test
 * site in the sky (water pool, dark room with coloured lights and stained glass, a row of materials, a tree), and takes
 * the same screenshots with the Lullvane Shader and then with Complementary Reimagined, so the two can be compared side
 * by side. Logs the frame time of every scene (software rendering on CI: only the relation between the packs means
 * anything). Besides the two packs it can run debug views of the Lullvane Shader (dbg7 = sun and shadow, dbg2 = the
 * coloured light volume), its Perf profile (lvperf), and Balanced with one effect switched off at a time (the "lv-"
 * variants, to see what each effect costs) on a few scenes. Does nothing in normal play.
 */
public final class LvAutoScenes {
    public static final boolean ON = Boolean.getBoolean("lullvane.scenes");
    private static final long SEED = Long.getLong("lullvane.scenes.seed", 7_321_904L);
    /** Packs to run, in order: lv = Lullvane Shader, cr = Complementary Reimagined, off = no shader, dbg7 / dbg2 =
     *  Lullvane debug views, lvperf = Lullvane's Perf profile, lv-* = Balanced with the options in VARIANTS. The
     *  variants add about 12 minutes, so they only run when asked for, e.g. (LV_SCENES_ARGS for ci/scenes.sh)
     *  -Dlullvane.scenes.packs=lv,lvperf,lv-novl,lv-nossr,lv-nocl,lv-fxaa,lv-nogn,lv-nossao,lv-sh1k,lv-noclouds,lv-bal,cr */
    private static final String[] PACKS = System.getProperty("lullvane.scenes.packs", "lv,dbg7,dbg2,lvperf,cr").split(",");
    /** Balanced with one effect off (lv-bal = Balanced again, right before Complementary: does the order matter?). */
    private static final Map<String, Map<String, String>> VARIANTS = new LinkedHashMap<>();

    static {
        VARIANTS.put("lv-bal", Map.of());
        VARIANTS.put("lv-novl", Map.of("VOLUMETRICS", "0"));
        VARIANTS.put("lv-nossr", Map.of("SSR", "0"));
        VARIANTS.put("lv-nocl", Map.of("COLORED_LIGHT", "false"));
        VARIANTS.put("lv-fxaa", Map.of("AA_MODE", "1"));
        VARIANTS.put("lv-nogn", Map.of("GENERATED_NORMALS", "false"));
        VARIANTS.put("lv-nossao", Map.of("SSAO", "0"));
        VARIANTS.put("lv-sh1k", Map.of("shadowMapResolution", "1024", "SHADOW_QUALITY", "1"));
        VARIANTS.put("lv-noclouds", Map.of("CLOUDS", "0"));
    }

    private record Step(String what, int ticks, int frames, Predicate<Minecraft> ready, Consumer<Minecraft> action) {
    }

    private record Scene(String name, int time, boolean rain, double x, double y, double z, float yaw, float pitch, int frames) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static int step = -1;
    private static int wait;
    private static long frames;
    private static long stepStartFrames;
    private static int shots;
    private static int failures;
    private static int bx;
    private static int bz;
    private static final int BY = 200;
    private static int fpsSum;
    private static int fpsCount;
    private static int waited;
    private static int sceneFps;
    private static long sceneFrames;
    private static long lastFrameNs;
    private static double frameMsSum;
    private static int frameMsCount;
    private static double sceneMs;

    private LvAutoScenes() {
    }

    public static void init() {
        if (!ON) {
            return;
        }
        LvConfig.get().setupDone = true;
        WorldRenderEvents.END.register(ctx -> {
            frames++;
            long now = System.nanoTime();
            if (lastFrameNs != 0L) {
                frameMsSum += (now - lastFrameNs) / 1.0e6;
                frameMsCount++;
            }
            lastFrameNs = now;
        });
        build();
    }

    private static void add(String what, int ticks, int frames, Consumer<Minecraft> action) {
        STEPS.add(new Step(what, ticks, frames, mc -> true, action));
    }

    /** A command, formatted when it runs (the test site's position is known only once the world is loaded). */
    private static void cmd(String what, Supplier<String> command) {
        STEPS.add(new Step(what, 2, 0, mc -> true, mc -> {
            if (mc.player == null) {
                throw new IllegalStateException("no player");
            }
            String c = command.get();
            LullvaneClient.LOG.info("[scenes] /{}", c);
            mc.player.connection.sendCommand(c);
        }));
    }

    private static String f(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }

    private static void build() {
        add("create the world", 40, 0, mc -> {
            GameRules rules = new GameRules();
            LevelSettings settings = new LevelSettings("lvscenes", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("lvscenes", settings, new WorldOptions(SEED, false, false),
                WorldPresets::createNormalWorldDimensions, mc.screen);
        });
        STEPS.add(new Step("wait for the world", 20, 0,
            mc -> mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null, mc -> {
                bx = mc.player.getBlockX();
                bz = mc.player.getBlockZ();
                mc.options.hideGui = true;
                LullvaneClient.LOG.info("[scenes] in the world, test site above {} {} {}", bx, BY, bz);
            }));
        // the clock keeps running: a frozen clock at night is how the Lullvane server marks a boss stage, and the
        // shader then shows its boss night instead of the natural one
        cmd("rules", () -> f("gamerule doDaylightCycle true"));
        cmd("rules", () -> f("gamerule doWeatherCycle false"));
        cmd("rules", () -> f("gamerule doMobSpawning false"));
        cmd("rules", () -> f("gamerule randomTickSpeed 0"));
        cmd("rules", () -> f("gamerule doFireTick false"));
        cmd("weather", () -> f("weather clear"));
        cmd("time", () -> f("time set 6000"));
        cmd("mode", () -> f("gamemode spectator"));
        cmd("move", () -> f("tp @s %d %d %d", bx(0), BY + 4, bz(0)));
        // the test site floats at y=200 above the spawn, like a Lullvane island: platform, pool (west), room (east),
        // material row (north), tree (south)
        cmd("site", () -> f("fill %d %d %d %d %d %d minecraft:smooth_stone", bx(-12), BY - 1, bz(-12), bx(12), BY - 1, bz(12)));
        cmd("pool", () -> f("fill %d %d %d %d %d %d minecraft:stone_bricks", bx(-11), BY - 3, bz(-4), bx(-3), BY - 1, bz(4)));
        cmd("pool", () -> f("fill %d %d %d %d %d %d minecraft:sand", bx(-10), BY - 3, bz(-3), bx(-4), BY - 3, bz(3)));
        cmd("pool", () -> f("fill %d %d %d %d %d %d minecraft:water", bx(-10), BY - 2, bz(-3), bx(-4), BY - 1, bz(3)));
        cmd("pool", () -> f("setblock %d %d %d minecraft:oak_fence", bx(-2), BY, bz(-5)));
        cmd("pool", () -> f("setblock %d %d %d minecraft:lantern", bx(-2), BY + 1, bz(-5)));
        cmd("pool", () -> f("fill %d %d %d %d %d %d minecraft:purple_stained_glass", bx(-9), BY, bz(-6), bx(-9), BY + 2, bz(-6)));
        cmd("pool", () -> f("fill %d %d %d %d %d %d minecraft:cyan_stained_glass", bx(-7), BY, bz(-6), bx(-7), BY + 2, bz(-6)));
        cmd("pool", () -> f("fill %d %d %d %d %d %d minecraft:orange_stained_glass", bx(-5), BY, bz(-6), bx(-5), BY + 2, bz(-6)));
        cmd("room", () -> f("fill %d %d %d %d %d %d minecraft:stone_bricks hollow", bx(3), BY, bz(-4), bx(11), BY + 5, bz(4)));
        cmd("room", () -> f("fill %d %d %d %d %d %d minecraft:polished_andesite", bx(4), BY, bz(-3), bx(10), BY, bz(3)));
        cmd("room", () -> f("setblock %d %d %d minecraft:torch", bx(5), BY + 1, bz(-3)));
        cmd("room", () -> f("setblock %d %d %d minecraft:lantern", bx(10), BY + 1, bz(-3)));
        cmd("room", () -> f("setblock %d %d %d minecraft:soul_lantern", bx(10), BY + 1, bz(3)));
        cmd("room", () -> f("setblock %d %d %d minecraft:sea_lantern", bx(11), BY + 2, bz(0)));
        cmd("room", () -> f("setblock %d %d %d minecraft:amethyst_cluster", bx(5), BY + 1, bz(3)));
        cmd("room", () -> f("setblock %d %d %d minecraft:verdant_froglight", bx(6), BY + 5, bz(-2)));
        cmd("room", () -> f("setblock %d %d %d minecraft:pearlescent_froglight", bx(8), BY + 5, bz(2)));
        cmd("room", () -> f("setblock %d %d %d minecraft:glowstone", bx(9), BY + 1, bz(0)));
        cmd("room", () -> f("setblock %d %d %d minecraft:red_stained_glass", bx(8), BY + 1, bz(0)));
        cmd("room", () -> f("setblock %d %d %d minecraft:blue_stained_glass", bx(9), BY + 1, bz(-1)));
        cmd("room", () -> f("setblock %d %d %d minecraft:lime_stained_glass", bx(9), BY + 1, bz(1)));
        cmd("room", () -> f("setblock %d %d %d minecraft:orange_stained_glass", bx(9), BY + 2, bz(0)));
        cmd("room", () -> f("setblock %d %d %d minecraft:copper_bulb[lit=true]", bx(11), BY + 3, bz(-2)));
        String[] low = {"iron_block", "gold_block", "diamond_block", "emerald_block", "copper_block", "quartz_block",
            "polished_andesite", "oak_planks", "cyan_glazed_terracotta"};
        String[] high = {"white_concrete", "deepslate_tiles", "stone_bricks", "diamond_ore", "gold_ore", "prismarine",
            "obsidian", "bricks", "blue_ice"};
        for (int k = 0; k < low.length; k++) {
            int i = k;
            cmd("materials", () -> f("setblock %d %d %d minecraft:%s", bx(-8 + 2 * i), BY, bz(-10), low[i]));
            cmd("materials", () -> f("setblock %d %d %d minecraft:%s", bx(-8 + 2 * i), BY + 1, bz(-10), high[i]));
        }
        cmd("tree", () -> f("fill %d %d %d %d %d %d minecraft:grass_block", bx(-3), BY - 1, bz(7), bx(3), BY - 1, bz(11)));
        cmd("tree", () -> f("place feature minecraft:oak %d %d %d", bx(0), BY, bz(9)));
        cmd("tree", () -> f("fill %d %d %d %d %d %d minecraft:short_grass replace minecraft:air", bx(-3), BY, bz(7), bx(3), BY, bz(11)));
        cmd("tree", () -> f("setblock %d %d %d minecraft:poppy", bx(-2), BY, bz(8)));
        cmd("tree", () -> f("setblock %d %d %d minecraft:cornflower", bx(2), BY, bz(10)));
        // plains: rain falls here (and a rainbow may follow it), whatever biome the seed put at the spawn
        cmd("biome", () -> f("fillbiome %d %d %d %d %d %d minecraft:plains", bx(-16), BY - 4, bz(-16), bx(16), BY + 12, bz(16)));
        add("let the chunks settle", 200, 20, mc -> { });

        List<Scene> scenes = List.of(
            new Scene("a_overview_noon", 6000, false, 0.5, BY + 9, 24.5, 180f, 22f, 25),
            new Scene("b_horizon_noon", 6000, false, 0.5, BY + 2, -13.5, 180f, 12f, 20),
            new Scene("c_materials_morning", 2000, false, 0.5, BY + 1, -4.5, 180f, 8f, 20),
            new Scene("d_pool_morning", 3000, false, -1.5, BY + 1.2, 5.5, 135f, 14f, 20),
            new Scene("e_sunset_pool", 12500, false, -1.5, BY + 1.8, 0.5, 90f, 6f, 20),
            new Scene("f_sunset_overview", 12700, false, 20.5, BY + 8, 0.5, 90f, 16f, 20),
            new Scene("g_night_sky", 18000, false, 7.5, BY + 6.5, 0.5, -102f, -25f, 20),
            new Scene("h_room_night", 18000, false, 4.5, BY + 1, 0.5, -90f, 12f, 45),
            // high up to the south-west at midnight: the night band, stars and the moon's halo
            new Scene("k_night_band", 18000, false, 0.5, BY + 6, 0.5, 36f, -58f, 20),
            new Scene("i_rain_noon", 6000, true, 0.5, BY + 9, 24.5, 180f, 22f, 90),
            // straight after the long rain: morning sun in the east, the bow in the west (from the west end of the
            // platform, between the pool and the tree, so nothing stands in front of the low sky)
            new Scene("j_rainbow_morning", 1300, false, -8.5, BY + 1.6, 5.5, 90f, -8f, 20));

        for (String pack : PACKS) {
            String p = pack.trim();
            add("shader " + p, 20, 0, mc -> switchPack(p));
            add("shader " + p + " compiles", 300, 20, mc -> LullvaneClient.LOG.info("[scenes] {} running ({})", p, LvShaders.currentPackName()));
            Set<String> only = switch (p) {
                case "dbg7" -> Set.of("a_overview_noon", "c_materials_morning");
                case "dbg2", "lvperf" -> Set.of("a_overview_noon", "h_room_night");
                default -> VARIANTS.containsKey(p) ? Set.of("a_overview_noon", "h_room_night") : null;
            };
            for (Scene sc : scenes) {
                if (only != null && !only.contains(sc.name)) {
                    continue;
                }
                add(p + " " + sc.name + " set up", 2, 0, mc -> {
                    mc.player.connection.sendCommand(String.format(Locale.ROOT, "time set %d", sc.time));
                });
                add(p + " " + sc.name + " weather", 2, 0, mc -> mc.player.connection.sendCommand(sc.rain ? "weather rain" : "weather clear"));
                add(p + " " + sc.name + " camera", 2, 0, mc -> mc.player.connection.sendCommand(String.format(Locale.ROOT,
                    "tp @s %.2f %.2f %.2f %.1f %.1f", bx + sc.x, sc.y, bz + sc.z, sc.yaw, sc.pitch)));
                add(p + " " + sc.name + " settle", 60, sc.frames, mc -> {
                    sceneFps = fpsCount == 0 ? mc.getFps() : Math.round((float) fpsSum / fpsCount);
                    sceneFrames = frames - stepStartFrames;
                    sceneMs = frameMsCount == 0 ? 0.0 : frameMsSum / frameMsCount;
                });
                add(p + " " + sc.name + " shot", 1, 0, mc -> shot(mc, p + "_" + sc.name));
            }
        }
        add("end", 20, 0, mc -> {
            // ci/scenes.sh checks this line: the run got to the end, and how many files it must find
            LullvaneClient.LOG.info("[scenes] done {} shots, {} failed steps", shots, failures);
            mc.stop();
        });
    }

    private static int bx(int dx) {
        return bx + dx;
    }

    private static int bz(int dz) {
        return bz + dz;
    }

    private static void switchPack(String p) {
        try {
            switch (p) {
                case "lv", "lvperf" -> LvShaders.setOptionForTests(LvShaders.Pack.LULLVANE, "DEBUG_VIEW", null);
                case "dbg7" -> LvShaders.setOptionForTests(LvShaders.Pack.LULLVANE, "DEBUG_VIEW", "7");
                case "dbg2" -> LvShaders.setOptionForTests(LvShaders.Pack.LULLVANE, "DEBUG_VIEW", "2");
                default -> {
                    Map<String, String> v = VARIANTS.get(p);
                    if (v != null) {
                        // back to plain Balanced first, then only this variant's changes
                        LvShaders.setOptionForTests(LvShaders.Pack.LULLVANE, "DEBUG_VIEW", null);
                        for (Map<String, String> other : VARIANTS.values()) {
                            for (String k : other.keySet()) {
                                LvShaders.setOptionForTests(LvShaders.Pack.LULLVANE, k, null);
                            }
                        }
                        LvShaders.writeProfileForTests(LvShaders.Pack.LULLVANE, LvShaders.AlProfile.BALANCED);
                        for (Map.Entry<String, String> e : v.entrySet()) {
                            LvShaders.setOptionForTests(LvShaders.Pack.LULLVANE, e.getKey(), e.getValue());
                        }
                    }
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("could not set the options for " + p, e);
        }
        boolean ok = switch (p) {
            case "lv", "dbg7", "dbg2" -> LvShaders.apply(LvShaders.Pack.LULLVANE, null);
            case "lvperf" -> LvShaders.apply(LvShaders.Pack.LULLVANE, LvShaders.AlProfile.PERF);
            case "cr" -> LvShaders.apply(LvShaders.Pack.COMPLEMENTARY, null);
            case "off" -> LvShaders.apply(LvShaders.Pack.OFF, null);
            default -> VARIANTS.containsKey(p) && LvShaders.apply(LvShaders.Pack.LULLVANE, null);
        };
        if (!ok) {
            throw new IllegalStateException("could not switch to " + p);
        }
    }

    private static void shot(Minecraft mc, String name) {
        shots++;
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), msg -> { });
        LullvaneClient.LOG.info(String.format(Locale.ROOT, "[scenes] shot %s fps %d ms %.1f (%dx%d, %d frames settled)", name,
            sceneFps, sceneMs, mc.getWindow().getWidth(), mc.getWindow().getHeight(), sceneFrames));
    }

    public static void tick(Minecraft mc) {
        if (!ON) {
            return;
        }
        if (step < 0) {
            if (mc.getOverlay() != null || mc.screen == null || !mc.isGameLoadFinished()) {
                return;
            }
            step = 0;
            begin();
            LullvaneClient.LOG.info("[scenes] starting with {}", mc.screen.getClass().getSimpleName());
        }
        if (step >= STEPS.size()) {
            return;
        }
        Step s = STEPS.get(step);
        if (mc.level != null) {
            fpsSum += mc.getFps();
            fpsCount++;
        }
        if (!s.ready.test(mc)) {
            return;
        }
        waited++;
        // frames are counted at the end of every world frame; should that event never come, half a frame per second
        // is assumed so a run can't hang on it
        boolean enoughFrames = frames - stepStartFrames >= s.frames || waited > s.ticks + s.frames * 40;
        if (--wait > 0 || !enoughFrames) {
            return;
        }
        try {
            s.action.accept(mc);
        } catch (Throwable e) {
            failures++;
            LullvaneClient.LOG.error("[scenes] step {} ({}) failed", step, s.what, e);
        }
        step++;
        if (step < STEPS.size()) {
            begin();
        }
    }

    private static void begin() {
        wait = STEPS.get(step).ticks;
        waited = 0;
        stepStartFrames = frames;
        fpsSum = 0;
        fpsCount = 0;
        frameMsSum = 0.0;
        frameMsCount = 0;
    }
}
