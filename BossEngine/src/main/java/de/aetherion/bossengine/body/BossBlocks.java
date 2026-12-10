package de.aetherion.bossengine.body;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * The Exile bosses' own matter. Their bodies and everything they throw were built out of scaled vanilla blocks
 * (quartz, blackstone, froglight, stained glass). Each of those pieces is a painted model from
 * {@code BossEngine/tools/bossforge/exile.py} now, and this hands out the display that shows it.
 *
 * <p>A model here is made to sit where a block would: shown by an item display it fills exactly the unit cube a
 * block display fills under the same transformation (the forge writes it turned and shifted for that). So a rig
 * keeps every matrix it ever computed; only what the display shows changes.
 *
 * <p>Names: {@code <set>/<piece>} is a piece of a body or a prop, {@code <set>/<piece>@<material>} another look of
 * the same piece (the forms of the Hollow Sun, a crack that opens), {@code <set>/m_<material>} the boss's own
 * version of a plain block (its plasma, its gold, its glass), stretched like the block was.
 */
public final class BossBlocks {

    private static volatile Map<String, Integer> blocks = Map.of();
    private static volatile Material material = Material.MUSIC_DISC_RELIC;
    /** Per set: the blocks its fight shows as the blocks they are, on purpose (the ground of its island). */
    private static volatile Map<String, Set<String>> ground = Map.of();
    private static final Map<Display, String> SHOWN = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final Map<Display, String> PIECE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final Set<String> MISSED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static volatile java.util.logging.Logger logger;

    private BossBlocks() {
    }

