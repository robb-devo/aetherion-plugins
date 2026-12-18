package de.aetherion.items.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HollowPlaceTest {

    @Test
    void theTunnelAndTheRoomAreTheHollowTheSlopeIsNot() {
        assertTrue(HollowPlace.columns() > 900, "hollow.cols is in the jar");
        assertTrue(HollowPlace.inside(-390, 46, -79), "the white room inside its door");
        assertTrue(HollowPlace.inside(-403, 72, -95), "the gallery along the cliff");
        assertFalse(HollowPlace.inside(-390, 77, -79), "the slope above the room");
        assertFalse(HollowPlace.inside(-395, 77, -83), "the mouth in daylight");
        assertFalse(HollowPlace.inside(0, 64, 0), "the capital");
    }

    @Test
    void theNameIsACipher() {
        assertTrue(HollowPlace.cipher(HollowPlace.NAME));
        assertFalse(HollowPlace.cipher("Skyreach"));
    }
}
