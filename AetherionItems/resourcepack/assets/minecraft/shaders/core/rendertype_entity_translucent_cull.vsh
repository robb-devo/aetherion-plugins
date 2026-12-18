#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in vec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler0;
uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform float GameTime;

uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec2 texCoord1;
out vec2 texCoord2;

// aetherion-cloth:begin
// The game's own shader plus cloth that waves (round islewalk, 2026-12-18). Written by
// AetherionItems/tools/cloth_props.py, which explains the data: a vertex is cloth only if a texel next to its UV
// point carries the point marker and the texel one diagonal step further out the params marker; every other vertex
// is drawn exactly as the game draws it. Plain ASCII on purpose (GLSL 1.50's source character set).
const float CLOTH_TAU = 6.28318531;

ivec4 cloth_texel(ivec2 p, ivec2 size) {
    return ivec4(texelFetch(Sampler0, clamp(p, ivec2(0), size - ivec2(1)), 0) * 255.0 + 0.5);
}

bool cloth_is_point(ivec4 t) {
    return t.a == 29 && (t.b >> 4) == ((t.r * 151 + t.g * 89 + (t.b & 15) * 43 + 53) & 15);
}

bool cloth_is_params(ivec4 t) {
    return t.a == 227 && t.g == 180 && t.r > 0;
}

// Radians of something that turns `cycles` times while GameTime runs once from 0 to 1 (1200 s).
float cloth_turn(float cycles) {
    return CLOTH_TAU * fract(GameTime * cycles);
}

// The offset along the cloth's normal (in amplitudes) and its slope along the cloth (per cloth length) at w
// (0 at the staff or rod, 1 at the far end), a (0..1 across the cloth).
vec2 cloth_wave(int mode, float w, float a, float seed) {
    if (mode == 0) {
        float p1 = cloth_turn(900.0) - CLOTH_TAU * 0.85 * w + seed + 0.55 * a;
        float p2 = cloth_turn(1392.0) - CLOTH_TAU * 1.6 * w + 2.0 * seed + 1.1 * a;
        float k = (0.78 + 0.22 * sin(cloth_turn(84.0) + 3.0 * seed)) * (1.0 + 0.18 * a);
        float e = w * (0.35 + 0.65 * w);
        float s = sin(p1) + 0.32 * sin(p2);
        float ds = -CLOTH_TAU * (0.85 * cos(p1) + 0.32 * 1.6 * cos(p2));
        return k * vec2(e * s, (0.35 + 1.3 * w) * s + e * ds);
    }
    if (mode == 1) {
        float ps = cloth_turn(240.0) + seed;
        float pr = cloth_turn(540.0) - CLOTH_TAU * 0.6 * w + 2.0 * seed + 0.3 * a;
        float b = 0.6 + 0.4 * sin(ps) + 0.2 * w * sin(pr);
        return vec2(w * b, b + w * (0.2 * sin(pr) - 0.2 * w * CLOTH_TAU * 0.6 * cos(pr)));
    }
    if (mode == 2) {
        float ps = cloth_turn(300.0) + seed;
        float pr = cloth_turn(660.0) - CLOTH_TAU * 0.7 * w + 2.0 * seed + 0.4 * a;
        float b = 0.5 + 0.3 * sin(ps) + 0.2 * w * sin(pr);
        return vec2(w * b, b + w * (0.2 * sin(pr) - 0.2 * w * CLOTH_TAU * 0.7 * cos(pr)));
    }
    float p1 = cloth_turn(1320.0) - CLOTH_TAU * 0.5 * w + seed;
    float p2 = cloth_turn(2076.0) - CLOTH_TAU * 0.9 * w + 2.0 * seed + 0.7 * a;
    float s = sin(p1) + 0.35 * sin(p2);
    return vec2(w * s, s - w * CLOTH_TAU * (0.5 * cos(p1) + 0.35 * 0.9 * cos(p2)));
}

void cloth_move(inout vec3 pos, inout vec3 normal) {
    ivec2 size = textureSize(Sampler0, 0);
    vec2 tc = UV0 * vec2(size);
    ivec2 lo = ivec2(floor(tc - 0.5));
    ivec2 hi = ivec2(floor(tc + 0.5));
    for (int i = 0; i < 4; i++) {
        ivec2 d = ivec2(i < 2 ? -1 : 1, (i & 1) == 0 ? -1 : 1);
        ivec2 at = ivec2(d.x < 0 ? lo.x : hi.x, d.y < 0 ? lo.y : hi.y);
        ivec4 t = cloth_texel(at, size);
        if (cloth_is_point(t)) {
            ivec4 s = cloth_texel(at + d, size);
            float nl = length(normal);
            if (!cloth_is_params(s) || nl < 0.5) {
                return;
            }
            int f = t.b & 15;
            float side = (f & 1) != 0 ? -1.0 : 1.0;
            int mode = (f >> 1) & 3;
            vec3 n = normal / nl;
            vec3 nc = n * side;
            float yaw = dot(nc.xz, nc.xz) > 0.0001 ? atan(nc.z, nc.x) : 0.0;
            float seed = 3.0 * yaw + CLOTH_TAU * float(s.b & 15) / 16.0;
            vec2 wave = cloth_wave(mode, float(t.r) / 255.0, float(t.g) / 255.0, seed);
            float amp = float(s.r) / 512.0;
            float len = float((s.b >> 4) + 1) / 4.0;
            pos += nc * (amp * wave.x);
            vec3 along = vec3(0.0, -1.0, 0.0);
            if (mode == 0) {
                vec3 c = cross(vec3(0.0, 1.0, 0.0), nc);
                float cl = length(c);
                along = cl > 0.001 ? c / cl * ((f & 8) != 0 ? -1.0 : 1.0) : vec3(0.0);
            }
            along -= dot(along, n) * n;
            normal = normalize(n - side * (amp * wave.y / len) * along);
            return;
        }
    }
}
// aetherion-cloth:end

void main() {
    vec3 pos = Position;
    vec3 normal = Normal;
    cloth_move(pos, normal);
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    vertexDistance = fog_distance(pos, FogShape);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, normal, Color) * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
    texCoord1 = UV1;
    texCoord2 = UV2;
}
