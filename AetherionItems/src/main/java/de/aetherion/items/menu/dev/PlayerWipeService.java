package de.aetherion.items.menu.dev;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.network.NetworkLang;
import de.aetherion.core.network.ServerNames;
import de.aetherion.core.wipe.WipeLayout;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.rank.RankBadgeService;
import de.aetherion.items.storage.LoadoutManager;
import de.aetherion.items.world.ColosseumGateService;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * Full account wipe from the DEV menu: the character goes back to a newcomer's, so the lobby sends them to
 * Morningbell again.
 *
 * <p>Three steps. The stores of this server are emptied live (RAM and disk) and the player is kicked, so no quit
 * hook can save stale RAM. Then, once the quit hooks have run (they pack the character and save the quest file
 * once more), every file named after the player goes: in the network's shared folder (character in flight,
 * ledger, shared progress, the Morningbell ticket, language, chat badge) and in the per-player folders of every
 * backend (vanilla player files, storage, loadouts, quests, pets, hub, beta, Essentials). Without the ledger, the
 * quest file and the ticket the lobby sees a newcomer, writes a fresh ticket and Morningbell clears its own
 * leftovers ({@code Sandbox}).
 *
 * <p>Never touched: ranks (player-ranks.yml, the shared {@code ranks/} records, LuckPerms, TAB; special ranks
 * such as Admin stay), other players,
 * configs. What other running backends hold in RAM inside shared multi-player files (coins.yml and the like on a
 * server the player is not on) stays until that server's next wipe; a new character arriving there overwrites
 * what it carries.
 */
public final class PlayerWipeService {

    public record Result(String name, UUID id, boolean kicked, List<String> cleared, String note) {
    }

    /** Shared folders whose files are per player (named {@code <uuid>…}). */
    private static final List<String> SHARED_AREAS = List.of("transfer", "progress", "tutorial", "lang", "badges");
    /** Per-player folders inside each backend. */
    private static final List<String> SERVER_AREAS = List.of(
            "plugins/AetherionItems/storage", "plugins/AetherionItems/loadouts",
            "plugins/AetherionQuests/players", "plugins/AetherionQuests/data",
            "plugins/AetherMobs/pets",
            "plugins/AetherionHub/players", "plugins/AetherionHub/origin-players",
            "plugins/AetherionBeta/players",
            "plugins/AetherionCore/carry",
            "plugins/AetherionDungeons/transfer-snapshots",
            "plugins/Essentials/userdata");
    private static final List<String> WORLD_AREAS = List.of("playerdata", "stats", "advancements");

    private PlayerWipeService() {
    }

