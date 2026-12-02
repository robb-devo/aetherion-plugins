/*  LULLVANE SHADER — user options.
    Every #define with a [..] list (or a toggleable #define) shows up in the Iris shader menu.
    Defaults below = Lullvane_Balanced. Profiles in shaders.properties override them.            */
#ifndef AE_SETTINGS
#define AE_SETTINGS 1

/* ---------------------------------------------------------------- Iris consts (profile-driven) */
const int   shadowMapResolution  = 2048;  // [1024 1536 2048 3072 4096]
const float shadowDistance       = 128.0; // [64.0 96.0 128.0 160.0 192.0 256.0]
const float sunPathRotation      = -22.0; // [-40.0 -30.0 -22.0 -15.0 -10.0 0.0 10.0 15.0 22.0 30.0 40.0]
const float shadowDistanceRenderMul = 1.0;
const float ambientOcclusionLevel = 1.0;
const float eyeBrightnessHalflife = 3.0;
const float wetnessHalflife      = 220.0;
const float drynessHalflife      = 90.0;
const bool  shadowHardwareFiltering = true;
const float shadowIntervalSize   = 2.0;

/* ---------------------------------------------------------------- shadows */
#define SHADOW_QUALITY 2        // [0 1 2 3]
#define COLORED_SHADOWS         // stained glass tints sunlight and light shafts

/* ---------------------------------------------------------------- colored light (voxel floodfill) */
#define COLORED_LIGHT           // every light source and every glass block becomes real coloured light
#define CL_VOLUME 1             // [0 1 2]
#define CL_STRENGTH 1.0         // [0.5 0.75 1.0 1.25 1.5 2.0]
#define CL_BOUNCE 1.0           // [0.0 0.5 1.0 1.5]
#define CL_SATURATION 1.35      // [1.0 1.15 1.35 1.6 2.0]
#define CL_DISPLAY_LIGHTS       // full-bright BlockDisplay / ItemDisplay props cast light
#define CL_HAND_LIGHT           // held torches, lanterns, froglights, glass light your surroundings

/* ---------------------------------------------------------------- emission / glass */
#define EMISSION_STRENGTH 1.0   // [0.5 0.75 1.0 1.25 1.5 2.0 3.0]
#define GLASS_GLOW 1.0          // [0.0 0.25 0.5 0.75 1.0 1.5 2.0 3.0]
#define DISPLAY_GLOW 1.0        // [0.0 0.5 1.0 1.5 2.0]
#define REFRACTION              // glass and water bend what is behind them

/* ---------------------------------------------------------------- atmosphere */
#define VOLUMETRICS 2           // [0 1 2 3]
#define VL_DISTANCE 96          // [32 48 64 96 128 160 192]
#define VL_LIGHT_GLOW           // fog and spores glow around coloured lights (needs COLORED_LIGHT)
#define FOG_STRENGTH 1.0        // [0.0 0.25 0.5 0.75 1.0 1.25 1.5 2.0]
#define DISTRICTS               // automatic Aetherion district looks (Harbour, Capital, Glowcap, Forage groves...)
#define HUB_LAYOUT 0            // [0 1]
#define GROVE_WEATHER 2         // [0 1 2]
#define ATMOS_MOTES             // petals, spores, fireflies, ash, snow and embers drawn by the shader
#define MOTE_DENSITY 1.0        // [0.25 0.5 0.75 1.0 1.5 2.0]
#define HEAT_HAZE               // Helios, Emberseam and Sunscar shimmer
#define CLOUDS 1                // [0 1 2]
#define AURORA 2                // [0 1 2]
#define FANTASY_SKY             // ringed planets in the Aetherion sky, day and night
#define STARS_AMOUNT 1.0        // [0.0 0.5 1.0 1.5 2.0]
#define PLANET_SIZE 1.8         // [1.0 1.4 1.8 2.2 2.6]
#define NIGHT_NEBULA            // the coloured band across the night sky
#define NEBULA_STRENGTH 1.6     // [0.5 1.0 1.3 1.6 2.0 2.5 3.0]
#define SHOOTING_STARS          // now and then a shooting star on clear nights
#define RAINBOW                 // a rainbow opposite the sun after rain
#define RAINBOW_STRENGTH 1.0    // [0.5 1.0 1.5 2.0]
#define MOON_HALO               // the 22-degree ice halo around the moon on some cold, clear nights

