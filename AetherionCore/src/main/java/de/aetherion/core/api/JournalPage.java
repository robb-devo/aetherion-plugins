package de.aetherion.core.api;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * The Aether Journal's open book in one inventory title (six rows): the menu frame in a theme's accent, the two-page
 * spread, one silk ribbon per chapter in row 0, the gold wash under the page's one strong line, the title plate with
 * the path ("JOURNAL · CHARACTER") and the line texts in ink on rows 1..4.
 *
 * <p>Art: {@code AetherionItems/tools/gen_journal_art.py} (glyphs in {@code aetherion:kit}, 0xE400..0xE443) and the
 * fonts {@code aetherion:jrn_line_1..4} (vanilla text moved onto rows 1..4). Codepoints, advances and the
 * {@link Chapter} order are mirrored there; change both together.
 *
 * <p>Every page drawn here is also kept as data ({@link PageMeta}) and carries a token, so {@link PageMotion} can
 * turn, unfold and fold the pages on the wire instead of swapping them.
 *
 * <p>Each line is an icon in column 0 (left page) or 5 (right page) and its text across the three slots beside it;
 * the menu puts the same tooltip on all four slots so the whole line answers the mouse.
 */
public final class JournalPage {

    /**
     * The chapters. Seven of them are ribbons in row 0 ({@link #column}); MARKET and CODEX have no ribbon of their own
     * since 2026-12-09 (Robb and three testers: the book felt crowded, nine unnamed ribbons): the market shares the
     * workshop's spread and the Codex is a line of the journey's ({@link #spread}). Both stay chapters for their
     * sub-pages' frames and tails, and for the art, which is drawn by ordinal.
     */
    public enum Chapter { TODAY, CHARACTER, JOURNEY, ATLAS, WORKSHOP, MARKET, CODEX, COMPANY, SETTINGS }

    /** The spread a chapter's lines are written on: itself, or the chapter that took it in. */
    public static Chapter spread(Chapter chapter) {
        if (chapter == Chapter.MARKET) {
            return Chapter.WORKSHOP;
        }
        return chapter == Chapter.CODEX ? Chapter.JOURNEY : chapter;
    }

    /**
     * A ribbon's column in row 0, or -1 for a chapter without one. The six chapters of the book hang side by side
     * from the left; Settings hangs alone at the right end, away from them.
     */
    public static int column(Chapter chapter) {
        if (chapter == null) {
            return -1;
        }
        return switch (chapter) {
            case TODAY -> 0;
            case CHARACTER -> 1;
            case JOURNEY -> 2;
            case ATLAS -> 3;
            case WORKSHOP -> 4;
            case COMPANY -> 5;
            case SETTINGS -> 8;
            case MARKET, CODEX -> -1;
        };
    }

    /** A chapter's name as the book writes it (English; the reader's language is the caller's or the wire's). */
    public static String name(Chapter chapter) {
        String name = chapter.name();
        return name.charAt(0) + name.substring(1).toLowerCase(java.util.Locale.ROOT);
    }

    /** A ribbon's look; a chapter without one is not drawn (not found yet). */
    public enum Look { OPEN, ACTIVE, NEW, NEXT }

    /** Line colours: ink = open, amber = opens next, faded = waits, fresh = new since you last looked. */
    public enum Ink {
        INK(0x3B2A1A), AMBER(0xA8590A), FADED(0x9C8B6E), FRESH(0x8E2B2B);

        private final TextColor colour;

        Ink(int rgb) {
            this.colour = TextColor.color(rgb);
        }
    }

    /** One line of a page: row 1..4, left or right page. */
    public record Line(int row, boolean right, String text, Ink ink) {
    }

    static final TextColor WHITE = NamedTextColor.WHITE;
    private static final int WHITE_RGB = 0xFFFFFF;
    private static final int SPREAD = 0xE400;
    /** The turning sheet (gen_journal_art.py SHEET): one page of the spread's paper, hinged at the spine. */
    private static final int SHEET = 0xE4D0;
    private static final int SHEET_ADVANCE = 85;
    private static final int RIBBON = 0xE410;
    private static final int HIGHLIGHT = 0xE440;
    private static final int PAGE_ADVANCE = 257;
    private static final int RIBBON_ADVANCE = 21;
    private static final int HIGHLIGHT_ADVANCE = 77;
    /**
     * Text starts two pixels into the slot beside the icon and stops four short of the page's edge (86, 171): a
     * long name does not run into the gutter or the paper's rim (2026-12-12, Robb: "lange Namen, die bis an den
     * Papierrand reichen").
     */
    private static final int LEFT_TEXT = 28;
    private static final int RIGHT_TEXT = 118;
    private static final int LEFT_MAX = 54;
    private static final int RIGHT_MAX = 49;
    private static final Key[] LINE_FONTS = {
            Key.key("aetherion", "jrn_line_1"),
            Key.key("aetherion", "jrn_line_2"),
            Key.key("aetherion", "jrn_line_3"),
            Key.key("aetherion", "jrn_line_4"),
    };
    /** A label in two lines: its first line over the row's middle, its second under it (gen_journal_art.py). */
    private static final Key[] HI_FONTS = {
            Key.key("aetherion", "jrn_hi_1"),
            Key.key("aetherion", "jrn_hi_2"),
            Key.key("aetherion", "jrn_hi_3"),
            Key.key("aetherion", "jrn_hi_4"),
    };
    private static final Key[] LO_FONTS = {
            Key.key("aetherion", "jrn_lo_1"),
            Key.key("aetherion", "jrn_lo_2"),
            Key.key("aetherion", "jrn_lo_3"),
            Key.key("aetherion", "jrn_lo_4"),
    };

    private JournalPage() {
    }

    /** True when {@code text} fits a line of the left or right page without being cut. */
    public static boolean fits(String text, boolean right) {
        int width = TextWidth.legacy(text == null ? "" : text.replaceAll("§.", ""));
        return width != TextWidth.UNKNOWN && width <= (right ? RIGHT_MAX : LEFT_MAX);
    }

    /** First slot of a line: column 0 or 5 of its row. */
    public static int slot(int row, boolean right) {
        return 9 * row + (right ? 5 : 0);
    }

    /**
     * The title that draws the page.
     *
     * @param label   plate text, plate caps only ({@link ChromePage#label} cleans it)
     * @param ribbons look per chapter; chapters left out are not drawn
     * @param strong  slot of the line under the gold wash ({@link #slot}), or -1
     */
    public static Component title(ChromePage.Theme theme, String label, Map<Chapter, Look> ribbons, int strong,
                                  List<Line> lines) {
        return title(theme, label, ribbons, strong, -1, lines);
    }

    /** {@link #title(ChromePage.Theme, String, Map, int, List)} with the call ring round {@code called} (or -1). */
    public static Component title(ChromePage.Theme theme, String label, Map<Chapter, Look> ribbons, int strong,
                                  int called, List<Line> lines) {
        Map<Chapter, Look> looks = new java.util.EnumMap<>(Chapter.class);
        if (ribbons != null) {
            ribbons.forEach((chapter, look) -> {
                if (chapter != null && look != null && column(chapter) >= 0) {
                    looks.put(chapter, look);
                }
            });
        }
        List<Line> written = new java.util.ArrayList<>();
        if (lines != null) {
            for (Line line : lines) {
                if (line != null && line.row() >= 1 && line.row() <= 4 && line.text() != null) {
                    written.add(line);
                }
            }
        }
        return new Spread(theme == null ? ChromePage.Theme.AETHER : theme, label == null ? "" : label,
                java.util.Collections.unmodifiableMap(looks), strong >= 9 && strong < 45 ? strong : -1, called,
                List.copyOf(written)).draw(PageMotion.Brush.still(), null);
    }

