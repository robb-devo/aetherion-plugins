package de.aetherion.guilds.logistics;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.persist.AtomicYaml;
import de.aetherion.guilds.island.HostService;
import de.aetherion.guilds.island.IslandHost;
import de.aetherion.guilds.model.IslandTiers;
import de.aetherion.guilds.model.QuarryMinion;
import de.aetherion.guilds.service.MinionService;
import de.aetherion.guilds.structure.PlacedStructure;
import de.aetherion.guilds.structure.StructureService;
import de.aetherion.guilds.structure.StructureType;
import de.aetherion.guilds.template.PasteService;
import de.aetherion.guilds.util.AetherionItemsAccess;
import de.aetherion.guilds.util.GuildFormat;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Satisfactory-lite island logistics.
 *
 * <ul>
 *   <li><b>Belts</b> are conveyor tiles (an iron plate on the ground, cargo gliding on top) laid with the Belt
 *   Layer. Each tile has a direction; a tile whose next cell is inside a sink/processor footprint delivers into
 *   it; tiles chain, merge freely, never split. Old rail belts are swapped for plates on first visit.</li>
 *   <li><b>Routes</b> are resolved once per change: every producer (quarry housing chute, mill/forge chute)
 *   follows its belt to the first machine it runs into, or to a dead end.</li>
 *   <li><b>Flow</b> is plain arithmetic on buffers, the same for online and offline islands: quarries catch up
 *   (existing math), their storage drains into the route target, processors convert with a speed limit and
 *   push on, sinks fill to capacity. Back-pressure: a full target leaves stock upstream, so a quarry with
 *   nowhere to send stops at its cap exactly like before.</li>
 *   <li><b>Visuals</b> only exist while someone is on the island: conveyor dressing on the plates (belt, timber
 *   rails, drums, chevron cleats that run with the goods, see {@link BeltVisuals}), gliding cargo, a turning
 *   millstone, forge fire, a working drill. Islands nobody visits cost one catch-up per minute.</li>
 * </ul>
 */
public final class LogisticsService {

    static final String FX_TAG = "aeg_fx";
    /** The conveyor tile block. */
    public static final Material BELT_BLOCK = Material.IRON_TRAPDOOR;
    /** Cargo rides on the belt surface of {@link BeltBodies} (plate 3/16 + belt). */
    private static final double CARGO_Y = 0.36;

    public static final class Route {
        private final PlacedStructure from;
        private final List<Belt> path;
        private final PlacedStructure to;
        /** Side of the producer this belt leaves from (belt pieces have several exits). */
        private final BlockFace face;
        private long moved;
        private Res lastRes;
        private long lastSpawn;

        Route(PlacedStructure from, List<Belt> path, PlacedStructure to, BlockFace face) {
            this.from = from;
            this.path = path;
            this.to = to;
            this.face = face;
        }

        public BlockFace face() {
            return face;
        }

        /** For a belt piece: is this its front exit? */
        public boolean front() {
            return face != null && face == frontOf(from);
        }

        public PlacedStructure from() {
            return from;
        }

        public PlacedStructure to() {
            return to;
        }

        public int length() {
            return path.size();
        }

        public boolean deadEnd() {
            return to == null;
        }

        public long moved() {
            return moved;
        }

        public Res lastRes() {
            return lastRes;
        }
    }

    private static final class Net {
        final Map<Long, Belt> belts = new LinkedHashMap<>();
        long lastFlow;
        boolean routesDirty = true;
        final List<Route> routes = new ArrayList<>();
        final Map<UUID, Route> routeFrom = new HashMap<>();
        final List<PlacedStructure> processorOrder = new ArrayList<>();
        final Map<UUID, Long> receivedAt = new HashMap<>();
        /** Every exit of every producer (belt pieces have up to three). */
        final Map<UUID, List<Route>> exits = new HashMap<>();
        /** Last time a producer put something on a belt. */
        final Map<UUID, Long> sentAt = new HashMap<>();
        /** Smoothed goods per second leaving / arriving at each structure (for "▸ 240/min"). */
        final Map<UUID, Double> outRate = new HashMap<>();
        final Map<UUID, Double> inRate = new HashMap<>();
        /** Bumped whenever tiles change, so the conveyor dressing re-merges its runs. */
        int version;
        /** First-chain allowance used (free tiles so the very first quarry belt never needs stored cobble). */
        int bootUsed;
        /** Tiles on the island that were laid free (tour / first chain): taking one up returns the allowance, not cobble. */
        int bootHeld;
        int tourHeld;
    }

    private final JavaPlugin plugin;
    private final HostService hosts;
    private final StructureService structures;
    private final MinionService minions;
    private final File file;
    private final Map<String, Net> nets = new HashMap<>();
    private final Map<String, Map<Long, String>> worldIndex = new HashMap<>();
    private final CargoVisuals cargo = new CargoVisuals();
    private final BeltVisuals beltVisuals = new BeltVisuals();
    private final MachineFx machineFx = new MachineFx();
    private final Map<UUID, UUID> fxEntities = new HashMap<>();
    private final Set<String> activeHosts = new HashSet<>();
    private final Set<String> prepared = new HashSet<>();
    private boolean dirty;
    private long tickCounter;
    private BeltPass beltPass;

    /**
     * The island guide's starter belt kit: while it's handed out, the first belt needs no Workshop and its first
     * tiles are free. Everything else about laying belts stays the same.
     */
    public interface BeltPass {
        boolean noWorkshopNeeded(Player player, IslandHost host);

        int freeTiles(IslandHost host);

        void useFree(IslandHost host, int tiles);

        /** A free tile was taken up again: hand it back to the kit (default: nothing). */
        default void returnFree(IslandHost host, int tiles) {
        }
    }

    /**
     * Free tiles for the island's very first quarry belt, tour or not, personal or guild: belts cost cobble from
     * storage, and storage only fills through a belt. Without this a skipped tour or a fresh guild island can't start.
     * Lifetime allowance per island, only while no quarry belt reaches anything yet.
     */
    public int bootstrapLeft(IslandHost host) {
        if (host == null) {
            return 0;
        }
        int allowance = Math.max(0, plugin.getConfig().getInt("logistics.first-chain-free-tiles", 24));
        Net net = nets.get(host.key());
        int left = Math.max(0, allowance - (net == null ? 0 : net.bootUsed));
        if (left == 0) {
            return 0;
        }
        for (Route route : routes(host)) {
            if (route.to() != null && route.from().type() == StructureType.QUARRY_HOUSING) {
                return 0;
            }
        }
        return left;
    }

    /** Tour kit tiles still free on this island. */
    public int tourLeft(IslandHost host) {
        return beltPass == null || host == null ? 0 : Math.max(0, beltPass.freeTiles(host));
    }

    /** Every free tile this island can lay right now (tour kit + first-chain allowance). */
    public int freeTiles(IslandHost host) {
        return tourLeft(host) + bootstrapLeft(host);
    }

    /** "free (tour)" or "free (first chain)", whichever pays first. */
    public String freeLabel(IslandHost host) {
        return tourLeft(host) > 0 ? "free (tour)" : "free (first chain)";
    }

    public void setBeltPass(BeltPass pass) {
        this.beltPass = pass;
    }

    public BeltPass beltPass() {
        return beltPass;
    }

    public LogisticsService(JavaPlugin plugin, HostService hosts, StructureService structures, MinionService minions) {
        this.plugin = plugin;
        this.hosts = hosts;
        this.structures = structures;
        this.minions = minions;
        this.file = new File(plugin.getDataFolder(), "island_logistics.yml");
        cargo.caps(plugin.getConfig().getInt("logistics.cargo-per-island", 36),
                plugin.getConfig().getInt("logistics.cargo-global", 240));
        beltVisuals.configure(plugin.getConfig().getBoolean("logistics.conveyor-visuals", true),
                plugin.getConfig().getInt("logistics.conveyor-radius", 40),
                plugin.getConfig().getInt("logistics.conveyor-runs-per-island", 80),
                Math.max(3000, plugin.getConfig().getInt("logistics.conveyor-entities-global", 3000)));
        machineFx.configure(plugin.getConfig().getBoolean("logistics.machine-fx", true),
                plugin.getConfig().getBoolean("logistics.machine-sounds", true),
                plugin.getConfig().getInt("logistics.machine-fx-radius", 64),
                plugin.getConfig().getInt("logistics.machine-fx-per-island", 60),
                plugin.getConfig().getInt("logistics.machine-fx-entities-global", 3000));
        structures.onChange(this::markDirty);
    }

