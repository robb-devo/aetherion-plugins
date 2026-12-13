package de.aetherion.hub.item;

import de.aetherion.hub.AetherionHub;
import de.aetherion.hub.model.HubSpawn;
import de.aetherion.hub.service.HubService;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HomesteadMarker {

    public static final String DEFAULT_SPAWN = "harbour";

    private final AetherionHub plugin;
    private final HubService hub;
    private final NamespacedKey key;
    private final NamespacedKey anchorKey;
    private final Map<UUID, BukkitTask> blinkTasks = new ConcurrentHashMap<>();

    public HomesteadMarker(AetherionHub plugin, HubService hub) {
        this.plugin = plugin;
        this.hub = hub;
        this.key = new NamespacedKey(plugin, "unlock_spawn");
        this.anchorKey = new NamespacedKey(plugin, "spawn_anchor");
    }

    public ItemStack create(String spawnId) {
        return create(spawnId, false);
    }

    public ItemStack createAnchor(String spawnId) {
        return create(spawnId, true);
    }

    private ItemStack create(String spawnId, boolean anchor) {
        HubSpawn spawn = hub.ensureId(spawnId);
        String name = spawn == null ? spawnId : spawn.displayName();
        String id = spawn == null ? spawnId : spawn.id();

        ItemStack item = new ItemStack(anchor ? Material.LODESTONE : Material.CAMPFIRE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(anchor ? "§cDEV §6" + name + " §8Anchor" : "§6" + name + " §8Marker");
            meta.setLore(anchor
                    ? List.of(
                            "§7Right-click to save this",
                            "§7teleport for §f" + name + "§7.",
                            "",
                            "§8Players unlock it via quests.",
                            "§eDoes not consume if sneak-held."
                    )
                    : List.of(
                            "§7Right-click to unlock",
                            "§f" + name + "§7 as a spawn.",
                            id.equals("mines") ? "§7Mine approach — deep tunnels beyond." : "§7Travel there via /spawns.",
                            "",
                            de.aetherion.core.api.JournalText.t("§eThen open the Aetherion Manager"),
                            "§eto set it as your spawn."
                    ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, id);
            if (anchor) {
                meta.getPersistentDataContainer().set(anchorKey, PersistentDataType.BYTE, (byte) 1);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isMarker(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.STRING);
    }

    public String spawnId(ItemStack item) {
        if (!isMarker(item)) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    public boolean isAnchor(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(anchorKey, PersistentDataType.BYTE);
    }

    public boolean use(Player player, ItemStack item) {
        String spawnId = spawnId(item);
        if (spawnId == null || spawnId.isBlank()) {
            return false;
        }

        if (isAnchor(item)) {
            if (hub.ensureId(spawnId) == null) {
                player.sendMessage("§cThat spawn was retired. Origin map only.");
                return false;
            }
            HubSpawn spawn = hub.setLocation(spawnId, player.getLocation(), true);
            if (spawn == null) {
                player.sendMessage("§cCould not save that spawn.");
                return false;
            }
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.7f, 1.35f);
            player.sendMessage("§aSaved teleport for §f" + spawn.displayName() + "§a.");
            player.sendMessage(de.aetherion.core.api.JournalText.t("§7Boss quests unlock this camp in Manager → Spawns."));
            return !player.isSneaking();
        }

        HubSpawn spawn = hub.ensureId(spawnId);
        if (spawn == null) {
            player.sendMessage("§cCould not create that spawn.");
            return false;
        }

        if (hub.isUnlocked(player, spawn.id()) && spawn.hasLocation()) {
            player.sendMessage("§eYou already unlocked §f" + spawn.displayName() + "§e.");
            return false;
        }

        if (!spawn.hasLocation()) {
            hub.setLocation(spawn.id(), player.getLocation(), false);
            player.sendMessage("§7No camp location was set yet — planted it here.");
        }

        hub.unlock(player.getUniqueId(), spawn.id());
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
        player.sendMessage("§aYou unlocked §f" + spawn.displayName() + "§a!");
        player.sendMessage(de.aetherion.core.api.JournalText.t("§7Open the Aetherion Manager → Spawns to make it your /spawn."));
        return true;
    }
}
