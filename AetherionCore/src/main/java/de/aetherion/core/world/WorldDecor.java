package de.aetherion.core.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Model props that belong to a world (2026-11-30): lamps, market stalls and the like from the served pack, listed in
 * the world's own {@code decor.json}. A world generator writes that file next to the region files (Morningbell:
 * {@code AetherionTutorial/tools/isle}), so the props travel with the world and every backend can show them.
 *
 * <p>Each prop is an item display of a pack model, spawned while its chunk is loaded and never saved. Light and
 * collision are real blocks the generator put into the world (a light block in the lamp, barriers under a stall
 * counter); nothing here changes a block. A world without the file has no props and costs nothing.
 *
 * <pre>
 * {"props": [{"item": "minecraft:armadillo_scute", "cmd": 8301, "x": 10.5, "y": 65, "z": -3.5,
 *             "yaw": 90, "scale": 1.0, "lift": 0.5}, ...]}
 * </pre>
 * {@code x y z} is where the display stands (the centre of the cell the prop's foot is in), {@code yaw} turns the
 * model's front (south, +z) like a player's yaw, {@code lift} is the model centre's height above that point in
 * blocks (0.5 for a model whose foot is at its y = 0), {@code scale} grows it about its centre.
 */
public final class WorldDecor implements Listener {

    public static final String TAG = "ae_world_decor";
    public static final String FILE = "decor.json";

    private record Prop(ItemStack item, double x, double y, double z, float yaw, float scale, float lift,
                        float viewRange) {
    }

    private final Plugin plugin;
    /** world name -> chunk key -> props standing in that chunk */
    private final Map<String, Map<Long, List<Prop>>> props = new HashMap<>();
    /** world name -> chunk key -> the displays shown there now */
    private final Map<String, Map<Long, List<ItemDisplay>>> shown = new HashMap<>();

    public WorldDecor(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Reads every loaded world's decor file and shows what stands in loaded chunks. */
    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (World world : Bukkit.getWorlds()) {
            sweep(world);
            load(world);
        }
    }

    public void stop() {
        for (Map<Long, List<ItemDisplay>> byChunk : shown.values()) {
            for (List<ItemDisplay> list : byChunk.values()) {
                list.forEach(Entity::remove);
            }
        }
        shown.clear();
        props.clear();
    }

    private void load(World world) {
        File file = new File(world.getWorldFolder(), FILE);
        if (!file.isFile()) {
            return;
        }
        Map<Long, List<Prop>> byChunk = new HashMap<>();
        int count = 0;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file.toPath(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
            JsonArray list = root.has("props") ? root.getAsJsonArray("props") : new JsonArray();
            for (JsonElement el : list) {
                Prop prop = parse(el.getAsJsonObject());
                if (prop == null) {
                    continue;
                }
                long key = Chunk.getChunkKey((int) Math.floor(prop.x) >> 4, (int) Math.floor(prop.z) >> 4);
                byChunk.computeIfAbsent(key, k -> new ArrayList<>()).add(prop);
                count++;
            }
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("WorldDecor: could not read " + file + ": " + e.getMessage());
            return;
        }
        props.put(world.getName(), byChunk);
        for (Chunk chunk : world.getLoadedChunks()) {
            show(world, chunk.getChunkKey());
        }
        plugin.getLogger().info("WorldDecor: " + count + " props in '" + world.getName() + "' (" + FILE + ")");
    }

    private static Prop parse(JsonObject o) {
        String itemName = o.has("item") ? o.get("item").getAsString() : "minecraft:armadillo_scute";
        Material material = Material.matchMaterial(itemName.toLowerCase(Locale.ROOT));
        if (material == null || !material.isItem() || !o.has("cmd")) {
            return null;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(o.get("cmd").getAsInt());
            item.setItemMeta(meta);
        }
        return new Prop(item, num(o, "x", 0), num(o, "y", 64), num(o, "z", 0), (float) num(o, "yaw", 0),
                (float) num(o, "scale", 1), (float) num(o, "lift", 0.5), (float) num(o, "view", 1.5));
    }

    private static double num(JsonObject o, String key, double fallback) {
        return o.has(key) ? o.get(key).getAsDouble() : fallback;
    }

    private void show(World world, long key) {
        Map<Long, List<Prop>> byChunk = props.get(world.getName());
        List<Prop> here = byChunk == null ? null : byChunk.get(key);
        if (here == null) {
            return;
        }
        hide(world, key);
        List<ItemDisplay> out = new ArrayList<>(here.size());
        for (Prop prop : here) {
            Location at = new Location(world, prop.x, prop.y, prop.z);
            Quaternionf face = new Quaternionf().rotateY((float) Math.toRadians(-prop.yaw));
            // item displays draw their item turned half way round: the right rotation turns it back
            Quaternionf flip = new Quaternionf().rotateY((float) Math.PI);
            out.add(world.spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setItemStack(prop.item);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setViewRange(prop.viewRange);
                d.setShadowRadius(0f);
                d.setBillboard(Display.Billboard.FIXED);
                d.setTransformation(new Transformation(new Vector3f(0f, prop.lift, 0f), face,
                        new Vector3f(prop.scale, prop.scale, prop.scale), flip));
            }));
        }
        shown.computeIfAbsent(world.getName(), k -> new HashMap<>()).put(key, out);
    }

    private void hide(World world, long key) {
        Map<Long, List<ItemDisplay>> byChunk = shown.get(world.getName());
        List<ItemDisplay> list = byChunk == null ? null : byChunk.remove(key);
        if (list != null) {
            list.forEach(Entity::remove);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        World world = event.getWorld();
        long key = event.getChunk().getChunkKey();
        if (!props.containsKey(world.getName())) {
            return;
        }
        // one tick later: the chunk's own entities are in, and nothing spawns inside the load itself
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (world.isChunkLoaded((int) key, (int) (key >> 32))) {
                show(world, key);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        if (props.containsKey(event.getWorld().getName())) {
            hide(event.getWorld(), event.getChunk().getChunkKey());
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        load(event.getWorld());
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        String name = event.getWorld().getName();
        Map<Long, List<ItemDisplay>> byChunk = shown.remove(name);
        if (byChunk != null) {
            byChunk.values().forEach(list -> list.forEach(Entity::remove));
        }
        props.remove(name);
    }

    /** The displays are never saved, but a plugin reload can leave some behind: tagged ones go. */
    private static int sweep(World world) {
        int n = 0;
        for (Entity e : world.getEntitiesByClass(ItemDisplay.class)) {
            if (e.getScoreboardTags().contains(TAG)) {
                e.remove();
                n++;
            }
        }
        return n;
    }
}
