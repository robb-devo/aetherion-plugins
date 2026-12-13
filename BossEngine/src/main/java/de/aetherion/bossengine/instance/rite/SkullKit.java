package de.aetherion.bossengine.instance.rite;

import de.aetherion.bossengine.body.BossBody;
import de.aetherion.bossengine.combat.BossHits;
import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.bossengine.util.AttributeUtil;
import de.aetherion.core.api.Vfx;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Skuldugery, "The Ash Archer": a Sun Guard who ran and kept burning. Char, ember, ash and bone, and one weapon:
 * his bow. Everything he does is a shot of that bow, drawn the way an archer draws it (the string hand on the
 * string of the bow part that shows: strung, half drawn, full drawn), and every arrow in the fight is his own
 * modelled ash arrow: the ones he shoots at you, the ones that rain, the ones that ring him when the fight turns,
 * the ones his guard shoot, and the last one, which comes back down for him.
 *
 * <p>Robb: "einige attacken, wirken alt. ebenso auch, sein intro und tod ... SO ein krass animierter boss, und
 * stumpfe vanilla riesen pfeile, passt einfach nich ... wieso, schießt er nich mit quasi der gleichen animation,
 * wie der spieler, sollte er seinen bogen nutzen ?" So: no vanilla arrow, no arrow sprite, no log, campfire or bone
 * item anywhere in his fight; the pyre, the bones, the ash and his badge are models of his own set.
 */
final class SkullKit extends RiteKit {

    private static final Color EMBER = Color.fromRGB(255, 118, 28);
    private static final Color HOT = Color.fromRGB(255, 217, 138);
    private static final Color SOOT = Color.fromRGB(70, 64, 60);
    private static final Color ASHEN = Color.fromRGB(133, 117, 103);
    private static final Color SUN = Color.fromRGB(255, 206, 90);
    private static final double SCORCH = 2.2;
    private static final String ARROW = "skull/arrow";
    private static final Vector3f FORWARD = new Vector3f(0, 0, 1);
    /** From an arrow's own origin to its point, in blocks at size 1. */
    private static final float TIP = 23f / 32f;
    /** The arrow on his own bow, the ones that rain, the ones of his guard. */
    private static final float SHOT_SIZE = 1.25f;
    private static final float RAIN_SIZE = 2.0f;
    private static final float GUARD_SIZE = 0.8f;
    private static final float PYRE = 2.4f;
    /** What his arrows fall and fly by, in blocks a tick squared. */
    private static final double ARROW_GRAVITY = 0.02;
    private static final int MAX_STUCK = 16;

    private final List<ItemDisplay> stuck = new ArrayList<>();
    private final Set<UUID> mustered = new HashSet<>();
    private boolean raining;
    private boolean turning;
    private boolean dead;
    private boolean drawing;
    /** What his own last arrow hit with: his guard's arrows hit with a third of it. */
    private double arrowPower = 12.0;
    private double arrowSpeed = 1.6;

    SkullKit(BossInstance instance) {
        super(instance);
    }

    /** An archer: he keeps his distance and circles while his arrows do the work. */
    @Override
    protected double holdRange() {
        return 9.0;
    }

    /* ================================================================== look */

    /** Only for the mob without its modelled body (bodies switched off): the Sun Guard's burnt leathers. */
    @Override
    protected void dress(LivingEntity boss) {
        EntityEquipment eq = boss.getEquipment();
        if (eq != null) {
            eq.setChestplate(guard(Material.LEATHER_CHESTPLATE, TrimPattern.SENTRY));
            eq.setBoots(guard(Material.LEATHER_BOOTS, TrimPattern.SENTRY));
            eq.setChestplateDropChance(0f);
            eq.setBootsDropChance(0f);
        }
    }

