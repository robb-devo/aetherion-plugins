package de.aetherion.core.api;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageMotionTest {

    private static final int INK = 0x3B2A1A;
    private static final int AMBER = 0xA8590A;
    private static final int FADE_INK = 9;
    private static final int FADE_AMBER = 13;
    private static final int PULSE = 48;
    private static final PageMotion.Table TABLE = new PageMotion.Table(
            new int[] {65, 66, 67, 68, 71, 73, 83, 86, 87, 89, 93, 99, 101, 102, 103, 105, 113, 114, 115, 116, 117,
                    119, 121, 131, 135, 136, 137},
            24000, Map.of(INK, FADE_INK, AMBER, FADE_AMBER), PULSE);

    /** One glyph or word of a title, with the style it is drawn in. */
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

    private static String plain(Component title) {
        StringBuilder out = new StringBuilder();
        for (Piece piece : pieces(title)) {
            out.append(piece.text());
        }
        return out.toString();
    }

    /** (role, start tick) of a marked colour. */
    private static int[] decode(TextColor colour) {
        for (int i = 0; i < TABLE.reds().length; i++) {
            if (TABLE.reds()[i] == colour.red()) {
                int n = i * 65536 + colour.green() * 256 + colour.blue();
                return new int[] {n / TABLE.ticks(), n % TABLE.ticks()};
            }
        }
        return null;
    }

    private static Component page(String second, int called) {
        return JournalPage.title(ChromePage.Theme.AETHER, "JOURNAL · TODAY",
                Map.of(JournalPage.Chapter.TODAY, JournalPage.Look.ACTIVE), 9, called,
                List.of(new JournalPage.Line(1, false, "Level 14", JournalPage.Ink.INK),
                        new JournalPage.Line(2, false, second, JournalPage.Ink.AMBER),
                        new JournalPage.Line(1, true, "Skills", JournalPage.Ink.INK)));
    }

    @Test
    void aNewPageFadesItsLinesInAndKeepsEveryGlyphInPlace() {
        Component title = page("2 ready", -1);
        PageMotion.Marked marked = PageMotion.mark(title, Set.of(), 4321, TABLE);
        assertTrue(marked.moved());
        assertEquals(plain(title), plain(marked.title()), "the same glyphs in the same order");
        List<Piece> before = pieces(title);
        List<Piece> after = pieces(marked.title());
        assertEquals(before.size(), after.size());
        int lines = 0;
        for (int i = 0; i < before.size(); i++) {
            Piece was = before.get(i);
            Piece now = after.get(i);
            assertEquals(was.font(), now.font(), was.text());
            if (was.font() == null) {
                assertEquals(was.colour(), now.colour(), "the art keeps its colour");
                continue;
            }
            int[] role = decode(now.colour());
            assertTrue(role != null, was.text() + " fades in");
            assertEquals(was.colour().value() == INK ? FADE_INK : FADE_AMBER, role[0]);
            assertEquals(4321, role[1]);
            lines++;
        }
        assertEquals(3, lines);
        assertEquals(3, marked.shown().size());
    }

    @Test
    void aPageDrawnAgainDoesNotMoveAndOnlyNewWordsFade() {
        PageMotion.Marked first = PageMotion.mark(page("2 ready", -1), Set.of(), 100, TABLE);
        Component again = page("2 ready", -1);
        PageMotion.Marked second = PageMotion.mark(again, first.shown(), 160, TABLE);
        assertFalse(second.moved());
        assertSame(again, second.title());

        PageMotion.Marked third = PageMotion.mark(page("3 ready", -1), second.shown(), 200, TABLE);
        assertTrue(third.moved());
        int fading = 0;
        for (Piece piece : pieces(third.title())) {
            if (piece.font() != null && decode(piece.colour()) != null) {
                assertEquals("3 ready", piece.text());
                fading++;
            }
        }
        assertEquals(1, fading);
    }

    @Test
    void theCallRingBreathesFromTheFirstFrame() {
        Component title = page("2 ready", JournalPage.slot(1, false));
        PageMotion.Marked marked = PageMotion.mark(title, PageMotion.mark(title, Set.of(), 0, TABLE).shown(), 500,
                TABLE);
        assertTrue(marked.moved());
        assertEquals(plain(title), plain(marked.title()));
        int rings = 0;
        for (Piece piece : pieces(marked.title())) {
            int[] role = decode(piece.colour());
            if (role != null) {
                assertEquals(1, piece.text().length());
                assertTrue(piece.text().charAt(0) >= 0xE4C0 && piece.text().charAt(0) <= 0xE4C9);
                assertEquals(PULSE, role[0]);
                assertEquals(500 - PageMotion.PULSE_HEAD, role[1]);
                rings++;
            }
        }
        assertEquals(1, rings);
    }

    @Test
    void aTitleSurvivesTheWire() {
        PageMotion.Marked marked = PageMotion.mark(page("2 ready", JournalPage.slot(2, false)), Set.of(), 77, TABLE);
        Component back = GsonComponentSerializer.gson().deserialize(
                GsonComponentSerializer.gson().serialize(marked.title()));
        assertEquals(pieces(marked.title()), pieces(back));
    }

    @Test
    void pagesThatMarkThemselvesAndPlainTitlesAreLeftAlone() {
        Component skills = Component.text().append(Component.text("", TextColor.color(0xFFFFFE))
                .font(Key.key("aetherion", "skilltree")))
                .append(Component.text("Level 3", TextColor.color(INK)).font(Key.key("aetherion", "jrn_line_1")))
                .build();
        PageMotion.Marked left = PageMotion.mark(skills, Set.of(), 5, TABLE);
        assertFalse(left.moved());
        assertSame(skills, left.title());
        assertTrue(left.shown().isEmpty());

        Component moving = Component.text("Level 3", TABLE.mark(FADE_INK, 5)).font(Key.key("aetherion", "jrn_line_1"));
        assertFalse(PageMotion.mark(moving, Set.of(), 9, TABLE).moved());

        Component chest = Component.text("Large Chest", NamedTextColor.DARK_GRAY);
        PageMotion.Marked plain = PageMotion.mark(chest, Set.of(), 5, TABLE);
        assertFalse(plain.moved());
        assertSame(chest, plain.title());

        Component inked = Component.text("Shop", TextColor.color(INK));   // our ink, but not one of the kit's fonts
        assertFalse(PageMotion.mark(inked, Set.of(), 5, TABLE).moved());
        assertFalse(PageMotion.mark(page("x", -1), Set.of(), 5, null).moved());
    }

    private static final PageMotion.Table LIFTING = new PageMotion.Table(TABLE.reds(), TABLE.ticks(), TABLE.fadeIn(),
            TABLE.pulse(), Map.of(0xFFFFFF, 0xFFFFFE, INK, INK ^ 1, AMBER, AMBER ^ 1));

    @Test
    void aKitPageComesForwardInPageColours() {
        Component title = page("2 hand-ins ready", 14);
        Component still = PageMotion.lifted(title, LIFTING);
        assertEquals(plain(title), plain(still), "only colours change");
        for (Piece piece : pieces(still)) {
            assertTrue(Set.of(0xFFFFFE, INK ^ 1, AMBER ^ 1).contains(piece.colour().value()),
                    piece.text() + " in " + piece.colour());
        }
        // a page that moves: what moves keeps its marker (the shader lifts that itself), the rest is lifted
        PageMotion.Marked marked = PageMotion.mark(title, Set.of(), 100, LIFTING);
        assertTrue(marked.moved());
        assertEquals(still, marked.still());
        for (Piece piece : pieces(marked.title())) {
            assertTrue(decode(piece.colour()) != null || LIFTING.lift().containsValue(piece.colour().value()),
                    piece.text() + " in " + piece.colour());
        }
        // and one that does not move goes out lifted all the same
        PageMotion.Marked again = PageMotion.mark(title, marked.shown(), 140, LIFTING);
        assertEquals(PageMotion.lifted(page("2 hand-ins ready", -1), LIFTING),
                PageMotion.mark(page("2 hand-ins ready", -1), marked.shown(), 140, LIFTING).title());
        assertTrue(again.moved(), "the call ring breathes");
    }

    @Test
    void nothingIsLiftedWhereSomethingWouldStayBehind() {
        Component chest = Component.text("Large Chest", NamedTextColor.DARK_GRAY);
        assertSame(chest, PageMotion.lifted(chest, LIFTING));
        Component white = Component.text("Shop", NamedTextColor.WHITE);     // no art of the kit on it
        assertSame(white, PageMotion.lifted(white, LIFTING));
        Component mixed = page("x", -1).append(Component.text("12 coins", NamedTextColor.GOLD));
        assertSame(mixed, PageMotion.lifted(mixed, LIFTING), "gold has no page colour: it would vanish behind the page");
        Component bare = page("x", -1).append(Component.text("12 coins"));
        assertSame(bare, PageMotion.lifted(bare, LIFTING), "vanilla's own title colour has none either");
        assertSame(mixed, PageMotion.mark(mixed, Set.of(), 5, LIFTING).still());
        assertSame(page("x", -1).getClass(), PageMotion.lifted(page("x", -1), TABLE).getClass());
        Component kit = page("x", -1);
        assertSame(kit, PageMotion.lifted(kit, TABLE), "a table without page colours lifts nothing");
    }

    @Test
    void wordsUnderAnInkedParentKeepTheirOwnFate() {
        Key font = Key.key("aetherion", "mgr_caption_1");
        Component title = Component.text("New", TextColor.color(INK)).font(font)
                .append(Component.text(" old"));
        PageMotion.Marked marked = PageMotion.mark(title, Set.of(font.asString() + '|' + INK + "| old"), 40, TABLE);
        assertTrue(marked.moved());
        List<Piece> after = pieces(marked.title());
        assertEquals(2, after.size());
        assertEquals("New", after.get(0).text());
        assertTrue(decode(after.get(0).colour()) != null);
        assertEquals(" old", after.get(1).text());
        assertEquals(INK, after.get(1).colour().value());
        assertEquals(font, after.get(1).font());
    }
}
