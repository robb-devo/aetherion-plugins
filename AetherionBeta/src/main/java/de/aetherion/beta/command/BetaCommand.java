package de.aetherion.beta.command;

import de.aetherion.beta.AetherionBeta;
import de.aetherion.beta.BetaLang;
import de.aetherion.beta.Texts;
import de.aetherion.beta.data.BetaPlayerData;
import de.aetherion.beta.menu.AdminBetaMenu;
import de.aetherion.beta.menu.BetaMenus;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class BetaCommand implements CommandExecutor, TabCompleter {

    private final AetherionBeta plugin;

    public BetaCommand(AetherionBeta plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        // Robb 2026-12-19: /beta is the Beta Journal for everyone (the courier says so); staff tools behind it
        if (args.length == 0 || !player.hasPermission("aetherion.beta.admin")) {
            BetaMenus.open(plugin, player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "npc" -> {
                if (args.length < 2) {
                    player.sendMessage("§e/beta npc place §8| §e/beta npc remove");
                    return true;
                }
                if (args[1].equalsIgnoreCase("place")) {
                    plugin.npcs().placeAnchor(player.getLocation(), player);
                    player.sendMessage("§aPatch Courier set here. Everyone sees him and can always talk to him.");
                    return true;
                }
                if (args[1].equalsIgnoreCase("remove")) {
                    plugin.npcs().clearAnchor();
                    player.sendMessage("§eBeta guide removed.");
                    return true;
                }
                player.sendMessage("§e/beta npc place §8| §e/beta npc remove");
            }
            case "board", "admin" -> AdminBetaMenu.openRoot(plugin, player);
            case "checklist", "journal" -> BetaMenus.open(plugin, player);
            case "book" -> {
                BetaPlayerData data = plugin.store().get(player.getUniqueId());
                BetaLang lang = data.langOr(BetaLang.EN);
                plugin.npcs().giveBook(player, data, lang);
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.npcs().respawnAll();
                player.sendMessage("§aAetherionBeta reloaded.");
            }
            case "reset" -> {
                if (args.length < 2) {
                    player.sendMessage("§e/beta reset <player>");
                    return true;
                }
                org.bukkit.OfflinePlayer target = org.bukkit.Bukkit.getOfflinePlayer(args[1]);
                if (target.getUniqueId() == null) {
                    player.sendMessage("§cUnknown player.");
                    return true;
                }
                plugin.store().reset(target.getUniqueId());
                player.sendMessage("§aReset beta data for §f" + (target.getName() != null ? target.getName() : args[1]) + "§a.");
            }
            default -> player.sendMessage("§e/beta §8| §e/beta board §8| §e/beta npc place §8| §e/beta book §8| §e/beta reset <player> §8| §e/beta reload");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("aetherion.beta.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(args[0], Arrays.asList("board", "npc", "book", "reload", "reset"));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("npc")) {
            return filter(args[1], Arrays.asList("place", "remove"));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
            List<String> names = new ArrayList<>();
            for (org.bukkit.entity.Player online : org.bukkit.Bukkit.getOnlinePlayers()) {
                names.add(online.getName());
            }
            return filter(args[1], names);
        }
        return List.of();
    }

    private static List<String> filter(String input, List<String> options) {
        String needle = input.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(needle)) {
                out.add(option);
            }
        }
        return out;
    }
}
