package de.aetherion.bossengine.body;

import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How a boss body moves: what it does on its own (breathing, the head following its target, walking in step with
 * the ground it covers, cloth and sacks swinging behind) and the moves a fight plays over that (a windup held
 * until the blow, the blow, a slam, a roar, a stagger, a death).
 *
 * <p>A move is a few key poses over its length; between them every bone eases, and a move blends in and out of
 * the walking underneath, so nothing snaps. Angles are the forge's: a limb's pitch swings it forward, a spine's
 * pitch leans it back, yaw turns left, the left arm's roll lifts it away from the body (the right arm's negative
 * roll does), a jaw opens with negative pitch and a knee bends with negative pitch.
 *
 * <p>Two families share the names of the moves: HUMANOID (troll, lurker, archer, the Pathwarden) and BIRD
 * (McNugget: the wings are its arms and the neck is its chest). A body that lacks a bone simply does not move it.
 */
final class BodyMoves {

    private static final float NA = Float.NaN;
    private static final int BLEND_IN = 3;
    private static final int BLEND_OUT = 6;
    /** Where in "draw" and "volley" the string hand has the string (strung bow) and holds it half drawn. */
    static final float DRAW_NOCK = 0.3f;
    static final float DRAW_HALF = 0.62f;

    static final class Key {
        final float time;
        float lift = NA;
        float lean = NA;
        final Map<String, float[]> rot = new HashMap<>();

        Key(float time) {
            this.time = time;
        }

        Key lift(float hipShare) {
            this.lift = hipShare;
            return this;
        }

        Key lean(float degrees) {
            this.lean = degrees;
            return this;
        }

        Key b(String bone, float pitch, float yaw, float roll) {
            rot.put(bone, new float[] {pitch, yaw, roll});
            return this;
        }

        Key like(Key other) {
            this.lift = other.lift;
            this.lean = other.lean;
            for (Map.Entry<String, float[]> e : other.rot.entrySet()) {
                rot.put(e.getKey(), e.getValue().clone());
            }
            return this;
        }
    }

    static final class Clip {
        final String name;
        /** Keeps its last pose until another move starts or the body is released. */
        final boolean hold;
        final List<Key> keys = new ArrayList<>();
        final List<String> bones = new ArrayList<>();

        Clip(String name, boolean hold) {
            this.name = name;
            this.hold = hold;
        }

        Key key(float time) {
            Key k = new Key(time);
            keys.add(k);
            return k;
        }

        Clip done() {
            for (Key k : keys) {
                for (String bone : k.rot.keySet()) {
                    if (!bones.contains(bone)) {
                        bones.add(bone);
                    }
                }
            }
            return this;
        }
    }

    static final Map<String, Clip> HUMANOID = new HashMap<>();
    static final Map<String, Clip> BIRD = new HashMap<>();
    /** A move a family has no pose for is played as its nearest kin. */
    static final Map<String, String> KIN = Map.ofEntries(Map.entry("draw", "windup"), Map.entry("loose", "strike"),
            Map.entry("reach", "windup"), Map.entry("snap", "strike"), Map.entry("spread", "roar"),
            Map.entry("leap", "windup"), Map.entry("fall", "leap"), Map.entry("land", "slam"),
            Map.entry("hoist", "roar"), Map.entry("emerge", "roar"), Map.entry("unfurl", "roar"),
            Map.entry("rage", "roar"), Map.entry("cross", "roar"), Map.entry("kneel", "stagger"),
            Map.entry("rise", "roar"), Map.entry("hatch", "roar"), Map.entry("shake", "stagger"),
            Map.entry("scratch", "windup"), Map.entry("volley", "roar"), Map.entry("seized", "stagger"),
            Map.entry("claw", "stagger"), Map.entry("lastgrasp", "roar"), Map.entry("skyloose", "strike"), Map.entry("whirl", "roar"),
            Map.entry("cast", "windup"), Map.entry("condemn", "strike"), Map.entry("poise", "windup"),
            Map.entry("ram", "strike"), Map.entry("rebuke", "slam"), Map.entry("flutter", "roar"));

    static {
        humanoid();
        warden();
        frostbound();
        sovereign();
        bird();
    }

    private static void put(Map<String, Clip> family, Clip clip) {
        family.put(clip.name, clip.done());
    }

    private static void humanoid() {
        // one arm goes up and back, the body winds round behind it and waits
        Clip windup = new Clip("windup", true);
        windup.key(0f);
        windup.key(0.55f).lift(-0.03f).b("chest", 8, -20, 0).b("head", -5, 15, 0).b("jaw", -10, 0, 0)
                .b("arm_r", 120, 0, -15).b("fore_r", 50, 0, 0).b("arm_l", -20, 0, 15).b("fore_l", 30, 0, 0)
                .b("leg_l", 14, 0, 0).b("shin_l", -12, 0, 0).b("leg_r", -14, 0, 0).b("shin_r", -6, 0, 0);
        Key raised = windup.key(1f).lift(-0.05f).lean(3).b("chest", 14, -28, 0).b("head", -8, 22, 0)
                .b("jaw", -18, 0, 0).b("arm_r", 165, 0, -20).b("fore_r", 35, 0, 0).b("arm_l", -30, 0, 22)
                .b("fore_l", 40, 0, 0).b("leg_l", 14, 0, 0).b("shin_l", -12, 0, 0).b("leg_r", -14, 0, 0)
                .b("shin_r", -6, 0, 0);
        put(HUMANOID, windup);

        // ... and comes down through the target; the body follows the arm, then gathers itself
        Clip strike = new Clip("strike", false);
        strike.key(0f).like(raised);
        Key landed = strike.key(0.3f).lift(-0.12f).lean(-6).b("chest", -22, 18, 0).b("head", 5, -10, 0)
                .b("jaw", -25, 0, 0).b("arm_r", 32, 0, -4).b("fore_r", 8, 0, 0).b("arm_l", -35, 0, 25)
                .b("fore_l", 20, 0, 0).b("leg_l", -10, 0, 0).b("shin_l", -4, 0, 0).b("leg_r", 22, 0, 0)
                .b("shin_r", -18, 0, 0);
        strike.key(0.6f).like(landed).b("arm_r", 14, 0, -2);
        strike.key(1f);
        put(HUMANOID, strike);

        // both fists over the head, then into the ground
        Clip slam = new Clip("slam", false);
        slam.key(0f).lift(0.02f).lean(4).b("chest", 16, 0, 0).b("head", 10, 0, 0).b("jaw", -20, 0, 0)
                .b("arm_l", 170, 0, 10).b("arm_r", 170, 0, -10).b("fore_l", 20, 0, 0).b("fore_r", 20, 0, 0);
        Key down = slam.key(0.35f).lift(-0.2f).lean(-8).b("chest", -32, 0, 0).b("head", -5, 0, 0).b("jaw", -30, 0, 0)
                .b("arm_l", 25, 0, 5).b("arm_r", 25, 0, -5).b("fore_l", 10, 0, 0).b("fore_r", 10, 0, 0)
                .b("leg_l", 25, 0, 0).b("shin_l", -45, 0, 0).b("leg_r", 25, 0, 0).b("shin_r", -45, 0, 0);
        slam.key(0.65f).like(down);
        slam.key(1f);
        put(HUMANOID, slam);

        // a crouch, then stretched out through the air
        Clip leap = new Clip("leap", true);
        leap.key(0f).lift(-0.15f).b("chest", -20, 0, 0).b("arm_l", -40, 0, 10).b("arm_r", -40, 0, -10)
                .b("leg_l", 40, 0, 0).b("shin_l", -70, 0, 0).b("leg_r", 40, 0, 0).b("shin_r", -70, 0, 0);
        leap.key(0.4f).lean(-10).b("chest", 10, 0, 0).b("head", -15, 0, 0).b("jaw", -25, 0, 0)
                .b("arm_l", 150, 0, 15).b("arm_r", 150, 0, -15).b("fore_l", 15, 0, 0).b("fore_r", 15, 0, 0)
                .b("leg_l", -18, 0, 0).b("shin_l", -25, 0, 0).b("leg_r", -8, 0, 0).b("shin_r", -40, 0, 0);
        leap.key(1f).lean(-10).b("chest", 10, 0, 0).b("head", -15, 0, 0).b("jaw", -25, 0, 0)
                .b("arm_l", 160, 0, 15).b("arm_r", 160, 0, -15).b("fore_l", 15, 0, 0).b("fore_r", 15, 0, 0)
                .b("leg_l", -18, 0, 0).b("shin_l", -25, 0, 0).b("leg_r", -8, 0, 0).b("shin_r", -40, 0, 0);
        put(HUMANOID, leap);

        // chest out, arms wide, head back, the jaw as far open as it goes
        Clip roar = new Clip("roar", false);
        roar.key(0f);
        Key open = roar.key(0.22f).lift(0.03f).lean(5).b("chest", 18, 0, 0).b("head", 25, 0, 0).b("jaw", -42, 0, 0)
                .b("arm_l", -15, 0, 48).b("arm_r", -15, 0, -48).b("fore_l", 38, 0, 0).b("fore_r", 38, 0, 0)
                .b("leg_l", 6, 0, 0).b("leg_r", -6, 0, 0);
        roar.key(0.5f).like(open).b("head", 30, 6, 0).b("chest", 20, 3, 0);
        roar.key(0.78f).like(open).b("head", 27, -6, 0).b("chest", 19, -3, 0);
        roar.key(1f);
        put(HUMANOID, roar);

        // knocked silly: bent over, head hanging, arms loose, knees soft
        Clip stagger = new Clip("stagger", true);
        stagger.key(0f).lean(6).b("chest", 14, 0, 0).b("head", 18, 0, 0).b("arm_l", 20, 0, 30).b("arm_r", 20, 0, -30);
        Key reeling = stagger.key(0.2f).lift(-0.18f).lean(-5).b("chest", -25, 0, 6).b("head", -30, 0, -8)
                .b("jaw", -15, 0, 0).b("arm_l", 10, 0, 8).b("arm_r", 10, 0, -8).b("fore_l", 15, 0, 0)
                .b("fore_r", 15, 0, 0).b("leg_l", 20, 0, 0).b("shin_l", -40, 0, 0).b("leg_r", -10, 0, 0)
                .b("shin_r", -25, 0, 0);
        stagger.key(0.6f).like(reeling).b("chest", -22, 0, -6).b("head", -27, 0, 8);
        stagger.key(1f).like(reeling);
        put(HUMANOID, stagger);

        // The bow as an archer draws it: the string hand finds the string while the bow is still low, then the bow
        // arm pushes out as the hand pulls back. The angles are solved against the archer's own rig, so the hand
        // lies on the string of the bow part that shows at each key (strung, half drawn, full drawn).
        Clip draw = new Clip("draw", true);
        draw.key(0f);
        draw.key(DRAW_NOCK).b("chest", 2, -8, 0).b("head", -6, 8, 0).b("arm_l", 36, -10, 0).b("fore_l", 61, 0, 0)
                .b("arm_r", 46, 5, 30).b("fore_r", 37, 0, 0).b("leg_l", 8, 0, 0).b("leg_r", -8, 0, 0);
        draw.key(DRAW_HALF).b("chest", 2, -14, 0).b("head", 0, 14, 0).b("arm_l", 75, 6, 0).b("fore_l", 27, 0, 0)
                .b("arm_r", 82, 46, 1).b("fore_r", 14, 0, 0).b("leg_l", 12, 0, 0).b("leg_r", -12, 0, 0);
        Key drawn = draw.key(1f).lean(2).b("chest", 2, -29, 0).b("head", 0, 29, 0).b("arm_l", 100, 29, 0)
                .b("fore_l", 2, 0, 0).b("arm_r", 71, 68, 0).b("fore_r", 54, 0, 0).b("leg_l", 12, 0, 0)
                .b("leg_r", -12, 0, 0);
        put(HUMANOID, draw);

        // the string hand flies back along the arrow's line, the bow arm holds a beat, then both come down
        Clip loose = new Clip("loose", false);
        loose.key(0f).like(drawn);
        Key loosed = loose.key(0.16f).lean(2).b("chest", 2, -27, 0).b("head", 0, 27, 0).b("arm_l", 100, 27, 0)
                .b("fore_l", 2, 0, 0).b("arm_r", 54, 77, 0).b("fore_r", 86, 0, 0).b("leg_l", 12, 0, 0)
                .b("leg_r", -12, 0, 0);
        loose.key(0.45f).like(loosed).b("arm_r", 50, 76, 6).b("fore_r", 92, 0, 0);
        loose.key(0.75f).b("chest", 1, -12, 0).b("head", 0, 12, 0).b("arm_l", 52, 10, 0).b("fore_l", 24, 0, 0)
                .b("arm_r", 30, 30, 0).b("fore_r", 40, 0, 0).b("leg_l", 6, 0, 0).b("leg_r", -6, 0, 0);
        loose.key(1f);
        put(HUMANOID, loose);

        // both arms out for whoever is marked, rising as it reaches
        Clip reach = new Clip("reach", true);
        reach.key(0f);
        Key reached = reach.key(1f).lift(0.1f).lean(-4).b("chest", -12, 0, 0).b("head", 10, 0, 0).b("jaw", -35, 0, 0)
                .b("arm_l", 85, 0, 12).b("arm_r", 95, 0, -12).b("fore_l", 15, 0, 0).b("fore_r", 10, 0, 0);
        put(HUMANOID, reach);

        Clip snap = new Clip("snap", false);
        snap.key(0f).like(reached);
        Key shut = snap.key(0.3f).lift(-0.1f).lean(-10).b("chest", -26, 0, 0).b("head", -6, 0, 0).b("jaw", 2, 0, 0)
                .b("arm_l", 42, 0, -16).b("arm_r", 42, 0, 16).b("fore_l", 60, 0, 0).b("fore_r", 60, 0, 0);
        snap.key(0.6f).like(shut);
        snap.key(1f);
        put(HUMANOID, snap);

        // arms straight out to the sides: the body turns under them
        Clip spread = new Clip("spread", true);
        spread.key(0f);
        spread.key(1f).lift(-0.08f).b("chest", 5, 0, 0).b("head", -6, 0, 0).b("arm_l", 20, 0, 82)
                .b("arm_r", 20, 0, -82).b("fore_l", 0, 0, 0).b("fore_r", 0, 0, 0).b("leg_l", 10, 0, 6)
                .b("shin_l", -18, 0, 0).b("leg_r", 10, 0, -6).b("shin_r", -18, 0, 0);
        put(HUMANOID, spread);

        // reels, drops to its knees, sags forward
        Clip death = new Clip("death", true);
        death.key(0f);
        death.key(0.3f).like(reeling);
        death.key(0.65f).lift(-0.46f).lean(-4).b("chest", -15, 0, 0).b("head", -35, 0, 0).b("jaw", -30, 0, 0)
                .b("arm_l", 5, 0, 6).b("arm_r", 5, 0, -6).b("fore_l", 10, 0, 0).b("fore_r", 10, 0, 0)
                .b("leg_l", 62, 0, 0).b("shin_l", -112, 0, 0).b("leg_r", 22, 0, 0).b("shin_r", -100, 0, 0);
        death.key(1f).lift(-0.5f).lean(-12).b("chest", -50, 0, 4).b("head", -40, 0, 0).b("jaw", -34, 0, 0)
                .b("arm_l", 28, 0, 10).b("arm_r", 28, 0, -10).b("fore_l", 6, 0, 0).b("fore_r", 6, 0, 0)
                .b("leg_l", 62, 0, 0).b("shin_l", -112, 0, 0).b("leg_r", 22, 0, 0).b("shin_r", -100, 0, 0);
        put(HUMANOID, death);

        entrances();
    }

