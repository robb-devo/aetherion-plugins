package de.aetherion.bossengine.combat;

import de.aetherion.bossengine.BossEngine;
import org.bukkit.configuration.ConfigurationSection;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The bosses' side of the combat curve (Items {@code CombatCurve}, {@code docs/COMBAT_CURVE.md}, 2026-12-15): for
 * every boss of the combat strand and the Exile the tier of gear it is built for, its combat health, and the strength
 * of its plain blows (what the calculator and the tests use). The blow itself is {@link BossHits#byGear} with the
 * reference health of {@link BossDamage}.
 *
 * <p>Rule of the curve: in the gear of its tier, without boosters, a boss kills in 3 plain blows (the rites 4, the
 * first boss a player meets), one tier more takes about 5, a full set of boosters about two more. Its health is what
 * a player of its tier (half the boosters, half the extras of a skilled player) takes down in its target time: rites
 * about 2 min, the Pathwarden about 4 min, an Exile boss about 6 min alone, 4 min as two (+35 % health a player).
 * {@code CombatCurveReportTest} prints all of it ({@code BossEngine/target/combat-curve-report.md}).
 *
 * <p>Code values, because live boss files are never overwritten. {@code curve.health.<id>} in config.yml overrides
 * a health, 0 = the boss file's own max-health. Bosses not listed keep their boss file.
 */
public final class BossCurve {

    /** One boss: built for {@code tier} (2 = Combat I .. 6 = Combat V), {@code health} combat HP, plain-blow strength. */
    public record Entry(String id, int tier, double health, double strength) {
    }

    private static final Map<String, Entry> DEFAULTS = new LinkedHashMap<>();
    private static volatile Map<String, Double> health = Map.of();

    static {
        // the four rite bosses of the Borderlands, built for Combat I (unchanged: 4 blows, about 2 min)
        put("bridge_troll", 2, 3000, 40);
        put("hollow_lurker", 2, 3000, 40);
        put("mcnugget", 2, 3000, 40);
        put("skuldugery", 2, 3000, 40);
        // the Deep's floor bosses (docs/dungeons/DESIGN.md 2.2). 2026-12-18, Robb's ladder after round deepgear (no caps):
        // Floor 1 asks for at least a Combat II-III set with boosters and a T1 boss weapon, Floor 2 for Combat IV-V,
        // Floor 3 for the Deep's own Floor 2 gear with Cores and boosters, a high Dungeon level and a good pet (more
        // than Combat V: he kills a Combat V player in 3 plain blows). Health: about 6 / 7 / 8 minutes alone for the
        // band build of the tier (CombatCurveReportTest TARGET_SECONDS). Party scale: deep.DeepArena.
        // Floor 1: built for Combat II
        put("dungeon_sentinel", 3, 16500, 40);
        // Floor 2: built for Combat IV
        put("dungeon_frostbound", 5, 83000, 40);
        // Floor 3: built for past Combat V (Combat V is his lowest step)
        put("dungeon_sovereign", 6, 185000, 40);
        // the strand's last gate, built for Combat III (was 52000: sized for boosters that gave five times the base)
        put("pathwarden", 4, 24000, 520);
        // the Exile, built for Combat IV; one factor (0.58) on the old health keeps the fights' lengths to each other
        put("hollow_sun", 5, 70000, 40);
        put("hanging_saint", 5, 70000, 70);
        put("helios_herald", 5, 15000, 70);
        put("helios_requiem", 5, 30000, 70);
        put("world_eater_unbroken", 5, 7000, 70);
        put("world_eater", 5, 26000, 70);
        health = defaults();
    }

    private BossCurve() {
    }

    private static void put(String id, int tier, double hp, double strength) {
        DEFAULTS.put(id, new Entry(id, tier, hp, strength));
    }

    private static Map<String, Double> defaults() {
        Map<String, Double> map = new LinkedHashMap<>();
        for (Entry e : DEFAULTS.values()) {
            map.put(e.id(), e.health());
        }
        return Map.copyOf(map);
    }

    /** Every boss on the curve, in order. */
    public static Map<String, Entry> entries() {
        return java.util.Collections.unmodifiableMap(DEFAULTS);
    }

    /** Reads the overrides and says in the log which bosses take their health from the curve. */
    public static void load(BossEngine plugin) {
        Map<String, Double> merged = new LinkedHashMap<>(defaults());
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("curve.health");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                merged.put(id.toLowerCase(Locale.ROOT), Math.max(0.0, section.getDouble(id)));
            }
        }
        merged.values().removeIf(v -> v <= 0.0);
        health = Map.copyOf(merged);
        StringBuilder line = new StringBuilder();
        for (Map.Entry<String, Double> e : merged.entrySet()) {
            line.append(line.length() == 0 ? "" : ", ").append(e.getKey()).append(' ').append(Math.round(e.getValue()));
        }
        plugin.getLogger().info("[Proof] Boss curve: combat health for " + line + "; every other boss keeps its file.");
    }

    /** The combat health of a boss: the curve's where it has one, else the boss file's {@code yamlHealth}. */
    public static double health(String bossId, double yamlHealth) {
        Double value = bossId == null ? null : health.get(bossId.toLowerCase(Locale.ROOT));
        return value == null || value <= 0.0 ? yamlHealth : value;
    }

    /** The factor the curve puts on the boss file's health (1 when the boss is not on the curve). */
    public static double healthScale(String bossId, double yamlHealth) {
        if (yamlHealth <= 0.0) {
            return 1.0;
        }
        return health(bossId, yamlHealth) / yamlHealth;
    }
}
