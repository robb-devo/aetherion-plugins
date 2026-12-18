package de.aetherion.items.rank;

import de.aetherion.core.persist.AtomicYaml;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class RankBadgeService implements Listener {

    public record Rank(String group, int weight, String prefix, String display) {
    }

    public static final List<Rank> RANKS = List.of(
            new Rank("adventurer", 10, "&8[&7✦&8] &f", "§7Adventurer"),
            new Rank("veteran", 20, "&8[&a⚔&8] &f", "§aVeteran"),
            new Rank("champion", 30, "&8[&9◆&8] &f", "§9Champion"),
            new Rank("legend", 40, "&8[&6✧&8] &f", "§6Legend"),
            new Rank("mythwright", 50, "&8[&d✶&8] &f", "§dMythwright"),
            new Rank("aetherborn", 60, "&8[&5☯&8] &f", "§5§lAetherborn"),
            new Rank("celestine", 70, "&8[&b✧&8] &f", "§bCelestine"),
            new Rank("sovereign", 80, "&8[&e♛&8] &f", "§e§lSovereign"),
            new Rank("ascendant", 82, "&8[&3◈&8] &f", "§3Ascendant"),
            new Rank("empyrean", 84, "&8[&c❖&8] &f", "§c§lEmpyrean"),
            new Rank("eternal", 86, "&8[&4✶&8] &f", "§4§lEternal"),
            new Rank("aetherion", 88, "&8[&5♛&8] &f", "§5§lAetherion"),
            new Rank("mvpplusplus", 90, "&6[MVP&c++&6] &f", "§6MVP§c++"),
            // Ultra extras — high TAB, never parked on the XP row.
            // Beta 93 (rainbow) · Citrus 94 (citrus dye) · Monkey 95 (content + celestial) · Admin 100.
            new Rank("beta", 93, RainbowDye.prefixStatic(), "§d§lBeta Tester"),
            new Rank("citrus", 94, CitrusDye.prefixStatic(), "§e§lCitrus"),
            new Rank("monkey", 95, CelestialDye.monkeyPrefixStatic(), "§b§lMonkey"),
            // Shuminite only. Display-only like Owner: no LuckPerms prefix or parent group.
            new Rank("coowner", 99, "&#FF3FBF[Co-Owner] &f", "§x§f§f§3§f§b§f§lCo-Owner"),
            // Group key stays "admin" (player-ranks.yml, LuckPerms, Dev Menu); Robb's rank is shown as Owner.
            new Rank("admin", 100, "&4[&6Owner&4] &f", "§6§lOwner")
    );

    /**
     * Staff / Homie cosmetic extras sit on top of Aetherion XP ranks.
     * Standing rule: every future Homie special rank copies Monkey —
     * EXTRA + high TAB weight (near admin / mvpplusplus).
     * Never add them to the Adventurer→Aetherion progression row.
     * <p>
     * Monkey = content tools + celestial #B2FFFF. Citrus = citrus dye only.
     * Beta = rainbow cosmetics only. The level title stays
     * {@link #aetherionTitle(Player)} — dyes are a prefix, not a replacement.
     * TAB GROUPS order (Monkey first among Homie cosmetics):
     * {@code admin, monkey, citrus, beta, mvpplusplus, …progression}.
     * <p>
     * Ultras stay until removed — XP progression sync never overwrites them.
     */
    private static final Set<String> EXTRA = Set.of("admin", "coowner", "monkey", "citrus", "beta", "mvpplusplus");

    private static final String DEFAULT_GROUP = "mvpplusplus";
    private static final String DEFAULT_PREFIX = "&6[MVP&c++&6] ";
    public static final UUID DAVID = UUID.fromString("365ffd9c-009c-4a9d-b0a5-14dea8768dee");
    /**
     * Robb's profile (IGN {@code A3therion}). This is the existing hard-coded owner
     * id from {@code ranks.mvpplusplus.players} — not a name check. Mojang's
     * {@code Robb} account is a different UUID and must not receive Admin.
     * Admin cosmetic display is exclusive to this id, and only when the rank menu stored it.
     */
    public static final UUID ROBB = UUID.fromString("c46afc0c-488b-430f-83a7-98f8a5df3ac5");
    /** Co-Owner's name. Bound to his UUID once (server user cache or first join), then kept by UUID. */
    private static final String COOWNER_NAME = "Shuminite";
    /** Shuminite's profile once bound ({@code bound.coowner} in player-ranks.yml, or {@code ranks.coowner.uuid}). */
    private static volatile UUID coOwner;

    private final JavaPlugin plugin;
    private final File file;
    private final Object saveLock = new Object();
    private final ConcurrentHashMap<UUID, String> assigned = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, String> extras = new ConcurrentHashMap<>();
    private final Set<UUID> forced = ConcurrentHashMap.newKeySet();
    /** Extras intentionally cleared on this JVM — must be deleted from shared disk on save. */
    private final Set<UUID> clearedExtras = ConcurrentHashMap.newKeySet();
    /**
     * Special ranks as the whole network knows them: one tiny file per player in the shared folder,
     * {@code ranks/<uuid>.txt} (the group, or empty once it was taken away). {@code player-ranks.yml} is a file of
     * its own on every backend and only learns a rank from a character that arrives with it, so the tutorial isle,
     * reached from the hub without one, never showed special ranks. Null where no shared folder exists.
     */
    private final File sharedDir;

    public RankBadgeService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "player-ranks.yml");
        this.sharedDir = sharedRanksDir();
        RankGlyphs.enabled(plugin.getConfig().getBoolean("ranks.badges", true));
        load();
        bindCoOwner();
    }

    public static RankBadgeService apply(JavaPlugin plugin) {
        if (plugin == null) {
            return null;
        }
        RankBadgeService service = new RankBadgeService(plugin);
        plugin.getServer().getPluginManager().registerEvents(service, plugin);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            service.seedShared();
            service.syncGroups();
            for (Player player : Bukkit.getOnlinePlayers()) {
                service.applyTo(player);
            }
        }, 40L);
        plugin.getServer().getScheduler().runTaskTimer(plugin, service::paintOnlineDyed, 80L, 8L);
        return service;
    }

    public boolean isMvpPlusPlus(UUID playerId) {
        return playerId != null && mvpPlayers().contains(playerId);
    }

    public boolean hasMvpPlusPlus(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        if (isMvpPlusPlus(playerId)) {
            return true;
        }
        String stored = extras.get(playerId);
        return "mvpplusplus".equalsIgnoreCase(stored);
    }

    public String mvpPrefix() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("ranks.mvpplusplus");
        String prefix = section == null ? DEFAULT_PREFIX : section.getString("prefix", DEFAULT_PREFIX);
        return ChatColor.translateAlternateColorCodes('&', prefix == null ? DEFAULT_PREFIX : prefix);
    }

    public String mvpGroup() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("ranks.mvpplusplus");
        String group = section == null ? DEFAULT_GROUP : section.getString("group", DEFAULT_GROUP);
        return group == null || group.isBlank() ? DEFAULT_GROUP : group.toLowerCase(Locale.ROOT);
    }

    public Rank rankByGroup(String group) {
        if (group == null || group.isBlank() || group.equalsIgnoreCase("default")) {
            return RANKS.get(0);
        }
        if (group.equalsIgnoreCase("owner")) {
            group = "admin";
        }
        if (group.equalsIgnoreCase("co-owner")) {
            group = "coowner";
        }
        String key = group.toLowerCase(Locale.ROOT);
        for (Rank rank : RANKS) {
            if (rank.group().equals(key)) {
                return rank;
            }
        }
        return RANKS.get(0);
    }

    public boolean isExtra(String group) {
        return isPermanentExtra(group);
    }

    /** Ultra extras — never part of XP progression wipe. */
    public static boolean isPermanentExtra(String group) {
        if (group == null || group.isBlank()) {
            return false;
        }
        String key = group.toLowerCase(Locale.ROOT);
        return EXTRA.contains(key) || key.equals("owner");
    }

    /** LuckPerms groups XP sync may replace. Extras are never in this set. */
    public static Set<String> xpManagedGroups() {
        Set<String> groups = new java.util.LinkedHashSet<>();
        for (Rank rank : RANKS) {
            if (!isPermanentExtra(rank.group())) {
                groups.add(rank.group());
            }
        }
        return Set.copyOf(groups);
    }

    public static Set<String> extraGroups() {
        return EXTRA;
    }

    public static int rankWeight(String group) {
        if (group == null || group.isBlank()) {
            return 0;
        }
        String key = group.toLowerCase(Locale.ROOT);
        if (key.equals("owner")) {
            key = "admin";
        }
        for (Rank rank : RANKS) {
            if (rank.group().equals(key)) {
                return rank.weight();
            }
        }
        return 0;
    }

    public String displayTitle(Player player) {
        return aetherionTitle(player);
    }

    /** Level title (Adventurer, Veteran, …). Cosmetics do not replace this. */
    public String aetherionTitle(Player player) {
        if (player == null) {
            return "";
        }
        de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
        int level = items == null || items.getSkills() == null ? 1 : items.getSkills().accountLevel(player);
        return de.aetherion.items.skill.AetherionLevel.coloredTitle(level);
    }

    public String ultraTitle(Player player) {
        String group = player == null ? null : cosmeticGroup(player);
        if (group == null || group.isBlank()) {
            Rank extra = extraRank(player);
            if (extra == null) {
                return "";
            }
            group = extra.group();
        }
        if ("monkey".equalsIgnoreCase(group)) {
            return CelestialDye.monkeyBadge().trim();
        }
        if ("citrus".equalsIgnoreCase(group)) {
            return CitrusDye.badge().trim();
        }
        if ("beta".equalsIgnoreCase(group)) {
            return RainbowDye.badge().trim();
        }
        Rank extra = extraRank(player);
        return extra == null ? "" : extra.display();
    }

    public boolean hasUltra(Player player) {
        return extraRank(player) != null;
    }

    /**
     * Right-hand scoreboard line. Same order as chat and the Tab player list:
     * special rank (if any), then the colored level tag, then the name.
     */
    public String sidebarLine1(Player player) {
        return nametag(player);
    }

    public String sidebarLine2(Player player) {
        return hasUltra(player) ? aetherionTitle(player) : "";
    }

    /**
     * Composite used by {@code %aetherion_tab_prefix%} and {@code %aetherion_chat_prefix%}.
     * Cosmetic dye first, then the account level tag. The level title is separate.
     */
    public String tabPrefix(Player player) {
        if (player == null) {
            return "§f";
        }
        String levelTag = "";
        de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
        if (items != null && items.getSkills() != null) {
            if (RankGlyphs.enabled()) {
                // Pack badges: cosmetic pill, then the level pill. Plain characters, so TAB, chat and nametags carry them.
                return RankGlyphs.cosmetic(cosmeticGroup(player)) + RankGlyphs.level(items.getSkills().accountLevel(player))
                        + " §f";
            }
            levelTag = items.getSkills().accountTag(player);
        }
        return composePrefix(cosmeticGroup(player), levelTag, true);
    }

    /**
     * {@code dye + levelTag + §f}. Animated dyes follow the server tick.
     * Pass {@code animated=false} in tests so the frame stays at 0.
     */
    public static String composePrefix(String cosmeticGroup, String levelTag, boolean animated) {
        StringBuilder prefix = new StringBuilder();
        prefix.append(animated ? dyePrefix(cosmeticGroup) : dyePrefixStatic(cosmeticGroup));
        if (levelTag != null && !levelTag.isBlank()) {
            prefix.append(levelTag).append(" ");
        }
        prefix.append("§f");
        return prefix.toString();
    }

    /** Text fallback when pack badges are off (ranks.badges: false). */
    private static final String OWNER_TEXT = "§4[§6§lOwner§4] ";
    private static final String COOWNER_TEXT = "§x§f§f§3§f§b§f[§x§f§f§8§b§d§c§lCo-Owner§x§f§f§3§f§b§f] ";

    /**
     * Chat / compact TAB / nametag dye.
     * {@code citrus} → citrus letters; {@code monkey} → #B2FFFF; {@code beta} → rainbow.
     */
    public static String dyePrefix(String extraGroup) {
        if (extraGroup == null || extraGroup.isBlank()) {
            return "";
        }
        return switch (extraGroup.toLowerCase(Locale.ROOT)) {
            case "admin" -> OWNER_TEXT;
            case "coowner" -> COOWNER_TEXT;
            case "mvpplusplus" -> "§6[MVP§c++§6] ";
            case "monkey" -> CelestialDye.monkeyBadge();
            case "citrus" -> CitrusDye.badge();
            case "beta" -> RainbowDye.badge();
            default -> "";
        };
    }

    /** Offline / test variant — no tick. */
    public static String dyePrefixStatic(String extraGroup) {
        if (extraGroup == null || extraGroup.isBlank()) {
            return "";
        }
        return switch (extraGroup.toLowerCase(Locale.ROOT)) {
            case "admin" -> OWNER_TEXT;
            case "coowner" -> COOWNER_TEXT;
            case "mvpplusplus" -> "§6[MVP§c++§6] ";
            case "monkey" -> CelestialDye.monkeyPrefixStatic();
            case "citrus" -> CitrusDye.prefixStatic();
            case "beta" -> RainbowDye.prefixStatic();
            default -> "";
        };
    }

    /**
     * Live cosmetic ultra. The Dev Menu row in {@code player-ranks.yml} is the only source.
     */
    public String cosmeticGroup(Player player) {
        if (player == null) {
            return null;
        }
        Rank extra = extraFor(player.getUniqueId());
        return extra == null ? null : extra.group();
    }

    public String nametag(Player player) {
        if (player == null) {
            return "";
        }
        return tabPrefix(player) + player.getName();
    }

    public void syncProgression(Player player, int level) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (forced.contains(player.getUniqueId())) {
            applyTo(player);
            return;
        }
        String wanted = de.aetherion.items.skill.AetherionLevel.rankGroup(level);
        Rank current = rankByGroup(aetherionGroup(player.getUniqueId()));
        Rank next = rankByGroup(wanted);
        if (isPermanentExtra(next.group()) || isPermanentExtra(wanted)) {
            applyTo(player);
            return;
        }
        if (next.weight() >= current.weight() && !next.group().equals(current.group())) {
            setAetherionGroup(player.getUniqueId(), next.group(), false);
        } else {
            applyTo(player);
        }
    }

    public String rankOf(UUID playerId) {
        return aetherionGroup(playerId);
    }

    public String aetherionGroup(UUID playerId) {
        if (playerId == null) {
            return "adventurer";
        }
        String stored = assigned.get(playerId);
        if (stored != null && !stored.isBlank() && !isExtra(stored)) {
            return rankByGroup(stored).group();
        }
        Player online = Bukkit.getPlayer(playerId);
        de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
        if (online != null && items != null && items.getSkills() != null) {
            return de.aetherion.items.skill.AetherionLevel.rankGroup(items.getSkills().accountLevel(online));
        }
        return "adventurer";
    }

    public boolean setRank(UUID playerId, String group) {
        if (playerId == null) {
            return false;
        }
        Rank rank = rankByGroup(group);
        if (!isDisplayableExtra(playerId, rank.group()) && isExtra(rank.group())) {
            return false;
        }
        if (isExtra(rank.group())) {
            String previous = extras.get(playerId);
            if (previous != null && !previous.equalsIgnoreCase(rank.group())) {
                LuckPermsSilent.removeGroup(playerId, previous);
            }
            extras.put(playerId, rank.group());
            clearedExtras.remove(playerId);
            save();
            shareExtra(playerId, rank.group());
            applyLuckPerms(playerId, aetherionGroup(playerId), rank);
            Player online = Bukkit.getPlayer(playerId);
            if (online != null && online.isOnline()) {
                paint(online);
            }
            return true;
        }
        forced.add(playerId);
        return setAetherionGroup(playerId, rank.group(), true);
    }

    public void syncToLevel(UUID playerId) {
        if (playerId == null) {
            return;
        }
        forced.remove(playerId);
        Player online = Bukkit.getPlayer(playerId);
        de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
        int level = online != null && items != null && items.getSkills() != null
                ? items.getSkills().accountLevel(online)
                : 1;
        setAetherionGroup(playerId, de.aetherion.items.skill.AetherionLevel.rankGroup(level), false);
    }

    private boolean setAetherionGroup(UUID playerId, String group, boolean persistForce) {
        Rank rank = rankByGroup(group);
        assigned.put(playerId, rank.group());
        if (!persistForce) {
            forced.remove(playerId);
        }
        save();
        applyLuckPerms(playerId, rank.group(), extraFor(playerId));
        Player online = Bukkit.getPlayer(playerId);
        if (online != null && online.isOnline()) {
            paint(online);
        }
        return true;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (coOwner == null && COOWNER_NAME.equalsIgnoreCase(player.getName())) {
            bind(player.getUniqueId());
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            // A rank given on another server while this one was running (a special rank from the Dev Menu, a new XP
            // rank) is only in the shared file, not in this JVM's memory. Without this the tutorial isle showed
            // the old rank and left that badge for the hub too (playtest 2026-12-03). Arrivals with a transfer get
            // the same overlay from the import; a join without one (first join, a guest visit) got none.
            try {
                overlayPlayerFromDisk(player.getUniqueId());
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Rank overlay at join failed for " + player.getName() + ": " + ex.getMessage());
            }
            applyTo(player);
        }, 40L);
    }

    /** {@code ranks.coowner.uuid} wins; otherwise the stored binding; otherwise this server's user cache. */
    private void bindCoOwner() {
        String configured = plugin.getConfig().getString("ranks.coowner.uuid", "");
        if (configured != null && !configured.isBlank()) {
            try {
                UUID id = UUID.fromString(configured.trim());
                if (!id.equals(coOwner)) {
                    bind(id);
                }
                return;
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("ranks.coowner.uuid is not a UUID: " + configured);
            }
        }
        if (coOwner == null) {
            org.bukkit.OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(COOWNER_NAME);
            if (cached != null) {
                bind(cached.getUniqueId());
            }
        }
    }

    /** Ties the Co-Owner rank to this profile and gives it to him (once; the Dev Menu can change it later). */
    private void bind(UUID playerId) {
        coOwner = playerId;
        plugin.getLogger().info("Co-Owner bound to " + COOWNER_NAME + " (" + playerId + ").");
        if (!"coowner".equalsIgnoreCase(extras.get(playerId))) {
            setRank(playerId, "coowner");
        } else {
            save();
        }
    }

    public void applyTo(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        applyLuckPerms(player.getUniqueId(), aetherionGroup(player.getUniqueId()), extraFor(player.getUniqueId()));
        paint(player);
    }

    public Rank extraRank(Player player) {
        return player == null ? null : extraFor(player.getUniqueId());
    }

    /**
     * Cosmetic extra for display.
     * Only the Dev Menu → Ranks row stored in {@code player-ranks.yml}.
     * LuckPerms groups, permission nodes, join, OP, and {@code ranks.mvpplusplus.players}
     * do not paint a badge. Admin is that stored row for {@link #ROBB} only.
     */
    public Rank extraFor(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        String group = storedDisplayGroup(playerId, extras.get(playerId));
        return group == null ? null : rankByGroup(group);
    }

    /**
     * Group name to paint, or null when nothing was stored from Dev Menu.
     * OP and permission checks are intentionally not inputs.
     */
    static String storedDisplayGroup(UUID playerId, String stored) {
        if (playerId == null || stored == null || stored.isBlank()) {
            return null;
        }
        String key = stored.toLowerCase(Locale.ROOT);
        if ("owner".equals(key)) {
            key = "admin";
        }
        if (!EXTRA.contains(key)) {
            return null;
        }
        if ("admin".equals(key) && !isRobb(playerId)) {
            return null;
        }
        if ("coowner".equals(key) && !isCoOwner(playerId)) {
            return null;
        }
        return key;
    }

    /** Robb / A3therion. The Admin cosmetic is exclusive to this profile. */
    public static boolean isRobb(UUID playerId) {
        return playerId != null && ROBB.equals(playerId);
    }

    /** Shuminite, once bound. The Co-Owner cosmetic is exclusive to this profile. */
    public static boolean isCoOwner(UUID playerId) {
        return playerId != null && playerId.equals(coOwner);
    }

    private static boolean isDisplayableExtra(UUID playerId, String stored) {
        if (stored == null || !isPermanentExtra(stored)) {
            return false;
        }
        if ("coowner".equalsIgnoreCase(stored)) {
            return isCoOwner(playerId);
        }
        return !"admin".equalsIgnoreCase(stored) || isRobb(playerId);
    }

    /** Remove a staff/content extra without touching XP progression. */
    public boolean clearExtra(UUID playerId, String group) {
        if (playerId == null || group == null || group.isBlank()) {
            return false;
        }
        String key = group.toLowerCase(Locale.ROOT);
        String stored = extras.get(playerId);
        if (stored == null || !stored.equalsIgnoreCase(key)) {
            return false;
        }
        extras.remove(playerId);
        clearedExtras.add(playerId);
        save();
        shareExtra(playerId, "");
        LuckPermsSilent.removeGroup(playerId, key);
        applyLuckPerms(playerId, aetherionGroup(playerId), extraFor(playerId));
        Player online = Bukkit.getPlayer(playerId);
        if (online != null && online.isOnline()) {
            paint(online);
        }
        return true;
    }

    private void paint(Player player) {
        net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer hex =
                net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.builder()
                        .character('&')
                        .hexColors()
                        .build();
        String raw = nametag(player).replace('§', '&');
        net.kyori.adventure.text.Component name = hex.deserialize(raw);
        player.displayName(name);
        player.playerListName(name);
        player.customName(name);
    }

    private void paintOnlineDyed() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Rank extra = extraFor(player.getUniqueId());
            if (extra == null) {
                continue;
            }
            // Dyes animate. Admin and the other extras stay on the display name so the
            // right-hand scoreboard (which reads display name) keeps the special rank.
            paint(player);
        }
    }

    private void syncGroups() {
        Set<String> managed = managedGroups();
        LuckPermsSilent.syncGroups(RANKS, mvpGroup());
        // Config MVP++ UUIDs are not a cosmetic grant. Only a stored Dev Menu extra is mirrored.
        for (UUID playerId : mvpPlayers()) {
            String extraName = luckPermsExtraName(extraFor(playerId));
            if (extraName != null) {
                LuckPermsSilent.applyUser(playerId, aetherionGroup(playerId), extraName, managed);
            }
        }
        if (!isMvpPlusPlus(DAVID)) {
            LuckPermsSilent.applyUser(DAVID, aetherionGroup(DAVID), luckPermsExtraName(extraFor(DAVID)), managed);
        }
    }

    private void applyLuckPerms(UUID playerId, String aetherionGroup, Rank extra) {
        if (playerId == null || aetherionGroup == null) {
            return;
        }
        LuckPermsSilent.applyUser(
                playerId,
                rankByGroup(aetherionGroup).group(),
                luckPermsExtraName(extra),
                managedGroups()
        );
    }

    /**
     * LuckPerms may mirror Monkey, Citrus, Beta, and MVP++.
     * Owner (admin) and Co-Owner are display-only and are never written as a parent group.
     */
    private static String luckPermsExtraName(Rank extra) {
        if (extra == null || "admin".equalsIgnoreCase(extra.group()) || "coowner".equalsIgnoreCase(extra.group())) {
            return null;
        }
        return extra.group();
    }

    private Set<String> managedGroups() {
        // XP ranks only. Citrus / Monkey / Beta / MVP++ / Admin are never wiped here.
        return xpManagedGroups();
    }

    public void reloadFromDisk() {
        load();
    }

    public void overlayPlayerFromDisk(UUID playerId) {
        if (playerId == null) {
            return;
        }
        overlayOwnFile(playerId);
        overlayShared(playerId);
    }

    /**
     * The network's word on the player's special rank wins over this backend's own file. Nothing recorded yet:
     * a rank this backend knows is put on record, so the others learn it.
     */
    private void overlayShared(UUID playerId) {
        String shared = sharedExtra(playerId);
        String mine = extras.get(playerId);
        if (shared == null) {
            if (mine != null && isDisplayableExtra(playerId, mine)) {
                shareExtra(playerId, mine);
            }
            return;
        }
        if (shared.isEmpty()) {
            if (mine != null) {
                extras.remove(playerId);
                clearedExtras.add(playerId);
                LuckPermsSilent.removeGroup(playerId, mine);
            }
            return;
        }
        if (!isPermanentExtra(shared)) {
            return;
        }
        String group = rankByGroup(shared).group();
        if (!isDisplayableExtra(playerId, group) || group.equalsIgnoreCase(mine)) {
            return;
        }
        if (mine != null) {
            LuckPermsSilent.removeGroup(playerId, mine);
        }
        extras.put(playerId, group);
        clearedExtras.remove(playerId);
    }

    /** Puts every special rank this backend knows on record, where the network has none for that player yet. */
    private void seedShared() {
        if (sharedDir == null || extras.isEmpty()) {
            return;
        }
        java.util.Map<UUID, String> known = new java.util.HashMap<>(extras);
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> known.forEach((id, group) -> {
            if (sharedExtra(id) == null && isDisplayableExtra(id, group)) {
                shareExtra(id, group);
            }
        }));
    }

    /**
     * After a wipe: the hub shows the chat badge from {@code badges/<uuid>.txt} and runs without this plugin, so a
     * wiped player must keep the special rank pill there. Writes a fresh badge (special rank pill, level 1), or
     * removes the file when the player has no special rank. Called by the wipe after it swept the other shared files.
     */
    public void resetSharedBadge(UUID playerId) {
        if (sharedDir == null || playerId == null) {
            return;
        }
        File dir = new File(sharedDir.getParentFile(), "badges");
        File target = new File(dir, playerId + ".txt");
        try {
            Rank extra = extraFor(playerId);
            if (extra == null || !isDisplayableExtra(playerId, extra.group())) {
                Files.deleteIfExists(target.toPath());
                return;
            }
            String prefix = RankGlyphs.enabled()
                    ? RankGlyphs.cosmetic(extra.group()) + RankGlyphs.level(1) + " §f"
                    : composePrefix(extra.group(), "", false);
            if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
                return;
            }
            File temp = new File(dir, playerId + ".tmp");
            Files.writeString(temp.toPath(), prefix, StandardCharsets.UTF_8);
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().warning("Could not reset the badge of " + playerId + ": " + ex.getMessage());
        }
    }

    private File sharedRanksDir() {
        try {
            File transfer = de.aetherion.core.network.ServerNames.snapshotDir(
                    Bukkit.getPluginManager().getPlugin("AetherionCore"));
            File shared = transfer == null ? null : transfer.getParentFile();
            if (shared != null && shared.isDirectory()) {
                return new File(shared, "ranks");
            }
        } catch (Throwable ignored) {
            // no Core or no shared folder: ranks stay per backend, as before
        }
        plugin.getLogger().info("Special ranks stay per server: no shared folder.");
        return null;
    }

    /** The group on record, empty when the rank was taken away, null when nothing is recorded (or readable). */
    private String sharedExtra(UUID playerId) {
        if (sharedDir == null) {
            return null;
        }
        File record = new File(sharedDir, playerId + ".txt");
        if (!record.isFile()) {
            return null;
        }
        try {
            return Files.readString(record.toPath(), StandardCharsets.UTF_8).trim().toLowerCase(Locale.ROOT);
        } catch (IOException | RuntimeException ex) {
            return null;
        }
    }

    private void shareExtra(UUID playerId, String group) {
        if (sharedDir == null) {
            return;
        }
        try {
            if (!sharedDir.isDirectory() && !sharedDir.mkdirs() && !sharedDir.isDirectory()) {
                return;
            }
            File target = new File(sharedDir, playerId + ".txt");
            File temp = new File(sharedDir, playerId + "." + Long.toHexString(System.nanoTime()) + ".tmp");
            Files.writeString(temp.toPath(), group == null ? "" : group.toLowerCase(Locale.ROOT), StandardCharsets.UTF_8);
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().warning("Could not share the special rank of " + playerId + ": " + ex.getMessage());
        }
    }

    private void overlayOwnFile(UUID playerId) {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        readBinding(config);
        String key = playerId.toString();
        ConfigurationSection section = config.getConfigurationSection("players");
        if (section != null && section.contains(key)) {
            try {
                String group = rankByGroup(section.getString(key, "adventurer")).group();
                if (isPermanentExtra(group) && !isDisplayableExtra(playerId, group)) {
                    extras.remove(playerId);
                    clearedExtras.add(playerId);
                } else if (isPermanentExtra(group)) {
                    extras.put(playerId, group);
                    clearedExtras.remove(playerId);
                } else {
                    assigned.put(playerId, group);
                }
            } catch (RuntimeException ignored) {
            }
        }
        ConfigurationSection extraSection = config.getConfigurationSection("extras");
        if (extraSection != null && extraSection.contains(key)) {
            try {
                String group = rankByGroup(extraSection.getString(key, "")).group();
                if (isDisplayableExtra(playerId, group)) {
                    extras.put(playerId, group);
                    clearedExtras.remove(playerId);
                } else if ("admin".equals(group)) {
                    extras.remove(playerId);
                    clearedExtras.add(playerId);
                }
            } catch (RuntimeException ignored) {
            }
        }
        if (config.getStringList("forced").contains(key)) {
            forced.add(playerId);
        } else {
            forced.remove(playerId);
        }
    }

    private void load() {
        AtomicYaml.recoverTemp(file, plugin.getLogger());
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        readBinding(config);
        boolean droppedForeignAdmin = false;
        ConfigurationSection section = config.getConfigurationSection("players");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                try {
                    String group = rankByGroup(section.getString(key, "adventurer")).group();
                    UUID id = UUID.fromString(key);
                    if ("admin".equals(group) && !isRobb(id)) {
                        droppedForeignAdmin = true;
                        clearedExtras.add(id);
                        continue;
                    }
                    if ("coowner".equals(group) && !isCoOwner(id)) {
                        continue;
                    }
                    if (isPermanentExtra(group)) {
                        extras.put(id, group);
                    } else {
                        assigned.put(id, group);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        ConfigurationSection extraSection = config.getConfigurationSection("extras");
        if (extraSection != null) {
            for (String key : extraSection.getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    String group = rankByGroup(extraSection.getString(key, "")).group();
                    if (isDisplayableExtra(id, group)) {
                        extras.put(id, group);
                    } else if ("admin".equals(group)) {
                        droppedForeignAdmin = true;
                        clearedExtras.add(id);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        for (String raw : config.getStringList("forced")) {
            try {
                forced.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (droppedForeignAdmin) {
            save();
        }
    }

    public void flush() {
        save();
    }

    private static void readBinding(YamlConfiguration config) {
        String bound = config.getString("bound.coowner", "");
        if (coOwner == null && bound != null && !bound.isBlank()) {
            try {
                coOwner = UUID.fromString(bound.trim());
            } catch (IllegalArgumentException ignored) {
                // hand-edited junk; the user cache or his next join binds again
            }
        }
    }

    /**
     * Merge onto disk so a shared network {@code player-ranks.yml} keeps extras
     * and XP ranks written by peer JVMs. Never full-rewrite from this JVM alone.
     */
    private void save() {
        synchronized (saveLock) {
            AtomicYaml.recoverTemp(file, plugin.getLogger());
            YamlConfiguration config = file.isFile()
                    ? YamlConfiguration.loadConfiguration(file)
                    : new YamlConfiguration();
            assigned.forEach((id, group) -> config.set("players." + id, group));
            extras.forEach((id, group) -> config.set("extras." + id, group));
            for (UUID id : clearedExtras) {
                if (!extras.containsKey(id)) {
                    config.set("extras." + id, null);
                    // Foreign admin may have been stored under players. — strip that too.
                    String underPlayers = config.getString("players." + id);
                    if (underPlayers != null && "admin".equalsIgnoreCase(underPlayers) && !isRobb(id)) {
                        config.set("players." + id, null);
                    }
                }
            }
            clearedExtras.clear();
            if (coOwner != null) {
                config.set("bound.coowner", coOwner.toString());
            }
            // Preserve peer-JVM forced UUIDs we do not know; rewrite ours from memory.
            LinkedHashSet<String> forcedIds = new LinkedHashSet<>(config.getStringList("forced"));
            assigned.keySet().forEach(id -> forcedIds.remove(id.toString()));
            extras.keySet().forEach(id -> forcedIds.remove(id.toString()));
            forced.forEach(id -> forcedIds.add(id.toString()));
            if (forcedIds.isEmpty()) {
                config.set("forced", null);
            } else {
                config.set("forced", new ArrayList<>(forcedIds));
            }
            try {
                AtomicYaml.save(config, file, plugin.getLogger());
            } catch (IOException exception) {
                plugin.getLogger().warning("Could not save player-ranks.yml: " + exception.getMessage());
            }
        }
    }

    private List<UUID> mvpPlayers() {
        List<UUID> players = new ArrayList<>();
        List<String> raw = plugin.getConfig().getStringList("ranks.mvpplusplus.players");
        if (raw.isEmpty()) {
            raw = List.of("c46afc0c-488b-430f-83a7-98f8a5df3ac5");
        }
        for (String value : raw) {
            try {
                players.add(UUID.fromString(value.trim()));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return players;
    }
}
