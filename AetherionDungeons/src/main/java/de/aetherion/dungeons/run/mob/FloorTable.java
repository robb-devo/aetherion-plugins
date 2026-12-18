package de.aetherion.dungeons.run.mob;

import de.aetherion.dungeons.run.pool.RoomClass;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * floors.yml read once: the floors with their monsters and waves, the moves' numbers and the few numbers all
 * floors share. Reads a {@link ConfigurationSection} only, so a test reads the jar's file without a server.
 */
public final class FloorTable {

    private final Map<Integer, FloorSpec> floors = new TreeMap<>();
    private final Map<String, MoveSpec> moves = new HashMap<>();
    public final double partyHealthPerExtra;
    public final double leastHitShare;
    public final double followRange;
    public final float plateScale;
    public final float plateViewRange;
    public final float plateLift;
    public final int plateCells;
    /** How monsters move between their moves (floors.yml {@code tactics}). */
    public final Tactics.Spec tactics;
    private final List<String> problems = new ArrayList<>();
    private final Map<String, String> german = new HashMap<>();

    public FloorTable(ConfigurationSection root) {
        partyHealthPerExtra = root.getDouble("party-health-per-extra");
        leastHitShare = root.getDouble("least-hit-share");
        followRange = root.getDouble("follow-range");
        plateScale = (float) root.getDouble("nameplate.scale");
        plateViewRange = (float) root.getDouble("nameplate.view-range");
        plateLift = (float) root.getDouble("nameplate.lift");
        plateCells = Math.max(4, root.getInt("nameplate.bar-cells"));
        tactics = Tactics.Spec.read(root);
        ConfigurationSection words = root.getConfigurationSection("german");
        if (words != null) {
            for (String english : words.getKeys(false)) {
                german.put(english, String.valueOf(words.get(english)));
            }
        }
        ConfigurationSection moveSection = root.getConfigurationSection("moves");
        if (moveSection != null) {
            for (String id : moveSection.getKeys(false)) {
                ConfigurationSection row = moveSection.getConfigurationSection(id);
                if (row == null) {
                    continue;
                }
                Map<String, Double> numbers = new HashMap<>();
                for (String key : row.getKeys(false)) {
                    if (row.get(key) instanceof Number number) {
                        numbers.put(key, number.doubleValue());
                    }
                }
                moves.put(id, new MoveSpec(id, Map.copyOf(numbers)));
            }
        }
        ConfigurationSection floorSection = root.getConfigurationSection("floors");
        if (floorSection != null) {
            for (String key : floorSection.getKeys(false)) {
                ConfigurationSection row = floorSection.getConfigurationSection(key);
                if (row != null) {
                    int floor = Integer.parseInt(key.trim());
                    floors.put(floor, floor(floor, row));
                }
            }
        }
    }

    private FloorSpec floor(int floor, ConfigurationSection row) {
        // one factor per floor on every monster's health and on the floor's hits, on top of the rows (the rows on a
        // server stay as they are). 2026-12-18 Robb's ladder: new keys (ladder.*), so a server's older file cannot
        // hold old values; a key missing on the server falls back to the jar's file only through get(path)
        double healthX = row.getDouble("ladder.health-x") <= 0 ? 1.0 : row.getDouble("ladder.health-x");
        double hitX = row.getDouble("ladder.hit-x") <= 0 ? 1.0 : row.getDouble("ladder.hit-x");
        Map<String, MonsterKind> kinds = new LinkedHashMap<>();
        ConfigurationSection monsters = row.getConfigurationSection("monsters");
        if (monsters != null) {
            for (String id : monsters.getKeys(false)) {
                ConfigurationSection m = monsters.getConfigurationSection(id);
                if (m == null) {
                    continue;
                }
                MonsterKind.Role role;
                try {
                    role = MonsterKind.Role.valueOf(m.getString("role", "grunt").toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    problems.add(id + ": unknown role '" + m.getString("role") + "'");
                    role = MonsterKind.Role.GRUNT;
                }
                List<String> kindMoves = new ArrayList<>(m.getStringList("moves"));
                String single = m.getString("move");
                if (single != null && !single.isBlank()) {
                    kindMoves.add(0, single);
                }
                for (String move : kindMoves) {
                    if (!moves.containsKey(move)) {
                        problems.add(id + ": the move '" + move + "' has no numbers under moves");
                    }
                }
                double health = m.getDouble("health");
                double blows = m.getDouble("blows");
                if (health <= 0 || blows <= 0) {
                    problems.add(id + ": health and blows must be above 0");
                }
                kinds.put(id, new MonsterKind(id, m.getString("name", id), role,
                        m.getString("entity", "ZOMBIE").toUpperCase(Locale.ROOT), health * healthX, blows,
                        m.getDouble("speed", 0.23), m.getDouble("scale", 1.0), m.getDouble("knockback-resist", 0.0),
                        m.getString("body", "mob_" + id), List.copyOf(kindMoves)));
            }
        }
        Map<RoomClass, List<Map<String, Integer>>> waves = new EnumMap<>(RoomClass.class);
        ConfigurationSection waveSection = row.getConfigurationSection("waves");
        if (waveSection != null) {
            for (String key : waveSection.getKeys(false)) {
                RoomClass cls;
                try {
                    cls = RoomClass.valueOf(key.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    problems.add("floor " + floor + ": waves for an unknown room class '" + key + "'");
                    continue;
                }
                List<Map<String, Integer>> list = new ArrayList<>();
                for (Object raw : waveSection.getList(key, List.of())) {
                    Map<String, Integer> wave = new LinkedHashMap<>();
                    if (raw instanceof Map<?, ?> map) {
                        for (Map.Entry<?, ?> entry : map.entrySet()) {
                            String id = String.valueOf(entry.getKey());
                            if (!kinds.containsKey(id)) {
                                problems.add("floor " + floor + " " + key + ": unknown monster '" + id + "' in a wave");
                                continue;
                            }
                            wave.put(id, entry.getValue() instanceof Number n ? Math.max(0, n.intValue()) : 0);
                        }
                    }
                    if (!wave.isEmpty()) {
                        list.add(wave);
                    }
                }
                waves.put(cls, List.copyOf(list));
            }
        }
        return new FloorSpec(floor, row.getString("name", "Floor " + floor), row.getString("boss", ""),
                row.getString("boss-name", "?"), row.getString("warden-name", "?"), row.getDouble("step-toughness") * hitX,
                text(row, "recommend.en"), text(row, "recommend.de"), kinds, waves,
                row.getConfigurationSection("arena"));
    }

    /** A text of the row, the jar's when the server's file has none (2026-12-18: new keys, never on a server yet). */
    private static String text(ConfigurationSection row, String path) {
        String value = row.getString(path);
        return value == null ? "" : value;
    }

    public FloorSpec floor(int floor) {
        return floors.get(floor);
    }

    public Map<Integer, FloorSpec> floors() {
        return floors;
    }

    /** The German of a name of floors.yml or of a room's title ({@code german}); the English while none is written. */
    public String german(String english) {
        return english == null ? "" : german.getOrDefault(english, english);
    }

    /** The name in the player's language. */
    public String say(org.bukkit.entity.Player player, String english) {
        return de.aetherion.core.exile.Say.t(player, english, german(english));
    }

    public MoveSpec move(String id) {
        return moves.get(id);
    }

    public Map<String, MoveSpec> moves() {
        return moves;
    }

    /** What is wrong with the file (unknown moves, kinds, roles); the plugin logs it and goes on. */
    public List<String> problems() {
        return problems;
    }
}
