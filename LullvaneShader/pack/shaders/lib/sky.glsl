#ifndef AE_SKY
#define AE_SKY 1
/*  Aetherion sky: analytic day/dusk/night gradient, sun, moon, stars, procedural clouds,
    cloud sea under the islands, aurora, and the event skies (Helios tear + supernova,
    World Eater void, Last Sky, Theatre, Sealed).                                                  */

/* ---------------------------------------------------------------- light colours */
vec3 sunTransmittance(float e) {
    float airmass = 1.0 / max(e + 0.10, 0.035);
    return exp(-vec3(0.045, 0.105, 0.245) * airmass);
}

float moonBrightness() {
    float phase = float(moonPhase);              // 0 = full ... 4 = new
    return 0.25 + 0.75 * (0.5 + 0.5 * cos(phase * PI / 4.0));
}

vec3 sunIrradiance(Scene s) {
    float e = sunElevation();
    vec3 c = vec3(1.0, 0.95, 0.86) * 2.7 * sunTransmittance(e) * smoothstep(-0.04, 0.06, e);
    c *= mix(1.0, 0.35, rainStrength) * s.sunVis;
    return c;
}
vec3 moonIrradiance(Scene s) {
    float e = moonDirWorld().y;
    return vec3(0.50, 0.62, 0.95) * 0.055 * moonBrightness() * smoothstep(-0.04, 0.10, e) * mix(1.0, 0.4, rainStrength) * s.moonVis * NIGHT_BRIGHTNESS;
}
/* the light that casts the shadow map (Iris switches sun/moon at the horizon) */
vec3 directIrradiance(Scene s) {
    #ifdef AE_NO_SUN
        return vec3(0.0);
    #else
        return sunElevation() > -0.02 ? sunIrradiance(s) : moonIrradiance(s);
    #endif
}

/* ---------------------------------------------------------------- base gradient */
vec3 skyGradient(vec3 dir, Scene s) {
    #if AE_WORLD == 1
        return toLinear(fogColor) * 0.6;
    #elif AE_WORLD == 2
        return vec3(0.012, 0.006, 0.020) + vec3(0.04, 0.02, 0.06) * pow(saturate(1.0 - abs(dir.y)), 4.0);
    #else
    vec3 sd = sunDirWorld();
    float e = sd.y;
    float dayF = smoothstep(-0.08, 0.25, e);
    float duskF = exp(-sq((e - 0.02) * 6.0));
    float y = dir.y;

    /* a clear, slightly cyan blue overhead that pales toward the horizon */
    vec3 zen = mix(vec3(0.0035, 0.0060, 0.0150) * NIGHT_BRIGHTNESS, vec3(0.24, 0.52, 1.00), dayF);
    vec3 hor = mix(vec3(0.0110, 0.0160, 0.0300) * NIGHT_BRIGHTNESS, vec3(0.68, 0.86, 1.12), dayF);
    zen = mix(zen, vec3(0.20, 0.19, 0.40), duskF * 0.55);
    vec2 dh = dir.xz / max(length(dir.xz), 1e-4);
    vec2 sh = sd.xz / max(length(sd.xz), 1e-4);
    float towardSun = saturate(dot(dh, sh) * 0.5 + 0.5);
    hor = mix(hor, vec3(1.32, 0.62, 0.24), duskF * (0.35 + 0.65 * towardSun * towardSun));   /* golden toward the sun */

    float h = saturate(y);
    vec3 sky = mix(zen, hor, pow(1.0 - h, 3.2));
    /* below the horizon the floating islands look down into a deep, soft void */
    float below = saturate(-y * 2.5);
    sky = mix(sky, hor * vec3(0.55, 0.62, 0.80) + zen * 0.25, below);

    /* sun + moon glow */
    float mu = dot(dir, sd);
    vec3 sunC = vec3(1.0, 0.93, 0.85) * sunTransmittance(max(e, 0.0)) * smoothstep(-0.12, 0.02, e);
    sky += sunC * (pow(saturate(mu), 10.0) * 0.45 + pow(saturate(mu), 90.0) * 1.6) * (0.4 + 0.6 * dayF + duskF) * s.sunVis;
    float muM = dot(dir, moonDirWorld());
    sky += vec3(0.45, 0.55, 0.85) * pow(saturate(muM), 24.0) * 0.06 * moonBrightness() * (1.0 - dayF) * s.moonVis;

    /* weather: overcast flattens and greys the sky */
    float overcast = max(rainStrength, s.rainSim * 0.6);
    sky = mix(sky, vec3(luma(sky)) * vec3(0.92, 0.96, 1.0) * 0.75, overcast * 0.7);
    return sky * s.skyTint;
    #endif
}