    private static ItemStack guard(Material material, TrimPattern pattern) {
        ItemStack stack = new ItemStack(material);
        if (stack.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.fromRGB(0x2B2420));
            stack.setItemMeta(meta);
        }
        if (stack.getItemMeta() instanceof ArmorMeta meta) {
            meta.setTrim(new ArmorTrim(TrimMaterial.GOLD, pattern));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /** The ember in his chest never quite goes out: sparks climb off it, ash falls off him as he moves. */
    @Override
    protected void ambient(LivingEntity boss, int age) {
        if (age % 7 == 0) {
            Fx.rise(modelPoint(boss, "heart", 0.65), Fx.Bit.EMBER, EMBER, 1, 0.18, 0.3, 22);
        }
        if (age % 11 == 0) {
            Location mid = boss.getLocation().add(0, boss.getHeight() * 0.5, 0);
            Fx.drift(mid, Fx.Bit.MOTE, ASHEN, 2, 0.5, new Vector(0, -0.02, 0), 0.3, 26);
        }
        if (age % 5 == 0) {
            muster(boss);
        }
    }

    /** The sun is down and the sky still burns; it is nearly dark once he lights his ring. */
    @Override
    protected long skyHour(boolean late) {
        return late ? 13_500L : 12_800L;
    }

    /* ================================================================== arrows */

    private static Vector3f v(Vector vector) {
        return new Vector3f((float) vector.getX(), (float) vector.getY(), (float) vector.getZ());
    }

    /** The frame of an arrow whose point is at {@code tip} (measured from its display) and that points along {@code dir}. */
    private static Matrix4f arrow(Vector3f tip, Vector3f dir, float size) {
        Vector3f d = new Vector3f(dir);
        if (d.lengthSquared() < 1.0e-8f) {
            d.set(0, -1, 0);
        }
        d.normalize();
        Quaternionf rot = new Quaternionf().rotationTo(FORWARD, d);
        return Stage.prop(ARROW, new Vector3f(tip).sub(new Vector3f(d).mul(TIP * size)), rot, size);
    }

    /** The frame of an arrow stuck where it struck: a hand of its point in the ground. */
    private static Matrix4f stuck(Vector3f hit, Vector3f dir, float size) {
        Vector3f d = new Vector3f(dir).normalize();
        return arrow(new Vector3f(hit).add(new Vector3f(d).mul(0.22f * size)), d, size);
    }

    /**
     * An arrow out of the sky. It is there high up, comes down along its own line in {@code fall} ticks and stays
     * where it struck, its point in the ground and burning, until {@code stay} runs out; then the ground takes it.
     */
    private static final class Fall implements Stage.Anim {
        private final Stage stage;
        private final Location ground;
        private final Vector3f from;
        private final Vector3f dir;
        private final float size;
        private final int delay;
        private final int fall;
        private final int stay;
        Runnable onLand;
        private ItemDisplay arrow;

        Fall(Stage stage, Location ground, Vector3f from, float size, int delay, int fall, int stay) {
            this.stage = stage;
            this.ground = Stage.level(ground);
            this.from = new Vector3f(from);
            this.dir = new Vector3f(from).negate().normalize();
            this.size = size;
            this.delay = delay;
            this.fall = Math.max(2, fall);
            this.stay = Math.max(0, stay);
        }

        private Location along(double share) {
            return ground.clone().add(from.x * share, from.y * share, from.z * share);
        }

        @Override
        public boolean tick(int t) {
            int k = t - delay;
            if (k < 1) {
                return false;
            }
            if (k == 1) {
                arrow = stage.prop(ground, ARROW, SkullKit.arrow(from, dir, size), 15);
                return false;
            }
            if (!Stage.alive(arrow)) {
                return true;
            }
            if (k == 2) {
                Stage.push(arrow, SkullKit.stuck(new Vector3f(), dir, size), fall);
                Stage.sound(along(0.4), Sound.ENTITY_ARROW_SHOOT, 1.3f, 0.5f);
            }
            if (k >= 2 && k < 2 + fall) {
                double a = 1.0 - (k - 2) / (double) fall;
                double b = 1.0 - (k - 1) / (double) fall;
                Fx.trail(along(a), along(b), EMBER, 0.14 * size, 6);
            }
            if (k == 2 + fall) {
                Location spot = ground.clone().add(0, 0.06, 0);
                if (stay > 0) {
                    Vfx.flame(spot, EMBER, 0.42 * size, Math.min(stay, 240));
                }
                Vfx.chips(spot.clone().add(0, 0.12, 0), Stage.floor(ground), 4, 0.22);
                Fx.burst(spot.clone().add(0, 0.2, 0), Fx.Bit.EMBER, EMBER, 4, 0.14, 0.3, 12);
                Stage.sound(ground, Sound.ENTITY_ARROW_HIT, 1.1f, 0.55f);
                if (onLand != null) {
                    onLand.run();
                }
            }
            if (k == 2 + fall + stay) {
                Stage.push(arrow, SkullKit.arrow(new Vector3f(dir).mul(1.3f * size), dir, size * 0.85f), 12);
                Fx.rise(ground.clone().add(0, 0.3, 0), Fx.Bit.MOTE, SOOT, 3, 0.25, 0.3, 16);
            }
            return k >= 2 + fall + stay + 12;
        }

        @Override
        public void end() {
            stage.remove(arrow);
        }
    }

    /** An arrow that flew into a wall or the floor stays there a while, burning, before it crumbles. */
    private void stick(Location hit, Vector heading, float size, int stay) {
        Vector3f d = v(heading);
        if (d.lengthSquared() < 1.0e-6f) {
            d.set(0, -1, 0);
        }
        d.normalize();
        Location at = Stage.level(hit);
        ItemDisplay arrow = stage.prop(at, ARROW, stuck(new Vector3f(), d, size), 15);
        if (arrow == null) {
            return;
        }
        stuck.add(arrow);
        while (stuck.size() > MAX_STUCK) {
            stage.remove(stuck.remove(0));
        }
        Vfx.flame(at.clone().add(0, 0.05, 0), EMBER, 0.36 * size, stay);
        Stage.sound(at, Sound.ENTITY_ARROW_HIT, 1.0f, 0.6f);
        Vector3f gone = new Vector3f(d).mul(1.3f * size);
        stage.play(new Stage.Anim() {
            @Override
            public boolean tick(int t) {
                if (!Stage.alive(arrow)) {
                    return true;
                }
                if (t == stay) {
                    Stage.push(arrow, SkullKit.arrow(gone, d, size * 0.85f), 10);
                    Fx.rise(at.clone().add(0, 0.3, 0), Fx.Bit.MOTE, SOOT, 2, 0.2, 0.3, 14);
                }
                return t >= stay + 10;
            }

            @Override
            public void end() {
                stuck.remove(arrow);
                stage.remove(arrow);
            }
        });
    }

    /* ================================================================== the bow */

    /** Whoever draws a bow in this fight: he himself, or one of his guard in the same charred bones. */
    private abstract static class Archer {
        abstract LivingEntity mob();

        /** 0: strung, 1: half drawn, 2: full drawn. */
        abstract void bow(int look);

        abstract void play(String move, int ticks);

        abstract void face(float yaw);

        abstract Location bowHand();

        abstract float arrowSize();

        abstract boolean busy();

        abstract void drawing(boolean on);
    }

    private final Archer self = new Archer() {
        @Override
        LivingEntity mob() {
            return instance.getEntity();
        }

        @Override
        void bow(int look) {
            SkullKit.this.bow(look);
        }

        @Override
        void play(String move, int ticks) {
            move(move, ticks);
        }

        @Override
        void face(float yaw) {
            bodyFace(yaw);
        }

        @Override
        Location bowHand() {
            LivingEntity boss = instance.getEntity();
            return boss == null ? null : modelPoint(boss, "weapon", 0.8);
        }

        @Override
        float arrowSize() {
            return SHOT_SIZE;
        }

        @Override
        boolean busy() {
            return dead || raining || turning || isArriving();
        }

        @Override
        void drawing(boolean on) {
            drawing = on;
        }
    };

    /** The three looks of his bow: only one of them shows. */
    private void bow(int look) {
        bodyHide("bow", look != 0);
        bodyHide("drawn_half", look != 1);
        bodyHide("drawn_full", look != 2);
    }

    private void noBow() {
        bodyHide("bow", true);
        bodyHide("drawn", true);
    }

    private static float yawTo(Location from, Location to) {
        return (float) Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
    }

    /**
     * A shot as an archer makes it and as a player sees their own: the hand takes the string, the bow comes up as
     * it is drawn (strung, half, full: the three looks of the bow), a breath at full draw, and the arrow leaves the
     * string as the model it is, on its own arc, with an ember ribbon behind it.
     */
    private final class Draw implements Stage.Anim {
        private final Archer who;
        private final LivingEntity target;
        private final int ticks;
        private final double power;
        private final double speed;

        Draw(Archer who, LivingEntity target, int ticks, double power, double speed) {
            this.who = who;
            this.target = target;
            this.ticks = Math.max(6, ticks);
            this.power = power;
            this.speed = speed;
            who.drawing(true);
        }

        @Override
        public boolean tick(int t) {
            LivingEntity mob = who.mob();
            if (mob == null || !mob.isValid() || mob.isDead() || who.busy() || !target.isValid() || target.isDead()
                    || target.getWorld() != mob.getWorld()) {
                return true;
            }
            Location feet = mob.getLocation();
            who.face(yawTo(feet, target.getLocation()));
            if (t == 1) {
                who.play("draw", ticks);
                Stage.sound(feet, Sound.ITEM_CROSSBOW_LOADING_START, 0.9f, 0.7f);
            }
            int half = (int) Math.round(ticks * 0.46);
            int full = (int) Math.round(ticks * 0.8);
            who.bow(t >= full ? 2 : t >= half ? 1 : 0);
            if (t == half) {
                Stage.sound(feet, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 0.9f, 0.8f);
            }
            if (t < ticks) {
                return false;
            }
            who.bow(0);
            who.play("loose", 12);
            Location from = who.bowHand();
            if (from != null) {
                loose(mob, from, target, who.arrowSize(), power, speed);
            }
            return true;
        }

        @Override
        public void end() {
            who.drawing(false);
            if (!who.busy()) {
                who.bow(0);
            }
        }
    }

    /** The arrow leaves the bow: aimed at where the target stands now, a touch high for the way it will drop. */
    private void loose(LivingEntity shooter, Location from, LivingEntity target, float size, double power, double speed) {
        de.aetherion.core.api.Vfx.own(from, "boss.skull.draw", 1.4f, 1.0f);
        Vector aim = target.getLocation().add(0, target.getHeight() * 0.55, 0).toVector().subtract(from.toVector());
        double distance = aim.length();
        if (distance < 0.3) {
            return;
        }
        double flight = distance / speed;
        Vector velocity = aim.multiply(speed / distance).add(new Vector(0, 0.5 * ARROW_GRAVITY * flight, 0));
        Shot shot = new Shot(stage, from, velocity, ARROW, size);
        shot.gravity = ARROW_GRAVITY;
        shot.drag = 1.0;
        shot.reach = 0.7;
        shot.tail = EMBER;
        shot.tailWidth = 0.13 * size;
        shot.life = 60;
        shot.onHit = (player, at) -> {
            BossHits.hurt(player, shooter, power);
            player.setFireTicks(Math.max(player.getFireTicks(), 100));
            Fx.stamp(at, Fx.Mark.POP, EMBER, 0.8, 8);
            Fx.burst(at, Fx.Bit.EMBER, EMBER, 6, 0.18, 0.35, 12);
            Stage.sound(at, Sound.ENTITY_ARROW_HIT, 1.0f, 0.8f);
            Stage.sound(at, Sound.ITEM_FIRECHARGE_USE, 0.6f, 1.3f);
        };
        shot.onLand = at -> stick(at, shot.heading(), size, 60);
        stage.play(shot);
        Fx.burst(from, Fx.Bit.EMBER, EMBER, 3, 0.1, 0.28, 8);
        Stage.sound(from, Sound.ENTITY_SKELETON_SHOOT, 1.2f, 0.9f);
        Stage.sound(from, Sound.ENTITY_ARROW_SHOOT, 1.0f, 0.7f);
    }

    /**
     * ARROW_SHOT: never a vanilla arrow. He draws on the target and looses his own; a call that comes while he is
     * still drawing, or while a bigger shot has his bow, is not a second arrow.
     */
    @Override
    public boolean fires(LivingEntity boss, LivingEntity target, double power, double knockback, double speed) {
        arrowPower = power;
        arrowSpeed = Math.max(1.0, speed * 0.8);
        if (!drawing && !self.busy() && target != null) {
            stage.play(new Draw(self, target, late() ? 9 : 12, power, arrowSpeed));
        }
        return true;
    }

    @Override
    public void shot(Location from, Vector direction, Entity projectile) {
        // His arrow is a model of the kit (fires); a vanilla one never leaves his bow.
    }

    /* ================================================================== the pyre: rite and arrival */

    /**
     * The deserter's pyre and the four arrows that mark its place: what the rite at the altar builds, and what his
     * arrival takes over in the state the rite left it. Logs, fire, arrows and ash are his own models.
     */
    private static final class PyreSet {
        /** Each log of the stack: x, y, z in the pyre model's pixels, quarter turns, share of length and thickness. */
        private static final float[][] LOGS = {
                {0, 0, -8.5f, 0, 1f, 1f}, {0, 0, 8.5f, 0, 1f, 1f}, {-8.5f, 5, 0, 1, 1f, 1f}, {8.5f, 5, 0, 1, 1f, 1f},
                {0, 10, -5.75f, 0, 0.8f, 0.9f}, {0, 10, 5.75f, 0, 0.8f, 0.9f}};
        private static final double RING = 3.4;
        private static final float MARK = 1.5f;

        private final Stage stage;
        private final Location floor;
        private final ItemDisplay[] logs = new ItemDisplay[LOGS.length];
        private final ItemDisplay[] arrows = new ItemDisplay[4];
        private ItemDisplay pyre;
        private ItemDisplay ash;
        private boolean lit;
        private boolean down;

        PyreSet(Stage stage, Location floor) {
            this.stage = stage;
            this.floor = Stage.level(floor);
        }

        private static Matrix4f logFrame(int i) {
            float[] l = LOGS[i];
            float u = PYRE / 32f;
            return Stage.prop("skull/log", Stage.v(l[0] * u, l[1] * u, l[2] * u), Stage.yaw(l[3] * Math.PI / 2),
                    PYRE * l[4], PYRE * l[5], PYRE * l[5]);
        }

        /** A log comes down out of the dusk onto the stack. */
        void log(int i) {
            if (logs[i] != null || lit) {
                return;
            }
            double a = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
            Matrix4f high = logFrame(i).translateLocal((float) (Math.cos(a) * 5.0), 9f, (float) (Math.sin(a) * 5.0));
            ItemDisplay log = stage.prop(floor, "skull/log", high, -1);
            logs[i] = log;
            stage.play(t -> {
                if (t == 2) {
                    Stage.push(log, logFrame(i), 7);
                }
                if (t == 9) {
                    Location here = floor.clone().add(0, 0.2 + LOGS[i][1] * PYRE / 32.0, 0);
                    Stage.sound(here, Sound.BLOCK_WOOD_PLACE, 1.2f, 0.55f);
                    Stage.sound(here, Sound.BLOCK_WOOD_FALL, 0.9f, 0.6f);
                    Fx.burst(here, Fx.Bit.MOTE, ASHEN, 4, 0.12, 0.3, 14);
                }
                return t >= 9;
            });
        }

        private Vector3f spot(int i) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            return Stage.v(Math.cos(a) * RING, 0, Math.sin(a) * RING);
        }

        /** Point down and a little inward: the vanes lean out, away from the fire. */
        private Vector3f lean(int i) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            return new Vector3f((float) (-Math.cos(a) * 0.22), -1f, (float) (-Math.sin(a) * 0.22)).normalize();
        }

