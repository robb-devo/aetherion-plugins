package de.aetherion.items.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/**
 * The boss weapons' effect kit, as far as it can be checked without a client: its art is in the pack, a swing's
 * wake is where the blade is on both of its sides, and a mark faces the way it is told to.
 */
class WeaponVfxTest {

    private static final float EPS = 1.0e-3f;

    /** Where a point of the glyph (blocks from its centre, x right and y up) ends up, from the display's spot. */
    private static Vector3f placed(Transformation t, float gx, float gy) {
        Vector3f p = new Vector3f(gx, gy + DisplayVfx.CENTRE_Y, 0f);
        p.mul(t.getScale());
        t.getLeftRotation().transform(p);
        return p.add(t.getTranslation());
    }

    private static void assertNear(Vector3f want, Vector3f got, String what) {
        assertTrue(want.distance(got) < EPS, what + ": wanted " + want + ", got " + got);
    }

    @Test
    void everyGlyphOfTheKitIsInThePackFont() throws IOException {
        Path font = Path.of("resourcepack", "assets", "aetherion", "font", "vfx.json");
        JsonObject root = JsonParser.parseString(Files.readString(font, StandardCharsets.UTF_8)).getAsJsonObject();
        Set<Character> known = new HashSet<>();
        for (JsonElement provider : root.getAsJsonArray("providers")) {
            JsonObject entry = provider.getAsJsonObject();
            assertEquals(32, entry.get("height").getAsInt(), "the kit counts on every glyph being 0.8 blocks tall");
            assertEquals(18, entry.get("ascent").getAsInt());
            String file = entry.get("file").getAsString();
            assertTrue(file.startsWith("aetherion:"), file);
            assertTrue(Files.exists(Path.of("resourcepack", "assets", "aetherion", "textures", file.substring("aetherion:".length()))),
                    file + " is named by the font and missing in the pack");
            for (JsonElement chars : entry.getAsJsonArray("chars")) {
                for (char c : chars.getAsString().toCharArray()) {
                    assertTrue(known.add(c), "glyph " + Integer.toHexString(c) + " is in the font twice");
                }
            }
        }
        for (char c : WeaponVfx.glyphs().toCharArray()) {
            assertTrue(known.contains(c), "the kit draws glyph " + Integer.toHexString(c) + ", the pack font has none");
        }
    }

    /**
     * One glyph must fit a page of the client's glyph atlas, 256 x 256 texels (1.21.1): a larger one cannot be
     * placed and the client draws its small "missing glyph" box instead. The streak, the pillar, the bolt, the
     * ribbon and the beam were 512 long until 2026-12-09; the trails, the comets and the held lines ride on them.
     */
    @Test
    void noGlyphIsLargerThanAPageOfTheGlyphAtlas() throws IOException {
        Path font = Path.of("resourcepack", "assets", "aetherion", "font", "vfx.json");
        JsonObject root = JsonParser.parseString(Files.readString(font, StandardCharsets.UTF_8)).getAsJsonObject();
        for (JsonElement provider : root.getAsJsonArray("providers")) {
            String file = provider.getAsJsonObject().get("file").getAsString();
            byte[] png = Files.readAllBytes(
                    Path.of("resourcepack", "assets", "aetherion", "textures", file.substring("aetherion:".length())));
            java.nio.ByteBuffer header = java.nio.ByteBuffer.wrap(png, 16, 8);
            int width = header.getInt();
            int height = header.getInt();
            assertTrue(width >= 1 && width <= 256 && height >= 1 && height <= 256,
                    file + " is " + width + " x " + height + ": more than a page of the glyph atlas, never drawn");
        }
    }

