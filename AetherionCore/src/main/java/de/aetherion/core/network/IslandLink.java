package de.aetherion.core.network;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.ProgressAccess;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.server.ServerLoadEvent;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code /island}, {@code /guild}, {@code /friend} on every character backend that does not run
 * AetherionGuilds itself (mmo-r after the migration, mmo-c, mmo-d): the player crosses to the island
 * backend (mmo-i) and the command runs there on arrival — home, menu, build tool, visit, all of it.
 *
 * <p>Registered at server load, only for labels nobody else took. Never on mmo-i (Guilds answers there)
 * and never on the hub. The Items manager buttons call the same commands.
 *
 * <p>Island worlds left on disk from before the move ({@code network.islands.old-worlds}) are closed: whoever logged
 * off there wakes at spawn, and nothing teleports into them; both get the way to the isles instead.
 */
public final class IslandLink implements Listener {

    private static volatile boolean remote;

    private final AetherionCore plugin;
    private final NetworkRouter router;
    private final List<Command> registered = new ArrayList<>();
    private final Set<UUID> nudged = ConcurrentHashMap.newKeySet();
    private final File nudgeFile;
    private boolean nudgeDirty;
    private final Set<String> oldWorlds = new HashSet<>();

    public IslandLink(AetherionCore plugin, NetworkRouter router) {
        this.plugin = plugin;
        this.router = router;
        this.nudgeFile = new File(plugin.getDataFolder(), "island-nudges.yml");
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /** True when this backend sends {@code /island} & co. to the island backend (Items asks before greying buttons). */
    public static boolean remoteAvailable() {
        return remote;
    }

    public String islandsServer() {
        return router.serverFor("islands");
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (!registered.isEmpty()) {
            return;
        }
        String here = router.here();
        if (!plugin.getConfig().getBoolean("network.islands.route-commands", true)) {
            plugin.getLogger().info("[Isles] /island routing off by config.");
            return;
        }
        if (Bukkit.getPluginManager().getPlugin("AetherionGuilds") != null) {
            plugin.getLogger().info("[Isles] AetherionGuilds runs on " + here + " — /island stays local.");
            return;
        }
        if (ServerNames.isIslands(here) || ServerNames.isHub(here) || !ServerNames.isCharacterBackend(here)) {
            return;
        }
        CommandMap map = Bukkit.getCommandMap();
        register(map, new Shim("island", "Your island (crosses to the Isles)", List.of("is", "insel", "aetherisland"),
                List.of("create", "home", "menu", "build", "tool", "production", "land", "belts", "tier", "guide", "done")));
        register(map, new Shim("guild", "Your guild (crosses to the Isles)", List.of("g", "gilde", "aetherguild"),
                List.of("create", "invite", "accept", "deny", "leave", "kick", "rank", "home", "project", "build",
                        "land", "belts", "disband", "menu", "quarry")));
        // friends stay here (2026-12-06, Robb: the journal's Friends button sent him to the Isles' dock): the page
        // and the requests work on every server, only a visit crosses
        register(map, new FriendShim());
        remote = !registered.isEmpty();
        if (remote) {
            List<String> old = plugin.getConfig().isSet("network.islands.old-worlds")
                    ? plugin.getConfig().getStringList("network.islands.old-worlds") : List.of("aether_islands", "aether_guilds");
            for (String name : old) {
                if (name != null && !name.isBlank()) {
                    oldWorlds.add(name.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        plugin.getLogger().info("[Isles] " + here + " routes /island /guild /friend → " + islandsServer()
                + " (" + registered.size() + " command(s)).");
        if (remote && ServerNames.isMain(here) && plugin.getConfig().getBoolean("network.islands.nudge", true)) {
            loadNudges();
            Bukkit.getScheduler().runTaskTimer(plugin, this::nudgeTick, 20L * 30, 20L * 30);
        }
    }

    private void register(CommandMap map, Shim shim) {
        if (map.getCommand(shim.getName()) != null) {
            plugin.getLogger().warning("[Isles] /" + shim.getName() + " is taken by another plugin here — not routed.");
            return;
        }
        List<String> free = new ArrayList<>();
        for (String alias : shim.wanted) {
            if (map.getCommand(alias) == null) {
                free.add(alias);
            }
        }
        shim.setAliases(free);
        map.register("aetherioncore", shim);
        registered.add(shim);
    }

    /** Best effort on disable (Paper exposes the known-command map). */
    public void unregister() {
        if (registered.isEmpty()) {
            return;
        }
        try {
            var known = Bukkit.getCommandMap().getKnownCommands();
            for (Command command : registered) {
                known.values().removeIf(value -> value == command);
                command.unregister(Bukkit.getCommandMap());
            }
        } catch (RuntimeException ignored) {
            // shutting down anyway
        }
        registered.clear();
        remote = false;
        saveNudges();
    }

    private boolean gate(Player player, String label) {
        if (player.hasPermission("aetherion.guild.admin")) {
            return true;
        }
        ProgressAccess progress = AetherServices.progress();
        if (progress == null) {
            return true;
        }
        try {
            if (label.equals("island") && !progress.island(player)) {
                player.sendMessage(progress.islandHint());
                return false;
            }
            // Joining a guild opens with the island (Level 20), as /guild on the Isles allows it;
            // founding one still checks Level 75 over there.
            if (label.equals("guild") && !progress.island(player) && !progress.guild(player)) {
                player.sendMessage(progress.islandHint());
                player.sendMessage("§7Guilds take members from §fLevel 20§7, founding one opens at §fLevel 75§7.");
                return false;
            }
        } catch (RuntimeException ex) {
            return true;
        }
        return true;
    }

    private class Shim extends Command {

        private final List<String> wanted;
        private final List<String> subs;

        Shim(String name, String description, List<String> aliases, List<String> subs) {
            super(name, description, "/" + name, List.of());
            this.wanted = aliases;
            this.subs = subs;
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] args) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Players only.");
                return true;
            }
            String canonical = getName();
            if (!(args.length > 0 && args[0].equalsIgnoreCase("admin")) && !gate(player, canonical)) {
                return true;
            }
            if (nudged.add(player.getUniqueId())) {
                nudgeDirty = true;
            }
            String replay = canonical + (args.length == 0 ? "" : " " + String.join(" ", args));
            String target = islandsServer();
            // Success has to reach the client before Connect drops this backend, or the line stays red.
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (!router.travel(player, target, RouteBook.Kind.COMMAND, replay, NetworkRouter.DEPART_ISLANDS, canonical)) {
                    player.sendMessage("§7The isles are out of reach right now — try again in a moment.");
                }
            });
            return true;
        }

        @Override
        public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
            if (args.length == 1) {
                String prefix = args[0].toLowerCase(Locale.ROOT);
                return subs.stream().filter(sub -> sub.startsWith(prefix)).toList();
            }
            if (args.length == 2) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                        .toList();
            }
            return List.of();
        }
    }

    /** {@code /friend}: the friends page and requests here (one list for the network), {@code visit} crosses. */
    private final class FriendShim extends Shim {

        private de.aetherion.core.social.FriendsPage page;

        FriendShim() {
            super("friend", "Friends, requests and island visits", List.of("friends", "freund", "freunde"),
                    List.of("add", "accept", "deny", "remove", "visit", "list"));
        }

        private de.aetherion.core.social.FriendsPage page() {
            if (page == null) {
                page = de.aetherion.core.social.FriendsPage.start(plugin, (player, name) -> visit(player, name));
            }
            return page;
        }

        private void visit(Player player, String name) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && !router.travel(player, islandsServer(), RouteBook.Kind.COMMAND, "friend visit " + name,
                        NetworkRouter.DEPART_ISLANDS, "friend")) {
                    player.sendMessage(t(player, "§7The isles are out of reach right now, try again in a moment.",
                            "§7Die Inseln sind gerade nicht erreichbar, versuch es gleich noch mal."));
                }
            });
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] args) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Players only.");
                return true;
            }
            if (!de.aetherion.core.social.FriendBook.available()) {
                return super.execute(sender, label, args);
            }
            String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
            String name = args.length > 1 ? args[1] : null;
            UUID me = player.getUniqueId();
            switch (sub) {
                case "list", "menu" -> page().open(player);
                case "visit" -> {
                    if (name == null) {
                        page().open(player);
                    } else {
                        visit(player, name);
                    }
                }
                case "add" -> {
                    if (name == null) {
                        player.sendMessage(t(player, "§7/friend add <name>", "§7/friend add <Name>"));
                        return true;
                    }
                    Player here = Bukkit.getPlayerExact(name);
                    OfflinePlayer other = here != null ? here : Bukkit.getOfflinePlayerIfCached(name);
                    if (other == null || other.getUniqueId().equals(me)) {
                        player.sendMessage(t(player, "§7Nobody by that name has played here yet.",
                                "§7Niemand mit diesem Namen war schon hier."));
                        return true;
                    }
                    String otherName = other.getName() == null ? name : other.getName();
                    if (!de.aetherion.core.social.FriendBook.ask(me, player.getName(), other.getUniqueId(), otherName)) {
                        player.sendMessage(t(player, "§7Already friends, or your list is full.",
                                "§7Schon befreundet, oder deine Liste ist voll."));
                        return true;
                    }
                    player.sendMessage(t(player, "§7Request sent to §f" + otherName + "§7.", "§7Anfrage an §f" + otherName + " §7geschickt."));
                    if (here != null) {
                        de.aetherion.core.api.HudNotes.whisper(here, de.aetherion.core.api.BarChrome.Icon.ARROW,
                                net.kyori.adventure.text.Component.text(t(here, "Friend request", "Freundschaftsanfrage"),
                                        net.kyori.adventure.text.format.NamedTextColor.WHITE),
                                net.kyori.adventure.text.format.NamedTextColor.GRAY,
                                List.of(net.kyori.adventure.text.Component.text(player.getName() + t(here, " · /friend", " · /friend"),
                                        net.kyori.adventure.text.format.NamedTextColor.GRAY)), 120);
                    }
                }
                case "accept", "deny", "remove" -> {
                    UUID other = name == null ? null : de.aetherion.core.social.FriendBook.byName(me, name);
                    boolean done = other != null && switch (sub) {
                        case "accept" -> de.aetherion.core.social.FriendBook.accept(me, player.getName(), other);
                        case "deny" -> de.aetherion.core.social.FriendBook.deny(me, other);
                        default -> de.aetherion.core.social.FriendBook.remove(me, other);
                    };
                    if (!done) {
                        page().open(player);
                        return true;
                    }
                    player.sendMessage(switch (sub) {
                        case "accept" -> t(player, "§7You and §f" + name + " §7are friends now.", "§7Du und §f" + name + " §7seid jetzt befreundet.");
                        case "deny" -> t(player, "§7Request declined.", "§7Anfrage abgelehnt.");
                        default -> t(player, "§f" + name + " §7is off your list.", "§f" + name + " §7ist nicht mehr auf deiner Liste.");
                    });
                }
                default -> page().open(player);
            }
            return true;
        }
    }

    private static String t(Player player, String en, String de) {
        de.aetherion.core.api.LangAccess lang = AetherServices.lang();
        return lang != null && lang.german(player) ? de : en;
    }

    // ------------------------------------------------------------------ old island worlds (closed)

    private boolean oldWorld(World world) {
        return remote && world != null && oldWorlds.contains(world.getName().toLowerCase(Locale.ROOT));
    }

    private void pointToIsles(Player player) {
        player.sendMessage(LegacyComponentSerializer.legacySection()
                .deserialize("§a✦ §7Islands live on the Isles now. §a§n[Sail to your island]")
                .clickEvent(ClickEvent.runCommand("/island"))
                .hoverEvent(HoverEvent.showText(Component.text("/island"))));
    }

    /** Logged off on an island back when the isles lived here: wake at spawn (after the character has landed). */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (oldWorlds.isEmpty() || !remote) {
            return;
        }
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline() || !oldWorld(player.getWorld())) {
                return;
            }
            World main = Bukkit.getWorlds().get(0);
            player.teleport(main.getSpawnLocation(), PlayerTeleportEvent.TeleportCause.PLUGIN);
            player.setFallDistance(0f);
            pointToIsles(player);
            plugin.getLogger().info("[Isles] " + player.getName() + " woke in old island world here, sent to spawn.");
        }, 40L);
    }

    /** Homes and warps that still point into an old island world lead nowhere. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null || !oldWorld(event.getTo().getWorld()) || oldWorld(event.getFrom().getWorld())
                || event.getPlayer().hasPermission("aetherion.guild.admin")) {
            return;
        }
        event.setCancelled(true);
        pointToIsles(event.getPlayer());
    }

    // ------------------------------------------------------------------ one-time nudge (main world)

    /**
     * Guilds' unlock beat (title, chime, starter pick) plays on the isles at the first visit. On the main
     * world, where people level, a single clickable line points there once the island gate opens.
     */
    private void nudgeTick() {
        ProgressAccess progress = AetherServices.progress();
        if (progress == null) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (nudged.contains(id)) {
                continue;
            }
            boolean open;
            try {
                open = progress.island(player);
            } catch (RuntimeException ex) {
                continue;
            }
            if (!open) {
                continue;
            }
            nudged.add(id);
            nudgeDirty = true;
            Component line = LegacyComponentSerializer.legacySection()
                    .deserialize("§a✦ §7A patch of sky is yours to claim. §a§n[Sail to your island]")
                    .clickEvent(ClickEvent.runCommand("/island"))
                    .hoverEvent(HoverEvent.showText(Component.text("/island")));
            player.sendMessage(line);
        }
        if (nudgeDirty) {
            saveNudges();
        }
    }

    private void loadNudges() {
        if (!nudgeFile.isFile()) {
            return;
        }
        for (String raw : YamlConfiguration.loadConfiguration(nudgeFile).getStringList("nudged")) {
            try {
                nudged.add(UUID.fromString(raw.trim()));
            } catch (IllegalArgumentException ignored) {
                // skip
            }
        }
    }

    private void saveNudges() {
        if (!nudgeDirty) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        List<String> ids = new ArrayList<>();
        for (UUID id : nudged) {
            ids.add(id.toString());
        }
        yaml.set("nudged", ids);
        try {
            de.aetherion.core.persist.AtomicYaml.save(yaml, nudgeFile, plugin.getLogger());
            nudgeDirty = false;
        } catch (IOException ex) {
            plugin.getLogger().warning("[Isles] Could not save island-nudges.yml: " + ex.getMessage());
        }
    }
}