    /** The moves of an entrance, a turning point and an end: what a boss does when it is not fighting. */
    private static void entrances() {
        // dropping out of the sky feet first: arms flung up, the head down at where it will land
        Clip fall = new Clip("fall", true);
        Key dropping = fall.key(0f).lean(-6).b("chest", -8, 0, 0).b("head", -20, 0, 0).b("jaw", -25, 0, 0)
                .b("arm_l", 150, 0, 30).b("arm_r", 165, 0, -22).b("fore_l", 20, 0, 0).b("fore_r", 12, 0, 0)
                .b("leg_l", 18, 0, 0).b("shin_l", -40, 0, 0).b("leg_r", -6, 0, 0).b("shin_r", -30, 0, 0);
        fall.key(1f).like(dropping);
        put(HUMANOID, fall);

        // the landing: one knee and one fist in the ground, held, then it stands up out of its own crater
        Clip land = new Clip("land", false);
        Key crater = land.key(0f).lift(-0.44f).lean(-10).b("chest", -34, 0, 0).b("head", -28, 0, 0)
                .b("jaw", -8, 0, 0).b("arm_r", 38, 0, -6).b("fore_r", 6, 0, 0).b("arm_l", -30, 0, 28)
                .b("fore_l", 50, 0, 0).b("leg_l", 68, 0, 0).b("shin_l", -112, 0, 0).b("leg_r", 26, 0, 0)
                .b("shin_r", -98, 0, 0);
        land.key(0.5f).like(crater).b("head", -18, 0, 0);
        land.key(0.82f).lift(-0.12f).lean(-3).b("chest", -12, 0, 0).b("head", 6, 0, 0).b("arm_r", 12, 0, -4)
                .b("arm_l", -8, 0, 10).b("fore_l", 20, 0, 0).b("leg_l", 22, 0, 0).b("shin_l", -30, 0, 0)
                .b("leg_r", 8, 0, 0).b("shin_r", -18, 0, 0);
        land.key(1f);
        put(HUMANOID, land);

        // what it carries goes straight up over its head, and stays there
        Clip hoist = new Clip("hoist", true);
        hoist.key(0f);
        Key high = hoist.key(0.6f).lift(0.02f).lean(4).b("chest", 14, 0, 0).b("head", 16, 0, 0).b("jaw", -30, 0, 0)
                .b("arm_r", 172, 0, -8).b("fore_r", 6, 0, 0).b("arm_l", -12, 0, 26).b("fore_l", 46, 0, 0)
                .b("leg_l", 8, 0, 0).b("leg_r", -8, 0, 0);
        hoist.key(1f).like(high).b("arm_r", 178, 0, -6).b("head", 20, 0, 0);
        put(HUMANOID, hoist);

        // out of the ground: first only the arms, groping; the hands come down on the rim; then it hauls itself up
        Clip emerge = new Clip("emerge", false);
        Key groping = emerge.key(0f).b("chest", 6, 0, 0).b("head", 22, 0, 0).b("jaw", -20, 0, 0)
                .b("arm_l", 176, 0, 8).b("arm_r", 176, 0, -8).b("fore_l", 8, 0, 0).b("fore_r", 8, 0, 0);
        emerge.key(0.16f).like(groping).b("arm_l", 164, 0, 20).b("arm_r", 172, 0, -2).b("fore_l", 24, 0, 0);
        emerge.key(0.32f).like(groping).b("arm_l", 174, 0, 4).b("arm_r", 162, 0, -22).b("fore_r", 26, 0, 0);
        emerge.key(0.42f).b("chest", -18, 0, 0).b("head", -10, 0, 0).b("jaw", -12, 0, 0)
                .b("arm_l", 96, 0, 22).b("arm_r", 96, 0, -22).b("fore_l", 20, 0, 0).b("fore_r", 20, 0, 0);
        emerge.key(0.8f).b("chest", -26, 0, 0).b("head", 12, 0, 0).b("jaw", -35, 0, 0)
                .b("arm_l", 40, 0, 24).b("arm_r", 40, 0, -24).b("fore_l", 30, 0, 0).b("fore_r", 30, 0, 0);
        emerge.key(1f);
        put(HUMANOID, emerge);

        // curled round itself, arms crossed over the chest; then it opens to its full height, head back
        Clip unfurl = new Clip("unfurl", false);
        Key curled = unfurl.key(0f).lift(-0.2f).lean(-14).b("chest", -46, 0, 0).b("head", -40, 0, 0)
                .b("arm_l", 62, 0, -28).b("arm_r", 62, 0, 28).b("fore_l", 95, 0, 0).b("fore_r", 95, 0, 0)
                .b("leg_l", 30, 0, 0).b("shin_l", -52, 0, 0).b("leg_r", 30, 0, 0).b("shin_r", -52, 0, 0);
        unfurl.key(0.35f).like(curled);
        Key opened = unfurl.key(0.62f).lift(0.06f).lean(5).b("chest", 20, 0, 0).b("head", 26, 0, 0)
                .b("jaw", -40, 0, 0).b("arm_l", -10, 0, 60).b("arm_r", -10, 0, -60).b("fore_l", 20, 0, 0)
                .b("fore_r", 20, 0, 0);
        unfurl.key(0.86f).like(opened).b("head", 30, 5, 0);
        unfurl.key(1f);
        put(HUMANOID, unfurl);

        // it beats its chest, one fist after the other, and ends with both arms thrown wide
        Clip rage = new Clip("rage", false);
        rage.key(0f);
        Key beatLeft = rage.key(0.12f).lean(3).b("chest", 12, 6, 0).b("head", 20, 0, 0).b("jaw", -38, 0, 0)
                .b("arm_l", 52, 0, -30).b("fore_l", 112, 0, 0).b("arm_r", -12, 0, -40).b("fore_r", 34, 0, 0);
        Key beatRight = rage.key(0.3f).lean(3).b("chest", 12, -6, 0).b("head", 20, 0, 0).b("jaw", -38, 0, 0)
                .b("arm_r", 52, 0, 30).b("fore_r", 112, 0, 0).b("arm_l", -12, 0, 40).b("fore_l", 34, 0, 0);
        rage.key(0.48f).like(beatLeft);
        rage.key(0.66f).like(beatRight);
        rage.key(0.84f).lift(0.04f).lean(6).b("chest", 22, 0, 0).b("head", 30, 0, 0).b("jaw", -44, 0, 0)
                .b("arm_l", -15, 0, 62).b("arm_r", -15, 0, -62).b("fore_l", 30, 0, 0).b("fore_r", 30, 0, 0);
        rage.key(1f);
        put(HUMANOID, rage);

        // two blades crossed in front of the chest, held a breath, then torn apart to both sides
        Clip cross = new Clip("cross", false);
        cross.key(0f);
        Key crossed = cross.key(0.3f).lift(-0.06f).b("chest", -10, 0, 0).b("head", -12, 0, 0)
                .b("arm_l", 70, 0, -35).b("arm_r", 70, 0, 35).b("fore_l", 60, 0, 0).b("fore_r", 60, 0, 0);
        cross.key(0.5f).like(crossed);
        Key torn = cross.key(0.64f).lift(0.04f).lean(4).b("chest", 16, 0, 0).b("head", 14, 0, 0)
                .b("arm_l", 20, 0, 70).b("arm_r", 20, 0, -70).b("fore_l", 5, 0, 0).b("fore_r", 5, 0, 0);
        cross.key(0.86f).like(torn);
        cross.key(1f);
        put(HUMANOID, cross);

        // the same draw, but up at the sky: a shot for everyone to see
        Clip volley = new Clip("volley", true);
        volley.key(0f);
        volley.key(DRAW_NOCK).lean(2).b("chest", 12, -8, 0).b("head", 6, 8, 0).b("arm_l", 40, 1, 0)
                .b("fore_l", 90, 0, 0).b("arm_r", 62, 69, -25).b("fore_r", 41, 0, 0).b("leg_l", 8, 0, 0)
                .b("leg_r", -8, 0, 0);
        volley.key(DRAW_HALF).lift(-0.02f).lean(3).b("chest", 20, -14, 0).b("head", 18, 14, 0).b("jaw", -8, 0, 0)
                .b("arm_l", 106, 3, 0).b("fore_l", 46, 0, 0).b("arm_r", 93, 43, 7).b("fore_r", 40, 0, 0)
                .b("leg_l", 12, 0, 0).b("leg_r", -12, 0, 0);
        Key skyward = volley.key(1f).lift(-0.04f).lean(4).b("chest", 24, -30, 0).b("head", 26, 30, 0)
                .b("jaw", -14, 0, 0).b("arm_l", 143, 14, 0).b("fore_l", 6, 0, 0).b("arm_r", 77, 56, 18)
                .b("fore_r", 77, 0, 0).b("leg_l", 14, 0, 0).b("leg_r", -14, 0, 0);
        put(HUMANOID, volley);

        // ... and lets it go up there, watching it climb before the bow comes down
        Clip skyloose = new Clip("skyloose", false);
        skyloose.key(0f).like(skyward);
        Key gone = skyloose.key(0.16f).like(skyward).b("arm_r", 57, 68, 18).b("fore_r", 96, 0, 0);
        skyloose.key(0.5f).like(gone).b("head", 30, 26, 0);
        skyloose.key(0.8f).lean(1).b("chest", 8, -12, 0).b("head", 12, 12, 0).b("arm_l", 60, 8, 0)
                .b("fore_l", 30, 0, 0).b("arm_r", 30, 30, 0).b("fore_r", 40, 0, 0).b("leg_l", 6, 0, 0)
                .b("leg_r", -6, 0, 0);
        skyloose.key(1f);
        put(HUMANOID, skyloose);

        // on one knee, head bowed, what it holds planted before it: a statue until something wakes it
        Clip kneel = new Clip("kneel", true);
        Key knelt = kneel.key(0f).lift(-0.42f).lean(-4).b("chest", -16, 0, 0).b("head", -30, 0, 0)
                .b("arm_l", 34, 0, 14).b("arm_r", 34, 0, -14).b("fore_l", 34, 0, 0).b("fore_r", 34, 0, 0)
                .b("leg_l", 66, 0, 0).b("shin_l", -110, 0, 0).b("leg_r", 20, 0, 0).b("shin_r", -96, 0, 0);
        kneel.key(1f).like(knelt);
        put(HUMANOID, kneel);

        // ... and stands up from that knee, slowly, the head last
        Clip rise = new Clip("rise", false);
        rise.key(0f).like(knelt);
        rise.key(0.25f).like(knelt).b("head", -6, 0, 0);
        rise.key(0.75f).lift(-0.1f).lean(-2).b("chest", -6, 0, 0).b("head", 4, 0, 0).b("arm_l", 14, 0, 12)
                .b("arm_r", 14, 0, -12).b("fore_l", 14, 0, 0).b("fore_r", 14, 0, 0).b("leg_l", 20, 0, 0)
                .b("shin_l", -28, 0, 0).b("leg_r", 6, 0, 0).b("shin_r", -16, 0, 0);
        rise.key(1f);
        put(HUMANOID, rise);

        ends();
    }

