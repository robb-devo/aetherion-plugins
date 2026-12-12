package de.aetherion.core.api;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * What a page of the book is, kept beside its title (2026-12-12, the Journal's motion). A title is only glyphs and
 * words; to turn a page instead of swapping it, {@link PageMotion} has to know which page of the book a title is
 * (which chapter, how deep, which neighbour) and be able to draw it again: in motion, and in the reader's language.
 *
 * <p>{@link JournalPage} registers every page it draws here and writes a token into the title: four glyphs without
 * width ({@code 0xE5E0..0xE5EF} in {@code aetherion:kit}, gen_journal_art.py {@code TOKEN}). The token survives the
 * legacy string a title becomes on its way through Bukkit, so the wire finds the page again. Pages are kept by
 * value: the same page drawn twice has the same token, and a page that is still being sent is never forgotten
 * (the least recently used go first).
 */
final class PageMeta {

    /** A page of the book as data. Implementations are records: equal content is the same page. */
    interface Page {

        /** A chapter's spread (true) or a sub-page (false). */
        boolean spread();

        /**
         * A page over the whole window (the Journal's home: the chest's rows and the inventory rows under it,
         * hidden by {@link InventoryVeil}). Such a page has no second page to turn onto: its neighbours glide.
         */
        default boolean window() {
            return false;
        }

        /**
         * The way to this page from the book's root, in words that do not depend on the reader's language: a
         * spread is {@code [#CHAPTER]}, a sub-page {@code [#CHAPTER, shop, boosts]}.
         */
        List<String> path();

        /** Where the page lies among its neighbours (a ribbon's column, a tab's slot, a page number), or -1. */
        int order();

        /**
         * The page as one title.
         *
         * @param brush how it is drawn this time (still, or with what moves marked for the text shader)
         * @param words the reader's language for the plate and the way, or null for the page's own
         */
        Component draw(PageMotion.Brush brush, UnaryOperator<String> words);

        /**
         * Only what is written on the page (marks, lines, the plate, the way), without the book itself. With the
         * brush of a page that leaves ({@link PageMotion.Brush#leaving}): what the next page does not keep.
         */
        void content(Run run, PageMotion.Brush brush, UnaryOperator<String> words);

        /** Only the title plate, in {@code colour} (the plate of the page a window leaves, fading). */
        void plate(Run run, TextColor colour, UnaryOperator<String> words);

        /** What tells this page's plate from another's. */
        String plateKey(UnaryOperator<String> words);
    }

    static final int TOKEN = 0xE5E0;
    private static final int TOKEN_LENGTH = 4;
    private static final int CAPACITY = 8192;

    private static final LinkedHashMap<Page, Integer> IDS = new LinkedHashMap<>(256, 0.75f, true);
    private static final Map<Integer, Page> PAGES = new HashMap<>();
    private static int next;

    private PageMeta() {
    }

    /** The token of {@code page}: four glyphs without width, to be written into its title. */
    static String token(Page page) {
        int id;
        synchronized (IDS) {
            Integer known = IDS.get(page);
            if (known != null) {
                id = known;
            } else {
                if (IDS.size() >= CAPACITY) {
                    Iterator<Map.Entry<Page, Integer>> oldest = IDS.entrySet().iterator();
                    PAGES.remove(oldest.next().getValue());
                    oldest.remove();
                }
                do {
                    next = (next + 1) & 0xFFFF;
                } while (PAGES.containsKey(next));
                id = next;
                IDS.put(page, id);
                PAGES.put(id, page);
            }
        }
        char[] out = new char[TOKEN_LENGTH];
        for (int i = 0; i < TOKEN_LENGTH; i++) {
            out[i] = (char) (TOKEN + ((id >> (4 * (TOKEN_LENGTH - 1 - i))) & 15));
        }
        return new String(out);
    }

    /** The page whose token stands in {@code title}, or null. */
    static Page find(Component title) {
        if (title == null) {
            return null;
        }
        StringBuilder text = new StringBuilder();
        collect(title, text);
        int run = 0;
        int id = 0;
        for (int i = 0; i < text.length(); i++) {
            int digit = text.charAt(i) - TOKEN;
            if (digit < 0 || digit > 15) {
                run = 0;
                id = 0;
                continue;
            }
            id = (id << 4) | digit;
            if (++run == TOKEN_LENGTH) {
                synchronized (IDS) {
                    Page page = PAGES.get(id);
                    if (page != null) {
                        IDS.get(page);      // still in use: the last to be forgotten
                    }
                    return page;
                }
            }
        }
        return null;
    }

    private static void collect(Component node, StringBuilder out) {
        if (node instanceof TextComponent text) {
            out.append(text.content());
        }
        for (Component child : node.children()) {
            collect(child, out);
        }
    }

    /**
     * A title being written: glyphs and words one after the other, each in a colour (and a font, for words), the
     * cursor in GUI x as in {@link ChromePage}. Neighbours in the same colour and font become one piece.
     */
    static final class Run {
        private final TextComponent.Builder out = Component.text();
        private final StringBuilder piece = new StringBuilder();
        private TextColor colour;
        private Key font;
        final int[] cursor = {8};

        private void style(TextColor nextColour, Key nextFont) {
            if (piece.length() > 0 && (!nextColour.equals(colour) || !java.util.Objects.equals(nextFont, font))) {
                flush();
            }
            colour = nextColour;
            font = nextFont;
        }

        private void flush() {
            if (piece.length() > 0) {
                TextComponent text = Component.text(piece.toString(), colour);
                out.append(font == null ? text : text.font(font));
                piece.setLength(0);
            }
        }

        /** One glyph of the kit at GUI x. */
        void glyph(int x, int codePoint, int advance, TextColor glyphColour) {
            if (glyphColour == null) {
                return;
            }
            style(glyphColour, null);
            ChromePage.moveTo(piece, cursor, x);
            piece.append((char) codePoint);
            cursor[0] += advance;
        }

        /** Glyphs written by a helper that moves the cursor itself ({@link ChromePage#plate}). */
        StringBuilder art(TextColor glyphColour) {
            style(glyphColour, null);
            return piece;
        }

        /** Words at GUI x in a font of the pack; the move to x stays in the art's colour and font. */
        void words(int x, String text, int width, TextColor ink, Key textFont) {
            if (ink == null) {
                return;
            }
            style(JournalPage.WHITE, null);
            ChromePage.moveTo(piece, cursor, x);
            style(ink, textFont);
            piece.append(text);
            cursor[0] = x + width;
        }

        /** Glyphs without width, in the art's colour. */
        void raw(String glyphs) {
            style(JournalPage.WHITE, null);
            piece.append(glyphs);
        }

        Component build() {
            flush();
            return out.build();
        }
    }
}
