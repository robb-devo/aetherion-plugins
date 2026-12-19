package de.aetherion.hub.listener;

import de.aetherion.hub.AetherionHub;
import de.aetherion.hub.command.HubAdminCommand;
import de.aetherion.hub.menu.SpawnMenu;
import de.aetherion.hub.service.HubService;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class HubListener implements Listener {

    private final AetherionHub plugin;
    private final HubService hub;
    private final SpawnMenu menu;
    private final HubAdminCommand adminCommand;

    public HubListener(AetherionHub plugin, HubService hub, SpawnMenu menu, HubAdminCommand adminCommand) {
        this.plugin = plugin;
        this.hub = hub;
        this.menu = menu;
        this.adminCommand = adminCommand;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        hub.data(player.getUniqueId());

        if (plugin.getConfig().getBoolean("join-at-selected-spawn", true)) {
            // 1 tick later so login/chunk plugins settle, then land on selected spawn.
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                Location location = hub.resolveLocation(hub.selected(player));
                if (location != null) {
                    player.teleport(location);
                }
            }, 1L);
        }
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        hub.unload(event.getPlayer().getUniqueId());
        de.aetherion.hub.service.LockedPlaces.forget(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        if (!plugin.getConfig().getBoolean("respawn-at-selected-spawn", true)) {
            return;
        }
        if (event.isBedSpawn() || event.isAnchorSpawn()) {
            return;
        }

        Location location = areaCamp(event.getPlayer());
        if (location == null) {
            location = hub.resolveLocation(hub.selected(event.getPlayer()));
        }
        if (location != null) {
            event.setRespawnLocation(location);
        }
    }

    /**
     * A death brings one back to the area they were in (Robb 2026-12-04, again 2026-12-19: died at the Borderlands
     * boss, woke in the capital): the camp of a walk-in area the player has opened and died inside. The skill isles
     * answer for themselves in Core's RespawnWhere, which runs after this.
     */
    private Location areaCamp(Player player) {
        Location died = player.getLastDeathLocation();
        if (died == null || died.getWorld() == null) {
            return null;
        }
        for (String id : new String[] {"borderlands", "colosseum", "farm", "timber_yard"}) {
            if (!hub.isUnlocked(player, id) || !SpawnDiscoverListener.insideAreaMarker(died, id)) {
                continue;
            }
            Location camp = hub.resolveLocation(hub.spawn(id));
            if (camp != null && camp.getWorld() != null && camp.getWorld().equals(died.getWorld())) {
                return camp;
            }
        }
        return null;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof SpawnMenu.Holder)) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        menu.handleClick(player, event.getRawSlot(), event.isShiftClick());
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof SpawnMenu.Holder) {
            event.setCancelled(true);
        }
    }
}
