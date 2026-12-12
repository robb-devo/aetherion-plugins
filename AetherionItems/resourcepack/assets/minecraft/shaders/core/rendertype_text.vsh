#version 150

#moj_import <fog.glsl>

// Vanilla rendertype_text plus the Aetherion HUD (AetherionItems/tools/gen_carrier.py).
// The HUD is the title of the first boss bar (text y = 3). Its glyphs are coloured (76, 4 * code, b):
//   code  0..39  status frame, top left; y += 2 * code; b = palette index
//   code 40..63  radar block, top right; state = (code - 40) / 8 pushes it under the vanilla effect icons
//                (top at 3 / 27 / 52 GUI px), part = (code - 40) % 8: 0 disc, 1 marker (y = b - 64),
//                2..7 a label row at y = 66 + 4 * (part - 2).
// or (77, 64 * state + palette, y): the cards under the radar, y px below the radar block's top (same state);
//   state 3: the left column under the status tile (the notes), y px under the tile's top;
// or (78, palette, y + 128): the focus element, y px from the middle of the screen, centred like the crosshair;
// or (80 + state, turn, y + 64): a tile of the minimap inside the compass (state as for the radar block): it lies
//   y px under the radar block's top at the pen's x, then is turned by turn / 256 of a full turn about the
//   compass's middle, so the map turns with the player's view; the compass ring is drawn over the tiles;
// or (79, 16 * mode + p, 64 * fade + palette): the screen art. fade 0..3 draws it at 100 / 75 / 50 / 25 %.
//   mode 0..3   a corner of the screen (tl, tr, bl, br), SCREEN_INSET px in; p moves it 4 * p px inwards (down
//               from the top, up from the bottom): the film frame's corners
//   mode 4, 5   the top / bottom edge: a 64 px strip drawn round x = 0, stretched between the corners
//   mode 6, 7   the left / right edge: a 64 px tall strip, stretched between the corners
//   mode 8, 9   the middle of the top / bottom edge (y as for the corners): the frame's pendants. Mode 9 with
//               p >= 4 is the caption and the bottom line: SCREEN_INSET + 6 * p GUI px (not art px) over the
//               bottom, so they keep clear of vanilla's held-item name (59..50 GUI px up) at every GUI scale
//   mode 10     the place banner, BANNER_TOP GUI px under the top of the screen, 4 * p px down
//   mode 11     the same at twice the size (the place's name)
//   mode 12     a strip of the banner drawn round x = 0, stretched to (p + 1) / 16 of the banner's width
//   mode 15     the banner's shade: a 256 px strip drawn round x = 0, stretched like mode 12
//   mode 13, 14 the letterbox shade at the top / bottom (a 256 px strip drawn round x = 0), over the whole width,
//               slid in by p / 15
// or (83, y, 64 * fade + palette): the scroll's pieces and words, centred, y px under BANNER_TOP (y is the glyph's
//   own top; vanilla text sits 7 px higher than its y, as in the banner), fade as for the screen art.
// Cards, the focus element and the banner also carry vanilla-font text (its glyph tops sit at GUI y 3, those of
// accented letters such as the German umlauts at y 0).
// The HUD is drawn at eff screen px per art px: the GUI scale, capped by the screen size, so a huge GUI
// scale does not blow it up. Their drop shadows (19 or 20, code, b / 4) are dropped. Only vertices at GUI y -1.5..100
// are looked at: the title's glyphs reach from y 0 (an accented letter) to y 93 (the tallest frame plate). Everything
// else is vanilla, apart from the skill pages (the aetherion-pages block, and their transitions in the aetherion-anim block, tools/tree_anim.py).

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform vec2 ScreenSize;
uniform float GameTime;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out float aeWipe;

