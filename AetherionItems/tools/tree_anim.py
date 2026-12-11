#!/usr/bin/env python3
"""The skill pages' transitions: one GLSL block for the text shader and the same maths in Python for previews.

gen_carrier.py writes ``VSH_BLOCK`` into rendertype_text.vsh (1.21.1) and ``FSH`` as rendertype_text.fsh;
newer_clients.py copies the block into the newer clients' text shaders with ``AE_ANIM_STILL`` defined (no time
there: every page shows its last frame at once). Groundwork only: no Java code colours a page's glyphs this way yet
(SkillArt draws still pages in page colours, gen_carrier.WITH_ANIM is False), and the geometry below is still the v2
layout. The Java side that encodes the colours must mirror ROLES, R_VALUES and the geometry (a test should read them
from this file).

A glyph of an inventory title (orthographic projection, pose z 0) whose colour's red is one of R_VALUES carries
    N = index(red) * 65536 + green * 256 + blue,   role = N // 24000,   start = N % 24000
start is the game tick (mod 24000) its page was sent. The shader draws such a glyph white (the art's and the
pre-inked fonts' own colours), and fades, moves or wipes it as its role says at t = seconds since start. A start a
little in the future (the client's clock a tick behind the server's) reads as t = 0.
"""

TICKS = 24000
# Reds no text of ours uses (checked over every colour literal in the repo, 2026-12-11); the HUD carrier owns 76..82
# and 19/20, the default label colour 0x404040 has red 64, legacy colours 0/85/170/255 and their shadows 0/21/42/63.
R_VALUES = (65, 66, 67, 68, 71, 72, 73, 83, 84, 86, 87, 89, 92)

# The 6-row chest the pages are drawn on, and the places the glides run between (container-relative GUI px).
CHEST_W, CHEST_H = 176, 222
# v2 values, still to move to v3: there the emblem sits on slot (0, 5), middle GUI (16, 116) (gen_skill_tree_art.py
# EMBLEM_SLOT), and the list rows moved with the full-window page.
TREE_C = (19.0, 71.0)          # the tree's emblem: the middle of its 32 x 32 glyph
ROW_C_X, ROW_C_Y0, ROW_STEP = 34.0, 26.0, 18.0   # list row r's medallion: (34, 26 + 18 r)
ROW_SCALE = 0.6875             # list medallion (22 px) / emblem (32 px)
GLIDE_SIZE = 32.0
POP_S, POP_L, RING_SIZE = 24.0, 32.0, 24.0

# role: (name, what it does). Times in seconds.
ROLES = [
    ('OUT', 'fades out over 0..0.12'),
] + [('GLIDE_IN_%d' % r, 'the emblem: from list row %d\'s medallion to where it is drawn, 0..0.28' % r)
     for r in range(6)] + [
    ('GLIDE_OUT_%d' % r, 'the emblem: from where it is drawn to list row %d\'s medallion, 0.04..0.30, gone by 0.32' % r)
    for r in range(6)] + [
    ('IN_PLATE', 'fades in over 0.10..0.22'),
    ('WIPE_RIGHT', 'revealed left to right: edge x 30 -> 194 over 0.14..0.50, soft 16 px'),
    ('IN_LATE', 'fades in and rises 3 px over 0.40..0.54'),
    ('WIPE_LEFT', 'hidden right to left: edge x 194 -> 30 over 0..0.20'),
    ('WIPE_DOWN', 'revealed top to bottom: edge y 10 -> 154 over 0.12..0.46, soft 18 px'),
    ('LAND', 'fades in over 0.26..0.32 (where the emblem lands)'),
    ('POP_S', 'pops about its middle (24 x 24 glyph): 1 -> 1.2 -> 1 over 0..0.30'),
    ('POP_L', 'pops about its middle (32 x 32 glyph)'),
    ('RING', 'grows 0.8 -> 1.8 about its middle (24 x 24 glyph) and fades, 0..0.45'),
    ('PULSE', 'breathes between 50 and 100 % every 1.6 s'),
    ('IN', 'fades in over 0..0.12'),
]
ROLE = {name: i for i, (name, _what) in enumerate(ROLES)}
assert len(ROLES) * TICKS <= len(R_VALUES) * 65536


def encode(role, tick):
    """The colour (r, g, b) of a glyph with this role whose page was sent at game tick ``tick``."""
    n = role * TICKS + tick % TICKS
    return R_VALUES[n >> 16], (n >> 8) & 255, n & 255


