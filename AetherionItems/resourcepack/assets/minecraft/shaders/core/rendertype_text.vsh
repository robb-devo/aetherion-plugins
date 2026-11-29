#version 150

#moj_import <fog.glsl>

// Vanilla rendertype_text plus the Aetherion HUD (AetherionItems/tools/gen_carrier.py).
// The HUD is the title of the first boss bar (text y = 3). Its glyphs are coloured (76, 4 * code, b):
//   code  0..39  status frame, top left; y += 2 * code; b = palette index
//   code 40..63  radar block, top right; state = (code - 40) / 8 pushes it under the vanilla effect icons
//                (top at 3 / 27 / 52 GUI px), part = (code - 40) % 8: 0 disc, 1 marker (y = b - 64),
//                2..7 a label row at y = 66 + 4 * (part - 2).
// or (77, 64 * state + palette, y): the cards under the radar, y px below the radar block's top (same state);
// or (78, palette, y + 128): the focus element, y px from the middle of the screen, centred like the crosshair.
// Cards and the focus element also carry vanilla-font text (its glyph tops sit at GUI y 3).
// The HUD is drawn at eff screen px per art px: the GUI scale, capped by the screen size, so a huge GUI
// scale does not blow it up. Their drop shadows (19, code, b / 4) are dropped. Only vertices at GUI y 1.5..100
// are looked at: the title's glyphs reach from y 3 (vanilla text) to y 91 (the tallest frame plate). Everything
// else is vanilla.

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform vec2 ScreenSize;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;

// aetherion-hud:begin  (newer_clients.py copies this block into the shaders of newer clients)
const int PAL_N = 63;
const vec3 PALETTE[PAL_N] = vec3[](
    vec3(1.0000, 1.0000, 1.0000),
    vec3(0.8784, 0.2510, 0.3059),
    vec3(0.4275, 0.7333, 0.2275),
    vec3(0.4157, 0.3922, 0.4549),
    vec3(0.5255, 0.8039, 0.9333),
    vec3(0.9490, 0.8510, 0.8118),
    vec3(0.7098, 0.6627, 0.7373),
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
    vec3(0.8118, 0.7804, 0.9020),
    vec3(0.5608, 0.5255, 0.6275),
    vec3(0.4980, 0.8275, 1.0000),
    vec3(0.8510, 0.6431, 0.2549),
    vec3(0.3843, 0.8510, 0.4667),
    vec3(0.3098, 0.6588, 0.3843),
    vec3(1.0000, 0.9451, 0.8549),
    vec3(0.3529, 0.3294, 0.4000),
    vec3(0.3333, 0.3765, 0.8784),
    vec3(0.2471, 0.6392, 0.3020),
    vec3(0.1843, 0.7098, 0.7098),
    vec3(0.7843, 0.2275, 0.2275),
    vec3(0.6353, 0.3098, 0.8157),
    vec3(1.0000, 0.6667, 0.0000),
    vec3(0.6667, 0.6667, 0.6667),
    vec3(0.4902, 0.4627, 0.5647),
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
    vec3(0.0471, 0.0431, 0.0627),
    vec3(0.1647, 0.1490, 0.2000)
);

const float MARGIN = 3.0;
const float RADAR = 64.0;

// Moves and recolours one vertex of a HUD carrier glyph (pos and col start as Position and Color).
// Returns true for the drop shadow of a carrier glyph: that vertex is not drawn.
bool aetherion_hud(inout vec3 pos, inout vec4 col) {
    if (ProjMat[3][3] != 1.0 || ProjMat[2][3] != 0.0 || pos.y <= 1.5 || pos.y >= 100.0) {
        return false;
    }
    ivec3 c = ivec3(round(col.rgb * 255.0));
    if (c.r == 19 && c.g < 64) {
        return true;
    }
    if ((c.r != 76 || (c.g & 3) != 0) && c.r != 77 && c.r != 78) {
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
        // a card under the radar: same right margin, same steps under the effect icons
        int cardState = c.g / 64;
        col.rgb = PALETTE[min(c.g - cardState * 64, PAL_N - 1)];
        float cardTop = cardState == 0 ? 3.0 : (cardState == 1 ? 27.0 : 52.0);
        float cardLeft = floor(guiW * gui / eff + 0.001) - MARGIN - RADAR;
        pos.x = (cardLeft + local.x) * k;
        pos.y = cardTop + (local.y + float(c.b)) * k;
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

void main() {
    vec3 pos = Position;
    vec4 col = Color;
    bool drop = aetherion_hud(pos, col);
    gl_Position = drop ? vec4(2.0, 2.0, 2.0, 1.0) : ProjMat * ModelViewMat * vec4(pos, 1.0);

    vertexDistance = fog_distance(pos, FogShape);
    vertexColor = col * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
}
