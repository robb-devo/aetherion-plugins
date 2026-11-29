package de.aetherion.pit.hub;

import de.aetherion.core.api.Vfx;
import de.aetherion.pit.AetherionPit;
import de.aetherion.pit.hub.fx.HubFx;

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
 * Things that happen in the hub's sky (round 5, 2026-11-28): a sky ship sails past the sunset, a dragon winds
 * around the island and dips low over the plaza, paper lanterns rise, shooting stars fall. One at a time, a few
 * minutes apart, and the first one soon after somebody arrives in an empty hub, so that even a short visit sees
 * something. They never touch the paths and print nothing: a sound from their direction is the only cue.
 *
 * <p>Everything is a display entity, never saved; chunks along the way are held with plugin tickets while an event
 * runs. {@code /pit event <ship|dragon|lanterns|stars|stop>} starts one by hand.
 *
 * <pre>
 * events:
 *   enabled: true
 *   gap-seconds: 150
 *   centre: [-3.0, 66.0, -5.0]        # the middle of the island
 * </pre>
 */
public final class HubEvents implements Listener {

    public static final String TAG = "ae_hub_event";

    private interface SkyEvent {
        /** called every 2 ticks; false when it is over */
        boolean tick(int t);

        void stop();
    }

    private final AetherionPit plugin;
    private final boolean enabled;
    private final int gapTicks;
    private World world;
    private Vector centre;
    private SkyEvent current;
    private int age;
    private long now;
    private long nextAt;
    private int index;
    private final Set<Long> tickets = new HashSet<>();
    private static final String[] ORDER = {"ship", "stars", "dragon", "lanterns"};

    public HubEvents(AetherionPit plugin) {
        this.plugin = plugin;
        this.enabled = plugin.getConfig().getBoolean("events.enabled", false);
        this.gapTicks = Math.max(30, plugin.getConfig().getInt("events.gap-seconds", 150)) * 20;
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
        nextAt = 20L * 25;
        index = ThreadLocalRandom.current().nextInt(ORDER.length);
    }

    private void tick() {
        now += 2;
        if (current != null) {
            age += 2;
            boolean more;
            try {
                more = current.tick(age);
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Sky event failed: " + ex);
                more = false;
            }
            if (!more || world.getPlayers().isEmpty()) {
                end();
            }
            return;
        }
        if (enabled && now >= nextAt && !world.getPlayers().isEmpty()) {
            start(ORDER[index % ORDER.length]);
            index++;
        }
    }

