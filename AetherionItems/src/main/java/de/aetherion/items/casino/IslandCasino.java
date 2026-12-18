package de.aetherion.items.casino;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.world.IslandFile;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lucky Vince's machines on the main island, placed from the island's own {@code island.json} (round islewalk).
 * Robb, 2026-12-18: "Bei lucky vince, bro, das haus, das soll ein casino sein. er is ein casino inhaber xD ...
 * ebenso auch slots, roulette wieder zurück!" The island swap had taken the machines staff had set with the DEV
 * anchors; the generator now writes where each one stands:
 * <pre>
 * "casino": [ {"id": "slots_1", "kind": "slots", "cell": [x, y, z], "facing": "north"}, ... ]
 * </pre>
 * {@code cell} is the machine's origin cell as the DEV anchor would place it (the free cell standing on the floor),
 * {@code facing} the way the machine's front looks (toward its player).
 *
 * <p>When the plugin starts, when a world loads and when a spot's chunks load, the spot's machine is checked: one
 * click box at the cell, the right kind, the right facing and every piece it was built with. Anything else is taken
 * away and the machine built new, so restarts, chunk loads and a lost piece never leave two machines or half of one.
 * Every piece carries {@code island:<spot id>} as its machine id (machines the DEV anchors place keep a random id and
 * are never touched here); a piece whose spot left the file, or stands far from its spot's cell, goes when its chunk
 * loads. The games themselves are the anchors' ({@link CasinoCabinet}, {@link RouletteCabinet}, {@link CasinoGames}).
 */
public final class IslandCasino implements Listener {

    /** What a spot holds. */
    enum Kind {
        SLOTS, ROULETTE;

        static Kind of(String name) {
            if (name == null) {
                return null;
            }
            return switch (name.toLowerCase(Locale.ROOT)) {
                case "slots", "slot" -> SLOTS;
                case "roulette" -> ROULETTE;
                default -> null;
            };
        }
    }

    /** One machine of the file: its id, kind, origin cell and the way its front looks. */
    record Spot(String id, Kind kind, int x, int y, int z, BlockFace facing) {
        String machineId() {
            return CasinoProps.ISLAND + id;
        }
    }

    /** The file's machines, in its order, and what was refused (one line each). */
    record Parsed(List<Spot> spots, List<String> problems) {
    }

    /** How often the spots near players are looked at again (a piece someone took away comes back), ticks. */
    private static final long CHECK_TICKS = 600L;
    /** A piece of a spot's machine standing farther than this from the spot's cell belongs to an old place. */
    private static final double STRAY = 3.0;

    private static volatile IslandCasino instance;

    private final JavaPlugin plugin;
    /** Per world name: the spots by id. */
    private final Map<String, Map<String, Spot>> spots = new ConcurrentHashMap<>();
    /** Spots whose cell was found blocked: said once per start, not every check. */
    private final Set<String> blockedSaid = ConcurrentHashMap.newKeySet();

