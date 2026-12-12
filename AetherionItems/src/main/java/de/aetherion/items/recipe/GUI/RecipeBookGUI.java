package de.aetherion.items.recipe.GUI;

import de.aetherion.items.util.GuiIcons;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.economy.TexturedHeads;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.recipe.AetherMobsUnlockRequirement;
import de.aetherion.items.recipe.RecipeBookCrafter;
import de.aetherion.items.recipe.RecipeCategory;
import de.aetherion.items.recipe.RecipeDefinition;
import de.aetherion.items.recipe.RecipeManager;
import de.aetherion.items.recipe.UnlockRequirement;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class RecipeBookGUI {

    private static final String CATEGORY_TITLE = "§8Aetherion Recipe Book";
    private static final String RECIPE_LIST_TITLE = "§8Aetherion Recipes";
    private static final String RECIPE_DETAIL_TITLE = "§8Recipe Details";

    /** Categories page (a captioned book page): ready to craft, the book itself and where recipes come from. */
    public static final int READY_SLOT = 38;
    public static final int INDEX_HEADER_SLOT = 40;
    public static final int SOURCES_SLOT = 42;
    /** List views: "+N more to discover" sits in the bottom rail. */
    private static final int MORE_SLOT = 49;
    /** Undiscovered silhouettes shown per flat category before the rest fold away. */
    private static final int LOCKED_PREVIEW = 7;

    /**
     * The Armor category's shelves: every skill's armour stands under Armor, one shelf (a page, or more) per skill.
     * The shelves are tabs in the top row, round the header.
     */
    private static final String[] SHELF_NAMES = {"Everyday", "Combat", "Mining", "Farming", "Foraging", "Fishing"};
    private static final String[] SHELF_LINES = {
            "Simple and monster-drop sets, one-off pieces.",
            "Combat sets I-V, Ironhide, Healer.",
            "Mining sets I-V.",
            "Farming sets I-V.",
            "Foraging sets I-V.",
            "Fishing sets I-V, the Diving set."
    };
    private static final Material[] SHELF_ICONS = {
            Material.LEATHER_CHESTPLATE, Material.IRON_SWORD, Material.IRON_PICKAXE,
            Material.IRON_HOE, Material.IRON_AXE, Material.FISHING_ROD
    };
    private static final int[] SHELF_SLOTS = {1, 2, 3, 5, 6, 7};

    private final RecipeManager recipeManager;

    public RecipeBookGUI(RecipeManager recipeManager) {
        this.recipeManager = recipeManager;
    }

    // ------------------------------------------------------------------ the lesson's call ring

    /**
     * What the running lesson wants made here (recipe ids), from the quest service's journal call; empty when
     * nothing. The call ring then leads all the way in (Robb, 2026-12-01: guidance must go on inside menus):
     * the category, the entry (or the page button towards it), and the Insta Craft button.
     */
    static java.util.Set<String> focus(Player player) {
        de.aetherion.core.api.QuestProgressAccess quests = de.aetherion.core.api.AetherServices.quests();
        if (quests == null) {
            return java.util.Set.of();
        }
        try {
            de.aetherion.core.api.QuestProgressAccess.JournalCall call = quests.journalCall(player);
            if (call == null || call.focus() == null || !"RECIPES".equalsIgnoreCase(call.tile())) {
                return java.util.Set.of();
            }
            java.util.Set<String> out = new java.util.HashSet<>();
            for (String id : call.focus().split(",")) {
                if (!id.isBlank()) {
                    out.add(id.trim().toLowerCase(Locale.ROOT));
                }
            }
            return out;
        } catch (LinkageError | RuntimeException ignored) {
            // an older quest service or Core: no ring inside the book
            return java.util.Set.of();
        }
    }

    private static boolean wanted(java.util.Set<String> focus, RecipeDefinition recipe, Player player) {
        return !focus.isEmpty() && recipe != null && recipe.getId() != null
                && focus.contains(recipe.getId().toLowerCase(Locale.ROOT)) && recipe.isUnlocked(player);
    }

    private static int[] slots(List<Integer> list) {
        return list.stream().mapToInt(Integer::intValue).toArray();
    }

    private static ItemStack ring(ItemStack item, boolean on) {
        return on ? de.aetherion.core.api.ChromePage.call(item) : item;
    }

    public void open(Player player) {
        openCategories(player);
    }

    public void openCategories(Player player) {
        syncOwned(player);

        RecipeCategory[] categories = RecipeCategory.values();
        int knownTotal = 0;
        int allTotal = 0;
        int[] known = new int[categories.length];
        int[] total = new int[categories.length];
        for (int i = 0; i < categories.length; i++) {
            for (RecipeDefinition recipe : recipeManager.getRecipesByCategory(categories[i])) {
                total[i]++;
                if (recipe.isUnlocked(player)) {
                    known[i]++;
                }
            }
            knownTotal += known[i];
            allTotal += total[i];
        }
        List<RecipeDefinition> ready = readyRecipes(player);

        // Under every category how much of it you know, faded while it is locked; amber where something is ready.
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        List<de.aetherion.core.api.BookPage.Caption> captions = new ArrayList<>();
        for (int i = 0; i < categories.length && i < RecipeBookLayout.CATEGORY_SLOTS.length; i++) {
            captions.add(new de.aetherion.core.api.BookPage.Caption(RecipeBookLayout.CATEGORY_SLOTS[i],
                    known[i] + "/" + total[i], isCategoryUnlocked(player, categories[i])
                    ? de.aetherion.core.api.BookPage.State.OPEN : de.aetherion.core.api.BookPage.State.LOCKED));
        }
        captions.add(new de.aetherion.core.api.BookPage.Caption(READY_SLOT,
                ready.isEmpty() ? (german ? "nichts" : "none") : ready.size() + (german ? " bereit" : " ready"),
                ready.isEmpty() ? de.aetherion.core.api.BookPage.State.LOCKED : de.aetherion.core.api.BookPage.State.NEXT));
        captions.add(new de.aetherion.core.api.BookPage.Caption(INDEX_HEADER_SLOT, knownTotal + "/" + allTotal,
                de.aetherion.core.api.BookPage.State.OPEN));
        captions.add(new de.aetherion.core.api.BookPage.Caption(SOURCES_SLOT, german ? "Quellen" : "Sources",
                de.aetherion.core.api.BookPage.State.OPEN));
        java.util.Set<String> focus = focus(player);
        List<Integer> called = new ArrayList<>();
        for (int i = 0; i < categories.length && i < RecipeBookLayout.CATEGORY_SLOTS.length; i++) {
            if (!focus.isEmpty() && isCategoryUnlocked(player, categories[i])) {
                for (RecipeDefinition recipe : recipeManager.getRecipesByCategory(categories[i])) {
                    if (wanted(focus, recipe, player)) {
                        called.add(RecipeBookLayout.CATEGORY_SLOTS[i]);
                        break;
                    }
                }
            }
        }
        Inventory inventory = Bukkit.createInventory(
                new RecipeBookHolder(GUIType.CATEGORIES, null, null),
                RecipeBookLayout.SIZE,
                called.isEmpty()
                        ? de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.RECIPES_INDEX, captions)
                        : de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.RECIPES_INDEX,
                        captions, null, null, slots(called))
        );

        fillBackground(inventory);

        inventory.setItem(
                INDEX_HEADER_SLOT,
                createSimpleItem(
                        Material.KNOWLEDGE_BOOK,
                        "§6Aetherion Recipe Book",
                        List.of(
                                "",
                                "§7Known: §f" + knownTotal + "§7/§f" + allTotal + "  " + progressBar(knownTotal, allTotal),
                                "",
                                "§7Choose a category."
                        )
                )
        );

        for (int i = 0; i < categories.length && i < RecipeBookLayout.CATEGORY_SLOTS.length; i++) {
            RecipeCategory category = categories[i];

            inventory.setItem(
                    RecipeBookLayout.CATEGORY_SLOTS[i],
                    ring(createCategoryItem(category, isCategoryUnlocked(player, category), known[i], total[i]),
                            called.contains(RecipeBookLayout.CATEGORY_SLOTS[i]))
            );
        }

        // Early on the book is mostly locks — lead with what you can actually do.
        inventory.setItem(READY_SLOT, readyButton(ready));
        inventory.setItem(SOURCES_SLOT, createSimpleItem(
                Material.WRITABLE_BOOK,
                "§eWhere recipes come from",
                List.of(
                        "",
                        "§7Pages open as you go: skill levels,",
                        "§7bosses, the Surveyor's blueprints,",
                        "§7and things found off the road.",
                        "",
                        "§7Hover a §8???§7 to see its condition."
                )
        ));

        inventory.setItem(
                RecipeBookLayout.BACK_SLOT,
                de.aetherion.items.util.ManagerNav.button(de.aetherion.core.api.JournalPage.Chapter.WORKSHOP)
        );

        player.openInventory(inventory);
        playBookSound(player);
    }

    public void openCategory(Player player, RecipeCategory category) {
        openCategory(player, category, 1);
    }

    public void openCategory(Player player, RecipeCategory category, int page) {
        if (category == null) {
            return;
        }

        syncOwned(player);

        if (!isCategoryUnlocked(player, category)) {
            player.sendMessage("§cThis category is still locked.");
            playFailSound(player);
            return;
        }

        if (category == RecipeCategory.ARMOR
                || category == RecipeCategory.MINING
                || category == RecipeCategory.COMBAT
                || category == RecipeCategory.FARMING
                || category == RecipeCategory.FORAGING
                || category == RecipeCategory.FISHING
                || category == RecipeCategory.AETHER_MOBS) {
            openGearSetCategory(player, category, page);
            return;
        }

        List<RecipeDefinition> recipes = visibleRecipes(player, category);
        int hidden = hiddenLockedCount(player, category);
        int knownHere = 0;
        for (RecipeDefinition recipe : recipes) {
            if (recipe != null && recipe.isUnlocked(player)) {
                knownHere++;
            }
        }

        int pageSize = RecipeBookLayout.RECIPE_SLOTS.length;
        int totalPages = Math.max(1, (int) Math.ceil(recipes.size() / (double) pageSize));
        int currentPage = Math.max(1, Math.min(page, totalPages));

        java.util.Set<String> focus = focus(player);
        List<Integer> called = new ArrayList<>();
        for (int i = 0; i < recipes.size(); i++) {
            if (wanted(focus, recipes.get(i), player)) {
                int on = i / pageSize + 1;
                int slot = on == currentPage ? RecipeBookLayout.RECIPE_SLOTS[i % pageSize]
                        : on < currentPage ? RecipeBookLayout.PREV_PAGE_SLOT : RecipeBookLayout.NEXT_PAGE_SLOT;
                if (!called.contains(slot)) {
                    called.add(slot);
                }
            }
        }

        Inventory inventory = Bukkit.createInventory(
                new RecipeBookHolder(GUIType.RECIPE_LIST, category, null, currentPage),
                RecipeBookLayout.SIZE,
                de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.RECIPES, null,
                        "Recipes · " + category.getDisplayName(), null, called.isEmpty() ? null : slots(called))
        );

        fillBackground(inventory);

        List<String> headerLore = new ArrayList<>();
        headerLore.add("");
        headerLore.add(knownHere == 0
                ? "§8Nothing learned here yet."
                : "§7Known here: §f" + knownHere);
        headerLore.add("§eClick §7to return to categories.");
        if (totalPages > 1) {
            headerLore.add("");
            headerLore.add("§7Page §f" + currentPage + "§7/§f" + totalPages
                    + (category == RecipeCategory.AETHER_MOBS ? (currentPage == 1 ? " §8· Catch Spheres" : " §8· Pet food") : ""));
        }
        inventory.setItem(
                RecipeBookLayout.HEADER_SLOT,
                createCategoryIcon(
                        category,
                        "§6" + category.getIcon() + " " + category.getDisplayName(),
                        headerLore
                )
        );
        if (hidden > 0) {
            inventory.setItem(MORE_SLOT, createSimpleItem(
                    Material.FIREWORK_STAR,
                    "§8+ " + hidden + " more to discover",
                    List.of("", "§7Known recipes sit up front.", "§7The rest stay folded until they matter.")
            ));
        }

        int startIndex = (currentPage - 1) * pageSize;
        int endIndex = Math.min(startIndex + pageSize, recipes.size());

        for (int i = startIndex; i < endIndex; i++) {
            RecipeDefinition recipe = recipes.get(i);
            if (recipe == null) {
                continue; // an empty place that fills a page (petPages)
            }
            inventory.setItem(
                    RecipeBookLayout.RECIPE_SLOTS[i - startIndex],
                    ring(createRecipeItem(recipe, recipe.isUnlocked(player)), wanted(focus, recipe, player))
            );
        }

        inventory.setItem(
                RecipeBookLayout.BACK_SLOT,
                backButton("§7Return to categories")
        );

        if (totalPages > 1 && currentPage > 1) {
            inventory.setItem(
                    RecipeBookLayout.PREV_PAGE_SLOT,
                    ring(pageButton(false, currentPage - 1, totalPages), called.contains(RecipeBookLayout.PREV_PAGE_SLOT))
            );
        }

        if (totalPages > 1 && currentPage < totalPages) {
            inventory.setItem(
                    RecipeBookLayout.NEXT_PAGE_SLOT,
                    ring(pageButton(true, currentPage + 1, totalPages), called.contains(RecipeBookLayout.NEXT_PAGE_SLOT))
            );
        }

        player.openInventory(inventory);
        playBookSound(player);
    }

    private void openGearSetCategory(Player player, RecipeCategory category, int page) {
        List<List<RecipeDefinition>> sets = groupedGearSets(player, category);
        int pageSize = RecipeBookLayout.ARMOR_SETS_PER_PAGE;
        int totalPages = Math.max(1, (int) Math.ceil(sets.size() / (double) pageSize));
        int currentPage = Math.max(1, Math.min(page, totalPages));

        // Armor: its shelves are tabs; the open one wears gold, and a wanted recipe on another shelf rings its tab
        boolean shelved = category == RecipeCategory.ARMOR;
        int[] shelfPages = shelved ? shelfPages(player) : new int[0];
        int openShelf = shelved ? shelfOf(shelfPages, currentPage) : -1;

        java.util.Set<String> focus = focus(player);
        List<Integer> called = new ArrayList<>();
        for (int setIndex = 0; setIndex < sets.size(); setIndex++) {
            List<RecipeDefinition> pieces = sets.get(setIndex);
            for (int piece = 0; piece < pieces.size() && piece < RecipeBookLayout.ARMOR_PIECES; piece++) {
                if (!wanted(focus, pieces.get(piece), player)) {
                    continue;
                }
                int on = setIndex / pageSize + 1;
                int slot = on == currentPage ? RecipeBookLayout.armorSlot(setIndex % pageSize, piece)
                        : on < currentPage ? RecipeBookLayout.PREV_PAGE_SLOT : RecipeBookLayout.NEXT_PAGE_SLOT;
                if (shelved && on != currentPage && shelfOf(shelfPages, on) != openShelf) {
                    slot = SHELF_SLOTS[shelfOf(shelfPages, on)];
                }
                if (!called.contains(slot)) {
                    called.add(slot);
                }
            }
        }

        Inventory inventory = Bukkit.createInventory(
                new RecipeBookHolder(GUIType.RECIPE_LIST, category, null, currentPage),
                RecipeBookLayout.SIZE,
                shelved
                        ? de.aetherion.items.util.ManagerChrome.title(
                                de.aetherion.items.util.ManagerChrome.Page.RECIPES_SHELVES, null,
                                "Recipes · " + category.getDisplayName() + " · " + SHELF_NAMES[openShelf],
                                new int[]{SHELF_SLOTS[openShelf]}, called.isEmpty() ? null : slots(called))
                        : de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.RECIPES,
                                null, "Recipes · " + category.getDisplayName(), null,
                                called.isEmpty() ? null : slots(called))
        );

        fillBackground(inventory);

        if (shelved) {
            for (int shelf = 0; shelf < SHELF_NAMES.length; shelf++) {
                if (shelfPages[shelf] <= 0) {
                    continue;
                }
                boolean open = shelf == openShelf;
                ItemStack tab = createSimpleItem(SHELF_ICONS[shelf], (open ? "§6" : "§e") + SHELF_NAMES[shelf] + " armor",
                        List.of("", "§7" + SHELF_LINES[shelf], "", open ? "§aOpen." : "§7Click to open this shelf."));
                ItemMeta tabMeta = tab.getItemMeta();
                if (tabMeta != null) {
                    de.aetherion.items.util.GuiItems.hideVanilla(tabMeta);
                    tab.setItemMeta(tabMeta);
                }
                inventory.setItem(SHELF_SLOTS[shelf], ring(tab, called.contains(SHELF_SLOTS[shelf])));
            }
        }

        List<String> headerLore = new ArrayList<>(gearCategoryLore(category));
        int knownGear = 0;
        for (RecipeDefinition recipe : recipeManager.getRecipesByCategory(category)) {
            if (recipe.isUnlocked(player)) {
                knownGear++;
            }
        }
        headerLore.add("");
        headerLore.add(knownGear == 0 ? "§8Nothing learned here yet." : "§7Known here: §f" + knownGear);
        if (totalPages > 1) {
            headerLore.add("");
            headerLore.add(shelved
                    ? "§7Shelf: §f" + SHELF_NAMES[openShelf] + " §8(page " + currentPage + "/" + totalPages + ")"
                    : "§7Page §f" + currentPage + "§7/§f" + totalPages);
        }

        inventory.setItem(
                RecipeBookLayout.HEADER_SLOT,
                createSimpleItem(
                        getCategoryMaterial(category),
                        "§6" + category.getIcon() + " " + category.getDisplayName(),
                        headerLore
                )
        );

        int start = (currentPage - 1) * pageSize;
        for (int column = 0; column < RecipeBookLayout.ARMOR_COLUMNS; column++) {
            int setIndex = start + column;
            if (setIndex >= sets.size()) {
                break;
            }
            List<RecipeDefinition> pieces = sets.get(setIndex);
            for (int piece = 0; piece < pieces.size() && piece < RecipeBookLayout.ARMOR_PIECES; piece++) {
                RecipeDefinition recipe = pieces.get(piece);
                if (recipe == null) {
                    continue;
                }
                inventory.setItem(
                        RecipeBookLayout.armorSlot(column, piece),
                        ring(createRecipeItem(recipe, recipe.isUnlocked(player)), wanted(focus, recipe, player))
                );
            }
        }

        inventory.setItem(
                RecipeBookLayout.BACK_SLOT,
                backButton("§7Return to categories")
        );

        if (totalPages > 1 && currentPage > 1) {
            inventory.setItem(
                    RecipeBookLayout.PREV_PAGE_SLOT,
                    ring(pageButton(false, currentPage - 1, totalPages), called.contains(RecipeBookLayout.PREV_PAGE_SLOT))
            );
        }

        if (totalPages > 1 && currentPage < totalPages) {
            inventory.setItem(
                    RecipeBookLayout.NEXT_PAGE_SLOT,
                    ring(pageButton(true, currentPage + 1, totalPages), called.contains(RecipeBookLayout.NEXT_PAGE_SLOT))
            );
        }

        player.openInventory(inventory);
        playBookSound(player);
    }

    public RecipeDefinition getArmorRecipe(Player player, int page, int slot) {
        return getGearRecipe(player, RecipeCategory.ARMOR, page, slot);
    }

    public RecipeDefinition getGearRecipe(Player player, RecipeCategory category, int page, int slot) {
        int column = RecipeBookLayout.armorColumnFromSlot(slot);
        int piece = RecipeBookLayout.armorPieceFromSlot(slot);
        if (column < 0 || piece < 0 || category == null) {
            return null;
        }
        List<List<RecipeDefinition>> sets = groupedGearSets(player, category);
        int setIndex = (Math.max(1, page) - 1) * RecipeBookLayout.ARMOR_SETS_PER_PAGE + column;
        if (setIndex < 0 || setIndex >= sets.size()) {
            return null;
        }
        List<RecipeDefinition> pieces = sets.get(setIndex);
        if (piece >= pieces.size()) {
            return null;
        }
        return pieces.get(piece);
    }

    public boolean isGearSetCategory(RecipeCategory category) {
        return category == RecipeCategory.ARMOR
                || category == RecipeCategory.MINING
                || category == RecipeCategory.COMBAT
                || category == RecipeCategory.FARMING
                || category == RecipeCategory.FORAGING
                || category == RecipeCategory.FISHING
                || category == RecipeCategory.AETHER_MOBS;
    }

    public void openRecipe(Player player, RecipeDefinition recipe) {
        openRecipe(player, recipe, 1);
    }

    public void openRecipe(Player player, RecipeDefinition recipe, int page) {
        openRecipe(player, recipe, page, false);
    }

    public void openRecipe(Player player, RecipeDefinition recipe, int page, boolean fromReady) {
        if (recipe == null) {
            return;
        }

        if (!recipe.isUnlocked(player)) {
            de.aetherion.core.api.ActionBarLane.show(player, net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                    .legacySection().deserialize(de.aetherion.core.exile.Say.t(player, "§cThis recipe is still locked.",
                            "§cDieses Rezept ist noch gesperrt.")), 60);
            playFailSound(player);
            return;
        }

        // the ring ends on Insta Craft even when something is missing: its lines say what (2026-12-09)
        boolean callCraft = wanted(focus(player), recipe, player);
        Inventory inventory = Bukkit.createInventory(
                new RecipeBookHolder(GUIType.RECIPE_DETAIL, recipe.getCategory(), recipe, page, fromReady),
                RecipeBookLayout.SIZE,
                de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.RECIPES_CRAFT, null,
                        "Recipes · " + recipe.getCategory().getDisplayName() + " · " + getDisplayName(recipe.getResult()), null,
                        callCraft ? new int[] {RecipeBookLayout.INFO_SLOT} : null)
        );

        fillBackground(inventory);

        inventory.setItem(
                RecipeBookLayout.HEADER_SLOT,
                createSimpleItem(
                        Material.KNOWLEDGE_BOOK,
                        "§6" + getDisplayName(recipe.getResult()),
                        List.of("", "§7Rarity: §f" + recipe.getRarity().name())
                )
        );

        List<String> shape = recipe.getShape();

        for (int row = 0; row < 3; row++) {
            String currentRow = row < shape.size() ? shape.get(row) : "";

            for (int column = 0; column < 3; column++) {
                int index = row * 3 + column;
                char symbol = column < currentRow.length() ? currentRow.charAt(column) : ' ';

                if (symbol == ' ' || !recipe.getIngredients().containsKey(symbol)) {
                    inventory.setItem(
                            RecipeBookLayout.CRAFTING_GRID_SLOTS[index],
                            GuiIcons.spacer()
                    );
                    continue;
                }

                inventory.setItem(
                        RecipeBookLayout.CRAFTING_GRID_SLOTS[index],
                        createIngredientItem(recipe.getIngredients().get(symbol), symbol)
                );
            }
        }

        inventory.setItem(
                RecipeBookLayout.RESULT_SLOT,
                createResultItem(recipe.getResult())
        );

        inventory.setItem(
                RecipeBookLayout.INFO_SLOT,
                ring(createCraftButton(player, recipe), callCraft)
        );

        inventory.setItem(
                RecipeBookLayout.BACK_SLOT,
                backButton("§7Return to recipes")
        );

        player.openInventory(inventory);
        playBookSound(player);
    }

    public List<RecipeDefinition> getRecipes(Player player, RecipeCategory category) {
        List<RecipeDefinition> recipes = new ArrayList<>(recipeManager.getRecipesByCategory(category));

        if (category == RecipeCategory.ARMOR
                || category == RecipeCategory.MINING
                || category == RecipeCategory.COMBAT
                || category == RecipeCategory.FARMING
                || category == RecipeCategory.FORAGING
                || category == RecipeCategory.FISHING
                || category == RecipeCategory.AETHER_MOBS) {
            recipes.sort(this::compareArmor);
        } else if (category == RecipeCategory.RESOURCES) {
            recipes.sort(this::compareResources);
        }

        return recipes;
    }

    private int compareResources(RecipeDefinition first, RecipeDefinition second) {
        int o1 = resourceOrder(first);
        int o2 = resourceOrder(second);
        if (o1 != o2) {
            return Integer.compare(o1, o2);
        }
        // compressed → compacted → quarry within the same material
        int k1 = resourceKindRank(first);
        int k2 = resourceKindRank(second);
        if (k1 != k2) {
            return Integer.compare(k1, k2);
        }
        return first.getId().compareToIgnoreCase(second.getId());
    }

    private int resourceOrder(RecipeDefinition recipe) {
        if (recipe == null || recipe.getId() == null) {
            return 9999;
        }
        String id = recipe.getId().toLowerCase(Locale.ROOT);
        for (de.aetherion.items.economy.CompressedResource resource
                : de.aetherion.items.economy.CompressedResource.contentOrdered()) {
            String key = resource.key();
            if (id.equals("compressed_" + key)
                    || id.equals("compacted_" + key)
                    || id.equals("quarry_" + key)
                    || id.equals(key + "_quarry")) {
                return resource.displayOrder();
            }
        }
        if (id.contains("quarry_core") || id.contains("compressor") || id.contains("compactor")
                || id.contains("quarry_core_shard")) {
            return 5;
        }
        return 8000;
    }

    private int resourceKindRank(RecipeDefinition recipe) {
        String id = recipe.getId().toLowerCase(Locale.ROOT);
        if (id.startsWith("compressed_")) {
            return 0;
        }
        if (id.startsWith("compacted_")) {
            return 1;
        }
        if (id.startsWith("quarry_") || id.endsWith("_quarry")) {
            return 2;
        }
        return 3;
    }

    /**
     * Flat categories: known recipes first, then one row of undiscovered silhouettes;
     * the rest fold into a "+N more" card. The listener maps clicks through this same list.
     */
    public List<RecipeDefinition> visibleRecipes(Player player, RecipeCategory category) {
        List<RecipeDefinition> all = getRecipes(player, category);
        if (player == null) {
            return all;
        }
        List<RecipeDefinition> known = new ArrayList<>();
        List<RecipeDefinition> locked = new ArrayList<>();
        for (RecipeDefinition recipe : all) {
            (recipe.isUnlocked(player) ? known : locked).add(recipe);
        }
        List<RecipeDefinition> out = new ArrayList<>(known);
        out.addAll(locked.subList(0, Math.min(LOCKED_PREVIEW, locked.size())));
        return category == RecipeCategory.AETHER_MOBS ? petPages(out) : out;
    }

    /**
     * AetherMobs has two pages: the Catch Spheres, then what pets eat. The Pet Biscuit is the first thing a new
     * player bakes for a pet, and finding it means turning the page once, with the page button wearing the call
     * ring (Robb 2026-12-04: "das man die seite umblättern muss dafür ... dann lernt man, das es nich nur 1 seite
     * gibt, so ganz sneaky und intuitiv"). The first page is filled up with empty places (null), so list positions
     * still are page positions.
     */
    private static List<RecipeDefinition> petPages(List<RecipeDefinition> recipes) {
        List<RecipeDefinition> spheres = new ArrayList<>();
        List<RecipeDefinition> food = new ArrayList<>();
        for (RecipeDefinition recipe : recipes) {
            String id = recipe.getId() == null ? "" : recipe.getId().toLowerCase(Locale.ROOT);
            (id.startsWith("catch_sphere") ? spheres : food).add(recipe);
        }
        if (spheres.isEmpty() || food.isEmpty()) {
            return recipes;
        }
        int pageSize = RecipeBookLayout.RECIPE_SLOTS.length;
        List<RecipeDefinition> out = new ArrayList<>(spheres);
        while (out.size() % pageSize != 0) {
            out.add(null);
        }
        out.addAll(food);
        return out;
    }

    private int hiddenLockedCount(Player player, RecipeCategory category) {
        if (player == null) {
            return 0;
        }
        int locked = 0;
        for (RecipeDefinition recipe : recipeManager.getRecipesByCategory(category)) {
            if (!recipe.isUnlocked(player)) {
                locked++;
            }
        }
        return Math.max(0, locked - LOCKED_PREVIEW);
    }

    /** Every known recipe the player's inventory can pay for right now, in book order. */
    public List<RecipeDefinition> readyRecipes(Player player) {
        List<RecipeDefinition> ready = new ArrayList<>();
        if (player == null) {
            return ready;
        }
        ItemManager itemManager = AetherionItems.getInstance() == null
                ? null
                : AetherionItems.getInstance().getItemManager();
        if (itemManager == null) {
            return ready;
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (RecipeCategory category : RecipeCategory.values()) {
            if (!isCategoryUnlocked(player, category)) {
                continue;
            }
            for (RecipeDefinition recipe : getRecipes(player, category)) {
                if (recipe == null || recipe.getId() == null || !seen.add(recipe.getId())) {
                    continue;
                }
                if (recipe.isUnlocked(player) && RecipeBookCrafter.canCraft(player, recipe, itemManager)) {
                    ready.add(recipe);
                }
            }
        }
        return ready;
    }

    public void openReady(Player player, int page) {
        syncOwned(player);
        List<RecipeDefinition> ready = readyRecipes(player);
        int pageSize = RecipeBookLayout.RECIPE_SLOTS.length;
        int totalPages = Math.max(1, (int) Math.ceil(ready.size() / (double) pageSize));
        int currentPage = Math.max(1, Math.min(page, totalPages));

        java.util.Set<String> focus = focus(player);
        List<Integer> called = new ArrayList<>();
        for (int i = 0; i < ready.size(); i++) {
            if (wanted(focus, ready.get(i), player)) {
                int on = i / pageSize + 1;
                int slot = on == currentPage ? RecipeBookLayout.RECIPE_SLOTS[i % pageSize]
                        : on < currentPage ? RecipeBookLayout.PREV_PAGE_SLOT : RecipeBookLayout.NEXT_PAGE_SLOT;
                if (!called.contains(slot)) {
                    called.add(slot);
                }
            }
        }
        Inventory inventory = Bukkit.createInventory(
                new RecipeBookHolder(GUIType.READY, null, null, currentPage),
                RecipeBookLayout.SIZE,
                de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.RECIPES, null,
                        "Recipes · Ready to craft", null, called.isEmpty() ? null : slots(called))
        );
        fillBackground(inventory);

        List<String> headerLore = new ArrayList<>();
        headerLore.add("");
        headerLore.add("§7Everything your bag can make");
        headerLore.add("§7right now. Click one to craft.");
        if (totalPages > 1) {
            headerLore.add("");
            headerLore.add("§7Page §f" + currentPage + "§7/§f" + totalPages);
        }
        inventory.setItem(RecipeBookLayout.HEADER_SLOT,
                createSimpleItem(Material.CRAFTING_TABLE, "§a§lReady to craft", headerLore));

        if (ready.isEmpty()) {
            inventory.setItem(22, createSimpleItem(
                    Material.BUNDLE,
                    "§7Nothing yet — the bag is light",
                    List.of("", "§7Gather a little, then look again.", "§7Known recipes live in the categories.")
            ));
        } else {
            int start = (currentPage - 1) * pageSize;
            int end = Math.min(start + pageSize, ready.size());
            for (int i = start; i < end; i++) {
                inventory.setItem(RecipeBookLayout.RECIPE_SLOTS[i - start],
                        ring(createRecipeItem(ready.get(i), true), wanted(focus, ready.get(i), player)));
            }
        }

        inventory.setItem(RecipeBookLayout.BACK_SLOT,
                backButton("§7Return to categories"));
        if (totalPages > 1 && currentPage > 1) {
            inventory.setItem(RecipeBookLayout.PREV_PAGE_SLOT, ring(pageButton(false, currentPage - 1, totalPages),
                    called.contains(RecipeBookLayout.PREV_PAGE_SLOT)));
        }
        if (totalPages > 1 && currentPage < totalPages) {
            inventory.setItem(RecipeBookLayout.NEXT_PAGE_SLOT, ring(pageButton(true, currentPage + 1, totalPages),
                    called.contains(RecipeBookLayout.NEXT_PAGE_SLOT)));
        }
        player.openInventory(inventory);
        playBookSound(player);
    }

    private ItemStack readyButton(List<RecipeDefinition> ready) {
        List<String> lore = new ArrayList<>();
        lore.add("");
        if (ready.isEmpty()) {
            lore.add("§8Nothing your bag can pay for yet.");
            return createSimpleItem(Material.CRAFTING_TABLE, "§7Ready to craft", lore);
        }
        lore.add("§7You can make §a" + ready.size() + "§7 right now:");
        for (int i = 0; i < ready.size() && i < 3; i++) {
            lore.add("§8· §f" + stripColor(getDisplayName(ready.get(i).getResult())));
        }
        if (ready.size() > 3) {
            lore.add("§8· …");
        }
        lore.add("");
        lore.add("§eClick §7to see them.");
        ItemStack item = createSimpleItem(Material.CRAFTING_TABLE, "§a§lReady to craft", lore);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static String progressBar(int have, int of) {
        int cells = 10;
        int filled = of <= 0 ? 0 : (int) Math.round(cells * (have / (double) of));
        if (have > 0 && filled == 0) {
            filled = 1;
        }
        StringBuilder bar = new StringBuilder("§a");
        for (int i = 0; i < cells; i++) {
            if (i == filled) {
                bar.append("§8");
            }
            bar.append('▮');
        }
        return bar.toString();
    }

    private static String stripColor(String text) {
        return text == null ? "" : text.replaceAll("§.", "");
    }

    public boolean isCategoryUnlocked(Player player, RecipeCategory category) {
        if (category == RecipeCategory.AETHER_MOBS) {
            return new AetherMobsUnlockRequirement().isUnlocked(player);
        }

        return true;
    }

    private static final String[] SET_ORDER = {
            "combat_", "mining_", "farming_", "foraging_", "fishing_",
            "rotten_", "bone_", "webweave_",
            "ironhide_", "healer_",
            "catcher_", "diving_", "catch_sphere"
    };

    private int compareArmor(RecipeDefinition first, RecipeDefinition second) {
        int g1 = armorSetGroup(first);
        int g2 = armorSetGroup(second);
        if (g1 != g2) return Integer.compare(g1, g2);
        int t1 = armorTier(first);
        int t2 = armorTier(second);
        if (t1 != t2) return Integer.compare(t1, t2);
        return Integer.compare(armorSlotOrder(first), armorSlotOrder(second));
    }

    private int armorSetGroup(RecipeDefinition recipe) {
        String id = recipe != null ? recipe.getId().toLowerCase() : "";
        for (int i = 0; i < SET_ORDER.length; i++) {
            if (id.startsWith(SET_ORDER[i])) return i;
        }
        return SET_ORDER.length;
    }

    private int armorTier(RecipeDefinition recipe) {
        String id = recipe != null ? recipe.getId() : "";
        int last = id.lastIndexOf('_');
        if (last > 0 && last < id.length() - 1) {
            String tail = id.substring(last + 1);
            if (tail.length() == 1 && Character.isDigit(tail.charAt(0))) {
                return tail.charAt(0) - '0';
            }
        }
        return 1;
    }

    private int armorSlotOrder(RecipeDefinition recipe) {
        String id = recipe != null ? recipe.getId().toLowerCase() : "";
        if (id.matches("^(mining|farming|foraging|fishing)_sack_t[123]$")) {
            if (id.endsWith("_t1")) return 0;
            if (id.endsWith("_t2")) return 1;
            if (id.endsWith("_t3")) return 2;
            return 3;
        }
        if (id.startsWith("catch_sphere_")) {
            if (id.endsWith("_common")) return 0;
            if (id.endsWith("_rare")) return 1;
            if (id.endsWith("_epic")) return 2;
            return 3;
        }
        if (id.contains("helmet")) return 0;
        if (id.contains("chestplate")) return 1;
        if (id.contains("leggings")) return 2;
        if (id.contains("boots")) return 3;
        if (isSetTool(recipe)) return 4;
        return 5;
    }

    private List<String> gearCategoryLore(RecipeCategory category) {
        if (category == RecipeCategory.AETHER_MOBS) {
            return List.of(
                    "",
                    "§7Catcher set: helmet → boots.",
                    "§7Catch spheres last — common → epic, top to bottom."
            );
        }
        if (category == RecipeCategory.ARMOR) {
            return List.of(
                    "",
                    "§7All armor, one shelf per skill: the tabs above.",
                    "§7Tiers left to right, helmet → boots top to bottom."
            );
        }
        if (category == RecipeCategory.MINING) {
            return List.of(
                    "",
                    "§7Top row: the pickaxe ladder, left to right.",
                    "§7Row 2: compressed and compacted tools.",
                    "§7Row 3: specials · Row 4: sacks and the rest.",
                    "§8The armor stands under Armor, on the Mining shelf."
            );
        }
        if (category == RecipeCategory.MINING || category == RecipeCategory.COMBAT) {
            return List.of(
                    "",
                    "§7" + (category == RecipeCategory.MINING ? "Pickaxes" : "Weapons") + " by tier, top to bottom, column by column.",
                    "§7Skill sacks and specials follow.",
                    "§8The armor stands under Armor, on this skill's shelf."
            );
        }
        return List.of(
                "",
                "§7Set tools by tier, left to right.",
                "§7Skill sacks sit after them — I → III.",
                "§8The armor stands under Armor, on this skill's shelf."
        );
    }

    private List<List<RecipeDefinition>> groupedArmorSets(Player player) {
        return groupedGearSets(player, RecipeCategory.ARMOR);
    }

    /**
     * The Armor category shelf by shelf: each shelf a list of columns (a set = helmet → boots; single pieces and
     * anything past four packed four to a column at the shelf's end).
     */
    private List<List<List<RecipeDefinition>>> armorShelves(Player player) {
        Map<String, List<RecipeDefinition>> grouped = new LinkedHashMap<>();
        for (RecipeDefinition recipe : getRecipes(player, RecipeCategory.ARMOR)) {
            grouped.computeIfAbsent(armorSetKey(recipe), ignored -> new ArrayList<>()).add(recipe);
        }
        List<String> keys = new ArrayList<>(grouped.keySet());
        keys.sort(Comparator.comparingInt(this::setKeyRank));
        int rows = RecipeBookLayout.ARMOR_PIECES;
        List<List<List<RecipeDefinition>>> shelves = new ArrayList<>();
        List<List<RecipeDefinition>> loose = new ArrayList<>();
        for (int i = 0; i < SHELF_NAMES.length; i++) {
            shelves.add(new ArrayList<>());
            loose.add(new ArrayList<>());
        }
        for (String key : keys) {
            List<RecipeDefinition> pieces = new ArrayList<>(grouped.get(key));
            pieces.sort(Comparator.comparingInt(this::armorSlotOrder));
            int shelf = armorShelf(key);
            if (pieces.size() < 2) {
                loose.get(shelf).addAll(pieces);
                continue;
            }
            if (pieces.size() > rows) {
                loose.get(shelf).addAll(pieces.subList(rows, pieces.size()));
                pieces = new ArrayList<>(pieces.subList(0, rows));
            }
            shelves.get(shelf).add(pieces);
        }
        for (int i = 0; i < SHELF_NAMES.length; i++) {
            shelves.get(i).addAll(pack(loose.get(i), rows));
        }
        return shelves;
    }

    private static int armorShelf(String key) {
        if (key == null) {
            return 0;
        }
        if (key.startsWith("combat_") || key.equals("ironhide") || key.equals("healer")) {
            return 1;
        }
        if (key.startsWith("mining_")) {
            return 2;
        }
        if (key.startsWith("farming_")) {
            return 3;
        }
        if (key.startsWith("foraging_")) {
            return 4;
        }
        if (key.startsWith("fishing_") || key.equals("diving")) {
            return 5;
        }
        return 0;
    }

    /** The first page of every Armor shelf (1-based), 0 where a shelf is empty. Every shelf starts a page. */
    private int[] shelfPages(Player player) {
        int perPage = RecipeBookLayout.ARMOR_SETS_PER_PAGE;
        int[] pages = new int[SHELF_NAMES.length];
        int columns = 0;
        List<List<List<RecipeDefinition>>> shelves = armorShelves(player);
        for (int i = 0; i < pages.length; i++) {
            if (shelves.get(i).isEmpty()) {
                continue;
            }
            columns = (columns + perPage - 1) / perPage * perPage;
            pages[i] = columns / perPage + 1;
            columns += shelves.get(i).size();
        }
        return pages;
    }

    /** The shelf a page belongs to: the last shelf that starts on or before it. */
    private static int shelfOf(int[] shelfPages, int page) {
        int found = 0;
        for (int i = 0; i < shelfPages.length; i++) {
            if (shelfPages[i] > 0 && shelfPages[i] <= page) {
                found = i;
            }
        }
        return found;
    }

    /** The page a click on an Armor shelf tab leads to; 0 when the slot is no tab (or the shelf is empty). */
    public int shelfPageAt(Player player, int slot) {
        for (int i = 0; i < SHELF_SLOTS.length; i++) {
            if (SHELF_SLOTS[i] == slot) {
                return shelfPages(player)[i];
            }
        }
        return 0;
    }

    private List<List<RecipeDefinition>> groupedGearSets(Player player, RecipeCategory category) {
        if (category == RecipeCategory.ARMOR) {
            int perPage = RecipeBookLayout.ARMOR_SETS_PER_PAGE;
            List<List<RecipeDefinition>> columns = new ArrayList<>();
            for (List<List<RecipeDefinition>> shelf : armorShelves(player)) {
                if (shelf.isEmpty()) {
                    continue;
                }
                while (columns.size() % perPage != 0) {
                    columns.add(List.of());
                }
                columns.addAll(shelf);
            }
            return columns;
        }
        Map<String, List<RecipeDefinition>> grouped = new LinkedHashMap<>();
        Map<String, List<RecipeDefinition>> toolsBySet = new LinkedHashMap<>();
        List<RecipeDefinition> orphanTools = new ArrayList<>();
        List<RecipeDefinition> recipes = new ArrayList<>(getRecipes(player, category));

        for (RecipeDefinition recipe : recipes) {
            if (isSetTool(recipe)) {
                continue;
            }
            grouped.computeIfAbsent(armorSetKey(recipe), ignored -> new ArrayList<>()).add(recipe);
        }
        for (RecipeDefinition recipe : recipes) {
            if (!isSetTool(recipe)) {
                continue;
            }
            String key = armorSetKey(recipe);
            if (grouped.containsKey(key) || looksLikeTieredSetKey(key)) {
                toolsBySet.computeIfAbsent(key, ignored -> new ArrayList<>()).add(recipe);
            } else {
                orphanTools.add(recipe);
            }
        }

        List<String> keys = new ArrayList<>(grouped.keySet());
        for (String key : toolsBySet.keySet()) {
            if (!keys.contains(key)) {
                keys.add(key);
            }
        }
        keys.sort(Comparator.comparingInt(this::setKeyRank));

        if (category == RecipeCategory.MINING) {
            return miningRows(recipes);
        }
        if (category == RecipeCategory.COMBAT) {
            return groupedTierPairsThenSpecials(grouped, toolsBySet, orphanTools, keys);
        }

        List<List<RecipeDefinition>> sets = new ArrayList<>();
        for (String key : keys) {
            List<RecipeDefinition> pieces = grouped.getOrDefault(key, List.of());
            if (!pieces.isEmpty()) {
                List<RecipeDefinition> sorted = new ArrayList<>(pieces);
                sorted.sort(Comparator.comparingInt(this::armorSlotOrder));
                if (sorted.size() > RecipeBookLayout.ARMOR_PIECES) {
                    sorted = new ArrayList<>(sorted.subList(0, RecipeBookLayout.ARMOR_PIECES));
                }
                sets.add(sorted);
            }
            List<RecipeDefinition> tools = new ArrayList<>(toolsBySet.getOrDefault(key, List.of()));
            tools.sort(this::compareArmor);
            for (RecipeDefinition tool : tools) {
                sets.add(List.of(tool));
            }
        }
        orphanTools.sort(this::compareArmor);
        for (RecipeDefinition tool : orphanTools) {
            sets.add(List.of(tool));
        }
        return sets;
    }

    /**
     * Mining / Combat, the Farming way: each tier is its armour column (helmet → boots) with the
     * tier's tool in the next column, level with the helmet; more tools of the same tier stack
     * under it. A tier never splits across pages. Everything else (orphan tools, specials,
     * upgrade stones) packs four to a column right after the last tier — rows, not pages.
     * <p>
     * Each returned list is one column (index = row); {@link #getGearRecipe} reads the same list.
     */
    private List<List<RecipeDefinition>> groupedTierPairsThenSpecials(
            Map<String, List<RecipeDefinition>> grouped,
            Map<String, List<RecipeDefinition>> toolsBySet,
            List<RecipeDefinition> orphanTools,
            List<String> keys
    ) {
        int perPage = RecipeBookLayout.ARMOR_SETS_PER_PAGE;
        int rows = RecipeBookLayout.ARMOR_PIECES;
        List<List<RecipeDefinition>> columns = new ArrayList<>();
        List<RecipeDefinition> looseTools = new ArrayList<>();
        List<RecipeDefinition> specials = new ArrayList<>();

        for (String key : keys) {
            List<RecipeDefinition> pieces = new ArrayList<>(grouped.getOrDefault(key, List.of()));
            pieces.sort(Comparator.comparingInt(this::armorSlotOrder));
            List<RecipeDefinition> setTools = new ArrayList<>(toolsBySet.getOrDefault(key, List.of()));
            setTools.sort(this::compareArmor);
            boolean armorSet = pieces.stream().anyMatch(this::isArmorPiece);
            if (!armorSet) {
                // No armour tier to sit beside (e.g. a lone tiered tool): it joins the tools.
                looseTools.addAll(setTools);
                specials.addAll(pieces);
                continue;
            }
            List<RecipeDefinition> armor = new ArrayList<>();
            List<RecipeDefinition> beside = new ArrayList<>(setTools);
            for (RecipeDefinition piece : pieces) {
                if (armor.size() < rows && isArmorPiece(piece)) {
                    armor.add(piece);
                } else {
                    beside.add(piece);
                }
            }
            int width = 1 + (beside.isEmpty() ? 0 : (beside.size() + rows - 1) / rows);
            int used = columns.size() % perPage;
            if (used > 0 && used + width > perPage) {
                while (columns.size() % perPage != 0) {
                    columns.add(List.of());
                }
            }
            columns.add(armor);
            columns.addAll(pack(beside, rows));
        }

        orphanTools.sort(this::compareArmor);
        for (RecipeDefinition tool : orphanTools) {
            (isSetTool(tool) ? looseTools : specials).add(tool);
        }
        List<RecipeDefinition> loose = new ArrayList<>(looseTools);
        loose.addAll(specials);
        columns.addAll(pack(loose, rows));
        return columns;
    }

    /**
     * Mining (Robb 2026-12-04: "spitzhacken ... mal bitte clean sortieren"): one family per row, read left to right.
     * Row 1 the pickaxe ladder (Simple, Mining Pickaxe, 2 to 5), row 2 the compressed and compacted tools, row 3 the
     * other specials, row 4 the sacks and anything else (armour pieces never reach here, they stand under Armor).
     * A row longer than a page goes on on the next page, in the same row. Empty cells are null.
     */
    private List<List<RecipeDefinition>> miningRows(List<RecipeDefinition> recipes) {
        List<List<RecipeDefinition>> rows = new ArrayList<>();
        for (int i = 0; i < RecipeBookLayout.ARMOR_PIECES; i++) {
            rows.add(new ArrayList<>());
        }
        List<String> pressed = List.of("compressed_stone", "compacted_cobble", "compacted_iron", "compacted_gold",
                "compacted_diamond");
        for (RecipeDefinition recipe : recipes) {
            if (recipe == null || recipe.getId() == null || isArmorPiece(recipe)) {
                continue;
            }
            String id = recipe.getId().toLowerCase(java.util.Locale.ROOT);
            int row;
            if (id.equals("simple_pickaxe") || id.matches("^mining_pickaxe(_\\d)?$")) {
                row = 0;
            } else if (id.startsWith("compressed_") || id.startsWith("compacted_")) {
                row = 1;
            } else if (isSetTool(recipe)) {
                row = 2;
            } else {
                row = 3;
            }
            rows.get(row).add(recipe);
        }
        rows.get(0).sort(Comparator.comparingInt(r -> r.getId().equals("simple_pickaxe") ? 0 : armorTier(r)));
        rows.get(1).sort(Comparator.comparingInt(r -> {
            String id = r.getId().toLowerCase(java.util.Locale.ROOT);
            for (int i = 0; i < pressed.size(); i++) {
                if (id.startsWith(pressed.get(i))) {
                    return i;
                }
            }
            return pressed.size();
        }));
        rows.get(2).sort(this::compareArmor);
        rows.get(3).sort(this::compareArmor);
        int width = 0;
        for (List<RecipeDefinition> row : rows) {
            width = Math.max(width, row.size());
        }
        List<List<RecipeDefinition>> columns = new ArrayList<>();
        for (int c = 0; c < width; c++) {
            List<RecipeDefinition> column = new ArrayList<>();
            for (List<RecipeDefinition> row : rows) {
                column.add(c < row.size() ? row.get(c) : null);
            }
            while (!column.isEmpty() && column.get(column.size() - 1) == null) {
                column.remove(column.size() - 1);
            }
            columns.add(column);
        }
        return columns;
    }

    /** Fill columns top to bottom, {@code rows} at a time. */
    private static List<List<RecipeDefinition>> pack(List<RecipeDefinition> items, int rows) {
        List<List<RecipeDefinition>> out = new ArrayList<>();
        for (int i = 0; i < items.size(); i += rows) {
            out.add(new ArrayList<>(items.subList(i, Math.min(items.size(), i + rows))));
        }
        return out;
    }

    private boolean isArmorPiece(RecipeDefinition recipe) {
        if (recipe == null || recipe.getId() == null) {
            return false;
        }
        String id = recipe.getId().toLowerCase();
        return id.contains("helmet")
                || id.contains("chestplate")
                || id.contains("leggings")
                || id.contains("boots");
    }

    private static boolean looksLikeTieredSetKey(String key) {
        return key != null && key.matches("^(combat|mining|farming|foraging|fishing|catcher)_\\d+$");
    }

    private boolean isSetTool(RecipeDefinition recipe) {
        if (recipe == null || recipe.getId() == null) {
            return false;
        }
        String id = recipe.getId().toLowerCase();
        return id.contains("_hoe")
                || id.contains("_axe")
                || id.contains("_rod")
                || id.contains("_pickaxe")
                || id.contains("_sword")
                || id.contains("_gaff");
    }

    private String armorSetKey(RecipeDefinition recipe) {
        String id = recipe != null ? recipe.getId().toLowerCase() : "unknown";
        int tier = armorTier(recipe);
        if (id.matches("^(mining|farming|foraging|fishing)_sack_t[123]$")) {
            return id.replaceAll("_t[123]$", "_sacks");
        }
        if (id.startsWith("combat_")) {
            return "combat_" + tier;
        }
        if (id.startsWith("mining_")) {
            return "mining_" + tier;
        }
        if (id.startsWith("farming_")) {
            return "farming_" + tier;
        }
        if (id.startsWith("foraging_")) {
            return "foraging_" + tier;
        }
        if (id.startsWith("fishing_")) {
            return "fishing_" + tier;
        }
        if (id.startsWith("catch_sphere_")) {
            return "catch_sphere";
        }
        if (id.startsWith("catcher_")) {
            return "catcher_" + tier;
        }
        if (id.startsWith("diving_")) {
            return "diving";
        }
        if (id.startsWith("simple_") && isArmorPiece(recipe)) {
            return "simple";
        }
        if (id.startsWith("rotten_")) {
            return "rotten";
        }
        if (id.startsWith("bone_")) {
            return "bone";
        }
        if (id.startsWith("webweave_")) {
            return "webweave";
        }
        if (id.startsWith("ironhide_")) {
            return "ironhide";
        }
        if (id.equals("compressed_oak_chestplate") || id.equals("redstone_infused_boots")
                || id.equals("compacted_diamond_chestplate") || id.equals("emerald_crown")) {
            return id;
        }
        if (id.startsWith("healer_")) {
            return "healer";
        }
        if (id.startsWith("aetherion_")) {
            return "aetherion";
        }
        return id;
    }

    private int setKeyRank(String key) {
        String[] order = {
                "combat_1", "combat_2", "combat_3", "combat_4", "combat_5",
                "ironhide", "healer",
                "mining_1", "mining_2", "mining_3", "mining_4", "mining_5", "mining_sacks",
                "farming_1", "farming_2", "farming_3", "farming_4", "farming_5", "farming_sacks",
                "foraging_1", "foraging_2", "foraging_3", "foraging_4", "foraging_5", "foraging_sacks",
                "fishing_1", "fishing_2", "fishing_3", "fishing_4", "fishing_5", "fishing_sacks",
                "diving",
                "catcher_1", "catcher_2", "catcher_3",
                "catch_sphere",
                "simple", "rotten", "bone", "webweave", "aetherion"
        };
        for (int i = 0; i < order.length; i++) {
            if (order[i].equals(key)) {
                return i;
            }
        }
        return order.length;
    }

    private ItemStack createCategoryItem(RecipeCategory category, boolean unlocked, int known, int total) {
        if (!unlocked) {
            UnlockRequirement requirement = new AetherMobsUnlockRequirement();
            List<String> lore = new ArrayList<>();
            lore.add("");
            lore.add("§c§lLOCKED");
            lore.add("");

            String unlockText = requirement.getDisplayText();

            if (unlockText != null && !unlockText.isBlank()) {
                lore.add("§7" + unlockText);
            } else {
                lore.add("§7This category is");
                lore.add("§7not available yet.");
            }

            lore.add("");
            lore.add("§8Unlock through progression.");

            return createSimpleItem(
                    Material.BARRIER,
                    "§c§l" + category.getIcon() + " " + category.getDisplayName(),
                    lore
            );
        }

        if (known == 0) {
            // Nothing learned yet: quieter name, honest lore — still clickable to peek.
            return createCategoryIcon(
                    category,
                    "§7" + category.getIcon() + " " + category.getDisplayName(),
                    List.of("", "§8Nothing learned here yet.", "§8" + total + " to discover.", "", "§7Click to peek.")
            );
        }
        return createCategoryIcon(
                category,
                "§6" + category.getIcon() + " " + category.getDisplayName(),
                List.of("", "§a" + known + " §7known §8· " + Math.max(0, total - known) + " to discover", "",
                        "§7Click to view recipes.")
        );
    }

    private ItemStack createCategoryIcon(RecipeCategory category, String name, List<String> lore) {
        if (category == RecipeCategory.RESOURCES) {
            // Packed cobble crate head — reads as "resources" without a blank player skull.
            ItemStack icon = TexturedHeads.hashed("09b6af55f2f3bbd5b23387f43b7c4a84676b86b2892f8f4cc0a9f81377c79");
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(name);
                meta.setLore(lore);
                icon.setItemMeta(meta);
            }
            return icon;
        }
        return createSimpleItem(getCategoryMaterial(category), name, lore);
    }

    private ItemStack createRecipeItem(RecipeDefinition recipe, boolean unlocked) {
        if (!unlocked) {
            List<String> lore = new ArrayList<>();
            lore.add("");
            lore.add("§7§lUNDISCOVERED");
            lore.add("");

            String unlockText = recipe.getUnlockDisplayText();

            if (unlockText != null && !unlockText.isBlank()) {
                lore.add("§7" + unlockText);
            }

            lore.add("");
            lore.add("§8Not learned yet.");

            // A silhouette, not a stop sign — locked is "later", not "wrong".
            return createSimpleItem(Material.FIREWORK_STAR, "§8???", lore);
        }

        ItemStack result = recipe.getResult();
        ItemStack displayItem = result.clone();
        ItemMeta meta = displayItem.getItemMeta();

        if (meta != null) {
            meta.setDisplayName("§6" + getDisplayName(result));
            meta.setLore(List.of("", "§7Rarity: §f" + recipe.getRarity().name(), "", "§eClick to view recipe."));
            displayItem.setItemMeta(meta);
        }

        return displayItem;
    }

    private ItemStack createIngredientItem(ItemStack ingredient, char symbol) {
        if (ingredient == null) {
            return createSimpleItem(
                    Material.BARRIER,
                    "§cUnknown Ingredient",
                    List.of("§7Symbol: §f" + symbol)
            );
        }

        ItemStack item = ingredient.clone();
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            String displayName = meta.hasDisplayName()
                    ? meta.getDisplayName()
                    : "§f" + formatMaterialName(ingredient.getType());

            meta.setDisplayName(displayName);
            meta.setLore(List.of("§7Symbol: §f" + symbol));
            item.setItemMeta(meta);
        }

        return item;
    }

    private ItemStack createResultItem(ItemStack result) {
        ItemStack item = result.clone();
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.add("");
            lore.add("§a§lCRAFTING RESULT");
            meta.setLore(lore);
            item.setItemMeta(meta);
        }

        return item;
    }

    private ItemStack createCraftButton(Player player, RecipeDefinition recipe) {
        ItemManager itemManager = AetherionItems.getInstance() == null
                ? null
                : AetherionItems.getInstance().getItemManager();
        boolean ready = RecipeBookCrafter.canCraft(player, recipe, itemManager);
        List<String> lore = new ArrayList<>();
        lore.add("");
        if (ready) {
            lore.add(de.aetherion.core.exile.Say.t(player, "§7You have all ingredients.", "§7Du hast alle Zutaten."));
            lore.add(de.aetherion.core.exile.Say.t(player, "§aClick §7to craft one now.", "§aKlick §7baut eins sofort."));
            // the bulk craft stood only in the small print (2026-12-06: "man muss Shift drücken"): its own line, keyed
            lore.add(de.aetherion.core.exile.Say.t(player, "§eShift §7+ §aClick §7crafts as many as you can.",
                    "§eShift §7+ §aKlick §7baut so viele, wie deine Zutaten reichen."));
            return createSimpleItem(Material.CRAFTING_TABLE, "§a§lInsta Craft", lore);
        }

        lore.add(de.aetherion.core.exile.Say.t(player, "§7Missing ingredients:", "§7Es fehlen noch:"));
        List<String> missing = RecipeBookCrafter.missingIngredients(player, recipe, itemManager);
        if (missing.isEmpty()) {
            lore.add("§8?");
        } else {
            int shown = 0;
            for (String line : missing) {
                lore.add("§c- " + line);
                shown++;
                if (shown >= 6) {
                    lore.add("§8...");
                    break;
                }
            }
        }
        lore.add("");
        lore.add(de.aetherion.core.exile.Say.t(player, "§8Gather the materials first.", "§8Sammle zuerst die Zutaten."));
        return createSimpleItem(Material.BARRIER, "§c§lInsta Craft", lore);
    }

    private void syncOwned(Player player) {
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin != null && plugin.recipeUnlocks() != null) {
            plugin.recipeUnlocks().syncOwnedRecipes(player);
        }
    }

    private ItemStack backButton(String lore) {
        return GuiIcons.icon(createSimpleItem(Material.ARROW, "§eBack", List.of(lore)), GuiIcons.BACK);
    }

    private ItemStack pageButton(boolean next, int page, int totalPages) {
        return GuiIcons.icon(createSimpleItem(Material.ARROW, next ? "§eNext Page" : "§ePrevious Page",
                List.of("", "§7Page " + page + " / " + totalPages)), next ? GuiIcons.NEXT : GuiIcons.PREV);
    }

    private ItemStack createSimpleItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        if (meta != null) {
            meta.setDisplayName(name);

            if (lore != null && !lore.isEmpty()) {
                meta.setLore(lore);
            }

            item.setItemMeta(meta);
        }

        return item;
    }

    private void fillBackground(Inventory inventory) {
        // The RECIPES chrome draws the panel and wells, so every free slot gets an invisible spacer.
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, GuiIcons.spacer());
        }
    }

    private Material getCategoryMaterial(RecipeCategory category) {
        return switch (category) {
            case MINING -> Material.IRON_PICKAXE;
            case RESOURCES -> Material.NETHERITE_BLOCK;
            case COMBAT -> Material.IRON_SWORD;
            case ARMOR -> Material.IRON_CHESTPLATE;
            case FARMING -> Material.IRON_HOE;
            case FORAGING -> Material.IRON_AXE;
            case FISHING -> Material.FISHING_ROD;
            case BOOSTERS -> Material.DIAMOND_BLOCK;
            case CHARMS -> Material.AMETHYST_SHARD;
            case AETHER_MOBS -> Material.LEAD;
        };
    }

    private String getDisplayName(ItemStack item) {
        if (item != null && item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return item.getItemMeta().getDisplayName();
        }

        return formatMaterialName(item != null ? item.getType() : Material.AIR);
    }

    private String formatMaterialName(Material material) {
        String[] parts = material.name().toLowerCase().split("_");
        StringBuilder result = new StringBuilder();

        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }

            if (result.length() > 0) {
                result.append(" ");
            }

            result.append(Character.toUpperCase(part.charAt(0)));

            if (part.length() > 1) {
                result.append(part.substring(1));
            }
        }

        return result.toString();
    }

    private void playBookSound(Player player) {
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 1.0f);
    }

    private void playFailSound(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.7f);
    }

    public enum GUIType {
        CATEGORIES,
        RECIPE_LIST,
        RECIPE_DETAIL,
        /** "Ready to craft" — every known recipe the bag can pay for right now. */
        READY
    }

    public static class RecipeBookHolder implements InventoryHolder {

        private final GUIType type;
        private final RecipeCategory category;
        private final RecipeDefinition recipe;
        private final int page;
        private final boolean fromReady;

        public RecipeBookHolder(GUIType type, RecipeCategory category, RecipeDefinition recipe) {
            this(type, category, recipe, 1);
        }

        public RecipeBookHolder(GUIType type, RecipeCategory category, RecipeDefinition recipe, int page) {
            this(type, category, recipe, page, false);
        }

        public RecipeBookHolder(GUIType type, RecipeCategory category, RecipeDefinition recipe, int page, boolean fromReady) {
            this.type = type;
            this.category = category;
            this.recipe = recipe;
            this.page = Math.max(1, page);
            this.fromReady = fromReady;
        }

        /** Detail opened from the Ready list — Back returns there. */
        public boolean isFromReady() {
            return fromReady;
        }

        public GUIType getType() {
            return type;
        }

        public RecipeCategory getCategory() {
            return category;
        }

        public RecipeDefinition getRecipe() {
            return recipe;
        }

        public int getPage() {
            return page;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
