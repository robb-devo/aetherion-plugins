package de.aetherion.items.hud;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.TextWidth;
import de.aetherion.items.combat.HudGlyphs;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.Locale;
import java.util.Objects;

/**
 * Builds the HUD carrier's title from pack font {@code aetherion:carrier} ({@code tools/gen_carrier.py} owns
 * the art and mirrors every number here).
 *
 * <p>The pen walks in art pixels. Its x is a glyph's left edge; where that lands on screen, and how far down,
 * comes from the glyph's colour ({@link PanelPalette}), which the pack's text shader decodes. {@link #build()}
 * walks back to 0, so the title has no width and the shader always knows where it starts.
 */
final class HudPen {

    static final Key FONT = Key.key("aetherion", "carrier");
    /** The minimap's tiles (gen_minimap.py); it has the carrier's shift glyphs too, so a row of tiles is one run. */
    static final Key MAP_FONT = Key.key("aetherion", "map");
    /** A map tile's advance: 8 px + 1. */
    static final int TILE_ADVANCE = 9;

    static final int PLATE = 0xE700;
    static final int CREST = 0xE704;
    static final int RADAR = 0xE740;
    /** The compass ring with the player's arrow, drawn over the map's tiles (gen_carrier.py CP_RING). */
    static final int RING = 0xE70B;
    private static final int FRAME = 0xE705;
    private static final int[] ICON = {0xE710, 0xE760};
    private static final int MARK = 0xE741;
    /** The way arrow on the mission card, eighths clockwise from straight ahead (gen_carrier.py CP_ARROW). */
    private static final int WAY = 0xE748;
    private static final int LOC = 0xE750;
    private static final int CHIP = 0xE770;
    private static final int[] SMALL = {0xE780, 0xE800};
    private static final int[] BIG = {0xE880, 0xE900};
    /** Card plates for 1..4 text lines and the focus element: gen_carrier.py CP_CARD .. CP_TINY. */
    private static final int[] CARD = {0xE980, 0xE989, 0xE996, 0xEA40};
    private static final int[] ACCENT = {0xE992, 0xE993, 0xE99F, 0xEA49};
    private static final int FOCUS_FRAME = 0xE994;
    private static final int MARKER = 0xE995;
    private static final int TINY = 0xE9A0;
    /** The swing ring round the crosshair: arcs of 0..8 eighths, then the flash ring (gen_carrier.py CP_SWING). */
    private static final int SWING = 0xE9C0;
    /** The screen art, in gen_carrier.py's order from CP_SCREEN (see {@link ScreenArt}). */
    private static final int SCREEN = 0xE9D0;
    static final int SWING_SIZE = 18;
    static final int SWING_FLASH = 9;

    static final int CARD_CAP = 4;
    static final int[] CARD_H = {14, 23, 32, 41};
    static final int FOCUS_W = 120;
    static final int FOCUS_H = 11;
    static final int FOCUS_SOCKET = 11;
    /** A vanilla-font glyph's top sits this many px above a carrier glyph's top of the same colour row. */
    static final int TEXT_RISE = 7;
    /** Vanilla text line pitch. */
    static final int LINE = 9;

    static final int PLATE_W = 124;
    /**
     * The plate glyph grows into the screen corner (gen_carrier.py CORNER_*): it starts this many px left of (and,
     * by its ascent, above) the tile, at the screen edge, and runs an arm past the tile's right edge.
     */
    static final int PLATE_X = -3;
    /** The plate glyph's advance: bleed 3 + tile 124 + arm 36, + 1. */
    static final int PLATE_ADVANCE = 3 + PLATE_W + 36 + 1;
    static final int CREST_W = 26;
    static final int RADAR_W = 64;
    static final int ICON_W = 7;
    static final int LOC_CAP = 8;
    static final int CHIP_CAP = 4;

    enum Frame {
        HP(87), STAMINA(87), XP(87), CD(116), CD_READY(116), CD_DENY(116);

        final int width;

        Frame(int width) {
            this.width = width;
        }
    }

