package de.aetherion.items.hud;

import net.kyori.adventure.text.format.TextColor;

/**
 * Colour code the pack's text shader decodes ({@code assets/minecraft/shaders/core/rendertype_text.vsh},
 * written by {@code AetherionItems/tools/gen_carrier.py}).
 *
 * <p>A HUD glyph is coloured {@code (76, 4 * code, b)}. Code 0..39 is the status frame, top left, moved down
 * {@code 2 * code} px; code 40..63 is the radar block, top right: {@code (code - 40) / 8} is how far it
 * steps down for the vanilla effect icons, {@code (code - 40) % 8} is 0 for the disc, 1 for a marker
 * ({@code b} = its y + 64) and 2..7 for a label row 66 + 4 * (part - 2) px under the radar's top.
 * A minimap tile is coloured {@code (80 + state, turn, y + 64)}, see {@link #map}.
 * Everywhere else {@code b} is an index into {@link #PALETTE}, the colour the glyph is drawn in.
 * The generator bakes the palette into the shader: re-run it after changing the list.
 */
public final class PanelPalette {

    // palette:start
    static final int[] PALETTE = {
            0xFFFFFF, 0xE0404E, 0x6DBB3A, 0x6A6474, 0x86CDEE, 0xF2D9CF, 0xC9B79A, 0xFFC9CC,
            0xF2C94C, 0xF2C14E, 0xE0703A, 0xBFD9EC, 0xFFD86B, 0xFF5A4A, 0x8A1E16, 0xB08A3A,
            0xFFF3DA, 0xFFC0BA, 0xA77BEA, 0xFFE08A, 0xF5C542, 0x9EE6FF, 0x8FE3D2, 0xF6E3B4,
            0xB4966C, 0x7FD3FF, 0xD9A441, 0x62D977, 0x4FA862, 0xFFF1DA,
            // 30..44: the chat colours 0..e (f is WHITE), lifted where the vanilla one vanishes on a dark plate
            0x6B5A48, 0x5560E0, 0x3FA34D, 0x2FB5B5, 0xC83A3A, 0xA24FD0, 0xFFAA00, 0xAAAAAA,
            0x9C8B6E, 0x6F7BFF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55,
            // 45..51: boss bar colours (pink, blue, red, green, yellow, purple, white), as gen_bars.py draws them
            0xD9C79A, 0x3B92D8, 0xC9372E, 0x4BB352, 0xE0AC3A, 0x9256D0, 0xD4D0DC,
            // 52..57: bar family accents (boss, quest, event, gather, island, ritual)
            0xE2B13C, 0xC08A4A, 0xF08A2C, 0x45C2B0, 0x7CC46A, 0xB07AE8,
            // 58..62: focus idle, focus hot, the window on a track, notches, the time strip's track
            0x9AA3AD, 0xFFE27A, 0x2E7A3C, 0x0B0806, 0x2E2219,
            // 63: the Journal's ink, for words on paper (the scroll). The last one: a tint has six bits.
            0x3B2A1A
    };
    // palette:end

    public static final int WHITE = 0;
    public static final int HP_FILL = 1;
    public static final int HP_POISON = 2;
    public static final int HP_WITHER = 3;
    public static final int HP_FROZEN = 4;
    public static final int HP_GHOST = 5;
    public static final int HP_SLASH = 6;
    public static final int HP_MAX = 7;
    public static final int ABSORB = 8;
    public static final int ST_FILL = 9;
    public static final int ST_LOW = 10;
    public static final int ST_GUARD = 11;
    public static final int ST_PERFECT = 12;
    public static final int DENY = 13;
    public static final int DENY_DIM = 14;
    public static final int ST_IDLE = 15;
    public static final int LABEL = 16;
    public static final int LABEL_DENY = 17;
    public static final int XP_FILL = 18;
    public static final int LEVEL = 19;
    public static final int COIN = 20;
    public static final int SHARD = 21;
    public static final int DEF = 22;
    public static final int PLACE = 23;
    public static final int DIM = 24;
    public static final int WEATHER = 25;
    public static final int CD_FILL = 26;
    public static final int CD_READY = 27;
    public static final int CD_READY_DIM = 28;
    public static final int CD_LABEL = 29;
    /** Chat colour {@code §0..§e} = {@code CHAT + digit}; {@code §f} is {@link #WHITE}. */
    public static final int CHAT = 30;
    public static final int BAR_PINK = 45;
    public static final int BAR_BLUE = 46;
    public static final int BAR_RED = 47;
    public static final int BAR_GREEN = 48;
    public static final int BAR_YELLOW = 49;
    public static final int BAR_PURPLE = 50;
    public static final int BAR_WHITE = 51;
    public static final int FAM_BOSS = 52;
    public static final int FAM_QUEST = 53;
    public static final int FAM_EVENT = 54;
    public static final int FAM_GATHER = 55;
    public static final int FAM_ISLAND = 56;
    public static final int FAM_RITUAL = 57;
    public static final int FOCUS_IDLE = 58;
    public static final int FOCUS_HOT = 59;
    public static final int FOCUS_ZONE = 60;
    public static final int NOTCH = 61;
    public static final int STRIP_TRACK = 62;
    /** Ink on paper (the scroll's words); red ink is {@link #DENY_DIM}, faded ink {@code CHAT + 8}. */
    public static final int INK = 63;
    public static final int INK_RED = DENY_DIM;
    public static final int INK_FADED = CHAT + 8;

