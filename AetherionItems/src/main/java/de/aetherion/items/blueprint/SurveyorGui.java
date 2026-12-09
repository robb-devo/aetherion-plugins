package de.aetherion.items.blueprint;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.ChromePage;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.item.CustomItem;
import de.aetherion.items.manager.ItemManager;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Surveyor desk — blueprint collection + craft (blueprint → tool).
 *
 * <p>Layout (Robb 2026-12-04: "logischer aufbauen, das wirkt nich so clean"): the collection along the top, and
 * one line that reads left to right underneath: the blueprint goes in, the stamp, the tool comes out, each with
 * its label above it.
 */
public final class SurveyorGui implements Listener {

    public static final String TITLE = "§8Surveyor Desk";
    private static final int CRAFT_LABEL = 20;
    private static final int CRAFT_SLOT = 29;
    private static final int ARROW_IN = 30;
    private static final int CRAFT_BUTTON = 31;
    private static final int ARROW_OUT = 32;
    private static final int RESULT_SLOT = 33;
    private static final int RESULT_LABEL = 24;
    private static final int CLOSE_SLOT = 49;
    /** Six blueprints, three each side of the middle. */
    private static final int[] COLLECTION_SLOTS = {10, 11, 12, 14, 15, 16};

    private final AetherionItems plugin;

    public SurveyorGui(AetherionItems plugin) {
        this.plugin = plugin;
    }

    public static void openFor(Player player) {
        AetherionItems items = AetherionItems.getInstance();
        if (items == null || items.getSurveyorGui() == null) {
            player.sendMessage("§cSurveyor desk is offline.");
            return;
        }
        items.getSurveyorGui().open(player);
    }

