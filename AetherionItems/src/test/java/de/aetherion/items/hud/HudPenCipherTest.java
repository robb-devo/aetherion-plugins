package de.aetherion.items.hud;

import de.aetherion.items.world.HollowPlace;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudPenCipherTest {

    @Test
    void theHollowsNameFlickersInGlyphsOfOneWidth() {
        String a = HudPen.cipher("THE HOLLOW", 1);
        String b = HudPen.cipher("THE HOLLOW", 2);
        assertEquals(10, a.length());
        assertEquals(' ', a.charAt(3), "the words keep their shape");
        assertNotEquals(a, b, "a new frame, new glyphs");
        assertEquals(HudPen.bigWidth(a), HudPen.bigWidth(b), "the plate does not twitch");
        for (char c : a.toCharArray()) {
            assertTrue(c == ' ' || HudPen.bigDrawable(c));
        }
        String label = HudPen.bigLabel(HollowPlace.NAME);
        assertEquals(10, label.length());
        assertFalse(label.contains("HOLLOW") && label.startsWith("THE"), "never readable");
    }
}
