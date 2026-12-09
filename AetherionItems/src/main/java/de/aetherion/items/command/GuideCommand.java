package de.aetherion.items.command;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.guide.GuideAdvice;
import de.aetherion.items.progress.ProgressionService;
import de.aetherion.items.skill.AetherionLevel;
import de.aetherion.items.skill.SkillService;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/**
 * Lightweight guide — tutorial-aware via AetherionQuests, same tips as Discord.
 */
public final class GuideCommand implements CommandExecutor, TabCompleter {

    private static final String PREFIX = "§6✦ §eGuide §8» §7";

    private final AetherionItems plugin;

    public GuideCommand(AetherionItems plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (args.length == 0 || equalsAny(args[0], "help", "how", "?")) {
            sendHow(player);
            sendNext(player);
            return true;
        }
        if (equalsAny(args[0], "next", "what", "todo")) {
            sendNext(player);
            return true;
        }
        if (equalsAny(args[0], "craft", "recipe", "item")) {
            if (args.length < 2) {
                player.sendMessage(PREFIX + de.aetherion.core.exile.Say.t(player, "Usage: §f/", "So geht's: §f/") + label + " craft <name>");
                player.sendMessage(PREFIX + de.aetherion.core.exile.Say.t(player, "Or open §f/atrecipes §7once crafting is unlocked.",
                        "Oder öffne §f/atrecipes§7, sobald Craften freigeschaltet ist."));
                return true;
            }
            String query = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
            sendCraft(player, query);
            return true;
        }
        sendCraft(player, String.join(" ", args));
        return true;
    }

    private void sendHow(Player player) {
        // C4: in the player's language, and no talk of the old harbour quests (Morningbell teaches the start now)
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        player.sendMessage(german ? "§8§m----------§r §6✦ Lullvane-Guide §8§m----------"
                : "§8§m----------§r §6✦ Lullvane Guide §8§m----------");
        player.sendMessage(german ? "§7Ein einfacher Helfer, keine KI: er schaut, was du schon freigeschaltet hast."
                : "§7A simple helper, not an AI: it looks at what you have unlocked.");
        player.sendMessage("");
        player.sendMessage(german ? "§e/guide§7 · §e/guide next §8— §7was jetzt dran ist" : "§e/guide§7 · §e/guide next §8— §7what to do now");
        player.sendMessage(german ? "§e/guide craft <name> §8— §7Zutaten eines Rezepts" : "§e/guide craft <name> §8— §7recipe ingredients");
        player.sendMessage(german ? "§e/guide how §8— §7dieser Text" : "§e/guide how §8— §7this text");
        player.sendMessage(german ? "§7Discord: tipp §fguide §7in §f#guide §7(dieselben Tipps)."
                : "§7Discord: type §fguide §7in §f#guide §7(same tips).");
        player.sendMessage("§8§m--------------------------------");
    }

    private void sendNext(Player player) {
        GuideAdvice.Result result = GuideAdvice.next(player);
        SkillService skills = plugin.getSkills();
        int level = skills == null ? 1 : skills.accountLevel(player);
        player.sendMessage(PREFIX + de.aetherion.core.exile.Say.t(player, "You are ", "Du bist ") + AetherionLevel.tag(level)
                + " §7" + AetherionLevel.coloredTitle(level));
        if (result.tutorial) {
            player.sendMessage(PREFIX + de.aetherion.core.exile.Say.t(player, "§aOrientation §7— one step at a time:",
                    "§aOrientierung §7— ein Schritt nach dem anderen:"));
        } else {
            player.sendMessage(PREFIX + de.aetherion.core.exile.Say.t(player, "Suggested next steps:", "Nächste Schritte:"));
        }
        int shown = 0;
        for (String tip : result.tips) {
            if (shown >= 4) {
                break;
            }
            player.sendMessage("  §6› §7" + tip);
            shown++;
        }
        player.sendMessage(PREFIX + de.aetherion.core.exile.Say.t(player, "Craft: §e/guide craft <item> §8· §7Discord: §fguide §7in #guide",
                "Rezept: §e/guide craft <item> §8· §7Discord: §fguide §7in #guide"));
    }

    private void sendCraft(Player player, String query) {
        ProgressionService progress = plugin.progress();
        if (progress != null && !progress.recipeBook(player)) {
            player.sendMessage(progress.hint(player, ProgressionService.Flag.WORKBENCH));
            player.sendMessage(PREFIX + de.aetherion.core.exile.Say.t(player, "Preview anyway:", "Trotzdem eine Vorschau:"));
        }
        for (String line : GuideAdvice.craftLines(query, 3)) {
            player.sendMessage(PREFIX + GuideAdvice.strip(line.replace("**", "").replace("`", "")));
        }
    }

    private static boolean equalsAny(String value, String... options) {
        for (String option : options) {
            if (value.equalsIgnoreCase(option)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("next", "craft", "how").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }
}
