package de.aetherion.pit.listener;

import de.aetherion.pit.AetherionPit;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PitZoneListener implements Listener {

    private final AetherionPit plugin;
    private final Map<UUID, Boolean> wasSafe = new ConcurrentHashMap<>();

    public PitZoneListener(AetherionPit plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Location spawn = plugin.safeZone().spawn();
        if (spawn != null && plugin.getConfig().getBoolean("force-spawn-on-join", true)) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    player.teleport(spawn);
                    // Strip DeluxeHub join Speed if still applied.
                    player.removePotionEffect(PotionEffectType.SPEED);
                    player.setFoodLevel(20);
                    player.setSaturation(20f);
                }
            });
        }
        if (spawn != null && plugin.safeZone().isPitWorld(spawn.getWorld())) {
            wasSafe.put(player.getUniqueId(), true);
        }
        // the welcome itself comes from HubArrival once the resource pack is in and the language is chosen
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            player.setLevel(0);
            player.setExp(0f);
            stripPitStarter(player);
            player.removePotionEffect(PotionEffectType.SPEED);
        }, 40L);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Location spawn = plugin.safeZone().spawn();
        if (spawn != null) {
            event.setRespawnLocation(spawn);
        }
        wasSafe.put(event.getPlayer().getUniqueId(), true);
    }

    /** The old Pit's unbreakable starter kit (wood sword, leather) has no use on the hub any more (11-27). */
    private static void stripPitStarter(Player player) {
        PlayerInventory inv = player.getInventory();
        ItemStack[] all = inv.getContents();
        for (int i = 0; i < all.length; i++) {
            ItemStack it = all[i];
            if (it == null || !it.hasItemMeta() || !it.getItemMeta().isUnbreakable() || it.getItemMeta().hasDisplayName()) {
                continue;
            }
            Material m = it.getType();
            if (m == Material.WOODEN_SWORD || m == Material.LEATHER_CHESTPLATE || m == Material.LEATHER_BOOTS) {
                inv.setItem(i, null);
            }
        }
    }
}
