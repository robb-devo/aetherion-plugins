package de.aetherion.mining;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Every ore sealed as bedrock waits on a scheduled restore. A stop or crash drops those tasks, so the
 * ledger keeps the pending seals: a clean stop puts the rock back at once, a crash puts it back on the
 * next start ({@code pending-seals.txt}). {@link #sweepStuck} repairs the rock that got stuck before
 * this ledger existed (list in the jar, Mining Eldervale only).
 */
public final class SealLedger {

    private record Seal(String world, int x, int y, int z, String data) {
    }

    private static final Map<String, Seal> PENDING = new LinkedHashMap<>();
    private static boolean dirty;
    private static int saverTask = -1;

    private SealLedger() {
    }

    private static String key(Block block) {
        return block.getWorld().getName() + ' ' + block.getX() + ' ' + block.getY() + ' ' + block.getZ();
    }

    static void note(Block block, BlockData original) {
        if (block == null || original == null || block.getWorld() == null) {
            return;
        }
        PENDING.put(key(block), new Seal(block.getWorld().getName(), block.getX(), block.getY(), block.getZ(),
                original.getAsString()));
        dirty = true;
    }

    static void done(Block block) {
        if (block != null && block.getWorld() != null && PENDING.remove(key(block)) != null) {
            dirty = true;
        }
    }

    private static Path file(AetherionMining plugin) {
        return plugin.getDataFolder().toPath().resolve("pending-seals.txt");
    }

    /** Start: put back what a crash left sealed, then keep the file current every 10 s. */
    public static void start(AetherionMining plugin) {
        Path path = file(plugin);
        int back = 0;
        if (Files.isRegularFile(path)) {
            try {
                for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                    String[] part = line.trim().split(" ", 5);
                    if (part.length < 5 || line.startsWith("#")) {
                        continue;
                    }
                    World world = Bukkit.getWorld(part[0]);
                    if (world == null) {
                        continue;
                    }
                    try {
                        Block block = world.getBlockAt(Integer.parseInt(part[1]), Integer.parseInt(part[2]),
                                Integer.parseInt(part[3]));
                        if (block.getType() == Material.BEDROCK) {
                            block.setBlockData(Bukkit.createBlockData(part[4]), false);
                            back++;
                        }
                    } catch (IllegalArgumentException ignored) {
                        // a bad line never blocks the rest
                    }
                }
                Files.deleteIfExists(path);
            } catch (IOException error) {
                plugin.getLogger().warning("pending-seals.txt unreadable: " + error.getMessage());
            }
        }
        if (back > 0) {
            plugin.getLogger().info("Put back " + back + " ore block(s) a stop had left as bedrock.");
        }
        if (saverTask != -1) {
            Bukkit.getScheduler().cancelTask(saverTask);
        }
        saverTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> save(plugin), 200L, 200L).getTaskId();
    }

    /** Clean stop: every pending seal turns back into its rock now. */
    public static void stop(AetherionMining plugin) {
        int back = 0;
        for (Seal seal : new ArrayList<>(PENDING.values())) {
            World world = Bukkit.getWorld(seal.world());
            if (world == null) {
                continue;
            }
            Block block = world.getBlockAt(seal.x(), seal.y(), seal.z());
            if (block.getType() == Material.BEDROCK) {
                try {
                    block.setBlockData(Bukkit.createBlockData(seal.data()), false);
                    back++;
                } catch (IllegalArgumentException ignored) {
                    // unknown data: leave it to the next start's sweep
                }
            }
        }
        PENDING.clear();
        dirty = true;
        save(plugin);
        if (saverTask != -1) {
            Bukkit.getScheduler().cancelTask(saverTask);
            saverTask = -1;
        }
        if (back > 0) {
            plugin.getLogger().info("Put back " + back + " sealed ore block(s) before stopping.");
        }
    }

    private static void save(AetherionMining plugin) {
        if (!dirty) {
            return;
        }
        dirty = false;
        Path path = file(plugin);
        try {
            if (PENDING.isEmpty()) {
                Files.deleteIfExists(path);
                return;
            }
            StringBuilder out = new StringBuilder("# world x y z blockdata: ore sealed as bedrock, restored on start\n");
            for (Seal seal : PENDING.values()) {
                out.append(seal.world()).append(' ').append(seal.x()).append(' ').append(seal.y()).append(' ')
                        .append(seal.z()).append(' ').append(seal.data()).append('\n');
            }
            Files.createDirectories(path.getParent());
            Path temp = path.resolveSibling("pending-seals.tmp");
            Files.writeString(temp, out, StandardCharsets.UTF_8);
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException error) {
            dirty = true;
            plugin.getLogger().warning("pending-seals.txt not written: " + error.getMessage());
        }
    }

    /**
     * One-off repair for rock that was stuck before the ledger: each listed block that is still bedrock
     * becomes its rock again. Harmless to repeat (nothing else leaves bedrock at those spots on start).
     */
    public static void sweepStuck(AetherionMining plugin, String worldName) {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        try (InputStream in = plugin.getResource("stuck-bedrock.txt")) {
            if (in == null) {
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    lines.add(line);
                }
            }
        } catch (IOException error) {
            return;
        }
        List<Block> stuck = new ArrayList<>();
        List<Material> rocks = new ArrayList<>();
        for (String line : lines) {
            String[] part = line.trim().split("\\s+");
            if (part.length < 4 || line.startsWith("#")) {
                continue;
            }
            try {
                Block block = world.getBlockAt(Integer.parseInt(part[0]), Integer.parseInt(part[1]),
                        Integer.parseInt(part[2]));
                Material rock = Material.matchMaterial(part[3]);
                if (rock != null && block.getType() == Material.BEDROCK) {
                    stuck.add(block);
                    rocks.add(rock);
                }
            } catch (IllegalArgumentException ignored) {
                // skip a bad line
            }
        }
        // Fingerprint: bedrock at a good few of exactly these spots only happens on Mining Eldervale itself
        // (any other server's "world" leaves untouched).
        if (stuck.size() < Math.min(10, lines.size())) {
            return;
        }
        int fixed = 0;
        for (int i = 0; i < stuck.size(); i++) {
            stuck.get(i).setType(rocks.get(i), false);
            fixed++;
        }
        if (fixed > 0) {
            Logger log = plugin.getLogger();
            log.info("Repaired " + fixed + " stuck bedrock block(s) on Mining Eldervale.");
        }
    }
}
