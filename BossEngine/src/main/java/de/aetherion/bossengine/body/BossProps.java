package de.aetherion.bossengine.body;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;

/**
 * The modelled props of the boss fights: what a boss throws, stands on, crawls out of and leaves behind (a fang, an
 * egg and its shell, a toll coin, an ash arrow, a blade in the ground). The models come from
 * {@code BossEngine/tools/bossforge/props.py}; this reads the catalog it writes ({@code boss-props.json}) and hands
 * out the item a display shows and the matrix that sets it into the world.
 *
 * <p>A prop is named {@code <set>/<prop>}, for example {@code "nugget/egg"}. It is measured like a body: one block
 * is 32 of its pixels at size 1; a prop that stands has its foot at the origin, one that flies points along +z.
 */
public final class BossProps {

    /** {@code lo}/{@code hi}: the prop's bounds in blocks at size 1, about its own origin. */
    public record Spec(int cmd, float scale, Vector3f centre, boolean bright, Vector3f lo, Vector3f hi) {
        public float height() {
            return hi.y - lo.y;
        }
    }

    private static final Quaternionf HALF_TURN = new Quaternionf().rotateY((float) Math.PI);
    private static volatile Map<String, Spec> props = Map.of();
    private static volatile Material material = Material.MUSIC_DISC_RELIC;

    private BossProps() {
    }

    /** Reads the catalog. Safe to call again (reload). */
    public static void load(Plugin plugin) {
        Map<String, Spec> loaded = new HashMap<>();
        try (InputStream in = plugin.getResource("boss-props.json")) {
            if (in != null) {
                try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    read(JsonParser.parseReader(reader).getAsJsonObject(), loaded);
                }
            }
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not read boss-props.json: the boss fights show no props", ex);
        }
        props = loaded;
        Set<String> sets = new TreeSet<>();
        for (String key : loaded.keySet()) {
            sets.add(key.substring(0, Math.max(0, key.indexOf('/'))));
        }
        plugin.getLogger().info("[Proof] Boss props: " + loaded.size() + " modelled props in " + sets.size()
                + " sets " + sets + "; no rite boss and no Pathwarden move shows a vanilla block or item sprite.");
    }

    static void read(JsonObject root, Map<String, Spec> into) {
        if (root.has("material")) {
            Material m = Material.matchMaterial(root.get("material").getAsString());
            if (m != null) {
                material = m;
            }
        }
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("props").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            into.put(e.getKey(), new Spec(o.get("cmd").getAsInt(), o.get("s").getAsFloat(), vec(o, "o"),
                    o.has("bright") && o.get("bright").getAsBoolean(), vec(o, "lo"), vec(o, "hi")));
        }
    }

    private static Vector3f vec(JsonObject o, String key) {
        if (!o.has(key)) {
            return new Vector3f();
        }
        var a = o.getAsJsonArray(key);
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    public static boolean has(String key) {
        return props.containsKey(key);
    }

    public static Spec spec(String key) {
        return props.get(key);
    }

    public static int count() {
        return props.size();
    }

    /** The item whose model is this prop; an unknown name gives the empty model, so nothing wrong is ever drawn. */
    public static ItemStack item(String key) {
        Spec spec = props.get(key);
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(spec == null ? BossBodies.NOTHING : spec.cmd());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /**
     * The matrix of an item display that shows the prop with its origin at {@code at} (relative to the display),
     * turned by {@code rot} and {@code size} times as large as it was modelled.
     */
    public static Matrix4f frame(String key, Vector3f at, Quaternionf rot, float size) {
        return frame(key, at, rot, size, size, size);
    }

    /** {@link #frame(String, Vector3f, Quaternionf, float)} with a size of its own along each of the prop's axes. */
    public static Matrix4f frame(String key, Vector3f at, Quaternionf rot, float sx, float sy, float sz) {
        Spec spec = props.get(key);
        Matrix4f m = new Matrix4f().translation(at);
        if (rot != null) {
            m.rotate(rot);
        }
        if (spec == null) {
            return m.scale(0.0001f);
        }
        return m.scale(sx, sy, sz).translate(spec.centre()).rotate(HALF_TURN).scale(spec.scale());
    }
}
