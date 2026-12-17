package de.aetherion.foraging.isle;

import io.papermc.paper.entity.TeleportFlag;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Ember Lift (2026-12-17): a timber shaft up the sheer face between Sunscar and the Gloamwood rim, the only way up
 * (the cliff has no path). The build holds the shaft, a cage of fences and slabs at its foot, the winch house and its
 * brazier over the top, and the gangway onto the rim; the ride is ours.
 *
 * <p>Stand in the cage for a moment and it goes up: a copy of the cage made of display blocks carries the player on an
 * invisible seat from the foot ({@code isle-layout.lift.base}) to the gangway ({@code top}), where they step off
 * facing the rim. Stand at the head of the shaft on the gangway and it takes you down the same way. While a cage
 * travels, the built cage at the foot is hidden for the players near (a block change only they see, put back after the
 * ride), so nobody sees two cages. Every rider has their own cage. Nothing here places a block or leaves an entity
 * behind (the displays are never saved).
 *
 * <p>The lift opens at Foraging {@code level} (the Ember Lift gate of {@link ForageGates} holds the cage: below the
 * level nobody reaches it). Staff ride it always.
 */
final class EmberLift implements Listener {

    static final String TAG = "ae_forage_lift";
    /** Blocks per tick at full speed: the 14-block rise takes about three seconds with the easing. */
    private static final double SPEED = 0.32d;
    /** A rider sits lower than the seat: lift the seat so their feet land on the cage floor (as MineLift). */
    private static final double SEAT_UP = 0.55d;
    /** Ticks a player stands at an end before the cage goes. */
    private static final int WAIT_TICKS = 20;
    /** The seat (and the rider) stands this far east of the shaft's middle, beside the cable that hangs there. */
    private static final double SEAT_EAST = 1.0d;

    private final ForageIsle isle;
    private final Map<UUID, Ride> rides = new HashMap<>();
    private final Map<UUID, Integer> waiting = new HashMap<>();
    /** Riders who just arrived: an end calls the cage for them only after they stepped away from it once. */
    private final java.util.Set<UUID> mustLeave = new java.util.HashSet<>();
    private final List<Block> cageBlocks = new ArrayList<>();
    private final List<BlockData> cageData = new ArrayList<>();
    private String name = "The Ember Lift";
    private int level;
    private Location base;
    private Location top;
    private double floorY;
    private boolean hidden;
    private int age;

    private static final class Ride {
        final Player player;
        final ItemDisplay seat;
        final List<Entity> parts = new ArrayList<>();
        final boolean up;
        double y;
        int age;
        boolean leaving;

        Ride(Player player, ItemDisplay seat, boolean up, double y) {
            this.player = player;
            this.seat = seat;
            this.up = up;
            this.y = y;
        }
    }

    EmberLift(ForageIsle isle) {
        this.isle = isle;
        reload();
    }

    void reload() {
        clear();
        base = null;
        top = null;
        cageBlocks.clear();
        cageData.clear();
        World world = isle.isleWorld();
        ConfigurationSection layout = ForageGates.layout(isle.plugin());
        ConfigurationSection lift = layout == null ? null : layout.getConfigurationSection("lift");
        if (world == null || lift == null) {
            return;
        }
        name = lift.getString("display", name);
        level = Math.max(0, lift.getInt("level", 20));
        base = ForageGates.point(world, lift.getConfigurationSection("base"));
        top = ForageGates.point(world, lift.getConfigurationSection("top"));
        Location min = ForageGates.point(world, lift.getConfigurationSection("shaft-min"));
        Location max = ForageGates.point(world, lift.getConfigurationSection("shaft-max"));
        if (base == null || top == null || min == null || max == null) {
            base = null;
            return;
        }
        floorY = base.getBlockY() - 1;
        // the built cage: four corner posts inside the shaft walls (three high) and two rows of slabs on them
        int xa = Math.min(min.getBlockX(), max.getBlockX()) + 1;
        int xb = Math.max(min.getBlockX(), max.getBlockX()) - 1;
        int za = Math.min(min.getBlockZ(), max.getBlockZ()) + 1;
        int zb = Math.max(min.getBlockZ(), max.getBlockZ()) - 1;
        int fy = base.getBlockY();
        for (int x = xa; x <= xb; x++) {
            for (int z = za; z <= zb; z++) {
                for (int y = fy; y <= fy + 3; y++) {
                    Block block = world.getBlockAt(x, y, z);
                    Material type = block.getType();
                    if (type.name().endsWith("_FENCE") || type.name().endsWith("_SLAB")) {
                        cageBlocks.add(block);
                        cageData.add(block.getBlockData());
                    }
                }
            }
        }
        isle.plugin().getLogger().info("Foraging Isle: " + name + " from y " + base.getBlockY() + " to " + top.getBlockY()
                + " (level " + level + ", cage of " + cageBlocks.size() + " blocks).");
    }

