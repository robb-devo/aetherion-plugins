#!/usr/bin/env python3
"""The skill pages' transitions: one GLSL block for the text shader and the same maths in Python for previews.

gen_carrier.py writes ``VSH_BLOCK`` into rendertype_text.vsh (1.21.1) and ``FSH`` as rendertype_text.fsh;
newer_clients.py copies the block into the newer clients' text shaders with ``AE_ANIM_STILL`` defined (no time
there: every page shows its last frame at once). gen_skill_tree_art.py writes ``art_json()`` into skilltree-art.json,
which is where de.aetherion.items.skill.tree.SkillArt reads the reds, the roles and the tints from: the numbers live
here and nowhere else.

A glyph of an inventory title (orthographic projection, pose z 0) whose colour's red is one of R_VALUES carries
    N = index(red) * 65536 + green * 256 + blue,   role = N // 24000,   start = N % 24000
start is the game tick (mod 24000) its page was sent. The shader fades, moves or wipes such a glyph as its role says
at t = seconds since start. A start a little in the future (the client's clock a tick behind the server's) reads as
t = 0. Roles 0..55 are a motion and a tint (role = motion * 8 + tint): the glyph is drawn in that page colour
(gen_skill_tree_art.TEXT_COLOURS, tint 0 = white, the art's own colours), so text moves like art. The roles after
them are art only.

The motions (seconds):
    OUT          fades out, 0 .. 0.12                         the page that is left
    IN           fades in, 0.02 .. 0.16
    IN_LATE      fades in and settles 2 px, 0.34 .. 0.50      a tree's words, after its lanes
    WIPE_RIGHT   revealed left to right, 0.16 .. 0.52         a tree grows out of its emblem
    WIPE_LEFT    hidden right to left, 0 .. 0.13              a tree folds back
    WIPE_DOWN    revealed top to bottom, 0.11 .. 0.40         the list's lines
    PULSE        comes in over 0.46 .. 0.62, then breathes     what can be learned now (a page that only
                 every 1.5 s                                  redraws gives it a start a second ago)
    FROM_ROW_r   starts at list row r's seal and glides to where it is drawn, 0 .. 0.26 (a tree's emblem item)
    FROM_EMBLEM_r starts at the emblem and glides to where it is drawn, 0.02 .. 0.26 (a list row's item)
    BLOOM        grows 0.6 -> 1 about its middle and fades in, 0.10 .. 0.26 (the emblem's seal, 40 px cell)
    POP_S, POP_L 1 -> 1.18 -> 1 about its middle, 0 .. 0.28 (a learned node's seal 32 px, the emblem's 40 px)
    RING_S, RING_L grows 1 -> 1.7 about its middle and fades, 0 .. 0.50 (the amber ring flying off a learned node)
"""
import math

import gen_skill_tree_art as art
import journal_anim

TICKS = 24000
# Reds no text drawn at pose z 0 uses: not our menus' titles and captions (every colour literal in the repo, scanned
# 2026-12-11), not the game's own screens (labels 64, enchanting 104, greys 85/112/128/139/160/170/198/224), not a
# legacy colour (0/85/170/255) or any colour's shadow (0..63). The HUD carrier owns 76..82 and 19/20.
R_VALUES = (65, 66, 67, 68, 71, 73, 83, 86, 87, 89, 93, 99, 101, 102, 103, 105, 113, 114, 115, 116, 117, 119, 121,
            131, 135, 136, 137)

MOTIONS = ('OUT', 'IN', 'IN_LATE', 'WIPE_RIGHT', 'WIPE_LEFT', 'WIPE_DOWN', 'PULSE')
TINTS = tuple(art.TEXT_COLOURS)            # tint number = position; 0 = 'art' = white
TINT_SLOTS = 8
ROWS = len(art.LIST_ROWS)
FROM_ROW = len(MOTIONS) * TINT_SLOTS       # + list row
FROM_EMBLEM = FROM_ROW + ROWS              # + list row
BLOOM = FROM_EMBLEM + ROWS
POP_S, POP_L, RING_S, RING_L = BLOOM + 1, BLOOM + 2, BLOOM + 3, BLOOM + 4
ROLE_COUNT = RING_L + 1
assert len(TINTS) <= TINT_SLOTS
assert ROLE_COUNT * TICKS <= len(R_VALUES) * 65536, (ROLE_COUNT, len(R_VALUES))

