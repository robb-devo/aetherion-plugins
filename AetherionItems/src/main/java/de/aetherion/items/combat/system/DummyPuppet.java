package de.aetherion.items.combat.system;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The straw dummy a training golem can wear (2026-12-04, Robb after the playtest: "erst ne art puppe ... das man
 * erstmal alles grob an nem dummy durch geht"). The golem itself stays what takes the hits and deals the jab and the
 * slam; it is only made invisible and silent, and this is drawn in its place out of block displays: a post in a
 * stone foot, a hay body with a target on the chest, a pumpkin head, a shield arm and a padded lance.
 *
 * <p>It is a quintain: it turns on its post. The lance draws back and thrusts for the jab; for the slam the whole
 * body winds back and swings round once. A hit rocks it on its foot.
 *
 * <p>2026-12-05 (Robb's third run: "den angriff / phasen erkennt man null ... wie die krabbe, nur noch einfacher
 * und eindeutiger"): every attack now reads as three plain phases, and the dummy says them with its whole body
 * and one colour, no light effects. <b>Ready</b>: it snaps into a held pose within a few ticks (lance far back and
 * the body leaning away for the jab; wound right round for the slam) and its outline glows in the colour of the
 * answer, yellow for "parry", red for "roll". <b>Now</b>: the outline turns green (as the mark over its head) and the pose tightens once.
 * <b>Blow</b>: the thrust or the swing, the glow goes out, it stands straight again.
 *
 * <p>All parts stand on the golem's feet and share its yaw, so turning the dummy is one rotation per part; what a
 * part does on top of that (the turn round the post, the rock, the lance's thrust) is in its transformation.
 */
final class DummyPuppet {

    private enum Group { FOOT, BODY, LANCE }

    /** One block display: where its box sits on the resting dummy (centre x, bottom y, centre z) and how big it is. */
    private record Part(Group group, BlockDisplay display, float cx, float y0, float cz, float sx, float sy, float sz) {
    }

    private record Step(long at, float turn, float rock, float thrust, int ticks) {
    }

    private final List<Part> parts = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    private Location base;
    private float yaw;
    /** Radians round the post (body and lance), radians leaned back on the foot (everything), blocks the lance is out. */
    private float turn;
    private float rock;
    private float thrust;

    /** Outline colours of the phases: the answer the player owes (as the word over its head), then "now". */
    private static final org.bukkit.Color PARRY_GLOW = org.bukkit.Color.fromRGB(0xFFD24A);
    private static final org.bukkit.Color ROLL_GLOW = org.bukkit.Color.fromRGB(0xFF4A3A);
    private static final org.bukkit.Color NOW_GLOW = org.bukkit.Color.fromRGB(0x3DFF7A);
    private boolean slamming;

    DummyPuppet(Location at) {
        this.base = at.clone();
        this.base.setPitch(0.0f);
        this.yaw = at.getYaw();
        part(Group.FOOT, "minecraft:cobblestone", 0f, 0f, 0f, 0.84f, 0.16f, 0.84f);
        part(Group.FOOT, "minecraft:mossy_cobblestone", 0f, 0.16f, 0f, 0.5f, 0.12f, 0.5f);
        part(Group.FOOT, "minecraft:stripped_spruce_log[axis=y]", 0f, 0.28f, 0f, 0.2f, 0.9f, 0.2f);
        part(Group.BODY, "minecraft:hay_block[axis=y]", 0f, 1.0f, 0f, 0.74f, 0.82f, 0.46f);
        part(Group.BODY, "minecraft:target", 0f, 1.22f, 0.235f, 0.38f, 0.38f, 0.05f);
        part(Group.BODY, "minecraft:carved_pumpkin[facing=south]", 0f, 1.82f, 0f, 0.5f, 0.5f, 0.5f);
        part(Group.BODY, "minecraft:hay_block[axis=y]", 0f, 2.32f, 0f, 0.3f, 0.1f, 0.3f);
        // the shoulders: one beam through the body, a hand's width out on both sides
        part(Group.BODY, "minecraft:stripped_spruce_log[axis=x]", 0f, 1.5f, 0f, 1.56f, 0.15f, 0.15f);
        // the shield arm (the dummy's left)
        part(Group.BODY, "minecraft:spruce_planks", 0.78f, 1.2f, 0.2f, 0.52f, 0.62f, 0.07f);
        part(Group.BODY, "minecraft:iron_block", 0.78f, 1.44f, 0.24f, 0.14f, 0.14f, 0.05f);
        // the lance arm (its right): a pole from the shoulder with a padded head
        part(Group.LANCE, "minecraft:stripped_spruce_log[axis=z]", -0.78f, 1.44f, 0.45f, 0.1f, 0.1f, 1.3f);
        part(Group.LANCE, "minecraft:hay_block[axis=z]", -0.78f, 1.38f, 1.14f, 0.22f, 0.22f, 0.26f);
        pose(0);
    }

    private void part(Group group, String state, float cx, float y0, float cz, float sx, float sy, float sz) {
        World world = base.getWorld();
        BlockData data = Bukkit.createBlockData(state);
        Location at = base.clone();
        at.setYaw(yaw);
        BlockDisplay display = world.spawn(at, BlockDisplay.class, d -> {
            d.setBlock(data);
            d.setPersistent(false);
            d.setTeleportDuration(2);
            d.addScoreboardTag("aetherion_training_dummy");
        });
        parts.add(new Part(group, display, cx, y0, cz, sx, sy, sz));
    }

    /** Follows the golem: its spot (a parry shoves it a little) and where it looks. */
    void follow(Location at) {
        boolean moved = at.distanceSquared(base) > 0.0025;
        float turned = Math.abs(((at.getYaw() - yaw) % 360.0f + 540.0f) % 360.0f - 180.0f);
        if (!moved && turned < 1.0f) {
            return;
        }
        base = at.clone();
        base.setPitch(0.0f);
        yaw = at.getYaw();
        for (Part part : parts) {
            if (part.display().isValid()) {
                part.display().teleport(base);
            }
        }
    }

    /**
     * Ready: the threat pose, reached in a few ticks and then held (a slow drift over the whole windup was not read
     * as a phase at all), and the outline in the colour of the answer.
     */
    void windup(boolean slam, int ticks, long now) {
        steps.clear();
        slamming = slam;
        int snap = Math.max(2, Math.min(5, ticks / 3));
        if (slam) {
            steps.add(new Step(now, (float) Math.toRadians(-125), -0.14f, 0f, snap));
        } else {
            steps.add(new Step(now, (float) Math.toRadians(-18), -0.12f, -0.9f, snap));
        }
        glow(slam ? ROLL_GLOW : PARRY_GLOW);
    }

    /** Now: the beat on which the answer is due. The outline turns green and the pose tightens once. */
    void beat(long now) {
        if (slamming) {
            steps.add(new Step(now, (float) Math.toRadians(-140), -0.2f, 0f, 2));
        } else {
            steps.add(new Step(now, (float) Math.toRadians(-24), -0.16f, -1.05f, 2));
        }
        glow(NOW_GLOW);
    }

    /** The outline of every part in one colour, or none ({@code null}). */
    private void glow(org.bukkit.Color color) {
        for (Part part : parts) {
            BlockDisplay display = part.display();
            if (!display.isValid()) {
                continue;
            }
            if (color == null) {
                display.setGlowing(false);
            } else {
                display.setGlowColorOverride(color);
                display.setGlowing(true);
            }
        }
    }

    /** The blow: the lance thrusts, or the body swings round once, and comes to rest again. */
    void strike(boolean slam, long now) {
        steps.clear();
        glow(null);
        if (slam) {
            // one full turn, in thirds: a display takes the short way between two poses
            steps.add(new Step(now, (float) Math.toRadians(40), 0f, 0f, 2));
            steps.add(new Step(now + 2, (float) Math.toRadians(190), 0f, 0f, 2));
            steps.add(new Step(now + 4, (float) Math.toRadians(360), 0f, 0f, 3));
        } else {
            steps.add(new Step(now, 0f, 0.08f, 0.6f, 2));
            steps.add(new Step(now + 5, 0f, 0f, 0f, 6));
        }
    }

    /** Back to standing straight (a new drill, a dropped windup). */
    void rest(long now) {
        steps.clear();
        glow(null);
        steps.add(new Step(now, 0f, 0f, 0f, 4));
    }

    /** A hit: it rocks back on its foot and rights itself. {@code hard} = it was parried and reels. */
    void hit(boolean hard, long now) {
        if (hard) {
            steps.clear();
            glow(null);
            steps.add(new Step(now, turn, -0.34f, 0f, 2));
            steps.add(new Step(now + 8, 0f, 0f, 0f, 8));
        } else {
            // whatever it is in the middle of (a thrust coming back, a turn) goes on: it only rocks on top of it
            Step last = null;
            for (Step step : steps) {
                if (last == null || step.at() >= last.at()) {
                    last = step;
                }
            }
            float endTurn = last == null ? turn : last.turn();
            float endThrust = last == null ? thrust : last.thrust();
            long end = Math.max(now + 3, last == null ? 0L : last.at() + 1);
            steps.add(new Step(now, turn, -0.15f, thrust, 2));
            steps.add(new Step(end, endTurn, 0f, endThrust, 4));
        }
        World world = base.getWorld();
        Location chest = base.clone().add(0, 1.4, 0);
        world.playSound(chest, Sound.ENTITY_ARMOR_STAND_HIT, 0.9f, hard ? 0.7f : 0.95f);
        world.playSound(chest, Sound.BLOCK_GRASS_BREAK, 0.6f, 0.8f);
    }

    /** Every tick: the next pose that is due. */
    void tick(long now) {
        if (steps.isEmpty()) {
            return;
        }
        Step due = null;
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            if (step.at() <= now) {
                due = step;
                steps.remove(i);
                i--;
            }
        }
        if (due == null) {
            return;
        }
        turn = due.turn();
        rock = due.rock();
        thrust = due.thrust();
        pose(due.ticks());
        if (Math.abs(turn - (float) (2 * Math.PI)) < 1.0E-3f) {
            // a full turn is the resting pose: stand there again without turning back
            turn = 0f;
            steps.add(new Step(now + due.ticks() + 1, 0f, 0f, 0f, 0));
        }
    }

    private void pose(int ticks) {
        for (Part part : parts) {
            BlockDisplay display = part.display();
            if (!display.isValid()) {
                continue;
            }
            float t = part.group() == Group.FOOT ? 0f : turn;
            float out = part.group() == Group.LANCE ? thrust : 0f;
            Quaternionf rotation = new Quaternionf().rotateX(rock).rotateY(t);
            Vector3f corner = new Vector3f(part.cx() - part.sx() / 2f, part.y0(), part.cz() + out - part.sz() / 2f);
            rotation.transform(corner);
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(Math.max(0, ticks));
            display.setTransformation(new Transformation(corner, rotation,
                    new Vector3f(part.sx(), part.sy(), part.sz()), new Quaternionf()));
        }
    }

    void remove() {
        for (Part part : parts) {
            if (part.display().isValid()) {
                part.display().remove();
            }
        }
        parts.clear();
        steps.clear();
    }
}