        Location arrowAt(int i) {
            Vector3f at = spot(i);
            return floor.clone().add(at.x, 0.06, at.z);
        }

        /** One of the four arrows that mark the place: out of the sky, or simply there (the arrival's own set). */
        void arrow(int i, boolean falls) {
            if (arrows[i] != null) {
                return;
            }
            Vector3f at = spot(i);
            Vector3f d = lean(i);
            Matrix4f rest = SkullKit.stuck(at, d, MARK);
            Location here = arrowAt(i);
            if (!falls) {
                arrows[i] = stage.prop(floor, ARROW, rest, 15);
                return;
            }
            Vector3f high = new Vector3f(at).sub(new Vector3f(d).mul(15f));
            ItemDisplay arrow = stage.prop(floor, ARROW, SkullKit.arrow(high, d, MARK), 15);
            arrows[i] = arrow;
            stage.play(t -> {
                if (t == 2) {
                    Stage.push(arrow, rest, 4);
                    Stage.sound(here.clone().add(0, 6, 0), Sound.ENTITY_ARROW_SHOOT, 1.4f, 0.5f);
                }
                if (t >= 2 && t < 6) {
                    double a = 15.0 * (1.0 - (t - 2) / 4.0);
                    double b = 15.0 * (1.0 - (t - 1) / 4.0);
                    Fx.trail(here.clone().add(-d.x * a, -d.y * a, -d.z * a), here.clone().add(-d.x * b, -d.y * b, -d.z * b),
                            EMBER, 0.2, 6);
                }
                if (t == 6) {
                    Vfx.chips(here.clone().add(0, 0.12, 0), Stage.floor(floor), 5, 0.25);
                    Fx.shock(here, EMBER, 0.2, 1.5, 7);
                    Stage.sound(here, Sound.ENTITY_ARROW_HIT, 1.2f, 0.5f);
                    Stage.sound(here, Sound.ITEM_FIRECHARGE_USE, 0.8f, 0.9f);
                }
                return t >= 6;
            });
        }

        /** The arrow leaves its place for his hand: it flies to {@code to} and is gone there. */
        void take(int i, Location to) {
            ItemDisplay arrow = arrows[i];
            arrows[i] = null;
            if (!Stage.alive(arrow)) {
                return;
            }
            Vector3f at = Stage.offset(floor, to);
            Vector3f d = new Vector3f(at).sub(spot(i));
            Stage.push(arrow, SkullKit.arrow(at, d, MARK * 0.7f), 4);
            Location from = arrowAt(i);
            stage.play(t -> {
                if (t == 1) {
                    Fx.trail(from.clone().add(0, 0.8, 0), to, EMBER, 0.14, 8);
                    Stage.sound(from, Sound.ENTITY_ARROW_SHOOT, 0.8f, 1.3f);
                }
                if (t >= 5) {
                    stage.remove(arrow);
                    return true;
                }
                return false;
            });
        }

        /** The whole stack and its four arrows at once, as the rite leaves them (an arrival without a rite). */
        void whole(boolean burning) {
            for (int i = 0; i < arrows.length; i++) {
                arrow(i, false);
            }
            if (burning) {
                light();
            } else {
                for (int i = 0; i < logs.length; i++) {
                    if (logs[i] == null) {
                        logs[i] = stage.prop(floor, "skull/log", logFrame(i), -1);
                    }
                }
            }
        }

        /** The stack catches: from here on it is the burning pyre. */
        void light() {
            if (lit) {
                return;
            }
            lit = true;
            for (int i = 0; i < logs.length; i++) {
                stage.remove(logs[i]);
                logs[i] = null;
            }
            pyre = stage.prop(floor, "skull/pyre", Stage.prop("skull/pyre", new Vector3f(), new Quaternionf(), PYRE), 15);
        }

        /** Once a tick while it burns: the fire on the stack (as high as {@code heat}) and on the arrows around it. */
        void burn(int t, double heat) {
            if (!lit || down) {
                return;
            }
            if (t % 16 == 0) {
                Vfx.flame(floor.clone().add(0, 0.5, 0), EMBER, 1.1 + heat * 1.3, 18);
                Vfx.flame(floor.clone().add(0.45, 0.4, -0.3), HOT, 0.6 + heat * 0.7, 18);
            }
            if (t % 5 == 0) {
                Fx.rise(floor.clone().add(0, 1.0, 0), Fx.Bit.EMBER, EMBER, 1 + (int) (heat * 2), 0.5, 0.32, 26);
            }
            if (t % 9 == 0) {
                Fx.rise(floor.clone().add(0, 1.6, 0), Fx.Bit.MOTE, SOOT, 1, 0.5, 0.4, 30);
            }
            if (t % 30 == 0) {
                Stage.sound(floor, Sound.BLOCK_CAMPFIRE_CRACKLE, 1.6f, 0.7f);
                Stage.sound(floor, Sound.BLOCK_FIRE_AMBIENT, 1.0f, 0.6f + (float) heat * 0.4f);
            }
            if (t % 40 == 0) {
                for (int i = 0; i < arrows.length; i++) {
                    if (Stage.alive(arrows[i])) {
                        Vfx.flame(arrowAt(i), EMBER, 0.55, 42);
                    }
                }
            }
        }

        /** The fire has given back what it held: the stack falls in on itself and is a mound of ash. */
        void collapse() {
            if (down) {
                return;
            }
            down = true;
            if (Stage.alive(pyre)) {
                Stage.push(pyre, Stage.prop("skull/pyre", Stage.v(0, -0.05, 0), new Quaternionf(), PYRE * 1.08f, PYRE * 0.12f,
                        PYRE * 1.08f), 8);
            }
            ash = stage.prop(floor, "skull/ash", Stage.prop("skull/ash", new Vector3f(), Stage.yaw(0.6), 0.2f), -1);
            Stage.push(ash, Stage.prop("skull/ash", new Vector3f(), Stage.yaw(0.6), 2.7f), 8);
            Fx.burst(floor.clone().add(0, 0.6, 0), Fx.Bit.MOTE, ASHEN, 12, 0.22, 0.4, 22);
            Fx.burst(floor.clone().add(0, 0.5, 0), Fx.Bit.EMBER, EMBER, 8, 0.2, 0.32, 18);
            Fx.shock(floor.clone().add(0, 0.06, 0), SOOT, 0.6, 4.2, 10);
            Stage.sound(floor, Sound.BLOCK_WOOD_BREAK, 1.3f, 0.5f);
            Stage.sound(floor, Sound.BLOCK_FIRE_EXTINGUISH, 0.9f, 0.6f);
        }

        /** What is left sinks into the ground over {@code ticks}, then it is gone. */
        void sink(int ticks) {
            if (Stage.alive(ash)) {
                Stage.push(ash, Stage.prop("skull/ash", Stage.v(0, -0.7, 0), Stage.yaw(0.6), 2.7f), ticks);
            }
            if (Stage.alive(pyre)) {
                Stage.push(pyre, Stage.gone(Stage.v(0, -0.2, 0)), ticks);
            }
            for (ItemDisplay arrow : arrows) {
                if (Stage.alive(arrow)) {
                    Stage.push(arrow, Stage.gone(Stage.v(0, -0.4, 0)), ticks);
                }
            }
            ItemDisplay[] all = {pyre, ash, arrows[0], arrows[1], arrows[2], arrows[3]};
            stage.play(t -> {
                if (t < ticks + 1) {
                    return false;
                }
                for (ItemDisplay d : all) {
                    stage.remove(d);
                }
                return true;
            });
        }