    private IslandCasino(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Once at enable: reads every loaded world's file, then checks the spots whose chunks are loaded. */
    public static IslandCasino start(JavaPlugin plugin) {
        IslandCasino casino = new IslandCasino(plugin);
        instance = casino;
        plugin.getServer().getPluginManager().registerEvents(casino, plugin);
        for (World world : Bukkit.getWorlds()) {
            casino.load(world);
        }
        // one tick in: the worlds' first chunks have their entities by then
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (World world : Bukkit.getWorlds()) {
                casino.sweepWorld(world);
            }
        });
        plugin.getServer().getScheduler().runTaskTimer(plugin, casino::checkAll, CHECK_TICKS, CHECK_TICKS);
        return casino;
    }

    /** True when {@code entity} is a piece of a machine the island's file places. */
    public static boolean isIslandMachine(Entity entity) {
        return CasinoProps.islandSpot(entity) != null;
    }

    // ── the file ────────────────────────────────────────────────────────────

    /** The {@code casino} section of an island.json: every good spot, and a line for each refused one. */
    static Parsed parse(JsonObject root) {
        List<Spot> out = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        JsonArray section = IslandFile.section(root, "casino");
        if (section == null) {
            if (root != null && root.has("casino") && !root.get("casino").isJsonNull()) {
                problems.add("casino: not a list, nothing placed");
            }
            return new Parsed(out, problems);
        }
        Set<String> ids = new HashSet<>();
        Set<String> cells = new HashSet<>();
        int index = 0;
        for (JsonElement element : section) {
            String where = "casino[" + index++ + "]";
            if (!element.isJsonObject()) {
                problems.add(where + ": not an object");
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            String id = IslandFile.text(entry, "id");
            if (id == null || id.isEmpty() || !id.matches("[A-Za-z0-9_.-]{1,48}")) {
                problems.add(where + ": id missing or not [A-Za-z0-9_.-], at most 48");
                continue;
            }
            where = "casino '" + id + "'";
            if (!ids.add(id)) {
                problems.add(where + ": the id is there twice, the first one counts");
                continue;
            }
            Kind kind = Kind.of(IslandFile.text(entry, "kind"));
            if (kind == null) {
                problems.add(where + ": kind is not slots or roulette");
                continue;
            }
            double[] cell = IslandFile.point(entry, "cell");
            if (cell == null) {
                problems.add(where + ": cell is not [x, y, z]");
                continue;
            }
            BlockFace facing = facing(IslandFile.text(entry, "facing"));
            if (facing == null) {
                problems.add(where + ": facing is not north, south, east or west");
                continue;
            }
            int x = (int) Math.floor(cell[0]);
            int y = (int) Math.floor(cell[1]);
            int z = (int) Math.floor(cell[2]);
            if (!cells.add(x + "," + y + "," + z)) {
                problems.add(where + ": another machine stands on " + x + " " + y + " " + z + " already");
                continue;
            }
            out.add(new Spot(id, kind, x, y, z, facing));
        }
        return new Parsed(out, problems);
    }

    static BlockFace facing(String name) {
        if (name == null) {
            return null;
        }
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "north" -> BlockFace.NORTH;
            case "south" -> BlockFace.SOUTH;
            case "east" -> BlockFace.EAST;
            case "west" -> BlockFace.WEST;
            default -> null;
        };
    }

    private void load(World world) {
        JsonObject root = IslandFile.read(world, plugin.getLogger());
        if (root == null) {
            spots.remove(world.getName());
            return;
        }
        Parsed parsed = parse(root);
        Map<String, Spot> byId = new LinkedHashMap<>();
        int slots = 0;
        for (Spot spot : parsed.spots()) {
            byId.put(spot.id(), spot);
            if (spot.kind() == Kind.SLOTS) {
                slots++;
            }
        }
        spots.put(world.getName(), byId);
        if (byId.isEmpty() && parsed.problems().isEmpty()) {
            return;
        }
        plugin.getLogger().info("[Proof] Island casino: " + byId.size() + " machines in '" + world.getName()
                + "' (" + slots + " slots, " + (byId.size() - slots) + " roulette)"
                + (parsed.problems().isEmpty() ? "." : "; refused: " + String.join("; ", parsed.problems())));
    }

    // ── keeping them ────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldLoad(WorldLoadEvent event) {
        load(event.getWorld());
        plugin.getServer().getScheduler().runTask(plugin, () -> sweepWorld(event.getWorld()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldUnload(WorldUnloadEvent event) {
        spots.remove(event.getWorld().getName());
    }

    /** A chunk's pieces of machines that left the file (or moved) go; a spot in or beside it is checked. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        World world = event.getWorld();
        Map<String, Spot> here = spots.getOrDefault(world.getName(), Map.of());
        for (Entity entity : event.getEntities()) {
            if (stray(entity, here)) {
                takeAway(entity);
            }
        }
        if (here.isEmpty()) {
            return;
        }
        int cx = event.getChunk().getX();
        int cz = event.getChunk().getZ();
        List<Spot> touched = new ArrayList<>();
        for (Spot spot : here.values()) {
            if (Math.abs((spot.x() >> 4) - cx) <= 1 && Math.abs((spot.z() >> 4) - cz) <= 1) {
                touched.add(spot);
            }
        }
        if (!touched.isEmpty()) {
            // a tick later, when the neighbour chunks that loaded with this one have their entities too
            plugin.getServer().getScheduler().runTask(plugin, () -> touched.forEach(spot -> ensure(world, spot)));
        }
    }

    private void checkAll() {
        for (World world : Bukkit.getWorlds()) {
            Map<String, Spot> here = spots.get(world.getName());
            if (here == null || here.isEmpty() || world.getPlayers().isEmpty()) {
                continue;
            }
            for (Spot spot : here.values()) {
                ensure(world, spot);
            }
        }
    }

    /** Start and world load: strays among the loaded pieces go, then every loaded spot is checked. */
    private void sweepWorld(World world) {
        Map<String, Spot> here = spots.getOrDefault(world.getName(), Map.of());
        int removed = 0;
        for (Entity entity : List.copyOf(world.getEntitiesByClass(Interaction.class))) {
            if (stray(entity, here)) {
                takeAway(entity);
                removed++;
            }
        }
        for (Entity entity : List.copyOf(world.getEntitiesByClass(Display.class))) {
            if (stray(entity, here)) {
                takeAway(entity);
                removed++;
            }
        }
        if (removed > 0) {
            plugin.getLogger().info("[Proof] Island casino: " + removed + " pieces of machines no longer in '"
                    + world.getName() + "'s island.json taken away.");
        }
        for (Spot spot : here.values()) {
            ensure(world, spot);
        }
    }

    /** An island machine's piece whose spot is not in the file, or that stands away from its spot's cell. */
    private static boolean stray(Entity entity, Map<String, Spot> here) {
        String spotId = CasinoProps.islandSpot(entity);
        if (spotId == null) {
            return false;
        }
        Spot spot = here.get(spotId);
        if (spot == null) {
            return true;
        }
        Location at = entity.getLocation();
        return away(at.getX() - (spot.x() + 0.5), at.getY() - spot.y(), at.getZ() - (spot.z() + 0.5));
    }

    /**
     * A piece this far from its spot's cell (measured from the cell's middle at floor height) stands at an old place:
     * every piece of either machine stands within 0.6 of the middle and 0 to 2.5 above the floor.
     */
    static boolean away(double dx, double dy, double dz) {
        return dx * dx + dz * dz > STRAY * STRAY || dy < -1.0 || dy > 4.0;
    }

    /**
     * The spot's machine stands complete and right, or is built new. Only when the chunks round the cell have their
     * entities: a machine half in a chunk that is still loading would look incomplete and be built twice.
     */
    void ensure(World world, Spot spot) {
        if (!ready(world, spot)) {
            return;
        }
        String machineId = spot.machineId();
        Location centre = new Location(world, spot.x() + 0.5, spot.y() + 1.0, spot.z() + 0.5);
        List<Entity> pieces = new ArrayList<>();
        Entity hit = null;
        int hits = 0;
        for (Entity entity : world.getNearbyEntities(centre, STRAY, 4.0, STRAY)) {
            if (!machineId.equals(CasinoProps.id(entity)) || !entity.isValid()) {
                continue;
            }
            pieces.add(entity);
            if (entity instanceof Interaction && "hit".equals(CasinoProps.part(entity))) {
                hit = entity;
                hits++;
            }
        }
        if (hits == 1 && standsRight(hit, spot) && pieces.size() == recorded(hit)) {
            // the cabinets keep a registry of the pieces to animate; make sure it points at these ones
            for (Entity piece : pieces) {
                register(spot.kind(), piece);
            }
            return;
        }
        for (Entity piece : pieces) {
            takeAway(piece);
        }
        forget(spot.kind(), machineId);
        build(world, spot);
    }

    private void build(World world, Spot spot) {
        Location origin = new Location(world, spot.x(), spot.y(), spot.z());
        Block cell = origin.getBlock();
        if (!CasinoProps.fits(cell)) {
            if (blockedSaid.add(world.getName() + "/" + spot.id())) {
                plugin.getLogger().warning("Island casino: spot '" + spot.id() + "' at " + spot.x() + " " + spot.y()
                        + " " + spot.z() + " is not free (the cell and the one above must be air), no machine there.");
            }
            return;
        }
        List<String> notes = layout(cell, spot);
        if (!notes.isEmpty() && blockedSaid.add(world.getName() + "/" + spot.id() + "/layout")) {
            plugin.getLogger().warning("Island casino: spot '" + spot.id() + "' at " + spot.x() + " " + spot.y() + " "
                    + spot.z() + ": " + String.join("; ", notes) + " (built anyway).");
        }
        switch (spot.kind()) {
            case SLOTS -> CasinoCabinet.build(origin, spot.facing(), spot.machineId());
            case ROULETTE -> RouletteCabinet.build(origin, spot.facing(), spot.machineId());
        }
        // the click box keeps how many pieces were built, so the next check sees one that went missing
        Location centre = origin.clone().add(0.5, 1.0, 0.5);
        int count = 0;
        Entity hit = null;
        for (Entity entity : world.getNearbyEntities(centre, STRAY, 4.0, STRAY)) {
            if (spot.machineId().equals(CasinoProps.id(entity))) {
                count++;
                if (entity instanceof Interaction && "hit".equals(CasinoProps.part(entity))) {
                    hit = entity;
                }
            }
        }
        if (hit != null) {
            hit.getPersistentDataContainer().set(CasinoProps.PIECES, PersistentDataType.INTEGER, count);
        }
    }

    /**
     * What around a free cell spoils a machine (said once in the log, the machine is built anyway): its player's
     * place in front, the slot machine's lever on its player's right and its star and sign two cells up.
     */
    private static List<String> layout(Block cell, Spot spot) {
        List<String> notes = new ArrayList<>();
        Block front = cell.getRelative(spot.facing());
        if (front.getType().isSolid() || front.getRelative(BlockFace.UP).getType().isSolid()) {
            notes.add("the cell in front, where its player stands, is not free");
        }
        if (spot.kind() == Kind.SLOTS) {
            if (cell.getRelative(0, 2, 0).getType().isSolid()) {
                notes.add("the star and the sign need the cell two above free (a ceiling 3 or more up)");
            }
            Block lever = cell.getRelative(CasinoProps.right(spot.facing()));
            if (lever.getType().isSolid() || lever.getRelative(BlockFace.UP).getType().isSolid()) {
                notes.add("the lever on its player's right reaches into a block");
            }
        }
        return notes;
    }

    private static boolean standsRight(Entity hit, Spot spot) {
        Block block = hit.getLocation().getBlock();
        if (block.getX() != spot.x() || block.getY() != spot.y() || block.getZ() != spot.z()) {
            return false;
        }
        String facing = switch (spot.kind()) {
            case SLOTS -> CasinoCabinet.isCabinet(hit)
                    ? hit.getPersistentDataContainer().get(ItemKeys.slotCabinetFacing(), PersistentDataType.STRING) : null;
            case ROULETTE -> RouletteCabinet.isCabinet(hit)
                    ? hit.getPersistentDataContainer().get(ItemKeys.rouletteCabinetFacing(), PersistentDataType.STRING) : null;
        };
        return spot.facing().name().equals(facing);
    }

    private static int recorded(Entity hit) {
        Integer count = hit.getPersistentDataContainer().get(CasinoProps.PIECES, PersistentDataType.INTEGER);
        return count == null ? -1 : count;
    }

    private static boolean ready(World world, Spot spot) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int cx = (spot.x() + dx * 2) >> 4;
                int cz = (spot.z() + dz * 2) >> 4;
                if (!world.isChunkLoaded(cx, cz) || !world.getChunkAt(cx, cz).isEntitiesLoaded()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** One piece goes; a click box takes its machine's light block with it. */
    private static void takeAway(Entity entity) {
        if (entity instanceof Interaction) {
            CasinoProps.unlight(entity.getLocation().getBlock().getRelative(BlockFace.UP));
        }
        entity.remove();
    }

    private static void register(Kind kind, Entity piece) {
        switch (kind) {
            case SLOTS -> CasinoCabinet.register(piece);
            case ROULETTE -> RouletteCabinet.register(piece);
        }
    }

    private static void forget(Kind kind, String machineId) {
        switch (kind) {
            case SLOTS -> CasinoCabinet.forget(machineId);
            case ROULETTE -> RouletteCabinet.forget(machineId);
        }
    }
}
