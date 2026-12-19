package de.aetherion.items.world;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * {@code /scifi} (staff, Robb 2026-12-19): straight to the Hollow's mouth on the main island, the hole in the slope
 * where the way down begins. The spot is the {@code mouth} line of {@code hollow.marks} (x y z yaw, written by
 * {@code AetherionHub/tools/mainisle/hollow_cols.py}); the world is the one that holds the island file.
 */
public final class ScifiCommand implements CommandExecutor {

    private static final String RESOURCE = "hollow.marks";

    private final double[] mouth;

    private ScifiCommand(double[] mouth) {
        this.mouth = mouth;
    }

    public static void register(JavaPlugin plugin) {
        PluginCommand command = plugin.getCommand("scifi");
        if (command != null) {
            command.setExecutor(new ScifiCommand(readMouth()));
        }
    }

    static double[] readMouth() {
        try (InputStream in = ScifiCommand.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                return null;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] p = line.trim().split("\\s+");
                if (p.length >= 5 && p[0].equals("mouth")) {
                    return new double[] {Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                            Double.parseDouble(p[4])};
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // no mouth: the command says so
        }
        return null;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        World world = HollowPlace.islandWorld();
        if (mouth == null || world == null) {
            player.sendMessage("§7The Hollow is not on this server.");
            return true;
        }
        player.teleport(new Location(world, mouth[0], mouth[1], mouth[2], (float) mouth[3], 20f));
        return true;
    }
}
