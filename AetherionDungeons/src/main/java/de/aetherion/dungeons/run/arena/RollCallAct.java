package de.aetherion.dungeons.run.arena;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.pool.Mark;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BoundingBox;

import java.util.List;

/**
 * The Sentinel's Roll Call: a floor grate swings open, one of the called climbs out of the drain under it, the
 * grate shuts again. Whoever is in the drain when it shuts (the called, or a player who fell in) is set on the
 * grate, so nobody is ever locked under the floor.
 */
final class RollCallAct implements ArenaAct {

    @Override
    public Location act(Arena arena, int index) {
        List<Mark> grates = arena.marks("grate");
        ConfigurationSection numbers = arena.numbers() == null ? null : arena.numbers().getConfigurationSection("roll-call");
        if (index < 0 || index >= grates.size() || numbers == null || arena.summoner == null) {
            return null;
        }
        Location at = arena.at(grates.get(index));
        String kind = numbers.getString("kind", "");
        int tell = Math.max(1, numbers.getInt("tell-ticks", 12));
        int open = Math.max(tell + 4, numbers.getInt("open-ticks", 30));
        arena.act("grate_open", index);
        Vfx.rune(at.clone().add(0, 0.1, 0), Vfx.ASH, 1.4, tell);
        arena.sounds.at(at, "mob-spawn");
        Location pit = at.clone().subtract(0, 2.0, 0);
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> arena.summoner.apply(kind, pit), tell);
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> {
            arena.act("grate_shut", index);
            BoundingBox drain = new BoundingBox(at.getX() - 1.5, at.getY() - 2.2, at.getZ() - 1.5,
                    at.getX() + 1.5, at.getY() - 0.1, at.getZ() + 1.5);
            for (Entity entity : at.getWorld().getNearbyEntities(drain, e -> e instanceof LivingEntity)) {
                Location up = entity.getLocation();
                up.setY(at.getY());
                entity.setFallDistance(0f);
                entity.teleport(up);
            }
        }, open);
        return at;
    }
}
