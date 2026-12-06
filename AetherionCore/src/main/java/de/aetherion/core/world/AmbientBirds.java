package de.aetherion.core.world;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Small birds about the worlds, on every server (2026-12-06, Robb after Morningbell's sparrows: "evt, können wir
 * auch diese vögel als art world-prop adden? das ab und an mal, auf den servern, solche vögel einfach vorbei
 * fliegen? oder auch ab und an rum sitzen, und weg fliegen, sobald jemand näher kommt. nur prop.").
 *
 * <p>Now and then, near somebody under the open sky, a little flock flies past high overhead and is gone; less often a
 * few land on the ground a little way off, peck and look about, and fly off when anybody comes close (or after a
 * while by themselves). Sparse on purpose: per world at most one fly-by every couple of minutes and three birds on the
 * ground. Pure props: item displays of the pack's own bird model (gen_world_props.py: bird_sit, bird_fly_up,
 * bird_fly_down on turtle_scute), not saved, no mob, no particle. Config {@code ambient-birds.*}.
 */
public final class AmbientBirds {

    private static final int SIT = 8464;
    private static final int FLY_UP = 8465;
    private static final int FLY_DOWN = 8466;
    private static final String TAG = "aetherion_ambient_bird";
    private static final float SCALE = 0.55f;
    private static final double SHY = 5.0;
    private static final int MAX_BIRDS = 24;

    private enum State { SITTING, FLYING }

    private static final class Bird {
        ItemDisplay body;
        State state;
        Location at;
        Vector heading = new Vector();
        float yaw;
        int t;
        int until;
        double speed;
        double climb;
        boolean flyBy;
    }

    private final JavaPlugin plugin;
    private final List<Bird> birds = new ArrayList<>();
    private final Map<String, Integer> nextFlyBy = new HashMap<>();
    private final Map<String, Integer> nextPerch = new HashMap<>();
    private final List<String> skip;
    private final int flyByMin;
    private final int flyByMax;
    private final int perchMin;
    private final int perchMax;
    private BukkitTask look;
    private BukkitTask move;

    private AmbientBirds(JavaPlugin plugin) {
        this.plugin = plugin;
        var cfg = plugin.getConfig();
        this.skip = cfg.isSet("ambient-birds.skip-worlds") ? cfg.getStringList("ambient-birds.skip-worlds")
                : List.of("aedun_", "lullveins", "aetherion_exile", "world_nether", "world_the_end");
        this.flyByMin = 20 * Math.max(20, cfg.getInt("ambient-birds.fly-by-seconds-min", 100));
        this.flyByMax = Math.max(flyByMin + 20, 20 * cfg.getInt("ambient-birds.fly-by-seconds-max", 260));
        this.perchMin = 20 * Math.max(30, cfg.getInt("ambient-birds.perch-seconds-min", 150));
        this.perchMax = Math.max(perchMin + 20, 20 * cfg.getInt("ambient-birds.perch-seconds-max", 360));
    }

