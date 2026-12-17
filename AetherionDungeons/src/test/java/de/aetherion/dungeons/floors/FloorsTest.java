package de.aetherion.dungeons.floors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.dungeons.data.Records;
import de.aetherion.dungeons.run.Grade;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

/** The floors on servers of their own: the party's ticket, the floors' state, the shared records. */
class FloorsTest {

    private static final Logger LOG = Logger.getLogger("test");
    private static final UUID ADA = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID BO = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID CY = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    @Test
    void aTicketGoesThroughItsText() {
        Ticket ticket = new Ticket("f2-x", 2, ADA, List.of(ADA, BO), 42L, 1000L, 2000L);
        Ticket back = Ticket.parse("f2-x", ticket.toYaml());
        assertEquals(ticket, back);
        assertTrue(back.has(BO));
        assertFalse(back.has(CY));
        Ticket noSeed = Ticket.parse("y", new Ticket("y", 1, BO, List.of(ADA), null, 1L, 2L).toYaml());
        assertNull(noSeed.seed());
        // the leader always leads the list
        assertEquals(List.of(BO, ADA), noSeed.members());
        assertNull(Ticket.parse("z", "floor: 0"));
        assertNull(Ticket.parse("z", "not: [yaml"));
    }

    @Test
    void theUndercroftOpensAndTheFloorTakesInAndEnds(@TempDir File root) {
        DeepFolder undercroft = new DeepFolder(root, LOG);
        DeepFolder floor = new DeepFolder(root, LOG);
        Ticket ticket = undercroft.open(1, ADA, List.of(BO, ADA), null, 60_000L);
        assertEquals(List.of(ADA, BO), ticket.members());
        assertTrue(undercroft.open(ticket.id()));
        assertEquals(ticket, floor.openTicketOf(BO, 1));
        assertNull(floor.openTicketOf(BO, 2));
        assertNull(floor.openTicketOf(CY, 1));

        // the floor's server is up with one run of three, the door just opened is not taken in yet
        floor.state(new DeepFolder.FloorState(1, System.currentTimeMillis(), 1, 3, 1, 2, List.of()));
        DeepFolder.FloorState state = undercroft.state(1);
        assertTrue(state.alive(System.currentTimeMillis(), 20_000L));
        assertFalse(state.alive(System.currentTimeMillis() + 60_000L, 20_000L));
        assertEquals(2, state.busy(undercroft.openTickets(1)));
        floor.state(new DeepFolder.FloorState(1, System.currentTimeMillis(), 2, 3, 0, 3, List.of(ticket.id())));
        assertEquals(2, undercroft.state(1).busy(undercroft.openTickets(1)));
        assertNull(undercroft.state(3));

        // the run is over: the door falls, the party is formed again from the ended ticket
        floor.end(ticket.id());
        assertFalse(undercroft.open(ticket.id()));
        assertNull(floor.openTicketOf(ADA, 1));
        Ticket recent = undercroft.recentTicketOf(BO, DeepFolder.ENDED_KEEP_MS);
        assertNotNull(recent);
        assertEquals(ticket.id(), recent.id());
        assertEquals(0, undercroft.sweep());

        // a door that fell shut before anyone went through leaves nothing behind
        Ticket shut = undercroft.open(2, CY, List.of(), null, 60_000L);
        undercroft.drop(shut.id());
        assertFalse(undercroft.open(shut.id()));
        assertNull(undercroft.recentTicketOf(CY, DeepFolder.ENDED_KEEP_MS));
    }

    @Test
    void theFloorsShareTheRecordsWall(@TempDir File folder) {
        File legacy = new File(folder, "own");
        Records old = new Records(legacy, LOG);
        old.add(1, new Records.Row(List.of("Ada"), 700, Grade.B, "2026-12-17"));
        old.add(3, new Records.Row(List.of("Bo"), 1900, Grade.C, "2026-12-17"));
        File shared = new File(folder, "deep/records");

        // the Undercroft's server takes its old list over once
        Records wall = Records.shared(shared, new File(legacy, "records.yml"), LOG);
        assertEquals(700, wall.top(1, 1).get(0).seconds());
        assertEquals(1900, wall.top(3, 1).get(0).seconds());
        assertTrue(new File(shared, "floor1.yml").isFile());

        // floor 1's server writes a faster clear into its own file; the wall sees it on its next look
        Records floorOne = Records.shared(shared, null, LOG);
        assertTrue(floorOne.add(1, new Records.Row(List.of("Cy", "Ada"), 640, Grade.A, "2026-12-17")));
        assertTrue(new File(shared, "floor1.yml").setLastModified(System.currentTimeMillis() + 5_000L));
        assertTrue(wall.refresh());
        assertEquals(640, wall.top(1, 1).get(0).seconds());
        assertEquals(2, wall.top(1, 5).size());
        assertFalse(wall.refresh());
        // floor 3's rows were left alone
        assertEquals(1900, wall.top(3, 1).get(0).seconds());

        // a second start does not copy the old list again
        Records again = Records.shared(shared, new File(legacy, "records.yml"), LOG);
        assertEquals(2, again.top(1, 5).size());
    }
}
