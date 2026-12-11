package de.aetherion.bossengine.instance.rite;

import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.core.api.Vfx;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * The Pathwarden's own pieces. Everything he does, he does with the two swords that were modelled for him: they
 * drag their circle through the floor in the cyclone, the crimson one is his judgment (thrown into the sky, down
 * on the marked ground, back into his fist), both come to him at his entrance and both end him. What stands around
 * him is gate iron of the same set (the shrine he wakes in, the bars of the verdict cage), and every tell is a flat
 * ring on the floor in the fight's one language.
 *
 * <p>Robb: "seine attacke, wirken 0 überarbeitet ... jetz haben wir ihm schon eigene schwerter gemacht, und wir
 * nutzen immernoch so eine komische licht schwert whatever, was 0 clean aussieht ?" So there is no blade of light,
 * no glass funnel, no concrete slab and no iron-bars block left in his fight.
 */
public final class WardenFx {

    private static final Color AZURE = Color.fromRGB(80, 180, 255);
    private static final Color CRIMSON = Color.fromRGB(220, 40, 55);
    private static final Color WHITE = Color.fromRGB(255, 245, 240);
    private static final Color IRON = Color.fromRGB(185, 192, 204);
    private static final Color DARK = Color.fromRGB(40, 42, 50);
    private static final Vector3f UP = new Vector3f(0, 1, 0);

    /** The size at which a sword prop is the blade he holds: from its point to where his fist closes on the grip. */
    public static final float SWORD = 6.7f;
    /** From the point of a sword to the middle of its grip, and to the end of its pommel, in blocks at size 1. */
    private static final float GRIP = 40f / 32f;
    private static final float LENGTH = 46.5f / 32f;

    private final BossInstance instance;
    private final Stage stage;
    private final Map<String, Halo> halos = new HashMap<>();
    private int age;

    public WardenFx(BossInstance instance) {
        this.instance = instance;
        this.stage = new Stage(instance);
    }

    public void tick() {
        age++;
        stage.tick();
    }

    public void clear() {
        for (Halo halo : halos.values()) {
            halo.remove();
        }
        halos.clear();
        stage.clear();
        lastAzure = null;
        lastCrimson = null;
        judgment = null;
    }

    /* ================================================================== his swords, out of his hands */

    /** One of his two blades as the modelled sword it is, placed by where its point is and where its hilt points. */
    public final class Sword {
        private final String key;
        private final Color color;
        private final Location anchor;
        private ItemDisplay display;
        private Location point;
        private Vector hilt = new Vector(0, 1, 0);
        private float size = SWORD;
        /** While set, the blade keeps its flat turned this way as it moves: it never rolls about its own length. */
        private Vector flat;

        private Sword(boolean azure, Location anchor) {
            this.key = azure ? "warden/sword_azure" : "warden/sword_crimson";
            this.color = azure ? AZURE : CRIMSON;
            this.anchor = Stage.level(anchor);
            this.point = this.anchor.clone();
            this.display = stage.prop(this.anchor, key, null, 15);
        }

        /** Puts the sword's point on {@code at}, its hilt along {@code hiltDir}; it glides there in {@code glide} ticks. */
        public void set(Location at, Vector hiltDir, float size, int glide) {
            this.point = at.clone();
            if (hiltDir != null && hiltDir.lengthSquared() > 1.0e-6) {
                this.hilt = hiltDir.clone().normalize();
            }
            this.size = size;
            if (!Stage.alive(display)) {
                return;
            }
            Vector3f y = new Vector3f((float) hilt.getX(), (float) hilt.getY(), (float) hilt.getZ()).normalize();
            Quaternionf rot = null;
            if (flat != null) {
                // a frame of its own: the length along the hilt, the flat as close to `flat` as the length allows.
                // rotationTo alone picks the shortest turn each tick, so a moving blade rolled about its length.
                Vector3f z = new Vector3f((float) flat.getX(), (float) flat.getY(), (float) flat.getZ());
                z.sub(new Vector3f(y).mul(z.dot(y)));
                if (z.lengthSquared() > 1.0e-3f) {
                    z.normalize();
                    Vector3f x = new Vector3f(y).cross(z).normalize();
                    rot = new Quaternionf().setFromNormalized(new org.joml.Matrix3f(x, y, z));
                }
            }
            if (rot == null) {
                rot = new Quaternionf().rotationTo(UP, y);
            }
            Stage.push(display, Stage.prop(key, Stage.offset(anchor, point), rot, size), Math.max(0, glide));
        }

        /** Keep the blade's flat turned toward {@code facing} from now on (null: the shortest turn again). */
        public void keepFlat(Vector facing) {
            this.flat = facing == null || facing.lengthSquared() < 1.0e-6 ? null : facing.clone().normalize();
        }

        /** As he holds it: the point where his blade's point is, the grip in his fist. */
        public void inHand(Location hand, Location tip, int glide) {
            set(tip, hand.toVector().subtract(tip.toVector()), SWORD, glide);
        }

        public Location point() {
            return point.clone();
        }

        public Vector hilt() {
            return hilt.clone();
        }

        public float size() {
            return size;
        }

        public Color color() {
            return color;
        }

        /** Where the fist would hold it. */
        public Location grip() {
            return point.clone().add(hilt.clone().multiply(GRIP * size));
        }

        public Location pommel() {
            return point.clone().add(hilt.clone().multiply(LENGTH * size));
        }

        public boolean alive() {
            return Stage.alive(display);
        }

        public void remove() {
            stage.remove(display);
            display = null;
        }
    }

    /** A sword of his, not yet anywhere: place it with {@link Sword#set}. */
    public Sword sword(boolean azure, Location anchor) {
        return new Sword(azure, anchor);
    }

    /**
     * The sword comes down out of the sky, point first, and drives into {@code ground}: it stands there, a fifth
     * of its blade in the floor, humming in its colour.
     */
    public void swordFall(Sword sword, Location ground, double height, int ticks, Runnable onLand) {
        Location floor = Stage.ground(ground);
        sword.set(floor.clone().add(STAND.clone().multiply(height)), STAND, SWORD, 0);
        swordPlant(sword, ground, height, 1, ticks, onLand);
    }

