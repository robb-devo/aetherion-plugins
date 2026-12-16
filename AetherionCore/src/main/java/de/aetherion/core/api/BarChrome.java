package de.aetherion.core.api;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Typed frames for the top-of-screen boss bars (pack glyphs, see {@code AetherionItems/tools/gen_bars.py}).
 *
 * <p>Vanilla 1.21.1 draws a bar at {@code guiWidth/2 - 91} and then its title, centred, 9px above it. A title
 * that starts with a run of net-zero glyphs (space shifts, a frame, an icon) can therefore paint straight onto
 * the bar: the shifts are worked out from the title's exact width ({@link TextWidth}), so the frame sits on the
 * bar at every GUI scale and window size. The text itself is untouched and stays centred.
 *
 * <ul>
 *   <li>{@link Family} picks the frame (boss medallions, quest scroll socket, event banner, ...),</li>
 *   <li>{@link Icon} fills the family's socket,</li>
 *   <li>bar colour stays the state (HP, thirds, hot / slipping); PINK is the ghost hairline used by hints.</li>
 * </ul>
 *
 * If the width can't be known exactly (a glyph outside the vanilla pages) or the pack glyphs are switched off,
 * the title goes out unchanged.
 */
public final class BarChrome {

    private static final int BAR_W = 182;
    private static final int HALF_BAR = 91;
    private static final char FRAME_BASE = '';
    private static final char NEG = '';
    private static final char POS = '';
    /** Largest single shift glyph is 2^8. */
    private static final int SHIFT_BITS = 8;

    private static volatile boolean enabled = true;

    private BarChrome() {
    }

    /** One frame language per kind of bar. Caps are the px the frame reaches past the bar's ends. */
    public enum Family {
        /** Epic: gold rails, medallion with the boss sigil on the left, a ruby on the right. */
        BOSS(0, 20, 20, -10),
        /** Second bar under a boss (Helios' movement bar): thin gold rails, brackets, no medallion. */
        PHASE(1, 3, 3, -2),
        /** Bronze rails, scroll socket. */
        QUEST(2, 13, 4, -8),
        /** No frame at all: a small dim icon by the ghost hairline. */
        HINT(-1, 0, 0, -7),
        /** Loud and temporary: amber hazard rails, banner socket, pennant. */
        EVENT(3, 15, 7, -9),
        /** Rhythmic mini-games: teal rails, round socket, beat dot. */
        GATHER(4, 13, 8, -8),
        /** Calm: one leaf rail under the bar, octagon badge. */
        ISLAND(5, 14, 5, -8),
        /** Studded stone rails, gate arch socket. */
        DUNGEON(6, 13, 5, -8),
        /** Crafting rites (millstone, blueprint forge): dotted arcane rails, rune circle. */
        RITUAL(7, 15, 7, -9);

        final int frame;
        final int capLeft;
        final int capRight;
        final int socketCentre;

        Family(int frame, int capLeft, int capRight, int socketCentre) {
            this.frame = frame;
            this.capLeft = capLeft;
            this.capRight = capRight;
            this.socketCentre = socketCentre;
        }

        /** The family whose frame glyph this is, or null. */
        public static Family byGlyph(char glyph) {
            for (Family family : values()) {
                if (family.frame >= 0 && glyph == FRAME_BASE + family.frame) {
                    return family;
                }
            }
            return null;
        }
    }

    /** True for every glyph a chrome run is made of (frames, icons, shifts): pack-only, never text. */
    public static boolean chromeGlyph(int codePoint) {
        return codePoint >= FRAME_BASE && codePoint < FRAME_BASE + 0xA0;
    }

    /** Socket icons. 9px boss sigils, 7px family icons, 5px quiet hint marks. */
    public enum Icon {
        SKULL(9, 0), SUN(9, 1), CROWN(9, 2), SIGIL(9, 3),

