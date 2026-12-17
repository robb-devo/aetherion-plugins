"""The Foraging Isle's family of world props (2026-12-17), for the rebuilt Foraging Isle (AetherionForaging/tools/isle):
the isle's own lamps (a jar of fireflies hanging from a crooked branch staff), a split-log bench, the names the isle
wears (burnt into live-edge boards), finger boards for its places and the trades' signs, and the things its places
are noted with: the Old Heart's sapling and the rite table at the Wayshrine, the Lumber Board, a log sledge, the
signal horn on Frostpine, the bamboo camp's drying rack and fire pit, the resin tappers' bench and pots, the stilt
house's nets, the Petal shrine's bell, the root seal of Heartroot Hollow, Old Wren's cot and staffs. Then what the
foresters leave along the ways: a stump with its axe, a sawhorse, a stack of cut lengths, a forest's name post.

gen_world_props.py builds them with the rest (codes 9400..9599 on minecraft:turtle_scute) and checks them with the
same rules; this file only holds their shapes and textures. The helpers are the main island's (main_props.py).

Model space as in gen_world_props.py: 16 px = 1 block, every coordinate inside -16..32, element rotations only by
-45/-22.5/0/22.5/45 (about one axis, through any origin; the right-hand rule: +22.5 about z leans an upright's top
towards -x, about x towards +z). A prop faces +z. Tall props have their foot at y = -16 (FOOT), low ones at y = 0.
Things on a wall have the wall behind them at z = 0; things that hang have the beam over them at y = 16.

Robb, 2026-12-16: furniture and objects are never built from blocks, always props; many and clean, but not so many
that anything lags. One model is one thing, all of them static.
"""
import math
import random

import main_props as M
from gen_hub_props import face_box, tiled

B, R, octo, ring, drum, lying, lying_z, tilt = M.B, M.R, M.octo, M.ring, M.drum, M.lying, M.lying_z, M.tilt
plate, sprite_x, sprite_z = M.plate, M.sprite_x, M.sprite_z
SEAT_TOP = M.SEAT_TOP

BARK = 'minecraft:block/dark_oak_log'
BARK_TOP = 'minecraft:block/dark_oak_log_top'
OAK_BARK = 'minecraft:block/oak_log'
OAK_TOP = 'minecraft:block/oak_log_top'
SPRUCE_BARK = 'minecraft:block/spruce_log'
SPRUCE_TOP = 'minecraft:block/spruce_log_top'
STRIPPED = 'minecraft:block/stripped_oak_log'
STRIPPED_TOP = 'minecraft:block/stripped_oak_log_top'
STRIPPED_SPRUCE = 'minecraft:block/stripped_spruce_log'
STRIPPED_DARK = 'minecraft:block/stripped_dark_oak_log'
PLANK = 'minecraft:block/spruce_planks'
OAK_PLANK = 'minecraft:block/oak_planks'
DARK = 'minecraft:block/dark_oak_planks'
MANGROVE = 'minecraft:block/stripped_mangrove_log'
MANGROVE_BARK = 'minecraft:block/mangrove_log'
MANGROVE_TOP = 'minecraft:block/mangrove_log_top'
BAMBOO = 'minecraft:block/bamboo_block'
BAMBOO_TOP = 'minecraft:block/bamboo_block_top'
BAMBOO_STRIP = 'minecraft:block/stripped_bamboo_block'
ACACIA = 'minecraft:block/stripped_acacia_log'
ACACIA_BARK = 'minecraft:block/acacia_log'
ACACIA_PLANK = 'minecraft:block/acacia_planks'
BIRCH_BARK = 'minecraft:block/birch_log'
BIRCH = 'minecraft:block/stripped_birch_log'
MOSS = 'minecraft:block/moss_block'
MOSSY = 'minecraft:block/mossy_cobblestone'
COBBLE = 'minecraft:block/cobblestone'
STONE = 'minecraft:block/stone_bricks'
CHISELED = 'minecraft:block/chiseled_stone_bricks'
SMOOTH = 'minecraft:block/smooth_stone'
ANDESITE = 'minecraft:block/polished_andesite'
TUFF = 'minecraft:block/tuff'
CALCITE = 'minecraft:block/calcite'
CLAY = 'minecraft:block/terracotta'
CLAY_LIGHT = 'minecraft:block/white_terracotta'
CLAY_BROWN = 'minecraft:block/brown_terracotta'
IRON = 'minecraft:block/polished_blackstone'
STEEL = 'minecraft:block/iron_block'
AZALEA = 'minecraft:block/azalea_leaves'
BLOOM = 'minecraft:block/flowering_azalea_leaves'
PODZOL = 'minecraft:block/podzol_top'
ROOTED = 'minecraft:block/rooted_dirt'
RED = 'minecraft:block/red_wool'
WHITE = 'minecraft:block/white_wool'
YELLOW = 'minecraft:block/yellow_wool'
LEATHER = 'minecraft:block/brown_wool'
HAY = 'minecraft:block/hay_block_side'
COAL = 'minecraft:block/coal_block'
MUD = 'minecraft:block/packed_mud'
FIRE = 'minecraft:block/campfire_fire'
FIRE_LOG = 'minecraft:block/campfire_log_lit'
SNOW = 'minecraft:block/snow'
CAP_BROWN = 'minecraft:block/brown_mushroom_block'
CAP_RED = 'minecraft:block/red_mushroom_block'
STEM = 'minecraft:block/mushroom_stem'

# ------------------------------------------------------------------------------------------------------- names
# The names the isle wears: (lines, style). hang: a live-edge board on two cords under a beam (gates, the lift);
# wall: the same board pegged flat to a wall; rail: standing on two pegs on a bridge's rail; post: nailed to its
# own stake beside a way (the updrafts, the return pad). Burnt in capitals, in the language of the world.
NAMES = {
    'rangers_gate': (('THE', "RANGER'S", 'GATE'), 'wall'),
    'root_arch': (('THE ROOT', 'ARCH'), 'hang'),
    'let_down': (('THE', 'LET-DOWN', 'BRIDGE'), 'hang'),
    'crown_bridge': (('CROWN', 'BRIDGE'), 'rail'),
    'petal_bridge': (('PETAL', 'BRIDGE'), 'wall'),
    'shrine_footbridge': (('SHRINE', 'FOOTBRIDGE'), 'rail'),
    'chimney_footbridge': (('CHIMNEY', 'FOOTBRIDGE'), 'rail'),
    'spill_bridge': (('SPILL', 'BRIDGE'), 'wall'),
    'ember_lift': (('THE EMBER', 'LIFT'), 'post'),
    'leap': (('TO', "FORAGER'S", 'LEAP'), 'post'),
    'sunscar_draft': (('SUNSCAR', 'DRAFT'), 'post'),
    'gloam_chimney': (('GLOAM', 'CHIMNEY'), 'post'),
    'heart_draft': (('HEART', 'DRAFT'), 'post'),
    # the forests' own names, on the posts where their ways come in (the detail pass)
    'elderwood': (('ELDERWOOD', 'VALE'), 'post'),
    'frostpine': (('FROSTPINE', 'RIDGE'), 'post'),
    'crown': (('CANOPY', 'CROWN'), 'post'),
    'sunscar': (('SUNSCAR', 'MESA'), 'post'),
    'gloamwood': (('GLOAMWOOD', 'HOLLOW'), 'post'),
    'brinefall': (('BRINEFALL',), 'post'),
    'blossom': (('BLOSSOM', 'SHELF'), 'post'),
    'old_heart': (('THE OLD', 'HEART'), 'post'),
}
STYLES = ('hang', 'wall', 'rail', 'post')
BOARDS = {
    # a finger board's destination on the Foraging Isle: its picture
    'sawyers': 'minecraft:item/iron_axe', 'wayshrine': 'minecraft:item/candle',
    'gate': 'minecraft:item/bow', 'leap': 'minecraft:item/golden_axe', 'lodge': 'minecraft:item/campfire',
    'prow': 'minecraft:item/spyglass', 'lift': 'minecraft:item/blaze_powder', 'vale': 'minecraft:block/dark_oak_sapling',
    'woodwright': 'minecraft:item/wooden_axe', 'horn': 'minecraft:item/goat_horn',
}
BOARDS_FORKS = {
    # the forks' boards (the wayside's signposts, 2026-12-17; after the first ten so no code moves)
    'draft': 'minecraft:item/feather', 'ledger': 'minecraft:item/writable_book', 'camp': 'minecraft:item/bamboo',
    'stilts': 'minecraft:block/mangrove_propagule', 'shrine': 'minecraft:block/pink_petals',
    'heart': 'minecraft:block/oak_sapling', 'arch': 'minecraft:block/hanging_roots', 'letdown': 'minecraft:item/lead',
}
SIGNS = {
    # the trades' hanging signs (children of the main island's shop sign)
    'woodwright': 'minecraft:item/wooden_axe', 'ledger': 'minecraft:item/writable_book',
    'stilthouse': 'minecraft:block/mangrove_propagule', 'lumber': 'minecraft:item/iron_axe',
}

