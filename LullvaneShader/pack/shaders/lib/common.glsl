#ifndef AE_COMMON
#define AE_COMMON 1

#define PI  3.14159265
#define TAU 6.28318531

float saturate(float x) { return clamp(x, 0.0, 1.0); }
vec2  saturate(vec2 x)  { return clamp(x, 0.0, 1.0); }
vec3  saturate(vec3 x)  { return clamp(x, 0.0, 1.0); }
float sq(float x) { return x * x; }
vec3  sq3(vec3 x)  { return x * x; }
/* normalize that stays finite for a zero vector (normalize(0) is NaN on real GPUs) */
vec3  safeNormalize(vec3 v) { float l2 = dot(v, v); return l2 > 1e-12 ? v * inversesqrt(l2) : vec3(0.0, 1.0, 0.0); }
float max3(vec3 v) { return max(v.r, max(v.g, v.b)); }
float min3(vec3 v) { return min(v.r, min(v.g, v.b)); }
float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }
float remap01(float x, float a, float b) { return saturate((x - a) / (b - a)); }

vec3 toLinear(vec3 c) { return mix(c / 12.92, pow((c + 0.055) / 1.055, vec3(2.4)), step(0.04045, c)); }
vec3 toSRGB(vec3 c)   { c = max(c, 0.0); return mix(c * 12.92, 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, step(0.0031308, c)); }

float saturation(vec3 c) { float mx = max3(c); return mx > 1e-4 ? (mx - min3(c)) / mx : 0.0; }
vec3 hueOf(vec3 c) { float l = max3(c); return l > 1e-5 ? c / l : vec3(1.0); }

/* ---------------------------------------------------------------- normal packing (octahedral) */
vec2 octWrap(vec2 v) { return (1.0 - abs(v.yx)) * vec2(v.x >= 0.0 ? 1.0 : -1.0, v.y >= 0.0 ? 1.0 : -1.0); }
vec2 encodeNormal(vec3 n) {
    n /= abs(n.x) + abs(n.y) + abs(n.z);
    n.xy = n.z >= 0.0 ? n.xy : octWrap(n.xy);
    return n.xy * 0.5 + 0.5;
}
vec3 decodeNormal(vec2 e) {
    e = e * 2.0 - 1.0;
    vec3 n = vec3(e.xy, 1.0 - abs(e.x) - abs(e.y));
    float t = saturate(-n.z);
    n.x += n.x >= 0.0 ? -t : t;
    n.y += n.y >= 0.0 ? -t : t;
    return normalize(n);
}

/* two 8-bit values in one 16-bit unorm channel */
float unpack2x8a(float v) { float x = floor(v * 65535.0 + 0.5); return mod(x, 256.0) / 255.0; }
float unpack2x8b(float v) { float x = floor(v * 65535.0 + 0.5); return floor(x / 256.0) / 255.0; }
float pack2x8(float a, float b) { return (floor(saturate(a) * 255.0 + 0.5) + floor(saturate(b) * 255.0 + 0.5) * 256.0) / 65535.0; }

/* ---------------------------------------------------------------- hashes / noise */
float hash11(float p) { p = fract(p * 0.1031); p *= p + 33.33; p *= p + p; return fract(p); }
float hash12(vec2 p)  { vec3 p3 = fract(vec3(p.xyx) * 0.1031); p3 += dot(p3, p3.yzx + 33.33); return fract((p3.x + p3.y) * p3.z); }
float hash13(vec3 p3) { p3 = fract(p3 * 0.1031); p3 += dot(p3, p3.zyx + 31.32); return fract((p3.x + p3.y) * p3.z); }
vec2  hash22(vec2 p)  { vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973)); p3 += dot(p3, p3.yzx + 33.33); return fract((p3.xx + p3.yz) * p3.zy); }
vec3  hash33(vec3 p3) { p3 = fract(p3 * vec3(0.1031, 0.1030, 0.0973)); p3 += dot(p3, p3.yxz + 33.33); return fract((p3.xxy + p3.yxx) * p3.zyx); }

float ign(vec2 px) { return fract(52.9829189 * fract(dot(px, vec2(0.06711056, 0.00583715)))); }
float ignT(vec2 px) { return ign(px + 5.588238 * float(frameCounter & 63)); }

float vnoise2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1, 0)), u.x), mix(hash12(i + vec2(0, 1)), hash12(i + vec2(1, 1)), u.x), u.y);
}
float vnoise3(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    float a = mix(hash13(i), hash13(i + vec3(1, 0, 0)), u.x);
    float b = mix(hash13(i + vec3(0, 1, 0)), hash13(i + vec3(1, 1, 0)), u.x);
    float c = mix(hash13(i + vec3(0, 0, 1)), hash13(i + vec3(1, 0, 1)), u.x);
    float d = mix(hash13(i + vec3(0, 1, 1)), hash13(i + vec3(1, 1, 1)), u.x);
    return mix(mix(a, b, u.y), mix(c, d, u.y), u.z);
}
float fbm2(vec2 p, int oct) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < oct; i++) { s += a * vnoise2(p); p = mat2(1.6, 1.2, -1.2, 1.6) * p + 17.1; a *= 0.5; }
    return s;
}
float fbm3(vec3 p, int oct) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < oct; i++) { s += a * vnoise3(p); p = p * 2.03 + vec3(11.3, 5.1, 7.7); a *= 0.5; }
    return s;
}
mat2 rot2(float a) { float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }

/* ---------------------------------------------------------------- space transforms */
vec3 projectDivide(mat4 m, vec3 p) { vec4 h = m * vec4(p, 1.0); return h.xyz / h.w; }
vec3 screenToView(vec2 uv, float depth) { return projectDivide(gbufferProjectionInverse, vec3(uv, depth) * 2.0 - 1.0); }
vec3 viewToScreen(vec3 v) { return projectDivide(gbufferProjection, v) * 0.5 + 0.5; }
vec3 viewToPlayer(vec3 v) { return mat3(gbufferModelViewInverse) * v + gbufferModelViewInverse[3].xyz; }
vec3 playerToView(vec3 p) { return mat3(gbufferModelView) * p + gbufferModelView[3].xyz; }
float linearDepth(float d) { return 2.0 * near * far / (far + near - (2.0 * d - 1.0) * (far - near)); }

#endif
