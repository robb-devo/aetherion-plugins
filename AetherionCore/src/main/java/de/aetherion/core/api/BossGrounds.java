package de.aetherion.core.api;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Where a boss is fought: the fixed arenas of the network plus a bubble round every boss that stands right now.
 * Robb 2026-12-11 ("keine wilden tiere und/oder pets hier in der arena spawnen lassen, killt den vibe"): inside these
 * grounds no wild animal appears and stays, no wild pet is placed, and a player's own companion rests until they
 * leave. The code that does the spawning asks {@link #contains(Location)}; it never needs to know which arena it is.
 *
 * <p>Fixed grounds are code defaults (the sites have fixed coordinates): the powder-altar arena on the main world,
 * the four Exile boss circles. BossEngine publishes the live bosses every second ({@link #publishLive}); every one
 * of those carries a bubble of {@link #LIVE_RADIUS} blocks, so the Pathwarden's hall, a rite on any altar and the
 * world bosses are covered without a list of their own.
 */
public final class BossGrounds {

    /** The bubble round a boss that stands right now. */
    public static final double LIVE_RADIUS = 48.0;

    private record Ground(String world, double x, double y, double z, double radius, double halfHeight) {
        boolean has(Location at) {
            World w = at.getWorld();
            if (w == null || !w.getName().equalsIgnoreCase(world)) {
                return false;
            }
            double dx = at.getX() - x;
            double dz = at.getZ() - z;
            return dx * dx + dz * dz <= radius * radius && Math.abs(at.getY() - y) <= halfHeight;
        }
    }

    private static final List<Ground> FIXED = List.of(
            // the Borderlands powder altar on mmo-r: its paved round (radius 11.5) and a wide margin for the fight
            new Ground("world", 237.5, 60.0, 231.5, 30.0, 30.0),
            // the Exile's four circles (ExileRifts.District: centre, radius, floor) with the fight's margin
            new Ground("aetherion_exile", 96.5, 99.0, -111.5, 46.0, 30.0),
            new Ground("aetherion_exile", -23.0, 143.0, 69.0, 32.0, 30.0),
            new Ground("aetherion_exile", -114.0, 157.0, -166.0, 32.0, 30.0),
            new Ground("aetherion_exile", -124.0, 135.0, 44.0, 34.0, 30.0));

    /** Live boss positions, replaced as a whole once a second by BossEngine. */
    private static volatile List<Location> live = List.of();

    private static final List<Ground> extra = new CopyOnWriteArrayList<>();

    private BossGrounds() {
    }

    /** Another fixed ground (a plugin that builds its own arena registers it at start). */
    public static void add(String world, double x, double y, double z, double radius, double halfHeight) {
        if (world != null && !world.isBlank()) {
            extra.add(new Ground(world, x, y, z, radius, halfHeight));
        }
    }

    /** BossEngine: the places where a boss stands right now. */
    public static void publishLive(List<Location> bosses) {
        live = bosses == null ? List.of() : List.copyOf(new ArrayList<>(bosses));
    }

    /** True when {@code at} lies on a fixed arena or inside the bubble of a standing boss. */
    public static boolean contains(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        for (Ground ground : FIXED) {
            if (ground.has(at)) {
                return true;
            }
        }
        for (Ground ground : extra) {
            if (ground.has(at)) {
                return true;
            }
        }
        return nearLiveBoss(at, LIVE_RADIUS);
    }

    /** True when a boss stands within {@code radius} blocks (a flat disc, height band 30). */
    public static boolean nearLiveBoss(Location at, double radius) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        double r2 = radius * radius;
        for (Location boss : live) {
            if (boss.getWorld() != at.getWorld() || Math.abs(boss.getY() - at.getY()) > 30.0) {
                continue;
            }
            double dx = boss.getX() - at.getX();
            double dz = boss.getZ() - at.getZ();
            if (dx * dx + dz * dz <= r2) {
                return true;
            }
        }
        return false;
    }
}
