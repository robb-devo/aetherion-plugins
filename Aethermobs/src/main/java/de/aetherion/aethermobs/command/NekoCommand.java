package de.aetherion.aethermobs.command;

import de.aetherion.aethermobs.AetherMobs;
import de.aetherion.aethermobs.pet.ActivePetManager;
import de.aetherion.aethermobs.pet.NekoBond;
import de.aetherion.aethermobs.pet.PetDefinition;
import de.aetherion.aethermobs.pet.PetInstance;
import de.aetherion.aethermobs.pet.PlayerPetCollection;
import de.aetherion.aethermobs.model.PetVariant;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;

import java.util.List;

/**
 * /neko: the only way Neko comes into the world. Works for the two bound accounts and nobody else; no rank,
 * permission or console can hand her out. For anybody else the command does not exist: it answers like an
 * unknown command and is left out of their tab list.
 *
 * <p>First use: Neko joins the collection and comes out at once. Later: she is called to her owner's side
 * (equipped), or sent back to the collection when she is already out.
 */
public final class NekoCommand implements CommandExecutor, TabCompleter, Listener {

    private static final TextColor NOTE = TextColor.color(0xC6DC4A);

    private final AetherMobs plugin;

    public NekoCommand(AetherMobs plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player) || !NekoBond.allowed(player)) {
            sender.sendMessage(Component.text("Unknown or incomplete command, see below for error",
                    NamedTextColor.RED));
            return true;
        }
        PetDefinition definition = plugin.getPetRegistry() == null ? null : plugin.getPetRegistry().get(NekoBond.ID);
        PlayerPetCollection collection = plugin.getPetCollection(player);
        ActivePetManager active = plugin.getActivePetManager();
        if (definition == null || collection == null || active == null || plugin.getPetGenerator() == null) {
            note(player, "Neko is asleep", "Neko schläft", "Try again in a moment.", "Versuch es gleich nochmal.");
            return true;
        }

        PetInstance neko = null;
        for (PetInstance pet : collection.getPets()) {
            if (NekoBond.is(pet)) {
                neko = pet;
                break;
            }
        }

        boolean fresh = neko == null;
        if (fresh) {
            neko = plugin.getPetGenerator().generate(definition, null, NekoBond.RARITY);
            neko.setVariant(PetVariant.NORMAL);
            // no first-catch EXP and no Aetherlex entry: she is not a catch
            collection.addPet(neko);
        } else if (collection.isEquipped(neko)) {
            collection.unequipPet(neko);
            active.dismiss(player);
            plugin.getPetDataManager().save(collection);
            note(player, "Neko", "Neko", "Back in your collection.", "Zurück in deiner Sammlung.");
            return true;
        }

        collection.equipPet(neko);
        plugin.getPetDataManager().save(collection);
        active.summon(player, neko);
        if (fresh) {
            note(player, "Neko joined you", "Neko ist bei dir", "She stays in your collection for good.",
                    "Sie bleibt für immer in deiner Sammlung.");
        } else {
            note(player, "Neko", "Neko", "Is with you.", "Ist bei dir.");
        }
        return true;
    }

    private void note(Player player, String title, String titleDe, String row, String rowDe) {
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        Component head = Component.text(german ? titleDe : title, NOTE);
        List<Component> rows = List.of(Component.text(german ? rowDe : row, NamedTextColor.GRAY));
        if (!de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.PAW, head, NOTE,
                rows, 70)) {
            de.aetherion.core.api.ActionBarLane.show(player, head.append(Component.text(" · ", NamedTextColor.DARK_GRAY))
                    .append(rows.get(0)), 60);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }

    /** Nobody else sees /neko in their command list. */
    @EventHandler
    public void onCommandList(PlayerCommandSendEvent event) {
        if (!NekoBond.allowed(event.getPlayer())) {
            event.getCommands().removeIf(name -> name.equalsIgnoreCase("neko") || name.equalsIgnoreCase("aethermobs:neko"));
        }
    }
}
