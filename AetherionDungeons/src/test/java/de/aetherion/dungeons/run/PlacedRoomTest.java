package de.aetherion.dungeons.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.dungeons.run.plan.Link;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.plan.RunPlan;
import de.aetherion.dungeons.run.plan.RunPlanner;
import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.RoomDef;
import de.aetherion.dungeons.run.pool.Side;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

/**
 * What the builder and the run read off a placed room, on the real Floor 1 pool: door mouths lie on the side they
 * are asked for whatever the turn, gates stand in their niche, and every mark, pad and casket spot stays inside
 * its room.
 */
class PlacedRoomTest {

    @Test
    void mouthsGatesAndMarksLieWhereTheTurnedRoomHasThem() {
        FloorPool pool = Pools.real("floor1", false);
        RunPlanner planner = new RunPlanner(pool);
        for (long seed = 1; seed <= 200; seed++) {
            RunPlan plan = planner.plan(seed);
            assertNotNull(plan);
            for (PlacedRoom room : plan.rooms) {
                String at = "seed " + seed + " " + room;
                for (Side side : room.doors()) {
                    Side local = room.local(side);
                    assertTrue(room.room.doors.contains(local), at + ": " + side + " is no door of the template");
                    for (int plane = 0; plane <= 1; plane++) {
                        int low = Integer.MAX_VALUE;
                        int high = Integer.MIN_VALUE;
                        for (int[] cell : RoomDef.mouth(room.room.size, local, plane)) {
                            int[] xz = room.cell(cell[0], cell[2]);
                            // on the side asked for, that many cells in from the rim
                            int depth = switch (side) {
                                case MINZ -> xz[1] - room.minZ();
                                case MAXZ -> room.maxZ() - xz[1];
                                case MINX -> xz[0] - room.minX();
                                case MAXX -> room.maxX() - xz[0];
                            };
                            assertEquals(plane, depth, at + " " + side);
                            int along = side.dx == 0 ? xz[0] - room.cx : xz[1] - room.cz;
                            low = Math.min(low, along);
                            high = Math.max(high, along);
                            assertTrue(cell[1] >= 1 && cell[1] <= RoomDef.MOUTH_HEIGHT, at);
                        }
                        assertEquals(-RoomDef.MOUTH_WIDTH / 2, low, at + " " + side);
                        assertEquals(RoomDef.MOUTH_WIDTH / 2, high, at + " " + side);
                    }
                    // the gate stands in the middle of the niche
                    double[] middle = room.mouthMiddle(side, 1);
                    assertEquals(room.cx + 0.5 + side.dx * (room.half() - 1), middle[0], 1e-9, at);
                    assertEquals(room.cz + 0.5 + side.dz * (room.half() - 1), middle[1], 1e-9, at);
                }
                for (Map.Entry<String, List<Mark>> entry : room.room.marks.entrySet()) {
                    for (Mark mark : entry.getValue()) {
                        check(room, mark, at + " mark " + entry.getKey());
                        Mark cache = mark.more("cache");
                        if (cache != null) {
                            check(room, cache, at + " cache of " + entry.getKey());
                        }
                    }
                }
                for (int[] pad : room.room.pads) {
                    int[] xz = room.cell(pad[0], pad[1]);
                    assertTrue(room.contains(xz[0] + 0.5, xz[1] + 0.5, 1), at + ": a pad lies in the wall");
                }
                if (room.room.loot != null) {
                    int[] xz = room.cell(room.room.loot[0], room.room.loot[1]);
                    assertTrue(room.contains(xz[0] + 0.5, xz[1] + 0.5, 1), at + ": the casket lies in the wall");
                }
            }
            // both gates of a link look at each other across the gap
            for (Link link : plan.links) {
                PlacedRoom from = plan.rooms.get(link.from());
                PlacedRoom to = plan.rooms.get(link.to());
                double[] a = from.mouthMiddle(link.side(), 0);
                double[] b = to.mouthMiddle(link.side().opposite(), 0);
                assertEquals(pool.gap + 1, Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]), 1e-9, "seed " + seed);
                assertEquals(PlacedRoom.Use.IN, to.used.get(link.side().opposite()), "seed " + seed);
            }
        }
    }

    private static void check(PlacedRoom room, Mark mark, String at) {
        if (mark.box()) {
            int[] box = room.box(mark);
            assertTrue(box[0] <= box[3] && box[1] <= box[4] && box[2] <= box[5], at);
            assertTrue(room.contains(box[0] + 0.5, box[2] + 0.5, 0) && room.contains(box[3] + 0.5, box[5] + 0.5, 0),
                    at + ": the box leaves the room");
            return;
        }
        double[] spot = room.spot(mark);
        assertTrue(room.contains(spot[0], spot[2], 0), at + ": the mark leaves the room");
        assertTrue(spot[1] > -room.room.base - 1 && spot[1] <= room.room.height, at + ": the mark's height");
    }
}
