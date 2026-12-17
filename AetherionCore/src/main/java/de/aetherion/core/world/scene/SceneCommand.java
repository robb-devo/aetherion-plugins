package de.aetherion.core.world.scene;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code /scene} (staff, {@code aetherion.core.admin}): the world's scenes and street lamps.
 * <ul>
 *   <li>{@code /scene list}: every scene of this world, its cycle day and tick, displays shown; how many lamps burn</li>
 *   <li>{@code /scene show <id|lamps> <when|off>}: that scene alone (or the lamps alone) runs from that moment of its
 *   cycle on, for everybody, until {@code off} or a restart. {@code when}: a cycle tick ({@code 3000}), a day and its
 *   tick ({@code 3/1000}: day three of a several-day scene) or a clock time ({@code 18:30})</li>
 *   <li>{@code /scene budget}: displays shown against the budgets</li>
 *   <li>{@code /scene reload}: reads the world's scenes.json again</li>
 * </ul>
 */
public final class SceneCommand implements CommandExecutor, TabCompleter {

    private final SceneEngine engine;

    public SceneCommand(SceneEngine engine) {
        this.engine = engine;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        World world = sender instanceof Player p ? p.getWorld() : Bukkit.getWorlds().get(0);
        String sub = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> {
                if (!engine.live()) {
                    sender.sendMessage("§8Scenes §8» §7switched off (scenes.enabled): lamps burn, nothing moves.");
                }
                for (String line : engine.list(world)) {
                    sender.sendMessage("§8Scenes §8» §7" + line);
                }
            }
            case "budget" -> {
                for (String line : engine.budget(world)) {
                    sender.sendMessage("§8Scenes §8» §7" + line);
                }
            }
            case "show" -> {
                if (args.length < 3) {
                    sender.sendMessage("§8Scenes §8» §7/scene show <id|lamps> <tick | day/tick | hh:mm | off>");
                    return true;
                }
                long tick = when(args[2]);
                if (tick == Long.MIN_VALUE) {
                    sender.sendMessage("§cNot a time: " + args[2]);
                    return true;
                }
                sender.sendMessage("§8Scenes §8» §7" + engine.warp(world, args[1], tick));
            }
            case "reload" -> {
                engine.reload();
                sender.sendMessage("§8Scenes §8» §7read again.");
                for (String line : engine.list(world)) {
                    sender.sendMessage("§8Scenes §8» §7" + line);
                }
            }
            default -> sender.sendMessage("§8Scenes §8» §7/scene list | show <id|lamps> <when|off> | budget | reload");
        }
        return true;
    }

    /**
     * A moment of a cycle: {@code 3000} (cycle tick), {@code 3/1000} (day three, tick 1000), {@code 18:30} (clock
     * time of the first day; tick 0 is 06:00), {@code off} (-1). {@link Long#MIN_VALUE}: not a time.
     */
    static long when(String s) {
        String t = s.trim().toLowerCase(Locale.ROOT);
        if (t.equals("off") || t.equals("clock") || t.equals("stop")) {
            return -1;
        }
        try {
            int slash = t.indexOf('/');
            if (slash > 0) {
                long day = Long.parseLong(t.substring(0, slash));
                long tick = Long.parseLong(t.substring(slash + 1));
                return day < 1 || tick < 0 ? Long.MIN_VALUE : (day - 1) * SceneClock.DAY + tick;
            }
            int colon = t.indexOf(':');
            if (colon > 0) {
                int hh = Integer.parseInt(t.substring(0, colon));
                int mm = Integer.parseInt(t.substring(colon + 1));
                if (hh < 0 || hh > 23 || mm < 0 || mm > 59) {
                    return Long.MIN_VALUE;
                }
                return Math.floorMod(hh - 6, 24) * 1000L + mm * 1000L / 60L;
            }
            long v = Long.parseLong(t);
            return v < 0 ? Long.MIN_VALUE : v;
        } catch (NumberFormatException e) {
            return Long.MIN_VALUE;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : new String[] {"list", "show", "budget", "reload"}) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("show")) {
            World world = sender instanceof Player p ? p.getWorld() : Bukkit.getWorlds().get(0);
            List<String> ids = new ArrayList<>(engine.ids(world));
            ids.add("lamps");
            for (String id : ids) {
                if (id.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add(id);
                }
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("show")) {
            out.add("1000");
            out.add("12:30");
            out.add("off");
        }
        return out;
    }
}