_NAMES = (
    # the lamps and the bench
    ['fo_lamp', 'fo_lamp_wall', 'fo_lamp_hang', 'fo_lamp_stand', 'fo_bench']
    # the names and the ways
    + ['fo_name_' + n for n in NAMES] + ['board_fo_' + b for b in BOARDS] + ['sign_fo_' + s for s in SIGNS]
    # the places' things
    + ['fo_cot', 'fo_staff_stand', 'fo_drying_rack', 'fo_fire_pit', 'fo_heart_sapling', 'fo_rite_table',
       'fo_log_sledge', 'fo_lumber_board', 'fo_nets', 'fo_resin_pots', 'fo_root_seal', 'fo_shrine_bell',
       'fo_signal_horn', 'fo_tapping_bench']
    # along the ways
    + ['fo_axe_stump', 'fo_sawhorse', 'fo_cut_lengths', 'fo_mushroom_basket', 'fo_bird_box', 'fo_trail_cairn']
    # the forks' signpost boards
    + ['board_fo_' + b for b in BOARDS_FORKS]
)
CODES = {name: 9400 + i for i, name in enumerate(_NAMES)}
assert max(CODES.values()) <= 9599
FOOT = {'fo_lamp': -16}


# ----------------------------------------------------------------------------------------------------- helpers
def _mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


def stem(x, y, z, length, w, tex, axis=None, angle=0.0, d=None):
    """An upright of width w (depth d) standing from the middle of its foot (x, y, z), leaning by `angle` about
    `axis` through the foot. Returns (element, the middle of its top)."""
    d = w if d is None else d
    e = B(x - w / 2.0, y, z - d / 2.0, x + w / 2.0, y + length, z + d / 2.0, tex,
          r=R(angle, axis, x, y, z) if angle else None)
    a = math.radians(angle)
    if axis == 'z' and angle:
        top = (x - length * math.sin(a), y + length * math.cos(a), z)
    elif axis == 'x' and angle:
        top = (x, y + length * math.cos(a), z + length * math.sin(a))
    else:
        top = (x, y + length, z)
    return e, top


def jar(cx, cz, y0=0.0, k=1.0, top=None):
    """The isle's lantern: a jar of fireflies (green-gold glass, lit from within), a turned wooden foot and stopper,
    twine round its neck. Standing on y0, or (top given) hanging from a cord whose end is at `top`. k scales it.
    Returns (elements, the middle of the glass)."""
    hb, hg, hn, hl, hk, ht = 0.8 * k, 6.0 * k, 0.9 * k, 1.1 * k, 0.8 * k, 2.0 * k
    if top is not None:
        y0 = top - (hb + hg + hn + hl + hk + ht)
    y = y0
    els = drum(cx, cz, 2.9 * k, y, y + hb, '#l', '#l')
    y += hb
    glass = drum(cx, cz, 3.1 * k, y, y + hg, '#g', '#g')
    mid = y + hg / 2.0
    y += hg
    glass += drum(cx, cz, 2.2 * k, y, y + hn, '#g')
    for e in glass:
        e['shade'] = False
    els += glass
    els += drum(cx, cz, 2.45 * k, y + 0.15 * k, y + hn - 0.15 * k, '#r')
    y += hn
    els += drum(cx, cz, 2.7 * k, y, y + hl, '#l', '#l')
    y += hl
    els.append(B(cx - 0.7 * k, y, cz - 0.7 * k, cx + 0.7 * k, y + hk, cz + 0.7 * k, '#l'))
    y += hk
    if top is not None:
        els.append(B(cx - 0.3 * k, y, cz - 0.3 * k, cx + 0.3 * k, top, cz + 0.3 * k, '#r'))
    return els, (cx, mid, cz)


JAR_TEX = {'g': 'aetherion:item/world/fo_firefly_glass', 'l': DARK}


def leaves(rng, spots, texes, size=(3.0, 4.6)):
    """Clusters of leaves: one box each round its spot, a little turned."""
    out = []
    for (x, y, z) in spots:
        s = rng.uniform(*size)
        out.append(B(round(x - s / 2, 2), round(y - s / 2, 2), round(z - s / 2, 2), round(x + s / 2, 2),
                     round(y + s / 2, 2), round(z + s / 2, 2), rng.choice(texes),
                     r=R(rng.choice((0, 22.5, -22.5, 45)), 'y', round(x, 2), round(y, 2), round(z, 2))))
    return out


# ---------------------------------------------------------------------------------------------------- textures
MOTES = {(3, 4), (11, 3), (6, 7), (12, 10), (4, 12), (9, 13), (13, 14), (2, 9), (8, 2), (10, 6), (5, 15), (14, 7)}
_GLYPHS = dict(M._GLYPHS, **{'-': '000 000 000 111 000 000 000'})


def _lettering(lines, width=64, height=32):
    """main_props._lettering with a hyphen."""
    cells = set()
    y = (height - (len(lines) * 7 + (len(lines) - 1) * 2)) // 2
    for line in lines:
        rows = [_GLYPHS[ch].split() for ch in line]
        w = sum(len(r[0]) for r in rows) + len(rows) - 1
        x = (width - w) // 2
        for r in rows:
            for dy, bits in enumerate(r):
                for dx, b in enumerate(bits):
                    if b == '1':
                        cells.add((x + dx, y + dy))
            x += len(r[0]) + 1
        y += 9
    return cells