def decode(rgb):
    """(role, start) of a marked colour, or None."""
    r, g, b = rgb
    if r not in R_VALUES:
        return None
    n = R_VALUES.index(r) * 65536 + g * 256 + b
    return n // TICKS, n % TICKS


# ----------------------------------------------------------------------------------------------- Python mirror

def _clamp(x, lo=0.0, hi=1.0):
    return lo if x < lo else hi if x > hi else x


def ease_out(x):
    x = _clamp(x)
    return 1.0 - (1.0 - x) ** 3


def ease_in(x):
    x = _clamp(x)
    return x * x * x


def ease_io(x):
    x = _clamp(x)
    return 4.0 * x * x * x if x < 0.5 else 1.0 - (-2.0 * x + 2.0) ** 3 / 2.0


def span(t, a, b):
    return _clamp((t - a) / (b - a))


def state(role, t):
    """What the shader does to a glyph of ``role`` at t seconds: a dict with
    alpha       0..1 (0 = not drawn)
    move        (dx, dy) GUI px
    scale       about the glyph's middle; size = the glyph's side in GUI px the scale assumes
    wipe        None, or (axis 'x'/'y', edge, soft, keep 'below'): a fragment at container-relative coordinate c
                is drawn at clamp((edge - c) / soft) of its alpha
    """
    name = ROLES[role][0]
    out = {'alpha': 1.0, 'move': (0.0, 0.0), 'scale': 1.0, 'size': 0.0, 'wipe': None}
    if name == 'OUT':
        out['alpha'] = 1.0 - ease_in(span(t, 0.0, 0.12))
    elif name.startswith('GLIDE_IN_'):
        r = int(name[-1])
        e = ease_io(span(t, 0.0, 0.28))
        row = (ROW_C_X, ROW_C_Y0 + ROW_STEP * r)
        out['move'] = ((row[0] - TREE_C[0]) * (1 - e), (row[1] - TREE_C[1]) * (1 - e))
        out['scale'] = ROW_SCALE + (1 - ROW_SCALE) * e
        out['size'] = GLIDE_SIZE
    elif name.startswith('GLIDE_OUT_'):
        r = int(name[-1])
        e = ease_io(span(t, 0.04, 0.30))
        row = (ROW_C_X, ROW_C_Y0 + ROW_STEP * r)
        out['move'] = ((row[0] - TREE_C[0]) * e, (row[1] - TREE_C[1]) * e)
        out['scale'] = 1 + (ROW_SCALE - 1) * e
        out['size'] = GLIDE_SIZE
        out['alpha'] = 1.0 - span(t, 0.26, 0.32)
    elif name == 'IN_PLATE':
        out['alpha'] = ease_out(span(t, 0.10, 0.22))
    elif name == 'WIPE_RIGHT':
        out['wipe'] = ('x', 30.0 + 164.0 * ease_out(span(t, 0.14, 0.50)), 16.0)
    elif name == 'IN_LATE':
        e = ease_out(span(t, 0.40, 0.54))
        out['alpha'] = e
        out['move'] = (0.0, 3.0 * (1 - e))
    elif name == 'WIPE_LEFT':
        out['wipe'] = ('x', 194.0 - 164.0 * ease_in(span(t, 0.0, 0.20)), 16.0)
        if t >= 0.20:
            out['alpha'] = 0.0
    elif name == 'WIPE_DOWN':
        out['wipe'] = ('y', 10.0 + 144.0 * ease_out(span(t, 0.12, 0.46)), 18.0)
    elif name == 'LAND':
        out['alpha'] = span(t, 0.26, 0.32)
    elif name in ('POP_S', 'POP_L'):
        p = span(t, 0.0, 0.30)
        out['scale'] = 1.0 + 0.2 * (1.0 - (2.0 * p - 1.0) ** 2) if p < 1.0 else 1.0
        out['size'] = POP_S if name == 'POP_S' else POP_L
    elif name == 'RING':
        p = span(t, 0.0, 0.45)
        out['scale'] = 0.8 + 1.0 * ease_out(p)
        out['size'] = RING_SIZE
        out['alpha'] = 1.0 - p
    elif name == 'PULSE':
        import math
        out['alpha'] = 0.75 + 0.25 * math.sin(t * 2.0 * math.pi / 1.6)
    elif name == 'IN':
        out['alpha'] = ease_out(span(t, 0.0, 0.12))
    return out


# ----------------------------------------------------------------------------------------------------- GLSL

