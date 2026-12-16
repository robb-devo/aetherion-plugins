package de.aetherion.dungeons.run;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.run.pool.RoomDef;
import de.aetherion.dungeons.run.pool.Side;
import de.aetherion.dungeons.run.pool.Template;
import de.aetherion.dungeons.run.pool.Turn;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

/** The quarter turn of CONTRACTS.md: cells, points, yaw, sides and block states. */
class TurnTest {

    @Test
    void aCellGoesNorthToEast() {
        // (x, z) -> (S - 1 - z, x): the middle of the north side lands on the middle of the east side
        assertArrayEquals(new int[] {24, 12}, Turn.cell(25, 1, 12, 0));
        assertArrayEquals(new int[] {12, 24}, Turn.cell(25, 2, 12, 0));
        assertArrayEquals(new int[] {0, 12}, Turn.cell(25, 3, 12, 0));
        assertArrayEquals(new int[] {12, 0}, Turn.cell(25, 4, 12, 0));
        assertArrayEquals(new int[] {24, 0}, Turn.cell(25, 1, 0, 0));
        assertArrayEquals(new int[] {3, 7}, Turn.cell(31, -3, 7, 27));
        for (int r = 0; r < 4; r++) {
            assertArrayEquals(new int[] {15, 15}, Turn.cell(31, r, 15, 15), "the middle cell stays");
        }
    }

    @Test
    void aPointTurnsWithItsCell() {
        for (int size : new int[] {9, 25, 31, 51}) {
            for (int r = 0; r < 4; r++) {
                for (int x = 0; x < size; x += 3) {
                    for (int z = 0; z < size; z += 4) {
                        int[] cell = Turn.cell(size, r, x, z);
                        double[] point = Turn.point(size, r, x + 0.5, z + 0.5);
                        assertEquals(cell[0] + 0.5, point[0], 1e-9);
                        assertEquals(cell[1] + 0.5, point[1], 1e-9);
                        double[] off = Turn.point(size, r, x + 0.25, z + 0.75);
                        assertEquals(cell[0], (int) Math.floor(off[0]), "an off-centre point stays in its cell");
                        assertEquals(cell[1], (int) Math.floor(off[1]));
                    }
                }
            }
        }
        assertArrayEquals(new double[] {25 - 4.5, 15.5}, Turn.point(25, 1, 15.5, 4.5), 1e-9);
    }

    @Test
    void fourTurnsAreNone() {
        for (int x = 0; x < 31; x += 5) {
            for (int z = 0; z < 31; z += 7) {
                int[] cell = {x, z};
                for (int i = 0; i < 4; i++) {
                    cell = Turn.cell(31, 1, cell[0], cell[1]);
                }
                assertArrayEquals(new int[] {x, z}, cell);
                assertArrayEquals(Turn.cell(31, 3, x, z), Turn.cell(31, -1, x, z));
            }
        }
    }

    @Test
    void yawGainsNinetyPerTurn() {
        assertEquals(90f, Turn.yaw(0f, 1));
        assertEquals(0f, Turn.yaw(270f, 1));
        assertEquals(180f, Turn.yaw(180f, 4));
        assertEquals(45f, Turn.yaw(135f, 3));
        // a yaw looks along the turned direction: 0 is south (+z), a turn makes it west (-x), which is yaw 90
        double[] ahead = Turn.point(25, 1, 12.5, 13.5);
        double[] from = Turn.point(25, 1, 12.5, 12.5);
        assertEquals(-1.0, ahead[0] - from[0], 1e-9);
        assertEquals(0.0, ahead[1] - from[1], 1e-9);
    }

    @Test
    void sidesTurnClockwise() {
        assertEquals(Side.MAXX, Side.MINZ.turned(1));
        assertEquals(Side.MAXZ, Side.MAXX.turned(1));
        assertEquals(Side.MINX, Side.MAXZ.turned(1));
        assertEquals(Side.MINZ, Side.MINX.turned(1));
        assertEquals(Side.MAXZ, Side.MINZ.opposite());
        assertEquals(Side.MINX, Side.MINZ.turned(-1));
        for (Side from : Side.values()) {
            for (Side to : Side.values()) {
                assertEquals(to, from.turned(Turn.turnsFor(from, to)));
            }
            // the mouth of a side turns onto the mouth of the turned side
            for (int r = 0; r < 4; r++) {
                Set<String> turned = new HashSet<>();
                for (int[] cell : RoomDef.mouth(31, from, 1)) {
                    int[] at = Turn.cell(31, r, cell[0], cell[2]);
                    turned.add(at[0] + "," + cell[1] + "," + at[1]);
                }
                Set<String> want = new HashSet<>();
                for (int[] cell : RoomDef.mouth(31, from.turned(r), 1)) {
                    want.add(cell[0] + "," + cell[1] + "," + cell[2]);
                }
                assertEquals(want, turned, from + " turned " + r);
            }
        }
        assertEquals(20, RoomDef.mouth(25, Side.MINZ, 0).length, "a mouth is 5 wide and 4 high");
        assertEquals(0f, Side.MINZ.wallYaw());
        assertEquals(270f, Side.MINX.wallYaw());
    }