    /**
     * What the Pathwarden does with the two swords that were modelled for him. His blades are eight blocks long,
     * so every angle here is solved against his rig: a point that is meant to be in the floor is in the floor.
     */
    private static void warden() {
        // The cyclone: his blades come down as he gains speed, their points in the floor behind his turn (he turns
        // to his right, so the left blade trails behind him and the right one before him). The angles are solved
        // against his rig: both points lie on the ring the spin hits in.
        Clip whirl = new Clip("whirl", true);
        whirl.key(0f);
        whirl.key(0.4f).lift(-0.05f).b("hips", 0, 0, 0).b("chest", 4, 0, 0).b("head", -6, 0, 0)
                .b("arm_l", 20, 0, 82).b("arm_r", 20, 0, -82).b("fore_l", 0, 0, 0).b("fore_r", 0, 0, 0)
                .b("leg_l", 10, 0, 6).b("shin_l", -18, 0, 0).b("leg_r", 10, 0, -6).b("shin_r", -18, 0, 0);
        whirl.key(1f).lift(-0.05f).b("hips", 0, 0, 0).b("chest", 0, 0, 0).b("head", -8, 0, 0)
                .b("arm_l", -50, -64, 30).b("fore_l", 3, -56, 7).b("arm_r", -33, 16, 4).b("fore_r", 12, -18, -3)
                .b("leg_l", 12, 0, 6).b("shin_l", -20, 0, 0).b("leg_r", 12, 0, -6).b("shin_r", -20, 0, 0);
        put(HUMANOID, whirl);

        // The judgment: the left arm goes back and whips up, the blade leaves its fist for the sky; the hand stays
        // up there, commanding it, while the right blade points at the ground he is judging.
        Clip cast = new Clip("cast", true);
        cast.key(0f);
        cast.key(0.35f).lift(-0.04f).b("chest", -6, 14, 0).b("head", 0, -10, 0).b("arm_l", -45, 0, 25)
                .b("fore_l", 30, 0, 0).b("arm_r", 22, 0, -12).b("fore_r", 0, 0, 0);
        cast.key(0.7f).lift(0.02f).b("chest", 12, -12, 0).b("head", 18, 0, 0).b("arm_l", 165, 0, 20)
                .b("fore_l", 8, 0, 0).b("arm_r", 28, -6, -10).b("fore_r", 0, 0, 0);
        Key raisedHand = cast.key(1f).b("chest", 10, -6, 0).b("head", 16, 0, 0).b("arm_l", 150, 0, 24)
                .b("fore_l", 20, 0, 0).b("arm_r", 28, -6, -10).b("fore_r", 0, 0, 0);
        put(HUMANOID, cast);

        // ... and the hand comes down: the blade in the sky falls with it
        Clip condemn = new Clip("condemn", false);
        condemn.key(0f).like(raisedHand);
        Key fallen = condemn.key(0.3f).lift(-0.1f).lean(-4).b("chest", -20, 6, 0).b("head", -8, 0, 0)
                .b("arm_l", 20, 0, 12).b("fore_l", 25, 0, 0).b("arm_r", 14, 0, -12).b("fore_r", 0, 0, 0);
        condemn.key(0.65f).like(fallen);
        condemn.key(1f);
        put(HUMANOID, condemn);

        // The smash: he turns the azure blade over in his fist (it swings out round his right side, point down)
        // and lifts it over his head ...
        Clip poise = new Clip("poise", true);
        poise.key(0f);
        poise.key(0.5f).lift(-0.02f).lean(1).b("chest", 4, -4, 0).b("arm_r", 95, -20, -30).b("fore_r", 40, -95, -8)
                .b("arm_l", -8, 0, 10).b("fore_l", 12, 0, 0);
        Key poised = poise.key(1f).lean(3).b("chest", 10, -8, 0).b("head", -12, 0, 0).b("arm_r", 180, -4, -7)
                .b("fore_r", 78, -187, -15).b("arm_l", -14, 0, 14).b("fore_l", 20, 0, 0);
        put(HUMANOID, poise);

        // ... and rams it into the path before his feet: the point is in the floor inside the ring the blow hits
        // in, the fist over it. Then he rips it out to the side.
        Clip ram = new Clip("ram", false);
        ram.key(0f).like(poised);
        Key rammed = ram.key(0.3f).lift(-0.10f).lean(-4).b("chest", -14, 0, 0).b("head", -14, 0, 0)
                .b("arm_r", 111, 22, 0).b("fore_r", 6, -187, 40).b("arm_l", -24, 0, 20).b("fore_l", 30, 0, 0)
                .b("leg_l", 14, 0, 0).b("shin_l", -26, 0, 0).b("leg_r", 14, 0, 0).b("shin_r", -26, 0, 0);
        ram.key(0.6f).like(rammed);
        ram.key(1f);
        put(HUMANOID, ram);

        // The rebuke: both blades go up and out like wings, then he drops and they bite into the floor on either
        // side of him. The wave runs out from between them.
        Clip rebuke = new Clip("rebuke", false);
        rebuke.key(0f).lift(0.03f).lean(4).b("chest", 14, 0, 0).b("head", 10, 0, 0).b("arm_l", -10, 10, 165)
                .b("fore_l", 10, -75, 10).b("arm_r", -10, -10, -165).b("fore_r", 10, 75, -10);
        Key bitten = rebuke.key(0.35f).lift(-0.2f).lean(-4).b("chest", -12, 0, 0).b("head", -6, 0, 0)
                .b("arm_l", -18, 10, 104).b("fore_l", 37, -59, 18).b("arm_r", -18, -10, -104).b("fore_r", 37, 59, -18)
                .b("leg_l", 25, 0, 0).b("shin_l", -45, 0, 0).b("leg_r", 25, 0, 0).b("shin_r", -45, 0, 0);
        rebuke.key(0.65f).like(bitten);
        rebuke.key(1f);
        put(HUMANOID, rebuke);
    }

