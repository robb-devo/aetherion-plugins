package de.aetherion.quests.chest;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The exploration chest's name plate always hangs in open air (round islewalk: hidden chests in tight spots). */
class PlateSpotTest {

    /** Made-up surroundings in the chest's frame: everything is air but what is set. */
    private static final class Around implements PlateSpot.Cells {
        final Map<String, PlateSpot.Room> cells = new HashMap<>();

        Around set(int side, int up, int out, PlateSpot.Room room) {
            cells.put(side + "," + up + "," + out, room);
            return this;
        }

        @Override
        public PlateSpot.Room at(int side, int up, int out) {
            return cells.getOrDefault(side + "," + up + "," + out, PlateSpot.Room.AIR);
        }
    }

    private static boolean clear(PlateSpot.Pose pose, Around around) {
        return PlateSpot.cost(pose, around) == 0;
    }

    @Test
    void inTheOpenThePlateHangsOverTheChest() {
        assertEquals(PlateSpot.OVER, PlateSpot.choose(new Around()));
        assertEquals(PlateSpot.OVER, PlateSpot.choose(null));
        // the generator's cell: floor under it, two free cells above, open front; walls further out do not matter
        Around cell = new Around().set(0, -1, 0, PlateSpot.Room.SOLID).set(0, 3, 0, PlateSpot.Room.SOLID)
                .set(-2, 1, 0, PlateSpot.Room.SOLID).set(2, 1, 0, PlateSpot.Room.SOLID);
        assertEquals(PlateSpot.OVER, PlateSpot.choose(cell));
    }

    @Test
    void aWallBesideMovesItAside() {
        Around wall = new Around();
        for (int up = 0; up <= 3; up++) {
            wall.set(-1, up, 0, PlateSpot.Room.SOLID);
        }
        PlateSpot.Pose pose = PlateSpot.choose(wall);
        assertNotEquals(PlateSpot.OVER, pose);
        assertTrue(clear(pose, wall), pose.toString());
    }

    @Test
    void aLowRoofOrABushOverItBringsItLowerOrToTheFront() {
        Around roof = new Around();
        for (int side = -1; side <= 1; side++) {
            roof.set(side, 2, 0, PlateSpot.Room.SOLID);
        }
        PlateSpot.Pose under = PlateSpot.choose(roof);
        assertTrue(clear(under, roof), under.toString());
        assertTrue(under.up() < PlateSpot.OVER.up());

        Around bush = new Around();
        for (int side = -1; side <= 1; side++) {
            for (int up = 1; up <= 2; up++) {
                bush.set(side, up, 0, PlateSpot.Room.SOLID);
            }
        }
        PlateSpot.Pose front = PlateSpot.choose(bush);
        assertTrue(clear(front, bush), front.toString());
        assertTrue(front.out() > 0.5f, "in front of the chest: " + front);
    }

    @Test
    void grassAtItsFeetIsFineLeavesAtItsFaceAreNot() {
        Around bush = new Around();
        for (int side = -1; side <= 1; side++) {
            for (int up = 1; up <= 2; up++) {
                bush.set(side, up, 0, PlateSpot.Room.SOLID);
            }
            bush.set(side, 0, 1, PlateSpot.Room.THIN);
        }
        PlateSpot.Pose pose = PlateSpot.choose(bush);
        for (int[] c : PlateSpot.cellsOf(pose)) {
            PlateSpot.Room room = bush.at(c[0], c[1], c[2]);
            assertTrue(room != PlateSpot.Room.SOLID, pose + " reaches into a solid cell");
            assertTrue(c[1] <= 0 || room == PlateSpot.Room.AIR, pose + " has something at its face");
        }
    }

    @Test
    void walledInEverywhereItTakesTheLeastBadPlace() {
        Around cave = new Around();
        for (int side = -2; side <= 2; side++) {
            for (int up = 0; up <= 3; up++) {
                for (int out = -1; out <= 2; out++) {
                    if (!(side == 0 && up == 0 && out == 0)) {
                        cave.set(side, up, out, PlateSpot.Room.SOLID);
                    }
                }
            }
        }
        cave.set(0, 1, 0, PlateSpot.Room.AIR);
        PlateSpot.Pose pose = PlateSpot.choose(cave);
        assertTrue(PlateSpot.PLACES.contains(pose));
        for (PlateSpot.Pose other : PlateSpot.PLACES) {
            assertTrue(PlateSpot.cost(pose, cave) <= PlateSpot.cost(other, cave));
        }
    }
}
