package de.aetherion.core.world.scene;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.aetherion.core.world.scene.SceneClock.Rock;
import de.aetherion.core.world.scene.SceneClock.Steps;
import de.aetherion.core.world.scene.SceneClock.Track;
import de.aetherion.core.world.scene.SceneClock.Windows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A world's {@code scenes.json} (written by {@code AetherionHub/tools/mainisle/scenes.py} from the built island, next
 * to {@code decor.json}): its street lamps with their hours and its scenes, each a set of rigs (groups of item
 * displays that move as one along a track of keyframes), blocks that change by the hour (crops, a fire's light),
 * bells to ring, sounds and small effects. Read once; nothing in it changes at run time.
 *
 * <pre>
 * {"version": 1, "item": "minecraft:turtle_scute",
 *  "lamps": [{"at": [x, y, z], "light": "minecraft:light[level=15]", "dark": "minecraft:air", "prop": [x, y, z],
 *             "lit": 8601, "unlit": 9501, "on": 12500, "off": 23600, "round": "capital"}],
 *  "scenes": [{"id": "cog", "name": "The trade cog", "at": [x, y, z], "range": 144, "days": 1, "shift": 0,
 *              "rigs": [{"id": "hull", "keys": [t, x, y, z, yaw, pitch, ...], "show": [from, to], "every": 3,
 *                        "spin": 0, "rock": {"deg": 1, "period": 160, "hours": [from, to]},
 *                        "parts": [{"cmd": 9520, "looks": [[t, cmd]], "t": [x, y, z], "q": [x, y, z, w],
 *                                   "s": [x, y, z], "view": 2, "bright": 15,
 *                                   "frames": [{"t": .., "q": .., "s": ..}], "every": 20, "hours": [from, to]}],
 *                        "seats": [{"t": [x, y, z], "yaw": 0, "out": [from, to]}]}],
 *              "blocks": [{"cells": [[x, y, z]], "states": [[t, "minecraft:wheat[age=0]"]], "rest": "..."}],
 *              "bells": [{"at": [x, y, z], "times": [t], "far": 8}],
 *              "sounds": [{"at": [x, y, z], "key": "minecraft:block.bell.use", "times": [t], "volume": 2, "pitch": 1}],
 *              "effects": [{"sprite": "smoke", "at": [x, y, z], "hours": [from, to], "every": 30, "count": 2,
 *                           "spread": 0.3, "size": 0.7, "drift": [0, 2.4, 0], "ticks": 70, "color": "#7d7873"}],
 *              "takes": [[x, y, z]]}]}
 * </pre>
 * Ticks are ticks of the scene's cycle ({@code days} days, tick 0 = 06:00 of its first day). A rig's {@code keys}
 * are its origin's pose ({@link Track}); each part is an item display standing at that origin and turned with it,
 * its model placed by its own transformation (translation {@code t}, left rotation {@code q}, scale {@code s}; the
 * item display's half turn is undone by the engine). A part's {@code looks} say which model it shows when (0: none).
 * A scene's {@code takes} are decor.json props whose place it takes (WorldDecor does not show them while it runs).
 *
 * <p>Pure parsing, no server: see SceneBookTest.
 */
public final class SceneBook {

    public static final String FILE = "scenes.json";

    public record Lamp(int x, int y, int z, String light, String dark, double px, double py, double pz, String item,
                       int lit, int unlit, int on, int off, String round) {
    }

    /** A part's transformation in the rig's frame: translation, left rotation (x y z w), scale. */
    public record Pose3(float[] t, float[] q, float[] s) {
    }

    public record Part(String item, Steps<Integer> looks, Pose3 pose, float view, int bright, List<Pose3> frames,
                       int every, Windows hours) {
        public boolean animated() {
            return frames.size() > 1 && every > 0;
        }
    }

    public record Seat(float tx, float ty, float tz, float yaw, Windows out) {
    }

    public record Rig(String id, Track track, Windows show, int every, float spin, Rock rock, List<Part> parts,
                      List<Seat> seats) {
        /** Whether the rig ever moves once it stands (a track of more than one key, a turn or a lean). */
        public boolean moves() {
            return track.size() > 1 || spin != 0f || (rock != null && rock.deg() != 0f);
        }
    }

    public record Blocks(int[][] cells, Steps<String> states, String rest) {
    }

    public record Bell(int x, int y, int z, int[] times, float far) {
    }

    public record Sound(double x, double y, double z, String key, int[] times, float volume, float pitch) {
    }

    public record Effect(String sprite, double x, double y, double z, Windows hours, int every, int count, double spread,
                         double size, double dx, double dy, double dz, int ticks, int color) {
    }

    /**
     * @param takes decor.json props (their x y z as that file gives them) whose place the scene takes: not shown
     *              while the scene runs (the moored boats that row out, the crane's hook that works)
     */
    public record Scene(String id, String name, double x, double y, double z, double range, int days, long shift,
                        List<Rig> rigs, List<Blocks> blocks, List<Bell> bells, List<Sound> sounds,
                        List<Effect> effects, List<double[]> takes) {
        public int cycle() {
            return days * SceneClock.DAY;
        }

        public int tick(long fullTime) {
            return SceneClock.cycleTick(fullTime, days, shift);
        }

        /** The most displays this scene shows at once (every part of every rig). */
        public int displays() {
            int n = 0;
            for (Rig r : rigs) {
                n += r.parts().size();
            }
            return n;
        }
    }

    public final int version;
    public final List<Lamp> lamps;
    public final List<Scene> scenes;

    private SceneBook(int version, List<Lamp> lamps, List<Scene> scenes) {
        this.version = version;
        this.lamps = Collections.unmodifiableList(lamps);
        this.scenes = Collections.unmodifiableList(scenes);
    }

    public Scene scene(String id) {
        for (Scene s : scenes) {
            if (s.id().equalsIgnoreCase(id)) {
                return s;
            }
        }
        return null;
    }

    /** Reads a book; {@code range} is the watch range for scenes that give none. Throws on a malformed file. */
    public static SceneBook parse(String json, double range) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        String item = str(root, "item", "minecraft:turtle_scute");
        List<Lamp> lamps = new ArrayList<>();
        for (JsonElement el : arr(root, "lamps")) {
            JsonObject o = el.getAsJsonObject();
            int[] at = ints(o, "at");
            double[] prop = o.has("prop") ? doubles(o.getAsJsonArray("prop")) : new double[] {at[0] + 0.5, at[1], at[2] + 0.5};
            lamps.add(new Lamp(at[0], at[1], at[2], str(o, "light", "minecraft:light[level=15]"),
                    str(o, "dark", "minecraft:air"), prop[0], prop[1], prop[2], str(o, "item", item),
                    num(o, "lit", 0), num(o, "unlit", 0), num(o, "on", 12500), num(o, "off", 23500),
                    str(o, "round", "")));
        }
        List<Scene> scenes = new ArrayList<>();
        for (JsonElement el : arr(root, "scenes")) {
            scenes.add(scene(el.getAsJsonObject(), item, range));
        }
        return new SceneBook(num(root, "version", 1), lamps, scenes);
    }

    private static Scene scene(JsonObject o, String item, double range) {
        String id = str(o, "id", "scene");
        int days = Math.max(1, num(o, "days", 1));
        int size = days * SceneClock.DAY;
        double[] at = o.has("at") ? doubles(o.getAsJsonArray("at")) : new double[3];
        List<Rig> rigs = new ArrayList<>();
        for (JsonElement el : arr(o, "rigs")) {
            rigs.add(rig(el.getAsJsonObject(), item, size));
        }
        List<Blocks> blocks = new ArrayList<>();
        for (JsonElement el : arr(o, "blocks")) {
            JsonObject b = el.getAsJsonObject();
            JsonArray cells = b.getAsJsonArray("cells");
            int[][] c = new int[cells.size()][];
            for (int i = 0; i < c.length; i++) {
                JsonArray a = cells.get(i).getAsJsonArray();
                c[i] = new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()};
            }
            Steps<String> states = strSteps(b.getAsJsonArray("states"));
            blocks.add(new Blocks(c, states, str(b, "rest", states.value(states.size() - 1))));
        }
        List<Bell> bells = new ArrayList<>();
        for (JsonElement el : arr(o, "bells")) {
            JsonObject b = el.getAsJsonObject();
            int[] p = ints(b, "at");
            bells.add(new Bell(p[0], p[1], p[2], ints(b, "times"), (float) dbl(b, "far", 0)));
        }
        List<Sound> sounds = new ArrayList<>();
        for (JsonElement el : arr(o, "sounds")) {
            JsonObject s = el.getAsJsonObject();
            double[] p = doubles(s.getAsJsonArray("at"));
            sounds.add(new Sound(p[0], p[1], p[2], str(s, "key", "minecraft:block.bell.use"), ints(s, "times"),
                    (float) dbl(s, "volume", 1), (float) dbl(s, "pitch", 1)));
        }
        List<Effect> effects = new ArrayList<>();
        for (JsonElement el : arr(o, "effects")) {
            JsonObject e = el.getAsJsonObject();
            double[] p = doubles(e.getAsJsonArray("at"));
            double[] d = e.has("drift") ? doubles(e.getAsJsonArray("drift")) : new double[] {0, 1, 0};
            effects.add(new Effect(str(e, "sprite", "smoke").toLowerCase(Locale.ROOT), p[0], p[1], p[2],
                    windows(e, "hours", size), Math.max(1, num(e, "every", 20)), num(e, "count", 1),
                    dbl(e, "spread", 0.2), dbl(e, "size", 0.5), d[0], d[1], d[2], num(e, "ticks", 40),
                    color(str(e, "color", "#808080"))));
        }
        List<double[]> takes = new ArrayList<>();
        for (JsonElement el : arr(o, "takes")) {
            takes.add(doubles(el.getAsJsonArray()));
        }
        return new Scene(id, str(o, "name", id), at[0], at[1], at[2], dbl(o, "range", range), days, (long) dbl(o, "shift", 0),
                Collections.unmodifiableList(rigs), Collections.unmodifiableList(blocks),
                Collections.unmodifiableList(bells), Collections.unmodifiableList(sounds),
                Collections.unmodifiableList(effects), Collections.unmodifiableList(takes));
    }

    private static Rig rig(JsonObject o, String item, int size) {
        JsonArray k = o.getAsJsonArray("keys");
        float[] keys = new float[k.size()];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = k.get(i).getAsFloat();
        }
        Rock rock = null;
        if (o.has("rock")) {
            JsonObject r = o.getAsJsonObject("rock");
            rock = new Rock((float) dbl(r, "deg", 0), num(r, "period", 0), windows(r, "hours", size));
        }
        List<Part> parts = new ArrayList<>();
        for (JsonElement el : arr(o, "parts")) {
            JsonObject p = el.getAsJsonObject();
            Steps<Integer> looks = p.has("looks") ? intSteps(p.getAsJsonArray("looks"))
                    : new Steps<>(new int[] {0}, new Integer[] {num(p, "cmd", 0)});
            List<Pose3> frames = new ArrayList<>();
            for (JsonElement f : arr(p, "frames")) {
                frames.add(pose3(f.getAsJsonObject()));
            }
            parts.add(new Part(str(p, "item", item), looks, pose3(p), (float) dbl(p, "view", 1.5),
                    num(p, "bright", -1), Collections.unmodifiableList(frames), num(p, "every", 0),
                    windows(p, "hours", size)));
        }
        List<Seat> seats = new ArrayList<>();
        for (JsonElement el : arr(o, "seats")) {
            JsonObject s = el.getAsJsonObject();
            float[] t = floats(s, "t", new float[3]);
            seats.add(new Seat(t[0], t[1], t[2], (float) dbl(s, "yaw", 0), windows(s, "out", size)));
        }
        return new Rig(str(o, "id", "rig"), new Track(keys), windows(o, "show", size), Math.max(1, num(o, "every", 3)),
                (float) dbl(o, "spin", 0), rock, Collections.unmodifiableList(parts), Collections.unmodifiableList(seats));
    }

    private static Pose3 pose3(JsonObject o) {
        float[] s = o.has("s") && o.get("s").isJsonPrimitive()
                ? new float[] {o.get("s").getAsFloat(), o.get("s").getAsFloat(), o.get("s").getAsFloat()}
                : floats(o, "s", new float[] {1f, 1f, 1f});
        return new Pose3(floats(o, "t", new float[3]), floats(o, "q", new float[] {0f, 0f, 0f, 1f}), s);
    }

    /* ------------------------------------------------------------------------------------------------ helpers */

    private static Windows windows(JsonObject o, String key, int size) {
        if (!o.has(key)) {
            return Windows.ALWAYS;
        }
        JsonArray a = o.getAsJsonArray(key);
        int[] spans = new int[a.size() - a.size() % 2];
        for (int i = 0; i < spans.length; i++) {
            spans[i] = a.get(i).getAsInt();
        }
        return new Windows(spans, size);
    }

    private static Steps<Integer> intSteps(JsonArray a) {
        int[] t = new int[a.size()];
        Integer[] v = new Integer[a.size()];
        for (int i = 0; i < t.length; i++) {
            JsonArray e = a.get(i).getAsJsonArray();
            t[i] = e.get(0).getAsInt();
            v[i] = e.get(1).getAsInt();
        }
        return new Steps<>(t, v);
    }

    private static Steps<String> strSteps(JsonArray a) {
        int[] t = new int[a.size()];
        String[] v = new String[a.size()];
        for (int i = 0; i < t.length; i++) {
            JsonArray e = a.get(i).getAsJsonArray();
            t[i] = e.get(0).getAsInt();
            v[i] = e.get(1).getAsString();
        }
        return new Steps<>(t, v);
    }

    private static JsonArray arr(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    private static String str(JsonObject o, String key, String fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : fallback;
    }

    private static int num(JsonObject o, String key, int fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : fallback;
    }

    private static double dbl(JsonObject o, String key, double fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsDouble() : fallback;
    }

    private static int[] ints(JsonObject o, String key) {
        JsonArray a = arr(o, key);
        int[] out = new int[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsInt();
        }
        return out;
    }

    private static float[] floats(JsonObject o, String key, float[] fallback) {
        if (!o.has(key)) {
            return fallback;
        }
        JsonArray a = o.getAsJsonArray(key);
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsFloat();
        }
        return out.length == fallback.length ? out : fallback;
    }

    private static double[] doubles(JsonArray a) {
        double[] out = new double[Math.max(3, a.size())];
        for (int i = 0; i < a.size(); i++) {
            out[i] = a.get(i).getAsDouble();
        }
        return out;
    }

    static int color(String hex) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        try {
            return Integer.parseInt(h, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return 0x808080;
        }
    }
}
