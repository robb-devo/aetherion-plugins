package de.aetherion.aethermobs.pet.body;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.aetherion.items.model.Rarity;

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
 * Modelled bodies: the catalog written by {@code Aethermobs/tools/petforge} ({@code pet-bodies.json}).
 *
 * <p>A forged body has the same bones the gaits move, but every bone carries modelled, textured parts (one item
 * model each) instead of boxes of wool: a whole head with snout, ears and face is one display entity. A species
 * the catalog does not know keeps its old body from {@link PetBodies}, so the two live side by side while the
 * catalog grows.
 *
 * <p>The file inside the jar is the truth. A file of the same name in the plugin's data folder wins over it:
 * that is how a new look is tried on a test server without building a jar.
 */
public final class ForgedBodies {

    private record BoneSpec(String name, int parent, float x, float y, float z, float rx, float ry, float rz) {
    }

    private record PartSpec(String name, int bone, int cmd, int shiny, float scale, int tier, float ox, float oy,
                            float oz, boolean bright, boolean shadow, float view, Rarity min,
                            Map<String, int[]> alts) {
    }

    private record Spec(Skeleton skeleton, boolean dragon, float size, float top, float middle, float bodyHalf,
                        float[] bounds, List<BoneSpec> bones, Map<String, int[]> roles, List<PartSpec> parts) {
    }

    private static volatile Map<String, Spec> species = Map.of();
    /** Menu icon models (a head with its ears, written by petforge as {@code <id>/icon}), by species. */
    private static volatile Map<String, Integer> icons = Map.of();
    private static volatile Material material = Material.PHANTOM_MEMBRANE;

    private ForgedBodies() {
    }

