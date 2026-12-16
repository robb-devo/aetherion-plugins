package de.aetherion.items.dungeon;

import org.bukkit.Color;
import org.bukkit.Material;

import java.util.Locale;

/**
 * The five callings of the Deep. A calling is worn: the chestplate decides it, every further piece of the same
 * calling raises its rank. This enum holds only what a calling <i>is</i> (id, colour, cloth, model numbers); what it
 * does is in {@link Callings}, how strong its gear is in {@link DungeonLadder}.
 */
public enum DungeonCalling {
    BULWARK("bulwark", "Bulwark", "§b", Color.fromRGB(72, 88, 108)),
    SHADE("shade", "Shade", "§5", Color.fromRGB(28, 12, 42)),
    VANGUARD("vanguard", "Vanguard", "§c", Color.fromRGB(148, 42, 38)),
    SANCTUARY("sanctuary", "Sanctuary", "§e", Color.fromRGB(236, 214, 128)),
    SPIRITBIND("spiritbind", "Spiritbind", "§3", Color.fromRGB(28, 118, 112));

    /** First custom model number of rung 1; a calling takes ten numbers, a piece one. */
    private static final int MODEL_BASE = 2710;
    /** Rung 2 and 3 sit 80 and 120 above rung 1, as the old tiers did. */
    private static final int[] MODEL_RUNG_OFFSET = {0, 80, 120};
    /**
     * Shade's rung 2 would land on 2801-2804, which the leather farming set wears. It moved to a free row; the
     * numbers the old scheme gave it stay unused.
     */
    private static final int SHADE_RUNG_2_BASE = 2880;

    private final String id;
    private final String display;
    private final String color;
    private final Color leather;

    DungeonCalling(String id, String display, String color, Color leather) {
        this.id = id;
        this.display = display;
        this.color = color;
        this.leather = leather;
    }

    public String id() {
        return id;
    }

    /** The calling's name as the player reads it: Bulwark, Shade, Vanguard, Sanctuary, Spiritbind. */
    public String display() {
        return display;
    }

    public String color() {
        return color;
    }

    public boolean usesLeather() {
        return this == SHADE || this == SPIRITBIND;
    }

    public Color leatherColor() {
        return usesLeather() ? leather : null;
    }

    public Material material(DungeonPiece piece) {
        return switch (this) {
            case BULWARK -> piece.iron();
            case VANGUARD -> piece.chainmail();
            case SANCTUARY -> piece.gold();
            case SHADE, SPIRITBIND -> piece.leather();
        };
    }

    /** The weapon kind made for this calling. */
    public DungeonWeaponKind weapon() {
        return switch (this) {
            case BULWARK -> DungeonWeaponKind.MAUL;
            case SHADE -> DungeonWeaponKind.BOW;
            case VANGUARD -> DungeonWeaponKind.SWORD;
            case SANCTUARY -> DungeonWeaponKind.STAFF;
            case SPIRITBIND -> DungeonWeaponKind.WAND;
        };
    }

    public String itemId(DungeonPiece piece, int rung) {
        return "deep_" + id + "_" + piece.id() + "_" + DungeonLadder.rung(rung);
    }

    public String sigilId() {
        return "deep_sigil_" + id;
    }

    /** Custom model number of an armour piece. */
    public int model(DungeonPiece piece, int rung) {
        int r = DungeonLadder.rung(rung);
        if (this == SHADE && r == 2) {
            return SHADE_RUNG_2_BASE + piece.ordinal() + 1;
        }
        return MODEL_BASE + ordinal() * 10 + piece.ordinal() + 1 + MODEL_RUNG_OFFSET[r - 1];
    }

    public static DungeonCalling fromId(String id) {
        if (id == null) {
            return null;
        }
        String key = id.trim().toLowerCase(Locale.ROOT);
        for (DungeonCalling calling : values()) {
            if (calling.id.equals(key)) {
                return calling;
            }
        }
        return null;
    }
}
