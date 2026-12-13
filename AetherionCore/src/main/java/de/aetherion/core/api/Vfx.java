package de.aetherion.core.api;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.entity.Player;

/**
 * Display-entity effects and the pack's custom sounds, shared by every plugin.
 *
 * <p>AetherionItems registers the renderer (slashes, rings, runes, ground telegraphs drawn with display
 * entities). Without it every call is a no-op, so callers keep their own particles as the baseline. Sound
 * keys live in the server pack ({@code assets/aetherion/sounds.json}); a client without the pack hears nothing.
 */
public final class Vfx {

    public static final String UI_CLICK = "aetherion:ui.click";
    public static final String UI_CONFIRM = "aetherion:ui.confirm";
    public static final String UI_DENY = "aetherion:ui.deny";
    public static final String UI_QUEST_PING = "aetherion:ui.quest_ping";
    public static final String COMBAT_SLASH = "aetherion:combat.slash";
    public static final String COMBAT_HEAVY = "aetherion:combat.heavy";
    public static final String COMBAT_RING = "aetherion:combat.ring";
    public static final String BOSS_TELEGRAPH = "aetherion:boss.telegraph";
    public static final String BOSS_IMPACT = "aetherion:boss.impact";

    /** Draws the effects. */
    public interface Renderer {
        /** Crescent in front of {@code eye}, facing every viewer, tilted by {@code roll} degrees. */
        void slash(Location eye, Color color, double size, float roll);

        /** Flat ring on the ground that widens to {@code radius} and fades. */
        void ring(Location centre, Color color, double radius, int ticks);

        /** Flat rune circle that turns slowly for {@code ticks}. */
        void rune(Location centre, Color color, double radius, int ticks);

        /** Ground warning: dashed edge at {@code radius} plus a fill that grows to it over {@code ticks}. */
        void telegraph(Location centre, double radius, int ticks, Color color);

        /**
         * Flat ring on the ground that stays while it is drawn again within a few ticks. Lets code that redraws a
         * shape every tick or two (boss telegraphs, arena edges) draw one display instead of a ring of particles.
         */
        default void hold(Location centre, Color color, double radius) {
        }

        /** {@link #hold} in any plane: {@code plane} turns the flat ring (orbits, halos, tilted rims). */
        default void holdPlane(Location centre, Color color, double radius, org.joml.Quaternionf plane) {
        }

        /** A comet: glowing head, tapering tail, flying from {@code from} to {@code to} in {@code ticks}. */
        default void streak(Location from, Location to, Color color, double width, int ticks) {
        }

        /** A straight glowing bar between two points, held for {@code ticks}. */
        default void beam(Location from, Location to, Color color, double width, int ticks) {
        }

        /** A jagged lightning bolt between two points that flickers out over {@code ticks}. */
        default void bolt(Location from, Location to, Color color, int ticks) {
        }

        /** An eight-point star flash that blooms to {@code size} blocks across and fades. */
        default void burst(Location at, Color color, double size, int ticks) {
        }

        /** A soft glowing orb, pulsing for {@code ticks}; it glides to {@code to} when that is given. */
        default void orb(Location at, Location to, Color color, double size, int ticks) {
        }

        /** A four-point twinkle that pops in and out. */
        default void spark(Location at, Color color, double size) {
        }

        /** A column of light rising from {@code base}. */
        default void pillar(Location base, Color color, double radius, double height, int ticks) {
        }

        /** Flame tongues turning in a helix around {@code base}. */
        default void spiral(Location base, Color color, double radius, double height, int ticks, int arms) {
        }

        /** A thick shockwave band racing out over the ground to {@code radius}. */
        default void wave(Location centre, Color color, double radius, int ticks) {
        }

        /** A flame that burns on a spot for {@code ticks}. */
        default void flame(Location at, Color color, double size, int ticks) {
        }

        /** An aurora curtain: a hanging band of light that sways and fades. */
        default void ribbon(Location centre, Color color, double width, double height, float yaw, int ticks) {
        }

        /** A few glowing motes drifting from {@code at} by {@code drift} (embers, fireflies, glints). */
        default void motes(Location at, Color color, int count, double spread, org.bukkit.util.Vector drift, int ticks) {
        }

        /** An upright half ring (a rainbow band, a halo over a horizon) facing {@code yaw}, for {@code ticks}. */
        default void arc(Location centre, Color color, double radius, float yaw, int ticks) {
        }

        /** A faint bank of mist {@code size} blocks across, drifting by {@code drift} over {@code ticks}. */
        default void mist(Location at, Color color, double size, org.bukkit.util.Vector drift, int ticks) {
        }

        /**
         * A glowing line that stays while it is drawn again within a few ticks and follows its ends: energy blades,
         * tracking beams, tethers. {@code key} names it (one line per key); redraw it every tick or two.
         */
        default void line(String key, Location from, Location to, Color color, double width) {
        }