        QUEST(7, 0), QUEST_READY(7, 1), QUEST_SPECIAL(7, 2),
        WHEAT(7, 3), PICK(7, 4), FISH(7, 5), LEAF(7, 6), BIRD(7, 7),
        BOBBER(7, 8), AXE(7, 9), CRYSTAL(7, 10), COMPASS(7, 11), PAW(7, 12),
        HOUSE(7, 13), FLAG(7, 14), STAR(7, 15), WARN(7, 16), ARROW(7, 17), EYE(7, 18),
        GATE(7, 19), GATE_OPEN(7, 20), CHAMBER(7, 21),
        MILL(7, 22), ANVIL(7, 23), HOURGLASS(7, 24),

        HINT(5, 0), HINT_HERE(5, 1), HINT_AWAY(5, 2);

        final int size;
        final char glyph;

        Icon(int size, int index) {
            this.size = size;
            this.glyph = (char) ((size == 9 ? 0xE940 : size == 5 ? 0xE950 : 0xE920) + index);
        }

        /** 9 (boss sigils), 7 (family icons) or 5 (quiet hint marks). */
        public int size() {
            return size;
        }

        /** Position among the icons of its size (the art sheets in {@code gen_bars.py} keep this order). */
        public int index() {
            return glyph - (size == 9 ? 0xE940 : size == 5 ? 0xE950 : 0xE920);
        }

        /** The icon this title glyph draws, or null. */
        public static Icon byGlyph(char glyph) {
            for (Icon icon : values()) {
                if (icon.glyph == glyph) {
                    return icon;
                }
            }
            return null;
        }
    }

    /* ------------------------------------------------------------------ boss plates */

    /**
     * A top bar of its own for one boss (pack art: {@code AetherionItems/tools/gen_boss_plates.py}). Unlike a
     * {@link Family} frame, a plate is painted completely by the title: the sunk track, the health as strips in the
     * boss's colour, the frame with its emblem over it. The bar that carries it must be the clear one
     * ({@code BLUE}, solid, progress 0: the HUD carrier's kind), so nothing of the game's own bar shows through.
     */
    public enum Plate {
        /** Bridge Troll: gold rails, the holed toll coin, a stack of coins, chains with a coin on each. */
        TROLL(0, 0xFFD95A, 0xFF9A2E),
        /** Hollow Lurker: ink and sculk, the slit eye, a fang, and it drips. */
        LURKER(1, 0x28D6CC, 0x9AFFF4),
        /** McNugget: straw rails, the cracked egg under a tiny crown, feathers. */
        NUGGET(2, 0xFFB01F, 0xFF6A2E),
        /** Skuldugery: the whole bar is a charred arrow, a skull at the nock, embers falling. */
        ARCHER(3, 0xFF8A2A, 0xFF3B1E),
        /** Pathwarden: steel, azure on one side and crimson on the other, the scales, a blade. */
        WARDEN(4, 0x50B4FF, 0xDC2837),
        /** Hollow Sun: steel and gold, a sun with nothing in its middle, the mace; violet once it collapses. */
        SUN(5, 0xFFC85A, 0xB98AFF),
        /** Seraphine: porcelain and gold thread, her face, a needle; red once the strings are cut. */
        SAINT(6, 0xF0D9A8, 0xE83A4A),
        /** The Herald: sun-steel, the helm with its slit of light, a blade edged in gold. */
        HERALD(7, 0xFFD070, 0xFF8A2A),
        /** Helios: gold and white fire, the mask under its crown of rays; the eclipse turns it violet. */
        HELIOS(8, 0xFFE9A0, 0x9A4DFF),
        /** The Unbroken: carved rock and the seam of violet where it broke. */
        UNBROKEN(9, 0xB98AFF, 0xE6D4FF),
        /** Nihil: the void with stars in it, an eye that opens, fangs. */
        NIHIL(10, 0x8D4DFF, 0xE04DFF),
        /** Aetherion: black scales with embers in the seams, the horned head, a wing. */
        AETHERION(11, 0xFF7A1E, 0xFF3B1E),
        /** The Sentinel: a barred window with tallow light behind it, the padlock, the brass key; red at Lockdown. */
        SENTINEL(12, 0xFFB44A, 0xFF5A36),
        /** The Frostbound: lake ice with cracks in it, the great helm, the glaive, icicles; deep blue once the rime is off him. */
        FROSTBOUND(13, 0x9FD8FF, 0x4A7DFF),
        /** The Ashen Sovereign: ash and blackened gilt, the crown on its cushion, the greatsword; ember once he burns. */
        SOVEREIGN(14, 0xE9C46A, 0xFF7A1E);

