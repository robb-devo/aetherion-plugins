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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
            "kneel", "rise", "hatch", "shake", "scratch", "volley", "skyloose", "seized", "claw", "lastgrasp", "whirl",
            "cast", "condemn", "poise", "ram", "rebuke", "flutter");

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

    /**
     * The Pathwarden's blades are eight blocks long, so a pose that is meant to put a point in the floor has to be
     * solved against his rig. In the cyclone both points drag on the ring the spin hits in (5.8 blocks), the smash
     * rams the azure point into the floor inside its ring (4.4 blocks), and the rebuke puts both points into the
     * floor beside him, inside the reach of its wave (7.5 blocks).
     */
    @Test
    void thePathwardensBladesAreInTheFloorWhereTheBlowIs() throws Exception {
        JsonObject body = catalog().getAsJsonObject("bodies").getAsJsonObject("pathwarden");
        JsonArray bones = body.getAsJsonArray("bones");
        float size = body.get("size").getAsFloat();
        float hip = 0f;
        for (int i = 0; i < bones.size(); i++) {
            JsonObject b = bones.get(i).getAsJsonObject();
            if (b.get("n").getAsString().equals("hips")) {
                hip = b.get("y").getAsFloat();
            }
        }
        BodyMoves.Clip whirl = BodyMoves.HUMANOID.get("whirl");
        BodyMoves.Key spun = whirl.keys.get(whirl.keys.size() - 1);
        for (String side : List.of("l", "r")) {
            Vector3f tip = blade(bones, spun, side, size, hip);
            double radius = Math.hypot(tip.x, tip.z);
            assertTrue(tip.y > -0.1f && tip.y < 0.4f, "whirl: point " + side + " is " + tip.y + " over the floor");
            assertTrue(radius > 5.4 && radius < 6.1, "whirl: point " + side + " drags at " + radius);
        }
        Vector3f rammed = blade(bones, at(BodyMoves.HUMANOID.get("ram"), 0.3f), "r", size, hip);
        assertTrue(rammed.y > -1.0f && rammed.y < 0f, "ram: the point is " + rammed.y + " over the floor");
        assertTrue(Math.hypot(rammed.x, rammed.z) < 4.4, "ram: the point is inside the ring of the blow");
        assertTrue(rammed.z > 1.5f, "ram: the point is before his feet");
        for (String side : List.of("l", "r")) {
            Vector3f tip = blade(bones, at(BodyMoves.HUMANOID.get("rebuke"), 0.35f), side, size, hip);
            double radius = Math.hypot(tip.x, tip.z);
            assertTrue(tip.y > -1.0f && tip.y < 0f, "rebuke: point " + side + " is " + tip.y + " over the floor");
            assertTrue(radius > 3.0 && radius < 7.5, "rebuke: point " + side + " is at " + radius);
            assertTrue(side.equals("l") ? tip.x > 3f : tip.x < -3f, "rebuke: point " + side + " is on its own side");
        }
        // the blow starts from where its windup ends, so the blade does not jump between the two moves
        BodyMoves.Clip poise = BodyMoves.HUMANOID.get("poise");
        BodyMoves.Key poised = poise.keys.get(poise.keys.size() - 1);
        BodyMoves.Key first = BodyMoves.HUMANOID.get("ram").keys.get(0);
        for (Map.Entry<String, float[]> e : poised.rot.entrySet()) {
            float[] other = first.rot.get(e.getKey());
            assertNotNull(other, "ram starts with " + e.getKey() + " where poise left it");
            for (int i = 0; i < 3; i++) {
                assertEquals(e.getValue()[i], other[i], 1.0e-3f, "ram " + e.getKey());
            }
        }
    }

    /** The moves the Deep's boss fights call by name (their scripts' pose("...")) are there to be played. */
    @Test
    void theDeepBossesCallOnlyMovesThereAre() throws Exception {
        Path deep = Path.of("src", "main", "java", "de", "aetherion", "bossengine", "instance", "deep");
        Pattern call = Pattern.compile("pose\\(\"(\\w+)\"");
        int called = 0;
        for (String script : List.of("SentinelScript.java", "FrostboundScript.java", "SovereignScript.java")) {
            Matcher m = call.matcher(Files.readString(deep.resolve(script), StandardCharsets.UTF_8));
            while (m.find()) {
                String move = m.group(1);
                boolean there = BodyMoves.HUMANOID.containsKey(move)
                        || BodyMoves.HUMANOID.containsKey(BodyMoves.KIN.get(move));
                assertTrue(there, script + " plays " + move);
                called++;
            }
        }
        assertTrue(called > 10, "the scripts were read");
    }

    /**
     * The Frostbound's glaive is seven blocks long and rides on a bone of its own in his right fist, so his moves are
     * solved against his rig like the Pathwarden's: the sweep carries the blade round his front at a man's chest with
     * the left fist on the haft, the leap's landing and the impale drive the point into the ice before him, and at
     * his end the glaive stands on the ice beside him.
     */
    @Test
    void theFrostboundsGlaiveIsWhereHisBlowsAre() throws Exception {
        JsonObject body = catalog().getAsJsonObject("bodies").getAsJsonObject("mob_f2_frostbound");
        assertNotNull(body, "mob_f2_frostbound");
        JsonArray bones = body.getAsJsonArray("bones");
        float size = body.get("size").getAsFloat();
        float hip = 0f;
        for (int i = 0; i < bones.size(); i++) {
            JsonObject b = bones.get(i).getAsJsonObject();
            if (b.get("n").getAsString().equals("hips")) {
                hip = b.get("y").getAsFloat();
            }
        }
        // cocked on his right, before him, swept round to his left: the bearing of the blade, left positive
        float[][] sweep = {{0.42f, -122f}, {0.7f, 2f}, {0.82f, 127f}};
        for (float[] s : sweep) {
            BodyMoves.Key key = at(BodyMoves.HUMANOID.get("sweep"), s[0]);
            Vector3f tip = glaive(bones, key, 96f, 4f, size, hip);
            Vector3f along = new Vector3f(tip).sub(glaive(bones, key, -30f, 0f, size, hip));
            double bearing = Math.toDegrees(Math.atan2(along.x, along.z));
            double elevation = Math.toDegrees(Math.atan2(along.y, Math.hypot(along.x, along.z)));
            assertEquals(s[1], bearing, 8.0, "sweep " + s[0] + ": the blade points the way of the cut");
            assertTrue(elevation > -25 && elevation < -5, "sweep " + s[0] + ": the blade is level (" + elevation + ")");
            assertTrue(tip.y > 0.6f && tip.y < 2.0f, "sweep " + s[0] + ": the point at chest height (" + tip.y + ")");
            assertTrue(leftFistOffHaft(bones, key, size, hip) < 0.35f, "sweep " + s[0] + ": the left fist is on it");
        }
        Vector3f landed = glaive(bones, at(BodyMoves.HUMANOID.get("glaiveleap"), 0.81f), 96f, 4f, size, hip);
        assertTrue(landed.y < 0f && landed.y > -1.6f, "leap: the point is " + landed.y + " in the ice");
        assertTrue(landed.z > 3f, "leap: the point is before him");
        Vector3f driven = glaive(bones, at(BodyMoves.HUMANOID.get("impale"), 0.43f), 96f, 4f, size, hip);
        assertTrue(driven.y < -1f && driven.y > -3f, "impale: the point is " + driven.y + " in the ice");
        assertTrue(driven.z > 1.5f, "impale: the point is before him");
        Vector3f stood = glaive(bones, at(BodyMoves.HUMANOID.get("glaivekneel"), 0.12f), -30f, 0f, size, hip);
        assertTrue(stood.y > -0.5f && stood.y < 0.3f, "the end: the butt stands on the ice (" + stood.y + ")");
    }

    /**
     * The Ashen Sovereign's greatsword rides on a bone of its own in his right fist, his moves solved against his rig
     * (sovereign_moves.py): on the throne his fists are on its arms and the sword stands upright; the arcs carry the
     * blade round his front at a man's chest, forehand then backhand, the left fist on the grip; the plant drives
     * the point into the floor before him; the summon lifts it upright and brings the point down before him.
     */
    @Test
    void theSovereignsSwordIsWhereHisBlowsAre() throws Exception {
        JsonObject body = catalog().getAsJsonObject("bodies").getAsJsonObject("mob_f3_sovereign");
        assertNotNull(body, "mob_f3_sovereign");
        JsonArray bones = body.getAsJsonArray("bones");
        float size = body.get("size").getAsFloat();
        float hip = 0f;
        for (int i = 0; i < bones.size(); i++) {
            JsonObject b = bones.get(i).getAsJsonObject();
            if (b.get("n").getAsString().equals("hips")) {
                hip = b.get("y").getAsFloat();
            }
        }
        // the forehand from his right round his front to his left, the backhand back: the bearing, left positive
        float[][] arcs = {{0.56f, 0f}, {0.62f, 125f}, {0.78f, 0f}, {0.84f, -125f}};
        for (float[] a : arcs) {
            BodyMoves.Key key = at(BodyMoves.HUMANOID.get("arcs"), a[0]);
            Vector3f tip = sword(bones, key, 68f, size, hip);
            Vector3f along = new Vector3f(tip).sub(sword(bones, key, -11f, size, hip));
            double bearing = Math.toDegrees(Math.atan2(along.x, along.z));
            double elevation = Math.toDegrees(Math.atan2(along.y, Math.hypot(along.x, along.z)));
            assertEquals(a[1], bearing, 10.0, "arcs " + a[0] + ": the blade points the way of the cut");
            assertTrue(elevation > -25 && elevation < -5, "arcs " + a[0] + ": the blade is level (" + elevation + ")");
            assertTrue(tip.y > 0.6f && tip.y < 2.2f, "arcs " + a[0] + ": the point at chest height (" + tip.y + ")");
            assertTrue(leftFistOffGrip(bones, key, size, hip) < 0.4f, "arcs " + a[0] + ": the left fist is on it");
        }
        Vector3f driven = sword(bones, at(BodyMoves.HUMANOID.get("plant"), 0.5f), 68f, size, hip);
        assertTrue(driven.y < 0f && driven.y > -1.4f, "plant: the point is " + driven.y + " in the floor");
        assertTrue(driven.z > 1.5f, "plant: the point is before him (" + driven.z + ")");
        BodyMoves.Key seated = at(BodyMoves.HUMANOID.get("enthroned"), 0f);
        Vector3f fist = posed(point(bones, seated, "fore_r", new Vector3f(-0.3f / 32f, -22f / 32f, 0f)), seated, size,
                hip);
        assertTrue(fist.y > 2.5f && fist.y < 3.1f, "enthroned: the right fist on the throne's arm (" + fist.y + ")");
        assertTrue(elevation(bones, seated, size, hip) > 75, "enthroned: the sword of state stands upright");
        assertTrue(elevation(bones, at(BodyMoves.HUMANOID.get("summon"), 0.3f), size, hip) > 75,
                "summon: the sword is lifted upright");
        assertTrue(elevation(bones, at(BodyMoves.HUMANOID.get("summon"), 0.9f), size, hip) < -25,
                "summon: the point comes down before him");
    }

    /** A point of the Sovereign's greatsword, px along it from his right fist (the point at 68, the pommel at -11). */
    private static Vector3f sword(JsonArray bones, BodyMoves.Key key, float along, float size, float hip) {
        return posed(point(bones, key, "sword", new Vector3f(0f, along / 32f, 0f)), key, size, hip);
    }

    private static double elevation(JsonArray bones, BodyMoves.Key key, float size, float hip) {
        Vector3f along = sword(bones, key, 68f, size, hip).sub(sword(bones, key, -11f, size, hip));
        return Math.toDegrees(Math.atan2(along.y, Math.hypot(along.x, along.z)));
    }

    /** How far the Sovereign's left fist is from the grip of his greatsword (pommel to guard), in blocks. */
    private static float leftFistOffGrip(JsonArray bones, BodyMoves.Key key, float size, float hip) {
        Vector3f a = sword(bones, key, -11f, size, hip);
        Vector3f ab = sword(bones, key, 6f, size, hip).sub(a);
        Vector3f fist = posed(point(bones, key, "fore_l", new Vector3f(0.3f / 32f, -22f / 32f, 0f)), key, size, hip);
        float t = Math.max(0f, Math.min(1f, new Vector3f(fist).sub(a).dot(ab) / ab.lengthSquared()));
        return new Vector3f(a).add(ab.mul(t)).distance(fist);
    }

    /** A point of the Frostbound's glaive, px along the haft from his fist and px towards the edge, in blocks. */
    private static Vector3f glaive(JsonArray bones, BodyMoves.Key key, float along, float edge, float size, float hip) {
        return posed(point(bones, key, "glaive", new Vector3f(0f, along / 32f, edge / 32f)), key, size, hip);
    }

    /** A point of the body in a key pose with the key's lift, the body's size and the key's lean on it, in blocks. */
    private static Vector3f posed(Vector3f p, BodyMoves.Key key, float size, float hip) {
        float lift = Float.isNaN(key.lift) ? 0f : key.lift * hip;
        float lean = Float.isNaN(key.lean) ? 0f : key.lean;
        p.add(0f, lift, 0f).mul(size);
        return p.rotateX((float) Math.toRadians(-lean));
    }

    /** How far the Frostbound's left fist is from the haft of his glaive, in blocks. */
    private static float leftFistOffHaft(JsonArray bones, BodyMoves.Key key, float size, float hip) {
        Vector3f a = glaive(bones, key, -30f, 0f, size, hip);
        Vector3f ab = glaive(bones, key, 56f, 0f, size, hip).sub(a);
        Vector3f fist = posed(point(bones, key, "fore_l", new Vector3f(0.3f / 32f, -22f / 32f, 0f)), key, size, hip);
        float t = Math.max(0f, Math.min(1f, new Vector3f(fist).sub(a).dot(ab) / ab.lengthSquared()));
        return new Vector3f(a).add(ab.mul(t)).distance(fist);
    }

    private static BodyMoves.Key at(BodyMoves.Clip clip, float time) {
        assertNotNull(clip);
        for (BodyMoves.Key k : clip.keys) {
            if (Math.abs(k.time - time) < 1.0e-4f) {
                return k;
            }
        }
        throw new AssertionError(clip.name + " has no key at " + time);
    }

    /** Where the point of a blade of his is, in blocks, with the body in this key pose (lift and lean included). */
    private static Vector3f blade(JsonArray bones, BodyMoves.Key key, String side, float size, float hip) {
        Vector3f tip = point(bones, key, "tip_" + side, new Vector3f(0f, 0f, 36f / 32f));
        float lift = Float.isNaN(key.lift) ? 0f : key.lift * hip;
        float lean = Float.isNaN(key.lean) ? 0f : key.lean;
        tip.add(0f, lift, 0f).mul(size);
        return tip.rotateX((float) Math.toRadians(-lean));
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
