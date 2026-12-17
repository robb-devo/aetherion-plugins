"""The interiors' family of world props (2026-12-17): the furniture of the main island's houses, shops, inns and
halls (AetherionHub/tools/mainisle/interiors.py places them, by what a house is for). gen_world_props.py builds
them with the rest (codes 8800..8899 on minecraft:turtle_scute) and checks them with the same rules; this file only
holds their shapes and textures.

Robb, 2026-12-16: furniture and objects are never built from blocks, always props; many and clean, but not so many
that a server or a client lags (small pieces joined into one model, moderate cubes and textures, almost all
static). So a model here is a whole corner of a room: a bed with its chest, its candle and the rug beside it; a
hearth with its fire, its kettle and the armchair before it; a shop's shelves with their wares. A room needs three
to six of them.

Model space as in gen_world_props.py: 16 px = 1 block, every coordinate inside -16..32, element rotations only by
-45/-22.5/0/22.5/45. A piece faces +z (into the room); what stands against a wall has the wall at its back row's
z (0, or -16 for the bar). The cell of its foot is x 0..16, z 0..16; the cells it covers are listed with its piece
in interiors.PIECES. What rises over two blocks has its foot at y = -16 (FOOT), the rest at y = 0. Seats are
SEAT_TOP px over the floor (interiors writes them for WorldSeats).
"""
import math
import random

from gen_hub_props import box, face_box, tiled
from main_props import B, R, octo, ring, drum, lying, lying_z, wheel, cask, crate, sprite_z, sprite_x, tilt
from main_props import shop_sign, _lettering

OAK = 'minecraft:block/oak_planks'
OAK_LOG = 'minecraft:block/stripped_oak_log'
SPRUCE = 'minecraft:block/stripped_spruce_log'
PLANK = 'minecraft:block/spruce_planks'
DARK = 'minecraft:block/dark_oak_planks'
TAR = 'minecraft:block/stripped_dark_oak_log'
BIRCH = 'minecraft:block/birch_planks'
IRON = 'minecraft:block/polished_blackstone'
SOOT = 'minecraft:block/blackstone'
BRICK = 'minecraft:block/bricks'
STONE = 'minecraft:block/stone_bricks'
SMOOTH = 'minecraft:block/smooth_stone'
ANDESITE = 'minecraft:block/polished_andesite'
TUFF_B = 'minecraft:block/tuff_bricks'
WAX = 'minecraft:block/white_terracotta'
LINEN = 'minecraft:block/white_wool'
CHINA = 'minecraft:block/calcite'
CLAY = 'minecraft:block/terracotta'
CLAY_O = 'minecraft:block/orange_terracotta'
LEATHER = 'minecraft:block/brown_terracotta'
RED_LEATHER = 'minecraft:block/red_terracotta'
BAIZE = 'minecraft:block/green_wool'
HAY = 'minecraft:block/hay_block_side'
HAY_TOP = 'minecraft:block/hay_block_top'
FIRE = 'minecraft:block/campfire_fire'
LOGS_LIT = 'minecraft:block/campfire_log_lit'
FLAME = 'minecraft:block/fire_0'
GOLD = 'minecraft:block/gold_block'
COPPER = 'minecraft:block/cut_copper'
ANVIL = 'minecraft:block/anvil'
BARREL = 'minecraft:block/barrel_top'
BOOKS = 'minecraft:block/bookshelf'

QUILTS = {'red': ((156, 52, 44), (214, 170, 82)), 'blue': ((48, 78, 134), (226, 214, 186)),
          'green': ((60, 104, 66), (216, 186, 104)), 'ochre': ((192, 140, 52), (122, 62, 44))}
TRADES = {
    # a shop's wares: (the picture on the top shelves, the second one, the goods in bulk on the low shelf, a second
    # bulk) -- vanilla icons and blocks
    'baker': ('minecraft:item/bread', 'minecraft:item/cookie', 'minecraft:block/hay_block_side', 'minecraft:item/cake'),
    'tailor': ('minecraft:item/string', 'minecraft:item/leather', 'minecraft:block/red_wool',
               'minecraft:block/blue_wool'),
    'cobbler': ('minecraft:item/iron_boots', 'minecraft:item/leather', 'minecraft:block/brown_terracotta',
                'minecraft:item/rabbit_hide'),
    'apothecary': ('minecraft:item/experience_bottle', 'minecraft:item/honey_bottle', 'minecraft:block/dried_kelp_side',
                   'minecraft:item/glass_bottle'),
    'books': ('minecraft:item/book', 'minecraft:item/writable_book', 'minecraft:block/bookshelf',
              'minecraft:item/map'),
    'chandler': ('minecraft:item/candle', 'minecraft:item/white_candle', 'minecraft:block/honeycomb_block',
                 'minecraft:item/honeycomb'),
    'butcher': ('minecraft:item/porkchop', 'minecraft:item/beef', 'minecraft:block/stripped_oak_log',
                'minecraft:item/mutton'),
    'armourer': ('minecraft:item/iron_chestplate', 'minecraft:item/iron_helmet', 'minecraft:block/iron_bars',
                 'minecraft:item/iron_sword'),
    'jeweller': ('minecraft:item/emerald', 'minecraft:item/gold_ingot', 'minecraft:block/red_wool',
                 'minecraft:item/amethyst_shard'),
    'saddler': ('minecraft:item/saddle', 'minecraft:item/lead', 'minecraft:block/brown_terracotta',
                'minecraft:item/leather'),
    'potter': ('minecraft:item/flower_pot', 'minecraft:item/brick', 'minecraft:block/terracotta',
               'minecraft:item/bowl'),
    'clock': ('minecraft:item/clock_00', 'minecraft:item/compass_16', 'minecraft:block/dark_oak_planks',
              'minecraft:item/spyglass'),
    'fishmonger': ('minecraft:item/cod', 'minecraft:item/salmon', 'minecraft:block/packed_ice',
                   'minecraft:item/tropical_fish'),
    'greengrocer': ('minecraft:item/apple', 'minecraft:item/carrot', 'minecraft:block/melon_side',
                    'minecraft:item/beetroot'),
}

SIGNS = {
    # the hanging signs of the houses the roster gives a new use (2026-12-17): the picture on the board
    'bazaar': 'minecraft:item/gold_ingot', 'betting': 'minecraft:item/rabbit_foot', 'pawn': 'minecraft:item/gold_nugget',
}
SKILL_BOARDS = {
    # the city's finger boards (2026-12-17, Robb: signposts in the city to the skill areas): the place and what is
    # done there, lettered on both faces (props.signpost hangs board_skill_<key> where a post's note asks for them)
    'southridge': ('SOUTHRIDGE', 'MINING'), 'gullrest': ('GULLREST', 'FISHING'),
    'clucksworth': ('CLUCKSWORTH', 'FARMING'), 'eastwood': ('EASTWOOD', 'FORAGING'),
    'colosseum': ('COLOSSEUM', 'COMBAT'), 'borderlands': ('BORDERLANDS', 'COMBAT'),
    'deepgate': ('DEEPGATE', 'DUNGEON HUB'), 'anker': ('ANKER HARBOUR', 'SHIPS'),
    'skyreach': ('SKYREACH', 'THE HIGH BELL'), 'lullvane': ('LULLVANE', 'THE MARKET'),
}

_NAMES = (
    ['in_bed_' + q for q in QUILTS]
    + ['in_hearth', 'in_table', 'in_dresser', 'in_wardrobe', 'in_kitchen', 'in_counter', 'in_bar', 'in_round_table',
       'in_long_table', 'in_cargo', 'in_barrel_rack', 'in_hand_cart', 'in_workbench', 'in_lumber', 'in_clerk_desk',
       'in_cabinet', 'in_bookcase', 'in_study_table', 'in_strongbox', 'in_lectern', 'in_stall', 'in_tack', 'in_hay',
       'in_boat', 'in_smoke_rack', 'in_nets', 'in_forge', 'in_anvil', 'in_smith_rack',
       'in_card_table', 'in_flour', 'in_arms', 'in_bunk', 'in_chandelier']
    + ['in_wares_' + t for t in TRADES]
    # the life round's second half (2026-12-17, codes from 8852): the new houses' signs, the city's lettered boards
    + ['sign_' + k for k in SIGNS] + ['board_skill_' + k for k in SKILL_BOARDS]
)
CODES = {name: 8800 + i for i, name in enumerate(_NAMES)}
assert max(CODES.values()) <= 8899
TALL = ('in_hearth', 'in_dresser', 'in_wardrobe', 'in_kitchen', 'in_bar', 'in_cargo', 'in_workbench', 'in_lumber',
        'in_cabinet', 'in_bookcase', 'in_smoke_rack', 'in_nets', 'in_forge', 'in_smith_rack', 'in_arms',
        'in_bunk') + tuple('in_wares_' + t for t in TRADES)
FOOT = {name: -16 for name in TALL}
SEAT_TOP = 8.6
F = -16.0                                                      # the floor of a tall piece


# ----------------------------------------------------------------------------------------------------- helpers
def legs(x0, z0, x1, z1, y0, y1, t, tex):
    """Four square legs of thickness t in the corners of a rectangle."""
    return [B(x, y0, z, x + t, y1, z + t, tex) for (x, z) in ((x0, z0), (x1 - t, z0), (x0, z1 - t), (x1 - t, z1 - t))]


def stool(cx, cz, y0=0.0, tex='#w', seat='#s'):
    """A three-legged stool, its seat SEAT_TOP over y0."""
    top = y0 + SEAT_TOP
    els = octo(B(cx - 3.4, top - 1.2, cz - 3.4, cx + 3.4, top, cz + 3.4, seat), [cx, top - 1.2, cz])
    els += [B(cx - 0.6, y0, cz - 3.0, cx + 0.6, top - 1.2, cz - 1.8, tex, r=R(-22.5, 'x', cx, top - 1.2, cz - 2.4)),
            B(cx - 3.0, y0, cz + 1.6, cx - 1.8, top - 1.2, cz + 2.8, tex, r=R(22.5, 'z', cx - 2.4, top - 1.2, cz + 2.2)),
            B(cx + 1.8, y0, cz + 1.6, cx + 3.0, top - 1.2, cz + 2.8, tex, r=R(-22.5, 'z', cx + 2.4, top - 1.2, cz + 2.2))]
    return els


def chair(cx, cz, back, y0=0.0, tex='#w', seat='#s'):
    """A chair whose sitter looks away from `back` ('n', 's', 'e', 'w': the side its back is on)."""
    top = y0 + SEAT_TOP
    els = [B(cx - 4.4, top - 1.2, cz - 4.4, cx + 4.4, top, cz + 4.4, seat)]
    els += legs(cx - 4.2, cz - 4.2, cx + 4.2, cz + 4.2, y0, top - 1.2, 1.2, tex)
    if back in ('n', 's'):
        z = cz - 4.4 if back == 'n' else cz + 3.2
        els += [B(cx - 4.4, top, z, cx - 3.2, top + 9.0, z + 1.2, tex), B(cx + 3.2, top, z, cx + 4.4, top + 9.0, z + 1.2, tex),
                B(cx - 3.2, top + 4.0, z + 0.2, cx + 3.2, top + 8.4, z + 1.0, seat)]
    else:
        x = cx - 4.4 if back == 'w' else cx + 3.2
        els += [B(x, top, cz - 4.4, x + 1.2, top + 9.0, cz - 3.2, tex), B(x, top, cz + 3.2, x + 1.2, top + 9.0, cz + 4.4, tex),
                B(x + 0.2, top + 4.0, cz - 3.2, x + 1.0, top + 8.4, cz + 3.2, seat)]
    return els


def bench(x0, x1, cz, y0=0.0, depth=7.0, tex='#w', seat='#p'):
    """A plank bench along x, its seat SEAT_TOP over y0, on two trestles."""
    top = y0 + SEAT_TOP
    els = tiled([x0, top - 1.4, cz - depth / 2], [x1, top, cz + depth / 2], seat)
    for x in (x0 + 1.5, x1 - 3.0):
        els += [B(x, y0, cz - depth / 2 + 0.6, x + 1.5, top - 1.4, cz - depth / 2 + 2.0, tex),
                B(x, y0, cz + depth / 2 - 2.0, x + 1.5, top - 1.4, cz + depth / 2 - 0.6, tex),
                B(x, y0 + 2.0, cz - depth / 2 + 1.0, x + 1.5, y0 + 3.2, cz + depth / 2 - 1.0, tex)]
    return els


def flame(x, y, z, k=1.0):
    """A small flame (the fire's own animated picture), unshaded."""
    e = box([x - 0.5 * k, y, z - 0.5 * k], [x + 0.5 * k, y + 1.6 * k, z + 0.5 * k], '#f', uv=[6, 6, 8, 10])
    e['shade'] = False
    return e


def candle(x, z, y0, h=4.0, holder=True):
    """A candle in a brass holder: (elements, its flame's middle)."""
    els = []
    if holder:
        els += octo(B(x - 1.6, y0, z - 1.6, x + 1.6, y0 + 0.6, z + 1.6, '#b'), [x, y0, z])
        els.append(B(x - 0.7, y0 + 0.6, z - 0.7, x + 0.7, y0 + 1.6, z + 0.7, '#b'))
        y0 += 1.6
    els.append(B(x - 0.75, y0, z - 0.75, x + 0.75, y0 + h, z + 0.75, '#c'))
    els.append(flame(x, y0 + h, z))
    return els, (x, y0 + h + 0.8, z)


def plate(x, z, y, r=2.4, tex='#h'):
    return octo(B(x - r, y, z - r, x + r, y + 0.4, z + r, tex), [x, y, z])


def mug(x, z, y, tex='#w', band='#i'):
    return [B(x - 1.1, y, z - 1.1, x + 1.1, y + 2.6, z + 1.1, tex), B(x - 1.25, y + 1.8, z - 1.25, x + 1.25, y + 2.2, z + 1.25, band),
            B(x + 1.1, y + 0.6, z - 0.3, x + 1.9, y + 2.0, z + 0.3, tex)]


def jug(x, z, y, h=5.0, r=1.8, tex='#j'):
    return drum(x, z, r, y, y + h * 0.75, tex) + [B(x - r * 0.6, y + h * 0.75, z - r * 0.6, x + r * 0.6, y + h, z + r * 0.6, tex),
                                                  B(x + r, y + h * 0.3, z - 0.35, x + r + 1.0, y + h * 0.85, z + 0.35, tex)]


