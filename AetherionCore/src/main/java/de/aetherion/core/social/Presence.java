package de.aetherion.core.social;

import de.aetherion.core.network.ServerNames;
import de.aetherion.core.persist.AtomicYaml;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Who is where in the network (2026-12-17, Robb: "Freund joint, dass man sieht, yo, Friend joint, vielleicht auch,
 * wo die gerade sind, auf welchem Server"). Every backend keeps one small file per player in the network's shared
 * folder ({@code <shared>/presence/<uuid>.yml}): the server and the area they are in, whether they are online, since
 * when they are in the network ({@code since}) and when they left it.
 *
 * <p>A change of server is no coming and going: the new server finds the file still online (or left only moments
 * ago) and keeps {@code since}; only a real arrival starts a new one. Every backend reads the folder every few
 * seconds and tells its own players when one of their friends arrived in or left the network ({@link #onArrive},
 * {@link #onLeave}). A file that has not been touched for a while counts as offline (a server that went down).
 *
 * <p>The party (AetherionItems) reads it too: a member who is offline for good leaves the party, a server change
 * never does.
 */
public final class Presence implements Listener {

    /** How often a backend writes its players' files again (their area, and that they are still here), ticks. */
    private static final long BEAT_TICKS = 20L * 15;
    /** How often a backend reads the folder for changes, ticks. */
    private static final long LOOK_TICKS = 40L;
    /** A file older than this is offline, whatever it says (the server that wrote it went down). */
    static final long STALE_MS = 60_000L;
    /** Gone for less than this and back: a change of server, no leaving. */
    static final long SWITCH_MS = 12_000L;

    /** What a file says. */
    public record Seen(UUID id, String name, String server, String area, boolean online, long at, long since,
                       long left) {

        /** Online now: says so and was written within {@link #STALE_MS}. */
        public boolean here(long now) {
            return online && now - at <= STALE_MS;
        }

        /** Gone from the network: offline for longer than a change of server takes, or stale. */
        public boolean gone(long now) {
            return online ? now - at > STALE_MS : now - left >= SWITCH_MS;
        }
    }

    private static volatile File dir;
    private static volatile Supplier<String> serverName = () -> "";
    private static volatile Function<Player, String> areaNamer = player -> "";
    private static final List<BiConsumer<Seen, Boolean>> WATCHERS = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** What this backend last saw of each file: the stamp, and the network session it told about. */
    private static final Map<UUID, Seen> KNOWN = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> MODIFIED = new ConcurrentHashMap<>();
    private static volatile boolean seeded;

    private final JavaPlugin core;

    private Presence(JavaPlugin core) {
        this.core = core;
    }

    /** Core on enable: the folder, the writing and the watching. {@code server} names this backend. */
    public static void init(JavaPlugin core, Supplier<String> server) {
        File transfer = ServerNames.snapshotDir(core);
        File shared = transfer == null ? null : transfer.getParentFile();
        File folder = shared != null && shared.isDirectory() ? new File(shared, "presence")
                : new File(core.getDataFolder(), "presence");
        if (!folder.isDirectory() && !folder.mkdirs()) {
            core.getLogger().warning("Presence: could not create " + folder);
            return;
        }
        dir = folder;
        serverName = server == null ? () -> "" : server;
        Presence presence = new Presence(core);
        Bukkit.getPluginManager().registerEvents(presence, core);
        Bukkit.getScheduler().runTaskTimer(core, () -> presence.beat(), BEAT_TICKS, BEAT_TICKS);
        Bukkit.getScheduler().runTaskTimerAsynchronously(core, () -> presence.look(), 20L, LOOK_TICKS);
        core.getLogger().info("Presence: " + (shared != null && shared.isDirectory()
                ? "who is where, for the whole network" : "this server only") + ".");
    }

    /** Items names the area a player stands in (the place plate's name); without it the server's name is used. */
    public static void areaNamer(Function<Player, String> namer) {
        if (namer != null) {
            areaNamer = namer;
        }
    }

    /** Called (main thread) with a player who arrived in the network (true) or left it (false). */
    public static void watch(BiConsumer<Seen, Boolean> watcher) {
        if (watcher != null) {
            WATCHERS.add(watcher);
        }
    }

    public static boolean available() {
        return dir != null;
    }

    // ------------------------------------------------------------------ reading

    public static Seen read(UUID id) {
        File folder = dir;
        if (folder == null || id == null) {
            return null;
        }
        File file = new File(folder, id + ".yml");
        if (!file.isFile()) {
            return null;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        return new Seen(id, yaml.getString("name", ""), yaml.getString("server", ""), yaml.getString("area", ""),
                yaml.getBoolean("online"), yaml.getLong("at"), yaml.getLong("since"), yaml.getLong("left"));
    }

    /**
     * The last sighting this backend read from the folder (every two seconds), without touching the disk: for what
     * draws often (the party plate). Null when unknown.
     */
    public static Seen known(UUID id) {
        return id == null ? null : KNOWN.get(id);
    }

    /** Online anywhere in the network right now (this server first, then the file). */
    public static boolean online(UUID id) {
        if (id == null) {
            return false;
        }
        Player here = Bukkit.getPlayer(id);
        if (here != null && here.isOnline()) {
            return true;
        }
        Seen seen = read(id);
        return seen != null && seen.here(System.currentTimeMillis());
    }

    /** Somebody online anywhere in the network by name (case ignored; a unique start of a name will do), or null. */
    public static Seen byName(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        long now = System.currentTimeMillis();
        String wanted = name.trim().toLowerCase(java.util.Locale.ROOT);
        Seen start = null;
        int starts = 0;
        for (Seen seen : KNOWN.values()) {
            if (!seen.here(now) || seen.name() == null) {
                continue;
            }
            String lower = seen.name().toLowerCase(java.util.Locale.ROOT);
            if (lower.equals(wanted)) {
                return seen;
            }
            if (lower.startsWith(wanted)) {
                start = seen;
                starts++;
            }
        }
        return starts == 1 ? start : null;
    }

    /**
     * Anybody this network has seen by their exact name (case ignored), online or not: a friend request reaches
     * somebody who never stood on this server (2026-12-18, Robb in the Exile asks Ben in the Undercroft). Null when
     * unknown.
     */
    public static Seen knownByName(String name) {
        Seen online = byName(name);
        if (online != null && online.name().equalsIgnoreCase(name.trim())) {
            return online;
        }
        if (name == null || name.isBlank()) {
            return null;
        }
        String wanted = name.trim();
        Seen best = null;
        for (Seen seen : KNOWN.values()) {
            if (seen.name() != null && seen.name().equalsIgnoreCase(wanted) && (best == null || seen.at() > best.at())) {
                best = seen;
            }
        }
        return best;
    }

    /** Everybody online anywhere in the network right now (this server's players too), by name, sorted. */
    public static List<String> onlineNames() {
        long now = System.currentTimeMillis();
        java.util.TreeSet<String> names = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Player player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
        }
        for (Seen seen : KNOWN.values()) {
            if (seen.here(now) && seen.name() != null && !seen.name().isBlank()) {
                names.add(seen.name());
            }
        }
        return new ArrayList<>(names);
    }

    /** "the Deep · Floor 2" for a player who is online, "" when not. */
    public static String where(UUID id) {
        Seen seen = read(id);
        if (seen == null || !seen.here(System.currentTimeMillis())) {
            return "";
        }
        return place(seen);
    }

    /** The place of a sighting as a player reads it: the area, else the server's own name. */
    public static String place(Seen seen) {
        String area = seen.area() == null ? "" : seen.area().trim();
        String server = ServerNames.display(seen.server());
        if (area.isEmpty() || area.equalsIgnoreCase(server)) {
            return capital(server);
        }
        return area;
    }

    private static String capital(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String bare = text.startsWith("the ") ? text.substring(4) : text;
        return Character.toUpperCase(bare.charAt(0)) + bare.substring(1);
    }

    // ------------------------------------------------------------------ writing

    private static synchronized void write(Seen seen) {
        File folder = dir;
        if (folder == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("name", seen.name());
        yaml.set("server", seen.server());
        yaml.set("area", seen.area());
        yaml.set("online", seen.online());
        yaml.set("at", seen.at());
        yaml.set("since", seen.since());
        yaml.set("left", seen.left());
        try {
            AtomicYaml.save(yaml, new File(folder, seen.id() + ".yml"));
        } catch (IOException ignored) {
            // the next beat writes it again
        }
    }

    private static String area(Player player) {
        try {
            String name = areaNamer.apply(player);
            return name == null ? "" : net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                            .deserialize(name)).trim();
        } catch (RuntimeException | LinkageError e) {
            return "";
        }
    }

    /** True when a join with this last sighting is an arrival in the network, not a change of server. */
    static boolean arrival(Seen before, long now) {
        return before == null || before.since() <= 0L || before.gone(now);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        Seen before = read(player.getUniqueId());
        long since = arrival(before, now) ? now : before.since();
        Seen seen = new Seen(player.getUniqueId(), player.getName(), serverName.get(), "", true, now, since, 0L);
        write(seen);
        // the area is known once the player stands in the world
        Bukkit.getScheduler().runTaskLater(core, () -> beat(player), 40L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Seen before = read(player.getUniqueId());
        String here = serverName.get();
        // the next server may already have written it (a change of server): then it is theirs
        if (before != null && before.online() && !here.isEmpty() && !before.server().isEmpty()
                && !here.equalsIgnoreCase(before.server())) {
            return;
        }
        long now = System.currentTimeMillis();
        write(new Seen(player.getUniqueId(), player.getName(), here, before == null ? "" : before.area(), false,
                now, before == null ? now : before.since(), now));
    }

    private void beat() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            beat(player);
        }
    }

    private void beat(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Seen before = read(player.getUniqueId());
        long now = System.currentTimeMillis();
        String here = serverName.get();
        long since = before == null || before.since() <= 0L ? now : before.since();
        write(new Seen(player.getUniqueId(), player.getName(), here, area(player), true, now, since, 0L));
    }

    // ------------------------------------------------------------------ watching

    /** Async: reads what changed and tells the watchers on the main thread. */
    private void look() {
        File folder = dir;
        if (folder == null) {
            return;
        }
        File[] files = folder.listFiles((d, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            UUID id;
            try {
                id = UUID.fromString(file.getName().substring(0, file.getName().length() - 4));
            } catch (IllegalArgumentException e) {
                continue;
            }
            long stamp = file.lastModified();
            Long known = MODIFIED.get(id);
            if (known != null && known == stamp) {
                continue;
            }
            Seen seen = read(id);
            if (seen != null) {
                MODIFIED.put(id, stamp);
                KNOWN.put(id, seen);
            }
        }
        List<Object[]> news = changes(System.currentTimeMillis(), !seeded);
        seeded = true;
        if (news.isEmpty() || !core.isEnabled()) {
            return;
        }
        Bukkit.getScheduler().runTask(core, () -> {
            for (Object[] each : news) {
                for (BiConsumer<Seen, Boolean> watcher : WATCHERS) {
                    try {
                        watcher.accept((Seen) each[0], (Boolean) each[1]);
                    } catch (RuntimeException | LinkageError e) {
                        core.getLogger().warning("Presence watcher failed: " + e);
                    }
                }
            }
        });
    }

    /** The network session ({@code since}) each player's arrival and leaving was last told for. */
    private static final Map<UUID, Long> TOLD_ARRIVE = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> TOLD_LEAVE = new ConcurrentHashMap<>();

    /**
     * Arrivals (true) and leavings (false) since the last look, from what is known. {@code seed}: the first look after
     * a start only learns, it tells nothing.
     */
    static List<Object[]> changes(long now, boolean seed) {
        List<Object[]> news = new ArrayList<>();
        for (Seen seen : KNOWN.values()) {
            UUID id = seen.id();
            Long arrived = TOLD_ARRIVE.get(id);
            if (seen.here(now)) {
                if (arrived == null || arrived != seen.since()) {
                    TOLD_ARRIVE.put(id, seen.since());
                    TOLD_LEAVE.remove(id);
                    if (!seed) {
                        news.add(new Object[] {seen, Boolean.TRUE});
                    }
                }
            } else if (seen.gone(now)) {
                Long left = TOLD_LEAVE.get(id);
                if (left == null || left != seen.since()) {
                    TOLD_LEAVE.put(id, seen.since());
                    if (!seed && arrived != null && arrived == seen.since()) {
                        news.add(new Object[] {seen, Boolean.FALSE});
                    }
                }
            }
        }
        return news;
    }

    /** Tests: forget everything this backend knew. */
    static void reset() {
        KNOWN.clear();
        MODIFIED.clear();
        TOLD_ARRIVE.clear();
        TOLD_LEAVE.clear();
        seeded = false;
    }

    /** Tests: as if the folder had shown this. */
    static void know(Seen seen) {
        KNOWN.put(seen.id(), seen);
    }
}
