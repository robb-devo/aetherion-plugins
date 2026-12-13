package de.aetherion.core.command;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.exile.ExileQuay;
import de.aetherion.core.exile.Say;
import de.aetherion.core.network.ExileHost;
import de.aetherion.core.network.ExileLink;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code /exile} — go / return / replay cutscene / stop.
 * Open for go+return; replay/stop need admin (or being on exile).
 */
public final class ExileCommand implements CommandExecutor, TabCompleter {

    private final AetherionCore plugin;

    public ExileCommand(AetherionCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "go" : args[0].toLowerCase(Locale.ROOT);
        boolean consoleLike = !(sender instanceof Player);
        boolean admin = consoleLike || sender.hasPermission("aetherion.core.admin");
        // Staff: the boss vials the exile altars take (how players earn them comes later).
        // /exile vial <boss|all> [player] [amount]
        if ("vial".equals(sub) || "phiole".equals(sub)) {
            if (!admin) {
                sender.sendMessage("§cNo permission.");
                return true;
            }
            giveVials(sender, args);
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cPlayers only.");
            return true;
        }
        ExileLink link = plugin.exile();
        ExileHost host = plugin.exileHost();
        if (link == null) {
            player.sendMessage("§cExile link offline.");
            return true;
        }
        switch (sub) {
            case "go", "enter", "ferry" -> {
                if (link.isExileServer()) {
                    player.sendMessage(Say.t(player, "§8Exile §8» §7Already here. §f/exile return §7leaves.",
                            "§8Exil §8» §7Schon da. §f/exile return §7bringt dich zurück."));
                    return true;
                }
                de.aetherion.core.network.NetworkRouter router = plugin.router();
                if (router != null && de.aetherion.core.network.ServerNames.isHub(router.here())) {
                    // The lobby holds no character and no story: the road runs through the main world, which decides.
                    if (!router.travel(player, router.serverFor("main"), de.aetherion.core.network.RouteBook.Kind.COMMAND,
                            "exile go", null, "command:exile")) {
                        player.sendMessage("§7That road is closed right now — try again in a moment.");
                    }
                    return true;
                }
                ExileQuay quay = plugin.exileQuay();
                String no = quay == null ? null : quay.refusal(player);
                if (quay != null && quay.placed()) {
                    if (quay.near(player, 48)) {
                        quay.board(player, "command");
                    } else if (no == null) {
                        // Unlocked: straight across from anywhere, like every other road.
                        link.send(player);
                    } else {
                        player.sendMessage(Say.t(player, "§8Ferryman §8» §7", "§8Fährmann §8» §7") + no);
                        player.sendMessage(Say.t(player,
                                "§8Ferry §8» §7The ferry leaves from the Veil Quay, off the far east edge of the Borderlands, in the fog.",
                                "§8Fähre §8» §7Die Fähre legt am Schleierkai ab, am äußersten Ostrand der Borderlands, im Nebel."));
                    }
                    return true;
                }
                // No islet on this backend (isles, dungeons): a direct hop, but the story still decides who may cross.
                if (no != null) {
                    player.sendMessage(Say.t(player, "§8Ferryman §8» §7", "§8Fährmann §8» §7") + no);
                    return true;
                }
                link.send(player);
            }
            case "landing" -> {
                // Run on arrival back on the main world: step off the ferry at the Veil Quay (or the harbour).
                ExileQuay quay = plugin.exileQuay();
                if (quay != null && quay.placed()) {
                    quay.landHere(player);
                } else {
                    de.aetherion.core.api.HubAccess hub = de.aetherion.core.api.AetherServices.hub();
                    org.bukkit.Location harbour = hub == null ? null : hub.location("harbour");
                    if (harbour != null && harbour.getWorld() != null) {
                        player.teleport(harbour);
                    }
                }
            }
            case "setquay" -> {
                if (!player.hasPermission("aetherion.core.admin")) {
                    player.sendMessage("§cNo permission.");
                    return true;
                }
                ExileQuay quay = plugin.exileQuay();
                if (quay == null) {
                    player.sendMessage("§cThe Veil Quay lives on the main world, not on the exile backend.");
                    return true;
                }
                quay.setHere(player);
            }
            case "return", "leave", "back", "main" -> {
                if (link.isExileServer() && host != null && host.doors() != null
                        && !player.getWorld().getName().equalsIgnoreCase(plugin.getConfig().getString("exile.world", "aetherion_exile"))) {
                    org.bukkit.Location back = host.doors().returnPoint(player.getWorld().getName());
                    if (back != null) {
                        // Out of a boss world beside the island: back to its door, not off the island.
                        player.teleport(back);
                        return true;
                    }
                }
                if (!link.isExileServer()) {
                    // From any non-exile backend just refuse; from exile hop home.
                    if (plugin.link() != null && plugin.link().isMainWorld()) {
                        player.sendMessage(Say.t(player, "§8Exile §8» §7You're on Aetherion already.",
                                "§8Exil §8» §7Du bist schon auf Aetherion."));
                    } else {
                        link.returnToMain(player);
                    }
                    return true;
                }
                link.returnToMain(player);
            }
            case "replay", "cutscene" -> {
                if (host == null || host.arrival() == null) {
                    player.sendMessage("§cExile host offline (this isn't mmo-c).");
                    return true;
                }
                if (!link.isExileServer() && !player.hasPermission("aetherion.core.admin")) {
                    player.sendMessage("§cReplay only on the exile server.");
                    return true;
                }
                host.arrival().replay(player);
            }
            case "stop" -> {
                if (host != null && host.arrival() != null) {
                    host.arrival().stop(player);
                    player.sendMessage("§7Cutscene stopped.");
                }
            }
            case "where" -> {
                player.sendMessage("§8Exile §8» §7backend §f" + plugin.link().serverName()
                        + " §8· §7exile-server §f" + link.exileServer()
                        + (link.isExileServer() ? " §a(here)" : ""));
                if (plugin.exileQuay() != null) {
                    player.sendMessage(plugin.exileQuay().describe());
                }
            }
            default -> player.sendMessage("§7/exile §8[§7go · return · replay · stop · where"
                    + (player.hasPermission("aetherion.core.admin") ? " · setquay · vial" : "") + "§8]");
        }
        return true;
    }

