package de.aetherion.core.network;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CarriedTagsTest {

    @Test
    void onlyTheLullveinsMarksTravel() {
        assertTrue(CarriedTags.carried("aetherionmining:lull_seen"));
        assertTrue(CarriedTags.carried("aetherionmining:lull_run_pillars"));
        assertFalse(CarriedTags.carried("aetherionmining:tunnel_help"));
        assertFalse(CarriedTags.carried("aetheriontutorial:lull_seen"));
        assertFalse(CarriedTags.carried(null));
    }

    @Test
    void aLineReadsBackAsWritten() {
        CarriedTags.Mark mark = CarriedTags.parse(CarriedTags.line("aetherionmining:lull_hunt_day", 'L', 20435L));
        assertEquals("aetherionmining:lull_hunt_day", mark.key());
        assertEquals('L', mark.type());
        assertEquals("20435", mark.value());
    }

    @Test
    void aStringMayHoldTheSeparator() {
        CarriedTags.Mark mark = CarriedTags.parse("aetherionmining:lull_note|S|a|b|c");
        assertEquals("a|b|c", mark.value());
    }

    @Test
    void foreignOrBrokenLinesAreSkipped() {
        assertNull(CarriedTags.parse("aetherionitems:coins|I|5"));
        assertNull(CarriedTags.parse("aetherionmining:lull_seen|X|1"));
        assertNull(CarriedTags.parse("aetherionmining:lull_seen|B"));
        assertNull(CarriedTags.parse("|B|1"));
        assertNull(CarriedTags.parse(null));
    }

    @Test
    void aPartialSnapshotNeverOverwritesWhatIsHere() {
        assertTrue(CarriedTags.takes(true, true));
        assertTrue(CarriedTags.takes(true, false));
        assertTrue(CarriedTags.takes(false, false));
        assertFalse(CarriedTags.takes(false, true));
    }

    @Test
    void theMarkerIsNotCarriedItself() {
        assertFalse(CarriedTags.carried(CarriedTags.MARKER.asString()));
    }
}
