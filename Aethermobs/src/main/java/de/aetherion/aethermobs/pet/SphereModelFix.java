package de.aetherion.aethermobs.pet;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Every Catch Sphere wears its own model (snowball CMD 3601..3605) wherever it came from (2026-11-29: Robb saw
 * crafted spheres in the old look in the hand): a stack made before the models existed, or by any path that left
 * the number out, gets it when it is crafted, picked up or taken in hand, and every sphere in the bag gets it when
 * its owner joins. Only the model number changes; the sphere is the same sphere.
 */
public final class SphereModelFix implements Listener {

    private final Plugin plugin;

    public SphereModelFix(Plugin plugin) {
        this.plugin = plugin;
    }

    /** The model of a sphere kind (the pack's snowball overrides). */
    public static int model(String sphereId) {
        if (sphereId == null) {
            return 3601;
        }
        return switch (sphereId) {
            case "rare" -> 3602;
            case "epic" -> 3603;
            case "legendary" -> 3604;
            case "beta" -> 3605;
            default -> 3601;
        };
    }

    /** True when {@code stack} is a Catch Sphere that had no (or the wrong) model and now has its own. */
    public static boolean fix(ItemStack stack) {
        if (stack == null || stack.getType() != Material.SNOWBALL || !stack.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        String id = meta.getPersistentDataContainer().get(BetaSphereManager.CATCH_SPHERE_KEY, PersistentDataType.STRING);
        if (id == null) {
            return false;
        }
        int want = model(id);
        if (meta.hasCustomModelData() && meta.getCustomModelData() == want) {
            return false;
        }
        meta.setCustomModelData(want);
        stack.setItemMeta(meta);
        return true;
    }

    private static void fixBag(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack stack = contents[slot];
            if (fix(stack)) {
                inventory.setItem(slot, stack);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPrepare(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (fix(result)) {
            event.getInventory().setResult(result);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        ItemStack result = event.getCurrentItem();
        if (fix(result)) {
            event.setCurrentItem(result);
        }
        // a shift-click fills the bag from the recipe itself: look the bag over once it has landed
        if (event.getWhoClicked() instanceof Player player) {
            Bukkit.getScheduler().runTask(plugin, () -> fixBag(player));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        ItemStack stack = event.getItem().getItemStack();
        if (fix(stack)) {
            event.getItem().setItemStack(stack);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHold(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        ItemStack stack = player.getInventory().getItem(event.getNewSlot());
        if (fix(stack)) {
            player.getInventory().setItem(event.getNewSlot(), stack);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // after the character arrived (a transfer fills the bag a moment after the join)
        Bukkit.getScheduler().runTaskLater(plugin, () -> fixBag(player), 60L);
    }
}