def book(x0, z0, x1, z1, y0, h, cover, turn=0.0):
    """A closed book lying flat: its cover, the paper's edge inset."""
    els = [B(x0, y0, z0, x1, y0 + h, z1, cover), B(x0 + 0.3, y0 + 0.3, z0 - 0.1, x1 - 0.5, y0 + h - 0.3, z1 + 0.1, '#e')]
    if turn:
        tilt(els, R(turn, 'y', (x0 + x1) / 2, y0, (z0 + z1) / 2))
    return els


def open_book(cx, cz, y, w=7.0, d=5.0, tilt_x=0.0):
    """An open book: two pages on a cover a little wider."""
    els = [B(cx - w / 2 - 0.4, y, cz - d / 2 - 0.4, cx + w / 2 + 0.4, y + 0.5, cz + d / 2 + 0.4, '#k'),
           B(cx - w / 2, y + 0.5, cz - d / 2, cx - 0.15, y + 1.2, cz + d / 2, '#n'),
           B(cx + 0.15, y + 0.5, cz - d / 2, cx + w / 2, y + 1.2, cz + d / 2, '#n')]
    if tilt_x:
        tilt(els, R(tilt_x, 'x', cx, y, cz))
    return els


def loaf(x, z, y, turn=0.0):
    els = [B(x - 2.2, y, z - 1.4, x + 2.2, y + 2.0, z + 1.4, '#l'), B(x - 1.6, y + 2.0, z - 1.0, x + 1.6, y + 2.6, z + 1.0, '#l')]
    if turn:
        tilt(els, R(turn, 'y', x, y, z))
    return els


def rug(x0, z0, x1, z1, y=0.0, tex='#r'):
    """A woven rug flat on the floor (half a px thick: one walks over it)."""
    e = face_box([x0, y, z0], [x1, y + 0.5, z1], tex)
    e['faces']['up']['uv'] = [0, 0, 16, 16]
    return [e]


def panel_front(x0, y0, x1, y1, z, tex, frame, n=2):
    """Raised panels on a cupboard's front at z (its doors): a frame and n panels."""
    els = []
    w = (x1 - x0) / n
    for k in range(n):
        a = x0 + k * w
        els.append(B(a + 1.0, y0 + 1.0, z, a + w - 1.0, y1 - 1.0, z + 0.5, tex))
        els.append(B(a + w / 2 - 0.5 if n == 1 else (a + w - 2.0 if k == 0 else a + 1.2), (y0 + y1) / 2 - 0.8,
                     z + 0.5, (a + w / 2 + 0.5) if n == 1 else (a + w - 1.2 if k == 0 else a + 2.0), (y0 + y1) / 2 + 0.8,
                     z + 1.1, '#i'))
    return els


# ------------------------------------------------------------------------------------------------ hidden faces
# A room holds a few of these models and a street a few dozen rooms, so every quad counts: the faces nobody can
# see are dropped when a model is built. Textures without one see-through pixel (read off the client's and the
# pack's own pictures when this was written); only an element wholly of these hides what lies on or in it.
OPAQUE = frozenset('minecraft:block/' + n for n in (
    'anvil', 'barrel_top', 'birch_planks', 'blackstone', 'blue_terracotta', 'blue_wool', 'bookshelf', 'bricks',
    'brown_terracotta', 'calcite', 'campfire_log_lit', 'coal_block', 'cyan_terracotta', 'dark_oak_planks',
    'dried_kelp_side', 'gold_block', 'gray_wool', 'green_terracotta', 'green_wool', 'hay_block_side',
    'hay_block_top', 'honeycomb_block', 'iron_block', 'magma', 'melon_side', 'oak_log_top', 'oak_planks',
    'orange_terracotta', 'packed_ice', 'polished_andesite', 'polished_blackstone', 'red_terracotta', 'red_wool',
    'smooth_stone', 'spruce_planks', 'stone_bricks', 'stripped_dark_oak_log', 'stripped_oak_log',
    'stripped_spruce_log', 'terracotta', 'tuff_bricks', 'white_concrete_powder', 'white_terracotta', 'white_wool',
    'yellow_terracotta', 'cut_copper')) | frozenset('aetherion:item/world/' + n for n in (
        'ash', 'brass', 'burlap', 'embers', 'in_pages', 'in_quilt_blue', 'in_quilt_green', 'in_quilt_ochre',
        'in_quilt_red', 'in_rug_blue', 'in_rug_red', 'in_spines', 'rope', 'straw', 'trough_water'))
AXES = {'down': (1, -1), 'up': (1, 1), 'north': (2, -1), 'south': (2, 1), 'west': (0, -1), 'east': (0, 1)}
HANGING = ('in_chandelier', 'in_skill_board')                  # its underside is in the air, not on a floor
EPS = 1e-6


def _turned(e):
    r = e.get('rotation')
    return bool(r and r.get('angle'))


def _covered(rect, rects):
    """Do the rectangles (a0, b0, a1, b1) together cover `rect` wholly?"""
    a0, b0, a1, b1 = rect
    cut_a = sorted({a0, a1} | {v for r in rects for v in (r[0], r[2]) if a0 < v < a1})
    cut_b = sorted({b0, b1} | {v for r in rects for v in (r[1], r[3]) if b0 < v < b1})
    for i in range(len(cut_a) - 1):
        for j in range(len(cut_b) - 1):
            ma, mb = (cut_a[i] + cut_a[i + 1]) / 2.0, (cut_b[j] + cut_b[j + 1]) / 2.0
            if not any(r[0] <= ma <= r[2] and r[1] <= mb <= r[3] for r in rects):
                return False
    return True


def hide(m, floor):
    """Drop the faces of model m that cannot be seen, and the elements left with none: an underside on the floor
    (at y = floor), and a face that lies on or inside elements of opaque textures on every side (a plate's foot on
    the table, the joints of tiled boards, a leg's end under the top). Elements turned by a rotation are left as
    they are, and hide nothing (an underside turned about y still lies on the floor). Returns the faces dropped."""
    els = m['elements']
    tex = m.get('textures', {})

    def opaque(e):
        if _turned(e) or len(e.get('faces', {})) < 6:
            return False
        for f in e['faces'].values():
            t = f['texture']
            t = tex.get(t[1:], t) if t.startswith('#') else t
            if t not in OPAQUE:
                return False
        return True

    solid = [opaque(e) for e in els]
    n = 0
    for i, a in enumerate(els):
        for name in list(a.get('faces', {})):
            k, s = AXES[name]
            c = a['from'][k] if s < 0 else a['to'][k]
            if name == 'down' and floor is not None and abs(c - floor) < EPS and (
                    not _turned(a) or a['rotation'].get('axis') == 'y'):
                del a['faces'][name]
                n += 1
                continue
            if _turned(a):
                continue
            o1, o2 = [j for j in range(3) if j != k]
            rect = (a['from'][o1], a['from'][o2], a['to'][o1], a['to'][o2])
            if rect[2] - rect[0] < EPS or rect[3] - rect[1] < EPS:
                continue                                       # a sheet seen edge on: leave it
            over = []
            for j, b in enumerate(els):
                if j == i or not solid[j]:
                    continue
                if s < 0 and not (b['from'][k] < c - EPS and c <= b['to'][k] + EPS):
                    continue
                if s > 0 and not (b['from'][k] <= c + EPS and c < b['to'][k] - EPS):
                    continue
                r = (b['from'][o1], b['from'][o2], b['to'][o1], b['to'][o2])
                if r[0] < rect[2] - EPS and r[2] > rect[0] + EPS and r[1] < rect[3] - EPS and r[3] > rect[1] + EPS:
                    over.append(r)
            if over and _covered(rect, over):
                del a['faces'][name]
                n += 1
    m['elements'] = [e for e in els if e.get('faces')]
    return n


