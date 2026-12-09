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
            "kneel", "rise", "hatch", "shake", "scratch", "volley");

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
