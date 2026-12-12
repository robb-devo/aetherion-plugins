package de.aetherion.fishing.isle;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.JournalBook;
import de.aetherion.core.api.JournalPage;
import de.aetherion.fishing.Feed;
import de.aetherion.fishing.FishingSkills;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Every Fishing Isle board (Skywater, 2026-12-12), English and German:
 * <ul>
 *   <li>the isle's book in the Atlas ({@code /skywater}, Maren's "Isle book…"): where you stand, the gates, the Log,
 *       the waters, bait; what runs now, trophies, records, the lake watch, the way home</li>
 *   <li>the Angler's Log as a real book: an index of the eighteen species with their own fish, a page per species</li>
 *   <li>Tilly's Bait Shack, Odile's Trophy House, Old Finn's lake watch, Brannoc's pier gates, Hesk's Smoke House</li>
 * </ul>
 * Content stays in the inner columns; one holder type carries per-slot click actions.
 */
public final class LakeMenus implements Listener {

    private static final int[] BAIT_SLOTS = {11, 12, 13, 14, 15};
    private static final int[] GATE_SLOTS = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    /** Species per spread of the Log's index: four lines under the head on the left, four on the right. */
    private static final int LOG_PER_SPREAD = 8;
    private static final int PREV_SLOT = 48;
    private static final int NEXT_SLOT = 50;

    static final class Holder implements InventoryHolder {
        private final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final FishIsle isle;

    LakeMenus(FishIsle isle) {
        this.isle = isle;
    }

    private static String t(Player player, String en, String de) {
        return Feed.t(player, en, de);
    }

    public void open(Player player, LakeRole role) {
        switch (role) {
            case HARBOURMASTER -> openJournal(player);
            case BAIT -> openBait(player);
            case TAXIDERMIST -> openTrophyHouse(player);
            case LAKEWATCHER -> openWatch(player);
            case PIER_WARDEN -> openGates(player);
            case SMOKER -> openSmoke(player);
        }
    }

    /** Maren's old angler card is the isle's book now (F9). */
    public void openHarbour(Player player) {
        openJournal(player);
    }

    // ------------------------------------------------------------------ the isle's book in the Atlas

