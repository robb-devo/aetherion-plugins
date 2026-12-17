package de.aetherion.dungeons.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.dungeons.run.pool.FloorPool;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PoolReader;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.run.pool.RoomClass;
import de.aetherion.dungeons.run.pool.RoomDef;
import de.aetherion.dungeons.run.pool.Side;
import de.aetherion.dungeons.run.pool.Template;

import org.junit.jupiter.api.Test;

import java.util.List;

/** The real pools of the jar read as the plugin reads them (pool version 3, CONTRACTS.md sections 1 and 1b). */
class PoolReaderTest {

    @Test
    void floorOneReadsWhole() {
        FloorPool pool = Pools.real("floor1", true);
        assertEquals(1, pool.floor);
        assertEquals("The Warden's Prison", pool.name);
        assertEquals(9, pool.gap);
        assertEquals("minecraft:deepslate_bricks", pool.seal);
        assertEquals(720, pool.parSeconds);
        assertEquals(3, pool.spine.size());
        assertEquals(List.of(RoomClass.SMALL, RoomClass.MEDIUM), pool.spine.get(0));
        assertEquals(2, pool.branches);
        assertEquals(List.of(RoomClass.SMALL), pool.branch);
        assertNotNull(pool.door);
        assertNotNull(pool.gate);
        assertEquals(24, pool.gate.ticks());
        assertEquals(3.7f, pool.gate.rise(), 1e-6);
        assertTrue(pool.rooms.size() >= 24, "the pool has its rooms: " + pool.rooms.size());
        assertEquals(List.of(), pool.problems());
        for (RoomClass cls : new RoomClass[] {RoomClass.LOBBY, RoomClass.SMALL, RoomClass.MEDIUM, RoomClass.LARGE,
                RoomClass.WARDEN, RoomClass.BOSS, RoomClass.EXIT, RoomClass.CORRIDOR}) {
            assertFalse(pool.of(cls).isEmpty(), "rooms of class " + cls);
        }
        for (RoomDef room : pool.rooms.values()) {
            Template template = room.template();
            assertEquals(room.size, template.sizeX, room.id);
            assertEquals(room.height, template.sizeY, room.id);
            if (room.cls.combat() || room.cls == RoomClass.WARDEN) {
                assertFalse(room.pads.isEmpty(), room.id + " has pads");
                assertNotNull(room.loot, room.id + " has a loot cell");
            }
            for (int[] pad : room.pads) {
                assertTrue(pad[0] >= 0 && pad[0] < room.size && pad[1] >= 0 && pad[1] < room.size, room.id);
            }
            for (PropRow prop : room.props()) {
                assertTrue(prop.cmd() >= 9000 && prop.cmd() <= 9399, room.id + " prop " + prop.cmd());
                assertTrue(prop.x() >= 0 && prop.x() <= room.size && prop.z() >= 0 && prop.z() <= room.size, room.id);
            }
        }
        assertTrue(pool.props() > 500);
    }

    @Test
    void theMarksOfTheRunAreThere() {
        FloorPool pool = Pools.real("floor1", false);
        RoomDef lobby = pool.of(RoomClass.LOBBY).get(0);
        Mark spawn = lobby.mark("spawn");
        assertNotNull(spawn);
        assertTrue(spawn.hasYaw());
        assertNotNull(lobby.mark("warden"));
        assertNull(lobby.template(), "read without the blocks");
        RoomDef warden = pool.of(RoomClass.WARDEN).get(0);
        assertNotNull(warden.mark("warden"));
        RoomDef arena = pool.of(RoomClass.BOSS).get(0);
        for (String name : new String[] {"boss", "boss_from", "gate", "gate_box", "cage", "cage_end", "pillar",
                "grate", "lane", "lamp_row"}) {
            assertTrue(arena.has(name), "the arena has the mark " + name);
        }
        assertEquals(arena.marks("cage").size(), arena.marks("cage_end").size());
        assertTrue(arena.mark("gate_box").box());
        assertTrue(arena.mark("lamp_row").box());
        assertEquals(0, arena.marks("lane").size() % 2, "lanes come in pairs of ends");
        assertTrue(arena.doors.contains(Side.MINZ) && arena.doors.contains(Side.MAXZ));
        RoomDef exit = pool.of(RoomClass.EXIT).get(0);
        assertTrue(exit.mark("exit").box());
        assertTrue(exit.marks("reliquary").size() >= 5);
        int secrets = 0;
        int shrines = 0;
        for (RoomDef room : pool.rooms.values()) {
            for (Mark secret : room.marks("secret")) {
                assertNotNull(secret.more("cache"), room.id + ": a secret names its cache");
                secrets++;
            }
            shrines += room.marks("shrine").size();
        }
        assertTrue(secrets >= 4, "secrets in the pool: " + secrets);
        assertTrue(shrines >= 1);
    }

