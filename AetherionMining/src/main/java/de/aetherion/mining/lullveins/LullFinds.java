package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ActionBarLane;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Stollen's finds (Fundstücke) and their signs. The Lullknappen, five miners (Mira, Jost, Fenna, Bolle, Ute), dug
 * the Stollen long before anyone rang the Heart, and left things behind: eight in Heaven, eight in Hell, at the same
 * spots of the one layout ({@link LullMines#FINDS}). A find is a small item lying on the floor, seen only by those who
 * have not found it yet; close by it chimes softly for them. Right-click: a line of the miners' story, a few Lull
 * Splinters; all eight of a district pay a bundle and a word from Kurbel-Kalle, who knew them; all sixteen a drill
 * module. Progress is a bit mask on the player ({@code lull_finds}). No quest log: it is there to be stumbled upon.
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
    private final NamespacedKey propKey;
    private final Entity[][] finds = new Entity[COUNT][];
    private final Map<String, TextDisplay> signs = new HashMap<>();
    private final Map<UUID, Long> lastHint = new HashMap<>();
    private long ticks;

    LullFinds(Lullveins lv) {
        this.lv = lv;
        this.found = new NamespacedKey(lv.plugin(), "lull_finds");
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
        if (ticks % 20 != 0 || !lv.cfg().getBoolean("finds.enabled", true)) {
            return;
        }
        World world = lv.world();
        if (world == null) {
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
            d.setItemStack(new ItemStack(ITEMS[i]));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBrightness(new Display.Brightness(13, 13));
            d.setViewRange(0.4f);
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
                // Over the ladder's top on the upper level, and at its foot on the lower one.
                Location up = new Location(world, sh[0] + 0.5, top + LullMines.FLOOR[sh[2]] + 3.6, sh[1] + 0.5);
                Location down = new Location(world, sh[0] + 0.5, top + LullMines.FLOOR[sh[3]] + 3.6, sh[1] + 0.5);
                sign(world, (heaven ? "h" : "l") + "shaft" + s + "u", up, "§7▼ " + level(sh[3], false), "§7▼ " + level(sh[3], true), 0.3f);
                sign(world, (heaven ? "h" : "l") + "shaft" + s + "d", down, "§7▲ " + level(sh[2], false), "§7▲ " + level(sh[2], true), 0.3f);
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

        player.sendMessage(LullText.c("§d✦ §7" + LINES[i][german ? 1 : 0]));
        int each = Math.max(0, lv.cfg().getInt("finds.splinters-each", 2));
        if (each > 0) {
            give(player, lv.items().splinters(each, german));
        }
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.8f, 0.9f);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.8f, 1.2f);
        String where = heaven ? LullText.t(player, "Heaven", "Himmel") : LullText.t(player, "Hell", "Hölle");
        ActionBarLane.show(player, LullText.c((german ? "§dFundstück" : "§dFind") + " §8· §f" + district + "/8 §7" + where
                + (each > 0 ? " §8· §d+" + each + (german ? " Lullsplitter" : " Lull Splinters") : "")), 80);
        if (all == 1) {
            // The first one says what finds are for; after that the line top right keeps count.
            int bundle = Math.max(0, lv.cfg().getInt("finds.splinters-set", 12));
            LullText.say(player,
                    "§d✦ §7A find. There are §f16 §7in the mines, eight in Heaven and eight in Hell. Each gives Lull Splinters, all eight of one half §d"
                            + bundle + " §7more, all sixteen a §fdrill module§7. The count is top right.",
                    "§d✦ §7Ein Fundstück. In den Stollen liegen §f16§7, acht im Himmel und acht in der Hölle. Jedes gibt Lullsplitter, alle acht einer Hälfte §d"
                            + bundle + " §7dazu, alle sechzehn ein §fBohrer-Modul§7. Der Zähler steht oben rechts.");
        }
        LullChip.show(lv, player);

        if (district == 8) {
            int bundle = Math.max(0, lv.cfg().getInt("finds.splinters-set", 12));
            if (bundle > 0) {
                give(player, lv.items().splinters(bundle, german));
            }
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.6f, 1.3f);
            player.sendMessage(LullText.c(heaven
                    ? LullText.t(player,
                    "§e[Crank Kalle] §fAll eight up there? Then you know more about my old crew than anyone alive. Mira would have liked you."
                            + (bundle > 0 ? " §d+" + bundle + " Lull Splinters" : ""),
                    "§e[Kurbel-Kalle] §fAlle acht da oben? Dann weißt du mehr über meine alte Truppe als sonst wer. Mira hätte dich gemocht."
                            + (bundle > 0 ? " §d+" + bundle + " Lullsplitter" : ""))
                    : LullText.t(player,
                    "§e[Crank Kalle] §fAnd all eight down below too. Jost always said the deep ones keep the best stories."
                            + (bundle > 0 ? " §d+" + bundle + " Lull Splinters" : ""),
                    "§e[Kurbel-Kalle] §fUnd unten auch alle acht. Jost hat immer gesagt, die Tiefe hat die besten Geschichten."
                            + (bundle > 0 ? " §d+" + bundle + " Lullsplitter" : ""))));
        }
        if (all == COUNT && lv.cfg().getBoolean("finds.module-for-all", true)) {
            LullItems.Module[] modules = LullItems.Module.values();
            LullItems.Module module = modules[Math.floorMod(player.getUniqueId().hashCode(), modules.length)];
            give(player, lv.items().module(module, german));
            player.sendMessage(LullText.c(LullText.t(player,
                    "§e[Crank Kalle] §fSixteen. That's all of them. Here, this was Bolle's. He'd want it to keep working. §8· "
                            + module.color + "§l" + module.name(false),
                    "§e[Kurbel-Kalle] §fSechzehn. Das sind alle. Hier, das war von Bolle. Er würde wollen, dass es weiterarbeitet. §8· "
                            + module.color + "§l" + module.name(true))));
        }
    }

    private static void give(Player player, ItemStack item) {
        for (ItemStack rest : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItem(player.getLocation(), rest);
        }
    }
}
