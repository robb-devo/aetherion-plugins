package de.aetherion.tutorial;

import de.aetherion.tutorial.isle.Isle;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * {@code /tutorial} is the players' command (visit the island from the main world, leave a visit on the island);
 * {@code /morningbell} is the staff tool for looking at and steering a lesson.
 */
final class TutorialCommand implements TabExecutor {

    private static final List<String> STAFF = List.of("status", "done", "step", "next", "reset", "skip", "tp", "marks", "boss", "visit", "poke", "free", "ferry");

    private final TutorialPlugin plugin;

    TutorialCommand(TutorialPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("tutorial")) {
            return players(sender, args);
        }
        if (!sender.hasPermission(TutorialPlugin.ADMIN)) {
            sender.sendMessage("§cNo permission.");
            return true;
        }
        return staff(sender, args);
    }

    // ------------------------------------------------------------------ /tutorial

    private boolean players(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only. Staff: /morningbell");
            return true;
        }
        if (plugin.arrival() != null) {
            // on the mainland: the ferry back to the island with one's own character, or the lessons once more
            if (args.length > 0 && (args[0].equalsIgnoreCase("replay") || args[0].equalsIgnoreCase("nochmal"))) {
                plugin.arrival().replay(player);
            } else {
                plugin.arrival().visit(player);
            }
            return true;
        }
        Isle isle = plugin.isle();
        if (isle == null) {
            player.sendMessage(Txt.t(player, "§7The island is reached from the lobby or the mainland: §f/tutorial §7there.",
                    "§7Zur Insel geht es von der Lobby oder vom Festland: dort §f/tutorial§7."));
            return true;
        }
        if (args.length > 1 && args[0].equalsIgnoreCase("pick")) {
            // the click on an answer that was offered in the chat (classic chat talk)
            try {
                isle.director().pick(player, Integer.parseInt(args[1]));
            } catch (NumberFormatException ignored) {
                // not a number: nothing was picked
            }
            return true;
        }
        boolean leave = args.length > 0 && (args[0].equalsIgnoreCase("leave") || args[0].equalsIgnoreCase("verlassen")
                || args[0].equalsIgnoreCase("ende"));
        if (!isle.director().visiting(player)) {
            player.sendMessage(Txt.t(player, "§e✦ §7This is your first morning: §fthe bar at the top §7shows your next step.",
                    "§e✦ §7Das ist dein erster Morgen: §fDie Leiste oben §7zeigt deinen nächsten Schritt."));
            return true;
        }
        if (!leave) {
            player.sendMessage(Txt.t(player, "§e✦ §7You are visiting. §f/tutorial leave §7takes you back to the mainland at any time.",
                    "§e✦ §7Du bist zu Besuch. §f/tutorial verlassen §7bringt dich jederzeit zurück aufs Festland."));
            return true;
        }
        isle.director().leave(player);
        return true;
    }

    // ------------------------------------------------------------------ /morningbell

    private boolean staff(CommandSender sender, String[] args) {
        String sub = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        Isle isle = plugin.isle();
        if (sub.equals("visit")) {
            return ticket(sender, args);
        }
        if (sub.equals("ferry")) {
            return ferry(sender, args);
        }
        if (sub.equals("done")) {
            return done(sender, args);
        }
        if (isle == null) {
            sender.sendMessage("§eMorningbell: role §f" + plugin.role() + "§e on §f" + plugin.here()
                    + "§e, store §f" + plugin.store().directory().getAbsolutePath());
            if (args.length > 1 && sub.equals("status")) {
                describe(sender, args[1]);
            }
            return true;
        }
        switch (sub) {
            case "status" -> {
                if (args.length > 1) {
                    describe(sender, args[1]);
                    return true;
                }
                sender.sendMessage("§eMorningbell §7(isle) on §f" + plugin.here() + "§7, "
                        + isle.marks().keys().size() + " spots, in a lesson now:");
                boolean any = false;
                for (Player online : isle.world().getPlayers()) {
                    String line = isle.director().describe(online);
                    if (line != null) {
                        sender.sendMessage("§7 - §f" + online.getName() + "§7: " + line);
                        any = true;
                    }
                }
                if (!any) {
                    sender.sendMessage("§7 - nobody");
                }
            }
            case "marks" -> sender.sendMessage("§eSpots: §7" + String.join(", ", new java.util.TreeSet<>(isle.marks().keys())));
            case "tp" -> {
                if (!(sender instanceof Player player) || args.length < 2) {
                    sender.sendMessage("§c/morningbell tp <spot>");
                    return true;
                }
                Location at = isle.marks().at(isle.world(), args[1]);
                if (at == null) {
                    sender.sendMessage("§cNo spot '" + args[1] + "'. /morningbell marks");
                    return true;
                }
                player.teleport(at);
            }
            case "step", "next", "reset", "skip", "boss" -> {
                Player target = target(sender, args, sub.equals("step") ? 2 : 1);
                if (target == null) {
                    sender.sendMessage("§cWho? /morningbell " + sub + (sub.equals("step") ? " <STEP>" : "") + " [player]");
                    return true;
                }
                String wanted = switch (sub) {
                    case "step" -> args.length > 1 ? args[1] : "";
                    case "reset" -> "ARRIVE";
                    case "boss" -> "GO_FLAT";
                    case "skip" -> "TALK_WIM";
                    default -> "+";
                };
                String result = isle.director().steer(target, wanted);
                sender.sendMessage("§e" + target.getName() + "§7: " + result);
            }
            case "free" -> {
                // /morningbell free [player]: walk the island as a visitor does, without a lesson
                Player target = target(sender, args, 1);
                if (target == null) {
                    sender.sendMessage("\u00A7c/morningbell free [player]");
                    return true;
                }
                isle.director().toVisit(target);
                sender.sendMessage("\u00A7e" + target.getName() + " \u00A77walks the island as a visitor now.");
            }
            case "poke" -> {
                // /morningbell poke <bell|iron|oda|burr|...> [player]: what the player's own click would do
                Player target = target(sender, args, 2);
                if (target == null || args.length < 2) {
                    sender.sendMessage("§c/morningbell poke <bell|iron|boosters|wheat|sphere|catch|equip|feed|oda|burr|grett|ansel|hob|wren|hilde|wim|tolly> [player]");
                    return true;
                }
                sender.sendMessage(isle.director().poke(target, args[1]) ? "§7poked §f" + args[1] + " §7for §e" + target.getName()
                        : "§cNothing to poke: no lesson for that player, or unknown name '" + args[1] + "'.");
            }
            default -> sender.sendMessage("§e/morningbell §7<" + String.join("|", STAFF) + ">");
        }
        return true;
    }

    /**
     * {@code /morningbell done [player]} (the dev menu's "Tutorial Done"): the player's Morningbell is finished. On the
     * isle in the middle of the lessons: the kit, the unlocks and the ferry. Anywhere else: their tutorial file says
     * done, so no backend sends them back to the island.
     */
    private boolean done(CommandSender sender, String[] args) {
        Player target = target(sender, args, 1);
        if (target == null) {
            sender.sendMessage("§c/morningbell done [player] (online on this server)");
            return true;
        }
        Isle isle = plugin.isle();
        String result = isle == null ? null : isle.director().finishNow(target);
        if (result == null) {
            // 2026-12-06 (Robb on the capital, after "/morningbell done": "es passiert rein gar nichts. ich erhalte
            // nichts, und diverse sachen im journal sind immernoch locked"): off the isle the command only wrote the
            // file. Now it graduates the player fully wherever they stand: everything a walked island leaves behind
            // (Director.packKit), the lessons filed, and on the main world the arrival's purse, teleports and card.
            UUID id = target.getUniqueId();
            plugin.store().forget(id);
            TutorialStore.Entry entry = plugin.store().load(id);
            entry.state = TutorialStore.State.DONE;
            entry.step = "DONE";
            entry.guest = false;
            entry.completedOnce = true;
            entry.skipped = true;
            entry.finished = System.currentTimeMillis();
            // what a walked island leaves behind (2026-12-09: gear, armour, spheres, the rabbit, coins, the level),
            // counted in the entry so a second "done" hands nothing out twice
            de.aetherion.tutorial.isle.Director.packKit(plugin, target, entry.flags, true);
            plugin.store().save(id, entry);
            de.aetherion.tutorial.isle.Director.fileLessons(plugin, id, target.getName());
            if (plugin.arrival() != null) {
                plugin.arrival().graduateHere(target);
                result = "graduated here: kit, unlocks, lessons filed, purse and teleports";
            } else {
                result = "graduated: kit, unlocks and lessons filed (purse and teleports come on the main world)";
            }
            if (isle == null) {
                plugin.store().forget(id);
            }
        }
        plugin.getLogger().info("[Morningbell] done for " + target.getName() + " by " + sender.getName() + ": " + result);
        if (!(sender instanceof Player self) || !self.getUniqueId().equals(target.getUniqueId())) {
            // the player sees it as the welcome card; whoever ran it for somebody else gets the line
            sender.sendMessage("§e" + target.getName() + "§7: " + result);
        }
        return true;
    }

    /** {@code /morningbell visit <player>}: hand a player a visit ticket (console or staff), on any backend. */
    private boolean ticket(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§c/morningbell visit <player>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("§cNot online here: " + args[1]);
            return true;
        }
        if (plugin.arrival() != null) {
            plugin.arrival().replay(target);
            sender.sendMessage("§e" + target.getName() + " §7is on the way to the island for the lessons (empty pockets).");
        } else {
            sender.sendMessage("§7Visits start on the main world or in the lobby (/tutorial).");
        }
        return true;
    }

    private void describe(CommandSender sender, String name) {
        Player online = Bukkit.getPlayerExact(name);
        UUID id = online != null ? online.getUniqueId() : null;
        if (id == null) {
            try {
                id = UUID.fromString(name);
            } catch (IllegalArgumentException ex) {
                id = Bukkit.getOfflinePlayer(name).getUniqueId();
            }
        }
        TutorialStore.Entry entry = plugin.store().load(id);
        sender.sendMessage("§e" + name + "§7: state §f" + entry.state.name().toLowerCase(Locale.ROOT)
                + "§7, step §f" + (entry.step.isBlank() ? "-" : entry.step)
                + "§7, " + (entry.seconds / 60L) + " min on the isle, stumbles " + entry.deaths
                + (entry.guest ? "§7, §fvisit" : "") + (entry.completedOnce ? "§7, §ffinished once" : "")
                + (entry.skipped ? "§7, short way" : ""));
        if (online == null) {
            plugin.store().forget(id);
        }
    }

    private static Player target(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            return Bukkit.getPlayerExact(args[index]);
        }
        return sender instanceof Player player ? player : null;
    }

    /**
     * Staff on the main world: plays the arrival film (the cog sails into Anker Harbour) for a player, as a graduate
     * sees it, without touching any ticket or quest. It ends on the quay like the real one.
     */
    private boolean ferry(CommandSender sender, String[] args) {
        de.aetherion.tutorial.main.FerryArrival ferry = plugin.ferry();
        if (ferry == null || !ferry.enabled()) {
            sender.sendMessage("§cThe arrival film plays on the main world only (role here: " + plugin.role() + ").");
            return true;
        }
        Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player self ? self : null);
        if (target == null) {
            sender.sendMessage("§cUsage: /morningbell ferry [player] (online on this server)");
            return true;
        }
        sender.sendMessage("§eArrival film for §f" + target.getName() + "§e: about 17 s, it ends on the harbour quay.");
        ferry.play(target, () -> {
        });
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (command.getName().equalsIgnoreCase("tutorial")) {
            if (args.length == 1 && plugin.isle() != null) {
                out.add("leave");
            } else if (args.length == 1 && plugin.arrival() != null) {
                out.add("replay");
            }
            return out;
        }
        if (!sender.hasPermission(TutorialPlugin.ADMIN)) {
            return out;
        }
        if (args.length == 1) {
            for (String sub : STAFF) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(sub);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("ferry")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    out.add(online.getName());
                }
            }
        } else if (args.length == 2 && plugin.isle() != null) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            if (args[0].equalsIgnoreCase("tp")) {
                for (String key : plugin.isle().marks().keys()) {
                    if (key.startsWith(prefix)) {
                        out.add(key);
                    }
                }
            } else if (args[0].equalsIgnoreCase("step")) {
                for (String step : plugin.isle().director().stepNames()) {
                    if (step.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(step);
                    }
                }
            }
        }
        return out;
    }
}
