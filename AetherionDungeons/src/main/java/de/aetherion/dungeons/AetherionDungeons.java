package de.aetherion.dungeons;

import de.aetherion.core.network.CharacterHost;
import de.aetherion.core.npc.FancyBody;
import de.aetherion.dungeons.bridge.DungeonTpsProbe;
import de.aetherion.dungeons.bridge.HubPortalBridge;
import de.aetherion.dungeons.bridge.RemoteServerBridge;
import de.aetherion.dungeons.command.DungeonCommand;
import de.aetherion.dungeons.instance.DungeonProgressHud;
import de.aetherion.dungeons.instance.DungeonSession;
import de.aetherion.dungeons.instance.EndlessSchemBuilder;
import de.aetherion.dungeons.instance.InstanceManager;
import de.aetherion.dungeons.instance.LerfingTestBuilder;
import de.aetherion.dungeons.instance.PrototypeDungeonBuilder;
import de.aetherion.dungeons.listener.DungeonListener;
import de.aetherion.dungeons.map.DungeonFloorMapRenderer;
import de.aetherion.dungeons.hub.DungeonHubService;
import de.aetherion.dungeons.npc.DungeonKeeperService;
import de.aetherion.dungeons.npc.DungeonGuideService;
import de.aetherion.dungeons.menu.DungeonGuideGUI;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class AetherionDungeons extends JavaPlugin {

    private static AetherionDungeons instance;

    private InstanceManager instances;
    private DungeonKeeperService keeper;
    private DungeonGuideService guide;
    private RemoteServerBridge remote;
    private CharacterHost characterHost;
    private HubPortalBridge hubPortalBridge;
    private DungeonTpsProbe tpsProbe;
    private de.aetherion.dungeons.instance.ChestSight chestSight;
    private DungeonHubService hubService;
    private de.aetherion.core.api.DungeonAccess dungeonAccess;
    private de.aetherion.core.api.CharacterTransport characterTransport;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        // One character across the network: Core's host, run here with the gate's policy and config.
        remote = new RemoteServerBridge(this);
        characterHost = remote.host();
        characterHost.runFloor(this::runFloor);
        getServer().getPluginManager().registerEvents(characterHost.guard(), this);
        getServer().getPluginManager().registerEvents(characterHost, this);
        int keepDays = Math.max(1, getConfig().getInt("remote-transfer.keep-history-days", 3));
        getServer().getScheduler().runTaskAsynchronously(this, () -> characterHost.store().prune(keepDays));
        tpsProbe = new DungeonTpsProbe(this);
        instances = new InstanceManager(this);
        keeper = new DungeonKeeperService(this);
        guide = new DungeonGuideService(this);

        instances.purgeLeftoverWorlds();
        // Gate Warden bodies of a run before a reload (their worlds are gone now).
        FancyBody.removeAll(PrototypeDungeonBuilder.WARDEN_PREFIX);
        LerfingTestBuilder.ensureStructures(this);
        EndlessSchemBuilder.ensureSchematic(this);
        instances.startWarmPool();
        tpsProbe.start();

        getServer().getPluginManager().registerEvents(new DungeonListener(this, instances, keeper, guide), this);
        hubPortalBridge = new HubPortalBridge(this, remote);
        getServer().getPluginManager().registerEvents(hubPortalBridge, this);
        // Plugin reload with players online: hand back characters packed on disable.
        getServer().getScheduler().runTaskLater(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                hubPortalBridge.arrive(player);
            }
        }, 5L);
        hubService = new DungeonHubService(this, remote);
        hubService.start();
        new DungeonGuideGUI(this);
        DungeonProgressHud.start(this, instances);
        chestSight = new de.aetherion.dungeons.instance.ChestSight(this, instances);
        chestSight.start();

        DungeonCommand command = new DungeonCommand(instances, keeper, guide, remote);
        var dungeon = getCommand("dungeon");
        if (dungeon != null) {
            dungeon.setExecutor(command);
            dungeon.setTabCompleter(command);
        }
        var dhub = getCommand("dhub");
        if (dhub != null) {
            dhub.setExecutor((sender, cmd, label, args) -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Players only.");
                    return true;
                }
                if (!sendToDungeonHub(player)) {
                    player.sendMessage("§cCould not reach the dungeon hub.");
                }
                return true;
            });
        }

        registerHomeFallbacks();

        getServer().getScheduler().runTaskLater(this, keeper::load, 40L);
        getServer().getScheduler().runTaskLater(this, guide::load, 45L);
        getLogger().info("AetherionDungeons enabled. Temporary instances only.");
        dungeonAccess = new de.aetherion.dungeons.api.DungeonAccessImpl(this);
        de.aetherion.core.api.AetherServices.registerDungeons(dungeonAccess);
        // Core's network router (islands / exile / main-world warps) moves characters through this pipeline.
        if (remote.enabled() && characterHost.settings().sync()) {
            characterTransport = characterHost;
            de.aetherion.core.api.AetherServices.registerTransport(characterTransport);
        }
    }

    /**
     * mmo-d runs without AetherionHub, so nothing there owns /spawn or /hub. On such a server both take the
     * player home to the main world, like {@code /dungeon home}. Skipped where Hub is installed or another
     * plugin already registered the command.
     */
    private void registerHomeFallbacks() {
        if (getServer().getPluginManager().getPlugin("AetherionHub") != null || remote == null || !remote.enabled()) {
            return;
        }
        org.bukkit.command.CommandMap map = getServer().getCommandMap();
        for (String name : List.of("spawn", "hub")) {
            if (map.getCommand(name) != null) {
                continue;
            }
            map.register("aetheriondungeons", new org.bukkit.command.Command(name, "Back to the main world", "/" + name,
                    List.of()) {
                @Override
                public boolean execute(org.bukkit.command.CommandSender sender, String label, String[] args) {
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage("Players only.");
                        return true;
                    }
                    if (!remote.transferHome(player)) {
                        player.sendMessage("§cCould not reach the main world. Try §e/dhub§c.");
                    }
                    return true;
                }
            });
            getLogger().info("No AetherionHub here: /" + name + " takes players home.");
        }
    }

    @Override
    public void onDisable() {
        if (tpsProbe != null) {
            tpsProbe.stop();
        }
        DungeonProgressHud.stop();
        if (chestSight != null) {
            chestSight.stop();
            chestSight = null;
        }
        // Pack every online character BEFORE instances evacuate and before Paper saves
        // playerdata (plugins are disabled first, so the quit hook would never run).
        if (characterHost != null) {
            characterHost.flushAllOnDisable();
        }
        if (instances != null) {
            instances.shutdown();
        }
        FancyBody.removeAll(PrototypeDungeonBuilder.WARDEN_PREFIX);
        if (dungeonAccess != null) {
            de.aetherion.core.api.AetherServices.clearDungeons(dungeonAccess);
            dungeonAccess = null;
        }
        if (characterTransport != null) {
            de.aetherion.core.api.AetherServices.clearTransport(characterTransport);
            characterTransport = null;
        }
        instance = null;
        getLogger().info("AetherionDungeons disabled.");
    }

    public static AetherionDungeons getInstance() {
        return instance;
    }

    public InstanceManager getInstances() {
        return instances;
    }

    public DungeonKeeperService getKeeper() {
        return keeper;
    }

    public DungeonGuideService getGuide() {
        return guide;
    }

    public de.aetherion.dungeons.hub.DungeonHubService getHubService() {
        return hubService;
    }

    public RemoteServerBridge getRemote() {
        return remote;
    }

    public CharacterHost getCharacterHost() {
        return characterHost;
    }

    /**
     * The floor of the run the player is in right now (0 = none). A quit or shutdown snapshot carries it, so the
     * arrival can tell them that run closed (dungeon session policy: fresh).
     */
    private int runFloor(Player player) {
        if (instances == null) {
            return 0;
        }
        DungeonSession session = instances.sessionOf(player);
        if (session == null || !instances.isDungeonWorld(player.getWorld())) {
            return 0;
        }
        return Math.max(1, session.floorNumber());
    }

    public void openDungeonMap(Player player) {
        if (player == null || instances == null) {
            return;
        }
        var session = instances.sessionOf(player);
        if (session == null) {
            return;
        }
        de.aetherion.dungeons.menu.DungeonMapGUI.open(player, session);
    }

    public ItemStack createDungeonMap(Player player) {
        if (player == null || instances == null) {
            return null;
        }
        DungeonSession session = instances.sessionOf(player);
        if (session == null || session.world() == null) {
            return null;
        }
        MapView view = session.mapView();
        if (view == null) {
            view = Bukkit.createMap(session.world());
            view.getRenderers().forEach(view::removeRenderer);
            view.addRenderer(new DungeonFloorMapRenderer(session));
            view.setTrackingPosition(false);
            view.setUnlimitedTracking(false);
            view.setLocked(true);
            session.setMapView(view);
        }
        ItemStack item = new ItemStack(Material.FILLED_MAP);
        if (!(item.getItemMeta() instanceof MapMeta meta)) {
            return item;
        }
        meta.setMapView(view);
        meta.setDisplayName("§5§lDungeon Map");
        meta.setLore(List.of(
                "§7Hold it to read the floor.",
                "§aGreen §7cleared  §cRed §7not yet",
                "§5Purple §7boss  §fPointer §7you",
                "",
                "§8Sneak + click for the list view"
        ));
        meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(
                new NamespacedKey("aetherionitems", "manager"),
                PersistentDataType.BYTE,
                (byte) 1
        );
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createDungeonKeeperAnchor() {
        return DungeonKeeperService.createAnchor();
    }

    public void despawnDungeonKeeper() {
        if (keeper != null) {
            keeper.despawnAll();
        }
    }

    public void startTest(Player player, boolean bossOnly) {
        startTest(player, bossOnly, 1);
    }

    public void startTest(Player player, boolean bossOnly, int floor) {
        if (player == null) {
            return;
        }
        // Dev Menu on mmo-r: snapshot gear + pending floor, then Velocity to mmo-d which auto-enters.
        if (remote != null && remote.remoteDungeonsEnabled()) {
            remote.transferToDungeon(player, floor, bossOnly);
            return;
        }
        if (instances != null) {
            instances.enterPrototype(player, bossOnly, floor);
        }
    }

    public boolean sendToDungeonHub(Player player) {
        if (hubPortalBridge != null) {
            return hubPortalBridge.sendToDungeonHub(player);
        }
        return false;
    }

    public org.bukkit.Location dungeonHubLocation() {
        return hubPortalBridge == null ? null : hubPortalBridge.dungeonHubLocation();
    }
}