        final char under;
        final char over;
        final int rgb;
        final int lateRgb;

        Plate(int index, int rgb, int lateRgb) {
            // The first five stand on plates.png up to the pip; the Exile's seven on plates_exile.png after it,
            // the Deep's on plates_deep.png right behind those (three bosses, E979 .. E97E).
            int base = index < 5 ? PLATE_BASE + index * 2 : PLATE_EXILE + (index - 5) * 2;
            this.under = (char) base;
            this.over = (char) (base + 1);
            this.rgb = rgb;
            this.lateRgb = lateRgb;
        }

        /** The colour of its health, {@code late} once the fight has turned. */
        public int rgb(boolean late) {
            return late ? lateRgb : rgb;
        }
    }

    private static final char PLATE_BASE = '\uE960';
    private static final char PLATE_FILL = '\uE958';
    private static final char PLATE_PIP = '\uE96A';
    private static final char PLATE_EXILE = '\uE96B';
    private static final char PLATE_LAST = '\uE97E';
    /** Px a plate reaches past each end of the bar, and what its two glyphs advance. */
    private static final int PLATE_CAP = 34;
    private static final int PLATE_ADVANCE = PLATE_CAP + BAR_W + PLATE_CAP + 1;
    /** What a hit just took stays lit in this colour for a beat. */
    private static final int PLATE_LAG_RGB = 0xF4F0E6;

    /** True for the glyphs only a plate uses (HudTop reads such a bar as a boss bar). */
    public static boolean plateGlyph(int codePoint) {
        return codePoint >= PLATE_FILL && codePoint <= PLATE_LAST;
    }

    /**
     * A {@code §}-coded title that paints the plate and then says {@code title}; null when the plate cannot be
     * drawn (pack glyphs off, a title whose width is not known): the caller then shows its bar the old way.
     *
     * @param health the share of the bar that is filled, 0..1
     * @param lag    the share that was filled a moment ago (the part past {@code health} is lit pale), 0..1
     * @param rgb    the fill's colour ({@link Plate#rgb(boolean)}, or a flash)
     * @param pips   shares of the bar where a phase starts (a small marker on the rails), may be empty
     */
    public static String plate(Plate plate, String title, double health, double lag, int rgb, double... pips) {
        String safe = title == null ? "" : title;
        if (!enabled || plate == null) {
            return null;
        }
        int width = TextWidth.legacy(safe);
        if (width == TextWidth.UNKNOWN) {
            return null;
        }
        int fill = px(health);
        int pale = Math.max(fill, px(lag));
        StringBuilder out = new StringBuilder(96 + safe.length());
        int start = HALF_BAR - width / 2;
        int pen = start;
        out.append("§f");
        pen = stamp(out, pen, -PLATE_CAP, plate.under, PLATE_ADVANCE);
        if (pale > fill) {
            hex(out, PLATE_LAG_RGB);
            pen = strips(out, pen, pale);
        }
        if (fill > 0) {
            hex(out, rgb);
            pen = strips(out, pen, fill);
        }
        out.append("§f");
        pen = stamp(out, pen, -PLATE_CAP, plate.over, PLATE_ADVANCE);
        if (pips != null) {
            for (double pip : pips) {
                int x = px(pip);
                if (x > 2 && x < BAR_W - 2) {
                    pen = stamp(out, pen, x - 2, PLATE_PIP, 4);
                }
            }
        }
        shift(out, start - pen);
        return out.append("§r").append(safe).toString();
    }

