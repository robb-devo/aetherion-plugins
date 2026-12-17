package de.aetherion.dungeons.command;

import de.aetherion.core.exile.Say;
import de.aetherion.dungeons.AetherionDungeons;
import de.aetherion.dungeons.metrics.DungeonRunMetrics;
import de.aetherion.dungeons.run.Run;
import de.aetherion.dungeons.run.RunManager;
import de.aetherion.dungeons.run.plan.RunPlan;
import de.aetherion.dungeons.run.plan.RunPlanner;
import de.aetherion.dungeons.ui.Notes;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code /dungeon}: {@code leave} and {@code hub} for everyone; {@code start <floor> [seed]}, {@code reload},
 * {@code metrics} and {@code plan <floor> [seed]} for the staff. A player is answered over the hotbar, the details
 * go to the log; only the console is written to directly.
 */
public final class DungeonCommand implements TabExecutor {

    private static final String ADMIN = "aetherion.dungeon.admin";

    private final AetherionDungeons plugin;

    public DungeonCommand(AetherionDungeons plugin) {
        this.plugin = plugin;
    }

    private void say(CommandSender sender, String en, String de) {
        if (sender instanceof Player player) {
            Notes.lane(player, "§7" + Say.t(player, en, de));
        } else {
            sender.sendMessage(en);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        boolean admin = sender.hasPermission(ADMIN);
        switch (sub) {
            case "leave" -> {
                if (sender instanceof Player player) {
                    if (plugin.runs() != null && plugin.runs().of(player) != null) {
                        plugin.runs().leave(player, true);
                    } else {
                        say(sender, "You are in no run.", "Du bist in keinem Lauf.");
                    }
                }
            }
            case "hub" -> {
                if (sender instanceof Player player) {
                    if (plugin.runs() != null && plugin.runs().of(player) != null) {
                        plugin.runs().leave(player, true);
                    } else if (!plugin.toHub(player)) {
                        say(sender, "The Undercroft cannot be reached from here.",
                                "Die Unterkirche ist von hier nicht zu erreichen.");
                    }
                }
            }
            case "start" -> {
                if (!admin || !(sender instanceof Player player) || args.length < 2) {
                    say(sender, "/dungeon start <floor> [seed] (staff, in game)", "/dungeon start <Ebene> [Seed] (Team, im Spiel)");
                    return true;
                }
                start(player, args);
            }
            case "reload" -> {
                if (!admin) {
                    return true;
                }
                plugin.reloadDeep();
                say(sender, "Dungeons reloaded: open runs were closed, the files read again.",
                        "Dungeons neu geladen: offene Läufe geschlossen, Dateien neu gelesen.");
            }
            case "metrics" -> {
                if (!admin) {
                    return true;
                }
                DungeonRunMetrics metrics = DungeonRunMetrics.get();
                List<String> lines = metrics == null ? List.of("run-metrics are off") : metrics.report();
                lines.forEach(line -> plugin.getLogger().info("[DungeonRun] " + line));
                say(sender, lines.size() + " lines written to the log.", lines.size() + " Zeilen im Log.");
            }
            case "plan" -> {
                if (!admin || args.length < 2) {
                    return true;
                }
                plan(sender, args);
            }
            default -> say(sender, admin ? "/dungeon <leave|hub|start|reload|metrics|plan>" : "/dungeon <leave|hub>",
                    admin ? "/dungeon <leave|hub|start|reload|metrics|plan>" : "/dungeon <leave|hub>");
        }
        return true;
    }

    private static Long number(String text) {
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void start(Player player, String[] args) {
        Long floor = number(args[1]);
        Long seed = args.length > 2 ? number(args[2]) : null;
        if (floor == null || (args.length > 2 && seed == null)) {
            say(player, "Floor and seed are numbers.", "Ebene und Seed sind Zahlen.");
            return;
        }
        if (plugin.remote().remoteDungeonsEnabled() || plugin.remote().isFloorRole()) {
            // via the Undercroft's server (a seed does not travel along)
            plugin.remote().transferToDungeon(player, floor.intValue(), false);
            return;
        }
        if (plugin.hub() == null) {
            say(player, "This server runs no Deep.", "Auf diesem Server läuft keine Tiefe.");
            return;
        }
        RunManager.Refusal refusal = plugin.hub().staffStart(player, floor.intValue(), seed);
        if (refusal == null) {
            say(player, "Floor " + floor + " is being opened.", "Ebene " + floor + " wird geöffnet.");
        } else {
            say(player, switch (refusal) {
                case NO_POOL -> "Floor " + floor + " has no pool (structures/floor" + floor + "/pool.yml).";
                case FULL -> "All run slots are taken (run.max-runs).";
                case FAILED -> "No plan or no world for this seed; see the log.";
            }, switch (refusal) {
                case NO_POOL -> "Ebene " + floor + " hat keinen Pool (structures/floor" + floor + "/pool.yml).";
                case FULL -> "Alle Lauf-Plätze sind belegt (run.max-runs).";
                case FAILED -> "Kein Plan oder keine Welt für diesen Seed; siehe Log.";
            });
        }
    }

    /** Plans a floor without building it and writes the plan to the log (what the planner makes of a seed). */
    private void plan(CommandSender sender, String[] args) {
        Long floor = number(args[1]);
        Long seed = args.length > 2 ? number(args[2]) : Long.valueOf(1L);
        if (floor == null || seed == null || plugin.runs() == null || plugin.runs().pool(floor.intValue()) == null) {
            say(sender, "No pool for that floor.", "Kein Pool für diese Ebene.");
            return;
        }
        RunPlan plan = new RunPlanner(plugin.runs().pool(floor.intValue())).plan(seed);
        if (plan == null) {
            say(sender, "No plan for seed " + seed + ".", "Kein Plan für Seed " + seed + ".");
            return;
        }
        for (String line : plan.describe().split("\n")) {
            plugin.getLogger().info("[DungeonPlan] " + line);
        }
        say(sender, plan.rooms.size() + " rooms planned; the plan is in the log.",
                plan.rooms.size() + " Räume geplant; der Plan steht im Log.");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            List<String> subs = sender.hasPermission(ADMIN)
                    ? List.of("leave", "hub", "start", "reload", "metrics", "plan") : List.of("leave", "hub");
            for (String sub : subs) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(sub);
                }
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("start") || args[0].equalsIgnoreCase("plan"))) {
            out.addAll(List.of("1", "2", "3"));
        }
        return out;
    }

    /** The run a staff member stands in, for other commands. */
    static Run runOf(AetherionDungeons plugin, Player player) {
        return plugin.runs() == null ? null : plugin.runs().of(player);
    }
}
