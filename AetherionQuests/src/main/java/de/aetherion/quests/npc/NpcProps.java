package de.aetherion.quests.npc;

import de.aetherion.quests.AetherionQuests;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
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

/**
 * A prop of their own for NPCs that work at something. First: the Surveyor's table (Robb, second full run: "bau ihm
 * evt ne eigene kleine prop als art table"): a trestle table with his drawing board, a brass level, rolled plans and
 * marking stakes (AetherionItems/tools/gen_quest_items.py, iron nugget CMD {@link #CMD_SURVEYOR_TABLE}).
 *
 * <p>It stands where he is placed in npcs.yml, in front of him and across his line of sight, so a visitor talks to
 * him over it; where that spot is not free it stands at his right or his left, and where none is free there is no
 * table (one line in the log). Move him and it moves along. The table is an item display that is not saved; so that
 * nobody walks through it, one barrier block stands in its middle, and {@code npc-props.yml} remembers that block so
 * it is taken away again when the table moves or is switched off ({@code npc-props.surveyor.enabled: false}).
 */
public final class NpcProps {

    public static final int CMD_SURVEYOR_TABLE = 8612;
    private static final String TAG = "ae_npc_prop";
    private static final String SURVEYOR = "surveyor";
    private static final String FILE = "npc-props.yml";

    private final AetherionQuests plugin;
    private BukkitTask task;
    private ItemDisplay table;
    /** Where the table stands (its middle on the floor, yaw = the way its visitor's side looks), or null. */
    private Location spot;
    /** The saved place the spot was worked out for, as text: it is worked out anew when he is moved. */
    private String spotFor;
    private boolean warned;

    public NpcProps(AetherionQuests plugin) {
        this.plugin = plugin;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::ensure, 100L, 100L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (table != null) {
            table.remove();
            table = null;
        }
    }

