package de.aetherion.items.listener;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.recipe.GUI.RecipeBookGUI;
import de.aetherion.items.recipe.GUI.RecipeBookLayout;
import de.aetherion.items.recipe.RecipeBookCrafter;
import de.aetherion.items.recipe.RecipeCategory;
import de.aetherion.items.recipe.RecipeDefinition;

import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class RecipeBookListener implements Listener {

    private final RecipeBookGUI recipeBookGUI;
    private final ItemManager itemManager;

    public RecipeBookListener(RecipeBookGUI recipeBookGUI, ItemManager itemManager) {
        this.recipeBookGUI = recipeBookGUI;
        this.itemManager = itemManager;
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        ItemStack item = event.getItem();

        if (item == null || item.getType().isAir()) {
            return;
        }

        if (!"recipe_book".equals(itemManager.getItemId(item))) {
            return;
        }

        event.setCancelled(true);
        recipeBookGUI.open(event.getPlayer());
    }

    /**
     * The green vanilla book (drawn as ours by the pack, gen_vanilla_gui.py) opens the Aetherion recipe book: our
     * recipes are plugin recipes the vanilla book can't list. Same unlock as /recipe.
     */
    @EventHandler
    public void onVanillaBook(PlayerRecipeBookSettingsChangeEvent event) {
        if (!event.isOpen() || event.getRecipeBookType() != PlayerRecipeBookSettingsChangeEvent.RecipeBookType.CRAFTING) {
            return;
        }
        Player player = event.getPlayer();
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            var progress = plugin.progress();
            if (progress != null && !progress.recipeBook(player)) {
                de.aetherion.core.api.ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                        .legacySection().deserialize(progress.hint(player, de.aetherion.items.progress.ProgressionService.Flag.WORKBENCH)), 80);
                return;
            }
            player.closeInventory();
            recipeBookGUI.openCategories(player);
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.0f);
        });
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        if (!(event.getView().getTopInventory().getHolder()
                instanceof RecipeBookGUI.RecipeBookHolder holder)) {
            return;
        }

        event.setCancelled(true);

        if (event.getRawSlot() < 0
                || event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }

        int slot = event.getRawSlot();

        switch (holder.getType()) {
            case CATEGORIES -> handleCategoryClick(player, slot);
            case RECIPE_LIST -> handleRecipeListClick(player, holder, slot);
            case RECIPE_DETAIL -> handleRecipeDetailClick(player, holder, slot, event.isShiftClick());
            case READY -> handleReadyClick(player, holder, slot);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder()
                instanceof RecipeBookGUI.RecipeBookHolder) {
            event.setCancelled(true);
        }
    }

    private void handleCategoryClick(Player player, int slot) {
        if (slot == RecipeBookLayout.BACK_SLOT) {
            de.aetherion.items.util.ManagerNav.openManager(player, de.aetherion.core.api.JournalPage.Chapter.WORKSHOP);
            return;
        }
        if (slot == RecipeBookGUI.READY_SLOT) {
            recipeBookGUI.openReady(player, 1);
            return;
        }

        RecipeCategory[] categories = RecipeCategory.values();

        for (int i = 0; i < RecipeBookLayout.CATEGORY_SLOTS.length && i < categories.length; i++) {
            if (RecipeBookLayout.CATEGORY_SLOTS[i] != slot) {
                continue;
            }

            RecipeCategory category = categories[i];

            if (!recipeBookGUI.isCategoryUnlocked(player, category)) {
                lane(player, "§cThis shelf is still locked.", "§cDieses Regal ist noch gesperrt.");
                return;
            }

            recipeBookGUI.openCategory(player, category);
            return;
        }
    }

    private void handleRecipeListClick(
            Player player,
            RecipeBookGUI.RecipeBookHolder holder,
            int slot
    ) {
        if (slot == RecipeBookLayout.BACK_SLOT) {
            recipeBookGUI.openCategories(player);
            return;
        }

        if (slot == RecipeBookLayout.PREV_PAGE_SLOT && holder.getPage() > 1) {
            recipeBookGUI.openCategory(player, holder.getCategory(), holder.getPage() - 1);
            return;
        }

        if (slot == RecipeBookLayout.NEXT_PAGE_SLOT) {
            recipeBookGUI.openCategory(player, holder.getCategory(), holder.getPage() + 1);
            return;
        }

        RecipeCategory category = holder.getCategory();

        if (category == null) {
            return;
        }

        // Armor: the shelves are tabs in the top row
        if (category == RecipeCategory.ARMOR) {
            int shelfPage = recipeBookGUI.shelfPageAt(player, slot);
            if (shelfPage > 0) {
                if (shelfPage != holder.getPage()) {
                    recipeBookGUI.openCategory(player, category, shelfPage);
                }
                return;
            }
        }

        if (recipeBookGUI.isGearSetCategory(category)) {
            RecipeDefinition armorRecipe = recipeBookGUI.getGearRecipe(player, category, holder.getPage(), slot);
            if (armorRecipe == null) {
                return;
            }
            if (!armorRecipe.isUnlocked(player)) {
                lane(player, "§cThis recipe is still locked: its skill or quest opens it.", "§cDieses Rezept ist noch gesperrt: Sein Skill oder seine Quest schaltet es frei.");
                return;
            }
            recipeBookGUI.openRecipe(player, armorRecipe, holder.getPage());
            return;
        }

        int slotIndex = RecipeBookLayout.recipeIndexFromSlot(slot);

        if (slotIndex < 0) {
            return;
        }

        // Same folded list the GUI drew (known first, one row of silhouettes).
        List<RecipeDefinition> recipes = recipeBookGUI.visibleRecipes(player, category);

        int recipeIndex = slotIndex + (holder.getPage() - 1) * RecipeBookLayout.RECIPE_SLOTS.length;

        if (recipeIndex < 0 || recipeIndex >= recipes.size()) {
            return;
        }

        RecipeDefinition recipe = recipes.get(recipeIndex);
        if (recipe == null) {
            return; // an empty place that fills a page
        }

        if (!recipe.isUnlocked(player)) {
            lane(player, "§cThis recipe is still locked: its skill or quest opens it.", "§cDieses Rezept ist noch gesperrt: Sein Skill oder seine Quest schaltet es frei.");
            return;
        }

        recipeBookGUI.openRecipe(player, recipe, holder.getPage());
    }

    private void handleReadyClick(
            Player player,
            RecipeBookGUI.RecipeBookHolder holder,
            int slot
    ) {
        if (slot == RecipeBookLayout.BACK_SLOT) {
            recipeBookGUI.openCategories(player);
            return;
        }
        if (slot == RecipeBookLayout.PREV_PAGE_SLOT && holder.getPage() > 1) {
            recipeBookGUI.openReady(player, holder.getPage() - 1);
            return;
        }
        if (slot == RecipeBookLayout.NEXT_PAGE_SLOT) {
            recipeBookGUI.openReady(player, holder.getPage() + 1);
            return;
        }
        int slotIndex = RecipeBookLayout.recipeIndexFromSlot(slot);
        if (slotIndex < 0) {
            return;
        }
        List<RecipeDefinition> ready = recipeBookGUI.readyRecipes(player);
        int index = slotIndex + (holder.getPage() - 1) * RecipeBookLayout.RECIPE_SLOTS.length;
        if (index < 0 || index >= ready.size()) {
            return;
        }
        recipeBookGUI.openRecipe(player, ready.get(index), holder.getPage(), true);
    }

    private void handleRecipeDetailClick(
            Player player,
            RecipeBookGUI.RecipeBookHolder holder,
            int slot,
            boolean shift
    ) {
        if (slot == RecipeBookLayout.BACK_SLOT) {
            if (holder.isFromReady()) {
                recipeBookGUI.openReady(player, holder.getPage());
            } else if (holder.getCategory() != null) {
                recipeBookGUI.openCategory(player, holder.getCategory(), holder.getPage());
            } else {
                recipeBookGUI.openCategories(player);
            }
            return;
        }

        if (slot == RecipeBookLayout.INFO_SLOT) {
            tryInstaCraft(player, holder, shift);
            return;
        }

        if (!RecipeBookLayout.isCraftingGridSlot(slot)) {
            return;
        }

        RecipeDefinition currentRecipe = holder.getRecipe();

        if (currentRecipe == null) {
            return;
        }

        ItemStack ingredient = getIngredientAtSlot(currentRecipe, slot);

        if (ingredient == null) {
            return;
        }

        RecipeDefinition ingredientRecipe = findRecipeForItem(ingredient);

        if (ingredientRecipe == null) {
            return;
        }

        if (!ingredientRecipe.isUnlocked(player)) {
            lane(player, "§cThis recipe is still locked: its skill or quest opens it.", "§cDieses Rezept ist noch gesperrt: Sein Skill oder seine Quest schaltet es frei.");
            return;
        }

        recipeBookGUI.openRecipe(player, ingredientRecipe, holder.getPage());
    }

    /** Cap for one Shift click: nobody needs more than a chest row of crafts at once, and it bounds the loop. */
    private static final int MAX_BULK = 576;

    /**
     * Insta Craft. A plain click makes one; with Shift held it makes as many as the ingredients allow (playtest
     * 2026-12-03). Things that do not stack (gear, tools) stop when the bag has no free slot left, so nothing of
     * worth drops to the ground.
     */
    private void tryInstaCraft(Player player, RecipeBookGUI.RecipeBookHolder holder, boolean all) {
        RecipeDefinition recipe = holder.getRecipe();
        if (recipe == null) {
            return;
        }
        if (!recipe.isUnlocked(player)) {
            lane(player, "§cThis recipe is still locked: its skill or quest opens it.", "§cDieses Rezept ist noch gesperrt: Sein Skill oder seine Quest schaltet es frei.");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.7f);
            return;
        }
        if (!RecipeBookCrafter.canCraft(player, recipe, itemManager)) {
            List<String> missing = RecipeBookCrafter.missingIngredients(player, recipe, itemManager);
            String list = String.join("§7, §f", missing.subList(0, Math.min(3, missing.size())));
            lane(player, "§cMissing: §f" + list, "§cEs fehlt noch: §f" + list);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.7f);
            recipeBookGUI.openRecipe(player, recipe, holder.getPage(), holder.isFromReady());
            return;
        }

        ItemStack first = craftOnce(player, recipe);
        if (first == null) {
            lane(player, "§cCould not craft that recipe.", "§cDas Rezept ließ sich nicht bauen.");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.7f);
            recipeBookGUI.openRecipe(player, recipe, holder.getPage(), holder.isFromReady());
            return;
        }
        int made = 1;
        if (all) {
            boolean stacks = first.getMaxStackSize() > 1;
            while (made < MAX_BULK && RecipeBookCrafter.canCraft(player, recipe, itemManager)) {
                if (!stacks && player.getInventory().firstEmpty() < 0) {
                    break;
                }
                if (craftOnce(player, recipe) == null) {
                    break;
                }
                made++;
            }
        }

        // over the hotbar, not in the chat (Robb 2026-12-05: "wenn man was gecraftet hat, kann eig auch ausm chat weg")
        de.aetherion.core.api.ActionBarLane.show(player,
                "§aCrafted §f" + (made > 1 ? made + "x " : "") + displayName(first) + "§a.", 50);
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1.0f, 1.1f);
        player.updateInventory();
        recipeBookGUI.openRecipe(player, recipe, holder.getPage(), holder.isFromReady());
    }

    /** One craft with everything that hangs on it (unlock marks, quest counters); null when it did not work. */
    private ItemStack craftOnce(Player player, RecipeDefinition recipe) {
        ItemStack result = RecipeBookCrafter.craft(player, recipe, itemManager);
        if (result == null) {
            return null;
        }
        ItemStack shown = result.clone();
        // a resource follows its shelf's switch, like anything gathered; the bag's overflow waits in the Stash
        de.aetherion.core.api.Stash.give(player, result);

        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin != null && plugin.recipeUnlocks() != null) {
            if (plugin.recipeUnlocks().markCrafted(player, recipe.getId())) {
                de.aetherion.items.recipe.FirstCraft.reward(player, shown);
            }
            plugin.recipeUnlocks().noteObtained(player, shown);
            if (plugin.getRecipeService() != null) {
                plugin.getRecipeService().discoverFor(player);
            }
        }
        de.aetherion.items.util.QuestProgressHook.noteCrafted(player, recipe.getId(), 1);
        String itemId = itemManager.getItemId(shown);
        if (itemId != null && !itemId.equalsIgnoreCase(recipe.getId())) {
            de.aetherion.items.util.QuestProgressHook.noteCrafted(player, itemId, 1);
        }
        if (plugin != null
                && plugin.getStorageInventory() != null
                && "aetherion_storage".equals(recipe.getId())) {
            plugin.getStorageInventory().grantHubAccess(player);
        }
        return shown;
    }

    private String displayName(ItemStack item) {
        if (item != null && item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return item.getItemMeta().getDisplayName();
        }
        return item == null ? "Item" : item.getType().name().toLowerCase().replace('_', ' ');
    }

    private ItemStack getIngredientAtSlot(RecipeDefinition recipe, int slot) {
        int index = RecipeBookLayout.craftingIndexFromSlot(slot);

        if (index < 0) {
            return null;
        }

        int row = index / 3;
        int column = index % 3;
        List<String> shape = recipe.getShape();

        if (row >= shape.size()) {
            return null;
        }

        String currentRow = shape.get(row);

        if (column >= currentRow.length()) {
            return null;
        }

        char symbol = currentRow.charAt(column);

        if (symbol == ' ' || !recipe.getIngredients().containsKey(symbol)) {
            return null;
        }

        return recipe.getIngredients().get(symbol);
    }

    private RecipeDefinition findRecipeForItem(ItemStack item) {
        String itemId = itemManager.getItemId(item);

        if (itemId == null) {
            return null;
        }

        for (RecipeCategory category : RecipeCategory.values()) {
            for (RecipeDefinition recipe : recipeBookGUI.getRecipes(null, category)) {
                if (itemId.equals(itemManager.getItemId(recipe.getResult()))) {
                    return recipe;
                }
            }
        }

        return null;
    }

    /** A short line over the hotbar in the player's language (these came as English chat lines until 2026-12-08). */
    private static void lane(Player player, String enText, String deText) {
        de.aetherion.core.api.ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                .legacySection().deserialize(de.aetherion.core.exile.Say.t(player, enText, deText)), 70);
    }
}