vec3 ambientSky(Scene s) {
    #if AE_WORLD == 1
        return toLinear(fogColor) * 0.5 + 0.12;
    #elif AE_WORLD == 2
        return vec3(0.07, 0.05, 0.10);
    #else
        vec3 up = skyGradient(vec3(0.0, 1.0, 0.0), s);
        vec3 side = skyGradient(normalize(vec3(1.0, 0.25, 0.3)), s);
        vec3 a = (up * 0.55 + side * 0.45) * 0.9;
        a = mix(vec3(luma(a)), a, 0.6);                                         /* skylight is bluish, not blue */
        a *= mix(vec3(1.0), vec3(1.22, 0.98, 0.80), duskFactor() * 0.8);         /* a low sun warms the whole sky */
        #if AE_WORLD == 6
            a = vec3(0.020, 0.012, 0.035);
        #endif
        return a + vec3(0.004, 0.005, 0.008) * NIGHT_BRIGHTNESS;
    #endif
}

/* ---------------------------------------------------------------- stars */
vec3 starField(vec3 dir, float vis) {
    if (vis <= 0.0) return vec3(0.0);
    float a = sunAngle * TAU;
    vec3 d = dir;
    d.xy = rot2(a) * d.xy;                       /* the sky turns with the sun */
    vec3 p = d * 260.0;
    vec3 cell = floor(p);
    float h = hash13(cell);
    float thr = 1.0 - 0.026 * vis;
    if (h < thr) return vec3(0.0);
    vec3 c = cell + 0.25 + 0.5 * hash33(cell + 7.0);
    float dist = length(p - c);
    /* at least about one screen pixel wide, so stars stay crisp points instead of flickering specks */
    float pxCells = 520.0 / (viewHeight * gbufferProjection[1][1]);
    float size0 = 0.10 + 0.14 * hash13(cell + 3.1);
    float size = max(size0, 0.7 * pxCells);
    float b = (1.0 - smoothstep(0.0, size, dist)) * sqrt(size0 / size);
    float tw = 0.65 + 0.35 * sin(frameTimeCounter * (2.0 + 5.0 * h) + h * 50.0);
    vec3 tint = mix(vec3(0.75, 0.85, 1.0), vec3(1.0, 0.85, 0.65), hash13(cell + 11.0));
    return tint * b * tw * 0.9 * (0.4 + 2.0 * (h - thr) / (1.0 - thr));
}

/* ---------------------------------------------------------------- night band (Skyrim-style) */
/* the great circle the band follows, in sky space (turns with the stars) */
const vec3 BAND_N = vec3(0.34, 0.26, 0.90);

float bandCore(vec3 d) {
    float x = dot(d, normalize(BAND_N));
    return exp(-x * x * 18.0);
}

vec3 nightBand(vec3 dir, float vis) {
    #ifndef NIGHT_NEBULA
        return vec3(0.0);
    #else
    if (vis <= 0.0) return vec3(0.0);
    vec3 d = dir;
    d.xy = rot2(sunAngle * TAU) * d.xy;
    float core = bandCore(d);
    if (core < 0.02) return vec3(0.0);
    vec3 n = normalize(BAND_N);
    vec2 q = vec2(dot(d, normalize(cross(n, vec3(0.0, 1.0, 0.0)))), dot(d, n)) * 3.2;
    float cloud = fbm2(q * 2.0 + 11.0, 4);
    float dust = fbm2(q * 5.5 - 3.0, 3);
    vec3 c = mix(vec3(0.10, 0.22, 0.55), vec3(0.50, 0.20, 0.62), cloud) + vec3(0.12, 0.42, 0.46) * cloud * cloud * cloud;
    float lanes = 1.0 - 0.65 * smoothstep(0.52, 0.72, dust);   /* dark dust lanes down the middle */
    return c * core * (0.30 + 0.70 * cloud) * lanes * vis * 0.030 * NEBULA_STRENGTH;
    #endif
}

