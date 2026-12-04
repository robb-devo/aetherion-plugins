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
 * <p>Everything is a display entity (like the isle's other set pieces): no block is placed, so the spot can be moved
 * with {@code /lullveins admin shaft} without leaving anything behind. The spot is {@code shaft} in lullveins.yml
 * (world, x, y, z, yaw; the yaw is the way out of the cage) once an admin placed it; until then {@code shaft-isle},
 * the default on Lantern Row's square on the Mining Isle. No spot, or its world is not on this server: no shaft.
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

    private record Box(BlockDisplay display, Vector3f corner, Vector3f size) {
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
        if (isle == null || isle.isBlank() || !lv.hostedHere() || !(lv.plugin() instanceof AetherionMining mining)) {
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
        unseat(rider == null ? null : Bukkit.getPlayer(rider));
        for (Entity e : parts) {
            if (e.isValid()) {
                e.remove();
            }
        }
        parts.clear();
        cage.clear();
        wheel.clear();
        chain.clear();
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
        BlockData copper = Material.WAXED_CUT_COPPER.createBlockData();
        BlockData metal = Material.WAXED_COPPER_BLOCK.createBlockData();
        BlockData iron = Material.IRON_BLOCK.createBlockData();
        BlockData stone = Material.POLISHED_DEEPSLATE.createBlockData();
        BlockData tiles = Material.DEEPSLATE_TILES.createBlockData();
        BlockData lamp = Bukkit.createBlockData("minecraft:lantern[hanging=true]");
        float o = 1.62f;                       // the headframe's posts, from the middle
        // The mouth: a dark square, a stone curb on three sides, a tiled sill where one steps in.
        still(Material.BLACK_CONCRETE.createBlockData(), -HX - 0.2f, 0.0f, -HZ - 0.2f, 2 * HX + 0.4f, 0.03f, 2 * HZ + 0.4f);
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
        still(lamp, -1.5f, 3.6f, o - 0.5f, 1.0f, 1.0f, 1.0f);
        still(lamp, 0.5f, 3.6f, o - 0.5f, 1.0f, 1.0f, 1.0f);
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
        // The cage, like the two below: a deck with a copper rim, four timbers, a frame, a copper roof, rails on
        // three sides, a lantern.
        cage.add(moving(deck, -HX, 0.03f, -HZ, 2 * HX, 0.07f, 2 * HZ));
        cage.add(moving(copper, -HX - 0.06f, 0.0f, -HZ - 0.06f, 2 * HX + 0.12f, 0.12f, 0.12f));
        cage.add(moving(copper, -HX - 0.06f, 0.0f, -HZ + 0.06f, 0.12f, 0.12f, 2 * HZ - 0.06f));
        cage.add(moving(copper, HX - 0.06f, 0.0f, -HZ + 0.06f, 0.12f, 0.12f, 2 * HZ - 0.06f));
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                cage.add(moving(post, sx > 0 ? HX - 0.18f : -HX, 0.1f, sz > 0 ? HZ - 0.18f : -HZ, 0.18f, 2.3f, 0.18f));
            }
        }
        cage.add(moving(beamX, -HX, 2.4f, -HZ, 2 * HX, 0.16f, 0.18f));
        cage.add(moving(beamX, -HX, 2.4f, HZ - 0.18f, 2 * HX, 0.16f, 0.18f));
        cage.add(moving(beamZ, -HX, 2.4f, -HZ + 0.18f, 0.18f, 0.16f, 2 * HZ - 0.36f));
        cage.add(moving(beamZ, HX - 0.18f, 2.4f, -HZ + 0.18f, 0.18f, 0.16f, 2 * HZ - 0.36f));
        cage.add(moving(copper, -HX - 0.15f, 2.54f, -HZ - 0.15f, 2 * HX + 0.3f, 0.08f, 2 * HZ + 0.3f));
        cage.add(moving(metal, -0.14f, CAGE_ROOF - 0.02f, -0.14f, 0.28f, 0.1f, 0.28f));
        for (float y : new float[] {0.55f, 1.0f}) {
            cage.add(moving(metal, -HX + 0.05f, y, -HZ + 0.18f, 0.07f, 0.07f, 2 * HZ - 0.36f));
            cage.add(moving(metal, HX - 0.12f, y, -HZ + 0.18f, 0.07f, 0.07f, 2 * HZ - 0.36f));
            cage.add(moving(metal, -HX + 0.18f, y, -HZ + 0.05f, 2 * HX - 0.36f, 0.07f, 0.07f));
        }
        cage.add(moving(lamp, -0.4f, 1.74f, -HZ + 0.2f, 0.8f, 0.8f, 0.8f));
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
            seat(player);
            lower(RIDE_DROP, DOWN);
            Location here = at.clone().add(0, 1.0, 0);
            at.getWorld().playSound(here, Sound.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 1.0f, 0.6f);
            at.getWorld().playSound(here, Sound.BLOCK_WOODEN_TRAPDOOR_OPEN, SoundCategory.BLOCKS, 0.8f, 0.6f);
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
        if (age % 4 == 0 && age <= (down ? DOWN : UP)) {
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
                back();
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

    private void back() {
        rider = null;
        age = 0;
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

    /** No hopping off on the way down: sneaking does not end the ride (it takes under two seconds). */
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
