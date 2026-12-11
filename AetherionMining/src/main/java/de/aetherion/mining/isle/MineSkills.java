package de.aetherion.mining.isle;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.codex.CodexService;
import de.aetherion.items.economy.CoinService;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillProgression;
import de.aetherion.items.skill.SkillService;
import de.aetherion.items.util.InventoryDrops;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Thin bridge to the skill spine, coins, Codex and inventory helpers in AetherionItems.
 * Safe when Items is missing, mid-reload, or an older build without the Eldervale mining
 * skills — calls just stop crediting.
 *
 * <p>Skill-tree nodes are looked up by their stored id ({@code "mining_contract_pay"}), so a Mining jar never
 * hard-links to an enum constant the live Items jar might not have yet.
 */
public final class MineSkills {

    private MineSkills() {
    }

    /** Bonus Mining XP (rhythm, finds, orders, discoveries). */
    public static void bonus(Player player, int amount) {
        if (player == null || amount <= 0) {
            return;
        }
        try {
            SkillService skills = skills();
            if (skills != null) {
                skills.grantGatherBonus(player, AetherSkill.Category.MINING, amount);
            }
        } catch (LinkageError ignored) {
        }
    }

    /** Focus Mining skill + level bar, or {@code null} with none equipped. */
    public static String credit(Player player) {
        try {
            SkillService skills = skills();
            return skills == null ? null : skills.loopCredit(player, AetherSkill.Category.MINING);
        } catch (LinkageError ignored) {
            return null;
        }
    }

    /** Best Mining skill level (1 when Items is offline). */
    public static int level(Player player) {
        try {
            SkillService skills = skills();
            return skills == null || player == null ? 1 : skills.highestLevel(player, AetherSkill.Category.MINING);
        } catch (LinkageError ignored) {
            return 1;
        }
    }

    /** 0–5: one step per rarity tier (every 20 levels) of the best Mining skill. */
    public static int boostTier(Player player) {
        try {
            return SkillProgression.rarityTier(level(player));
        } catch (LinkageError ignored) {
            return 0;
        }
    }

    /** A Mining tree node's whole effect for this player, as the node shows it (20 for "20%"); 0 when not learned. */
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

    /** Hand an item over (inventory first, overflow at the feet) through Items' drop helper. */
    public static void give(Player player, ItemStack item) {
        if (player == null || item == null || item.getType().isAir()) {
            return;
        }
        try {
            InventoryDrops.give(player, item);
        } catch (LinkageError ignored) {
            de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(item).values());
        }
    }

    /** Lifetime Codex count for a block family id ({@code diamond}, {@code coal}, …). */
    public static long codexBlocks(Player player, String codexId) {
        CodexService codex = codex();
        if (codex == null || player == null || codexId == null) {
            return 0L;
        }
        try {
            return codex.blocks(player, codexId);
        } catch (LinkageError ignored) {
            return 0L;
        }
    }

    /** Codex top miners for a block family: "1. Name — 12,345". Empty when Codex is offline. */
    public static List<String> codexTop(String codexId, int limit) {
        CodexService codex = codex();
        if (codex == null || codexId == null) {
            return List.of();
        }
        try {
            List<CodexService.Rank> ranks = codex.topBlocks(codexId);
            java.util.ArrayList<String> out = new java.util.ArrayList<>();
            for (CodexService.Rank rank : ranks) {
                if (out.size() >= limit) {
                    break;
                }
                out.add("§e" + rank.place() + ". §f" + rank.name() + " §8— §7" + MineText.coins(rank.amount()));
            }
            return out;
        } catch (LinkageError ignored) {
            return List.of();
        }
    }

    /** Spawns an Ore Troll through Items (Troll Run). Returns false when Items can't. */
    public static boolean spawnTroll(Player aggro, org.bukkit.Location at) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            if (items == null || items.getOreTrollListener() == null) {
                return false;
            }
            return items.getOreTrollListener().spawn(at, aggro) != null;
        } catch (LinkageError ignored) {
            return false;
        }
    }

    /** Same as {@link #spawnTroll} but hands back the troll so callers can track it. */
    public static org.bukkit.entity.Entity spawnTrollEntity(Player aggro, org.bukkit.Location at) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            if (items == null || items.getOreTrollListener() == null) {
                return null;
            }
            Object spawned = items.getOreTrollListener().spawn(at, aggro);
            return spawned instanceof org.bukkit.entity.Entity entity ? entity : null;
        } catch (LinkageError ignored) {
            return null;
        }
    }

    public static boolean isTroll(org.bukkit.entity.Entity entity) {
        try {
            return de.aetherion.items.mining.OreTrollListener.isOreTroll(entity);
        } catch (LinkageError ignored) {
            return false;
        }
    }

    private static CoinService coinService() {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items == null ? null : items.getCoins();
        } catch (LinkageError ignored) {
            return null;
        }
    }

    private static CodexService codex() {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items == null ? null : items.getCodex();
        } catch (LinkageError ignored) {
            return null;
        }
    }

    private static SkillService skills() {
        AetherionItems items = AetherionItems.getInstance();
        return items == null ? null : items.getSkills();
    }
}
