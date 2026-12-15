package de.aetherion.items.menu.dev;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.BoosterLimits;
import de.aetherion.items.manager.ItemManager;
import de.aetherion.items.model.BoosterApplier;
import de.aetherion.items.model.BoosterStats;
import de.aetherion.items.model.BoosterType;
import de.aetherion.items.model.ItemStats;
import de.aetherion.items.model.Rarity;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Items › Boosters › Booster Lab: a piece of gear goes in the well (slot {@link #WELL}), a click on a booster presses
 * it onto the gear at the gear's own rarity (shift: five). The gear comes back when the page closes.
 */
final class DevBoosterLab {

    static final int WELL = 13;
    private static final int INFO = 4;
    /** Booster buttons in rows 2 and 3, the well's column kept clear. */
    private static final int[] SLOTS = {19, 20, 21, 23, 24, 25, 28, 29, 30, 32, 33, 34};

    private final DevMenu menu;

    DevBoosterLab(DevMenu menu) {
        this.menu = menu;
    }

    void draw(Inventory inventory, ItemStack gear) {
        inventory.setItem(INFO, info(gear));
        inventory.setItem(WELL, gear == null ? placeholder() : gear);
        buttons(inventory, gear);
    }

    /** The lab on the book: the well is a seal whether a piece lies on it or not, the boosters sit in pockets. */
    static void look(DevLook.Sheet sheet) {
        sheet.seal(WELL);
        sheet.pockets = true;
    }

    /** True for the lab's own actions; they only work inside the lab's click path ({@link #click}). */
    boolean handles(String action) {
        return action.startsWith("lab-apply:");
    }

    void click(Player player, InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (event.getClickedInventory() == null) {
            return;
        }
        if (event.getClickedInventory() instanceof PlayerInventory) {
            ItemStack clicked = event.getCurrentItem();
            if (!isGear(clicked)) {
                if (clicked != null && !clicked.getType().isAir()) {
                    DevSay.tell(player, "§cOnly Aetherion gear goes in the well.");
                }
                return;
            }
            ItemStack well = gear(top);
            top.setItem(WELL, clicked.clone());
            event.getClickedInventory().setItem(event.getSlot(), well);
            refresh(top);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.4f);
            return;
        }
        int slot = event.getRawSlot();
        if (slot == WELL) {
            ItemStack cursor = player.getItemOnCursor();
            ItemStack well = gear(top);
            if (cursor != null && !cursor.getType().isAir()) {
                if (!isGear(cursor)) {
                    DevSay.tell(player, "§cOnly Aetherion gear goes in the well.");
                    return;
                }
                player.setItemOnCursor(well);
                top.setItem(WELL, cursor);
            } else {
                player.setItemOnCursor(well);
                top.setItem(WELL, placeholder());
            }
            refresh(top);
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        String action = DevItems.actionOf(clicked);
        if (action != null && action.startsWith("lab-apply:")) {
            apply(player, top, action.substring("lab-apply:".length()), event.isShiftClick() ? 5 : 1);
            return;
        }
        menu.handle(player, clicked, slot, event.getClick());
    }

    void returnItem(Player player, Inventory inventory) {
        if (player == null || inventory == null) {
            return;
        }
        ItemStack gear = gear(inventory);
        if (gear == null) {
            return;
        }
        inventory.setItem(WELL, null);
        de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(gear).values());
    }

    private void apply(Player player, Inventory inventory, String rawType, int times) {
        ItemManager items = itemManager();
        ItemStack gear = gear(inventory);
        if (items == null || gear == null) {
            DevSay.tell(player, "§cPut a piece of gear in the well first.");
            return;
        }
        BoosterType type;
        try {
            type = BoosterType.valueOf(rawType);
        } catch (IllegalArgumentException exception) {
            return;
        }
        BoosterApplier.Status status = BoosterApplier.apply(items, gear, type, times);
        inventory.setItem(WELL, gear);
        refresh(inventory);
        switch (status) {
            case APPLIED -> {
                DevSay.tell(player, "§aPressed §f" + type.name() + " §ax" + times + "§a.");
                player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.55f, 1.35f);
                de.aetherion.items.util.QuestProgressHook.noteUsed(player, "APPLY_BOOSTER");
            }
            case FULL -> DevSay.tell(player, "§cThat piece holds " + BoosterLimits.MAX_TOTAL + " boosters already.");
            case NOT_ALLOWED -> DevSay.tell(player, "§cThat booster does not fit this piece.");
            case NO_RARITY, NOT_ITEM -> DevSay.tell(player, "§cThat is no booster-ready Aetherion gear.");
        }
    }

    private void refresh(Inventory inventory) {
        ItemStack gear = gear(inventory);
        inventory.setItem(INFO, info(gear));
        if (gear == null) {
            inventory.setItem(WELL, placeholder());
        }
        buttons(inventory, gear);
    }

    private void buttons(Inventory inventory, ItemStack gear) {
        BoosterType[] types = BoosterType.values();
        for (int i = 0; i < types.length && i < SLOTS.length; i++) {
            inventory.setItem(SLOTS[i], button(types[i], gear));
        }
    }

    private ItemStack info(ItemStack gear) {
        ItemManager items = itemManager();
        if (gear == null || items == null) {
            return DevItems.button(Material.ANVIL, "§dBooster Lab", "lab-info",
                    "§7Click a piece of Aetherion gear in", "§7your inventory, then a booster below.",
                    "§8It uses the piece's rarity. Shift-click: five.");
        }
        Rarity rarity = items.getRarity(gear);
        ItemStats stats = items.getItemStats(gear);
        String name = gear.hasItemMeta() && gear.getItemMeta().hasDisplayName()
                ? gear.getItemMeta().getDisplayName() : gear.getType().name();
        return DevItems.button(Material.ANVIL, "§dBooster Lab", "lab-info",
                "§7Piece §f" + name,
                "§7Rarity §f" + (rarity == null ? "none" : rarity.name()),
                "§7Boosters §f" + stats.getTotalBoosters() + "§7/" + BoosterLimits.MAX_TOTAL);
    }

    private ItemStack button(BoosterType type, ItemStack gear) {
        ItemManager items = itemManager();
        Rarity rarity = gear == null || items == null ? null : items.getRarity(gear);
        String amount = "§8Put a piece in the well first.";
        if (rarity != null) {
            boolean percent = !type.isCore() && (type == BoosterType.GLOWSTONE || type == BoosterType.WHEAT
                    || type == BoosterType.OAK || type == BoosterType.BIRCH);
            double value = type.isCore() ? BoosterStats.getCoreFlat(type, rarity) : BoosterStats.getSpecialStat(type, rarity);
            double share = de.aetherion.items.item.CombatCurve.share(type) * 100.0;
            if (de.aetherion.items.item.CombatCurve.combatOnly(type)) {
                amount = "§7Per booster §a+" + de.aetherion.items.item.ItemLore.formatStat(share) + "% §7of the piece's own";
            } else if (type.isCore()) {
                amount = "§7At this rarity §a+" + de.aetherion.items.item.ItemLore.formatStat(value)
                        + " §7MP/Fortune · §a+" + de.aetherion.items.item.ItemLore.formatStat(share) + "% §7Dmg/Def";
            } else {
                amount = "§7At this rarity §a+" + de.aetherion.items.item.ItemLore.formatStat(value) + (percent ? "%" : "");
            }
        }
        return DevItems.button(icon(type), "§e" + type.name(), "lab-apply:" + type.name(),
                "§7" + BoosterStats.statLabel(type), amount, "§eClick §7+1   §eShift-click §7+5");
    }

    private static Material icon(BoosterType type) {
        return switch (type) {
            case COAL -> Material.COAL;
            case IRON -> Material.IRON_INGOT;
            case GOLD -> Material.GOLD_INGOT;
            case DIAMOND -> Material.DIAMOND;
            case EMERALD -> Material.EMERALD;
            case REDSTONE -> Material.REDSTONE;
            case LAPIS -> Material.LAPIS_LAZULI;
            case GLOWSTONE -> Material.GLOWSTONE_DUST;
            case WHEAT -> Material.WHEAT;
            case CARROT -> Material.CARROT;
            case OAK -> Material.OAK_LOG;
            case BIRCH -> Material.BIRCH_LOG;
        };
    }

    /** The empty well: nothing to see but its seal on the page (no glass), a tooltip that says what goes there. */
    private static ItemStack placeholder() {
        return DevLook.carrier(DevItems.button(Material.PAPER, "§7The well", "lab-well",
                "§7Click a piece of Aetherion gear", "§7in your inventory."));
    }

    private ItemStack gear(Inventory inventory) {
        ItemStack item = inventory.getItem(WELL);
        return isGear(item) ? item : null;
    }

    private boolean isGear(ItemStack item) {
        ItemManager items = itemManager();
        if (items == null || item == null || item.getType().isAir()) {
            return false;
        }
        return items.isAetherionItem(item) && items.getBoosterType(item) == null && items.getRarity(item) != null;
    }

    private static ItemManager itemManager() {
        AetherionItems plugin = AetherionItems.getInstance();
        return plugin == null ? null : plugin.getItemManager();
    }
}
