package de.aetherion.core.api;

import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Journal's bookmark hot spots for the Lullvane client, and their wire format (LvHotspots in the mod). */
class ClientHotspotsTest {

    @Test
    void everyBookmarkButTheOpenOneIsASpotReachingItsName() {
        Map<JournalPage.Chapter, JournalPage.Look> tabs = new EnumMap<>(JournalPage.Chapter.class);
        tabs.put(JournalPage.Chapter.TODAY, JournalPage.Look.ACTIVE);
        tabs.put(JournalPage.Chapter.CHARACTER, JournalPage.Look.OPEN);
        tabs.put(JournalPage.Chapter.SETTINGS, JournalPage.Look.NEXT);
        Map<JournalPage.Chapter, String> names = new EnumMap<>(JournalPage.Chapter.class);
        names.put(JournalPage.Chapter.TODAY, "Heute");
        names.put(JournalPage.Chapter.CHARACTER, "Charakter");
        names.put(JournalPage.Chapter.SETTINGS, "Optionen");
        List<ClientHotspots.Spot> spots = JournalPage.homeSpots(tabs, names);
        assertEquals(2, spots.size());
        ClientHotspots.Spot character = spots.get(0);
        assertEquals(JournalPage.tabSlot(JournalPage.Chapter.CHARACTER), character.slot());
        // the name ends at -25 and is wider than the 3 px left of the tail: the hit area starts left of it
        assertTrue(character.x() < -25 - 30, "x " + character.x());
        assertEquals(25, character.x() + character.w());
        assertEquals(35, character.y());          // row 1: slot top 36, one above
        assertEquals(18, character.h());
        assertEquals(-17, character.glowX());
        assertEquals(37, character.glowY());
        ClientHotspots.Spot settings = spots.get(1);
        assertEquals(81, settings.slot());         // the hotbar's first slot
        assertEquals(-10, settings.glowX());
    }

    @Test
    void wireFormat() {
        byte[] data = ClientHotspots.encode(List.of(new ClientHotspots.Spot(9, -80, 35, 105, 18, -17, 37, 39, 14)));
        ByteBuffer in = ByteBuffer.wrap(data);
        assertEquals(1, in.get());
        assertEquals(1, in.get());
        short[] want = {9, -80, 35, 105, 18, -17, 37, 39, 14, 0, 0};
        for (short v : want) {
            assertEquals(v, in.getShort());
        }
        assertEquals(0, in.remaining());
    }
}
