package de.aetherion.core.exile;

import io.papermc.paper.entity.TeleportFlag;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.api.ActionBarLane;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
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
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * THE KING'S LIFT (the King's Quay up to the court town, 32 blocks). Built like the lift of the Mining Isle
 * ({@code MineLift}): the cage is a cage of display blocks around an invisible seat, every rider has their own, an
 * idle cage stands at a stop while somebody is near, a rope pays out over it. Nothing is a block and nothing is
 * saved with the world.
 *
 * <p>How it plays (Robb 2026-12-10: "fahrstuhl animation mit einsteigen, aussteigen, hochfahren, bitte einmal
 * wirklich custom und clean machen. wie auf mining island und lullveins"): step up to the gate of a stop. The
 * grille in the gate rises, one is carried the six steps into the cage, the grille falls shut behind, the cage
 * runs between its two guide chains, at the other stop the grille rises again and one is set down before it. One
 * looks around freely all the way; there is no white, no cut and no camera.
 *
 * <p>The map (exileforge, second round) holds the shaft with nothing in it, the two guide chains, the head beam
 * and a barrier in both gates: nobody walks into the open shaft. The grilles one sees in the gates are displays
 * of this class.
 */
public final class ExileLift implements Listener {

    public static final String TAG = "aetherion_exile_lift";

    /** The cage's middle. */
    private static final double CX = 134.5;
    private static final double CZ = 26.5;
    /** Feet at the two stops (0 the quay, 1 the court), and the head beam the rope runs to. */
    private static final double[] STOP_Y = {73.0, 105.0};
    private static final double ROPE_TOP = 113.0;
    /** The gates: the wall cell's x (the grille stands in it), and where one waits and is set down (x, yaw out). */
    private static final int[] GATE_X = {138, 130};
    private static final double[] FEET_X = {140.5, 128.5};
    private static final float[] YAW_OUT = {-90f, 90f};
    /** Standing here (x from, x to; z 25..28) one is at a gate. */
    private static final double[][] ZONE_X = {{139.0, 142.0}, {127.0, 130.0}};
    private static final double[] LABEL = {139.6, 77.6, 26.5};

    /** A rider sits lower than the seat: the seat is lifted so their feet land on the cage floor (as in MineLift). */
    private static final double SEAT_UP = 0.55;
    private static final double SPEED = 0.5;
    private static final int DWELL = 7;             // checks of two ticks each
    private static final int OPEN_TICKS = 9;
    private static final int STEP_TICKS = 22;
    private static final double SEE = 56.0;
    private static final float ROPE_AT = 3.32f;
    private static final int ROPE_MODEL = 8461;     // world props, mooring_rope: one block along z
    private static final int LAMP_MODEL = 8454;     // world props, pit_lamp_hang
    private static final float GRILLE_RISE = 3.9f;

    private enum Phase { OPEN, STEP_IN, CLOSE, RUN, ARRIVE, STEP_OUT }

    private static final class Ride {
        final Player player;
        final int from;
        final int to;
        final ItemDisplay seat;
        final ItemDisplay car;
        final List<Entity> parts = new ArrayList<>();
        ItemDisplay rope;
        /** Where they stood when the grille rose: the seat carries them from there, no jump to a mark. */
        final double fromX;
        final double fromZ;
        Phase phase = Phase.OPEN;
        int age;
        double y;
        boolean leaving;

        Ride(Player player, int from, ItemDisplay seat, ItemDisplay car) {
            this.player = player;
            this.from = from;
            this.to = 1 - from;
            this.seat = seat;
            this.car = car;
            this.y = STOP_Y[from];
            this.fromX = seat.getLocation().getX();
            this.fromZ = seat.getLocation().getZ();
        }
    }

    private final AetherionCore plugin;
    private final Map<UUID, Ride> rides = new HashMap<>();
    private final Map<UUID, Integer> waiting = new HashMap<>();
    private final Set<UUID> hold = new HashSet<>();
    private final Set<UUID> told = new HashSet<>();
    @SuppressWarnings("unchecked")
    private final List<Entity>[] idle = new List[] {new ArrayList<Entity>(), new ArrayList<Entity>()};
    @SuppressWarnings("unchecked")
    private final List<BlockDisplay>[] grille = new List[] {new ArrayList<BlockDisplay>(), new ArrayList<BlockDisplay>()};
    private final int[] open = new int[2];
    private World world;
    private BukkitTask task;
    private int age;

    public ExileLift(AetherionCore plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    public void arm(World exile) {
        this.world = exile;
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (exile == null) {
            return;
        }
        purge(exile);
        refreshLabel(exile.getChunkAt((int) Math.floor(LABEL[0]) >> 4, (int) Math.floor(LABEL[2]) >> 4));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 1L);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Ride ride : List.copyOf(rides.values())) {
            end(ride, true);
        }
        for (int stop = 0; stop < 2; stop++) {
            hide(stop);
        }
    }

    /** Whatever an earlier run left behind (a crash): every display with the lift's tag goes. */
    private void purge(World exile) {
        for (Entity e : exile.getEntities()) {
            if (e.getScoreboardTags().contains(TAG)) {
                e.remove();
            }
        }
    }

    // ------------------------------------------------------------------ the label over the quay gate

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        if (world == null || !event.getWorld().equals(world)) {
            return;
        }
        Chunk c = event.getChunk();
        if (c.getX() != (int) Math.floor(LABEL[0]) >> 4 || c.getZ() != (int) Math.floor(LABEL[2]) >> 4) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (c.isLoaded()) {
                refreshLabel(c);
            }
        });
    }

    /** The label is not persistent: rebuilt with its chunk, so an unload never leaves doubles. */
    private void refreshLabel(Chunk c) {
        for (Entity e : c.getEntities()) {
            if (e.getScoreboardTags().contains(TAG) && e instanceof org.bukkit.entity.TextDisplay) {
                e.remove();
            }
        }
        Location at = new Location(world, LABEL[0], LABEL[1], LABEL[2]);
        ExileDoors.label(plugin, at, "§6⛓ The King's Lift §8· §7up to the court",
                "§6⛓ Der Königslift §8· §7hinauf zur Hofstadt",
                e -> {
                    e.setPersistent(false);
                    e.addScoreboardTag(TAG);
                });
    }

    // ------------------------------------------------------------------ the clock

    private void tick() {
        if (world == null) {
            return;
        }
        age++;
        try {
            for (Ride ride : List.copyOf(rides.values())) {
                move(ride);
            }
            if (age % 2 == 0) {
                gates();
            }
            if (age % 10 == 0) {
                scenery();
            }
        } catch (RuntimeException | LinkageError error) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "King's Lift stopped", error);
            shutdown();
        }
    }

    private int stopAt(Location l) {
        if (!l.getWorld().equals(world) || l.getZ() < 25.0 || l.getZ() >= 28.0) {
            return -1;
        }
        for (int stop = 0; stop < 2; stop++) {
            if (l.getX() >= ZONE_X[stop][0] && l.getX() < ZONE_X[stop][1] && Math.abs(l.getY() - STOP_Y[stop]) < 1.2) {
                return stop;
            }
        }
        return -1;
    }

    /** Whoever stands at a gate for a moment is taken. */
    private void gates() {
        for (Player p : world.getPlayers()) {
            UUID id = p.getUniqueId();
            if (rides.containsKey(id)) {
                continue;
            }
            int stop = p.isDead() || p.getGameMode() == org.bukkit.GameMode.SPECTATOR ? -1 : stopAt(p.getLocation());
            if (stop < 0) {
                waiting.remove(id);
                hold.remove(id);
                told.remove(id);
                continue;
            }
            if (hold.contains(id)) {
                continue;
            }
            if (told.add(id)) {
                ActionBarLane.show(p, Component.text(stop == 0
                        ? Say.t(p, "The King's Lift · ▲ up to the court", "Der Königslift · ▲ hinauf zur Hofstadt")
                        : Say.t(p, "The King's Lift · ▼ down to the quay", "Der Königslift · ▼ hinab zum Kai"),
                        NamedTextColor.GOLD));
            }
            int n = waiting.merge(id, 1, Integer::sum);
            if (n >= DWELL) {
                waiting.remove(id);
                board(p, stop);
            }
        }
    }

    /** An idle cage and the shut grille at a stop while somebody is near; nothing where nobody is. */
    private void scenery() {
        for (int stop = 0; stop < 2; stop++) {
            Location at = new Location(world, CX, STOP_Y[stop], CZ);
            boolean near = false;
            for (Player p : world.getPlayers()) {
                if (p.getLocation().distanceSquared(at) < SEE * SEE) {
                    near = true;
                    break;
                }
            }
            if (!near) {
                hide(stop);
                continue;
            }
            if (!world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
                continue;
            }
            showGrille(stop);
            boolean taken = false;
            for (Ride ride : rides.values()) {
                taken |= (ride.from == stop && ride.phase.ordinal() <= Phase.RUN.ordinal())
                        || (ride.to == stop && ride.phase.ordinal() >= Phase.RUN.ordinal());
            }
            if (taken) {
                clear(idle[stop]);
            } else if (idle[stop].isEmpty() || !idle[stop].get(0).isValid()) {
                clear(idle[stop]);
                cage(at, idle[stop]::add);
                ItemDisplay line = rope(at, STOP_Y[stop]);
                if (line != null) {
                    idle[stop].add(line);
                }
            }
        }
    }

    private void hide(int stop) {
        clear(idle[stop]);
        for (BlockDisplay d : grille[stop]) {
            d.remove();
        }
        grille[stop].clear();
        open[stop] = 0;
    }

    private static void clear(List<Entity> parts) {
        for (Entity e : parts) {
            e.remove();
        }
        parts.clear();
    }

    // ------------------------------------------------------------------ the grilles in the gates

    private void showGrille(int stop) {
        if (!grille[stop].isEmpty() && grille[stop].get(0).isValid()) {
            return;
        }
        grille[stop].clear();
        BlockData bars = Bukkit.createBlockData("minecraft:iron_bars[north=true,south=true]");
        int y0 = (int) STOP_Y[stop];
        for (int dz = -1; dz <= 1; dz++) {
            for (int dy = 0; dy < (dz == 0 ? 4 : 3); dy++) {
                Location at = new Location(world, GATE_X[stop], y0 + dy, 26 + dz);
                grille[stop].add(world.spawn(at, BlockDisplay.class, d -> {
                    d.setPersistent(false);
                    d.addScoreboardTag(TAG);
                    d.setBlock(bars);
                    d.setViewRange(3.0f);
                    d.setBrightness(new Display.Brightness(12, 15));
                }));
            }
        }
        open[stop] = 0;
    }

    /** The grille rises into the arch (a rider is coming through) or falls shut; counted, so two riders share it. */
    private void grille(int stop, boolean up) {
        showGrille(stop);
        open[stop] = Math.max(0, open[stop] + (up ? 1 : -1));
        boolean raised = open[stop] > 0;
        for (BlockDisplay d : grille[stop]) {
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(OPEN_TICKS);
            d.setTransformation(new Transformation(new Vector3f(0f, raised ? GRILLE_RISE : 0f, 0f), new Quaternionf(),
                    new Vector3f(1f, 1f, 1f), new Quaternionf()));
        }
        Location at = new Location(world, GATE_X[stop] + 0.5, STOP_Y[stop] + 1.0, CZ);
        world.playSound(at, up ? Sound.BLOCK_IRON_DOOR_OPEN : Sound.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS, 0.8f, 0.7f);
        world.playSound(at, Sound.BLOCK_CHAIN_STEP, SoundCategory.BLOCKS, 0.7f, 0.6f);
    }

    // ------------------------------------------------------------------ a ride

    private void board(Player p, int stop) {
        if (world == null || rides.containsKey(p.getUniqueId()) || p.isInsideVehicle()) {
            return;
        }
        // the seat appears under their feet, wherever in the gate they stand: no jump, and they keep their look
        Location feet = p.getLocation();
        feet.setY(STOP_Y[stop]);
        feet.setYaw(0f);
        feet.setPitch(0f);
        Location floor = new Location(world, CX, STOP_Y[stop], CZ);
        ItemDisplay seat = world.spawn(feet.clone().add(0, SEAT_UP, 0), ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setTeleportDuration(2);
        });
        ItemDisplay car = world.spawn(floor, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setTeleportDuration(2);
        });
        Ride ride = new Ride(p, stop, seat, car);
        clear(idle[stop]);
        cage(floor, part -> {
            car.addPassenger(part);
            ride.parts.add(part);
        });
        ride.rope = rope(floor, STOP_Y[stop]);
        if (ride.rope != null) {
            car.addPassenger(ride.rope);
            ride.parts.add(ride.rope);
        }
        seat.addPassenger(p);
        rides.put(p.getUniqueId(), ride);
        grille(stop, true);
    }

    private void move(Ride ride) {
        ride.age++;
        Player p = ride.player;
        if (!p.isOnline() || !ride.seat.isValid() || !ride.car.isValid()) {
            end(ride, true);
            return;
        }
        if (!ride.seat.equals(p.getVehicle())) {
            end(ride, false);                           // off the seat some other way (a staff /tp): it ends there
            return;
        }
        p.setFallDistance(0f);
        switch (ride.phase) {
            case OPEN -> {
                if (ride.age >= OPEN_TICKS) {
                    next(ride, Phase.STEP_IN);
                }
            }
            case STEP_IN -> {
                double t = ride.age / (double) STEP_TICKS;
                seatTo(ride, glide(ride.fromX, CX, t), STOP_Y[ride.from], glide(ride.fromZ, CZ, t));
                if (ride.age >= STEP_TICKS) {
                    grille(ride.from, false);
                    next(ride, Phase.CLOSE);
                }
            }
            case CLOSE -> {
                if (ride.age == OPEN_TICKS) {
                    p.playSound(p.getLocation(), Sound.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 1.0f, 0.6f);
                }
                if (ride.age >= OPEN_TICKS + 8) {       // a short jolt while the brake lets go
                    next(ride, Phase.RUN);
                    scenery();                          // the idle cage at the other stop makes room at once
                }
            }
            case RUN -> run(ride);
            case ARRIVE -> {
                if (ride.age >= OPEN_TICKS) {
                    next(ride, Phase.STEP_OUT);
                }
            }
            case STEP_OUT -> {
                seatTo(ride, glide(CX, FEET_X[ride.to], ride.age / (double) STEP_TICKS), STOP_Y[ride.to], CZ);
                if (ride.age >= STEP_TICKS) {
                    end(ride, true);
                }
            }
            default -> {
            }
        }
    }

    private static void next(Ride ride, Phase phase) {
        ride.phase = phase;
        ride.age = 0;
    }

    private static double glide(double a, double b, double t) {
        double u = Math.max(0.0, Math.min(1.0, t));
        u = u * u * (3 - 2 * u);
        return a + (b - a) * u;
    }

    private void seatTo(Ride ride, double x, double y, double z) {
        Location at = ride.seat.getLocation();
        at.setX(x);
        at.setY(y + SEAT_UP);
        at.setZ(z);
        ride.seat.teleport(at, TeleportFlag.EntityState.RETAIN_PASSENGERS);
    }

    private void run(Ride ride) {
        double goal = STOP_Y[ride.to];
        double left = Math.abs(goal - ride.y);
        double dir = Math.signum(goal - ride.y);
        double easeIn = Math.min(1.0, 0.12 + ride.age / 30.0);
        double easeOut = left < 9 ? Math.max(0.1, left / 9.0) : 1.0;
        double step = Math.min(left, SPEED * Math.min(easeIn, easeOut));
        ride.y += dir * step;
        seatTo(ride, CX, ride.y, CZ);
        Location car = ride.car.getLocation();
        car.setY(ride.y);
        ride.car.teleport(car, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        if (ride.rope != null && ride.rope.isValid()) {
            // the rope pays out with the cage: one display whose length follows, no new entity on the way
            ride.rope.setInterpolationDelay(0);
            ride.rope.setInterpolationDuration(2);
            ride.rope.setTransformation(ropeShape(ride.y));
        }
        if (ride.age % 12 == 0) {
            ride.player.playSound(car, Sound.BLOCK_CHAIN_STEP, SoundCategory.BLOCKS, 0.6f,
                    0.6f + ThreadLocalRandom.current().nextFloat() * 0.2f);
        }
        if (left <= 0.001) {
            ride.player.playSound(car, Sound.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 0.9f, 0.5f);
            grille(ride.to, true);
            next(ride, Phase.ARRIVE);
        }
    }

    private void end(Ride ride, boolean arrived) {
        if (ride.leaving) {
            return;
        }
        ride.leaving = true;
        rides.remove(ride.player.getUniqueId());
        if (ride.seat.isValid()) {
            ride.seat.removePassenger(ride.player);
        }
        // the grille this rider holds open falls shut
        if (ride.phase == Phase.OPEN || ride.phase == Phase.STEP_IN) {
            grille(ride.from, false);
        } else if (ride.phase == Phase.ARRIVE || ride.phase == Phase.STEP_OUT) {
            grille(ride.to, false);
        }
        if (arrived) {
            // also when they log off on the way: nobody comes back hanging in the open shaft
            int stop = ride.phase.ordinal() >= Phase.RUN.ordinal() ? ride.to : ride.from;
            Location feet = new Location(world, FEET_X[stop], STOP_Y[stop], CZ, YAW_OUT[stop], 0f);
            Location now = ride.player.getLocation();
            if (ride.phase == Phase.STEP_OUT && ride.player.isOnline()) {
                feet.setYaw(now.getYaw());
                feet.setPitch(now.getPitch());
            }
            ride.player.teleport(feet);
            ride.player.setFallDistance(0f);
            hold.add(ride.player.getUniqueId());
        }
        for (Entity part : ride.parts) {
            part.remove();
        }
        ride.car.remove();
        ride.seat.remove();
        if (world != null && task != null) {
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

    /**
     * The seat carries a rider through the barrier that shuts the gate, and the cage is not a floor: neither the
     * wall nor a fall may hurt them on the way. Falls stay plain vanilla everywhere else.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && rides.containsKey(player.getUniqueId())
                && (event.getCause() == EntityDamageEvent.DamageCause.SUFFOCATION
                || event.getCause() == EntityDamageEvent.DamageCause.FALL)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Ride ride = rides.get(id);
        if (ride != null) {
            end(ride, true);
        }
        waiting.remove(id);
        hold.remove(id);
        told.remove(id);
    }

    // ------------------------------------------------------------------ the cage and its rope

    private static ItemStack model(int cmd) {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** The hoist rope of a cage whose floor is at {@code floorY}: from the yoke straight up to the head beam. */
    private ItemDisplay rope(Location at, double floorY) {
        if (ROPE_TOP - (floorY + ROPE_AT) < 0.2) {
            return null;
        }
        return world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(model(ROPE_MODEL));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setViewRange(4.0f);
            d.setShadowRadius(0f);
            d.setBrightness(new Display.Brightness(13, 15));
            d.setTransformation(ropeShape(floorY));
        });
    }

    /** The rope model lies along z: stood upright, stretched to its length, its middle halfway up. */
    private static Transformation ropeShape(double floorY) {
        float length = (float) Math.max(0.05, ROPE_TOP - (floorY + ROPE_AT));
        return new Transformation(new Vector3f(0f, ROPE_AT + length / 2f, 0f),
                new Quaternionf().rotationTo(0f, 0f, 1f, 0f, 1f, 0f), new Vector3f(1.3f, 1.3f, length), new Quaternionf());
    }

    /**
     * The King's cage at {@code at} (the middle of its floor): a copper deck in a gilded rim, four dark posts, a
     * stepped copper roof with a gilded finial, gilded rails and thin balusters on the north and the south side, a
     * lamp under the roof, and a yoke that runs on the two guide chains. Open to the east and the west, where the
     * gates are.
     */
    private void cage(Location at, java.util.function.Consumer<Entity> each) {
        BlockData deck = Material.WAXED_CUT_COPPER.createBlockData();
        BlockData gold = Material.GOLD_BLOCK.createBlockData();
        BlockData dark = Material.POLISHED_BLACKSTONE.createBlockData();
        BlockData roof = Material.WAXED_OXIDIZED_CUT_COPPER.createBlockData();
        BlockData iron = Material.IRON_BLOCK.createBlockData();
        float h = 1.3f;
        List<float[]> boxes = new ArrayList<>();
        List<BlockData> data = new ArrayList<>();
        java.util.function.BiConsumer<BlockData, float[]> box = (block, b) -> {
            data.add(block);
            boxes.add(b);
        };
        box.accept(deck, new float[] {-h, -0.18f, -h, 2 * h, 0.18f, 2 * h});
        box.accept(gold, new float[] {-h - 0.06f, -0.25f, -h - 0.06f, 2 * h + 0.12f, 0.14f, 0.12f});
        box.accept(gold, new float[] {-h - 0.06f, -0.25f, h - 0.06f, 2 * h + 0.12f, 0.14f, 0.12f});
        box.accept(gold, new float[] {-h - 0.06f, -0.25f, -h + 0.06f, 0.12f, 0.14f, 2 * h - 0.12f});
        box.accept(gold, new float[] {h - 0.06f, -0.25f, -h + 0.06f, 0.12f, 0.14f, 2 * h - 0.12f});
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                box.accept(dark, new float[] {sx > 0 ? h - 0.16f : -h, 0f, sz > 0 ? h - 0.16f : -h, 0.16f, 2.6f, 0.16f});
                box.accept(gold, new float[] {sx > 0 ? h - 0.2f : -h - 0.04f, 2.36f, sz > 0 ? h - 0.2f : -h - 0.04f,
                        0.24f, 0.1f, 0.24f});
            }
        }
        box.accept(dark, new float[] {-h, 2.6f, -h, 2 * h, 0.16f, 0.16f});
        box.accept(dark, new float[] {-h, 2.6f, h - 0.16f, 2 * h, 0.16f, 0.16f});
        box.accept(dark, new float[] {-h, 2.6f, -h + 0.16f, 0.16f, 0.16f, 2 * h - 0.32f});
        box.accept(dark, new float[] {h - 0.16f, 2.6f, -h + 0.16f, 0.16f, 0.16f, 2 * h - 0.32f});
        box.accept(roof, new float[] {-h - 0.2f, 2.76f, -h - 0.2f, 2 * h + 0.4f, 0.1f, 2 * h + 0.4f});
        box.accept(roof, new float[] {-h + 0.25f, 2.86f, -h + 0.25f, 2 * h - 0.5f, 0.1f, 2 * h - 0.5f});
        box.accept(roof, new float[] {-h + 0.7f, 2.96f, -h + 0.7f, 2 * h - 1.4f, 0.1f, 2 * h - 1.4f});
        box.accept(gold, new float[] {-0.12f, 3.06f, -0.12f, 0.24f, 0.2f, 0.24f});
        for (int sz = -1; sz <= 1; sz += 2) {
            float rz = sz > 0 ? h - 0.13f : -h + 0.06f;
            box.accept(gold, new float[] {-h + 0.16f, 1.0f, rz, 2 * h - 0.32f, 0.07f, 0.07f});
            box.accept(gold, new float[] {-h + 0.16f, 0.5f, rz, 2 * h - 0.32f, 0.05f, 0.07f});
            for (int k = 1; k <= 4; k++) {
                box.accept(dark, new float[] {-h + 0.16f + k * (2 * h - 0.32f) / 5f - 0.025f, 0f, rz + 0.01f, 0.05f, 1.0f, 0.05f});
            }
        }
        // the lamp under the roof (the lamp of the world props): its middle and its scale, no block
        box.accept(null, new float[] {0f, 2.3f, 0f, 0.6f, 0.6f, 0.6f});
        // the yoke: a beam over the roof from one guide chain to the other, an iron shoe round each chain
        box.accept(dark, new float[] {-0.12f, 3.14f, -2.2f, 0.24f, 0.18f, 4.4f});
        box.accept(iron, new float[] {-0.2f, 3.06f, -2.2f, 0.4f, 0.34f, 0.4f});
        box.accept(iron, new float[] {-0.2f, 3.06f, 1.8f, 0.4f, 0.34f, 0.4f});
        for (int i = 0; i < boxes.size(); i++) {
            float[] b = boxes.get(i);
            BlockData block = data.get(i);
            Vector3f translation = new Vector3f(b[0], b[1], b[2]);
            Vector3f scale = new Vector3f(b[3], b[4], b[5]);
            if (block == null) {
                each.accept(world.spawn(at, ItemDisplay.class, d -> {
                    d.setPersistent(false);
                    d.addScoreboardTag(TAG);
                    d.setItemStack(model(LAMP_MODEL));
                    d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                    d.setViewRange(4.0f);
                    d.setBrightness(new Display.Brightness(15, 15));
                    d.setTransformation(new Transformation(translation, new Quaternionf(), scale, new Quaternionf()));
                }));
                continue;
            }
            each.accept(world.spawn(at, BlockDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setBlock(block);
                d.setViewRange(4.0f);
                d.setBrightness(new Display.Brightness(13, 15));
                d.setTransformation(new Transformation(translation, new Quaternionf(), scale, new Quaternionf()));
            }));
        }
    }
}
