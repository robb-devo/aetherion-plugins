package de.aetherion.quests.listener;

import de.aetherion.quests.listener.FightRoad.Stage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 2026-12-17: a new player left the tutorial with the Combat armour, a blade and the hook in the bag, picked Combat
 * and the arrow went straight to the Rite Warden (the vial man) instead of Sergeant Vex.
 */
class FightRoadTest {

    private static boolean[] done(Stage... stages) {
        boolean[] got = new boolean[Stage.values().length];
        for (Stage s : stages) {
            got[s.ordinal()] = true;
        }
        return got;
    }

    @Test
    void tutorialKitAndHookDoNotSkipVex() {
        // what a graduate carries: kit (K2) and hook (K3), no lesson, no Warden job
        assertEquals(Stage.K1, FightRoad.pick(done(Stage.K2, Stage.K3), false));
    }

    @Test
    void freshPlayerStartsAtVex() {
        assertEquals(Stage.K1, FightRoad.pick(done(), false));
    }

    @Test
    void afterTheLessonTheKitAndHookAreAlreadyThere() {
        assertEquals(Stage.K4, FightRoad.pick(done(Stage.K1, Stage.K2, Stage.K3), false));
    }

    @Test
    void theRoadRunsVexThenCinderThenTheWarden() {
        // a graduate holds the Combat kit (K2); the hook in the bag is not Cinder's knot (K3 stays open)
        assertEquals(Stage.K1, FightRoad.pick(done(Stage.K2), false));
        assertEquals(Stage.K3, FightRoad.pick(done(Stage.K1, Stage.K2), false));
        assertEquals(Stage.K4, FightRoad.pick(done(Stage.K1, Stage.K2, Stage.K3), false));
    }

    @Test
    void theHookAloneStillLeavesTheKit() {
        assertEquals(Stage.K2, FightRoad.pick(done(Stage.K1, Stage.K3), false));
    }

    @Test
    void aTakenWardenJobIsNotSentBackToVex() {
        assertEquals(Stage.K4, FightRoad.pick(done(Stage.K2, Stage.K3), true));
    }

    @Test
    void aRiteBossOvertakesVexAndTheKit() {
        assertEquals(Stage.K6, FightRoad.pick(done(Stage.K4, Stage.K5), false));
        assertEquals(Stage.K5, FightRoad.pick(done(Stage.K4), false));
    }

    @Test
    void theWholeRoadDoneEndsIt() {
        assertNull(FightRoad.pick(done(Stage.values()), true));
    }
}
