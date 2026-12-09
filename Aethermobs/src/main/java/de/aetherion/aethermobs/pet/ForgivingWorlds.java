package de.aetherion.aethermobs.pet;

import org.bukkit.World;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Worlds that asked for missed Catch Spheres to come back ({@code PetAccess.returnMisses}: the tutorial isle, the
 * private islands). Since 2026-12-02 that is the rule everywhere (Robb: a sphere that hits no pet goes back onto the
 * stack it was thrown from, a sphere that hits a pet is spent, caught or not), done by
 * {@link BetaSphereManager#returnToStack}. The list stays so older callers keep working.
 */
public final class ForgivingWorlds {

    private static final Set<String> WORLDS = ConcurrentHashMap.newKeySet();

    private ForgivingWorlds() {
    }

    public static void add(String worldName) {
        if (worldName != null && !worldName.isBlank()) {
            WORLDS.add(worldName);
        }
    }

    public static boolean forgives(World world) {
        return world != null && WORLDS.contains(world.getName());
    }
}