    private static void ends() {
        // held from below: the back arches, both arms are flung up at nothing, the head goes back and the jaw open
        Clip seized = new Clip("seized", true);
        seized.key(0f);
        Key arched = seized.key(0.5f).lift(-0.04f).lean(9).b("chest", 26, 0, 0).b("head", 32, 0, 0)
                .b("jaw", -44, 0, 0).b("arm_l", 150, 0, 36).b("arm_r", 162, 0, -30).b("fore_l", 26, 0, 0)
                .b("fore_r", 18, 0, 0).b("leg_l", 4, 0, 6).b("leg_r", 4, 0, -6);
        seized.key(1f).like(arched).b("chest", 20, 0, 5).b("head", 36, 8, 0).b("arm_l", 134, 0, 44)
                .b("arm_r", 146, 0, -40);
        put(HUMANOID, seized);

        // bent double, it drags itself forward by its hands: one reaches and digs in, then the other
        Clip claw = new Clip("claw", true);
        Key dug = claw.key(0f).lift(-0.2f).lean(-14).b("chest", -50, 8, 0).b("head", 26, 0, 0).b("jaw", -34, 0, 0)
                .b("arm_r", 132, 0, -8).b("fore_r", 8, 0, 0).b("arm_l", 70, 0, 14).b("fore_l", 46, 0, 0)
                .b("leg_l", 18, 0, 0).b("shin_l", -30, 0, 0).b("leg_r", 18, 0, 0).b("shin_r", -30, 0, 0);
        claw.key(0.34f).like(dug).b("chest", -54, -8, 0).b("arm_r", 78, 0, -14).b("fore_r", 50, 0, 0)
                .b("arm_l", 134, 0, 8).b("fore_l", 8, 0, 0);
        claw.key(0.67f).like(dug);
        claw.key(1f).like(dug).b("chest", -58, -6, 0).b("head", 14, 0, 0).b("arm_r", 84, 0, -14)
                .b("fore_r", 44, 0, 0).b("arm_l", 128, 0, 8).b("fore_l", 10, 0, 0);
        put(HUMANOID, claw);

        // all that is left above the floor: one arm straight up, the fingers open, the head back after it
        Clip lastgrasp = new Clip("lastgrasp", true);
        lastgrasp.key(0f);
        lastgrasp.key(1f).lean(6).b("chest", 14, -8, 0).b("head", 38, 10, 0).b("jaw", -46, 0, 0)
                .b("arm_r", 178, 0, -4).b("fore_r", 4, 0, 0).b("arm_l", 24, 0, 22).b("fore_l", 30, 0, 0);
        put(HUMANOID, lastgrasp);

        // The Sentinel (Floor 1 of the Deep). Its own bones "door" and "key" only move in these three.
        // Chain Sweep, low: it crouches and turns to its left, the left arm out with the chain behind it, then the
        // arm comes across its front to its right.
        Clip chainsweep = new Clip("chainsweep", false);
        chainsweep.key(0f);
        Key back = chainsweep.key(0.3f).lift(-0.08f).b("chest", -14, 48, 0).b("head", 0, -40, 0)
                .b("arm_l", -30, 0, 62).b("fore_l", 8, 0, 0).b("arm_r", -12, 0, -16).b("fore_r", 20, 0, 0)
                .b("leg_l", 24, 0, 6).b("shin_l", -44, 0, 0).b("leg_r", 24, 0, -6).b("shin_r", -44, 0, 0);
        chainsweep.key(0.62f).like(back);
        Key through = chainsweep.key(0.76f).lift(-0.08f).b("chest", -18, -52, 0).b("head", 0, 44, 0)
                .b("arm_l", 62, 0, 30).b("fore_l", 14, 0, 0).b("arm_r", -24, 0, -22).b("fore_r", 20, 0, 0)
                .b("leg_l", 24, 0, 6).b("shin_l", -44, 0, 0).b("leg_r", 24, 0, -6).b("shin_r", -44, 0, 0);
        chainsweep.key(0.9f).like(through);
        chainsweep.key(1f);
        put(HUMANOID, chainsweep);

        // Roll Call, reading: the left fist comes up before the keyhole like a list held to the light, the head
        // bows to it, the key hangs.
        Clip rollcall = new Clip("rollcall", true);
        rollcall.key(0f);
        rollcall.key(1f).b("chest", 6, 8, 0).b("head", -20, 16, 0).b("arm_l", 58, 0, -6).b("fore_l", 62, 0, 0)
                .b("arm_r", -8, 0, -14).b("fore_r", 4, 0, 0).b("key", 24, 0, 0);
        put(HUMANOID, rollcall);

        // The end: on its knees, the arms hanging, and the cell door in its chest swings open.
        Clip dooropen = new Clip("dooropen", true);
        dooropen.key(0f);
        Key knelt = dooropen.key(0.45f).lift(-0.34f).lean(6).b("chest", 10, 0, 0).b("head", 26, 0, 0)
                .b("arm_l", 6, 0, 8).b("arm_r", 6, 0, -8).b("fore_l", 4, 0, 0).b("fore_r", 4, 0, 0)
                .b("leg_l", 58, 0, 4).b("shin_l", -112, 0, 0).b("leg_r", 58, 0, -4).b("shin_r", -112, 0, 0)
                .b("key", 37, 0, 0);
        dooropen.key(0.6f).like(knelt);
        dooropen.key(1f).like(knelt).b("door", 0, 110, 0);
        put(HUMANOID, dooropen);
    }

