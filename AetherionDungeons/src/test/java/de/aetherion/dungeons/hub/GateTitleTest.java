package de.aetherion.dungeons.hub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.core.api.TextWidth;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.junit.jupiter.api.Test;

/** The gate titles over the Undercroft's doors: what they say, their colours and how big they get. */
class GateTitleTest {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder().character('§')
            .hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private static String plain(String legacy) {
        return PlainTextComponentSerializer.plainText().serialize(LEGACY.deserialize(legacy));
    }

    @Test
    void theNameReadsInCapitalsAndRunsFromOneColourToTheOther() {
        String name = GateTitle.name(1, "The Warden's Prison");
        assertEquals("THE WARDEN'S PRISON", plain(name));
        GateTitle.Look iron = GateTitle.look(1);
        assertTrue(name.startsWith(GateTitle.hex(iron.from()) + "§lT"), name);
        assertTrue(name.endsWith(GateTitle.hex(iron.to()) + "§lN"), name);
        assertEquals("Das Gefängnis des Wärters".toUpperCase(java.util.Locale.ROOT),
                plain(GateTitle.name(1, "Das Gefängnis des Wärters")));
    }

    @Test
    void theNumberLineIsSpacedOutInBothLanguages() {
        assertEquals("✦  F L O O R   I I I  ✦", plain(GateTitle.number(3, false)));
        assertEquals("✦  E B E N E   I  ✦", plain(GateTitle.number(1, true)));
        assertEquals("IV", GateTitle.roman(4));
    }

    @Test
    void hexIsTheRepeatedCharacterForm() {
        assertEquals("§x§e§0§4§e§2§6", GateTitle.hex(0xE04E26));
        assertEquals(0x808080, GateTitle.mix(0x000000, 0xFFFFFF, 0.5));
    }

    @Test
    void aLongNameShrinksToStayOverItsArch() {
        String shortName = GateTitle.name(3, "Der Aschenthron");
        String longName = GateTitle.name(1, "Das Gefängnis des Wärters");
        float big = GateTitle.scale(TextWidth.legacy(shortName), shortName.length(), 2.4, 8.0);
        float small = GateTitle.scale(TextWidth.legacy(longName), longName.length(), 2.4, 8.0);
        assertEquals(2.4f, big, 1e-6);
        assertTrue(small < 2.4f, "long names get smaller: " + small);
        int px = TextWidth.legacy(longName);
        assertTrue(px > 0, "the width is known");
        assertTrue(px * small / 40.0 <= 8.0 + 1e-6, "stays 8 blocks wide");
        // bold counts one pixel a letter more
        assertEquals(TextWidth.legacy("AB") + 2, TextWidth.legacy(GateTitle.gradient("AB", 0, 0, true)));
    }
}