// aetherion-hud:begin  (newer_clients.py copies this block into the shaders of newer clients)
const int PAL_N = 64;
const vec3 PALETTE[PAL_N] = vec3[](
    vec3(1.0000, 1.0000, 1.0000),
    vec3(0.8784, 0.2510, 0.3059),
    vec3(0.4275, 0.7333, 0.2275),
    vec3(0.4157, 0.3922, 0.4549),
    vec3(0.5255, 0.8039, 0.9333),
    vec3(0.9490, 0.8510, 0.8118),
    vec3(0.7882, 0.7176, 0.6039),
    vec3(1.0000, 0.7882, 0.8000),
    vec3(0.9490, 0.7882, 0.2980),
    vec3(0.9490, 0.7569, 0.3059),
    vec3(0.8784, 0.4392, 0.2275),
    vec3(0.7490, 0.8510, 0.9255),
    vec3(1.0000, 0.8471, 0.4196),
    vec3(1.0000, 0.3529, 0.2902),
    vec3(0.5412, 0.1176, 0.0863),
    vec3(0.6902, 0.5412, 0.2275),
    vec3(1.0000, 0.9529, 0.8549),
    vec3(1.0000, 0.7529, 0.7294),
    vec3(0.6549, 0.4824, 0.9176),
    vec3(1.0000, 0.8784, 0.5412),
    vec3(0.9608, 0.7725, 0.2588),
    vec3(0.6196, 0.9020, 1.0000),
    vec3(0.5608, 0.8902, 0.8235),
    vec3(0.9647, 0.8902, 0.7059),
    vec3(0.7059, 0.5882, 0.4235),
    vec3(0.4980, 0.8275, 1.0000),
    vec3(0.8510, 0.6431, 0.2549),
    vec3(0.3843, 0.8510, 0.4667),
    vec3(0.3098, 0.6588, 0.3843),
    vec3(1.0000, 0.9451, 0.8549),
    vec3(0.4196, 0.3529, 0.2824),
    vec3(0.3333, 0.3765, 0.8784),
    vec3(0.2471, 0.6392, 0.3020),
    vec3(0.1843, 0.7098, 0.7098),
    vec3(0.7843, 0.2275, 0.2275),
    vec3(0.6353, 0.3098, 0.8157),
    vec3(1.0000, 0.6667, 0.0000),
    vec3(0.6667, 0.6667, 0.6667),
    vec3(0.6118, 0.5451, 0.4314),
    vec3(0.4353, 0.4824, 1.0000),
    vec3(0.3333, 1.0000, 0.3333),
    vec3(0.3333, 1.0000, 1.0000),
    vec3(1.0000, 0.3333, 0.3333),
    vec3(1.0000, 0.3333, 1.0000),
    vec3(1.0000, 1.0000, 0.3333),
    vec3(0.8510, 0.7804, 0.6039),
    vec3(0.2314, 0.5725, 0.8471),
    vec3(0.7882, 0.2157, 0.1804),
    vec3(0.2941, 0.7020, 0.3216),
    vec3(0.8784, 0.6745, 0.2275),
    vec3(0.5725, 0.3373, 0.8157),
    vec3(0.8314, 0.8157, 0.8627),
    vec3(0.8863, 0.6941, 0.2353),
    vec3(0.7529, 0.5412, 0.2902),
    vec3(0.9412, 0.5412, 0.1725),
    vec3(0.2706, 0.7608, 0.6902),
    vec3(0.4863, 0.7686, 0.4157),
    vec3(0.6902, 0.4784, 0.9098),
    vec3(0.6039, 0.6392, 0.6784),
    vec3(1.0000, 0.8863, 0.4784),
    vec3(0.1804, 0.4784, 0.2353),
    vec3(0.0431, 0.0314, 0.0235),
    vec3(0.1804, 0.1333, 0.0980),
    vec3(0.2314, 0.1647, 0.1020)
);

const float MARGIN = 3.0;
const float RADAR = 64.0;
const float SCREEN_INSET = 5.0;
const float CORNER = 32.0;
const float SHADE_H = 32.0;
const float SHADE_W = 256.0;
const float BANNER_W = 230.0;
const float BANNER_TOP = 44.0;

