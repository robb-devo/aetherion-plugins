package de.aetherion.core;

import de.aetherion.core.command.ExileCommand;
import de.aetherion.core.command.NetworkRestartCommand;
import de.aetherion.core.command.WipeCommand;
import de.aetherion.core.command.TransferCommand;
import de.aetherion.core.moderation.RaidBans;
import de.aetherion.core.moderation.RaidMenu;
import de.aetherion.core.moderation.RaidRoster;
import de.aetherion.core.network.CharacterHost;
import de.aetherion.core.network.ExileHost;
import de.aetherion.core.network.ExileLink;
import de.aetherion.core.network.IslandLink;
import de.aetherion.core.network.IslandsHost;
import de.aetherion.core.network.MainCommandRouter;
import de.aetherion.core.network.MainWorldLink;
import de.aetherion.core.network.NetworkRouter;
import de.aetherion.core.network.RouteBook;
import de.aetherion.core.network.ServerNames;
import de.aetherion.core.network.TransferSnapshotStore;
import de.aetherion.core.shutdown.ShutdownCountdown;
import de.aetherion.core.wipe.BetaWipe;
import de.aetherion.core.wipe.NetworkWipeWatch;
import de.aetherion.core.world.VoidChunkGenerator;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Shared library plugin. Loads first. Does not tick the game.
 *
 * <p>Keeps network transfer helpers ({@link MainWorldLink} / Core {@link TransferSnapshotStore})
 * for backends that do not run AetherionDungeons (Hub). MMO-R/MMO-D also keep Dungeons transfer.
 * Exile hops ({@link ExileLink} / {@link ExileHost}) live here so MMO-C can host the island.
 *
 * <p>Network wiring: {@link NetworkRouter} moves players between mmo-r / mmo-d / mmo-c / mmo-i (character v6 +
 * route) through one {@link CharacterHost} per backend: Dungeons builds it where it runs, Core arms its own on
 * mmo-c / mmo-i. {@link IslandLink} sends {@code /island} & co. to mmo-i from backends without Guilds;
 * {@link IslandsHost} lands arrivals on their island there.
 */
public final class AetherionCore extends JavaPlugin {

    private static AetherionCore instance;
    private BetaWipe betaWipe;
    private NetworkWipeWatch networkWipeWatch;
    private MainWorldLink link;
    private de.aetherion.core.tab.TabFrame tabFrame;
    private de.aetherion.core.world.AmbientBirds ambientBirds;
    private TransferSnapshotStore snapshots;
    private ExileLink exile;
    private ExileHost exileHost;
    private CharacterHost characterHost;
    private NetworkRouter router;
    private IslandLink islandLink;
    private IslandsHost islandsHost;
    private de.aetherion.core.world.WorldDecor worldDecor;
    private de.aetherion.core.world.WorldSeats worldSeats;
    private de.aetherion.core.world.DoorSwing doorSwing;
    private de.aetherion.core.world.scene.SceneEngine sceneEngine;
    private de.aetherion.core.exile.ExileQuay exileQuay;
    private RaidRoster raidRoster;
    private RaidBans raidBans;

    public static AetherionCore get() {
        return instance;
    }

    @Override
    public void onLoad() {
        instance = this;
        saveDefaultConfig();
        reloadConfig();
        betaWipe = new BetaWipe(this);
        if (betaWipe.isPending()) {
            betaWipe.run();
            betaWipe.clearPending();
        }
    }

