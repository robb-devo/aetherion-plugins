package de.aetherion.items.listener;

import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.recipe.BukkitRecipeService;
import de.aetherion.items.recipe.CraftingMatcher;
import de.aetherion.items.recipe.RecipeDefinition;
import de.aetherion.items.recipe.RecipeManager;
import de.aetherion.items.storage.StorageInventory;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;

public class CraftingListener implements Listener {

    private final ItemManager itemManager;
    private final CraftingMatcher matcher;
    private final BukkitRecipeService recipeService;
    private final StorageInventory storageInventory;
    private final de.aetherion.items.recipe.RecipeUnlockService recipeUnlocks;

    public CraftingListener(
            ItemManager itemManager,
            RecipeManager recipeManager,
            BukkitRecipeService recipeService,
            StorageInventory storageInventory,
            de.aetherion.items.recipe.RecipeUnlockService recipeUnlocks
    ) {
        this.itemManager = itemManager;
        this.matcher = new CraftingMatcher(recipeManager, itemManager);
        this.recipeService = recipeService;
        this.storageInventory = storageInventory;
        this.recipeUnlocks = recipeUnlocks;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (recipeUnlocks != null) {
            recipeUnlocks.syncOwnedRecipes(event.getPlayer());
        }
        recipeService.discoverFor(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(org.bukkit.event.entity.EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player) || recipeUnlocks == null) {
            return;
        }
        recipeUnlocks.noteObtained(player, event.getItem().getItemStack());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        CraftingInventory inventory = event.getInventory();
        RecipeDefinition matched = matcher.find(inventory.getMatrix());

        if (matched != null) {
            if (event.getView().getPlayer() instanceof Player player
                    && !matched.isUnlocked(player)) {
                inventory.setResult(null);
                return;
            }

            ItemStack result = buildCraftResult(matched, inventory.getMatrix());
            result.setAmount(1);
            inventory.setResult(result);
            return;
        }

        ItemStack current = inventory.getResult();

        if (recipeService.isAetherionRecipe(event.getRecipe())
                || itemManager.isAetherionItem(current)) {
            inventory.setResult(null);
            return;
        }
        // Never unpack Aetherion compressed/compacted (etc.) into vanilla via 2×2/3×3.
        if (matrixHasAetherion(inventory.getMatrix())) {
            inventory.setResult(null);
        }
    }

