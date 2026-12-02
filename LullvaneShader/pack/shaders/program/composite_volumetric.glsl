/*  composite1 (half resolution): volumetric light + district fog.
    God rays through the shadow map (coloured through stained glass), fog that glows around every
    coloured light, distance-capped per preset and per district (aePerf).                          */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/materials.glsl"
#include "/lib/scene.glsl"
#include "/lib/sky.glsl"
#define SHADOW_SAMPLERS 1
#include "/lib/shadow.glsl"
#define LIGHTVOL_SAMPLERS 1
#include "/lib/lightvol.glsl"
#include "/lib/fog.glsl"

#ifdef STAGE_VERTEX
out vec2 texcoord;
void main() { gl_Position = ftransform(); texcoord = gl_MultiTexCoord0.xy; }
#endif

#ifdef STAGE_FRAGMENT
in vec2 texcoord;
uniform sampler2D depthtex0;

/* RENDERTARGETS: 5 */
layout(location = 0) out vec4 outFog;

void main() {
    #if VL_STEPS == 0
        outFog = vec4(0.0, 0.0, 0.0, 1.0);
    #else
    Scene s = getScene();
    if (isEyeInWater != 0) { outFog = vec4(0.0, 0.0, 0.0, 1.0); return; }
    float depth = texture(depthtex0, texcoord).r;
    vec3 viewPos = screenToView(texcoord, depth);
    vec3 playerPos = viewToPlayer(viewPos);
    float dist = depth >= 1.0 ? far * 1.2 : length(playerPos);
    vec3 dirW = playerPos / max(length(playerPos), 1e-4);

    float cap = float(VL_DISTANCE) * s.perf;
    #if AE_WORLD == 4
        cap = min(cap, 48.0);
    #elif AE_WORLD == 5
        cap = min(cap, 64.0);
    #endif
    float marchLen = min(dist, cap);
    int steps = VL_STEPS;
    #if AE_WORLD == 4
        steps = min(steps, 6);
    #endif
    float dither = ignT(gl_FragCoord.xy);

    vec3 L = lightDirWorld();
    float mu = dot(dirW, L);
    float phase = phaseFog(mu);
    vec3 sunC = directIrradiance(s);
    vec3 ambC = fogLightColor(dirW, s) * 0.85;
    float skyEye = float(eyeBrightnessSmooth.y) / 240.0;

    vec3 inscatter = vec3(0.0);
    float T = 1.0;
    float stepLen = marchLen / float(steps);
    for (int i = 0; i < steps; i++) {
        float t = (float(i) + dither) * stepLen;
        vec3 p = dirW * t;
        vec3 wp = p + cameraPosition;
        float dens = fogDensity(wp, s, true);
        if (dens <= 1e-6) continue;
        vec3 sh = vec3(1.0);
        #ifndef AE_NO_SUN
            sh = shadowAt(p);
        #endif
        vec3 light = sunC * sh * phase * 2.2 + ambC * mix(0.35, 1.0, skyEye);
        #if defined COLORED_LIGHT && defined VL_LIGHT_GLOW
            light += sampleLightVolume(p) * 0.35 * s.glow * mix(1.0, 0.25, dayFactor() * skyEye);
        #endif
        light *= s.fogTint;
        float a = exp(-dens * stepLen);
        inscatter += T * light * (1.0 - a);
        T *= a;
        if (T < 0.01) break;
    }
    outFog = vec4(inscatter, T);
    #endif
}
#endif