    /** A chapter's spread as data ({@link PageMeta}): what {@link #title} draws, and how it turns. */
    record Spread(ChromePage.Theme theme, String label, Map<Chapter, Look> ribbons, int strong, int called,
                  List<Line> lines) implements PageMeta.Page {

        /** The chapter whose ribbon is lit, or null. */
        Chapter chapter() {
            for (Map.Entry<Chapter, Look> ribbon : ribbons.entrySet()) {
                if (ribbon.getValue() == Look.ACTIVE) {
                    return ribbon.getKey();
                }
            }
            return null;
        }

        @Override
        public boolean spread() {
            return true;
        }

        @Override
        public List<String> path() {
            Chapter chapter = chapter();
            return List.of(chapter == null ? "#" + label : "#" + chapter.name());
        }

        @Override
        public int order() {
            return column(chapter());
        }

        @Override
        public String plateKey(UnaryOperator<String> words) {
            return "p:" + theme + ':' + ChromePage.label(label);
        }

        @Override
        public void plate(PageMeta.Run run, TextColor colour, UnaryOperator<String> words) {
            if (colour != null) {
                ChromePage.plate(run.art(colour), run.cursor, theme, ChromePage.label(label));
            }
        }

        @Override
        public Component draw(PageMotion.Brush brush, UnaryOperator<String> words) {
            PageMeta.Run run = new PageMeta.Run();
            run.glyph(-40, ChromePage.frameGlyph(theme, 6), PAGE_ADVANCE, WHITE);
            run.glyph(-40, SPREAD, PAGE_ADVANCE, WHITE);
            int turn = brush.turn();
            Spread was = turn != 0 && brush.before() instanceof Spread spread ? spread : null;
            if (was != null) {
                turn(run, brush, was, turn < 0);
            } else {
                PageMotion.Brush leaving = brush.leaving();
                if (leaving != null) {
                    brush.before().content(run, leaving, words);
                }
                content(run, brush, words);
            }
            if (called >= 0) {
                ChromePage.appendCall(run.art(brush.ring()), run.cursor, called, 6);
            }
            run.raw(PageMeta.token(this));
            return run.build();
        }

        @Override
        public void content(PageMeta.Run run, PageMotion.Brush brush, UnaryOperator<String> words) {
            for (Map.Entry<Chapter, Look> ribbon : ribbons.entrySet()) {
                ribbon(run, ribbon.getKey(), ribbon.getValue(),
                        brush.art("r:" + ribbon.getKey() + ':' + ribbon.getValue()));
            }
            wash(run, brush.art("h:" + strong));
            plate(run, brush.plate(plateKey(words)), words);
            written(run, lines, line -> true, brush::ink);
        }

        /**
         * The page turns: {@code was} is the spread the sheet leaves. The page that stays ({@code rightStays}: the
         * right one, on a turn backwards) keeps its old words until the sheet lands on it; the other page's old
         * words ride the sheet's front, the new ones its back; what the sheet uncovers is written behind its edge.
         */
        private void turn(PageMeta.Run run, PageMotion.Brush brush, Spread was, boolean rightStays) {
            if (was.strong >= 0 && (was.strong % 9 >= 5) == rightStays) {
                was.wash(run, brush.ghost(WHITE_RGB));
            }
            written(run, was.lines, line -> line.right() == rightStays, (rgb, key) -> brush.ghost(rgb));
            run.glyph(88, SHEET, SHEET_ADVANCE, brush.sheet());
            if (was.strong >= 0 && (was.strong % 9 >= 5) != rightStays) {
                was.wash(run, brush.ride(WHITE_RGB));
            }
            written(run, was.lines, line -> line.right() != rightStays, (rgb, key) -> brush.ride(rgb));

            for (Map.Entry<Chapter, Look> ribbon : ribbons.entrySet()) {
                Look before = was.ribbons.get(ribbon.getKey());
                if (before == ribbon.getValue()) {
                    ribbon(run, ribbon.getKey(), before, WHITE);
                    continue;
                }
                if (before != null) {
                    ribbon(run, ribbon.getKey(), before, brush.ghost(WHITE_RGB));
                }
                ribbon(run, ribbon.getKey(), ribbon.getValue(), brush.reveal(WHITE_RGB));
            }
            // the page the sheet lands on: its new words come down on the sheet's back; the other is uncovered
            if (strong >= 0) {
                wash(run, (strong % 9 >= 5) == rightStays ? brush.ride(WHITE_RGB) : brush.reveal(WHITE_RGB));
            }
            was.plate(run, brush.fading(false), null);
            plate(run, brush.fading(true), null);
            written(run, lines, line -> line.right() == rightStays, (rgb, key) -> brush.ride(rgb));
            written(run, lines, line -> line.right() != rightStays, (rgb, key) -> brush.reveal(rgb));
        }

        private static void ribbon(PageMeta.Run run, Chapter chapter, Look look, TextColor colour) {
            if (colour != null) {
                run.glyph(6 + 18 * column(chapter), RIBBON + 4 * chapter.ordinal() + look.ordinal(), RIBBON_ADVANCE,
                        colour);
            }
        }

        /** The gold wash under the strong line. */
        private void wash(PageMeta.Run run, TextColor colour) {
            if (strong >= 0 && colour != null) {
                run.glyph(strong % 9 >= 5 ? 96 : 6, HIGHLIGHT + strong / 9 - 1, HIGHLIGHT_ADVANCE, colour);
            }
        }
    }

    /** The words of a spread's lines, each where it is written; {@code ink} gives a line's colour (null: left out). */
    private static void written(PageMeta.Run run, List<Line> lines, java.util.function.Predicate<Line> which,
                              java.util.function.BiFunction<Integer, String, TextColor> ink) {
        for (Line line : lines) {
            if (!which.test(line)) {
                continue;
            }
            int max = line.right() ? RIGHT_MAX : LEFT_MAX;
            int x = line.right() ? RIGHT_TEXT : LEFT_TEXT;
            Ink colour = line.ink() == null ? Ink.INK : line.ink();
            String[] two = twoLines(line.text(), max);
            String[] parts = two == null ? new String[] {fit(line.text(), max)} : two;
            for (int i = 0; i < parts.length; i++) {
                String text = parts[i];
                int width = TextWidth.legacy(text);
                if (text.isEmpty() || width == TextWidth.UNKNOWN) {
                    continue;
                }
                Key font = parts.length == 1 ? LINE_FONTS[line.row() - 1]
                        : i == 0 ? HI_FONTS[line.row() - 1] : LO_FONTS[line.row() - 1];
                run.words(x, text, width, ink.apply(colour.colour.value(),
                        "l:" + font.value() + ':' + x + ':' + colour.colour.value() + ':' + text), font);
            }
        }
    }

    /* =========================================================
     * The home: one main page, the bookmarks at the far left
     * ========================================================= */

