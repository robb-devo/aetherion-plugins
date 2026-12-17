package de.aetherion.dungeons.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.dungeons.run.Grade;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/** The player's record (the player data part deep_runs) and the server's records. */
class DataTest {

    private static final Logger LOG = Logger.getLogger("test");

    @Test
    void aRecordKeepsTheBestAndGoesThroughItsText() {
        DeepRuns.Entry entry = new DeepRuns.Entry(0, 0, null).with(800, Grade.C).with(700, Grade.B).with(900, Grade.A);
        assertEquals(new DeepRuns.Entry(3, 700, Grade.A), entry);
        String text = DeepRuns.toYaml(Map.of(1, entry, 2, new DeepRuns.Entry(1, 1234, null)));
        Map<Integer, DeepRuns.Entry> back = DeepRuns.fromYaml(text);
        assertEquals(entry, back.get(1));
        assertEquals(new DeepRuns.Entry(1, 1234, null), back.get(2));
        assertTrue(DeepRuns.fromYaml("").isEmpty());
        assertTrue(DeepRuns.fromYaml("not: [yaml").isEmpty());
        assertTrue(DeepRuns.fromYaml("floors: {x: {clears: 1}}").isEmpty());
    }

    @Test
    void floorsOpenOneAfterTheOtherAndTheRecordTravels(@TempDir File folder) {
        DeepRuns here = new DeepRuns(folder, LOG);
        UUID player = UUID.randomUUID();
        assertEquals("deep_runs", here.id());
        assertNull(here.export(player));
        assertTrue(here.open(player, 1));
        assertFalse(here.open(player, 2));
        here.record(player, 1, 650, Grade.A);
        assertTrue(here.cleared(player, 1));
        assertTrue(here.open(player, 2));
        assertFalse(here.open(player, 3));
        // another backend takes the text in; a fresh start reads the file
        DeepRuns there = new DeepRuns(new File(folder, "other"), LOG);
        there.importData(player, here.export(player));
        assertEquals(new DeepRuns.Entry(1, 650, Grade.A), there.entry(player, 1));
        DeepRuns restarted = new DeepRuns(folder, LOG);
        assertEquals(new DeepRuns.Entry(1, 650, Grade.A), restarted.entry(player, 1));
        here.forget(player);
        assertTrue(here.cleared(player, 1), "the file still knows");
    }

    @Test
    void theFirstWordsAreSaidOnceAndTravelWithTheRecord(@TempDir File folder) {
        DeepRuns here = new DeepRuns(folder, LOG);
        UUID player = UUID.randomUUID();
        assertFalse(here.heard(player, "keeper"));
        assertTrue(here.hear(player, "keeper"));
        assertFalse(here.hear(player, "keeper"), "only the first time counts");
        assertTrue(here.heard(player, "keeper"));
        assertFalse(here.heard(player, "warden"));
        String text = here.export(player);
        assertTrue(text != null && text.contains("heard"), "a newcomer who only listened still has a record");
        here.record(player, 1, 700, Grade.B);
        DeepRuns there = new DeepRuns(new File(folder, "other"), LOG);
        there.importData(player, here.export(player));
        assertTrue(there.heard(player, "keeper"));
        assertTrue(there.cleared(player, 1));
        here.forget(player);
        assertTrue(new DeepRuns(folder, LOG).heard(player, "keeper"), "the file keeps it");
        assertTrue(here.heard(player, "keeper"));
        assertTrue(DeepRuns.heardFromYaml("not: [yaml").isEmpty());
        assertTrue(DeepRuns.heardFromYaml(DeepRuns.toYaml(Map.of())).isEmpty());
    }

    @Test
    void theServerKeepsTheFastestParties(@TempDir File folder) {
        List<Records.Row> rows = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            Records.insert(rows, new Records.Row(List.of("p" + i), 1000 - i * 10, Grade.B, "2026-12-16"), Records.KEEP);
        }
        assertEquals(Records.KEEP, rows.size());
        assertEquals(870, rows.get(0).seconds());
        assertFalse(Records.insert(rows, new Records.Row(List.of("slow"), 5000, Grade.D, "2026-12-16"), Records.KEEP));
        Records records = new Records(folder, LOG);
        assertTrue(records.top(1, 5).isEmpty());
        records.add(1, new Records.Row(List.of("Ada", "Bo"), 640, Grade.A, "2026-12-16"));
        records.add(1, new Records.Row(List.of("Cy"), 600, Grade.S, "2026-12-16"));
        Records again = new Records(folder, LOG);
        assertEquals(2, again.top(1, 5).size());
        assertEquals(List.of("Cy"), again.top(1, 1).get(0).names());
        assertEquals(Grade.A, again.top(1, 5).get(1).grade());
        assertTrue(again.top(2, 5).isEmpty());
    }
}
