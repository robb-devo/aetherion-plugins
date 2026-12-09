package de.aetherion.mining.lullveins;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Stollen's shafts without a ladder (Robb 2026-12-09: "diese ladder mit up und down, evt durch ne art kleine custom
 * sache ersetzen. iwas, das je zum himmel und hölle passt. kleiner schneller teleport oder so, idk, mit effekt? oder
 * einfaches smoothes gleiten? ... aber iwas anderes, als ne stumpfe treppe").
 * <p>
 * Step into a shaft's opening and an unseen seat carries you down, easing in and out; jump at a shaft's foot and it
 * carries you up and sets you down on the floor beside the opening. Heaven chimes, Hell breathes. The ladders are gone
 * from the shape (version 6), the signs over each shaft say which way and how.
 */
final class LullGlide implements Listener {

    /** The seat stands this far over the rider's feet (same small marker stand as the island pads). */
    private static final double SEAT_UP = 0.6;
    /** Ticks per block of height, and the shortest ride. */
    private static final double TICKS_PER_BLOCK = 2.3;
    private static final int MIN_TICKS = 14;
    /** Share of an upward ride spent rising; the rest slides onto the floor beside the opening. */
    private static final double RISE_PART = 0.78;
    /** After a ride, the shaft leaves the player alone this long. */
    private static final long REST_TICKS = 16L;
    /** Half the opening (blocks from the shaft's centre line). */
    private static final double HALF = 1.25;

    /** One shaft in one district: its centre and the feet heights of its two floors. */
    record Spot(double x, double z, double upper, double lower, boolean heaven) {
    }

    private static final class Ride {
        final ArmorStand seat;
        final Location from;
        final Location to;
        final Location exit;
        final int ticks;
        int tick;

        Ride(ArmorStand seat, Location from, Location to, Location exit, int ticks) {
            this.seat = seat;
            this.from = from;
            this.to = to;
            this.exit = exit;
            this.ticks = ticks;
        }
    }

    private final Lullveins lv;
    private final List<Spot> spots = new ArrayList<>();
    private final Map<UUID, Ride> rides = new HashMap<>();
    private final Map<UUID, Long> restUntil = new HashMap<>();
    private long now;

    LullGlide(Lullveins lv) {
        this.lv = lv;
        int[][] shafts = LullMines.shafts();
        for (boolean heaven : new boolean[]{true, false}) {
            int top = heaven ? LullShape.HEAVEN_TOP : LullShape.HELL_TOP;
            for (int[] sh : shafts) {
                spots.add(new Spot(sh[0] + 0.5, sh[1] + 0.5,
                        top + LullMines.FLOOR[sh[2]] + 1.0, top + LullMines.FLOOR[sh[3]] + 1.0, heaven));
            }
        }
    }

    /** Every tick from {@link Lullveins#tick}: carries the riders, and catches anyone stepping into an opening. */
    void tick() {
        now++;
        if (!rides.isEmpty()) {
            for (UUID id : new ArrayList<>(rides.keySet())) {
                step(id);
            }
        }
        if (now % 2 != 0) {
            return;
        }
        World world = lv.world();
        if (world == null) {
            return;
        }
        for (Player player : world.getPlayers()) {
            if (!free(player)) {
                continue;
            }
            Location at = player.getLocation();
            Spot spot = spotAt(at);
            // Dropping through the opening: below the upper floor, above the lower one.
            if (spot != null && at.getY() < spot.upper() - 0.25 && at.getY() > spot.lower() + 1.2) {
                down(player, spot);
            }
        }
    }