    public static long pos(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    private Net net(IslandHost host) {
        return nets.computeIfAbsent(host.key(), k -> new Net());
    }

    public void markDirty(IslandHost host) {
        if (host != null) {
            net(host).routesDirty = true;
        }
    }

    // ------------------------------------------------------------------------------------------------
    // belt lookups
    // ------------------------------------------------------------------------------------------------

    public boolean isBelt(World world, int x, int y, int z) {
        if (world == null) {
            return false;
        }
        Map<Long, String> index = worldIndex.get(world.getName());
        return index != null && index.containsKey(pos(x, y, z));
    }

    /** Is (x,y,z) the block a belt tile stands on? */
    public boolean isBeltSupport(World world, int x, int y, int z) {
        return isBelt(world, x, y + 1, z);
    }

    public Belt belt(World world, int x, int y, int z) {
        if (world == null) {
            return null;
        }
        Map<Long, String> index = worldIndex.get(world.getName());
        String hostKey = index == null ? null : index.get(pos(x, y, z));
        if (hostKey == null) {
            return null;
        }
        Net net = nets.get(hostKey);
        return net == null ? null : net.belts.get(pos(x, y, z));
    }

    public IslandHost beltHost(World world, int x, int y, int z) {
        Map<Long, String> index = world == null ? null : worldIndex.get(world.getName());
        String key = index == null ? null : index.get(pos(x, y, z));
        return key == null ? null : IslandHost.parse(key);
    }

    public int count(IslandHost host) {
        Net net = nets.get(host.key());
        return net == null ? 0 : net.belts.size();
    }

    public int cap(IslandHost host) {
        return IslandTiers.beltCap(hosts.tier(host));
    }

    /**
     * Extra coins per belt tile on top of its Cobblestone. 0 by default: belts are paid in goods now (the old
     * {@code belt-coins} key is ignored on purpose, so an old config doesn't double-charge).
     */
    public long tileCost() {
        return Math.max(0L, plugin.getConfig().getLong("logistics.belt-extra-coins", 0L));
    }

    // ------------------------------------------------------------------------------------------------
    // laying + removing
    // ------------------------------------------------------------------------------------------------

    /** Cells + directions of an L-shaped run from start to end (inclusive). Null when heights differ. */
    public static List<Object[]> plan(int[] start, int[] end, BlockFace fallback) {
        return plan(start, end, fallback, null, null);
    }

    /**
     * Like {@link #plan(int[], int[], BlockFace)}, with the bend forced ({@code xFirst}: run along x first; null =
     * the longer leg first) and the last tile turned {@code into} a building (null = keep running straight). That
     * is how a belt aimed at a hut snaps into its side instead of ending beside it.
     */
    public static List<Object[]> plan(int[] start, int[] end, BlockFace fallback, Boolean forceXFirst, BlockFace into) {
        if (start[1] != end[1]) {
            return null;
        }
        List<Object[]> cells = new ArrayList<>();
        int dx = end[0] - start[0];
        int dz = end[2] - start[2];
        if (dx == 0 && dz == 0) {
            cells.add(new Object[]{start.clone(), into != null ? into : fallback});
            return cells;
        }
        boolean xFirst = forceXFirst != null ? forceXFirst : Math.abs(dx) >= Math.abs(dz);
        int x = start[0];
        int z = start[2];
        List<int[]> points = new ArrayList<>();
        points.add(new int[]{x, start[1], z});
        if (xFirst) {
            while (x != end[0]) {
                x += Integer.signum(dx);
                points.add(new int[]{x, start[1], z});
            }
            while (z != end[2]) {
                z += Integer.signum(dz);
                points.add(new int[]{x, start[1], z});
            }
        } else {
            while (z != end[2]) {
                z += Integer.signum(dz);
                points.add(new int[]{x, start[1], z});
            }
            while (x != end[0]) {
                x += Integer.signum(dx);
                points.add(new int[]{x, start[1], z});
            }
        }
        BlockFace last = fallback;
        for (int i = 0; i < points.size(); i++) {
            int[] p = points.get(i);
            BlockFace dir;
            if (i + 1 < points.size()) {
                int[] n = points.get(i + 1);
                dir = face(n[0] - p[0], n[2] - p[2]);
                last = dir;
            } else {
                dir = into != null ? into : last;
            }
            cells.add(new Object[]{p, dir});
        }
        return cells;
    }

    private static BlockFace face(int dx, int dz) {
        if (dx > 0) {
            return BlockFace.EAST;
        }
        if (dx < 0) {
            return BlockFace.WEST;
        }
        return dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    /** Why a belt can't go into this cell, or null. {@code continuing} = the cell already holds our belt. */
    public String cellProblem(IslandHost host, World world, int x, int y, int z, boolean continuing) {
        if (continuing) {
            return null;
        }
        if (!hosts.inBuildZone(host, x, z)) {
            return "outside your land";
        }
        if (isBelt(world, x, y, z)) {
            return "there is a belt there already";
        }
        PlacedStructure structure = structures.atColumn(world, x, z);
        if (structure != null && !(structure.type() == StructureType.QUARRY_HOUSING && structure.frameless())
                && y >= structure.minY() && y <= structure.maxY()) {
            return structure.type().router()
                    ? "that's your " + structure.label() + "; start the belt on a cell next to it"
                    : "inside your " + structure.label();
        }
        Block cell = world.getBlockAt(x, y, z);
        if (!PasteService.replaceable(cell)) {
            return "a block is in the way";
        }
        Block below = cell.getRelative(BlockFace.DOWN);
        if (!below.getType().isSolid() || isBelt(world, x, y - 1, z)) {
            return "belts need solid ground";
        }
        return null;
    }

    public boolean lay(Player player, IslandHost host, int[] start, int[] end, BlockFace fallback) {
        return lay(player, host, start, end, fallback, null, null);
    }

    /** Lays exactly the run {@link #plan(int[], int[], BlockFace, Boolean, BlockFace)} previews (ghost = truth). */
    public boolean lay(Player player, IslandHost host, int[] start, int[] end, BlockFace fallback, Boolean xFirst,
                       BlockFace into) {
        World world = hosts.world(host);
        if (world == null) {
            return false;
        }
        if (!hosts.canPlace(player, host)) {
            player.sendMessage(hosts.rankHint(host, "lay belts"));
            return false;
        }
        List<Object[]> cells = plan(start, end, fallback, xFirst, into);
        if (cells == null) {
            player.sendMessage("§cBelts run flat: start and end must be at the same height.");
            return false;
        }
        int maxRun = Math.max(8, plugin.getConfig().getInt("logistics.max-run", 64));
        if (cells.size() > maxRun) {
            player.sendMessage("§cThat run is " + cells.size() + " long; lay at most " + maxRun + " at once.");
            return false;
        }
        Net net = net(host);
        Set<String> linkedBefore = linked(host);
        int fresh = 0;
        for (Object[] cell : cells) {
            int[] p = (int[]) cell[0];
            boolean continuing = net.belts.containsKey(pos(p[0], p[1], p[2]));
            String problem = cellProblem(host, world, p[0], p[1], p[2], continuing);
            if (problem != null) {
                player.sendMessage("§cCan't lay there §8(" + p[0] + " " + p[1] + " " + p[2] + ")§c: " + problem + ".");
                return false;
            }
            if (!continuing) {
                fresh++;
            }
        }
        if (count(host) + fresh > cap(host)) {
            player.sendMessage("§cBelt limit: §f" + cap(host) + " §ctiles at Island Tier " + hosts.tier(host)
                    + ". Raise the tier for more.");
            return false;
        }
        int tourFree = Math.min(fresh, tourLeft(host));
        int bootFree = Math.min(fresh - tourFree, bootstrapLeft(host));
        int free = tourFree + bootFree;
        // belts are made of what the island makes: a cobblestone a tile from storage (plus coins if configured)
        List<de.aetherion.guilds.structure.BuildCosts.Line> bill = new ArrayList<>();
        long tiles = fresh - free;
        if (tiles > 0) {
            bill.add(new de.aetherion.guilds.structure.BuildCosts.Line(de.aetherion.guilds.structure.BuildCosts.COBBLE,
                    tiles * de.aetherion.guilds.structure.BuildCosts.BELT_COBBLE));
            if (tileCost() > 0) {
                bill.add(new de.aetherion.guilds.structure.BuildCosts.Line(null, tiles * tileCost()));
            }
        }
        long stocked = structures.stock(host, de.aetherion.guilds.structure.BuildCosts.COBBLE);
        if (!structures.pay(player, host, bill)) {
            return false;
        }
        if (tourFree > 0) {
            beltPass.useFree(host, tourFree);
            net.tourHeld += tourFree;
        }
        if (bootFree > 0) {
            net.bootUsed += bootFree;
            net.bootHeld += bootFree;
        }
        Map<Long, String> index = worldIndex.computeIfAbsent(world.getName(), k -> new HashMap<>());
        List<Belt> touched = new ArrayList<>();
        for (Object[] cell : cells) {
            int[] p = (int[]) cell[0];
            BlockFace dir = (BlockFace) cell[1];
            long key = pos(p[0], p[1], p[2]);
            Belt belt = net.belts.get(key);
            if (belt == null) {
                belt = new Belt(p[0], p[1], p[2], dir);
                net.belts.put(key, belt);
                index.put(key, host.key());
            } else {
                belt.setDir(dir);
            }
            touched.add(belt);
        }
        for (Belt belt : touched) {
            refreshAround(world, net, belt);
        }
        net.routesDirty = true;
        net.version++;
        dirty = true;
        Belt first = touched.get(0);
        world.playSound(new Location(world, first.x() + 0.5, first.y(), first.z() + 0.5), Sound.BLOCK_CHAIN_PLACE, 0.9f, 1.1f);
        // the run rolls out tile by tile, a soft clack every few
        for (int i = 0; i < touched.size(); i++) {
            Belt b = touched.get(i);
            int step = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                world.spawnParticle(Particle.CRIT, b.x() + 0.5, b.y() + 0.25, b.z() + 0.5, 3, 0.2, 0.04, 0.2, 0.02);
                world.spawnParticle(Particle.WAX_OFF, b.x() + 0.5, b.y() + 0.3, b.z() + 0.5, 1, 0.15, 0.02, 0.15, 0.0);
                if (step % 3 == 0) {
                    world.playSound(new Location(world, b.x() + 0.5, b.y(), b.z() + 0.5), Sound.BLOCK_IRON_TRAPDOOR_CLOSE,
                            0.35f, 1.4f + (step % 9) * 0.05f);
                }
            }, 1L + i);
        }
        long cobble = tiles * de.aetherion.guilds.structure.BuildCosts.BELT_COBBLE;
        if (cobble > 0) {
            // storage pays first, the pack the rest (StructureService.pay)
            lastLayCostLine = "§e−" + GuildFormat.compact(cobble) + " Cobble " + (stocked >= cobble ? "from storage"
                    : stocked > 0 ? "from storage + pack" : "from your pack");
        } else if (tourFree > 0) {
            lastLayCostLine = "§afree (tour)";
        } else if (bootFree > 0) {
            lastLayCostLine = "§afree (first chain)";
        } else {
            lastLayCostLine = "§afree";
        }
        player.sendMessage("§a" + fresh + " belt tile" + (fresh == 1 ? "" : "s") + " laid §8· "
                + lastLayCostLine + " §8· §7" + count(host) + "/" + cap(host));
        structures.milestone(host, "first_belt");
        connections(player, host, world, linkedBefore);
        return true;
    }

    /** "from>to" for every line that reaches a machine right now. */
    private Set<String> linked(IslandHost host) {
        Set<String> out = new HashSet<>();
        for (Route route : routes(host)) {
            if (route.to() != null) {
                out.add(route.from().id() + ">" + route.to().id());
            }
        }
        return out;
    }

    /**
     * The plug-in moment: a belt that just made a line reach a machine clunks into its port, sparks, and the
     * first goods ride it at once. A run that ends in the open gets a one-line nudge instead.
     */
    private boolean lastLayTalked;
    private String lastLayCostLine = "§afree";

    /** Did the last belt lay already put something on the action bar (connected / ends in the open)? */
    public boolean lastLayTalked() {
        return lastLayTalked;
    }

    private String lastRemoveLine = "";

    /** What taking the last belt tile up gave back ("+1 Cobblestone back" / "free tile back"). */
    public String lastRemoveLine() {
        return lastRemoveLine;
    }

    /** Cost toast from the last successful lay ("−N Cobble from storage" / "free (tour)"). */
    public String lastLayCostLine() {
        return lastLayCostLine == null ? "§afree" : lastLayCostLine;
    }

