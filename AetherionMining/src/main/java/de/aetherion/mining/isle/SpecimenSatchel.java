package de.aetherion.mining.isle;

import de.aetherion.core.api.ChromePage;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Specimen Satchel (Robb 2026-12-04: "jedes is ein unique item, das müllt das inventar zu"). Every
 * Crystal Find goes straight in while there is room; it lives on the Mining profile, so it travels
 * with the character. Ilse, Otto's contracts, Nan's broth and Brann's costs all read it as if the
 * specimens were in the pockets. Click one to take it out (T4/T5 crafting wants it in hand),
 * shift-click a specimen in the inventory to put it in. {@code /satchel}, the Mining Journal and the
 * Assay Office open it.
 */
public final class SpecimenSatchel implements Listener {

    public static final int CAPACITY = 135;
    private static final int PER_PAGE = 45;

    private static final class Holder implements InventoryHolder {
        private final int page;
        private Inventory inventory;
        /** The satchel entry shown in each top slot (taken out by identity, so a change meanwhile can't swap it). */
        private final ItemStack[] shown = new ItemStack[PER_PAGE];

        private Holder(int page) {
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final MineIsle isle;

    SpecimenSatchel(MineIsle isle) {
        this.isle = isle;
    }

    List<ItemStack> of(Player player) {
        return isle.profiles().of(player).satchel;
    }

    int size(Player player) {
        int total = 0;
        for (ItemStack stack : of(player)) {
            total += stack.getAmount();
        }
        return total;
    }

    /** Puts a specimen in when there is room; false = it belongs in the pockets. */
    boolean store(Player player, ItemStack specimen) {
        if (specimen == null || !isle.crystals().isSpecimen(specimen)) {
            return false;
        }
        if (size(player) + specimen.getAmount() > CAPACITY) {
            return false;
        }
        of(player).add(specimen.clone());
        isle.profiles().markDirty();
        return true;
    }

    public void open(Player player, int page) {
        List<ItemStack> satchel = of(player);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < satchel.size(); i++) {
            order.add(i);
        }
        CrystalFinds crystals = isle.crystals();
        order.sort(Comparator.<Integer>comparingInt(i -> ordinal(crystals.oreOf(satchel.get(i))))
                .thenComparing(i -> -ordinal(crystals.gradeOf(satchel.get(i))))
                .thenComparing(i -> -crystals.caratsOf(satchel.get(i))));
        int pages = Math.max(1, (order.size() + PER_PAGE - 1) / PER_PAGE);
        int shown = Math.max(0, Math.min(page, pages - 1));
        Holder holder = new Holder(shown);
        int count = size(player);
        Inventory inventory = Bukkit.createInventory(holder, 54, "§8Specimen Satchel §7· " + count + "/" + CAPACITY);
        holder.inventory = inventory;
        for (int slot = 0; slot < PER_PAGE; slot++) {
            int at = shown * PER_PAGE + slot;
            if (at >= order.size()) {
                break;
            }
            holder.shown[slot] = satchel.get(order.get(at));
            inventory.setItem(slot, holder.shown[slot].clone());
        }
        ItemStack pane = button(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int slot = PER_PAGE; slot < 54; slot++) {
            inventory.setItem(slot, pane);
        }
        long worth = 0L;
        int rough = 0;
        for (ItemStack stack : satchel) {
            worth += crystals.valueOf(stack);
            if (crystals.gradeOf(stack) == Grade.ROUGH) {
                rough += stack.getAmount();
            }
        }
        inventory.setItem(49, button(Material.BUNDLE, "§dSpecimen Satchel", List.of(
                "§7" + count + " of " + CAPACITY + " specimens §8· §6~" + MineText.coins(worth) + " coins",
                "§7" + rough + " Rough §8· §7" + (count - rough) + " Flawless or better",
                "",
                "§7New Crystal Finds land here by themselves.",
                "§7Ilse, Otto, Nan and Brann take from it",
                "§7as if they were in your pockets.",
                "",
                "§eClick a specimen §7to take it out.",
                "§eShift-click §7one in your inventory to store it.")));
        inventory.setItem(47, button(Material.HOPPER, "§aStore all from inventory",
                List.of("§7Every specimen in your pockets goes in.")));
        if (shown > 0) {
            inventory.setItem(45, button(Material.ARROW, "§7« Page " + shown, List.of()));
        }
        if (shown < pages - 1) {
            inventory.setItem(53, button(Material.ARROW, "§7Page " + (shown + 2) + " »", List.of()));
        }
        ChromePage.open(player, inventory, ChromePage.Theme.MINE);
    }