// Moves and recolours one vertex of a HUD carrier glyph (pos and col start as Position and Color).
// Returns true for the drop shadow of a carrier glyph: that vertex is not drawn.
bool aetherion_hud(inout vec3 pos, inout vec4 col) {
    if (ProjMat[3][3] != 1.0 || ProjMat[2][3] != 0.0 || pos.y <= -1.5 || pos.y >= 100.0) {
        return false;
    }
    ivec3 c = ivec3(round(col.rgb * 255.0));
    if ((c.r == 19 || c.r == 20) && c.g < 64) {
        return true;
    }
    if ((c.r != 76 || (c.g & 3) != 0) && (c.r < 77 || c.r > 83)) {
        return false;
    }
    int code = c.g >> 2;
    float guiW = 2.0 / ProjMat[0][0];
    // ScreenSize is 0 (or junk) where a client does not hand it to this shader: then draw at GUI scale.
    bool sized = ScreenSize.x > 0.5 && ScreenSize.y > 0.5 && ScreenSize.x < 32768.0 && ScreenSize.y < 32768.0;
    float gui = sized ? max(1.0, floor(ScreenSize.x / guiW + 0.5)) : 1.0;
    sized = sized && gui <= 16.0;
    gui = sized ? gui : 1.0;
    float eff = sized ? clamp(floor(min(ScreenSize.y / 320.0, ScreenSize.x / 520.0)), 1.0, gui) : gui;
    float k = eff / gui;
    float startX = floor(ceil(guiW - 0.01) * 0.5);
    vec2 local = vec2(pos.x - startX, pos.y - 10.0);
    if (c.r == 77) {
        // a card under the radar: same right margin, same steps under the effect icons;
        // state 3: the left column under the status tile (the notes), y px under the tile's top
        int cardState = c.g / 64;
        col.rgb = PALETTE[min(c.g - cardState * 64, PAL_N - 1)];
        if (cardState == 3) {
            pos.x = (MARGIN + local.x) * k;
            pos.y = (MARGIN + local.y + float(c.b)) * k;
            return false;
        }
        float cardTop = cardState == 0 ? 3.0 : (cardState == 1 ? 27.0 : 52.0);
        float cardLeft = floor(guiW * gui / eff + 0.001) - MARGIN - RADAR;
        pos.x = (cardLeft + local.x) * k;
        pos.y = cardTop + (local.y + float(c.b)) * k;
        return false;
    }
    if (c.r >= 80 && c.r <= 82) {
        // a minimap tile: placed in the radar block, then turned about the compass's middle
        int mapState = c.r - 80;
        float mapTop = mapState == 0 ? 3.0 : (mapState == 1 ? 27.0 : 52.0);
        float mapLeft = floor(guiW * gui / eff + 0.001) - MARGIN - RADAR;
        vec2 v = vec2(local.x, local.y + float(c.b) - 64.0) - vec2(RADAR * 0.5);
        float turn = float(c.g) * 0.02454369;
        float cs = cos(turn);
        float sn = sin(turn);
        v = vec2(v.x * cs - v.y * sn, v.x * sn + v.y * cs) + vec2(RADAR * 0.5);
        col.rgb = vec3(1.0);
        pos.x = (mapLeft + v.x) * k;
        pos.y = mapTop + v.y * k;
        return false;
    }
    if (c.r == 78) {
        // the focus element, centred on the screen like the crosshair
        col.rgb = PALETTE[min(c.g, PAL_N - 1)];
        float guiH = -2.0 / ProjMat[1][1];
        float midX = floor(guiW * gui / eff * 0.5 + 0.001);
        float midY = floor(guiH * gui / eff * 0.5 + 0.001);
        pos.x = (midX + local.x) * k;
        pos.y = (midY + local.y + float(c.b) - 128.0) * k;
        return false;
    }
    if (c.r == 83) {
        // the scroll (the big card): pieces and words at their own y, centred, under the banner's top
        int scrollFade = c.b / 64;
        col.rgb = PALETTE[min(c.b - scrollFade * 64, PAL_N - 1)];
        col.a *= 1.0 - 0.25 * float(scrollFade);
        float scrollMid = floor(floor(guiW * gui / eff + 0.001) * 0.5);
        pos.x = (scrollMid + local.x) * k;
        pos.y = BANNER_TOP + (float(c.g) + local.y) * k;
        return false;
    }
    if (c.r == 79) {
        // the screen art: the film frame and the place banner
        int mode = c.g / 16;
        float p = float(c.g - mode * 16);
        int fade = c.b / 64;
        col.rgb = PALETTE[min(c.b - fade * 64, PAL_N - 1)];
        col.a *= 1.0 - 0.25 * float(fade);
        float guiH = -2.0 / ProjMat[1][1];
        float artW = floor(guiW * gui / eff + 0.001);
        float artH = floor(guiH * gui / eff + 0.001);
        float midX = floor(artW * 0.5);
        float gap = SCREEN_INSET + CORNER;
        vec2 art;
        if (mode < 4) {
            art.x = (mode == 0 || mode == 2) ? SCREEN_INSET + local.x : artW - SCREEN_INSET + local.x;
            art.y = mode < 2 ? SCREEN_INSET + 4.0 * p + local.y : artH - SCREEN_INSET - 4.0 * p + local.y;
        } else if (mode < 6) {
            art.x = artW * 0.5 + local.x * (artW - 2.0 * gap) / 64.0;
            art.y = mode == 4 ? SCREEN_INSET + 4.0 * p + local.y : artH - SCREEN_INSET - 4.0 * p + local.y;
        } else if (mode < 8) {
            art.x = mode == 6 ? SCREEN_INSET + local.x : artW - SCREEN_INSET + local.x;
            art.y = artH * 0.5 + (local.y - 32.0) * (artH - 2.0 * gap) / 64.0;
        } else if (mode < 10) {
            art.x = midX + local.x;
            art.y = mode == 8 ? SCREEN_INSET + 4.0 * p + local.y : artH - SCREEN_INSET - 4.0 * p + local.y;
            if (mode == 9 && p > 3.5) {
                art.y = artH - (SCREEN_INSET + 6.0 * p) / k + local.y;
            }
        } else if (mode < 13 || mode == 15) {
            bool strip = mode == 12 || mode == 15;
            float size = mode == 11 ? 2.0 : 1.0;
            float wide = strip ? (p + 1.0) / 16.0 * BANNER_W / (mode == 15 ? SHADE_W : 64.0) : size;
            art.x = midX + local.x * wide;
            art.y = BANNER_TOP / k + (strip ? 0.0 : 4.0 * p) + local.y * size;
        } else {
            float slid = (15.0 - p) / 15.0 * SHADE_H;
            art.x = artW * 0.5 + local.x * (artW + 2.0) / SHADE_W;
            art.y = mode == 13 ? local.y - slid : artH - SHADE_H + local.y + slid;
        }
        pos.xy = art * k;
        return false;
    }
    col.rgb = PALETTE[min(c.b, PAL_N - 1)];
    if (code < 40) {
        local.y += float(code) * 2.0;
        pos.xy = (vec2(MARGIN) + local) * k;
    } else {
        int part = (code - 40) - ((code - 40) / 8) * 8;
        int state = (code - 40) / 8;
        float top = state == 0 ? 3.0 : (state == 1 ? 27.0 : 52.0);
        if (part == 1) {
            local.y += float(c.b) - 64.0;
            col.rgb = vec3(1.0);
        } else if (part >= 2) {
            local.y += 66.0 + 4.0 * float(part - 2);
        }
        float left = floor(guiW * gui / eff + 0.001) - MARGIN - RADAR;
        pos.x = (left + local.x) * k;
        pos.y = top + local.y * k;
    }
    return false;
}
// aetherion-hud:end

