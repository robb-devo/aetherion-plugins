package de.aetherion.bossengine.instance.rite;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The beats of an Exile boss's attack in the fights' one effect language ({@link Fx}, the kit the boss weapons
 * and the Borderlands bosses draw with): the ground a blow will land on (a rim in the boss's colour with a slow
 * swirl, white for the last beat: "white means move"), the wake of a swing, the landing of something heavy, the
 * burst of something that breaks in the air, the ribbon behind something thrown, pieces that gather before a
 * cast and are shed after it. One {@code Beats} per fight, in that boss's {@link Look}; every attack of the seven
 * Exile bosses calls it at its wind-up, its blow and its aftermath.
 *
 * <p>Robb (2026-12-10): "die Attacken der Bosse, die Modelle, die Sounds ... Das muss alles quasi bei denen
 * overhauled werden." The fights drew their blows as particle shapes handed through a translator; a blow now
 * reads in the same shapes as the Bridge Troll's or the Pathwarden's.
 *
 * <p>Sounds here are recorded game sounds, layered under what the fight already plays, never more than one of a
 * kind in three ticks.
 */
public final class Beats {

    /** What a boss's beats are made of. */
    public record Look(Color main, Color hot, Color deep, Fx.Bit bit, Fx.Bit spark, Fx.Mark seal,
                       Sound tell, float tellPitch, Sound land, float landPitch, Sound cut, float cutPitch,
                       Sound burst, float burstPitch) {
    }

    /** The Hollow Sun: sun gold, white heat, the violet of the collapse; embers and sparks. */
    public static final Look SUN = new Look(Color.fromRGB(0xFFC85A), Color.fromRGB(0xFFF6D8), Color.fromRGB(0xB98AFF),
            Fx.Bit.EMBER, Fx.Bit.SPARK, Fx.Mark.VERDICT,
            Sound.BLOCK_BEACON_POWER_SELECT, 1.5f, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 0.7f,
            Sound.ITEM_TRIDENT_RIPTIDE_1, 0.6f, Sound.ENTITY_BLAZE_SHOOT, 0.6f);
    /** Seraphine: porcelain and gold thread, the red of cut strings; shards of porcelain. */
    public static final Look SAINT = new Look(Color.fromRGB(0xF0D9A8), Color.fromRGB(0xFFFFFF), Color.fromRGB(0xE83A4A),
            Fx.Bit.SHARD, Fx.Bit.MOTE, Fx.Mark.PARITY,
            Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, Sound.BLOCK_DECORATED_POT_SHATTER, 0.7f,
            Sound.ENTITY_SHEEP_SHEAR, 0.6f, Sound.BLOCK_GLASS_BREAK, 0.8f);
    /** The Herald: sun-steel and a slit of light. */
    public static final Look HERALD = new Look(Color.fromRGB(0xFFD070), Color.fromRGB(0xFFFFFF), Color.fromRGB(0xFF8A2A),
            Fx.Bit.SPARK, Fx.Bit.MOTE, Fx.Mark.RING,
            Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.3f, Sound.ITEM_MACE_SMASH_GROUND, 0.9f,
            Sound.ITEM_TRIDENT_THROW, 0.7f, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.7f);
    /** Helios: white fire, gold, the violet of the eclipse. */
    public static final Look HELIOS = new Look(Color.fromRGB(0xFFE9A0), Color.fromRGB(0xFFFFFF), Color.fromRGB(0x9A4DFF),
            Fx.Bit.EMBER, Fx.Bit.SPARK, Fx.Mark.VERDICT,
            Sound.BLOCK_BEACON_AMBIENT, 1.7f, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.4f,
            Sound.ITEM_TRIDENT_RIPTIDE_3, 0.7f, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.6f);
    /** The Unbroken: carved rock and the violet seam where it broke. */
    public static final Look UNBROKEN = new Look(Color.fromRGB(0xB98AFF), Color.fromRGB(0xF2E9FF), Color.fromRGB(0x6E5A8C),
            Fx.Bit.SHARD, Fx.Bit.MOTE, Fx.Mark.CRACK,
            Sound.BLOCK_DEEPSLATE_BRICKS_PLACE, 0.5f, Sound.ENTITY_IRON_GOLEM_DAMAGE, 0.5f,
            Sound.BLOCK_GRINDSTONE_USE, 0.5f, Sound.BLOCK_DEEPSLATE_BREAK, 0.5f);
    /** Nihil: the void with stars in it. */
    public static final Look NIHIL = new Look(Color.fromRGB(0x8D4DFF), Color.fromRGB(0xF0D8FF), Color.fromRGB(0xE04DFF),
            Fx.Bit.MOTE, Fx.Bit.SPORE, Fx.Mark.SWIRL,
            Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.5f, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 0.6f,
            Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.5f, Sound.BLOCK_SCULK_CATALYST_BLOOM, 0.6f);
    /** Aetherion: black scales, embers in the seams. */
    public static final Look AETHERION = new Look(Color.fromRGB(0xFF7A1E), Color.fromRGB(0xFFF0C0), Color.fromRGB(0xFF3B1E),
            Fx.Bit.EMBER, Fx.Bit.SPARK, Fx.Mark.SHOCK,
            Sound.ENTITY_ENDER_DRAGON_GROWL, 1.4f, Sound.ENTITY_GENERIC_EXPLODE, 0.6f,
            Sound.ENTITY_ENDER_DRAGON_FLAP, 0.6f, Sound.ENTITY_BLAZE_SHOOT, 0.5f);

