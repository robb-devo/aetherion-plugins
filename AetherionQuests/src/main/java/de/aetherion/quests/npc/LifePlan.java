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

    /**
     * Every work LifeWork makes (its switch; a work it does not know is a look about). LifePlanTest: none of the
     * plan's works falls through to a look (round islewalk: the recruits' drill did).
     */
    public static final java.util.Set<String> WORKS = java.util.Set.of(
            "ledger", "read", "count", "serve", "arrange", "carry", "sack", "sweep", "hammer", "saw", "mend_sail",
            "mend_net", "haul_net", "gut_fish", "fish_line", "light_lamp", "ring_bell", "announce", "feed_hens",
            "spyglass", "paint", "chop", "weigh", "smoke_bees", "forage", "eat", "drink", "draw", "chat", "music",
            "sharpen", "polish", "make_fast", "caulk", "adze", "plane", "bore", "tar", "drill", "look");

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
     * Where an NPC sits or lies (version 2): a seat's middle with y on its top, or a bed's middle with y on the
     * mattress; {@code yaw}: the way a sitter faces, or a bed's way from the head to the foot.
     */
    public record Spot(double x, double y, double z, float yaw) {
        public Point point() {
            return new Point(x, y, z);
        }
    }

    /** A seat in one of the moving scenes (Core's SceneAccess): the scene's id and the seat's number. */
    public record Ride(String scene, int seat) {
    }

    /**
     * A place an NPC is at during part of its day. {@code talk}: the plan made sure the talk field has its room here
     * (check.py stage_room or desk_room); elsewhere a clicked NPC finds the nearest spot with room itself.
     * {@code inside}: behind its own door.
     * <p>
     * Version 2 (round islelife): {@code pose} "sit" with a {@code seat} (it sits there, and stands up to walk on),
     * "sleep" with a {@code bed} (it lies on the bed, a click wakes it), a {@code ride} (it sits in a scene's seat
     * while the scene has it out, else stands at {@code at}) and {@code lampOn} for a lamp post (the work light_lamp
     * lights the lamp or puts it out; null in a version 1 plan: lit by evening, put out by dawn).
     */
    public record Post(String key, Point at, float yaw, String kind, List<String> acts, boolean talk, boolean inside,
                       Aux aux, Point lamp, String pose, Spot seat, Spot bed, Ride ride, Boolean lampOn,
                       Float workYaw, List<String> workActs, List<Point> workWay) {

        /** A version 1 post: it stands. */
        public Post(String key, Point at, float yaw, String kind, List<String> acts, boolean talk, boolean inside,
                    Aux aux, Point lamp) {
            this(key, at, yaw, kind, acts, talk, inside, aux, lamp, "stand", null, null, null, null, null, List.of(),
                    List.of());
        }

        /** A version 2 post without a work facing of its own. */
        public Post(String key, Point at, float yaw, String kind, List<String> acts, boolean talk, boolean inside,
                    Aux aux, Point lamp, String pose, Spot seat, Spot bed, Ride ride, Boolean lampOn) {
            this(key, at, yaw, kind, acts, talk, inside, aux, lamp, pose, seat, bed, ride, lampOn, null, List.of(),
                    List.of());
        }

        /** A version 2 post whose works are all done on its own spot. */
        public Post(String key, Point at, float yaw, String kind, List<String> acts, boolean talk, boolean inside,
                    Aux aux, Point lamp, String pose, Spot seat, Spot bed, Ride ride, Boolean lampOn, Float workYaw,
                    List<String> workActs) {
            this(key, at, yaw, kind, acts, talk, inside, aux, lamp, pose, seat, bed, ride, lampOn, workYaw, workActs,
                    List.of());
        }

        /**
         * The way it faces for a work (round islewalk, life.py/acts.py): the thing a work is done at may stand beside
         * or behind the post (Temper's anvil at his left hand, a stall keeper's stall behind her while she faces the
         * street): for the works listed in {@code work_acts} it turns to {@code work_yaw}, for everything else (a
         * look about, a talk) it faces the way the post faces.
         */
        public float workFacing(String act) {
            return workYaw != null && act != null && workActs != null && workActs.contains(act) ? workYaw : faces();
        }

        /**
         * The few steps to where a work's thing is (round islewalk, life.py work_spot: the fishmonger's table behind her
         * stage, a bench three steps off): the way from the post to the work spot (the post first) when {@code act} is
         * done there, else an empty list (it works on its post). It walks there, works facing {@link #workFacing} and
         * walks back.
         */
        public List<Point> workWay(String act) {
            return workWay != null && workWay.size() >= 2 && workYaw != null && act != null && workActs != null
                    && workActs.contains(act) ? workWay : List.of();
        }

        public boolean main() {
            return "main".equals(key);
        }

        /** It sits on its seat here (a ride's seat is the scene's). */
        public boolean sits() {
            return "sit".equals(pose) && seat != null && ride == null;
        }

        /** It sleeps here, on its bed. */
        public boolean sleeps() {
            return "sleep".equals(pose) && bed != null;
        }

        /** It rides a scene's boat or cart from here. */
        public boolean rides() {
            return ride != null;
        }

        /** The way it faces here: a sitter as its seat faces. */
        public float faces() {
            return sits() ? seat.yaw() : yaw;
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
                      List<Hour> hours, Map<String, Walk> walks, String hand) {

        /** Without a hand of the plan's own (it holds what its profile gives it between works). */
        public Npc(String id, String trade, String day, boolean stay, boolean ambient, Map<String, Post> posts,
                   List<Hour> hours, Map<String, Walk> walks) {
            this(id, trade, day, stay, ambient, posts, hours, walks, null);
        }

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

    private final int version;
    private final String world;
    private final Map<String, Integer> props;
    private final Map<String, String> hands;
    private final List<Object[]> proof;
    private final Map<String, Npc> npcs;
    private final Map<String, Cast> cast;
    private final List<Event> events;

    private LifePlan(int version, String world, Map<String, Integer> props, Map<String, String> hands,
                     List<Object[]> proof, Map<String, Npc> npcs, Map<String, Cast> cast, List<Event> events) {
        this.version = version;
        this.world = world;
        this.props = props;
        this.hands = hands;
        this.proof = proof;
        this.npcs = npcs;
        this.cast = cast;
        this.events = events;
    }

    /** 1: posts to stand at; 2: posts to sit, sleep or ride at too, and lamps told on or off. */
    public int version() {
        return version;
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
     * Whether a lamplighter's work leaves its lamp lit: as the post says ({@code lamp_on}, version 2), else by the hour
     * (version 1): lit but on the dawn round (22000 to 2000).
     */
    public static boolean lampLit(Boolean lampOn, int dayTick) {
        return lampOn != null ? lampOn : !within(dayTick, 22000, 2000);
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
        int version = root.has("version") && root.get("version").isJsonPrimitive() ? root.get("version").getAsInt() : 1;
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
        return new LifePlan(version, world, Collections.unmodifiableMap(props), Collections.unmodifiableMap(hands),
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
                Spot seat = spot(p, "seat");
                Spot bed = spot(p, "bed");
                // a bed or a seat without a spot to stand at: it stands up where it lay or sat
                Point at = p.has("at") && p.get("at").isJsonArray() ? point(p.getAsJsonArray("at"))
                        : bed != null ? bed.point() : seat != null ? seat.point() : null;
                if (at == null) {
                    continue;
                }
                Ride ride = null;
                if (p.has("ride") && p.get("ride").isJsonObject()) {
                    JsonObject r = p.getAsJsonObject("ride");
                    String scene = str(r, "scene", null);
                    if (scene != null) {
                        ride = new Ride(scene, r.has("seat") ? r.get("seat").getAsInt() : 0);
                    }
                }
                Boolean lampOn = p.has("lamp_on") && p.get("lamp_on").isJsonPrimitive()
                        ? p.get("lamp_on").getAsBoolean() : null;
                float yaw = p.has("yaw") ? p.get("yaw").getAsFloat() : seat != null ? seat.yaw() : 0f;
                Float workYaw = p.has("work_yaw") && p.get("work_yaw").isJsonPrimitive()
                        ? p.get("work_yaw").getAsFloat() : null;
                posts.put(e.getKey(), new Post(e.getKey(), at, yaw, str(p, "kind", e.getKey()), strings(p, "acts"),
                        !p.has("talk") || p.get("talk").getAsBoolean(), p.has("inside") && p.get("inside").getAsBoolean(),
                        aux, p.has("lamp") ? point(p.getAsJsonArray("lamp")) : null,
                        str(p, "pose", "stand").toLowerCase(Locale.ROOT), seat, bed, ride, lampOn, workYaw,
                        strings(p, "work_acts"), points(p, "work_way")));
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
                List.copyOf(hours), Collections.unmodifiableMap(walks), str(o, "hand", null));
    }

    private static Point point(JsonArray a) {
        return new Point(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    /** {@code [x, y, z, yaw]} (yaw 0 when left out); null when the key is missing or too short. */
    private static Spot spot(JsonObject o, String key) {
        if (o == null || !o.has(key) || !o.get(key).isJsonArray()) {
            return null;
        }
        JsonArray a = o.getAsJsonArray(key);
        if (a.size() < 3) {
            return null;
        }
        return new Spot(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble(),
                a.size() > 3 ? a.get(3).getAsFloat() : 0f);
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