    /** How a sword of his stands in the ground: all but upright. */
    private static final Vector STAND = new Vector(0.06, 1, -0.04).normalize();

    /**
     * The sword swings up over {@code ground} in {@code lift} ticks (from wherever it is, its hilt turning to the
     * sky) and drives into the floor in {@code fall}: it stands there, a fifth of its blade in the ground.
     */
    public void swordPlant(Sword sword, Location ground, double height, int lift, int fall, Runnable onLand) {
        Location floor = Stage.ground(ground);
        Location high = floor.clone().add(STAND.clone().multiply(height));
        Location rest = floor.clone().add(STAND.clone().multiply(-0.22 * LENGTH * SWORD));
        stage.play(t -> {
            if (!sword.alive()) {
                return true;
            }
            if (t == 1) {
                sword.set(high, STAND, SWORD, lift);
            }
            if (t == 1 + lift) {
                sword.set(rest, STAND, SWORD, fall);
                Stage.sound(high, Sound.ITEM_TRIDENT_THROW, 2.0f, 0.5f);
            }
            if (t > 1 + lift && t <= 1 + lift + fall) {
                // the streak its hilt leaves on the way down
                double a = 1.0 - (t - 2 - lift) / (double) fall;
                double b = 1.0 - (t - 1 - lift) / (double) fall;
                Fx.trail(floor.clone().add(STAND.clone().multiply(height * a + 6)),
                        floor.clone().add(STAND.clone().multiply(height * b + 6)), sword.color(), 0.9, 8);
            }
            if (t == 1 + lift + fall) {
                Location low = floor.clone().add(0, 0.1, 0);
                Fx.shock(low, sword.color(), 0.8, 7.0, 10);
                Fx.shock(low.clone().add(0, 0.05, 0), WHITE, 0.4, 4.0, 7);
                Fx.crack(floor.clone().add(0, 0.03, 0), DARK, 4.5, 80);
                Vfx.chips(floor.clone().add(0, 0.3, 0), Stage.floor(floor), 26, 0.6);
                Fx.burst(low.clone().add(0, 0.6, 0), Fx.Bit.SPARK, sword.color(), 12, 0.4, 0.4, 16);
                Stage.sound(floor, Sound.ITEM_TRIDENT_HIT_GROUND, 2.0f, 0.5f);
                Stage.sound(floor, Sound.BLOCK_ANVIL_LAND, 1.4f, 0.5f);
                Stage.sound(floor, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.2f, 0.6f);
                if (onLand != null) {
                    onLand.run();
                }
                return true;
            }
            return false;
        });
    }

    /** The ground takes a sword that stands in it. */
    public void swordSink(Sword sword, int ticks) {
        if (sword == null || !sword.alive()) {
            return;
        }
        Location at = sword.point();
        sword.set(at.clone().add(sword.hilt().multiply(-1.05 * LENGTH * sword.size())), sword.hilt(), sword.size(), ticks);
        Stage.sound(at, Sound.BLOCK_GRINDSTONE_USE, 1.4f, 0.5f);
        Vfx.chips(Stage.ground(at.clone().add(0, 2, 0)).add(0, 0.2, 0), Stage.floor(Stage.ground(at.clone().add(0, 2, 0))), 12, 0.4);
    }

    /**
     * The sword tears free of where it is and flies into his fist: {@code hand} and {@code tip} say, every tick,
     * where his fist and the point of the blade he will hold are. {@code onArrive} runs when it is there (the body
     * then shows its own blade again and the caller removes this one).
     */
    public void swordFly(Sword sword, Supplier<Location> hand, Supplier<Location> tip, int ticks, Runnable onArrive) {
        Location from = sword.point();
        Vector hiltFrom = sword.hilt();
        Stage.sound(from, Sound.ITEM_TRIDENT_RETURN, 2.0f, 0.6f);
        Stage.sound(from, Sound.BLOCK_GRINDSTONE_USE, 1.2f, 0.5f);
        stage.play(new Stage.Anim() {
            private Location last = sword.grip();

            @Override
            public boolean tick(int t) {
                Location h = hand.get();
                Location p = tip.get();
                if (!sword.alive() || h == null || p == null) {
                    if (onArrive != null) {
                        onArrive.run();
                    }
                    return true;
                }
                double u = Stage.ease(Math.min(1.0, t / (double) ticks));
                Vector hiltTo = h.toVector().subtract(p.toVector()).normalize();
                Vector hilt = hiltFrom.clone().multiply(1.0 - u).add(hiltTo.multiply(u));
                // out of the ground first, then across: the point lifts before it travels
                double lift = Math.sin(Math.PI * Math.min(1.0, t / (double) ticks)) * 4.0;
                Location at = from.clone().add(p.toVector().subtract(from.toVector()).multiply(u)).add(0, lift, 0);
                sword.set(at, hilt, SWORD, 1);
                Location grip = sword.grip();
                Fx.trail(last, grip, sword.color(), 0.6, 8);
                last = grip;
                if (t >= ticks) {
                    Vfx.burst(h, sword.color(), 3.0, 10);
                    Fx.burst(h, Fx.Bit.SPARK, WHITE, 10, 0.4, 0.4, 14);
                    Stage.sound(h, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 2.0f, 0.5f);
                    Stage.sound(h, Sound.BLOCK_BEACON_ACTIVATE, 1.6f, sword.color() == AZURE ? 1.4f : 0.7f);
                    Stage.sound(h, Sound.ITEM_TRIDENT_THUNDER, 0.7f, 1.5f);
                    if (onArrive != null) {
                        onArrive.run();
                    }
                    return true;
                }
                return false;
            }
        });
    }

    /* ================================================================== the shrine he wakes in */

