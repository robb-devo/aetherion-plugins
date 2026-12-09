package de.aetherion.mining.veins;

import de.aetherion.core.npc.FancyBody;
import de.aetherion.mining.AetherionMining;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * The Foreman who ships miners down to Jawcamp: admin-placed with an anchor (spot saved in {@code npcs.yml}), plus his
 * twin at the Veins hub who sends them back up. Both are FancyNpcs bodies in a painted skin ({@link FancyBody},
 * {@code ae_veins_*}) with his name on a small label; no villagers (without FancyNpcs he is not placed). Clicks reach
 * {@link VeinsListener} through {@link #onClick}.
 */
public final class VeinsNpcs {

    public static final String ID = "veins_foreman";
    public static final String DISPLAY = "Foreman";
    /** FancyNpcs name prefix of the Foreman's bodies. */
    public static final String BODY_PREFIX = "ae_veins_";
    private static final String ENTRANCE_BODY = BODY_PREFIX + "foreman";
    /** The hub Foreman is one body per Veins world: {@code ae_veins_exit_<world>}. */
    private static final String EXIT_PREFIX = BODY_PREFIX + "exit_";
    private static final String CAST_ID = "veins_foreman";

    private final AetherionMining plugin;
    private final File file;
    private Location entrance;
    private FancyBody.Click clickHandler;
    private boolean routed;

    public VeinsNpcs(AetherionMining plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "npcs.yml");
    }

    public static NamespacedKey key(AetherionMining plugin) {
        return new NamespacedKey(plugin, "veins_npc");
    }

    /** Tagged entities of the Foreman: his name labels, and the villager bodies and hitboxes of older builds. */
    public static boolean isNpc(Entity entity) {
        if (entity == null) {
            return false;
        }
        AetherionMining plugin = AetherionMining.getInstance();
        if (plugin != null && entity.getPersistentDataContainer().has(key(plugin), PersistentDataType.STRING)) {
            return true;
        }
        return entity.getScoreboardTags().contains(ID);
    }

    public static ItemStack anchor() {
        ItemStack item = new ItemStack(Material.LANTERN);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6NPC Anchor §7(" + DISPLAY + ")");
            meta.setLore(List.of(
                    "§7Right-click a block to place",
                    "§f" + DISPLAY + "§7 there.",
                    "§eSneak + right-click §7removes him.",
                    "",
                    "§7Players talk to him for",
                    "§eThe Veins §7teleport.",
                    "§8Requires Mining Skill 30+",
                    "",
                    "§8Admin tool — not consumed"
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            AetherionMining plugin = AetherionMining.getInstance();
            if (plugin != null) {
                meta.getPersistentDataContainer().set(key(plugin), PersistentDataType.STRING, "anchor");
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static boolean isAnchor(ItemStack item) {
        AetherionMining plugin = AetherionMining.getInstance();
        if (plugin == null || item == null || !item.hasItemMeta()) {
            return false;
        }
        String tag = item.getItemMeta().getPersistentDataContainer().get(key(plugin), PersistentDataType.STRING);
        return "anchor".equals(tag);
    }

    public void loadEntrance() {
        if (!file.exists()) {
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        String worldName = config.getString("entrance.world");
        if (worldName == null) {
            return;
        }
        World world = plugin.getServer().getWorld(worldName);
        if (world == null) {
            return;
        }
        entrance = new Location(
                world,
                config.getDouble("entrance.x"),
                config.getDouble("entrance.y"),
                config.getDouble("entrance.z"),
                (float) config.getDouble("entrance.yaw"),
                (float) config.getDouble("entrance.pitch")
        );
        // Always clear first: persistent labels (and old builds' villagers) stack on every reload otherwise.
        removeAllEntrances(world);
        spawnAt(entrance, false);
    }

    public void spawnEntrance(Location location) {
        removeAround(entrance);
        entrance = location.clone();
        spawnAt(entrance, false);
        save();
    }

    public void spawnExit(World world, int hubY) {
        if (world == null) {
            return;
        }
        removeHub(world);
        Location location = new Location(world, 3.5, hubY + 1, -7.5, 180f, 0f);
        spawnAt(location, true);
    }

    public void removeEntrance() {
        FancyBody.remove(ENTRANCE_BODY);
        removeAround(entrance);
        entrance = null;
        if (file.exists() && !file.delete()) {
            plugin.getLogger().warning("Could not delete veins NPC save.");
        }
    }

    /** Clicks on the Foreman's bodies go to {@code handler} (registered once FancyNpcs is up). */
    public void onClick(FancyBody.Click handler) {
        this.clickHandler = handler;
        routeClicks();
    }

    private void routeClicks() {
        if (routed || clickHandler == null || !FancyBody.available()) {
            return;
        }
        FancyBody.onClick(plugin, BODY_PREFIX, clickHandler);
        routed = true;
    }

    /** Admin sneak-click on a Foreman body ({@code name} as FancyNpcs reports it): takes that one away. */
    public boolean tryRemoveClicked(String name) {
        if (ENTRANCE_BODY.equals(name)) {
            removeEntrance();
            return true;
        }
        if (name != null && name.startsWith(EXIT_PREFIX)) {
            Location at = FancyBody.location(name);
            FancyBody.remove(name);
            if (at != null && at.getWorld() != null) {
                removeHub(at.getWorld());
            }
            return true;
        }
        return false;
    }

    private static String exitBody(World world) {
        String clean = world.getName().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        return EXIT_PREFIX + (clean.length() > 24 ? clean.substring(0, 24) : clean);
    }

    private void spawnAt(Location location, boolean exit) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        if (!exit) {
            removeAround(location);
        }
        location.getWorld().getChunkAt(location).load();
        routeClicks();
        FancyBody.Spec spec = new FancyBody.Spec(plugin, exit ? exitBody(location.getWorld()) : ENTRANCE_BODY, location)
                .skin(CAST_ID, false)
                .hand(new ItemStack(Material.IRON_PICKAXE))
                .turnToPlayer(true, 6);
        if (!FancyBody.spawn(spec)) {
            return;
        }
        // his name as the villager showed it: only up close, not through walls
        TextDisplay label = location.getWorld().spawn(location.clone().add(0, 2.3, 0), TextDisplay.class, d -> {
            d.text(LegacyComponentSerializer.legacySection().deserialize("§6" + DISPLAY));
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(true);
            d.setSeeThrough(false);
            d.setViewRange(0.2f);
            d.setPersistent(true);
        });
        label.addScoreboardTag(ID);
        tag(label, exit ? "exit" : "entrance");
    }

    private void tag(Entity entity, String kind) {
        entity.getPersistentDataContainer().set(key(plugin), PersistentDataType.STRING, kind);
    }

    private void save() {
        if (entrance == null || entrance.getWorld() == null) {
            return;
        }
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        FileConfiguration config = new YamlConfiguration();
        config.set("entrance.world", entrance.getWorld().getName());
        config.set("entrance.x", entrance.getX());
        config.set("entrance.y", entrance.getY());
        config.set("entrance.z", entrance.getZ());
        config.set("entrance.yaw", entrance.getYaw());
        config.set("entrance.pitch", entrance.getPitch());
        try {
            config.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save veins NPC: " + exception.getMessage());
        }
    }

    private void removeAround(Location location) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        location.getWorld().getChunkAt(location).load();
        for (Entity entity : location.getWorld().getNearbyEntities(location, 24, 24, 24)) {
            if (isNpc(entity)) {
                entity.remove();
            }
        }
    }

    private void removeAllEntrances(World world) {
        if (world == null) {
            return;
        }
        for (Entity entity : List.copyOf(world.getEntities())) {
            if (!isNpc(entity)) {
                continue;
            }
            String kind = entity.getPersistentDataContainer().get(key(plugin), PersistentDataType.STRING);
            if (kind == null || "entrance".equals(kind)) {
                entity.remove();
            }
        }
    }

    private void removeHub(World world) {
        FancyBody.remove(exitBody(world));
        for (Entity entity : List.copyOf(world.getEntities())) {
            if (!isNpc(entity)) {
                continue;
            }
            String kind = entity.getPersistentDataContainer().get(key(plugin), PersistentDataType.STRING);
            if ("exit".equals(kind)) {
                entity.remove();
            }
        }
    }
}
