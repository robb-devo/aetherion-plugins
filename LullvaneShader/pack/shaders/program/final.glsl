/*  final: bloom, exposure, telegraph-safe filmic tonemap, district grade, optional cinematic
    vignette / grain / chromatic fringe, FXAA, dither.                                              */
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
uniform sampler2D colortex0;
uniform sampler2D colortex7;
uniform sampler2D colortex8;

/* buffer formats (Iris reads these from any program) */
/*
const int colortex0Format = RGBA16F;
const int colortex1Format = RGBA16;
const int colortex2Format = RGBA8;
const int colortex3Format = RGBA16F;
const int colortex4Format = RGBA16F;
const int colortex5Format = RGBA16F;
const int colortex6Format = RGBA16F;
const bool colortex6Clear = false;
const int colortex7Format = RGBA16;
const int colortex8Format = RGBA16F;
const bool colortex5Clear = false;
const bool colortex8Clear = false;
const vec4 colortex3ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const vec4 colortex7ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const vec4 colortex2ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const vec4 colortex1ClearColor = vec4(0.5, 0.5, 0.0, 0.0);
*/

layout(location = 0) out vec4 outFinal;

vec4 tileRect(int k) {
    if (k == 1) return vec4(0.0, 0.0, 0.5, 0.5);
    float x = 0.0;
    for (int j = 2; j < k; j++) x += exp2(-float(j)) + 0.01;
    return vec4(x, 0.51, exp2(-float(k)), exp2(-float(k)));
}

vec3 bloomAt(vec2 uv, Scene s) {
    vec3 b = vec3(0.0);
    float wsum = 0.0;
    for (int k = 1; k <= 7; k++) {
        vec4 r = tileRect(k);
        float w = pow(0.82, float(k - 1)) * (k >= 5 ? 1.0 + 0.3 * (s.bloom - 1.0) : 1.0);
        b += texture(colortex8, r.xy + uv * r.zw).rgb * w;
        wsum += w;
    }
    return b / wsum;
}

vec3 fetchHdr(vec2 uv) { return texture(colortex0, uv).rgb; }

void main() {
    Scene s = getScene();
    vec2 uv = texcoord;
    vec3 color = fetchHdr(uv);
    float exposure = sceneExposure(s);
    bool ui = abs(texture(colortex7, uv).a - 0.25) < 0.05;

    #if AA_MODE == 1
    if (!ui) {
        vec2 px = 1.0 / vec2(viewWidth, viewHeight);
        float lC = luma(acesFit(color * exposure));
        float lN = luma(acesFit(fetchHdr(uv + vec2(0.0, px.y)) * exposure));
        float lS = luma(acesFit(fetchHdr(uv - vec2(0.0, px.y)) * exposure));
        float lE = luma(acesFit(fetchHdr(uv + vec2(px.x, 0.0)) * exposure));
        float lW = luma(acesFit(fetchHdr(uv - vec2(px.x, 0.0)) * exposure));
        float range = max(max(lN, lS), max(max(lE, lW), lC)) - min(min(lN, lS), min(min(lE, lW), lC));
        if (range > max(0.045, max(max(lN, lS), max(lE, lW)) * 0.12)) {
            vec2 dir = vec2(-((lN + lS) - (lE + lW)), (lN + lE) - (lS + lW));
            dir = normalize(dir + 1e-6) * px * 0.75;
            vec3 a = 0.5 * (fetchHdr(uv + dir * 0.5) + fetchHdr(uv - dir * 0.5));
            vec3 b = 0.5 * a + 0.25 * (fetchHdr(uv + dir * 1.8) + fetchHdr(uv - dir * 1.8));
            color = mix(a, b, 0.5);
        }
    }
    #endif

    #if AA_MODE == 2
    if (!ui && SHARPEN > 0.0) {
        /* the temporal filter softens a little: give the texture detail back (contrast-adaptive) */
        vec2 px = 1.0 / vec2(viewWidth, viewHeight);
        vec3 n = fetchHdr(uv + vec2(0.0, px.y)), so = fetchHdr(uv - vec2(0.0, px.y));
        vec3 e = fetchHdr(uv + vec2(px.x, 0.0)), w = fetchHdr(uv - vec2(px.x, 0.0));
        vec3 blur = (n + so + e + w) * 0.25;
        float lc = luma(color);
        float mn = min(lc, min(min(luma(n), luma(so)), min(luma(e), luma(w))));
        float mxv = max(lc, max(max(luma(n), luma(so)), max(luma(e), luma(w))));
        float amt = SHARPEN * saturate(1.0 - (mxv - mn) / max(mxv, 1e-3));
        color = max(color + (color - blur) * amt, color * 0.5);
    }
    #endif

    #if CHROMATIC == 1
    {
        float amt = 0.0012 * (1.0 + s.heat * 1.5 + (s.look == LOOK_VOID ? 1.0 : 0.0));
        vec2 d = (uv - 0.5) * amt;
        color.r = fetchHdr(uv + d).r;
        color.b = fetchHdr(uv - d).b;
    }
    #endif

    #ifdef BLOOM
    if (!ui) {
        vec3 bl = bloomAt(uv, s);
        float strength = 0.075 * BLOOM_STRENGTH * s.bloom;
        color = color * (1.0 - strength * 0.5) + bl * strength;
    }
    #endif

    color *= exposure;

    #if VIGNETTE > 0
    {
        float v = length((uv - 0.5) * vec2(aspectRatio, 1.0) * (VIGNETTE == 2 ? 1.05 : 0.8));
        color *= mix(1.0, smoothstep(1.15, 0.25, v), 0.55);
    }
    #endif

    color = tonemap(color, s.telegraphSafe);
    if (!ui) color = grade(color, s);

    #if FILM_GRAIN > 0
        float g = hash12(gl_FragCoord.xy + fract(frameTimeCounter * 13.7) * 300.0) - 0.5;
        color += g * (FILM_GRAIN == 2 ? 0.035 : 0.018) * (0.4 + 0.6 * (1.0 - luma(color)));
    #endif

    #if DEBUG_VIEW == 1 && AE_WORLD == 0
        /* district debug: fog density / glow / heat / wet as RGBA bars */
        if (uv.y < 0.04) color = vec3(aeFogDensity * 60.0, aeGlow * 0.5, aeHeat);
    #endif
    #if DEBUG_VIEW == 6
        color = texture(colortex8, uv).rgb * exposure;
    #endif

    color = toSRGB(color);
    color += (ign(gl_FragCoord.xy) - 0.5) / 255.0;
    outFinal = vec4(color, 1.0);
}
#endif
