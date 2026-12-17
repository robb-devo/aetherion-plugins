package de.aetherion.foraging.ritual;

import de.aetherion.foraging.AetherionForaging;
import de.aetherion.foraging.ForageKeys;
import de.aetherion.foraging.habitat.ForageHabitatService;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The grove rite at the Wayshrine (2026-12-17, the new isle): the rite table is a prop of the isle ({@code fo_rite_table})
 * with a barrier in its cell at {@code rituals.grove}; a click on that barrier opens the rite. No block is ever placed
 * (the vanilla enchanting table of the old isle is gone). The DEV anchor only says where the table stands.
 */
public final class GroveRitualService implements Listener {

    private final AetherionForaging plugin;
    private final Map<UUID, Long> busyUntil = new ConcurrentHashMap<>();
    private Location grove;

    public GroveRitualService(AetherionForaging plugin) {
        this.plugin = plugin;
        reload();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    public void reload() {
        var cfg = plugin.getConfig();
        String worldName = cfg.getString("rituals.grove.world", cfg.getString("forage-isle.world", "world"));
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            world = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().getFirst();
        }
        double x = cfg.getDouble("rituals.grove.x", 619.5);
        double y = cfg.getDouble("rituals.grove.y", 90.0);
        double z = cfg.getDouble("rituals.grove.z", -146.5);
        grove = world == null ? null : new Location(world, x, y, z);
        if (!cfg.getBoolean("rituals.enabled", true)) {
            plugin.getLogger().info("Grove rituals disabled in config.");
        } else if (grove != null) {
            plugin.getLogger().info("Grove rite table (prop) at " + grove.getBlockX() + "," + grove.getBlockY() + ","
                    + grove.getBlockZ());
        }
    }

    public Location grove() {
        return grove == null ? null : grove.clone();
    }

    /** The table is part of the isle now: it stands wherever {@code rituals.grove} points. */
    public boolean isPlaced() {
        return grove != null;
    }

    public static ItemStack createAnchor() {
        ItemStack item = new ItemStack(Material.ENCHANTING_TABLE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§2Grove Rite Table");
            meta.setLore(List.of(
                    "§7DEV · the rite table is a prop of the isle",
                    "§7(the Wayshrine). Right-click: where it stands.",
                    "§7Heartwood pairs → 3 rotating rites."
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ForageKeys.groveTableAnchor(), PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static boolean isAnchor(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer()
                .has(ForageKeys.groveTableAnchor(), PersistentDataType.BYTE);
    }

    /** The old DEV anchor places nothing any more: it says where the built table is (staff only see this). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAnchor(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !isAnchor(event.getPlayer().getInventory().getItemInMainHand())) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.RIGHT_CLICK_AIR) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        player.sendMessage(grove == null ? "§cNo rituals.grove in config.yml."
                : "§aGrove rite table §7(prop) at §f" + grove.getBlockX() + " " + grove.getBlockY() + " " + grove.getBlockZ()
                + " §8· §7a click on its barrier opens the rite.");
    }

    /** A click on the rite table (the barrier in the prop's cell) opens the rite. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null) {
            return;
        }
        if (isAnchor(event.getPlayer().getInventory().getItemInMainHand())) {
            return;
        }
        if (!plugin.getConfig().getBoolean("rituals.enabled", true) || grove == null || grove.getWorld() == null) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked.getType() != Material.BARRIER) {
            return;
        }
        if (!ForageHabitatService.inIsleFootprint(clicked.getLocation())) {
            return;
        }
        if (!nearGrove(clicked.getLocation().add(0.5, 0.5, 0.5))) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        Long busy = busyUntil.get(player.getUniqueId());
        if (busy != null && busy > System.currentTimeMillis()) {
            de.aetherion.foraging.isle.ForageText.bar(player, "§7" + de.aetherion.foraging.isle.ForageText.t(player,
                    "The grove is still settling…", "Der Hain kommt noch zur Ruhe…"));
            return;
        }
        GroveRiteGUI.open(plugin, this, player);
    }

    private boolean nearGrove(Location at) {
        if (at.getWorld() == null || !at.getWorld().equals(grove.getWorld())) {
            return false;
        }
        double reach = plugin.getConfig().getDouble("rituals.grove.reach", 4.5);
        return at.distanceSquared(grove) <= reach * reach;
    }

    public void enact(Player player, GroveRiteCatalog.Rite rite) {
        if (player == null || rite == null) {
            return;
        }
        int buffSeconds = plugin.getConfig().getInt("rituals.buff-seconds", 240);
        int weatherSeconds = plugin.getConfig().getInt("rituals.weather-seconds", 300);
        busyUntil.put(player.getUniqueId(), System.currentTimeMillis() + 4000L);

        PotionEffectType primary = rite.primary();
        if (primary != null) {
            player.addPotionEffect(new PotionEffect(
                    primary, buffSeconds * 20, Math.max(0, rite.primaryAmp()), false, true, true));
        }
        if (rite.secondary() != null) {
            player.addPotionEffect(new PotionEffect(
                    rite.secondary(), buffSeconds * 20, 0, false, true, true));
        }
        if (rite.weather() != null && plugin.weather() != null) {
            plugin.weather().setRitualOverride(player, rite.weather(), weatherSeconds);
        }
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
        de.aetherion.foraging.isle.ForageText.note(player, de.aetherion.core.api.BarChrome.Icon.LEAF, "§a✦ " + rite.title(),
                net.kyori.adventure.text.format.NamedTextColor.GREEN, 120, "§7" + rite.blurb());
        Location fx = grove != null ? grove.clone().add(0, 1.1, 0) : player.getLocation();
        if (fx.getWorld() != null) {
            de.aetherion.core.api.Vfx.particle(fx.getWorld(), Particle.TOTEM_OF_UNDYING, fx, 28, 0.45, 0.55, 0.45, 0.15);
            de.aetherion.core.api.Vfx.particle(fx.getWorld(), Particle.ENCHANT, fx, 40, 0.6, 0.5, 0.6, 0.5);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        busyUntil.remove(event.getPlayer().getUniqueId());
    }
}
