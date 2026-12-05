package de.aetherion.pit.hub;

import de.aetherion.core.api.HudStage;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.HudTop;
import de.aetherion.core.api.Vfx;
import de.aetherion.pit.AetherionPit;
import de.aetherion.pit.hub.fx.HubFx;
import de.aetherion.pit.hub.fx.HubVfx;

import io.papermc.paper.entity.TeleportFlag;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The Sky Path (Himmelspfad), the hub's own little game. Round 5 (2026-11-28): it left the tower and has its own
 * place east of the island. Start on the gold plate under the blossom arch, cross the floating stones, let the wind
 * carry you over the wide gaps, hop up the little clouds, and ring the wind bell on the last islet. A cloud then
 * takes you home to the plaza.
 *
 * <p>Iron plates are checkpoints: falling well below the last one puts you back there, the time keeps running.
 * Best times live in plugins/AetherionPit/parkour.yml and on the scroll at the start.
 *
 * <pre>
 * parkour:
 *   world: world
 *   start: [47, 65, 0]
 *   checkpoints: [[x, y, z], ...]
 *   bell: [x, y, z, yaw]                      # where the bell hangs; ringing it (walk up or click) ends the run
 *   board: [x, y, z, yaw]                     # the scroll with the best times
 *   bouncers: [{min: [x,y,z], max: [x,y,z], to: [x,y,z], ticks: 22}, ...]   # little clouds that throw you on
 *   gusts: [{min: [x,y,z], max: [x,y,z], to: [x,y,z], ticks: 22}]           # wind that carries you over a gap
 *                                             # to = where the feet come down, ticks = how long the flight takes
 *   ride: [[x,y,z], ...]                      # the cloud's way home from the bell to the plaza
 *   ride-vias: [[], [[x,y,z]], [[x,y,z], [x,y,z]]]   # ways from where a player boards the cloud to the first
 *                                             # point of ride: the first one that leads through free air is flown
 * </pre>
 */
public final class HubParkour implements Listener {

    public static final String TAG = "ae_hub_path";
    private static final TextColor TEAL = TextColor.color(0x4DD0E1);
    private static final TextColor SOFT = TextColor.color(0xC9C2D6);
    private static final TextColor GOLD = TextColor.color(0xFFD86B);
    private static final Color WIND = Color.fromRGB(0xBFEFFF);
    private static final float BELL_S = 1.7f;

    private final AetherionPit plugin;
    private final NamespacedKey itemKey;
    private World world;
    private int[] start;
    private final List<int[]> checkpoints = new ArrayList<>();
    private Location bellAt;
    private float bellYaw;
    private final List<Launcher> bouncers = new ArrayList<>();
    private final List<Launcher> gusts = new ArrayList<>();
    private final List<Vector> ridePath = new ArrayList<>();
    private final List<List<Vector>> rideVias = new ArrayList<>();
    private final Map<UUID, Run> runs = new HashMap<>();
    private final Map<UUID, Long> launched = new HashMap<>();
    private final Map<UUID, CloudRide> rides = new HashMap<>();
    private final File file;
    private final YamlConfiguration data;
    private ItemDisplay bell;
    private Interaction bellHit;
    private final List<Mark> marks = new ArrayList<>();
    private int tick;
    private int bellBusyUntil;

    private static final class Run {
        long started;
        int checkpoint = -1;
        Location respawn;
        boolean teleporting;
        BossBar bar;
    }

    /** ticks a thrown player first goes straight up before the push towards the landing spot */
    private static final int POP = 4;
    /** ticks into a throw at which the aim is taken again */
    private static final int[] TRIMS = {10, 16};
    private static final int[] STEPS = {POP, TRIMS[0], TRIMS[1]};
    private static final double AIR_DRAG = 0.91;
    /** what a sprinting player adds to their speed each tick by holding W in the air */
    private static final double AIR_ACCEL = 0.02 * 1.3 * 0.98;

    /** A box that throws whoever steps into it: {@code to} is where the feet come down, after {@code ticks} ticks. */
    private record Launcher(double[] min, double[] max, Vector to, int ticks) {
        boolean contains(Location l) {
            return l.getX() >= min[0] && l.getX() <= max[0] && l.getY() >= min[1] && l.getY() <= max[1]
                    && l.getZ() >= min[2] && l.getZ() <= max[2];
        }

        Location centre(World w) {
            return new Location(w, (min[0] + max[0]) / 2, (min[1] + max[1]) / 2, (min[2] + max[2]) / 2);
        }
    }

    private static final class CloudRide {
        ItemDisplay cloud;
        BukkitTask task;
        int step;
        boolean done;
    }

    public record Best(String name, long millis) {
    }

    /** A ring of light on the floor: the start, a checkpoint, the landing spot. Comes back when its chunk does. */
    private static final class Mark {
        final Location at;
        final Color color;
        final float radius;
        TextDisplay ring;

        Mark(Location at, Color color, float radius) {
            this.at = at;
            this.color = color;
            this.radius = radius;
        }
    }

