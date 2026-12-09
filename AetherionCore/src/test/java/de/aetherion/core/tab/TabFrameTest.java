package de.aetherion.core.tab;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TabFrameTest {

    private static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    @Test
    void headerHasNineLinesWithTheNameOnLineSeven() {
        String[] lines = plain(TabFrame.buildHeader("HUB")).split("\n", -1);
        assertEquals(TabFrame.HEAD_LINES, lines.length);
        assertEquals(String.valueOf(TabFrame.HEAD), lines[0]);
        assertEquals("" + TabFrame.WORD_LEFT + TabFrame.BACK_ONE + TabFrame.WORD_RIGHT, lines[1]);
        assertEquals("HUB", lines[TabFrame.NAME_LINE]);
        for (int i = 2; i < lines.length; i++) {
            if (i != TabFrame.NAME_LINE) {
                assertEquals(" ", lines[i], "every other line keeps a space so the client keeps the line");
            }
        }
    }

    @Test
    void footerCarriesCountPingAndBars() {
        String[] lines = plain(TabFrame.buildFooter(12, 23, 4)).split("\n", -1);
        assertEquals(TabFrame.FOOT_LINES, lines.length);
        assertEquals(String.valueOf(TabFrame.FOOT), lines[0]);
        assertTrue(lines[1].contains("12 ONLINE"));
        assertTrue(lines[1].contains("23 MS"));
        assertTrue(lines[1].indexOf((char) (TabFrame.PING + 3)) >= 0);
    }

    @Test
    void pingBars() {
        assertEquals(4, TabFrame.bars(0));
        assertEquals(4, TabFrame.bars(60));
        assertEquals(3, TabFrame.bars(61));
        assertEquals(2, TabFrame.bars(250));
        assertEquals(1, TabFrame.bars(251));
        assertEquals(1, TabFrame.bars(-1));
    }

    @Test
    void namesFitThePlaque() {
        assertEquals("HUB", TabFrame.lettering(TabFrame.roleName("hub")));
        assertEquals("MORNINGBELL", TabFrame.lettering(TabFrame.roleName("mmo-t")));
        assertEquals("THE REALM", TabFrame.lettering(TabFrame.roleName("MMO-R")));
        assertEquals("GRUNE INSEL", TabFrame.lettering("Grüne_Insel!"));
        assertTrue(TabFrame.lettering("A VERY LONG SERVER NAME INDEED").length() <= TabFrame.NAME_MAX);
    }
}