    /**
     * Four slabs of the old gate shut round the kneeling statue. {@link #open} lets them fall outward, one after
     * the other; they lie where they fell for a while and the ground takes them.
     */
    public final class Shrine {
        private static final float SIZE = 9.0f;
        private static final float OUT = 3.7f;
        private final Location floor;
        private final float yawRad;
        /** The lid: a slab of the same iron lying across the top (the gate is a closed box when it falls). */
        private static final float LID = 7.6f;
        private static final float CORNER = (float) (Math.PI / 4);
        private final ItemDisplay[] slabs = new ItemDisplay[4];
        private ItemDisplay lid;
        private boolean opened;

        private Shrine(Location at, float yawDeg) {
            this.floor = Stage.level(Stage.ground(at));
            this.yawRad = (float) Math.toRadians(-yawDeg);
            for (int i = 0; i < 4; i++) {
                slabs[i] = stage.prop(floor, "warden/slab", frame(i, 0f, -SIZE * 1.1f), -1);
            }
        }

        private float wallTop() {
            return SIZE * 1.0625f;
        }

        /** The lid: {@code back} blocks toward the back of the box, {@code lift} up, tipped {@code tip} back. */
        private org.joml.Matrix4f lidFrame(float back, float lift, float tip) {
            return lidFrame(back, lift, tip, 0f);
        }

        /** The same, its "back" turned {@code turn} about the box (the lid lands off a corner, clear of the walls). */
        private org.joml.Matrix4f lidFrame(float back, float lift, float tip, float turn) {
            Quaternionf q = new Quaternionf().rotateY(yawRad + turn);
            float len = LID * 1.0625f;
            Vector3f at = new Quaternionf(q).transform(new Vector3f(0, 0, -len * 0.5f - back)).add(0, wallTop() + lift, 0);
            return Stage.prop("warden/slab", at, new Quaternionf(q).rotateX((float) (Math.PI / 2) + tip), LID);
        }

        /** The box, shut and lidded, hangs this high over the path at once (an entrance that drops it). */
        public void hang(float lift) {
            if (lid == null) {
                lid = stage.prop(floor, "warden/slab", lidFrame(0f, -SIZE * 1.1f, 0f), -1);
            }
            drop(lift, 0);
        }

        /** The box at this height over the path: call once a tick while it falls ({@code interp} 1). */
        public void drop(float lift, int interp) {
            for (int i = 0; i < 4; i++) {
                Stage.push(slabs[i], frame(i, 0f, lift), interp);
            }
            Stage.push(lid, lidFrame(0f, lift, 0f), interp);
        }

        /** It hits the path: the ground rings, grit flies, the iron settles a hand back up. */
        public void land() {
            drop(-0.25f, 1);
            stage.play(t -> {
                if (t == 2) {
                    drop(0f, 3);
                }
                return t >= 2;
            });
            Location low = floor.clone().add(0, 0.12, 0);
            Fx.shock(low, IRON, 2.0, 11.0, 12);
            Fx.crack(floor.clone().add(0, 0.03, 0), DARK, 7.5, 70);
            Vfx.wave(low, Vfx.PALE, 12.0, 14);
            for (int i = 0; i < 4; i++) {
                Location foot = footOf(i);
                Vfx.chips(foot.clone().add(0, 0.2, 0), Stage.floor(floor), 18, 0.6);
                Fx.burst(foot.clone().add(0, 0.6, 0), Fx.Bit.MOTE, IRON, 8, 0.3, 0.6, 22);
            }
            Stage.sound(floor, Sound.BLOCK_ANVIL_LAND, 2.0f, 0.4f);
            Stage.sound(floor, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.8f, 0.45f);
            Stage.sound(floor, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 0.55f);
            Stage.sound(floor, Sound.BLOCK_IRON_DOOR_CLOSE, 1.6f, 0.5f);
        }

        private Quaternionf side(int i) {
            return new Quaternionf().rotateY(yawRad + (float) (i * Math.PI / 2));
        }

        private org.joml.Matrix4f frame(int i, float tilt, float lift) {
            Quaternionf q = side(i);
            Vector3f at = q.transform(new Vector3f(0, 0, OUT)).add(0, lift, 0);
            return Stage.prop("warden/slab", at, new Quaternionf(q).rotateX(tilt), SIZE);
        }

        /** The slabs come up out of the ground round him, one side after the other. */
        public void raise(int ticks) {
            for (int i = 0; i < 4; i++) {
                int side = i;
                stage.play(t -> {
                    if (t == 1 + side * 3) {
                        Stage.push(slabs[side], frame(side, 0f, 0f), ticks);
                        Stage.sound(floor, Sound.BLOCK_PISTON_EXTEND, 1.6f, 0.5f);
                        Stage.sound(floor, Sound.BLOCK_GRINDSTONE_USE, 1.2f, 0.4f);
                    }
                    if (t == 1 + side * 3 + ticks) {
                        Location foot = footOf(side);
                        Vfx.chips(foot, Stage.floor(floor), 14, 0.4);
                        Fx.shock(foot, IRON, 0.5, 4.0, 8);
                        Stage.sound(foot, Sound.BLOCK_ANVIL_LAND, 1.2f, 0.5f);
                        return true;
                    }
                    return false;
                });
            }
        }

        /** Stands at once (an entrance that starts with the shrine already shut). */
        public void stand() {
            for (int i = 0; i < 4; i++) {
                Stage.push(slabs[i], frame(i, 0f, 0f), 0);
            }
        }

        private Location footOf(int i) {
            Vector3f at = side(i).transform(new Vector3f(0, 0, OUT));
            return floor.clone().add(at.x, 0.15, at.z);
        }

        /** Something inside knocks: one slab jumps a hand outward and settles again. */
        public void knock(int i) {
            if (opened || !Stage.alive(slabs[i])) {
                return;
            }
            Stage.push(slabs[i], frame(i, 0.07f, 0f), 2);
            Location foot = footOf(i);
            stage.play(t -> {
                if (t == 3 && !opened) {
                    Stage.push(slabs[i], frame(i, 0f, 0f), 3);
                }
                return t >= 3;
            });
            Vfx.chips(foot, Stage.floor(floor), 8, 0.35);
            Fx.burst(foot.clone().add(0, 3.0, 0), Fx.Bit.MOTE, IRON, 8, 0.2, 0.5, 20);
            Stage.sound(foot, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 2.0f, 0.5f);
            Stage.sound(foot, Sound.BLOCK_CHAIN_BREAK, 1.4f, 0.5f);
        }

