package de.aetherion.items.dungeon;

import de.aetherion.items.item.ItemLore;

import java.util.List;

/**
 * The callings' numbers, all of them, and the sentences that tell them (docs/dungeons/DESIGN.md 3). Behaviour is in
 * {@link CallingAbilities}; nothing there holds a number of its own.
 *
 * <p>The chestplate decides the calling, every further piece of the same calling raises its rank (1-4). The passive
 * is whole from rank 1. The rank scales how strong the ability is ({@link #strength}), never its cooldown, its
 * reach or how long it lasts.
 */
public final class Callings {

    public static final int MAX_RANK = 4;
    /** Ability strength at rank 1, 2, 3, 4. */
    private static final double[] RANK_STRENGTH = {0.50, 0.70, 0.85, 1.00};

    /** The hotbar slot (0-8) the sigil holds during a run: the ninth. */
    public static final int SIGIL_SLOT = 8;
    /** How far "near" and "the party" reach where the design does not give a number of its own. */
    public static final double NEAR = 10.0;

    // Bulwark: hold the line
    public static final double BULWARK_FRONT_REDUCTION = 0.12;
    public static final int STAND_FAST_COOLDOWN = 24;
    public static final int STAND_FAST_SECONDS = 4;
    public static final double STAND_FAST_REDUCTION = 0.55;
    public static final double STAND_FAST_BEHIND = 5.0;
    public static final double STAND_FAST_TAUNT = 8.0;

    // Shade: kill what matters
    public static final double SHADE_BEHIND_BONUS = 0.30;
    public static final int SLIP_COOLDOWN = 14;
    public static final double SLIP_DASH = 7.0;
    public static final double SLIP_UNSEEN_SECONDS = 2.5;
    public static final double SLIP_CRIT_FACTOR = 1.5;
    /** The sure crit waits this long for a hit before it is gone. */
    public static final int SLIP_CRIT_WINDOW_SECONDS = 6;

    // Vanguard: carve the room
    public static final int VANGUARD_CLEAVE_EVERY = 3;
    public static final double VANGUARD_CLEAVE_SHARE = 0.60;
    public static final double VANGUARD_CLEAVE_RADIUS = 3.0;
    public static final int WARCRY_COOLDOWN = 22;
    public static final int WARCRY_SECONDS = 6;
    public static final double WARCRY_BONUS = 0.20;
    public static final double WARCRY_RADIUS = 10.0;
    /** A staggered monster stands still this long (ticks). */
    public static final int WARCRY_STAGGER_TICKS = 12;

    // Sanctuary: keep them standing
    public static final double SANCTUARY_HEAL_SHARE = 0.04;
    public static final int MEND_COOLDOWN = 18;
    public static final int MEND_SECONDS = 5;
    /** The ring is 5 blocks wide. */
    public static final double MEND_RADIUS = 2.5;
    public static final double MEND_HEAL_PER_SECOND = 0.06;
    /** Seconds a Sanctuary needs to raise a fallen ally, and what everyone else needs. The run reads these. */
    public static final int SANCTUARY_RAISE_SECONDS = 3;
    public static final int RAISE_SECONDS = 6;

    // Spiritbind: bend the fight
    public static final double WISP_BONUS = 0.05;
    public static final int WISP_SECONDS = 8;
    public static final int WISP_MAX = 3;
    public static final int TOTEM_COOLDOWN = 26;
    public static final int TOTEM_SECONDS = 8;
    public static final double TOTEM_RADIUS = 6.0;
    public static final double TOTEM_SLOW = 0.30;
    public static final double TOTEM_VULNERABLE = 0.15;
    /** The totem's pack model on {@code minecraft:turtle_scute}. */
    public static final int TOTEM_MODEL = 9167;

    private Callings() {
    }

    /** How strong the ability is at a rank: 50 / 70 / 85 / 100 %. */
    public static double strength(int rank) {
        return RANK_STRENGTH[Math.max(1, Math.min(MAX_RANK, rank)) - 1];
    }

    public static int cooldownSeconds(DungeonCalling calling) {
        return switch (calling) {
            case BULWARK -> STAND_FAST_COOLDOWN;
            case SHADE -> SLIP_COOLDOWN;
            case VANGUARD -> WARCRY_COOLDOWN;
            case SANCTUARY -> MEND_COOLDOWN;
            case SPIRITBIND -> TOTEM_COOLDOWN;
        };
    }