    private static final int STALE = 6;
    /** A disc goes by itself ten seconds after it was made: a held one is made anew a little before that. */
    private static final int OLD = 170;

    private final Look look;
    private final List<Held> held = new ArrayList<>();
    private final int[] lastSound = new int[4];
    private int now;
    private boolean failed;

    public Beats(Look look) {
        this.look = look;
        java.util.Arrays.fill(lastSound, -100);
    }

    /** A beat that fails must never take the fight with it: it is said once and left out. */
    private void safe(Runnable beat) {
        try {
            beat.run();
        } catch (RuntimeException | LinkageError ex) {
            if (!failed) {
                failed = true;
                org.bukkit.Bukkit.getLogger().log(java.util.logging.Level.WARNING,
                        "[BossEngine] A beat of a boss fight failed; the fight goes on without it", ex);
            }
        }
    }

    public Look look() {
        return look;
    }

    /* ------------------------------------------------------------------ the ground a blow will land on */

    /**
     * The ground a blow will land on, in immediate mode: call it every tick (or every few) while the blow winds
     * up, with {@code hot} for the last beat. The first call lays the zone down, later calls with a centre and a
     * radius close to it move and resize the same one, {@code hot} turns it white; a zone nobody asked for in
     * {@value #STALE} ticks is taken away, so the blow that lands simply stops calling.
     */
    public void ground(Location centre, double radius, boolean hot) {
        safe(() -> ground0(centre, radius, hot));
    }

    private void ground0(Location centre, double radius, boolean hot) {
        ground(centre, radius, look.main, hot);
    }

    public void ground(Location centre, double radius, Color color, boolean hot) {
        safe(() -> ground0(centre, radius, color, hot));
    }

    private void ground0(Location centre, double radius, Color color, boolean hot) {
        if (centre == null || centre.getWorld() == null || radius < 0.4 || !Fx.ready()) {
            return;
        }
        Held h = match(centre, radius);
        if (h != null && now - h.born > OLD) {
            h.end();
            held.remove(h);
            h = null;
        }
        if (h == null) {
            h = new Held(centre, radius, color, now);
            held.add(h);
            sound(0, centre, look.tell, 0.55f, look.tellPitch);
        }
        h.ask(centre, radius, hot, now);
    }

    private Held match(Location centre, double radius) {
        Held best = null;
        double bestD = Double.MAX_VALUE;
        for (Held h : held) {
            if (h.seen == now || h.centre.getWorld() != centre.getWorld()) {
                continue;
            }
            double reach = Math.max(1.2, Math.min(radius, h.radius) * 0.6);
            double d = h.centre.distanceSquared(centre);
            if (d > reach * reach || Math.abs(radius - h.radius) > Math.max(0.8, h.radius * 0.35)) {
                continue;
            }
            if (d < bestD) {
                bestD = d;
                best = h;
            }
        }
        return best;
    }

