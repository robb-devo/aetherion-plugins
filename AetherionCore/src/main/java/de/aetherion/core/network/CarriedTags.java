package de.aetherion.core.network;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Marks on the player (their PersistentDataContainer) that belong to the character and not to one backend, so they
 * travel in the snapshot like the inventory does. The rest of a player's PDC stays where it was written.
 *
 * <p>Why (2026-12-13, Robb: the Lullveins move to mmo-m to spread the load): the Lullveins keep their state on the
 * player (been there, the run, the finds, the drill Gorm forged, the hunt of the day). The sphere is on mmo-m, the
 * Mining Isle and its strand on mmo-r, and both must see the same marks. Only keys whose {@code namespace:key} starts
 * with one of {@link #PREFIXES} are carried.
 *
 * <p>Snapshot format: a list of lines {@code namespace:key|T|value} (T = B byte, I int, L long, D double, S string;
 * a string may hold '|', the line is split at the first two). A snapshot without the list (an older jar) leaves the
 * player's marks alone; with the list, the carried marks replace this backend's copy of them (a mark the arriving
 * character no longer has is removed here too).
 */
public final class CarriedTags {

    /** Snapshot key. */
    public static final String SNAPSHOT_KEY = "carried-tags";

    /** {@code namespace:key} prefixes that travel. */
    static final List<String> PREFIXES = List.of("aetherionmining:lull_");

    private CarriedTags() {
    }

    static boolean carried(String fullKey) {
        if (fullKey == null) {
            return false;
        }
        String key = fullKey.toLowerCase(Locale.ROOT);
        for (String prefix : PREFIXES) {
            if (key.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** One mark as it is written into the snapshot (pure, for tests). */
    static String line(String fullKey, char type, Object value) {
        return fullKey + "|" + type + "|" + value;
    }

    /** A parsed line, or null when it is not one of ours or broken. */
    record Mark(String key, char type, String value) {
    }

    static Mark parse(String line) {
        if (line == null) {
            return null;
        }
        int a = line.indexOf('|');
        if (a <= 0) {
            return null;
        }
        int b = line.indexOf('|', a + 1);
        if (b != a + 2) {
            return null;
        }
        String key = line.substring(0, a);
        char type = line.charAt(a + 1);
        if (!carried(key) || "BILDS".indexOf(type) < 0) {
            return null;
        }
        return new Mark(key, type, line.substring(b + 1));
    }

    /** The carried marks of this player, as snapshot lines. */
    public static List<String> export(Player player) {
        List<String> out = new ArrayList<>();
        if (player == null) {
            return out;
        }
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        for (NamespacedKey key : pdc.getKeys()) {
            String full = key.asString();
            if (!carried(full)) {
                continue;
            }
            try {
                if (pdc.has(key, PersistentDataType.BYTE)) {
                    out.add(line(full, 'B', pdc.get(key, PersistentDataType.BYTE)));
                } else if (pdc.has(key, PersistentDataType.INTEGER)) {
                    out.add(line(full, 'I', pdc.get(key, PersistentDataType.INTEGER)));
                } else if (pdc.has(key, PersistentDataType.LONG)) {
                    out.add(line(full, 'L', pdc.get(key, PersistentDataType.LONG)));
                } else if (pdc.has(key, PersistentDataType.DOUBLE)) {
                    out.add(line(full, 'D', pdc.get(key, PersistentDataType.DOUBLE)));
                } else if (pdc.has(key, PersistentDataType.STRING)) {
                    out.add(line(full, 'S', pdc.get(key, PersistentDataType.STRING)));
                }
            } catch (RuntimeException ignored) {
                // a mark of another shape: it stays on this backend
            }
        }
        return out;
    }

    /**
     * The arriving character's marks replace this backend's copy of them.
     *
     * @return how many marks were set
     */
    public static int apply(Player player, List<String> lines) {
        if (player == null || lines == null) {
            return 0;
        }
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        for (NamespacedKey key : List.copyOf(pdc.getKeys())) {
            if (carried(key.asString())) {
                pdc.remove(key);
            }
        }
        int set = 0;
        for (String raw : lines) {
            Mark mark = parse(raw);
            NamespacedKey key = mark == null ? null : NamespacedKey.fromString(mark.key());
            if (key == null) {
                continue;
            }
            try {
                switch (mark.type()) {
                    case 'B' -> pdc.set(key, PersistentDataType.BYTE, Byte.parseByte(mark.value()));
                    case 'I' -> pdc.set(key, PersistentDataType.INTEGER, Integer.parseInt(mark.value()));
                    case 'L' -> pdc.set(key, PersistentDataType.LONG, Long.parseLong(mark.value()));
                    case 'D' -> pdc.set(key, PersistentDataType.DOUBLE, Double.parseDouble(mark.value()));
                    default -> pdc.set(key, PersistentDataType.STRING, mark.value());
                }
                set++;
            } catch (NumberFormatException ignored) {
                // a broken line: that one mark stays unset
            }
        }
        return set;
    }
}
