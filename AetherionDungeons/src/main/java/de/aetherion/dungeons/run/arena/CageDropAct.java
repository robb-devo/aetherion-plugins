package de.aetherion.dungeons.run.arena;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ItemDisplay;

/** A hanging cage falls to the floor under it and stays there as cover. */
final class CageDropAct implements ArenaAct {

    @Override
    public Location act(Arena arena, int index) {
        if (index < 0 || index >= arena.cages.size()) {
            return null;
        }
        if (arena.cageRest.containsKey(index)) {
            return arena.cageRest.get(index).clone();
        }
        ItemDisplay cage = arena.cages.get(index);
        ConfigurationSection numbers = arena.numbers() == null ? null : arena.numbers().getConfigurationSection("cage");
        if (cage == null || !cage.isValid() || numbers == null) {
            return null;
        }
        Location from = cage.getLocation();
        Block block = from.getBlock();
        int lowest = arena.built.floorY - 2;
        while (block.getY() > lowest && !block.getType().isSolid()) {
            block = block.getRelative(0, -1, 0);
        }
        Location rest = new Location(from.getWorld(), from.getX(), block.getY() + 1 + numbers.getDouble("rest"),
                from.getZ(), from.getYaw(), 0f);
        arena.cageRest.put(index, rest);
        int ticks = Math.max(2, numbers.getInt("fall-ticks"));
        cage.setTeleportDuration(Math.min(59, ticks));
        cage.teleport(rest);
        int floorTop = block.getY() + 1;
        int height = Math.max(1, (int) Math.round(numbers.getDouble("height")));
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> {
            if (!cage.isValid()) {
                return;
            }
            arena.sounds.at(rest, "cage-fall");
            for (int y = floorTop; y < floorTop + height; y++) {
                Block cell = rest.getWorld().getBlockAt(rest.getBlockX(), y, rest.getBlockZ());
                if (cell.getType().isAir()) {
                    cell.setType(Material.BARRIER, false);
                }
            }
        }, ticks);
        return rest.clone();
    }
}