    enum Icon { HEART, HEART_POISON, HEART_WITHER, HEART_FROZEN, HEART_GOLD, SHIELD, COIN, SHARD, HOURGLASS, CHECK, CROSS, STAR, CLOUD, DIVIDER }

    /** Fill strips start one pixel under the frame top they are drawn for. */
    enum Fill {
        HP(0xE720), STAMINA(0xE728), XP(0xE730), CD(0xE738);

        final int base;

        Fill(int base) {
            this.base = base;
        }
    }

    enum Mark {
        QUEST(7), QUEST_UP(7), QUEST_DOWN(7), NPC(5), PARTY(5), BOSS(7), NORTH(7);

        final int size;

        Mark(int size) {
            this.size = size;
        }
    }

    private static final int SMALL_SPACE = 3;
    private static final int BIG_SPACE = 4;

    private final TextComponent.Builder out = Component.text();
    private final StringBuilder run = new StringBuilder();
    private TextColor runColor;
    /** Font of the open run: the carrier, or null for vanilla text. */
    private Key runFont = FONT;
    private boolean runBold;
    private int x;

    HudPen at(int target) {
        if (target != x) {
            // shifts live in the carrier font (and in the map font): a vanilla-text run is closed first
            Key font = MAP_FONT.equals(runFont) && run.length() > 0 ? MAP_FONT : FONT;
            open(font, runColor == null ? TextColor.color(0xFFFFFF) : runColor, false);
            run.append(HudGlyphs.space(target - x));
            x = target;
        }
        return this;
    }

    int x() {
        return x;
    }

    /** One glyph; {@code advance} = its width + 1, as Minecraft measures bitmap glyphs. */
    HudPen glyph(int codepoint, int advance, TextColor place) {
        open(FONT, place, false);
        run.append((char) codepoint);
        x += advance;
        return this;
    }

    /** One tile of the minimap at the pen (font {@link #MAP_FONT}; the code point lies outside the BMP). */
    HudPen tile(int codepoint, TextColor place) {
        open(MAP_FONT, place, false);
        run.appendCodePoint(codepoint);
        x += TILE_ADVANCE;
        return this;
    }

    /**
     * One swatch of the minimap at the pen (font {@link #MAP_FONT}): a plain square of {@code size} px (1..8) in one
     * of the plan paints ({@link MiniMap#swatch}), for maps that are laid out while the game runs (Core HudMap).
     */
    HudPen swatch(int codepoint, int size, TextColor place) {
        open(MAP_FONT, place, false);
        run.appendCodePoint(codepoint);
        x += size + 1;
        return this;
    }

