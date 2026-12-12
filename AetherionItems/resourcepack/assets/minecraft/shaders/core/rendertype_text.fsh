#version 150

#moj_import <fog.glsl>

// Vanilla rendertype_text plus the skill pages' wipes (AetherionItems/tools/tree_anim.py, written by gen_carrier.py):
// aeWipe is 64 for every other glyph, so nothing else changes.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in float aeWipe;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    color.a *= clamp(aeWipe, 0.0, 1.0);
    if (color.a < 0.1) {
        discard;
    }
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