    /** Starts them where {@code ambient-birds.enabled} is on (default on). */
    public static AmbientBirds start(JavaPlugin plugin) {
        if (!plugin.getConfig().getBoolean("ambient-birds.enabled", true)) {
            return null;
        }
        AmbientBirds birds = new AmbientBirds(plugin);
        for (World world : Bukkit.getWorlds()) {
            for (Entity e : world.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
        birds.look = Bukkit.getScheduler().runTaskTimer(plugin, birds::look, 200L, 100L);
        birds.move = Bukkit.getScheduler().runTaskTimer(plugin, birds::move, 2L, 2L);
        plugin.getLogger().info("Ambient birds: on (now and then a fly-by or a few on the ground near players).");
        return birds;
    }

    public void stop() {
        if (look != null) {
            look.cancel();
        }
        if (move != null) {
            move.cancel();
        }
        for (Bird bird : birds) {
            if (bird.body != null && bird.body.isValid()) {
                bird.body.remove();
            }
        }
        birds.clear();
    }

    // ------------------------------------------------------------------ when and where

    private boolean skipped(World world) {
        if (world.getEnvironment() != World.Environment.NORMAL) {
            return true;
        }
        String name = world.getName().toLowerCase(Locale.ROOT);
        for (String piece : skip) {
            if (piece != null && !piece.isBlank() && name.startsWith(piece.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /** Every five seconds: is it time for a fly-by, or for a few to land, in a world somebody stands in? */
    private void look() {
        int now = Bukkit.getCurrentTick();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (World world : Bukkit.getWorlds()) {
            List<Player> players = world.getPlayers();
            if (players.isEmpty() || skipped(world)) {
                continue;
            }
            String key = world.getName();
            Integer flyAt = nextFlyBy.get(key);
            if (flyAt == null) {
                nextFlyBy.put(key, now + rng.nextInt(flyByMin / 2, flyByMax));
            } else if (now >= flyAt) {
                nextFlyBy.put(key, now + rng.nextInt(flyByMin, flyByMax));
                Player under = outside(players);
                if (under != null) {
                    flyBy(under);
                }
            }
            Integer perchAt = nextPerch.get(key);
            if (perchAt == null) {
                nextPerch.put(key, now + rng.nextInt(perchMin / 2, perchMax));
            } else if (now >= perchAt) {
                nextPerch.put(key, now + rng.nextInt(perchMin, perchMax));
                Player near = outside(players);
                if (near != null && sittingIn(world) == 0) {
                    land(near);
                }
            }
        }
    }

    /** A random player of these under the open sky (not in a mine, not under a roof, not in a film's seat). */
    private static Player outside(List<Player> players) {
        List<Player> open = new ArrayList<>();
        for (Player player : players) {
            if (player.isDead() || player.getGameMode() == org.bukkit.GameMode.SPECTATOR || player.isInsideVehicle()) {
                continue;
            }
            Location at = player.getLocation();
            if (at.getBlock().getLightFromSky() >= 14) {
                open.add(player);
            }
        }
        return open.isEmpty() ? null : open.get(ThreadLocalRandom.current().nextInt(open.size()));
    }

    private int sittingIn(World world) {
        int n = 0;
        for (Bird bird : birds) {
            if (bird.state == State.SITTING && bird.at.getWorld() == world) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ a fly-by

    private void flyBy(Player player) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Location eye = player.getLocation();
        World world = eye.getWorld();
        double angle = rng.nextDouble(Math.PI * 2);
        Vector in = new Vector(Math.cos(angle), 0, Math.sin(angle));
        // they come from 30 blocks out and pass a few blocks beside the player, high up
        Vector side = new Vector(-in.getZ(), 0, in.getX()).multiply(rng.nextDouble(-9, 9));
        Location start = eye.clone().add(in.clone().multiply(30)).add(side);
        double ground = Math.max(world.getHighestBlockYAt(start), eye.getBlockY());
        start.setY(Math.max(eye.getY() + rng.nextDouble(9, 15), ground + 6));
        if (!world.isChunkLoaded(start.getBlockX() >> 4, start.getBlockZ() >> 4)) {
            return;
        }
        Vector heading = in.clone().multiply(-1).rotateAroundY(rng.nextDouble(-0.15, 0.15)).normalize();
        int count = 1 + rng.nextInt(3);
        for (int i = 0; i < count && birds.size() < MAX_BIRDS; i++) {
            Location at = start.clone().add(rng.nextDouble(-1.6, 1.6), rng.nextDouble(-0.8, 0.8), rng.nextDouble(-1.6, 1.6));
            Bird bird = new Bird();
            bird.flyBy = true;
            bird.heading = heading.clone();
            bird.yaw = yaw(heading);
            bird.speed = rng.nextDouble(0.5, 0.62);
            bird.climb = rng.nextDouble(-0.02, 0.03);
            bird.until = 64 + rng.nextInt(10);
            bird.at = at;
            bird.at.setYaw(bird.yaw);
            bird.body = spawn(at, FLY_UP, 1.0f);
            bird.state = State.FLYING;
            bird.t = i;
            birds.add(bird);
        }
        world.playSound(start, Sound.ENTITY_PARROT_FLY, SoundCategory.AMBIENT, 0.35f, 1.7f);
    }

    // ------------------------------------------------------------------ a few on the ground

    private void land(Player player) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        World world = player.getWorld();
        for (int tries = 0; tries < 6; tries++) {
            double angle = rng.nextDouble(Math.PI * 2);
            double dist = rng.nextDouble(12, 22);
            Location spot = player.getLocation().add(Math.cos(angle) * dist, 0, Math.sin(angle) * dist);
            Location ground = ground(world, spot.getX(), spot.getZ(), player.getLocation().getY());
            if (ground == null || nearestPlayer(world, ground) < 10.0) {
                continue;
            }
            int count = 1 + rng.nextInt(3);
            for (int i = 0; i < count && birds.size() < MAX_BIRDS; i++) {
                Location each = i == 0 ? ground
                        : ground(world, ground.getX() + rng.nextDouble(-1.5, 1.5), ground.getZ() + rng.nextDouble(-1.5, 1.5), ground.getY());
                if (each == null) {
                    continue;
                }
                Bird bird = new Bird();
                bird.yaw = rng.nextFloat() * 360f;
                bird.at = each.clone().add(0, 0.14, 0);
                bird.at.setYaw(bird.yaw);
                bird.body = spawn(bird.at, SIT, 0.6f);
                bird.state = State.SITTING;
                bird.t = 0;
                bird.until = 20 * rng.nextInt(90, 180);
                birds.add(bird);
            }
            return;
        }
    }

    /** The top of open, dry, solid ground near (x, z) within a few blocks of {@code y}; null when there is none. */
    private static Location ground(World world, double x, double z, double y) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
            return null;
        }
        int top = world.getHighestBlockYAt(bx, bz);
        if (Math.abs(top - y) > 8) {
            return null;
        }
        Block block = world.getBlockAt(bx, top, bz);
        Material type = block.getType();
        if (!type.isSolid() || block.isLiquid() || type.name().contains("GLASS") || type.name().contains("LEAVES")
                || type == Material.BARRIER || type == Material.LIGHT) {
            return null;
        }
        Block above = block.getRelative(0, 1, 0);
        if (above.getType().isSolid() || above.isLiquid() || above.getRelative(0, 1, 0).getType().isSolid()) {
            return null;
        }
        return new Location(world, bx + 0.5, top + 1.0, bz + 0.5);
    }

    // ------------------------------------------------------------------ every other tick

    private void move() {
        if (birds.isEmpty()) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (Iterator<Bird> it = birds.iterator(); it.hasNext();) {
            Bird bird = it.next();
            if (bird.body == null || !bird.body.isValid()) {
                it.remove();
                continue;
            }
            bird.t += 2;
            if (bird.state == State.SITTING) {
                Player near = nearest(bird.at.getWorld(), bird.at);
                if (bird.t >= bird.until || (near != null && near.getLocation().distance(bird.at) < SHY)) {
                    takeOff(bird, near);
                    continue;
                }
                if (bird.t % 30 == 0 && rng.nextInt(3) == 0) {
                    peck(bird);
                } else if (bird.t % 30 == 14 && rng.nextInt(3) == 0) {
                    bird.yaw += rng.nextFloat(-70f, 70f);
                    Location turn = bird.at.clone();
                    turn.setYaw(bird.yaw);
                    bird.at = turn;
                    bird.body.teleport(turn);
                }
                continue;
            }
            double k = Math.min(1.0, bird.t / 44.0);
            double speed = bird.flyBy ? bird.speed : 0.32 + 0.25 * k;
            double climb = bird.flyBy ? bird.climb : 0.34 - 0.18 * k;
            Location next = bird.at.clone().add(bird.heading.getX() * speed, climb, bird.heading.getZ() * speed);
            next.setYaw(bird.yaw);
            bird.at = next;
            if (!next.getWorld().isChunkLoaded(next.getBlockX() >> 4, next.getBlockZ() >> 4)) {
                bird.body.remove();
                it.remove();
                continue;
            }
            bird.body.teleport(next);
            // the wings: a flap every other step, a fly-by glides now and then
            boolean glide = bird.flyBy && (bird.t / 12) % 3 == 2;
            bird.body.setItemStack(model(glide ? FLY_DOWN : ((bird.t / 2) % 2 == 0 ? FLY_UP : FLY_DOWN)));
            if (bird.t >= bird.until) {
                bird.body.remove();
                it.remove();
            }
        }
    }

    private void takeOff(Bird bird, Player from) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vector away = from == null ? new Vector(rng.nextDouble(-1, 1), 0, rng.nextDouble(-1, 1))
                : bird.at.toVector().subtract(from.getLocation().toVector()).setY(0);
        if (away.lengthSquared() < 0.01) {
            away = new Vector(1, 0, 0);
        }
        away.normalize().rotateAroundY(rng.nextDouble(-0.6, 0.6));
        bird.heading = away;
        bird.yaw = yaw(away);
        bird.state = State.FLYING;
        bird.flyBy = false;
        bird.t = 0;
        bird.until = 44;
        bird.body.setItemStack(model(FLY_UP));
        World world = bird.at.getWorld();
        world.playSound(bird.at, Sound.ENTITY_PARROT_FLY, SoundCategory.AMBIENT, 0.5f, 1.6f);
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

    // ------------------------------------------------------------------ helpers

    private static ItemDisplay spawn(Location at, int cmd, float viewRange) {
        return at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(model(cmd));
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setViewRange(viewRange);
            d.setTeleportDuration(2);
            d.setInterpolationDuration(3);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBillboard(Display.Billboard.FIXED);
            d.setShadowRadius(0f);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(SCALE, SCALE, SCALE), flip()));
        });
    }

    private static float yaw(Vector heading) {
        return (float) Math.toDegrees(Math.atan2(-heading.getX(), heading.getZ()));
    }

    private static Player nearest(World world, Location at) {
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

    private static double nearestPlayer(World world, Location at) {
        Player p = nearest(world, at);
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
