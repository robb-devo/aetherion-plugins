package de.aetherion.core.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The quiet places of {@link ParticleDiet}: whole columns of one world, edges included, nothing beyond. */
class ParticleDietQuietTest {

    @Test
    void aQuietPlaceHoldsItsWholeColumnsAndNothingElse() {
        ParticleDiet.quiet("test place", "world", -40, 10, 120, 300);
        assertTrue(ParticleDiet.quietAt("world", 0.5, 100.5));
        assertTrue(ParticleDiet.quietAt("WORLD", -40.0, 10.0), "the first column counts, world names ignore case");
        assertTrue(ParticleDiet.quietAt("world", 120.99, 300.99), "the last column counts to its far edge");
        assertFalse(ParticleDiet.quietAt("world", 121.0, 100.0));
        assertFalse(ParticleDiet.quietAt("world", -40.01, 100.0));
        assertFalse(ParticleDiet.quietAt("world", 0.0, 9.99));
        assertFalse(ParticleDiet.quietAt("lullveins", 0.5, 100.5), "another world is never quiet");
        assertFalse(ParticleDiet.quietAt(null, 0.5, 100.5));
    }

    @Test
    void aPlaceNamedByItsColumnsIsQuietOnlyWhereTheyAreMarked() {
        // three columns wide, two rows: x 500..502, z 900..901; marked: (500,900), (502,900), (501,901)
        boolean[] columns = {true, false, true, false, true, false};
        ParticleDiet.quiet("shaped place", "world", 500, 900, 3, columns);
        columns[1] = true;      // the place keeps its own copy
        assertTrue(ParticleDiet.quietAt("world", 500.2, 900.9));
        assertFalse(ParticleDiet.quietAt("world", 501.5, 900.5), "an unmarked column inside the rectangle is not quiet");
        assertTrue(ParticleDiet.quietAt("world", 502.99, 900.0));
        assertTrue(ParticleDiet.quietAt("world", 501.0, 901.99));
        assertFalse(ParticleDiet.quietAt("world", 500.5, 901.5));
        assertFalse(ParticleDiet.quietAt("world", 503.0, 900.5), "past the last column");
        assertFalse(ParticleDiet.quietAt("world", 499.99, 900.5));
        assertFalse(ParticleDiet.quietAt("world", 501.5, 902.0), "past the last row");
        ParticleDiet.quiet("ragged place", "world", 0, 0, 4, new boolean[6]);
        assertFalse(ParticleDiet.quietAt("world", 0.5, 0.5), "a table that is not whole rows names nothing");
    }

    @Test
    void namingAPlaceAgainReplacesIt() {
        ParticleDiet.quiet("moved place", "world", 1000, 1000, 1010, 1010);
        assertTrue(ParticleDiet.quietAt("world", 1005.0, 1005.0));
        ParticleDiet.quiet("moved place", "world", 2010, 2010, 2000, 2000);
        assertFalse(ParticleDiet.quietAt("world", 1005.0, 1005.0));
        assertTrue(ParticleDiet.quietAt("world", 2005.0, 2005.0), "corners may be given in any order");
    }
}
