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
 * player's marks alone.
 *
 * <p>Whole or partial: before this class, the marks lived only on the main server (mmo-r), each backend kept its own
 * copy. So a snapshot is WHOLE ({@link #WHOLE_KEY}) only when it was taken on the main server or on a backend that
 * itself got a whole snapshot since ({@link #MARKER} on the player there). A whole snapshot replaces this backend's
 * copy (a mark the character no longer has is removed here too) and makes this backend whole as well; a partial one
 * (taken on the hub, mmo-t, ... before the player ever came from the main server) only adds marks this backend does
 * not have yet, so the first hop from such a backend can never wipe the Lullveins state (2026-12-13, caught before
 * the live round).
 */
public final class CarriedTags {

    /** Snapshot key. */
    public static final String SNAPSHOT_KEY = "carried-tags";

    /** Snapshot key: true when the list is the character's whole state (see the class note). */
    public static final String WHOLE_KEY = "carried-tags-whole";

    /** On the player: this backend holds the character's whole state (not carried itself). */
    static final NamespacedKey MARKER = NamespacedKey.fromString("aetherioncore:carried_whole");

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
     * Whether a snapshot taken now on this backend holds the character's whole state: always on the main server
     * (where the marks have always lived; it is marked here too), else only after a whole snapshot arrived here.
     */
    public static boolean whole(Player player, boolean mainServer) {
        if (player == null) {
            return false;
        }
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        if (mainServer) {
            pdc.set(MARKER, PersistentDataType.BYTE, (byte) 1);
            return true;
        }
        return pdc.has(MARKER, PersistentDataType.BYTE);
    }

    /** Pure rule: may an arriving mark be written over what this backend has? */
    static boolean takes(boolean whole, boolean hereHasIt) {
        return whole || !hereHasIt;
    }

    /**
     * The arriving character's marks: a whole snapshot replaces this backend's copy, a partial one only adds the
     * marks this backend does not have.
     *
     * @return how many marks were set
     */
    public static int apply(Player player, List<String> lines, boolean whole) {
        if (player == null || lines == null) {
            return 0;
        }
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        if (whole) {
            for (NamespacedKey key : List.copyOf(pdc.getKeys())) {
                if (carried(key.asString())) {
                    pdc.remove(key);
                }
            }
            pdc.set(MARKER, PersistentDataType.BYTE, (byte) 1);
        }
        int set = 0;
        for (String raw : lines) {
            Mark mark = parse(raw);
            NamespacedKey key = mark == null ? null : NamespacedKey.fromString(mark.key());
            if (key == null || !takes(whole, pdc.getKeys().contains(key))) {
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