// aetherion-pages:begin  (gen_carrier.py; the colours are skilltree-art.json's, gen_skill_tree_art.py)
// The skill pages (de.aetherion.items.skill.tree) fill the whole window, the player's inventory area included, and
// vanilla draws its "Inventory" label after the title, over the page. Every glyph of a page has one of these colours
// (no other text uses them); main() lifts such a glyph of a GUI title (orthographic, pose z 0) one unit towards the
// viewer, so the label, drawn later at z 0, fails the depth test behind the page's opaque art. The book kit's pages
// (Journal, its sub-menus, the DEV menu) go out in the same colours (de.aetherion.core.api.PageMotion.lifted) and
// hide the label behind their frame the same way. Plain menus keep it.
bool aetherion_page(vec4 col) {
    ivec3 c = ivec3(round(col.rgb * 255.0));
    return c == ivec3(59, 42, 27) ||
        c == ivec3(122, 92, 57) ||
        c == ivec3(142, 43, 42) ||
        c == ivec3(156, 139, 111) ||
        c == ivec3(168, 89, 11) ||
        c == ivec3(180, 164, 133) ||
        c == ivec3(220, 208, 185) ||
        c == ivec3(255, 255, 254) ||
        c == ivec3(180, 150, 109) ||
        c == ivec3(246, 227, 181);
}
// aetherion-pages:end

