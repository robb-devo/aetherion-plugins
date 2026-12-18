package de.aetherion.items.dungeon;

import de.aetherion.items.manager.EquippedGear;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The dungeon ladder's calculator: what a floor boss asks of the party it is built for, of one a step under and of
 * one a step over, written to {@code target/dungeon-ladder-report.md}. Modelled on BossEngine's
 * {@code CombatCurveReportTest} and using its fight model: 1.6 swings a second, on the boss 55 % of the time, the
 * combo's x1.06, crit chance over 50 % counting half, +67 % boss health for every further player (the dungeon
 * bosses' own party scale).
 *
 * <p>The floor bosses' health is BossEngine's to set ({@code BossCurve}); this test holds the design's values
 * ({@link #DESIGN_HEALTH}) against the design's fight times.
 */
class DungeonLadderReportTest {

    static final double SWINGS = 1.6;
    static final double UPTIME = 0.55;
    static final double COMBO = 1.06;
    /** A dungeon boss gains this much health per further player (BossEngine: deep.DeepArena.PARTY_HEALTH). */
    static final double RAID_HEALTH = 0.67;
    static final int PARTY = 4;

    static final String[] BOSS = {"The Sentinel (Floor 1)", "The Frostbound (Floor 2)", "The Ashen Sovereign (Floor 3)"};
    /**
     * Health solo and target times solo / party of four (seconds). 2026-12-18, Robb's ladder: BossEngine's BossCurve
     * (16,500 / 83,000 / 185,000), about 6 / 7 / 8 minutes alone; Floor 1 is fought in Combat II (step 0 below),
     * Floor 2 in rung 1 (about Combat IV), Floor 3 in rung 2.
     */
    static final double[] DESIGN_HEALTH = {16_500, 83_000, 185_000};
    static final double[] TARGET_SOLO = {360, 420, 480};
    static final double[] TARGET_PARTY = {271, 316, 361};
    /** The health the bosses are built with: the design's, since the party scale is the bosses' own. */
    static final double[] PROPOSED_HEALTH = DESIGN_HEALTH;
    static final double TOLERANCE = 0.30;

    /**
     * What a player brings besides gear (levels, tree points, a pet): half of what CombatCurveReportTest lists for
     * the surface tier that matches the step (entry: T2, rung 1: T3, rung 2: T4, rung 3: T5). Not levelled by the
     * entry line, which only levels gear.
     */
    record Extras(double damage, double health, double defense, double critChance, double critDamage, double bossBonus) {
    }

    static final Extras[] EXTRAS = {
            new Extras(3, 4, 0, 0, 0, 0),
            new Extras(5, 7.5, 2.5, 0, 5, 0.025),
            new Extras(17.5, 15, 5, 1, 11, 0.025),
            new Extras(30.5, 37.5, 5, 4, 21, 0.05),
    };
    /** The Dungeon skill level assumed on each step (its bonus inside a run is the ladder's fifth rule). */
    static final int[] DUNGEON_LEVEL = {5, 15, 25, 35};

    record Fighter(String name, double health, double defense, double damage, double critChance, double critDamage,
                   double bossBonus) {
        double toughness() {
            return (20.0 + health) * (100.0 + defense) / 100.0;
        }
    }

    /** Step 0 is the entry line (no calling: surface gear, levelled), step 1..3 a full set of that rung. */
    static Fighter fighter(int step, DungeonCalling calling) {
        // a rung as Robb's ladder plays it (2026-12-18): Core III in it and half its boosters' worth (+25 %, as
        // CombatCurve's +7 on a surface piece)
        DungeonLadder.Line gear = step == 0 ? combatTwo()
                : DungeonLadder.fullSet(calling, step).times(1.0 + DungeonLadder.coreLift(DungeonLadder.MAX_CORE)).times(1.25);
        Extras extras = EXTRAS[step];
        int level = DUNGEON_LEVEL[step];
        return new Fighter(step == 0 ? "Combat II +7" : calling.display() + " rung " + step,
                gear.health() + extras.health() + level * DungeonLadder.SKILL_HEALTH_PER_LEVEL,
                gear.defense() + extras.defense() + level * DungeonLadder.SKILL_DEFENSE_PER_LEVEL,
                gear.damage() + extras.damage(),
                gear.critChance() + extras.critChance(),
                gear.critDamage() + extras.critDamage(),
                extras.bossBonus());
    }

    /** Step 0 (2026-12-18): a Combat II set and sword with 7 boosters a piece (6 Lapis + 1 Diamond, sword Diamond). */
    static DungeonLadder.Line combatTwo() {
        DungeonLadder.Line sum = DungeonLadder.Line.NONE;
        String[] ids = {"combat_helmet_2", "combat_chestplate_2", "combat_leggings_2", "combat_boots_2", "combat_sword_2"};
        for (int i = 0; i < ids.length; i++) {
            de.aetherion.items.model.ItemStats s = new de.aetherion.items.model.ItemStats();
            if (i == ids.length - 1) {
                s.setDiamondBoosters(7);
            } else {
                s.setLapisBoosters(6);
                s.setDiamondBoosters(1);
            }
            de.aetherion.items.item.CombatCurve.applyTo(s, de.aetherion.items.item.CombatCurve.exactBase(ids[i]));
            sum = sum.plus(new DungeonLadder.Line(s.getDamage(), s.getDefense(), s.getHealth(), s.getAttackSpread(),
                    s.getCritChance(), s.getCritDamage(), 0));
        }
        return sum;
    }

    /** Below the entry line: a Simple set and sword (7 Defense, 10 Damage, 4 % / 38 % crit), no extras. */
    static Fighter simple() {
        return new Fighter("Simple set", 0, 7, 10, 4, 38, 0);
    }

    static double dps(Fighter f) {
        double cc = f.critChance() <= 50 ? f.critChance() : 50 + (f.critChance() - 50) / 2;
        double crit = 1.0 + Math.min(100.0, cc) / 100.0 * f.critDamage() / 100.0;
        return f.damage() * crit * (1.0 + f.bossBonus()) * COMBO * SWINGS * UPTIME;
    }

    static double seconds(double healthSolo, Fighter... party) {
        double health = healthSolo * (1.0 + RAID_HEALTH * (party.length - 1));
        double dps = 0;
        for (Fighter f : party) {
            dps += dps(f);
        }
        return health / dps;
    }

    /** The party of four a floor is built for: one of each of four callings (no Spiritbind), or four entry lines. */
    static Fighter[] party(int step) {
        if (step == 0) {
            Fighter entry = fighter(0, null);
            return new Fighter[]{entry, entry, entry, entry};
        }
        return new Fighter[]{fighter(step, DungeonCalling.BULWARK), fighter(step, DungeonCalling.SHADE),
                fighter(step, DungeonCalling.VANGUARD), fighter(step, DungeonCalling.SANCTUARY)};
    }

    static Fighter solo(int step) {
        return step == 0 ? fighter(0, null) : fighter(step, DungeonCalling.VANGUARD);
    }

    @Test
    void floorBossesTakeAsLongAsDesignedForThePartyTheyAreBuiltFor() throws Exception {
        String text = report();
        Path out = Path.of("target", "dungeon-ladder-report.md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, text, StandardCharsets.UTF_8);
        System.out.println(text);

        for (int boss = 0; boss < BOSS.length; boss++) {
            double solo = seconds(PROPOSED_HEALTH[boss], solo(boss));
            double party = seconds(PROPOSED_HEALTH[boss], party(boss));
            assertTrue(Math.abs(solo / TARGET_SOLO[boss] - 1.0) <= TOLERANCE,
                    BOSS[boss] + " solo " + time(solo) + " against " + time(TARGET_SOLO[boss]));
            assertTrue(Math.abs(party / TARGET_PARTY[boss] - 1.0) <= TOLERANCE,
                    BOSS[boss] + " party " + time(party) + " against " + time(TARGET_PARTY[boss]));
            // The design's own health holds its solo target. Its party target it cannot hold with it: see the report.
            double designSolo = seconds(DESIGN_HEALTH[boss], solo(boss));
            assertTrue(Math.abs(designSolo / TARGET_SOLO[boss] - 1.0) <= TOLERANCE,
                    BOSS[boss] + " solo at the design's health " + time(designSolo));
            // a step under is a wall, a step over a walk
            if (boss > 0) {
                assertTrue(seconds(PROPOSED_HEALTH[boss], solo(boss - 1)) > solo * 1.4, BOSS[boss] + " a step under");
            }
            assertTrue(seconds(PROPOSED_HEALTH[boss], solo(boss + 1)) < solo * 0.75, BOSS[boss] + " a step over");
        }
    }

    static String report() {
        StringBuilder out = new StringBuilder();
        out.append("# The dungeon ladder: calculator report\n\n");
        out.append("Written by `DungeonLadderTest`'s neighbour `DungeonLadderReportTest` from `DungeonLadder`. ")
                .append("Fight model as in BossEngine's `CombatCurveReportTest`: ").append(SWINGS)
                .append(" swings a second, ").append(Math.round(UPTIME * 100)).append(" % uptime, combo x").append(COMBO)
                .append(", +").append(Math.round(RAID_HEALTH * 100)).append(" % boss health per further player. ")
                .append("Weapon tempo by kind and the calling abilities are not in the model.\n\n");

        out.append("## The ladder (full set with its weapon, inside a run)\n\n");
        out.append("| Step | Toughness | Damage | Crit | Outside (60 %): toughness / damage | With Core III: toughness / damage |\n");
        out.append("|---|---|---|---|---|---|\n");
        DungeonLadder.Line entry = DungeonLadder.entryTotal();
        out.append("| Entry line | ").append(n(entry.toughness())).append(" | ").append(n1(entry.damage())).append(" | ")
                .append(n(entry.critChance())).append(" % / ").append(n(entry.critDamage())).append(" % | - | - |\n");
        for (int rung = 1; rung <= DungeonLadder.RUNGS; rung++) {
            for (DungeonCalling calling : DungeonCalling.values()) {
                DungeonLadder.Line set = DungeonLadder.fullSet(calling, rung);
                DungeonLadder.Line outside = set.times(DungeonLadder.OUTSIDE_SHARE);
                DungeonLadder.Line cored = set.times(1.0 + DungeonLadder.coreLift(DungeonLadder.MAX_CORE));
                out.append("| Rung ").append(rung).append(" ").append(calling.display()).append(" | ")
                        .append(n(set.toughness())).append(" | ").append(n1(set.damage())).append(" | ")
                        .append(n1(set.critChance())).append(" % / ").append(n(set.critDamage())).append(" % | ")
                        .append(n(outside.toughness())).append(" / ").append(n1(outside.damage())).append(" | ")
                        .append(n(cored.toughness())).append(" / ").append(n1(cored.damage())).append(" |\n");
            }
        }

        out.append("\n## One piece of each kind (rung 1 / 2 / 3, inside)\n\n");
        out.append("| Piece | Damage | Defense | Health | Attack Spread | Crit Chance | Crit Damage | Speed |\n");
        out.append("|---|---|---|---|---|---|---|---|\n");
        for (EquippedGear.Slot slot : EquippedGear.Slot.values()) {
            DungeonLadder.Line line = DungeonLadder.entry(slot);
            out.append("| Entry line, ").append(slot.name().toLowerCase(Locale.ROOT).replace('_', ' ')).append(" | ")
                    .append(n2(line.damage())).append(" | ").append(n2(line.defense())).append(" | ")
                    .append(n2(line.health())).append(" | ").append(n2(line.attackSpread())).append(" | ")
                    .append(n2(line.critChance())).append(" | ").append(n2(line.critDamage())).append(" | 0 |\n");
        }
        for (DungeonCalling calling : DungeonCalling.values()) {
            for (DungeonPiece piece : DungeonPiece.values()) {
                out.append(row(calling.display() + " " + piece.display().toLowerCase(Locale.ROOT),
                        DungeonLadder.armour(calling, piece, 1), DungeonLadder.armour(calling, piece, 2),
                        DungeonLadder.armour(calling, piece, 3)));
            }
            DungeonWeaponKind kind = calling.weapon();
            out.append(row(kind.display() + " (" + calling.display() + ")", DungeonLadder.weapon(kind, 1),
                    DungeonLadder.weapon(kind, 2), DungeonLadder.weapon(kind, 3)));
        }

        for (int pass = 0; pass < 1; pass++) {
            double[] health = pass == 0 ? PROPOSED_HEALTH : DESIGN_HEALTH;
            out.append("\n## Fight times\n\n");
            out.append("| Boss | Health solo | Built for | Solo: step under / built for / step over | Target | ")
                    .append("Party of 4: step under / built for / step over | Target |\n");
            out.append("|---|---|---|---|---|---|---|\n");
            for (int boss = 0; boss < BOSS.length; boss++) {
                Fighter[] under = boss == 0 ? new Fighter[]{simple(), simple(), simple(), simple()} : party(boss - 1);
                Fighter underSolo = boss == 0 ? simple() : solo(boss - 1);
                double solo = seconds(health[boss], solo(boss));
                double party = seconds(health[boss], party(boss));
                out.append("| ").append(BOSS[boss]).append(" | ").append(n(health[boss])).append(" | ")
                        .append(boss == 0 ? "Combat II +7" : "rung " + boss + " + Core III").append(" | ")
                        .append(time(seconds(health[boss], underSolo))).append(" / **").append(time(solo)).append("** (")
                        .append(signed(solo / TARGET_SOLO[boss])).append(") / ")
                        .append(time(seconds(health[boss], solo(boss + 1)))).append(" | ").append(time(TARGET_SOLO[boss]))
                        .append(" | ").append(time(seconds(health[boss], under))).append(" / **").append(time(party))
                        .append("** (").append(signed(party / TARGET_PARTY[boss])).append(") / ")
                        .append(time(seconds(health[boss], party(boss + 1)))).append(" | ")
                        .append(time(TARGET_PARTY[boss])).append(" |\n");
            }
        }

        out.append("\n## Solo by calling, on the floor the rung is built for \n\n");
        out.append("| Boss | Bulwark | Shade | Vanguard | Sanctuary | Spiritbind |\n|---|---|---|---|---|---|\n");
        for (int boss = 1; boss < BOSS.length; boss++) {
            out.append("| ").append(BOSS[boss]);
            for (DungeonCalling calling : DungeonCalling.values()) {
                out.append(" | ").append(time(seconds(PROPOSED_HEALTH[boss], fighter(boss, calling))));
            }
            out.append(" |\n");
        }

        out.append("\n## Why the party scale is the dungeons' own\n\n");
        out.append("With the surface bosses' +35 % health per further player, four players of the same strength ")
                .append("need 0.51 of the solo time; the design's targets ask for 0.75 of it (4:00 / 3:00, ")
                .append("5:00 / 3:45, 6:30 / 5:00). The dungeon bosses therefore gain +67 % health per further ")
                .append("player (four players: ")
                .append(String.format(Locale.ROOT, "%.4f", (1.0 + RAID_HEALTH * (PARTY - 1)) / PARTY))
                .append(" of the solo time), which holds both targets with the design's health ")
                .append("(6,000 / 14,000 / 32,000).\n");
        return out.toString();
    }

    private static String row(String name, DungeonLadder.Line a, DungeonLadder.Line b, DungeonLadder.Line c) {
        return "| " + name + " | " + three(a.damage(), b.damage(), c.damage()) + " | "
                + three(a.defense(), b.defense(), c.defense()) + " | " + three(a.health(), b.health(), c.health()) + " | "
                + three(a.attackSpread(), b.attackSpread(), c.attackSpread()) + " | "
                + three(a.critChance(), b.critChance(), c.critChance()) + " | "
                + three(a.critDamage(), b.critDamage(), c.critDamage()) + " | " + three(a.speed(), b.speed(), c.speed())
                + " |\n";
    }

    private static String three(double a, double b, double c) {
        return a == 0 && b == 0 && c == 0 ? "-" : n2(a) + " / " + n2(b) + " / " + n2(c);
    }

    private static String n(double value) {
        return String.format(Locale.ROOT, "%,.0f", value);
    }

    private static String n1(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String n2(double value) {
        return value == Math.rint(value) ? String.format(Locale.ROOT, "%.0f", value) : String.format(Locale.ROOT, "%.2f", value);
    }

    private static String signed(double ratio) {
        return String.format(Locale.ROOT, "%+.0f %%", (ratio - 1.0) * 100.0);
    }

    static String time(double seconds) {
        long s = Math.round(seconds);
        return s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60);
    }
}
