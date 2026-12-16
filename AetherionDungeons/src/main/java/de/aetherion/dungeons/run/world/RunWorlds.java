package de.aetherion.dungeons.run.world;

import de.aetherion.core.world.VoidChunkGenerator;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The worlds runs are played in: one void world per run, named {@code aedun_f<floor>_<hex>} (the prefix is what
 * AetherionItems and BossEngine know a run by), never saved, deleted when the run is over. A marker file tells our
 * own leftovers from anything else that starts with the prefix.
 */
public final class RunWorlds {

    public static final String PREFIX = "aedun_";
    private static final String MARKER = "aetherion_run.marker";

    private RunWorlds() {
    }

    public static boolean isRun(World world) {
        return world != null && world.getName().startsWith(PREFIX);
    }

    public static World create(Plugin plugin, int floor) {
        String name = PREFIX + "f" + floor + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        World world = voidWorld(name);
        if (world == null) {
            plugin.getLogger().warning("Could not create the run world " + name + ".");
            return null;
        }
        world.setAutoSave(false);
        try {
            Files.writeString(new File(world.getWorldFolder(), MARKER).toPath(), "run world of AetherionDungeons\n");
        } catch (IOException e) {
            plugin.getLogger().warning("No marker in " + name + ": " + e.getMessage());
        }
        return world;
    }

    /** A void world with everything vanilla switched off that would add to it by itself. */
    public static World voidWorld(String name) {
        World world = Bukkit.createWorld(new WorldCreator(name).generator(VoidChunkGenerator.forDungeons())
                .environment(World.Environment.NORMAL).generateStructures(false));
        if (world == null) {
            return null;
        }
        world.setDifficulty(Difficulty.NORMAL);
        world.setKeepSpawnInMemory(false);
        world.setTime(18000L);
        world.setStorm(false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.DO_FIRE_TICK, false);
        world.setGameRule(GameRule.MOB_GRIEFING, false);
        world.setGameRule(GameRule.KEEP_INVENTORY, true);
        world.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        world.setGameRule(GameRule.DO_TRADER_SPAWNING, false);
        world.setGameRule(GameRule.DO_PATROL_SPAWNING, false);
        world.setGameRule(GameRule.DO_INSOMNIA, false);
        world.setGameRule(GameRule.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRule.SPAWN_RADIUS, 0);
        return world;
    }

    /** Unloads the world without saving and deletes its folder off the server thread. */
    public static void delete(Plugin plugin, World world) {
        if (world == null) {
            return;
        }
        File folder = world.getWorldFolder();
        world.removePluginChunkTickets(plugin);
        if (!Bukkit.unloadWorld(world, false)) {
            plugin.getLogger().warning("The run world " + world.getName() + " would not unload; it goes at the next start.");
            return;
        }
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> wipe(plugin, folder, 3), 20L);
        } else {
            wipe(plugin, folder, 1);
        }
    }

    private static void wipe(Plugin plugin, File folder, int tries) {
        for (int i = 0; i < tries; i++) {
            if (remove(folder.toPath())) {
                return;
            }
            try {
                Thread.sleep(500L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        plugin.getLogger().warning("Could not delete " + folder.getName() + " now; it goes at the next start.");
    }

    private static boolean remove(Path root) {
        if (!Files.exists(root)) {
            return true;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException e) {
            return false;
        }
        return !Files.exists(root);
    }

    /** Run worlds a crash or a restart left behind (only folders that carry our marker). */
    public static int purge(Plugin plugin) {
        File[] folders = Bukkit.getWorldContainer().listFiles(
                file -> file.isDirectory() && file.getName().startsWith(PREFIX) && new File(file, MARKER).isFile());
        int gone = 0;
        if (folders != null) {
            for (File folder : folders) {
                World loaded = Bukkit.getWorld(folder.getName());
                if (loaded != null) {
                    loaded.getPlayers().forEach(p -> p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation()));
                    if (!Bukkit.unloadWorld(loaded, false)) {
                        continue;
                    }
                }
                if (remove(folder.toPath())) {
                    gone++;
                }
            }
        }
        return gone;
    }
}
