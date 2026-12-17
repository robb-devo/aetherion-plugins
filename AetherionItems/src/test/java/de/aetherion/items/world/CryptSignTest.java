package de.aetherion.items.world;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The sign over the Crypt's gate: English, German for whoever chose it (never by the client's locale). */
class CryptSignTest {

    private static String plain(boolean german) {
        return PlainTextComponentSerializer.plainText().serialize(CryptHologramService.text(german));
    }

    @Test
    void theSignReadsInBothLanguages() {
        assertEquals("The Crypt\nDanger · something stronger waits below", plain(false));
        assertEquals("Die Krypta\nGefahr · Stärkeres lauert in der Tiefe", plain(true));
    }
}
