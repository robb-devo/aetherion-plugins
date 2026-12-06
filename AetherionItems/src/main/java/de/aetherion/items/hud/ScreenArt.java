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
