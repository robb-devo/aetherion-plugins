/*  Forward-lit translucents and effects (drawn after the deferred pass into colortex3, the
    translucent layer that composite refracts, reflects and merges).
    Flavours: FW_WATER FW_ENT_TRANS FW_BLOCK_TRANS FW_PARTICLES FW_WEATHER FW_CLOUDS
              FW_LIGHTNING FW_GLINT FW_EYES FW_BEAM FW_BASIC                                      */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/materials.glsl"
#include "/lib/scene.glsl"
#include "/lib/wave.glsl"
#include "/lib/sky.glsl"
#define SHADOW_SAMPLERS 1
#include "/lib/shadow.glsl"
#define LIGHTVOL_SAMPLERS 1
#include "/lib/lightvol.glsl"
#include "/lib/lighting.glsl"
#include "/lib/water.glsl"
#include "/lib/post.glsl"
#include "/lib/taa.glsl"

uniform sampler2D gtexture;
uniform int entityId;
uniform int blockEntityId;
uniform int currentRenderedItemId;
uniform ivec2 atlasSize;

/* =============================================================================== VERTEX */
#ifdef STAGE_VERTEX
in vec4 mc_Entity;
in vec2 mc_midTexCoord;

out vec2 uv;
out vec2 lm;
out vec4 vcolor;
out vec3 nW;
out vec3 playerPos;
out vec2 midUv;
flat out int matId;

