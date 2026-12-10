package de.aetherion.items.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.Spoken;
import de.aetherion.core.api.Stash;
import de.aetherion.core.api.Vfx;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.world.AreaService;
import de.aetherion.items.world.BorderlandsGround;
import de.aetherion.items.world.ExileRifts;
import de.aetherion.items.world.MobZoneService;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.data.type.Light;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * What the Exile and the Borderlands tell without anyone saying it (2026-12-10; Robb: the Exile at the level of
 * the Mining Isle, the tutorial isle and the hub, and environmental storytelling in the Borderlands and the Exile).
 * Everything here comes from the survey of the two worlds ({@code story-sites.json}, written by
 * {@code tools/storyforge}) and is shown in sculpted props ({@link StoryProps}):
 *
 * <ul>
 * <li><b>The Exile's lamps.</b> Every vanilla lantern of the island is one of the court's own aether lamps now
 * (the block becomes an invisible light of the same strength, the lamp is a prop), and the island's invisible
 * lights that sit on a wall or under a ceiling get a lamp of the same make, so light there has a source.</li>
 * <li><b>The Faded</b> (die Verblassten). The court's people stand where the island's own signs and books say they
 * were when they faded: the lamplighter at his lamp, the laundress at her line, the families waiting for a ferry
 * with one trunk each. A right click remembers one: its line on the caption plate, a count top right, and
 * resonance toward the Exile's vials ({@link ExileRifts#remember}); all of them fill one vial of each boss.</li>
 * <li><b>The island's books.</b> A lectern is read on the caption plate, a page a click, in the reader's language
 * (the map's books are English; their German is here), instead of the vanilla book screen.</li>
 * <li><b>The island's names.</b> The place plate names the lanes, shops and squares as the island's signs do.</li>
 * <li><b>The King's Road</b> through the Borderlands: eight remains of the road the Pathwarden closed (a
 * milestone with the name chiselled out, a fallen aether lamp, a link of anchor chain), found like the wrecks of
 * the patrol.</li>
 * </ul>
 *
 * <p>A site exists only while its chunk is loaded, on the server that has its world; nothing is saved but the
 * lamps' light blocks and what a player has found. Nothing is chat, nothing a vanilla particle or title.
 */
public final class StorySites implements Listener {

    public static final String EXILE_WORLD = "aetherion_exile";
    private static final String TAG = "ae_story_site";
    private static final double HINT_RANGE = 3.6;
    private static final double GLINT_RANGE = 22.0;

    /** One of the two story layers. */
    private enum Set {
        FADED("faded", 0xDCE1F0, BarChrome.Icon.EYE, "The Faded", "Die Verblassten",
                "§fThe Faded §8· §7right click: remember", "§fDie Verblassten §8· §7Rechtsklick: erinnern",
                "§7Remembered: §f", "§7Erinnert: §f"),
        ROAD("road", 0x8FB9A8, BarChrome.Icon.COMPASS, "The King's Road", "Die Königsstraße",
                "§3The King's Road §8· §7right click: look closer", "§3Die Königsstraße §8· §7Rechtsklick: ansehen",
                "§7Found: §f", "§7Gefunden: §f");

        final String id;
        final int rgb;
        final BarChrome.Icon icon;
        final String titleEn;
        final String titleDe;
        final String hintEn;
        final String hintDe;
        final String countEn;
        final String countDe;

        Set(String id, int rgb, BarChrome.Icon icon, String titleEn, String titleDe, String hintEn, String hintDe,
            String countEn, String countDe) {
            this.id = id;
            this.rgb = rgb;
            this.icon = icon;
            this.titleEn = titleEn;
            this.titleDe = titleDe;
            this.hintEn = hintEn;
            this.hintDe = hintDe;
            this.countEn = countEn;
            this.countDe = countDe;
        }
    }

    private record Piece(String key, double x, double y, double z, float yaw, float size) {
    }

    private record Lamp(int x, int y, int z, String key, boolean soul, boolean hanging) {
    }

    private record Memory(Set set, String id, int bit, double x, double y, double z, float yaw, String main,
                          float size, String en, String de) {
    }