    /**
     * Atlas › Fishing Isle ({@code /skywater}; the same kind of page as the Farming Isle's): the left page is where the
     * player stands and where to go next (the gates ring by ring, the Log, the waters, bait), the right page what runs
     * now and what they have earned. Every line opens its board or points the way; Back leads to the Atlas.
     */
    public void openJournal(Player player) {
        Holder holder = new Holder();
        boolean german = AetherServices.german(player);
        JournalBook book = JournalBook.atlas("Fishing Isle");
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        int points = isle.log().points(profile);
        int rank = AnglerLog.rankFor(points);
        List<FishGates.Lock> locks = isle.gates().all();
        int open = 0;
        FishGates.Lock next = null;
        for (FishGates.Lock lock : locks) {
            if (isle.gates().open(player, lock.water())) {
                open++;
            } else if (next == null || lock.level() < next.level()) {
                next = lock;
            }
        }

        List<String> card = new ArrayList<>();
        card.add(t(player, "§7Angler Rank §f", "§7Angler-Rang §f") + LakeText.roman(rank) + " §8· " + AnglerLog.coloredTitle(rank, german));
        card.add(LakeText.cells(AnglerLog.fill(points), "§b") + " §7" + points + t(player, " Log points", " Log-Punkte")
                + (rank >= AnglerLog.MAX_RANK ? "" : " §8(" + AnglerLog.toNext(points) + t(player, " to next)", " bis zum nächsten)")));
        card.add(t(player, "§7Fishing level: §f", "§7Fishing-Level: §f") + FishingSkills.level(player));
        card.add(t(player, "§7Waters open: §f", "§7Offene Gewässer: §f") + open + "§7/§f" + locks.size());
        card.add(t(player, "§7Trophies landed: §6", "§7Trophäen gefangen: §6") + profile.trophies());
        card.add(t(player, "§7Best streak: §e✦", "§7Beste Serie: §e✦") + profile.bestStreak());
        card.add(t(player, "§7Eldermaw hauls: §5", "§7Eldermaw-Fänge: §5") + profile.eldermaw());
        card.add(t(player, "§7Isle catches: §f", "§7Fänge auf der Insel: §f") + LakeText.coins(profile.catches()));
        card.add("");
        card.add(t(player, "§7Isle bonus: §a+", "§7Inselbonus: §a+") + (int) (AnglerLog.CATCH_PER_RANK * rank) + " Fish Catch §8· §a+"
                + (int) (AnglerLog.SPEED_PER_RANK * rank) + " Fish Speed");
        card.add("");
        card.add(t(player, "§eClick §7for your Fishing skills.", "§eKlick §7für deine Fishing-Skills."));
        bind(holder, book.line(0, false, head(player, "§b" + player.getName() + t(player, " §7· Skywater", " §7· Skywater"), card),
                t(player, "Standing", "Dein Stand"), JournalPage.Ink.INK), viewer -> {
            viewer.closeInventory();
            viewer.performCommand("skills fishing");
        });

        List<String> gates = new ArrayList<>();
        gates.add(t(player, "§7Every water past the harbour opens at", "§7Jedes Gewässer hinter dem Hafen öffnet"));
        gates.add(t(player, "§7a Fishing level, at its pier gate.", "§7bei einem Fishing-Level, an seinem Stegtor."));
        gates.add(t(player, "§7Nothing bites there before.", "§7Vorher beißt dort nichts."));
        gates.add("");
        gates.add(t(player, "§7Open: §f", "§7Offen: §f") + open + "§7/§f" + locks.size());
        final FishGates.Lock target = next;
        if (target != null) {
            gates.add(t(player, "§7Next: §f", "§7Als Nächstes: §f") + waterName(target.water()) + " §8· §7Fishing " + target.level());
        }
        gates.add("");
        gates.add(t(player, "§eClick §7for Brannoc's gate board.", "§eKlick §7für Brannocs Tor-Tafel."));
        bind(holder, book.line(1, false, tile(Material.OAK_FENCE_GATE, t(player, "§6The Gates", "§6Die Tore"), gates),
                (german ? "Tore " : "Gates ") + open + "/" + locks.size(),
                target != null && FishingSkills.level(player) >= target.level() ? JournalPage.Ink.AMBER : JournalPage.Ink.INK),
                this::openGates);

        bind(holder, book.line(2, false, tile(Material.WRITABLE_BOOK, t(player, "§9The Angler's Log", "§9Das Anglerbuch"), lines(
                        t(player, "§7Every species you land is written down,", "§7Jede Art, die du fängst, wird eingetragen,"),
                        t(player, "§7with your heaviest. New species and", "§7mit deinem schwersten. Neue Arten und"),
                        t(player, "§7heavier bests earn Log points.", "§7schwerere Bestwerte geben Log-Punkte."),
                        "",
                        t(player, "§7Species: §f", "§7Arten: §f") + profile.speciesCount() + "§7/§f" + Species.values().length,
                        "",
                        t(player, "§eClick §7to open it.", "§eKlick §7zum Aufschlagen."))),
                (german ? "Anglerbuch " : "Log ") + profile.speciesCount() + "/" + Species.values().length, JournalPage.Ink.INK),
                viewer -> openLog(viewer, 0));

        int known = isle.compass().countKnown(profile);
        Waters.Water unknown = nearestUnknown(player, profile);
        List<String> waters = new ArrayList<>();
        waters.add(t(player, "§7Discovered §f", "§7Entdeckt: §f") + known + "§7/§f" + isle.waters().size() + t(player, " §7waters.", " §7Gewässer."));
        waters.add("");
        for (Waters.Water water : isle.waters().forBoards()) {
            waters.add(profile.waters().contains(water.id()) ? "§a✔ " + water.colored() : "§8✘ ???");
        }
        waters.add("");
        waters.add(profile.waterfinder ? "§6✦ Waterfinder" : t(player, "§7Find them all: §6+2,500 coins", "§7Finde alle: §6+2.500 Münzen"));
        if (unknown != null) {
            waters.add(t(player, "§eClick §7to be pointed at the nearest unknown water.", "§eKlick §7und der Pfeil zeigt aufs nächste unbekannte Gewässer."));
        }
        bind(holder, book.line(3, false, tile(Material.FILLED_MAP, t(player, "§bThe Waters", "§bDie Gewässer"), waters),
                (german ? "Gewässer " : "Waters ") + known + "/" + isle.waters().size(), JournalPage.Ink.INK),
                unknown == null ? null : viewer -> {
                    viewer.closeInventory();
                    isle.compass().guide(viewer, t(viewer, "an undiscovered water", "ein unentdecktes Gewässer"), unknown.center(viewer.getWorld()));
                });

        Bait bait = profile.activeBait();
        bind(holder, book.line(4, false, tile(bait == null ? Material.BUCKET : bait.icon(), t(player, "§eBait", "§eKöder"), lines(
                        bait == null ? t(player, "§7Nothing on the hook.", "§7Nichts am Haken.")
                                : t(player, "§7On the hook: §f", "§7Am Haken: §f") + bait.display() + " §8(" + profile.charges(bait) + ")",
                        "",
                        t(player, "§7Tilly turns cod, salmon, kelp and", "§7Tilly macht aus Kabeljau, Lachs, Seetang"),
                        t(player, "§7prismarine into bait that changes", "§7und Prismarin Köder, die ändern,"),
                        t(player, "§7what bites.", "§7was beißt."),
                        "",
                        t(player, "§eClick §7to find the Bait Shack.", "§eKlick §7und der Pfeil zeigt zur Köderhütte."))),
                bait == null ? (german ? "Köder" : "Bait") : bait.display(), JournalPage.Ink.INK), guideTo(LakeRole.BAIT));

        // the right page: what runs now and what the player has earned
        int streak = isle.streak(player);
        List<String> now = new ArrayList<>();
        now.add(t(player, "§7Your water: ", "§7Dein Wasser: ") + (TheLine.heat(streak) == 0 ? t(player, "§8cold", "§8kalt")
                : TheLine.heatName(TheLine.heat(streak), german)) + " §7(✦" + streak + ")");
        now.add(isle.shoals().statusLine(german));
        now.add(isle.events().statusLine(german));
        now.add("");
        now.add(t(player, "§7Clean catches in a row heat the water:", "§7Saubere Fänge am Stück wärmen das Wasser:"));
        now.add(t(player, "§e3 §7Warm §8· §6 5 §7Hot §8· §c10 §7Boiling §8· §d20 §7Whirlpool",
                "§e3 §7Warm §8· §6 5 §7Heiß §8· §c10 §7Kochend §8· §d20 §7Strudel"));
        now.add(t(player, "§7Hotter water, rarer fish. One miss: cold.", "§7Heißeres Wasser, seltenere Fische. Ein Fehler: kalt."));
        Shoals.Spot shoal = isle.shoals().current();
        if (shoal != null) {
            now.add("");
            now.add(t(player, "§eClick §7to be pointed at the shoal.", "§eKlick §7und der Pfeil zeigt zum Schwarm."));
        }
        bind(holder, book.line(0, true, tile(Material.PRISMARINE_CRYSTALS, t(player, "§bActive now", "§bGerade los"), now),
                german ? "Gerade los" : "Active now", JournalPage.Ink.INK), shoal == null ? null : viewer -> {
            Shoals.Spot spot = isle.shoals().current();
            if (spot != null) {
                viewer.closeInventory();
                isle.compass().guide(viewer, t(viewer, "the shoal", "der Schwarm") + " §7(" + isle.shoals().waterName() + ")", spot.at());
            }
        });

        int carried = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack != null && isle.trophies().speciesOf(stack) != null) {
                carried += stack.getAmount();
            }
        }
        bind(holder, book.line(1, true, tile(Material.GOLD_INGOT, t(player, "§6Trophies", "§6Trophäen"), lines(
                        t(player, "§7Heavy fish and every rare one come home", "§7Schwere Fische und jeder seltene kommen"),
                        t(player, "§7as a trophy. Odile buys them by weight;", "§7als Trophäe heim. Odile kauft nach Gewicht;"),
                        t(player, "§7Hesk wants one for his wall.", "§7Hesk will einen für seine Wand."),
                        "",
                        t(player, "§7You carry: §6", "§7Du trägst: §6") + carried,
                        "",
                        t(player, "§eClick §7to find the Trophy House.", "§eKlick §7und der Pfeil zeigt zum Trophäenhaus."))),
                (german ? "Trophäen " : "Trophies ") + carried, carried > 0 ? JournalPage.Ink.AMBER : JournalPage.Ink.INK),
                guideTo(LakeRole.TAXIDERMIST));

        bind(holder, book.line(2, true, tile(Material.GOLD_BLOCK, t(player, "§6Isle Records", "§6Insel-Rekorde"), recordLines(player)),
                german ? "Rekorde" : "Records", JournalPage.Ink.INK), null);

        bind(holder, book.line(3, true, tile(Material.SPYGLASS, t(player, "§3The Lake Watch", "§3Die Seewache"), lines(
                        t(player, "§7Old Finn knows what bites by day and", "§7Old Finn weiß, was bei Tag und Nacht"),
                        t(player, "§7by night, where the shoal boils and", "§7beißt, wo der Schwarm kocht und"),
                        t(player, "§7when the bells ring.", "§7wann die Glocken läuten."),
                        "",
                        t(player, "§eClick §7to open his board.", "§eKlick §7für seine Tafel."))),
                german ? "Seewache" : "Lake watch", JournalPage.Ink.INK), this::openWatch);

