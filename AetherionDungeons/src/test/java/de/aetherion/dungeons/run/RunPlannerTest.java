package de.aetherion.dungeons.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.dungeons.run.plan.Link;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.Role;
import de.aetherion.dungeons.run.plan.RunPlan;
import de.aetherion.dungeons.run.plan.RunPlanner;
import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.RoomClass;
import de.aetherion.dungeons.run.pool.RoomDef;
import de.aetherion.dungeons.run.pool.Side;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The planner's rules (run.py {@code plan}, CONTRACTS.md): 1,000 seeds on a synthetic pool in each floor's shape
 * and 1,000 on each real pool (Floors 1, 2 and 3).
 */
class RunPlannerTest {

    private static final int SEEDS = 1000;

    @Test
    void aThousandRunsPerFloorShape() {
        for (int floor = 1; floor <= 3; floor++) {
            FloorPool pool = Pools.synthetic(floor);
            assertEquals(List.of(), pool.problems());
            RunPlanner planner = new RunPlanner(pool);
            Set<String> seen = new HashSet<>();
            for (long seed = 0; seed < SEEDS; seed++) {
                RunPlan plan = planner.plan(seed * 7919L + floor);
                check(pool, plan);
                for (PlacedRoom room : plan.rooms) {
                    seen.add(room.room.id);
                }
            }
            for (RoomDef room : pool.rooms.values()) {
                if (room.cls != RoomClass.CORRIDOR && room.cls != RoomClass.HUGE) {
                    assertTrue(seen.contains(room.id), "floor " + floor + ": " + room.id + " is never drawn");
                }
            }
        }
    }

    @Test
    void aThousandRunsOfTheRealFloorOne() {
        thousandRealRuns("floor1", 7 + 2);
    }

    @Test
    void aThousandRunsOfTheRealFloorTwo() {
        thousandRealRuns("floor2", 8 + 2);
    }

    @Test
    void aThousandRunsOfTheRealFloorThree() {
        thousandRealRuns("floor3", 10 + 3);
    }

    /** {@code rooms}: lobby, the spine, Warden, arena, exit and the branches. */
    private static void thousandRealRuns(String folder, int roomsPerRun) {
        FloorPool pool = Pools.real(folder, false);
        RunPlanner planner = new RunPlanner(pool);
        Set<String> rooms = new HashSet<>();
        Set<String> corridors = new HashSet<>();
        Set<RoomClass> classes = EnumSet.noneOf(RoomClass.class);
        for (long seed = 1; seed <= SEEDS; seed++) {
            RunPlan plan = planner.plan(seed);
            check(pool, plan);
            assertEquals(roomsPerRun, plan.rooms.size(), "lobby, the spine, Warden, arena, exit and the branches");
            for (PlacedRoom room : plan.rooms) {
                rooms.add(room.room.id);
                classes.add(room.room.cls);
            }
            for (Link link : plan.links) {
                corridors.add(link.corridor());
            }
        }
        for (RoomDef room : pool.rooms.values()) {
            if (room.cls == RoomClass.CORRIDOR) {
                assertTrue(corridors.contains(room.id), "corridor " + room.id + " is never used");
                classes.add(RoomClass.CORRIDOR);
            } else {
                assertTrue(rooms.contains(room.id), room.id + " is never drawn in " + SEEDS + " runs");
            }
        }
        for (RoomDef room : pool.rooms.values()) {
            assertTrue(classes.contains(room.cls), "class " + room.cls + " is never used");
        }
    }

    @Test
    void aSeedGivesTheSameRun() {
        for (FloorPool pool : List.of(Pools.real("floor1", false), Pools.real("floor2", false),
                Pools.real("floor3", false))) {
            RunPlanner planner = new RunPlanner(pool);
            Set<String> distinct = new HashSet<>();
            for (long seed = 0; seed < 40; seed++) {
                String first = planner.plan(seed).describe();
                assertEquals(first, new RunPlanner(pool).plan(seed).describe());
                distinct.add(first.substring(first.indexOf('\n')));
            }
            assertTrue(distinct.size() > 30, "seeds give different runs: " + distinct.size());
        }
    }