    /** Once a tick, from the fight's own tick. */
    public void tick() {
        safe(() -> tick0());
    }

    private void tick0() {
        now++;
        for (Iterator<Held> it = held.iterator(); it.hasNext(); ) {
            Held h = it.next();
            if (now - h.seen > STALE) {
                h.end();
                it.remove();
            } else {
                h.turn(now);
            }
        }
        if (now % 100 == 0 && !drawn.isEmpty()) {
            drawn.values().removeIf(st -> now - st[0] > 40);
        }
    }

    /** Everything held is taken away (the fight ends, the boss leaves, a move is cancelled). */
    public void clear() {
        safe(() -> clear0());
    }

    private void clear0() {
        for (Held h : held) {
            h.end();
        }
        held.clear();
    }

    private static final class Held {
        private final Fx.Ring rim;
        private final Fx.Ring fill;
        private final Color color;
        private final int born;
        private Location centre;
        private double radius;
        private int seen;
        private boolean white;

        Held(Location centre, double radius, Color color, int now) {
            this.centre = centre.clone();
            this.radius = radius;
            this.color = color;
            this.born = now;
            this.seen = now;
            Location on = centre.clone().add(0, 0.06, 0);
            this.fill = Fx.disc(on, Fx.UP, Fx.Mark.SWIRL, color, radius * 0.2, 0.0);
            this.rim = Fx.disc(on, Fx.UP, Fx.Mark.RING, color, radius * 0.2, 0.03);
            fill.pose(radius * 0.96, 0.6, 150, 5);
            rim.pose(radius, 0, 255, 5);
        }

        void ask(Location to, double r, boolean hot, int now) {
            seen = now;
            if (to.distanceSquared(centre) > 0.0009) {
                centre = to.clone();
                Location on = centre.clone().add(0, 0.06, 0);
                rim.move(on);
                fill.move(on);
            }
            boolean resized = Math.abs(r - radius) > 0.03;
            radius = r;
            if (hot != white) {
                white = hot;
                rim.tint(hot ? Color.WHITE : color);
                fill.tint(hot ? Color.WHITE : color);
                rim.pose(radius * (hot ? 1.04 : 1.0), 0, 255, 3);
                fill.pose(radius * 0.97, 0.6 + (now - born) * 0.09, hot ? 255 : 150, 3);
            } else if (resized && now - born > 5) {
                rim.pose(radius * (white ? 1.04 : 1.0), 0, 255, 2);
                fill.pose(radius * 0.97, 0.6 + (now - born) * 0.09, white ? 255 : 150, 2);
            }
        }

        void turn(int now) {
            int age = now - born;
            if (age > 6 && age % 4 == 0) {
                fill.pose(radius * 0.97, 0.6 + age * 0.09, white ? 255 : 150, 4);
            }
        }

        void end() {
            rim.end();
            fill.end();
        }
    }

    /* ------------------------------------------------------------------ lanes and cones a blow will take */

    private static final int EVERY = 4;
    private static final int LINE_LIFE = 7;
    private final java.util.Map<String, int[]> drawn = new java.util.HashMap<>();

    /**
     * The lane a blow will run down, in immediate mode like {@link #ground}: two edges and a far end that breathe
     * in the boss's colour, white once {@code hot}. Call it every tick (or every few) while the blow winds up.
     */
    public void lane(Location from, Vector dir, double length, double halfWidth, Color color, boolean hot) {
        safe(() -> lane0(from, dir, length, halfWidth, color, hot));
    }

    private void lane0(Location from, Vector dir, double length, double halfWidth, Color color, boolean hot) {
        if (from == null || from.getWorld() == null || dir == null || !Fx.ready()) {
            return;
        }
        Vector unit = dir.clone().setY(0);
        if (unit.lengthSquared() < 1.0E-4 || length < 0.5) {
            return;
        }
        unit.normalize();
        String key = "L" + Math.round(from.getX()) + "," + Math.round(from.getZ()) + "," + Math.round(unit.getX() * 8)
                + "," + Math.round(unit.getZ() * 8);
        int state = due(key, hot, from);
        if (state == 0) {
            return;
        }
        Color c = state == 2 ? Color.WHITE : color;
        double w = state == 2 ? 0.36 : 0.24;
        Vector side = new Vector(-unit.getZ(), 0, unit.getX()).multiply(halfWidth);
        Location a = from.clone().add(0, 0.14, 0);
        Location b = a.clone().add(unit.clone().multiply(length));
        Fx.trail(a.clone().add(side), b.clone().add(side), c, w, LINE_LIFE);
        Fx.trail(a.clone().subtract(side), b.clone().subtract(side), c, w, LINE_LIFE);
        Fx.trail(b.clone().subtract(side), b.clone().add(side), c, w, LINE_LIFE);
    }

