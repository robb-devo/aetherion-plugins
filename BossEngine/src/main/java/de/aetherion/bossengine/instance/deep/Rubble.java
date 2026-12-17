package de.aetherion.bossengine.instance.deep;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A boss of the Deep breaks its arena (2026-12-17, Robb after his and Nicki's run: "Ich habe doch extra spezifisch
 * gesagt, die Arena darf zerstört werden. Und weder Boss 1 noch Boss Floor 2 haben irgendwie die Arena auch nur
 * ansatzweise kaputt gemacht"). Craters where its blows land (the floor's top row turns to rubble, never a hole) and
 * bites out of the walls it crashes into; the pieces fly as block displays, never falling blocks, and a few stay
 * lying where they fell.
 *
 * <p>Only inside a run (the arena's world is the run's own, never saved, deleted when the run is over: nothing has to
 * be put back). Barriers, gates' blocks and the floor's lower rows are never touched.
 */
final class Rubble {

    /** Never broken: the run's barriers, light, anything that holds the world together. */
    private static final Set<Material> KEEP = Set.of(Material.BARRIER, Material.LIGHT, Material.BEDROCK,
            Material.STRUCTURE_VOID, Material.END_PORTAL_FRAME, Material.WATER, Material.LAVA);

    /** The floor of the Warden's Prison after a blow. */
    static final Material[] PRISON = {Material.COBBLED_DEEPSLATE, Material.CRACKED_DEEPSLATE_BRICKS,
            Material.GRAVEL, Material.CRACKED_STONE_BRICKS, Material.TUFF, Material.COBBLESTONE};
    /** The frozen lake after a blow. */
    static final Material[] ICE = {Material.PACKED_ICE, Material.SNOW_BLOCK, Material.BLUE_ICE, Material.CALCITE,
            Material.PACKED_ICE, Material.SNOW_BLOCK};

    private Rubble() {
    }

    /**
     * A crater: the floor's top row within {@code radius} of {@code middle} turns to rubble (the middle most),
     * {@code debris} pieces of what was there fly up and out, some stay. {@code floorY} is the height players stand at.
     */
    static void crater(Plugin plugin, DeepArena arena, Location middle, double radius, double floorY, Material[] palette,
                       int debris) {
        if (arena == null || !arena.real() || middle == null || middle.getWorld() == null) {
            return;
        }
        World world = middle.getWorld();
        int top = (int) Math.floor(floorY) - 1;
        int r = (int) Math.ceil(radius);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<BlockData> flown = new ArrayList<>();
        List<Location> from = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius) {
                    continue;
                }
                // the edge is ragged: the farther out, the likelier a block stays whole
                if (d > radius * 0.55 && rng.nextDouble() < (d / radius) * 0.7) {
                    continue;
                }
                Block block = world.getBlockAt(middle.getBlockX() + dx, top, middle.getBlockZ() + dz);
                if (block.getType().isAir() || KEEP.contains(block.getType()) || !block.getType().isSolid()) {
                    continue;
                }
                if (flown.size() < debris) {
                    flown.add(block.getBlockData());
                    from.add(block.getLocation().add(0, 0.6, 0));
                }
                block.setType(palette[rng.nextInt(palette.length)], false);
                // whatever stood on the floor there (a lamp, a rug) is knocked away too
                Block above = block.getRelative(0, 1, 0);
                if (!above.getType().isAir() && !KEEP.contains(above.getType()) && !above.getType().isSolid()) {
                    above.setType(Material.AIR, false);
                }
            }
        }
        fly(plugin, middle, flown, from, floorY, 1.0, 0.45);
    }

    /**
     * A bite out of whatever stands ahead: up to {@code depth} blocks deep along {@code way} from {@code at}, {@code width}
     * wide and {@code height} high from the floor up. Returns how many blocks went.
     */
    static int bite(Plugin plugin, DeepArena arena, Location at, Vector way, double floorY, int width, int height,
                    int depth, int debris) {
        if (arena == null || !arena.real() || at == null || at.getWorld() == null) {
            return 0;
        }
        World world = at.getWorld();
        Vector ahead = way.clone().setY(0);
        if (ahead.lengthSquared() < 1.0E-4) {
            return 0;
        }
        ahead.normalize();
        Vector side = new Vector(-ahead.getZ(), 0, ahead.getX());
        int base = (int) Math.floor(floorY);
        List<BlockData> flown = new ArrayList<>();
        List<Location> from = new ArrayList<>();
        int gone = 0;
        java.util.Set<Block> seen = new java.util.HashSet<>();
        for (int step = 0; step <= depth * 2; step++) {
            Vector reach = ahead.clone().multiply(0.5 + step * 0.5);
            for (int w = -width / 2; w <= width / 2; w++) {
                Vector off = reach.clone().add(side.clone().multiply(w));
                for (int y = 0; y < height; y++) {
                    Block block = world.getBlockAt((int) Math.floor(at.getX() + off.getX()), base + y,
                            (int) Math.floor(at.getZ() + off.getZ()));
                    if (!seen.add(block) || block.getType().isAir() || KEEP.contains(block.getType())) {
                        continue;
                    }
                    if (flown.size() < debris) {
                        flown.add(block.getBlockData());
                        from.add(block.getLocation().add(0.5, 0.5, 0.5));
                    }
                    block.setType(Material.AIR, false);
                    gone++;
                }
            }
        }
        fly(plugin, at, flown, from, floorY, 1.3, 0.35);
        return gone;
    }

    /** The pieces: up and away from {@code middle}, down onto the floor, and most of them gone after a while. */
    private static void fly(Plugin plugin, Location middle, List<BlockData> blocks, List<Location> starts, double floorY,
                            double push, double stay) {
        if (blocks.isEmpty()) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<BlockDisplay> pieces = new ArrayList<>();
        List<Location> lands = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            Location start = starts.get(i);
            BlockData data = blocks.get(i);
            float size = (float) (0.35 + rng.nextDouble() * 0.45);
            BlockDisplay piece = start.getWorld().spawn(start, BlockDisplay.class, d -> {
                d.setPersistent(false);
                d.setBlock(data);
                d.setTeleportDuration(9);
                d.setTransformation(new Transformation(new Vector3f(-size / 2, 0, -size / 2),
                        new Quaternionf().rotateXYZ((float) rng.nextDouble(6.28), (float) rng.nextDouble(6.28), 0f),
                        new Vector3f(size, size, size), new Quaternionf()));
            });
            pieces.add(piece);
            Vector out = start.toVector().subtract(middle.toVector()).setY(0);
            if (out.lengthSquared() < 1.0E-4) {
                double a = rng.nextDouble(Math.PI * 2);
                out = new Vector(Math.cos(a), 0, Math.sin(a));
            }
            out.normalize().multiply(push * (1.2 + rng.nextDouble() * 2.6));
            lands.add(new Location(start.getWorld(), start.getX() + out.getX(), floorY, start.getZ() + out.getZ()));
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (int i = 0; i < pieces.size(); i++) {
                BlockDisplay piece = pieces.get(i);
                if (piece.isValid()) {
                    Location land = lands.get(i);
                    Location high = piece.getLocation().clone().add(land.clone().subtract(piece.getLocation()).toVector()
                            .multiply(0.5)).add(0, 1.6 + rng.nextDouble() * 1.4, 0);
                    piece.teleport(high);
                }
            }
        }, 1L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (int i = 0; i < pieces.size(); i++) {
                BlockDisplay piece = pieces.get(i);
                if (piece.isValid()) {
                    piece.teleport(lands.get(i));
                }
            }
        }, 10L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (BlockDisplay piece : pieces) {
                // a share of the rubble stays lying where it fell, until the run's world goes
                if (piece.isValid() && rng.nextDouble() >= stay) {
                    piece.remove();
                }
            }
        }, 70L + rng.nextInt(40));
    }
}
