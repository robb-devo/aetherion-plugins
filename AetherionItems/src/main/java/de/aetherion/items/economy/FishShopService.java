package de.aetherion.items.economy;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.api.ChromePage;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.item.CustomItem;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Dock stall after Dock Pass — T1 fishing rod + armor. No raw fish (infinite buy was broken).
 */
public final class FishShopService implements Listener {

    public static final String TITLE = "§8Fishmonger";
    private static final int[] BUY_SLOTS = {10, 11, 12, 14, 15};
    private static final int CLOSE_SLOT = 22;
    private static final int INFO_SLOT = 4;

    private final CoinService coins;
    private final CustomItem items;

    public FishShopService(CoinService coins, CustomItem items) {
        this.coins = coins;
        this.items = items;
    }

    public void open(Player player) {
        if (player == null) {
            return;
        }
        Inventory inventory = Bukkit.createInventory(new Holder(), 27, t(player, TITLE, "§8Fischhändler"));
        fill(inventory);
        stock(inventory, player);
        inventory.setItem(INFO_SLOT, info(player));
        inventory.setItem(CLOSE_SLOT, button(Material.BARRIER, t(player, "§cClose", "§cSchließen")));
        ChromePage.open(player, inventory, ChromePage.Theme.FISH);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.55f, 1.15f);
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
        if (raw < 0) {
            return;
        }
        if (raw >= top.getSize()) {
            return;
        }
        event.setCancelled(true);
        if (raw == CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        Offer offer = offerAt(raw);
        if (offer == null) {
            return;
        }
        if (!coins.take(player, offer.price)) {
            de.aetherion.core.api.ActionBarLane.show(player, t(player, "§cNeed §f" + format(offer.price) + " coins§c.",
                    "§cDu brauchst §f" + format(offer.price) + " Münzen§c."));
            return;
        }
        ItemStack bought = offer.create.get();
        de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(bought).values());
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.2f);
        Spoken.line(player, t(player, "§bFishmonger", "§bFischhändler") + " §8» §7" + offer.label + " §8· §c-" + format(offer.price)
                + t(player, " coins", " Münzen"));
        stock(top, player);
        top.setItem(INFO_SLOT, info(player));
    }

    private ItemStack info(Player player) {
        return button(Material.LEATHER_CHESTPLATE, t(player, "§bDock Stock", "§bHafenstand"),
                t(player, "§7T1 fishing kit: rod and armour.", "§7T1-Angelausrüstung: Angel und Rüstung."),
                t(player, "§7No fish. Catch your own.", "§7Keine Fische. Fang deine eigenen."),
                t(player, "§7Balance: §e", "§7Guthaben: §e") + format(coins.get(player)) + t(player, " coins", " Münzen"));
    }

    private static String t(Player player, String en, String german) {
        return de.aetherion.core.api.AetherServices.german(player) ? german : en;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    private void stock(Inventory inventory, Player player) {
        Offer[] offers = offers();
        for (int i = 0; i < BUY_SLOTS.length; i++) {
            if (i >= offers.length) {
                break;
            }
            inventory.setItem(BUY_SLOTS[i], shopIcon(offers[i], player));
        }
    }

    private Offer[] offers() {
        return new Offer[]{
                new Offer("fishing_rod", "Nibble Rod", 24L, () -> items.fishing().rod(1)),
                new Offer("fishing_helmet", "Nibble Cap", 16L, () -> items.fishing().helmet(1)),
                new Offer("fishing_chestplate", "Nibble Smock", 28L, () -> items.fishing().chestplate(1)),
                new Offer("fishing_leggings", "Nibble Trousers", 22L, () -> items.fishing().leggings(1)),
                new Offer("fishing_boots", "Nibble Clogs", 14L, () -> items.fishing().boots(1))
        };
    }

    private Offer offerAt(int slot) {
        Offer[] offers = offers();
        for (int i = 0; i < BUY_SLOTS.length && i < offers.length; i++) {
            if (BUY_SLOTS[i] == slot) {
                return offers[i];
            }
        }
        return null;
    }

    private ItemStack shopIcon(Offer offer, Player player) {
        ItemStack item = offer.create.get();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            List<String> lore = meta.getLore() == null ? new ArrayList<>() : new ArrayList<>(meta.getLore());
            lore.add("");
            lore.add(t(player, "§eBuy §8· §6" + format(offer.price) + " coins", "§eKaufen §8· §6" + format(offer.price) + " Münzen"));
            lore.add(t(player, "§8Dock stall · T1 fishing kit.", "§8Hafenstand · T1-Angelausrüstung."));
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.fishShop(), PersistentDataType.STRING, offer.id);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static void fill(Inventory inventory) {
        ItemStack pane = ChromePage.spacer();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, pane.clone());
        }
    }

    private static ItemStack button(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore.length > 0) {
                meta.setLore(List.of(lore));
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static String format(long amount) {
        return String.format(Locale.US, "%,d", amount);
    }

    private record Offer(String id, String label, long price, Supplier<ItemStack> create) {
    }

    private static final class Holder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    /** Reflection-friendly entry for Quests. */
    public static void openFor(Player player) {
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null || plugin.getFishShop() == null) {
            de.aetherion.core.api.ActionBarLane.show(player, t(player, "§cFish shop is offline.", "§cDer Fischstand ist gerade zu."));
            return;
        }
        plugin.getFishShop().open(player);
    }
}
