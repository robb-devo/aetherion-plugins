package de.aetherion.items.recipe;

import de.aetherion.items.manager.ItemManager;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One-click crafting from the recipe book when the player has all ingredients, in the bag or in the Stash (Robb
 * 2026-12-15: "Das Recipe-Buch soll auch darüber funktionieren, quasi über den Stash"): the bag goes first, the Stash
 * covers the rest.
 */
public final class RecipeBookCrafter {

    private RecipeBookCrafter() {
    }

    public static boolean canCraft(Player player, RecipeDefinition recipe, ItemManager itemManager) {
        if (player == null || recipe == null || itemManager == null) {
            return false;
        }
        if (!recipe.isUnlocked(player)) {
            return false;
        }
        return missingIngredients(player, recipe, itemManager).isEmpty();
    }

    /**
     * @return human-readable missing ingredient lines, empty if craftable
     */
    public static List<String> missingIngredients(
            Player player,
            RecipeDefinition recipe,
            ItemManager itemManager
    ) {
        List<String> missing = new ArrayList<>();
        if (player == null || recipe == null || itemManager == null) {
            missing.add("Unknown");
            return missing;
        }

        ItemStack[] snapshot = cloneStorage(player.getInventory());
        Map<String, Integer> stashLeft = new HashMap<>();
        for (ItemStack required : flattenRequirements(recipe)) {
            int need = Math.max(1, required.getAmount());
            int taken = takeFromSnapshot(snapshot, required, need, itemManager);
            if (taken < need) {
                String key = stashKey(required, itemManager);
                if (key != null) {
                    int left = stashLeft.computeIfAbsent(key, k -> de.aetherion.core.api.Stash.count(player, k));
                    int more = Math.min(left, need - taken);
                    stashLeft.put(key, left - more);
                    taken += more;
                }
            }
            if (taken < need) {
                missing.add(displayName(required) + " §8x" + (need - taken));
            }
        }
        return missing;
    }

    /**
     * Consumes ingredients and returns the crafted result, or null on failure.
     */
    public static ItemStack craft(Player player, RecipeDefinition recipe, ItemManager itemManager) {
        if (!canCraft(player, recipe, itemManager)) {
            return null;
        }

        // LOCKED: boosters stay through upgrades. Same previous-piece rule as the crafting grid.
        PlayerInventory inventory = player.getInventory();
        ItemStack[] storage = inventory.getStorageContents();
        ItemStack named = UpgradePredecessor.namedIngredient(recipe, itemManager);
        ItemStack previousTemplate = null;
        int previousSlot = -1;
        int bestScore = -1;
        for (ItemStack expected : recipe.getIngredients().values()) {
            if (!itemManager.isAetherionItem(expected) || (named != null && !expected.isSimilar(named))) {
                continue;
            }
            for (int i = 0; i < storage.length; i++) {
                if (!matches(storage[i], expected, itemManager)) {
                    continue;
                }
                int score = UpgradePredecessor.score(itemManager, storage[i]);
                if (score > bestScore) {
                    bestScore = score;
                    previousTemplate = expected;
                    previousSlot = i;
                }
            }
        }

        // Take the chosen piece first, so the copy whose boosters carry over is the one consumed.
        ItemStack previousItem = null;
        boolean previousTaken = true;
        if (previousSlot >= 0) {
            previousItem = storage[previousSlot].clone();
            previousItem.setAmount(1);
            takeOne(storage, previousSlot);
            inventory.setStorageContents(storage);
            previousTaken = false;
        }

        for (ItemStack required : flattenRequirements(recipe)) {
            int need = Math.max(1, required.getAmount());
            if (!previousTaken && required.isSimilar(previousTemplate)) {
                previousTaken = true;
                need--;
            }
            if (need > 0 && !removeWithStash(player, inventory, required, need, itemManager)) {
                return null;
            }
        }

        ItemStack result = recipe.getResult();
        result.setAmount(1);
        // Stacked recipes (ladder mats x N) carry boosters too when a previous piece is part of them.
        return itemManager.applyUpgradeProgress(result, previousItem, previousTemplate);
    }

    private static void takeOne(ItemStack[] storage, int slot) {
        ItemStack stack = storage[slot];
        if (stack.getAmount() <= 1) {
            storage[slot] = null;
        } else {
            stack.setAmount(stack.getAmount() - 1);
        }
    }

