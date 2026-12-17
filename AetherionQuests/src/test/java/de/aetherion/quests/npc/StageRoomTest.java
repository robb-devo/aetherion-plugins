package de.aetherion.quests.npc;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** check.py stage_room on blocks (StageRoom): the room a talk needs, and the nearest spot that has it. */
class StageRoomTest {

    /** Solid blocks in a world of air; everything at y 63 and below is floor unless dug out. */
    private static final class Grid implements StageRoom.Cells {
        final Set<Long> solid = new HashSet<>();
        final Set<Long> dug = new HashSet<>();

        static long key(int x, int y, int z) {
            return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512);
        }

        Grid put(int x, int y, int z) {
            solid.add(key(x, y, z));
            return this;
        }

        Grid dig(int x, int y, int z) {
            dug.add(key(x, y, z));
            return this;
        }

        @Override
        public boolean free(int x, int y, int z) {
            long k = key(x, y, z);
            if (solid.contains(k)) {
                return false;
            }
            return y > 63 || dug.contains(k);
        }
    }

    @Test
    void openGroundHasItsRoom() {
        Grid g = new Grid();
        assertTrue(StageRoom.why(g, 0, 64, 0, 0, 1).isEmpty());
        assertTrue(StageRoom.fits(g, 0, 64, 0, 0, 1));
        assertTrue(StageRoom.fits(g, 0, 64, 0, -1, 0));
    }

    @Test
    void whatEachRuleSees() {
        // a crate three cells to the side at head height: the reply column has no room
        Grid side = new Grid().put(3, 66, 0);
        assertEquals(List.of("talk plane blocked at side/height -3/2"), StageRoom.why(side, 0, 64, 0, 0, 1));
        assertFalse(StageRoom.fits(side, 0, 64, 0, 0, 1));
        assertTrue(StageRoom.fits(side, 0, 64, 0, -1, 0), "facing west the crate is behind its shoulder, in no row");
        assertFalse(StageRoom.fits(side, 0, 64, 0, 1, 0), "facing east the crate stands where the listener would");
        // the fourth cell up counts in the plane, not before it
        assertFalse(StageRoom.fits(new Grid().put(0, 67, 0), 0, 64, 0, 0, 1));
        assertTrue(StageRoom.fits(new Grid().put(0, 67, 2), 0, 64, 0, 0, 1), "three high before it, not four");
        // a counter right before it
        Grid counter = new Grid().put(1, 64, 1);
        assertEquals(List.of("no room before it at 1/-1/0"), StageRoom.why(counter, 0, 64, 0, 0, 1));
        // a hole two deep before it (a step down of one is fine)
        Grid hole = new Grid().dig(0, 63, 2).dig(0, 62, 2);
        assertEquals(List.of("no floor before it at 2"), StageRoom.why(hole, 0, 64, 0, 0, 1));
        assertTrue(StageRoom.fits(new Grid().dig(0, 63, 2), 0, 64, 0, 0, 1));
        // mid-air
        assertTrue(StageRoom.why(new Grid(), 0, 70, 0, 0, 1).contains("no floor"));
    }

    @Test
    void theWaysAndTheBlocks() {
        assertArrayEquals(new int[] {1, 0}, StageRoom.facing(3, 1));
        assertArrayEquals(new int[] {-1, 0}, StageRoom.facing(-3, 2));
        assertArrayEquals(new int[] {0, -1}, StageRoom.facing(-1, -5));
        assertArrayEquals(new int[] {0, 1}, StageRoom.facing(0, 0));
        assertTrue(StageRoom.open("air"));
        assertTrue(StageRoom.open("oak_carpet"));
        assertTrue(StageRoom.open("short_grass"));
        assertTrue(StageRoom.open("torch"));
        assertFalse(StageRoom.open("wall_torch"));
        assertFalse(StageRoom.open("stone"));
        assertFalse(StageRoom.open("water"));
        assertFalse(StageRoom.open(null));
    }

    /** A narrow lane (walls two cells to each side) opening onto a square three cells south of the NPC. */
    @Test
    void theNearestSpotWithRoom() {
        Grid g = new Grid();
        for (int z = -6; z <= 2; z++) {
            for (int y = 64; y <= 68; y++) {
                g.put(-2, y, z).put(2, y, z);
            }
        }
        double px = 0.5;
        double pz = 9.5; // the listener on the square, south
        assertFalse(StageRoom.fits(g, 0, 64, 0, 0, 1), "in the lane the reply column hits the walls");
        StageRoom.Found<String> s = StageRoom.nearest(g, 0, 64, 0, px, pz, 4, (x, y, z) -> "walk");
        assertNotNull(s);
        assertEquals(0, s.x());
        assertEquals(64, s.y());
        assertEquals(3, s.z(), "the first cell out of the lane");
        assertEquals(0, s.fx());
        assertEquals(1, s.fz(), "it faces the listener");
        assertEquals("walk", s.way());

        // the spot is there but no way leads to it: the next one
        StageRoom.Found<String> other = StageRoom.nearest(g, 0, 64, 0, px, pz, 4,
                (x, y, z) -> x == 0 && z == 3 ? null : "walk");
        assertNotNull(other);
        assertEquals(-1, other.x(), "a neighbour of the cell no way leads to");
        assertEquals(3, other.z());

        // nothing within reach: null (it talks where it stands)
        assertNull(StageRoom.nearest(g, 0, 64, -3, px, pz, 1, (x, y, z) -> "walk"));
        // its own cell first when it has the room
        StageRoom.Found<String> here = StageRoom.nearest(new Grid(), 7, 64, 7, 7.5, 12.5, 4, (x, y, z) -> "walk");
        assertNotNull(here);
        assertEquals(7, here.x());
        assertEquals(7, here.z());
    }

    @Test
    void standable() {
        Grid g = new Grid().put(0, 65, 0);
        assertTrue(StageRoom.standable(g, 1, 64, 0));
        assertFalse(StageRoom.standable(g, 0, 64, 0), "no head room");
        assertFalse(StageRoom.standable(g, 1, 66, 0), "nothing under it");
    }
}
