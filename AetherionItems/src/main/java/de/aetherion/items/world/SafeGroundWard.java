package de.aetherion.items.world;

import com.destroystokyo.paper.event.entity.EntityPathfindEvent;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Mob;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The NPCs' safe ground in the Borderlands (Vex's yard, Cinder's camp, the Rite Warden's ring) hurts the monsters
 * (Robb 2026-12-17: "sie sollen nicht einfach despawnen ... sie sollen einfach nicht in so ne area laufen ... bzw
 * sogar raus aus der area. tut denen quasi weh"). Nothing is removed or teleported any more:
 *
 * <ul>
 *   <li>a monster never sets out for a spot on safe ground ({@link EntityPathfindEvent} cancelled), so its strolls
 *       and chases end at the edge;</li>
 *   <li>a monster that stands on it anyway (pushed in, spawned before the ring moved) flinches as if burnt, lets go
 *       of its prey and walks straight out, a little faster than it walks; when it cannot find a way it is nudged
 *       outward.</li>
 * </ul>
 *
 * Only monsters near players are looked at ({@link MobZoneService}'s half-second leash). Boss arenas are not safe
 * ground: their clearing stays as it was.
 */
public final class SafeGroundWard implements Listener {

    /** How far beyond the ring's edge a monster walks before it calms down. */
    static final double WALK_OUT = 5.0;
    /** Its pace while it gets out (its own walk is 1.0). */
    static final double PACE = 1.3;
    /** A flinch at most this often per monster (ms). */
    private static final long FLINCH_MS = 1400L;
    /** After this long on safe ground without getting out (ms), it is nudged each look. */
    private static final long STUCK_MS = 6000L;

    private static final Map<UUID, Long> since = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> flinched = new ConcurrentHashMap<>();

    /** The safe ring a surface spot lies in as {x, z, radius}, or null (no ring, the Crypt, a boss arena). */
    static double[] ringAt(Location at) {
        if (at == null || at.getWorld() == null || at.getY() <= WildlifeLooks.CRYPT_CEILING_Y) {
            return null;
        }
        World world = at.getWorld();
        double[] vex = WildlifeLooks.vexSpot(world);
        if (vex != null && sq(at.getX() - vex[0]) + sq(at.getZ() - vex[1])
                <= BorderlandsGround.YARD_RADIUS * BorderlandsGround.YARD_RADIUS) {
            return new double[]{vex[0], vex[1], BorderlandsGround.YARD_RADIUS};
        }
        if (BorderlandsGround.inCinderCamp(at)) {
            return new double[]{BorderlandsGround.CAMP_X, BorderlandsGround.CAMP_Z, BorderlandsGround.CAMP_RADIUS};
        }
        return BorderlandsRiteService.riteRing(at);
    }

    /** The point a monster at {@code at} walks to: straight out from the ring's middle, {@link #WALK_OUT} past it. */
    static double[] wayOut(double[] ring, double x, double z) {
        double dx = x - ring[0];
        double dz = z - ring[1];
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 0.2) {
            dx = 1.0;
            dz = 0.0;
            d = 1.0;
        }
        double r = ring[2] + WALK_OUT;
        return new double[]{ring[0] + dx / d * r, ring[1] + dz / d * r};
    }

    /** No Borderlands monster sets out for safe ground: chases and strolls stop at its edge. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPathfind(EntityPathfindEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !BorderlandsGround.zoneMonster(mob)) {
            return;
        }
        Location to = event.getLoc();
        if (ringAt(to) != null && ringAt(mob.getLocation()) == null) {
            event.setCancelled(true);
        }
    }

    /**
     * A monster on safe ground: it flinches, drops its prey and walks out. Returns false when it does not stand on
     * safe ground (the caller's other rules apply).
     */
    static boolean walkOut(Mob mob) {
        if (mob == null || !mob.isValid()) {
            return false;
        }
        Location at = mob.getLocation();
        double[] ring = ringAt(at);
        if (ring == null || BorderlandsRiteService.inBossBubble(at)) {
            since.remove(mob.getUniqueId());
            return false;
        }
        long now = System.currentTimeMillis();
        UUID id = mob.getUniqueId();
        long first = since.computeIfAbsent(id, k -> now);
        mob.setTarget(null);
        double[] out = wayOut(ring, at.getX(), at.getZ());
        World world = at.getWorld();
        // out into the land, never over the wall (Vex's yard lies at the gate)
        for (int k = 1; k <= 6 && !BorderlandsGround.inside(new Location(world, out[0], at.getY(), out[1])); k++) {
            double turn = Math.toRadians(30.0 * ((k + 1) / 2) * (k % 2 == 0 ? -1 : 1));
            double dx = at.getX() - ring[0];
            double dz = at.getZ() - ring[1];
            double rx = dx * Math.cos(turn) - dz * Math.sin(turn);
            double rz = dx * Math.sin(turn) + dz * Math.cos(turn);
            out = wayOut(ring, ring[0] + rx, ring[1] + rz);
        }
        int top = world.getHighestBlockYAt((int) Math.floor(out[0]), (int) Math.floor(out[1]));
        Location dest = new Location(world, out[0], top + 1.0, out[1]);
        boolean going = false;
        try {
            going = mob.getPathfinder().moveTo(dest, PACE);
        } catch (RuntimeException ignored) {
            // no pathfinder: the nudge below does it
        }
        Long last = flinched.get(id);
        if (last == null || now - last >= FLINCH_MS) {
            flinched.put(id, now);
            float yaw = (float) Math.toDegrees(Math.atan2(ring[1] - at.getZ(), ring[0] - at.getX()));
            mob.playHurtAnimation(yaw);
            Sound hurt = mob.getHurtSound();
            if (hurt != null) {
                world.playSound(at, hurt, SoundCategory.HOSTILE, 0.5f, 0.75f);
            }
        }
        if (!going || now - first > STUCK_MS) {
            Vector push = new Vector(out[0] - at.getX(), 0.0, out[1] - at.getZ());
            if (push.lengthSquared() > 1.0e-4) {
                push.normalize().multiply(0.32).setY(mob.isOnGround() ? 0.18 : 0.0);
                mob.setVelocity(push);
            }
        }
        return true;
    }

    /** Forget a monster that left safe ground or the world. */
    static void forget(UUID id) {
        since.remove(id);
        flinched.remove(id);
    }

    /** Called now and then: drop the marks of monsters that are gone. */
    static void sweep(java.util.function.Predicate<UUID> alive) {
        since.keySet().removeIf(id -> !alive.test(id));
        flinched.keySet().removeIf(id -> !alive.test(id));
    }

    private static double sq(double v) {
        return v * v;
    }
}
