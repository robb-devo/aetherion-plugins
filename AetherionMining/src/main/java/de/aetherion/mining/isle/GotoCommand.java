package de.aetherion.mining.isle;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 2026-12-04 (Robb: "evt auch kleine commands für npc´s adden, wo man regelmäßig hin muss. bsp /gotootto. dann is
 * man bei otto"): {@code /goto <name>} and one alias per isle hand ({@code /gotootto}, {@code /gotobrann} ...) put
 * the player in front of that person on Mining Eldervale. Only people the player has already met: the shortcut
 * saves the walk back, it does not skip the island.
 */
public final class GotoCommand implements CommandExecutor, TabCompleter {

    private final MineIsle isle;

    public GotoCommand(MineIsle isle) {
        this.isle = isle;
    }

    /** The word after "goto": first names, lower case. */
    private static MineRole role(String word) {
        String w = word == null ? "" : word.toLowerCase(Locale.ROOT).replace(" ", "");
        for (MineRole role : MineRole.values()) {
            String first = role.shortName().toLowerCase(Locale.ROOT).replace("old ", "");
            if (w.equals(first) || w.equals(role.id()) || w.equals(role.shortName().toLowerCase(Locale.ROOT).replace(" ", ""))) {
                return role;
            }
        }
        return null;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        String l = label.toLowerCase(Locale.ROOT);
        int colon = l.indexOf(':');
        if (colon >= 0) {
            l = l.substring(colon + 1);
        }
        String word = l.length() > 4 && l.startsWith("goto") ? l.substring(4) : args.length > 0 ? String.join("", args) : "";
        if (word.isBlank()) {
            MineText.bar(player, german ? "§7/goto §f<Name> §8· z. B. /gotootto, /gotobrann, /gotoilse"
                    : "§7/goto §f<name> §8· e.g. /gotootto, /gotobrann, /gotoilse");
            return true;
        }
        MineRole role = role(word);
        if (role == null) {
            MineText.bar(player, german ? "§7Niemand namens §f" + word + " §7auf Mining Eldervale."
                    : "§7Nobody called §f" + word + " §7on Mining Eldervale.");
            return true;
        }
        if (isle.world() == null) {
            MineText.bar(player, german ? "§7Mining Eldervale liegt nicht auf diesem Server: §f/mining"
                    : "§7Mining Eldervale is not on this server: §f/mining");
            return true;
        }
        boolean admin = player.hasPermission("aetherion.mines.admin") || player.isOp();
        if (!admin && !isle.profiles().of(player).met(role)) {
            MineText.bar(player, german ? "§7Du kennst " + role.color() + role.shortName() + " §7noch nicht. Erst hingehen und reden."
                    : "§7You haven't met " + role.color() + role.shortName() + " §7yet. Walk there and talk first.");
            return true;
        }
        Location at = isle.cast().whereabouts(role);
        if (at == null || at.getWorld() == null) {
            MineText.bar(player, german ? "§7" + role.shortName() + " ist gerade nicht da." : "§7" + role.shortName() + " is not about right now.");
            return true;
        }
        Location target = before(at);
        player.teleport(target);
        player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 0.35f, 1.6f);
        MineText.bar(player, role.color() + role.display() + " §7· " + role.title());
        return true;
    }

    /** A free spot two steps in front of the person (or beside, or on the spot), facing them. */
    private static Location before(Location npc) {
        Vector ahead = npc.getDirection().setY(0);
        if (ahead.lengthSquared() < 1.0E-4) {
            ahead = new Vector(0, 0, 1);
        }
        ahead.normalize();
        Vector side = new Vector(-ahead.getZ(), 0, ahead.getX());
        Vector[] tries = {ahead.clone().multiply(2.0), ahead.clone().multiply(1.4), side.clone().multiply(1.6),
                side.clone().multiply(-1.6), ahead.clone().multiply(-1.6)};
        for (Vector step : tries) {
            Location spot = npc.clone().add(step);
            spot.setX(spot.getBlockX() + 0.5);
            spot.setZ(spot.getBlockZ() + 0.5);
            for (int dy = 0; dy <= 1; dy++) {
                Location feet = spot.clone().add(0, dy, 0);
                feet.setY(Math.floor(feet.getY()));
                if (free(feet)) {
                    return facing(feet, npc);
                }
            }
        }
        return facing(npc.clone(), npc.clone().add(ahead));
    }

    private static boolean free(Location feet) {
        Block floor = feet.clone().add(0, -1, 0).getBlock();
        return feet.getBlock().isPassable() && feet.clone().add(0, 1, 0).getBlock().isPassable()
                && floor.getType().isSolid() && !feet.getBlock().isLiquid();
    }

    private static Location facing(Location from, Location look) {
        Vector to = look.toVector().subtract(from.toVector()).setY(0);
        if (to.lengthSquared() > 1.0E-4) {
            from.setDirection(to);
        }
        from.setPitch(0f);
        return from;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1 && alias.equalsIgnoreCase("goto")) {
            for (MineRole role : MineRole.values()) {
                String first = role.shortName().toLowerCase(Locale.ROOT).replace("old ", "");
                if (first.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(first);
                }
            }
        }
        return out;
    }
}
