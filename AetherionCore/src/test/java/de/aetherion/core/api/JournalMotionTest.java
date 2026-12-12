package de.aetherion.core.api;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The book's pages on the wire: which motion leads from one page to the next, and what moves on it. */
class JournalMotionTest {

    private static final int INK = 0x3B2A1A;
    private static final int AMBER = 0xA8590A;
    private static final int PULSE = 48;
    private static final String[] MOTIONS = {"in", "out", "unfold", "fold", "glide_l", "glide_r", "turn_f", "turn_b",
            "ghost_f", "ghost_b", "ride_f", "ride_b"};
    private static final int[] INKS = {0xFFFFFF, INK, AMBER, 0x9C8B6E, 0x8E2B2B, JournalPage.CRUMB,
            JournalPage.CRUMB_HERE};
    private static final int SHEET_F = 84;
    private static final int SHEET_B = 85;
    private static final PageMotion.Table TABLE = table();

    private static PageMotion.Table table() {
        Map<Integer, Integer> tints = new HashMap<>();
        Map<Integer, Integer> lift = new HashMap<>();
        for (int i = 0; i < INKS.length; i++) {
            tints.put(INKS[i], i);
            lift.put(INKS[i], INKS[i] ^ 1);
        }
        Map<String, Integer> motions = new HashMap<>();
        for (int i = 0; i < MOTIONS.length; i++) {
            motions.put(MOTIONS[i], i);
        }
        PageMotion.Journal journal = new PageMotion.Journal(
                new int[] {145, 147, 149, 151, 152, 161, 163, 165, 171, 172, 173, 174, 177, 183, 188, 189, 193, 195,
                        202, 203, 206, 209, 211, 213, 218, 219, 223, 227, 233, 234, 239, 241},
                24000, 7, tints, motions, SHEET_F, SHEET_B);
        return new PageMotion.Table(
                new int[] {65, 66, 67, 68, 71, 73, 83, 86, 87, 89, 93, 99, 101, 102, 103, 105, 113, 114, 115, 116,
                        117, 119, 121, 131, 135, 136, 137},
                24000, Map.of(INK, 9, AMBER, 13), PULSE, lift, journal);
    }

    private record Piece(String text, TextColor colour, Key font) {
    }

    private static List<Piece> pieces(Component title) {
        List<Piece> out = new ArrayList<>();
        collect(title, null, null, out);
        return out;
    }

    private static void collect(Component node, TextColor colourAbove, Key fontAbove, List<Piece> out) {
        TextColor colour = node.color() != null ? node.color() : colourAbove;
        Key font = node.font() != null ? node.font() : fontAbove;
        if (node instanceof TextComponent text && !text.content().isEmpty()) {
            out.add(new Piece(text.content(), colour, font));
        }
        for (Component child : node.children()) {
            collect(child, colour, font, out);
        }
    }

    /** The motion of a piece ("turn_f", "sheet_f", "pulse"), or null when it stands still. */
    private static String motion(Piece piece) {
        PageMotion.Journal journal = TABLE.journal();
        for (int i = 0; i < journal.reds().length; i++) {
            if (journal.reds()[i] == piece.colour().red()) {
                int role = (i * 65536 + piece.colour().green() * 256 + piece.colour().blue()) / journal.ticks();
                return role == SHEET_F ? "sheet_f" : role == SHEET_B ? "sheet_b" : MOTIONS[role / 7];
            }
        }
        for (int red : TABLE.reds()) {
            if (red == piece.colour().red()) {
                return "pulse";
            }
        }
        return null;
    }

    /** The motion of the words {@code text} on {@code title} (its first piece with exactly these words). */
    private static String motionOf(Component title, String text) {
        for (Piece piece : pieces(title)) {
            if (piece.font() != null && piece.text().equals(text)) {
                return String.valueOf(motion(piece));
            }
        }
        return "absent";
    }

    private static List<String> motions(Component title) {
        List<String> out = new ArrayList<>();
        for (Piece piece : pieces(title)) {
            String motion = motion(piece);
            if (motion != null && !out.contains(motion)) {
                out.add(motion);
            }
        }
        java.util.Collections.sort(out);
        return out;
    }

    private static Component spread(JournalPage.Chapter chapter, String left, String right) {
        Map<JournalPage.Chapter, JournalPage.Look> ribbons = new HashMap<>();
        for (JournalPage.Chapter each : List.of(JournalPage.Chapter.TODAY, JournalPage.Chapter.CHARACTER,
                JournalPage.Chapter.WORKSHOP)) {
            ribbons.put(each, each == chapter ? JournalPage.Look.ACTIVE : JournalPage.Look.OPEN);
        }
        return JournalPage.title(JournalPage.theme(chapter), "Journal · " + JournalPage.name(chapter), ribbons, 9,
                List.of(new JournalPage.Line(1, false, left, JournalPage.Ink.INK),
                        new JournalPage.Line(1, true, right, JournalPage.Ink.AMBER)));
    }

