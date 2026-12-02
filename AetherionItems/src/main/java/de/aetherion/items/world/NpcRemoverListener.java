package de.aetherion.items.world;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.menu.dev.DevBridges;

import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class NpcRemoverListener implements Listener {

    public static ItemStack create() {
        ItemStack item = new ItemStack(Material.BONE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§c§lNPC Remover");
            meta.setLore(List.of(
                    "§7DEV · despawn an Aetherion NPC.",
                    "",
                    "§eRight-click a quest NPC",
                    "§eor the Dungeon Keeper /",
                    "§eLucky Vince.",
                    "§7Service desks (Trader, Bazaar…):",
                    "§7sneak-click their anchor.",
                    "§7Definition stays — place the",
                    "§7anchor again to move them."
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.npcRemover(), PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static boolean isRemover(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(ItemKeys.npcRemover(), PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onNpc(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!isRemover(player.getInventory().getItemInMainHand())) {
            return;
        }
        event.setCancelled(true);
        if (!player.isOp() && !player.hasPermission("aetherion.dev")) {
            player.sendMessage("§cDEV only.");
            return;
        }
        Entity target = event.getRightClicked();
        // Service desks (Trader, Gear Trader, Silas, Liquidator, Bazaar, Auction House) are living NPCs now:
        // sneak-click their anchor to despawn. An old villager body of one only goes away here.
        String legacyDesk = de.aetherion.items.economy.ServiceNpcs.legacyId(target);
        if (legacyDesk != null) {
            target.remove();
            player.sendMessage("§eRemoved an old §f" + de.aetherion.items.economy.ServiceNpcs.label(legacyDesk)
                    + "§e villager body.");
            return;
        }
        if (de.aetherion.items.casino.CasinoService.isCasinoNpc(target)) {
            target.remove();
            player.sendMessage("§eDespawned §fLucky Vince§e. Place the gold nugget again to move him.");
            return;
        }
        if (de.aetherion.items.casino.CasinoCabinet.despawn(target)) {
            player.sendMessage("§ePacked up the §fSlot Machine§e.");
            return;
        }
        if (de.aetherion.items.casino.RouletteCabinet.despawn(target)) {
            player.sendMessage("§ePacked up the §fRoulette Table§e.");
            return;
        }
        if (DevBridges.despawnDungeonKeeper(target)) {
            player.sendMessage("§eDespawned §fDungeon Keeper§e. Place the lantern again to move him.");
            return;
        }
        String questName = DevBridges.despawnQuestNpc(target);
        if (questName != null) {
            player.sendMessage("§eDespawned §f" + questName + "§e. Place the anchor again to move him.");
            return;
        }
        player.sendMessage("§cNot an Aetherion NPC.");
    }
}