        void clear() {
            for (ItemDisplay d : logs) {
                stage.remove(d);
            }
            for (ItemDisplay d : arrows) {
                stage.remove(d);
            }
            stage.remove(pyre);
            stage.remove(ash);
        }
    }

    /**
     * The rite at the altar, before he is there. Charred logs come down out of the dusk and stack themselves; four
     * of his arrows fall around the stack and stand burning; a fifth goes into the wood and it catches. Then his
     * bones come up out of the ground around it, one after the other, and go into the fire. It burns higher with
     * every one of them until the arrival takes it over.
     */
    static Stage.Anim rite(Stage stage, Location altar, int total) {
        Location floor = Stage.ground(altar);
        PyreSet set = new PyreSet(stage, floor);
        int logStep = Math.max(4, (int) (total * 0.04));
        int arrowsAt = (int) (total * 0.32);
        int arrowStep = Math.max(5, (int) (total * 0.05));
        int lightAt = (int) (total * 0.55);
        int bonesAt = (int) (total * 0.62);
        int boneStep = Math.max(4, (int) (total * 0.035));
        return new Stage.Anim() {
            private int fed;

            @Override
            public boolean tick(int t) {
                if (t == 1) {
                    Stage.sound(floor, Sound.ENTITY_SKELETON_AMBIENT, 1.4f, 0.5f);
                    Stage.sound(floor, Sound.BLOCK_FIRE_EXTINGUISH, 0.8f, 0.5f);
                    Fx.shock(floor.clone().add(0, 0.06, 0), SOOT, 0.4, 3.6, 12);
                }
                for (int i = 0; i < 6; i++) {
                    if (t == 6 + i * logStep) {
                        set.log(i);
                    }
                }
                for (int i = 0; i < 4; i++) {
                    if (t == arrowsAt + i * arrowStep) {
                        set.arrow(i, true);
                        Vfx.flame(set.arrowAt(i), EMBER, 0.55, 46);
                    }
                }
                if (t == lightAt - 7) {
                    Fall last = new Fall(stage, floor.clone().add(0, 0.5, 0), Stage.v(0.8, 15, -0.6), 1.5f, 0, 5, 0);
                    last.onLand = () -> {
                        set.light();
                        Fx.shock(floor.clone().add(0, 0.06, 0), EMBER, 0.4, 4.0, 10);
                        Vfx.burst(floor.clone().add(0, 0.8, 0), EMBER, 2.2, 10);
                        Fx.burst(floor.clone().add(0, 0.7, 0), Fx.Bit.EMBER, HOT, 12, 0.26, 0.34, 18);
                        Stage.sound(floor, Sound.ITEM_FIRECHARGE_USE, 1.5f, 0.6f);
                        Stage.sound(floor, Sound.ENTITY_BLAZE_SHOOT, 1.0f, 0.5f);
                    };
                    stage.play(last);
                }
                if (t >= bonesAt && t <= total && fed < 8 && (t - bonesAt) % boneStep == 0) {
                    feed(stage, floor, fed++);
                }
                double heat = Math.max(0.0, Math.min(1.0, (t - lightAt) / (double) Math.max(1, total - lightAt)));
                set.burn(t, heat * (0.3 + 0.7 * fed / 8.0));
                if (t > total * 0.86 && t <= total && t % 12 == 0) {
                    Stage.sound(floor, Sound.ENTITY_WARDEN_HEARTBEAT, 2.0f, 0.7f + (float) heat * 0.4f);
                    Fx.shock(floor.clone().add(0, 0.06, 0), EMBER, 0.6, 3.2 + heat * 2.0, 9);
                }
                if (t == total) {
                    Vfx.burst(floor.clone().add(0, 1.2, 0), HOT, 3.0, 10);
                    Stage.sound(floor, Sound.ENTITY_BLAZE_AMBIENT, 1.4f, 0.5f);
                }
                if (t > total && t % 4 == 0) {
                    // he is late: the fire holds its breath, high and bright
                    Fx.rise(floor.clone().add(0, 1.2, 0), Fx.Bit.EMBER, HOT, 1, 0.5, 0.34, 20);
                }
                return false;
            }

            @Override
            public void end() {
                set.clear();
            }
        };
    }

    /** A bone of his comes up out of the ground near the stack, stands a breath, and goes into the fire. */
    private static void feed(Stage stage, Location floor, int index) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double a = index * 2.4 + rng.nextDouble(-0.3, 0.3);
        double r = 2.4 + (index % 3) * 0.7;
        Vector3f stand = Stage.v(Math.cos(a) * r, 0, Math.sin(a) * r);
        Quaternionf turn = Stage.yaw(rng.nextDouble(Math.PI * 2));
        ItemDisplay bone = stage.prop(floor, "skull/bone", Stage.prop("skull/bone", new Vector3f(stand).add(0, -0.9f, 0), turn, 1.5f), -1);
        Location here = floor.clone().add(stand.x, 0.1, stand.z);
        stage.play(t -> {
            if (!Stage.alive(bone)) {
                return true;
            }
            if (t == 2) {
                Stage.push(bone, Stage.prop("skull/bone", stand, turn, 1.5f), 6);
                Vfx.chips(here, Stage.floor(floor), 5, 0.22);
                Stage.sound(here, Sound.BLOCK_GRAVEL_BREAK, 1.0f, 0.6f);
                Stage.sound(here, Sound.ENTITY_SKELETON_STEP, 1.2f, 0.6f + index * 0.06f);
            }
            if (t == 12) {
                Stage.push(bone, Stage.prop("skull/bone", new Vector3f(stand).mul(0.5f).add(0, 2.0f, 0),
                        new Quaternionf(turn).rotateX(2.2f), 1.5f), 5);
            }
            if (t == 17) {
                Stage.push(bone, Stage.prop("skull/bone", Stage.v(0, 0.5, 0), new Quaternionf(turn).rotateX(4.6f), 0.6f), 4);
            }
            if (t == 21) {
                Location fire = floor.clone().add(0, 0.7, 0);
                Vfx.spark(fire, HOT, 1.1);
                Fx.burst(fire, Fx.Bit.EMBER, EMBER, 5, 0.2, 0.32, 14);
                Vfx.flame(fire, HOT, 1.6 + index * 0.12, 10);
                Stage.sound(fire, Sound.BLOCK_BONE_BLOCK_PLACE, 1.3f, 0.6f + index * 0.07f);
                Stage.sound(fire, Sound.ITEM_FIRECHARGE_USE, 0.7f, 0.8f + index * 0.05f);
                stage.remove(bone);
                return true;
            }
            return false;
        });
    }

    private PyreSet set;
    /** The order the fire gives his bones back in, and the height each comes together at. */
    private static final String[] BONES = {"shin", "leg", "pelvis", "torso", "arm", "fore", "head", "jaw"};
    private static final double[] BONE_AT = {0.5, 1.1, 1.7, 2.3, 2.5, 2.2, 3.2, 3.1};
    private static final int GIVEN = 8;
    private static final int KINDLED = 34;
    private static final int ARMED = 46;
    private static final int SKYWARD = 62;
    private static final int LOOSED = 76;

    @Override
    protected int arrivalTicks() {
        return 98;
    }

    /**
     * The pyre of the rite still burns (or stands there, burning, if there was no rite). In it his bones come
     * together one by one, hunched; the ember in his chest lights, his eyes open, the cloak falls out behind him
     * and his bow burns into his hand. Three of the four arrows around the fire fly to his quiver; the fourth he
     * puts on the string and into the sky, the pyre falls to ash under him, and what he shot comes down around the
     * place as a rain of small burning arrows.
     */
    @Override
    protected void arrivalStart(LivingEntity boss, Location at) {
        de.aetherion.core.api.Vfx.own(at, "boss.skull.arrive", 2.5f, 1.0f);
        boolean staged = RitePrelude.take(at);
        for (String bone : BONES) {
            bodyHide(bone, true);
        }
        bodyHide("ember", true);
        bodyHide("eyes", true);
        bodyHide("cape", true);
        noBow();
        if (!modelled()) {
            place(boss, at.clone().add(0, -2.6, 0));
        }
        Location floor = Stage.ground(at);
        set = new PyreSet(stage, floor);
        set.whole(true);
        if (!staged) {
            Fx.shock(floor.clone().add(0, 0.06, 0), EMBER, 0.4, 4.0, 10);
            Vfx.burst(floor.clone().add(0, 0.8, 0), EMBER, 2.2, 10);
            Stage.sound(floor, Sound.ITEM_FIRECHARGE_USE, 1.5f, 0.6f);
        }
        for (int i = 0; i < 4; i++) {
            Vfx.flame(set.arrowAt(i), EMBER, 0.55, 50 + i * 4);
        }
        Stage.sound(floor, Sound.ENTITY_SKELETON_AMBIENT, 1.2f, 0.5f);
    }

    @Override
    protected void arrivalTick(LivingEntity boss, Location at, int t) {
        Location floor = Stage.ground(at);
        if (set != null) {
            set.burn(t + 7, t < KINDLED ? 1.0 : 0.6);
        }
        if (t == 4) {
            // hunched in the fire while it gives him back; he straightens when the ember lights
            move("unfurl", 42);
            Stage.sound(floor, Sound.ENTITY_BLAZE_SHOOT, 1.0f, 0.5f);
        }
        int given = t - GIVEN;
        if (given >= 0 && given % 3 == 0 && given / 3 < BONES.length) {
            // one bone after the other comes up out of the fire and snaps into place
            int i = given / 3;
            Location here = at.clone().add(0, BONE_AT[i], 0);
            ItemDisplay bone = stage.prop(floor, "skull/bone", Stage.prop("skull/bone", Stage.v(0, 0.3, 0),
                    Stage.rot(i * 1.3, 0.5, 0), 0.8f), 15);
            Stage.push(bone, Stage.prop("skull/bone", Stage.v(0, BONE_AT[i] - 0.3, 0), Stage.rot(i * 1.3 + 2.0, 0, 0), 1.4f), 3);
            stage.play(k -> {
                if (k < 3) {
                    return false;
                }
                stage.remove(bone);
                bodyHide(BONES[i], false);
                Vfx.spark(here, EMBER, 0.9);
                Stage.sound(here, Sound.BLOCK_BONE_BLOCK_PLACE, 1.3f, 0.7f + i * 0.08f);
                Stage.sound(here, Sound.ENTITY_SKELETON_STEP, 1.2f, 0.6f + i * 0.06f);
                return true;
            });
            if (!modelled()) {
                place(boss, at.clone().add(0, -2.6 * (1.0 - (i + 1) / (double) BONES.length), 0));
            }
        }
        if (t == KINDLED) {
            if (!modelled()) {
                place(boss, at);
            }
            // the ember in his chest catches: he is alight from the inside
            bodyHide("ember", false);
            bodyFlash(8);
            Location heart = modelPoint(boss, "heart", 0.65);
            Vfx.burst(heart, EMBER, 1.6, 10);
            Fx.burst(heart, Fx.Bit.EMBER, HOT, 10, 0.22, 0.32, 16);
            Stage.sound(heart, Sound.ITEM_FIRECHARGE_USE, 1.4f, 0.5f);
            Stage.sound(heart, Sound.ENTITY_BLAZE_AMBIENT, 1.2f, 0.5f);
        }
        if (t == KINDLED + 4) {
            bodyHide("eyes", false);
            Stage.sound(at, Sound.ENTITY_WITHER_SKELETON_AMBIENT, 1.4f, 0.5f);
        }
        if (t == KINDLED + 8) {
            bodyHide("cape", false);
            Stage.sound(at, Sound.ITEM_ARMOR_EQUIP_ELYTRA, 1.4f, 0.5f);
            Fx.burst(at.clone().add(0, 2.2, 0), Fx.Bit.MOTE, ASHEN, 14, 0.2, 0.4, 24);
        }
        if (t == ARMED) {
            // the bow burns into his hand
            bow(0);
            Location hand = modelPoint(boss, "weapon", 0.6);
            Vfx.spark(hand, HOT, 1.2);
            Fx.converge(hand, Fx.Bit.EMBER, EMBER, 8, 1.6, 0.3, 8);
            Stage.sound(hand, Sound.ITEM_FIRECHARGE_USE, 1.0f, 1.2f);
            Stage.sound(hand, Sound.ITEM_CROSSBOW_LOADING_END, 1.3f, 0.5f);
        }
        for (int i = 0; i < 4; i++) {
            if (t == ARMED + 4 + i * 4 && set != null) {
                // his arrows come back to him: three to the quiver, the last one to the string
                Location to = i < 3 ? modelPoint(boss, "heart", 0.7) : modelPoint(boss, "hand_r", 0.6);
                set.take(i, to);
            }
        }
        if (t == SKYWARD) {
            move("volley", LOOSED - SKYWARD);
            Stage.sound(at, Sound.ITEM_CROSSBOW_LOADING_START, 1.3f, 0.5f);
        }
        if (t == SKYWARD + 6) {
            bow(1);
            Stage.sound(at, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1.3f, 0.6f);
        }
        if (t == SKYWARD + 11) {
            bow(2);
        }
        if (t == LOOSED) {
            bow(0);
            move("skyloose", 16);
            skyShot(boss, at, 17.0, true);
            if (set != null) {
                set.collapse();
            }
        }
        if (t == LOOSED + 8) {
            // what he shot up comes down around the place: small burning arrows that stand where they land
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            for (int i = 0; i < 9; i++) {
                double a = Math.PI * 2 * i / 9 + rng.nextDouble(-0.2, 0.2);
                double r = rng.nextDouble(4.5, 7.5);
                Location land = Stage.ground(floor.clone().add(Math.cos(a) * r, 0.5, Math.sin(a) * r));
                Vector3f from = Stage.v(-Math.cos(a) * r * 0.5 + rng.nextDouble(-1, 1), 16, -Math.sin(a) * r * 0.5 + rng.nextDouble(-1, 1));
                stage.play(new Fall(stage, land, from, 0.9f, i, 4, 46 + i * 3));
            }
        }
    }

    /** One burning arrow straight up from the bow; with {@code bursts} it breaks into embers high above. */
    private void skyShot(LivingEntity boss, Location at, double height, boolean bursts) {
        Location bowAt = modelPoint(boss, "weapon", 0.8);
        Shot up = new Shot(stage, bowAt, new Vector(0, height / 8.0, 0), ARROW, SHOT_SIZE);
        up.gravity = 0;
        up.drag = 1.0;
        up.tail = EMBER;
        up.tailWidth = 0.18;
        up.life = 8;
        up.onLand = sky -> {
            if (!bursts) {
                return;
            }
            Vfx.burst(sky, EMBER, 5.0, 14);
            Fx.burst(sky, Fx.Bit.EMBER, HOT, 18, 0.5, 0.4, 26);
            Fx.shock(sky, EMBER, 0.6, 6.0, 12);
            Stage.sound(sky, Sound.ENTITY_FIREWORK_ROCKET_BLAST_FAR, 2.0f, 0.6f);
        };
        stage.play(up);
        Fx.burst(bowAt, Fx.Bit.EMBER, EMBER, 4, 0.14, 0.3, 10);
        Stage.sound(at, Sound.ENTITY_SKELETON_SHOOT, 1.5f, 0.6f);
        Stage.sound(at, Sound.ENTITY_ARROW_SHOOT, 1.3f, 0.5f);
    }

    @Override
    protected void arrivalEnd(LivingEntity boss, Location at) {
        if (set != null) {
            set.collapse();
            set.sink(14);
            set = null;
        }
        for (String bone : BONES) {
            bodyHide(bone, false);
        }
        bodyHide("ember", false);
        bodyHide("eyes", false);
        bodyHide("cape", false);
        bow(0);
        titleCard(boss, "&6&lSkuldugery", "The Ash Archer", "Der Aschebogen");
        Location floor = Stage.ground(at);
        Stage.sound(at, Sound.ENTITY_WITHER_SKELETON_HURT, 1.6f, 0.45f);
        Stage.sound(at, Sound.ENTITY_BLAZE_HURT, 1.0f, 0.5f);
        Vfx.wave(floor.clone().add(0, 0.15, 0), EMBER, 8.0, 16);
    }

    /** Jaw wide, arms out: a rattle where a bellow would be. */
    @Override
    protected void arrived(LivingEntity boss) {
        move("roar", 44);
    }

    /* ================================================================== signature: ash rain */

    private final List<Location> marks = new ArrayList<>();
    private final List<Fx.Zone> zones = new ArrayList<>();
    private int rainLength;

    /** He plays the draw himself (begin): it must be full when the zones turn white, not when the arrows land. */
    @Override
    protected String windupMove() {
        return "";
    }

    /** The arrows left the bow at the flash; there is nothing more for him to do when they land. */
    @Override
    protected String strikeMove() {
        return "";
    }

    @Override
    protected int cooldown(boolean late) {
        return late ? 220 : 300;
    }

    private int rainDraw() {
        return Math.max(6, rainLength - FLASH - 2);
    }

    /**
     * Ash Rain. The ground burns where his arrows will come down (three places, five once the fight has turned);
     * he draws at the sky, and at the white beat one arrow for every place leaves his bow, up and over. They come
     * down man-high, stay stuck and burning, and lesser arrows fall round each of them a beat later.
     */
    @Override
    protected int begin(LivingEntity boss, List<Player> near, boolean late) {
        clearRain();
        int want = late ? 5 : 3;
        for (Player p : near) {
            if (marks.size() < want) {
                marks.add(Stage.ground(p.getLocation()));
            }
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        while (marks.size() < want) {
            Location base = near.get(rng.nextInt(near.size())).getLocation();
            marks.add(Stage.ground(base.add(rng.nextDouble(-4.5, 4.5), 0, rng.nextDouble(-4.5, 4.5))));
        }
        for (Location m : marks) {
            zones.add(Fx.zone(m.clone().add(0, 0.05, 0), SCORCH, EMBER));
        }
        raining = true;
        rainLength = late ? 20 : 24;
        bow(0);
        move("volley", rainDraw());
        Location at = boss.getLocation();
        Stage.sound(at, Sound.ITEM_CROSSBOW_LOADING_START, 1.3f, 0.6f);
        Stage.sound(at, Sound.ENTITY_BLAZE_SHOOT, 0.8f, 0.7f);
        cue(near, "&6Ash Rain &7· out of the burning ground", "&6Ascheregen &7· raus aus dem brennenden Boden");
        return rainLength;
    }

    @Override
    protected void charge(LivingEntity boss, int left, boolean late) {
        for (Fx.Zone zone : zones) {
            zone.tick();
        }
        if (left > FLASH) {
            int drawn = rainLength - left;
            int ticks = rainDraw();
            int look = drawn >= Math.round(ticks * 0.8f) ? 2 : drawn >= Math.round(ticks * 0.46f) ? 1 : 0;
            bow(look);
            if (drawn == Math.round(ticks * 0.46f)) {
                Stage.sound(boss.getLocation(), Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1.3f, 0.7f);
            }
        }
        if (left % 5 == 0) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            for (Location m : marks) {
                double a = rng.nextDouble(Math.PI * 2);
                double r = rng.nextDouble(0.3, SCORCH * 0.8);
                Vfx.flame(m.clone().add(Math.cos(a) * r, 0.05, Math.sin(a) * r), EMBER, 0.4, 9);
            }
        }
    }

    /** The white beat: the zones turn, and the arrows leave his bow. */
    @Override
    protected void flash(LivingEntity boss) {
        for (Fx.Zone zone : zones) {
            zone.flash();
        }
        bow(0);
        move("skyloose", 16);
        Location hand = modelPoint(boss, "weapon", 0.8);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (Location m : marks) {
            Vector3f from = Stage.v(rng.nextDouble(-2.5, 2.5), 14, rng.nextDouble(-2.5, 2.5));
            Vector climb = m.clone().add(from.x, from.y, from.z).toVector().subtract(hand.toVector()).multiply(0.25);
            Shot up = new Shot(stage, hand, climb, ARROW, SHOT_SIZE);
            up.gravity = 0;
            up.drag = 1.0;
            up.tail = EMBER;
            up.tailWidth = 0.16;
            up.life = 4;
            stage.play(up);
            // down again on the same line: it strikes on the tick the blow lands (FLASH ticks from now)
            stage.play(new Fall(stage, m, from, RAIN_SIZE, FLASH - 5, 3, 46));
        }
        Fx.burst(hand, Fx.Bit.EMBER, EMBER, 6, 0.16, 0.3, 10);
        Location at = boss.getLocation();
        Stage.sound(at, Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, 1.9f);
        Stage.sound(at, Sound.ENTITY_SKELETON_SHOOT, 1.5f, 0.5f);
        Stage.sound(at, Sound.ENTITY_ARROW_SHOOT, 1.3f, 0.6f);
    }

    @Override
    protected void strike(LivingEntity boss, boolean late) {
        if (raining) {
            de.aetherion.core.api.Vfx.own(boss.getLocation(), "boss.skull.arrow_rain", 2.5f, 1.0f);
        }
        raining = false;
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < marks.size(); i++) {
            Location m = marks.get(i);
            hitCircle(boss, m, SCORCH, late ? 24 : 20, 0.0);
            Location low = m.clone().add(0, 0.08, 0);
            Fx.shock(low, EMBER, 0.4, SCORCH * 1.15, 8);
            Fx.crack(m.clone().add(0, 0.03, 0), SOOT, SCORCH, 46);
            Fx.burst(low.clone().add(0, 0.3, 0), Fx.Bit.EMBER, HOT, 10, 0.3, 0.34, 16);
            Fx.burst(low.clone().add(0, 0.4, 0), Fx.Bit.MOTE, ASHEN, 8, 0.22, 0.4, 22);
            Vfx.flame(low, EMBER, 1.5, 40);
            Vfx.chips(m.clone().add(0, 0.25, 0), Stage.floor(m), 14, 0.42);
            Stage.sound(m, Sound.ITEM_FIRECHARGE_USE, 0.9f, 0.8f);
            Stage.sound(m, Sound.ENTITY_GENERIC_EXPLODE, 0.4f, 1.4f);
            for (int j = 0; j < 4; j++) {
                double a = Math.PI * 2 * j / 4 + rng.nextDouble(-0.5, 0.5);
                double r = rng.nextDouble(0.9, SCORCH * 0.85);
                Location land = Stage.ground(m.clone().add(Math.cos(a) * r, 0.5, Math.sin(a) * r));
                Vector3f from = Stage.v(rng.nextDouble(-1.5, 1.5), 13, rng.nextDouble(-1.5, 1.5));
                stage.play(new Fall(stage, land, from, 0.9f, 1 + j, 3, 30 + j * 4));
            }
            if (i < zones.size()) {
                zones.get(i).end();
            }
        }
        marks.clear();
        zones.clear();
    }

    @Override
    protected void cancelMove() {
        clearRain();
        bow(0);
    }

    private void clearRain() {
        for (Fx.Zone zone : zones) {
            zone.end();
        }
        zones.clear();
        marks.clear();
        raining = false;
    }

    /* ================================================================== the engine's other beats */

    @Override
    public void meteor(Location ground) {
        stage.play(new Fall(stage, Stage.ground(ground), Stage.v(2, 15, -2), RAIN_SIZE, 0, 4, 40));
    }

    @Override
    public void slam(Location centre, double radius) {
        Location floor = Stage.ground(centre);
        Fx.shock(floor.clone().add(0, 0.08, 0), EMBER, 0.5, radius, 9);
        Fx.burst(floor.clone().add(0, 0.5, 0), Fx.Bit.MOTE, ASHEN, 12, 0.24, 0.4, 20);
        Stage.sound(floor, Sound.ENTITY_SKELETON_HURT, 1.0f, 0.5f);
    }

    /* ================================================================== the deserter's ring (the fight turns) */

    private record Marker(ItemDisplay arrow, Location at) {
    }

    private final List<Marker> ring = new ArrayList<>();
    private Location ringAt;
    private Fx.Zone ringZone;
    private double ringRadius = 7.0;

    /** The bow goes up at the sky: his first shot of the turn is for everyone to see. */
    @Override
    protected String turnMove() {
        return "volley";
    }

    @Override
    protected int turnMoveTicks() {
        return 12;
    }

    @Override
    public void transitionStart(Location at) {
        de.aetherion.core.api.Vfx.own(at, "boss.skull.inferno", 2.5f, 1.0f);
        clearRing();
        clearRain();
        turning = true;
        bow(0);
        ringAt = Stage.ground(at);
        double blast = instance.pendingBlastRadius();
        ringRadius = blast > 1.0 ? blast : 7.0;
        Vfx.wave(ringAt.clone().add(0, 0.15, 0), EMBER, 6.0, 12);
        Stage.sound(ringAt, Sound.ENTITY_BLAZE_AMBIENT, 1.2f, 0.5f);
        Stage.sound(ringAt, Sound.ENTITY_WITHER_SKELETON_HURT, 1.0f, 0.55f);
        Stage.sound(ringAt, Sound.ITEM_CROSSBOW_LOADING_START, 1.4f, 0.5f);
    }

    /**
     * One arrow into the sky; it comes down as ten, in a ring around him at the reach of what follows. Then he
     * draws a second time, slowly, the ground inside the ring burns, and it turns white for the last beat.
     */
    @Override
    public void transitionTick(Location at, int tick, int duration) {
        if (ringAt == null) {
            ringAt = Stage.ground(at);
        }
        LivingEntity boss = instance.getEntity();
        int loosed = Math.max(13, (int) (duration * 0.2));
        int rainFrom = loosed + 7;
        int rainTo = Math.max(rainFrom + 10, (int) (duration * 0.6));
        int second = rainTo + 2;
        int drawTicks = Math.max(8, duration - 10 - second);
        if (tick == 6) {
            bow(1);
            Stage.sound(ringAt, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1.3f, 0.6f);
        }
        if (tick == 10) {
            bow(2);
        }
        if (tick == loosed && boss != null) {
            bow(0);
            move("skyloose", 14);
            skyShot(boss, at, 16.0, true);
        }
        int n = 10;
        int every = Math.max(1, (rainTo - rainFrom) / n);
        if (tick >= rainFrom && (tick - rainFrom) % every == 0 && ring.size() < n) {
            dropMarker(ring.size(), n);
        }
        if (tick == second) {
            ringZone = Fx.zone(ringAt.clone().add(0, 0.05, 0), ringRadius, EMBER);
            move("volley", drawTicks);
            Stage.sound(ringAt, Sound.ITEM_CROSSBOW_LOADING_START, 1.4f, 0.5f);
        }
        if (tick > second) {
            if (ringZone != null) {
                ringZone.tick();
            }
            int drawn = tick - second;
            bow(drawn >= Math.round(drawTicks * 0.8f) ? 2 : drawn >= Math.round(drawTicks * 0.46f) ? 1 : 0);
            if (tick % 6 == 0) {
                ThreadLocalRandom rng = ThreadLocalRandom.current();
                double a = rng.nextDouble(Math.PI * 2);
                double r = rng.nextDouble(1.2, ringRadius * 0.9);
                Vfx.flame(ringAt.clone().add(Math.cos(a) * r, 0.05, Math.sin(a) * r), EMBER, 0.5, 10);
            }
        }
        if (tick == duration - FLASH && ringZone != null) {
            ringZone.flash();
            Stage.sound(ringAt, Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, 1.9f);
        }
        if (tick % 12 == 0) {
            Stage.sound(ringAt, Sound.BLOCK_FIRE_AMBIENT, 1.2f, 0.6f + tick / (float) Math.max(1, duration));
        }
        if (boss != null && tick % 5 == 0) {
            muster(boss);
        }
    }

    /** One arrow of the ring: out of the sky, into the ground at the rim, burning. */
    private void dropMarker(int index, int n) {
        double a = Math.PI * 2 * index / n;
        Location land = Stage.ground(ringAt.clone().add(Math.cos(a) * ringRadius, 0.5, Math.sin(a) * ringRadius));
        Vector3f d = new Vector3f((float) (-Math.cos(a) * 0.2), -1f, (float) (-Math.sin(a) * 0.2)).normalize();
        Location spot = Stage.level(land);
        Vector3f high = new Vector3f(d).mul(-14f);
        ItemDisplay arrow = stage.prop(spot, ARROW, arrow(high, d, 1.7f), 15);
        if (arrow == null) {
            return;
        }
        ring.add(new Marker(arrow, spot));
        stage.play(t -> {
            if (!Stage.alive(arrow)) {
                return true;
            }
            if (t == 2) {
                Stage.push(arrow, stuck(new Vector3f(), d, 1.7f), 3);
            }
            if (t >= 2 && t < 5) {
                double from = 14.0 * (1.0 - (t - 2) / 3.0);
                double to = 14.0 * (1.0 - (t - 1) / 3.0);
                Fx.trail(spot.clone().add(-d.x * from, -d.y * from, -d.z * from),
                        spot.clone().add(-d.x * to, -d.y * to, -d.z * to), EMBER, 0.22, 6);
            }
            if (t == 5) {
                Vfx.flame(spot.clone().add(0, 0.05, 0), EMBER, 0.7, 120);
                Vfx.chips(spot.clone().add(0, 0.15, 0), Stage.floor(spot), 5, 0.25);
                Fx.shock(spot.clone().add(0, 0.06, 0), EMBER, 0.2, 1.4, 7);
                Stage.sound(spot, Sound.ENTITY_ARROW_HIT, 1.1f, 0.5f);
                return true;
            }
            return false;
        });
    }

    /** He looses the second shot straight up, and every arrow of the ring goes up in fire with it. */
    @Override
    public void transitionBlast(Location centre, double radius) {
        Location floor = ringAt != null ? ringAt : Stage.ground(centre);
        LivingEntity boss = instance.getEntity();
        bow(0);
        move("skyloose", 14);
        if (boss != null) {
            skyShot(boss, floor, 14.0, false);
        }
        for (Marker m : ring) {
            Location at = m.at();
            Vfx.flame(at.clone().add(0, 0.05, 0), HOT, 2.6, 16);
            Fx.burst(at.clone().add(0, 0.6, 0), Fx.Bit.EMBER, HOT, 6, 0.3, 0.34, 16);
            Fx.trail(at.clone().add(0, 0.4, 0), floor.clone().add(0, 0.4, 0), EMBER, 0.3, 9);
            if (Stage.alive(m.arrow())) {
                Stage.push(m.arrow(), Stage.gone(Stage.v(0, -0.6, 0)), 10);
            }
        }
        List<Marker> spent = new ArrayList<>(ring);
        ring.clear();
        stage.play(t -> {
            if (t < 11) {
                return false;
            }
            for (Marker m : spent) {
                stage.remove(m.arrow());
            }
            return true;
        });
        if (ringZone != null) {
            ringZone.end();
            ringZone = null;
        }
        double reach = Math.max(2.0, radius);
        Location low = floor.clone().add(0, 0.1, 0);
        Fx.shock(low, EMBER, 0.6, reach, 9);
        Fx.shock(low.clone().add(0, 0.05, 0), HOT, 0.3, reach * 0.7, 7);
        Vfx.wave(low, EMBER, reach, 12);
        Fx.crack(floor.clone().add(0, 0.03, 0), SOOT, reach * 0.8, 60);
        Fx.burst(floor.clone().add(0, 1.2, 0), Fx.Bit.EMBER, HOT, 20, 0.45, 0.36, 22);
        Fx.burst(floor.clone().add(0, 1.4, 0), Fx.Bit.MOTE, ASHEN, 18, 0.35, 0.42, 30);
        Stage.sound(floor, Sound.ENTITY_BLAZE_DEATH, 0.8f, 0.8f);
        Stage.sound(floor, Sound.ITEM_FIRECHARGE_USE, 1.1f, 0.5f);
        Stage.sound(floor, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 0.7f);
    }

    @Override
    public void transitionEnd(Location at) {
        clearRing();
        ringAt = null;
        turning = false;
        bow(0);
        LivingEntity boss = instance.getEntity();
        if (boss != null) {
            muster(boss);
        }
    }

    private void clearRing() {
        for (Marker m : ring) {
            stage.remove(m.arrow());
        }
        ring.clear();
        if (ringZone != null) {
            ringZone.end();
            ringZone = null;
        }
    }

    /* ================================================================== his guard */

    private final java.util.Map<UUID, Guard> guards = new java.util.HashMap<>();

    /** Whoever the engine has raised for him is taken into the fight's own look: no vanilla skeleton stands in it. */
    private void muster(LivingEntity boss) {
        for (LivingEntity minion : new ArrayList<>(instance.getMinions())) {
            if (minion == null || !minion.isValid() || minion.isDead() || !mustered.add(minion.getUniqueId())) {
                continue;
            }
            BossBody body = BossBody.dress(instance.getPlugin(), minion, "skuldugery");
            if (body == null) {
                BossBody.forget(minion);
                minion.setInvisible(false);
                continue;       // no modelled bodies on this server: it stays the mob it is
            }
            Guard guard = new Guard(minion, body);
            guards.put(minion.getUniqueId(), guard);
            stage.play(guard);
        }
    }

    @Override
    public boolean dressesMinions() {
        return de.aetherion.bossengine.body.BossBodies.has("skuldugery");
    }

    /** Raised this tick: it is taken into the guard before anybody has seen the skeleton it is. */
    @Override
    public void raised(LivingEntity minion) {
        LivingEntity boss = instance.getEntity();
        if (boss != null) {
            muster(boss);
        }
    }

    /** A guard's vanilla bow is about to shoot: he draws his own instead, and looses one of the fight's arrows. */
    @Override
    protected boolean guardFires(LivingEntity shooter) {
        Guard guard = guards.get(shooter.getUniqueId());
        if (guard == null) {
            return false;
        }
        LivingEntity target = shooter instanceof Mob mob ? mob.getTarget() : null;
        if (target != null && !guard.drawing && !guard.busy()) {
            stage.play(new Draw(guard, target, 10, Math.max(2.0, arrowPower * 0.35), arrowSpeed));
        }
        return true;
    }

    /**
     * One of his guard: a lesser archer in the same charred bones, without the cloak. It claws up out of a mound of
     * ash, draws the same bow the same way, and falls back to ash when it is beaten or when he is.
     */
    private final class Guard extends Archer implements Stage.Anim {
        private static final int RISE = 16;
        private static final float DEPTH = 2.3f;
        private final LivingEntity mob;
        private final BossBody body;
        private final Quaternionf turn = Stage.yaw(ThreadLocalRandom.current().nextDouble(Math.PI * 2));
        private ItemDisplay mound;
        private double health;
        private boolean drawing;
        private boolean risen;

        Guard(LivingEntity mob, BossBody body) {
            this.mob = mob;
            this.body = body;
            this.health = mob.getHealth();
            body.hide("cape", true);
            body.hide("drawn", true);
            body.sink(-DEPTH);
            mob.setAI(false);
            Location floor = Stage.ground(mob.getLocation());
            mound = stage.prop(floor, "skull/ash", Stage.prop("skull/ash", new Vector3f(), turn, 0.2f), -1);
            Stage.push(mound, Stage.prop("skull/ash", new Vector3f(), turn, 1.8f), 5);
            Fx.shock(floor.clone().add(0, 0.06, 0), SOOT, 0.3, 2.0, 8);
            Stage.sound(floor, Sound.BLOCK_SAND_BREAK, 1.2f, 0.5f);
            Stage.sound(floor, Sound.ENTITY_SKELETON_AMBIENT, 1.2f, 0.7f);
        }

        @Override
        public boolean tick(int t) {
            if (!mob.isValid() || mob.isDead()) {
                Location last = mob.getLocation().add(0, mob.getHeight() * 0.5, 0);
                if (mob.isValid()) {
                    mob.remove();       // gone now: the vanilla puff of smoke a dead mob leaves never comes
                }
                body.shatter(10);
                Fx.burst(last, Fx.Bit.MOTE, ASHEN, 12, 0.24, 0.4, 22);
                Fx.burst(last, Fx.Bit.EMBER, EMBER, 5, 0.18, 0.3, 14);
                Stage.sound(last, Sound.BLOCK_BONE_BLOCK_BREAK, 1.1f, 0.8f);
                Stage.sound(last, Sound.BLOCK_FIRE_EXTINGUISH, 0.7f, 0.9f);
                return true;
            }
            if (t <= RISE) {
                body.sink((float) (-DEPTH * (1.0 - Stage.ease(t / (double) RISE))));
                if (t % 4 == 1) {
                    Location floor = Stage.ground(mob.getLocation());
                    Fx.burst(floor.clone().add(0, 0.3, 0), Fx.Bit.MOTE, ASHEN, 4, 0.14, 0.36, 16);
                    Stage.sound(floor, Sound.ENTITY_SKELETON_STEP, 1.0f, 0.6f + t * 0.03f);
                }
            }
            if (t == RISE) {
                risen = true;
                body.sink(0f);
                mob.setAI(true);
                if (Stage.alive(mound)) {
                    Stage.push(mound, Stage.prop("skull/ash", Stage.v(0, -0.5, 0), turn, 1.8f), 14);
                }
            }
            if (t == RISE + 15) {
                stage.remove(mound);
                mound = null;
            }
            double now = mob.getHealth();
            if (now < health - 0.01) {
                body.hurt();
            }
            health = now;
            body.tick();
            return false;
        }

        @Override
        public void end() {
            stage.remove(mound);
            guards.remove(mob.getUniqueId());
            if (body.alive()) {
                body.remove();
            }
        }

        @Override
        LivingEntity mob() {
            return mob;
        }

        @Override
        void bow(int look) {
            body.hide("bow", look != 0);
            body.hide("drawn_half", look != 1);
            body.hide("drawn_full", look != 2);
        }

        @Override
        void play(String move, int ticks) {
            body.play(move, ticks);
        }

        @Override
        void face(float yaw) {
            body.face(yaw);
        }

        @Override
        Location bowHand() {
            return body.alive() ? body.point("weapon") : null;
        }

        @Override
        float arrowSize() {
            return GUARD_SIZE;
        }

        @Override
        boolean busy() {
            return !risen || !body.alive();
        }

        @Override
        void drawing(boolean on) {
            drawing = on;
        }
    }

    /* ================================================================== death: the last arrow */

    private static final int LAST_DRAW = 12;
    private static final int LAST_LOOSE = 30;
    private static final int KNEELS = 42;
    private static final int EMBER_OUT = 70;
    private static final int RETURNS = 76;
    private static final int STRUCK = RETURNS + 7;

    private Location deathAt;
    private ItemDisplay grave;
    private ItemDisplay badge;
    private boolean burst;

    /** Hit, he reels; what follows is his own (deathTick), not a kneeling the engine plays. */
    @Override
    protected String deathMove() {
        return "stagger";
    }

    @Override
    protected int deathMoveTicks(int duration) {
        return 10;
    }

    /**
     * He reels, straightens, and draws at the sky one last time; the ember in his chest falters while he holds it.
     * The arrow goes up. The bow falls out of his hand, he goes down on one knee, and what the fire gave him it takes
     * back piece by piece: the cloak, the light in his eyes, the jaw, one arm, the other, and then the ember goes
     * out. His arrow comes back down through what is left of him. It stays standing in a mound of ash, burning, his
     * Sun Guard badge in front of it, until the fire on it dies too.
     */
    @Override
    protected void deathStart(Location core, LivingEntity body) {
        de.aetherion.core.api.Vfx.own(core, "boss.skull.death", 2.5f, 1.0f);
        dead = true;
        clearRain();
        clearRing();
        if (set != null) {
            set.clear();
            set = null;
        }
        deathAt = Stage.ground(body != null ? body.getLocation() : core);
        bow(0);
        Stage.sound(deathAt, Sound.ENTITY_WITHER_SKELETON_DEATH, 1.4f, 0.5f);
        Stage.sound(deathAt, Sound.ENTITY_SKELETON_HURT, 1.2f, 0.5f);
        Fx.burst(core, Fx.Bit.MOTE, ASHEN, 14, 0.24, 0.4, 24);
        Fx.burst(core, Fx.Bit.EMBER, EMBER, 6, 0.2, 0.3, 14);
    }

    @Override
    protected void deathTick(Location core, LivingEntity body, int tick, int duration, double startScale) {
        if (deathAt == null) {
            return;
        }
        Location heart = bodyPointOrNull("heart");
        if (heart == null) {
            heart = core;
        }
        if (tick < EMBER_OUT && tick % 4 == 0) {
            Fx.rise(heart, Fx.Bit.EMBER, EMBER, 1, 0.2, 0.3, 20);
        }
        if (tick == LAST_DRAW) {
            move("volley", LAST_LOOSE - LAST_DRAW - 3);
            Stage.sound(deathAt, Sound.ITEM_CROSSBOW_LOADING_START, 1.4f, 0.5f);
            Stage.sound(deathAt, Sound.ENTITY_WITHER_SKELETON_AMBIENT, 1.2f, 0.5f);
        }
        if (tick == LAST_DRAW + 7) {
            bow(1);
            Stage.sound(deathAt, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1.4f, 0.55f);
        }
        if (tick == LAST_DRAW + 12) {
            bow(2);
        }
        // the ember falters while he holds the draw
        if (tick == 20 || tick == 25) {
            bodyHide("ember", true);
            Stage.sound(heart, Sound.BLOCK_FIRE_EXTINGUISH, 0.5f, 1.4f);
        }
        if (tick == 22 || tick == 28) {
            bodyHide("ember", false);
        }
        if (tick == LAST_LOOSE) {
            bow(0);
            move("skyloose", 14);
            LivingEntity boss = body != null ? body : instance.getEntity();
            if (boss != null) {
                skyShot(boss, deathAt, 20.0, false);
            }
        }
        if (tick == LAST_LOOSE + 8) {
            if (bodyShed("bow", 9)) {
                Location here = deathAt.clone();
                stage.play(t -> {
                    if (t == 9) {
                        Stage.sound(here, Sound.BLOCK_WOOD_FALL, 1.4f, 0.6f);
                        Stage.sound(here, Sound.ENTITY_ARROW_HIT, 0.8f, 0.5f);
                    }
                    return t >= 9;
                });
            }
        }
        if (tick == KNEELS) {
            move("kneel", 12);
            Stage.sound(deathAt, Sound.ENTITY_SKELETON_STEP, 1.4f, 0.5f);
        }
        if (tick == KNEELS + 8) {
            bodyShed("cape", 12);
            Stage.sound(deathAt, Sound.ITEM_ARMOR_EQUIP_ELYTRA, 1.2f, 0.5f);
            Fx.burst(core, Fx.Bit.MOTE, ASHEN, 8, 0.18, 0.4, 22);
        }
        if (tick == KNEELS + 12) {
            bodyHide("eyes", true);
            Stage.sound(core, Sound.ENTITY_WITHER_SKELETON_AMBIENT, 1.0f, 0.45f);
        }
        if (tick == KNEELS + 16) {
            shedBone("jaw", core);
        }
        if (tick == KNEELS + 20) {
            shedBone("fore_r", core);
            shedBone("arm_r", core);
        }
        if (tick == KNEELS + 24) {
            shedBone("fore_l", core);
            shedBone("arm_l", core);
        }
        if (tick == EMBER_OUT) {
            bodyHide("ember", true);
            Vfx.mist(heart, Vfx.ASH, 1.2, new Vector(0, 0.04, 0), 30);
            Stage.sound(heart, Sound.BLOCK_FIRE_EXTINGUISH, 1.3f, 0.6f);
        }
        if (tick == RETURNS) {
            Fall back = new Fall(stage, deathAt, Stage.v(0.5, 19, -0.4), 2.4f, 0, 5,
                    Math.max(10, duration - 14 - STRUCK));
            back.onLand = () -> struck(core, body, startScale);
            stage.play(back);
        }
        if (tick == STRUCK + 2 && !burst) {
            struck(core, body, startScale);     // the arrow never came (its display was refused): he falls all the same
        }
        if (tick > STRUCK && tick < duration - 22 && tick % 24 == 0) {
            Stage.sound(deathAt, Sound.BLOCK_CAMPFIRE_CRACKLE, 1.4f, 0.7f);
            Fx.rise(deathAt.clone().add(0, 0.5, 0), Fx.Bit.EMBER, EMBER, 2, 0.3, 0.3, 24);
        }
        if (tick == STRUCK + 22 && Stage.alive(badge)) {
            Vfx.spark(deathAt.clone().add(1.1, 0.25, 0.7), SUN, 0.7);
        }
        if (tick == duration - 22) {
            Vfx.mist(deathAt.clone().add(0, 0.8, 0), Vfx.ASH, 1.4, new Vector(0, 0.05, 0), 26);
            Stage.sound(deathAt, Sound.BLOCK_FIRE_EXTINGUISH, 1.2f, 0.5f);
        }
        if (tick == duration - 12) {
            if (Stage.alive(grave)) {
                Stage.push(grave, Stage.prop("skull/ash", Stage.v(0, -0.6, 0), Stage.yaw(0.9), 2.3f), 10);
            }
            if (Stage.alive(badge)) {
                Stage.push(badge, Stage.gone(Stage.v(1.1, -0.1, 0.7)), 10);
            }
        }
    }

    private void shedBone(String part, Location core) {
        if (bodyShed(part, 8)) {
            Stage.sound(core, Sound.BLOCK_BONE_BLOCK_BREAK, 1.1f, 0.7f + ThreadLocalRandom.current().nextFloat() * 0.3f);
            Fx.burst(core, Fx.Bit.MOTE, ASHEN, 3, 0.12, 0.36, 14);
        }
    }

    /** His own arrow comes down through him: the bones fly, and what is left is ash. */
    private void struck(Location core, LivingEntity body, double startScale) {
        if (burst) {
            return;
        }
        burst = true;
        bodyBurst(10);
        if (!modelled() && body != null && body.isValid() && !body.isDead()) {
            AttributeUtil.setBase(body, AttributeUtil.scale(), Math.max(0.35, startScale * 0.35));
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vector3f from = Stage.offset(deathAt, core);
        for (int i = 0; i < 9; i++) {
            ItemDisplay bone = stage.prop(deathAt, "skull/bone", null, -1);
            double a = rng.nextDouble(Math.PI * 2);
            double out = rng.nextDouble(0.14, 0.34);
            Stage.Toss toss = stage.tossProp(bone, "skull/bone", 1.1f, from,
                    Stage.v(Math.cos(a) * out, rng.nextDouble(0.2, 0.45), Math.sin(a) * out));
            toss.rest = 34;
            toss.lie = new Quaternionf().rotateX((float) (Math.PI / 2));
        }
        grave = stage.prop(deathAt, "skull/ash", Stage.prop("skull/ash", new Vector3f(), Stage.yaw(0.9), 0.3f), -1);
        Stage.push(grave, Stage.prop("skull/ash", new Vector3f(), Stage.yaw(0.9), 2.3f), 6);
        badge = stage.prop(deathAt, "skull/badge", null, 15);
        Stage.Toss fall = stage.tossProp(badge, "skull/badge", 1.6f, from, Stage.v(0.09, 0.3, 0.06));
        fall.rest = 400;
        fall.spin = 0.5f;
        fall.onLand = () -> {
            Location here = deathAt.clone().add(1.1, 0.2, 0.7);
            Stage.sound(here, Sound.BLOCK_CHAIN_PLACE, 1.2f, 1.4f);
            Vfx.spark(here, SUN, 0.8);
        };
        Location low = deathAt.clone().add(0, 0.12, 0);
        Vfx.wave(low, SOOT, 6.0, 14);
        Fx.shock(low, SOOT, 0.5, 4.6, 10);
        Fx.crack(deathAt.clone().add(0, 0.03, 0), SOOT, 2.6, 60);
        Fx.burst(core, Fx.Bit.MOTE, ASHEN, 22, 0.34, 0.44, 30);
        Fx.burst(core, Fx.Bit.EMBER, EMBER, 10, 0.28, 0.32, 18);
        Vfx.chips(deathAt.clone().add(0, 0.25, 0), Stage.floor(deathAt), 16, 0.4);
        Stage.sound(core, Sound.ENTITY_SKELETON_DEATH, 1.3f, 0.5f);
        Stage.sound(core, Sound.BLOCK_BONE_BLOCK_BREAK, 1.3f, 0.6f);
        Stage.sound(core, Sound.ENTITY_GENERIC_EXPLODE, 0.5f, 1.3f);
    }

    @Override
    public void clear() {
        clearRain();
        clearRing();
        if (set != null) {
            set.clear();
            set = null;
        }
        guards.clear();
        stuck.clear();
        super.clear();
    }
}
