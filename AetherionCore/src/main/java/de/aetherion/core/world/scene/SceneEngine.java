package de.aetherion.core.world.scene;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.SceneAccess;
import de.aetherion.core.api.Vfx;
import de.aetherion.core.world.WorldDecor;
import de.aetherion.core.world.scene.SceneBook.Blocks;
import de.aetherion.core.world.scene.SceneBook.Effect;
import de.aetherion.core.world.scene.SceneBook.Lamp;
import de.aetherion.core.world.scene.SceneBook.Part;
import de.aetherion.core.world.scene.SceneBook.Pose3;
import de.aetherion.core.world.scene.SceneBook.Rig;
import de.aetherion.core.world.scene.SceneBook.Scene;
import de.aetherion.core.world.scene.SceneBook.Seat;
import de.aetherion.core.world.scene.SceneClock.Pose;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The island's moving half (round islelife, 2026-12-17; PLAN.md sections 4 and 6): reads a world's
 * {@code scenes.json} ({@link SceneBook}) the way {@link WorldDecor} reads {@code decor.json} and plays it by the
 * world's clock. A world without the file costs nothing.
 *
 * <p>Robb, 2026-12-17: "die müssen erstens von anfang an absurd sauber, clean und effizient sein. und gern nur, wenn
 * jemand in der nähe ist ... sobald es quasi in render distance wäre".
 *
 * <ul>
 *   <li><b>Rigs</b> (a ship, a boat, the crane's hook, a cart, the lighthouse's beam, stacks of crates): item displays,
 *   spawned only while a player is within the scene's range of the rig (default 144 blocks, the display tracking
 *   range is 128) and its chunk is loaded; never saved, tagged {@link #TAG} and swept at start. Every part of a rig
 *   stands at the rig's origin and turns with it, its model placed by its own transformation, so a pose is the same
 *   teleport for every part, sent in the same tick, smoothed by the client over the rig's period (2 to 5 ticks).
 *   A rig that stands still sends nothing.</li>
 *   <li><b>Lamps</b> (event 4): every street lamp burns from its hour at dusk to its hour at dawn: its light block and
 *   its model (lit, or the unlit one: {@link WorldDecor.Style}) change in loaded chunks; a chunk that loads gets the
 *   clock's state. Within {@code scenes.lamp-fade.range} of a player a lamp lights and goes out over a few seconds
 *   (round islewalk, {@link LampFade}): its light block steps through the levels, its model from unlit through dim to
 *   lit; farther off it switches at once. On disable every loaded lamp burns again, as the generator left it.</li>
 *   <li><b>Blocks</b> (crop ages, a fire's light): a set of cells with a state per hour, set once per change in loaded
 *   chunks and on chunk load; back to their resting state on disable.</li>
 *   <li><b>Bells, sounds, effects</b>: a block bell rung (it swings), a sound, our own sprites (no vanilla particle)
 *   while watched.</li>
 * </ul>
 *
 * <p>Budgets: at most {@code scenes.max-displays} (150) displays at once, 30 per scene (scenes.py keeps to that),
 * O(parts) work per watched rig per update, the players of a world gathered once per update.
 */
public final class SceneEngine implements Listener, SceneAccess {

    public static final String TAG = "ae_scene";
    public static final int SCENE_MAX = 30;

    /** A lamp of the world and what was done to it. */
    private static final class LampRt {
        final Lamp spec;
        final BlockData lit;
        final BlockData dark;
        /** the light block at each level 0 (the dark state) to {@link #max}; null: the light switches, it cannot fade */
        final BlockData[] levels;
        final int max;
        /** the model half lit, shown in the middle of a fade (0: none, the lamp fades by its light alone) */
        final int dim;
        Boolean applied;
        boolean told;
        long toldAt = -1;
        /** a fade under way: lighting or going out, from the server tick {@code fadeStart}; -1 = none */
        boolean fadeOn;
        long fadeStart = -1;
        /** the light level and the look (LampFade) set last; -1 = not known */
        int level = -1;
        int look = -1;

        LampRt(Lamp spec, BlockData lit, BlockData dark) {
            this.spec = spec;
            this.lit = lit;
            this.dark = dark;
            if (lit.getMaterial() == Material.LIGHT && lit instanceof Levelled full && full.getLevel() > 0) {
                this.max = full.getLevel();
                this.levels = new BlockData[max + 1];
                levels[0] = dark;
                for (int i = 1; i <= max; i++) {
                    Levelled step = (Levelled) lit.clone();
                    step.setLevel(i);
                    levels[i] = step;
                }
            } else {
                this.max = 0;
                this.levels = null;
            }
            this.dim = LampFade.dim(spec.unlit());
        }

        /** The model for a look: the dim twin (when {@code twins}), or else the nearer of unlit and lit. */
        int cmd(int look, int level, boolean twins) {
            return switch (look) {
                case LampFade.LIT -> spec.lit();
                case LampFade.DIM -> twins && dim != 0 ? dim : level * 2 >= max ? spec.lit() : spec.unlit();
                default -> spec.unlit();
            };
        }
    }

    /** A rig and its displays (one per part; null while the part has no look or the rig is not shown). */
    private static final class RigRt {
        final Rig spec;
        final ItemDisplay[] displays;
        final int[] look;
        final int[] frame;
        boolean shown;
        Pose sent;

        RigRt(Rig spec) {
            this.spec = spec;
            this.displays = new ItemDisplay[spec.parts().size()];
            this.look = new int[displays.length];
            this.frame = new int[displays.length];
        }

        int count() {
            int n = 0;
            for (ItemDisplay d : displays) {
                if (d != null) {
                    n++;
                }
            }
            return n;
        }
    }

    private static final class BlocksRt {
        final Blocks spec;
        final BlockData[] states;
        final BlockData rest;
        final Map<Long, List<int[]>> byChunk = new HashMap<>();
        int applied = -1;

        BlocksRt(Blocks spec, BlockData[] states, BlockData rest) {
            this.spec = spec;
            this.states = states;
            this.rest = rest;
            for (int[] c : spec.cells()) {
                byChunk.computeIfAbsent(Chunk.getChunkKey(c[0] >> 4, c[2] >> 4), k -> new ArrayList<>()).add(c);
            }
        }
    }

    private static final class SceneRt {
        final Scene spec;
        final List<RigRt> rigs = new ArrayList<>();
        final List<BlocksRt> blocks = new ArrayList<>();
        int last = -1;
        final int[] effectStep;
        /** a scene-only time warp (/scene show): the cycle tick it was set to and the full time it was set at */
        long warpTick = -1;
        long warpAt;

        SceneRt(Scene spec) {
            this.spec = spec;
            this.effectStep = new int[spec.effects().size()];
            java.util.Arrays.fill(effectStep, -1);
        }

        int tick(long now) {
            if (warpTick >= 0) {
                return (int) Math.floorMod(warpTick + (now - warpAt), (long) spec.cycle());
            }
            return spec.tick(now);
        }
    }

    private static final class WorldRt {
        final SceneBook book;
        final List<LampRt> lamps = new ArrayList<>();
        final Map<Long, List<LampRt>> lampsByChunk = new HashMap<>();
        final Map<Long, LampRt> lampsByLight = new HashMap<>();
        final Map<Long, LampRt> lampsByProp = new HashMap<>();
        /** the lamps fading now: stepped every run, dropped when done */
        final List<LampRt> fading = new ArrayList<>();
        final Map<Long, SceneRt> taken = new HashMap<>();
        final List<SceneRt> scenes = new ArrayList<>();
        /** a lamps-only time warp: the day tick shown and the full time it was set at */
        long lampWarpTick = -1;
        long lampWarpAt;

        WorldRt(SceneBook book) {
            this.book = book;
        }

        long lampTime(long now) {
            if (lampWarpTick < 0) {
                return now;
            }
            return Math.floorDiv(now, (long) SceneClock.DAY) * SceneClock.DAY + lampWarpTick + (now - lampWarpAt);
        }

        SceneRt scene(String id) {
            for (SceneRt s : scenes) {
                if (s.spec.id().equalsIgnoreCase(id)) {
                    return s;
                }
            }
            return null;
        }
    }

    private final Plugin plugin;
    private final WorldDecor decor;
    private final Map<String, WorldRt> worlds = new HashMap<>();
    private final Map<String, ItemStack> items = new HashMap<>();
    private BukkitTask task;
    private boolean live;
    private int period = 3;
    private double range = 144.0;
    private int maxDisplays = 150;
    /** lamp fades (round islewalk): ticks to light, ticks to go out (0: at once), blocks from a player */
    private int fadeIn = 60;
    private int fadeOut = 80;
    private double fadeRange = 96.0;
    /** whether the dim twins (codes 9660..9679) are in the served pack; without them the look goes unlit -> lit */
    private boolean fadeDim = true;
    private final Set<String> off = new HashSet<>();
    private int shownTotal;
    private long runs;
    private boolean budgetWarned;

    public SceneEngine(Plugin plugin, WorldDecor decor) {
        this.plugin = plugin;
        this.decor = decor;
    }

    /**
     * Reads config {@code scenes.*} and every loaded world's scenes.json. Switched off ({@code scenes.enabled:
     * false}) the engine still keeps the lamps and blocks of a world with a scenes.json in their resting state as
     * chunks load (so nothing left dark by an earlier run stays dark); it shows nothing and moves nothing.
     */
    public void start() {
        ConfigurationSection cfg = plugin.getConfig().getConfigurationSection("scenes");
        live = cfg == null || cfg.getBoolean("enabled", true);
        off.clear();
        budgetWarned = false;
        if (cfg != null) {
            range = Math.max(16.0, cfg.getDouble("range", 144.0));
            period = Math.max(2, Math.min(5, cfg.getInt("period", 3)));
            maxDisplays = Math.max(0, cfg.getInt("max-displays", 150));
            for (String id : cfg.getStringList("off")) {
                off.add(id.toLowerCase(Locale.ROOT));
            }
            fadeIn = Math.max(0, Math.min(200, cfg.getInt("lamp-fade.in", 60)));
            fadeOut = Math.max(0, Math.min(200, cfg.getInt("lamp-fade.out", 80)));
            fadeRange = Math.max(0.0, cfg.getDouble("lamp-fade.range", 96.0));
            fadeDim = cfg.getBoolean("lamp-fade.dim", true);
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (World world : Bukkit.getWorlds()) {
            sweep(world);
            load(world);
        }
        if (decor != null) {
            decor.setStyle(live ? this::style : null);
            decor.refresh();                                             // what WorldDecor showed before this
        }
        if (live) {
            AetherServices.registerScenes(this);
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::run, period, period);
        }
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        AetherServices.clearScenes(this);
        HandlerList.unregisterAll(this);
        if (decor != null) {
            decor.setStyle(null);
        }
        for (Map.Entry<String, WorldRt> e : worlds.entrySet()) {
            World world = Bukkit.getWorld(e.getKey());
            WorldRt w = e.getValue();
            for (SceneRt s : w.scenes) {
                for (RigRt r : s.rigs) {
                    despawn(r);
                }
                if (world != null) {
                    for (BlocksRt b : s.blocks) {
                        restBlocks(world, b);
                    }
                }
            }
            if (world != null) {
                for (LampRt l : w.lamps) {
                    if (loaded(world, l.spec.x(), l.spec.z())) {
                        applyLamp(world, l, true);
                    }
                }
            }
        }
        worlds.clear();
        shownTotal = 0;
    }

    /** Reads the scenes.json files again (after a new one was copied in), with the config as it was read. */
    public void reload() {
        stop();
        start();
    }

    /* ------------------------------------------------------------------------------------------------ loading */

    private void load(World world) {
        File file = new File(world.getWorldFolder(), SceneBook.FILE);
        if (!file.isFile()) {
            return;
        }
        SceneBook book;
        try {
            book = SceneBook.parse(Files.readString(file.toPath(), StandardCharsets.UTF_8), range);
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("Scenes: could not read " + file + ": " + e.getMessage());
            return;
        }
        WorldRt w = new WorldRt(book);
        for (Lamp l : book.lamps) {
            BlockData lit = blockData(l.light());
            BlockData dark = blockData(l.dark());
            if (lit == null || dark == null) {
                plugin.getLogger().warning("Scenes: lamp at " + l.x() + " " + l.y() + " " + l.z() + " has a state the"
                        + " server does not know; left alone");
                continue;
            }
            LampRt rt = new LampRt(l, lit, dark);
            w.lamps.add(rt);
            w.lampsByChunk.computeIfAbsent(Chunk.getChunkKey(l.x() >> 4, l.z() >> 4), k -> new ArrayList<>()).add(rt);
            w.lampsByLight.put(cell(l.x(), l.y(), l.z()), rt);
            w.lampsByProp.put(spot(l.px(), l.py(), l.pz()), rt);
        }
        int parts = 0;
        for (Scene s : book.scenes) {
            SceneRt rt = new SceneRt(s);
            for (Rig r : s.rigs()) {
                rt.rigs.add(new RigRt(r));
            }
            for (Blocks b : s.blocks()) {
                BlockData[] states = new BlockData[b.states().size()];
                boolean ok = true;
                for (int i = 0; i < states.length; i++) {
                    states[i] = blockData(b.states().value(i));
                    ok &= states[i] != null;
                }
                BlockData rest = blockData(b.rest());
                if (ok && rest != null) {
                    rt.blocks.add(new BlocksRt(b, states, rest));
                } else {
                    plugin.getLogger().warning("Scenes: a block set of '" + s.id() + "' has a state the server does"
                            + " not know; left alone");
                }
            }
            if (s.displays() > SCENE_MAX) {
                plugin.getLogger().warning("Scenes: '" + s.id() + "' has " + s.displays() + " parts, over the budget of "
                        + SCENE_MAX);
            }
            parts += s.displays();
            for (double[] t : s.takes()) {
                w.taken.put(spot(t[0], t[1], t[2]), rt);
            }
            w.scenes.add(rt);
        }
        worlds.put(world.getName(), w);
        plugin.getLogger().info("Scenes: " + book.scenes.size() + " scenes (" + parts + " parts), " + w.lamps.size()
                + " lamps in '" + world.getName() + "'" + (live ? "" : " (switched off: lamps and blocks rest)"));
        // what is loaded now gets its state at once
        for (Chunk chunk : world.getLoadedChunks()) {
            settle(world, w, chunk.getChunkKey());
        }
    }

    private static BlockData blockData(String state) {
        try {
            return Bukkit.createBlockData(state);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Tagged displays a crash or reload left behind go. */
    private static void sweep(World world) {
        for (Entity e : world.getEntitiesByClass(ItemDisplay.class)) {
            if (e.getScoreboardTags().contains(TAG)) {
                e.remove();
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        load(event.getWorld());
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        WorldRt w = worlds.remove(event.getWorld().getName());
        if (w != null) {
            for (SceneRt s : w.scenes) {
                for (RigRt r : s.rigs) {
                    despawn(r);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        World world = event.getWorld();
        WorldRt w = worlds.get(world.getName());
        if (w == null) {
            return;
        }
        long key = event.getChunk().getChunkKey();
        if (!w.lampsByChunk.containsKey(key) && !anyBlocks(w, key)) {
            return;
        }
        // a tick later: nothing changes blocks inside the load itself
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (world.isChunkLoaded((int) key, (int) (key >> 32)) && worlds.get(world.getName()) == w) {
                settle(world, w, key);
            }
        });
    }

    private static boolean anyBlocks(WorldRt w, long key) {
        for (SceneRt s : w.scenes) {
            for (BlocksRt b : s.blocks) {
                if (b.byChunk.containsKey(key)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The lamps and block cells of one loaded chunk put into the clock's state (resting state when off). */
    private void settle(World world, WorldRt w, long key) {
        long now = world.getFullTime();
        List<LampRt> lamps = w.lampsByChunk.get(key);
        if (lamps != null) {
            for (LampRt l : lamps) {
                if (live && l.fadeStart >= 0) {
                    l.level = -1;                                        // the chunk was away: set it all again
                    l.look = -1;
                    stepFade(world, l, Bukkit.getCurrentTick());
                } else {
                    applyLamp(world, l, !live || lampLit(w, l, now));
                }
            }
        }
        for (SceneRt s : w.scenes) {
            boolean rest = !live || off.contains(s.spec.id().toLowerCase(Locale.ROOT));
            int tick = s.tick(now);
            for (BlocksRt b : s.blocks) {
                List<int[]> cells = b.byChunk.get(key);
                if (cells == null) {
                    continue;
                }
                BlockData want = rest ? b.rest : b.states[b.spec.states().index(tick)];
                for (int[] c : cells) {
                    setBlock(world, c[0], c[1], c[2], want, b);
                }
            }
        }
    }

    /* ------------------------------------------------------------------------------------------------ the run */

    private void run() {
        runs++;
        boolean slow = runs % Math.max(1, 20 / period) == 0;           // about once a second: lamps and blocks
        for (Map.Entry<String, WorldRt> e : worlds.entrySet()) {
            World world = Bukkit.getWorld(e.getKey());
            if (world == null) {
                continue;
            }
            WorldRt w = e.getValue();
            long now = world.getFullTime();
            List<Player> players = world.getPlayers();
            double[] eyes = new double[players.size() * 3];
            for (int i = 0; i < players.size(); i++) {
                Location p = players.get(i).getLocation();
                eyes[i * 3] = p.getX();
                eyes[i * 3 + 1] = p.getY();
                eyes[i * 3 + 2] = p.getZ();
            }
            for (SceneRt s : w.scenes) {
                boolean on = !off.contains(s.spec.id().toLowerCase(Locale.ROOT));
                int tick = s.tick(now);
                for (RigRt r : s.rigs) {
                    rig(world, s, r, tick, on ? eyes : null);
                }
                if (on) {
                    if (s.last >= 0) {
                        int jump = Math.floorMod(tick - s.last, s.spec.cycle());
                        if (jump > 0 && jump <= 4 * period + 20) {               // no replay of a time jump
                            ring(world, s, s.last, tick, eyes);
                        }
                    }
                    effects(world, s, tick, eyes);
                    if (slow) {
                        for (BlocksRt b : s.blocks) {
                            syncBlocks(world, b, b.spec.states().index(tick));
                        }
                    }
                }
                s.last = tick;
            }
            long tick = Bukkit.getCurrentTick();
            if (slow) {
                for (LampRt l : w.lamps) {
                    boolean want = lampLit(w, l, now);
                    if ((l.applied == null || l.applied != want) && loaded(world, l.spec.x(), l.spec.z())) {
                        switchLamp(world, w, l, want, tick, eyes);
                    }
                }
            }
            if (!w.fading.isEmpty()) {
                w.fading.removeIf(l -> stepFade(world, l, tick));
            }
        }
    }

    /** One rig: shown while it is out, watched and in a loaded chunk; posed, its looks and frames kept up. */
    private void rig(World world, SceneRt s, RigRt r, int tick, double[] eyes) {
        Rig spec = r.spec;
        boolean out = eyes != null && spec.show().contains(tick);
        Pose pose = out ? pose(spec, tick) : null;
        boolean want = out && near(eyes, pose.x(), pose.y(), pose.z(), s.spec.range())
                && loaded(world, (int) Math.floor(pose.x()), (int) Math.floor(pose.z()));
        if (r.shown) {
            for (ItemDisplay d : r.displays) {
                if (d != null && !d.isValid()) {                        // its chunk went: start over
                    despawn(r);
                    break;
                }
            }
        }
        if (!want) {
            if (r.shown) {
                despawn(r);
            }
            return;
        }
        if (!r.shown) {
            int need = 0;
            for (Part p : spec.parts()) {
                need += p.looks().at(tick) != 0 ? 1 : 0;
            }
            if (shownTotal + need > maxDisplays) {
                if (!budgetWarned) {
                    plugin.getLogger().warning("Scenes: the display budget (" + maxDisplays + ") is full; '"
                            + s.spec.id() + "/" + spec.id() + "' waits");
                    budgetWarned = true;
                }
                return;
            }
            r.shown = true;
            r.sent = pose;
            Location at = location(world, pose);
            for (int i = 0; i < r.displays.length; i++) {
                Part p = spec.parts().get(i);
                r.look[i] = p.looks().index(tick);
                r.frame[i] = frameOf(p, tick);
                int cmd = p.looks().value(r.look[i]);
                if (cmd != 0) {
                    r.displays[i] = spawn(world, at, spec, p, cmd, r.frame[i]);
                }
            }
            return;
        }
        // looks: a part shows another model, comes or goes
        Location at = null;
        for (int i = 0; i < r.displays.length; i++) {
            Part p = spec.parts().get(i);
            int li = p.looks().index(tick);
            if (li != r.look[i]) {
                r.look[i] = li;
                int cmd = p.looks().value(li);
                ItemDisplay d = r.displays[i];
                if (cmd == 0) {
                    if (d != null) {
                        d.remove();
                        r.displays[i] = null;
                        shownTotal--;
                    }
                } else if (d == null) {
                    if (at == null) {
                        at = location(world, r.sent != null ? r.sent : pose);
                    }
                    r.frame[i] = frameOf(p, tick);
                    r.displays[i] = spawn(world, at, spec, p, cmd, r.frame[i]);
                } else {
                    d.setItemStack(item(p.item(), cmd));
                }
            }
        }
        // the pose: every part the same teleport, in the same tick
        if (spec.moves() && !pose.near(r.sent)) {
            Location to = location(world, pose);
            for (ItemDisplay d : r.displays) {
                if (d != null) {
                    d.teleport(to);
                }
            }
            r.sent = pose;
        }
        // frames: a part that works (an oar's stroke) glides to its next frame when the frame begins
        for (int i = 0; i < r.displays.length; i++) {
            Part p = spec.parts().get(i);
            ItemDisplay d = r.displays[i];
            if (d == null || p.frames().isEmpty()) {
                continue;
            }
            int f = frameOf(p, tick);
            if (f != r.frame[i]) {
                r.frame[i] = f;
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(Math.max(1, p.every()));
                d.setTransformation(transformation(f < 0 ? p.pose() : p.frames().get(f)));
            }
        }
    }

    private static int frameOf(Part p, int tick) {
        if (!p.animated() || !p.hours().contains(tick)) {
            return -1;
        }
        return Math.floorMod(tick / p.every(), p.frames().size());
    }

    static Pose pose(Rig spec, int tick) {
        Pose p = spec.track().pose(tick);
        float yaw = p.yaw();
        float pitch = p.pitch();
        if (spec.spin() != 0f) {
            yaw = (float) SceneClock.wrap(yaw + (double) spec.spin() * tick);
        }
        if (spec.rock() != null) {
            pitch += spec.rock().at(tick);
        }
        return new Pose(p.x(), p.y(), p.z(), yaw, pitch);
    }

    private ItemDisplay spawn(World world, Location at, Rig rig, Part p, int cmd, int frame) {
        shownTotal++;
        return world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(item(p.item(), cmd));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBillboard(Display.Billboard.FIXED);
            d.setViewRange(p.view());
            d.setShadowRadius(0f);
            d.setTeleportDuration(rig.every());
            if (p.bright() >= 0) {
                d.setBrightness(new Display.Brightness(p.bright(), p.bright()));
            }
            d.setTransformation(transformation(frame < 0 ? p.pose() : p.frames().get(frame)));
        });
    }

    private void despawn(RigRt r) {
        for (int i = 0; i < r.displays.length; i++) {
            if (r.displays[i] != null) {
                r.displays[i].remove();
                r.displays[i] = null;
                shownTotal--;
            }
        }
        r.shown = false;
        r.sent = null;
        shownTotal = Math.max(0, shownTotal);
    }

    /** A part's transformation; the right rotation undoes the half turn an item display gives its item. */
    static Transformation transformation(Pose3 p) {
        return new Transformation(new Vector3f(p.t()[0], p.t()[1], p.t()[2]),
                new Quaternionf(p.q()[0], p.q()[1], p.q()[2], p.q()[3]).normalize(),
                new Vector3f(p.s()[0], p.s()[1], p.s()[2]), new Quaternionf().rotateY((float) Math.PI));
    }

    private static Location location(World world, Pose p) {
        return new Location(world, p.x(), p.y(), p.z(), p.yaw(), p.pitch());
    }

    private ItemStack item(String material, int cmd) {
        String key = material + "#" + cmd;
        ItemStack cached = items.get(key);
        if (cached == null) {
            Material m = Material.matchMaterial(material.toLowerCase(Locale.ROOT));
            cached = new ItemStack(m == null || !m.isItem() ? Material.TURTLE_SCUTE : m);
            ItemMeta meta = cached.getItemMeta();
            if (meta != null) {
                meta.setCustomModelData(cmd);
                cached.setItemMeta(meta);
            }
            items.put(key, cached);
        }
        return cached.clone();
    }

    private static boolean near(double[] eyes, double x, double y, double z, double range) {
        double r2 = range * range;
        for (int i = 0; i + 2 < eyes.length; i += 3) {
            double dx = eyes[i] - x;
            double dy = eyes[i + 1] - y;
            double dz = eyes[i + 2] - z;
            if (dx * dx + dy * dy + dz * dz <= r2) {
                return true;
            }
        }
        return false;
    }

    private static boolean loaded(World world, int x, int z) {
        return world.isChunkLoaded(x >> 4, z >> 4);
    }

    /* ------------------------------------------------------------------------------------------------ bells, sounds, effects */

    private void ring(World world, SceneRt s, int from, int to, double[] eyes) {
        int size = s.spec.cycle();
        for (SceneBook.Bell b : s.spec.bells()) {
            for (int t : b.times()) {
                if (!SceneClock.passed(t, from, to, size) || !loaded(world, b.x(), b.z())) {
                    continue;
                }
                Block block = world.getBlockAt(b.x(), b.y(), b.z());
                BlockState state = block.getState(false);
                if (state instanceof org.bukkit.block.Bell bell) {
                    bell.ring(BlockFace.NORTH);
                }
                if (b.far() > 2f) {                                       // heard far beyond the bell's own sound
                    world.playSound(new Location(world, b.x() + 0.5, b.y() + 0.5, b.z() + 0.5), Sound.BLOCK_BELL_USE,
                            SoundCategory.BLOCKS, b.far(), 0.9f);
                }
            }
        }
        for (SceneBook.Sound snd : s.spec.sounds()) {
            for (int t : snd.times()) {
                if (SceneClock.passed(t, from, to, size) && near(eyes, snd.x(), snd.y(), snd.z(),
                        Math.max(16.0, 16.0 * snd.volume()) + 16.0)) {
                    world.playSound(new Location(world, snd.x(), snd.y(), snd.z()), snd.key(), SoundCategory.AMBIENT,
                            snd.volume(), snd.pitch());
                }
            }
        }
    }

    private void effects(World world, SceneRt s, int tick, double[] eyes) {
        List<Effect> list = s.spec.effects();
        for (int i = 0; i < list.size(); i++) {
            Effect e = list.get(i);
            if (!e.hours().contains(tick)) {
                s.effectStep[i] = -1;
                continue;
            }
            int step = tick / e.every();
            if (step == s.effectStep[i]) {
                continue;
            }
            s.effectStep[i] = step;
            if (!near(eyes, e.x(), e.y(), e.z(), s.spec.range()) || !loaded(world, (int) Math.floor(e.x()),
                    (int) Math.floor(e.z()))) {
                continue;
            }
            Vfx.Sprite kind;
            try {
                kind = Vfx.Sprite.valueOf(e.sprite().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                kind = Vfx.Sprite.MOTE;
            }
            Vfx.sprites(kind, new Location(world, e.x(), e.y(), e.z()), Color.fromRGB(e.color()), e.count(),
                    e.spread(), e.size(), new Vector(e.dx(), e.dy(), e.dz()), e.ticks());
        }
    }

    /* ------------------------------------------------------------------------------------------------ blocks */

    private void syncBlocks(World world, BlocksRt b, int index) {
        if (index == b.applied) {
            return;
        }
        BlockData want = b.states[index];
        for (Map.Entry<Long, List<int[]>> e : b.byChunk.entrySet()) {
            long key = e.getKey();
            if (!world.isChunkLoaded((int) key, (int) (key >> 32))) {
                continue;                                                // set when it loads
            }
            for (int[] c : e.getValue()) {
                setBlock(world, c[0], c[1], c[2], want, b);
            }
        }
        b.applied = index;
    }

    private void restBlocks(World world, BlocksRt b) {
        for (Map.Entry<Long, List<int[]>> e : b.byChunk.entrySet()) {
            long key = e.getKey();
            if (world.isChunkLoaded((int) key, (int) (key >> 32))) {
                for (int[] c : e.getValue()) {
                    setBlock(world, c[0], c[1], c[2], b.rest, b);
                }
            }
        }
    }

    /** Sets a cell of a block set, but only over a state of the set's own (nothing else is ever replaced). */
    private static void setBlock(World world, int x, int y, int z, BlockData want, BlocksRt b) {
        Block block = world.getBlockAt(x, y, z);
        BlockData now = block.getBlockData();
        if (now.equals(want)) {
            return;
        }
        boolean ours = now.getMaterial() == b.rest.getMaterial() || now.getMaterial().isAir();
        for (BlockData s : b.states) {
            ours |= now.getMaterial() == s.getMaterial();
        }
        if (ours) {
            block.setBlockData(want, false);
        }
    }

    /* ------------------------------------------------------------------------------------------------ lamps */

    private boolean lampLit(WorldRt w, LampRt l, long now) {
        long t = w.lampTime(now);
        return LampHours.lit(t, l.spec.on(), l.spec.off(), l.told, l.toldAt);
    }

    /** The lamp's light block and its model, as {@code lit} says, at once (only over its own states); no fade. */
    private void applyLamp(World world, LampRt l, boolean lit) {
        l.fadeStart = -1;
        setLight(world, l, lit ? l.lit : l.dark);
        if (decor != null && l.spec.unlit() != 0) {
            decor.restyle(world, l.spec.px(), l.spec.py(), l.spec.pz(), lit ? l.spec.lit() : l.spec.unlit());
        }
        l.applied = lit;
        l.level = lit ? l.max : 0;
        l.look = lit ? LampFade.LIT : LampFade.UNLIT;
    }

    /** Sets the lamp's light block, but only over a state of its own (its light at any level, air, water). */
    private static void setLight(World world, LampRt l, BlockData want) {
        Block block = world.getBlockAt(l.spec.x(), l.spec.y(), l.spec.z());
        BlockData now = block.getBlockData();
        if (!now.equals(want)) {
            Material m = now.getMaterial();
            if (m == l.lit.getMaterial() || m == l.dark.getMaterial() || m.isAir() || m == Material.WATER) {
                block.setBlockData(want, false);
            }
        }
    }

    /**
     * A lamp lights or goes out: over a few seconds while a player is within the fade range (from the glow it has
     * now, so a fade turned round goes on from where it is), at once otherwise: a lamp nobody sees costs one block
     * change, not fifteen. {@code tick} is the server tick, {@code eyes} the world's players (x y z each).
     */
    private void switchLamp(World world, WorldRt w, LampRt l, boolean on, long tick, double[] eyes) {
        int ticks = on ? fadeIn : fadeOut;
        if (ticks <= 0 || l.levels == null || l.level < 0
                || !near(eyes, l.spec.x() + 0.5, l.spec.y() + 0.5, l.spec.z() + 0.5, fadeRange)) {
            w.fading.remove(l);
            applyLamp(world, l, on);
            return;
        }
        double glow = l.fadeStart >= 0 ? LampFade.glow(l.fadeOn, l.fadeStart, l.fadeOn ? fadeIn : fadeOut, tick)
                : LampFade.glowOf(l.level, l.max);
        l.fadeOn = on;
        l.fadeStart = LampFade.startFor(on, glow, ticks, tick);
        l.applied = on;
        if (!w.fading.contains(l)) {
            w.fading.add(l);
        }
        stepFade(world, l, tick);
    }

    /**
     * One step of a lamp's fade: its light block's level and its look as the glow says now, each sent only when it
     * changes (at most fifteen light steps and two models a fade). True when the fade is over: then the lamp stands
     * in its end state, or, when its chunk has gone, it is left to the chunk's next load.
     */
    private boolean stepFade(World world, LampRt l, long tick) {
        if (l.fadeStart < 0) {
            return true;
        }
        if (!loaded(world, l.spec.x(), l.spec.z())) {
            l.fadeStart = -1;
            l.level = -1;
            l.look = -1;
            return true;
        }
        int ticks = l.fadeOn ? fadeIn : fadeOut;
        if (LampFade.progress(l.fadeStart, ticks, tick) >= 1.0) {
            applyLamp(world, l, l.fadeOn);
            return true;
        }
        int level = LampFade.level(LampFade.glow(l.fadeOn, l.fadeStart, ticks, tick), l.max);
        if (level != l.level) {
            setLight(world, l, l.levels[level]);
            l.level = level;
        }
        int look = LampFade.look(level, l.max);
        if (look != l.look) {
            if (decor != null && l.spec.unlit() != 0) {
                decor.restyle(world, l.spec.px(), l.spec.py(), l.spec.pz(), l.cmd(look, level, fadeDim));
            }
            l.look = look;
        }
        return false;
    }

    /**
     * WorldDecor's style: a street lamp shows its unlit model while it does not burn; a prop whose place a running
     * scene has taken is not shown (-1).
     */
    private int style(World world, double x, double y, double z, int cmd) {
        WorldRt w = worlds.get(world.getName());
        if (w == null || !live) {
            return cmd;
        }
        long at = spot(x, y, z);
        SceneRt taker = w.taken.get(at);
        if (taker != null && !off.contains(taker.spec.id().toLowerCase(Locale.ROOT))) {
            return -1;
        }
        LampRt l = w.lampsByProp.get(at);
        if (l == null || l.spec.unlit() == 0 || cmd != l.spec.lit()) {
            return cmd;
        }
        if (l.fadeStart >= 0 && l.look >= 0) {
            return l.cmd(l.look, l.level, fadeDim);                      // shown again in the middle of a fade
        }
        return lampLit(w, l, world.getFullTime()) ? l.spec.lit() : l.spec.unlit();
    }

    private static long cell(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    private static long spot(double x, double y, double z) {
        return cell((int) Math.round(x * 4.0), (int) Math.round(y * 4.0) & 0xFFF, (int) Math.round(z * 4.0));
    }

    /* ------------------------------------------------------------------------------------------------ SceneAccess */

    @Override
    public Location seat(World world, String scene, int seat) {
        WorldRt w = world == null ? null : worlds.get(world.getName());
        SceneRt s = w == null || scene == null ? null : w.scene(scene);
        if (s == null || seat < 0 || off.contains(s.spec.id().toLowerCase(Locale.ROOT))) {
            return null;
        }
        int tick = s.tick(world.getFullTime());
        int n = seat;
        for (RigRt r : s.rigs) {
            List<Seat> seats = r.spec.seats();
            if (n >= seats.size()) {
                n -= seats.size();
                continue;
            }
            Seat st = seats.get(n);
            if (!r.shown || !st.out().contains(tick)) {
                return null;
            }
            Pose p = pose(r.spec, tick);
            Vector3f off = new Quaternionf().rotationYXZ((float) Math.toRadians(-p.yaw()), (float) Math.toRadians(p.pitch()), 0f)
                    .transform(new Vector3f(st.tx(), st.ty(), st.tz()));
            return new Location(world, p.x() + off.x, p.y() + off.y, p.z() + off.z,
                    (float) SceneClock.wrap(p.yaw() + st.yaw()), 0f);
        }
        return null;
    }

    @Override
    public boolean lamp(World world, int x, int y, int z, boolean lit) {
        WorldRt w = world == null ? null : worlds.get(world.getName());
        LampRt l = w == null ? null : w.lampsByLight.get(cell(x, y, z));
        if (l == null) {
            return false;
        }
        l.told = lit;
        l.toldAt = w.lampTime(world.getFullTime());
        if (live && loaded(world, x, z)) {
            // the lamplighter's lamp fades in (or out) where players stand by
            List<Player> players = world.getPlayers();
            double[] eyes = new double[players.size() * 3];
            for (int i = 0; i < players.size(); i++) {
                Location p = players.get(i).getLocation();
                eyes[i * 3] = p.getX();
                eyes[i * 3 + 1] = p.getY();
                eyes[i * 3 + 2] = p.getZ();
            }
            switchLamp(world, w, l, lit, Bukkit.getCurrentTick(), eyes);
        }
        return true;
    }

    @Override
    public boolean lampLit(World world, int x, int y, int z) {
        WorldRt w = world == null ? null : worlds.get(world.getName());
        LampRt l = w == null ? null : w.lampsByLight.get(cell(x, y, z));
        return l != null && (!live || lampLit(w, l, world.getFullTime()));
    }

    /* ------------------------------------------------------------------------------------------------ staff */

    /** Lines for /scene list. */
    List<String> list(World world) {
        List<String> out = new ArrayList<>();
        WorldRt w = worlds.get(world.getName());
        if (w == null) {
            out.add("No scenes.json in '" + world.getName() + "'.");
            return out;
        }
        long now = world.getFullTime();
        for (SceneRt s : w.scenes) {
            int shown = 0;
            for (RigRt r : s.rigs) {
                shown += r.count();
            }
            int tick = s.tick(now);
            out.add(String.format(Locale.ROOT, "%s (%s): day %d of %d, tick %d, %d/%d displays%s%s", s.spec.id(),
                    s.spec.name(), tick / SceneClock.DAY + 1, s.spec.days(), tick % SceneClock.DAY, shown,
                    s.spec.displays(), off.contains(s.spec.id().toLowerCase(Locale.ROOT)) ? ", off" : "",
                    s.warpTick >= 0 ? ", warped" : ""));
        }
        int lit = 0;
        for (LampRt l : w.lamps) {
            lit += lampLit(w, l, now) ? 1 : 0;
        }
        out.add(String.format(Locale.ROOT, "lamps: %d of %d burn, %d fading%s", lit, w.lamps.size(), w.fading.size(),
                w.lampWarpTick >= 0 ? " (warped to " + w.lampWarpTick + ")" : ""));
        return out;
    }

    /** Lines for /scene budget. */
    List<String> budget(World world) {
        List<String> out = new ArrayList<>();
        out.add(String.format(Locale.ROOT, "displays shown: %d of %d (period %d ticks, range %.0f)", shownTotal,
                maxDisplays, period, range));
        WorldRt w = worlds.get(world.getName());
        if (w != null) {
            for (SceneRt s : w.scenes) {
                int shown = 0;
                int rigs = 0;
                for (RigRt r : s.rigs) {
                    shown += r.count();
                    rigs += r.shown ? 1 : 0;
                }
                int cells = 0;
                for (BlocksRt b : s.blocks) {
                    cells += b.spec.cells().length;
                }
                out.add(String.format(Locale.ROOT, "  %s: %d rigs shown of %d, %d displays (most %d of %d), %d cells",
                        s.spec.id(), rigs, s.rigs.size(), shown, s.spec.displays(), SCENE_MAX, cells));
            }
        }
        return out;
    }

    /** /scene show: a scene (or "lamps") runs from this cycle tick on, for everybody; {@code tick} < 0 ends it. */
    String warp(World world, String id, long tick) {
        WorldRt w = worlds.get(world.getName());
        if (w == null) {
            return "No scenes.json in '" + world.getName() + "'.";
        }
        long now = world.getFullTime();
        if (id.equalsIgnoreCase("lamps")) {
            w.lampWarpTick = tick < 0 ? -1 : Math.floorMod(tick, (long) SceneClock.DAY);
            w.lampWarpAt = now;
            for (LampRt l : w.lamps) {
                l.applied = null;                                        // the next run sets every loaded one
            }
            return tick < 0 ? "Lamps follow the clock again." : "Lamps run from tick " + w.lampWarpTick + ".";
        }
        SceneRt s = w.scene(id);
        if (s == null) {
            return "No scene '" + id + "'.";
        }
        s.warpTick = tick < 0 ? -1 : Math.floorMod(tick, (long) s.spec.cycle());
        s.warpAt = now;
        s.last = -1;
        for (BlocksRt b : s.blocks) {
            b.applied = -1;
        }
        return tick < 0 ? s.spec.id() + " follows the clock again." : s.spec.id() + " runs from tick " + s.warpTick + ".";
    }

    Set<String> ids(World world) {
        Set<String> out = new HashSet<>();
        WorldRt w = worlds.get(world.getName());
        if (w != null) {
            for (SceneRt s : w.scenes) {
                out.add(s.spec.id());
            }
        }
        return out;
    }

    boolean live() {
        return live;
    }
}