/* ---------------------------------------------------------------- celestial bodies */
vec3 sunDisc(vec3 dir, Scene s) {
    vec3 sd = sunDirWorld();
    float mu = dot(dir, sd);
    float size = s.look == LOOK_HELIOS ? 0.9975 : 0.99965;
    float disc = smoothstep(size - 0.00012, size + 0.00005, mu);
    vec3 col = vec3(1.0, 0.95, 0.86) * sunTransmittance(max(sd.y, 0.0)) * 90.0;
    if (s.look == LOOK_HELIOS) {
        /* ochre dying star: dark limb, burning corona */
        float limb = smoothstep(0.9975, 1.0, mu);
        col = mix(vec3(1.0, 0.45, 0.10), vec3(1.0, 0.82, 0.45), limb) * 60.0;
        col += vec3(1.0, 0.55, 0.2) * pow(saturate(mu), 400.0) * 18.0;
    }
    return col * disc * s.sunVis * (1.0 - rainStrength * 0.85);
}

vec3 moonDisc(vec3 dir, Scene s) {
    vec3 md = moonDirWorld();
    float mu = dot(dir, md);
    float r = 0.99955;
    if (mu < r - 0.0002) return vec3(0.0);
    /* local disc coords for phase + maria */
    vec3 t = normalize(cross(md, vec3(0.0, 0.0, 1.0)));
    vec3 b = cross(t, md);
    vec2 uv = vec2(dot(dir, t), dot(dir, b)) / sqrt(1.0 - r * r);
    float disc = 1.0 - smoothstep(0.96, 1.02, length(uv));
    float ph = float(moonPhase);
    float k = cos(ph * PI / 4.0);                 /* 1 full ... -1 new */
    float lit = smoothstep(-0.05, 0.05, uv.x * (ph < 4.0 ? -1.0 : 1.0) * 1.0 + k);
    float maria = 0.75 + 0.25 * vnoise2(uv * 3.0 + 4.0);
    return vec3(0.82, 0.88, 1.0) * 2.2 * disc * lit * maria * s.moonVis * (1.0 - rainStrength * 0.8) * NIGHT_BRIGHTNESS;
}

/* ---------------------------------------------------------------- clouds */
vec4 cloudPlane(vec3 dir, float altitude, float coverage, float thickness, Scene s, float scale) {
    float camY = cameraPosition.y;
    float dy = altitude - camY;
    if (dir.y * dy <= 0.0) return vec4(0.0);
    float t = dy / dir.y;
    if (t > 6000.0) return vec4(0.0);
    vec2 p = (cameraPosition.xz + dir.xz * t) * scale;
    vec2 wind = vec2(frameTimeCounter * 0.004, frameTimeCounter * 0.0015) * (0.5 + s.wind);
    float n = fbm2(p + wind, 5);
    float n2 = fbm2(p * 2.7 - wind * 1.7, 3);
    float d = saturate((n * 0.75 + n2 * 0.25 - (1.0 - coverage)) / thickness);
    if (d <= 0.0) return vec4(0.0);
    vec3 sd = lightDirWorld();
    /* the side of a cloud that faces the sun is where there is less cloud a little further toward the sun */
    float lit = saturate(0.5 + (n - fbm2(p + wind + sd.xz * 0.07, 3)) * 3.0);
    float thick = d * d * (3.0 - 2.0 * d);
    vec3 direct = directIrradiance(s);
    vec3 amb = ambientSky(s);
    vec3 col;
    if (dy > 0.0) {
        /* seen from below: thick bellies grey, thin edges bright, silver linings around the sun */
        float silver = pow(saturate(dot(dir, sd)), 6.0) * (1.0 - thick);
        col = amb * mix(1.15, 0.75, thick) + direct * (0.22 + 0.48 * lit) * mix(1.0, 0.45, thick) + direct * silver * 0.8;
    } else {
        /* seen from above (the cloud sea): sunlit tops, the deeper the brighter */
        col = amb * 0.9 + direct * (0.30 + 0.45 * lit) * mix(0.75, 1.0, thick);
    }
    float fade = exp(-t * 0.00045) * smoothstep(0.0, 0.08, abs(dir.y));
    return vec4(col, d * fade);
}

