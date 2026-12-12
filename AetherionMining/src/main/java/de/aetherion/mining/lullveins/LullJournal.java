package de.aetherion.mining.lullveins;

import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.JournalBook;
import de.aetherion.core.api.JournalPage;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * The Lullveins page of the Journal (Atlas › Lullveins, {@code /lullveins journal}): what to do down here in three
 * steps, with where the player stands on each, and under them the finds, what the ore is for and the way around. It
 * says the same as Kalle on the first arrival ({@link LullCast#welcome}).
 *
 * <p>2026-12-12: a real page of the Atlas ({@link JournalBook}). The left page is the three steps in order, each
 * with where the player stands (the one that is due in amber), the right page what else is down here. Every line
 * carries its full text as the tooltip; Back on the folded corner leads to the Atlas, Esc closes.
 */
final class LullJournal implements Listener {

    private final Lullveins lv;

    LullJournal(Lullveins lv) {
        this.lv = lv;
    }

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    void open(Player player) {
        boolean german = LullText.de(player);
        Holder holder = new Holder();
        JournalBook book = JournalBook.atlas("Lullveins");
        LullRun run = lv.run();
        int need = run.perPillar();
        int runs = run.done(player);

        // 1 · the pillars
        List<String> one = new ArrayList<>(german
                ? List.of("§7Starte bei §dYsolde §7einen Resonanzlauf",
                "§7(Herz-Pult, Osten auf dem Kernring).",
                "§7Bau Erz ab: Manchmal springt eine",
                "§7Stimme heraus. Jede Säule nimmt §f" + need,
                "§7Stimmen aus ihrer Hälfte: drei Säulen",
                "§7im §bHimmel§7, drei in der §6Hölle§7.")
                : List.of("§7Start a Resonance Run with §dYsolde",
                "§7(Heart's console, east on the Core Ring).",
                "§7Mine ore: now and then a voice jumps",
                "§7out. Each pillar takes §f" + need + " §7voices",
                "§7from its half: three pillars in",
                "§bHeaven§7, three in §6Hell§7."));
        one.add("");
        if (run.complete(player)) {
            one.add(german ? "§a✔ Alle sechs singen." : "§a✔ All six sing.");
        } else if (run.active(player)) {
            int mask = run.pillars(player);
            one.add((german ? "§fJetzt: §d" : "§fNow: §d") + Integer.bitCount(mask & 0b111111) + "/6 "
                    + (german ? "§7Säulen" : "§7pillars"));
            one.add((german ? "§bHimmel §f" : "§bHeaven §f") + Integer.bitCount(mask & 0b000111) + "/3 §8(" + run.voices(player, true)
                    + "♪)  " + (german ? "§6Hölle §f" : "§6Hell §f") + Integer.bitCount(mask & 0b111000) + "/3 §8(" + run.voices(player, false) + "♪)");
        } else {
            one.add(german ? "§8Kein Lauf aktiv." : "§8No run active.");
        }
        boolean ringing = run.complete(player);
        String pillars = ringing ? "6/6" : run.active(player) ? Integer.bitCount(run.pillars(player) & 0b111111) + "/6" : null;
        book.line(1, false, icon(Material.AMETHYST_CLUSTER,
                german ? "§d§l1 §8· §dSäulen zum Klingen bringen" : "§d§l1 §8· §dMake the pillars sing", one, run.active(player) && !ringing),
                pillars == null ? (german ? "Lauf starten" : "Start a run") : (german ? "Säulen " : "Pillars ") + pillars,
                ringing ? JournalPage.Ink.INK : JournalPage.Ink.AMBER);

        // 2 · the Heart
        int min = Math.max(1, lv.cfg().getInt("run.splinters-min", 8));
        int max = Math.max(min, lv.cfg().getInt("run.splinters-max", 12));
        List<String> two = new ArrayList<>(german
                ? List.of("§7Singen alle sechs, geh zurück zu",
                "§dYsolde§7. Sie läutet das Herz, und es",
                "§7wirft §d" + min + " bis " + max + " Lullsplitter §7ab, dazu",
                "§7Münzen, Bergbau-EXP und manchmal",
                "§7ein Bohrer-Modul.")
                : List.of("§7When all six sing, go back to",
                "§dYsolde§7. She rings the Heart, and it",
                "§7sheds §d" + min + " to " + max + " Lull Splinters§7, plus",
                "§7coins, Mining EXP and sometimes",
                "§7a drill module."));
        two.add("");
        two.add((german ? "§fGeläutet: §d" : "§fRung: §d") + runs + (german ? "§7-mal" : (runs == 1 ? " §7time" : " §7times")));
        book.line(2, false, icon(Material.BELL,
                german ? "§d§l2 §8· §dDas Herz läuten" : "§d§l2 §8· §dRing the Heart", two, ringing),
                german ? "Herz läuten" : "Ring the Heart", ringing ? JournalPage.Ink.AMBER : JournalPage.Ink.INK);

        // 3 · splinters to Gorm
        int splinters = LullItems.count(player, lv.items()::isSplinter);
        List<String> three = new ArrayList<>(german
                ? List.of("§7Die Splitter bringst du zu §6Meister",
                "§6Gorm §7(Kernschmiede, Süden auf dem",
                "§7Kernring). Er baut dir §feinen §7Bohrer",
                "§7und macht ihn Stück für Stück stärker:",
                "§7Kopf (Kraft), Motor (Tempo), Tank",
                "§7(Aderstoß) und zwei Modulplätze.")
                : List.of("§7Take the splinters to §6Master Gorm",
                "§7(Core Forge, south on the Core Ring).",
                "§7He builds you §fone §7drill and makes it",
                "§7stronger piece by piece: head (power),",
                "§7motor (speed), tank (Vein Burst) and",
                "§7two module slots."));
        three.add("");
        three.add((german ? "§fLullsplitter dabei: §d" : "§fLull Splinters on you: §d") + splinters);
        LullItems.Drill drill = drillOf(player);
        if (drill == null) {
            LullForge.Cost first = LullForge.HEAD[1];
            three.add((german ? "§8Noch kein Bohrer. Der erste kostet " : "§8No drill yet. The first costs ") + first.splinters()
                    + (german ? " Splitter" : " splinters"));
            three.add("§8" + (german ? "und " : "and ") + first.n1() + " " + LullItems.pretty(first.m1(), german) + ".");
        } else {
            three.add((german ? "§fBohrer: §7Kopf §b" : "§fDrill: §7Head §b") + LullItems.ROMAN[drill.head()]
                    + " §7Motor §b" + (drill.motor() > 0 ? LullItems.ROMAN[drill.motor()] : "–")
                    + " §7Tank §b" + (drill.tank() > 0 ? LullItems.ROMAN[drill.tank()] : "–"));
        }
        book.line(3, false, LullItems.drillLook(icon(Material.NETHERITE_PICKAXE,
                german ? "§d§l3 §8· §dSplitter zu Gorm" : "§d§l3 §8· §dSplinters to Gorm", three, false)),
                german ? "Splitter zu Gorm" : "Splinters to Gorm", JournalPage.Ink.INK);

        // finds
        int mask = lv.finds().mask(player);
        int up = Integer.bitCount(mask & 0xff);
        int down = Integer.bitCount((mask >>> 8) & 0xff);
        int each = Math.max(0, lv.cfg().getInt("finds.splinters-each", 2));
        int set = Math.max(0, lv.cfg().getInt("finds.splinters-set", 12));
        List<String> finds = new ArrayList<>(german
                ? List.of("§7Was die alten Lullknappen in den",
                "§7Stollen liegen ließen: acht im Himmel,",
                "§7acht in der Hölle. Rechtsklick hebt",
                "§7eins auf. In der Nähe klingt es leise.",
                "",
                "§7Jedes gibt §d" + each + " Lullsplitter§7, alle acht",
                "§7einer Hälfte §d" + set + " §7dazu, alle sechzehn",
                "§7ein §fBohrer-Modul§7.")
                : List.of("§7What the old Lull miners left in the",
                "§7mines: eight in Heaven, eight in Hell.",
                "§7Right-click picks one up. Close by,",
                "§7it chimes softly.",
                "",
                "§7Each gives §d" + each + " Lull Splinters§7, all eight",
                "§7of one half §d" + set + " §7more, all sixteen",
                "§7a §fdrill module§7."));
        finds.add("");
        finds.add((german ? "§bHimmel §f" : "§bHeaven §f") + up + "/8  " + (german ? "§6Hölle §f" : "§6Hell §f") + down + "/8");
        book.line(1, true, icon(Material.LANTERN,
                (german ? "§eFundstücke §f" : "§eFinds §f") + (up + down) + "§8/§f" + LullFinds.COUNT, finds, false),
                (german ? "Funde " : "Finds ") + (up + down) + "/" + LullFinds.COUNT,
                up + down >= LullFinds.COUNT ? JournalPage.Ink.FADED : JournalPage.Ink.INK);

        // what the ore is for
        book.line(2, true, icon(Material.DIAMOND, german ? "§bWofür das Erz gut ist" : "§bWhat the ore is for", german
                ? List.of("§bHimmel: §7Lapis, Diamant, Smaragd,",
                "§7tief unten Diamantblöcke.",
                "§6Hölle: §7Gold, Quarz, Netherit,",
                "§7tief unten Netheritblöcke.",
                "",
                "§7Gorm nimmt genau das, zusammen mit",
                "§7Splittern, für jede Bohrer-Stufe.",
                "§7Je seltener das Erz, desto öfter",
                "§7springt im Lauf eine Stimme heraus.")
                : List.of("§bHeaven: §7lapis, diamond, emerald,",
                "§7deep down diamond blocks.",
                "§6Hell: §7gold, quartz, netherite,",
                "§7deep down netherite blocks.",
                "",
                "§7Gorm takes exactly these, together",
                "§7with splinters, for every drill stage.",
                "§7The rarer the ore, the more often a",
                "§7voice jumps out during a run."), false), german ? "Das Erz" : "The ore", JournalPage.Ink.INK);

        // getting around
        book.line(3, true, icon(Material.CHAIN, german ? "§eWege" : "§eGetting around", german
                ? List.of("§eKurbel-Kalles §7Aufzug fährt zwischen",
                "§7Kernring, Himmel und Hölle: Tafel am",
                "§7Geländer anklicken.",
                "§7In jeder Hälfte führen vier Tore in",
                "§7die Stollen, drei Sohlen tief.",
                "",
                "§7Hier unten gibt es keinen Fallschaden.",
                "§d/lullveins leave §7bringt dich nach oben.")
                : List.of("§eCrank Kalle's §7lift runs between the",
                "§7Core Ring, Heaven and Hell: click a",
                "§7board at the rail.",
                "§7In each half four gates lead into the",
                "§7mines, three levels deep.",
                "",
                "§7There is no fall damage down here.",
                "§d/lullveins leave §7takes you back up."), false), german ? "Wege" : "Ways", JournalPage.Ink.INK);

        book.back(german, "Atlas");
        holder.inventory = book.inventory(holder);
        book.open(player, holder.inventory, ChromePage.Theme.MINE);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.7f, 1.0f);
    }

    /** The player's drill: the one in hand, else the first in the bag. */
    private LullItems.Drill drillOf(Player player) {
        LullItems.Drill held = lv.items().read(player.getInventory().getItemInMainHand());
        if (held != null) {
            return held;
        }
        for (ItemStack item : player.getInventory().getStorageContents()) {
            LullItems.Drill d = lv.items().read(item);
            if (d != null) {
                return d;
            }
        }
        return null;
    }

    void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Holder) {
                player.closeInventory();
            }
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder)) {
            return;
        }
        event.setCancelled(true);
        if (event.getWhoClicked() instanceof Player player && event.getClickedInventory() == event.getView().getTopInventory()
                && event.getRawSlot() == JournalBook.BACK_SLOT) {
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.7f, 1.0f);
            Bukkit.getScheduler().runTask(lv.plugin(), () -> JournalBook.up(player, JournalPage.Chapter.ATLAS));
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    private static ItemStack icon(Material material, String name, List<String> lore, boolean glow) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(LullText.c(name).decoration(TextDecoration.ITALIC, false));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(LullText.c(line).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lines);
        meta.addItemFlags(ItemFlag.values());
        if (glow) {
            meta.setEnchantmentGlintOverride(true);
        }
        item.setItemMeta(meta);
        return item;
    }
}
