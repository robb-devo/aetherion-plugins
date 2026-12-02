#ifndef AE_SCENE
#define AE_SCENE 1
/*  Which Aetherion world we are in (set by the dimension folder stub), the time of day, and the
    "Scene": every look parameter the passes need, blended from the district controller (world0)
    or fixed per world, then bent by the active event look (Helios, Void, Theatre ...).            */

#if defined WORLD_NETHER
    #define AE_WORLD 1
#elif defined WORLD_END
    #define AE_WORLD 2
#elif defined WORLD_EXILE
    #define AE_WORLD 3
#elif defined WORLD_ISLE
    #define AE_WORLD 4
#elif defined WORLD_HELIOS
    #define AE_WORLD 5
#elif defined WORLD_VOID
    #define AE_WORLD 6
#elif defined WORLD_VEINS
    #define AE_WORLD 7
#elif defined WORLD_AUX
    #define AE_WORLD 8
#else
    #define AE_WORLD 0
#endif

#if AE_WORLD == 1 || AE_WORLD == 2
    #define AE_NO_SUN 1          /* nether / end: no sun, no shadows */
#endif

#define LOOK_NATURAL   1
#define LOOK_HELIOS    2
#define LOOK_VOID      3
#define LOOK_THEATRE   4
#define LOOK_SEALED    5
#define LOOK_LASTSKY   6
#define LOOK_BLIZZARD  7
#define LOOK_DEEPSONG  8
#define LOOK_BOSSNIGHT 9

/* ---------------------------------------------------------------- time of day */
vec3 sunDirWorld()  { return normalize(mat3(gbufferModelViewInverse) * sunPosition); }
vec3 moonDirWorld() { return normalize(mat3(gbufferModelViewInverse) * moonPosition); }
vec3 lightDirWorld(){ return normalize(mat3(gbufferModelViewInverse) * shadowLightPosition); }
float sunElevation() { return sunDirWorld().y; }
float dayFactor()   { return smoothstep(-0.06, 0.22, sunElevation()); }
float nightFactor() { return 1.0 - smoothstep(-0.22, 0.02, sunElevation()); }
float duskFactor()  { float e = sunElevation(); return exp(-sq((e - 0.03) * 6.5)); }

struct Scene {
    float fogDensity, fogHeight, fogFalloff, haze;
    vec3  fogTint;
    vec3  gain, lift;
    float sat, contrast;
    float bloom, glow;
    vec4  motesA, motesB;
    float wet, wind, heat, snowCover, cave;
    vec3  waterAbsorb, waterScatter, skyTint;
    float perf, rainSim, snowSim;
    int   look;
    float starVis, sunVis, moonVis, rift, telegraphSafe;
};

Scene sceneDefaults() {
    Scene s;
    s.fogDensity = 0.0018; s.fogHeight = 72.0; s.fogFalloff = 0.035; s.haze = 0.35;
    s.fogTint = vec3(1.0);
    s.gain = vec3(1.0); s.lift = vec3(0.0); s.sat = 1.0; s.contrast = 1.0;
    s.bloom = 1.0; s.glow = 1.0;
    s.motesA = vec4(0.0); s.motesB = vec4(0.0);
    s.wet = 0.0; s.wind = 0.45; s.heat = 0.0; s.snowCover = 0.0; s.cave = 0.5;
    s.waterAbsorb = vec3(0.30, 0.075, 0.050); s.waterScatter = vec3(0.010, 0.032, 0.040);
    s.skyTint = vec3(1.0);
    s.perf = 1.0; s.rainSim = 0.0; s.snowSim = 0.0;
    s.look = LOOK_NATURAL;
    s.starVis = 1.0; s.sunVis = 1.0; s.moonVis = 1.0; s.rift = 0.0; s.telegraphSafe = 0.0;
    return s;
}

Scene sceneFromController() {
    Scene s = sceneDefaults();
    s.fogDensity = aeFogDensity; s.fogHeight = aeFogHeight; s.fogFalloff = max(aeFogFalloff, 0.002);
    s.haze = aeHaze; s.fogTint = aeFogTint;
    s.gain = aeGradeGain; s.lift = aeGradeLift; s.sat = aeGradeSat; s.contrast = aeGradeContrast;
    s.bloom = aeBloom; s.glow = aeGlow; s.motesA = aeMotesA; s.motesB = aeMotesB;
    s.wet = aeWet; s.wind = aeWind; s.heat = aeHeat; s.snowCover = aeSnowCover; s.cave = aeCave;
    s.waterAbsorb = aeWaterAbsorb; s.waterScatter = aeWaterScatter; s.skyTint = aeSkyTint;
    s.perf = aePerf; s.rainSim = aeRainSim; s.snowSim = aeSnowSim;
    return s;
}