    private static JournalPage.Leaf leaf(JournalPage.Chapter chapter, String label) {
        return JournalPage.leaf(chapter, 6, label).layout("BBBB..... .PPPPPPP. ......... ......... ......... B........");
    }

    private static PageMotion.Marked go(Component from, Component to) {
        PageMotion.Seen seen = from == null ? PageMotion.Seen.NOTHING
                : PageMotion.mark(from, PageMotion.Seen.NOTHING, 10, TABLE, null).seen();
        return PageMotion.mark(to, seen, 500, TABLE, null);
    }

    @Test
    void aRibbonTurnsThePage() {
        Component today = spread(JournalPage.Chapter.TODAY, "Old left", "Old right");
        Component workshop = spread(JournalPage.Chapter.WORKSHOP, "Crafting", "Shop");
        Component forward = go(today, workshop).title();
        assertTrue(motions(forward).contains("sheet_f"), motions(forward).toString());
        assertEquals("ghost_f", motionOf(forward, "Old left"), "the page that stays keeps its words until the sheet lands");
        assertEquals("ride_f", motionOf(forward, "Old right"), "the old page rides the sheet's front");
        assertEquals("ride_f", motionOf(forward, "Crafting"), "the new left page comes down on its back");
        assertEquals("turn_f", motionOf(forward, "Shop"), "the new right page is uncovered");

        Component backward = go(workshop, today).title();
        assertTrue(motions(backward).contains("sheet_b"));
        assertEquals("ghost_b", motionOf(backward, "Shop"));
        assertEquals("ride_b", motionOf(backward, "Crafting"));
        assertEquals("ride_b", motionOf(backward, "Old right"));
        assertEquals("turn_b", motionOf(backward, "Old left"));
    }

    @Test
    void theBookOpensAndASubPageUnfoldsAndBackFoldsIt() {
        Component workshop = spread(JournalPage.Chapter.WORKSHOP, "Crafting", "Shop");
        assertEquals(List.of("in", "unfold"), motions(go(null, workshop).title()));

        Component shop = leaf(JournalPage.Chapter.MARKET, "Shop").title();
        Component boosts = leaf(JournalPage.Chapter.MARKET, "Shop · Boosts").title();
        Component deeper = go(workshop, shop).title();
        assertEquals(List.of("in", "out", "unfold"), motions(deeper), "the spread's words go, the sub-page unfolds");
        assertEquals("out", motionOf(deeper, "Crafting"));
        assertTrue(motions(go(shop, boosts).title()).contains("unfold"));
        assertTrue(motions(go(boosts, shop).title()).contains("fold"));
        assertEquals(List.of("fold", "in", "out"), motions(go(shop, workshop).title()));
        // back from a page the book does not draw (a skill tree)
        assertEquals(List.of("fold", "in"), motions(PageMotion.mark(workshop, PageMotion.Seen.DEEP, 5, TABLE, null).title()));
    }

    @Test
    void aTabGlidesAndWhatIsOnBothPagesStays() {
        Component collection = leaf(JournalPage.Chapter.CODEX, "Codex · Collection").pick(0).title();
        Component bestiary = leaf(JournalPage.Chapter.CODEX, "Codex · Bestiary").pick(1).title();
        Component right = go(collection, bestiary).title();
        assertEquals(List.of("glide_l", "in", "out"), motions(right));
        assertEquals(List.of("glide_r", "in", "out"), motions(go(bestiary, collection).title()));
        // the pockets are on both pages: they do not move
        int still = 0;
        for (Piece piece : pieces(right)) {
            if (piece.font() == null && motion(piece) == null) {
                still += piece.text().chars().filter(ch -> ch >= 0xE220 && ch < 0xE240).count();
            }
        }
        assertEquals(7, still, "the seven pockets of row 1");
        assertEquals(List.of("glide_l", "in", "out"), motions(go(leaf(JournalPage.Chapter.CHARACTER, "Storage · Page 1").title(),
                leaf(JournalPage.Chapter.CHARACTER, "Storage · Page 2").title()).title()));
        assertEquals(List.of("glide_r", "in", "out"), motions(go(leaf(JournalPage.Chapter.CHARACTER, "Storage · Page 10").title(),
                leaf(JournalPage.Chapter.CHARACTER, "Storage · Page 9").title()).title()));
    }

    @Test
    void aPageDrawnAgainStandsStillAndOnlyNewWordsFadeIn() {
        Component first = spread(JournalPage.Chapter.TODAY, "Level 14", "2 ready");
        PageMotion.Marked again = go(first, spread(JournalPage.Chapter.TODAY, "Level 14", "2 ready"));
        assertFalse(again.moved());
        assertEquals(again.still(), again.title());
        Component changed = go(first, spread(JournalPage.Chapter.TODAY, "Level 14", "3 ready")).title();
        assertEquals("null", motionOf(changed, "Level 14"));
        assertEquals("in", motionOf(changed, "3 ready"));
        assertEquals("out", motionOf(changed, "2 ready"));
    }