/* ---------------------------------------------------------------- aurora */
vec3 aurora(vec3 dir, float amount) {
    if (amount <= 0.0 || dir.y <= 0.02) return vec3(0.0);
    vec3 acc = vec3(0.0);
    for (int i = 0; i < 8; i++) {
        float h = 1.0 + float(i) * 0.08;
        vec2 p = dir.xz / dir.y * h * 0.6;
        float north = smoothstep(0.2, 1.6, -p.y);
        float band = fbm2(vec2(p.x * 0.7 + frameTimeCounter * 0.02, float(i) * 0.3), 3);
        float curtain = pow(saturate(1.0 - abs(sin(p.x * 1.3 + band * 5.0 + frameTimeCounter * 0.05)) ), 6.0);
        vec3 c = mix(vec3(0.15, 1.0, 0.55), vec3(0.55, 0.25, 1.0), float(i) / 8.0);
        acc += c * curtain * north * band;
    }
    return acc * amount * 0.05 * smoothstep(0.02, 0.25, dir.y);
}

/* ---------------------------------------------------------------- the tear (Helios / World Eater) */
vec3 riftOverlay(vec3 dir, float amount, inout float darken) {
    if (amount <= 0.0) return vec3(0.0);
    vec3 n = normalize(vec3(0.28, 0.32, 1.0));
    float w = 0.07 + 0.05 * fbm2(dir.xy * 6.0 + frameTimeCounter * 0.01, 3);
    float dist = abs(dot(dir, n));
    float inside = 1.0 - smoothstep(w * 0.4, w, dist);
    float rim = (1.0 - smoothstep(w, w * 1.6, dist)) - inside;
    darken = max(darken, inside * amount);
    float swirl = fbm2(vec2(dot(dir, cross(n, vec3(0, 1, 0))) * 9.0 + frameTimeCounter * 0.03, dist * 40.0), 3);
    return (vec3(0.55, 0.18, 1.0) * rim * 1.8 + vec3(0.30, 0.05, 0.55) * inside * swirl * 0.35) * amount;
}

/* ---------------------------------------------------------------- fantasy planets (day + night) */
vec4 planetDisc(vec3 dir, vec3 c, float radius, vec3 colA, vec3 colB, float bands, float ringTilt, float ring) {
    vec3 t = normalize(cross(c, vec3(0.0, 1.0, 0.0)));
    vec3 b = cross(t, c);
    float along = dot(dir, c);
    if (along <= 0.0) return vec4(0.0);
    vec2 uv = vec2(dot(dir, t), dot(dir, b)) / radius;
    float r = length(uv);
    vec3 sd = sunDirWorld();
    vec4 o = vec4(0.0);
    /* ring (drawn behind and in front of the body) */
    vec2 ru = rot2(ringTilt) * uv;
    float rr = length(vec2(ru.x, ru.y / 0.26));
    float ringMask = ring * smoothstep(1.35, 1.42, rr) * (1.0 - smoothstep(2.1, 2.25, rr)) * (0.55 + 0.45 * sin(rr * 38.0));
    bool ringFront = ru.y < 0.0;
    if (r < 1.0) {
        vec3 n = normalize(t * uv.x + b * uv.y + c * sqrt(max(1.0 - r * r, 0.0)) * -1.0);
        float lat = uv.y + 0.15 * uv.x;
        float band = 0.5 + 0.5 * sin(lat * bands + vnoise2(uv * 3.0 + 7.0) * 2.5);
        vec3 surf = mix(colA, colB, band);
        surf *= 0.82 + 0.30 * vnoise2(uv * 7.0 + colA.rg * 13.0) + 0.10 * vnoise2(uv * 19.0 - 3.0);
        float lit = saturate(dot(-n, sd) * 0.9 + 0.25);
        float rim = pow(r, 6.0);
        vec3 col = surf * (0.10 + 1.1 * lit) + mix(colB, vec3(1.0), 0.4) * rim * 0.6;
        o = vec4(col, 1.0 - smoothstep(0.97, 1.0, r));
        if (ringFront && ringMask > 0.0) o.rgb = mix(o.rgb, mix(colA, vec3(1.0), 0.5) * 0.9, ringMask * 0.8);
    } else if (ringMask > 0.0) {
        o = vec4(mix(colA, vec3(1.0), 0.5) * 0.9, ringMask * 0.8);
    }
    /* soft atmosphere halo */
    float halo = exp(-max(r - 1.0, 0.0) * 6.0) * step(1.0, r) * 0.25;
    o.rgb += colB * halo; o.a = max(o.a, halo * 0.6);
    return o;
}

