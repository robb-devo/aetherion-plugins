package de.aetherion.dungeons.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.run.feature.Oath;
import de.aetherion.dungeons.run.loot.LootTables;
import de.aetherion.dungeons.run.mob.FloorSpec;
import de.aetherion.dungeons.run.mob.FloorTable;
import de.aetherion.dungeons.run.mob.MobHits;
import de.aetherion.dungeons.run.mob.MonsterKind;
import de.aetherion.dungeons.run.mob.move.Moves;
import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.RoomClass;
import de.aetherion.dungeons.run.pool.RoomDef;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** The tables in the jar (config.yml, floors.yml, loot.yml) and the rules that read them. */
class RulesTest {

    private static final Tune TUNE = Tune.defaults(RulesTest.class.getClassLoader());
    private static final FloorTable TABLE = new FloorTable(TUNE.floors());

    @Test
    void floorsHaveTheirEighteenKindsAndEveryMoveIsBuilt() {
        assertTrue(TABLE.problems().isEmpty(), TABLE.problems().toString());
        Set<String> kinds = new HashSet<>();
        Set<String> used = new HashSet<>();
        for (int floor = 1; floor <= 3; floor++) {
            FloorSpec spec = TABLE.floor(floor);
            assertNotNull(spec, "floor " + floor);
            assertEquals(6, spec.monsters().size(), "floor " + floor);
            assertNotNull(spec.warden(), "floor " + floor + " has a room Warden");
            assertFalse(spec.boss().isBlank());
            assertTrue(spec.stepToughness() > 0);
            Set<MonsterKind.Role> roles = new HashSet<>();
            for (MonsterKind kind : spec.monsters().values()) {
                assertTrue(kind.id().startsWith("f" + floor + "_"), kind.id());
                assertEquals("mob_" + kind.id(), kind.body());
                assertFalse(kind.moves().isEmpty(), kind.id() + " has a move");
                assertTrue(kind.warden() ? kind.moves().size() >= 2 && kind.moves().size() <= 3
                        : kind.moves().size() == 1, kind.id());
                for (String move : kind.moves()) {
                    assertNotNull(Moves.of(move), kind.id() + ": the move " + move + " is not built");
                    assertNotNull(TABLE.move(move), move);
                    used.add(move);
                }
                kinds.add(kind.id());
                roles.add(kind.role());
            }
            assertEquals(Set.of(MonsterKind.Role.values()), roles, "floor " + floor + " has every role");
            for (RoomClass cls : List.of(RoomClass.SMALL, RoomClass.MEDIUM, RoomClass.LARGE, RoomClass.HUGE,
                    RoomClass.WARDEN)) {
                assertTrue(spec.count(cls) > 0, "floor " + floor + " " + cls + " has waves");
            }
            boolean wardenInHall = false;
            for (Map<String, Integer> wave : spec.waves(RoomClass.WARDEN)) {
                wardenInHall |= wave.containsKey(spec.warden().id());
            }
            assertTrue(wardenInHall, "floor " + floor + ": the Warden stands in the Warden's hall");
            assertFalse(TABLE.german(spec.name()).isBlank());
        }
        assertEquals(18, kinds.size());
        assertEquals(Moves.ids(), used, "every built move is used by a kind");
        assertEquals(Moves.ids(), TABLE.moves().keySet(), "every built move has its numbers");
    }

    @Test
    void everyNameAPlayerReadsHasItsGerman() {
        for (FloorSpec spec : TABLE.floors().values()) {
            for (String name : List.of(spec.name(), spec.bossName(), spec.wardenName())) {
                assertFalse(TABLE.german(name).equals(name), name + " has no German");
            }
            for (MonsterKind kind : spec.monsters().values()) {
                assertFalse(TABLE.german(kind.name()).equals(kind.name()), kind.name() + " has no German");
            }
        }
        FloorPool pool = Pools.real("floor1", false);
        for (RoomDef room : pool.rooms.values()) {
            assertFalse(TABLE.german(room.title).equals(room.title), "room title '" + room.title + "' has no German");
        }
        assertFalse(TABLE.german("War Banner").equals("War Banner"));
    }

