package de.aetherion.core.social;

import de.aetherion.core.network.ServerNames;
import de.aetherion.core.persist.AtomicYaml;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Parties, the same on every server (2026-12-17, Robb and Nicki's run: "Wenn man in eine Party geht, dann sollte die
 * auch netzwerkweit gelten. Ich habe nämlich Niki in eine Party eingeladen, als wir im Capital waren, sind ins
 * Dungeon Hub und dann war die Party einfach nicht mehr"). Until then a party lived in one server's memory and a
 * change of server was a leave there.
 *
 * <p>One small file per party in the network's shared folder ({@code <shared>/parties/<id>.yml}: the leader, the
 * members in order, their names) and one per waiting invite ({@code <shared>/parties/invites/<uuid>.yml}), read fresh
 * (a second's cache), so whichever server writes, every other one sees it. A change of server changes nothing; a
 * member who is out of the network for {@link #OFFLINE_MS} leaves ({@link #sweep}), the leader hands over to the next.
 * Pure files and rules here; AetherionItems keeps the commands and the messages.
 */
public final class PartyBook {

    public static final int MAX_SIZE = 4;
    public static final long INVITE_MS = 60_000L;
    /** A member out of the network this long leaves the party. */
    public static final long OFFLINE_MS = 5 * 60_000L;
    private static final long CACHE_MS = 1000L;

    /** A party as it is on disk. */
    public static final class Party {
        public final String id;
        public UUID leader;
        public final Set<UUID> members = new LinkedHashSet<>();
        public final Map<UUID, String> names = new LinkedHashMap<>();

        Party(String id, UUID leader) {
            this.id = id;
            this.leader = leader;
        }

        public String nameOf(UUID member) {
            String name = names.get(member);
            return name == null || name.isEmpty() ? member.toString().substring(0, 8) : name;
        }
    }

    /** A waiting invite. */
    public record Invite(UUID leader, String leaderName, long until) {
    }

    private static volatile File dir;
    private static List<Party> cache = List.of();
    private static long cacheAt;

    private PartyBook() {
    }

    /** Core on enable. */
    public static void init(JavaPlugin core) {
        File transfer = ServerNames.snapshotDir(core);
        File shared = transfer == null ? null : transfer.getParentFile();
        File folder = shared != null && shared.isDirectory() ? new File(shared, "parties")
                : new File(core.getDataFolder(), "parties");
        use(folder);
        core.getLogger().info("Parties: " + (shared != null && shared.isDirectory()
                ? "one party for the whole network" : "this server's own") + ".");
    }

    /** The folder (tests: a temporary one). */
    public static synchronized void use(File folder) {
        if (folder != null && !folder.isDirectory()) {
            folder.mkdirs();
        }
        dir = folder;
        cache = List.of();
        cacheAt = 0L;
    }

    public static boolean available() {
        return dir != null;
    }

    // ------------------------------------------------------------------ reading

    /** Every party, fresh within a second. */
    public static synchronized List<Party> all() {
        long now = System.currentTimeMillis();
        if (now - cacheAt < CACHE_MS) {
            return cache;
        }
        List<Party> out = new ArrayList<>();
        File folder = dir;
        File[] files = folder == null ? null : folder.listFiles((d, name) -> name.endsWith(".yml"));
        if (files != null) {
            for (File file : files) {
                Party party = load(file);
                if (party != null && party.members.size() >= 2) {
                    out.add(party);
                }
            }
        }
        cache = List.copyOf(out);
        cacheAt = now;
        return cache;
    }

    /** The party a player is in, or null. */
    public static Party of(UUID player) {
        if (player == null) {
            return null;
        }
        for (Party party : all()) {
            if (party.members.contains(player)) {
                return party;
            }
        }
        return null;
    }

    private static Party load(File file) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        UUID leader = uuid(yaml.getString("leader"));
        if (leader == null) {
            return null;
        }
        String id = file.getName().substring(0, file.getName().length() - 4);
        Party party = new Party(id, leader);
        for (String raw : yaml.getStringList("members")) {
            UUID member = uuid(raw);
            if (member != null) {
                party.members.add(member);
            }
        }
        ConfigurationSection names = yaml.getConfigurationSection("names");
        if (names != null) {
            for (String key : names.getKeys(false)) {
                UUID member = uuid(key);
                if (member != null) {
                    party.names.put(member, names.getString(key, ""));
                }
            }
        }
        if (!party.members.contains(leader)) {
            party.leader = party.members.isEmpty() ? leader : party.members.iterator().next();
        }
        return party;
    }

    // ------------------------------------------------------------------ writing

    private static void save(Party party) {
        File folder = dir;
        if (folder == null) {
            return;
        }
        File file = new File(folder, party.id + ".yml");
        if (party.members.size() < 2) {
            file.delete();
        } else {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("leader", party.leader.toString());
            yaml.set("members", party.members.stream().map(UUID::toString).toList());
            party.names.forEach((member, name) -> {
                if (party.members.contains(member)) {
                    yaml.set("names." + member, name);
                }
            });
            try {
                AtomicYaml.save(yaml, file);
            } catch (IOException ignored) {
                // the next change writes it again
            }
        }
        cacheAt = 0L;
    }

    /** Takes a player out of whatever party they are in; the leader hands over, a party of one is gone. */
    private static Party drop(UUID player) {
        Party party = of(player);
        if (party == null) {
            return null;
        }
        party.members.remove(player);
        if (party.leader.equals(player) && !party.members.isEmpty()) {
            party.leader = party.members.iterator().next();
        }
        save(party);
        return party;
    }

    /** Stands a party up as given (the Deep's floors after a crossing); everyone in another party leaves that one. */
    public static synchronized Party form(UUID leader, Map<UUID, String> members) {
        if (leader == null || members == null) {
            return null;
        }
        Set<UUID> wanted = new LinkedHashSet<>();
        wanted.add(leader);
        for (UUID id : members.keySet()) {
            if (id != null && wanted.size() < MAX_SIZE) {
                wanted.add(id);
            }
        }
        if (wanted.size() < 2) {
            return null;
        }
        Party same = of(leader);
        if (same != null && same.leader.equals(leader) && same.members.containsAll(wanted)) {
            return same;
        }
        for (UUID id : wanted) {
            drop(id);
        }
        Party party = new Party(UUID.randomUUID().toString().substring(0, 13), leader);
        party.members.addAll(wanted);
        members.forEach((id, name) -> {
            if (id != null) {
                party.names.put(id, name == null ? "" : name);
            }
        });
        save(party);
        return party;
    }

    /** {@code player} joins the leader's party (made when the leader had none). Null when it is full. */
    public static synchronized Party join(UUID leader, String leaderName, UUID player, String playerName) {
        Party party = of(leader);
        if (party != null && party.members.size() >= MAX_SIZE) {
            return null;
        }
        drop(player);
        if (party == null) {
            party = new Party(UUID.randomUUID().toString().substring(0, 13), leader);
            party.members.add(leader);
        }
        party.names.put(leader, leaderName == null ? "" : leaderName);
        party.members.add(player);
        party.names.put(player, playerName == null ? "" : playerName);
        save(party);
        return party;
    }

    /** {@code player} leaves; the party as it is after, or null when they were in none. */
    public static synchronized Party leave(UUID player) {
        return drop(player);
    }

    /** Ends a party. */
    public static synchronized void disband(Party party) {
        if (party == null || dir == null) {
            return;
        }
        new File(dir, party.id + ".yml").delete();
        cacheAt = 0L;
    }

    /** Makes {@code member} the leader. */
    public static synchronized boolean lead(UUID member) {
        Party party = of(member);
        if (party == null) {
            return false;
        }
        party.leader = member;
        save(party);
        return true;
    }

    // ------------------------------------------------------------------ invites

    private static File inviteFile(UUID target) {
        File folder = dir;
        return folder == null ? null : new File(new File(folder, "invites"), target + ".yml");
    }

    public static synchronized void invite(UUID target, UUID leader, String leaderName) {
        File file = inviteFile(target);
        if (file == null) {
            return;
        }
        file.getParentFile().mkdirs();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("leader", leader.toString());
        yaml.set("name", leaderName);
        yaml.set("until", System.currentTimeMillis() + INVITE_MS);
        try {
            AtomicYaml.save(yaml, file);
        } catch (IOException ignored) {
            // asked again, it is written again
        }
    }

    /** The invite waiting for {@code target} (and gone with this call), or null. */
    public static synchronized Invite takeInvite(UUID target) {
        File file = inviteFile(target);
        if (file == null || !file.isFile()) {
            return null;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        file.delete();
        UUID leader = uuid(yaml.getString("leader"));
        long until = yaml.getLong("until");
        if (leader == null || until < System.currentTimeMillis()) {
            return null;
        }
        return new Invite(leader, yaml.getString("name", ""), until);
    }

    // ------------------------------------------------------------------ the sweep

    /**
     * Members who have been out of the network for {@link #OFFLINE_MS} leave their party (by {@link Presence}: a
     * change of server or a short drop-out is no leaving). Returns the parties that changed, each with who left.
     */
    public static synchronized List<Map.Entry<Party, UUID>> sweep(long now) {
        List<Map.Entry<Party, UUID>> out = new ArrayList<>();
        if (!Presence.available()) {
            return out;
        }
        for (Party party : new ArrayList<>(all())) {
            for (UUID member : new ArrayList<>(party.members)) {
                Presence.Seen seen = Presence.read(member);
                if (seen == null || seen.here(now)) {
                    continue;
                }
                long since = seen.online() ? seen.at() : seen.left();
                if (now - since >= OFFLINE_MS) {
                    Party after = drop(member);
                    if (after != null) {
                        out.add(Map.entry(after, member));
                    }
                }
            }
        }
        return out;
    }

    private static UUID uuid(String raw) {
        try {
            return raw == null ? null : UUID.fromString(raw.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
