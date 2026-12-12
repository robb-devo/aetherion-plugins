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
        // the home page: the same seven as bookmarks down column 0, Settings alone at the foot (the hotbar's row)
        Set<Integer> slots = new HashSet<>();
        for (Chapter chapter : Chapter.values()) {
            int slot = JournalPage.tabSlot(chapter);
            assertEquals(JournalPage.column(chapter) >= 0, slot >= 0, chapter.name());
            if (slot >= 0) {
                assertTrue(slots.add(slot), "one bookmark per slot");
                assertTrue(slot == 81 || (slot < 54 && slot % 9 == 0), "column 0: " + slot);
            }
        }
        assertEquals(81, JournalPage.tabSlot(Chapter.SETTINGS));
    }

    /** No name the Journal writes on its home page is cut, in either language; a line's slots stay on its row. */
    @Test
    void homeLinesFit() {
        for (Chapter chapter : Chapter.values()) {
            if (JournalPage.column(chapter) < 0) {
                continue;
            }
            for (boolean german : new boolean[] {false, true}) {
                String json = GsonComponentSerializer.gson().serialize(book(chapter, german));
                assertFalse(json.contains("..\""), chapter + (german ? " de" : " en") + " cuts a name: " + json);
                for (String heading : JournalMenu.groups(chapter, german)) {
                    assertTrue(JournalPage.fitsHome(heading), heading);
                }
            }
        }
        for (boolean lower : new boolean[] {false, true}) {
            for (int line = 1; line <= 4; line++) {
                int slot = JournalPage.homeSlot(line, lower);
                assertTrue(slot >= 0 && slot < JournalPage.HOME_SLOTS, "line " + line);
                assertEquals(1, slot < 81 ? slot % 9 : slot - 81, "the icon stands in column 1");
            }
        }
        assertEquals(-1, JournalPage.homeSlot(5, true), "the lower group holds four lines");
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

    /**
     * A chapter on the home page (since 2026-12-12 one main page, the bookmarks at the far left): {@code strong} is
     * the line of the upper group under the gold wash (1..) or -1, {@code called} a raw slot or -1.
     */
    private static Component spread(Chapter chapter, String name, int strong, int called, String[] left,
                                    String[] right) {
        boolean german = !name.equals(JournalPage.name(chapter)) || GERMAN.get();
        String[] groups = JournalMenu.groups(chapter, german);
        return JournalPage.home(JournalPage.theme(chapter), "Journal · " + name, ribbons(chapter),
                strong < 0 ? -1 : JournalPage.homeRow(strong, false), called,
                left.length == 0 ? null : groups[0], right.length == 0 ? null : groups[1], lines(left, right));
    }

    /** True while {@link #book} lays out a German reader's page (Atlas reads the same in both languages). */
    private static final ThreadLocal<Boolean> GERMAN = ThreadLocal.withInitial(() -> Boolean.FALSE);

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
        GERMAN.set(german);
        try {
            return page(chapter, german);
        } finally {
            GERMAN.set(Boolean.FALSE);
        }
    }

    private static Component page(Chapter chapter, boolean german) {
        String name = german ? JournalDe.t(JournalPage.name(chapter)) : JournalPage.name(chapter);
        return switch (chapter) {
            case TODAY -> german
                    ? spread(chapter, name, 1, -1, new String[] {"Ottos zweiter Auftrag", "!Abgeben: 2",
                            "!Bergbau: Kalles Schacht"}, in(true, "Path 3/9", "Level 14"))
                    : spread(chapter, name, 1, -1, new String[] {"Otto's second order", "!Turn in 2",
                            "!Mining: Kalle's shaft"}, new String[] {"Path 3/9", "Level 14"});
            case CHARACTER -> spread(chapter, name, -1, -1, in(german, "Stats", "Skills", "Pets"),
                    in(german, "Storage", "Loadouts"));
            case JOURNEY -> spread(chapter, name, 1, -1, german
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
        // an icon where a line starts (render_title.py draws a stand-in there): read off the page's own lines.
        // Ten rows: the chest's six, the three inventory rows and the hotbar.
        String json = GsonComponentSerializer.gson().serialize(title);
        StringBuilder layout = new StringBuilder();
        for (int row = 0; row < 10; row++) {
            StringBuilder word = new StringBuilder(".........");
            int top = (row < 6 ? 18 + 18 * row : row < 9 ? 139 + 18 * (row - 6) : 197) + 4;
            if (row >= 1 && json.contains("jrn_y" + top + "\"")) {
                word.setCharAt(1, 'P');
            }
            layout.append(row == 0 ? "" : "/").append(word);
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
        for (boolean german : new boolean[] {false, true}) {
            // a sheet's words stand free of the slots: no stand-in icons; the plate in the reader's language
            Component stats = StatsOverviewGUI.title(STAT_VALUES, german);
            lines.add("stats_" + (german ? "de" : "en") + " 6 	" + GsonComponentSerializer.gson().serialize(
                    de.aetherion.core.api.PageMotion.preview(stats, stats, 0, TABLE, german ? JournalArt::german : null)));
        }
        for (boolean german : new boolean[] {false, true}) {
            for (Map.Entry<String, de.aetherion.core.api.JournalBook> book : atlasBooks(german).entrySet()) {
                Component title = book.getValue().title();
                lines.add(book.getKey() + (german ? "_de" : "_en") + " 6 " + book.getValue().layout() + "\t"
                        + GsonComponentSerializer.gson().serialize(de.aetherion.core.api.PageMotion.preview(
                        title, title, 0, TABLE, german ? JournalArt::german : null)));
            }
        }
        Files.write(Path.of(out), lines, StandardCharsets.UTF_8);
    }

    /**
     * The four books of the Atlas as their plugins write them (LullJournal, ForageMenus, MineMenus, OriginMenus):
     * the same lines with a player's numbers, the seals where the buttons lie.
     */
    private static Map<String, de.aetherion.core.api.JournalBook> atlasBooks(boolean g) {
        Map<String, de.aetherion.core.api.JournalBook> out = new java.util.LinkedHashMap<>();
        JournalPage.Ink ink = JournalPage.Ink.INK;
        JournalPage.Ink amber = JournalPage.Ink.AMBER;
        out.put("atlas_lullveins", de.aetherion.core.api.JournalBook.atlas("Lullveins")
                .write(1, false, g ? "Säulen 3/6" : "Pillars 3/6", amber)
                .write(2, false, g ? "Herz läuten" : "Ring the Heart", ink)
                .write(3, false, g ? "Splitter zu Gorm" : "Splinters to Gorm", ink)
                .write(1, true, g ? "Funde 5/16" : "Finds 5/16", ink)
                .write(2, true, g ? "Das Erz" : "The ore", ink)
                .write(3, true, g ? "Wege" : "Ways", ink)
                .seal(45));
        out.put("atlas_grove", de.aetherion.core.api.JournalBook.atlas("Grove")
                .write(0, false, g ? "Dein Stand" : "Standing", ink)
                .write(1, false, "Tour 2/4", amber)
                .write(2, false, g ? "Wälder 4/9" : "Forests 4/9", ink)
                .write(3, false, g ? "Orte 11/24" : "Places 11/24", ink)
                .write(4, false, g ? "Aufträge" : "Board orders", ink)
                .write(0, true, g ? "Aktiv" : "Active now", ink)
                .write(1, true, g ? "Meisterschaft" : "Mastery", ink)
                .write(2, true, g ? "Marken" : "Marks", ink)
                .write(3, true, g ? "Vitrine 12/28" : "Cabinet 12/28", ink)
                .write(4, true, g ? "Rekorde" : "Records", ink)
                .seal(45).seal(53));
        out.put("atlas_mine_isle", de.aetherion.core.api.JournalBook.atlas("Mine Isle")
                .write(0, false, g ? "Dein Stand" : "Your card", ink)
                .write(1, false, g ? "Serie 12" : "Streak 12", ink)
                .write(2, false, g ? "Erzkunde" : "Ore Mastery", ink)
                .write(3, false, g ? "Kristalle 148" : "Crystals 148", ink)
                .write(4, false, g ? "Beutel 17/54" : "Satchel 17/54", ink)
                .write(0, true, "Old Wick", ink)
                .write(1, true, g ? "Aufträge" : "Contracts", ink)
                .write(2, true, g ? "Schmiede" : "Forge", ink)
                .write(3, true, g ? "Küche" : "Hearth", ink)
                .write(4, true, "Lullveins", ink)
                .seal(45).seal(47).seal(48).seal(49).seal(50).seal(53));
        out.put("atlas_origin", de.aetherion.core.api.JournalBook.atlas("Origin")
                .write(0, false, "Tour 3/8", amber)
                .write(1, false, g ? "Viertel 9/14" : "Districts 9/14", ink)
                .write(2, false, g ? "Orte 23/41" : "Landmarks 23/41", ink)
                .write(3, false, "Glowcaps 6/11", ink)
                .write(4, false, g ? "Sagen 4/12" : "Tales 4/12", ink)
                .write(0, true, g ? "Leute" : "Townsfolk", ink)
                .write(1, true, g ? "Glocken 5/7" : "Bells 5/7", ink)
                .write(2, true, g ? "Aussichten 3/6" : "Vistas 3/6", ink)
                .write(3, true, "Skyways 10/19", ink)
                .write(4, true, g ? "Kurioses 18/45" : "Curios 18/45", ink)
                .seal(45).seal(47).seal(49).seal(51).seal(53));
        return out;
    }

    /** The books' fixed words fit their line (one line on row 0, two from row 1 on), in both languages. */
    @Test
    void atlasBooksFit() {
        for (boolean german : new boolean[] {false, true}) {
            for (Map.Entry<String, de.aetherion.core.api.JournalBook> book : atlasBooks(german).entrySet()) {
                String json = GsonComponentSerializer.gson().serialize(book.getValue().title());
                assertTrue(!json.contains(".."), book.getKey() + (german ? " (de)" : " (en)") + " cuts a line: " + json);
            }
        }
    }

    private static final double[] STAT_VALUES = {1240, 380, 150, 37.12, 264.48, 12, 3, 12, 40, 2.5, 0, 5, 0, 0};

    /** Character › Stats: no name and no value is wider than its column, in either language; values are short. */
    @Test
    void statsFitTheirColumns() {
        assertEquals(14, StatsOverviewGUI.STATS.size());
        assertEquals("37%", StatsOverviewGUI.amount(37.12, true, false));
        assertEquals("264%", StatsOverviewGUI.amount(264.48, true, false));
        assertEquals("1,240", StatsOverviewGUI.amount(1240.4, false, false));
        assertEquals("1.240", StatsOverviewGUI.amount(1240.4, false, true));
        assertEquals("2.5", StatsOverviewGUI.amount(2.5, false, false));
        assertEquals("3", StatsOverviewGUI.amount(3.0, false, false));
        for (boolean german : new boolean[] {false, true}) {
            for (int i = 0; i < StatsOverviewGUI.STATS.size(); i++) {
                int room = StatsOverviewGUI.room(i / 7);
                StatsOverviewGUI.Stat stat = StatsOverviewGUI.STATS.get(i);
                String name = german ? stat.de() : stat.en();
                assertTrue(de.aetherion.core.api.TextWidth.legacy(name) <= room, name + " is wider than " + room);
                String most = StatsOverviewGUI.amount(1_234_567, stat.percent(), german);
                assertTrue(de.aetherion.core.api.TextWidth.legacy(most) <= room, most);
            }
            for (int column = 0; column < 2; column++) {
                assertTrue(de.aetherion.core.api.TextWidth.legacy(StatsOverviewGUI.heading(column, german))
                        <= StatsOverviewGUI.room(column));
            }
            assertTrue(de.aetherion.core.api.TextWidth.legacy(StatsOverviewGUI.foot(german)) <= 152,
                    StatsOverviewGUI.foot(german));
        }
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
            Component later = spread(Chapter.TODAY, "Today", 1, -1, new String[] {"Otto's second order", "!Turn in 3",
                    "!Mining: Kalle's shaft"}, new String[] {"Path 3/9", "Level 15"});
            Component called = spread(Chapter.TODAY, "Today", 1, JournalPage.homeSlot(2, true),
                    new String[] {"Otto's second order", "!Turn in 2", "!Mining: Kalle's shaft"},
                    new String[] {"Path 3/9", "Level 14"});
            java.util.function.UnaryOperator<String> german = JournalArt::german;

            List<String> lines = new ArrayList<>();
            lines.add(moving("move_book_opens", 6, today, null, null));
            change(lines, "chapter_forward", 6, today, 6, workshop, null);
            change(lines, "chapter_backward", 6, workshop, 6, character, null);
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
