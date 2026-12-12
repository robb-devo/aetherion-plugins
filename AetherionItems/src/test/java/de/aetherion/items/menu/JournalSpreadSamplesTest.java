package de.aetherion.items.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.JournalPage.Chapter;
import de.aetherion.core.api.JournalPage.Ink;
import de.aetherion.core.api.JournalPage.Look;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The journal's spreads as the book lays them out since 2026-12-09: seven ribbons, a label too long for a line in
 * two lines. With -Djournal.spreads=<file> the titles are written for tools/render_title.py.
 */
class JournalSpreadSamplesTest {

    private static Map<Chapter, Look> ribbons(Chapter active) {
        Map<Chapter, Look> ribbons = new EnumMap<>(Chapter.class);
        for (Chapter c : Chapter.values()) {
            ribbons.put(c, c == active ? Look.ACTIVE : Look.OPEN);
        }
        return ribbons;
    }

    @Test
    void sevenRibbonsSideBySide() {
        Set<Integer> columns = new HashSet<>();
        int ribbons = 0;
        for (Chapter chapter : Chapter.values()) {
            int column = JournalPage.column(chapter);
            if (column >= 0) {
                ribbons++;
                assertTrue(columns.add(column), "one ribbon per column");
                assertEquals(chapter, JournalPage.spread(chapter), "a ribbon's chapter is its own spread");
            } else {
                assertTrue(JournalPage.column(JournalPage.spread(chapter)) >= 0, "a merged chapter has a spread with a ribbon");
            }
        }
        assertEquals(7, ribbons);
        assertEquals(8, JournalPage.column(Chapter.SETTINGS), "Settings hangs alone at the right end");
    }

    @Test
    void longLabelsBreakInsteadOfBeingCut() {
        String json = GsonComponentSerializer.gson().serialize(JournalPage.title(JournalPage.theme(Chapter.TODAY),
                "Journal · Heute", ribbons(Chapter.TODAY), -1, -1,
                List.of(new JournalPage.Line(1, false, "Kalles Schacht", Ink.INK))));
        assertTrue(json.contains("jrn_hi_1") && json.contains("jrn_lo_1"), "two lines");
        assertTrue(json.contains("\"Kalles\"") && json.contains("\"Schacht\""), "nothing lost");
        assertFalse(json.contains(".."), "nothing cut");
    }

    private static final de.aetherion.core.api.PageMotion.Table TABLE = JournalArt.pageMotion();

    /** Lines down a page: {@code "!text"} amber, {@code "~text"} faded, {@code "+text"} fresh. */
    private static List<JournalPage.Line> lines(String[] left, String[] right) {
        List<JournalPage.Line> out = new ArrayList<>();
        for (int side = 0; side < 2; side++) {
            String[] texts = side == 0 ? left : right;
            for (int i = 0; i < texts.length; i++) {
                String text = texts[i];
                Ink ink = text.startsWith("!") ? Ink.AMBER : text.startsWith("~") ? Ink.FADED
                        : text.startsWith("+") ? Ink.FRESH : Ink.INK;
                out.add(new JournalPage.Line(i + 1, side == 1, ink == Ink.INK ? text : text.substring(1), ink));
            }
        }
        return out;
    }

    private static Component spread(Chapter chapter, String name, int strong, int called, String[] left,
                                    String[] right) {
        return JournalPage.title(JournalPage.theme(chapter), "Journal · " + name, ribbons(chapter), strong, called,
                lines(left, right));
    }

    /** A page's lines in the reader's language, as JournalMenu writes them: every label through JournalDe. */
    private static String[] in(boolean german, String... texts) {
        String[] out = texts.clone();
        for (int i = 0; german && i < out.length; i++) {
            String text = out[i];
            String mark = text.startsWith("!") || text.startsWith("~") || text.startsWith("+") ? text.substring(0, 1) : "";
            out[i] = mark + JournalDe.t(text.substring(mark.length()));
        }
        return out;
    }

