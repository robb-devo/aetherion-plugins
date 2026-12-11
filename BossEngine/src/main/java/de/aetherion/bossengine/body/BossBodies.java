package de.aetherion.bossengine.body;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/**
 * The modelled boss bodies: the catalog written by {@code BossEngine/tools/bossforge} ({@code boss-bodies.json}).
 *
 * <p>A boss the catalog knows is still a vanilla mob underneath (its walking, its hits and its hit box stay), but
 * nobody sees that mob: {@link BossBody} hides it and shows a bone tree of modelled, painted parts in its place,
 * one item display a part. A boss the catalog does not know keeps the look it had.
 *
 * <p>The file inside the jar is the truth. A file of the same name in the plugin's data folder wins over it, so a
 * new look can be tried on a test server without a jar. {@code bodies.enabled: false} in the config switches every
 * body off (the bosses are their old dressed mobs again).
 */
public final class BossBodies {

    /** The CustomModelData of the model that shows nothing: what a hidden boss "holds" so its hands look empty. */
    public static final int NOTHING = 9100;

    record BoneSpec(String name, int parent, float x, float y, float z, float rx, float ry, float rz) {
    }

    record PartSpec(String name, int bone, int cmd, float scale, float ox, float oy, float oz, boolean bright,
                    boolean alt) {
    }

    record PointSpec(int bone, float x, float y, float z) {
    }

    record Spec(String id, float size, float scaleRef, String clips, float height, List<BoneSpec> bones,
                List<PartSpec> parts, Map<String, PointSpec> points) {
    }

    private static volatile Map<String, Spec> bodies = Map.of();
    private static volatile Material material = Material.MUSIC_DISC_RELIC;
    private static volatile boolean enabled = true;

    private BossBodies() {
    }

    /** Reads the catalog. Safe to call again (reload). */
    public static void load(Plugin plugin) {
        enabled = plugin.getConfig().getBoolean("bodies.enabled", true);
        Map<String, Spec> loaded = new HashMap<>();
        try {
            File override = new File(plugin.getDataFolder(), "boss-bodies.json");
            JsonObject root;
            if (override.isFile()) {
                root = JsonParser.parseString(Files.readString(override.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
                plugin.getLogger().info("Boss bodies: reading " + override.getPath() + " (wins over the jar's catalog).");
            } else {
                try (InputStream in = plugin.getResource("boss-bodies.json")) {
                    if (in == null) {
                        bodies = Map.of();
                        return;
                    }
                    try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                        root = JsonParser.parseReader(reader).getAsJsonObject();
                    }
                }
            }
            if (root.has("material")) {
                Material m = Material.matchMaterial(root.get("material").getAsString());
                if (m != null) {
                    material = m;
                }
            }
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("bodies").entrySet()) {
                try {
                    String id = e.getKey().toLowerCase(Locale.ROOT);
                    loaded.put(id, read(id, e.getValue().getAsJsonObject()));
                } catch (RuntimeException ex) {
                    plugin.getLogger().warning("Boss body '" + e.getKey() + "' is broken in the catalog (" + ex
                            + "): that boss keeps its old look.");
                }
            }
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not read boss-bodies.json: every boss keeps its old look", ex);
        }
        bodies = loaded;
        StringBuilder names = new StringBuilder();
        for (Spec spec : loaded.values()) {
            names.append(names.isEmpty() ? "" : ", ").append(spec.id()).append(" (").append(spec.parts().size())
                    .append(" parts)");
        }
        plugin.getLogger().info("[Proof] Boss bodies: " + (enabled ? "" : "SWITCHED OFF in the config, ")
                + loaded.size() + " modelled: " + names + ".");
    }

    public static boolean has(String id) {
        return enabled && id != null && bodies.containsKey(id.toLowerCase(Locale.ROOT));
    }

    static Spec spec(String id) {
        return enabled && id != null ? bodies.get(id.toLowerCase(Locale.ROOT)) : null;
    }

    /**
     * The item that shows one part of a body on its own ({@code mob_shot_stone}, {@code shot}): what a monster
     * throws flies as that. Null when the catalog has no such body or part, or bodies are switched off.
     */
    public static ItemStack part(String id, String part) {
        Spec spec = spec(id);
        if (spec == null || part == null) {
            return null;
        }
        for (PartSpec p : spec.parts()) {
            if (p.name().equals(part)) {
                return model(p.cmd());
            }
        }
        return null;
    }

    static ItemStack model(int cmd) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /**
     * The same item, shown as nothing: the hidden mob keeps what it holds (a skeleton that loses its bow gets a
     * melee goal; a held blade is part of what a hit does), but the pack draws the model that has no faces.
     */
    static ItemStack unseen(ItemStack held) {
        if (held == null || held.getType().isAir()) {
            return held;
        }
        ItemStack stack = new ItemStack(held.getType());
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(NOTHING);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static Spec read(String id, JsonObject o) {
        List<BoneSpec> bones = new ArrayList<>();
        for (JsonElement be : o.getAsJsonArray("bones")) {
            JsonObject b = be.getAsJsonObject();
            bones.add(new BoneSpec(b.get("n").getAsString(), b.get("p").getAsInt(), f(b, "x"), f(b, "y"), f(b, "z"),
                    f(b, "rx"), f(b, "ry"), f(b, "rz")));
        }
        List<PartSpec> parts = new ArrayList<>();
        for (JsonElement pe : o.getAsJsonArray("parts")) {
            JsonObject p = pe.getAsJsonObject();
            float ox = 0f;
            float oy = 0f;
            float oz = 0f;
            if (p.has("o")) {
                JsonArray a = p.getAsJsonArray("o");
                ox = a.get(0).getAsFloat();
                oy = a.get(1).getAsFloat();
                oz = a.get(2).getAsFloat();
            }
            parts.add(new PartSpec(p.get("n").getAsString(), p.get("b").getAsInt(), p.get("cmd").getAsInt(),
                    f(p, "s"), ox, oy, oz, p.has("bright") && p.get("bright").getAsBoolean(),
                    p.has("alt") && p.get("alt").getAsBoolean()));
        }
        Map<String, PointSpec> points = new HashMap<>();
        if (o.has("points")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("points").entrySet()) {
                JsonArray a = e.getValue().getAsJsonArray();
                points.put(e.getKey(), new PointSpec(a.get(0).getAsInt(), a.get(1).getAsFloat(), a.get(2).getAsFloat(),
                        a.get(3).getAsFloat()));
            }
        }
        return new Spec(id, o.has("size") ? o.get("size").getAsFloat() : 1f,
                o.has("scaleRef") ? o.get("scaleRef").getAsFloat() : 1f,
                o.has("clips") ? o.get("clips").getAsString() : "HUMANOID", f(o, "height"), bones, parts, points);
    }

    private static float f(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsFloat() : 0f;
    }
}