    @Override
    public void onEnable() {
        if (betaWipe == null) {
            betaWipe = new BetaWipe(this);
        }
        getLogger().info("Wipe paths: " + betaWipe.layout().describe());
        // FancyNpcs' "You're currently on cooldown" chat line stays off (once every plugin is up)
        getServer().getScheduler().runTask(this, () -> {
            if (de.aetherion.core.npc.FancyNpcFacade.isAvailable()
                    && !de.aetherion.core.npc.FancyNpcFacade.quietCooldownMessage()) {
                getLogger().info("FancyNpcs: no switch for the interaction cooldown message found in this version;"
                        + " set disable_interaction_cooldown_message: true in its config.yml.");
            }
        });
        // first listener of all: a wiped player is forgotten here before the character host lays anything out
        getServer().getPluginManager().registerEvents(new de.aetherion.core.wipe.PlayerWipes(this), this);
        networkWipeWatch = new NetworkWipeWatch(this, betaWipe);
        WipeCommand wipeCommand = new WipeCommand(this, betaWipe, networkWipeWatch);
        PluginCommand wipe = getCommand("wipe");
        if (wipe != null) {
            wipe.setExecutor(wipeCommand);
            wipe.setTabCompleter(wipeCommand);
        }

        PluginCommand report = getCommand("report");
        if (report != null) {
            report.setExecutor(new de.aetherion.core.command.ReportCommand(this));
        }

        NetworkRestartCommand restartCommand = new NetworkRestartCommand(this);
        PluginCommand aenet = getCommand("aenet");
        if (aenet != null) {
            aenet.setExecutor(restartCommand);
            aenet.setTabCompleter(restartCommand);
        }

        networkWipeWatch.start();

        snapshots = new TransferSnapshotStore(this);
        link = new MainWorldLink(this, snapshots);
        String here = link.serverName();
        // one language for the whole network, asked once on the hub (2026-11-29)
        de.aetherion.core.network.NetworkLang.init(this);
        de.aetherion.core.social.FriendBook.init(this);
        // who is where in the network, and a note when a friend arrives or leaves (2026-12-17)
        de.aetherion.core.social.Presence.init(this, link::serverName);
        de.aetherion.core.social.FriendNotices.install();
        // one party for the whole network, and lines that reach a member on another server (2026-12-17)
        de.aetherion.core.social.PartyBook.init(this);
        de.aetherion.core.social.Mailbox.init(this);
        de.aetherion.core.social.PartyLink.install(this);
        // no "joined / left the game" lines: a change of server is no coming and going (2026-12-17)
        getServer().getPluginManager().registerEvents(new de.aetherion.core.social.QuietComings(), this);
        de.aetherion.core.network.LanguagePicker.start(this, here);
        characterHost = CharacterHost.createIfApplicable(this, here, snapshots.directory());
        router = new NetworkRouter(this, link, new RouteBook(this, snapshots.directory()), characterHost);
        new MainCommandRouter(this, router);
        // the tab list's header and footer, drawn by the pack, on every backend (2026-12-06)
        tabFrame = de.aetherion.core.tab.TabFrame.install(this, link::serverName);
        // the Lullvane client says which keys the player uses, so hints name the right one (2026-12-09)
        de.aetherion.core.api.ClientKeys.install(this);
        de.aetherion.core.api.ClientHotspots.install(this);
        islandLink = new IslandLink(this, router);
        if (ServerNames.isIslands(here)) {
            islandsHost = new IslandsHost(this, router);
        }
        exile = new ExileLink(this, link, snapshots);
        exileHost = new ExileHost(this, exile, snapshots);
        if (!exile.isExileServer() && !ServerNames.isMines(here) && !ServerNames.isTutorial(here)) {
            // The Veil Quay islet (ferry departure) lives on the main world; idle until /exile setquay placed it.
            // The mine server carries mmo-r's config copy, so it must never build the islet into its own world;
            // the tutorial isle has a ferry of its own and no way to the exile.
            exileQuay = new de.aetherion.core.exile.ExileQuay(this, exile);
        }

        ExileCommand exileCommand = new ExileCommand(this);
        PluginCommand exileCmd = getCommand("exile");
        if (exileCmd != null) {
            exileCmd.setExecutor(exileCommand);
            exileCmd.setTabCompleter(exileCommand);
        }

        TransferCommand transferCommand = new TransferCommand(this);
        PluginCommand transferCmd = getCommand("aetransfer");
        if (transferCmd != null) {
            transferCmd.setExecutor(transferCommand);
            transferCmd.setTabCompleter(transferCommand);
        }

        // Raid menu: rosters and IP bans shared by every backend through <shared>/moderation.
        java.io.File shared = betaWipe.layout().sharedRoot(true);
        java.io.File moderation = new java.io.File(shared != null ? shared : getDataFolder(), "moderation");
        raidRoster = new RaidRoster(this, moderation);
        raidBans = new RaidBans(this, moderation);
        raidRoster.start();
        raidBans.start();
        RaidMenu raidMenu = new RaidMenu(this, raidRoster, raidBans);
        PluginCommand raidCmd = getCommand("raidban");
        if (raidCmd != null) {
            raidCmd.setExecutor(raidMenu);
            raidCmd.setTabCompleter(raidMenu);
        }

        de.aetherion.core.api.BarChrome.enabled(getConfig().getBoolean("bars.pack-glyphs", true));
        // One HUD manager for the network: one bar at the top, the rest under the compass, timing moments under the
        // crosshair (HudTop, HudFocus, ActionBarLane; drawn by AetherionItems).
        de.aetherion.core.api.HudTop.install(this);
        PluginCommand hudCmd = getCommand("aehud");
        if (hudCmd != null) {
            de.aetherion.core.command.HudCommand hud = new de.aetherion.core.command.HudCommand(this);
            hudCmd.setExecutor(hud);
            hudCmd.setTabCompleter(hud);
        }
        // After every plugin is up: ProtocolLib may enable after Core. The damage-heart cap is always on; the diet is opt-in.
        Bukkit.getScheduler().runTask(this, () -> {
            if (Bukkit.getPluginManager().isPluginEnabled("ProtocolLib")) {
                de.aetherion.core.api.ParticleDiet.install(this, getConfig().getConfigurationSection("particles"),
                        getConfig().getBoolean("particles.diet", false));
                // the recipe toast slid over the compass: recipes still go into the book, without it (Robb 11-29)
                if (getConfig().getBoolean("hud.quiet-recipe-toasts", true)) {
                    de.aetherion.core.api.RecipeToasts.install(this);
                }
                // no chat lines through a film: they wait until it is over (Robb 2026-12-05)
                if (getConfig().getBoolean("hud.film-quiet-chat", true)) {
                    de.aetherion.core.api.FilmQuiet.install(this);
                }
                // the chat is for people: every other plugin line goes to the caption plate (Robb 2026-12-05)
                if (getConfig().getBoolean("hud.chat-gate", true)) {
                    de.aetherion.core.api.ChatGate.install(this);
                }
                // a rider's steering keys, for a mount's gallop (Robb 2026-12-05)
                de.aetherion.core.api.RideInput.install(this);
                // a fight that is one player's own is heard by that player alone (Robb 2026-12-06: the crab arena)
                de.aetherion.core.api.SoundVeilNet.install(this);
                // full-window pages (the skill trees, 2026-12-11): the inventory rows under them show the page
                de.aetherion.core.api.InventoryVeil.install(this);
                // the Journal's pages come in softly: new lines fade in, the call ring breathes (2026-12-12)
                de.aetherion.core.api.PageMotion.install(this);
            }
        });
        if (getConfig().getBoolean("hud.film-quiet-chat", true)) {
            Bukkit.getPluginManager().registerEvents(new de.aetherion.core.api.FilmQuietChat(), this);
        }
        // kit menus have their Back on the book's folded corner; the click is handed on to the menu's own slot
        de.aetherion.core.api.ChromeBack.install(this);
        // a film holds its viewer on the lens: sneak does not drop the camera (all films, not only the Exile's)
        Bukkit.getPluginManager().registerEvents(new de.aetherion.core.exile.CineCamGuard(), this);
        Bukkit.getPluginManager().registerEvents(new ShutdownCountdown(this), this);
        // model props a world brings along in its decor.json (Morningbell's lamps and stalls); none, no cost
        if (getConfig().getBoolean("decor.enabled", true)) {
            worldDecor = new de.aetherion.core.world.WorldDecor(this);
            worldDecor.start();
            // and the places to sit that file lists (the Mining Isle's benches and stools)
            worldSeats = new de.aetherion.core.world.WorldSeats(this);
            worldSeats.start();
        }
        // our doors (the pack's oak, spruce, dark oak and warped doors) glide open and shut; doors.swing: false snaps
        if (getConfig().getBoolean("doors.swing", true)) {
            doorSwing = new de.aetherion.core.world.DoorSwing(this);
            doorSwing.start();
        }
        // the moving half a world brings in its scenes.json (the main island's cog, boats, lamps by the hour); none,
        // no cost; switched off (scenes.enabled) its lamps burn and nothing moves
        sceneEngine = new de.aetherion.core.world.scene.SceneEngine(this, worldDecor);
        sceneEngine.start();
        PluginCommand sceneCmd = getCommand("scene");
        if (sceneCmd != null) {
            de.aetherion.core.world.scene.SceneCommand scenes = new de.aetherion.core.world.scene.SceneCommand(sceneEngine);
            sceneCmd.setExecutor(scenes);
            sceneCmd.setTabCompleter(scenes);
        }
        Bukkit.getPluginManager().registerEvents(new de.aetherion.core.exile.ExileVials(), this);
        Bukkit.getPluginManager().registerEvents(new de.aetherion.core.exile.ExileSummons(this), this);
        // small birds now and then, flying past or sitting about, on every server (Robb 2026-12-06)
        ambientBirds = de.aetherion.core.world.AmbientBirds.start(this);
        // a death on a skill isle brings one back to that isle, not to the capital
        Bukkit.getPluginManager().registerEvents(new de.aetherion.core.world.RespawnWhere(), this);
        // no villagers anywhere on the network: every NPC is a FancyNpcs person (Robb 2026-12-02)
        de.aetherion.core.npc.NoVillagers.install(this);
        // no animal comes on its own, on any server (Robb 2026-12-18): natural animal spawns refused everywhere
        de.aetherion.core.world.NoWildAnimals.install(this);
        // monsters take every hit: no hurt window, so a pet's scratch never swallows a swing (Robb 2026-12-18)
        de.aetherion.core.combat.NoHurtCooldown.install(this);
        getLogger().info("Shared keys and hit flags ready. Game plugins keep the loop.");
        getLogger().info("ShutdownCountdown armed (10→8→6→4→2). Bypass: stop now|force.");
        getLogger().info("Exile link → " + exile.exileServer()
                + (exile.isExileServer() ? " (this backend hosts exile)" : ""));
        getLogger().info("Network here=" + here
                + " transport=" + (characterHost != null ? "core" : "plugin/none")
                + (islandsHost != null ? " (island host)" : ""));
    }