    /**
     * The book as docs/journal/STRUCTURE.md lays it out, with the labels JournalMenu writes, in German and in
     * English. Quest names come from the Quests plugin in the reader's language, so both are given here.
     */
    private static Component book(Chapter chapter, boolean german) {
        String name = german ? JournalDe.t(JournalPage.name(chapter)) : JournalPage.name(chapter);
        return switch (chapter) {
            case TODAY -> german
                    ? spread(chapter, name, 9, -1, new String[] {"Ottos zweiter Auftrag", "!Abgeben: 2",
                            "!Bergbau: Kalles Schacht"}, in(true, "Path 3/9", "Level 14"))
                    : spread(chapter, name, 9, -1, new String[] {"Otto's second order", "!Turn in 2",
                            "!Mining: Kalle's shaft"}, new String[] {"Path 3/9", "Level 14"});
            case CHARACTER -> spread(chapter, name, -1, -1, in(german, "Stats", "Skills", "Pets"),
                    in(german, "Storage", "Loadouts"));
            case JOURNEY -> spread(chapter, name, 9, -1, german
                            ? new String[] {"Ottos zweiter Auftrag", "Das Erbe der Tiefe", "!Kalles Schacht",
                                    "~Die Hauptstadt"}
                            : new String[] {"Otto's second order", "Legacy of the Deep", "!Kalle's shaft",
                                    "~The capital"},
                    in(german, "!Codex", "Handbook", "Guide", "Talk log"));
            case ATLAS -> spread(chapter, name, -1, -1, in(german, "Teleports", "Dungeons", "Exile", "~Capital"),
                    in(german, "Grove", "Mine Isle", "Origin", "+Lullveins"));
            case WORKSHOP -> spread(chapter, name, -1, -1, in(german, "Crafting", "Recipes", "!Anvil"),
                    in(german, "Shop", "Bazaar", "~Auction House"));
            case COMPANY -> spread(chapter, name, -1, -1, in(german, "Party", "Friends"),
                    in(german, "Island", "Isle menu", "~Guild"));
            default -> spread(chapter, name, -1, -1, in(german, "Language", "Talk mode", "Ground arrows"),
                    in(german, "Report", "Checklist", "~Dev menu", "~Raid ban"));
        };
    }

    private static String layout(Component title) {
        // an icon where a line starts (render_title.py draws a stand-in there): read off the page's own lines
        String json = GsonComponentSerializer.gson().serialize(title);
        StringBuilder layout = new StringBuilder();
        for (int row = 0; row < 6; row++) {
            StringBuilder word = new StringBuilder(".........");
            if (row >= 1 && row <= 4) {
                if (json.contains("jrn_line_" + row) || json.contains("jrn_hi_" + row)) {
                    word.setCharAt(0, 'P');
                    word.setCharAt(5, 'P');
                }
            }
            layout.append(row == 0 ? "" : "/").append(row == 5 ? "B........" : word);
        }
        return layout.toString();
    }

    /** A page as it stands in a window that already shows it: nothing moves, everything in page colours. */
    private static String still(String name, Component title) {
        return name + " 6 " + layout(title) + "\t" + GsonComponentSerializer.gson().serialize(
                de.aetherion.core.api.PageMotion.preview(title, title, 0, TABLE));
    }

