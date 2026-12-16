package de.aetherion.bossengine.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The numbers of a boss hit by gear. Robb 2026-12-09: without armour a boss all but kills with one blow, in good
 * armour with boosters you take him apart; armour, boosters and stats decide, not a set share of your own health.
 * The gear rows are the combat sets as the recipes give them (health, defense).
 */
class BossHitsTest {

    /** {health, defense}: no armour, the Simple set, Combat I to V. */
    private static final double[][] GEAR = {{20, 0}, {20, 7}, {58, 22}, {88, 38}, {136, 66}, {190, 108}, {242, 172}};
    private static final double RITE = BossDamage.of("bridge_troll");
    private static final double WARDEN = BossDamage.of("pathwarden");
    /** The Hollow Sun's own set, without boosters, as worn (x1.16, Mythic infusable): {health, defense}. */
    /** The Remnant of the Hollow Sun as it drops (Items BossGearBalance): 245 Health, 186 Defense. */
    private static final double[] SUN_SET = {20 + 245, 186};

    private static int blows(double reference, double power, double[] gear) {
        return (int) Math.ceil(gear[0] / BossHits.byGear(reference, power, gear[1], gear[0]));
    }

    @Test
    void theRoadsBossesHaveAReference() {
        for (String id : new String[] {"bridge_troll", "hollow_lurker", "mcnugget", "skuldugery", "pathwarden"}) {
            assertTrue(BossDamage.of(id) > 0, id);
        }
        for (String id : new String[] {"helios_herald", "helios_requiem", "hollow_sun", "hanging_saint",
                "world_eater_unbroken", "world_eater", "dungeon_aetherion", "dungeon_sentinel", "dungeon_frostbound",
                "dungeon_sovereign"}) {
            assertTrue(BossDamage.of(id) > 0, "Exile boss " + id);
        }
        assertEquals(0.0, BossDamage.of("no_such_boss"), "bosses without a number keep the old rule");
        assertEquals(0.0, BossDamage.of(null));
    }

    @Test
    void withoutArmourARiteBossKillsWithOneBlow() {
        // his plain blows are of strength 30 to 42
        assertEquals(1, blows(RITE, 34, GEAR[0]));
        assertEquals(1, blows(RITE, 42, GEAR[1]));
        assertTrue(blows(RITE, 34, GEAR[1]) <= 2);
    }

    @Test
    void everyArmourStepLivesThroughMoreBlows() {
        int before = 0;
        int[] want = {1, 1, 4, 6, 10, 17, 29};
        for (int i = 0; i < GEAR.length; i++) {
            int n = blows(RITE, 40, GEAR[i]);
            assertTrue(n >= before, "step " + i);
            assertEquals(want[i], n, "rite boss, strength 40, gear step " + i);
            before = n;
        }
        // Combat I is what the Warden asks for: the first boss is a fight, not a slap
        assertTrue(blows(RITE, 60, GEAR[2]) >= 3);
    }

    @Test
    void thePathwardenIsForCombatThree() {
        // his blows are of strength 280 to 520 (the scale ends at 320); combat curve: 3 in his tier, 6 one above
        assertEquals(1, blows(WARDEN, 520, GEAR[1]));
        assertEquals(1, blows(WARDEN, 520, GEAR[2]));
        assertEquals(2, blows(WARDEN, 520, GEAR[3]));
        assertEquals(3, blows(WARDEN, 520, GEAR[4]));
        assertEquals(6, blows(WARDEN, 520, GEAR[5]));
        assertTrue(blows(WARDEN, 520, GEAR[6]) >= 9);
    }

    @Test
    void theExileBossesAreForCombatFour() {
        double saint = BossDamage.of("hanging_saint");
        // strength 70 is a plain blow of theirs (combat curve 2026-12-15): Combat III 2, IV 3, V 5
        assertEquals(1, blows(saint, 70, GEAR[0]));
        assertEquals(1, blows(saint, 70, GEAR[1]));
        assertEquals(2, blows(saint, 70, GEAR[4]));
        assertEquals(3, blows(saint, 70, GEAR[5]));
        assertEquals(5, blows(saint, 70, GEAR[6]));
        // the dragon hits harder than the saint: a few blows fewer in the same gear
        assertTrue(blows(BossDamage.of("dungeon_aetherion"), 70, GEAR[6]) <= blows(saint, 70, GEAR[6]));
    }