    /**
     * Vanilla-font text (any script, any symbol the default font draws) at the pen, in one colour. Code points the
     * 1.21.1 default font does not have are left out, so the pen always knows where it is.
     */
    HudPen text(String text, TextColor place, boolean bold) {
        if (text == null || text.isEmpty()) {
            return this;
        }
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            int advance = TextWidth.advance(cp);
            if (advance == TextWidth.UNKNOWN || advance <= 0) {
                continue;
            }
            open(null, place, bold);
            run.appendCodePoint(cp);
            x += advance + (bold ? 1 : 0);
        }
        return this;
    }

    /** Width {@link #text} would advance the pen. */
    static int textWidth(String text, boolean bold) {
        if (text == null) {
            return 0;
        }
        int px = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            int advance = TextWidth.advance(cp);
            if (advance != TextWidth.UNKNOWN && advance > 0) {
                px += advance + (bold ? 1 : 0);
            }
        }
        return px;
    }

    /** A card plate for {@code lines} (1..4) text lines, {@code width} px wide (caps included). */
    HudPen card(int lines, int width, TextColor place) {
        return strip(CARD[Math.max(1, Math.min(CARD.length, lines)) - 1], CARD_CAP, width, place);
    }

    /** The family accent bar inside a card's left cap. */
    HudPen accent(int lines, TextColor place) {
        return glyph(ACCENT[Math.max(1, Math.min(ACCENT.length, lines)) - 1], 3, place);
    }

    HudPen focusFrame(TextColor place) {
        return glyph(FOCUS_FRAME, FOCUS_W + 1, place);
    }

    /** One frame of the swing ring: 0..8 = that many eighths of the arc, {@link #SWING_FLASH} = the thick ring. */
    HudPen swing(int frame, TextColor place) {
        return glyph(SWING + Math.max(0, Math.min(SWING_FLASH, frame)), SWING_SIZE + 1, place);
    }

    /** One piece of the screen art: {@code index} from CP_SCREEN, {@code width} its bitmap's width. */
    HudPen screen(int index, int width, TextColor place) {
        return glyph(SCREEN + index, width + 1, place);
    }

    HudPen marker(TextColor place) {
        return glyph(MARKER, 4, place);
    }

    /** A boss-bar family icon (7 px; 9 px boss sigils; 5 px hint marks) in the carrier font. */
    /** The way arrow, {@code direction} 0..7 eighths clockwise from straight ahead (screen up); 7 px wide. */
    HudPen way(int direction, TextColor place) {
        return glyph(WAY + Math.floorMod(direction, 8), 8, place);
    }

    HudPen tiny(BarChrome.Icon icon, TextColor place) {
        int offset = icon.size() == 9 ? 25 : icon.size() == 5 ? 29 : 0;
        return glyph(TINY + offset + icon.index(), icon.size() + 1, place);
    }

    private void open(Key font, TextColor color, boolean bold) {
        if (run.length() > 0 && (!Objects.equals(font, runFont) || !color.equals(runColor) || bold != runBold)) {
            flush();
        }
        runFont = font;
        runColor = color;
        runBold = bold;
    }

    HudPen frame(Frame frame, TextColor place) {
        return glyph(FRAME + frame.ordinal(), frame.width + 1, place);
    }

    /** A 7x7 icon; {@code phase} 1 draws it one pixel lower than the code's row. */
    HudPen icon(Icon icon, int phase, TextColor place) {
        return glyph(ICON[phase & 1] + icon.ordinal(), ICON_W + 1, place);
    }

    HudPen mark(Mark mark, TextColor place) {
        return glyph(MARK + mark.ordinal(), mark.size + 1, place);
    }

    /** {@code px} wide fill from the pen, out of power-of-two strips. */
    HudPen fill(Fill fill, int px, TextColor place) {
        int left = Math.max(0, px);
        for (int bit = 6; bit >= 0 && left > 0; bit--) {
            int step = 1 << bit;
            while (left >= step) {
                int from = x;
                glyph(fill.base + bit, step + 1, place);
                at(from + step);
                left -= step;
            }
        }
        return this;
    }

    /** Location plate {@code width} px wide (caps included). */
    HudPen plate(int width, TextColor place) {
        return strip(LOC, LOC_CAP, width, place);
    }

    /** Small chip {@code width} px wide (caps included). */
    HudPen chip(int width, TextColor place) {
        return strip(CHIP, CHIP_CAP, width, place);
    }

    private HudPen strip(int base, int cap, int width, TextColor place) {
        int x0 = x;
        glyph(base, cap + 1, place);
        at(x0 + cap);
        int mid = Math.max(0, width - 2 * cap);
        for (int bit = 6; bit >= 0 && mid > 0; bit--) {
            int step = 1 << bit;
            while (mid >= step) {
                int from = x;
                glyph(base + 2 + bit, step + 1, place);
                at(from + step);
                mid -= step;
            }
        }
        at(x0 + Math.max(width, 2 * cap) - cap);
        return glyph(base + 1, cap + 1, place);
    }

    /** 3x5 caps and digits ({@link HudGlyphs#label} alphabet). */
    HudPen small(String text, int phase, TextColor place) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                at(x + SMALL_SPACE);
            } else if (c >= 0x21 && c < 0x80 && HudGlyphs.drawable(c)) {
                glyph(SMALL[phase & 1] + (c - 0x20), HudGlyphs.core(c) + 3, place);
                at(x - 2);
            }
        }
        return this;
    }

    /** 5x7 caps and digits, the menu-title lettering. */
    HudPen big(String text, int phase, TextColor place) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                at(x + BIG_SPACE);
            } else if (bigDrawable(c)) {
                glyph(BIG[phase & 1] + (c - 0x20), bigCore(c) + 3, place);
                at(x - 2);
            }
        }
        return this;
    }

    static int smallWidth(String text) {
        return HudGlyphs.width(text);
    }

    /** Painted width of a 5x7 string, shadow column included. */
    static int bigWidth(String text) {
        if (text.isEmpty()) {
            return 0;
        }
        int px = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            px += c == ' ' ? BIG_SPACE : bigCore(c) + 1;
        }
        return px + 1;
    }

    static boolean bigDrawable(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || "'-.()".indexOf(c) >= 0;
    }

    static int bigCore(char c) {
        return switch (c) {
            case '\'', '.' -> 1;
            case '(', ')' -> 2;
            case 'I', '-', '1' -> 3;
            default -> 5;
        };
    }

    /** Upper case in the 5x7 alphabet: umlauts folded, anything else dropped, runs of spaces kept single. */
    static String bigLabel(String raw) {
        if (raw == null) {
            return "";
        }
        if (de.aetherion.items.world.HollowPlace.cipher(raw)) {
            return cipher(bigLabel(raw.substring(2)), System.currentTimeMillis() / CIPHER_FRAME_MS);
        }
        String up = raw.toUpperCase(Locale.ROOT)
                .replace("Ä", "A").replace("Ö", "O").replace("Ü", "U").replace("ß", "SS");
        StringBuilder out = new StringBuilder(up.length());
        for (int i = 0; i < up.length(); i++) {
            char c = up.charAt(i);
            if (c == ' ' || c == '_') {
                if (out.length() > 0 && out.charAt(out.length() - 1) != ' ') {
                    out.append(' ');
                }
            } else if (bigDrawable(c)) {
                out.append(c);
            }
        }
        return out.toString().trim();
    }

    /** How long one frame of a cipher name stands before its glyphs change, ms. */
    static final long CIPHER_FRAME_MS = 90;
    /** The glyphs a cipher draws from: only the full-width ones, so the plate does not twitch in width. */
    private static final String CIPHER_GLYPHS = "ABCDEFGHJKLMNOPQRSTUVWXYZ023456789";

    /**
     * A name nobody may read (the Hollow, 2026-12-18): every letter of {@code label} becomes a random glyph, new each
     * {@code frame}, spaces stay, so the words keep their shape and flicker like the game's obfuscated text.
     */
    static String cipher(String label, long frame) {
        StringBuilder out = new StringBuilder(label.length());
        for (int i = 0; i < label.length(); i++) {
            char c = label.charAt(i);
            if (c == ' ') {
                out.append(c);
                continue;
            }
            long h = (frame * 0x9E3779B97F4A7C15L) ^ ((i + 1) * 0xC2B2AE3D27D4EB4FL);
            h ^= h >>> 29;
            h *= 0xBF58476D1CE4E5B9L;
            h ^= h >>> 32;
            out.append(CIPHER_GLYPHS.charAt((int) Math.floorMod(h, (long) CIPHER_GLYPHS.length())));
        }
        return out.toString();
    }

    /** Longest prefix of a 5x7 string that fits {@code px}. */
    static String bigFit(String text, int px) {
        String out = text;
        while (!out.isEmpty() && bigWidth(out) > px) {
            out = out.substring(0, out.length() - 1).stripTrailing();
        }
        return out;
    }

    Component build() {
        at(0);
        flush();
        return out.build();
    }

    private void flush() {
        if (run.length() == 0) {
            return;
        }
        TextComponent.Builder part = Component.text().content(run.toString())
                .color(runColor == null ? TextColor.color(0xFFFFFF) : runColor);
        if (runFont != null) {
            part.font(runFont);
        }
        if (runBold) {
            part.decoration(TextDecoration.BOLD, true);
        }
        out.append(part.build());
        run.setLength(0);
    }
}