/* ---------------------------------------------------------------- surfaces */
#define SSAO 1                  // [0 1 2]
#define SSR 1                   // [0 1 2]
#define WATER_WAVES 1.0         // [0.0 0.5 1.0 1.5 2.0]
#define WATER_CAUSTICS          // light ripples on underwater ground
#define WATER_FOAM              // shoreline foam
#define WAVING_PLANTS           // leaves, grass and flowers move with the district wind
#define WET_SURFACES            // rain and harbour spray make stone, wood and metal glossy
#define SNOW_COVER              // Frostpine / Frostbound / snowy biomes dust upward faces white
#define PBR_PACK 0              // [0 1]
#define GENERATED_NORMALS       // stone, bricks, planks and ores get relief from their own texture
#define NORMAL_STRENGTH 1.0     // [0.5 0.75 1.0 1.25 1.5 2.0]
#define MATERIAL_SHINE 1.0      // [0.0 0.5 0.75 1.0 1.25 1.5]
//#define GLOWING_ORES          // the gem and metal specks of ores glow softly
#define ORE_GLOW 1.0            // [0.5 1.0 1.5 2.0]

/* ---------------------------------------------------------------- bosses / events */
#define EVENT_LOOK 0            // [0 1 2 3 4 5 6 7 8]
#define BOSS_SAFE               // keeps telegraph reds, golds and Gnomon iris tells crisp under bloom

/* ---------------------------------------------------------------- camera / post */
#define BLOOM                   // the Aetherion glow
#define BLOOM_STRENGTH 1.0      // [0.0 0.25 0.5 0.75 1.0 1.25 1.5 2.0]
#define EXPOSURE 0.0            // [-1.5 -1.0 -0.5 -0.25 0.0 0.25 0.5 1.0 1.5]
#define NIGHT_BRIGHTNESS 1.0    // [0.5 0.75 1.0 1.25 1.5 2.0 3.0]
#define SATURATION 1.0          // [0.6 0.8 0.9 1.0 1.1 1.2 1.35]
#define GRADING_STRENGTH 1.0    // [0.0 0.25 0.5 0.75 1.0 1.25]
#define TONEMAP 0               // [0 1 2]
#define VIGNETTE 0              // [0 1 2]
#define FILM_GRAIN 0            // [0 1 2]
#define CHROMATIC 0             // [0 1]
#define LENS_FLARE              // glare and ghosts when the sun or a bright moon is in view
#define LENS_FLARE_STRENGTH 1.0 // [0.25 0.5 0.75 1.0 1.5 2.0]
#define AA_MODE 2               // [0 1 2]
#define SHARPEN 0.35            // [0.0 0.15 0.35 0.5 0.75]
#define DEBUG_VIEW 0            // [0 1 2 3 4 5 6 7 8]

/* ---------------------------------------------------------------- derived */
#if CL_VOLUME == 0
    #define VOX_X 96
    #define VOX_Y 48
    #define VOX_Z 96
    const float voxelDistance = 48.0;
#elif CL_VOLUME == 2
    #define VOX_X 192
    #define VOX_Y 96
    #define VOX_Z 192
    const float voxelDistance = 96.0;
#else
    #define VOX_X 128
    #define VOX_Y 64
    #define VOX_Z 128
    const float voxelDistance = 64.0;
#endif

#if VOLUMETRICS == 1
    #define VL_STEPS 6
#elif VOLUMETRICS == 2
    #define VL_STEPS 12
#elif VOLUMETRICS == 3
    #define VL_STEPS 24
#else
    #define VL_STEPS 0
#endif

#if !defined IRIS_FEATURE_CUSTOM_IMAGES || !defined IRIS_FEATURE_COMPUTE_SHADERS
    #undef COLORED_LIGHT
#endif

/* Iris only lists boolean options that are referenced by #ifdef in the same logical file. */
#ifdef COLORED_SHADOWS
#endif
#ifdef COLORED_LIGHT
#endif
#ifdef CL_DISPLAY_LIGHTS
#endif
#ifdef CL_HAND_LIGHT
#endif
#ifdef REFRACTION
#endif
#ifdef VL_LIGHT_GLOW
#endif
#ifdef DISTRICTS
#endif
#ifdef ATMOS_MOTES
#endif
#ifdef HEAT_HAZE
#endif
#ifdef WATER_CAUSTICS
#endif
#ifdef WATER_FOAM
#endif
#ifdef WAVING_PLANTS
#endif
#ifdef WET_SURFACES
#endif
#ifdef SNOW_COVER
#endif
#ifdef BOSS_SAFE
#endif
#ifdef BLOOM
#endif
#ifdef GENERATED_NORMALS
#endif
#ifdef GLOWING_ORES
#endif
#ifdef SHOOTING_STARS
#endif
#ifdef RAINBOW
#endif
#ifdef MOON_HALO
#endif
#ifdef LENS_FLARE
#endif
#ifdef FANTASY_SKY
#endif

#endif
