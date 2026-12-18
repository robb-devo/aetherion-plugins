package de.aetherion.quests.isle;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.chest.ExploreChestKind;
import de.aetherion.quests.chest.ExploreChestService;
import de.aetherion.quests.ui.QuestNote;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The main island's hidden chests (round islewalk; Robb, 2026-12-18: "ich glaube, es sind auch keinerlei hidden
 * chests verteilt? die hatten wir doch extra dafür gebaut. die dürfen auch gern in kleinen gebäuden sein ... damit
 * erkunden, belohnt wird"). The island generator hides them (lofts, small caves, under bushes) and lists each one in
 * {@code island.json} ({@code chests}); here one of the network's exploration chests is put on every such cell
 * ({@link ExploreChestService}: the look, the loot, once in twelve hours per player, the name plate where it is seen
 * whole), and the island keeps count the way Morningbell does: "Hidden chest 3 of 14" as a note under the compass,
 * and a small bonus for whoever finds them all.
 *
 * <p>Each chest is the scatter spot {@code main_<id>}. Putting them up is idempotent: on a restart a chest that
 * stands as the file says is left alone (no block is read, no chunk loaded); one whose cell, kind or facing changed
 * is moved, and a {@code main_} spot the file no longer lists is taken out of the world and the list.
 */
public final class IslandChests implements Listener {

    /** Scatter spot ids of the main island's chests: {@code main_<id>} ({@link IslandFile.Chest#spot()}). */
    public static final String SPOT_PREFIX = "main_";
    /** For finding every hidden chest of the island, once (Morningbell pays 150 for its six). */
    static final int ALL_BONUS = 250;

    private static IslandChests instance;

    private final AetherionQuests plugin;
    private final File file;
    /** World name to its chests: cell "x,y,z" to the chest's id. */
    private final Map<String, Map<String, String>> cells = new HashMap<>();
    /** What each player found (chest ids) and whether the bonus was paid. */
    private final Map<UUID, Set<String>> found = new HashMap<>();
    private final Set<UUID> paid = new LinkedHashSet<>();