    // gen_journal_art.py HOME_*: change both together
    private static final int HOME = 0xE600;
    private static final int HOME_TAB = 0xE610;
    private static final int HOME_WASH = 0xE640;
    private static final int HOME_TAB_X = -22;
    private static final int HOME_TAB_ADVANCE = 51;
    private static final int HOME_WASH_X = 24;
    private static final int HOME_WASH_ADVANCE = 158;
    private static final int HOME_TEXT_X = 47;
    private static final int HOME_TEXT_MAX = 128;
    private static final int HOME_CAPTION_X = 30;
    private static final int HOME_TEXT_DROP = 4;
    /**
     * A bookmark's name stands left of its tail, outside the sheet, ending here (2026-12-13, Robb: the hover text of
     * the categories belongs on the left; the client places an item tooltip itself, so the names are written beside
     * the bookmarks instead). Colours: the open chapter gold, the others cream, the one not written yet dim. None
     * of their reds is one of the shader's marker reds (journal-art.json).
     */
    private static final int HOME_LABEL_END = -25;
    private static final int HOME_LABEL_MAX = 60;
    /** Where a bookmark's slot (column 0) stops answering the mouse and column 1's starts. */
    private static final int HOME_SLOT_EDGE = 25;
    private static final int HOME_LABEL_ACTIVE = 0xF2CF6B;
    private static final int HOME_LABEL_OPEN = 0xFFF4DC;
    private static final int HOME_LABEL_NEXT = 0x9F9684;
    /** Window rows (0..5 the chest, 6..8 the inventory rows, 9 the hotbar) of the upper and the lower group's lines. */
    private static final int[][] HOME_ROWS = {{1, 2, 3, 4, 5}, {6, 7, 8, 9}};
    private static final int[] HOME_CAPTION_TOPS = {24, 127};
    /** Raw slots of a six-row chest view. */
    public static final int HOME_SLOTS = 90;

    /**
     * A bookmark's place down the far left of the home page, 0..6, or -1 for a chapter without one. The six chapters
     * of the book lie one under the other; Settings lies alone at the foot.
     */
    public static int place(Chapter chapter) {
        int column = column(chapter);
        return column == 8 ? 6 : column;
    }

    /** The raw slot of a chapter's bookmark on the home page (column 0), or -1. */
    public static int tabSlot(Chapter chapter) {
        int place = place(chapter);
        return place < 0 ? -1 : homeRaw(place == 6 ? 9 : place, 0);
    }

    /** The window row of line {@code line} (1..) of the upper or the lower group of the home page, or -1. */
    public static int homeRow(int line, boolean lower) {
        int[] rows = HOME_ROWS[lower ? 1 : 0];
        return line >= 1 && line <= rows.length ? rows[line - 1] : -1;
    }

    /** The raw slot of that line's icon (column 1; its name lies over the seven slots beside it), or -1. */
    public static int homeSlot(int line, boolean lower) {
        int row = homeRow(line, lower);
        return row < 0 ? -1 : homeRaw(row, 1);
    }

    private static int homeRaw(int row, int column) {
        return row < 6 ? 9 * row + column : row < 9 ? 54 + 9 * (row - 6) + column : 81 + column;
    }

    private static int homeTop(int row) {
        return row < 6 ? 18 + 18 * row : row < 9 ? 139 + 18 * (row - 6) : 197;
    }

    /** The themes the home sheet is drawn in (gen_journal_art.py HOME_THEMES); any other wears the Aether's. */
    private static ChromePage.Theme homeTheme(ChromePage.Theme theme) {
        return switch (theme) {
            case AETHER, QUEST, ISLAND, FORGE, TRADE, GUILD, BETA -> theme;
            default -> ChromePage.Theme.AETHER;
        };
    }

    private static Key homeFont(int top) {
        return Key.key("aetherion", "jrn_y" + top);
    }

    /** True when {@code text} fits a line of the home page without being cut. */
    public static boolean fitsHome(String text) {
        int width = TextWidth.legacy(text == null ? "" : text.replaceAll("§.", ""));
        return width != TextWidth.UNKNOWN && width <= HOME_TEXT_MAX;
    }

    /**
     * The home page of the book (2026-12-12, Robb: "1 Hauptseite ... ganz links die Bookmarks"): one tall page over
     * the whole window, the chapters as bookmarks down the far left, the open chapter's pages in two groups.
     *
     * @param tabs   look per chapter; chapters left out are not drawn
     * @param strong window row of the line under the gold wash ({@link #homeRow}), or -1
     * @param called raw slot the call ring is drawn round ({@link #homeSlot}), or -1
     * @param upper  the upper group's heading, or null
     * @param lower  the lower group's heading, or null
     * @param lines  {@link Line#row} counts down its group from 1, {@link Line#right} is the lower group
     */
    public static Component home(ChromePage.Theme theme, String label, Map<Chapter, Look> tabs, int strong,
                                 int called, String upper, String lower, List<Line> lines) {
        return home(theme, label, tabs, null, strong, called, upper, lower, lines);
    }

    /**
     * {@link #home(ChromePage.Theme, String, Map, int, int, String, String, List)} with the bookmarks' names:
     * {@code names} gives each chapter's name in the reader's language, written left of its bookmark.
     */
    public static Component home(ChromePage.Theme theme, String label, Map<Chapter, Look> tabs,
                                 Map<Chapter, String> names, int strong, int called, String upper, String lower,
                                 List<Line> lines) {
        Map<Chapter, Look> looks = new java.util.EnumMap<>(Chapter.class);
        if (tabs != null) {
            tabs.forEach((chapter, look) -> {
                if (chapter != null && look != null && place(chapter) >= 0) {
                    looks.put(chapter, look);
                }
            });
        }
        List<Line> written = new java.util.ArrayList<>();
        if (lines != null) {
            for (Line line : lines) {
                if (line != null && line.text() != null && homeRow(line.row(), line.right()) >= 0) {
                    written.add(line);
                }
            }
        }
        Map<Chapter, String> named = new java.util.EnumMap<>(Chapter.class);
        if (names != null) {
            names.forEach((chapter, name) -> {
                if (chapter != null && name != null && !name.isBlank() && looks.containsKey(chapter)) {
                    named.put(chapter, name);
                }
            });
        }
        return new Home(theme == null ? ChromePage.Theme.AETHER : theme, label == null ? "" : label,
                java.util.Collections.unmodifiableMap(looks), java.util.Collections.unmodifiableMap(named), strong >= 1 && strong <= 9 ? strong : -1, called,
                upper == null ? "" : upper, lower == null ? "" : lower, List.copyOf(written))
                .draw(PageMotion.Brush.still(), null);
    }

