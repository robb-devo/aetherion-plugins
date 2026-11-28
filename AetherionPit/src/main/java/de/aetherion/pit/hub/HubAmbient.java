package de.aetherion.pit.hub;

import de.aetherion.core.api.Vfx;
import de.aetherion.pit.AetherionPit;
import de.aetherion.pit.hub.fx.HubFx;
import de.aetherion.pit.hub.fx.HubVfx;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Small life on the hub (round 5, 2026-11-28), all drawn with the network's display effects: butterflies over the
 * flower beds, fireflies over the meadows, warm motes around the lamps, a newcomer's thread of light from the spawn
 * to the moon gate.
 *
 * <pre>
 * butterflies:
 * - {x: -30.5, y: 65.6, z: 30.5, r: 4.0, n: 4}
 * fireflies:
 * - {x: 2.5, y: 65.2, z: -46.5, r: 9.0, n: 5}     # a meadow: n little lights at a time within r
 * runes:
 * - {x: -26.5, y: 65.04, z: -38.5, r: 3.4}
 * guide-path: [[x, y, z], ...]          # from the spawn to the moon gate
 * </pre>
 */
public final class HubAmbient {

    public static final String TAG = "ae_hub_ambient";
    private static final Color[] WINGS = {Color.fromRGB(0xC9A0FF), Color.fromRGB(0xFFC46B), Color.fromRGB(0xF8BBD0),
            Color.fromRGB(0x9BE4F5), Color.fromRGB(0xFFF1A0)};

    private final AetherionPit plugin;
    private final List<Flock> flocks = new ArrayList<>();
    private final List<Location> lamps = new ArrayList<>();
    private final List<Vector> guide = new ArrayList<>();
    /** rune circles on the ground: x, y, z, radius */
    private final List<double[]> runes = new ArrayList<>();
    /** meadows with fireflies: x, y, z, radius, how many at a time */
    private final List<double[]> meadows = new ArrayList<>();
    private static final Color[] GLOW = {Color.fromRGB(0xE8FF8A), Color.fromRGB(0xFFE9A0), Color.fromRGB(0xC8FFB0)};
    private World world;
    private int step;

    private static final class Flock {
        Location at;
        double radius;
        int count;
        final List<TextDisplay> wings = new ArrayList<>();
        final List<double[]> phase = new ArrayList<>();
    }

    public HubAmbient(AetherionPit plugin) {
        this.plugin = plugin;
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
        world = Bukkit.getWorld(plugin.getConfig().getString("safe-zone.world", "world"));
        if (world == null) {
            return;
        }
        for (Map<?, ?> m : plugin.getConfig().getMapList("butterflies")) {
            Flock f = new Flock();
            f.at = new Location(world, HubDecor.num(m, "x", 0), HubDecor.num(m, "y", 65.6), HubDecor.num(m, "z", 0));
            f.radius = HubDecor.num(m, "r", 3.5);
            f.count = (int) HubDecor.num(m, "n", 3);
            flocks.add(f);
        }
        for (Map<?, ?> m : plugin.getConfig().getMapList("decor")) {
            if ("lamp".equals(String.valueOf(m.get("type")))) {
                lamps.add(new Location(world, HubDecor.num(m, "x", 0), HubDecor.num(m, "y", 65) + 2.6, HubDecor.num(m, "z", 0)));
            }
        }
        for (Map<?, ?> m : plugin.getConfig().getMapList("runes")) {
            runes.add(new double[]{HubDecor.num(m, "x", 0), HubDecor.num(m, "y", 65.05), HubDecor.num(m, "z", 0),
                    HubDecor.num(m, "r", 3.0)});
        }
        for (Map<?, ?> m : plugin.getConfig().getMapList("fireflies")) {
            meadows.add(new double[]{HubDecor.num(m, "x", 0), HubDecor.num(m, "y", 65.2), HubDecor.num(m, "z", 0),
                    HubDecor.num(m, "r", 6.0), HubDecor.num(m, "n", 4)});
        }
        List<?> path = plugin.getConfig().getList("guide-path");
        if (path != null) {
            for (Object o : path) {
                if (o instanceof List<?> p && p.size() >= 3) {
                    guide.add(new Vector(((Number) p.get(0)).doubleValue(), ((Number) p.get(1)).doubleValue(),
                            ((Number) p.get(2)).doubleValue()));
                }
            }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 60L, 4L);
    }