    private boolean matrixHasAetherion(ItemStack[] matrix) {
        if (matrix == null) {
            return false;
        }
        for (ItemStack stack : matrix) {
            if (itemManager.isAetherionItem(stack)) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onResultClick(InventoryClickEvent event) {
        if (!(event.getInventory() instanceof CraftingInventory crafting)) {
            return;
        }
        if (event.getSlotType() != InventoryType.SlotType.RESULT) {
            return;
        }
        RecipeDefinition matched = matcher.find(crafting.getMatrix());
        if (matched == null || !matched.hasStackedIngredients()) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!matched.isUnlocked(player)) {
            return;
        }
        if (event.getClick() == ClickType.NUMBER_KEY
                || event.getClick() == ClickType.DROP
                || event.getClick() == ClickType.CONTROL_DROP
                || event.getClick() == ClickType.SWAP_OFFHAND) {
            return;
        }
        completeStackedCraft(player, crafting, matched, event.isShiftClick());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onResultDrag(InventoryDragEvent event) {
        if (!(event.getInventory() instanceof CraftingInventory crafting)) {
            return;
        }
        RecipeDefinition matched = matcher.find(crafting.getMatrix());
        if (matched == null || !matched.hasStackedIngredients()) {
            return;
        }
        if (event.getRawSlots().contains(0)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraftItem(CraftItemEvent event) {
        RecipeDefinition matched = matcher.find(event.getInventory().getMatrix());

        if (matched == null) {
            if (recipeService.isAetherionRecipe(event.getRecipe())
                    || itemManager.isAetherionItem(event.getCurrentItem())
                    || matrixHasAetherion(event.getInventory().getMatrix())) {
                event.setCancelled(true);
            }
            return;
        }

        if (event.getWhoClicked() instanceof Player player && !matched.isUnlocked(player)) {
            event.setCancelled(true);
            return;
        }

        if (matched.hasStackedIngredients()) {
            event.setCancelled(true);
            return;
        }

        ItemStack result = buildCraftResult(matched, event.getInventory().getMatrix());
        result.setAmount(1);
        event.getInventory().setResult(result);
        event.setCurrentItem(result);

        if (event.getWhoClicked() instanceof Player player) {
            if (recipeUnlocks != null) {
                boolean first = recipeUnlocks.markCrafted(player, matched.getId());
                recipeUnlocks.noteObtained(player, result);
                if (first) {
                    de.aetherion.items.recipe.FirstCraft.reward(player, result);
                    showNextTier(player);
                }
            }
            de.aetherion.items.util.QuestProgressHook.noteCrafted(player, matched.getId(), 1);
            String itemId = itemManager.getItemId(result);
            if (itemId != null && !itemId.equalsIgnoreCase(matched.getId())) {
                de.aetherion.items.util.QuestProgressHook.noteCrafted(player, itemId, 1);
            }
            if ("aetherion_storage".equals(matched.getId())) {
                storageInventory.grantHubAccess(player);
            }
        }
    }

    private void completeStackedCraft(
            Player player,
            CraftingInventory inventory,
            RecipeDefinition recipe,
            boolean shiftClick
    ) {
        ItemStack result = buildCraftResult(recipe, inventory.getMatrix());
        result.setAmount(1);
        if (!shiftClick) {
            ItemStack cursor = player.getItemOnCursor();
            if (cursor != null && !cursor.getType().isAir()) {
                if (!cursor.isSimilar(result) || cursor.getAmount() >= cursor.getMaxStackSize()) {
                    return;
                }
            }
        }
        matcher.consume(inventory, recipe);
        inventory.setResult(null);
        if (shiftClick) {
            de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(result).values());
        } else {
            ItemStack cursor = player.getItemOnCursor();
            if (cursor == null || cursor.getType().isAir()) {
                player.setItemOnCursor(result);
            } else {
                cursor.setAmount(cursor.getAmount() + 1);
                player.setItemOnCursor(cursor);
            }
        }
        if (recipeUnlocks != null) {
            boolean first = recipeUnlocks.markCrafted(player, recipe.getId());
            recipeUnlocks.noteObtained(player, result);
            if (first) {
                de.aetherion.items.recipe.FirstCraft.reward(player, result);
                showNextTier(player);
            }
        }
        de.aetherion.items.util.QuestProgressHook.noteCrafted(player, recipe.getId(), 1);
        String itemId = itemManager.getItemId(result);
        if (itemId != null && !itemId.equalsIgnoreCase(recipe.getId())) {
            de.aetherion.items.util.QuestProgressHook.noteCrafted(player, itemId, 1);
        }
        if ("aetherion_storage".equals(recipe.getId())) {
            storageInventory.grantHubAccess(player);
        }
        player.updateInventory();
    }

    /**
     * The first craft of a recipe unlocks its next tier (Grudge Marble → Grudge Marble II), but the vanilla recipe
     * book only learned it on the next join. Refresh it right after the craft.
     */
    private void showNextTier(Player player) {
        org.bukkit.Bukkit.getScheduler().runTask(
                de.aetherion.items.AetherionItems.getInstance(), () -> {
                    if (player.isOnline()) {
                        recipeService.discoverFor(player);
                    }
                });
    }

    private ItemStack buildCraftResult(RecipeDefinition recipe, ItemStack[] matrix) {
        ItemStack result = recipe.getResult();
        ItemStack previousTemplate = null;
        ItemStack previousItem = null;

        // LOCKED: boosters stay through upgrades. Never pick "first Aetherion ingredient" —
        // ladder mats (compressed/compacted) are Aetherion too and would wipe sockets.
        String predecessorId = de.aetherion.items.recipe.RecipeUnlockService.predecessorForCraft(recipe);
        if (predecessorId != null) {
            previousTemplate = findIngredientById(recipe, predecessorId);
            previousItem = findMatrixById(matrix, predecessorId);
        }
        // Ladder recipes put the previous piece on shape key 'C'.
        if (previousItem == null) {
            ItemStack center = recipe.getIngredients().get('C');
            if (itemManager.isAetherionItem(center)) {
                previousTemplate = center;
                previousItem = findMatrixMatch(matrix, center);
            }
        }
        // Last resort: matrix Aetherion piece that matches a recipe ingredient and has the most sockets.
        if (previousItem == null) {
            int bestScore = -1;
            for (ItemStack expected : recipe.getIngredients().values()) {
                if (!itemManager.isAetherionItem(expected)) {
                    continue;
                }
                for (ItemStack slot : matrixOrEmpty(matrix)) {
                    if (!itemManager.isSameAetherionItem(slot, expected)) {
                        continue;
                    }
                    // Boosters first; real gear outranks pure mat items when scores tie.
                    int score = de.aetherion.items.recipe.UpgradePredecessor.score(itemManager, slot);
                    if (score > bestScore) {
                        bestScore = score;
                        previousItem = slot;
                        previousTemplate = expected;
                    }
                }
            }
        }

        // Skill sack upgrade keeps the same sack id so stored counts carry over.
        ItemStack sack = de.aetherion.items.recipe.UpgradePredecessor.keepSackId(result, previousItem);
        if (sack != null) {
            return sack;
        }

        // Stacked crafts still carry boosters when a predecessor is in the grid.
        if (recipe.hasStackedIngredients() && previousItem == null) {
            return result;
        }

        return itemManager.applyUpgradeProgress(result, previousItem, previousTemplate);
    }

    private ItemStack findIngredientById(RecipeDefinition recipe, String itemId) {
        if (recipe == null || itemId == null) {
            return null;
        }
        for (ItemStack expected : recipe.getIngredients().values()) {
            if (itemId.equalsIgnoreCase(itemManager.getItemId(expected))) {
                return expected;
            }
        }
        return null;
    }

    private ItemStack findMatrixById(ItemStack[] matrix, String itemId) {
        if (itemId == null) {
            return null;
        }
        for (ItemStack slot : matrixOrEmpty(matrix)) {
            if (itemId.equalsIgnoreCase(itemManager.getItemId(slot))) {
                return slot;
            }
        }
        return null;
    }

    private ItemStack findMatrixMatch(ItemStack[] matrix, ItemStack expected) {
        for (ItemStack slot : matrixOrEmpty(matrix)) {
            if (itemManager.isSameAetherionItem(slot, expected)) {
                return slot;
            }
        }
        return null;
    }

    private static ItemStack[] matrixOrEmpty(ItemStack[] matrix) {
        return matrix != null ? matrix : new ItemStack[0];
    }
}