    @Test
    void floorTwoReadsWhole() {
        FloorPool pool = Pools.real("floor2", true);
        assertEquals(2, pool.floor);
        assertEquals("The Frozen Garrison", pool.name);
        assertEquals(9, pool.gap);
        assertEquals("minecraft:packed_ice", pool.seal);
        assertEquals(960, pool.parSeconds);
        assertEquals(4, pool.spine.size());
        assertEquals(List.of(RoomClass.LARGE, RoomClass.HUGE), pool.spine.get(3));
        assertEquals(2, pool.branches);
        assertTrue(pool.rooms.size() >= 22, "the pool has its rooms: " + pool.rooms.size());
        assertEquals(List.of(), pool.problems());
        for (RoomClass cls : new RoomClass[] {RoomClass.LOBBY, RoomClass.SMALL, RoomClass.MEDIUM, RoomClass.LARGE,
                RoomClass.HUGE, RoomClass.WARDEN, RoomClass.BOSS, RoomClass.EXIT, RoomClass.CORRIDOR}) {
            assertFalse(pool.of(cls).isEmpty(), "rooms of class " + cls);
        }
        for (RoomDef room : pool.rooms.values()) {
            Template template = room.template();
            assertEquals(room.size, template.sizeX, room.id);
            assertEquals(room.height, template.sizeY, room.id);
            if (room.cls.combat() || room.cls == RoomClass.WARDEN) {
                assertFalse(room.pads.isEmpty(), room.id + " has pads");
                assertNotNull(room.loot, room.id + " has a loot cell");
            }
            for (PropRow prop : room.props()) {
                assertTrue(prop.cmd() >= 9220 && prop.cmd() <= 9299, room.id + " prop " + prop.cmd());
                assertTrue(prop.x() >= 0 && prop.x() <= room.size && prop.z() >= 0 && prop.z() <= room.size, room.id);
            }
        }
        RoomDef arena = pool.of(RoomClass.BOSS).get(0);
        assertEquals(71, arena.size);
        for (String name : new String[] {"boss", "boss_from", "gate", "gate_box", "tomb_box", "seam", "icicle",
                "anchor"}) {
            assertTrue(arena.has(name), "the arena has the mark " + name);
        }
        assertTrue(arena.mark("tomb_box").box());
        assertEquals(6, arena.marks("seam").size());
        for (Mark seam : arena.marks("seam")) {
            assertTrue(seam.box(), "a seam is a box of the lake's ice");
        }
        RoomDef exit = pool.of(RoomClass.EXIT).get(0);
        assertTrue(exit.mark("exit").box());
        assertTrue(exit.marks("reliquary").size() >= 5);
        assertNotNull(pool.of(RoomClass.LOBBY).get(0).mark("spawn"));
        assertNotNull(pool.of(RoomClass.WARDEN).get(0).mark("warden"));
        int shrines = 0;
        for (RoomDef room : pool.rooms.values()) {
            shrines += room.marks("shrine").size();
        }
        assertTrue(shrines >= 1);
        assertTrue(pool.props() > 800);
    }