    /**
     * The bookmarks' hot spots for the Lullvane client ({@link ClientHotspots}): each bookmark answers the mouse over
     * its whole length and its name left of it, and its silk glows under the mouse. The open chapter's bookmark gets
     * none (a click there does nothing). Mirrors {@link Home#content} and gen_journal_art.py home_tab.
     */
    public static List<ClientHotspots.Spot> homeSpots(Map<Chapter, Look> tabs, Map<Chapter, String> names) {
        List<ClientHotspots.Spot> spots = new java.util.ArrayList<>();
        if (tabs == null) {
            return spots;
        }
        for (Map.Entry<Chapter, Look> tab : tabs.entrySet()) {
            Chapter chapter = tab.getKey();
            Look look = tab.getValue();
            int place = chapter == null || look == null || look == Look.ACTIVE ? -1 : place(chapter);
            if (place < 0) {
                continue;
            }
            int top = homeTop(place == 6 ? 9 : place);
            int left = HOME_TAB_X;
            String name = names == null ? null : names.get(chapter);
            if (name != null && !name.isBlank()) {
                int width = TextWidth.legacy(fit(name, HOME_LABEL_MAX));
                if (width != TextWidth.UNKNOWN) {
                    left = Math.min(left, HOME_LABEL_END - width - 2);
                }
            }
            // the silk: its tail's tip (look 0/2 at -17, 3 at -10) to its end under the page (21); rows 2..15 of the glyph
            int tail = look == Look.NEXT ? -10 : -17;
            spots.add(new ClientHotspots.Spot(tabSlot(chapter), left, top - 1, HOME_SLOT_EDGE - left, 18,
                    tail, top + 1, 21 - tail + 1, 14));
        }
        return spots;
    }

    /** The home page as data ({@link PageMeta}): what {@link #home} draws. */
    record Home(ChromePage.Theme theme, String label, Map<Chapter, Look> tabs, Map<Chapter, String> names, int strong,
                int called, String upper, String lower, List<Line> lines) implements PageMeta.Page {

        /** The chapter whose bookmark is lit, or null. */
        Chapter chapter() {
            for (Map.Entry<Chapter, Look> tab : tabs.entrySet()) {
                if (tab.getValue() == Look.ACTIVE) {
                    return tab.getKey();
                }
            }
            return null;
        }

        @Override
        public boolean spread() {
            return true;
        }

        @Override
        public boolean window() {
            return true;
        }

        @Override
        public List<String> path() {
            Chapter chapter = chapter();
            return List.of(chapter == null ? "#" + label : "#" + chapter.name());
        }

        @Override
        public int order() {
            return place(chapter());
        }

        @Override
        public String plateKey(UnaryOperator<String> words) {
            return "p:" + theme + ':' + ChromePage.label(label);
        }

        @Override
        public void plate(PageMeta.Run run, TextColor colour, UnaryOperator<String> words) {
            if (colour != null) {
                ChromePage.plate(run.art(colour), run.cursor, theme, ChromePage.label(label));
            }
        }

        @Override
        public Component draw(PageMotion.Brush brush, UnaryOperator<String> words) {
            PageMeta.Run run = new PageMeta.Run();
            // the sheet brings its own frame, one size up from a chest's (the art has one per chapter theme)
            run.glyph(-40, HOME + homeTheme(theme).ordinal(), PAGE_ADVANCE, WHITE);
            PageMotion.Brush leaving = brush.leaving();
            if (leaving != null) {
                brush.before().content(run, leaving, words);
            }
            content(run, brush, words);
            if (called >= 0) {
                ChromePage.appendCall(run.art(brush.ring()), run.cursor, called, 6);
            }
            run.raw(PageMeta.token(this));
            return run.build();
        }

        @Override
        public void content(PageMeta.Run run, PageMotion.Brush brush, UnaryOperator<String> words) {
            for (Map.Entry<Chapter, Look> tab : tabs.entrySet()) {
                // a bookmark never moves: it is there, or its old look fades under its new one
                TextColor colour = brush.plate("b:" + tab.getKey() + ':' + tab.getValue());
                if (colour != null) {
                    run.glyph(HOME_TAB_X, HOME_TAB + 4 * tab.getKey().ordinal() + tab.getValue().ordinal(),
                            HOME_TAB_ADVANCE, colour);
                }
            }
            for (Map.Entry<Chapter, Look> tab : tabs.entrySet()) {
                String name = names.get(tab.getKey());
                if (name == null) {
                    continue;
                }
                String text = fit(name, HOME_LABEL_MAX);
                int width = TextWidth.legacy(text);
                if (text.isEmpty() || width == TextWidth.UNKNOWN) {
                    continue;
                }
                int place = place(tab.getKey());
                int top = homeTop(place == 6 ? 9 : place) + HOME_TEXT_DROP;
                int rgb = switch (tab.getValue()) {
                    case ACTIVE -> HOME_LABEL_ACTIVE;
                    case NEXT -> HOME_LABEL_NEXT;
                    default -> HOME_LABEL_OPEN;
                };
                run.words(HOME_LABEL_END - width, text, width, brush.ink(rgb, "n:" + top + ':' + rgb + ':' + text),
                        homeFont(top));
            }
            if (strong >= 0) {
                TextColor wash = brush.art("w:" + strong);
                if (wash != null) {
                    run.glyph(HOME_WASH_X, HOME_WASH + strong, HOME_WASH_ADVANCE, wash);
                }
            }
            plate(run, brush.plate(plateKey(words)), words);
            String[] captions = {upper, lower};
            for (int group = 0; group < 2; group++) {
                String text = fit(captions[group], HOME_TEXT_MAX);
                int width = TextWidth.legacy(text);
                if (!text.isEmpty() && width != TextWidth.UNKNOWN) {
                    int top = HOME_CAPTION_TOPS[group];
                    run.words(HOME_CAPTION_X, text, width,
                            brush.ink(Ink.FADED.colour.value(), "g:" + top + ':' + text), homeFont(top));
                }
            }
            for (Line line : lines) {
                String text = fit(line.text(), HOME_TEXT_MAX);
                int width = TextWidth.legacy(text);
                if (text.isEmpty() || width == TextWidth.UNKNOWN) {
                    continue;
                }
                int top = homeTop(homeRow(line.row(), line.right())) + HOME_TEXT_DROP;
                int rgb = (line.ink() == null ? Ink.INK : line.ink()).colour.value();
                run.words(HOME_TEXT_X, text, width, brush.ink(rgb, "l:" + top + ':' + rgb + ':' + text),
                        homeFont(top));
            }
        }
    }

    /* =========================================================
     * A sheet: a sub-page over the whole window, written freely
     * ========================================================= */

    /** Words on a {@link Sheet}: their left edge (or, {@code right}, their right edge) at GUI x, their top at GUI y. */
    public record Words(int x, int top, boolean right, String text, Ink ink) {
    }

    /**
     * Starts a sub-page over the whole window (the chest's six rows and the inventory rows, hidden by
     * {@link InventoryVeil}): the pack draws the sheet, frame and all, as one glyph of the kit ({@code art}), this
     * writes words on it wherever the art leaves room for them. A read-only page: nothing on it is tied to a slot
     * but what the menu puts there itself (Back). {@code tops} must be ones the pack has a font for
     * (gen_journal_art.py write_home_fonts: {@code aetherion:jrn_y<top>}).
     *
     * @param label the way to the page from its chapter's spread ("Stats")
     */
    public static Sheet sheet(Chapter chapter, int art, String label) {
        return new Sheet(chapter, art, label);
    }

    /** {@link #sheet} being written. */
    public static final class Sheet {
        private final Chapter chapter;
        private final int art;
        private final String label;
        private final List<Words> words = new java.util.ArrayList<>();

        private Sheet(Chapter chapter, int art, String label) {
            this.chapter = chapter;
            this.art = art;
            this.label = label == null ? "" : label;
        }

        /** Words starting at GUI x. */
        public Sheet write(int x, int top, String text, Ink ink) {
            if (text != null && !text.isBlank()) {
                words.add(new Words(x, top, false, text, ink == null ? Ink.INK : ink));
            }
            return this;
        }

