package de.aetherion.quests.isle;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * One job of the notice board (round islewalk; Robb, 2026-12-18: "öffnet das echt iwie jeden tag 3 aufträge, von
 * random iwie 10-20? nichts wildes ... von allem sein? gather, kill, deliver, craft, find"). The jobs are written by
 * hand in {@code board/jobs.yml}, one list per board's pool; this reads and checks them. Pure (Bukkit's YAML reader
 * only), so the tests check the real file against the repository's own item, NPC and recipe lists.
 *
 * <p>Where a job ends is fixed by its kind, the same for every job: a delivery at the person it is for, a find at the
 * place, and whatever is brought or proved (gather, craft, kill) back at the board. A craft job counts what is made
 * from the moment it is taken, as a quest's craft goal does, and the things made stay with the player: the board
 * wants to know that the work was done, the goods are the crafter's own.
 */
public final class BoardJob {

    /** What a job asks. */
    public enum Kind {
        /** Bring {@code amount} of {@code item} to the board. */
        GATHER,
        /** Defeat {@code amount} monsters of the kinds {@code mobs} in {@code zone}, then report at the board. */
        KILL,
        /** Hand {@code amount} of {@code item} to the NPC {@code npc}. */
        DELIVER,
        /** Make {@code amount} by {@code recipe} (counted from the take on, kept by the player), then report. */
        CRAFT,
        /** Reach the {@code place}: done on the spot. */
        FIND;

        static Kind parse(String raw) {
            if (raw == null) {
                return null;
            }
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
    }

    /**
     * A job's place: its name as the island's maps call it, where it is and how close counts. A find is done there;
     * another job is led there while it is out there (the Borderlands' gate for a kill), until the player is in it.
     */
    public record Place(String name, double x, double y, double z, double radius) {
    }

    /** What the checks need to know of the running game (live: the registries; tests: the repository's sources). */
    public interface Registry {
        /** A vanilla item ({@code WHEAT}) or an Items id ({@code borderland_silk}). */
        boolean item(String id);

        /** A placed NPC that takes deliveries (a living NPC with its talk). */
        boolean npc(String id);

        /** A recipe of the Recipe Book. */
        boolean recipe(String id);

        /** A monster kind ({@code SPIDER}). */
        boolean mob(String type);
    }

    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    /** The longest hook that still reads as one line on the board's card (about as wide as a quest card's). */
    static final int HOOK_MAX = 48;

    private final String id;
    private final String pool;
    private final Kind kind;
    private final String title;
    private final String hook;
    private final String info;
    private final String item;
    private final String what;
    private final int amount;
    private final List<String> mobs;
    private final String zone;
    private final String npc;
    private final String recipe;
    private final Place place;
    private final String where;
    private final int coins;
    private final int exp;
    private final String done;

    private BoardJob(String id, String pool, ConfigurationSection s) {
        this.id = id;
        this.pool = pool;
        this.kind = Kind.parse(s.getString("kind"));
        this.title = s.getString("title", "").trim();
        this.hook = s.getString("hook", "").trim();
        this.info = s.getString("info", "").trim();
        String recipeId = s.getString("recipe");
        this.recipe = recipeId == null ? null : recipeId.trim().toLowerCase(Locale.ROOT);
        String itemId = s.getString("item");
        this.item = itemId != null ? itemId.trim() : this.recipe;
        this.amount = s.getInt("amount", kind == Kind.FIND ? 1 : 0);
        List<String> raw = s.getStringList("mobs");
        List<String> types = new ArrayList<>();
        for (String type : raw) {
            if (type != null && !type.isBlank()) {
                types.add(type.trim().toUpperCase(Locale.ROOT));
            }
        }
        this.mobs = List.copyOf(types);
        this.zone = s.getString("zone", kind == Kind.KILL ? "borderlands" : null);
        String npcId = s.getString("npc");
        this.npc = npcId == null ? null : npcId.trim().toLowerCase(Locale.ROOT);
        ConfigurationSection p = s.getConfigurationSection("place");
        this.place = p == null ? null : new Place(p.getString("name", "").trim(), p.getDouble("x"), p.getDouble("y"),
                p.getDouble("z"), p.getDouble("radius", 6.0));
        String named = s.getString("what");
        this.what = named != null && !named.isBlank() ? named.trim() : pretty(this.item);
        this.where = s.getString("where", "").trim();
        this.coins = s.getInt("pays.coins", 0);
        this.exp = s.getInt("pays.exp", 0);
        this.done = s.getString("done", "").trim();
    }

    /** Every job of every pool in a jobs.yml text (the top level keys are the pools). Bad YAML: no jobs. */
    public static List<BoardJob> parse(String yamlText) {
        List<BoardJob> out = new ArrayList<>();
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(yamlText == null ? "" : yamlText);
        } catch (org.bukkit.configuration.InvalidConfigurationException ex) {
            return out;
        }
        for (String pool : yaml.getKeys(false)) {
            ConfigurationSection jobs = yaml.getConfigurationSection(pool);
            if (jobs == null) {
                continue;
            }
            for (String id : jobs.getKeys(false)) {
                ConfigurationSection s = jobs.getConfigurationSection(id);
                if (s != null) {
                    out.add(new BoardJob(id.toLowerCase(Locale.ROOT), pool.toLowerCase(Locale.ROOT), s));
                }
            }
        }
        return out;
    }

