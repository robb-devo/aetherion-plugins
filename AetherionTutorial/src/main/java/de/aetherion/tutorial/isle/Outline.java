package de.aetherion.tutorial.isle;

import de.aetherion.core.api.GroundArrows;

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
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A glowing outline round the blocks the step is about (Burr's workbench, Ansel's anvil, the copper seam, the iron
 * vein), in the network's marker colour and seen through walls, for that player only. 2026-12-03 (Robb: Burr's
 * workbench in his lean-to "sieht man halt gar nich"): the arrow in the air hangs over the roof and goes when the
 * player comes close, the ring on the floor drowned in the planks; the outline stays on the block itself.
 *
 * <p>Each block gets a copy of itself as a block display, a hair larger than the block, lit and glowing. Nothing is
 * saved; a block that changes (an ore mined away) loses its outline on the next beat.
 */
final class Outline {

    private static final float GROW = 0.02f;
    private static final Map<UUID, Map<Block, BlockDisplay>> SHOWN = new HashMap<>();

    private Outline() {
    }

    /** Keeps exactly {@code blocks} outlined for this player (an empty list takes every outline away). */
    static void show(Plugin plugin, Player player, Collection<Block> blocks) {
        if (player == null) {
            return;
        }
        Map<Block, BlockDisplay> shown = SHOWN.get(player.getUniqueId());
        if (blocks == null || blocks.isEmpty()) {
            if (shown != null) {
                clear(player);
            }
            return;
        }
        if (shown == null) {
            shown = new HashMap<>();
            SHOWN.put(player.getUniqueId(), shown);
        }
        Set<Block> wanted = new HashSet<>(blocks);
        for (Iterator<Map.Entry<Block, BlockDisplay>> it = shown.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Block, BlockDisplay> e = it.next();
            BlockDisplay d = e.getValue();
            boolean keep = wanted.contains(e.getKey()) && d != null && d.isValid()
                    && d.getBlock().equals(e.getKey().getBlockData());
            if (!keep) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
                it.remove();
            }
        }
        for (Block block : wanted) {
            if (shown.containsKey(block) || block.getType().isAir()) {
                continue;
            }
            BlockDisplay d = spawn(plugin, player, block);
            if (d != null) {
                shown.put(block, d);
            }
        }
    }

    private static BlockDisplay spawn(Plugin plugin, Player player, Block block) {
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
                b.setGlowColorOverride(GroundArrows.MARK_COLOR);
                b.addScoreboardTag(GroundArrows.TAG);
                b.setTransformation(new Transformation(new Vector3f(-GROW / 2f, -GROW / 2f, -GROW / 2f),
                        new Quaternionf(), new Vector3f(1f + GROW, 1f + GROW, 1f + GROW), new Quaternionf()));
            });
            player.showEntity(plugin, d);
            return d;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    static void clear(Player player) {
        if (player == null) {
            return;
        }
        Map<Block, BlockDisplay> shown = SHOWN.remove(player.getUniqueId());
        if (shown != null) {
            for (BlockDisplay d : shown.values()) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
            }
        }
    }

    static void clearAll() {
        for (Map<Block, BlockDisplay> shown : SHOWN.values()) {
            for (BlockDisplay d : shown.values()) {
                if (d != null && d.isValid()) {
                    d.remove();
                }
            }
        }
        SHOWN.clear();
    }
}