        /** Words ending at GUI x. */
        public Sheet writeRight(int x, int top, String text, Ink ink) {
            if (text != null && !text.isBlank()) {
                words.add(new Words(x, top, true, text, ink == null ? Ink.INK : ink));
            }
            return this;
        }

        public Component title() {
            return new Written(theme(chapter), chapter, art, label, List.copyOf(words))
                    .draw(PageMotion.Brush.still(), null);
        }
    }

    /** A sheet as data ({@link PageMeta}). */
    record Written(ChromePage.Theme theme, Chapter chapter, int art, String label, List<Words> words)
            implements PageMeta.Page {

        private List<String> crumbs() {
            return new Sub(theme, 6, chapter, label, Map.of(), Set.of(), Set.of(), List.of(), List.of(), List.of(), -1)
                    .crumbs();
        }

        @Override
        public boolean spread() {
            return false;
        }

        @Override
        public boolean window() {
            return true;
        }

        @Override
        public List<String> path() {
            List<String> out = new java.util.ArrayList<>();
            for (String crumb : crumbs()) {
                out.add(crumb.toLowerCase(java.util.Locale.ROOT));
            }
            if (chapter != null) {
                out.set(0, "#" + JournalPage.spread(chapter).name());
            }
            return out;
        }

        @Override
        public int order() {
            return -1;
        }

        private String here(UnaryOperator<String> reader) {
            List<String> crumbs = crumbs();
            String last = crumbs.get(crumbs.size() - 1);
            return ChromePage.label(reader == null ? last : reader.apply(last));
        }

        @Override
        public String plateKey(UnaryOperator<String> reader) {
            return "p:" + theme + ':' + here(reader);
        }

        @Override
        public void plate(PageMeta.Run run, TextColor colour, UnaryOperator<String> reader) {
            if (colour != null) {
                ChromePage.plate(run.art(colour), run.cursor, theme, here(reader));
            }
        }

        @Override
        public Component draw(PageMotion.Brush brush, UnaryOperator<String> reader) {
            PageMeta.Run run = new PageMeta.Run();
            run.glyph(-40, art, PAGE_ADVANCE, WHITE);
            PageMotion.Brush leaving = brush.leaving();
            if (leaving != null) {
                brush.before().content(run, leaving, reader);
            }
            content(run, brush, reader);
            run.raw(PageMeta.token(this));
            return run.build();
        }

        @Override
        public void content(PageMeta.Run run, PageMotion.Brush brush, UnaryOperator<String> reader) {
            plate(run, brush.plate(plateKey(reader)), reader);
            for (Words each : words) {
                String text = each.text().replaceAll("§.", "").trim();
                int width = TextWidth.legacy(text);
                if (text.isEmpty() || width == TextWidth.UNKNOWN) {
                    continue;
                }
                int x = each.right() ? each.x() - width : each.x();
                int rgb = each.ink().colour.value();
                run.words(x, text, width, brush.ink(rgb, "s:" + each.top() + ':' + x + ':' + rgb + ':' + text),
                        homeFont(each.top()));
            }
        }
    }

    /* =========================================================
     * Sub-pages: the book opened at a menu
     * ========================================================= */

    private static final int LEAF = 0xE450;
    private static final int TAIL = 0xE460;
    private static final int TAIL_X = 158;
    private static final int TAIL_ADVANCE = 11;
    private static final int MARK = 0xE200;
    private static final int MARK_ADVANCE = 21;
    private static final int MARK_SEAL = 16;
    private static final int MARK_BUTTON = 17;
    private static final int MARK_PICKED_POCKET = 18;
    private static final int MARK_PICKED_SEAL = 19;
    private static final int MARK_ARROW = 20;
    private static final Key[] CAPTION_FONTS = {
            Key.key("aetherion", "mgr_caption_1"),
            Key.key("aetherion", "mgr_caption_2"),
            Key.key("aetherion", "mgr_caption_3"),
    };
    /** Leaf lines: text two pixels right of the icon in column 0 or 5, to three short of the page's edge (86, 171). */
    private static final int LEAF_LEFT_TEXT = 26;
    private static final int LEAF_RIGHT_TEXT = 116;
    private static final int LEAF_LEFT_MAX = 57;
    private static final int LEAF_RIGHT_MAX = 52;
    private static final Key[] LEAF_LINE_FONTS = {
            Key.key("aetherion", "jrn_line_0"),
            Key.key("aetherion", "jrn_line_1"),
            Key.key("aetherion", "jrn_line_2"),
            Key.key("aetherion", "jrn_line_3"),
            Key.key("aetherion", "jrn_line_4"),
    };
    /**
     * The way on the leather strip under a sub-page's paper (gen_journal_art.py write_crumb_fonts): vanilla text
     * lowered onto the strip of a page of 1..6 rows, from the cover's left edge to short of the ribbon's tail
     * (which hangs under the last column).
     */
    private static final Key[] CRUMB_FONTS = {
            Key.key("aetherion", "jrn_crumb_1"),
            Key.key("aetherion", "jrn_crumb_2"),
            Key.key("aetherion", "jrn_crumb_3"),
            Key.key("aetherion", "jrn_crumb_4"),
            Key.key("aetherion", "jrn_crumb_5"),
            Key.key("aetherion", "jrn_crumb_6"),
    };
    private static final java.util.regex.Pattern NUMBERED = java.util.regex.Pattern.compile("\\D+ \\d+|[^\\p{L}]+");
    static final int CRUMB = 0xB4966C;
    static final int CRUMB_HERE = 0xF6E3B4;
    private static final int CRUMB_X = 8;
    private static final int CRUMB_MAX = 147;
    private static final String CRUMB_SEP = " › ";
    /** Captions stay on the paper (inside the leather). */
    private static final int CAPTION_MIN_X = 7;
    private static final int CAPTION_MAX_X = 168;

    /** The menu frame of a chapter's pages (its sub-pages wear the same). */
    public static ChromePage.Theme theme(Chapter chapter) {
        if (chapter == null) {
            return ChromePage.Theme.AETHER;
        }
        return switch (chapter) {
            case JOURNEY -> ChromePage.Theme.QUEST;
            case ATLAS -> ChromePage.Theme.ISLAND;
            case WORKSHOP -> ChromePage.Theme.FORGE;
            case MARKET -> ChromePage.Theme.TRADE;
            case COMPANY -> ChromePage.Theme.GUILD;
            case SETTINGS -> ChromePage.Theme.BETA;
            default -> ChromePage.Theme.AETHER;
        };
    }

    /** Starts a sub-page in its chapter's frame: a menu the journal opens (Skills, Storage, ...), {@code rows} 1..6. */
    public static Leaf leaf(Chapter chapter, int rows, String label) {
        return new Leaf(theme(chapter), rows, chapter, label);
    }

    /** Starts a sub-page in a frame of its own. */
    public static Leaf leaf(ChromePage.Theme theme, int rows, Chapter chapter, String label) {
        return new Leaf(theme, rows, chapter, label);
    }