    private static int ordinal(Enum<?> value) {
        return value == null ? Integer.MAX_VALUE : value.ordinal();
    }

    private static ItemStack button(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Moves every specimen in the storage slots into the satchel while it has room; returns how many. */
    int storeAll(Player player) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        int moved = 0;
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack stack = contents[slot];
            if (stack != null && isle.crystals().isSpecimen(stack) && store(player, stack)) {
                moved += stack.getAmount();
                contents[slot] = null;
            }
        }
        if (moved > 0) {
            player.getInventory().setStorageContents(contents);
        }
        return moved;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int raw = event.getRawSlot();
        boolean top = event.getClickedInventory() == event.getView().getTopInventory();
        Bukkit.getScheduler().runTask(isle.plugin(), () -> {
            if (!top) {
                if (!event.isShiftClick()) {
                    return;
                }
                int slot = event.getSlot();
                ItemStack stack = player.getInventory().getItem(slot);
                if (stack == null || !isle.crystals().isSpecimen(stack)) {
                    return;
                }
                if (!store(player, stack)) {
                    MineText.bar(player, MineLesson.t(player, "§7The satchel is full §8(" + CAPACITY + ")§7. Sell a few at Ilse's.", "§7Die Tasche ist voll §8(" + CAPACITY + ")§7. Verkauf ein paar bei Ilse."));
                    return;
                }
                player.getInventory().setItem(slot, null);
                ding(player, 1.4f);
                open(player, holder.page);
                return;
            }
            switch (raw) {
                case 45 -> open(player, holder.page - 1);
                case 53 -> open(player, holder.page + 1);
                case 47 -> {
                    int moved = storeAll(player);
                    MineText.bar(player, moved > 0 ? "§d" + moved + " specimen" + (moved == 1 ? "" : "s") + " §7into the satchel."
                            : "§7No specimens in your pockets" + (size(player) >= CAPACITY ? " §8(satchel full)" : "") + "§7.");
                    if (moved > 0) {
                        ding(player, 1.2f);
                    }
                    open(player, holder.page);
                }
                default -> {
                    if (raw < 0 || raw >= PER_PAGE || holder.shown[raw] == null) {
                        return;
                    }
                    ItemStack taken = holder.shown[raw];
                    if (player.getInventory().firstEmpty() < 0) {
                        MineText.bar(player, MineLesson.t(player, "§7No room in your pockets.", "§7Kein Platz in deinen Taschen."));
                        return;
                    }
                    if (!removeSame(of(player), taken)) {
                        open(player, holder.page);
                        return;
                    }
                    isle.profiles().markDirty();
                    player.getInventory().addItem(taken);
                    ding(player, 0.9f);
                    open(player, holder.page);
                }
            }
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    private static boolean removeSame(List<ItemStack> list, ItemStack entry) {
        for (java.util.Iterator<ItemStack> it = list.iterator(); it.hasNext(); ) {
            if (it.next() == entry) {
                it.remove();
                return true;
            }
        }
        return false;
    }

    private static void ding(Player player, float pitch) {
        player.playSound(player.getLocation(), Sound.ITEM_BUNDLE_INSERT, SoundCategory.PLAYERS, 0.7f, pitch);
    }
}
