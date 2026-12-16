package de.aetherion.items.dungeon;

import de.aetherion.items.model.ItemCapability;

import java.util.Locale;

/**
 * The eight traits a piece of dungeon gear can carry. One is rolled when the piece drops; its size is fixed per rung
 * ({@link DungeonLadder#traitSize}), a marked piece counts it double.
 */
public enum DeepTrait {
    VIGOR("vigor", "Vigor", "Vitalität", ItemCapability.HEALTH, false),
    GUARD("guard", "Guard", "Wacht", ItemCapability.DEFENSE, false),
    EDGE("edge", "Edge", "Schneide", ItemCapability.DAMAGE, false),
    KEEN("keen", "Keen", "Schärfe", ItemCapability.CRIT_CHANCE, true),
    CRUEL("cruel", "Cruel", "Grausamkeit", ItemCapability.CRIT_DAMAGE, true),
    SWIFT("swift", "Swift", "Eile", ItemCapability.SPEED, true),
    /** The calling ability recharges faster; no stat. */
    ECHO("echo", "Echo", "Echo", null, true),
    /** A little of the damage dealt comes back as health; no stat. */
    LEECH("leech", "Leech", "Zehrung", null, true);

    private final String id;
    private final String display;
    private final String german;
    private final ItemCapability stat;
    private final boolean percent;

    DeepTrait(String id, String display, String german, ItemCapability stat, boolean percent) {
        this.id = id;
        this.display = display;
        this.german = german;
        this.stat = stat;
        this.percent = percent;
    }

    public String id() {
        return id;
    }

    public String display() {
        return display;
    }

    public String german() {
        return german;
    }

    /** The stat this trait adds to, or null for Echo and Leech. */
    public ItemCapability stat() {
        return stat;
    }

    public boolean percent() {
        return percent;
    }

    public static DeepTrait fromId(String id) {
        if (id == null) {
            return null;
        }
        String key = id.trim().toLowerCase(Locale.ROOT);
        for (DeepTrait trait : values()) {
            if (trait.id.equals(key)) {
                return trait;
            }
        }
        return null;
    }
}
