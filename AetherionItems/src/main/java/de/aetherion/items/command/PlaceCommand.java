package de.aetherion.items.command;

import de.aetherion.items.world.AreaService;
import de.aetherion.items.world.PlaceMap;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * {@code /place}: draw the names the place plate top right shows, in-game, on any server (2026-12-04). A circle round
 * where you stand, or an outline walked point by point for big, ragged areas; optionally a height band (a summit, a
 * cave). Drawn places win over every other name; the smaller of two overlapping places wins.
 */
public final class PlaceCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("here", "circle", "start", "point", "undo", "height", "finish", "cancel",
            "list", "remove");

    private static final class Draft {
        final String name;
        final String world;
        final List<double[]> points = new ArrayList<>();
        double minY = PlaceMap.NO_LIMIT;
        double maxY = PlaceMap.NO_LIMIT;

        Draft(String name, String world) {
            this.name = name;
            this.world = world;
        }
    }

    private final AreaService areas;
    private final Map<UUID, Draft> drafts = new HashMap<>();

    public PlaceCommand(AreaService areas) {
        this.areas = areas;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!player.hasPermission("aetherion.dev")) {
            player.sendMessage("§cStaff only.");
            return true;
        }
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        Location at = player.getLocation();
        PlaceMap map = areas.places();
        switch (sub) {
            case "here" -> {
                player.sendMessage("§6Place here: §f" + areas.nameAt(at) + " §8· §7from " + areas.sourceAt(at));
                Draft draft = drafts.get(player.getUniqueId());
                if (draft != null) {
                    player.sendMessage("§7Drawing §f" + draft.name + "§7: " + draft.points.size() + " points so far.");
                }
            }
            case "circle" -> {
                if (args.length < 3) {
                    player.sendMessage("§e/place circle <radius> <name>");
                    return true;
                }
                double radius;
                try {
                    radius = Double.parseDouble(args[1]);
                } catch (NumberFormatException ex) {
                    player.sendMessage("§cRadius must be a number.");
                    return true;
                }
                if (radius < 2 || radius > 2000) {
                    player.sendMessage("§cRadius 2 to 2000.");
                    return true;
                }
                String name = join(args, 2);
                PlaceMap.Place place = map.add(name, at.getWorld().getName(), List.of(new double[] {at.getX(), at.getZ()}), radius,
                        PlaceMap.NO_LIMIT, PlaceMap.NO_LIMIT);
                player.sendMessage("§a" + name + " §7drawn: circle r " + (int) radius + " round you §8(id " + place.id() + ")§7.");
            }
            case "start" -> {
                if (args.length < 2) {
                    player.sendMessage("§e/place start <name> §7then walk the edge: §e/place point §7at every corner, §e/place finish§7.");
                    return true;
                }
                Draft draft = new Draft(join(args, 1), at.getWorld().getName());
                draft.points.add(new double[] {at.getX(), at.getZ()});
                drafts.put(player.getUniqueId(), draft);
                player.sendMessage("§aDrawing §f" + draft.name + "§a. §7Point 1 is where you stand. Walk the edge and §e/place point §7at every corner.");
            }
            case "point" -> {
                Draft draft = draft(player);
                if (draft == null) {
                    return true;
                }
                if (!draft.world.equals(at.getWorld().getName())) {
                    player.sendMessage("§cThat is another world than the place you are drawing.");
                    return true;
                }
                draft.points.add(new double[] {at.getX(), at.getZ()});
                player.sendMessage("§7Point §f" + draft.points.size() + " §7set §8(" + (int) at.getX() + " " + (int) at.getZ() + ")§7.");
            }
            case "undo" -> {
                Draft draft = draft(player);
                if (draft == null) {
                    return true;
                }
                if (draft.points.size() > 1) {
                    draft.points.remove(draft.points.size() - 1);
                }
                player.sendMessage("§7Back to §f" + draft.points.size() + " §7points.");
            }
            case "height" -> {
                Draft draft = draft(player);
                if (draft == null) {
                    return true;
                }
                if (args.length < 3) {
                    player.sendMessage("§e/place height <min|-> <max|-> §7(- = no limit)");
                    return true;
                }
                try {
                    draft.minY = args[1].equals("-") ? PlaceMap.NO_LIMIT : Double.parseDouble(args[1]);
                    draft.maxY = args[2].equals("-") ? PlaceMap.NO_LIMIT : Double.parseDouble(args[2]);
                } catch (NumberFormatException ex) {
                    player.sendMessage("§cNumbers or -.");
                    return true;
                }
                player.sendMessage("§7Height band for §f" + draft.name + " §7set.");
            }
            case "finish" -> {
                Draft draft = draft(player);
                if (draft == null) {
                    return true;
                }
                if (draft.points.size() < 3) {
                    player.sendMessage("§cAn outline needs at least 3 points (" + draft.points.size() + " so far).");
                    return true;
                }
                drafts.remove(player.getUniqueId());
                PlaceMap.Place place = map.add(draft.name, draft.world, draft.points, 0, draft.minY, draft.maxY);
                player.sendMessage("§a" + draft.name + " §7drawn: " + place.shape() + " §8(id " + place.id() + ")§7.");
            }
            case "cancel" -> {
                player.sendMessage(drafts.remove(player.getUniqueId()) != null ? "§7Drawing dropped." : "§7Nothing being drawn.");
            }
            case "list" -> {
                List<PlaceMap.Place> near = map.near(at, 400);
                if (near.isEmpty()) {
                    player.sendMessage("§7No drawn places within 400 blocks. §8(" + map.all().size() + " on this server)");
                    return true;
                }
                player.sendMessage("§6Drawn places near you §8(" + map.all().size() + " on this server)§6:");
                for (PlaceMap.Place place : near.subList(0, Math.min(12, near.size()))) {
                    player.sendMessage(" §f" + place.name() + " §8· §7" + place.shape() + " §8· id §7" + place.id());
                }
            }
            case "remove" -> {
                if (args.length < 2) {
                    player.sendMessage("§e/place remove <id> §7(ids in /place list)");
                    return true;
                }
                player.sendMessage(map.remove(args[1]) ? "§aRemoved §f" + args[1] + "§a." : "§cNo place with id " + args[1] + ".");
            }
            default -> {
                player.sendMessage("§6/place §7draws the names top right (they win over every other name):");
                player.sendMessage(" §e/place here §7what it says here, and why");
                player.sendMessage(" §e/place circle <radius> <name> §7a circle round you");
                player.sendMessage(" §e/place start <name> §7→ §e/place point §7at each corner → §e/place finish");
                player.sendMessage(" §e/place undo §7· §e/place height <min|-> <max|-> §7· §e/place cancel");
                player.sendMessage(" §e/place list §7· §e/place remove <id>");
            }
        }
        return true;
    }

    private Draft draft(Player player) {
        Draft draft = drafts.get(player.getUniqueId());
        if (draft == null) {
            player.sendMessage("§cNothing being drawn. §e/place start <name>");
        }
        return draft;
    }

    private static String join(String[] args, int from) {
        return String.join(" ", Arrays.copyOfRange(args, from, args.length)).trim();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            for (String sub : SUBS) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("remove") && sender instanceof Player player) {
            List<String> out = new ArrayList<>();
            for (PlaceMap.Place place : areas.places().near(player.getLocation(), 400)) {
                out.add(place.id());
            }
            return out;
        }
        return List.of();
    }
}
