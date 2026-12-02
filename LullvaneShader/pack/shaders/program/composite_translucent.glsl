/*  composite: water (absorption per district: Harbour teal, Eldervale deep, Brinefall brine),
    refraction through water and glass, screen-space reflections, foam, caustics, and the merge
    of the forward translucent layer.                                                               */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/materials.glsl"
#include "/lib/scene.glsl"
#include "/lib/sky.glsl"
#include "/lib/lighting.glsl"
#include "/lib/water.glsl"

#ifdef STAGE_VERTEX
out vec2 texcoord;
void main() { gl_Position = ftransform(); texcoord = gl_MultiTexCoord0.xy; }
#endif

#ifdef STAGE_FRAGMENT
in vec2 texcoord;
uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D colortex2;
uniform sampler2D colortex3;
uniform sampler2D colortex7;
uniform sampler2D depthtex0;
uniform sampler2D depthtex1;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

/* screen-space reflection against the opaque depth; returns rgb + hit confidence */
vec4 traceSSR(vec3 viewPos, vec3 rV, float dither, int steps) {
    vec3 start = viewPos + rV * 0.02;
    float stepLen = 0.35 + 0.025 * length(viewPos);
    vec3 pos = start + rV * stepLen * (0.25 + dither);
    vec3 prev = start;
    for (int i = 0; i < steps; i++) {
        vec3 ss = viewToScreen(pos);
        if (ss.x < 0.0 || ss.x > 1.0 || ss.y < 0.0 || ss.y > 1.0 || ss.z >= 1.0 || pos.z > -near) break;
        float d = texture(depthtex1, ss.xy).r;
        vec3 hitV = screenToView(ss.xy, d);
        float diff = hitV.z - pos.z;
        if (diff > 0.0 && diff < stepLen * 2.0 + 0.25 + 0.01 * length(pos)) {
            /* refine */
            vec3 a = prev, b = pos;
            for (int j = 0; j < 5; j++) {
                vec3 m = (a + b) * 0.5;
                vec3 sm = viewToScreen(m);
                float dm = texture(depthtex1, sm.xy).r;
                if (screenToView(sm.xy, dm).z > m.z) b = m; else a = m;
            }
            vec3 sh = viewToScreen(b);
            if (texture(depthtex1, sh.xy).r >= 1.0) break;
            vec2 edge = smoothstep(0.0, 0.07, sh.xy) * (1.0 - smoothstep(0.93, 1.0, sh.xy));
            float facing = smoothstep(-0.05, 0.25, -rV.z + 0.3);     /* rays back at the camera have no data */
            return vec4(texture(colortex0, sh.xy).rgb, edge.x * edge.y * facing);
        }
        prev = pos;
        stepLen *= 1.18;
        pos += rV * stepLen;
    }
    return vec4(0.0);
}

/* light the sky sends along r, for opaque glossy surfaces: the plain gradient (no clouds or stars, they would only
   flicker in a rough reflection); the sun's own glint comes from the deferred highlight */
vec3 skyForSurface(vec3 r, Scene s, float smooth_) {
    vec3 c = skyGradient(r, s);
    if (smooth_ > 0.82) c = mix(c, skyFull(r, s, false), smoothstep(0.82, 0.95, smooth_));
    return c;
}

