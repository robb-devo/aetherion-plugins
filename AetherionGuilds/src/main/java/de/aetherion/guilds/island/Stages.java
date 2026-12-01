package de.aetherion.guilds.island;

import de.aetherion.guilds.structure.StructureType;

import java.util.List;

/**
 * The stage ladder of a personal island (the Hub board). Stage 0 is the tour: Hub, hut, quarry, belt, a
 * hand-pressed Compressed Cobble, the Mill, the Dock and the first ship. Every stage after that is reached by
 * shipping that stage's phase contract at the Dock; the Hub tier and the Island Tier follow the stage on their
 * own (no coin upgrade for either on a personal island).
 *
 * <ul>
 *   <li><b>0 First Shift</b>: Mill, Splitter, Dock. Quarries Lv1 (16 a minute; the tour pays the first machines).</li>
 *   <li><b>1 Workyard</b>: the parts of a second quarry (the owner crafts it), quarries up to Lv3, the Storage Loft.</li>
 *   <li><b>2 Foreman's Hall</b>: Forge, Sorter, quarries up to Lv5, the Warehouse.</li>
 *   <li><b>3 Grand Hub</b>: every Mill and Forge twice as fast, quarries up to Lv7, the broker's endless orders pay
 *   prizes. Land is for sale on every stage.</li>
 * </ul>
 */
public final class Stages {

    public static final int MAX = 3;

    private Stages() {
    }

    public static int clamp(int stage) {
        return Math.max(0, Math.min(MAX, stage));
    }

    public static String name(int stage) {
        return switch (clamp(stage)) {
            case 1 -> "Workyard"; // was "Werkhof" until 2026-12-01: a German word that meant nothing to English players
            case 2 -> "Foreman's Hall";
            case 3 -> "Grand Hub";
            default -> "First Shift";
        };
    }

    /** "Stage 1 · Workyard" */
    public static String label(int stage) {
        return label(stage, false);
    }

    /** The same for the player's language: "Stufe 1 · Workyard" (the stage's name is a name and stays). */
    public static String label(int stage, boolean german) {
        return (german ? "Stufe " : "Stage ") + clamp(stage) + " · " + name(stage);
    }

    /** The Hub's tier at this stage (Hub, Foreman's Hall, Grand Hub). */
    public static int hubLevel(int stage) {
        return Math.max(1, Math.min(3, clamp(stage)));
    }

    /** The Island Tier at this stage (build radius, belt cap, extra machines). */
    public static int islandTier(int stage) {
        return switch (clamp(stage)) {
            case 1 -> 2;
            case 2 -> 3;
            case 3 -> 5;
            default -> 1;
        };
    }

    /** Highest quarry level allowed at this stage. */
    public static int quarryCap(int stage) {
        return switch (clamp(stage)) {
            case 1 -> 3;
            case 2 -> 5;
            case 3 -> 7;
            default -> 1;
        };
    }

    /** The stage a building's tier needs on a personal island (0 = always). */
    public static int upgradeStage(StructureType type, int toLevel) {
        return switch (type) {
            case STORAGE_HUT -> toLevel >= 3 ? 2 : 1;
            case MILL -> 1;
            case FORGE -> 3;
            default -> 0;
        };
    }

    /** Land is for sale on every stage since 2026-11-29 (each parcel dearer than the last, see LandService.price). */
    public static boolean landOpen(int stage) {
        return true;
    }

    /** What reaching this stage opens, for the Hub board (its menus are English). */
    public static List<String> perks(int stage) {
        return perks(stage, false);
    }

    /** What reaching this stage opens, in the player's language: the stage-up card. */
    public static List<String> perks(int stage, boolean german) {
        if (german) {
            // as Corin says it: the Mill is the Mühle, the other names stay as the menus show them
            return switch (clamp(stage)) {
                case 1 -> List.of("§7Die Teile für einen §fzweiten Steinbruch §8(du baust ihn)",
                        "§7Steinbrüche bis §fLv3§7, Ausbau zum §fStorage Loft",
                        "§7Island Tier §f2 §8(mehr Bänder, +1 Maschine)");
                case 2 -> List.of("§7Schaltet §fForge §7und §fSorter §7frei", "§7Steinbrüche bis §fLv5§7, Ausbau zum §fWarehouse",
                        "§7Island Tier §f3");
                case 3 -> List.of("§7Jede Mühle und Forge läuft §fdoppelt §7so schnell",
                        "§7Steinbrüche bis §fLv7§7, die §fBellows Forge", "§7Endlose Makler-Aufträge mit §dPreisen",
                        "§7Island Tier §f5");
                default -> List.of("§7Mühle, Splitter und Dock", "§7Die Tour bezahlt deine ersten Maschinen");
            };
        }
        return switch (clamp(stage)) {
            case 1 -> List.of("§7The parts of a §fsecond quarry §8(you build it)",
                    "§7Quarries up to §fLv3§7, the §fStorage Loft", "§7Island Tier §f2 §8(more belts, +1 machine)");
            case 2 -> List.of("§7Unlocks the §fForge §7and the §fSorter", "§7Quarries up to §fLv5§7, the §fWarehouse",
                    "§7Island Tier §f3");
            case 3 -> List.of("§7Every Mill and Forge runs §f2× §7as fast", "§7Quarries up to §fLv7§7, the §fBellows Forge",
                    "§7Endless broker orders with §dprizes", "§7Island Tier §f5");
            default -> List.of("§7Mill, Splitter and Dock", "§7The tour pays your first machines");
        };
    }
}