    /**
     * The Frostbound (Floor 2 of the Deep). His glaive rides on a bone of its own ("glaive") in the right fist, and
     * it is seven blocks long, so every angle here is solved against his rig (BossEngine/tools/bossforge/
     * frostbound_moves.py prints this method's keys; posekit.py solves them): the sweep carries the blade level
     * round his front with the left fist on the haft, a point
     * that is meant to be in the ice is in the ice, and the glaive's angles in two keys in a row are the nearest of
     * their equal turns, so the blend between them takes the short way round.
     */
    private static void frostbound() {
        // Glaive Sweep, a forehand: the glaive cocked far back on his right, the left fist on the haft below the
        // right; held; then round through his front to his left, the blade level at a man's chest all the way (the
        // fight cuts from -110 to +110 degrees in the 8 ticks after the windup, which ends at 0.55 to 0.63 of this
        // clip), and he stays turned there through the opening.
        Clip sweep = new Clip("sweep", true);
        sweep.key(0f);
        Key cocked = sweep.key(0.42f).lift(-0.08f).b("chest", -4, -42, 4).b("head", 0, 34, 0).b("arm_r", -16, -3, -32)
                .b("fore_r", 85, 0, 0).b("glaive", -57, -5, 129).b("arm_l", 57, -50, -21).b("fore_l", 24, 0, 0)
                .b("leg_l", 16, 0, 10).b("shin_l", -28, 0, 0).b("leg_r", 16, 0, -10).b("shin_r", -28, 0, 0);
        sweep.key(0.58f).like(cocked);
        sweep.key(0.7f).lift(-0.08f).lean(-3).b("chest", -12, 6, 0).b("head", 4, -6, 0).b("arm_r", 36, 19, 9)
                .b("fore_r", 34, 0, 0).b("glaive", -30, 83, 153).b("arm_l", 41, -39, -28).b("fore_l", 41, 0, 0)
                .b("leg_l", 16, 0, 10).b("shin_l", -28, 0, 0).b("leg_r", 16, 0, -10).b("shin_r", -28, 0, 0);
        Key swept = sweep.key(0.82f).lift(-0.08f).b("chest", -6, 55, -4).b("head", 0, -38, 0).b("arm_r", 48, 36, 6)
                .b("fore_r", 17, 0, 0).b("glaive", 20, 114, 160).b("arm_l", 53, -19, -42).b("fore_l", 24, 0, 0)
                .b("leg_l", 16, 0, 10).b("shin_l", -28, 0, 0).b("leg_r", 16, 0, -10).b("shin_r", -28, 0, 0);
        sweep.key(1f).like(swept).b("head", 4, -30, 0);
        put(HUMANOID, sweep);

        // Icicle Rain: the glaive lifted to the sky like a standard, the left hand open above his helm, the head
        // back; held while the ice gathers; and as it falls (from 0.76) both come down and the glaive points at the
        // ground before him.
        Clip raise = new Clip("raise", true);
        raise.key(0f);
        Key raised = raise.key(0.35f).lift(0.01f).lean(2).b("chest", 12, 0, 0).b("head", 24, 0, 0)
                .b("arm_r", 149, 4, 0).b("fore_r", 4, 0, 0).b("glaive", -2, 94, 162).b("arm_l", 150, -10, 28)
                .b("fore_l", 14, 0, 0).b("leg_l", 4, 0, 6).b("leg_r", -4, 0, -6);
        raise.key(0.74f).like(raised).b("chest", 14, 3, 0).b("head", 28, 6, 0);
        raise.key(1f).lift(-0.03f).lean(-4).b("chest", -16, 0, 0).b("head", -10, 0, 0).b("arm_r", 53, 16, 1)
                .b("fore_r", 81, 0, 0).b("glaive", -12, 101, 241).b("arm_l", 40, 0, 30).b("fore_l", 30, 0, 0)
                .b("leg_l", 10, 0, 6).b("shin_l", -14, 0, 0).b("leg_r", -8, 0, -6).b("shin_r", -6, 0, 0);
        put(HUMANOID, raise);

        // Rime Breath: he fills his chest, the arms out; then leans into the cone with the glaive's butt on the ice
        // beside him (the blow starts at 0.46) and turns his helm across it.
        Clip breath = new Clip("breath", false);
        breath.key(0f);
        Key drawn = breath.key(0.36f).lift(0.03f).lean(3).b("chest", 16, 0, 0).b("head", 18, 0, 0)
                .b("arm_r", -5, -12, -36).b("fore_r", 34, 0, 0).b("glaive", -32, 18, 43).b("arm_l", 14, 0, 50)
                .b("fore_l", 30, 0, 0).b("leg_l", 2, 0, 6).b("leg_r", -2, 0, -6);
        breath.key(0.44f).like(drawn).b("chest", 18, 0, 0);
        Key blowing = breath.key(0.52f).lift(-0.05f).lean(-4).b("chest", -18, 0, 0).b("head", -4, 0, 0)
                .b("arm_r", 23, 5, -21).b("fore_r", 12, 0, 0).b("glaive", -15, -3, 18).b("arm_l", -26, 0, 30)
                .b("fore_l", 26, 0, 0).b("leg_l", 22, 0, 8).b("shin_l", -24, 0, 0).b("leg_r", -12, 0, -8)
                .b("shin_r", -6, 0, 0);
        breath.key(0.66f).like(blowing).b("chest", -18, 8, 0).b("head", -4, 10, 0);
        breath.key(0.8f).like(blowing).b("chest", -18, -8, 0).b("head", -4, -10, 0);
        breath.key(0.92f).like(blowing);
        breath.key(1f);
        put(HUMANOID, breath);

        // Stomp: the right knee comes up high, the glaive upright in his fist, the left arm out; held; and the foot
        // comes down (the cracks start at 0.62 to 0.69 of this clip).
        Clip stomp = new Clip("stomp", false);
        stomp.key(0f);
        Key lifted = stomp.key(0.42f).lift(0.03f).lean(2).b("chest", 10, 0, 6).b("head", -6, 0, 0)
                .b("arm_r", -10, -18, -33).b("fore_r", 53, 0, 0).b("glaive", -41, 19, 38).b("arm_l", 24, 0, 48)
                .b("fore_l", 24, 0, 0).b("leg_l", -4, 0, 4).b("shin_l", -6, 0, 0).b("leg_r", 96, 0, -6)
                .b("shin_r", -84, 0, 0);
        stomp.key(0.58f).like(lifted).b("leg_r", 100, 0, -6).b("chest", 12, 0, 6);
        Key stamped = stomp.key(0.65f).lift(-0.08f).lean(-4).b("chest", -18, 0, 0).b("head", -14, 0, 0)
                .b("arm_r", 18, 4, -24).b("fore_r", 18, 0, 0).b("glaive", -21, -2, 22).b("arm_l", -6, 0, 36)
                .b("fore_l", 20, 0, 0).b("leg_l", 30, 0, 8).b("shin_l", -44, 0, 0).b("leg_r", -6, 0, -8)
                .b("shin_r", -10, 0, 0);
        stomp.key(0.82f).like(stamped);
        stomp.key(1f);
        put(HUMANOID, stomp);

        // His leap: a deep crouch with the glaive cocked back over his shoulder (he leaves the ice at 0.38); up and
        // over with it raised in both hands; and down through the landing (0.81), the point a block into the ice
        // before him, where he stays bent over it through the opening.
        Clip glaiveleap = new Clip("glaiveleap", true);
        glaiveleap.key(0f);
        Key crouched = glaiveleap.key(0.3f).lift(-0.32f).lean(-2).b("chest", -24, 0, 0).b("head", 16, 0, 0)
                .b("arm_r", -40, -24, -32).b("fore_r", 96, 0, 0).b("glaive", 13, -23, 17).b("arm_l", -36, 0, 24)
                .b("fore_l", 20, 0, 0).b("leg_l", 44, 0, 8).b("shin_l", -80, 0, 0).b("leg_r", 40, 0, -8)
                .b("shin_r", -76, 0, 0);
        glaiveleap.key(0.38f).like(crouched);
        Key risen = glaiveleap.key(0.5f).lift(0f).lean(4).b("chest", 14, 0, 0).b("head", -6, 0, 0)
                .b("arm_r", 157, 3, 19).b("fore_r", 6, 0, 0).b("glaive", -124, 37, 37).b("arm_l", 132, -25, -38)
                .b("fore_l", 0, 0, 0).b("leg_l", 34, 0, 6).b("shin_l", -60, 0, 0).b("leg_r", 10, 0, -6)
                .b("shin_r", -34, 0, 0);
        glaiveleap.key(0.72f).like(risen).b("chest", 18, 0, 0);
        Key landed = glaiveleap.key(0.81f).lift(-0.31f).lean(-6).b("chest", -30, 0, 0).b("head", 14, 0, 0)
                .b("arm_r", 61, 25, 19).b("fore_r", 65, 0, 0).b("glaive", -217, 9, 36).b("arm_l", 79, -43, -43)
                .b("fore_l", 43, 0, 0).b("leg_l", 46, 0, 8).b("shin_l", -84, 0, 0).b("leg_r", 30, 0, -8)
                .b("shin_r", -70, 0, 0);
        glaiveleap.key(1f).like(landed);
        put(HUMANOID, glaiveleap);

        // The thaw (60 %): his armour of rime bursts as he throws his arms wide, the glaive flung up and out.
        Clip burst = new Clip("burst", true);
        burst.key(0f);
        Key thrown = burst.key(0.14f).lift(0.03f).lean(4).b("chest", 18, 0, 0).b("head", 26, 0, 0)
                .b("arm_r", 81, 19, -72).b("fore_r", 28, 0, 0).b("glaive", -166, -59, -23).b("arm_l", 60, 0, 78)
                .b("fore_l", 12, 0, 0).b("leg_l", 6, 0, 10).b("leg_r", -6, 0, -10);
        burst.key(0.6f).like(thrown).b("head", 30, 0, 0);
        burst.key(1f).like(thrown);
        put(HUMANOID, burst);

        // The floes (30 %): the glaive turned point-down and heaved up in both hands; then driven down through the
        // ice before him (0.42) as he goes down on one knee, and he stays there while the lake breaks.
        Clip impale = new Clip("impale", true);
        impale.key(0f);
        Key heaved = impale.key(0.28f).lift(0f).lean(2).b("chest", 10, 0, 0).b("head", 10, 0, 0)
                .b("arm_r", 128, 8, 15).b("fore_r", 2, 0, 0).b("glaive", -56, -141, 40).b("arm_l", 112, -29, -27)
                .b("fore_l", -2, 0, 0).b("leg_l", 10, 0, 10).b("leg_r", -6, 0, -10);
        impale.key(0.37f).like(heaved);
        Key driven = impale.key(0.43f).lift(-0.37f).lean(-4).b("chest", -26, 0, 0).b("head", -16, 0, 0)
                .b("arm_r", 64, 31, 21).b("fore_r", 63, 0, 0).b("glaive", -56, -59, 83).b("arm_l", 76, -30, -19)
                .b("fore_l", 18, 0, 0).b("leg_l", 80, 0, 4).b("shin_l", -80, 0, 0).b("leg_r", 4, 0, -4)
                .b("shin_r", -86, 0, 0);
        impale.key(1f).like(driven).b("head", -4, 0, 0);
        put(HUMANOID, impale);

        // The end: down on one knee, the glaive stood on the ice beside him, his helm bowed over it.
        Clip glaivekneel = new Clip("glaivekneel", true);
        glaivekneel.key(0f);
        Key planted = glaivekneel.key(0.12f).lift(-0.37f).lean(-2).b("chest", -10, 0, 0).b("head", -34, 0, 0)
                .b("arm_r", 18, 3, -4).b("fore_r", 36, 0, 0).b("glaive", -40, -3, 1).b("arm_l", 34, 0, 14)
                .b("fore_l", 34, 0, 0).b("leg_l", 80, 0, 4).b("shin_l", -80, 0, 0).b("leg_r", 4, 0, -4)
                .b("shin_r", -86, 0, 0);
        glaivekneel.key(1f).like(planted);
        put(HUMANOID, glaivekneel);
    }