// aetherion-anim:begin  (tools/tree_anim.py; newer_clients.py copies this block into the newer clients' shaders
// with AE_ANIM_STILL defined: no game time there, so every page shows its last frame at once)
// The skill pages' transitions. A glyph of an inventory title (orthographic, pose z 0) whose red is one of
// 65, 66, 67, 68, 71, 73, 83, 86, 87, 89, 93, 99, 101, 102, 103, 105, 113, 114, 115, 116, 117, 119, 121, 131, 135, 136, 137
// carries N = index(red) * 65536 + green * 256 + blue: role N / 24000 and the game tick (mod 24000) its page was
// sent, N % 24000. It is faded, moved or wiped as its role says (tree_anim.py) at t seconds after that tick.
// Roles below 56 are a motion and a tint (role = motion * 8 + tint): the glyph is drawn in that page colour.
// Container-relative coordinates assume the 6-row chest (176 x 222) the pages are drawn on.
// A glyph whose red is none of these is handed to the Journal's function (tools/journal_anim.py), which follows.
// The Journal's page motion (tools/journal_anim.py): the book's spreads and every sub-page of the kit. Same idea as
// the skill pages' transitions below, with its own reds
// 145, 147, 149, 151, 152, 161, 163, 165, 171, 172, 173, 174, 177, 183, 188, 189, 193, 195, 202, 203, 206, 209, 211, 213, 218, 219, 223, 227, 233, 234, 239, 241
// role = N / 24000; roles below 84 are a motion and a tint (role = motion * 7 + tint).
// Motions: 0 fades in, 1 fades out, 2 unfolds from the spine, 3 shows from the outer edges inwards, 4 / 5 glide in
// from the right / the left, 6 / 7 are written where the turning sheet has passed (forward / backward), 8 / 9 stay
// until it lands on them, 10 / 11 ride the sheet; roles 84 / 85 are the sheet itself, hinged at the spine.
int aj_index(int r) {
    if (r == 145) return 0;
    if (r == 147) return 1;
    if (r == 149) return 2;
    if (r >= 151 && r <= 152) return r - 148;
    if (r == 161) return 5;
    if (r == 163) return 6;
    if (r == 165) return 7;
    if (r >= 171 && r <= 174) return r - 163;
    if (r == 177) return 12;
    if (r == 183) return 13;
    if (r >= 188 && r <= 189) return r - 174;
    if (r == 193) return 16;
    if (r == 195) return 17;
    if (r >= 202 && r <= 203) return r - 184;
    if (r == 206) return 20;
    if (r == 209) return 21;
    if (r == 211) return 22;
    if (r == 213) return 23;
    if (r >= 218 && r <= 219) return r - 194;
    if (r == 223) return 26;
    if (r == 227) return 27;
    if (r >= 233 && r <= 234) return r - 205;
    if (r == 239) return 30;
    if (r == 241) return 31;
    return -1;
}

const vec3 AJ_TINT[7] = vec3[](
    vec3(1.0000, 1.0000, 1.0000),
    vec3(0.2314, 0.1647, 0.1020),
    vec3(0.6588, 0.3490, 0.0392),
    vec3(0.6118, 0.5451, 0.4314),
    vec3(0.5569, 0.1686, 0.1686),
    vec3(0.7059, 0.5882, 0.4235),
    vec3(0.9647, 0.8902, 0.7059)
);

