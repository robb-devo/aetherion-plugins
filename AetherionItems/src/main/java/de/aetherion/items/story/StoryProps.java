package de.aetherion.items.story;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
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
 * The sculpted props that tell a place's story ({@code AetherionItems/tools/storyforge}): the Exile's own lamps,
 * the Faded and what they left behind, the wrecks of the lost patrol and the remains of the King's Road. One model
 * a prop, an atlas a set; the catalog {@code story-props.json} names each prop's item and how it sits in the
 * world. Built like the boss props (same forge, same frame), so one prop is one item display.
 *
 * <p>A prop is named {@code <set>/<prop>}, for example {@code "lamps/hang"}. One block is 16 of its pixels at size
 * 1 (32 for the keepsakes); a prop that stands has its foot at the origin, its front along +z.
 */
public final class StoryProps {

    /** {@code lo}/{@code hi}: the prop's bounds in blocks at size 1, about its own origin. */
    public record Spec(int cmd, float scale, Vector3f centre, Vector3f lo, Vector3f hi) {
        public float height() {
            return hi.y - lo.y;
        }
    }

    public static final String TAG = "ae_story_prop";
    private static final Quaternionf HALF_TURN = new Quaternionf().rotateY((float) Math.PI);
    private static volatile Map<String, Spec> props = Map.of();
    private static volatile Material material = Material.NAUTILUS_SHELL;

    private StoryProps() {
    }

    /** Reads the catalog. Safe to call again (reload). */
    public static void load(Plugin plugin) {
        Map<String, Spec> loaded = new HashMap<>();
        try (InputStream in = plugin.getResource("story-props.json")) {
            if (in != null) {
                try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    read(JsonParser.parseReader(reader).getAsJsonObject(), loaded);
                }
            }
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not read story-props.json: the story sites show no props", ex);
        }
        props = loaded;
        Set<String> sets = new TreeSet<>();
        for (String key : loaded.keySet()) {
            sets.add(key.substring(0, Math.max(0, key.indexOf('/'))));
        }
        plugin.getLogger().info("[Proof] Story props: " + loaded.size() + " modelled props in " + sets.size()
                + " sets " + sets + ".");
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
                    vec(o, "lo"), vec(o, "hi")));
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

    /** The item whose model is this prop, or null for a name the catalog does not know. */
    public static ItemStack item(String key) {
        Spec spec = props.get(key);
        if (spec == null) {
            return null;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(spec.cmd());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /** The matrix of an item display that shows the prop with its origin at the display, turned and sized. */
    public static Matrix4f frame(String key, Quaternionf rot, float size) {
        Spec spec = props.get(key);
        Matrix4f m = new Matrix4f();
        if (rot != null) {
            m.rotate(rot);
        }
        if (spec == null) {
            return m.scale(0.0001f);
        }
        return m.scale(size).translate(spec.centre()).rotate(HALF_TURN).scale(spec.scale());
    }

    /**
     * Stands the prop in the world: its origin at {@code at}, its front toward {@code yaw} (as a player's yaw),
     * {@code size} times as large as it was sculpted. {@code light} 0..15 lights it by itself (a lamp, a Faded),
     * -1 leaves it to the world's light. Never saved; null for an unknown prop.
     */
    public static ItemDisplay stand(Location at, String key, float yaw, float size, int light, float viewRange) {
        World world = at == null ? null : at.getWorld();
        ItemStack stack = item(key);
        if (world == null || stack == null) {
            return null;
        }
        Matrix4f frame = frame(key, new Quaternionf().rotateY((float) Math.toRadians(-yaw)), size);
        Location spot = at.clone();
        spot.setYaw(0f);
        spot.setPitch(0f);
        return world.spawn(spot, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(stack);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.FIXED);
            d.setViewRange(viewRange);
            d.setShadowRadius(0f);
            d.setShadowStrength(0f);
            if (light >= 0) {
                int b = Math.min(15, light);
                d.setBrightness(new Display.Brightness(b, b));
            }
            d.setTransformationMatrix(frame);
        });
    }
}