# ---------------------------------------------------------------------------------------------------- textures
def paint(G):
    """The family's own textures: the patchwork quilts, two rugs, the pages of a book, rows of book spines."""
    for i, (name, (main, second)) in enumerate(QUILTS.items()):
        def quilt(x, y, main=main, second=second):
            if (x % 8 in (0, 7)) or (y % 8 in (0, 7)):
                return tuple(int(v * 0.72) for v in main)               # the seams
            cell = (x // 8 + y // 8) % 2
            if cell:
                return second if (x + y) % 4 else tuple(int(v * 0.9) for v in second)
            return main if (x * 3 + y) % 7 else tuple(int(v * 0.86) for v in main)
        G._paint('in_quilt_' + name, 8800 + i, 5, quilt)

    def rug(field, border, motif):
        def fn(x, y):
            if x in (0, 15) or y in (0, 15):
                return tuple(int(v * 0.7) for v in border)
            if x in (1, 14) or y in (1, 14):
                return border
            if x in (2, 13) or y in (2, 13):
                return field
            d = abs(x - 7.5) + abs(y - 7.5)
            if d < 2.2:
                return motif
            if abs(d - 4.5) < 0.6:
                return border
            if (x + y) % 6 == 0 and d > 5.5:
                return motif
            return field
        return fn
    G._paint('in_rug_red', 8810, 4, rug((132, 40, 36), (206, 164, 82), (44, 58, 92)))
    G._paint('in_rug_blue', 8811, 4, rug((46, 62, 104), (196, 170, 112), (156, 52, 44)))

    def pages(x, y):
        if x in (7, 8):
            return (178, 160, 128)                                       # the fold
        if y in (2, 4, 6, 8, 10, 12) and 1 < x < 14 and x not in (6, 9) and (x * 7 + y) % 5:
            return (96, 84, 72)                                          # the lines of ink
        return (234, 224, 198)
    G._paint('in_pages', 8812, 3, pages)

    def spines(x, y):
        # a row of book spines filling the picture: colours by column groups, a gilt band
        k = (x // 2 + (3 if x >= 8 else 0)) % 6
        c = ((124, 40, 36), (44, 66, 110), (62, 96, 60), (120, 86, 44), (88, 40, 82), (150, 112, 52))[k]
        if x % 2 == 1 and (x // 2) % 3 == 0:
            return tuple(int(v * 0.8) for v in c)
        if y in (3, 12):
            return (206, 170, 82)
        if y == 0 or y == 15:
            return tuple(int(v * 0.7) for v in c)
        return c
    G._paint('in_spines', 8813, 4, spines)


# ----------------------------------------------------------------------------------------------------- the home
def bed(G):
    """A bed with its head to the wall, the quilt (#q) over it, a pillow; beside its head a blanket chest with a
    candle and a jug on it; a rug before the chest (one walks over it). Two by two cells: the bed on the left
    column, the chest at the back right, the rug at the front right."""
    els = []
    # the frame: posts, a carved head board, a low foot board, side rails
    for (x, z, h) in ((0.6, 0.4, 15.0), (13.4, 0.4, 15.0), (0.6, 29.6, 9.0), (13.4, 29.6, 9.0)):
        els.append(B(x, 0.0, z, x + 2.0, h, z + 2.0, '#w'))
        els.append(B(x - 0.3, h, z - 0.3, x + 2.3, h + 1.0, z + 2.3, '#w'))
    els += [B(2.6, 4.0, 0.8, 13.4, 13.4, 1.8, '#d'), B(2.6, 13.4, 0.6, 13.4, 14.4, 2.0, '#w'),
            B(4.0, 6.0, 1.8, 12.0, 11.6, 2.2, '#w'),
            B(2.6, 3.0, 30.0, 13.4, 8.4, 31.0, '#d'), B(2.6, 8.4, 29.8, 13.4, 9.0, 31.2, '#w'),
            B(1.0, 2.6, 2.4, 2.4, 5.0, 29.6, '#w'), B(13.6, 2.6, 2.4, 15.0, 5.0, 29.6, '#w')]
    # the mattress, the pillow, the quilt with its sides hanging down
    els += tiled([2.0, 5.0, 2.4], [14.0, 8.0, 29.6], '#m')
    els += [B(3.2, 8.0, 3.0, 12.8, 10.4, 8.4, '#m', r=R(-22.5, 'x', 8.0, 8.0, 3.0))]
    els += tiled([1.6, 8.0, 10.0], [14.4, 9.2, 29.8], '#q')
    els += [B(1.2, 4.2, 10.0, 1.6, 9.2, 29.8, '#q'), B(14.4, 4.2, 10.0, 14.8, 9.2, 29.8, '#q'),
            B(1.6, 4.2, 29.8, 14.4, 9.2, 30.0, '#q'),
            B(1.8, 8.6, 9.0, 14.2, 9.8, 11.4, '#q')]                             # its folded edge
    # the blanket chest at the head's side
    els += [B(17.4, 0.0, 1.0, 30.6, 8.0, 12.6, '#d'), B(17.0, 8.0, 0.6, 31.0, 9.6, 13.0, '#w'),
            B(17.2, 1.0, 12.6, 18.4, 8.0, 13.2, '#i'), B(29.6, 1.0, 12.6, 30.8, 8.0, 13.2, '#i'),
            B(23.0, 5.0, 12.6, 25.0, 7.6, 13.3, '#b')]
    c, centre = candle(27.0, 4.6, 9.6, 3.6)
    els += c
    els += jug(21.0, 5.0, 9.6, 4.6, 1.6)
    els += [B(18.4, 9.6, 8.2, 25.0, 10.8, 12.2, '#q')]                         # a folded shawl
    els += rug(16.6, 16.8, 31.4, 31.2)
    els += [B(18.6, 0.5, 26.0, 22.0, 1.8, 30.0, '#d'), B(23.4, 0.5, 26.4, 26.8, 1.8, 30.4, '#d')]   # slippers
    return els, [centre]


def bed_base(G):
    els, centres = bed(G)
    return G.model({'w': OAK_LOG, 'd': OAK, 'm': LINEN, 'q': G.NS + 'in_quilt_red', 'i': IRON, 'b': G.BRASS,
                    'c': WAX, 'f': FLAME, 'j': CLAY, 'r': G.NS + 'in_rug_red'}, els, particle=OAK), centres


def hearth(G):
    """The hearth of a home: a fireplace of stone three cells wide with a chimney breast up to the ceiling, a
    fire of logs, a kettle on a crane over it, a mantel with candlesticks and pots, a log basket, a rug before it
    (one walks over it) and an armchair at its side looking at the fire. Foot at y = -16."""
    els = []
    # the hearth stone and the jambs
    els += tiled([-15.0, F, 0.0], [31.0, F + 1.0, 15.0], '#h')
    els += tiled([-14.0, F + 1.0, 0.0], [-5.0, F + 19.0, 11.0], '#s') + tiled([21.0, F + 1.0, 0.0], [30.0, F + 19.0, 11.0], '#s')
    els += tiled([-5.0, F + 1.0, 0.0], [21.0, F + 19.0, 3.0], '#k')                  # the sooty back of the fire
    # the mantel beam and shelf, the breast over it to the ceiling
    els += tiled([-15.0, F + 19.0, 0.0], [31.0, F + 22.5, 12.0], '#t')
    els += tiled([-15.6, F + 22.5, 0.0], [31.6, F + 24.0, 13.0], '#w')
    els += tiled([-12.0, F + 24.0, 0.0], [28.0, 32.0, 9.0], '#s')
    els += [B(-12.6, 22.0, 0.0, 28.6, 23.2, 9.6, '#t')]                                # a string course
    # the fire: logs, embers, two crossed sheets of flame, firedogs
    els += [B(-2.0, F + 1.0, 3.0, 18.0, F + 2.0, 10.0, '#e', shade=False)]
    for (x0, z, r) in ((-1.0, 5.0, 1.8), (1.0, 8.0, 1.6)):
        els += lying(x0, x0 + 16.0, F + 2.0 + r, z, r, '#l', '#l')
    for a in (45, -45):
        e = face_box([0.0, F + 2.0, 6.5], [16.0, F + 15.0, 6.5], '#f')
        e['faces'] = {'north': {'texture': '#f', 'uv': [0, 0, 16, 16]}, 'south': {'texture': '#f', 'uv': [16, 0, 0, 16]}}
        e['rotation'] = R(a, 'y', 8.0, F + 2.0, 6.5)
        e['shade'] = False
        els.append(e)
    els += [B(-3.0, F + 1.0, 9.0, -1.6, F + 6.0, 10.4, '#i'), B(17.6, F + 1.0, 9.0, 19.0, F + 6.0, 10.4, '#i')]
    # the crane and the kettle
    els += [B(-4.6, F + 2.0, 6.0, -3.4, F + 16.0, 7.2, '#i'), B(-4.6, F + 14.8, 6.0, 9.0, F + 15.8, 7.2, '#i'),
            B(8.4, F + 11.6, 6.3, 9.2, F + 14.8, 6.9, '#i')]
    els += octo(B(5.6, F + 7.0, 3.4, 12.0, F + 11.6, 9.8, '#i'), [8.8, F + 7.0, 6.6])
    els += [B(7.0, F + 11.6, 4.8, 10.6, F + 12.4, 8.4, '#i'), B(12.0, F + 9.6, 6.1, 14.0, F + 10.4, 7.1, '#i')]
    # on the mantel: two candlesticks, a pot, a jug, two plates standing
    centres = []
    for x in (-12.0, 28.0):
        c, centre = candle(x, 6.0, F + 24.0, 4.4)
        els += c
        centres.append(centre)
    els += jug(-6.0, 6.4, F + 24.0, 5.4, 1.9)
    els += drum(22.0, 6.4, 2.4, F + 24.0, F + 28.0, '#j', '#e')
    for x in (2.0, 9.0):
        els += octo(B(x, F + 24.0, 3.4, x + 5.0, F + 29.0, 4.0, '#p'), [x + 2.5, F + 26.5, 3.7], 'z')
    # the log basket at the left jamb
    els += drum(-11.0, 14.4, 3.4, F + 1.0, F + 6.0, '#b')
    els += lying(-14.0, -7.0, F + 6.6, 13.4, 1.2, '#l', '#l') + lying(-14.6, -8.0, F + 7.2, 15.2, 1.1, '#l', '#l')
    # the rug before the fire, the armchair at the right looking at it
    els += rug(-12.0, 16.0, 14.0, 30.0, F)
    ch = []
    cx, cz = 24.0, 23.0
    ch += [B(cx - 6.0, F + 6.0, cz - 5.0, cx + 6.0, F + 8.6, cz + 6.0, '#u'),
           B(cx - 6.0, F, cz - 5.0, cx + 6.0, F + 6.0, cz + 6.0, '#w'),
           B(cx - 6.0, F + 8.6, cz + 4.0, cx + 6.0, F + 22.0, cz + 6.4, '#u'),
           B(cx - 7.0, F, cz - 5.4, cx - 5.6, F + 14.0, cz + 6.4, '#w'), B(cx + 5.6, F, cz - 5.4, cx + 7.0, F + 14.0, cz + 6.4, '#w'),
           B(cx - 7.2, F + 14.0, cz - 5.6, cx - 5.4, F + 15.0, cz + 6.6, '#t'), B(cx + 5.4, F + 14.0, cz - 5.6, cx + 7.2, F + 15.0, cz + 6.6, '#t'),
           B(cx - 5.0, F + 8.6, cz - 4.0, cx + 5.0, F + 10.0, cz + 4.0, '#u')]
    els += tilt(ch, R(45, 'y', cx, F, cz))
    return G.model({'h': SMOOTH, 's': STONE, 'k': SOOT, 't': TAR, 'w': OAK, 'e': G.NS + 'embers', 'l': LOGS_LIT,
                    'f': FIRE, 'i': IRON, 'b': G.NS + 'wicker', 'j': CLAY, 'p': CHINA, 'c': WAX, 'u': RED_LEATHER,
                    'r': G.NS + 'in_rug_red'}, els, particle=STONE), [(8.0, F + 7.0, 6.5)] + centres


def table(G):
    """A kitchen table against the wall, set: a cloth runner, a loaf on its board, a jug, plates and mugs, a candle;
    a bench before it. Two by two cells: the table at the back, the bench at the front."""
    els = tiled([1.0, 11.4, 1.0], [31.0, 13.0, 14.6], '#p')
    els += legs(2.0, 2.0, 30.0, 13.6, 0.0, 11.4, 1.8, '#w')
    els += [B(3.8, 3.0, 2.6, 28.2, 4.2, 3.8, '#w'), B(3.8, 3.0, 11.8, 28.2, 4.2, 13.0, '#w')]
    els += tiled([6.0, 13.0, 3.4], [26.0, 13.3, 12.4], '#m')
    els += [B(5.0, 13.3, 4.0, 12.0, 13.9, 9.0, '#w')] + loaf(8.5, 6.5, 13.9, 22.5)
    els += jug(16.0, 4.6, 13.3, 5.6, 1.8)
    for (x, z) in ((22.0, 9.0), (11.0, 11.0)):
        els += plate(x, z, 13.3)
    els += mug(25.0, 5.0, 13.3) + mug(19.8, 11.4, 13.3)
    c, centre = candle(28.0, 3.6, 13.0, 3.6)
    els += c
    els += bench(2.0, 30.0, 23.0)
    return G.model({'p': OAK, 'w': OAK_LOG, 'm': LINEN, 'l': HAY_TOP, 'j': CLAY, 'h': CHINA, 'i': IRON,
                    'b': G.BRASS, 'c': WAX, 'f': FLAME}, els, particle=OAK), [centre]


def dresser(G):
    """A dresser against the wall: a cupboard with two doors and a drawer, shelves over it with plates standing
    and jugs and cups hung from hooks; a cornice. Two cells wide; foot at y = -16."""
    els = tiled([1.0, F, 0.0], [31.0, F + 15.0, 12.0], '#d')
    els += [B(0.6, F + 15.0, 0.0, 31.4, F + 16.6, 13.0, '#w')]
    els += panel_front(2.0, F + 1.0, 30.0, F + 11.0, 12.0, '#p', '#w', 2)
    els += [B(3.0, F + 11.6, 12.0, 29.0, F + 14.2, 12.6, '#p'), B(14.4, F + 12.4, 12.6, 17.6, F + 13.4, 13.2, '#b')]
    # the shelves: back, sides, three boards, a cornice
    els += tiled([2.0, F + 16.6, 0.0], [30.0, 21.0, 1.0], '#p')
    els += [B(1.0, F + 16.6, 0.0, 2.6, 21.0, 6.0, '#w'), B(29.4, F + 16.6, 0.0, 31.0, 21.0, 6.0, '#w')]
    for y in (F + 24.0, 14.0):
        els += [B(2.6, y, 0.0, 29.4, y + 1.0, 5.6, '#w'), B(2.6, y + 1.0, 3.6, 29.4, y + 1.6, 4.0, '#w')]
    els += [B(0.4, 21.0, 0.0, 31.6, 22.6, 7.0, '#w'), B(1.0, 19.6, 4.0, 31.0, 21.0, 6.4, '#d')]
    # plates standing on the lower shelves, cups on hooks, jugs on the top
    for (y, xs) in ((F + 25.0, (5.0, 11.0, 17.0)), (15.0, (8.0, 14.0, 20.0, 26.0))):
        for x in xs:
            els += octo(B(x - 2.6, y, 1.2, x + 2.6, y + 5.2, 1.8, '#h'), [x, y + 2.6, 1.5], 'z')
    for x in (23.0, 27.0):
        els += [B(x - 0.2, F + 30.0, 2.0, x + 0.2, F + 31.0, 4.6, '#i')] + mug(x, 4.0, F + 26.4, '#h', '#j')
    els += jug(6.0, 4.0, F + 17.0, 6.0, 2.0) + jug(24.0, 4.0, F + 17.0, 5.0, 1.7, '#h')
    els += drum(15.0, 4.0, 2.2, F + 16.6, F + 20.0, '#j', '#e')
    els += jug(10.0, 3.4, 22.6, 5.0, 1.8) + jug(22.0, 3.4, 22.6, 4.4, 1.6, '#h')
    return G.model({'d': OAK, 'w': OAK_LOG, 'p': PLANK, 'b': G.BRASS, 'i': IRON, 'h': CHINA, 'j': CLAY,
                    'e': SOOT}, els, particle=OAK)


def wardrobe(G):
    """A tall wardrobe with two panelled doors and a crown, and beside it a travelling trunk with a hat box and a
    folded blanket on it. Two cells wide; foot at y = -16."""
    els = tiled([1.0, F + 1.0, 0.4], [17.0, 20.0, 12.0], '#d')
    els += [B(0.6, F, 0.0, 17.4, F + 1.6, 12.6, '#w'), B(0.2, 20.0, 0.0, 17.8, 21.6, 13.0, '#w'),
            B(1.0, 21.6, 0.0, 17.0, 22.4, 12.0, '#w')]
    els += panel_front(1.8, F + 2.0, 16.2, 19.0, 12.0, '#p', '#w', 2)
    els += [B(8.7, F + 2.0, 12.0, 9.3, 19.0, 12.6, '#w')]
    # the trunk: a dome lid, iron straps, a lock
    els += [B(18.4, F, 1.6, 31.4, F + 8.0, 12.6, '#t'), B(18.6, F + 8.0, 2.0, 31.2, F + 10.0, 12.2, '#t'),
            B(19.4, F + 10.0, 3.0, 30.4, F + 11.0, 11.2, '#t')]
    for x in (20.6, 28.2):
        els += [B(x, F, 1.4, x + 1.2, F + 10.2, 12.8, '#i'), B(x, F + 10.0, 2.8, x + 1.2, F + 11.2, 11.4, '#i')]
    els += [B(24.0, F + 5.0, 12.6, 26.0, F + 8.0, 13.2, '#b')]
    els += [B(19.0, F + 11.0, 2.6, 27.0, F + 12.6, 10.0, '#q')]
    els += drum(26.0, 6.6, 3.4, F + 11.0, F + 16.0, '#h', '#m')
    return G.model({'d': DARK, 'w': TAR, 'p': PLANK, 't': LEATHER, 'i': IRON, 'b': G.BRASS,
                    'q': G.NS + 'in_quilt_blue', 'h': 'minecraft:block/cyan_terracotta', 'm': CHINA}, els, particle=DARK)


def kitchen(G):
    """The kitchen's wall: a work bench with a wash tub and a chopping board, a loaf, onions and a knife; a shelf
    over it with crocks and jars, a ladle and a pan on hooks, a string of herbs. Two cells wide; foot at y = -16."""
    els = tiled([1.0, F + 12.0, 1.0], [31.0, F + 13.6, 13.4], '#p')
    els += legs(1.6, 1.6, 30.4, 12.8, F, F + 12.0, 1.8, '#w')
    els += tiled([3.0, F + 2.0, 2.0], [29.0, F + 3.0, 12.0], '#p')                     # the low board
    els += drum(8.0, 7.0, 5.6, F + 13.6, F + 18.6, '#t', '#a')
    els += [B(3.4, F + 17.2, 6.6, 12.6, F + 18.2, 7.4, '#i')]
    els += [B(15.0, F + 13.6, 4.0, 23.0, F + 14.4, 11.0, '#o')] + loaf(19.0, 7.0, F + 14.4, -22.5)
    els += [B(24.0, F + 13.6, 8.0, 29.0, F + 14.0, 9.0, '#i'), B(24.0, F + 13.6, 7.6, 25.6, F + 14.4, 9.4, '#w')]
    for (x, z) in ((26.0, 4.0), (28.0, 5.0), (25.6, 5.6)):
        els += octo(B(x - 1.0, F + 13.6, z - 1.0, x + 1.0, F + 15.4, z + 1.0, '#n'), [x, F + 13.6, z])
    # under it: a crock, a sack, a basket of roots
    els += drum(6.0, 7.0, 3.6, F + 3.0, F + 9.0, '#j', '#e')
    els += [B(13.0, F + 3.0, 3.0, 20.0, F + 9.0, 10.0, '#s'), B(14.0, F + 9.0, 4.0, 19.0, F + 10.0, 9.0, '#s')]
    els += drum(25.0, 7.0, 3.8, F + 3.0, F + 7.0, '#k') + [B(22.4, F + 7.0, 4.4, 27.6, F + 8.0, 9.6, '#n')]
    # the wall shelf
    els += tiled([2.0, 8.0, 0.0], [30.0, 9.0, 6.0], '#p')
    els += [B(4.0, 4.0, 0.0, 5.0, 8.0, 5.0, '#w', r=R(-45, 'x', 4.5, 8.0, 0.0)),
            B(27.0, 4.0, 0.0, 28.0, 8.0, 5.0, '#w', r=R(-45, 'x', 27.5, 8.0, 0.0))]
    for (x, h, r, t) in ((6.0, 5.0, 2.0, '#j'), (11.0, 4.0, 1.8, '#h'), (16.0, 6.0, 2.2, '#j'), (21.0, 3.6, 1.6, '#g'),
                         (25.5, 4.4, 1.8, '#h')):
        els += drum(x, 3.0, r, 9.0, 9.0 + h, t, '#e' if t != '#g' else None)
    # a ladle and a pan on hooks under the shelf, herbs hanging
    els += [B(9.6, F + 22.0, 0.6, 10.4, 7.6, 1.4, '#i'), B(8.6, F + 20.0, 0.6, 11.4, F + 22.0, 2.6, '#i')]
    els += [B(18.6, 1.6, 0.8, 19.4, 7.6, 1.6, '#i')] + octo(B(15.6, F + 20.0, 0.6, 22.4, F + 26.8, 1.6, '#i'), [19.0, F + 23.4, 1.1], 'z')
    for x in (24.0, 26.0, 28.0):
        e = sprite_z(x - 1.6, F + 21.0, x + 1.6, 8.0, 1.6, '#v')
        e['faces']['south']['uv'] = [0, 0, 16, 16]
        els.append(e)
    return G.model({'p': PLANK, 'w': SPRUCE, 't': OAK_LOG, 'a': G.NS + 'trough_water', 'i': IRON, 'o': OAK,
                    'l': HAY_TOP, 'n': 'minecraft:block/yellow_terracotta', 'j': CLAY, 'e': SOOT, 's': G.NS + 'burlap',
                    'k': G.NS + 'wicker', 'v': 'minecraft:item/wheat', 'h': CHINA, 'g': 'minecraft:block/glass'},
                   els, particle=PLANK)


# ------------------------------------------------------------------------------------------- trade, inn and hall
def counter(G):
    """A shop's counter three cells long, free-standing (the keeper behind it, at -z): panelled front, a till, an
    open ledger, a brass scale with its weights, a bell to ring, a stack of paper."""
    els = tiled([-15.0, 0.0, 3.0], [31.0, 13.0, 12.0], '#d')
    els += tiled([-15.6, 13.0, 2.0], [31.6, 14.6, 13.6], '#w')
    els += [B(-15.4, 0.0, 2.6, 31.4, 1.2, 12.6, '#w')]
    els += panel_front(-14.0, 1.4, 30.0, 12.6, 12.0, '#p', '#w', 3)
    els += [B(-14.0, 6.0, 2.4, 30.0, 7.0, 3.0, '#w')]                             # the keeper's shelf under the top
    # the till: a box with a sloping lid, brass corners, a drawer
    els += [B(21.0, 14.6, 3.6, 29.0, 19.0, 10.0, '#t'), B(21.2, 19.0, 3.6, 28.8, 20.0, 8.0, '#t'),
            B(21.6, 15.6, 9.8, 28.4, 17.6, 10.6, '#b'), B(24.2, 16.2, 10.6, 25.8, 17.0, 11.2, '#b')]
    for x in (20.8, 28.4):
        els.append(B(x, 14.6, 3.4, x + 0.8, 20.2, 4.2, '#b'))
    els += open_book(5.0, 8.0, 14.6, 8.0, 6.0)
    # the scale: a post, a beam, two pans; weights beside
    els += [B(-9.0, 14.6, 6.0, -6.0, 15.4, 9.0, '#b'), B(-7.9, 15.4, 7.1, -7.1, 23.0, 7.9, '#b'),
            B(-13.0, 22.6, 7.1, -2.0, 23.4, 7.9, '#b')]
    for x in (-12.0, -3.0):
        els += [B(x - 0.15, 18.0, 7.35, x + 0.15, 22.6, 7.65, '#i')] + octo(B(x - 2.4, 17.6, 5.1, x + 2.4, 18.2, 9.9, '#b'), [x, 17.6, 7.5])
    for (x, h) in ((-1.0, 1.6), (0.8, 1.2), (2.4, 0.9)):
        els.append(B(x - 0.7, 14.6, 10.0, x + 0.7, 14.6 + h, 11.4, '#b'))
    els += octo(B(14.0, 14.6, 9.0, 17.0, 16.6, 12.0, '#b'), [15.5, 14.6, 10.5]) + [B(15.2, 16.6, 10.2, 15.8, 17.4, 10.8, '#b')]
    els += [B(10.0, 14.6, 2.6, 16.0, 16.0, 6.6, '#n', r=R(22.5, 'y', 13.0, 14.6, 4.6))]
    return G.model({'d': OAK, 'w': OAK_LOG, 'p': PLANK, 't': DARK, 'b': G.BRASS, 'i': IRON, 'k': LEATHER,
                    'n': G.NS + 'in_pages'}, els, particle=OAK)


def bar(G):
    """The taproom's bar: against the wall a rack of three great casks with their taps and a shelf of bottles,
    mugs and plates over them; the counter before it with tankards, a small cask and a cloth; the keeper's floor
    between. Three by three cells; foot at y = -16."""
    els = []
    # the rack: posts, cradles, three casks with their heads to the room
    for x in (-15.6, -0.8, 15.0, 30.2):
        els.append(B(x, F, -16.0, x + 1.6, 22.0, -5.0, '#w'))
    els += tiled([-16.0, F + 0.0, -15.0], [32.0, F + 1.4, -6.0], '#w')
    for x in (-8.0, 8.0, 24.0):
        els += lying_z(-15.6, -5.4, x, F + 7.4, 5.8, '#c', '#t')
        els += [B(x - 6.0, F + 1.4, -14.0, x + 6.0, F + 2.4, -12.0, '#w'), B(x - 6.0, F + 1.4, -9.0, x + 6.0, F + 2.4, -7.0, '#w')]
        els += [B(x - 0.6, F + 4.0, -5.4, x + 0.6, F + 5.2, -3.6, '#b'), B(x - 0.4, F + 2.8, -4.2, x + 0.4, F + 4.0, -3.6, '#b')]
    # the shelf over the casks: bottles, mugs, a jug; plates on the top board
    els += tiled([-16.0, F + 15.0, -16.0], [32.0, F + 16.2, -8.0], '#p')
    els += tiled([-16.0, F + 26.0, -16.0], [32.0, F + 27.2, -9.0], '#p')
    rng = random.Random(8806)
    x = -14.0
    while x < 26.0:
        kind = rng.choice('bbmmj')
        if kind == 'b':
            g = rng.choice(('#g', '#h', '#g'))
            els += drum(x + 1.0, -12.0, 1.3, F + 16.2, F + 20.6, g) + [B(x + 0.6, F + 20.6, -12.4, x + 1.4, F + 22.6, -11.6, g)]
            x += 3.0
        elif kind == 'm':
            els += mug(x + 1.4, -12.0, F + 16.2)
            x += 3.6
        else:
            els += jug(x + 2.0, -12.0, F + 16.2, 5.0, 1.8)
            x += 4.6
    for xx in (-12.0, -5.0, 2.0, 9.0, 16.0, 23.0):
        els += octo(B(xx - 2.6, F + 27.2, -14.6, xx + 2.6, F + 32.4, -14.0, '#k'), [xx, F + 29.8, -14.3], 'z')
    # the counter
    els += tiled([-15.0, F, 18.0], [31.0, F + 15.0, 28.0], '#d')
    els += tiled([-15.6, F + 15.0, 17.0], [31.6, F + 16.6, 29.6], '#w')
    els += [B(-15.4, F, 27.6, 31.4, F + 1.4, 28.8, '#w')]
    els += panel_front(-14.0, F + 1.6, 30.0, F + 14.0, 28.0, '#p', '#w', 3)
    els += [B(-15.0, F + 2.0, 29.0, 31.0, F + 3.0, 30.0, '#b')]                       # the foot rail
    for xx in (-9.0, -3.0, 13.0):
        els += mug(xx, 22.0 + (xx % 3), F + 16.6)
    els += cask(22.0, 22.0, 3.6, F + 16.6, 7.0, '#c', '#i', '#t') + [B(21.4, F + 19.0, 25.4, 22.6, F + 20.2, 27.0, '#b')]
    els += [B(1.0, F + 16.6, 19.0, 8.0, F + 17.0, 25.0, '#n', r=R(22.5, 'y', 4.5, F + 16.6, 22.0))]
    return G.model({'w': SPRUCE, 'p': PLANK, 'd': DARK, 'c': OAK, 't': BARREL, 'b': G.BRASS, 'i': IRON,
                    'g': 'minecraft:block/green_stained_glass', 'h': 'minecraft:block/brown_stained_glass',
                    'j': CLAY, 'k': CHINA, 'n': LINEN}, els, particle=DARK)


def round_table(G):
    """A round table on a pedestal with four stools round it (one in each cell beside its own): mugs, plates, a
    candle, a pair of dice."""
    els = octo(B(0.4, 11.8, 0.4, 15.6, 13.2, 15.6, '#p'), [8.0, 11.8, 8.0], grow=1.0)
    els += octo(B(1.0, 11.2, 1.0, 15.0, 11.8, 15.0, '#w'), [8.0, 11.2, 8.0], grow=1.0)
    els += drum(8.0, 8.0, 1.6, 1.0, 11.2, '#w')
    els += [B(2.0, 0.0, 7.0, 14.0, 1.4, 9.0, '#w'), B(7.0, 0.0, 2.0, 9.0, 1.4, 14.0, '#w')]
    for (cx, cz) in ((8.0, 24.0), (8.0, -8.0), (24.0, 8.0), (-8.0, 8.0)):
        els += stool(cx, cz)
    els += mug(5.0, 5.0, 13.2) + mug(11.6, 10.4, 13.2) + plate(10.0, 4.6, 13.2) + plate(5.0, 11.0, 13.2)
    c, centre = candle(8.0, 8.0, 13.2, 3.4)
    els += c
    els += [B(12.0, 13.2, 6.6, 13.2, 14.4, 7.8, '#h'), B(13.6, 13.2, 7.4, 14.8, 14.4, 8.6, '#h', r=R(22.5, 'y', 14.2, 13.2, 8.0))]
    return G.model({'p': OAK, 'w': OAK_LOG, 's': OAK, 'i': IRON, 'h': CHINA, 'b': G.BRASS, 'c': WAX, 'f': FLAME},
                   els, particle=OAK), [centre]


def long_table(G):
    """A long trestle table with a bench on each side (two cells long, three deep): plates, mugs, a jug, a loaf, a
    ham on its board, two candles."""
    els = tiled([0.6, 11.4, 1.6], [31.4, 13.0, 14.4], '#p')
    for x in (3.0, 27.0):
        els += [B(x, 0.0, 3.0, x + 2.0, 11.4, 5.0, '#w', r=R(22.5, 'x', x + 1.0, 0.0, 4.0)),
                B(x, 0.0, 11.0, x + 2.0, 11.4, 13.0, '#w', r=R(-22.5, 'x', x + 1.0, 0.0, 12.0)),
                B(x, 9.6, 3.0, x + 2.0, 11.4, 13.0, '#w')]
    els += [B(5.0, 5.0, 7.2, 27.0, 6.4, 8.8, '#w')]
    els += bench(1.0, 31.0, -8.0) + bench(1.0, 31.0, 24.0)
    for (x, z) in ((5.0, 4.6), (13.0, 11.4), (21.0, 4.6), (28.0, 11.4)):
        els += plate(x, z, 13.0)
    els += mug(9.0, 4.0, 13.0) + mug(17.0, 12.0, 13.0) + mug(25.0, 4.0, 13.0)
    els += jug(16.0, 6.0, 13.0, 6.0, 2.0)
    els += [B(19.0, 13.0, 8.0, 26.0, 13.6, 13.0, '#w')] + octo(B(20.0, 13.6, 8.6, 25.0, 16.6, 12.4, '#m'), [22.5, 13.6, 10.5], 'x')
    els += [B(25.0, 14.6, 10.0, 27.6, 15.4, 10.8, '#h')] + loaf(4.0, 11.0, 13.0, 22.5)
    centres = []
    for x in (10.0, 30.0):
        c, centre = candle(x, 8.0, 13.0, 4.0)
        els += c
        centres.append(centre)
    return G.model({'p': OAK, 'w': OAK_LOG, 'i': IRON, 'h': CHINA, 'j': CLAY, 'm': 'minecraft:block/red_terracotta',
                    'l': HAY_TOP, 'b': G.BRASS, 'c': WAX, 'f': FLAME}, els, particle=OAK), centres


# ---------------------------------------------------------------------------------------------------- the stores
def cargo(G):
    """Goods stored two high in a corner: two cases at the back with a third on them, sacks and a cask before
    them, a rope over the lot. Two by two cells; foot at y = -16."""
    els = crate(1.0, F, 1.0, 14.0, 14.0, 13.0) + crate(17.0, F, 1.0, 14.0, 15.6, 13.0)
    els += crate(3.0, F + 14.2, 1.6, 13.0, 13.0, 11.4, r=R(22.5, 'y', 9.5, F + 14.2, 7.3))
    els += crate(18.0, F + 15.8, 2.0, 12.0, 10.0, 10.0)
    els += [B(3.0, F + 26.8, 6.4, 16.0, F + 27.6, 7.4, '#r')]
    rng = random.Random(8809)
    for (x, z) in ((5.0, 21.0), (12.0, 22.0), (7.0, 27.0)):
        h = rng.uniform(7.0, 9.0)
        els += [B(x - 3.4, F, z - 3.0, x + 3.4, F + h, z + 3.0, '#s', r=R(rng.choice((0, 22.5, -22.5)), 'y', x, F, z)),
                B(x - 2.4, F + h, z - 2.0, x + 2.4, F + h + 1.6, z + 2.0, '#s', r=R(rng.choice((0, 22.5)), 'y', x, F, z))]
    els += cask(24.0, 24.0, 5.0, F, 13.0, '#p', '#i', '#t')
    return G.model({'p': PLANK, 'd': DARK, 's': G.NS + 'burlap', 'r': G.ROPE, 'i': IRON, 't': BARREL}, els,
                   particle=PLANK)


def barrel_rack(G):
    """A rack of four casks lying with their heads to the room, two up and two down, taps in the lower ones and a
    funnel on the top. Two cells wide, two high."""
    els = []
    for x in (0.6, 29.4):
        els += [B(x, 0.0, 1.0, x + 2.0, 29.0, 3.0, '#w'), B(x, 0.0, 12.0, x + 2.0, 29.0, 14.0, '#w'),
                B(x, 0.0, 3.0, x + 2.0, 1.6, 12.0, '#w'), B(x, 14.0, 3.0, x + 2.0, 15.4, 12.0, '#w'),
                B(x, 27.4, 3.0, x + 2.0, 29.0, 12.0, '#w')]
    for y in (1.6, 15.4):
        els += tiled([2.6, y, 3.0], [29.4, y + 1.2, 5.0], '#w') + tiled([2.6, y, 10.0], [29.4, y + 1.2, 12.0], '#w')
    for (y, tap) in ((8.6, True), (22.4, False)):
        for x in (9.0, 23.0):
            els += lying_z(0.8, 15.0, x, y, 6.0, '#c', '#t')
            for z in (3.0, 12.0):
                els += octo(B(x - 6.4, y - 6.4, z, x + 6.4, y + 6.4, z + 0.8, '#i'), [x, y, z + 0.4], 'z')
            if tap:
                els += [B(x - 0.6, y - 3.4, 15.0, x + 0.6, y - 2.2, 16.0, '#b'), B(x - 0.4, y - 4.6, 15.4, x + 0.4, y - 3.4, 16.0, '#b')]
    els += [B(5.0, 29.0, 4.0, 9.0, 30.0, 8.0, '#i'), B(6.4, 29.0, 5.4, 7.6, 31.0, 6.6, '#i')]
    return G.model({'w': SPRUCE, 'c': OAK, 't': BARREL, 'i': IRON, 'b': G.BRASS}, els, particle=OAK)


def hand_cart(G):
    """A hand cart on two wheels with its handles to the front, loaded with two sacks and a small case; a prop
    leg under its front. One cell wide, two long."""
    els = tiled([2.4, 7.0, 0.6], [13.6, 8.4, 20.0], '#p')
    for x in (1.6, 13.6):
        els += [B(x, 8.4, 0.6, x + 0.8, 12.4, 20.0, '#p')]
    els += [B(2.4, 8.4, 0.6, 13.6, 12.4, 1.4, '#p'), B(2.4, 4.4, 9.4, 13.6, 7.0, 11.6, '#w')]
    els += wheel(-0.2, 1.6, 6.0, 10.5, 6.0, '#w', '#i') + wheel(14.4, 16.2, 6.0, 10.5, 6.0, '#w', '#i')
    for x in (3.0, 11.8):
        els += [B(x, 7.4, 20.0, x + 1.2, 8.6, 31.0, '#w'), B(x, 0.0, 17.4, x + 1.2, 7.4, 18.6, '#w')]
    els += [B(3.0, 7.4, 29.4, 13.0, 8.6, 30.4, '#w'), B(4.2, 2.4, 17.6, 11.8, 3.4, 18.4, '#w')]
    els += [B(3.0, 8.4, 2.0, 9.0, 15.0, 9.0, '#s', r=R(22.5, 'y', 6.0, 8.4, 5.5)),
            B(7.0, 8.4, 9.6, 13.0, 14.0, 16.4, '#s'), B(7.6, 14.0, 10.4, 12.4, 15.0, 15.6, '#s')]
    els += crate(3.0, 8.4, 11.0, 4.0, 5.0, 7.0)
    return G.model({'p': PLANK, 'w': SPRUCE, 'i': IRON, 's': G.NS + 'burlap', 'd': DARK}, els, particle=PLANK)


# ------------------------------------------------------------------------------------------------------- work
def workbench(G):
    """A carpenter's bench against the wall: a thick top on four legs, a vice at its end, a plane, a mallet,
    chisels and shavings on it, a chest under it; a tool board on the wall over it with a saw, a square and the
    smaller tools. Two cells wide; foot at y = -16."""
    els = tiled([1.0, F + 12.0, 1.0], [31.0, F + 15.0, 13.4], '#t')
    els += legs(1.6, 1.6, 30.4, 12.8, F, F + 12.0, 2.2, '#w')
    els += [B(3.8, F + 3.0, 2.2, 28.2, F + 4.2, 3.4, '#w'), B(3.8, F + 3.0, 11.0, 28.2, F + 4.2, 12.2, '#w')]
    els += [B(26.0, F + 8.0, 13.4, 31.0, F + 15.0, 15.4, '#w'), B(28.0, F + 11.0, 15.4, 29.0, F + 12.0, 16.0, '#i'),
            B(25.0, F + 11.2, 15.6, 32.0, F + 11.8, 16.0, '#i')]
    els += crate(5.0, F, 4.0, 12.0, 8.0, 8.0)
    # on the top: a plane, a mallet, chisels, a board being worked, shavings
    els += [B(6.0, F + 15.0, 6.0, 12.0, F + 17.0, 9.0, '#d', r=R(22.5, 'y', 9.0, F + 15.0, 7.5)),
            B(8.6, F + 17.0, 6.8, 9.6, F + 18.6, 8.2, '#d', r=R(22.5, 'y', 9.0, F + 15.0, 7.5))]
    els += [B(15.0, F + 15.0, 9.0, 17.6, F + 17.6, 12.0, '#d'), B(17.6, F + 15.8, 10.0, 24.0, F + 16.8, 11.0, '#w')]
    for x in (19.0, 20.6, 22.2):
        els += [B(x, F + 15.0, 3.0, x + 0.8, F + 15.6, 6.4, '#i'), B(x - 0.1, F + 15.0, 6.4, x + 0.9, F + 15.9, 8.4, '#w')]
    els += tiled([2.0, F + 15.0, 10.6], [24.0, F + 15.8, 12.8], '#b')
    rng = random.Random(8812)
    for _ in range(6):
        x, z = rng.uniform(4.0, 28.0), rng.uniform(2.0, 12.0)
        els.append(B(round(x, 2), F + 15.0, round(z, 2), round(x + 1.4, 2), F + 15.6, round(z + 1.0, 2), '#b',
                     r=R(rng.choice((22.5, -22.5, 45)), 'y', round(x, 2), F + 15.0, round(z, 2))))
    # the tool board
    els += tiled([3.0, F + 20.0, 0.0], [29.0, F + 36.0, 0.8], '#p')
    els += [B(3.0, F + 26.0, 0.8, 15.0, F + 29.0, 1.0, '#i'), B(14.0, F + 25.4, 0.8, 18.0, F + 29.6, 1.6, '#d')]  # a saw
    els += [B(20.0, F + 22.0, 0.8, 21.0, F + 34.0, 1.4, '#i'), B(20.0, F + 22.0, 0.8, 26.0, F + 23.0, 1.4, '#i')]  # a square
    for (x, t) in ((6.0, '#x'), (10.0, '#y')):
        els.append(sprite_z(x - 3.0, F + 29.0, x + 3.0, F + 35.0, 1.0, t))
    return G.model({'t': OAK, 'w': OAK_LOG, 'd': DARK, 'i': IRON, 'p': PLANK, 'b': BIRCH,
                    'x': 'minecraft:item/iron_axe', 'y': 'minecraft:item/shears'}, els, particle=OAK)


def lumber(G):
    """Timber stored against a wall: boards and planks on three brackets, beams leaning at the end. Two cells wide;
    foot at y = -16."""
    els = []
    for x in (3.0, 15.0, 27.0):
        for y in (F + 4.0, F + 16.0, F + 28.0):
            els += [B(x, y, 0.0, x + 2.0, y + 1.6, 11.0, '#i')]
        els += [B(x, F, 0.0, x + 2.0, F + 36.0, 1.0, '#w')]
    rng = random.Random(8813)
    for y in (F + 5.6, F + 17.6, F + 29.6):
        z = 1.2
        for k in range(rng.choice((3, 4))):
            t = rng.choice(('#p', '#o', '#b'))
            x0 = round(rng.uniform(0.0, 3.0), 2)
            x1 = round(rng.uniform(26.0, 31.0), 2)
            h = rng.choice((1.4, 2.0, 2.6))
            els += tiled([x0, y, z], [x1, y + h, z + 2.4], t)
            z += 2.6
            if z > 9.0:
                break
    for (x, a) in ((26.0, -22.5), (29.0, -22.5)):
        els += [B(x, F, 8.0, x + 2.4, F + 24.0, 10.4, '#w', r=R(a, 'x', x + 1.2, F, 10.4))]
    return G.model({'i': IRON, 'w': SPRUCE, 'p': PLANK, 'o': OAK, 'b': BIRCH}, els, particle=PLANK)


def forge(G):
    """The smith's forge: a hearth of brick with its fire of coals (the magma's own glow), a hood over it on iron
    posts up to the ceiling, bellows at its end, a coal bucket and tongs before it. Two by two cells (the front
    row free to stand in); foot at y = -16."""
    els = tiled([1.0, F, 1.0], [31.0, F + 13.0, 15.0], '#k')
    els += tiled([0.6, F + 13.0, 0.6], [31.4, F + 14.6, 15.4], '#s')
    els += [B(5.0, F + 13.0, 3.0, 25.0, F + 14.0, 13.0, '#e', shade=False)]
    rng = random.Random(8830)
    coals = G._lumps(rng, 5.0, 25.0, 3.0, 13.0, F + 14.0, F + 17.0, 16, ('#e', '#m', '#c'), size=(1.6, 2.8))
    for e in coals:
        e['shade'] = False
    els += coals
    for x in (8.0, 21.0):
        e = face_box([x - 5.0, F + 14.4, 8.0], [x + 5.0, F + 22.0, 8.0], '#f')
        e['faces'] = {'north': {'texture': '#f', 'uv': [0, 4, 16, 16]}, 'south': {'texture': '#f', 'uv': [16, 4, 0, 16]}}
        e['shade'] = False
        els.append(e)
    # the hood: iron posts, a band, brick to the ceiling
    for x in (1.4, 28.6):
        els.append(B(x, F + 14.6, 12.6, x + 2.0, F + 26.0, 14.6, '#i'))
    els += tiled([0.6, F + 26.0, 0.0], [31.4, F + 28.0, 15.0], '#i')
    els += tiled([2.0, F + 28.0, 0.0], [30.0, 12.0 + 4.0, 13.0], '#k')
    els += tiled([5.0, 16.0, 0.0], [27.0, 32.0, 10.0], '#k')
    # the bellows at the end, on a frame; its pipe to the fire
    els += [B(27.0, F + 14.6, 2.0, 31.0, F + 16.0, 12.0, '#w'),
            B(27.4, F + 16.0, 3.0, 30.6, F + 19.0, 11.0, '#l', r=R(-22.5, 'x', 29.0, F + 16.0, 3.0)),
            B(28.0, F + 15.0, 1.0, 30.0, F + 16.6, 3.0, '#i'), B(25.0, F + 14.6, 1.6, 28.0, F + 15.6, 2.6, '#i')]
    # a coal bucket and tongs before it
    els += drum(5.0, 19.0, 3.0, F, F + 5.0, '#i', '#c')
    els += [B(11.0, F, 15.6, 11.8, F + 12.0, 16.4, '#i', r=R(22.5, 'z', 11.4, F, 16.0)),
            B(12.6, F, 15.6, 13.4, F + 12.0, 16.4, '#i', r=R(-22.5, 'z', 13.0, F, 16.0))]
    return G.model({'k': BRICK, 's': SMOOTH, 'e': G.NS + 'embers', 'm': 'minecraft:block/magma', 'c': 'minecraft:block/coal_block',
                    'f': FIRE, 'i': IRON, 'w': OAK_LOG, 'l': LEATHER}, els, particle=BRICK), [(16.0, F + 18.0, 8.0)]


def anvil(G):
    """An anvil on its stump with a hammer laid on it, and beside it the quench tub with tongs in the water. Two
    cells wide, free-standing."""
    els = drum(8.0, 8.0, 5.6, 0.0, 8.0, '#w', '#o')
    els += [B(3.6, 8.0, 4.4, 12.4, 10.0, 11.6, '#a'), B(5.4, 10.0, 6.0, 10.6, 13.0, 10.0, '#a'),
            B(2.0, 13.0, 5.0, 14.0, 16.4, 11.0, '#a'), B(14.0, 14.2, 6.4, 17.0, 16.4, 9.6, '#a'),
            B(17.0, 15.0, 7.2, 19.4, 16.2, 8.8, '#a')]
    e = B(2.0, 16.4, 5.0, 14.0, 16.5, 11.0, '#u')
    els.append(e)
    els += [B(4.0, 16.4, 7.0, 11.0, 17.4, 8.0, '#h', r=R(22.5, 'y', 7.5, 16.4, 7.5)),
            B(9.4, 16.4, 6.0, 11.8, 18.4, 9.0, '#i', r=R(22.5, 'y', 7.5, 16.4, 7.5))]
    els += cask(24.0, 8.0, 6.0, 0.0, 9.0, '#p', '#i', '#p')
    els += [B(18.8, 8.0, 2.8, 29.2, 8.4, 13.2, '#x', shade=False)]
    els += [B(25.6, 6.0, 7.0, 26.4, 16.0, 7.8, '#i', r=R(22.5, 'z', 26.0, 8.4, 7.4)),
            B(27.0, 6.0, 7.6, 27.8, 16.0, 8.4, '#i', r=R(22.5, 'z', 27.4, 8.4, 8.0))]
    return G.model({'w': OAK_LOG, 'o': 'minecraft:block/oak_log_top', 'a': ANVIL, 'u': 'minecraft:block/anvil_top',
                    'h': SPRUCE, 'i': IRON, 'p': PLANK, 'x': G.NS + 'trough_water'}, els, particle=ANVIL)


def smith_rack(G):
    """The smith's wall: a board with tongs, hammers and horseshoes on pegs, two finished blades, a bin of bar
    iron under it. Two cells wide; foot at y = -16."""
    els = tiled([1.0, F + 8.0, 0.0], [31.0, F + 34.0, 1.0], '#p')
    els += [B(0.6, F + 7.0, 0.0, 31.4, F + 8.6, 2.0, '#w'), B(0.6, F + 33.4, 0.0, 31.4, F + 35.0, 2.0, '#w')]
    for (x, a) in ((4.0, 22.5), (7.0, -22.5)):
        els += [B(x, F + 14.0, 1.0, x + 0.8, F + 30.0, 1.8, '#i', r=R(a, 'z', x + 0.4, F + 30.0, 1.4))]
    for x in (11.0, 15.0):
        els += [B(x, F + 15.0, 1.0, x + 0.9, F + 27.0, 1.9, '#h'), B(x - 1.6, F + 27.0, 0.8, x + 2.5, F + 29.4, 3.0, '#i')]
    for (x, y) in ((20.0, F + 26.0), (24.0, F + 26.0), (28.0, F + 26.0), (22.0, F + 18.0), (26.0, F + 18.0)):
        els += [B(x - 1.8, y, 1.0, x - 1.0, y + 3.4, 1.8, '#i'), B(x + 1.0, y, 1.0, x + 1.8, y + 3.4, 1.8, '#i'),
                B(x - 1.8, y + 3.4, 1.0, x + 1.8, y + 4.2, 1.8, '#i'), B(x - 0.3, y + 4.2, 0.8, x + 0.3, y + 5.0, 2.2, '#h')]
    els.append(sprite_z(17.0, F + 8.6, 25.0, F + 16.6, 1.2, '#s'))
    els.append(sprite_z(24.0, F + 8.6, 31.0, F + 15.6, 1.4, '#s'))
    els += drum(6.0, 8.0, 4.0, F, F + 7.0, '#p', '#d')
    for (x, z) in ((5.0, 7.0), (6.6, 9.0), (7.4, 7.0)):
        els.append(B(x, F + 5.0, z, x + 0.9, F + 15.0, z + 0.9, '#i', r=R(22.5, 'x', x, F + 5.0, z)))
    return G.model({'p': PLANK, 'w': SPRUCE, 'i': IRON, 'h': OAK_LOG, 'd': SOOT, 's': 'minecraft:item/iron_sword'},
                   els, particle=PLANK)


# -------------------------------------------------------------------------------------------- clerks and books
def clerk_desk(G):
    """A clerk's desk with two pedestals of drawers (on the clerk's side, -z), an open ledger, an inkwell with its
    quill, a stack of papers, a candle; the clerk's chair behind it. Two cells wide, two deep (the chair's row is
    free to stand in)."""
    els = tiled([0.6, 12.0, 0.6], [31.4, 13.6, 14.4], '#t')
    for x in (1.2, 21.8):
        els += tiled([x, 0.0, 1.2], [x + 9.0, 12.0, 13.8], '#d')
        for y in (1.4, 5.0, 8.6):
            els += [B(x + 0.8, y, 0.8, x + 8.2, y + 2.8, 1.2, '#p'), B(x + 3.8, y + 1.0, 0.4, x + 5.2, y + 1.8, 0.8, '#b')]
    els += [B(10.2, 6.0, 12.8, 21.8, 12.0, 13.6, '#d'), B(10.2, 0.0, 12.8, 21.8, 0.8, 13.6, '#d')]
    els += open_book(12.0, 6.6, 13.6, 9.0, 6.4, tilt_x=-22.5)
    els += drum(22.0, 4.0, 1.4, 13.6, 15.6, '#k') + [sprite_x(1.0, 14.0, 7.0, 21.0, 22.4, '#q')]
    els += [B(25.0, 13.6, 6.0, 30.0, 15.4, 12.0, '#n', r=R(-22.5, 'y', 27.5, 13.6, 9.0)),
            B(4.0, 13.6, 8.0, 9.0, 14.0, 13.0, '#n', r=R(22.5, 'y', 6.5, 13.6, 10.5))]
    c, centre = candle(28.0, 3.0, 13.6, 3.6)
    els += c
    els += chair(8.0, -8.0, 'n', tex='#w', seat='#l')
    return G.model({'t': DARK, 'd': DARK, 'p': PLANK, 'b': G.BRASS, 'k': SOOT, 'q': 'minecraft:item/feather',
                    'n': G.NS + 'in_pages', 'e': CHINA, 'w': TAR, 'l': RED_LEATHER, 'c': WAX, 'f': FLAME},
                   els, particle=DARK), [centre]


def cabinet(G):
    """A records cabinet: closed cupboards below, pigeonholes over them with rolled papers and bundles, a crown.
    Two cells wide; foot at y = -16."""
    els = tiled([1.0, F, 0.4], [31.0, F + 12.0, 11.6], '#d')
    els += panel_front(1.6, F + 0.6, 30.4, F + 11.4, 11.6, '#p', '#w', 2)
    els += [B(0.6, F + 12.0, 0.0, 31.4, F + 13.4, 12.4, '#w')]
    els += tiled([1.0, F + 13.4, 0.0], [31.0, 24.0, 1.0], '#k')
    els += [B(1.0, F + 13.4, 0.0, 2.4, 24.0, 9.0, '#w'), B(29.6, F + 13.4, 0.0, 31.0, 24.0, 9.0, '#w')]
    for x in (8.8, 15.4, 22.2):
        els.append(B(x, F + 13.4, 1.0, x + 1.0, 24.0, 9.0, '#w'))
    for y in (F + 22.0, 14.0):
        els += tiled([2.4, y, 1.0], [29.6, y + 1.0, 9.0], '#w')
    els += [B(0.2, 24.0, 0.0, 31.8, 25.6, 10.0, '#w'), B(1.0, 25.6, 0.0, 31.0, 26.0, 8.6, '#w')]
    rng = random.Random(8816)
    for y in (F + 13.4, F + 23.0, 15.0):
        for (x0, x1) in ((2.4, 8.8), (9.8, 15.4), (16.4, 22.2), (23.2, 29.6)):
            kind = rng.choice('rrbs')
            if kind == 'r':                                                   # rolls, their ends out
                for k in range(rng.choice((2, 3))):
                    cx = x0 + 1.6 + k * 1.9
                    if cx + 1.0 > x1:
                        break
                    cy = y + 1.2 + (k % 2) * 1.6
                    els += lying_z(2.0, 9.4, cx, cy, 0.9, '#n', '#e')
            elif kind == 'b':                                                 # a bundle tied with tape
                els += [B(x0 + 0.6, y, 2.0, x1 - 0.6, y + 3.4, 8.6, '#n'), B((x0 + x1) / 2 - 0.4, y, 1.9, (x0 + x1) / 2 + 0.4, y + 3.5, 8.7, '#r')]
            else:                                                             # ledgers standing
                for k in range(3):
                    xx = x0 + 0.6 + k * 1.8
                    els += [B(xx, y, 2.0, xx + 1.6, y + 5.6, 8.4, ('#a', '#c', '#l')[k])]
    return G.model({'d': DARK, 'p': PLANK, 'w': TAR, 'k': SOOT, 'n': G.NS + 'in_pages', 'e': CHINA, 'r': RED_LEATHER,
                    'i': G.BRASS, 'a': LEATHER, 'c': 'minecraft:block/blue_terracotta', 'l': RED_LEATHER},
                   els, particle=DARK)


def bookcase(G):
    """A bookcase up to the ceiling: two bays of five shelves, full of books (a few leaning, a few lying), a crown.
    Two cells wide, three high; foot at y = -16."""
    els = []
    for x in (0.4, 15.2, 30.0):
        els += tiled([x, F, 0.0], [x + 1.6, 31.0, 10.6], '#w')
    els += tiled([2.0, F, 0.0], [30.0, 31.0, 0.8], '#k')
    els += tiled([0.0, 30.4, 0.0], [32.0, 32.0, 11.4], '#w')
    shelves = [F + 1.0 + 9.0 * k for k in range(5)]
    rng = random.Random(8817)
    for y in shelves:
        els += tiled([2.0, y - 1.0, 0.0], [30.0, y, 10.4], '#w')
        for (x0, x1) in ((2.0, 15.2), (16.8, 30.0)):
            gap = rng.random() < 0.45
            a = x0 + (rng.uniform(2.0, 4.0) if gap else 0.2)
            h = rng.choice((6.4, 7.0, 7.6))
            e = face_box([round(a, 2), y, 1.4], [x1 - 0.2, y + h, 9.4], '#e')
            u = round(rng.uniform(0.0, 16.0 - min(16.0, x1 - 0.2 - a)), 2)
            e['faces']['south'] = {'texture': '#s', 'uv': [u, 1, round(u + min(16.0, x1 - 0.2 - a), 2), 15]}
            els.append(e)
            if gap:                                                            # one leaning into the gap
                els += [B(x0 + 0.4, y, 2.0, x0 + 1.8, y + 7.0, 9.0, rng.choice(('#a', '#c', '#l')),
                          r=R(-22.5, 'z', x0 + 1.8, y, 5.5))]
    for (x, y) in ((4.0, shelves[4] + 7.0), (19.0, shelves[1] + 7.6)):
        els += book(x, 2.0, x + 6.0, 9.0, y, 1.4, '#l') + book(x + 0.5, 2.4, x + 5.5, 8.6, y + 1.4, 1.2, '#c')
    return G.model({'w': DARK, 'k': TAR, 'e': G.NS + 'in_pages', 's': G.NS + 'in_spines', 'a': LEATHER,
                    'c': 'minecraft:block/blue_terracotta', 'l': RED_LEATHER}, els, particle=DARK)


def study_table(G):
    """A reading table with four chairs: open books, a stack of others, a rolled map, an inkwell, a candlestick.
    Two cells wide, three deep."""
    els = tiled([0.6, 12.0, 1.0], [31.4, 13.4, 15.0], '#t')
    els += legs(1.6, 2.0, 30.4, 14.0, 0.0, 12.0, 1.8, '#w')
    els += [B(3.4, 10.4, 2.6, 28.6, 12.0, 3.4, '#w'), B(3.4, 10.4, 12.6, 28.6, 12.0, 13.4, '#w')]
    for (cx, cz, back) in ((8.0, -8.0, 'n'), (24.0, -8.0, 'n'), (8.0, 24.0, 's'), (24.0, 24.0, 's')):
        els += chair(cx, cz, back, tex='#w', seat='#u')
    els += open_book(8.0, 4.6, 13.4, 7.6, 5.4) + open_book(24.0, 11.4, 13.4, 7.6, 5.4)
    els += book(14.0, 9.0, 19.0, 14.0, 13.4, 1.6, '#l') + book(14.4, 9.4, 18.6, 13.6, 15.0, 1.4, '#c', 22.5)
    els += lying(20.0, 29.0, 14.4, 4.0, 1.0, '#n', '#e')
    els += drum(4.0, 11.0, 1.3, 13.4, 15.0, '#k') + [sprite_x(9.0, 14.4, 14.0, 20.0, 4.4, '#q')]
    c, centre = candle(16.0, 4.0, 13.4, 4.4)
    els += c
    return G.model({'t': OAK, 'w': OAK_LOG, 'u': 'minecraft:block/green_terracotta', 'k': SOOT, 'n': G.NS + 'in_pages',
                    'e': CHINA, 'l': RED_LEATHER, 'c': 'minecraft:block/blue_terracotta', 'q': 'minecraft:item/feather',
                    'b': G.BRASS, 'f': FLAME}, els, particle=OAK), [centre]


def strongbox(G):
    """A strongbox bound in iron with a domed lid and a great lock, a money bag and a heap of coin beside it."""
    els = [B(1.6, 0.0, 2.4, 13.0, 7.6, 12.6, '#d'), B(1.8, 7.6, 2.8, 12.8, 9.2, 12.2, '#d'),
           B(2.4, 9.2, 3.8, 12.2, 10.2, 11.2, '#d')]
    for x in (2.4, 6.6, 10.8):
        els += [B(x, -0.01, 2.2, x + 1.2, 9.4, 12.8, '#i'), B(x, 9.2, 3.6, x + 1.2, 10.4, 11.4, '#i')]
    els += [B(1.4, 0.0, 2.2, 13.2, 1.0, 12.8, '#i'), B(6.0, 3.6, 12.6, 8.8, 7.0, 13.4, '#i'), B(7.0, 4.4, 13.4, 7.8, 5.6, 13.7, '#b')]
    els += [B(13.4, 0.0, 9.6, 16.0, 3.6, 12.6, '#s'), B(13.9, 3.6, 10.2, 15.5, 4.6, 12.0, '#s'),
            B(14.3, 4.6, 10.7, 15.1, 5.2, 11.5, '#r')]
    rng = random.Random(8819)
    coins = G._lumps(rng, 9.0, 15.0, 12.6, 15.8, 0.0, 1.6, 8, ('#g', '#g', '#b'), size=(1.0, 1.6))
    els += coins
    return G.model({'d': DARK, 'i': IRON, 'b': G.BRASS, 's': G.NS + 'burlap', 'r': G.ROPE, 'g': GOLD}, els,
                   particle=DARK)


def lectern(G):
    """A reading desk on a turned post: a great book open on its slope, a candle on an arm beside it."""
    els = octo(B(2.0, 0.0, 2.0, 14.0, 1.6, 14.0, '#w'), [8.0, 0.0, 8.0]) + drum(8.0, 8.0, 2.0, 1.6, 15.0, '#w')
    els += [B(5.0, 4.0, 6.0, 11.0, 6.0, 10.0, '#w')]
    top = [B(1.0, 15.0, 2.0, 15.0, 16.6, 14.0, '#t'), B(1.0, 16.6, 12.6, 15.0, 17.6, 14.0, '#t')]
    top += open_book(8.0, 7.6, 16.6, 11.0, 8.0)
    els += tilt(top, R(-22.5, 'x', 8.0, 15.0, 8.0))
    els += [B(9.6, 10.0, 7.4, 14.4, 10.8, 8.6, '#i')]
    c, centre = candle(13.4, 8.0, 10.8, 3.2)
    els += c
    return G.model({'w': OAK_LOG, 't': DARK, 'k': RED_LEATHER, 'n': G.NS + 'in_pages', 'i': IRON, 'b': G.BRASS,
                    'c': WAX, 'f': FLAME}, els, particle=OAK_LOG), [centre]


# ------------------------------------------------------------------------------------------------- the animals
def stall(G):
    """A horse's stall: a manger along the wall with a hay rack over it, a plank partition at its side, straw on
    the floor (one walks over it) and a bucket. Two by two cells."""
    els = tiled([1.0, 8.0, 1.0], [31.0, 9.0, 10.0], '#p')
    els += tiled([1.0, 9.0, 9.0], [31.0, 14.0, 10.0], '#p') + [B(1.0, 9.0, 1.0, 31.0, 14.0, 1.6, '#p')]
    els += [B(1.6, 0.0, 7.6, 3.6, 8.0, 9.6, '#w'), B(28.4, 0.0, 7.6, 30.4, 8.0, 9.6, '#w')]
    els += tiled([1.6, 9.0, 2.0], [30.4, 11.4, 9.0], '#h')
    for x in range(3, 31, 3):
        els.append(B(x, 16.0, 0.6, x + 0.8, 26.0, 1.4, '#w', r=R(22.5, 'x', x + 0.4, 16.0, 1.0)))
    els += [B(1.0, 15.4, 0.0, 31.0, 16.4, 2.0, '#w'), B(1.0, 25.0, 3.6, 31.0, 26.0, 5.0, '#w')]
    els += tiled([2.0, 17.0, 0.4], [30.0, 22.0, 3.0], '#h')
    els += tiled([0.0, 0.0, 0.0], [2.0, 22.0, 15.0], '#p') + [B(-0.4, 0.0, 14.4, 2.4, 24.0, 16.0, '#w'),
                                                               B(-0.4, 22.0, 0.0, 2.4, 23.6, 15.0, '#w')]
    els += tiled([2.0, 0.0, 10.4], [31.6, 0.4, 31.6], '#s')
    els += drum(27.0, 27.0, 2.4, 0.4, 4.8, '#p', '#x') + [B(24.6, 4.6, 26.6, 29.4, 5.2, 27.4, '#i')]
    return G.model({'p': PLANK, 'w': SPRUCE, 'h': HAY, 's': G.NS + 'straw', 'i': IRON, 'x': G.NS + 'trough_water'},
                   els, particle=PLANK)


def tack(G):
    """The tack wall: two saddles on their trees, a bridle and a coil of rope on pegs, a blanket over a rail, a
    rack of brushes. Two cells wide."""
    els = tiled([1.0, 4.0, 0.0], [31.0, 30.0, 0.8], '#p')
    els += [B(0.6, 3.4, 0.0, 31.4, 5.0, 1.6, '#w'), B(0.6, 29.0, 0.0, 31.4, 30.6, 1.6, '#w')]
    for x in (8.0, 24.0):
        els += [B(x - 1.0, 12.0, 0.8, x + 1.0, 14.0, 10.0, '#w'), B(x - 1.0, 9.0, 0.8, x + 1.0, 12.0, 2.0, '#w')]
        s = [B(x - 4.6, 14.0, 2.0, x + 4.6, 16.0, 10.0, '#l'), B(x - 3.4, 16.0, 7.8, x + 3.4, 19.0, 10.0, '#l'),
             B(x - 3.0, 16.0, 1.6, x + 3.0, 18.0, 3.4, '#l'), B(x - 5.2, 8.0, 3.0, x - 4.4, 15.6, 9.0, '#l'),
             B(x + 4.4, 8.0, 3.0, x + 5.2, 15.6, 9.0, '#l'), B(x - 5.8, 4.6, 5.0, x - 4.6, 6.0, 7.0, '#i'),
             B(x + 4.6, 4.6, 5.0, x + 5.8, 6.0, 7.0, '#i'), B(x - 5.4, 6.0, 5.8, x - 5.0, 8.0, 6.2, '#r'),
             B(x + 5.0, 6.0, 5.8, x + 5.4, 8.0, 6.2, '#r'), B(x - 4.0, 13.4, 2.4, x + 4.0, 14.0, 9.6, '#c')]
        els += s
    for x in (4.0, 16.0, 28.0):
        els.append(B(x - 0.5, 25.0, 0.8, x + 0.5, 26.0, 2.6, '#w'))
    els.append(sprite_z(0.0, 17.0, 8.0, 25.4, 1.2, '#k'))
    els += octo(B(12.4, 19.6, 1.0, 19.6, 26.8, 2.4, '#r'), [16.0, 23.2, 1.7], 'z')
    els.append(sprite_z(24.0, 17.0, 32.0, 25.4, 1.2, '#k'))
    return G.model({'p': PLANK, 'w': SPRUCE, 'l': LEATHER, 'i': IRON, 'r': G.ROPE, 'c': 'minecraft:block/red_wool',
                    'k': 'minecraft:item/lead'}, els, particle=PLANK)


def hay(G):
    """Bales of hay stacked in a corner, two high, a few askew, loose hay round their feet. Two by two cells."""
    els = []
    rng = random.Random(8823)
    for (x, z, y, a) in ((1.0, 1.0, 0.0, 0), (16.6, 1.2, 0.0, 0), (1.2, 16.4, 0.0, 0), (16.8, 16.2, 0.0, 22.5),
                         (2.0, 2.0, 14.0, 0), (16.0, 3.0, 14.0, -22.5)):
        e = face_box([x, y, z], [x + 14.0, y + 13.6, z + 14.0], '#h', {'up': ('#t', None), 'down': ('#t', None)})
        band = [B(x + 3.6, y - 0.05, z - 0.1, x + 4.4, y + 13.7, z + 14.1, '#r'),
                B(x + 9.6, y - 0.05, z - 0.1, x + 10.4, y + 13.7, z + 14.1, '#r')]
        part = [e] + band
        if a:
            tilt(part, R(a, 'y', x + 7.0, y, z + 7.0))
        els += part
    loose = G._lumps(rng, 0.0, 32.0, 28.0, 32.0, 0.0, 1.8, 6, ('#h',), size=(1.6, 3.0))
    els += loose
    return G.model({'h': HAY, 't': HAY_TOP, 'r': G.ROPE}, els, particle=HAY)


# ------------------------------------------------------------------------------------------- water and smoke
def boat(G):
    """A small boat on two trestles, keel up for its tar (a hull of planks, its stem and stern posts, a pair of
    oars on the floor beside it). One cell wide, three long."""
    els = []
    for z in (-9.0, 25.0):
        els += [B(1.0, 0.0, z - 1.0, 3.0, 8.0, z + 1.0, '#w', r=R(-22.5, 'z', 2.0, 8.0, z)),
                B(13.0, 0.0, z - 1.0, 15.0, 8.0, z + 1.0, '#w', r=R(22.5, 'z', 14.0, 8.0, z)),
                B(0.6, 8.0, z - 1.2, 15.4, 9.4, z + 1.2, '#w')]
    hull = tiled([2.4, 9.4, -12.0], [13.6, 10.6, 28.0], '#p')
    for (x, a) in ((1.2, 22.5), (13.6, -22.5)):
        hull += tiled([x, 10.0, -12.0], [x + 1.2, 16.0, 28.0], '#p', rot=R(a, 'z', x + 0.6, 10.0, 8.0))
    hull += [B(3.0, 10.6, -15.6, 13.0, 15.0, -12.0, '#p', r=R(22.5, 'x', 8.0, 10.6, -12.0)),
             B(3.0, 10.6, 28.0, 13.0, 15.0, 31.6, '#p', r=R(-22.5, 'x', 8.0, 10.6, 28.0)),
             B(7.2, 9.0, -15.0, 8.8, 17.0, 31.0, '#t')]
    els += hull
    els += [B(-0.6, 0.0, -6.0, 0.6, 1.2, 22.0, '#o', r=R(22.5, 'y', 0.0, 0.0, 8.0))]
    return G.model({'w': SPRUCE, 'p': PLANK, 't': TAR, 'o': OAK_LOG}, els, particle=PLANK)


def smoke_rack(G):
    """A smoking rack against the wall: poles with fish hung head down over a tray of embers (their glow, no
    flame). Two cells wide; foot at y = -16."""
    els = [B(1.0, F, 4.0, 3.0, 24.0, 6.0, '#w'), B(29.0, F, 4.0, 31.0, 24.0, 6.0, '#w')]
    rows = (F + 26.0, F + 37.0)
    for y in rows:
        els += [B(1.0, y, 4.4, 31.0, y + 1.2, 5.6, '#w')]
    els += [B(1.0, 24.0, 4.0, 31.0, 25.4, 6.0, '#w')]
    rng = random.Random(8825)
    for y in rows:
        x = 4.0
        while x < 28.0:
            t = rng.choice(('#c', '#s'))
            e = sprite_z(x - 2.6, y - 9.0, x + 2.6, y - 0.2, 5.0 + rng.uniform(-0.4, 0.4), t)
            e['rotation'] = R(rng.choice((45, -45)), 'z', x, y - 4.6, 5.0)
            els.append(e)
            x += rng.uniform(4.6, 5.6)
    els += tiled([3.0, F, 2.0], [29.0, F + 2.4, 12.0], '#i')
    tray = G._lumps(rng, 4.0, 28.0, 3.0, 11.0, F + 2.4, F + 4.0, 12, ('#e', '#e', '#a'), size=(1.6, 2.6))
    for e in tray:
        e['shade'] = False
    els += tray
    return G.model({'w': SPRUCE, 'c': 'minecraft:item/cod', 's': 'minecraft:item/salmon', 'i': IRON,
                    'e': G.NS + 'embers', 'a': G.NS + 'ash'}, els, particle=SPRUCE), [(16.0, F + 5.0, 7.0)]


def nets(G):
    """The fisher's wall: a net hung from pegs with its corks along the top, a coil of line, a creel and a pair of
    oars leaning. Two cells wide; foot at y = -16."""
    els = []
    for x in (2.0, 16.0, 30.0):
        els.append(B(x - 0.6, 22.0, 0.0, x + 0.6, 23.2, 3.0, '#w'))
    for (x0, x1, z, a) in ((1.0, 16.0, 1.6, 0), (15.0, 31.0, 2.2, 0)):
        e = face_box([x0, F + 6.0, z], [x1, 22.0, z], '#n')
        e['faces'] = {'south': {'texture': '#n', 'uv': [0, 0, 16, 16]}, 'north': {'texture': '#n', 'uv': [16, 0, 0, 16]}}
        els.append(e)
    for x in range(2, 31, 4):
        els += octo(B(x - 1.0, 20.0, 1.4, x + 1.0, 22.0, 3.0, '#k'), [float(x), 21.0, 2.2], 'z')
    els += ring('y', 24.0, 8.0, 4.4, 2.4, F, F + 2.4, '#r')
    els += drum(8.0, 8.0, 4.4, F, F + 7.0, '#b') + [B(4.6, F + 7.0, 7.4, 11.4, F + 8.0, 8.6, '#w')]
    for (x, a) in ((26.0, 22.5), (29.0, 22.5)):
        els += [B(x, F, 9.0, x + 1.2, F + 30.0, 10.2, '#o', r=R(-a, 'x', x + 0.6, F, 10.2)),
                B(x - 0.8, F, 8.0, x + 2.0, F + 8.0, 10.4, '#o', r=R(-a, 'x', x + 0.6, F, 10.2))]
    return G.model({'w': SPRUCE, 'n': G.NS + 'fish_net', 'k': CLAY_O, 'r': G.ROPE, 'b': G.NS + 'wicker',
                    'o': OAK_LOG}, els, particle=SPRUCE)


# ----------------------------------------------------------------------------------------- play, mill, watch
def card_table(G):
    """A card table under green baize with four chairs: a game laid out, stacks of counters, coin, a candle. Two
    cells wide, three deep."""
    els = tiled([0.6, 12.0, 1.0], [31.4, 13.0, 15.0], '#w')
    els += tiled([1.4, 13.0, 1.8], [30.6, 13.4, 14.2], '#g')
    els += legs(1.6, 2.0, 30.4, 14.0, 0.0, 12.0, 1.8, '#w')
    for (cx, cz, back) in ((8.0, -8.0, 'n'), (24.0, -8.0, 'n'), (8.0, 24.0, 's'), (24.0, 24.0, 's')):
        els += chair(cx, cz, back, tex='#w', seat='#u')
    rng = random.Random(8831)
    for (x, z) in ((6.0, 4.0), (10.0, 11.0), (21.0, 4.6), (26.0, 11.0), (16.0, 8.0), (14.0, 6.0)):
        els.append(B(x - 1.2, 13.4, z - 1.7, x + 1.2, 13.6, z + 1.7, '#c', r=R(rng.choice((0, 22.5, -22.5, 45)), 'y', x, 13.4, z)))
    for (x, z, t, n) in ((4.0, 10.0, '#r', 4), (27.0, 4.0, '#b', 3), (18.4, 11.6, '#k', 2)):
        for k in range(n):
            els += octo(B(x - 1.1, 13.4 + k * 0.6, z - 1.1, x + 1.1, 13.4 + (k + 1) * 0.6, z + 1.1, t), [x, 13.4, z])
    coins = G._lumps(rng, 10.0, 14.0, 2.0, 5.0, 13.4, 14.4, 5, ('#o',), size=(0.9, 1.4))
    els += coins
    c, centre = candle(28.0, 13.0, 13.4, 3.4)
    els += c
    return G.model({'w': DARK, 'g': BAIZE, 'u': RED_LEATHER, 'c': G.NS + 'in_pages', 'r': 'minecraft:block/red_terracotta',
                    'b': 'minecraft:block/blue_terracotta', 'k': CHINA, 'o': GOLD, 'f': FLAME}, els, particle=DARK), [centre]


def flour(G):
    """The miller's sacks: flour in sacks two high, one open with its scoop, a bin with a lid. Two by two cells."""
    els = []
    rng = random.Random(8832)
    for (x, z, y) in ((1.0, 1.0, 0.0), (9.0, 1.4, 0.0), (17.0, 1.0, 0.0), (24.0, 1.6, 0.0), (3.0, 2.0, 12.0),
                      (11.0, 2.4, 12.0), (19.0, 2.0, 12.0)):
        a = rng.choice((0, 22.5, -22.5))
        part = [B(x, y, z, x + 7.0, y + 11.0, z + 11.0, '#s'), B(x + 1.0, y + 11.0, z + 1.4, x + 6.0, y + 12.4, z + 9.6, '#s'),
                B(x + 2.6, y + 12.4, z + 4.0, x + 4.4, y + 13.4, z + 6.4, '#r')]
        if a:
            tilt(part, R(a, 'y', x + 3.5, y, z + 5.5))
        els += part
    els += [B(3.0, 0.0, 18.0, 13.0, 9.0, 28.0, '#s'), B(3.6, 9.0, 18.6, 12.4, 9.6, 27.4, '#f'),
            B(9.0, 9.6, 20.0, 12.0, 10.4, 22.0, '#w'), B(12.0, 9.8, 20.6, 15.0, 10.4, 21.4, '#w')]
    els += [B(18.0, 0.0, 18.0, 30.0, 10.0, 30.0, '#p'), B(17.6, 10.0, 17.6, 30.4, 11.0, 30.4, '#w'),
            B(22.6, 11.0, 23.0, 25.4, 12.0, 25.0, '#w')]
    return G.model({'s': G.NS + 'burlap', 'r': G.ROPE, 'f': 'minecraft:block/white_concrete_powder', 'w': OAK_LOG,
                    'p': PLANK}, els, particle=G.NS + 'burlap')


def arms(G):
    """The Watch's weapon rack: pikes upright in a rack, two swords and a helmet on pegs, a pair of shields
    leaning under them. Two cells wide; foot at y = -16."""
    els = [B(1.0, F, 1.0, 31.0, F + 2.0, 8.0, '#w'), B(1.0, F + 14.0, 1.0, 31.0, F + 15.4, 6.0, '#w'),
           B(1.0, F + 30.0, 0.0, 31.0, F + 31.4, 3.0, '#w')]
    for x in (1.0, 29.4):
        els.append(B(x, F, 0.0, x + 1.6, F + 32.0, 3.0, '#w'))
    for x in (4.0, 7.0, 10.0, 13.0):
        els += [B(x, F + 2.0, 3.0, x + 1.0, F + 33.0, 4.0, '#o'), B(x - 0.4, F + 33.0, 3.0, x + 1.4, F + 34.0, 4.0, '#i'),
                B(x - 0.2, F + 34.0, 3.2, x + 1.2, F + 37.0, 3.8, '#s'), B(x + 0.2, F + 37.0, 3.3, x + 0.8, F + 38.0, 3.7, '#s')]
    for (x, t) in ((19.0, '#x'), (25.0, '#x')):
        els.append(sprite_z(x - 4.0, F + 16.0, x + 4.0, F + 26.0, 1.0, t))
    els.append(sprite_z(17.0, F + 26.0, 23.0, F + 32.0, 1.0, '#h'))
    for (x, a) in ((20.0, 22.5), (26.0, 22.5)):
        part = octo(B(x - 4.6, F + 1.0, 5.0, x + 4.6, F + 10.2, 6.0, '#p'), [x, F + 5.6, 5.5], 'z')
        part += [B(x - 1.2, F + 4.4, 6.0, x + 1.2, F + 6.8, 6.8, '#i')]
        els += tilt(part, R(-a, 'x', x, F + 1.0, 6.0))
    return G.model({'w': SPRUCE, 'o': OAK_LOG, 'i': IRON, 's': 'minecraft:block/iron_block', 'x': 'minecraft:item/iron_sword',
                    'h': 'minecraft:item/iron_helmet', 'p': PLANK}, els, particle=SPRUCE)


def bunk(G):
    """Two bunks one over the other along the wall, straw ticks and grey blankets, a ladder at the foot, a kit bag
    under. Two cells long; foot at y = -16."""
    els = []
    for (x, z) in ((0.4, 0.4), (29.6, 0.4), (0.4, 12.6), (29.6, 12.6)):
        els += tiled([x, F, z], [x + 2.0, F + 34.0, z + 2.0], '#w')
    for y in (F + 4.0, F + 20.0):
        els += tiled([2.4, y, 1.0], [29.6, y + 1.4, 14.0], '#p')
        els += tiled([2.6, y + 1.4, 1.4], [29.4, y + 3.4, 13.6], '#s')
        els += tiled([9.0, y + 3.4, 1.2], [29.6, y + 4.2, 13.8], '#b')
        els += [B(3.0, y + 3.4, 3.0, 8.4, y + 5.0, 11.0, '#k'),
                B(2.4, y + 2.0, 13.6, 29.6, y + 4.4, 14.6, '#w')]
    for y in (F + 8.0, F + 13.0, F + 18.0, F + 23.0, F + 28.0):
        els.append(B(30.0, y, 14.6, 31.6, y + 0.8, 15.8, '#w'))
    els += [B(8.0, F, 3.0, 16.0, F + 3.6, 11.0, '#k'), B(16.0, F + 0.8, 6.0, 17.4, F + 2.8, 8.0, '#r')]
    return G.model({'w': SPRUCE, 'p': PLANK, 's': G.NS + 'straw', 'b': 'minecraft:block/gray_wool',
                    'k': G.NS + 'burlap', 'r': G.ROPE}, els, particle=SPRUCE)


def chandelier(G):
    """A wrought ring of iron with six candles, hung from the ceiling on three chains: it hangs in its cell."""
    els = ring('y', 8.0, 8.0, 6.4, 5.4, 4.0, 5.2, '#i')
    els += [B(7.2, 2.0, 7.2, 8.8, 6.0, 8.8, '#i'), B(7.6, 6.0, 7.6, 8.4, 15.0, 8.4, '#i'),
            B(6.8, 15.0, 6.8, 9.2, 16.0, 9.2, '#i')]
    els += [B(1.6, 4.4, 7.6, 14.4, 4.8, 8.4, '#i'), B(7.6, 4.4, 1.6, 8.4, 4.8, 14.4, '#i')]
    for a in range(3):
        t = math.radians(a * 120.0 + 30.0)
        x, z = 8.0 + 5.6 * math.cos(t), 8.0 + 5.6 * math.sin(t)
        els.append(B(round(x - 0.2, 2), 5.2, round(z - 0.2, 2), round(x + 0.2, 2), 15.0, round(z + 0.2, 2), '#i'))
    centres = []
    for a in range(6):
        t = math.radians(a * 60.0)
        x, z = round(8.0 + 5.9 * math.cos(t), 2), round(8.0 + 5.9 * math.sin(t), 2)
        els += octo(B(x - 1.1, 5.2, z - 1.1, x + 1.1, 5.8, z + 1.1, '#b'), [x, 5.2, z])
        els.append(B(x - 0.6, 5.8, z - 0.6, x + 0.6, 9.0, z + 0.6, '#c'))
        els.append(flame(x, 9.0, z, 0.9))
    return G.model({'i': IRON, 'b': G.BRASS, 'c': WAX, 'f': FLAME}, els, particle=IRON), [(8.0, 8.0, 8.0)]


def wares(G):
    """A shop's shelves against the wall: the goods of its trade (#a on the middle shelf, #b and #d on the top
    one: pictures of the things themselves; #c in bulk on the low shelf and in the bins below). The trade's
    model only names its textures. Two cells wide; foot at y = -16."""
    els = []
    for x in (0.6, 15.2, 29.8):
        els += tiled([x, F, 0.0], [x + 1.6, 22.0, 11.0], '#w')
    els += tiled([2.2, F + 9.0, 0.0], [29.8, 22.0, 0.8], '#p')
    els += [B(0.0, 22.0, 0.0, 32.0, 23.6, 12.0, '#w'), B(0.6, 20.6, 10.0, 31.4, 22.0, 11.6, '#w')]
    for y in (F + 10.0, F + 21.0, F + 31.0):
        els += tiled([2.2, y - 1.0, 0.0], [29.8, y, 10.6], '#w')
        els += [B(2.2, y - 0.6, 10.6, 29.8, y + 0.8, 11.2, '#w')]
    # the bins at the floor, heaped with the bulk
    for (x0, x1) in ((2.4, 14.8), (17.2, 29.6)):
        els += [B(x0, F, 2.0, x1, F + 7.0, 11.4, '#o'), B(x0 + 0.6, F + 7.0, 2.6, x1 - 0.6, F + 7.6, 10.8, '#c')]
    # the low shelf: the bulk, a few blocks of it
    rng = random.Random(8850)
    x = 3.0
    while x < 28.0:
        w = rng.uniform(4.0, 6.0)
        if 14.4 < x + w < 18.0 or 14.4 < x < 17.2:
            x = 17.4
            continue
        h = rng.uniform(4.0, 6.6)
        els.append(face_box([round(x, 2), F + 10.0, 2.0], [round(x + w, 2), round(F + 10.0 + h, 2), 9.4], '#c'))
        x += w + rng.uniform(0.4, 1.2)
    # the pictures: four on the middle shelf, three and one on the top, big enough to read across the room
    for k, (x0, z) in enumerate(((1.8, 7.0), (7.6, 5.0), (16.4, 7.0), (22.2, 5.0))):
        els.append(sprite_z(x0, F + 20.6, x0 + 8.4, F + 29.0, z, '#a'))
    for k, (x0, z, t) in enumerate(((2.4, 5.0, '#b'), (8.4, 7.0, '#d'), (17.0, 5.0, '#b'), (23.0, 7.0, '#b'))):
        els.append(sprite_z(x0, F + 31.0, x0 + 6.8, F + 37.8, z, t))
    return G.model({'w': OAK_LOG, 'p': PLANK, 'o': OAK, 'a': TRADES['baker'][0], 'b': TRADES['baker'][1],
                    'c': TRADES['baker'][2], 'd': TRADES['baker'][3]}, els, particle=OAK)


# ------------------------------------------------------------------------------------- signs and city boards
LET_W, LET_H = 80, 38                                          # the lettering's texels on its 80 px sheet


def skill_board(G):
    """A city finger board pointing to +x: the island's finger board (planks with a pointed end, an iron collar at
    the post), its face lettered on both sides, the place over what is done there (each side reads from its own
    side). The base model; a child per place swaps the lettering. The board sits at y 0..8 of its model like the
    others; decor lifts it to its height on the post."""
    face = box([9.0, 0.0, 7.3], [26.0, 8.0, 8.7], '#b')
    for f in ('north', 'south'):
        face['faces'][f] = {'texture': '#t', 'uv': [0.0, 0.0, 16.0, round(16.0 * LET_H / LET_W, 3)]}
    tip = box([23.2, 1.2, 7.45], [28.8, 6.8, 8.55], '#b', rot={'angle': 45, 'axis': 'z', 'origin': [26.0, 4.0, 8.0]})
    collar = box([8.4, 0.6, 7.0], [9.6, 7.4, 9.0], '#i')
    return G.model({'b': G.NS + 'board', 't': G.NS + 'in_board_lullvane', 'i': IRON}, [face, tip, collar],
                   particle=G.NS + 'board')


def paint_boards(G):
    """The city boards' lettering: cream capitals for the place, gold for what is done there, cut into dark oak
    with a shadow, a darker rim; on the upper LET_H rows of an 80 px sheet."""
    top = (LET_H - 16) // 2
    for i, (key, lines) in enumerate(SKILL_BOARDS.items()):
        cells = _lettering(lines, LET_W, LET_H)

        def fn(x, y, cells=cells):
            if y >= LET_H:
                return None
            if (x, y) in cells:
                return (240, 224, 176) if y < top + 8 else (246, 190, 74)
            if (x - 1, y - 1) in cells:
                return (52, 34, 20)
            if x in (0, 1, LET_W - 2, LET_W - 1) or y in (0, 1, LET_H - 2, LET_H - 1):
                return (74, 50, 30)
            c = (122, 86, 52) if (y // 6) % 2 == 0 else (112, 78, 47)
            if (x * 7 + y * 3) % 17 == 0:
                c = (96, 66, 40)
            return c
        G._paint('in_board_' + key, CODES['board_skill_' + key], 3, fn, size=LET_W)


# ---------------------------------------------------------------------------------------------------------- build
def build(G):
    """(built models, their light centres, base models). Called by gen_world_props.main()."""
    paint(G)
    built, lights = {}, {}
    base_bed, bed_lights = bed_base(G)
    for q in QUILTS:
        built['in_bed_' + q] = G.child(base_bed['elements'], G.NS + 'in_bed', {'q': G.NS + 'in_quilt_' + q})
        lights['in_bed_' + q] = bed_lights
    for name, fn in (('in_hearth', hearth), ('in_table', table), ('in_round_table', round_table),
                     ('in_long_table', long_table), ('in_clerk_desk', clerk_desk), ('in_study_table', study_table),
                     ('in_lectern', lectern), ('in_forge', forge), ('in_smoke_rack', smoke_rack),
                     ('in_card_table', card_table), ('in_chandelier', chandelier)):
        m, centres = fn(G)
        built[name] = m
        lights[name] = centres
    built.update({
        'in_dresser': dresser(G), 'in_wardrobe': wardrobe(G), 'in_kitchen': kitchen(G), 'in_counter': counter(G),
        'in_bar': bar(G), 'in_cargo': cargo(G), 'in_barrel_rack': barrel_rack(G), 'in_hand_cart': hand_cart(G),
        'in_workbench': workbench(G), 'in_lumber': lumber(G), 'in_cabinet': cabinet(G), 'in_bookcase': bookcase(G),
        'in_strongbox': strongbox(G), 'in_stall': stall(G), 'in_tack': tack(G), 'in_hay': hay(G), 'in_boat': boat(G),
        'in_nets': nets(G), 'in_anvil': anvil(G), 'in_smith_rack': smith_rack(G), 'in_flour': flour(G),
        'in_arms': arms(G), 'in_bunk': bunk(G),
    })
    base_wares = wares(G)
    for t, (a, b, c, d) in TRADES.items():
        built['in_wares_' + t] = G.child(base_wares['elements'], G.NS + 'in_wares', {'a': a, 'b': b, 'c': c, 'd': d})
    sign = shop_sign(G)
    for k, icon in SIGNS.items():
        built['sign_' + k] = G.child(sign['elements'], G.NS + 'shop_sign', {'icon': icon})
    paint_boards(G)
    base_board = skill_board(G)
    for k in SKILL_BOARDS:
        built['board_skill_' + k] = G.child(base_board['elements'], G.NS + 'in_skill_board',
                                            {'t': G.NS + 'in_board_' + k})
    for name in lights:
        lights[name] = [[round(v, 2) for v in c] for c in lights[name]]
    bases = {'in_bed': base_bed, 'in_wares': base_wares, 'in_skill_board': base_board}
    for name, m in list(built.items()) + list(bases.items()):
        if 'elements' in m:                                    # the variants are only their base's textures
            hide(m, None if name in HANGING else (F if name in TALL or name == 'in_wares' else 0.0))
    return built, lights, bases