    /**
     * The cone (or the wide arc) a blow will sweep, in immediate mode: its two edges and its far arc, white once
     * {@code hot}. {@code forward} is the middle of the cone, {@code halfDeg} half its opening.
     */
    public void cone(Location feet, Vector forward, double radius, double halfDeg, Color color, boolean hot) {
        safe(() -> cone0(feet, forward, radius, halfDeg, color, hot));
    }

    private void cone0(Location feet, Vector forward, double radius, double halfDeg, Color color, boolean hot) {
        if (feet == null || feet.getWorld() == null || forward == null || !Fx.ready()) {
            return;
        }
        Vector f = forward.clone().setY(0);
        if (f.lengthSquared() < 1.0E-4 || radius < 1.0) {
            return;
        }
        f.normalize();
        String key = "C" + Math.round(feet.getX()) + "," + Math.round(feet.getZ()) + "," + Math.round(f.getX() * 6)
                + "," + Math.round(f.getZ() * 6) + "," + Math.round(radius);
        int state = due(key, hot, feet);
        if (state == 0) {
            return;
        }
        Color c = state == 2 ? Color.WHITE : color;
        double w = state == 2 ? 0.36 : 0.24;
        Location base = feet.clone().add(0, 0.14, 0);
        double half = Math.toRadians(Math.min(179.0, Math.max(4.0, halfDeg)));
        int parts = (int) Math.max(2, Math.ceil(Math.toDegrees(half) * 2 / 24.0));
        Location last = null;
        for (int i = 0; i <= parts; i++) {
            double a = -half + 2 * half * i / parts;
            Vector ray = turned(f, a);
            Location on = base.clone().add(ray.clone().multiply(radius));
            if (last != null) {
                Fx.trail(last, on, c, w, LINE_LIFE);
            }
            if (i == 0 || i == parts) {
                Fx.trail(base.clone().add(ray.clone().multiply(Math.min(1.5, radius * 0.3))), on, c, w, LINE_LIFE);
            }
            last = on;
        }
    }

    private static Vector turned(Vector f, double a) {
        double cos = Math.cos(a);
        double sin = Math.sin(a);
        return new Vector(f.getX() * cos - f.getZ() * sin, 0, f.getX() * sin + f.getZ() * cos);
    }

    /** 0 = not yet, 1 = draw in the boss's colour, 2 = draw white. A shape nobody asked for in a while starts anew. */
    private int due(String key, boolean hot, Location at) {
        int[] st = drawn.get(key);
        if (st == null || now - st[0] > EVERY * 3) {
            drawn.put(key, new int[]{now, hot ? 1 : 0});
            sound(0, at, look.tell, 0.55f, look.tellPitch);
            return hot ? 2 : 1;
        }
        boolean turned = hot && st[1] == 0;
        if (!turned && now - st[0] < EVERY) {
            return 0;
        }
        st[0] = now;
        if (hot) {
            st[1] = 1;
        }
        return st[1] == 1 ? 2 : 1;
    }

    /* ------------------------------------------------------------------ the blow itself */

    /** Something heavy lands on the floor: a ring runs out, the floor cracks, pieces are thrown up. */
    public void landing(Location floor, double radius) {
        safe(() -> landing0(floor, radius));
    }

    private void landing0(Location floor, double radius) {
        landing(floor, radius, look.main);
    }

    public void landing(Location floor, double radius, Color color) {
        safe(() -> landing0(floor, radius, color));
    }

