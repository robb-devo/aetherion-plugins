package de.aetherion.dungeons;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CharacterTransport;
import de.aetherion.core.api.DungeonAccess;
import de.aetherion.core.exile.Say;
import de.aetherion.core.network.CharacterHost;
import de.aetherion.dungeons.api.DungeonAccessImpl;
import de.aetherion.dungeons.bridge.DungeonTpsProbe;
import de.aetherion.dungeons.bridge.GateBridge;
import de.aetherion.dungeons.bridge.PlayerStats;
import de.aetherion.dungeons.bridge.RemoteServerBridge;
import de.aetherion.dungeons.command.DungeonCommand;
import de.aetherion.dungeons.config.Sounds;
import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.data.DeepRuns;
import de.aetherion.dungeons.data.Records;
import de.aetherion.dungeons.hub.HubService;
import de.aetherion.dungeons.metrics.DungeonRunMetrics;
import de.aetherion.dungeons.run.Run;
import de.aetherion.dungeons.run.RunListener;
import de.aetherion.dungeons.run.RunManager;
import de.aetherion.dungeons.run.world.RunWorlds;
import de.aetherion.dungeons.ui.Leaf;
import de.aetherion.dungeons.ui.Notes;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * The Deep: the Undercroft and the runs through its floors (docs/dungeons/DESIGN.md). On a network the main
 * world's server only holds the gate ({@code role: hub} with {@code remote-transfer}); the server with
 * {@code role: dungeon}, or a single server without remote transfer, holds the Undercroft and the runs.
 */
public final class AetherionDungeons extends JavaPlugin {

    private static AetherionDungeons instance;

    private RemoteServerBridge remote;
    private CharacterHost characterHost;
    private GateBridge gate;
    private DungeonTpsProbe tpsProbe;
    private DungeonRunMetrics metrics;
    private DeepRuns deepRuns;
    private Records records;
    private Tune tune;
    private RunManager runs;
    private RunListener runListener;
    private HubService hub;
    private DungeonAccess dungeonAccess;
    private CharacterTransport characterTransport;