    public static String ability(DungeonCalling calling, boolean german) {
        return switch (calling) {
            case BULWARK -> german ? "Standhalten" : "Stand Fast";
            case SHADE -> german ? "Entgleiten" : "Slip";
            case VANGUARD -> german ? "Kriegsschrei" : "Warcry";
            case SANCTUARY -> german ? "Heilkreis" : "Mend";
            case SPIRITBIND -> "Totem";
        };
    }

    /** The calling's name for a line of the interface (tooltips translate through the language file). */
    public static String name(DungeonCalling calling, boolean german) {
        if (!german) {
            return calling.display();
        }
        return switch (calling) {
            case BULWARK -> "Bollwerk";
            case SHADE -> "Schatten";
            case VANGUARD -> "Vorhut";
            case SANCTUARY -> "Zuflucht";
            case SPIRITBIND -> "Geistbund";
        };
    }

    /**
     * What the calling does, as tooltip lines in English (German: the patterns in {@code lang/de.yml}). The first
     * line is the passive, the rest the ability.
     */
    public static List<String> tooltip(DungeonCalling calling) {
        return switch (calling) {
            case BULWARK -> List.of(
                    "§7Passive: blows from the front hurt " + pct(BULWARK_FRONT_REDUCTION) + "% less.",
                    "§7Stand Fast (" + STAND_FAST_COOLDOWN + "s): a wall of shields for " + STAND_FAST_SECONDS + "s.",
                    "§7You and allies behind you take " + pct(STAND_FAST_REDUCTION) + "% less.",
                    "§7Monsters within " + num(STAND_FAST_TAUNT) + " blocks turn on you.");
            case SHADE -> List.of(
                    "§7Passive: +" + pct(SHADE_BEHIND_BONUS) + "% damage from behind.",
                    "§7Slip (" + SLIP_COOLDOWN + "s): dash " + num(SLIP_DASH) + " blocks, unseen for "
                            + num(SLIP_UNSEEN_SECONDS) + "s.",
                    "§7Your next hit is a sure crit x" + num(SLIP_CRIT_FACTOR) + ".");
            case VANGUARD -> List.of(
                    "§7Passive: every " + nth(VANGUARD_CLEAVE_EVERY) + " hit cleaves (" + pct(VANGUARD_CLEAVE_SHARE)
                            + "% within " + num(VANGUARD_CLEAVE_RADIUS) + ").",
                    "§7Warcry (" + WARCRY_COOLDOWN + "s): " + WARCRY_SECONDS + "s of +" + pct(WARCRY_BONUS)
                            + "% damage for the party.",
                    "§7Your hits stagger while it lasts.");
            case SANCTUARY -> List.of(
                    "§7Passive: " + pct(SANCTUARY_HEAL_SHARE) + "% of damage heals the weakest ally.",
                    "§7Mend (" + MEND_COOLDOWN + "s): a ring of light for " + MEND_SECONDS + "s.",
                    "§7All in it heal " + pct(MEND_HEAL_PER_SECOND) + "% of max health a second.",
                    "§7You raise the fallen in " + SANCTUARY_RAISE_SECONDS + "s instead of " + RAISE_SECONDS + "s.");
            case SPIRITBIND -> List.of(
                    "§7Passive: a kill gives +" + pct(WISP_BONUS) + "% damage for " + WISP_SECONDS + "s (x"
                            + WISP_MAX + ").",
                    "§7Totem (" + TOTEM_COOLDOWN + "s): stands " + TOTEM_SECONDS + "s, reaches "
                            + num(TOTEM_RADIUS) + " blocks.",
                    "§7Enemies are slowed " + pct(TOTEM_SLOW) + "% and take " + pct(TOTEM_VULNERABLE) + "% more.");
        };
    }

    /** One line for every piece: what the rank does. */
    public static String rankLine() {
        return "§8Rank by pieces worn: " + pct(RANK_STRENGTH[0]) + "/" + pct(RANK_STRENGTH[1]) + "/"
                + pct(RANK_STRENGTH[2]) + "/" + pct(RANK_STRENGTH[3]) + "% ability.";
    }

    private static String nth(int n) {
        return n + (n % 10 == 1 && n != 11 ? "st" : n % 10 == 2 && n != 12 ? "nd" : n % 10 == 3 && n != 13 ? "rd" : "th");
    }

    static String pct(double share) {
        return ItemLore.formatStat(share * 100.0);
    }

    static String num(double value) {
        return ItemLore.formatStat(value);
    }
}
