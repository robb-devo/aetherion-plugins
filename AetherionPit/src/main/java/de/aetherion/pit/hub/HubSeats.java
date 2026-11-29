package de.aetherion.pit.hub;

import de.aetherion.pit.AetherionPit;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Places to sit down on the hub. Round 5 (2026-11-28): real bench props (a model about two blocks wide, two seats;
 * click it and you sit, looking the way the bench looks). The wooden stairs of the builds still work as before:
 * right-click one with an empty hand. Sneak to stand up.
 *
 * <pre>
 * benches:
 * - {x: 14.5, y: 65.0, z: 6.5, yaw: 135.0}     # middle of the bench on the ground; yaw = where the sitters look
 * </pre>
 */
public final class HubSeats implements Listener {

    public static final String TAG = "ae_hub_seat";
    public static final String BENCH_TAG = "ae_hub_bench";
    /**
     * How far under a seat's surface its marker stand goes: a rider's thighs lie right on the stand's own height,
     * and a seat looks sat on when they sink into it by a pixel and a half.
     */
    private static final double SINK = 0.09;
    /** the seat boards of a bench are 7 px up */
    private static final double SEAT_Y = 7.0 / 16.0 - SINK;
    private static final double SEAT_X = 0.47;
    private static final double SEAT_Z = 0.03;

    private final AetherionPit plugin;
    private final Map<UUID, ArmorStand> seats = new HashMap<>();
    /** where a sitter stands up to */
    private final Map<UUID, Location> exits = new HashMap<>();
    private final List<Bench> benches = new ArrayList<>();

    private final class Bench {
        final Location at;
        final float yaw;
        ItemDisplay model;
        final Interaction[] hit = new Interaction[2];
        /** a half somebody else sits on for good (the greeter): no click box, nobody is seated there */
        final boolean[] reserved = new boolean[2];

        Bench(Location at, float yaw) {
            this.at = at;
            this.yaw = yaw;
        }

        boolean alive() {
            return model != null && model.isValid() && (reserved[0] || hit[0] != null && hit[0].isValid())
                    && (reserved[1] || hit[1] != null && hit[1].isValid());
        }

        void remove() {
            for (Entity e : new Entity[]{model, hit[0], hit[1]}) {
                if (e != null && e.isValid()) {
                    e.remove();
                }
            }
            model = null;
            hit[0] = hit[1] = null;
        }

        Location seat(int i) {
            Vector3f local = new Vector3f((float) (i == 0 ? -SEAT_X : SEAT_X), 0, (float) SEAT_Z).rotate(HubModels.face(yaw));
            Location l = at.clone().add(local.x, SEAT_Y, local.z);
            l.setYaw(yaw);
            l.setPitch(0f);
            return l;
        }