    /** A named spot: round a sign ({@code line} false) or along a lane between its two signs. */
    private record Place(String name, double ax, double ay, double az, double bx, double by, double bz, boolean line,
                         double r) {
    }

    private record Book(String titleEn, String byEn, List<String> pagesEn, String titleDe, String byDe,
                        List<String> pagesDe) {
    }

    private static final class Layer {
        final Set set;
        final Map<Long, List<Piece>> pieces = new HashMap<>();
        final Map<Long, List<Lamp>> lamps = new HashMap<>();
        final Map<Long, List<Memory>> memoriesAt = new HashMap<>();
        final List<Memory> memories = new ArrayList<>();
        final Map<Long, List<Entity>> shown = new HashMap<>();
        World world;
        int lampCount;
        int fixtureCount;

        Layer(Set set) {
            this.set = set;
        }
    }

    private final AetherionItems plugin;
    private final MobZoneService mobZones;
    private final NamespacedKey memoryKey;
    private final Layer exile = new Layer(Set.FADED);
    private final Layer border = new Layer(Set.ROAD);
    private final List<Place> places = new ArrayList<>();
    private final Map<Long, Book> books = new HashMap<>();
    /** player -> {lectern, page} of the book they are reading */
    private final Map<UUID, long[]> reading = new HashMap<>();
    private int swapped;
    private int beat;

