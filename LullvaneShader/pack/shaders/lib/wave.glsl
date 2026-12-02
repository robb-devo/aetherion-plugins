#ifndef AE_WAVE
#define AE_WAVE 1

float windStrength() {
    #if AE_WORLD == 0 && defined DISTRICTS
        float w = aeWind;
    #elif AE_WORLD == 5 || AE_WORLD == 6
        float w = 0.25;
    #else
        float w = 0.45;
    #endif
    return w * (1.0 + rainStrength * 0.8 + thunderStrength * 0.6);
}

/* worldPos: absolute block-space position of the vertex; anchored: 1 = top of an anchored plant */
vec3 waveOffset(int id, vec3 worldPos, float anchored) {
    #ifndef WAVING_PLANTS
        return vec3(0.0);
    #else
    float w = windStrength();
    float t = frameTimeCounter;
    vec3 off = vec3(0.0);
    if (id == M_LEAVES || id == M_CHERRY_LEAVES) {
        float ph = worldPos.x * 0.55 + worldPos.z * 0.45 + worldPos.y * 0.3;
        off.x = sin(t * 1.9 + ph) * 0.035 + sin(t * 3.7 + ph * 1.7) * 0.012;
        off.z = cos(t * 1.6 + ph * 1.2) * 0.030;
        off.y = sin(t * 2.3 + ph * 0.8) * 0.012;
        off *= 0.5 + w;
    } else if (id == M_PLANT || id == M_PLANT_FREE || id == M_VINE) {
        float ph = worldPos.x * 0.8 + worldPos.z * 0.6;
        float gust = 0.6 + 0.4 * sin(t * 0.35 + worldPos.x * 0.05);
        off.x = sin(t * 2.4 + ph) * 0.07 * gust + sin(t * 5.1 + ph * 2.1) * 0.015;
        off.z = cos(t * 2.0 + ph * 1.3) * 0.05 * gust;
        off *= (0.4 + w) * (id == M_PLANT ? anchored : 1.0) * (id == M_VINE ? 0.5 : 1.0);
    }
    return off;
    #endif
}

#endif
