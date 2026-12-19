package de.aetherion.dungeons.hub;

import de.aetherion.core.api.JournalBook;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.exile.Say;
import de.aetherion.dungeons.bridge.PartyBridge;
import de.aetherion.dungeons.data.DeepRuns;
import de.aetherion.dungeons.data.Records;
import de.aetherion.dungeons.run.Grade;
import de.aetherion.dungeons.run.RunManager;
import de.aetherion.dungeons.run.mob.FloorSpec;
import de.aetherion.dungeons.ui.Leaf;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * The Keeper's ledger and the Scribe's records as leaves of the journal: the floors (locked, open, cleared, or
 * plainly "not dug out yet" while a floor has no rooms), the reader's best, the party, and the start.
 */
final class Ledger {

    /** The Deep is planned down to this floor: the ones not there yet stand in the ledger as coming soon. */
    static final int COMING_UP_TO = 5;
    /** Their row: the last of the page, with the row above it left free. */
    static final int SOON_ROW = JournalBook.ROWS - 1;

    private final RunManager manager;
    private final BiConsumer<Player, Integer> start;

    Ledger(RunManager manager, BiConsumer<Player, Integer> start) {
        this.manager = manager;
        this.start = start;
    }

    void keeper(Player player) {
        boolean german = Say.german(player);
        JournalBook book = JournalBook.of(JournalPage.Chapter.ATLAS, german ? "Die Tiefe · Hauptbuch" : "The Deep · Ledger");
        Leaf leaf = new Leaf();
        int row = 0;
        int last = manager.table.floors().keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
        int rows = last < COMING_UP_TO ? SOON_ROW - 1 : JournalBook.ROWS;
        for (FloorSpec spec : manager.table.floors().values()) {
            if (row >= rows) {
                break;
            }
            int floor = spec.floor();
            DeepRuns.Entry entry = manager.runs.entry(player.getUniqueId(), floor);
            boolean dug = manager.hasPool(floor);
            boolean open = manager.runs.open(player.getUniqueId(), floor);
            boolean cleared = entry != null && entry.clears() > 0;
            List<String> lore = new ArrayList<>();
            JournalPage.Ink ink;
            Material icon;
            if (!dug) {
                lore.add(german ? "§7Noch nicht freigelegt: hier gibt es noch keine Räume." 
                        : "§7Not dug out yet: this floor has no rooms so far.");
                ink = JournalPage.Ink.FADED;
                icon = Material.COBBLED_DEEPSLATE;
            } else if (!open) {
                lore.add((german ? "§7Verschlossen. Bezwinge zuerst Ebene " : "§7Locked. Clear Floor ") + (floor - 1)
                        + (german ? "." : " first."));
                ink = JournalPage.Ink.FADED;
                icon = Material.IRON_BARS;
            } else {
                lore.add(cleared ? (german ? "§7Bezwungen: §f" : "§7Cleared: §f") + entry.clears() + "x"
                        : german ? "§7Offen." : "§7Open.");
                if (cleared) {
                    lore.add((german ? "§7Beste Zeit: §f" : "§7Best time: §f") + Grade.clock(entry.bestSeconds())
                            + (entry.bestGrade() == null ? "" : (german ? "  §7Wertung: §f" : "  §7Grade: §f")
                            + entry.bestGrade().name()));
                }
                lore.add("§8" + Say.t(player, spec.gearEn(), spec.gearDe()));
                lore.add("");
                lore.add(german ? "§eKlick §7mit deiner Gruppe hinabsteigen" : "§eClick §7to descend with your party");
                ink = cleared ? JournalPage.Ink.AMBER : JournalPage.Ink.INK;
                icon = cleared ? Material.LANTERN : Material.DEEPSLATE_BRICKS;
            }
            String title = (german ? "Ebene " : "Floor ") + floor + " · " + manager.table.say(player, spec.name());
            int[] slots = book.line(row++, false, Leaf.icon(icon, "§f" + title, lore), title, ink);
            if (dug && open) {
                leaf.bind(slots, clicker -> {
                    clicker.closeInventory();
                    start.accept(clicker, floor);
                });
            }
        }
        // the floors still to come, on the last row of both pages with a free row above them, apart from the ones
        // that are there (Robb 2026-12-19: "dungeon 4 and 5 [...] nur da als coming soon [...] mit quasi 1 zeile
        // platz dazwischen. das sie wirklich clean, getrennt sind")
        int soonSide = 0;
        for (int floor = last + 1; floor <= COMING_UP_TO && soonSide < 2; floor++, soonSide++) {
            String title = (german ? "Ebene " : "Floor ") + floor + " · " + (german ? "Demnächst" : "Coming soon");
            book.line(SOON_ROW, soonSide == 1, Leaf.icon(Material.CHAIN, "§7" + title,
                    List.of(german ? "§7Wird noch freigelegt." : "§7Still being dug out.")), title,
                    JournalPage.Ink.FADED);
        }
        int partyRows = rows;
        List<Player> members = PartyBridge.onlineMembers(player);
        int side = 0;
        for (Player member : members) {
            if (side >= partyRows) {
                break;
            }
            if (side == partyRows - 1 && members.size() > partyRows) {
                int more = members.size() - side;
                String line = "+" + more + (german ? " weitere" : " more");
                book.line(side++, true, Leaf.icon(Material.PLAYER_HEAD, "§f" + line,
                        List.of(german ? "§7In deiner Gruppe" : "§7In your party")), line, JournalPage.Ink.INK);
                break;
            }
            boolean leader = PartyBridge.inParty(member) && PartyBridge.isLeader(member);
            String line = member.getName() + (leader ? (german ? " · führt" : " · leads") : "");
            book.line(side++, true, Leaf.icon(Material.PLAYER_HEAD, "§f" + member.getName(),
                    List.of(german ? "§7In deiner Gruppe" : "§7In your party")), line, JournalPage.Ink.INK);
        }
        leaf.open(player, book);
    }

    void scribe(Player player) {
        boolean german = Say.german(player);
        JournalBook book = JournalBook.of(JournalPage.Chapter.ATLAS, german ? "Die Tiefe · Chronik" : "The Deep · Records");
        Leaf leaf = new Leaf();
        int row = 0;
        for (FloorSpec spec : manager.table.floors().values()) {
            if (row >= JournalBook.ROWS) {
                break;
            }
            int floor = spec.floor();
            DeepRuns.Entry entry = manager.runs.entry(player.getUniqueId(), floor);
            String name = manager.table.say(player, spec.name());
            String mine = entry == null || entry.clears() <= 0 ? (german ? "noch nicht bezwungen" : "not cleared yet")
                    : Grade.clock(entry.bestSeconds()) + (entry.bestGrade() == null ? "" : " · " + entry.bestGrade().name())
                    + " · " + entry.clears() + "x";
            book.line(row, false, Leaf.icon(Material.WRITABLE_BOOK, "§f" + name, List.of("§7" + mine)),
                    (german ? "Du: " : "You: ") + mine, JournalPage.Ink.INK);
            List<Records.Row> top = manager.records.top(floor, 1);
            String best = top.isEmpty() ? (german ? "noch niemand" : "nobody yet")
                    : Grade.clock(top.get(0).seconds()) + " · " + String.join(", ", top.get(0).names());
            book.line(row, true, Leaf.icon(Material.GOLD_NUGGET, "§f" + name, List.of("§7" + best)),
                    (german ? "Rekord: " : "Record: ") + best, JournalPage.Ink.AMBER);
            row++;
        }
        leaf.open(player, book);
    }
}
