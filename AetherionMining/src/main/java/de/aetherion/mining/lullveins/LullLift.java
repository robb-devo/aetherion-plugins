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
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Kalle's chain lift: one shaft beside the Heart, three stops (Hell's jetty, the Kernring, Heaven's jetty), and
 * since shape 5 a paternoster (Robb, second full run: "die ganze zeit ... links hoch und rechts runter fahren ...
 * spieler quasi drauf springen ... hält kurz auf jeder etage ... wirft er den spieler smart raus"): the west lane
 * only goes up, the east lane only goes down, two cages on each, half a round apart. A cage rises out of Hell's
 * floor (or comes down out of the winding house over Heaven), waits a moment at every stop and is gone again at the
 * far end. Nobody calls it: the rail is open in front of each lane, and whoever steps off the landing into a
 * waiting cage rides it. Sneak at a stop to get off; at the last stop the cage sets everybody down.
 *
 * <p>A cage is display blocks on an invisible carrier; a rider sits on a seat of their own that keeps pace with it,
 * so the client moves them smoothly. Stepping into the open shaft where no cage waits is harmless: a nudge back to
 * the landing, and whoever is in the shaft between two stops without a cage stands on the landing above again.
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

    /** Blocks per tick (seven blocks a second). */
    private static final double SPEED = 0.35;
    /** Ticks a cage waits at a stop. */
    private static final int DWELL = 70;
    private static final double CAGE_X = LullShape.CX + 0.5;
    /** The two lanes: this far west (up) and east (down) of the middle chain (their own middles). */
    private static final double LANE_OFF = 1.25;
    /** From the middle chain to the outer ones. */
    private static final double CHAIN_OFF = LullShape.LIFT_WIDE + 1.0;
    private static final double CAGE_Z = LullShape.LIFT_Z + 0.5;
    /** A rider sits lower than the seat: lift the seat so their feet land on the cage floor. */
    private static final double SEAT_UP = 0.55;
    /**
     * A cage starts this far under Hell's stop (under the dark at the bottom of the pit) and ends this far over
     * Heaven's (in the dark inside the winding house): at both ends it is out of sight before it is taken off.
     */
    static final double UNDER = LullShape.PIT_DEEP + 3.5;
    static final double OVER = LullShape.HOUSE_UP + 0.4;
    /** Our own lamp (the miner's lamp on a hook of the world props): no vanilla lantern in the cage. */
    private static final int LAMP_MODEL = 8454;
    /** The open shaft between the landings (a player's middle): the jetties end at z -23, the ring's bridge at -20. */
    private static final double VOID_NORTH = LullShape.LIFT_Z - LullShape.LIFT_HALF;
    private static final double VOID_SOUTH = LullShape.LIFT_Z + LullShape.LIFT_HALF + 1.0;
    /** A cage is blocks only while a player is this close to the shaft (blocks, on the level). */
    private static final double SHOW_R = 44.0;
    /** The cage's blocks are drawn out to this view range (x 64 blocks). */
    private static final float CAGE_VIEW = 1.0f;
    /** How far over the Kernring a rider from Kalle's chain shaft on the isle starts the last stretch down. */
    private static final double ARRIVE_DROP = 9.0;

    private static final Stop[] UP = {Stop.HELL, Stop.RING, Stop.HEAVEN};
    private static final Stop[] DOWN = {Stop.HEAVEN, Stop.RING, Stop.HELL};

    private final Lullveins lv;
    private final List<Cage> cages = new ArrayList<>();
    private final Map<UUID, Cage> riding = new ConcurrentHashMap<>();
    /** Tick of the last hint or nudge per player, so neither comes every tick. */
    private final Map<UUID, Long> nudged = new HashMap<>();
    private boolean running;
    private long ticks;

    LullLift(Lullveins lv) {
        this.lv = lv;
    }

    private static final class Rider {
        final Player player;
        final ItemDisplay seat;
        final double dz;
        /** Set down here without asking (someone who came down Kalle's shaft from the isle); null = their choice. */
        final Stop exitAt;
        boolean leaving;

        Rider(Player player, ItemDisplay seat, double dz, Stop exitAt) {
            this.player = player;
            this.seat = seat;
            this.dz = dz;
            this.exitAt = exitAt;
        }
    }

    private final class Cage {
        /** 0 = west, up; 1 = east, down. */
        final int lane;
        /** A cage for one arrival from the isle: it is not sent round again. */
        final boolean extra;
        ItemDisplay carrier;
        final List<Display> parts = new ArrayList<>();
        final Map<UUID, Rider> riders = new HashMap<>();
        double y;
        /** The stop it heads for (index into its lane's stops); 3 = on its way out. */
        int next;
        /** Ticks left at the stop it stands at (0 = moving). */
        int dwell;
        /** Ticks until it starts its first round. */
        int wait;
        /** Ticks since it last left a stop (or started). */
        int age;

        Cage(int lane, boolean extra) {
            this.lane = lane;
            this.extra = extra;
        }

        Stop[] stops() {
            return lane == 0 ? UP : DOWN;
        }

        double x() {
            return CAGE_X + (lane == 0 ? -LANE_OFF : LANE_OFF);
        }

        double startY() {
            return lane == 0 ? Stop.HELL.y - UNDER : Stop.HEAVEN.y + OVER;
        }

        double endY() {
            return lane == 0 ? Stop.HEAVEN.y + OVER : Stop.HELL.y - UNDER;
        }

        /** The stop it stands at, or null while it moves. */
        Stop docked() {
            return dwell > 0 && next < 3 ? stops()[next] : null;
        }

        boolean live() {
            return carrier != null && carrier.isValid();
        }
    }

    boolean riding(Player player) {
        return player != null && riding.containsKey(player.getUniqueId());
    }

    boolean anyRide() {
        return !riding.isEmpty();
    }

    // ── The round ────────────────────────────────────────────────────────────────────────────────────────────

    /** Ticks one cage takes for a whole round (the same sums as {@link #move}, without a cage). */
    private static int roundTicks() {
        double y = Stop.HELL.y - UNDER;
        int ticks = 0;
        int age = 0;
        for (int next = 0; next <= 3; next++) {
            double target = next < 3 ? UP[next].y : Stop.HEAVEN.y + OVER;
            while (target - y > 0.001) {
                y += step(target - y, age++, next < 3);
                ticks++;
            }
            if (next < 3) {
                ticks += DWELL;
                age = 0;
            }
        }
        return ticks;
    }

    /** How far a cage goes this tick: easing in after a stop, easing out over the last four blocks before one. */
    private static double step(double left, int age, boolean toStop) {
        double easeIn = Math.min(1.0, 0.2 + age / 20.0);
        double easeOut = toStop && left < 4 ? Math.max(0.3, left / 4.0) : 1.0;
        return Math.min(left, SPEED * Math.min(easeIn, easeOut));
    }

    /** The two lanes lie in two chunks (the border runs along the middle chain): each cage minds its own. */
    private static boolean loaded(World world, Cage cage) {
        return world.isChunkLoaded((int) Math.floor(cage.x()) >> 4, LullShape.LIFT_Z >> 4);
    }

    private void start() {
        int half = roundTicks() / 2;
        World world = lv.world();
        for (int lane = 0; lane < 2; lane++) {
            for (int k = 0; k < 2; k++) {
                Cage cage = new Cage(lane, false);
                cage.y = cage.startY();
                // the two lanes a quarter round apart, so the stops are served in turn; the cages start out spread
                // along their round already (run on as numbers), so the first one is never half a round away
                int phase = k * half + lane * (half / 2);
                for (int t = 0; t < phase; t++) {
                    move(cage, world, false);
                }
                cages.add(cage);
            }
        }
        running = true;
        lv.cast().crank(true);
    }

    /** True when a player in the Lullveins is close enough to the shaft to see a cage. */
    private static boolean nearShaft(World world) {
        for (Player player : world.getPlayers()) {
            Location at = player.getLocation();
            double dx = at.getX() - CAGE_X;
            double dz = at.getZ() - CAGE_Z;
            if (dx * dx + dz * dz < SHOW_R * SHOW_R) {
                return true;
            }
        }
        return false;
    }

    /** Takes every cage off the chains (nobody is here, or the shaft's chunks are not loaded). */
    private void stop() {
        World world = lv.world();
        for (Cage cage : cages) {
            for (Rider rider : List.copyOf(cage.riders.values())) {
                Stop near = nearestStop(cage.y);
                setDown(cage, rider, world != null && rider.player.isOnline() && lv.isLull(rider.player.getWorld()) ? near : null);
            }
            strike(cage);
        }
        cages.clear();
        riding.clear();
        running = false;
        if (lv.cast() != null) {
            lv.cast().crank(false);
        }
    }

    void tick() {
        ticks++;
        World world = lv.world();
        if (world == null) {
            return;
        }
        if (world.getPlayers().isEmpty()) {
            if (running) {
                stop();
            }
            return;
        }
        if (!running) {
            start();
        }
        boolean shown = nearShaft(world);
        for (Cage cage : List.copyOf(cages)) {
            move(cage, world, shown);
        }
        for (Player player : world.getPlayers()) {
            if (!riding(player)) {
                shaft(player, world);
            }
        }
    }

    /**
     * One tick of a cage's round. 2026-12-09 (Robb's run: "die FPS in den Lullveins sind grauenhaft, seit der
     * Paternoster die ganze Zeit fährt"): the round always runs on as numbers, but the cage is blocks only while
     * somebody is near the shaft ({@code shown}); everywhere else in the Lullveins there is nothing to draw.
     */
    private void move(Cage cage, World world, boolean shown) {
        if (cage.wait > 0) {
            cage.wait--;
            return;
        }
        boolean show = shown && world != null && loaded(world, cage);
        if (show && !cage.live()) {
            cage.riders.clear();
            build(cage, world);
        } else if (!show && cage.live()) {
            hide(cage);
        }
        boolean live = cage.live();
        if (live) {
            riders(cage, world);
        }
        if (cage.dwell > 0) {
            cage.dwell--;
            if (cage.dwell == 0) {
                Stop here = cage.stops()[cage.next];
                if (cage.next == 2) {
                    // The end of the line: nobody rides on into the rock or the winding house.
                    for (Rider rider : List.copyOf(cage.riders.values())) {
                        setDown(cage, rider, here);
                        boolean de = LullText.de(rider.player);
                        ActionBarLane.show(rider.player, LullText.c("§eKalle §8» §7" + (de ? "Endstation " : "Last stop, ") + here.label(de) + "§7!"), 50);
                    }
                }
                cage.next++;
                cage.age = 0;
                if (live) {
                    sound(cage, world, Sound.BLOCK_CHAIN_PLACE, 0.8f, 0.6f);
                }
            }
            return;
        }
        boolean toStop = cage.next < 3;
        double target = toStop ? cage.stops()[cage.next].y : cage.endY();
        double left = Math.abs(target - cage.y);
        double step = step(left, cage.age++, toStop);
        cage.y += Math.signum(target - cage.y) * step;
        if (live) {
            place(cage);
        }
        if (live && cage.age % 14 == 0) {
            for (Rider rider : cage.riders.values()) {
                rider.player.playSound(rider.player.getLocation(), Sound.BLOCK_CHAIN_STEP, SoundCategory.PLAYERS, 0.6f,
                        0.6f + ThreadLocalRandom.current().nextFloat() * 0.2f);
            }
        }
        if (Math.abs(target - cage.y) > 0.001) {
            return;
        }
        if (toStop) {
            Stop here = cage.stops()[cage.next];
            cage.dwell = DWELL;
            if (live) {
                sound(cage, world, Sound.BLOCK_IRON_DOOR_OPEN, 0.7f, 0.9f);
            }
            for (Rider rider : List.copyOf(cage.riders.values())) {
                boolean de = LullText.de(rider.player);
                if (rider.exitAt == here) {
                    setDown(cage, rider, here);
                } else if (cage.next < 2) {
                    ActionBarLane.show(rider.player, LullText.c(here.label(de) + " §8· §7"
                            + (de ? "Schleichen zum Aussteigen" : "sneak to get off")), DWELL);
                }
            }
            return;
        }
        // Out of sight at the far end: an extra cage is done, the others start their round again.
        strike(cage);
        if (cage.extra) {
            cages.remove(cage);
            return;
        }
        cage.y = cage.startY();
        cage.next = 0;
        cage.age = 0;
    }

    /** Nobody near enough to see it: its blocks go and it runs on as numbers (anyone still on it gets off first). */
    private void hide(Cage cage) {
        for (Rider rider : List.copyOf(cage.riders.values())) {
            setDown(cage, rider, rider.player.isOnline() && lv.isLull(rider.player.getWorld()) ? nearestStop(cage.y) : null);
        }
        strike(cage);
    }

    /** Moves the cage's carrier and every rider's seat to its height. */
    private void place(Cage cage) {
        Location at = cage.carrier.getLocation();
        at.setY(cage.y + SEAT_UP);
        cage.carrier.teleport(at, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        for (Rider rider : cage.riders.values()) {
            if (rider.seat.isValid()) {
                Location seat = rider.seat.getLocation();
                seat.setY(cage.y + SEAT_UP);
                rider.seat.teleport(seat, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            }
        }
    }

    /** Riders who are gone some other way (logged out, a teleport, a staff /tp) leave the list; nobody is pulled back. */
    private void riders(Cage cage, World world) {
        for (Rider rider : List.copyOf(cage.riders.values())) {
            Player player = rider.player;
            if (rider.leaving) {
                // getting off at this stop: set down on the landing a tick after the dismount
                continue;
            }
            if (!player.isOnline() || !rider.seat.isValid() || !lv.isLull(player.getWorld())
                    || !rider.seat.equals(player.getVehicle())) {
                setDown(cage, rider, null);
            }
        }
    }

    private void sound(Cage cage, World world, Sound sound, float volume, float pitch) {
        Location at = new Location(world, cage.x(), cage.y, CAGE_Z);
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(at) < 14 * 14) {
                player.playSound(at, sound, SoundCategory.PLAYERS, volume, pitch);
            }
        }
    }

    // ── On and off ───────────────────────────────────────────────────────────────────────────────────────────

    /** A player near the shaft who rides nothing: into a waiting cage, or back out of the open shaft. */
    private void shaft(Player player, World world) {
        Location at = player.getLocation();
        if (Math.abs(at.getX() - CAGE_X) > LullShape.LIFT_WIDE + 1.9 || at.getZ() < VOID_NORTH - 1.5 || at.getZ() > VOID_SOUTH + 1.5) {
            return;
        }
        if (player.getGameMode() == GameMode.SPECTATOR || player.isFlying() || player.isDead()) {
            return;
        }
        boolean inVoid = at.getZ() > VOID_NORTH && at.getZ() < VOID_SOUTH;
        if (!inVoid) {
            return;
        }
        for (Cage cage : cages) {
            Stop here = cage.docked();
            if (here == null || !cage.live() || Math.abs(at.getX() - cage.x()) > 1.3 || Math.abs(at.getY() - cage.y) > 1.3) {
                continue;
            }
            if (cage.next == 2 || cage.dwell < 6) {
                // It only sets down here (or is about to leave): the next one, or the other lane.
                break;
            }
            board(cage, player, world, null);
            boolean de = LullText.de(player);
            Stop[] stops = cage.stops();
            ActionBarLane.show(player, LullText.c("§eKalle §8» §7" + (de ? kalleLineDe() : kalleLineEn())), 60);
            Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
                if (player.isOnline() && riding(player)) {
                    ActionBarLane.show(player, LullText.c((cage.lane == 0 ? "§a▲ " : "§c▼ ") + stops[2].label(de) + " §8· §7"
                            + (de ? "an jeder Station: Schleichen zum Aussteigen" : "at every stop: sneak to get off")), 70);
                }
            }, 62L);
            return;
        }
        // No cage to take them. By a stop: a nudge back onto the landing. Between two stops: the landing above.
        Stop near = nearestStop(at.getY());
        if (at.getY() >= near.y - 1.5 && at.getY() <= near.y + 3.5) {
            double back = near.landZ < CAGE_Z ? -0.45 : 0.45;
            player.setVelocity(new Vector(0.0, 0.3, back));
            player.setFallDistance(0f);
        } else {
            Stop above = near;
            for (Stop stop : UP) {
                if (stop.y >= at.getY()) {
                    above = stop;
                    break;
                }
            }
            player.teleport(above.landing(world));
            player.setFallDistance(0f);
        }
        long last = nudged.getOrDefault(player.getUniqueId(), -100L);
        if (ticks - last > 50) {
            nudged.put(player.getUniqueId(), ticks);
            boolean de = LullText.de(player);
            ActionBarLane.show(player, LullText.c("§eKalle §8» §7" + (de
                    ? "Wart auf den Korb! Links geht's rauf, rechts runter."
                    : "Wait for the cage! Left goes up, right goes down.")), 50);
            player.playSound(at, Sound.BLOCK_CHAIN_HIT, SoundCategory.PLAYERS, 0.8f, 0.7f);
        }
    }

    private static Stop nearestStop(double y) {
        Stop near = Stop.RING;
        for (Stop stop : UP) {
            if (Math.abs(stop.y - y) < Math.abs(near.y - y)) {
                near = stop;
            }
        }
        return near;
    }

    /** Seats {@code player} in the cage: the freer half of its deck. */
    private void board(Cage cage, Player player, World world, Stop exitAt) {
        int north = 0;
        int south = 0;
        for (Rider rider : cage.riders.values()) {
            if (rider.dz < 0) {
                north++;
            } else {
                south++;
            }
        }
        double dz = north <= south ? -0.55 : 0.55;
        Location at = new Location(world, cage.x(), cage.y + SEAT_UP, CAGE_Z + dz, 0f, 0f);
        ItemDisplay seat = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(Lullveins.PROP_TAG);
            d.setTeleportDuration(2);
            d.setViewRange(2.0f);
        });
        Rider rider = new Rider(player, seat, dz, exitAt);
        player.setFallDistance(0f);
        seat.addPassenger(player);
        cage.riders.put(player.getUniqueId(), rider);
        riding.put(player.getUniqueId(), cage);
        player.playSound(at, Sound.BLOCK_IRON_DOOR_CLOSE, SoundCategory.PLAYERS, 0.7f, 0.8f);
    }

    /** Takes the rider off the cage; with a stop they stand on its landing, without one they stay where they are. */
    private void setDown(Cage cage, Rider rider, Stop at) {
        cage.riders.remove(rider.player.getUniqueId(), rider);
        riding.remove(rider.player.getUniqueId(), cage);
        rider.leaving = true;
        World world = lv.world();
        Player player = rider.player;
        if (player.isOnline() && rider.seat.isValid() && rider.seat.equals(player.getVehicle())) {
            rider.seat.removePassenger(player);
        }
        rider.seat.remove();
        if (at != null && world != null && player.isOnline() && lv.isLull(player.getWorld())) {
            player.teleport(at.landing(world));
            player.setFallDistance(0f);
            player.playSound(player.getLocation(), Sound.BLOCK_IRON_DOOR_OPEN, SoundCategory.PLAYERS, 0.7f, 0.9f);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Cage cage = riding.get(player.getUniqueId());
        Rider rider = cage == null ? null : cage.riders.get(player.getUniqueId());
        if (rider == null || rider.leaving || !event.getDismounted().equals(rider.seat) || !player.isOnline()) {
            return;
        }
        Stop here = cage.docked();
        if (here == null) {
            // Between two stops nobody gets off (the shaft is long).
            event.setCancelled(true);
            return;
        }
        // At a stop: off the seat and onto the landing, a tick later (the dismount itself puts them beside the seat).
        rider.leaving = true;
        Bukkit.getScheduler().runTask(lv.plugin(), () -> setDown(cage, rider, here));
    }

    // ── Arriving down Kalle's chain shaft from the isle ──────────────────────────────────────────────────────

    /** The cage on its way from Heaven to the Kernring that an arrival can ride the rest of the way, or null. */
    private Cage comingDown() {
        for (Cage cage : cages) {
            if (cage.lane == 1 && cage.live() && cage.wait == 0 && cage.next == 1 && cage.dwell == 0
                    && cage.y > Stop.RING.y + 4 && cage.y < Stop.HEAVEN.y - 1) {
                return cage;
            }
        }
        return null;
    }

    /** True when a cage of the down lane is at the Kernring or close to it (no room for an extra one). */
    private boolean ringBusy() {
        for (Cage cage : cages) {
            if (cage.lane == 1 && cage.wait == 0 && Math.abs(cage.y - Stop.RING.y) < ARRIVE_DROP + 6) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where someone who rode Kalle's chain shaft down from the isle comes in (Robb 2026-12-04: "vor dem fahrstuhl
     * ankommen"): in the cage that is coming down to the Kernring, else in a cage of their own over the Kernring,
     * and when a cage stands at the ring already, on the landing in front of it. {@link #arrive(Player)} takes it
     * from there.
     */
    Location arrivalStart(World world) {
        Cage cage = comingDown();
        if (cage != null) {
            return new Location(world, cage.x(), cage.y + 0.05, CAGE_Z, 0f, 0f);
        }
        if (ringBusy()) {
            return Stop.RING.landing(world);
        }
        return new Location(world, CAGE_X + LANE_OFF, Stop.RING.y + ARRIVE_DROP + 0.05, CAGE_Z, 0f, 0f);
    }

    /** The last stretch of the shaft: a cage brings them down to the Kernring and sets them down in front of the lift. */
    void arrive(Player player) {
        World world = lv.world();
        if (world == null || player == null || riding(player) || !lv.isLull(player.getWorld())) {
            return;
        }
        // the dark of the shaft above lifts as the cage comes into the light of the ring
        player.removePotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS);
        player.setFallDistance(0f);
        double feet = player.getLocation().getY();
        if (feet < Stop.RING.y + 2) {
            return;
        }
        if (!running) {
            // the first one down here: the lift starts with them
            start();
        }
        Cage cage = comingDown();
        if (cage == null || Math.abs(cage.y - feet) > 4.0) {
            if (ringBusy()) {
                player.teleport(Stop.RING.landing(world));
                return;
            }
            cage = new Cage(1, true);
            cage.y = feet;
            cage.next = 1;
            // no brake jolt: they come in moving
            cage.age = 20;
            build(cage, world);
            cages.add(cage);
        }
        board(cage, player, world, Stop.RING);
        player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_STEP, SoundCategory.PLAYERS, 0.8f, 0.6f);
    }

    // ── The cage ─────────────────────────────────────────────────────────────────────────────────────────────

    /** Takes the cage's blocks off the chains (its riders are set down first by whoever calls this). */
    private void strike(Cage cage) {
        for (Entity part : cage.parts) {
            part.remove();
        }
        cage.parts.clear();
        if (cage.carrier != null) {
            cage.carrier.remove();
            cage.carrier = null;
        }
    }

    private void build(Cage cage, World world) {
        strike(cage);
        Location at = new Location(world, cage.x(), cage.y + SEAT_UP, CAGE_Z, 0f, 0f);
        cage.carrier = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(Lullveins.PROP_TAG);
            d.setTeleportDuration(2);
            d.setViewRange(CAGE_VIEW);
        });
        BlockData deck = Material.DARK_OAK_PLANKS.createBlockData();
        BlockData copper = Material.WAXED_CUT_COPPER.createBlockData();
        BlockData metal = Material.WAXED_COPPER_BLOCK.createBlockData();
        BlockData iron = Material.IRON_BLOCK.createBlockData();
        BlockData post = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=y]");
        BlockData beamX = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=x]");
        BlockData beamZ = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=z]");
        float hx = 1.0f;    // half the cage's width (x)
        float hz = 1.4f;    // half its depth (z)
        // The deck under the feet, a copper rim round it.
        box(cage, world, at, deck, -hx, -0.2f, -hz, 2 * hx, 0.2f, 2 * hz);
        box(cage, world, at, copper, -hx - 0.06f, -0.27f, -hz - 0.06f, 2 * hx + 0.12f, 0.15f, 0.12f);
        box(cage, world, at, copper, -hx - 0.06f, -0.27f, hz - 0.06f, 2 * hx + 0.12f, 0.15f, 0.12f);
        box(cage, world, at, copper, -hx - 0.06f, -0.27f, -hz + 0.06f, 0.12f, 0.15f, 2 * hz - 0.12f);
        box(cage, world, at, copper, hx - 0.06f, -0.27f, -hz + 0.06f, 0.12f, 0.15f, 2 * hz - 0.12f);
        // A timber on each corner, a frame on top of them.
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                box(cage, world, at, post, sx > 0 ? hx - 0.2f : -hx, 0f, sz > 0 ? hz - 0.2f : -hz, 0.2f, 2.5f, 0.2f);
            }
        }
        box(cage, world, at, beamX, -hx, 2.5f, -hz, 2 * hx, 0.18f, 0.2f);
        box(cage, world, at, beamX, -hx, 2.5f, hz - 0.2f, 2 * hx, 0.18f, 0.2f);
        box(cage, world, at, beamZ, -hx, 2.5f, -hz + 0.2f, 0.2f, 0.18f, 2 * hz - 0.4f);
        box(cage, world, at, beamZ, hx - 0.2f, 2.5f, -hz + 0.2f, 0.2f, 0.18f, 2 * hz - 0.4f);
        // The roof: two steps of copper and a ridge.
        box(cage, world, at, copper, -hx - 0.2f, 2.68f, -hz - 0.2f, 2 * hx + 0.4f, 0.1f, 2 * hz + 0.4f);
        box(cage, world, at, copper, -hx + 0.25f, 2.78f, -hz + 0.15f, 2 * hx - 0.5f, 0.1f, 2 * hz - 0.3f);
        box(cage, world, at, metal, -0.14f, 2.88f, -hz + 0.35f, 0.28f, 0.1f, 2 * hz - 0.7f);
        // Thin rails: two on each long side, one across each end.
        for (int sx = -1; sx <= 1; sx += 2) {
            float rx = sx > 0 ? hx - 0.13f : -hx + 0.06f;
            box(cage, world, at, metal, rx, 0.55f, -hz + 0.2f, 0.07f, 0.07f, 2 * hz - 0.4f);
            box(cage, world, at, metal, rx, 1.0f, -hz + 0.2f, 0.07f, 0.07f, 2 * hz - 0.4f);
        }
        box(cage, world, at, metal, -hx + 0.2f, 1.0f, -hz + 0.06f, 2 * hx - 0.4f, 0.07f, 0.07f);
        box(cage, world, at, metal, -hx + 0.2f, 1.0f, hz - 0.13f, 2 * hx - 0.4f, 0.07f, 0.07f);
        // Our lamp on its hook under the roof.
        ItemDisplay lamp = world.spawn(at, ItemDisplay.class, i -> {
            i.setPersistent(false);
            i.addScoreboardTag(Lullveins.PROP_TAG);
            i.setItemStack(lampItem());
            i.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            i.setViewRange(CAGE_VIEW);
            i.setBrightness(new Display.Brightness(15, 15));
            i.setTransformation(new Transformation(new Vector3f(0f, 2.18f - (float) SEAT_UP, 0f), new Quaternionf(),
                    new Vector3f(1.2f), new Quaternionf()));
        });
        cage.carrier.addPassenger(lamp);
        cage.parts.add(lamp);
        // The yoke: a beam over the roof from one chain to the other, an iron shoe round each chain. The two cages
        // share the middle chain, so each keeps to its own side of it (north or south) and they never overlap.
        float west = (float) ((cage.lane == 0 ? -CHAIN_OFF : 0.0) - (cage.lane == 0 ? -LANE_OFF : LANE_OFF));
        float east = (float) ((cage.lane == 0 ? 0.0 : CHAIN_OFF) - (cage.lane == 0 ? -LANE_OFF : LANE_OFF));
        float zo = cage.lane == 0 ? -0.26f : 0.02f;
        box(cage, world, at, beamX, west - 0.2f, 3.0f, zo, east - west + 0.4f, 0.2f, 0.24f);
        box(cage, world, at, post, -0.1f, 2.9f, zo, 0.2f, 0.12f, 0.24f);
        box(cage, world, at, iron, west - 0.2f, 2.92f, zo, 0.4f, 0.36f, 0.24f);
        box(cage, world, at, iron, east - 0.2f, 2.92f, zo, 0.4f, 0.36f, 0.24f);
    }

    /** The miner's lamp of the world props (an item model; its hook is at the top of its cell). */
    static org.bukkit.inventory.ItemStack lampItem() {
        org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(Material.TURTLE_SCUTE);
        org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(LAMP_MODEL);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** One box of the cage: its low corner (relative to the cage's middle at floor height) and its size. */
    private void box(Cage cage, World world, Location at, BlockData data, float x, float y, float z, float w, float h, float d) {
        Vector3f translation = new Vector3f(x, y - (float) SEAT_UP, z);
        BlockDisplay part = world.spawn(at, BlockDisplay.class, b -> {
            b.setPersistent(false);
            b.addScoreboardTag(Lullveins.PROP_TAG);
            b.setBlock(data);
            b.setViewRange(CAGE_VIEW);
            b.setBrightness(new Display.Brightness(13, 15));
            b.setTransformation(new Transformation(translation, new Quaternionf(), new Vector3f(w, h, d), new Quaternionf()));
        });
        cage.carrier.addPassenger(part);
        cage.parts.add(part);
    }

    void shutdown() {
        stop();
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