    @Test
    void aBlowTakesItsShareOfTheStepAndDefenseSoftensIt() {
        FloorSpec one = TABLE.floor(1);
        MonsterKind grunt = one.monsters().get("f1_shackled");
        // on the step (no Defense counted twice): blows to kill = blows
        double hit = MobHits.taken(one.stepToughness(), grunt.blows(), 1.0, 0.0, 20.0, TABLE.leastHitShare);
        assertEquals(one.stepToughness() / grunt.blows(), hit, 1e-9);
        assertEquals(hit / 2.0, MobHits.taken(one.stepToughness(), grunt.blows(), 1.0, 100.0, 20.0,
                TABLE.leastHitShare), 1e-9);
        assertEquals(hit * 1.4, MobHits.taken(one.stepToughness(), grunt.blows(), 1.4, 0.0, 20.0,
                TABLE.leastHitShare), 1e-9);
        // never nothing
        assertEquals(40.0, MobHits.taken(1.0, 100.0, 1.0, 10_000.0, 2000.0, 0.02), 1e-9);
        assertEquals(0.0, MobHits.taken(90.0, 9.0, 0.0, 0.0, 20.0, 0.02));
        // deeper floors hit harder at the same Defense, the Warden harder than a grunt
        assertTrue(TABLE.floor(2).stepToughness() > one.stepToughness());
        assertTrue(TABLE.floor(3).stepToughness() > TABLE.floor(2).stepToughness());
        assertTrue(one.warden().blows() < grunt.blows());
        assertEquals(0.35, TABLE.partyHealthPerExtra, 1e-9);
    }

    @Test
    void theGradeFollowsClockDeathsSecretsAndBranches() {
        Grade.Rules rules = Grade.Rules.of(TUNE.section("grade"));
        assertEquals(Grade.S, Grade.of(new Grade.Tally(700, 720, 0, 2, 2, 2, 2), rules));
        assertEquals(Grade.S, Grade.of(new Grade.Tally(720, 720, 0, 0, 0, 0, 0), rules));
        assertEquals(Grade.A, Grade.of(new Grade.Tally(721, 720, 0, 2, 2, 2, 2), rules));
        assertEquals(Grade.A, Grade.of(new Grade.Tally(600, 720, 1, 2, 2, 2, 2), rules));
        assertEquals(Grade.B, Grade.of(new Grade.Tally(600, 720, 1, 1, 2, 1, 2), rules));
        assertEquals(Grade.C, Grade.of(new Grade.Tally(900, 720, 2, 1, 2, 1, 2), rules));
        assertEquals(Grade.D, Grade.of(new Grade.Tally(2000, 720, 5, 0, 2, 0, 2), rules));
        int before = -1;
        for (int deaths = 0; deaths < 8; deaths++) {
            int points = Grade.points(new Grade.Tally(600, 720, deaths, 0, 0, 0, 0), rules);
            assertTrue(points > before);
            before = points;
        }
        assertEquals("12:00", Grade.clock(720));
        assertEquals("0:05", Grade.clock(5));
        assertTrue(Grade.S.atLeast(Grade.B));
        assertFalse(Grade.C.atLeast(Grade.B));
        assertEquals(Grade.B, Grade.parse(" b "));
    }

    @Test
    void lootFollowsTheGrade() {
        LootTables loot = new LootTables(TUNE.loot());
        Random rng = new Random(7);
        for (int floor = 1; floor <= 3; floor++) {
            assertTrue(loot.has(floor));
            for (LootTables.Kind kind : List.of(LootTables.Kind.ROOM, LootTables.Kind.WARDEN, LootTables.Kind.SECRET)) {
                for (int i = 0; i < 200; i++) {
                    List<LootTables.Draw> draws = loot.casket(floor, kind, rng);
                    assertFalse(draws.isEmpty(), floor + " " + kind);
                    for (LootTables.Draw draw : draws) {
                        assertTrue(draw.amount() >= 1);
                        assertTrue(draw.what() == LootTables.What.GEAR || draw.what() == LootTables.What.TALLIES
                                || draw.what() == LootTables.What.SHARDS, "caskets hold no Core and no boss piece");
                    }
                }
            }
        }
        int last = 0;
        for (Grade grade : List.of(Grade.D, Grade.C, Grade.B, Grade.A, Grade.S)) {
            int least = Integer.MAX_VALUE;
            for (int i = 0; i < 200; i++) {
                int rolls = loot.reliquaryRolls(grade, rng);
                least = Math.min(least, rolls);
                List<LootTables.Draw> draws = loot.reliquary(1, grade, rolls, 1.0, rng);
                assertTrue(draws.size() >= rolls);
                if (grade.atLeast(Grade.B)) {
                    assertEquals(LootTables.What.GEAR, draws.get(0).what(), grade + ": the first find is gear");
                }
            }
            assertTrue(least >= last, grade + " pays no less than the grade under it");
            last = least;
            assertTrue(loot.gradeTallies(grade) > 0);
        }
        assertEquals(3, loot.reliquaryRolls(Grade.S, rng));
        int cores = 0;
        int runs = 20_000;
        for (int i = 0; i < runs; i++) {
            for (LootTables.Draw draw : loot.reliquary(1, Grade.C, 1, 1.0, rng)) {
                if (draw.what() == LootTables.What.CORE) {
                    cores++;
                }
            }
        }
        assertEquals(0.08, cores / (double) runs, 0.01, "a whole Core in 8 % of the Reliquaries");
    }