vec3 fantasyPlanets(vec3 sky, vec3 dir) {
    #ifndef FANTASY_SKY
        return sky;
    #else
    float a = sunAngle * TAU * 0.15;
    vec3 d = dir;
    d.xz = rot2(a) * d.xz;                         /* they drift slowly across the sky */
    float night = nightFactor();
    float vis = mix(0.45, 1.0, night) * (1.0 - rainStrength * 0.7);
    /* a ringed giant, a big rust-red moon and a small pale one: Skyrim's two moons over the islands */
    vec4 p1 = planetDisc(d, normalize(vec3(0.55, 0.42, -0.72)), 0.105 * PLANET_SIZE, vec3(0.30, 0.55, 0.85), vec3(0.75, 0.40, 0.95), 14.0, 0.35, 1.0);
    vec4 p2 = planetDisc(d, normalize(vec3(-0.62, 0.30, -0.45)), 0.050 * PLANET_SIZE, vec3(0.80, 0.36, 0.22), vec3(1.00, 0.72, 0.50), 9.0, 0.0, 0.0);
    vec4 p3 = planetDisc(d, normalize(vec3(-0.15, 0.62, 0.78)), 0.026 * PLANET_SIZE, vec3(0.70, 0.92, 1.00), vec3(0.95, 0.98, 1.00), 6.0, 0.0, 0.0);
    float lvl = mix(1.6, 1.15, night);             /* HDR level: bright enough by day, glowing by night */
    sky = mix(sky, p3.rgb * lvl, p3.a * vis);
    sky = mix(sky, p2.rgb * lvl, p2.a * vis);
    sky = mix(sky, p1.rgb * lvl, p1.a * vis);
    return sky;
    #endif
}

