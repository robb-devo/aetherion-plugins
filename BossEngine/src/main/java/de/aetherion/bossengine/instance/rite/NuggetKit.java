package de.aetherion.bossengine.instance.rite;

import de.aetherion.bossengine.body.BossBody;
import de.aetherion.bossengine.body.BossProps;
import de.aetherion.bossengine.combat.BossHits;
import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.bossengine.util.AttributeUtil;
import de.aetherion.core.api.Vfx;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * McNugget, "Terror of the Coop". A farmyard joke that hits like a truck: he hatches out of an egg the size of a
 * shed, throws eggs, lobs bigger ones, and when he dies he is done to a turn. Straw, shell, yolk and feathers.
 *
 * <p>Every prop of the fight is a model now ({@code bossforge/props.py}, set {@code nugget}): the nest, the egg
 * and its two halves, the shards, the yolk an egg leaves, feathers, the crown and the roast. Robb: "seine spawn
 * inszenierung, wirkt ebenfalls nicht angefasst ... eine attacke, wo ein ei zerplatzt. das, sieht auch nicht
 * angefasst aus." Until now those were end stone boxes, hay cubes and the vanilla egg sprite.
 */
final class NuggetKit extends RiteKit {

    private static final Color YOLK = Color.fromRGB(255, 212, 50);
    private static final Color GOLDEN = Color.fromRGB(255, 190, 40);
    private static final Color STRAW = Color.fromRGB(226, 196, 98);
    private static final Color SHELL = Color.fromRGB(251, 247, 236);
    private static final double SPLAT = 3.0;
    /** The egg he hatches from: 3.3 blocks tall. */
    private static final float EGG_SIZE = 3.2f;
    private static final float NEST_SIZE = 3.4f;
    /** How high the egg sits in the nest (the nest's floor), in blocks at the nest's size. */
    private static final float NEST_FLOOR = 0.05f * NEST_SIZE;
    /** Where the egg parts: the rim of its lower half, in blocks at size 1. */
    private static final float RIM = 17f / 32f;

    private final List<Egg> eggs = new ArrayList<>();
    private double fullScale = -1;

    NuggetKit(BossInstance instance) {
        super(instance);
    }

    /* ================================================================== brain */

    @Override
    protected double contactReach() {
        return 2.4;
    }

