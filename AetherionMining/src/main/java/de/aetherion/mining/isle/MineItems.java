package de.aetherion.mining.isle;

import de.aetherion.items.core.ItemKeys;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Inventory counting for contracts and the Hearth. "Plain" ore is vanilla stacks only — a custom
 * item that happens to be a diamond (specimen, compressed, quest item) is never eaten.
 */
final class MineItems {

    private MineItems() {
    }

    static boolean isPlain(ItemStack stack, Material material) {
        if (stack == null || stack.getType() != material) {
            return false;
        }
        if (!stack.hasItemMeta()) {
            return true;
        }
        ItemMeta meta = stack.getItemMeta();
        return !meta.hasDisplayName() && !meta.hasCustomModelData() && meta.getPersistentDataContainer().isEmpty();
    }

    static int countPlain(PlayerInventory inventory, Material material) {
        int total = 0;
        for (ItemStack stack : inventory.getStorageContents()) {
            if (isPlain(stack, material)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    static void takePlain(PlayerInventory inventory, Material material, int amount) {
        int left = amount;
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length && left > 0; slot++) {
            ItemStack stack = contents[slot];
            if (!isPlain(stack, material)) {
                continue;
            }
            int take = Math.min(left, stack.getAmount());
            left -= take;
            stack.setAmount(stack.getAmount() - take);
            contents[slot] = stack.getAmount() <= 0 ? null : stack;
        }
        inventory.setStorageContents(contents);
    }

    static String itemId(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        try {
            return stack.getItemMeta().getPersistentDataContainer().get(ItemKeys.item(), PersistentDataType.STRING);
        } catch (LinkageError ignored) {
            return null;
        }
    }

    static int countById(PlayerInventory inventory, String id) {
        int total = 0;
        for (ItemStack stack : inventory.getStorageContents()) {
            if (id != null && id.equals(itemId(stack))) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    static void takeById(PlayerInventory inventory, String id, int amount) {
        int left = amount;
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length && left > 0; slot++) {
            ItemStack stack = contents[slot];
            if (stack == null || !id.equals(itemId(stack))) {
                continue;
            }
            int take = Math.min(left, stack.getAmount());
            left -= take;
            stack.setAmount(stack.getAmount() - take);
            contents[slot] = stack.getAmount() <= 0 ? null : stack;
        }
        inventory.setStorageContents(contents);
    }

    /*
     * Specimens are counted and taken from the pockets AND the Specimen Satchel (Robb 2026-12-04), so
     * Ilse, Otto, Nan and Brann never send a player to empty it first. Pockets go first on equal terms.
     */

    /** First storage slot holding a specimen (of {@code ore}, or any when null); -1 when none. Pockets only. */
    static int firstSpecimen(PlayerInventory inventory, CrystalFinds crystals, IsleOre ore) {
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            IsleOre found = crystals.oreOf(contents[slot]);
            if (found != null && (ore == null || found == ore)) {
                return slot;
            }
        }
        return -1;
    }

    static int countSpecimens(PlayerInventory inventory, CrystalFinds crystals, IsleOre ore) {
        int total = 0;
        for (ItemStack stack : pool(inventory, crystals)) {
            IsleOre found = crystals.oreOf(stack);
            if (found != null && (ore == null || found == ore)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    static int countSpecimensAtLeast(PlayerInventory inventory, CrystalFinds crystals, Grade min) {
        int total = 0;
        for (ItemStack stack : pool(inventory, crystals)) {
            Grade grade = crystals.gradeOf(stack);
            if (grade != null && crystals.oreOf(stack) != null && grade.ordinal() >= min.ordinal()) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    /** Takes {@code amount} specimens of at least {@code min} grade, lowest grade first, pockets before the satchel. */
    static void takeSpecimensAtLeast(PlayerInventory inventory, CrystalFinds crystals, Grade min, int amount) {
        int left = amount;
        List<ItemStack> satchel = crystals.satchelOf(inventory);
        for (Grade grade : Grade.values()) {
            if (grade.ordinal() < min.ordinal()) {
                continue;
            }
            ItemStack[] contents = inventory.getStorageContents();
            for (int slot = 0; slot < contents.length && left > 0; slot++) {
                ItemStack stack = contents[slot];
                if (stack == null || crystals.gradeOf(stack) != grade || crystals.oreOf(stack) == null) {
                    continue;
                }
                int take = Math.min(left, stack.getAmount());
                left -= take;
                stack.setAmount(stack.getAmount() - take);
                contents[slot] = stack.getAmount() <= 0 ? null : stack;
            }
            inventory.setStorageContents(contents);
            for (Iterator<ItemStack> it = satchel.iterator(); it.hasNext() && left > 0; ) {
                ItemStack stack = it.next();
                if (crystals.gradeOf(stack) != grade || crystals.oreOf(stack) == null) {
                    continue;
                }
                int take = Math.min(left, stack.getAmount());
                left -= take;
                stack.setAmount(stack.getAmount() - take);
                if (stack.getAmount() <= 0) {
                    it.remove();
                }
                crystals.satchelChanged();
            }
            if (left <= 0) {
                return;
            }
        }
    }

    /** Takes the cheapest matching specimen, so a Heartstone is never eaten when a Rough would do. */
    static void takeSpecimen(PlayerInventory inventory, CrystalFinds crystals, IsleOre ore) {
        int slot = -1;
        long cheapest = Long.MAX_VALUE;
        ItemStack[] contents = inventory.getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            IsleOre found = crystals.oreOf(contents[i]);
            if (found == null || (ore != null && found != ore)) {
                continue;
            }
            long value = crystals.valueOf(contents[i]);
            if (value < cheapest) {
                cheapest = value;
                slot = i;
            }
        }
        List<ItemStack> satchel = crystals.satchelOf(inventory);
        ItemStack bagged = null;
        for (ItemStack stack : satchel) {
            IsleOre found = crystals.oreOf(stack);
            if (found == null || (ore != null && found != ore)) {
                continue;
            }
            long value = crystals.valueOf(stack);
            if (value < cheapest) {
                cheapest = value;
                bagged = stack;
            }
        }
        if (bagged != null) {
            bagged.setAmount(bagged.getAmount() - 1);
            if (bagged.getAmount() <= 0) {
                for (Iterator<ItemStack> it = satchel.iterator(); it.hasNext(); ) {
                    if (it.next() == bagged) {
                        it.remove();
                        break;
                    }
                }
            }
            crystals.satchelChanged();
            return;
        }
        if (slot < 0) {
            return;
        }
        ItemStack stack = inventory.getItem(slot);
        if (stack != null) {
            stack.setAmount(stack.getAmount() - 1);
            inventory.setItem(slot, stack.getAmount() <= 0 ? null : stack);
        }
    }

    /** Pockets (storage slots) followed by the satchel, read-only. */
    private static List<ItemStack> pool(PlayerInventory inventory, CrystalFinds crystals) {
        List<ItemStack> all = new ArrayList<>();
        for (ItemStack stack : inventory.getStorageContents()) {
            if (stack != null) {
                all.add(stack);
            }
        }
        all.addAll(crystals.satchelOf(inventory));
        return all;
    }
}