        /** The gate gives: front, sides, back fall outward, each a few ticks after the other. */
        public void open() {
            if (opened) {
                return;
            }
            opened = true;
            if (Stage.alive(lid)) {
                // the lid is shoved off first: it tips back over the rear wall and comes down flat behind the box
                stage.play(t -> {
                    if (!Stage.alive(lid)) {
                        return true;
                    }
                    if (t == 1) {
                        Stage.push(lid, lidFrame(1.6f, 0.9f, -0.35f), 4);
                        Stage.sound(floor, Sound.BLOCK_GRINDSTONE_USE, 1.6f, 0.4f);
                    }
                    if (t == 5) {
                        Stage.push(lid, lidFrame(OUT + 3.4f, -wallTop() + LID * 0.13f, 0f, CORNER), 7);
                    }
                    if (t == 12) {
                        Vector3f out = new Quaternionf().rotateY(yawRad + CORNER)
                                .transform(new Vector3f(0, 0, -(OUT + 3.4f + LID * 0.53f)));
                        Location lies = floor.clone().add(out.x, 0.15, out.z);
                        Fx.shock(lies, IRON, 1.0, 7.0, 10);
                        Vfx.chips(lies.clone().add(0, 0.3, 0), Stage.floor(floor), 24, 0.55);
                        Stage.sound(lies, Sound.BLOCK_ANVIL_LAND, 1.6f, 0.45f);
                    }
                    if (t == 56) {
                        Stage.push(lid, lidFrame(OUT + 3.4f, -wallTop() - 2.6f, 0f, CORNER), 16);
                    }
                    if (t >= 73) {
                        stage.remove(lid);
                        return true;
                    }
                    return false;
                });
            }
            int[] order = {0, 1, 3, 2};
            for (int n = 0; n < 4; n++) {
                int i = order[n];
                int delay = 1 + n * 4;
                stage.play(t -> {
                    if (!Stage.alive(slabs[i])) {
                        return true;
                    }
                    if (t == delay) {
                        Stage.push(slabs[i], frame(i, 0.25f, 0f), 5);
                        Stage.sound(footOf(i), Sound.BLOCK_CHAIN_BREAK, 1.6f, 0.5f);
                    }
                    if (t == delay + 5) {
                        Stage.push(slabs[i], frame(i, (float) (Math.PI / 2 - 0.02), 0.25f), 6);
                    }
                    if (t == delay + 11) {
                        Vector3f out = side(i).transform(new Vector3f(0, 0, OUT + SIZE * 0.5f));
                        Location lies = floor.clone().add(out.x, 0.15, out.z);
                        Fx.shock(lies, IRON, 1.0, 8.0, 10);
                        Vfx.wave(lies, Vfx.PALE, 7.0, 12);
                        Vfx.chips(lies.clone().add(0, 0.3, 0), Stage.floor(floor), 30, 0.6);
                        Fx.burst(lies.clone().add(0, 0.8, 0), Fx.Bit.MOTE, IRON, 16, 0.3, 0.6, 26);
                        Stage.sound(lies, Sound.BLOCK_ANVIL_LAND, 1.8f, 0.4f);
                        Stage.sound(lies, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.4f, 0.5f);
                        Stage.sound(lies, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 0.6f);
                    }
                    if (t == delay + 50) {
                        Stage.push(slabs[i], frame(i, (float) (Math.PI / 2 - 0.02), -2.6f), 16);
                    }
                    if (t >= delay + 67) {
                        stage.remove(slabs[i]);
                        return true;
                    }
                    return false;
                });
            }
        }

        public void remove() {
            for (ItemDisplay slab : slabs) {
                stage.remove(slab);
            }
            if (lid != null) {
                stage.remove(lid);
            }
        }
    }

    public Shrine shrine(Location at, float yawDeg) {
        return new Shrine(at, yawDeg);
    }

    /* ================================================================== blade cyclone */

    private Location lastAzure;
    private Location lastCrimson;
    private int cycloneAge;

    public void cycloneBegin(Location feet) {
        lastAzure = null;
        lastCrimson = null;
        cycloneAge = 0;
        Location floor = Stage.ground(feet).add(0, 0.1, 0);
        Fx.shock(floor, IRON, 1.0, 6.0, 10);
    }

    /**
     * One tick of the spin. His blades are down, their points in the floor behind his turn: each draws its own
     * line where it really is ({@code azureTip}, {@code crimsonTip}), the floor sparks and tears where they drag,
     * and the air he pulls round with him shows as flat sweeps. {@code build} is 0..1 while it winds up, 1 while
     * it rages.
     */
    public void cyclone(Location feet, double build, float spinDeg, double radius, Location azureTip, Location crimsonTip) {
        cycloneAge++;
        Location floor = Stage.ground(feet);
        double width = 0.3 + 0.45 * build;
        if (azureTip != null) {
            Location now = azureTip.clone();
            now.setY(Math.max(now.getY(), floor.getY() + 0.15));
            if (lastAzure != null && lastAzure.distanceSquared(now) < 36) {
                Fx.trail(lastAzure, now, AZURE, width, 12);
            }
            lastAzure = now;
        }
        if (crimsonTip != null) {
            Location now = crimsonTip.clone();
            now.setY(Math.max(now.getY(), floor.getY() + 0.15));
            if (lastCrimson != null && lastCrimson.distanceSquared(now) < 36) {
                Fx.trail(lastCrimson, now, CRIMSON, width, 12);
            }
            lastCrimson = now;
        }
        if (cycloneAge % 3 == 0) {
            for (Location tip : new Location[] {lastAzure, lastCrimson}) {
                if (tip == null) {
                    continue;
                }
                Vfx.chips(tip.clone().add(0, 0.15, 0), Stage.floor(floor), 2 + (int) (build * 2), 0.3 + build * 0.3);
                Fx.burst(tip, Fx.Bit.SPARK, WHITE, 2, 0.22, 0.32, 8);
            }
        }
        int every = build < 1.0 ? 5 : 3;
        if (cycloneAge % every == 0) {
            // the wind he spins up: a funnel of two thin strands, one per blade's colour, that widens upward and
            // turns with him (it used to be two flat pale discs at hip and head height, which read as nothing)
            double yaw = Math.toRadians(spinDeg);
            funnel(floor, yaw, AZURE, radius, build);
            funnel(floor, yaw + Math.PI, CRIMSON, radius, build);
        }
        if (build >= 1.0 && cycloneAge % 8 == 0) {
            // what it drags in
            Fx.converge(floor.clone().add(0, 1.4, 0), Fx.Bit.MOTE, Vfx.PALE, 8, radius + 5.0, 0.4, 9);
        }
        if (cycloneAge % 10 == 0) {
            Vfx.wave(floor.clone().add(0, 0.12, 0), IRON, radius, 9);
        }
    }

