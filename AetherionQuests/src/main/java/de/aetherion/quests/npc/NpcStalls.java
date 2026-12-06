package de.aetherion.quests.npc;

import de.aetherion.quests.AetherionQuests;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A market stall of our own for a trader (Robb 2026-12-06: the gear trader "mit eigenem stand, gern prop ... evt
 * können wir 3-4 shop props bauen, und die quasi nutzen und verteilen"). The stalls are the five of the isle props
 * (AetherionItems/tools/gen_isle_props.py, armadillo scute: produce, fish, bakery, cloth, gear), three by three
 * blocks, the same that stand on Morningbell's market.
 *
 * <p>Who gets which is {@code npc-stalls} in config.yml: {@code <npc id>: <kind>}. The trader stands in front of
 * the counter, as on Morningbell (under the awning a name badge would cut into it): the stall stands behind them,
 * its front the way they look, turned to the nearest quarter. Move the trader and the stall moves along. The stall
 * is an item display that is never saved. So that nobody walks through it, barriers stand in its nine cells and a
 * light under its lantern; {@code npc-props.yml} remembers every block that was put, and they are taken away again
 * when the stall moves or is switched off. Where the nine cells are not free on level ground there is no stall
 * (one line in the log), and nothing is changed.
 */
public final class NpcStalls {

    private static final String TAG = "ae_npc_stall";
    private static final String FILE = "npc-props.yml";
    private static final Map<String, Integer> KINDS = Map.of("produce", 8322, "fish", 8323, "bakery", 8324,
            "cloth", 8325, "gear", 8326);

    private final AetherionQuests plugin;
    private BukkitTask task;
    private final Map<String, ItemDisplay> shown = new HashMap<>();
    /** For which saved place (as text) a trader's stall was worked out, and where it stands (null: no room). */
    private final Map<String, String> workedFor = new HashMap<>();
    private final Map<String, Location> spots = new HashMap<>();

    public NpcStalls(AetherionQuests plugin) {
        this.plugin = plugin;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::ensure, 120L, 100L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (ItemDisplay display : shown.values()) {
            display.remove();
        }
        shown.clear();
    }

    /** The traders with a stall: the config's list, or the gear trader alone when the config says nothing. */
    private Map<String, String> wanted() {
        Map<String, String> out = new LinkedHashMap<>();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("npc-stalls");
        if (section == null) {
            out.put("gear_trader", "gear");
            return out;
        }
        for (String id : section.getKeys(false)) {
            String kind = String.valueOf(section.get(id)).toLowerCase(Locale.ROOT);
            if (KINDS.containsKey(kind)) {
                out.put(id, kind);
            }
        }
        return out;
    }

    private void ensure() {
        if (plugin.getNpcDataStorage() == null) {
            return;
        }
        Map<String, String> wanted = wanted();
        // a stall whose trader is off the list goes, with its blocks
        for (String id : new ArrayList<>(workedFor.keySet())) {
            if (!wanted.containsKey(id)) {
                take(id);
            }
        }
        for (String id : savedIds()) {
            if (!wanted.containsKey(id) && !workedFor.containsKey(id)) {
                blocks(id, null, List.of());
            }
        }
        for (Map.Entry<String, String> entry : wanted.entrySet()) {
            String id = entry.getKey();
            Location home = plugin.getNpcDataStorage().getSavedLocation(id);
            if (home == null || home.getWorld() == null) {
                continue;
            }
            World world = home.getWorld();
            if (!world.isChunkLoaded(home.getBlockX() >> 4, home.getBlockZ() >> 4)) {
                continue;
            }
            int quarter = Math.floorMod(Math.round(home.getYaw() / 90f), 4);
            String key = world.getName() + "," + home.getBlockX() + "," + home.getBlockY() + "," + home.getBlockZ() + ","
                    + quarter + "," + entry.getValue();
            if (!key.equals(workedFor.get(id))) {
                workedFor.put(id, key);
                ItemDisplay old = shown.remove(id);
                if (old != null) {
                    old.remove();
                }
                // looking along the yaw: 0 south (+z), 1 west (-x), 2 north (-z), 3 east (+x)
                int fx = quarter == 1 ? -1 : quarter == 3 ? 1 : 0;
                int fz = quarter == 0 ? 1 : quarter == 2 ? -1 : 0;
                int cx = home.getBlockX() - 2 * fx;
                int cz = home.getBlockZ() - 2 * fz;
                int y = home.getBlockY();
                List<Block> cells = cells(world, cx, y, cz);
                if (cells == null) {
                    spots.remove(id);
                    blocks(id, null, List.of());
                    plugin.getLogger().info("[Proof] stall of " + id + ": no room behind them at " + key
                            + " (three by three, level, three high). No stall.");
                    continue;
                }
                Location spot = new Location(world, cx + 0.5, y, cz + 0.5, quarter * 90f, 0f);
                spots.put(id, spot);
                blocks(id, world, cells);
                plugin.getLogger().info("[Proof] stall of " + id + " (" + entry.getValue() + ") stands at " + cx + " " + y
                        + " " + cz + ", front " + new String[] {"south", "west", "north", "east"}[quarter] + ".");
            }
            Location spot = spots.get(id);
            ItemDisplay now = shown.get(id);
            if (spot == null || (now != null && now.isValid())
                    || !world.isChunkLoaded(spot.getBlockX() >> 4, spot.getBlockZ() >> 4)) {
                continue;
            }
            for (org.bukkit.entity.Entity leftover : world.getNearbyEntities(spot, 1.0, 2.0, 1.0)) {
                if (leftover.getScoreboardTags().contains(TAG)) {
                    leftover.remove();
                }
            }
            ItemStack item = new ItemStack(Material.ARMADILLO_SCUTE);
            int cmd = KINDS.get(entry.getValue());
            item.editMeta(meta -> meta.setCustomModelData(cmd));
            float yaw = spot.getYaw();
            shown.put(id, world.spawn(spot, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setItemStack(item);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setViewRange(1.5f);
                d.setShadowRadius(0f);
                d.setBillboard(Display.Billboard.FIXED);
                // as the world props (Core WorldDecor): the front (+z) looks along the yaw; the model's ground is a
                // block under its middle, so it is lifted by a block and a half
                d.setTransformation(new Transformation(new Vector3f(0f, 1.5f, 0f),
                        new Quaternionf().rotateY((float) Math.toRadians(-yaw)), new Vector3f(1f, 1f, 1f),
                        new Quaternionf().rotateY((float) Math.PI)));
            }));
        }
    }

    /** The stall's nine cells when all of them are free, three high, on solid ground: else null. */
    private static List<Block> cells(World world, int cx, int y, int cz) {
        List<Block> out = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block foot = world.getBlockAt(cx + dx, y, cz + dz);
                if (!foot.getChunk().isLoaded() || !foot.getRelative(0, -1, 0).getType().isSolid()) {
                    return null;
                }
                for (int up = 0; up < 3; up++) {
                    Block cell = foot.getRelative(0, up, 0);
                    Material type = cell.getType();
                    if (!(type.isAir() || type == Material.BARRIER || type == Material.LIGHT)) {
                        return null;
                    }
                }
                out.add(foot);
            }
        }
        return out;
    }

    private void take(String id) {
        workedFor.remove(id);
        spots.remove(id);
        ItemDisplay old = shown.remove(id);
        if (old != null) {
            old.remove();
        }
        blocks(id, null, List.of());
    }

    private Set<String> savedIds() {
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), FILE));
        ConfigurationSection section = yml.getConfigurationSection("stalls");
        return section == null ? Set.of() : section.getKeys(false);
    }

    /**
     * The blocks of a trader's stall: barriers in {@code cells}, a light two over the middle one. What an earlier
     * spot put and this one does not use is taken away (only if it still is what was put).
     */
    private void blocks(String id, World world, List<Block> cells) {
        File file = new File(plugin.getDataFolder(), FILE);
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        List<String> saved = yml.getStringList("stalls." + id + ".blocks");
        List<String> wantedNow = new ArrayList<>();
        Map<String, Material> put = new LinkedHashMap<>();
        if (world != null) {
            for (Block cell : cells) {
                put.put(world.getName() + "," + cell.getX() + "," + cell.getY() + "," + cell.getZ(), Material.BARRIER);
            }
            if (cells.size() == 9) {
                Block middle = cells.get(4).getRelative(0, 2, 0);
                put.put(world.getName() + "," + middle.getX() + "," + middle.getY() + "," + middle.getZ(), Material.LIGHT);
            }
        }
        Set<String> keep = new HashSet<>(put.keySet());
        for (String line : saved) {
            if (keep.contains(line)) {
                continue;
            }
            String[] p = line.split(",");
            World old = p.length == 4 ? Bukkit.getWorld(p[0]) : null;
            if (old == null) {
                continue;
            }
            try {
                Block block = old.getBlockAt(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
                if (block.getType() == Material.BARRIER || block.getType() == Material.LIGHT) {
                    block.setType(Material.AIR, false);
                }
            } catch (NumberFormatException ignored) {
                // a broken line: nothing to take away
            }
        }
        for (Map.Entry<String, Material> entry : put.entrySet()) {
            String[] p = entry.getKey().split(",");
            Block block = world.getBlockAt(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
            if (block.getType().isAir()) {
                if (entry.getValue() == Material.LIGHT) {
                    block.setBlockData(Bukkit.createBlockData("minecraft:light[level=13]"), false);
                } else {
                    block.setType(Material.BARRIER, false);
                }
                wantedNow.add(entry.getKey());
            } else if (block.getType() == entry.getValue() && saved.contains(entry.getKey())) {
                wantedNow.add(entry.getKey());
            }
        }
        if (!wantedNow.equals(saved)) {
            yml.set("stalls." + id + ".blocks", wantedNow.isEmpty() ? null : wantedNow);
            try {
                yml.save(file);
            } catch (IOException ex) {
                plugin.getLogger().warning("Stall of " + id + ": " + FILE + " not saved: " + ex.getMessage());
            }
        }
    }
}
