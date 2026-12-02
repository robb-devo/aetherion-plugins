/*  Block outline and other lines. Iris renders lines through its core-profile path only (no "compatibility"
    profile, which Mesa and macOS drivers refuse), with Iris' core attributes; Minecraft 1.21 draws a line as a thin
    quad, so the vertex shader widens it on screen itself.                                                         */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/taa.glsl"

#ifdef STAGE_VERTEX
in vec3 vaPosition;
in vec4 vaColor;
in vec3 vaNormal;
uniform mat4 modelViewMatrix;
uniform mat4 projectionMatrix;
out vec4 vcolor;

void main() {
    vec2 screen = vec2(viewWidth, viewHeight);
    const mat4 VIEW_SCALE = mat4(mat3(1.0 - 1.0 / 256.0));
    vec4 a = projectionMatrix * VIEW_SCALE * modelViewMatrix * vec4(vaPosition, 1.0);
    vec4 b = projectionMatrix * VIEW_SCALE * modelViewMatrix * vec4(vaPosition + vaNormal, 1.0);
    vec3 n1 = a.xyz / a.w, n2 = b.xyz / b.w;
    vec2 dir = normalize((n2.xy - n1.xy) * screen + 1e-6);
    vec2 off = vec2(-dir.y, dir.x) * 2.0 / screen;
    if (off.x < 0.0) off = -off;
    gl_Position = vec4((n1 + vec3((gl_VertexID % 2 == 0) ? off : -off, 0.0)) * a.w, a.w);
    gl_Position.xy += taaOffset() * gl_Position.w;
    vcolor = vaColor;
}
#endif

#ifdef STAGE_FRAGMENT
in vec4 vcolor;
/* RENDERTARGETS: 3 */
layout(location = 0) out vec4 outColor;
void main() {
    outColor = vec4(toLinear(vcolor.rgb), vcolor.a);
}
#endif
