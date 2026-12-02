/*  Shadow pass: sun/moon depth (+ stained-glass colour) and voxelisation of the world for the
    coloured light grid.                                                                           */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/materials.glsl"
#include "/lib/scene.glsl"
#include "/lib/wave.glsl"
#define SHADOW_PASS 1
#include "/lib/shadow.glsl"
#include "/lib/lightvol.glsl"

uniform sampler2D gtexture;
uniform int entityId;
uniform int blockEntityId;

/* =============================================================================== VERTEX */
#ifdef STAGE_VERTEX

in vec4 mc_Entity;
in vec2 mc_midTexCoord;
in vec4 at_midBlock;

out vec2 uv;
out vec4 tint;
flat out int matId;

#if defined COLORED_LIGHT
layout(r32ui) uniform uimage3D voxelImg;

void voxelize(vec3 playerPos, vec3 worldNormal) {
    bool terrain = renderStage == MC_RENDER_STAGE_TERRAIN_SOLID || renderStage == MC_RENDER_STAGE_TERRAIN_CUTOUT
                || renderStage == MC_RENDER_STAGE_TERRAIN_CUTOUT_MIPPED || renderStage == MC_RENDER_STAGE_TERRAIN_TRANSLUCENT;
    if (terrain) {
        if (gl_VertexID % 4 != 0) return;
        vec3 toCenter = at_midBlock.xyz / 64.0;
        vec3 center = playerPos + toCenter;
        ivec3 vi = voxelIndex(center);
        if (!inVoxels(vi)) return;
        int id = int(mc_Entity.x + 0.5);
        if (id < 0 || id > 255) id = 0;
        /* faces that sit on the block boundary make it a light blocker; inner faces (fences,
           torches, flowers, slabs' top...) let light through */
        float faceDepth = abs(dot(toCenter, worldNormal));
        bool fullFace = faceDepth > 0.49;
        int cls = id;
        if (id == M_DEFAULT && !fullFace) cls = 254;            /* partial geometry */
        vec3 col = textureLod(gtexture, mc_midTexCoord, 4.0).rgb;
        if (id == M_LIGHT_BLOCK) col = vec3(at_midBlock.w / 15.0);
        if (isEmitter(id) || id == M_PORTAL) col = vec3(max(at_midBlock.w, 1.0) / 15.0);
        imageAtomicMax(voxelImg, vi, packVoxel(cls, col));
    }
    #ifdef CL_DISPLAY_LIGHTS
    else if (renderStage == MC_RENDER_STAGE_ENTITIES && (entityId == E_BLOCK_DISPLAY || entityId == E_ITEM_DISPLAY)) {
        vec2 lm = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
        if (lm.x < 0.93 || lm.y < 0.93) return;                 /* only Brightness-15 practical lights */
        vec3 c = textureLod(gtexture, gl_MultiTexCoord0.xy, 2.0).rgb * gl_Color.rgb;
        if (max3(c) < 0.45 || (saturation(c) < 0.25 && max3(c) < 0.8)) return;
        ivec3 vi = voxelIndex(playerPos - worldNormal * 0.4);
        if (!inVoxels(vi)) return;
        imageAtomicMax(voxelImg, vi, packVoxel(M_DISPLAY_LIGHT, c));
    }
    #endif
}
#endif

void main() {
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    tint = gl_Color;
    matId = int(mc_Entity.x + 0.5);
    if (renderStage == MC_RENDER_STAGE_ENTITIES || renderStage == MC_RENDER_STAGE_BLOCK_ENTITIES) matId = blockEntityId > 0 ? blockEntityId : 0;

    vec3 viewPos = (gl_ModelViewMatrix * gl_Vertex).xyz;
    vec3 playerPos = (shadowModelViewInverse * vec4(viewPos, 1.0)).xyz;
    vec3 worldNormal = normalize(mat3(shadowModelViewInverse) * (gl_NormalMatrix * gl_Normal));

    #if defined COLORED_LIGHT
        voxelize(playerPos, worldNormal);
    #endif

    if (isFoliage(matId)) {
        float top = uv.y < mc_midTexCoord.y ? 1.0 : 0.0;
        playerPos += waveOffset(matId, playerPos + cameraPosition, top);
    }

    vec4 clip = gl_ProjectionMatrix * (shadowModelView * vec4(playerPos, 1.0));
    clip.xyz = distortShadow(clip.xyz);
    gl_Position = clip;
}
#endif

/* =============================================================================== FRAGMENT */
#ifdef STAGE_FRAGMENT

in vec2 uv;
in vec4 tint;
flat in int matId;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 shadowColor;

void main() {
    vec4 c = texture(gtexture, uv) * tint;
    if (c.a < 0.1) discard;
    if (matId == M_WATER) {
        /* water casts a soft blue-green shadow tint (caustics are added in the deferred pass) */
        shadowColor = vec4(0.55, 0.85, 0.95, 1.0);
        return;
    }
    if (isGlass(matId) || renderStage == MC_RENDER_STAGE_TERRAIN_TRANSLUCENT) {
        vec3 t = toLinear(c.rgb);
        if (isStainedGlass(matId)) t = toLinear(dyeColor(glassDye(matId)));
        if (matId == M_TINTED) t = vec3(0.10, 0.06, 0.14);
        /* thicker colour where the glass is more opaque */
        shadowColor = vec4(mix(vec3(1.0), t, saturate(c.a * 1.6)), 1.0);
        return;
    }
    shadowColor = vec4(1.0);
}
#endif