        /** Small chips of {@code block} thrown out and falling (impact debris), {@code power} ~1 for a hit. */
        default void chips(Location at, org.bukkit.block.data.BlockData block, int count, double power) {
        }

        /**
         * A ground warning with a name: a dashed ring ({@code fill} false) or a filled disc that stays while it is
         * drawn again within a few ticks and follows its centre, radius and colour from draw to draw. For a
         * telegraph that moves with its owner (a leap that hangs over its target); {@link #hold} is for marks
         * that stay where they are.
         */
        default void mark(String key, Location centre, Color color, double radius, boolean fill) {
        }

        /**
         * {@code count} small sprites of one {@link Sprite} kind (smoke puffs, droplets, petals, hearts ...) around
         * {@code at} within {@code spread}, each {@code size} blocks across, drifting by {@code drift} (null: they
         * stay) and fading over {@code ticks}. Without its own art a renderer draws glowing motes.
         */
        default void sprites(Sprite kind, Location at, Color color, int count, double spread, double size,
                             org.bukkit.util.Vector drift, int ticks) {
            motes(at, color, count, spread, drift, ticks);
        }
    }

    /** The small sprites of {@link Renderer#sprites}: our own pack art for what a vanilla particle used to show. */
    public enum Sprite {
        /** a soft round dot (embers, glints, dots of a drawn line) */
        MOTE,
        /** a soft puff of smoke that swells as it rises (chimneys, campfires, dust clouds) */
        SMOKE,
        /** a water droplet (splashes, drips, a fish biting) */
        DROP,
        /** a hollow bubble (under water, boiling, fizz) */
        BUBBLE,
        /** a blossom petal (cherry trees, gardens) */
        PETAL,
        /** a pointed leaf (trees, felling) */
        LEAF,
        /** a five-point star (growth, a crop that ripens, a found thing) */
        STAR,
        /** a heart (pets, animals, friends) */
        HEART,
        /** an eighth note (music, bells) */
        NOTE,
        /** a small feather */
        FEATHER
    }

    private static volatile Renderer renderer;
    /** The one player the effects drawn right now are for (main thread only); null = everybody near. */
    private static Player viewer;

    private Vfx() {
    }

    /**
     * Draws for one player only: every effect started inside {@code draw} is shown to {@code only} and to nobody
     * else (a private boss, a lesson's own marker, a trail only its walker sees). Without a renderer nothing is
     * drawn, as everywhere in this class; callers that fall back to particles send those to that player themselves.
     */
    public static void only(Player only, Runnable draw) {
        Player before = viewer;
        viewer = only;
        try {
            draw.run();
        } finally {
            viewer = before;
        }
    }

    /** The player the current effect is drawn for (see {@link #only}); null = for everybody. Renderers read this. */
    public static Player viewer() {
        return viewer;
    }

    public static void register(Renderer owner) {
        renderer = owner;
    }

    public static void unregister(Renderer owner) {
        if (renderer == owner) {
            renderer = null;
        }
    }

    public static boolean active() {
        return renderer != null;
    }

    public static void slash(Location eye, Color color, double size, float roll) {
        Renderer r = renderer;
        if (r != null && eye != null && eye.getWorld() != null) {
            r.slash(eye, color, size, roll);
        }
    }

    public static void ring(Location centre, Color color, double radius, int ticks) {
        Renderer r = renderer;
        if (r != null && centre != null && centre.getWorld() != null) {
            r.ring(centre, color, radius, ticks);
        }
    }

    public static void rune(Location centre, Color color, double radius, int ticks) {
        Renderer r = renderer;
        if (r != null && centre != null && centre.getWorld() != null) {
            r.rune(centre, color, radius, ticks);
        }
    }

    public static boolean holdPlane(Location centre, Color color, double radius, org.joml.Quaternionf plane) {
        Renderer r = renderer;
        if (r == null || centre == null || centre.getWorld() == null || radius <= 0.0 || plane == null) {
            return false;
        }
        r.holdPlane(centre, color, radius, plane);
        return true;
    }

    /** {@link Renderer#hold}: true when a renderer drew it, false when the caller should fall back to particles. */
    public static boolean hold(Location centre, Color color, double radius) {
        Renderer r = renderer;
        if (r == null || centre == null || centre.getWorld() == null || radius <= 0.0) {
            return false;
        }
        r.hold(centre, color, radius);
        return true;
    }

    // Each returns true when a renderer drew it, false when the caller should fall back to its own particles.