    /** Reads the catalog. Safe to call again (reload). */
    public static void load(Plugin plugin) {
        Map<String, Spec> loaded = new HashMap<>();
        Map<String, Integer> iconCodes = new HashMap<>();
        try {
            File override = new File(plugin.getDataFolder(), "pet-bodies.json");
            JsonObject root;
            if (override.isFile()) {
                root = JsonParser.parseString(Files.readString(override.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
                plugin.getLogger().info("Pet bodies: reading " + override.getPath() + " (wins over the jar's catalog).");
            } else {
                try (InputStream in = plugin.getResource("pet-bodies.json")) {
                    if (in == null) {
                        species = Map.of();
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
            JsonObject all = root.getAsJsonObject("species");
            for (Map.Entry<String, JsonElement> e : all.entrySet()) {
                try {
                    loaded.put(e.getKey().toLowerCase(Locale.ROOT), read(e.getValue().getAsJsonObject()));
                    JsonObject entry = e.getValue().getAsJsonObject();
                    if (entry.has("icon")) {
                        iconCodes.put(e.getKey().toLowerCase(Locale.ROOT), entry.get("icon").getAsInt());
                    }
                } catch (RuntimeException ex) {
                    plugin.getLogger().warning("Pet body '" + e.getKey() + "' is broken in the catalog (" + ex
                            + "): it keeps its old body.");
                }
            }
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not read pet-bodies.json: every pet keeps its old body", ex);
        }
        species = loaded;
        icons = iconCodes;
        plugin.getLogger().info("Pet bodies: " + loaded.size() + " modelled species.");
    }

    /** The species' modelled menu icon, or null when the catalog has none for it. */
    public static ItemStack icon(String id) {
        Integer cmd = id == null ? null : icons.get(id.toLowerCase(Locale.ROOT));
        return cmd == null ? null : model(cmd);
    }

    public static boolean has(String id) {
        return id != null && species.containsKey(id.toLowerCase(Locale.ROOT));
    }

    private static Spec read(JsonObject o) {
        Skeleton skeleton = Skeleton.valueOf(o.get("skeleton").getAsString().toUpperCase(Locale.ROOT));
        List<BoneSpec> bones = new ArrayList<>();
        for (JsonElement be : o.getAsJsonArray("bones")) {
            JsonObject b = be.getAsJsonObject();
            bones.add(new BoneSpec(b.get("n").getAsString(), b.get("p").getAsInt(), f(b, "x"), f(b, "y"), f(b, "z"),
                    f(b, "rx"), f(b, "ry"), f(b, "rz")));
        }
        Map<String, int[]> roles = new HashMap<>();
        for (Map.Entry<String, JsonElement> r : o.getAsJsonObject("roles").entrySet()) {
            if (r.getValue().isJsonArray()) {
                JsonArray a = r.getValue().getAsJsonArray();
                int[] v = new int[a.size()];
                for (int i = 0; i < v.length; i++) {
                    v[i] = a.get(i).getAsInt();
                }
                roles.put(r.getKey(), v);
            } else {
                roles.put(r.getKey(), new int[] {r.getValue().getAsInt()});
            }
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
            Map<String, int[]> alts = new HashMap<>();
            if (p.has("alt")) {
                for (Map.Entry<String, JsonElement> a : p.getAsJsonObject("alt").entrySet()) {
                    JsonArray pair = a.getValue().getAsJsonArray();
                    alts.put(a.getKey(), new int[] {pair.get(0).getAsInt(), pair.get(1).getAsInt()});
                }
            }
            Rarity min = p.has("min") ? Rarity.valueOf(p.get("min").getAsString().toUpperCase(Locale.ROOT)) : null;
            parts.add(new PartSpec(p.get("n").getAsString(), p.get("b").getAsInt(), p.get("cmd").getAsInt(),
                    p.has("shiny") ? p.get("shiny").getAsInt() : p.get("cmd").getAsInt(), f(p, "s"),
                    p.has("tier") ? p.get("tier").getAsInt() : Rig.CORE, ox, oy, oz,
                    p.has("bright") && p.get("bright").getAsBoolean(), p.has("shadow") && p.get("shadow").getAsBoolean(),
                    p.has("view") ? p.get("view").getAsFloat() : -1f, min, alts));
        }
        float[] bounds = null;
        if (o.has("bounds")) {
            JsonArray a = o.getAsJsonArray("bounds");
            bounds = new float[6];
            for (int i = 0; i < 6; i++) {
                bounds[i] = a.get(i).getAsFloat();
            }
        }
        return new Spec(skeleton, o.has("dragon") && o.get("dragon").getAsBoolean(),
                o.has("size") ? o.get("size").getAsFloat() : 1f, f(o, "top"), f(o, "middle"), f(o, "bodyHalf"),
                bounds, bones, roles, parts);
    }

    private static float f(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsFloat() : 0f;
    }

    private static ItemStack model(int cmd) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /**
     * The modelled body of {@code id}, or null when the catalog has none.
     *
     * @param rarity parts marked for a rarity are only built from that rarity on
     * @param shiny  the shiny coat instead of the normal one
     */
    static Rig create(String id, Rarity rarity, boolean shiny) {
        Spec spec = id == null ? null : species.get(id.toLowerCase(Locale.ROOT));
        if (spec == null) {
            return null;
        }
        Rig rig = new Rig(spec.skeleton(), spec.dragon());
        for (BoneSpec b : spec.bones()) {
            rig.bone(b.name(), b.parent(), b.x(), b.y(), b.z(), b.rx(), b.ry(), b.rz());
        }
        Rig.Roles r = rig.roles();
        for (Map.Entry<String, int[]> e : spec.roles().entrySet()) {
            int[] v = e.getValue();
            switch (e.getKey()) {
                case "body" -> r.body = v[0];
                case "chest" -> r.chest = v[0];
                case "head" -> r.head = v[0];
                case "jaw" -> r.jaw = v[0];
                case "neck" -> r.neck = v;
                case "tail" -> r.tail = v;
                case "legs" -> r.legs = v;
                case "arms" -> r.arms = v;
                case "wings" -> r.wings = v;
                case "ears" -> r.ears = v;
                case "fins" -> r.fins = v;
                case "tentacles" -> r.tentacles = v;
                case "orbit" -> r.orbit = v;
                case "segments" -> r.segments = v;
                case "spikes" -> r.spikes = v;
                default -> {
                }
            }
        }
        int have = rarity == null ? 0 : rarity.ordinal();
        for (PartSpec p : spec.parts()) {
            if (p.min() != null && have < p.min().ordinal()) {
                continue;
            }
            // item displays show a model turned half round: the part turns it back
            Rig.Part part = rig.item(p.bone(), model(shiny ? p.shiny() : p.cmd()), p.ox(), p.oy(), p.oz(), p.scale(),
                    0f, 180f, 0f, p.tier());
            if (p.bright()) {
                part.bright();
            }
            if (p.shadow()) {
                part.shadow();
                r.bodyParts.add(part);
            }
            if (p.view() > 0f) {
                part.view(p.view());
            }
            for (Map.Entry<String, int[]> alt : p.alts().entrySet()) {
                part.alt(alt.getKey(), model(alt.getValue()[shiny ? 1 : 0]));
            }
        }
        rig.size = spec.size();
        rig.top = spec.top();
        rig.middle = spec.middle();
        rig.bodyHalf = spec.bodyHalf();
        rig.bounds = spec.bounds();
        return rig;
    }
}