/* ---------------------------------------------------------------- Lullvane sky effects */
vec3 hueRGB(float h) { return saturate(abs(fract(h + vec3(0.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0); }

/* a shooting star now and then on clear nights: about one every 15 seconds, each a different path */
vec3 shootingStar(vec3 dir, float vis) {
    #ifndef SHOOTING_STARS
        return vec3(0.0);
    #else
    if (vis <= 0.0) return vec3(0.0);
    const float SLOT = 5.0;
    float slot = floor(frameTimeCounter / SLOT);
    if (hash11(slot * 1.731 + 0.37) > 0.34) return vec3(0.0);
    float dur = 0.65 + 0.55 * hash11(slot + 6.6);
    float p = (frameTimeCounter - slot * SLOT) / dur;
    if (p >= 1.0) return vec3(0.0);
    vec3 a = normalize(vec3(hash11(slot + 1.1) * 2.0 - 1.0, 0.30 + 0.55 * hash11(slot + 2.2), hash11(slot + 3.3) * 2.0 - 1.0));
    vec3 travel = normalize(cross(a, normalize(vec3(hash11(slot + 4.4) - 0.5, 1.0, hash11(slot + 5.5) - 0.5))));
    if (travel.y > 0.0) travel = -travel;                    /* they fall, they don't climb */
    vec3 head = normalize(a + travel * p * 0.45);
    vec3 side = normalize(cross(head, travel));
    vec3 d = dir - head;
    float u = dot(d, travel), v = dot(d, side);
    if (dot(dir, head) < 0.97) return vec3(0.0);
    float len = 0.11;
    float trail = smoothstep(-len, 0.0, u) * step(u, 0.0015);
    float width = exp(-v * v * 5.0e5) * trail + exp(-dot(d, d) * 1.5e5) * 1.5;   /* about 1.5 px line, 3 px head at 1080p */
    float life = sin(p * PI);
    vec3 col = mix(vec3(0.75, 0.85, 1.0), vec3(1.0, 0.85, 0.55), hash11(slot + 7.7));
    return col * width * life * vis * 2.4 * mix(0.3, 1.0, smoothstep(-len, 0.0, u));
    #endif
}

/* a rainbow opposite the sun while the air is still wet after rain (42 degrees, faint second bow at 51) */
vec3 rainbowArc(vec3 dir, Scene s) {
    #ifndef RAINBOW
        return vec3(0.0);
    #else
    if (biome_precipitation != 1) return vec3(0.0);           /* no rainbows in deserts or snow */
    float amt = saturate(aeRainbow * 1.6 - 0.25) * saturate(1.0 - max(rainStrength, s.rainSim) * 3.0)
              * smoothstep(0.02, 0.15, sunElevation()) * s.sunVis * smoothstep(-0.30, 0.0, dir.y);
    if (amt <= 0.001) return vec3(0.0);
    float ang = acos(clamp(dot(dir, -sunDirWorld()), -1.0, 1.0));
    float x1 = (ang - 0.7330) / 0.030;                       /* primary: red outside */
    float x2 = (0.8900 - ang) / 0.042;                       /* secondary: colours reversed */
    vec3 c = vec3(0.0);
    if (abs(x1) < 1.3) c += hueRGB((1.0 - saturate(x1 * 0.5 + 0.5)) * 0.78) * (1.0 - smoothstep(0.7, 1.3, abs(x1)));
    if (abs(x2) < 1.3) c += hueRGB((1.0 - saturate(x2 * 0.5 + 0.5)) * 0.78) * (1.0 - smoothstep(0.7, 1.3, abs(x2))) * 0.35;
    /* the sky inside the bow is a little brighter (Alexander's band outside it darker) */
    float inside = (1.0 - smoothstep(0.6, 0.76, ang)) * 0.05;
    return (c * 0.32 + vec3(inside) * 0.5) * amt * luma(sunIrradiance(s) + 0.2) * RAINBOW_STRENGTH;
    #endif
}

/* the 22-degree ice halo around the moon on some cold, clear nights */
vec3 moonHalo(vec3 dir, Scene s, float clear) {
    #ifndef MOON_HALO
        return vec3(0.0);
    #else
    float nights = step(hash11(float(worldDay) * 3.17 + 0.9), 0.4) + step(temperature, 0.25);
    if (nights <= 0.0 || clear <= 0.0) return vec3(0.0);
    float ang = acos(clamp(dot(dir, moonDirWorld()), -1.0, 1.0));
    float ring = exp(-sq((ang - 0.384) / 0.012)) + 0.35 * exp(-sq((ang - 0.384) / 0.035));
    vec3 tint = mix(vec3(1.0, 0.75, 0.6), vec3(0.75, 0.85, 1.0), smoothstep(0.37, 0.40, ang));
    return tint * ring * 0.012 * clear * moonBrightness() * s.moonVis * NIGHT_BRIGHTNESS;
    #endif
}

/* ---------------------------------------------------------------- full sky */
float auroraAmount() {
    #if AURORA == 0
        return 0.0;
    #elif AURORA == 2
        return nightFactor() * (1.0 - rainStrength);
    #else
        return nightFactor() * (1.0 - rainStrength) * step(0.72, hash11(float(worldDay) * 1.37 + 0.5));
    #endif
}

vec3 skyFullImpl(vec3 dir, Scene s, bool bodies, bool sun) {
    #if AE_WORLD == 1
        return skyGradient(dir, s);
    #else
    vec3 sky;
    float darken = 0.0;
    if (s.look == LOOK_VOID) {
        /* World Eater: black sky, real stars, a faint violet nebula, the purple tear */
        float neb = fbm2(dir.xz / (abs(dir.y) + 0.6) * 2.2 + 3.0, 5);
        sky = vec3(0.0016, 0.0010, 0.0030) + vec3(0.040, 0.012, 0.080) * pow(neb, 3.0) * 0.8;
        /* star eating: the World Eater's weather dissolves the field */
        float eaten = smoothstep(rainStrength - 0.15, rainStrength + 0.15, vnoise2(dir.xz * 3.0 + dir.y * 2.0));
        sky += starField(dir, STARS_AMOUNT * 2.2 * (1.0 - rainStrength * 0.25)) * mix(1.0, eaten, rainStrength);
        sky += riftOverlay(dir, s.rift, darken);
        sky *= 1.0 - darken * 0.9;
        return sky;
    }
    sky = skyGradient(dir, s);
    if (s.look == LOOK_LASTSKY) {
        float hz = pow(1.0 - saturate(abs(dir.y)), 6.0);
        sky = mix(vec3(0.010, 0.002, 0.002), vec3(0.32, 0.06, 0.03), hz) + vec3(0.6, 0.15, 0.05) * pow(saturate(dot(dir, -sunDirWorld()) * 0.5 + 0.5), 40.0) * 0.4;
    }
    #if AE_WORLD == 2
        sky += starField(dir, STARS_AMOUNT * 1.5);
        return sky;
    #endif
    if (bodies) {
        float night = nightFactor();
        float clear = night * (1.0 - max(rainStrength, s.rainSim * 0.8));
        vec3 sd = dir;
        sd.xy = rot2(sunAngle * TAU) * sd.xy;
        float band = 0.0;
        #ifdef NIGHT_NEBULA
            band = bandCore(sd);
        #endif
        sky += starField(dir, STARS_AMOUNT * s.starVis * (1.0 + 1.6 * band)) * clear;
        if (s.look == LOOK_NATURAL) {
            sky += nightBand(dir, clear * s.starVis);
            sky += shootingStar(dir, clear * s.starVis * smoothstep(0.02, 0.15, dir.y));
            sky += moonHalo(dir, s, clear);
        }
        sky += aurora(dir, auroraAmount() * (s.look == LOOK_NATURAL ? 1.0 : 0.0));
        if (s.look == LOOK_NATURAL || s.look == LOOK_BOSSNIGHT) sky = fantasyPlanets(sky, dir);
        if (sun) sky += sunDisc(dir, s);
        sky += moonDisc(dir, s);
    }
    #if CLOUDS == 1
    if (s.look != LOOK_LASTSKY) {
        float cov = mix(0.46, 0.80, max(rainStrength, s.rainSim)) + s.haze * 0.05;
        vec4 cl = cloudPlane(dir, 320.0, cov, 0.30, s, 0.0024);
        sky = mix(sky, cl.rgb, cl.a);
        /* a cloud sea far below the floating islands */
        vec4 sea = cloudPlane(dir, -40.0, 0.62, 0.45, s, 0.0035);
        sky = mix(sky, sea.rgb * 0.9, sea.a * 0.85);
    }
    #endif
    /* the bow hangs in the rain in front of the clouds, and from the islands it reaches down over the cloud sea */
    if (s.look == LOOK_NATURAL) sky += rainbowArc(dir, s);
    sky += riftOverlay(dir, s.rift, darken);
    sky *= 1.0 - darken * 0.92;
    return sky;
    #endif
}

vec3 skyFull(vec3 dir, Scene s, bool bodies) { return skyFullImpl(dir, s, bodies, true); }
/* what water and glass mirror: stars, planets, moon and clouds, but no sun disc (its glint is the specular term) */
vec3 skyMirror(vec3 dir, Scene s) { return skyFullImpl(dir, s, true, false); }

/* colour fog takes on when looking along dir: the horizon sky plus the sun's forward glow */
vec3 fogLightColor(vec3 dir, Scene s) {
    vec3 d = normalize(vec3(dir.x, max(dir.y, 0.0) * 0.25 + 0.02, dir.z));
    return skyGradient(d, s);
}

#endif