    /**
     * The Ashen Sovereign (Floor 3 of the Deep). His greatsword of state rides on a bone of its own ("sword") in the
     * right fist and is five and a half blocks long, so every angle here is solved against his rig
     * (BossEngine/tools/bossforge/sovereign_moves.py prints this method's keys; posekit.py solves them). Enthroned
     * he sits on the throne of the Floor 3 arena (dgn3_throne at scale 1.9, his mark 0.4 blocks ahead of its middle):
     * the thighs on the cushion, the forearms along its arms, the right fist round the knob with the sword upright.
     * The arcs carry the blade round his front a block over the floor at its point, the forehand from 0.5 to 0.62
     * of the clip and the backhand from 0.72 to 0.84 (SovereignScript times its blows by the same fractions); the
     * plant drives the point into the floor at 0.5. Kindle and crownfall come after the sword is gone.
     */
    private static void sovereign() {
        Clip enthroned = new Clip("enthroned", true);
        Key seated = enthroned.key(0f).lift(-0.26f).b("chest", 6, 0, 0).b("head", -24, 0, 0).b("arm_r", -25, 10, 10)
                .b("fore_r", 97, 0, 0).b("sword", 7, 8, 88).b("arm_l", -27, -10, -10).b("fore_l", 98, 0, 0)
                .b("leg_l", 68, 0, 4).b("shin_l", -60, 0, 0).b("leg_r", 68, 0, -4).b("shin_r", -60, 0, 0);
        enthroned.key(1f).like(seated);
        put(HUMANOID, enthroned);

        Clip arise = new Clip("arise", false);
        arise.key(0f).like(seated);
        Key looking = arise.key(0.3f).lift(-0.26f).b("chest", 6, 0, 0).b("head", 8, 0, 0).b("arm_r", -25, 10, 10)
                .b("fore_r", 97, 0, 0).b("sword", 7, 8, 88).b("arm_l", -27, -10, -10).b("fore_l", 98, 0, 0)
                .b("leg_l", 68, 0, 4).b("shin_l", -60, 0, 0).b("leg_r", 68, 0, -4).b("shin_r", -60, 0, 0);
        arise.key(0.4f).like(looking);
        arise.key(0.62f).lift(-0.2f).lean(-6).b("chest", -20, 0, 0).b("head", 6, 0, 0).b("arm_r", -26, 12, 9)
                .b("fore_r", 104, 0, 0).b("sword", 6, 8, 68).b("arm_l", -28, -12, -10).b("fore_l", 104, 0, 0)
                .b("leg_l", 55, 0, 4).b("shin_l", -75, 0, 0).b("leg_r", 55, 0, -4).b("shin_r", -75, 0, 0);
        arise.key(0.84f).lift(-0.05f).lean(-2).b("chest", -6, 0, 0).b("head", 4, 0, 0).b("leg_l", 14, 0, 2)
                .b("shin_l", -18, 0, 0).b("leg_r", 14, 0, -2).b("shin_r", -18, 0, 0);
        arise.key(1f);
        put(HUMANOID, arise);

        Clip decree = new Clip("decree", false);
        decree.key(0f);
        Key raised = decree.key(0.25f).lift(0f).lean(2).b("chest", 8, -10, 0).b("head", 16, 4, 0)
                .b("arm_l", 166, 0, 18).b("fore_l", 8, 0, 0);
        decree.key(0.6f).like(raised).b("head", 20, 4, 0);
        Key pointed = decree.key(0.72f).lift(-0.03f).lean(-3).b("chest", -6, 10, 0).b("head", -2, -6, 0)
                .b("arm_l", 90, -12, 4).b("fore_l", 2, 0, 0).b("leg_l", 12, 0, 6).b("shin_l", -14, 0, 0)
                .b("leg_r", -6, 0, -4);
        decree.key(0.9f).like(pointed);
        decree.key(1f);
        put(HUMANOID, decree);

        Clip arcs = new Clip("arcs", false);
        arcs.key(0f);
        Key cocked = arcs.key(0.36f).lift(-0.1f).b("chest", -4, -40, 4).b("head", 0, 32, 0).b("arm_r", -18, 6, -24)
                .b("fore_r", 105, 0, 0).b("sword", -80, 128, -45).b("arm_l", 54, -48, -22).b("fore_l", 18, 0, 0)
                .b("leg_l", 16, 0, 10).b("shin_l", -28, 0, 0).b("leg_r", 16, 0, -10).b("shin_r", -28, 0, 0);
        arcs.key(0.5f).like(cocked);
        arcs.key(0.56f).lift(-0.1f).lean(-3).b("chest", -14, 6, 0).b("head", 6, -6, 0).b("arm_r", 42, 19, 9)
                .b("fore_r", 17, 0, 0).b("sword", -163, 174, -21).b("arm_l", 43, -32, -21).b("fore_l", 19, 0, 0)
                .b("leg_l", 16, 0, 10).b("shin_l", -28, 0, 0).b("leg_r", 16, 0, -10).b("shin_r", -28, 0, 0);
        arcs.key(0.62f).lift(-0.1f).b("chest", -8, 52, -4).b("head", 0, -36, 0).b("arm_r", 51, 38, 7)
                .b("fore_r", 7, 0, 0).b("sword", -214, 208, -22).b("arm_l", 38, -17, -33).b("fore_l", 25, 0, 0)
                .b("leg_l", 16, 0, 10).b("shin_l", -28, 0, 0).b("leg_r", 16, 0, -10).b("shin_r", -28, 0, 0);
        Key recocked = arcs.key(0.72f).lift(-0.1f).b("chest", -4, 46, -2).b("head", 0, -30, 0).b("arm_r", 50, 52, 13)
                .b("fore_r", 31, 0, 0).b("sword", -230, 198, -15).b("arm_l", 21, -23, -32).b("fore_l", 65, 0, 0)
                .b("leg_l", 16, 0, 10).b("shin_l", -28, 0, 0).b("leg_r", 16, 0, -10).b("shin_r", -28, 0, 0);
        arcs.key(0.78f).lift(-0.1f).lean(-3).b("chest", -14, -4, 0).b("head", 6, 6, 0).b("arm_r", 50, 20, 22)
                .b("fore_r", 6, 0, 0).b("sword", -158, 181, -23).b("arm_l", 28, -29, -22).b("fore_l", 42, 0, 0)
                .b("leg_l", 16, 0, 10).b("shin_l", -28, 0, 0).b("leg_r", 16, 0, -10).b("shin_r", -28, 0, 0);
        Key backswept = arcs.key(0.84f).lift(-0.1f).b("chest", -8, -50, 4).b("head", 0, 34, 0).b("arm_r", 36, -1, 22)
                .b("fore_r", 20, 0, 0).b("sword", -125, 124, -60).b("arm_l", 47, -32, -12).b("fore_l", 18, 0, 0)
                .b("leg_l", 16, 0, 10).b("shin_l", -28, 0, 0).b("leg_r", 16, 0, -10).b("shin_r", -28, 0, 0);
        arcs.key(0.94f).like(backswept).b("head", 4, 28, 0);
        arcs.key(1f);
        put(HUMANOID, arcs);

        Clip summon = new Clip("summon", true);
        summon.key(0f);
        Key summoned = summon.key(0.3f).lift(0.01f).lean(2).b("chest", 12, 0, 0).b("head", 24, 0, 0)
                .b("arm_r", 149, 6, 4).b("fore_r", -1, 0, 0).b("sword", 8, 6, 171).b("arm_l", 150, -10, 26)
                .b("fore_l", 14, 0, 0).b("leg_l", 4, 0, 6).b("leg_r", -4, 0, -6);
        summon.key(0.76f).like(summoned).b("chest", 14, 3, 0).b("head", 28, 6, 0);
        Key loosed = summon.key(0.9f).lift(-0.04f).lean(-4).b("chest", -16, 0, 0).b("head", -8, 0, 0)
                .b("arm_r", 44, 17, 2).b("fore_r", 72, 0, 0).b("sword", 0, 13, 237).b("arm_l", 60, 0, 30)
                .b("fore_l", 20, 0, 0).b("leg_l", 12, 0, 6).b("shin_l", -14, 0, 0).b("leg_r", -8, 0, -6)
                .b("shin_r", -6, 0, 0);
        summon.key(1f).like(loosed);
        put(HUMANOID, summon);

        Clip plant = new Clip("plant", true);
        plant.key(0f);
        Key heaved = plant.key(0.3f).lift(0f).lean(2).b("chest", 10, 0, 0).b("head", 12, 0, 0).b("arm_r", 132, 10, 24)
                .b("fore_r", 7, 0, 0).b("sword", -14, 17, -29).b("arm_l", 137, -24, -23).b("fore_l", 1, 0, 0)
                .b("leg_l", 10, 0, 10).b("leg_r", -6, 0, -10);
        plant.key(0.42f).like(heaved);
        Key planted = plant.key(0.5f).lift(-0.12f).lean(-4).b("chest", -20, 0, 0).b("head", -10, 0, 0)
                .b("arm_r", 68, 29, 22).b("fore_r", 53, 0, 0).b("sword", -18, 39, -75).b("arm_l", 86, -31, -21)
                .b("fore_l", 46, 0, 0).b("leg_l", 30, 0, 8).b("shin_l", -50, 0, 0).b("leg_r", 10, 0, -8)
                .b("shin_r", -20, 0, 0);
        plant.key(1f).like(planted).b("head", -4, 0, 0);
        put(HUMANOID, plant);

        Clip kindle = new Clip("kindle", true);
        kindle.key(0f);
        Key kindled = kindle.key(0.2f).lift(0.03f).lean(4).b("chest", 16, 0, 0).b("head", 24, 0, 0)
                .b("arm_r", 62, 0, -80).b("fore_r", 10, 0, 0).b("arm_l", 62, 0, 80).b("fore_l", 10, 0, 0)
                .b("leg_l", 6, 0, 10).b("leg_r", -6, 0, -10);
        kindle.key(0.7f).like(kindled).b("head", 30, 0, 0);
        kindle.key(1f).like(kindled);
        put(HUMANOID, kindle);

        Clip crownfall = new Clip("crownfall", true);
        crownfall.key(0f);
        Key knelt = crownfall.key(0.25f).lift(-0.37f).lean(-2).b("chest", -12, 0, 0).b("head", -18, 0, 0)
                .b("arm_r", 20, 0, -16).b("fore_r", 16, 0, 0).b("arm_l", 40, 0, 12).b("fore_l", 30, 0, 0)
                .b("leg_l", 80, 0, 4).b("shin_l", -80, 0, 0).b("leg_r", 4, 0, -4).b("shin_r", -86, 0, 0);
        crownfall.key(0.45f).like(knelt);
        Key bowed = crownfall.key(0.7f).lift(-0.37f).lean(-6).b("chest", -26, 0, 0).b("head", -46, 0, 0)
                .b("arm_r", 20, 0, -16).b("fore_r", 16, 0, 0).b("arm_l", 40, 0, 12).b("fore_l", 30, 0, 0)
                .b("leg_l", 80, 0, 4).b("shin_l", -80, 0, 0).b("leg_r", 4, 0, -4).b("shin_r", -86, 0, 0);
        crownfall.key(1f).like(bowed);
        put(HUMANOID, crownfall);
    }

