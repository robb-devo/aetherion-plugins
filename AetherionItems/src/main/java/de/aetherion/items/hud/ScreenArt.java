package de.aetherion.items.hud;

import de.aetherion.core.api.HudStage;

/**
 * The HUD's two pieces that go over the whole picture (Core {@link HudStage} keeps who sees which): the film frame
 * and the place banner. Both are carrier glyphs like the rest of the HUD; their colour tells the pack's text shader
 * which corner, edge or middle of the screen they belong to and how far to stretch or fade them
 * ({@link PanelPalette#screen}), so they fit every window and every GUI scale. {@code tools/gen_carrier.py} owns
 * the art and mirrors the numbers here.
 */
final class ScreenArt {

    /** Art in gen_carrier.py's order from CP_SCREEN. */
    private static final int CORNER_TL = 0;
    private static final int CORNER_TR = 1;
    private static final int CORNER_BL = 2;
    private static final int CORNER_BR = 3;
    private static final int EDGE_TOP = 4;
    private static final int EDGE_BOTTOM = 5;
    private static final int EDGE_LEFT = 6;
    private static final int EDGE_RIGHT = 7;
    private static final int PENDANT_TOP = 8;
    private static final int PENDANT_BOTTOM = 9;
    private static final int SHADE_TOP = 10;
    private static final int SHADE_BOTTOM = 11;
    private static final int BANNER_SHADE = 12;
    private static final int BANNER_LINE_TOP = 13;
    private static final int BANNER_LINE_BOTTOM = 14;
    private static final int BANNER_GEM = 15;
    /** The level-up flare (gen_carrier.py: burst_0..3, then the rays), drawn at twice the size round the name. */
    private static final int BURST = 16;
    private static final int[] BURST_W = {35, 49, 65, 81};
    private static final int RAYS = 20;
    private static final int RAYS_W = 63;
    /** The caption's own line, gem and cloud (the banner's, lifted onto the caption's grid). */
    private static final int CAPTION_LINE_TOP = 21;
    private static final int CAPTION_LINE_LOW = 22;
    private static final int CAPTION_GEM = 23;
    private static final int CAPTION_SHADE = 24;

    /**
     * The scroll (gen_carrier.py: SCROLL_*): its first frames (rolled up, a little open), then the open one laid from
     * a top, as many slices of paper as the words need and a foot, and the time bar's pieces of 1, 2, 4 .. 128 px.
     * Every piece is drawn at its own y ({@link PanelPalette#scroll}).
     */
    private static final int SCROLL = 25;
    private static final int SCROLL_FRAMES = 4;
    private static final int SCROLL_TOP = 28;
    private static final int SCROLL_SLICE = 29;
    private static final int SCROLL_FOOT = 30;
    private static final int SCROLL_RULE = 31;
    private static final int SCROLL_BAR = 32;
    private static final int SCROLL_BAR_BITS = 8;
    private static final int SCROLL_W = 256;
    private static final int SCROLL_TOP_H = 34;
    private static final int SCROLL_SLICE_H = 12;
    /** Rows of the scroll, px under its top; vanilla text sits HudPen.TEXT_RISE higher than its row. */
    private static final int SCROLL_HEAD_Y = 16;
    private static final int SCROLL_TITLE_Y = 28;
    private static final int SCROLL_RULE_Y = 32;
    private static final int SCROLL_LINE_Y = 44;
    /** The time bar runs along the foot: this many px above the lower rod's top, and this wide at full time. */
    private static final int SCROLL_BAR_UP = 7;
    private static final int SCROLL_FOOT_PAPER = 12;
    /** The title takes at most this many lines. */
    private static final int SCROLL_TITLE_LINES = 2;
    private static final int SCROLL_BAR_PX = 160;
    /** The paper holds at least this many lines (it never gets smaller than the two it was drawn for). */
    private static final int SCROLL_MIN_LINES = 2;
    /** The widest line on the paper, and where the countdown ends (px right of the middle). */
    static final int SCROLL_TEXT_MAX = HudStage.SCROLL_TEXT_PX;
    private static final int SCROLL_COUNT_X = SCROLL_TEXT_MAX / 2;

    private static final int CORNER = 32;
    private static final int STRIP = 64;
    private static final int SHADE_W = 256;
    private static final int EDGE_THICK = 4;
    private static final int PENDANT_W = 41;
    private static final int GEM_W = 9;

