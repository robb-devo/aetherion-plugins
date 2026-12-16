package de.aetherion.items.world;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * T2 Colosseum arena on the main island (rebuilt 2026-12-16): an eight-sided ring between the mine road and the Long
 * Watch, its mark in the middle of the sand. The numbers are the generator's ({@code AetherionHub/tools/mainisle},
 * {@code out/config/items-constants.json}).
 */
public final class ColosseumArena {

    public static final String WORLD = "world";
    /** The mark in the ring (feet height on the sand, level for 24 blocks round it). */
    public static final double PAD_X = 89.5;
    public static final double PAD_Y = 83.0;
    public static final double PAD_Z = 196.5;
    /** The boss stands up on the mark itself. */
    public static final double SPAWN_Y = PAD_Y;
    /** Holds the whole building: its wall stands 32.5 out. */
    public static final int RADIUS = 33;
    /** The paving outside the wall, two steps above the sand: where whoever may not enter is set back to. */
    public static final double APRON_Y = 85.0;

    private ColosseumArena() {
    }

    public static Location pad(World world) {
        return new Location(world, PAD_X, PAD_Y, PAD_Z);
    }

    public static Location bossSpawn(World world) {
        return new Location(world, PAD_X, SPAWN_Y, PAD_Z);
    }

    public static boolean contains(Location location) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        if (!WORLD.equalsIgnoreCase(location.getWorld().getName())) {
            return false;
        }
        double dx = location.getX() - PAD_X;
        double dz = location.getZ() - PAD_Z;
        return dx * dx + dz * dz <= (double) RADIUS * RADIUS;
    }

    /** Ensure a Colosseum area marker exists for TAB / discover. */
    public static void ensureArea(JavaPlugin plugin, AreaService areas) {
        if (areas == null) {
            return;
        }
        for (AreaZone zone : areas.zonesOf(AreaType.COLOSSEUM)) {
            // Keep the fixed center — rewrite if someone placed a stray marker.
            if (Math.abs(zone.getX() - PAD_X) < 2.0
                    && Math.abs(zone.getZ() - PAD_Z) < 2.0
                    && zone.getRadius() == RADIUS) {
                return;
            }
            areas.clearType(AreaType.COLOSSEUM);
            break;
        }
        World world = Bukkit.getWorld(WORLD);
        if (world == null) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> ensureArea(plugin, areas), 80L);
            return;
        }
        areas.place(bossSpawn(world), AreaType.COLOSSEUM, null, RADIUS);
        plugin.getLogger().info("Colosseum area ready @ "
                + PAD_X + "," + SPAWN_Y + "," + PAD_Z + " r=" + RADIUS);
    }
}
