package de.aetherion.pit.hub;

import de.aetherion.core.api.Vfx;
import de.aetherion.pit.AetherionPit;
import de.aetherion.pit.hub.fx.HubFx;
import de.aetherion.pit.hub.fx.HubVfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Things that happen in the hub's sky (round 5, 2026-11-28). Since 2026-11-29 evening (Robb: "the ship may fly
 * around all the time, it just looks great; the dragon every three to five minutes through a kind of portal, its
 * round, and through a portal away again; and they must not collide"): the sky ship sails round the island the whole
 * time somebody is on the hub; every three to five minutes a ring of light opens far out in the sky, the dragon
 * comes out of it, winds round the middle of the island, dips over the plaza and flies into a second ring that
 * closes behind it; between them paper lanterns rise or shooting stars fall now and then. The dragon does its round
 * inside the ship's ring and crosses it only high above the ship ({@link #SHIP_GAP}; {@code /pit event check}
 * measures it, the log says it once after the first arrival). They never touch the paths and print nothing: a sound
 * from their direction is the only cue.
 *
 * <p>Everything is a display entity, never saved; chunks along the way are held with plugin tickets while something
 * flies there. {@code /pit event <ship|dragon|lanterns|stars|check|stop>} starts one by hand.
 *
 * <pre>
 * events:
 *   enabled: true
 *   gap-seconds: 150                  # between lanterns and stars
 *   dragon-seconds: [180, 300]        # between two dragons (optional, this is the default)
 *   centre: [-3.0, 66.0, -5.0]        # the middle of the island
 * </pre>
 */
public final class HubEvents implements Listener {

    public static final String TAG = "ae_hub_event";
    /** the dragon's way never comes closer to the ship's way than this (the ship is about forty blocks across) */
    private static final double SHIP_GAP = 30.0;

    private interface SkyEvent {
        /** called every 2 ticks; false when it is over */
        boolean tick(int t);

        void stop();
    }

    private final AetherionPit plugin;
    private final boolean enabled;
    private final int gapTicks;
    private final int dragonMin;
    private final int dragonMax;
    private World world;
    private Vector centre;
    private SkyEvent current;
    private int age;
    private long now;
    private long nextAt;
    private int index;
    private ShipLoop ship;
    private Dragon dragon;
    private int dragonAge;
    private long dragonAt;
    private final Set<Long> tickets = new HashSet<>();
    private final Set<Long> shipTickets = new HashSet<>();
    private final Set<Long> dragonTickets = new HashSet<>();
    /** the set {@link #hold} files a chunk ticket in: the ship's, the dragon's or that of the lanterns and stars */
    private Set<Long> into = tickets;
    private static final String[] ORDER = {"stars", "lanterns"};

    public HubEvents(AetherionPit plugin) {
        this.plugin = plugin;
        this.enabled = plugin.getConfig().getBoolean("events.enabled", false);
        this.gapTicks = Math.max(30, plugin.getConfig().getInt("events.gap-seconds", 150)) * 20;
        List<Integer> d = plugin.getConfig().getIntegerList("events.dragon-seconds");
        int lo = d.size() >= 1 ? d.get(0) : 180;
        int hi = d.size() >= 2 ? d.get(1) : 300;
        this.dragonMin = Math.max(60, Math.min(lo, hi)) * 20;
        this.dragonMax = Math.max(this.dragonMin, Math.max(lo, hi) * 20);
        List<Double> c = plugin.getConfig().getDoubleList("events.centre");
        this.world = Bukkit.getWorld(plugin.getConfig().getString("safe-zone.world", "world"));
        this.centre = c.size() >= 3 ? new Vector(c.get(0), c.get(1), c.get(2)) : new Vector(-3, 66, -5);
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
        if (world == null) {
            return;
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 60L, 2L);
        nextAt = 20L * 60;
        dragonAt = 20L * 45;
        index = ThreadLocalRandom.current().nextInt(ORDER.length);
    }

    private void tick() {
        now += 2;
        boolean nobody = world.getPlayers().isEmpty();
        // the ship: round and round while somebody is here
        if (enabled && !nobody) {
            if (ship == null) {
                ship = new ShipLoop();
            }
            into = shipTickets;
            try {
                ship.tick(now);
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Sky ship failed: " + ex);
                stopShip();
            } finally {
                into = tickets;
            }
        } else if (ship != null) {
            stopShip();
        }
        // the dragon: every few minutes, through its rings
        if (dragon != null) {
            dragonAge += 2;
            boolean more;
            into = dragonTickets;
            try {
                more = dragon.tick(dragonAge);
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Dragon failed: " + ex);
                more = false;
            } finally {
                into = tickets;
            }
            if (!more || nobody) {
                endDragon();
            }
        } else if (enabled && !nobody && now >= dragonAt) {
            startDragon();
        }
        // lanterns or shooting stars, one at a time
        if (current != null) {
            age += 2;
            boolean more;
            try {
                more = current.tick(age);
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Sky event failed: " + ex);
                more = false;
            }
            if (!more || nobody) {
                endCurrent();
            }
            return;
        }
        if (enabled && now >= nextAt && !nobody) {
            start(ORDER[index % ORDER.length]);
            index++;
        }
    }

    /** Somebody arrives in an empty hub: the dragon comes soon, not in five minutes. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!enabled) {
            return;
        }
        if (dragon == null && world != null && world.getPlayers().size() <= 1 && dragonAt - now > 20L * 45) {
            dragonAt = now + 20L * 45;
        }
        if (current == null && nextAt - now > 20L * 90) {
            nextAt = now + 20L * 90;
        }
        warmLifts();
    }

    public boolean start(String id) {
        String key = id.toLowerCase(Locale.ROOT);
        if (key.equals("ship")) {
            // a fresh ship: the next tick sails it in again where the lap is now
            stopShip();
            return true;
        }
        if (key.equals("dragon")) {
            endDragon();
            return startDragon();
        }
        endCurrent();
        SkyEvent e = switch (key) {
            case "lanterns" -> new Lanterns();
            case "stars" -> new Stars();
            default -> null;
        };
        if (e == null) {
            return false;
        }
        current = e;
        age = 0;
        return true;
    }

    private boolean startDragon() {
        into = dragonTickets;
        try {
            dragon = new Dragon(ThreadLocalRandom.current().nextBoolean());
        } finally {
            into = tickets;
        }
        dragonAge = 0;
        return true;
    }

    /** Stops whatever runs besides the ship: the dragon, the lanterns, the stars ({@code /pit event stop}). */
    public void end() {
        endCurrent();
        endDragon();
    }