        bind(holder, book.line(4, true, tile(Material.SLIME_BALL, t(player, "§aWay home", "§aHeimweg"), lines(
                        t(player, "§7The jump pad at the landing takes you", "§7Das Sprungpad am Anleger bringt dich"),
                        t(player, "§7back to the mainland. §e/capital §7works", "§7zurück aufs Festland. §e/capital §7geht"),
                        t(player, "§7from anywhere.", "§7von überall."),
                        "",
                        t(player, "§eClick §7to be pointed at the pad.", "§eKlick §7und der Pfeil zeigt zum Pad."))),
                german ? "Heimweg" : "Way home", JournalPage.Ink.INK), viewer -> {
            Location pad = isle.gates().mark("return_pad");
            if (pad == null) {
                pad = LakeWorld.landing(isle.plugin());
            }
            if (pad != null) {
                viewer.closeInventory();
                isle.compass().guide(viewer, t(viewer, "§aJump pad · home", "§aSprungpad · heim"), pad);
            }
        });

        bind(holder, new int[] {book.back(german, "Atlas")}, viewer -> JournalBook.up(viewer, JournalPage.Chapter.ATLAS));
        holder.inventory = book.inventory(holder);
        book.open(player, holder.inventory, ChromePage.Theme.FISH);
    }

    // ------------------------------------------------------------------ the Angler's Log (a book)

    /**
     * The Log's index: a spread of {@link #LOG_PER_SPREAD} species with their own fish (an ink print until landed),
     * the head line on the left; a species opens its own page.
     */
    public void openLog(Player player, int spread) {
        Holder holder = new Holder();
        boolean german = AetherServices.german(player);
        Species[] all = Species.values();
        int spreads = (all.length + LOG_PER_SPREAD - 1) / LOG_PER_SPREAD;
        int page = Math.max(0, Math.min(spreads - 1, spread));
        JournalBook book = JournalBook.atlas("Fishing Isle", german ? "Anglerbuch" : "Angler's Log");
        book.order(page);
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        int points = isle.log().points(profile);
        int rank = AnglerLog.rankFor(points);
        bind(holder, book.line(0, false, tile(Material.WRITABLE_BOOK, t(player, "§9The Angler's Log", "§9Das Anglerbuch"), lines(
                        t(player, "§7Every isle species. Land one to fill", "§7Jede Art der Insel. Fang eine, und ihre"),
                        t(player, "§7its page; land it heavier for silver,", "§7Seite füllt sich; schwerer gibt Silber,"),
                        t(player, "§7gold and record-class weight.", "§7Gold und Rekordklasse."),
                        "",
                        t(player, "§7Species: §f", "§7Arten: §f") + profile.speciesCount() + "§7/§f" + all.length
                                + t(player, " §8· §7Points: §f", " §8· §7Punkte: §f") + points + "§7/§f" + AnglerLog.maxPoints(),
                        t(player, "§7Rank: §f", "§7Rang: §f") + LakeText.roman(rank) + " " + AnglerLog.coloredTitle(rank, german))),
                profile.speciesCount() + "/" + all.length, JournalPage.Ink.INK), null);
        for (int k = 0; k < LOG_PER_SPREAD; k++) {
            int index = page * LOG_PER_SPREAD + k;
            if (index >= all.length) {
                break;
            }
            Species species = all[index];
            AnglerProfiles.Entry entry = profile.entry(species);
            boolean caught = entry != null && entry.count() > 0;
            List<String> lore = new ArrayList<>();
            lore.add("§8" + species.rarity().label(german) + " §8· " + LakeText.kg(species.minKg()) + "–" + LakeText.kg(species.maxKg()));
            if (caught) {
                lore.add(t(player, "§7Landed: §f", "§7Gefangen: §f") + LakeText.coins(entry.count()));
                lore.add(t(player, "§7Heaviest: §f", "§7Schwerster: §f") + LakeText.kg(entry.bestKg()));
            } else {
                lore.add(t(player, "§8Not in your Log yet.", "§8Noch nicht in deinem Buch."));
            }
            lore.add(t(player, "§7Lives in: §f", "§7Lebt in: §f") + species.haunts(isle.waters(), german));
            lore.add("");
            lore.add(t(player, "§eClick §7for its page.", "§eKlick §7für seine Seite."));
            boolean right = k >= 4;
            int row = 1 + (k % 4);
            String label = caught ? species.display() : "???";
            bind(holder, book.line(row, right, FishIcons.icon(species, caught,
                            caught ? species.colored() : "§8??? §7(" + species.rarity().color() + species.rarity().label(german) + "§7)", lore),
                    label, caught ? JournalPage.Ink.INK : JournalPage.Ink.FADED), viewer -> openSpecies(viewer, species));
        }
        if (page > 0) {
            bind(holder, new int[] {book.button(PREV_SLOT, nav(ChromePage.PREV, t(player, "§ePrevious page", "§eVorige Seite")))},
                    viewer -> openLog(viewer, page - 1));
        }
        if (page < spreads - 1) {
            bind(holder, new int[] {book.button(NEXT_SLOT, nav(ChromePage.NEXT, t(player, "§eNext page", "§eNächste Seite")))},
                    viewer -> openLog(viewer, page + 1));
        }
        bind(holder, new int[] {book.back(german, german ? "Fishing-Insel" : "Fishing Isle")}, this::openJournal);
        holder.inventory = book.inventory(holder);
        book.open(player, holder.inventory, ChromePage.Theme.FISH);
    }

    /** One species, one page: what it is and where it lives on the left, what you have landed on the right. */
    public void openSpecies(Player player, Species species) {
        Holder holder = new Holder();
        boolean german = AetherServices.german(player);
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        AnglerProfiles.Entry entry = profile.entry(species);
        boolean caught = entry != null && entry.count() > 0;
        String name = caught ? species.display() : "???";
        JournalBook book = JournalBook.atlas("Fishing Isle", german ? "Anglerbuch" : "Angler's Log", name);
        book.order(species.ordinal());

        bind(holder, book.line(0, false, FishIcons.icon(species, caught, caught ? species.colored() : "§8???", lines(
                        "§8" + species.rarity().label(german),
                        caught ? "§8\"" + species.line(german) + "\"" : t(player, "§8Land one to fill this page.", "§8Fang einen, dann füllt sich die Seite."))),
                species.rarity().color() + species.rarity().label(german), JournalPage.Ink.INK), null);
        bind(holder, book.line(1, false, tile(Material.COD, t(player, "§fWeight", "§fGewicht"), lines(
                        LakeText.kg(species.minKg()) + " – " + LakeText.kg(species.maxKg()),
                        "",
                        t(player, "§7Silver, gold and record class are", "§7Silber, Gold und Rekordklasse sind"),
                        t(player, "§7the top of that range.", "§7das obere Ende dieser Spanne."))),
                LakeText.kg(species.minKg()) + "–" + LakeText.kg(species.maxKg()), JournalPage.Ink.INK), null);
        Waters.Water home = homeWater(species);
        bind(holder, book.line(2, false, tile(Material.FILLED_MAP, t(player, "§bLives in", "§bLebt in"), lines(
                        "§f" + species.haunts(isle.waters(), german),
                        "",
                        home == null ? "" : t(player, "§eClick §7to be pointed at ", "§eKlick §7und der Pfeil zeigt nach ") + home.colored() + "§7.")),
                home == null ? species.haunts(isle.waters(), german) : home.name(), JournalPage.Ink.INK),
                home == null ? null : viewer -> {
                    viewer.closeInventory();
                    isle.compass().guide(viewer, home.colored(), home.center(viewer.getWorld()));
                });
        String when = species.timeHint(german);
        bind(holder, book.line(3, false, tile(Material.CLOCK, t(player, "§eWhen", "§eWann"), lines(
                        when == null ? t(player, "§7Any time of day, any weather.", "§7Zu jeder Zeit, bei jedem Wetter.") : "§f" + when)),
                when == null ? t(player, "any time", "jederzeit") : when, JournalPage.Ink.INK), null);
        bind(holder, book.line(4, false, tile(Material.GOLDEN_CARROT, t(player, "§6Pay", "§6Lohn"), lines(
                        t(player, "§7First catch: §a+", "§7Erster Fang: §a+") + species.rarity().points() + t(player, " Log points", " Log-Punkte"),
                        t(player, "§7Trophies always: §f", "§7Immer eine Trophäe: §f") + (species.rarity().alwaysTrophy() ? t(player, "yes", "ja") : t(player, "only heavy ones", "nur schwere")))),
                (german ? "Punkte " : "Points ") + species.rarity().points(), JournalPage.Ink.INK), null);

        List<String> mine = new ArrayList<>();
        if (caught) {
            int tier = Trophies.tier(species, entry.bestKg());
            mine.add(t(player, "§7Landed: §f", "§7Gefangen: §f") + LakeText.coins(entry.count()));
            mine.add(t(player, "§7Heaviest: §f", "§7Schwerster: §f") + LakeText.kg(entry.bestKg()) + " §8(" + TheLine.weightWord(tier, german) + "§8)");
            mine.add(t(player, "§7Log points: §b", "§7Log-Punkte: §b") + AnglerLog.points(species, entry) + "§8/" + (species.rarity().points() + 4));
        } else {
            mine.add(t(player, "§8Not in your Log yet.", "§8Noch nicht in deinem Buch."));
        }
        bind(holder, book.line(0, true, tile(Material.FISHING_ROD, t(player, "§bYour catches", "§bDeine Fänge"), mine),
                (german ? "Gefangen " : "Landed ") + (caught ? LakeText.coins(entry.count()) : "0"), JournalPage.Ink.INK), null);
        bind(holder, book.line(1, true, tile(Material.NAUTILUS_SHELL, t(player, "§fHeaviest", "§fSchwerster"), mine),
                caught ? LakeText.kg(entry.bestKg()) : "–", caught ? JournalPage.Ink.INK : JournalPage.Ink.FADED), null);
        int tierNow = caught ? Trophies.tier(species, entry.bestKg()) : -1;
        bind(holder, book.line(2, true, tile(Material.GOLD_NUGGET, t(player, "§eWeight class", "§eGewichtsklasse"), lines(
                        caught ? TheLine.weightWord(tierNow, german) : t(player, "§8none yet", "§8noch keine"))),
                caught ? TheLine.weightWord(tierNow, german).replaceAll("§.", "") : "–",
                tierNow >= 3 ? JournalPage.Ink.AMBER : JournalPage.Ink.INK), null);
        AnglerProfiles.Record record = isle.profiles().records().get(species);
        bind(holder, book.line(3, true, tile(Material.GOLD_BLOCK, t(player, "§6Isle record", "§6Insel-Rekord"), lines(
                        record == null ? t(player, "§8No record yet. Be the first.", "§8Noch kein Rekord. Sei der Erste.")
                                : "§6" + LakeText.kg(record.kg()) + t(player, " §7by §f", " §7von §f") + record.name())),
                record == null ? "–" : LakeText.kg(record.kg()), JournalPage.Ink.INK), null);
        int index = species.ordinal();
        int spread = index / LOG_PER_SPREAD;
        bind(holder, book.line(4, true, tile(Material.WRITABLE_BOOK, t(player, "§9Back to the Log", "§9Zurück zum Buch"), lines(
                        t(player, "§eClick §7for the list of species.", "§eKlick §7für die Liste der Arten."))),
                german ? "Zum Buch" : "To the Log", JournalPage.Ink.INK), viewer -> openLog(viewer, spread));

        Species[] all = Species.values();
        if (index > 0) {
            Species prev = all[index - 1];
            bind(holder, new int[] {book.button(PREV_SLOT, nav(ChromePage.PREV, t(player, "§ePrevious species", "§eVorige Art")))},
                    viewer -> openSpecies(viewer, prev));
        }
        if (index < all.length - 1) {
            Species next = all[index + 1];
            bind(holder, new int[] {book.button(NEXT_SLOT, nav(ChromePage.NEXT, t(player, "§eNext species", "§eNächste Art")))},
                    viewer -> openSpecies(viewer, next));
        }
        bind(holder, new int[] {book.back(german, german ? "Anglerbuch" : "Angler's Log")}, viewer -> openLog(viewer, spread));
        holder.inventory = book.inventory(holder);
        book.open(player, holder.inventory, ChromePage.Theme.FISH);
    }

    /** The water where this species is most at home (its strongest named water), or null for lake-wide fish. */
    private Waters.Water homeWater(Species species) {
        Waters.Water best = null;
        double bestHome = 0.0d;
        for (Waters.Water water : isle.waters().all()) {
            double home = species.home(water);
            if (home > bestHome) {
                bestHome = home;
                best = water;
            }
        }
        return best;
    }

    private List<String> recordLines(Player player) {
        List<String> records = new ArrayList<>();
        records.add(t(player, "§7Heaviest ever landed on Skywater:", "§7Die schwersten je auf Skywater:"));
        records.add("");
        for (Species species : Species.values()) {
            AnglerProfiles.Record record = isle.profiles().records().get(species);
            if (record != null) {
                records.add(species.colored() + " §8· §f" + LakeText.kg(record.kg()) + t(player, " §7by §f", " §7von §f") + record.name());
            }
        }
        if (records.size() == 2) {
            records.add(t(player, "§8No records yet. Be the first.", "§8Noch keine Rekorde. Sei der Erste."));
        }
        return records;
    }

    private Waters.Water nearestUnknown(Player player, AnglerProfiles.Profile profile) {
        Waters.Water best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Waters.Water water : isle.waters().all()) {
            if (profile.waters().contains(water.id())) {
                continue;
            }
            Waters.Circle main = water.circles().get(0);
            double dx = main.x() - player.getLocation().getX();
            double dz = main.z() - player.getLocation().getZ();
            double distance = dx * dx + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = water;
            }
        }
        return best;
    }

    private Consumer<Player> guideTo(LakeRole role) {
        return viewer -> {
            Location target = isle.cast().whereabouts(role);
            viewer.closeInventory();
            isle.compass().guide(viewer, role.display() + " §7(" + role.title() + ")", target);
        };
    }

    private String waterName(String id) {
        Waters.Water water = isle.waters().byId(id);
        return water == null ? id : water.name();
    }

    // ------------------------------------------------------------------ Brannoc's pier gates

    /** Every water with its level and its gate: open, ready to open (walk up to it) or still shut. */
    public void openGates(Player player) {
        Holder holder = new Holder();
        boolean german = AetherServices.german(player);
        Inventory inventory = create(holder, 54, t(player, "§8Pier Gates §7· Brannoc", "§8Stegtore §7· Brannoc"));
        int level = FishingSkills.level(player);
        List<FishGates.Lock> locks = new ArrayList<>(isle.gates().all());
        locks.sort((a, b) -> a.level() != b.level() ? Integer.compare(a.level(), b.level()) : a.water().compareTo(b.water()));
        int open = 0;
        for (FishGates.Lock lock : locks) {
            if (isle.gates().open(player, lock.water())) {
                open++;
            }
        }
        set(holder, 4, Material.OAK_FENCE_GATE, t(player, "§6The Pier Gates", "§6Die Stegtore"), lines(
                t(player, "§7The harbour basin is open to everyone.", "§7Das Hafenbecken ist für alle offen."),
                t(player, "§7Every other water has a gate on its pier", "§7Jedes andere Gewässer hat ein Tor auf seinem"),
                t(player, "§7or path. It opens at a Fishing level:", "§7Steg oder Weg. Es öffnet bei einem Fishing-Level:"),
                t(player, "§7walk up to it and it swings open for you.", "§7geh hin, und es schwingt für dich auf."),
                t(player, "§7Until then nothing bites there for you.", "§7Bis dahin beißt dort nichts für dich."),
                "",
                t(player, "§7Your Fishing level: §f", "§7Dein Fishing-Level: §f") + level,
                t(player, "§7Waters open: §f", "§7Offene Gewässer: §f") + open + "§7/§f" + locks.size()
        ), null);
        for (int i = 0; i < locks.size() && i < GATE_SLOTS.length; i++) {
            FishGates.Lock lock = locks.get(i);
            Waters.Water water = isle.waters().byId(lock.water());
            String name = water == null ? lock.water() : water.colored();
            boolean isOpen = isle.gates().open(player, lock.water());
            boolean ready = !isOpen && level >= lock.level();
            List<String> lore = new ArrayList<>();
            lore.add(lock.level() <= 0 ? t(player, "§7Open from the first cast.", "§7Offen ab dem ersten Wurf.")
                    : "§7Fishing §f" + lock.level() + (lock.gated() ? t(player, " §8· §7gate on its pier", " §8· §7Tor am Steg") : ""));
            lore.add(isOpen ? t(player, "§aOpen for you.", "§aFür dich offen.")
                    : ready ? t(player, "§eReady: walk up to the gate.", "§eBereit: geh zum Tor.")
                    : t(player, "§cShut §8· §7Fishing ", "§cZu §8· §7Fishing ") + level + "/" + lock.level());
            if (water != null) {
                List<String> fish = new ArrayList<>();
                for (Species species : Species.values()) {
                    if (species.home(water) > 0.0d && species.rarity() != Species.Rarity.COMMON) {
                        AnglerProfiles.Entry entry = isle.profiles().of(player).entry(species);
                        fish.add(entry != null && entry.count() > 0 ? species.colored() : "§8???");
                    }
                }
                if (!fish.isEmpty()) {
                    lore.add("");
                    lore.add(t(player, "§7Lives here:", "§7Lebt hier:"));
                    for (String f : fish) {
                        lore.add(" §8· " + f);
                    }
                }
            }
            lore.add("");
            lore.add(isOpen ? t(player, "§eClick §7to be pointed at the water.", "§eKlick §7und der Pfeil zeigt zum Wasser.")
                    : t(player, "§eClick §7to be pointed at the gate.", "§eKlick §7und der Pfeil zeigt zum Tor."));
            Material icon = isOpen ? Material.LILY_PAD : ready ? Material.OAK_FENCE_GATE : Material.IRON_BARS;
            ItemStack item = set(holder, GATE_SLOTS[i], icon, name, lore, (viewer, click) -> {
                Location at = isOpen ? (water == null ? null : water.center(viewer.getWorld()))
                        : isle.gates().spot("gate_" + lock.water());
                if (at == null && water != null) {
                    at = water.center(viewer.getWorld());
                }
                if (at != null) {
                    viewer.closeInventory();
                    isle.compass().guide(viewer, (isOpen ? "" : t(viewer, "§6Gate · ", "§6Tor · ")) + (water == null ? lock.water() : water.colored()), at);
                }
            });
            if (ready) {
                glow(item);
                inventory.setItem(GATE_SLOTS[i], item);
            }
        }
        set(holder, 49, Material.BARRIER, t(player, "§cClose", "§cSchließen"), List.of(), (viewer, click) -> viewer.closeInventory());
        ChromePage.open(player, inventory, ChromePage.Theme.FISH);
    }

    // ------------------------------------------------------------------ Hesk's Smoke House

    /** The two deliveries of the strand (cod from Fishing 10, a trophy from 20) and what the smoke house is. */
    public void openSmoke(Player player) {
        Holder holder = new Holder();
        Inventory inventory = create(holder, 27, t(player, "§8Smoke House §7· Hesk", "§8Räucherei §7· Hesk"));
        FishStrand strand = isle.strand();
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        int level = FishingSkills.level(player);

        int need = strand.wanted("cod");
        int codLevel = strand.wanted("cod_level");
        int have = strand.count(player, "cod_carried");
        boolean codDone = profile.did(FishStrand.COD);
        List<String> cod = new ArrayList<>();
        cod.add(t(player, "§7My racks want §f", "§7Meine Gestelle wollen §f") + need + " Compressed Cod§7.");
        cod.add(t(player, "§7128 cod make one in the Recipe Book.", "§7128 Kabeljau ergeben einen im Rezeptbuch."));
        cod.add("");
        if (codDone) {
            cod.add(t(player, "§a✔ Delivered.", "§a✔ Geliefert."));
        } else if (level < codLevel) {
            cod.add(t(player, "§cFrom Fishing ", "§cAb Fishing ") + codLevel + " §8(" + level + "/" + codLevel + ")");
        } else if (!profile.did(FishStrand.REEDS)) {
            cod.add(t(player, "§7First: the reeds (Brannoc's first gate).", "§7Zuerst: das Schilf (Brannocs erstes Tor)."));
        } else {
            cod.add(t(player, "§7You carry: §f", "§7Du trägst: §f") + have + "§7/§f" + need);
            cod.add(have >= need ? t(player, "§eClick §7to hand them in.", "§eKlick §7zum Abgeben.") : "");
        }
        boolean codReady = !codDone && strand.pending(player, FishStrand.COD) && have >= need;
        ItemStack codItem = set(holder, 11, Material.DRIED_KELP_BLOCK, t(player, "§eCompressed Cod", "§eCompressed Cod"), cod,
                codReady ? (viewer, click) -> {
                    viewer.closeInventory();
                    isle.strand().onClick(viewer, LakeRole.SMOKER);
                } : null);
        if (codReady) {
            glow(codItem);
            inventory.setItem(11, codItem);
        }

        set(holder, 13, Material.CAMPFIRE, t(player, "§6The Smoke House", "§6Die Räucherei"), lines(
                t(player, "§7Hesk smokes what the lake gives: cod by", "§7Hesk räuchert, was der See hergibt: Kabeljau"),
                t(player, "§7the rack, and one fish for the wall over", "§7gestellweise, und einen Fisch für die Wand"),
                t(player, "§7his door. He pays in coins and Fishing XP.", "§7über seiner Tür. Er zahlt Münzen und Fishing-XP."),
                "",
                t(player, "§7The way out across the lake goes", "§7Der Weg über den See hinaus führt"),
                t(player, "§7through his two jobs.", "§7über seine zwei Aufträge.")
        ), null);

        int trophyLevel = strand.wanted("trophy_level");
        int trophies = strand.count(player, "trophies_carried");
        boolean trophyDone = profile.did(FishStrand.TROPHY);
        List<String> trophy = new ArrayList<>();
        trophy.add(t(player, "§7One Trophy Fish for the wall.", "§7Ein Trophy Fish für die Wand."));
        trophy.add(t(player, "§7Heavy fish and every rare one come home", "§7Schwere Fische und jeder seltene kommen"));
        trophy.add(t(player, "§7as a trophy.", "§7als Trophäe heim."));
        trophy.add("");
        if (trophyDone) {
            trophy.add(t(player, "§a✔ On the wall.", "§a✔ Hängt an der Wand."));
        } else if (level < trophyLevel) {
            trophy.add(t(player, "§cFrom Fishing ", "§cAb Fishing ") + trophyLevel + " §8(" + level + "/" + trophyLevel + ")");
        } else if (!profile.did(FishStrand.DEEP)) {
            trophy.add(t(player, "§7First: the Deep (Brannoc's gate to it).", "§7Zuerst: die Tiefe (Brannocs Tor dorthin)."));
        } else {
            trophy.add(t(player, "§7You carry: §6", "§7Du trägst: §6") + trophies);
            trophy.add(trophies > 0 ? t(player, "§eClick §7to hand one in.", "§eKlick §7zum Abgeben.") : "");
        }
        boolean trophyReady = !trophyDone && strand.pending(player, FishStrand.TROPHY) && trophies > 0
                && !strand.pending(player, FishStrand.COD);
        ItemStack trophyItem = set(holder, 15, Material.GOLD_INGOT, t(player, "§6A Trophy Fish", "§6Ein Trophy Fish"), trophy,
                trophyReady ? (viewer, click) -> {
                    viewer.closeInventory();
                    isle.strand().onClick(viewer, LakeRole.SMOKER);
                } : null);
        if (trophyReady) {
            glow(trophyItem);
            inventory.setItem(15, trophyItem);
        }
        set(holder, 22, Material.BARRIER, t(player, "§cClose", "§cSchließen"), List.of(), (viewer, click) -> viewer.closeInventory());
        ChromePage.open(player, inventory, ChromePage.Theme.FISH);
    }

    // ------------------------------------------------------------------ Bait Shack

    public void openBait(Player player) {
        Holder holder = new Holder();
        boolean german = AetherServices.german(player);
        Inventory inventory = create(holder, 45, t(player, "§8Bait Shack §7· Tilly", "§8Köderhütte §7· Tilly"));
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        set(holder, 4, Material.COMPOSTER, t(player, "§eThe Bait Shack", "§eDie Köderhütte"), lines(
                t(player, "§7Tilly turns what the lake gave you into", "§7Tilly macht aus dem, was der See dir gab,"),
                t(player, "§7bait that changes what bites.", "§7Köder, die ändern, was beißt."),
                t(player, "§7One bait on the hook at a time; a fish", "§7Ein Köder am Haken; ein Fisch, der"),
                t(player, "§7that takes it eats one charge, even if", "§7anbeißt, frisst eine Ladung, auch wenn"),
                t(player, "§7it gets away.", "§7er entkommt."),
                "",
                t(player, "§eLeft §7make a batch  §eRight §7put it on the hook", "§eLinks §7eine Ladung machen  §eRechts §7an den Haken")
        ), null);
        Bait[] baits = Bait.values();
        for (int i = 0; i < baits.length && i < BAIT_SLOTS.length; i++) {
            Bait bait = baits[i];
            List<String> lore = new ArrayList<>();
            lore.add(t(player, "§8Recipe (makes ", "§8Rezept (ergibt ") + bait.charges() + "):");
            bait.plain().forEach((material, amount) -> {
                int have = BaitShack.countPlain(player.getInventory(), material);
                lore.add((have >= amount ? "§a✔ " : "§c✘ ") + "§f" + amount + " " + BaitShack.plainName(material, german) + " §8(" + have + ")");
            });
            bait.custom().forEach((id, amount) -> {
                int have = BaitShack.countCustom(player.getInventory(), id);
                lore.add((have >= amount ? "§a✔ " : "§c✘ ") + "§f" + amount + " " + BaitShack.customName(id) + " §8(" + have + ")");
            });
            if (bait.coins() > 0L) {
                boolean rich = FishingSkills.balance(player) >= bait.coins();
                lore.add((rich ? "§a✔ " : "§c✘ ") + "§6" + LakeText.coins(bait.coins()) + t(player, " coins", " Münzen"));
            }
            lore.add("");
            lore.addAll(bait.effect(german));
            lore.add("");
            int charges = profile.charges(bait);
            lore.add(t(player, "§7In your tin: §f", "§7In deiner Dose: §f") + charges
                    + (profile.activeBait() == bait ? t(player, " §a(on the hook)", " §a(am Haken)") : ""));
            boolean can = isle.bait().missing(player, bait).isEmpty();
            lore.add(can ? t(player, "§aLeft-click to make!", "§aLinksklick zum Machen!") : t(player, "§8Missing ingredients.", "§8Zutaten fehlen."));
            if (charges > 0 && profile.activeBait() != bait) {
                lore.add(t(player, "§eRight-click §7to put it on the hook.", "§eRechtsklick §7und er kommt an den Haken."));
            }
            ItemStack icon = set(holder, BAIT_SLOTS[i], bait.icon(), "§e" + bait.display(), lore, (viewer, click) -> {
                if (click.isRightClick()) {
                    isle.bait().use(viewer, bait);
                } else {
                    isle.bait().make(viewer, bait);
                }
                openBait(viewer);
            });
            if (can || profile.activeBait() == bait) {
                glow(icon);
                inventory.setItem(BAIT_SLOTS[i], icon);
            }
        }
        set(holder, 29, Material.BUCKET, t(player, "§7No Bait", "§7Kein Köder"), lines(
                t(player, "§7Fish plain. Saves your charges", "§7Ohne Köder angeln. Spart deine Ladungen"),
                t(player, "§7for when they count.", "§7für den Moment, in dem sie zählen."),
                "",
                profile.activeBait() == null ? t(player, "§a(fishing without bait)", "§a(du angelst ohne Köder)")
                        : t(player, "§eClick §7to take the bait off.", "§eKlick §7nimmt den Köder ab.")
        ), (viewer, click) -> {
            isle.bait().use(viewer, null);
            openBait(viewer);
        });
        List<String> tin = new ArrayList<>();
        for (Bait bait : Bait.values()) {
            int charges = profile.charges(bait);
            if (charges > 0) {
                tin.add("§f" + bait.display() + " §8· §f" + charges);
            }
        }
        if (tin.isEmpty()) {
            tin.add(t(player, "§8Empty.", "§8Leer."));
        }
        tin.add("");
        tin.add(t(player, "§8Max ", "§8Höchstens ") + BaitShack.MAX_CHARGES + t(player, " of each.", " von jedem."));
        set(holder, 33, Material.CHEST, t(player, "§eYour Tin", "§eDeine Dose"), tin, null);
        set(holder, 40, Material.BARRIER, t(player, "§cClose", "§cSchließen"), List.of(), (viewer, click) -> viewer.closeInventory());
        ChromePage.open(player, inventory, ChromePage.Theme.FISH);
    }

    // ------------------------------------------------------------------ Trophy House

    /** Odile: the Angler's Log one click away, trophies sold by weight, the isle's records. */
    public void openTrophyHouse(Player player) {
        Holder holder = new Holder();
        Inventory inventory = create(holder, 36, t(player, "§8Trophy House §7· Odile", "§8Trophäenhaus §7· Odile"));
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        int points = isle.log().points(profile);
        int rank = AnglerLog.rankFor(points);
        boolean german = AetherServices.german(player);
        set(holder, 4, Material.TROPICAL_FISH, t(player, "§dThe Trophy House", "§dDas Trophäenhaus"), lines(
                t(player, "§7Odile keeps the Angler's Log and buys", "§7Odile führt das Anglerbuch und kauft"),
                t(player, "§7trophy fish by weight. The heaviest of", "§7Trophäenfische nach Gewicht. Die schwersten"),
                t(player, "§7every species hang on her wall.", "§7jeder Art hängen an ihrer Wand.")
        ), null);
        set(holder, 20, Material.WRITABLE_BOOK, t(player, "§9The Angler's Log", "§9Das Anglerbuch"), lines(
                t(player, "§7Species: §f", "§7Arten: §f") + profile.speciesCount() + "§7/§f" + Species.values().length,
                t(player, "§7Points: §f", "§7Punkte: §f") + points + "§7/§f" + AnglerLog.maxPoints(),
                t(player, "§7Rank: §f", "§7Rang: §f") + LakeText.roman(rank) + " " + AnglerLog.coloredTitle(rank, german),
                "",
                t(player, "§eClick §7to open it.", "§eKlick §7zum Aufschlagen.")
        ), (viewer, click) -> openLog(viewer, 0));
        long value = 0L;
        int count = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            long each = isle.trophies().valueOf(stack);
            if (each > 0L) {
                value += each;
                count += stack.getAmount();
            }
        }
        long total = Trophies.withTrophyPay(player, value);
        boolean trophyPay = total > value;
        int carried = count;
        set(holder, 22, Material.GOLD_INGOT, t(player, "§6Sell Trophies", "§6Trophäen verkaufen"), lines(
                t(player, "§7Odile pays by weight.", "§7Odile zahlt nach Gewicht."),
                t(player, "§8Keep one for Hesk's wall (Fishing 20).", "§8Behalt einen für Hesks Wand (Fishing 20)."),
                "",
                carried == 0 ? t(player, "§8You carry no trophies.", "§8Du trägst keine Trophäen.")
                        : t(player, "§7You carry §f", "§7Du trägst §f") + carried + " §7→ §6" + LakeText.coins(total) + t(player, " coins", " Münzen")
                        + (trophyPay ? " §8(Trophy Pay)" : ""),
                "",
                carried == 0 ? "" : t(player, "§eClick to sell them all.", "§eKlick verkauft alle.")
        ), carried == 0 ? null : (viewer, click) -> {
            long[] sold = isle.trophies().sellAll(viewer);
            if (sold[0] > 0L) {
                FishingSkills.coins(viewer, sold[1]);
                isle.cast().say(viewer, LakeRole.TAXIDERMIST, t(viewer,
                        "That's §6" + LakeText.coins(sold[1]) + " coins §ffor " + sold[0] + " trophy fish. They'll look lovely on the wall.",
                        "Das sind §6" + LakeText.coins(sold[1]) + " Münzen §ffür " + sold[0] + " Trophäenfische. Die machen sich gut an der Wand."));
                viewer.playSound(viewer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.8f, 1.2f);
            }
            openTrophyHouse(viewer);
        });
        set(holder, 24, Material.GOLD_BLOCK, t(player, "§6Isle Records", "§6Insel-Rekorde"), recordLines(player), null);
        set(holder, 31, Material.BARRIER, t(player, "§cClose", "§cSchließen"), List.of(), (viewer, click) -> viewer.closeInventory());
        ChromePage.open(player, inventory, ChromePage.Theme.FISH);
    }

    /** Old name, kept for callers: the Trophy House with the Log one click away. */
    public void openLog(Player player) {
        openLog(player, 0);
    }

    // ------------------------------------------------------------------ Lakewatcher

    public void openWatch(Player player) {
        Holder holder = new Holder();
        boolean german = AetherServices.german(player);
        Inventory inventory = create(holder, 27, t(player, "§8Old Finn §7· Lakewatcher", "§8Old Finn §7· Seewache"));
        World world = player.getWorld();
        long time = world.getTime();
        boolean night = time >= 13_000L && time <= 23_000L;
        boolean rain = world.hasStorm();
        List<String> now = new ArrayList<>();
        now.add(german ? "§7Es ist §f" + (night ? "Nacht" : "Tag") + (rain ? " §7und es §fregnet" : "") + "§7."
                : "§7It's §f" + (night ? "night" : "day") + (rain ? " §7and §fraining" : "") + "§7.");
        now.add("");
        if (night) {
            now.add(t(player, "§aLantern Eels §7are up in the cove and Bellwater,", "§aLantern Eels §7sind in der Bucht und in Bellwater unterwegs,"));
            now.add(t(player, "§aOld Whiskers §7is prowling the South Deep.", "§aOld Whiskers §7streift durch South Deep."));
        } else {
            now.add(t(player, "§aGlasswing Dace §7flash in Mirror Reach,", "§aGlasswing Dace §7blitzen in Mirror Reach,"));
            now.add(t(player, "§aBluegills §7are showing off.", "§aBluegills §7geben an."));
        }
        if (rain) {
            now.add(t(player, "§9Cloudscale Char §7rise in the Skyfall Tarns.", "§9Cloudscale Char §7steigen in den Skyfall Tarns."));
            if (night) {
                now.add(t(player, "§6…and something pale is swimming in the Eye.", "§6…und etwas Blasses schwimmt im Auge."));
            }
        }
        set(holder, 4, Material.SPYGLASS, t(player, "§3What's biting", "§3Was gerade beißt"), now, null);
        Shoals.Spot shoal = isle.shoals().current();
        set(holder, 11, Material.PRISMARINE_CRYSTALS, t(player, "§b≋ The Shoal", "§b≋ Der Schwarm"), lines(
                isle.shoals().statusLine(german),
                "",
                t(player, "§7Look for boiling water and leaping fish.", "§7Achte auf kochendes Wasser und springende Fische."),
                t(player, "§7Cast within a few blocks of it: bites in", "§7Wirf ein paar Blöcke daneben: Bisse in"),
                t(player, "§7half the time, rare fish crowd in.", "§7halber Zeit, seltene Fische drängen sich."),
                "",
                shoal == null ? t(player, "§8Nothing boiling right now.", "§8Gerade kocht nichts.")
                        : t(player, "§eClick §7and I'll point you.", "§eKlick §7und ich zeig dir den Weg.")
        ), shoal == null ? null : (viewer, click) -> {
            viewer.closeInventory();
            Shoals.Spot current = isle.shoals().current();
            if (current != null) {
                isle.compass().guide(viewer, t(viewer, "the shoal", "der Schwarm") + " §7(" + isle.shoals().waterName() + ")", current.at());
            }
        });
        set(holder, 13, Material.BELL, t(player, "§eWhat's next", "§eWas als Nächstes kommt"), lines(
                isle.events().statusLine(german),
                "",
                t(player, "§fSilver Run §7· bites ×3, one miss forgiven.", "§fSilver Run §7· Bisse ×3, ein Fehler verziehen."),
                t(player, "§5The Eldermaw §7· the whole lake hauls it in.", "§5The Eldermaw §7· der ganze See zieht ihn raus."),
                t(player, "§7Events only come while someone is fishing", "§7Ereignisse kommen nur, wenn jemand auf"),
                t(player, "§7on Skywater. The bells ring before.", "§7Skywater angelt. Vorher läuten die Glocken.")
        ), null);
        set(holder, 15, Material.HEART_OF_THE_SEA, "§5The Eldermaw", lines(
                t(player, "§7It circles the big lake.", "§7Er kreist im großen See."),
                t(player, "§7Every fish anyone lands on the isle", "§7Jeder Fisch, den jemand auf der Insel"),
                t(player, "§7is a heave on its line:", "§7fängt, ist ein Zug an seiner Leine:"),
                t(player, "§8• §fperfect reel ×2 §8· §fBoiling streak +1", "§8• §fperfekter Zug ×2 §8· §fkochende Serie +1"),
                t(player, "§8• §ffishing its own water +1", "§8• §fin seinem eigenen Wasser +1"),
                "",
                t(player, "§7Haul it up before it dives: everyone", "§7Hol ihn hoch, bevor er abtaucht: jeder,"),
                t(player, "§7who pulled gets paid; the strongest arm", "§7der gezogen hat, wird bezahlt; der stärkste"),
                t(player, "§7keeps an §5Eldermaw Scale§7.", "§7Arm behält eine §5Eldermaw Scale§7.")
        ), null);
        set(holder, 22, Material.BARRIER, t(player, "§cClose", "§cSchließen"), List.of(), (viewer, click) -> viewer.closeInventory());
        ChromePage.open(player, inventory, ChromePage.Theme.FISH);
    }

    // ------------------------------------------------------------------ plumbing

    private static Inventory create(Holder holder, int size, String title) {
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.inventory = inventory;
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            pane.setItemMeta(meta);
        }
        for (int slot = 0; slot < size; slot++) {
            inventory.setItem(slot, pane);
        }
        return inventory;
    }

    private static ItemStack set(Holder holder, int slot, Material material, String name, List<String> lore,
                                 BiConsumer<Player, ClickType> action) {
        ItemStack item = tile(material, name, lore);
        holder.inventory.setItem(slot, item);
        if (action != null) {
            holder.actions.put(slot, action);
        }
        return item;
    }

    private static ItemStack tile(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material == null || material.isAir() ? Material.PAPER : material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            List<String> clean = new ArrayList<>();
            for (String line : lore) {
                if (line != null) {
                    clean.add(line);
                }
            }
            meta.setLore(clean);
            meta.addItemFlags(ItemFlag.values());
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack nav(int cmd, String name) {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }
        return ChromePage.icon(item, cmd);
    }

    private static void bind(Holder holder, int[] slots, Consumer<Player> action) {
        if (action == null) {
            return;
        }
        for (int slot : slots) {
            if (slot >= 0) {
                holder.actions.put(slot, (viewer, click) -> action.accept(viewer));
            }
        }
    }

    private static ItemStack head(Player player, String name, List<String> lore) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        if (item.getItemMeta() instanceof SkullMeta skull) {
            skull.setOwningPlayer(player);
            skull.setDisplayName(name);
            skull.setLore(lore);
            item.setItemMeta(skull);
        }
        return item;
    }

    private static void glow(ItemStack icon) {
        ItemMeta meta = icon.getItemMeta();
        if (meta != null) {
            meta.setEnchantmentGlintOverride(true);
            icon.setItemMeta(meta);
        }
    }

    private static List<String> lines(String... lines) {
        return Arrays.asList(lines);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        BiConsumer<Player, ClickType> action = holder.actions.get(event.getRawSlot());
        if (action == null) {
            return;
        }
        ClickType click = event.getClick();
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, SoundCategory.MASTER, 0.5f, 1.3f);
        Bukkit.getScheduler().runTask(isle.plugin(), () -> action.accept(player, click));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }
}