    public StorySites(AetherionItems plugin, MobZoneService mobZones) {
        this.plugin = plugin;
        this.mobZones = mobZones;
        this.memoryKey = new NamespacedKey(plugin, "story_memory");
        load();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 60L, 40L);
        plugin.getServer().getScheduler().runTaskLater(plugin, this::proof, 100L);
        AreaService.placeNamer("exile", this::placeName);
    }

    /** Plugin stop: nothing here is saved, but a reload must not leave a second set. */
    public void shutdown() {
        AreaService.placeNamer("exile", null);
        for (Layer layer : List.of(exile, border)) {
            for (List<Entity> list : layer.shown.values()) {
                list.forEach(Entity::remove);
            }
            layer.shown.clear();
            layer.world = null;
        }
    }

    private boolean lanternsBack() {
        return plugin.getConfig().getBoolean("story.lanterns-back", false);
    }

    private void proof() {
        plugin.getLogger().info("[Proof] Story sites: Exile " + exile.lampCount + " lamps in place of lanterns, "
                + exile.fixtureCount + " wall and hanging lamps at its lights, " + exile.memories.size()
                + " Faded, " + books.size() + " books, " + places.size() + " named places; King's Road "
                + border.memories.size() + " sites. Here: Exile " + (exile.world != null ? "yes" : "no")
                + ", Borderlands " + (border.world != null ? "yes" : "no") + ".");
    }

    // ------------------------------------------------------------------ the catalog

    private void load() {
        try (InputStream in = plugin.getResource("story-sites.json")) {
            if (in == null) {
                plugin.getLogger().warning("Story sites: story-sites.json is missing from the jar, nothing is placed.");
                return;
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject ex = root.getAsJsonObject("exile");
                for (JsonElement el : ex.getAsJsonArray("lamps")) {
                    JsonArray a = el.getAsJsonArray();
                    Lamp lamp = new Lamp(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(),
                            a.get(3).getAsString(), a.get(5).getAsInt() == 1, a.get(6).getAsInt() == 1);
                    exile.lamps.computeIfAbsent(Chunk.getChunkKey(lamp.x >> 4, lamp.z >> 4), k -> new ArrayList<>())
                            .add(lamp);
                    exile.lampCount++;
                }
                for (JsonElement el : ex.getAsJsonArray("fixtures")) {
                    JsonArray a = el.getAsJsonArray();
                    add(exile, new Piece(a.get(3).getAsString(), a.get(0).getAsDouble(), a.get(1).getAsDouble(),
                            a.get(2).getAsDouble(), a.get(4).getAsFloat(), a.size() > 5 ? a.get(5).getAsFloat() : 1f));
                    exile.fixtureCount++;
                }
                memories(exile, ex.getAsJsonArray("memories"));
                for (JsonElement el : ex.getAsJsonArray("places")) {
                    JsonObject o = el.getAsJsonObject();
                    JsonArray a = o.getAsJsonArray("a");
                    JsonArray b = o.has("b") ? o.getAsJsonArray("b") : a;
                    places.add(new Place(o.get("name").getAsString(), a.get(0).getAsDouble(), a.get(1).getAsDouble(),
                            a.get(2).getAsDouble(), b.get(0).getAsDouble(), b.get(1).getAsDouble(),
                            b.get(2).getAsDouble(), o.has("b"), o.get("r").getAsDouble()));
                }
                for (Map.Entry<String, JsonElement> e : ex.getAsJsonObject("books").entrySet()) {
                    String[] at = e.getKey().split(",");
                    JsonObject en = e.getValue().getAsJsonObject().getAsJsonObject("en");
                    JsonObject de = e.getValue().getAsJsonObject().getAsJsonObject("de");
                    books.put(spot(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2])),
                            new Book(en.get("title").getAsString(), en.get("by").getAsString(), pages(en),
                                    de.get("title").getAsString(), de.get("by").getAsString(), pages(de)));
                }
                memories(border, root.getAsJsonObject("border").getAsJsonArray("memories"));
            }
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Story sites: story-sites.json could not be read", ex);
        }
    }

    private static List<String> pages(JsonObject book) {
        List<String> out = new ArrayList<>();
        for (JsonElement page : book.getAsJsonArray("pages")) {
            out.add(page.getAsString());
        }
        return out;
    }

    private static void memories(Layer layer, JsonArray list) {
        for (JsonElement el : list) {
            JsonObject o = el.getAsJsonObject();
            Memory memory = new Memory(layer.set, o.get("id").getAsString(), o.get("bit").getAsInt(),
                    o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble(),
                    o.get("yaw").getAsFloat(), o.get("main").getAsString(),
                    o.has("size") ? o.get("size").getAsFloat() : 1f, o.get("en").getAsString(),
                    o.get("de").getAsString());
            layer.memories.add(memory);
            layer.memoriesAt.computeIfAbsent(chunkOf(memory.x, memory.z), k -> new ArrayList<>()).add(memory);
            for (JsonElement p : o.getAsJsonArray("props")) {
                JsonArray a = p.getAsJsonArray();
                add(layer, new Piece(a.get(0).getAsString(), a.get(1).getAsDouble(), a.get(2).getAsDouble(),
                        a.get(3).getAsDouble(), a.get(4).getAsFloat(), a.get(5).getAsFloat()));
            }
        }
    }

    private static void add(Layer layer, Piece piece) {
        layer.pieces.computeIfAbsent(chunkOf(piece.x, piece.z), k -> new ArrayList<>()).add(piece);
    }

    private static long chunkOf(double x, double z) {
        return Chunk.getChunkKey((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
    }

    private static long spot(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    // ------------------------------------------------------------------ showing a chunk

    private Layer layerOf(World world) {
        if (world == null) {
            return null;
        }
        if (world == exile.world) {
            return exile;
        }
        return world == border.world ? border : null;
    }

    /** Finds the layers' worlds on this server (the Borderlands' zone is known only some ticks after the start). */
    private void attach() {
        if (exile.world == null) {
            World world = Bukkit.getWorld(EXILE_WORLD);
            if (world != null) {
                open(exile, world);
            }
        }
        if (border.world == null && BorderlandsGround.landHere(mobZones)) {
            for (World world : Bukkit.getWorlds()) {
                if (BorderlandsGround.active(world)) {
                    open(border, world);
                    break;
                }
            }
        }
    }

    private void open(Layer layer, World world) {
        layer.world = world;
        for (Entity e : world.getEntities()) {
            if (e.getScoreboardTags().contains(TAG) || e.getScoreboardTags().contains(StoryProps.TAG)) {
                e.remove();
            }
        }
        for (Chunk chunk : world.getLoadedChunks()) {
            show(layer, chunk.getChunkKey());
        }
    }

    private static int light(String key) {
        if (key.startsWith("lamps/") && !key.endsWith("_dark")) {
            return 15;
        }
        if (key.startsWith("faded/")) {
            return 12;
        }
        return key.equals("keepsakes/night_light") ? 15 : -1;
    }

    /**
     * How far a fixture is drawn. The small lamps of the houses fade out early; a street lamp stands where a post
     * of blocks stood, so it must be there from as far as the street is.
     */
    private static float range(String key) {
        if (key.equals("lamps/post")) {
            return 2.0f;
        }
        return key.startsWith("lamps/") ? 0.8f : 1.0f;
    }

    private void show(Layer layer, long key) {
        World world = layer.world;
        if (world == null) {
            return;
        }
        hide(layer, key);
        List<Entity> out = new ArrayList<>();
        List<Piece> pieces = layer.pieces.get(key);
        if (pieces != null) {
            for (Piece piece : pieces) {
                Location at = new Location(world, piece.x, layer == border ? floor(world, piece) : piece.y, piece.z);
                keep(out, StoryProps.stand(at, piece.key, piece.yaw, piece.size, light(piece.key), range(piece.key)));
            }
        }
        List<Lamp> lamps = layer.lamps.get(key);
        if (lamps != null) {
            boolean back = lanternsBack();
            for (Lamp lamp : lamps) {
                Block block = world.getBlockAt(lamp.x, lamp.y, lamp.z);
                Material type = block.getType();
                if (back) {
                    if (type == Material.LIGHT) {
                        Lantern lantern = (Lantern) (lamp.soul ? Material.SOUL_LANTERN : Material.LANTERN).createBlockData();
                        lantern.setHanging(lamp.hanging);
                        block.setBlockData(lantern, false);
                    }
                    continue;
                }
                if (type == Material.LANTERN || type == Material.SOUL_LANTERN) {
                    Light glow = (Light) Material.LIGHT.createBlockData();
                    glow.setLevel(lamp.soul ? 10 : 15);
                    block.setBlockData(glow, false);
                    type = Material.LIGHT;
                    swapped++;
                }
                if (type != Material.LIGHT) {
                    continue;       // the map changed here: no lamp where there is no light
                }
                Location at = new Location(world, lamp.x + 0.5, lamp.hanging ? lamp.y + 1.0 : lamp.y, lamp.z + 0.5);
                keep(out, StoryProps.stand(at, lamp.key, 0f, 1f, 15, 0.8f));
            }
        }
        List<Memory> memories = layer.memoriesAt.get(key);
        if (memories != null) {
            for (Memory memory : memories) {
                Location at = at(layer, memory);
                keep(out, StoryProps.stand(at, memory.main, memory.yaw, memory.size, light(memory.main), 1.0f));
                StoryProps.Spec spec = StoryProps.spec(memory.main);
                float wide = spec == null ? 1.2f
                        : Math.max(0.9f, 2f * memory.size * Math.max(Math.max(-spec.lo().x, spec.hi().x),
                        Math.max(-spec.lo().z, spec.hi().z)));
                float high = spec == null ? 1.8f : Math.max(0.8f, memory.size * spec.hi().y);
                out.add(world.spawn(at, Interaction.class, i -> {
                    i.setPersistent(false);
                    i.addScoreboardTag(TAG);
                    i.setInteractionWidth(Math.min(3.2f, wide));
                    i.setInteractionHeight(Math.min(3.0f, high));
                    i.setResponsive(true);
                    i.getPersistentDataContainer().set(memoryKey, PersistentDataType.STRING,
                            memory.set.id + ":" + memory.bit);
                }));
            }
        }
        if (!out.isEmpty()) {
            layer.shown.put(key, out);
        }
    }

    private static void keep(List<Entity> out, ItemDisplay display) {
        if (display != null) {
            out.add(display);
        }
    }

    private Location at(Layer layer, Memory memory) {
        double y = layer == border
                ? floor(layer.world, new Piece(memory.main, memory.x, memory.y, memory.z, memory.yaw, memory.size))
                : memory.y;
        return new Location(layer.world, memory.x, y, memory.z);
    }

    /** The Borderlands' ground as it is now, when it is close to what the survey saw (so nothing floats). */
    private static double floor(World world, Piece piece) {
        int top = world.getHighestBlockYAt((int) Math.floor(piece.x), (int) Math.floor(piece.z),
                HeightMap.MOTION_BLOCKING_NO_LEAVES);
        return Math.abs(top + 1 - piece.y) <= 3 ? top + 1.0 : piece.y;
    }

    private static void hide(Layer layer, long key) {
        List<Entity> list = layer.shown.remove(key);
        if (list != null) {
            list.forEach(Entity::remove);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        Layer layer = layerOf(event.getWorld());
        if (layer == null) {
            return;
        }
        long key = event.getChunk().getChunkKey();
        if (!layer.pieces.containsKey(key) && !layer.lamps.containsKey(key) && !layer.memoriesAt.containsKey(key)) {
            return;
        }
        World world = event.getWorld();
        // one tick later: nothing spawns and no block changes inside the load itself
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (layer.world == world && world.isChunkLoaded((int) key, (int) (key >> 32))) {
                show(layer, key);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        Layer layer = layerOf(event.getWorld());
        if (layer != null) {
            hide(layer, event.getChunk().getChunkKey());
        }
    }

    @EventHandler
    public void onWorldUnload(WorldUnloadEvent event) {
        Layer layer = layerOf(event.getWorld());
        if (layer != null) {
            layer.shown.values().forEach(list -> list.forEach(Entity::remove));
            layer.shown.clear();
            layer.world = null;
        }
    }

    // ------------------------------------------------------------------ the beat: hints for what is not found yet

    private void tick() {
        beat++;
        attach();
        for (Layer layer : List.of(exile, border)) {
            World world = layer.world;
            if (world == null) {
                continue;
            }
            List<Player> players = world.getPlayers();
            if (players.isEmpty()) {
                continue;
            }
            Color color = Color.fromRGB(layer.set.rgb);
            for (Memory memory : layer.memories) {
                for (Player player : players) {
                    Location here = player.getLocation();
                    double dx = here.getX() - memory.x;
                    double dz = here.getZ() - memory.z;
                    double flat = dx * dx + dz * dz;
                    if (flat > GLINT_RANGE * GLINT_RANGE || Math.abs(here.getY() - memory.y) > 9 || found(player, memory)) {
                        continue;
                    }
                    if (flat <= HINT_RANGE * HINT_RANGE && Math.abs(here.getY() - memory.y) <= 3) {
                        ActionBarLane.show(player, Component.text(AetherServices.german(player)
                                ? layer.set.hintDe : layer.set.hintEn));
                    } else if (beat % 2 == 0) {
                        // a few motes rising from what has not been remembered yet, for the one who has not
                        Location over = at(layer, memory).add(0, 1.0, 0);
                        Vfx.only(player, () -> Vfx.motes(over, color, 3, 0.35, new Vector(0, 0.02, 0), 36));
                    }
                }
            }
        }
    }

    private NamespacedKey foundKey(Set set) {
        return new NamespacedKey(plugin, "story_found_" + set.id);
    }

    private boolean found(Player player, Memory memory) {
        int mask = player.getPersistentDataContainer().getOrDefault(foundKey(memory.set), PersistentDataType.INTEGER, 0);
        return (mask & (1 << memory.bit)) != 0;
    }

    // ------------------------------------------------------------------ remembering one

    @EventHandler(priority = EventPriority.HIGH)
    public void onRemember(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !(event.getRightClicked() instanceof Interaction box)) {
            return;
        }
        String id = box.getPersistentDataContainer().get(memoryKey, PersistentDataType.STRING);
        if (id == null) {
            return;
        }
        event.setCancelled(true);
        int cut = id.indexOf(':');
        Layer layer = id.startsWith(Set.FADED.id + ":") ? exile : border;
        int bit;
        try {
            bit = Integer.parseInt(id.substring(cut + 1));
        } catch (NumberFormatException ex) {
            return;
        }
        Memory memory = null;
        for (Memory m : layer.memories) {
            if (m.bit == bit) {
                memory = m;
                break;
            }
        }
        if (memory == null) {
            return;
        }
        Player player = event.getPlayer();
        boolean german = AetherServices.german(player);
        Set set = layer.set;
        Location at = box.getLocation().add(0, 0.9, 0);
        Spoken.line(player, null, german ? memory.de : memory.en);
        int mask = player.getPersistentDataContainer().getOrDefault(foundKey(set), PersistentDataType.INTEGER, 0);
        boolean first = (mask & (1 << bit)) == 0;
        if (!first) {
            player.playSound(at, set == Set.FADED ? Sound.BLOCK_AMETHYST_BLOCK_HIT : Sound.BLOCK_STONE_HIT,
                    SoundCategory.PLAYERS, 0.5f, 0.8f);
            return;
        }
        mask |= 1 << bit;
        player.getPersistentDataContainer().set(foundKey(set), PersistentDataType.INTEGER, mask);
        int count = Integer.bitCount(mask);
        int of = layer.memories.size();
        boolean last = count >= of;
        TextColor accent = TextColor.color(set.rgb);
        List<Component> rows = new ArrayList<>();
        rows.add(Component.text((german ? set.countDe : set.countEn) + count + "§8/§f" + of));
        Color color = Color.fromRGB(set.rgb);
        Vfx.only(player, () -> Vfx.motes(at, color, 10, 0.5, new Vector(0, 0.03, 0), 50));
        if (set == Set.FADED) {
            player.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.9f, 0.7f);
            player.playSound(at, Sound.BLOCK_BELL_RESONATE, SoundCategory.PLAYERS, 0.35f, 1.4f);
            // remembering is what the island's vials are made of: each memory pays one boss in turn, the last all four
            ExileRifts.remember(player, bit, 4);
            if (last) {
                for (int slot = 0; slot < 4; slot++) {
                    ExileRifts.remember(player, slot, 4);
                }
                rows.add(Component.text(german ? "§7Jeder von ihnen hatte einen Namen." : "§7Every one of them had a name."));
            }
        } else {
            player.playSound(at, Sound.BLOCK_STONE_HIT, SoundCategory.PLAYERS, 0.8f, 0.7f);
            player.playSound(at, Sound.ITEM_ARMOR_EQUIP_CHAIN, SoundCategory.PLAYERS, 0.6f, 0.7f);
            int iron = 5 + ThreadLocalRandom.current().nextInt(4) + (last ? 16 : 0);
            Stash.give(player, new ItemStack(Material.IRON_INGOT, iron));
            String got = "§a+" + iron + (german ? " §7Altes Eisen" : " §7Old Iron");
            if (last) {
                Stash.give(player, new ItemStack(Material.EMERALD, 3));
                got += " §8· §a+3 " + (german ? "§aSmaragde" : "§aEmeralds");
                rows.add(Component.text(german ? "§7Sie führt zum Schleier." : "§7It leads to the Veil."));
                rows.add(Component.text(german ? "§7Gesperrt wurde sie von hier." : "§7It was closed from this side."));
            }
            ActionBarLane.show(player, Component.text(got));
        }
        HudNotes.tally(player, "story_" + set.id, set.icon, Component.text(german ? set.titleDe : set.titleEn), accent,
                rows, last ? 180 : 100);
    }

    // ------------------------------------------------------------------ the island's books

    @EventHandler(priority = EventPriority.HIGH)
    public void onLectern(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || event.getClickedBlock() == null || event.getClickedBlock().getType() != Material.LECTERN
                || exile.world == null || event.getClickedBlock().getWorld() != exile.world) {
            return;
        }
        Block block = event.getClickedBlock();
        long where = spot(block.getX(), block.getY(), block.getZ());
        Book book = books.get(where);
        if (book == null) {
            return;
        }
        // read on the caption plate, in the reader's language: never the vanilla book screen
        event.setCancelled(true);
        Player player = event.getPlayer();
        boolean german = AetherServices.german(player);
        List<String> pages = german ? book.pagesDe : book.pagesEn;
        if (pages.isEmpty()) {
            return;
        }
        long[] state = reading.get(player.getUniqueId());
        int page = state != null && state[0] == where ? (int) ((state[1] + 1) % pages.size()) : 0;
        reading.put(player.getUniqueId(), new long[] {where, page});
        String title = german ? book.titleDe : book.titleEn;
        String by = german ? book.byDe : book.byEn;
        Spoken.line(player, title, pages.get(page).replace("\n\n", " ").replace('\n', ' ').trim());
        List<Component> rows = new ArrayList<>();
        if (by != null && by.length() > 1) {
            rows.add(Component.text("§7" + by));
        }
        rows.add(Component.text((german ? "§7Seite §f" : "§7Page §f") + (page + 1) + "§8/§f" + pages.size()
                + (pages.size() > 1 ? (german ? " §8· §7Rechtsklick: weiter" : " §8· §7right click: on") : "")));
        HudNotes.tally(player, "story_book", BarChrome.Icon.QUEST, Component.text(title), TextColor.color(0xD9C9A0),
                rows, 140);
        player.playSound(block.getLocation().add(0.5, 1.0, 0.5), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS,
                0.9f, 0.95f);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        reading.remove(event.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ the island's names

    /** The place plate's name on the island: the nearest of its signs' names, else its quarter. */
    private String placeName(Location at) {
        if (at == null || at.getWorld() == null || !EXILE_WORLD.equalsIgnoreCase(at.getWorld().getName())) {
            return null;
        }
        double x = at.getX();
        double y = at.getY();
        double z = at.getZ();
        for (Place place : places) {
            if (place.line) {
                if (y < Math.min(place.ay, place.by) - 6 || y > Math.max(place.ay, place.by) + 6) {
                    continue;
                }
                double lx = place.bx - place.ax;
                double lz = place.bz - place.az;
                double t = ((x - place.ax) * lx + (z - place.az) * lz) / Math.max(1e-6, lx * lx + lz * lz);
                t = Math.max(0, Math.min(1, t));
                double dx = x - (place.ax + lx * t);
                double dz = z - (place.az + lz * t);
                if (dx * dx + dz * dz <= place.r * place.r) {
                    return place.name;
                }
            } else if (Math.abs(y - place.ay) <= 5) {
                double dx = x - place.ax;
                double dz = z - place.az;
                if (dx * dx + dz * dz <= place.r * place.r) {
                    return place.name;
                }
            }
        }
        return quarter(x, y, z);
    }

    /** The island's quarters, as its district titles name them (Core's ExileDoors), and the rest of it. */
    static String quarter(double x, double y, double z) {
        if (round(x, z, 96, -112, 50) && y >= 95 && y <= 132) {
            return "The Knight's Fall";
        }
        if (round(x, z, -114, -166, 24) && y >= 150 && y <= 178) {
            return "The Observatory of the Sun";
        }
        if (x >= -55 && x <= 9 && z >= 43 && z <= 95 && y >= 142 && y <= 188) {
            return "The Little Theatre";
        }
        if (round(x, z, -124, 44, 38) && y >= 128 && y <= 150) {
            return "The Root-Ground";
        }
        if (x >= 13 && x <= 35 && z >= -28 && z <= 28 && y >= 142 && y <= 156) {
            return "The Forecourt";
        }
        if (y < 98 && x > 118) {
            return "The Sixteen Moorings";
        }
        if (x >= 20 && x <= 132 && z >= -62 && z <= 146 && y >= 100 && y <= 136) {
            return "The Court";
        }
        return x < 13 ? "Eldervale Castle" : "The Exile";
    }

    private static boolean round(double x, double z, double cx, double cz, double r) {
        return (x - cx) * (x - cx) + (z - cz) * (z - cz) <= r * r;
    }

    /** For a status command or a test: what is placed. */
    public String status() {
        return String.format(Locale.ROOT, "exile %s: %d chunks shown, %d lanterns turned into lamps since start; "
                        + "borderlands %s: %d chunks shown", exile.world == null ? "absent" : "here", exile.shown.size(),
                swapped, border.world == null ? "absent" : "here", border.shown.size());
    }
}
