package de.aetherion.mining.lullveins;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.core.api.CompassGoal;
import de.aetherion.mining.isle.MineSkills;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The daily hunt and the traces in the Stollen (2026-12-09).
 *
 * <p><b>The hunt</b> (Robb: "sowas wie die Scatha Jagd", the plan: one hidden geode nest a day, hints in pieces, the
 * finders on the board at the lift). Every vein day ({@link LullDaily}) a nest of singing geodes lies somewhere in
 * the mines of one district. Kalle knows the district; a note pinned up in that district's old camp names the level
 * and the side; within two dozen blocks one hears it sing, faster the nearer. The compass comes last (the plan: "der
 * Kompass erst ganz am Ende"): it leads to the note until the note is read, and to the nest only once one stands on
 * the nest's level. Everybody can find it once a day (splinters, coins, Mining XP); the board on the Kernring lists who found it today, the first on top.
 *
 * <p><b>The traces</b> (Robb: "nich überall einfach nur schienen", "environmental storytelling"): in both districts
 * the same few places tell that people worked here: a crib left in a hurry, a tub off the rails with its load
 * spilled, a heading given up with the drill still at the face, timber waiting at a drift's end. Our own props
 * (models of the world pack), shown while somebody is near; now and then the rock groans somewhere close.
 */
final class LullHunt implements Listener {

    /** Where a nest can lie: x, level, z (gallery cells, the same in both districts). */
    static final int[][] SPOTS = {
        {10, 0, -47}, {47, 0, 20}, {-47, 0, -20}, {62, 0, 2}, {-60, 0, 38}, {12, 0, 58},
        {0, 1, 43}, {-27, 1, -30}, {26, 1, 31}, {62, 1, -24},
        {47, 2, 30}, {-20, 2, 39}, {30, 2, -32}, {-12, 2, -38},
    };

    /** A prop of a trace: the model (turtle scute), x, level, z, yaw, lift over the floor of its cell. */
    record Trace(int cmd, double x, int level, double z, float yaw) {
    }

    private static final int TABLE = 8472, CHAIR = 8471, BENCH = 8470, DRILL = 8473, TIMBER = 8474, TIPPED = 8475;
    private static final int BARROW = 8417, SACKS = 8438, LAMP = 8455, RACK = 8415;

    static final Trace[] TRACES = {
        // the crib left in a hurry, in the east field of the upper level (drift x 62, z -10..4)
        new Trace(TABLE, 63.5, 0, -2.5, 0f), new Trace(CHAIR, 63.5, 0, -3.7, 0f), new Trace(CHAIR, 63.4, 0, -1.2, 160f),
        new Trace(SACKS, 63.5, 0, 0.5, 90f),
        // a tub off the rails on the upper loop's north side, its load on the floor
        new Trace(TIPPED, -19.5, 0, -49.5, 20f),
        // the heading given up, hall level: the drill at the face of the drift x 62 (z -30..-10), timber beside it
        new Trace(DRILL, 62.5, 1, -29.5, 180f), new Trace(TIMBER, 63.4, 1, -22.5, 90f), new Trace(RACK, 61.5, 1, -24.5, -90f),
        // timber and a barrow waiting at the Nordort of the deep level (drift z -38, x -20..30)
        new Trace(TIMBER, 8.5, 2, -38.6, 0f), new Trace(BARROW, 4.5, 2, -38.6, 70f), new Trace(BENCH, 14.5, 2, -38.8, 0f),
    };

    private static final double SHOW = 44.0;
    private static final double SING = 24.0;

    private final Lullveins lv;
    private final NamespacedKey propKey;
    private final NamespacedKey foundKey;
    private final NamespacedKey readKey;
    private final Map<String, Entity> live = new HashMap<>();
    /** Who has a goal of the hunt on the compass right now (so that only our own goal is ever taken away). */
    private final java.util.Set<UUID> guided = new java.util.HashSet<>();
    private final Map<UUID, Long> lastSing = new HashMap<>();
    private final List<String> finders = new ArrayList<>();
    private long findersDay = Long.MIN_VALUE;
    private File file;
    private long ticks;
    private int nextGroan = 90;

    LullHunt(Lullveins lv) {
        this.lv = lv;
        this.propKey = new NamespacedKey(lv.plugin(), "lull_hunt");
        this.foundKey = new NamespacedKey(lv.plugin(), "lull_hunt_day");
        this.readKey = new NamespacedKey(lv.plugin(), "lull_hunt_note");
    }

    private boolean on() {
        return lv.cfg().getBoolean("hunt.enabled", true) && lv.daily() != null && lv.daily().enabled();
    }

    private long day() {
        return lv.daily().paintedDay();
    }

    // ------------------------------------------------------------------ where

    static int index(long day) {
        return (int) Math.floorMod(LullShape.Noise.hash(day, 77L, 4127L), (long) SPOTS.length * 2);
    }

    static boolean heaven(long day) {
        return index(day) < SPOTS.length;
    }

    static int[] spotOf(long day) {
        return SPOTS[index(day) % SPOTS.length];
    }

    static double floorY(boolean heaven, int level) {
        return (heaven ? LullShape.HEAVEN_TOP : LullShape.HELL_TOP) + LullMines.FLOOR[level] + 1;
    }

    private Location nest(World world) {
        int[] s = spotOf(day());
        return new Location(world, s[0] + 0.5, floorY(heaven(day()), s[1]), s[2] + 0.5);
    }

    /** The note hangs in the old camp of the day's district (deep level, by the table). */
    private Location notePlace(World world) {
        return new Location(world, -2.5, floorY(heaven(day()), 2) + 1.3, 46.5);
    }

    private Location board(World world) {
        // beside the lift's gate on the Kernring, where Kalle stands
        return new Location(world, lv.cfg().getDouble("hunt.board-x", LullShape.CX + 4.5),
                lv.cfg().getDouble("hunt.board-y", LullShape.RING_Y + 3.2),
                lv.cfg().getDouble("hunt.board-z", LullShape.GATE_Z_RING + 1.5));
    }

    // ------------------------------------------------------------------ state

    private void state(World world) {
        if (file == null) {
            file = new File(world.getWorldFolder(), "lullveins-hunt.yml");
            YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
            findersDay = yml.getLong("day", Long.MIN_VALUE);
            finders.clear();
            finders.addAll(yml.getStringList("finders"));
        }
        if (findersDay != day()) {
            findersDay = day();
            finders.clear();
            save();
            dropBoard();
        }
    }

    private void save() {
        if (file == null) {
            return;
        }
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("day", findersDay);
        yml.set("finders", finders);
        try {
            yml.save(file);
        } catch (IOException e) {
            lv.plugin().getLogger().warning("Lullveins: lullveins-hunt.yml not written: " + e.getMessage());
        }
    }

    /** The refill is done: yesterday's nest is gone, a new one lies somewhere else. */
    void newDay() {
        removeAll();
    }

    boolean found(Player player) {
        Long day = player.getPersistentDataContainer().get(foundKey, PersistentDataType.LONG);
        return day != null && day == day();
    }

    /** The player has read today's note. */
    private boolean read(Player player) {
        Long day = player.getPersistentDataContainer().get(readKey, PersistentDataType.LONG);
        return day != null && day == day();
    }

    /**
     * The hunt's mark on the compass: the note while it is unread, then nothing until the seeker stands on the nest's
     * level (the note named it), then the nest. Nothing for who has today's nest.
     */
    private void compass(Player player, boolean seeks, Location nest, Location note) {
        Location goal = null;
        if (seeks && lv.cfg().getBoolean("hunt.compass", true)) {
            if (!read(player)) {
                goal = note;
            } else if (Math.abs(player.getLocation().getY() - nest.getY()) <= 5.0) {
                goal = nest;
            }
        }
        try {
            if (goal != null) {
                CompassGoal.set(player, goal);
                guided.add(player.getUniqueId());
            } else if (guided.remove(player.getUniqueId())) {
                CompassGoal.clear(player);
            }
        } catch (LinkageError ignored) {
            // an older Core jar: no mark, the chime leads
        }
    }

    /** No goal of the hunt stays on anybody's compass (the hunt is off, the day turns, the plugin stops). */
    private void unguide() {
        try {
            for (UUID id : guided) {
                CompassGoal.forget(id);
            }
        } catch (LinkageError ignored) {
            // an older Core jar
        }
        guided.clear();
    }

    // ------------------------------------------------------------------ tick

    /** Every tick from Lullveins; works twice a second. */
    void tick() {
        ticks++;
        if (ticks % 10 != 0) {
            return;
        }
        World world = lv.world();
        if (world == null) {
            return;
        }
        if (lv.cfg().getBoolean("traces.enabled", true)) {
            traces(world);
            if (ticks % 20 == 0 && --nextGroan <= 0) {
                nextGroan = ThreadLocalRandom.current().nextInt(70, 200);
                groan(world);
            }
        }
        if (!on() || lv.daily().refilling()) {
            if (live.containsKey("nest")) {
                removeAll();
            }
            unguide();
            return;
        }
        state(world);
        Location nest = nest(world);
        boolean near = loadedNear(world, nest, SHOW);
        ensure("nest", near, () -> spawnNest(nest));
        ensure("nest-hit", near, () -> hit(nest, "nest", 1.3f, 1.0f));
        Location note = notePlace(world);
        boolean noteNear = loadedNear(world, note, SHOW);
        ensure("note", noteNear, () -> spawnNote(note));
        ensure("note-hit", noteNear, () -> hit(note.clone().add(0, -0.4, 0), "note", 0.8f, 0.9f));
        board(world, false);
        board(world, true);
        for (Player player : world.getPlayers()) {
            boolean seeks = !found(player);
            compass(player, seeks, nest, note);
            for (String key : new String[] {"nest", "nest-hit"}) {
                Entity e = live.get(key);
                if (e != null) {
                    if (seeks) {
                        player.showEntity(lv.plugin(), e);
                    } else {
                        player.hideEntity(lv.plugin(), e);
                    }
                }
            }
            for (String key : new String[] {"note", "note-hit"}) {
                Entity e = live.get(key);
                if (e != null) {
                    player.showEntity(lv.plugin(), e);
                }
            }
            if (seeks && near) {
                double d = player.getLocation().distance(nest);
                if (d < SING) {
                    long gap = d < 6 ? 10 : d < 12 ? 20 : 40;
                    Long last = lastSing.get(player.getUniqueId());
                    if (last == null || ticks - last >= gap) {
                        lastSing.put(player.getUniqueId(), ticks);
                        player.playSound(nest, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.AMBIENT,
                                (float) (0.25 + 0.6 * (1.0 - d / SING)), (float) (0.8 + 0.9 * (1.0 - d / SING)));
                    }
                }
            }
        }
    }

    private static boolean loadedNear(World world, Location at, double range) {
        if (!world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return false;
        }
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(at) < range * range) {
                return true;
            }
        }
        return false;
    }

    private void ensure(String key, boolean want, java.util.function.Supplier<Entity> make) {
        Entity e = live.get(key);
        if (!want) {
            if (e != null) {
                e.remove();
                live.remove(key);
            }
            return;
        }
        if (e == null || !e.isValid()) {
            live.put(key, make.get());
        }
    }

    private void mark(Entity e, String id) {
        e.setPersistent(false);
        e.addScoreboardTag(Lullveins.PROP_TAG);
        e.getPersistentDataContainer().set(propKey, PersistentDataType.STRING, id);
    }

    private Entity spawnNest(Location at) {
        return at.getWorld().spawn(at.clone().add(-0.5, 0.0, -0.5), BlockDisplay.class, d -> {
            mark(d, "nest");
            d.setVisibleByDefault(false);
            d.setBlock(Material.AMETHYST_CLUSTER.createBlockData());
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(0.5f);
            d.setTransformation(new Transformation(new Vector3f(-0.15f, 0f, -0.15f), new Quaternionf(),
                    new Vector3f(1.3f, 1.3f, 1.3f), new Quaternionf()));
        });
    }

    private Entity spawnNote(Location at) {
        return at.getWorld().spawn(at, ItemDisplay.class, d -> {
            mark(d, "note");
            d.setVisibleByDefault(false);
            d.setItemStack(new ItemStack(Material.PAPER));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBrightness(new Display.Brightness(13, 13));
            d.setViewRange(0.4f);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.7f, 0.7f, 0.7f), new Quaternionf()));
        });
    }

    private Entity hit(Location at, String id, float width, float height) {
        return at.getWorld().spawn(at, Interaction.class, h -> {
            mark(h, "hit:" + id);
            h.setVisibleByDefault(false);
            h.setInteractionWidth(width);
            h.setInteractionHeight(height);
            h.setResponsive(true);
        });
    }

    // ------------------------------------------------------------------ the board

    private void board(World world, boolean german) {
        Location at = board(world);
        String key = german ? "board#de" : "board";
        boolean near = loadedNear(world, at, 40.0);
        Entity e = live.get(key);
        if (!near) {
            if (e != null) {
                e.remove();
                live.remove(key);
            }
            return;
        }
        if (e != null && e.isValid()) {
            return;
        }
        StringBuilder text = new StringBuilder(german ? "§d§lTagesjagd\n" : "§d§lDaily Hunt\n");
        if (finders.isEmpty()) {
            text.append(german ? "§7Heute hat das Nest\n§7noch niemand gefunden." : "§7Nobody has found\n§7today's nest yet.");
        } else {
            text.append(german ? "§7Heute gefunden:" : "§7Found today:");
            for (int i = 0; i < Math.min(5, finders.size()); i++) {
                text.append("\n").append(i == 0 ? "§e★ §f" : "§f").append(finders.get(i));
            }
            if (finders.size() > 5) {
                text.append("\n§8+").append(finders.size() - 5);
            }
        }
        TextDisplay label = world.spawn(at, TextDisplay.class, t -> {
            mark(t, "board");
            t.setVisibleByDefault(false);
            t.text(LullText.c(text.toString()));
            t.setBillboard(Display.Billboard.VERTICAL);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setBackgroundColor(Color.fromARGB(150, 20, 14, 30));
            t.setShadowed(false);
            t.setSeeThrough(false);
            t.setViewRange(0.35f);
        });
        LullLabels.add(lv.plugin(), label, german);
        live.put(key, label);
    }

    private void dropBoard() {
        for (String key : new String[] {"board", "board#de"}) {
            Entity e = live.remove(key);
            if (e != null) {
                e.remove();
            }
        }
    }

    // ------------------------------------------------------------------ clicks

    @EventHandler(ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !(event.getRightClicked() instanceof Interaction hit)) {
            return;
        }
        String id = hit.getPersistentDataContainer().get(propKey, PersistentDataType.STRING);
        if (id == null || !id.startsWith("hit:")) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (id.equals("hit:note")) {
            readNote(player);
        } else if (id.equals("hit:nest") && !found(player) && on()) {
            find(player);
        }
    }

    private void readNote(Player player) {
        boolean german = LullText.de(player);
        int[] s = spotOf(day());
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.8f, 0.9f);
        if (found(player)) {
            LullDaily.note(player, german ? "§dEin Zettel" : "§dA note",
                    german ? "§7\"Es hat gesungen. Morgen singt es woanders.\"" : "§7\"It sang. Tomorrow it sings elsewhere.\"", 160);
            return;
        }
        player.getPersistentDataContainer().set(readKey, PersistentDataType.LONG, day());
        String level = switch (s[1]) {
            case 0 -> german ? "Obere Sohle" : "Upper Level";
            case 1 -> german ? "Hallensohle" : "Hall Level";
            default -> german ? "Tiefe Sohle" : "Deep Level";
        };
        LullDaily.note(player, german ? "§dEin Zettel" : "§dA note",
                (german ? "§7\"Heute singt es auf der §f" + level + "§7, " + side(s[0], s[2], true) + ". Lausch.\""
                        : "§7\"Today it sings on the §f" + level + "§7, " + side(s[0], s[2], false) + ". Listen.\""), 220);
    }

    private static String side(int x, int z, boolean german) {
        double deg = Math.toDegrees(Math.atan2(x + 0.5 - LullShape.CX, -(z + 0.5 - LullShape.CZ)));
        int index = Math.floorMod((int) Math.round(deg / 45.0), 8);
        String[] en = {"to the north", "to the north-east", "to the east", "to the south-east",
                "to the south", "to the south-west", "to the west", "to the north-west"};
        String[] de = {"im Norden", "im Nordosten", "im Osten", "im Südosten", "im Süden", "im Südwesten", "im Westen", "im Nordwesten"};
        return (german ? de : en)[index];
    }

    private void find(Player player) {
        player.getPersistentDataContainer().set(foundKey, PersistentDataType.LONG, day());
        for (String key : new String[] {"nest", "nest-hit"}) {
            Entity e = live.get(key);
            if (e != null) {
                player.hideEntity(lv.plugin(), e);
            }
        }
        boolean first = finders.isEmpty();
        if (!finders.contains(player.getName())) {
            finders.add(player.getName());
            save();
            dropBoard();
        }
        boolean german = LullText.de(player);
        int splinters = Math.max(0, lv.cfg().getInt("hunt.splinters", 8)) + (first ? Math.max(0, lv.cfg().getInt("hunt.first-bonus", 4)) : 0);
        if (splinters > 0) {
            ItemStack item = lv.items().splinters(splinters, german);
            de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(item).values());
        }
        long coins = Math.max(0, lv.cfg().getLong("hunt.coins", 400));
        if (coins > 0) {
            try {
                CoinAccess access = AetherServices.coins();
                if (access != null) {
                    access.add(player, coins);
                } else {
                    coins = 0;
                }
            } catch (RuntimeException | LinkageError ignored) {
                coins = 0;
            }
        }
        int xp = Math.max(0, lv.cfg().getInt("hunt.xp", 300));
        MineSkills.bonus(player, xp);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 1.0f, 0.8f);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.6f, 1.3f);
        String row = "§d+" + splinters + (german ? " Lullsplitter" : " Lull Splinters")
                + (coins > 0 ? " §8· §6+" + coins + (german ? " Münzen" : " coins") : "")
                + (first ? (german ? " §8· §eals Erster heute" : " §8· §efirst today") : "");
        LullDaily.note(player, german ? "§dGeoden-Nest gefunden" : "§dGeode nest found", row, 220);
    }

    /** What Kalle says about today's hunt (a line for his talk). */
    String kalle(Player player) {
        if (!on()) {
            return null;
        }
        boolean german = LullText.de(player);
        if (found(player)) {
            return german ? "Das Nest hast du heute schon. Morgen früh um sechs wächst alles neu, dann singt es woanders."
                    : "You have today's nest already. At six in the morning everything grows anew, and it sings somewhere else.";
        }
        boolean up = heaven(day());
        return german
                ? "Heute singt ein Geoden-Nest, irgendwo in den Stollen " + (up ? "im Himmel" : "in der Hölle")
                        + ". Im alten Lager dort, auf der Tiefen Sohle, hängt ein Zettel. Wer es findet, steht auf der Tafel."
                : "A geode nest sings today, somewhere in the mines of " + (up ? "Heaven" : "Hell")
                        + ". In the old camp there, on the Deep Level, a note is pinned up. Whoever finds it goes on the board.";
    }

    // ------------------------------------------------------------------ the traces

    private void traces(World world) {
        for (int district = 0; district < 2; district++) {
            boolean heaven = district == 0;
            for (int i = 0; i < TRACES.length; i++) {
                Trace t = TRACES[i];
                Location at = new Location(world, t.x(), floorY(heaven, t.level()), t.z());
                String key = "trace" + district + ":" + i;
                boolean near = loadedNear(world, at, SHOW);
                ensure(key, near, () -> world.spawn(at.clone().add(0, 0.5, 0), ItemDisplay.class, d -> {
                    mark(d, "trace");
                    ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
                    item.editMeta(meta -> meta.setCustomModelData(t.cmd()));
                    d.setItemStack(item);
                    d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY((float) Math.toRadians(-t.yaw())),
                            new Vector3f(1f, 1f, 1f), new Quaternionf()));
                    d.setViewRange(0.6f);
                    d.setBrightness(new Display.Brightness(9, 9));
                }));
            }
        }
    }

    /** The rock groans near somebody who is down in the mines: a sound, nothing falls. */
    private void groan(World world) {
        for (Player player : world.getPlayers()) {
            double y = player.getLocation().getY();
            boolean inHeaven = y >= LullShape.CY;
            double top = inHeaven ? LullShape.HEAVEN_TOP : LullShape.HELL_TOP;
            if (y > top - 6 || y < top - LullShape.SLAB || ThreadLocalRandom.current().nextInt(3) != 0) {
                continue;
            }
            ThreadLocalRandom r = ThreadLocalRandom.current();
            Location at = player.getLocation().add(r.nextDouble(-9, 9), r.nextDouble(1, 4), r.nextDouble(-9, 9));
            player.playSound(at, Sound.BLOCK_DEEPSLATE_BREAK, SoundCategory.AMBIENT, 0.9f, 0.5f);
            player.playSound(at, Sound.BLOCK_GRAVEL_FALL, SoundCategory.AMBIENT, 0.7f, 0.6f);
        }
    }

    // ------------------------------------------------------------------ life cycle

    private void removeAll() {
        live.values().forEach(Entity::remove);
        live.clear();
    }

    void shutdown() {
        removeAll();
        unguide();
    }

    /** The player left the Lullveins (or the server): the hunt's mark leaves the compass with them. */
    void forget(UUID id) {
        lastSing.remove(id);
        if (guided.remove(id)) {
            try {
                CompassGoal.forget(id);
            } catch (LinkageError ignored) {
                // an older Core jar
            }
        }
    }

    String status() {
        int[] s = spotOf(day());
        return "§7Hunt: " + (on() ? "§aon" : "§coff") + "§7, day §f" + day() + "§7, nest §f" + (heaven(day()) ? "heaven" : "hell")
                + " " + s[0] + " " + (int) floorY(heaven(day()), s[1]) + " " + s[2] + "§7, finders §f" + finders;
    }
}
