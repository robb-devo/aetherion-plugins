package de.aetherion.dungeons.run.mob;

import de.aetherion.dungeons.config.Tune;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The room monsters' calculator (2026-12-18, Robb's ladder after the deepgear round: Floor 1 asks for at least a
 * Combat II-III set with boosters, a T1 boss weapon and a decent pet; Floor 2 for Combat IV-V with boosters, good
 * skills and pet; Floor 3 for more than Combat V: the Deep's own Floor 2 gear with Cores and boosters, a high Dungeon
 * level, a really good pet). Writes {@code target/room-curve-report.md}: hits a build needs per kind, blows of a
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
            new Build("Combat V +14", 346, 178, 190, 29, 196, 35),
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

        FloorSpec f1 = TABLE.floor(1);
        FloorSpec f2 = TABLE.floor(2);
        FloorSpec f3 = TABLE.floor(3);
        MonsterKind g1 = f1.monsters().get("f1_shackled");
        MonsterKind b1 = f1.monsters().get("f1_turnkey");
        MonsterKind g2 = f2.monsters().get("f2_watchman");
        MonsterKind g3 = f3.monsters().get("f3_courtier");
        // the build a floor asks for: a grunt in about 4 hits, about 8 of its blows stood; a tier under: a wall
        assertBand("F1 Combat II +7", hits(g1, BUILDS[1]), blows(f1, g1, BUILDS[1]), 3, 5, 7, 10);
        assertTrue(blows(f1, b1, BUILDS[1]) >= 3.5 && blows(f1, b1, BUILDS[1]) <= 6, "F1 brute " + blows(f1, b1, BUILDS[1]));
        assertTrue(blows(f1, g1, BUILDS[0]) <= 5, "F1 Combat I +7 " + blows(f1, g1, BUILDS[0]));
        assertBand("F2 Combat IV +7", hits(g2, BUILDS[3]), blows(f2, g2, BUILDS[3]), 3, 5, 7, 10);
        assertTrue(blows(f2, g2, BUILDS[2]) <= 5, "F2 Combat III +7 " + blows(f2, g2, BUILDS[2]));
        // Floor 3 asks for more than Combat V: even fully boosted it is hard, the Deep's own gear carries it
        assertBand("F3 Combat V +14", hits(g3, BUILDS[5]), blows(f3, g3, BUILDS[5]), 4, 6.5, 5, 7);
        assertTrue(blows(f3, g3, BUILDS[3]) <= 4, "F3 Combat IV +7 " + blows(f3, g3, BUILDS[3]));
    }

    private static void assertBand(String what, double hits, double blows, double hitsMin, double hitsMax,
                                   double blowsMin, double blowsMax) {
        assertTrue(hits >= hitsMin && hits <= hitsMax, what + ": grunt hits " + hits);
        assertTrue(blows >= blowsMin && blows <= blowsMax, what + ": grunt blows stood " + blows);
    }
}
