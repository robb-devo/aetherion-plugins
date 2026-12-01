package de.aetherion.guilds.island;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.PetAccess;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;

/**
 * On the island server a Catch Sphere that catches nothing rolls back to its thrower, as on the tutorial isle
 * (2026-12-01, after a tester threw his spheres away on his island: no wild pets live on the islands or the Isle
 * Dock, so a throw there could only ever lose the sphere). AetherMobs does the rolling back for every world it is
 * told about ({@code PetAccess.returnMisses}); this asks for each world of the island server, once, as soon as
 * AetherMobs is up. Only where Core runs the islands host (mmo-i), never on a server with wild pets.
 */
public final class SphereMercy {

    private final JavaPlugin plugin;
    private final Set<String> asked = new HashSet<>();

    public SphereMercy(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Checks every 30 s (cheap: one set lookup per world) so worlds loaded later are covered too. */
    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::sweep, 100L, 600L);
    }

    private void sweep() {
        if (!islandServer()) {
            return;
        }
        PetAccess pets;
        try {
            pets = AetherServices.pets();
        } catch (LinkageError ignored) {
            return;
        }
        if (pets == null) {
            return; // AetherMobs not up (yet)
        }
        for (World world : Bukkit.getWorlds()) {
            if (!asked.add(world.getName())) {
                continue;
            }
            try {
                pets.returnMisses(world.getName());
            } catch (RuntimeException | LinkageError ex) {
                asked.remove(world.getName());
                plugin.getLogger().warning("Could not ask AetherMobs to give back missed spheres in '" + world.getName()
                        + "': " + ex);
            }
        }
    }

    private static boolean islandServer() {
        try {
            Plugin core = Bukkit.getPluginManager().getPlugin("AetherionCore");
            return core instanceof de.aetherion.core.AetherionCore aetherion && aetherion.islandsHost() != null;
        } catch (LinkageError | RuntimeException ignored) {
            return false;
        }
    }
}