    public HubParkour(AetherionPit plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "parkour_item");
        this.file = new File(plugin.getDataFolder(), "parkour.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
        load();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::hud, 20L, 2L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::ambient, 40L, 10L);
    }

    public boolean enabled() {
        return world != null && start != null && bellAt != null;
    }

    // ------------------------------------------------------------------ config

    private Map<?, ?> section() {
        Object raw = plugin.getConfig().get("parkour");
        if (raw instanceof ConfigurationSection cs) {
            return cs.getValues(false);
        }
        return raw instanceof Map<?, ?> m ? m : null;
    }

    private void load() {
        Map<?, ?> m = section();
        if (m == null) {
            return;
        }
        world = Bukkit.getWorld(String.valueOf(m.containsKey("world") ? m.get("world") : "world"));
        start = ints(m.get("start"));
        Object cps = m.get("checkpoints");
        if (cps instanceof List<?> list) {
            for (Object o : list) {
                int[] c = ints(o);
                if (c != null) {
                    checkpoints.add(c);
                }
            }
        }
        double[] b = doubles(m.get("bell"));
        if (b != null && world != null) {
            bellAt = new Location(world, b[0], b[1], b[2]);
            bellYaw = b.length > 3 ? (float) b[3] : 0f;
        }
        launchers(m.get("bouncers"), bouncers);
        launchers(m.get("gusts"), gusts);
        if (m.get("ride-vias") instanceof List<?> list) {
            for (Object o : list) {
                List<Vector> via = new ArrayList<>();
                if (o instanceof List<?> points) {
                    for (Object q : points) {
                        double[] v = doubles(q);
                        if (v != null) {
                            via.add(new Vector(v[0], v[1], v[2]));
                        }
                    }
                }
                rideVias.add(via);
            }
        }
        if (m.get("ride") instanceof List<?> list) {
            for (Object o : list) {
                double[] p = doubles(o);
                if (p != null) {
                    ridePath.add(new Vector(p[0], p[1], p[2]));
                }
            }
        }
    }

    private static void launchers(Object raw, List<Launcher> out) {
        if (!(raw instanceof List<?> list)) {
            return;
        }
        for (Object o : list) {
            Map<?, ?> lm = o instanceof ConfigurationSection cs ? cs.getValues(false) : o instanceof Map<?, ?> mm ? mm : null;
            if (lm == null) {
                continue;
            }
            double[] a = doubles(lm.get("min"));
            double[] b = doubles(lm.get("max"));
            double[] to = doubles(lm.get("to"));
            if (a == null || b == null || to == null) {
                continue;
            }
            int ticks = lm.get("ticks") instanceof Number n ? Math.max(POP + 6, Math.min(60, n.intValue())) : 22;
            out.add(new Launcher(new double[]{Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2])},
                    new double[]{Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2])},
                    new Vector(to[0], to[1], to[2]), ticks));
        }
    }

    private static int[] ints(Object o) {
        double[] d = doubles(o);
        return d == null ? null : new int[]{(int) Math.floor(d[0]), (int) Math.floor(d[1]), (int) Math.floor(d[2])};
    }

    private static double[] doubles(Object o) {
        if (o instanceof List<?> l && l.size() >= 3) {
            double[] out = new double[l.size()];
            for (int i = 0; i < out.length; i++) {
                if (!(l.get(i) instanceof Number n)) {
                    return null;
                }
                out[i] = n.doubleValue();
            }
            return out;
        }
        return null;
    }

    /** Where the scroll with the best times stands (yaw = where it looks). */
    public Location board() {
        Map<?, ?> m = section();
        double[] b = m == null ? null : doubles(m.get("board"));
        if (b == null || world == null) {
            return null;
        }
        return new Location(world, b[0], b[1], b[2], b.length > 3 ? (float) b[3] : 0f, 0f);
    }

    public Location startSpot() {
        return enabled() ? new Location(world, start[0] - 1.5, start[1], start[2] + 0.5, -90f, 0f) : null;
    }

    public boolean running(Player player) {
        return runs.containsKey(player.getUniqueId());
    }

    public boolean riding(Player player) {
        return rides.containsKey(player.getUniqueId());
    }

    // ------------------------------------------------------------------ movement

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!enabled()) {
            return;
        }
        Location to = event.getTo();
        Player player = event.getPlayer();
        if (to == null || to.getWorld() != world) {
            return;
        }
        Run run = runs.get(player.getUniqueId());
        if (run != null && run.respawn != null && to.getY() < run.respawn.getY() - 7) {
            back(player, run, true);
            return;
        }
        if (launch(player, to)) {
            return;
        }
        Location from = event.getFrom();
        if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY() && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        int x = to.getBlockX(), y = to.getBlockY(), z = to.getBlockZ();
        if (at(start, x, y, z)) {
            begin(player);
            return;
        }
        if (run == null) {
            return;
        }
        for (int i = 0; i < checkpoints.size(); i++) {
            if (at(checkpoints.get(i), x, y, z) && i > run.checkpoint) {
                run.checkpoint = i;
                run.respawn = center(checkpoints.get(i), player.getLocation().getYaw());
                player.playSound(to, Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.2f + 0.15f * i);
                HubFx.sound(player, to, HubFx.CHIME, 0.7f, 1.0f + 0.08f * i);
                Vfx.ring(to.clone().add(0, 0.1, 0), HubFx.GOLD, 1.3, 14);
                HubFx.stars(to.clone().add(0, 0.8, 0), 3, HubFx.GOLD, 0.4);
                boolean de = HubHolograms.german(player);
                HudStage.title(player, Title.title(Component.empty(),
                        Component.text((de ? "Rastpunkt " : "Checkpoint ") + (i + 1) + "/" + checkpoints.size(), TEAL),
                        Title.Times.times(Duration.ofMillis(80), Duration.ofMillis(700), Duration.ofMillis(300))));
                return;
            }
        }
        // under the bell: close to it on the ground it hangs over
        double bx = to.getX() - bellAt.getX(), bz = to.getZ() - bellAt.getZ(), by = to.getY() - (bellAt.getY() - 3.0);
        if (bx * bx + bz * bz < 1.7 * 1.7 && Math.abs(by) < 2.5) {
            done(player, run);
        }
    }

    /** The little clouds and the wind: both simply throw you. */
    private boolean launch(Player player, Location to) {
        if (bouncers.isEmpty() && gusts.isEmpty()) {
            return false;
        }
        long now = System.currentTimeMillis();
        Long last = launched.get(player.getUniqueId());
        if (last != null && now - last < 600L) {
            return false;
        }
        for (Launcher b : bouncers) {
            if (b.contains(to)) {
                launched.put(player.getUniqueId(), now);
                throwPlayer(player, to, b);
                Location c = b.centre(world);
                world.playSound(c, Sound.ENTITY_BREEZE_JUMP, 0.9f, 1.25f);
                world.playSound(c, Sound.BLOCK_WOOL_FALL, 1.0f, 0.7f);
                Vfx.wave(c.clone().add(0, 0.2, 0), HubFx.PALE, 1.9, 12);
                Vfx.motes(c.clone().add(0, 0.4, 0), HubFx.PALE, 5, 0.6, new Vector(0, 1.6, 0), 20);
                return true;
            }
        }
        for (Launcher g : gusts) {
            if (g.contains(to)) {
                launched.put(player.getUniqueId(), now);
                throwPlayer(player, to, g);
                Location c = g.centre(world);
                world.playSound(c, Sound.ENTITY_BREEZE_WIND_BURST, 1.0f, 0.9f);
                world.playSound(c, Sound.ENTITY_PHANTOM_FLAP, 0.7f, 1.4f);
                Location end = g.to().toLocation(world);
                for (int i = 0; i < 3; i++) {
                    Vector off = new Vector((i - 1) * 0.6, 0.4 + i * 0.35, (1 - i) * 0.4);
                    Vfx.streak(c.clone().add(off), end.clone().add(off).add(0, 1.2, 0), WIND, 0.32, 16 + i * 3);
                }
                HubFx.feathers(c.clone().add(0, 1.0, 0), 3, HubFx.PALE);
                return true;
            }
        }
        return false;
    }

    /**
     * A throw in steps. First straight up: a push along the ground loses almost half of its speed in the first tick
     * and a push in the air does not, so one and the same throw would land in two different places depending on
     * whether the player walked or jumped into it. {@link #POP} ticks later everybody is in the air, and the push
     * towards the landing spot is aimed from where the player is by then. At each of {@link #TRIMS} the aim is taken
     * again for the rest of the flight: whatever the player steered until then, they come down on the landing spot.
     * Wherever they landed on one cloud, they land in the middle of the next.
     *
     * <p>The steps go by the clock: the player's game runs twenty ticks a second even while the server hangs for a
     * moment, so each step is worked out for the tick the player is really in, and a step that comes too late to
     * matter is left out.
     */
    private void throwPlayer(Player player, Location from, Launcher l) {
        player.setFallDistance(0f);
        final double vy0 = rise(l.to().getY() - from.getY(), l.ticks());
        final Vector push = new Vector();
        final int[] pushedAt = {POP};
        final int[] next = {0};
        final long[] started = {0L};
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.setVelocity(new Vector(0, vy0, 0));
                started[0] = System.nanoTime();
            }
        });
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (started[0] == 0L || next[0] >= STEPS.length || !player.isOnline()) {
                task.cancel();
                return;
            }
            int k = (int) Math.round((System.nanoTime() - started[0]) / 50_000_000.0);
            if (l.ticks() - k < 4) {
                task.cancel();
                return;
            }
            if (k >= STEPS[next[0]]) {
                while (next[0] + 1 < STEPS.length && k >= STEPS[next[0] + 1]) {
                    next[0]++;
                }
                next[0]++;
                steer(player, from, l, vy0, k, push, pushedAt);
            }
        }, 2L, 1L);
    }

    /**
     * {@code k} ticks into a throw: the speed that brings the player from where they are to the landing spot in the
     * ticks that are left. {@code push} = the horizontal push they got last, at tick {@code pushedAt[0]}; both are
     * updated.
     */
    private void steer(Player player, Location from, Launcher l, double vy0, int k, Vector push, int[] pushedAt) {
        if (!player.isOnline() || player.getWorld() != world || player.isInsideVehicle()) {
            return;
        }
        Location at = player.getLocation();
        if (at.distanceSquared(from) > (2.5 * k + 4) * (2.5 * k + 4)) {
            return;        // no longer in this throw (a teleport: back to the checkpoint, /hub)
        }
        // the server sees the player a little late: add what they have flown since (at most four ticks: the ping
        // the server knows is an old average)
        int late = (int) Math.max(0, Math.min(4, Math.round(player.getPing() / 50.0)));
        for (int j = Math.max(k - late, pushedAt[0]); j < k; j++) {
            double f = Math.pow(AIR_DRAG, j - pushedAt[0]);
            at.add(push.getX() * f, 0, push.getZ() * f);
        }
        double dx = l.to().getX() - at.getX(), dz = l.to().getZ() - at.getZ();
        double dist = Math.hypot(dx, dz);
        double v = carry(dist, l.ticks() - k);
        push.setX(dist < 1e-3 ? 0 : dx / dist * v);
        push.setZ(dist < 1e-3 ? 0 : dz / dist * v);
        pushedAt[0] = k;
        player.setFallDistance(0f);
        player.setVelocity(new Vector(push.getX(), riseAfter(vy0, k), push.getZ()));
    }

    /** start speed that lifts the feet by dy within {@code ticks} ticks of free flight (gravity 0.08, drag 0.98) */
    private static double rise(double dy, int ticks) {
        double a = (1 - Math.pow(0.98, ticks)) / 0.02;
        return (dy + 3.92 * (ticks - a)) / a;
    }

    /** what is left of that speed k ticks later */
    private static double riseAfter(double vy0, int k) {
        double p = Math.pow(0.98, k);
        return vy0 * p - 3.92 * (1 - p);
    }

    /**
     * Horizontal start speed that covers dist within {@code ticks} ticks in the air. Holding W all the way adds a
     * few blocks; the throw counts on half of that, so hands off lands a little short of the middle and W a little
     * beyond it.
     */
    private static double carry(double dist, int ticks) {
        double s = (1 - Math.pow(AIR_DRAG, ticks)) / (1 - AIR_DRAG);
        double w = AIR_ACCEL / (1 - AIR_DRAG) * (ticks - AIR_DRAG * (1 - Math.pow(AIR_DRAG, ticks)) / (1 - AIR_DRAG));
        return Math.max(0, dist - 0.5 * w) / s;
    }

    private static boolean at(int[] p, int x, int y, int z) {
        return p != null && p[0] == x && p[2] == z && (p[1] == y || p[1] == y + 1 || p[1] == y - 1);
    }

    private Location center(int[] p, float yaw) {
        return new Location(world, p[0] + 0.5, p[1], p[2] + 0.5, yaw, 10f);
    }

    private void begin(Player player) {
        if (rides.containsKey(player.getUniqueId())) {
            return;
        }
        Run run = runs.get(player.getUniqueId());
        boolean restart = run != null;
        if (run == null) {
            run = new Run();
            runs.put(player.getUniqueId(), run);
            giveItems(player);
        }
        run.started = System.currentTimeMillis();
        run.checkpoint = -1;
        run.respawn = center(start, -90f);
        boolean de = HubHolograms.german(player);
        if (run.bar == null) {
            run.bar = BossBar.bossBar(Component.text("⏱ 0.00 s", NamedTextColor.WHITE), 0f, BossBar.Color.YELLOW,
                    BossBar.Overlay.NOTCHED_6);
            HudTop.show(player, run.bar, HudTop.Tier.EVENT);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, restart ? 1.4f : 1.0f);
        Vfx.ring(center(start, 0f).add(0, 0.1, 0), HubFx.GOLD, 1.4, 14);
        if (!restart) {
            HudStage.title(player, Title.title(Component.text(de ? "Himmelspfad" : "Sky Path", TEAL, TextDecoration.BOLD),
                    Component.text(de ? "Los! Zur Windglocke am Ende." : "Go! To the wind bell on the last islet.",
                            SOFT), Title.Times.times(Duration.ofMillis(150), Duration.ofMillis(1700), Duration.ofMillis(400))));
        }
    }

    private void done(Player player, Run run) {
        long ms = System.currentTimeMillis() - run.started;
        stop(player);
        boolean de = HubHolograms.german(player);
        String time = format(ms);
        String path = "best." + player.getUniqueId();
        long old = data.getLong(path + ".ms", Long.MAX_VALUE);
        boolean first = old == Long.MAX_VALUE;
        boolean record = ms < old;
        if (record) {
            data.set(path + ".ms", ms);
            data.set(path + ".name", player.getName());
            save();
        }
        data.set("runs." + player.getUniqueId(), data.getInt("runs." + player.getUniqueId(), 0) + 1);
        ringBell();
        HudStage.title(player, Title.title(Component.text(time, TEAL, TextDecoration.BOLD),
                Component.text(first ? (de ? "Geschafft! Deine erste Zeit." : "Done! Your first time.")
                        : record ? (de ? "Neue Bestzeit!" : "New personal best!")
                        : (de ? "Geschafft! Bestzeit: " : "Done! Best: ") + format(old), SOFT),
                Title.Times.times(Duration.ofMillis(150), Duration.ofMillis(2600), Duration.ofMillis(600))));
        player.sendMessage(Component.text(" ✦ ", TEAL).append(Component.text(de ? "Himmelspfad geschafft in " : "Sky Path done in ", SOFT))
                .append(Component.text(time, NamedTextColor.WHITE, TextDecoration.BOLD))
                .append(Component.text(record && !first ? (de ? "  (neue Bestzeit)" : "  (new best)") : "", TEAL)));
        Location at = bellAt.clone().add(0, -1.0, 0);
        Vfx.burst(at, HubFx.GOLD, 3.2, 16);
        Vfx.pillar(at.clone().add(0, -1.0, 0), HubFx.SKY, 0.7, 7, 30);
        HubFx.stars(at, 8, HubFx.GOLD, 1.0);
        HubFx.petals(at.clone().add(0, 1.5, 0), 10, 1.6);
        if (plugin.trails() != null) {
            plugin.trails().earn(player, first ? 10 : (record ? 6 : 3), "skypath");
        }
        plugin.guide().refreshParkour();
        // the cloud comes for you
        Bukkit.getScheduler().runTaskLater(plugin, () -> rideHome(player), 50L);
    }

    private void back(Player player, Run run, boolean fell) {
        if (run.teleporting) {
            return;
        }
        run.teleporting = true;
        Location to = run.respawn != null ? run.respawn : center(start, -90f);
        Bukkit.getScheduler().runTask(plugin, () -> {
            player.setFallDistance(0f);
            player.setVelocity(new Vector());
            player.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN);
            run.teleporting = false;
            if (fell) {
                player.playSound(to, Sound.ENTITY_PHANTOM_FLAP, 0.8f, 1.3f);
                HubFx.feathers(to.clone().add(0, 1.6, 0), 3, HubFx.PALE);
            }
        });
    }

    /** Called by the void catch while a run is active. */
    public boolean catchFall(Player player) {
        Run run = runs.get(player.getUniqueId());
        if (run == null) {
            return false;
        }
        back(player, run, true);
        return true;
    }

    public void stop(Player player) {
        Run run = runs.remove(player.getUniqueId());
        if (run != null) {
            takeItems(player);
            if (run.bar != null) {
                HudTop.hide(player, run.bar);
            }
        }
    }

    // ------------------------------------------------------------------ the wind bell

    private boolean bellAlive() {
        return bell != null && bell.isValid() && bellHit != null && bellHit.isValid();
    }

    private void spawnBell() {
        if (bell != null && bell.isValid()) {
            bell.remove();
        }
        if (bellHit != null && bellHit.isValid()) {
            bellHit.remove();
        }
        bell = world.spawn(bellAt, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(HubModels.item(HubModels.WIND_BELL));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(14, 15));
            d.setViewRange(1.6f);
        });
        swing(0f, 0f, 0);
        bellHit = world.spawn(bellAt.clone().add(0, -1.9, 0), Interaction.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setInteractionWidth(1.3f);
            d.setInteractionHeight(1.9f);
            d.setResponsive(true);
        });
    }

    /** the bell hangs from the model point (8, 16, 8): that point stays on the entity while the bell swings */
    private void swing(float degX, float degZ, int duration) {
        if (bell == null || !bell.isValid()) {
            return;
        }
        Quaternionf q = HubModels.face(bellYaw).rotateX((float) Math.toRadians(degX)).rotateZ((float) Math.toRadians(degZ));
        Vector3f t = new Vector3f(0, -0.5f * BELL_S, 0).rotate(q);
        bell.setInterpolationDelay(0);
        bell.setInterpolationDuration(duration);
        bell.setTransformation(new Transformation(t, q, new Vector3f(BELL_S, BELL_S, BELL_S), HubModels.flip()));
    }

    private void ringBell() {
        HubFx.sound(bellAt, HubFx.BELL, 2.2f, 1.0f);
        bellBusyUntil = tick + 9;
        float[] amp = {30f, -24f, 18f, -13f, 9f, -6f, 3f, 0f};
        for (int i = 0; i < amp.length; i++) {
            float a = amp[i];
            Bukkit.getScheduler().runTaskLater(plugin, () -> swing(a, a * 0.3f, 5), i * 5L);
        }
        HubFx.notes(bellAt.clone().add(0, -0.6, 0), 3, HubFx.GOLD);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBellClick(PlayerInteractEntityEvent event) {
        if (bellHit != null && event.getRightClicked().equals(bellHit) && event.getHand() == EquipmentSlot.HAND) {
            event.setCancelled(true);
            bellClick(event.getPlayer());
        }
    }

    @EventHandler
    public void onBellHit(PrePlayerAttackEntityEvent event) {
        if (bellHit != null && event.getAttacked().equals(bellHit)) {
            event.setCancelled(true);
            bellClick(event.getPlayer());
        }
    }

    private void bellClick(Player player) {
        Run run = runs.get(player.getUniqueId());
        if (run != null) {
            done(player, run);
        } else if (tick >= bellBusyUntil) {
            ringBell();
            // whoever rings the bell without a run is on the islet all the same: the cloud takes them home too
            if (!rides.containsKey(player.getUniqueId())) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> rideHome(player), 40L);
            }
        }
    }

    // ------------------------------------------------------------------ the cloud that takes you home

    private void rideHome(Player player) {
        if (!player.isOnline() || ridePath.size() < 2 || rides.containsKey(player.getUniqueId())
                || player.getWorld() != world || player.getLocation().distanceSquared(bellAt) > 12 * 12
                || player.isInsideVehicle()) {
            return;
        }
        boolean de = HubHolograms.german(player);
        CloudRide ride = new CloudRide();
        Location from = player.getLocation();
        ride.cloud = world.spawn(from, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(HubModels.item(HubModels.CLOUD_PUFF));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(2.0f);
            d.setTeleportDuration(10);
            d.setTransformation(new Transformation(new Vector3f(0, -0.25f, 0), new Quaternionf(), new Vector3f(0.1f, 0.1f, 0.1f),
                    HubModels.flip()));
        });
        ride.cloud.setInterpolationDelay(0);
        ride.cloud.setInterpolationDuration(8);
        ride.cloud.setTransformation(new Transformation(new Vector3f(0, -0.25f, 0), new Quaternionf(), new Vector3f(1.9f, 1.4f, 1.9f),
                HubModels.flip()));
        rides.put(player.getUniqueId(), ride);
        ride.cloud.addPassenger(player);
        world.playSound(from, Sound.ENTITY_BREEZE_INHALE, 0.8f, 1.3f);
        Vfx.wave(from.clone().add(0, 0.1, 0), HubFx.PALE, 2.0, 14);
        ActionBarLane.show(player, Component.text(de ? "Eine Wolke bringt dich nach Hause. Schau dich um!"
                : "A cloud takes you home. Have a look around!", GOLD));
        // the way: from here over the given points; ten blocks a second, one step every half second
        List<Vector> pts = wayHome(from.toVector());
        double length = 0;
        for (int i = 1; i < pts.size(); i++) {
            length += pts.get(i).distance(pts.get(i - 1));
        }
        int steps = Math.max(6, (int) Math.round(length / 5.0));
        ride.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline() || !ride.cloud.isValid() || !ride.cloud.getPassengers().contains(player)) {
                endRide(player, false);
                return;
            }
            ride.step++;
            double t = Math.min(1.0, ride.step / (double) steps);
            // ease in and out
            double e = t * t * (3 - 2 * t);
            Vector p = spline(pts, e);
            Location to = p.toLocation(world);
            ride.cloud.teleport(to, TeleportFlag.EntityState.RETAIN_PASSENGERS);
            if (ride.step % 2 == 0) {
                Vfx.motes(to.clone().add(0, -0.3, 0), HubFx.PALE, 2, 0.5, new Vector(0, -0.6, 0), 24);
            }
            if (ride.step >= steps + 2) {
                endRide(player, true);
            }
        }, 10L, 10L);
    }

    /**
     * The way home from where the player boards: start, one of the configured ways out, then the ride. The first
     * way out that leads the rider through free air is taken (the bell beam, its posts and the islet's tree stand
     * between some places and the open sky).
     */
    private List<Vector> wayHome(Vector start) {
        List<Vector> first = null;
        List<List<Vector>> vias = rideVias.isEmpty() ? List.of(List.<Vector>of()) : rideVias;
        for (List<Vector> via : vias) {
            List<Vector> pts = new ArrayList<>();
            pts.add(start);
            pts.addAll(via);
            pts.addAll(ridePath);
            if (first == null) {
                first = pts;
            }
            if (freeAir(pts, Math.min(pts.size() - 1, via.size() + 2))) {
                return pts;
            }
        }
        return first;
    }

    /** true when a rider meets no block on the first {@code legs} legs of this way */
    private boolean freeAir(List<Vector> pts, int legs) {
        int n = pts.size() - 1;
        for (int i = 0; i <= legs * 24; i++) {
            Vector p = spline(pts, i / 24.0 / n);
            for (double dy = 0.15; dy < 1.2; dy += 1.0) {
                for (double dx = -0.35; dx < 0.4; dx += 0.35) {
                    for (double dz = -0.35; dz < 0.4; dz += 0.35) {
                        if (!world.getBlockAt((int) Math.floor(p.getX() + dx), (int) Math.floor(p.getY() + dy),
                                (int) Math.floor(p.getZ() + dz)).isPassable()) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    private void endRide(Player player, boolean arrived) {
        CloudRide ride = rides.remove(player.getUniqueId());
        if (ride == null) {
            return;
        }
        ride.done = true;
        if (ride.task != null) {
            ride.task.cancel();
        }
        if (ride.cloud != null && ride.cloud.isValid()) {
            Location at = ride.cloud.getLocation();
            ride.cloud.eject();
            ride.cloud.remove();
            Vfx.wave(at.clone().add(0, 0.1, 0), HubFx.PALE, 1.8, 12);
            Vfx.motes(at.clone().add(0, 0.4, 0), HubFx.PALE, 5, 0.6, new Vector(0, 1.0, 0), 20);
            if (arrived && player.isOnline()) {
                Vector last = ridePath.get(ridePath.size() - 1);
                Location land = last.toLocation(world, player.getLocation().getYaw(), player.getLocation().getPitch());
                player.setFallDistance(0f);
                player.teleport(land, PlayerTeleportEvent.TeleportCause.PLUGIN);
                player.playSound(land, Sound.BLOCK_WOOL_FALL, 1f, 0.8f);
            }
        }
    }

    /**
     * Nobody gets off the cloud half way by sneaking (it would drop them into the sky). Anything else that takes
     * them off it, a teleport by /hub for one, goes through and ends the ride.
     */
    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player p) {
            CloudRide ride = rides.get(p.getUniqueId());
            if (ride != null && !ride.done && event.getDismounted().equals(ride.cloud) && p.isOnline()) {
                if (p.isSneaking()) {
                    event.setCancelled(true);
                } else {
                    Bukkit.getScheduler().runTask(plugin, () -> endRide(p, false));
                }
            }
        }
    }

    /** Catmull-Rom through the points, t in 0..1 over the whole way. */
    private static Vector spline(List<Vector> pts, double t) {
        int n = pts.size() - 1;
        double f = Math.max(0, Math.min(1, t)) * n;
        int i = Math.min(n - 1, (int) Math.floor(f));
        double u = f - i;
        Vector p0 = pts.get(Math.max(0, i - 1));
        Vector p1 = pts.get(i);
        Vector p2 = pts.get(i + 1);
        Vector p3 = pts.get(Math.min(n, i + 2));
        double u2 = u * u, u3 = u2 * u;
        return new Vector(cr(p0.getX(), p1.getX(), p2.getX(), p3.getX(), u, u2, u3),
                cr(p0.getY(), p1.getY(), p2.getY(), p3.getY(), u, u2, u3),
                cr(p0.getZ(), p1.getZ(), p2.getZ(), p3.getZ(), u, u2, u3));
    }

    private static double cr(double a, double b, double c, double d, double u, double u2, double u3) {
        return 0.5 * ((2 * b) + (-a + c) * u + (2 * a - 5 * b + 4 * c - d) * u2 + (-a + 3 * b - 3 * c + d) * u3);
    }

    // ------------------------------------------------------------------ markers, bell, wind: the look of the course

    private void ambient() {
        tick++;
        if (!enabled() || world.getPlayers().isEmpty()) {
            return;
        }
        if (world.isChunkLoaded(bellAt.getBlockX() >> 4, bellAt.getBlockZ() >> 4)) {
            if (!bellAlive()) {
                spawnBell();
            } else if (tick >= bellBusyUntil && tick % 6 == 0) {
                float a = (tick / 6) % 2 == 0 ? 4f : -4f;
                swing(a, -a * 0.5f, 60);
            }
        }
        if (marks.isEmpty()) {
            marks.add(new Mark(center(start, 0f).add(0, 0.06, 0), HubFx.GOLD, 0.95f));
            for (int[] c : checkpoints) {
                marks.add(new Mark(center(c, 0f).add(0, 0.06, 0), HubFx.SKY, 0.85f));
            }
            // where the last cloud sets you down
            if (!bouncers.isEmpty()) {
                marks.add(new Mark(bouncers.get(bouncers.size() - 1).to().toLocation(world).add(0, 0.06, 0), HubFx.GOLD, 1.5f));
            }
        }
        HubVfx vfx = HubFx.vfx();
        for (Mark m : marks) {
            if (vfx != null && (m.ring == null || !m.ring.isValid())
                    && world.isChunkLoaded(m.at.getBlockX() >> 4, m.at.getBlockZ() >> 4)) {
                float s = m.radius * 2f / HubVfx.GLYPH;
                m.ring = vfx.hold(m.at, HubVfx.RING, m.color, Display.Billboard.FIXED, HubVfx.flat(s, 0f, 0.0f), 0.9f);
                if (m.ring != null) {
                    m.ring.addScoreboardTag(TAG);
                    m.ring.setTextOpacity((byte) 170);
                }
            }
        }
        if (tick % 3 == 0) {
            // the wind shows itself: a streak along every gust, a puff over every little cloud
            for (Launcher g : gusts) {
                Location c = g.centre(world);
                if (near(c, 48)) {
                    Location end = c.clone().add(g.to().clone().subtract(c.toVector()).multiply(0.35));
                    Vector off = new Vector(Math.sin(tick * 0.7) * 0.5, 0.6 + Math.cos(tick * 0.9) * 0.4, Math.cos(tick * 0.5) * 0.5);
                    Vfx.streak(c.clone().add(off), end.add(off).add(0, 1.0, 0), WIND, 0.18, 14);
                }
            }
        }
        if (tick % 4 == 0) {
            for (Launcher b : bouncers) {
                Location c = b.centre(world);
                if (near(c, 40)) {
                    Vfx.motes(c.clone().add(0, 0.3, 0), HubFx.PALE, 1, 0.7, new Vector(0, 0.9, 0), 26);
                }
            }
        }
    }

    private boolean near(Location c, double radius) {
        if (!world.isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4)) {
            return false;
        }
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(c) < radius * radius) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ hud + items

    private void hud() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Run> e : runs.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null) {
                continue;
            }
            Run run = e.getValue();
            Location l = p.getLocation();
            if (l.getWorld() != world || (l.getX() < start[0] - 8 && l.getY() < start[1] + 4)) {
                // walked back onto the island (the course lies east of its start, its clouds high above): the run is over
                Bukkit.getScheduler().runTask(plugin, () -> stop(p));
                continue;
            }
            if (run.bar != null) {
                boolean de = HubHolograms.german(p);
                long best = data.getLong("best." + p.getUniqueId() + ".ms", Long.MAX_VALUE);
                run.bar.name(Component.text((de ? "Himmelspfad  " : "Sky Path  "), TEAL, TextDecoration.BOLD)
                        .append(Component.text("⏱ " + format(now - run.started), NamedTextColor.WHITE))
                        .append(Component.text("   ⚑ " + (run.checkpoint + 1) + "/" + checkpoints.size(), SOFT))
                        .append(Component.text(best == Long.MAX_VALUE ? "" : (de ? "   Bestzeit " : "   best ") + format(best), SOFT)));
                run.bar.progress(Math.min(1f, (run.checkpoint + 1) / (float) (checkpoints.size() + 1)));
            }
        }
    }

    private ItemStack tool(Material m, String en, String de, String id, Player player) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        boolean g = HubHolograms.german(player);
        meta.displayName(Component.text(g ? de : en, TEAL).decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, id);
        it.setItemMeta(meta);
        return it;
    }

    private void giveItems(Player player) {
        player.getInventory().setItem(6, tool(Material.FEATHER, "Back to checkpoint", "Zurück zum Rastpunkt", "back", player));
        player.getInventory().setItem(7, tool(Material.CLOCK, "Restart", "Neu starten", "restart", player));
        player.getInventory().setItem(8, tool(Material.BARRIER, "Leave the Sky Path", "Himmelspfad verlassen", "quit", player));
    }

    private void takeItems(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack it = contents[i];
            if (it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(itemKey, PersistentDataType.STRING)) {
                player.getInventory().setItem(i, null);
            }
        }
    }

    /** Stepping on the course plates is ours: no WorldGuard "you can't use that here" in the chat. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlate(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL && event.getClickedBlock() != null
                && event.getClickedBlock().getType().name().endsWith("PRESSURE_PLATE")
                && event.getClickedBlock().getWorld() == world) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.OFF_HAND || event.getItem() == null || !event.getItem().hasItemMeta()) {
            return;
        }
        String id = event.getItem().getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        if (id == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        Run run = runs.get(player.getUniqueId());
        if (run == null) {
            takeItems(player);
            return;
        }
        switch (id) {
            case "back" -> back(player, run, false);
            case "restart" -> {
                run.respawn = center(start, -90f);
                back(player, run, false);
                Bukkit.getScheduler().runTaskLater(plugin, () -> begin(player), 2L);
            }
            default -> {
                stop(player);
                Location spawn = plugin.safeZone().spawn();
                if (spawn != null) {
                    player.teleport(spawn);
                }
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        stop(event.getPlayer());
        endRide(event.getPlayer(), false);
        launched.remove(event.getPlayer().getUniqueId());
    }

    /** /hub, a gate, any teleport that is not ours ends the run (ours set run.teleporting). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Run run = runs.get(event.getPlayer().getUniqueId());
        if (run != null && !run.teleporting) {
            Bukkit.getScheduler().runTask(plugin, () -> stop(event.getPlayer()));
        }
    }

    /** Left-over course items (crash mid-run) never stay in an inventory. */
    @EventHandler
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        takeItems(event.getPlayer());
    }

    // ------------------------------------------------------------------ best times

    public List<Best> top(int n) {
        List<Best> out = new ArrayList<>();
        ConfigurationSection s = data.getConfigurationSection("best");
        if (s != null) {
            for (String k : s.getKeys(false)) {
                out.add(new Best(s.getString(k + ".name", "?"), s.getLong(k + ".ms", Long.MAX_VALUE)));
            }
        }
        out.sort((a, b) -> Long.compare(a.millis(), b.millis()));
        return out.size() > n ? out.subList(0, n) : out;
    }

    public static String format(long ms) {
        if (ms == Long.MAX_VALUE || ms < 0) {
            return "--";
        }
        return String.format(Locale.ROOT, "%d.%02d s", ms / 1000, (ms % 1000) / 10);
    }

    /** A player wipe: this player's best time and run count go (the board is redrawn on the next finish). */
    public void forget(UUID id) {
        if (id == null) {
            return;
        }
        runs.remove(id);
        launched.remove(id);
        if (data.contains("best." + id) || data.contains("runs." + id)) {
            data.set("best." + id, null);
            data.set("runs." + id, null);
            save();
        }
    }

    private void save() {
        try {
            data.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save parkour.yml: " + ex.getMessage());
        }
    }

    public void shutdown() {
        for (UUID id : new ArrayList<>(runs.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                stop(p);
            }
        }
        for (UUID id : new ArrayList<>(rides.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                endRide(p, false);
            }
        }
        for (Entity e : new Entity[]{bell, bellHit}) {
            if (e != null && e.isValid()) {
                e.remove();
            }
        }
        marks.forEach(m -> {
            if (m.ring != null && m.ring.isValid()) {
                m.ring.remove();
            }
        });
        save();
    }
}
