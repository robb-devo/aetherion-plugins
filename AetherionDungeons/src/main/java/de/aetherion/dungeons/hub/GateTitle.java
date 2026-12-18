package de.aetherion.dungeons.hub;

import java.util.Locale;

/**
 * The name over each floor's gate in the Undercroft (Robb 2026-12-18: "den namen über dem eingang bzw tor der dungeons,
 * mit nem wirklich schicken passenden hologram machen"). Two lines on the wall over the arch, in their own light: the
 * floor's number spaced out small, and its name in capitals, bold, in a gradient of the floor's own colours (iron,
 * ice, ember), as the moon gate's name on the lobby hub. Plain legacy text with "§x" hex colours.
 */
final class GateTitle {

    /** A floor's colours: the name runs from {@code from} to {@code to}, the number line is {@code line}. */
    record Look(int from, int to, int line) {
    }

    private static final Look IRON = new Look(0xE4EAF0, 0x8D99A6, 0xA9B4BF);
    private static final Look FROST = new Look(0xF2FDFF, 0x6EC3F0, 0x9AD8F5);
    private static final Look EMBER = new Look(0xFFD98A, 0xE04E26, 0xF0A050);
    private static final Look STONE = new Look(0xEDE3CF, 0xB59F78, 0xC8B796);

    /** Height of one line of a text display at scale 1, in blocks (10 px of 40 a block). */
    static final double LINE = 0.25;

    private GateTitle() {
    }

    /**
     * The name's scale: {@code max}, or smaller so that it stays {@code maxWidth} blocks wide. {@code px} is its
     * measured width (TextWidth; unknown: 7 px a letter, bold).
     */
    static float scale(int px, int letters, double max, double maxWidth) {
        int width = px > 0 ? px : letters * 7;
        return (float) Math.min(max, maxWidth * 40.0 / Math.max(1, width));
    }

    static Look look(int floor) {
        return switch (floor) {
            case 1 -> IRON;
            case 2 -> FROST;
            case 3 -> EMBER;
            default -> STONE;
        };
    }

    /** The name line: capitals, bold, the floor's gradient. */
    static String name(int floor, String name) {
        Look look = look(floor);
        return gradient(name.toUpperCase(Locale.ROOT), look.from(), look.to(), true);
    }

    /** The number line over it: "✦  F L O O R   I I  ✦", spaced out, in the floor's softer colour. */
    static String number(int floor, boolean german) {
        String word = spaced(german ? "EBENE" : "FLOOR") + "   " + spaced(roman(floor));
        return hex(look(floor).line()) + "✦  " + word + "  ✦";
    }

    static String spaced(String word) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            if (i > 0) {
                out.append(' ');
            }
            out.append(word.charAt(i));
        }
        return out.toString();
    }

    static String roman(int n) {
        if (n <= 0 || n >= 40) {
            return Integer.toString(n);
        }
        String[] tens = {"", "X", "XX", "XXX"};
        String[] ones = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
        return tens[n / 10] + ones[n % 10];
    }

    /** Each letter its own colour along the way from {@code from} to {@code to}; spaces keep no colour of their own. */
    static String gradient(String text, int from, int to, boolean bold) {
        StringBuilder out = new StringBuilder();
        int letters = (int) text.chars().filter(c -> c != ' ').count();
        int i = 0;
        for (int k = 0; k < text.length(); k++) {
            char c = text.charAt(k);
            if (c == ' ') {
                out.append(c);
                continue;
            }
            double t = letters <= 1 ? 0 : (double) i / (letters - 1);
            out.append(hex(mix(from, to, t)));
            if (bold) {
                out.append("§l");
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    static int mix(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** "§x§r§r§g§g§b§b". */
    static String hex(int rgb) {
        String h = String.format(Locale.ROOT, "%06x", rgb & 0xFFFFFF);
        StringBuilder out = new StringBuilder("§x");
        for (int i = 0; i < 6; i++) {
            out.append('§').append(h.charAt(i));
        }
        return out.toString();
    }
}