float aj_span(float t, float a, float b) {
    return clamp((t - a) / (b - a), 0.0, 1.0);
}

float aj_ease_out(float x) {
    return 1.0 - pow(1.0 - clamp(x, 0.0, 1.0), 3.0);
}

float aj_ease_io(float x) {
    x = clamp(x, 0.0, 1.0);
    return x < 0.5 ? 4.0 * x * x * x : 1.0 - pow(-2.0 * x + 2.0, 3.0) * 0.5;
}

// Called by aetherion_anim for a GUI title glyph (orthographic, pose z 0) whose red is not a skill red. wipe as there.
bool aetherion_journal(inout vec3 pos, inout vec4 col, inout float wipe) {
    ivec3 c = ivec3(round(col.rgb * 255.0));
    int index = aj_index(c.r);
    if (index < 0) {
        return false;
    }
    int n = index * 65536 + c.g * 256 + c.b;
    int role = n / 24000;
    if (role >= 86) {
        return false;
    }
#ifdef AE_ANIM_STILL
    float t = 60.0;
#else
    float start = float(n - role * 24000);
    float elapsed = mod(GameTime * 24000.0 - start + 24000.0, 24000.0);
    float t = elapsed > 24000.0 - 40.0 ? 0.0 : elapsed / 20.0;
    pos.z += 1.0;
#endif
    float guiW = floor(2.0 / ProjMat[0][0] + 0.5);
    float left = floor((guiW - 176.0) * 0.5);
    float x = pos.x - left;
    int corner = gl_VertexID % 4;
    float alpha = 1.0;
    if (role < 84) {
        int motion = role / 7;
        col.rgb = AJ_TINT[min(role - motion * 7, 7 - 1)];
        if (motion == 0) {
            alpha = aj_ease_out(aj_span(t, 0.0200, 0.1600));
        } else if (motion == 1) {
            alpha = 1.0 - aj_ease_out(aj_span(t, 0.0000, 0.1200));
        } else if (motion >= 10) {
            float cs = cos(3.14159265 * aj_ease_io(aj_span(t, 0.0200, 0.4000)));
            if (((x > 88.0000) == (motion == 10)) != (cs >= 0.0)) {
                alpha = 0.0;                                           // the sheet shows its other side
            } else {
                pos.x = left + 88.0000 + (x - 88.0000) * abs(cs);
            }
        } else if (motion == 2) {
#ifndef AE_ANIM_STILL
            wipe = (-12.0000 + 116.0000 * aj_ease_out(aj_span(t, 0.0200, 0.2600)) - abs(x - 88.0000)) / 12.0000;
#endif
        } else if (motion == 3) {
#ifndef AE_ANIM_STILL
            wipe = (abs(x - 88.0000) - 104.0000 + 116.0000 * aj_ease_out(aj_span(t, 0.0200, 0.2400))) / 12.0000;
#endif
        } else if (motion == 4 || motion == 5) {
            float e = aj_ease_out(aj_span(t, 0.0200, 0.2000));
            alpha = e;
            pos.x += (motion == 4 ? 12.0000 : -12.0000) * (1.0 - e);
        } else {
            bool forward = motion == 6 || motion == 8;
            bool fresh = motion <= 7;
            if (!fresh && t >= 0.4000) {
                alpha = 0.0;
            }
#ifndef AE_ANIM_STILL
            float cs = cos(3.14159265 * aj_ease_io(aj_span(t, 0.0200, 0.4000)));
            float edge = forward ? 88.0000 + 86.0000 * cs : 88.0000 - 86.0000 * cs;
            wipe = (fresh == forward ? x - edge : edge - x) / 5.0000 + 3.0000 * aj_span(t, 0.4000 - 0.04, 0.4000);
#endif
        }
    } else {
        // the turning sheet: its quad is drawn between the spine and its free edge; corners 0, 1 are its left edge
        float cs = cos(3.14159265 * aj_ease_io(aj_span(t, 0.0200, 0.4000)));
        float sn = sqrt(max(0.0, 1.0 - cs * cs));
        bool rightCorner = corner >= 2;
        bool lowCorner = corner == 1 || corner == 2;
        bool onRight = (role == 84) == (cs >= 0.0);          // which page it stands over
        float reach = 84.0000 * abs(cs);
        float xl = onRight ? 88.0000 : 88.0000 - reach;
        float xr = onRight ? 88.0000 + reach : 88.0000;
        pos.x = left + (rightCorner ? xr : xl);
        if (rightCorner == onRight) {
            pos.y += (lowCorner ? 3.0000 : -3.0000) * sn;          // the free edge stands nearer: it is taller
        }
        col.rgb = vec3(1.0 - 0.2000 * sn);                          // the paper's own colours, in its own shadow
        alpha = 1.0 - aj_span(t, 0.3700, 0.4300);
    }
    col.a *= alpha;
    return alpha <= 0.0;
}