    /**
     * {@link ChromePage#open} for a menu the journal leads to: while the journal is on ({@link JournalText#enabled})
     * the page is a journal sub-page of {@code chapter} with these marks, else the kit page in {@code fallback}.
     * Fillers turn invisible and plain navigation buttons get their icons either way. {@code label} is the way to
     * the page from the chapter's spread ("Pets · Details"). The title is set as a legacy string, which carries the
     * art only; {@link PageMotion} writes the way on the strip on the wire ({@link Leaf#legacy}).
     */
    public static org.bukkit.inventory.InventoryView open(org.bukkit.entity.Player player,
                                                          org.bukkit.inventory.Inventory inventory,
                                                          ChromePage.Theme fallback, Chapter chapter, String label,
                                                          Map<Integer, ChromePage.Mark> marks) {
        return open(player, inventory, fallback, chapter, label, -1, marks);
    }

    /**
     * {@link #open(org.bukkit.entity.Player, org.bukkit.inventory.Inventory, ChromePage.Theme, Chapter, String, Map)}
     * for a page among neighbours: {@code order} is its place among them ({@link Leaf#order}), so a tab to the
     * right glides in from the right.
     */
    public static org.bukkit.inventory.InventoryView open(org.bukkit.entity.Player player,
                                                          org.bukkit.inventory.Inventory inventory,
                                                          ChromePage.Theme fallback, Chapter chapter, String label,
                                                          int order, Map<Integer, ChromePage.Mark> marks) {
        if (!JournalText.enabled() || inventory == null || inventory.getSize() % 9 != 0
                || inventory.getType() != org.bukkit.event.inventory.InventoryType.CHEST) {
            return ChromePage.open(player, inventory, fallback, label, marks);
        }
        Map<Integer, ChromePage.Mark> page = marks == null ? ChromePage.marks(inventory) : marks;
        ChromePage.hideFillers(inventory);
        ChromePage.dressNav(inventory);
        org.bukkit.inventory.InventoryView view = player.openInventory(inventory);
        if (view == null || view.getTopInventory() != inventory) {
            return view;
        }
        Leaf leaf = leaf(chapter, inventory.getSize() / 9, label == null ? view.getTitle() : label).order(order);
        page.forEach(leaf::mark);
        ChromePage.calls(inventory).forEach(leaf::call);
        view.setTitle(leaf.legacy());
        return view;
    }

    /**
     * A sub-page in one inventory title: the chapter's menu frame, the same leather cover, two pages and spine as the
     * journal's spread (the paper reaching up to row 0, the folded corner under the bottom-left slot, where Back
     * lives), the chapter's ribbon hanging out under the book, a pocket or seal under every slot that holds something
     * (gold under the one picked), the title plate with the path ("CHARACTER · SKILLS") and captions in ink under
     * tiles on rows 0, 2 and 4.
     *
     * <p>Art: {@code AetherionItems/tools/gen_journal_art.py} (leaf 0xE451..0xE456, tails 0xE460 + 16 * (rows - 1) +
     * chapter) and {@code gen_gui_kit.py} (marks 0..20 per row). A button mark on the folded corner is left out.
     */
    public static final class Leaf {
        private final ChromePage.Theme theme;
        private final int rows;
        private final Chapter chapter;
        private final String label;
        private final Map<Integer, ChromePage.Mark> marks = new java.util.HashMap<>();
        private final java.util.Set<Integer> picked = new java.util.HashSet<>();
        private final java.util.Set<Integer> arrows = new java.util.HashSet<>();
        private final java.util.SortedSet<Integer> calls = new java.util.TreeSet<>();
        private final List<BookPage.Caption> captions = new java.util.ArrayList<>();
        private final List<Line> lines = new java.util.ArrayList<>();
        private int order = -1;

        private Leaf(ChromePage.Theme theme, int rows, Chapter chapter, String label) {
            this.theme = theme == null ? ChromePage.Theme.AETHER : theme;
            this.rows = Math.max(1, Math.min(6, rows));
            this.chapter = chapter;
            this.label = label;
        }

        /**
         * Marks from a picture of the page, one word per row, one letter per slot: {@code P} pocket, {@code S} seal,
         * {@code B} small seal, {@code A} arrow, anything else bare paper ("BBBBBBBBB .PPPPPPP. ...").
         */
        public Leaf layout(String rowsPicture) {
            if (rowsPicture == null) {
                return this;
            }
            String[] words = rowsPicture.trim().split("\\s+");
            for (int row = 0; row < words.length && row < rows; row++) {
                String word = words[row];
                for (int col = 0; col < 9 && col < word.length(); col++) {
                    int slot = 9 * row + col;
                    switch (word.charAt(col)) {
                        case 'P' -> marks.put(slot, ChromePage.Mark.POCKET);
                        case 'S' -> marks.put(slot, ChromePage.Mark.SEAL);
                        case 'B' -> marks.put(slot, ChromePage.Mark.BUTTON);
                        case 'A' -> arrows.add(slot);
                        default -> {
                        }
                    }
                }
            }
            return this;
        }

        public Leaf mark(int slot, ChromePage.Mark mark) {
            if (mark == null) {
                marks.remove(slot);
            } else {
                marks.put(slot, mark);
            }
            return this;
        }

        /** The slot that is chosen on this page (the open tab, the shown category): gold under it. */
        public Leaf pick(int slot) {
            if (slot >= 0) {
                picked.add(slot);
            }
            return this;
        }

        /** The slot to click now (a lesson's target): the call ring round it, over the marks. */
        public Leaf call(int slot) {
            if (slot >= 0) {
                calls.add(slot);
            }
            return this;
        }

        /**
         * A name beside the icon in column 0 (left page) or 5 (right page) of {@code row} 0..4, like the journal's
         * own lines: a list page instead of captions under tiles (2026-12-04, Robb on the Teleports page: "absolut
         * unübersichtlich ... bitte mal wirklich clean machen").
         */
        public Leaf line(int row, boolean right, String text, Ink ink) {
            if (row >= 0 && row <= 4 && text != null) {
                lines.add(new Line(row, right, text, ink));
            }
            return this;
        }

        public Leaf captions(List<BookPage.Caption> list) {
            if (list != null) {
                captions.addAll(list);
            }
            return this;
        }

        /**
         * Where this page lies among its neighbours (a tab's slot, a page number): a neighbour with a higher order
         * glides in from the right. Left out: the picked slot.
         */
        public Leaf order(int position) {
            this.order = position;
            return this;
        }

        private Sub page() {
            int position = order >= 0 || picked.isEmpty() ? order : java.util.Collections.min(picked);
            return new Sub(theme, rows, chapter, label == null ? "" : label, Map.copyOf(marks), Set.copyOf(picked),
                    Set.copyOf(arrows), List.copyOf(calls), List.copyOf(captions), List.copyOf(lines), position);
        }

        public Component title() {
            return page().draw(PageMotion.Brush.still(), null);
        }

        /**
         * The title as a legacy string (a menu that is opened first and titled after): art only, since a legacy
         * string carries no fonts. {@link PageMotion} writes the words (the way, captions, lines) on the wire.
         */
        public String legacy() {
            return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                    .serialize(page().draw(PageMotion.Brush.artOnly(), null));
        }
    }

