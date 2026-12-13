package de.aetherion.bossengine.instance.rite;

import de.aetherion.bossengine.instance.BossInstance;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Hollow Lurker, "What Waits Below". Everything comes from underneath: a pool of dark that follows him, hands and
 * tendrils that come up out of it, and a maw of fangs that snaps shut under whoever he marks. Ink black and sculk
 * cyan; no fire, no gold, no runes.
 *
 * <p>Nothing in this fight is a scaled vanilla block any more and nothing carries a glow outline (Robb: "eine
 * attacke, die iwie so ne umrandung hat ... man sieht die immer, auch unter der erde"). The pool, the fangs, the
 * hands and the tendrils are modelled props ({@code bossforge/props.py}, set {@code lurker}); the ground a blow
 * lands on is marked flat on the floor ({@link Fx.Zone}).
 */
final class LurkerKit extends RiteKit {

    private static final Color CYAN = Color.fromRGB(40, 214, 204);
    private static final Color PALE = Color.fromRGB(160, 250, 244);
    private static final Color INK = Color.fromRGB(10, 18, 22);
    private static final Color DEEP = Color.fromRGB(18, 70, 76);
    private static final double MAW = 1.8;
    /** Radius of the pool prop at size 1, in blocks. */
    private static final float POOL_UNIT = 0.625f;

    private final List<Player> marked = new ArrayList<>();
    private final List<Maw> maws = new ArrayList<>();
    private Location lastTrail;
    private int puddles;
    private Follow pool;

    LurkerKit(BossInstance instance) {
        super(instance);
    }

    /* ================================================================== look */

    @Override
    protected void dress(LivingEntity boss) {
        if (pool == null) {
            // the dark he stands in goes where he goes
            pool = wearProp(boss.getLocation(), "lurker/pool", Stage.v(0, 0.03, 0), new Quaternionf(), 1.7f, 4);
        }
    }

    /** Its signature opens maws under the marked: it reaches for them, then its hands snap shut. */
    @Override
    protected String windupMove() {
        return "reach";
    }

    @Override
    protected String strikeMove() {
        return "snap";
    }

    @Override
    protected String deathMove() {
        return "seized";
    }

    @Override
    protected int deathMoveTicks(int duration) {
        return 16;
    }

    @Override
    protected void ambient(LivingEntity boss, int age) {
        Location feet = boss.getLocation();
        if (pool != null) {
            pool.spin = Stage.yaw(age * 0.02);
        }
        if (age % 12 == 0) {
            Fx.rise(feet.clone().add(0, 0.2, 0), Fx.Bit.MOTE, age % 24 == 0 ? CYAN : DEEP, 1, 0.9, 0.35, 26);
        }
        if (age % 70 == 0 && !near(boss, 18).isEmpty()) {
            Stage.sound(feet, Sound.ENTITY_WARDEN_HEARTBEAT, 0.6f, 0.75f);
        }
        if (age % 10 == 0 && (lastTrail == null || lastTrail.getWorld() != feet.getWorld()
                || lastTrail.distanceSquared(feet) > 0.8)) {
            lastTrail = feet.clone();
            dropPuddle(Stage.ground(feet));
        }
    }

    /** The dark stays a moment where he walked: a small puddle of it that draws back over three seconds. */
    private void dropPuddle(Location at) {
        if (puddles > 7) {
            return;
        }
        double yaw = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        float size = (float) ThreadLocalRandom.current().nextDouble(0.9, 1.5);
        Vector3f c = Stage.v(0, 0.015, 0);
        ItemDisplay d = stage.prop(at, "lurker/pool", Stage.prop("lurker/pool", c, Stage.yaw(yaw), 0.05f), 3);
        if (d == null) {
            return;
        }
        puddles++;
        stage.play(new Stage.Anim() {
            @Override
            public boolean tick(int t) {
                if (t == 2) {
                    Stage.push(d, Stage.prop("lurker/pool", c, Stage.yaw(yaw + 0.5), size), 8);
                } else if (t == 16) {
                    Stage.push(d, Stage.prop("lurker/pool", c, Stage.yaw(yaw + 2.2), 0.02f), 48);
                }
                return t >= 66;
            }

            @Override
            public void end() {
                stage.remove(d);
                puddles--;
            }
        });
    }

    /* ================================================================== the rite at the altar */

    /**
     * Ten seconds in which the dark finds the altar. The floor goes black round the vial and the black spreads,
     * beating like a heart; tendrils of sculk grow up along its rim, one after the other; then a hand comes up out
     * of the middle and feels about for whoever called, and a second one. They go under again the moment before
     * the thing they belong to starts to climb.
     */
    static Stage.Anim rite(Stage stage, Location altar, int total) {
        Location floor = Stage.ground(altar);
        Pool pool = new Pool(stage, floor, 0.8, total + 80);
        List<Tendril> tendrils = new ArrayList<>();
        Hand[] hands = new Hand[2];
        return new Stage.Anim() {
            @Override
            public boolean tick(int t) {
                double u = t / (double) total;
                if (t == 1) {
                    stage.play(pool);
                    Stage.sound(floor, Sound.BLOCK_SCULK_SPREAD, 1.4f, 0.5f);
                    Stage.sound(floor, Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, 1.2f, 0.6f);
                }
                if (t == (int) (total * 0.18)) {
                    pool.resize(2.0, 30);
                    Stage.sound(floor, Sound.BLOCK_SCULK_SPREAD, 1.2f, 0.7f);
                }
                if (t == (int) (total * 0.42)) {
                    pool.resize(3.4, 36);
                    Stage.sound(floor, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.1f, 0.6f);
                }
                // the heart under the floor: slow at first, then as fast as the caller's own
                int beat = u < 0.4 ? 30 : u < 0.75 ? 20 : 10;
                if (t % beat == 0 && t <= total) {
                    Stage.sound(floor, Sound.ENTITY_WARDEN_HEARTBEAT, 1.1f, (float) (0.6 + u * 0.4));
                    Fx.shock(floor.clone().add(0, 0.05, 0), u < 0.75 ? DEEP : CYAN, pool.radius() * 0.3, pool.radius() * 1.05, 9);
                }
                if (t % 9 == 0 && t <= total) {
                    Fx.rise(floor.clone().add(0, 0.15, 0), Fx.Bit.MOTE, CYAN, 2, pool.radius() * 0.6, 0.4, 30);
                }
                for (int i = 0; i < 6; i++) {
                    if (t == (int) (total * (0.3 + i * 0.07))) {
                        double a = Math.PI * 2 * i / 6 + 0.3;
                        Tendril tendril = new Tendril(stage, floor.clone().add(Math.cos(a) * 3.0, 0, Math.sin(a) * 3.0), a, 1.5f);
                        tendrils.add(tendril);
                        stage.play(tendril);
                    }
                }
                for (int i = 0; i < 2; i++) {
                    int rise = (int) (total * (i == 0 ? 0.55 : 0.7));
                    if (t == rise) {
                        hands[i] = new Hand(stage, floor.clone().add(i == 0 ? -0.5 : 0.9, 0, i == 0 ? 0.2 : -0.6), 2.0f - i * 0.3f);
                        hands[i].pose(-2.9f, i * 2.0, 0.0, 0);
                        Stage.sound(floor, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 1.4f, 0.6f + i * 0.2f);
                        Fx.fountain(hands[i].at.clone().add(0, 0.1, 0), Fx.Bit.MOTE, CYAN, 8, 0.16, 0.4, 14);
                    }
                    if (hands[i] != null && t > rise && t < (int) (total * 0.9)) {
                        int s = t - rise;
                        if (s == 2) {
                            hands[i].pose(-0.5f, i * 2.0, 0.1, 16);
                        } else if (s > 18 && s % 12 == 0) {
                            // it feels about: turns, leans out over the rim, turns again
                            hands[i].pose(-0.5f, i * 2.0 + Math.sin(s * 0.13) * 1.4, 0.15 + 0.25 * Math.abs(Math.sin(s * 0.21)), 12);
                            Stage.sound(floor, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 0.9f, 0.8f);
                        }
                    }
                    if (hands[i] != null && t == (int) (total * 0.9)) {
                        hands[i].pose(-3.2f, i * 2.0, 0.0, 10);
                    }
                }
                if (t == (int) (total * 0.9)) {
                    Stage.sound(floor, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 1.1f, 0.55f);
                    Fx.shock(floor.clone().add(0, 0.06, 0), PALE, 0.5, 4.2, 10);
                }
                return false;
            }

            @Override
            public void end() {
                for (Hand hand : hands) {
                    if (hand != null) {
                        hand.remove();
                    }
                }
            }
        };
    }

    /* ================================================================== arrival: it hauls itself out of the dark */

    /** How far under its pool it waits: only its hands reach out of the floor. */
    private static final double DEPTH = 3.0;

    private Pool arrivalPool;
    private final List<Tendril> arrivalTendrils = new ArrayList<>();

    /** Night falls over its pool, and midnight once the dark rises. */
    @Override
    protected long skyHour(boolean late) {
        return late ? 18_000L : 14_600L;
    }

    @Override
    protected int arrivalTicks() {
        return 84;
    }

    /**
     * The floor is black. Two hands come up out of the pool and grope around; they find the rim, slam down on
     * it, and it hauls itself out. Only when it stands do its eyes open, and then the blade comes up.
     */
    @Override
    protected void arrivalStart(LivingEntity boss, Location at) {
        de.aetherion.core.api.Vfx.own(at, "boss.lurker.arrive", 2.5f, 1.0f);
        boolean staged = RitePrelude.take(at);
        if (modelled()) {
            bodySink(-DEPTH);
            bodyHide("eyes", true);
        } else {
            place(boss, at.clone().add(0, -2.8, 0));
        }
        Location floor = Stage.ground(at);
        for (Player p : near(boss, 22)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 90, 0, false, false, false));
        }
        Stage.sound(floor, Sound.BLOCK_SCULK_SPREAD, 1.4f, 0.5f);
        Stage.sound(floor, Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, 1.2f, 0.6f);
        // the set the rite left: the pool at its full width, six tendrils on its rim (grown here if nobody held a rite)
        arrivalPool = new Pool(stage, floor, staged ? 3.4 : 0.6, 400);
        stage.play(arrivalPool);
        if (!staged) {
            arrivalPool.resize(3.4, 18);
        }
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.3;
            Tendril tendril = new Tendril(stage, floor.clone().add(Math.cos(a) * 3.0, 0, Math.sin(a) * 3.0), a, 1.5f);
            tendril.delay = staged ? 0 : 3 + i * 5;
            tendril.grown = staged;
            arrivalTendrils.add(tendril);
            stage.play(tendril);
        }
        Fx.crack(floor.clone().add(0, 0.04, 0), DEEP, 5.6, 84);
    }

    @Override
    protected void arrivalTick(LivingEntity boss, Location at, int t) {
        Location floor = Stage.ground(at);
        if (t == 6) {
            // the hands first: 26 ticks of groping, then they come down on the rim
            move("emerge", 62);
        }
        if (t == 12) {
            Stage.sound(floor, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 1.3f, 0.55f);
            Fx.stamp(floor.clone().add(0, 1.4, 0), Fx.Mark.POP, PALE, 1.4, 12);
        }
        if (t >= 8 && t < 30 && t % 6 == 2) {
            Stage.sound(floor, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 1.4f, 0.6f + t * 0.01f);
            Fx.rise(floor.clone().add(0, 0.3, 0), Fx.Bit.MOTE, CYAN, 3, 0.9, 0.4, 18);
        }
        if (t == 32) {
            Location feet = bodyFeet(boss);
            for (int side = -1; side <= 1; side += 2) {
                Location hand = Stage.ground(bodyPoint(feet, side * 1.1, 0.3, 1.2));
                Fx.burst(hand.clone().add(0, 0.2, 0), Fx.Bit.SHARD, DEEP, 7, 0.22, 0.4, 14);
                Fx.shock(hand.clone().add(0, 0.05, 0), CYAN, 0.2, 1.4, 6);
                Stage.sound(hand, Sound.ENTITY_WARDEN_STEP, 1.8f, 0.5f);
            }
            Stage.sound(floor, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.4f, 0.6f);
            Fx.shock(floor.clone().add(0, 0.12, 0), CYAN, 1.0, 4.4, 10);
            cracks(floor, 8, 6.0, 64);
        }
        if (t == 33) {
            Stage.sound(floor, Sound.ENTITY_WARDEN_EMERGE, 1.2f, 0.9f);
        }
        if (t >= 33 && t <= 56) {
            double u = Stage.ease((t - 33) / 23.0);
            if (modelled()) {
                bodySink(-DEPTH * (1.0 - u));
            } else {
                place(boss, at.clone().add(0, -2.8 * (1.0 - u), 0));
            }
            if (t % 3 == 0) {
                // the dark runs off it as it comes up
                Fx.fountain(floor.clone().add(0, 0.2, 0), Fx.Bit.MOTE, t % 6 == 0 ? CYAN : DEEP, 5, 0.2, 0.45, 16);
            }
        }
        if (t == 58) {
            bodySink(0.0);
            if (!modelled()) {
                place(boss, at);
            }
            // it stands; now it looks at you
            bodyHide("eyes", false);
            bodyFlash(8);
            Location head = modelPoint(boss, "head", 0.9);
            Fx.stamp(head, Fx.Mark.SHOCK, PALE, 1.6, 10);
            Stage.sound(at, Sound.ENTITY_WARDEN_ROAR, 1.2f, 1.15f);
            Fx.shock(floor.clone().add(0, 0.14, 0), PALE, 1.0, 6.0, 12);
            for (Tendril tendril : arrivalTendrils) {
                tendril.bow();
            }
        }
        if (t == 66) {
            move("hoist", 12);
            Stage.sound(at, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.0f, 1.4f);
        }
        if (t == 79) {
            Location blade = modelPoint(boss, "weapon", 1.2);
            Fx.gash(blade, CYAN, 2.6, 62f, 9);
            Fx.burst(blade, Fx.Bit.MOTE, PALE, 8, 0.18, 0.4, 14);
            Stage.sound(blade, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.2f, 1.3f);
        }
    }

    @Override
    protected void arrivalEnd(LivingEntity boss, Location at) {
        bodySink(0.0);
        bodyHide("eyes", false);
        titleCard(boss, "&8&lHollow Lurker", "What Waits Below", "Was unten wartet");
        Location floor = Stage.ground(at);
        Stage.sound(at, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.2f, 0.6f);
        Stage.sound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.9f, 0.7f);
        Fx.shock(floor.clone().add(0, 0.15, 0), CYAN, 1.5, 8.0, 16);
        // the set draws back into the pool he carries from here on
        for (Tendril tendril : arrivalTendrils) {
            tendril.sink(18);
        }
        arrivalTendrils.clear();
        if (arrivalPool != null) {
            arrivalPool.close(24);
            arrivalPool = null;
        }
    }

    /** The blade comes down out of the air into a scream, arms wide. */
    @Override
    protected void arrived(LivingEntity boss) {
        move("roar", 44);
    }

    /* ================================================================== The Maw */

    @Override
    protected int cooldown(boolean late) {
        return late ? 190 : 260;
    }

    @Override
    protected int begin(LivingEntity boss, List<Player> near, boolean late) {
        marked.clear();
        maws.clear();
        List<Player> pool = new ArrayList<>(near);
        Collections.shuffle(pool);
        for (int i = 0; i < Math.min(late ? 4 : 2, pool.size()); i++) {
            Player p = pool.get(i);
            marked.add(p);
            Maw maw = new Maw(Stage.ground(p.getLocation()), 22);
            maws.add(maw);
            stage.play(maw);
        }
        Location at = boss.getLocation();
        Stage.sound(at, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 1.0f, 0.5f);
        Stage.sound(at, Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, 1.0f, 0.8f);
        cue(marked, "&3The Maw &7· get off the dark", "&3Der Schlund &7· runter vom Dunkel");
        return 22;
    }

    @Override
    protected void charge(LivingEntity boss, int left, boolean late) {
        if (left % 4 != 0) {
            return;
        }
        Location heart = modelPoint(boss, "heart", 0.6);
        for (Player p : marked) {
            if (!p.isValid() || p.getWorld() != heart.getWorld()) {
                continue;
            }
            // the dark tugs at whoever it marked: light drains off them toward the thing that marked them
            Fx.home(p.getLocation().add(0, 0.9, 0), () -> heart, Fx.Bit.MOTE, CYAN, 2, 0.35, 14);
        }
    }

    @Override
    protected void flash(LivingEntity boss) {
        for (Maw maw : maws) {
            maw.flash();
        }
        Stage.sound(boss.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, 1.9f);
    }

    @Override
    protected void strike(LivingEntity boss, boolean late) {
        if (!maws.isEmpty()) {
            de.aetherion.core.api.Vfx.own(maws.get(0).centre, "boss.lurker.maw", 2.5f, 1.0f);
        }
        for (Maw maw : maws) {
            maw.snap();
            for (Player p : hitCircle(boss, maw.centre, MAW, late ? 24 : 20, 0.0)) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 1, false, false, true));
                Fx.gash(p.getLocation().add(0, 1.0, 0), CYAN, 1.8, 90f, 8);
            }
        }
        marked.clear();
    }

    @Override
    protected void cancelMove() {
        for (Maw maw : maws) {
            maw.abort();
        }
        maws.clear();
        marked.clear();
    }

    /**
     * The dark opens under a foot: a pool with a slow swirl in it and a cyan rim (the ground the blow lands on),
     * eight fangs waiting under it. Their tips break the surface half a second before, the whole mark turns white
     * for the last beat, and then they come up through whoever still stands there and close over the middle.
     */
    private final class Maw implements Stage.Anim {
        final Location centre;
        final int windup;
        final List<ItemDisplay> fangs = new ArrayList<>();
        ItemDisplay pool;
        Fx.Zone zone;
        int snapAt = -1;
        int t;
        boolean dead;

        Maw(Location centre, int windup) {
            this.centre = centre.clone();
            this.windup = windup;
        }

        void flash() {
            if (zone != null) {
                zone.flash();
            }
            for (ItemDisplay d : fangs) {
                Stage.glow(d, WHITE);
            }
        }

        /** They come up through whoever still stands there (called by the strike, after this tick's own step). */
        void snap() {
            snapAt = t;
            if (zone != null) {
                zone.end();
            }
            pose(0f, 0.3f, 2);
            Stage.sound(centre, Sound.ENTITY_EVOKER_FANGS_ATTACK, 1.4f, 0.55f);
            Stage.sound(centre, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 0.8f, 1.1f);
            Fx.shock(centre.clone().add(0, 0.08, 0), CYAN, MAW * 0.4, MAW * 1.5, 7);
            Fx.burst(centre.clone().add(0, 0.3, 0), Fx.Bit.SHARD, DEEP, 12, 0.3, 0.45, 16);
        }

        void abort() {
            dead = true;
        }

        @Override
        public boolean tick(int tick) {
            t = tick;
            if (dead) {
                return true;
            }
            if (tick == 1) {
                pool = stage.prop(centre, "lurker/pool", poolFrame(0.1f, 0f), 2);
                zone = Fx.zone(centre.clone().add(0, 0.05, 0), MAW, CYAN);
                for (int i = 0; i < 8; i++) {
                    fangs.add(stage.prop(centre, "lurker/fang", fang(i, -2.4f, 0f, 1.5f), 6));
                }
                return false;
            }
            if (tick == 2) {
                Stage.push(pool, poolFrame((float) (MAW * 1.12 / POOL_UNIT), 0.9f), windup);
            }
            if (snapAt < 0) {
                zone.tick();
                if (tick == windup - 10) {
                    // the tips break the surface: last chance to read it
                    pose(-1.45f, 0.1f, 6);
                    Stage.sound(centre, Sound.BLOCK_SCULK_CHARGE, 1.0f, 0.6f);
                    Fx.rise(centre.clone().add(0, 0.1, 0), Fx.Bit.MOTE, CYAN, 6, MAW * 0.7, 0.35, 12);
                }
                return tick > windup + 30;
            }
            int s = tick - snapAt;
            if (s == 3) {
                // they close over the middle
                pose(0.1f, 0.85f, 2);
                Stage.sound(centre, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.3f, 0.6f);
                Fx.stamp(centre.clone().add(0, 1.5, 0), Fx.Mark.POP, PALE, 1.2, 8);
                Fx.fountain(centre.clone().add(0, 0.4, 0), Fx.Bit.MOTE, PALE, 10, 0.24, 0.4, 16);
            } else if (s == 10) {
                pose(-2.6f, 0.5f, 8);
                Stage.push(pool, poolFrame(0.05f, 2.4f), 10);
            } else if (s >= 20) {
                return true;
            }
            return false;
        }

        private org.joml.Matrix4f poolFrame(float size, float yaw) {
            return Stage.prop("lurker/pool", Stage.v(0, 0.02, 0), Stage.yaw(yaw), size);
        }

        /** A fang on the rim: {@code sink} blocks under the floor, {@code lean} radians in over the middle. */
        private org.joml.Matrix4f fang(int i, float sink, float lean, float size) {
            double a = Math.PI * 2 * i / 8 + 0.2;
            return Stage.prop("lurker/fang", Stage.v(Math.cos(a) * (MAW - 0.15), sink, Math.sin(a) * (MAW - 0.15)),
                    inward(a, lean), size);
        }

        private void pose(float sink, float lean, int interp) {
            for (int i = 0; i < fangs.size(); i++) {
                Stage.push(fangs.get(i), fang(i, sink, lean, 1.5f), interp);
            }
        }

        @Override
        public void end() {
            if (zone != null) {
                zone.end();
            }
            stage.remove(pool);
            for (ItemDisplay d : fangs) {
                stage.remove(d);
            }
            fangs.clear();
        }
    }

    /** A prop on a rim at angle {@code a}, turned to face the middle and tipped {@code lean} radians toward it. */
    private static Quaternionf inward(double a, double lean) {
        return new Quaternionf().rotateY((float) Math.atan2(-Math.cos(a), -Math.sin(a))).rotateX((float) lean);
    }

    /* ================================================================== RING_BURST: teeth run out through the floor */

    @Override
    public void ringPreview(Location centre, double step, int waves, int windupTicks) {
        Location floor = Stage.ground(centre).add(0, 0.05, 0);
        Stage.sound(floor, Sound.BLOCK_SCULK_SENSOR_CLICKING, 1.0f, 0.6f);
        Stage.sound(floor, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.6f, 0.75f);
        // every ring the echo will run along, drawn faint on the floor until its wave has passed
        for (int i = 1; i <= waves; i++) {
            Fx.Ring ring = Fx.disc(floor, Fx.Mark.RING, DEEP, i * step * 0.6);
            ring.pose(i * step, 0, 170, 6);
            int gone = windupTicks + (i - 1) * 6;
            stage.play(new Stage.Anim() {
                @Override
                public boolean tick(int t) {
                    if (t == Math.max(1, gone - FLASH)) {
                        ring.tint(WHITE);
                    }
                    return t >= gone;
                }

                @Override
                public void end() {
                    ring.end();
                }
            });
        }
    }

    @Override
    public void ringWave(Location centre, double radius, int index, boolean last) {
        if (index == 0) {
            de.aetherion.core.api.Vfx.own(centre, "boss.lurker.teeth", 2.5f, 1.0f);
        }
        Location floor = Stage.ground(centre);
        Fx.shock(floor.clone().add(0, 0.08, 0), PALE, Math.max(0.2, radius - 1.0), radius + 0.6, 5);
        // a row of small fangs breaks the floor along the ring and is gone again
        int count = Math.min(26, Math.max(8, (int) Math.round(Math.PI * 2 * radius / 1.5)));
        List<ItemDisplay> row = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count + index * 0.4;
            Location spot = floor.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            Quaternionf q = inward(a + Math.PI, 0.25);
            ItemDisplay d = stage.prop(spot, "lurker/fang", Stage.prop("lurker/fang", Stage.v(0, -1.0, 0), q, 0.75f), 8);
            row.add(d);
            Stage.push(d, Stage.prop("lurker/fang", Stage.v(0, -0.1, 0), q, 0.75f), 2);
        }
        stage.play(new Stage.Anim() {
            @Override
            public boolean tick(int t) {
                if (t == 5) {
                    for (int i = 0; i < row.size(); i++) {
                        double a = Math.PI * 2 * i / row.size() + index * 0.4;
                        Stage.push(row.get(i), Stage.prop("lurker/fang", Stage.v(0, -1.1, 0), inward(a + Math.PI, 0.25), 0.75f), 5);
                    }
                }
                return t >= 11;
            }

            @Override
            public void end() {
                for (ItemDisplay d : row) {
                    stage.remove(d);
                }
            }
        });
        Stage.sound(floor, Sound.BLOCK_SCULK_SENSOR_CLICKING_STOP, 1.0f, 0.5f + index * 0.12f);
        Stage.sound(floor, Sound.ENTITY_EVOKER_FANGS_ATTACK, 0.7f, 0.9f + index * 0.1f);
        if (last) {
            Fx.shock(floor.clone().add(0, 0.1, 0), CYAN, radius, radius + 2.5, 8);
            Stage.sound(floor, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.6f, 1.3f);
        }
    }

    @Override
    public void slam(Location centre, double radius) {
        Location floor = Stage.ground(centre);
        Fx.burst(floor.clone().add(0, 0.3, 0), Fx.Bit.SHARD, DEEP, 14, 0.3, 0.45, 16);
        Fx.shock(floor.clone().add(0, 0.08, 0), CYAN, radius * 0.3, radius, 8);
        Fx.crack(floor.clone().add(0, 0.04, 0), INK, radius, 40);
        Stage.sound(floor, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.0f, 0.8f);
    }

    @Override
    public void meteor(Location ground) {
        Fx.fountain(ground.clone().add(0, 0.3, 0), Fx.Bit.MOTE, CYAN, 8, 0.2, 0.4, 14);
        Fx.shock(ground.clone().add(0, 0.08, 0), CYAN, 0.3, 1.6, 7);
    }

    /* ================================================================== frenzy: the dark rises */

    /** It curls round itself, small, and then opens to its whole height. */
    @Override
    protected String turnMove() {
        return "unfurl";
    }

    @Override
    protected int turnMoveTicks() {
        return 56;
    }

    private final List<Tendril> frenzyTendrils = new ArrayList<>();
    private final List<Hand> frenzyHands = new ArrayList<>();
    private Pool frenzyPool;

    @Override
    public void transitionStart(Location at) {
        de.aetherion.core.api.Vfx.own(at, "boss.lurker.frenzy", 2.5f, 1.0f);
        Location floor = Stage.ground(at);
        LivingEntity boss = instance.getEntity();
        if (boss != null) {
            for (Player p : near(boss, 24)) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 90, 0, false, false, false));
            }
        }
        Stage.sound(floor, Sound.ENTITY_WARDEN_EMERGE, 1.0f, 0.7f);
        Stage.sound(floor, Sound.BLOCK_SCULK_SPREAD, 1.4f, 0.45f);
        frenzyPool = new Pool(stage, floor, 1.2, 9999);
        stage.play(frenzyPool);
        frenzyPool.resize(5.6, 24);
        frenzyTendrils.clear();
        frenzyHands.clear();
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.3;
            Tendril tendril = new Tendril(stage, floor.clone().add(Math.cos(a) * 4.4, 0, Math.sin(a) * 4.4), a, 2.0f);
            tendril.delay = 4 + i * 5;
            tendril.shriek = true;
            frenzyTendrils.add(tendril);
            stage.play(tendril);
        }
        // and between them the hands of whatever else is down there
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 + 1.0;
            Hand hand = new Hand(stage, floor.clone().add(Math.cos(a) * 2.6, 0, Math.sin(a) * 2.6), 1.5f);
            hand.yaw = Math.atan2(-Math.cos(a), -Math.sin(a)) + Math.PI;
            hand.pose(-2.4f, hand.yaw, 0.0, 0);
            frenzyHands.add(hand);
        }
    }

    @Override
    public void transitionTick(Location at, int tick, int duration) {
        double t = tick / (double) Math.max(1, duration);
        Location floor = Stage.ground(at);
        for (int i = 0; i < frenzyHands.size(); i++) {
            Hand hand = frenzyHands.get(i);
            int s = tick - (10 + i * 6);
            if (s == 0) {
                hand.pose(-0.5f, hand.yaw, 0.2, 10);
                Stage.sound(hand.at, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 1.0f, 0.7f + i * 0.08f);
            } else if (s > 10 && s % 10 == 0 && tick < duration - 12) {
                // they clutch at the air, out over the rim and back
                hand.pose(-0.4f, hand.yaw + Math.sin(s * 0.17 + i) * 0.5, 0.25 + 0.3 * Math.abs(Math.sin(s * 0.11 + i)), 10);
            }
        }
        if (tick % 6 == 0) {
            Fx.shock(floor.clone().add(0, 0.07, 0), tick % 12 == 0 ? CYAN : DEEP, 5.6 - t * 4.2, 5.8 - t * 4.2, 6);
            Fx.rise(floor.clone().add(0, 0.2, 0), Fx.Bit.MOTE, CYAN, 3, 3.0, 0.4, 24);
        }
        int beat = t < 0.5 ? 16 : t < 0.8 ? 10 : 5;
        if (tick % beat == 0) {
            Stage.sound(floor, Sound.ENTITY_WARDEN_HEARTBEAT, 1.1f, 0.6f + (float) t * 0.4f);
        }
    }

    @Override
    public void transitionEnd(Location at) {
        Location floor = Stage.ground(at);
        for (Tendril tendril : frenzyTendrils) {
            tendril.burst();
        }
        frenzyTendrils.clear();
        for (Hand hand : frenzyHands) {
            hand.pose(-3.0f, hand.yaw, 0.0, 8);
            stage.play(t -> {
                if (t >= 10) {
                    hand.remove();
                    return true;
                }
                return false;
            });
        }
        frenzyHands.clear();
        if (frenzyPool != null) {
            frenzyPool.close(8);
            frenzyPool = null;
        }
        Stage.sound(floor, Sound.ENTITY_WARDEN_ROAR, 1.2f, 0.75f);
        Fx.shock(floor.clone().add(0, 0.1, 0), PALE, 1.0, 6.5, 10);
        Fx.shock(floor.clone().add(0, 0.14, 0), CYAN, 0.5, 4.5, 14);
        Fx.crack(floor.clone().add(0, 0.04, 0), INK, 5.0, 50);
    }

    /* ================================================================== death: its own dark takes it back */

    private final List<Hand> deathHands = new ArrayList<>();
    private final List<ItemDisplay> deathFangs = new ArrayList<>();
    private Location deathAt;
    private Pool deathPool;

    /** The pulls that drag it under: the tick each starts, and how deep it has it afterwards. */
    private static final int[] PULL_AT = {26, 46, 68};
    private static final double[] PULL_TO = {-0.7, -1.5, -3.4};

    /**
     * It is not allowed to die up here. The pool opens under it, four hands come up round it and take hold, and
     * they pull: once, and it tears an arm free and claws at the floor; twice, and the light is torn out of its
     * chest and goes up; a third time, and it is gone but for one hand. Then the fangs close over the place, the
     * pool winds shut, and the light it lost comes down again and goes under after it.
     */
    @Override
    protected void deathStart(Location core, LivingEntity body) {
        de.aetherion.core.api.Vfx.own(core, "boss.lurker.death", 2.5f, 1.0f);
        deathAt = Stage.ground(body != null ? body.getLocation() : core);
        pool = null;        // the pool he carried went with everything else he wore; the one that takes him opens here
        deathPool = new Pool(stage, deathAt, 1.4, 9999);
        stage.play(deathPool);
        deathPool.resize(3.4, 14);
        Stage.sound(deathAt, Sound.ENTITY_WARDEN_DEATH, 1.2f, 0.7f);
        Stage.sound(deathAt, Sound.BLOCK_SCULK_SPREAD, 1.3f, 0.5f);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI * 2 * i / 4 + 0.6;
            Hand hand = new Hand(stage, deathAt.clone().add(Math.cos(a) * 1.25, 0, Math.sin(a) * 1.25), 1.9f);
            hand.yaw = Math.atan2(-Math.cos(a), -Math.sin(a));
            hand.pose(-3.0f, hand.yaw, 0.0, 0);
            deathHands.add(hand);
        }
        for (int i = 0; i < 10; i++) {
            deathFangs.add(stage.prop(deathAt, "lurker/fang", deathFang(i, -3.6f, 0f), 6));
        }
    }

    @Override
    protected void deathTick(Location core, LivingEntity body, int tick, int duration, double startScale) {
        if (deathAt == null) {
            return;
        }
        Location heart = body != null ? modelPoint(body, "heart", 0.6) : core;
        if (tick % 10 == 0 && tick < 96) {
            Stage.sound(deathAt, Sound.ENTITY_WARDEN_HEARTBEAT, 0.9f, 0.8f - tick * 0.004f);
        }
        if (tick % 5 == 0 && tick < 90) {
            Fx.rise(deathAt.clone().add(0, 0.2, 0), Fx.Bit.MOTE, tick % 10 == 0 ? CYAN : DEEP, 3, 2.4, 0.4, 22);
        }
        // the hands come up round it, one after the other, and close on it
        for (int i = 0; i < deathHands.size(); i++) {
            Hand hand = deathHands.get(i);
            int s = tick - (6 + i * 3);
            if (s == 0) {
                hand.pose(-0.2f, hand.yaw, 0.1, 6);
                Stage.sound(hand.at, Sound.ENTITY_WARDEN_TENDRIL_CLICKS, 1.2f, 0.6f + i * 0.1f);
                Fx.fountain(hand.at.clone().add(0, 0.1, 0), Fx.Bit.MOTE, CYAN, 6, 0.18, 0.4, 14);
            } else if (s == 7) {
                hand.pose(-0.1f, hand.yaw, 0.62, 3);
            }
        }
        if (tick == 16) {
            // held: the blade goes out of its hand
            bodyShed("blade", 10);
            Stage.sound(deathAt, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.2f, 0.7f);
            Fx.shock(deathAt.clone().add(0, 0.08, 0), CYAN, 0.4, 3.0, 8);
        }
        for (int i = 0; i < PULL_AT.length; i++) {
            int s = tick - PULL_AT[i];
            double from = i == 0 ? 0.0 : PULL_TO[i - 1];
            if (s == 0) {
                Stage.sound(deathAt, Sound.ENTITY_WARDEN_HURT, 1.2f, 0.7f - i * 0.1f);
                Stage.sound(deathAt, Sound.BLOCK_SCULK_CHARGE, 1.2f, 0.5f);
                Fx.shock(deathAt.clone().add(0, 0.08, 0), PALE, 0.6, 3.6, 7);
                cracks(deathAt, 6, 3.6, 30);
                for (Hand hand : deathHands) {
                    hand.pose((float) (-0.1 + PULL_TO[i] * 0.8), hand.yaw, 0.62, 7);
                }
            }
            if (s >= 0 && s <= 7) {
                bodySink(from + (PULL_TO[i] - from) * Stage.easeIn(s / 7.0));
            }
        }
        if (tick == 32) {
            // it tears an arm free and claws at the floor
            move("claw", 16);
            Stage.sound(deathAt, Sound.ENTITY_WARDEN_ANGRY, 1.0f, 0.6f);
        }
        if (tick >= 34 && tick < 46 && tick % 4 == 0 && body != null) {
            Location claw = Stage.ground(bodyPoint(bodyFeet(body), tick % 8 == 0 ? 0.7 : -0.7, 0.3, 1.5));
            Fx.gash(claw.clone().add(0, 0.12, 0), INK, 1.4, 0f, 14);
            Fx.burst(claw.clone().add(0, 0.2, 0), Fx.Bit.SHARD, DEEP, 3, 0.16, 0.35, 10);
            Stage.sound(claw, Sound.ENTITY_WARDEN_STEP, 1.0f, 1.4f);
        }
        if (tick == 54) {
            // the light is torn out of its chest and goes up
            move("seized", 8);
            bodyHide("core", true);
            bodyHide("eyes", true);
            Location sky = heart.clone().add(0, 9, 0);
            Fx.stamp(heart, Fx.Mark.POP, PALE, 1.4, 10);
            Fx.home(heart, () -> sky, Fx.Bit.MOTE, PALE, 16, 0.5, 26);
            Fx.gash(heart, PALE, 2.2, 90f, 8);
            Stage.sound(deathAt, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 1.2f, 0.5f);
            Stage.sound(deathAt, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.0f, 0.6f);
        }
        if (tick == 66) {
            move("lastgrasp", 8);
        }
        if (tick == 78) {
            // gone. The fangs close over the place.
            bodyGone();
            for (Hand hand : deathHands) {
                hand.remove();
            }
            deathHands.clear();
            deathFangPose(0.2f, 0.2f, 3);
            Stage.sound(deathAt, Sound.ENTITY_EVOKER_FANGS_ATTACK, 1.5f, 0.5f);
            Fx.shock(deathAt.clone().add(0, 0.1, 0), CYAN, 1.0, 6.0, 12);
            Fx.burst(deathAt.clone().add(0, 0.5, 0), Fx.Bit.SHARD, DEEP, 16, 0.34, 0.5, 18);
        }
        if (tick == 82) {
            deathFangPose(0.3f, 1.0f, 3);
            Stage.sound(deathAt, Sound.BLOCK_SCULK_CATALYST_BLOOM, 1.4f, 0.5f);
            Fx.stamp(deathAt.clone().add(0, 2.2, 0), Fx.Mark.SHOCK, PALE, 1.8, 10);
        }
        if (tick == 94) {
            deathFangPose(-3.8f, 0.8f, 12);
            if (deathPool != null) {
                deathPool.resize(0.9, 16);
            }
        }
        if (tick == 100) {
            // what it lost comes down again and goes under after it
            Location low = deathAt.clone().add(0, 0.25, 0);
            Fx.converge(low, Fx.Bit.MOTE, PALE, 18, 5.0, 0.5, 14);
            Stage.sound(deathAt, Sound.ENTITY_WARDEN_HEARTBEAT, 1.2f, 0.5f);
        }
        if (tick == 114) {
            if (deathPool != null) {
                deathPool.close(8);
                deathPool = null;
            }
            Fx.shock(deathAt.clone().add(0, 0.08, 0), PALE, 0.2, 2.4, 8);
            Stage.sound(deathAt, Sound.BLOCK_SCULK_SHRIEKER_BREAK, 1.2f, 0.6f);
        }
    }

    private org.joml.Matrix4f deathFang(int i, float sink, float lean) {
        double a = Math.PI * 2 * i / 10;
        return Stage.prop("lurker/fang", Stage.v(Math.cos(a) * 2.4, sink, Math.sin(a) * 2.4), inward(a, lean), 2.3f);
    }

    private void deathFangPose(float sink, float lean, int interp) {
        for (int i = 0; i < deathFangs.size(); i++) {
            Stage.push(deathFangs.get(i), deathFang(i, sink, lean), interp);
        }
    }

    /* ================================================================== shared pieces of this kit */

    /**
     * A pool of dark: the modelled sheet, turning slowly, with a swirl of light wound into it. It grows and shrinks
     * on {@link #resize}, and winds shut on {@link #close}.
     */
    static final class Pool implements Stage.Anim {
        private final Stage stage;
        private final Location at;
        private final int life;
        private ItemDisplay sheet;
        private Fx.Ring swirl;
        private double from;
        private double to;
        private int resizeAt;
        private int resizeTicks = 1;
        private int closeAt = -1;
        private int closeTicks;
        private int t;

        Pool(Stage stage, Location at, double radius, int life) {
            this.stage = stage;
            this.at = at.clone();
            this.from = radius;
            this.to = radius;
            this.life = life;
        }

        void resize(double radius, int ticks) {
            from = radius();
            to = radius;
            resizeAt = t;
            resizeTicks = Math.max(1, ticks);
        }

        void close(int ticks) {
            resize(0.05, ticks);
            closeAt = t;
            closeTicks = ticks;
        }

        double radius() {
            return from + (to - from) * Stage.ease((t - resizeAt) / (double) resizeTicks);
        }

        private org.joml.Matrix4f frame(int ahead) {
            double u = Stage.ease((t + ahead - resizeAt) / (double) resizeTicks);
            float r = (float) ((from + (to - from) * u) / POOL_UNIT);
            return Stage.prop("lurker/pool", Stage.v(0, 0.012, 0), Stage.yaw((t + ahead) * 0.012), r);
        }

        @Override
        public boolean tick(int tick) {
            t = tick;
            if (tick == 1) {
                sheet = stage.prop(at, "lurker/pool", frame(0), 3);
            }
            if (tick % 4 == 1) {
                Stage.push(sheet, frame(4), 4);
            }
            if (tick % 150 == 1) {
                if (swirl != null) {
                    swirl.end();
                }
                swirl = Fx.disc(at.clone().add(0, 0.05, 0), Fx.Mark.SWIRL, CYAN, Math.max(0.2, radius() * 0.9));
            }
            if (tick % 5 == 0 && swirl != null) {
                swirl.pose(Math.max(0.1, (from + (to - from) * Stage.ease((t + 5 - resizeAt) / (double) resizeTicks)) * 0.9),
                        -tick * 0.03, 150, 5);
            }
            if (closeAt >= 0) {
                return tick - closeAt >= closeTicks + 1;
            }
            return tick >= life;
        }

        @Override
        public void end() {
            stage.remove(sheet);
            if (swirl != null) {
                swirl.end();
            }
        }
    }

    /** A tendril of sculk on the rim of a pool: it grows up out of the floor, sways, and goes under or bursts. */
    static final class Tendril implements Stage.Anim {
        private final Stage stage;
        private final Location at;
        private final double angle;
        private final float size;
        private ItemDisplay d;
        int delay;
        boolean grown;
        boolean shriek;
        private int sinkAt = -1;
        private int sinkTicks;
        private int bowAt = -1;
        private boolean burst;
        private int t;

        Tendril(Stage stage, Location at, double angle, float size) {
            this.stage = stage;
            this.at = at.clone();
            this.angle = angle;
            this.size = size;
        }

        void sink(int ticks) {
            sinkAt = t;
            sinkTicks = ticks;
            Stage.push(d, frame(-1.5f * size, 0.0), ticks);
        }

        /** They all lean in toward the thing that has just stood up among them. */
        void bow() {
            bowAt = t;
            Stage.push(d, frame(0f, 0.55), 5);
        }

        void burst() {
            burst = true;
            if (d != null) {
                Location top = at.clone().add(0, 1.3 * size, 0);
                Fx.burst(top, Fx.Bit.SPORE, CYAN, 6, 0.24, 0.45, 16);
                Fx.burst(at.clone().add(0, 0.6 * size, 0), Fx.Bit.SHARD, DEEP, 6, 0.26, 0.4, 14);
                Stage.sound(at, Sound.BLOCK_SCULK_SHRIEKER_BREAK, 0.9f, 0.8f);
            }
        }

        private org.joml.Matrix4f frame(float sink, double lean) {
            return Stage.prop("lurker/tendril", Stage.v(0, sink, 0), inward(angle, lean), size);
        }

        @Override
        public boolean tick(int tick) {
            t = tick;
            if (burst) {
                return true;
            }
            if (tick == 1) {
                d = stage.prop(at, "lurker/tendril", frame(grown ? 0f : -1.5f * size, 0.0), 8);
            }
            if (!grown && tick == Math.max(2, delay)) {
                grown = true;
                Stage.push(d, frame(0f, 0.0), 8);
                Stage.sound(at, Sound.BLOCK_SCULK_SHRIEKER_PLACE, 1.0f, 0.6f);
                Fx.fountain(at.clone().add(0, 0.15, 0), Fx.Bit.SHARD, DEEP, 5, 0.18, 0.35, 12);
            }
            if (shriek && tick == delay + 14) {
                Fx.stamp(at.clone().add(0, 1.4 * size, 0), Fx.Mark.POP, PALE, 0.9, 10);
                Stage.sound(at, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.9f, 0.6f + delay * 0.01f);
            }
            if (sinkAt >= 0) {
                return tick - sinkAt > sinkTicks;
            }
            if (grown && tick > delay + 10 && tick % 12 == 0 && (bowAt < 0 || tick - bowAt > 14)) {
                // it sways
                Stage.push(d, frame(0f, 0.12 * Math.sin(tick * 0.09 + angle * 3)), 12);
            }
            return false;
        }

        @Override
        public void end() {
            stage.remove(d);
        }
    }

    /** A hand out of the pool: {@link #pose} puts it somewhere between under the floor and standing out of it. */
    static final class Hand {
        private final Stage stage;
        final Location at;
        private final float size;
        private final ItemDisplay d;
        double yaw;

        Hand(Stage stage, Location at, float size) {
            this.stage = stage;
            this.at = at.clone();
            this.size = size;
            this.d = stage.prop(at, "lurker/hand", null, 5);
        }

        /** {@code sink} blocks under the floor (at size 1), turned to {@code yaw}, tipped {@code lean} radians forward. */
        void pose(float sink, double yaw, double lean, int interp) {
            Stage.push(d, Stage.prop("lurker/hand", Stage.v(0, sink * size * 0.5f, 0),
                    new Quaternionf().rotateY((float) yaw).rotateX((float) lean), size), interp);
        }

        void remove() {
            stage.remove(d);
        }
    }
}
