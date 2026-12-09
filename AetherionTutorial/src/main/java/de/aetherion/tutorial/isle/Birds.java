package de.aetherion.tutorial.isle;

import de.aetherion.tutorial.TutorialPlugin;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Small birds beside the Bell Steps (Robb 2026-12-06: "kleine vögel props. wenn man ganz am anfang, die treppen runter
 * geht. nach oda, auf dem weg zu burr. das die dann los fliegen"). A handful of sparrows sit on the slope either side
 * of the steps (marks {@code steps_top} to {@code steps_foot}), peck and look about; when somebody comes down the
 * steps close to one, it flies off away from them, up and over the hill, and is gone. A minute or so later it is back
 * on its spot, once nobody stands near it.
 *
 * <p>2026-12-06 (Robb: "ich dachte eher, das evt ein paar da sitzen, wo die erste bank is. und die fliegen dann weg,
 * sobald man da die treppe runter kommt"): they sit at the first bench (the balcony on the first landing), on its
 * seats and the paving in front, and the whole little flock takes off together as soon as somebody comes down the
 * first flight towards them. Only where no such bench stands do they sit on the slope as before.
 *
 * <p>They are item displays of our own model (gen_world_props.py: bird_sit, bird_fly_up, bird_fly_down), not mobs:
 * no vanilla animal, no particle.
 */
final class Birds {

    private static final int SIT = 8464;
    private static final int FLY_UP = 8465;
    private static final int FLY_DOWN = 8466;
    private static final int COUNT = 6;
    private static final float SCALE = 0.55f;
    /** How near a player comes before a bird takes off, blocks. */
    private static final double SHY = 5.0;
    /** At the bench: they go while somebody is still on the stairs above them. */
    private static final double SHY_BENCH = 9.0;
    private static final int FLIGHT_TICKS = 44;
    /** Ticks it is away before it comes back to its spot. */
    private static final int AWAY_MIN = 20 * 50;
    private static final int AWAY_MAX = 20 * 80;
    static final String TAG = "aetherion_bird";

    private enum State { SITTING, FLYING, AWAY }

    private static final class Bird {
        final Location perch;
        ItemDisplay body;
        State state = State.AWAY;
        int t;
        int backAt;
        Vector heading = new Vector();
        Location at;
        float yaw;

        Bird(Location perch) {
            this.perch = perch;
        }
    }

    private final TutorialPlugin plugin;
    private final Isle isle;
    private final List<Bird> birds = new ArrayList<>();
    private boolean placed;
    /** true when they sit at the bench: one flock, all go when one goes */
    private boolean flock;

    Birds(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
    }

    /** Every other tick (from the island's fast clock). */
    void tick() {
        if (!plugin.getConfig().getBoolean("isle.birds", true)) {
            return;
        }
        if (!placed) {
            placed = true;
            findPerches();
        }
        int now = Bukkit.getCurrentTick();
        if (now % 2 != 0 || birds.isEmpty()) {
            return;
        }
        World world = isle.world();
        for (Bird bird : birds) {
            switch (bird.state) {
                case AWAY -> {
                    if (now >= bird.backAt && nearest(world, bird.perch) > (flock ? 14.0 : 10.0)
                            && world.isChunkLoaded(bird.perch.getBlockX() >> 4, bird.perch.getBlockZ() >> 4)) {
                        sitDown(bird);
                    }
                }
                case SITTING -> sit(bird, world, now);
                case FLYING -> fly(bird, now);
            }
        }
    }

    void clear() {
        for (Bird bird : birds) {
            if (bird.body != null && bird.body.isValid()) {
                bird.body.remove();
            }
            bird.body = null;
            bird.state = State.AWAY;
        }
    }

    // ------------------------------------------------------------------ where they sit

    private void findPerches() {
        World world = isle.world();
        Location top = isle.marks().at(world, "steps_top");
        Location foot = isle.marks().at(world, "steps_foot");
        if (top == null || foot == null) {
            plugin.getLogger().info("[Morningbell] no marks steps_top/steps_foot: no birds on the Bell Steps.");
            return;
        }
        List<Location> bench = isle.props() == null ? List.of() : isle.props().firstBenchPerches(top, foot);
        if (!bench.isEmpty()) {
            for (Location perch : bench) {
                birds.add(new Bird(perch));
            }
            flock = true;
            Location b = bench.get(0);
            plugin.getLogger().info("[Morningbell] " + birds.size() + " birds sit at the first bench of the Bell Steps ("
                    + b.getBlockX() + " " + b.getBlockY() + " " + b.getBlockZ() + ").");
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        double dx = foot.getX() - top.getX();
        double dz = foot.getZ() - top.getZ();
        double len = Math.max(1.0, Math.hypot(dx, dz));
        double sx = -dz / len;
        double sz = dx / len;
        for (int i = 0; i < COUNT; i++) {
            double along = 0.12 + 0.76 * (i + rng.nextDouble(0.2, 0.8)) / COUNT;
            double side = (i % 2 == 0 ? 1.0 : -1.0) * rng.nextDouble(3.2, 4.6);
            double x = top.getX() + dx * along + sx * side;
            double z = top.getZ() + dz * along + sz * side;
            double yGuess = top.getY() + (foot.getY() - top.getY()) * along;
            Location ground = ground(world, x, z, yGuess);
            if (ground != null) {
                birds.add(new Bird(ground));
            }
        }
        plugin.getLogger().info("[Morningbell] " + birds.size() + " birds sit beside the Bell Steps.");
    }

    /** The top of the first solid block under (x, z) near {@code y}, with air over it; null when there is none. */
    private static Location ground(World world, double x, double z, double y) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        for (int by = (int) y + 5; by >= (int) y - 8; by--) {
            Block block = world.getBlockAt(bx, by, bz);
            Block above = block.getRelative(0, 1, 0);
            if (block.getType().isSolid() && !above.getType().isSolid() && !above.isLiquid()
                    && block.getType() != Material.WATER) {
                return new Location(world, bx + 0.5, by + 1.0, bz + 0.5);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ sitting

    private void sitDown(Bird bird) {
        World world = bird.perch.getWorld();
        bird.yaw = ThreadLocalRandom.current().nextFloat() * 360f;
        Location at = bird.perch.clone().add(0, 0.14 * SCALE / 0.55, 0);
        at.setYaw(bird.yaw);
        bird.at = at;
        bird.body = world.spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(model(SIT));
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setBrightness(null);
            d.setViewRange(0.6f);
            d.setTeleportDuration(2);
            d.setInterpolationDuration(3);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBillboard(Display.Billboard.FIXED);
            d.setShadowRadius(0f);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(SCALE, SCALE, SCALE), flip()));
        });
        bird.state = State.SITTING;
        bird.t = 0;
    }

    private void sit(Bird bird, World world, int now) {
        if (bird.body == null || !bird.body.isValid()) {
            bird.state = State.AWAY;
            bird.backAt = now + 200;
            return;
        }
        bird.t += 2;
        Player near = nearestPlayer(world, bird.at);
        if (near != null && near.getLocation().distance(bird.at) < (flock ? SHY_BENCH : SHY)) {
            takeOff(bird, near);
            if (flock) {
                // the others go with it, each a moment later
                int delay = 1;
                for (Bird other : birds) {
                    if (other != bird && other.state == State.SITTING && other.body != null) {
                        Bird going = other;
                        Bukkit.getScheduler().runTaskLater(plugin, () -> {
                            if (going.state == State.SITTING && going.body != null && going.body.isValid() && near.isOnline()) {
                                takeOff(going, near);
                            }
                        }, delay);
                        delay += ThreadLocalRandom.current().nextInt(1, 4);
                    }
                }
            }
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        // now and then a peck (it bobs forward) or a look about (it turns)
        if (bird.t % 30 == 0 && rng.nextInt(3) == 0) {
            peck(bird);
        } else if (bird.t % 30 == 14 && rng.nextInt(3) == 0) {
            bird.yaw += rng.nextFloat(-70f, 70f);
            Location turn = bird.at.clone();
            turn.setYaw(bird.yaw);
            bird.at = turn;
            bird.body.teleport(turn);
        }
        if (bird.t % 100 == 40 && rng.nextInt(2) == 0) {
            world.playSound(bird.at, Sound.ENTITY_PARROT_AMBIENT, SoundCategory.AMBIENT, 0.25f, 1.9f);
        }
    }

    private void peck(Bird bird) {
        ItemDisplay body = bird.body;
        body.setInterpolationDelay(0);
        body.setTransformation(new Transformation(new Vector3f(0f, -0.04f, 0f),
                new Quaternionf().rotateX((float) Math.toRadians(28)), new Vector3f(SCALE, SCALE, SCALE), flip()));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (body.isValid() && bird.state == State.SITTING) {
                body.setInterpolationDelay(0);
                body.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                        new Vector3f(SCALE, SCALE, SCALE), flip()));
            }
        }, 4L);
    }

    // ------------------------------------------------------------------ flying off

    private void takeOff(Bird bird, Player from) {
        Vector away = bird.at.toVector().subtract(from.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 0.01) {
            away = new Vector(1, 0, 0);
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        away.normalize().rotateAroundY(rng.nextDouble(-0.6, 0.6));
        bird.heading = away;
        bird.yaw = (float) Math.toDegrees(Math.atan2(-away.getX(), away.getZ()));
        bird.state = State.FLYING;
        bird.t = 0;
        bird.body.setItemStack(model(FLY_UP));
        World world = bird.at.getWorld();
        world.playSound(bird.at, Sound.ENTITY_PARROT_FLY, SoundCategory.AMBIENT, 0.6f, 1.6f);
        world.playSound(bird.at, Sound.ENTITY_PARROT_AMBIENT, SoundCategory.AMBIENT, 0.3f, 2.0f);
    }

    private void fly(Bird bird, int now) {
        if (bird.body == null || !bird.body.isValid()) {
            bird.state = State.AWAY;
            bird.backAt = now + AWAY_MIN;
            return;
        }
        bird.t += 2;
        double k = bird.t / (double) FLIGHT_TICKS;
        // quick off the ground, then a long climb away
        double speed = 0.32 + 0.25 * k;
        double climb = 0.34 - 0.18 * k;
        Location next = bird.at.clone().add(bird.heading.getX() * speed, climb, bird.heading.getZ() * speed);
        next.setYaw(bird.yaw);
        bird.at = next;
        bird.body.teleport(next);
        // the wings: up and down every other step
        bird.body.setItemStack(model((bird.t / 2) % 2 == 0 ? FLY_UP : FLY_DOWN));
        if (bird.t >= FLIGHT_TICKS) {
            bird.body.remove();
            bird.body = null;
            bird.state = State.AWAY;
            bird.backAt = now + ThreadLocalRandom.current().nextInt(AWAY_MIN, AWAY_MAX);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static Player nearestPlayer(World world, Location at) {
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player player : world.getPlayers()) {
            double d = player.getLocation().distanceSquared(at);
            if (d < bestD) {
                bestD = d;
                best = player;
            }
        }
        return best;
    }

    private static double nearest(World world, Location at) {
        Player p = nearestPlayer(world, at);
        return p == null ? Double.MAX_VALUE : p.getLocation().distance(at);
    }

    private static ItemStack model(int cmd) {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Item displays draw their item turned half way round: this turns it back (the model's front is +z). */
    private static Quaternionf flip() {
        return new Quaternionf().rotateY((float) Math.PI);
    }
}
