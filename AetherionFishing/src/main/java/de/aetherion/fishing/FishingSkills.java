package de.aetherion.fishing;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.economy.CoinService;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillService;
import de.aetherion.items.skill.tree.TreeNode;

import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Thin bridge to the skill spine and coins in AetherionItems (softdepend). Every call is safe
 * when Items is missing or mid-reload — the loop just stops crediting skills.
 *
 * <p>Skill-tree nodes are looked up by their stored id ({@code "fishing_easy_catch"}), so a Fishing jar never
 * hard-links to an enum constant the live Items jar might not have yet.
 */
public final class FishingSkills {

    private FishingSkills() {
    }

    /** Bonus Fishing XP for timing / streaks / discoveries (base catch XP stays in Items). */
    public static void bonus(Player player, int amount) {
        if (player == null || amount <= 0) {
            return;
        }
        try {
            SkillService skills = skills();
            if (skills != null) {
                skills.grantGatherBonus(player, AetherSkill.Category.FISHING, amount);
            }
        } catch (LinkageError ignored) {
        }
    }

    /** Fishing level + bar for the action bar, or {@code null} while Items is offline. */
    public static String credit(Player player) {
        try {
            SkillService skills = skills();
            return skills == null ? null : skills.loopCredit(player, AetherSkill.Category.FISHING);
        } catch (LinkageError ignored) {
            return null;
        }
    }

    /** Fishing level (1 when Items is offline). */
    public static int level(Player player) {
        try {
            SkillService skills = skills();
            return skills == null || player == null ? 1 : skills.fishingLevel(player);
        } catch (LinkageError ignored) {
            return 1;
        }
    }

    /** A Fishing tree node's whole effect for this player, as the node shows it (20 for "20%"); 0 when not learned. */
    public static double tree(Player player, String nodeId) {
        if (player == null || nodeId == null) {
            return 0.0d;
        }
        try {
            SkillService skills = skills();
            return skills == null ? 0.0d : skills.treeValue(player, nodeId);
        } catch (LinkageError ignored) {
            return 0.0d;
        }
    }

    /** A percent node as a fraction (20% gives 0.20). */
    public static double treeShare(Player player, String nodeId) {
        return tree(player, nodeId) / 100.0d;
    }

    /** Ranks learned in a node (0 to 3). Shoal Sight's first rank has no number, only the arrow. */
    public static int rank(Player player, String nodeId) {
        if (player == null || nodeId == null) {
            return 0;
        }
        try {
            SkillService skills = skills();
            return skills == null ? 0 : skills.treeRank(player, nodeId);
        } catch (LinkageError ignored) {
            return 0;
        }
    }

    /** True on a lucky roll of a percent node (Easy Catch). */
    public static boolean roll(Player player, String nodeId) {
        double chance = treeShare(player, nodeId);
        return chance > 0.0d && ThreadLocalRandom.current().nextDouble() < chance;
    }

    /** True while Fishing Burst runs: fish bite at once. */
    public static boolean burst(Player player) {
        if (player == null) {
            return false;
        }
        try {
            SkillService skills = skills();
            return skills != null && skills.burstActive(player, AetherSkill.Category.FISHING);
        } catch (LinkageError ignored) {
            return false;
        }
    }

    /** The small note under the compass for a node that just fired. */
    public static void noteNode(Player player, String nodeId, String rowEn, String rowDe) {
        if (player == null || nodeId == null) {
            return;
        }
        try {
            SkillService skills = skills();
            TreeNode node = TreeNode.byId(nodeId);
            if (skills != null && node != null) {
                skills.noteNode(player, node, rowEn, rowDe);
            }
        } catch (LinkageError ignored) {
        }
    }

    public static void coins(Player player, long amount) {
        CoinService coins = coinService();
        if (coins != null && player != null && amount > 0L) {
            coins.add(player, amount);
        }
    }

    public static boolean takeCoins(Player player, long amount) {
        CoinService coins = coinService();
        return coins != null && player != null && amount >= 0L && coins.take(player, amount);
    }

    public static long balance(Player player) {
        CoinService coins = coinService();
        return coins == null || player == null ? 0L : coins.get(player);
    }

    private static CoinService coinService() {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items == null ? null : items.getCoins();
        } catch (LinkageError ignored) {
            return null;
        }
    }

    private static SkillService skills() {
        AetherionItems items = AetherionItems.getInstance();
        return items == null ? null : items.getSkills();
    }
}
