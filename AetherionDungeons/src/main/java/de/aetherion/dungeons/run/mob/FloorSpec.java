package de.aetherion.dungeons.run.mob;

import de.aetherion.dungeons.run.pool.RoomClass;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Map;

/**
 * A floor as floors.yml writes it: its names, its boss, the step its monsters are built for, the kinds and the
 * waves per room class. {@code arena} holds the numbers of the floor's arena acts (may be null).
 */
public record FloorSpec(int floor, String name, String boss, String bossName, String wardenName, double stepToughness,
                        String gearEn, String gearDe, Map<String, MonsterKind> monsters,
                        Map<RoomClass, List<Map<String, Integer>>> waves, ConfigurationSection arena) {

    public List<Map<String, Integer>> waves(RoomClass cls) {
        List<Map<String, Integer>> own = waves.get(cls);
        if (own != null && !own.isEmpty()) {
            return own;
        }
        // a class the floor's table does not name fights like a medium room
        return waves.getOrDefault(RoomClass.MEDIUM, List.of());
    }

    public MonsterKind warden() {
        for (MonsterKind kind : monsters.values()) {
            if (kind.warden()) {
                return kind;
            }
        }
        return null;
    }

    /** How many monsters a room of this class holds over all its waves. */
    public int count(RoomClass cls) {
        int total = 0;
        for (Map<String, Integer> wave : waves(cls)) {
            for (int n : wave.values()) {
                total += n;
            }
        }
        return total;
    }
}
