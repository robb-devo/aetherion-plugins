#version 150

in vec3 Position;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec4 vertexColor;
// The tab list's panel (rendertype_gui.fsh draws it): where in its fill this corner is, and where on the screen.
out vec2 tabUV;
out vec2 tabPos;
out float tabFrame;

// Aetherion: the 1.21.1 tab list (PlayerTabOverlay) fills its frame behind header, list and footer with 0x80000000
// and every row with 0x20FFFFFF. Only inside the HUD's layers (pose z > 100: Gui's layered draw lifts each layer
// by 200, a screen such as the chat box draws at z 0) those two fills change: the three frame fills become one
// panel in the HUD's ink and brass (2026-12-13, Robb: every row looked like a strip of its own), drawn per pixel in
// rendertype_gui.fsh; the rows draw nothing, the names stand on the panel. Everything else is vanilla.
const vec4 TAB_FRAME = vec4(0.0, 0.0, 0.0, 128.0 / 255.0);
const vec4 TAB_ROW = vec4(1.0, 1.0, 1.0, 32.0 / 255.0);

// aetherion-tooltip:begin  (tools/gen_tooltip.py)
// Tooltips in the Journal's make. 1.21.1 fills a tooltip's box with 0xF0100010 and draws its frame from 0x505000FF
// down to 0x5028007F; those three colours, wherever they are filled, become dark ink and a brass line.
const vec4 TIP_BOX = vec4(16.0, 0.0, 16.0, 240.0) / 255.0;
const vec4 TIP_FRAME_TOP = vec4(80.0, 0.0, 255.0, 80.0) / 255.0;
const vec4 TIP_FRAME_LOW = vec4(40.0, 0.0, 127.0, 80.0) / 255.0;
const vec4 TIP_INK = vec4(24.0 / 255.0, 19.0 / 255.0, 16.0 / 255.0, 246.0 / 255.0);
const vec4 TIP_BRASS_TOP = vec4(217.0 / 255.0, 174.0 / 255.0, 82.0 / 255.0, 255.0 / 255.0);
const vec4 TIP_BRASS_LOW = vec4(142.0 / 255.0, 105.0 / 255.0, 42.0 / 255.0, 255.0 / 255.0);

vec4 aetherion_tooltip(vec4 c) {
    if (all(lessThan(abs(c - TIP_BOX), vec4(0.002)))) {
        return TIP_INK;
    }
    if (all(lessThan(abs(c - TIP_FRAME_TOP), vec4(0.002)))) {
        return TIP_BRASS_TOP;
    }
    if (all(lessThan(abs(c - TIP_FRAME_LOW), vec4(0.002)))) {
        return TIP_BRASS_LOW;
    }
    return c;
}
// aetherion-tooltip:end

bool isColor(vec4 c, vec4 want) {
    return all(lessThan(abs(c - want), vec4(0.002)));
}

void main() {
    vertexColor = aetherion_tooltip(Color);
    tabUV = vec2(0.0);
    tabPos = Position.xy;
    tabFrame = 0.0;
    if (Position.z > 100.0) {
        if (isColor(Color, TAB_FRAME)) {
            // GuiGraphics.fill swaps its corners first (x0 >= x1, y0 >= y1), then writes (x0, y0), (x0, y1), (x1, y1),
            // (x1, y0): bottom-right, top-right, top-left, bottom-left (seen in the UI probe's real client)
            int corner = gl_VertexID % 4;
            tabUV = vec2(corner <= 1 ? 1.0 : 0.0, (corner == 0 || corner == 3) ? 1.0 : 0.0);
            tabFrame = 1.0;
        } else if (isColor(Color, TAB_ROW)) {
            vertexColor = vec4(0.0);
        }
    }
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