    public static boolean streak(Location from, Location to, Color color, double width, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(from) || !placed(to) || from.getWorld() != to.getWorld()) {
            return false;
        }
        r.streak(from, to, color, width, ticks);
        return true;
    }

    public static boolean beam(Location from, Location to, Color color, double width, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(from) || !placed(to) || from.getWorld() != to.getWorld()) {
            return false;
        }
        r.beam(from, to, color, width, ticks);
        return true;
    }

    public static boolean bolt(Location from, Location to, Color color, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(from) || !placed(to) || from.getWorld() != to.getWorld()) {
            return false;
        }
        r.bolt(from, to, color, ticks);
        return true;
    }

    public static boolean burst(Location at, Color color, double size, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(at)) {
            return false;
        }
        r.burst(at, color, size, ticks);
        return true;
    }

    public static boolean orb(Location at, Location to, Color color, double size, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(at) || (to != null && to.getWorld() != at.getWorld())) {
            return false;
        }
        r.orb(at, to, color, size, ticks);
        return true;
    }

    public static boolean spark(Location at, Color color, double size) {
        Renderer r = renderer;
        if (r == null || !placed(at)) {
            return false;
        }
        r.spark(at, color, size);
        return true;
    }

    public static boolean pillar(Location base, Color color, double radius, double height, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(base)) {
            return false;
        }
        r.pillar(base, color, radius, height, ticks);
        return true;
    }

    public static boolean spiral(Location base, Color color, double radius, double height, int ticks, int arms) {
        Renderer r = renderer;
        if (r == null || !placed(base)) {
            return false;
        }
        r.spiral(base, color, radius, height, ticks, arms);
        return true;
    }

    public static boolean wave(Location centre, Color color, double radius, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(centre)) {
            return false;
        }
        r.wave(centre, color, radius, ticks);
        return true;
    }

    public static boolean flame(Location at, Color color, double size, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(at)) {
            return false;
        }
        r.flame(at, color, size, ticks);
        return true;
    }

    public static boolean ribbon(Location centre, Color color, double width, double height, float yaw, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(centre)) {
            return false;
        }
        r.ribbon(centre, color, width, height, yaw, ticks);
        return true;
    }

    public static boolean motes(Location at, Color color, int count, double spread, org.bukkit.util.Vector drift, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(at) || count <= 0) {
            return false;
        }
        r.motes(at, color, count, spread, drift, ticks);
        return true;
    }

    public static boolean arc(Location centre, Color color, double radius, float yaw, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(centre)) {
            return false;
        }
        r.arc(centre, color, radius, yaw, ticks);
        return true;
    }

    public static boolean mist(Location at, Color color, double size, org.bukkit.util.Vector drift, int ticks) {
        Renderer r = renderer;
        if (r == null || !placed(at)) {
            return false;
        }
        r.mist(at, color, size, drift, ticks);
        return true;
    }

    public static boolean line(String key, Location from, Location to, Color color, double width) {
        Renderer r = renderer;
        if (r == null || key == null || !placed(from) || !placed(to) || from.getWorld() != to.getWorld()) {
            return false;
        }
        r.line(key, from, to, color, width);
        return true;
    }

    public static boolean chips(Location at, org.bukkit.block.data.BlockData block, int count, double power) {
        Renderer r = renderer;
        if (r == null || !placed(at) || block == null || count <= 0) {
            return false;
        }
        r.chips(at, block, count, power);
        return true;
    }

    /** {@link Renderer#mark}: true when a renderer drew it, false when the caller should fall back to particles. */
    public static boolean mark(String key, Location centre, Color color, double radius, boolean fill) {
        Renderer r = renderer;
        if (r == null || key == null || !placed(centre) || radius <= 0.0) {
            return false;
        }
        r.mark(key, centre, color, radius, fill);
        return true;
    }

    /** {@link Renderer#sprites}: true when a renderer drew them. */
    public static boolean sprites(Sprite kind, Location at, Color color, int count, double spread, double size,
                                  org.bukkit.util.Vector drift, int ticks) {
        Renderer r = renderer;
        if (r == null || kind == null || !placed(at) || count <= 0) {
            return false;
        }
        r.sprites(kind, at, color, Math.min(12, count), Math.max(0.0, spread), Math.max(0.05, size), drift, ticks);
        return true;
    }

    private static boolean placed(Location at) {
        return at != null && at.getWorld() != null;
    }

    public static void telegraph(Location centre, double radius, int ticks, Color color) {
        Renderer r = renderer;
        if (r != null && centre != null && centre.getWorld() != null) {
            r.telegraph(centre, radius, ticks, color);
        }
    }

    /** Pack sound at a spot, for everyone near it. */
    public static void sound(Location at, String key, SoundCategory category, float volume, float pitch) {
        if (at != null && at.getWorld() != null && key != null) {
            at.getWorld().playSound(at, key, category, volume, pitch);
        }
    }

    /** Pack sound for one player only (UI). */
    public static void sound(Player player, String key, float volume, float pitch) {
        if (player != null && key != null) {
            player.playSound(player.getLocation(), key, SoundCategory.MASTER, volume, pitch);
        }
    }

    /*
     * Our own recorded sounds (assets/aetherion/sounds_lullvane.json, ids of the 2026-12-13 sound list). Never
     * AMBIENT for anything that has to be heard: many players have that slider low or off.
     */

    /** One of our own sounds for this player only. */
    public static void own(Player player, String id, float volume, float pitch) {
        if (player != null && id != null && volume > 0f) {
            player.playSound(player.getLocation(), "aetherion:" + id, SoundCategory.PLAYERS, volume, pitch);
        }
    }

    /** One of our own sounds at a spot, for everyone near it (volume above 1 carries further). */
    public static void own(Location at, String id, float volume, float pitch) {
        if (volume > 0f) {
            sound(at, "aetherion:" + id, SoundCategory.NEUTRAL, volume, pitch);
        }
    }

    /* ------------------------------------------------------------------ the particle-to-shape translator */

    /*
     * One visual language for every plugin (Robb 2026-12-13: "durch irgendwas passendes Eigenes ersetzt ... was Custom
     * Eigenes passt besser, weil wir alles Custom Eigen haben"): no vanilla particle is ever spawned by our code. What a
     * particle call meant is drawn with our own pack art: smoke puffs that swell as they rise, droplets, bubbles,
     * petals, hearts, notes, stars, glowing motes, flame tongues, sparks, star bursts and shockwaves, real block chips.
     * Every spawnParticle of every plugin goes through particle(...) below (same arguments as World/Player
     * spawnParticle), which hands it to puff. Without a renderer nothing is drawn at all.
     */
    public static final Color FIRE = Color.fromRGB(0xFF7A2A);
    public static final Color SOUL = Color.fromRGB(0x5FD8E8);
    public static final Color VOID = Color.fromRGB(0xB46BFF);
    public static final Color GOLD = Color.fromRGB(0xFFD86B);
    public static final Color SPARK = Color.fromRGB(0xFFF1A0);
    public static final Color ICE = Color.fromRGB(0xBFE8FF);
    public static final Color LIFE = Color.fromRGB(0x7EE07A);
    public static final Color BLOOD = Color.fromRGB(0xFF5A4A);
    public static final Color ASH = Color.fromRGB(0x6A6470);
    public static final Color WATER = Color.fromRGB(0x6FB6FF);
    public static final Color PALE = Color.fromRGB(0xECE8DE);
    /** chimney and campfire smoke: a warm light grey that reads against sky and stone */
    public static final Color SMOKE = Color.fromRGB(0xB9B2AA);
    public static final Color BLOSSOM = Color.fromRGB(0xF6B3CF);
    public static final Color HEART = Color.fromRGB(0xFF7FA6);

    /** Shapes drawn by the translator in one tick, over all plugins: a boss that sprays hundreds stays readable. */
    static final int BUDGET_PER_TICK = 64;
    private static final java.util.Map<String, Long> RECENT = new java.util.HashMap<>();
    private static long budgetTick = -1;
    private static int budgetUsed;

    /**
     * The burst a particle call stood for, drawn as our own shape sized from its spread. {@code data} is the
     * particle's data (block data for crumbs, dust options for a colour), may be null. Nothing is drawn without a
     * renderer: a vanilla particle is never the fallback.
     */
    public static void puff(Location at, Particle particle, int count, double spread, Object data) {
        if (at == null || at.getWorld() == null || particle == null || !active()) {
            return;
        }
        if (!org.bukkit.Bukkit.isPrimaryThread()) {
            // displays are spawned on the main thread only; a call from a worker draws a tick later
            org.bukkit.plugin.Plugin core = org.bukkit.Bukkit.getPluginManager().getPlugin("AetherionCore");
            Player only = viewer;
            if (core != null && core.isEnabled()) {
                org.bukkit.Bukkit.getScheduler().runTask(core, () -> {
                    if (only == null) {
                        puff(at, particle, count, spread, data);
                    } else if (only.isOnline()) {
                        only(only, () -> puff(at, particle, count, spread, data));
                    }
                });
            }
            return;
        }
        long now = org.bukkit.Bukkit.getCurrentTick();
        if (!fresh(at, particle, count, now)) {
            return;
        }
        if (budgetTick != now) {
            budgetTick = now;
            budgetUsed = 0;
        }
        if (++budgetUsed > BUDGET_PER_TICK) {
            return;
        }
        draw(Shape.of(particle, count, data), at, particle, count, spread, data);
    }

    /** {@link #puff} without particle data. */
    public static void puff(Location at, Particle particle, int count, double spread) {
        puff(at, particle, count, spread, null);
    }

    /**
     * Code that redrew a burst every tick: one shape per kind and spot is plenty. Single dots (lines drawn point by
     * point) keep one per block every half second, other whispers one per two blocks a second, bursts may repeat
     * after five ticks. Per viewer, so a private effect never eats a public one.
     */
    private static boolean fresh(Location at, Particle particle, int count, long now) {
        Shape shape = Shape.of(particle, count, null);
        int cell = shape == Shape.DOT ? 0 : 1;
        String key = particle.ordinal() + "|" + (at.getBlockX() >> cell) + "|" + (at.getBlockY() >> cell) + "|"
                + (at.getBlockZ() >> cell) + (viewer == null ? "" : "|" + viewer.getUniqueId());
        Long last = RECENT.get(key);
        long gap = shape == Shape.DOT ? 10 : count <= 2 ? 20 : 5;
        if (last != null && now - last < gap) {
            return false;
        }
        if (RECENT.size() > 4096) {
            RECENT.clear();
        }
        RECENT.put(key, now);
        return true;
    }

    /** What a vanilla particle becomes. Package-private so the mapping can be checked without a server. */
    enum Shape {
        BOOM, FLAME, EMBERS, SMOKE, PUFF, GUST, SPLASH, BUBBLES, DRIPS, PETALS, HEARTS, NOTES, GLINTS, ANGER, MOTES,
        SNOW, MAGIC, SPARK, CHIPS, DOT;

        static Shape of(Particle particle, int count, Object data) {
            return switch (particle) {
                case EXPLOSION, EXPLOSION_EMITTER, FLASH, SONIC_BOOM -> BOOM;
                case FLAME, SMALL_FLAME, SOUL_FIRE_FLAME -> FLAME;
                case LAVA, DRIPPING_LAVA, FALLING_LAVA, LANDING_LAVA -> EMBERS;
                case SMOKE, LARGE_SMOKE, CAMPFIRE_COSY_SMOKE, CAMPFIRE_SIGNAL_SMOKE, SQUID_INK, GLOW_SQUID_INK,
                     WHITE_SMOKE -> SMOKE;
                case CLOUD, POOF, DUST_PLUME -> PUFF;
                case GUST, SMALL_GUST, GUST_EMITTER_LARGE, GUST_EMITTER_SMALL, SWEEP_ATTACK -> GUST;
                case SPLASH, FISHING, BUBBLE_POP, RAIN -> SPLASH;
                case BUBBLE, BUBBLE_COLUMN_UP, CURRENT_DOWN -> BUBBLES;
                case DRIPPING_WATER, FALLING_WATER, DRIPPING_DRIPSTONE_WATER, FALLING_DRIPSTONE_WATER, LANDING_HONEY,
                     DRIPPING_HONEY, FALLING_HONEY, FALLING_NECTAR, DRIPPING_OBSIDIAN_TEAR, FALLING_OBSIDIAN_TEAR,
                     LANDING_OBSIDIAN_TEAR, ITEM_SLIME -> DRIPS;
                case CHERRY_LEAVES, SPORE_BLOSSOM_AIR, FALLING_SPORE_BLOSSOM -> PETALS;
                case HEART -> HEARTS;
                case NOTE -> NOTES;
                case HAPPY_VILLAGER, COMPOSTER, EGG_CRACK -> GLINTS;
                case ANGRY_VILLAGER -> ANGER;
                case SOUL, SCULK_SOUL, WHITE_ASH, ASH, END_ROD, GLOW, WAX_ON, WAX_OFF, ENCHANT, TOTEM_OF_UNDYING,
                     MYCELIUM, FALLING_DUST, CRIMSON_SPORE, WARPED_SPORE -> MOTES;
                case SNOWFLAKE, ITEM_SNOWBALL -> SNOW;
                case PORTAL, REVERSE_PORTAL, WITCH, DRAGON_BREATH, EFFECT, INSTANT_EFFECT, ENTITY_EFFECT, NAUTILUS,
                     VAULT_CONNECTION, TRIAL_OMEN, OMINOUS_SPAWNING -> MAGIC;
                case BLOCK, DUST_PILLAR, BLOCK_MARKER, ITEM -> CHIPS;
                case DUST, DUST_COLOR_TRANSITION -> count <= 2 ? DOT : SPARK;
                default -> SPARK;
            };
        }
    }

    private static void draw(Shape shape, Location at, Particle particle, int count, double spread, Object data) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double size = Math.max(0.5, Math.min(4.0, spread * 2.0 + Math.sqrt(Math.max(1, count)) * 0.15));
        int few = Math.max(1, Math.min(5, (count + 3) / 4));
        double around = Math.max(0.15, Math.min(2.5, spread * 0.8));
        Color color = colorOf(particle, data);
        switch (shape) {
            case BOOM -> {
                burst(at, particle == Particle.FLASH ? PALE : Color.fromRGB(0xFFC070), size * 1.4, 10);
                wave(ground(at), particle == Particle.SONIC_BOOM ? SOUL : PALE, size * 1.3, 12);
                if (particle != Particle.FLASH) {
                    sprites(Sprite.SMOKE, at, SMOKE, 4, size * 0.4, 0.9, new Vector(0, 1.6, 0), 26);
                }
            }
            case FLAME -> {
                int n = Math.max(1, Math.min(4, count / 6));
                for (int i = 0; i < n; i++) {
                    // a steady little fire (redrawn about once a second) burns until the next draw instead of blinking
                    flame(jitter(at, spread * 0.6), color, (count <= 2 ? 0.35 : 0.5) + size * 0.25, count <= 2 ? 24 : 12 + i * 2);
                }
            }
            case EMBERS -> sprites(Sprite.MOTE, at, FIRE, few + 1, around, 0.16, new Vector(0, 1.1, 0), 24);
            case SMOKE -> {
                boolean campfire = particle == Particle.CAMPFIRE_COSY_SMOKE || particle == Particle.CAMPFIRE_SIGNAL_SMOKE;
                boolean dark = particle == Particle.LARGE_SMOKE || particle == Particle.SQUID_INK;
                Color tone = particle == Particle.GLOW_SQUID_INK ? SOUL : dark ? ASH : campfire ? SMOKE : PALE;
                double puff = campfire ? 0.7 : dark ? 0.6 : 0.42;
                double rise = campfire ? 3.2 : 1.4;
                sprites(Sprite.SMOKE, at, tone, campfire ? Math.min(2, few) : few, around * 0.6, puff,
                        new Vector(rng.nextDouble(-0.3, 0.3), rise, rng.nextDouble(-0.3, 0.3)), campfire ? 50 : 26);
            }
            case PUFF -> sprites(Sprite.SMOKE, at, PALE, Math.max(2, few), around, 0.5, new Vector(0, 0.6, 0), 16);
            case GUST -> wave(ground(at), color, size, 10);
            case SPLASH -> {
                sprites(Sprite.DROP, at, WATER, Math.max(2, few + 1), around * 0.6, 0.22, new Vector(0, 0.9, 0), 12);
                if (count > 2) {
                    wave(ground(at), WATER, Math.min(2.0, size * 0.6), 10);
                }
            }
            case BUBBLES -> sprites(Sprite.BUBBLE, at, WATER, few, around, 0.2, new Vector(0, 1.0, 0), 18);
            case DRIPS -> sprites(Sprite.DROP, at, particle == Particle.ITEM_SLIME ? LIFE : color, Math.min(2, few),
                    around * 0.5, 0.18, new Vector(0, -0.9, 0), 12);
            case PETALS -> sprites(Sprite.PETAL, at, BLOSSOM, few, Math.max(0.4, around), 0.26,
                    new Vector(rng.nextDouble(-0.6, 0.6), -1.1, rng.nextDouble(-0.6, 0.6)), 40);
            case HEARTS -> sprites(Sprite.HEART, at, HEART, Math.min(3, few), around * 0.6, 0.3, new Vector(0, 0.8, 0), 20);
            case NOTES -> sprites(Sprite.NOTE, at, GOLD, 1, 0.1, 0.32, new Vector(0, 0.8, 0), 20);
            case GLINTS -> sprites(Sprite.STAR, at, LIFE, Math.min(3, few), Math.max(0.25, around), 0.2,
                    new Vector(0, 0.5, 0), 16);
            case ANGER -> spark(at, BLOOD, 0.6);
            case MOTES -> sprites(Sprite.MOTE, at, color, count <= 2 ? 1 : Math.max(2, Math.min(6, count / 4)),
                    Math.max(0.2, spread * 0.7), 0.18, new Vector(0, 1.2 + spread, 0), 22);
            case SNOW -> sprites(Sprite.MOTE, at, ICE, few, Math.max(0.3, around), 0.14, new Vector(0, -1.0, 0), 30);
            case MAGIC -> {
                orb(at, null, color, size * 0.8, 12);
                motes(at, color, 3, Math.max(0.2, spread * 0.6), new Vector(0, 1.0, 0), 18);
            }
            case CHIPS -> {
                BlockData block = data instanceof BlockData b ? b
                        : data instanceof org.bukkit.inventory.ItemStack item && item.getType().isBlock()
                        ? item.getType().createBlockData() : null;
                if (block != null) {
                    chips(at, block, Math.max(3, Math.min(10, count / 4)), Math.max(0.6, spread * 1.6));
                } else {
                    spark(at, color, Math.max(0.5, size * 0.4));
                }
            }
            case DOT -> sprites(Sprite.MOTE, at, color, 1, 0.0, 0.16, null, 10);
            case SPARK -> spark(at, color, Math.max(0.5, size * 0.5));
        }
    }

    private static Color colorOf(Particle particle, Object data) {
        if (data instanceof Particle.DustOptions dust) {
            return dust.getColor();
        }
        if (data instanceof Color c) {
            return c;
        }
        return tint(particle);
    }

    /** The colour a particle-drawn effect reads as. */
    public static Color tint(Particle particle) {
        if (particle == null) {
            return PALE;
        }
        return switch (particle) {
            case FLAME, SMALL_FLAME, LAVA, DRIPPING_LAVA, FALLING_LAVA, LANDING_LAVA -> FIRE;
            case SOUL_FIRE_FLAME, SOUL, SCULK_SOUL -> SOUL;
            case WITCH, PORTAL, REVERSE_PORTAL, DRAGON_BREATH, ENCHANT -> VOID;
            case CRIT, ENCHANTED_HIT, WAX_ON, WAX_OFF, TOTEM_OF_UNDYING -> GOLD;
            case ELECTRIC_SPARK, FIREWORK, END_ROD, GLOW -> SPARK;
            case SNOWFLAKE, ITEM_SNOWBALL -> ICE;
            case HAPPY_VILLAGER, COMPOSTER, SPORE_BLOSSOM_AIR, MYCELIUM -> LIFE;
            case DAMAGE_INDICATOR, ANGRY_VILLAGER -> BLOOD;
            case SMOKE, LARGE_SMOKE, ASH, SQUID_INK, WHITE_ASH -> ASH;
            case SPLASH, BUBBLE, BUBBLE_POP, BUBBLE_COLUMN_UP, FALLING_WATER, DRIPPING_WATER -> WATER;
            case DRIPPING_HONEY, FALLING_HONEY, LANDING_HONEY, FALLING_NECTAR -> GOLD;
            case CHERRY_LEAVES -> BLOSSOM;
            case HEART -> HEART;
            default -> PALE;
        };
    }

    private static Location ground(Location at) {
        return at.clone().add(0, 0.05, 0);
    }

    private static Location jitter(Location at, double spread) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        return at.clone().add(rng.nextGaussian() * spread, 0, rng.nextGaussian() * spread);
    }

    /* ------------------------------------------------------------------ spawnParticle, our way */

    /*
     * The same arguments as World#spawnParticle and Player#spawnParticle, so a call site only changes its receiver:
     * de.aetherion.core.api.Vfx.particle(world, p, at, 5, 0.3, 0.2, 0.3, 0.02) is Vfx.particle(world, p, at, 5, 0.3, 0.2, 0.3, 0.02).
     * A Player receiver draws for that player only. The extra (speed) and force arguments have no meaning for a
     * shape and are ignored; count 0 (offsets are a direction) is one small shape.
     */

    private static void send(World world, Player only, Particle particle, double x, double y, double z, int count,
                             double dx, double dy, double dz, Object data) {
        if (world == null || particle == null) {
            return;
        }
        Location at = new Location(world, x, y, z);
        int n = count <= 0 ? 1 : count;
        double spread = count <= 0 ? 0.1 : Math.max(Math.abs(dx), Math.max(Math.abs(dz), Math.abs(dy) * 0.6));
        if (only == null) {
            puff(at, particle, n, spread, data);
        } else {
            only(only, () -> puff(at, particle, n, spread, data));
        }
    }

    public static void particle(World w, Particle p, Location at, int count) {
        if (at != null) send(w, null, p, at.getX(), at.getY(), at.getZ(), count, 0, 0, 0, null);
    }

    public static void particle(World w, Particle p, double x, double y, double z, int count) {
        send(w, null, p, x, y, z, count, 0, 0, 0, null);
    }

    public static <T> void particle(World w, Particle p, Location at, int count, T data) {
        if (at != null) send(w, null, p, at.getX(), at.getY(), at.getZ(), count, 0, 0, 0, data);
    }

    public static <T> void particle(World w, Particle p, double x, double y, double z, int count, T data) {
        send(w, null, p, x, y, z, count, 0, 0, 0, data);
    }

    public static void particle(World w, Particle p, Location at, int count, double dx, double dy, double dz) {
        if (at != null) send(w, null, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, null);
    }

    public static void particle(World w, Particle p, double x, double y, double z, int count, double dx, double dy,
                                double dz) {
        send(w, null, p, x, y, z, count, dx, dy, dz, null);
    }

    public static <T> void particle(World w, Particle p, Location at, int count, double dx, double dy, double dz,
                                    T data) {
        if (at != null) send(w, null, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, data);
    }

    public static <T> void particle(World w, Particle p, double x, double y, double z, int count, double dx, double dy,
                                    double dz, T data) {
        send(w, null, p, x, y, z, count, dx, dy, dz, data);
    }

    public static void particle(World w, Particle p, Location at, int count, double dx, double dy, double dz,
                                double extra) {
        if (at != null) send(w, null, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, null);
    }

    public static void particle(World w, Particle p, double x, double y, double z, int count, double dx, double dy,
                                double dz, double extra) {
        send(w, null, p, x, y, z, count, dx, dy, dz, null);
    }

    public static <T> void particle(World w, Particle p, Location at, int count, double dx, double dy, double dz,
                                    double extra, T data) {
        if (at != null) send(w, null, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, data);
    }

    public static <T> void particle(World w, Particle p, double x, double y, double z, int count, double dx, double dy,
                                    double dz, double extra, T data) {
        send(w, null, p, x, y, z, count, dx, dy, dz, data);
    }

    public static <T> void particle(World w, Particle p, Location at, int count, double dx, double dy, double dz,
                                    double extra, T data, boolean force) {
        if (at != null) send(w, null, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, data);
    }

    public static <T> void particle(World w, Particle p, double x, double y, double z, int count, double dx, double dy,
                                    double dz, double extra, T data, boolean force) {
        send(w, null, p, x, y, z, count, dx, dy, dz, data);
    }

    public static void particle(Player v, Particle p, Location at, int count) {
        if (v != null && at != null) send(v.getWorld(), v, p, at.getX(), at.getY(), at.getZ(), count, 0, 0, 0, null);
    }

    public static void particle(Player v, Particle p, double x, double y, double z, int count) {
        if (v != null) send(v.getWorld(), v, p, x, y, z, count, 0, 0, 0, null);
    }

    public static <T> void particle(Player v, Particle p, Location at, int count, T data) {
        if (v != null && at != null) send(v.getWorld(), v, p, at.getX(), at.getY(), at.getZ(), count, 0, 0, 0, data);
    }

    public static <T> void particle(Player v, Particle p, double x, double y, double z, int count, T data) {
        if (v != null) send(v.getWorld(), v, p, x, y, z, count, 0, 0, 0, data);
    }

    public static void particle(Player v, Particle p, Location at, int count, double dx, double dy, double dz) {
        if (v != null && at != null) send(v.getWorld(), v, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, null);
    }

    public static void particle(Player v, Particle p, double x, double y, double z, int count, double dx, double dy,
                                double dz) {
        if (v != null) send(v.getWorld(), v, p, x, y, z, count, dx, dy, dz, null);
    }

    public static <T> void particle(Player v, Particle p, Location at, int count, double dx, double dy, double dz,
                                    T data) {
        if (v != null && at != null) send(v.getWorld(), v, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, data);
    }

    public static <T> void particle(Player v, Particle p, double x, double y, double z, int count, double dx, double dy,
                                    double dz, T data) {
        if (v != null) send(v.getWorld(), v, p, x, y, z, count, dx, dy, dz, data);
    }

    public static void particle(Player v, Particle p, Location at, int count, double dx, double dy, double dz,
                                double extra) {
        if (v != null && at != null) send(v.getWorld(), v, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, null);
    }

    public static void particle(Player v, Particle p, double x, double y, double z, int count, double dx, double dy,
                                double dz, double extra) {
        if (v != null) send(v.getWorld(), v, p, x, y, z, count, dx, dy, dz, null);
    }

    public static <T> void particle(Player v, Particle p, Location at, int count, double dx, double dy, double dz,
                                    double extra, T data) {
        if (v != null && at != null) send(v.getWorld(), v, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, data);
    }

    public static <T> void particle(Player v, Particle p, double x, double y, double z, int count, double dx, double dy,
                                    double dz, double extra, T data) {
        if (v != null) send(v.getWorld(), v, p, x, y, z, count, dx, dy, dz, data);
    }

    public static <T> void particle(Player v, Particle p, Location at, int count, double dx, double dy, double dz,
                                    double extra, T data, boolean force) {
        if (v != null && at != null) send(v.getWorld(), v, p, at.getX(), at.getY(), at.getZ(), count, dx, dy, dz, data);
    }

    /** A Paper particle builder, drawn our way: for its receivers only when it names them, else for everyone near. */
    public static void particle(com.destroystokyo.paper.ParticleBuilder b) {
        if (b == null || b.location() == null) {
            return;
        }
        Location at = b.location();
        java.util.List<Player> to = b.receivers();
        if (to == null) {
            send(at.getWorld(), null, b.particle(), at.getX(), at.getY(), at.getZ(), b.count(), b.offsetX(),
                    b.offsetY(), b.offsetZ(), b.data());
            return;
        }
        for (Player p : to) {
            if (p != null && p.getWorld() == at.getWorld()) {
                send(at.getWorld(), p, b.particle(), at.getX(), at.getY(), at.getZ(), b.count(), b.offsetX(),
                        b.offsetY(), b.offsetZ(), b.data());
            }
        }
    }
}
