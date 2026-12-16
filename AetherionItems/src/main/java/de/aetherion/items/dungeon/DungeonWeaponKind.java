package de.aetherion.items.dungeon;

import org.bukkit.Material;

import java.util.Locale;

/** The five weapon kinds of the Deep, one made for each calling (same order as {@link DungeonCalling}). */
public enum DungeonWeaponKind {
    MAUL("maul", "Maul", 2840),
    BOW("bow", "Bow", 2820),
    SWORD("sword", "Sword", 2810),
    STAFF("staff", "Staff", 2850),
    WAND("wand", "Wand", 2830);

    private final String id;
    private final String display;
    private final int modelBase;

    DungeonWeaponKind(String id, String display, int modelBase) {
        this.id = id;
        this.display = display;
        this.modelBase = modelBase;
    }

    public String id() {
        return id;
    }

    public String display() {
        return display;
    }

    public String itemId(int rung) {
        return "deep_" + id + "_" + DungeonLadder.rung(rung);
    }

    /** The calling this kind is made for. */
    public DungeonCalling calling() {
        return DungeonCalling.values()[ordinal()];
    }

    public Material material(int rung) {
        boolean top = DungeonLadder.rung(rung) >= 3;
        return switch (this) {
            case MAUL -> top ? Material.NETHERITE_AXE : Material.IRON_AXE;
            case SWORD -> top ? Material.NETHERITE_SWORD : Material.IRON_SWORD;
            case BOW -> Material.BOW;
            case STAFF, WAND -> Material.BLAZE_ROD;
        };
    }

    /** Custom model number: the kind's row plus the rung, as the old tiers did. */
    public int model(int rung) {
        return modelBase + DungeonLadder.rung(rung);
    }

    public static DungeonWeaponKind fromId(String id) {
        if (id == null) {
            return null;
        }
        String key = id.trim().toLowerCase(Locale.ROOT);
        for (DungeonWeaponKind kind : values()) {
            if (kind.id.equals(key)) {
                return kind;
            }
        }
        return null;
    }
}
