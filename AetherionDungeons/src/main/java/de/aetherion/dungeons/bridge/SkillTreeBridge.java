package de.aetherion.dungeons.bridge;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.ProgressAccess;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The Dungeon skill tree's chest nodes (AetherionItems' trees, read through Core's ProgressAccess by node id). Dungeon
 * monsters drop nothing here: the chests are the loot, so these nodes work on the chests.
 */
public final class SkillTreeBridge {

    private static final TextColor GOLD = TextColor.color(0xE8C15A);

    private SkillTreeBridge() {
    }

    private static double value(Player player, String nodeId) {
        ProgressAccess progress = AetherServices.progress();
        if (progress == null || player == null) {
            return 0.0d;
        }
        try {
            return progress.treeValue(player, nodeId);
        } catch (LinkageError olderCore) {
            return 0.0d;
        }
    }

    private static boolean roll(double percent) {
        return percent > 0.0d && ThreadLocalRandom.current().nextDouble() * 100.0d < percent;
    }

    /** Chest Sight (the tree's emblem): blocks within which unopened loot chests glow; 0 without the node. */
    public static double chestSight(Player player) {
        return value(player, "dungeon_chest_sight");
    }

    /** Extra Loot: one more item from this chest, a fresh roll. */
    public static boolean extraItem(Player player) {
        return roll(value(player, "dungeon_extra_loot"));
    }

    /** Double Chest: the chest gives its item twice. */
    public static boolean doubleItem(Player player) {
        return roll(value(player, "dungeon_double_chest"));
    }

    /** Rare Finds: relics and boss items are this much more likely (1.0 without the node). */
    public static double rareFactor(Player player) {
        return 1.0d + value(player, "dungeon_rare_finds") / 100.0d;
    }

    /** Boss Loot: extra items a floor boss's chest gives this player. */
    public static int bossExtra(Player player) {
        return (int) Math.round(value(player, "dungeon_boss_loot"));
    }

    /** A note under the compass for an item a node added (the item itself is in the bag already). */
    public static void note(Player player, String node, String item) {
        if (player == null || !player.isOnline()) {
            return;
        }
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.4f);
        Component title = Component.text(node, GOLD);
        List<Component> rows = List.of(Component.text("+ " + item, NamedTextColor.GRAY));
        if (!HudNotes.show(player, BarChrome.Icon.STAR, title, GOLD, rows, 70)) {
            de.aetherion.core.api.ActionBarLane.show(player, Component.text(node + " · " + item, GOLD), 50);
        }
    }
}