    private void endCurrent() {
        if (current != null) {
            try {
                current.stop();
            } catch (RuntimeException ignored) {
                // the parts are removed by tag anyway
            }
            current = null;
            nextAt = now + gapTicks;
        }
        release(tickets);
    }

    private void endDragon() {
        if (dragon != null) {
            try {
                dragon.stop();
            } catch (RuntimeException ignored) {
                // the parts are removed by tag anyway
            }
            dragon = null;
        }
        int spread = dragonMax - dragonMin;
        dragonAt = now + dragonMin + (spread > 0 ? ThreadLocalRandom.current().nextInt(spread + 1) : 0);
        release(dragonTickets);
    }

    private void stopShip() {
        if (ship != null) {
            try {
                ship.stop();
            } catch (RuntimeException ignored) {
                // the parts are removed by tag anyway
            }
            ship = null;
        }
        release(shipTickets);
    }

    /** Lets go of the chunks in {@code set} that nothing else in the sky still holds. */
    private void release(Set<Long> set) {
        for (long key : set) {
            boolean other = (set != tickets && tickets.contains(key)) || (set != shipTickets && shipTickets.contains(key))
                    || (set != dragonTickets && dragonTickets.contains(key));
            if (!other) {
                world.removePluginChunkTicket((int) (key >> 32), (int) key, plugin);
            }
        }
        set.clear();
    }

    public void shutdown() {
        if (world == null) {
            return;
        }
        endCurrent();
        endDragon();
        stopShip();
        for (Entity e : world.getEntities()) {
            if (e.getScoreboardTags().contains(TAG)) {
                e.remove();
            }
        }
    }

    // ------------------------------------------------------------------ keeping the sky clear of the island

    /**
     * Raises a way through the sky wherever the island stands in it (2026-11-29, Robb: "the dragon flew right
     * through the big arch"): every point keeps {@code clear} blocks over the highest block within {@code radius}
     * of it (the heightmap of loaded chunks: trees, roofs, the arch), and the rise starts {@code spread} points
     * before the obstacle and eases out after it, so whatever flies there climbs over instead of jumping.
     * Each column is read once. Returns the highest lift.
     */
    private final java.util.Map<String, double[]> lifts = new java.util.HashMap<>();
    private boolean warming;
    /** where the last checked dragon climbed most, for {@code /pit event check} */
    private String lastClimb = "";

    /**
     * The lift of every point of a way (see {@link #clearOfBuildings}), worked out once per variant and kept: the
     * island's buildings only change when staff build, and {@code /pit event check} reads them again.
     */
    private double[] liftsFor(String key, List<Vector> way, double radius, double clear, int spread) {
        double[] done = lifts.get(key);
        if (done != null && done.length == way.size()) {
            return done;
        }
        List<Vector> copy = new ArrayList<>();
        for (Vector v : way) {
            copy.add(v.clone());
        }
        clearOfBuildings(copy, radius, clear, spread);
        double[] up = new double[way.size()];
        for (int i = 0; i < up.length; i++) {
            up[i] = copy.get(i).getY() - way.get(i).getY();
        }
        lifts.put(key, up);
        return up;
    }

    private double clearOfBuildings(List<Vector> way, double radius, double clear, int spread) {
        int n = way.size();
        double[] need = new double[n];
        Tops tops = new Tops(way, radius);
        for (int i = 0; i < n; i++) {
            Vector p = way.get(i);
            int top = topAround(p.getX(), p.getZ(), radius, tops);
            if (top != Integer.MIN_VALUE) {
                need[i] = Math.max(0.0, top + 1 + clear - p.getY());
            }
        }
        double most = 0;
        double[] lift = new double[n];
        for (int i = 0; i < n; i++) {
            for (int j = Math.max(0, i - spread); j <= Math.min(n - 1, i + spread); j++) {
                if (need[j] > 0) {
                    double d = Math.abs(i - j) / (double) (spread + 1);
                    lift[i] = Math.max(lift[i], need[j] * (0.5 + 0.5 * Math.cos(Math.PI * d)));
                }
            }
        }
        for (int i = 0; i < n; i++) {
            if (lift[i] > 0) {
                way.get(i).setY(way.get(i).getY() + lift[i]);
                most = Math.max(most, lift[i]);
            }
        }
        return most;
    }