int autoLook() {
    #if AE_WORLD == 5
        return LOOK_HELIOS;
    #elif AE_WORLD == 6
        return LOOK_VOID;
    #elif AE_WORLD == 0 || AE_WORLD == 8
        /* the server froze this player's clock at night: a boss stage (Seraphine, Gnomon, Ashen) */
        return (aeTimeFrozen > 0.5 && nightFactor() > 0.6) ? LOOK_BOSSNIGHT : LOOK_NATURAL;
    #else
        return LOOK_NATURAL;
    #endif
}

int activeLook() {
    #if EVENT_LOOK > 0
        return EVENT_LOOK;
    #else
        if (aeLookCode > -0.5) return int(aeLookCode + 0.5) + 1;
        return autoLook();
    #endif
}

void applyLook(inout Scene s, int look) {
    s.look = look;
    float n = nightFactor();
    if (look == LOOK_HELIOS) {
        /* dying star: ochre dusk -> starless tear -> supernova noon -> rose dawn */
        float noon = smoothstep(0.35, 0.75, sunElevation());
        s.gain = mix(vec3(1.13, 1.0, 0.76), vec3(1.10, 1.05, 0.92), noon);
        s.lift = vec3(0.020, 0.010, 0.0);
        s.contrast = 1.14; s.sat = 1.06;
        s.fogDensity = 0.0022; s.fogHeight = 150.0; s.fogFalloff = 0.03; s.haze = 0.45;
        s.fogTint = vec3(1.0, 0.78, 0.48);
        s.bloom = 1.35 + noon * 0.6; s.glow = 1.35;
        s.heat = 0.55 + 0.45 * noon;
        s.motesB.y = 0.65; s.motesA.w = 0.25;
        s.starVis = (1.0 - rainStrength) * 0.6;
        s.rift = n * (0.35 + 0.65 * rainStrength);
        s.skyTint = vec3(1.08, 0.92, 0.72);
        s.telegraphSafe = 1.0;
    } else if (look == LOOK_VOID) {
        s.gain = vec3(1.0, 0.95, 1.10); s.lift = vec3(0.018, 0.0, 0.040);
        s.contrast = 1.22; s.sat = 1.12;
        s.fogDensity = 0.0004; s.fogHeight = -64.0; s.haze = 0.1; s.fogTint = vec3(0.6, 0.4, 1.0);
        s.bloom = 1.4; s.glow = 1.45;
        s.motesB.w = 0.12;
        s.starVis = 1.6; s.sunVis = 0.0; s.moonVis = 0.0;
        s.rift = 0.65 + 0.35 * rainStrength;
        s.skyTint = vec3(0.0);
        s.telegraphSafe = 1.0;
    } else if (look == LOOK_THEATRE) {
        s.gain = vec3(1.12, 1.03, 0.90); s.lift = vec3(0.0, 0.006, 0.026);
        s.contrast = 1.16; s.sat = 1.04;
        s.fogDensity = 0.0065; s.fogHeight = 90.0; s.fogFalloff = 0.06; s.haze = 0.2;
        s.fogTint = vec3(1.0, 0.92, 0.80);
        s.bloom = 1.2; s.glow = 1.3; s.motesB.z = 0.6;
        s.starVis = 0.25; s.moonVis = 0.4;
        s.telegraphSafe = 1.0;
    } else if (look == LOOK_SEALED) {
        s.gain = vec3(1.0, 1.0, 1.02); s.lift = vec3(0.004, 0.006, 0.012);
        s.contrast = 1.12; s.sat = 0.96;
        s.fogDensity = 0.0035; s.fogHeight = 80.0; s.fogFalloff = 0.05; s.haze = 0.25;
        s.fogTint = vec3(0.86, 0.90, 1.0);
        s.bloom = 0.85; s.glow = 1.1;
        s.starVis = 0.55; s.sunVis = 0.0; s.moonVis = 0.0;
        s.telegraphSafe = 1.0;
    } else if (look == LOOK_LASTSKY) {
        s.gain = vec3(1.16, 0.96, 0.84); s.lift = vec3(0.020, 0.0, 0.0);
        s.contrast = 1.24; s.sat = 1.08;
        s.fogDensity = 0.0050; s.fogHeight = 110.0; s.haze = 0.5; s.fogTint = vec3(1.0, 0.55, 0.40);
        s.bloom = 1.3; s.glow = 1.35; s.heat = 0.35;
        s.motesA.w = 0.6; s.motesB.y = 0.5;
        s.starVis = 0.0; s.skyTint = vec3(1.2, 0.55, 0.45);
        s.telegraphSafe = 1.0;
    } else if (look == LOOK_BLIZZARD) {
        s.gain = vec3(0.94, 1.0, 1.10); s.lift = vec3(0.01, 0.015, 0.03);
        s.contrast = 1.05; s.sat = 0.85;
        s.fogDensity = 0.012; s.fogHeight = 140.0; s.haze = 0.85; s.fogTint = vec3(0.92, 0.96, 1.0);
        s.glow = 1.35; s.snowSim = 1.0; s.snowCover = 1.0; s.wind = 1.3;
        s.motesB.x = 1.0; s.starVis = 0.0;
        s.telegraphSafe = 1.0;
    } else if (look == LOOK_DEEPSONG) {
        s.gain = vec3(0.96, 1.02, 1.08); s.lift = vec3(0.0, 0.010, 0.018);
        s.contrast = 1.08; s.sat = 1.08;
        s.fogDensity = 0.0085; s.fogHeight = 92.0; s.fogFalloff = 0.07; s.haze = 0.7;
        s.fogTint = vec3(0.80, 0.95, 1.0);
        s.bloom = 1.25; s.glow = 1.3; s.wet = max(s.wet, 0.5);
        s.waterAbsorb = vec3(0.26, 0.06, 0.05); s.waterScatter = vec3(0.012, 0.05, 0.06);
        s.telegraphSafe = 1.0;
    } else if (look == LOOK_BOSSNIGHT) {
        s.contrast *= 1.12; s.bloom *= 1.1; s.glow *= 1.2;
        s.lift += vec3(0.0, 0.003, 0.012);
        s.fogDensity *= 0.6;
        s.telegraphSafe = 1.0;
    }
}

