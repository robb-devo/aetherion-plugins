package de.aetherion.items.blueprint;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.ItemKeys;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

/**
 * Brann's anvil. The anvil is the world block; the drop hammer over it is display entities: an iron ram with a dark
 * cap on a chain that hangs from a spruce purlin under the forge house's ridge (Mining's {@code FORGE_HOUSE} prop).
 * The chain stretches and shortens with the ram, so the hammer falls onto the anvil and is pulled back up.
 * <p>
 * 2026-12-04 (Robb: "diese ursprünglichen blöcke mit dem amboss ... ersetze das, durch custom prop schmiede / amboss"):
 * the old stone-brick frame round the anvil (two pillars, a beam, a wall cap and a plinth of stairs and slabs, with a
 * whole anvil hanging in it as the hammer) is taken out once, block for block as surveyed on mmo-r, and only where
 * that exact frame still stands. What was taken out is written to blueprint-forge-frame-removed.yml.
 */
public final class BlueprintForgeStation {

    private static final String FILE = "blueprint-forge.yml";
    private static final double SEARCH_RADIUS = 10.0;
    private static final double DEFAULT_NPC_X = 53.5;
    private static final double DEFAULT_NPC_Y = 90.0;
    private static final double DEFAULT_NPC_Z = 500.5;
    /** The ram's bottom at rest, and on the strike, above the anvil block's feet. */
    private static final double REST_UP = 2.3;
    private static final double SLAM_UP = 1.2;
    private static final float RAM_W = 0.56f;
    private static final float RAM_H = 0.5f;
    private static final float CAP_W = 0.36f;
    private static final float CAP_H = 0.12f;
    /** The purlin's underside, where the chain hangs, when no block hangs lower over the anvil. */
    private static final double PURLIN_UP = 4.2;
    /** Half the purlin's length: it rests on the forge house's two gable collars (posts 3.35 out). */
    private static final float PURLIN_HALF = 3.35f;

    private final AetherionItems plugin;
    private String worldName = "world";
    private int anvilX;
    private int anvilY;
    private int anvilZ;
    private double hammerTopY;
    private boolean resolved;

    public BlueprintForgeStation(AetherionItems plugin) {
        this.plugin = plugin;
        load();
        Bukkit.getScheduler().runTaskLater(plugin, this::ensureResolved, 40L);
    }

    public boolean isResolved() {
        return resolved;
    }

    public Location anvilCenter() {
        World world = Bukkit.getWorld(worldName);
        if (world == null || !resolved) {
            return null;
        }
        return new Location(world, anvilX + 0.5, anvilY + 1.05, anvilZ + 0.5);
    }

    public Location hammerRest() {
        World world = Bukkit.getWorld(worldName);
        if (world == null || !resolved) {
            return null;
        }
        return new Location(world, anvilX + 0.5, hammerTopY, anvilZ + 0.5);
    }

    public Location hammerSlam() {
        World world = Bukkit.getWorld(worldName);
        if (world == null || !resolved) {
            return null;
        }
        // Just above the real anvil top.
        return new Location(world, anvilX + 0.5, anvilY + SLAM_UP, anvilZ + 0.5);
    }

    public World world() {
        return Bukkit.getWorld(worldName);
    }

    public void ensureResolved() {
        Location hint = forgehandHint();
        Block anvil = resolved && stillValid()
                ? world().getBlockAt(anvilX, anvilY, anvilZ)
                : findAnvilNear(hint);
        if (anvil == null || !isAnvil(anvil.getType())) {
            anvil = findAnvilNear(hint);
        }
        if (anvil == null) {
            plugin.getLogger().warning("Blueprint forge: no anvil near Forgehand — place one in the frame.");
            resolved = false;
            return;
        }
        worldName = anvil.getWorld().getName();
        anvilX = anvil.getX();
        anvilY = anvil.getY();
        anvilZ = anvil.getZ();
        hammerTopY = anvilY + REST_UP;
        resolved = true;
        save();
        clearOldFrame(anvil);
        ensureProps();
        writeFrameSurvey(anvil);
        plugin.getLogger().info("Blueprint forge station @ "
                + anvilX + "," + anvilY + "," + anvilZ + " hammerY=" + String.format(Locale.ROOT, "%.2f", hammerTopY));
    }

