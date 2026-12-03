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
        final Stop to;
        double y;
        final double targetY;
        boolean arriving;
        int age;

        Ride(Player player, ItemDisplay seat, Stop from, Stop to) {
            this.player = player;
            this.seat = seat;
            this.to = to;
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
        Location at = new Location(world, CAGE_X, from.y + SEAT_UP, CAGE_Z, 0f, 0f);
        ItemDisplay seat = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(Lullveins.PROP_TAG);
            d.setTeleportDuration(2);
            d.setViewRange(4.0f);
        });
        Ride ride = new Ride(player, seat, from, to);
        cage(ride, world, at);
        player.teleport(new Location(world, CAGE_X, from.y + 0.05, CAGE_Z, 0f, 0f));
        seat.addPassenger(player);
        rides.put(player.getUniqueId(), ride);
        player.playSound(at, Sound.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 1.0f, 0.6f);
        player.playSound(at, Sound.BLOCK_IRON_DOOR_CLOSE, SoundCategory.PLAYERS, 0.7f, 0.8f);
        boolean de = LullText.de(player);
        ActionBarLane.show(player, LullText.c("§eKalle §8» §7" + (de ? kalleLineDe() : kalleLineEn())), 80);
        lv.cast().crank(true);
    }

    private void cage(Ride ride, World world, Location at) {
        BlockData floor = Material.POLISHED_TUFF.createBlockData();
        BlockData post = Material.TUFF_BRICK_WALL.createBlockData();
        BlockData roof = Material.TUFF_BRICK_SLAB.createBlockData();
        BlockData bar = Material.IRON_BARS.createBlockData();
        BlockData lamp = Bukkit.createBlockData("minecraft:lantern[hanging=true]");
        // Floor under the feet, roof three blocks up, a post on each corner, bars on the sides, a lantern.
        part(ride, world, at, floor, new Vector3f(-1.5f, -0.25f, -1.5f), new Vector3f(3f, 0.25f, 3f));
        part(ride, world, at, roof, new Vector3f(-1.5f, 3.0f, -1.5f), new Vector3f(3f, 1f, 3f));
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                part(ride, world, at, post, new Vector3f(sx * 1.5f - 0.5f + (sx < 0 ? 0.25f : -0.25f), 0f,
                        sz * 1.5f - 0.5f + (sz < 0 ? 0.25f : -0.25f)), new Vector3f(1f, 3f, 1f));
            }
        }
        part(ride, world, at, bar, new Vector3f(-1.5f, 0f, -1.75f), new Vector3f(3f, 1.2f, 0.5f));
        part(ride, world, at, bar, new Vector3f(-1.5f, 0f, 1.25f), new Vector3f(3f, 1.2f, 0.5f));
        part(ride, world, at, bar, new Vector3f(-1.75f, 0f, -1.5f), new Vector3f(0.5f, 1.2f, 3f));
        part(ride, world, at, bar, new Vector3f(1.25f, 0f, -1.5f), new Vector3f(0.5f, 1.2f, 3f));
        part(ride, world, at, lamp, new Vector3f(-0.5f, 2.2f, -0.5f), new Vector3f(1f, 1f, 1f));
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
            double easeIn = Math.min(1.0, 0.2 + (ride.age - 12) / 20.0);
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
        return Math.abs(at.getX() - CAGE_X) < 2.2 && Math.abs(at.getZ() - CAGE_Z) < 2.2;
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
