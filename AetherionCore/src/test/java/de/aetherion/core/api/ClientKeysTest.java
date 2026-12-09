package de.aetherion.core.api;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientKeysTest {

    private static void str(ByteArrayOutputStream out, String s) {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        out.write(b.length);
        out.writeBytes(b);
    }

    private static byte[] report(int version, String... triples) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(version);
        out.write(triples.length / 3);
        for (String s : triples) {
            str(out, s);
        }
        return out.toByteArray();
    }

    @Test
    void readsWhatTheClientWrites() {
        Map<String, ClientKeys.Key> keys = ClientKeys.parse(report(1,
                "key.sneak", "key.keyboard.c", "C",
                "key.swapOffhand", "key.mouse.4", "Button 4",
                "key.drop", "key.keyboard.unknown", "Not Bound"));
        assertEquals(3, keys.size());
        assertEquals("C", keys.get("key.sneak").label());
        assertEquals("key.mouse.4", keys.get("key.swapOffhand").key());
        assertTrue(keys.get("key.drop").unbound());
    }

    @Test
    void dropsWhatDoesNotParse() {
        assertNull(ClientKeys.parse(new byte[0]));
        assertNull(ClientKeys.parse(report(2, "key.sneak", "key.keyboard.c", "C")), "another version");
        byte[] good = report(1, "key.sneak", "key.keyboard.c", "C");
        byte[] trailing = java.util.Arrays.copyOf(good, good.length + 1);
        assertNull(ClientKeys.parse(trailing), "bytes after the last key");
        assertNull(ClientKeys.parse(java.util.Arrays.copyOf(good, good.length - 1)), "cut short");
        assertNull(ClientKeys.parse(new byte[]{1, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x7F}), "a count of millions");
    }

    @Test
    void leavesOutABindingThatIsNotOne() {
        Map<String, ClientKeys.Key> keys = ClientKeys.parse(report(1,
                "§cboom", "key.keyboard.c", "C",
                "key.jump", "KEY WITH SPACES", "X",
                "key.sprint", "key.keyboard.r", "R"));
        assertEquals(1, keys.size());
        assertEquals("R", keys.get("key.sprint").label());
    }

    @Test
    void cleansTheKeyName() {
        assertEquals("C", ClientKeys.clean("§kC"));
        assertEquals("swap", ClientKeys.clean("{swap}"));
        assertEquals("Ö", ClientKeys.clean("Ö"));
        assertEquals("", ClientKeys.clean("\u0416\u0001"));
        assertEquals(14, ClientKeys.clean("A very long name of a key").length());
    }

    @Test
    void namesTheKeysWithoutACharacter() {
        assertEquals("Leertaste", ClientKeys.named("key.keyboard.space", true));
        assertEquals("Ctrl", ClientKeys.named("key.keyboard.left.control", false));
        assertEquals("Rechtsklick", ClientKeys.named("key.mouse.right", true));
        assertNull(ClientKeys.named("key.keyboard.z", true), "a letter is the client's to name (layout)");
    }
}
