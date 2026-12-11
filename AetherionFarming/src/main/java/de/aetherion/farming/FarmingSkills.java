package de.aetherion.farming;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.economy.CoinService;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillProgression;
import de.aetherion.items.skill.SkillService;

import org.bukkit.entity.Player;

/**
 * Thin bridge to the skill spine and coins in AetherionItems. Safe when Items is missing,
 * mid-reload, or an older build without the Eldervale skills — calls just stop crediting.
 *
 * <p>Skill-tree nodes are looked up by their stored id ({@code "farming_order_pay"}), so a Farming jar never
 * hard-links to an enum constant the live Items jar might not have yet.
 */
public final class FarmingSkills {

    private FarmingSkills() {
    }

    /** Bonus Farming XP (minigames, orders, discoveries). */
    public static void bonus(Player player, int amount) {
        if (player == null || amount <= 0) {
            return;
        }
        try {
            SkillService skills = skills();
            if (skills != null) {
                skills.grantGatherBonus(player, AetherSkill.Category.FARMING, amount);
            }
        } catch (LinkageError ignored) {
        }
    }

    /** Farming level + bar for the action bar, or {@code null} while Items is offline. */
    public static String credit(Player player) {
        try {
            SkillService skills = skills();
            return skills == null ? null : skills.loopCredit(player, AetherSkill.Category.FARMING);
        } catch (LinkageError ignored) {
            return null;
        }
    }

    /** 0–5: one step per rarity tier (every 20 levels) of the Farming level. */
    public static int boostTier(Player player) {
        return SkillProgression.rarityTier(level(player));
    }

    /** Farming level (1 when Items is offline). */
    public static int level(Player player) {
        try {
            SkillService skills = skills();
            return skills == null || player == null ? 1 : skills.highestLevel(player, AetherSkill.Category.FARMING);
        } catch (LinkageError ignored) {
            return 1;
        }
    }

    /** A Farming tree node's whole effect for this player, as the node shows it (20 for "20%"); 0 when not learned. */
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

    /**
     * A percent node that counts with a hoe in the hand (the tree's tool rule, "Counts with a hoe in your hand"):
     * its fraction with a hoe, 0 without.
     */
    public static double hoeShare(Player player, String nodeId) {
        if (player == null || !player.getInventory().getItemInMainHand().getType().name().endsWith("_HOE")) {
            return 0.0d;
        }
        return treeShare(player, nodeId);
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
