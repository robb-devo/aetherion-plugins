package de.aetherion.core.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Places to sit that belong to a world (2026-12-09, Robb: "die Bänke dort durch echte Bänke ersetzen ... Stühle ...
 * Tische"): the benches and stools among a world's props ({@link WorldDecor}) are models without a body, so the
 * world's {@code decor.json} lists where one sits on them, and this makes each such spot a seat: click it and you
 * sit, sneak and you stand up in front of it.
 *
 * <pre>
 * {"seats": [{"x": 10.5, "y": 87.54, "z": -3.2, "yaw": 90, "out": [10.5, 87.0, -4.1]}, ...]}
 * </pre>
 * {@code x y z} is the middle of the seat's top (where one sits), {@code yaw} the way the sitter looks, {@code out}
 * where one stands after getting up (default: 0.85 blocks in front of the seat, on the floor under it).
 *
 * <p>Each seat is a click box (an interaction entity, never saved) while its chunk is loaded; a sitter rides an
 * invisible marker stand that goes when they get up. A world without seats costs nothing. Morningbell's benches
 * (AetherionTutorial's IsleProps) and the hub's (HubSeats) keep their own code; this is the one for every other
 * world.
 */
public final class WorldSeats implements Listener {

    public static final String TAG = "ae_world_seat_box";
    public static final String SEAT_TAG = "ae_world_seat";
    /** a rider sits a little above a marker stand: the stand is this much under the seat's top */
    private static final double SINK = 0.09;
    private static final float BOX_WIDTH = 0.9f;
    private static final float BOX_HEIGHT = 0.9f;

    private static final class Seat {
        final String world;
        final double x, y, z;
        final float yaw;
        final double[] out;
        Interaction box;

        Seat(String world, double x, double y, double z, float yaw, double[] out) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.out = out;
        }
    }

    private final Plugin plugin;
    private final Map<String, List<Seat>> seats = new HashMap<>();
    private final Map<UUID, ArmorStand> sitting = new HashMap<>();
    private final Map<UUID, Location> exits = new HashMap<>();
    private BukkitTask task;

    public WorldSeats(Plugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (World world : Bukkit.getWorlds()) {
            load(world);
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 10L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
        }
        sitting.values().forEach(s -> {
            if (s.isValid()) {
                s.remove();
            }
        });
        sitting.clear();
        exits.clear();
        for (List<Seat> list : seats.values()) {
            for (Seat seat : list) {
                if (seat.box != null && seat.box.isValid()) {
                    seat.box.remove();
                }
            }
        }
        seats.clear();
    }

    /** The seats a decor file lists; an entry without a place is left out. */
    static List<double[]> parse(String json) {
        List<double[]> out = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        if (!root.has("seats")) {
            return out;
        }
        for (JsonElement el : root.getAsJsonArray("seats")) {
            JsonObject o = el.getAsJsonObject();
            if (!o.has("x") || !o.has("y") || !o.has("z")) {
                continue;
            }
            double x = o.get("x").getAsDouble(), y = o.get("y").getAsDouble(), z = o.get("z").getAsDouble();
            double yaw = o.has("yaw") ? o.get("yaw").getAsDouble() : 0.0;
            double rad = Math.toRadians(yaw);
            double ox = x - Math.sin(rad) * 0.85, oy = Math.floor(y), oz = z + Math.cos(rad) * 0.85;
            if (o.has("out")) {
                JsonArray a = o.getAsJsonArray("out");
                if (a.size() >= 3) {
                    ox = a.get(0).getAsDouble();
                    oy = a.get(1).getAsDouble();
                    oz = a.get(2).getAsDouble();
                }
            }
            out.add(new double[] {x, y, z, yaw, ox, oy, oz});
        }
        return out;
    }

    private void load(World world) {
        File file = new File(world.getWorldFolder(), WorldDecor.FILE);
        if (!file.isFile()) {
            return;
        }
        List<Seat> list = new ArrayList<>();
        try {
            for (double[] s : parse(Files.readString(file.toPath(), StandardCharsets.UTF_8))) {
                list.add(new Seat(world.getName(), s[0], s[1], s[2], (float) s[3], new double[] {s[4], s[5], s[6]}));
            }
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("WorldSeats: could not read " + file + ": " + e.getMessage());
            return;
        }
        if (!list.isEmpty()) {
            seats.put(world.getName(), list);
            plugin.getLogger().info("WorldSeats: " + list.size() + " seats in '" + world.getName() + "'");
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        load(event.getWorld());
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        seats.remove(event.getWorld().getName());
    }

    /** Twice a second: every seat in a loaded chunk has its click box. */
    private void tick() {
        for (Map.Entry<String, List<Seat>> e : seats.entrySet()) {
            World world = Bukkit.getWorld(e.getKey());
            if (world == null || world.getPlayers().isEmpty()) {
                continue;
            }
            for (Seat seat : e.getValue()) {
                if (seat.box != null && seat.box.isValid()) {
                    continue;
                }
                if (!world.isChunkLoaded((int) Math.floor(seat.x) >> 4, (int) Math.floor(seat.z) >> 4)) {
                    continue;
                }
                Location foot = new Location(world, seat.x, seat.y - 0.45, seat.z);
                seat.box = world.spawn(foot, Interaction.class, d -> {
                    d.setPersistent(false);
                    d.addScoreboardTag(TAG);
                    d.setInteractionWidth(BOX_WIDTH);
                    d.setInteractionHeight(BOX_HEIGHT);
                    d.setResponsive(true);
                });
            }
        }
    }

    private boolean click(Player player, Entity clicked) {
        if (!(clicked instanceof Interaction) || !clicked.getScoreboardTags().contains(TAG)) {
            return false;
        }
        List<Seat> list = seats.get(clicked.getWorld().getName());
        if (list == null) {
            return true;
        }
        for (Seat seat : list) {
            if (clicked.equals(seat.box)) {
                sit(player, seat);
                return true;
            }
        }
        return true;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent event) {
        if (event.getHand() == EquipmentSlot.HAND && click(event.getPlayer(), event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent event) {
        if (click(event.getPlayer(), event.getAttacked())) {
            event.setCancelled(true);
        }
    }

    private void sit(Player player, Seat seat) {
        if (player.isInsideVehicle() || player.getGameMode() == GameMode.SPECTATOR || player.isSneaking()) {
            return;
        }
        World world = player.getWorld();
        Location at = new Location(world, seat.x, seat.y - SINK, seat.z, seat.yaw, 0f);
        for (ArmorStand s : sitting.values()) {
            if (s.isValid() && s.getWorld() == world && s.getLocation().distanceSquared(at) < 0.09) {
                return;                                    // somebody sits there
            }
        }
        ArmorStand stand = world.spawn(at, ArmorStand.class, s -> {
            s.setPersistent(false);
            s.addScoreboardTag(SEAT_TAG);
            s.setInvisible(true);
            s.setMarker(true);
            s.setSmall(true);
            s.setGravity(false);
            s.setInvulnerable(true);
            s.setSilent(true);
        });
        player.setRotation(seat.yaw, 6f);
        stand.addPassenger(player);
        sitting.put(player.getUniqueId(), stand);
        exits.put(player.getUniqueId(), new Location(world, seat.out[0], seat.out[1], seat.out[2]));
        player.playSound(at, Sound.BLOCK_WOOD_STEP, 0.5f, 0.8f);
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getDismounted() instanceof ArmorStand s) || !s.getScoreboardTags().contains(SEAT_TAG)) {
            return;
        }
        if (event.getEntity() instanceof Player p) {
            sitting.remove(p.getUniqueId());
            Location out = exits.remove(p.getUniqueId());
            if (p.isSneaking() && out != null) {
                Location up = out.clone();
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

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        exits.remove(event.getPlayer().getUniqueId());
        ArmorStand s = sitting.remove(event.getPlayer().getUniqueId());
        if (s != null && s.isValid()) {
            s.remove();
        }
    }
}
