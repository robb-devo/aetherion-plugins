#ifndef AE_LIGHTING
#define AE_LIGHTING 1
/*  Shared surface lighting (deferred opaque + forward translucents). Needs sky, shadow, lightvol.  */

#define BLOCK_LIGHT_POWER 2.2
const vec3 torchWarm = vec3(1.0, 0.60, 0.30);

float lmBlockCurve(float b) {
    /* vanilla-shaped, but falling off faster: pools of light around lamps with darker corners between them,
       and LIGHT floods and corridor lamps still don't turn into nukes */
    b = max(b, 0.0);   /* interpolation can round a lightmap near 0 just below zero; pow() of that is undefined */
    return pow(b, 3.2) * 0.92 + pow(b, 12.0) * 0.30;
}
float lmSkyCurve(float s) { return s * s * (3.0 - 2.0 * s) * s; }


/* coloured block light: vanilla light level for intensity + occlusion, the voxel flood for hue,
   plus any light vanilla doesn't know about (BlockDisplay props, held items, glowing glass)      */
vec3 blockLight(vec2 lm, vec3 playerPos, vec3 nW, Scene s) {
    float vI = lmBlockCurve(lm.x);
    vec3 light = vI * torchWarm;
    #if defined COLORED_LIGHT && defined LIGHTVOL_SAMPLERS
        float fade = voxelEdgeFade(playerPos);
        if (fade > 0.0) {
            vec3 vol = sampleLightVolume(playerPos + nW * 0.55) * fade;
            float m = max3(vol);
            vec3 hue = vol / max(m, 1e-5);
            hue = max(mix(vec3(luma(hue)), hue, CL_SATURATION), 0.0);  /* lamps keep their colour, not a pale tint */
            hue *= 1.0 / max(luma(hue), 0.25) * luma(torchWarm);   /* hue at torch-equivalent energy */
            float w = saturate(m * 24.0);
            light = vI * mix(torchWarm, hue, w);
            float extra = max(m - lm.x * 0.92, 0.0);
            light += hue * lmBlockCurve(saturate(extra * 1.15)) * 1.25;
        }
    #endif
    /* under the open sky by day the sun outshines every lamp (vanilla lets the sky light level win): lamps tint
       their surroundings at dusk, at night and indoors, not the sunny square around them */
    float daySky = lmSkyCurve(lm.y) * dayFactor() * (1.0 - 0.5 * rainStrength);
    light *= mix(1.0, 0.25, daySky);
    return light * BLOCK_LIGHT_POWER * CL_STRENGTH * mix(1.0, 1.15, nightFactor());
}

vec3 caveAmbient(Scene s, float skyLm) {
    return vec3(0.010, 0.012, 0.018) * s.cave * (1.0 - skyLm) * NIGHT_BRIGHTNESS;
}

float ggxSpec(vec3 n, vec3 v, vec3 l, float rough) {
    vec3 h = safeNormalize(v + l);
    float nh = saturate(dot(n, h)), nl = saturate(dot(n, l)), nv = saturate(dot(n, v));
    float a = max(rough * rough, 0.002), a2 = a * a;
    float d = a2 / (PI * sq(nh * nh * (a2 - 1.0) + 1.0));
    float k = a * 0.5;
    float g = 1.0 / ((nl * (1.0 - k) + k) * (nv * (1.0 - k) + k));
    return d * g * nl * 0.25;
}
float fresnelSchlick(float cosT, float f0) { return f0 + (1.0 - f0) * pow(1.0 - saturate(cosT), 5.0); }

/* everything except emission and reflections */
vec3 surfaceLight(vec3 albedo, vec3 nW, vec3 viewDirW, vec2 lm, float ao, vec3 playerPos, Scene s,
                  vec3 shadow, float sss, float smooth_, float metal) {
    vec3 L = lightDirWorld();
    float NdotL = dot(nW, L);
    vec3 direct = directIrradiance(s);
    vec3 sun = direct * shadow * saturate(NdotL);
    /* thin foliage lets light through */
    if (sss > 0.0) {
        float back = pow(saturate(dot(-viewDirW, L)), 6.0);
        sun += direct * shadow * sss * (0.25 + 1.6 * back) * 0.45;
    }
    float skyC = lmSkyCurve(lm.y);
    vec3 amb = ambientSky(s) * skyC * (0.95 + 0.25 * nW.y);
    /* light bouncing off the sunlit ground and walls: a warm fill on faces turned away from the sky, so shade is
       soft and coloured instead of flat grey */
    amb += direct * (0.045 + 0.035 * saturate(-nW.y)) * skyC * (0.6 + 0.4 * saturate(-NdotL));
    amb += caveAmbient(s, lm.y);
    vec3 blk = blockLight(lm, playerPos, nW, s);
    vec3 diffuse = albedo * (sun + (amb + blk) * ao) * (1.0 - metal * 0.85);
    if (smooth_ > 0.05) {
        /* sun / moon highlight with Fresnel: glancing light makes even stone and wood glint */
        float rough = 1.0 - smooth_;
        vec3 h = safeNormalize(-viewDirW + L);
        vec3 f0 = mix(vec3(0.04), albedo, metal);
        vec3 F = f0 + (1.0 - f0) * pow(1.0 - saturate(dot(h, -viewDirW)), 5.0);
        float spec = ggxSpec(nW, -viewDirW, L, max(rough, 0.08));
        diffuse += direct * shadow * min(spec, 60.0) * F * PI * smooth_;
    }
    if (nightVision > 0.0) diffuse += albedo * nightVision * 0.35;
    return diffuse;
}

vec3 emissive(vec3 albedo, float e, int id, Scene s) {
    if (e <= 0.0) return vec3(0.0);
    float night = nightFactor();
    float boost = s.glow * (1.0 + 0.55 * night);
    vec3 c = albedo * e * emissionPower(id) * EMISSION_STRENGTH * boost;
    /* keep warm emitters warm, saturated emitters saturated (no bleaching to white) */
    return c;
}

#endif
