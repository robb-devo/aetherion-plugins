#version 150

// Written by AetherionItems/tools/gen_tab_art.py (write_shader); edit there.
in vec4 vertexColor;
in vec2 tabUV;
in vec2 tabPos;
in float tabFrame;

uniform vec4 ColorModulator;

out vec4 fragColor;

// The tab list's panel (2026-12-13): PlayerTabOverlay fills its frame three times, header, list and footer, each
// right under the one before and all as wide; rendertype_gui.vsh marks those fills. Here they become one plate in
// the HUD's make: an ink body, a dark outline, one brass rim lit from the top left, a dark line inside it, the
// corners cut by two pixels; a brass groove under the header and over the footer. Which fill a pixel belongs to
// comes from where the fill starts: the header's at GUI y 9.0 (the overlay starts at 10, one pixel above it),
// the list's at 82.0 (the header has 8 lines of 9, then one pixel), the footer's anywhere lower.
const vec4 OUTLINE = vec4(11.0, 8.0, 6.0, 255.0) / 255.0;
const vec4 RIM_LIT = vec4(199.0, 154.0, 58.0, 255.0) / 255.0;
const vec4 RIM_SHADE = vec4(125.0, 85.0, 36.0, 255.0) / 255.0;
const vec4 RIM_IN = vec4(42.0, 23.0, 14.0, 255.0) / 255.0;
const vec4 BODY = vec4(36.0, 26.0, 19.0, 236.0) / 255.0;
const vec4 GROOVE_DARK = vec4(11.0, 8.0, 6.0, 255.0) / 255.0;
const vec4 GROOVE_LIT = vec4(125.0, 85.0, 36.0, 255.0) / 255.0;
const float HEAD_TOP = 9.0;
const float LIST_TOP = 82.0;
const float GROOVE_INSET = 6.0;

vec4 tabPanel(vec2 local, vec2 size) {
    float top = tabPos.y - local.y;
    bool head = top < HEAD_TOP + 0.5;
    bool list = abs(top - LIST_TOP) < 0.5;
    bool foot = !head && !list;
    float lx = floor(local.x);
    float rx = floor(size.x - local.x);
    float ty = floor(local.y);
    float by = floor(size.y - local.y);
    float ex = min(lx, rx);
    float ey = head ? ty : (foot ? by : 1.0e4);
    float e = min(min(ex, ey), ex + ey - 2.0);
    if (e < 0.0) {
        return vec4(0.0);
    }
    if (e < 1.0) {
        return OUTLINE;
    }
    if (e < 2.0) {
        bool lit = ey < ex ? head : lx <= rx;
        return lit ? RIM_LIT : RIM_SHADE;
    }
    if (e < 3.0) {
        return RIM_IN;
    }
    if (ex >= GROOVE_INSET) {
        if ((head && by == 3.0) || (foot && ty == 2.0)) {
            return GROOVE_DARK;
        }
        if ((head && by == 2.0) || (foot && ty == 3.0)) {
            return GROOVE_LIT;
        }
    }
    return BODY;
}

void main() {
    vec4 color = vertexColor;
    // the derivatives first, while every pixel of the 2x2 block takes part: the fill's size in GUI pixels
    vec2 size = abs(vec2(dFdx(tabPos.x) / max(abs(dFdx(tabUV.x)), 1.0e-9), dFdy(tabPos.y) / max(abs(dFdy(tabUV.y)), 1.0e-9)));
    if (tabFrame > 0.5) {
        color = tabPanel(tabUV * size, size);
    }
    if (color.a == 0.0) {
        discard;
    }
    fragColor = color * ColorModulator;
}
