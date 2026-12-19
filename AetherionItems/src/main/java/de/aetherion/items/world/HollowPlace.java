package de.aetherion.items.world;

import org.bukkit.Location;
import org.bukkit.World;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Hollow as a place of its own (2026-12-18, Robb in the tunnel under Skyreach: "Highlands discovered" came up;
 * he wants crazy cryptic glyphs there instead). The tunnel and its white room are named {@link #NAME}: a name that
 * starts with the game's obfuscation code, so every text that shows it (TAB, the player card) shows flickering
 * glyphs, and the HUD's own lettering draws new random letters every frame ({@code HudPen.bigLabel}). Nobody ever
 * reads the name itself.
 * <p>
 * Where it is: {@code hollow.cols} (written by {@code AetherionHub/tools/mainisle/hollow_cols.py} from the built
 * island): for each block column the Hollow's lowest and highest open cell. Only in a world whose folder holds the
 * main island's {@code island.json}, so the same coordinates on another server name nothing.
 */
public final class HollowPlace {

    /** The game's obfuscation code first: shown, it is never readable. */
    public static final String NAME = "§kThe Hollow";

    private static final String RESOURCE = "hollow.cols";
    /** Column (x, z) to {lowest, highest} cell. */
    private static final Map<Long, int[]> COLUMNS = load();
    /** World name to whether it is the main island's. */
    private static final Map<String, Boolean> ISLAND = new ConcurrentHashMap<>();

    private HollowPlace() {
    }

    /** True when the name is a cipher: shown as flickering glyphs, never as letters. */
    public static boolean cipher(String name) {
        return name != null && name.startsWith("§k");
    }

    /** True inside the Hollow (feet in one of its cells, or a block above or below one). */
    public static boolean contains(Location at) {
        if (at == null || at.getWorld() == null || COLUMNS.isEmpty() || !island(at.getWorld())) {
            return false;
        }
        return inside(at.getBlockX(), at.getBlockY(), at.getBlockZ());
    }

    static boolean inside(int x, int y, int z) {
        int[] span = COLUMNS.get(key(x, z));
        return span != null && y >= span[0] - 1 && y <= span[1] + 1;
    }

    static int columns() {
        return COLUMNS.size();
    }

    /** The world that holds the main island (its island file), or null on a server without it. */
    public static World islandWorld() {
        for (World world : org.bukkit.Bukkit.getWorlds()) {
            if (island(world)) {
                return world;
            }
        }
        return null;
    }

    private static boolean island(World world) {
        return ISLAND.computeIfAbsent(world.getName(),
                name -> new File(world.getWorldFolder(), IslandFile.FILE).isFile());
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static Map<Long, int[]> load() {
        Map<Long, int[]> out = new HashMap<>();
        try (InputStream in = HollowPlace.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                return out;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\\s+");
                if (p.length != 4) {
                    continue;
                }
                try {
                    out.put(key(Integer.parseInt(p[0]), Integer.parseInt(p[1])),
                            new int[] {Integer.parseInt(p[2]), Integer.parseInt(p[3])});
                } catch (NumberFormatException ignored) {
                    // a broken line names nothing
                }
            }
        } catch (IOException ignored) {
            // no file: no Hollow
        }
        return out;
    }
}
