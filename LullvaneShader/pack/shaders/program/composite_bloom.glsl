/*  composite3: bloom source (exposure-aware soft knee, telegraph-safe energy cap)
    composite4: mip-based bloom tiles packed into one atlas (colortex8).                           */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/materials.glsl"
#include "/lib/scene.glsl"
#include "/lib/post.glsl"

#ifdef STAGE_VERTEX
out vec2 texcoord;
void main() { gl_Position = ftransform(); texcoord = gl_MultiTexCoord0.xy; }
#endif

#ifdef STAGE_FRAGMENT
in vec2 texcoord;

#if defined BLOOM_SOURCE
uniform sampler2D colortex0;
uniform sampler2D colortex7;
/* RENDERTARGETS: 4 */
layout(location = 0) out vec4 outBloom;
void main() {
    #ifndef BLOOM
        outBloom = vec4(0.0);
    #else
    Scene s = getScene();
    vec3 c = texture(colortex0, texcoord).rgb;
    float e = sceneExposure(s);
    float l = luma(c) * e;
    float w = 0.22 + 0.78 * smoothstep(0.45, 2.6, l);
    vec3 b = c * w;
    /* cap per-pixel energy so a red commit shadow can't flood the screen */
    float cap = mix(60.0, 18.0, s.telegraphSafe) / e;
    float m = max3(b);
    if (m > cap) b *= cap / m;
    if (abs(texture(colortex7, texcoord).a - 0.25) < 0.05) b = vec3(0.0);   /* text never blooms */
    outBloom = vec4(b, 1.0);
    #endif
}

#elif defined BLOOM_TILES
uniform sampler2D colortex4;
const bool colortex4MipmapEnabled = true;
/* RENDERTARGETS: 8 */
layout(location = 0) out vec4 outTiles;

/* tile 1 fills the lower-left quarter, tiles 2..7 sit in a row above it */
vec4 tileRect(int k) {
    if (k == 1) return vec4(0.0, 0.0, 0.5, 0.5);
    float x = 0.0;
    for (int j = 2; j < k; j++) x += exp2(-float(j)) + 0.01;
    return vec4(x, 0.51, exp2(-float(k)), exp2(-float(k)));
}

void main() {
    #ifndef BLOOM
        outTiles = vec4(0.0);
    #else
    vec2 uv = texcoord;
    vec3 acc = vec3(0.0);
    for (int k = 1; k <= 7; k++) {
        vec4 r = tileRect(k);
        vec2 local = (uv - r.xy) / r.zw;
        float pad = 2.0 * exp2(float(k)) / viewWidth;
        if (local.x < -pad || local.y < -pad || local.x > 1.0 + pad || local.y > 1.0 + pad) continue;
        local = clamp(local, 0.0, 1.0);
        float lod = float(k);
        vec2 texel = exp2(lod) / vec2(viewWidth, viewHeight);
        vec3 s = vec3(0.0);
        float ws = 0.0;
        for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) {
            float w = exp(-0.5 * float(x * x + y * y) / 1.6);
            s += textureLod(colortex4, local + vec2(x, y) * texel, lod - 1.0).rgb * w;
            ws += w;
        }
        acc = s / ws;
        break;
    }
    outTiles = vec4(acc, 1.0);
    #endif
}
#endif
#endif
