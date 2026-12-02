#ifndef AE_SHADOW
#define AE_SHADOW 1

#define SHADOW_DISTORT 0.86

vec3 distortShadow(vec3 p) {
    float f = length(p.xy) * SHADOW_DISTORT + (1.0 - SHADOW_DISTORT);
    p.xy /= f;
    p.z *= 0.25;
    return p;
}
float shadowDistortFactor(vec2 p) { return length(p) * SHADOW_DISTORT + (1.0 - SHADOW_DISTORT); }

#ifdef SHADOW_SAMPLERS
uniform sampler2DShadow shadowtex0HW;
uniform sampler2DShadow shadowtex1HW;
uniform sampler2D shadowtex1;
uniform sampler2D shadowcolor0;

vec2 vogel(int i, int n, float phi) {
    float r = sqrt((float(i) + 0.5) / float(n));
    float th = float(i) * 2.39996323 + phi;
    return r * vec2(cos(th), sin(th));
}

/* playerPos: camera-relative world position. Returns coloured visibility of the shadow light. */
vec3 sampleShadow(vec3 playerPos, vec3 worldNormal, float NdotL, float dither, float extraSoft) {
    float dist = length(playerPos);
    if (dist > shadowDistance * 0.98) return vec3(1.0);
    vec3 sv = (shadowModelView * vec4(playerPos, 1.0)).xyz;
    vec3 sc = (shadowProjection * vec4(sv, 1.0)).xyz;
    float df = shadowDistortFactor(sc.xy);
    /* normal-offset bias grows with distortion and grazing angle */
    float texel = 2.0 / float(shadowMapResolution);
    vec3 nOff = mat3(shadowModelView) * worldNormal;
    sc += (mat3(shadowProjection) * nOff) * df * texel * (1.4 + 2.0 * (1.0 - NdotL));
    vec3 p = distortShadow(sc) * 0.5 + 0.5;
    p.z -= 0.00008 * df;
    if (any(lessThan(p, vec3(0.0))) || any(greaterThan(p.xy, vec2(1.0)))) return vec3(1.0);

    float radius = texel * 0.5 / df;
    #if SHADOW_QUALITY >= 3
        /* contact hardening: blocker search on the opaque map */
        float blk = 0.0, cnt = 0.0;
        for (int i = 0; i < 6; i++) {
            vec2 o = vogel(i, 6, dither * TAU) * texel * 6.0;
            float d = texture(shadowtex1, p.xy + o).r;
            if (d < p.z) { blk += p.z - d; cnt += 1.0; }
        }
        float pen = cnt > 0.0 ? blk / cnt : 0.0;
        radius *= clamp(pen * 900.0, 0.8, 7.0);
    #endif
    radius *= 1.0 + extraSoft;

    #if SHADOW_QUALITY == 0
        const int N = 1;
    #elif SHADOW_QUALITY == 1
        const int N = 4;
    #elif SHADOW_QUALITY == 2
        const int N = 8;
    #else
        const int N = 14;
    #endif
    float solid = 0.0, all = 0.0;
    vec3 tint = vec3(0.0);
    for (int i = 0; i < N; i++) {
        vec2 o = N == 1 ? vec2(0.0) : vogel(i, N, dither * TAU) * radius * 2.4;
        vec3 q = vec3(p.xy + o, p.z);
        float s1 = texture(shadowtex1HW, q);
        solid += s1;
        #ifdef COLORED_SHADOWS
            float s0 = texture(shadowtex0HW, q);
            all += s0;
            if (s1 > s0 + 0.01) {
                vec4 sc0 = texture(shadowcolor0, q.xy);
                tint += sc0.rgb * (s1 - s0);
            }
        #endif
    }
    solid /= float(N);
    #ifdef COLORED_SHADOWS
        all /= float(N);
        tint /= float(N);
        vec3 vis = vec3(all) + tint;
        return min(vis, vec3(solid));
    #else
        return vec3(solid);
    #endif
}

/* cheap single tap for volumetrics (coloured) */
vec3 shadowAt(vec3 playerPos) {
    vec3 sc = (shadowProjection * vec4((shadowModelView * vec4(playerPos, 1.0)).xyz, 1.0)).xyz;
    vec3 p = distortShadow(sc) * 0.5 + 0.5;
    if (any(lessThan(p, vec3(0.0))) || any(greaterThan(p, vec3(1.0)))) return vec3(1.0);
    float s1 = texture(shadowtex1HW, p);
    #ifdef COLORED_SHADOWS
        float s0 = texture(shadowtex0HW, p);
        vec3 t = s1 > s0 + 0.01 ? texture(shadowcolor0, p.xy).rgb * (s1 - s0) : vec3(0.0);
        return min(vec3(s0) + t, vec3(s1));
    #else
        return vec3(s1);
    #endif
}
#endif

#endif
