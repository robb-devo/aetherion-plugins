package de.aetherion.items.item;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.manager.ItemManager;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Setting a Dungeon Core into a piece: one step, in order (I, II, III). The gear station and the socket menu's core
 * slot both end here; there is no other way in.
 */
public final class DungeonCoreInfusion {

    private DungeonCoreInfusion() {
    }

    public static ItemStack infuse(ItemManager items, ItemStack weapon, ItemStack core) {
        if (items == null || weapon == null || core == null) {
            return null;
        }
        if (DungeonCore.isCore(weapon) && DungeonCore.canInfuse(items.getItemId(core))) {
            ItemStack swap = weapon;
            weapon = core;
            core = swap;
        }
        if (!DungeonCore.isCore(core) || !items.isAetherionItem(weapon) || core.getAmount() != 1) {
            return null;
        }
        String itemId = items.getItemId(weapon);
        if (!DungeonCore.canInfuse(itemId)) {
            return null;
        }
        int nextTier = DungeonCore.tier(weapon) + 1;
        if (nextTier > DungeonCore.MAX_TIER || DungeonCore.coreGrade(core) != nextTier) {
            return null;
        }
        ItemStack result = weapon.clone();
        ItemMeta meta = result.getItemMeta();
        if (meta == null) {
            return null;
        }
        DungeonCore.writeTier(meta, nextTier);
        if (!de.aetherion.items.dungeon.DeepGear.isGear(itemId)) {
            // On the Deep's own gear a Core is the ladder's lift; its rarity is its rung's.
            DungeonCore.applyInfusionRarity(meta, nextTier);
        }
        if (itemId != null && itemId.toLowerCase().contains("shortbow")) {
            meta.getPersistentDataContainer().set(
                    ItemKeys.shortbowInterval(),
                    PersistentDataType.INTEGER,
                    DungeonCore.shortbowIntervalTicks(nextTier)
            );
        }
        if (itemId != null && itemId.toLowerCase().contains("longbow")) {
            meta.getPersistentDataContainer().set(
                    ItemKeys.longbowCharge(),
                    PersistentDataType.INTEGER,
                    DungeonCore.longbowChargeTicks(nextTier)
            );
        }
        if (de.aetherion.items.dungeon.DeepGear.isGear(itemId)) {
            result.setItemMeta(meta);
            items.refreshItemLore(result, true);
            return result;
        }
        DungeonCore.patchLore(meta, itemId, nextTier);
        result.setItemMeta(meta);
        ItemMeta polished = result.getItemMeta();
        if (polished != null) {
            ItemPresentation.polish(polished);
            result.setItemMeta(polished);
        }
        GearTooltip.finish(result, items, true);
        return result;
    }
}