int ae_index(int r) {
    if (r >= 65 && r <= 68) return r - 65;
    if (r == 71) return 4;
    if (r == 73) return 5;
    if (r == 83) return 6;
    if (r >= 86 && r <= 87) return r - 79;
    if (r == 89) return 9;
    if (r == 93) return 10;
    if (r == 99) return 11;
    if (r >= 101 && r <= 103) return r - 89;
    if (r == 105) return 15;
    if (r >= 113 && r <= 117) return r - 97;
    if (r == 119) return 21;
    if (r == 121) return 22;
    if (r == 131) return 23;
    if (r >= 135 && r <= 137) return r - 111;
    return -1;
}

const vec3 AE_TINT[8] = vec3[](
    vec3(1.0000, 1.0000, 1.0000),
    vec3(0.2314, 0.1647, 0.1020),
    vec3(0.4784, 0.3608, 0.2196),
    vec3(0.6118, 0.5451, 0.4314),
    vec3(0.7059, 0.6431, 0.5176),
    vec3(0.6588, 0.3490, 0.0392),
    vec3(0.8627, 0.8157, 0.7216),
    vec3(0.5569, 0.1686, 0.1686)
);
const float AE_ROW[6] = float[](62.0000, 80.0000, 98.0000, 116.0000, 165.0000, 183.0000);

float ae_span(float t, float a, float b) {
    return clamp((t - a) / (b - a), 0.0, 1.0);
}

float ae_ease_out(float x) {
    return 1.0 - pow(1.0 - clamp(x, 0.0, 1.0), 3.0);
}

float ae_ease_in(float x) {
    x = clamp(x, 0.0, 1.0);
    return x * x * x;
}

float ae_ease_io(float x) {
    x = clamp(x, 0.0, 1.0);
    return x < 0.5 ? 4.0 * x * x * x : 1.0 - pow(-2.0 * x + 2.0, 3.0) * 0.5;
}