    @Test
    void theWayIsWrittenOnTheStripAndThePlateNamesThePage() {
        JournalPage.Sub page = (JournalPage.Sub) PageMeta.find(leaf(JournalPage.Chapter.MARKET, "Shop · Boosts").title());
        assertEquals(List.of("Workshop", "Shop", "Boosts"), page.crumbs());
        assertEquals(List.of("#WORKSHOP", "shop", "boosts"), page.path());
        assertEquals(List.of("Atlas", "Teleports"),
                ((JournalPage.Sub) PageMeta.find(leaf(JournalPage.Chapter.ATLAS, "Atlas · Teleports").title())).crumbs());
        assertEquals(List.of("Journey", "Codex", "Bestiary"),
                ((JournalPage.Sub) PageMeta.find(leaf(JournalPage.Chapter.CODEX, "Codex · Bestiary").title())).crumbs());

        Component title = leaf(JournalPage.Chapter.MARKET, "Shop · Boosts").title();
        List<Piece> words = pieces(title).stream().filter(piece -> piece.font() != null).toList();
        assertEquals(2, words.size());
        assertEquals("Workshop › Shop › ", words.get(0).text());
        assertEquals(JournalPage.CRUMB, words.get(0).colour().value());
        assertEquals("Boosts", words.get(1).text());
        assertEquals(JournalPage.CRUMB_HERE, words.get(1).colour().value());
        assertEquals(Key.key("aetherion", "jrn_crumb_6"), words.get(1).font());

        // a German reader: the same page, its plate and its way in German
        UnaryOperator<String> german = word -> word.equals("Workshop") ? "Werkstatt" : word.equals("Boosts") ? "Booster" : word;
        Component de = PageMotion.mark(title, PageMotion.Seen.NOTHING, 5, TABLE, german).still();
        List<Piece> deWords = pieces(de).stream().filter(piece -> piece.font() != null).toList();
        assertEquals("Werkstatt › Shop › ", deWords.get(0).text());
        assertEquals("Booster", deWords.get(1).text());
        assertSame(page, PageMeta.find(de), "it is still the same page");

        // a way too long for the strip loses its first pages
        Component deep = leaf(JournalPage.Chapter.CODEX, "Codex · Collection · Weapons of the Hollow Deep").title();
        List<Piece> deepWords = pieces(deep).stream().filter(piece -> piece.font() != null).toList();
        assertTrue(deepWords.get(0).text().startsWith(".. › "), deepWords.get(0).text());
        assertTrue(TextWidth.legacy(deepWords.get(0).text() + deepWords.get(1).text()) <= 147);
    }

    @Test
    void theTokenSurvivesTheWireAndALegacyTitle() {
        JournalPage.Leaf leaf = leaf(JournalPage.Chapter.CHARACTER, "Pets · Details");
        Component title = leaf.title();
        PageMeta.Page page = PageMeta.find(title);
        assertNotNull(page);
        assertSame(page, PageMeta.find(GsonComponentSerializer.gson().deserialize(
                GsonComponentSerializer.gson().serialize(title))));
        // a menu titled after it opened: the legacy string has the art only, the wire writes the words
        Component legacy = LegacyComponentSerializer.legacySection().deserialize(leaf.legacy());
        assertSame(page, PageMeta.find(legacy));
        assertTrue(pieces(legacy).stream().allMatch(piece -> piece.font() == null));
        Component sent = PageMotion.mark(legacy, PageMotion.Seen.NOTHING, 5, TABLE, null).still();
        assertTrue(pieces(sent).stream().anyMatch(piece -> piece.font() != null && piece.text().equals("Details")));

        assertNull(PageMeta.find(Component.text("Large Chest")));
        // the same page drawn twice is the same page
        assertEquals(title, leaf(JournalPage.Chapter.CHARACTER, "Pets · Details").title());
    }

    @Test
    void everythingOnAMovingPageIsInFrontOfTheInventoryLabel() {
        Component today = spread(JournalPage.Chapter.TODAY, "Old left", "Old right");
        PageMotion.Marked marked = go(today, leaf(JournalPage.Chapter.MARKET, "Shop · Boosts")
                .line(1, false, "A line", JournalPage.Ink.FADED).call(3).title());
        assertTrue(marked.moved());
        for (Component title : List.of(marked.title(), marked.still())) {
            for (Piece piece : pieces(title)) {
                assertTrue(motion(piece) != null || TABLE.lift().containsValue(piece.colour().value()),
                        piece.text() + " in " + piece.colour());
            }
        }
        assertTrue(motions(marked.title()).contains("pulse"), "the call ring breathes");
        assertTrue(motions(marked.still()).isEmpty());
    }
}
