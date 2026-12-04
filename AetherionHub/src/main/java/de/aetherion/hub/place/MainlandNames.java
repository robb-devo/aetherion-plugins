package de.aetherion.hub.place;

import de.aetherion.hub.AetherionHub;

import org.bukkit.Location;

import java.util.List;

/**
 * Names for Origin's mainland on the place plate top right (2026-12-04 zone check: mmo-r had one Area Tool disk, the
 * Colosseum, so everything else read "Wilderness"). Circles round where each place's NPCs and its spawn stand, read
 * from mmo-r's npcs.yml and the hub spawns that evening. They only fill the gaps: owner names (the isles) and every
 * Area Tool disk come first, so redrawing a place in-game with the Area Tool overrides it. Only in the world the
 * island pads run in, and only while the island pads are on (the mainland server).
 */
public final class MainlandNames {

    /** {@code minY} keeps a place to a height band (the summit); {@code -1000} = any height. */
    private record Place(String name, double x, double z, double radius, double minY) {
        double reach(Location at) {
            double dx = at.getX() - x;
            double dz = at.getZ() - z;
            double d = dx * dx + dz * dz;
            return d <= radius * radius && at.getY() >= minY ? d / (radius * radius) : -1.0d;
        }
    }

    private static final double ANY = -1000.0d;

    /** Most specific first only where they overlap: the nearest centre, relative to its radius, wins. */
    private static final List<Place> PLACES = List.of(
            new Place("Skyreach Summit", -5.5, -268.5, 40, 150),
            new Place("Capital", 8, 18, 112, ANY),
            new Place("Shabby Mine", 28, 178, 40, ANY),
            new Place("Borderlands", 172, 92, 80, ANY),
            new Place("Farm", -233, 168, 62, ANY),
            new Place("Harbour", 255, -400, 100, ANY),
            new Place("Timber Yard", 352, -327, 38, ANY),
            new Place("Ore Ridge", 105, -325, 60, ANY),
            new Place("Ore Ridge", -5, -466, 60, ANY),
            new Place("Whisperwood Shrine", -284.5, -497.5, 45, ANY));

    private MainlandNames() {
    }

    public static void register(AetherionHub plugin) {
        if (plugin == null || !plugin.getConfig().getBoolean("island-pads.enabled", false)) {
            return;
        }
        String world = plugin.getConfig().getString("island-pads.world", "world");
        java.util.function.Function<Location, String> namer = at -> at.getWorld().getName().equals(world) ? nameAt(at) : null;
        if (hand(namer)) {
            plugin.getLogger().info("Mainland place names on: " + PLACES.size() + " places in " + world + ".");
        } else {
            plugin.getLogger().info("Items has no fallback place names (yet): the plate keeps the Area Tool names.");
        }
    }

    public static void unregister() {
        hand(null);
    }

    /** Items is a soft dependency of the Hub: reached by name, so the Hub builds and runs without it. */
    private static boolean hand(java.util.function.Function<Location, String> namer) {
        try {
            Class.forName("de.aetherion.items.world.AreaService")
                    .getMethod("fallbackNamer", java.util.function.Function.class).invoke(null, namer);
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            return false;
        }
    }

    static String nameAt(Location at) {
        String best = null;
        double bestReach = Double.MAX_VALUE;
        for (Place place : PLACES) {
            double reach = place.reach(at);
            if (reach >= 0.0d && reach < bestReach) {
                bestReach = reach;
                best = place.name();
            }
        }
        return best;
    }
}
