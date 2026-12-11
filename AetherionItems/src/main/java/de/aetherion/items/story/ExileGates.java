package de.aetherion.items.story;

import de.aetherion.core.exile.ExileDoors;
import de.aetherion.core.exile.ExileGateLook;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Matrix4f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.logging.Level;

/**
 * The Exile's gates are ours (Robb 2026-12-11: "warum sind das vanilla gates? das sieht mega unclean aus. bau doch
 * eigene props die quasi als tor/gate dienen. genau so, bei dem observatorium. auch hollow suns arena"). The map's
 * iron bars, its gold studs and the observatory's copper doors become barrier blocks (what they were is written to
 * {@code exile-gates.yml} before the first one changes), and the modelled gates of the story forge
 * ({@code tools/storyforge/gateforge.py}) stand in their place:
 *
 * <ul>
 *   <li>the Iron Ring before the crater: a black portcullis with the hollow sun on it, lifted into the wall,</li>
 *   <li>the observatory: a brass grille with the night sky in it, lifted on its chains, then the copper doors with
 *       half an orrery each swing in,</li>
 *   <li>the Little Theatre: two tall gilt leaves swing in, Seraphine's mask in the fan above them,</li>
 *   <li>the Root-Ground: the garden gate the roots took over swings in, the Last Seed in the arch on the wall.</li>
 * </ul>
 *
 * <p>Core's {@link ExileDoors} still decides who passes; it asks {@link #open} to show the gate opening, waits until
 * the way stands open and steps the player through. A gate shuts by itself a little later. {@code
 * exile.gates.modelled: false} in the config puts the map's own gates back at the next start.
 *
 * <p>The barriers stand only while this runs: at the server's stop the map's own bars and doors go back in (the world
 * is saved after the plugins are disabled), so the world on disk always holds the map's gates. Older jars after a
 * rollback, a survey or a world patch find them as they were; the next start takes them over again.
 */
public final class ExileGates implements Listener, ExileGateLook {

    public static final String TAG = "ae_exile_gate";
    private static final String WORLD = StorySites.EXILE_WORLD;
    private static final String FILE = "exile-gates.yml";

    private enum Motion { LIFT, SWING, STILL }

    /** One moving (or standing) piece: its prop, its hinge, its front as a player's yaw, how far it moves. */
    private record Leaf(String key, double x, double y, double z, float yaw, Motion motion, float amount, int delay) {
    }

    /** A cell of the map's gate: which block may be taken out there. */
    private record Cells(int x1, int y1, int z1, int x2, int y2, int z2, Predicate<Material> takes) {
    }

    private record Gate(String id, double ax, double ay, double az, List<Leaf> leaves, List<Cells> cells,
                        int openTicks, int passTicks, Sound[] openSounds, Sound closeSound) {
    }

    /** A piece as it stands in the world. */
    private record Piece(Leaf leaf, ItemDisplay display) {
    }

    private static final Predicate<Material> BARS = m -> m == Material.IRON_BARS;
    private static final Predicate<Material> BARS_OR_GOLD = m -> m == Material.IRON_BARS || m == Material.GOLD_BLOCK;
    private static final Predicate<Material> DOOR = m -> m.name().endsWith("_DOOR");