    /**
     * Read only: every block round the anvil, layer by layer, into blueprint-forge-frame.txt (2026-12-04: the old stone
     * frame round Brann's anvil is to become a prop like the forge house; this is what stands there now). Nothing in
     * the world changes.
     */
    private void writeFrameSurvey(Block anvil) {
        try {
            World world = anvil.getWorld();
            StringBuilder out = new StringBuilder();
            out.append("anvil ").append(anvil.getX()).append(' ').append(anvil.getY()).append(' ').append(anvil.getZ())
                    .append(" in ").append(world.getName()).append(", box +-4 x/z, y -1..+7; rows = z (north first), columns = x (west first)\n");
            java.util.Map<String, Character> legend = new java.util.LinkedHashMap<>();
            String codes = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
            for (int y = anvil.getY() + 7; y >= anvil.getY() - 1; y--) {
                out.append("y ").append(y).append('\n');
                for (int z = anvil.getZ() - 4; z <= anvil.getZ() + 4; z++) {
                    StringBuilder row = new StringBuilder("  ");
                    for (int x = anvil.getX() - 4; x <= anvil.getX() + 4; x++) {
                        Block block = world.getBlockAt(x, y, z);
                        if (block.getType().isAir()) {
                            row.append('.');
                            continue;
                        }
                        String key = block.getBlockData().getAsString();
                        Character code = legend.get(key);
                        if (code == null) {
                            code = legend.size() < codes.length() ? codes.charAt(legend.size()) : '?';
                            legend.put(key, code);
                        }
                        row.append(x == anvil.getX() && y == anvil.getY() && z == anvil.getZ() ? '@' : code);
                    }
                    out.append(row).append('\n');
                }
            }
            out.append("legend (@ = the anvil)\n");
            legend.forEach((key, code) -> out.append("  ").append(code).append(" = ").append(key).append('\n'));
            java.nio.file.Files.writeString(new File(plugin.getDataFolder(), "blueprint-forge-frame.txt").toPath(), out.toString());
        } catch (Exception ex) {
            plugin.getLogger().warning("Blueprint forge frame survey not written: " + ex.getMessage());
        }
    }

    public void ensureProps() {
        if (!resolved) {
            return;
        }
        World world = world();
        if (world == null) {
            return;
        }
        clearProps(world);
        spawnHammer(world);
    }

    public void clearProps(World world) {
        if (world == null) {
            return;
        }
        for (Entity entity : world.getEntitiesByClass(BlockDisplay.class)) {
            if (entity.getPersistentDataContainer().has(ItemKeys.blueprintForgeProp(), PersistentDataType.BYTE)) {
                entity.remove();
            }
        }
    }

    private boolean stillValid() {
        World world = world();
        if (world == null) {
            return false;
        }
        return isAnvil(world.getBlockAt(anvilX, anvilY, anvilZ).getType());
    }

