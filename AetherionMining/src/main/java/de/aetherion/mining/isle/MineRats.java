package de.aetherion.mining.isle;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The rats of the mine (2026-12-09, the plan: "ab und zu passiert etwas: ... Ratten"). Where people eat and where
 * nobody walks for long, a rat sits: at the station huts, by the crew's heading, along the lower Haul Road, in the
 * dark of the floor. It sits up, turns, takes a few steps, squeaks. Come within a few blocks and it bolts along the
 * floor away from you and is gone into a crack; after a while one sits there again.
 *
 * <p>A rat is no mob: one item display (the models {@code rat_sit} / {@code rat_run} of gen_mob_models.py,
 * minecraft:popped_chorus_fruit 8721 / 8722) that this class walks over free floor. It cannot be hit and drops
 * nothing. Rats are up only while a player is within two dozen blocks of their place, so they cost nothing where
 * nobody is. Their voice is the pack's {@code mob.rat.squeak} / {@code mob.rat.scurry} (recorded game sounds).
 *
 * <p>The places are the isle's ({@link #SPOTS}; {@code mine-scenes.rats.spots} replaces them, "x y z" each), and
 * only where the pillar isle stands ({@link MineWorld#pillarIsle}). A rat only ever appears on a free cell of floor
 * near its place.
 */
final class MineRats {

    static final String TAG = "ae_mine_rat";
    private static final int CMD_SIT = 8721;
    private static final int CMD_RUN = 8722;
    private static final float SIZE = 1.3f;
    private static final double SHOW = 24.0;
    private static final double SCARE = 4.6;
    /** Blocks a tick (this class ticks every second tick): about seven blocks a second, faster than a miner runs. */
    private static final double RUN = 0.36;
    private static final double WALK = 0.09;

    /** The isle's rat places: the station huts, Kip's hut, the crew's heading, the Haul Road's dark laps, the floor. */
    private static final String[] SPOTS = {
        "19 55 560", "53 55 594", "88 10 559", "29 0 544", "28 -15 573", "87 -35 559", "53 -35 505", "25 -35 576",
        "77 -50 548", "43 -70 535", "54 -80 594", "22 -80 565", "84 -80 560", "39 -210 576", "48 -210 558",
    };

    private static final class Rat {
        ItemDisplay body;
        double x;
        double y;
        double z;
        float yaw;
        /** Where it is going, cell by cell; empty while it sits. */
        final List<double[]> path = new ArrayList<>();
        boolean fleeing;
        boolean running;
        int idle;
        /** Sinking into its crack: ticks left, 0 while it is about. */
        int gone;
    }

    private static final class Place {
        final Location at;
        final List<Rat> rats = new ArrayList<>();
        /** Not before this age does a rat sit here again. */
        int nextAt;

        Place(Location at) {
            this.at = at;
        }
    }

    private final MineIsle isle;
    private final List<Place> places = new ArrayList<>();
    private int age;

    MineRats(MineIsle isle) {
        this.isle = isle;
    }

    void load() {
        removeAll();
        places.clear();
        if (!isle.plugin().getConfig().getBoolean("mine-scenes.rats.enabled", true) || !MineWorld.pillarIsle(isle.plugin())) {
            return;
        }
        List<String> raw = isle.plugin().getConfig().getStringList("mine-scenes.rats.spots");
        for (String spot : raw.isEmpty() ? List.of(SPOTS) : raw) {
            Location at = MineWorld.point(isle.plugin(), spot);
            if (at != null) {
                places.add(new Place(at));
            }
        }
    }

    int size() {
        return places.size();
    }

    /** Every second tick. */
    void tick() {
        age++;
        for (Place place : places) {
            World world = place.at.getWorld();
            boolean near = false;
            if (world.isChunkLoaded(place.at.getBlockX() >> 4, place.at.getBlockZ() >> 4)) {
                for (Player player : world.getPlayers()) {
                    if (player.getLocation().distanceSquared(place.at) <= SHOW * SHOW) {
                        near = true;
                        break;
                    }
                }
            }
            if (!near) {
                for (Rat rat : place.rats) {
                    rat.body.remove();
                }
                place.rats.clear();
                continue;
            }
            if (place.rats.isEmpty() && age >= place.nextAt && age % 20 == 0) {
                Rat rat = sit(place);
                if (rat != null) {
                    place.rats.add(rat);
                } else {
                    place.nextAt = age + 200;
                }
            }
            Iterator<Rat> it = place.rats.iterator();
            while (it.hasNext()) {
                Rat rat = it.next();
                if (!rat.body.isValid() || !live(world, rat)) {
                    rat.body.remove();
                    it.remove();
                    // it comes back when the place has been quiet for a while
                    place.nextAt = age + 300 + ThreadLocalRandom.current().nextInt(500);
                }
            }
        }
    }

    /** One step of a rat's life; false when it has gone into its crack. */
    private boolean live(World world, Rat rat) {
        if (rat.gone > 0) {
            if (--rat.gone == 0) {
                return false;
            }
            pose(rat, Math.max(0.05f, rat.gone / 6f));
            return true;
        }
        Player scare = null;
        double scareDist = SCARE * SCARE;
        boolean heard = false;
        for (Player player : world.getPlayers()) {
            double d = dist2(player.getLocation(), rat);
            if (d < scareDist && !player.isSneaking()) {
                scareDist = d;
                scare = player;
            }
            heard |= d < 12.0 * 12.0;
        }
        if (scare != null && !rat.fleeing) {
            rat.fleeing = true;
            rat.path.clear();
            flee(world, rat, scare.getLocation());
            world.playSound(new Location(world, rat.x, rat.y, rat.z), "aetherion:mob.rat.squeak", SoundCategory.AMBIENT, 0.8f, 1.0f);
        }
        if (!rat.path.isEmpty()) {
            walk(world, rat, rat.fleeing ? RUN : WALK);
            if (rat.path.isEmpty() && rat.fleeing) {
                // into the crack at the end of its run
                rat.gone = 6;
            }
            return true;
        }
        if (rat.fleeing) {
            rat.gone = 6;
            return true;
        }
        if (--rat.idle <= 0) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            rat.idle = 30 + random.nextInt(60);
            int what = random.nextInt(5);
            if (what == 0 && heard) {
                world.playSound(new Location(world, rat.x, rat.y, rat.z), "aetherion:mob.rat.squeak", SoundCategory.AMBIENT, 0.45f, 1.0f);
            } else if (what <= 2) {
                rat.yaw += random.nextInt(-80, 81);
                show(rat, false);
            } else {
                wander(world, rat);
            }
        }
        return true;
    }

    private static double dist2(Location at, Rat rat) {
        double dx = at.getX() - rat.x;
        double dy = at.getY() - rat.y;
        double dz = at.getZ() - rat.z;
        return dx * dx + dy * dy + dz * dz;
    }

    // ------------------------------------------------------------------ where a rat can be

    /** A cell a rat can stand in: free, on something solid, not in water; a step up or down counts as the same floor. */
    private static boolean floor(World world, int x, int y, int z) {
        Block feet = world.getBlockAt(x, y, z);
        if (!feet.isPassable() || feet.isLiquid() || feet.getType() == Material.LADDER) {
            return false;
        }
        Block under = world.getBlockAt(x, y - 1, z);
        return !under.isPassable() && !under.isLiquid();
    }

    /** The floor's cell in this column at {@code y}, one above or one below; {@link Integer#MIN_VALUE} when none. */
    private static int floorNear(World world, int x, int y, int z) {
        for (int dy : new int[] {0, -1, 1}) {
            if (floor(world, x, y + dy, z)) {
                return y + dy;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** How high the floor of a cell lies (a slab's or a stair's top is lower than a block's). */
    private static double top(World world, int x, int y, int z) {
        Block under = world.getBlockAt(x, y - 1, z);
        double height = under.getBoundingBox().getHeight();
        return height > 0.0 && height < 1.0 ? y - 1 + height : y;
    }

    private Rat sit(Place place) {
        World world = place.at.getWorld();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int tries = 0; tries < 10; tries++) {
            int x = place.at.getBlockX() + random.nextInt(-4, 5);
            int z = place.at.getBlockZ() + random.nextInt(-4, 5);
            int y = floorNear(world, x, place.at.getBlockY(), z);
            if (y == Integer.MIN_VALUE) {
                continue;
            }
            boolean seen = false;
            for (Player player : world.getPlayers()) {
                // never out of thin air under somebody's nose
                seen |= player.getLocation().distanceSquared(new Location(world, x + 0.5, y, z + 0.5)) < 7.0 * 7.0;
            }
            if (seen) {
                continue;
            }
            Rat rat = new Rat();
            rat.x = x + 0.5;
            rat.y = top(world, x, y, z);
            rat.z = z + 0.5;
            rat.yaw = random.nextInt(360);
            rat.idle = 20 + random.nextInt(40);
            Location at = new Location(world, rat.x, rat.y, rat.z, rat.yaw, 0f);
            rat.body = world.spawn(at, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setItemStack(model(CMD_SIT));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setBillboard(Display.Billboard.FIXED);
                d.setViewRange(0.45f);
                d.setShadowRadius(0.18f);
                d.setShadowStrength(0.5f);
                d.setTeleportDuration(2);
                d.setInterpolationDuration(2);
                d.setTransformationMatrix(matrix(1f));
            });
            return rat;
        }
        return null;
    }

    private static ItemStack model(int cmd) {
        ItemStack item = new ItemStack(Material.POPPED_CHORUS_FRUIT);
        item.editMeta(meta -> meta.setCustomModelData(cmd));
        return item;
    }

    /** An item display draws its item turned half round: turned back, at the rat's size (times {@code grown}). */
    private static Matrix4f matrix(float grown) {
        return new Matrix4f().scale(SIZE * grown).rotateY((float) Math.PI);
    }

    private void pose(Rat rat, float grown) {
        rat.body.setInterpolationDelay(0);
        rat.body.setInterpolationDuration(2);
        rat.body.setTransformationMatrix(matrix(grown).translate(0f, -(1f - grown) * 0.2f, 0f));
    }

    private void show(Rat rat, boolean running) {
        if (running != rat.running) {
            rat.running = running;
            rat.body.setItemStack(model(running ? CMD_RUN : CMD_SIT));
        }
        rat.body.teleport(new Location(rat.body.getWorld(), rat.x, rat.y, rat.z, rat.yaw, 0f));
    }

    // ------------------------------------------------------------------ how a rat moves

    private static final int[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /** Away from {@code from}: up to nine cells, each the free neighbour that gains the most distance. */
    private void flee(World world, Rat rat, Location from) {
        int x = (int) Math.floor(rat.x);
        int y = (int) Math.floor(rat.y + 0.6);
        int z = (int) Math.floor(rat.z);
        for (int step = 0; step < 9; step++) {
            int bestX = 0;
            int bestY = 0;
            int bestZ = 0;
            double best = square(x + 0.5 - from.getX()) + square(z + 0.5 - from.getZ()) + 0.5;
            boolean found = false;
            for (int[] way : WAYS) {
                int nx = x + way[0];
                int nz = z + way[1];
                int ny = floorNear(world, nx, y, nz);
                if (ny == Integer.MIN_VALUE) {
                    continue;
                }
                // not through a corner between two walls
                if (way[0] != 0 && way[1] != 0
                        && (floorNear(world, x + way[0], y, z) == Integer.MIN_VALUE || floorNear(world, x, y, z + way[1]) == Integer.MIN_VALUE)) {
                    continue;
                }
                double d = square(nx + 0.5 - from.getX()) + square(nz + 0.5 - from.getZ());
                if (d > best) {
                    best = d;
                    bestX = nx;
                    bestY = ny;
                    bestZ = nz;
                    found = true;
                }
            }
            if (!found) {
                break;
            }
            x = bestX;
            y = bestY;
            z = bestZ;
            rat.path.add(new double[] {x + 0.5, top(world, x, y, z), z + 0.5});
        }
    }

    /** A few steps to a free cell near by, slowly. */
    private void wander(World world, Rat rat) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int x = (int) Math.floor(rat.x);
        int y = (int) Math.floor(rat.y + 0.6);
        int z = (int) Math.floor(rat.z);
        int[] way = WAYS[random.nextInt(4)];
        for (int step = 0, steps = 1 + random.nextInt(3); step < steps; step++) {
            int ny = floorNear(world, x + way[0], y, z + way[1]);
            if (ny == Integer.MIN_VALUE) {
                break;
            }
            x += way[0];
            y = ny;
            z += way[1];
            rat.path.add(new double[] {x + 0.5, top(world, x, y, z), z + 0.5});
        }
    }

    private static double square(double v) {
        return v * v;
    }

    /** Towards the next cell of its path at {@code speed} blocks a tick (two ticks at a time). */
    private void walk(World world, Rat rat, double speed) {
        double left = speed * 2;
        while (left > 0 && !rat.path.isEmpty()) {
            double[] to = rat.path.get(0);
            double dx = to[0] - rat.x;
            double dz = to[2] - rat.z;
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (flat <= left) {
                rat.x = to[0];
                rat.y = to[1];
                rat.z = to[2];
                rat.path.remove(0);
                left -= flat;
            } else {
                rat.x += dx / flat * left;
                rat.z += dz / flat * left;
                rat.y += (to[1] - rat.y) * Math.min(1.0, left / flat);
                left = 0;
            }
            if (flat > 0.001) {
                rat.yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            }
        }
        show(rat, true);
        if (rat.fleeing && age % 3 == 0) {
            world.playSound(new Location(world, rat.x, rat.y, rat.z), "aetherion:mob.rat.scurry", SoundCategory.AMBIENT, 0.5f, 1.0f);
        }
        if (rat.path.isEmpty() && !rat.fleeing) {
            show(rat, false);
        }
    }

    void removeAll() {
        for (Place place : places) {
            for (Rat rat : place.rats) {
                rat.body.remove();
            }
            place.rats.clear();
        }
    }

    String status() {
        int up = 0;
        for (Place place : places) {
            up += place.rats.size();
        }
        return "§7Rats: §f" + places.size() + " places§7, §f" + up + " §7about";
    }
}