    private IslandChests(AetherionQuests plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "island-chests.yml");
        load();
    }

    /** Starts the island's chests: put up a little after enable, once the chest service has restored its own. */
    public static IslandChests start(AetherionQuests plugin) {
        if (instance != null) {
            instance.stop();
        }
        instance = new IslandChests(plugin);
        Bukkit.getPluginManager().registerEvents(instance, plugin);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (instance != null) {
                for (World world : Bukkit.getWorlds()) {
                    instance.sync(world);
                }
            }
        }, 70L);
        return instance;
    }

    public static IslandChests get() {
        return instance;
    }

    public void stop() {
        save();
        if (instance == this) {
            instance = null;
        }
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("island-chests.enabled", true);
    }

    /** A player wipe: their finds and the bonus are forgotten (the chests' own twelve hours are the chest service's). */
    public void forget(UUID id) {
        if (id != null && (found.remove(id) != null | paid.remove(id))) {
            save();
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        World world = event.getWorld();
        Bukkit.getScheduler().runTaskLater(plugin, () -> sync(world), 20L);
    }

    // ------------------------------------------------------------------ putting them up

    /** Puts up this world's chests as its island.json lists them and takes out the ones it no longer lists. */
    void sync(World world) {
        ExploreChestService chests = plugin.getExploreChests();
        if (world == null || chests == null || !enabled()) {
            return;
        }
        IslandFile island = IslandFile.read(world.getWorldFolder());
        for (String problem : island.problems()) {
            plugin.getLogger().warning("island.json (" + world.getName() + "): " + problem);
        }
        String prefix = world.getName() + "|";
        Map<String, String> here = new LinkedHashMap<>();
        Set<String> wanted = new LinkedHashSet<>();
        int put = 0;
        int kept = 0;
        int refused = 0;
        for (IslandFile.Chest chest : island.chests()) {
            String key = prefix + chest.x() + "|" + chest.y() + "|" + chest.z();
            ExploreChestKind kind = ExploreChestKind.valueOf(chest.kind());
            BlockFace face = face(chest.facing());
            wanted.add(chest.spot());
            String at = chests.seededAt(chest.spot());
            if (key.equals(at) && chests.kindAt(key) == kind && chests.facingAt(key) == face) {
                here.put(cell(chest.x(), chest.y(), chest.z()), chest.id());
                kept++;
                continue;
            }
            // new, moved or changed: only now is the world touched (a chunk may load once)
            if (at != null && !at.equals(key)) {
                takeOut(chests, at);
            }
            Block block = world.getBlockAt(chest.x(), chest.y(), chest.z());
            if (chests.kindAt(key) != null) {
                chests.drop(block);
            }
            if (!free(block)) {
                plugin.getLogger().warning("island.json (" + world.getName() + "): chest " + chest.id() + " at "
                        + chest.x() + " " + chest.y() + " " + chest.z() + " stands in " + block.getType()
                        + ", not air; left out");
                chests.unseed(chest.spot());
                refused++;
                continue;
            }
            chests.seed(chest.spot(), block, kind, face);
            here.put(cell(chest.x(), chest.y(), chest.z()), chest.id());
            put++;
        }
        int out = 0;
        for (Map.Entry<String, String> spot : chests.seededSpots(SPOT_PREFIX).entrySet()) {
            String key = spot.getValue();
            if (wanted.contains(spot.getKey()) || key == null || !key.startsWith(prefix)) {
                continue;
            }
            takeOut(chests, key);
            chests.unseed(spot.getKey());
            out++;
        }
        if (here.isEmpty()) {
            cells.remove(world.getName());
        } else {
            cells.put(world.getName(), here);
        }
        if (put + kept + refused + out > 0) {
            plugin.getLogger().info("Hidden chests in " + world.getName() + ": " + here.size() + " stand (" + put
                    + " put up, " + kept + " as they were, " + out + " taken out, " + refused + " refused).");
        }
    }

    private static void takeOut(ExploreChestService chests, String chestKey) {
        if (chests.kindAt(chestKey) == null) {
            return;
        }
        Block block = ExploreChestService.blockAt(chestKey);
        if (block != null) {
            chests.drop(block);
        }
    }

    /** A chest goes only into air (or water, or a barrier of an older chest): never over a block of the island. */
    private static boolean free(Block block) {
        Material type = block.getType();
        return type.isAir() || type == Material.LIGHT || type == Material.WATER || type == Material.BARRIER;
    }

    static BlockFace face(String facing) {
        if (facing == null) {
            return BlockFace.SOUTH;
        }
        return switch (facing.toLowerCase(Locale.ROOT)) {
            case "north" -> BlockFace.NORTH;
            case "east" -> BlockFace.EAST;
            case "west" -> BlockFace.WEST;
            default -> BlockFace.SOUTH;
        };
    }

    private static String cell(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    // ------------------------------------------------------------------ counting the finds

    /** One of the island's chests was clicked: the chest service opens it, the island counts the find. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null || cells.isEmpty()) {
            return;
        }
        Block block = event.getClickedBlock();
        Map<String, String> here = cells.get(block.getWorld().getName());
        String id = here == null ? null : here.get(cell(block.getX(), block.getY(), block.getZ()));
        if (id == null) {
            return;
        }
        ExploreChestService chests = plugin.getExploreChests();
        if (chests == null || !chests.isExploreChest(block)) {
            return;
        }
        Player player = event.getPlayer();
        Set<String> mine = found.computeIfAbsent(player.getUniqueId(), k -> new LinkedHashSet<>());
        if (!mine.add(id)) {
            return;
        }
        int count = 0;
        for (String chest : here.values()) {
            if (mine.contains(chest)) {
                count++;
            }
        }
        int all = here.size();
        boolean bonus = count >= all && paid.add(player.getUniqueId());
        save();
        int have = count;
        // at once, with the chest's own spin (Robb 2026-12-05, Morningbell: "quasi sofort geben, dass man es wirklich
        // zuordnen kann"): the count belongs to the click on the chest
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (bonus) {
                String pay = "";
                CoinAccess coins = AetherServices.coins();
                if (coins != null) {
                    try {
                        coins.add(player, ALL_BONUS);
                        pay = "§6+" + ALL_BONUS + " coins §7for finding them all.";
                    } catch (RuntimeException ignored) {
                        // no purse on this server: the note still says it
                    }
                }
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.5f,
                        1.3f);
                List<String> rows = new ArrayList<>();
                rows.add("§f" + have + " §7of §f" + all + " §7on the island.");
                if (!pay.isEmpty()) {
                    rows.add(pay);
                }
                QuestNote.show(player, BarChrome.Icon.STAR, "Every hidden chest found", NamedTextColor.GOLD, rows,
                        160);
            } else {
                QuestNote.show(player, BarChrome.Icon.STAR, "Hidden chest " + have + " of " + all,
                        NamedTextColor.GOLD, have <= 1
                                ? List.of("§7The island hides " + (all - have) + " more.",
                                        "§7Each fills again after 12 hours.")
                                : List.of("§7" + (all - have) + " still hidden."), 120);
            }
        }, 3L);
    }

    /** "3 of 14" for staff tools and tests of a live server; null when the player's world has no hidden chests. */
    public String status(Player player) {
        Map<String, String> here = player == null ? null : cells.get(player.getWorld().getName());
        if (here == null) {
            return null;
        }
        Set<String> mine = found.getOrDefault(player.getUniqueId(), Set.of());
        int count = 0;
        for (String chest : here.values()) {
            if (mine.contains(chest)) {
                count++;
            }
        }
        return count + " of " + here.size() + (paid.contains(player.getUniqueId()) ? " (bonus paid)" : "");
    }

    // ------------------------------------------------------------------ the file

    private void load() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = yaml.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String raw : players.getKeys(false)) {
            UUID id;
            try {
                id = UUID.fromString(raw);
            } catch (IllegalArgumentException ex) {
                continue;
            }
            List<String> ids = players.getStringList(raw + ".found");
            if (!ids.isEmpty()) {
                found.put(id, new LinkedHashSet<>(ids));
            }
            if (players.getBoolean(raw + ".bonus", false)) {
                paid.add(id);
            }
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        Set<UUID> ids = new LinkedHashSet<>(found.keySet());
        ids.addAll(paid);
        for (UUID id : ids) {
            List<String> mine = new ArrayList<>(found.getOrDefault(id, Set.of()));
            if (!mine.isEmpty()) {
                yaml.set("players." + id + ".found", mine);
            }
            if (paid.contains(id)) {
                yaml.set("players." + id + ".bonus", true);
            }
        }
        try {
            de.aetherion.core.persist.AtomicYaml.save(yaml, file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save island-chests.yml: " + ex.getMessage());
        }
    }
}