    public MainWorldLink link() {
        return link;
    }

    public TransferSnapshotStore snapshots() {
        return snapshots;
    }

    public ExileLink exile() {
        return exile;
    }

    public ExileHost exileHost() {
        return exileHost;
    }

    /** Cross-backend travel (character + route). Never null after enable. */
    public NetworkRouter router() {
        return router;
    }

    /** Core's character host on mmo-c / mmo-i, else null (Dungeons owns it on mmo-r / mmo-d). */
    public CharacterHost characterHost() {
        return characterHost;
    }

    public IslandsHost islandsHost() {
        return islandsHost;
    }

    /** The Veil Quay (ferry departure) on non-exile backends; null on mmo-c. */
    public de.aetherion.core.exile.ExileQuay exileQuay() {
        return exileQuay;
    }

    @Override
    public void onDisable() {
        de.aetherion.core.api.HudTop.uninstall();
        if (ambientBirds != null) {
            ambientBirds.stop();
        }
        if (tabFrame != null) {
            tabFrame.uninstall();
        }
        if (exileQuay != null) {
            exileQuay.shutdown();
        }
        if (exileHost != null) {
            exileHost.shutdown();
        }
        if (characterHost != null) {
            // Usually already done when the first data plugin went down; idempotent per player.
            characterHost.flushAllOnDisable();
        }
        if (islandLink != null) {
            islandLink.unregister();
        }
        if (networkWipeWatch != null) {
            networkWipeWatch.stop();
        }
        if (raidRoster != null) {
            raidRoster.stop();
        }
        if (raidBans != null) {
            raidBans.stop();
        }
        if (sceneEngine != null) {
            sceneEngine.stop();
            sceneEngine = null;
        }
        if (doorSwing != null) {
            doorSwing.shutdown();
            doorSwing = null;
        }
        if (worldSeats != null) {
            worldSeats.stop();
        }
        if (worldDecor != null) {
            worldDecor.stop();
        }
        if (instance == this) {
            instance = null;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("§8AetherionCore §7" + getPluginMeta().getVersion() + " §8· §7keys only, no tick.");
        return true;
    }

    /**
     * Island / dungeon void worlds (bukkit.yml / Multiverse {@code AetherionCore:void}). Available at STARTUP so
     * Multiverse can load {@code aether_islands} / {@code aether_guilds} as real void before Guilds enables.
     */
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        return new VoidChunkGenerator();
    }
}