    /** Every spread of the book, with -Djournal.spreads=<file> (tools/render_title.py and the client probe). */
    @Test
    void samples() throws IOException {
        String out = System.getProperty("journal.spreads");
        if (out == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        for (Chapter chapter : Chapter.values()) {
            if (JournalPage.column(chapter) < 0) {
                continue;
            }
            String name = chapter.name().toLowerCase(java.util.Locale.ROOT);
            lines.add(still("book_" + name + "_de", book(chapter, true)));
            lines.add(still("book_" + name + "_en", book(chapter, false)));
        }
        Files.write(Path.of(out), lines, StandardCharsets.UTF_8);
    }

    /** Every ink the Journal writes in has a role in the art file, so no line is left out of the fade. */
    @Test
    void everyInkOfTheJournalFadesIn() {
        var table = de.aetherion.items.skill.tree.SkillArt.pageMotion();
        Component title = JournalPage.title(JournalPage.theme(Chapter.TODAY), "Journal · Today",
                ribbons(Chapter.TODAY), 9, -1, List.of(
                        new JournalPage.Line(1, false, "ink", Ink.INK), new JournalPage.Line(2, false, "amber", Ink.AMBER),
                        new JournalPage.Line(3, false, "faded", Ink.FADED), new JournalPage.Line(4, false, "fresh", Ink.FRESH)));
        String plain = GsonComponentSerializer.gson().serialize(title);
        String moved = GsonComponentSerializer.gson().serialize(
                de.aetherion.core.api.PageMotion.preview(title, null, 0, table));
        for (String ink : List.of("#3B2A1A", "#A8590A", "#9C8B6E", "#8E2B2B")) {
            assertTrue(plain.contains(ink), ink);
            assertFalse(moved.contains(ink), ink + " fades in");
        }
    }

    private static String moving(String name, int rows, Component title, Component before,
                                 java.util.function.UnaryOperator<String> words) {
        Component out = de.aetherion.core.api.PageMotion.preview(title, before, 0, TABLE, words);
        return name + " " + rows + " \t" + GsonComponentSerializer.gson().serialize(out);
    }

    /** {@code before} standing still, then {@code title} moving in: the client probe cuts the second into frames. */
    private static void change(List<String> lines, String name, int rowsBefore, Component before, int rows,
                               Component title, java.util.function.UnaryOperator<String> words) {
        lines.add(moving("pre_" + name, rowsBefore, before, before, words));
        lines.add(moving("move_" + name, rows, title, before, words));
    }

    /** One sample of each kind of change has a moving glyph of the Journal's table and survives the wire. */
    @Test
    void everyKindOfChangeMoves() {
        de.aetherion.core.api.JournalText.setEnabled(true);
        try {
            Component today = book(Chapter.TODAY, false);
            Component workshop = book(Chapter.WORKSHOP, false);
            Component shop = de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.SHOP);
            for (Component[] pair : new Component[][] {{null, today}, {today, workshop}, {workshop, today},
                    {workshop, shop}, {shop, workshop}}) {
                Component out = de.aetherion.core.api.PageMotion.preview(pair[1], pair[0], 0, TABLE);
                String json = GsonComponentSerializer.gson().serialize(out);
                boolean moves = false;
                for (int red : TABLE.journal().reds()) {
                    moves |= json.contains(String.format("\"#%02X", red));
                }
                assertTrue(moves, json);
                assertEquals(out, GsonComponentSerializer.gson().deserialize(json));
            }
        } finally {
            de.aetherion.core.api.JournalText.setEnabled(false);
        }
    }