// Moves and recolours one vertex of a transition glyph (pos and col start as Position and Color). wipe is the share
// of its alpha the fragment shader keeps, clamped there (64 = all of it). Returns true when the vertex is not drawn.
// On 1.21.1 the glyph is lifted like the pages' still glyphs (aetherion-pages), over vanilla's "Inventory" label.
bool aetherion_anim(inout vec3 pos, inout vec4 col, out float wipe) {
    wipe = 64.0;
    if (ProjMat[3][3] != 1.0 || ProjMat[2][3] != 0.0 || abs(pos.z) > 0.01) {
        return false;
    }
    ivec3 c = ivec3(round(col.rgb * 255.0));
    int index = ae_index(c.r);
    if (index < 0) {
        return aetherion_journal(pos, col, wipe);
    }
    int n = index * 65536 + c.g * 256 + c.b;
    int role = n / 24000;
    if (role >= 73) {
        return false;
    }
#ifdef AE_ANIM_STILL
    float t = 60.0;
#else
    float start = float(n - role * 24000);
    float elapsed = mod(GameTime * 24000.0 - start + 24000.0, 24000.0);
    float t = elapsed > 24000.0 - 40.0 ? 0.0 : elapsed / 20.0;
    pos.z += 1.0;
#endif
    float guiW = floor(2.0 / ProjMat[0][0] + 0.5);
    float guiH = floor(-2.0 / ProjMat[1][1] + 0.5);
    vec2 rel = pos.xy - vec2(floor((guiW - 176.0000) * 0.5), floor((guiH - 222.0000) * 0.5));
    int corner = gl_VertexID % 4;
    vec2 sgn = vec2(corner >= 2 ? 1.0 : -1.0, (corner == 1 || corner == 2) ? 1.0 : -1.0);
    float alpha = 1.0;
    if (role < 56) {
        int motion = role / 8;
        col.rgb = AE_TINT[min(role - motion * 8, 8 - 1)];
        if (motion == 0) {
            alpha = 1.0 - ae_ease_in(ae_span(t, 0.0, 0.12));
        } else if (motion == 1) {
            alpha = ae_ease_out(ae_span(t, 0.02, 0.16));
        } else if (motion == 2) {
            float e = ae_ease_out(ae_span(t, 0.34, 0.50));
            alpha = e;
            pos.y += 2.0 * (1.0 - e);
        } else if (motion == 3) {
#ifndef AE_ANIM_STILL
            wipe = (26.0000 + 174.0000 * ae_ease_io(ae_span(t, 0.16, 0.52)) - rel.x) / 18.0000;
#endif
        } else if (motion == 4) {
            alpha = t >= 0.13 ? 0.0 : 1.0;
#ifndef AE_ANIM_STILL
            wipe = (200.0000 - 174.0000 * ae_ease_in(ae_span(t, 0.0, 0.13)) - rel.x) / 18.0000;
#endif
        } else if (motion == 5) {
#ifndef AE_ANIM_STILL
            wipe = (30.0000 + 206.0000 * ae_ease_out(ae_span(t, 0.11, 0.40)) - rel.y) / 20.0000;
#endif
        } else if (motion == 6) {
#ifndef AE_ANIM_STILL
            alpha = (0.72 + 0.28 * sin(GameTime * 24000.0 / 20.0 * 4.1888)) * ae_span(t, 0.46, 0.62);
#endif
        }
    } else {
        col.rgb = vec3(1.0);
        if (role < 62) {
            pos.y += (AE_ROW[role - 56] - 120.0000) * (1.0 - ae_ease_io(ae_span(t, 0.0, 0.26)));
        } else if (role < 68) {
            pos.y += (120.0000 - AE_ROW[role - 62]) * (1.0 - ae_ease_io(ae_span(t, 0.02, 0.26)));
        } else if (role == 68) {
            float e = ae_ease_out(ae_span(t, 0.10, 0.26));
            alpha = e;
            pos.xy += sgn * (20.0000 * (0.4 * e - 0.4));
        } else if (role == 69 || role == 70) {
            float p = ae_span(t, 0.0, 0.28);
            float s = p < 1.0 ? 0.18 * (1.0 - (2.0 * p - 1.0) * (2.0 * p - 1.0)) : 0.0;
            pos.xy += sgn * ((role == 69 ? 16.0000 : 20.0000) * s);
        } else {
            float p = ae_span(t, 0.0, 0.50);
            pos.xy += sgn * ((role == 71 ? 16.0000 : 20.0000) * 0.7 * ae_ease_out(p));
            alpha = 1.0 - p;
        }
    }
    col.a *= alpha;
    return alpha <= 0.0;
}
// aetherion-anim:end

void main() {
    vec3 pos = Position;
    vec4 col = Color;
    bool drop = aetherion_hud(pos, col);
    if (ProjMat[3][3] == 1.0 && ProjMat[2][3] == 0.0 && abs(pos.z) < 0.01 && aetherion_page(Color)) {
        pos.z += 1.0;
    }
    float wipe;
    drop = aetherion_anim(pos, col, wipe) || drop;
    gl_Position = drop ? vec4(2.0, 2.0, 2.0, 1.0) : ProjMat * ModelViewMat * vec4(pos, 1.0);

    vertexDistance = fog_distance(pos, FogShape);
    vertexColor = col * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
    aeWipe = wipe;
}
