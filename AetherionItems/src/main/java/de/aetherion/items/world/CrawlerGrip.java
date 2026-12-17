package de.aetherion.items.world;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * A spider in one of our bodies keeps its feet on the ground (Robb 2026-12-17 in the Borderlands: "die 'spinnen' bzw
 * krabben dort, blöcke so hoch klettern können. krabben können das ja nich. das sieht teils sehr ominös aus."). The
 * game lets a spider walk up any wall it touches; the Wall Crawler (and a spider under the mine's or the grave's body)
 * scrambles up one block at most, a step or a ledge, stays on the ground at a wall that is higher and slides back off
 * one it got onto anyway. Nothing else of the spider changes: speed, leap, bite, health, loot, what a quest counts it
 * as.
 *
 * <p>The game decides a spider's climbing inside its own tick, from bumping into a wall, and offers no switch for it;
 * this holds the vertical speed down at the start of every tick instead, only for the crawlers that are at a wall.
 * {@code monsters.wall-climb: true} in the config lets them climb again, {@code monsters.crawler-rise} is how high
 * they get above the ground they last stood on (default {@value #MAX_RISE}).
 */
public final class CrawlerGrip implements Runnable {

    /** How high a crawler gets above the ground it last stood on: a block and a little (a step, a slab on it). */
    static final double MAX_RISE = 1.2;
    /** How fast it slides off a wall it may not climb, blocks a tick: the fall speed the game allows a climber. */
    static final double SLIDE = -0.15;
    /** How far in front of its edge a wall is looked for, blocks. */
    private static final double PROBE = 0.3;
    /** The directions looked into: ahead, and half left and half right of it (a wall met at a slant). */
    private static final double[] PROBE_TURNS = {0.0, Math.toRadians(45.0), Math.toRadians(-45.0)};

    private static volatile boolean enabled = true;
    private static volatile double maxRise = MAX_RISE;
    private static final Map<UUID, Grip> HELD = new HashMap<>();

    /** What one crawler is doing: where its ground is, and whether it is sliding back down. */
    private static final class Grip {
        private final LivingEntity mob;
        private double ground;
        private boolean sliding;

        private Grip(LivingEntity mob) {
            this.mob = mob;
            this.ground = mob.getLocation().getY();
        }
    }

    private CrawlerGrip() {
    }

    /** Once at enable (with the monster bodies). */
    static void register(JavaPlugin plugin) {
        enabled = !plugin.getConfig().getBoolean("monsters.wall-climb", false);
        maxRise = Math.max(0.6, plugin.getConfig().getDouble("monsters.crawler-rise", MAX_RISE));
        plugin.getServer().getScheduler().runTaskTimer(plugin, new CrawlerGrip(), 1L, 1L);
    }

    /** Called when a monster gets its body (spawn and chunk load alike): a spider's is held from now on. */
    static void hold(LivingEntity mob) {
        if (!enabled || mob == null || !climber(mob.getType())) {
            return;
        }
        HELD.putIfAbsent(mob.getUniqueId(), new Grip(mob));
    }

    /** The kinds the game lets walk up walls. */
    static boolean climber(EntityType type) {
        return type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER;
    }

    @Override
    public void run() {
        if (HELD.isEmpty()) {
            return;
        }
        Iterator<Grip> it = HELD.values().iterator();
        while (it.hasNext()) {
            Grip grip = it.next();
            LivingEntity mob = grip.mob;
            if (!mob.isValid() || mob.isDead()) {
                it.remove();
                continue;
            }
            if (!enabled || MonsterLooks.worn(mob) == null) {
                // the body came off (/monsters off): a plain spider climbs as spiders do
                continue;
            }
            double y = mob.getLocation().getY();
            boolean grounded = mob.isOnGround() || mob.isInWater();
            boolean climbing = mob.isClimbing();
            if (grounded) {
                grip.ground = y;
                grip.sliding = false;
            }
            boolean tall = climbing && tallWallAhead(mob, grip.ground);
            Hold hold = decide(grounded, climbing, y - grip.ground, tall, grip.sliding, maxRise);
            if (hold == Hold.SLIDE) {
                grip.sliding = true;
            }
            if (hold != Hold.NONE) {
                Vector velocity = mob.getVelocity();
                double cap = hold == Hold.SLIDE ? SLIDE : 0.0;
                if (velocity.getY() > cap) {
                    mob.setVelocity(velocity.setY(cap));
                }
            }
        }
    }

    /** What the tick does with a crawler's vertical speed. */
    enum Hold {
        /** Nothing: it walks, steps up a block or leaps as it likes. */
        NONE,
        /** Not up: it stays on the ground at a wall too high for it. */
        STAY,
        /** Down: it slides back off a wall it got onto. */
        SLIDE
    }

    /**
     * On the ground it stays down at a wall of two blocks or more; off the ground it may scramble up {@code maxRise}
     * above where it stood, never up a wall that is higher, and once sliding it slides till it is down. Tested.
     */
    static Hold decide(boolean grounded, boolean climbing, double rise, boolean tallWall, boolean sliding,
                       double maxRise) {
        if (grounded) {
            return climbing && tallWall ? Hold.STAY : Hold.NONE;
        }
        if (sliding) {
            return Hold.SLIDE;
        }
        if (climbing && (tallWall || rise > maxRise)) {
            return Hold.SLIDE;
        }
        return Hold.NONE;
    }

    /**
     * A wall two blocks high or more in front of it: something solid a block above the ground it stood on, just past
     * its edge, ahead or at a slant.
     */
    private static boolean tallWallAhead(LivingEntity mob, double ground) {
        Location at = mob.getLocation();
        double yaw = Math.toRadians(at.getYaw());
        double reach = mob.getWidth() / 2.0 + PROBE;
        double probeY = Math.floor(ground + 0.01) + 1.5;
        for (double turn : PROBE_TURNS) {
            double angle = yaw + turn;
            // the game's yaw: 0 looks to +z, 90 to -x
            double dx = -Math.sin(angle) * reach;
            double dz = Math.cos(angle) * reach;
            Block block = at.getWorld().getBlockAt(
                    (int) Math.floor(at.getX() + dx), (int) Math.floor(probeY), (int) Math.floor(at.getZ() + dz));
            if (!block.isPassable()) {
                return true;
            }
        }
        return false;
    }
}
