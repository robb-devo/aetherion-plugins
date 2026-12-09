package de.aetherion.items.world;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The shipped table against places whose side of the wall is known from the world (Robb 2026-12-09: no monsters
 * outside the wall, the spawn is at Vex). If the wall moves and the table is made again, these places still hold.
 */
class BorderlandsGroundTest {

    private World world;
    private BorderlandsGround ground;

    @BeforeEach
    void load() throws Exception {
        world = mock(World.class);
        when(world.getName()).thenReturn("world");
        ground = BorderlandsGround.shipped("world");
        BorderlandsGround.install(ground);
    }

    @AfterEach
    void clear() {
        BorderlandsGround.install(null);
    }

    private Location at(double x, double y, double z) {
        return new Location(world, x, y, z);
    }

    @Test
    void theCampsAndTheAltarLieInside() {
        assertTrue(BorderlandsGround.inside(at(141.5, 62, 118.5)), "Cinder's camp");
        assertTrue(BorderlandsGround.inside(at(251.5, 65, 173.5)), "the Rite Warden");
        assertTrue(BorderlandsGround.inside(at(237.5, 60, 231.5)), "the powder altar");
        assertTrue(BorderlandsGround.inside(at(250.5, 59, 240.5)), "the Sinkhole's rim");
        assertTrue(BorderlandsGround.inside(at(150.5, 62, 125.5)), "the Spiral Scar");
    }

    @Test
    void theGiantsBonesCloseTheLandAndAreNoSafeGround() {
        // the Ribcage stands on the height that closes the north: neither inside nor outside, and a fight goes on
        Location ribcage = at(298.5, 104, 133.5);
        assertFalse(BorderlandsGround.inside(ribcage));
        assertFalse(BorderlandsGround.outside(ribcage));
        assertFalse(BorderlandsGround.safe(ribcage));
        assertFalse(BorderlandsGround.spawnable(world, 298, 133, false), "nothing spawns up there");
    }

    @Test
    void theGlowcapMeadowBehindTheNorthEastWallIsOutside() {
        // the Bonewatch Glowcap stands in the flower meadow on the far side of the north-east wall
        assertFalse(BorderlandsGround.inside(at(377.5, 67, 113.5)));
        assertTrue(BorderlandsGround.outside(at(377.5, 60, 104.5)), "the meadow north of the cap");
        assertTrue(BorderlandsGround.safe(at(377.5, 60, 104.5)));
    }

    @Test
    void theRoadFromTheCapitalAndTheMeadowsLieOutside() {
        assertTrue(BorderlandsGround.outside(at(165.5, 58, 60.5)), "the road north of the gatehouse");
        assertTrue(BorderlandsGround.outside(at(95.5, 60, 150.5)), "the strip west of the wall");
        assertTrue(BorderlandsGround.outside(at(0.5, 58, 3.5)), "Miss Ledger's desk, far off the table");
        assertFalse(BorderlandsGround.inside(at(165.5, 58, 60.5)));
    }

    @Test
    void monstersSpawnOnlyInsideAndOffTheWall() {
        assertTrue(BorderlandsGround.spawnable(world, 251, 173, false), "the Warden's field");
        assertFalse(BorderlandsGround.spawnable(world, 165, 60, false), "the road outside");
        assertFalse(BorderlandsGround.spawnable(world, 95, 150, false), "west of the wall");
        // right behind the wall the margin still says no
        int x = 251;
        int z = 173;
        while (ground.code(x, z) >= 2) {
            z--;
        }
        assertEquals(1, ground.edgeDistance(x, z + 1), "the first column inside is one block from the edge");
        assertFalse(BorderlandsGround.spawnable(world, x, z + 1, false));
        assertFalse(BorderlandsGround.spawnable(world, x, z + BorderlandsGround.SPAWN_MARGIN - 1, false));
    }

    @Test
    void theYardAtVexIsSafeAndTheFieldIsNot() {
        // Vex stands at 161.5 58 73.5; Cinder's camp lies about 49 blocks south-west of him
        assertTrue(BorderlandsGround.safe(at(161.5, 58, 85.5)), "a few steps in from the gate");
        assertTrue(BorderlandsGround.inYard(at(161.5, 58, 85.5)));
        assertFalse(BorderlandsGround.safe(at(141.5, 62, 118.5)), "Cinder's camp is field");
        assertFalse(BorderlandsGround.safe(at(251.5, 65, 173.5)), "the Warden's field");
        assertTrue(BorderlandsGround.safe(at(165.5, 58, 60.5)), "the road outside");
    }

    @Test
    void theCryptHasNoYard() {
        assertFalse(BorderlandsGround.safe(at(161.5, 40, 85.5)), "under the yard the Crypt is not safe ground");
        assertTrue(BorderlandsGround.spawnable(world, 161, 85, true));
        assertFalse(BorderlandsGround.spawnable(world, 95, 150, true), "nothing spawns under the outside either");
    }

    @Test
    void anotherWorldIsLeftAlone() {
        World other = mock(World.class);
        when(other.getName()).thenReturn("lullveins");
        assertFalse(BorderlandsGround.outside(new Location(other, 0, 60, 0)));
        assertFalse(BorderlandsGround.safe(new Location(other, 0, 60, 0)));
        assertTrue(BorderlandsGround.spawnable(other, 0, 0, false));
    }
}
