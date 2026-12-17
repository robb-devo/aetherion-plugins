package de.aetherion.core.world.scene;

import de.aetherion.core.world.scene.SceneBook.Lamp;
import de.aetherion.core.world.scene.SceneBook.Part;
import de.aetherion.core.world.scene.SceneBook.Rig;
import de.aetherion.core.world.scene.SceneBook.Scene;
import de.aetherion.core.world.scene.SceneClock.Pose;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reading scenes.json as scenes.py writes it. */
class SceneBookTest {

    static final String BOOK = """
            {"version": 1, "item": "minecraft:turtle_scute",
             "lamps": [{"at": [10, 70, -5], "prop": [10.5, 69, -4.5], "lit": 8601, "unlit": 9501, "on": 12500,
                        "off": 23600, "round": "capital"},
                       {"at": [1, 2, 3]}],
             "scenes": [{"id": "cog", "name": "The trade cog", "at": [85, 63, -309], "days": 1,
                         "rigs": [{"id": "hull", "keys": [1000, 60, 63, -380, 180, 0, 3000, 85, 63, -309, -90, 0],
                                   "show": [800, 9000], "every": 3,
                                   "rock": {"deg": 1.5, "period": 160},
                                   "parts": [{"cmd": 9520, "t": [0, 0.5, 0], "s": 2.5},
                                             {"looks": [[0, 9522], [3000, 9523], [7800, 9522]], "t": [0, 4, 0],
                                              "q": [0, 0.7071, 0, 0.7071], "s": [1, 2, 1], "view": 3, "bright": 15}],
                                   "seats": [{"t": [0, 1, 2], "yaw": 90, "out": [1000, 3000]}]},
                                  {"id": "beam", "keys": [0, 110.5, 111, -481.5, 0, 0], "spin": 4.5,
                                   "parts": [{"cmd": 9560, "frames": [{"s": 1}, {"s": 1.1}], "every": 20}]}],
                         "blocks": [{"cells": [[1, 64, 2], [2, 64, 2]],
                                     "states": [[0, "minecraft:wheat[age=0]"], [24000, "minecraft:wheat[age=7]"]]}],
                         "bells": [{"at": [46, 66, -301], "times": [1000], "far": 6}],
                         "sounds": [{"at": [1, 2, 3], "key": "minecraft:block.chain.place", "times": [5, 6]}],
                         "effects": [{"sprite": "smoke", "at": [-88, 74, -366], "hours": [11000, 15000],
                                      "color": "#7d7873"}]},
                        {"id": "slip", "days": 6, "shift": 1000, "range": 96}]}
            """;

    @Test
    void readsLampsWithDefaults() {
        SceneBook b = SceneBook.parse(BOOK, 144);
        assertEquals(2, b.lamps.size());
        Lamp l = b.lamps.get(0);
        assertEquals(10, l.x());
        assertEquals(10.5, l.px(), 1e-9);
        assertEquals(9501, l.unlit());
        assertEquals("capital", l.round());
        assertEquals("minecraft:light[level=15]", l.light());
        Lamp d = b.lamps.get(1);
        assertEquals("minecraft:air", d.dark());
        assertEquals(1.5, d.px(), 1e-9);                                // the cell's middle when no prop is given
        assertEquals(12500, d.on());
        assertEquals(23500, d.off());
    }

