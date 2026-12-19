package de.aetherion.beta.command;

import de.aetherion.beta.AetherionBeta;
import de.aetherion.beta.menu.BetaMenus;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /checklist}: the Beta Journal (the old name, kept for those who remember it). */
public final class ChecklistCommand implements CommandExecutor {

    private final AetherionBeta plugin;

    public ChecklistCommand(AetherionBeta plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        BetaMenus.open(plugin, player);
        return true;
    }
}