    boolean ready() {
        return base != null && top != null;
    }

    boolean riding(Player player) {
        return rides.containsKey(player.getUniqueId());
    }

    // ------------------------------------------------------------------ the heartbeat (every tick, ForageIsle)

    void tick(List<Player> onIsle) {
        if (!ready()) {
            return;
        }
        age++;
        if (!rides.isEmpty()) {
            move();
        }
        if (age % 5 == 0) {
            ends(onIsle);
        }
        if (hidden && rides.isEmpty()) {
            showCage();
        }
    }

    /** Who stands at the foot (in the cage) or at the head (on the gangway's end) for a moment rides. */
    private void ends(List<Player> onIsle) {
        for (Player player : onIsle) {
            UUID id = player.getUniqueId();
            if (riding(player) || player.isDead() || player.isInsideVehicle() || player.isFlying()) {
                waiting.remove(id);
                continue;
            }
            Location at = player.getLocation();
            boolean atFoot = near(at, base, 2.6d, 1.6d) && at.getY() >= base.getY() - 0.3d && at.getY() < base.getY() + 1.2d;
            boolean atHead = near(at, top, 1.2d, 0.9d) && Math.abs(at.getY() - top.getY()) < 0.9d;
            if (!atFoot && !atHead) {
                waiting.remove(id);
                mustLeave.remove(id);
                continue;
            }
            if (mustLeave.contains(id) || !player.isOnGround()) {
                waiting.remove(id);
                continue;
            }
            if (atFoot && !mayRide(player)) {
                continue;
            }
            int t = waiting.merge(id, 5, Integer::sum);
            if (t == 5) {
                ForageText.bar(player, "§6" + name + " §8· §7" + ForageText.t(player,
                        atFoot ? "hold still, the winch takes you up" : "hold still, the cage takes you down",
                        atFoot ? "steh still, die Winde zieht dich hoch" : "steh still, der Korb bringt dich hinab"));
            }
            if (t >= WAIT_TICKS) {
                waiting.remove(id);
                start(player, atFoot);
            }
        }
    }

    private static boolean near(Location at, Location spot, double rx, double rz) {
        return at.getWorld() == spot.getWorld() && Math.abs(at.getX() - spot.getX()) <= rx
                && Math.abs(at.getZ() - spot.getZ()) <= rz;
    }

    private boolean mayRide(Player player) {
        return level <= 0 || ForageGates.staff(player) || ForageBridge.level(player) >= level;
    }

    // ------------------------------------------------------------------ the ride

