package de.aetherion.items.util;

import de.aetherion.core.api.BookPage;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.JournalText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManagerChromeTest {

    @AfterEach
    void journalOff() {
        JournalText.setEnabled(false);
    }

    @Test
    void journalOffKeepsTheOldOverlay() {
        JournalText.setEnabled(false);
        for (ManagerChrome.Page page : ManagerChrome.Page.values()) {
            String text = plain(ManagerChrome.title(page));
            assertEquals(2, text.length(), page.name());
            assertEquals('', text.charAt(0), page.name());
        }
    }

    @Test
    void everyLayoutHasOneWordPerRow() {
        for (ManagerChrome.Page page : ManagerChrome.Page.values()) {
            assertTrue(page.rows() >= 1 && page.rows() <= 6, page.name());
        }
    }

    @Test
    void journalOnDrawsKitGlyphsAndTheWay() {
        JournalText.setEnabled(true);
        for (ManagerChrome.Page page : ManagerChrome.Page.values()) {
            Component title = ManagerChrome.title(page);
            StringBuilder art = new StringBuilder();
            List<String> way = new ArrayList<>();
            pieces(title, null, art, way);
            String text = art.toString();
            assertTrue(text.indexOf((char) (0xE450 + page.rows())) >= 0, page.name() + " has its leaf");
            for (char c : text.toCharArray()) {
                assertTrue(c >= 0xE100 && c <= 0xE5FF || c >= 0xE980 && c <= 0xE998,
                        page.name() + " " + Integer.toHexString(c));
            }
            // the way on the strip under the paper: from the chapter's spread down to the page, the page's name last
            String[] label = page.label().split(" · ");
            assertTrue(way.size() == 2, page.name() + " " + way);
            assertEquals(label[label.length - 1], way.get(1), page.name());
            assertTrue(way.get(0).endsWith(" › "), page.name() + " " + way);
            // a way too long for the strip loses its first pages (".. › Auction House › List item")
            if (!way.get(0).startsWith("..")) {
                assertTrue(List.of("Character", "Journey", "Workshop").contains(way.get(0).split(" › ")[0]),
                        page.name() + " starts at a chapter with a ribbon: " + way);
            }
        }
    }

    /** The glyphs of the default font into {@code art}, the words of the way's font into {@code way}. */
    private static void pieces(Component node, net.kyori.adventure.key.Key fontAbove, StringBuilder art,
                               List<String> way) {
        net.kyori.adventure.key.Key font = node.font() != null ? node.font() : fontAbove;
        if (node instanceof TextComponent text && !text.content().isEmpty()) {
            if (font == null) {
                art.append(text.content());
            } else if (font.value().startsWith("jrn_crumb_")) {
                way.add(text.content());
            }
        }
        for (Component child : node.children()) {
            pieces(child, font, art, way);
        }
    }

    private static final List<BookPage.Caption> SHOP_CAPTIONS = List.of(
            new BookPage.Caption(4, "1,250", BookPage.State.OPEN),
            new BookPage.Caption(19, "Boosts", BookPage.State.OPEN),
            new BookPage.Caption(22, "Materials", BookPage.State.OPEN),
            new BookPage.Caption(25, "Exclusive", BookPage.State.LOCKED));

    /** A page as its menu titles it: the captions and the way a real one has. */
    private static Component real(ManagerChrome.Page page) {
        return switch (page) {
            case CODEX -> ManagerChrome.title(page, List.of(
                    new BookPage.Caption(19, "Lv 12", BookPage.State.OPEN),
                    new BookPage.Caption(21, "Lv 3", BookPage.State.NEXT),
                    new BookPage.Caption(23, "3/9", BookPage.State.OPEN),
                    new BookPage.Caption(25, "4 Perks", BookPage.State.OPEN),
                    new BookPage.Caption(38, "II", BookPage.State.OPEN),
                    new BookPage.Caption(39, "IV", BookPage.State.OPEN),
                    new BookPage.Caption(40, "I", BookPage.State.OPEN),
                    new BookPage.Caption(44, "3 ready", BookPage.State.NEXT)));
            case STATS -> ManagerChrome.title(page, List.of(
                    new BookPage.Caption(0, "1,240", BookPage.State.OPEN),
                    new BookPage.Caption(2, "380", BookPage.State.OPEN),
                    new BookPage.Caption(4, "12%", BookPage.State.OPEN),
                    new BookPage.Caption(6, "150%", BookPage.State.OPEN),
                    new BookPage.Caption(8, "+40", BookPage.State.NEXT)));
            case SHOP -> ManagerChrome.title(page, SHOP_CAPTIONS);
            case MARKET_LIST -> ManagerChrome.title(page, null, "Bazaar · List item");
            case RECIPES -> ManagerChrome.title(page, null, "Recipes · Weapons");
            case RECIPES_SHELVES -> ManagerChrome.title(page, null, "Recipes · Armor · Mining", 2);
            case RECIPES_CRAFT -> ManagerChrome.title(page, null, "Recipes · Weapons · Stormcaller Greatblade");
            case COLLECTION_ENTRY -> ManagerChrome.title(page, null, "Codex · Collection · Oak Log");
            case BESTIARY_ENTRY -> ManagerChrome.title(page, null, "Codex · Bestiary · Hollow Stalker of the Deep");
            case STORAGE -> ManagerChrome.title(page, null, "Storage · Page 2");
            default -> ManagerChrome.title(page);
        };
    }

    /**
     * Writes every page as JSON for tools/render_title.py and the client probe when -Djournal.samples=<file> is
     * set: as its menu titles it, in English and as a German reader gets it.
     */
    @Test
    void samples() throws IOException {
        String out = System.getProperty("journal.samples");
        if (out == null) {
            return;
        }
        JournalText.setEnabled(true);
        de.aetherion.core.api.PageMotion.Table table = de.aetherion.items.menu.JournalArt.pageMotion();
        List<String> lines = new ArrayList<>();
        for (ManagerChrome.Page page : ManagerChrome.Page.values()) {
            Component title = real(page);
            String head = page.name().toLowerCase() + "%s " + page.rows() + " " + page.layoutPicture() + "\t";
            // as it goes out to a window that already shows it: nothing moves, everything in page colours
            lines.add(String.format(head, "") + GsonComponentSerializer.gson().serialize(
                    de.aetherion.core.api.PageMotion.preview(title, title, 0, table)));
            lines.add(String.format(head, "_de") + GsonComponentSerializer.gson().serialize(
                    de.aetherion.core.api.PageMotion.preview(title, title, 0, table,
                            de.aetherion.items.menu.JournalArt::german)));
        }
        // pages other plugins lay out with JournalPage (Hub: Atlas > Teleports; AetherMobs: Aetherlex, a pet's page),
        // drawn here the way SpawnMenu and PetMenu draw them
        String teleports = "B....B... B....B... B....B... B....B... B....B... B...S....";
        JournalPage.Leaf places = JournalPage.leaf(JournalPage.Chapter.ATLAS, 6, "Atlas · Teleports").layout(teleports)
                .pick(9)
                .line(0, false, "Origin", JournalPage.Ink.INK).line(1, false, "Lullvane Capital", JournalPage.Ink.AMBER)
                .line(2, false, "Grove", JournalPage.Ink.INK).line(3, false, "Mine Isle", JournalPage.Ink.INK)
                .line(0, true, "Exile", JournalPage.Ink.INK).line(1, true, "Harbour", JournalPage.Ink.FADED)
                .line(2, true, "Fishing Pier", JournalPage.Ink.FADED);
        java.util.Map<Integer, de.aetherion.core.api.ChromePage.Mark> lexicon = de.aetherion.core.api.ChromePage.block(
                de.aetherion.core.api.ChromePage.block(new java.util.HashMap<>(), 0, 44,
                        de.aetherion.core.api.ChromePage.Mark.POCKET), 45, 53, de.aetherion.core.api.ChromePage.Mark.BUTTON);
        JournalPage.Leaf aetherlex = JournalPage.leaf(de.aetherion.core.api.ChromePage.Theme.PETS, 6,
                JournalPage.Chapter.CHARACTER, "Pets · Aetherlex · Depths").order(1);
        lexicon.forEach(aetherlex::mark);
        JournalPage.Leaf pet = JournalPage.leaf(de.aetherion.core.api.ChromePage.Theme.PETS, 6,
                JournalPage.Chapter.CHARACTER, "Pets · Ember Fox")
                .mark(13, de.aetherion.core.api.ChromePage.Mark.SEAL).mark(29, de.aetherion.core.api.ChromePage.Mark.SEAL)
                .mark(33, de.aetherion.core.api.ChromePage.Mark.SEAL).mark(45, de.aetherion.core.api.ChromePage.Mark.BUTTON);
        String[][] others = {
                {"teleports", teleports.replace(' ', '/')},
                {"aetherlex", "PPPPPPPPP/PPPPPPPPP/PPPPPPPPP/PPPPPPPPP/PPPPPPPPP/BBBBBBBBB"},
                {"pet_details", "........./....S..../........./..S...S../........./B........"}};
        Component[] drawn = {places.title(), aetherlex.title(), pet.title()};
        for (int i = 0; i < others.length; i++) {
            String head = others[i][0] + "%s 6 " + others[i][1] + "\t";
            lines.add(String.format(head, "") + GsonComponentSerializer.gson().serialize(
                    de.aetherion.core.api.PageMotion.preview(drawn[i], drawn[i], 0, table)));
            lines.add(String.format(head, "_de") + GsonComponentSerializer.gson().serialize(
                    de.aetherion.core.api.PageMotion.preview(drawn[i], drawn[i], 0, table,
                            de.aetherion.items.menu.JournalArt::german)));
        }
        // the kit gallery (UI pass step 3): menus of the other plugins as ChromePage.open draws them since they are
        // leaves of the book, one or two per theme, from their layout picture and title
        String[][] kit = {
                {"mine_wick", "MINE", "Old Wick · The Lay of the Rock", "....S..../.PPPPPPP./.PPPPPPP./........./........./BBBBBB.B."},
                {"mine_contracts", "MINE", "Contract Office · Otto", "....S..../........./..S.S.S../........./........./B........"},
                {"trade_trader", "TRADE", "General Trader", "........./.PPPPPPP./.PPPPPPP./.PPPPPPP./........./B...S...B"},
                {"forge_heartforge", "FORGE", "Heartforge", "........./..S.S.S../B........"},
                {"guild_bank", "GUILD", "Guild Bank", "....S..../........./.S.S.S.S./........./........./B........"},
                {"island_menu", "ISLAND", "Your Island", "....S..../........./.S.S.S.S./........./.S.S.S.S./B........"},
                {"farm_orders", "FARM", "Harvest Orders", "....S..../........./..S.S.S../........./B........"},
                {"fish_harbour", "FISH", "Harbourmaster", "........./.S.S.S.S./........./B........"},
                {"forage_board", "FORAGE", "Lumber Board · Pell", "........./..S.S.S../B........"},
                {"dungeon_menu", "DUNGEON", "Dungeons", "....S..../........./.PPPPPPP./.PPPPPPP./........./B...S...."},
                {"quest_accept", "QUEST", "Miss Ledger · Open Roads", "........./..S...S../........."},
                {"storage_stash", "STORAGE", "Overflow Stash", "PPPPPPPPP/PPPPPPPPP/PPPPPPPPP/PPPPPPPPP/PPPPPPPPP/B..B.B..B"},
                {"beta_checklist", "BETA", "Beta Journal", "....S..../.PPPPPPP./.PPPPPPP./.PPPPPPP./........./B.......B"},
                {"aether_language", "AETHER", "Language", "........./..S...S../........."},
                // the main path (step 4): Back sits on the folded corner (ChromePage.backToCorner), Close is gone
                {"forge_booster_shelf", "FORGE", "Ansel's Shelf", "........./..BB.BB../..BB.BB../..BB.BB../........."},
                {"forge_booster_pick", "FORGE", "Your First Boosters", "........./.PPPP..P./PPPPPPPP./........."},
                {"aether_player_card", "AETHER", "Robb", "....S..../..BBBBBB./...B.B..."},
                {"mine_satchel", "MINE", "Specimen Satchel · 17/54", "PPPPPPPPP/PPPPPPPPP/PPPPPPPPP/PPPPPPPPP/PPPPPPPPP/B.B.B...B"},
                {"forge_core_forge", "FORGE", "Core Forge", "....S..../........./..S.S.S../...S.S.../........./B...S...."},
                {"quest_briefing", "QUEST", "Miss Ledger · Briefing", "....S..../BBBBBBBBB/........."},
                {"quest_briefing_topic", "QUEST", "Briefing · Topic", "....S..../........./B........"}};
        for (String[] menu : kit) {
            String[] rows = menu[3].split("/");
            java.util.Map<Integer, de.aetherion.core.api.ChromePage.Mark> marks = new java.util.HashMap<>();
            for (int row = 0; row < rows.length; row++) {
                for (int col = 0; col < 9; col++) {
                    switch (rows[row].charAt(col)) {
                        case 'P' -> marks.put(9 * row + col, de.aetherion.core.api.ChromePage.Mark.POCKET);
                        case 'S' -> marks.put(9 * row + col, de.aetherion.core.api.ChromePage.Mark.SEAL);
                        case 'B' -> marks.put(9 * row + col, de.aetherion.core.api.ChromePage.Mark.BUTTON);
                        default -> {
                        }
                    }
                }
            }
            Component drawnKit = de.aetherion.core.api.ChromePage.leaf(
                    de.aetherion.core.api.ChromePage.Theme.valueOf(menu[1]), rows.length, menu[2], marks, null).title();
            String head = "kit_" + menu[0] + "%s " + rows.length + " " + menu[3] + "	";
            lines.add(String.format(head, "") + GsonComponentSerializer.gson().serialize(
                    de.aetherion.core.api.PageMotion.preview(drawnKit, drawnKit, 0, table)));
            lines.add(String.format(head, "_de") + GsonComponentSerializer.gson().serialize(
                    de.aetherion.core.api.PageMotion.preview(drawnKit, drawnKit, 0, table,
                            de.aetherion.items.menu.JournalArt::german)));
        }
        Files.write(Path.of(out), lines, StandardCharsets.UTF_8);
    }

    private static String plain(Component component) {
        StringBuilder out = new StringBuilder();
        if (component instanceof TextComponent text) {
            out.append(text.content());
        }
        for (Component child : component.children()) {
            out.append(plain(child));
        }
        return out.toString();
    }
}
