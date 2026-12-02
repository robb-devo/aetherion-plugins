#ifndef AE_UNIFORMS
#define AE_UNIFORMS 1

/* ---------------------------------------------------------------- Iris built-ins */
uniform int   frameCounter;
uniform float frameTimeCounter;
uniform float frameTime;
uniform int   worldTime;
uniform int   worldDay;
uniform int   moonPhase;
uniform float sunAngle;
uniform float rainStrength;
uniform float wetness;
uniform float thunderStrength;
uniform float viewWidth;
uniform float viewHeight;
uniform float aspectRatio;
uniform float near;
uniform float far;
uniform float fogStart;
uniform float fogEnd;
uniform vec3  fogColor;
uniform vec3  skyColor;
uniform vec3  sunPosition;
uniform vec3  moonPosition;
uniform vec3  shadowLightPosition;
uniform vec3  upPosition;
uniform vec3  cameraPosition;
uniform vec3  previousCameraPosition;
uniform ivec3 cameraPositionInt;
uniform vec3  cameraPositionFract;
uniform ivec3 previousCameraPositionInt;
uniform vec3  previousCameraPositionFract;
uniform float eyeAltitude;
uniform ivec2 eyeBrightness;
uniform ivec2 eyeBrightnessSmooth;
uniform int   isEyeInWater;
uniform float blindness;
uniform float darknessFactor;
uniform float nightVision;
uniform float screenBrightness;
uniform int   heldItemId;
uniform int   heldItemId2;
uniform int   heldBlockLightValue;
uniform int   heldBlockLightValue2;
uniform int   biome;
uniform int   biome_precipitation;
uniform float temperature;
uniform int   renderStage;
uniform bool  hideGUI;

uniform mat4 gbufferModelView;
uniform mat4 gbufferModelViewInverse;
uniform mat4 gbufferProjection;
uniform mat4 gbufferProjectionInverse;
uniform mat4 gbufferPreviousModelView;
uniform mat4 gbufferPreviousProjection;
uniform mat4 shadowModelView;
uniform mat4 shadowModelViewInverse;
uniform mat4 shadowProjection;
uniform mat4 shadowProjectionInverse;

/* ---------------------------------------------------------------- Aetherion atmosphere controller
   (custom uniforms computed every frame in shaders.properties from camera position, time and
    district tables; see AETHERION_LOOK.md)                                                        */
uniform float aeFogDensity;   // base extinction near the fog floor (1/blocks)
uniform float aeFogHeight;    // world Y of the fog layer top
uniform float aeFogFalloff;   // height falloff above the layer (1/blocks)
uniform vec3  aeFogTint;      // in-scatter tint of the district fog
uniform float aeHaze;         // patchiness of the fog (noise)
uniform vec3  aeGradeGain;
uniform vec3  aeGradeLift;
uniform float aeGradeSat;
uniform float aeGradeContrast;
uniform float aeBloom;
uniform float aeGlow;         // emissive boost (night festivals, glowcaps, forges)
uniform vec4  aeMotesA;       // petals, spores, fireflies, ash
uniform vec4  aeMotesB;       // snow, embers, pollen, wisps
uniform float aeWet;          // surface wetness bias (pier spray, simulated drizzle/rain)
uniform float aeWind;
uniform float aeHeat;
uniform float aeSnowCover;
uniform vec3  aeWaterAbsorb;
uniform vec3  aeWaterScatter;
uniform float aeCave;         // cave ambient floor
uniform vec3  aeSkyTint;
uniform float aePerf;         // 0.5 = dense district, volumetrics are cheaper here
uniform float aeRainSim;      // shader-side grove weather
uniform float aeSnowSim;
uniform float aeRainbow;      // 1 shortly after real rain, fades over a few minutes
uniform float aeTimeFrozen;   // 1 = server froze this player's clock (boss skies, mines, exile)
uniform float aeLookCode;     // optional server look code (worldDay 900000+8k), -1 = none
uniform float aeExileVeil;    // exile: thick veil at sea, clearing at the shore

#endif