    /** A sub-page as data ({@link PageMeta}): what {@link Leaf#title} draws. */
    record Sub(ChromePage.Theme theme, int rows, Chapter chapter, String label, Map<Integer, ChromePage.Mark> marks,
               Set<Integer> picked, Set<Integer> arrows, List<Integer> calls, List<BookPage.Caption> captions,
               List<Line> lines, int order) implements PageMeta.Page {

        /** The way to this page in the page's own words: the chapter's spread, then the label's parts. */
        List<String> crumbs() {
            List<String> out = new java.util.ArrayList<>();
            for (String part : label.replaceAll("§.", "").split("·")) {
                if (!part.isBlank()) {
                    out.add(part.trim());
                }
            }
            if (chapter != null) {
                String root = name(JournalPage.spread(chapter));
                if (out.isEmpty() || !out.get(0).equalsIgnoreCase(root)) {
                    out.add(0, root);
                }
            }
            if (out.isEmpty()) {
                out.add("");
            }
            return out;
        }

        @Override
        public boolean spread() {
            return false;
        }

        @Override
        public List<String> path() {
            List<String> out = new java.util.ArrayList<>();
            for (String crumb : crumbs()) {
                out.add(crumb.toLowerCase(java.util.Locale.ROOT));
            }
            if (chapter != null) {
                out.set(0, "#" + JournalPage.spread(chapter).name());
            }
            return out;
        }

        private String here(UnaryOperator<String> words) {
            List<String> crumbs = crumbs();
            String last = crumbs.get(crumbs.size() - 1);
            String name = words == null ? last : words.apply(last);
            if (crumbs.size() >= 2 && NUMBERED.matcher(last).matches()) {
                // "PAGE 2" alone says nothing: a numbered page's plate names what it is a page of
                String of = crumbs.get(crumbs.size() - 2);
                String whole = (words == null ? of : words.apply(of)) + " · " + name;
                // a count alone ("17/54") never names a page: when both do not fit the plate, the count stays on
                // the strip and the plate says what is counted
                name = last.chars().noneMatch(Character::isLetter)
                        && ChromePage.width(ChromePage.label(whole)) > ChromePage.MAX_LABEL
                        ? (words == null ? of : words.apply(of)) : whole;
            }
            return ChromePage.label(name);
        }

        @Override
        public String plateKey(UnaryOperator<String> words) {
            return "p:" + theme + ':' + here(words);
        }

        @Override
        public void plate(PageMeta.Run run, TextColor colour, UnaryOperator<String> words) {
            if (colour != null) {
                ChromePage.plate(run.art(colour), run.cursor, theme, here(words));
            }
        }

        @Override
        public Component draw(PageMotion.Brush brush, UnaryOperator<String> words) {
            PageMeta.Run run = new PageMeta.Run();
            run.glyph(-40, ChromePage.frameGlyph(theme, rows), PAGE_ADVANCE, WHITE);
            run.glyph(-40, LEAF + rows, PAGE_ADVANCE, WHITE);
            PageMotion.Brush leaving = brush.leaving();
            if (leaving != null) {
                brush.before().content(run, leaving, words);
            }
            content(run, brush, words);
            for (int slot : calls) {
                ChromePage.appendCall(run.art(brush.ring()), run.cursor, slot, rows);
            }
            run.raw(PageMeta.token(this));
            return run.build();
        }

        @Override
        public void content(PageMeta.Run run, PageMotion.Brush brush, UnaryOperator<String> words) {
            if (chapter != null) {
                TextColor tail = brush.art("t:" + rows + ':' + chapter);
                if (tail != null) {
                    run.glyph(TAIL_X, TAIL + 16 * (rows - 1) + JournalPage.spread(chapter).ordinal(), TAIL_ADVANCE, tail);
                }
            }
            int fold = rows >= 2 ? 9 * (rows - 1) : -1;
            for (int slot = 0; slot < rows * 9; slot++) {
                int glyph = glyph(slot, fold);
                TextColor colour = glyph < 0 ? null : brush.art("m:" + slot + ':' + glyph);
                if (colour != null) {
                    run.glyph(6 + 18 * (slot % 9), MARK + 32 * (slot / 9) + glyph, MARK_ADVANCE, colour);
                }
            }
            plate(run, brush.plate(plateKey(words)), words);
            for (BookPage.Caption caption : captions) {
                int row = caption.slot() / 9;
                String text = caption.text() == null ? "" : caption.text().replaceAll("§.", "");
                int width = TextWidth.legacy(text);
                if (width == TextWidth.UNKNOWN || width <= 0 || row % 2 != 0 || row / 2 >= CAPTION_FONTS.length
                        || row >= rows) {
                    continue;
                }
                int centre = 16 + 18 * (caption.slot() % 9);
                int left = Math.max(CAPTION_MIN_X, Math.min(CAPTION_MAX_X - (width - 1), centre - (width - 1) / 2));
                int rgb = captionInk(caption.state()).value();
                run.words(left, text, width, brush.ink(rgb, "c:" + row + ':' + left + ':' + rgb + ':' + text),
                        CAPTION_FONTS[row / 2]);
            }
            for (Line line : lines) {
                if (line.row() >= rows) {
                    continue;
                }
                int max = line.right() ? LEAF_RIGHT_MAX : LEAF_LEFT_MAX;
                int x = line.right() ? LEAF_RIGHT_TEXT : LEAF_LEFT_TEXT;
                int rgb = (line.ink() == null ? Ink.INK : line.ink()).colour.value();
                // a name too long for the page's edge: in two lines on the rows that have the fonts for it
                String[] two = line.row() >= 1 ? twoLines(line.text(), max) : null;
                String[] parts = two == null ? new String[] {fit(line.text(), max)} : two;
                for (int i = 0; i < parts.length; i++) {
                    String text = parts[i];
                    int width = TextWidth.legacy(text);
                    if (text.isEmpty() || width == TextWidth.UNKNOWN) {
                        continue;
                    }
                    Key font = parts.length == 1 ? LEAF_LINE_FONTS[line.row()]
                            : i == 0 ? HI_FONTS[line.row() - 1] : LO_FONTS[line.row() - 1];
                    run.words(x, text, width,
                            brush.ink(rgb, "l:" + font.value() + ':' + x + ':' + rgb + ':' + text), font);
                }
            }
            way(run, brush, words);
        }

        /**
         * The way on the leather strip under the paper: every page from the chapter down to this one, the last
         * word lit ("Workshop › Shop › Boosts"). Too long for the strip, it loses its first pages (".."), then the
         * page's own name is cut; the page above always stays.
         */
        private void way(PageMeta.Run run, PageMotion.Brush brush, UnaryOperator<String> words) {
            List<String> crumbs = new java.util.ArrayList<>();
            for (String crumb : crumbs()) {
                crumbs.add(words == null ? crumb : words.apply(crumb));
            }
            if (chapter == null && crumbs.size() == 1) {
                // a menu that stands alone (a kit page, ChromePage.page): the plate says its name, the strip
                // would only repeat it
                return;
            }
            String here = crumbs.remove(crumbs.size() - 1);
            String way = "";
            // the page above stays on the strip (Back leads there); a name too long is cut instead
            for (int from = 0; from < Math.max(1, crumbs.size()); from++) {
                StringBuilder text = new StringBuilder(from > 0 ? ".." + CRUMB_SEP : "");
                for (String crumb : crumbs.subList(from, crumbs.size())) {
                    text.append(crumb).append(CRUMB_SEP);
                }
                way = text.toString();
                int width = TextWidth.legacy(way + here);
                if (width != TextWidth.UNKNOWN && width <= CRUMB_MAX) {
                    break;
                }
            }
            int wayWidth = way.isEmpty() ? 0 : TextWidth.legacy(way);
            if (wayWidth == TextWidth.UNKNOWN) {
                return;
            }
            here = fit(here, CRUMB_MAX - wayWidth);
            int hereWidth = TextWidth.legacy(here);
            Key font = CRUMB_FONTS[rows - 1];
            if (wayWidth > 0) {
                // the space after the last "›" belongs to the way: the lit word starts right behind it
                run.words(CRUMB_X, way, wayWidth, brush.ink(CRUMB, "k:" + rows + ':' + way), font);
            }
            if (!here.isEmpty() && hereWidth != TextWidth.UNKNOWN) {
                int x = CRUMB_X + wayWidth;
                run.words(x, here, hereWidth, brush.ink(CRUMB_HERE, "k:" + rows + ':' + x + ':' + here), font);
            }
        }

        private int glyph(int slot, int fold) {
            if (arrows.contains(slot)) {
                return MARK_ARROW;
            }
            ChromePage.Mark mark = marks.get(slot);
            if (picked.contains(slot)) {
                return mark == ChromePage.Mark.POCKET ? MARK_PICKED_POCKET : MARK_PICKED_SEAL;
            }
            if (mark == null || (slot == fold && mark == ChromePage.Mark.BUTTON)) {
                return -1;
            }
            int row = slot / 9;
            int col = slot % 9;
            return switch (mark) {
                case SEAL -> MARK_SEAL;
                case BUTTON -> MARK_BUTTON;
                case POCKET -> (pocket(slot - 9) ? 1 : 0)
                        | (row < rows - 1 && pocket(slot + 9) ? 2 : 0)
                        | (col > 0 && pocket(slot - 1) ? 4 : 0)
                        | (col < 8 && pocket(slot + 1) ? 8 : 0);
            };
        }

        private boolean pocket(int slot) {
            return slot >= 0 && marks.get(slot) == ChromePage.Mark.POCKET && !picked.contains(slot);
        }
    }

