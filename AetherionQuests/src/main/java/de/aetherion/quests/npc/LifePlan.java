package de.aetherion.quests.npc;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The island people's days, as {@code AetherionHub/tools/mainisle/life.py} read them off the built island
 * ({@code life/quests-life.json}, bundled; a {@code quests-life.json} in the plugin's folder wins): each NPC's posts
 * (its main post, a second place of work, a break, the evening in the tavern, home), the hours of its day, the work at
 * each post, the walks between posts (every leg on the real floor), the ambient cast and the small events.
 * <p>
 * Pure data, no Bukkit: {@link LifeDirector} drives the NPCs by it. A re-layout of the island is a new file, never
 * new code (2026-12-17, Robb: "sie sollen wirklich in ihr leben. Eigene wirkliche kleine routinen").
 */
public final class LifePlan {

    /** Ticks in a Minecraft day; 0 is 06:00, 6000 noon, 12000 dusk, 18000 midnight. */
    public static final int DAY = 24000;

    public record Point(double x, double y, double z) {
        public double distance(Point o) {
            double dx = x - o.x;
            double dz = z - o.z;
            return Math.sqrt(dx * dx + dz * dz);
        }
    }

    /** The second point of a carrying work: where the crate goes, and the way there. */
    public record Aux(Point at, float yaw, List<Point> way) {
    }

    /**
     * A place an NPC is at during part of its day. {@code talk}: a player may talk to it here (a stage's room); where
     * not, it steps back to its main post when someone comes to talk. {@code inside}: behind its own door.
     */
    public record Post(String key, Point at, float yaw, String kind, List<String> acts, boolean talk, boolean inside,
                       Aux aux, Point lamp) {
        public boolean main() {
            return "main".equals(key);
        }
    }

    /** {@code [from, to)} in ticks of the day (wrapping past midnight when from > to): the posts walked in turn. */
    public record Hour(int from, int to, List<String> posts) {
        public boolean covers(int tick) {
            return within(tick, from, to);
        }
    }

    /** A walk between two posts, walked back the other way too. Doors on it: lower halves, opened on the way. */
    public record Walk(String from, String to, List<Point> way, List<int[]> doors) {
    }

    public record Npc(String id, String trade, String day, boolean stay, boolean ambient, Map<String, Post> posts,
                      List<Hour> hours, Map<String, Walk> walks) {

        public Post main() {
            return posts.get("main");
        }

        public Post post(String key) {
            return key == null ? null : posts.get(key);
        }

        /** The hour of the day that covers {@code tick} (never null when the hours cover the day). */
        public Hour hourAt(int tick) {
            for (Hour h : hours) {
                if (h.covers(tick)) {
                    return h;
                }
            }
            return null;
        }

        /** The posts of the hour at {@code tick}, the main post when none covers it. */
        public List<String> postsAt(int tick) {
            Hour h = hourAt(tick);
            return h == null || h.posts().isEmpty() ? List.of("main") : h.posts();
        }

        /** The way from post a to post b: the walk itself, the walk back reversed, or two walks by way of main. */
        public List<Point> way(String a, String b) {
            if (a == null || b == null) {
                return null;
            }
            if (a.equals(b)) {
                return List.of();
            }
            Walk w = walks.get(a + ">" + b);
            if (w != null) {
                return w.way();
            }
            w = walks.get(b + ">" + a);
            if (w != null) {
                List<Point> back = new ArrayList<>(w.way());
                Collections.reverse(back);
                return back;
            }
            if (!"main".equals(a) && !"main".equals(b)) {
                List<Point> one = way(a, "main");
                List<Point> two = way("main", b);
                if (one != null && two != null && !one.isEmpty() && !two.isEmpty()) {
                    List<Point> out = new ArrayList<>(one);
                    out.addAll(two.subList(1, two.size()));
                    return out;
                }
            }
            return null;
        }

        /** The doors on the way from a to b (as {@link #way}). */
        public List<int[]> doors(String a, String b) {
            if (a == null || b == null || a.equals(b)) {
                return List.of();
            }
            Walk w = walks.get(a + ">" + b);
            if (w == null) {
                w = walks.get(b + ">" + a);
            }
            if (w != null) {
                return w.doors();
            }
            if (!"main".equals(a) && !"main".equals(b)) {
                List<int[]> out = new ArrayList<>(doors(a, "main"));
                out.addAll(doors("main", b));
                return out;
            }
            return List.of();
        }
    }

    /** One of the ambient cast: a keeper or worker who gives no quest. */
    public record Cast(String id, String name, String title, String skin, String hand, String trade, String icon,
                       String colour, String voice, boolean slim, List<String> en, List<String> de) {
    }

    /** A small event: who acts, where, when (ticks of the day), how often (ticks), the spots it needs. */
    public record Event(String id, String actor, String post, int from, int to, Point at, int every, int reward,
                        String gift, List<Point> run, List<Point> crowd, List<Float> crowdYaw, List<Point> tables) {
        public boolean open(int tick) {
            return within(tick, from, to);
        }
    }

    private final String world;
    private final Map<String, Integer> props;
    private final Map<String, String> hands;
    private final List<Object[]> proof;
    private final Map<String, Npc> npcs;
    private final Map<String, Cast> cast;
    private final List<Event> events;

    private LifePlan(String world, Map<String, Integer> props, Map<String, String> hands, List<Object[]> proof,
                     Map<String, Npc> npcs, Map<String, Cast> cast, List<Event> events) {
        this.world = world;
        this.props = props;
        this.hands = hands;
        this.proof = proof;
        this.npcs = npcs;
        this.cast = cast;
        this.events = events;
    }

    public String world() {
        return world;
    }

    /** life_props.py's codes: prop name to custom model data on {@code minecraft:turtle_scute}. */
    public Map<String, Integer> props() {
        return props;
    }

    /** What is held for each work: {@code prop:<name>}, {@code item:<MATERIAL>}, {@code own} or nothing. */
    public String hand(String act) {
        return act == null ? null : hands.get(act);
    }

    /** Blocks the island must have where the plan says (x, y, z, block name): the plan is for this world. */
    public List<Object[]> proof() {
        return proof;
    }

    public Map<String, Npc> npcs() {
        return npcs;
    }

    public Npc npc(String id) {
        return id == null ? null : npcs.get(id.toLowerCase(Locale.ROOT));
    }

    public Map<String, Cast> cast() {
        return cast;
    }

    public List<Event> events() {
        return events;
    }

    /* ------------------------------------------------------------------ the clock */

    /** The tick of the day of a world's full time. */
    public static int dayTick(long fullTime) {
        return (int) Math.floorMod(fullTime, (long) DAY);
    }

    /** {@code [from, to)} on the day's ring: from > to wraps past the day's end. */
    public static boolean within(int tick, int from, int to) {
        int t = Math.floorMod(tick, DAY);
        if (from == to) {
            return true;
        }
        return from < to ? t >= from && t < to : t >= from || t < to;
    }

    /**
     * An NPC's own small lateness (0 .. span ticks, the same every day): a street does not empty on one tick when an
     * hour turns, people leave one by one.
     */
    public static int lateness(String id, int span) {
        if (id == null || span <= 0) {
            return 0;
        }
        int h = 0;
        for (int i = 0; i < id.length(); i++) {
            h = (h * 131 + id.charAt(i)) & 0x7FFFFFFF;
        }
        return h % (span + 1);
    }

    /**
     * Which of an hour's posts an NPC is at by the time alone (nobody near to watch it walk): on a round (the watch, the
     * sweeper) each post 900 ticks in turn, again and again; once through (the lamps) each 300 ticks, then it stays at
     * the last. {@code dayTick} counts from the hour's start across the day's end.
     */
    public static int cycleAt(int dayTick, Hour h, int size, boolean round) {
        if (h == null || size <= 1) {
            return 0;
        }
        int idx = Math.floorMod(dayTick - h.from(), DAY) / (round ? 900 : 300);
        return round ? idx % size : Math.min(size - 1, idx);
    }

    /* ------------------------------------------------------------------ reading */

    public static LifePlan parse(Reader in) {
        JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
        String world = str(root, "world", "world");
        Map<String, Integer> props = new LinkedHashMap<>();
        if (root.has("props") && root.get("props").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("props").entrySet()) {
                props.put(e.getKey(), e.getValue().getAsInt());
            }
        }
        Map<String, String> hands = new LinkedHashMap<>();
        if (root.has("hands") && root.get("hands").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("hands").entrySet()) {
                hands.put(e.getKey(), e.getValue().isJsonNull() ? null : e.getValue().getAsString());
            }
        }
        List<Object[]> proof = new ArrayList<>();
        for (JsonElement e : arr(root, "proof")) {
            JsonArray a = e.getAsJsonArray();
            proof.add(new Object[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsString()});
        }
        Map<String, Npc> npcs = new LinkedHashMap<>();
        if (root.has("npcs")) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("npcs").entrySet()) {
                Npc npc = npc(e.getKey().toLowerCase(Locale.ROOT), e.getValue().getAsJsonObject());
                if (npc.main() != null) {
                    npcs.put(npc.id(), npc);
                }
            }
        }
        Map<String, Cast> cast = new LinkedHashMap<>();
        if (root.has("cast")) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("cast").entrySet()) {
                JsonObject c = e.getValue().getAsJsonObject();
                JsonObject lines = c.has("lines") ? c.getAsJsonObject("lines") : new JsonObject();
                String id = e.getKey().toLowerCase(Locale.ROOT);
                cast.put(id, new Cast(id, str(c, "name", id), str(c, "title", ""), str(c, "skin", null),
                        str(c, "hand", null), str(c, "trade", ""), str(c, "icon", "PAPER"), str(c, "colour", "GOLD"),
                        str(c, "voice", "warm"), c.has("slim") && c.get("slim").getAsBoolean(),
                        strings(lines, "en"), strings(lines, "de")));
            }
        }
        List<Event> events = new ArrayList<>();
        for (JsonElement e : arr(root, "events")) {
            JsonObject o = e.getAsJsonObject();
            JsonArray hours = o.has("hours") ? o.getAsJsonArray("hours") : null;
            List<Point> crowd = new ArrayList<>();
            List<Float> crowdYaw = new ArrayList<>();
            for (JsonElement c : arr(o, "crowd")) {
                JsonArray a = c.getAsJsonArray();
                crowd.add(new Point(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()));
                crowdYaw.add(a.size() > 3 ? a.get(3).getAsFloat() : 0f);
            }
            events.add(new Event(str(o, "id", "?"), str(o, "actor", "?").toLowerCase(Locale.ROOT), str(o, "post", "main"),
                    hours == null ? 0 : hours.get(0).getAsInt(), hours == null ? DAY : hours.get(1).getAsInt(),
                    o.has("at") ? point(o.getAsJsonArray("at")) : null, o.has("every") ? o.get("every").getAsInt() : 2400,
                    o.has("reward") ? o.get("reward").getAsInt() : 0, str(o, "gift", null), points(o, "run"), crowd,
                    crowdYaw, points(o, "tables")));
        }
        return new LifePlan(world, Collections.unmodifiableMap(props), Collections.unmodifiableMap(hands),
                Collections.unmodifiableList(proof), Collections.unmodifiableMap(npcs), Collections.unmodifiableMap(cast),
                Collections.unmodifiableList(events));
    }

    private static Npc npc(String id, JsonObject o) {
        Map<String, Post> posts = new LinkedHashMap<>();
        if (o.has("posts")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("posts").entrySet()) {
                JsonObject p = e.getValue().getAsJsonObject();
                Aux aux = null;
                if (p.has("aux") && p.get("aux").isJsonObject()) {
                    JsonObject a = p.getAsJsonObject("aux");
                    aux = new Aux(point(a.getAsJsonArray("at")), a.has("yaw") ? a.get("yaw").getAsFloat() : 0f,
                            points(a, "way"));
                }
                posts.put(e.getKey(), new Post(e.getKey(), point(p.getAsJsonArray("at")),
                        p.has("yaw") ? p.get("yaw").getAsFloat() : 0f, str(p, "kind", e.getKey()), strings(p, "acts"),
                        !p.has("talk") || p.get("talk").getAsBoolean(), p.has("inside") && p.get("inside").getAsBoolean(),
                        aux, p.has("lamp") ? point(p.getAsJsonArray("lamp")) : null));
            }
        }
        List<Hour> hours = new ArrayList<>();
        for (JsonElement e : arr(o, "hours")) {
            JsonArray a = e.getAsJsonArray();
            List<String> keys = new ArrayList<>();
            for (JsonElement k : a.get(2).getAsJsonArray()) {
                if (posts.containsKey(k.getAsString())) {
                    keys.add(k.getAsString());
                }
            }
            hours.add(new Hour(a.get(0).getAsInt(), a.get(1).getAsInt(), List.copyOf(keys)));
        }
        Map<String, Walk> walks = new LinkedHashMap<>();
        if (o.has("walks")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("walks").entrySet()) {
                String[] ends = e.getKey().split(">", 2);
                if (ends.length < 2) {
                    continue;
                }
                JsonObject w = e.getValue().getAsJsonObject();
                List<int[]> doors = new ArrayList<>();
                for (JsonElement d : arr(w, "doors")) {
                    JsonArray a = d.getAsJsonArray();
                    doors.add(new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()});
                }
                List<Point> way = points(w, "way");
                if (way.size() >= 2) {
                    walks.put(e.getKey(), new Walk(ends[0], ends[1], way, List.copyOf(doors)));
                }
            }
        }
        return new Npc(id, str(o, "trade", ""), str(o, "day", "stay"), o.has("stay") && o.get("stay").getAsBoolean(),
                o.has("ambient") && o.get("ambient").getAsBoolean(), Collections.unmodifiableMap(posts),
                List.copyOf(hours), Collections.unmodifiableMap(walks));
    }

    private static Point point(JsonArray a) {
        return new Point(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    private static List<Point> points(JsonObject o, String key) {
        List<Point> out = new ArrayList<>();
        for (JsonElement e : arr(o, key)) {
            out.add(point(e.getAsJsonArray()));
        }
        return List.copyOf(out);
    }

    private static JsonArray arr(JsonObject o, String key) {
        return o != null && o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : arr(o, key)) {
            out.add(e.getAsString());
        }
        return List.copyOf(out);
    }

    private static String str(JsonObject o, String key, String fallback) {
        return o != null && o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : fallback;
    }
}
