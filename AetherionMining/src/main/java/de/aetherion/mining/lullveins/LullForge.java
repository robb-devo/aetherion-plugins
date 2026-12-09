package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ChromePage;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Kernschmiede (Core Forge), Master Gorm's anvil on the Kernring: the one place the Lullbohrer is built and
 * grown. Head I..V (Mining Power, Fortune), Motor I..IV (break speed), Tank I..III (Resonance, Vein Burst), and two
 * module slots (Head III and Head V). Costs: Lull Splinters plus what Heaven and Hell give.
 */
final class LullForge implements Listener {

    record Cost(int splinters, Material m1, int n1, Material m2, int n2) {
    }

    /** Index = the level you buy. Head 1 builds the drill. */
    static final Cost[] HEAD = {
            null,
            new Cost(24, Material.DIAMOND, 32, null, 0),
            new Cost(32, Material.LAPIS_LAZULI, 128, Material.DIAMOND, 32),
            new Cost(48, Material.EMERALD, 32, Material.DIAMOND, 48),
            new Cost(64, Material.EMERALD, 64, Material.DIAMOND, 96),
            new Cost(96, Material.NETHERITE_INGOT, 8, Material.DIAMOND, 128),
    };
    static final Cost[] MOTOR = {
            null,
            new Cost(16, Material.QUARTZ, 64, null, 0),
            new Cost(32, Material.QUARTZ, 128, Material.GOLD_NUGGET, 64),
            new Cost(48, Material.NETHERITE_INGOT, 4, Material.QUARTZ, 128),
            new Cost(64, Material.NETHERITE_INGOT, 12, null, 0),
    };
    static final Cost[] TANK = {
            null,
            new Cost(16, Material.LAPIS_LAZULI, 64, Material.QUARTZ, 64),
            new Cost(32, Material.GOLD_NUGGET, 128, Material.EMERALD, 32),
            new Cost(48, Material.NETHERITE_INGOT, 8, Material.EMERALD, 64),
    };

    private static final int SLOT_DRILL = 4;
    private static final int SLOT_HEAD = 20;
    private static final int SLOT_MOTOR = 22;
    private static final int SLOT_TANK = 24;
    private static final int SLOT_MOD1 = 30;
    private static final int SLOT_MOD2 = 32;
    private static final int SLOT_HELP = 45;
    private static final int SLOT_SPLINTERS = 49;
    private static final int SLOT_CLOSE = 53;

    private final Lullveins lv;
    /** Last forge click per player: one double-click must not buy two stages. */
    private final Map<UUID, Long> lastClick = new HashMap<>();

    LullForge(Lullveins lv) {
        this.lv = lv;
    }

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static String label(boolean german) {
        return german ? "KERNSCHMIEDE" : "CORE FORGE";
    }

    /**
     * The forge as a book page like the other menus of our own (2026-12-03, Robb's playtest plan): the drill on top,
     * its three parts in one row with what each does now, what the next stage brings and what it costs, the two
     * module slots under them, and along the bottom how the drill works, the splinters on the player and Close.
     * Gorm works on the drill wherever it sits in the bag; it no longer has to be in the hand.
     */
    void open(Player player) {
        boolean german = LullText.de(player);
        Holder holder = new Holder();
        Inventory inv = Bukkit.createInventory(holder, 54, LullText.c(german ? "§8Kernschmiede" : "§8Core Forge"));
        holder.inventory = inv;
        draw(player, inv);
        ChromePage.open(player, inv, ChromePage.Theme.FORGE, label(german));
        player.playSound(player.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, SoundCategory.PLAYERS, 0.6f, 0.8f);
    }

