package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.HudTop;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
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
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Stollen's finds (Fundstücke) and their signs. The Lullknappen, five miners (Mira, Jost, Fenna, Bolle, Ute), dug
 * the Stollen long before anyone rang the Heart, and left things behind: eight in Heaven, eight in Hell, at the same
 * spots of the one layout ({@link LullMines#FINDS}). A find is a small item lying on the floor, seen only by those who
 * have not found it yet; close by it chimes softly for them. Right-click: a line of the miners' story, a few Lull
 * Splinters; all eight of a district pay a bundle and a word from Kurbel-Kalle, who knew them; all sixteen a drill
 * module. Progress is a bit mask on the player ({@code lull_finds}).
 *
 * <p>Robb, second full run: "evt ne art kleine quest ... falls man vorher teile findet, sagen wir erstmal nich
 * wirklich was. wir lassen aber die info oben rechts. sobald man nen drill hat, bekommt man evt ne quest, die teile
 * zu suchen. hat man schon welche, reagiert der dialog darauf. und dann muss man grob geguided die teile finden."
 * So nothing of this is said in the chat any more. A find shows its own line on a note under the compass and counts
 * on the chip top right, no more. Once the player owns a drill, Kalle waves them over ({@code lull_crew} 1) and
 * gives the search for his old crew's things as a task (2); what he says depends on what they found already. From
 * then on a hint bar points roughly at the next find while the player is in the Stollen: the level and a direction,
 * no distance; the last steps the find's chime leads. All sixteen close it (3).
 */
final class LullFinds implements Listener {

    static final int COUNT = 16;
    private static final double SHOW = 40.0;
    private static final double HINT = 7.0;

    /** What lies there: Heaven's eight, then Hell's eight. */
    private static final Material[] ITEMS = {
        Material.LANTERN, Material.IRON_PICKAXE, Material.COMPASS, Material.BREAD,
        Material.WRITABLE_BOOK, Material.BOWL, Material.AMETHYST_SHARD, Material.SPYGLASS,
        Material.SOUL_LANTERN, Material.GOLDEN_PICKAXE, Material.RECOVERY_COMPASS, Material.GLASS_BOTTLE,
        Material.WRITABLE_BOOK, Material.CLOCK, Material.GOLD_NUGGET, Material.PAPER,
    };

    /** Kalle's task: not yet, he waved the player over, the search runs, all found and told. */
    static final int CREW_NONE = 0;
    static final int CREW_CALLED = 1;
    static final int CREW_ACTIVE = 2;
    static final int CREW_CLOSED = 3;
    /** Nearer than this the hint bar only says "close by": the chime leads the rest. */
    private static final double CLOSE = 12.0;
    /** Our own lamps for the two lamp finds (standing, warm and cold): no vanilla lantern lies about. */
    private static final int LAMP_STAND = 8455;
    private static final int LAMP_STAND_SOUL = 8456;
    private static final String[] COMPASS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private static final String[][] NAMES = {
        {"Mira's lamp", "Miras Lampe"}, {"The broken pick", "Die Hacke ohne Stiel"},
        {"The Heart compass", "Der Herzkompass"}, {"Bolle's crust", "Bolles Brotkanten"},
        {"The shift book", "Das Schichtbuch"}, {"The five bowls", "Die fünf Schalen"},
        {"The crystal shard", "Der Kristallsplitter"}, {"The spyglass", "Das Fernrohr"},
        {"Jost's lamp", "Josts Lampe"}, {"Gorm's pick", "Gorms Hacke"},
        {"The blackstone compass", "Der Schwarzsteinkompass"}, {"Fenna's bottle", "Fennas Flasche"},
        {"The second shift book", "Das zweite Schichtbuch"}, {"The pocket watch", "Die Taschenuhr"},
        {"The lullstone ring", "Der Lullstein-Ring"}, {"Ute's drawing", "Utes Zeichnung"},
    };

    private static final String[][] LINES = {
        {"A miner's lamp, still warm. Scratched into it: \"For Mira, who always goes first.\"",
            "Eine Grubenlampe, noch warm. Eingeritzt: »Für Mira, die immer vorgeht.«"},
        {"A pick with a broken handle. Beside it, 23 strokes on the wall: 23 days without sun.",
            "Eine Hacke mit abgebrochenem Stiel. Daneben 23 Striche an der Wand: 23 Tage ohne Sonne."},
        {"A compass that only ever points at the Heart, however you turn it.",
            "Ein Kompass, der nur aufs Herz zeigt. Egal, wie du ihn drehst."},
        {"A crust of bread, hard as stone, and a note: \"Kalle, you still owe me one. B.\"",
            "Ein Brotkanten, steinhart, und ein Zettel: »Kalle, du schuldest mir noch einen. B.«"},
        {"A shift book. Last entry: \"The pillar hums differently today. We dig on.\"",
            "Ein Schichtbuch. Letzter Eintrag: »Die Säule summt heute anders. Wir graben weiter.«"},
        {"Five bowls stacked together, a name scratched into each: Mira, Jost, Fenna, Bolle, Ute.",
            "Fünf Schalen, ineinandergestapelt. In jede ist ein Name gekratzt: Mira, Jost, Fenna, Bolle, Ute."},
        {"A crystal shard with a fingerprint inside. Someone held on to it while the Heart sang.",
            "Ein Kristallsplitter mit einem Fingerabdruck darin. Jemand hat ihn festgehalten, als das Herz sang."},
        {"A spyglass, still aimed at the Heart. Whoever sat here watched it for a long time.",
            "Ein Fernrohr, noch aufs Herz gerichtet. Wer hier saß, hat ihm lange zugesehen."},
        {"The second lamp. On it: \"For Jost, who always leaves last.\"",
            "Die zweite Lampe. Darauf: »Für Jost, der immer als Letzter geht.«"},
        {"A pick that glows as if fresh from the forge. Gorm's mark on the handle.",
            "Eine Hacke, die glüht, als käme sie frisch aus der Esse. Gorms Zeichen am Stiel."},
        {"A compass of blackstone. It points up: to Heaven.",
            "Ein Kompass aus Schwarzstein. Er zeigt nach oben: zum Himmel."},
        {"An empty bottle. The label: \"Fenna's fire water. Not for Kalle.\"",
            "Eine leere Flasche. Auf dem Etikett: »Fennas Feuerwasser. Nicht für Kalle.«"},
        {"The second shift book: \"Down here the pillar answers. Up and down sing the same song.\"",
            "Das zweite Schichtbuch: »Hier unten antwortet die Säule. Oben und unten singen dasselbe Lied.«"},
        {"A pocket watch, stopped at ten to twelve. The end of the shift never came.",
            "Eine Taschenuhr, stehen geblieben um zehn vor zwölf. Das Schichtende kam nie."},
        {"A ring of lullstone. Inside: \"M + J\".",
            "Ein Ring aus Lullstein. Innen: »M + J«."},
        {"A chalk drawing: five little figures walking into the light. Ute signed it.",
            "Eine Kreidezeichnung: fünf kleine Figuren, die ins Licht laufen. Ute hat unterschrieben."},
    };

    private final Lullveins lv;
    private final NamespacedKey found;
    private final NamespacedKey crew;
    private final NamespacedKey propKey;
    private final Map<UUID, BossBar> guides = new HashMap<>();
    private final Entity[][] finds = new Entity[COUNT][];
    private final Map<String, TextDisplay> signs = new HashMap<>();
    private final Map<UUID, Long> lastHint = new HashMap<>();
    private long ticks;

    LullFinds(Lullveins lv) {
        this.lv = lv;
        this.found = new NamespacedKey(lv.plugin(), "lull_finds");
        this.crew = new NamespacedKey(lv.plugin(), "lull_crew");
        this.propKey = new NamespacedKey(lv.plugin(), "lull_find");
    }

    // ── State ────────────────────────────────────────────────────────────────────────────────────────────────

    int mask(Player player) {
        return player.getPersistentDataContainer().getOrDefault(found, PersistentDataType.INTEGER, 0);
    }

    boolean has(Player player, int i) {
        return (mask(player) & (1 << i)) != 0;
    }

    void reset(Player player) {
        player.getPersistentDataContainer().remove(found);
        player.getPersistentDataContainer().remove(crew);
        dropGuide(player);
    }

    int crew(Player player) {
        return player.getPersistentDataContainer().getOrDefault(crew, PersistentDataType.BYTE, (byte) CREW_NONE);
    }

    private void crew(Player player, int stage) {
        player.getPersistentDataContainer().set(crew, PersistentDataType.BYTE, (byte) stage);
    }

    boolean hasDrill(Player player) {
        return lv.items() != null && LullItems.count(player, lv.items()::isDrill) > 0;
    }

    static boolean heaven(int i) {
        return i < LullMines.FINDS.length;
    }

    static Location spot(World world, int i) {
        int[] f = LullMines.FINDS[i % LullMines.FINDS.length];
        return new Location(world, f[0] + 0.5, LullMines.findY(f, heaven(i)), f[2] + 0.5);
    }

    // ── Props ────────────────────────────────────────────────────────────────────────────────────────────────

    void tick() {
        ticks++;
        if (ticks % 10 != 0 || !lv.cfg().getBoolean("finds.enabled", true)) {
            return;
        }
        World world = lv.world();
        if (world == null) {
            return;
        }
        task(world);
        if (ticks % 20 != 0) {
            return;
        }
        for (int i = 0; i < COUNT; i++) {
            Location at = spot(world, i);
            boolean near = world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4) && anyone(world, at, SHOW);
            Entity[] live = finds[i];
            if (!near) {
                if (live != null) {
                    remove(live);
                    finds[i] = null;
                }
                continue;
            }
            if (live == null || !live[0].isValid() || !live[1].isValid()) {
                if (live != null) {
                    remove(live);
                }
                live = spawn(at, i);
                finds[i] = live;
            }
            for (Player player : world.getPlayers()) {
                boolean show = !has(player, i) && player.getLocation().distanceSquared(at) < SHOW * SHOW;
                for (Entity e : live) {
                    if (show) {
                        player.showEntity(lv.plugin(), e);
                    } else {
                        player.hideEntity(lv.plugin(), e);
                    }
                }
                if (show && player.getLocation().distanceSquared(at) < HINT * HINT) {
                    long now = ticks;
                    Long last = lastHint.get(player.getUniqueId());
                    if (last == null || now - last >= 80) {
                        lastHint.put(player.getUniqueId(), now);
                        player.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.AMBIENT, 0.35f, 1.6f);
                    }
                }
            }
        }
        signs(world);
    }

    private static boolean anyone(World world, Location at, double range) {
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(at) < range * range) {
                return true;
            }
        }
        return false;
    }

    private Entity[] spawn(Location at, int i) {
        World world = at.getWorld();
        ItemDisplay item = world.spawn(at.clone().add(0, 0.08, 0), ItemDisplay.class, d -> {
            mark(d, "find");
            d.setVisibleByDefault(false);
            d.setBrightness(new Display.Brightness(13, 13));
            d.setViewRange(0.4f);
            if (ITEMS[i] == Material.LANTERN || ITEMS[i] == Material.SOUL_LANTERN) {
                // One of our lamps, set down on the floor (the model stands on the floor of its cell).
                ItemStack lamp = new ItemStack(Material.TURTLE_SCUTE);
                lamp.editMeta(meta -> meta.setCustomModelData(ITEMS[i] == Material.LANTERN ? LAMP_STAND : LAMP_STAND_SOUL));
                d.setItemStack(lamp);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setTransformation(new Transformation(new Vector3f(0f, 0.42f, 0f),
                        new Quaternionf().rotateY((float) Math.toRadians(23 + 41 * i)), new Vector3f(1f), new Quaternionf()));
                return;
            }
            d.setItemStack(new ItemStack(ITEMS[i]));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            // Lying on the floor, a little askew.
            Quaternionf flat = new Quaternionf(new AxisAngle4f((float) Math.toRadians(90), 1f, 0f, 0f));
            flat.rotateZ((float) Math.toRadians(23 + 41 * i));
            d.setTransformation(new Transformation(new Vector3f(0f, 0.02f, 0f), flat, new Vector3f(0.62f), new Quaternionf()));
        });
        Interaction hit = world.spawn(at, Interaction.class, h -> {
            mark(h, "find:" + i);
            h.setVisibleByDefault(false);
            h.setInteractionWidth(0.9f);
            h.setInteractionHeight(0.6f);
            h.setResponsive(true);
        });
        return new Entity[]{item, hit};
    }

    private void mark(Entity e, String id) {
        e.setPersistent(false);
        e.addScoreboardTag(Lullveins.PROP_TAG);
        e.getPersistentDataContainer().set(propKey, PersistentDataType.STRING, id);
    }

    private static void remove(Entity[] live) {
        for (Entity e : live) {
            if (e != null) {
                e.remove();
            }
        }
    }

    /** Signs over the four gates and by each shaft, in both districts, up while somebody is near. */
    private void signs(World world) {
        double[][] gates = LullMines.gates();
        int[][] shafts = LullMines.shafts();
        for (boolean heaven : new boolean[]{true, false}) {
            int top = heaven ? LullShape.HEAVEN_TOP : LullShape.HELL_TOP;
            for (int g = 0; g < gates.length; g++) {
                Location at = new Location(world, gates[g][0], top + gates[g][1], gates[g][2]);
                sign(world, (heaven ? "h" : "l") + "gate" + g, at, "§6§lMine", "§6§lStollen", 0.5f);
            }
            for (int s = 0; s < shafts.length; s++) {
                int[] sh = shafts[s];
                // Over the shaft's opening on the upper level, and at its foot on the lower one.
                Location up = new Location(world, sh[0] + 0.5, top + LullMines.FLOOR[sh[2]] + 3.6, sh[1] + 0.5);
                Location down = new Location(world, sh[0] + 0.5, top + LullMines.FLOOR[sh[3]] + 3.6, sh[1] + 0.5);
                // No ladder any more (LullGlide): the sign says how to ride, with the default key
                sign(world, (heaven ? "h" : "l") + "shaft" + s + "u", up, "§7▼ " + level(sh[3], false) + "\n§8step in, glide down",
                        "§7▼ " + level(sh[3], true) + "\n§8reintreten, runtergleiten", 0.3f);
                sign(world, (heaven ? "h" : "l") + "shaft" + s + "d", down, "§7▲ " + level(sh[2], false) + "\n§8Jump [Space] to glide up",
                        "§7▲ " + level(sh[2], true) + "\n§8Springen [Leertaste]: hochgleiten", 0.3f);
            }
        }
    }

    private static String level(int level, boolean german) {
        return switch (level) {
            case 0 -> german ? "§fObere Sohle" : "§fUpper Level";
            case 1 -> german ? "§fHallensohle" : "§fHall Level";
            default -> german ? "§fTiefe Sohle" : "§fDeep Level";
        };
    }

    /** A sign in both languages (one copy each, see {@link LullLabels}), up while somebody is near. */
    private void sign(World world, String id, Location at, String en, String de, float range) {
        boolean near = world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4) && anyone(world, at, 48.0);
        for (boolean german : new boolean[]{false, true}) {
            String key = german ? id + "#de" : id;
            TextDisplay live = signs.get(key);
            if (!near) {
                if (live != null) {
                    live.remove();
                    signs.remove(key);
                }
                continue;
            }
            if (live != null && live.isValid()) {
                continue;
            }
            TextDisplay label = world.spawn(at, TextDisplay.class, t -> {
                mark(t, "sign");
                t.setVisibleByDefault(false);
                t.text(LullText.c(german ? de : en));
                t.setBillboard(Display.Billboard.CENTER);
                t.setAlignment(TextDisplay.TextAlignment.CENTER);
                t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                t.setShadowed(true);
                t.setSeeThrough(false);
                t.setViewRange(range);
            });
            LullLabels.add(lv.plugin(), label, german);
            signs.put(key, label);
        }
    }

    void shutdown() {
        for (int i = 0; i < COUNT; i++) {
            if (finds[i] != null) {
                remove(finds[i]);
                finds[i] = null;
            }
        }
        signs.values().forEach(Entity::remove);
        signs.clear();
        lastHint.clear();
        for (BossBar bar : guides.values()) {
            takeDown(bar);
        }
        guides.clear();
    }

    /** After a respawn command: everything comes back on the next pass. */
    void respawn() {
        shutdown();
    }

    // ── Finding ──────────────────────────────────────────────────────────────────────────────────────────────

    @EventHandler(ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !(event.getRightClicked() instanceof Interaction hit)) {
            return;
        }
        String id = hit.getPersistentDataContainer().get(propKey, PersistentDataType.STRING);
        if (id == null || !id.startsWith("find:")) {
            return;
        }
        event.setCancelled(true);
        int i;
        try {
            i = Integer.parseInt(id.substring(5));
        } catch (NumberFormatException ex) {
            return;
        }
        if (i < 0 || i >= COUNT) {
            return;
        }
        find(event.getPlayer(), i);
    }

    private void find(Player player, int i) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        int mask = mask(player);
        if ((mask & (1 << i)) != 0) {
            return;
        }
        mask |= 1 << i;
        pdc.set(found, PersistentDataType.INTEGER, mask);
        Entity[] live = finds[i];
        if (live != null) {
            for (Entity e : live) {
                player.hideEntity(lv.plugin(), e);
            }
        }
        boolean german = LullText.de(player);
        boolean heaven = heaven(i);
        int base = heaven ? 0 : LullMines.FINDS.length;
        int district = Integer.bitCount((mask >>> base) & 0xff);
        int all = Integer.bitCount(mask & 0xffff);

        int each = Math.max(0, lv.cfg().getInt("finds.splinters-each", 2));
        if (each > 0) {
            give(player, lv.items().splinters(each, german));
        }
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.8f, 0.9f);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.8f, 1.2f);
        // What it is and what is written on it, on a note under the compass; the count is on the chip. No chat.
        String title = (german ? "§dFundstück §f" : "§dFind §f") + all + "§8/§f" + COUNT + " §8· §f" + NAMES[i][german ? 1 : 0];
        List<String> rows = new ArrayList<>();
        rows.add("§7" + LINES[i][german ? 1 : 0]);
        if (each > 0) {
            rows.add("§d+" + each + (german ? " Lullsplitter" : " Lull Splinters"));
        }
        note(player, title, rows, 220);
        LullChip.show(lv, player);

        if (district == 8) {
            int bundle = Math.max(0, lv.cfg().getInt("finds.splinters-set", 12));
            if (bundle > 0) {
                give(player, lv.items().splinters(bundle, german));
            }
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.6f, 1.3f);
            String where = heaven ? LullText.t(player, "Heaven", "Himmel") : LullText.t(player, "Hell", "Hölle");
            List<String> set = new ArrayList<>();
            if (bundle > 0) {
                set.add("§d+" + bundle + (german ? " Lullsplitter" : " Lull Splinters"));
            }
            set.add(german ? "§7Kalle will davon hören." : "§7Kalle wants to hear of it.");
            note(player, (german ? "§dAlle acht: " : "§dAll eight: ") + where, set, 200);
        }
        if (all == COUNT) {
            List<String> end = new ArrayList<>();
            if (lv.cfg().getBoolean("finds.module-for-all", true)) {
                LullItems.Module[] modules = LullItems.Module.values();
                LullItems.Module module = modules[Math.floorMod(player.getUniqueId().hashCode(), modules.length)];
                give(player, lv.items().module(module, german));
                end.add((german ? "§7Bolles Bohrer-Modul: " : "§7Bolle's drill module: ") + module.color + module.name(german));
            }
            end.add(german ? "§7Kalle will davon hören." : "§7Kalle wants to hear of it.");
            note(player, german ? "§dAlle sechzehn Fundstücke" : "§dAll sixteen finds", end, 240);
            dropGuide(player);
        }
    }

    /** A note under the compass; without the pack-drawn HUD the title alone on the action bar. Never the chat. */
    private static void note(Player player, String title, List<String> rows, int ticks) {
        boolean shown = false;
        try {
            List<net.kyori.adventure.text.Component> lines = new ArrayList<>();
            for (String row : rows) {
                lines.add(LullText.c(row));
            }
            shown = HudNotes.show(player, BarChrome.Icon.CRYSTAL, LullText.c(title), NamedTextColor.LIGHT_PURPLE, lines, ticks);
        } catch (RuntimeException | LinkageError ignored) {
            // an older Core: the action bar
        }
        if (!shown) {
            ActionBarLane.show(player, LullText.c(title), 80);
        }
    }

    // ── Kalle's task: the old crew ───────────────────────────────────────────────────────────────────────────

    /** Twice a second: Kalle waves over whoever owns a drill by now, and the hint bar of those who search. */
    private void task(World world) {
        for (Player player : world.getPlayers()) {
            int stage = crew(player);
            if (stage == CREW_NONE && ticks % 40 == 0 && hasDrill(player)) {
                crew(player, CREW_CALLED);
                boolean german = LullText.de(player);
                note(player, german ? "§eKalle winkt dich ran" : "§eKalle waves you over",
                        List.of(german ? "§7Er hat deinen Bohrer gesehen." : "§7He has seen your drill.",
                                german ? "§fAm Lift auf dem Kernring." : "§fBy the lift on the Core Ring."), 240);
                player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 0.8f, 0.8f);
            }
            if (stage == CREW_ACTIVE) {
                guide(player);
            } else {
                dropGuide(player);
            }
        }
        for (Iterator<Map.Entry<UUID, BossBar>> it = guides.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, BossBar> e = it.next();
            Player player = Bukkit.getPlayer(e.getKey());
            if (player == null || !lv.isLull(player.getWorld())) {
                takeDown(e.getValue());
                it.remove();
            }
        }
    }

    /** The level of the Stollen a player stands on (0 to 2), or -1 on the surface and in the open. */
    private static int levelOf(double y, boolean heaven) {
        double ly = y - (heaven ? LullShape.HEAVEN_TOP : LullShape.HELL_TOP);
        if (ly > -4.0 || ly < LullMines.FLOOR[LullMines.FLOOR.length - 1] - 3.0) {
            return -1;
        }
        int best = 0;
        for (int l = 1; l < LullMines.FLOOR.length; l++) {
            if (Math.abs(ly - (LullMines.FLOOR[l] + 1)) < Math.abs(ly - (LullMines.FLOOR[best] + 1))) {
                best = l;
            }
        }
        return best;
    }

    /**
     * The hint bar while they search, only in the Stollen: the next find of this district that they do not have.
     * On their level it is a direction (no distance), close by it only says so, on another level it names that
     * level (the shafts are signed). Nothing left in this district: no bar.
     */
    private void guide(Player player) {
        Location at = player.getLocation();
        boolean heaven = at.getY() >= LullShape.CY;
        int level = levelOf(at.getY(), heaven);
        int mask = mask(player);
        int base = heaven ? 0 : LullMines.FINDS.length;
        int target = -1;
        double best = Double.MAX_VALUE;
        if (level >= 0) {
            for (int k = 0; k < LullMines.FINDS.length; k++) {
                if ((mask & (1 << (base + k))) != 0) {
                    continue;
                }
                int[] f = LullMines.FINDS[k];
                // a level away counts like a long walk: the finds of this level come first
                double score = Math.hypot(f[0] + 0.5 - at.getX(), f[2] + 0.5 - at.getZ()) + 1000.0 * Math.abs(f[1] - level);
                if (score < best) {
                    best = score;
                    target = k;
                }
            }
        }
        if (target < 0) {
            dropGuide(player);
            return;
        }
        boolean german = LullText.de(player);
        int[] f = LullMines.FINDS[target];
        String head = "§7" + (german ? "Fundstück" : "Find") + " §8• ";
        String title;
        if (f[1] != level) {
            title = BarChrome.legacy(BarChrome.Family.HINT, BarChrome.Icon.HINT,
                    head + "§e" + (f[1] > level ? "▼ " : "▲ ") + level(f[1], german));
        } else {
            double dx = f[0] + 0.5 - at.getX();
            double dz = f[2] + 0.5 - at.getZ();
            if (Math.hypot(dx, dz) <= CLOSE) {
                title = BarChrome.legacy(BarChrome.Family.HINT, BarChrome.Icon.HINT_HERE,
                        head + "§a" + (german ? "ganz in der Nähe, hör hin" : "close by, listen"));
            } else {
                double diff = Math.toDegrees(Math.atan2(-dx, dz)) - at.getYaw();
                diff = ((diff % 360.0) + 540.0) % 360.0 - 180.0;
                title = BarChrome.legacy(BarChrome.Family.HINT, BarChrome.Icon.HINT,
                        head + level(level, german) + " §8• §e" + COMPASS[Math.floorMod((int) Math.round(diff / 45.0), 8)]);
            }
        }
        BossBar bar = guides.computeIfAbsent(player.getUniqueId(), id -> {
            // never BLUE: its texture is clear since the carrier bar hides behind it
            BossBar made = Bukkit.createBossBar("", BarColor.PINK, BarStyle.SOLID);
            made.setProgress(1.0);
            return made;
        });
        bar.setTitle(title);
        try {
            HudTop.show(player, bar, HudTop.Tier.HINT);
        } catch (LinkageError | RuntimeException older) {
            bar.addPlayer(player);
        }
    }

    private void dropGuide(Player player) {
        BossBar bar = guides.remove(player.getUniqueId());
        if (bar != null) {
            takeDown(bar);
        }
    }

    private static void takeDown(BossBar bar) {
        try {
            HudTop.hideAll(bar);
        } catch (LinkageError | RuntimeException older) {
            // nothing more to take down
        }
        bar.removeAll();
    }

    /** The player left the Lullveins: the hint bar goes. */
    void leftWorld(Player player) {
        dropGuide(player);
    }

    /** True while Kalle has something to say about his crew (the chip in his talk). */
    boolean kalleCares(Player player) {
        int stage = crew(player);
        return stage >= CREW_ACTIVE || stage == CREW_CALLED || hasDrill(player);
    }

    /**
     * What Kalle says about his old crew, for where the player stands with it. The first time (they own a drill)
     * it gives the task, and reacts to what they found before he ever asked; later it is the count, a word on each
     * finished half, and roughly where one of the missing ones lies.
     */
    List<String> kalle(Player player) {
        boolean de = LullText.de(player);
        int mask = mask(player) & 0xffff;
        int n = Integer.bitCount(mask);
        int up = Integer.bitCount(mask & 0xff);
        int down = Integer.bitCount(mask >>> 8);
        int stage = crew(player);
        List<String> out = new ArrayList<>();
        if (stage < CREW_ACTIVE) {
            out.add(de ? "So einen Bohrer hatte Bolle auch. Wir waren fünf hier unten, lange bevor das Herz geläutet hat: Mira, Jost, Fenna, Bolle, Ute. Meine Truppe."
                    : "Bolle had a drill like that. There were five of us down here, long before the Heart rang: Mira, Jost, Fenna, Bolle, Ute. My crew.");
            if (n >= COUNT) {
                out.add(de ? "Und du hast schon alle sechzehn von ihren Sachen gefunden? Ohne dass ich ein Wort gesagt hab? Mira hätte dich sofort eingestellt."
                        : "And you found all sixteen of their things already? Before I said a word? Mira would have hired you on the spot.");
                crew(player, CREW_CLOSED);
                return out;
            }
            if (n == 0) {
                out.add(de ? "Die haben in den Stollen überall was liegen lassen. Sechzehn Sachen, acht oben im Himmel, acht unten in der Hölle."
                        : "They left things all over the mines. Sixteen of them, eight up in Heaven, eight down in Hell.");
                out.add(de ? "Such sie für mich. Unter Tage zeig ich dir grob die Richtung, die letzten Meter hörst du es klingen."
                        : "Find them for me. Underground I point you roughly the right way; the last steps you hear it chime.");
            } else {
                String one = NAMES[Integer.numberOfTrailingZeros(mask)][de ? 1 : 0];
                out.add(de ? (n == 1 ? "Moment. " + one + " hast du schon gefunden? Dann weißt du ja, wonach du suchst."
                        : "Moment. Du hast schon " + n + " von ihren Sachen gefunden, " + one + " zum Beispiel? Dann weißt du ja, wonach du suchst.")
                        : (n == 1 ? "Hold on. You found " + one + " already? Then you know what to look for."
                        : "Hold on. You found " + n + " of their things already, " + one + " for one? Then you know what to look for."));
                out.add(de ? "Sechzehn sind es, acht oben, acht unten. Dir fehlen noch " + (COUNT - n)
                        + ". Unter Tage zeig ich dir grob die Richtung, die letzten Meter hörst du es klingen."
                        : "There are sixteen, eight up, eight down. You are " + (COUNT - n)
                        + " short. Underground I point you roughly the right way; the last steps you hear it chime.");
            }
            crew(player, CREW_ACTIVE);
            note(player, de ? "§dKalles alte Truppe" : "§dKalle's old crew",
                    List.of(de ? "§7Finde ihre Sachen in den Stollen." : "§7Find their things in the mines.",
                            (de ? "§fFunde " : "§fFinds ") + n + "§8/§f" + COUNT + (de ? " §7stehen oben rechts." : " §7are top right.")), 240);
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.8f, 0.9f);
            return out;
        }
        if (n >= COUNT) {
            crew(player, CREW_CLOSED);
            out.add(de ? "Sechzehn. Das sind alle. Mira, Jost, Fenna, Bolle, Ute: jetzt kennt sie wieder jemand außer mir."
                    : "Sixteen. That's all of them. Mira, Jost, Fenna, Bolle, Ute: now someone besides me knows them again.");
            out.add(de ? "Und Bolles Modul arbeitet weiter. Das hätte ihm gefallen." : "And Bolle's module keeps working. He would have liked that.");
            return out;
        }
        out.add(de ? n + " von sechzehn. Oben fehlen dir " + (8 - up) + ", unten " + (8 - down) + "."
                : n + " of sixteen. You are " + (8 - up) + " short up there, " + (8 - down) + " down below.");
        if (up == 8) {
            out.add(de ? "Alle acht da oben! Dann weißt du mehr über meine Truppe als sonst wer. Mira hätte dich gemocht."
                    : "All eight up there! Then you know more about my crew than anyone alive. Mira would have liked you.");
        }
        if (down == 8) {
            out.add(de ? "Und unten alle acht. Jost hat immer gesagt, die Tiefe hat die besten Geschichten."
                    : "And all eight down below. Jost always said the deep ones keep the best stories.");
        }
        int next = Integer.numberOfTrailingZeros(~mask & 0xffff);
        int[] f = LullMines.FINDS[next % LullMines.FINDS.length];
        out.add((de ? "Eins liegt " + (heaven(next) ? "im Himmel" : "in der Hölle") + ", " : "One lies in " + (heaven(next) ? "Heaven" : "Hell") + ", ")
                + plain(level(f[1], de)) + ", " + side(f[0], f[2], de) + ".");
        return out;
    }

    private static String plain(String legacy) {
        return legacy.replaceAll("§.", "");
    }

    /** Where (x, z) lies as seen from the Heart, in words. */
    private static String side(int x, int z, boolean german) {
        double deg = Math.toDegrees(Math.atan2(x + 0.5 - LullShape.CX, -(z + 0.5 - LullShape.CZ)));
        int index = Math.floorMod((int) Math.round(deg / 45.0), 8);
        String[] en = {"to the north", "to the north-east", "to the east", "to the south-east",
                "to the south", "to the south-west", "to the west", "to the north-west"};
        String[] de = {"im Norden", "im Nordosten", "im Osten", "im Südosten", "im Süden", "im Südwesten", "im Westen", "im Nordwesten"};
        return (german ? de : en)[index];
    }

    private static void give(Player player, ItemStack item) {
        de.aetherion.core.api.Stash.overflow(player, player.getInventory().addItem(item).values());
    }
}