    private static final List<Gate> GATES = List.of(
            new Gate("crater", 73.5, 119.5, -71.5,
                    List.of(new Leaf("gates/crater_portcullis", 73.5, 117.0, -71.5, 0f, Motion.LIFT, 4.75f, 0)),
                    List.of(new Cells(71, 117, -72, 75, 121, -72, BARS)),
                    22, 14, new Sound[] {Sound.BLOCK_GRINDSTONE_USE, Sound.BLOCK_CHAIN_PLACE}, Sound.BLOCK_ANVIL_LAND),
            new Gate("observatory", -94.5, 158.0, -166.0,
                    List.of(new Leaf("gates/obs_grille", -93.5, 157.0, -166.0, -90f, Motion.LIFT, 2.8f, 0),
                            new Leaf("gatework/obs_door_a", -94.5, 157.0, -165.0, -90f, Motion.SWING, 85f, 6),
                            new Leaf("gatework/obs_door_b", -94.5, 157.0, -167.0, -90f, Motion.SWING, -85f, 6)),
                    List.of(new Cells(-94, 157, -168, -94, 159, -165, BARS),
                            new Cells(-95, 157, -167, -95, 158, -166, DOOR),
                            new Cells(-96, 157, -167, -96, 158, -166, BARS)),
                    18, 18, new Sound[] {Sound.BLOCK_CHAIN_PLACE, Sound.BLOCK_COPPER_DOOR_OPEN}, Sound.BLOCK_COPPER_DOOR_CLOSE),
            new Gate("theater", 10.5, 147.5, 69.5,
                    List.of(new Leaf("gates/theater_a_low", 11.0, 143.0, 74.0, -90f, Motion.SWING, 75f, 0),
                            new Leaf("gates/theater_a_up", 11.0, 143.0, 74.0, -90f, Motion.SWING, 75f, 0),
                            new Leaf("gates/theater_b_low", 11.0, 143.0, 65.0, -90f, Motion.SWING, -75f, 0),
                            new Leaf("gates/theater_b_up", 11.0, 143.0, 65.0, -90f, Motion.SWING, -75f, 0),
                            new Leaf("gates/theater_crown_a", 11.0, 152.0, 69.5, -90f, Motion.STILL, 0f, 0),
                            new Leaf("gates/theater_crown_b", 11.0, 152.0, 69.5, -90f, Motion.STILL, 0f, 0)),
                    List.of(new Cells(10, 143, 65, 11, 155, 73, BARS_OR_GOLD)),
                    20, 14, new Sound[] {Sound.BLOCK_IRON_DOOR_OPEN, Sound.BLOCK_AMETHYST_BLOCK_RESONATE},
                    Sound.BLOCK_IRON_DOOR_CLOSE),
            new Gate("garden", -57.5, 137.5, 120.5,
                    List.of(new Leaf("gatework/garden_a_low", -57.5, 135.0, 122.0, -90f, Motion.SWING, 90f, 0),
                            new Leaf("gatework/garden_a_up", -57.5, 135.0, 122.0, -90f, Motion.SWING, 90f, 0),
                            new Leaf("gatework/garden_b_low", -57.5, 135.0, 119.0, -90f, Motion.SWING, -90f, 0),
                            new Leaf("gatework/garden_b_up", -57.5, 135.0, 119.0, -90f, Motion.SWING, -90f, 0),
                            new Leaf("gatework/garden_crown", -57.5, 141.0, 120.5, -90f, Motion.STILL, 0f, 0)),
                    List.of(new Cells(-58, 135, 119, -58, 139, 121, BARS)),
                    14, 10, new Sound[] {Sound.BLOCK_FENCE_GATE_OPEN, Sound.BLOCK_AZALEA_LEAVES_BREAK},
                    Sound.BLOCK_FENCE_GATE_CLOSE)
    );

    /** How long a gate stands open after the last one went through, and how long it takes to shut. */
    private static final int HOLD_TICKS = 50;
    private static final int CLOSE_TICKS = 22;

    private static ExileGates instance;

    private final JavaPlugin plugin;
    private World world;
    /** Gates whose map blocks were taken out: only these are drawn and move. */
    private final Map<String, Boolean> modelled = new LinkedHashMap<>();
    private final Map<String, List<Piece>> shown = new LinkedHashMap<>();
    /** Server tick until which a gate stands open (0 = shut). */
    private final Map<String, Integer> openUntil = new LinkedHashMap<>();
    private int beat;