    /** Where the player's drill sits: the hand first, else the first one in the bag; -1 without a drill. */
    private int drillSlot(Player player) {
        PlayerInventory bag = player.getInventory();
        int hand = bag.getHeldItemSlot();
        if (lv.items().isDrill(bag.getItem(hand))) {
            return hand;
        }
        ItemStack[] contents = bag.getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            if (lv.items().isDrill(contents[i])) {
                return i;
            }
        }
        // The off hand (slot 40) is no storage slot, but a drill held there is still the player's one drill.
        return lv.items().isDrill(bag.getItemInOffHand()) ? 40 : -1;
    }

    private void draw(Player player, Inventory inv) {
        boolean german = LullText.de(player);
        ItemStack pane = ChromePage.spacer();
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, pane);
        }
        int at = drillSlot(player);
        ItemStack tool = at < 0 ? null : player.getInventory().getItem(at);
        LullItems.Drill d = lv.items().read(tool);
        int splinters = LullItems.count(player, lv.items()::isSplinter);
        inv.setItem(SLOT_SPLINTERS, icon(Material.AMETHYST_SHARD, (german ? "§dLullsplitter dabei: §f" : "§dLull Splinters on you: §f") + splinters,
                german
                        ? List.of("§7Bezahlen jedes Teil des Bohrers.", "",
                        "§7Woher: §dYsolde §7läutet nach einem",
                        "§7Resonanzlauf das Herz (" + range() + "),",
                        "§7und jedes Fundstück in den Stollen.")
                        : List.of("§7They pay for every part of the drill.", "",
                        "§7From: §dYsolde §7rings the Heart after",
                        "§7a Resonance Run (" + range() + "),",
                        "§7and every find in the mines.")));
        inv.setItem(SLOT_HELP, icon(Material.BOOK, german ? "§eSo funktioniert der Bohrer" : "§eHow the drill works", german
                ? List.of("§7Ein Bohrer, der mit dir wächst. Er ist",
                "§7ein Werkzeug wie deine Spitzhacke.",
                "",
                "§bKopf §7bestimmt, welches Erz bricht,",
                "§7und wie viel herausfällt.",
                "§bMotor §7macht das Abbauen schneller.",
                "§bTank §7sammelt hier unten Resonanz.",
                "§7Schleichen + Rechtsklick auf Erz:",
                "§dAderstoß§7, die ganze Ader auf einmal.",
                "§bModule §7fallen manchmal aus dem Herz",
                "§7und geben dem Bohrer einen Kniff.")
                : List.of("§7One drill that grows with you. It is",
                "§7a tool like your pickaxe.",
                "",
                "§bHead §7decides which ore breaks, and",
                "§7how much drops.",
                "§bMotor §7makes mining faster.",
                "§bTank §7gathers Resonance down here.",
                "§7Sneak + right-click an ore:",
                "§dVein Burst§7, the whole vein at once.",
                "§bModules §7sometimes fall from the Heart",
                "§7and give the drill a twist.")));
        inv.setItem(SLOT_CLOSE, icon(Material.BARRIER, german ? "§cSchließen" : "§cClose", List.of()));
        if (d == null) {
            List<String> lore = new ArrayList<>();
            lore.add(german ? "§7Ein Bohrer, der mit dir wächst." : "§7One drill that grows with you.");
            lore.add((german ? "§7Kopf I: Kraft §b" : "§7Head I: power §b") + (int) LullItems.HEAD_POWER[1]
                    + (german ? "§7, Glück §6+" : "§7, fortune §6+") + (int) LullItems.HEAD_FORTUNE[1]);
            lore.add("§8" + opens(1, german));
            lore.add("");
            costLines(player, HEAD[1], lore, german);
            lore.add("");
            lore.add(affords(player, HEAD[1]) ? (german ? "§eKlick: schmieden" : "§eClick: forge it")
                    : (german ? "§cDir fehlt noch etwas." : "§cYou are missing something."));
            ItemStack build = LullItems.drillLook(
                    icon(Material.NETHERITE_PICKAXE, german ? "§b§lLullbohrer schmieden" : "§b§lForge a Lull Drill", lore));
            if (affords(player, HEAD[1])) {
                glint(build);
            }
            inv.setItem(SLOT_DRILL, build);
            String need = german ? "§7Erst den Bohrer schmieden (oben)." : "§7Forge the drill first (above).";
            inv.setItem(SLOT_HEAD, icon(Material.GRAY_DYE, german ? "§8Kopf" : "§8Head", List.of(
                    german ? "§7Kraft und Glück." : "§7Power and fortune.", need)));
            inv.setItem(SLOT_MOTOR, icon(Material.GRAY_DYE, "§8Motor", List.of(
                    german ? "§7Abbau-Tempo." : "§7Break speed.", need)));
            inv.setItem(SLOT_TANK, icon(Material.GRAY_DYE, "§8Tank", List.of(
                    german ? "§7Resonanz und Aderstoß." : "§7Resonance and Vein Burst.", need)));
            return;
        }
        inv.setItem(SLOT_DRILL, tool.clone());
        inv.setItem(SLOT_HEAD, part(player, german ? "Kopf" : "Head", german ? "Kraft und Glück" : "Power and fortune",
                Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, d.head(), 5, HEAD,
                level -> (german ? "Kraft §b" : "Power §b") + (int) LullItems.HEAD_POWER[level] + (german ? " §7· Glück §6+" : " §7· Fortune §6+")
                        + (int) LullItems.HEAD_FORTUNE[level],
                level -> opens(level, german)));
        inv.setItem(SLOT_MOTOR, part(player, "Motor", german ? "Abbau-Tempo" : "Break speed", Material.PISTON, d.motor(), 4, MOTOR,
                level -> (german ? "Abbau-Tempo §a+" : "Break speed §a+") + Math.round(LullItems.MOTOR_SPEED[level] * 100) + "%",
                level -> null));
        inv.setItem(SLOT_TANK, part(player, "Tank", german ? "Resonanz und Aderstoß" : "Resonance and Vein Burst",
                Material.RESPAWN_ANCHOR, d.tank(), 3, TANK,
                level -> (german ? "Resonanz §d" : "Resonance §d") + LullItems.TANK_CAPACITY[level],
                level -> (german ? "Aderstoß nimmt bis zu " : "Vein Burst takes up to ") + LullItems.TANK_BURST[level]
                        + (german ? " Erze" : " ores")));
        inv.setItem(SLOT_MOD1, moduleSlot(player, d, 1));
        inv.setItem(SLOT_MOD2, moduleSlot(player, d, 2));
    }

    private String range() {
        int min = Math.max(1, lv.cfg().getInt("run.splinters-min", 8));
        int max = Math.max(min, lv.cfg().getInt("run.splinters-max", 12));
        return min == max ? String.valueOf(min) : min + "–" + max;
    }

    /** What a head of this stage opens, in one line (the Mining Power gates of the Lullveins ore). */
    private static String opens(int level, boolean german) {
        return switch (level) {
            case 1 -> german ? "Bricht Lapis, Diamant, Gold und Quarz." : "Breaks lapis, diamond, gold and quartz.";
            case 2 -> german ? "Bricht jetzt auch Smaragd." : "Now breaks emerald too.";
            case 3 -> german ? "Bricht Diamantblöcke · 1. Modulplatz." : "Breaks diamond blocks · 1st module slot.";
            case 4 -> german ? "Bricht Netherit (Antiken Schrott)." : "Breaks netherite (ancient debris).";
            default -> german ? "Bricht Netheritblöcke · 2. Modulplatz." : "Breaks netherite blocks · 2nd module slot.";
        };
    }

    private static String pips(int level, int max) {
        return "§b" + "▮".repeat(Math.max(0, level)) + "§8" + "▯".repeat(Math.max(0, max - level));
    }

    private ItemStack part(Player player, String name, String what, Material material, int level, int max, Cost[] costs,
                           java.util.function.IntFunction<String> effect, java.util.function.IntFunction<String> extra) {
        boolean german = LullText.de(player);
        List<String> lore = new ArrayList<>();
        lore.add("§8" + what);
        lore.add("");
        if (level > 0) {
            lore.add((german ? "§fJetzt: §7" : "§fNow: §7") + effect.apply(level));
            String more = extra.apply(level);
            if (more != null) {
                lore.add("§8" + more);
            }
        } else {
            lore.add(german ? "§8Noch nicht eingebaut." : "§8Not fitted yet.");
        }
        lore.add("");
        boolean can = false;
        if (level >= max) {
            lore.add(german ? "§a✔ Fertig ausgebaut." : "§a✔ Fully built.");
        } else {
            lore.add((german ? "§fStufe " : "§fStage ") + LullItems.ROMAN[level + 1] + ": §7" + effect.apply(level + 1));
            String more = extra.apply(level + 1);
            if (more != null) {
                lore.add("§8" + more);
            }
            lore.add("");
            costLines(player, costs[level + 1], lore, german);
            lore.add("");
            can = affords(player, costs[level + 1]);
            lore.add(can ? (german ? "§eKlick: ausbauen" : "§eClick: upgrade") : (german ? "§cDir fehlt noch etwas." : "§cYou are missing something."));
        }
        ItemStack item = icon(material, "§b§l" + name + (level > 0 ? " §f" + LullItems.ROMAN[level] : "") + "  " + pips(level, max), lore);
        if (can) {
            glint(item);
        }
        return item;
    }

    private ItemStack moduleSlot(Player player, LullItems.Drill d, int slot) {
        boolean german = LullText.de(player);
        int unlock = slot == 1 ? 3 : 5;
        if (d.head() < unlock) {
            return icon(Material.IRON_BARS, german ? "§8Modulplatz " + slot + " (gesperrt)" : "§8Module slot " + slot + " (locked)",
                    List.of(german ? "§7Öffnet mit Kopf " + LullItems.ROMAN[unlock] + "." : "§7Opens with Head " + LullItems.ROMAN[unlock] + "."));
        }
        LullItems.Module m = LullItems.Module.byId(slot == 1 ? d.mod1() : d.mod2());
        if (m == null) {
            List<String> lore = new ArrayList<>();
            lore.add(german ? "§7Module fallen manchmal aus dem Herz," : "§7Modules sometimes fall from the Heart,");
            lore.add(german ? "§7eins gibt es für alle 16 Fundstücke." : "§7and one is the prize for all 16 finds.");
            lore.add("");
            List<String> carried = new ArrayList<>();
            for (ItemStack item : player.getInventory().getStorageContents()) {
                LullItems.Module have = lv.items().moduleOf(item);
                if (have != null && !d.has(have)) {
                    String line = have.color + "◆ " + have.name(german) + " §8· §7" + have.effect(german);
                    if (!carried.contains(line)) {
                        carried.add(line);
                    }
                }
            }
            if (carried.isEmpty()) {
                lore.add(german ? "§8Du hast gerade kein passendes Modul dabei." : "§8You carry no module that fits right now.");
            } else {
                lore.add(german ? "§fIn deiner Tasche:" : "§fIn your bag:");
                lore.addAll(carried);
                lore.add("");
                lore.add(german ? "§eKlick: das erste davon einbauen" : "§eClick: fit the first of them");
            }
            ItemStack empty = icon(Material.ITEM_FRAME, german ? "§7Freier Modulplatz " + slot : "§7Empty module slot " + slot, lore);
            if (!carried.isEmpty()) {
                glint(empty);
            }
            return empty;
        }
        return icon(m.icon, m.color + "§l" + m.name(german), List.of(
                (german ? "§8Modulplatz " : "§8Module slot ") + slot, "",
                "§a" + m.effect(german), "",
                german ? "§eKlick: ausbauen (zurück in die Tasche)" : "§eClick: take it out (back to your bag)"));
    }

    private void costLines(Player player, Cost cost, List<String> lore, boolean german) {
        lore.add(german ? "§7Kosten:" : "§7Cost:");
        int splinters = LullItems.count(player, lv.items()::isSplinter);
        lore.add(costLine(splinters, cost.splinters(), "§d", german ? "Lullsplitter" : "Lull Splinters", german));
        if (cost.m1() != null) {
            lore.add(costLine(LullItems.count(player, LullItems.plain(cost.m1())), cost.n1(), "§f", LullItems.pretty(cost.m1(), german), german));
        }
        if (cost.m2() != null) {
            lore.add(costLine(LullItems.count(player, LullItems.plain(cost.m2())), cost.n2(), "§f", LullItems.pretty(cost.m2(), german), german));
        }
    }

    /** "✔ 32 Diamond" when it is there, "✘ 32 Diamond (you have 12)" when it is not. */
    private static String costLine(int have, int need, String color, String what, boolean german) {
        if (have >= need) {
            return "§a✔ " + color + need + " " + what;
        }
        return "§c✘ " + color + need + " " + what + " §8(" + (german ? "du hast " : "you have ") + have + ")";
    }

    /** What is still missing for {@code cost}, as "12 Lull Splinters, 20 Diamond". */
    private String missing(Player player, Cost cost, boolean german) {
        List<String> out = new ArrayList<>();
        int splinters = LullItems.count(player, lv.items()::isSplinter);
        if (splinters < cost.splinters()) {
            out.add((cost.splinters() - splinters) + (german ? " Lullsplitter" : " Lull Splinters"));
        }
        if (cost.m1() != null) {
            int have = LullItems.count(player, LullItems.plain(cost.m1()));
            if (have < cost.n1()) {
                out.add((cost.n1() - have) + " " + LullItems.pretty(cost.m1(), german));
            }
        }
        if (cost.m2() != null) {
            int have = LullItems.count(player, LullItems.plain(cost.m2()));
            if (have < cost.n2()) {
                out.add((cost.n2() - have) + " " + LullItems.pretty(cost.m2(), german));
            }
        }
        return String.join(", ", out);
    }

    private boolean affords(Player player, Cost cost) {
        return LullItems.count(player, lv.items()::isSplinter) >= cost.splinters()
                && (cost.m1() == null || LullItems.count(player, LullItems.plain(cost.m1())) >= cost.n1())
                && (cost.m2() == null || LullItems.count(player, LullItems.plain(cost.m2())) >= cost.n2());
    }

    private void pay(Player player, Cost cost) {
        LullItems.take(player, lv.items()::isSplinter, cost.splinters());
        if (cost.m1() != null) {
            LullItems.take(player, LullItems.plain(cost.m1()), cost.n1());
        }
        if (cost.m2() != null) {
            LullItems.take(player, LullItems.plain(cost.m2()), cost.n2());
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder) || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getInventory()) {
            return;
        }
        // Plain left or right clicks only: shift, number keys, drop and the double-click's extra event buy nothing.
        ClickType click = event.getClick();
        if (click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == SLOT_CLOSE) {
            player.closeInventory();
            return;
        }
        // The second press of a double-click also arrives as a LEFT: 300 ms between two forge clicks.
        long now = System.currentTimeMillis();
        Long before = lastClick.put(player.getUniqueId(), now);
        if (before != null && now - before < 300L) {
            return;
        }
        boolean german = LullText.de(player);
        int at = drillSlot(player);
        LullItems.Drill d = at < 0 ? null : lv.items().read(player.getInventory().getItem(at));
        if (slot == SLOT_DRILL && d == null) {
            if (!affords(player, HEAD[1])) {
                deny(player, HEAD[1]);
                return;
            }
            pay(player, HEAD[1]);
            ItemStack drill = lv.items().newDrill(german);
            Map<Integer, ItemStack> left = player.getInventory().addItem(drill);
            de.aetherion.core.api.Stash.overflow(player, left.values());
            lv.markDrill(player);
            forged(player, german ? "§bDein Lullbohrer ist fertig." : "§bYour Lull Drill is ready.");
            lv.cast().gormBark(player, german ? "Da. Halt ihn fest, er zieht nach links." : "There. Hold it tight, it pulls to the left.");
            redraw(player, event.getInventory());
            return;
        }
        if (d == null) {
            return;
        }
        LullItems.Drill next = null;
        if (slot == SLOT_HEAD && d.head() < 5) {
            Cost cost = HEAD[d.head() + 1];
            if (!affords(player, cost)) {
                deny(player, cost);
                return;
            }
            pay(player, cost);
            next = new LullItems.Drill(d.head() + 1, d.motor(), d.tank(), d.mod1(), d.mod2(), d.resonance());
        } else if (slot == SLOT_MOTOR && d.motor() < 4) {
            Cost cost = MOTOR[d.motor() + 1];
            if (!affords(player, cost)) {
                deny(player, cost);
                return;
            }
            pay(player, cost);
            next = new LullItems.Drill(d.head(), d.motor() + 1, d.tank(), d.mod1(), d.mod2(), d.resonance());
        } else if (slot == SLOT_TANK && d.tank() < 3) {
            Cost cost = TANK[d.tank() + 1];
            if (!affords(player, cost)) {
                deny(player, cost);
                return;
            }
            pay(player, cost);
            next = new LullItems.Drill(d.head(), d.motor(), d.tank() + 1, d.mod1(), d.mod2(), d.resonance());
        } else if ((slot == SLOT_MOD1 || slot == SLOT_MOD2) && d.slots() >= (slot == SLOT_MOD1 ? 1 : 2)) {
            next = swapModule(player, d, slot == SLOT_MOD1 ? 1 : 2, german);
            if (next == null) {
                return;
            }
        }
        if (next == null) {
            return;
        }
        // Paying may have moved things: write onto the drill where it sits now.
        int now2 = drillSlot(player);
        ItemStack tool = now2 < 0 ? null : player.getInventory().getItem(now2);
        if (!lv.items().isDrill(tool)) {
            return;
        }
        lv.items().write(tool, next, german);
        player.getInventory().setItem(now2, tool);
        forged(player, german ? "§bGorm hämmert. §7Der Bohrer summt tiefer." : "§bGorm hammers. §7The drill hums lower.");
        redraw(player, event.getInventory());
    }

    private LullItems.Drill swapModule(Player player, LullItems.Drill d, int slot, boolean german) {
        String current = slot == 1 ? d.mod1() : d.mod2();
        LullItems.Module fitted = LullItems.Module.byId(current);
        if (fitted != null) {
            Map<Integer, ItemStack> left = player.getInventory().addItem(lv.items().module(fitted, german));
            de.aetherion.core.api.Stash.overflow(player, left.values());
            return slot == 1
                    ? new LullItems.Drill(d.head(), d.motor(), d.tank(), "", d.mod2(), 0)
                    : new LullItems.Drill(d.head(), d.motor(), d.tank(), d.mod1(), "", 0);
        }
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            LullItems.Module m = lv.items().moduleOf(contents[i]);
            if (m == null || d.has(m)) {
                continue;
            }
            contents[i].setAmount(contents[i].getAmount() - 1);
            if (contents[i].getAmount() <= 0) {
                contents[i] = null;
            }
            player.getInventory().setStorageContents(contents);
            return slot == 1
                    ? new LullItems.Drill(d.head(), d.motor(), d.tank(), m.id, d.mod2(), 0)
                    : new LullItems.Drill(d.head(), d.motor(), d.tank(), d.mod1(), m.id, 0);
        }
        LullText.say(player, "§7No module in your inventory (or it's already fitted).", "§7Kein Modul im Inventar (oder es steckt schon drin).");
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.7f, 0.6f);
        return null;
    }

    private void forged(Player player, String line) {
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.7f, 0.9f);
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 0.8f, 1.3f);
        // over the hotbar, never in the chat (Robb 2026-12-05: no craft messages in chat)
        de.aetherion.core.api.ActionBarLane.show(player, LullText.c(line), 80);
    }

    /** Not enough: a low note, and Gorm's word on what is missing (the tile lists it too). */
    private void deny(Player player, Cost cost) {
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.7f, 0.6f);
        boolean german = LullText.de(player);
        String missing = missing(player, cost, german);
        if (!missing.isEmpty()) {
            LullText.say(player, "§6Master Gorm §8» §7Not yet. Still missing: §f" + missing + "§7.",
                    "§6Meister Gorm §8» §7Noch nicht. Es fehlen: §f" + missing + "§7.");
        }
    }

    private void redraw(Player player, Inventory inv) {
        Bukkit.getScheduler().runTask(lv.plugin(), () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory() == inv) {
                draw(player, inv);
                ChromePage.retitle(player, ChromePage.Theme.FORGE, label(LullText.de(player)));
            }
        });
    }

    /** Closes every open forge window (on shutdown the click guard goes away with the listener). */
    void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Holder) {
                player.closeInventory();
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            lastClick.remove(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastClick.remove(event.getPlayer().getUniqueId());
    }

    private static ItemStack icon(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(LullText.c(name).decoration(TextDecoration.ITALIC, false));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(LullText.c(line).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lines);
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    private static void glint(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.setEnchantmentGlintOverride(true);
        item.setItemMeta(meta);
    }
}