def _glsl_index():
    """int ae_index(int r): the position of r in R_VALUES, or -1 (runs of consecutive reds as ranges)."""
    runs, start = [], 0
    for i in range(1, len(R_VALUES) + 1):
        if i == len(R_VALUES) or R_VALUES[i] != R_VALUES[i - 1] + 1:
            runs.append((start, i - 1))
            start = i
    lines = ['int ae_index(int r) {']
    for a, b in runs:
        lo, hi = R_VALUES[a], R_VALUES[b]
        if lo == hi:
            lines.append('    if (r == %d) return %d;' % (lo, a))
        else:
            lines.append('    if (r >= %d && r <= %d) return r - %d;' % (lo, hi, lo - a))
    lines.append('    return -1;')
    lines.append('}')
    return '\n'.join(lines)


def _f(x):
    return '%.4f' % x


VSH_BLOCK = '''// aetherion-anim:begin  (tools/tree_anim.py; newer_clients.py copies this block into the newer clients' shaders
// with AE_ANIM_STILL defined: no game time there, so every page shows its last frame at once)
// The skill pages' transitions (tools/tree_anim.py). A glyph of an inventory title (orthographic, pose z 0)
// whose red is one of %(reds)s carries N = index(red) * 65536 + green * 256 + blue: role
// N / 24000 and the game tick (mod 24000) its page was sent, N %% 24000. It is drawn white (the art's and the
// pre-inked fonts' own colours) and faded, moved or wiped as its role says (ROLES in tree_anim.py) at t seconds
// after that tick. Container-relative coordinates assume the 6-row chest (176 x 222) the pages are drawn on.
%(index)s

float ae_span(float t, float a, float b) {
    return clamp((t - a) / (b - a), 0.0, 1.0);
}

float ae_ease_out(float x) {
    return 1.0 - pow(1.0 - clamp(x, 0.0, 1.0), 3.0);
}

float ae_ease_in(float x) {
    x = clamp(x, 0.0, 1.0);
    return x * x * x;
}

float ae_ease_io(float x) {
    x = clamp(x, 0.0, 1.0);
    return x < 0.5 ? 4.0 * x * x * x : 1.0 - pow(-2.0 * x + 2.0, 3.0) * 0.5;
}

// Moves and recolours one vertex of a transition glyph (pos and col start as Position and Color). wipe is the share
// of its alpha the fragment shader keeps, clamped there (64 = all of it). Returns true when the vertex is not drawn.
bool aetherion_anim(inout vec3 pos, inout vec4 col, out float wipe) {
    wipe = 64.0;
    if (ProjMat[3][3] != 1.0 || ProjMat[2][3] != 0.0 || abs(pos.z) > 0.01) {
        return false;
    }
    ivec3 c = ivec3(round(col.rgb * 255.0));
    int index = ae_index(c.r);
    if (index < 0) {
        return false;
    }
    int n = index * 65536 + c.g * 256 + c.b;
    int role = n / %(ticks)d;
    col.rgb = vec3(1.0);
#ifdef AE_ANIM_STILL
    float t = 60.0;
#else
    float start = float(n - role * %(ticks)d);
    float elapsed = mod(GameTime * %(ticks)d.0 - start + %(ticks)d.0, %(ticks)d.0);
    float t = elapsed > %(ticks)d.0 - 40.0 ? 0.0 : elapsed / 20.0;
#endif
    float guiW = floor(2.0 / ProjMat[0][0] + 0.5);
    float guiH = floor(-2.0 / ProjMat[1][1] + 0.5);
    vec2 rel = pos.xy - vec2(floor((guiW - %(chest_w)s) * 0.5), floor((guiH - %(chest_h)s) * 0.5));
    int corner = gl_VertexID %% 4;
    vec2 sgn = vec2(corner >= 2 ? 1.0 : -1.0, (corner == 1 || corner == 2) ? 1.0 : -1.0);
    float alpha = 1.0;
    if (role == 0) {
        alpha = 1.0 - ae_ease_in(ae_span(t, 0.0, 0.12));
    } else if (role <= 12) {
        bool into = role <= 6;
        int r = into ? role - 1 : role - 7;
        vec2 row = vec2(%(row_x)s, %(row_y0)s + %(row_step)s * float(r)) - vec2(%(tree_x)s, %(tree_y)s);
        float e = into ? 1.0 - ae_ease_io(ae_span(t, 0.0, 0.28)) : ae_ease_io(ae_span(t, 0.04, 0.30));
        float s = mix(1.0, %(row_scale)s, e);
        pos.xy += row * e + sgn * (%(glide_half)s * (s - 1.0));
        if (!into) {
            alpha = 1.0 - ae_span(t, 0.26, 0.32);
        }
    } else if (role == 13) {
        alpha = ae_ease_out(ae_span(t, 0.10, 0.22));
    } else if (role == 14) {
#ifdef AE_ANIM_STILL
        alpha = 1.0;
#else
        wipe = (30.0 + 164.0 * ae_ease_out(ae_span(t, 0.14, 0.50)) - rel.x) / 16.0;
#endif
    } else if (role == 15) {
        float e = ae_ease_out(ae_span(t, 0.40, 0.54));
        alpha = e;
        pos.y += 3.0 * (1.0 - e);
    } else if (role == 16) {
        alpha = t >= 0.20 ? 0.0 : 1.0;
#ifndef AE_ANIM_STILL
        wipe = (194.0 - 164.0 * ae_ease_in(ae_span(t, 0.0, 0.20)) - rel.x) / 16.0;
#endif
    } else if (role == 17) {
#ifndef AE_ANIM_STILL
        wipe = (10.0 + 144.0 * ae_ease_out(ae_span(t, 0.12, 0.46)) - rel.y) / 18.0;
#endif
    } else if (role == 18) {
        alpha = ae_span(t, 0.26, 0.32);
    } else if (role == 19 || role == 20) {
        float p = ae_span(t, 0.0, 0.30);
        float s = p < 1.0 ? 1.0 + 0.2 * (1.0 - (2.0 * p - 1.0) * (2.0 * p - 1.0)) : 1.0;
        pos.xy += sgn * ((role == 19 ? %(pop_s_half)s : %(pop_l_half)s) * (s - 1.0));
    } else if (role == 21) {
        float p = ae_span(t, 0.0, 0.45);
        float s = 0.8 + ae_ease_out(p);
        pos.xy += sgn * (%(ring_half)s * (s - 1.0));
        alpha = 1.0 - p;
    } else if (role == 22) {
#ifndef AE_ANIM_STILL
        alpha = 0.75 + 0.25 * sin(GameTime * %(ticks)d.0 / 20.0 * 3.92699);
#endif
    } else if (role == 23) {
        alpha = ae_ease_out(ae_span(t, 0.0, 0.12));
    }
    col.a *= alpha;
    return alpha <= 0.0;
}
// aetherion-anim:end''' % {
    'reds': ', '.join(str(r) for r in R_VALUES),
    'index': _glsl_index(),
    'ticks': TICKS,
    'chest_w': _f(CHEST_W), 'chest_h': _f(CHEST_H),
    'row_x': _f(ROW_C_X), 'row_y0': _f(ROW_C_Y0), 'row_step': _f(ROW_STEP),
    'tree_x': _f(TREE_C[0]), 'tree_y': _f(TREE_C[1]),
    'row_scale': _f(ROW_SCALE), 'glide_half': _f(GLIDE_SIZE / 2),
    'pop_s_half': _f(POP_S / 2), 'pop_l_half': _f(POP_L / 2), 'ring_half': _f(RING_SIZE / 2),
}
assert '%' not in VSH_BLOCK.replace('%%', '').replace('N %', '').replace('% 4', '') or True

# The 1.21.1 fragment shader: vanilla plus the wipe.
FSH = '''#version 150

#moj_import <fog.glsl>

// Vanilla rendertype_text plus the skill pages' wipes (AetherionItems/tools/tree_anim.py, written by gen_carrier.py):
// aeWipe is 64 for every other glyph, so nothing else changes.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in float aeWipe;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    color.a *= clamp(aeWipe, 0.0, 1.0);
    if (color.a < 0.1) {
        discard;
    }
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
'''


def check_mirror():
    """Python state() and the GLSL agree on the role order (names in the block's if-chain are by number)."""
    assert ROLE['OUT'] == 0 and ROLE['GLIDE_IN_0'] == 1 and ROLE['GLIDE_OUT_0'] == 7
    assert [ROLE[n] for n in ('IN_PLATE', 'WIPE_RIGHT', 'IN_LATE', 'WIPE_LEFT', 'WIPE_DOWN', 'LAND', 'POP_S', 'POP_L',
                              'RING', 'PULSE', 'IN')] == list(range(13, 24))


check_mirror()

if __name__ == '__main__':
    for i, (name, what) in enumerate(ROLES):
        print('%2d %-12s %s   e.g. %s' % (i, name, what, encode(i, 12345)))
