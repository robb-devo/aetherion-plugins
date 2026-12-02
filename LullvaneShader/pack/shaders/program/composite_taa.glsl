/*  composite3: temporal anti-aliasing. Reprojects last frame's picture with the camera motion, keeps it only where
    it agrees with the current neighbourhood (no ghosts behind moving things), and blends 1/10 of the new, jittered
    frame in. Works in a compressed range so bright lamps don't leave halos. The held item is not reprojected.    */
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"

#ifdef STAGE_VERTEX
out vec2 texcoord;
void main() { gl_Position = ftransform(); texcoord = gl_MultiTexCoord0.xy; }
#endif

#ifdef STAGE_FRAGMENT
in vec2 texcoord;
uniform sampler2D colortex0;
uniform sampler2D colortex6;
uniform sampler2D colortex7;
uniform sampler2D depthtex0;

/* RENDERTARGETS: 0,6 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outHistory;

vec3 toYCoCg(vec3 c) { return vec3(0.25 * c.r + 0.5 * c.g + 0.25 * c.b, 0.5 * c.r - 0.5 * c.b, -0.25 * c.r + 0.5 * c.g - 0.25 * c.b); }
vec3 fromYCoCg(vec3 c) { return vec3(c.x + c.y - c.z, c.x + c.z, c.x - c.y - c.z); }
vec3 compress(vec3 c) { return c / (1.0 + luma(c)); }
vec3 expand(vec3 c) { return c / max(1.0 - luma(c), 1e-3); }

/* sharper history fetch than bilinear (5-tap Catmull-Rom) */
vec3 historyCatmull(vec2 uv) {
    vec2 res = vec2(viewWidth, viewHeight);
    vec2 pos = uv * res;
    vec2 c = floor(pos - 0.5) + 0.5;
    vec2 f = pos - c;
    vec2 w0 = f * (-0.5 + f * (1.0 - 0.5 * f));
    vec2 w1 = 1.0 + f * f * (-2.5 + 1.5 * f);
    vec2 w2 = f * (0.5 + f * (2.0 - 1.5 * f));
    vec2 w3 = f * f * (-0.5 + 0.5 * f);
    vec2 w12 = w1 + w2;
    vec2 tc0 = (c - 1.0) / res, tc3 = (c + 2.0) / res, tc12 = (c + w2 / w12) / res;
    vec3 r = texture(colortex6, vec2(tc12.x, tc0.y)).rgb * (w12.x * w0.y)
           + texture(colortex6, vec2(tc0.x, tc12.y)).rgb * (w0.x * w12.y)
           + texture(colortex6, tc12).rgb * (w12.x * w12.y)
           + texture(colortex6, vec2(tc3.x, tc12.y)).rgb * (w3.x * w12.y)
           + texture(colortex6, vec2(tc12.x, tc3.y)).rgb * (w12.x * w3.y);
    float ws = w12.x * w0.y + w0.x * w12.y + w12.x * w12.y + w3.x * w12.y + w12.x * w3.y;
    return max(r / ws, 0.0);
}

void main() {
    vec2 uv = texcoord;
    vec3 cur = texture(colortex0, uv).rgb;
    /* a single NaN or infinite pixel from any earlier pass would otherwise live on in the history and spread
       through the neighbourhood and the bloom (black squares); llvmpipe never shows it, real drivers can */
    if (any(isnan(cur)) || any(isinf(cur))) cur = vec3(0.0);
    #if AA_MODE != 2
        outColor = vec4(cur, 1.0);
        outHistory = vec4(compress(cur), 1.0);
    #else
    if (abs(texture(colortex7, uv).a - 0.25) < 0.05) {          /* talk bubbles and name plates stay crisp */
        outColor = vec4(cur, 1.0);
        outHistory = vec4(compress(cur), 1.0);
        return;
    }
    vec2 px = 1.0 / vec2(viewWidth, viewHeight);
    /* neighbourhood statistics (compressed YCoCg) */
    vec3 m1 = vec3(0.0), m2 = vec3(0.0);
    vec3 mn = vec3(1e9), mx = vec3(-1e9);
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec3 c = toYCoCg(compress(texture(colortex0, uv + vec2(x, y) * px).rgb));
        m1 += c; m2 += c * c;
        mn = min(mn, c); mx = max(mx, c);
    }
    m1 /= 9.0; m2 /= 9.0;
    vec3 sigma = sqrt(max(m2 - m1 * m1, 0.0));
    vec3 lo = max(mn, m1 - sigma * 1.25), hi = min(mx, m1 + sigma * 1.25);

    /* where was this pixel last frame */
    float depth = texture(depthtex0, uv).r;
    vec2 prevUv = uv;
    if (depth >= 0.56) {
        vec3 view = screenToView(uv, depth);
        vec3 player = viewToPlayer(view);
        if (depth >= 1.0) player = mat3(gbufferModelViewInverse) * normalize(view) * far;   /* sky: rotation only */
        vec3 prevPlayer = player + (depth >= 1.0 ? vec3(0.0) : cameraPosition - previousCameraPosition);
        vec4 prevClip = gbufferPreviousProjection * vec4((gbufferPreviousModelView * vec4(prevPlayer, 1.0)).xyz, 1.0);
        prevUv = prevClip.xy / prevClip.w * 0.5 + 0.5;
    }
    bool offscreen = any(lessThan(prevUv, vec2(0.0))) || any(greaterThan(prevUv, vec2(1.0)));

    vec3 c0 = toYCoCg(compress(cur));
    vec3 hist = toYCoCg(historyCatmull(prevUv));
    if (any(isnan(hist)) || any(isinf(hist))) hist = c0;
    /* clip the history toward the neighbourhood mean instead of clamping per channel: no colour shift */
    vec3 center = 0.5 * (hi + lo), ext = 0.5 * (hi - lo) + 1e-4;
    vec3 off = hist - center;
    vec3 ts = abs(off / ext);
    float t = max(ts.x, max(ts.y, ts.z));
    if (t > 1.0) hist = center + off / t;

    float motion = length((uv - prevUv) * vec2(viewWidth, viewHeight));
    float blend = mix(0.08, 0.30, saturate(motion * 0.25));
    if (offscreen) blend = 1.0;
    vec3 res = fromYCoCg(mix(hist, c0, blend));
    outHistory = vec4(max(res, 0.0), 1.0);
    outColor = vec4(expand(max(res, 0.0)), 1.0);
    #endif
}
#endif