    private static int px(double share) {
        return (int) Math.round(Math.max(0.0, Math.min(1.0, Double.isNaN(share) ? 0.0 : share)) * BAR_W);
    }

    /** One glyph with its left edge at bar px {@code x}; returns the pen after it. */
    private static int stamp(StringBuilder out, int pen, int x, char glyph, int advance) {
        shift(out, x - pen);
        out.append(glyph);
        return x + advance;
    }

    /** Strips from the bar's left end, {@code px} wide in sum (1, 2, 4 ... 128; each advances its width + 1). */
    private static int strips(StringBuilder out, int pen, int px) {
        int x = 0;
        for (int bit = 7; bit >= 0; bit--) {
            int w = 1 << bit;
            if ((px & w) != 0) {
                pen = stamp(out, pen, x, (char) (PLATE_FILL + bit), w + 1);
                x += w;
            }
        }
        return pen;
    }

    private static void hex(StringBuilder out, int rgb) {
        out.append('§').append('x');
        for (int shiftBits = 20; shiftBits >= 0; shiftBits -= 4) {
            out.append('§').append(Character.forDigit((rgb >> shiftBits) & 0xF, 16));
        }
    }

    /** Off = every title goes out unchanged (served pack older than the plugins). */
    public static void enabled(boolean on) {
        enabled = on;
    }

    public static boolean enabled() {
        return enabled;
    }

    /** A {@code §}-coded title with the family frame and icon in front. */
    public static String legacy(Family family, Icon icon, String title) {
        String safe = title == null ? "" : title;
        if (!enabled || family == null) {
            return safe;
        }
        int width = TextWidth.legacy(safe);
        if (width == TextWidth.UNKNOWN) {
            return safe;
        }
        return "§f" + prefix(family, icon, width) + "§r" + safe;
    }

    /** Same for a component title; its own style stays on its own subtree. */
    public static Component component(Family family, Icon icon, Component title) {
        Component safe = title == null ? Component.empty() : title;
        if (!enabled || family == null) {
            return safe;
        }
        int width = TextWidth.of(safe);
        if (width == TextWidth.UNKNOWN) {
            return safe;
        }
        Component chrome = Component.text(prefix(family, icon, width), NamedTextColor.WHITE)
                .decoration(TextDecoration.BOLD, false);
        return Component.text().append(chrome).append(safe).build();
    }

    /**
     * Net-zero glyph run. Positions are in bar pixels (0 = the bar's left end): the title pen starts at
     * {@code 91 - width/2}, the same integer maths the client uses for both bar and title.
     */
    static String prefix(Family family, Icon icon, int titleWidth) {
        StringBuilder out = new StringBuilder(24);
        int start = HALF_BAR - titleWidth / 2;
        int pen = start;
        if (family.frame >= 0) {
            int left = -family.capLeft;
            shift(out, left - pen);
            out.append((char) (FRAME_BASE + family.frame));
            pen = left + family.capLeft + BAR_W + family.capRight + 1;
        }
        if (icon != null) {
            int left = family.socketCentre - icon.size / 2;
            shift(out, left - pen);
            out.append(icon.glyph);
            pen = left + icon.size + 1;
        }
        shift(out, start - pen);
        return out.toString();
    }

    private static void shift(StringBuilder out, int px) {
        char base = px < 0 ? NEG : POS;
        int left = Math.abs(px);
        while (left > 0) {
            int bit = Math.min(SHIFT_BITS, 31 - Integer.numberOfLeadingZeros(left));
            out.append((char) (base + bit));
            left -= 1 << bit;
        }
    }
}
