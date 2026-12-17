package de.aetherion.dungeons.floors;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A party's way down to a floor that runs on its own server: written in the Deep's shared folder when the Keeper
 * opens the floor's door in the Undercroft, read by the floor's server when the members arrive there one by one, so
 * they come into one run together. While the file lies under its plain name the door may stay open; once the run is
 * over the floor's server renames it to {@code <id>.ended.yml} (the Undercroft forms the party again from it when
 * they come back up), and both sides delete old ones.
 *
 * @param id      the file's name, unique per door opening
 * @param floor   1 to 3
 * @param leader  who asked the Keeper
 * @param members the whole party, the leader first
 * @param seed    a staff start's plan seed, else null (the floor's server takes a world it built ahead)
 * @param created when the door opened (epoch ms)
 * @param until   till when the floor's server keeps the run for members still on the way (epoch ms)
 */
public record Ticket(String id, int floor, UUID leader, List<UUID> members, Long seed, long created, long until) {

    public Ticket {
        members = List.copyOf(members);
    }

    public boolean has(UUID player) {
        return player != null && members.contains(player);
    }

    public String toYaml() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("floor", floor);
        yaml.set("leader", leader.toString());
        List<String> ids = new ArrayList<>();
        members.forEach(member -> ids.add(member.toString()));
        yaml.set("members", ids);
        if (seed != null) {
            yaml.set("seed", seed);
        }
        yaml.set("created", created);
        yaml.set("until", until);
        return yaml.saveToString();
    }

    /** The ticket in a file's text; null when it is not one. */
    public static Ticket parse(String id, String text) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            return null;
        }
        int floor = yaml.getInt("floor", 0);
        UUID leader = uuid(yaml.getString("leader"));
        if (floor <= 0 || leader == null) {
            return null;
        }
        List<UUID> members = new ArrayList<>();
        members.add(leader);
        for (String raw : yaml.getStringList("members")) {
            UUID member = uuid(raw);
            if (member != null && !members.contains(member)) {
                members.add(member);
            }
        }
        Long seed = yaml.contains("seed") ? yaml.getLong("seed") : null;
        return new Ticket(id, floor, leader, members, seed, yaml.getLong("created", 0L), yaml.getLong("until", 0L));
    }

    private static UUID uuid(String raw) {
        try {
            return raw == null ? null : UUID.fromString(raw.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