# The 6-row chest the pages are drawn on, and the places the glides run between (container-relative GUI px).
CHEST_W, CHEST_H = 176, 222
EMBLEM_Y = float(art.emblem_xy()[1])
ROW_YS = tuple(float(y) for y in art.list_ys())
WIPE_X = (26.0, 200.0, 18.0)               # a tree's reveal: the edge runs from, to; how soft it is
WIPE_Y = (30.0, 236.0, 20.0)               # the list's
PULSE_SECONDS = 1.5                        # 24000 ticks are a whole number of breaths


def role_of(motion, tint='art'):
    return MOTIONS.index(motion) * TINT_SLOTS + TINTS.index(tint)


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
    role = n // TICKS
    return (role, n % TICKS) if role < ROLE_COUNT else None


def art_json():
    """What SkillArt needs to colour a moving glyph, and what de.aetherion.core.api.PageMotion needs to let the
    Journal's own lines fade in: ``tint_colours`` are the tints as the Journal writes them (JournalPage.Ink), not
    the skill pages' nudged page colours."""
    return {
        'ticks': TICKS, 'reds': list(R_VALUES), 'tint_slots': TINT_SLOTS, 'tints': list(TINTS),
        'tint_colours': {name: '#%02x%02x%02x' % tuple(art.TEXT_COLOURS[name]) for name in TINTS},
        'motions': {name.lower(): i for i, name in enumerate(MOTIONS)},
        'from_row': FROM_ROW, 'from_emblem': FROM_EMBLEM, 'bloom': BLOOM,
        'pop_s': POP_S, 'pop_l': POP_L, 'ring_s': RING_S, 'ring_l': RING_L,
    }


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
    tint        index into TINTS (0 = the glyph's own colours)
    alpha       0..1 (0 = not drawn)
    move        (dx, dy) GUI px
    scale       about the glyph's middle
    wipe        None, or (axis 'x'/'y', edge, soft): a fragment at container-relative coordinate c is drawn at
                clamp((edge - c) / soft) of its alpha
    """
    out = {'tint': 0, 'alpha': 1.0, 'move': (0.0, 0.0), 'scale': 1.0, 'wipe': None}
    if role < FROM_ROW:
        motion = MOTIONS[role // TINT_SLOTS]
        out['tint'] = min(role % TINT_SLOTS, len(TINTS) - 1)
        if motion == 'OUT':
            out['alpha'] = 1.0 - ease_in(span(t, 0.0, 0.12))
        elif motion == 'IN':
            out['alpha'] = ease_out(span(t, 0.02, 0.16))
        elif motion == 'IN_LATE':
            e = ease_out(span(t, 0.34, 0.50))
            out['alpha'] = e
            out['move'] = (0.0, 2.0 * (1 - e))
        elif motion == 'WIPE_RIGHT':
            out['wipe'] = ('x', WIPE_X[0] + (WIPE_X[1] - WIPE_X[0]) * ease_io(span(t, 0.16, 0.52)), WIPE_X[2])
        elif motion == 'WIPE_LEFT':
            out['wipe'] = ('x', WIPE_X[1] - (WIPE_X[1] - WIPE_X[0]) * ease_in(span(t, 0.0, 0.13)), WIPE_X[2])
            if t >= 0.13:
                out['alpha'] = 0.0
        elif motion == 'WIPE_DOWN':
            out['wipe'] = ('y', WIPE_Y[0] + (WIPE_Y[1] - WIPE_Y[0]) * ease_out(span(t, 0.11, 0.40)), WIPE_Y[2])
        elif motion == 'PULSE':
            out['alpha'] = (0.72 + 0.28 * math.sin(t * 2.0 * math.pi / PULSE_SECONDS)) * span(t, 0.46, 0.62)
    elif role < FROM_EMBLEM:
        e = 1.0 - ease_io(span(t, 0.0, 0.26))
        out['move'] = (0.0, (ROW_YS[role - FROM_ROW] - EMBLEM_Y) * e)
    elif role < BLOOM:
        e = 1.0 - ease_io(span(t, 0.02, 0.26))
        out['move'] = (0.0, (EMBLEM_Y - ROW_YS[role - FROM_EMBLEM]) * e)
    elif role == BLOOM:
        e = ease_out(span(t, 0.10, 0.26))
        out['alpha'] = e
        out['scale'] = 0.6 + 0.4 * e
    elif role in (POP_S, POP_L):
        p = span(t, 0.0, 0.28)
        out['scale'] = 1.0 + 0.18 * (1.0 - (2.0 * p - 1.0) ** 2) if p < 1.0 else 1.0
    elif role in (RING_S, RING_L):
        p = span(t, 0.0, 0.50)
        out['scale'] = 1.0 + 0.7 * ease_out(p)
        out['alpha'] = 1.0 - p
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


def _tints():
    return ',\n    '.join('vec3(%.4f, %.4f, %.4f)' % tuple(v / 255.0 for v in art.TEXT_COLOURS[name]) for name in TINTS)


VSH_BLOCK = '''// aetherion-anim:begin  (tools/tree_anim.py; newer_clients.py copies this block into the newer clients' shaders
// with AE_ANIM_STILL defined: no game time there, so every page shows its last frame at once)
// The skill pages' transitions. A glyph of an inventory title (orthographic, pose z 0) whose red is one of
// %(reds)s
// carries N = index(red) * 65536 + green * 256 + blue: role N / %(ticks)d and the game tick (mod %(ticks)d) its page was
// sent, N %% %(ticks)d. It is faded, moved or wiped as its role says (tree_anim.py) at t seconds after that tick.
// Roles below %(from_row)d are a motion and a tint (role = motion * %(slots)d + tint): the glyph is drawn in that page colour.
// Container-relative coordinates assume the 6-row chest (176 x 222) the pages are drawn on.
// A glyph whose red is none of these is handed to the Journal's function (tools/journal_anim.py), which follows.
%(journal)s
%(index)s

const vec3 AE_TINT[%(tint_n)d] = vec3[](
    %(tints)s
);
const float AE_ROW[%(rows)d] = float[](%(row_ys)s);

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
// On 1.21.1 the glyph is lifted like the pages' still glyphs (aetherion-pages), over vanilla's "Inventory" label.
bool aetherion_anim(inout vec3 pos, inout vec4 col, out float wipe) {
    wipe = 64.0;
    if (ProjMat[3][3] != 1.0 || ProjMat[2][3] != 0.0 || abs(pos.z) > 0.01) {
        return false;
    }
    ivec3 c = ivec3(round(col.rgb * 255.0));
    int index = ae_index(c.r);
    if (index < 0) {
        return aetherion_journal(pos, col, wipe);
    }
    int n = index * 65536 + c.g * 256 + c.b;
    int role = n / %(ticks)d;
    if (role >= %(role_count)d) {
        return false;
    }
#ifdef AE_ANIM_STILL
    float t = 60.0;
#else
    float start = float(n - role * %(ticks)d);
    float elapsed = mod(GameTime * %(ticks)d.0 - start + %(ticks)d.0, %(ticks)d.0);
    float t = elapsed > %(ticks)d.0 - 40.0 ? 0.0 : elapsed / 20.0;
    pos.z += 1.0;
#endif
    float guiW = floor(2.0 / ProjMat[0][0] + 0.5);
    float guiH = floor(-2.0 / ProjMat[1][1] + 0.5);
    vec2 rel = pos.xy - vec2(floor((guiW - %(chest_w)s) * 0.5), floor((guiH - %(chest_h)s) * 0.5));
    int corner = gl_VertexID %% 4;
    vec2 sgn = vec2(corner >= 2 ? 1.0 : -1.0, (corner == 1 || corner == 2) ? 1.0 : -1.0);
    float alpha = 1.0;
    if (role < %(from_row)d) {
        int motion = role / %(slots)d;
        col.rgb = AE_TINT[min(role - motion * %(slots)d, %(tint_n)d - 1)];
        if (motion == 0) {
            alpha = 1.0 - ae_ease_in(ae_span(t, 0.0, 0.12));
        } else if (motion == 1) {
            alpha = ae_ease_out(ae_span(t, 0.02, 0.16));
        } else if (motion == 2) {
            float e = ae_ease_out(ae_span(t, 0.34, 0.50));
            alpha = e;
            pos.y += 2.0 * (1.0 - e);
        } else if (motion == 3) {
#ifndef AE_ANIM_STILL
            wipe = (%(wx0)s + %(wxd)s * ae_ease_io(ae_span(t, 0.16, 0.52)) - rel.x) / %(wxs)s;
#endif
        } else if (motion == 4) {
            alpha = t >= 0.13 ? 0.0 : 1.0;
#ifndef AE_ANIM_STILL
            wipe = (%(wx1)s - %(wxd)s * ae_ease_in(ae_span(t, 0.0, 0.13)) - rel.x) / %(wxs)s;
#endif
        } else if (motion == 5) {
#ifndef AE_ANIM_STILL
            wipe = (%(wy0)s + %(wyd)s * ae_ease_out(ae_span(t, 0.11, 0.40)) - rel.y) / %(wys)s;
#endif
        } else if (motion == 6) {
#ifndef AE_ANIM_STILL
            alpha = (0.72 + 0.28 * sin(GameTime * %(ticks)d.0 / 20.0 * %(pulse)s)) * ae_span(t, 0.46, 0.62);
#endif
        }
    } else {
        col.rgb = vec3(1.0);
        if (role < %(from_emblem)d) {
            pos.y += (AE_ROW[role - %(from_row)d] - %(emblem_y)s) * (1.0 - ae_ease_io(ae_span(t, 0.0, 0.26)));
        } else if (role < %(bloom)d) {
            pos.y += (%(emblem_y)s - AE_ROW[role - %(from_emblem)d]) * (1.0 - ae_ease_io(ae_span(t, 0.02, 0.26)));
        } else if (role == %(bloom)d) {
            float e = ae_ease_out(ae_span(t, 0.10, 0.26));
            alpha = e;
            pos.xy += sgn * (%(half_l)s * (0.4 * e - 0.4));
        } else if (role == %(pop_s)d || role == %(pop_l)d) {
            float p = ae_span(t, 0.0, 0.28);
            float s = p < 1.0 ? 0.18 * (1.0 - (2.0 * p - 1.0) * (2.0 * p - 1.0)) : 0.0;
            pos.xy += sgn * ((role == %(pop_s)d ? %(half_s)s : %(half_l)s) * s);
        } else {
            float p = ae_span(t, 0.0, 0.50);
            pos.xy += sgn * ((role == %(ring_s)d ? %(half_s)s : %(half_l)s) * 0.7 * ae_ease_out(p));
            alpha = 1.0 - p;
        }
    }
    col.a *= alpha;
    return alpha <= 0.0;
}
// aetherion-anim:end''' % {
    'reds': ', '.join(str(r) for r in R_VALUES),
    'index': _glsl_index(), 'journal': journal_anim.VSH_BLOCK,
    'ticks': TICKS, 'slots': TINT_SLOTS, 'tint_n': len(TINTS), 'tints': _tints(),
    'rows': ROWS, 'row_ys': ', '.join(_f(y) for y in ROW_YS), 'emblem_y': _f(EMBLEM_Y),
    'role_count': ROLE_COUNT, 'from_row': FROM_ROW, 'from_emblem': FROM_EMBLEM, 'bloom': BLOOM,
    'pop_s': POP_S, 'pop_l': POP_L, 'ring_s': RING_S,
    'chest_w': _f(CHEST_W), 'chest_h': _f(CHEST_H),
    'wx0': _f(WIPE_X[0]), 'wx1': _f(WIPE_X[1]), 'wxd': _f(WIPE_X[1] - WIPE_X[0]), 'wxs': _f(WIPE_X[2]),
    'wy0': _f(WIPE_Y[0]), 'wyd': _f(WIPE_Y[1] - WIPE_Y[0]), 'wys': _f(WIPE_Y[2]),
    'pulse': _f(2.0 * math.pi / PULSE_SECONDS),
    'half_s': _f(art.NODE_CELL / 2.0), 'half_l': _f(art.EMBLEM_CELL / 2.0),
}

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

if __name__ == '__main__':
    print('%d roles, %d reds' % (ROLE_COUNT, len(R_VALUES)))
    for i, name in enumerate(MOTIONS):
        print('%2d..%2d %-12s e.g. %s' % (i * TINT_SLOTS, i * TINT_SLOTS + len(TINTS) - 1, name,
                                         encode(i * TINT_SLOTS, 12345)))
    for name, role in (('FROM_ROW', FROM_ROW), ('FROM_EMBLEM', FROM_EMBLEM), ('BLOOM', BLOOM), ('POP_S', POP_S),
                       ('POP_L', POP_L), ('RING_S', RING_S), ('RING_L', RING_L)):
        print('%2d     %-12s e.g. %s' % (role, name, encode(role, 12345)))
