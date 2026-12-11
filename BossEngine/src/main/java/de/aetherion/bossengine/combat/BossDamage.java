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
        // his blows are of a strength near the top of the scale, so his reference is lower: about 62 a blow before
        // defense, four of them in Combat III
        DEFAULTS.put("pathwarden", 40.0);
        // the Exile's bosses (Robb 2026-12-09: gear decides on every boss): about 180, so at a strength of 70 a blow
        // is Combat III 3, IV 5, V 8. The Herald is the first of them, the dragon the last
        DEFAULTS.put("helios_herald", 150.0);
        DEFAULTS.put("helios_requiem", 180.0);
        // the Hollow Sun's own blows are light on the scale (strength 30 to 52), so his reference is higher (Robb
        // 2026-12-11: "der darf gern mehr Damage machen, T3 soll scheppern"): a plain blow of his at strength 40 is
        // Combat III 3, IV 4, V 7 in the Main Sequence; in the Collapse (two fifths harder, Fury) 2, 3, 5
        DEFAULTS.put("hollow_sun", 260.0);
        DEFAULTS.put("hanging_saint", 180.0);
        DEFAULTS.put("world_eater_unbroken", 180.0);
        DEFAULTS.put("world_eater", 190.0);
        DEFAULTS.put("dungeon_aetherion", 200.0);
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