    /** Reads the catalog. Safe to call again (reload). */
    public static void load(Plugin plugin) {
        Map<String, Integer> loaded = new HashMap<>();
        logger = plugin.getLogger();
        MISSED.clear();
        try (InputStream in = plugin.getResource("boss-blocks.json")) {
            if (in != null) {
                try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    read(JsonParser.parseReader(reader).getAsJsonObject(), loaded);
                }
            }
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not read boss-blocks.json: the Exile bosses show plain blocks", ex);
        }
        blocks = loaded;
        Set<String> sets = new TreeSet<>();
        for (String key : loaded.keySet()) {
            sets.add(key.substring(0, Math.max(0, key.indexOf('/'))));
        }
        plugin.getLogger().info("[Proof] Boss matter: " + loaded.size() + " modelled pieces in " + sets.size()
                + " sets " + sets + "; no Exile boss shows a vanilla block.");
    }

    static void read(JsonObject root, Map<String, Integer> into) {
        if (root.has("material")) {
            Material m = Material.matchMaterial(root.get("material").getAsString());
            if (m != null) {
                material = m;
            }
        }
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("blocks").entrySet()) {
            into.put(e.getKey(), e.getValue().getAsInt());
        }
        Map<String, Set<String>> plain = new HashMap<>();
        if (root.has("ground")) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("ground").entrySet()) {
                Set<String> names = new java.util.HashSet<>();
                e.getValue().getAsJsonArray().forEach(n -> names.add(n.getAsString()));
                plain.put(e.getKey(), names);
            }
        }
        ground = plain;
    }

    /** For tests: the catalog as read from a stream. */
    public static void load(Reader reader) {
        Map<String, Integer> loaded = new HashMap<>();
        read(JsonParser.parseReader(reader).getAsJsonObject(), loaded);
        blocks = loaded;
    }

    public static boolean has(String key) {
        return key != null && blocks.containsKey(key);
    }

    public static int count() {
        return blocks.size();
    }

    public static Set<String> keys() {
        return new TreeSet<>(blocks.keySet());
    }

    /** {@code <set>/m_<material>}: the boss's own version of that block. */
    public static String matter(String set, Material block) {
        return set + "/m_" + block.name().toLowerCase(Locale.ROOT);
    }

    /**
     * The name under which a piece is shown as that material: the piece's own look for it, else the boss's version
     * of the plain block, else null (nothing modelled: the caller shows the block).
     */
    public static String resolve(String set, String piece, Material block) {
        if (set == null) {
            return null;
        }
        if (piece != null) {
            if (block != null) {
                String look = set + "/" + piece + "@" + block.name().toLowerCase(Locale.ROOT);
                if (blocks.containsKey(look)) {
                    return look;
                }
            }
            String plain = set + "/" + piece;
            if (blocks.containsKey(plain)) {
                return plain;
            }
        }
        if (block != null) {
            String matter = matter(set, block);
            if (blocks.containsKey(matter)) {
                return matter;
            }
        }
        return null;
    }

    /** The item whose model is this piece; an unknown name gives the empty model. */
    public static ItemStack item(String key) {
        Integer cmd = key == null ? null : blocks.get(key);
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd == null ? BossBodies.NOTHING : cmd);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /**
     * Spawns what used to be a block display of {@code block}: the modelled piece if there is one (an item display
     * that takes the same transformations), else the block itself.
     */
    public static Display spawn(World world, Location at, String set, String piece, BlockData block, Consumer<Display> setup) {
        Material material = block == null ? null : block.getMaterial();
        String key = resolve(set, piece, material);
        if (key != null) {
            return named(model(world, at, key, setup), piece);
        }
        missed(set, piece, material);
        BlockData data = block == null ? Material.BLACK_CONCRETE.createBlockData() : block;
        return world.spawn(at, BlockDisplay.class, d -> {
            d.setBlock(data);
            if (setup != null) {
                setup.accept(d);
            }
        });
    }

    /** The same by material: the block data is only made when nothing is modelled (a rig is built without a server). */
    public static Display spawn(World world, Location at, String set, String piece, Material material, Consumer<Display> setup) {
        String key = resolve(set, piece, material);
        if (key != null) {
            return named(model(world, at, key, setup), piece);
        }
        return spawn(world, at, set, piece,
                (material != null && material.isBlock() ? material : Material.BLACK_CONCRETE).createBlockData(), setup);
    }

    public static Display spawn(World world, Location at, String set, BlockData block, Consumer<Display> setup) {
        return spawn(world, at, set, null, block, setup);
    }

    /** A display keeps the name of its piece: a later change of look stays that piece (its look for the new block). */
    private static Display named(Display display, String piece) {
        if (piece != null) {
            PIECE.put(display, piece);
        }
        return display;
    }

    private static Display model(World world, Location at, String key, Consumer<Display> setup) {
        ItemStack stack = item(key);
        Display made = world.spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(stack);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            if (setup != null) {
                setup.accept(d);
            }
        });
        SHOWN.put(made, key);
        return made;
    }

    /** What a boss showed as a plain block because nothing is modelled for it: said once each, so it can be made. */
    private static void missed(String set, String piece, Material material) {
        if (set == null || blocks.isEmpty()) {
            return;
        }
        if (piece == null && material != null
                && ground.getOrDefault(set, Set.of()).contains(material.name().toLowerCase(Locale.ROOT))) {
            return;     // the ground of its island: it is meant to be the block
        }
        String what = set + (piece == null ? "" : "/" + piece) + (material == null ? "" : " as " + material.name().toLowerCase(Locale.ROOT));
        if (MISSED.add(what) && logger != null) {
            logger.info("Boss matter: nothing modelled for " + what + ", shown as the block.");
        }
    }

    public static Set<String> missed() {
        return new TreeSet<>(MISSED);
    }

    /** Changes what a display from {@link #spawn} shows; a display of the other kind keeps what it has. */
    public static void show(Display display, String set, String piece, Material block) {
        if (display == null || !display.isValid()) {
            return;
        }
        if (piece == null) {
            piece = PIECE.get(display);
        }
        if (display instanceof ItemDisplay item) {
            String key = resolve(set, piece, block);
            if (key != null) {
                if (!key.equals(SHOWN.put(display, key))) {
                    item.setItemStack(item(key));
                }
            } else {
                missed(set, piece, block);
            }
        } else if (display instanceof BlockDisplay shown && block != null && block.isBlock()
                && shown.getBlock().getMaterial() != block) {
            shown.setBlock(block.createBlockData());
        }
    }

    public static void show(Display display, String set, Material block) {
        show(display, set, null, block);
    }

    /** The material a display from {@link #spawn} was last given, for code that asks what a piece is made of. */
    public static boolean modelled(Display display) {
        return display instanceof ItemDisplay;
    }
}