    private static void bird() {
        // rears back, beak open, wings half out
        Clip windup = new Clip("windup", true);
        windup.key(0f);
        Key reared = windup.key(1f).lift(-0.12f).lean(10).b("chest", 26, 0, 0).b("head", -10, 0, 0)
                .b("jaw", -22, 0, 0).b("arm_l", 0, 0, 38).b("arm_r", 0, 0, -38).b("leg_l", 22, 0, 0)
                .b("shin_l", -30, 0, 0).b("leg_r", 22, 0, 0).b("shin_r", -30, 0, 0).b("tail1", 20, 0, 0);
        put(BIRD, windup);

        // ... and lunges: the neck shoots out, the wings flare
        Clip strike = new Clip("strike", false);
        strike.key(0f).like(reared);
        Key pecked = strike.key(0.3f).lift(-0.05f).lean(-14).b("chest", -48, 0, 0).b("head", 22, 0, 0)
                .b("jaw", 0, 0, 0).b("arm_l", 0, 0, 62).b("arm_r", 0, 0, -62).b("leg_l", -15, 0, 0)
                .b("leg_r", 20, 0, 0).b("tail1", -10, 0, 0);
        strike.key(0.6f).like(pecked);
        strike.key(1f);
        put(BIRD, strike);

        Clip slam = new Clip("slam", false);
        slam.key(0f).lift(0.06f).b("chest", 15, 0, 0).b("arm_l", 0, 0, 88).b("arm_r", 0, 0, -88)
                .b("jaw", -25, 0, 0);
        Key sat = slam.key(0.35f).lift(-0.3f).b("chest", -15, 0, 0).b("arm_l", 0, 0, -6).b("arm_r", 0, 0, 6)
                .b("leg_l", 40, 0, 0).b("shin_l", -60, 0, 0).b("leg_r", 40, 0, 0).b("shin_r", -60, 0, 0);
        slam.key(0.65f).like(sat);
        slam.key(1f);
        put(BIRD, slam);

        Clip leap = new Clip("leap", true);
        leap.key(0f).lift(-0.2f).b("chest", -10, 0, 0).b("leg_l", 40, 0, 0).b("shin_l", -60, 0, 0)
                .b("leg_r", 40, 0, 0).b("shin_r", -60, 0, 0);
        leap.key(0.4f).b("chest", 12, 0, 0).b("arm_l", 0, 0, 85).b("arm_r", 0, 0, -85).b("leg_l", -30, 0, 0)
                .b("leg_r", -20, 0, 0).b("jaw", -25, 0, 0);
        leap.key(0.7f).b("chest", 12, 0, 0).b("arm_l", 0, 0, 30).b("arm_r", 0, 0, -30).b("leg_l", -30, 0, 0)
                .b("leg_r", -20, 0, 0).b("jaw", -25, 0, 0);
        leap.key(1f).b("chest", 12, 0, 0).b("arm_l", 0, 0, 85).b("arm_r", 0, 0, -85).b("leg_l", -30, 0, 0)
                .b("leg_r", -20, 0, 0).b("jaw", -25, 0, 0);
        put(BIRD, leap);

        // crows at the sky
        Clip roar = new Clip("roar", false);
        roar.key(0f);
        Key crow = roar.key(0.22f).lift(0.1f).lean(6).b("chest", 36, 0, 0).b("head", 30, 0, 0).b("jaw", -46, 0, 0)
                .b("arm_l", 0, 0, 72).b("arm_r", 0, 0, -72).b("tail1", 28, 0, 0);
        roar.key(0.4f).like(crow).b("arm_l", 0, 0, 40).b("arm_r", 0, 0, -40);
        roar.key(0.58f).like(crow);
        roar.key(0.78f).like(crow).b("arm_l", 0, 0, 40).b("arm_r", 0, 0, -40);
        roar.key(1f);
        put(BIRD, roar);

        Clip stagger = new Clip("stagger", true);
        stagger.key(0f).lean(8).b("chest", 20, 0, 0).b("arm_l", 0, 0, 50).b("arm_r", 0, 0, -50);
        Key dizzy = stagger.key(0.2f).lift(-0.3f).lean(-4).b("chest", -50, 0, 10).b("head", -20, 0, -12)
                .b("jaw", -18, 0, 0).b("arm_l", 0, 0, 22).b("arm_r", 0, 0, -22).b("leg_l", 35, 0, 0)
                .b("shin_l", -50, 0, 0).b("leg_r", 35, 0, 0).b("shin_r", -50, 0, 0).b("tail1", -15, 0, 0);
        stagger.key(0.6f).like(dizzy).b("chest", -46, 0, -10).b("head", -18, 0, 12);
        stagger.key(1f).like(dizzy);
        put(BIRD, stagger);

        // wings out flat and beating: the feather storm
        Clip spread = new Clip("spread", true);
        spread.key(0f);
        spread.key(0.5f).lift(0.05f).b("chest", 10, 0, 0).b("arm_l", 0, 0, 86).b("arm_r", 0, 0, -86)
                .b("jaw", -30, 0, 0);
        spread.key(1f).lift(0.05f).b("chest", 10, 0, 0).b("arm_l", 0, 0, 60).b("arm_r", 0, 0, -60)
                .b("jaw", -30, 0, 0);
        put(BIRD, spread);

        Clip death = new Clip("death", true);
        death.key(0f);
        death.key(0.3f).like(dizzy);
        death.key(1f).lift(-0.62f).lean(-6).b("chest", -72, 0, 14).b("head", -25, 0, 20).b("jaw", -30, 0, 0)
                .b("arm_l", 0, 0, 55).b("arm_r", 0, 0, -40).b("leg_l", 60, 0, 12).b("shin_l", -20, 0, 0)
                .b("leg_r", 60, 0, -12).b("shin_r", -20, 0, 0).b("tail1", -30, 0, 0);
        put(BIRD, death);

        // curled in the shell; then everything at once: neck up, beak open, wings out, and it beats them dry
        Clip hatch = new Clip("hatch", false);
        Key inShell = hatch.key(0f).lift(-0.3f).lean(-8).b("chest", -60, 0, 0).b("head", -40, 0, 0)
                .b("arm_l", 0, 0, 4).b("arm_r", 0, 0, -4).b("leg_l", 50, 0, 0).b("shin_l", -70, 0, 0)
                .b("leg_r", 50, 0, 0).b("shin_r", -70, 0, 0).b("tail1", -20, 0, 0);
        hatch.key(0.22f).like(inShell);
        Key burst = hatch.key(0.4f).lift(0.12f).lean(8).b("chest", 30, 0, 0).b("head", 28, 0, 0)
                .b("jaw", -46, 0, 0).b("arm_l", 0, 0, 88).b("arm_r", 0, 0, -88).b("tail1", 30, 0, 0);
        hatch.key(0.55f).like(burst).b("arm_l", 0, 0, 36).b("arm_r", 0, 0, -36);
        hatch.key(0.7f).like(burst);
        hatch.key(0.85f).like(burst).b("arm_l", 0, 0, 36).b("arm_r", 0, 0, -36).b("jaw", -20, 0, 0);
        hatch.key(1f);
        put(BIRD, hatch);

        // shakes itself from the beak to the tail
        Clip shake = new Clip("shake", false);
        shake.key(0f);
        Key shookLeft = shake.key(0.15f).lift(-0.06f).b("chest", -8, 16, 0).b("head", 0, -20, 12)
                .b("arm_l", 0, 0, 34).b("arm_r", 0, 0, -14).b("tail1", 10, -18, 0);
        Key shookRight = shake.key(0.32f).lift(-0.06f).b("chest", -8, -16, 0).b("head", 0, 20, -12)
                .b("arm_l", 0, 0, 14).b("arm_r", 0, 0, -34).b("tail1", 10, 18, 0);
        shake.key(0.49f).like(shookLeft);
        shake.key(0.66f).like(shookRight);
        shake.key(0.83f).like(shookLeft).b("chest", -4, 8, 0).b("head", 0, -10, 6);
        shake.key(1f);
        put(BIRD, shake);

        // head down like a bull, one foot rakes the ground twice
        Clip scratch = new Clip("scratch", false);
        scratch.key(0f);
        Key lowered = scratch.key(0.15f).lift(-0.1f).lean(-8).b("chest", -30, 0, 0).b("head", -14, 0, 0)
                .b("jaw", -12, 0, 0).b("arm_l", 0, 0, 24).b("arm_r", 0, 0, -24).b("leg_r", 44, 0, 0)
                .b("shin_r", -30, 0, 0).b("tail1", 22, 0, 0);
        scratch.key(0.35f).like(lowered).b("leg_r", -34, 0, 0).b("shin_r", -6, 0, 0);
        scratch.key(0.55f).like(lowered);
        scratch.key(0.75f).like(lowered).b("leg_r", -34, 0, 0).b("shin_r", -6, 0, 0);
        scratch.key(1f);
        put(BIRD, scratch);

        // beside itself: the neck straight out, the beak open, the wings beating as fast as they go
        Clip rage = new Clip("rage", false);
        rage.key(0f);
        Key wingsOut = rage.key(0.1f).lift(0.08f).lean(4).b("chest", 22, 0, 0).b("head", 24, 0, 0)
                .b("jaw", -46, 0, 0).b("arm_l", 0, 0, 88).b("arm_r", 0, 0, -88).b("tail1", 30, 0, 0);
        rage.key(0.22f).like(wingsOut).b("arm_l", 0, 0, 20).b("arm_r", 0, 0, -20);
        rage.key(0.34f).like(wingsOut);
        rage.key(0.46f).like(wingsOut).b("arm_l", 0, 0, 20).b("arm_r", 0, 0, -20);
        rage.key(0.58f).like(wingsOut);
        rage.key(0.7f).like(wingsOut).b("arm_l", 0, 0, 20).b("arm_r", 0, 0, -20);
        rage.key(0.84f).like(wingsOut);
        rage.key(1f);
        put(BIRD, rage);

        // let fall from the sky: the feet dangle, the beak is open, the wings beat. Ends as it starts and holds, so it
        // loops when it is played again and again; whatever comes next (the landing) takes over from it.
        Clip flutter = new Clip("flutter", true);
        Key hung = flutter.key(0f).lean(6).b("chest", 14, 0, 0).b("head", 10, 0, 0).b("jaw", -34, 0, 0)
                .b("arm_l", 0, 0, 86).b("arm_r", 0, 0, -86).b("leg_l", -24, 0, 0).b("shin_l", -10, 0, 0)
                .b("leg_r", -14, 0, 0).b("shin_r", -18, 0, 0).b("tail1", 26, 0, 0);
        flutter.key(0.5f).like(hung).b("arm_l", 0, 0, 16).b("arm_r", 0, 0, -16);
        flutter.key(1f).like(hung);
        put(BIRD, flutter);
    }