    @Test
    void theHollowSunHitsHardAndHarderEveryPhase() {
        // Robb 2026-12-11: "das ist das Exile, T3-Bosse sollen scheppern; ohne gute Rüstung ist hier Pustekuchen"
        double sun = BossDamage.of("hollow_sun");
        // a plain blow of his is strength 40; the Collapse deals it two fifths harder
        double collapse = BossHits.fiercer(40, 1.4);
        assertEquals(1, blows(sun, 40, GEAR[1]));
        assertEquals(1, blows(sun, 40, GEAR[2]));
        assertEquals(2, blows(sun, 40, GEAR[4]));
        assertEquals(3, blows(sun, 40, GEAR[5]));
        assertEquals(5, blows(sun, 40, GEAR[6]));
        assertEquals(2, blows(sun, collapse, GEAR[4]));
        assertEquals(3, blows(sun, collapse, GEAR[5]));
        assertEquals(4, blows(sun, collapse, GEAR[6]));
        // his own set (Robb 2026-12-15: "nur weil du die hast, sollst du nicht unsterblich sein"): 6, Collapse 4
        assertEquals(6, blows(sun, 40, SUN_SET));
        assertEquals(4, blows(sun, collapse, SUN_SET));
    }

    @Test
    void aFiercerBlowScalesTheShareNotTheNumber() {
        assertEquals(40.0, BossHits.fiercer(40, 1.0), 1e-9);
        double base = BossHits.byGear(100, 40, 0, 1000);
        assertEquals(base * 1.4, BossHits.byGear(100, BossHits.fiercer(40, 1.4), 0, 1000), 1e-6);
        assertEquals(base * 1.2, BossHits.byGear(100, BossHits.fiercer(40, 1.2), 0, 1000), 1e-6);
    }

    @Test
    void everyPhaseHitsHarderThanTheOneBefore() {
        assertEquals(1.0, Fury.step(0, 1), 1e-9);
        assertEquals(1.0, Fury.step(0, 3), 1e-9);
        assertEquals(1.2, Fury.step(1, 3), 1e-9);
        assertEquals(1.4, Fury.step(2, 3), 1e-9);
        assertEquals(1.0, Fury.step(0, 2), 1e-9);
        assertEquals(1.4, Fury.step(1, 2), 1e-9);
    }

    @Test
    void defenseCountsInFull() {
        double bare = BossHits.byGear(60, 40, 0, 100);
        assertEquals(bare / 2, BossHits.byGear(60, 40, 100, 100), 1e-9);
        assertEquals(bare / 3, BossHits.byGear(60, 40, 200, 100), 1e-9);
        // more health does not make the blow bigger
        assertEquals(bare, BossHits.byGear(60, 40, 0, 400), 1e-9);
    }

    @Test
    void aBlowIsNeverNothing() {
        assertEquals(1000 * BossHits.GEAR_FLOOR, BossHits.byGear(60, 5, 5000, 1000), 1e-9);
        assertEquals(1.0, BossHits.byGear(60, 5, 5000, 20), 1e-9);
    }

    @Test
    void theOldRuleIsUntouched() {
        // a share of your own bar: 22 % + 0.42 % a point, capped at 45 % below strength 120, never under 6 HP
        assertEquals(100 * 0.241, BossHits.ofOwnHealth(5, 0, 100), 1e-9);
        assertEquals(100 * 0.45, BossHits.ofOwnHealth(100, 0, 100), 1e-9);
        assertEquals(100 * 0.72, BossHits.ofOwnHealth(300, 0, 100), 1e-9);
        assertEquals(6.0, BossHits.ofOwnHealth(5, 0, 20), 1e-9);
        assertEquals(10 * 0.45, BossHits.ofOwnHealth(5, 0, 10), 1e-9);
    }
}