    /** At a shaft's foot, a jump takes the player up. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        Player player = event.getPlayer();
        if (player.getWorld() != lv.world() || !free(player)) {
            return;
        }
        Location at = event.getFrom();
        Spot spot = spotAt(at);
        if (spot != null && Math.abs(at.getY() - spot.lower()) < 0.6) {
            up(player, spot);
        }
    }

    private boolean free(Player player) {
        if (rides.containsKey(player.getUniqueId()) || player.isInsideVehicle() || player.isFlying() || player.isDead()
                || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        Long rest = restUntil.get(player.getUniqueId());
        return rest == null || rest <= now;
    }

    private Spot spotAt(Location at) {
        for (Spot spot : spots) {
            if (Math.abs(at.getX() - spot.x()) <= HALF && Math.abs(at.getZ() - spot.z()) <= HALF
                    && at.getY() >= spot.lower() - 0.5 && at.getY() <= spot.upper() + 0.5) {
                return spot;
            }
        }
        return null;
    }

    private void down(Player player, Spot spot) {
        World world = player.getWorld();
        Location from = new Location(world, spot.x(), player.getLocation().getY(), spot.z());
        Location to = new Location(world, spot.x(), spot.lower(), spot.z());
        start(player, spot, from, to, null);
    }

    private void up(Player player, Spot spot) {
        World world = player.getWorld();
        Location exit = exit(world, spot, player.getLocation().getDirection());
        if (exit == null) {
            return;
        }
        Location from = new Location(world, spot.x(), spot.lower(), spot.z());
        Location to = new Location(world, spot.x(), spot.upper() + 0.35, spot.z());
        start(player, spot, from, to, exit);
    }

    /**
     * Where the upward ride sets the player down: a floor block two or three steps from the centre with room for a
     * body on it, the one nearest to where the player looks. Null when the shaft has no floor round it.
     */
    private static Location exit(World world, Spot spot, Vector look) {
        Location best = null;
        double bestDot = -2.0;
        int floorY = (int) Math.floor(spot.upper()) - 1;
        Vector flat = new Vector(look.getX(), 0, look.getZ());
        if (flat.lengthSquared() < 1.0E-4) {
            flat = new Vector(0, 0, 1);
        }
        flat.normalize();
        int[][] offsets = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {2, -2}, {-2, 2}, {-2, -2},
                {3, 0}, {-3, 0}, {0, 3}, {0, -3}};
        for (int[] o : offsets) {
            int bx = (int) Math.floor(spot.x()) + o[0];
            int bz = (int) Math.floor(spot.z()) + o[1];
            Block floor = world.getBlockAt(bx, floorY, bz);
            if (!floor.getType().isSolid() || !world.getBlockAt(bx, floorY + 1, bz).isPassable()
                    || !world.getBlockAt(bx, floorY + 2, bz).isPassable()) {
                continue;
            }
            double dot = flat.dot(new Vector(o[0], 0, o[1]).normalize());
            if (dot > bestDot) {
                bestDot = dot;
                best = new Location(world, bx + 0.5, floorY + 1.0, bz + 0.5);
            }
        }
        return best;
    }

    private void start(Player player, Spot spot, Location from, Location to, Location exit) {
        World world = player.getWorld();
        float yaw = player.getLocation().getYaw();
        double height = Math.abs(to.getY() - from.getY());
        int ticks = Math.max(MIN_TICKS, (int) Math.round(height * TICKS_PER_BLOCK));
        if (exit != null) {
            ticks = (int) Math.round(ticks / RISE_PART);
        }
        player.setVelocity(new Vector(0, 0, 0));
        player.setFallDistance(0f);
        ArmorStand seat = world.spawn(seatAt(from, yaw), ArmorStand.class, s -> {
            s.setPersistent(false);
            s.addScoreboardTag(Lullveins.PROP_TAG);
            s.setInvisible(true);
            s.setMarker(true);
            s.setSmall(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setSilent(true);
        });
        if (!seat.addPassenger(player)) {
            seat.remove();
            return;
        }
        rides.put(player.getUniqueId(), new Ride(seat, from, to, exit, ticks));
        if (spot.heaven()) {
            world.playSound(from, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 0.7f, exit != null ? 1.5f : 1.1f);
            world.playSound(from, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.8f, exit != null ? 1.6f : 1.0f);
        } else {
            world.playSound(from, Sound.BLOCK_FIRE_EXTINGUISH, SoundCategory.PLAYERS, 0.25f, exit != null ? 1.4f : 0.7f);
            world.playSound(from, Sound.BLOCK_SOUL_SAND_BREAK, SoundCategory.PLAYERS, 0.6f, 0.8f);
        }
    }

    private void step(UUID id) {
        Ride ride = rides.get(id);
        Player player = lv.plugin().getServer().getPlayer(id);
        if (ride == null) {
            return;
        }
        if (player == null || !player.isOnline() || player.isDead() || !ride.seat.isValid()
                || !ride.seat.equals(player.getVehicle())) {
            end(id, player, false);
            return;
        }
        ride.tick++;
        if (ride.tick >= ride.ticks) {
            end(id, player, true);
            return;
        }
        player.setFallDistance(0f);
        double t = ride.tick / (double) ride.ticks;
        Location at;
        if (ride.exit == null) {
            at = lerp(ride.from, ride.to, ease(t));
        } else if (t < RISE_PART) {
            at = lerp(ride.from, ride.to, ease(t / RISE_PART));
        } else {
            double k = ease((t - RISE_PART) / (1.0 - RISE_PART));
            Location over = ride.exit.clone();
            over.setY(Math.max(ride.exit.getY(), ride.to.getY()));
            at = lerp(ride.to, over, k);
            at.setY(ride.to.getY() + (ride.exit.getY() - ride.to.getY()) * k);
        }
        ride.seat.teleport(seatAt(at, player.getLocation().getYaw()), TeleportFlag.EntityState.RETAIN_PASSENGERS);
    }

    /** The ride is over: at its end the player stands on the floor it aimed for, otherwise just let go. */
    private void end(UUID id, Player player, boolean arrived) {
        Ride ride = rides.remove(id);
        if (ride == null) {
            return;
        }
        restUntil.put(id, now + REST_TICKS);
        boolean here = player != null && player.isOnline() && !player.isDead();
        if (here && ride.seat.equals(player.getVehicle())) {
            player.leaveVehicle();
        }
        ride.seat.remove();
        if (!here) {
            return;
        }
        player.setFallDistance(0f);
        if (!arrived) {
            return;
        }
        Location land = (ride.exit != null ? ride.exit : ride.to).clone();
        land.setYaw(player.getLocation().getYaw());
        land.setPitch(player.getLocation().getPitch());
        player.teleport(land);
        player.setVelocity(new Vector(0, 0, 0));
        player.playSound(land, Sound.BLOCK_WOOL_STEP, SoundCategory.PLAYERS, 0.5f, 0.9f);
    }

    /** Nobody climbs out halfway: sneaking does nothing until the seat sets the player down. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player player && !player.isDead()) {
            Ride ride = rides.get(player.getUniqueId());
            if (ride != null && ride.seat.equals(event.getDismounted())) {
                event.setCancelled(true);
            }
        }
    }

    /** Something else moves the player (a command, the lift, a portal): the seat lets go first. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        Ride ride = rides.get(player.getUniqueId());
        if (ride != null && ride.seat.equals(player.getVehicle())) {
            end(player.getUniqueId(), player, false);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        end(event.getPlayer().getUniqueId(), event.getPlayer(), false);
        restUntil.remove(event.getPlayer().getUniqueId());
    }

    void shutdown() {
        for (UUID id : new ArrayList<>(rides.keySet())) {
            end(id, lv.plugin().getServer().getPlayer(id), false);
        }
        restUntil.clear();
    }

    private static Location seatAt(Location feet, float yaw) {
        return new Location(feet.getWorld(), feet.getX(), feet.getY() + SEAT_UP, feet.getZ(), yaw, 0f);
    }

    private static Location lerp(Location a, Location b, double k) {
        return new Location(a.getWorld(), a.getX() + (b.getX() - a.getX()) * k, a.getY() + (b.getY() - a.getY()) * k,
                a.getZ() + (b.getZ() - a.getZ()) * k);
    }

    /** Smooth in and out. */
    private static double ease(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }
}