    /**
     * The Journal's pages as they move, with -Djournal.motion=<file> (the client probe): every kind of change, each
     * after the page it comes from.
     */
    @Test
    void motionSamples() throws IOException {
        String out = System.getProperty("journal.motion");
        if (out == null) {
            return;
        }
        de.aetherion.core.api.JournalText.setEnabled(true);
        try {
            Component today = book(Chapter.TODAY, false);
            Component workshop = book(Chapter.WORKSHOP, false);
            Component character = book(Chapter.CHARACTER, false);
            Component werkstatt = book(Chapter.WORKSHOP, true);
            Component shop = de.aetherion.items.util.ManagerChrome.title(
                    de.aetherion.items.util.ManagerChrome.Page.SHOP, List.of(
                            new de.aetherion.core.api.BookPage.Caption(4, "1,250", de.aetherion.core.api.BookPage.State.OPEN),
                            new de.aetherion.core.api.BookPage.Caption(19, "Boosts", de.aetherion.core.api.BookPage.State.OPEN),
                            new de.aetherion.core.api.BookPage.Caption(22, "Materials", de.aetherion.core.api.BookPage.State.OPEN),
                            new de.aetherion.core.api.BookPage.Caption(25, "Exclusive", de.aetherion.core.api.BookPage.State.LOCKED)));
            Component boosts = de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.SHOP_BOOSTS, List.of(
                    new de.aetherion.core.api.BookPage.Caption(4, "1,250", de.aetherion.core.api.BookPage.State.OPEN),
                    new de.aetherion.core.api.BookPage.Caption(19, "120", de.aetherion.core.api.BookPage.State.OPEN),
                    new de.aetherion.core.api.BookPage.Caption(22, "300", de.aetherion.core.api.BookPage.State.OPEN),
                    new de.aetherion.core.api.BookPage.Caption(25, "900", de.aetherion.core.api.BookPage.State.NEXT)));
            Component collection = de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.COLLECTION);
            Component bestiary = de.aetherion.items.util.ManagerChrome.title(de.aetherion.items.util.ManagerChrome.Page.BESTIARY);
            Component later = spread(Chapter.TODAY, "Today", 9, -1, new String[] {"Otto's second order", "!Turn in 3",
                    "!Mining: Kalle's shaft"}, new String[] {"Path 3/9", "Level 15"});
            Component called = spread(Chapter.TODAY, "Today", 9, JournalPage.slot(2, true),
                    new String[] {"Otto's second order", "!Turn in 2", "!Mining: Kalle's shaft"},
                    new String[] {"Path 3/9", "Level 14"});
            java.util.function.UnaryOperator<String> german = JournalArt::german;

            List<String> lines = new ArrayList<>();
            lines.add(moving("move_book_opens", 6, today, null, null));
            change(lines, "turn_forward", 6, today, 6, workshop, null);
            change(lines, "turn_backward", 6, workshop, 6, character, null);
            change(lines, "unfold_shop", 6, workshop, 5, shop, null);
            change(lines, "unfold_boosts", 5, shop, 5, boosts, null);
            change(lines, "fold_to_shop", 5, boosts, 5, shop, null);
            change(lines, "fold_to_workshop", 5, shop, 6, workshop, null);
            change(lines, "glide_to_bestiary", 6, collection, 6, bestiary, null);
            change(lines, "glide_to_collection", 6, bestiary, 6, collection, null);
            change(lines, "redraw_two_lines_new", 6, today, 6, later, null);
            change(lines, "call_ring", 6, today, 6, called, null);
            change(lines, "unfold_shop_de", 6, werkstatt, 5, shop, german);
            Files.write(Path.of(out), lines, StandardCharsets.UTF_8);

            // The same walk on the real wire: the client probe runs Core's PageMotion with ProtocolLib on the pages
            // named *wire_* (ci/ui-probe Wire.java), so the wire itself is seen in a client - the packet rewritten
            // on a shallow clone, the page found by its token, the move chosen from the page before. This file
            // gives the walk's steps and rows; the probe's server draws each page itself (a page's token only
            // means something in the JVM that drew it), these titles are what it falls back to.
            String wire = System.getProperty("journal.wire");
            if (wire != null) {
                Component materials = de.aetherion.items.util.ManagerChrome.title(
                        de.aetherion.items.util.ManagerChrome.Page.SHOP_MATERIALS);
                List<String> walk = new ArrayList<>();
                Object[][] steps = {{"book_opens", 6, today}, {"turn_forward", 6, workshop}, {"unfold_shop", 5, shop},
                        {"unfold_boosts", 5, boosts}, {"glide_to_materials", 5, materials}, {"fold_to_shop", 5, shop},
                        {"fold_to_workshop", 6, workshop}, {"turn_backward", 6, character},
                        {"same_page_again", 6, character}, {"shut_and_book_opens", 6, today}};
                for (Object[] step : steps) {
                    walk.add("move_wire_" + step[0] + " " + step[1] + " \t"
                            + GsonComponentSerializer.gson().serialize((Component) step[2]));
                }
                Files.write(Path.of(wire), walk, StandardCharsets.UTF_8);
            }
        } finally {
            de.aetherion.core.api.JournalText.setEnabled(false);
        }
    }
}