    /** Somebody arrives and nothing is in the sky: do not let them wait long for the first one. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (enabled && current == null && nextAt - now > 20L * 22) {
            nextAt = now + 20L * 18;
        }
        if (enabled) {
            warmLifts();
        }
    }

    public boolean start(String id) {
        end();
        SkyEvent e = switch (id.toLowerCase(Locale.ROOT)) {
            case "ship" -> new SkyShip(ThreadLocalRandom.current().nextBoolean());
            case "dragon" -> new Dragon(ThreadLocalRandom.current().nextBoolean());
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

    public void end() {
        if (current != null) {
            try {
                current.stop();
            } catch (RuntimeException ignored) {
                // the parts are removed by tag below anyway
            }
            current = null;
            nextAt = now + gapTicks;
        }
        for (long key : tickets) {
            world.removePluginChunkTicket((int) (key >> 32), (int) key, plugin);
        }
        tickets.clear();
    }

    public void shutdown() {
        end();
        if (world != null) {
            for (Entity e : world.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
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
     * Works the four ways out ahead of time, one a tick, a while after somebody arrived (the island around the
     * spawn is loaded then), so no event has to read the island when it starts.
     */
    private void warmLifts() {
        if (warming || lifts.size() >= 4 || world == null || world.getPlayers().isEmpty()) {
            return;
        }
        warming = true;
        Runnable[] steps = {
                () -> new SkyShip(false), () -> new SkyShip(true), () -> new Dragon(false), () -> new Dragon(true)};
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

    /** {@code /pit event check}: how far each way of the ship and the dragon climbs over the island right now */
    public String clearanceReport() {
        if (world == null) {
            return "no hub world";
        }
        lifts.clear();
        long t0 = System.nanoTime();
        SkyShip s0 = new SkyShip(false), s1 = new SkyShip(true);
        Dragon d0 = new Dragon(false);
        String where0 = lastClimb;
        Dragon d1 = new Dragon(true);
        String where1 = lastClimb;
        double ms = (System.nanoTime() - t0) / 1e6;
        Location spawn = plugin.safeZone().spawn();
        return String.format(Locale.ROOT, "ship lifts %.1f / %.1f; dragon lifts %.1f (%s, over the spawn at y %.0f) / "
                        + "%.1f (%s, over the spawn at y %.0f) blocks (%.1f ms for all four, then kept)",
                s0.maxLift, s1.maxLift, d0.maxLift, where0, d0.overSpawn(spawn), d1.maxLift, where1, d1.overSpawn(spawn), ms);
    }

    // ------------------------------------------------------------------ helpers

    /** keep the chunk under a far display loaded while the event runs */
    private void hold(Location at) {
        int cx = at.getBlockX() >> 4, cz = at.getBlockZ() >> 4;
        long key = ((long) cx << 32) | (cz & 0xFFFFFFFFL);
        if (tickets.add(key)) {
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
     * An elven ship sails an arc around the west of the island, right through the sunset the spawn looks into.
     * Since 2026-11-29 bigger, a little closer and higher (Robb: "more wow"): from the spawn it now sails at about
     * 23 to 29 degrees above the horizon, clear of the cherry trees (lower it hid behind them). New models the
     * same day (a curved dark hull with a cabin, a figurehead, lit windows and crystals under the keel, three
     * sails and a jib, feathered wings) and a wake of little clouds behind the stern: four ship displays and at
     * most ten cloud puffs, updated twice a second with interpolation (measured on the test copy: no change in
     * the tick time).
     */
    private final class SkyShip implements SkyEvent {
        private static final float S = 13.0f;
        private static final double RADIUS = 68;
        private static final int LIFE = 20 * 84;
        /** samples along the way for the lift over the island (one every two fifths of a second) */
        private static final int LIFT_N = 200;
        private final double[] lift = new double[LIFT_N + 1];
        private final double maxLift;
        /** cloud puffs in the wake: one a second, each lives ten seconds, then it is used again */
        private static final int WAKE = 10;
        private static final int WAKE_LIFE = 20 * 10;
        private final double a0;
        private final double a1;
        private ItemDisplay hull;
        private ItemDisplay sail;
        private ItemDisplay finL;
        private ItemDisplay finR;
        private final ItemDisplay[] wake = new ItemDisplay[WAKE];
        private final int[] wakeBorn = new int[WAKE];
        private int wakeNext;
        private boolean hornA;
        private boolean hornB;

        SkyShip(boolean southward) {
            // angles on the x/z plane: 0 = east, 90 = south, 180 = west, 270 = north
            a0 = Math.toRadians(southward ? 262 : 98);
            a1 = Math.toRadians(southward ? 98 : 262);
            // nothing of the island may reach into it: hull, wings and the crystals under the keel (about twenty
            // blocks around its middle, thirteen below it)
            List<Vector> way = new ArrayList<>();
            for (int i = 0; i <= LIFT_N; i++) {
                way.add(circle(i / (double) LIFT_N));
            }
            double[] up = liftsFor("ship-" + southward, way, 20.0, 13.0, 10);
            double most = 0;
            for (int i = 0; i <= LIFT_N; i++) {
                lift[i] = up[i];
                most = Math.max(most, up[i]);
            }
            maxLift = most;
        }

        private Vector circle(double u) {
            double a = a0 + (a1 - a0) * u;
            double r = RADIUS + 8 * Math.sin(Math.PI * u);
            return new Vector(centre.getX() + Math.cos(a) * r, centre.getY() + 40 + 6 * Math.sin(Math.PI * u) + 0.8 * Math.sin(u * 40),
                    centre.getZ() + Math.sin(a) * r);
        }

        private Vector at(double u) {
            double f = Math.max(0.0, Math.min(1.0, u)) * LIFT_N;
            int i = Math.min(LIFT_N - 1, (int) f);
            double up = lift[i] + (lift[i + 1] - lift[i]) * (f - i);
            return circle(u).add(new Vector(0, up, 0));
        }

        @Override
        public boolean tick(int t) {
            if (t % 10 != 0) {
                return true;
            }
            double u = t / (double) LIFE;
            if (u >= 1.0) {
                return false;
            }
            Vector p = at(u);
            Vector ahead = at(Math.min(1.0, u + 0.01)).subtract(p);
            Location loc = p.toLocation(world);
            if (hull == null) {
                hull = part(loc, HubModels.SHIP_HULL, 10);
                sail = part(loc, HubModels.SHIP_SAIL, 10);
                finL = part(loc, HubModels.SHIP_FIN, 10);
                finR = part(loc, HubModels.SHIP_FIN_R, 10);
            }
            for (ItemDisplay d : new ItemDisplay[]{hull, sail, finL, finR}) {
                move(d, loc);
            }
            // the bow is the model's +x
            float heading = (float) Math.atan2(-ahead.getZ(), ahead.getX());
            float grow = (float) Math.min(1.0, Math.min(t / 50.0, (LIFE - t) / 50.0));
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
            if (t % 20 == 0 && grow > 0.6f && u < 0.96) {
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
                wakeBorn[i] = t;
            }
            for (int i = 0; i < WAKE; i++) {
                if (wake[i] == null || !wake[i].isValid()) {
                    continue;
                }
                int age = t - wakeBorn[i];
                float k = age < 40 ? age / 40f : Math.max(0f, Math.min(1f, (WAKE_LIFE - age) / 50f));
                float size = 0.02f + 5.6f * k * (0.7f + 0.3f * Math.min(1f, age / 100f));
                pose(wake[i], new Vector3f(0, 0.004f * age, 0), new Quaternionf().rotateY(i * 1.7f + age * 0.004f), size, 10);
            }
            if (!hornA && u > 0.12) {
                hornA = true;
                cue(p, HubFx.HORN, 1.0f, 1.0f);
            }
            if (!hornB && u > 0.55) {
                hornB = true;
                cue(p, HubFx.HORN, 0.8f, 0.94f);
            }
            return true;
        }

        @Override
        public void stop() {
            for (ItemDisplay d : new ItemDisplay[]{hull, sail, finL, finR}) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
            }
            for (ItemDisplay d : wake) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
            }
        }
    }

    // ------------------------------------------------------------------ the dragon

    /**
     * A long eastern dragon winds once around the island, dips low over the plaza and climbs away into the sun.
     * Since 2026-11-29 a little bigger and right over the spawn (about sixteen blocks up), with new models the same
     * day (a round body with a flame fin, an open jaw, horns, whiskers, a mane, clawed legs, a fanned tail) and the
     * pearl it chases a few blocks ahead of its nose: nineteen displays.
     */
    private final class Dragon implements SkyEvent {
        private static final float S = 5.2f;
        /** a little less than a segment is long: the segments overlap, so the body has no gaps in a bend */
        private static final double SEG = 16.0 / 16.0 * S * 0.82;
        private static final int SEGMENTS = 18;
        private static final double SPEED = 0.62;         // blocks a tick
        private final List<Vector> samples = new ArrayList<>();
        private final List<Double> lengths = new ArrayList<>();
        private final double total;
        private final ItemDisplay[] parts = new ItemDisplay[SEGMENTS];
        private ItemDisplay pearl;
        private final double maxLift;
        private boolean roared;

        Dragon(boolean mirror) {
            double cx = centre.getX(), cy = centre.getY(), cz = centre.getZ();
            double m = mirror ? -1 : 1;
            double[][] way = {
                    {70, 78, -125}, {15, 52, -92}, {-52, 38, -62}, {-84, 32, 0}, {-60, 28, 56}, {0, 26, 72},
                    {46, 24, 34}, {28, 15, 5}, {-18, 34, -22}, {-66, 62, -12}, {-128, 96, 0}};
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
            // it never flies through the island: where a tree, a roof or the arch reaches up into its way, the
            // way climbs over it (the body sways about three blocks to the sides, the legs hang below)
            double[] up = liftsFor("dragon-" + mirror, path, 8.0, 6.5, 18);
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

        /** the point {@code dist} blocks along the way (before the start: on the line the way begins with) */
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

        private Vector body(double dist, int t) {
            Vector p = along(dist);
            Vector q = along(dist + 0.5);
            Vector dir = q.subtract(p);
            Vector side = new Vector(-dir.getZ(), 0, dir.getX());
            if (side.lengthSquared() > 1e-6) {
                side.normalize();
            }
            double phase = dist / 34.0 * Math.PI * 2 - t * 0.07;
            return p.add(side.multiply(3.4 * Math.sin(phase))).add(new Vector(0, 1.8 * Math.sin(phase * 0.5 + 1.3), 0));
        }

        @Override
        public boolean tick(int t) {
            if (t % 2 != 0) {
                return true;
            }
            double head = t * SPEED;
            if (head - SEGMENTS * SEG > total + 6) {
                return false;
            }
            float grow = (float) Math.min(1.0, t / 40.0);
            float shrink = (float) Math.max(0.0, Math.min(1.0, (total + 6 - (head - SEGMENTS * SEG)) / 30.0));
            float s = Math.max(0.02f, S * Math.min(grow, shrink));
            Vector prev = null;
            for (int i = 0; i < SEGMENTS; i++) {
                Vector p = body(head - i * SEG, t);
                Vector look = i == 0 ? body(head + 1.0, t).subtract(p) : prev.clone().subtract(p);
                prev = p;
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
                pose(parts[i], new Vector3f(), q, s * (i == 0 ? 1.25f : taper), 2);
            }
            // the pearl it chases, a few blocks ahead of its nose, bobbing and turning
            Location pearlAt = along(head + 7.5).add(new Vector(0, 0.8 * Math.sin(t * 0.09), 0)).toLocation(world);
            if (pearl == null) {
                pearl = part(pearlAt, HubModels.DRAGON_PEARL, 2);
            }
            move(pearl, pearlAt);
            pose(pearl, new Vector3f(), new Quaternionf().rotateY(t * 0.11f).rotateX(0.35f), s * 0.85f, 2);
            Vector hp = body(head, t);
            if (!roared && head > total * 0.6) {
                roared = true;
                cue(hp, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.9f, 0.6f);
                cue(hp, HubFx.CHIME, 0.7f, 0.7f);
            }
            if (t % 40 == 0) {
                cue(hp, Sound.ENTITY_ENDER_DRAGON_FLAP, 0.5f, 0.6f);
            }
            if (t % 6 == 0) {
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

        @Override
        public void stop() {
            for (ItemDisplay d : parts) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
            }
            if (pearl != null && pearl.isValid()) {
                pearl.remove();
            }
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
