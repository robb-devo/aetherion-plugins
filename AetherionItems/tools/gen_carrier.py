"""Aetherion HUD: the status frame (top left), the radar block (top right), the cards under the radar and
the focus element under the crosshair.

Usage: python gen_carrier.py [preview_dir]

The HUD is the title of an invisible BLUE boss bar (Java: de.aetherion.items.hud.HudCarrier). A boss bar
never fades and nothing else writes into it, unlike the ActionBar the old panel rode on. Every glyph of
that title is coloured and the text shader below moves it:
  (76, 4 * code, palette)  code 0..39 the status frame (y + 2 * code), 40..63 the radar block (see ``shader``);
  (77, 64 * state + palette, y)  a card under the radar (HudTop's bars that are not on top), y px below its top;
                                 state 3: the left column under the status tile (the notes);
  (78, palette, y + 128)  the focus element (HudFocus), y px from the middle of the screen;
  (79, 16 * mode + p, 64 * fade + palette)  the screen art (2026-12-05): the film frame round the whole screen
                          and the place banner under the top bar, see ``shader`` for the modes;
  (83, y, 64 * fade + palette)  the scroll (2026-12-12): centred, y px under the banner's top, any y 0..255.
Cards and the focus element mix carrier glyphs with plain vanilla-font text (any language, any symbol).
The shader also scales the HUD to a fixed share of the screen (``eff`` px per art px) whatever the GUI scale
is, in whole screen pixels.

Art is drawn 1:1 (one texel = one HUD pixel) in the Journal's ink and brass (the palette under the imports).

Writes into AetherionItems/resourcepack:
  assets/aetherion/font/carrier.json + textures/font/carrier/*.png
  assets/minecraft/shaders/core/rendertype_text.{json,vsh}   palette parsed from PanelPalette.java
  assets/minecraft/textures/gui/sprites/boss_bar/blue_background.png   clear: the carrier's own bar
With a preview_dir it also writes hud_preview.png there (a mock-up at 3x, for checking the art).
"""
import json
import math
import os
import re
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from gen_gui_chrome import BEV_HI, BEV_LO, BODY, OUT, RIM_HI, RIM_LO, RIM_MID, TRAY, WELL_SH  # noqa: E402
from gen_gui_chrome import FONT as BIG  # noqa: E402  5x7 caps of the menu titles
from gen_hud import FONT as SMALL  # noqa: E402  3x5 HUD digits and caps
from gen_bars import ICONS5, ICONS7, ICONS9  # noqa: E402  the boss-bar family icons, reused on cards
from gen_bars import icon as bar_icon  # noqa: E402
from px_art import AMBER, CRIMSON, EMERALD, GOLD, ROSE, SKY, STEEL, TEAL, VIOLET, WHITE, Px, hx, mix, shrink  # noqa: E402
import tree_anim  # noqa: E402  the skill pages' transitions (groundwork, see WITH_ANIM)
import journal_anim  # noqa: E402  the Journal's page motion (its block rides in tree_anim.VSH_BLOCK)

# The skill pages' transitions (tools/tree_anim.py): GameTime, the aetherion-anim block and a fragment shader with the
# wipes. Off until de.aetherion.items.skill.tree draws its pages with tree_anim's marker colours (nothing does yet).
WITH_ANIM = True
# The skill pages' colours (gen_skill_tree_art.py): the aetherion-pages block lifts glyphs of exactly these colours.
SKILLTREE_ART = os.path.join(HERE, '..', 'src', 'main', 'resources', 'skilltree-art.json')

PACK = os.path.join(HERE, '..', 'resourcepack')
JAVA = os.path.join(HERE, '..', 'src', 'main', 'java', 'de', 'aetherion', 'items', 'hud', 'PanelPalette.java')

NEG_SPACE, POS_SPACE = 0xF801, 0xF821
# 2026-12-12 (UI pass, step 1): the HUD wears the Journal's ink and brass. The frames used the menus' old stone
# (gen_gui_chrome: blue-black body, lilac rims); now warm ink bodies, a brass rim and brass ornaments, the same
# family as the book's leather and gold. One place: every piece below draws with these names.
OUT = hx('#0b0806')              # outline
BEV_HI = hx('#4b3a28')           # bevel light
BEV_LO = hx('#120d09')           # bevel shadow
BODY = hx('#241a13')             # plate body: ink
TRAY = hx('#16100b')             # sunk fields
WELL_SH = hx('#18120d')
RIM_HI = hx('#c79a3a')           # brass rim: light, body, shadow
RIM_MID = hx('#7d5524')
RIM_LO = hx('#2a170e')
BRASS = hx('#d9a441')
BRASS_HI = hx('#f4d27a')
BRASS_DIM = mix(BODY, BRASS, 0.46)
BRASS_FAINT = mix(BODY, BRASS, 0.24)


def ink(cool):
    """A shade of the old blue-black stone as warm ink: the same lightness, the body's brown."""
    r, g, b = hx(cool)
    m = (r + g + b) / 3.0
    return (min(255, round(m * 1.30)), min(255, round(m * 0.97)), min(255, round(m * 0.73)))
INK = hx('#0b0806')
BODY_A = 236                     # frame body opacity: the world shows through a hair

# ----------------------------------------------------------------------------- layout (mirrored in Java)

FRAME_W = 124
CREST = (4, 4, 26, 24)           # x, y, w, h
BAR_X, BAR_W = 33, 87            # HP / stamina / XP frames
HP_Y, HP_H = 4, 11
ST_Y, ST_H = 16, 7
XP_Y, XP_H = 24, 7               # as tall as the stamina frame: 'EXP', the numbers and a gain stand inside it
INFO_Y = 34
CD_Y0, CD_STEP, CD_H = 46, 12, 9       # even, like every row the Java side places (a colour carries y / 2)
CD_X, CD_W = 4, 116
SOCKET = 9                       # icon socket width inside HP and cooldown frames (divider at x = 9)
SOCKETED = ('hp', 'cd', 'cd_ready', 'cd_deny')
PLATE_H = (46, 59, 71, 83)       # by cooldown rows 0..3
# The corner (2026-12-13): the plate glyph starts CORNER_BLEED px up and left of the tile (= the shader's MARGIN,
# so it meets the screen edge), its arm runs CORNER_ARM px past the tile along the top, its leg CORNER_LEG px down
# the left. Mirrored in HudPen (PLATE_X, PLATE_ADVANCE). The tallest glyph, E + 83 + leg = 89 px, keeps every
# vertex under GUI y 100 (its top sits at GUI 7).
CORNER_BLEED, CORNER_ARM, CORNER_LEG = 3, 36, 3
CORNER_R, CORNER_FILLET = 6, 12
INFO_WELLS = ((5, 36), (43, 40), (85, 35))   # x, width of the three sunk fields under the bars (armour, coins, shards)
RADAR = 64
LOC_Y, LOC_H = 68, 13            # place plate under the radar (text row at 70)
CHIP_Y, CHIP_H = 84, 11          # weather chip (text row at 86)

# ----------------------------------------------------------------------------- codepoints (mirrored in CarrierFont.java)

# Glyph tops sit on even y (the colour code steps 2 px); "phase 1" twins sit one pixel lower.
CP_PLATE = 0xE700                # + rows (0..3)
CP_CREST = 0xE704
CP_FRAME = 0xE705                # hp, stamina, xp, cd, cd_ready, cd_deny
FRAMES = ('hp', 'stamina', 'xp', 'cd', 'cd_ready', 'cd_deny')
CP_ICON = (0xE710, 0xE760)       # phase 0 / 1
ICONS = ('heart', 'heart_poison', 'heart_wither', 'heart_frozen', 'heart_gold', 'shield', 'coin', 'shard',
         'hourglass', 'check', 'cross', 'star', 'cloud', 'divider')
CP_FILL = {'hp': 0xE720, 'stamina': 0xE728, 'xp': 0xE730, 'cd': 0xE738}   # + log2(width); 1 px under the frame top
FILL_ROWS = {'hp': (255, 236, 214, 204, 204, 204, 196, 176, 146),
             'stamina': (255, 232, 212, 194, 162),
             'xp': (255, 186),
             'cd': (255, 228, 206, 206, 200, 182, 156)}
CP_RADAR = 0xE740                # the compass's dark face (drawn first, under the minimap's tiles)
CP_RING = 0xE70B                 # the compass ring with the player's arrow (drawn over the tiles)
MAP_R = 18                       # the window inside the ring, px: what the minimap may show (gen_minimap.py)
MARKERS = ('quest', 'quest_up', 'quest_down', 'npc', 'party', 'boss', 'north')
CP_MARK = 0xE741
CP_ARROW = 0xE748                # + 0..7: the way arrow on the mission card, N, NE, E, SE, S, SW, W, NW (screen up = ahead)
CP_LOC = 0xE750                  # left cap, right cap, then mids of 1..64; 2 px under the code's row
CP_CHIP = 0xE770                 # same for the weather chip
CP_SMALL = (0xE780, 0xE800)      # 3x5 text, glyph top at 0 / 1
CP_BIG = (0xE880, 0xE900)        # 5x7 text, glyph top at 0 / 1
# Cards under the radar (one per bar that is not on top) and the focus element under the crosshair.
CP_CARD = (0xE980, 0xE989, 0xE996, 0xEA40)   # plate for 1 / 2 / 3 / 4 text lines: left cap, right cap, mids of 1..64
CARD_H = (14, 23, 32, 41)            # text rows start 3 px under the plate top, 9 px apart; strip at h - 3
CARD_CAP = 4
CP_ACCENT = (0xE992, 0xE993, 0xE99F, 0xEA49)  # family accent bar inside the left cap, 1 / 2 / 3 / 4 lines (tinted by the shader)
CP_FOCUS = 0xE994                # focus frame: icon socket + well
CP_MARKER = 0xE995               # focus marker: a lit tick one pixel taller than the frame both ways
CP_TINY = 0xE9A0                 # boss-bar icons at ascent 0: ICONS7, then ICONS9, then ICONS5
CP_SWING = 0xE9C0                # the swing ring round the crosshair: arcs of 0..8 eighths, then the flash ring
SWING = 18                       # its box; the ring's middle is the crosshair's. Inside the vanilla attack
                                 # indicator (9 GUI px under the crosshair), outside the crosshair's arms.
FOCUS_W, FOCUS_H = 120, 11
FOCUS_SOCKET = 11                # icon socket x 1..10, divider at x 11, well x 12..118 (rows 2..8)
# The screen art (mirrored in HudPen.java): the film frame's corners (tl, tr, bl, br), its edges (top, bottom,
# left, right: 64 px strips the shader stretches between the corners), its two pendants, the two letterbox
# shades; the place banner's shade, its two lines and its gem.
CP_SCREEN = 0xE9D0
# The Lullbreaker's sights (GunHud): the hip ring, five frames of the aim ticks closing in, the lock, the cylinder,
# one to six loaded chambers, the hit mark (all ascent 0, centred by the shader like the swing ring); then a
# loaded and a spent round for the ammo row in the bottom left corner (screen art, mode 2).
CP_GUN = 0xEA50
GUN_RETICLE = 30
GUN_CYL = 16
GUN_HIT = 14
CORNER = 32                      # a corner ornament's box
EDGE = 64                        # length of an edge strip and of everything else the shader stretches
PENDANT = (41, 12)
SHADE_H = 32
SHADE_W = 256                    # the letterbox shade's strip: wide, so its dithered rim stays fine when stretched
SCREEN_INSET = 5                 # the frame's distance from the screen edge, art px
BANNER_W = 230                   # the banner's lines at full stretch, art px
BANNER_TOP = 44                  # GUI px from the top of the screen: under the second boss bar slot
BANNER_SHADE_H = 48
BANNER_LINE_Y = (6, 34)          # the two lines, px under the banner's top (their ascent)


