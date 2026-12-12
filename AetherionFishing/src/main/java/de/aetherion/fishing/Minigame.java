package de.aetherion.fishing;

import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Every number of one cast, read once from {@code minigame.*} in the config (docs/fishing/DESIGN.md has the table).
 * Nothing here knows Bukkit's world: the controller asks, the unit tests ask the same way.
 */
public final class Minigame {

    /** How a water changes a cast: its wait, extra nibbles, the marker's pace, the window's size. */
    public record Temper(String id, double waitFactor, int nibbles, double marker, int zone) {
        static final Temper PLAIN = new Temper("plain", 1.0d, 0, 1.0d, 0);
    }

    /** One kind of fight (rare, legendary). */
    public record FightShape(int holdCells, double speed, double gripStart, int winTicks, int drainTicks,
                             int maxTicks, int restTicks) {
    }

    final double waitBase;
    final double waitPerSpeed;
    final double waitMin;
    final double waitMax;
    final double waitJitter;
    final int nibbleMax;
    final double nibbleChance;
    final int nibbleTrapTicks;
    final boolean nibbleBreaksStreak;
    final double markerSpeed;
    final double fastFactor;
    final int perfectXp;
    final int streakXpCap;
    final double viewDegrees;
    final int tiredCells;
    final boolean reelEndsFight;
    final FightShape heavy;
    final FightShape giant;
    private final Map<String, Temper> tempers = new HashMap<>();
    private final Map<String, String> waterTempers = new HashMap<>();

    Minigame(ConfigurationSection root) {
        ConfigurationSection c = root == null ? null : root.getConfigurationSection("minigame");
        waitBase = num(c, "wait.base-seconds", 7.0d);
        waitPerSpeed = num(c, "wait.per-fish-speed", 0.05d);
        waitMin = num(c, "wait.min-seconds", 1.5d);
        waitMax = num(c, "wait.max-seconds", 9.0d);
        waitJitter = Math.max(0.0d, Math.min(0.5d, num(c, "wait.jitter", 0.2d)));
        nibbleMax = (int) num(c, "nibbles.max", 2);
        nibbleChance = num(c, "nibbles.chance", 0.55d);
        nibbleTrapTicks = (int) num(c, "nibbles.trap-ticks", 14);
        nibbleBreaksStreak = c != null && c.getBoolean("nibbles.break-streak", false);
        markerSpeed = Math.max(0.1d, num(c, "strike.marker-cells-per-tick", 0.5d));
        fastFactor = Math.max(1.0d, num(c, "strike.fast-factor", 1.34d));
        perfectXp = (int) num(c, "strike.perfect-xp", 4);
        streakXpCap = (int) num(c, "strike.streak-xp-cap", 3);
        viewDegrees = Math.max(10.0d, num(c, "fight.view-degrees", 44.0d));
        tiredCells = (int) num(c, "fight.tired-cells", 1);
        reelEndsFight = c == null || c.getBoolean("fight.reel-ends-it", true);
        heavy = shape(c, "fight.rare", new FightShape(6, 0.34d, 0.40d, 50, 45, 200, 8));
        giant = shape(c, "fight.legendary", new FightShape(5, 0.50d, 0.35d, 70, 36, 260, 4));
        ConfigurationSection t = c == null ? null : c.getConfigurationSection("tempers");
        if (t != null) {
            for (String id : t.getKeys(false)) {
                tempers.put(id.toLowerCase(Locale.ROOT), new Temper(id.toLowerCase(Locale.ROOT),
                        Math.max(0.2d, t.getDouble(id + ".wait", 1.0d)), t.getInt(id + ".nibbles", 0),
                        Math.max(0.3d, t.getDouble(id + ".marker", 1.0d)), t.getInt(id + ".zone", 0)));
            }
        }
        ConfigurationSection w = c == null ? null : c.getConfigurationSection("water-tempers");
        if (w != null) {
            for (String water : w.getKeys(false)) {
                waterTempers.put(water.toLowerCase(Locale.ROOT), String.valueOf(w.getString(water)).toLowerCase(Locale.ROOT));
            }
        }
    }

    /** The jar's defaults without a config (tests). */
    static Minigame defaults() {
        return new Minigame(null);
    }

    /** The temper of a water id, or the plain one for null / unknown. */
    public Temper temper(String waterId) {
        if (waterId == null) {
            return Temper.PLAIN;
        }
        String id = waterTempers.get(waterId.toLowerCase(Locale.ROOT));
        Temper temper = id == null ? null : tempers.get(id);
        return temper == null ? Temper.PLAIN : temper;
    }

    FightShape shape(CastSession.Pull pull) {
        return pull == CastSession.Pull.GIANT ? giant : heavy;
    }

    /**
     * The wait before a bite, in ticks: the base, shorter by Fish Speed and by the Faster Bites share, a little
     * shorter or longer by chance ({@code roll} 0..1), inside min..max.
     */
    int waitTicks(double fishSpeed, double fasterBites, double roll) {
        double seconds = waitBase - Math.max(0.0d, fishSpeed) * waitPerSpeed;
        seconds *= Math.max(0.0d, 1.0d - fasterBites);
        seconds *= 1.0d + (Math.max(0.0d, Math.min(1.0d, roll)) * 2.0d - 1.0d) * waitJitter;
        seconds = Math.max(waitMin, Math.min(waitMax, seconds));
        return Math.max(20, (int) Math.round(seconds * 20.0d));
    }

    /**
     * When the float dips without a bite, as ticks left on the wait, latest first. Never in the first second after
     * the float settled and never in the last second and a half, so a nibble is never mistaken for the bite.
     */
    int[] nibbles(int waitTicks, int extra, Random random) {
        int most = Math.max(0, Math.min(4, nibbleMax + extra));
        int from = 30;
        int to = waitTicks - 20;
        if (most == 0 || to - from < 12) {
            return new int[0];
        }
        int[] picked = new int[most];
        int n = 0;
        for (int i = 0; i < most; i++) {
            if (random.nextDouble() >= nibbleChance) {
                continue;
            }
            int at = from + random.nextInt(to - from);
            boolean clash = false;
            for (int k = 0; k < n; k++) {
                clash |= Math.abs(picked[k] - at) < nibbleTrapTicks + 6;
            }
            if (!clash) {
                picked[n++] = at;
            }
        }
        int[] out = java.util.Arrays.copyOf(picked, n);
        java.util.Arrays.sort(out);
        for (int i = 0; i < n / 2; i++) {
            int swap = out[i];
            out[i] = out[n - 1 - i];
            out[n - 1 - i] = swap;
        }
        return out;
    }

    private static FightShape shape(ConfigurationSection c, String path, FightShape fallback) {
        ConfigurationSection s = c == null ? null : c.getConfigurationSection(path);
        if (s == null) {
            return fallback;
        }
        return new FightShape(Math.max(2, s.getInt("hold-cells", fallback.holdCells())),
                Math.max(0.05d, s.getDouble("speed", fallback.speed())),
                Math.max(0.05d, Math.min(0.95d, s.getDouble("grip-start", fallback.gripStart()))),
                Math.max(10, s.getInt("win-ticks", fallback.winTicks())),
                Math.max(10, s.getInt("drain-ticks", fallback.drainTicks())),
                Math.max(40, s.getInt("max-ticks", fallback.maxTicks())),
                Math.max(0, s.getInt("rest-ticks", fallback.restTicks())));
    }

    private static double num(ConfigurationSection c, String path, double fallback) {
        return c == null ? fallback : c.getDouble(path, fallback);
    }
}
