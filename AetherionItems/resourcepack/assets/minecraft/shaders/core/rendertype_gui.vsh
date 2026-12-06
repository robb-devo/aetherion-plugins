#version 150

in vec3 Position;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec4 vertexColor;

// Aetherion (2026-12-06, Robb: the tab list's "dunkelgraue Kaestchen" go): the 1.21.1 tab list
// (PlayerTabOverlay) fills its frame behind header, list and footer with 0x80000000 and every row with
// 0x20FFFFFF. Those two fills, and only inside the HUD's layers (pose z > 100: Gui's layered draw lifts each
// layer by 200, a screen such as the chat box draws at z 0), become: no frame at all, the rows a dark violet
// glass in the colours of the tab plates. Everything else is vanilla.
const vec4 TAB_FRAME = vec4(0.0, 0.0, 0.0, 128.0 / 255.0);
const vec4 TAB_ROW = vec4(1.0, 1.0, 1.0, 32.0 / 255.0);
const vec4 ROW_GLASS = vec4(24.0 / 255.0, 19.0 / 255.0, 36.0 / 255.0, 150.0 / 255.0);

bool isColor(vec4 c, vec4 want) {
    return all(lessThan(abs(c - want), vec4(0.002)));
}

void main() {
    vec3 pos = Position;
    vertexColor = Color;
    if (Position.z > 100.0) {
        if (isColor(Color, TAB_FRAME)) {
            vertexColor = vec4(0.0);
        } else if (isColor(Color, TAB_ROW)) {
            vertexColor = ROW_GLASS;
            // rows are 8 px on a 9 px pitch; without the frame the 1 px gap would show the world as a stripe.
            // fill() writes a quad top-left, bottom-left, bottom-right, top-right: the 2nd and 3rd go down one px.
            int corner = gl_VertexID % 4;
            if (corner == 1 || corner == 2) {
                pos.y += 1.0;
            }
        }
    }
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
}
