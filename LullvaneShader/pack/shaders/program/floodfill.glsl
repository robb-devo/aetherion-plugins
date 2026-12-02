/*  Coloured light flood (runs after the shadow pass, once per frame).
    Max-propagation with exponential falloff, tinted by glass, bounced off coloured blocks,
    plus held-item light. The grid follows the camera; last frame's light is re-indexed.            */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/materials.glsl"
#include "/lib/scene.glsl"
#include "/lib/lightvol.glsl"

layout(local_size_x = 8, local_size_y = 8, local_size_z = 8) in;
#if CL_VOLUME == 0
const ivec3 workGroups = ivec3(12, 6, 12);
#elif CL_VOLUME == 2
const ivec3 workGroups = ivec3(24, 12, 24);
#else
const ivec3 workGroups = ivec3(16, 8, 16);
#endif

#ifdef COLORED_LIGHT
layout(r32ui) uniform readonly uimage3D voxelImg;
layout(rgba16f) uniform image3D lightImgA;
layout(rgba16f) uniform image3D lightImgB;

#define DECAY 0.865

vec3 prevLight(ivec3 q, bool even) {
    if (!inVoxels(q)) return vec3(0.0);
    return even ? imageLoad(lightImgB, q).rgb : imageLoad(lightImgA, q).rgb;
}

void main() {
    ivec3 p = ivec3(gl_GlobalInvocationID);
    if (!inVoxels(p)) return;
    bool even = (frameCounter & 1) == 0;
    ivec3 shift = cameraPositionInt - previousCameraPositionInt;
    if (any(greaterThan(abs(shift), voxSize / 4))) shift = ivec3(0);   /* teleport: start fresh-ish */
    ivec3 q = p + shift;

    vec3 n0 = prevLight(q + ivec3( 1, 0, 0), even);
    vec3 n1 = prevLight(q + ivec3(-1, 0, 0), even);
    vec3 n2 = prevLight(q + ivec3( 0, 1, 0), even);
    vec3 n3 = prevLight(q + ivec3( 0,-1, 0), even);
    vec3 n4 = prevLight(q + ivec3( 0, 0, 1), even);
    vec3 n5 = prevLight(q + ivec3( 0, 0,-1), even);
    vec3 mx = max(max(max(n0, n1), max(n2, n3)), max(n4, n5));
    vec3 avg = (n0 + n1 + n2 + n3 + n4 + n5) / 6.0;

    uint v = imageLoad(voxelImg, p).r;
    int id = voxelId(v);
    vec3 col = voxelColor(v);
    vec3 L;

    if (v == 0u) {
        L = mx * DECAY;                                           /* air */
    } else if (id == 254) {
        L = mx * DECAY * 0.93;                                    /* fences, torches' sticks, slabs... */
    } else if (isFoliage(id)) {
        L = mx * DECAY * 0.72;
    } else if (id == M_WATER) {
        L = mx * DECAY * vec3(0.72, 0.88, 0.94);
    } else if (isGlass(id)) {
        vec3 tint = isStainedGlass(id) ? toLinear(dyeColor(glassDye(id))) : (id == M_TINTED ? vec3(0.16, 0.08, 0.26) : vec3(0.96));
        tint = tint / max(max3(tint), 0.05);                      /* glass filters hue, keeps energy */
        L = mx * DECAY * tint;
        #if AE_WORLD != 4
        if (isStainedGlass(id)) L += tint * 0.06 * GLASS_GLOW * getScene().glow;   /* glass is light */
        #endif
    } else if (id == M_LIGHT_BLOCK) {
        L = max(mx * DECAY, vec3(1.0, 0.86, 0.70) * col.r * 0.85); /* LIGHT floods stay soft */
    } else if (id == M_DISPLAY_LIGHT) {
        L = max(mx * DECAY, toLinear(col) * 0.9 * DISPLAY_GLOW);
    } else if (isEmitter(id) || id == M_PORTAL || id == M_END_PORTAL) {
        vec4 e = emitterLight(id);
        L = max(mx * DECAY, e.rgb * max(col.r, e.a * 0.5));
    } else {
        /* opaque: re-emits a little of what reaches it, tinted by its colour (cheap colour bleed) */
        L = toLinear(col) * avg * 0.55 * CL_BOUNCE;
    }

    #ifdef CL_HAND_LIGHT
    if (heldBlockLightValue > 0 || heldBlockLightValue2 > 0) {
        ivec3 eye = voxelIndex(vec3(0.0, -0.2, 0.0));
        if (all(equal(p, eye)) || all(equal(p, eye + ivec3(0, -1, 0)))) {
            vec4 h1 = emitterLight(heldItemId);
            vec4 h2 = emitterLight(heldItemId2);
            vec3 hl = max(h1.rgb * float(heldBlockLightValue), h2.rgb * float(heldBlockLightValue2)) / 15.0;
            if (max3(hl) <= 0.0) hl = vec3(1.0, 0.75, 0.5) * float(max(heldBlockLightValue, heldBlockLightValue2)) / 15.0;
            L = max(L, hl);
        }
    }
    #endif

    L = min(L, vec3(4.0));
    /* steady light: rise fast, fall slowly. A light that drops out for a frame or two (display lights the
       entity culler hides, chunks the shadow pass skips) no longer blinks; real changes still land in ~10 frames */
    vec3 was = prevLight(q, even);
    L = mix(was, L, mix(vec3(0.22), vec3(0.75), step(was, L)));
    if (even) imageStore(lightImgA, p, vec4(L, 1.0));
    else      imageStore(lightImgB, p, vec4(L, 1.0));
}
#else
void main() {}
#endif
