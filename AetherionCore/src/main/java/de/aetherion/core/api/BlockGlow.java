package de.aetherion.core.api;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Blocks that glow for one player only, seen through walls: the skill trees' "sight" nodes (Ore Sight, Chest Sight).
 * Each block gets a copy of itself as a block display, a hair larger than the block, lit and glowing in the given
 * colour, shown to that player alone (the same way the tutorial outlines its blocks). Nothing is saved; a block that
 * changes (an ore mined away) loses its glow on the next call.
 *
 * <p>Glows are kept per player and per {@code key}, so two features never take each other's glows away. The owner
 * calls {@link #show} with the blocks that should glow now and {@link #clear} when the player leaves.
 */
public final class BlockGlow {

    public static final String TAG = "ae_block_glow";
    private static final float GROW = 0.02f;
    private static final Map<UUID, Map<String, Map<Block, BlockDisplay>>> SHOWN = new ConcurrentHashMap<>();

    private BlockGlow() {
    }

    /** Keeps exactly {@code blocks} glowing for this player under {@code key} (an empty list takes them away). */
    public static void show(Plugin plugin, Player player, String key, Collection<Block> blocks, Color colour) {
        Map<Block, Color> coloured = new HashMap<>();
        if (blocks != null) {
            for (Block block : blocks) {
                coloured.put(block, colour);
            }
        }
        show(plugin, player, key, coloured);
    }

    /** Like {@link #show(Plugin, Player, String, Collection, Color)}, each block in its own glow colour. */
    public static void show(Plugin plugin, Player player, String key, Map<Block, Color> blocks) {
        if (player == null || key == null) {
            return;
        }
        Map<String, Map<Block, BlockDisplay>> mine = SHOWN.get(player.getUniqueId());
        Map<Block, BlockDisplay> shown = mine == null ? null : mine.get(key);
        if (blocks == null || blocks.isEmpty()) {
            if (shown != null) {
                clear(player, key);
            }
            return;
        }
        if (shown == null) {
            mine = SHOWN.computeIfAbsent(player.getUniqueId(), id -> new HashMap<>());
            shown = mine.computeIfAbsent(key, k -> new HashMap<>());
        }
        for (Iterator<Map.Entry<Block, BlockDisplay>> it = shown.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Block, BlockDisplay> e = it.next();
            BlockDisplay d = e.getValue();
            boolean keep = blocks.containsKey(e.getKey()) && d != null && d.isValid()
                    && d.getBlock().equals(e.getKey().getBlockData());
            if (!keep) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
                it.remove();
            }
        }
        for (Map.Entry<Block, Color> wanted : blocks.entrySet()) {
            Block block = wanted.getKey();
            if (block == null || shown.containsKey(block) || block.getType().isAir()) {
                continue;
            }
            BlockDisplay d = spawn(plugin, player, block, wanted.getValue());
            if (d != null) {
                shown.put(block, d);
            }
        }
    }

    /** How many blocks glow for this player under {@code key}. */
    public static int count(Player player, String key) {
        Map<String, Map<Block, BlockDisplay>> mine = player == null ? null : SHOWN.get(player.getUniqueId());
        Map<Block, BlockDisplay> shown = mine == null ? null : mine.get(key);
        return shown == null ? 0 : shown.size();
    }

    /** Takes this player's glows under {@code key} away. */
    public static void clear(Player player, String key) {
        if (player == null) {
            return;
        }
        Map<String, Map<Block, BlockDisplay>> mine = SHOWN.get(player.getUniqueId());
        if (mine == null) {
            return;
        }
        Map<Block, BlockDisplay> shown = mine.remove(key);
        if (shown != null) {
            removeAll(shown.values());
        }
        if (mine.isEmpty()) {
            SHOWN.remove(player.getUniqueId());
        }
    }

    /** Takes every glow of this player away (they left). */
    public static void clear(Player player) {
        if (player == null) {
            return;
        }
        Map<String, Map<Block, BlockDisplay>> mine = SHOWN.remove(player.getUniqueId());
        if (mine != null) {
            for (Map<Block, BlockDisplay> shown : mine.values()) {
                removeAll(shown.values());
            }
        }
    }

    /** Takes every glow of {@code key} away, for everyone (the owning plugin stops). */
    public static void clearAll(String key) {
        for (Iterator<Map<String, Map<Block, BlockDisplay>>> it = SHOWN.values().iterator(); it.hasNext(); ) {
            Map<String, Map<Block, BlockDisplay>> mine = it.next();
            Map<Block, BlockDisplay> shown = mine.remove(key);
            if (shown != null) {
                removeAll(shown.values());
            }
            if (mine.isEmpty()) {
                it.remove();
            }
        }
    }

    private static void removeAll(Collection<BlockDisplay> displays) {
        for (BlockDisplay d : displays) {
            if (d != null && d.isValid()) {
                d.remove();
            }
        }
    }

    private static BlockDisplay spawn(Plugin plugin, Player player, Block block, Color colour) {
        World world = block.getWorld();
        Location at = block.getLocation();
        try {
            BlockDisplay d = world.spawn(at, BlockDisplay.class, b -> {
                b.setPersistent(false);
                b.setVisibleByDefault(false);
                b.setBlock(block.getBlockData());
                b.setBrightness(new Display.Brightness(15, 15));
                b.setShadowRadius(0f);
                b.setGlowing(true);
                b.setGlowColorOverride(colour);
                b.addScoreboardTag(TAG);
                b.setTransformation(new Transformation(new Vector3f(-GROW / 2f, -GROW / 2f, -GROW / 2f),
                        new Quaternionf(), new Vector3f(1f + GROW, 1f + GROW, 1f + GROW), new Quaternionf()));
            });
            player.showEntity(plugin, d);
            return d;
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
