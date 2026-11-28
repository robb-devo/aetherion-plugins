package de.aetherion.pit.hub.fx;

import de.aetherion.core.api.Vfx;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/**
 * What the hub draws and plays instead of vanilla particles (2026-11-28): the network's display effects
 * ({@link Vfx}, drawn here by {@link HubVfx}) plus the hub's own sprites and pack sounds.
 */
public final class HubFx {

    public static final String QUACK = "aetherion:hub.quack";
    public static final String QUACK_DOUBLE = "aetherion:hub.quack2";
    public static final String BELL = "aetherion:hub.bell";
    public static final String CHIME = "aetherion:hub.chime";
    public static final String HORN = "aetherion:hub.horn";

    public static final Color AETHER = Color.fromRGB(0xC77DFF);
    public static final Color AETHER_PINK = Color.fromRGB(0xF08CFF);
    public static final Color BLOSSOM = Color.fromRGB(0xF8BBD0);
    public static final Color BLOSSOM_DEEP = Color.fromRGB(0xF48FB1);
    public static final Color GOLD = Color.fromRGB(0xFFD86B);
    public static final Color WARM = Color.fromRGB(0xFFC46B);
    public static final Color SKY = Color.fromRGB(0x9BE4F5);
    public static final Color PALE = Color.fromRGB(0xF4F1E8);
    public static final Color DUCK = Color.fromRGB(0xFFD83B);
    public static final Color BLURPLE = Color.fromRGB(0x7C89F7);
    public static final Color LEAF = Color.fromRGB(0x8FD98A);

    private static HubVfx vfx;

    private HubFx() {
    }

    public static void init(JavaPlugin plugin) {
        vfx = new HubVfx(plugin);
        vfx.sweep();
        if (!Vfx.active()) {
            Vfx.register(vfx);
        }
    }

    public static void shutdown() {
        if (vfx != null) {
            Vfx.unregister(vfx);
            vfx.sweep();
            vfx = null;
        }
    }

    public static HubVfx vfx() {
        return vfx;
    }

    /** A handful of one sprite thrown around {@code at}: each drifts by {@code drift} (jittered) and turns. */
    public static void sprites(Location at, char glyph, Color color, int count, double spread, Vector drift, int ticks,
                               double size) {
        if (vfx == null || at == null || at.getWorld() == null) {
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            Location from = at.clone().add(r.nextGaussian() * spread, r.nextGaussian() * spread * 0.6, r.nextGaussian() * spread);
            Vector d = drift == null ? new Vector() : drift.clone().multiply(0.7 + r.nextDouble() * 0.6)
                    .add(new Vector(r.nextGaussian() * 0.25, r.nextGaussian() * 0.15, r.nextGaussian() * 0.25));
            float spin = (float) ((r.nextBoolean() ? 1 : -1) * (1.5 + r.nextDouble() * 2.5));
            vfx.sprite(from, glyph, color, size * (0.8 + r.nextDouble() * 0.4), d, ticks - r.nextInt(Math.max(1, ticks / 4)), spin);
        }
    }

    /** Cherry petals that tumble down and sideways. */
    public static void petals(Location at, int count, double spread) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            sprites(at, HubVfx.PETAL, r.nextInt(3) == 0 ? BLOSSOM_DEEP : BLOSSOM, 1, spread,
                    new Vector(0.6, -1.3, 0.3), 38, 0.2);
        }
    }

    public static void notes(Location at, int count, Color color) {
        sprites(at, HubVfx.NOTE, color, count, 0.35, new Vector(0, 1.3, 0), 30, 0.34);
    }

    public static void hearts(Location at, int count) {
        sprites(at, HubVfx.HEART, Color.fromRGB(0xFF7A9A), count, 0.3, new Vector(0, 1.0, 0), 30, 0.26);
    }

    public static void feathers(Location at, int count, Color color) {
        sprites(at, HubVfx.FEATHER, color, count, 0.4, new Vector(0.3, -0.7, 0.2), 40, 0.32);
    }

    public static void stars(Location at, int count, Color color, double spread) {
        sprites(at, HubVfx.STAR, color, count, spread, new Vector(0, 0.9, 0), 26, 0.24);
    }

    /** A soft twinkle or two around a spot. */
    public static void twinkle(Location at, Color color, int count, double spread) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            Vfx.spark(at.clone().add(r.nextGaussian() * spread, r.nextGaussian() * spread * 0.6, r.nextGaussian() * spread),
                    color, 0.35 + r.nextDouble() * 0.25);
        }
    }

    /** Pack sound at a spot for everyone near it. */
    public static void sound(Location at, String key, float volume, float pitch) {
        if (at != null && at.getWorld() != null) {
            at.getWorld().playSound(at, key, SoundCategory.AMBIENT, volume, pitch);
        }
    }

    /**
     * The duck and its ducklings (2026-11-28): a squeeze is answered on the "Friendly Creatures" slider, not on
     * "Ambient/Environment", which many players turn down to silence caves and rain (Robb had not heard a quack).
     */
    public static void quack(Location at, String key, float volume, float pitch) {
        if (at != null && at.getWorld() != null) {
            at.getWorld().playSound(at, key, SoundCategory.NEUTRAL, volume, pitch);
        }
    }

    /** {@link #quack(Location, String, float, float)} for one player. */
    public static void quack(Player player, Location at, String key, float volume, float pitch) {
        if (player != null && at != null) {
            player.playSound(at, key, SoundCategory.NEUTRAL, volume, pitch);
        }
    }

    /** Pack sound for one player, placed at {@code at} (e.g. a few blocks towards something far away). */
    public static void sound(Player player, Location at, String key, float volume, float pitch) {
        if (player != null && at != null) {
            player.playSound(at, key, SoundCategory.AMBIENT, volume, pitch);
        }
    }
}
