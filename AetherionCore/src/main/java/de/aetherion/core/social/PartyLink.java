package de.aetherion.core.social;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * {@code /party} where no other plugin answers it (the hub, which runs no AetherionItems): the same command and the
 * same network-wide party as on the game servers (2026-12-18, Robb: "party funktioniert quasi genau so ... einfach
 * netzwerk weit connected. übern proxy"), instead of a trip to the main world.
 */
public final class PartyLink implements Listener {

    private final JavaPlugin core;
    private Command registered;

    private PartyLink(JavaPlugin core) {
        this.core = core;
    }

    public static void install(JavaPlugin core) {
        Bukkit.getPluginManager().registerEvents(new PartyLink(core), core);
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (registered != null || !PartyBook.available()) {
            return;
        }
        CommandMap map = Bukkit.getCommandMap();
        if (map.getCommand("party") != null) {
            return;
        }
        PartyCommand party = new PartyCommand(new PartyService());
        registered = new Command("party", "Your party, across the network", "/party", List.of()) {
            @Override
            public boolean execute(CommandSender sender, String label, String[] args) {
                return party.onCommand(sender, this, label, args);
            }

            @Override
            public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
                List<String> out = party.onTabComplete(sender, this, alias, args);
                return out == null ? List.of() : out;
            }
        };
        if (map.getCommand("aetherparty") == null) {
            registered.setAliases(List.of("aetherparty"));
        }
        map.register("aetherioncore", registered);
        core.getLogger().info("Parties: /party answers here too (no other plugin took it).");
    }
}