    @Test
    void aPoolThatCannotMakeARunSaysWhy() {
        FloorPool whole = Pools.synthetic(1);
        Map<String, RoomDef> rooms = new java.util.LinkedHashMap<>(whole.rooms);
        rooms.remove("s1_arena");
        FloorPool broken = new FloorPool(1, "Broken", whole.gap, whole.seal, whole.door, whole.gate, 600, whole.spine,
                whole.branches, whole.branch, rooms, Map.of());
        assertFalse(broken.problems().isEmpty());
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> new RunPlanner(broken).plan(1));
        assertTrue(error.getMessage().contains("BOSS"), error.getMessage());
    }

    /** Every rule a plan must keep. */
    static void check(FloorPool pool, RunPlan plan) {
        String where = "floor " + plan.floor + " seed " + plan.seed + "\n" + plan.describe() + "\n";
        int spine = pool.spine.size();
        assertEquals(spine + 4 + pool.branches, plan.rooms.size(), where);
        assertEquals(plan.rooms.size() - 1, plan.links.size(), where);
        // the order: lobby, spine, Warden, arena, exit, branches
        List<Role> roles = new ArrayList<>();
        roles.add(Role.LOBBY);
        for (int i = 0; i < spine; i++) {
            roles.add(Role.ROOM);
        }
        roles.addAll(List.of(Role.WARDEN, Role.BOSS, Role.EXIT));
        for (int i = 0; i < pool.branches; i++) {
            roles.add(Role.BRANCH);
        }
        Set<String> ids = new HashSet<>();
        int shrines = 0;
        for (int i = 0; i < plan.rooms.size(); i++) {
            PlacedRoom room = plan.rooms.get(i);
            assertEquals(i, room.index, where);
            assertEquals(roles.get(i), room.role, where);
            assertTrue(ids.add(room.room.id), where + room.room.id + " twice");
            RoomClass cls = room.room.cls;
            switch (room.role) {
                case LOBBY -> assertEquals(RoomClass.LOBBY, cls, where);
                case ROOM -> assertTrue(pool.spine.get(i - 1).contains(cls), where + "spine slot " + (i - 1));
                case WARDEN -> assertEquals(RoomClass.WARDEN, cls, where);
                case BOSS -> assertEquals(RoomClass.BOSS, cls, where);
                case EXIT -> assertEquals(RoomClass.EXIT, cls, where);
                case BRANCH -> assertTrue(pool.branch.contains(cls), where);
            }
            if (room.room.has(RunPlanner.SHRINE)) {
                shrines++;
                assertEquals(Role.BRANCH, room.role, where + "a shrine room is a branch");
            }
            // every used door is a door of the turned room
            for (Side side : room.used.keySet()) {
                assertTrue(room.doors().contains(side), where + room + " has no door on " + side);
                assertTrue(room.room.doors.contains(room.local(side)), where);
            }
        }
        assertTrue(shrines <= 1, where + "more than one shrine");
        assertEquals(0, plan.rooms.get(0).cx, where);
        assertEquals(0, plan.rooms.get(0).cz, where);
        // nothing overlaps: two cells of rock between rooms, corridors only touch their two rooms
        for (int a = 0; a < plan.rooms.size(); a++) {
            PlacedRoom one = plan.rooms.get(a);
            for (int b = a + 1; b < plan.rooms.size(); b++) {
                PlacedRoom other = plan.rooms.get(b);
                assertFalse(RunPlanner.overlap(one.minX(), one.minZ(), one.maxX(), one.maxZ(), other.minX(),
                        other.minZ(), other.maxX(), other.maxZ(), RunPlanner.MARGIN), where + one + " and " + other);
            }
        }
        for (int a = 0; a < plan.links.size(); a++) {
            Link link = plan.links.get(a);
            for (PlacedRoom room : plan.rooms) {
                boolean own = room.index == link.from() || room.index == link.to();
                assertFalse(RunPlanner.overlap(link.minX(), link.minZ(), link.maxX(), link.maxZ(), room.minX(),
                        room.minZ(), room.maxX(), room.maxZ(), own ? -1 : 0), where + "corridor " + a + " in " + room);
            }
            for (int b = a + 1; b < plan.links.size(); b++) {
                Link other = plan.links.get(b);
                assertFalse(RunPlanner.overlap(link.minX(), link.minZ(), link.maxX(), link.maxZ(), other.minX(),
                        other.minZ(), other.maxX(), other.maxZ(), 0), where + "corridors " + a + " and " + b);
            }
        }
        // every link: the two doors face each other across the gap, the corridor fills it
        Set<Integer> entered = new HashSet<>();
        for (Link link : plan.links) {
            PlacedRoom from = plan.rooms.get(link.from());
            PlacedRoom to = plan.rooms.get(link.to());
            assertTrue(entered.add(to.index), where + to + " is entered twice");
            Side side = link.side();
            assertEquals(to.role == Role.BRANCH ? PlacedRoom.Use.BRANCH : PlacedRoom.Use.OUT, from.used.get(side), where);
            assertEquals(PlacedRoom.Use.IN, to.used.get(side.opposite()), where);
            assertEquals(side.opposite(), to.entry(), where);
            double[] out = from.mouthMiddle(side, 0);
            double[] in = to.mouthMiddle(side.opposite(), 0);
            assertEquals((pool.gap + 1) * side.dx, in[0] - out[0], 1e-9, where + "the doors do not face each other");
            assertEquals((pool.gap + 1) * side.dz, in[1] - out[1], 1e-9, where + "the doors do not face each other");
            assertEquals(pool.gap / 2, link.half(), where);
            assertEquals(out[0] + side.dx * (pool.gap + 1) / 2.0, link.cx() + 0.5, 1e-9, where);
            assertEquals(out[1] + side.dz * (pool.gap + 1) / 2.0, link.cz() + 0.5, 1e-9, where);
            assertEquals(side.dx == 0 ? 0 : 1, link.corridorRot(), where);
            if (!pool.of(RoomClass.CORRIDOR).isEmpty()) {
                assertNotNull(link.corridor(), where);
                RoomDef corridor = pool.room(link.corridor());
                assertEquals(RoomClass.CORRIDOR, corridor.cls, where);
                assertEquals(pool.gap, corridor.size, where);
            }
            if (to.role == Role.BRANCH) {
                assertEquals(Role.ROOM, from.role, where + "a branch hangs on a spine room");
            } else {
                assertEquals(to.index - 1, from.index, where + "the spine is a chain");
            }
            if (to.room.enter != null) {
                assertEquals(to.room.enter, to.local(to.entry()), where + to.room.id + " is entered by its own door");
            }
            if (to.role == Role.EXIT) {
                assertEquals(Role.BOSS, from.role, where);
                assertEquals(from.entry().opposite(), side, where + "the exit lies straight across the arena");
            }
        }
        assertEquals(plan.rooms.size() - 1, entered.size(), where);
    }
}