    @Test
    void readsScenesRigsAndParts() {
        SceneBook b = SceneBook.parse(BOOK, 144);
        Scene cog = b.scene("COG");
        assertNotNull(cog);
        assertEquals(144.0, cog.range(), 1e-9);
        assertEquals(3, cog.displays());
        Rig hull = cog.rigs().get(0);
        assertTrue(hull.moves());
        assertTrue(hull.show().contains(900));
        assertFalse(hull.show().contains(9_500));
        Part p0 = hull.parts().get(0);
        assertEquals(9520, p0.looks().at(5));
        assertEquals(2.5f, p0.pose().s()[1], 1e-6);
        assertEquals(1.5f, p0.view(), 1e-6);
        assertEquals(-1, p0.bright());
        Part p1 = hull.parts().get(1);
        assertEquals(9523, p1.looks().at(3_500));
        assertEquals(9522, p1.looks().at(100));
        assertEquals(15, p1.bright());
        assertEquals(1, hull.seats().size());
        assertTrue(hull.seats().get(0).out().contains(2_000));
        Pose mid = hull.track().pose(2_000);
        assertEquals(72.5, mid.x(), 1e-4);
        Rig beam = cog.rigs().get(1);
        assertTrue(beam.moves());                                       // one key, but it turns
        assertTrue(beam.parts().get(0).animated());
        assertEquals(1, cog.blocks().size());
        assertEquals("minecraft:wheat[age=7]", cog.blocks().get(0).rest());
        assertEquals("minecraft:wheat[age=0]", cog.blocks().get(0).states().at(100));
        assertEquals("minecraft:wheat[age=0]", cog.blocks().get(0).states().at(23_999)); // 24000 never comes in a day
        assertEquals(6f, cog.bells().get(0).far(), 1e-6);
        assertEquals(2, cog.sounds().get(0).times().length);
        assertEquals(0x7d7873, cog.effects().get(0).color());
        Scene slip = b.scene("slip");
        assertEquals(6 * SceneClock.DAY, slip.cycle());
        assertEquals(96.0, slip.range(), 1e-9);
        assertEquals(0, slip.tick(1_000));
        assertNull(b.scene("nope"));
    }

    @Test
    void enginePosesSpinAndRock() {
        SceneBook b = SceneBook.parse(BOOK, 144);
        Rig beam = b.scene("cog").rigs().get(1);
        assertEquals(45f, SceneEngine.pose(beam, 10).yaw(), 1e-3);
        assertEquals(180f, Math.abs(SceneEngine.pose(beam, 40).yaw()), 1e-3);
        Rig hull = b.scene("cog").rigs().get(0);
        assertEquals(0f, SceneEngine.pose(hull, 3_040).pitch(), 1e-3);     // 3040 = 19 whole swells
        assertEquals(1.5f, SceneEngine.pose(hull, 3_080).pitch(), 1e-3);   // and a quarter more: full lean
    }

    @Test
    void transformationUndoesTheItemDisplaysHalfTurn() {
        SceneBook b = SceneBook.parse(BOOK, 144);
        Part p = b.scene("cog").rigs().get(0).parts().get(1);
        var tr = SceneEngine.transformation(p.pose());
        // the drawn model (item renderer's half turn) turned back by the right rotation is the model itself
        Vector3f m = new Vector3f(0.3f, 0.1f, -0.2f);
        Vector3f drawn = new Quaternionf().rotateY((float) Math.PI).transform(new Vector3f(m));
        Vector3f back = new Quaternionf(tr.getRightRotation()).transform(drawn);
        assertEquals(m.x, back.x, 1e-5);
        assertEquals(m.z, back.z, 1e-5);
        assertEquals(4f, tr.getTranslation().y, 1e-6);
        assertEquals(2f, tr.getScale().y, 1e-6);
    }

    @Test
    void malformedBooksThrow() {
        assertThrows(RuntimeException.class, () -> SceneBook.parse("{\"scenes\": [{\"rigs\": [{\"keys\": [1, 2]}]}]}", 144));
        assertThrows(RuntimeException.class, () -> SceneBook.parse("not json", 144));
        assertEquals(0, SceneBook.parse("{}", 144).scenes.size());
        assertEquals(0x808080, SceneBook.color("nope"));
    }

    @Test
    void commandTimes() {
        assertEquals(3000, SceneCommand.when("3000"));
        assertEquals(2 * SceneClock.DAY + 1000, SceneCommand.when("3/1000"));
        assertEquals(12_500, SceneCommand.when("18:30"));
        assertEquals(0, SceneCommand.when("06:00"));
        assertEquals(23_000, SceneCommand.when("5:00"));
        assertEquals(-1, SceneCommand.when("off"));
        assertEquals(Long.MIN_VALUE, SceneCommand.when("soon"));
        assertEquals(Long.MIN_VALUE, SceneCommand.when("25:00"));
        assertEquals(Long.MIN_VALUE, SceneCommand.when("0/100"));
    }
}
