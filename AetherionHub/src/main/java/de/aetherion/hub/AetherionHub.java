package de.aetherion.hub;

import de.aetherion.hub.command.AetherPasteCommand;
import de.aetherion.hub.command.HubAdminCommand;
import de.aetherion.hub.command.PropWandCommand;
import de.aetherion.hub.command.SpawnCommand;
import de.aetherion.hub.command.SpawnGotoCommand;
import de.aetherion.hub.data.PlayerHubStorage;
import de.aetherion.hub.item.HomesteadMarker;
import de.aetherion.hub.listener.HomesteadListener;
import de.aetherion.hub.listener.HubListener;
import de.aetherion.hub.listener.SpawnDiscoverListener;
import de.aetherion.hub.menu.SpawnMenu;
import de.aetherion.hub.origin.OriginIsle;
import de.aetherion.hub.pad.IslandLaunchPads;
import de.aetherion.hub.prop.PropCatalog;
import de.aetherion.hub.prop.PropWand;
import de.aetherion.hub.prop.PropWandListener;
import de.aetherion.hub.service.HubService;

import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class AetherionHub extends JavaPlugin {

    private static AetherionHub instance;

    private HubService hub;
    private SpawnMenu menu;
    private HomesteadMarker homesteadMarker;
    private HubAdminCommand adminCommand;
    private IslandLaunchPads launchPads;
    private de.aetherion.core.api.HubAccess hubAccess;
    private OriginIsle origin;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        hub = new HubService(this, new PlayerHubStorage(this, getDataFolder()));
        // a wipe on any backend reaches the lobby too (no Items there to do it)
        de.aetherion.core.wipe.PlayerWipes.register("hub", id -> {
            if (hub != null) {
                hub.wipePlayer(id);
            }
        });
        hub.ensureDefaultSpawns();
        hub.repairSpawnLayout();
        menu = new SpawnMenu(hub);
        homesteadMarker = new HomesteadMarker(this, hub);
        adminCommand = new HubAdminCommand(this, hub, homesteadMarker);
        SpawnCommand spawnCommand = new SpawnCommand(hub, menu);
        SpawnGotoCommand gotoCommand = new SpawnGotoCommand(hub);
        launchPads = new IslandLaunchPads(this);
        de.aetherion.hub.place.MainlandNames.register(this);

        bind("spawn", spawnCommand);
        bind("spawns", spawnCommand);
        for (String label : SpawnGotoCommand.COMMAND_TO_SPAWN.keySet()) {
            bind(label, gotoCommand);
        }

        PluginCommand hubAdmin = getCommand("hubadmin");
        if (hubAdmin != null) {
            hubAdmin.setExecutor(adminCommand);
            hubAdmin.setTabCompleter(adminCommand);
        }

        PluginCommand aetherPaste = getCommand("aetherpaste");
        if (aetherPaste != null) {
            AetherPasteCommand pasteCommand = new AetherPasteCommand(this);
            aetherPaste.setExecutor(pasteCommand);
            aetherPaste.setTabCompleter(pasteCommand);
        }

        PropCatalog.ensureExtracted(this);
        PropWand propWand = new PropWand(this);
        PluginCommand propWandCmd = getCommand("propwand");
        if (propWandCmd != null) {
            PropWandCommand propCommand = new PropWandCommand(this, propWand);
            propWandCmd.setExecutor(propCommand);
            propWandCmd.setTabCompleter(propCommand);
        }
        getServer().getPluginManager().registerEvents(new PropWandListener(this, propWand), this);

        getServer().getPluginManager().registerEvents(new HubListener(this, hub, menu, adminCommand), this);
        getServer().getPluginManager().registerEvents(new HomesteadListener(homesteadMarker), this);
        getServer().getPluginManager().registerEvents(launchPads, this);
        SpawnDiscoverListener discover = new SpawnDiscoverListener(this, hub);
        getServer().getPluginManager().registerEvents(discover, this);
        discover.start();
        hubAccess = new de.aetherion.hub.api.HubAccessImpl();
        de.aetherion.core.api.AetherServices.registerHub(hubAccess);
        // Origin Isle: the main-island showcase layer (districts, bells, moments, cast). Off since the island was
        // rebuilt (2026-12-16): it is bound to the old map and comes back with its own rebuild.
        origin = new OriginIsle(this, hub);
        origin.start();
        getLogger().info("AetherionHub enabled. /spawn /hub /spawns, /aetherpaste islands, /propwand props, /origin journal.");
    }

    @Override
    public void onDisable() {
        de.aetherion.hub.place.MainlandNames.unregister();
        if (origin != null) {
            origin.stop();
            origin = null;
        }
        if (hub != null) {
            hub.saveAll();
        }
        if (hubAccess != null) {
            de.aetherion.core.api.AetherServices.clearHub(hubAccess);
            hubAccess = null;
        }
        instance = null;
    }

    public HubService getHub() {
        return hub;
    }

    public SpawnMenu getMenu() {
        return menu;
    }

    public HomesteadMarker getHomesteadMarker() {
        return homesteadMarker;
    }

    public HubAdminCommand getAdminCommand() {
        return adminCommand;
    }

    public IslandLaunchPads getLaunchPads() {
        return launchPads;
    }

    public OriginIsle getOrigin() {
        return origin;
    }

    public int unlockAllSpawns(Player player) {
        if (hub == null || player == null) {
            return 0;
        }
        return hub.unlockAll(player.getUniqueId());
    }

    public static AetherionHub getInstance() {
        return instance;
    }

    private void bind(String name, org.bukkit.command.CommandExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command != null) {
            command.setExecutor(executor);
        }
    }
}