    private static TextColor captionInk(BookPage.State state) {
        return switch (state == null ? BookPage.State.OPEN : state) {
            case OPEN -> Ink.INK.colour;
            case LOCKED -> Ink.FADED.colour;
            case NEXT -> Ink.AMBER.colour;
        };
    }

    /**
     * A label that does not fit one line of {@code max} pixels, broken at a space into two lines that do (the second
     * cut on ".." if even that is too little), a single long word divided with a hyphen; null when one line holds it.
     */
    static String[] twoLines(String text, int max) {
        if (text == null) {
            return null;
        }
        String plain = text.replaceAll("§.", "").trim();
        int width = TextWidth.legacy(plain);
        if (width == TextWidth.UNKNOWN || width <= max) {
            return null;
        }
        int best = -1;
        for (int i = plain.indexOf(' '); i > 0; i = plain.indexOf(' ', i + 1)) {
            int w = TextWidth.legacy(plain.substring(0, i));
            if (w == TextWidth.UNKNOWN || w > max) {
                break;
            }
            best = i;
        }
        if (best < 0) {
            // a word that has a hyphen of its own breaks there ("Insel-" / "Menü")
            for (int i = plain.lastIndexOf('-'); i >= 2; i = plain.lastIndexOf('-', i - 1)) {
                int w = TextWidth.legacy(plain.substring(0, i + 1));
                if (i < plain.length() - 2 && w != TextWidth.UNKNOWN && w <= max) {
                    return new String[] {plain.substring(0, i + 1), fit(plain.substring(i + 1), max)};
                }
            }
            // one long word ("Auktionshaus"): divided with a hyphen. A break a writer named wins ("Boden|pfeile"),
            // else the last place where a syllable can start; three letters or more on either side.
            int hyphen = TextWidth.legacy("-");
            String lower = plain.toLowerCase(java.util.Locale.ROOT);
            for (Map.Entry<String, Integer> named : BREAKS.entrySet()) {
                int at = lower.indexOf(named.getKey());
                if (at < 0) {
                    continue;
                }
                int i = at + named.getValue();
                int w = TextWidth.legacy(plain.substring(0, i));
                if (w != TextWidth.UNKNOWN && w + hyphen <= max) {
                    return new String[] {plain.substring(0, i) + "-", fit(plain.substring(i), max)};
                }
            }
            for (int pass = 0; pass < 2; pass++) {
                for (int i = plain.length() - 3; i >= 3; i--) {
                    int w = TextWidth.legacy(plain.substring(0, i));
                    if (w != TextWidth.UNKNOWN && w + hyphen <= max && Character.isLetter(plain.charAt(i - 1))
                            && Character.isLetter(plain.charAt(i)) && (pass == 1 || syllable(lower, i))) {
                        return new String[] {plain.substring(0, i) + "-", fit(plain.substring(i), max)};
                    }
                }
            }
            return null;
        }
        return new String[] {plain.substring(0, best), fit(plain.substring(best + 1), max)};
    }

    /** Words with the place a writer wants them divided at, lower case -> letters before the hyphen. */
    private static final Map<String, Integer> BREAKS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Names where long words divide when a line is too short for them: {@code "Boden|pfeile"} breaks "Bodenpfeile"
     * into "Boden-" and "pfeile". Without a named break a word divides where a syllable can start.
     */
    public static void breaks(String... words) {
        for (String word : words) {
            int at = word.indexOf('|');
            if (at >= 2 && at < word.length() - 2) {
                BREAKS.put((word.substring(0, at) + word.substring(at + 1)).toLowerCase(java.util.Locale.ROOT), at);
            }
        }
    }

    private static final String VOWELS = "aeiouyäöü";

    /**
     * Whether a syllable can start at {@code i}: one consonant (or "ch", "sch", "ck" kept whole) before a vowel, a
     * vowel before the break's own consonants ("Gesprä-che", "Wegwei-ser", never "Gespräch-e" or "Bodenpfe-ile").
     */
    private static boolean syllable(String lower, int i) {
        if (i + 1 >= lower.length() || VOWELS.indexOf(lower.charAt(i)) >= 0) {
            return false;
        }
        int next = i + 1;
        if (lower.startsWith("sch", i)) {
            next = i + 3;
        } else if (lower.startsWith("ch", i) || lower.startsWith("ck", i)) {
            next = i + 2;
        }
        if (next >= lower.length() || VOWELS.indexOf(lower.charAt(next)) < 0) {
            return false;
        }
        // not inside "sch", "ch", "ck", and not straight after the word's first letters without a vowel
        char before = lower.charAt(i - 1);
        if ((before == 'c' && (lower.charAt(i) == 'h' || lower.charAt(i) == 'k'))
                || (before == 's' && lower.startsWith("ch", i))) {
            return false;
        }
        for (int k = i - 1; k >= 0 && Character.isLetter(lower.charAt(k)); k--) {
            if (VOWELS.indexOf(lower.charAt(k)) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** Cuts {@code text} to {@code max} pixels, ending in ".." when it had to cut. Legacy colour codes are dropped. */
    static String fit(String text, int max) {
        String plain = text.replaceAll("§.", "").trim();
        int width = TextWidth.legacy(plain);
        if (width == TextWidth.UNKNOWN || width <= max) {
            return plain;
        }
        int dots = TextWidth.legacy("..");
        while (!plain.isEmpty()) {
            plain = plain.substring(0, plain.length() - 1).trim();
            int w = TextWidth.legacy(plain);
            if (w != TextWidth.UNKNOWN && w + dots <= max) {
                return plain + "..";
            }
        }
        return "";
    }
}
