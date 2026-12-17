package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ActionBarLane;

import de.aetherion.mining.AetherionMining;
import de.aetherion.mining.isle.MineWorld;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Kalle's chain shaft: the way down to the Lullveins from the world above (package 3 of the Lullveins plan, Robb
 * 2026-12-03: the entrance belongs on the Mining Isle, not behind a command). A timber headframe over a shaft mouth,
 * a winding wheel on top, a cage on a chain. Whoever steps into the cage and stands still for a moment is wound
 * down: the wheel turns, the cage sinks into the dark, and they arrive on the Kernring like with {@code /lullveins}
 * (the same rules decide who may go: {@code open} and {@code min-mining-level}). {@code /lullveins leave} brings them
 * back to the foot of the headframe.
 *
 * <p>Since 2026-12-05 the ride is long where a real shaft lies under the spot (the isle's generator digs one under
 * its pad): see {@link #CRUISE}. Elsewhere it is the short drop into the dark as before.
 *
 * <p>Everything is a display entity (like the isle's other set pieces): no block is placed, so the spot can be moved
 * with {@code /lullveins admin shaft} without leaving anything behind. The spot is {@code shaft} in lullveins.yml
 * (world, x, y, z, yaw; the yaw is the way out of the cage) once an admin placed it; until then {@code shaft-isle},
 * the default on Lantern Row's square on the Mining Isle. No spot, or its world is not on this server: no shaft.
 *
 * <p>Since 2026-12-13 the sphere has a server of its own (mmo-m, Robb: spread the load over the network); the shaft
 * stays on the isle. At the bottom of the ride the rider is handed across: they stay in the cage in the dark while
 * Core packs the character and Velocity moves them, and come out in the cage over the Kernring on the other side
 * ({@link Lullveins#sendDown}). The way up ends here, two steps out of the cage ({@link #cameUp}).
 *
 * <p>All parts stand on the spot and share its yaw; where a part sits is in its translation (x to the left of
 * someone walking out, z out of the cage).
 */
final class LullShaft implements Listener {

    private static final String TAG = "lull_shaft";
    /** Half the cage (x, z) and how far it sinks. */
    private static final float HX = 1.0f;
    private static final float HZ = 1.1f;
    private static final float DROP = 2.7f;
    /** Top of the chain: the underside of the winding wheel. */
    private static final float CHAIN_TOP = 5.0f;
    private static final float CAGE_ROOF = 2.62f;
    private static final float WHEEL_Y = 5.7f;
    /** Ticks someone has to stand in the cage before it goes; the ride down; the empty cage's way back up. */
    private static final int DWELL = 16;
    private static final int DOWN = 26;
    private static final int UP = 36;
    /**
     * With a rider the cage really goes down (Robb 2026-12-04: "man soll wirklich kurz nen stück runter fahren"):
     * they sit on a seat that sinks with it, this far, before the dark takes them. Their eyes stay over the ground.
     */
    private static final float RIDE_DROP = 1.45f;
    /** A rider sits lower than the seat (as in {@link LullLift}): the seat is lifted so their feet stay on the deck. */
    private static final double SEAT_UP = 0.55;

    /**
     * The long ride (Robb 2026-12-05: "bitte clean machen, und auch bisschen entspannter. das man wirklich checkt, man
     * geht gewaltig tief nach unten"). Where a real shaft lies under the spot (the Mining Isle's generator digs one,
     * 38 blocks), the rider goes down it in a cage of their own that hangs on their seat: a jolt, then the chain
     * runs, the lined wall and its lamps pass, the rock, the first amethyst, and only at the bottom the dark takes
     * them. Blocks per tick at full speed, the ticks it takes to get there, the ticks of the jolt before, and how
     * long before the end the dark closes in.
     */
    private static final double CRUISE = 0.3;
    private static final int RAMP = 36;
    private static final int JOLT = 12;
    private static final int FADE = 30;
    /** The least real shaft that is worth the long ride, and how far down the spot is probed for one. */
    private static final int DEEP_MIN = 8;
    private static final int DEEP_MAX = 60;
    /** Our own lamp (the miner's lamp on a hook of the world props): no vanilla lantern in the cage. */
    private static final int LAMP_MODEL = 8454;

    private record Box(Display display, Vector3f corner, Vector3f size) {
    }

    /** One box of the cage: the block, its corner, its size (a lamp: the middle and the scale, block null). */
    private record Piece(BlockData block, Vector3f corner, Vector3f size) {
    }

    private final Lullveins lv;
    private final List<Entity> parts = new ArrayList<>();
    private final List<Box> cage = new ArrayList<>();
    private final List<Box> wheel = new ArrayList<>();
    /** The chain from the wheel to the cage's roof, in two lengths (each stretches while the cage is down). */
    private final List<Box> chain = new ArrayList<>();
    private Location at;
    private BukkitTask task;
    private final Map<UUID, Integer> standing = new HashMap<>();
    /** Came up here, or was turned away: the cage waits until they have stepped off. */
    private final Set<UUID> hold = new HashSet<>();
    private UUID rider;
    private ItemDisplay seat;
    /** Set while the shaft itself lets a rider off (arrival, shutdown), so that dismount is not taken back. */
    private boolean releasing;
    private int age;
    private boolean sunk;
    private float turned;
    /** Free blocks of real shaft under the spot (0: none, the short drop into the dark). */
    private int deep;
    /** How far down the rider is, and whether the dark has been called. */
    private double depth;
    private boolean dark;
    /** The black square over the mouth, and the pad's blocks under it: both are open for the rider alone. */
    private Display mouth;
    /** The rider's own cage (it hangs on the seat) and the chain above it, shown link by link as it runs out. */
    private final List<Entity> rideParts = new ArrayList<>();
    private final List<Display> rideChain = new ArrayList<>();
    private int chainShown;
    /** The rider is at the bottom and being handed across the network: the cage waits with them in the dark. */
    private boolean handing;
    private int handAge;
    /** How long the cage waits for the hop before it lets the rider off at the headframe again (ticks). */
    private static final int HAND_MAX = 400;

    LullShaft(Lullveins lv) {
        this.lv = lv;
    }

    void start() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity e : world.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
        build();
        task = Bukkit.getScheduler().runTaskTimer(lv.plugin(), this::tick, 40L, 2L);
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        clear();
    }

    /**
     * The spot: the {@code shaft} section an admin placed (any server), else {@code shaft-isle}, the default on the
     * Mining Isle, which counts only on the server that hosts the Lullveins and carries the isle. Null: no shaft here.
     */
    Location spot() {
        ConfigurationSection s = lv.config().getConfigurationSection("shaft");
        if (s != null && s.contains("x")) {
            World world = Bukkit.getWorld(s.getString("world", ""));
            if (world == null) {
                return null;
            }
            return new Location(world, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"), (float) s.getDouble("yaw", 0.0), 0f);
        }
        // no fallback argument: with one, Bukkit skips the jar's default and a file that has just been given the
        // key by copyDefaults reads as empty until it is loaded again
        String isle = lv.config().getString("shaft-isle");
        // the isle is on the main world; the sphere may be hosted elsewhere (the ride hands the rider across)
        if (isle == null || isle.isBlank() || !lv.mainHere() || !(lv.plugin() instanceof AetherionMining mining)) {
            return null;
        }
        Location onIsle = MineWorld.point(mining, isle);
        return onIsle != null && MineWorld.onIsle(mining, onIsle) ? onIsle : null;
    }

    /** Where someone stands who has just come up: two steps out of the cage, back to it. */
    Location landing() {
        Location spot = spot();
        return spot == null ? null : local(spot, 0.0, 0.05, HZ + 1.6);
    }

    /** Down by the shaft: within a few blocks of the cage, at its deck or anywhere under it. */
    boolean near(Player player) {
        Location spot = spot();
        if (spot == null || player == null || !player.getWorld().equals(spot.getWorld())) {
            return false;
        }
        Location p = player.getLocation();
        return Math.abs(p.getX() - spot.getX()) < 6.0 && Math.abs(p.getZ() - spot.getZ()) < 6.0
                && p.getY() < spot.getY() + 2.0 && p.getY() > spot.getY() - DEEP_MAX - 4;
    }

    /**
     * Whoever comes onto this server inside the shaft (under the deck, in the hole: a hop that went wrong, a log-off
     * on the way down) stands at the headframe's foot a moment later. Ben 2026-12-17.
     */
    @EventHandler
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (long delay : new long[] {5L, 40L}) {
            Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
                if (player.isOnline() && at != null && !player.getUniqueId().equals(rider)) {
                    rescue(player);
                }
            }, delay);
        }
    }

    /** Came up from the sphere's server: the cage does not take them straight down again before they step off. */
    void cameUp(Player player) {
        if (player != null) {
            hold.add(player.getUniqueId());
        }
    }

    /** Admin: the shaft goes where the player stands; the way out of the cage is the way they look (quarter turns). */
    String placeHere(Player player) {
        Location p = player.getLocation();
        if (lv.isLull(p.getWorld())) {
            return "§cNot down here. Stand where the shaft goes, in the world above.";
        }
        float yaw = Math.round(p.getYaw() / 90.0f) * 90.0f;
        lv.config().set("shaft.world", p.getWorld().getName());
        lv.config().set("shaft.x", p.getBlockX() + 0.5);
        lv.config().set("shaft.y", (double) p.getBlockY());
        lv.config().set("shaft.z", p.getBlockZ() + 0.5);
        lv.config().set("shaft.yaw", (double) yaw);
        lv.saveConfig();
        rebuild();
        return "§dKalle's chain shaft §7stands at §f" + p.getWorld().getName() + " " + (p.getBlockX() + 0.5) + " " + p.getBlockY() + " "
                + (p.getBlockZ() + 0.5) + "§7, the way out to yaw §f" + (int) yaw + "§7.";
    }

    String remove() {
        lv.config().set("shaft", null);
        // an empty default stays empty: copyDefaults only fills keys that are missing
        lv.config().set("shaft-isle", "");
        lv.saveConfig();
        rebuild();
        return "§dKalle's chain shaft §7is gone.";
    }

    void rebuild() {
        clear();
        build();
    }

    // ── Building ─────────────────────────────────────────────────────────────────────────────────────────────

    private void clear() {
        Player riding = rider == null ? null : Bukkit.getPlayer(rider);
        unseat(riding);
        alight(riding, false);
        for (Entity e : parts) {
            if (e.isValid()) {
                e.remove();
            }
        }
        parts.clear();
        cage.clear();
        wheel.clear();
        chain.clear();
        mouth = null;
        deep = 0;
        at = null;
        rider = null;
        sunk = false;
        standing.clear();
    }

    private void build() {
        if (at != null) {
            return;
        }
        Location spot = spot();
        if (spot == null || !spot.getWorld().isChunkLoaded(spot.getBlockX() >> 4, spot.getBlockZ() >> 4)) {
            return;
        }
        at = spot;
        BlockData post = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=y]");
        BlockData beamX = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=x]");
        BlockData beamZ = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=z]");
        BlockData deck = Material.DARK_OAK_PLANKS.createBlockData();
        BlockData metal = Material.WAXED_COPPER_BLOCK.createBlockData();
        BlockData iron = Material.IRON_BLOCK.createBlockData();
        BlockData stone = Material.POLISHED_DEEPSLATE.createBlockData();
        BlockData tiles = Material.DEEPSLATE_TILES.createBlockData();
        float o = 1.62f;                       // the headframe's posts, from the middle
        deep = probe(spot);
        // The mouth: a dark square, a stone curb on three sides, a tiled sill where one steps in.
        mouth = still(Material.BLACK_CONCRETE.createBlockData(), -HX - 0.2f, 0.0f, -HZ - 0.2f, 2 * HX + 0.4f, 0.03f, 2 * HZ + 0.4f);
        still(stone, -HX - 0.5f, 0.0f, -HZ - 0.5f, 2 * HX + 1.0f, 0.3f, 0.3f);
        still(stone, -HX - 0.5f, 0.0f, -HZ - 0.2f, 0.3f, 0.3f, 2 * HZ + 0.4f);
        still(stone, HX + 0.2f, 0.0f, -HZ - 0.2f, 0.3f, 0.3f, 2 * HZ + 0.4f);
        still(tiles, -HX - 0.2f, 0.0f, HZ + 0.2f, 2 * HX + 0.4f, 0.08f, 0.5f);
        // The headframe: four timbers, a frame on top, two beams that carry the wheel, braces at the back.
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                still(post, sx * o - 0.16f, 0.0f, sz * o - 0.16f, 0.32f, 4.6f, 0.32f);
            }
        }
        still(beamX, -o - 0.16f, 4.6f, -o - 0.16f, 2 * o + 0.32f, 0.3f, 0.32f);
        still(beamX, -o - 0.16f, 4.6f, o - 0.16f, 2 * o + 0.32f, 0.3f, 0.32f);
        still(beamZ, -o - 0.16f, 4.6f, -o + 0.16f, 0.32f, 0.3f, 2 * o - 0.32f);
        still(beamZ, o - 0.16f, 4.6f, -o + 0.16f, 0.32f, 0.3f, 2 * o - 0.32f);
        still(beamZ, -0.52f, 4.9f, -o - 0.16f, 0.24f, 0.26f, 2 * o + 0.32f);
        still(beamZ, 0.28f, 4.9f, -o - 0.16f, 0.24f, 0.26f, 2 * o + 0.32f);
        still(beamX, -o + 0.16f, 2.3f, -o - 0.1f, 2 * o - 0.32f, 0.2f, 0.2f);
        still(beamZ, -o - 0.1f, 2.3f, -o + 0.16f, 0.2f, 0.2f, 2 * o - 0.32f);
        still(beamZ, o - 0.1f, 2.3f, -o + 0.16f, 0.2f, 0.2f, 2 * o - 0.32f);
        // The wheel's bearings and axle.
        still(iron, -0.56f, 5.16f, -0.2f, 0.32f, 0.7f, 0.4f);
        still(iron, 0.24f, 5.16f, -0.2f, 0.32f, 0.7f, 0.4f);
        still(metal, -0.7f, WHEEL_Y - 0.08f, -0.08f, 1.4f, 0.16f, 0.16f);
        // Two lanterns under the front beam, amethyst at the foot of the front timbers: what waits below.
        lamp(-1.0f, 4.1f, o, 1.0f);
        lamp(1.0f, 4.1f, o, 1.0f);
        BlockData bud = Bukkit.createBlockData("minecraft:amethyst_cluster[facing=up]");
        glow(still(bud, -o - 1.1f, 0.0f, o - 0.45f, 0.9f, 0.9f, 0.9f));
        glow(still(bud, o + 0.2f, 0.0f, o - 0.45f, 0.9f, 0.9f, 0.9f));
        still(Material.AMETHYST_BLOCK.createBlockData(), -o - 0.75f, 0.0f, o + 0.5f, 0.4f, 0.3f, 0.4f);
        // The winding wheel: two squares of planks, one turned an eighth, a copper hub. It turns round the axle (x).
        wheel.add(turning(deck, new Vector3f(0.12f, 1.3f, 1.3f), 0f));
        wheel.add(turning(deck, new Vector3f(0.12f, 1.3f, 1.3f), (float) (Math.PI / 4)));
        wheel.add(turning(metal, new Vector3f(0.2f, 0.36f, 0.36f), 0f));
        // The chain from the wheel to the cage's roof (the chain's model is a thin strand in the middle of its cell).
        BlockData links = Bukkit.createBlockData("minecraft:chain[axis=y]");
        float half = (CHAIN_TOP - CAGE_ROOF) / 2f;
        chain.add(moving(links, -0.5f, CAGE_ROOF, -0.5f, 1.0f, half, 1.0f));
        chain.add(moving(links, -0.5f, CAGE_ROOF + half, -0.5f, 1.0f, half, 1.0f));
        // The cage (see cagePieces): the one everybody sees, standing in the mouth.
        for (Piece piece : cagePieces()) {
            if (piece.block() == null) {
                cage.add(new Box(lamp(piece.corner().x, piece.corner().y, piece.corner().z, piece.size().x), piece.corner(), piece.size()));
            } else {
                cage.add(moving(piece.block(), piece.corner().x, piece.corner().y, piece.corner().z, piece.size().x, piece.size().y,
                        piece.size().z));
            }
        }
        // The plate over the way in. English like the isle's other plates (nobody is shown German who did not ask).
        int need = lv.config().getInt("min-mining-level", 30);
        Location plate = local(at, 0.0, 3.55, o + 0.2);
        TextDisplay text = plate.getWorld().spawn(plate, TextDisplay.class, t -> {
            t.setPersistent(false);
            t.addScoreboardTag(TAG);
            t.text(LullText.c("§d✦ Kalle's Chain Shaft ✦\n§7Down to the §dLullveins" + (need > 0 ? "\n§8Mining " + need : "")));
            // locked to the headframe, facing the way in (Robb 2026-12-04: "das soll sich nich mit dem spieler drehen")
            t.setBillboard(Display.Billboard.FIXED);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setShadowed(true);
            t.setDefaultBackground(false);
            t.setBackgroundColor(Color.fromARGB(120, 18, 10, 26));
            t.setViewRange(0.5f);
        });
        parts.add(text);
    }

    /**
     * The cage, like the two below: a deck with a copper rim, four timbers, a frame, a copper roof, rails on three
     * sides, our own lamp under the roof.
     */
    private static List<Piece> cagePieces() {
        BlockData post = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=y]");
        BlockData beamX = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=x]");
        BlockData beamZ = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=z]");
        BlockData deck = Material.DARK_OAK_PLANKS.createBlockData();
        BlockData copper = Material.WAXED_CUT_COPPER.createBlockData();
        BlockData metal = Material.WAXED_COPPER_BLOCK.createBlockData();
        List<Piece> out = new ArrayList<>();
        out.add(piece(deck, -HX, 0.03f, -HZ, 2 * HX, 0.07f, 2 * HZ));
        out.add(piece(copper, -HX - 0.06f, 0.0f, -HZ - 0.06f, 2 * HX + 0.12f, 0.12f, 0.12f));
        out.add(piece(copper, -HX - 0.06f, 0.0f, -HZ + 0.06f, 0.12f, 0.12f, 2 * HZ - 0.06f));
        out.add(piece(copper, HX - 0.06f, 0.0f, -HZ + 0.06f, 0.12f, 0.12f, 2 * HZ - 0.06f));
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                out.add(piece(post, sx > 0 ? HX - 0.18f : -HX, 0.1f, sz > 0 ? HZ - 0.18f : -HZ, 0.18f, 2.3f, 0.18f));
            }
        }
        out.add(piece(beamX, -HX, 2.4f, -HZ, 2 * HX, 0.16f, 0.18f));
        out.add(piece(beamX, -HX, 2.4f, HZ - 0.18f, 2 * HX, 0.16f, 0.18f));
        out.add(piece(beamZ, -HX, 2.4f, -HZ + 0.18f, 0.18f, 0.16f, 2 * HZ - 0.36f));
        out.add(piece(beamZ, HX - 0.18f, 2.4f, -HZ + 0.18f, 0.18f, 0.16f, 2 * HZ - 0.36f));
        out.add(piece(copper, -HX - 0.15f, 2.54f, -HZ - 0.15f, 2 * HX + 0.3f, 0.08f, 2 * HZ + 0.3f));
        out.add(piece(metal, -0.14f, CAGE_ROOF - 0.02f, -0.14f, 0.28f, 0.1f, 0.28f));
        for (float y : new float[] {0.55f, 1.0f}) {
            out.add(piece(metal, -HX + 0.05f, y, -HZ + 0.18f, 0.07f, 0.07f, 2 * HZ - 0.36f));
            out.add(piece(metal, HX - 0.12f, y, -HZ + 0.18f, 0.07f, 0.07f, 2 * HZ - 0.36f));
            out.add(piece(metal, -HX + 0.18f, y, -HZ + 0.05f, 2 * HX - 0.36f, 0.07f, 0.07f));
        }
        // the lamp: its middle (the hook reaches the frame above it) and its scale
        out.add(new Piece(null, new Vector3f(0f, 2.14f, -HZ + 0.6f), new Vector3f(0.8f, 0.8f, 0.8f)));
        return out;
    }

    private static Piece piece(BlockData block, float x, float y, float z, float w, float h, float d) {
        return new Piece(block, new Vector3f(x, y, z), new Vector3f(w, h, d));
    }

    /** How many free blocks of real shaft lie under the spot's pad (the block under the spot stays; 0: no shaft). */
    private static int probe(Location spot) {
        World world = spot.getWorld();
        int x = spot.getBlockX();
        int z = spot.getBlockZ();
        int y = spot.getBlockY() - 2;
        int free = 0;
        while (free < DEEP_MAX && y - free > world.getMinHeight() && world.getBlockAt(x, y - free, z).isPassable()) {
            free++;
        }
        // the cage's deck stops two blocks over the shaft's floor
        return free - 2 >= DEEP_MIN ? free - 2 : 0;
    }

    private static org.bukkit.inventory.ItemStack lampItem() {
        org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(Material.TURTLE_SCUTE);
        org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(LAMP_MODEL);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** One of our lamps, its middle at (x, y, z) from the spot: it glows by itself. */
    private ItemDisplay lamp(float x, float y, float z, float scale) {
        ItemDisplay d = at.getWorld().spawn(at, ItemDisplay.class, i -> {
            i.setPersistent(false);
            i.addScoreboardTag(TAG);
            i.setItemStack(lampItem());
            i.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            i.setViewRange(2.5f);
            i.setBrightness(new Display.Brightness(15, 15));
            i.setTransformation(new Transformation(new Vector3f(x, y, z), new Quaternionf(), new Vector3f(scale), new Quaternionf()));
        });
        parts.add(d);
        return d;
    }

    private static Location local(Location at, double x, double y, double z) {
        double rad = Math.toRadians(at.getYaw());
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        Location out = at.clone().add(x * cos - z * sin, y, x * sin + z * cos);
        out.setPitch(0f);
        return out;
    }

    private BlockDisplay spawn(BlockData data, Transformation pose) {
        BlockDisplay d = at.getWorld().spawn(at, BlockDisplay.class, b -> {
            b.setPersistent(false);
            b.addScoreboardTag(TAG);
            b.setBlock(data);
            b.setViewRange(2.5f);
            b.setTransformation(pose);
        });
        parts.add(d);
        return d;
    }

    private BlockDisplay still(BlockData data, float x, float y, float z, float w, float h, float d) {
        return spawn(data, new Transformation(new Vector3f(x, y, z), new Quaternionf(), new Vector3f(w, h, d), new Quaternionf()));
    }

    private Box moving(BlockData data, float x, float y, float z, float w, float h, float d) {
        Vector3f corner = new Vector3f(x, y, z);
        Vector3f size = new Vector3f(w, h, d);
        return new Box(still(data, x, y, z, w, h, d), corner, size);
    }

    /** A part of the wheel: a box round the axle, turned by {@code offset} from the start (kept in the corner's x). */
    private Box turning(BlockData data, Vector3f size, float offset) {
        return new Box(spawn(data, wheelPose(size, offset)), new Vector3f(offset, 0f, 0f), size);
    }

    private static Transformation wheelPose(Vector3f size, float angle) {
        Quaternionf rotation = new Quaternionf().rotateX(angle);
        Vector3f corner = new Vector3f(-size.x / 2f, -size.y / 2f, -size.z / 2f);
        rotation.transform(corner);
        corner.add(0f, WHEEL_Y, 0f);
        return new Transformation(corner, rotation, new Vector3f(size), new Quaternionf());
    }

    private static void glow(BlockDisplay d) {
        d.setBrightness(new Display.Brightness(12, 15));
    }

    // ── The cage ─────────────────────────────────────────────────────────────────────────────────────────────

    /** The cage and its chain go to {@code down} blocks under their rest, over {@code ticks}. */
    private void lower(float down, int ticks) {
        for (Box box : cage) {
            if (box.display().isValid()) {
                box.display().setInterpolationDelay(0);
                box.display().setInterpolationDuration(ticks);
                box.display().setTransformation(new Transformation(new Vector3f(box.corner()).sub(0f, down, 0f), new Quaternionf(),
                        new Vector3f(box.size()), new Quaternionf()));
            }
        }
        float half = (CHAIN_TOP - CAGE_ROOF + down) / 2f;
        for (int i = 0; i < chain.size(); i++) {
            Box link = chain.get(i);
            if (link.display().isValid()) {
                link.display().setInterpolationDelay(0);
                link.display().setInterpolationDuration(ticks);
                link.display().setTransformation(new Transformation(new Vector3f(link.corner().x, CAGE_ROOF - down + i * half, link.corner().z),
                        new Quaternionf(), new Vector3f(link.size().x, half, link.size().z), new Quaternionf()));
            }
        }
    }

    /** The wheel turns on by a sixth (a display takes the short way between two poses, so never more than a half). */
    private void turn(boolean paying) {
        turned += (float) (paying ? Math.PI / 3 : -Math.PI / 3);
        for (Box box : wheel) {
            if (box.display().isValid()) {
                box.display().setInterpolationDelay(0);
                box.display().setInterpolationDuration(4);
                box.display().setTransformation(wheelPose(box.size(), box.corner().x + turned));
            }
        }
    }

    private boolean inCage(Player player) {
        Location p = player.getLocation();
        if (at == null || !p.getWorld().equals(at.getWorld()) || Math.abs(p.getY() - at.getY()) > 1.2) {
            return false;
        }
        double dx = p.getX() - at.getX();
        double dz = p.getZ() - at.getZ();
        double rad = Math.toRadians(at.getYaw());
        double lx = dx * Math.cos(rad) + dz * Math.sin(rad);
        double lz = -dx * Math.sin(rad) + dz * Math.cos(rad);
        return Math.abs(lx) < HX - 0.15 && Math.abs(lz) < HZ - 0.15;
    }

    private void tick() {
        int now = Bukkit.getCurrentTick();
        if (at == null || parts.isEmpty() || !parts.get(0).isValid()) {
            if (now % 100 < 2) {
                clear();
                build();
            }
            return;
        }
        if (rider != null || sunk) {
            ride();
            return;
        }
        for (Player player : at.getWorld().getPlayers()) {
            UUID id = player.getUniqueId();
            if (!inCage(player)) {
                standing.remove(id);
                if (hold.contains(id) && player.getLocation().distanceSquared(at) > 4.0) {
                    hold.remove(id);
                }
                continue;
            }
            if (hold.contains(id)) {
                continue;
            }
            int stood = standing.merge(id, 2, Integer::sum);
            if (stood < DWELL) {
                continue;
            }
            standing.remove(id);
            if (!lv.mayEnter(player, true)) {
                // told why; the cage does not ask again until they have stepped off
                hold.add(id);
                continue;
            }
            rider = id;
            age = 0;
            sunk = true;
            depth = 0.0;
            dark = false;
            seat(player);
            if (deep > 0) {
                lower(DROP, 44);
                board(player);
            } else {
                lower(RIDE_DROP, DOWN);
            }
            Location here = at.clone().add(0, 1.0, 0);
            de.aetherion.core.api.Vfx.own(here, "mine.shaft_gate", 1.0f, 1.0f);
            ActionBarLane.show(player, LullText.c("§eKalle §8» §7" + LullText.t(player, "Hold on. The chain's running.",
                    "Festhalten. Die Kette läuft.")), 50);
            return;
        }
    }

    /** One ride: the cage sinks with its rider, lets them off below, and comes back up empty. */
    private void ride() {
        age += 2;
        Player player = rider == null ? null : Bukkit.getPlayer(rider);
        boolean down = rider != null;
        if (handing && down) {
            handAge += 2;
            if (player != null && player.isOnline() && handAge <= HAND_MAX && handAge % 40 == 0) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false, false));
            }
            if (player != null && player.isOnline() && handAge > HAND_MAX) {
                // the hop never happened: off the seat, up at the headframe's foot, the cage back up
                player.removePotionEffect(PotionEffectType.BLINDNESS);
                unseat(player);
                alight(player, false);
                back();
                LullText.say(player, "§7The chain is stuck down there. Try again in a moment.",
                        "§7Die Kette klemmt da unten. Versuch es gleich nochmal.");
            }
            // gone (the hop went through): onQuit has let them off and sent the cage back up
            return;
        }
        if (age % 4 == 0 && (down && deep > 0 || age <= (down ? DOWN : UP))) {
            turn(down);
            at.getWorld().playSound(at.clone().add(0, WHEEL_Y, 0), Sound.BLOCK_CHAIN_STEP, SoundCategory.BLOCKS, 0.7f, down ? 0.7f : 0.8f);
        }
        if (down) {
            if (player == null || !player.isOnline() || seat == null || !seat.isValid() || !seat.equals(player.getVehicle())) {
                // off the seat while it was going: it comes back up empty
                if (player != null) {
                    player.removePotionEffect(PotionEffectType.BLINDNESS);
                }
                unseat(player);
                alight(player, false);
                back();
                return;
            }
            if (deep > 0) {
                rideDeep(player);
                return;
            }
            // the seat sinks with the deck: the client glides between the steps (teleport duration 2)
            float done = Math.min(1f, age / (float) DOWN);
            float eased = done * done * (3f - 2f * done);
            Location next = local(at, 0.0, SEAT_UP - RIDE_DROP * eased, 0.0);
            next.setYaw(seat.getLocation().getYaw());
            seat.teleport(next, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS);
            if (age == 14) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false, false));
            }
            if (age >= DOWN) {
                hold.add(rider);
                if (across(player)) {
                    return;
                }
                Location exit = landing();
                unseat(player);
                back();
                lv.enter(player, exit, true);
            }
            return;
        }
        if (age >= UP) {
            sunk = false;
        }
    }

    /** The long ride, one step (every two ticks): the seat sinks, the rider's cage hangs on it. */
    private void rideDeep(Player player) {
        double speed;
        if (age <= JOLT) {
            speed = 0.012;                              // the brake lets go: the cage settles a hand's breadth
        } else {
            double ramp = Math.min(1.0, (age - JOLT) / (double) RAMP);
            speed = CRUISE * (0.08 + 0.92 * ramp * ramp * (3.0 - 2.0 * ramp));
        }
        depth = Math.min(deep, depth + 2.0 * speed);
        Location next = local(at, 0.0, SEAT_UP - depth, 0.0);
        next.setYaw(seat.getLocation().getYaw());
        seat.teleport(next, io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS);
        player.setFallDistance(0f);
        // the chain runs out over the cage: one more link each block
        while (chainShown < rideChain.size() && CHAIN_TOP - 1 - chainShown >= CAGE_ROOF - depth) {
            player.showEntity(lv.plugin(), rideChain.get(chainShown++));
        }
        if (age == JOLT + 2) {
            player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_BREAK, SoundCategory.BLOCKS, 0.9f, 0.5f);
        }
        if (age > JOLT && age % 6 == 0) {
            float low = (float) (0.75 - 0.25 * depth / deep);
            player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_STEP, SoundCategory.BLOCKS, 0.7f, low);
        }
        if (depth > deep * 0.45 && age % 14 == 0) {
            float near = (float) Math.min(1.0, 0.25 + depth / deep);
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, near, 0.6f + (age % 3) * 0.15f);
        }
        if (age > JOLT && age % 10 == 0) {
            ActionBarLane.show(player, LullText.c("§8▼ §d" + (int) depth + " §7" + LullText.t(player, "blocks down", "Blöcke tief")), 14);
        }
        if (!dark && deep - depth <= CRUISE * FADE) {
            dark = true;
            player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, FADE + 50, 0, false, false, false));
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.BLOCKS, 1.0f, 0.5f);
        }
        if (depth >= deep) {
            hold.add(rider);
            if (across(player)) {
                return;
            }
            Location exit = landing();
            unseat(player);
            alight(player, true);
            back();
            lv.enter(player, exit, true);
            // turned away after all (the sphere is not up, the switch went off on the way): not left at the bottom
            Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
                if (player.isOnline()) {
                    rescue(player);
                }
            }, 20L);
        }
    }

    /**
     * The sphere is on another server: the rider stays seated in the dark at the bottom and is handed across. True
     * when the hop is underway (or failed and the rider was let off here); false when the sphere is here.
     */
    private boolean across(Player player) {
        if (lv.hostedHere()) {
            return false;
        }
        // short and renewed while waiting: the effect travels with the character, the dark must not outlast the hop
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false, false));
        if (lv.sendDown(player)) {
            handing = true;
            handAge = 0;
            return true;
        }
        player.removePotionEffect(PotionEffectType.BLINDNESS);
        unseat(player);
        alight(player, false);
        back();
        LullText.say(player, "§7The way down is stuck. Try again in a moment.", "§7Der Weg nach unten klemmt. Versuch es gleich nochmal.");
        return true;
    }

    /**
     * The rider boards for the long ride: the pad under the cage and the black square over it open for them alone
     * (nobody else sees a hole), the cage everybody sees is not theirs any more, their own hangs on the seat.
     */
    private void board(Player player) {
        for (Box box : cage) {
            player.hideEntity(lv.plugin(), box.display());
        }
        for (Box link : chain) {
            player.hideEntity(lv.plugin(), link.display());
        }
        if (mouth != null) {
            player.hideEntity(lv.plugin(), mouth);
        }
        BlockData air = Material.AIR.createBlockData();
        for (Location pad : pad()) {
            player.sendBlockChange(pad, air);
        }
        Location place = seat.getLocation();
        place.setYaw(at.getYaw());
        place.setPitch(0f);
        List<Piece> pieces = cagePieces();
        // the first length of chain over the roof goes down with the cage
        pieces.add(piece(Bukkit.createBlockData("minecraft:chain[axis=y]"), -0.5f, CAGE_ROOF, -0.5f, 1f, 1f, 1f));
        for (Piece piece : pieces) {
            Vector3f corner = new Vector3f(piece.corner()).sub(0f, (float) SEAT_UP, 0f);
            Display part;
            if (piece.block() == null) {
                part = at.getWorld().spawn(place, ItemDisplay.class, i -> {
                    own(i);
                    i.setItemStack(lampItem());
                    i.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                    i.setBrightness(new Display.Brightness(15, 15));
                    i.setTransformation(new Transformation(corner, new Quaternionf(), new Vector3f(piece.size()), new Quaternionf()));
                });
            } else {
                part = at.getWorld().spawn(place, BlockDisplay.class, b -> {
                    own(b);
                    b.setBlock(piece.block());
                    // lit by its own lamp, whatever the shaft's light is
                    b.setBrightness(new Display.Brightness(11, 0));
                    b.setTransformation(new Transformation(corner, new Quaternionf(), new Vector3f(piece.size()), new Quaternionf()));
                });
            }
            rideParts.add(part);
            seat.addPassenger(part);
            player.showEntity(lv.plugin(), part);
        }
        // the chain over the cage: a link per block from the wheel down, each shown when the cage has passed it
        BlockData links = Bukkit.createBlockData("minecraft:chain[axis=y]");
        int count = (int) Math.ceil(CHAIN_TOP - CAGE_ROOF + deep) + 1;
        chainShown = 0;
        for (int i = 0; i < count; i++) {
            float y = CHAIN_TOP - 1 - i;
            BlockDisplay link = at.getWorld().spawn(at, BlockDisplay.class, b -> {
                own(b);
                b.setBlock(links);
                b.setBrightness(new Display.Brightness(9, 0));
                b.setTransformation(new Transformation(new Vector3f(-0.5f, y, -0.5f), new Quaternionf(), new Vector3f(1f, 1f, 1f),
                        new Quaternionf()));
            });
            rideChain.add(link);
            rideParts.add(link);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_IRON_TRAPDOOR_CLOSE, SoundCategory.BLOCKS, 0.8f, 0.6f);
    }

    /** A part only the rider sees. */
    private static void own(Display d) {
        d.setPersistent(false);
        d.addScoreboardTag(TAG);
        d.setVisibleByDefault(false);
        d.setViewRange(4.0f);
    }

    /** The nine blocks of the pad under the cage. */
    private List<Location> pad() {
        List<Location> out = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                out.add(new Location(at.getWorld(), at.getBlockX() + dx, at.getBlockY() - 1, at.getBlockZ() + dz));
            }
        }
        return out;
    }

    /**
     * The long ride is over for this rider: their own cage and chain go, what was hidden from them is back. Not
     * arrived (off the seat on the way, logged off): the pad is whole again for them, and whoever is still in the
     * shaft stands at the headframe's foot.
     */
    private void alight(Player player, boolean arrived) {
        for (Entity part : rideParts) {
            part.remove();
        }
        rideParts.clear();
        rideChain.clear();
        chainShown = 0;
        if (player == null || at == null || deep <= 0) {
            return;
        }
        for (Box box : cage) {
            player.showEntity(lv.plugin(), box.display());
        }
        for (Box link : chain) {
            player.showEntity(lv.plugin(), link.display());
        }
        if (mouth != null) {
            player.showEntity(lv.plugin(), mouth);
        }
        if (!arrived) {
            rescue(player);
        }
    }

    /** Still in this world: the pad is whole again for them, and out of the shaft they come if they are in it. */
    private void rescue(Player player) {
        if (at == null || !player.getWorld().equals(at.getWorld())) {
            return;
        }
        for (Location pad : pad()) {
            player.sendBlockChange(pad, pad.getBlock().getBlockData());
        }
        Location p = player.getLocation();
        if (p.getY() < at.getY() - 0.5 && Math.abs(p.getX() - at.getX()) < 2.5 && Math.abs(p.getZ() - at.getZ()) < 2.5) {
            Location out = landing();
            if (out != null) {
                player.removePotionEffect(PotionEffectType.BLINDNESS);
                player.teleport(out);
                player.setFallDistance(0f);
            }
        }
    }

    private void back() {
        rider = null;
        handing = false;
        handAge = 0;
        age = 0;
        depth = 0.0;
        lower(0f, UP - 4);
    }

    /** The rider sits down in the middle of the cage, on a seat that goes down with it. */
    private void seat(Player player) {
        unseat(null);
        Location place = local(at, 0.0, SEAT_UP, 0.0);
        place.setYaw(player.getLocation().getYaw());
        seat = at.getWorld().spawn(place, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setTeleportDuration(2);
        });
        Location feet = local(at, 0.0, 0.1, 0.0);
        feet.setYaw(player.getLocation().getYaw());
        feet.setPitch(player.getLocation().getPitch());
        player.teleport(feet);
        seat.addPassenger(player);
    }

    private void unseat(Player player) {
        if (seat == null) {
            return;
        }
        releasing = true;
        try {
            if (player != null && seat.equals(player.getVehicle())) {
                seat.removePassenger(player);
            }
            seat.eject();
        } finally {
            releasing = false;
        }
        seat.remove();
        seat = null;
    }

    /** No hopping off on the way down: sneaking does not end the ride. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDismount(org.bukkit.event.entity.EntityDismountEvent event) {
        if (!releasing && seat != null && event.getDismounted().equals(seat) && event.getEntity() instanceof Player) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        standing.remove(id);
        hold.remove(id);
        if (id.equals(rider)) {
            // nobody comes back hanging in the shaft: off the seat, up to the headframe's foot, the cage back up
            event.getPlayer().removePotionEffect(PotionEffectType.BLINDNESS);
            unseat(event.getPlayer());
            alight(event.getPlayer(), false);
            back();
        }
    }

    /** On the way through the pad the rider's head is in stone for a moment: that does not hurt. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRiderHurt(org.bukkit.event.entity.EntityDamageEvent event) {
        if (rider == null || !event.getEntity().getUniqueId().equals(rider)) {
            return;
        }
        org.bukkit.event.entity.EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.SUFFOCATION
                || cause == org.bukkit.event.entity.EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (at != null) {
            return;
        }
        Location spot = spot();
        if (spot != null && spot.getWorld().equals(event.getWorld()) && (spot.getBlockX() >> 4) == event.getChunk().getX()
                && (spot.getBlockZ() >> 4) == event.getChunk().getZ()) {
            Bukkit.getScheduler().runTask(lv.plugin(), this::build);
        }
    }

    /** For the admin's status line. */
    String describe() {
        Location spot = spot();
        if (spot == null) {
            return "§7chain shaft §cnot placed §8(/lullveins admin shaft)";
        }
        ConfigurationSection s = lv.config().getConfigurationSection("shaft");
        return "§7chain shaft §f" + spot.getWorld().getName() + String.format(Locale.US, " %.1f %.0f %.1f", spot.getX(), spot.getY(), spot.getZ())
                + (s != null && s.contains("x") ? " §8(placed by hand)" : " §8(isle default)")
                + (at == null ? " §8(not drawn: chunk not loaded)" : " §a(stands)");
    }
}
