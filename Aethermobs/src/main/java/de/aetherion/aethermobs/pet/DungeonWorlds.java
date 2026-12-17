package de.aetherion.aethermobs.pet;

import org.bukkit.World;

import java.util.Locale;

public final class DungeonWorlds {

    private DungeonWorlds() {
    }

    public static boolean isDungeon(World world) {
        if (world == null) {
            return false;
        }
        String name = world.getName().toLowerCase(Locale.ROOT);
        return name.startsWith("aedun_") || name.startsWith("ae_dun");
    }

    public static boolean isGuildIsland(World world) {
        if (world == null) {
            return false;
        }
        String name = world.getName().toLowerCase(Locale.ROOT);
        return name.equals("aether_guilds")
                || name.startsWith("aether_guild")
                || name.equals("aether_islands")
                || name.startsWith("aether_island");
    }

    /** Dev sandbox — no wild pets. */
    public static boolean isTestArena(World world) {
        if (world == null) {
            return false;
        }
        String name = world.getName().toLowerCase(Locale.ROOT);
        return name.equals("aether_test") || name.startsWith("aether_test_");
    }

    /** The Isle Dock on the island backend: the small isle where an island is chosen. Nothing wild wanders there. */
    public static boolean isIsleDock(World world) {
        return world != null && world.getName().equalsIgnoreCase("isles_lobby");
    }

    /** Worlds another plugin keeps for itself (the tutorial isle): no random wild pets, its own scripted ones stay. */
    private static final java.util.Set<String> QUIET = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void quiet(String worldName) {
        if (worldName != null && !worldName.isBlank()) {
            QUIET.add(worldName.toLowerCase(Locale.ROOT));
        }
    }

    public static boolean isQuiet(World world) {
        return world != null && QUIET.contains(world.getName().toLowerCase(Locale.ROOT));
    }

    public static boolean blocksWildPets(World world) {
        return isGuildIsland(world) || isIsleDock(world) || isTestArena(world) || isDungeonHub(world) || isQuiet(world);
    }

    /** mmo-d overworld (and a floor server's antechamber) — dungeon entry only, no companion / wild pets. */
    public static boolean isDungeonHub(World world) {
        if (world == null || isDungeon(world)) {
            return false;
        }
        try {
            org.bukkit.plugin.Plugin dungeons = org.bukkit.Bukkit.getPluginManager().getPlugin("AetherionDungeons");
            if (dungeons == null || !dungeons.isEnabled()) {
                return false;
            }
            String role = dungeons.getConfig().getString("role", "hub");
            // the Undercroft's server, and since 2026-12-17 the floors' own servers
            if (!"dungeon".equalsIgnoreCase(role) && !"floor".equalsIgnoreCase(role)) {
                return false;
            }
            String hub = dungeons.getConfig().getString("return-portal.world", "world");
            return world.getName().equalsIgnoreCase(hub);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
