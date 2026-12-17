package de.aetherion.core.social;

import de.aetherion.core.network.ServerNames;
import de.aetherion.core.persist.AtomicYaml;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Friends, the same on every server (2026-12-06, Robb: "via journal auf friends clicken scheppert mich auf die insel
 * auswahl insel"): until now the list lived only on the Isles, so the journal's Friends button sent people across.
 *
 * <p>One small file per player in the network's shared folder ({@code <shared>/friends/<uuid>.yml}: their friends,
 * the requests waiting for them, their last name), read fresh on every look, so whichever server writes it, every
 * other one sees it at once. Without a shared folder it falls back to Core's own folder (one server's list).
 *
 * <p>Friends survive every wipe (Robb 2026-12-17: "Freunde bleiben von nem wipe unangetastet"): neither the DEV wipe
 * of one player ({@code PlayerWipes}) nor the beta wipe touches this folder. Keep it out of both.
 */
public final class FriendBook {

    public static final long REQUEST_MS = 1000L * 60 * 10;
    public static final int MAX_FRIENDS = 50;

    private static volatile File dir;

    private FriendBook() {
    }

    /** Called by Core on enable (after {@code NetworkLang.init}). */
    public static void init(JavaPlugin core) {
        File transfer = ServerNames.snapshotDir(core);
        File shared = transfer == null ? null : transfer.getParentFile();
        File folder = shared != null && shared.isDirectory() ? new File(shared, "friends") : new File(core.getDataFolder(), "friends");
        if (!folder.isDirectory() && !folder.mkdirs()) {
            core.getLogger().warning("Friends: could not create " + folder);
            return;
        }
        dir = folder;
        core.getLogger().info("Friends: " + (shared != null && shared.isDirectory() ? "one list for the whole network" : "this server's own list") + ".");
    }

    public static boolean available() {
        return dir != null;
    }

    /** A player's page, as it is on disk right now. */
    public static final class Page {
        public final UUID id;
        public String name = "";
        public final Set<UUID> friends = new LinkedHashSet<>();
        /** who asked, until when (epoch ms) */
        public final Map<UUID, Long> incoming = new LinkedHashMap<>();
        /** the names this player's friends and askers had when last seen */
        public final Map<UUID, String> names = new LinkedHashMap<>();

        Page(UUID id) {
            this.id = id;
        }

        public String nameOf(UUID other) {
            String known = names.get(other);
            return known == null || known.isEmpty() ? other.toString().substring(0, 8) : known;
        }
    }

    public static synchronized Page read(UUID id) {
        Page page = new Page(id);
        if (dir == null || id == null) {
            return page;
        }
        File file = new File(dir, id + ".yml");
        if (!file.isFile()) {
            return page;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        page.name = yaml.getString("name", "");
        for (String raw : yaml.getStringList("friends")) {
            UUID other = uuid(raw);
            if (other != null) {
                page.friends.add(other);
            }
        }
        long now = System.currentTimeMillis();
        ConfigurationSection asks = yaml.getConfigurationSection("incoming");
        if (asks != null) {
            for (String key : asks.getKeys(false)) {
                UUID other = uuid(key);
                long until = asks.getLong(key);
                if (other != null && until > now) {
                    page.incoming.put(other, until);
                }
            }
        }
        ConfigurationSection names = yaml.getConfigurationSection("names");
        if (names != null) {
            for (String key : names.getKeys(false)) {
                UUID other = uuid(key);
                if (other != null) {
                    page.names.put(other, names.getString(key, ""));
                }
            }
        }
        return page;
    }

    private static synchronized void write(Page page) {
        if (dir == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("name", page.name);
        yaml.set("friends", page.friends.stream().map(UUID::toString).toList());
        page.incoming.forEach((other, until) -> yaml.set("incoming." + other, until));
        page.names.forEach((other, name) -> yaml.set("names." + other, name));
        try {
            AtomicYaml.save(yaml, new File(dir, page.id + ".yml"));
        } catch (IOException ignored) {
            // the next change writes it again
        }
    }

    public static boolean areFriends(UUID a, UUID b) {
        return a != null && b != null && read(a).friends.contains(b);
    }

    /** Keeps the player's own name on their page (on join), so the others can show it on any server. */
    public static synchronized void seen(UUID id, String name) {
        if (dir == null || id == null || name == null || !new File(dir, id + ".yml").isFile()) {
            return;
        }
        Page page = read(id);
        if (!name.equals(page.name)) {
            page.name = name;
            write(page);
        }
    }

    /** {@code from} asks {@code to}; false when they are already friends or one list is full. */
    public static synchronized boolean ask(UUID from, String fromName, UUID to, String toName) {
        Page mine = read(from);
        Page theirs = read(to);
        if (mine.friends.contains(to) || mine.friends.size() >= MAX_FRIENDS) {
            return false;
        }
        theirs.incoming.put(from, System.currentTimeMillis() + REQUEST_MS);
        theirs.names.put(from, fromName);
        if (theirs.name.isEmpty()) {
            theirs.name = toName == null ? "" : toName;
        }
        write(theirs);
        if (mine.name.isEmpty() || !mine.name.equals(fromName)) {
            mine.name = fromName;
            mine.names.put(to, toName == null ? "" : toName);
            write(mine);
        }
        return true;
    }

    /** {@code player} takes the request of {@code other}: friends both ways. False when there was none. */
    public static synchronized boolean accept(UUID player, String playerName, UUID other) {
        Page mine = read(player);
        if (mine.incoming.remove(other) == null) {
            return false;
        }
        Page theirs = read(other);
        mine.friends.add(other);
        mine.name = playerName;
        if (!theirs.name.isEmpty()) {
            mine.names.put(other, theirs.name);
        }
        theirs.friends.add(player);
        theirs.incoming.remove(player);
        theirs.names.put(player, playerName);
        write(mine);
        write(theirs);
        return true;
    }

    public static synchronized boolean deny(UUID player, UUID other) {
        Page mine = read(player);
        if (mine.incoming.remove(other) == null) {
            return false;
        }
        write(mine);
        return true;
    }

    public static synchronized boolean remove(UUID player, UUID other) {
        Page mine = read(player);
        if (!mine.friends.remove(other)) {
            return false;
        }
        Page theirs = read(other);
        theirs.friends.remove(player);
        write(mine);
        write(theirs);
        return true;
    }

    /** One of this player's friends or askers by name (case ignored), or null. */
    public static UUID byName(UUID player, String name) {
        if (name == null) {
            return null;
        }
        Page page = read(player);
        String wanted = name.toLowerCase(Locale.ROOT);
        for (Map.Entry<UUID, String> e : page.names.entrySet()) {
            if (e.getValue() != null && e.getValue().toLowerCase(Locale.ROOT).equals(wanted)
                    && (page.friends.contains(e.getKey()) || page.incoming.containsKey(e.getKey()))) {
                return e.getKey();
            }
        }
        return null;
    }

    private static UUID uuid(String raw) {
        try {
            return raw == null ? null : UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