    private void giveVials(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§7/exile vial <" + String.join("|", vialIds()) + "|all> [player] [amount]");
            return;
        }
        List<de.aetherion.core.exile.ExileVials.Vial> which = new ArrayList<>();
        if ("all".equalsIgnoreCase(args[1])) {
            which.addAll(de.aetherion.core.exile.ExileVials.ALL);
        } else {
            de.aetherion.core.exile.ExileVials.Vial v = de.aetherion.core.exile.ExileVials.byBoss(args[1]);
            if (v == null) {
                sender.sendMessage("§cUnknown boss §f" + args[1] + "§c: " + String.join(", ", vialIds()));
                return;
            }
            which.add(v);
        }
        Player target = args.length >= 3 ? org.bukkit.Bukkit.getPlayerExact(args[2]) : (sender instanceof Player p ? p : null);
        if (target == null) {
            sender.sendMessage("§cPlayer not online here.");
            return;
        }
        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(16, Integer.parseInt(args[3])));
            } catch (NumberFormatException ignored) {
            }
        }
        boolean german = Say.german(target);
        for (de.aetherion.core.exile.ExileVials.Vial v : which) {
            de.aetherion.core.api.Stash.overflow(target, target.getInventory() .addItem(de.aetherion.core.exile.ExileVials.create(v, amount, german)).values());
        }
        sender.sendMessage("§a" + which.size() + " vial kind(s) x" + amount + " → §f" + target.getName());
    }

    private static List<String> vialIds() {
        List<String> ids = new ArrayList<>();
        for (de.aetherion.core.exile.ExileVials.Vial v : de.aetherion.core.exile.ExileVials.ALL) {
            ids.add(v.boss());
        }
        return ids;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 2 && ("vial".equalsIgnoreCase(args[0]) || "phiole".equalsIgnoreCase(args[0]))
                && sender.hasPermission("aetherion.core.admin")) {
            List<String> out = new ArrayList<>();
            for (String id : vialIds()) {
                if (id.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add(id);
                }
            }
            if ("all".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                out.add("all");
            }
            return out;
        }
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        boolean admin = sender.hasPermission("aetherion.core.admin")
                || sender instanceof org.bukkit.command.ConsoleCommandSender;
        for (String s : admin
                ? List.of("go", "return", "replay", "stop", "where", "setquay", "vial")
                : List.of("go", "return", "replay", "stop", "where")) {
            if (s.startsWith(prefix)) {
                out.add(s);
            }
        }
        return out;
    }
}