    /**
     * The bright head of the wake is where the blade is: at the angle asked for, the swing's radius out from the
     * pivot, whichever way the swing turns; and the back of the wake (the mirrored art on a display turned round)
     * lies on the very same spot and looks the other way.
     */
    @Test
    void theHeadOfASwingIsWhereTheBladeIs() {
        Vector3f[][] planes = {
                {new Vector3f(0, 0, 1), new Vector3f(0, 1, 0)},
                {new Vector3f(1, 0, 0), new Vector3f(0, 0, 1)},
                {new Vector3f(0.6f, 0, 0.8f), new Vector3f(-0.8f * 0.6f, 0.8f, 0.6f * 0.6f).normalize()},
        };
        float scale = 3.2f;
        float reach = WeaponVfx.CLEAVE_REACH;
        for (Vector3f[] plane : planes) {
            Vector3f f = plane[0];
            Vector3f u = new Vector3f(plane[1]).sub(new Vector3f(f).mul(plane[1].dot(f))).normalize();
            for (float turn : new float[] {1f, -1f}) {
                for (float head : new float[] {-70f, 0f, 35f, 118f}) {
                    double a = Math.toRadians(head);
                    Vector3f want = new Vector3f(f).mul((float) Math.cos(a)).add(new Vector3f(u).mul((float) Math.sin(a)))
                            .mul(reach * scale);
                    double lead = Math.toRadians(WeaponVfx.CLEAVE_LEAD);
                    float hx = (float) Math.cos(lead) * reach;
                    float hy = (float) Math.sin(lead) * reach;
                    Transformation front = WeaponVfx.cleaveAt(f, u, turn, head, scale, false);
                    Transformation back = WeaponVfx.cleaveAt(f, u, turn, head, scale, true);
                    assertNear(want, placed(front, hx, hy), "front, turn " + turn + ", head " + head);
                    // the back shows the mirror image: its head is on the left of the art
                    assertNear(want, placed(back, -hx, hy), "back, turn " + turn + ", head " + head);
                    assertNear(new Vector3f(), placed(front, 0, 0), "the pivot stays put");
                    assertNear(new Vector3f(), placed(back, 0, 0), "the pivot stays put (back)");
                    Vector3f looks = front.getLeftRotation().transform(new Vector3f(0, 0, 1));
                    Vector3f looksBack = back.getLeftRotation().transform(new Vector3f(0, 0, 1));
                    assertNear(new Vector3f(looks).negate(), looksBack, "the two sides look opposite ways");
                    // the wake trails the head: a point of the art 60 degrees behind the head is where the head was
                    double tail = Math.toRadians(WeaponVfx.CLEAVE_LEAD - 60);
                    double was = Math.toRadians(head - turn * 60);
                    Vector3f wantTail = new Vector3f(f).mul((float) Math.cos(was)).add(new Vector3f(u).mul((float) Math.sin(was)))
                            .mul(reach * scale);
                    assertNear(wantTail, placed(front, (float) Math.cos(tail) * reach, (float) Math.sin(tail) * reach),
                            "the wake lies behind the head, turn " + turn);
                }
            }
        }
    }

    @Test
    void aMarkLooksAlongItsNormal() {
        Vector3f[] normals = {new Vector3f(0, 1, 0), new Vector3f(0, -1, 0), new Vector3f(1, 0, 0),
                new Vector3f(0.3f, 0.5f, -0.8f).normalize()};
        for (Vector3f n : normals) {
            for (float spin : new float[] {0f, 1.1f}) {
                Quaternionf q = WeaponVfx.facing(n, spin);
                assertNear(n, q.transform(new Vector3f(0, 0, 1)), "front of the mark");
                assertEquals(1f, q.lengthSquared(), EPS);
            }
        }
    }

    /** No renderer (the plugin is going down, or a test server without the pack): every call just does nothing. */
    @Test
    void withoutARendererNothingHappens() {
        WeaponVfx.install(null);
        assertFalse(WeaponVfx.ready());
        Location nowhere = new Location(null, 0, 64, 0);
        Vector up = new Vector(0, 1, 0);
        WeaponVfx.sweep(nowhere, new Vector(0, 0, 1), up, Color.WHITE, 1.2, 100, -20, 4);
        WeaponVfx.gash(nowhere, Color.WHITE, 2.0, 30f, 8);
        WeaponVfx.shock(nowhere, up, Color.WHITE, 0.2, 1.0, 6);
        WeaponVfx.crack(nowhere, Color.WHITE, 1.0, 40);
        WeaponVfx.stamp(nowhere, WeaponVfx.Seal.VERDICT, Color.WHITE, 0.4, 10);
        WeaponVfx.trail(nowhere, nowhere, Color.WHITE, 0.2, 5);
        WeaponVfx.fling(nowhere, WeaponVfx.Piece.COIN, Color.WHITE, 4, up, 0.5, 0.3, 0.05, 0.2, 10);
        WeaponVfx.home(nowhere, () -> nowhere, WeaponVfx.Piece.COIN, Color.WHITE, 4, 0.2, 16);
        WeaponVfx.converge(nowhere, WeaponVfx.Piece.MOTE, Color.WHITE, 4, 1.0, 0.2, 6);
        WeaponVfx.drift(nowhere, WeaponVfx.Piece.SPORE, Color.WHITE, 4, 0.3, up, 0.1, 20);
        WeaponVfx.mark(null, 2.0, WeaponVfx.Seal.PARITY, Color.WHITE, 0.4, 18);
        WeaponVfx.Disc disc = WeaponVfx.disc(nowhere, up, WeaponVfx.Seal.SWIRL, Color.WHITE, 2.0);
        disc.pose(3.0, 1.0, 255, 2);
        disc.step(3.0, 1.0, 80);
        disc.move(nowhere);
        disc.tint(Color.WHITE);
        disc.end();
        WeaponVfx.Comet comet = WeaponVfx.comet(null, up, Color.WHITE, 2.5, 0.2);
        comet.aim(up);
        comet.end();
    }
}
