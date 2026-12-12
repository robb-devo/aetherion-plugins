#!/usr/bin/env python3
"""The Journal's page motion: one GLSL function for the text shader and the same maths in Python for previews.

The skill pages' transitions live in tree_anim.py; this is the same idea for the book itself (the chapter spreads and
every sub-page of the kit) with its own marker reds, so neither table can disturb the other. tree_anim.VSH_BLOCK
carries ``VSH_BLOCK`` of this file inside its aetherion-anim block (so newer_clients.py copies both) and hands every
glyph whose red is not a skill red to ``aetherion_journal``. ``art_json()`` is written to
AetherionItems/src/main/resources/journal-art.json (run this file), which is where
de.aetherion.items.menu.JournalArt reads the numbers from for de.aetherion.core.api.PageMotion.

A glyph of an inventory title (orthographic projection, pose z 0) whose colour's red is one of R_VALUES carries
    N = index(red) * 65536 + green * 256 + blue,   role = N // 24000,   start = N % 24000
start is the game tick (mod 24000) its page was sent, t the seconds since then. Roles below SHEET_F are a motion and
a tint (role = motion * 8 + tint); the glyph is drawn in that tint's page colour (tint 0 = white, the art's own
colours), so words move like art.

One picture language, three kinds of change (docs/journal/STRUCTURE.md):

    turning a ribbon      the page turns.  SHEET_F / SHEET_B is a sheet of paper hinged at the spine (x 88) that
                          swings from the right page onto the left (forward) or back; what is new is written where
                          the sheet has passed (TURN_F / TURN_B), what was on the page that stays is still there
                          until the sheet lands on it (GHOST_F / GHOST_B).  0 .. 0.40 s
    opening a sub-page    the sheet unfolds from the spine outwards (UNFOLD); the book opening does the same.
                          0.02 .. 0.26 s
    Back, one level up    it folds shut: the page underneath shows from the outer edges inwards (FOLD).  0.02 .. 0.24 s
    a tab, a neighbour    the new page glides in from the side it lies on (GLIDE_L from the right, GLIDE_R from the
                          left), 12 px.  0.02 .. 0.20 s
    a page drawn again    only what is new on it fades in (IN).  0.02 .. 0.16 s
    everywhere            what was on the page before and is not on the new one fades out (OUT, 0 .. 0.12 s); what
                          is on both stays as it is.  On a page turn the words ride the sheet instead: the old
                          page's on its front until it stands upright, the new page's on its back as it comes down
                          (RIDE_F / RIDE_B: squeezed towards the spine like the sheet).

Coordinates are container-relative GUI px of a 176 px wide chest (every kit page is); nothing here depends on the
page's height.
"""
import json
import math
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ART_JSON = os.path.normpath(os.path.join(HERE, '..', 'src', 'main', 'resources', 'journal-art.json'))

TICKS = 24000
# Reds no text drawn at pose z 0 uses (scan of every colour literal in the repo, 2026-12-12: 0x.., #.., &#.., <#..>,
# §x.., rgb(..) in Java, YAML, JSON, Markdown), none of tree_anim's, none of the HUD carrier's (76..82, 19, 20), none
# of the game's own screens (greys 64/85/104/112/128/139/153/160/170/187/198/204/221/224, near-white 249..254).
R_VALUES = (145, 147, 149, 151, 152, 161, 163, 165, 171, 172, 173, 174, 177, 183, 188, 189, 193, 195, 202, 203, 206,
            209, 211, 213, 218, 219, 223, 227, 233, 234, 239, 241)

MOTIONS = ('IN', 'OUT', 'UNFOLD', 'FOLD', 'GLIDE_L', 'GLIDE_R', 'TURN_F', 'TURN_B', 'GHOST_F', 'GHOST_B', 'RIDE_F',
           'RIDE_B')
# The inks a kit page is written in: name -> (as the page writes it, JournalPage.Ink / the crumb strip).
TINTS = {
    'art': (0xFF, 0xFF, 0xFF),
    'ink': (0x3B, 0x2A, 0x1A),
    'amber': (0xA8, 0x59, 0x0A),
    'faded': (0x9C, 0x8B, 0x6E),
    'fresh': (0x8E, 0x2B, 0x2B),
    'crumb': (0xB4, 0x96, 0x6C),        # the way on the leather strip under a sub-page ...
    'crumb_here': (0xF6, 0xE3, 0xB4),   # ... and its last word: where you are
}
TINT_NAMES = tuple(TINTS)
TINT_SLOTS = 7
SHEET_F = len(MOTIONS) * TINT_SLOTS
SHEET_B = SHEET_F + 1
ROLE_COUNT = SHEET_B + 1
assert len(TINTS) <= TINT_SLOTS
assert ROLE_COUNT * TICKS <= len(R_VALUES) * 65536, (ROLE_COUNT, len(R_VALUES))

