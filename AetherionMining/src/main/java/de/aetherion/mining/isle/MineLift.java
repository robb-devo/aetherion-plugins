package de.aetherion.mining.isle;

import io.papermc.paper.entity.TeleportFlag;

import de.aetherion.core.api.ChromePage;
import org.bukkit.Bukkit;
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
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The lift of Mining Eldervale: one cage line from the Headframe on the rim down the whole shaft, a stop at every
 * station and one on the floor of the cavern. The isle goes 300 blocks down; the Haul Road is the walk, the lift is
 * the way back and the way to where one has been before.
 *
 * <p>How it plays: stand at the gate of a stop for a moment and the stop board opens (a small chest menu, one lamp
 * per stop). Pick a stop and the cage takes you: a cage of display blocks around an invisible seat that glides between
 * the two guide chains, like Kalle's lift in the Lullveins ({@code LullLift}). Every rider has their own cage, so
 * nobody waits. The top is open to everybody; a stop further down opens for a player once they have rung that
 * station's bell, which means they walked there once. The floor of the cavern has no bell of its own: it opens with
 * the bell named in {@code opens-with}.
 *
 * <p>An idle cage hangs at every stop while somebody is near, so the shaft never looks empty. Nothing here places a
 * block or leaves an entity behind: cages, seats and the bells' click boxes are never saved with the world.
 *
 * <p>The shaft is deep and open. A fall on the isle hurts but never kills: whoever goes over an edge ends up on the
 * next ledge with half a heart and a line about the lift.
 *
 * <p>Config {@code mine-lift}: {@code x}, {@code z} (the middle of the cage), and {@code stops}, each with
 * {@code name}, {@code y} (feet), {@code exit} ("x y z yaw": where one stands at the gate and gets off) and either
 * {@code bell} ("x y z") or {@code opens-with} (another stop's id). The numbers are written by
 * {@code tools/isle/places.py} from the generated isle.
 */
final class MineLift implements Listener {

    static final String TAG = "ae_mine_lift";
    private static final String TAG_BELL = "ae_mine_lift_bell_";
    /** Blocks per tick at full speed (18 blocks a second: top to floor in about twenty seconds). */
    private static final double SPEED = 0.9;
    /** A rider sits lower than the seat: lift the seat so their feet land on the cage floor (as in LullLift). */
    private static final double SEAT_UP = 0.55;
    /** From the middle of the cage to each guide chain. */
    private static final float CHAIN_OFF = 2.0f;
    private static final int DWELL = 16;
    private static final double GATE = 1.4;
    private static final double SEE = 64.0;
    /** The cage's top (the yoke) over its floor: the hoist rope takes hold there. */
    private static final float ROPE_AT = 3.2f;
    /** One length of our own rope model (Items gen_world_props.py, mooring_rope: one block along z, a line's thickness). */
    private static final int ROPE_MODEL = 8461;
    /** The station bell of the world props (station_bell): the one that swings when it is rung. */
    private static final int BELL_MODEL = 8453;
    /** The bell's swing in degrees, one value every {@link #SWING_BEAT} ticks, back to rest at the end. */
    private static final float[] SWING = {24f, -18f, 13f, -9f, 5f, -2f, 0f};
    private static final int SWING_BEAT = 5;

    private record Stop(String id, String name, int y, Location exit, Location bell, String opensWith) {
    }

    private static final class Ride {
        final Player player;
        final ItemDisplay seat;
        final List<Entity> parts = new ArrayList<>();
        final Stop to;
        ItemDisplay rope;
        double y;
        int age;
        /** Ticks in a row the rider was not on the seat (see moveRides). */
        int lost;
        boolean leaving;

        Ride(Player player, ItemDisplay seat, Stop from, Stop to) {
            this.player = player;
            this.seat = seat;
            this.to = to;
            this.y = from.y();
        }
    }

    private static final class Board implements InventoryHolder {
        final int from;
        Inventory inventory;

        Board(int from) {
            this.from = from;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final MineIsle isle;
    private final List<Stop> stops = new ArrayList<>();
    private final Map<UUID, Ride> rides = new HashMap<>();
    private final Map<UUID, Integer> waiting = new HashMap<>();
    /** Just got off, or closed the board: nothing opens again until they have stepped away from the gate. */
    private final Set<UUID> hold = new HashSet<>();
    /** Just respawned at a station: the board stays shut until they stepped off its gate once (or 15 s passed). */
    private final Map<UUID, Long> calm = new HashMap<>();
    private final Set<UUID> told = new HashSet<>();
    private final List<List<Entity>> idle = new ArrayList<>();
    private final List<Interaction> bells = new ArrayList<>();
    private final Set<UUID> swinging = new HashSet<>();
    private double x;
    private double z;
    /** Where the hoist rope comes down from: under the Headframe's own rope (config {@code rope-top}). */
    private double ropeTop;
    private boolean on;
    private BukkitTask task;
    private int age;

    MineLift(MineIsle isle) {
        this.isle = isle;
    }

    void start() {
        load();
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 60L, 1L);
    }

    void reload() {
        clear();
        load();
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        clear();
    }

    private void clear() {
        for (Ride ride : List.copyOf(rides.values())) {
            end(ride, true);
        }
        rides.clear();
        for (int i = 0; i < idle.size(); i++) {
            hideIdle(i);
        }
        for (Interaction bell : bells) {
            if (bell != null) {
                bell.remove();
            }
        }
        waiting.clear();
        hold.clear();
        calm.clear();
        World world = MineWorld.world(isle.plugin());
        if (world != null) {
            for (Entity entity : world.getEntities()) {
                if (entity.getScoreboardTags().contains(TAG)) {
                    entity.remove();
                }
            }
        }
    }

    private void load() {
        stops.clear();
        idle.clear();
        bells.clear();
        on = false;
        ConfigurationSection root = isle.plugin().getConfig().getConfigurationSection("mine-lift");
        if (root == null || !root.getBoolean("enabled", true) || MineWorld.world(isle.plugin()) == null) {
            return;
        }
        x = root.getDouble("x");
        z = root.getDouble("z");
        ConfigurationSection list = root.getConfigurationSection("stops");
        if (list == null) {
            return;
        }
        for (String id : list.getKeys(false)) {
            ConfigurationSection s = list.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            Location exit = MineWorld.point(isle.plugin(), s.getString("exit"));
            if (exit == null) {
                isle.plugin().getLogger().warning("Mine lift: stop '" + id + "' has no exit, left out.");
                continue;
            }
            String bellRaw = s.getString("bell");
            Location bell = bellRaw == null || bellRaw.isBlank() ? null : MineWorld.point(isle.plugin(), bellRaw);
            stops.add(new Stop(id, s.getString("name", id), s.getInt("y"), exit, bell, s.getString("opens-with")));
        }
        stops.sort(Comparator.comparingInt((Stop stop) -> stop.y()).reversed());
        for (int i = 0; i < stops.size(); i++) {
            idle.add(null);
            bells.add(null);
        }
        on = stops.size() >= 2;
        ropeTop = root.getDouble("rope-top", stops.isEmpty() ? 0.0 : stops.get(0).y() + 4.0);
    }

    // ------------------------------------------------------------------ who may go where

    /** The mark that opens a stop: its own bell, or the bell of the stop it opens with. The top needs none. */
    private String markOf(Stop stop) {
        if (stop.bell() != null) {
            return "lift_" + stop.id();
        }
        if (stop.opensWith() != null && !stop.opensWith().isBlank()) {
            return "lift_" + stop.opensWith();
        }
        return null;
    }

    private boolean open(Player player, Stop stop) {
        if (stops.indexOf(stop) <= 1) {
            // the first stop down is open to everybody: Otto sends new miners to the lift, and until 2026-12-06 it
            // had not one stop for them (every bell wanted to be rung on foot first)
            return true;
        }
        String mark = markOf(stop);
        return mark == null || isle.profiles().of(player).mark(mark) > 0;
    }

    /** The bell of station {@code stopId} (s1..s4), or null when the lift is off or that stop has none. */
    Location bellOf(String stopId) {
        if (!on || stopId == null) {
            return null;
        }
        for (Stop stop : stops) {
            if (stop.id().equalsIgnoreCase(stopId) && stop.bell() != null) {
                return stop.bell().clone();
            }
        }
        return null;
    }

    /**
     * The player rang the bell of station {@code stopId} (walked down there once). True when the lift is off or the
     * stop has no bell: nobody is sent to a bell that is not there.
     */
    boolean rang(Player player, String stopId) {
        if (!on || stopId == null) {
            return true;
        }
        for (Stop stop : stops) {
            if (stop.id().equalsIgnoreCase(stopId)) {
                return stop.bell() == null || isle.profiles().of(player).mark("lift_" + stop.id()) > 0;
            }
        }
        return true;
    }

    /** Where one stands at the top gate (the Headframe), for whoever wants to send a miner to the lift. */
    Location topGate() {
        return on && !stops.isEmpty() ? stops.get(0).exit().clone() : null;
    }

    boolean riding(Player player) {
        return player != null && rides.containsKey(player.getUniqueId());
    }

    // ------------------------------------------------------------------ every tick

    private void tick() {
        if (!on) {
            return;
        }
        age++;
        try {
            moveRides();
            if (age % 2 == 0) {
                gates();
            }
            if (age % 10 == 0) {
                scenery();
            }
        } catch (RuntimeException | LinkageError error) {
            on = false;
            isle.plugin().getLogger().log(java.util.logging.Level.WARNING, "Mine lift stopped (until reload)", error);
            clear();
        }
    }

    private void moveRides() {
        for (Ride ride : List.copyOf(rides.values())) {
            ride.age++;
            if (!ride.player.isOnline() || !ride.seat.isValid()) {
                end(ride, true);
                continue;
            }
            // Off the seat. Robb 2026-12-17: "teilweise durch den Fahrstuhl gefallen, aber nicht immer". A seat can
            // lose its rider (the mount did not take on the tick of the teleport, a client hiccup, another plugin's
            // dismount): whoever is still by the cage sits down again at once, and if that does not take within a
            // few ticks the ride ends at its goal, never with them hanging in the open shaft. Only someone far away
            // (a staff /tp) is let go where they are.
            if (!ride.seat.equals(ride.player.getVehicle())) {
                Location p = ride.player.getLocation();
                boolean byCage = p.getWorld().equals(ride.seat.getWorld()) && Math.abs(p.getX() - x) < 4 && Math.abs(p.getZ() - z) < 4
                        && Math.abs(p.getY() - ride.y) < 12;
                if (!byCage) {
                    end(ride, false);
                    continue;
                }
                ride.lost++;
                if (ride.lost > 6) {
                    end(ride, true);
                    continue;
                }
                Location back = ride.seat.getLocation().clone();
                back.setY(ride.y + 0.05);
                back.setYaw(p.getYaw());
                back.setPitch(p.getPitch());
                ride.player.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
                ride.player.teleport(back);
                ride.player.setFallDistance(0f);
                ride.seat.addPassenger(ride.player);
                continue;
            }
            ride.lost = 0;
            if (ride.age < 10) {
                continue;                               // a short jolt while the brake lets go
            }
            double left = Math.abs(ride.to.y() - ride.y);
            double dir = Math.signum(ride.to.y() - ride.y);
            double easeIn = Math.min(1.0, 0.15 + (ride.age - 10) / 40.0);
            double easeOut = left < 14 ? Math.max(0.12, left / 14.0) : 1.0;
            double step = Math.min(left, SPEED * Math.min(easeIn, easeOut));
            ride.y += dir * step;
            Location next = ride.seat.getLocation();
            next.setY(ride.y + SEAT_UP);
            ride.seat.teleport(next, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            ride.player.setFallDistance(0f);
            if (ride.rope != null && ride.rope.isValid()) {
                // the rope pays out with the cage: one display whose length follows, no new entity on the way
                ride.rope.setInterpolationDelay(0);
                ride.rope.setInterpolationDuration(2);
                ride.rope.setTransformation(ropeShape((float) -SEAT_UP, ride.y));
            }
            if (ride.age % 12 == 0) {
                if (ride.age % 72 == 0) {
                    de.aetherion.core.api.Vfx.own(ride.player, "mine.lift_loop", 0.7f, 1.0f);
                }
                MineText.bar(ride.player, (dir < 0 ? "§7▼ " : "§7▲ ") + "§e" + ride.to.name() + " §8· §f" + (int) Math.ceil(left)
                        + MineLesson.t(ride.player, " §7blocks", " §7Blöcke"));
            }
            if (left <= 0.001) {
                end(ride, true);
            }
        }
    }

    /** Whoever stands still at a gate gets the stop board. */
    private void gates() {
        World world = MineWorld.world(isle.plugin());
        if (world == null) {
            return;
        }
        Set<UUID> atGate = new HashSet<>();
        for (Player player : world.getPlayers()) {
            if (riding(player) || !player.isOnline() || player.isDead()) {
                continue;
            }
            Location at = player.getLocation();
            if (Math.abs(at.getX() - x) > 8 || Math.abs(at.getZ() - z) > 8) {
                continue;
            }
            int index = stopAt(at);
            if (index < 0) {
                calm.remove(player.getUniqueId());
                // Robb 2026-12-06: "bin in den fahrstuhl, bzw wollte es, und falle einfach durch nach ganz unten".
                // The cage that waits at a stop is a picture. Whoever walks into it is taken as boarding: back on
                // the gate before the fall has begun, and the stop board opens at once.
                int stepped = cageAt(at);
                boolean boardOpen = player.getOpenInventory().getTopInventory().getHolder() instanceof Board;
                if (stepped < 0) {
                    // Anywhere else in the open shaft and falling (Robb 2026-12-17, not every time): caught at the
                    // nearest stop above, never a fall down the shaft.
                    int above = fallingInShaft(player);
                    if (above >= 0) {
                        Location gate = stops.get(above).exit().clone();
                        gate.setYaw(at.getYaw());
                        gate.setPitch(at.getPitch());
                        player.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
                        player.teleport(gate);
                        player.setFallDistance(0f);
                        UUID who = player.getUniqueId();
                        atGate.add(who);
                        waiting.remove(who);
                        hold.add(who);
                    }
                    continue;
                }
                if (boardOpen) {
                    // the board is up and they slid into the cage behind it: back on the gate, the board stays
                    Location gate = stops.get(stepped).exit().clone();
                    gate.setYaw(at.getYaw());
                    gate.setPitch(at.getPitch());
                    player.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
                    player.teleport(gate);
                    player.setFallDistance(0f);
                    atGate.add(player.getUniqueId());
                    continue;
                }
                if (stepped >= 0) {
                    Location gate = stops.get(stepped).exit().clone();
                    gate.setYaw(at.getYaw());
                    gate.setPitch(at.getPitch());
                    player.setFallDistance(0f);
                    player.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
                    player.teleport(gate);
                    player.setFallDistance(0f);
                    UUID who = player.getUniqueId();
                    atGate.add(who);
                    waiting.remove(who);
                    hold.add(who);
                    board(player, stepped);
                }
                continue;
            }
            UUID id = player.getUniqueId();
            atGate.add(id);
            if (hold.contains(id) || player.getOpenInventory().getTopInventory().getHolder() instanceof Board) {
                continue;
            }
            Long quiet = calm.get(id);
            if (quiet != null) {
                if (quiet > System.currentTimeMillis()) {
                    continue;
                }
                calm.remove(id);
            }
            int stood = waiting.merge(id, 1, Integer::sum);
            if (stood >= DWELL / 2) {
                waiting.remove(id);
                hold.add(id);
                board(player, index);
            }
        }
        waiting.keySet().retainAll(atGate);
        hold.retainAll(atGate);
    }

    private int stopAt(Location at) {
        for (int i = 0; i < stops.size(); i++) {
            Location exit = stops.get(i).exit();
            if (Math.abs(at.getY() - exit.getY()) < 1.2 && Math.abs(at.getX() - exit.getX()) < GATE
                    && Math.abs(at.getZ() - exit.getZ()) < GATE) {
                return i;
            }
        }
        return -1;
    }

    /**
     * In the shaft's column between the floor stop and the top, off the ground and going down: the index of the
     * nearest stop above them (-1: not falling in the shaft).
     */
    private int fallingInShaft(Player player) {
        Location at = player.getLocation();
        if (stops.isEmpty() || Math.abs(at.getX() - x) > 1.6 || Math.abs(at.getZ() - z) > 1.6) {
            return -1;
        }
        if (player.isFlying() || player.isGliding() || player.getFallDistance() < 1.5f) {
            return -1;
        }
        int best = -1;
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int i = 0; i < stops.size(); i++) {
            int y = stops.get(i).y();
            low = Math.min(low, y);
            high = Math.max(high, y);
            if (y >= at.getY() - 0.5 && (best < 0 || y < stops.get(best).y())) {
                best = i;
            }
        }
        if (at.getY() < low - 6 || at.getY() > high + 2) {
            return -1;
        }
        return best;
    }

    /** The stop whose waiting cage {@code at} is inside (its floor is no floor), or just under: -1 for none. */
    private int cageAt(Location at) {
        if (Math.abs(at.getX() - x) > 1.45 || Math.abs(at.getZ() - z) > 1.45) {
            return -1;
        }
        for (int i = 0; i < stops.size(); i++) {
            double dy = at.getY() - stops.get(i).y();
            if (dy > -4.0 && dy < 1.5) {
                return i;
            }
        }
        return -1;
    }

    /** The idle cage of every stop somebody can see, and the click box of every bell somebody stands near. */
    private void scenery() {
        World world = MineWorld.world(isle.plugin());
        if (world == null) {
            return;
        }
        List<Player> players = world.getPlayers();
        for (int i = 0; i < stops.size(); i++) {
            Stop stop = stops.get(i);
            Location cage = new Location(world, x, stop.y(), z);
            boolean seen = false;
            for (Player player : players) {
                if (player.getLocation().distanceSquared(cage) < SEE * SEE) {
                    seen = true;
                    break;
                }
            }
            boolean taken = false;
            for (Ride ride : rides.values()) {
                if (Math.abs(ride.y - stop.y()) < 4.5) {
                    taken = true;
                    break;
                }
            }
            boolean loaded = world.isChunkLoaded(cage.getBlockX() >> 4, cage.getBlockZ() >> 4);
            if (seen && !taken && loaded) {
                showIdle(i, cage, i == 0 ? ropeTop : stops.get(i - 1).y() - 0.3);
            } else {
                hideIdle(i);
            }
            Location bell = stop.bell();
            if (bell == null) {
                continue;
            }
            boolean near = false;
            for (Player player : players) {
                double d = player.getLocation().distanceSquared(bell);
                if (d < 32 * 32) {
                    near = true;
                    if (d < 7 * 7 && !open(player, stop) && told.add(player.getUniqueId())) {
                        MineText.bar(player, MineLesson.t(player,
                                "§eRing the bell §8· §7then the lift stops here for you",
                                "§eLäute die Glocke §8· §7dann hält der Lift hier für dich"));
                    }
                }
            }
            Interaction box = bells.get(i);
            if (near && (box == null || !box.isValid()) && bell.isChunkLoaded()) {
                final int index = i;
                bells.set(i, world.spawn(bell.clone().add(0, -0.2, 0), Interaction.class, e -> {
                    e.setPersistent(false);
                    e.addScoreboardTag(TAG);
                    e.addScoreboardTag(TAG_BELL + index);
                    e.setInteractionWidth(1.3f);
                    e.setInteractionHeight(1.6f);
                    e.setResponsive(true);
                }));
            } else if (!near && box != null) {
                box.remove();
                bells.set(i, null);
            }
        }
        if (age % 200 == 0) {
            told.clear();
        }
    }

    // ------------------------------------------------------------------ the stop board

    /**
     * The stop board: the shaft as one column of lamps on a book page, the Headframe on top and the floor at the
     * bottom. Robb 2026-12-04: the first board only said where one could not go ("etwas demotivierend"). Now a stop
     * that is still shut shows as the next goal (the next bell wears the call ring), says how one opens it and what
     * that brings, and a click on it lays arrows to the Haul Road.
     */
    private void board(Player player, int from) {
        Board holder = new Board(from);
        int rows = Math.max(3, Math.min(6, stops.size()));
        Inventory inventory = Bukkit.createInventory(holder, rows * 9,
                MineText.legacy(MineLesson.t(player, "The Lift", "Der Lift")));
        holder.inventory = inventory;
        int rung = 0;
        int bells = 0;
        int next = -1;
        for (int i = 0; i < stops.size(); i++) {
            Stop stop = stops.get(i);
            if (stop.bell() != null) {
                bells++;
                if (open(player, stop)) {
                    rung++;
                }
            }
            if (next < 0 && !open(player, stop)) {
                next = i;
            }
        }
        for (int i = 0; i < stops.size() && i < rows; i++) {
            Stop stop = stops.get(i);
            boolean here = i == from;
            boolean free = open(player, stop);
            boolean goal = i == next;
            int way = Math.abs(stop.y() - stops.get(from).y());
            String arrow = stop.y() < stops.get(from).y() ? "▼ " : "▲ ";
            List<String> lore = new ArrayList<>();
            Material icon;
            String name;
            if (here) {
                icon = Material.SOUL_LANTERN;
                name = "§b" + stop.name();
                lore.add(MineLesson.t(player, "§7You are here.", "§7Hier stehst du."));
            } else if (free) {
                icon = Material.LANTERN;
                name = "§e" + stop.name();
                lore.add("§7" + arrow + way + MineLesson.t(player, " blocks", " Blöcke"));
                lore.add("");
                lore.add(MineLesson.t(player, "§eClick §7to ride", "§eKlick §7zum Fahren"));
            } else {
                Stop key = keyOf(stop);
                icon = goal ? Material.BELL : Material.CHAIN;
                name = (goal ? "§6" : "§7") + stop.name();
                lore.add("§7" + arrow + way + MineLesson.t(player, " blocks", " Blöcke"));
                lore.add("");
                if (goal) {
                    lore.add(MineLesson.t(player, "§6Your next stop.", "§6Dein nächster Halt."));
                }
                if (key != stop) {
                    lore.add(MineLesson.t(player, "§fOpens with the bell of §e", "§fÖffnet mit der Glocke von §e") + key.name() + "§f.");
                } else {
                    lore.add(MineLesson.t(player, "§fWalk the §eHaul Road§f down once", "§fGeh die §eHaul Road§f einmal hinunter"));
                    lore.add(MineLesson.t(player, "§fand ring the station bell there.", "§fund läute dort die Stationsglocke."));
                }
                lore.add(MineLesson.t(player, "§7From then on the cage takes you", "§7Ab dann bringt dich der Korb"));
                lore.add(MineLesson.t(player, "§7there and back in seconds.", "§7in Sekunden hin und zurück."));
                lore.add("");
                lore.add(MineLesson.t(player, "§eClick §7for arrows to the way down", "§eKlick §7für Pfeile zum Weg nach unten"));
            }
            ItemStack item = lamp(icon, name, lore);
            inventory.setItem(i * 9 + 4, goal ? ChromePage.call(item) : item);
        }
        if (bells > 0) {
            List<String> lore = new ArrayList<>();
            lore.add(MineLesson.t(player, "§7Every bell you ring is a stop", "§7Jede geläutete Glocke ist ein Halt,"));
            lore.add(MineLesson.t(player, "§7the cage knows for good.", "§7den der Korb für immer kennt."));
            if (rung >= bells) {
                lore.add("");
                lore.add(MineLesson.t(player, "§aThe whole shaft is yours.", "§aDer ganze Schacht gehört dir."));
            }
            inventory.setItem(8, lamp(Material.BELL, MineLesson.t(player, "§eStation bells §f", "§eStationsglocken §f") + rung + "§7/§f" + bells, lore));
        }
        ChromePage.open(player, inventory, ChromePage.Theme.MINE, MineLesson.t(player, "THE LIFT", "DER LIFT"));
        player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 0.7f, 0.8f);
    }

    /**
     * The gate of the lowest stop this player has opened that lies at or just above {@code died}: a death in the
     * Deep Works brings one back to the Deep Works' station, not to the rim. Null on the rim (the landing is the
     * place there) and while the lift is off.
     */
    Location respawnStop(Player player, Location died) {
        if (!on || stops.isEmpty()) {
            return null;
        }
        Stop best = null;
        for (int i = 1; i < stops.size(); i++) {
            Stop stop = stops.get(i);
            if (stop.exit() != null && stop.y() >= died.getY() - 12 && open(player, stop)
                    && (best == null || stop.y() < best.y())) {
                best = stop;
            }
        }
        if (best == null) {
            return null;
        }
        calm.put(player.getUniqueId(), System.currentTimeMillis() + 15_000L);
        return clearOfGate(best.exit());
    }

    /**
     * Robb 2026-12-09: "wenn man in den mines stirbt ... spawnt man beim fahrstuhl. aber so nah dran, das man direkt
     * das fahrstuhl menü öffnet." The respawn spot is the station a few steps out from the gate (along the way one
     * walks off the cage), on the first spot with floor under it and room for a body; only when there is none, the
     * gate itself.
     */
    private Location clearOfGate(Location exit) {
        Location base = exit.clone();
        double rad = Math.toRadians(base.getYaw());
        double dx = -Math.sin(rad);
        double dz = Math.cos(rad);
        for (double step : new double[] {4.0, 3.5, 3.0, 2.5}) {
            Location at = base.clone().add(dx * step, 0, dz * step);
            org.bukkit.block.Block feet = at.getBlock();
            if (feet.isPassable() && feet.getRelative(org.bukkit.block.BlockFace.UP).isPassable()
                    && feet.getRelative(org.bukkit.block.BlockFace.DOWN).getType().isSolid()
                    && (Math.abs(at.getX() - base.getX()) >= GATE || Math.abs(at.getZ() - base.getZ()) >= GATE)) {
                return at;
            }
        }
        return base;
    }

    /** The stop whose bell opens {@code stop} (itself when it has its own bell). */
    private Stop keyOf(Stop stop) {
        if (stop.opensWith() != null && !stop.opensWith().isBlank()) {
            for (Stop other : stops) {
                if (other.id().equals(stop.opensWith())) {
                    return other;
                }
            }
        }
        return stop;
    }

    private static ItemStack lamp(Material icon, String name, List<String> lore) {
        ItemStack item = new ItemStack(icon);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(MineText.legacy(name));
            List<net.kyori.adventure.text.Component> lines = new ArrayList<>();
            for (String line : lore) {
                lines.add(MineText.legacy(line));
            }
            meta.lore(lines);
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBoardClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Board holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != event.getInventory()) {
            return;
        }
        if (event.getSlot() % 9 != 4) {
            return;
        }
        int index = event.getSlot() / 9;
        if (!on || index < 0 || index >= stops.size() || holder.from >= stops.size()) {
            return;
        }
        Stop to = stops.get(index);
        if (index == holder.from) {
            return;
        }
        if (!open(player, to)) {
            player.closeInventory();
            wayDown(player, keyOf(to));
            return;
        }
        player.closeInventory();
        ride(player, stops.get(holder.from), to);
    }

    /** A shut stop was picked: say how it opens, and from the rim lay arrows to where the Haul Road begins. */
    private void wayDown(Player player, Stop goal) {
        player.playSound(player.getLocation(), Sound.BLOCK_BELL_USE, SoundCategory.PLAYERS, 0.5f, 1.4f);
        MineText.bar(player, MineLesson.t(player, "§7Walk the §eHaul Road§7 down to §e", "§7Geh die §eHaul Road§7 hinunter bis §e")
                + goal.name() + MineLesson.t(player, "§7 and ring its bell", "§7 und läute die Glocke"));
        Location road = isle.castSpot("haul_road");
        if (road == null || Math.abs(player.getLocation().getY() - road.getY()) > 6) {
            return;
        }
        try {
            de.aetherion.core.api.TalkAccess talk = de.aetherion.core.api.AetherServices.talk();
            if (talk != null) {
                talk.guideTo(player, road, "haul_road", 120);
            }
        } catch (LinkageError older) {
            // an older Core: the line above stands alone
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBoardDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Board) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ the ride

    private void ride(Player player, Stop from, Stop to) {
        World world = MineWorld.world(isle.plugin());
        if (world == null || riding(player) || player.getWorld() != world
                || player.getLocation().distanceSquared(from.exit()) > 36) {
            return;
        }
        Location at = new Location(world, x, from.y() + SEAT_UP, z, 0f, 0f);
        ItemDisplay seat = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setTeleportDuration(2);
            d.setViewRange(4.0f);
        });
        Ride ride = new Ride(player, seat, from, to);
        // the cage that waits at this stop is the one they ride: it goes at once, not at the next look round
        // (Robb 2026-12-05: "dabei bleibt auch ne art prop einfach stehen")
        int waiting = stops.indexOf(from);
        if (waiting >= 0) {
            hideIdle(waiting);
        }
        cage(world, at, (float) -SEAT_UP, part -> {
            seat.addPassenger(part);
            ride.parts.add(part);
        });
        ride.rope = rope(world, at, (float) -SEAT_UP, from.y(), ropeTop);
        if (ride.rope != null) {
            seat.addPassenger(ride.rope);
            ride.parts.add(ride.rope);
        }
        player.teleport(new Location(world, x, from.y() + 0.05, z, from.exit().getYaw() + 180f, 0f));
        seat.addPassenger(player);
        rides.put(player.getUniqueId(), ride);
        de.aetherion.core.api.Vfx.own(player, "mine.lift_start", 0.9f, 1.0f);
    }

    private void end(Ride ride, boolean arrived) {
        rides.remove(ride.player.getUniqueId());
        ride.leaving = true;
        if (ride.seat.isValid()) {
            ride.seat.removePassenger(ride.player);
        }
        if (arrived) {
            // also when they log off on the way: nobody comes back hanging in the open shaft
            ride.player.teleport(ride.to.exit());
            ride.player.setFallDistance(0f);
            hold.add(ride.player.getUniqueId());
            if (ride.player.isOnline()) {
                de.aetherion.core.api.Vfx.own(ride.player, "mine.lift_arrive", 0.9f, 1.0f);
                MineText.bar(ride.player, "§e" + ride.to.name());
            }
        }
        for (Entity part : ride.parts) {
            part.remove();
        }
        ride.seat.remove();
        if (on && arrived && ride.player.isOnline()) {
            scenery();                                  // the cage stands at the stop at once, no gap
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDismount(EntityDismountEvent event) {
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
        hold.remove(id);
        calm.remove(id);
        told.remove(id);
    }

    // ------------------------------------------------------------------ the bells

    @EventHandler(priority = EventPriority.HIGH)
    public void onBell(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Interaction clicked) || !clicked.getScoreboardTags().contains(TAG)) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        int index = -1;
        for (String tag : clicked.getScoreboardTags()) {
            if (tag.startsWith(TAG_BELL)) {
                try {
                    index = Integer.parseInt(tag.substring(TAG_BELL.length()));
                } catch (NumberFormatException ignored) {
                    // not a bell
                }
            }
        }
        if (index < 0 || index >= stops.size()) {
            return;
        }
        Player player = event.getPlayer();
        Stop stop = stops.get(index);
        Location at = clicked.getLocation().add(0, 0.8, 0);
        at.getWorld().playSound(at, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 1.6f, 0.9f);
        at.getWorld().playSound(at, Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 0.5f, 1.0f);
        swing(clicked.getLocation());
        String mark = markOf(stop);
        if (mark == null || !isle.profiles().of(player).claimMark(mark)) {
            MineText.bar(player, MineLesson.t(player, "§7The cage knows you here already.", "§7Hier kennt dich der Korb schon."));
            return;
        }
        isle.profiles().markDirty();
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.6f, 1.0f);
        StringBuilder also = new StringBuilder();
        for (Stop other : stops) {
            if (other != stop && mark.equals(markOf(other))) {
                also.append(MineLesson.t(player, " §7and §e", " §7und §e")).append(other.name());
            }
        }
        MineText.bar(player, "§e" + stop.name() + also + MineLesson.t(player, " §7is on your lift now", " §7liegt jetzt an deinem Lift"));
    }

    /**
     * The rung bell swings (Robb 2026-12-06: "die darf sich auch gern bewegen"). The bell is a world prop (Core
     * WorldDecor, an item display that is never saved): it is turned about its shackle, a few beats that die away,
     * and stands exactly as before at the end.
     */
    private void swing(Location near) {
        ItemDisplay bell = null;
        double best = 2.5 * 2.5;
        for (Entity entity : near.getWorld().getNearbyEntities(near, 2.5, 3.0, 2.5)) {
            if (!(entity instanceof ItemDisplay display)) {
                continue;
            }
            ItemStack item = display.getItemStack();
            ItemMeta meta = item == null ? null : item.getItemMeta();
            if (meta == null || !meta.hasCustomModelData() || meta.getCustomModelData() != BELL_MODEL) {
                continue;
            }
            double d = display.getLocation().distanceSquared(near);
            if (d < best) {
                best = d;
                bell = display;
            }
        }
        if (bell == null || !swinging.add(bell.getUniqueId())) {
            return;
        }
        final ItemDisplay prop = bell;
        final Transformation rest = prop.getTransformation();
        final Vector3f hang = new Vector3f(rest.getTranslation()).add(0f, 0.5f * rest.getScale().y, 0f);
        for (int i = 0; i < SWING.length; i++) {
            final float degrees = SWING[i];
            final boolean last = i == SWING.length - 1;
            Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
                if (!prop.isValid()) {
                    swinging.remove(prop.getUniqueId());
                    return;
                }
                // about the model's own x axis (the yoke), through the point it hangs from
                Quaternionf left = new Quaternionf(rest.getLeftRotation()).rotateX((float) Math.toRadians(degrees));
                Quaternionf about = new Quaternionf(left).mul(new Quaternionf(rest.getLeftRotation()).invert());
                Vector3f arm = new Vector3f(rest.getTranslation()).sub(hang);
                about.transform(arm);
                prop.setInterpolationDelay(0);
                prop.setInterpolationDuration(SWING_BEAT);
                prop.setTransformation(new Transformation(new Vector3f(hang).add(arm), left,
                        new Vector3f(rest.getScale()), new Quaternionf(rest.getRightRotation())));
                if (last) {
                    swinging.remove(prop.getUniqueId());
                } else if (degrees == SWING[2]) {
                    // the clapper comes back once, softer
                    prop.getWorld().playSound(prop.getLocation(), Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 0.6f, 0.95f);
                }
            }, (long) i * SWING_BEAT);
        }
    }

    // ------------------------------------------------------------------ the fall

    /**
     * Falls on the isle are vanilla (Robb 2026-12-06: somebody dropped off the rim to the floor 300 blocks down and
     * lived, because a deadly fall used to be cut to half a heart here). Only a lift ride itself never hurts.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && event.getEntity() instanceof Player player
                && riding(player)) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ the cage

    /** The miner's lamp on a hook of the world props (AetherionItems gen_world_props.py, pit_lamp_hang). */
    private static ItemStack lampItem() {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(8454);
            item.setItemMeta(meta);
        }
        return item;
    }

    private void showIdle(int index, Location cage, double ropeTo) {
        List<Entity> parts = idle.get(index);
        if (parts != null && !parts.isEmpty() && parts.get(0).isValid()) {
            return;
        }
        hideIdle(index);
        List<Entity> fresh = new ArrayList<>();
        cage(cage.getWorld(), cage, 0f, fresh::add);
        ItemDisplay line = rope(cage.getWorld(), cage, 0f, cage.getY(), ropeTo);
        if (line != null) {
            fresh.add(line);
        }
        idle.set(index, fresh);
    }

    /** One length of rope as an item of the world props. */
    private static ItemStack ropeItem() {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(ROPE_MODEL);
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * The hoist rope of a cage whose floor is at {@code floorY}: from the yoke straight up to {@code top} (Robb
     * 2026-12-06: "der fahrstuhl darf auch gern wirklich an dem seil hängen"). One display, stretched; null when
     * the cage already stands at the rope's end.
     */
    private ItemDisplay rope(World world, Location at, float lift, double floorY, double top) {
        if (top - (floorY + ROPE_AT) < 0.2) {
            return null;
        }
        return world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(ropeItem());
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setViewRange(4.0f);
            d.setShadowRadius(0f);
            d.setBrightness(new Display.Brightness(13, 15));
            d.setTransformation(ropeShape(lift, floorY, top));
        });
    }

    private Transformation ropeShape(float lift, double floorY) {
        return ropeShape(lift, floorY, ropeTop);
    }

    /** The rope model lies along z: stood upright, stretched to its length, its middle halfway up. */
    private static Transformation ropeShape(float lift, double floorY, double top) {
        float length = (float) Math.max(0.05, top - (floorY + ROPE_AT));
        return new Transformation(new Vector3f(0f, ROPE_AT + lift + length / 2f, 0f),
                new Quaternionf().rotationTo(0f, 0f, 1f, 0f, 1f, 0f), new Vector3f(1f, 1f, length), new Quaternionf());
    }

    private void hideIdle(int index) {
        List<Entity> parts = idle.get(index);
        if (parts != null) {
            for (Entity part : parts) {
                part.remove();
            }
            idle.set(index, null);
        }
    }

    /**
     * A miner's cage at {@code at} (the middle of its floor): a plank deck with a copper rim, four timbers, a stepped
     * copper roof, thin rails on the sides, a lantern, and a yoke that runs on the two guide chains. Open to the
     * north and the south, where the gates are. {@code lift} shifts every part (a rider's seat sits above the floor).
     */
    private void cage(World world, Location at, float lift, java.util.function.Consumer<Entity> each) {
        BlockData deck = Material.DARK_OAK_PLANKS.createBlockData();
        BlockData copper = Material.WAXED_CUT_COPPER.createBlockData();
        BlockData metal = Material.WAXED_COPPER_BLOCK.createBlockData();
        BlockData iron = Material.IRON_BLOCK.createBlockData();
        BlockData post = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=y]");
        BlockData beamX = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=x]");
        BlockData beamZ = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=z]");
        float hx = 1.3f;
        float hz = 1.3f;
        List<float[]> boxes = new ArrayList<>();
        List<BlockData> data = new ArrayList<>();
        java.util.function.BiConsumer<BlockData, float[]> box = (block, b) -> {
            data.add(block);
            boxes.add(b);
        };
        box.accept(deck, new float[] {-hx, -0.2f, -hz, 2 * hx, 0.2f, 2 * hz});
        box.accept(copper, new float[] {-hx - 0.06f, -0.27f, -hz - 0.06f, 2 * hx + 0.12f, 0.15f, 0.12f});
        box.accept(copper, new float[] {-hx - 0.06f, -0.27f, hz - 0.06f, 2 * hx + 0.12f, 0.15f, 0.12f});
        box.accept(copper, new float[] {-hx - 0.06f, -0.27f, -hz + 0.06f, 0.12f, 0.15f, 2 * hz - 0.12f});
        box.accept(copper, new float[] {hx - 0.06f, -0.27f, -hz + 0.06f, 0.12f, 0.15f, 2 * hz - 0.12f});
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                box.accept(post, new float[] {sx > 0 ? hx - 0.2f : -hx, 0f, sz > 0 ? hz - 0.2f : -hz, 0.2f, 2.5f, 0.2f});
            }
        }
        box.accept(beamX, new float[] {-hx, 2.5f, -hz, 2 * hx, 0.18f, 0.2f});
        box.accept(beamX, new float[] {-hx, 2.5f, hz - 0.2f, 2 * hx, 0.18f, 0.2f});
        box.accept(beamZ, new float[] {-hx, 2.5f, -hz + 0.2f, 0.2f, 0.18f, 2 * hz - 0.4f});
        box.accept(beamZ, new float[] {hx - 0.2f, 2.5f, -hz + 0.2f, 0.2f, 0.18f, 2 * hz - 0.4f});
        box.accept(copper, new float[] {-hx - 0.2f, 2.68f, -hz - 0.2f, 2 * hx + 0.4f, 0.1f, 2 * hz + 0.4f});
        box.accept(copper, new float[] {-hx + 0.25f, 2.78f, -hz + 0.25f, 2 * hx - 0.5f, 0.1f, 2 * hz - 0.5f});
        box.accept(metal, new float[] {-0.14f, 2.88f, -0.14f, 0.28f, 0.14f, 0.28f});
        for (int sx = -1; sx <= 1; sx += 2) {
            float rx = sx > 0 ? hx - 0.13f : -hx + 0.06f;
            box.accept(metal, new float[] {rx, 0.55f, -hz + 0.2f, 0.07f, 0.07f, 2 * hz - 0.4f});
            box.accept(metal, new float[] {rx, 1.0f, -hz + 0.2f, 0.07f, 0.07f, 2 * hz - 0.4f});
        }
        // our own lamp under the roof (the miner's lamp on a hook): its middle and its scale, no block
        box.accept(null, new float[] {0f, 2.38f, 0f, 0.6f, 0.6f, 0.6f});
        // the yoke: a beam over the roof from one guide chain to the other, an iron shoe round each chain
        box.accept(beamX, new float[] {-CHAIN_OFF - 0.2f, 3.0f, -0.12f, 2 * CHAIN_OFF + 0.4f, 0.2f, 0.24f});
        box.accept(iron, new float[] {-CHAIN_OFF - 0.2f, 2.92f, -0.2f, 0.4f, 0.36f, 0.4f});
        box.accept(iron, new float[] {CHAIN_OFF - 0.2f, 2.92f, -0.2f, 0.4f, 0.36f, 0.4f});
        for (int i = 0; i < boxes.size(); i++) {
            float[] b = boxes.get(i);
            BlockData block = data.get(i);
            Vector3f translation = new Vector3f(b[0], b[1] + lift, b[2]);
            Vector3f scale = new Vector3f(b[3], b[4], b[5]);
            if (block == null) {
                each.accept(world.spawn(at, ItemDisplay.class, d -> {
                    d.setPersistent(false);
                    d.addScoreboardTag(TAG);
                    d.setItemStack(lampItem());
                    d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                    d.setViewRange(4.0f);
                    d.setBrightness(new Display.Brightness(15, 15));
                    d.setTransformation(new Transformation(translation, new Quaternionf(), scale, new Quaternionf()));
                }));
                continue;
            }
            BlockDisplay part = world.spawn(at, BlockDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setBlock(block);
                d.setViewRange(4.0f);
                d.setBrightness(new Display.Brightness(13, 15));
                d.setTransformation(new Transformation(translation, new Quaternionf(), scale, new Quaternionf()));
            });
            each.accept(part);
        }
    }
}
