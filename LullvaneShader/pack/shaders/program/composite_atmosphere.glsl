/*  composite2: applies volumetric fog (bilateral upsample) + analytic fog beyond the march,
    the render-distance blend, underwater / lava media, heat haze and the shader-drawn motes.      */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/materials.glsl"
#include "/lib/scene.glsl"
#include "/lib/sky.glsl"
#include "/lib/fog.glsl"
#include "/lib/motes.glsl"

#ifdef STAGE_VERTEX
out vec2 texcoord;
void main() { gl_Position = ftransform(); texcoord = gl_MultiTexCoord0.xy; }
#endif

#ifdef STAGE_FRAGMENT
in vec2 texcoord;
uniform sampler2D colortex0;
uniform sampler2D colortex5;
uniform sampler2D colortex7;
uniform sampler2D depthtex0;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

vec4 upsampleFog(vec2 uv, float depthLin) {
    vec2 res = vec2(viewWidth, viewHeight) * 0.5;
    vec2 p = uv * res - 0.5;
    vec2 f = fract(p);
    vec2 base = (floor(p) + 0.5) / res;
    vec4 acc = vec4(0.0);
    float wsum = 0.0;
    for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) {
        vec2 o = vec2(x, y) / res;
        vec2 suv = base + o;
        float d = linearDepth(texture(depthtex0, suv * 1.0).r);
        float w = (x == 0 ? 1.0 - f.x : f.x) * (y == 0 ? 1.0 - f.y : f.y);
        w *= 1.0 / (0.05 + abs(d - depthLin) / max(depthLin, 1.0) * 30.0);
        acc += texture(colortex5, suv * 0.5) * w;
        wsum += w;
    }
    return acc / max(wsum, 1e-4);
}

void main() {
    Scene s = getScene();
    vec2 uv = texcoord;
    float depth = texture(depthtex0, uv).r;
    vec4 info = texture(colortex7, uv);
    bool ui = abs(info.a - 0.25) < 0.05;

    #ifdef HEAT_HAZE
    if (s.heat > 0.0 && isEyeInWater == 0) {
        float ld = depth >= 1.0 ? 512.0 : linearDepth(depth);
        float t = frameTimeCounter;
        vec2 hz = vec2(vnoise2(uv * vec2(14.0, 6.0) + vec2(0.0, t * 1.4)), vnoise2(uv * vec2(11.0, 5.0) - vec2(t * 0.6, t * 1.1))) - 0.5;
        float amt = s.heat * 0.0045 * smoothstep(4.0, 40.0, ld) * (1.0 - smoothstep(0.55, 1.0, uv.y) * 0.6);
        vec2 uvh = uv + hz * amt;
        if (texture(depthtex0, uvh).r >= depth - 0.002 || depth >= 1.0) uv = uvh;
    }
    #endif

    vec3 color = texture(colortex0, uv).rgb;
    vec3 viewPos = screenToView(uv, depth);
    vec3 playerPos = viewToPlayer(viewPos);
    float dist = depth >= 1.0 ? far * 1.5 : length(playerPos);
    vec3 dirW = normalize(playerPos);
    float skyEye = float(eyeBrightnessSmooth.y) / 240.0;

    if (!ui) {
        if (isEyeInWater == 1) {
            /* inside water: the district's water colour */
            float d = min(dist, 96.0);
            vec3 ext = s.waterAbsorb + s.waterScatter;
            vec3 T = exp(-ext * d);
            vec3 lightIn = ambientSky(s) * 0.9 * mix(0.2, 1.0, skyEye) + directIrradiance(s) * 0.2 * skyEye;
            color = color * T + s.waterScatter / max(ext, 1e-4) * (1.0 - T) * lightIn;
        } else if (isEyeInWater == 2) {
            color = mix(color, vec3(1.0, 0.35, 0.05) * 2.0, 1.0 - exp(-dist * 0.8));
        } else if (isEyeInWater == 3) {
            color = mix(color, vec3(0.75, 0.82, 0.9) * ambientSky(s) * 2.0, 1.0 - exp(-dist * 0.6));
        } else {
            #if VL_STEPS > 0
                float cap = float(VL_DISTANCE) * s.perf;
                #if AE_WORLD == 4
                    cap = min(cap, 48.0);
                #elif AE_WORLD == 5
                    cap = min(cap, 64.0);
                #endif
                vec4 vl = upsampleFog(texcoord, depth >= 1.0 ? far * 1.5 : linearDepth(depth));
                /* analytic remainder beyond the march */
                if (dist > cap) {
                    vec4 af = analyticFog(cameraPosition + dirW * cap, cameraPosition + dirW * min(dist, far * 1.5), dirW, s, skyEye);
                    vl.rgb += vl.a * af.rgb;
                    vl.a *= af.a;
                }
                if (depth >= 1.0) { vl.rgb *= 0.55; vl.a = mix(1.0, vl.a, 0.55); }
                color = color * vl.a + vl.rgb;
            #else
                float d = depth >= 1.0 ? far * 0.8 : dist;
                vec4 af = analyticFog(cameraPosition, cameraPosition + dirW * d, dirW, s, skyEye);
                if (depth >= 1.0) { af.rgb *= 0.55; af.a = mix(1.0, af.a, 0.55); }
                color = color * af.a + af.rgb;
            #endif
            /* hide the edge of the loaded world in the sky */
            if (depth < 1.0) {
                float border = smoothstep(far * 0.72, far * 0.98, length(playerPos.xz));
                color = mix(color, skyFull(dirW, s, false), border);
            }
        }
        if (blindness > 0.0 || darknessFactor > 0.0) {
            float b = max(blindness, darknessFactor * 0.8);
            color *= mix(1.0, exp(-dist * 0.35), b);
        }
        #ifdef ATMOS_MOTES
        if (isEyeInWater == 0) {
            vec4 m = drawMotes(dirW, depth >= 1.0 ? 200.0 : dist, s, skyEye);
            color = color * (1.0 - m.a * 0.6) + m.rgb;
        }
        #endif
    }

    #if DEBUG_VIEW == 4
        color = vec3(fogDensity(playerPos + cameraPosition, s, true) * 120.0);
    #endif
    outColor = vec4(color, 1.0);
}
#endif
