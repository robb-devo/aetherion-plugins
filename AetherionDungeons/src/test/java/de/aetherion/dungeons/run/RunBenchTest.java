package de.aetherion.dungeons.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.run.hud.RunMap;
import de.aetherion.dungeons.run.plan.Link;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.Role;
import de.aetherion.dungeons.run.plan.RunPlan;
import de.aetherion.dungeons.run.plan.RunPlanner;
import de.aetherion.dungeons.run.pool.FloorPool;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The headless bench: a party that has no world walks every run the planner makes of the real pools, room
 * by room in a random order, and the rules of the run must hold at every step.
 */
class RunBenchTest {

    private static final int SEEDS = 1000;

    @Test
    void everyRunOfFloorOneCanBePlayedToItsEnd() {
        playThousand("floor1");
    }

    @Test
    void everyRunOfFloorTwoCanBePlayedToItsEnd() {
        playThousand("floor2");
    }

    @Test
    void everyRunOfFloorThreeCanBePlayedToItsEnd() {
        playThousand("floor3");
    }

    private void playThousand(String folder) {
        FloorPool pool = Pools.real(folder, false);
        RunPlanner planner = new RunPlanner(pool);
        RunMap.Glyphs glyphs = RunMap.Glyphs.of(Tune.defaults(getClass().getClassLoader()).section("map"));
        for (long seed = 1; seed <= SEEDS; seed++) {
            RunPlan plan = planner.plan(seed);
            assertNotNull(plan, "seed " + seed);
            play(plan, new Random(seed), glyphs);
        }
    }

    private static void play(RunPlan plan, Random rng, RunMap.Glyphs glyphs) {
        RunProgress progress = new RunProgress(plan);
        PlacedRoom warden = plan.first(Role.WARDEN);
        PlacedRoom boss = plan.first(Role.BOSS);
        PlacedRoom exit = plan.first(Role.EXIT);
        String at = "seed " + plan.seed;
        for (Link link : plan.links) {
            assertFalse(progress.open(link), at + ": a gate is up before the party is ready");
        }
        assertFalse(progress.begin().isEmpty(), at + ": the lobby opens something");
        assertTrue(progress.begun(), at);
        int steps = 0;
        while (true) {
            assertTrue(++steps < 200, at + ": the run does not end");
            List<Integer> open = new ArrayList<>();
            for (PlacedRoom room : plan.rooms) {
                if (progress.stage(room.index) == RunProgress.Stage.OPEN) {
                    open.add(room.index);
                }
            }
            if (open.isEmpty()) {
                break;
            }
            int index = open.get(rng.nextInt(open.size()));
            PlacedRoom room = plan.rooms.get(index);
            if (room.role == Role.BOSS) {
                assertTrue(progress.wardenDown(), at + ": the arena opened before the Warden fell");
            }
            if (room.role == Role.EXIT) {
                assertTrue(progress.bossDown(), at + ": the way out opened before the boss fell");
            }
            boolean woke = progress.enter(index);
            assertEquals(room.role != Role.EXIT, woke, at + ": " + room);
            if (woke) {
                assertEquals(index, progress.active(), at);
                // a waking room is shut on every side
                assertFalse(progress.open(plan.into(index)), at + ": the way in stays open in a fight");
                for (Link link : plan.from(index)) {
                    assertFalse(progress.open(link), at + ": a way out is open in a fight");
                }
                assertFalse(RunMap.render(plan, progress, index, Set.of(index), glyphs).isBlank(), at);
                progress.clear(index);
                assertTrue(progress.open(plan.into(index)), at + ": the way back is open after the fight");
            }
        }
        for (PlacedRoom room : plan.rooms) {
            assertTrue(progress.cleared(room.index), at + ": never reached " + room);
        }
        assertTrue(progress.wardenDown() && progress.bossDown(), at);
        assertNotNull(warden, at);
        assertNotNull(boss, at);
        assertNotNull(exit, at);
        int[] fights = progress.fights();
        assertEquals(fights[1], fights[0], at);
        // the strip: one tile per room, branches between their marks
        String strip = RunMap.render(plan, progress, -1, null, glyphs);
        int branches = 0;
        for (PlacedRoom room : plan.rooms) {
            if (room.role == Role.BRANCH) {
                branches++;
            }
        }
        assertEquals(plan.rooms.size() + 2 * branches, strip.codePointCount(0, strip.length()), at + ": " + strip);
    }
}