    private static final int MARK = 76;
    private static final int CARD = 77;
    private static final int FOCUS = 78;
    private static final int SCREEN = 79;
    private static final int MAP = 80;
    /** The scroll's pieces and words (the carrier's code 83; the minimap tiles are 80..82). */
    private static final int SCROLL = 83;
    /** Steps of a full turn the minimap knows (the shader takes 256ths; every second one is used). */
    static final int MAP_TURNS = 128;
    /** Modes of the screen art (the shader's comment has the list). */
    static final int AT_TOP_LEFT = 0;
    static final int AT_TOP_RIGHT = 1;
    static final int AT_BOTTOM_LEFT = 2;
    static final int AT_BOTTOM_RIGHT = 3;
    static final int EDGE_TOP = 4;
    static final int EDGE_BOTTOM = 5;
    static final int EDGE_LEFT = 6;
    static final int EDGE_RIGHT = 7;
    static final int MID_TOP = 8;
    static final int MID_BOTTOM = 9;
    static final int BANNER = 10;
    static final int BANNER_BIG = 11;
    static final int BANNER_WIDE = 12;
    static final int SHADE_TOP = 13;
    static final int SHADE_BOTTOM = 14;
    static final int BANNER_CLOUD = 15;
    /** Codes of the radar block: 40 + 8 * state + part. */
    static final int RADAR_BASE = 40;
    static final int PART_DISC = 0;
    static final int PART_MARK = 1;
    static final int PART_LABEL = 2;

    private PanelPalette() {
    }

    /** Status frame glyph {@code 2 * step} px down, drawn in palette colour {@code tint}. */
    static TextColor frame(int step, int tint) {
        return TextColor.color(MARK, 4 * Math.max(0, Math.min(39, step)), tint);
    }

    /** Radar block glyph: {@code state} 0..2 (effect icon rows to clear), {@code part} as in the class doc. */
    static TextColor radar(int state, int part, int b) {
        int code = RADAR_BASE + 8 * Math.max(0, Math.min(2, state)) + Math.max(0, Math.min(7, part));
        return TextColor.color(MARK, 4 * code, Math.max(0, Math.min(255, b)));
    }

    /**
     * A minimap tile: {@code y} px under the radar block's top at the pen's x, then turned {@code turn} /
     * {@link #MAP_TURNS} of a full turn (clockwise on screen) about the compass's middle. {@code state} as for
     * the radar block.
     */
    static TextColor map(int state, int turn, int y) {
        return TextColor.color(MAP + Math.max(0, Math.min(2, state)), Math.floorMod(turn, MAP_TURNS) * (256 / MAP_TURNS),
                Math.max(0, Math.min(255, y + 64)));
    }

    /** Card state 3: the left column under the status tile (the notes), {@code y} px under the tile's top. */
    static final int LEFT = 3;

    /**
     * Card glyph under the radar: {@code y} px below the radar block's top (a carrier glyph's top; vanilla text
     * sits 7 px higher, see {@link HudPen#TEXT_RISE}), steps down with the radar for the effect icons; state
     * {@link #LEFT} puts it in the left column instead.
     */
    static TextColor card(int state, int y, int tint) {
        int s = Math.max(0, Math.min(LEFT, state));
        return TextColor.color(CARD, 64 * s + Math.max(0, Math.min(63, tint)), Math.max(0, Math.min(255, y)));
    }

    /**
     * Screen art glyph (the film frame, the place banner): {@code mode} says where on the screen it goes, {@code p}
     * (0..15) is the mode's own number (4 px steps inwards, or a stretch in sixteenths), {@code fade} 0..3 draws it
     * at 100 / 75 / 50 / 25 %.
     */
    static TextColor screen(int mode, int p, int fade, int tint) {
        return TextColor.color(SCREEN, 16 * Math.max(0, Math.min(15, mode)) + Math.max(0, Math.min(15, p)),
                64 * Math.max(0, Math.min(3, fade)) + Math.max(0, Math.min(63, tint)));
    }

    /**
     * Scroll glyph (the big card, 2026-12-12): centred, its own top {@code y} px under the banner's top (any 0..255;
     * the carrier's code 83), {@code fade} 0..3 draws it at 100 / 75 / 50 / 25 %.
     */
    static TextColor scroll(int y, int fade, int tint) {
        return TextColor.color(SCROLL, Math.max(0, Math.min(255, y)),
                64 * Math.max(0, Math.min(3, fade)) + Math.max(0, Math.min(63, tint)));
    }

    /** Focus glyph: {@code y} px below the middle of the screen (-128..127), centred on it like the crosshair. */
    static TextColor focus(int y, int tint) {
        return TextColor.color(FOCUS, Math.max(0, Math.min(63, tint)), Math.max(0, Math.min(255, y + 128)));
    }
}