    private void tick() {
        step++;
        if (world.getPlayers().isEmpty()) {
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Flock f : flocks) {
            boolean near = false;
            for (Player p : world.getPlayers()) {
                if (p.getLocation().distanceSquared(f.at) < 34 * 34) {
                    near = true;
                    break;
                }
            }
            f.wings.removeIf(d -> !d.isValid());
            if (!near) {
                f.wings.forEach(Entity::remove);
                f.wings.clear();
                continue;
            }
            if (!world.isChunkLoaded(f.at.getBlockX() >> 4, f.at.getBlockZ() >> 4) || HubFx.vfx() == null) {
                continue;
            }
            while (f.wings.size() < f.count) {
                int i = f.wings.size();
                float s = 0.24f / HubVfx.GLYPH;
                TextDisplay d = HubFx.vfx().hold(f.at, HubVfx.BUTTERFLY, WINGS[(i + flocks.indexOf(f)) % WINGS.length],
                        Display.Billboard.CENTER, new Transformation(new Vector3f(0, -HubVfx.CENTRE_Y * s, 0), new Quaternionf(),
                                new Vector3f(s, s, s), new Quaternionf()), 0.5f);
                if (d == null) {
                    break;
                }
                d.addScoreboardTag(TAG);
                d.setTeleportDuration(8);
                f.wings.add(d);
                if (f.phase.size() <= i) {
                    f.phase.add(new double[]{r.nextDouble(6.28), 0.5 + r.nextDouble(), r.nextDouble(6.28)});
                }
            }
            for (int i = 0; i < f.wings.size(); i++) {
                TextDisplay d = f.wings.get(i);
                double[] ph = f.phase.get(i);
                // a lazy figure of eight around the bed, a little up and down
                double a = ph[0] + step * 0.045 * ph[1];
                double rad = f.radius * (0.35 + 0.65 * Math.abs(Math.sin(a * 0.37 + ph[2])));
                if (step % 2 == 0) {
                    Location to = f.at.clone().add(Math.cos(a) * rad, 0.5 + 0.6 * Math.sin(a * 1.7 + ph[2]), Math.sin(a * 1.3) * rad);
                    d.teleport(to);
                }
                HubVfx.recolor(d, (step + i) % 2 == 0 ? HubVfx.BUTTERFLY : HubVfx.BUTTERFLY_SHUT,
                        WINGS[(i + flocks.indexOf(f)) % WINGS.length]);
            }
        }
        // an old rune circle lights up while somebody is near, and a few motes rise from it
        if (step % 18 == 0) {
            for (double[] rc : runes) {
                Location c = new Location(world, rc[0], rc[1], rc[2]);
                for (Player p : world.getPlayers()) {
                    if (p.getLocation().distanceSquared(c) < 22 * 22) {
                        Vfx.rune(c, HubFx.AETHER, rc[3], 78);
                        Vfx.motes(c.clone().add(0, 0.3, 0), HubFx.AETHER_PINK, 2, rc[3] * 0.5, new Vector(0, 1.6, 0), 50);
                        break;
                    }
                }
            }
        }
        // fireflies: a little light wakes somewhere over a meadow, drifts a bit and goes out again
        HubVfx fx = HubFx.vfx();
        if (step % 3 == 0 && fx != null) {
            for (double[] m : meadows) {
                Location c = new Location(world, m[0], m[1], m[2]);
                boolean near = false;
                for (Player p : world.getPlayers()) {
                    if (p.getLocation().distanceSquared(c) < 38 * 38) {
                        near = true;
                        break;
                    }
                }
                if (!near || !world.isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4)) {
                    continue;
                }
                // each light lives about three seconds: n at a time means n / 5 new ones per round
                double fresh = m[4] / 5.0;
                int count = (int) fresh + (r.nextDouble() < fresh - (int) fresh ? 1 : 0);
                for (int i = 0; i < count; i++) {
                    double a = r.nextDouble(Math.PI * 2), d = Math.sqrt(r.nextDouble()) * m[3];
                    Location at = c.clone().add(Math.cos(a) * d, 0.3 + r.nextDouble() * 1.9, Math.sin(a) * d);
                    if (!at.getBlock().isPassable()) {
                        continue;
                    }
                    fx.sprite(at, HubVfx.MOTE, GLOW[r.nextInt(GLOW.length)], 0.1 + r.nextDouble() * 0.07,
                            new Vector(r.nextGaussian() * 0.25, r.nextGaussian() * 0.12, r.nextGaussian() * 0.25), 50 + r.nextInt(24), 0f);
                }
            }
        }
        // warm motes drift around a lamp or two near somebody
        if (step % 5 == 0 && !lamps.isEmpty()) {
            for (int k = 0; k < 3; k++) {
                Location lamp = lamps.get(r.nextInt(lamps.size()));
                for (Player p : world.getPlayers()) {
                    if (p.getLocation().distanceSquared(lamp) < 26 * 26) {
                        Vfx.motes(lamp.clone().add(r.nextGaussian() * 0.5, -0.3, r.nextGaussian() * 0.5), HubFx.WARM, 1, 0.5,
                                new Vector(r.nextGaussian() * 0.7, 0.5 + r.nextDouble() * 0.5, r.nextGaussian() * 0.7), 46);
                        break;
                    }
                }
            }
        }
    }

    /**
     * A newcomer's guide: for about a minute a wisp of light runs ahead of them along the way from the spawn to the
     * moon gate, a few blocks at a time. It stops when they reach the gate or wander off.
     */
    public void lead(Player player) {
        if (guide.size() < 2) {
            return;
        }
        final int[] ticks = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            ticks[0] += 12;
            if (!player.isOnline() || player.getWorld() != world || ticks[0] > 20 * 70) {
                task.cancel();
                return;
            }
            Vector pos = player.getLocation().toVector();
            // the nearest point of the way, then a stretch ahead of it
            int best = 0;
            double bestD = Double.MAX_VALUE;
            for (int i = 0; i < guide.size(); i++) {
                double d = guide.get(i).distanceSquared(pos);
                if (d < bestD) {
                    bestD = d;
                    best = i;
                }
            }
            if (best >= guide.size() - 1) {
                task.cancel();              // at the gate
                return;
            }
            if (bestD > 16 * 16) {
                return;                     // off looking at something else: wait
            }
            Vector a = guide.get(best);
            Vector b = guide.get(Math.min(guide.size() - 1, best + 1));
            Location from = a.clone().add(new Vector(0, 0.9, 0)).toLocation(world);
            Location to = b.clone().add(new Vector(0, 0.9, 0)).toLocation(world);
            Vfx.orb(from, to, HubFx.AETHER_PINK, 0.34, 22);
            Vfx.motes(from, HubFx.AETHER, 2, 0.2, to.toVector().subtract(from.toVector()).multiply(0.8), 24);
        }, 30L, 12L);
    }

    public void removeAll() {
        for (Flock f : flocks) {
            f.wings.forEach(d -> {
                if (d.isValid()) {
                    d.remove();
                }
            });
            f.wings.clear();
        }
    }
}