SPINE = 88.0
SHEET_W = 84.0          # the turning sheet: hinged at the spine, as wide as a page and its gutter
TURN = (0.02, 0.40)     # the page turn
TURN_SOFT = 5.0
TURN_DONE = 3.0
SHEET_GONE = (0.37, 0.43)
SHEET_LIFT = 3.0        # px the free edge grows at the top and the bottom while it stands upright
SHEET_SHADE = 0.20
UNFOLD = (0.02, 0.26)
FOLD = (0.02, 0.24)
FOLD_SOFT = 12.0
FOLD_REACH = 104.0      # half the page and the soft edge: everything is drawn at the end
GLIDE = (0.02, 0.20)
GLIDE_PX = 12.0
FADE = (0.02, 0.16)
FADE_OUT = (0.0, 0.12)  # what leaves the page goes a little faster than what comes
# Server ticks after a page turn was sent at which the page's icons change (JournalMenu stages them, so no icon
# stands on a page the sheet has not reached yet): the icons of the page the sheet leaves, then of the one it lands on.
STAGE_TICKS = {'forward': (4, 8), 'backward': (1, 5)}


def page_colour(c):
    """c with the lowest bit of its blue flipped (gen_skill_tree_art.page_colour): the colour the text shader lifts
    over vanilla's "Inventory" label."""
    return c[0], c[1], c[2] ^ 1


def role_of(motion, tint='art'):
    return MOTIONS.index(motion) * TINT_SLOTS + TINT_NAMES.index(tint)


def encode(role, tick):
    n = role * TICKS + tick % TICKS
    return R_VALUES[n >> 16], (n >> 8) & 255, n & 255


def decode(rgb):
    r, g, b = rgb
    if r not in R_VALUES:
        return None
    n = R_VALUES.index(r) * 65536 + g * 256 + b
    role = n // TICKS
    return (role, n % TICKS) if role < ROLE_COUNT else None


def art_json():
    return {
        'ticks': TICKS, 'reds': list(R_VALUES), 'tint_slots': TINT_SLOTS, 'tints': list(TINT_NAMES),
        'tint_colours': {name: '#%02x%02x%02x' % TINTS[name] for name in TINT_NAMES},
        'page_colours': {name: '#%02x%02x%02x' % page_colour(TINTS[name]) for name in TINT_NAMES},
        'motions': {name.lower(): i for i, name in enumerate(MOTIONS)},
        'sheet_f': SHEET_F, 'sheet_b': SHEET_B, 'roles': ROLE_COUNT,
        'stage_ticks': {k: list(v) for k, v in STAGE_TICKS.items()},
        'turn_ticks': int(math.ceil(SHEET_GONE[1] * 20.0)),
    }


# ----------------------------------------------------------------------------------------------- Python mirror

def _clamp(x, lo=0.0, hi=1.0):
    return lo if x < lo else hi if x > hi else x


def ease_out(x):
    x = _clamp(x)
    return 1.0 - (1.0 - x) ** 3


def ease_io(x):
    x = _clamp(x)
    return 4.0 * x * x * x if x < 0.5 else 1.0 - (-2.0 * x + 2.0) ** 3 / 2.0


def span(t, a, b):
    return _clamp((t - a) / (b - a))


def turn_cos(t):
    """cos of the sheet's angle: 1 flat on the page it leaves, 0 upright, -1 flat on the page it lands on."""
    return math.cos(math.pi * ease_io(span(t, TURN[0], TURN[1])))


