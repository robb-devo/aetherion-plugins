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
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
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
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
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
 *
 * <p>A second list, {@code "ropes"}, hangs lines between two points (a ship's mooring lines): see {@link #rope}.
 *
 * <p>Some props turn (2026-12-12: the mill's sails and the water wheel of Brightwater Steps): the model's cmd is in
 * {@link PropSpin#DEFAULTS} or in config {@code decor.spin}, and the display turns about the model's front axis in
 * long glides while a player is near. See {@link PropSpin}.
 *
 * <p>Some props change their model by the hour (2026-12-17, round islelife: the street lamps are dark by day): a
 * {@link Style} picks the model a prop shows when it is shown, and {@link #restyle} changes a shown one.
 */
public final class WorldDecor implements Listener {

    public static final String TAG = "ae_world_decor";
    public static final String FILE = "decor.json";

    /**
     * Picks the model a prop shows now: its own cmd, or another of the same item (a lamp's unlit model); below zero
     * the prop is not shown at all (a scene has taken its place: the boat that rows out from its mooring).
     */
    public interface Style {
        int cmd(World world, double x, double y, double z, int cmd);
    }

    /**
     * @param turn  a length of rope: the rotation that lays the model's front axis along it (then {@code yaw},
     *              {@code scale} and {@code lift} are not used), else null
     * @param size  a length of rope: its thickness (x, y) and its length (z)
     */
    private record Prop(ItemStack item, int cmd, double x, double y, double z, float yaw, float scale, float lift,
                        float viewRange, Quaternionf turn, Vector3f size) {
    }

    /** A prop that turns: its display, the fixed part of its pose, its speed and when its next step is due. */
    private static final class Spinner {
        final ItemDisplay display;
        final Vector3f lift;
        final Quaternionf face;
        final Vector3f scale;
        final double degPerSecond;
        final int glide;
        /** the step whose glide was sent last, -1 = none yet (the display holds a pose without a glide) */
        long sent = -1;

        Spinner(ItemDisplay display, Vector3f lift, Quaternionf face, Vector3f scale, double degPerSecond, int glide) {
            this.display = display;
            this.lift = lift;
            this.face = face;
            this.scale = scale;
            this.degPerSecond = degPerSecond;
            this.glide = glide;
        }

        Transformation pose(long step) {
            return new Transformation(new Vector3f(lift), new Quaternionf(face), new Vector3f(scale),
                    PropSpin.right(PropSpin.angle(step), degPerSecond));
        }
    }

    /** The turning props are looked at this often (ticks); a pose is only sent when a step begins. */
    private static final long SPIN_PERIOD = 5L;
    /** Nobody within this many blocks: the prop is left alone, no packets. */
    private static final double SPIN_NEAR = 128.0;
    /** Turning props are big landmarks: seen from about 160 blocks. */
    private static final float SPIN_VIEW = 2.5f;

    /** A rope is laid in lengths of about this many blocks, each a straight piece of its curve. */
    private static final double ROPE_PIECE = 0.8;

    private final Plugin plugin;
    /** world name -> chunk key -> props standing in that chunk */
    private final Map<String, Map<Long, List<Prop>>> props = new HashMap<>();
    /** world name -> chunk key -> the displays shown there now */
    private final Map<String, Map<Long, List<ItemDisplay>>> shown = new HashMap<>();
    /** cmd -> degrees per second, for the props that turn */
    private final Map<Integer, Double> spin = new HashMap<>();
    private final List<Spinner> spinners = new ArrayList<>();
    private BukkitTask spinTask;
    private volatile Style style;

    public WorldDecor(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Reads every loaded world's decor file and shows what stands in loaded chunks. */
    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        spin.clear();
        spin.putAll(PropSpin.DEFAULTS);
        ConfigurationSection speeds = plugin.getConfig().getConfigurationSection("decor.spin");
        if (speeds != null) {
            for (String key : speeds.getKeys(false)) {
                try {
                    spin.put(Integer.parseInt(key.trim()), speeds.getDouble(key));
                } catch (NumberFormatException e) {
                    plugin.getLogger().warning("WorldDecor: decor.spin key '" + key + "' is not a cmd number");
                }
            }
        }
        spinTask = Bukkit.getScheduler().runTaskTimer(plugin, this::turn, SPIN_PERIOD, SPIN_PERIOD);
        for (World world : Bukkit.getWorlds()) {
            sweep(world);
            load(world);
        }
    }

    public void stop() {
        if (spinTask != null) {
            spinTask.cancel();
            spinTask = null;
        }
        spinners.clear();
        for (Map<Long, List<ItemDisplay>> byChunk : shown.values()) {
            for (List<ItemDisplay> list : byChunk.values()) {
                list.forEach(Entity::remove);
            }
        }
        shown.clear();
        props.clear();
    }

    /** The style that picks a prop's model when it is shown (null: every prop shows its own). */
    public void setStyle(Style style) {
        this.style = style;
    }

    /** Shows the props of every loaded chunk again (the style changed: the chunks loaded before it get it too). */
    public void refresh() {
        for (Map.Entry<String, Map<Long, List<Prop>>> e : props.entrySet()) {
            World world = Bukkit.getWorld(e.getKey());
            if (world == null) {
                continue;
            }
            for (Chunk chunk : world.getLoadedChunks()) {
                if (e.getValue().containsKey(chunk.getChunkKey())) {
                    show(world, chunk.getChunkKey());
                }
            }
        }
    }

    /**
     * Shows another model on the prop standing at x y z (as decor.json gives it) if it is shown now; the prop keeps
     * its item. False when no such prop is shown (its chunk is not loaded, or there is none).
     */
    public boolean restyle(World world, double x, double y, double z, int cmd) {
        Map<Long, List<Prop>> byChunk = props.get(world.getName());
        Map<Long, List<ItemDisplay>> shownHere = shown.get(world.getName());
        if (byChunk == null || shownHere == null) {
            return false;
        }
        long key = Chunk.getChunkKey((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        List<Prop> here = byChunk.get(key);
        List<ItemDisplay> displays = shownHere.get(key);
        if (here == null || displays == null) {
            return false;
        }
        for (int i = 0; i < here.size() && i < displays.size(); i++) {
            Prop p = here.get(i);
            if (p.turn == null && Math.abs(p.x - x) < 1.0e-3 && Math.abs(p.y - y) < 1.0e-3 && Math.abs(p.z - z) < 1.0e-3) {
                ItemDisplay d = displays.get(i);
                if (d != null && d.isValid()) {
                    d.setItemStack(item(p.item, cmd));
                    return true;
                }
            }
        }
        return false;
    }

    private static ItemStack item(ItemStack base, int cmd) {
        ItemStack item = new ItemStack(base.getType());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            item.setItemMeta(meta);
        }
        return item;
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
            // ropes (2026-12-05): {"ropes": [{"item": ..., "cmd": 8461, "from": [x, y, z], "to": [x, y, z],
            //                                  "sag": 0.35, "thick": 1.0}]}: a line between two points that hangs
            // through by "sag" blocks in the middle, laid as short straight lengths of the rope model
            JsonArray ropes = root.has("ropes") ? root.getAsJsonArray("ropes") : new JsonArray();
            for (JsonElement el : ropes) {
                for (Prop piece : rope(el.getAsJsonObject())) {
                    long key = Chunk.getChunkKey((int) Math.floor(piece.x) >> 4, (int) Math.floor(piece.z) >> 4);
                    byChunk.computeIfAbsent(key, k -> new ArrayList<>()).add(piece);
                    count++;
                }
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
        return new Prop(item, o.get("cmd").getAsInt(), num(o, "x", 0), num(o, "y", 64), num(o, "z", 0), (float) num(o, "yaw", 0),
                (float) num(o, "scale", 1), (float) num(o, "lift", 0.5), (float) num(o, "view", 1.5), null, null);
    }

    /** The lengths of one rope: a parabola from "from" to "to" that hangs through by "sag" in the middle. */
    private static List<Prop> rope(JsonObject o) {
        List<Prop> out = new ArrayList<>();
        Prop base = parse(o);
        if (base == null || !o.has("from") || !o.has("to")) {
            return out;
        }
        JsonArray a = o.getAsJsonArray("from");
        JsonArray b = o.getAsJsonArray("to");
        if (a.size() < 3 || b.size() < 3) {
            return out;
        }
        double ax = a.get(0).getAsDouble(), ay = a.get(1).getAsDouble(), az = a.get(2).getAsDouble();
        double bx = b.get(0).getAsDouble(), by = b.get(1).getAsDouble(), bz = b.get(2).getAsDouble();
        double sag = num(o, "sag", 0.3);
        float thick = (float) num(o, "thick", 1.0);
        double span = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        if (span < 0.05 || span > 64.0) {
            return out;
        }
        int n = Math.max(2, (int) Math.ceil(span / ROPE_PIECE));
        double px = ax, py = ay, pz = az;
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            double qx = ax + (bx - ax) * t;
            double qy = ay + (by - ay) * t - sag * 4.0 * t * (1.0 - t);
            double qz = az + (bz - az) * t;
            double dx = qx - px, dy = qy - py, dz = qz - pz;
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len > 1.0e-4) {
                Quaternionf turn = new Quaternionf().rotationTo(0f, 0f, 1f, (float) (dx / len), (float) (dy / len),
                        (float) (dz / len));
                // a hair longer than the piece, so two lengths never show a gap at a bend
                out.add(new Prop(base.item, base.cmd, (px + qx) / 2.0, (py + qy) / 2.0, (pz + qz) / 2.0, 0f, 1f, 0f,
                        base.viewRange, turn, new Vector3f(thick, thick, (float) (len * 1.04))));
            }
            px = qx;
            py = qy;
            pz = qz;
        }
        return out;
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
        Style look = style;
        for (Prop prop : here) {
            Location at = new Location(world, prop.x, prop.y, prop.z);
            int cmd = look == null || prop.turn != null ? prop.cmd : look.cmd(world, prop.x, prop.y, prop.z, prop.cmd);
            if (cmd < 0) {
                out.add(null);                                            // a scene has its place
                continue;
            }
            ItemStack shownItem = cmd == prop.cmd ? prop.item : item(prop.item, cmd);
            Quaternionf face = new Quaternionf().rotateY((float) Math.toRadians(-prop.yaw));
            // item displays draw their item turned half way round: the right rotation turns it back
            Quaternionf flip = new Quaternionf().rotateY((float) Math.PI);
            // a prop that turns starts in the pose of the step it is in; turn() sends the glides
            Double speed = prop.turn == null ? spin.get(prop.cmd) : null;
            int glide = speed == null ? 0 : PropSpin.glideTicks(speed);
            Spinner spinner = glide <= 0 ? null : new Spinner(null, new Vector3f(0f, prop.lift, 0f), face,
                    new Vector3f(prop.scale, prop.scale, prop.scale), speed, glide);
            Transformation first = spinner == null ? null
                    : spinner.pose(PropSpin.stepAt(Bukkit.getCurrentTick(), glide));
            ItemDisplay display = world.spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setItemStack(shownItem);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setViewRange(first == null ? prop.viewRange : Math.max(prop.viewRange, SPIN_VIEW));
                d.setShadowRadius(0f);
                d.setBillboard(Display.Billboard.FIXED);
                if (first != null) {
                    d.setTransformation(first);
                } else if (prop.turn != null) {
                    d.setTransformation(new Transformation(new Vector3f(), prop.turn, prop.size, new Quaternionf()));
                } else {
                    d.setTransformation(new Transformation(new Vector3f(0f, prop.lift, 0f), face,
                            new Vector3f(prop.scale, prop.scale, prop.scale), flip));
                }
            });
            out.add(display);
            if (spinner != null) {
                spinners.add(new Spinner(display, spinner.lift, spinner.face, spinner.scale, speed, glide));
            }
        }
        shown.computeIfAbsent(world.getName(), k -> new HashMap<>()).put(key, out);
    }

    /**
     * Sends the next step of every turning prop whose step has begun, while a player is near. A pose is never sent
     * twice and never while its glide runs: the 1.21.1 client would replay the glide from its start.
     */
    private void turn() {
        if (spinners.isEmpty()) {
            return;
        }
        long now = Bukkit.getCurrentTick();
        Map<World, List<Location>> players = new HashMap<>();
        for (Iterator<Spinner> it = spinners.iterator(); it.hasNext(); ) {
            Spinner s = it.next();
            if (!s.display.isValid()) {
                it.remove();
                continue;
            }
            long step = PropSpin.stepAt(now, s.glide);
            if (s.sent == step) {
                continue;   // this step's glide is running
            }
            World world = s.display.getWorld();
            List<Location> near = players.computeIfAbsent(world, w -> {
                List<Location> list = new ArrayList<>();
                for (Player p : w.getPlayers()) {
                    list.add(p.getLocation());
                }
                return list;
            });
            Location at = s.display.getLocation();
            boolean seen = false;
            for (Location p : near) {
                if (p.distanceSquared(at) <= SPIN_NEAR * SPIN_NEAR) {
                    seen = true;
                    break;
                }
            }
            if (!seen) {
                continue;
            }
            if (s.sent != step - 1 && s.sent != -1) {
                // steps were skipped while nobody was near: stand in this step's pose first, glide from the next look
                s.sent = -1;
                s.display.setInterpolationDelay(0);
                s.display.setInterpolationDuration(0);
                s.display.setTransformation(s.pose(step));
                continue;
            }
            // from this step's pose to the next one's, over what is left of the step
            long left = (step + 1) * s.glide - now;
            if (s.sent == -1 && left < SPIN_PERIOD) {
                continue;   // the step is nearly over: wait for the next one rather than snap
            }
            s.sent = step;
            s.display.setInterpolationDelay(0);
            s.display.setInterpolationDuration((int) Math.max(1L, left));
            s.display.setTransformation(s.pose(step + 1));
        }
    }

    private void hide(World world, long key) {
        Map<Long, List<ItemDisplay>> byChunk = shown.get(world.getName());
        List<ItemDisplay> list = byChunk == null ? null : byChunk.remove(key);
        if (list != null) {
            for (ItemDisplay d : list) {
                if (d != null) {
                    d.remove();
                }
            }
            spinners.removeIf(s -> list.contains(s.display));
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
            spinners.removeIf(s -> !s.display.isValid() || s.display.getWorld().getName().equals(name));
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
