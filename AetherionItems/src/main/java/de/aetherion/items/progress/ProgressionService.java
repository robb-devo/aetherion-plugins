package de.aetherion.items.progress;

import de.aetherion.core.persist.AtomicYaml;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.codex.CodexService;
import de.aetherion.items.skill.SkillService;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ProgressionService {

    public static final int ISLAND_LEVEL = 20;
    public static final int GUILD_LEVEL = 75;
    /** Joining a guild (and opening /guild) comes with the island; founding one stays at {@link #GUILD_LEVEL}. */
    public static final int GUILD_JOIN_LEVEL = ISLAND_LEVEL;

    public enum Flag {
        TRADER,
        WORKBENCH,
        ANVIL,
        SPAWN_UNLOCKER,
        SKILLS,
        PETS,
        /** The Stash (2026-12-15): the Quartermaster in the Capital hands it over, right after Miss Ledger's stamp. */
        STASH
    }

    private final AetherionItems plugin;
    private final File file;
    private final Map<UUID, EnumSet<Flag>> flags = new ConcurrentHashMap<>();
    private volatile boolean dirty;

    public ProgressionService(AetherionItems plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "progress.yml");
        load();
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::saveIfDirty,
                de.aetherion.items.core.SaveSlot.PROGRESS.firstRunTicks(), de.aetherion.items.core.SaveSlot.PERIOD_TICKS);
    }

    public boolean unlock(Player player, Flag flag) {
        if (player == null || flag == null) {
            return false;
        }
        EnumSet<Flag> set = flags.computeIfAbsent(player.getUniqueId(), ignored -> EnumSet.noneOf(Flag.class));
        if (!set.add(flag)) {
            return false;
        }
        dirty = true;
        return true;
    }

    /** Unlock + toast. Returns true only on first unlock. */
    public boolean unlockWithToast(Player player, Flag flag, String title, String subtitle) {
        if (!unlock(player, flag)) {
            return false;
        }
        UnlockToast.show(player, title, subtitle);
        return true;
    }

    public boolean has(Player player, Flag flag) {
        if (player == null || flag == null) {
            return false;
        }
        EnumSet<Flag> set = flags.get(player.getUniqueId());
        return set != null && set.contains(flag);
    }

    public boolean skills(Player player) {
        return has(player, Flag.SKILLS);
    }

    public boolean pets(Player player) {
        return has(player, Flag.PETS);
    }

    public boolean shop(Player player) {
        return true;
    }

    public boolean bazaar(Player player) {
        return has(player, Flag.TRADER);
    }

    public boolean auction(Player player) {
        return has(player, Flag.TRADER);
    }

    public boolean collection(Player player) {
        CodexService codex = plugin.getCodex();
        return codex != null && codex.hasAnyBlock(player);
    }

    public boolean bestiary(Player player) {
        CodexService codex = plugin.getCodex();
        return codex != null && codex.hasAnyKill(player);
    }

    public boolean journal(Player player) {
        CodexService codex = plugin.getCodex();
        return codex != null && codex.hasAnyBossKill(player);
    }

    public boolean recipeBook(Player player) {
        return has(player, Flag.WORKBENCH);
    }

    public boolean craftingTable(Player player) {
        return has(player, Flag.WORKBENCH);
    }

    public boolean anvil(Player player) {
        return has(player, Flag.ANVIL);
    }

    public boolean island(Player player) {
        SkillService skills = plugin.getSkills();
        return skills != null && skills.accountLevel(player) >= ISLAND_LEVEL;
    }

    /** Founding a guild (Level 75). For joining and the /guild menu use {@link #guildJoin(Player)}. */
    public boolean guild(Player player) {
        SkillService skills = plugin.getSkills();
        return skills != null && skills.accountLevel(player) >= GUILD_LEVEL;
    }

    /** Joining a guild and opening /guild (Level 20, same as the island), as Guilds itself allows it. */
    public boolean guildJoin(Player player) {
        SkillService skills = plugin.getSkills();
        return skills != null && skills.accountLevel(player) >= GUILD_JOIN_LEVEL;
    }

    public boolean spawns(Player player) {
        return has(player, Flag.SPAWN_UNLOCKER) || hubHasBonusSpawn(player);
    }

    /**
     * Where a locked Journal tile opens, with the place from the place-name table (2026-11-27), in the player's
     * language. Shown on the tile itself and in the action bar, never in chat.
     */
    public String hint(Player player, Flag flag) {
        String isle = morningbell(player, flag);
        if (isle != null) {
            return de.aetherion.core.api.JournalText.t(isle);
        }
        return de.aetherion.core.api.JournalText.t(switch (flag) {
            case TRADER -> de.aetherion.core.exile.Say.t(player,
                    "§7Visit the Merchant at Anker Harbour once.",
                    "§7Besuch einmal den Merchant in Anker Harbour.");
            case WORKBENCH -> de.aetherion.core.exile.Say.t(player,
                    "§7The Craftsman at Anker Harbour opens crafting and the Recipe Book.",
                    "§7Der Craftsman in Anker Harbour öffnet Werkbank und Rezeptbuch.");
            case ANVIL -> de.aetherion.core.exile.Say.t(player,
                    "§7Temper's forge, between the Capital and the Mines, opens the Anvil.",
                    "§7Tempers Schmiede zwischen Hauptstadt und Minen öffnet den Amboss.");
            case SPAWN_UNLOCKER -> de.aetherion.core.exile.Say.t(player,
                    "§7Get your first spawn unlocker. The map then has opinions.",
                    "§7Hol dir deinen ersten Spawn-Freischalter.");
            case SKILLS -> de.aetherion.core.exile.Say.t(player,
                    "§7Miss Ledger in the Capital opens your skills page.",
                    "§7Miss Ledger in der Hauptstadt öffnet deine Skill-Seite.");
            case PETS -> de.aetherion.core.exile.Say.t(player,
                    "§7Lark at the Farm hands you Catch Spheres and opens Pets.",
                    "§7Lark auf der Farm gibt dir Fangkugeln und öffnet Pets.");
            case STASH -> de.aetherion.core.exile.Say.t(player,
                    "§7The Quartermaster behind the small market in the Capital hands you your Stash.",
                    "§7Der Quartermaster hinter dem kleinen Markt der Hauptstadt gibt dir deinen Vorrat.");
        });
    }

    /**
     * On Morningbell (the server that runs AetherionTutorial) a locked tile names who on the island opens it, not a
     * place on the mainland nobody has seen yet (2026-12-06: Ben clicked the Recipe Book in his first minute and
     * was sent to "the Craftsman at Anker Harbour"). Null elsewhere, or for flags the island does not open.
     */
    private String morningbell(Player player, Flag flag) {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("AetherionTutorial")) {
            return null;
        }
        return switch (flag) {
            case WORKBENCH -> de.aetherion.core.exile.Say.t(player,
                    "§7Burr opens the workbench and the Recipe Book: bring him wood from the trees.",
                    "§7Burr öffnet Werkbank und Rezeptbuch: Bring ihm Holz von den Bäumen.");
            case ANVIL -> de.aetherion.core.exile.Say.t(player,
                    "§7Ansel opens the Anvil at his forge, a few lessons from now.",
                    "§7Ansel öffnet den Amboss an seiner Schmiede, ein paar Lektionen später.");
            case PETS -> de.aetherion.core.exile.Say.t(player,
                    "§7Wren opens Pets at her sheep fold above the village.",
                    "§7Wren öffnet Pets an ihrem Schafpferch über dem Dorf.");
            case SKILLS -> de.aetherion.core.exile.Say.t(player,
                    "§7Hilde opens your skills page at the Old Watch.",
                    "§7Hilde öffnet deine Skill-Seite an der Alten Wacht.");
            case TRADER -> de.aetherion.core.exile.Say.t(player,
                    "§7The market opens on the mainland: the Merchant at Anker Harbour.",
                    "§7Der Markt öffnet auf dem Festland: der Merchant in Anker Harbour.");
            case STASH -> de.aetherion.core.exile.Say.t(player,
                    "§7Your Stash waits on the mainland: the Quartermaster in the Capital.",
                    "§7Dein Vorrat wartet auf dem Festland: der Quartermaster in der Hauptstadt.");
            default -> null;
        };
    }

    public String collectionHint() {
        return "§7Break your first block. Paperwork follows.";
    }

    public String bestiaryHint() {
        return "§7Make your first kill. The mobs are keeping score.";
    }

    public String journalHint() {
        return "§7Slay a dungeon boss. Then the receipts.";
    }

    public String islandHint() {
        return "§7Reach Level §f" + ISLAND_LEVEL + "§7 to claim your island.";
    }

    public String guildHint() {
        return "§7Found your own guild at Level §f" + GUILD_LEVEL + "§7.";
    }

    public String guildJoinHint() {
        return "§7Reach Level §f" + GUILD_JOIN_LEVEL + "§7 to join a guild. Founding one opens at §f"
                + GUILD_LEVEL + "§7.";
    }

    private boolean hubHasBonusSpawn(Player player) {
        if (player == null) {
            return false;
        }
        de.aetherion.core.api.HubAccess hub = de.aetherion.core.api.AetherServices.hub();
        return hub != null && hub.hasBonusSpawn(player.getUniqueId());
    }

    public void save() {
        YamlConfiguration config = file.exists()
                ? YamlConfiguration.loadConfiguration(file)
                : new YamlConfiguration();
        flags.forEach((id, set) -> {
            if (set == null || set.isEmpty()) {
                return;
            }
            config.set("players." + id, set.stream().map(flag -> flag.name().toLowerCase(Locale.ROOT)).toList());
        });
        try {
            AtomicYaml.save(config, file, plugin.getLogger());
            dirty = false;
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not save progress.yml: " + exception.getMessage());
        }
    }

    public void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    public void overlayPlayerFromDisk(UUID playerId) {
        if (playerId == null || !file.isFile()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = config.getConfigurationSection("players");
        if (root == null || !root.contains(playerId.toString())) {
            return;
        }
        loadPlayer(root, playerId.toString());
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = config.getConfigurationSection("players");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            loadPlayer(root, key);
        }
    }

    private void loadPlayer(ConfigurationSection root, String key) {
        try {
            UUID id = UUID.fromString(key);
            EnumSet<Flag> set = EnumSet.noneOf(Flag.class);
            for (String name : root.getStringList(key)) {
                try {
                    set.add(Flag.valueOf(name.toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException ignored) {
                }
            }
            if (set.isEmpty()) {
                flags.remove(id);
            } else {
                flags.put(id, set);
            }
        } catch (IllegalArgumentException ignored) {
        }
    }


    /** Drop all Manager / unlock flags for this player (RAM + progress.yml). */
    public void wipePlayer(UUID playerId) {
        if (playerId == null) {
            return;
        }
        flags.remove(playerId);
        YamlConfiguration config = file.exists()
                ? YamlConfiguration.loadConfiguration(file)
                : new YamlConfiguration();
        config.set("players." + playerId, null);
        try {
            AtomicYaml.save(config, file, plugin.getLogger());
            dirty = false;
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not wipe progress for " + playerId + ": " + exception.getMessage());
            dirty = true;
        }
    }

}