    private void start(Player player, boolean up) {
        World world = base.getWorld();
        if (world == null) {
            return;
        }
        double fromY = up ? base.getY() : top.getY();
        Location at = new Location(world, base.getX() + SEAT_EAST, fromY + SEAT_UP, base.getZ(), 0f, 0f);
        ItemDisplay seat = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setTeleportDuration(2);
            d.setViewRange(4.0f);
        });
        Ride ride = new Ride(player, seat, up, fromY);
        cage(world, at, part -> {
            seat.addPassenger(part);
            ride.parts.add(part);
        });
        hideCage();
        // the rider stands beside the cable that hangs down the shaft's middle
        player.teleport(new Location(world, base.getX() + SEAT_EAST, fromY + 0.05d, base.getZ(), up ? 180f : 0f, 0f));
        seat.addPassenger(player);
        rides.put(player.getUniqueId(), ride);
        de.aetherion.core.api.Vfx.own(player, "mine.lift_start", 0.9f, 1.15f);
    }

    private void move() {
        for (Ride ride : List.copyOf(rides.values())) {
            ride.age++;
            if (!ride.player.isOnline() || !ride.seat.isValid()) {
                end(ride, true);
                continue;
            }
            if (!ride.seat.equals(ride.player.getVehicle())) {
                end(ride, false);
                continue;
            }
            if (ride.age < 8) {
                continue;                                   // the brake lets go
            }
            double goal = ride.up ? top.getY() : base.getY();
            double left = Math.abs(goal - ride.y);
            double dir = Math.signum(goal - ride.y);
            double easeIn = Math.min(1.0d, 0.2d + (ride.age - 8) / 20.0d);
            double easeOut = left < 5.0d ? Math.max(0.15d, left / 5.0d) : 1.0d;
            double step = Math.min(left, SPEED * Math.min(easeIn, easeOut));
            ride.y += dir * step;
            Location next = ride.seat.getLocation();
            next.setY(ride.y + SEAT_UP);
            ride.seat.teleport(next, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            ride.player.setFallDistance(0f);
            if (ride.age % 30 == 0) {
                de.aetherion.core.api.Vfx.own(ride.player, "mine.lift_loop", 0.6f, 1.2f);
            }
            if (left <= 0.001d) {
                end(ride, true);
            }
        }
    }

    private void end(Ride ride, boolean arrived) {
        rides.remove(ride.player.getUniqueId());
        ride.leaving = true;
        if (ride.seat.isValid()) {
            ride.seat.removePassenger(ride.player);
        }
        if (arrived) {
            Location out = ride.up ? top.clone() : base.clone();
            out.setYaw(ride.up ? 180f : 0f);
            out.setPitch(0f);
            ride.player.teleport(out);
            ride.player.setFallDistance(0f);
            mustLeave.add(ride.player.getUniqueId());
            if (ride.player.isOnline()) {
                de.aetherion.core.api.Vfx.own(ride.player, "mine.lift_arrive", 0.9f, 1.15f);
                ForageText.bar(ride.player, "§6" + name + " §8· §f" + ForageText.t(ride.player,
                        ride.up ? "the Gloamwood rim" : "the foot of the cliff",
                        ride.up ? "der Rand des Gloamwood" : "der Fuß der Klippe"));
            }
        }
        for (Entity part : ride.parts) {
            part.remove();
        }
        ride.seat.remove();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDismount(org.bukkit.event.entity.EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Ride ride = rides.get(player.getUniqueId());
        if (ride != null && !ride.leaving && event.getDismounted().equals(ride.seat) && player.isOnline()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Ride ride = rides.get(id);
        if (ride != null) {
            end(ride, true);
        }
        waiting.remove(id);
        mustLeave.remove(id);
    }

    /** Server stop or reload: every rider is put down where they were going, the built cage shows again. */
    void clear() {
        for (Ride ride : List.copyOf(rides.values())) {
            end(ride, true);
        }
        rides.clear();
        waiting.clear();
        if (hidden) {
            showCage();
        }
    }

    // ------------------------------------------------------------------ the cage

    /** The built cage, copied block for block as displays round the seat (its floor a hair over the real one). */
    private void cage(World world, Location seat, java.util.function.Consumer<Entity> each) {
        float lift = (float) -SEAT_UP;
        double cx = seat.getX();
        double cz = seat.getZ();
        double fy = base.getBlockY();
        BlockData floor = Bukkit.createBlockData(Material.SPRUCE_PLANKS);
        if (!cageBlocks.isEmpty()) {
            int xa = Integer.MAX_VALUE;
            int xb = Integer.MIN_VALUE;
            int za = Integer.MAX_VALUE;
            int zb = Integer.MIN_VALUE;
            for (Block b : cageBlocks) {
                xa = Math.min(xa, b.getX());
                xb = Math.max(xb, b.getX());
                za = Math.min(za, b.getZ());
                zb = Math.max(zb, b.getZ());
            }
            Block under = world.getBlockAt(base.getBlockX(), (int) floorY, base.getBlockZ());
            if (under.getType().name().endsWith("_PLANKS")) {
                floor = under.getBlockData();
            }
            display(world, seat, floor, (float) (xa - cx), lift - 0.24f, (float) (za - cz), xb - xa + 1, 0.25f, zb - za + 1, each);
        }
        for (int i = 0; i < cageBlocks.size(); i++) {
            Block b = cageBlocks.get(i);
            display(world, seat, cageData.get(i), (float) (b.getX() - cx), lift + (float) (b.getY() - fy) + 0.01f,
                    (float) (b.getZ() - cz), 1f, 1f, 1f, each);
        }
    }

    private static void display(World world, Location at, BlockData block, float x, float y, float z,
                                float sx, float sy, float sz, java.util.function.Consumer<Entity> each) {
        BlockDisplay part = world.spawn(at, BlockDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setBlock(block);
            d.setViewRange(4.0f);
            d.setTeleportDuration(2);
            d.setBrightness(new Display.Brightness(12, 15));
            d.setTransformation(new Transformation(new Vector3f(x, y, z), new Quaternionf(), new Vector3f(sx, sy, sz),
                    new Quaternionf()));
        });
        each.accept(part);
    }

    /** The built cage vanishes for the players near while a copy travels (a block change only they see). */
    private void hideCage() {
        if (hidden || cageBlocks.isEmpty()) {
            return;
        }
        hidden = true;
        BlockData air = Bukkit.createBlockData(Material.AIR);
        for (Player player : nearCage()) {
            for (Block b : cageBlocks) {
                player.sendBlockChange(b.getLocation(), air);
            }
        }
    }

    private void showCage() {
        hidden = false;
        for (Player player : nearCage()) {
            for (int i = 0; i < cageBlocks.size(); i++) {
                player.sendBlockChange(cageBlocks.get(i).getLocation(), cageData.get(i));
            }
        }
    }

    private List<Player> nearCage() {
        List<Player> out = new ArrayList<>();
        World world = base == null ? null : base.getWorld();
        if (world == null) {
            return out;
        }
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(base) < 64 * 64) {
                out.add(player);
            }
        }
        return out;
    }
}