    @Test
    void blockStatesTurnAsTheStructureRotationDoes() {
        assertEquals("minecraft:stone", Turn.state("minecraft:stone", 1));
        assertEquals("minecraft:tuff_brick_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]",
                Turn.state("minecraft:tuff_brick_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]", 1));
        assertEquals("minecraft:tuff_brick_stairs[facing=west,half=top]",
                Turn.state("minecraft:tuff_brick_stairs[facing=north,half=top]", 3));
        assertEquals("minecraft:chain[axis=z,waterlogged=false]", Turn.state("minecraft:chain[axis=x,waterlogged=false]", 1));
        assertEquals("minecraft:chain[axis=x]", Turn.state("minecraft:chain[axis=x]", 2));
        assertEquals("minecraft:chain[axis=y]", Turn.state("minecraft:chain[axis=y]", 1));
        assertEquals("minecraft:iron_bars[east=true,north=false,south=false,waterlogged=false,west=false]",
                Turn.state("minecraft:iron_bars[east=false,north=true,south=false,waterlogged=false,west=false]", 1));
        assertEquals("minecraft:deepslate_brick_wall[east=none,north=none,south=tall,up=true,west=low]",
                Turn.state("minecraft:deepslate_brick_wall[east=low,north=tall,south=none,up=true,west=none]", 2));
        assertEquals("minecraft:skeleton_skull[rotation=6]", Turn.state("minecraft:skeleton_skull[rotation=2]", 1));
        assertEquals("minecraft:skeleton_skull[rotation=2]", Turn.state("minecraft:skeleton_skull[rotation=14]", 1));
        assertEquals("minecraft:hopper[facing=down]", Turn.state("minecraft:hopper[facing=down]", 1));
        assertEquals("minecraft:light[level=13]", Turn.state("minecraft:light[level=13]", 3));
    }

    @Test
    void everyStateOfTheRealTemplatesTurnsBackAfterFourTurns() {
        for (String folder : new String[] {"floor1", "hub"}) {
            FloorPool pool = Pools.real(folder, true);
            for (RoomDef room : pool.rooms.values()) {
                Template template = room.template();
                assertNotNull(template, room.id);
                assertTrue(template.blocks() > 0, room.id + " has blocks");
                for (int i = 0; i < template.paletteSize(); i++) {
                    String state = template.palette(i);
                    String once = Turn.state(state, 1);
                    assertEquals(state, Turn.state(Turn.state(once, 1), 2), state);
                    assertEquals(Turn.state(state, 3), Turn.state(Turn.state(once, 1), 1), state);
                    // what this turn does not know: rails and jigsaws carry a direction in other properties
                    assertFalse(state.contains("orientation="), room.id + ": " + state);
                    assertFalse(state.matches(".*shape=(north|south|east|west|ascending).*"), room.id + ": " + state);
                    if (state.contains("facing=") || state.contains("axis=x") || state.contains("axis=z")) {
                        assertFalse(once.equals(state), state + " must change with a turn");
                    }
                }
                String[] turned = template.turnedPalette(1);
                assertEquals(template.paletteSize(), turned.length);
            }
        }
    }

    @Test
    void marksAndPropsTurnWithTheirRoom() {
        Mark cell = new Mark(new double[] {25, 1, 38, 180.0}, new boolean[] {true, true, true, false}, null);
        assertEquals(25.5, cell.x(), 1e-9, "a whole number names a cell: its middle is the spot");
        assertEquals(38.5, cell.z(), 1e-9);
        assertArrayEquals(new double[] {51 - 38.5, 1, 25.5, 270.0}, cell.turned(51, 1), 1e-9);
        Mark point = new Mark(new double[] {15.5, 3, 4.5, 0.0}, new boolean[] {false, true, false, false}, null);
        assertArrayEquals(new double[] {31 - 4.5, 3, 15.5, 90.0}, point.turned(31, 1), 1e-9);
        Mark pad = new Mark(new double[] {12, 8}, new boolean[] {true, true}, null);
        assertEquals(1.0, pad.y(), "a two-number mark stands on the floor");
        assertEquals(8.5, pad.z(), 1e-9);
        Mark box = new Mark(new double[] {9, 5, 21, 15, 8, 23}, new boolean[] {true, true, true, true, true, true}, null);
        assertArrayEquals(new int[] {9, 5, 21, 15, 8, 23}, box.turnedBox(25, 0));
        assertArrayEquals(new int[] {1, 5, 9, 3, 8, 15}, box.turnedBox(25, 1));
        assertArrayEquals(new int[] {9, 5, 1, 15, 8, 3}, box.turnedBox(25, 2));
        PropRow row = new PropRow(PropRow.DEFAULT_ITEM, 9000, 15.5, 8.2, 6.5, 0f, 1.6f, 0.8f, 1.5f, null);
        PropRow turned = row.turned(31, 1);
        assertEquals(31 - 6.5, turned.x(), 1e-9);
        assertEquals(15.5, turned.z(), 1e-9);
        assertEquals(8.2, turned.y(), 1e-9);
        assertEquals(90f, turned.yaw());
        assertEquals(1.6f, turned.scale());
    }
}