    private static final int FUNNEL_STEPS = 6;

    /** One strand of the funnel: a helix from his ankles to above his head, narrow at the foot, wide at the top. */
    private static void funnel(Location floor, double phase, Color color, double radius, double build) {
        double height = 2.5 + 4.5 * build;
        double low = 1.6;
        double high = Math.max(low + 0.5, radius * (0.45 + 0.4 * build));
        Location last = null;
        for (int i = 0; i <= FUNNEL_STEPS; i++) {
            double f = i / (double) FUNNEL_STEPS;
            double r = low + (high - low) * f * f;
            double a = phase + f * Math.PI * 1.3;
            Location at = floor.clone().add(Math.cos(a) * r, 0.35 + f * height, Math.sin(a) * r);
            if (last != null) {
                Fx.trail(last, at, color, 0.16 + 0.12 * f, 6);
            }
            last = at;
        }
    }

    /** The spin lets go: one last ring of each colour runs out past its edge. */
    public void cycloneRelease(Location feet, double radius) {
        Location floor = Stage.ground(feet).add(0, 0.1, 0);
        Fx.shock(floor, AZURE, radius * 0.5, radius + 4.0, 10);
        Fx.shock(floor.clone().add(0, 0.05, 0), CRIMSON, radius * 0.3, radius + 2.0, 8);
        Vfx.wave(floor, Vfx.PALE, radius + 4.0, 12);
        lastAzure = null;
        lastCrimson = null;
    }

    /* ================================================================== iron verdict: the cage */

    private static final double HANG = 10.0;
    private static final float BAR = 2.3f;

    /**
     * A cage of gate iron hangs over {@code spot} for {@code tell} ticks while the ground under it shows where it
     * will stand (white for the last beat), then it drops; {@code onLand} runs on impact (damage stays with the
     * director). It stands a moment, and the ground takes it.
     */
    public void verdict(Location spot, double radius, int tell, Runnable onLand) {
        Location floor = Stage.level(Stage.ground(spot));
        Fx.Zone zone = Fx.zone(floor.clone().add(0, 0.05, 0), radius, CRIMSON);
        int bars = 8;
        double ring = radius - 0.2;
        float lintel = (float) (2.0 * ring * Math.sin(Math.PI / bars) / (46.8 / 32.0));
        float top = 38f / 32f * BAR;
        ItemDisplay[] bar = new ItemDisplay[bars];
        ItemDisplay[] beam = new ItemDisplay[bars];
        stage.play(new Stage.Anim() {
            private void place(double lift, int glide) {
                for (int i = 0; i < bars; i++) {
                    double a = Math.PI * 2 * i / bars;
                    Vector3f foot = Stage.v(Math.cos(a) * ring, lift, Math.sin(a) * ring);
                    Stage.push(bar[i], Stage.prop("warden/bar", foot, Stage.yaw(-a), BAR), glide);
                    double mid = a + Math.PI / bars;
                    double inner = ring * Math.cos(Math.PI / bars);
                    Vector3f at = Stage.v(Math.cos(mid) * inner, lift + top, Math.sin(mid) * inner);
                    Stage.push(beam[i], Stage.prop("warden/lintel", at, Stage.yaw(-mid + Math.PI / 2), lintel, 1.4f, 1.4f), glide);
                }
            }

            @Override
            public boolean tick(int t) {
                zone.tick();
                if (t == 1) {
                    for (int i = 0; i < bars; i++) {
                        bar[i] = stage.prop(floor, "warden/bar", null, 15);
                        beam[i] = stage.prop(floor, "warden/lintel", null, 15);
                    }
                    place(HANG + 8, 0);
                    Stage.sound(floor.clone().add(0, HANG, 0), Sound.BLOCK_CHAIN_PLACE, 2.0f, 0.5f);
                }
                if (t == 2) {
                    place(HANG, Math.max(2, tell - 8));
                }
                if (t == tell - 4) {
                    zone.flash();
                    Stage.sound(floor, Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.9f);
                }
                if (t == tell - 3) {
                    place(0, 3);
                    Stage.sound(floor.clone().add(0, HANG * 0.5, 0), Sound.BLOCK_CHAIN_BREAK, 2.0f, 0.5f);
                }
                if (t == tell) {
                    zone.end();
                    Location low = floor.clone().add(0, 0.1, 0);
                    Fx.shock(low, IRON, radius * 0.6, radius + 2.6, 8);
                    Fx.crack(floor.clone().add(0, 0.03, 0), DARK, radius + 0.6, 50);
                    Vfx.chips(low.clone().add(0, 0.2, 0), Stage.floor(floor), 22, 0.5);
                    Fx.burst(low.clone().add(0, 0.5, 0), Fx.Bit.SPARK, WHITE, 10, 0.34, 0.36, 12);
                    Stage.sound(floor, Sound.BLOCK_ANVIL_LAND, 1.6f, 0.5f);
                    Stage.sound(floor, Sound.BLOCK_IRON_DOOR_CLOSE, 1.6f, 0.5f);
                    Stage.sound(floor, Sound.ITEM_MACE_SMASH_GROUND, 1.2f, 0.6f);
                    if (onLand != null) {
                        onLand.run();
                    }
                }
                if (t == tell + 26) {
                    place(-(top + 0.8), 12);
                    Stage.sound(floor, Sound.BLOCK_GRINDSTONE_USE, 1.0f, 0.5f);
                }
                return t >= tell + 39;
            }

            @Override
            public void end() {
                zone.end();
                for (int i = 0; i < bars; i++) {
                    stage.remove(bar[i]);
                    stage.remove(beam[i]);
                }
            }
        });
    }