def state(role, t):
    """What the shader does to a glyph of ``role`` at t seconds:
    tint    index into TINT_NAMES (0 = the glyph's own colours)
    alpha   0..1
    move    (dx, dy)
    shade   the colour is multiplied by this
    wipe    None, or a function of the container-relative x giving the share of its alpha a fragment keeps
    quad    None, or (x_left, x_right, lift_left, lift_right): the glyph's quad is drawn between these x, its left
            and right edge that many px taller at the top and at the bottom (the turning sheet)
    ride    None, or (forward, |cos|, cos >= 0): the glyph rides the sheet, every x squeezed towards the spine by
            |cos|; it is only there while the sheet shows the side it is written on
    """
    out = {'tint': 0, 'alpha': 1.0, 'move': (0.0, 0.0), 'shade': 1.0, 'wipe': None, 'quad': None, 'ride': None}
    if role < SHEET_F:
        motion = MOTIONS[role // TINT_SLOTS]
        out['tint'] = min(role % TINT_SLOTS, len(TINT_NAMES) - 1)
        if motion == 'IN':
            out['alpha'] = ease_out(span(t, *FADE))
        elif motion == 'OUT':
            out['alpha'] = 1.0 - ease_out(span(t, *FADE_OUT))
        elif motion in ('RIDE_F', 'RIDE_B'):
            c = turn_cos(t)
            out['ride'] = (motion == 'RIDE_F', abs(c), c >= 0)
        elif motion == 'UNFOLD':
            half = -FOLD_SOFT + (FOLD_REACH + FOLD_SOFT) * ease_out(span(t, *UNFOLD))
            out['wipe'] = lambda x: (half - abs(x - SPINE)) / FOLD_SOFT
        elif motion == 'FOLD':
            gap = FOLD_REACH - (FOLD_REACH + FOLD_SOFT) * ease_out(span(t, *FOLD))
            out['wipe'] = lambda x: (abs(x - SPINE) - gap) / FOLD_SOFT
        elif motion in ('GLIDE_L', 'GLIDE_R'):
            e = ease_out(span(t, *GLIDE))
            out['alpha'] = e
            out['move'] = ((GLIDE_PX if motion == 'GLIDE_L' else -GLIDE_PX) * (1.0 - e), 0.0)
        else:
            c = turn_cos(t)
            forward = motion in ('TURN_F', 'GHOST_F')
            edge = SPINE + (SHEET_W + 2.0) * c if forward else SPINE - (SHEET_W + 2.0) * c
            new = motion in ('TURN_F', 'TURN_B')
            done = TURN_DONE * span(t, TURN[1] - 0.04, TURN[1])     # the sheet has landed: all of it is written
            if new == forward:
                out['wipe'] = lambda x: (x - edge) / TURN_SOFT + done      # what lies right of the sheet's edge
            else:
                out['wipe'] = lambda x: (edge - x) / TURN_SOFT + done      # what lies left of it
            if not new and t >= TURN[1]:
                out['alpha'] = 0.0
    else:
        c = turn_cos(t)
        s = math.sqrt(max(0.0, 1.0 - c * c))
        lift = SHEET_LIFT * s
        if role == SHEET_F:
            out['quad'] = (SPINE, SPINE + SHEET_W * c, 0.0, lift) if c >= 0 else (SPINE + SHEET_W * c, SPINE, lift, 0.0)
        else:
            out['quad'] = (SPINE - SHEET_W * c, SPINE, lift, 0.0) if c >= 0 else (SPINE, SPINE - SHEET_W * c, 0.0, lift)
        out['shade'] = 1.0 - SHEET_SHADE * s
        out['alpha'] = 1.0 - span(t, *SHEET_GONE)
    return out


def draw(glyph, rgb, x, top, t):
    """A glyph in a moving colour at t seconds after its page was sent: (image, x, top) in container-relative GUI px,
    or None when ``rgb`` is not one of this table's colours. For render_title.py."""
    mark = decode(rgb)
    if mark is None:
        return None
    role, start = mark
    st = state(role, (t * 20.0 - start) % TICKS / 20.0)
    r, g, b = TINTS[TINT_NAMES[st['tint']]]
    img = glyph.copy()
    if (r, g, b) != (255, 255, 255) or st['shade'] != 1.0:
        k = st['shade']
        img.putdata([(int(p[0] * r // 255 * k), int(p[1] * g // 255 * k), int(p[2] * b // 255 * k), p[3])
                     for p in img.getdata()])
    fx, fy = float(x) + st['move'][0], float(top) + st['move'][1]
    if st['ride'] is not None:
        forward, f, first_half = st['ride']
        right_side = x + glyph.width / 2.0 > SPINE
        w = int(round(img.width * f))
        if (right_side == forward) != first_half or w < 1:
            st['alpha'] = 0.0
        else:
            img = img.resize((w, img.height), Image.BILINEAR)
            fx = SPINE + (fx - SPINE) * f
    if st['quad'] is not None:
        xl, xr, lift_l, lift_r = st['quad']
        w = max(1, int(round(xr - xl)))
        lift = max(lift_l, lift_r)
        h = img.height + 2 * int(round(lift))
        img = img.resize((w, max(1, h)), Image.NEAREST)
        fx, fy = xl, fy - int(round(lift))
    px, py = int(round(fx)), int(round(fy))
    alpha = img.getchannel('A').point(lambda a: int(a * st['alpha']))
    if st['wipe'] is not None:
        data = alpha.load()
        for xx in range(img.width):
            share = _clamp(st['wipe'](px + xx + 0.5))
            if share < 1.0:
                for yy in range(img.height):
                    data[xx, yy] = int(data[xx, yy] * share)
    img.putalpha(alpha.point(lambda a: 0 if a < 26 else a))
    return img, px, py


# ----------------------------------------------------------------------------------------------------- GLSL

def _glsl_index():
    runs, start = [], 0
    for i in range(1, len(R_VALUES) + 1):
        if i == len(R_VALUES) or R_VALUES[i] != R_VALUES[i - 1] + 1:
            runs.append((start, i - 1))
            start = i
    lines = ['int aj_index(int r) {']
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


VSH_BLOCK = '''// The Journal's page motion (tools/journal_anim.py): the book's spreads and every sub-page of the kit. Same idea as
// the skill pages' transitions below, with its own reds
// %(reds)s
// role = N / %(ticks)d; roles below %(sheet_f)d are a motion and a tint (role = motion * %(slots)d + tint).
// Motions: 0 fades in, 1 fades out, 2 unfolds from the spine, 3 shows from the outer edges inwards, 4 / 5 glide in
// from the right / the left, 6 / 7 are written where the turning sheet has passed (forward / backward), 8 / 9 stay
// until it lands on them, 10 / 11 ride the sheet; roles %(sheet_f)d / %(sheet_b)d are the sheet itself, hinged at the spine.
%(index)s

const vec3 AJ_TINT[%(tint_n)d] = vec3[](
    %(tints)s
);

float aj_span(float t, float a, float b) {
    return clamp((t - a) / (b - a), 0.0, 1.0);
}

float aj_ease_out(float x) {
    return 1.0 - pow(1.0 - clamp(x, 0.0, 1.0), 3.0);
}

float aj_ease_io(float x) {
    x = clamp(x, 0.0, 1.0);
    return x < 0.5 ? 4.0 * x * x * x : 1.0 - pow(-2.0 * x + 2.0, 3.0) * 0.5;
}

// Called by aetherion_anim for a GUI title glyph (orthographic, pose z 0) whose red is not a skill red. wipe as there.
bool aetherion_journal(inout vec3 pos, inout vec4 col, inout float wipe) {
    ivec3 c = ivec3(round(col.rgb * 255.0));
    int index = aj_index(c.r);
    if (index < 0) {
        return false;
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
    float left = floor((guiW - 176.0) * 0.5);
    float x = pos.x - left;
    int corner = gl_VertexID %% 4;
    float alpha = 1.0;
    if (role < %(sheet_f)d) {
        int motion = role / %(slots)d;
        col.rgb = AJ_TINT[min(role - motion * %(slots)d, %(tint_n)d - 1)];
        if (motion == 0) {
            alpha = aj_ease_out(aj_span(t, %(fade0)s, %(fade1)s));
        } else if (motion == 1) {
            alpha = 1.0 - aj_ease_out(aj_span(t, %(out0)s, %(out1)s));
        } else if (motion >= 10) {
            float cs = cos(3.14159265 * aj_ease_io(aj_span(t, %(turn0)s, %(turn1)s)));
            if (((x > %(spine)s) == (motion == 10)) != (cs >= 0.0)) {
                alpha = 0.0;                                           // the sheet shows its other side
            } else {
                pos.x = left + %(spine)s + (x - %(spine)s) * abs(cs);
            }
        } else if (motion == 2) {
#ifndef AE_ANIM_STILL
            wipe = (-%(fsoft)s + %(freach)s * aj_ease_out(aj_span(t, %(unf0)s, %(unf1)s)) - abs(x - %(spine)s)) / %(fsoft)s;
#endif
        } else if (motion == 3) {
#ifndef AE_ANIM_STILL
            wipe = (abs(x - %(spine)s) - %(fold_reach)s + %(freach)s * aj_ease_out(aj_span(t, %(fold0)s, %(fold1)s))) / %(fsoft)s;
#endif
        } else if (motion == 4 || motion == 5) {
            float e = aj_ease_out(aj_span(t, %(glide0)s, %(glide1)s));
            alpha = e;
            pos.x += (motion == 4 ? %(glide_px)s : -%(glide_px)s) * (1.0 - e);
        } else {
            bool forward = motion == 6 || motion == 8;
            bool fresh = motion <= 7;
            if (!fresh && t >= %(turn1)s) {
                alpha = 0.0;
            }
#ifndef AE_ANIM_STILL
            float cs = cos(3.14159265 * aj_ease_io(aj_span(t, %(turn0)s, %(turn1)s)));
            float edge = forward ? %(spine)s + %(edge_w)s * cs : %(spine)s - %(edge_w)s * cs;
            wipe = (fresh == forward ? x - edge : edge - x) / %(tsoft)s + %(tdone)s * aj_span(t, %(turn1)s - 0.04, %(turn1)s);
#endif
        }
    } else {
        // the turning sheet: its quad is drawn between the spine and its free edge; corners 0, 1 are its left edge
        float cs = cos(3.14159265 * aj_ease_io(aj_span(t, %(turn0)s, %(turn1)s)));
        float sn = sqrt(max(0.0, 1.0 - cs * cs));
        bool rightCorner = corner >= 2;
        bool lowCorner = corner == 1 || corner == 2;
        bool onRight = (role == %(sheet_f)d) == (cs >= 0.0);          // which page it stands over
        float reach = %(sheet_w)s * abs(cs);
        float xl = onRight ? %(spine)s : %(spine)s - reach;
        float xr = onRight ? %(spine)s + reach : %(spine)s;
        pos.x = left + (rightCorner ? xr : xl);
        if (rightCorner == onRight) {
            pos.y += (lowCorner ? %(lift)s : -%(lift)s) * sn;          // the free edge stands nearer: it is taller
        }
        col.rgb = vec3(1.0 - %(shade)s * sn);                          // the paper's own colours, in its own shadow
        alpha = 1.0 - aj_span(t, %(gone0)s, %(gone1)s);
    }
    col.a *= alpha;
    return alpha <= 0.0;
}
''' % {
    'reds': ', '.join(str(r) for r in R_VALUES),
    'index': _glsl_index(),
    'ticks': TICKS, 'slots': TINT_SLOTS, 'tint_n': len(TINT_NAMES),
    'tints': ',\n    '.join('vec3(%.4f, %.4f, %.4f)' % tuple(v / 255.0 for v in TINTS[name]) for name in TINT_NAMES),
    'role_count': ROLE_COUNT, 'sheet_f': SHEET_F, 'sheet_b': SHEET_B,
    'spine': _f(SPINE), 'sheet_w': _f(SHEET_W), 'edge_w': _f(SHEET_W + 2.0),
    'fade0': _f(FADE[0]), 'fade1': _f(FADE[1]), 'out0': _f(FADE_OUT[0]), 'out1': _f(FADE_OUT[1]),
    'unf0': _f(UNFOLD[0]), 'unf1': _f(UNFOLD[1]), 'fold0': _f(FOLD[0]), 'fold1': _f(FOLD[1]),
    'fsoft': _f(FOLD_SOFT), 'freach': _f(FOLD_REACH + FOLD_SOFT), 'fold_reach': _f(FOLD_REACH),
    'glide0': _f(GLIDE[0]), 'glide1': _f(GLIDE[1]), 'glide_px': _f(GLIDE_PX),
    'turn0': _f(TURN[0]), 'turn1': _f(TURN[1]), 'tsoft': _f(TURN_SOFT), 'tdone': _f(TURN_DONE),
    'lift': _f(SHEET_LIFT), 'shade': _f(SHEET_SHADE), 'gone0': _f(SHEET_GONE[0]), 'gone1': _f(SHEET_GONE[1]),
}


def main():
    with open(ART_JSON, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(art_json(), f, indent=1, sort_keys=True)
        f.write('\n')
    print('journal motion: %d roles, %d reds -> %s' % (ROLE_COUNT, len(R_VALUES), os.path.relpath(ART_JSON)))


if __name__ == '__main__':
    main()