        void spawn() {
            remove();
            World w = at.getWorld();
            model = w.spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(BENCH_TAG);
                d.setItemStack(HubModels.item(HubModels.BENCH));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setViewRange(1.2f);
                d.setBrightness(new Display.Brightness(13, 15));
                d.setTransformation(new Transformation(new Vector3f(0, 0.5f, 0), HubModels.face(yaw), new Vector3f(1, 1, 1),
                        HubModels.flip()));
            });
            for (int i = 0; i < 2; i++) {
                if (reserved[i]) {
                    continue;
                }
                Location s = seat(i);
                Location foot = new Location(w, s.getX(), at.getY(), s.getZ());
                hit[i] = w.spawn(foot, Interaction.class, d -> {
                    d.setPersistent(false);
                    d.addScoreboardTag(BENCH_TAG);
                    d.setInteractionWidth(0.94f);
                    d.setInteractionHeight(1.0f);
                    d.setResponsive(true);
                });
            }
        }
    }

    public HubSeats(AetherionPit plugin) {
        this.plugin = plugin;
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) {
                if (e.getScoreboardTags().contains(TAG) || e.getScoreboardTags().contains(BENCH_TAG)) {
                    e.remove();
                }
            }
        }
        for (Map<?, ?> m : plugin.getConfig().getMapList("benches")) {
            World w = Bukkit.getWorld(String.valueOf(m.containsKey("world") ? m.get("world") : "world"));
            if (w != null) {
                benches.add(new Bench(new Location(w, HubDecor.num(m, "x", 0), HubDecor.num(m, "y", 65), HubDecor.num(m, "z", 0)),
                        (float) HubDecor.num(m, "yaw", 0)));
            }
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 40L);
    }

    /**
     * The seat nearest {@code near} on the bench nearest it (within two blocks) is somebody's for good: its click
     * box goes and nobody is seated there. Returns where one sits on it (null when no bench is that close).
     */
    public Location reserve(Location near) {
        Bench best = null;
        int bestSeat = 0;
        double bestDist = 4.0;
        for (Bench b : benches) {
            if (b.at.getWorld() != near.getWorld()) {
                continue;
            }
            for (int i = 0; i < 2; i++) {
                double d = b.seat(i).distanceSquared(near);
                if (d < bestDist) {
                    best = b;
                    bestSeat = i;
                    bestDist = d;
                }
            }
        }
        if (best == null) {
            return null;
        }
        best.reserved[bestSeat] = true;
        if (best.hit[bestSeat] != null && best.hit[bestSeat].isValid()) {
            best.hit[bestSeat].remove();
        }
        best.hit[bestSeat] = null;
        return best.seat(bestSeat);
    }

    private boolean reservedSeat(Location seat) {
        for (Bench b : benches) {
            for (int i = 0; i < 2; i++) {
                if (b.reserved[i] && b.seat(i).getWorld() == seat.getWorld() && b.seat(i).distanceSquared(seat) < 0.09) {
                    return true;
                }
            }
        }
        return false;
    }

    private void tick() {
        for (Bench b : benches) {
            World w = b.at.getWorld();
            if (w.isChunkLoaded(b.at.getBlockX() >> 4, b.at.getBlockZ() >> 4) && !b.alive()) {
                b.spawn();
            }
        }
    }

    // ------------------------------------------------------------------ benches

    private boolean benchClick(Player player, Entity clicked) {
        for (Bench b : benches) {
            for (int i = 0; i < 2; i++) {
                if (b.hit[i] != null && b.hit[i].equals(clicked)) {
                    Vector3f front = new Vector3f(0, 0, 0.85f).rotate(HubModels.face(b.yaw));
                    Location exit = b.at.clone().add(front.x, 0, front.z);
                    if (!sit(player, b.seat(i), exit)) {
                        // this half is taken: try the other one
                        sit(player, b.seat(1 - i), exit);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBench(PlayerInteractEntityEvent event) {
        if (event.getHand() == EquipmentSlot.HAND && benchClick(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBenchHit(PrePlayerAttackEntityEvent event) {
        if (benchClick(event.getPlayer(), event.getAttacked())) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ the stairs of the builds

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || event.getClickedBlock() == null) {
            return;
        }
        Player player = event.getPlayer();
        Block b = event.getClickedBlock();
        if (!b.getType().name().endsWith("_STAIRS") || !b.getType().name().contains("SPRUCE")
                || !(b.getBlockData() instanceof Stairs stairs) || stairs.getHalf() != Stairs.Half.BOTTOM
                || player.isSneaking() || player.getInventory().getItemInMainHand().getType() != Material.AIR
                || !plugin.safeZone().isPitWorld(b.getWorld()) || !plugin.safeZone().isSafe(b.getLocation())
                || !b.getRelative(0, 1, 0).getType().isAir()) {
            return;
        }
        event.setCancelled(true);
        // the tall back of a stair is on its facing side: you sit looking the other way
        float yaw = switch (stairs.getFacing()) {
            case NORTH -> 0f;
            case SOUTH -> 180f;
            case EAST -> 90f;
            default -> -90f;
        };
        Location at = b.getLocation().add(0.5, 0.5 - SINK, 0.5);
        at.setYaw(yaw);
        sit(player, at, at.clone().add(0, 0.4, 0));
    }

    // ------------------------------------------------------------------ sitting

    /** false when somebody already sits there (or the player cannot sit right now) */
    private boolean sit(Player player, Location at, Location exit) {
        if (player.isInsideVehicle() || player.getGameMode() == GameMode.SPECTATOR || player.isSneaking()) {
            return true;
        }
        if (reservedSeat(at)) {
            return false;
        }
        for (ArmorStand s : seats.values()) {
            if (s.isValid() && s.getLocation().distanceSquared(at) < 0.09) {
                return false;
            }
        }
        ArmorStand seat = at.getWorld().spawn(at, ArmorStand.class, s -> {
            s.setPersistent(false);
            s.addScoreboardTag(TAG);
            s.setInvisible(true);
            s.setMarker(true);
            s.setSmall(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setSilent(true);
        });
        // sitting down turns you around: you look the way the seat looks
        player.setRotation(at.getYaw(), 6f);
        seat.addPassenger(player);
        seats.put(player.getUniqueId(), seat);
        exits.put(player.getUniqueId(), exit);
        player.playSound(at, Sound.BLOCK_WOOD_STEP, 0.5f, 0.8f);
        return true;
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (event.getDismounted() instanceof ArmorStand s && s.getScoreboardTags().contains(TAG)) {
            if (event.getEntity() instanceof Player p) {
                seats.remove(p.getUniqueId());
                Location out = exits.remove(p.getUniqueId());
                // standing up (sneak) puts you in front of the seat; a teleport (/hub, a gate) takes you where it goes
                if (p.isSneaking()) {
                    Location up = out != null ? out.clone() : s.getLocation().add(0, 0.7, 0);
                    up.setYaw(p.getLocation().getYaw());
                    up.setPitch(p.getLocation().getPitch());
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (p.isOnline()) {
                            p.teleport(up);
                        }
                    });
                }
            }
            Bukkit.getScheduler().runTask(plugin, s::remove);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        exits.remove(event.getPlayer().getUniqueId());
        ArmorStand s = seats.remove(event.getPlayer().getUniqueId());
        if (s != null && s.isValid()) {
            s.remove();
        }
    }

    public void removeAll() {
        seats.values().forEach(s -> {
            if (s.isValid()) {
                s.remove();
            }
        });
        seats.clear();
        benches.forEach(Bench::remove);
    }
}