    /** the highest block within {@code radius} of x/z (loaded chunks only); MIN_VALUE where there is nothing */
    private int topAround(double x, double z, double radius, Tops tops) {
        int top = Integer.MIN_VALUE;
        int r = (int) Math.ceil(radius);
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        double rr = radius * radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > rr) {
                    continue;
                }
                int y = tops.at(bx + dx, bz + dz);
                if (y > top) {
                    top = y;
                }
            }
        }
        return top;
    }

    /** the island's column tops around a way, each column read once from the heightmap (empty = MIN_VALUE) */
    private final class Tops {
        private static final int UNREAD = Integer.MIN_VALUE + 1;
        private final int x0;
        private final int z0;
        private final int w;
        private final int h;
        private final int[] cells;
        private final int floor = world.getMinHeight();

        Tops(List<Vector> way, double radius) {
            double minX = Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (Vector v : way) {
                minX = Math.min(minX, v.getX());
                maxX = Math.max(maxX, v.getX());
                minZ = Math.min(minZ, v.getZ());
                maxZ = Math.max(maxZ, v.getZ());
            }
            int r = (int) Math.ceil(radius) + 1;
            x0 = (int) Math.floor(minX) - r;
            z0 = (int) Math.floor(minZ) - r;
            w = (int) Math.floor(maxX) + r - x0 + 1;
            h = (int) Math.floor(maxZ) + r - z0 + 1;
            cells = new int[Math.max(1, w * h)];
            java.util.Arrays.fill(cells, UNREAD);
        }

        int at(int x, int z) {
            int i = (x - x0) * h + (z - z0);
            if (x < x0 || z < z0 || x >= x0 + w || z >= z0 + h) {
                return Integer.MIN_VALUE;
            }
            int y = cells[i];
            if (y == UNREAD) {
                y = Integer.MIN_VALUE;
                if (world.isChunkLoaded(x >> 4, z >> 4)) {
                    int top = world.getHighestBlockYAt(x, z);
                    if (top > floor) {
                        y = top;
                    }
                }
                cells[i] = y;
            }
            return y;
        }
    }

    /**
     * Works the ways out ahead of time, one a tick, a while after somebody arrived (the island around the spawn is
     * loaded then), so nothing has to read the island when it starts; then measures once how far the dragon stays
     * from the ship and writes it to the log (a warning when it is less than {@link #SHIP_GAP}).
     */
    private boolean gapLogged;

    private void warmLifts() {
        if (warming || (lifts.size() >= 3 && gapLogged) || world == null || world.getPlayers().isEmpty()) {
            return;
        }
        warming = true;
        Runnable[] steps = {ShipLoop::new, () -> new Dragon(false), () -> new Dragon(true), () -> {
            if (!gapLogged) {
                gapLogged = true;
                ShipLoop s = new ShipLoop();
                double g0 = new Dragon(false).gapTo(s), g1 = new Dragon(true).gapTo(s);
                String line = String.format(Locale.ROOT, "Sky: the dragon keeps %.0f / %.0f blocks from the ship's way "
                        + "(at least %.0f wanted)", g0, g1, SHIP_GAP);
                if (Math.min(g0, g1) < SHIP_GAP) {
                    plugin.getLogger().warning(line + " - too close");
                } else {
                    plugin.getLogger().info(line);
                }
            }
        }};
        for (int i = 0; i < steps.length; i++) {
            Runnable step = steps[i];
            boolean last = i == steps.length - 1;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                try {
                    if (!world.getPlayers().isEmpty()) {
                        step.run();
                    }
                } catch (RuntimeException ex) {
                    plugin.getLogger().warning("Sky events: could not read the island: " + ex);
                } finally {
                    if (last) {
                        warming = false;
                    }
                }
            }, 20L * 12 + i * 3L);
        }
    }

    /** {@code /pit event check}: how far the ship's and the dragon's ways climb over the island, how far apart they stay */
    public String clearanceReport() {
        if (world == null) {
            return "no hub world";
        }
        lifts.clear();
        long t0 = System.nanoTime();
        ShipLoop s = new ShipLoop();
        Dragon d0 = new Dragon(false);
        String where0 = lastClimb;
        Dragon d1 = new Dragon(true);
        String where1 = lastClimb;
        double g0 = d0.gapTo(s), g1 = d1.gapTo(s);
        double ms = (System.nanoTime() - t0) / 1e6;
        Location spawn = plugin.safeZone().spawn();
        return String.format(Locale.ROOT, "ship lifts up to %.1f; dragon lifts %.1f (%s, over the spawn at y %.0f) / "
                        + "%.1f (%s, over the spawn at y %.0f) blocks; dragon to ship at least %.0f / %.0f blocks "
                        + "(%.0f wanted%s) (%.1f ms for all three, then kept)",
                s.maxLift, d0.maxLift, where0, d0.overSpawn(spawn), d1.maxLift, where1, d1.overSpawn(spawn), g0, g1,
                SHIP_GAP, Math.min(g0, g1) < SHIP_GAP ? ", TOO CLOSE" : "", ms);
    }

    // ------------------------------------------------------------------ helpers

    /** keep the chunk under a far display loaded while the event runs */
    private void hold(Location at) {
        int cx = at.getBlockX() >> 4, cz = at.getBlockZ() >> 4;
        long key = ((long) cx << 32) | (cz & 0xFFFFFFFFL);
        if (into.add(key)) {
            world.addPluginChunkTicket(cx, cz, plugin);
        }
    }

    private ItemDisplay part(Location at, int code, int teleportTicks) {
        hold(at);
        return world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(HubModels.item(code));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(6.0f);
            d.setTeleportDuration(teleportTicks);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.01f, 0.01f, 0.01f),
                    HubModels.flip()));
        });
    }

    private static void pose(ItemDisplay d, Vector3f t, Quaternionf q, float s, int ticks) {
        if (d == null || !d.isValid()) {
            return;
        }
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(new Transformation(t, q, new Vector3f(s, s, s), HubModels.flip()));
    }

    private void move(Entity e, Location to) {
        if (e != null && e.isValid()) {
            hold(to);
            e.teleport(to);
        }
    }

    /** a sound from the direction of something far away, for everybody on the hub */
    private void cue(Vector from, String key, float volume, float pitch) {
        for (Player p : world.getPlayers()) {
            Vector dir = from.clone().subtract(p.getLocation().toVector());
            double dist = dir.length();
            Location at = dist < 20 ? from.toLocation(world) : p.getLocation().add(dir.normalize().multiply(18));
            p.playSound(at, key, SoundCategory.AMBIENT, volume, pitch);
        }
    }

    private void cue(Vector from, Sound sound, float volume, float pitch) {
        for (Player p : world.getPlayers()) {
            Vector dir = from.clone().subtract(p.getLocation().toVector());
            double dist = dir.length();
            Location at = dist < 20 ? from.toLocation(world) : p.getLocation().add(dir.normalize().multiply(18));
            p.playSound(at, sound, SoundCategory.AMBIENT, volume, pitch);
        }
    }

    // ------------------------------------------------------------------ the sky ship

    /**
     * An elven ship sails round the island the whole time somebody is on the hub (2026-11-29 evening, Robb: "the ship
     * can fly around all the time, it just looks great"): one lap in three minutes, widest and highest in the west
     * where the spawn looks into the sunset (76 blocks out, 44 up), closest behind the spawn (64 out, 36 up), climbing
     * over whatever of the island reaches into its way. Its place on the lap follows the clock, so somebody who comes
     * back finds it further on, not at a start. Models as before (2026-11-29 afternoon: a curved dark hull with a
     * cabin, a figurehead, lit windows and crystals under the keel, three sails and a jib, feathered wings): four
     * displays and at most ten cloud puffs in its wake, moved twice a second with interpolation; the horn now and then.
     */
    private final class ShipLoop {
        private static final float S = 13.0f;
        private static final int LAP = 20 * 180;
        /** samples round the lap for the lift over the island, one a degree */
        private static final int N = 360;
        private static final int SPREAD = 10;
        private static final double A0 = Math.toRadians(98);
        /** cloud puffs in the wake: one a second, each lives ten seconds, then it is used again */
        private static final int WAKE = 10;
        private static final int WAKE_LIFE = 20 * 10;
        private final double[] lift = new double[N];
        private final double maxLift;
        private ItemDisplay hull;
        private ItemDisplay sail;
        private ItemDisplay finL;
        private ItemDisplay finR;
        private final ItemDisplay[] wake = new ItemDisplay[WAKE];
        private final long[] wakeBorn = new long[WAKE];
        private int wakeNext;
        private long born = -1;

        ShipLoop() {
            // nothing of the island may reach into it: hull, wings and the crystals under the keel (about twenty
            // blocks around its middle, thirteen below it); the way runs on past both ends of the lap, so a climb
            // over something near the start is as smooth as anywhere else
            List<Vector> way = new ArrayList<>();
            for (int i = -SPREAD; i <= N + SPREAD; i++) {
                way.add(circle(i / (double) N));
            }
            double[] up = liftsFor("ship-loop", way, 20.0, 13.0, SPREAD);
            double most = 0;
            for (int i = 0; i < N; i++) {
                lift[i] = up[i + SPREAD];
                most = Math.max(most, lift[i]);
            }
            maxLift = most;
        }

        /** angles on the x/z plane: 0 = east, 90 = south, 180 = west, 270 = north */
        private Vector circle(double u) {
            double a = A0 + 2 * Math.PI * u;
            double r = 70 - 6 * Math.cos(a);
            double y = centre.getY() + 40 - 4 * Math.cos(a) + 0.8 * Math.sin(10 * a);
            return new Vector(centre.getX() + Math.cos(a) * r, y, centre.getZ() + Math.sin(a) * r);
        }

        /** where the ship's middle is at {@code u} of the lap (any u: it wraps) */
        Vector at(double u) {
            u = u - Math.floor(u);
            double f = u * N;
            int i = Math.min(N - 1, (int) Math.floor(f));
            int j = (i + 1) % N;
            double up = lift[i] + (lift[j] - lift[i]) * (f - i);
            return circle(u).add(new Vector(0, up, 0));
        }

        List<Vector> points() {
            List<Vector> out = new ArrayList<>(N);
            for (int i = 0; i < N; i++) {
                out.add(at(i / (double) N));
            }
            return out;
        }

        void tick(long clock) {
            if (clock % 10 != 0) {
                return;
            }
            double u = (clock % LAP) / (double) LAP;
            Vector p = at(u);
            Vector ahead = at(u + 0.004).subtract(p);
            Location loc = p.toLocation(world);
            if (hull == null || !hull.isValid() || !sail.isValid() || !finL.isValid() || !finR.isValid()) {
                removeParts();
                hull = part(loc, HubModels.SHIP_HULL, 10);
                sail = part(loc, HubModels.SHIP_SAIL, 10);
                finL = part(loc, HubModels.SHIP_FIN, 10);
                finR = part(loc, HubModels.SHIP_FIN_R, 10);
                born = clock;
            }
            for (ItemDisplay d : new ItemDisplay[]{hull, sail, finL, finR}) {
                move(d, loc);
            }
            int t = (int) (clock % 1_000_000L);
            // the bow is the model's +x
            float heading = (float) Math.atan2(-ahead.getZ(), ahead.getX());
            float grow = (float) Math.min(1.0, (clock - born) / 50.0);
            float s = Math.max(0.02f, S * grow);
            float roll = (float) (0.05 * Math.sin(t * 0.05));
            Quaternionf q = new Quaternionf().rotateY(heading).rotateX(roll);
            pose(hull, new Vector3f(), q, s, 10);
            float belly = 1f + 0.03f * (float) Math.sin(t * 0.09);
            sail.setInterpolationDelay(0);
            sail.setInterpolationDuration(10);
            sail.setTransformation(new Transformation(new Vector3f(), q, new Vector3f(s, s, s * belly), HubModels.flip()));
            float flap = (float) Math.toRadians(16 * Math.sin(t * 0.12));
            Vector3f side = new Vector3f(0, -0.12f * s, 0.26f * s);
            pose(finL, new Vector3f(side).rotate(q), new Quaternionf(q).rotateX(-flap), s * 0.8f, 10);
            Vector3f other = new Vector3f(0, -0.12f * s, -0.26f * s);
            pose(finR, other.rotate(q), new Quaternionf(q).rotateY((float) Math.PI).rotateX(-flap), s * 0.8f, 10);
            if (clock % 20 == 0 && grow > 0.6f) {
                // a new puff right behind the stern (the oldest one, shrunk away by now, is used again)
                Vector back = ahead.clone().setY(0);
                if (back.lengthSquared() > 1e-6) {
                    back.normalize().multiply(-1.55 * s);
                }
                Location at = loc.clone().add(back).add(0, -0.1 * s, 0);
                int i = wakeNext++ % WAKE;
                if (wake[i] == null || !wake[i].isValid()) {
                    wake[i] = part(at, HubModels.CLOUD_PUFF, 0);
                } else {
                    move(wake[i], at);
                }
                wakeBorn[i] = clock;
            }
            for (int i = 0; i < WAKE; i++) {
                if (wake[i] == null || !wake[i].isValid()) {
                    continue;
                }
                int age = (int) (clock - wakeBorn[i]);
                float k = age < 40 ? age / 40f : Math.max(0f, Math.min(1f, (WAKE_LIFE - age) / 50f));
                float size = 0.02f + 5.6f * k * (0.7f + 0.3f * Math.min(1f, age / 100f));
                pose(wake[i], new Vector3f(0, 0.004f * age, 0), new Quaternionf().rotateY(i * 1.7f + age * 0.004f), size, 10);
            }
            // the horn now and then, from where it is
            if (grow >= 1f && clock % (20 * 95) == 0) {
                cue(p, HubFx.HORN, 1.0f, 0.94f + ThreadLocalRandom.current().nextFloat() * 0.08f);
            }
        }

        private void removeParts() {
            for (ItemDisplay d : new ItemDisplay[]{hull, sail, finL, finR}) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
            }
            hull = sail = finL = finR = null;
        }

        void stop() {
            removeParts();
            for (int i = 0; i < WAKE; i++) {
                if (wake[i] != null && wake[i].isValid()) {
                    wake[i].remove();
                }
                wake[i] = null;
            }
        }
    }

    // ------------------------------------------------------------------ the dragon

    /**
     * A long eastern dragon, every three to five minutes (2026-11-29 evening, Robb: "it comes through a kind of
     * portal, flies its round, and through a portal away again"): a ring of light opens far out in the south-west
     * sky, the dragon comes out of it head first, dives into the island high over the ship's ring, winds round the
     * middle, dips over the plaza about sixteen blocks above the spawn, climbs steeply inside the ring again and flies
     * into a second ring in the north-west (mirrored: the other way round), which closes behind its tail. It does its
     * round inside the ship's ring and crosses it only far above the ship, so the two never meet ({@link #SHIP_GAP}).
     * Models as before (an open jaw, horns, whiskers, a mane, clawed legs, a fanned tail and the pearl it chases):
     * nineteen displays, each one only while it is out of the rings; each ring is three glyphs of the effect font.
     */
    private final class Dragon implements SkyEvent {
        private static final float S = 5.2f;
        /** a little less than a segment is long: the segments overlap, so the body has no gaps in a bend */
        private static final double SEG = 16.0 / 16.0 * S * 0.82;
        private static final int SEGMENTS = 18;
        private static final double SPEED = 0.62;         // blocks a tick
        /** ticks the first ring opens before the head comes out of it */
        private static final int LEAD = 36;
        /** blocks over which a segment grows out of a ring, and shrinks into the other */
        private static final double EMERGE = 4.0;
        /** the rings' radius: the head is about six blocks across, the rings stand far out in the sky */
        private static final float RADIUS = 10f;
        private static final double PEARL = 7.5;
        private final List<Vector> samples = new ArrayList<>();
        private final List<Double> lengths = new ArrayList<>();
        private final double total;
        private final ItemDisplay[] parts = new ItemDisplay[SEGMENTS];
        private ItemDisplay pearl;
        private final double maxLift;
        private boolean roared;
        private Portal entry;
        private Portal exit;

        Dragon(boolean mirror) {
            double cx = centre.getX(), cy = centre.getY(), cz = centre.getZ();
            double m = mirror ? -1 : 1;
            // x, height, z from the island's middle. Out of the ring in the south-west, over the ship's ring high
            // above it (the ship flies 64 to 76 blocks out, 36 to 44 up), the round inside about 35 blocks out, the
            // dip over the plaza, the steep climb inside the ring, over the ship's ring high again, into the ring
            // in the north-west.
            double[][] way = {
                    {-96, 88, 72}, {-60, 86, 46}, {-30, 68, 22}, {0, 44, 32}, {26, 26, 18}, {32, 16, -4},
                    {14, 22, -30}, {-16, 36, -32}, {-30, 70, -12}, {-58, 84, -36}, {-108, 92, -62}};
            List<Vector> pts = new ArrayList<>();
            for (double[] p : way) {
                pts.add(new Vector(cx + p[0], cy + p[1], cz + p[2] * m));
            }
            int n = pts.size() - 1;
            List<Vector> path = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < 40; k++) {
                    path.add(catmull(pts, i, k / 40.0));
                }
            }
            path.add(pts.get(n).clone());
            // it never flies through the island: where a tree, a roof or the arch reaches up into its way, the
            // way climbs over it (the body sways about three blocks to the sides, the legs hang below)
            double[] up = liftsFor("dragon-portal-" + mirror, path, 8.0, 6.5, 18);
            double most = 0;
            int at = 0;
            for (int i = 0; i < up.length; i++) {
                Vector v = path.get(i);
                v.setY(v.getY() + up[i]);
                if (up[i] > most) {
                    most = up[i];
                    at = i;
                }
            }
            maxLift = most;
            if (most > 0) {
                Vector v = path.get(at);
                lastClimb = String.format(Locale.ROOT, "most at %.0f %.0f %.0f", v.getX(), v.getY(), v.getZ());
            } else {
                lastClimb = "nowhere";
            }
            double len = 0;
            Vector last = null;
            for (Vector v : path) {
                if (last != null) {
                    len += v.distance(last);
                }
                samples.add(v);
                lengths.add(len);
                last = v;
            }
            total = len;
        }

        /** the height of its way where it comes closest to {@code at} (for the check) */
        double overSpawn(Location at) {
            if (at == null || samples.isEmpty()) {
                return Double.NaN;
            }
            Vector best = samples.get(0);
            double bd = Double.MAX_VALUE;
            for (Vector v : samples) {
                double d = Math.pow(v.getX() - at.getX(), 2) + Math.pow(v.getZ() - at.getZ(), 2);
                if (d < bd) {
                    bd = d;
                    best = v;
                }
            }
            return best.getY();
        }

        /** how close its way comes to the ship's way, anywhere on the lap (blocks, middle to middle) */
        double gapTo(ShipLoop ship) {
            List<Vector> lap = ship.points();
            double best = Double.MAX_VALUE;
            for (int i = 0; i < samples.size(); i += 2) {
                Vector d = samples.get(i);
                for (Vector v : lap) {
                    double dd = d.distanceSquared(v);
                    if (dd < best) {
                        best = dd;
                    }
                }
            }
            return Math.sqrt(best);
        }

        private Vector catmull(List<Vector> pts, int i, double u) {
            Vector p0 = pts.get(Math.max(0, i - 1));
            Vector p1 = pts.get(i);
            Vector p2 = pts.get(i + 1);
            Vector p3 = pts.get(Math.min(pts.size() - 1, i + 2));
            double u2 = u * u, u3 = u2 * u;
            return new Vector(cr(p0.getX(), p1.getX(), p2.getX(), p3.getX(), u, u2, u3),
                    cr(p0.getY(), p1.getY(), p2.getY(), p3.getY(), u, u2, u3),
                    cr(p0.getZ(), p1.getZ(), p2.getZ(), p3.getZ(), u, u2, u3));
        }

        private double cr(double a, double b, double c, double d, double u, double u2, double u3) {
            return 0.5 * ((2 * b) + (-a + c) * u + (2 * a - 5 * b + 4 * c - d) * u2 + (-a + 3 * b - 3 * c + d) * u3);
        }

        /** the point {@code dist} blocks along the way (before the start or past the end: on the line it ends with) */
        private Vector along(double dist) {
            if (dist <= 0) {
                Vector a = samples.get(0), b = samples.get(1);
                Vector dir = a.clone().subtract(b).normalize();
                return a.clone().add(dir.multiply(-dist));
            }
            if (dist >= total) {
                int n = samples.size();
                Vector a = samples.get(n - 1), b = samples.get(n - 2);
                Vector dir = a.clone().subtract(b).normalize();
                return a.clone().add(dir.multiply(dist - total));
            }
            int lo = 0, hi = lengths.size() - 1;
            while (hi - lo > 1) {
                int mid = (lo + hi) / 2;
                if (lengths.get(mid) <= dist) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            double span = lengths.get(hi) - lengths.get(lo);
            double f = span <= 0 ? 0 : (dist - lengths.get(lo)) / span;
            return samples.get(lo).clone().multiply(1 - f).add(samples.get(hi).clone().multiply(f));
        }

        /** the body's middle at {@code dist}: the way plus a sway, calm where it goes in and out of the rings */
        private Vector body(double dist, int t) {
            Vector p = along(dist);
            Vector q = along(dist + 0.5);
            Vector dir = q.subtract(p);
            Vector side = new Vector(-dir.getZ(), 0, dir.getX());
            if (side.lengthSquared() > 1e-6) {
                side.normalize();
            }
            double calm = Math.max(0.0, Math.min(1.0, Math.min(dist, total - dist) / 20.0));
            double phase = dist / 34.0 * Math.PI * 2 - t * 0.07;
            return p.add(side.multiply(3.4 * calm * Math.sin(phase))).add(new Vector(0, 1.8 * calm * Math.sin(phase * 0.5 + 1.3), 0));
        }

        /** how much of something {@code dist} blocks along the way is out of the rings (0 inside one, 1 out) */
        private float out(double dist) {
            return (float) (Math.max(0.0, Math.min(1.0, dist / EMERGE)) * Math.max(0.0, Math.min(1.0, (total - dist) / EMERGE)));
        }

        @Override
        public boolean tick(int t) {
            if (entry == null) {
                entry = new Portal(samples.get(0), samples.get(1).clone().subtract(samples.get(0)), RADIUS);
                entry.open(t);
            }
            double head = (t - LEAD) * SPEED;
            double tail = head - (SEGMENTS - 1) * SEG;
            if (exit == null && head + PEARL > total - SPEED * 40) {
                // its face turned back to the island, where everybody watches it from
                int n = samples.size();
                exit = new Portal(samples.get(n - 1), samples.get(n - 2).clone().subtract(samples.get(n - 1)), RADIUS);
                exit.open(t);
            }
            if (tail > EMERGE + 2) {
                entry.close(t);
                entry.shut(t);
            }
            boolean gone = tail > total + EMERGE;
            if (gone && exit != null) {
                exit.close(t);
            }
            entry.tick(t);
            if (exit != null) {
                exit.tick(t);
            }
            if (gone) {
                stopParts();
                return !(entry.shut(t) && (exit == null || exit.shut(t)));
            }
            Vector prev = null;
            for (int i = 0; i < SEGMENTS; i++) {
                double dist = head - i * SEG;
                Vector p = body(dist, t);
                Vector look = i == 0 ? body(dist + 1.0, t).subtract(p) : prev.clone().subtract(p);
                prev = p;
                float vis = out(dist);
                if (vis <= 0f) {
                    if (parts[i] != null && dist > total) {
                        parts[i].remove();
                        parts[i] = null;
                    }
                    continue;
                }
                Location loc = p.toLocation(world);
                if (parts[i] == null) {
                    int code = i == 0 ? HubModels.DRAGON_HEAD : i == SEGMENTS - 1 ? HubModels.DRAGON_TAIL
                            : (i == 3 || i == 12) ? HubModels.DRAGON_LEGS : HubModels.DRAGON_BODY;
                    parts[i] = part(loc, code, 2);
                }
                move(parts[i], loc);
                if (look.lengthSquared() < 1e-6) {
                    continue;
                }
                look.normalize();
                float yaw = (float) Math.atan2(look.getX(), look.getZ());
                float pitch = (float) -Math.asin(Math.max(-1, Math.min(1, look.getY())));
                Quaternionf q = new Quaternionf().rotateY(yaw).rotateX(pitch);
                // thinner towards the tail
                float taper = i < 9 ? 1f : 1f - (i - 9) * 0.05f;
                pose(parts[i], new Vector3f(), q, Math.max(0.02f, S * vis * (i == 0 ? 1.25f : taper)), 2);
            }
            // the pearl it chases, a few blocks ahead of its nose, bobbing and turning
            double pd = head + PEARL;
            float pv = out(pd);
            if (pv > 0f) {
                Location pearlAt = along(pd).add(new Vector(0, 0.8 * Math.sin(t * 0.09) * pv, 0)).toLocation(world);
                if (pearl == null) {
                    pearl = part(pearlAt, HubModels.DRAGON_PEARL, 2);
                }
                move(pearl, pearlAt);
                pose(pearl, new Vector3f(), new Quaternionf().rotateY(t * 0.11f).rotateX(0.35f), Math.max(0.02f, S * 0.85f * pv), 2);
            } else if (pearl != null && pd > total) {
                pearl.remove();
                pearl = null;
            }
            Vector hp = body(Math.max(0, Math.min(total, head)), t);
            if (!roared && head > total * 0.5) {
                roared = true;
                cue(hp, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.9f, 0.6f);
                cue(hp, HubFx.CHIME, 0.7f, 0.7f);
            }
            if (t % 40 == 0 && head > 0 && tail < total) {
                cue(hp, Sound.ENTITY_ENDER_DRAGON_FLAP, 0.5f, 0.6f);
            }
            if (t % 6 == 0 && out(head - 5 * SEG) > 0.5f) {
                // a little gold falls from it where somebody is near enough to see it
                Location at = body(head - 5 * SEG, t).toLocation(world);
                for (Player pl : world.getPlayers()) {
                    if (pl.getLocation().distanceSquared(at) < 60 * 60) {
                        Vfx.motes(at, HubFx.GOLD, 2, 1.2, new Vector(0, -3.5, 0), 40);
                        break;
                    }
                }
            }
            return true;
        }

        private void stopParts() {
            for (int i = 0; i < SEGMENTS; i++) {
                if (parts[i] != null && parts[i].isValid()) {
                    parts[i].remove();
                }
                parts[i] = null;
            }
            if (pearl != null && pearl.isValid()) {
                pearl.remove();
            }
            pearl = null;
        }

        @Override
        public void stop() {
            stopParts();
            if (entry != null) {
                entry.remove();
            }
            if (exit != null) {
                exit.remove();
            }
        }
    }

    // ------------------------------------------------------------------ the dragon's rings

    /**
     * A round door of light standing across the dragon's way: a violet glow, a bright rim and a turning ring of runes,
     * three glyphs of the network's effect font (no particles). It opens in a second, chimes deep when it does, and
     * closes in one. Two shades of each colour take turns, so a client that drew it before its pack had loaded
     * measures it again (see HubGate).
     */
    private final class Portal {
        private static final int OPEN = 20;
        private static final int CLOSE = 20;
        private final Location at;
        private final Quaternionf face;
        private final float full;
        private TextDisplay glow;
        private TextDisplay rim;
        private TextDisplay runes;
        private int opened = -1;
        private int closing = -1;
        private float spin;

        Portal(Vector where, Vector through, float radius) {
            this.at = where.toLocation(world);
            Vector3f n = new Vector3f((float) through.getX(), (float) through.getY(), (float) through.getZ());
            if (n.lengthSquared() < 1e-6f) {
                n.set(1, 0, 0);
            }
            n.normalize();
            Vector3f up = Math.abs(n.y) > 0.95f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
            Vector3f across = new Vector3f(up).cross(n).normalize();
            this.face = HubVfx.basis(across, n);
            this.full = radius * 2f / HubVfx.GLYPH;
        }

        void open(int t) {
            if (opened >= 0) {
                return;
            }
            opened = t;
            hold(at);
            glow = glyph(HubVfx.ORB, 0x6A2FB8, (byte) 200);
            rim = glyph(HubVfx.RING, 0xFFC6F2, (byte) 230);
            runes = glyph(HubVfx.RUNE, 0xF5E3A3, (byte) 220);
            Vfx.burst(at, HubFx.AETHER_PINK, full * HubVfx.GLYPH * 0.8, 14);
            cue(at.toVector(), Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 0.55f);
            cue(at.toVector(), HubFx.CHIME, 0.8f, 0.6f);
        }

        void close(int t) {
            if (closing >= 0 || opened < 0) {
                return;
            }
            closing = t;
            float k = 0.02f;
            set(glow, 0f, k, CLOSE);
            set(rim, 0f, k, CLOSE);
            set(runes, spin + 1.2f, k, CLOSE);
            cue(at.toVector(), Sound.BLOCK_BEACON_DEACTIVATE, 0.9f, 0.6f);
        }

        boolean shut(int t) {
            if (closing >= 0 && t >= closing + CLOSE + 2) {
                remove();
                return true;
            }
            return opened < 0;
        }

        void tick(int t) {
            if (opened < 0 || closing >= 0) {
                return;
            }
            int age = t - opened;
            if (age == 2) {
                set(glow, 0f, full * 0.92f, OPEN);
                set(rim, 0f, full, OPEN);
                set(runes, spin, full * 1.22f, OPEN);
            } else if (age > OPEN && age % 10 == 0) {
                // the runes turn; the shades take turns (a client that measured the glyphs without its pack
                // measures them again)
                spin += 0.35f;
                boolean twin = (age / 10) % 2 == 0;
                recolor(glow, HubVfx.ORB, twin ? 0x6A2FB8 : 0x6A2FB9);
                recolor(rim, HubVfx.RING, twin ? 0xFFC6F2 : 0xFFC6F3);
                recolor(runes, HubVfx.RUNE, twin ? 0xF5E3A3 : 0xF5E3A4);
                set(runes, spin, full * 1.22f, 10);
                if (age % 20 == 0) {
                    Vfx.motes(at, HubFx.AETHER, 2, full * HubVfx.GLYPH * 0.35, new Vector(0, 0, 0), 20);
                }
            }
        }

        private TextDisplay glyph(char ch, int rgb, byte opacity) {
            return world.spawn(at, TextDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.text(Component.text(String.valueOf(ch)).font(HubVfx.FONT).color(TextColor.color(rgb)));
                d.setBillboard(Display.Billboard.FIXED);
                d.setShadowed(false);
                d.setSeeThrough(false);
                d.setDefaultBackground(false);
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setBrightness(new Display.Brightness(15, 15));
                d.setViewRange(6.0f);
                d.setTextOpacity(opacity);
                d.setTransformation(HubVfx.plane(face, new Vector3f(), 0.02f, 0.02f));
            });
        }

        private void set(TextDisplay d, float turn, float scale, int ticks) {
            if (d == null || !d.isValid()) {
                return;
            }
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(ticks);
            d.setTransformation(HubVfx.plane(new Quaternionf(face).rotateZ(turn), new Vector3f(), scale, scale));
        }

        private void recolor(TextDisplay d, char ch, int rgb) {
            if (d != null && d.isValid()) {
                d.text(Component.text(String.valueOf(ch)).font(HubVfx.FONT).color(TextColor.color(rgb)));
            }
        }

        void remove() {
            for (TextDisplay d : new TextDisplay[]{glow, rim, runes}) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
            }
            glow = rim = runes = null;
        }
    }

    // ------------------------------------------------------------------ the lanterns

    /** Paper lanterns rise from all over the island and drift off with the wind. */
    private final class Lanterns implements SkyEvent {
        private static final int COUNT = 90;
        private static final int RELEASE = 20 * 24;
        private static final int RISE = 20 * 46;
        private final List<ItemDisplay> flying = new ArrayList<>();
        private final List<int[]> born = new ArrayList<>();
        private final List<double[]> drift = new ArrayList<>();
        private int released;

        @Override
        public boolean tick(int t) {
            if (t == 2) {
                cue(centre, HubFx.CHIME, 0.9f, 0.8f);
            }
            ThreadLocalRandom r = ThreadLocalRandom.current();
            if (t <= RELEASE && released < COUNT && t % Math.max(2, (RELEASE / COUNT) / 2 * 2) == 0) {
                for (int tries = 0; tries < 6; tries++) {
                    double x = plugin.safeZone().minX() + 12 + r.nextDouble() * (plugin.safeZone().maxX() - plugin.safeZone().minX() - 24);
                    double z = plugin.safeZone().minZ() + 12 + r.nextDouble() * (plugin.safeZone().maxZ() - plugin.safeZone().minZ() - 24);
                    int y = world.getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z));
                    if (y < 55 || y > 78) {
                        continue;
                    }
                    Location at = new Location(world, x, y + 1.4, z);
                    ItemDisplay d = part(at, HubModels.PAPER_LANTERN, 40);
                    float s = 1.3f + r.nextFloat() * 1.0f;
                    pose(d, new Vector3f(), new Quaternionf().rotateY(r.nextFloat() * 6.28f), s, 12);
                    flying.add(d);
                    born.add(new int[]{t});
                    drift.add(new double[]{0.20 + r.nextDouble() * 0.2, 0.75 + r.nextDouble() * 0.45, r.nextDouble() * 0.3 - 0.15, s});
                    released++;
                    if (released % 6 == 1) {
                        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.AMBIENT, 0.7f, 0.7f + r.nextFloat() * 0.6f);
                    }
                    break;
                }
            }
            if (t % 40 == 0) {
                for (int i = 0; i < flying.size(); i++) {
                    ItemDisplay d = flying.get(i);
                    if (d == null || !d.isValid()) {
                        continue;
                    }
                    int lived = t - born.get(i)[0];
                    double[] v = drift.get(i);
                    if (lived > RISE) {
                        d.remove();
                        continue;
                    }
                    Location at = d.getLocation().add(v[0] * 2, v[1] * 2, v[2] * 2);
                    move(d, at);
                    float sway = (float) Math.toRadians(8 * Math.sin(lived * 0.05 + i));
                    float s = (float) v[3] * (lived > RISE - 80 ? 0.05f : 1f);
                    pose(d, new Vector3f(), new Quaternionf().rotateY(lived * 0.01f + i).rotateZ(sway), s, 40);
                }
            }
            return t < RELEASE + RISE + 20;
        }

        @Override
        public void stop() {
            for (ItemDisplay d : flying) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
            }
        }
    }

    // ------------------------------------------------------------------ shooting stars

    /** A shower of shooting stars high over the island. */
    private final class Stars implements SkyEvent {
        private static final int LIFE = 20 * 26;
        private int next = 4;

        @Override
        public boolean tick(int t) {
            if (t < next) {
                return t < LIFE;
            }
            ThreadLocalRandom r = ThreadLocalRandom.current();
            next = t + 8 + r.nextInt(22);
            double az = r.nextDouble(Math.PI * 2);
            double el = Math.toRadians(24 + r.nextDouble() * 30);
            double dist = 96;
            Vector from = centre.clone().add(new Vector(Math.cos(az) * Math.cos(el) * dist, Math.sin(el) * dist + 6,
                    Math.sin(az) * Math.cos(el) * dist));
            double turn = az + Math.PI / 2 * (r.nextBoolean() ? 1 : -1) + r.nextDouble(-0.5, 0.5);
            double length = 38 + r.nextDouble() * 34;
            Vector to = from.clone().add(new Vector(Math.cos(turn) * length, -length * (0.28 + r.nextDouble() * 0.3), Math.sin(turn) * length));
            Color c = r.nextInt(4) == 0 ? HubFx.AETHER_PINK : (r.nextBoolean() ? HubFx.PALE : HubFx.GOLD);
            Location a = from.toLocation(world);
            Location b = to.toLocation(world);
            hold(a);
            hold(b);
            Vfx.streak(a, b, c, 0.9 + r.nextDouble() * 0.7, 14 + r.nextInt(8));
            cue(from, HubFx.CHIME, 0.25f, 1.3f + r.nextFloat() * 0.6f);
            return t < LIFE;
        }

        @Override
        public void stop() {
        }
    }
}
