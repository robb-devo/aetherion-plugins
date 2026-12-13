package de.aetherion.bossengine.fx;

import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.bossengine.instance.rite.RiteKit;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.util.Vector;

import de.aetherion.core.api.Vfx;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Combat spectacle per boss (the dungeon bosses; rite and exile bosses bring their own through RiteKit).
 * Nobody else borrows his crater / suck kit. The four rite bosses are drawn by their own
 * {@link RiteKit}s and only routed through here.
 */
public final class CombatTheatrics {

    private CombatTheatrics() {
    }

    public static String id(BossInstance instance) {
        if (instance == null || instance.getTemplate() == null || instance.getTemplate().getId() == null) {
            return "";
        }
        return instance.getTemplate().getId().toLowerCase(Locale.ROOT);
    }

    public static void slam(BossInstance instance, Location at) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        RiteKit kit = RiteKit.of(instance);
        if (kit != null) {
            kit.bodyMove("slam", 14);
            kit.slam(at, 3.0);
            return;
        }
        switch (id(instance)) {
            case "dungeon_sentinel" -> slamSentinel(at);
            case "dungeon_frostbound" -> slamFrost(at);
            case "dungeon_aetherion" -> slamDragon(at);
            default -> slamDefault(at);
        }
    }

    public static void ringAnnounce(BossInstance instance, Location at) {
        World world = at == null ? null : at.getWorld();
        if (world == null || RiteKit.owns(instance)) {
            return;
        }
        switch (id(instance)) {
            case "dungeon_sentinel" -> world.playSound(at, Sound.ENTITY_IRON_GOLEM_HURT, 1.2f, 0.55f);
            case "dungeon_frostbound" -> world.playSound(at, Sound.BLOCK_GLASS_BREAK, 1.1f, 0.45f);
            default -> world.playSound(at, Sound.ENTITY_WITHER_BREAK_BLOCK, 0.8f, 0.6f);
        }
    }

    public static void ringClimax(BossInstance instance, Location at, double radius) {
        if (at == null || at.getWorld() == null || RiteKit.owns(instance)) {
            return;
        }
        switch (id(instance)) {
            case "dungeon_sentinel" -> ringSentinel(at, radius);
            case "dungeon_frostbound" -> ringFrost(at, radius);
            default -> ringDefault(at, radius);
        }
    }

    public static void meteor(BossInstance instance, Location ground) {
        if (ground == null || ground.getWorld() == null) {
            return;
        }
        RiteKit kit = RiteKit.of(instance);
        if (kit != null) {
            kit.meteor(ground);
            return;
        }
        switch (id(instance)) {
            case "dungeon_sentinel" -> meteorSentinel(ground);
            case "dungeon_frostbound" -> meteorFrost(ground);
            default -> meteorDefault(ground);
        }
    }

    /** Phase-change opener for the rite bosses; false = caller keeps its default sting. */
    public static boolean transitionStart(BossInstance instance, Location at) {
        RiteKit kit = RiteKit.of(instance);
        if (kit == null || at == null || at.getWorld() == null) {
            return false;
        }
        kit.turn(at);
        return true;
    }

    public static void transitionPulse(BossInstance instance, Location at, int tick, int duration) {
        RiteKit kit = RiteKit.of(instance);
        if (kit != null && at != null && at.getWorld() != null) {
            kit.transitionTick(at, tick, duration);
        }
    }

    public static void transitionEnd(BossInstance instance, Location at) {
        RiteKit kit = RiteKit.of(instance);
        if (kit != null && at != null && at.getWorld() != null) {
            kit.turned(at);
        }
    }

    public static boolean meteorBurns(BossInstance instance) {
        return switch (id(instance)) {
            case "sparky", "skuldugery" -> true;
            default -> false;
        };
    }

    private static void slamSentinel(Location at) {
        World world = at.getWorld();
        world.playSound(at, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.2f, 0.7f);
        world.playSound(at, Sound.BLOCK_CHAIN_BREAK, 0.9f, 0.6f);
        if (Vfx.wave(at, Color.fromRGB(150, 205, 255), 3.0, 11)) {
            arcs(at, Color.fromRGB(150, 205, 255), 3, 2.6);
        } else {
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.ELECTRIC_SPARK, 28, Math.max(0.9, 0.9), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.CRIT, 16, Math.max(0.7, 0.7), null);
        }
        FakeDestruction.blockBurst(world, at, Material.IRON_BLOCK, 10);
    }

    private static void slamFrost(Location at) {
        World world = at.getWorld();
        world.playSound(at, Sound.BLOCK_GLASS_BREAK, 1.25f, 0.55f);
        world.playSound(at, Sound.ENTITY_PLAYER_HURT_FREEZE, 0.7f, 0.7f);
        if (!Vfx.wave(at, Color.fromRGB(190, 236, 255), 3.0, 12)) {
            de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.SNOWFLAKE, 28, Math.max(0.9, 0.9), null);
        }
        FakeDestruction.blockBurst(world, at, Material.PACKED_ICE, 16);
        FakeDestruction.blockBurst(world, at, Material.SNOW_BLOCK, 8);
        spikes(world, at, 6, 2.8, 3.6);
    }

    private static void slamDragon(Location at) {
        World world = at.getWorld();
        world.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 0.8f);
        if (Vfx.wave(at, Color.fromRGB(176, 92, 255), 3.0, 12)) {
            Vfx.orb(at.clone().add(0, 0.6, 0), null, Color.fromRGB(176, 92, 255), 1.6, 10);
            Vfx.motes(at.clone().add(0, 0.3, 0), Color.fromRGB(176, 92, 255), 5, 0.8, new Vector(0, 1.8, 0), 24);
            return;
        }
        de.aetherion.bossengine.fx.ShapeFx.puff(at.clone().add(0, 0.5, 0), Particle.DRAGON_BREATH, 24, Math.max(0.8, 0.8), null);
        de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.PORTAL, 20, Math.max(0.7, 0.7), null);
    }

    private static void slamDefault(Location at) {
        World world = at.getWorld();
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.1f);
        if (Vfx.wave(at, Color.fromRGB(236, 232, 222), 2.6, 11)) {
            Vfx.burst(at.clone().add(0, 0.5, 0), Color.fromRGB(236, 232, 222), 1.4, 8);
            Vfx.chips(at, at.clone().add(0, -1, 0).getBlock().getBlockData(), 6, 1.0);
            return;
        }
        de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.CLOUD, 18, Math.max(0.8, 0.8), null);
        de.aetherion.bossengine.fx.ShapeFx.puff(at, Particle.CRIT, 12, Math.max(0.6, 0.6), null);
    }

    private static void ringSentinel(Location at, double radius) {
        World world = at.getWorld();
        world.playSound(at, Sound.BLOCK_ANVIL_PLACE, 0.7f, 1.2f);
        if (Vfx.wave(at, Color.fromRGB(150, 205, 255), radius, 14)) {
            arcs(at, Color.fromRGB(150, 205, 255), 4, radius);
            return;
        }
        ring(world, at, radius, Particle.ELECTRIC_SPARK, 0.25);
        de.aetherion.bossengine.fx.ShapeFx.puff(at.clone().add(0, 0.6, 0), Particle.CRIT, 16, Math.max(0.5, 0.5), null);
    }

    private static void ringFrost(Location at, double radius) {
        World world = at.getWorld();
        world.playSound(at, Sound.BLOCK_GLASS_BREAK, 1.05f, 0.7f);
        if (!Vfx.wave(at, Color.fromRGB(190, 236, 255), radius, 14)) {
            ring(world, at, radius, Particle.SNOWFLAKE, 0.3);
        }
        FakeDestruction.blockBurst(world, at, Material.ICE, 12);
        spikes(world, at, 8, radius * 0.45, 3.2);
    }

    private static void ringDefault(Location at, double radius) {
        World world = at.getWorld();
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.45f, 0.85f);
        if (!Vfx.wave(at, Color.fromRGB(236, 232, 222), radius, 14)) {
            ring(world, at, radius, Particle.CLOUD, 0.2);
        }
    }

    private static void meteorSentinel(Location ground) {
        if (fall(ground, Color.fromRGB(150, 205, 255))) {
            arcs(ground, Color.fromRGB(150, 205, 255), 2, 2.0);
        }
        World world = ground.getWorld();
        if (!Vfx.active()) column(world, ground, Particle.ELECTRIC_SPARK, Particle.CRIT, 14);
        world.playSound(ground, Sound.BLOCK_CHAIN_BREAK, 1.0f, 0.7f);
        FakeDestruction.blockBurst(world, ground, Material.IRON_BLOCK, 8);
    }

    private static void meteorFrost(Location ground) {
        if (fall(ground, Color.fromRGB(190, 236, 255))) {
            Vfx.spark(ground.clone().add(0, 0.6, 0), Color.fromRGB(190, 236, 255), 1.2);
        }
        World world = ground.getWorld();
        if (!Vfx.active()) column(world, ground, Particle.SNOWFLAKE, Particle.CLOUD, 14);
        world.playSound(ground, Sound.BLOCK_GLASS_BREAK, 1.1f, 0.5f);
        FakeDestruction.blockBurst(world, ground, Material.PACKED_ICE, 12);
        spikes(world, ground, 5, 1.8, 4.0);
    }

    private static void meteorDefault(Location ground) {
        if (fall(ground, Color.fromRGB(236, 232, 222))) {
            Vfx.chips(ground, ground.clone().add(0, -1, 0).getBlock().getBlockData(), 6, 1.0);
        }
        World world = ground.getWorld();
        if (!Vfx.active()) column(world, ground, Particle.CLOUD, Particle.CRIT, 12);
        world.playSound(ground, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 0.9f);
    }

    /** Short lightning arcs from the centre out to the rim. */
    private static void arcs(Location at, Color color, int count, double radius) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Location from = at.clone().add(0, 0.4, 0);
        for (int i = 0; i < count; i++) {
            double a = rng.nextDouble(Math.PI * 2);
            Vfx.bolt(from, at.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius), color, 6);
        }
    }

    /**
     * The meteor itself: a comet that falls out of the sky onto {@code ground} and lands when the burst does
     * ({@link de.aetherion.bossengine.skill.t2.T2Mechanics#BURST_TELEGRAPH_TICKS}), over a ground warning.
     */
    private static boolean fall(Location ground, Color color) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int ticks = de.aetherion.bossengine.skill.t2.T2Mechanics.BURST_TELEGRAPH_TICKS;
        Location sky = ground.clone().add(rng.nextDouble(-6.0, 6.0), 18.0 + rng.nextDouble(4.0), rng.nextDouble(-6.0, 6.0));
        if (!Vfx.streak(sky, ground.clone().add(0, 0.3, 0), color, 1.1, ticks)) {
            return false;
        }
        Vfx.telegraph(ground, 3.2, ticks, color);
        return true;
    }

    private static void ring(World world, Location at, double radius, Particle particle, double y) {
        if (ShapeFx.ring(at.clone().add(0, y, 0), particle, radius)) {
            return;
        }
        int points = Math.max(18, (int) (radius * 7));
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2 * i) / points;
            Location rim = at.clone().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            de.aetherion.bossengine.fx.ShapeFx.puff(rim, particle, 1, Math.max(0, 0), null);
        }
    }

    private static void column(World world, Location ground, Particle primary, Particle extra, int height) {
        for (int y = height; y >= 0; y -= 2) {
            Location at = ground.clone().add(0, y, 0);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, primary, 8, Math.max(0.12, 0.12), null);
            de.aetherion.bossengine.fx.ShapeFx.puff(at, extra, 2, Math.max(0.08, 0.08), null);
        }
    }

    private static void spikes(World world, Location at, int count, double radius, double height) {
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2 * i) / count;
            Location base = at.clone().add(Math.cos(angle) * radius, 0.05, Math.sin(angle) * radius);
            for (double y = 0; y < height; y += 0.35) {
                de.aetherion.bossengine.fx.ShapeFx.puff(base.clone().add(0, y, 0), Particle.BLOCK, 3, Math.max(0.04, 0.04), Material.PACKED_ICE.createBlockData());
                de.aetherion.bossengine.fx.ShapeFx.puff(base.clone().add(0, y, 0), Particle.SNOWFLAKE, 1, Math.max(0, 0), null);
            }
        }
    }

}
