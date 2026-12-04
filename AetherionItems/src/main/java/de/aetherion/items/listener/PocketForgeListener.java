package de.aetherion.items.listener;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.economy.CompressedResource;
import de.aetherion.items.item.AccessoryItems;
import de.aetherion.items.manager.ItemManager;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;

public final class PocketForgeListener implements Listener {

    private static final int VANILLA_PER_COMPRESSED = de.aetherion.items.economy.EconomyCurve.RAW_PER_COMPRESSED;
    private static final int COMPRESSED_PER_COMPACTED = de.aetherion.items.economy.EconomyCurve.COMPRESSED_PER_COMPACTED;

    private final ItemManager items;

    public PocketForgeListener(AetherionItems plugin, ItemManager items) {
        this.items = items;
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 40L, 40L);
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getGameMode() != GameMode.SURVIVAL) {
                continue;
            }
            boolean forge = AccessoryItems.holdingOffhand(player, AccessoryItems.FORGE_ID);
            if (!forge && !AccessoryItems.holdingOffhand(player, AccessoryItems.PRESS_ID)) {
                hint(player);
                continue;
            }
            forge(player, forge);
        }
    }

    /*
     * 2026-12-04 (Robb: "wir müssen eher auf die pocket forge hinweisen"): a player whose pockets fill up with raw
     * ore and wood is told once in a while, over the hotbar, that a charm does the pressing while they dig.
     */
    private static final long HINT_EVERY_MS = 12L * 60L * 1000L;
    private final java.util.Map<java.util.UUID, Long> hinted = new java.util.HashMap<>();

    private void hint(Player player) {
        long now = System.currentTimeMillis();
        Long last = hinted.get(player.getUniqueId());
        if (last != null && now - last < HINT_EVERY_MS) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        if (inventory.firstEmpty() >= 0 && countFree(inventory) > 4) {
            return;
        }
        CompressedResource heavy = null;
        for (CompressedResource resource : CompressedResource.values()) {
            if (countVanilla(inventory, resource) >= VANILLA_PER_COMPRESSED) {
                heavy = resource;
                break;
            }
        }
        if (heavy == null) {
            return;
        }
        hinted.put(player.getUniqueId(), now);
        boolean german = de.aetherion.core.exile.Say.german(player);
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(german
                ? "§6Taschen voll? §7Eine §fPocket Press §7in der Nebenhand presst beim Graben §8(Rezeptbuch › Charms)"
                : "§6Pockets full? §7A §fPocket Press §7in your off hand presses while you dig §8(Recipe Book › Charms)"), 140);
    }

    private static int countFree(PlayerInventory inventory) {
        int free = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.getType().isAir()) {
                free++;
            }
        }
        return free;
    }

    private void forge(Player player, boolean compact) {
        PlayerInventory inventory = player.getInventory();
        int compressedMade = 0;
        int compactedMade = 0;
        for (CompressedResource resource : CompressedResource.values()) {
            int vanilla = countVanilla(inventory, resource);
            int compressed = countId(inventory, resource.compressedId());
            int newCompressed = vanilla / VANILLA_PER_COMPRESSED;
            int vanillaLeft = vanilla % VANILLA_PER_COMPRESSED;
            int compressedAfter = compressed + newCompressed;
            int newCompacted = compact ? compressedAfter / COMPRESSED_PER_COMPACTED : 0;
            int compressedLeft = compact ? compressedAfter % COMPRESSED_PER_COMPACTED : compressedAfter;
            if (newCompressed == 0 && newCompacted == 0) {
                continue;
            }
            removeVanilla(inventory, resource, vanilla);
            removeId(inventory, resource.compressedId(), compressed);
            giveVanilla(player, resource, vanillaLeft);
            give(player, resource.compressed(), compressedLeft);
            give(player, resource.compacted(), newCompacted);
            compressedMade += newCompressed;
            compactedMade += newCompacted;
        }
        if (compressedMade <= 0 && compactedMade <= 0) {
            return;
        }
        List<String> parts = new ArrayList<>();
        if (compressedMade > 0) {
            parts.add("§f" + compressedMade + " §7compressed");
        }
        if (compactedMade > 0) {
            parts.add("§b" + compactedMade + " §7compacted");
        }
        ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                (compact ? "§6Pocket Forge §8· " : "§6Pocket Press §8· ") + String.join(" §8· ", parts)
        ));
        player.playSound(player.getLocation(), Sound.BLOCK_BLASTFURNACE_FIRE_CRACKLE, 0.35f, 1.35f);
    }

    private int countVanilla(PlayerInventory inventory, CompressedResource resource) {
        int total = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (isVanillaInput(stack, resource)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private int countId(PlayerInventory inventory, String itemId) {
        int total = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (matchesId(stack, itemId)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private void removeVanilla(PlayerInventory inventory, CompressedResource resource, int amount) {
        int left = amount;
        for (int slot = 0; slot < 36 && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!isVanillaInput(stack, resource)) {
                continue;
            }
            int take = Math.min(left, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            if (stack.getAmount() <= 0) {
                inventory.setItem(slot, null);
            }
            left -= take;
        }
    }

    private void removeId(PlayerInventory inventory, String itemId, int amount) {
        int left = amount;
        for (int slot = 0; slot < 36 && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!matchesId(stack, itemId)) {
                continue;
            }
            int take = Math.min(left, stack.getAmount());
            stack.setAmount(stack.getAmount() - take);
            if (stack.getAmount() <= 0) {
                inventory.setItem(slot, null);
            }
            left -= take;
        }
    }

    private void giveVanilla(Player player, CompressedResource resource, int amount) {
        if (amount <= 0) {
            return;
        }
        give(player, new ItemStack(resource.input()), amount);
    }

    private void give(Player player, ItemStack template, int amount) {
        if (amount <= 0) {
            return;
        }
        int left = amount;
        int max = Math.max(1, template.getMaxStackSize());
        while (left > 0) {
            ItemStack stack = template.clone();
            int take = Math.min(max, left);
            stack.setAmount(take);
            var leftover = player.getInventory().addItem(stack);
            leftover.values().forEach(remain ->
                    player.getWorld().dropItemNaturally(player.getLocation(), remain));
            left -= take;
        }
    }

    private boolean isVanillaInput(ItemStack stack, CompressedResource resource) {
        if (stack == null || stack.getType().isAir() || stack.getType() != resource.input()) {
            return false;
        }
        return items.getItemId(stack) == null;
    }

    private boolean matchesId(ItemStack stack, String itemId) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        return itemId.equalsIgnoreCase(items.getItemId(stack));
    }
}