void main() {
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lm = saturate(((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy - 1.0 / 32.0) * (16.0 / 15.0));
    vcolor = gl_Color;
    nW = normalize(mat3(gbufferModelViewInverse) * (gl_NormalMatrix * gl_Normal));
    midUv = mc_midTexCoord;
    matId = int(mc_Entity.x + 0.5);
    #if defined FW_ENT_TRANS
        matId = currentRenderedItemId > 0 && currentRenderedItemId < 256 ? currentRenderedItemId : 0;
    #elif defined FW_BLOCK_TRANS
        matId = blockEntityId > 0 && blockEntityId < 256 ? blockEntityId : 0;
    #endif
    vec3 viewPos = (gl_ModelViewMatrix * gl_Vertex).xyz;
    playerPos = viewToPlayer(viewPos);
    #if defined FW_WATER
        if (matId == M_WATER && nW.y > 0.5) {
            /* gentle real swell on the surface itself */
            vec3 wp = playerPos + cameraPosition;
            playerPos.y += (waterHeight(wp.xz) - 0.5) * 0.06 * WATER_WAVES;
            viewPos = playerToView(playerPos);
        }
    #endif
    gl_Position = gl_ProjectionMatrix * vec4(viewPos, 1.0);
    gl_Position.xy += taaOffset() * gl_Position.w;
}
#endif

/* =============================================================================== FRAGMENT */
#ifdef STAGE_FRAGMENT
in vec2 uv;
in vec2 lm;
in vec4 vcolor;
in vec3 nW;
in vec3 playerPos;
in vec2 midUv;
flat in int matId;

#if defined FW_WATER || defined FW_ENT_TRANS
/* RENDERTARGETS: 3,7 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outInfo;
#define HAS_INFO 1
#else
/* RENDERTARGETS: 3 */
layout(location = 0) out vec4 outColor;
#endif

/* glass: lit surface + the glass itself becoming light */
vec4 shadeGlass(vec4 c, int id, vec3 n, Scene s, float displayGlow) {
    vec3 viewDir = normalize(playerPos);
    vec3 albedo = toLinear(c.rgb);
    vec3 tint = albedo;
    if (isStainedGlass(id)) tint = toLinear(dyeColor(glassDye(id)));
    float dither = ign(gl_FragCoord.xy);
    vec3 shadow = vec3(1.0);
    #ifndef AE_NO_SUN
        shadow = sampleShadow(playerPos, n, saturate(dot(n, lightDirWorld())), dither, 0.0);
    #endif
    vec3 lit = surfaceLight(albedo, n, viewDir, lm, 1.0, playerPos, s, shadow, 0.0, 0.75, 0.0);
    float a = c.a;

    /* glow: base glass glow (strongest at night and in glowcap / void / boss contexts) plus the
       light that passes through it from nearby emitters */
    float night = nightFactor();
    float glow = GLASS_GLOW * s.glow * (0.10 + 0.55 * night);
    #if defined COLORED_LIGHT
        vec3 vol = sampleLightVolume(playerPos - n * 0.3) * voxelEdgeFade(playerPos);
        glow += GLASS_GLOW * max3(vol) * 1.4;
    #endif
    glow += displayGlow;
    vec3 emit = tint / max(max3(tint), 0.08) * glow * (isStainedGlass(id) ? 1.0 : 0.35);

    if (id == M_TINTED) {
        /* void glass: soft absorption, a faint violet edge */
        vec2 local = (uv - midUv) * vec2(atlasSize) / 16.0;
        float edge = smoothstep(0.30, 0.48, max(abs(local.x), abs(local.y)));
        emit = vec3(0.45, 0.15, 0.95) * edge * (0.25 + 0.75 * s.glow * 0.5) * GLASS_GLOW;
        a = max(a, 0.82);
        lit *= 0.35;
    }
    if (id == M_PORTAL) {
        float sw = fbm2(uv * 120.0 + frameTimeCounter * 0.4, 3);
        emit = vec3(0.55, 0.18, 1.0) * (1.5 + 2.0 * sw) * s.glow;
        lit *= 0.2;
    }
    if (id == M_ICE) { a = max(a, 0.55); lit *= 1.1; }

    /* fresnel sky sheen */
    float f = fresnelSchlick(saturate(dot(-viewDir, n)), 0.04);
    vec3 refl = skyGradient(reflect(viewDir, n), s) * lmSkyCurve(lm.y) * f;
    vec3 col = lit + refl / max(a, 0.05) + emit / max(a, 0.05);
    return vec4(col, a);
}

void main() {
    Scene s = getScene();
    vec4 c = texture(gtexture, uv) * vcolor;

#if defined FW_WATER
    if (matId == M_WATER) {
        vec3 wn = nW.y > 0.5 ? waterNormal(playerPos + cameraPosition, max(rainStrength, s.rainSim)) : nW;
        outColor = vec4(0.0);
        outInfo = vec4(encodeNormal(wn), float(M_WATER) / 255.0, 1.0);
        return;
    }
    if (c.a < 0.01) discard;
    int id = matId;
    if (id == 0) id = M_GLASS;           /* unknown translucent terrain behaves like clear glass */
    outColor = shadeGlass(c, id, nW, s, 0.0);
    outInfo = vec4(encodeNormal(nW), float(id) / 255.0, 1.0);

#elif defined FW_ENT_TRANS
    if (c.a < 0.01) discard;
    if (entityId == E_TEXT_DISPLAY || entityId == E_PLAYER) {
        /* TalkUx bubbles, name plates: shown exactly as vanilla would, untouched by fog/bloom */
        outColor = vec4(uiToHdr(c.rgb, sceneExposure(s)), c.a);
        outInfo = vec4(0.5, 0.5, 0.0, c.a > 0.5 ? 0.25 : 0.0);   /* 0.25 = UI marker */
        return;
    }
    float dg = 0.0;
    if ((entityId == E_BLOCK_DISPLAY || entityId == E_ITEM_DISPLAY) && lm.x > 0.93 && lm.y > 0.93)
        dg = DISPLAY_GLOW * (0.6 + 1.2 * saturation(c.rgb));
    int id = matId > 0 ? matId : M_GLASS;
    outColor = shadeGlass(c, id, nW, s, dg);
    outInfo = vec4(encodeNormal(nW), float(id) / 255.0, 1.0);

#elif defined FW_BLOCK_TRANS
    if (c.a < 0.01) discard;
    float light = max(lm.x, lm.y * (0.25 + 0.75 * dayFactor()));
    outColor = vec4(uiToHdr(c.rgb * mix(0.35, 1.0, light), sceneExposure(s)), c.a);

#elif defined FW_PARTICLES
    if (c.a < 0.02) discard;
    vec3 albedo = toLinear(c.rgb);
    vec3 col;
    if (lm.x > 0.96 && lm.y > 0.96) {
        col = albedo * 3.5 * s.glow * EMISSION_STRENGTH;            /* full-bright particles glow */
    } else {
        vec3 amb = ambientSky(s) * lmSkyCurve(lm.y) + caveAmbient(s, lm.y);
        vec3 dir = directIrradiance(s) * 0.55 * smoothstep(0.3, 0.9, lm.y);
        col = albedo * (amb + dir + blockLight(lm, playerPos, vec3(0.0, 1.0, 0.0), s));
        /* telegraph dust stays readable at night and in boss fog */
        float sat = saturation(c.rgb);
        col = max(col, uiToHdr(c.rgb * 0.75, sceneExposure(s)) * sat * s.telegraphSafe);
    }
    outColor = vec4(col, c.a);

#elif defined FW_WEATHER
    if (c.a < 0.01) discard;
    vec3 col = ambientSky(s) * 0.9 + directIrradiance(s) * 0.15 + blockLight(lm, playerPos, vec3(0, 1, 0), s) * 0.5;
    bool snow = c.r > 0.7 && c.g > 0.7 && c.b > 0.7 && biome_precipitation == 2;
    outColor = vec4(col * (snow ? 1.2 : 0.75), c.a * (snow ? 0.9 : 0.35));

#elif defined FW_CLOUDS
    #if CLOUDS != 2
        discard;
    #else
        if (c.a < 0.01) discard;
        vec3 col = ambientSky(s) * 1.1 + directIrradiance(s) * 0.6 * (0.5 + 0.5 * nW.y);
        outColor = vec4(col * toLinear(c.rgb), c.a * 0.85);
    #endif

#elif defined FW_LIGHTNING
    outColor = vec4(vec3(0.75, 0.78, 1.0) * 14.0, 0.6);

#elif defined FW_GLINT
    outColor = vec4(toLinear(c.rgb) * 0.8, 0.0);

#elif defined FW_EYES
    if (c.a < 0.01) discard;
    outColor = vec4(toLinear(c.rgb) * 3.0 * s.glow, c.a);

#elif defined FW_BEAM
    if (c.a < 0.01) discard;
    outColor = vec4(toLinear(c.rgb) * 5.0 * s.glow * EMISSION_STRENGTH, c.a);

#else /* FW_BASIC: block outline, leads */
    outColor = vec4(toLinear(vcolor.rgb), vcolor.a);
#endif
}
#endif
