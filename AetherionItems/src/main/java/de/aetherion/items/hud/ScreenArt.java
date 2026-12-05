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
}