    /* ================================================================== one body's moves */

    private final BossBody body;
    private final boolean bird;
    private final Map<String, Clip> family;
    private final float[][] base;
    private final Map<Clip, int[]> resolved = new HashMap<>();
    private final int hips;
    private final int chest;
    private final int head;
    private final int jaw;
    private final int armL;
    private final int armR;
    private final int foreL;
    private final int foreR;
    private final int legL;
    private final int legR;
    private final int shinL;
    private final int shinR;
    private final int sack;
    private final int cape;
    private final int tabard;
    private final int tail1;
    private final int tail2;
    private final int tail3;

    private Clip clip;
    private int tick;
    private int length;
    private float weight;
    private boolean released;
    private boolean started;

    BodyMoves(BossBody body, String clips) {
        this.body = body;
        this.bird = "BIRD".equalsIgnoreCase(clips);
        this.family = bird ? BIRD : HUMANOID;
        this.base = new float[body.boneName.length][3];
        hips = body.bone("hips");
        chest = body.bone("chest");
        head = body.bone("head");
        jaw = body.bone("jaw");
        armL = body.bone("arm_l");
        armR = body.bone("arm_r");
        foreL = body.bone("fore_l");
        foreR = body.bone("fore_r");
        legL = body.bone("leg_l");
        legR = body.bone("leg_r");
        shinL = body.bone("shin_l");
        shinR = body.bone("shin_r");
        sack = body.bone("sack");
        cape = body.bone("cape");
        tabard = body.bone("tabard");
        tail1 = body.bone("tail1");
        tail2 = body.bone("tail2");
        tail3 = body.bone("tail3");
    }

    void play(String move, int ticks) {
        Clip next = family.get(move);
        if (next == null && KIN.containsKey(move)) {
            next = family.get(KIN.get(move));
        }
        if (next == null) {
            return;
        }
        // a move that follows another takes over at the weight that one had: a windup runs into its blow
        if (clip == null) {
            weight = 0f;
        }
        clip = next;
        tick = 0;
        length = ticks;
        released = false;
        started = true;
    }

    void release() {
        if (clip != null && clip.hold) {
            released = true;
        }
    }

    boolean playing(String move) {
        return clip != null && clip.name.equals(move);
    }

    /** Sets every bone for this tick. True on the tick a move starts (its first pose goes out at once). */
    boolean pose() {
        BossBody b = body;
        for (float[] e : base) {
            e[0] = 0f;
            e[1] = 0f;
            e[2] = 0f;
        }
        b.lift = 0f;
        b.lean = 0f;
        b.tilt = 0f;
        float hip = b.hipHeight();
        float walk = BossBody.clamp(b.speed / 0.05f, 0f, 1f);
        float sin = (float) Math.sin(b.stride);
        float cos = (float) Math.cos(b.stride);
        float breath = (float) Math.sin(b.age * 0.09);
        if (bird) {
            birdBase(walk, sin, cos, breath, hip);
        } else {
            humanoidBase(walk, sin, cos, breath, hip);
        }
        for (int i = 1; i < base.length; i++) {
            float[] e = base[i];
            b.rot[i].set(BossBody.euler(e[0], e[1], e[2]));
        }
        if (clip != null) {
            overlay(hip);
        }
        if (b.flinch > 0f && chest > 0) {
            float f = b.flinch * b.flinch;
            b.rot[chest].mul(BossBody.euler(12f * f, 0f, 0f));
            if (head > 0) {
                b.rot[head].mul(BossBody.euler(-10f * f, 0f, 6f * f));
            }
            b.lean += 2.5f * f;
        }
        boolean first = started;
        started = false;
        return first;
    }

    private void humanoidBase(float walk, float sin, float cos, float breath, float hip) {
        BossBody b = body;
        float t = b.age;
        add(hips, 0f, sin * 4f * walk, 0f);
        add(chest, -3f * walk + breath * 1.2f, -sin * 6f * walk, 0f);
        add(head, b.lookPitch * 0.6f + 2f * walk, b.lookYaw * 0.8f + sin * 3f * walk, 0f);
        add(jaw, -3f - breath * 2f, 0f, 0f);
        add(legL, sin * 30f * walk, 0f, 0f);
        add(shinL, -(6f + 34f * Math.max(0f, cos)) * walk, 0f, 0f);
        add(legR, -sin * 30f * walk, 0f, 0f);
        add(shinR, -(6f + 34f * Math.max(0f, -cos)) * walk, 0f, 0f);
        add(armL, -sin * 20f * walk, 0f, 3f + breath);
        add(foreL, 4f + (8f + 10f * Math.max(0f, -sin)) * walk, 0f, 0f);
        add(armR, sin * 20f * walk, 0f, -3f - breath);
        add(foreR, 4f + (8f + 10f * Math.max(0f, sin)) * walk, 0f, 0f);
        add(sack, 0f, 0f, sin * 5f * walk + breath);
        add(cape, -(4f + 26f * walk) - (float) Math.sin(t * 0.13f) * 3f, 0f, (float) Math.sin(t * 0.07f) * 2f);
        add(tabard, 2f + (float) Math.sin(b.stride * 2f) * 8f * walk, 0f, 0f);
        float drift = (float) Math.sin(t * 0.1f);
        add(tail1, -(8f + 22f * walk) + drift * 4f, 0f, (float) Math.sin(t * 0.06f) * 3f);
        add(tail2, -(6f + 14f * walk) + (float) Math.sin(t * 0.1f - 0.8f) * 5f, 0f, 0f);
        add(tail3, -(4f + 10f * walk) + (float) Math.sin(t * 0.1f - 1.6f) * 6f, 0f, 0f);
        if (legL < 0) {
            // no legs: it hangs in the air over its pool and bobs
            b.lift = (float) Math.sin(t * 0.07f) * 0.035f * hip;
            b.lean = -4f * walk;
        } else {
            b.lift = (Math.abs(cos) - 1f) * 0.04f * walk * hip;
        }
    }

    private void birdBase(float walk, float sin, float cos, float breath, float hip) {
        BossBody b = body;
        float bob = (float) Math.sin(b.stride * 2f);
        add(chest, bob * 7f * walk + breath * 2f, b.lookYaw * 0.3f, 0f);
        add(head, b.lookPitch * 0.5f - bob * 6f * walk, b.lookYaw * 0.6f, 0f);
        add(jaw, -2f - Math.max(0f, breath) * 3f, 0f, 0f);
        add(legL, sin * 34f * walk, 0f, 0f);
        add(shinL, -(4f + 30f * Math.max(0f, cos)) * walk, 0f, 0f);
        add(legR, -sin * 34f * walk, 0f, 0f);
        add(shinR, -(4f + 30f * Math.max(0f, -cos)) * walk, 0f, 0f);
        float twitch = 2f + breath * 1.5f + Math.abs(sin) * 6f * walk;
        add(armL, 0f, 0f, twitch);
        add(armR, 0f, 0f, -twitch);
        add(tail1, 6f + breath * 3f + sin * 4f * walk, sin * 6f * walk, 0f);
        b.tilt = sin * 3f * walk;
        b.lift = (Math.abs(cos) - 1f) * 0.05f * walk * hip;
    }

    private void add(int bone, float pitch, float yaw, float roll) {
        if (bone > 0) {
            float[] e = base[bone];
            e[0] += pitch;
            e[1] += yaw;
            e[2] += roll;
        }
    }

    private void overlay(float hip) {
        BossBody b = body;
        tick++;
        boolean over = tick >= length;
        if (over && !clip.hold) {
            clip = null;
            weight = 0f;
            return;
        }
        if (clip.hold && over && !"death".equals(clip.name) && tick > length + 240) {
            released = true;        // a held pose nobody let go of
        }
        if (released) {
            weight -= 1f / BLEND_OUT;
            if (weight <= 0f) {
                clip = null;
                weight = 0f;
                released = false;
                return;
            }
        } else {
            weight = Math.min(1f, weight + 1f / BLEND_IN);
        }
        float progress = Math.min(1f, tick / (float) Math.max(1, length));
        List<Key> keys = clip.keys;
        Key from = keys.get(0);
        Key to = keys.get(keys.size() - 1);
        for (int i = 0; i < keys.size() - 1; i++) {
            if (progress >= keys.get(i).time && progress <= keys.get(i + 1).time) {
                from = keys.get(i);
                to = keys.get(i + 1);
                break;
            }
        }
        float span = to.time - from.time;
        float u = span <= 0.0001f ? 1f : (progress - from.time) / span;
        u = u * u * (3f - 2f * u);
        int[] index = resolved.computeIfAbsent(clip, c -> {
            int[] ix = new int[c.bones.size()];
            for (int i = 0; i < ix.length; i++) {
                ix[i] = b.bone(c.bones.get(i));
            }
            return ix;
        });
        for (int i = 0; i < index.length; i++) {
            int bone = index[i];
            if (bone <= 0) {
                continue;
            }
            String name = clip.bones.get(i);
            float[] a = from.rot.get(name);
            float[] z = to.rot.get(name);
            if (a == null && z == null) {
                continue;
            }
            float[] rest = base[bone];
            float[] p = a == null ? rest : a;
            float[] q = z == null ? rest : z;
            Quaternionf posed = BossBody.euler(p[0] + (q[0] - p[0]) * u, p[1] + (q[1] - p[1]) * u,
                    p[2] + (q[2] - p[2]) * u);
            b.rot[bone].slerp(posed, weight);
        }
        float lift = mix(from.lift, to.lift, u) * hip;
        float lean = mix(from.lean, to.lean, u);
        b.lift += (lift - b.lift) * weight;
        b.lean += (lean - b.lean) * weight;
    }

    private static float mix(float a, float z, float u) {
        float p = Float.isNaN(a) ? 0f : a;
        float q = Float.isNaN(z) ? 0f : z;
        return p + (q - p) * u;
    }
}
