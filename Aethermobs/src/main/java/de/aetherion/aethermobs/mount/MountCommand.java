package de.aetherion.aethermobs.mount;

import de.aetherion.core.api.AetherServices;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * {@code /mount [type]}: call or send away your mount (same as right-clicking its saddle).
 * {@code /aemount grant <player> <type> | list [player] | call <type> | bench <n> [seconds] [type]} for staff.
 */
public final class MountCommand implements CommandExecutor, TabCompleter {

    private final MountService mounts;

    public MountCommand(MountService mounts) {
        this.mounts = mounts;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("mount")) {
            return mount(sender, args);
        }
        return admin(sender, args);
    }

    private boolean mount(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players ride.");
            return true;
        }
        boolean de = AetherServices.german(player);
        if (mounts.isRiding(player)) {
            mounts.remove(player.getUniqueId(), de ? "Dein Reittier läuft zurück in den Stall." : "Your mount trots back to the stable.");
            return true;
        }
        Set<MountType> owned = mounts.owned(player);
        MountType type = args.length > 0 ? MountType.byId(args[0]) : owned.stream().findFirst().orElse(null);
        if (type == null) {
            player.sendMessage(de ? "§7Du hast noch kein Reittier. Der Stall in Clucksworth hilft dir weiter."
                    : "§7You have no mount yet. The stable at Clucksworth can help.");
            return true;
        }
        String refused = mounts.call(player, type);
        if (refused != null) {
            player.sendMessage("§e" + refused);
        }
        return true;
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("aetherion.dev")) {
            sender.sendMessage("§cNo permission.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage("§7/aemount grant <player> <type> | list [player] | call <type> | bench <n> [seconds] [type]");
            sender.sendMessage("§7types: " + String.join(", ", MountType.ALL.stream().map(MountType::id).toList())
                    + " · active now: " + mounts.activeCount());
            return true;
        }
        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "grant" -> {
                if (args.length < 3) {
                    sender.sendMessage("§7/aemount grant <player> <type>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                MountType type = MountType.byId(args[2]);
                if (target == null || type == null) {
                    sender.sendMessage("§cUnknown player or type.");
                    return true;
                }
                mounts.grant(target, type);
                sender.sendMessage("§a" + target.getName() + " owns " + type.id() + " now (saddle given).");
            }
            case "list" -> {
                Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : sender instanceof Player p ? p : null;
                if (target == null) {
                    sender.sendMessage("§cWho?");
                    return true;
                }
                sender.sendMessage("§7" + target.getName() + ": " + mounts.owned(target).stream().map(MountType::id).toList());
            }
            case "call" -> {
                if (!(sender instanceof Player player) || args.length < 2) {
                    sender.sendMessage("§7/aemount call <type> (in game)");
                    return true;
                }
                String refused = mounts.call(player, MountType.byId(args[1]));
                sender.sendMessage(refused == null ? "§aMounted." : "§e" + refused);
            }
            case "bench" -> {
                if (!(sender instanceof Player player) || args.length < 2) {
                    sender.sendMessage("§7/aemount bench <n> [seconds] [type] (in game)");
                    return true;
                }
                int n = parse(args[1], 5);
                int seconds = args.length > 2 ? parse(args[2], 60) : 60;
                MountType type = args.length > 3 ? MountType.byId(args[3]) : MountType.STEPPE_HORSE;
                if (type == null) {
                    type = MountType.STEPPE_HORSE;
                }
                int made = mounts.bench(player, type, n, seconds);
                sender.sendMessage("§a" + made + " bench mounts for " + seconds + " s. Watch /mspt.");
            }
            default -> sender.sendMessage("§7/aemount grant | list | call | bench");
        }
        return true;
    }

    private static int parse(String raw, int fallback) {
        try {
            return Math.max(1, Integer.parseInt(raw));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (command.getName().equalsIgnoreCase("mount")) {
            if (args.length == 1) {
                MountType.ALL.forEach(t -> out.add(t.id()));
            }
            return out;
        }
        if (args.length == 1) {
            out.addAll(List.of("grant", "list", "call", "bench"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("grant")
                || args.length == 2 && args[0].equalsIgnoreCase("call")) {
            MountType.ALL.forEach(t -> out.add(t.id()));
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("grant") || args[0].equalsIgnoreCase("list"))) {
            Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        }
        return out;
    }
}
