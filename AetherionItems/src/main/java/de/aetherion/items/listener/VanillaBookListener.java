package de.aetherion.items.listener;

import de.aetherion.items.AetherionItems;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRecipeDiscoverEvent;
import org.bukkit.inventory.Recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 2026-12-04 (Robb: "es gibt auch, das vanilla recipie book. können wir das deaktivieren, oder quasi komplett für
 * unser netzwerk missbrauchen ?"): the green book in the crafting table shows our recipes. Vanilla ones leave it
 * (and are not learnt again from picking things up), except the few basics our recipes are built from: planks,
 * sticks, the crafting table, torches, chests, ladders. Crafting them by hand still works as before; only the book
 * changes. Clicking one of ours there lays it into the grid, or shows it see-through when something is missing.
 */
public final class VanillaBookListener implements Listener {

    private static final Set<Material> BASICS = Set.of(Material.STICK, Material.CRAFTING_TABLE, Material.TORCH,
            Material.CHEST, Material.LADDER);

    private final AetherionItems plugin;

    public VanillaBookListener(AetherionItems plugin) {
        this.plugin = plugin;
    }

    private static boolean hidden(NamespacedKey key) {
        if (key == null || !NamespacedKey.MINECRAFT.equals(key.getNamespace())) {
            return false;
        }
        Recipe recipe = Bukkit.getRecipe(key);
        if (recipe == null) {
            return true;
        }
        Material result = recipe.getResult().getType();
        return !BASICS.contains(result) && !result.name().endsWith("_PLANKS");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDiscover(PlayerRecipeDiscoverEvent event) {
        if (hidden(event.getRecipe())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            List<NamespacedKey> out = new ArrayList<>();
            for (NamespacedKey key : player.getDiscoveredRecipes()) {
                if (hidden(key)) {
                    out.add(key);
                }
            }
            if (!out.isEmpty()) {
                player.undiscoverRecipes(out);
            }
        }, 60L);
    }
}