    /** The banner: ticks to draw itself in, and the tick from which it is taken away. */
    private static final int BANNER_IN = 10;
    private static final int BANNER_OUT = HudStage.BANNER_TICKS - 12;
    /** Rows of the banner, px under its top: the name (twice the size), the gem on the lower line, the line under. */
    private static final int NAME_Y = 12;
    private static final int GEM_Y = 32;
    private static final int SUB_Y = 40;
    /** The widest name the banner draws, in the 5x7 lettering's own px (it is drawn at twice that). */
    static final int NAME_MAX = 112;
    /** The widest name at the HUD's own size, and its row. */
    private static final int NAME_WIDE = 216;
    private static final int NAME_SMALL_Y = 16;

    private static final int W = PanelPalette.WHITE;

    /** The caption: its lines wrap at this many px, and it takes this many ticks to come up. */
    private static final int CAPTION_WRAP = 300;
    private static final int CAPTION_IN = 8;
    /**
     * Rows of the caption in 6 GUI px steps up from the bottom (the shader's mode 9 with p >= 4: GUI px, so they
     * hold at every GUI scale). Robb 2026-12-06: two rows ran into vanilla's held-item name (59..50 GUI px up).
     * Now the whole caption sits over it: the low line at 64, the rows at 90 / 78 (one row at 84), the top line
     * at 97. The short line (the action bar's place) stays at 48..40, under the name.
     */
    private static final int CAP_CLOUD = 15;
    private static final int CAP_LINE_TOP = 15;
    private static final int CAP_LINE_LOW = 10;
    private static final int CAP_GEM = 10;
    private static final int CAP_ONE = 12;
    private static final int CAP_FIRST = 13;
    private static final int CAP_SECOND = 11;
    /** The short line at the bottom and its cloud. */
    private static final int LANE_ROW = 6;
    private static final int LANE_CLOUD = 10;

    private ScreenArt() {
    }

    /**
     * The film frame. {@code age} is ticks since the film opened (it fades in and its shades slide in), or negative
     * while it leaves, {@code gone} ticks after the film closed.
     */
    static void film(HudPen pen, int age, int gone) {
        int fade;
        int slide;
        if (age >= 0) {
            fade = Math.max(0, 3 - age / 2);
            slide = Math.min(15, 3 + age * 2);
        } else {
            fade = Math.min(3, 1 + gone / 2);
            slide = Math.max(0, 15 - gone * 3);
        }
        // the letterbox shades first: the frame lies on them
        pen.at(-SHADE_W / 2).screen(SHADE_TOP, SHADE_W, PanelPalette.screen(PanelPalette.SHADE_TOP, slide, 0, W));
        pen.at(-SHADE_W / 2).screen(SHADE_BOTTOM, SHADE_W, PanelPalette.screen(PanelPalette.SHADE_BOTTOM, slide, 0, W));
        pen.at(-STRIP / 2).screen(EDGE_TOP, STRIP, PanelPalette.screen(PanelPalette.EDGE_TOP, 0, fade, W));
        pen.at(-STRIP / 2).screen(EDGE_BOTTOM, STRIP, PanelPalette.screen(PanelPalette.EDGE_BOTTOM, 1, fade, W));
        pen.at(0).screen(EDGE_LEFT, EDGE_THICK, PanelPalette.screen(PanelPalette.EDGE_LEFT, 0, fade, W));
        pen.at(-EDGE_THICK).screen(EDGE_RIGHT, EDGE_THICK, PanelPalette.screen(PanelPalette.EDGE_RIGHT, 0, fade, W));
        pen.at(0).screen(CORNER_TL, CORNER, PanelPalette.screen(PanelPalette.AT_TOP_LEFT, 0, fade, W));
        pen.at(-CORNER).screen(CORNER_TR, CORNER, PanelPalette.screen(PanelPalette.AT_TOP_RIGHT, 0, fade, W));
        pen.at(0).screen(CORNER_BL, CORNER, PanelPalette.screen(PanelPalette.AT_BOTTOM_LEFT, CORNER / 4, fade, W));
        pen.at(-CORNER).screen(CORNER_BR, CORNER, PanelPalette.screen(PanelPalette.AT_BOTTOM_RIGHT, CORNER / 4, fade, W));
        pen.at(-PENDANT_W / 2).screen(PENDANT_TOP, PENDANT_W, PanelPalette.screen(PanelPalette.MID_TOP, 0, fade, W));
        pen.at(-PENDANT_W / 2).screen(PENDANT_BOTTOM, PENDANT_W, PanelPalette.screen(PanelPalette.MID_BOTTOM, 3, fade, W));
    }