    private Location forgehandHint() {
        Location fromNpc = readNpcLocation();
        if (fromNpc != null) {
            return fromNpc;
        }
        // one forge since 2026-12-04: the Forgehand's row is gone, Quests keeps his spot in forge-site.yml
        Location handed = readSpot("AetherionQuests/forge-site.yml", "site.");
        if (handed != null) {
            return handed;
        }
        World world = Bukkit.getWorld("world");
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().get(0);
        }
        if (world == null) {
            return null;
        }
        return new Location(world, DEFAULT_NPC_X, DEFAULT_NPC_Y, DEFAULT_NPC_Z);
    }

    private Location readNpcLocation() {
        return readSpot("AetherionQuests/npcs.yml", "npcs.eldervale_upgrade.");
    }

    private static Location readSpot(String relative, String base) {
        try {
            File file = new File(Bukkit.getPluginsFolder(), relative);
            if (!file.exists()) {
                return null;
            }
            YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
            if (!config.contains(base + "x")) {
                return null;
            }
            String world = config.getString(base + "world", "world");
            World w = Bukkit.getWorld(world);
            if (w == null) {
                return null;
            }
            return new Location(
                    w,
                    config.getDouble(base + "x", DEFAULT_NPC_X),
                    config.getDouble(base + "y", DEFAULT_NPC_Y),
                    config.getDouble(base + "z", DEFAULT_NPC_Z)
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Block findAnvilNear(Location hint) {
        if (hint == null || hint.getWorld() == null) {
            return null;
        }
        World world = hint.getWorld();
        int cx = hint.getBlockX();
        int cy = hint.getBlockY();
        int cz = hint.getBlockZ();
        int r = (int) Math.ceil(SEARCH_RADIUS);
        Block best = null;
        double bestDist = Double.MAX_VALUE;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int y = cy - 3; y <= cy + 6; y++) {
                for (int z = cz - r; z <= cz + r; z++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (!isAnvil(block.getType())) {
                        continue;
                    }
                    double dx = (x + 0.5) - hint.getX();
                    double dy = (y + 0.5) - hint.getY();
                    double dz = (z + 0.5) - hint.getZ();
                    double dist = dx * dx + dy * dy + dz * dz;
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = block;
                    }
                }
            }
        }
        return best;
    }

    /** The frame's blocks, as offsets from the anvil (x, y, z) with what must stand there. */
    private static final int[][] FRAME_CORE = {
            {0, 0, -1}, {0, 1, -1}, {0, 2, -1}, {0, 3, -1}, {0, 4, -1},
            {0, 0, 1}, {0, 1, 1}, {0, 2, 1}, {0, 3, 1}, {0, 4, 1},
            {0, 4, 0}};
    private static final int[][] FRAME_TRIM = {
            {0, 5, -1}, {0, 5, 0}, {0, 5, 1},
            {0, 0, -2}, {0, 0, 2}, {-1, 0, -1}, {1, 0, -1}, {-1, 0, 1}, {1, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    /**
     * Takes the old stone-brick frame out, once: only where all eleven stone bricks of its pillars and beam still stand
     * round the anvil (so nothing else is ever touched), and only with Mining's forge house there to take its place.
     * The trim (wall cap, stairs, slabs) goes only where it is still stone-brick trim.
     */
    private void clearOldFrame(Block anvil) {
        if (!Bukkit.getPluginManager().isPluginEnabled("AetherionMining")) {
            return;
        }
        World world = anvil.getWorld();
        for (int[] at : FRAME_CORE) {
            if (world.getBlockAt(anvil.getX() + at[0], anvil.getY() + at[1], anvil.getZ() + at[2]).getType() != Material.STONE_BRICKS) {
                return;
            }
        }
        YamlConfiguration removed = new YamlConfiguration();
        java.util.List<String> lines = new java.util.ArrayList<>();
        for (int[][] set : new int[][][] {FRAME_CORE, FRAME_TRIM}) {
            for (int[] at : set) {
                Block block = world.getBlockAt(anvil.getX() + at[0], anvil.getY() + at[1], anvil.getZ() + at[2]);
                Material type = block.getType();
                boolean frame = set == FRAME_CORE || type == Material.STONE_BRICK_STAIRS || type == Material.STONE_BRICK_SLAB
                        || type == Material.STONE_BRICK_WALL;
                if (!frame) {
                    continue;
                }
                lines.add(block.getX() + " " + block.getY() + " " + block.getZ() + " " + block.getBlockData().getAsString());
                block.setType(Material.AIR, false);
            }
        }
        removed.set("world", world.getName());
        removed.set("removed", lines);
        try {
            de.aetherion.core.persist.AtomicYaml.save(removed, new File(plugin.getDataFolder(), "blueprint-forge-frame-removed.yml"));
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save blueprint-forge-frame-removed.yml: " + ex.getMessage());
        }
        plugin.getLogger().info("Blueprint forge: the old stone frame round the anvil is gone (" + lines.size()
                + " blocks, listed in blueprint-forge-frame-removed.yml).");
    }

    /**
     * Where the chain hangs from: the underside of the first solid block over the anvil (an old frame's beam, two to
     * four blocks up), else the purlin under the forge house's ridge.
     */
    private double chainAnchorY(World world) {
        for (int up = 2; up <= 4; up++) {
            if (world.getBlockAt(anvilX, anvilY + up, anvilZ).getType().isSolid()) {
                return anvilY + up;
            }
        }
        return anvilY + PURLIN_UP;
    }

    private void spawnHammer(World world) {
        Location at = hammerRest();
        if (at == null) {
            return;
        }
        double anchorY = chainAnchorY(world);
        if (anchorY >= anvilY + PURLIN_UP) {
            prop(world, new Location(world, anvilX + 0.5, anchorY, anvilZ + 0.5),
                    Bukkit.createBlockData("minecraft:stripped_spruce_log[axis=z]"),
                    new Vector3f(-0.14f, 0f, -PURLIN_HALF), new Vector3f(0.28f, 0.28f, 2 * PURLIN_HALF), 15);
            // a pulley block under the purlin, where the chain runs
            prop(world, new Location(world, anvilX + 0.5, anchorY, anvilZ + 0.5), Material.SMOOTH_STONE.createBlockData(),
                    new Vector3f(-0.12f, -0.22f, -0.12f), new Vector3f(0.24f, 0.22f, 0.24f), 13);
            anchorY -= 0.22;
        }
        prop(world, at, Material.IRON_BLOCK.createBlockData(),
                new Vector3f(-RAM_W / 2, 0f, -RAM_W / 2), new Vector3f(RAM_W, RAM_H, RAM_W), 15);
        prop(world, at.clone().add(0, RAM_H, 0), Material.SMOOTH_BASALT.createBlockData(),
                new Vector3f(-CAP_W / 2, 0f, -CAP_W / 2), new Vector3f(CAP_W, CAP_H, CAP_W), 13);
        double length = anchorY - (at.getY() + RAM_H + CAP_H);
        prop(world, new Location(world, anvilX + 0.5, anchorY, anvilZ + 0.5), Material.CHAIN.createBlockData(),
                chainShift(length), chainScale(length), 12);
    }

    private static Vector3f chainShift(double length) {
        return new Vector3f(-0.125f, (float) -Math.max(0.05, length), -0.125f);
    }

    private static Vector3f chainScale(double length) {
        return new Vector3f(0.25f, (float) Math.max(0.05, length), 0.25f);
    }

    private BlockDisplay prop(World world, Location at, org.bukkit.block.data.BlockData data, Vector3f shift, Vector3f scale,
                              int light) {
        return world.spawn(at, BlockDisplay.class, display -> {
            display.setBlock(data);
            display.setGravity(false);
            display.setPersistent(true);
            display.setInvulnerable(true);
            display.setBillboard(Display.Billboard.FIXED);
            display.setBrightness(new Display.Brightness(light, light));
            display.setTransformation(new Transformation(shift, new AxisAngle4f(0f, 0f, 1f, 0f), scale,
                    new AxisAngle4f(0f, 0f, 1f, 0f)));
            display.setTeleportDuration(10);
            display.setInterpolationDuration(10);
            display.getPersistentDataContainer().set(ItemKeys.blueprintForgeProp(), PersistentDataType.BYTE, (byte) 1);
        });
    }

    /** The ram (the display the rite moves). */
    public BlockDisplay hammerEntity() {
        return findProp(Material.IRON_BLOCK, hammerRest(), 2.5, 6.0);
    }

    /** The chain: it stays at the purlin and stretches down to the ram. */
    public BlockDisplay chainEntity() {
        return findProp(Material.CHAIN, hammerRest(), 2.5, 6.0);
    }

    /** The cap on the ram, where the chain is fixed; it rides with the ram. */
    public BlockDisplay chainTopEntity() {
        return findProp(Material.SMOOTH_BASALT, hammerRest(), 2.5, 6.0);
    }

    private BlockDisplay findProp(Material material, Location near, double hx, double hy) {
        World world = world();
        if (world == null || near == null) {
            return null;
        }
        BlockDisplay best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity entity : world.getNearbyEntities(near, hx, hy, hx)) {
            if (!(entity instanceof BlockDisplay display)) {
                continue;
            }
            if (!display.getPersistentDataContainer().has(ItemKeys.blueprintForgeProp(), PersistentDataType.BYTE)) {
                continue;
            }
            if (display.getBlock().getMaterial() != material) {
                continue;
            }
            double dist = display.getLocation().distanceSquared(near);
            if (dist < bestDist) {
                bestDist = dist;
                best = display;
            }
        }
        return best;
    }

    /** Moves the ram and its cap to {@code hammerAt} (the ram's bottom) and lets the chain follow, all over 10 ticks. */
    public void moveHammer(BlockDisplay hammer, BlockDisplay chain, BlockDisplay cap, Location hammerAt) {
        if (hammer == null || !hammer.isValid() || hammerAt == null) {
            return;
        }
        hammer.setTeleportDuration(10);
        hammer.teleport(hammerAt);
        if (cap != null && cap.isValid()) {
            cap.setTeleportDuration(10);
            cap.teleport(hammerAt.clone().add(0, RAM_H, 0));
        }
        if (chain != null && chain.isValid()) {
            double length = chain.getLocation().getY() - (hammerAt.getY() + RAM_H + CAP_H);
            chain.setInterpolationDelay(0);
            chain.setInterpolationDuration(10);
            chain.setTransformation(new Transformation(chainShift(length), new AxisAngle4f(0f, 0f, 1f, 0f), chainScale(length),
                    new AxisAngle4f(0f, 0f, 1f, 0f)));
        }
    }

    public void moveHammer(BlockDisplay hammer, BlockDisplay chain, Location hammerAt) {
        moveHammer(hammer, chain, null, hammerAt);
    }

    private void load() {
        File file = new File(plugin.getDataFolder(), FILE);
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        if (!config.contains("station.x")) {
            return;
        }
        worldName = config.getString("station.world", "world");
        anvilX = config.getInt("station.x");
        anvilY = config.getInt("station.y");
        anvilZ = config.getInt("station.z");
        hammerTopY = anvilY + REST_UP;
        resolved = true;
    }

    private void save() {
        File file = new File(plugin.getDataFolder(), FILE);
        YamlConfiguration config = new YamlConfiguration();
        config.set("station.world", worldName);
        config.set("station.x", anvilX);
        config.set("station.y", anvilY);
        config.set("station.z", anvilZ);
        config.set("station.hammer-top-y", hammerTopY);
        try {
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save blueprint-forge.yml: " + ex.getMessage());
        }
    }

    private static boolean isAnvil(Material type) {
        return type == Material.ANVIL || type == Material.CHIPPED_ANVIL || type == Material.DAMAGED_ANVIL;
    }
}