void main() {
    Scene s = getScene();
    vec2 uv = texcoord;
    float z0 = texture(depthtex0, uv).r;
    float z1 = texture(depthtex1, uv).r;
    vec4 info = texture(colortex7, uv);
    vec4 layer = texture(colortex3, uv);
    bool surface = info.a > 0.9 && z0 < z1;
    int tid = int(info.b * 255.0 + 0.5);
    bool water = surface && tid == M_WATER;

    vec3 view0 = screenToView(uv, z0);
    vec3 player0 = viewToPlayer(view0);
    vec3 dirW = normalize(player0);
    float dither = ignT(gl_FragCoord.xy);

    vec3 n = surface ? decodeNormal(info.rg) : vec3(0.0, 1.0, 0.0);
    vec2 uvR = uv;
    #ifdef REFRACTION
    if (surface) {
        vec3 nV = mat3(gbufferModelView) * n;
        float strength = water ? 0.035 : 0.012;
        vec2 off = nV.xy * strength / max(1.0, -view0.z * 0.12);
        vec2 cand = clamp(uv + off, vec2(0.001), vec2(0.999));
        if (texture(depthtex1, cand).r > z0) uvR = cand;
    }
    #endif
    vec3 scene = texture(colortex0, uvR).rgb;
    float z1R = texture(depthtex1, uvR).r;

    if (water && isEyeInWater == 0) {
        vec3 view1 = screenToView(uvR, z1R);
        float wd = z1R >= 1.0 ? 64.0 : distance(view1, view0);
        vec3 wp1 = viewToPlayer(view1) + cameraPosition;
        #ifdef WATER_CAUSTICS
            float sunAcc = smoothstep(0.6, 0.95, float(eyeBrightnessSmooth.y) / 240.0) * (1.0 - nightFactor() * 0.8);
            scene *= mix(1.0, caustics(wp1), saturate(sunAcc * smoothstep(0.0, 1.5, wd) * exp(-wd * 0.12)) * 0.6);
        #endif
        vec3 T = exp(-s.waterAbsorb * wd);
        vec3 lightIn = ambientSky(s) * 0.9 + directIrradiance(s) * 0.25;
        vec3 inscatter = s.waterScatter / max(s.waterAbsorb + s.waterScatter, 1e-4) * (1.0 - exp(-(s.waterAbsorb + s.waterScatter) * wd)) * lightIn;
        scene = scene * T + inscatter;
        #ifdef WATER_FOAM
            float foam = (1.0 - smoothstep(0.0, 0.55, wd)) * smoothstep(0.35, 0.65, vnoise2(player0.xz + cameraPosition.xz + frameTimeCounter * 0.4) * 0.6 + vnoise2((player0.xz + cameraPosition.xz) * 3.1) * 0.6);
            scene = mix(scene, lightIn * 1.1, foam * 0.6);
        #endif
    }

    if (surface) {
        float skyLm = clamp(float(eyeBrightnessSmooth.y) / 240.0 * 1.2, 0.15, 1.0);
        vec3 r = reflect(dirW, n);
        vec3 rV = mat3(gbufferModelView) * r;
        float f = fresnelSchlick(saturate(dot(-dirW, n)), water ? 0.02 : 0.04);
        vec3 skyR = (water ? skyMirror(r, s) : skyFull(r, s, false)) * mix(0.2, 1.0, skyLm);
        vec3 refl = skyR;
        #if SSR >= 1
            vec4 hit = traceSSR(view0, normalize(rV), dither, SSR == 2 ? 32 : 22);
            refl = mix(skyR, hit.rgb, hit.a);
        #endif
        if (water && isEyeInWater == 0) {
            float spec = ggxSpec(n, -dirW, lightDirWorld(), 0.06);
            refl += directIrradiance(s) * spec * skyLm * 2.0;
            scene = mix(scene, refl, f);
        } else if (!water) {
            scene += refl * f * 0.6;
        }
    }

    /* glossy opaque surfaces: polished stone, metal, gems, glazed tiles, wet stone, ice, and a faint sheen on
       everything else. The sky (where the sky can be seen), screen-space reflections on the smooth ones; rough
       surfaces scatter their reflection (the temporal filter smooths the noise). Not on the hand. */
    if (!surface && z1 < 1.0 && z1 >= 0.56) {
        vec4 nl = texture(colortex1, uv);
        float sm = unpack2x8a(nl.a);
        if (sm > 0.12) {
            vec3 nW = decodeNormal(nl.rg);
            float metal = unpack2x8b(nl.a);
            vec3 albedo = sq3(texture(colortex2, uv).rgb);
            float NdotV = saturate(dot(-dirW, nW));
            vec3 f0 = mix(vec3(0.04), albedo, metal);
            vec3 F = f0 + (1.0 - f0) * pow(1.0 - NdotV, 5.0);
            F *= mix(sm * sm, 1.0, metal * sm);                /* rough dielectrics hardly mirror anything */
            float rough = sq(1.0 - sm);
            vec3 noiseV = hash33(vec3(gl_FragCoord.xy, float(frameCounter & 63))) * 2.0 - 1.0;
            vec3 r = reflect(dirW, normalize(nW + noiseV * rough * 0.55));
            if (dot(r, nW) < 0.02) r = reflect(dirW, nW);
            float skyLm = unpack2x8b(nl.b);
            vec3 refl = skyForSurface(r, s, sm) * sq(smoothstep(0.25, 1.0, skyLm));
            /* rays that dive below the horizon would see the ground nearby, not the open sky */
            refl = mix(refl, (ambientSky(s) * 0.30 + directIrradiance(s) * 0.05) * skyLm, smoothstep(0.0, 0.30, -r.y));
            float ssrFrom = SSR == 2 ? 0.40 : (SSR == 1 ? 0.62 : 2.0);
            if (sm > ssrFrom) {
                vec4 hit = traceSSR(screenToView(uv, z1), normalize(mat3(gbufferModelView) * r), dither, SSR == 2 ? 28 : 18);
                refl = mix(refl, hit.rgb, hit.a * smoothstep(ssrFrom, ssrFrom + 0.12, sm));
            }
            /* metals tint what they mirror with their own colour; keep the mirrored colour itself muted so gold next
               to a blue sky or a diamond block stays gold instead of turning green */
            refl = mix(refl, vec3(luma(refl)), 0.6 * metal);
            scene = scene * (1.0 - F * (1.0 - metal * 0.6)) + refl * F;
        }
    }

    /* merge the forward layer: glass, particles, displays, text, weather, clouds */
    scene = scene * (1.0 - saturate(layer.a)) + layer.rgb;
    outColor = vec4(max(scene, 0.0), 1.0);
}
#endif