    /** The jobs of one pool, in the file's order, keyed by id. */
    public static Map<String, BoardJob> pool(List<BoardJob> all, String pool) {
        Map<String, BoardJob> out = new LinkedHashMap<>();
        for (BoardJob job : all) {
            if (job.pool.equalsIgnoreCase(pool)) {
                out.put(job.id, job);
            }
        }
        return out;
    }

    /** What is wrong with this job (empty: nothing); a job with problems never goes up on a board. */
    public List<String> problems(Registry registry) {
        List<String> out = new ArrayList<>();
        String at = pool + "." + id + ": ";
        if (!ID.matcher(id).matches()) {
            out.add(at + "an id is lower case letters, digits and _");
        }
        if (kind == null) {
            out.add(at + "kind is none of gather, kill, deliver, craft, find");
            return out;
        }
        if (title.isEmpty() || title.length() > 32) {
            out.add(at + "a title of 1 to 32 characters");
        }
        if (hook.isEmpty() || hook.length() > HOOK_MAX) {
            out.add(at + "a hook of 1 to " + HOOK_MAX + " characters (one line on the board)");
        }
        if (info.isEmpty() || info.length() > 240) {
            out.add(at + "an info of 1 to 240 characters");
        }
        if (done.isEmpty()) {
            out.add(at + "no done line");
        }
        if (amount < 1 || amount > 64) {
            out.add(at + "amount " + amount + " is not 1 to 64");
        }
        if (coins < 1 || coins > 250 || exp < 0 || exp > 150) {
            out.add(at + "pays coins 1 to 250 and exp 0 to 150 (side errands pay 120 to 250 coins, small quests 60 to"
                    + " 180 coins and 70 to 130 EXP)");
        }
        switch (kind) {
            case GATHER, DELIVER -> {
                if (item == null || registry != null && !registry.item(item)) {
                    out.add(at + "item " + item + " is no vanilla item and no Items id");
                }
            }
            case CRAFT -> {
                if (recipe == null || registry != null && !registry.recipe(recipe)) {
                    out.add(at + "recipe " + recipe + " is not in the Recipe Book");
                }
            }
            case KILL -> {
                // no mobs listed: any hostile of the zone counts
                for (String type : mobs) {
                    if (registry != null && !registry.mob(type)) {
                        out.add(at + "mob " + type + " is no monster kind");
                    }
                }
                if (zone == null || !"borderlands".equalsIgnoreCase(zone)) {
                    out.add(at + "zone " + zone + " is unknown (borderlands)");
                }
            }
            case FIND -> {
                if (place == null || place.name().isEmpty()) {
                    out.add(at + "a find needs a place with a name");
                }
            }
            default -> {
            }
        }
        // any job may name a place: a find is done there, the others are led there while they are out there
        if (place != null && (place.name().isEmpty() || place.radius() < 2.0 || place.radius() > 30.0)) {
            out.add(at + "a place has a name and a radius of 2 to 30 (" + place.radius() + ")");
        }
        if (kind == Kind.DELIVER && (npc == null || registry != null && !registry.npc(npc))) {
            out.add(at + "npc " + npc + " is no placed NPC that takes deliveries");
        }
        return out;
    }

    /** "IRON_INGOT" / "borderland_silk" as a player reads it: "Iron Ingot", "Borderland Silk". */
    static String pretty(String id) {
        if (id == null || id.isBlank()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String word : id.toLowerCase(Locale.ROOT).split("_+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    /** True when {@code item} names a vanilla item (Material names are upper case in jobs.yml). */
    static boolean vanilla(String item) {
        return item != null && !item.isEmpty() && item.equals(item.toUpperCase(Locale.ROOT));
    }

    /** What the job asks, short, for the board's card and the HUD: "24 Wheat", "6 Wall Crawlers", "Find: The Veil". */
    public String asks() {
        return switch (kind) {
            case FIND -> place == null ? title : place.name();
            case KILL, GATHER, DELIVER, CRAFT -> amount + " " + what;
        };
    }

    // ------------------------------------------------------------------ getters

    public String id() {
        return id;
    }

    public String pool() {
        return pool;
    }

    public Kind kind() {
        return kind;
    }

    public String title() {
        return title;
    }

    public String hook() {
        return hook;
    }

    public String info() {
        return info;
    }

    public String item() {
        return item;
    }

    public String what() {
        return what;
    }

    public int amount() {
        return amount;
    }

    public List<String> mobs() {
        return mobs;
    }

    public String zone() {
        return zone;
    }

    public String npc() {
        return npc;
    }

    public String recipe() {
        return recipe;
    }

    public Place place() {
        return place;
    }

    public String where() {
        return where;
    }

    public int coins() {
        return coins;
    }

    public int exp() {
        return exp;
    }

    public String done() {
        return done;
    }

    /** Ends at the board (gather, kill, craft): the player comes back to hand in or report. */
    public boolean endsAtBoard() {
        return kind == Kind.GATHER || kind == Kind.KILL || kind == Kind.CRAFT;
    }

    @Override
    public String toString() {
        return pool + "." + id;
    }
}