    @Test
    void floorThreeReadsWhole() {
        FloorPool pool = Pools.real("floor3", true);
        assertEquals(3, pool.floor);
        assertEquals("The Throne of Ashes", pool.name);
        assertEquals(11, pool.gap);
        assertEquals("minecraft:polished_blackstone_bricks", pool.seal);
        assertEquals(1320, pool.parSeconds);
        assertEquals(6, pool.spine.size());
        assertEquals(List.of(RoomClass.HUGE), pool.spine.get(5));
        assertEquals(3, pool.branches);
        assertEquals(List.of(RoomClass.MEDIUM), pool.branch);
        assertTrue(pool.rooms.size() >= 22, "the pool has its rooms: " + pool.rooms.size());
        assertEquals(List.of(), pool.problems());
        for (RoomClass cls : new RoomClass[] {RoomClass.LOBBY, RoomClass.MEDIUM, RoomClass.LARGE, RoomClass.HUGE,
                RoomClass.WARDEN, RoomClass.BOSS, RoomClass.EXIT, RoomClass.CORRIDOR}) {
            assertFalse(pool.of(cls).isEmpty(), "rooms of class " + cls);
        }
        for (RoomDef room : pool.rooms.values()) {
            Template template = room.template();
            assertEquals(room.size, template.sizeX, room.id);
            assertEquals(room.height, template.sizeY, room.id);
            if (room.cls.combat() || room.cls == RoomClass.WARDEN) {
                assertFalse(room.pads.isEmpty(), room.id + " has pads");
                assertNotNull(room.loot, room.id + " has a loot cell");
            }
            for (PropRow prop : room.props()) {
                assertTrue(prop.cmd() >= 9300 && prop.cmd() <= 9389, room.id + " prop " + prop.cmd());
                assertTrue(prop.x() >= 0 && prop.x() <= room.size && prop.z() >= 0 && prop.z() <= room.size, room.id);
            }
        }
        RoomDef arena = pool.of(RoomClass.BOSS).get(0);
        assertEquals(97, arena.size);
        for (String name : new String[] {"boss", "boss_from", "throne", "gate", "gate_box", "platform", "causeway",
                "ring1", "ring2", "lance", "decree"}) {
            assertTrue(arena.has(name), "the arena has the mark " + name);
        }
        assertEquals(6, arena.marks("ring1").size());
        assertEquals(6, arena.marks("ring2").size());
        assertEquals(2, arena.marks("causeway").size());
        assertEquals(8, arena.marks("lance").size());
        assertEquals(4, arena.marks("decree").size());
        for (String ring : new String[] {"ring1", "ring2", "causeway", "platform"}) {
            for (Mark box : arena.marks(ring)) {
                assertTrue(box.box(), ring + " is a box");
            }
        }
        for (Mark lance : arena.marks("lance")) {
            assertTrue(lance.hasYaw(), "a lance names its way");
        }
        assertTrue(arena.doors.contains(Side.MINZ) && arena.doors.contains(Side.MAXZ));
        RoomDef exit = pool.of(RoomClass.EXIT).get(0);
        assertTrue(exit.mark("exit").box());
        assertTrue(exit.marks("reliquary").size() >= 5);
        assertNotNull(pool.of(RoomClass.LOBBY).get(0).mark("spawn"));
        assertNotNull(pool.of(RoomClass.WARDEN).get(0).mark("warden"));
        int shrines = 0;
        for (RoomDef room : pool.rooms.values()) {
            shrines += room.marks("shrine").size();
        }
        assertTrue(shrines >= 1);
        assertTrue(pool.props() > 1000);
    }

    @Test
    void theHubReadsWithItsMarksAndGates() {
        FloorPool hub = Pools.real("hub", true);
        assertEquals(0, hub.floor);
        assertEquals(1, hub.rooms.size());
        RoomDef room = hub.of(RoomClass.HUB).get(0);
        assertNotNull(room.template());
        for (String name : new String[] {"arrival", "return_box", "keeper", "scribe", "station", "door_f1", "door_f2",
                "door_f3", "records_wall", "gather"}) {
            assertTrue(room.has(name), "the hub has the mark " + name);
        }
        assertTrue(room.mark("return_box").box());
        for (int floor = 1; floor <= 3; floor++) {
            assertNotNull(hub.gates.get(floor), "the gate of floor " + floor);
        }
        assertFalse(room.props().isEmpty());
    }

    @Test
    void aFloorWithoutAPoolSaysSo() {
        assertTrue(PoolReader.exists(PoolReader.classpath(getClass().getClassLoader(), "structures/floor1")));
        assertTrue(PoolReader.exists(PoolReader.classpath(getClass().getClassLoader(), "structures/floor2")));
        assertTrue(PoolReader.exists(PoolReader.classpath(getClass().getClassLoader(), "structures/floor3")));
        assertFalse(PoolReader.exists(PoolReader.classpath(getClass().getClassLoader(), "structures/floor9")));
    }
}
