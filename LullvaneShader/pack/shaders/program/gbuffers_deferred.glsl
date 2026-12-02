/*  Opaque G-buffer writers: terrain, block entities, entities, hand, damaged block, sky (discard).
    Program flavour comes from the stub: GB_TERRAIN GB_BLOCK GB_ENTITY GB_HAND GB_DAMAGED GB_SKY.   */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/materials.glsl"
#include "/lib/scene.glsl"
#include "/lib/wave.glsl"

uniform sampler2D gtexture;
#if PBR_PACK == 1
uniform sampler2D normals;
uniform sampler2D specular;
#endif
uniform int entityId;
uniform int blockEntityId;
uniform int currentRenderedItemId;
uniform vec4 entityColor;
uniform ivec2 atlasSize;

/* =============================================================================== VERTEX */
#ifdef STAGE_VERTEX
in vec4 mc_Entity;
in vec2 mc_midTexCoord;
in vec4 at_tangent;
in vec4 at_midBlock;

out vec2 uv;
out vec2 lm;
out vec4 vcolor;
out vec3 nW;
out vec4 tW;
flat out int matId;
flat out int flags;

void main() {
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lm = saturate(((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy - 1.0 / 32.0) * (16.0 / 15.0));
    vcolor = gl_Color;
    nW = normalize(mat3(gbufferModelViewInverse) * (gl_NormalMatrix * gl_Normal));
    tW = vec4(normalize(mat3(gbufferModelViewInverse) * (gl_NormalMatrix * at_tangent.xyz)), at_tangent.w);
    flags = 0;
    matId = 0;

    #ifdef GB_SKY
        gl_Position = ftransform();
        return;
    #endif

    vec3 viewPos = (gl_ModelViewMatrix * gl_Vertex).xyz;

    #if defined GB_TERRAIN
        matId = int(mc_Entity.x + 0.5);
        if (matId >= M_LEAVES && matId <= M_CHERRY_LEAVES) {
            vec3 pp = viewToPlayer(viewPos);
            float top = uv.y < mc_midTexCoord.y ? 1.0 : 0.0;
            pp += waveOffset(matId, pp + cameraPosition, top);
            viewPos = playerToView(pp);
        }
    #elif defined GB_BLOCK
        matId = blockEntityId > 0 && blockEntityId < 256 ? blockEntityId : 0;
    #elif defined GB_ENTITY
        flags = F_ENTITY;
        matId = M_ENTITY;
        if (entityId == E_BLOCK_DISPLAY || entityId == E_ITEM_DISPLAY) flags |= F_DISPLAY;
        if (entityId == E_TEXT_DISPLAY) flags |= F_UI;
        /* items rendered inside displays / item frames carry their block id */
        if (currentRenderedItemId > 0 && currentRenderedItemId < 256) matId = currentRenderedItemId;
    #elif defined GB_HAND
        flags = F_HAND;
        matId = currentRenderedItemId > 0 && currentRenderedItemId < 256 ? currentRenderedItemId : M_HAND;
    #endif

    gl_Position = gl_ProjectionMatrix * vec4(viewPos, 1.0);
}
#endif

/* =============================================================================== FRAGMENT */
#ifdef STAGE_FRAGMENT
in vec2 uv;
in vec2 lm;
in vec4 vcolor;
in vec3 nW;
in vec4 tW;
flat in int matId;
flat in int flags;

#if defined GB_SKY
void main() { discard; }

#elif defined GB_DAMAGED
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 out0;
void main() {
    vec4 c = texture(gtexture, uv) * vcolor;
    if (c.a < 0.1) discard;
    out0 = c;
}

#else
/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 outAlbedo;
layout(location = 1) out vec4 outNormalLm;
layout(location = 2) out vec4 outMaterial;

void main() {
    vec4 tex = texture(gtexture, uv);
    vec4 c = tex;
    float ao = 1.0;
    #if defined GB_TERRAIN
        c.rgb *= vcolor.rgb;
        ao = vcolor.a;                                   /* separateAo = true */
    #else
        c *= vcolor;
    #endif
    if (c.a < 0.1) discard;
    #if defined GB_ENTITY || defined GB_HAND
        c.rgb = mix(c.rgb, entityColor.rgb, entityColor.a); /* hurt flash */
    #endif

    int id = matId;
    int fl = flags;
    vec3 n = nW;
    float smoothness = surfaceOf(id).x;
    float metal = surfaceOf(id).y;
    float emission = emissionMask(id, c.rgb);

    #if PBR_PACK == 1
        vec4 nm = texture(normals, uv);
        if (nm.a > 0.0 || nm.x > 0.0) {
            vec2 xy = nm.xy * 2.0 - 1.0;
            vec3 tn = vec3(xy, sqrt(saturate(1.0 - dot(xy, xy))));
            vec3 b = cross(nW, tW.xyz) * sign(tW.w);
            n = normalize(mat3(tW.xyz, b, nW) * tn);
        }
        vec4 sp = texture(specular, uv);
        if (sp != vec4(0.0)) {
            smoothness = sp.r;
            metal = sp.g > 229.5 / 255.0 ? 1.0 : 0.0;
            if (sp.a < 0.999) emission = max(emission, sp.a * 255.0 / 254.0);
        }
    #endif

    #if defined GB_ENTITY
        /* Brightness-15 BlockDisplay / ItemDisplay props are practical lights, not washed cubes */
        if ((fl & F_DISPLAY) != 0 && lm.x > 0.93 && lm.y > 0.93) {
            float v = max3(c.rgb), s = saturation(c.rgb);
            float e = 0.32 * v * smoothstep(0.2, 0.9, v) + 0.95 * s * smoothstep(0.30, 0.80, v);
            #ifdef BOSS_SAFE
                e *= mix(0.55, 1.0, s);                    /* chalk-white tells stay crisp, not blooming */
            #endif
            emission = max(emission, e * DISPLAY_GLOW);
        }
        if (entityId == E_GLOWING_MOB || entityId == E_END_CRYSTAL || entityId == E_XP_ORB)
            emission = max(emission, smoothstep(0.55, 0.9, max3(c.rgb)) * 0.8);
        if (entityId == E_GLOW_FRAME) emission = max(emission, 0.15);
    #endif
    #if defined GB_HAND
        if (heldBlockLightValue > 0) emission = max(emission, emissionMask(id, c.rgb));
    #endif

    outAlbedo = vec4(c.rgb, 1.0);
    outNormalLm = vec4(encodeNormal(n), pack2x8(lm.x, lm.y), pack2x8(smoothness, metal));
    outMaterial = vec4(float(id) / 255.0, saturate(emission), ao, float(fl) / 255.0);
}
#endif
#endif