    public static List<ItemStack> flattenRequirements(RecipeDefinition recipe) {
        List<ItemStack> required = new ArrayList<>();
        if (recipe == null) {
            return required;
        }
        Map<Character, ItemStack> ingredients = recipe.getIngredients();
        for (String row : recipe.getShape()) {
            if (row == null) {
                continue;
            }
            for (int i = 0; i < row.length(); i++) {
                char symbol = row.charAt(i);
                if (symbol == ' ') {
                    continue;
                }
                ItemStack ingredient = ingredients.get(symbol);
                if (ingredient != null && !ingredient.getType().isAir()) {
                    required.add(ingredient.clone());
                }
            }
        }
        return required;
    }

    private static ItemStack[] cloneStorage(PlayerInventory inventory) {
        ItemStack[] storage = inventory.getStorageContents();
        ItemStack[] clone = new ItemStack[storage.length];
        for (int i = 0; i < storage.length; i++) {
            ItemStack stack = storage[i];
            clone[i] = stack == null || stack.getType().isAir() ? null : stack.clone();
        }
        return clone;
    }

    /** Takes {@code amount} of an ingredient: what the bag holds first, the rest out of the Stash. */
    private static boolean removeWithStash(
            Player player,
            PlayerInventory inventory,
            ItemStack required,
            int amount,
            ItemManager itemManager
    ) {
        int inBag = 0;
        for (ItemStack stack : inventory.getStorageContents()) {
            if (matches(stack, required, itemManager)) {
                inBag += stack.getAmount();
            }
        }
        int fromBag = Math.min(inBag, amount);
        if (fromBag > 0 && !removeFromStorage(inventory, required, fromBag, itemManager)) {
            return false;
        }
        int rest = amount - fromBag;
        if (rest <= 0) {
            return true;
        }
        String key = stashKey(required, itemManager);
        return key != null && de.aetherion.core.api.Stash.take(player, key, rest) >= rest;
    }

    /** The Stash's key of an ingredient (its shelf), or null when the Stash has no shelf for it. */
    private static String stashKey(ItemStack required, ItemManager itemManager) {
        de.aetherion.items.AetherionItems plugin = de.aetherion.items.AetherionItems.getInstance();
        de.aetherion.items.stash.StashService stash = plugin == null ? null : plugin.stash();
        if (stash == null || required == null || required.getType().isAir()) {
            return null;
        }
        boolean custom = itemManager.isAetherionItem(required);
        String key = custom ? itemManager.getItemId(required) : required.getType().name();
        de.aetherion.items.stash.StashTable.Entry entry = key == null ? null : stash.table().entry(key);
        return entry == null || entry.custom() != custom ? null : entry.key();
    }

    private static boolean removeFromStorage(
            PlayerInventory inventory,
            ItemStack required,
            int amount,
            ItemManager itemManager
    ) {
        ItemStack[] storage = inventory.getStorageContents();
        int remaining = amount;
        for (int i = 0; i < storage.length && remaining > 0; i++) {
            ItemStack stack = storage[i];
            if (!matches(stack, required, itemManager)) {
                continue;
            }
            int take = Math.min(remaining, stack.getAmount());
            int left = stack.getAmount() - take;
            if (left <= 0) {
                storage[i] = null;
            } else {
                stack.setAmount(left);
            }
            remaining -= take;
        }
        inventory.setStorageContents(storage);
        return remaining <= 0;
    }

    private static int takeFromSnapshot(
            ItemStack[] snapshot,
            ItemStack required,
            int amount,
            ItemManager itemManager
    ) {
        int remaining = amount;
        int taken = 0;
        for (int i = 0; i < snapshot.length && remaining > 0; i++) {
            ItemStack stack = snapshot[i];
            if (!matches(stack, required, itemManager)) {
                continue;
            }
            int take = Math.min(remaining, stack.getAmount());
            int left = stack.getAmount() - take;
            if (left <= 0) {
                snapshot[i] = null;
            } else {
                ItemStack copy = stack.clone();
                copy.setAmount(left);
                snapshot[i] = copy;
            }
            remaining -= take;
            taken += take;
        }
        return taken;
    }

    private static boolean matches(ItemStack actual, ItemStack required, ItemManager itemManager) {
        if (actual == null || actual.getType().isAir() || required == null || required.getType().isAir()) {
            return false;
        }
        if (itemManager.isAetherionItem(required)) {
            return itemManager.isSameAetherionItem(actual, required)
                    || RecipeSignatures.legacyMatch(actual, itemManager.getItemId(required));
        }
        return actual.getType() == required.getType() && !itemManager.isAetherionItem(actual);
    }

    private static String displayName(ItemStack item) {
        if (item != null && item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return item.getItemMeta().getDisplayName();
        }
        if (item == null) {
            return "Item";
        }
        String[] parts = item.getType().name().toLowerCase().split("_");
        StringBuilder name = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (name.length() > 0) {
                name.append(' ');
            }
            name.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                name.append(part.substring(1));
            }
        }
        return "§f" + name;
    }
}
