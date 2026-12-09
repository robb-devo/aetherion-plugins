package de.aetherion.pit.command;

import de.aetherion.pit.AetherionPit;
import de.aetherion.pit.hub.HubHolograms;
import de.aetherion.pit.npc.HubNpcService;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * {@code /pit}: the hub's small command (the name is from the old Pit). Players: spawn, play, path, top, discord,
 * modpack, feathers. Staff: event, welcome (a newcomer's welcome for yourself), feathers &lt;player&gt; &lt;n&gt;,
 * hubtest, setsafebox, placenpc, pasteschem.
 */
public final class PitCommand implements CommandExecutor, TabCompleter {

    private static final TextColor SOFT = TextColor.color(0xC9C2D6);
    private static final TextColor GOLD = TextColor.color(0xFFD86B);

    private final AetherionPit plugin;

    public PitCommand(AetherionPit plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        boolean admin = sender.hasPermission("aetherion.pit.admin");
        if (args.length >= 3 && args[0].equalsIgnoreCase("hubtest") && admin) {
            Player target = org.bukkit.Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage("No such player.");
                return true;
            }
            switch (args[2].toLowerCase(Locale.ROOT)) {
                case "discord" -> plugin.guide().discordBook(target);
                case "modpack" -> plugin.guide().modpackBook(target);
                // the test rig: what the player's own click on Wendell would do
                case "greeter" -> {
                    if (plugin.greeter() != null) {
                        plugin.greeter().clicked(target);
                    }
                }
                // a newcomer's whole welcome: title, card, arrows and bar to the moon gate, the dragon's greeting
                case "welcome" -> {
                    if (plugin.arrival() != null) {
                        plugin.arrival().replay(target);
                    }
                }
                default -> sender.sendMessage("hubtest <player> <discord|modpack|greeter|welcome>");
            }
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("event") && admin) {
            if (plugin.events() == null) {
                sender.sendMessage("Events are off.");
            } else if (args[1].equalsIgnoreCase("stop")) {
                plugin.events().end();
                sender.sendMessage("Stopped.");
            } else if (args[1].equalsIgnoreCase("check")) {
                sender.sendMessage(plugin.events().clearanceReport());
            } else {
                sender.sendMessage(plugin.events().start(args[1]) ? "Started " + args[1] + "." : "event <ship|dragon|greet|lanterns|stars|check|stop>");
            }
            return true;
        }
        if (args.length >= 3 && args[0].equalsIgnoreCase("feathers") && admin) {
            Player target = org.bukkit.Bukkit.getPlayerExact(args[1]);
            if (target == null || plugin.trails() == null) {
                sender.sendMessage("No such player.");
                return true;
            }
            try {
                plugin.trails().grant(target, Integer.parseInt(args[2]));
                sender.sendMessage(target.getName() + " now has " + plugin.trails().feathers(target) + " feathers.");
            } catch (NumberFormatException ex) {
                sender.sendMessage("feathers <player> <number>");
            }
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        boolean german = HubHolograms.german(player);
        if (args.length == 0) {
            player.sendMessage(Component.text(german
                    ? "/pit spawn · play · path · top · feathers · discord · modpack"
                    : "/pit spawn · play · path · top · feathers · discord · modpack", SOFT));
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "spawn", "hub" -> {
                Location spawn = plugin.safeZone().spawn();
                if (spawn == null) {
                    player.sendMessage("§cSpawn not configured.");
                    return true;
                }
                player.teleport(spawn);
            }
            case "play", "aetherion", "mmor" -> plugin.transfer().toAetherion(player);
            case "path", "skypath", "himmelspfad", "enter" -> plugin.guide().toSkyPath(player);
            case "shop", "outfitter", "ausstatter" -> plugin.guide().outfitterHint(player);
            case "top" -> plugin.guide().topCard(player);
            case "discord" -> plugin.guide().discordBook(player);
            case "modpack", "shader" -> plugin.guide().modpackBook(player);
            case "feathers", "federn" -> {
                int n = plugin.trails() == null ? 0 : plugin.trails().feathers(player);
                player.sendMessage(Component.text(" ✦ ", GOLD).append(Component.text(german
                        ? "Du hast " + n + " Federn. Der Himmelspfad und die Küken bringen welche, der Ausstatter tauscht sie."
                        : "You have " + n + " feathers. The Sky Path and the ducklings pay them, the outfitter trades them.", SOFT)));
            }
            case "welcome" -> {
                // staff: what somebody new gets, for yourself (title, card, arrows and bar to the moon gate, dragon)
                if (!admin) {
                    player.sendMessage("§cNo permission.");
                    return true;
                }
                if (plugin.arrival() != null) {
                    plugin.arrival().replay(player);
                }
            }
            case "setsafebox" -> {
                if (!admin) {
                    player.sendMessage("§cNo permission.");
                    return true;
                }
                if (args.length < 5) {
                    player.sendMessage("§c/pit setsafebox <minX> <maxX> <minZ> <maxZ>");
                    return true;
                }
                try {
                    double minX = Double.parseDouble(args[1]);
                    double maxX = Double.parseDouble(args[2]);
                    double minZ = Double.parseDouble(args[3]);
                    double maxZ = Double.parseDouble(args[4]);
                    plugin.getConfig().set("safe-zone.world", player.getWorld().getName());
                    plugin.getConfig().set("safe-zone.min-x", Math.min(minX, maxX));
                    plugin.getConfig().set("safe-zone.max-x", Math.max(minX, maxX));
                    plugin.getConfig().set("safe-zone.min-z", Math.min(minZ, maxZ));
                    plugin.getConfig().set("safe-zone.max-z", Math.max(minZ, maxZ));
                    plugin.saveConfig();
                    plugin.safeZone().reload();
                    player.sendMessage("§aSafe box = §f" + plugin.safeZone().describe());
                } catch (NumberFormatException ex) {
                    player.sendMessage("§cInvalid numbers.");
                }
            }
            case "placenpc" -> {
                if (!admin) {
                    player.sendMessage("§cNo permission.");
                    return true;
                }
                if (args.length < 2) {
                    player.sendMessage("§c/pit placenpc <aetherion|modpack|pit|discord|shop>");
                    return true;
                }
                String id = args[1].toLowerCase(Locale.ROOT);
                if (HubNpcService.station(id) == null) {
                    player.sendMessage("§cUnknown NPC. Use aetherion, modpack, pit, discord or shop.");
                    return true;
                }
                plugin.hubNpcs().place(id, player.getLocation());
                player.sendMessage("§aPlaced hub NPC §f" + id + "§a here.");
            }
            case "pasteschem" -> {
                if (!admin) {
                    player.sendMessage("§cNo permission.");
                    return true;
                }
                player.sendMessage("§ePasting hub schem (can lag a bit)…");
                boolean started = de.aetherion.pit.world.HubSchemPaster.pasteNow(plugin, true);
                if (!started) {
                    player.sendMessage("§cPaste did not start (already running or schem missing).");
                }
            }
            default -> player.sendMessage(Component.text("/pit spawn · play · path · top · feathers · discord · modpack", SOFT));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            Stream<String> opts = Stream.of("spawn", "play", "path", "top", "feathers", "modpack", "discord");
            if (sender.hasPermission("aetherion.pit.admin")) {
                opts = Stream.concat(opts, Stream.of("event", "welcome", "setsafebox", "placenpc", "pasteschem"));
            }
            String p = args[0].toLowerCase(Locale.ROOT);
            return opts.filter(o -> o.startsWith(p)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("event")) {
            String p = args[1].toLowerCase(Locale.ROOT);
            return Stream.of("ship", "dragon", "greet", "lanterns", "stars", "check", "stop").filter(o -> o.startsWith(p)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("placenpc")) {
            String p = args[1].toLowerCase(Locale.ROOT);
            return HubNpcService.STATIONS.stream().map(HubNpcService.Station::key)
                    .filter(o -> o.startsWith(p)).toList();
        }
        return List.of();
    }
}
