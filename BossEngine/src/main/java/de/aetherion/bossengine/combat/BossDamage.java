package de.aetherion.bossengine.combat;

import de.aetherion.bossengine.BossEngine;
import de.aetherion.bossengine.instance.BossInstance;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * What a boss is tuned for: its reference health. A normal hit of a boss that has one takes its share of THAT
 * health, cut by the whole defense of the one it lands on ({@link BossHits}), so armour, boosters and stats decide
 * how many hits you live through: without armour a first rite boss kills with one blow, in good gear he needs
 * dozens. A boss without an entry keeps the old rule (a share of your own health bar), so every boss is moved over
 * on purpose, with numbers of its own.
 *
 * <p>The defaults live here because a boss file on a server is never overwritten; {@code config.yml} may set
 * {@code damage.reference-health.<boss id>} (0 = the old rule for that boss).
 */
public final class BossDamage {

    /** How far a boss may be from the one who is hit by something of his that is not his own body. */
    private static final double REACH = 96.0;

    private static final Map<String, Double> DEFAULTS = new LinkedHashMap<>();
    private static volatile Map<String, Double> reference = Map.of();

    static {
        // the four rite bosses of the Borderlands: the first boss a player meets, in Combat I
        DEFAULTS.put("bridge_troll", 60.0);
        DEFAULTS.put("hollow_lurker", 60.0);
        DEFAULTS.put("mcnugget", 60.0);
        DEFAULTS.put("skuldugery", 60.0);
        // the Deep's floor bosses, 2026-12-17 (Robb: "wesentlich mehr Damage"): every floor boss now kills in 3 plain
        // blows in the gear of his tier (the Sentinel took 4 before), at the top of what the combat curve allows for 3
        // (was 60 / 120 / 210); the rest of the threat is how often they swing (shorter cooldowns, the charge, the leap).
        // Gear still decides (Robb's rule): better armour takes the same share less. CombatCurveReportTest holds it.
        // The Sentinel (Floor 1, built for the entry line)
        DEFAULTS.put("dungeon_sentinel", 75.0);
        // the Frostbound (Floor 2, built for rung 1)
        DEFAULTS.put("dungeon_frostbound", 140.0);
        // the Ashen Sovereign (Floor 3, built for rung 2)
        DEFAULTS.put("dungeon_sovereign", 250.0);
        // the strand's last gate, built for Combat III (combat curve, BossCurve): his blows are near the top of the
        // scale (520, counted as 320), so his reference is low: a plain blow is 3 in Combat III, 6 in Combat IV
        DEFAULTS.put("pathwarden", 50.0);
        // the Exile's bosses, built for Combat IV (combat curve 2026-12-15, Robb: "die sollen schon reinhauen"): at a
        // strength of 70 a plain blow is Combat III 2, IV 3, V 5 (was 180: III 3, IV 5, V 8). The Herald is the first
        // of them and a little lighter (IV 4), the dragon the last
        DEFAULTS.put("helios_herald", 220.0);
        DEFAULTS.put("helios_requiem", 260.0);
        // the Hollow Sun's own blows are light on the scale (strength 30 to 52), so his reference is higher: a plain
        // blow of his at strength 40 is Combat III 2, IV 3, V 5, his own set 6 in the Main Sequence; in the Collapse
        // (two fifths harder, Fury) one less (was 260: IV 4, V 7, his set 16)
        DEFAULTS.put("hollow_sun", 350.0);
        DEFAULTS.put("hanging_saint", 260.0);
        DEFAULTS.put("world_eater_unbroken", 260.0);
        DEFAULTS.put("world_eater", 275.0);
        // the dungeons' last boss stays a step over the Exile (same factor, 1.45) until the dungeon rebuild sets it
        DEFAULTS.put("dungeon_aetherion", 290.0);
        reference = Map.copyOf(DEFAULTS);
    }

    private BossDamage() {
    }

    /** Reads the overrides and says in the log which bosses hit by gear. */
    public static void load(BossEngine plugin) {
        Map<String, Double> merged = new LinkedHashMap<>(DEFAULTS);
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("damage.reference-health");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                merged.put(id.toLowerCase(Locale.ROOT), Math.max(0.0, section.getDouble(id)));
            }
        }
        merged.values().removeIf(v -> v <= 0.0);
        reference = Map.copyOf(merged);
        StringBuilder line = new StringBuilder();
        for (Map.Entry<String, Double> e : merged.entrySet()) {
            line.append(line.length() == 0 ? "" : ", ").append(e.getKey()).append(' ').append(Math.round(e.getValue()));
        }
        plugin.getLogger().info("[Proof] Boss damage: by gear (reference health) for " + line
                + "; every other boss takes a share of your own health as before.");
    }

    /** The reference health of a boss id, 0 when it has none. */
    public static double of(String bossId) {
        if (bossId == null) {
            return 0.0;
        }
        Double value = reference.get(bossId.toLowerCase(Locale.ROOT));
        return value == null ? 0.0 : value;
    }

    /**
     * The reference health behind a hit: the boss that is the source, else the nearest boss in a fight near the
     * one who is hit (a boulder, a minion or a wave of his). 0 when no such boss has one.
     */
    static double behind(Entity source, Player player) {
        try {
            BossEngine plugin = BossEngine.getInstance();
            if (plugin == null || plugin.getBossManager() == null) {
                return 0.0;
            }
            if (source != null) {
                BossInstance direct = plugin.getBossManager().getByEntity(source).orElse(null);
                if (direct != null) {
                    return of(direct.getTemplate().getId());
                }
            }
            if (player == null) {
                return 0.0;
            }
            Location at = player.getLocation();
            BossInstance nearest = null;
            double best = REACH * REACH;
            for (BossInstance instance : plugin.getBossManager().getActive()) {
                LivingEntity body = instance.getEntity();
                if (body == null || !body.isValid() || body.getWorld() != at.getWorld()) {
                    continue;
                }
                double d = body.getLocation().distanceSquared(at);
                if (d <= best) {
                    best = d;
                    nearest = instance;
                }
            }
            return nearest == null ? 0.0 : of(nearest.getTemplate().getId());
        } catch (RuntimeException | LinkageError unknown) {
            return 0.0;
        }
    }
}
