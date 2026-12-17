package de.aetherion.dungeons.run.loot;

import de.aetherion.dungeons.run.Grade;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * loot.yml: what a casket of a kind pays on a floor. A draw is only what was drawn (gear, so many Tallies, so many
 * shards, a Core, the boss's piece); the items themselves come from AetherionItems when the find is shown.
 */
public final class LootTables {

    public enum Kind {
        ROOM, WARDEN, SECRET, RELIQUARY;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public enum What { GEAR, TALLIES, SHARDS, CORE, SIGNATURE }

    /** One find before it is made into an item. */
    public record Draw(What what, int amount) {
    }

    private final ConfigurationSection root;

    public LootTables(ConfigurationSection root) {
        this.root = root;
    }

    private ConfigurationSection table(int floor, Kind kind) {
        return root.getConfigurationSection("floors." + floor + "." + kind.key());
    }

    public boolean has(int floor) {
        return root.getConfigurationSection("floors." + floor) != null;
    }

    /** Finds in the floor-end Reliquary for a grade (before the tree's and the oath's extras). */
    public int reliquaryRolls(Grade grade, Random rng) {
        int rolls = Math.max(1, root.getInt("reliquary-rolls." + grade.name()));
        if (grade == Grade.A && rng.nextDouble() < root.getDouble("a-extra-chance")) {
            rolls++;
        }
        return rolls;
    }

    public int gradeTallies(Grade grade) {
        return root.getInt("grade-tallies." + grade.name());
    }

    public int gradeShards(Grade grade) {
        return root.getInt("grade-shards." + grade.name());
    }

    /** A room casket, the Warden's casket or a secret's: its own number of rolls. */
    public List<Draw> casket(int floor, Kind kind, Random rng) {
        ConfigurationSection table = table(floor, kind);
        List<Draw> out = new ArrayList<>();
        if (table == null) {
            return out;
        }
        int rolls = Math.max(1, table.getInt("rolls"));
        for (int i = 0; i < rolls; i++) {
            out.add(one(table, rng, null));
        }
        return out;
    }

    /**
     * The floor-end Reliquary: {@code rolls} finds (from {@code sure-gear-from} on the first is gear), then the
     * chance of a whole Core and of the boss's piece, each times {@code rareFactor}.
     */
    public List<Draw> reliquary(int floor, Grade grade, int rolls, double rareFactor, Random rng) {
        ConfigurationSection table = table(floor, Kind.RELIQUARY);
        List<Draw> out = new ArrayList<>();
        if (table == null) {
            return out;
        }
        Grade sure = Grade.parse(root.getString("sure-gear-from"));
        for (int i = 0; i < rolls; i++) {
            boolean gear = i == 0 && sure != null && grade.atLeast(sure);
            out.add(one(table, rng, gear ? What.GEAR : null));
        }
        if (rng.nextDouble() < table.getDouble("core-chance") * rareFactor) {
            out.add(new Draw(What.CORE, 1));
        }
        if (rng.nextDouble() < table.getDouble("signature-chance") * rareFactor) {
            out.add(new Draw(What.SIGNATURE, 1));
        }
        return out;
    }

    /** One more find of a table (the tree's Extra Loot). */
    public Draw extra(int floor, Kind kind, Random rng) {
        ConfigurationSection table = table(floor, kind);
        return table == null ? null : one(table, rng, null);
    }

    private static Draw one(ConfigurationSection table, Random rng, What forced) {
        What what = forced;
        if (what == null) {
            int gear = Math.max(0, table.getInt("shares.gear"));
            int tallies = Math.max(0, table.getInt("shares.tallies"));
            int shards = Math.max(0, table.getInt("shares.shards"));
            int total = gear + tallies + shards;
            int roll = total <= 0 ? 0 : rng.nextInt(total);
            what = roll < gear ? What.GEAR : roll < gear + tallies ? What.TALLIES : What.SHARDS;
        }
        return switch (what) {
            case TALLIES -> new Draw(What.TALLIES, range(table, "tallies", rng));
            case SHARDS -> new Draw(What.SHARDS, range(table, "shards", rng));
            default -> new Draw(what, 1);
        };
    }

    private static int range(ConfigurationSection table, String key, Random rng) {
        List<Integer> range = table.getIntegerList(key);
        if (range.isEmpty()) {
            return 1;
        }
        int low = range.get(0);
        int high = range.size() > 1 ? Math.max(low, range.get(1)) : low;
        return low + rng.nextInt(high - low + 1);
    }
}
