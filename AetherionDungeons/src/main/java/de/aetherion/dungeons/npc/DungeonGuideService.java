package de.aetherion.dungeons.npc;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.AetherKeys;
import de.aetherion.core.npc.CastSkins;
import de.aetherion.core.npc.FancyNpcFacade;
import de.aetherion.dungeons.AetherionDungeons;
import de.aetherion.dungeons.menu.DungeonGuideGUI;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Placeable briefing NPC — short line, then {@link DungeonGuideGUI}.
 */
public final class DungeonGuideService {

    public static final String NPC_ID = "dungeon_guide";
    public static final String DISPLAY_NAME = "Dungeon Scribe";
    public static final String FANCY_NAME = "ae_dungeon_guide";
    /** Painted cast skin {@code skins/cast/dungeon_scribe.png} (no villager body, no fallback). */
    public static final String CAST_ID = "dungeon_scribe";

    private final JavaPlugin plugin;
    private final File file;
    private Location saved;

    public DungeonGuideService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "guide-npc.yml");
    }

    public static NamespacedKey key(JavaPlugin plugin) {
        return AetherKeys.DUNGEON_NPC;
    }

    public static boolean isGuide(JavaPlugin plugin, Entity entity) {
        if (entity == null || plugin == null) {
            return false;
        }
        String id = entity.getPersistentDataContainer().get(key(plugin), PersistentDataType.STRING);
        if (NPC_ID.equals(id) || entity.getScoreboardTags().contains(NPC_ID)) {
            return true;
        }
        String name = entity.getCustomName();
        return name != null && name.contains(DISPLAY_NAME);
    }

    public static boolean isFancyGuideName(String fancyName) {
        return FANCY_NAME.equalsIgnoreCase(fancyName);
    }

    public static ItemStack createAnchor() {
        ItemStack item = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§5NPC Anchor §7(" + DISPLAY_NAME + ")");
            meta.setLore(List.of(
                    "§7Right-click a block to place",
                    "§f" + DISPLAY_NAME + "§7 there.",
                    "§eSneak + right-click §7despawns them.",
                    "",
                    "§8Players get a short tip, then a",
                    "§8dungeon briefing menu."
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(
                    new NamespacedKey(AetherionDungeons.getInstance(), "dungeon_guide_anchor"),
                    PersistentDataType.STRING,
                    NPC_ID
            );
            item.setItemMeta(meta);
        }
        return item;
    }

    public static boolean isAnchor(ItemStack item) {
        if (item == null || !item.hasItemMeta() || AetherionDungeons.getInstance() == null) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(
                new NamespacedKey(AetherionDungeons.getInstance(), "dungeon_guide_anchor"),
                PersistentDataType.STRING
        );
    }

    public void openFor(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        player.sendMessage("");
        Spoken.line(player, "§5" + DISPLAY_NAME + " §8» §fQuick briefing. Don't lose the clipboard.");
        player.sendMessage("");
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                DungeonGuideGUI.open(player, DISPLAY_NAME);
            }
        }, 25L);
    }

    public void load() {
        if (!file.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        String worldName = config.getString("guide.world");
        if (worldName == null) {
            return;
        }
        trySpawn(worldName, config, 0);
    }

    private void trySpawn(String worldName, FileConfiguration config, int attempt) {
        World world = plugin.getServer().getWorld(worldName);
        if (world == null || !fancyReady()) {
            if (attempt < 40) {
                plugin.getServer().getScheduler().runTaskLater(plugin,
                        () -> trySpawn(worldName, config, attempt + 1), 20L);
            } else if (world != null) {
                saved = locationFrom(config, world);
                ensureAt(saved);
            }
            return;
        }
        saved = locationFrom(config, world);
        ensureAt(saved);
    }

    private static Location locationFrom(FileConfiguration config, World world) {
        return new Location(
                world,
                config.getDouble("guide.x"),
                config.getDouble("guide.y"),
                config.getDouble("guide.z"),
                (float) config.getDouble("guide.yaw"),
                (float) config.getDouble("guide.pitch")
        );
    }

    private static boolean fancyReady() {
        if (!FancyNpcFacade.isAvailable()) {
            return true;
        }
        try {
            return FancyNpcFacade.isManagerLoaded(FancyNpcFacade.manager());
        } catch (ReflectiveOperationException ignored) {
            return true;
        }
    }

    public void save(Location location) {
        saved = location.clone();
        FileConfiguration config = new YamlConfiguration();
        config.set("guide.world", location.getWorld().getName());
        config.set("guide.x", location.getX());
        config.set("guide.y", location.getY());
        config.set("guide.z", location.getZ());
        config.set("guide.yaw", location.getYaw());
        config.set("guide.pitch", location.getPitch());
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            config.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save dungeon guide NPC: " + ex.getMessage());
        }
    }

    /** Boot restore — do not wipe FancyNPC (that deleted him from Fancy's save); strips villagers of older builds. */
    public void ensureAt(Location location) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        saved = location.clone();
        location.getWorld().getChunkAt(location).load();
        removeEntityGuidesOnly();
        if (spawnFancy(location)) {
            plugin.getLogger().info("Dungeon Scribe ready as FancyNPC at "
                    + location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ());
            return;
        }
        warnNotPlaced();
    }

    public void spawnAt(Location location) {
        despawnEntitiesOnly(false);
        location.getWorld().getChunkAt(location).load();
        save(location);
        if (spawnFancy(location)) {
            plugin.getLogger().info("Dungeon Scribe spawned as FancyNPC at "
                    + location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ());
            return;
        }
        warnNotPlaced();
    }

    /** No villager stand-in any more (Robb: no villagers on the network): without FancyNpcs the Scribe is not placed. */
    private void warnNotPlaced() {
        plugin.getLogger().warning("FancyNpcs missing or failed: Dungeon Scribe is not placed (no villager stand-ins).");
    }

    /** The painted skin was signed after the body went up: put it on and show the Scribe again. */
    private void refreshSkin() {
        try {
            if (!FancyNpcFacade.isAvailable()) {
                return;
            }
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), FANCY_NAME);
            if (npc == null) {
                return;
            }
            CastSkins.apply(plugin, FancyNpcFacade.data(npc), CAST_ID, false, null);
            FancyNpcFacade.removeFromPlayersQuiet(npc);
            FancyNpcFacade.spawnForAll(npc);
        } catch (Throwable ignored) {
        }
    }

    private boolean spawnFancy(Location location) {
        if (!FancyNpcFacade.isAvailable()) {
            return false;
        }
        try {
            Object manager = FancyNpcFacade.manager();
            Object existing = FancyNpcFacade.getNpc(manager, FANCY_NAME);
            if (existing != null) {
                Object data = FancyNpcFacade.data(existing);
                if (data != null) {
                    FancyNpcFacade.invokeQuiet(data, "setLocation", Location.class, location.clone());
                    // Saved by an older build without a skin: put the painted one on.
                    FancyNpcFacade.invokeQuiet(data, "setType", EntityType.class, EntityType.PLAYER);
                    CastSkins.apply(plugin, data, CAST_ID, false, this::refreshSkin);
                }
                FancyNpcFacade.invokeQuiet(existing, "setSaveToFile", boolean.class, true);
                FancyNpcFacade.moveForAll(existing);
                FancyNpcFacade.removeFromPlayersQuiet(existing);
                FancyNpcFacade.spawnForAll(existing);
                FancyNpcFacade.saveNpcs(manager, true);
                return true;
            }
            Object data = FancyNpcFacade.createNpcData(FANCY_NAME, new UUID(0L, 1L), location.clone());
            FancyNpcFacade.invoke(data, "setDisplayName", String.class, "§5§l" + DISPLAY_NAME);
            FancyNpcFacade.invoke(data, "setType", EntityType.class, EntityType.PLAYER);
            FancyNpcFacade.invoke(data, "setShowInTab", boolean.class, false);
            FancyNpcFacade.invoke(data, "setCollidable", boolean.class, false);
            FancyNpcFacade.invoke(data, "setTurnToPlayer", boolean.class, true);
            FancyNpcFacade.invokeQuiet(data, "setSpawnEntity", boolean.class, true);
            CastSkins.apply(plugin, data, CAST_ID, false, this::refreshSkin);
            Object npc = FancyNpcFacade.adapt(data);
            FancyNpcFacade.invokeQuiet(npc, "setSaveToFile", boolean.class, true);
            FancyNpcFacade.create(npc);
            FancyNpcFacade.register(manager, npc);
            FancyNpcFacade.spawnForAll(npc);
            FancyNpcFacade.saveNpcs(manager, true);
            return true;
        } catch (Throwable ex) {
            plugin.getLogger().warning("FancyNPC Dungeon Scribe failed: " + ex.getMessage());
            return false;
        }
    }

    public void despawnAll() {
        despawnEntitiesOnly(true);
        saved = null;
        if (file.exists() && !file.delete()) {
            plugin.getLogger().warning("Could not delete dungeon guide save.");
        }
    }

    private void despawnEntitiesOnly() {
        despawnEntitiesOnly(true);
    }

    private void despawnEntitiesOnly(boolean persistFancyRemoval) {
        removeFancyQuiet(persistFancyRemoval);
        Location previous = saved != null ? saved : readSaved();
        if (previous != null && previous.getWorld() != null) {
            previous.getWorld().getChunkAt(previous).load();
            for (Entity entity : previous.getWorld().getNearbyEntities(previous, 16, 16, 16)) {
                if (isGuide(plugin, entity)) {
                    entity.remove();
                }
            }
        }
        for (World world : plugin.getServer().getWorlds()) {
            for (Entity entity : List.copyOf(world.getEntities())) {
                if (isGuide(plugin, entity)) {
                    entity.remove();
                }
            }
        }
    }

    private void removeEntityGuidesOnly() {
        Location previous = saved != null ? saved : readSaved();
        if (previous != null && previous.getWorld() != null) {
            previous.getWorld().getChunkAt(previous).load();
            for (Entity entity : previous.getWorld().getNearbyEntities(previous, 16, 16, 16)) {
                if (isGuide(plugin, entity)) {
                    entity.remove();
                }
            }
        }
        for (World world : plugin.getServer().getWorlds()) {
            for (Entity entity : List.copyOf(world.getEntities())) {
                if (isGuide(plugin, entity)) {
                    entity.remove();
                }
            }
        }
    }

    private Location readSaved() {
        if (!file.exists()) {
            return null;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        String worldName = config.getString("guide.world");
        if (worldName == null) {
            return null;
        }
        World world = plugin.getServer().getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world,
                config.getDouble("guide.x"),
                config.getDouble("guide.y"),
                config.getDouble("guide.z"),
                (float) config.getDouble("guide.yaw"),
                (float) config.getDouble("guide.pitch"));
    }

    private void removeFancyQuiet(boolean persist) {
        try {
            if (!FancyNpcFacade.isAvailable()) {
                return;
            }
            Object manager = FancyNpcFacade.manager();
            Object npc = FancyNpcFacade.getNpc(manager, FANCY_NAME);
            if (npc == null) {
                return;
            }
            FancyNpcFacade.removeFromPlayersQuiet(npc);
            try {
                FancyNpcFacade.unregister(manager, npc);
            } catch (ReflectiveOperationException ignored) {
            }
            if (persist) {
                FancyNpcFacade.saveNpcs(manager, true);
            }
        } catch (Throwable ignored) {
        }
    }
}