    private void ensure() {
        boolean on = plugin.getConfig().getBoolean("npc-props.surveyor.enabled", true);
        Location home = on && plugin.getNpcDataStorage() != null ? plugin.getNpcDataStorage().getSavedLocation(SURVEYOR) : null;
        if (home == null || home.getWorld() == null) {
            if (table != null) {
                table.remove();
                table = null;
            }
            if (!on) {
                barrier(null);
            }
            return;
        }
        World world = home.getWorld();
        if (!world.isChunkLoaded(home.getBlockX() >> 4, home.getBlockZ() >> 4)) {
            return;
        }
        String key = world.getName() + "," + home.getBlockX() + "," + home.getBlockY() + "," + home.getBlockZ() + ","
                + Math.round(home.getYaw());
        if (!key.equals(spotFor)) {
            spotFor = key;
            spot = place(home);
            if (table != null) {
                table.remove();
                table = null;
            }
            barrier(spot);
            if (spot == null && !warned) {
                warned = true;
                plugin.getLogger().info("Surveyor's table: no free spot in front of or beside him at " + key + ".");
            } else if (spot != null) {
                plugin.getLogger().info("[Proof] Surveyor's table stands at " + spot.getBlockX() + " " + spot.getBlockY()
                        + " " + spot.getBlockZ() + " (he stands at " + key + ").");
            }
        }
        if (spot == null || (table != null && table.isValid())) {
            return;
        }
        if (!world.isChunkLoaded(spot.getBlockX() >> 4, spot.getBlockZ() >> 4)) {
            return;
        }
        // leftovers of an earlier start in this chunk
        for (org.bukkit.entity.Entity old : world.getNearbyEntities(spot, 3.0, 3.0, 3.0)) {
            if (old.getScoreboardTags().contains(TAG)) {
                old.remove();
            }
        }
        ItemStack item = new ItemStack(Material.IRON_NUGGET);
        item.editMeta(meta -> meta.setCustomModelData(CMD_SURVEYOR_TABLE));
        Location at = new Location(world, spot.getX(), spot.getY(), spot.getZ());
        float yaw = spot.getYaw();
        table = world.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setViewRange(1.2f);
            d.setShadowRadius(0f);
            d.setBillboard(Display.Billboard.FIXED);
            // as the world props: the model's front (+z) looks along the yaw; an item display draws its item
            // turned half way round, the right rotation turns it back; its foot is half a block under its middle
            d.setTransformation(new Transformation(new Vector3f(0f, 0.5f, 0f),
                    new Quaternionf().rotateY((float) Math.toRadians(-yaw)), new Vector3f(1f, 1f, 1f),
                    new Quaternionf().rotateY((float) Math.PI)));
        });
    }

    /**
     * The table's spot for an NPC standing at {@code home}: in front, else at his right, else at his left, a little
     * nearer or further, a step up or down. First with room for the whole table, then (live 2026-12-05: "no free
     * spot" in his niche of the Shabby Mine, so there was no table at all) with room for its middle alone: a table
     * whose end touches the rock is better than none.
     */
    private static Location place(Location home) {
        double rad = Math.toRadians(home.getYaw());
        double fx = -Math.sin(rad);
        double fz = Math.cos(rad);
        // his right hand
        double rx = -Math.cos(rad);
        double rz = -Math.sin(rad);
        double[][] tries = {{1.15, 0.0}, {1.6, 0.0}, {0.9, 0.0}, {0.25, 1.45}, {0.25, -1.45}, {0.0, 1.2}, {0.0, -1.2},
                {1.0, 1.0}, {1.0, -1.0}, {2.0, 0.0}};
        for (boolean whole : new boolean[] {true, false}) {
            for (int dy : new int[] {0, -1, 1}) {
                for (double[] t : tries) {
                    double x = home.getX() + fx * t[0] + rx * t[1];
                    double z = home.getZ() + fz * t[0] + rz * t[1];
                    int y = home.getBlockY() + dy;
                    if (free(home.getWorld(), x, y, z, rx, rz, whole)) {
                        return new Location(home.getWorld(), x, y, z, home.getYaw(), 0f);
                    }
                }
            }
        }
        return null;
    }

    /**
     * Room for the table: its middle on solid ground, two high; with {@code whole} also both ends (it runs along
     * {@code (rx, rz)}) free at table height.
     */
    private static boolean free(World world, double x, int y, double z, double rx, double rz, boolean whole) {
        Block middle = world.getBlockAt((int) Math.floor(x), y, (int) Math.floor(z));
        if (!middle.getChunk().isLoaded() || !open(middle) || !open(middle.getRelative(0, 1, 0))
                || !middle.getRelative(0, -1, 0).getType().isSolid()) {
            return false;
        }
        if (!whole) {
            return true;
        }
        for (double along : new double[] {-0.7, 0.7}) {
            Block end = world.getBlockAt((int) Math.floor(x + rx * along), y, (int) Math.floor(z + rz * along));
            if (!end.getChunk().isLoaded() || !open(end)) {
                return false;
            }
        }
        return true;
    }

    private static boolean open(Block block) {
        return block.getType() == Material.BARRIER || block.isPassable() && !block.isLiquid();
    }

    /** One barrier block in the table's middle, so nobody walks through it; the old one goes when the spot changes. */
    private void barrier(Location at) {
        File file = new File(plugin.getDataFolder(), FILE);
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        String saved = yml.getString("surveyor.barrier", "");
        String wanted = at == null ? "" : at.getWorld().getName() + "," + at.getBlockX() + "," + at.getBlockY() + "," + at.getBlockZ();
        if (!saved.isEmpty() && !saved.equals(wanted)) {
            String[] p = saved.split(",");
            World world = p.length == 4 ? Bukkit.getWorld(p[0]) : null;
            if (world != null) {
                try {
                    Block old = world.getBlockAt(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
                    if (old.getType() == Material.BARRIER) {
                        old.setType(Material.AIR, false);
                    }
                } catch (NumberFormatException ignored) {
                    // a broken line: nothing to take away
                }
            }
        }
        if (at != null) {
            Block block = at.getBlock();
            if (block.getType().isAir()) {
                block.setType(Material.BARRIER, false);
            } else if (block.getType() != Material.BARRIER) {
                // something small stands there (grass, a carpet): the table stands over it, no barrier
                wanted = "";
            }
        }
        if (!wanted.equals(saved)) {
            yml.set("surveyor.barrier", wanted);
            try {
                yml.save(file);
            } catch (IOException ex) {
                plugin.getLogger().warning("Surveyor's table: " + FILE + " not saved: " + ex.getMessage());
            }
        }
    }
}
