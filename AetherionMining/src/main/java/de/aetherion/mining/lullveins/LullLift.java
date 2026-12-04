package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ActionBarLane;

import io.papermc.paper.entity.TeleportFlag;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Kalle's chain lift: one shaft beside the Heart, three stops (Hell's jetty, the Kernring, Heaven's jetty). A ride is
 * a cage of display blocks around an invisible seat that glides along the chains; the player rides the seat, so the
 * client moves them smoothly. Every ride has its own cage. Sneaking off mid-ride is not allowed (the shaft is long).
 *
 * <p>Two cages hang side by side (package 2, 2026-12-04; Robb after David's playtest: a nicer cage, and two so two
 * people can ride): one west and one east of the middle chain. Whoever boards takes the freer side, so two players
 * who board together ride next to each other instead of inside one another's cage. The cage itself is a miner's
 * cage: a plank deck with a copper rim, four timbers, a stepped copper roof, thin rails and a yoke that runs on the
 * two chains beside it.
 */
final class LullLift implements Listener {

    enum Stop {
        HELL(LullShape.HELL_TOP + 1, LullShape.GATE_Z_DISTRICT - 1.5, 180f, "Hell", "Hölle", "§6"),
        RING(LullShape.RING_Y + 1, LullShape.GATE_Z_RING + 1.5, 0f, "Core Ring", "Kernring", "§d"),
        HEAVEN(LullShape.HEAVEN_TOP + 1, LullShape.GATE_Z_DISTRICT - 1.5, 180f, "Heaven", "Himmel", "§b");

        /** Feet height at this stop. */
        final int y;
        /** Where you stand when you get off (z, on the landing outside the rail). */
        final double landZ;
        final float yaw;
        final String en;
        final String de;
        final String color;

        Stop(int y, double landZ, float yaw, String en, String de, String color) {
            this.y = y;
            this.landZ = landZ;
            this.yaw = yaw;
            this.en = en;
            this.de = de;
            this.color = color;
        }

        String label(boolean german) {
            return color + (german ? de : en);
        }

        Location landing(World world) {
            return new Location(world, LullShape.CX + 0.5, y, landZ, yaw, 0f);
        }
    }

    /** Blocks per tick (about 6 blocks a second). */
    private static final double SPEED = 0.3;
    private static final double CAGE_X = LullShape.CX + 0.5;
    /** The two cages: this far west and east of the middle chain (their own middles). */
    private static final double LANE_OFF = 1.25;
    /** From the middle chain to the outer ones. */
    private static final double CHAIN_OFF = LullShape.LIFT_WIDE + 1.0;
    private static final double CAGE_Z = LullShape.LIFT_Z + 0.5;
    /** A rider sits lower than the seat: lift the seat so their feet land on the cage floor. */
    private static final double SEAT_UP = 0.55;

    private final Lullveins lv;
    private final Map<UUID, Ride> rides = new ConcurrentHashMap<>();

    LullLift(Lullveins lv) {
        this.lv = lv;
    }

    private final class Ride {
        final Player player;
        final ItemDisplay seat;
        final List<Display> parts = new ArrayList<>();
        final Stop from;
        final Stop to;
        final int lane;
        double y;
        final double targetY;
        boolean arriving;
        int age;

        Ride(Player player, ItemDisplay seat, Stop from, Stop to, int lane) {
            this.player = player;
            this.seat = seat;
            this.from = from;
            this.to = to;
            this.lane = lane;
            this.y = from.y;
            this.targetY = to.y;
        }
    }

    boolean riding(Player player) {
        return player != null && rides.containsKey(player.getUniqueId());
    }

    boolean anyRide() {
        return !rides.isEmpty();
    }

