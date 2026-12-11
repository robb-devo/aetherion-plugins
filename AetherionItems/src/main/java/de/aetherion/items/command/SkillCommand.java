package de.aetherion.items.command;

import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillProgression;
import de.aetherion.items.skill.SkillService;
import de.aetherion.items.skill.tree.SkillPages;
import de.aetherion.items.skill.tree.SkillTrees;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * {@code /skills} opens Journal › Skills, {@code /skills <skill>} that skill's tree. Staff:
 * {@code /skills <setlevel|xp|maxtree|learn|cleartree|wipe> <player> ...}.
 */
public final class SkillCommand implements CommandExecutor, TabCompleter {

    private static final List<String> STAFF = List.of("setlevel", "xp", "maxtree", "learn", "cleartree", "wipe");

    private final SkillService skills;
    private final SkillPages pages;

    public SkillCommand(SkillService skills, SkillPages pages) {
        this.skills = skills;
        this.pages = pages;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("open")) {
            if (sender instanceof Player player) {
                pages.open(player, SkillPages.Origin.NONE);
            } else {
                sender.sendMessage("Usage: /skills [skill]");
            }
            return true;
        }
        AetherSkill.Category tree = skill(args[0]);
        if (tree != null && args.length == 1) {
            if (sender instanceof Player player) {
                pages.openTree(player, tree, SkillPages.Origin.NONE);
            } else {
                sender.sendMessage("Usage: /skills [skill]");
            }
            return true;
        }
        if (!sender.hasPermission("aetherion.skills.admin")) {
            sender.sendMessage("§cNo permission.");
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (!STAFF.contains(action) || args.length < 2) {
            sender.sendMessage("§cUsage: /skills <" + String.join("|", STAFF) + "> <player> ...");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("§cPlayer must be online.");
            return true;
        }
        switch (action) {
            case "wipe" -> {
                skills.wipeProgress(target);
                sender.sendMessage("§eWiped every skill level and tree of §f" + target.getName() + "§e.");
            }
            case "setlevel" -> {
                if (args.length < 4) {
                    sender.sendMessage("§cUsage: /skills setlevel <player> <skill|all> <1-" + SkillProgression.MAX_LEVEL + ">");
                    return true;
                }
                Integer level = number(sender, args[3]);
                if (level == null) {
                    return true;
                }
                int clamped = SkillProgression.clampLevel(level);
                for (AetherSkill.Category skill : skills(sender, args[2])) {
                    skills.setSkillLevel(target, skill, clamped);
                }
                sender.sendMessage("§aSet §f" + args[2] + " §ato Lv " + clamped + " for §f" + target.getName() + "§a.");
            }
            case "xp" -> {
                if (args.length < 4) {
                    sender.sendMessage("§cUsage: /skills xp <player> <skill> <amount>");
                    return true;
                }
                Integer amount = number(sender, args[3]);
                AetherSkill.Category skill = skill(args[2]);
                if (amount == null || skill == null) {
                    if (skill == null) {
                        sender.sendMessage("§cUnknown skill.");
                    }
                    return true;
                }
                skills.grantXpDirect(target, skill, Math.max(1, amount));
                sender.sendMessage("§aGave §f" + amount + " XP §ato §f" + skill.plain() + " §afor §f" + target.getName()
                        + "§a (normal level-up path).");
            }
            case "maxtree" -> {
                for (AetherSkill.Category skill : skills(sender, args.length > 2 ? args[2] : "all")) {
                    skills.maxTree(target, skill);
                }
                sender.sendMessage("§aEvery node at rank 3 for §f" + target.getName() + "§a (no points checked).");
            }
            case "learn" -> {
                int learned = 0;
                for (AetherSkill.Category skill : skills(sender, args.length > 2 ? args[2] : "all")) {
                    learned += skills.learnGreedy(target, skill);
                }
                sender.sendMessage("§aSpent §f" + learned + " §apoints for §f" + target.getName() + "§a.");
            }
            case "cleartree" -> {
                for (AetherSkill.Category skill : skills(sender, args.length > 2 ? args[2] : "all")) {
                    skills.clearTree(target, skill);
                }
                sender.sendMessage("§eCleared the trees of §f" + target.getName() + "§e (free, resets not counted).");
            }
            default -> sender.sendMessage("§cUsage: /skills <" + String.join("|", STAFF) + "> <player> ...");
        }
        return true;
    }

    private static Integer number(CommandSender sender, String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException exception) {
            sender.sendMessage("§cNot a number.");
            return null;
        }
    }

    private static List<AetherSkill.Category> skills(CommandSender sender, String raw) {
        if (raw == null || raw.equalsIgnoreCase("all")) {
            return SkillTrees.ORDER;
        }
        AetherSkill.Category skill = skill(raw);
        if (skill == null) {
            sender.sendMessage("§cUnknown skill.");
            return List.of();
        }
        return List.of(skill);
    }

    private static AetherSkill.Category skill(String raw) {
        AetherSkill.Category skill = AetherSkill.Category.byKey(raw);
        return skill != null && skill.leveled() ? skill : null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> options = new ArrayList<>();
        boolean staff = sender.hasPermission("aetherion.skills.admin");
        if (args.length == 1) {
            options.add("open");
            SkillTrees.ORDER.forEach(skill -> options.add(skill.key()));
            if (staff) {
                options.addAll(STAFF);
            }
        } else if (args.length == 2 && staff && STAFF.contains(args[0].toLowerCase(Locale.ROOT))) {
            Bukkit.getOnlinePlayers().forEach(player -> options.add(player.getName()));
        } else if (args.length == 3 && staff && STAFF.contains(args[0].toLowerCase(Locale.ROOT))
                && !args[0].equalsIgnoreCase("wipe")) {
            Stream.concat(Stream.of("all"), SkillTrees.ORDER.stream().map(AetherSkill.Category::key))
                    .forEach(options::add);
        }
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