    private ExileGates(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Once at enable: on the Exile's host it takes over the gates (after Core's exile host has set the world up and
     * Multiverse has loaded it, so a little later); everywhere else it does nothing.
     */
    public static void start(JavaPlugin plugin) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> begin(plugin, 0), 80L);
    }

    private static void begin(JavaPlugin plugin, int tries) {
        if (instance != null || !plugin.isEnabled()) {
            return;
        }
        World world = Bukkit.getWorld(WORLD);
        if (world == null) {
            if (tries < 6 && plugin.getServer().getPluginManager().getPlugin("Multiverse-Core") != null) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> begin(plugin, tries + 1), 100L);
            }
            return;
        }
        ExileGates gates = new ExileGates(plugin);
        gates.world = world;
        for (Entity e : world.getEntities()) {
            if (e.getScoreboardTags().contains(TAG)) {
                e.remove();
            }
        }
        if (!plugin.getConfig().getBoolean("exile.gates.modelled", true)) {
            int back = gates.restore();
            ExileDoors.look(null);
            plugin.getLogger().info("[Proof] Exile gates: modelled gates OFF (exile.gates.modelled false), "
                    + back + " cells of the map's own gates put back.");
            return;
        }
        gates.takeOver();
        instance = gates;
        Bukkit.getPluginManager().registerEvents(gates, plugin);
        ExileDoors.look(gates);
        for (Gate g : GATES) {
            if (Boolean.TRUE.equals(gates.modelled.get(g.id())) && world.isChunkLoaded(chunk(g.ax()), chunk(g.az()))) {
                gates.show(g);
            }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, gates::tick, 20L, 5L);
        List<String> on = new ArrayList<>();
        gates.modelled.forEach((id, yes) -> {
            if (yes) {
                on.add(id);
            }
        });
        plugin.getLogger().info("[Proof] Exile gates: " + on.size() + " of " + GATES.size() + " gates modelled " + on
                + " (the map's bars and doors under them are barrier blocks, " + FILE + " keeps what they were).");
    }

    /**
     * Server stop: the drawn gates go (they are never saved) and the map's own bars and doors go back where this put
     * barriers, so the world is saved with the map's gates.
     */
    public static void stop() {
        ExileGates gates = instance;
        instance = null;
        if (gates == null) {
            return;
        }
        ExileDoors.look(null);
        HandlerList.unregisterAll(gates);
        for (List<Piece> list : gates.shown.values()) {
            list.forEach(piece -> piece.display().remove());
        }
        gates.shown.clear();
        int back = gates.putBack(false);
        gates.plugin.getLogger().info("[ExileGates] " + back + " cells of the map's gates put back for the stop.");
    }

    private static int chunk(double v) {
        return (int) Math.floor(v) >> 4;
    }

    // ------------------------------------------------------------------ the map's gates out, and back

    /** Takes the map's bars and doors out where they still are, writing first what each cell held. */
    private void takeOver() {
        File file = new File(plugin.getDataFolder(), FILE);
        YamlConfiguration saved = YamlConfiguration.loadConfiguration(file);
        boolean changed = false;
        for (Gate g : GATES) {
            // what each cell held, by its place: a cell taken again after a stop put it back is the same line
            Map<String, String> kept = new LinkedHashMap<>();
            for (String line : saved.getStringList("gates." + g.id())) {
                String[] p = line.split(" ", 4);
                if (p.length == 4) {
                    kept.put(p[0] + " " + p[1] + " " + p[2], line);
                }
            }
            List<Block> take = new ArrayList<>();
            int cells = 0;
            int barrier = 0;
            for (Cells c : g.cells()) {
                for (int x = c.x1(); x <= c.x2(); x++) {
                    for (int y = c.y1(); y <= c.y2(); y++) {
                        for (int z = c.z1(); z <= c.z2(); z++) {
                            Block b = world.getBlockAt(x, y, z);
                            Material type = b.getType();
                            if (type == Material.BARRIER) {
                                barrier++;
                                cells++;
                            } else if (c.takes().test(type)) {
                                take.add(b);
                                cells++;
                            }
                        }
                    }
                }
            }
            for (Block b : take) {
                String at = b.getX() + " " + b.getY() + " " + b.getZ();
                kept.put(at, at + " " + b.getBlockData().getAsString());
            }
            if (!take.isEmpty()) {
                saved.set("gates." + g.id(), new ArrayList<>(kept.values()));
                changed = true;
            }
            // written before the first block changes
            if (changed) {
                try {
                    saved.save(file);
                } catch (IOException ex) {
                    plugin.getLogger().log(Level.WARNING, "[ExileGates] could not write " + FILE
                            + ": the map's gates stay as they are", ex);
                    modelled.put(g.id(), false);
                    continue;
                }
            }
            for (Block b : take) {
                b.setType(Material.BARRIER, false);
            }
            // a barrier in these cells is one this put there (the map has none in its gates)
            modelled.put(g.id(), barrier + take.size() > 0);
        }
    }

    /** The kill switch: every cell this took out holds what it held before again, for good. */
    private int restore() {
        return putBack(true);
    }

    /**
     * Every cell this took out holds what it held before again (where it is still a barrier). {@code retire}: the
     * file is renamed afterwards (the kill switch); at a stop it stays for the next start.
     */
    private int putBack(boolean retire) {
        File file = new File(plugin.getDataFolder(), FILE);
        if (!file.isFile()) {
            return 0;
        }
        YamlConfiguration saved = YamlConfiguration.loadConfiguration(file);
        int back = 0;
        for (Gate g : GATES) {
            for (String line : saved.getStringList("gates." + g.id())) {
                String[] p = line.split(" ", 4);
                if (p.length < 4) {
                    continue;
                }
                try {
                    Block b = world.getBlockAt(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                    if (b.getType() == Material.BARRIER) {
                        BlockData data = Bukkit.createBlockData(p[3]);
                        b.setBlockData(data, false);
                        back++;
                    }
                } catch (IllegalArgumentException ex) {
                    plugin.getLogger().warning("[ExileGates] could not put back '" + line + "': " + ex.getMessage());
                }
            }
        }
        if (retire && !file.renameTo(new File(plugin.getDataFolder(), FILE + ".restored"))) {
            plugin.getLogger().warning("[ExileGates] " + FILE + " could not be renamed after the gates went back");
        }
        return back;
    }

    // ------------------------------------------------------------------ drawing

    private void show(Gate g) {
        hide(g.id());
        Location anchor = new Location(world, g.ax(), g.ay(), g.az());
        List<Piece> out = new ArrayList<>();
        for (Leaf leaf : g.leaves()) {
            ItemStack stack = StoryProps.item(leaf.key());
            if (stack == null) {
                continue;
            }
            if (leaf.key().equals("gatework/garden_crown") && !world.getBlockAt((int) Math.floor(leaf.x()),
                    (int) Math.floor(leaf.y()), (int) Math.floor(leaf.z())).getType().isAir()) {
                continue;       // something grew on the garden wall since the survey: no arch through it
            }
            Matrix4f closed = matrix(g, leaf, 0f);
            out.add(new Piece(leaf, world.spawn(anchor, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setItemStack(stack);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                d.setBillboard(Display.Billboard.FIXED);
                d.setViewRange(1.2f);
                d.setShadowRadius(0f);
                d.setShadowStrength(0f);
                d.setTransformationMatrix(closed);
            })));
        }
        shown.put(g.id(), out);
    }

    private void hide(String id) {
        List<Piece> list = shown.remove(id);
        if (list != null) {
            list.forEach(piece -> piece.display().remove());
        }
    }

    /** Where a piece stands at this much open (0 shut, 1 open), seen from the gate's anchor. */
    private static Matrix4f matrix(Gate g, Leaf leaf, float open) {
        float lift = leaf.motion() == Motion.LIFT ? leaf.amount() * open : 0f;
        float swing = leaf.motion() == Motion.SWING ? leaf.amount() * open : 0f;
        Matrix4f m = new Matrix4f().translate((float) (leaf.x() - g.ax()), (float) (leaf.y() - g.ay()) + lift,
                (float) (leaf.z() - g.az()));
        m.rotateY((float) Math.toRadians(-leaf.yaw()));
        if (swing != 0f) {
            m.rotateY((float) Math.toRadians(swing));
        }
        return m.mul(StoryProps.frame(leaf.key(), null, 1f));
    }

    private void move(Gate g, float open, int ticks) {
        List<Piece> list = shown.get(g.id());
        if (list == null) {
            return;
        }
        for (Piece piece : list) {
            Leaf leaf = piece.leaf();
            ItemDisplay d = piece.display();
            if (leaf.motion() == Motion.STILL || !d.isValid()) {
                continue;
            }
            Matrix4f to = matrix(g, leaf, open);
            int delay = open > 0f ? leaf.delay() : 0;
            Runnable step = () -> {
                if (d.isValid()) {
                    d.setInterpolationDelay(0);
                    d.setInterpolationDuration(ticks);
                    d.setTransformationMatrix(to);
                }
            };
            if (delay > 0) {
                Bukkit.getScheduler().runTaskLater(plugin, step, delay);
            } else {
                step.run();
            }
        }
    }

    // ------------------------------------------------------------------ ExileDoors asks

    @Override
    public int open(String gateId) {
        Gate g = gate(gateId);
        if (g == null || !Boolean.TRUE.equals(modelled.get(gateId))) {
            return -1;
        }
        if (!shown.containsKey(gateId)) {
            if (!world.isChunkLoaded(chunk(g.ax()), chunk(g.az()))) {
                return -1;
            }
            show(g);
        }
        int now = Bukkit.getCurrentTick();
        boolean shut = openUntil.getOrDefault(gateId, 0) <= now;
        openUntil.put(gateId, now + g.openTicks() + HOLD_TICKS);
        if (!shut) {
            return 4;       // it stands open already: through at once
        }
        move(g, 1f, g.openTicks());
        Location at = new Location(world, g.ax(), g.ay(), g.az());
        world.playSound(at, g.openSounds()[0], SoundCategory.BLOCKS, 0.9f, 0.6f);
        if (g.openSounds().length > 1) {
            Sound second = g.openSounds()[1];
            Bukkit.getScheduler().runTaskLater(plugin, () -> world.playSound(at, second, SoundCategory.BLOCKS, 0.8f, 0.8f), 6L);
        }
        if (g.id().equals("crater")) {
            // the chain runs while the portcullis rises
            for (long t = 4; t < g.openTicks(); t += 6) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> world.playSound(at, Sound.BLOCK_CHAIN_PLACE,
                        SoundCategory.BLOCKS, 0.7f, 0.5f), t);
            }
        }
        return g.passTicks();
    }

    private static Gate gate(String id) {
        for (Gate g : GATES) {
            if (g.id().equals(id)) {
                return g;
            }
        }
        return null;
    }

    private void tick() {
        int now = Bukkit.getCurrentTick();
        if (++beat % 8 == 0) {
            // what fell out of the world with its chunk comes back with it
            for (Gate g : GATES) {
                if (Boolean.TRUE.equals(modelled.get(g.id())) && world.isChunkLoaded(chunk(g.ax()), chunk(g.az()))) {
                    List<Piece> list = shown.get(g.id());
                    if (list == null || list.isEmpty() || !list.get(0).display().isValid()) {
                        show(g);
                        openUntil.remove(g.id());
                    }
                }
            }
        }
        for (Map.Entry<String, Integer> e : new ArrayList<>(openUntil.entrySet())) {
            if (e.getValue() > now) {
                continue;
            }
            openUntil.remove(e.getKey());
            Gate g = gate(e.getKey());
            if (g == null) {
                continue;
            }
            move(g, 0f, CLOSE_TICKS);
            Location at = new Location(world, g.ax(), g.ay(), g.az());
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                world.playSound(at, g.closeSound(), SoundCategory.BLOCKS, g.closeSound() == Sound.BLOCK_ANVIL_LAND ? 0.35f : 0.8f,
                        0.6f);
            }, CLOSE_TICKS - 2L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        if (event.getWorld() != world) {
            return;
        }
        Chunk c = event.getChunk();
        for (Gate g : GATES) {
            if (Boolean.TRUE.equals(modelled.get(g.id())) && chunk(g.ax()) == c.getX() && chunk(g.az()) == c.getZ()) {
                show(g);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        if (event.getWorld() != world) {
            return;
        }
        Chunk c = event.getChunk();
        for (Gate g : GATES) {
            if (chunk(g.ax()) == c.getX() && chunk(g.az()) == c.getZ()) {
                hide(g.id());
                openUntil.remove(g.id());
            }
        }
    }
}
