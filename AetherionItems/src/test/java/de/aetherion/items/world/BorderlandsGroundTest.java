package de.aetherion.items.world;

import de.aetherion.core.api.ParticleDiet;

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
    void theLandIsOnlyOnAServerWhoseZoneCoversIt() {
        // mmo-i and mmo-m carry a zone of the Borderlands profile somewhere else in their "world": not the land
        MobZoneService zones = mock(MobZoneService.class);
        assertFalse(BorderlandsGround.landHere(zones), "a zone that does not cover the first wreck");
        assertFalse(BorderlandsGround.landHere(null));
        when(zones.borderlandsCovers("world", BorderlandsGround.LAND_PROBE_X + 0.5, BorderlandsGround.LAND_PROBE_Z + 0.5))
                .thenReturn(true);
        assertTrue(BorderlandsGround.landHere(zones), "the zone covers the broken cart on the gate road");
        assertTrue(ground.code(BorderlandsGround.LAND_PROBE_X, BorderlandsGround.LAND_PROBE_Z) >= 2,
                "the place asked for lies inside the wall");
        BorderlandsGround.install(null);
        assertFalse(BorderlandsGround.landHere(zones), "no table, no land");
    }

    @Test
    void noVanillaParticleShowsOnTheLandAndNotOnTheGroundAroundIt() {
        // Robb 2026-12-09: no vanilla particles in the Borderlands. The land's own columns, not the table's rectangle.
        ground.nameQuietPlace();
        assertTrue(ParticleDiet.quietAt("world", 237.5, 231.5), "the powder altar");
        assertTrue(ParticleDiet.quietAt("world", 141.5, 118.5), "Cinder's camp");
        assertTrue(ParticleDiet.quietAt("world", 251.5, 173.5), "the Rite Warden's field");
        assertTrue(ParticleDiet.quietAt("world", 298.5, 133.5), "the Ribcage on the height that closes the north");
        assertTrue(ParticleDiet.quietAt("world", 377.5, 113.5), "the wall's own top");
        assertFalse(ParticleDiet.quietAt("world", 454.5, 216.5), "the Forager's grove east of the wall");
        assertFalse(ParticleDiet.quietAt("world", 95.5, 150.5), "the strip west of the wall");
        assertFalse(ParticleDiet.quietAt("world", 377.5, 104.5), "the meadow north of the Glowcap");
        assertFalse(ParticleDiet.quietAt("world", 0.5, 3.5), "Miss Ledger's desk");
        assertFalse(ParticleDiet.quietAt("world_lullveins", 237.5, 231.5), "another world");
        // the first columns outside the wall are still quiet (its outer face, the gate), the fifth is not
        int x = 251;
        int z = 173;
        while (ground.code(x, z) != 0) {
            z--;
        }
        assertTrue(ParticleDiet.quietAt("world", x + 0.5, z + 0.5), "one block outside");
        assertTrue(ParticleDiet.quietAt("world", x + 0.5, z - BorderlandsGround.QUIET_MARGIN + 1.5));
        boolean landBeyond = false;
        for (int dx = -BorderlandsGround.QUIET_MARGIN; dx <= BorderlandsGround.QUIET_MARGIN; dx++) {
            for (int dz = -BorderlandsGround.QUIET_MARGIN; dz <= BorderlandsGround.QUIET_MARGIN; dz++) {
                landBeyond |= ground.code(x + dx, z - BorderlandsGround.QUIET_MARGIN + dz) != 0;
            }
        }
        assertEquals(landBeyond, ParticleDiet.quietAt("world", x + 0.5, z - BorderlandsGround.QUIET_MARGIN + 0.5),
                "past the margin a column is quiet only when land is near it");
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
        assertTrue(BorderlandsGround.safe(at(141.5, 62, 118.5)), "Cinder's camp is a yard too (Robb 2026-12-09)");
        assertTrue(BorderlandsGround.inCinderCamp(at(141.5, 62, 118.5)));
        assertFalse(BorderlandsGround.spawnable(world, 141, 118, false), "nothing spawns at Cinder's camp");
        assertFalse(BorderlandsGround.safe(at(141.5, 62, 142.5)), "the field beyond her camp is still field");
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