    private void landing0(Location floor, double radius, Color color) {
        if (floor == null || floor.getWorld() == null) {
            return;
        }
        Location on = floor.clone().add(0, 0.08, 0);
        Fx.shock(on, color, Math.max(0.3, radius * 0.25), radius * 1.25, 9);
        Fx.shock(on, look.hot, 0.2, radius * 0.7, 6);
        Fx.crack(on, color, Math.max(1.2, radius * 0.9), 46);
        int pieces = (int) Math.max(5, Math.min(18, radius * 4));
        Fx.fountain(on, look.bit, color, pieces, 0.34 + radius * 0.02, 0.5, 22);
        Fx.fountain(on, look.spark, look.hot, pieces / 2, 0.42, 0.34, 16);
        sound(1, floor, look.land, 0.9f, look.landPitch);
    }

    /** Something breaks in the air: the boss's seal snaps open and pieces fly every way. */
    public void blast(Location at, double radius) {
        safe(() -> blast0(at, radius));
    }

    private void blast0(Location at, double radius) {
        blast(at, radius, look.main);
    }

    public void blast(Location at, double radius, Color color) {
        safe(() -> blast0(at, radius, color));
    }

    private void blast0(Location at, double radius, Color color) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        Fx.stamp(at, Fx.Mark.POP, look.hot, Math.max(0.6, radius * 0.7), 8);
        Fx.stamp(at, look.seal, color, Math.max(0.8, radius), 12);
        int pieces = (int) Math.max(6, Math.min(20, radius * 5));
        Fx.burst(at, look.bit, color, pieces, 0.3 + radius * 0.03, 0.46, 20);
        Fx.burst(at, look.spark, look.hot, pieces / 2, 0.4, 0.3, 14);
        sound(3, at, look.burst, 0.8f, look.burstPitch);
    }

    /** Something small bites (one of many at once): a spark of the seal's light and a few pieces, no sound. */
    public void spark(Location at, double radius) {
        safe(() -> spark0(at, radius));
    }

    private void spark0(Location at, double radius) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        Fx.stamp(at, Fx.Mark.POP, look.hot, Math.max(0.4, radius), 6);
        Fx.burst(at, look.spark, look.main, 3, 0.2, 0.26, 9);
    }

    /** A level swing: its wake runs round the body from one side to the other. */
    public void cut(Location pivot, Vector forward, double radius, double fromDeg, double toDeg, int ticks) {
        safe(() -> cut0(pivot, forward, radius, fromDeg, toDeg, ticks));
    }

    private void cut0(Location pivot, Vector forward, double radius, double fromDeg, double toDeg, int ticks) {
        cut(pivot, forward, radius, fromDeg, toDeg, ticks, look.main);
    }

    public void cut(Location pivot, Vector forward, double radius, double fromDeg, double toDeg, int ticks, Color color) {
        safe(() -> cut0(pivot, forward, radius, fromDeg, toDeg, ticks, color));
    }

    private void cut0(Location pivot, Vector forward, double radius, double fromDeg, double toDeg, int ticks, Color color) {
        if (pivot == null || pivot.getWorld() == null || forward == null) {
            return;
        }
        Vector f = forward.clone().setY(0);
        if (f.lengthSquared() < 1.0E-4) {
            return;
        }
        f.normalize();
        Vector left = new Vector(f.getZ(), 0, -f.getX());
        Fx.sweep(pivot, f, left, color, radius, fromDeg, toDeg, ticks);
        Fx.sweep(pivot.clone().add(0, 0.12, 0), f, left, look.hot, radius * 0.86, fromDeg, toDeg, ticks);
        sound(2, pivot, look.cut, 0.8f, look.cutPitch);
    }

    /** A blow from overhead down in front of the body. */
    public void chop(Location pivot, Vector forward, double radius, int ticks) {
        safe(() -> chop0(pivot, forward, radius, ticks));
    }

    private void chop0(Location pivot, Vector forward, double radius, int ticks) {
        if (pivot == null || pivot.getWorld() == null || forward == null) {
            return;
        }
        Vector f = forward.clone().setY(0);
        if (f.lengthSquared() < 1.0E-4) {
            return;
        }
        f.normalize();
        Fx.sweep(pivot, f, Fx.UP, look.main, radius, 115, -15, ticks);
        Fx.sweep(pivot, f, Fx.UP, look.hot, radius * 0.86, 115, -15, ticks);
        sound(2, pivot, look.cut, 0.8f, look.cutPitch * 0.9f);
    }

    /** A hit lands on a body: a cut opens across it. */
    public void wound(Entity hit, double length) {
        safe(() -> wound0(hit, length));
    }

    private void wound0(Entity hit, double length) {
        if (hit == null || !hit.isValid()) {
            return;
        }
        if (hit instanceof org.bukkit.entity.Player player && de.aetherion.bossengine.combat.Parries.avoided(player)) {
            // Parried or rolled through this tick: the blow never landed, nothing opens.
            return;
        }
        Location at = hit.getLocation().add(0, hit.getHeight() * 0.55, 0);
        Fx.gash(at, look.hot, length, ThreadLocalRandom.current().nextInt(-50, 51), 7);
        Fx.burst(at, look.spark, look.main, 4, 0.22, 0.3, 10);
    }

    /** Something straight and fast went from one spot to another: a ribbon in its wake, a ring where it ends. */
    public void lance(Location from, Location to, double width) {
        safe(() -> lance0(from, to, width));
    }

    private void lance0(Location from, Location to, double width) {
        if (from == null || to == null || from.getWorld() != to.getWorld()) {
            return;
        }
        Fx.trail(from, to, look.hot, width * 0.5, 8);
        Fx.trail(from, to, look.main, width, 12);
    }

    /** One length of the ribbon behind something that flies; call it tick after tick from the last spot to the new. */
    public void ribbon(Location from, Location to, double width) {
        safe(() -> ribbon0(from, to, width));
    }

    private void ribbon0(Location from, Location to, double width) {
        ribbon(from, to, width, look.main);
    }

    public void ribbon(Location from, Location to, double width, Color color) {
        safe(() -> ribbon0(from, to, width, color));
    }

    private void ribbon0(Location from, Location to, double width, Color color) {
        if (from == null || to == null || from.getWorld() != to.getWorld() || from.distanceSquared(to) < 1.0E-4) {
            return;
        }
        Fx.trail(from, to, color, width, 9);
    }

    /* ------------------------------------------------------------------ before and after */

    /** A cast gathers: pieces fall in from a shell to its middle. */
    public void gather(Location core, double radius, int ticks) {
        safe(() -> gather0(core, radius, ticks));
    }

    private void gather0(Location core, double radius, int ticks) {
        gather(core, radius, ticks, look.main);
    }

    public void gather(Location core, double radius, int ticks, Color color) {
        safe(() -> gather0(core, radius, ticks, color));
    }

    private void gather0(Location core, double radius, int ticks, Color color) {
        if (core == null || core.getWorld() == null) {
            return;
        }
        Fx.converge(core, look.spark, color, (int) Math.max(6, Math.min(16, radius * 3)), radius, 0.36, ticks);
    }

    /** What a blow leaves behind: pieces rise off the spot for a while. */
    public void shed(Location at, double spread, int count) {
        safe(() -> shed0(at, spread, count));
    }

    private void shed0(Location at, double spread, int count) {
        shed(at, spread, count, look.main);
    }

    public void shed(Location at, double spread, int count, Color color) {
        safe(() -> shed0(at, spread, count, color));
    }

    private void shed0(Location at, double spread, int count, Color color) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        Fx.rise(at, look.bit, color, count, spread, 0.36, 34);
    }

    /** The boss's seal on a floor or a wall: it runs out from a point and fades. */
    public void seal(Location centre, double from, double to, int ticks) {
        safe(() -> seal0(centre, from, to, ticks));
    }

    private void seal0(Location centre, double from, double to, int ticks) {
        seal(centre, from, to, ticks, look.main);
    }

    public void seal(Location centre, double from, double to, int ticks, Color color) {
        safe(() -> seal0(centre, from, to, ticks, color));
    }

    private void seal0(Location centre, double from, double to, int ticks, Color color) {
        if (centre == null || centre.getWorld() == null) {
            return;
        }
        Fx.seal(centre.clone().add(0, 0.07, 0), look.seal, color, from, to, ticks);
    }

    /** A ring running over the floor (a wave to jump, a pulse). */
    public void pulse(Location centre, double from, double to, int ticks) {
        safe(() -> pulse0(centre, from, to, ticks));
    }

    private void pulse0(Location centre, double from, double to, int ticks) {
        pulse(centre, from, to, ticks, look.main);
    }

    public void pulse(Location centre, double from, double to, int ticks, Color color) {
        safe(() -> pulse0(centre, from, to, ticks, color));
    }

    private void pulse0(Location centre, double from, double to, int ticks, Color color) {
        if (centre == null || centre.getWorld() == null) {
            return;
        }
        Fx.shock(centre.clone().add(0, 0.08, 0), color, from, to, ticks);
    }

    /** The boss's sign over a spot, facing every viewer: a move is named, a guard breaks, a phase turns. */
    public void sign(Location at, double radius, int ticks) {
        safe(() -> sign0(at, radius, ticks));
    }

    private void sign0(Location at, double radius, int ticks) {
        sign(at, radius, ticks, look.main);
    }

    public void sign(Location at, double radius, int ticks, Color color) {
        safe(() -> sign0(at, radius, ticks, color));
    }

    private void sign0(Location at, double radius, int ticks, Color color) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        Fx.stamp(at, look.seal, color, radius, ticks);
    }

    /* ------------------------------------------------------------------ arrival, turning point, end */

    /** The boss stands: its seal runs out under it, the floor answers, pieces are thrown up round it. */
    public void arrival(Location floor, double radius) {
        safe(() -> arrival0(floor, radius));
    }

    private void arrival0(Location floor, double radius) {
        if (floor == null || floor.getWorld() == null) {
            return;
        }
        Location on = floor.clone().add(0, 0.08, 0);
        Fx.seal(on, look.seal, look.main, radius * 0.2, radius * 1.4, 26);
        Fx.shock(on, look.hot, 0.4, radius * 1.8, 14);
        Fx.shock(on, look.main, 0.4, radius * 1.3, 10);
        Fx.crack(on, look.main, radius, 70);
        Fx.fountain(on, look.bit, look.main, 16, 0.44, 0.56, 28);
        Fx.fountain(on, look.spark, look.hot, 10, 0.5, 0.36, 20);
    }

    /** The fight turns: everything falls in on the boss's heart, then its seal breaks out in the new colour. */
    public void turning(Location heart, double radius, Color next) {
        safe(() -> turning0(heart, radius, next));
    }

    private void turning0(Location heart, double radius, Color next) {
        if (heart == null || heart.getWorld() == null) {
            return;
        }
        Fx.converge(heart, look.spark, look.main, 16, radius * 1.6, 0.4, 14);
        Fx.stamp(heart, look.seal, next, radius, 22);
        Fx.stamp(heart, Fx.Mark.POP, look.hot, radius * 0.7, 10);
        Fx.burst(heart, look.bit, next, 18, 0.42, 0.5, 26);
        Fx.shock(heart, new Vector(0, 1, 0), next, 0.5, radius * 2.2, 16);
    }

    /** The boss breaks: one beat of its end (call it at each stage of the death with a growing {@code stage}). */
    public void ending(Location heart, double radius, int stage) {
        safe(() -> ending0(heart, radius, stage));
    }

    private void ending0(Location heart, double radius, int stage) {
        if (heart == null || heart.getWorld() == null) {
            return;
        }
        Color color = stage % 2 == 0 ? look.main : look.deep;
        Fx.stamp(heart, look.seal, color, radius * (0.7 + 0.25 * stage), 14);
        Fx.burst(heart, look.bit, color, 10 + 4 * stage, 0.3 + 0.06 * stage, 0.5, 26);
        Fx.burst(heart, look.spark, look.hot, 8 + 2 * stage, 0.4 + 0.05 * stage, 0.34, 18);
        Fx.rise(heart, look.spark, look.hot, 8, radius, 0.3, 40);
    }

    /* ------------------------------------------------------------------ sound */

    private void sound(int kind, Location at, Sound sound, float volume, float pitch) {
        World world = at.getWorld();
        if (world == null || sound == null || now - lastSound[kind] < 3) {
            return;
        }
        lastSound[kind] = now;
        world.playSound(at, sound, volume, pitch);
    }
}
