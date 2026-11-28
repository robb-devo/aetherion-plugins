package de.aetherion.pit.hub.fx;

import de.aetherion.core.api.Vfx;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The network's display effects on the hub (2026-11-28). The MMO servers draw them with AetherionItems'
 * {@code DisplayVfx}; the hub runs no Items, so this is the same renderer for the shapes the hub uses: text displays
 * carrying one glyph of the pack font {@code aetherion:vfx} (white art, tinted by the text colour). It registers with
 * Core's {@link Vfx} when nobody else did, so hub code calls {@code Vfx.spark / motes / ring ...} like any plugin.
 *
 * <p>Keep the glyph table and the sizes in step with {@code AetherionItems/.../hud/DisplayVfx} and
 * {@code AetherionItems/tools/gen_vfx_art.py}. On top of the shared shapes the hub has a few small sprites of its
 * own ({@link #sprite}): petal, feather, note, heart, leaf, star.
 *
 * <p>A one-line text display draws its glyph 0.8 blocks tall with the centre 0.1 blocks above the entity.
 */
public final class HubVfx implements Vfx.Renderer {

    public static final String TAG = "ae_hub_vfx";
    public static final Key FONT = Key.key("aetherion", "vfx");
    public static final char RING = '';
    public static final char RUNE = '';
    public static final char TELE_EDGE = '';
    public static final char STREAK = '';
    public static final char BURST = '';
    public static final char ORB = '';
    public static final char SPARK = '';
    public static final char PILLAR = '';
    public static final char RIBBON = '';
    public static final char MOTE = '';
    public static final char WAVE = '';
    public static final char BEAM = '';
    public static final char ARC = '';
    public static final char PETAL = '';
    public static final char FEATHER = '';
    public static final char NOTE = '';
    public static final char HEART = '';
    public static final char LEAF = '';
    public static final char BUTTERFLY = '';
    public static final char BUTTERFLY_SHUT = '';
    public static final char STAR = '';

    public static final float GLYPH = 0.8f;
    public static final float CENTRE_Y = 0.1f;
    private static final float W_STREAK = 6.4f;
    private static final float W_BEAM = 12.8f;
    private static final float W_PILLAR = 0.2f;
    private static final float W_RIBBON = 3.2f;
    private static final Vector3f UP = new Vector3f(0, 1, 0);
    /** Hard cap so a broken caller cannot flood the hub. */
    private static final int MAX_LIVE = 420;

    private final JavaPlugin plugin;
    private int live;
    private final java.util.Map<String, Held> held = new java.util.HashMap<>();
    private org.bukkit.scheduler.BukkitTask heldSweep;

    private record Held(TextDisplay display, long[] until) {
    }

    public HubVfx(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Remove leftovers from a crash or a hard stop. */
    public void sweep() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity e : world.getEntitiesByClass(Display.class)) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
        live = 0;
    }

    // ------------------------------------------------------------------ the shared shapes

    @Override
    public void slash(Location eye, Color color, double size, float roll) {
        // no combat on the hub
    }

    @Override
    public void ring(Location centre, Color color, double radius, int ticks) {
        int life = Math.max(4, ticks);
        float end = (float) (radius * 2.0) / GLYPH;
        TextDisplay d = spawn(centre, RING, color, Display.Billboard.FIXED, flat(end * 0.25f, 0f, 0.05f), 1.5f);
        if (d == null) {
            return;
        }
        later(1, () -> grow(d, flat(end, 0f, 0.05f), life - 2));
        fade(d, life / 2, life);
    }

    @Override
    public void rune(Location centre, Color color, double radius, int ticks) {
        int life = Math.max(10, ticks);
        float s = (float) (radius * 2.0) / GLYPH;
        TextDisplay d = spawn(centre, RUNE, color, Display.Billboard.FIXED, flat(s * 0.6f, 0f, 0.04f), 1.5f);
        if (d == null) {
            return;
        }
        later(1, () -> grow(d, flat(s, (float) (Math.PI / 2), 0.04f), life - 4));
        fade(d, life - 6, life);
    }

    @Override
    public void telegraph(Location centre, double radius, int ticks, Color color) {
        ring(centre, color, radius, ticks);
    }

    @Override
    public void hold(Location centre, Color color, double radius) {
        long now = Bukkit.getCurrentTick();
        String key = centre.getWorld().getName() + '|' + Math.round(centre.getX() * 4) + '|' + Math.round(centre.getY() * 2)
                + '|' + Math.round(centre.getZ() * 4) + '|' + Math.round(radius * 4) + '|' + (color == null ? 0 : color.asRGB());
        Held ring = held.get(key);
        if (ring != null && ring.display().isValid()) {
            ring.until()[0] = now + 4;
            return;
        }
        float s = (float) (radius * 2.0) / GLYPH;
        TextDisplay d = spawn(centre, TELE_EDGE, color, Display.Billboard.FIXED, flat(s, 0f, 0.06f), 1.5f);
        if (d == null) {
            return;
        }
        held.put(key, new Held(d, new long[] {now + 4}));
        if (heldSweep == null) {
            heldSweep = Bukkit.getScheduler().runTaskTimer(plugin, this::sweepHeld, 2L, 2L);
        }
    }

    private void sweepHeld() {
        long now = Bukkit.getCurrentTick();
        held.values().removeIf(ring -> {
            if (ring.display().isValid() && ring.until()[0] >= now) {
                return false;
            }
            kill(ring.display());
            return true;
        });
        if (held.isEmpty() && heldSweep != null) {
            heldSweep.cancel();
            heldSweep = null;
        }
    }

    @Override
    public void streak(Location from, Location to, Color color, double width, int ticks) {
        Vector3f path = between(from, to);
        float dist = path.length();
        if (dist < 0.2f) {
            return;
        }
        int life = Math.max(4, ticks);
        Vector3f d = new Vector3f(path).normalize();
        float tail = (float) Math.max(1.2, Math.min(dist * 0.45, 4.0 + width * 10.0));
        float sx = tail / W_STREAK;
        float sy = (float) Math.max(0.05, width) / GLYPH;
        float range = dist > 40f ? 4.0f : 1.5f;
        for (Vector3f n : crossNormals(d)) {
            Quaternionf q = basis(d, n);
            Vector3f startC = new Vector3f(d).mul(-tail * 0.15f);
            Vector3f endC = new Vector3f(path).sub(new Vector3f(d).mul(tail * 0.5f));
            TextDisplay s = spawn(from, STREAK, color, Display.Billboard.FIXED, plane(q, startC, sx * 0.3f, sy), range);
            if (s == null) {
                return;
            }
            later(1, () -> grow(s, plane(q, endC, sx, sy), life - 1));
            fade(s, (int) (life * 0.7), life + 1);
        }
    }

    @Override
    public void beam(Location from, Location to, Color color, double width, int ticks) {
        Vector3f path = between(from, to);
        float dist = path.length();
        if (dist < 0.1f) {
            return;
        }
        int life = Math.max(3, ticks);
        Vector3f d = new Vector3f(path).normalize();
        Vector3f mid = new Vector3f(path).mul(0.5f);
        float sx = dist / W_BEAM;
        float sy = (float) Math.max(0.04, width) / GLYPH;
        for (Vector3f n : crossNormals(d)) {
            Quaternionf q = basis(d, n);
            TextDisplay b = spawn(from, BEAM, color, Display.Billboard.FIXED, plane(q, mid, sx, sy * 0.2f), 1.5f);
            if (b == null) {
                return;
            }
            later(1, () -> grow(b, plane(q, mid, sx, sy), 2));
            fade(b, Math.max(2, life - 4), life);
        }
    }

    @Override
    public void burst(Location at, Color color, double size, int ticks) {
        int life = Math.max(6, ticks);
        float s = (float) Math.max(0.2, size) / GLYPH;
        float spin = (float) Math.toRadians(ThreadLocalRandom.current().nextDouble(0, 45));
        TextDisplay b = spawn(at, BURST, color, Display.Billboard.CENTER,
                transform(new Vector3f(0, -CENTRE_Y * s * 0.25f, 0), new Quaternionf().rotateZ(spin), s * 0.25f), 1.5f);
        if (b == null) {
            return;
        }
        later(1, () -> grow(b, transform(new Vector3f(0, -CENTRE_Y * s, 0), new Quaternionf().rotateZ(spin + 0.35f), s), 3));
        later(4, () -> grow(b, transform(new Vector3f(0, -CENTRE_Y * s * 0.8f, 0), new Quaternionf().rotateZ(spin + 0.6f), s * 0.8f),
                life - 4));
        fade(b, life / 2, life);
    }

    @Override
    public void orb(Location at, Location to, Color color, double size, int ticks) {
        int life = Math.max(4, ticks);
        float s = (float) Math.max(0.1, size) / GLYPH;
        TextDisplay o = spawn(at, ORB, color, Display.Billboard.CENTER,
                transform(new Vector3f(0, -CENTRE_Y * s * 0.4f, 0), new Quaternionf(), s * 0.4f), 2.0f);
        if (o == null) {
            return;
        }
        later(1, () -> grow(o, transform(new Vector3f(0, -CENTRE_Y * s, 0), new Quaternionf(), s), 3));
        for (int t = 5; t < life - 2; t += 4) {
            float k = (t / 4) % 2 == 0 ? 0.86f : 1.0f;
            later(t, () -> grow(o, transform(new Vector3f(0, -CENTRE_Y * s * k, 0), new Quaternionf(), s * k), 4));
        }
        if (to != null) {
            later(1, () -> glide(o, to, life - 1));
        }
        fade(o, life - 3, life);
    }

    @Override
    public void spark(Location at, Color color, double size) {
        float s = (float) Math.max(0.1, size) / GLYPH;
        TextDisplay p = spawn(at, SPARK, color, Display.Billboard.CENTER,
                transform(new Vector3f(), new Quaternionf(), 0.01f), 1.5f);
        if (p == null) {
            return;
        }
        later(1, () -> grow(p, transform(new Vector3f(0, -CENTRE_Y * s, 0), new Quaternionf().rotateZ(0.4f), s), 3));
        later(5, () -> grow(p, transform(new Vector3f(), new Quaternionf().rotateZ(0.8f), 0.01f), 4));
        later(10, () -> kill(p));
    }

    @Override
    public void pillar(Location base, Color color, double radius, double height, int ticks) {
        int life = Math.max(8, ticks);
        float sx = (float) Math.max(0.1, radius * 2.0) / W_PILLAR;
        float sy = (float) Math.max(0.5, height) / GLYPH;
        float h = (float) Math.max(0.5, height);
        Vector3f[][] planes = {
                {new Vector3f(1, 0, 0), new Vector3f(0, 0, 1)},
                {new Vector3f(-1, 0, 0), new Vector3f(0, 0, -1)},
                {new Vector3f(0, 0, 1), new Vector3f(-1, 0, 0)},
                {new Vector3f(0, 0, -1), new Vector3f(1, 0, 0)},
        };
        for (Vector3f[] pl : planes) {
            Quaternionf q = basis(pl[0], pl[1]);
            TextDisplay p = spawn(base, PILLAR, color, Display.Billboard.FIXED,
                    plane(q, new Vector3f(0, h * 0.04f, 0), sx * 0.6f, sy * 0.08f), 2.0f);
            if (p == null) {
                return;
            }
            later(1, () -> grow(p, plane(q, new Vector3f(0, h * 0.5f, 0), sx, sy), 4));
            later(life - 4, () -> grow(p, plane(q, new Vector3f(0, h * 0.55f, 0), sx * 0.3f, sy * 1.1f), 4));
            fade(p, life - 4, life);
        }
    }

    @Override
    public void wave(Location centre, Color color, double radius, int ticks) {
        int life = Math.max(6, ticks);
        float end = (float) (radius * 2.0) / GLYPH;
        TextDisplay w = spawn(centre, WAVE, color, Display.Billboard.FIXED, flat(end * 0.12f, 0f, 0.07f), 1.5f);
        if (w == null) {
            return;
        }
        later(1, () -> grow(w, flat(end, 0.4f, 0.07f), (int) (life * 0.75)));
        fade(w, life / 2, life);
    }

    @Override
    public void ribbon(Location centre, Color color, double width, double height, float yaw, int ticks) {
        int life = Math.max(20, ticks);
        float sx = (float) Math.max(0.5, width) / W_RIBBON;
        float sy = (float) Math.max(0.5, height) / GLYPH;
        double rad = Math.toRadians(yaw);
        Vector3f along = new Vector3f((float) Math.cos(rad), 0, (float) Math.sin(rad));
        for (int side = 0; side < 2; side++) {
            Vector3f d = side == 0 ? new Vector3f(along) : new Vector3f(along).negate();
            Vector3f n = new Vector3f(d).cross(UP);
            Quaternionf q = basis(d, n);
            TextDisplay r = spawn(centre, RIBBON, color, Display.Billboard.FIXED, plane(q, new Vector3f(), sx, sy * 0.6f), 4.0f);
            if (r == null) {
                return;
            }
            r.setTextOpacity((byte) 40);
            later(1, () -> {
                if (r.isValid()) {
                    r.setTextOpacity((byte) 200);
                }
                grow(r, plane(q, new Vector3f(), sx, sy), 20);
            });
            for (int t = 21, k = 0; t < life - 20; t += 30, k++) {
                float sway = (k % 2 == 0 ? 1f : -1f) * 0.12f;
                Quaternionf qs = new Quaternionf().rotateY(sway).mul(q);
                later(t, () -> grow(r, plane(qs, new Vector3f(0, sway, 0), sx * 1.03f, sy), 30));
            }
            later(life - 20, () -> {
                if (r.isValid()) {
                    r.setTextOpacity((byte) 60);
                }
                grow(r, plane(q, new Vector3f(0, 0.5f, 0), sx, sy * 1.15f), 20);
            });
            later(life, () -> kill(r));
        }
    }

    @Override
    public void motes(Location at, Color color, int count, double spread, Vector drift, int ticks) {
        int life = Math.max(6, Math.min(59, ticks));
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < Math.min(8, count); i++) {
            Location from = at.clone().add(rng.nextGaussian() * spread, rng.nextGaussian() * spread * 0.5, rng.nextGaussian() * spread);
            float s = (float) (0.12 + rng.nextDouble() * 0.1) / GLYPH;
            TextDisplay m = spawn(from, MOTE, color, Display.Billboard.CENTER,
                    transform(new Vector3f(0, -CENTRE_Y * s, 0), new Quaternionf(), s), 1.0f);
            if (m == null) {
                return;
            }
            if (drift != null) {
                Location to = from.clone().add(drift.clone().multiply(0.7 + rng.nextDouble() * 0.6));
                later(1, () -> glide(m, to, life - 1));
            }
            fade(m, life / 2, life);
        }
    }

    @Override
    public void arc(Location centre, Color color, double radius, float yaw, int ticks) {
        int life = Math.max(20, ticks);
        float s = (float) Math.max(0.5, radius) / 0.74f;
        double rad = Math.toRadians(yaw);
        Vector3f along = new Vector3f((float) Math.cos(rad), 0, (float) Math.sin(rad));
        for (int side = 0; side < 2; side++) {
            Vector3f d = side == 0 ? new Vector3f(along) : new Vector3f(along).negate();
            Quaternionf q = basis(d, new Vector3f(d).cross(UP));
            Vector3f c = new Vector3f(0, 0.4f * s, 0);
            TextDisplay a = spawn(centre, ARC, color, Display.Billboard.FIXED, plane(q, c, s, s), 4.0f);
            if (a == null) {
                return;
            }
            a.setTextOpacity((byte) 50);
            later(2, () -> {
                if (a.isValid()) {
                    a.setTextOpacity((byte) 170);
                }
            });
            later(life - 30, () -> {
                if (a.isValid()) {
                    a.setTextOpacity((byte) 80);
                }
            });
            later(life, () -> kill(a));
        }
    }

    @Override
    public void mist(Location at, Color color, double size, Vector drift, int ticks) {
        int life = Math.max(20, ticks);
        float s = (float) Math.max(1.0, size) / GLYPH;
        TextDisplay m = spawn(at, ORB, color, Display.Billboard.CENTER,
                transform(new Vector3f(0, -CENTRE_Y * s * 0.6f, 0), new Quaternionf(), s * 0.6f), 2.5f);
        if (m == null) {
            return;
        }
        m.setTextOpacity((byte) 40);
        later(1, () -> grow(m, transform(new Vector3f(0, -CENTRE_Y * s, 0), new Quaternionf(), s), 40));
        if (drift != null) {
            int legs = Math.max(1, life / 40);
            for (int k = 0; k < legs; k++) {
                Location to = at.clone().add(drift.clone().multiply((k + 1) / (double) legs));
                later(1 + k * 40L, () -> glide(m, to, 40));
            }
        }
        later(life - 30, () -> grow(m, transform(new Vector3f(0, -CENTRE_Y * s * 0.7f, 0), new Quaternionf(), s * 0.7f), 30));
        later(life, () -> kill(m));
    }

    // ------------------------------------------------------------------ the hub's own small sprites

    /**
     * One small sprite (petal, feather, note, heart, leaf, star ...) that pops in at {@code at}, drifts by
     * {@code drift} while it turns by {@code spin} radians, and shrinks away after {@code ticks}.
     */
    public void sprite(Location at, char glyph, Color color, double size, Vector drift, int ticks, float spin) {
        int life = Math.max(6, Math.min(59, ticks));
        float s = (float) Math.max(0.08, size) / GLYPH;
        float start = ThreadLocalRandom.current().nextFloat() * 6.28f;
        TextDisplay d = spawn(at, glyph, color, Display.Billboard.CENTER,
                transform(new Vector3f(), new Quaternionf().rotateZ(start), 0.01f), 1.2f);
        if (d == null) {
            return;
        }
        later(1, () -> {
            grow(d, transform(new Vector3f(0, -CENTRE_Y * s, 0), new Quaternionf().rotateZ(start + spin * 0.3f), s), 3);
            if (drift != null) {
                glide(d, at.clone().add(drift), life - 1);
            }
        });
        later(4, () -> grow(d, transform(new Vector3f(0, -CENTRE_Y * s, 0), new Quaternionf().rotateZ(start + spin), s),
                Math.max(1, life - 9)));
        later(life - 5, () -> grow(d, transform(new Vector3f(), new Quaternionf().rotateZ(start + spin * 1.1f), 0.01f), 5));
        later(life, () -> kill(d));
    }

    /** A glyph that stays until {@link #remove}: gate rings, markers. The caller animates it. */
    public TextDisplay hold(Location at, char glyph, Color color, Display.Billboard billboard, Transformation start,
                            float viewRange) {
        if (at.getWorld() == null || !at.isChunkLoaded()) {
            return null;
        }
        int rgb = color == null ? 0xFFFFFF : color.asRGB();
        Location spot = at.clone();
        spot.setYaw(0f);
        spot.setPitch(0f);
        return at.getWorld().spawn(spot, TextDisplay.class, e -> {
            e.text(Component.text(String.valueOf(glyph)).font(FONT).color(TextColor.color(rgb)));
            e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            e.setShadowed(false);
            e.setSeeThrough(false);
            e.setBillboard(billboard);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
            e.setViewRange(viewRange);
            e.setInterpolationDuration(0);
            e.setTransformation(start);
        });
    }

    public static void recolor(TextDisplay d, char glyph, Color color) {
        if (d != null && d.isValid()) {
            d.text(Component.text(String.valueOf(glyph)).font(FONT).color(TextColor.color(color.asRGB())));
        }
    }

    // ------------------------------------------------------------------ shape helpers

    private static Vector3f between(Location from, Location to) {
        return new Vector3f((float) (to.getX() - from.getX()), (float) (to.getY() - from.getY()),
                (float) (to.getZ() - from.getZ()));
    }

    private static Vector3f[] crossNormals(Vector3f d) {
        Vector3f side = Math.abs(d.y) > 0.92f ? new Vector3f(1, 0, 0) : new Vector3f(UP);
        Vector3f n1 = new Vector3f(d).cross(side).normalize();
        Vector3f n2 = new Vector3f(d).cross(n1).normalize();
        return new Vector3f[] {n1, new Vector3f(n1).negate(), n2, new Vector3f(n2).negate()};
    }

    /** Rotation taking the glyph's x axis to {@code d} and its front (+z) to {@code n}. */
    public static Quaternionf basis(Vector3f d, Vector3f n) {
        Vector3f y = new Vector3f(n).cross(d);
        org.joml.Matrix3f m = new org.joml.Matrix3f(d.x, d.y, d.z, y.x, y.y, y.z, n.x, n.y, n.z);
        return new Quaternionf().setFromNormalized(m);
    }

    /** A glyph in plane {@code q}, its centre at {@code centre} (relative to the entity), scaled sx by sy. */
    public static Transformation plane(Quaternionf q, Vector3f centre, float sx, float sy) {
        Vector3f lift = q.transform(new Vector3f(0, CENTRE_Y * sy, 0));
        return new Transformation(new Vector3f(centre).sub(lift), q, new Vector3f(sx, sy, 1f), new Quaternionf());
    }

    private void glide(TextDisplay d, Location to, int ticks) {
        if (!d.isValid()) {
            return;
        }
        d.setTeleportDuration(Math.max(1, Math.min(59, ticks)));
        d.teleport(to);
    }

    private TextDisplay spawn(Location at, char glyph, Color color, Display.Billboard billboard, Transformation start,
                              float viewRange) {
        if (live >= MAX_LIVE || at.getWorld() == null || !at.isChunkLoaded()) {
            return null;
        }
        TextDisplay d = hold(at, glyph, color, billboard, start, viewRange);
        if (d == null) {
            return null;
        }
        live++;
        later(200, () -> kill(d));
        return d;
    }

    private static Transformation transform(Vector3f translation, Quaternionf left, float scale) {
        return new Transformation(translation, left, new Vector3f(scale, scale, scale), new Quaternionf());
    }

    /** Lying on the ground, turned {@code spin} rad about the vertical, lifted a hair to dodge z-fighting. */
    public static Transformation flat(float scale, float spin, float lift) {
        Quaternionf left = new Quaternionf(new AxisAngle4f(spin, 0, 1, 0)).rotateX((float) (-Math.PI / 2));
        Vector3f t = new Quaternionf(new AxisAngle4f(spin, 0, 1, 0)).transform(new Vector3f(0, 0, CENTRE_Y * scale));
        t.y += lift;
        return new Transformation(t, left, new Vector3f(scale, scale, scale), new Quaternionf());
    }

    private static void grow(TextDisplay d, Transformation to, int ticks) {
        if (!d.isValid()) {
            return;
        }
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(Math.max(1, ticks));
        d.setTransformation(to);
    }

    private void fade(TextDisplay d, int from, int until) {
        int span = Math.max(1, until - from);
        later(from, () -> {
            if (d.isValid()) {
                d.setTextOpacity((byte) 170);
            }
        });
        later(from + span / 2, () -> {
            if (d.isValid()) {
                d.setTextOpacity((byte) 90);
            }
        });
        later(until, () -> kill(d));
    }

    private void kill(TextDisplay d) {
        if (d != null && d.isValid()) {
            d.remove();
            live = Math.max(0, live - 1);
        }
    }

    private void later(long ticks, Runnable task) {
        if (ticks <= 0) {
            task.run();
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, task, ticks);
    }
}
