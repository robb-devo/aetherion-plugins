package de.aetherion.foraging.isle;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.codex.CodexCatalog;
import de.aetherion.items.codex.CodexService;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.economy.CoinService;
import de.aetherion.items.economy.IsleHeartwood;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillService;
import de.aetherion.items.util.InventoryDrops;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Thin bridge to the skill spine, coins, Codex, heartwoods and inventory helpers in AetherionItems.
 * Safe when Items is missing, mid-reload, or an older build without the Eldervale foraging skills —
 * calls just stop crediting.
 *
 * <p>Skill-tree nodes are looked up by their stored id ({@code "foraging_board_pay"}), so this jar never hard-links
 * to an enum constant the live Items jar might not have yet (same rule as Mining's {@code MineSkills}).
 */
public final class ForageBridge {

    private ForageBridge() {
    }

    /** Bonus Foraging XP (finds, orders, discoveries, events). */
    public static void bonus(Player player, int amount) {
        if (player == null || amount <= 0) {
            return;
        }
        try {
            SkillService skills = skills();
            if (skills != null) {
                skills.grantGatherBonus(player, AetherSkill.Category.FORAGING, amount);
            }
        } catch (LinkageError ignored) {
        }
    }

    /** Best Foraging skill level (1 when Items is offline). */
    public static int level(Player player) {
        try {
            SkillService skills = skills();
            return skills == null || player == null ? 1 : Math.max(1, skills.highestLevel(player, AetherSkill.Category.FORAGING));
        } catch (LinkageError ignored) {
            return 1;
        }
    }

    /** A Foraging tree node's whole effect for this player, as the node shows it (20 for "20%"); 0 when not learned. */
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

    /** True on a lucky roll of a chance node ("10% chance that …"). */
    public static boolean roll(Player player, String nodeId) {
        double chance = treeShare(player, nodeId);
        return chance > 0.0d && java.util.concurrent.ThreadLocalRandom.current().nextDouble() < chance;
    }

    /** A tree came down: one step toward Chop Burst (every 15 trees; says so when it fires). */
    public static void treeFelled(Player player) {
        try {
            SkillService skills = skills();
            de.aetherion.items.skill.tree.TreeNode node = de.aetherion.items.skill.tree.TreeNode.byId("foraging_chop_burst");
            if (skills != null && node != null && skills.burstStep(player, node, CHOP_BURST_EVERY)) {
                skills.noteBurst(player, node, "Every chop counts double", "Jeder Hieb zählt doppelt");
            }
        } catch (LinkageError ignored) {
        }
    }

    /** Trees toward Chop Burst. */
    public static final int CHOP_BURST_EVERY = 15;

    /** True while Chop Burst runs: every chop counts double. */
    public static boolean chopBurst(Player player) {
        try {
            SkillService skills = skills();
            return skills != null && skills.burstActive(player, AetherSkill.Category.FORAGING);
        } catch (LinkageError ignored) {
            return false;
        }
    }

    /**
     * A log through Items' compact roll (Compact Wood in the Foraging tree, a compacting axe): the compressed stack,
     * or the log itself.
     */
    public static ItemStack compact(Player player, ItemStack log) {
        if (player == null || log == null) {
            return log;
        }
        try {
            AetherionItems items = AetherionItems.getInstance();
            if (items == null || items.getItemManager() == null) {
                return log;
            }
            ItemStack compressed = de.aetherion.items.listener.ProgressionEffects.maybeCompress(
                    player, items.getItemManager(), log);
            return compressed == null ? log : compressed;
        } catch (LinkageError ignored) {
            return log;
        }
    }

    /** A note under the compass for a node that just fired (One-Hit Trees…). */
    public static void noteNode(Player player, String nodeId, String rowEn, String rowDe) {
        try {
            SkillService skills = skills();
            de.aetherion.items.skill.tree.TreeNode node = de.aetherion.items.skill.tree.TreeNode.byId(nodeId);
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
        if (amount <= 0L) {
            return true;
        }
        CoinService coins = coinService();
        return coins != null && player != null && coins.take(player, amount);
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

    public static void give(Player player, ItemStack item, Location at) {
        if (player == null || item == null || item.getType().isAir()) {
            return;
        }
        try {
            InventoryDrops.give(player, item, at);
        } catch (LinkageError ignored) {
            give(player, item);
        }
    }

    /**
     * Files one broken log with the Codex. Foraging cancels the break event (it pays wood itself) and
     * the Codex listener skips cancelled events, so without this no chopped log was ever counted.
     */
    public static void codexWood(Player player, Material material) {
        CodexService codex = codex();
        if (codex == null || player == null || material == null) {
            return;
        }
        try {
            String id = CodexCatalog.resolveBlock(material);
            if (id != null) {
                codex.addBlock(player, id);
            }
        } catch (LinkageError ignored) {
        }
    }

    /** Lifetime Codex count for a block family id ({@code oak}, {@code dark_oak}, …). */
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

    /** Codex top foragers for a wood: "1. Name — 12,345". Empty when Codex is offline. */
    public static List<String> codexTop(String codexId, int limit) {
        CodexService codex = codex();
        if (codex == null || codexId == null) {
            return List.of();
        }
        try {
            List<String> out = new ArrayList<>();
            for (CodexService.Rank rank : codex.topBlocks(codexId)) {
                if (out.size() >= limit) {
                    break;
                }
                out.add("§e" + rank.place() + ". §f" + rank.name() + " §8— §7" + ForageText.coins(rank.amount()));
            }
            return out;
        } catch (LinkageError ignored) {
            return List.of();
        }
    }

    /** Items registry id of a stack ({@code isle_heartwood_oak}, {@code forage_find_frostcone}, …) or null. */
    public static String itemId(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        try {
            return stack.getItemMeta().getPersistentDataContainer().get(ItemKeys.item(), PersistentDataType.STRING);
        } catch (LinkageError ignored) {
            return null;
        }
    }

    public static boolean isHeartwood(ItemStack stack) {
        String id = itemId(stack);
        return id != null && id.startsWith("isle_heartwood_");
    }

    /** A heartwood of the given wood ({@code oak}, {@code cherry}, …), or null when Items can't make one. */
    public static ItemStack heartwood(String woodKey) {
        try {
            for (IsleHeartwood wood : IsleHeartwood.values()) {
                if (wood.woodKey().equalsIgnoreCase(woodKey)) {
                    return wood.create();
                }
            }
        } catch (LinkageError ignored) {
        }
        return null;
    }

    /** Heartwood for a log drop (typed wood), or null. */
    public static ItemStack heartwoodFor(Material drop) {
        try {
            IsleHeartwood wood = IsleHeartwood.fromWoodDrop(drop);
            return wood == null ? null : wood.create();
        } catch (LinkageError ignored) {
            return null;
        }
    }

    /** Display name for a heartwood id, or the id prettified. */
    public static String heartwoodName(String woodKey) {
        try {
            for (IsleHeartwood wood : IsleHeartwood.values()) {
                if (wood.woodKey().equalsIgnoreCase(woodKey)) {
                    return wood.coloredName();
                }
            }
        } catch (LinkageError ignored) {
        }
        return "§d" + ForageText.pretty(woodKey) + " Heartwood";
    }

    /** Rarity-framed tooltip + Items registry id, same polish as heartwoods. Quietly skipped without Items. */
    public static void polish(org.bukkit.inventory.meta.ItemMeta meta, String itemId, String rarityName) {
        if (meta == null) {
            return;
        }
        try {
            meta.getPersistentDataContainer().set(ItemKeys.item(), PersistentDataType.STRING, itemId);
            AetherionItems items = AetherionItems.getInstance();
            if (items != null && items.getItemManager() != null) {
                de.aetherion.items.model.Rarity rarity;
                try {
                    rarity = de.aetherion.items.model.Rarity.valueOf(rarityName.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    rarity = de.aetherion.items.model.Rarity.UNCOMMON;
                }
                items.getItemManager().applyItemData(meta, rarity, new de.aetherion.items.model.ItemStats());
            }
            de.aetherion.items.item.ItemPresentation.polish(meta);
        } catch (LinkageError ignored) {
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
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items == null ? null : items.getSkills();
        } catch (LinkageError ignored) {
            return null;
        }
    }
}
