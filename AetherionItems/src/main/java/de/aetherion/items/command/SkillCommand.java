package de.aetherion.items.command;

import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillMenu;
import de.aetherion.items.skill.SkillProgression;
import de.aetherion.items.skill.SkillService;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class SkillCommand implements CommandExecutor, TabCompleter {

    private final SkillService skills;
    private final SkillMenu menu;

    public SkillCommand(SkillService skills, SkillMenu menu) {
        this.skills = skills;
        this.menu = menu;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("open")) {
            if (sender instanceof Player player) {
                menu.open(player);
            } else {
                sender.sendMessage("Usage: /skills");
            }
            return true;
        }
        if (sender instanceof Player self) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("overview") || sub.equals("all") || sub.equals("seals")) {
                de.aetherion.items.skill.SkillOverviewGUI.open(self);
                return true;
            }
            if (sub.equals("presets")) {
                de.aetherion.items.skill.SkillPresetsGUI.open(self);
                return true;
            }
            if (sub.equals("preset")) {
                if (args.length < 2) {
                    de.aetherion.items.skill.SkillPresetsGUI.open(self);
                    return true;
                }
                try {
                    int index = Integer.parseInt(args[1]) - 1;
                    if (index < 0 || index >= SkillService.PRESET_COUNT) {
                        throw new NumberFormatException();
                    }
                    de.aetherion.items.skill.SkillPresetsGUI.load(self, skills, index);
                } catch (NumberFormatException exception) {
                    self.sendMessage("§cUsage: /skills preset <1-" + SkillService.PRESET_COUNT + ">");
                }
                return true;
            }
        }
        AetherSkill.Category page = category(args[0]);
        if (page != null && args.length == 1) {
            // /skills fishing — jump straight to a page.
            if (sender instanceof Player player) {
                menu.open(player, page);
            } else {
                sender.sendMessage("Usage: /skills [category]");
            }
            return true;
        }
        if (!sender.hasPermission("aetherion.skills.admin")) {
            sender.sendMessage("§cNo permission.");
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /skills <unlock|reset|wipe|setlevel|xp> <player> ...");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("§cPlayer must be online.");
            return true;
        }
        if (action.equals("unlock") || action.equals("grant")) {
            skills.grantAllSlots(target);
            sender.sendMessage("§aUnlocked all skill slots for §f" + target.getName() + "§a.");
            target.sendMessage("§aAll seven skill slots just opened. Don't make it weird.");
            return true;
        }
        if (action.equals("reset")) {
            skills.reset(target);
            sender.sendMessage("§eReset loadout for §f" + target.getName() + "§e. Levels stayed.");
            target.sendMessage("§7Your equipped skills were cleared. The levels did not.");
            return true;
        }
        if (action.equals("wipe") || action.equals("wipelevels") || action.equals("resetlevels")) {
            skills.wipeProgress(target);
            sender.sendMessage("§eWiped all skill levels + loadout for §f" + target.getName() + "§e.");
            target.sendMessage("§eAll skill levels reset to 1. Loadout cleared — retest from scratch.");
            return true;
        }
        if (action.equals("setlevel") || action.equals("level")) {
            if (args.length < 4) {
                sender.sendMessage("§cUsage: /skills setlevel <player> <skill|all> <1-" + SkillProgression.MAX_LEVEL + ">");
                return true;
            }
            int level;
            try {
                level = Integer.parseInt(args[3]);
            } catch (NumberFormatException exception) {
                sender.sendMessage("§cNot a number.");
                return true;
            }
            level = SkillProgression.clampLevel(level);
            if (args[2].equalsIgnoreCase("all")) {
                skills.setLevelAll(target, level);
                sender.sendMessage("§aSet every skill to Lv. " + level + " for §f" + target.getName() + "§a.");
                target.sendMessage("§aAll skills are now Lv. " + level + ". The jokes escalated.");
                return true;
            }
            AetherSkill skill = AetherSkill.byId(args[2]);
            if (skill == null) {
                sender.sendMessage("§cUnknown skill.");
                return true;
            }
            skills.setLevel(target, skill, level);
            sender.sendMessage("§aSet §f" + skill.displayName() + " §ato Lv. " + level + ".");
            target.sendMessage("§a" + skill.displayName() + " §7is now §fLv. " + level + "§7.");
            return true;
        }
        if (action.equals("xp") || action.equals("addxp")) {
            if (args.length < 4) {
                sender.sendMessage("§cUsage: /skills xp <player> <skill> <amount>");
                return true;
            }
            AetherSkill skill = AetherSkill.byId(args[2]);
            if (skill == null) {
                sender.sendMessage("§cUnknown skill.");
                return true;
            }
            int amount;
            try {
                amount = Integer.parseInt(args[3]);
            } catch (NumberFormatException exception) {
                sender.sendMessage("§cNot a number.");
                return true;
            }
            skills.grantXpDirect(target, skill, Math.max(1, amount));
            sender.sendMessage("§aGave §f" + amount + " EXP §ato §f" + skill.displayName()
                    + " §afor §f" + target.getName() + "§a (normal level-up path).");
            return true;
        }
        sender.sendMessage("§cUsage: /skills <unlock|reset|wipe|setlevel|xp> <player> ...");
        return true;
    }

    private static AetherSkill.Category category(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        for (AetherSkill.Category category : AetherSkill.Category.values()) {
            if (category.name().equalsIgnoreCase(raw)) {
                return category;
            }
        }
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            Stream<String> options = Stream.concat(
                    Stream.of("open", "overview", "presets", "preset"),
                    Arrays.stream(AetherSkill.Category.values()).map(c -> c.name().toLowerCase(Locale.ROOT))
            );
            if (sender.hasPermission("aetherion.skills.admin")) {
                options = Stream.concat(options, Stream.of("unlock", "reset", "wipe", "setlevel", "xp"));
            }
            return options
                    .filter(option -> option.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("preset")) {
            return List.of("1", "2", "3");
        }
        if (args.length == 2 && sender.hasPermission("aetherion.skills.admin")) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("setlevel") || args[0].equalsIgnoreCase("xp"))
                && sender.hasPermission("aetherion.skills.admin")) {
            return Stream.concat(
                            Stream.of("all"),
                            Arrays.stream(AetherSkill.values()).map(AetherSkill::id)
                    )
                    .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(args[2].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }
}
