/*  Deferred: lights every opaque pixel (sun/moon with coloured shadows, sky, coloured block light,
    emission, wet + snow surfaces, SSAO) and paints the sky.                                       */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/materials.glsl"
#include "/lib/scene.glsl"
#include "/lib/sky.glsl"
#define SHADOW_SAMPLERS 1
#include "/lib/shadow.glsl"
#define LIGHTVOL_SAMPLERS 1
#include "/lib/lightvol.glsl"
#include "/lib/lighting.glsl"

#ifdef STAGE_VERTEX
out vec2 texcoord;
void main() { gl_Position = ftransform(); texcoord = gl_MultiTexCoord0.xy; }
#endif

#ifdef STAGE_FRAGMENT
in vec2 texcoord;
uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D colortex2;
uniform sampler2D depthtex0;

/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outNormal;
layout(location = 2) out vec4 outSurface;   /* for composite: albedo (reflection tint of metals) + material id */

float ssao(vec3 viewPos, vec3 nV, float dither) {
    #if SSAO == 0
        return 1.0;
    #else
        #if SSAO == 1
            const int N = 6;
        #else
            const int N = 12;
        #endif
        float occ = 0.0;
        float radius = 0.55;
        for (int i = 0; i < N; i++) {
            vec3 h = hash33(vec3(gl_FragCoord.xy, float(i) + dither * 7.0)) * 2.0 - 1.0;
            h = normalize(h + nV * 1.05);
            float scale = (float(i) + dither) / float(N);
            vec3 sp = viewPos + h * radius * mix(0.15, 1.0, scale * scale);
            vec3 ss = viewToScreen(sp);
            if (ss.x < 0.0 || ss.x > 1.0 || ss.y < 0.0 || ss.y > 1.0) continue;
            float sd = texture(depthtex0, ss.xy).r;
            vec3 sv = screenToView(ss.xy, sd);
            float diff = sv.z - sp.z;
            occ += step(0.03, diff) * (1.0 - smoothstep(0.0, 1.2, diff));
        }
        return 1.0 - occ / float(N) * 0.85;
    #endif
}

void main() {
    Scene s = getScene();
    float depth = texture(depthtex0, texcoord).r;
    vec3 viewPos = screenToView(texcoord, depth);
    vec3 playerPos = viewToPlayer(viewPos);
    vec3 dirW = normalize(playerPos);
    vec4 nl = texture(colortex1, texcoord);
    outNormal = nl;

    if (depth >= 1.0) {
        outColor = vec4(skyFull(dirW, s, true), 1.0);
        outSurface = vec4(0.0);
        return;
    }

    vec3 albedo = toLinear(texture(colortex0, texcoord).rgb);
    vec4 mat = texture(colortex2, texcoord);
    int id = int(mat.r * 255.0 + 0.5);
    float emission = mat.g;
    float ao = mat.b;
    int fl = int(mat.a * 255.0 + 0.5);
    vec3 nW = decodeNormal(nl.rg);
    vec2 lm = vec2(unpack2x8a(nl.b), unpack2x8b(nl.b));
    float smoothness = unpack2x8a(nl.a);
    float metal = unpack2x8b(nl.a);
    vec3 sfc = surfaceOf(id);
    float sss = sfc.z;
    float dither = ignT(gl_FragCoord.xy);
    bool hand = (fl & F_HAND) != 0;

    /* ---- weather on surfaces */
    vec3 wp = playerPos + cameraPosition;
    #ifdef WET_SURFACES
    {
        float rainWet = max(wetness, s.rainSim * 0.8);
        float wet = max(rainWet * smoothstep(0.82, 0.97, lm.y), s.wet * smoothstep(0.5, 0.9, lm.y));
        if (isFoliage(id) || emission > 0.5 || hand) wet = 0.0;
        if (wet > 0.0) {
            float up = smoothstep(0.4, 0.9, nW.y);
            float puddle = smoothstep(0.45, 0.75, fbm2(wp.xz * 0.35, 3)) * up;
            float w = wet * mix(0.55, 1.0, up);
            albedo *= 1.0 - 0.30 * w * (1.0 - metal);
            smoothness = max(smoothness, mix(0.45, 0.93, puddle) * w);
        }
    }
    #endif
    #ifdef SNOW_COVER
    {
        float cover = s.snowCover;
        if (biome_precipitation == 2) cover = max(cover, wetness * 0.8);
        if (cover > 0.0 && !hand && emission < 0.5) {
            float n = fbm2(wp.xz * 0.6, 3);
            float m = smoothstep(0.55, 0.85, nW.y) * smoothstep(0.85, 0.97, lm.y) * smoothstep(0.35, 0.6, n + cover * 0.35);
            albedo = mix(albedo, vec3(0.92, 0.95, 1.0), m * cover);
            smoothness = mix(smoothness, 0.35, m * cover);
            sss = mix(sss, 0.3, m * cover);
        }
    }
    #endif

    /* ---- shadows */
    vec3 shadow = vec3(1.0);
    #ifndef AE_NO_SUN
    if (hand) {
        shadow = vec3(smoothstep(0.6, 0.95, float(eyeBrightnessSmooth.y) / 240.0));
    } else {
        float NdotL = dot(nW, lightDirWorld());
        if (NdotL > -0.02 || sss > 0.0) {
            shadow = sampleShadow(playerPos, nW, saturate(NdotL), dither, sss > 0.0 ? 1.0 : 0.0);
        } else {
            shadow = vec3(0.0);
        }
        /* beyond the shadow map: skylight decides */
        float far01 = smoothstep(shadowDistance * 0.80, shadowDistance * 0.97, length(playerPos));
        shadow = mix(shadow, vec3(smoothstep(0.75, 0.95, lm.y)), far01);
        /* caves: no sun through rock even if the map missed it */
        shadow *= smoothstep(0.05, 0.35, lm.y);
    }
    #endif

    vec3 nV = mat3(gbufferModelView) * nW;
    float occl = hand ? 1.0 : ssao(viewPos, nV, dither);
    float aoAll = ao * occl;

    vec3 col = surfaceLight(albedo, nW, dirW, lm, aoAll, playerPos, s, shadow, sss, smoothness, metal);
    col += emissive(albedo, emission, id, s);

    #if DEBUG_VIEW == 2 && defined COLORED_LIGHT
        col = sampleLightVolume(playerPos + nW * 0.55);
    #elif DEBUG_VIEW == 3
        col = vec3(float(id % 7) / 6.0, float(id % 13) / 12.0, emission);
    #elif DEBUG_VIEW == 5
        col = nW * 0.5 + 0.5;
    #elif DEBUG_VIEW == 7
        col = shadow * saturate(dot(nW, lightDirWorld()));
    #elif DEBUG_VIEW == 8
        col = vec3(lm, aoAll);
    #endif

    outColor = vec4(col, 1.0);
    outNormal = vec4(nl.rg, nl.b, pack2x8(hand ? 0.0 : smoothness, metal));
    outSurface = vec4(sqrt(saturate(albedo)), float(id) / 255.0);
}
#endif