def paint(G):
    """The family's own textures: the firefly glass, the burnt names, a woven blanket, a net, resin, a pelt, the
    rings of the Heart's wood, horn."""
    def firefly(x, y):
        dx, dy = (x - 7.5) / 8.0, (y - 9.0) / 8.0
        glow = max(0.0, 1.0 - (dx * dx * 1.4 + dy * dy))
        c = _mix((46, 74, 52), (214, 226, 120), glow)
        if glow > 0.68:
            c = _mix(c, (250, 248, 190), (glow - 0.68) / 0.32)
        if (x, y) in MOTES:
            return (255, 250, 170)
        if any((x + ax, y + ay) in MOTES for ax, ay in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            c = _mix(c, (240, 236, 140), 0.45)
        if y == 0:
            c = _mix(c, (40, 52, 36), 0.4)
        if x in (0, 15):
            c = _mix(c, (40, 60, 40), 0.25)
        return c
    G._paint('fo_firefly_glass', 9400, 3, firefly)

    for i, (key, (lines, style)) in enumerate(NAMES.items()):
        cells = _lettering(lines)

        def burnt(x, y, cells=cells):
            # the upper half of a 64 px sheet: 64 x 32 texels on a board 16 x 8 px
            if y >= 32:
                return None
            if (x, y) in cells:
                return (46, 30, 20)
            near = sum(1 for ax, ay in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (x + ax, y + ay) in cells)
            if near:
                return _mix((150, 108, 64), (104, 70, 42), near / 3.0)             # the scorch round a letter
            if x in (0, 63) or y in (0, 31):
                return (120, 86, 52)
            wave = int(round(1.6 * math.sin(x / 7.0 + (y // 6) * 1.3)))
            if (y + wave) % 6 == 0:
                return (176, 136, 86)                                               # the grain
            if (x - 47) ** 2 + ((y - 22) * 1.6) ** 2 < 5:
                return (150, 108, 66)                                               # a knot
            return (204, 166, 112) if (x * 3 + y * 5) % 11 else (194, 156, 104)
        G._paint('fo_name_' + key, 9410 + i, 4, burnt, size=64)

    lumber = _lettering(('LUMBER', 'BOARD'))
    G._paint('fo_name_lumber_board', 9440, 4,
             lambda x, y: None if y >= 32 else (46, 30, 20) if (x, y) in lumber else
             (120, 86, 52) if x in (0, 63) or y in (0, 31) else (204, 166, 112) if (x + 2 * y) % 9 else (186, 148, 98),
             size=64)

    def blanket(x, y):
        if y in (3, 4, 11, 12):
            c = (188, 140, 60)
        elif y in (6, 9):
            c = (220, 208, 176)
        elif y in (0, 15):
            c = (120, 44, 36)
        else:
            c = (58, 88, 56)
        return _mix(c, (20, 20, 20), 0.12) if (x + y) % 2 else c
    G._paint('fo_blanket', 9441, 4, blanket)

    def net(x, y):
        # a fine diamond mesh, 32 px: twine every fourth texel each way, a knot where two cross
        a, b = (x + y) % 4 == 0, (x - y) % 4 == 0
        if a and b:
            return (138, 114, 78)
        if a or b:
            return (186, 164, 122)
        return None
    G._paint('fo_net', 9442, 6, net, size=32)

    def resin(x, y):
        streak = (x * 2 + y // 3) % 7
        c = (204, 128, 34) if streak else (236, 172, 66)
        if (x * 5 + y * 3) % 13 == 0:
            c = (132, 72, 22)
        if (x - 4) ** 2 + (y - 4) ** 2 < 3:
            c = (252, 214, 140)                                                     # the gloss
        return c
    G._paint('fo_resin', 9443, 5, resin)

    def pelt(x, y):
        strand = (x * 3 + (y // 2) * 5) % 4
        c = ((110, 92, 72), (96, 80, 62), (128, 110, 88), (84, 68, 52))[strand]
        if y % 4 == 0 and x % 3 == 1:
            c = (154, 136, 110)
        return c
    G._paint('fo_pelt', 9444, 6, pelt)

    def rings(x, y):
        # the Old Heart's end grain, 32 px: rings round the pith, the bark rim, the warden's leaf cut in the middle
        dx, dy = x - 15.5, y - 15.5
        r = math.hypot(dx, dy)
        if r > 15.0:
            return (70, 52, 34)
        if r > 13.6:
            return (96, 70, 44) if (x + y) % 3 else (82, 60, 38)
        lx, ly = dx / 7.5, (dy + 1.0) / 10.0
        leaf = lx * lx + ly * ly < 1.0 and abs(dx) < 7.5 * math.sqrt(max(0.0, 1.0 - ly * ly))
        vein = abs(dx) < 0.6 and abs(dy + 1) < 10 or (leaf and abs(abs(dx) - (dy + 6) * 0.45) < 0.6 and dy > -6)
        if leaf and (vein or 0.8 < lx * lx + ly * ly):
            return (64, 44, 28)                                                     # the cut lines
        if leaf:
            return (150, 112, 70)
        band = int(r * 1.15 + 0.6 * math.sin(math.atan2(dy, dx) * 3.0)) % 2
        return (188, 148, 98) if band else (164, 124, 78)
    G._paint('fo_rings', 9445, 4, rings, size=32)

    def horn(x, y):
        t = y / 15.0
        c = _mix((228, 216, 186), (150, 118, 82), t * 0.7)
        if y % 3 == 0:
            c = _mix(c, (120, 92, 64), 0.35)
        return c
    G._paint('fo_horn', 9446, 4, horn)

    def berries(x, y):
        if (x * 7 + y * 3) % 5 == 0:
            return (40, 24, 40)
        return (150, 36, 48) if (x + y) % 3 else (196, 60, 70)
    G._paint('fo_berries', 9447, 6, berries)


# ------------------------------------------------------------------------------------------------- the lamps
def fo_lamp(G):
    """The isle's road lamp: one crooked branch for a staff, set in a field stone with moss on it and bound with
    twine; it bends over the way at the top and hooks down, a jar of fireflies hanging from the hook, the branch's
    own tip going on up into a tuft of leaves. Drawn about three blocks high (foot at y = -16); it reaches out to
    +x like the other isles' armed lamps."""
    S, W, M_, T = '#s', '#w', '#m', '#r'
    els = octo(B(4.0, -16.0, 4.0, 12.0, -13.2, 12.0, S), [8.0, -16.0, 8.0])
    els += [B(4.4, -13.6, 4.8, 9.2, -12.6, 9.6, M_), B(9.0, -13.6, 8.0, 11.2, -12.8, 11.0, M_)]
    els += tiled([6.1, -13.4, 6.1], [9.9, 4.0, 9.9], W)
    els += tiled([6.4, 4.0, 6.3], [9.6, 18.0, 9.5], W)
    els += [B(6.7, 18.0, 6.6, 9.3, 25.6, 9.2, W)]
    for (x0, z0, x1, z1, ax, ang, ox, oz) in ((4.6, 6.8, 6.6, 9.2, 'z', 22.5, 6.6, 8.0),
                                              (9.4, 6.8, 11.4, 9.2, 'z', -22.5, 9.4, 8.0),
                                              (6.8, 4.6, 9.2, 6.6, 'x', -22.5, 8.0, 6.6),
                                              (6.8, 9.4, 9.2, 11.4, 'x', 22.5, 8.0, 9.4)):
        els.append(B(x0, -13.4, z0, x1, -9.4, z1, W, r=R(ang, ax, ox, -13.4, oz)))      # the flare of the root
    els += [B(5.8, 1.0, 5.8, 10.2, 2.4, 10.2, T), B(5.8, 3.0, 5.8, 10.2, 3.8, 10.2, T)]  # twine binding
    els += [B(9.4, 9.6, 7.3, 13.4, 10.8, 8.7, W, r=R(-45, 'z', 9.4, 10.2, 8.0)),       # a broken side twig
            B(5.0, 14.2, 7.4, 6.6, 15.6, 8.8, W)]                                      # a knot
    # the bend over the way and the hook
    els += [B(7.0, 24.2, 6.9, 14.8, 26.6, 9.1, W, r=R(22.5, 'z', 8.0, 25.4, 8.0)),
            B(13.8, 26.4, 7.0, 20.6, 28.4, 9.0, W),
            B(19.8, 24.4, 7.2, 21.4, 28.4, 8.8, W)]
    # the branch's own tip going on up into a few small clouds of leaf, moss in the bend
    tip, top = stem(7.6, 25.6, 8.0, 4.6, 1.8, W, 'z', 22.5)
    twig, t2 = stem(7.0, 27.0, 8.0, 3.0, 0.9, W, 'x', -45)
    els += [tip, twig, B(6.3, 22.6, 6.3, 9.7, 24.0, 9.7, M_)]
    els += leaves(random.Random(9450), [(top[0] - 0.6, top[1] + 0.6, 8.6), (top[0] + 1.8, top[1] - 0.4, 6.6),
                                        (t2[0], t2[1] + 0.2, t2[2] - 0.4), (top[0] - 2.2, top[1] - 1.0, 9.6)],
                    ('#a', '#a', '#b'), size=(2.0, 2.8))
    lan, centre = jar(20.6, 8.0, k=0.92, top=24.4)
    tex = {'s': MOSSY, 'm': MOSS, 'w': BARK, 'r': G.ROPE, 'a': AZALEA, 'b': BLOOM}
    tex.update(JAR_TEX)
    return G.model(tex, els + lan, particle=BARK), [centre]


def fo_lamp_wall(G):
    """The isle's house lamp: a slab of bark pegged to the wall (z = 0), a branch out from it with a brace under it,
    the jar hanging from its hooked end. Its cell is the air before the wall."""
    W, M_ = '#w', '#m'
    els = [B(5.6, 3.6, 0.0, 10.4, 14.6, 1.4, W),
           B(7.3, 4.6, 1.4, 8.7, 6.0, 2.2, '#x'), B(7.3, 12.2, 1.4, 8.7, 13.6, 2.2, '#x'),
           B(7.0, 12.6, 0.8, 9.0, 14.4, 11.6, W),
           B(7.25, 7.3, 0.0, 8.75, 8.7, 10.0, W, r=R(-45, 'x', 8.0, 8.0, 5.0)),
           B(7.2, 10.4, 10.2, 8.8, 12.8, 11.6, W),
           B(6.8, 14.4, 2.0, 9.2, 15.2, 6.6, M_)]
    lan, centre = jar(8.0, 10.9, k=0.76, top=10.4)
    tex = {'w': BARK, 'x': STRIPPED_DARK, 'm': MOSS, 'r': G.ROPE}
    tex.update(JAR_TEX)
    return G.model(tex, els + lan, particle=BARK), [centre]


def fo_lamp_hang(G):
    """The jar on its cord: it hangs in its cell from a beam, an eave or an arch."""
    lan, centre = jar(8.0, 8.0, k=0.88, top=16.0)
    tex = {'r': G.ROPE}
    tex.update(JAR_TEX)
    return G.model(tex, lan, particle=DARK), [centre]


def fo_lamp_stand(G):
    """The jar set down on a slice of log: on a post, a wall head, a sill or a step."""
    els = drum(8.0, 8.0, 3.8, 0.0, 1.4, '#w', '#t')
    lan, centre = jar(8.0, 8.0, y0=1.4, k=0.9)
    tex = {'w': BARK, 't': BARK_TOP, 'r': G.ROPE}
    tex.update(JAR_TEX)
    return G.model(tex, els + lan, particle=BARK), [centre]


def fo_bench(G):
    """The isle's bench: a log split down its length, flat side up, on two stumps; behind it a back of two forked
    uprights with two branch rails lashed on, moss on one end. Two blocks wide (x -7..23); two sit on it."""
    K, S, T, M_, RP = '#k', '#s', '#t', '#m', '#r'
    els = []
    for x in (-2.4, 18.4):
        els += drum(x, 8.0, 3.0, 0.0, 5.0, K, T)
    for (x0, x1) in ((-7.0, 8.0), (8.0, 23.0)):
        els.append(face_box([x0, 5.6, 3.8], [x1, SEAT_TOP, 12.2], K, {'up': (S, None)}))
    els += [B(-7.0, 5.6, 3.8, -6.9, SEAT_TOP, 12.2, T), B(22.9, 5.6, 3.8, 23.0, SEAT_TOP, 12.2, T)]
    els += tiled([-6.4, 4.6, 5.0], [22.4, 5.6, 11.0], K)
    for x in (-5.8, 20.0):
        els.append(B(x, 0.0, 1.6, x + 1.8, 17.0, 3.4, K))
        f1, _ = stem(x + 0.5, 16.6, 2.5, 3.2, 1.1, K, 'z', 22.5)
        f2, _ = stem(x + 1.3, 16.6, 2.5, 3.0, 1.1, K, 'z', -22.5)
        els += [f1, f2]
    els += lying(-7.4, 8.0, 17.4, 2.5, 1.2, K, T) + lying(8.0, 23.4, 17.4, 2.5, 1.2, K, T)
    els += lying(-6.6, 8.0, 12.2, 2.5, 0.9, K, T) + lying(8.0, 22.6, 12.2, 2.5, 0.9, K, T)
    els += [B(-6.3, 15.8, 1.0, -3.5, 19.0, 4.0, RP), B(19.5, 15.8, 1.0, 22.3, 19.0, 4.0, RP),
            B(-6.3, 11.0, 1.3, -3.5, 13.4, 3.7, RP), B(19.5, 11.0, 1.3, 22.3, 13.4, 3.7, RP)]
    els += [B(-7.2, SEAT_TOP, 4.6, -2.8, SEAT_TOP + 0.5, 9.4, M_), B(-7.3, 6.0, 4.0, -6.6, 8.4, 9.0, M_),
            B(15.6, 0.0, 10.4, 19.6, 1.2, 12.0, M_)]
    return G.model({'k': BARK, 's': STRIPPED_DARK, 't': BARK_TOP, 'm': MOSS, 'r': G.ROPE}, els, particle=BARK)


# ------------------------------------------------------------------------------------------------- the names
def _board(y0, z0, z1, back=True):
    """A live-edge board 16 x 8 px at y0..y0+8, its faces lettered (the back too where `back`), the bark left on
    its long edges."""
    e = face_box([0.0, y0, z0], [16.0, y0 + 8.0, z1], '#w')
    e['faces']['south'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
    if back:
        e['faces']['north'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
    els = [e]
    for (x0, x1, h) in ((-0.3, 5.2, 0.9), (5.2, 11.0, 0.6), (11.0, 16.3, 0.8)):
        els.append(B(x0, y0 + 8.0, z0 - 0.2, x1, y0 + 8.0 + h, z1 + 0.2, '#k'))
    for (x0, x1, h) in ((0.2, 7.4, 0.6), (7.4, 15.8, 0.8)):
        els.append(B(x0, y0 - h, z0 - 0.15, x1, y0, z1 + 0.15, '#k'))
    return els


def name_board(G, style):
    """A name on the isle (the base models; a child per name swaps the lettering)."""
    tex = {'w': STRIPPED, 'k': BARK, 'r': G.ROPE, 'p': STRIPPED_DARK, 't': G.NS + 'fo_name_rangers_gate'}
    if style == 'hang':
        els = _board(2.4, 7.3, 8.7)
        for x in (2.6, 13.4):
            els += [B(x - 0.3, 11.0, 7.7, x + 0.3, 16.0, 8.3, '#r'), B(x - 0.7, 10.2, 7.1, x + 0.7, 11.2, 8.9, '#p')]
        return G.model(tex, els, particle=STRIPPED)
    if style == 'wall':
        els = _board(4.0, 0.2, 1.4, back=False)
        for x in (1.6, 14.4):
            els.append(B(x - 0.6, 10.4, 1.4, x + 0.6, 11.6, 2.0, '#p'))
        return G.model(tex, els, particle=STRIPPED)
    if style == 'rail':
        els = _board(3.0, 7.3, 8.7)
        for x in (2.6, 13.4):
            els.append(B(x - 0.7, 0.0, 7.4, x + 0.7, 3.0, 8.6, '#p'))
        return G.model(tex, els, particle=STRIPPED)
    els = [B(6.7, 0.0, 6.7, 9.3, 11.6, 9.3, '#k'), B(6.1, 0.0, 6.1, 9.9, 1.6, 9.9, '#k'),
           B(3.6, 11.6, 7.0, 12.4, 12.6, 9.0, '#p'),
           B(6.6, 8.6, 7.2, 7.6, 12.0, 8.8, '#p', r=R(-45, 'z', 7.1, 10.3, 8.0)),
           B(8.4, 8.6, 7.2, 9.4, 12.0, 8.8, '#p', r=R(45, 'z', 8.9, 10.3, 8.0))]
    els += _board(12.6, 7.4, 8.6)
    return G.model(tex, els, particle=STRIPPED)


# ---------------------------------------------------------------------------------------- the places' things
def fo_cot(G):
    """Old Wren's cot: a frame of two poles on crossed legs, a pelt spread on it, a woven blanket folded at the
    foot, a stuffed sack for a pillow at the head (-z). A block wide, nearly two long."""
    K, T = '#k', '#t'
    els = []
    for z in (-5.0, 20.6):
        els += [B(1.4, 3.0, z, 14.6, 4.4, z + 1.4, K, r=R(45, 'z', 8.0, 3.7, z + 0.7)),
                B(1.4, 3.0, z + 0.05, 14.6, 4.4, z + 1.35, K, r=R(-45, 'z', 8.0, 3.7, z + 0.7))]
    els += lying_z(-6.4, 22.4, 2.4, 7.0, 0.95, K, T) + lying_z(-6.4, 22.4, 13.6, 7.0, 0.95, K, T)
    els += [B(1.6, 7.2, -5.6, 14.4, 8.0, 21.8, '#p'),
            B(1.2, 7.0, 21.6, 14.8, 8.0, 22.2, '#p'), B(1.2, 4.6, 21.8, 14.8, 7.2, 22.2, '#p')]  # the pelt's fall
    els += [B(1.4, 8.0, 12.6, 14.6, 9.8, 20.8, '#b'), B(1.2, 4.8, 13.0, 1.6, 9.8, 20.4, '#b')]
    els += [B(3.0, 8.0, -5.2, 13.0, 10.8, -0.6, '#s', r=R(-22.5, 'x', 8.0, 8.0, -2.9))]
    return G.model({'k': BARK, 't': BARK_TOP, 'p': G.NS + 'fo_pelt', 'b': G.NS + 'fo_blanket', 's': G.NS + 'burlap'},
                   els, particle=BARK)


def fo_staff_stand(G):
    """Old Wren's staffs in a hollowed stump: one straight with a knotted head and a brass ferrule, one leaning with
    a crook, one with a tuft of leaves and a little bronze bell on a cord. About two blocks high."""
    K, T, A, X = '#k', '#t', '#a', '#x'
    els = ring('y', 8.0, 8.0, 4.6, 3.3, 0.0, 9.0, K, top=T)
    els += drum(8.0, 8.0, 3.4, 0.0, 6.0, '#d', '#d')
    s1, top1 = stem(7.0, 2.0, 7.4, 27.0, 1.6, A)
    els += [s1, B(top1[0] - 1.6, top1[1] - 0.4, top1[2] - 1.5, top1[0] + 1.5, top1[1] + 2.6, top1[2] + 1.6, K),
            B(top1[0] - 1.1, top1[1] - 3.0, top1[2] - 1.1, top1[0] + 1.1, top1[1] - 1.8, top1[2] + 1.1, '#b')]
    s2 = tiled([8.6, 2.0, 8.6], [10.0, 26.0, 10.0], X)
    s2 += [B(8.6, 24.6, 8.6, 14.6, 26.0, 10.0, X), B(13.2, 21.4, 8.6, 14.6, 26.0, 10.0, X)]
    els += tilt(s2, R(-22.5, 'x', 9.3, 2.0, 9.3))
    s3 = tiled([5.6, 2.0, 9.4], [7.0, 25.0, 10.8], K)
    s3 += leaves(random.Random(9451), [(6.3, 25.6, 10.1), (5.0, 24.2, 11.2), (7.4, 23.8, 9.2)], ('#l', '#l', '#f'),
                 size=(1.8, 2.4))
    s3 += [B(6.0, 18.6, 11.4, 6.6, 22.4, 12.0, '#r'), B(5.3, 16.6, 10.7, 7.3, 18.6, 12.7, '#b')]
    for e in s3:
        e.pop('rotation', None)
    els += tilt(s3, R(22.5, 'z', 6.3, 2.0, 10.1))
    return G.model({'k': BARK, 't': BARK_TOP, 'a': STRIPPED, 'x': STRIPPED_SPRUCE, 'd': PODZOL, 'b': G.BRASS,
                    'l': AZALEA, 'f': BLOOM, 'r': G.ROPE}, els, particle=BARK)


def fo_drying_rack(G):
    """What dries on the bamboo camp's rack: bundles of herbs, of bamboo strips, of kelp, mushrooms on a string, each
    on its own cord from the rack's beam over it (y = 16). Three blocks wide (x -16..32): the camp hangs it
    between its two posts."""
    rng = random.Random(9461)
    els = []
    kinds = ('herb', 'strip', 'kelp', 'cap', 'herb', 'kelp', 'strip', 'herb', 'cap')
    for i, kind in enumerate(kinds):
        x = 8.0 + (i - 4) * 5.0
        z = 8.0 + rng.uniform(-0.8, 0.8)
        low = rng.uniform(3.0, 6.0)
        tie = low + rng.uniform(7.4, 8.6)
        els.append(B(x - 0.25, tie, z - 0.25, x + 0.25, 16.0, z + 0.25, '#r'))
        els.append(B(x - 0.9, tie - 0.9, z - 0.9, x + 0.9, tie + 0.3, z + 0.9, '#r'))
        if kind in ('herb', 'kelp'):
            tex = '#h' if kind == 'herb' else '#k'
            els += [sprite_z(x - 2.6, low, x + 2.6, tie, z, tex, uv=(0, 16, 16, 0)),
                    sprite_x(z - 2.6, low, z + 2.6, tie, x, tex)]
            els[-1]['faces']['east']['uv'] = [16, 16, 0, 0]
            els[-1]['faces']['west']['uv'] = [0, 16, 16, 0]
        elif kind == 'strip':
            for k in range(4):
                dx = (k - 1.5) * 0.7
                els.append(B(x + dx - 0.3, low + k * 0.3, z - 0.6 + (k % 2) * 0.5, x + dx + 0.3, tie, z + 0.1 + (k % 2) * 0.5,
                             '#s'))
        else:
            y = tie - 1.6
            while y > low:
                s = rng.uniform(1.4, 2.0)
                els.append(B(x - s / 2, y - s * 0.6, z - s / 2, x + s / 2, y, z + s / 2, rng.choice(('#c', '#d'))))
                y -= s * 0.6 + 0.5
            els.append(B(x - 0.15, low, z - 0.15, x + 0.15, tie - 1.0, z + 0.15, '#r'))
    return G.model({'r': G.ROPE, 'h': 'minecraft:item/wheat', 'k': 'minecraft:item/dried_kelp', 's': BAMBOO_STRIP,
                    'c': CAP_BROWN, 'd': CAP_RED}, els, particle=BAMBOO_STRIP)


def fo_fire_pit(G):
    """The bamboo camp's fire: a ring of field stones round a bed of ash and embers, logs laid crosswise and
    burning, a spit of two forked sticks with a small pot hanging over the flames. A light stands in it."""
    rng = random.Random(9462)
    els = [B(2.4, 0.0, 2.4, 13.6, 0.6, 13.6, '#a')]
    for k in range(9):
        a = k * 2 * math.pi / 9
        x, z = 8.0 + 6.4 * math.cos(a), 8.0 + 6.4 * math.sin(a)
        s = rng.uniform(1.5, 2.1)
        els.append(B(round(x - s, 2), 0.0, round(z - s, 2), round(x + s, 2), round(rng.uniform(2.0, 3.2), 2),
                     round(z + s, 2), rng.choice(('#s', '#s', '#m')), r=R(rng.choice((0, 22.5, 45)), 'y', round(x, 2),
                                                                         0.0, round(z, 2))))
    em = drum(8.0, 8.0, 4.0, 0.4, 1.2, '#e', '#e')
    for e in em:
        e['shade'] = False
    els += em
    els += [B(3.4, 1.0, 7.0, 12.6, 3.0, 9.0, '#c', r=R(22.5, 'y', 8.0, 2.0, 8.0)),
            B(7.0, 2.6, 3.6, 9.0, 4.6, 12.4, '#c', r=R(-22.5, 'y', 8.0, 3.6, 8.0))]
    fl = [sprite_z(3.6, 1.6, 12.4, 11.0, 8.0, '#f'), sprite_x(3.6, 1.6, 12.4, 11.0, 8.0, '#f')]
    els += fl
    for x in (1.4, 14.6):
        s, top = stem(x, 0.0, 8.0, 15.6, 0.9, '#w')
        f1, _ = stem(x - 0.15, 15.2, 8.0, 2.8, 0.6, '#w', 'z', 22.5)
        f2, _ = stem(x + 0.15, 15.2, 8.0, 2.8, 0.6, '#w', 'z', -22.5)
        els += [s, f1, f2]
    els += [B(0.2, 16.0, 7.6, 15.8, 16.8, 8.4, '#w')]
    els += [B(7.7, 12.6, 7.7, 8.3, 16.0, 8.3, '#i')]
    els += drum(8.0, 8.0, 2.4, 9.4, 12.6, '#i', '#i')
    els += [B(5.8, 12.0, 5.8, 10.2, 12.7, 10.2, '#i'), B(6.4, 12.4, 6.4, 9.6, 12.75, 9.6, '#o')]
    return G.model({'a': G.NS + 'ash', 's': COBBLE, 'm': MOSSY, 'e': G.NS + 'embers', 'c': FIRE_LOG, 'f': FIRE,
                    'w': BAMBOO, 'i': IRON, 'o': MUD}, els, particle=COBBLE), [(8.0, 5.0, 8.0)]


def fo_heart_sapling(G):
    """A sapling of the Old Heart in a carved stone basin: a slender young oak twisting up out of dark earth, a few
    limbs and clouds of azalea leaf, a white and a red ribbon tied to its lowest branch. Two blocks high."""
    rng = random.Random(9463)
    S, P, O, W, Rd = '#s', '#p', '#o', '#w', '#r'
    els = drum(8.0, 8.0, 7.2, 0.0, 1.2, S, '#c')
    els += ring('y', 8.0, 8.0, 6.6, 5.2, 1.2, 5.8, S, top='#c')
    els += drum(8.0, 8.0, 5.3, 1.2, 4.8, P, P)
    els += [B(6.4, 4.8, 7.6, 10.6, 5.4, 9.8, O), B(7.4, 4.8, 5.6, 9.0, 5.3, 10.6, O)]                     # its roots
    e1, t1 = stem(8.0, 4.8, 8.0, 7.6, 2.2, O)
    e2, t2 = stem(t1[0], t1[1] - 0.4, t1[2], 6.4, 1.9, O, 'x', 22.5)
    e3, t3 = stem(t2[0], t2[1] - 0.4, t2[2], 6.0, 1.7, O, 'z', -22.5)
    e4, t4 = stem(t3[0], t3[1] - 0.3, t3[2], 4.6, 1.4, O, 'z', 22.5)
    b1, u1 = stem(8.0, 9.6, 8.0, 6.0, 1.0, O, 'z', 45)
    b2, u2 = stem(t2[0], t2[1] - 1.2, t2[2], 5.4, 1.0, O, 'x', -45)
    b3, u3 = stem(t3[0], t3[1] - 1.0, t3[2], 5.0, 0.9, O, 'z', -45)
    els += [e1, e2, e3, e4, b1, b2, b3]
    spots = [u1, u2, u3, t4]
    for (cx, cy, cz, n, rad) in ((t4[0], t4[1] - 0.6, t4[2], 9, 4.2), (u1[0], u1[1], u1[2], 4, 2.4),
                                 (u2[0], u2[1], u2[2], 4, 2.4), (u3[0], u3[1], u3[2], 4, 2.6)):
        for k in range(n):
            a = k * 2.399
            d = rad * math.sqrt((k + 0.5) / n)
            spots.append((cx + d * math.cos(a), cy + rng.uniform(-1.4, 1.2), cz + d * math.sin(a)))
    spots = [(min(14.6, max(1.4, x)), y, min(14.6, max(1.4, z))) for (x, y, z) in spots]
    els += leaves(rng, spots, ('#a', '#a', '#b'), size=(2.2, 3.2))
    rx, ry, rz = 8.0 - 3.0, 9.6 + 3.0, 8.0
    els += [B(rx - 0.2, ry - 4.6, rz - 0.6, rx + 0.2, ry, rz + 0.2, W), B(rx + 0.6, ry - 3.6, rz - 0.4, rx + 1.0, ry - 0.2,
                                                                          rz + 0.4, Rd),
            B(rx - 0.5, ry - 0.6, rz - 0.8, rx + 1.2, ry + 0.4, rz + 0.8, W)]
    return G.model({'s': STONE, 'c': CHISELED, 'p': PODZOL, 'o': OAK_BARK, 'a': AZALEA, 'b': BLOOM, 'w': WHITE,
                    'r': RED}, els, particle=STONE)


def fo_rite_table(G):
    """The Wayshrine's rite table: a stone slab on two carved trestles, a woven runner down its middle, a wooden
    bowl of berries, a bundle of twigs bound with twine, a sprig of the Heart's leaves, a pile of acorn cups."""
    rng = random.Random(9464)
    S, C, T = '#s', '#c', '#t'
    els = []
    for x in (1.0, 12.2):
        els += [B(x, 1.0, 3.8, x + 2.8, 7.4, 12.2, C), B(x - 0.6, 0.0, 3.0, x + 3.4, 1.2, 13.0, S)]
    els += [B(-1.4, 7.0, 2.0, 17.4, 7.6, 14.0, S), B(-1.0, 7.6, 2.4, 17.0, 9.0, 13.6, T)]
    els += [B(4.8, 9.0, 1.6, 11.2, 9.3, 14.4, '#u'), B(4.8, 5.4, 14.1, 11.2, 9.3, 14.4, '#u'),
            B(4.8, 5.4, 1.6, 11.2, 9.3, 1.9, '#u')]
    els += ring('y', 3.4, 8.6, 2.5, 1.8, 9.0, 10.8, '#w', top='#w') + drum(3.4, 8.6, 1.9, 9.0, 9.6, '#w', '#w')
    els += [sprite_z(1.4, 9.6, 5.4, 12.4, 8.6, '#y'), sprite_x(6.6, 9.6, 10.6, 12.4, 3.4, '#y')]
    for k in range(4):
        z = 9.6 + k * 0.5
        els += lying(10.6, 15.8, 9.6 + (k % 2) * 0.5, z, 0.3, '#k', '#k')
    els += [B(12.6, 9.3, 9.2, 13.4, 10.6, 11.6, '#r')]
    els += leaves(rng, [(13.0, 10.2, 5.0), (14.6, 10.0, 6.2)], ('#a', '#b'), size=(1.8, 2.4))
    for (x, z) in ((7.0, 4.0), (8.0, 4.6), (7.4, 5.4), (9.2, 3.9)):
        els.append(B(x - 0.5, 9.3, z - 0.5, x + 0.5, 10.1, z + 0.5, '#n'))
    return G.model({'s': STONE, 'c': CHISELED, 't': CALCITE, 'u': G.NS + 'fo_blanket', 'w': DARK,
                    'y': 'minecraft:item/sweet_berries', 'k': BARK, 'r': G.ROPE, 'a': AZALEA, 'b': BLOOM,
                    'n': CLAY_BROWN}, els, particle=STONE)


def fo_log_sledge(G):
    """The Frost Lodge's log sledge: two runners curling up at the front, three stanchions and cross bars, a deck of
    planks, a spruce log chained down on it, the pull rope lying in the snow before it."""
    W, K, T, I, RP = '#w', '#k', '#t', '#i', '#r'
    els = []
    for x in (2.2, 11.8):
        els += [B(x, 0.0, -9.0, x + 2.0, 1.6, 17.0, W),
                B(x, 0.0, 16.2, x + 2.0, 1.6, 23.0, W, r=R(-22.5, 'x', x + 1.0, 0.8, 16.2)),
                B(x, -0.2, -10.6, x + 2.0, 1.4, -8.6, W, r=R(22.5, 'x', x + 1.0, 0.6, -8.6))]
        for z in (-6.0, 4.0, 13.6):
            els.append(B(x + 0.2, 1.6, z, x + 1.8, 4.4, z + 1.6, W))
    for z in (-6.0, 4.0, 13.6):
        els.append(B(1.4, 4.4, z, 14.6, 5.6, z + 1.6, W))
    els += tiled([2.0, 5.6, -8.0], [14.0, 6.2, 16.0], '#p')
    els += lying_z(-11.0, 19.0, 8.0, 10.8, 4.6, K, T)
    for z in (-3.6, 10.6):
        els += ring('z', 8.0, 10.8, 5.3, 4.7, z, z + 1.0, I)
        els += [B(1.6, 5.6, z, 2.6, 9.6, z + 1.0, I), B(13.4, 5.6, z, 14.4, 9.6, z + 1.0, I)]
    els += [B(2.8, 4.8, 19.4, 13.2, 5.6, 20.2, RP)]
    els += lying_z(20.0, 27.0, 8.0, 0.5, 0.5, RP, RP)
    els += [B(5.2, 0.0, 26.6, 10.8, 1.0, 27.6, RP), B(5.0, 0.0, 27.4, 6.0, 1.0, 30.6, RP),
            B(10.0, 0.0, 27.4, 11.0, 1.0, 30.6, RP), B(5.0, 0.0, 30.0, 11.0, 1.0, 31.0, RP)]
    els += [B(3.0, 6.2, -7.0, 13.0, 6.5, -4.0, '#s'), B(9.0, 15.2, 2.0, 12.0, 15.6, 9.0, '#s')]
    return G.model({'w': STRIPPED_SPRUCE, 'k': SPRUCE_BARK, 't': SPRUCE_TOP, 'i': IRON, 'r': G.ROPE, 'p': PLANK,
                    's': SNOW}, els, particle=STRIPPED_SPRUCE)


def fo_lumber_board(G):
    """The Lumber Board on the sawyers' wall (z = 0): a framed board two blocks wide under a shingled cap, its name
    burnt into a plank at the top, the day's contracts pinned left and right, a slate of tallies, a pencil on a
    string."""
    F, P, D = '#f', '#p', '#d'
    els = tiled([-7.6, -2.0, 0.0], [23.6, 21.6, 0.8], P)
    els += [B(-8.4, -3.0, 0.0, 24.4, -1.6, 2.2, F), B(-8.4, 21.2, 0.0, 24.4, 22.6, 2.2, F),
            B(-8.4, -1.6, 0.0, -6.8, 21.2, 2.2, F), B(22.8, -1.6, 0.0, 24.4, 21.2, 2.2, F)]
    hdr = face_box([0.0, 12.6, 0.8], [16.0, 20.6, 1.8], '#w')
    hdr['faces']['south'] = {'texture': '#h', 'uv': [0, 0, 16, 8]}
    els.append(hdr)
    for (x0, y0, x1, y1) in ((-6.0, 11.4, -1.0, 19.6), (-6.2, 1.0, -1.6, 9.4), (-0.6, 2.2, 4.2, 10.0),
                             (17.0, 11.6, 21.8, 19.8), (16.4, 0.4, 21.6, 7.6)):
        e = face_box([x0, y0, 0.8], [x1, y1, 1.0], '#n')
        e['faces']['south']['uv'] = [0, 0, 16, 16]
        els.append(e)
        els.append(B((x0 + x1) / 2 - 0.3, y1 - 1.0, 1.0, (x0 + x1) / 2 + 0.3, y1 - 0.4, 1.3, '#b'))
    sl = face_box([5.4, 1.4, 0.8], [15.0, 10.6, 1.4], F)
    sl['faces']['south'] = {'texture': '#s', 'uv': [0, 0, 16, 16]}
    els.append(sl)
    els += [B(15.8, 3.0, 0.8, 16.2, 10.0, 1.2, '#r'), B(15.4, 1.0, 0.9, 16.6, 3.4, 1.9, '#c')]
    els += tiled([-9.4, 22.6, 0.0], [25.4, 23.8, 3.8], D) + tiled([-8.8, 23.8, 0.0], [24.8, 24.8, 2.6], D)
    return G.model({'f': STRIPPED_DARK, 'p': OAK_PLANK, 'd': DARK, 'w': STRIPPED, 'h': G.NS + 'fo_name_lumber_board',
                    'n': G.NS + 'note', 'b': G.BRASS, 's': G.NS + 'slate', 'r': G.ROPE, 'c': CALCITE}, els,
                   particle=OAK_PLANK)


def fo_nets(G):
    """The stilt house's nets drying between two mangrove poles: a net draped from the cross pole and sagging, cork
    floats along its head rope, another net bundled over the pole, a basket at the foot."""
    P, T, N = '#p', '#t', '#n'
    els = tiled([-6.4, 0.0, 7.1], [-4.6, 28.0, 8.9], P) + tiled([20.6, 0.0, 7.1], [22.4, 28.0, 8.9], P)
    els += lying(-7.4, 8.0, 26.2, 8.0, 0.9, P, T) + lying(8.0, 23.4, 26.2, 8.0, 0.9, P, T)
    span = (-4.6, 4.0, 20.6, 25.4)
    for (x0, x1, lo) in ((-4.6, 1.8, 9.0), (1.8, 8.0, 5.6), (8.0, 14.2, 5.0), (14.2, 20.6, 8.2)):
        e = plate(x0, lo, x1, 25.4, 7.95, 8.05, N, N, span)
        for f in ('east', 'west', 'up', 'down'):
            del e['faces'][f]
        els.append(e)
    for k in range(7):
        x = -2.6 + k * 3.4
        els.append(B(x - 0.7, 23.8, 7.3, x + 0.7, 25.0, 8.7, '#c'))
    els += [B(-3.6, 24.4, 6.6, 19.6, 28.0, 9.4, N)]
    els += ring('y', 14.0, 12.0, 3.0, 2.3, 0.0, 4.6, '#h', top='#h') + drum(14.0, 12.0, 2.4, 0.0, 0.6, '#h', '#h')
    els += [B(12.4, 3.2, 10.8, 15.2, 5.0, 13.4, N)]
    return G.model({'p': MANGROVE, 't': MANGROVE_TOP, 'n': G.NS + 'fo_net', 'c': BIRCH, 'h': G.NS + 'wicker'}, els,
                   particle=MANGROVE)


def fo_resin_pots(G):
    """The tappers' resin pots: three clay pots of amber resin, a ladle standing in the big one, drips run down its
    side, a cloth over the small one."""
    els = []
    for (x, z, r, h) in ((5.2, 6.0, 3.2, 7.0), (11.4, 6.6, 2.6, 5.4), (7.8, 11.8, 2.2, 4.2)):
        els += drum(x, z, r, 0.0, h, '#c', '#c')
        els += drum(x, z, r + 0.4, h - 0.9, h + 0.2, '#c', '#c')
        els += drum(x, z, r - 0.4, h + 0.2, h + 0.25, '#r', '#r')
    els += [B(4.6, 6.0, 8.8, 5.6, 6.9, 9.6, '#r'), B(4.8, 3.6, 9.0, 5.4, 6.0, 9.5, '#r'),
            B(13.4, 4.2, 6.0, 14.2, 5.3, 6.8, '#r')]
    lad = [B(4.8, 4.0, 5.6, 5.6, 11.6, 6.4, '#w'), B(3.9, 3.2, 4.7, 6.5, 4.6, 7.3, '#w')]
    els += tilt(lad, R(-22.5, 'x', 5.2, 4.0, 6.0))
    els += [B(5.4, 4.25, 9.4, 10.2, 4.65, 14.2, '#u'), B(5.4, 1.6, 13.8, 10.2, 4.65, 14.2, '#u')]
    return G.model({'c': CLAY, 'r': G.NS + 'fo_resin', 'w': ACACIA, 'u': G.NS + 'canvas_sheet'}, els, particle=CLAY)


def fo_root_seal(G):
    """The seal of Heartroot Hollow (the wall at z = 0): a great disc of the Old Heart's wood set in the cave mouth,
    its rings and the warden's leaf cut in its face, grown over by roots that hold it shut, moss on them. Two
    blocks across at scale 1 (x -8..24, y -8..24)."""
    K, M_ = '#k', '#m'
    cx, cy, r = 8.0, 8.0, 15.0
    span = (cx - r, cy - r, cx + r, cy + r)
    k = r * 0.55
    els = [plate(cx - k, cy - r, cx + k, cy + r, 0.0, 2.4, '#t', K, span),
           plate(cx - r, cy - k, cx + r, cy + k, 0.0, 2.4, '#t', K, span),
           plate(cx - r * 0.82, cy - r * 0.82, cx + r * 0.82, cy + r * 0.82, 0.0, 2.45, '#t', K, span)]
    els += [B(-9.0, 6.2, 2.0, 25.0, 9.6, 5.0, K, r=R(22.5, 'z', 8.0, 7.9, 3.5)),
            B(-7.0, 12.4, 2.2, 21.0, 15.0, 4.6, K, r=R(-22.5, 'z', 7.0, 13.7, 3.4)),
            B(-4.0, -3.0, 2.2, 22.0, -0.6, 4.4, K, r=R(-22.5, 'z', 9.0, -1.8, 3.3)),
            B(-9.0, -9.0, 1.4, -5.2, 18.0, 4.0, K), B(21.4, -9.0, 1.4, 25.0, 14.0, 4.2, K),
            B(-8.0, 19.6, 1.6, 12.0, 23.4, 4.4, K, r=R(-22.5, 'z', 2.0, 21.5, 3.0)),
            B(10.0, 21.4, 1.6, 24.0, 24.6, 4.0, K, r=R(22.5, 'z', 17.0, 23.0, 2.8))]
    els += [B(-9.4, 9.0, 4.4, -5.0, 10.4, 5.2, M_), B(4.0, 14.6, 4.4, 9.4, 15.4, 5.0, M_),
            B(20.8, 12.8, 3.6, 25.2, 14.6, 4.6, M_), B(-8.6, -9.0, 3.6, -5.6, -7.6, 4.4, M_)]
    return G.model({'t': G.NS + 'fo_rings', 'k': BARK, 'm': MOSS}, els, particle=BARK)


def fo_shrine_bell(G):
    """The Petal shrine's bell: a small bronze bell under a carved yoke, its clapper, a red cord with a tassel, two
    petals caught on the yoke. It hangs from the beam over its cell (y = 16)."""
    W, Bz = '#w', '#b'
    els = [B(7.3, 15.0, 7.3, 8.7, 16.0, 8.7, W), B(2.6, 13.6, 7.0, 13.4, 15.0, 9.0, W),
           B(1.6, 14.2, 7.0, 3.4, 15.6, 9.0, W, r=R(-22.5, 'z', 2.6, 14.2, 8.0)),
           B(12.6, 14.2, 7.0, 14.4, 15.6, 9.0, W, r=R(22.5, 'z', 13.4, 14.2, 8.0)),
           B(7.4, 12.8, 7.4, 8.6, 13.6, 8.6, Bz)]
    for (r, y0, y1) in ((1.6, 12.2, 12.9), (2.2, 11.0, 12.2), (2.5, 9.6, 11.0), (2.9, 8.6, 9.6), (3.4, 7.6, 8.6),
                        (3.8, 7.0, 7.6)):
        els += drum(8.0, 8.0, r, y0, y1, Bz, Bz)
    els += [B(7.5, 5.2, 7.5, 8.5, 9.0, 8.5, '#i'), B(7.1, 4.0, 7.1, 8.9, 5.6, 8.9, '#i'),
            B(7.75, -1.6, 7.75, 8.25, 4.0, 8.25, '#c'), B(7.2, -4.2, 7.2, 8.8, -1.6, 8.8, '#c'),
            B(7.0, -1.9, 7.0, 9.0, -1.3, 9.0, '#g')]
    els += [B(3.6, 15.0, 7.4, 5.0, 15.3, 8.8, '#p'), B(10.4, 15.0, 7.0, 11.6, 15.25, 8.2, '#p')]
    return G.model({'w': DARK, 'b': 'minecraft:block/exposed_copper', 'i': IRON, 'c': RED, 'g': G.BRASS,
                    'p': 'minecraft:block/pink_wool'}, els, particle='minecraft:block/exposed_copper')


def fo_signal_horn(G):
    """The signal horn on the Frostpine ridge: a great horn resting in two forked stands, its mouth to +z (out over
    the ridge), curving a little as a horn grows, brass bands at its joints and a leather sling under it, the
    mouthpiece at the back."""
    K, H, Bz, L = '#k', '#h', '#b', '#l'
    els = []
    for (z, x, top) in ((0.6, 9.0, 8.2), (16.6, 8.0, 8.0)):
        post, _ = stem(x, 0.0, z + 0.8, top, 1.6, K)
        f1, _ = stem(x - 0.3, top - 0.6, z + 0.8, 4.2, 1.1, K, 'z', 45)
        f2, _ = stem(x + 0.3, top - 0.6, z + 0.8, 4.2, 1.1, K, 'z', -45)
        els += [post, f1, f2, B(x - 3.0, 0.0, z - 0.2, x + 3.0, 1.2, z + 1.8, K)]
    segs = ((-12.0, -8.0, 9.8, 9.6, 0.7), (-8.0, 0.0, 9.4, 10.0, 1.3), (0.0, 8.0, 8.8, 10.6, 2.0),
            (8.0, 16.0, 8.2, 11.4, 2.8), (16.0, 22.0, 8.0, 12.4, 3.7))
    for (z0, z1, x, y, r) in segs:
        els += lying_z(z0, z1, x, y, r, Bz if r < 1.0 else H, H)
    els += lying_z(22.0, 25.0, 8.0, 13.2, 4.8, H, '#d')
    els += lying_z(25.0, 26.2, 8.0, 13.2, 5.3, Bz, '#d')
    for (z, x, y, r) in ((-0.6, 9.2, 10.3, 1.7), (7.4, 8.6, 11.0, 2.4), (15.4, 8.1, 11.9, 3.3), (21.4, 8.0, 12.8, 4.2)):
        els += lying_z(z, z + 1.2, x, y, r, Bz, Bz)
    els += [B(5.4, 6.6, 4.4, 11.4, 7.2, 13.0, L), B(5.4, 6.6, 4.4, 6.0, 9.8, 13.0, L),
            B(10.8, 6.6, 4.4, 11.4, 10.2, 13.0, L)]
    return G.model({'k': SPRUCE_BARK, 'h': G.NS + 'fo_horn', 'b': G.BRASS, 'd': COAL, 'l': LEATHER}, els,
                   particle=G.NS + 'fo_horn')


def fo_tapping_bench(G):
    """The resin tappers' bench: a thick acacia board on four log legs with a stretcher, on it four spiles, a
    mallet, a brace and bit, a pot of resin; a bucket under it. Nearly two blocks wide (x -6..22)."""
    W, P, I = '#w', '#p', '#i'
    els = []
    for x in (-4.6, 19.4):
        for z in (4.2, 11.8):
            els += drum(x, z, 1.3, 0.0, 8.6, W, '#t')
    els += [B(-4.0, 3.0, 7.4, 20.0, 4.2, 8.6, W)]
    els += tiled([-6.0, 8.6, 2.6], [22.0, 10.6, 13.4], P)
    for k in range(4):
        x = -3.0 + k * 1.6
        els.append(B(x, 10.6, 9.4 + (k % 2) * 0.6, x + 0.8, 11.4, 12.6 + (k % 2) * 0.6, I))
    els += lying_z(4.0, 11.6, 6.0, 11.2, 0.5, W, W) + lying(3.4, 8.6, 11.8, 4.0, 1.2, '#k', '#t')
    els += [B(11.0, 10.6, 9.0, 12.0, 11.6, 13.0, I), B(11.0, 10.6, 12.0, 15.0, 11.6, 13.0, I),
            B(14.0, 10.6, 9.6, 15.0, 11.6, 13.0, I), B(14.0, 10.6, 9.6, 17.6, 11.6, 10.6, I),
            B(16.8, 10.6, 9.6, 17.6, 12.4, 10.6, '#w')]
    els += drum(17.6, 5.4, 2.2, 10.6, 14.4, '#c', '#r') + drum(17.6, 5.4, 2.5, 13.6, 14.6, '#c', '#r')
    els += drum(8.0, 8.0, 2.6, 0.0, 5.2, '#k', '#r') + ring('y', 8.0, 8.0, 2.9, 2.5, 1.0, 1.8, I) + \
        ring('y', 8.0, 8.0, 2.9, 2.5, 3.6, 4.4, I)
    return G.model({'w': ACACIA, 'p': ACACIA_PLANK, 't': 'minecraft:block/stripped_acacia_log_top', 'i': IRON,
                    'k': ACACIA_BARK, 'c': CLAY, 'r': G.NS + 'fo_resin'}, els, particle=ACACIA_PLANK)


# ---------------------------------------------------------------------------------------------- along the ways
def fo_axe_stump(G):
    """A stump left by the foresters, an axe sunk in its top, chips round its foot."""
    rng = random.Random(9481)
    els = drum(8.0, 8.0, 5.2, 0.0, 6.6, '#k', '#t')
    els += [B(2.0, 0.0, 6.4, 4.4, 2.4, 10.0, '#k', r=R(22.5, 'z', 4.4, 0.0, 8.2)),
            B(11.6, 0.0, 5.8, 14.2, 2.0, 9.2, '#k', r=R(-22.5, 'z', 11.6, 0.0, 7.5))]
    axe = [B(7.2, 5.4, 5.4, 8.8, 9.0, 10.2, '#i'), B(7.3, 9.0, 6.0, 8.7, 9.8, 9.6, '#i'),
           B(7.4, 7.6, 9.4, 8.6, 9.0, 21.6, '#h'), B(7.3, 7.4, 20.4, 8.7, 9.2, 21.8, '#h')]
    els += tilt(axe, R(-22.5, 'x', 8.0, 7.6, 8.0))
    for _ in range(7):
        a = rng.uniform(0, 2 * math.pi)
        d = rng.uniform(6.0, 8.5)
        x, z = 8.0 + d * math.cos(a), 8.0 + d * math.sin(a)
        els.append(B(round(x - 0.8, 2), 0.0, round(z - 0.5, 2), round(x + 0.8, 2), 0.35, round(z + 0.5, 2), '#c',
                     r=R(rng.choice((0, 22.5, 45, -22.5)), 'y', round(x, 2), 0.0, round(z, 2))))
    return G.model({'k': OAK_BARK, 't': OAK_TOP, 'i': STEEL, 'h': STRIPPED_DARK, 'c': STRIPPED}, els,
                   particle=OAK_BARK)


def fo_sawhorse(G):
    """A sawhorse with a log on it half cut through, the bow saw left in the cut, sawdust under it."""
    W, K, T = '#w', '#k', '#t'
    els = []
    for x in (1.0, 13.0):
        l1, _ = stem(x + 0.7, 0.0, 3.4, 11.6, 1.4, W, 'x', 22.5)
        l2, _ = stem(x + 0.7, 0.0, 12.6, 11.6, 1.4, W, 'x', -22.5)
        els += [l1, l2]
    els += [B(0.4, 9.8, 6.6, 15.6, 11.0, 9.4, W)]
    els += lying(-6.0, 22.0, 13.4, 8.0, 2.8, K, T)
    els += [B(10.6, 13.0, 5.0, 11.2, 16.6, 11.0, T), B(10.7, 16.0, 7.6, 11.1, 23.0, 8.4, W),
            B(10.7, 22.4, 7.6, 11.1, 23.0, 15.2, W), B(10.7, 16.0, 14.6, 11.1, 23.0, 15.2, W),
            B(10.75, 11.0, 7.0, 11.05, 16.4, 15.0, '#i')]
    els += [B(5.0, 0.0, 5.0, 13.0, 0.5, 11.0, '#s'), B(7.0, 0.5, 6.0, 11.4, 1.0, 10.0, '#s')]
    return G.model({'w': STRIPPED_SPRUCE, 'k': SPRUCE_BARK, 't': SPRUCE_TOP, 'i': STEEL, 's': BIRCH}, els,
                   particle=STRIPPED_SPRUCE)


def fo_cut_lengths(G):
    """A stack of cut lengths of log beside the way, two stakes holding it, a canvas thrown over one end."""
    K, T = '#k', '#t'
    els = []
    for (y, zs) in ((2.4, (2.6, 7.6, 12.6)), (6.6, (5.1, 10.1)), (10.8, (7.6,))):
        for z in zs:
            els += lying(-6.0, 8.0, y, z, 2.4, K, T) + lying(8.0, 22.0, y, z, 2.4, K, T)
    els += [B(-7.6, 0.0, 0.6, -6.2, 13.0, 2.0, '#w'), B(-7.6, 0.0, 14.0, -6.2, 13.0, 15.4, '#w'),
            B(22.2, 0.0, 0.6, 23.6, 13.0, 2.0, '#w'), B(22.2, 0.0, 14.0, 23.6, 13.0, 15.4, '#w')]
    els += [B(13.0, 13.2, 4.6, 22.4, 13.6, 10.6, '#c'), B(13.0, 6.0, 10.4, 22.4, 13.6, 10.8, '#c'),
            B(13.0, 6.0, 4.4, 22.4, 13.6, 4.8, '#c')]
    return G.model({'k': BARK, 't': BARK_TOP, 'w': STRIPPED_DARK, 'c': G.NS + 'canvas_sheet'}, els, particle=BARK)


def fo_mushroom_basket(G):
    """A forager's basket set down by a tree: wicker, a handle, full of mushrooms, a cloth over its edge."""
    els = ring('y', 8.0, 8.0, 4.4, 3.6, 0.0, 5.6, '#h', top='#h') + drum(8.0, 8.0, 3.8, 0.0, 0.6, '#h')
    els += [B(3.4, 5.6, 7.4, 4.2, 12.0, 8.6, '#w'), B(11.8, 5.6, 7.4, 12.6, 12.0, 8.6, '#w'),
            B(3.4, 11.2, 7.4, 12.6, 12.0, 8.6, '#w')]
    rng = random.Random(9484)
    for _ in range(7):
        x, z = rng.uniform(5.0, 11.0), rng.uniform(5.0, 11.0)
        s = rng.uniform(1.8, 2.8)
        els += [B(x - 0.5, 4.0, z - 0.5, x + 0.5, 5.6, z + 0.5, '#s'),
                B(x - s / 2, 5.4, z - s / 2, x + s / 2, 6.6, z + s / 2, rng.choice(('#a', '#b', '#a')))]
    els += [B(9.4, 4.2, 3.2, 13.2, 6.2, 4.2, '#c'), B(10.0, 1.2, 3.0, 12.8, 4.4, 3.4, '#c')]
    return G.model({'h': G.NS + 'wicker', 'w': STRIPPED, 's': STEM, 'a': CAP_BROWN, 'b': CAP_RED,
                    'c': G.NS + 'fo_blanket'}, els, particle=G.NS + 'wicker')


def fo_bird_box(G):
    """A bird box on a tree's trunk (the bark behind it at z = 0): a little house of boards on a back board, a
    round hole and a perch, a pitched roof of two boards, moss on its ridge."""
    P, D = '#p', '#d'
    els = [B(4.2, 0.6, 0.0, 11.8, 13.4, 1.0, D),
           B(4.8, 2.0, 1.0, 11.2, 9.0, 6.4, P), B(6.7, 5.6, 6.4, 9.3, 7.4, 6.5, '#h'),
           B(7.6, 3.8, 6.0, 8.4, 4.4, 8.4, '#w'), B(4.4, 1.4, 0.6, 11.6, 2.0, 7.0, D)]
    els += [B(1.6, 11.0, 0.8, 8.0, 12.0, 7.4, D, r=R(45, 'z', 8.0, 12.0, 4.1)),
            B(8.0, 11.0, 0.8, 14.4, 12.0, 7.4, D, r=R(-45, 'z', 8.0, 12.0, 4.1)),
            B(6.6, 11.0, 1.6, 9.4, 12.6, 6.6, '#m')]
    els += [B(5.6, 9.0, 1.0, 10.4, 9.8, 6.4, P), B(6.6, 9.8, 1.0, 9.4, 10.8, 6.4, P)]
    return G.model({'p': OAK_PLANK, 'd': DARK, 'h': COAL, 'w': STRIPPED, 'm': MOSS}, els, particle=OAK_PLANK)


def fo_trail_cairn(G):
    """A trail cairn: field stones piled where a path leaves the road, a stick in its top with a strip of red cloth
    to mark the way."""
    rng = random.Random(9486)
    els = []
    for (y, r, n) in ((0.0, 5.4, 6), (3.0, 4.0, 5), (5.6, 2.6, 3), (7.8, 1.4, 1)):
        for k in range(n):
            a = k * 2 * math.pi / max(1, n) + rng.uniform(-0.3, 0.3)
            d = r * 0.55 if n > 1 else 0.0
            x, z = 8.0 + d * math.cos(a), 8.0 + d * math.sin(a)
            s = rng.uniform(1.6, 2.4) + r * 0.15
            els.append(B(round(x - s, 2), y, round(z - s * 0.8, 2), round(x + s, 2), round(y + rng.uniform(2.4, 3.2), 2),
                         round(z + s * 0.8, 2), rng.choice(('#s', '#s', '#m', '#t')),
                         r=R(rng.choice((0, 22.5, -22.5, 45)), 'y', round(x, 2), y, round(z, 2))))
    st, top = stem(8.4, 7.0, 7.6, 12.0, 0.9, '#w', 'z', -22.5)
    els += [st, B(top[0] - 0.2, top[1] - 3.2, top[2] - 0.05, top[0] + 3.4, top[1] - 1.0, top[2] + 0.05, '#c')]
    return G.model({'s': COBBLE, 'm': MOSSY, 't': TUFF, 'w': BARK, 'c': RED}, els, particle=COBBLE)


# ----------------------------------------------------------------------------------------------------- build
def build(G):
    """(built models, their light centres, base models). Called by gen_world_props.main()."""
    paint(G)
    built, lights = {}, {}
    for name, fn in (('fo_lamp', fo_lamp), ('fo_lamp_wall', fo_lamp_wall), ('fo_lamp_hang', fo_lamp_hang),
                     ('fo_lamp_stand', fo_lamp_stand), ('fo_fire_pit', fo_fire_pit)):
        m, centres = fn(G)
        built[name] = m
        lights[name] = [[round(v, 2) for v in c] for c in centres]
    built.update({
        'fo_bench': fo_bench(G), 'fo_cot': fo_cot(G), 'fo_staff_stand': fo_staff_stand(G),
        'fo_drying_rack': fo_drying_rack(G), 'fo_heart_sapling': fo_heart_sapling(G),
        'fo_rite_table': fo_rite_table(G), 'fo_log_sledge': fo_log_sledge(G), 'fo_lumber_board': fo_lumber_board(G),
        'fo_nets': fo_nets(G), 'fo_resin_pots': fo_resin_pots(G), 'fo_root_seal': fo_root_seal(G),
        'fo_shrine_bell': fo_shrine_bell(G), 'fo_signal_horn': fo_signal_horn(G),
        'fo_tapping_bench': fo_tapping_bench(G),
        'fo_axe_stump': fo_axe_stump(G), 'fo_sawhorse': fo_sawhorse(G), 'fo_cut_lengths': fo_cut_lengths(G),
        'fo_mushroom_basket': fo_mushroom_basket(G), 'fo_bird_box': fo_bird_box(G), 'fo_trail_cairn': fo_trail_cairn(G),
    })
    bases = {'fo_plate_' + s: name_board(G, s) for s in STYLES}
    for n, (_, style) in NAMES.items():
        built['fo_name_' + n] = G.child(bases['fo_plate_' + style]['elements'], G.NS + 'fo_plate_' + style,
                                        {'t': G.NS + 'fo_name_' + n})
    board = G.board()
    for b, icon in list(BOARDS.items()) + list(BOARDS_FORKS.items()):
        built['board_fo_' + b] = G.child(board['elements'], G.NS + 'board', {'icon': icon})
    sign = M.shop_sign(G)
    for s, icon in SIGNS.items():
        built['sign_fo_' + s] = G.child(sign['elements'], G.NS + 'shop_sign', {'icon': icon})
    return built, lights, bases