    /* ================================================================== smash and rebuke */

    /**
     * His azure blade is rammed into the path: the floor breaks where its point went in ({@code tip}), and the
     * ring of the blow runs out from him to its reach.
     */
    public void smash(Location at, double radius, Location tip) {
        Location floor = Stage.ground(at);
        Location low = floor.clone().add(0, 0.1, 0);
        Location struck = Stage.ground(tip.clone().add(0, 1.0, 0)).add(0, 0.05, 0);
        Fx.crack(struck, DARK, 3.6, 50);
        Fx.shock(struck, AZURE, 0.4, 3.2, 6);
        Fx.burst(struck.clone().add(0, 0.4, 0), Fx.Bit.SPARK, AZURE, 12, 0.4, 0.4, 14);
        Vfx.chips(struck.clone().add(0, 0.3, 0), Stage.floor(floor), 24, 0.7);
        Fx.shock(low, CRIMSON, radius * 0.25, radius, 8);
        Fx.shock(low.clone().add(0, 0.05, 0), WHITE, radius * 0.1, radius * 0.6, 6);
        Fx.crack(floor.clone().add(0, 0.03, 0), DARK, radius * 0.8, 40);
    }

    /**
     * Both blades into the floor: a ring that runs out from {@code centre} to {@code maxRadius} in {@code ticks};
     * its radius at tick k is {@code 1 + (maxRadius - 1) * k / ticks}, the front the director hits players on.
     */
    public void shockwave(Location centre, double maxRadius, int ticks, Location azureTip, Location crimsonTip) {
        Location floor = Stage.ground(centre);
        Location low = floor.clone().add(0, 0.12, 0);
        Fx.shock(low, IRON, 1.0, maxRadius, ticks);
        Fx.shock(low.clone().add(0, 0.2, 0), WHITE, 0.6, maxRadius - 0.4, ticks);
        Fx.crack(floor.clone().add(0, 0.03, 0), DARK, maxRadius * 0.6, 50);
        Vfx.chips(floor.clone().add(0, 0.3, 0), Stage.floor(floor), 28, 0.7);
        for (Location tip : new Location[] {azureTip, crimsonTip}) {
            if (tip == null) {
                continue;
            }
            Location struck = Stage.ground(tip).add(0, 0.05, 0);
            Fx.crack(struck, DARK, 2.6, 50);
            Fx.burst(struck.clone().add(0, 0.4, 0), Fx.Bit.SPARK, tip == azureTip ? AZURE : CRIMSON, 8, 0.4, 0.4, 14);
        }
        // grit thrown up along the front as it runs
        stage.play(t -> {
            if (t > ticks) {
                return true;
            }
            double r = 1.0 + (maxRadius - 1.0) * t / ticks;
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            for (int i = 0; i < 4; i++) {
                double a = rng.nextDouble(Math.PI * 2);
                Vfx.chips(floor.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), Stage.floor(floor), 2, 0.4);
            }
            return false;
        });
    }

    /* ================================================================== judgment: the crimson blade from the sky */

    private Sword judgment;
    private boolean judgmentBusy;

    public boolean judgmentAway() {
        return judgment != null && judgment.alive();
    }

    /** His crimson blade leaves his fist ({@code hand}, {@code tip}: where he held it) and climbs over {@code focus}. */
    public void judgmentCast(Location hand, Location tip, Location focus) {
        judgmentOff();
        judgment = sword(false, tip);
        judgment.inHand(hand, tip, 0);
        judgmentBusy = true;
        Sword sword = judgment;
        Location from = tip.clone();
        Vector hiltFrom = sword.hilt();
        Stage.sound(hand, Sound.ITEM_TRIDENT_THROW, 2.0f, 0.5f);
        Stage.sound(hand, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.6f, 0.4f);
        stage.play(t -> {
            if (!sword.alive() || sword != judgment) {
                return true;
            }
            double u = Stage.ease(Math.min(1.0, t / 14.0));
            Location over = Stage.ground(focus).add(0, HOVER, 0);
            Location at = from.clone().add(over.toVector().subtract(from.toVector()).multiply(u));
            Vector hilt = hiltFrom.clone().multiply(1.0 - u).add(new Vector(0, 1, 0).multiply(u));
            Location before = sword.grip();
            sword.set(at, hilt, SWORD * 0.8f, 1);
            Fx.trail(before, sword.grip(), CRIMSON, 0.6, 8);
            if (t >= 14) {
                judgmentBusy = false;
                return true;
            }
            return false;
        });
    }

    private static final double HOVER = 13.0;

    /**
     * The blade hangs point down over the marked ground and follows it; with {@code charge} 0..1 (the zone has
     * locked) it sinks toward it and shakes.
     */
    public void judgmentHover(Location focus, double charge) {
        if (judgment == null || judgmentBusy || !judgment.alive()) {
            return;
        }
        Location floor = Stage.ground(focus);
        double shake = charge > 0 ? Math.sin(age * 1.7) * 0.12 * charge : 0;
        Location at = floor.clone().add(shake, HOVER - 5.0 * charge, -shake);
        judgment.set(at, new Vector(0, 1, 0), SWORD * 0.8f, 2);
        if (age % 4 == 0) {
            Fx.rise(at, Fx.Bit.SPARK, charge > 0 ? WHITE : CRIMSON, 1, 0.3, 0.34, 12);
        }
        if (charge > 0 && age % 3 == 0) {
            Fx.trail(at, floor.clone().add(0, 0.2, 0), CRIMSON, 0.08 + 0.1 * charge, 4);
        }
    }

    /** It comes down: into the ground at {@code focus} in {@code ticks}. The blast is {@link #judgment}. */
    public void judgmentFall(Location focus, int ticks) {
        if (judgment == null || !judgment.alive()) {
            return;
        }
        Location floor = Stage.ground(focus);
        Location from = judgment.point();
        judgment.set(floor.clone().add(0, -0.25 * LENGTH * SWORD * 0.8f, 0), new Vector(0, 1, 0), SWORD * 0.8f, ticks);
        Fx.trail(from.clone().add(0, 6, 0), floor.clone().add(0, 6, 0), CRIMSON, 1.1, 10);
        Stage.sound(from, Sound.ITEM_TRIDENT_RIPTIDE_3, 2.0f, 0.5f);
    }

    /** The judgment lands: the ground breaks under the blade and its light runs out to the edge of the zone. */
    public void judgment(Location focus, double radius) {
        Location floor = Stage.ground(focus);
        Location low = floor.clone().add(0, 0.12, 0);
        Fx.shock(low, CRIMSON, 0.6, radius, 8);
        Fx.shock(low.clone().add(0, 0.06, 0), WHITE, 0.3, radius * 0.75, 6);
        Fx.shock(low.clone().add(0, 0.03, 0), AZURE, radius * 0.5, radius + 9.0, 14);
        Fx.seal(low, Fx.Mark.VERDICT, CRIMSON, radius * 0.4, radius, 12);
        Fx.crack(floor.clone().add(0, 0.03, 0), DARK, radius, 80);
        Vfx.burst(floor.clone().add(0, 1.4, 0), WHITE, radius * 1.2, 12);
        Vfx.pillar(low, CRIMSON, 1.2, 14.0, 12);
        Vfx.wave(low, CRIMSON, radius + 2.0, 14);
        Vfx.chips(floor.clone().add(0, 0.4, 0), Stage.floor(floor), 40, 0.9);
        Fx.burst(floor.clone().add(0, 1.0, 0), Fx.Bit.SPARK, CRIMSON, 24, 0.6, 0.44, 20);
    }

    /** The blade tears out of the ground and flies back into his fist. */
    public void judgmentReturn(Supplier<Location> hand, Supplier<Location> tip, Runnable onArrive) {
        Sword sword = judgment;
        if (sword == null || !sword.alive()) {
            judgment = null;
            if (onArrive != null) {
                onArrive.run();
            }
            return;
        }
        judgmentBusy = true;
        swordFly(sword, hand, tip, 12, () -> {
            sword.remove();
            if (judgment == sword) {
                judgment = null;
            }
            judgmentBusy = false;
            if (onArrive != null) {
                onArrive.run();
            }
        });
    }

    /** Takes the judgment blade away at once (he died, or was removed, while it was out of his hand). */
    public void judgmentOff() {
        if (judgment != null) {
            judgment.remove();
            judgment = null;
        }
        judgmentBusy = false;
    }

    /** The judgment blade while it is out of his hand (where it hangs, how it points); null while he holds it. */
    public Sword judgmentSword() {
        return judgmentAway() ? judgment : null;
    }

    /** The blade stands in the ground it judged and still burns: a few sparks off it until he calls it back. */
    public void judgmentSmoulder(Location focus) {
        if (judgment == null || !judgment.alive() || age % 4 != 0) {
            return;
        }
        Location floor = Stage.ground(focus);
        Fx.rise(floor.clone().add(0, 0.4, 0), Fx.Bit.EMBER, CRIMSON, 2, 0.8, 0.36, 16);
        Fx.burst(judgment.grip(), Fx.Bit.SPARK, WHITE, 1, 0.2, 0.3, 10);
    }

    /* ================================================================== his end: his own two swords */

    /** A blade leaves his fist: sparks where his grip was. */
    public void slip(Sword sword) {
        Location grip = sword.grip();
        Fx.burst(grip, Fx.Bit.SPARK, sword.color(), 8, 0.3, 0.36, 12);
        Stage.sound(grip, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.4f, 0.5f);
        Stage.sound(grip, Sound.BLOCK_CHAIN_BREAK, 1.2f, 0.6f);
    }

    /** The wake behind a sword that moves by itself: from where its grip was a tick ago to where it is. */
    public void wake(Sword sword, Location before) {
        Location now = sword.grip();
        if (before == null || before.getWorld() != now.getWorld()) {
            return;
        }
        double d = before.distanceSquared(now);
        if (d > 0.01 && d < 100) {
            Fx.trail(before, now, sword.color(), 0.5, 8);
        }
    }

    /** The two points over his neck hold back what they are about to do: it arcs between them. */
    public void strain(Sword azure, Sword crimson, double build) {
        Location a = azure.point();
        Location c = crimson.point();
        if (age % 3 == 0) {
            Vfx.bolt(a, c, WHITE, 4);
        }
        if (age % 2 == 0) {
            Fx.burst(a, Fx.Bit.SPARK, AZURE, 1 + (int) (build * 2), 0.24, 0.32, 8);
            Fx.burst(c, Fx.Bit.SPARK, CRIMSON, 1 + (int) (build * 2), 0.24, 0.32, 8);
        }
    }

    /** The cut: his two blades cross in his neck. */
    public void cut(Location neck) {
        Fx.shock(neck, WHITE, 0.5, 8.0, 8);
        Fx.shock(neck.clone().add(0, 0.12, 0), AZURE, 0.4, 5.5, 10);
        Fx.shock(neck.clone().add(0, -0.12, 0), CRIMSON, 0.4, 4.5, 10);
        Vfx.burst(neck, WHITE, 6.0, 12);
        Fx.gash(neck, AZURE, 10.0, 38f, 8);
        Fx.gash(neck, CRIMSON, 10.0, -38f, 8);
        Fx.burst(neck, Fx.Bit.SPARK, WHITE, 22, 0.6, 0.44, 18);
        shards(neck.clone().add(0, 1.4, 0), 28, 0.7);
    }

    /** What held him together runs out of the cut: sparks of his two colours, pale motes that sink. */
    public void leak(Location neck) {
        if (age % 4 == 0) {
            Fx.fountain(neck, Fx.Bit.SPARK, age % 8 == 0 ? AZURE : CRIMSON, 3, 0.34, 0.34, 16);
        }
        if (age % 6 == 0) {
            Fx.drift(neck, Fx.Bit.MOTE, Vfx.PALE, 3, 1.0, new Vector(0, -0.06, 0), 0.4, 26);
        }
    }

    /* ================================================================== reeling */

    /** A slow ring turns over his helm for {@code ticks}: the opening after a big move. */
    public void dazed(Location head, int ticks) {
        Fx.Ring ring = Fx.disc(head, Fx.UP, Fx.Mark.SWIRL, Vfx.PALE, 0.6, 0.0);
        ring.pose(2.4, 1.0, 220, 6);
        stage.play(new Stage.Anim() {
            @Override
            public boolean tick(int t) {
                if (t % 4 == 0) {
                    ring.pose(2.4, 1.0 + t * 0.22, 220, 4);
                }
                if (t % 6 == 0) {
                    double a = t * 0.5;
                    Vfx.spark(head.clone().add(Math.cos(a) * 2.2, 0.2, Math.sin(a) * 2.2), t % 12 == 0 ? AZURE : CRIMSON, 0.7);
                }
                return t >= ticks;
            }

            @Override
            public void end() {
                ring.end();
            }
        });
    }

    /* ================================================================== halos: the rings on the floor */

    /** Tones for {@link #halo}: azure (tracking), crimson (danger), white (about to land), iron (the shock ring). */
    public static final int AZURE_TONE = 0;
    public static final int CRIMSON_TONE = 1;
    public static final int WHITE_TONE = 2;
    public static final int IRON_TONE = 3;

    private static Color tone(int tone) {
        return switch (tone) {
            case CRIMSON_TONE -> CRIMSON;
            case WHITE_TONE -> WHITE;
            case IRON_TONE -> IRON;
            default -> AZURE;
        };
    }

    /**
     * Places (or moves) the named danger zone: a rim on the floor with a slow swirl inside it. Call it every tick
     * it should stay; {@link #haloOff} drops it.
     */
    public void halo(String name, Location centre, double radius, int tone) {
        ring(name, centre, radius, tone, true);
    }

    /** A bare rim (a clock that fills toward the edge of a zone). */
    public void rim(String name, Location centre, double radius, int tone) {
        ring(name, centre, radius, tone, false);
    }

    private void ring(String name, Location centre, double radius, int tone, boolean filled) {
        Halo halo = halos.get(name);
        if (halo != null && (age - halo.born > 150 || halo.at.getWorld() != centre.getWorld())) {
            halo.remove();
            halo = null;
        }
        if (halo == null) {
            halo = new Halo(centre, radius, tone, filled);
            halos.put(name, halo);
        }
        halo.set(centre, radius, tone);
    }

    public void haloOff(String name) {
        Halo halo = halos.remove(name);
        if (halo != null) {
            halo.remove();
        }
    }

    /** A flat ring on the floor in the fight's one language; never an outline, so it is not seen through the ground. */
    private final class Halo {
        private final Fx.Ring rim;
        private final Fx.Ring fill;
        private final int born = age;
        private Location at;
        private double radius;
        private int tone;

        Halo(Location centre, double radius, int tone, boolean filled) {
            this.at = Stage.ground(centre).add(0, 0.06, 0);
            this.radius = radius;
            this.tone = tone;
            Color color = WardenFx.tone(tone);
            this.fill = filled ? Fx.disc(at, Fx.UP, Fx.Mark.SWIRL, color, radius * 0.5, 0.0) : null;
            this.rim = Fx.disc(at, Fx.UP, Fx.Mark.RING, color, radius * 0.5, 0.03);
            rim.pose(radius, 0, 255, 3);
            if (fill != null) {
                fill.pose(radius * 0.96, 0.6, 150, 3);
            }
        }

        void set(Location centre, double radius, int tone) {
            Location to = Stage.ground(centre).add(0, 0.06, 0);
            if (to.distanceSquared(at) > 0.0025) {
                at = to;
                rim.move(to);
                if (fill != null) {
                    fill.move(to);
                }
            }
            if (tone != this.tone) {
                this.tone = tone;
                Color color = WardenFx.tone(tone);
                rim.tint(color);
                if (fill != null) {
                    fill.tint(color);
                }
            }
            boolean resized = Math.abs(radius - this.radius) > 0.02;
            this.radius = radius;
            if (resized) {
                rim.pose(radius, 0, 255, 2);
            }
            if (fill != null && (resized || (age - born) % 4 == 0)) {
                fill.pose(radius * 0.96, 0.6 + (age - born) * 0.09, tone == WHITE_TONE ? 255 : 150, resized ? 2 : 4);
            }
        }

        void remove() {
            rim.end();
            if (fill != null) {
                fill.end();
            }
        }
    }

    /** Free ticks for whoever needs a moment on this stage (a one-off beat of the director). */
    public void later(int ticks, Runnable run) {
        stage.play(t -> {
            if (t < ticks) {
                return false;
            }
            run.run();
            return true;
        });
    }

    /** A burst of gate iron: shards of his helm, or of what he was. */
    public void shards(Location at, int count, double speed) {
        List<Color> tints = new ArrayList<>(List.of(IRON, IRON, AZURE, CRIMSON));
        for (Color tint : tints) {
            Fx.burst(at, Fx.Bit.SHARD, tint, Math.max(1, count / 4), speed, 0.6, 26);
        }
    }
}
