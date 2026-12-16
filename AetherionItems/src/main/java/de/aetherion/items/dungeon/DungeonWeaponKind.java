package de.aetherion.items.dungeon;

import org.bukkit.Material;

import java.util.Locale;

/** The five weapon kinds of the Deep, one made for each calling (same order as {@link DungeonCalling}). */
public enum DungeonWeaponKind {
    MAUL("maul", "Maul"),
    BOW("bow", "Bow"),
    SWORD("sword", "Sword"),
    STAFF("staff", "Staff"),
    WAND("wand", "Wand");

    /** First custom model number of the weapons: three a kind, then the signature weapons from 10575. */
    public static final int MODEL_BASE = 10560;

    private final String id;
    private final String display;

    DungeonWeaponKind(String id, String display) {
        this.id = id;
        this.display = display;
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

    /** Custom model number: three a kind, one a rung. */
    public int model(int rung) {
        return MODEL_BASE + ordinal() * 3 + DungeonLadder.rung(rung) - 1;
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
