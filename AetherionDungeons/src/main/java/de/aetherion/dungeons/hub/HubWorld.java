package de.aetherion.dungeons.hub;

import de.aetherion.core.persist.AtomicYaml;
import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.run.world.BuildJob;
import de.aetherion.dungeons.run.world.RunBuilder;
import de.aetherion.dungeons.run.world.RunWorlds;
import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PoolReader;
import de.aetherion.dungeons.run.pool.RoomClass;
import de.aetherion.dungeons.run.pool.RoomDef;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

/**
 * The Undercroft's world: a void world of its own that keeps what is pasted into it. The template of
 * {@code structures/hub/} is pasted once and again whenever its files change (their hash is kept beside the
 * config); its props are spawned at every start, because displays are never saved.
 */
public final class HubWorld {

    public final World world;
    public final FloorPool pool;
    public final RoomDef room;
    public final int originX;
    public final int floorY;
    public final int originZ;

    private HubWorld(World world, FloorPool pool, RoomDef room, int originX, int floorY, int originZ) {
        this.world = world;
        this.pool = pool;
        this.room = room;
        this.originX = originX;
        this.floorY = floorY;
        this.originZ = originZ;
    }

    /** Opens the world and brings it up to date slice by slice; {@code ready} runs when it stands. */
    public static HubWorld open(JavaPlugin plugin, Tune tune, Runnable ready) {
        PoolReader.Source source = PoolReader.classpath(plugin.getClass().getClassLoader(), "structures/hub");
        FloorPool pool;
        try {
            pool = PoolReader.read(source, true);
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("The Undercroft is not loaded: " + e.getMessage());
            return null;
        }
        List<RoomDef> hubs = pool.of(RoomClass.HUB);
        if (hubs.isEmpty() || hubs.get(0).template() == null) {
            plugin.getLogger().warning("structures/hub/pool.yml names no room of class HUB with a template.");
            return null;
        }
        RoomDef room = hubs.get(0);
        String name = tune.s("hub.world");
        if (name.isBlank() || name.startsWith(RunWorlds.PREFIX)) {
            name = "deep_undercroft";
        }
        World world = RunWorlds.voidWorld(name);
        if (world == null) {
            plugin.getLogger().warning("The Undercroft's world " + name + " could not be opened.");
            return null;
        }
        HubWorld hub = new HubWorld(world, pool, room, tune.i("hub.origin.x"), tune.i("hub.origin.y"),
                tune.i("hub.origin.z"));
        String hash = hash(source, room) + "@" + hub.originX + "," + hub.floorY + "," + hub.originZ;
        File state = new File(plugin.getDataFolder(), "hub-state.yml");
        boolean fresh = !hash.equals(YamlConfiguration.loadConfiguration(state).getString("hash"));
        BuildJob job = new BuildJob();
        job.then(BuildJob.pin(plugin, world, hub.originX, hub.originZ, hub.originX + room.size, hub.originZ + room.size));
        if (fresh) {
            job.then(BuildJob.paste(world, room, 0, hub.originX, hub.floorY, hub.originZ, true));
            job.then(() -> {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.set("hash", hash);
                try {
                    AtomicYaml.save(yaml, state, plugin.getLogger());
                } catch (IOException e) {
                    plugin.getLogger().warning("hub-state.yml not saved: " + e.getMessage());
                }
                plugin.getLogger().info("The Undercroft was pasted (" + room.template().blocks() + " blocks).");
            });
        }
        // a reload finds the displays of the last start still standing: they go before the new ones come
        job.then(() -> world.getEntitiesByClasses(org.bukkit.entity.Display.class, org.bukkit.entity.Interaction.class)
                .forEach(org.bukkit.entity.Entity::remove));
        job.then(RunBuilder.props(world, room, 0, hub.originX, hub.floorY, hub.originZ, null, -1,
                tune.i("run.build.props-per-tick")));
        long budget = Math.max(1L, tune.i("run.build.millis-per-tick")) * 1_000_000L;
        BukkitTask[] task = new BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (job.tick(budget)) {
                task[0].cancel();
                ready.run();
            }
        }, 1L, 1L);
        return hub;
    }

    private static String hash(PoolReader.Source source, RoomDef room) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            for (String name : new String[] {"pool.yml", room.file}) {
                try (InputStream in = source.open(name)) {
                    if (in != null) {
                        digest.update(in.readAllBytes());
                    }
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | java.security.NoSuchAlgorithmException e) {
            return "unknown";
        }
    }

    /** A mark of the hub in the world, or null when the template has none of that name. */
    public Location at(String name) {
        Mark mark = room.mark(name);
        if (mark == null) {
            return null;
        }
        return new Location(world, originX + mark.x(), floorY + mark.y(), originZ + mark.z(), mark.yaw(), 0f);
    }

    /** A box mark in the world: {minX, minY, minZ, maxX, maxY, maxZ}, or null. */
    public int[] box(String name) {
        Mark mark = room.mark(name);
        if (mark == null || !mark.box()) {
            return null;
        }
        int[] box = mark.turnedBox(room.size, 0);
        return new int[] {originX + box[0], floorY + box[1], originZ + box[2], originX + box[3], floorY + box[4],
                originZ + box[5]};
    }
}
