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
vec4 traceSSR(vec3 viewPos, vec3 rV, float dither) {
    #if SSR == 0
        return vec4(0.0);
    #else
        const int STEPS = 20;
        vec3 start = viewPos;
        float stepLen = 0.6 + 0.04 * length(viewPos);
        vec3 pos = start + rV * stepLen * (0.5 + dither);
        vec3 prev = start;
        for (int i = 0; i < STEPS; i++) {
            vec3 ss = viewToScreen(pos);
            if (ss.x < 0.0 || ss.x > 1.0 || ss.y < 0.0 || ss.y > 1.0 || ss.z >= 1.0) break;
            float d = texture(depthtex1, ss.xy).r;
            vec3 hitV = screenToView(ss.xy, d);
            float diff = hitV.z - pos.z;
            if (diff > 0.0 && diff < stepLen * 2.5 + 0.3) {
                /* refine */
                vec3 a = prev, b = pos;
                for (int j = 0; j < 4; j++) {
                    vec3 m = (a + b) * 0.5;
                    vec3 sm = viewToScreen(m);
                    float dm = texture(depthtex1, sm.xy).r;
                    if (screenToView(sm.xy, dm).z > m.z) b = m; else a = m;
                }
                vec3 sh = viewToScreen(b);
                if (texture(depthtex1, sh.xy).r >= 1.0) break;
                vec2 edge = smoothstep(0.0, 0.08, sh.xy) * smoothstep(1.0, 0.92, sh.xy);
                return vec4(texture(colortex0, sh.xy).rgb, edge.x * edge.y);
            }
            prev = pos;
            stepLen *= 1.22;
            pos += rV * stepLen;
        }
        return vec4(0.0);
    #endif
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
            float foam = smoothstep(0.55, 0.0, wd) * smoothstep(0.35, 0.65, vnoise2(player0.xz + cameraPosition.xz + frameTimeCounter * 0.4) * 0.6 + vnoise2((player0.xz + cameraPosition.xz) * 3.1) * 0.6);
            scene = mix(scene, lightIn * 1.1, foam * 0.6);
        #endif
    }

    if (surface) {
        float skyLm = clamp(float(eyeBrightnessSmooth.y) / 240.0 * 1.2, 0.15, 1.0);
        vec3 r = reflect(dirW, n);
        vec3 rV = mat3(gbufferModelView) * r;
        float f = fresnelSchlick(saturate(dot(-dirW, n)), water ? 0.02 : 0.04);
        vec3 skyR = skyFull(r, s, false) * mix(0.2, 1.0, skyLm);
        vec3 refl = skyR;
        #if SSR >= 1
            vec4 hit = traceSSR(view0, normalize(rV), dither);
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

    /* glossy opaque surfaces (wet stone, metal, ice, void stone) */
    #if SSR == 2
    if (!surface && z1 < 1.0) {
        vec4 nl = texture(colortex1, uv);
        float sm = unpack2x8a(nl.a);
        if (sm > 0.55) {
            vec3 nW = decodeNormal(nl.rg);
            vec3 r = reflect(dirW, nW);
            float metal = unpack2x8b(nl.a);
            float f = mix(fresnelSchlick(saturate(dot(-dirW, nW)), 0.04), 0.8, metal) * smoothstep(0.55, 0.95, sm);
            vec4 hit = traceSSR(view0, normalize(mat3(gbufferModelView) * r), dither);
            float skyLm = unpack2x8b(nl.b);
            vec3 refl = mix(skyFull(r, s, false) * skyLm * skyLm, hit.rgb, hit.a);
            scene = mix(scene, refl, f * 0.8);
        }
    }
    #endif

    /* merge the forward layer: glass, particles, displays, text, weather, clouds */
    scene = scene * (1.0 - saturate(layer.a)) + layer.rgb;
    outColor = vec4(max(scene, 0.0), 1.0);
}
#endif
