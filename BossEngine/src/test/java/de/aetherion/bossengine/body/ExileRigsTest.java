package de.aetherion.bossengine.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Location;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Exile bosses' rigs and the models made for them stay one thing.
 *
 * <p>Every box of a rig (the doll, the Hand, the statue, the dragon, the serpent's head) is shown as the model
 * {@code <set>/p<index>} (see {@link BossBlocks}); the forge ({@code tools/bossforge/exile.py}) makes those
 * models from {@code exile_rigs.json}, which this test writes to {@code target/}. A box added to a rig without
 * running the forge again would be shown as the block it used to be: this test fails then.
 */
class ExileRigsTest {

    private static final String SAINT = "de.aetherion.bossengine.instance.saint.";
    private static final String EATER = "de.aetherion.bossengine.instance.worldeater.";

    @Test
    void everyBoxOfEveryRigHasItsModel() throws Exception {
        Map<String, Object> rigs = new LinkedHashMap<>();
        rigs.put("saint", field(make(SAINT + "SaintBody"), "skeleton", "sk", "rig"));
        rigs.put("hand", field(make(SAINT + "HandBody"), "skeleton", "sk", "rig"));
        rigs.put("unbroken", field(make(EATER + "UnbrokenBody"), "rig"));
        Location nowhere = new Location(null, 0, 0, 0);
        Object fx = construct(EATER + "WeFx", new Class<?>[] {Location.class,
                Class.forName("de.aetherion.bossengine.util.BossKeys"), java.util.UUID.class}, nowhere, null, null);
        rigs.put("nihil", field(construct(EATER + "Serpent", new Class<?>[] {fx.getClass(), int.class}, fx, 0), "head"));
        rigs.put("aetherion", field(construct("de.aetherion.bossengine.instance.SovereignBody", new Class<?>[] {
                Location.class, Class.forName("de.aetherion.bossengine.util.BossKeys"), java.util.UUID.class},
                nowhere, null, null), "rig"));

        JsonObject dump = new JsonObject();
        for (Map.Entry<String, Object> e : rigs.entrySet()) {
            dump.add(e.getKey(), dump(e.getValue()));
        }
        Path out = Path.of("target", "exile_rigs.json");
        Files.createDirectories(out.getParent());
        Files.writeString(out, new GsonBuilder().create().toJson(dump) + "\n", StandardCharsets.UTF_8);

        InputStream in = getClass().getResourceAsStream("/boss-blocks.json");
        assertNotNull(in, "boss-blocks.json is in the jar");
        try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject blocks = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("blocks");
            for (String rig : rigs.keySet()) {
                // the Hand is Seraphine's: its boxes are saint/h<i>, every other rig's are <rig>/p<i>
                String name = rig.equals("hand") ? "saint/h" : rig + "/p";
                JsonArray boxes = dump.getAsJsonArray(rig);
                assertTrue(boxes.size() > 0, rig + " has boxes");
                for (int i = 0; i < boxes.size(); i++) {
                    if (boxes.get(i).getAsJsonObject().get("item").getAsBoolean()) {
                        continue;
                    }
                    assertTrue(blocks.has(name + i), "the model " + name + i + " is missing: copy "
                            + "target/exile_rigs.json to tools/bossforge/ and run exile.py write");
                }
                assertEquals(false, blocks.has(name + boxes.size()), rig + " has a model for a box that is gone");
            }
        }
    }

    /* ------------------------------------------------------------------ the rest pose of a rig, by reflection */

    private static JsonArray dump(Object rig) throws Exception {
        List<?> bones = (List<?>) get(rig, "bones");
        List<?> pieces = (List<?>) get(rig, "pieces");
        Map<Object, Vector3f> pos = new IdentityHashMap<>();
        Map<Object, Quaternionf> rot = new IdentityHashMap<>();
        Map<Object, Integer> index = new IdentityHashMap<>();
        for (Object b : bones) {
            Object parent = get(b, "parent");
            Vector3f pPos = parent == null ? new Vector3f() : pos.get(parent);
            Quaternionf pRot = parent == null ? new Quaternionf() : rot.get(parent);
            Vector3f off = pRot.transform(new Vector3f((Vector3f) get(b, "offset")));
            pos.put(b, new Vector3f(pPos).add(off));
            rot.put(b, new Quaternionf(pRot).mul((Quaternionf) get(b, "rest")));
            index.put(b, index.size());
        }
        JsonArray out = new JsonArray();
        for (Object p : pieces) {
            Object bone = get(p, "bone");
            Vector3f size = (Vector3f) get(p, "size");
            Vector3f centre = rot.get(bone).transform(new Vector3f((Vector3f) get(p, "center"))).add(pos.get(bone));
            Quaternionf q = new Quaternionf(rot.get(bone)).mul((Quaternionf) get(p, "rot"));
            JsonObject o = new JsonObject();
            o.addProperty("bone", index.get(bone));
            o.addProperty("group", String.valueOf(get(p, "group")));
            Object material = get(p, "material");
            o.addProperty("mat", material == null ? "" : material.toString().toLowerCase(java.util.Locale.ROOT));
            o.addProperty("item", has(p, "item") && (boolean) get(p, "item"));
            o.add("s", vec(size.x, size.y, size.z));
            o.add("c", vec(centre.x, centre.y, centre.z));
            o.add("q", vec(q.x, q.y, q.z, q.w));
            out.add(o);
        }
        return out;
    }

    private static JsonArray vec(float... v) {
        JsonArray a = new JsonArray();
        for (float f : v) {
            a.add(Math.round(f * 10000f) / 10000f);
        }
        return a;
    }

    private static Object make(String type) throws Exception {
        Constructor<?> c = Class.forName(type).getDeclaredConstructor();
        c.setAccessible(true);
        return c.newInstance();
    }

    private static Object construct(String type, Class<?>[] types, Object... args) throws Exception {
        Constructor<?> c = Class.forName(type).getDeclaredConstructor(types);
        c.setAccessible(true);
        return c.newInstance(args);
    }

    private static boolean has(Object o, String name) {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try {
                c.getDeclaredField(name);
                return true;
            } catch (NoSuchFieldException ignored) {
                // look further up
            }
        }
        return false;
    }

    private static Object get(Object o, String name) throws Exception {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException ignored) {
                // look further up
            }
        }
        throw new NoSuchFieldException(o.getClass().getName() + "." + name);
    }

    /** The first of the named fields that exists (the rigs call their skeleton differently). */
    private static Object field(Object o, String... names) throws Exception {
        for (String name : names) {
            if (has(o, name)) {
                return get(o, name);
            }
        }
        throw new NoSuchFieldException(o.getClass().getName() + ": none of " + String.join(", ", names));
    }
}
