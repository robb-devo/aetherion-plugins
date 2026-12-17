package de.aetherion.dungeons.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.core.api.HudMap;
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
        for (long seed = 1; seed <= SEEDS; seed++) {
            RunPlan plan = planner.plan(seed);
            assertNotNull(plan, "seed " + seed);
            play(plan, new Random(seed));
        }
    }

    private static void play(RunPlan plan, Random rng) {
        RunProgress progress = new RunProgress(plan);
        PlacedRoom warden = plan.first(Role.WARDEN);
        PlacedRoom boss = plan.first(Role.BOSS);
        PlacedRoom exit = plan.first(Role.EXIT);
        String at = "seed " + plan.seed;
        for (Link link : plan.links) {
            assertFalse(progress.open(link), at + ": a gate is up before the party is ready");
        }
        // the compass before the start: every passage dark, the way's end (hall, arena, way out) in its own paint
        HudMap.Plan first = RunMap.lay(plan, progress, 4, Set.of());
        assertEquals(plan.links.size() + plan.rooms.size(), first.boxes().size(), at);
        for (int i = 0; i < plan.links.size(); i++) {
            assertEquals(HudMap.Paint.PATH_DARK, first.boxes().get(i).paint(), at);
        }
        assertEquals(HudMap.Paint.WARDEN, paintOf(first, plan, warden), at);
        assertEquals(HudMap.Paint.BOSS, paintOf(first, plan, boss), at);
        assertEquals(HudMap.Paint.EXIT, paintOf(first, plan, exit), at);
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
                // a waking room keeps the door it was entered by open (Robb 2026-12-17); its ways on stay shut
                assertTrue(progress.open(plan.into(index)), at + ": the way in fell shut in a fight");
                for (Link link : plan.from(index)) {
                    assertFalse(progress.open(link), at + ": a way out is open in a fight");
                }
                HudMap.Plan map = RunMap.lay(plan, progress, 4, Set.of(index));
                assertEquals(plan.links.size() + plan.rooms.size() + 1, map.boxes().size(), at);
                assertEquals(HudMap.Paint.FIGHT, paintOf(map, plan, room), at);
                assertEquals(HudMap.Paint.MARK, map.boxes().get(map.boxes().size() - 1).paint(), at);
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
        // the compass at the end: every passage lit, every room done but the way out
        HudMap.Plan last = RunMap.lay(plan, progress, 4, null);
        for (int i = 0; i < plan.links.size(); i++) {
            assertEquals(HudMap.Paint.PATH, last.boxes().get(i).paint(), at);
        }
        for (PlacedRoom room : plan.rooms) {
            assertEquals(room.role == Role.EXIT ? HudMap.Paint.EXIT : HudMap.Paint.CLEARED, paintOf(last, plan, room),
                    at + ": " + room);
            HudMap.Box box = last.boxes().get(plan.links.size() + room.index);
            assertTrue(box.maxX() - box.minX() >= 9 && box.maxZ() - box.minZ() >= 9, at + ": " + room);
        }
    }

    /** A room's box comes after the passages, in room order. */
    private static HudMap.Paint paintOf(HudMap.Plan map, RunPlan plan, PlacedRoom room) {
        return map.boxes().get(plan.links.size() + room.index).paint();
    }
}
