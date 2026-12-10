package de.aetherion.bossengine.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Holds what the boss bodies rely on: every move the fights name exists for both families, every bone a move
 * turns is a bone some body of that family has, and the catalog the forge wrote is whole. Also writes the key
 * poses to {@code target/boss-poses.json}, which {@code bossforge.py poses} draws as a contact sheet, so a move
 * can be looked at without a server.
 */
class BodyMovesTest {

    /** The names the engine and the kits pass to {@code BossBody.play}. */
    private static final List<String> CALLED = List.of("windup", "strike", "slam", "leap", "roar", "stagger", "draw",
            "loose", "reach", "snap", "spread", "death", "fall", "land", "hoist", "emerge", "unfurl", "rage", "cross",
            "kneel", "rise", "hatch", "shake", "scratch", "volley", "skyloose", "seized", "claw", "lastgrasp");

    private static JsonObject catalog() throws Exception {
        try (InputStream in = BodyMovesTest.class.getResourceAsStream("/boss-bodies.json")) {
            assertNotNull(in, "boss-bodies.json is in the jar");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void everyCalledMoveExistsInBothFamilies() {
        for (Map<String, BodyMoves.Clip> family : List.of(BodyMoves.HUMANOID, BodyMoves.BIRD)) {
            for (String move : CALLED) {
                BodyMoves.Clip clip = family.get(move);
                if (clip == null) {
                    clip = family.get(BodyMoves.KIN.get(move));
                }
                assertNotNull(clip, "move " + move);
            }
        }
    }

    /**
     * Where the middle of the bow's string is, measured along the bow arm's forearm in model pixels: strung, half
     * drawn, full drawn (the three bow parts of the archer, {@code bodies.py bow_of}); the arrow lies 2.2 px beside it.
     */
    private static final float[] STRING = {-20.3f, -11.0f, 2.2f};

    /**
     * Robb: "wieso, schießt er nich mit quasi der gleichen animation, wie der spieler, sollte er seinen bogen
     * nutzen ?" The draw is only a draw if the string hand is where the string is: at each key of "draw" and
     * "volley" the hand lies on the string of the bow part that shows then, to within two model pixels.
     */
    @Test
    void theStringHandLiesOnTheStringOfTheBowThatShows() throws Exception {
        JsonArray bones = catalog().getAsJsonObject("bodies").getAsJsonObject("skuldugery").getAsJsonArray("bones");
        float[] times = {BodyMoves.DRAW_NOCK, BodyMoves.DRAW_HALF, 1f};
        for (String move : List.of("draw", "volley")) {
            BodyMoves.Clip clip = BodyMoves.HUMANOID.get(move);
            assertNotNull(clip, move);
            for (int look = 0; look < 3; look++) {
                BodyMoves.Key key = null;
                for (BodyMoves.Key k : clip.keys) {
                    if (Math.abs(k.time - times[look]) < 1.0e-4f) {
                        key = k;
                    }
                }
                assertNotNull(key, move + " has a key where the bow look " + look + " shows");
                Vector3f hand = point(bones, key, "fore_r", new Vector3f(0f, -25f / 32f, 0f));
                Vector3f string = point(bones, key, "fore_l", new Vector3f(2.2f / 32f, STRING[look] / 32f, 0f));
                float gap = hand.distance(string) * 32f;
                assertTrue(gap < 2.0f, move + " look " + look + ": the string hand is " + gap + " px off the string");
            }
        }
        // and the release starts from the full draw, so nothing jumps between the two moves
        for (String[] pair : new String[][] {{"draw", "loose"}, {"volley", "skyloose"}}) {
            BodyMoves.Clip held = BodyMoves.HUMANOID.get(pair[0]);
            BodyMoves.Clip release = BodyMoves.HUMANOID.get(pair[1]);
            BodyMoves.Key last = held.keys.get(held.keys.size() - 1);
            BodyMoves.Key first = release.keys.get(0);
            for (Map.Entry<String, float[]> e : last.rot.entrySet()) {
                float[] other = first.rot.get(e.getKey());
                assertNotNull(other, pair[1] + " starts with " + e.getKey() + " where " + pair[0] + " left it");
                for (int i = 0; i < 3; i++) {
                    assertEquals(e.getValue()[i], other[i], 1.0e-3f, pair[1] + " " + e.getKey());
                }
            }
        }
    }

    /** Where a point of a bone is with the body in this key pose (the body standing at the origin, unleaned). */
    private static Vector3f point(JsonArray bones, BodyMoves.Key key, String bone, Vector3f local) {
        int n = bones.size();
        Vector3f[] pos = new Vector3f[n + 1];
        Quaternionf[] rot = new Quaternionf[n + 1];
        pos[0] = new Vector3f();
        rot[0] = new Quaternionf();
        int found = -1;
        for (int i = 1; i <= n; i++) {
            JsonObject b = bones.get(i - 1).getAsJsonObject();
            int parent = b.get("p").getAsInt();
            Vector3f pivot = new Vector3f(b.get("x").getAsFloat(), b.get("y").getAsFloat(), b.get("z").getAsFloat());
            pos[i] = rot[parent].transform(pivot, new Vector3f()).add(pos[parent]);
            Quaternionf rest = BossBody.euler(angle(b, "rx"), angle(b, "ry"), angle(b, "rz"));
            float[] e = key.rot.get(b.get("n").getAsString());
            Quaternionf posed = e == null ? new Quaternionf() : BossBody.euler(e[0], e[1], e[2]);
            rot[i] = new Quaternionf(rot[parent]).mul(rest).mul(posed);
            if (b.get("n").getAsString().equals(bone)) {
                found = i;
            }
        }
        assertTrue(found > 0, "bone " + bone);
        return rot[found].transform(local, new Vector3f()).add(pos[found]);
    }

    private static float angle(JsonObject bone, String key) {
        return bone.has(key) ? bone.get(key).getAsFloat() : 0f;
    }

    @Test
    void clipsRunFromStartToEndInOrder() {
        for (Map<String, BodyMoves.Clip> family : List.of(BodyMoves.HUMANOID, BodyMoves.BIRD)) {
            for (BodyMoves.Clip clip : family.values()) {
                assertTrue(clip.keys.size() >= 2, clip.name);
                assertEquals(0f, clip.keys.get(0).time, clip.name);
                assertEquals(1f, clip.keys.get(clip.keys.size() - 1).time, clip.name);
                for (int i = 1; i < clip.keys.size(); i++) {
                    assertTrue(clip.keys.get(i).time > clip.keys.get(i - 1).time, clip.name + " key " + i);
                }
                if (!clip.hold) {
                    assertTrue(clip.keys.get(clip.keys.size() - 1).rot.isEmpty(),
                            clip.name + " ends where the walking is, or the body would jump when it is over");
                }
            }
        }
    }

    @Test
    void movesOnlyTurnBonesTheBodiesHave() throws Exception {
        JsonObject bodies = catalog().getAsJsonObject("bodies");
        Set<String> humanoid = new HashSet<>();
        Set<String> bird = new HashSet<>();
        for (Map.Entry<String, JsonElement> e : bodies.entrySet()) {
            JsonObject body = e.getValue().getAsJsonObject();
            Set<String> into = "BIRD".equalsIgnoreCase(body.get("clips").getAsString()) ? bird : humanoid;
            for (JsonElement bone : body.getAsJsonArray("bones")) {
                into.add(bone.getAsJsonObject().get("n").getAsString());
            }
        }
        assertFalse(humanoid.isEmpty());
        assertFalse(bird.isEmpty());
        for (BodyMoves.Clip clip : BodyMoves.HUMANOID.values()) {
            for (String bone : clip.bones) {
                assertTrue(humanoid.contains(bone), "humanoid " + clip.name + " turns " + bone);
            }
        }
        for (BodyMoves.Clip clip : BodyMoves.BIRD.values()) {
            for (String bone : clip.bones) {
                assertTrue(bird.contains(bone), "bird " + clip.name + " turns " + bone);
            }
        }
    }

    @Test
    void catalogIsWhole() throws Exception {
        JsonObject bodies = catalog().getAsJsonObject("bodies");
        for (String id : List.of("bridge_troll", "hollow_lurker", "mcnugget", "skuldugery", "pathwarden")) {
            JsonObject body = bodies.getAsJsonObject(id);
            assertNotNull(body, id);
            JsonArray bones = body.getAsJsonArray("bones");
            JsonArray parts = body.getAsJsonArray("parts");
            assertTrue(bones.size() >= 8, id + " bones");
            assertTrue(parts.size() >= 8, id + " parts");
            Set<Integer> codes = new HashSet<>();
            for (JsonElement p : parts) {
                JsonObject part = p.getAsJsonObject();
                int bone = part.get("b").getAsInt();
                assertTrue(bone >= 0 && bone <= bones.size(), id + " part " + part.get("n") + " hangs on a bone");
                int cmd = part.get("cmd").getAsInt();
                assertTrue(cmd > BossBodies.NOTHING, id + " part code above the empty model's");
                assertTrue(codes.add(cmd), id + " code " + cmd + " used once");
            }
            for (int i = 0; i < bones.size(); i++) {
                int parent = bones.get(i).getAsJsonObject().get("p").getAsInt();
                assertTrue(parent >= 0 && parent <= i, id + " bone " + i + " hangs on an earlier bone");
            }
        }
    }

    @Test
    void writesThePosesForTheContactSheet() throws Exception {
        JsonObject out = new JsonObject();
        for (Map.Entry<String, Map<String, BodyMoves.Clip>> family
                : Map.of("HUMANOID", BodyMoves.HUMANOID, "BIRD", BodyMoves.BIRD).entrySet()) {
            JsonObject clips = new JsonObject();
            for (BodyMoves.Clip clip : family.getValue().values()) {
                JsonArray keys = new JsonArray();
                for (BodyMoves.Key key : clip.keys) {
                    JsonObject k = new JsonObject();
                    k.addProperty("time", key.time);
                    k.addProperty("lift", Float.isNaN(key.lift) ? 0f : key.lift);
                    k.addProperty("lean", Float.isNaN(key.lean) ? 0f : key.lean);
                    JsonObject rot = new JsonObject();
                    for (Map.Entry<String, float[]> r : key.rot.entrySet()) {
                        JsonArray a = new JsonArray();
                        for (float v : r.getValue()) {
                            a.add(v);
                        }
                        rot.add(r.getKey(), a);
                    }
                    k.add("rot", rot);
                    keys.add(k);
                }
                JsonObject c = new JsonObject();
                c.addProperty("hold", clip.hold);
                c.add("keys", keys);
                clips.add(clip.name, c);
            }
            out.add(family.getKey(), clips);
        }
        Path target = Path.of("target", "boss-poses.json");
        Files.createDirectories(target.getParent());
        Files.writeString(target, new GsonBuilder().setPrettyPrinting().create().toJson(out), StandardCharsets.UTF_8);
        assertTrue(Files.size(target) > 100);
    }
}
