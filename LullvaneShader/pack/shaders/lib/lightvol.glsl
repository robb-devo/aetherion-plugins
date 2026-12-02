#ifndef AE_LIGHTVOL
#define AE_LIGHTVOL 1
/*  Coloured light grid: a camera-centred VOX_X x VOX_Y x VOX_Z block grid.
    shadow.vsh voxelises every block (id + average texture colour) into voxelImg,
    shadowcomp.csh floods light through it (ping-pong lightImgA / lightImgB),
    deferred / forward passes sample it with hardware trilinear filtering.                        */

const ivec3 voxSize = ivec3(VOX_X, VOX_Y, VOX_Z);

ivec3 voxelIndex(vec3 playerPos) { return ivec3(floor(playerPos + cameraPositionFract)) + voxSize / 2; }
bool  inVoxels(ivec3 i) { return all(greaterThanEqual(i, ivec3(0))) && all(lessThan(i, voxSize)); }

/* 32-bit voxel: low byte = material id, high 24 bits = sRGB colour (albedo or tint) */
uint  packVoxel(int id, vec3 srgb) {
    uvec3 c = uvec3(saturate(srgb) * 255.0 + 0.5);
    return uint(id & 255) | (c.r << 8u) | (c.g << 16u) | (c.b << 24u);
}
int   voxelId(uint v)    { return int(v & 255u); }
vec3  voxelColor(uint v) { return vec3((v >> 8u) & 255u, (v >> 16u) & 255u, (v >> 24u) & 255u) / 255.0; }

#if defined COLORED_LIGHT && defined LIGHTVOL_SAMPLERS
uniform sampler3D lightSamplerA;
uniform sampler3D lightSamplerB;

/* fade towards the edge of the grid so nothing pops */
float voxelEdgeFade(vec3 playerPos) {
    vec3 q = abs(playerPos + cameraPositionFract) / (vec3(voxSize) * 0.5);
    return 1.0 - smoothstep(0.80, 0.96, max(q.x, max(q.y, q.z)));
}

vec3 sampleLightVolume(vec3 playerPos) {
    vec3 uvw = (playerPos + cameraPositionFract + vec3(voxSize / 2)) / vec3(voxSize);
    if (any(lessThan(uvw, vec3(0.0))) || any(greaterThan(uvw, vec3(1.0)))) return vec3(0.0);
    vec3 l = (frameCounter & 1) == 0 ? texture(lightSamplerA, uvw).rgb : texture(lightSamplerB, uvw).rgb;
    return max(l, 0.0);
}
#endif

#endif