    /** Boards {@code player} at {@code from} for {@code to}. */
    void ride(Player player, Stop from, Stop to) {
        World world = lv.world();
        if (world == null || player == null || from == to || riding(player) || !lv.isLull(player.getWorld())) {
            return;
        }
        if (player.getLocation().distanceSquared(from.landing(world)) > 36) {
            LullText.say(player, "§7Step up to the lift first.", "§7Stell dich erst an den Aufzug.");
            return;
        }
        int lane = lane(player);
        double x = CAGE_X + (lane == 0 ? -LANE_OFF : LANE_OFF);
        Location at = new Location(world, x, from.y + SEAT_UP, CAGE_Z, 0f, 0f);
        ItemDisplay seat = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(Lullveins.PROP_TAG);
            d.setTeleportDuration(2);
            d.setViewRange(4.0f);
        });
        Ride ride = new Ride(player, seat, from, to, lane);
        cage(ride, world, at);
        player.teleport(new Location(world, x, from.y + 0.05, CAGE_Z, player.getLocation().getYaw(), 0f));
        seat.addPassenger(player);
        rides.put(player.getUniqueId(), ride);
        player.playSound(at, Sound.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 1.0f, 0.6f);
        player.playSound(at, Sound.BLOCK_IRON_DOOR_CLOSE, SoundCategory.PLAYERS, 0.7f, 0.8f);
        boolean de = LullText.de(player);
        ActionBarLane.show(player, LullText.c("§eKalle §8» §7" + (de ? kalleLineDe() : kalleLineEn())), 80);
        lv.cast().crank(true);
    }

    /** How far over the Kernring a rider from Kalle's chain shaft on the isle starts the last stretch down. */
    private static final double ARRIVE_DROP = 9.0;

    /**
     * Where someone who rode Kalle's chain shaft down from the isle comes in (Robb 2026-12-04: "vor dem fahrstuhl
     * ankommen"): in a cage over the Kernring, on the freer side. {@link #arrive(Player)} takes it from there.
     */
    Location arrivalStart(World world) {
        int west = 0;
        int east = 0;
        for (Ride ride : rides.values()) {
            if (ride.lane == 0) {
                west++;
            } else {
                east++;
            }
        }
        double x = CAGE_X + (east < west ? LANE_OFF : -LANE_OFF);
        return new Location(world, x, Stop.RING.y + ARRIVE_DROP + 0.05, CAGE_Z, 0f, 0f);
    }

    /** The last stretch of the shaft: the cage glides down to the Kernring and lets them out in front of the lift. */
    void arrive(Player player) {
        World world = lv.world();
        if (world == null || player == null || riding(player) || !lv.isLull(player.getWorld())) {
            return;
        }
        int lane = player.getLocation().getX() < CAGE_X ? 0 : 1;
        double x = CAGE_X + (lane == 0 ? -LANE_OFF : LANE_OFF);
        double feet = player.getLocation().getY();
        Location at = new Location(world, x, feet + SEAT_UP, CAGE_Z, 0f, 0f);
        ItemDisplay seat = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(Lullveins.PROP_TAG);
            d.setTeleportDuration(2);
            d.setViewRange(4.0f);
        });
        Ride ride = new Ride(player, seat, Stop.RING, Stop.RING, lane);
        ride.y = feet;
        // no brake jolt: they come in moving
        ride.age = 12;
        cage(ride, world, at);
        player.setFallDistance(0f);
        // the dark of the shaft above lifts as the cage comes into the light of the ring
        player.removePotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS);
        seat.addPassenger(player);
        rides.put(player.getUniqueId(), ride);
        player.playSound(at, Sound.BLOCK_CHAIN_STEP, SoundCategory.PLAYERS, 0.8f, 0.6f);
        lv.cast().crank(true);
    }

    /** The freer of the two cages; when both are as busy, the one on the side the player stands on. */
    private int lane(Player player) {
        int west = 0;
        int east = 0;
        for (Ride ride : rides.values()) {
            if (ride.lane == 0) {
                west++;
            } else {
                east++;
            }
        }
        if (west != east) {
            return west < east ? 0 : 1;
        }
        return player.getLocation().getX() < CAGE_X ? 0 : 1;
    }

    private void cage(Ride ride, World world, Location at) {
        BlockData deck = Material.DARK_OAK_PLANKS.createBlockData();
        BlockData copper = Material.WAXED_CUT_COPPER.createBlockData();
        BlockData metal = Material.WAXED_COPPER_BLOCK.createBlockData();
        BlockData iron = Material.IRON_BLOCK.createBlockData();
        BlockData post = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=y]");
        BlockData beamX = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=x]");
        BlockData beamZ = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=z]");
        BlockData lamp = Bukkit.createBlockData("minecraft:lantern[hanging=true]");
        float hx = 1.0f;    // half the cage's width (x)
        float hz = 1.4f;    // half its depth (z)
        // The deck under the feet, a copper rim round it.
        box(ride, world, at, deck, -hx, -0.2f, -hz, 2 * hx, 0.2f, 2 * hz);
        box(ride, world, at, copper, -hx - 0.06f, -0.27f, -hz - 0.06f, 2 * hx + 0.12f, 0.15f, 0.12f);
        box(ride, world, at, copper, -hx - 0.06f, -0.27f, hz - 0.06f, 2 * hx + 0.12f, 0.15f, 0.12f);
        box(ride, world, at, copper, -hx - 0.06f, -0.27f, -hz + 0.06f, 0.12f, 0.15f, 2 * hz - 0.12f);
        box(ride, world, at, copper, hx - 0.06f, -0.27f, -hz + 0.06f, 0.12f, 0.15f, 2 * hz - 0.12f);
        // A timber on each corner, a frame on top of them.
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                box(ride, world, at, post, sx > 0 ? hx - 0.2f : -hx, 0f, sz > 0 ? hz - 0.2f : -hz, 0.2f, 2.5f, 0.2f);
            }
        }
        box(ride, world, at, beamX, -hx, 2.5f, -hz, 2 * hx, 0.18f, 0.2f);
        box(ride, world, at, beamX, -hx, 2.5f, hz - 0.2f, 2 * hx, 0.18f, 0.2f);
        box(ride, world, at, beamZ, -hx, 2.5f, -hz + 0.2f, 0.2f, 0.18f, 2 * hz - 0.4f);
        box(ride, world, at, beamZ, hx - 0.2f, 2.5f, -hz + 0.2f, 0.2f, 0.18f, 2 * hz - 0.4f);
        // The roof: two steps of copper and a ridge.
        box(ride, world, at, copper, -hx - 0.2f, 2.68f, -hz - 0.2f, 2 * hx + 0.4f, 0.1f, 2 * hz + 0.4f);
        box(ride, world, at, copper, -hx + 0.25f, 2.78f, -hz + 0.15f, 2 * hx - 0.5f, 0.1f, 2 * hz - 0.3f);
        box(ride, world, at, metal, -0.14f, 2.88f, -hz + 0.35f, 0.28f, 0.1f, 2 * hz - 0.7f);
        // Thin rails: two on each long side, one across each end.
        for (int sx = -1; sx <= 1; sx += 2) {
            float rx = sx > 0 ? hx - 0.13f : -hx + 0.06f;
            box(ride, world, at, metal, rx, 0.55f, -hz + 0.2f, 0.07f, 0.07f, 2 * hz - 0.4f);
            box(ride, world, at, metal, rx, 1.0f, -hz + 0.2f, 0.07f, 0.07f, 2 * hz - 0.4f);
        }
        box(ride, world, at, metal, -hx + 0.2f, 1.0f, -hz + 0.06f, 2 * hx - 0.4f, 0.07f, 0.07f);
        box(ride, world, at, metal, -hx + 0.2f, 1.0f, hz - 0.13f, 2 * hx - 0.4f, 0.07f, 0.07f);
        // A lantern under the roof.
        box(ride, world, at, lamp, -0.3f, 2.08f, -0.3f, 0.6f, 0.6f, 0.6f);
        // The yoke: a beam over the roof from one chain to the other, an iron shoe round each chain. The two cages
        // share the middle chain, so each keeps to its own side of it (north or south) and they never overlap.
        float west = (float) ((ride.lane == 0 ? -CHAIN_OFF : 0.0) - (ride.lane == 0 ? -LANE_OFF : LANE_OFF));
        float east = (float) ((ride.lane == 0 ? 0.0 : CHAIN_OFF) - (ride.lane == 0 ? -LANE_OFF : LANE_OFF));
        float zo = ride.lane == 0 ? -0.26f : 0.02f;
        box(ride, world, at, beamX, west - 0.2f, 3.0f, zo, east - west + 0.4f, 0.2f, 0.24f);
        box(ride, world, at, post, -0.1f, 2.9f, zo, 0.2f, 0.12f, 0.24f);
        box(ride, world, at, iron, west - 0.2f, 2.92f, zo, 0.4f, 0.36f, 0.24f);
        box(ride, world, at, iron, east - 0.2f, 2.92f, zo, 0.4f, 0.36f, 0.24f);
    }

    /** One box of the cage: its low corner (relative to the cage's middle at floor height) and its size. */
    private void box(Ride ride, World world, Location at, BlockData data, float x, float y, float z, float w, float h, float d) {
        part(ride, world, at, data, new Vector3f(x, y, z), new Vector3f(w, h, d));
    }

    private void part(Ride ride, World world, Location at, BlockData data, Vector3f translation, Vector3f scale) {
        translation.y -= (float) SEAT_UP;
        BlockDisplay d = world.spawn(at, BlockDisplay.class, b -> {
            b.setPersistent(false);
            b.addScoreboardTag(Lullveins.PROP_TAG);
            b.setBlock(data);
            b.setViewRange(4.0f);
            b.setBrightness(new Display.Brightness(13, 15));
            b.setTransformation(new Transformation(translation, new Quaternionf(), scale, new Quaternionf()));
        });
        ride.seat.addPassenger(d);
        ride.parts.add(d);
    }

    void tick() {
        if (rides.isEmpty()) {
            return;
        }
        for (Ride ride : List.copyOf(rides.values())) {
            ride.age++;
            if (!ride.player.isOnline() || !ride.seat.isValid() || !lv.isLull(ride.player.getWorld())) {
                end(ride, false);
                continue;
            }
            // Off the seat some other way (a teleport, a dash, a staff /tp): the ride ends where they are, so the
            // empty cage never pulls them back to the landing on arrival.
            if (!ride.seat.equals(ride.player.getVehicle())) {
                end(ride, false);
                continue;
            }
            if (ride.age < 12) {
                // A short jolt while the brake lets go.
                continue;
            }
            double dir = Math.signum(ride.targetY - ride.y);
            double left = Math.abs(ride.targetY - ride.y);
            // Ease in over the first second, ease out over the last four blocks.
            double easeIn = ride.from == ride.to ? 1.0 : Math.min(1.0, 0.2 + (ride.age - 12) / 20.0);
            double easeOut = left < 4 ? Math.max(0.35, left / 4.0) : 1.0;
            double step = Math.min(left, SPEED * Math.min(easeIn, easeOut));
            ride.y += dir * step;
            Location next = ride.seat.getLocation();
            next.setY(ride.y + SEAT_UP);
            ride.seat.teleport(next, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            if (ride.age % 14 == 0) {
                ride.player.playSound(next, Sound.BLOCK_CHAIN_STEP, SoundCategory.PLAYERS, 0.6f, 0.6f + ThreadLocalRandom.current().nextFloat() * 0.2f);
            }
            if (left <= 0.001) {
                end(ride, true);
            }
        }
        if (rides.isEmpty()) {
            lv.cast().crank(false);
        }
    }

    private void end(Ride ride, boolean arrived) {
        rides.remove(ride.player.getUniqueId());
        ride.arriving = true;
        World world = lv.world();
        if (ride.player.isOnline()) {
            ride.seat.removePassenger(ride.player);
            if (arrived && world != null) {
                ride.player.teleport(ride.to.landing(world));
                ride.player.setFallDistance(0f);
                ride.player.playSound(ride.player.getLocation(), Sound.BLOCK_IRON_DOOR_OPEN, SoundCategory.PLAYERS, 0.7f, 0.9f);
                boolean de = LullText.de(ride.player);
                ActionBarLane.show(ride.player, LullText.c("§eKalle §8» §7" + (de ? "Endstation " : "Last stop, ") + ride.to.label(de) + "§7!"), 50);
            }
        }
        for (Entity part : ride.parts) {
            part.remove();
        }
        ride.seat.remove();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Ride ride = rides.get(player.getUniqueId());
        if (ride != null && !ride.arriving && event.getDismounted().equals(ride.seat) && player.isOnline()) {
            event.setCancelled(true);
        }
    }

    void shutdown() {
        for (Ride ride : List.copyOf(rides.values())) {
            end(ride, true);
        }
        rides.clear();
    }

    /** True when {@code at} is inside the open shaft (a player who logged out mid-ride lands there). */
    static boolean inShaft(Location at) {
        return Math.abs(at.getX() - CAGE_X) < LullShape.LIFT_WIDE + 1.2 && Math.abs(at.getZ() - CAGE_Z) < 2.2;
    }

    private static final String[] KALLE_EN = {
            "Hold on! The crank has moods.",
            "Don't look down. Or do, it's pretty.",
            "Chain's fine. Mostly. Probably.",
            "Forty years on this crank and I've lost nobody. Well. Hardly anybody.",
            "If it squeaks, that's the chain singing. It likes you.",
    };
    private static final String[] KALLE_DE = {
            "Festhalten! Die Kurbel hat Launen.",
            "Nicht runtergucken. Oder doch, ist hübsch.",
            "Die Kette hält. Meistens. Bestimmt.",
            "Vierzig Jahre an der Kurbel und keinen verloren. Na ja. Fast keinen.",
            "Wenn's quietscht, singt die Kette. Die mag dich.",
    };

    static String kalleLineEn() {
        return KALLE_EN[ThreadLocalRandom.current().nextInt(KALLE_EN.length)];
    }

    static String kalleLineDe() {
        return KALLE_DE[ThreadLocalRandom.current().nextInt(KALLE_DE.length)];
    }
}