    @Override
    public void onEnable() {
        instance = this;
        tune = Tune.load(this);
        // One character across the network: Core's host, run here with the gate's policy and config.
        remote = new RemoteServerBridge(this);
        characterHost = remote.host();
        characterHost.runFloor(this::runFloor);
        getServer().getPluginManager().registerEvents(characterHost.guard(), this);
        getServer().getPluginManager().registerEvents(characterHost, this);
        int keepDays = Math.max(1, getConfig().getInt("remote-transfer.keep-history-days", 3));
        getServer().getScheduler().runTaskAsynchronously(this, () -> characterHost.store().prune(keepDays));
        tpsProbe = new DungeonTpsProbe(this);
        tpsProbe.start();
        metrics = new DungeonRunMetrics(this);
        getServer().getPluginManager().registerEvents(metrics, this);

        deepRuns = new DeepRuns(getDataFolder(), getLogger());
        records = new Records(getDataFolder(), getLogger());
        AetherServices.registerPlayerData(deepRuns);

        gate = new GateBridge(this, tune, remote);
        getServer().getPluginManager().registerEvents(gate, this);
        getServer().getPluginManager().registerEvents(new Leaf.Clicks(), this);

        int gone = RunWorlds.purge(this);
        if (gone > 0) {
            getLogger().info(gone + " run world(s) of an earlier start deleted.");
        }
        startDeep();

        // Plugin reload with players online: hand back characters packed on disable.
        getServer().getScheduler().runTaskLater(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                gate.arrive(player);
            }
        }, 5L);

        DungeonCommand command = new DungeonCommand(this);
        var dungeon = getCommand("dungeon");
        if (dungeon != null) {
            dungeon.setExecutor(command);
            dungeon.setTabCompleter(command);
        }
        var dhub = getCommand("dhub");
        if (dhub != null) {
            dhub.setExecutor((sender, cmd, label, args) -> {
                if (sender instanceof Player player && !toHub(player)) {
                    Notes.lane(player, "§7" + Say.t(player, "The Undercroft cannot be reached from here.",
                            "Die Unterkirche ist von hier nicht zu erreichen."));
                }
                return true;
            });
        }
        registerHomeFallbacks();

        dungeonAccess = new DungeonAccessImpl(this);
        AetherServices.registerDungeons(dungeonAccess);
        // Core's network router (islands / exile / main-world warps) moves characters through this pipeline.
        if (remote.enabled() && characterHost.settings().sync()) {
            characterTransport = characterHost;
            AetherServices.registerTransport(characterTransport);
        }
        getLogger().info("AetherionDungeons enabled.");
    }

    /** The Undercroft and the runs, where this server holds them. */
    private void startDeep() {
        if (remote.remoteDungeonsEnabled()) {
            getLogger().info("The Deep runs on " + remote.targetServer() + ": this server only holds the gate.");
            return;
        }
        runs = new RunManager(this, tune, new Sounds(tune), deepRuns, records, metrics);
        runListener = new RunListener(runs);
        getServer().getPluginManager().registerEvents(runListener, this);
        runs.start();
        hub = new HubService(this, tune, runs.sounds, runs, remote);
        hub.home(gate::home);
        getServer().getPluginManager().registerEvents(hub, this);
        hub.start();
        gate.hub(hub);
    }

    private void stopDeep() {
        if (hub != null) {
            HandlerList.unregisterAll(hub);
            hub.shutdown();
            hub = null;
        }
        if (runs != null) {
            runs.shutdown();
            runs = null;
        }
        if (runListener != null) {
            HandlerList.unregisterAll(runListener);
            runListener = null;
        }
        gate.hub(null);
    }

    /** {@code /dungeon reload}: open runs are closed, the three files are read again, the hub is stood up again. */
    public void reloadDeep() {
        stopDeep();
        tune = Tune.load(this);
        gate.tune(tune);
        PlayerStats.reset();
        startDeep();
    }

    /**
     * A dungeon server runs without AetherionHub, so nothing there owns /spawn or /hub. On such a server both take
     * the player home to the main world. Skipped where Hub is installed or another plugin already has the command.
     */
    private void registerHomeFallbacks() {
        if (getServer().getPluginManager().getPlugin("AetherionHub") != null || !remote.enabled()) {
            return;
        }
        CommandMap map = getServer().getCommandMap();
        for (String name : List.of("spawn", "hub")) {
            if (map.getCommand(name) != null) {
                continue;
            }
            map.register("aetheriondungeons", new Command(name, "Back to the main world", "/" + name, List.of()) {
                @Override
                public boolean execute(CommandSender sender, String label, String[] args) {
                    if (sender instanceof Player player && !remote.transferHome(player)) {
                        Notes.lane(player, "§7" + Say.t(player, "The main world cannot be reached right now.",
                                "Die Hauptwelt ist gerade nicht zu erreichen."));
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
        // Pack every online character BEFORE the runs close and before Paper saves playerdata (plugins are
        // disabled first, so the quit hook would never run).
        if (runs != null) {
            runs.restoreAll();
        }
        if (characterHost != null) {
            characterHost.flushAllOnDisable();
        }
        if (gate != null) {
            stopDeep();
        }
        if (dungeonAccess != null) {
            AetherServices.clearDungeons(dungeonAccess);
            dungeonAccess = null;
        }
        if (characterTransport != null) {
            AetherServices.clearTransport(characterTransport);
            characterTransport = null;
        }
        instance = null;
        getLogger().info("AetherionDungeons disabled.");
    }

    public static AetherionDungeons getInstance() {
        return instance;
    }

    public RemoteServerBridge remote() {
        return remote;
    }

    public CharacterHost getCharacterHost() {
        return characterHost;
    }

    /** Null on a server that only holds the gate. */
    public RunManager runs() {
        return runs;
    }

    /** Null on a server that only holds the gate. */
    public HubService hub() {
        return hub;
    }

    public DeepRuns deepRuns() {
        return deepRuns;
    }

    /**
     * The floor of the run the player is in right now (0 = none). A quit or shutdown snapshot carries it, so the
     * arrival can tell them that run closed.
     */
    private int runFloor(Player player) {
        Run run = runs == null ? null : runs.of(player);
        return run == null ? 0 : Math.max(1, run.floor());
    }

    /** Staff (the Dev Menu, {@code /dungeon start}): a run of that floor for the player's party. */
    public boolean staffStart(Player player, int floor) {
        if (remote.remoteDungeonsEnabled()) {
            return remote.transferToDungeon(player, floor, false);
        }
        return hub != null && hub.staffStart(player, floor, null) == null;
    }

    /** To the Undercroft from anywhere on the network. */
    public boolean toHub(Player player) {
        return gate != null && gate.toHub(player);
    }
}
