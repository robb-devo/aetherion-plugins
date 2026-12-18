package de.aetherion.dungeons.run.mob;

import de.aetherion.dungeons.config.Tune;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The room monsters' calculator (2026-12-18, Robb's bar after the deepgear round: Floor 1 doable with T1/T2 boss
 * weapons, a solid combat set with a few boosters and an ok pet, not a cakewalk; Floor 2 a real step up; Floor 3
 * where dungeon gear counts). Writes {@code target/room-curve-report.md}: hits a build needs per kind, blows of a
 * kind it survives. Builds are BossEngine's {@code CombatCurveReportTest} rows "+7" (half boosters), Dungeon skill
 * levels 5 / 15 / 25 / 35 at +0.5 Defense and Health each (DungeonLadder); no caps, no debuffs.
 */
class RoomCurveReportTest {

    private static final FloorTable TABLE = new FloorTable(Tune.defaults(RoomCurveReportTest.class.getClassLoader()).floors());

    /** max HP (base 20 in), Defense, Damage, crit chance %, crit damage %. */
    record Build(String name, double health, double defense, double damage, double critChance, double critDamage,
                 int dungeonLevel) {
        double perHit() {
            return damage * (1.0 + Math.min(100, critChance) / 100.0 * critDamage / 100.0);
        }

        double hp() {
            return health + dungeonLevel * 0.5;
        }

        double def() {
            return defense + dungeonLevel * 0.5;
        }
    }

    static final Build[] BUILDS = {
            new Build("Combat I +7", 66, 23, 23, 9, 67, 5),
            new Build("Combat II +7", 103, 39, 39, 12, 82, 5),
            new Build("Combat III +7", 161, 68, 67, 16, 114, 15),
            new Build("Combat IV +7", 227, 112, 108, 22, 152, 25),
            new Build("Combat V +7", 290, 178, 168, 29, 196, 35),
    };

    static double hits(MonsterKind kind, Build b) {
        return kind.health() / b.perHit();
    }

    static double blows(FloorSpec floor, MonsterKind kind, Build b) {
        double taken = MobHits.taken(floor.stepToughness(), kind.blows(), 1.0, b.def(), b.hp(), TABLE.leastHitShare);
        return b.hp() / taken;
    }

    @Test
    void roomsSitOnRobbsLadder() throws Exception {
        StringBuilder out = new StringBuilder("# Room monsters: calculator report\n\n")
                .append("Hits to kill (avg crit, no combo) / plain blows survived. Builds from CombatCurveReportTest (+7), ")
                .append("Dungeon skill +0.5 Def/HP per level. Solo health; +")
                .append(Math.round(TABLE.partyHealthPerExtra * 100)).append(" % per further player.\n");
        for (int f = 1; f <= 3; f++) {
            FloorSpec floor = TABLE.floor(f);
            out.append("\n## Floor ").append(f).append(" (").append(floor.name()).append(", step ")
                    .append(String.format(Locale.ROOT, "%.0f", floor.stepToughness())).append(")\n\n| kind | health |");
            for (Build b : BUILDS) {
                out.append(' ').append(b.name()).append(" |");
            }
            out.append("\n|---|---|").append("---|".repeat(BUILDS.length)).append('\n');
            for (MonsterKind kind : floor.monsters().values()) {
                out.append("| ").append(kind.name()).append(" (").append(kind.role().name().toLowerCase(Locale.ROOT))
                        .append(") | ").append(String.format(Locale.ROOT, "%.0f", kind.health())).append(" |");
                for (Build b : BUILDS) {
                    out.append(String.format(Locale.ROOT, " %.1f / %.1f |", hits(kind, b), blows(floor, kind, b)));
                }
                out.append('\n');
            }
        }
        Path file = Path.of("target", "room-curve-report.md");
        Files.createDirectories(file.getParent());
        Files.writeString(file, out.toString(), StandardCharsets.UTF_8);
        System.out.println(out);

        Build t2 = BUILDS[1];
        Build t3 = BUILDS[2];
        Build t4 = BUILDS[3];
        MonsterKind f1Grunt = TABLE.floor(1).monsters().get("f1_shackled");
        MonsterKind f1Brute = TABLE.floor(1).monsters().get("f1_turnkey");
        MonsterKind f2Grunt = TABLE.floor(2).monsters().get("f2_watchman");
        MonsterKind f3Grunt = TABLE.floor(3).monsters().get("f3_courtier");
        // Floor 1 with a solid T2 build: doable (a grunt in a few hits, a dozen grunt blows), not a cakewalk
        assertTrue(hits(f1Grunt, t2) >= 2.5 && hits(f1Grunt, t2) <= 5, "F1 grunt hits " + hits(f1Grunt, t2));
        assertTrue(blows(TABLE.floor(1), f1Grunt, t2) >= 8 && blows(TABLE.floor(1), f1Grunt, t2) <= 14);
        assertTrue(blows(TABLE.floor(1), f1Brute, t2) >= 4 && blows(TABLE.floor(1), f1Brute, t2) <= 8);
        // Floor 2 is a real step up for the same build, and fair again a tier further
        assertTrue(blows(TABLE.floor(2), f2Grunt, t2) <= 0.6 * blows(TABLE.floor(1), f1Grunt, t2));
        assertTrue(blows(TABLE.floor(2), f2Grunt, t3) >= 8);
        // Floor 3 hurts a T3 build; a T4 build (or dungeon gear) stands in it
        assertTrue(blows(TABLE.floor(3), f3Grunt, t3) <= 7);
        assertTrue(blows(TABLE.floor(3), f3Grunt, t4) >= 8);
        assertTrue(hits(f3Grunt, t3) >= 7, "F3 grunt hits for T3 " + hits(f3Grunt, t3));
    }
}
