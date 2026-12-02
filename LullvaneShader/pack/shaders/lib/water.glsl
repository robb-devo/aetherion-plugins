#ifndef AE_WATER
#define AE_WATER 1

float waterHeight(vec2 p) {
    float t = frameTimeCounter;
    float h = 0.0;
    h += vnoise2(p * vec2(0.32, 0.55) + vec2(t * 0.32, t * 0.11)) * 0.50;
    h += vnoise2(rot2(0.7) * p * 0.85 + vec2(-t * 0.45, t * 0.28)) * 0.26;
    h += vnoise2(rot2(-1.1) * p * 1.9 + vec2(t * 0.85, -t * 0.55)) * 0.13;
    h += vnoise2(p * 3.9 + vec2(-t * 1.3, t * 1.1)) * 0.06;
    return h;
}

float rainRipples(vec2 p, float amount) {
    if (amount <= 0.0) return 0.0;
    vec2 cell = floor(p * 1.6);
    vec2 f = fract(p * 1.6);
    float r = 0.0;
    for (int i = 0; i < 2; i++) {
        vec2 h = hash22(cell + float(i) * 13.1);
        float ph = fract(frameTimeCounter * 0.9 + h.x);
        float d = length(f - h);
        r += sin(clamp((d - ph * 0.7) * 40.0, -PI, PI)) * (1.0 - ph) * (1.0 - smoothstep(0.0, 0.7, d));
    }
    return r * amount * 0.05;
}

vec3 waterNormal(vec3 worldPos, float rain) {
    vec2 p = worldPos.xz;
    float e = 0.06;
    float k = 0.55 * WATER_WAVES;
    float h0 = waterHeight(p);
    float hx = waterHeight(p + vec2(e, 0.0));
    float hz = waterHeight(p + vec2(0.0, e));
    float rp = rainRipples(p, rain);
    float rx = rainRipples(p + vec2(e, 0.0), rain);
    float rz = rainRipples(p + vec2(0.0, e), rain);
    vec2 g = vec2(hx - h0 + rx - rp, hz - h0 + rz - rp) / e;
    return normalize(vec3(-g.x * k, 1.0, -g.y * k));
}

float caustics(vec3 worldPos) {
    float t = frameTimeCounter * 0.6;
    vec2 p = worldPos.xz * 0.9 + worldPos.y * 0.15;
    float a = abs(vnoise2(p + vec2(t, t * 0.6)) - 0.5);
    float b = abs(vnoise2(rot2(1.3) * p * 1.3 - vec2(t * 0.8, -t * 0.5)) - 0.5);
    float c = 1.0 - saturate((a + b) * 3.2);
    return pow(c, 4.0) * 2.2 + 0.25;
}

#endif
