package de.aetherion.core.tab;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TabFrameTest {

    private static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    @Test
    void headerCarriesWordmarkNameAndWidthGlyph() {
        String[] lines = plain(TabFrame.buildHeader("HUB")).split("\n", -1);
        assertEquals(TabFrame.HEAD_LINES, lines.length);
        assertEquals(String.valueOf(TabFrame.WORD), lines[0]);
        assertEquals(TabFrame.RULE_LEFT + " HUB " + TabFrame.RULE_RIGHT, lines[TabFrame.NAME_LINE]);
        assertEquals(String.valueOf(TabFrame.HEAD), lines[TabFrame.HEAD_LINES - 1]);
        for (int i = 1; i < lines.length - 1; i++) {
            if (i != TabFrame.NAME_LINE) {
                assertEquals(" ", lines[i], "every other line keeps a space so the client keeps the line");
            }
        }
    }

    @Test
    void footerCarriesCountPingAndBars() {
        String[] lines = plain(TabFrame.buildFooter(12, 23, 4)).split("\n", -1);
        assertEquals(TabFrame.FOOT_LINES, lines.length);
        assertTrue(lines[0].contains("12 ONLINE"));
        assertTrue(lines[0].contains("23 MS"));
        assertTrue(lines[0].indexOf((char) (TabFrame.PING + 3)) >= 0);
        assertEquals(" ", lines[1]);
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

    /**
     * With {@code -Dtab.samples=<file>}: the UI probe's tab pages (ci/ui-probe, pages named tab_*), one line
     * {@code <name> 1\t<JSON>} each, the JSON's first child the header and its second the footer.
     */
    @Test
    void writesProbeSamples() throws IOException {
        String file = System.getProperty("tab.samples");
        if (file == null || file.isBlank()) {
            return;
        }
        StringBuilder out = new StringBuilder();
        String[][] pages = {{"tab_hub", "HUB"}, {"tab_realm", "THE REALM"}, {"tab_morningbell", "MORNINGBELL"}};
        for (String[] page : pages) {
            Component both = Component.text("")
                    .append(TabFrame.buildHeader(page[1]))
                    .append(TabFrame.buildFooter(7, 42, TabFrame.bars(42)));
            out.append(page[0]).append(" 1\t").append(GsonComponentSerializer.gson().serialize(both)).append('\n');
        }
        Files.writeString(Path.of(file), out.toString(), StandardCharsets.UTF_8);
    }
}
