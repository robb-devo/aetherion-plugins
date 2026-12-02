#ifndef AE_FOG
#define AE_FOG 1
/*  District fog: one density field shared by the volumetric march and the cheap analytic path.
    Harbour sea-fog hugs the water, Borderlands haze is dry and high, the Veil swallows the ferry,
    World Eater stays clear.                                                                        */

float phaseHG(float mu, float g) { float g2 = g * g; return (1.0 - g2) / (4.0 * PI * pow(1.0 + g2 - 2.0 * g * mu, 1.5)); }
float phaseFog(float mu) { return mix(phaseHG(mu, -0.15), phaseHG(mu, 0.78), 0.55); }

float weatherFog(Scene s) {
    return rainStrength * 0.0045 + thunderStrength * 0.003 + s.rainSim * 0.0025;
}

/* wp = absolute world position */
float fogDensity(vec3 wp, Scene s, bool noise) {
    float above = max(wp.y - s.fogHeight, 0.0);
    float d = s.fogDensity * exp(-above * s.fogFalloff);
    /* a whisper of aerial perspective everywhere so distance reads */
    d += 0.00022 * exp(-max(wp.y - 64.0, 0.0) * 0.004);
    d += weatherFog(s) * exp(-above * 0.01);
    if (noise && s.haze > 0.0) {
        float t = frameTimeCounter;
        vec3 q = wp * vec3(0.022, 0.05, 0.022) + vec3(t * 0.035 * (0.5 + s.wind), 0.0, t * 0.02);
        float n = fbm3(q, 2);
        d *= mix(1.0, saturate(n * 2.2 - 0.25) * 1.8, s.haze);
    }
    return d * FOG_STRENGTH;
}

/* cheap optical depth along a segment (no noise), 6 trapezoid taps */
float fogOpticalDepth(vec3 start, vec3 end, Scene s) {
    float len = distance(start, end);
    if (len <= 0.0) return 0.0;
    float tau = 0.0;
    const int N = 6;
    for (int i = 0; i <= N; i++) {
        float w = (i == 0 || i == N) ? 0.5 : 1.0;
        tau += w * fogDensity(mix(start, end, float(i) / float(N)), s, false);
    }
    return tau * len / float(N);
}

/* analytic in-scatter for a segment: sky-coloured fog + the sun's forward glow + district tint */
vec4 analyticFog(vec3 startW, vec3 endW, vec3 dirW, Scene s, float skyAccess) {
    float tau = fogOpticalDepth(startW, endW, s);
    float T = exp(-tau);
    vec3 fogLight = fogLightColor(dirW, s) * 0.85;
    #ifndef AE_NO_SUN
        float mu = dot(dirW, lightDirWorld());
        fogLight += directIrradiance(s) * phaseFog(mu) * 2.2 * skyAccess;
    #endif
    fogLight *= s.fogTint;
    return vec4(fogLight * (1.0 - T), T);
}

#endif