    /** A chicken body has no melee goal: he lunges and pecks with the template's attack damage. */
    @Override
    protected void contact(LivingEntity boss, Player target) {
        Vector to = target.getLocation().toVector().subtract(boss.getLocation().toVector()).setY(0);
        if (to.lengthSquared() > 0.01) {
            boss.setVelocity(to.normalize().multiply(0.35).setY(0.18));
        }
        // Yellow "!": the peck lands half a second after the lunge, on the white beat (BossGuard).
        instance.guard().melee(target, instance.getAttackDamage());
        boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_CHICKEN_HURT, 1.1f, 0.5f);
        boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.8f, 0.7f);
    }

    /* ================================================================== look */

    @Override
    protected void ambient(LivingEntity boss, int age) {
        Location feet = boss.getLocation();
        if (age % 46 == 0) {
            // he moults as he goes
            feather(feet.clone().add(0, boss.getHeight() * 0.6, 0), new Vector(rnd(-0.08, 0.08), 0.1, rnd(-0.08, 0.08)), 0.7f);
        }
        if (age % 8 == 0 && boss.getVelocity().lengthSquared() > 0.002) {
            Location floor = Stage.ground(feet);
            Vfx.chips(floor.clone().add(0, 0.1, 0), Stage.floor(floor), 3, 0.2);
        }
    }

    private static double rnd(double lo, double hi) {
        return ThreadLocalRandom.current().nextDouble(lo, hi);
    }

    /** One modelled feather, thrown: it tumbles, sinks slowly and lies a moment. */
    private void feather(Location from, Vector vel, float size) {
        feather(stage, from, vel, size);
    }

    private static void feather(Stage stage, Location from, Vector vel, float size) {
        ItemDisplay f = stage.prop(from, "nugget/feather", null, -1);
        if (f == null) {
            return;
        }
        Stage.Toss toss = stage.tossProp(f, "nugget/feather", size, Stage.v(0, 0, 0),
                Stage.v(vel.getX(), vel.getY(), vel.getZ()));
        toss.floor = (float) (Stage.ground(from).getY() - from.getY());
        toss.gravity = 0.016;
        toss.drag = 0.9;
        toss.spin = 0.22f;
        toss.rest = 14;
        toss.lie = new Quaternionf().rotateX((float) (Math.PI / 2));
    }

    private void feathers(Location from, int count, double power, float size) {
        for (int i = 0; i < count; i++) {
            double a = rnd(0, Math.PI * 2);
            feather(from, new Vector(Math.cos(a) * rnd(0.4, 1.0) * power, rnd(0.2, 0.55) * power + 0.1, Math.sin(a) * rnd(0.4, 1.0) * power), size);
        }
    }

    /** Shell flies: modelled shards that tumble away and lie a moment, and a spray of small ones. */
    private static void shards(Stage stage, Location from, int count, double power, float size) {
        for (int i = 0; i < count; i++) {
            double a = rnd(0, Math.PI * 2);
            ItemDisplay d = stage.prop(from, "nugget/shard", null, 14);
            if (d == null) {
                continue;
            }
            Stage.Toss toss = stage.tossProp(d, "nugget/shard", size * (float) rnd(0.7, 1.3), Stage.v(0, 0, 0),
                    Stage.v(Math.cos(a) * rnd(0.2, 0.4) * power, rnd(0.25, 0.5) * power, Math.sin(a) * rnd(0.2, 0.4) * power));
            toss.floor = (float) (Stage.ground(from).getY() - from.getY());
            toss.rest = 22;
            toss.lie = new Quaternionf().rotateX((float) (Math.PI / 2));
        }
        Fx.burst(from, Fx.Bit.SHARD, SHELL, Math.max(4, count), 0.3 * power, 0.4, 16);
    }

    /* ================================================================== the rite at the altar */

    private static Matrix4f eggFrame(String key, float size, double rollX, double rollZ, float lift) {
        return Stage.prop(key, Stage.v(0, lift, 0), new Quaternionf().rotateX((float) rollX).rotateZ((float) rollZ), size);
    }

    private static Matrix4f nestFrame(float size) {
        return Stage.prop("nugget/nest", Stage.v(0, 0, 0), new Quaternionf(), size);
    }

    /**
     * Ten seconds in which the coop comes to the altar. Straw blows in and a nest winds itself round the vial;
     * feathers come down; an egg drops into the nest out of the sky, no bigger than a head. And then it grows, a
     * heartbeat at a time, until it is as tall as a shed, and something inside starts knocking.
     */
    static Stage.Anim rite(Stage stage, Location altar, int total) {
        Location floor = Stage.ground(altar);
        return new Stage.Anim() {
            ItemDisplay nest;
            ItemDisplay egg;
            float size = 0.55f;
            boolean cracked;

            @Override
            public boolean tick(int t) {
                double u = t / (double) total;
                if (t == 1) {
                    nest = stage.prop(floor, "nugget/nest", nestFrame(0.05f), -1);
                    Fx.converge(floor.clone().add(0, 0.4, 0), Fx.Bit.SHARD, STRAW, 22, 5.0, 0.4, 16);
                    Stage.sound(floor, Sound.BLOCK_GRASS_PLACE, 1.2f, 0.6f);
                }
                if (t == 3) {
                    Stage.push(nest, nestFrame(NEST_SIZE), 22);
                }
                if (t < (int) (total * 0.14) && t % 5 == 0) {
                    Stage.sound(floor, Sound.BLOCK_GRASS_PLACE, 1.0f, 0.7f + t * 0.02f);
                    Fx.converge(floor.clone().add(0, 0.4, 0), Fx.Bit.SHARD, STRAW, 8, 4.0, 0.35, 12);
                }
                if (t > (int) (total * 0.1) && t < (int) (total * 0.9) && t % 13 == 0) {
                    // feathers come down out of an empty sky
                    double a = rnd(0, Math.PI * 2);
                    feather(stage, floor.clone().add(Math.cos(a) * rnd(1, 4), rnd(5, 7), Math.sin(a) * rnd(1, 4)),
                            new Vector(rnd(-0.05, 0.05), -0.02, rnd(-0.05, 0.05)), 0.8f);
                }
                int drop = (int) (total * 0.22);
                if (t == drop) {
                    // the egg, out of the sky
                    egg = stage.prop(floor, "nugget/egg", eggFrame("nugget/egg", size, 0.4, 0.2, 9.0f), 14);
                    Stage.sound(floor, Sound.ENTITY_CHICKEN_EGG, 1.4f, 0.6f);
                }
                if (t == drop + 1) {
                    Stage.push(egg, eggFrame("nugget/egg", size, 0, 0, NEST_FLOOR), 9);
                }
                if (t == drop + 10) {
                    Stage.sound(floor, Sound.BLOCK_SNIFFER_EGG_PLOP, 1.5f, 0.7f);
                    Fx.shock(floor.clone().add(0, 0.2, 0), STRAW, 0.3, 2.2, 7);
                    Stage.push(egg, eggFrame("nugget/egg", size, 0.25, 0, NEST_FLOOR + 0.25f), 3);
                }
                if (t == drop + 13) {
                    Stage.push(egg, eggFrame("nugget/egg", size, 0, 0, NEST_FLOOR), 3);
                }
                // it grows: seven swells, each with the cluck of something far too large for a nest
                for (int i = 0; i < 7; i++) {
                    int at = (int) (total * (0.34 + i * 0.075));
                    if (t == at) {
                        size = 0.55f + (EGG_SIZE - 0.55f) * (i + 1) / 7f;
                        Stage.push(egg, eggFrame(cracked ? "nugget/egg_cracked" : "nugget/egg", size * 1.12f, 0.06 * (i % 2 == 0 ? 1 : -1), 0, NEST_FLOOR), 3);
                        Stage.sound(floor, Sound.BLOCK_SNIFFER_EGG_PLOP, 1.4f, 1.3f - i * 0.1f);
                        Stage.sound(floor, Sound.ENTITY_CHICKEN_AMBIENT, 1.0f, 1.2f - i * 0.1f);
                        Fx.shock(floor.clone().add(0, 0.2, 0), i >= 4 ? YOLK : STRAW, 0.5, 2.0 + i * 0.4, 8);
                    }
                    if (t == at + 3) {
                        Stage.push(egg, eggFrame(cracked ? "nugget/egg_cracked" : "nugget/egg", size, 0, 0, NEST_FLOOR), 4);
                    }
                }
                if (t == (int) (total * 0.8) && Stage.alive(egg)) {
                    // the first crack runs round it, and light comes out of the crack
                    cracked = true;
                    egg.setItemStack(BossProps.item("nugget/egg_cracked"));
                    Location side = floor.clone().add(0, EGG_SIZE * 0.55, 0);
                    Stage.sound(floor, Sound.BLOCK_SNIFFER_EGG_CRACK, 1.5f, 0.7f);
                    Stage.sound(floor, Sound.ENTITY_CHICKEN_HURT, 0.7f, 0.5f);
                    shards(stage, side, 3, 0.8, 1.2f);
                    Fx.stamp(side, Fx.Mark.POP, YOLK, 1.8, 10);
                }
                if (t > (int) (total * 0.82) && t % 2 == 0 && Stage.alive(egg)) {
                    // something inside wants out
                    double strength = Math.min(1.0, (u - 0.82) / 0.18);
                    Stage.push(egg, eggFrame("nugget/egg_cracked", size, Math.sin(t * 0.9) * (0.04 + strength * 0.12),
                            Math.cos(t * 0.7) * strength * 0.07, NEST_FLOOR), 2);
                    if (t % 14 == 0) {
                        Stage.sound(floor, Sound.ENTITY_CHICKEN_HURT, 0.7f, 0.5f);
                        Stage.sound(floor, Sound.BLOCK_SNIFFER_EGG_CRACK, 1.1f, 0.9f);
                    }
                }
                return false;
            }
        };
    }

    /* ================================================================== arrival: the egg hatches */

    private ItemDisplay nest;
    private ItemDisplay egg;
    private ItemDisplay cup;

    /** The cock crows at dawn: the sun is just under the rim while he hatches, and up once he panics. */
    @Override
    protected long skyHour(boolean late) {
        return late ? 23_900L : 23_150L;
    }

    @Override
    protected int arrivalTicks() {
        return 96;
    }

    /**
     * The egg stands in its nest, cracked and rocking. Light breaks out of it crack by crack; a beak comes through
     * the top; and then the shell goes in two: the cap flies off, the cup stays, and he stands in it, a tenth of
     * his size and growing. He beats his wings dry, rakes the ground like a bull, kicks his cup away and his nest
     * apart.
     */
    @Override
    protected void arrivalStart(LivingEntity boss, Location at) {
        boolean staged = RitePrelude.take(at);
        fullScale = AttributeUtil.getBase(boss, AttributeUtil.scale(), 2.8);
        AttributeUtil.setBase(boss, AttributeUtil.scale(), 0.3);
        Location floor = Stage.ground(at);
        nest = stage.prop(floor, "nugget/nest", nestFrame(staged ? NEST_SIZE : 0.1f), -1);
        egg = stage.prop(floor, "nugget/egg_cracked",
                eggFrame("nugget/egg_cracked", staged ? EGG_SIZE : 0.3f, 0, 0, NEST_FLOOR), 14);
        if (!staged) {
            Stage.push(nest, nestFrame(NEST_SIZE), 8);
            Stage.push(egg, eggFrame("nugget/egg_cracked", EGG_SIZE, 0, 0, NEST_FLOOR), 12);
            Stage.sound(floor, Sound.BLOCK_GRASS_PLACE, 1.0f, 0.6f);
            Stage.sound(floor, Sound.BLOCK_SNIFFER_EGG_PLOP, 1.4f, 0.6f);
        }
        Stage.sound(floor, Sound.ENTITY_CHICKEN_AMBIENT, 1.4f, 0.5f);
    }

    @Override
    protected void arrivalTick(LivingEntity boss, Location at, int t) {
        Location floor = Stage.ground(at);
        if (t >= 14 && t < 44 && t % 2 == 0 && Stage.alive(egg)) {
            double strength = (t - 14) / 30.0;
            Stage.push(egg, eggFrame("nugget/egg_cracked", EGG_SIZE, Math.sin(t * 0.9) * (0.06 + strength * 0.16),
                    Math.cos(t * 0.7) * strength * 0.08, NEST_FLOOR), 2);
        }
        if (t == 16 || t == 24 || t == 32) {
            // a muffled squawk with every crack: light breaks out of the shell and the nest jumps
            int n = (t - 16) / 8;
            double a = n * 2.1 + 0.4;
            Location side = floor.clone().add(Math.cos(a) * 1.2, 1.2 + n * 0.5, Math.sin(a) * 1.2);
            Stage.sound(floor, Sound.ENTITY_CHICKEN_HURT, 0.7f, 0.5f);
            Stage.sound(floor, Sound.BLOCK_SNIFFER_EGG_CRACK, 1.3f, 0.7f + t * 0.01f);
            Fx.gash(side, YOLK, 1.6 + n * 0.4, 30f + n * 50f, 9);
            shards(stage, side, 3, 0.8, 1.3f);
            Fx.shock(floor.clone().add(0, 0.12, 0), STRAW, 1.0, 2.8 + n * 0.5, 8);
        }
        if (t == 35) {
            // curled in the shell for nine more ticks, then everything at once
            move("hatch", 40);
        }
        if (t == 38) {
            // the beak comes through the top
            Location top = floor.clone().add(0, EGG_SIZE * 1.03 + NEST_FLOOR, 0);
            Fx.stamp(top, Fx.Mark.POP, SHELL, 1.2, 8);
            shards(stage, top, 4, 0.9, 1.0f);
            Stage.sound(top, Sound.ENTITY_TURTLE_EGG_CRACK, 1.5f, 0.6f);
            Stage.sound(top, Sound.ENTITY_CHICKEN_HURT, 1.2f, 0.8f);
        }
        if (t == 44) {
            hatch(floor);
            impact(floor, STRAW, 5.5);
            Stage.sound(floor, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.4f);
            Stage.sound(floor, Sound.BLOCK_SNIFFER_EGG_HATCH, 1.5f, 0.8f);
            Stage.sound(floor, Sound.ENTITY_CHICKEN_EGG, 1.4f, 0.5f);
        }
        if (t >= 44 && t <= 56 && fullScale > 0) {
            double u = (t - 44) / 12.0;
            // grows past full size and settles back: a pop, not a fade
            double s = 0.3 + (fullScale - 0.3) * (Stage.ease(u) + Math.sin(u * Math.PI) * 0.18);
            AttributeUtil.setBase(boss, AttributeUtil.scale(), s);
        }
        if (t == 57) {
            AttributeUtil.setBase(boss, AttributeUtil.scale(), fullScale);
            Stage.sound(at, Sound.ENTITY_CHICKEN_HURT, 1.6f, 0.45f);
            Stage.sound(at, Sound.ENTITY_CHICKEN_AMBIENT, 1.6f, 0.5f);
        }
        if (t >= 52 && t <= 70 && t % 6 == 4) {
            // he beats his wings dry: every beat throws feathers and a ring of straw dust
            Stage.sound(at, Sound.ENTITY_ENDER_DRAGON_FLAP, 0.9f, 1.5f);
            feathers(at.clone().add(0, 1.6, 0), 3, 0.5, 0.9f);
            Fx.shock(floor.clone().add(0, 0.2, 0), STRAW, 1.0, 4.0, 6);
        }
        if (t == 74) {
            // head down like a bull, one foot rakes the ground: twice
            move("scratch", 20);
        }
        if (t == 80 || t == 88) {
            Location claw = Stage.ground(bodyPoint(bodyFeet(boss), -0.5, 0.2, -0.4));
            Vfx.chips(claw.clone().add(0, 0.15, 0), Stage.floor(claw), 12, 0.4);
            Fx.gash(claw.clone().add(0, 0.1, 0), STRAW, 1.6, 0f, 10);
            Stage.sound(claw, Sound.BLOCK_ROOTED_DIRT_BREAK, 1.4f, 0.6f);
            Stage.sound(claw, Sound.ENTITY_RAVAGER_STEP, 1.0f, 1.3f);
        }
        if (t == 80 && Stage.alive(cup)) {
            // the first rake sends the cup of his shell flying behind him
            Location feet = bodyFeet(boss);
            Vector back = bodyPoint(feet, 0, 0, -1).toVector().subtract(feet.toVector());
            Stage.Toss toss = stage.tossProp(cup, "nugget/shell_bottom", EGG_SIZE * 0.8f, Stage.v(0, NEST_FLOOR, 0),
                    Stage.v(back.getX() * 0.42, 0.5, back.getZ() * 0.42));
            toss.rest = 26;
            toss.spin = 0.3f;
            toss.lie = new Quaternionf().rotateX(1.9f);
            toss.onLand = () -> {
                Stage.sound(floor, Sound.ENTITY_TURTLE_EGG_BREAK, 1.2f, 0.6f);
                Fx.burst(floor.clone().add(back.getX() * 4, 0.3, back.getZ() * 4), Fx.Bit.SHARD, SHELL, 8, 0.25, 0.4, 14);
            };
            cup = null;
        }
        if (t == 88 && Stage.alive(nest)) {
            // and the second takes the nest apart
            Stage.push(nest, Stage.prop("nugget/nest", Stage.v(0, -0.3, 0), Stage.yaw(0.8), NEST_SIZE * 1.25f, 0.2f, NEST_SIZE * 1.25f), 6);
            Fx.burst(floor.clone().add(0, 0.3, 0), Fx.Bit.SHARD, STRAW, 22, 0.42, 0.45, 18);
            Stage.sound(floor, Sound.BLOCK_GRASS_BREAK, 1.4f, 0.6f);
        }
    }

    /** The shell goes in two: the cap flies off behind him, the cup stays under him, shards everywhere. */
    private void hatch(Location floor) {
        de.aetherion.core.api.Vfx.own(floor, "boss.nugget.arrive", 2.5f, 1.0f);
        stage.remove(egg);
        egg = null;
        cup = stage.prop(floor, "nugget/shell_bottom",
                Stage.prop("nugget/shell_bottom", Stage.v(0, NEST_FLOOR, 0), new Quaternionf(), EGG_SIZE), 14);
        float rim = NEST_FLOOR + RIM * EGG_SIZE;
        ItemDisplay cap = stage.prop(floor, "nugget/shell_top",
                Stage.prop("nugget/shell_top", Stage.v(0, rim, 0), new Quaternionf(), EGG_SIZE), 14);
        if (cap != null) {
            double a = rnd(0, Math.PI * 2);
            Stage.Toss toss = stage.tossProp(cap, "nugget/shell_top", EGG_SIZE, Stage.v(0, rim, 0),
                    Stage.v(Math.cos(a) * 0.3, 0.7, Math.sin(a) * 0.3));
            toss.rest = 44;
            toss.spin = 0.28f;
            toss.lie = new Quaternionf().rotateX(2.6f);
            toss.onLand = () -> Stage.sound(floor, Sound.ENTITY_TURTLE_EGG_BREAK, 1.3f, 0.5f);
        }
        Location middle = floor.clone().add(0, rim, 0);
        shards(stage, middle, 12, 1.2, 2.0f);
        feathers(middle, 8, 0.7, 0.9f);
        Fx.seal(floor.clone().add(0, 0.15, 0), Fx.Mark.POP, YOLK, 1.0, 5.0, 10);
        Fx.fountain(middle, Fx.Bit.MOTE, YOLK, 14, 0.3, 0.5, 18);
    }

    @Override
    protected void arrivalEnd(LivingEntity boss, Location at) {
        stage.remove(nest);
        stage.remove(egg);
        stage.remove(cup);
        nest = null;
        egg = null;
        cup = null;
        titleCard(boss, "&6&lMcNugget", "Terror of the Coop", "Schrecken des Hühnerstalls");
        Location floor = Stage.ground(at);
        // a bird cannot roar. This one tries anyway.
        Stage.sound(at, Sound.ENTITY_PARROT_IMITATE_RAVAGER, 1.8f, 0.7f);
        Stage.sound(at, Sound.ENTITY_CHICKEN_HURT, 1.6f, 0.45f);
        Fx.shock(floor.clone().add(0, 0.15, 0), STRAW, 1.5, 8.0, 16);
        feathers(at.clone().add(0, 1.6, 0), 6, 0.8, 0.9f);
    }

    /** He crows at the sky. */
    @Override
    protected void arrived(LivingEntity boss) {
        move("roar", 44);
    }

    /* ================================================================== signature: egg bombardment */

    @Override
    protected int cooldown(boolean late) {
        return late ? 200 : 280;
    }

    @Override
    protected int begin(LivingEntity boss, List<Player> near, boolean late) {
        if (java.util.concurrent.ThreadLocalRandom.current().nextInt(3) == 0) {
            de.aetherion.core.api.Vfx.own(boss.getLocation(), "boss.nugget.cluck", 1.8f, 1.0f);
        }
        Location at = boss.getLocation();
        cancelMove();
        List<Player> far = new ArrayList<>(near);
        far.sort(Comparator.comparingDouble((Player p) -> p.getLocation().distanceSquared(at)).reversed());
        int count = Math.min(late ? 3 : 1, far.size());
        Location beak = modelPoint(boss, "mouth", 0.8);
        for (int i = 0; i < count; i++) {
            Location land = Stage.ground(far.get(i).getLocation());
            boolean golden = late && i == count - 1;
            Egg egg = new Egg(beak, land, golden, 24);
            eggs.add(egg);
            stage.play(egg);
        }
        Stage.sound(at, Sound.ENTITY_CHICKEN_EGG, 1.4f, 0.5f);
        Stage.sound(at, Sound.ENTITY_CHICKEN_AMBIENT, 1.2f, 0.6f);
        cue(near, "&eEgg Barrage &7· get out of the nest", "&eEierhagel &7· raus aus dem Nest");
        return 26;
    }

    @Override
    protected void charge(LivingEntity boss, int left, boolean late) {
        if (left % 6 == 0) {
            Stage.sound(boss.getLocation(), Sound.ENTITY_CHICKEN_AMBIENT, 0.8f, 0.8f + (26 - left) * 0.03f);
        }
    }

    @Override
    protected void flash(LivingEntity boss) {
        for (Egg egg : eggs) {
            egg.zone.flash();
        }
        Stage.sound(boss.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, 1.9f);
    }

    @Override
    protected void strike(LivingEntity boss, boolean late) {
        for (Egg egg : eggs) {
            egg.burst();
            hitCircle(boss, egg.land, SPLAT, late ? 22 : 18, 0.75);
        }
        eggs.clear();
    }

    @Override
    protected void cancelMove() {
        for (Egg egg : eggs) {
            egg.done = true;
        }
        eggs.clear();
    }

    /**
     * An egg the size of a cow on a high lob. Where it will come down a nest lies ready inside a yolk-yellow mark
     * on the floor; it lands exactly when the windup runs out, and what it leaves is {@link #splat}.
     */
    private final class Egg implements Stage.Anim {
        final Location from;
        final Location land;
        final boolean golden;
        final int flight;
        final String key;
        final float size;
        final Fx.Zone zone;
        ItemDisplay d;
        ItemDisplay nest;
        Location last;
        boolean done;

        Egg(Location from, Location land, boolean golden, int flight) {
            this.from = from.clone();
            this.from.setYaw(0f);
            this.from.setPitch(0f);
            this.land = land.clone();
            this.golden = golden;
            this.flight = flight;
            this.key = golden ? "nugget/egg_gold" : "nugget/egg";
            this.size = golden ? 2.3f : 1.8f;
            this.zone = Fx.zone(land.clone().add(0, 0.06, 0), SPLAT, golden ? GOLDEN : YOLK);
            this.nest = stage.prop(land, "nugget/nest", nestFrame(0.1f), -1);
            Stage.push(this.nest, nestFrame(2.4f), 6);
        }

        void burst() {
            done = true;
            splat(land, golden, 4.6f);
        }

        @Override
        public boolean tick(int t) {
            if (done) {
                return true;
            }
            zone.tick();
            if (t == 1) {
                d = stage.prop(from, key, Stage.prop(key, Stage.v(0, 0, 0), new Quaternionf(), 0.4f), 15);
                last = from.clone();
                return false;
            }
            double u = Math.min(1.0, (t - 1) / (double) flight);
            Vector3f to = Stage.offset(from, land);
            double apex = 7.0 + to.length() * 0.15;
            Vector3f p = new Vector3f(to).mul((float) u).add(0, (float) (4 * apex * u * (1 - u)), 0);
            Stage.push(d, Stage.prop(key, p, Stage.rot(t * 0.3, t * 0.45, 0), size), 1);
            Location now = from.clone().add(p.x, p.y, p.z);
            if (u < 1.0) {
                Fx.trail(last, now, golden ? GOLDEN : SHELL, 0.45, 9);
            }
            last = now;
            return u >= 1.0 && t > flight + 6;
        }

        @Override
        public void end() {
            zone.end();
            stage.remove(d);
            stage.remove(nest);
        }
    }

    /**
     * An egg bursts. The shell goes in every direction, the white runs out over the floor with the yolk standing
     * in it, and stays a moment before it draws back. {@code width} is how wide the splash lies, in blocks.
     */
    private void splat(Location at, boolean golden, float width) {
        de.aetherion.core.api.Vfx.own(at, "boss.nugget.egg_splat", 1.5f, 1.0f);
        Location low = at.clone().add(0, 0.3, 0);
        double yaw = rnd(0, Math.PI);
        ItemDisplay yolk = stage.prop(at, "nugget/yolk", Stage.prop("nugget/yolk", Stage.v(0, 0.02, 0), Stage.yaw(yaw), 0.2f), 15);
        stage.play(new Stage.Anim() {
            @Override
            public boolean tick(int t) {
                if (t == 1) {
                    Stage.push(yolk, Stage.prop("nugget/yolk", Stage.v(0, 0.02, 0), Stage.yaw(yaw), width * 1.08f, 1.3f, width * 1.08f), 3);
                } else if (t == 5) {
                    Stage.push(yolk, Stage.prop("nugget/yolk", Stage.v(0, 0.02, 0), Stage.yaw(yaw), width, width * 0.5f, width), 4);
                } else if (t == 50) {
                    Stage.push(yolk, Stage.prop("nugget/yolk", Stage.v(0, 0.02, 0), Stage.yaw(yaw + 0.4), 0.05f), 12);
                }
                return t >= 63;
            }

            @Override
            public void end() {
                stage.remove(yolk);
            }
        });
        float scale = width / 4.6f;
        shards(stage, low, Math.max(3, Math.round(9 * scale)), 0.6 + 0.5 * scale, 0.8f + 0.9f * scale);
        Fx.seal(at.clone().add(0, 0.08, 0), Fx.Mark.POP, golden ? GOLDEN : YOLK, width * 0.15, width * 0.62, 9);
        Fx.fountain(low, Fx.Bit.MOTE, YOLK, Math.max(4, Math.round(12 * scale)), 0.2 + 0.1 * scale, 0.45, 16);
        Stage.sound(at, Sound.ENTITY_TURTLE_EGG_BREAK, 1.3f * Math.min(1f, 0.5f + scale), 0.7f);
        Stage.sound(at, Sound.BLOCK_SNIFFER_EGG_CRACK, 1.4f * Math.min(1f, 0.5f + scale), 0.55f);
        if (scale > 0.8f) {
            feathers(low, 3, 0.6, 0.8f);
            Fx.shock(at.clone().add(0, 0.1, 0), SHELL, 0.6, SPLAT + 0.6, 8);
            Stage.sound(at, Sound.ENTITY_CHICKEN_HURT, 1.0f, 0.6f);
            Stage.sound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.5f, 1.6f);
        }
        if (golden) {
            Fx.fountain(low, Fx.Bit.COIN, GOLDEN, 12, 0.34, 0.5, 20);
            Fx.burst(low.clone().add(0, 0.5, 0), Fx.Bit.SPARK, GOLDEN, 10, 0.3, 0.5, 16);
            Stage.sound(at, Sound.BLOCK_NOTE_BLOCK_BELL, 1.2f, 1.4f);
        }
    }

    /* ================================================================== EGG_SHOT + LEAP */

    /**
     * He spits an egg: the neck goes back, shoots out, and the egg leaves the beak as the model it is, tumbling,
     * a pale ribbon behind it. It bursts on whoever it hits, or on the ground.
     */
    @Override
    public boolean fires(LivingEntity boss, LivingEntity target, double power, double knockback, double speed) {
        bodyMove("strike", 12);
        Stage.sound(boss.getLocation(), Sound.ENTITY_EGG_THROW, 1.1f, 0.85f);
        stage.play(t -> {
            if (t < 3) {
                return false;
            }
            if (boss.isValid() && target.isValid() && target.getWorld() == boss.getWorld()) {
                spit(boss, target, power, knockback, speed);
            }
            return true;
        });
        return true;
    }

    private void spit(LivingEntity boss, LivingEntity target, double power, double knockback, double speed) {
        de.aetherion.core.api.Vfx.own(boss.getLocation(), "boss.nugget.egg_shot", 1.8f, 1.0f);
        Location from = modelPoint(boss, "mouth", 0.8);
        Vector dir = target.getEyeLocation().toVector().subtract(from.toVector());
        if (dir.lengthSquared() < 0.01) {
            return;
        }
        dir.normalize().add(new Vector(rnd(-0.06, 0.06), rnd(-0.02, 0.04), rnd(-0.06, 0.06))).normalize();
        Shot shot = new Shot(stage, from, dir.multiply(speed), "nugget/egg", 0.75f);
        shot.tumble = 0.45f;
        shot.tail = SHELL;
        shot.tailWidth = 0.2;
        shot.gravity = 0.03;
        shot.onHit = (player, at) -> {
            BossHits.hurt(player, boss, power);
            shove(player, at, knockback);
            Fx.stamp(at, Fx.Mark.POP, YOLK, 0.9, 8);
            shards(stage, at, 3, 0.6, 0.7f);
            Fx.burst(at, Fx.Bit.MOTE, YOLK, 6, 0.2, 0.4, 12);
            Stage.sound(at, Sound.ENTITY_TURTLE_EGG_BREAK, 1.0f, 1.1f);
            Stage.sound(at, Sound.ENTITY_CHICKEN_EGG, 0.9f, 1.15f);
        };
        shot.onLand = at -> splat(Stage.ground(at.clone().add(0, 0.3, 0)), false, 1.3f);
        stage.play(shot);
        Fx.stamp(from, Fx.Mark.POP, SHELL, 0.6, 6);
    }

    /** The mild shove of an egg: away from where it came, a hand's breadth off the ground. */
    private void shove(Player player, Location from, double strength) {
        Vector away = player.getLocation().toVector().subtract(from.toVector()).setY(0);
        if (away.lengthSquared() < 1.0e-4) {
            away = player.getLocation().getDirection().multiply(-1).setY(0);
        }
        if (away.lengthSquared() < 1.0e-4 || strength <= 0) {
            return;
        }
        Vector knock = away.normalize().multiply(strength).setY(0.14);
        Bukkit.getScheduler().runTask(instance.getPlugin(), () -> {
            if (player.isOnline() && !player.isDead()) {
                player.setVelocity(knock);
            }
        });
    }

    @Override
    public void shot(Location from, Vector direction, Entity projectile) {
        // The egg is a model of the kit now (fires); a vanilla one only ever flies if the kit could not shoot.
    }

    @Override
    public void leapOff(Location feet) {
        Location floor = Stage.ground(feet);
        feathers(floor.clone().add(0, 0.8, 0), 4, 0.6, 0.8f);
        Fx.shock(floor.clone().add(0, 0.1, 0), STRAW, 0.5, 2.6, 7);
        Vfx.chips(floor.clone().add(0, 0.2, 0), Stage.floor(floor), 8, 0.3);
        Stage.sound(floor, Sound.ENTITY_CHICKEN_HURT, 1.0f, 0.7f);
    }

    @Override
    public void slam(Location centre, double radius) {
        Location floor = Stage.ground(centre);
        feathers(floor.clone().add(0, 0.8, 0), 6, 0.8, 0.8f);
        Fx.shock(floor.clone().add(0, 0.1, 0), SHELL, radius * 0.25, radius, 8);
        Fx.crack(floor.clone().add(0, 0.04, 0), Color.fromRGB(0x2A2018), radius * 0.8, 36);
        Stage.sound(floor, Sound.ENTITY_CHICKEN_HURT, 1.2f, 0.5f);
    }

    @Override
    public void meteor(Location ground) {
        splat(ground, false, 2.6f);
    }

    /* ================================================================== panic: a tornado of feathers */

    private final List<ItemDisplay> panic = new ArrayList<>();
    private final List<ItemDisplay> panicEggs = new ArrayList<>();

    /** Beside himself: the neck straight out, the wings beating as fast as they go. */
    @Override
    protected String turnMove() {
        return "rage";
    }

    @Override
    protected int turnMoveTicks() {
        return 50;
    }

    @Override
    public void transitionStart(Location at) {
        de.aetherion.core.api.Vfx.own(at, "boss.nugget.panic", 2.5f, 1.0f);
        Location floor = Stage.ground(at);
        clearPanic();
        Stage.sound(floor, Sound.ENTITY_PARROT_IMITATE_RAVAGER, 1.6f, 0.9f);
        Fx.shock(floor.clone().add(0, 0.15, 0), STRAW, 1.0, 6.0, 12);
        Stage.sound(floor, Sound.ENTITY_CHICKEN_HURT, 1.6f, 1.4f);
        Stage.sound(floor, Sound.ENTITY_CHICKEN_HURT, 1.6f, 0.6f);
        feathers(floor.clone().add(0, 1.5, 0), 6, 0.8, 0.9f);
        for (int i = 0; i < 18; i++) {
            panic.add(stage.prop(floor, "nugget/feather", null, 15));
        }
        // six eggs round him that jump out of the floor one after the other
        for (int i = 0; i < 6; i++) {
            panicEggs.add(stage.prop(floor, "nugget/egg", null, 14));
        }
    }

    @Override
    public void transitionTick(Location at, int tick, int duration) {
        double u = tick / (double) Math.max(1, duration);
        Location floor = Stage.ground(at);
        for (int i = 0; i < panic.size(); i++) {
            ItemDisplay d = panic.get(i);
            if (!Stage.alive(d)) {
                continue;
            }
            double a = tick * (0.25 + u * 0.35) + i * Math.PI * 2 / 18 * 2.3;
            double y = 0.4 + ((i * 0.37 + tick * 0.08) % 4.2);
            double r = 1.5 + y * 0.45;
            Stage.push(d, Stage.prop("nugget/feather", Stage.v(Math.cos(a) * r, y, Math.sin(a) * r),
                    Stage.rot(-a, tick * 0.3 + i, tick * 0.2), 1.3f), 2);
        }
        for (int k = 0; k < panicEggs.size(); k++) {
            double a = Math.PI * 2 * k / 6 + 0.4;
            // whack-a-mole: one egg up at a time, round and round
            boolean up = ((tick / 5) % 6) == k;
            Stage.push(panicEggs.get(k), Stage.prop("nugget/egg", Stage.v(Math.cos(a) * 4.0, up ? 0.0 : -1.4, Math.sin(a) * 4.0),
                    Stage.yaw(-a + (up ? 0.6 : 0)), 1.2f), 3);
            if (up && tick % 5 == 0) {
                Location spot = floor.clone().add(Math.cos(a) * 4.0, 0.3, Math.sin(a) * 4.0);
                Fx.burst(spot, Fx.Bit.SHARD, STRAW, 5, 0.2, 0.35, 10);
                Stage.sound(spot, Sound.BLOCK_SNIFFER_EGG_PLOP, 0.9f, 0.9f + k * 0.08f);
            }
        }
        if (tick % 8 == 0) {
            Fx.shock(floor.clone().add(0, 0.1, 0), STRAW, 1.0, 2.5 + u * 3.0, 7);
        }
        int beep = u < 0.5 ? 10 : u < 0.8 ? 6 : 3;
        if (tick % beep == 0) {
            Stage.sound(floor, Sound.BLOCK_NOTE_BLOCK_BIT, 0.9f, 0.8f + (float) u * 1.1f);
        }
        if (tick % 9 == 0) {
            Stage.sound(floor, Sound.ENTITY_CHICKEN_HURT, 0.9f, 0.9f + (float) u * 0.6f);
        }
    }

    @Override
    public void transitionEnd(Location at) {
        Location floor = Stage.ground(at);
        for (ItemDisplay feather : panic) {
            if (!Stage.alive(feather)) {
                continue;
            }
            double a = rnd(0, Math.PI * 2);
            Stage.Toss toss = stage.tossProp(feather, "nugget/feather", 1.3f, Stage.v(Math.cos(a) * 1.5, 2.0, Math.sin(a) * 1.5),
                    Stage.v(Math.cos(a) * 0.45, 0.25, Math.sin(a) * 0.45));
            toss.gravity = 0.02;
            toss.drag = 0.9;
            toss.rest = 12;
            toss.spin = 0.25f;
            toss.lie = new Quaternionf().rotateX((float) (Math.PI / 2));
        }
        panic.clear();
        for (int k = 0; k < panicEggs.size(); k++) {
            double a = Math.PI * 2 * k / 6 + 0.4;
            stage.remove(panicEggs.get(k));
            splat(floor.clone().add(Math.cos(a) * 4.0, 0, Math.sin(a) * 4.0), false, 1.8f);
        }
        panicEggs.clear();
        Stage.sound(floor, Sound.BLOCK_NOTE_BLOCK_BELL, 1.4f, 1.9f);
        Stage.sound(floor, Sound.ENTITY_CHICKEN_AMBIENT, 1.6f, 0.5f);
        Fx.seal(floor.clone().add(0, 0.12, 0), Fx.Mark.POP, SHELL, 1.0, 6.0, 10);
    }

    private void clearPanic() {
        for (ItemDisplay d : panic) {
            stage.remove(d);
        }
        panic.clear();
        for (ItemDisplay d : panicEggs) {
            stage.remove(d);
        }
        panicEggs.clear();
    }

    /* ================================================================== panic: his brood rains down */

    private final java.util.Map<java.util.UUID, Chick> brood = new java.util.HashMap<>();

    /**
     * MINION_SPAWN lets chickens fall from the sky when he panics. They were plain vanilla chickens with a name tag
     * next to a modelled boss; now each one is his own body at a chick's size, from the tick it is raised.
     */
    @Override
    public boolean dressesMinions() {
        return de.aetherion.bossengine.body.BossBodies.has("mcnugget");
    }

    @Override
    public void raised(LivingEntity minion) {
        if (brood.containsKey(minion.getUniqueId())) {
            return;
        }
        BossBody body = BossBody.dress(instance.getPlugin(), minion, "mcnugget");
        if (body == null) {
            BossBody.forget(minion);
            minion.setInvisible(false);
            return;         // no modelled bodies on this server: it stays the chicken it is
        }
        minion.setCustomNameVisible(false);
        minion.setSilent(true);
        Chick chick = new Chick(minion, body);
        brood.put(minion.getUniqueId(), chick);
        stage.play(chick);
    }

    /**
     * One of the brood: it flutters down beating its wings and shedding down, lands with a plop, shakes itself and
     * runs about cheeping. Beaten, or when its time is up, it goes in a puff of feathers.
     */
    private final class Chick implements Stage.Anim {
        private final LivingEntity mob;
        private final BossBody body;
        private double health;
        private boolean landed;
        private Location last;

        Chick(LivingEntity mob, BossBody body) {
            this.mob = mob;
            this.body = body;
            this.health = mob.getHealth();
            this.last = mob.getLocation();
            body.play("flutter", 6);
            Stage.sound(last, Sound.ENTITY_CHICKEN_AMBIENT, 1.0f, 1.8f);
        }

        @Override
        public boolean tick(int t) {
            if (!mob.isValid() || mob.isDead()) {
                Location mid = last.clone().add(0, 0.4, 0);
                if (mob.isValid()) {
                    mob.remove();       // gone now: the vanilla puff of smoke a dead mob leaves never comes
                }
                body.shatter(8);
                feathers(mid, 4, 0.5, 0.6f);
                Fx.stamp(mid, Fx.Mark.POP, SHELL, 0.7, 7);
                Fx.burst(mid, Fx.Bit.MOTE, STRAW, 5, 0.16, 0.3, 14);
                Stage.sound(mid, Sound.ENTITY_CHICKEN_HURT, 0.9f, 1.8f);
                Stage.sound(mid, Sound.BLOCK_SNIFFER_EGG_PLOP, 0.8f, 1.5f);
                return true;
            }
            last = mob.getLocation();
            if (!landed) {
                if (mob.isOnGround() || t > 160) {
                    landed = true;
                    Location floor = Stage.ground(last);
                    body.play("shake", 16);
                    Fx.shock(floor.clone().add(0, 0.08, 0), STRAW, 0.2, 1.3, 6);
                    feather(floor.clone().add(0, 0.5, 0), new Vector(rnd(-0.1, 0.1), 0.22, rnd(-0.1, 0.1)), 0.5f);
                    Stage.sound(floor, Sound.BLOCK_SNIFFER_EGG_PLOP, 0.9f, 1.6f);
                    Stage.sound(floor, Sound.ENTITY_CHICKEN_AMBIENT, 0.9f, 1.9f);
                } else {
                    if (t % 6 == 0) {
                        body.play("flutter", 6);
                        Stage.sound(last, Sound.ENTITY_PARROT_FLY, 0.5f, 1.7f);
                    }
                    if (t % 9 == 0) {
                        feather(last.clone().add(0, 0.5, 0), new Vector(rnd(-0.05, 0.05), 0.04, rnd(-0.05, 0.05)), 0.45f);
                    }
                    if (t % 14 == 0) {
                        Stage.sound(last, Sound.ENTITY_CHICKEN_AMBIENT, 0.8f, 1.9f);
                    }
                }
            } else if (t % 37 == 0) {
                Stage.sound(last, Sound.ENTITY_CHICKEN_AMBIENT, 0.7f, 1.8f + (float) rnd(0, 0.2));
            }
            double now = mob.getHealth();
            if (now < health - 0.01) {
                body.hurt();
                Stage.sound(last, Sound.ENTITY_CHICKEN_HURT, 0.8f, 1.8f);
            }
            health = now;
            body.tick();
            return false;
        }

        @Override
        public void end() {
            brood.remove(mob.getUniqueId());
            if (body.alive()) {
                body.remove();
            }
        }
    }

    /* ================================================================== death: pop */

    private Location deathAt;
    private ItemDisplay roast;
    private ItemDisplay crown;

    @Override
    protected void deathStart(Location core, LivingEntity body) {
        de.aetherion.core.api.Vfx.own(core, "boss.nugget.death", 2.5f, 1.0f);
        deathAt = Stage.ground(body != null ? body.getLocation() : core);
        Stage.sound(deathAt, Sound.ENTITY_CHICKEN_HURT, 1.6f, 0.5f);
    }

    /** It does not kneel: it flaps in panic while it swells. */
    @Override
    protected String deathMove() {
        return "rage";
    }

    @Override
    protected int deathMoveTicks(int duration) {
        return 26;
    }

    /**
     * He swells. In his panic he lays: eggs drop out of him and burst round his feet; the bigger he gets the faster
     * the timer in him ticks; and then he goes off. Feathers and shell come down for a while. What comes down last
     * is the Terror of the Coop done to a turn, on a platter, and his crown on top of it.
     */
    @Override
    protected void deathTick(Location core, LivingEntity body, int tick, int duration, double startScale) {
        if (deathAt == null) {
            return;
        }
        boolean alive = body != null && body.isValid() && !body.isDead();
        if (tick > 0 && tick < 78 && tick % 26 == 0) {
            move("rage", 26);
        }
        if (tick < 82) {
            double inflate = startScale * (1.0 + Math.min(1.15, tick / 55.0));
            if (alive) {
                AttributeUtil.setBase(body, AttributeUtil.scale(), inflate + Math.sin(tick * 0.9) * 0.08 * (tick / 82.0));
            }
            if (tick % 9 == 0) {
                feathers(core, 1, 0.5, 0.8f);
            }
            if (tick % 8 == 0) {
                Stage.sound(core, Sound.ENTITY_CHICKEN_AMBIENT, 0.9f, 0.55f + tick * 0.008f);
            }
            int gap = tick < 50 ? 12 : tick < 70 ? 6 : 3;
            if (tick % gap == 0) {
                Stage.sound(core, Sound.BLOCK_NOTE_BLOCK_BIT, 0.8f, 1.2f + tick * 0.008f);
                Fx.shock(deathAt.clone().add(0, 0.1, 0), tick < 60 ? STRAW : YOLK, 1.0, 2.5 + tick * 0.04, 6);
            }
            if (tick == 22 || tick == 38 || tick == 52 || tick == 64 || tick == 73) {
                // he lays in his panic: an egg drops out behind him, rolls a step and bursts
                double a = tick * 1.7;
                Location out = deathAt.clone().add(Math.cos(a) * 2.6, 0, Math.sin(a) * 2.6);
                ItemDisplay laid = stage.prop(deathAt, "nugget/egg", null, 14);
                if (laid != null) {
                    Stage.Toss toss = stage.tossProp(laid, "nugget/egg", 0.9f, Stage.v(0, 1.2, 0),
                            Stage.v(Math.cos(a) * 0.22, 0.3, Math.sin(a) * 0.22));
                    toss.rest = 0;
                    toss.spin = 0.4f;
                    toss.onLand = () -> splat(out, false, 1.8f);
                }
                Stage.sound(core, Sound.ENTITY_CHICKEN_EGG, 1.3f, 0.8f);
            }
        }
        if (tick == 82) {
            bodyBurst(8);
            impact(deathAt, STRAW, 6.0);
            Fx.seal(deathAt.clone().add(0, 0.12, 0), Fx.Mark.POP, YOLK, 1.0, 7.0, 12);
            Fx.stamp(core, Fx.Mark.POP, SHELL, 3.2, 10);
            Fx.burst(core, Fx.Bit.MOTE, YOLK, 18, 0.4, 0.5, 20);
            shards(stage, core, 10, 1.3, 1.6f);
            feathers(core, 24, 1.0, 1.0f);
            Stage.sound(core, Sound.BLOCK_NOTE_BLOCK_BELL, 1.5f, 1.9f);
            Stage.sound(core, Sound.ENTITY_CHICKEN_DEATH, 1.4f, 0.6f);
            Stage.sound(core, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.5f);
            if (alive) {
                AttributeUtil.setBase(body, AttributeUtil.scale(), 0.35);
            }
            // what is left of the Terror of the Coop goes up, turning, and his crown after it
            roast = stage.prop(deathAt, "nugget/roast", Stage.prop("nugget/roast", Stage.v(0, 2.2, 0), Stage.rot(0.4, 0.3, 0.2), 0.3f), 15);
            Stage.push(roast, Stage.prop("nugget/roast", Stage.v(0, 5.2, 0), Stage.rot(2.2, 1.4, 0.8), 1.7f), 7);
            crown = stage.prop(deathAt, "nugget/crown", Stage.prop("nugget/crown", Stage.v(0.3, 2.6, 0), Stage.rot(1.0, 0.4, 0.6), 0.4f), 15);
            Stage.push(crown, Stage.prop("nugget/crown", Stage.v(0.6, 6.4, 0.2), Stage.rot(3.2, 1.4, 0.9), 1.5f), 8);
        }
        if (tick == 90 && Stage.alive(roast)) {
            // the platter comes down level and lands
            Stage.push(roast, Stage.prop("nugget/roast", Stage.v(0, 0.02, 0), Stage.yaw(0.5), 1.7f), 7);
        }
        if (tick == 97) {
            Stage.sound(deathAt, Sound.BLOCK_NOTE_BLOCK_BELL, 1.2f, 1.6f);
            Stage.sound(deathAt, Sound.BLOCK_FIRE_EXTINGUISH, 0.9f, 1.3f);
            Fx.shock(deathAt.clone().add(0, 0.1, 0), Vfx.PALE, 0.4, 2.2, 7);
            Vfx.mist(deathAt.clone().add(0, 0.7, 0), Vfx.PALE, 1.2, new Vector(0, 0.04, 0), 30);
        }
        if (tick == 95 && Stage.alive(crown)) {
            // and the crown comes down on top of it
            Stage.push(crown, Stage.prop("nugget/crown", Stage.v(0, 0.72, 0), Stage.rot(0.3, 0.0, 0.12), 1.5f), 7);
        }
        if (tick == 102) {
            Stage.sound(deathAt, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.0f, 1.6f);
            Fx.burst(deathAt.clone().add(0, 1.0, 0), Fx.Bit.SPARK, GOLDEN, 8, 0.18, 0.45, 14);
        }
        if (tick == duration - 8) {
            if (Stage.alive(roast)) {
                Stage.push(roast, Stage.prop("nugget/roast", Stage.v(0, 0.02, 0), Stage.yaw(0.9), 0.05f), 7);
            }
            if (Stage.alive(crown)) {
                Stage.push(crown, Stage.prop("nugget/crown", Stage.v(0, 0.2, 0), Stage.rot(0.3, 0.6, 0.12), 0.05f), 7);
            }
        }
    }
}