    public void open(Player player) {
        if (player == null) {
            return;
        }
        Inventory inventory = Bukkit.createInventory(new Holder(), 54, TITLE);
        fill(inventory);
        drawCollection(inventory, player);
        inventory.setItem(4, header(player));
        inventory.setItem(CRAFT_LABEL, button(Material.PAPER, "§e① Blueprint",
                "§7Put a blueprint in the slot below",
                "§7(or shift-click it from your inventory)."));
        inventory.setItem(CRAFT_SLOT, null);
        inventory.setItem(ARROW_IN, button(Material.ARROW, "§7→"));
        inventory.setItem(CRAFT_BUTTON, button(Material.EMERALD, "§a② Stamp",
                "§7Stamps the blueprint into its tool.",
                "§7The blueprint is used up."));
        inventory.setItem(ARROW_OUT, button(Material.ARROW, "§7→"));
        inventory.setItem(RESULT_LABEL, button(Material.PAPER, "§b③ Your tool",
                "§7Shows here as soon as a blueprint",
                "§7is in the slot."));
        inventory.setItem(RESULT_SLOT, emptyResult());
        inventory.setItem(CLOSE_SLOT, button(Material.BARRIER, "§cClose"));
        // the place the tool comes out of is a pocket like the blueprint's own (Robb 2026-12-04: it was a grey
        // glass pane, "sieht iwie nur wie nen graues feld aus")
        java.util.Map<Integer, ChromePage.Mark> marks = ChromePage.marks(inventory);
        marks.put(CRAFT_SLOT, ChromePage.Mark.POCKET);
        marks.put(RESULT_SLOT, ChromePage.Mark.POCKET);
        ChromePage.open(player, inventory, ChromePage.Theme.FORGE, null, marks);
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.45f, 1.35f);
    }

    private ItemStack header(Player player) {
        BlueprintUnlockService unlocks = plugin.blueprintUnlocks();
        int found = 0;
        for (BlueprintKind kind : BlueprintKind.values()) {
            if (unlocks != null && unlocks.hasCollected(player, kind.id())) {
                found++;
            }
        }
        return button(Material.FILLED_MAP, "§bBlueprint Collection §8(" + found + "/" + BlueprintKind.values().length + ")",
                "§7The row below: every blueprint there is.",
                "§7Grey = not found yet.",
                "§7Ore Trolls drop the pages.");
    }

    private void drawCollection(Inventory inventory, Player player) {
        BlueprintUnlockService unlocks = plugin.blueprintUnlocks();
        CustomItem customItem = plugin.getCustomItem();
        BlueprintKind[] kinds = BlueprintKind.values();
        for (int i = 0; i < COLLECTION_SLOTS.length; i++) {
            int slot = COLLECTION_SLOTS[i];
            if (i >= kinds.length) {
                inventory.setItem(slot, pane());
                continue;
            }
            BlueprintKind kind = kinds[i];
            boolean owned = unlocks != null && unlocks.hasCollected(player, kind.id());
            if (owned && customItem != null) {
                ItemStack shown = kind.createBlueprint(customItem).clone();
                ItemMeta meta = shown.getItemMeta();
                if (meta != null) {
                    List<String> lore = meta.hasLore() && meta.getLore() != null
                            ? new ArrayList<>(meta.getLore())
                            : new ArrayList<>();
                    lore.add("");
                    lore.add("§a✔ Found");
                    meta.setLore(lore);
                    shown.setItemMeta(meta);
                }
                inventory.setItem(slot, shown);
            } else {
                inventory.setItem(slot, button(Material.GRAY_DYE, "§8???",
                        "§7" + kind.display(),
                        "§8Not found yet.",
                        "§7Ore trolls may drop this page."));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        int raw = event.getRawSlot();

        // Allow placing / taking from craft slot only
        if (raw == CRAFT_SLOT) {
            Bukkit.getScheduler().runTask(plugin, () -> refreshPreview(top, player));
            return;
        }
        if (raw >= top.getSize()) {
            // Bottom inventory — allow shift-click into craft if blueprint
            if (event.isShiftClick()) {
                ItemStack current = event.getCurrentItem();
                if (isBlueprint(current) && isEmpty(top.getItem(CRAFT_SLOT))) {
                    event.setCancelled(true);
                    top.setItem(CRAFT_SLOT, current.clone());
                    event.setCurrentItem(null);
                    refreshPreview(top, player);
                    return;
                }
            }
            return;
        }

        event.setCancelled(true);
        if (raw == CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        if (raw == CRAFT_BUTTON) {
            stamp(player, top);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder)) {
            return;
        }
        for (int slot : event.getRawSlots()) {
            if (slot < event.getView().getTopInventory().getSize() && slot != CRAFT_SLOT) {
                event.setCancelled(true);
                return;
            }
        }
        if (event.getWhoClicked() instanceof Player player) {
            Bukkit.getScheduler().runTask(plugin, () ->
                    refreshPreview(event.getView().getTopInventory(), player));
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        // ESC / close must never eat a blueprint — only stamp consumes.
        ItemStack cursor = player.getItemOnCursor();
        if (isBlueprint(cursor)) {
            player.setItemOnCursor(null);
            de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(cursor).values());
        }
        ItemStack leftover = event.getInventory().getItem(CRAFT_SLOT);
        if (leftover != null && !leftover.getType().isAir()) {
            de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(leftover).values());
            event.getInventory().setItem(CRAFT_SLOT, null);
        }
    }

    private void refreshPreview(Inventory top, Player player) {
        ItemStack in = top.getItem(CRAFT_SLOT);
        BlueprintKind kind = kindOf(in);
        if (kind == null || plugin.getCustomItem() == null) {
            top.setItem(RESULT_SLOT, emptyResult());
            return;
        }
        ItemStack preview = kind.createTool(plugin.getCustomItem()).clone();
        ItemMeta meta = preview.getItemMeta();
        if (meta != null) {
            List<String> lore = meta.hasLore() && meta.getLore() != null
                    ? new ArrayList<>(meta.getLore())
                    : new ArrayList<>();
            lore.add("");
            lore.add("§ePreview · stamp to craft");
            meta.setLore(lore);
            preview.setItemMeta(meta);
        }
        top.setItem(RESULT_SLOT, preview);
    }

    private void stamp(Player player, Inventory top) {
        ItemStack in = top.getItem(CRAFT_SLOT);
        BlueprintKind kind = kindOf(in);
        if (kind == null) {
            ActionBarLane.show(player, net.kyori.adventure.text.Component.text(de.aetherion.core.exile.Say.t(player,
                    "Put a blueprint in the slot first", "Leg erst eine Blaupause in das Feld"),
                    net.kyori.adventure.text.format.NamedTextColor.GRAY));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.7f);
            return;
        }
        CustomItem customItem = plugin.getCustomItem();
        if (customItem == null) {
            return;
        }
        // Consume one
        if (in.getAmount() <= 1) {
            top.setItem(CRAFT_SLOT, null);
        } else {
            in.setAmount(in.getAmount() - 1);
        }
        ItemStack tool = kind.createTool(customItem);
        de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(tool).values());
        boolean first = plugin.blueprintUnlocks() != null && !plugin.blueprintUnlocks().hasStampedAny(player);
        if (plugin.blueprintUnlocks() != null) {
            plugin.blueprintUnlocks().markStamped(player, kind.id());
        }
        noteQuestProgress(player);
        drawCollection(top, player);
        top.setItem(4, header(player));
        refreshPreview(top, player);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.25f);
        // one line over the hotbar instead of two in chat (no chat spam)
        String[] best = bestPlace(kind);
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                kind.display() + de.aetherion.core.exile.Say.t(player, " stamped · best on " + best[0],
                        " gestempelt · am besten: " + best[1]),
                net.kyori.adventure.text.format.NamedTextColor.AQUA
        ), 80);
        clearSurveyorHint(player);
        if (first) {
            // the Shabby Mine's last step: the pad on Origin opens with this first tool (2026-12-03: straight away,
            // steel comes after the isle)
            player.sendMessage(de.aetherion.core.exile.Say.t(player,
                    "§bSurveyor §8» §7That's your first tool, a tool of its own next to your pickaxe. The §6Mining pad§7 is open now: §6Old Wick§7 waits on the isle.",
                    "§bSurveyor §8» §7Dein erstes Werkzeug, ein eigenes neben deiner Spitzhacke. Das §6Mining-Pad§7 ist jetzt offen: §6Old Wick§7 wartet auf der Insel."));
            pointMinePad(player);
        }
    }

    /** V4 (strand design): where each blueprint tool pays most, {English, German}. */
    private static String[] bestPlace(BlueprintKind kind) {
        return switch (kind) {
            case VEIN_SIPHON -> new String[] {"the Mining Isle", "die Mining-Insel"};
            case CANOPY_CLEAVER -> new String[] {"the Foraging Isle", "die Foraging-Insel"};
            case BOUNTY_HOE -> new String[] {"the Farming Isle", "die Farming-Insel"};
            case TIDE_LATCH -> new String[] {"the Fishing Isle", "die Fishing-Insel"};
            case WILD_SIGHT -> new String[] {"wherever wild pets roam", "überall, wo wilde Pets streifen"};
            case RESONANCE_SCYTHE -> new String[] {"the Borderlands", "die Borderlands"};
        };
    }

    private static void pointMinePad(Player player) {
        try {
            Class.forName("de.aetherion.quests.ui.SkillRoads")
                    .getMethod("minePadOpened", Player.class)
                    .invoke(null, player);
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
        }
    }

    private static void clearSurveyorHint(Player player) {
        try {
            Class.forName("de.aetherion.quests.ui.QuestHint")
                    .getMethod("clearPending", Player.class)
                    .invoke(null, player);
        } catch (ReflectiveOperationException | NoClassDefFoundError ignored) {
        }
    }

    private void noteQuestProgress(Player player) {
        // Surveyor desk has no quest — collection/stamp only.
    }

    private BlueprintKind kindOf(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return null;
        }
        ItemManager manager = plugin.getItemManager();
        if (manager == null) {
            return null;
        }
        return BlueprintKind.fromItemId(manager.getItemId(stack));
    }

    private boolean isBlueprint(ItemStack stack) {
        return kindOf(stack) != null;
    }

    private static boolean isEmpty(ItemStack stack) {
        return stack == null || stack.getType().isAir();
    }

    /** The empty result pocket: nothing drawn in it (the pack's spacer), but it still says what comes out here. */
    private static ItemStack emptyResult() {
        ItemStack item = ChromePage.spacer();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setHideTooltip(false);
            meta.setDisplayName("§b③ Your tool");
            meta.setLore(List.of("§7Place a blueprint on the left:", "§7its tool shows here."));
            item.setItemMeta(meta);
        }
        return item;
    }

    private void fill(Inventory inventory) {
        ItemStack glass = pane();
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, glass.clone());
        }
    }

    private static ItemStack pane() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            pane.setItemMeta(meta);
        }
        return pane;
    }

    private static ItemStack button(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && lore.length > 0) {
                meta.setLore(List.of(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static final class Holder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