    private void connections(Player player, IslandHost host, World world, Set<String> before) {
        boolean any = false;
        lastLayTalked = false;
        for (Route route : routes(host)) {
            if (route.to() == null || before.contains(route.from().id() + ">" + route.to().id())) {
                continue;
            }
            any = true;
            lastLayTalked = true;
            if (route.from().type() == StructureType.QUARRY_HOUSING) {
                structures.milestone(host, "first_chain");
            }
            Location port = route.path.isEmpty()
                    ? new Location(world, route.to().centerX(), route.to().y() + 1.2, route.to().centerZ())
                    : new Location(world, route.path.get(route.path.size() - 1).nextX() + 0.5,
                    route.path.get(route.path.size() - 1).y() + 0.5, route.path.get(route.path.size() - 1).nextZ() + 0.5);
            de.aetherion.core.api.Vfx.puff(port, Particle.ELECTRIC_SPARK, 18, Math.max(0.25, 0.25), null);
            de.aetherion.core.api.Vfx.puff(port, Particle.WAX_OFF, 8, Math.max(0.3, 0.3), null);
            world.playSound(port, Sound.BLOCK_COPPER_BULB_TURN_ON, 1f, 1.1f);
            world.playSound(port, Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.9f, 0.7f);
            ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                    .deserialize("§a✔ Connected: §f" + label(route.from()) + " §8→ §f" + label(route.to())
                            + " §8· " + lastLayCostLine()));
            // the first goods ride it right away (the island is lively while you stand on it)
            Res icon = route.lastRes;
            if (icon == null && route.from().type() == StructureType.QUARRY_HOUSING) {
                QuarryMinion minion = hosts.minion(host, route.from().minionId());
                icon = minion == null ? null : Res.of(minion.quarryType(), Res.Form.RAW);
            }
            if (icon != null && !route.path.isEmpty()) {
                List<Location> points = points(world, route);
                for (int i = 0; i < 3; i++) {
                    cargo.spawnLater(host.key(), points, icon.icon(), i * 6);
                }
            }
        }
        if (!any) {
            for (Route route : routes(host)) {
                if (route.to() == null && !route.path.isEmpty()) {
                    ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                            .deserialize("§e" + label(route.from()) + "'s belt ends in the open §7· aim the end at a hut or"
                                    + " machine §8(§agreen pads§8)§7, it snaps in"));
                    lastLayTalked = true;
                    break;
                }
            }
        }
    }

    public boolean remove(Player player, IslandHost host, int x, int y, int z) {
        World world = hosts.world(host);
        Net net = nets.get(host.key());
        if (world == null || net == null) {
            return false;
        }
        if (!hosts.canPlace(player, host)) {
            player.sendMessage(hosts.rankHint(host, "take belts up"));
            return false;
        }
        Belt belt = net.belts.remove(pos(x, y, z));
        if (belt == null) {
            return false;
        }
        Map<Long, String> index = worldIndex.get(world.getName());
        if (index != null) {
            index.remove(belt.key());
        }
        Block block = world.getBlockAt(x, y, z);
        if (block.getType() == BELT_BLOCK || block.getType() == Material.RAIL) {
            block.setType(Material.AIR, false);
        }
        if (net.tourHeld > 0) {
            // a free tile goes back to the kit it came from (never turns into cobble)
            net.tourHeld--;
            if (beltPass != null) {
                beltPass.returnFree(host, 1);
            }
            lastRemoveLine = "free tile back";
        } else if (net.bootHeld > 0) {
            net.bootHeld--;
            net.bootUsed = Math.max(0, net.bootUsed - 1);
            lastRemoveLine = "free tile back";
        } else {
            structures.giveGoods(player, host, de.aetherion.guilds.structure.BuildCosts.COBBLE,
                    de.aetherion.guilds.structure.BuildCosts.BELT_COBBLE);
            lastRemoveLine = "+" + de.aetherion.guilds.structure.BuildCosts.BELT_COBBLE + " Cobblestone back";
        }
        net.routesDirty = true;
        net.version++;
        dirty = true;
        world.playSound(block.getLocation(), Sound.BLOCK_CHAIN_BREAK, 0.8f, 1f);
        return true;
    }

    /**
     * The isle hand's starter load: tops a machine's input up to {@code upTo} of {@code res} (never past its room),
     * so the first batch presses at once. Returns how much went in.
     */
    public long prime(PlacedStructure machine, Res res, long upTo) {
        if (machine == null || res == null || machine.type().role() != StructureType.Role.PROCESSOR) {
            return 0L;
        }
        long have = machine.input().getOrDefault(res, 0L);
        long room = Math.max(0L, machine.capacity() - PlacedStructure.total(machine.input()));
        long add = Math.min(Math.max(0L, upTo - have), room);
        if (add > 0L) {
            PlacedStructure.add(machine.input(), res, add);
            structures.markDirty();
        }
        return add;
    }

    /** Takes up every belt tile leading away from this structure (the guide's "pull up the old belt"). Tiles refund. */
    public int pullUp(Player player, IslandHost host, PlacedStructure from) {
        List<Belt> tiles = new ArrayList<>();
        for (Route route : exits(from)) {
            tiles.addAll(route.path);
        }
        int removed = 0;
        for (Belt belt : tiles) {
            if (remove(player, host, belt.x(), belt.y(), belt.z())) {
                removed++;
            }
        }
        return removed;
    }

    private void refreshAround(World world, Net net, Belt belt) {
        placeBelt(world, belt);
    }

    /** A conveyor tile: a closed iron plate on the ground, facing the way it runs (replaces old rail belts). */
    private static boolean placeBelt(World world, Belt belt) {
        Block block = world.getBlockAt(belt.x(), belt.y(), belt.z());
        if (block.getType() != BELT_BLOCK && block.getType() != Material.RAIL && !PasteService.replaceable(block)) {
            return false;
        }
        TrapDoor data = (TrapDoor) BELT_BLOCK.createBlockData();
        data.setHalf(Bisected.Half.BOTTOM);
        data.setOpen(false);
        data.setPowered(false);
        data.setFacing(belt.dir());
        if (block.getBlockData().matches(data)) {
            return false;
        }
        block.setBlockData(data, false);
        return true;
    }

    /** Re-place every belt tile from YAML (after a wipe of blocks, or an admin rebuild). */
    public int rebuild(IslandHost host) {
        World world = hosts.world(host);
        Net net = nets.get(host.key());
        if (world == null || net == null) {
            return 0;
        }
        int n = 0;
        for (Belt belt : net.belts.values()) {
            placeBelt(world, belt);
            n++;
        }
        net.routesDirty = true;
        return n;
    }

    /** First visit after a restart: old rail belts become conveyor plates, frameless quarries get housing. */
    private void prepare(IslandHost host) {
        if (!prepared.add(host.key())) {
            return;
        }
        World world = hosts.world(host);
        Net net = nets.get(host.key());
        int swapped = 0;
        int waiting = 0;
        if (world != null && net != null) {
            for (Belt belt : net.belts.values()) {
                if (!world.isChunkLoaded(belt.x() >> 4, belt.z() >> 4)) {
                    waiting++;
                } else if (world.getBlockAt(belt.x(), belt.y(), belt.z()).getType() == Material.RAIL
                        && placeBelt(world, belt)) {
                    swapped++;
                }
            }
        }
        // a belt piece wears its own copper (an Overflow Gate from an old save is a Splitter now, weathered block and all)
        if (world != null) {
            for (PlacedStructure piece : structures.of(host)) {
                if (!piece.type().router() || !world.isChunkLoaded(piece.x() >> 4, piece.z() >> 4)) {
                    continue;
                }
                Block block = world.getBlockAt(piece.x(), piece.y() + 1, piece.z());
                if (block.getType() != piece.type().routerBlock() && block.getType().name().endsWith("COPPER_GRATE")) {
                    block.setType(piece.type().routerBlock(), false);
                }
            }
        }
        int[] upgrade = structures.upgradeFrameless(host);
        int housed = upgrade[0];
        int props = structures.migrateToProps(host);
        if (props > 0) {
            markDirty(host);
            plugin.getLogger().info("Island elevation: " + host.key() + ": " + props + " pasted machines became props.");
        }
        if (waiting > 0 || upgrade[1] > 0) {
            prepared.remove(host.key()); // parts of the island aren't loaded yet: look again next second
        }
        if (swapped > 0 || housed > 0) {
            markDirty(host);
            plugin.getLogger().info("Island highlight: " + host.key() + ": " + swapped + " rail belts -> conveyor plates, "
                    + housed + " quarries got housing.");
        }
    }

    public void dropHost(IslandHost host) {
        Net net = nets.remove(host.key());
        savedHosts.remove(host.key()); // its file was moved to islands/removed/: never write it again
        cargo.clearHost(host.key());
        beltVisuals.clearHost(host.key());
        machineFx.clearHost(host.key());
        if (net == null) {
            return;
        }
        World world = hosts.world(host);
        Map<Long, String> index = world == null ? null : worldIndex.get(world.getName());
        if (index != null) {
            for (Long key : net.belts.keySet()) {
                index.remove(key);
            }
        }
        dirty = true;
    }

    // ------------------------------------------------------------------------------------------------
    // routes
    // ------------------------------------------------------------------------------------------------

    public Route routeFrom(PlacedStructure structure) {
        if (structure == null) {
            return null;
        }
        Net net = nets.get(structure.host().key());
        if (net == null) {
            return null;
        }
        if (net.routesDirty) {
            computeRoutes(structure.host(), net);
        }
        return net.routeFrom.get(structure.id());
    }

    public List<Route> routes(IslandHost host) {
        Net net = nets.get(host.key());
        if (net == null) {
            return List.of();
        }
        if (net.routesDirty) {
            computeRoutes(host, net);
        }
        return List.copyOf(net.routes);
    }

    public int feeding(PlacedStructure target) {
        int n = 0;
        for (Route route : routes(target.host())) {
            if (route.to() == target) {
                n++;
            }
        }
        return n;
    }

    private void computeRoutes(IslandHost host, Net net) {
        net.routes.clear();
        net.routeFrom.clear();
        net.exits.clear();
        net.processorOrder.clear();
        net.routesDirty = false;
        World world = hosts.world(host);
        if (world == null) {
            return;
        }
        List<PlacedStructure> all = new ArrayList<>(structures.of(host));
        BlockFace[] sides = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
        // flush handovers wait until every belt is known: only then is it clear who feeds whom
        List<Object[]> flush = new ArrayList<>();
        for (PlacedStructure structure : all) {
            if (!structure.type().hasOutput() || structure.building()) {
                continue;
            }
            if (structure.type().router()) {
                // every belt that starts next to the piece and points away from it is an exit
                for (BlockFace face : sides) {
                    int fx = structure.x() + face.getModX();
                    int fz = structure.z() + face.getModZ();
                    Belt first = net.belts.get(pos(fx, structure.y() + 1, fz));
                    if (first != null && leavesFrom(net, first, face)) {
                        addRoute(net, world, structure, first, face);
                        continue;
                    }
                    if (first != null) {
                        continue;
                    }
                    // flush against a hut / machine / another piece: hands straight over, no belt needed
                    PlacedStructure next = structures.atColumn(world, fx, fz);
                    if (next != null && next != structure && structures.acceptsAt(next, fx, structure.y() + 1, fz)
                            && !feedsCell(next, structure.x(), structure.z())) {
                        flush.add(new Object[]{structure, next, face});
                    }
                }
                continue;
            }
            Belt first = null;
            int[] port = structures.outputPort(structure);
            if (port == null) {
                // frameless quarry / drill rig: a belt may start on any cell next to it
                int y = structure.y() + 1;
                for (BlockFace face : sides) {
                    Belt candidate = net.belts.get(pos(structure.x() + face.getModX(), y, structure.z() + face.getModZ()));
                    if (candidate != null && candidate.dir() == face) {
                        first = candidate;
                        break;
                    }
                    if (candidate != null && first == null) {
                        first = candidate;
                    }
                }
            } else {
                first = net.belts.get(pos(port[0], port[1], port[2]));
                if (first == null) {
                    // housing raised round an old belt that started right next to the quarry
                    int[] chute = structures.chuteCell(structure);
                    first = chute == null ? null : net.belts.get(pos(chute[0], chute[1], chute[2]));
                }
            }
            if (first != null) {
                addRoute(net, world, structure, first, null);
            } else if (port != null) {
                // a belt piece set right on the chute's cell takes the goods straight from the chute
                PlacedStructure next = structures.atColumn(world, port[0], port[2]);
                if (next != null && next.type().router() && structures.acceptsAt(next, port[0], port[1], port[2])) {
                    directRoute(net, structure, next, null);
                }
            }
        }
        for (Object[] pending : flush) {
            PlacedStructure piece = (PlacedStructure) pending[0];
            PlacedStructure next = (PlacedStructure) pending[1];
            BlockFace face = (BlockFace) pending[2];
            if (flushAllowed(net, piece, next, face)) {
                directRoute(net, piece, next, face);
            }
        }
        // processors and belt pieces in chain order (sources feed first, then what they feed, ...)
        Set<UUID> seen = new HashSet<>();
        Deque<PlacedStructure> queue = new ArrayDeque<>();
        for (Route route : net.routes) {
            if (route.from().type().role() == StructureType.Role.SOURCE && passesOn(route.to())) {
                queue.add(route.to());
            }
        }
        while (!queue.isEmpty()) {
            PlacedStructure p = queue.poll();
            if (!seen.add(p.id())) {
                continue;
            }
            net.processorOrder.add(p);
            for (Route out : net.exits.getOrDefault(p.id(), List.of())) {
                if (passesOn(out.to())) {
                    queue.add(out.to());
                }
            }
        }
        for (PlacedStructure structure : all) {
            if (passesOn(structure) && seen.add(structure.id())) {
                net.processorOrder.add(structure);
            }
        }
    }

    /**
     * Does this belt beside a belt piece carry goods away from it? Straight away always. A run that starts right
     * beside it (no belt feeds that tile) also when its first tile turns: a corner right after the cut, or a side
     * belt laid off sideways, still counts. Never the belt that runs into the piece, never one passing by.
     */
    private static boolean leavesFrom(Net net, Belt first, BlockFace face) {
        if (first.dir() == face) {
            return true;
        }
        if (first.dir() == face.getOppositeFace()) {
            return false;
        }
        for (BlockFace side : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
            Belt before = net.belts.get(pos(first.x() - side.getModX(), first.y(), first.z() - side.getModZ()));
            if (before != null && before.dir() == side) {
                return false; // something feeds this tile: it is a line passing by
            }
        }
        return true;
    }

    /**
     * The sides of a belt piece where a new exit belt can start: {x, y, z, face ordinal} for every free cell
     * beside it (no belt, no building, buildable ground). The Build Tool marks them orange.
     */
    public List<int[]> freeSides(PlacedStructure piece) {
        List<int[]> out = new ArrayList<>();
        World world = piece == null || !piece.type().router() ? null : hosts.world(piece.host());
        if (world == null) {
            return out;
        }
        int y = piece.y() + 1;
        for (BlockFace face : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
            int x = piece.x() + face.getModX();
            int z = piece.z() + face.getModZ();
            if (!hosts.inBuildZone(piece.host(), x, z) || isBelt(world, x, y, z) || structures.atColumn(world, x, z) != null) {
                continue;
            }
            if (!PasteService.replaceable(world.getBlockAt(x, y, z)) || !world.getBlockAt(x, y - 1, z).getType().isSolid()) {
                continue;
            }
            out.add(new int[]{x, y, z, face.ordinal()});
        }
        return out;
    }

    /** How many exits of this belt piece reach a machine right now. */
    public int liveExits(PlacedStructure piece) {
        int live = 0;
        for (Route route : exits(piece)) {
            if (route.to() != null) {
                live++;
            }
        }
        return live;
    }

    /**
     * May a belt piece hand its goods straight to the neighbour it stands flush against? Never to one that feeds it
     * (its belt or chute ends in this piece: the goods would only go round). Two belt pieces side by side pass goods
     * one way only, along the way they face: into the neighbour's back or out of the own front, never both ways
     * (that was a ping-pong on tight builds) and never between two pieces that run side by side.
     */
    private static boolean flushAllowed(Net net, PlacedStructure piece, PlacedStructure next, BlockFace face) {
        for (Route route : net.routes) {
            if (route.from() == next && route.to() == piece) {
                return false;
            }
        }
        if (!next.type().router()) {
            return true;
        }
        BlockFace back = face.getOppositeFace();
        boolean forward = frontOf(piece) == face || frontOf(next) == face;
        boolean backward = frontOf(piece) == back || frontOf(next) == back;
        return forward && !backward;
    }

    /** Does this structure's own chute (or exit) point at that cell? (Then handing back would loop.) */
    private boolean feedsCell(PlacedStructure structure, int x, int z) {
        int[] port = structures.outputPort(structure);
        return port != null && port[0] == x && port[2] == z;
    }

    private static void directRoute(Net net, PlacedStructure from, PlacedStructure to, BlockFace face) {
        Route route = new Route(from, new ArrayList<>(), to, face);
        net.routes.add(route);
        net.routeFrom.putIfAbsent(from.id(), route);
        net.exits.computeIfAbsent(from.id(), k -> new ArrayList<>()).add(route);
    }

    private static boolean passesOn(PlacedStructure structure) {
        return structure != null && (structure.type().role() == StructureType.Role.PROCESSOR || structure.type().router());
    }

    /** Follow a belt from its first tile to the first machine it runs into (or to its dead end). */
    private void addRoute(Net net, World world, PlacedStructure structure, Belt first, BlockFace face) {
        List<Belt> path = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        PlacedStructure target = null;
        Belt current = first;
        while (current != null && path.size() < 1024 && seen.add(current.key())) {
            path.add(current);
            int nx = current.nextX();
            int nz = current.nextZ();
            PlacedStructure hit = structures.atColumn(world, nx, nz);
            if (hit != null && hit != structure && structures.acceptsAt(hit, nx, current.y(), nz)) {
                target = hit;
                break;
            }
            current = net.belts.get(current.nextKey());
        }
        Route route = new Route(structure, path, target, face);
        net.routes.add(route);
        net.routeFrom.putIfAbsent(structure.id(), route);
        net.exits.computeIfAbsent(structure.id(), k -> new ArrayList<>()).add(route);
    }

    /** The way a belt piece faces (its "front" exit). */
    public static BlockFace frontOf(PlacedStructure structure) {
        return switch (Math.floorMod(structure.rot(), 4)) {
            case 1 -> BlockFace.WEST;
            case 2 -> BlockFace.NORTH;
            case 3 -> BlockFace.EAST;
            default -> BlockFace.SOUTH;
        };
    }

    public static int rotOf(BlockFace face) {
        return switch (face) {
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
            default -> 0;
        };
    }

    /** Every exit of a producer (one for quarries and machines, up to three for belt pieces). */
    public List<Route> exits(PlacedStructure structure) {
        if (structure == null) {
            return List.of();
        }
        Net net = nets.get(structure.host().key());
        if (net == null) {
            return List.of();
        }
        if (net.routesDirty) {
            computeRoutes(structure.host(), net);
        }
        return List.copyOf(net.exits.getOrDefault(structure.id(), List.of()));
    }

    // ------------------------------------------------------------------------------------------------
    // flow
    // ------------------------------------------------------------------------------------------------

    /**
     * Port markers ("belt out" / "belt in") are building hints: with {@code logistics.markers-with-tool-only}
     * (default on) only the players this says see them (the Build Tool in hand, not in Belt mode, which draws
     * its own).
     */
    public void attachMarkerViewers(java.util.function.Predicate<Player> viewer) {
        if (plugin.getConfig().getBoolean("logistics.markers-with-tool-only", true)) {
            machineFx.attachMarkers(plugin, viewer);
        }
    }

    /** Every second: step the islands people are standing on, and animate them. */
    public void tickActive() {
        Set<String> now = new HashSet<>();
        Map<String, List<Location>> viewers = new HashMap<>();
        Map<String, List<Player>> people = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!hosts.isIslandWorld(player.getWorld())) {
                continue;
            }
            IslandHost host = hosts.at(player.getLocation());
            if (host != null && Math.abs(player.getLocation().getBlockX() - hosts.originX(host)) <= 128) {
                now.add(host.key());
                viewers.computeIfAbsent(host.key(), k -> new ArrayList<>()).add(player.getLocation());
                people.computeIfAbsent(host.key(), k -> new ArrayList<>()).add(player);
            }
        }
        for (String key : new ArrayList<>(activeHosts)) {
            if (!now.contains(key)) {
                deactivate(key);
            }
        }
        activeHosts.clear();
        activeHosts.addAll(now);
        long time = System.currentTimeMillis();
        for (String key : now) {
            IslandHost host = IslandHost.parse(key);
            if (host == null || !hosts.exists(host)) {
                continue;
            }
            prepare(host);
            step(host, time);
            animate(host);
            dressBelts(host, viewers.getOrDefault(key, List.of()));
            machineFx.people(people.getOrDefault(key, List.of()));
            dressMachines(host, viewers.getOrDefault(key, List.of()));
        }
    }

    /** Conveyor dressing near the people on this island; chevrons glide on runs that carried goods this step. */
    private void dressBelts(IslandHost host, List<Location> near) {
        Net net = nets.get(host.key());
        World world = hosts.world(host);
        if (net == null || world == null || net.belts.isEmpty()) {
            beltVisuals.clearHost(host.key());
            return;
        }
        Set<Long> flowing = new HashSet<>();
        long now = System.currentTimeMillis();
        for (Route route : net.routes) {
            boolean moving = route.to() != null && flowing(net, route, now);
            if (moving) {
                for (Belt belt : route.path) {
                    flowing.add(belt.key());
                }
            }
        }
        // where belts plug into a machine (copper hood) and where they start under a chute (orange lip)
        Set<Long> plugEnds = new HashSet<>();
        Set<Long> chuteStarts = new HashSet<>();
        for (Route route : net.routes) {
            if (route.path.isEmpty()) {
                continue;
            }
            if (route.to() != null) {
                plugEnds.add(route.path.get(route.path.size() - 1).key());
            }
            if (!route.from().type().router()) {
                chuteStarts.add(route.path.get(0).key());
            }
        }
        beltVisuals.render(host.key(), world, net.belts, net.version, near, flowing, plugEnds, chuteStarts, tickCounter);
    }

    /**
     * Is this line carrying goods right now? Quarries hand over in steps (every minion interval), so a line that
     * moved goods within the last step still counts as moving: belts glide and cargo flows between the steps
     * instead of twitching once every ten seconds.
     */
    private boolean flowing(Net net, Route route, long now) {
        if (route.moved > 0L) {
            return true;
        }
        long sent = net.sentAt.getOrDefault(route.from().id(), 0L);
        if (route.from().type().role() == StructureType.Role.PROCESSOR && now - route.from().lastWork() < flowWindow()) {
            return true;
        }
        return route.lastRes != null && now - sent < flowWindow();
    }

    /** How long a line counts as busy after goods last moved: one quarry step plus a little slack. */
    private long flowWindow() {
        return Math.max(1, plugin.getConfig().getInt("minion-interval-seconds", 10)) * 1000L + 2500L;
    }

    /** Status tags, port markers and running animations for the machines near the people on this island. */
    private void dressMachines(IslandHost host, List<Location> near) {
        World world = hosts.world(host);
        Net net = nets.get(host.key());
        if (world == null || near.isEmpty()) {
            machineFx.clearHost(host.key());
            return;
        }
        long now = System.currentTimeMillis();
        List<MachineFx.View> views = new ArrayList<>();
        Flows flows = flows(host);
        for (PlacedStructure s : structures.of(host)) {
            StructureType type = s.type();
            if (type == StructureType.PROJECT) {
                continue;
            }
            if (type == StructureType.WORKSHOP) {
                double boardY = de.aetherion.guilds.structure.Props.isProp(s.templateId())
                        ? s.y() + 1.0 + PropBodies.height(type, s.level(), s.templateId()) + 0.5 : s.maxY() + 1.2;
                // "working" = its gem turns and hums, always (the Hub is the island's heart)
                views.add(new MachineFx.View(s, s.building() ? MachineState.BUILDING : MachineState.LECTERN, hubTitle(s),
                        hubBoard(host), !s.building(), null, null, List.of(), List.of(), null, !s.building(), boardY, 0.0,
                        s.level(), null));
                continue;
            }
            MachineState state = status(s);
            int[] outCell = null;
            BlockFace outDir = null;
            List<int[]> in = new ArrayList<>();
            boolean needsOut = state == MachineState.NEEDS_BELT_OUT
                    || (type.role() == StructureType.Role.SOURCE && state == MachineState.NEEDS_BELT);
            if (needsOut) {
                if (type.router()) {
                    BlockFace front = frontOf(s);
                    outCell = new int[]{s.x() + front.getModX(), s.y() + 1, s.z() + front.getModZ()};
                    outDir = front;
                } else {
                    int[] port = structures.outputPort(s);
                    if (port != null) {
                        outCell = port;
                        int[] f = de.aetherion.guilds.template.StateRotator.rotateXZ(0, 1, s.rot());
                        outDir = f[0] > 0 ? BlockFace.EAST : f[0] < 0 ? BlockFace.WEST : f[1] > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
                    }
                }
            }
            if (state == MachineState.NEEDS_BELT_IN) {
                if (type.router()) {
                    BlockFace front = frontOf(s);
                    addIn(host, world, in, s.x() - front.getModX(), s.y() + 1, s.z() - front.getModZ(), front);
                } else {
                    int y = s.y() + 1;
                    BlockFace chuteSide = chuteSide(s);
                    for (int[] side : inputSides(s)) {
                        BlockFace into = BlockFace.values()[side[2]];
                        if (chuteSide != null && into.getOppositeFace() == chuteSide) {
                            continue; // the chute's side is the way out: no "belt in" right beside it
                        }
                        addIn(host, world, in, side[0], y, side[1], into);
                    }
                }
            }
            List<BlockFace> exitFaces = new ArrayList<>();
            if (type.router()) {
                for (Route route : exits(s)) {
                    if (route.face() != null) {
                        exitFaces.add(route.face());
                    }
                }
            }
            long sent = net == null ? 0L : net.sentAt.getOrDefault(s.id(), 0L);
            QuarryMinion digger = type == StructureType.QUARRY_HOUSING ? hosts.minion(host, s.minionId()) : null;
            boolean working = switch (type.role()) {
                case PROCESSOR -> now - s.lastWork() < flowWindow();
                // a quarry digs (wheel turns, drill pumps) until it is full, belt or not
                case SOURCE -> digger != null && digger.rawEquivalent() < digger.cap();
                case ROUTER -> now - sent < flowWindow();
                case SINK, EXPORT -> state == MachineState.RECEIVING;
                default -> false;
            };
            // world labels show the steady rate the quarries feed (from their levels), never a jumpy average;
            // what a Mill sends on is what it makes (1 for 128), so the hut behind it is never promised the raw
            double feed = flows.in().getOrDefault(s.id(), 0.0);
            double made = flows.made().getOrDefault(s.id(), 0.0);
            long used = PlacedStructure.total(s.store());
            String sub = switch (type.role()) {
                case SINK -> fillBar(used, s.capacity())
                        + (feed > 0.0 ? "\n§7▸ fed " + rate(feed)
                        + fullIn(s.capacity() - used, flows.raw().getOrDefault(s.id(), 0.0)) : "");
                case PROCESSOR -> recipeLine(s) + batchLine(s) + (feed > 0.0 ? "\n§7▸ fed " + rate(feed)
                        + (made > 0.0 ? " §8→ §fmakes " + rate(made) : "") : "");
                case ROUTER -> (type == StructureType.SORTER
                        ? (s.filter() == null ? "§8front: nothing picked" : "§8front: §f" + filterName(s.filter()))
                        : type == StructureType.OVERFLOW ? "§8front first, then sides" : "§8shares evenly")
                        + (feed > 0.0 ? "\n§7▸ " + rate(feed) + " through" : "");
                case EXPORT -> export == null ? null : export.line(s);
                default -> null;
            };
            boolean tag = type.role() != StructureType.Role.SOURCE || (digger != null && !s.frameless());
            if (type.role() == StructureType.Role.SOURCE && digger != null && tag) {
                Route out = routeFrom(s);
                long stored = digger.rawEquivalent();
                sub = "§7digs §f" + perMinute(digPerMinute(digger))
                        + (out != null && out.to() != null ? " §8→ §7" + label(out.to())
                        : stored > 0L ? " §8· §f" + GuildFormat.compact(stored) + " §7inside" : "");
            }
            double tagY = type.router() ? s.y() + (type == StructureType.SORTER ? 3.35 : 2.75)
                    : de.aetherion.guilds.structure.Props.isProp(s.templateId())
                    ? s.y() + 1.0 + PropBodies.height(type, s.level(), s.templateId()) + 0.45
                    : s.maxY() + 1.0;
            double fill = s.capacity() <= 0 ? 0.0 : Math.min(1.0, used / (double) s.capacity());
            int level = s.level();
            de.aetherion.guilds.model.QuarryType quarryType = null;
            if (type == StructureType.QUARRY_HOUSING) {
                QuarryMinion minion = hosts.minion(host, s.minionId());
                level = minion == null ? 1 : minion.level(); // the quarry's look follows the quarry's level
                quarryType = minion == null ? null : minion.quarryType(); // ...and its trade picks the skin
            }
            // a quarry's look grows with its level: its tag sits over the look it has now
            double tagAt = type == StructureType.QUARRY_HOUSING && de.aetherion.guilds.structure.Props.isProp(s.templateId())
                    ? s.y() + 1.0 + PropBodies.height(type, level, s.templateId()) + 0.45 : tagY;
            String title = "§f" + label(s) + (type == StructureType.QUARRY_HOUSING ? " §7Lv " + level : "");
            views.add(new MachineFx.View(s, state, title, sub, tag, outCell, outDir, in, exitFaces,
                    type == StructureType.SORTER ? filterIcon(s.filter()) : null, working, tagAt, fill, level, quarryType));
        }
        machineFx.render(host.key(), world, views, near, tickCounter);
    }

    // ------------------------------------------------------------------------------------------------
    // steady rates: what the quarries dig per minute (their level, the minion interval), followed down the lines
    // ------------------------------------------------------------------------------------------------

    private int intervalSeconds() {
        return Math.max(1, plugin.getConfig().getInt("minion-interval-seconds", 10));
    }

    /** A quarry's dig rate per minute (rock solid: level and interval only). */
    public long digPerMinute(QuarryMinion minion) {
        return minion == null ? 0L : Math.round(minion.quarryType().perMinute(minion.level(), intervalSeconds()) * minion.boost()
                * (1.0 + minion.bonusPct() / 100.0));
    }

    /**
     * The steady flow on an island: per machine the goods it is fed a minute ({@code in}, counted as they arrive:
     * a Compressed is one), the same in raw ({@code raw}, what fills a hut), and what a Mill or Forge sends on
     * ({@code made}).
     */
    private record Flows(Map<UUID, Double> in, Map<UUID, Double> raw, Map<UUID, Double> made,
                         Map<Route, Double> carried, boolean converts) {
    }

    /**
     * Goods per minute each machine is fed, following every quarry's dig rate down its line: splitters share it,
     * overflow gates send it front, sorters by their pick, depots pass it on, and a Mill sends on 1 for every
     * 128 it gets (a Forge 1 for 128 Compressed), so a hut behind an idle-looking Mill is never promised its raw.
     * A quarry that is full (its line backed up) feeds nothing, and a machine that takes nothing right now (still
     * being built, a full hut, a backed-up Mill) gets nothing and sends nothing on: only what really arrives counts.
     */
    public Map<UUID, Double> feedPerMinute(IslandHost host) {
        return flows(host).in();
    }

    private Flows flows(IslandHost host) {
        Flows flows = new Flows(new HashMap<>(), new HashMap<>(), new HashMap<>(), new java.util.IdentityHashMap<>(),
                AetherionItemsAccess.available());
        for (Route route : routes(host)) {
            if (route.from().type().role() != StructureType.Role.SOURCE || route.to() == null) {
                continue;
            }
            QuarryMinion minion = hosts.minion(host, route.from().minionId());
            if (minion == null || minion.rawEquivalent() >= minion.cap()) {
                continue; // full: it has stopped digging until the line takes again
            }
            carry(flows, route, flow(route.to(), digPerMinute(minion), Res.of(minion.quarryType(), Res.Form.RAW), flows, 0,
                    new HashSet<>()));
        }
        return flows;
    }

    private static void carry(Flows flows, Route route, double took) {
        if (took > 0.0) {
            flows.carried().merge(route, took, Double::sum);
        }
    }

    /**
     * Whether a machine takes goods off its belt right now: one still being built takes nothing, nor does a full hut
     * or a Mill whose input or output is full (its line waits). The steady rates follow only what really arrives.
     */
    private static boolean takes(PlacedStructure node) {
        if (node == null || node.building()) {
            return false;
        }
        return switch (node.type().role()) {
            case SINK -> PlacedStructure.total(node.store()) < node.capacity();
            case PROCESSOR, ROUTER -> PlacedStructure.total(node.input()) < node.capacity()
                    && (node.type().router() || PlacedStructure.total(node.output()) < node.capacity());
            default -> true;
        };
    }

    private static List<Route> taking(List<Route> routes) {
        List<Route> out = new ArrayList<>();
        for (Route route : routes) {
            if (takes(route.to())) {
                out.add(route);
            }
        }
        return out;
    }

    /**
     * Every line that ends in this hut or machine, with what it steadily brings ("Cobble Quarry 12/min",
     * "Mill 1 every 11 min", "Mill idle"): the storage screen names each sender instead of one total.
     */
    public List<String> feeders(PlacedStructure target) {
        List<String> out = new ArrayList<>();
        if (target == null) {
            return out;
        }
        Flows flows = flows(target.host());
        // a hut that takes nothing right now says why, instead of naming its senders idle
        String waiting = target.building() ? "§8waits, this one is still being built"
                : takes(target) ? null : "§8waits, this one is full";
        for (Route route : routes(target.host())) {
            if (route.to() != target) {
                continue;
            }
            double carried = flows.carried().getOrDefault(route, 0.0);
            out.add("§7← §f" + route.from().label() + " " + (carried > 0.0 ? "§a" + rate(carried)
                    : waiting != null ? waiting : "§8idle, nothing coming"));
        }
        return out;
    }

    /** What a Mill / Forge turns this good into (null: not its recipe, it passes straight through). */
    private static Res madeFrom(PlacedStructure processor, Res res) {
        if (res == null || !res.canUpgrade()) {
            return null;
        }
        boolean forge = processor.type() == StructureType.FORGE;
        if (res.form() == Res.Form.RAW) {
            Res once = Res.of(res.type(), Res.Form.COMPRESSED);
            return forge && once.canUpgrade() ? Res.of(res.type(), Res.Form.COMPACTED) : once;
        }
        return forge && res.form() == Res.Form.COMPRESSED ? Res.of(res.type(), Res.Form.COMPACTED) : null;
    }

    /** Follows {@code rate} of {@code res} into {@code node}; returns what it took (0 if it takes nothing now). */
    private double flow(PlacedStructure node, double rate, Res res, Flows flows, int depth, Set<UUID> path) {
        if (node == null || rate <= 0.0 || depth > 24 || !takes(node) || !path.add(node.id())) {
            return 0.0;
        }
        flows.in().merge(node.id(), rate, Double::sum);
        flows.raw().merge(node.id(), res.rawEquivalent(1L) * rate, Double::sum);
        Res out = res;
        double outRate = rate;
        if (node.type().role() == StructureType.Role.PROCESSOR) {
            Res made = flows.converts() ? madeFrom(node, res) : null; // without AetherionItems it passes all through
            if (made != null) {
                out = made;
                outRate = res.rawEquivalent(1L) * rate / made.rawEquivalent(1L);
                flows.made().merge(node.id(), outRate, Double::sum);
            }
        }
        List<Route> live = new ArrayList<>();
        for (Route route : exits(node)) {
            if (route.to() != null) {
                live.add(route);
            }
        }
        if (!live.isEmpty()) {
            if (node.type().router()) {
                List<Route> front = new ArrayList<>();
                List<Route> sides = new ArrayList<>();
                for (Route route : live) {
                    (route.front() ? front : sides).add(route);
                }
                // what one exit refuses goes to the others (spread), so share only among those that take
                List<Route> frontTaking = taking(front);
                List<Route> take = switch (node.type()) {
                    case OVERFLOW -> frontTaking.isEmpty() ? taking(sides) : frontTaking;
                    case SORTER -> node.filterMatches(res) ? frontTaking : taking(sides);
                    default -> taking(live);
                };
                for (Route route : take) {
                    carry(flows, route, flow(route.to(), rate / take.size(), res, flows, depth + 1, path));
                }
            } else if (node.type().role() == StructureType.Role.PROCESSOR || node.type() == StructureType.DEPOT) {
                carry(flows, live.get(0), flow(live.get(0).to(), outRate, out, flows, depth + 1, path));
            }
        }
        path.remove(node.id());
        return rate;
    }

    /** "12/min", or for a trickle "1 every 11 min" / "1 every 3 h" (never a rounded-away 0/min). */
    public static String rate(double perMinute) {
        if (perMinute >= 0.95) {
            return perMinute(Math.round(perMinute));
        }
        if (perMinute <= 0.0) {
            return perMinute(0L);
        }
        double minutes = 1.0 / perMinute;
        if (minutes < 90.0) {
            return "1 every " + Math.max(2L, Math.round(minutes)) + " min";
        }
        double hours = minutes / 60.0;
        return "1 every " + (hours < 10.0 ? String.format(java.util.Locale.ROOT, "%.1f", hours) : String.valueOf(Math.round(hours))) + " h";
    }

    /** " · full in 3h 20m" at the rate (in raw) it is fed. */
    private static String fullIn(long free, double rawPerMinute) {
        if (rawPerMinute <= 0.0 || free <= 0) {
            return free <= 0 ? " §c· full" : "";
        }
        long minutes = (long) (free / rawPerMinute);
        if (minutes > 60L * 24 * 30) {
            return "";
        }
        String time = minutes >= 1440 ? (minutes / 1440) + "d " + (minutes % 1440 / 60) + "h"
                : minutes >= 60 ? (minutes / 60) + "h " + (minutes % 60) + "m" : Math.max(1, minutes) + "m";
        return " §8· full in " + time;
    }

    // ------------------------------------------------------------------------------------------------
    // the Hub board (holotable over the Workshop): every line on the island at a glance
    // ------------------------------------------------------------------------------------------------

    private java.util.function.Function<IslandHost, String> hubFooter = host -> null;

    /** The board's last line (the next factory goal), supplied by the goals. */
    /** The Dock: what a belt brings it goes into the island's open contracts (DockService). */
    public interface Export {
        /** Takes up to {@code amount} of {@code res} into the open contracts; returns how many it took. */
        long accept(PlacedStructure dock, Res res, long amount);

        /** The line under the Dock's floating name ("Contract 2/4 Compressed Cobble"). */
        String line(PlacedStructure dock);
    }

    private Export export;

    public void attachExport(Export export) {
        this.export = export;
    }

    public void setHubFooter(java.util.function.Function<IslandHost, String> footer) {
        this.hubFooter = footer == null ? host -> null : footer;
    }

    public static String hubName(int level) {
        return switch (level) {
            case 2 -> "Foreman's Hall";
            case 3 -> "Grand Hub";
            default -> "Hub";
        };
    }

    private String hubTitle(PlacedStructure workshop) {
        return "§6§l✦ " + hubName(workshop.level()).toUpperCase(java.util.Locale.ROOT) + " ✦";
    }

    /** One line per quarry: where its goods end up and how that line is doing. */
    public String hubBoard(IslandHost host) {
        StringBuilder out = new StringBuilder("§7Parts, Production and your Build Tool");
        int shown = 0;
        List<Route> lines = new ArrayList<>();
        for (Route route : routes(host)) {
            if (route.from().type().role() == StructureType.Role.SOURCE) {
                lines.add(route);
            }
        }
        for (Route route : lines) {
            if (shown >= 6) {
                out.append("\n§8…and ").append(lines.size() - 6).append(" more lines");
                break;
            }
            shown++;
            MachineState state = status(route.from());
            StringBuilder chain = new StringBuilder("§f").append(label(route.from()));
            PlacedStructure at = route.to();
            Set<UUID> seen = new HashSet<>();
            int hops = 0;
            while (at != null && hops++ < 4 && seen.add(at.id())) {
                chain.append(" §8→ §7").append(label(at));
                Route next = null;
                for (Route exit : exits(at)) {
                    if (exit.to() != null) {
                        next = exit;
                        break;
                    }
                }
                at = next == null ? null : next.to();
            }
            if (route.to() == null) {
                chain.append(" §8→ §c✖");
            }
            out.append("\n").append(state.color()).append("● ").append(chain);
        }
        if (lines.isEmpty()) {
            out.append("\n§7No lines yet: quarry → belt → hut.");
        }
        String footer = hubFooter.apply(host);
        if (footer != null) {
            out.append("\n").append(footer);
        }
        return out.toString();
    }

    /**
     * The middle cell beside each side of a footprint, with the way into it: {x, z, face ordinal}. The Build
     * Tool's green pads and the "belt in" markers both use these, so they never disagree.
     */
    public static List<int[]> inputSides(PlacedStructure s) {
        int midX = Math.floorDiv(s.minX() + s.maxX(), 2);
        int midZ = Math.floorDiv(s.minZ() + s.maxZ(), 2);
        return List.of(
                new int[]{midX, s.minZ() - 1, BlockFace.SOUTH.ordinal()},
                new int[]{midX, s.maxZ() + 1, BlockFace.NORTH.ordinal()},
                new int[]{s.minX() - 1, midZ, BlockFace.EAST.ordinal()},
                new int[]{s.maxX() + 1, midZ, BlockFace.WEST.ordinal()});
    }

    /** Which side of its footprint a machine's chute leaves from (null without a chute). */
    public BlockFace chuteSide(PlacedStructure s) {
        int[] port = structures.outputPort(s);
        if (port == null) {
            return null;
        }
        if (port[0] < s.minX()) {
            return BlockFace.WEST;
        }
        if (port[0] > s.maxX()) {
            return BlockFace.EAST;
        }
        return port[2] < s.minZ() ? BlockFace.NORTH : port[2] > s.maxZ() ? BlockFace.SOUTH : null;
    }

    private void addIn(IslandHost host, World world, List<int[]> in, int x, int y, int z, BlockFace into) {
        if (!hosts.inBuildZone(host, x, z) || isBelt(world, x, y, z) || structures.atColumn(world, x, z) != null) {
            return;
        }
        if (!PasteService.replaceable(world.getBlockAt(x, y, z)) || !world.getBlockAt(x, y - 1, z).getType().isSolid()) {
            return;
        }
        in.add(new int[]{x, y, z, into.ordinal()});
    }

    /** "128 Cobblestone → 1 Compressed" (the good it works on, else the general recipe). */
    private static String recipeLine(PlacedStructure machine) {
        boolean forge = machine.type() == StructureType.FORGE;
        Res working = batchRes(machine);
        if (working == null) {
            return forge ? "§7128 Compressed §8→ §f1 Compacted" : "§7128 raw §8→ §f1 Compressed";
        }
        Res made = Res.of(working.type(), working.form().next());
        return "§7" + Res.UNIT + " " + working.display() + " §8→ §f1 " + made.display();
    }

    /** "▸ 37/128 in the hopper" while a batch fills up (nothing when the hopper is empty). */
    private static String batchLine(PlacedStructure machine) {
        Res working = batchRes(machine);
        if (working == null) {
            return "";
        }
        long have = machine.input().getOrDefault(working, 0L) % Res.UNIT;
        long ready = PlacedStructure.total(machine.output()) > 0 ? 1 : 0;
        return "\n§e▸ " + have + "§7/" + Res.UNIT + " in the hopper" + (ready > 0 ? " §8· §aout waiting" : "");
    }

    /** The good this machine presses right now: the fullest one in its hopper that it can press. */
    private static Res batchRes(PlacedStructure machine) {
        boolean forge = machine.type() == StructureType.FORGE;
        Res best = null;
        long most = 0L;
        for (Map.Entry<Res, Long> entry : machine.input().entrySet()) {
            Res res = entry.getKey();
            boolean presses = res.form() == Res.Form.RAW || (forge && res.form() == Res.Form.COMPRESSED);
            if (presses && entry.getValue() > most) {
                best = res;
                most = entry.getValue();
            }
        }
        return best;
    }

    static String fillBar(long used, long cap) {
        int pct = cap <= 0 ? 0 : (int) Math.min(100, used * 100 / cap);
        int filled = Math.min(10, pct / 10);
        String color = pct >= 100 ? "§c" : pct >= 80 ? "§e" : "§a";
        return color + "▮".repeat(filled) + "§8" + "▮".repeat(10 - filled) + " §f" + pct + "%";
    }

    /** "Coal", "anything Compressed"... */
    public static String filterName(String filter) {
        if (filter == null) {
            return "nothing";
        }
        if (filter.startsWith("type:")) {
            try {
                return de.aetherion.guilds.model.QuarryType.valueOf(filter.substring(5)).productName();
            } catch (IllegalArgumentException ignored) {
                return filter.substring(5);
            }
        }
        if (filter.startsWith("form:")) {
            return switch (filter.substring(5)) {
                case "RAW" -> "anything Raw";
                case "COMPRESSED" -> "anything Compressed";
                case "COMPACTED" -> "anything Compacted";
                default -> filter.substring(5);
            };
        }
        Res res = Res.parse(filter);
        return res == null ? filter : res.display();
    }

    public static ItemStack filterIcon(String filter) {
        if (filter == null) {
            return new ItemStack(Material.BARRIER);
        }
        if (filter.startsWith("type:")) {
            try {
                return Res.of(de.aetherion.guilds.model.QuarryType.valueOf(filter.substring(5)), Res.Form.RAW).icon();
            } catch (IllegalArgumentException ignored) {
                return new ItemStack(Material.PAPER);
            }
        }
        if (filter.startsWith("form:")) {
            try {
                return Res.of(de.aetherion.guilds.model.QuarryType.COBBLESTONE, Res.Form.valueOf(filter.substring(5))).icon();
            } catch (IllegalArgumentException ignored) {
                return new ItemStack(Material.PAPER);
            }
        }
        Res res = Res.parse(filter);
        return res == null ? new ItemStack(Material.PAPER) : res.icon();
    }

    /** Every tick: glide cargo. */
    public void tickCargo() {
        tickCounter++;
        cargo.tick();
        beltVisuals.tick(tickCounter);
        machineFx.tick(tickCounter);
    }

    /** Catch-up for everything (minute timer and shutdown). */
    public void stepAll() {
        long time = System.currentTimeMillis();
        for (IslandHost host : hosts.all()) {
            if (!activeHosts.contains(host.key())) {
                step(host, time);
            }
        }
    }

    public boolean isActive(IslandHost host) {
        return host != null && activeHosts.contains(host.key());
    }

    public void step(IslandHost host, long now) {
        Net net = nets.get(host.key());
        boolean hasMachines = false;
        for (PlacedStructure structure : structures.of(host)) {
            if (structure.type().role() == StructureType.Role.PROCESSOR || structure.type().role() == StructureType.Role.SINK
                    || structure.type().role() == StructureType.Role.EXPORT) {
                hasMachines = true;
                break;
            }
        }
        if (net == null || net.belts.isEmpty() || !hasMachines) {
            return;
        }
        if (net.routesDirty) {
            computeRoutes(host, net);
        }
        long dt = net.lastFlow <= 0L ? 1000L : Math.max(0L, Math.min(now - net.lastFlow, 7L * 24 * 3_600_000L));
        net.lastFlow = now;
        double seconds = dt / 1000.0;
        boolean itemsOk = AetherionItemsAccess.available();
        boolean changed = false;
        for (Route route : net.routes) {
            route.moved = 0L;
        }
        // 1) quarries -> their route target
        for (Route route : net.routes) {
            if (route.from().type().role() != StructureType.Role.SOURCE || route.to() == null) {
                continue;
            }
            QuarryMinion minion = hosts.minion(host, route.from().minionId());
            if (minion == null) {
                continue;
            }
            minions.catchUp(minion);
            long moved = pushMinion(minion, route, now, net);
            if (moved > 0L) {
                changed = true;
            }
        }
        // 2) processors and belt pieces in chain order: convert / decide, then push on
        for (PlacedStructure processor : net.processorOrder) {
            if (processor.type().router()) {
                if (distribute(processor, net, now)) {
                    changed = true;
                }
                continue;
            }
            if (process(processor, seconds, itemsOk, now)) {
                changed = true;
            }
            Route out = net.routeFrom.get(processor.id());
            if (out != null && out.to() != null) {
                long moved = pushBuffer(processor.output(), out, now, net);
                if (moved > 0L) {
                    changed = true;
                    net.sentAt.put(processor.id(), now);
                }
            }
        }
        // 3) depots with a belt led away from their chute pass their stock on (a buffer in the line)
        for (PlacedStructure depot : structures.of(host)) {
            if (depot.type() != StructureType.DEPOT || depot.store().isEmpty()) {
                continue;
            }
            Route out = net.routeFrom.get(depot.id());
            if (out != null && out.to() != null && out.to() != depot) {
                long moved = pushBuffer(depot.store(), out, now, net);
                if (moved > 0L) {
                    changed = true;
                    net.sentAt.put(depot.id(), now);
                }
            }
        }
        if (changed) {
            // minion storage is written by the minute save like before; structures here
            structures.markDirty();
        }
        // throughput, smoothed: what left each producer and reached each target this step
        if (seconds > 0.0 && seconds <= 5.0) {
            Map<UUID, Long> out = new HashMap<>();
            Map<UUID, Long> in = new HashMap<>();
            for (Route route : net.routes) {
                if (route.moved > 0L) {
                    out.merge(route.from().id(), route.moved, Long::sum);
                    in.merge(route.to().id(), route.moved, Long::sum);
                }
            }
            for (PlacedStructure structure : structures.of(host)) {
                UUID id = structure.id();
                net.outRate.merge(id, out.getOrDefault(id, 0L) / seconds, (old, now2) -> old * 0.93 + now2 * 0.07);
                net.inRate.merge(id, in.getOrDefault(id, 0L) / seconds, (old, now2) -> old * 0.93 + now2 * 0.07);
            }
        }
    }

    /** Goods per minute leaving this structure (smoothed over the last seconds while someone watches). */
    public long outPerMinute(PlacedStructure structure) {
        Net net = nets.get(structure.host().key());
        Double rate = net == null ? null : net.outRate.get(structure.id());
        return rate == null ? 0L : Math.round(rate * 60.0);
    }

    public long inPerMinute(PlacedStructure structure) {
        Net net = nets.get(structure.host().key());
        Double rate = net == null ? null : net.inRate.get(structure.id());
        return rate == null ? 0L : Math.round(rate * 60.0);
    }

    public static String perMinute(long value) {
        return GuildFormat.compact(value) + "/min";
    }

    private long pushMinion(QuarryMinion minion, Route route, long now, Net net) {
        long moved = 0L;
        PlacedStructure to = route.to();
        int compacted = minion.storedCompacted();
        if (compacted > 0) {
            Res res = Res.of(minion.quarryType(), Res.Form.COMPACTED);
            long accepted = accept(to, res, compacted);
            if (accepted > 0L) {
                minion.setStoredCompacted((int) (compacted - accepted));
                moved += accepted;
                route.lastRes = res;
            }
        }
        int compressed = minion.storedCompressed();
        if (compressed > 0) {
            Res res = Res.of(minion.quarryType(), Res.Form.COMPRESSED);
            long accepted = accept(to, res, compressed);
            if (accepted > 0L) {
                minion.setStoredCompressed((int) (compressed - accepted));
                moved += accepted;
                route.lastRes = res;
            }
        }
        int raw = minion.stored();
        if (raw > 0) {
            Res res = Res.of(minion.quarryType(), Res.Form.RAW);
            long accepted = accept(to, res, raw);
            if (accepted > 0L) {
                minion.setStored((int) (raw - accepted));
                moved += accepted;
                route.lastRes = res;
            }
        }
        if (moved > 0L) {
            route.moved += moved;
            net.receivedAt.put(to.id(), now);
            net.sentAt.put(route.from().id(), now);
        }
        return moved;
    }

    // ------------------------------------------------------------------------------------------------
    // belt pieces: Splitter / Overflow Gate / Sorter
    // ------------------------------------------------------------------------------------------------

    /** Hand what sits in a belt piece to its exits, by the piece's rule. */
    private boolean distribute(PlacedStructure piece, Net net, long now) {
        if (piece.input().isEmpty() || piece.building()) {
            return false;
        }
        List<Route> live = new ArrayList<>();
        for (Route route : net.exits.getOrDefault(piece.id(), List.of())) {
            if (route.to() != null) {
                live.add(route);
            }
        }
        if (live.isEmpty()) {
            return false;
        }
        List<Route> front = new ArrayList<>();
        List<Route> sides = new ArrayList<>();
        for (Route route : live) {
            (route.front() ? front : sides).add(route);
        }
        long movedTotal = 0L;
        for (Res res : new ArrayList<>(piece.input().keySet())) {
            long have = piece.input().getOrDefault(res, 0L);
            if (have <= 0L) {
                continue;
            }
            long given = switch (piece.type()) {
                case OVERFLOW -> {
                    long first = spread(piece, res, have, front, net, now);
                    yield first + spread(piece, res, have - first, sides, net, now);
                }
                case SORTER -> piece.filterMatches(res)
                        ? spread(piece, res, have, front, net, now)
                        : spread(piece, res, have, sides, net, now);
                default -> spread(piece, res, have, live, net, now);
            };
            if (given > 0L) {
                PlacedStructure.take(piece.input(), res, given);
                movedTotal += given;
            }
        }
        if (movedTotal > 0L) {
            piece.setLastWork(now);
            net.sentAt.put(piece.id(), now);
            return true;
        }
        return false;
    }

    /**
     * Even shares over the exits (the odd unit rotates, so a trickle alternates), then whatever an exit refused
     * goes to the others: one full branch never stops the rest. Returns how much left the piece.
     */
    private long spread(PlacedStructure piece, Res res, long amount, List<Route> exits, Net net, long now) {
        int n = exits.size();
        if (n == 0 || amount <= 0L) {
            return 0L;
        }
        long share = amount / n;
        long rest = amount % n;
        int start = Math.floorMod(piece.turn(), n);
        long given = 0L;
        for (int i = 0; i < n; i++) {
            Route route = exits.get((start + i) % n);
            long want = share + (i < rest ? 1L : 0L);
            given += offer(route, res, want, net, now);
        }
        piece.setTurn(start + (int) Math.max(1L, rest));
        long left = amount - given;
        for (int i = 0; i < n && left > 0L; i++) {
            long more = offer(exits.get((start + i) % n), res, left, net, now);
            given += more;
            left -= more;
        }
        return given;
    }

    private long offer(Route route, Res res, long amount, Net net, long now) {
        long accepted = accept(route.to(), res, amount);
        if (accepted > 0L) {
            route.moved += accepted;
            route.lastRes = res;
            net.receivedAt.put(route.to().id(), now);
        }
        return accepted;
    }

    private long pushBuffer(Map<Res, Long> buffer, Route route, long now, Net net) {
        long moved = 0L;
        for (Res res : new ArrayList<>(buffer.keySet())) {
            long have = buffer.getOrDefault(res, 0L);
            long accepted = accept(route.to(), res, have);
            if (accepted > 0L) {
                PlacedStructure.take(buffer, res, accepted);
                moved += accepted;
                route.lastRes = res;
            }
        }
        if (moved > 0L) {
            route.moved += moved;
            net.receivedAt.put(route.to().id(), now);
        }
        return moved;
    }

    /** How much of {@code amount} the target takes (and takes it). */
    private long accept(PlacedStructure target, Res res, long amount) {
        if (amount <= 0L || target == null || target.building()) {
            return 0L;
        }
        if (target.type().role() == StructureType.Role.EXPORT) {
            return export == null ? 0L : Math.max(0L, export.accept(target, res, amount));
        }
        Map<Res, Long> into = target.type().role() == StructureType.Role.SINK ? target.store() : target.input();
        long free = target.capacity() - PlacedStructure.total(into);
        if (free <= 0L) {
            return 0L;
        }
        long unit = res.rawEquivalent(1L);
        long fits = free / unit;
        long accepted = Math.min(amount, fits);
        if (accepted > 0L) {
            PlacedStructure.add(into, res, accepted);
        }
        return accepted;
    }

    private boolean process(PlacedStructure processor, double seconds, boolean itemsOk, long now) {
        if (processor.input().isEmpty()) {
            return false;
        }
        if (PlacedStructure.total(processor.output()) >= processor.capacity()) {
            return false; // nowhere to put it: back-pressure up the belt
        }
        // the Grand Hub drives every mill and forge on the island at double speed
        double rawPerStep = processor.ratePerSecond() * seconds * (structures.hubLevel(processor.host()) >= 3 ? 2.0 : 1.0);
        boolean forge = processor.type() == StructureType.FORGE;
        boolean worked = false;
        for (int pass = 0; pass < 2; pass++) {
            for (Res res : new ArrayList<>(processor.input().keySet())) {
                long have = processor.input().getOrDefault(res, 0L);
                if (have <= 0L) {
                    continue;
                }
                boolean converts = itemsOk && res.canUpgrade()
                        && (res.form() == Res.Form.RAW || (forge && res.form() == Res.Form.COMPRESSED));
                if (!converts) {
                    // not this machine's recipe (or no AetherionItems): pass it straight through
                    PlacedStructure.take(processor.input(), res, have);
                    PlacedStructure.add(processor.output(), res, have);
                    worked = true;
                    continue;
                }
                long unit = res.rawEquivalent(1L);
                long speed = Math.max(1L, (long) (rawPerStep / (unit * Res.UNIT)));
                long packs = Math.min(have / Res.UNIT, speed);
                if (packs <= 0L) {
                    continue;
                }
                PlacedStructure.take(processor.input(), res, packs * Res.UNIT);
                Res made = Res.of(res.type(), res.form().next());
                boolean pressAgain = forge && made.form() == Res.Form.COMPRESSED && made.canUpgrade();
                PlacedStructure.add(pressAgain ? processor.input() : processor.output(), made, packs);
                worked = true;
            }
        }
        // leftovers under 128 wait in the input for the next batch (collectable from the machine menu)
        if (worked) {
            processor.setLastWork(now);
        }
        return worked;
    }

    // ------------------------------------------------------------------------------------------------
    // visuals
    // ------------------------------------------------------------------------------------------------

    private void animate(IslandHost host) {
        Net net = nets.get(host.key());
        World world = hosts.world(host);
        if (net == null || world == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Route route : net.routes) {
            if (route.to() == null || route.path.isEmpty()) {
                continue;
            }
            if (!flowing(net, route, now) || tickCounter - route.lastSpawn < 16) {
                continue;
            }
            route.lastSpawn = tickCounter;
            Res res = route.lastRes;
            if (res == null) {
                continue;
            }
            // a busy line looks busy: more goods per second, more cargo on it (evenly spaced, still capped)
            long rate = route.moved;
            int pieces = rate >= 256 ? 3 : rate >= 32 ? 2 : 1;
            List<Location> points = points(world, route);
            for (int i = 0; i < pieces; i++) {
                cargo.spawnLater(host.key(), points, res.icon(), i * (20 / pieces));
            }
        }
        for (PlacedStructure structure : structures.of(host)) {
            animateMachine(world, net, structure, now);
        }
    }

    private List<Location> points(World world, Route route) {
        List<Location> points = new ArrayList<>();
        Location chute = structures.chute(route.from());
        if (chute != null) {
            points.add(chute);
        }
        for (Belt belt : route.path) {
            points.add(new Location(world, belt.x() + 0.5, belt.y() + CARGO_Y, belt.z() + 0.5));
        }
        Belt last = route.path.get(route.path.size() - 1);
        points.add(new Location(world, last.nextX() + 0.5, last.y() + CARGO_Y + 0.15, last.nextZ() + 0.5));
        return points;
    }

    private void animateMachine(World world, Net net, PlacedStructure structure, long now) {
        if (structure.building()) {
            return;
        }
        switch (structure.type()) {
            case QUARRY_HOUSING -> {
                if (structure.frameless()) {
                    return;
                }
                Route route = net.routeFrom.get(structure.id());
                boolean flowing = route != null && route.to() != null && route.moved > 0L;
                if (!flowing) {
                    return;
                }
                if (!"st_quarry_housing".equals(structure.templateId())) {
                    // the chute spits what the quarry dug onto the belt, harder the higher it's grown
                    QuarryMinion minion = hosts.minion(structure.host(), structure.minionId());
                    Location spout = structures.chute(structure);
                    if (minion != null && spout != null) {
                        int tier = PropBodies.quarryTier(minion.level());
                        de.aetherion.core.api.Vfx.puff(spout.clone().add(0, 0.3, 0), Particle.ITEM, 3 + tier * 3, Math.max(0.12, 0.12), new ItemStack(minion.quarryType().product()));
                        de.aetherion.core.api.Vfx.puff(spout.clone().add(0, 0.4, 0), Particle.SMOKE, 2, Math.max(0.1, 0.1), null);
                        if (tier >= 3) {
                            de.aetherion.core.api.Vfx.puff(spout.clone().add(0, 0.5, 0), Particle.WAX_OFF, 4, Math.max(0.2, 0.2), null);
                        }
                        world.playSound(spout, Sound.BLOCK_GRAVEL_FALL, 0.35f, 0.8f + tier * 0.1f);
                    }
                    return;
                }
                boolean up = (tickCounter / 20L) % 2L == 0L;
                Location at = new Location(world, structure.x() + 0.5, structure.y() + (up ? 3.9 : 3.2),
                        structure.z() + 0.5);
                ItemDisplay bucket = fx(world, structure.id(), at, new ItemStack(Material.BARREL), 0.45f, 0.45f);
                if (bucket != null) {
                    bucket.setTeleportDuration(20);
                    bucket.teleport(at);
                }
            }
            case STORAGE_HUT, DEPOT -> {
                Long received = net.receivedAt.get(structure.id());
                if (received != null && now - received < 1500L) {
                    world.spawnParticle(Particle.WAX_ON, structure.centerX(), structure.y() + 1.6, structure.centerZ(),
                            3, 0.8, 0.4, 0.8, 0);
                }
            }
            default -> {
            }
        }
    }

    private static UUID twin(UUID id) {
        return new UUID(id.getMostSignificantBits() ^ 0x5A5A5A5AL, id.getLeastSignificantBits());
    }

    private void spin(ItemDisplay stone, boolean working, int way, float width, float height) {
        if (stone == null || !working) {
            return;
        }
        float angle = (float) Math.toRadians(way * ((tickCounter / 20L % 4L) * 90.0 + 90.0));
        stone.setInterpolationDelay(0);
        stone.setInterpolationDuration(20);
        stone.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(angle, 0f, 1f, 0f),
                new Vector3f(width, height, width), new AxisAngle4f()));
    }

    private ItemDisplay fx(World world, UUID key, Location at, ItemStack item, float width, float height) {
        UUID entityId = fxEntities.get(key);
        Entity existing = entityId == null ? null : Bukkit.getEntity(entityId);
        if (existing instanceof ItemDisplay display && display.isValid()) {
            return display;
        }
        if (!world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return null;
        }
        ItemDisplay display = world.spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(width, height, width),
                    new AxisAngle4f()));
            d.setViewRange(0.6f);
            d.setPersistent(false);
            d.addScoreboardTag(FX_TAG);
        });
        fxEntities.put(key, display.getUniqueId());
        return display;
    }

    private void deactivate(String hostKey) {
        cargo.clearHost(hostKey);
        beltVisuals.clearHost(hostKey);
        machineFx.clearHost(hostKey);
        IslandHost host = IslandHost.parse(hostKey);
        if (host == null) {
            return;
        }
        for (PlacedStructure structure : structures.of(host)) {
            for (UUID key : new UUID[]{structure.id(), twin(structure.id())}) {
                UUID entityId = fxEntities.remove(key);
                Entity entity = entityId == null ? null : Bukkit.getEntity(entityId);
                if (entity != null) {
                    entity.remove();
                }
            }
        }
    }

    public void clearVisuals() {
        cargo.clearAll();
        beltVisuals.clearAll();
        machineFx.clearAll();
        for (UUID entityId : fxEntities.values()) {
            Entity entity = Bukkit.getEntity(entityId);
            if (entity != null) {
                entity.remove();
            }
        }
        fxEntities.clear();
        activeHosts.clear();
    }

    public void purgeLeftovers() {
        CargoVisuals.purgeLeftovers(hosts.personalService().world());
        CargoVisuals.purgeLeftovers(hosts.guildIslands().world());
    }

    public int cargoCount() {
        return cargo.size();
    }

    public int conveyorEntities() {
        return beltVisuals.entityCount();
    }

    public int machineFxEntities() {
        return machineFx.entityCount();
    }

    // ------------------------------------------------------------------------------------------------
    // status: one word per machine (tags, menus, island bar)
    // ------------------------------------------------------------------------------------------------

    public MachineState status(PlacedStructure structure) {
        if (structure == null) {
            return MachineState.IDLE;
        }
        if (structure.building()) {
            return MachineState.BUILDING;
        }
        Net net = nets.get(structure.host().key());
        long now = System.currentTimeMillis();
        long sent = net == null ? 0L : net.sentAt.getOrDefault(structure.id(), 0L);
        long got = net == null ? 0L : net.receivedAt.getOrDefault(structure.id(), 0L);
        StructureType type = structure.type();
        switch (type.role()) {
            case SOURCE -> {
                QuarryMinion minion = hosts.minion(structure.host(), structure.minionId());
                Route route = routeFrom(structure);
                boolean full = minion != null && minion.rawEquivalent() >= minion.cap();
                if (route == null) {
                    return full ? MachineState.FULL : MachineState.NEEDS_BELT;
                }
                if (route.deadEnd()) {
                    return MachineState.DEAD_END;
                }
                return full && now - sent > flowWindow() ? MachineState.BACKED_UP : MachineState.RUNNING;
            }
            case PROCESSOR -> {
                Route out = routeFrom(structure);
                if (out == null) {
                    return MachineState.NEEDS_BELT_OUT;
                }
                if (out.deadEnd()) {
                    return MachineState.DEAD_END;
                }
                if (PlacedStructure.total(structure.output()) >= structure.capacity()) {
                    return MachineState.BACKED_UP;
                }
                if (now - structure.lastWork() < flowWindow()) {
                    return MachineState.RUNNING;
                }
                if (feeding(structure) == 0) {
                    return MachineState.NEEDS_BELT_IN;
                }
                return structure.input().isEmpty() ? MachineState.WAITING : MachineState.BATCHING;
            }
            case SINK -> {
                if (PlacedStructure.total(structure.store()) >= structure.capacity()) {
                    return MachineState.FULL;
                }
                if (now - got < flowWindow()) {
                    return MachineState.RECEIVING;
                }
                return feeding(structure) == 0 ? MachineState.NEEDS_BELT_IN : MachineState.WAITING;
            }
            case ROUTER -> {
                if (type == StructureType.SORTER && structure.filter() == null) {
                    return MachineState.PICK_FILTER;
                }
                List<Route> exits = exits(structure);
                boolean anyLive = false;
                boolean anyDead = false;
                for (Route route : exits) {
                    anyLive |= route.to() != null;
                    anyDead |= route.to() == null;
                }
                if (!anyLive) {
                    return exits.isEmpty() ? MachineState.NEEDS_BELT_OUT : MachineState.DEAD_END;
                }
                if (now - sent < flowWindow()) {
                    return MachineState.RUNNING;
                }
                if (feeding(structure) == 0) {
                    return MachineState.NEEDS_BELT_IN;
                }
                if (!structure.input().isEmpty()) {
                    return MachineState.BACKED_UP;
                }
                return anyDead ? MachineState.DEAD_END : MachineState.WAITING;
            }
            case EXPORT -> {
                return now - got < flowWindow() ? MachineState.RECEIVING : MachineState.IDLE;
            }
            default -> {
                return MachineState.IDLE;
            }
        }
    }

    /** The worst thing on an island right now (for the island bar), or null when all is well. */
    public String worstProblem(IslandHost host) {
        String best = null;
        int rank = Integer.MAX_VALUE;
        for (PlacedStructure structure : structures.of(host)) {
            if (structure.type() == StructureType.PROJECT || structure.type() == StructureType.WORKSHOP) {
                continue;
            }
            MachineState state = status(structure);
            if (!state.problem()) {
                continue;
            }
            int r = switch (state) {
                case FULL -> 0;
                case DEAD_END -> 1;
                case BACKED_UP -> 2;
                case PICK_FILTER -> 3;
                case NEEDS_BELT_OUT -> 4;
                case NEEDS_BELT -> 5;
                default -> 6;
            };
            if (r < rank) {
                rank = r;
                best = label(structure) + ": " + state.word();
            }
        }
        return best;
    }

    /** "Cobble Quarry" for housings, the building's name otherwise. */
    public String label(PlacedStructure structure) {
        if (structure.type() == StructureType.QUARRY_HOUSING) {
            QuarryMinion minion = hosts.minion(structure.host(), structure.minionId());
            return minion == null ? "Quarry" : minion.quarryType().display();
        }
        return structure.label();
    }

    // ------------------------------------------------------------------------------------------------
    // belt pieces: placing (on a free cell, or straight onto a belt to cut it)
    // ------------------------------------------------------------------------------------------------

    /** Why a belt piece can't go into this cell, or null. A belt of this island in the cell is fine (cut in). */
    public String pieceProblem(IslandHost host, World world, int x, int y, int z) {
        if (!hosts.inBuildZone(host, x, z)) {
            return "outside your land";
        }
        PlacedStructure there = structures.atColumn(world, x, z);
        if (there != null && !(there.type() == StructureType.QUARRY_HOUSING && there.frameless())) {
            return "inside your " + there.label();
        }
        Belt belt = belt(world, x, y, z);
        if (belt != null) {
            return null;
        }
        Block cell = world.getBlockAt(x, y, z);
        if (!PasteService.replaceable(cell)) {
            return "a block is in the way";
        }
        if (!cell.getRelative(BlockFace.DOWN).getType().isSolid() || isBelt(world, x, y - 1, z)) {
            return "needs solid ground";
        }
        return null;
    }

    public PlacedStructure placePiece(Player player, IslandHost host, StructureType type, int x, int y, int z,
                                      BlockFace facing) {
        World world = hosts.world(host);
        if (world == null || !type.router()) {
            return null;
        }
        String blocked = structures.blockedReason(player, host, type);
        if (blocked != null) {
            player.sendMessage("§c" + blocked);
            return null;
        }
        String problem = pieceProblem(host, world, x, y, z);
        if (problem != null) {
            player.sendMessage("§cCan't set it there: " + problem + ".");
            return null;
        }
        List<de.aetherion.guilds.structure.BuildCosts.Line> bill = structures.buildCost(host, type);
        if (!structures.pay(player, host, bill)) {
            return null;
        }
        String price = de.aetherion.guilds.structure.BuildCosts.describe(bill);
        Belt cut = belt(world, x, y, z);
        BlockFace front = cut != null ? cut.dir() : facing;
        if (cut != null) {
            // cut into the line: the tile under it goes (refunded), the belt before now feeds the piece
            Net net = nets.get(host.key());
            if (net != null) {
                net.belts.remove(cut.key());
                Map<Long, String> index = worldIndex.get(world.getName());
                if (index != null) {
                    index.remove(cut.key());
                }
                net.version++;
                net.routesDirty = true;
                dirty = true;
            }
            world.getBlockAt(x, y, z).setType(Material.AIR, false);
            structures.giveGoods(player, host, de.aetherion.guilds.structure.BuildCosts.COBBLE,
                    de.aetherion.guilds.structure.BuildCosts.BELT_COBBLE);
        }
        structures.milestone(host, "first_piece");
        PlacedStructure piece = structures.registerRouter(host, type, x, y - 1, z, rotOf(front));
        if (piece == null) {
            return null;
        }
        markDirty(host);
        Location at = new Location(world, x + 0.5, y + 0.5, z + 0.5);
        world.playSound(at, Sound.BLOCK_COPPER_GRATE_PLACE, 1f, 0.9f);
        world.playSound(at, Sound.BLOCK_CHAIN_PLACE, 0.7f, 1.3f);
        de.aetherion.core.api.Vfx.puff(at, Particle.WAX_OFF, 10, Math.max(0.35, 0.35), null);
        player.sendMessage("§a" + type.display() + " set down §8(" + price + ")§a. §7" + switch (type) {
            case SORTER -> "Right-click it to pick what goes out the front.";
            case OVERFLOW -> "Front belt first, sides take the spill.";
            default -> "Every belt leading away from it gets an equal share.";
        });
        int live = liveExits(piece);
        if (live < 2) {
            // the piece does nothing new until a second belt leaves it: say so plainly, the tool turns to Belt
            player.sendMessage(cut != null
                    ? "§6➜ §7It sits in your line now. §fNext: §7a second belt from one of its §6orange sides §7into a hut or machine."
                    : "§6➜ §fNext: §7a belt into its back, then belts away from its §6orange sides §7into huts or machines.");
        }
        return piece;
    }

    // ------------------------------------------------------------------------------------------------
    // text for menus / nametags
    // ------------------------------------------------------------------------------------------------

    public String summary(PlacedStructure structure) {
        if (structure.type().router()) {
            List<Route> exits = exits(structure);
            int live = 0;
            for (Route route : exits) {
                if (route.to() != null) {
                    live++;
                }
            }
            if (exits.isEmpty()) {
                return "§8No belt leads away from it yet.";
            }
            return (live == exits.size() ? "§a→ " : "§e→ ") + live + "/" + exits.size() + " exit"
                    + (exits.size() == 1 ? "" : "s") + " reach a machine";
        }
        Route route = routeFrom(structure);
        if (route == null) {
            if (!structure.type().hasOutput() || structure.type().role() == StructureType.Role.SINK) {
                int in = feeding(structure);
                return in > 0 ? "§a← fed by " + in + " belt" + (in == 1 ? "" : "s") : "§8no belts in";
            }
            return structures.outputPort(structure) == null
                    ? "§8No belt next to the quarry yet."
                    : "§8No belt at the chute yet.";
        }
        if (route.deadEnd()) {
            return "§c→ belt ends nowhere §8(" + route.length() + " tiles)";
        }
        return "§a→ " + route.to().label() + " §8(" + route.length() + " tile" + (route.length() == 1 ? "" : "s") + ")";
    }

    public String nametagSuffix(QuarryMinion minion) {
        PlacedStructure housing = structures.housingOfMinion(minion.id());
        if (housing == null) {
            return "";
        }
        Route route = routeFrom(housing);
        if (route == null) {
            return minion.rawEquivalent() >= minion.cap() ? " §8· §c■ full §6○ belt its chute"
                    : " §8· §f" + perMinute(digPerMinute(minion)) + " §6○ belt its chute";
        }
        if (route.deadEnd()) {
            return " §c✖ belt leads nowhere";
        }
        MachineState state = status(housing);
        return (state == MachineState.BACKED_UP ? " §e■ backed up" : " §a●") + " §8→ §7" + route.to().label()
                + " §8(" + perMinute(digPerMinute(minion)) + ")";
    }

    public Collection<Belt> belts(IslandHost host) {
        Net net = nets.get(host.key());
        return net == null ? List.of() : List.copyOf(net.belts.values());
    }

    // ------------------------------------------------------------------------------------------------
    // persistence
    // ------------------------------------------------------------------------------------------------

    public void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    private de.aetherion.guilds.island.IslandFiles files;
    private final Set<String> savedHosts = new HashSet<>();

    /** Saves go into one file per island (section {@code belts}). */
    public void attachFiles(de.aetherion.guilds.island.IslandFiles files) {
        this.files = files;
    }

    public void save() {
        if (files == null) {
            return;
        }
        Set<String> keys = new HashSet<>(nets.keySet());
        keys.addAll(savedHosts);
        for (String hostKey : keys) {
            ConfigurationSection section = files.replace(hostKey, "belts");
            Net net = nets.get(hostKey);
            if (net == null) {
                continue;
            }
            List<String> belts = new ArrayList<>(net.belts.size());
            for (Belt belt : net.belts.values()) {
                belts.add(belt.serialize());
            }
            section.set("last-flow", net.lastFlow);
            section.set("tiles", belts);
            section.set("first-chain-free-used", net.bootUsed > 0 ? net.bootUsed : null);
            section.set("free-held", net.bootHeld + net.tourHeld > 0 ? net.bootHeld + "," + net.tourHeld : null);
        }
        savedHosts.clear();
        savedHosts.addAll(nets.keySet());
        files.flush();
        dirty = false;
    }

    public void load() {
        int loaded = 0;
        if (files.splitting()) {
            YamlConfiguration old = files.legacy("island_logistics.yml");
            ConfigurationSection root = old == null ? null : old.getConfigurationSection("hosts");
            if (root != null) {
                for (String hostKey : root.getKeys(false)) {
                    ConfigurationSection old0 = root.getConfigurationSection(hostKey);
                    IslandHost parsed = IslandHost.parse(hostKey);
                    if (old0 != null && parsed != null && hosts.world(parsed) == null) {
                        // world not loaded during the split: carry its belts over as they are (never lost)
                        ConfigurationSection into = files.replace(hostKey, "belts");
                        into.set("last-flow", old0.getLong("last-flow", 0L));
                        into.set("tiles", old0.getStringList("belts"));
                        plugin.getLogger().warning("Island " + hostKey + ": world not loaded during the split;"
                                + " its belts were copied over unread.");
                        continue;
                    }
                    loaded += readHost(hostKey, old0, "belts");
                }
            }
            save();
        } else {
            for (String hostKey : files.keys()) {
                loaded += readHost(hostKey, files.doc(hostKey).getConfigurationSection("belts"), "tiles");
            }
        }
        savedHosts.addAll(nets.keySet());
        plugin.getLogger().info("Island highlight: loaded " + loaded + " belt tiles.");
    }

    private int readHost(String hostKey, ConfigurationSection section, String listKey) {
        IslandHost host = IslandHost.parse(hostKey);
        if (host == null || section == null) {
            return 0;
        }
        World world = hosts.world(host);
        if (world == null) {
            plugin.getLogger().warning("Island " + hostKey + ": its world isn't loaded; belts kept on disk, not shown.");
            return 0;
        }
        Net net = net(host);
        net.lastFlow = section.getLong("last-flow", 0L);
        net.bootUsed = Math.max(0, section.getInt("first-chain-free-used", 0));
        String held = section.getString("free-held", "");
        if (held != null && held.contains(",")) {
            try {
                net.bootHeld = Math.max(0, Integer.parseInt(held.substring(0, held.indexOf(',')).trim()));
                net.tourHeld = Math.max(0, Integer.parseInt(held.substring(held.indexOf(',') + 1).trim()));
            } catch (NumberFormatException ignored) {
                // a hand-edited value: free tiles then refund cobble like any other
            }
        }
        Map<Long, String> index = worldIndex.computeIfAbsent(world.getName(), k -> new HashMap<>());
        int loaded = 0;
        for (String raw : section.getStringList(listKey)) {
            Belt belt = Belt.parse(raw);
            if (belt == null) {
                plugin.getLogger().warning("Island " + hostKey + ": skipped a broken belt tile '" + raw + "'.");
                continue;
            }
            net.belts.put(belt.key(), belt);
            index.put(belt.key(), host.key());
            loaded++;
        }
        return loaded;
    }
}