    @Test
    void theShrineOffersNineOathsEachWithAGainAndAPrice() {
        List<Oath> oaths = Oath.all(TUNE.section("shrine.oaths"));
        assertEquals(9, oaths.size());
        assertTrue(TUNE.i("shrine.choices") == 3);
        for (Oath oath : oaths) {
            assertFalse(oath.nameEn().equals(oath.nameDe()), oath.id() + " has its German name");
            assertFalse(oath.textEn().isBlank() || oath.textDe().isBlank(), oath.id());
            assertTrue(oath.effects().size() >= 2, oath.id() + " has a gain and a price");
        }
    }

    @Test
    void theNumbersTheRunReadsAreInTheConfig() {
        for (String key : List.of("run.floor-y", "run.max-runs", "run.build.millis-per-tick", "run.build.props-per-tick",
                "run.ready-seconds", "run.wake-inset", "run.spawn-tell-ticks", "run.wave-gap-ticks",
                "run.straggler-seconds", "run.linger-seconds", "run.lost-linger-ticks", "run.void-depth",
                "run.party-max", "shade.revive-seconds", "shade.sanctuary-seconds", "shade.raise-reach", "shade.ghost.scale",
                "shade.ghost.reach",
                "shade.rise-health", "shade.idle-rise-seconds", "shade.mark.cmd", "secret.hits", "secret.reach",
                "secret.prop.cmd", "shrine.prop.cmd", "shrine.reach", "casket.reach", "casket.rise-ticks",
                "casket.lid-ticks", "casket.find-rise-ticks", "casket.find-hold-ticks", "casket.note-ticks",
                "casket.kinds.room.body", "casket.kinds.warden.lid", "casket.kinds.secret.scale",
                "casket.kinds.reliquary.body", "map.secret-sight-value", "hub.door-hold-seconds", "hub.door-reach",
                "hub.plates.scale", "hub.records.top-parties", "hub.records.board-width", "hub.origin.y")) {
            assertTrue(TUNE.main().isSet(key) && TUNE.d(key) > 0.0, key + " is missing or 0 in config.yml");
        }
        // the Scribe's board holds its records: a header and a gap, then per floor its name and top-parties rows, a
        // gap between floors (three floors), inside the gold frame (RecordsBoard: rim 0.08 and gold 0.12 a side)
        int lines = 2 + 3 * (1 + TUNE.i("hub.records.top-parties")) + 2;
        assertTrue(lines * 0.25 * TUNE.d("hub.records.scale") <= TUNE.d("hub.records.board-height") - 0.4,
                "the records do not fit their board: fewer top-parties, a smaller scale or a taller board");
        assertEquals(4.5, TUNE.d("shade.revive-seconds"), "Robb 2026-12-17: sneak 4-5 seconds at the body");
        assertEquals(3.0, TUNE.d("shade.sanctuary-seconds"));
        assertEquals(0.5, TUNE.d("shade.rise-health"));
        assertEquals(20, TUNE.i("run.ready-seconds"));
        assertEquals(9165, TUNE.i("shade.mark.cmd"));
        assertEquals(9164, TUNE.i("secret.prop.cmd"));
        assertEquals(9166, TUNE.i("shrine.prop.cmd"));
        assertFalse(TUNE.s("hub.world").startsWith("aedun_"), "the hub's world must not look like a run to the gear");
    }
}