def out(*parts):
    p = os.path.join(PACK, *parts)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p


# ----------------------------------------------------------------------------- helpers

def canvas(w, h):
    return Px(w, h)


def frame_rect(p, x0, y0, w, h, outline=OUT, cut=True):
    """1px outline round a w x h box, corners cut."""
    x1, y1 = x0 + w - 1, y0 + h - 1
    for x in range(x0 + (1 if cut else 0), x1 + (0 if cut else 1)):
        p.at(x, y0, outline)
        p.at(x, y1, outline)
    for y in range(y0 + (1 if cut else 0), y1 + (0 if cut else 1)):
        p.at(x0, y, outline)
        p.at(x1, y, outline)


def fill(p, x0, y0, x1, y1, c, a=255):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            p.at(x, y, c, a)


def diamond(p, cx, cy, r, c, core=None):
    for y in range(cy - r, cy + r + 1):
        for x in range(cx - r, cx + r + 1):
            if abs(x - cx) + abs(y - cy) <= r:
                p.at(x, y, c)
    if core:
        p.at(cx, cy, core)


def pin(p):
    """Advance = last opaque column + 1: an alpha-1 texel in the last column pins it (shader drops it)."""
    if p.px[:, -1, 3].max() == 0:
        p.px[p.h // 2, -1] = (0, 0, 0, 1)


# ----------------------------------------------------------------------------- status frame

def plate(rows):
    """The status tile grown into the screen's top left corner (2026-12-13, Robb: "iwie cool clean in die ecke
    eingefuegt ... wie bsp bei diablo oder path of exile"). The glyph starts CORNER_BLEED px left of and above the
    tile (the shader's MARGIN), so its top and left edge are the screen's own: a brass rail runs along both screen
    edges and flows on past the tile (a tapering arm along the top, a short one down the left), the tile's free
    sides wear a three-pixel brass rim with a rounded foot corner and a gem on it, and concave brass fillets sweep
    the rim into the rails where they meet. Everything inside (bars, info fields, cooldown rows) stays where it was.

    Canvas coordinates are screen art px from the corner; the tile's own (0, 0) is (E, E)."""
    E = CORNER_BLEED
    h = PLATE_H[rows]
    W, H = E + FRAME_W + CORNER_ARM, E + h + CORNER_LEG
    p = canvas(W, H)
    X1, Y1 = E + FRAME_W - 1, E + h - 1          # the tile's last column / row (its rim's outer edge)
    R = CORNER_R
    ccx, ccy = X1 - R, Y1 - R                   # the foot corner's round

    def rim_d(x, y):
        """Distance from the tile's free outline (right, bottom, round foot corner), or -1 outside the tile."""
        if x > X1 or y > Y1:
            return -1
        if x > ccx and y > ccy:
            d = R + 0.5 - math.hypot(x - ccx, y - ccy)
            return -1 if d < 0 else int(d)
        return min(X1 - x, Y1 - y)

    top, foot = mix(BODY, (255, 255, 255), 0.05), mix(BODY, INK, 0.30)
    rim = (OUT, RIM_HI, RIM_MID, BEV_LO)        # outer outline, lit brass, brass body, the groove inside
    for y in range(H):
        for x in range(W):
            d = rim_d(x, y)
            if d < 0:
                continue
            if d < len(rim):
                c = rim[d]
                if d == 1 and (x > ccx and y > ccy or y == Y1 - 1):
                    c = RIM_MID if y == Y1 - 1 and x <= ccx else c   # the foot's lit line is a shade lower
                p.at(x, y, c)
            else:
                p.at(x, y, mix(top, foot, max(0.0, y - E) / max(1.0, h - 1.0)), BODY_A)

    # the rails on the screen's edges: brass body, a lit line, a shadow line, and the groove under them
    def rail_px(i, t):
        """Colour of the i-th pixel (0 = at the screen edge) of a rail t px thick."""
        return (RIM_MID, BRASS_HI, RIM_LO)[i] if t == 3 else ((RIM_MID, BRASS)[i] if t == 2 else RIM_HI)

    for x in range(0, X1 + 1):
        for i in range(3):
            p.at(x, i, rail_px(i, 3))
        if rim_d(x, E) >= len(rim) or x < E:
            p.at(x, E, BEV_LO)
    for y in range(0, Y1 + 1):
        for i in range(3):
            p.at(i, y, rail_px(i, 3))
        if rim_d(E, y) >= len(rim):
            p.at(E, y, BEV_LO)
    # the arms past the tile: along the top they taper 3 -> 2 -> 1 px and end in a stud; down the left, short
    arm = CORNER_ARM - 4
    for k in range(arm):
        x = X1 + 1 + k
        t = 3 if k < arm * 0.45 else (2 if k < arm * 0.8 else 1)
        for i in range(t):
            p.at(x, i, rail_px(i, t))
        p.at(x, t, OUT)
    tip = X1 + arm + 1
    diamond(p, tip, 1, 2, OUT)
    diamond(p, tip, 1, 1, GOLD[2], GOLD[5])
    stud = X1 + int(arm * 0.45)
    diamond(p, stud, 1, 1, GOLD[3], hx('#fff6cf'))
    for k in range(CORNER_LEG):
        y = Y1 + 1 + k
        t = 3 if k < CORNER_LEG - 1 else 2
        for i in range(t):
            p.at(i, y, rail_px(i, t))
        p.at(t, y, OUT)
    p.at(0, H - 1, RIM_HI)
    # concave fillets where the rim meets a rail: the corner between them filled with brass on a quarter round,
    # so the tile's edge sweeps into the screen edge instead of meeting it square
    for (bx, by, fw, fh) in ((X1 + 1, 3, CORNER_FILLET, CORNER_FILLET), (3, Y1 + 1, CORNER_FILLET, CORNER_LEG)):
        cx, cy, m = bx + fw, by + fh, (fw + fh) / 2.0
        for j in range(fh):
            for i in range(fw):
                x, y = bx + i, by + j
                dd = math.hypot((x + 0.5 - cx) / fw, (y + 0.5 - cy) / fh) * m
                if dd > m + 1.5:
                    p.at(x, y, RIM_MID)
                elif dd > m + 0.5:
                    p.at(x, y, RIM_LO)
                elif dd > m - 0.6:
                    p.at(x, y, OUT)
    # where the fillets meet the tile, the rim's outline opens into them
    for j in range(3, 3 + CORNER_FILLET - 2):
        p.at(X1, j, RIM_MID)
    for i in range(3, 3 + CORNER_FILLET - 2):
        p.at(i, Y1, RIM_MID)
    # studs: the two junctions; on the foot corner a clasp: a gem in an outlined lozenge with short guards
    diamond(p, X1 - 1, 1, 1, GOLD[2], GOLD[4])
    diamond(p, 1, Y1 - 1, 1, GOLD[2], GOLD[4])
    gx, gy = X1 - 2, Y1 - 2
    diamond(p, gx, gy, 4, OUT)
    diamond(p, gx, gy, 3, GOLD[1])
    diamond(p, gx, gy, 2, GOLD[3], GOLD[5])
    p.at(gx - 1, gy - 1, GOLD[4])
    p.at(gx, gy - 1, GOLD[4])
    p.at(gx - 1, gy, GOLD[4])
    # a gilded cartouche on the top rail over the bars: a line that thins out, a gem in its middle
    mid = E + BAR_X + BAR_W // 2
    for k in range(0, 26):
        c = mix(GOLD[4], RIM_MID, k / 26.0)
        p.at(mid - 3 - k, 1, c)
        p.at(mid + 3 + k, 1, c)
    diamond(p, mid, 1, 2, GOLD[2], GOLD[4])
    p.at(mid, 0, hx('#fff6cf'))
    # a faint inner line a hair inside the tile, along the rails
    for x in range(E + 3, X1 - 5):
        p.at(x, E + 2, BRASS_FAINT)
    for y in range(E + 3, Y1 - 5):
        p.at(E + 2, y, BRASS_FAINT)
    # the sunk fields of the info row
    for x0, w in INFO_WELLS:
        x0 += E
        y0, y1 = E + INFO_Y - 1, E + INFO_Y + 7
        fill(p, x0, y0, x0 + w - 1, y1, ink('#14121b'))
        for x in range(x0, x0 + w):
            p.at(x, y0, ink('#0b0a10'))
            p.at(x, y1, mix(BODY, (255, 255, 255), 0.10))
        for y in range(y0, y1 + 1):
            p.at(x0, y, ink('#0b0a10'))
            p.at(x0 + w - 1, y, mix(BODY, (255, 255, 255), 0.07))
        for cx, cy in ((x0, y0), (x0 + w - 1, y0), (x0, y1), (x0 + w - 1, y1)):
            p.at(cx, cy, mix(top, foot, 0.6), BODY_A)
    if rows:
        # divider between the vitals and the cooldown rows: a hairline with a centred stud
        y = E + CD_Y0 - 3
        for x in range(E + 8, E + FRAME_W - 8):
            p.at(x, y, BRASS_FAINT)
        for x in (E + 7, E + FRAME_W - 8):
            p.at(x, y, BRASS_DIM)
        diamond(p, E + FRAME_W // 2, y, 1, GOLD[1], GOLD[3])
    # a soft ink shadow down and right of the frame, so it sits on the world instead of being pasted on it
    solid = p.px[..., 3] > 0
    for off, alpha in ((2, 56), (1, 120)):
        cast = np.zeros_like(solid)
        cast[off:, off:] = solid[:-off, :-off]
        p.put(cast & ~solid, INK, alpha)
        solid = p.px[..., 3] > 0
    pin(p)
    return p.image()


def crest():
    """Level socket: an octagon with a double gold rim, a gem on its brow and a face that is lit from above; the
    number is drawn on top by the Java side."""
    x0, y0, w, h = CREST
    p = canvas(x0 + w, y0 + h)
    cut = 4

    def inside(x, y, inset):
        lx, ly = x - x0 - inset, y - y0 - inset
        ww, hh, c = w - 2 * inset, h - 2 * inset, max(0, cut - inset)
        if lx < 0 or ly < 0 or lx >= ww or ly >= hh:
            return False
        return lx + ly >= c and (ww - 1 - lx) + ly >= c and lx + (hh - 1 - ly) >= c and (ww - 1 - lx) + (hh - 1 - ly) >= c

    face_top, face_low = ink('#2a2338'), ink('#120f19')
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            if not inside(x, y, 0):
                continue
            if not inside(x, y, 1):
                p.at(x, y, OUT)
            elif not inside(x, y, 2):
                lit = (x - x0) + (y - y0) < (w + h) * 0.5
                p.at(x, y, GOLD[4] if lit else GOLD[2])
            elif not inside(x, y, 3):
                lit = (x - x0) + (y - y0) < (w + h) * 0.5
                p.at(x, y, GOLD[1] if lit else GOLD[0])
            elif not inside(x, y, 4):
                p.at(x, y, ink('#0c0a11'))
            else:
                # the face: lit from above, a soft lilac bloom behind the number
                t = (y - y0 - 4) / max(1.0, h - 9.0)
                c = mix(face_top, face_low, min(1.0, max(0.0, t)))
                dx, dy = (x - x0 - (w - 1) / 2.0) / (w / 2.0), (y - y0 - (h - 1) / 2.0) / (h / 2.0)
                bloom = max(0.0, 1.0 - (dx * dx + dy * dy) * 1.6)
                p.at(x, y, mix(c, BRASS, 0.16 * bloom))
    # the gem on the brow and a stud at the foot
    diamond(p, x0 + w // 2, y0 + 1, 1, GOLD[3], hx('#fff6cf'))
    p.at(x0 + w // 2, y0, GOLD[2])
    diamond(p, x0 + w // 2, y0 + h - 2, 1, GOLD[1], GOLD[3])
    return p.image().crop((x0, y0, x0 + w, y0 + h))


def bar_frame(kind):
    w = CD_W if kind.startswith('cd') else BAR_W
    h = {'hp': HP_H, 'stamina': ST_H, 'xp': XP_H}.get(kind, CD_H)
    p = canvas(w, h)
    well = ink('#121018')
    fill(p, 1, 1, w - 2, h - 2, well)
    for x in range(1, w - 1):
        p.at(x, 1, ink('#0c0b10'))
    if kind in SOCKETED:
        # icon socket on the left: a raised stone face, then a divider
        fill(p, 1, 1, SOCKET - 1, h - 2, ink('#262331'))
        for x in range(1, SOCKET):
            p.at(x, 1, ink('#3a3648'))
            p.at(x, h - 2, ink('#1a1822'))
        for y in range(1, h - 1):
            p.at(SOCKET, y, OUT)
    frame_rect(p, 0, 0, w, h)
    if kind in ('hp', 'stamina', 'xp'):
        # a hair of light on the lower lip: the bar reads as sunk into the plate
        for x in range(1, w - 1):
            p.at(x, h - 1, mix(OUT, (255, 255, 255), 0.10))
    if kind in ('cd_ready', 'cd_deny'):
        edge = EMERALD[3] if kind == 'cd_ready' else CRIMSON[3]
        for x in range(1, w - 1):
            p.at(x, 0, mix(OUT, edge, 0.55))
            p.at(x, h - 1, mix(OUT, edge, 0.35))
    pin(p)
    return p.image()


def fill_strip(kind, width):
    rows = FILL_ROWS[kind]
    p = canvas(64, len(rows))
    for y, v in enumerate(rows):
        for x in range(width):
            p.at(x, y, (v, v, v))
    return p.image()


# 7x7 icons, drawn by hand. o = tinted outline, letters index a ramp (d dark, m mid, l light, h highlight).
ICON_ART = {
    'heart': ['.oo.oo.', 'ohmomlo', 'ommmmmo', 'ommmmdo', '.ommdo.', '..odo..', '...o...'],
    'shield': ['ooooooo', 'ohlolmo', 'ollolmo', 'olmodmo', '.olodo.', '..odo..', '...o...'],
    'coin': ['..ooo..', '.ohllo.', 'ohlmmdo', 'olmmmdo', 'olmmddo', '.odddo.', '..ooo..'],
    'shard': ['...o...', '..oho..', '.ohlmo.', '.olmdo.', '.olmdo.', '..odo..', '...o...'],
    'hourglass': ['ooooooo', '.ohlmo.', '..olo..', '...o...', '..omo..', '.ommdo.', 'ooooooo'],
    'check': ['.......', '.....oo', '....olo', 'oo.olo.', 'olollo.', '.ollo..', '..oo...'],
    'cross': ['oo...oo', 'olo.olo', '.olllo.', '..olo..', '.olllo.', 'olo.olo', 'oo...oo'],
    'star': ['...o...', '..oho..', 'oohlmoo', 'ohllmmo', '.olmmo.', 'olmomdo', 'oo...oo'],
    'cloud': ['.......', '..ooo..', '.ohllo.', 'ohllllo', 'olllmmo', '.ooooo.', '.......'],
    'divider': ['.......', '.......', '...o...', '..olo..', '...o...', '.......', '.......'],
}
HEART_RAMPS = {'heart': CRIMSON, 'heart_poison': EMERALD, 'heart_wither': ((20, 18, 24), (44, 40, 50), (62, 57, 70),
               (86, 80, 96), (130, 122, 142), (180, 172, 192)), 'heart_frozen': SKY, 'heart_gold': GOLD}
ICON_RAMPS = {'shield': STEEL, 'coin': GOLD, 'shard': SKY, 'hourglass': AMBER, 'check': EMERALD, 'cross': CRIMSON,
              'star': GOLD, 'cloud': STEEL, 'divider': VIOLET}


# The way arrow (2026-12-06, Robb: "oben rechts ... ein kleiner Pfeil, der ihn dahin navigiert"): straight ahead
# and half right by hand, the other six turned from them. Same outline and ramp letters as the icons, gold like
# the mission's header.
ARROW_ART = (
    ['...o...', '..oho..', '.ohlmo.', 'oohlmoo', '..olo..', '..olo..', '..ooo..'],
    ['...oooo', '....oho', '...ohlo', '..ohmlo', '.ohmo.o', 'ohmo...', 'ooo....'],
)


def arrow(direction):
    """The way arrow for ``direction`` 0..7 (eighths clockwise from straight ahead = screen up)."""
    art = [list(r) for r in ARROW_ART[direction % 2]]
    for _ in range(direction // 2):
        art = [list(r) for r in zip(*art[::-1])]   # a quarter turn clockwise
    pal = {'o': mix(GOLD[0], INK, 0.4), 'd': GOLD[2], 'm': GOLD[3], 'l': GOLD[4], 'h': GOLD[5]}
    p = canvas(7, 7)
    p.sprite([''.join(r) for r in art], pal)
    pin(p)
    return p.image()


def icon(name):
    art = ICON_ART['heart' if name.startswith('heart') else name]
    rmp = HEART_RAMPS.get(name) or ICON_RAMPS[name]
    pal = {'o': mix(rmp[0], INK, 0.4), 'd': rmp[2], 'm': rmp[3], 'l': rmp[4], 'h': rmp[5]}
    p = canvas(7, 7)
    p.sprite(art, pal)
    pin(p)
    return p.image()


# ----------------------------------------------------------------------------- text

def text_sheet(font, core_h, top):
    """16 x 6 cells (U+0020..007F), each glyph = core + 1px ink outline, ``top`` px of headroom."""
    cw = max(len(r[0]) for r in font.values()) + 2
    ch = core_h + 2 + top
    im = Image.new('RGBA', (16 * cw, 6 * ch), (0, 0, 0, 0))
    px = im.load()
    for code in range(0x20, 0x80):
        c = chr(code)
        if c not in font or c == ' ':
            continue
        rows = font[c]
        cx, cy = ((code - 0x20) % 16) * cw, ((code - 0x20) // 16) * ch + top
        core = {(x + 1, y + 1) for y, r in enumerate(rows) for x, v in enumerate(r) if v == '#'}
        # a hard drop shadow down-right and a faint one-texel rim on the other sides: readable on any
        # fill or sky without boxing the word in
        for (x, y) in core:
            for dx, dy, a in ((1, 0, 225), (0, 1, 225), (1, 1, 225), (-1, 0, 70), (0, -1, 70)):
                q = (x + dx, y + dy)
                if q not in core:
                    old = px[cx + q[0], cy + q[1]][3]
                    px[cx + q[0], cy + q[1]] = INK + (max(a, old),)
        for (x, y) in core:
            px[cx + x, cy + y] = (255, 255, 255, 255)
    return im, cw, ch


BIG_EXTRA = {
    '0': [".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."],
    '1': [".#.", "##.", ".#.", ".#.", ".#.", ".#.", "###"],
    '2': [".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"],
    '3': ["####.", "....#", "....#", ".###.", "....#", "....#", "####."],
    '4': ["...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."],
    '5': ["#####", "#....", "####.", "....#", "....#", "#...#", ".###."],
    '6': [".###.", "#....", "#....", "####.", "#...#", "#...#", ".###."],
    '7': ["#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."],
    '8': [".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."],
    '9': [".###.", "#...#", "#...#", ".####", "....#", "....#", ".###."],
    "'": ["#", "#", ".", ".", ".", ".", "."],
    '-': ["...", "...", "...", "###", "...", "...", "..."],
    '.': [".", ".", ".", ".", ".", ".", "#"],
    '(': [".#", "#.", "#.", "#.", "#.", "#.", ".#"],
    ')': ["#.", ".#", ".#", ".#", ".#", ".#", "#."],
}


# ----------------------------------------------------------------------------- radar block

def radar():
    """The compass's face: the dark disc inside the ring, with two faint range rings and a crosshair. It is drawn
    first; the minimap's tiles (gen_minimap.py) lie on it where a place has a map, the ring over both."""
    n = RADAR
    p = canvas(n, n)
    g = p.g
    c = n / 2
    d = g.dist(c, c)
    ang = g.angle(c, c)
    inner = d <= MAP_R + 1.4
    p.put(inner, ink('#14121b'), 222)
    p.put(inner & (d < 12.5), ink('#17151f'), 222)
    p.put(inner & (d < 5.5), ink('#1a1823'), 222)
    for r, dashes in ((7.0, 12), (14.0, 24)):
        band = inner & (np.abs(d - r) < 0.5)
        on = np.mod(ang / (2 * math.pi) * dashes, 1.0) < 0.5
        p.put(band & on, ink('#2a2638'), 236)
    for k in range(4):
        a = math.radians(k * 90)
        for r in np.arange(5.0, MAP_R - 1.0, 1.0):
            x, y = int(c + math.cos(a) * r), int(c + math.sin(a) * r)
            if k == 2:
                x -= 1
            if k == 3:
                y -= 1
            if int(r) % 2 == 0:
                p.at(x, y, ink('#24212f'), 236)
    pin(p)
    return p.image()


def radar_ring():
    """The compass ring (2026-12-09, the minimap): the metal rim, a dark band inside it where the far markers
    (north, the quest, a boss) travel, a fine lilac line round the window, and the player's arrow in the middle.
    The ring is solid from the window's edge out: it hides the corners of the map's tiles, which the text shader
    turns about the middle but cannot cut round."""
    n = RADAR
    p = canvas(n, n)
    g = p.g
    c = n / 2
    d = g.dist(c, c)
    ang = g.angle(c, c)
    t = np.cos(ang - math.radians(225))           # light from the top left
    disc = d <= 31.6
    face = d <= 27.4
    window = d <= MAP_R
    rim = disc & ~face
    band = face & ~window
    p.put(band, ink('#100e16'))
    p.put(band & (d > 23.0), ink('#0d0b12'))
    p.put(rim, RIM_MID)
    p.put(rim & (t > 0.35), RIM_HI)
    p.put(rim & (t < -0.45), RIM_LO)
    p.put(rim & (np.abs(d - 29.5) < 0.6) & (t > -0.2), mix(RIM_MID, BRASS, 0.35))
    p.put(disc & ~shrink(disc), OUT)
    p.put(face & ~shrink(face), OUT)
    # the window's edge: ink, then a lilac hairline lit from the top left
    edge = band & (d <= MAP_R + 1.0)
    p.put(edge, OUT)
    line = band & (d > MAP_R + 1.0) & (d <= MAP_R + 2.0)
    p.put(line, BRASS_FAINT)
    p.put(line & (t > 0.3), BRASS_DIM)
    # fine ticks in the band every 30 degrees, longer at the quarters
    for k in range(12):
        a = math.radians(k * 30)
        quarter = k % 3 == 0
        for r in np.arange(24.0 if quarter else 25.0, 27.0, 0.5):
            x, y = int(c + math.cos(a) * r), int(c + math.sin(a) * r)
            if 0 <= x < n and 0 <= y < n and band[y, x]:
                p.at(x, y, ink('#2f2a40') if quarter else ink('#231f30'))
    # four lilac studs on the diagonals, a forward notch at the top
    for k in range(4):
        a = math.radians(45 + 90 * k)
        sx, sy = int(round(c - 0.5 + math.cos(a) * 29.5)), int(round(c - 0.5 + math.sin(a) * 29.5))
        diamond(p, sx, sy, 1, BRASS_DIM, BRASS_HI)
    for y, half in ((0, 0), (1, 1), (2, 2), (3, 1), (4, 0)):
        for x in range(32 - 1 - half, 32 + half):
            p.at(x, y, BRASS_HI if y < 3 else BRASS_DIM)
        p.at(32 - 2 - half, y, OUT)
        p.at(32 + half, y, OUT)
    # player arrow, forward is up
    arrow = ['...o...',
             '..oho..',
             '.ohhlo.',
             '.ohhlo.',
             'ohhhllo',
             'ohooolo',
             'oo...oo']
    pal = {'o': OUT, 'h': (255, 255, 255), 'l': hx('#f6e3b4')}
    p.sprite(arrow, pal, 29, 28)
    pin(p)
    return p.image()


MARK_ART = {
    'quest': ['...o...', '..oho..', '.ohllo.', 'ohllmmo', '.olmmo.', '..omo..', '...o...'],
    'quest_up': ['...o...', '..oho..', '.ohllo.', 'ohllmmo', 'ooooooo', '.......', '.......'],
    'quest_down': ['.......', '.......', 'ooooooo', 'ohllmmo', '.olmmo.', '..omo..', '...o...'],
    'npc': ['.ooo.', 'ohllo', 'ollmo', 'olmmo', '.ooo.'],
    'party': ['.ooo.', 'ohllo', 'ollmo', 'olmmo', '.ooo.'],
    'boss': ['.ooooo.', 'ohllllo', 'ololomo', 'olllmmo', '.olomo.', '.ommmo.', '..ooo..'],
    'north': ['.ooooo.', 'oh...ho', 'ohh..ho', 'oh.h.ho', 'oh..hho', 'oh...ho', '.ooooo.'],
}
MARK_RAMPS = {'quest': GOLD, 'quest_up': GOLD, 'quest_down': GOLD, 'npc': ((40, 34, 30), (90, 80, 70),
              (170, 160, 140), (220, 210, 190), (245, 238, 220), (255, 252, 240)), 'party': TEAL, 'boss': CRIMSON,
              'north': ((10, 9, 14), (40, 36, 50), (93, 87, 116), (157, 134, 207), (207, 200, 230), (240, 236, 255))}


def marker(name):
    art = MARK_ART[name]
    rmp = MARK_RAMPS[name]
    pal = {'o': mix(rmp[0], INK, 0.3), 'y': mix(rmp[0], INK, 0.3), 'd': rmp[2], 'm': rmp[3], 'l': rmp[4], 'h': rmp[5],
           '.': None}
    if name == 'north':
        pal = {'o': OUT, 'h': BRASS_HI, 'd': BRASS_DIM}
        # dark disc behind the letter
        p = canvas(7, 7)
        fill(p, 1, 1, 5, 5, ink('#1b1824'))
        p.sprite(art, pal)
        pin(p)
        return p.image()
    p = canvas(len(art[0]), len(art))
    p.sprite(art, {k: v for k, v in pal.items() if v is not None})
    pin(p)
    return p.image()


def loc_cap(right):
    p = canvas(8, LOC_H)
    body = ink('#1b1823')
    for y in range(LOC_H):
        for x in range(8):
            edge_x = 7 - x if right else x
            if y in (0, LOC_H - 1):
                if edge_x >= 2:
                    p.at(x, y, OUT)
            elif y in (1, LOC_H - 2):
                if edge_x == 1:
                    p.at(x, y, OUT)
                elif edge_x >= 2:
                    p.at(x, y, BRASS_DIM)
            else:
                if edge_x == 0:
                    p.at(x, y, OUT)
                elif edge_x == 1:
                    p.at(x, y, BRASS_DIM)
                else:
                    p.at(x, y, body, BODY_A)
    diamond(p, 3 if not right else 4, LOC_H // 2, 2, BRASS_DIM)
    diamond(p, 3 if not right else 4, LOC_H // 2, 1, BRASS_HI, (255, 255, 255))
    pin(p)
    return p.image()


def chip_cap(right):
    p = canvas(4, CHIP_H)
    body = ink('#1b1823')
    for y in range(CHIP_H):
        for x in range(4):
            e = 3 - x if right else x
            if y in (0, CHIP_H - 1):
                if e >= 1:
                    p.at(x, y, OUT)
            elif e == 0:
                p.at(x, y, OUT)
            elif y in (1, CHIP_H - 2) or e == 1:
                p.at(x, y, BRASS_FAINT)
            else:
                p.at(x, y, body, BODY_A)
    pin(p)
    return p.image()


def chip_mid(width):
    p = canvas(64, CHIP_H)
    body = ink('#1b1823')
    for x in range(width):
        p.at(x, 0, OUT)
        p.at(x, 1, BRASS_FAINT)
        for y in range(2, CHIP_H - 2):
            p.at(x, y, body, BODY_A)
        p.at(x, CHIP_H - 2, BRASS_FAINT)
        p.at(x, CHIP_H - 1, OUT)
    return p.image()


def loc_mid(width):
    p = canvas(64, LOC_H)
    body = ink('#1b1823')
    for x in range(width):
        p.at(x, 0, OUT)
        p.at(x, 1, BRASS_DIM)
        for y in range(2, LOC_H - 2):
            p.at(x, y, body, BODY_A)
        p.at(x, LOC_H - 2, BRASS_DIM)
        p.at(x, LOC_H - 1, OUT)
    return p.image()


# ----------------------------------------------------------------------------- cards under the radar

CARD_BODY = ink('#1b1823')
CARD_WELL = ink('#0f0d15')


def card_cap(lines, right):
    """A card's end: outline, a faint lilac rim, the body, and the dark well the progress strip runs in."""
    h = CARD_H[lines - 1]
    p = canvas(CARD_CAP, h)
    for y in range(h):
        for x in range(CARD_CAP):
            e = CARD_CAP - 1 - x if right else x
            if y in (0, h - 1):
                if e >= 1:
                    p.at(x, y, OUT)
            elif e == 0:
                p.at(x, y, OUT)
            elif y == 1 or e == 1:
                p.at(x, y, BRASS_FAINT)
            elif y >= h - 3:
                p.at(x, y, CARD_WELL, 240)
            else:
                p.at(x, y, CARD_BODY, BODY_A)
    pin(p)
    return p.image()


def card_mid(lines, width):
    h = CARD_H[lines - 1]
    p = canvas(64, h)
    for x in range(width):
        p.at(x, 0, OUT)
        p.at(x, 1, BRASS_FAINT)
        for y in range(2, h - 3):
            p.at(x, y, CARD_BODY, BODY_A)
        for y in (h - 3, h - 2):
            p.at(x, y, CARD_WELL, 240)
        p.at(x, h - 1, OUT)
    return p.image()


def card_accent(lines):
    """Two-pixel bar down the inside of the left cap; white, the shader tints it in the bar family's colour."""
    h = CARD_H[lines - 1]
    p = canvas(2, h - 5)
    for y in range(h - 5):
        p.at(0, y, (255, 255, 255))
        p.at(1, y, (205, 205, 205))
    pin(p)
    return p.image()


def tiny_icons():
    """The boss-bar family icons (gen_bars.py) once more, at ascent 0 in the carrier font: 7 px, 9 px, 5 px."""
    out = []
    for name, art, colours in ICONS7:
        out.append(('tiny7_' + name, bar_icon(art, colours, 7)))
    for name, art, colours in ICONS9:
        out.append(('tiny9_' + name, bar_icon(art, colours, 9)))
    for name, art, colours, alpha in ICONS5:
        out.append(('tiny5_' + name, bar_icon(art, colours, 5, alpha)))
    return out


# ----------------------------------------------------------------------------- focus element

def focus_frame():
    """The focus element: a raised icon socket, a divider and a recessed well, in the HUD frame's materials."""
    w, h = FOCUS_W, FOCUS_H
    p = canvas(w, h)
    well = ink('#121018')
    fill(p, 1, 1, w - 2, h - 2, well, 244)
    for x in range(FOCUS_SOCKET + 1, w - 1):
        p.at(x, 1, ink('#0c0b10'))
    # socket: raised stone face, light top edge, dark bottom edge
    fill(p, 1, 1, FOCUS_SOCKET - 1, h - 2, ink('#262331'))
    for x in range(1, FOCUS_SOCKET):
        p.at(x, 1, ink('#3a3648'))
        p.at(x, h - 2, ink('#1a1822'))
    for y in range(1, h - 1):
        p.at(FOCUS_SOCKET, y, OUT)
    frame_rect(p, 0, 0, w, h)
    # lilac studs at both ends of the rails, like the status frame's corner brackets
    for x in (FOCUS_SOCKET + 2, w - 3):
        p.at(x, 0, BRASS_DIM)
        p.at(x, h - 1, BRASS_DIM)
    pin(p)
    return p.image()


def focus_marker():
    """3 x 13: a white tick with an ink outline, one pixel above and below the frame."""
    p = canvas(3, FOCUS_H + 2)
    ink = INK
    for y in range(1, FOCUS_H + 1):
        p.at(0, y, ink)
        p.at(1, y, (255, 255, 255))
        p.at(2, y, ink)
    p.at(1, 0, ink)
    p.at(1, FOCUS_H + 1, ink)
    pin(p)
    return p.image()


# ----------------------------------------------------------------------------- swing ring

def swing_ring(eighths, flash=False):
    """The ring round the crosshair that fills while the swing charges (2026-12-04): an arc of ``eighths`` / 8,
    clockwise from the top; ``flash`` is the thicker ring of the moment it turns ready. White with an ink edge,
    tinted by the shader like the focus marker."""
    p = canvas(SWING, SWING)
    c = SWING / 2.0
    r_in, r_out = (5.4, 8.2) if flash else (6.6, 8.0)
    sweep = 2.0 * math.pi * eighths / 8.0
    for y in range(SWING):
        for x in range(SWING):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            d = math.hypot(dx, dy)
            if eighths < 8 and math.atan2(dx, -dy) % (2.0 * math.pi) >= sweep:
                continue
            if r_in <= d < r_out:
                p.at(x, y, (255, 255, 255))
            elif r_in - 1.0 <= d < r_out + 0.9:
                p.at(x, y, INK, 150)
    pin(p)
    return p.image()


# ----------------------------------------------------------------------------- the gun's sights

def _inked(size, lit):
    """White where ``lit(dx, dy)`` says so (distances from the box's middle), an ink edge round it."""
    p = canvas(size, size)
    c = size / 2.0
    on = [[bool(lit(x + 0.5 - c, y + 0.5 - c)) for x in range(size)] for y in range(size)]
    for y in range(size):
        for x in range(size):
            if on[y][x]:
                p.at(x, y, (255, 255, 255))
            elif any(0 <= y + j < size and 0 <= x + i < size and on[y + j][x + i]
                     for j in (-1, 0, 1) for i in (-1, 0, 1)):
                p.at(x, y, INK, 150)
    pin(p)
    return p.image()


def gun_hip():
    """The scatter barrel's ring: four arcs with the cardinal points left open, as wide as the shot spreads."""
    def lit(dx, dy):
        d = math.hypot(dx, dy)
        a = math.degrees(math.atan2(dx, -dy)) % 90.0
        return 11.2 <= d < 12.8 and 16.0 <= a <= 74.0
    return _inked(GUN_RETICLE, lit)


def gun_aim(step):
    """The rifled barrel's ticks: four of them closing on the crosshair as the aim steadies (step 0 loose .. 4
    tight); step 5 is the lock, the ticks home and a dot in each corner."""
    inner = (10.0, 8.5, 7.0, 5.5, 4.0, 3.0)[step]
    long_ = 4.0 if step < 5 else 5.0

    def lit(dx, dy):
        ax, ay = abs(dx), abs(dy)
        if (ax < 1.0 and inner <= ay < inner + long_) or (ay < 1.0 and inner <= ax < inner + long_):
            return True
        return step == 5 and abs(ax - 6.5) < 1.0 and abs(ay - 6.5) < 1.0
    return _inked(GUN_RETICLE, lit)


def _chamber(k):
    a = math.radians(60.0 * k)
    return 4.1 * math.sin(a), -4.1 * math.cos(a)


def gun_cylinder():
    """The cylinder seen from behind: its rim, the pin, six empty chambers (ink)."""
    p = canvas(GUN_CYL, GUN_CYL)
    c = GUN_CYL / 2.0
    for y in range(GUN_CYL):
        for x in range(GUN_CYL):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            d = math.hypot(dx, dy)
            if 6.4 <= d < 7.7 or d < 0.9:
                p.at(x, y, (255, 255, 255))
            elif d < 6.4:
                hole = any(math.hypot(dx - cx, dy - cy) < 1.6 for cx, cy in (_chamber(k) for k in range(6)))
                p.at(x, y, INK, 215 if hole else 120)
            elif d < 8.3:
                p.at(x, y, INK, 150)
    pin(p)
    return p.image()


def gun_rounds(count):
    """``count`` loaded chambers, clockwise from the top: what is left in the cylinder."""
    p = canvas(GUN_CYL, GUN_CYL)
    c = GUN_CYL / 2.0
    for y in range(GUN_CYL):
        for x in range(GUN_CYL):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            if any(math.hypot(dx - cx, dy - cy) < 1.25 for cx, cy in (_chamber(k) for k in range(count))):
                p.at(x, y, (255, 255, 255))
    pin(p)
    return p.image()


def gun_hit():
    """The hit mark: four short strokes on the diagonals."""
    def lit(dx, dy):
        ax, ay = abs(dx), abs(dy)
        return abs(ax - ay) < 1.0 and 2.5 <= (ax + ay) / 2.0 < 6.0
    return _inked(GUN_HIT, lit)


GUN_BULLET = (6, 14)              # one round of the ammo row in the bottom left corner, ink outline included


def gun_bullet(loaded):
    """One round of the ammo row (Robb 2026-12-12: "unten links ... kleine Pistolenkugeln"): a copper tip on a brass
    case with a rim, in an ink outline; a spent one is the outline round a dark, empty case."""
    w, h = GUN_BULLET
    p = canvas(w, h)
    body = set()
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            if y == 1 and x in (1, w - 2):
                continue                                  # the tip's rounded top
            body.add((x, y))
    for y in range(h):
        for x in range(w):
            if (x, y) in body:
                continue
            if any((x + i, y + j) in body for i in (-1, 0, 1) for j in (-1, 0, 1)):
                p.at(x, y, INK, 230 if loaded else 150)
    copper = (hx('#7a3e1c'), hx('#b8662e'), hx('#e8a066'))     # shade, body, light
    brass = (hx('#7a5a1e'), hx('#c99a3a'), hx('#f2d27a'))
    for (x, y) in body:
        if not loaded:
            p.at(x, y, INK, 120)
            continue
        tone = copper if y <= 4 else brass
        shade = 2 if x == 1 else 0 if x == w - 2 else 1
        if y == h - 2:
            shade = 0                                     # the rim
        if y == 5:
            shade = 0                                     # where the tip sits in the case
        p.at(x, y, tone[shade])
    pin(p)
    return p.image()


def gun_art():
    """(name, image) in the order of the code points from CP_GUN (de.aetherion.items.hud.GunHud counts the same way)."""
    art = [('gun_hip', gun_hip())]
    art += [('gun_aim_%d' % k, gun_aim(k)) for k in range(6)]
    art.append(('gun_cyl', gun_cylinder()))
    art += [('gun_rounds_%d' % k, gun_rounds(k)) for k in range(1, 7)]
    art.append(('gun_hit', gun_hit()))
    art.append(('gun_bullet', gun_bullet(True)))
    art.append(('gun_bullet_spent', gun_bullet(False)))
    return art


# ----------------------------------------------------------------------------- screen art: film frame, place banner

FILI = (hx('#3a1a12'), hx('#8a5a22'), hx('#d9a441'), hx('#f6d470'), hx('#fff6cf'))   # edge, dark, gold, light, glint
EDGE_INK_A = 120


def _flip(im, h=False, v=False):
    if h:
        im = im.transpose(Image.FLIP_LEFT_RIGHT)
    if v:
        im = im.transpose(Image.FLIP_TOP_BOTTOM)
    return im


def _pinned(im):
    """as ``pin``: the advance must reach the last column whatever a flip left there"""
    a = np.asarray(im).copy()
    if a[:, -1, 3].max() == 0:
        a[a.shape[0] // 2, -1] = (0, 0, 0, 1)
    return Image.fromarray(a, 'RGBA')


def frame_corner():
    """The film frame's top left corner (the other three are flips): the frame line turning the corner at
    (2, 2), a lilac gem set on the turn, a second, shorter line inside it ending in small diamonds, and a
    quarter-round stroke that ties the two arms together."""
    n = CORNER
    p = canvas(n, n)
    ink, dark, gold, light, glint = FILI

    def stroke(x, y, c):
        if 0 <= x < n and 0 <= y < n:
            # a soft dark edge under every gold texel, so the line also reads on a bright sky
            for dx, dy in ((1, 0), (0, 1), (-1, 0), (0, -1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < n and 0 <= yy < n and p.px[yy, xx, 3] == 0:
                    p.at(xx, yy, INK, EDGE_INK_A)
            p.at(x, y, c)

    for i in range(2, n):                       # the outer line: on to the edge strips at x = 31 / y = 31
        stroke(i, 2, gold)
        stroke(2, i, gold)
    for i in range(7, 24):                      # the inner line
        stroke(i, 6, dark)
        stroke(6, i, dark)
    for cx, cy in ((25, 6), (6, 25)):           # its tips
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            stroke(cx + dx, cy + dy, light if (dx, dy) == (0, 0) else gold)
    # the quarter round from (19, 6) to (6, 19), bulging away from the corner
    for k in range(0, 91, 3):
        a = math.radians(180 + k)
        stroke(int(round(19 + 13 * math.cos(a))), int(round(19 + 13 * math.sin(a))), gold)
    stroke(10, 10, light)
    stroke(11, 10, gold)
    stroke(10, 11, gold)
    # the gem on the turn: lilac in a gold rim
    for y in range(n):
        for x in range(n):
            d = abs(x - 4) + abs(y - 4)
            if d <= 3:
                p.at(x, y, gold if d == 3 else BRASS)
            elif d == 4 and p.px[y, x, 3] < 255:
                p.at(x, y, ink)
    p.at(4, 4, BRASS_HI)
    p.at(3, 3, (255, 255, 255))
    return p.image()


def frame_edge(vertical, far):
    """A strip of the frame line, 64 x 4 (or 4 x 64): the gold line with its soft dark edge. The top and left
    strips carry it on row / column 2, the bottom and right ones (``far``) on 1, so every strip lines up with its
    corners."""
    p = canvas(4, EDGE) if vertical else canvas(EDGE, 4)
    at = 1 if far else 2
    for i in range(EDGE):
        for k, (c, a) in ((at - 1, (INK, EDGE_INK_A)), (at, (FILI[2], 255)), (at + 1, (INK, EDGE_INK_A))):
            if vertical:
                p.at(k, i, c, a)
            else:
                p.at(i, k, c, a)
    return _pinned(p.image())


def frame_pendant():
    """The ornament in the middle of the top line (the bottom one is its flip): a gem on the line, two strokes
    falling away from it to both sides, and a drop under it."""
    w, h = PENDANT
    p = canvas(w, h)
    ink, dark, gold, light, glint = FILI
    c = w // 2
    for x in range(w):                          # the line itself, a little brighter here
        p.at(x, 1, INK, EDGE_INK_A)
        p.at(x, 3, INK, EDGE_INK_A)
        p.at(x, 2, light if abs(x - c) < 12 else gold)
    for k in range(1, 15):                      # the two strokes: down one for every two out, then level
        y = 3 + min(4, (k + 1) // 2)
        for x in (c - 3 - k, c + 3 + k):
            p.at(x, y, gold if k < 12 else dark)
            if p.px[y + 1, x, 3] == 0:
                p.at(x, y + 1, INK, EDGE_INK_A)
    for y in range(h):                          # the gem and its drop
        for x in range(w):
            d = abs(x - c) + abs(y - 3)
            if d <= 3 and y >= 0:
                p.at(x, y, gold if d == 3 else BRASS)
    p.at(c, 3, BRASS_HI)
    p.at(c - 1, 2, (255, 255, 255))
    for y, half in ((8, 0), (9, 1), (10, 0)):
        for x in range(c - half, c + half + 1):
            p.at(x, y, light if (y, x) == (9, c) else gold)
    p.at(c, 11, INK, EDGE_INK_A)
    return _pinned(p.image())


def letterbox_shade():
    """The soft dark band at the top of a film (the bottom one is its flip): 256 x 32, stretched over the whole
    width, darkest at the screen edge. The text shader drops texels under a tenth, so the band cannot simply fade
    to nothing: its last rows thin out in an ordered dither instead of ending in a step."""
    p = canvas(SHADE_W, SHADE_H)
    bayer = ((0, 8, 2, 10), (12, 4, 14, 6), (3, 11, 1, 9), (15, 7, 13, 5))
    solid = SHADE_H - 10
    for y in range(SHADE_H):
        if y < solid:
            t = 1.0 - y / float(solid)
            a, density = int(round(30 + 115 * t * t)), 16
        else:
            a, density = 30, int(round(16 * (1.0 - (y - solid + 1) / 11.0)))
        for x in range(SHADE_W):
            if bayer[y % 4][x % 4] < density:
                p.at(x, y, INK, a)
    return _pinned(p.image())


def banner_shade():
    """The dark cloud behind the place banner: strongest in its middle, gone at its ends, 256 px wide and stretched
    to the banner's width. Like the letterbox shade its rim thins out in an ordered dither."""
    p = canvas(SHADE_W, BANNER_SHADE_H)
    bayer = ((0, 8, 2, 10), (12, 4, 14, 6), (3, 11, 1, 9), (15, 7, 13, 5))
    for y in range(BANNER_SHADE_H):
        fy = math.sin(math.pi * (y + 0.5) / BANNER_SHADE_H) ** 0.8
        for x in range(SHADE_W):
            fx = math.sin(math.pi * (x + 0.5) / SHADE_W) ** 1.5
            a = 140.0 * fx * fy
            if a >= 30:
                p.at(x, y, INK, int(round(a)))
            elif bayer[y % 4][x % 4] < int(16 * a / 30.0):
                p.at(x, y, INK, 30)
    return _pinned(p.image())


def banner_line():
    """One of the banner's two lines, 64 x 3: gold, brightest in the middle, fading out to both ends."""
    p = canvas(EDGE, 3)
    for x in range(EDGE):
        f = math.sin(math.pi * (x + 0.5) / EDGE)
        a = int(round(255 * min(1.0, f * 2.2)))
        if a < 40:
            continue
        p.at(x, 1, FILI[3] if f > 0.8 else FILI[2], a)
        p.at(x, 0, INK, a * 90 // 255)
        p.at(x, 2, INK, a * 90 // 255)
    return _pinned(p.image())


def banner_gem():
    """The gem in the middle of the banner's lower line: 9 x 7."""
    p = canvas(9, 7)
    for y in range(7):
        for x in range(9):
            d = abs(x - 4) + abs(y - 3)
            if d <= 3:
                p.at(x, y, FILI[2] if d == 3 else BRASS)
    p.at(4, 3, BRASS_HI)
    p.at(3, 2, (255, 255, 255))
    p.at(0, 3, FILI[2])
    p.at(8, 3, FILI[2])
    return p.image()


BURST_R = (6, 9, 12, 15)           # the level-up flare's height radius per frame, art px (drawn at twice the size)
BURST_STRETCH = 2.6                # it is that much wider than tall, so it rings the name rather than a dot
BURST_CENTRE = 19                  # the name's middle, px under the banner's top (NAME_Y 12 + half of 14)
RAYS = (63, 31)                    # the rays' box


def _ascent_for(h):
    """Ascent that puts the middle of an h px tall glyph, drawn at twice the size, on the name's middle."""
    return (h - BURST_CENTRE) // 2


def burst_ring(ry):
    """One frame of the level-up flare: a gold ellipse round the name with a soft glow inside it, thinner and
    lighter the wider it gets. Its box is (2 rx + 3) x (2 ry + 3), centred."""
    rx = ry * BURST_STRETCH
    w, h = int(2 * round(rx) + 3), 2 * ry + 3
    cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
    p = canvas(w, h)
    width = 0.95 if ry < 10 else 0.75
    for y in range(h):
        for x in range(w):
            d = math.hypot((x - cx) / rx, (y - cy) / ry)
            edge = abs(d - 1.0) * ry
            if edge <= width:
                f = 1.0 - edge / (width + 0.45)
                p.at(x, y, FILI[3] if f > 0.6 else FILI[2], int(round(255 * min(1.0, f * 1.5))))
            elif d < 1.0:
                a = int(round(80 * d ** 4))
                if a >= 14:
                    p.at(x, y, FILI[3], a)
    return p.image()


def burst_rays():
    """Rays round the level-up name: sixteen thin gold spokes on an ellipse, long and short in turn, fading
    outwards, with a clear middle so the name stays readable."""
    w, h = RAYS
    p = canvas(w, h)
    cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
    for k in range(16):
        ang = math.pi * 2 * k / 16 + math.pi / 16
        long = k % 2 == 0
        r0, r1 = 0.62, (1.0 if long else 0.82)
        steps = 60
        for i in range(steps + 1):
            t = i / steps
            r = r0 + (r1 - r0) * t
            x = cx + math.cos(ang) * r * (w / 2.0 - 1)
            y = cy + math.sin(ang) * r * (h / 2.0 - 1)
            xi, yi = int(round(x)), int(round(y))
            if 0 <= xi < w and 0 <= yi < h:
                a = int(round(230 * (1.0 - t) ** 0.8 * (1.0 if long else 0.7)))
                if a > 30:
                    p.at(xi, yi, FILI[3] if t < 0.4 else FILI[2], a)
    return p.image()


# The scroll (2026-12-12, UI pass step 2; Robb: the big card as "a pack-drawn scroll with a small countdown"). A
# sheet of the Journal's paper between two rods, in the banner's place under the top bar (shader codes 83 and 84, so
# it never scales with the GUI scale and no wall covers it). It unrolls downwards from the top rod; the words are
# text on it (Items ScreenArt.scroll mirrors the rows), the time strip under them runs down.
# 2026-12-12 (Robb: "die neuen Hinweise sind nicht an die neue Groesse angepasst, alle abgeschnitten"): the open scroll
# is wider (256, text 220 px) and grows with its words: a top piece, any number of 12 px slices, a foot. Every piece
# is drawn at its own y (the shader's code 83 takes the y in px, not in the banner's 4 px steps), so no glyph is taller
# than the 90 px the shader looks at.
SCROLL_W = 256                   # rod to rod
SCROLL_PAPER = (9, 246)          # the paper's first and last column
SCROLL_ROD = 7                   # a rod's height
SCROLL_OPEN = (0, 22, 44)        # paper px between the rods in the first frames (rolled up .. a bit open)
SCROLL_TOP_H = 34                # the open scroll's top piece: upper rod and paper down to the rule
SCROLL_SLICE = 12                # one slice of plain paper, the height of a line of words
SCROLL_FOOT_H = 19               # paper curling into the lower rod, and the rod
SCROLL_RULE_Y = 32               # the dotted rule under a one-line title, px under the scroll's top (Items ScreenArt)
SCROLL_PAGE = hx('#e3d1a4')
SCROLL_PAGE_DARK = hx('#cdb787')
SCROLL_INK_SOFT = hx('#7a5c38')
SCROLL_WOOD = (hx('#2a170e'), hx('#4a2c1c'), hx('#6b4129'), hx('#8a5a3a'))   # edge, body, light, glint


def _scroll_rod(p, y0):
    """A rod over the whole width: dark wood, lit from above, a brass cap with a knob at both ends."""
    edge, body, light, glint = SCROLL_WOOD
    for x in range(3, SCROLL_W - 3):
        p.at(x, y0, edge)
        p.at(x, y0 + 1, light)
        p.at(x, y0 + 2, glint if (x * 7) % 23 < 9 else light)
        p.at(x, y0 + 3, body)
        p.at(x, y0 + 4, body)
        p.at(x, y0 + 5, edge)
        p.at(x, y0 + 6, OUT)
    for side in (0, 1):
        for i in range(6):
            x = i if side == 0 else SCROLL_W - 1 - i
            for y in range(SCROLL_ROD):
                rim = i in (0, 5) or y in (0, 6)
                if i == 0 and y in (0, 6):
                    continue
                p.at(x, y0 + y, OUT if rim else (BRASS_HI if y == 1 else BRASS if y < 4 else RIM_MID))


def _scroll_paper(p, y_from, y_to, top, shadow_from, curl_to):
    """Paper rows y_from..y_to-1 of ``p``: a soft edge left and right, a little grain; ``shadow_from`` the row where the
    upper rod's shadow starts (None: none), ``curl_to`` the row the paper ends on, curling into the lower rod."""
    x0, x1 = SCROLL_PAPER
    for y in range(y_from, y_to):
        for x in range(x0, x1 + 1):
            e = min(x - x0, x1 - x)
            c = SCROLL_PAGE
            if e == 0:
                c = SCROLL_INK_SOFT
            elif e == 1:
                c = SCROLL_PAGE_DARK
            elif (x * 5 + (y + top) * 3) % 37 == 0:
                c = mix(SCROLL_PAGE, SCROLL_PAGE_DARK, 0.5)      # the paper's grain
            if shadow_from is not None:
                d = y - shadow_from
                if 0 <= d < 3:                                   # the upper rod's shadow on the paper
                    c = mix(c, SCROLL_INK_SOFT, (0.45, 0.25, 0.10)[d])
            if curl_to is not None:
                b = curl_to - 1 - y
                if 0 <= b < 2:                                   # the curl into the lower rod
                    c = mix(c, SCROLL_INK_SOFT, (0.30, 0.12)[b])
            p.at(x, y, c)


def scroll(open_h):
    """The scroll with ``open_h`` px of paper showing between its rods (0: rolled up): the first frames of it unrolling."""
    h = 2 * SCROLL_ROD + open_h
    p = canvas(SCROLL_W, max(h, 2 * SCROLL_ROD))
    _scroll_paper(p, SCROLL_ROD, SCROLL_ROD + open_h, 0, SCROLL_ROD, SCROLL_ROD + open_h)
    _scroll_rod(p, 0)
    _scroll_rod(p, SCROLL_ROD + open_h)
    pin(p)
    return p.image()


def scroll_top():
    """The open scroll's top: the upper rod, its shadow, the first paper."""
    p = canvas(SCROLL_W, SCROLL_TOP_H)
    _scroll_paper(p, SCROLL_ROD, SCROLL_TOP_H, 0, SCROLL_ROD, None)
    _scroll_rod(p, 0)
    pin(p)
    return p.image()


def scroll_rule():
    """The dotted rule under the title, one row: drawn where the title ends (a long title takes a second line)."""
    p = canvas(SCROLL_W, 1)
    x0, x1 = SCROLL_PAPER
    for x in range(x0 + 14, x1 - 13, 2):
        p.at(x, 0, SCROLL_INK_SOFT, 150)
    pin(p)
    return p.image()


def scroll_slice():
    """A slice of plain paper; as many as the words need are laid under the top."""
    p = canvas(SCROLL_W, SCROLL_SLICE)
    _scroll_paper(p, 0, SCROLL_SLICE, SCROLL_TOP_H, None, None)
    pin(p)
    return p.image()


def scroll_foot():
    """The open scroll's foot: the last paper curling into the lower rod."""
    p = canvas(SCROLL_W, SCROLL_FOOT_H)
    _scroll_paper(p, 0, SCROLL_FOOT_H - SCROLL_ROD, SCROLL_TOP_H, None, SCROLL_FOOT_H - SCROLL_ROD)
    _scroll_rod(p, SCROLL_FOOT_H - SCROLL_ROD)
    pin(p)
    return p.image()


SCROLL_BAR_MAX = 7               # the time bar is laid from bars of 1, 2, 4 .. 2 ** SCROLL_BAR_MAX px


def scroll_bar(width):
    """A piece of the time bar, ``width`` px wide and two rows high; the Java side lays the bar from these."""
    p = canvas(width, 2)
    for x in range(width):
        p.at(x, 0, hx('#a8590a'))
        p.at(x, 1, hx('#7a3e0a'))
    return _pinned(p.image())


def screen_art():
    """(name, image, ascent) in code point order from CP_SCREEN."""
    corner, pendant, shade, line = frame_corner(), frame_pendant(), letterbox_shade(), banner_line()
    return [
        ('screen_corner_tl', _pinned(corner), 0),
        ('screen_corner_tr', _pinned(_flip(corner, h=True)), 0),
        ('screen_corner_bl', _pinned(_flip(corner, v=True)), 0),
        ('screen_corner_br', _pinned(_flip(corner, h=True, v=True)), 0),
        ('screen_edge_top', frame_edge(False, False), 0),
        ('screen_edge_bottom', frame_edge(False, True), 0),
        ('screen_edge_left', frame_edge(True, False), 0),
        ('screen_edge_right', frame_edge(True, True), 0),
        ('screen_pendant_top', pendant, 0),
        ('screen_pendant_bottom', _pinned(_flip(pendant, v=True)), 0),
        ('screen_shade_top', shade, 0),
        ('screen_shade_bottom', _pinned(_flip(shade, v=True)), 0),
        ('banner_shade', banner_shade(), 0),
        ('banner_line_top', line, -BANNER_LINE_Y[0]),
        ('banner_line_bottom', line, -BANNER_LINE_Y[1]),
        ('banner_gem', banner_gem(), 0),
    ] + [('burst_%d' % i, burst_ring(r), _ascent_for(2 * r + 3)) for i, r in enumerate(BURST_R)] + [
        ('burst_rays', burst_rays(), _ascent_for(RAYS[1])),
        # the caption's own pieces (2026-12-06, above vanilla's held-item name): the same line, gem and cloud,
        # lifted by their ascent so they sit on the caption's 6 px grid
        ('caption_line_top', line, 3),
        ('caption_line_low', line, 0),
        ('caption_gem', banner_gem(), 2),
        ('caption_shade', banner_shade(), 8)] + [
        # 25..27 the scroll's first frames (rolled up .. a bit open), 28 its top, 29 a slice of paper, 30 its foot,
        # 31 the dotted rule, 32..39 the time bar's pieces of 1, 2, 4 .. 128 px (all at ascent 0: the shader's code 83
        # takes the y in px)
        ('scroll_%d' % i, scroll(h), 0) for i, h in enumerate(SCROLL_OPEN)] + [
        ('scroll_top', scroll_top(), 0),
        ('scroll_slice', scroll_slice(), 0),
        ('scroll_foot', scroll_foot(), 0),
        ('scroll_rule', scroll_rule(), 0)] + [
        ('scroll_bar_%d' % (1 << k), scroll_bar(1 << k), 0) for k in range(SCROLL_BAR_MAX + 1)]


# ----------------------------------------------------------------------------- shader

def palette():
    src = open(JAVA, encoding='utf-8').read()
    block = src[src.index('palette:start'):src.index('palette:end')]
    return [int(h, 16) for h in re.findall(r'0x([0-9A-Fa-f]{6})', block)]


SHADER_JSON = {
    "vertex": "rendertype_text",
    "fragment": "rendertype_text",
    "samplers": [{"name": "Sampler0"}, {"name": "Sampler2"}],
    "uniforms": [
        {"name": "ModelViewMat", "type": "matrix4x4", "count": 16,
         "values": [1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0]},
        {"name": "ProjMat", "type": "matrix4x4", "count": 16,
         "values": [1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0]},
        {"name": "ColorModulator", "type": "float", "count": 4, "values": [1.0, 1.0, 1.0, 1.0]},
        {"name": "FogStart", "type": "float", "count": 1, "values": [0.0]},
        {"name": "FogEnd", "type": "float", "count": 1, "values": [1.0]},
        {"name": "FogColor", "type": "float", "count": 4, "values": [0.0, 0.0, 0.0, 0.0]},
        {"name": "FogShape", "type": "int", "count": 1, "values": [0]},
        {"name": "ScreenSize", "type": "float", "count": 2, "values": [1.0, 1.0]}
    ] + ([{"name": "GameTime", "type": "float", "count": 1, "values": [0.0]}] if WITH_ANIM else [])
}


def pages_block():
    """bool aetherion_page(vec4): is this one of the skill pages' colours (skilltree-art.json)?"""
    colours = []
    if os.path.exists(SKILLTREE_ART):
        with open(SKILLTREE_ART, encoding='utf-8') as f:
            for value in sorted(set(json.load(f)['colours'].values())):
                v = int(value.lstrip('#'), 16)
                colours.append((v >> 16 & 255, v >> 8 & 255, v & 255))
    # the Journal's own inks (tools/journal_anim.py): the way on the strip under a sub-page is written in two more
    for rgb in sorted(journal_anim.page_colour(c) for c in journal_anim.TINTS.values()):
        if rgb not in colours:
            colours.append(rgb)
    tests = ' ||\n        '.join('c == ivec3(%d, %d, %d)' % rgb for rgb in colours) or 'false'
    return '''// aetherion-pages:begin  (gen_carrier.py; the colours are skilltree-art.json's, gen_skill_tree_art.py)
// The skill pages (de.aetherion.items.skill.tree) fill the whole window, the player's inventory area included, and
// vanilla draws its "Inventory" label after the title, over the page. Every glyph of a page has one of these colours
// (no other text uses them); main() lifts such a glyph of a GUI title (orthographic, pose z 0) one unit towards the
// viewer, so the label, drawn later at z 0, fails the depth test behind the page's opaque art. The book kit's pages
// (Journal, its sub-menus, the DEV menu) go out in the same colours (de.aetherion.core.api.PageMotion.lifted) and
// hide the label behind their frame the same way. Plain menus keep it.
bool aetherion_page(vec4 col) {
    ivec3 c = ivec3(round(col.rgb * 255.0));
    return %s;
}
// aetherion-pages:end''' % tests


def shader(pal):
    entries = ',\n    '.join('vec3(%.4f, %.4f, %.4f)' % ((c >> 16 & 255) / 255, (c >> 8 & 255) / 255, (c & 255) / 255)
                            for c in pal)
    return f'''#version 150

#moj_import <fog.glsl>

// Vanilla rendertype_text plus the Aetherion HUD (AetherionItems/tools/gen_carrier.py).
// The HUD is the title of the first boss bar (text y = 3). Its glyphs are coloured (76, 4 * code, b):
//   code  0..39  status frame, top left; y += 2 * code; b = palette index
//   code 40..63  radar block, top right; state = (code - 40) / 8 pushes it under the vanilla effect icons
//                (top at 3 / 27 / 52 GUI px), part = (code - 40) % 8: 0 disc, 1 marker (y = b - 64),
//                2..7 a label row at y = 66 + 4 * (part - 2).
// or (77, 64 * state + palette, y): the cards under the radar, y px below the radar block's top (same state);
//   state 3: the left column under the status tile (the notes), y px under the tile's top;
// or (78, palette, y + 128): the focus element, y px from the middle of the screen, centred like the crosshair;
// or (80 + state, turn, y + 64): a tile of the minimap inside the compass (state as for the radar block): it lies
//   y px under the radar block's top at the pen's x, then is turned by turn / 256 of a full turn about the
//   compass's middle, so the map turns with the player's view; the compass ring is drawn over the tiles;
// or (79, 16 * mode + p, 64 * fade + palette): the screen art. fade 0..3 draws it at 100 / 75 / 50 / 25 %.
//   mode 0..3   a corner of the screen (tl, tr, bl, br), SCREEN_INSET px in; p moves it 4 * p px inwards (down
//               from the top, up from the bottom): the film frame's corners
//   mode 4, 5   the top / bottom edge: a 64 px strip drawn round x = 0, stretched between the corners
//   mode 6, 7   the left / right edge: a 64 px tall strip, stretched between the corners
//   mode 8, 9   the middle of the top / bottom edge (y as for the corners): the frame's pendants. Mode 9 with
//               p >= 4 is the caption and the bottom line: SCREEN_INSET + 6 * p GUI px (not art px) over the
//               bottom, so they keep clear of vanilla's held-item name (59..50 GUI px up) at every GUI scale
//   mode 10     the place banner, BANNER_TOP GUI px under the top of the screen, 4 * p px down
//   mode 11     the same at twice the size (the place's name)
//   mode 12     a strip of the banner drawn round x = 0, stretched to (p + 1) / 16 of the banner's width
//   mode 15     the banner's shade: a 256 px strip drawn round x = 0, stretched like mode 12
//   mode 13, 14 the letterbox shade at the top / bottom (a 256 px strip drawn round x = 0), over the whole width,
//               slid in by p / 15
// or (83, y, 64 * fade + palette): the scroll's pieces and words, centred, y px under BANNER_TOP (y is the glyph's
//   own top; vanilla text sits 7 px higher than its y, as in the banner), fade as for the screen art.
// Cards, the focus element and the banner also carry vanilla-font text (its glyph tops sit at GUI y 3, those of
// accented letters such as the German umlauts at y 0).
// The HUD is drawn at eff screen px per art px: the GUI scale, capped by the screen size, so a huge GUI
// scale does not blow it up. Their drop shadows (19 or 20, code, b / 4) are dropped. Only vertices at GUI y -1.5..100
// are looked at: the title's glyphs reach from y 0 (an accented letter) to y 93 (the tallest frame plate). Everything
// else is vanilla, apart from the skill pages (the aetherion-pages block''' + (
        ', and their transitions in the aetherion-anim block, tools/tree_anim.py' if WITH_ANIM else '') + f''').

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform vec2 ScreenSize;
''' + ('uniform float GameTime;\n' if WITH_ANIM else '') + '''
out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
''' + ('out float aeWipe;\n' if WITH_ANIM else '') + f'''
// aetherion-hud:begin  (newer_clients.py copies this block into the shaders of newer clients)
const int PAL_N = {len(pal)};
const vec3 PALETTE[PAL_N] = vec3[](
    {entries}
);

const float MARGIN = 3.0;
const float RADAR = {float(RADAR):.1f};
const float SCREEN_INSET = {float(SCREEN_INSET):.1f};
const float CORNER = {float(CORNER):.1f};
const float SHADE_H = {float(SHADE_H):.1f};
const float SHADE_W = {float(SHADE_W):.1f};
const float BANNER_W = {float(BANNER_W):.1f};
const float BANNER_TOP = {float(BANNER_TOP):.1f};

// Moves and recolours one vertex of a HUD carrier glyph (pos and col start as Position and Color).
// Returns true for the drop shadow of a carrier glyph: that vertex is not drawn.
bool aetherion_hud(inout vec3 pos, inout vec4 col) {{
    if (ProjMat[3][3] != 1.0 || ProjMat[2][3] != 0.0 || pos.y <= -1.5 || pos.y >= 100.0) {{
        return false;
    }}
    ivec3 c = ivec3(round(col.rgb * 255.0));
    if ((c.r == 19 || c.r == 20) && c.g < 64) {{
        return true;
    }}
    if ((c.r != 76 || (c.g & 3) != 0) && (c.r < 77 || c.r > 83)) {{
        return false;
    }}
    int code = c.g >> 2;
    float guiW = 2.0 / ProjMat[0][0];
    // ScreenSize is 0 (or junk) where a client does not hand it to this shader: then draw at GUI scale.
    bool sized = ScreenSize.x > 0.5 && ScreenSize.y > 0.5 && ScreenSize.x < 32768.0 && ScreenSize.y < 32768.0;
    float gui = sized ? max(1.0, floor(ScreenSize.x / guiW + 0.5)) : 1.0;
    sized = sized && gui <= 16.0;
    gui = sized ? gui : 1.0;
    float eff = sized ? clamp(floor(min(ScreenSize.y / 320.0, ScreenSize.x / 520.0)), 1.0, gui) : gui;
    float k = eff / gui;
    float startX = floor(ceil(guiW - 0.01) * 0.5);
    vec2 local = vec2(pos.x - startX, pos.y - 10.0);
    if (c.r == 77) {{
        // a card under the radar: same right margin, same steps under the effect icons;
        // state 3: the left column under the status tile (the notes), y px under the tile's top
        int cardState = c.g / 64;
        col.rgb = PALETTE[min(c.g - cardState * 64, PAL_N - 1)];
        if (cardState == 3) {{
            pos.x = (MARGIN + local.x) * k;
            pos.y = (MARGIN + local.y + float(c.b)) * k;
            return false;
        }}
        float cardTop = cardState == 0 ? 3.0 : (cardState == 1 ? 27.0 : 52.0);
        float cardLeft = floor(guiW * gui / eff + 0.001) - MARGIN - RADAR;
        pos.x = (cardLeft + local.x) * k;
        pos.y = cardTop + (local.y + float(c.b)) * k;
        return false;
    }}
    if (c.r >= 80 && c.r <= 82) {{
        // a minimap tile: placed in the radar block, then turned about the compass's middle
        int mapState = c.r - 80;
        float mapTop = mapState == 0 ? 3.0 : (mapState == 1 ? 27.0 : 52.0);
        float mapLeft = floor(guiW * gui / eff + 0.001) - MARGIN - RADAR;
        vec2 v = vec2(local.x, local.y + float(c.b) - 64.0) - vec2(RADAR * 0.5);
        float turn = float(c.g) * 0.02454369;
        float cs = cos(turn);
        float sn = sin(turn);
        v = vec2(v.x * cs - v.y * sn, v.x * sn + v.y * cs) + vec2(RADAR * 0.5);
        col.rgb = vec3(1.0);
        pos.x = (mapLeft + v.x) * k;
        pos.y = mapTop + v.y * k;
        return false;
    }}
    if (c.r == 78) {{
        // the focus element, centred on the screen like the crosshair
        col.rgb = PALETTE[min(c.g, PAL_N - 1)];
        float guiH = -2.0 / ProjMat[1][1];
        float midX = floor(guiW * gui / eff * 0.5 + 0.001);
        float midY = floor(guiH * gui / eff * 0.5 + 0.001);
        pos.x = (midX + local.x) * k;
        pos.y = (midY + local.y + float(c.b) - 128.0) * k;
        return false;
    }}
    if (c.r == 83) {{
        // the scroll (the big card): pieces and words at their own y, centred, under the banner's top
        int scrollFade = c.b / 64;
        col.rgb = PALETTE[min(c.b - scrollFade * 64, PAL_N - 1)];
        col.a *= 1.0 - 0.25 * float(scrollFade);
        float scrollMid = floor(floor(guiW * gui / eff + 0.001) * 0.5);
        pos.x = (scrollMid + local.x) * k;
        pos.y = BANNER_TOP + (float(c.g) + local.y) * k;
        return false;
    }}
    if (c.r == 79) {{
        // the screen art: the film frame and the place banner
        int mode = c.g / 16;
        float p = float(c.g - mode * 16);
        int fade = c.b / 64;
        col.rgb = PALETTE[min(c.b - fade * 64, PAL_N - 1)];
        col.a *= 1.0 - 0.25 * float(fade);
        float guiH = -2.0 / ProjMat[1][1];
        float artW = floor(guiW * gui / eff + 0.001);
        float artH = floor(guiH * gui / eff + 0.001);
        float midX = floor(artW * 0.5);
        float gap = SCREEN_INSET + CORNER;
        vec2 art;
        if (mode < 4) {{
            art.x = (mode == 0 || mode == 2) ? SCREEN_INSET + local.x : artW - SCREEN_INSET + local.x;
            art.y = mode < 2 ? SCREEN_INSET + 4.0 * p + local.y : artH - SCREEN_INSET - 4.0 * p + local.y;
        }} else if (mode < 6) {{
            art.x = artW * 0.5 + local.x * (artW - 2.0 * gap) / 64.0;
            art.y = mode == 4 ? SCREEN_INSET + 4.0 * p + local.y : artH - SCREEN_INSET - 4.0 * p + local.y;
        }} else if (mode < 8) {{
            art.x = mode == 6 ? SCREEN_INSET + local.x : artW - SCREEN_INSET + local.x;
            art.y = artH * 0.5 + (local.y - 32.0) * (artH - 2.0 * gap) / 64.0;
        }} else if (mode < 10) {{
            art.x = midX + local.x;
            art.y = mode == 8 ? SCREEN_INSET + 4.0 * p + local.y : artH - SCREEN_INSET - 4.0 * p + local.y;
            if (mode == 9 && p > 3.5) {{
                art.y = artH - (SCREEN_INSET + 6.0 * p) / k + local.y;
            }}
        }} else if (mode < 13 || mode == 15) {{
            bool strip = mode == 12 || mode == 15;
            float size = mode == 11 ? 2.0 : 1.0;
            float wide = strip ? (p + 1.0) / 16.0 * BANNER_W / (mode == 15 ? SHADE_W : 64.0) : size;
            art.x = midX + local.x * wide;
            art.y = BANNER_TOP / k + (strip ? 0.0 : 4.0 * p) + local.y * size;
        }} else {{
            float slid = (15.0 - p) / 15.0 * SHADE_H;
            art.x = artW * 0.5 + local.x * (artW + 2.0) / SHADE_W;
            art.y = mode == 13 ? local.y - slid : artH - SHADE_H + local.y + slid;
        }}
        pos.xy = art * k;
        return false;
    }}
    col.rgb = PALETTE[min(c.b, PAL_N - 1)];
    if (code < 40) {{
        local.y += float(code) * 2.0;
        pos.xy = (vec2(MARGIN) + local) * k;
    }} else {{
        int part = (code - 40) - ((code - 40) / 8) * 8;
        int state = (code - 40) / 8;
        float top = state == 0 ? 3.0 : (state == 1 ? 27.0 : 52.0);
        if (part == 1) {{
            local.y += float(c.b) - 64.0;
            col.rgb = vec3(1.0);
        }} else if (part >= 2) {{
            local.y += 66.0 + 4.0 * float(part - 2);
        }}
        float left = floor(guiW * gui / eff + 0.001) - MARGIN - RADAR;
        pos.x = (left + local.x) * k;
        pos.y = top + local.y * k;
    }}
    return false;
}}
// aetherion-hud:end

''' + pages_block() + ('\n\n' + tree_anim.VSH_BLOCK if WITH_ANIM else '') + '''

void main() {
    vec3 pos = Position;
    vec4 col = Color;
    bool drop = aetherion_hud(pos, col);
    if (ProjMat[3][3] == 1.0 && ProjMat[2][3] == 0.0 && abs(pos.z) < 0.01 && aetherion_page(Color)) {
        pos.z += 1.0;
    }
''' + ('''    float wipe;
    drop = aetherion_anim(pos, col, wipe) || drop;
''' if WITH_ANIM else '') + '''    gl_Position = drop ? vec4(2.0, 2.0, 2.0, 1.0) : ProjMat * ModelViewMat * vec4(pos, 1.0);

    vertexDistance = fog_distance(pos, FogShape);
    vertexColor = col * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
''' + ('    aeWipe = wipe;\n' if WITH_ANIM else '') + '''}
'''


# ----------------------------------------------------------------------------- font json

def spaces():
    adv = {}
    for i in range(8):
        adv[chr(NEG_SPACE + i)] = -(1 << i)
        adv[chr(POS_SPACE + i)] = 1 << i
    return {'type': 'space', 'advances': adv}


def rows_of(cps, cols):
    out_rows = []
    for i in range(0, len(cps), cols):
        out_rows.append(''.join(chr(c) for c in cps[i:i + cols]))
    return out_rows


def main():
    tex = ('assets', 'aetherion', 'textures', 'font', 'carrier')
    ref = 'aetherion:font/carrier/'
    prov = [spaces()]

    def bitmap(name, im, cp, ascent=0):
        im.save(out(*tex, name + '.png'))
        prov.append({'type': 'bitmap', 'file': ref + name + '.png', 'ascent': ascent, 'height': im.height,
                     'chars': [chr(cp)]})

    for rows in range(4):
        bitmap('plate_%d' % rows, plate(rows), CP_PLATE + rows, ascent=CORNER_BLEED)
    bitmap('crest', crest(), CP_CREST)
    for i, kind in enumerate(FRAMES):
        bitmap('frame_' + kind, bar_frame(kind), CP_FRAME + i)
    for i, name in enumerate(ICONS):
        im = icon(name)
        im.save(out(*tex, 'icon_' + name + '.png'))
        for phase, base in enumerate(CP_ICON):
            prov.append({'type': 'bitmap', 'file': ref + 'icon_' + name + '.png', 'ascent': -phase, 'height': 7,
                         'chars': [chr(base + i)]})
    for kind, base in CP_FILL.items():
        for b in range(7):
            bitmap('fill_%s_%d' % (kind, 1 << b), fill_strip(kind, 1 << b), base + b, ascent=-1)
    bitmap('radar', radar(), CP_RADAR)
    bitmap('radar_ring', radar_ring(), CP_RING)
    for i, name in enumerate(MARKERS):
        bitmap('mark_' + name, marker(name), CP_MARK + i)
    for k in range(8):
        bitmap('way_%d' % k, arrow(k), CP_ARROW + k)
    bitmap('loc_left', loc_cap(False), CP_LOC, ascent=-2)
    bitmap('loc_right', loc_cap(True), CP_LOC + 1, ascent=-2)
    for b in range(7):
        bitmap('loc_mid_%d' % (1 << b), loc_mid(1 << b), CP_LOC + 2 + b, ascent=-2)
    bitmap('chip_left', chip_cap(False), CP_CHIP, ascent=-2)
    bitmap('chip_right', chip_cap(True), CP_CHIP + 1, ascent=-2)
    for b in range(7):
        bitmap('chip_mid_%d' % (1 << b), chip_mid(1 << b), CP_CHIP + 2 + b, ascent=-2)
    # cards under the radar and the focus element (ascent 0: their y comes whole from the colour)
    for lines, base in enumerate(CP_CARD, start=1):
        bitmap('card%d_left' % lines, card_cap(lines, False), base)
        bitmap('card%d_right' % lines, card_cap(lines, True), base + 1)
        for b in range(7):
            bitmap('card%d_mid_%d' % (lines, 1 << b), card_mid(lines, 1 << b), base + 2 + b)
        bitmap('card%d_accent' % lines, card_accent(lines), CP_ACCENT[lines - 1])
    bitmap('focus_frame', focus_frame(), CP_FOCUS)
    bitmap('focus_marker', focus_marker(), CP_MARKER)
    for k in range(9):
        bitmap('swing_%d' % k, swing_ring(k), CP_SWING + k)
    bitmap('swing_flash', swing_ring(8, flash=True), CP_SWING + 9)
    for i, (name, im, ascent) in enumerate(screen_art()):
        bitmap(name, im, CP_SCREEN + i, ascent=ascent)
    for i, (name, im) in enumerate(gun_art()):
        bitmap(name, im, CP_GUN + i)
    tiny = tiny_icons()
    assert len(tiny) <= 32, 'tiny icons overflow their block'
    for i, (name, im) in enumerate(tiny):
        bitmap(name, im, CP_TINY + i)

    small = dict(SMALL)
    big = dict(BIG)
    big.update(BIG_EXTRA)
    for name, font, core_h, bases in (('small', small, 5, CP_SMALL), ('big', big, 7, CP_BIG)):
        for top, base in enumerate(bases):
            im, cw, ch = text_sheet(font, core_h, top)
            im.save(out(*tex, '%s_%d.png' % (name, top)))
            cps = [base + (c - 0x20) if (chr(c) in font and chr(c) != ' ') else 0 for c in range(0x20, 0x80)]
            prov.append({'type': 'bitmap', 'file': ref + '%s_%d.png' % (name, top), 'ascent': 0, 'height': ch,
                         'chars': rows_of(cps, 16)})

    with open(out('assets', 'aetherion', 'font', 'carrier.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'providers': prov}, f, indent=1)

    core = ('assets', 'minecraft', 'shaders', 'core')
    with open(out(*core, 'rendertype_text.vsh'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(shader(palette()))
    with open(out(*core, 'rendertype_text.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(SHADER_JSON, f, indent=4)
    if WITH_ANIM:
        with open(out(*core, 'rendertype_text.fsh'), 'w', encoding='utf-8', newline='\n') as f:
            f.write(tree_anim.FSH)
    elif os.path.exists(out(*core, 'rendertype_text.fsh')):
        os.remove(out(*core, 'rendertype_text.fsh'))   # vanilla's fragment shader
    for gone in ('position_tex.vsh', 'position_tex.fsh'):
        if os.path.exists(out(*core, gone)):
            os.remove(out(*core, gone))

    bar = out('assets', 'minecraft', 'textures', 'gui', 'sprites', 'boss_bar', 'blue_background.png')
    im = Image.open(bar).convert('RGBA')
    a = np.asarray(im).copy()
    # The carrier's own bar is BLUE and empty: its background is simply clear. (Until 2026-12-04 it was marked
    # with alpha 253 and dropped by a position_tex shader at the top slot only; after a pack push in the middle of a
    # session that shader stopped hiding it on Robb's client and a blue bar stood at the top of the screen. A clear
    # texture cannot fail that way. No real bar is BLUE any more: HudTop and HudFocus turn BLUE into WHITE.)
    a[..., 3] = 0
    Image.fromarray(a, 'RGBA').save(bar)
    print('carrier font: %d providers' % len(prov))


if __name__ == '__main__':
    main()
