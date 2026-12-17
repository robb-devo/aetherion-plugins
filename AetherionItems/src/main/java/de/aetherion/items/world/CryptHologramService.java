package de.aetherion.items.world;

import de.aetherion.core.api.AetherServices;
import de.aetherion.items.core.ItemKeys;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The sign over the Crypt's gate (placed with a DEV tool): the place's name and a warning, floating at the mouth.
 *
 * <p>2026-12-17 (Robb on the new island: the Crypt and its sign "können wir sicher hier und da etwas polishen"): it
 * reads like the other labels of our world (the Exile's): a calm plate of dark glass, the name in the Veil's light, a
 * quiet warning under it, lit the same by day and night and seen from the rim of the Sinkhole, not from across the
 * Borderlands. English, German for whoever chose it: two displays, each shown only to its readers. No particles.
 *
 * <p>The displays are never saved with the chunk: they go up while the spot's chunk and entities are loaded and are
 * dropped with them. The old version saved it and re-spawned it whenever its id was not found, which happens every
 * time the chunk is unloaded, so one more display piled up every 10 s (293k on mmo-d by 2026-11-22, a 311 MB chunk
 * saved over and over). Displays saved by that version are removed when their chunk loads.
 */
public final class CryptHologramService implements Listener {

    /** The Veil's light (the Wall Crawler's eyes, the Crypt's plates): the name. */
    private static final TextColor NAME = TextColor.color(0xB9AAFF);
    /** A warning, not an alarm. */
    private static final TextColor WARN = TextColor.color(0xD98A8A);
    private static final TextColor QUIET = TextColor.color(0x9A93A8);
    /** The plate behind the text: the Exile's labels' dark glass. */
    private static final Color GLASS = Color.fromARGB(0x60, 10, 8, 14);

    private final JavaPlugin plugin;
    private final File file;
    private final NamespacedKey germanKey;
    private final Map<UUID, PlacedHolo> placed = new ConcurrentHashMap<>();

    public CryptHologramService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "crypt-holograms.yml");
        this.germanKey = new NamespacedKey(plugin, "crypt_holo_de");
        load();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        AetherServices.addLangListener(this::showTo);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::ensureDisplays, 80L, 200L);
    }

    /** The sign in one language: the name, and the warning under it. */
    static Component text(boolean german) {
        return Component.text(german ? "Die Krypta" : "The Crypt", NAME, TextDecoration.BOLD)
                .append(Component.newline())
                .append(Component.text(german ? "Gefahr" : "Danger", WARN))
                .append(Component.text(german ? " · Stärkeres lauert in der Tiefe" : " · something stronger waits below",
                        QUIET));
    }

    public ItemStack createTool() {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§5§lCrypt Hologram");
            meta.setLore(List.of(
                    "§7DEV · floating Crypt warning.",
                    "§7Place at the cave entrance.",
                    "",
                    "§eRight-click a block §7to place.",
                    "§eSneak + right-click §7removes nearby."
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(ItemKeys.cryptHoloTool(), PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isTool(ItemStack item) {
        return item != null
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(ItemKeys.cryptHoloTool(), PersistentDataType.BYTE);
    }

    public PlacedHolo place(Location location, Player player) {
        if (location == null || location.getWorld() == null) {
            return null;
        }
        Location at = location.clone().add(0.5, 1.85, 0.5);
        PlacedHolo holo = new PlacedHolo(
                UUID.randomUUID(),
                at.getWorld().getName(),
                at.getX(),
                at.getY(),
                at.getZ()
        );
        spawnDisplay(holo);
        placed.put(holo.id(), holo);
        save();
        if (player != null) {
            player.playSound(at, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 0.35f, 1.4f);
            player.sendMessage("§5Crypt hologram placed. §7Sneak-click with the tool to remove.");
        }
        return holo;
    }

    public boolean removeNearest(Location location, Player player) {
        PlacedHolo holo = nearest(location, 10);
        if (holo == null) {
            if (player != null) {
                player.sendMessage("§cNo Crypt hologram nearby.");
            }
            return false;
        }
        removeDisplay(holo);
        placed.remove(holo.id());
        save();
        if (player != null) {
            player.playSound(location, Sound.BLOCK_SCULK_CATALYST_BREAK, 0.7f, 0.8f);
            player.sendMessage("§eRemoved Crypt hologram.");
        }
        return true;
    }

    private void spawnDisplay(PlacedHolo holo) {
        World world = Bukkit.getWorld(holo.world());
        if (world == null) {
            return;
        }
        Location at = holo.location(world);
        if (!ready(at)) {
            // Never spawn into an unloaded chunk; the chunk-load hook puts it up once someone is near.
            return;
        }
        // Drop any leftover displays for this id / spot (prevents stacked text).
        removeDisplay(holo);
        for (int lang = 0; lang < 2; lang++) {
            boolean german = lang == 1;
            TextDisplay display = world.spawn(at, TextDisplay.class, spawned -> {
                spawned.text(text(german));
                spawned.setBillboard(Display.Billboard.CENTER);
                spawned.setSeeThrough(false);
                spawned.setShadowed(true);
                spawned.setAlignment(TextDisplay.TextAlignment.CENTER);
                spawned.setDefaultBackground(false);
                spawned.setBackgroundColor(GLASS);
                spawned.setBrightness(new Display.Brightness(15, 15));
                spawned.setViewRange(0.5f);
                spawned.setLineWidth(260);
                spawned.setPersistent(false);
                spawned.setGravity(false);
                spawned.setInvulnerable(true);
                spawned.setVisibleByDefault(false);
                spawned.setTransformation(new Transformation(
                        new Vector3f(),
                        new Quaternionf(),
                        new Vector3f(1.0f, 1.0f, 1.0f),
                        new Quaternionf()
                ));
                spawned.getPersistentDataContainer().set(
                        ItemKeys.cryptHoloDisplay(),
                        PersistentDataType.STRING,
                        holo.id().toString()
                );
                spawned.getPersistentDataContainer().set(germanKey, PersistentDataType.BYTE, (byte) (german ? 1 : 0));
                spawned.addScoreboardTag("aetherion_crypt_holo");
            });
            holo.displayId(lang, display.getUniqueId());
            for (Player player : world.getPlayers()) {
                show(player, display);
            }
        }
    }

    /** Each reader sees the sign in their language, the other one not at all. */
    private void show(Player player, TextDisplay display) {
        Byte flag = display.getPersistentDataContainer().get(germanKey, PersistentDataType.BYTE);
        boolean german = flag != null && flag == 1;
        if (AetherServices.german(player) == german) {
            player.showEntity(plugin, display);
        } else {
            player.hideEntity(plugin, display);
        }
    }

    /** One player's view of every sign up in their world (join, a world change, a language change). */
    public void showTo(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        for (PlacedHolo holo : placed.values()) {
            if (!holo.world().equals(player.getWorld().getName())) {
                continue;
            }
            for (int lang = 0; lang < 2; lang++) {
                UUID id = holo.displayId(lang);
                if (id != null && Bukkit.getEntity(id) instanceof TextDisplay display && display.isValid()) {
                    show(player, display);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> showTo(player), 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> showTo(player), 5L);
    }

    private void removeDisplay(PlacedHolo holo) {
        for (int lang = 0; lang < 2; lang++) {
            UUID id = holo.displayId(lang);
            if (id != null) {
                Entity entity = Bukkit.getEntity(id);
                if (entity != null) {
                    entity.remove();
                }
                holo.displayId(lang, null);
            }
        }
        World world = Bukkit.getWorld(holo.world());
        if (world == null) {
            return;
        }
        Location at = holo.location(world);
        if (!ready(at)) {
            return;
        }
        for (Entity entity : world.getNearbyEntities(at, 2.0, 3.0, 2.0)) {
            if (isCryptHolo(entity)) {
                entity.remove();
            }
        }
    }

    private void ensureDisplays() {
        for (PlacedHolo holo : placed.values()) {
            World world = Bukkit.getWorld(holo.world());
            if (world == null) {
                continue;
            }
            if (!ready(holo.location(world))) {
                continue;
            }
            Entity english = holo.displayId(0) == null ? null : Bukkit.getEntity(holo.displayId(0));
            Entity german = holo.displayId(1) == null ? null : Bukkit.getEntity(holo.displayId(1));
            if (english instanceof TextDisplay en && en.isValid() && german instanceof TextDisplay de && de.isValid()) {
                // Kill extras that may have stacked on the same spot; keep everyone's view right.
                cullDuplicates(holo, en.getUniqueId(), de.getUniqueId());
                for (Player player : world.getPlayers()) {
                    show(player, en);
                    show(player, de);
                }
                continue;
            }
            spawnDisplay(holo);
        }
    }

    private void cullDuplicates(PlacedHolo holo, UUID keepEnglish, UUID keepGerman) {
        World world = Bukkit.getWorld(holo.world());
        if (world == null) {
            return;
        }
        for (Entity entity : world.getNearbyEntities(holo.location(world), 2.0, 3.0, 2.0)) {
            UUID id = entity.getUniqueId();
            if (!id.equals(keepEnglish) && !id.equals(keepGerman) && isCryptHolo(entity)) {
                entity.remove();
            }
        }
    }

    /**
     * Chunk-load hook: drops crypt displays that an older build saved into the chunk, then puts up the holograms
     * that stand in it (next tick, once the load has settled).
     */
    public void onEntitiesLoaded(Chunk chunk, List<Entity> entities) {
        int purged = 0;
        for (Entity entity : entities) {
            if (isCryptHolo(entity)) {
                entity.remove();
                purged++;
            }
        }
        if (purged > 0) {
            plugin.getLogger().info("Crypt hologram: removed " + purged + " saved display(s) in chunk "
                    + chunk.getX() + "," + chunk.getZ() + " of " + chunk.getWorld().getName() + ".");
        }
        String worldName = chunk.getWorld().getName();
        for (PlacedHolo holo : placed.values()) {
            if (holo.world().equals(worldName)
                    && ((int) Math.floor(holo.x()) >> 4) == chunk.getX()
                    && ((int) Math.floor(holo.z()) >> 4) == chunk.getZ()) {
                holo.displayId(0, null);
                holo.displayId(1, null);
                plugin.getServer().getScheduler().runTask(plugin, () -> spawnDisplay(holo));
            }
        }
    }

    private static boolean isCryptHolo(Entity entity) {
        return entity instanceof TextDisplay
                && (entity.getScoreboardTags().contains("aetherion_crypt_holo")
                || entity.getPersistentDataContainer().has(ItemKeys.cryptHoloDisplay(), PersistentDataType.STRING));
    }

    /** True once the spot's chunk and its entities are loaded (never loads the chunk itself). */
    private static boolean ready(Location at) {
        World world = at.getWorld();
        int cx = at.getBlockX() >> 4;
        int cz = at.getBlockZ() >> 4;
        return world != null && world.isChunkLoaded(cx, cz) && world.getChunkAt(cx, cz).isEntitiesLoaded();
    }

    private PlacedHolo nearest(Location location, double max) {
        if (location == null || location.getWorld() == null) {
            return null;
        }
        PlacedHolo best = null;
        double bestDist = max * max;
        for (PlacedHolo holo : placed.values()) {
            if (!holo.world().equals(location.getWorld().getName())) {
                continue;
            }
            double dist = holo.location(location.getWorld()).distanceSquared(location);
            if (dist <= bestDist) {
                bestDist = dist;
                best = holo;
            }
        }
        return best;
    }

    private void save() {
        YamlConfiguration config = new YamlConfiguration();
        List<Map<String, Object>> list = new ArrayList<>();
        for (PlacedHolo holo : placed.values()) {
            list.add(Map.of(
                    "id", holo.id().toString(),
                    "world", holo.world(),
                    "x", holo.x(),
                    "y", holo.y(),
                    "z", holo.z()
            ));
        }
        config.set("holograms", list);
        try {
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save crypt-holograms.yml: " + exception.getMessage());
        }
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        List<?> raw = config.getList("holograms");
        if (raw == null) {
            return;
        }
        for (Object entry : raw) {
            if (!(entry instanceof Map<?, ?> map)) {
                continue;
            }
            try {
                UUID id = UUID.fromString(String.valueOf(map.get("id")));
                String world = String.valueOf(map.get("world"));
                double x = ((Number) map.get("x")).doubleValue();
                double y = ((Number) map.get("y")).doubleValue();
                double z = ((Number) map.get("z")).doubleValue();
                placed.put(id, new PlacedHolo(id, world, x, y, z));
            } catch (RuntimeException ignored) {
            }
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, this::ensureDisplays, 40L);
    }

    public static final class PlacedHolo {
        private final UUID id;
        private final String world;
        private final double x;
        private final double y;
        private final double z;
        /** The English display and the German one. */
        private final UUID[] displayIds = new UUID[2];

        public PlacedHolo(UUID id, String world, double x, double y, double z) {
            this.id = id;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public UUID id() {
            return id;
        }

        public String world() {
            return world;
        }

        public double x() {
            return x;
        }

        public double y() {
            return y;
        }

        public double z() {
            return z;
        }

        /** The display of one language: 0 English, 1 German. */
        public UUID displayId(int lang) {
            return displayIds[lang];
        }

        public void displayId(int lang, UUID displayId) {
            displayIds[lang] = displayId;
        }

        public Location location(World world) {
            return new Location(world, x, y, z);
        }
    }
}
