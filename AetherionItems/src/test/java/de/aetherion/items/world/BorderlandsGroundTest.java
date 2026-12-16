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
 * The shipped table against places of the rebuilt island whose side of the wall is known (Robb 2026-12-09: no
 * monsters outside the wall, the spawn is at Vex). The numbers are {@code AetherionHub/tools/mainisle}'s places.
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
        assertTrue(BorderlandsGround.inside(at(141.5, 67, 66.5)), "Cinder's camp");
        assertTrue(BorderlandsGround.inside(at(210.5, 70, 93.5)), "the Rite Warden");
        assertTrue(BorderlandsGround.inside(at(BorderlandsRiteService.ALTAR_X, BorderlandsRiteService.ALTAR_Y,
                BorderlandsRiteService.ALTAR_Z)), "the powder altar");
        assertTrue(BorderlandsGround.inside(at(276.5, 67, 187.5)), "the Sinkhole's rim");
        assertTrue(BorderlandsGround.inside(at(254.5, 66, 178.0)), "the Ribcage on the King's Road");
        assertTrue(BorderlandsGround.inside(at(204.5, 67, 232.5)), "the Holdout");
    }

    @Test
    void theWallItselfIsNeitherInsideNorOutside() {
        // the Long Watch beyond the yard: no monster spawns on it, and a fight that climbs it goes on
        Location wall = at(236.5, 78, 4.5);
        assertFalse(BorderlandsGround.inside(wall));
        assertFalse(BorderlandsGround.outside(wall));
        assertFalse(BorderlandsGround.safe(wall));
        assertFalse(BorderlandsGround.spawnable(world, 236, 4, false), "nothing spawns up there");
    }

    @Test
    void theRestOfTheIslandLiesOutside() {
        assertTrue(BorderlandsGround.outside(at(162.5, 71, -6.5)), "the road north of Vex's Gate");
        // the disk of the mob zone reaches over these two, the land does not
        assertTrue(BorderlandsGround.outside(at(ColosseumArena.PAD_X, ColosseumArena.PAD_Y, ColosseumArena.PAD_Z)),
                "the Colosseum");
        assertTrue(BorderlandsGround.outside(at(89.5, 77, 118.5)), "the Shabby Mine's ore hall");
        assertTrue(BorderlandsGround.outside(at(19.5, 78, -163.5)), "Ledger's Court, far off the table");
        assertTrue(BorderlandsGround.outside(at(420.5, 60, 290.5)), "the King's Reach beyond the Last Gate");
        assertFalse(BorderlandsGround.inside(at(162.5, 71, -6.5)));
        assertTrue(BorderlandsGround.safe(at(162.5, 71, -6.5)));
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
        assertTrue(ParticleDiet.quietAt("world", 228.5, 98.5), "the powder altar");
        assertTrue(ParticleDiet.quietAt("world", 141.5, 66.5), "Cinder's camp");
        assertTrue(ParticleDiet.quietAt("world", 210.5, 93.5), "the Rite Warden's stand");
        assertTrue(ParticleDiet.quietAt("world", 236.5, 4.5), "the wall's own top");
        assertFalse(ParticleDiet.quietAt("world", 89.5, 196.5), "the Colosseum");
        assertFalse(ParticleDiet.quietAt("world", 162.5, -12.5), "the road north of the gate");
        assertFalse(ParticleDiet.quietAt("world", 19.5, -163.5), "Ledger's Court");
        assertFalse(ParticleDiet.quietAt("world_lullveins", 228.5, 98.5), "another world");
        // the first columns outside the wall are still quiet (its outer face), the fifth is not
        int x = 236;
        int z = 98;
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
        assertTrue(BorderlandsGround.spawnable(world, 184, 104, false), "the Steel Field");
        assertFalse(BorderlandsGround.spawnable(world, 162, -6, false), "the road outside");
        assertFalse(BorderlandsGround.spawnable(world, 89, 196, false), "the Colosseum");
        assertFalse(BorderlandsGround.spawnable(world, 137, 27, false), "the watch's graves");
        // right behind the wall the margin still says no
        int x = 236;
        int z = 98;
        while (ground.code(x, z) >= 2) {
            z--;
        }
        assertEquals(1, ground.edgeDistance(x, z + 1), "the first column inside is one block from the edge");
        assertFalse(BorderlandsGround.spawnable(world, x, z + 1, false));
        assertFalse(BorderlandsGround.spawnable(world, x, z + BorderlandsGround.SPAWN_MARGIN - 1, false));
    }

    @Test
    void theYardAtVexIsSafeAndTheFieldIsNot() {
        // Vex stands at 169.5 71 22.5 in the Mustering Yard; Cinder's camp lies about 52 blocks south-west of him
        assertTrue(BorderlandsGround.safe(at(162.5, 71, 14.5)), "a few steps in from the gate");
        assertTrue(BorderlandsGround.inYard(at(162.5, 71, 14.5)));
        assertFalse(BorderlandsGround.spawnable(world, 169, 40, false), "nothing spawns in the yard");
        assertTrue(BorderlandsGround.safe(at(141.5, 67, 66.5)), "Cinder's camp is a yard too (Robb 2026-12-09)");
        assertTrue(BorderlandsGround.inCinderCamp(at(141.5, 67, 66.5)));
        assertFalse(BorderlandsGround.spawnable(world, 141, 66, false), "nothing spawns at Cinder's camp");
        assertFalse(BorderlandsGround.safe(at(141.5, 67, 90.5)), "the field beyond her camp is still field");
        assertFalse(BorderlandsGround.safe(at(210.5, 70, 93.5)), "the Warden's field");
        assertTrue(BorderlandsGround.safe(at(162.5, 71, -6.5)), "the road outside");
    }

    @Test
    void theCryptHasNoYard() {
        assertFalse(BorderlandsGround.safe(at(296.5, 37, 176.5)), "the Rotunda under the Sinkhole is not safe ground");
        assertTrue(BorderlandsGround.spawnable(world, 296, 176, true));
        assertFalse(BorderlandsGround.spawnable(world, 89, 196, true), "nothing spawns under the outside either");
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