Scene getScene() {
    Scene s = sceneDefaults();
    #if AE_WORLD == 0
        #ifdef DISTRICTS
            s = sceneFromController();
        #endif
    #elif AE_WORLD == 3
        /* the Exile ferry: through the Veil — thick cool fog that breaks into shore light */
        float veil = aeExileVeil;
        s.fogDensity = mix(0.0045, 0.022, veil); s.fogHeight = mix(78.0, 120.0, veil); s.fogFalloff = 0.03;
        s.haze = 0.6; s.fogTint = mix(vec3(0.92, 0.97, 1.0), vec3(0.74, 0.86, 0.90), veil);
        s.gain = mix(vec3(1.02, 1.0, 0.97), vec3(0.92, 0.98, 1.04), veil);
        s.lift = vec3(0.004, 0.008, 0.012); s.sat = mix(1.0, 0.78, veil); s.contrast = 1.02;
        s.sunVis = 1.0 - 0.7 * veil; s.skyTint = mix(vec3(1.0), vec3(0.78, 0.86, 0.9), veil);
        s.motesB.w = 0.25 * veil; s.wet = 0.25 * veil;
        s.waterAbsorb = vec3(0.32, 0.085, 0.060);
    #elif AE_WORLD == 4
        /* personal + guild islands: clean void sky, light fog, perf first */
        s.fogDensity = 0.0012; s.fogHeight = 60.0; s.haze = 0.15;
        s.sat = 1.04; s.contrast = 1.03; s.perf = 0.5; s.cave = 0.4;
    #elif AE_WORLD == 7
        /* Amethyst Mine (The Veins): locked night, crystal glow */
        s.fogDensity = 0.0075; s.fogHeight = 64.0; s.fogFalloff = 0.02; s.haze = 0.55;
        s.fogTint = vec3(0.72, 0.55, 1.0);
        s.gain = vec3(1.0, 0.95, 1.08); s.lift = vec3(0.012, 0.004, 0.024); s.sat = 1.08; s.contrast = 1.08;
        s.glow = 1.5; s.bloom = 1.25; s.cave = 1.0; s.motesA.y = 0.45; s.motesB.w = 0.2;
    #elif AE_WORLD == 8
        /* dungeons and unknown instance worlds: controlled corridor light, lantern warmth */
        s.fogDensity = 0.0045; s.fogHeight = 96.0; s.fogFalloff = 0.02; s.haze = 0.4;
        s.fogTint = vec3(1.0, 0.90, 0.78);
        s.gain = vec3(1.04, 1.0, 0.95); s.contrast = 1.06; s.glow = 1.15; s.cave = 0.8;
    #elif AE_WORLD == 1
        s.fogDensity = 0.012; s.fogHeight = 256.0; s.haze = 0.6; s.fogTint = vec3(1.0, 0.6, 0.45);
        s.gain = vec3(1.06, 0.98, 0.92); s.glow = 1.2; s.motesA.w = 0.4; s.cave = 1.0;
    #elif AE_WORLD == 2
        s.fogDensity = 0.0015; s.fogHeight = 256.0; s.fogTint = vec3(0.75, 0.6, 1.0);
        s.lift = vec3(0.01, 0.0, 0.02); s.glow = 1.3; s.cave = 1.0;
    #endif
    applyLook(s, activeLook());
    #ifndef BOSS_SAFE
        s.telegraphSafe = 0.0;
    #endif
    return s;
}

#endif