    public static Result wipe(AetherionItems plugin, UUID targetId, Player operator) {
        if (plugin == null || targetId == null) {
            return new Result("?", targetId, false, List.of(), "missing target");
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(targetId);
        String name = offline.getName() != null ? offline.getName() : targetId.toString();
        List<String> cleared = new ArrayList<>();
        Player online = Bukkit.getPlayer(targetId);
        boolean wasOnline = online != null && online.isOnline();

        // 1) Live player body — inventory / XP / effects while still here
        if (wasOnline) {
            clearBody(online);
            cleared.add("inventory+ender+xp");
        }

        // 2) Skills / loadout pads (skill slots)
        if (plugin.getSkills() != null) {
            plugin.getSkills().wipePlayer(targetId);
            cleared.add("skills");
        }

        // 3) Economy
        if (plugin.getCoins() != null) {
            plugin.getCoins().wipePlayer(targetId);
            cleared.add("coins");
        }
        if (plugin.getShards() != null) {
            plugin.getShards().wipePlayer(targetId);
            cleared.add("shards");
        }
        if (plugin.getMarket() != null && plugin.getMarket().wipePlayer(targetId) > 0) {
            cleared.add("market");
        }

        // 4) Progression flags / codex / recipes / blueprints / boosts
        if (plugin.progress() != null) {
            plugin.progress().wipePlayer(targetId);
            cleared.add("progress-flags");
        }
        if (plugin.getCodex() != null) {
            plugin.getCodex().wipePlayer(targetId);
            cleared.add("codex");
        }
        if (plugin.recipeUnlocks() != null) {
            plugin.recipeUnlocks().wipePlayer(targetId);
            cleared.add("recipes");
        }
        if (plugin.blueprintUnlocks() != null) {
            plugin.blueprintUnlocks().wipePlayer(targetId);
            cleared.add("blueprints");
        }
        if (plugin.xpBoost() != null) {
            plugin.xpBoost().wipePlayer(targetId);
            cleared.add("xp-boost");
        }
        ColosseumGateService gate = ColosseumGateService.get();
        if (gate != null) {
            gate.wipePlayer(targetId);
            cleared.add("colosseum");
        }

        // 5) Storage pages + armor pads (loadouts)
        if (plugin.getStorageInventory() != null && wasOnline) {
            plugin.getStorageInventory().clearStorage(online);
            cleared.add("storage");
        }
        new LoadoutManager(plugin).wipePlayer(targetId);
        cleared.add("loadouts");

        // 6) Rank → Adventurer (never strip special ranks / Admin)
        wipeRank(plugin, targetId, cleared);

        // 7) The other plugins on this server (reflection — no compile deps)
        if (wipeQuests(targetId, online)) {
            cleared.add("quests+npc-memory");
        }
        if (wipeHub(targetId)) {
            cleared.add("hub");
        }
        if (wipePets(targetId)) {
            cleared.add("pets");
        }
        if (invoke(plugin("AetherionBeta"), "store", "reset", targetId)) {
            cleared.add("beta");
        }
        wipeIsleProfiles(targetId, online, cleared);
        if (Boolean.TRUE.equals(call(call(plugin("AetherionGuilds"), "getPersonalIslands"), "wipe",
                new Class<?>[] {UUID.class, boolean.class}, targetId, true))) {
            cleared.add("island");
        }

        // 8) Files first (the lobby must not see the old ticket or language when the kick lands there), then kick
        int files = sweep(plugin, targetId, true);
        boolean kicked = false;
        if (wasOnline) {
            Player still = Bukkit.getPlayer(targetId);
            if (still != null && still.isOnline()) {
                still.kickPlayer("§cAccount wiped§7 — back to a brand-new character.\n"
                        + "§7Join again and press §fPlay§7: Morningbell starts from the first bell.");
                kicked = true;
            }
        }
        // 9) After the quit hooks (character pack, quest file, Morningbell entry): everything named after them again
        Bukkit.getScheduler().runTaskLater(plugin, () -> afterQuit(plugin, targetId, name, operator, true), 2L);
        // late savers (one second on); the lobby may already have written the fresh ticket by then, it stays
        Bukkit.getScheduler().runTaskLater(plugin, () -> afterQuit(plugin, targetId, name, operator, false), 20L);
        cleared.add("network-files");

        String note = "Ranks kept. Next join: Play → Morningbell, fresh.";
        plugin.getLogger().info("DEV wipe " + name + " (" + targetId + ") by "
                + (operator == null ? "console" : operator.getName())
                + ": " + String.join(", ", cleared) + " (" + files + " files before the kick)");
        if (operator != null && operator.isOnline()) {
            operator.sendMessage("§c§lWIPE §7→ §f" + name);
            operator.sendMessage("§7Cleared: §f" + String.join("§8, §f", cleared));
            if (kicked) {
                operator.sendMessage("§ePlayer kicked so RAM could not re-save stale data.");
            }
            operator.sendMessage("§a" + note);
        }
        return new Result(name, targetId, kicked, List.copyOf(cleared), note);
    }

    private static void afterQuit(AetherionItems plugin, UUID id, String name, Player operator, boolean tutorial) {
        if (Bukkit.getPlayer(id) != null) {
            plugin.getLogger().warning("DEV wipe " + name + ": back on this server already, files left as they are.");
            return;
        }
        // caches that would bring the old state back on this server
        invoke(plugin("AetherionTutorial"), "store", "forget", id);
        NetworkLang.refresh(id);
        int files = sweep(plugin, id, tutorial);
        if (files > 0) {
            plugin.getLogger().info("DEV wipe " + name + ": " + files + " more files after the quit.");
        }
        if (!tutorial && operator != null && operator.isOnline() && !operator.getUniqueId().equals(id)) {
            operator.sendMessage("§7Wipe of §f" + name + "§7: network files gone. Their next §fPlay §7opens Morningbell.");
        }
    }

    // ------------------------------------------------------------------ files

    /** Deletes every file named after the player: shared folder, then the per-player folders of every backend. */
    private static int sweep(AetherionItems plugin, UUID id, boolean tutorial) {
        String prefix = id.toString();
        int removed = 0;
        Plugin coreRaw = Bukkit.getPluginManager().getPlugin("AetherionCore");
        AetherionCore core = coreRaw instanceof AetherionCore c ? c : AetherionCore.get();
        File shared = null;
        try {
            File transfer = ServerNames.snapshotDir(core);
            shared = transfer == null ? null : transfer.getParentFile();
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("DEV wipe: shared folder not found: " + ex.getMessage());
        }
        if (shared != null && shared.isDirectory()) {
            for (String area : SHARED_AREAS) {
                if (!tutorial && area.equals("tutorial")) {
                    continue;
                }
                removed += deleteNamed(plugin, new File(shared, area).toPath(), prefix, 5);
            }
        }
        Set<File> servers = new LinkedHashSet<>();
        servers.add(canonical(Bukkit.getWorldContainer()));
        if (core != null) {
            try {
                for (File peer : new WipeLayout(core, core.getServer().getWorldContainer()).peerServerFolders()) {
                    servers.add(canonical(peer));
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("DEV wipe: backend folders not listed: " + ex.getMessage());
            }
        }
        for (File server : servers) {
            if (server == null || !new File(server, "plugins/AetherionCore").isDirectory()) {
                continue;
            }
            for (String area : SERVER_AREAS) {
                removed += deleteNamed(plugin, new File(server, area).toPath(), prefix, 1);
            }
            File world = new File(server, levelName(server));
            for (String area : WORLD_AREAS) {
                removed += deleteNamed(plugin, new File(world, area).toPath(), prefix, 1);
            }
        }
        return removed;
    }

    /** Regular files below {@code root} (links are never followed) whose name starts with {@code prefix}. */
    private static int deleteNamed(AetherionItems plugin, Path root, String prefix, int depth) {
        if (!Files.isDirectory(root)) {
            return 0;
        }
        List<Path> hits;
        try (Stream<Path> walk = Files.walk(root, depth)) {
            hits = walk.filter(p -> p.getFileName().toString().startsWith(prefix)
                    && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).toList();
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().warning("DEV wipe: could not read " + root + ": " + ex.getMessage());
            return 0;
        }
        int removed = 0;
        for (Path hit : hits) {
            try {
                if (Files.deleteIfExists(hit)) {
                    removed++;
                }
            } catch (IOException ex) {
                plugin.getLogger().warning("DEV wipe: could not delete " + hit + ": " + ex.getMessage());
            }
        }
        return removed;
    }

    private static String levelName(File server) {
        File props = new File(server, "server.properties");
        if (props.isFile()) {
            Properties properties = new Properties();
            try (InputStream in = Files.newInputStream(props.toPath())) {
                properties.load(in);
                String level = properties.getProperty("level-name", "world").trim();
                return level.isEmpty() ? "world" : level;
            } catch (IOException | IllegalArgumentException ignored) {
            }
        }
        return "world";
    }

    private static File canonical(File file) {
        if (file == null) {
            return null;
        }
        try {
            return file.getCanonicalFile();
        } catch (IOException ex) {
            return file.getAbsoluteFile();
        }
    }

    // ------------------------------------------------------------------ this server

    private static void clearBody(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.clear();
        inv.setArmorContents(null);
        inv.setExtraContents(null);
        player.getEnderChest().clear();
        player.setItemOnCursor(null);
        player.setLevel(0);
        player.setExp(0f);
        player.setTotalExperience(0);
        player.setFoodLevel(20);
        player.setSaturation(5f);
        player.setFireTicks(0);
        var maxHealth = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (maxHealth != null) {
            player.setHealth(Math.min(player.getHealth(), maxHealth.getValue()));
        }
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(GameMode.SURVIVAL);
        }
        // Drop worn loadout runtime so armor pads don't snap back on quit
        try {
            if (AetherionItems.getInstance() != null
                    && AetherionItems.getInstance().getLoadoutListener() != null) {
                de.aetherion.core.api.ProgressAccess access = AetherServices.progress();
                if (access != null) {
                    access.resetLoadoutRuntime(player);
                }
            }
        } catch (RuntimeException ignored) {
        }
    }

    private static void wipeRank(AetherionItems plugin, UUID targetId, List<String> cleared) {
        RankBadgeService ranks = plugin.ranks();
        if (ranks == null) {
            return;
        }
        // Golden: never strip special ranks via wipe. Level rank follows XP wipe separately.
        RankBadgeService.Rank extra = ranks.extraFor(targetId);
        if (extra != null) {
            cleared.add("rank-kept-special:" + extra.group());
            return;
        }
        ranks.setRank(targetId, "adventurer");
        cleared.add("rank→adventurer");
    }

    private static boolean wipeQuests(UUID targetId, Player online) {
        Plugin quests = plugin("AetherionQuests");
        if (quests == null) {
            return false;
        }
        try {
            Object manager = quests.getClass().getMethod("getQuestManager").invoke(quests);
            if (online != null && online.isOnline()) {
                manager.getClass().getMethod("resetAllQuests", Player.class).invoke(manager, online);
            } else {
                Object storage = quests.getClass().getMethod("getPlayerQuestStorage").invoke(quests);
                storage.getClass().getMethod("wipePlayer", UUID.class).invoke(storage, targetId);
                manager.getClass().getMethod("forgetPlayer", UUID.class).invoke(manager, targetId);
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            Bukkit.getLogger().log(Level.WARNING, "Quest wipe failed for " + targetId, ex);
            return false;
        }
        try {
            Class<?> memory = Class.forName("de.aetherion.quests.npc.NpcMemory", true, quests.getClass().getClassLoader());
            Object instance = memory.getMethod("get").invoke(null);
            if (instance != null) {
                memory.getMethod("wipe", UUID.class).invoke(instance, targetId);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // older Quests jar: no NPC memory to forget
        }
        return true;
    }

    private static boolean wipeHub(UUID targetId) {
        return call(call(plugin("AetherionHub"), "getHub"), "wipePlayer", new Class<?>[] {UUID.class}, targetId) != null;
    }

    private static boolean wipePets(UUID targetId) {
        Plugin mobs = plugin("AetherMobs");
        if (mobs == null) {
            return false;
        }
        try {
            try {
                Object active = mobs.getClass().getMethod("getActivePetManager").invoke(mobs);
                Player online = Bukkit.getPlayer(targetId);
                if (active != null && online != null && online.isOnline()) {
                    try {
                        active.getClass().getMethod("unequip", Player.class).invoke(active, online);
                    } catch (NoSuchMethodException ignored) {
                        active.getClass().getMethod("removeAll").invoke(active);
                    }
                }
            } catch (ReflectiveOperationException ignored) {
            }
            Object collection = mobs.getClass().getMethod("getPetCollection", UUID.class).invoke(mobs, targetId);
            if (collection != null) {
                collection.getClass().getMethod("clear").invoke(collection);
                Object dataManager = mobs.getClass().getMethod("getPetDataManager").invoke(mobs);
                if (dataManager != null) {
                    for (Method method : dataManager.getClass().getMethods()) {
                        if ("save".equals(method.getName()) && method.getParameterCount() == 1) {
                            method.invoke(dataManager, collection);
                            break;
                        }
                    }
                }
            }
            return true;
        } catch (ReflectiveOperationException ex) {
            Bukkit.getLogger().log(Level.WARNING, "Pet wipe failed for " + targetId, ex);
            return false;
        }
    }

    /** Farm Eldervale, Fishing Isle and Mining Isle profiles of this server (online), Foraging Isle by id. */
    private static void wipeIsleProfiles(UUID targetId, Player online, List<String> cleared) {
        if (online != null && online.isOnline()) {
            try {
                if (AetherServices.farming() != null && AetherServices.farming().devAction(online, "profile:reset") != null) {
                    cleared.add("farm-isle");
                }
                if (AetherServices.fishing() != null && AetherServices.fishing().devAction(online, "profile:reset") != null) {
                    cleared.add("fish-isle");
                }
                if (AetherServices.mining() != null && AetherServices.mining().devAction(online, "profile:reset") != null) {
                    cleared.add("mine-isle");
                }
            } catch (RuntimeException ex) {
                Bukkit.getLogger().log(Level.WARNING, "Isle profile wipe failed for " + targetId, ex);
            }
        }
        Plugin foraging = plugin("AetherionForaging");
        if (foraging == null) {
            return;
        }
        try {
            Class<?> isle = Class.forName("de.aetherion.foraging.isle.ForageIsle", true, foraging.getClass().getClassLoader());
            Object instance = isle.getMethod("get").invoke(null);
            Object profiles = call(instance, "profiles");
            if (profiles != null) {
                profiles.getClass().getMethod("wipe", UUID.class).invoke(profiles, targetId);
                cleared.add("forage-isle");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            Bukkit.getLogger().log(Level.WARNING, "Foraging Isle wipe failed for " + targetId, ex);
        }
    }

    // ------------------------------------------------------------------ reflection helpers

    private static final Object DONE = new Object();

    private static Plugin plugin(String name) {
        Plugin plugin = Bukkit.getPluginManager().getPlugin(name);
        return plugin != null && plugin.isEnabled() ? plugin : null;
    }

    /** {@code target.getter().method(id)}; true when it ran. */
    private static boolean invoke(Object target, String getter, String method, UUID id) {
        Object inner = call(target, getter);
        if (inner == null) {
            return false;
        }
        try {
            inner.getClass().getMethod(method, UUID.class).invoke(inner, id);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            Bukkit.getLogger().log(Level.WARNING, "DEV wipe: " + getter + "()." + method + " failed for " + id, ex);
            return false;
        }
    }

    private static Object call(Object target, String method) {
        return call(target, method, new Class<?>[0]);
    }

    /**
     * Public method by name: its result ({@link #DONE} for a void method), or null when the target or the method
     * is missing (or it threw).
     */
    private static Object call(Object target, String method, Class<?>[] types, Object... args) {
        if (target == null) {
            return null;
        }
        try {
            Method found = target.getClass().getMethod(method, types);
            Object result = found.invoke(target, args);
            return found.getReturnType() == void.class ? DONE : result;
        } catch (NoSuchMethodException ex) {
            return null;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            Bukkit.getLogger().log(Level.WARNING, "DEV wipe: " + method + " failed", ex);
            return null;
        }
    }
}