    /**
     * The place banner at {@code age} ticks: a soft dark cloud and two gilded lines grow out of the middle, the
     * name is written between them letter by letter at twice the HUD's lettering, a gem sets itself on the lower
     * line, the line under it follows; in its last ticks all of it fades and the lines draw back. True while
     * something of it still moves (the caller repaints every tick then).
     */
    static boolean banner(HudPen pen, String title, String subtitle, int age) {
        return banner(pen, title, subtitle, age, false);
    }

    /**
     * The banner; {@code burst} (a level up) adds the flare behind the name: a gold ring that flares out from it in
     * a few ticks and fades, then rays that stay round the name while the banner stands.
     */
    static boolean banner(HudPen pen, String title, String subtitle, int age, boolean burst) {
        if (age < 0 || age >= HudStage.BANNER_TICKS) {
            return false;
        }
        String label = HudPen.bigLabel(title);
        // a name too long for the large lettering is written at the HUD's own size instead of being cut
        boolean large = HudPen.bigWidth(label) <= NAME_MAX;
        String name = large ? label : HudPen.bigFit(label, NAME_WIDE);
        if (name.isEmpty()) {
            return false;
        }
        boolean leaving = age >= BANNER_OUT;
        int out = leaving ? Math.min(3, 1 + (age - BANNER_OUT) / 3) : 0;
        double open = leaving ? 1.0 - (age - BANNER_OUT) / 12.0
                : age >= BANNER_IN ? 1.0 : 1.0 - Math.pow(1.0 - age / (double) BANNER_IN, 2);
        int wide = Math.max(0, Math.min(15, (int) Math.round(open * 15)));
        pen.at(-SHADE_W / 2).screen(BANNER_SHADE, SHADE_W, PanelPalette.screen(PanelPalette.BANNER_CLOUD, wide, out, W));
        pen.at(-STRIP / 2).screen(BANNER_LINE_TOP, STRIP, PanelPalette.screen(PanelPalette.BANNER_WIDE, wide, out, W));
        pen.at(-STRIP / 2).screen(BANNER_LINE_BOTTOM, STRIP, PanelPalette.screen(PanelPalette.BANNER_WIDE, wide, out, W));
        if (age >= 6) {
            int fade = Math.max(out, 3 - (age - 6) / 2);
            pen.at(-GEM_W / 2).screen(BANNER_GEM, GEM_W, PanelPalette.screen(PanelPalette.BANNER, GEM_Y / 4, fade, W));
        }
        if (burst) {
            int raysFade = age < 3 ? -1 : Math.max(out, Math.max(1, 3 - (age - 3) / 2));
            if (raysFade >= 0 && raysFade <= 3) {
                pen.at(-RAYS_W / 2).screen(RAYS, RAYS_W, PanelPalette.screen(PanelPalette.BANNER_BIG, 0, raysFade, W));
            }
            if (age < 10) {
                int frame = Math.min(3, age / 2);
                int ringFade = age < 4 ? 0 : Math.min(3, (age - 2) / 2);
                pen.at(-BURST_W[frame] / 2).screen(BURST + frame, BURST_W[frame],
                        PanelPalette.screen(PanelPalette.BANNER_BIG, 0, ringFade, W));
            }
        }
        // the name, letter by letter: each one comes up through 25 / 50 / 75 % a tick apart, the next 3/4 tick later
        pen.at(-HudPen.bigWidth(name) / 2);
        int letter = 0;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            int since = (age - 3) * 4 - letter * 3;
            if (c != ' ') {
                letter++;
            }
            if (since < 0 && c != ' ') {
                // not there yet: its room is kept
                pen.at(pen.x() + HudPen.bigCore(c) + 1);
                continue;
            }
            int fade = Math.max(out, 3 - since / 4);
            pen.big(String.valueOf(c), 0, large
                    ? PanelPalette.screen(PanelPalette.BANNER_BIG, NAME_Y / 4, fade, PanelPalette.LABEL)
                    : PanelPalette.screen(PanelPalette.BANNER, NAME_SMALL_Y / 4, fade, PanelPalette.LABEL));
        }
        String sub = subtitle == null ? "" : de.aetherion.items.combat.HudGlyphs.label(subtitle);
        if (!sub.isEmpty() && age >= 14) {
            int fade = Math.max(out, 3 - (age - 14) / 2);
            pen.at(-HudPen.smallWidth(sub) / 2).small(sub, 0,
                    PanelPalette.screen(PanelPalette.BANNER, SUB_Y / 4, fade, PanelPalette.LEVEL));
        }
        return age < 3 + name.length() + 8 || age < 22 || leaving;
    }

    /**
     * The caption at {@code age} of {@code life} ticks: a told or spoken line low on the screen, in the banner's
     * hand. A soft dark cloud, a gilded line over and under it with the gem on the lower one, and between them the
     * line itself in the game's own lettering (any script), written in a few ticks; {@code speaker} (may be empty)
     * stands in front of it in gold. Up to two rows. It sits above the film frame's lower pendant, so it reads
     * the same inside a film and outside one. True while something of it still moves.
     */
    static boolean caption(HudPen pen, String speaker, String text, int age, int life) {
        if (age < 0 || age >= life || text == null || text.isEmpty()) {
            return false;
        }
        String who = speaker == null || speaker.isEmpty() ? "" : speaker + "  ";
        int whoW = HudPen.textWidth(who, false);
        java.util.List<String> rows = wrap(text, CAPTION_WRAP, whoW);
        int left = life - age;
        boolean leaving = left <= HudStage.CAPTION_OUT_TICKS;
        int out = leaving ? Math.min(3, 1 + (HudStage.CAPTION_OUT_TICKS - left) / 3) : 0;
        int plate = Math.max(out, 3 - age / 2);
        int widest = 0;
        for (int i = 0; i < rows.size(); i++) {
            widest = Math.max(widest, HudPen.textWidth(rows.get(i), false) + (i == 0 ? whoW : 0));
        }
        // the cloud: one for a short line, three side by side for a long one
        int[] clouds = widest > 190 ? new int[] {-96, 0, 96} : new int[] {0};
        for (int dx : clouds) {
            pen.at(dx - SHADE_W / 2).screen(CAPTION_SHADE, SHADE_W,
                    PanelPalette.screen(PanelPalette.MID_BOTTOM, CAP_CLOUD, plate, W));
        }
        pen.at(-STRIP / 2).screen(CAPTION_LINE_TOP, STRIP, PanelPalette.screen(PanelPalette.MID_BOTTOM, CAP_LINE_TOP, plate, W));
        pen.at(-STRIP / 2).screen(CAPTION_LINE_LOW, STRIP, PanelPalette.screen(PanelPalette.MID_BOTTOM, CAP_LINE_LOW, plate, W));
        if (age >= 4) {
            pen.at(-GEM_W / 2).screen(CAPTION_GEM, GEM_W,
                    PanelPalette.screen(PanelPalette.MID_BOTTOM, CAP_GEM, Math.max(out, 3 - (age - 4) / 2), W));
        }
        // the line: written from the left, four letters a tick, each one coming up through 25 / 50 / 75 %
        int shown = (age - 2) * 4;
        int index = 0;
        for (int r = 0; r < rows.size(); r++) {
            String row = rows.get(r);
            int rowW = HudPen.textWidth(row, false) + (r == 0 ? whoW : 0);
            int y = rows.size() == 1 ? CAP_ONE : r == 0 ? CAP_FIRST : CAP_SECOND;
            pen.at(-rowW / 2);
            if (r == 0 && !who.isEmpty()) {
                pen.text(who, PanelPalette.screen(PanelPalette.MID_BOTTOM, y, plate, PanelPalette.LEVEL), false);
            }
            for (int i = 0; i < row.length(); ) {
                int cp = row.codePointAt(i);
                int n = Character.charCount(cp);
                int since = shown - index;
                index++;
                String c = row.substring(i, i + n);
                i += n;
                if (since < 0) {
                    // not written yet: its room is kept
                    pen.at(pen.x() + HudPen.textWidth(c, false));
                    continue;
                }
                int fade = Math.max(out, 3 - since / 2);
                pen.text(c, PanelPalette.screen(PanelPalette.MID_BOTTOM, y, fade, PanelPalette.LABEL), false);
            }
        }
        return age < CAPTION_IN + index / 4 + 4 || leaving;
    }

    /**
     * The scroll at {@code age} ticks (2026-12-12; Robb: the big card as "a pack-drawn scroll with a small
     * countdown"): it unrolls from its upper rod in a few ticks, then the words stand on the paper in ink: the small
     * header in red, the title, the lines under the rule (every line wrapped to the paper, the paper grows with
     * them, a free line at the end takes the faded hint). Top right the seconds that are left, along the foot a bar
     * that runs down with them. In its last ticks the words go and it rolls up again. True while it unrolls or rolls
     * up (the caller repaints every tick then).
     */
    static boolean scroll(HudPen pen, HudStage.Scroll scroll, int age) {
        if (scroll == null || age < 0 || age >= scroll.ticks()) {
            return false;
        }
        ScrollLines written = scrollLines(scroll);
        java.util.List<String> lines = written.lines();
        java.util.List<String> titles = written.title();
        // a title of two lines pushes the rule and every line under it down by one line
        int shift = (titles.size() - 1) * SCROLL_SLICE_H;
        int slices = Math.max(SCROLL_MIN_LINES, lines.size() + titles.size() - 1);
        int left = scroll.ticks() - age;
        boolean leaving = left <= HudStage.SCROLL_OUT_TICKS;
        int frame = leaving ? Math.max(0, Math.min(SCROLL_FRAMES - 1, (left - 1) / 2))
                : Math.min(SCROLL_FRAMES - 1, age / 2);
        int fade = leaving ? (left <= 2 ? 2 : 0) : age < 1 ? 2 : 0;
        if (frame < SCROLL_FRAMES - 1) {
            pen.at(-SCROLL_W / 2).screen(SCROLL + frame, SCROLL_W, PanelPalette.scroll(0, fade, W));
            return true;
        }
        pen.at(-SCROLL_W / 2).screen(SCROLL_TOP, SCROLL_W, PanelPalette.scroll(0, fade, W));
        for (int i = 0; i < slices; i++) {
            pen.at(-SCROLL_W / 2).screen(SCROLL_SLICE, SCROLL_W, PanelPalette.scroll(SCROLL_TOP_H + i * SCROLL_SLICE_H, fade, W));
        }
        pen.at(-SCROLL_W / 2).screen(SCROLL_FOOT, SCROLL_W,
                PanelPalette.scroll(SCROLL_TOP_H + slices * SCROLL_SLICE_H, fade, W));
        pen.at(-SCROLL_W / 2).screen(SCROLL_RULE, SCROLL_W, PanelPalette.scroll(SCROLL_RULE_Y + shift, fade, W));
        // the words come up once the paper is open, and go before it rolls up
        int since = age - HudStage.SCROLL_IN_TICKS;
        if (leaving || since < 0) {
            return true;
        }
        // all of it in the game's own lettering, like the Journal's pages: it has no outline, so it sits on paper
        int ink = Math.max(0, 3 - since);
        String count = String.valueOf(scroll.secondsLeft(age));
        String header = cut(scroll.header(), SCROLL_TEXT_MAX - 2 * (HudPen.textWidth(count, false) + 6), false);
        if (!header.isEmpty()) {
            pen.at(-HudPen.textWidth(header, false) / 2).text(header,
                    PanelPalette.scroll(SCROLL_HEAD_Y, ink, PanelPalette.INK_RED), false);
        }
        pen.at(SCROLL_COUNT_X - HudPen.textWidth(count, false)).text(count,
                PanelPalette.scroll(SCROLL_HEAD_Y, ink, PanelPalette.INK_FADED), false);
        for (int i = 0; i < titles.size(); i++) {
            String title = titles.get(i);
            pen.at(-HudPen.textWidth(title, written.bold()) / 2).text(title,
                    PanelPalette.scroll(SCROLL_TITLE_Y + i * SCROLL_SLICE_H, ink, PanelPalette.INK), written.bold());
        }
        for (int i = 0; i < lines.size(); i++) {
            int rowInk = 3 - (since - 3 - 3 * i);
            if (rowInk > 3) {
                continue;
            }
            String row = lines.get(i);
            pen.at(-HudPen.textWidth(row, false) / 2).text(row, PanelPalette.scroll(SCROLL_LINE_Y + shift + i * SCROLL_SLICE_H,
                    Math.max(0, rowInk), i == written.hint() ? PanelPalette.INK_FADED : PanelPalette.INK), false);
        }
        int bar = (int) Math.round(scroll.timeLeft(age) * SCROLL_BAR_PX);
        if (bar > 0) {
            // along the foot: inside the last slice of paper, above the lower rod
            int y = SCROLL_TOP_H + slices * SCROLL_SLICE_H + SCROLL_FOOT_PAPER - SCROLL_BAR_UP;
            pen.at(-bar / 2);
            int rest = bar;
            for (int bit = SCROLL_BAR_BITS - 1; bit >= 0; bit--) {
                int step = 1 << bit;
                if (rest >= step) {
                    int from = pen.x();
                    pen.screen(SCROLL_BAR + bit, step, PanelPalette.scroll(y, 0, W));
                    pen.at(from + step);
                    rest -= step;
                }
            }
        }
        // the last line has come up (and its ink has settled) once this is over: the caller repaints every tick till then
        return since < 3 * lines.size() + 8;
    }

    /**
     * Every line the scroll writes: the title (one line in bold, or two where it is wider than the paper), and under
     * the rule the rows wrapped to the paper, then the hint if a line is free. More than
     * {@link HudStage#SCROLL_MAX_LINES} lines: the hint goes, then what is left is cut on "..". Never wider than
     * {@link #SCROLL_TEXT_MAX}.
     */
    static ScrollLines scrollLines(HudStage.Scroll scroll) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        int hint = -1;
        for (String row : scroll.rows()) {
            lines.addAll(wrapLines(row, SCROLL_TEXT_MAX, false));
        }
        if (lines.size() > HudStage.SCROLL_MAX_LINES) {
            String last = String.join(" ", lines.subList(HudStage.SCROLL_MAX_LINES - 1, lines.size()));
            lines = new java.util.ArrayList<>(lines.subList(0, HudStage.SCROLL_MAX_LINES - 1));
            lines.add(cut(last, SCROLL_TEXT_MAX, false));
        } else if (!scroll.hint().isEmpty() && lines.size() < HudStage.SCROLL_MAX_LINES) {
            hint = lines.size();
            lines.add(cut(scroll.hint(), SCROLL_TEXT_MAX, false));
        }
        // a title that is too wide for the paper in bold takes a second line; too wide even so, it is written plain
        boolean bold = true;
        java.util.List<String> title = wrapLines(scroll.title(), SCROLL_TEXT_MAX, true);
        if (title.size() > SCROLL_TITLE_LINES) {
            bold = false;
            title = wrapLines(scroll.title(), SCROLL_TEXT_MAX, false);
        }
        if (title.size() > SCROLL_TITLE_LINES) {
            String last = String.join(" ", title.subList(SCROLL_TITLE_LINES - 1, title.size()));
            title = new java.util.ArrayList<>(title.subList(0, SCROLL_TITLE_LINES - 1));
            title.add(cut(last, SCROLL_TEXT_MAX, false));
        }
        if (title.isEmpty()) {
            title = java.util.List.of("");
        }
        return new ScrollLines(java.util.List.copyOf(title), bold, java.util.List.copyOf(lines), hint);
    }

    /**
     * What the scroll writes: the title's lines (and whether they are bold), the lines under the rule, and which of
     * those (or -1) is the faded hint.
     */
    record ScrollLines(java.util.List<String> title, boolean bold, java.util.List<String> lines, int hint) {
    }

    /**
     * {@code text} broken on spaces into lines of at most {@code px} (a word wider than that is broken where it must).
     * A "·" between two parts of a line never ends or starts a line.
     */
    static java.util.List<String> wrapLines(String text, int px, boolean bold) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String rest = text == null ? "" : text.strip();
        if (rest.isEmpty()) {
            return out;
        }
        if (HudPen.textWidth(rest, bold) <= px) {
            out.add(rest);
            return out;
        }
        StringBuilder line = new StringBuilder();
        for (String word : rest.split("\\s+")) {
            if (word.equals("·") && line.length() > 0) {
                // a separator waits: it goes on the line only if the next word comes along with it
                line.append(" ·");
                continue;
            }
            while (HudPen.textWidth(word, bold) > px) {
                // a word wider than the paper (a long compound): fill the line with its beginning
                if (line.length() > 0) {
                    out.add(stripSeparator(line));
                    line.setLength(0);
                }
                int n = 1;
                while (n < word.length() && HudPen.textWidth(word.substring(0, n + 1), bold) <= px) {
                    n++;
                }
                out.add(word.substring(0, n));
                word = word.substring(n);
            }
            String tried = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && HudPen.textWidth(tried, bold) > px) {
                out.add(stripSeparator(line));
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(tried);
            }
        }
        if (line.length() > 0) {
            out.add(stripSeparator(line));
        }
        return out;
    }

    private static String stripSeparator(CharSequence line) {
        String text = line.toString();
        return text.endsWith(" ·") ? text.substring(0, text.length() - 2) : text;
    }

    /** {@code text} cut on ".." to {@code px} in the game's lettering. */
    private static String cut(String text, int px, boolean bold) {
        String out = text == null ? "" : text;
        if (HudPen.textWidth(out, bold) <= px) {
            return out;
        }
        while (!out.isEmpty() && HudPen.textWidth(out + "..", bold) > px) {
            out = out.substring(0, out.length() - 1).stripTrailing();
        }
        // on a word's end where there is one close by ("Compressed.." rather than "Compr..")
        int space = out.lastIndexOf(' ');
        if (space > 0 && space >= out.length() - 12) {
            out = out.substring(0, space).stripTrailing();
        }
        return out + "..";
    }

    /** Ticks the short line takes to leave. */
    static final int LINE_OUT = 6;

    /**
     * The short line (Core's ActionBarLane: "+5 coins", "Ore 3/10", a hint) in the caption's place and hand, since
     * 2026-12-06 (Robb's fourth run: "unten in der mitte ... manchmal ist es ein cleanes info-feld und manchmal
     * plain text"; until then the lane went out as a vanilla action bar). The same soft cloud, the same lettering,
     * the colours its sender gave it; no gilded lines and no gem, those belong to what somebody says. It is never
     * up together with a caption (the caller sees to that). True while it comes or goes.
     */
    static boolean line(HudPen pen, java.util.List<HudText.Run> runs, int age, int left) {
        int width = 0;
        for (HudText.Run run : runs) {
            width += HudPen.textWidth(run.text(), run.bold());
        }
        if (width <= 0) {
            return false;
        }
        boolean leaving = left <= LINE_OUT;
        int fade = leaving ? Math.min(3, 1 + (LINE_OUT - left) / 2) : Math.max(0, 3 - age);
        int[] clouds = width > 190 ? new int[] {-96, 0, 96} : new int[] {0};
        for (int dx : clouds) {
            pen.at(dx - SHADE_W / 2).screen(BANNER_SHADE, SHADE_W,
                    PanelPalette.screen(PanelPalette.MID_BOTTOM, LANE_CLOUD, Math.max(1, fade), W));
        }
        pen.at(-width / 2);
        for (HudText.Run run : runs) {
            pen.text(run.text(), PanelPalette.screen(PanelPalette.MID_BOTTOM, LANE_ROW, fade, run.tint()), run.bold());
        }
        return age < 4 || leaving;
    }

    /** {@code text} in at most two rows of {@code px}; the first row is {@code lead} px shorter (the speaker). */
    private static java.util.List<String> wrap(String text, int px, int lead) {
        java.util.List<String> rows = new java.util.ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            String tried = row.length() == 0 ? word : row + " " + word;
            int room = px - (rows.isEmpty() ? lead : 0);
            if (row.length() > 0 && HudPen.textWidth(tried, false) > room) {
                if (rows.size() == 1) {
                    // a third row has no room: the second one takes the rest
                    row.append(' ').append(word);
                    continue;
                }
                rows.add(row.toString());
                row.setLength(0);
                row.append(word);
            } else {
                row.setLength(0);
                row.append(tried);
            }
        }
        if (row.length() > 0) {
            rows.add(row.toString());
        }
        return rows;
    }
}
