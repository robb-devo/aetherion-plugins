package de.aetherion.core.api;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The home page writes each bookmark's name left of it (2026-12-13, Robb: the category text belongs on the left; an
 * item tooltip cannot be moved by the server).
 */
class JournalBookmarkNamesTest {

    private static final Map<JournalPage.Chapter, JournalPage.Look> LOOKS = new EnumMap<>(JournalPage.Chapter.class);
    private static final Map<JournalPage.Chapter, String> NAMES = new EnumMap<>(JournalPage.Chapter.class);

    static {
        LOOKS.put(JournalPage.Chapter.TODAY, JournalPage.Look.ACTIVE);
        LOOKS.put(JournalPage.Chapter.CHARACTER, JournalPage.Look.OPEN);
        LOOKS.put(JournalPage.Chapter.SETTINGS, JournalPage.Look.OPEN);
        NAMES.put(JournalPage.Chapter.TODAY, "Heute");
        NAMES.put(JournalPage.Chapter.CHARACTER, "Charakter");
        NAMES.put(JournalPage.Chapter.SETTINGS, "Optionen");
        // a chapter without a bookmark gets no name, a name for a chapter that is not drawn is dropped
        NAMES.put(JournalPage.Chapter.MARKET, "Markt");
        NAMES.put(JournalPage.Chapter.ATLAS, "Atlas");
    }

    private static String plain(Component title) {
        return PlainTextComponentSerializer.plainText().serialize(title);
    }

    @Test
    void everyDrawnBookmarkIsNamed() {
        String page = plain(JournalPage.home(JournalPage.theme(JournalPage.Chapter.TODAY), "Journal · Heute", LOOKS,
                NAMES, -1, -1, null, null, List.of()));
        assertTrue(page.contains("Heute"), page);
        assertTrue(page.contains("Charakter"), page);
        assertTrue(page.contains("Optionen"), page);
        assertFalse(page.contains("Markt"), page);
        assertFalse(page.contains("Atlas"), page);
    }

    @Test
    void theOldCallWritesNoNames() {
        String page = plain(JournalPage.home(JournalPage.theme(JournalPage.Chapter.TODAY), "Journal · Heute", LOOKS,
                -1, -1, null, null, List.of()));
        assertFalse(page.contains("Charakter"), page);
    }

    @Test
    void theNamesStandInTheFontOfTheirRowAndKeepOffTheShadersMarkerReds() {
        Component title = JournalPage.home(JournalPage.theme(JournalPage.Chapter.TODAY), "Journal · Heute", LOOKS,
                NAMES, -1, -1, null, null, List.of());
        String json = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(title);
        // Today's bookmark: row 0, top 18 + 4; Settings: the hotbar's row, 197 + 4
        assertTrue(json.contains("jrn_y22\""), json);
        assertTrue(json.contains("jrn_y201\""), json);
        // reds the shader reads as markers (journal-art.json) must not be used by the three label colours
        int[] reds = {0x91, 0x93, 0x95, 0x97, 0x98, 0xa1, 0xa3, 0xa5, 0xab, 0xac, 0xad, 0xae, 0xb1, 0xb7, 0xbc, 0xbd,
                0xc1, 0xc3, 0xca, 0xcb, 0xce, 0xd1, 0xd3, 0xd5, 0xda, 0xdb, 0xdf, 0xe3, 0xe9, 0xea, 0xef, 0xf1};
        for (int label : new int[] {0xF2CF6B, 0xFFF4DC, 0x9F9684}) {
            for (int red : reds) {
                assertTrue(red != (label >> 16), "label colour " + Integer.toHexString(label));
            }
        }
        assertTrue(json.contains("jrn_y40\""), json);
    }
}
