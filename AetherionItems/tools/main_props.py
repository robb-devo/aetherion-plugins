"""The main island's family of world props (2026-12-16), for the rebuilt mmo-r main island
(AetherionHub/tools/mainisle): Lullvane's own street lamps, the Watch's braziers, benches, desks and tables, shop
signs, banners and crests, finger boards for the island's places, wagons, the mine's, the sawyers' and the camp's
gear, and the few things of the Crypt. gen_world_props.py builds them with the rest (codes from 8600 on
minecraft:turtle_scute) and checks them with the same rules; this file only holds their shapes and textures.

Model space as in gen_world_props.py: 16 px = 1 block, every coordinate inside -16..32, element rotations only by
-45/-22.5/0/22.5/45. A prop faces +z. Tall props have their foot at y = -16 (FOOT), low ones at y = 0. Things on a
wall have the wall behind them at z = 0.

Robb, 2026-12-16: furniture and objects are never built from blocks, always props; many and clean, but not so many
that anything lags. So a prop here is one model for one thing (a set table is one model, not a table and six
things on it), almost all of them static.
"""
import math
import random

from gen_hub_props import box, face_box, tiled

OAK = 'minecraft:block/stripped_oak_log'
OAK_PLANK = 'minecraft:block/oak_planks'
SPRUCE = 'minecraft:block/stripped_spruce_log'
PLANK = 'minecraft:block/spruce_planks'
DARK = 'minecraft:block/dark_oak_planks'
TAR = 'minecraft:block/stripped_dark_oak_log'
LOG = 'minecraft:block/spruce_log'
LOG_TOP = 'minecraft:block/spruce_log_top'
OAK_LOG = 'minecraft:block/oak_log'
OAK_TOP = 'minecraft:block/oak_log_top'
IRON = 'minecraft:block/polished_blackstone'
STEEL = 'minecraft:block/iron_block'
STONE = 'minecraft:block/stone_bricks'
SMOOTH = 'minecraft:block/smooth_stone'
ANDESITE = 'minecraft:block/polished_andesite'
COBBLE = 'minecraft:block/cobblestone'
MOSSY = 'minecraft:block/mossy_cobblestone'
TUFF = 'minecraft:block/tuff'
COAL = 'minecraft:block/coal_block'
BONE = 'minecraft:block/bone_block_side'
HAY = 'minecraft:block/hay_block_side'
HAY_TOP = 'minecraft:block/hay_block_top'
LEATHER = 'minecraft:block/brown_terracotta'
RED = 'minecraft:block/red_wool'
CREAM = 'minecraft:block/calcite'
MUD = 'minecraft:block/packed_mud'
HONEY = 'minecraft:block/honey_block_side'
CRYSTAL = 'minecraft:block/amethyst_block'
RAW_IRON = 'minecraft:block/raw_iron_block'
RAW_COPPER = 'minecraft:block/raw_copper_block'

# ------------------------------------------------------------------------------------------------------- codes
SIGNS = {
    # the trade on a shop's hanging sign: the picture on its board (a vanilla item icon)
    'ladle': 'minecraft:item/golden_shovel', 'harbour': 'minecraft:item/compass_16', 'gull': 'minecraft:item/feather',
    'mine': 'minecraft:item/iron_pickaxe', 'shift': 'minecraft:item/bell', 'weigh': 'minecraft:item/iron_ingot',
    'assay': 'minecraft:item/glass_bottle', 'survey': 'minecraft:item/map', 'barn': 'minecraft:item/wheat',
    'pets': 'minecraft:item/bone', 'mill': 'minecraft:item/bread', 'sawmill': 'minecraft:item/iron_axe',
    'timber': 'minecraft:item/stick', 'lodge': 'minecraft:item/bow', 'toll': 'minecraft:item/gold_nugget',
    'mead': 'minecraft:item/honey_bottle',
}
BOARDS = {
    # a finger board's destination on the main island: its picture
    'lullvane': 'minecraft:item/bell', 'anker': 'minecraft:item/oak_boat', 'southridge': 'minecraft:item/iron_pickaxe',
    'borderlands': 'minecraft:item/iron_sword', 'skyreach': 'minecraft:item/snowball',
    'clucksworth': 'minecraft:item/egg', 'tarn': 'minecraft:item/water_bucket',
    'leap_miner': 'minecraft:item/golden_pickaxe', 'leap_farmer': 'minecraft:item/golden_hoe',
    'leap_angler': 'minecraft:item/fishing_rod', 'leap_forager': 'minecraft:item/golden_axe',
    'gullrest': 'minecraft:item/cod', 'whisperwood': 'minecraft:block/spruce_sapling',
    'cape': 'minecraft:item/spyglass', 'glade': 'minecraft:block/fern', 'mere': 'minecraft:block/lily_pad',
    'bloomfield': 'minecraft:block/poppy', 'eastwood': 'minecraft:block/oak_sapling',
    'greenwell': 'minecraft:item/bucket', 'sedge': 'minecraft:item/kelp', 'colosseum': 'minecraft:item/iron_helmet',
    'mill': 'minecraft:item/bread',
}
CLOTHS = ('town', 'watch', 'king', 'mining', 'farming', 'fishing', 'forage', 'arena')
TRADES = {
    # the town's trades: more hanging signs (their codes follow the family's first batch, so nothing moves)
    'baker': 'minecraft:item/bread', 'tailor': 'minecraft:item/shears', 'cobbler': 'minecraft:item/iron_boots',
    'apothecary': 'minecraft:item/experience_bottle', 'books': 'minecraft:item/book',
    'chandler': 'minecraft:item/candle', 'butcher': 'minecraft:item/porkchop',
    'armourer': 'minecraft:item/iron_chestplate', 'jeweller': 'minecraft:item/emerald',
    'saddler': 'minecraft:item/saddle', 'potter': 'minecraft:item/flower_pot', 'clock': 'minecraft:item/clock_00',
}
AWNINGS = {'red': (150, 44, 38), 'green': (58, 104, 62), 'blue': (44, 74, 128), 'ochre': (196, 146, 54)}
TABLES = ('plain', 'work', 'fish', 'map', 'assay', 'honey', 'hook', 'sort')

# The names the island wears: (lines, style). Stone tablets are let into walls and parapets; the boards hang on chains
# under the Leaps' gates. Cut in capitals, in the language of the world.
NAMES = {
    'leap_miner': (("MINER'S", 'LEAP'), 'board'),
    'leap_farmer': (("FARMER'S", 'LEAP'), 'board'),
    'leap_angler': (("ANGLER'S", 'LEAP'), 'board'),
    'leap_forager': (("FORAGER'S", 'LEAP'), 'board'),
    'bridge_bellwater': (('BELLWATER', 'BRIDGE'), 'stone'),
    'bridge_sawyer': (("SAWYER'S", 'BRIDGE'), 'stone'),
    'bridge_millrace': (('MILLRACE', 'BRIDGE'), 'stone'),
    'bridge_eastbrook': (('EASTBROOK', 'FOOTBRIDGE'), 'plank'),
    'bridge_tarn': (('TARN', 'BRIDGE'), 'plank'),
    'bridge_miller': (("MILLER'S", 'BRIDGE'), 'plank'),
    'watch': (('THE WATCH', 'PROVES', 'ITS OWN'), 'stone'),
    'high_bell': (('THE HIGH', 'BELL'), 'stone'),
}

_GLYPHS = {
    'A': '01110 10001 10001 11111 10001 10001 10001', 'B': '11110 10001 10001 11110 10001 10001 11110',
    'C': '01110 10001 10000 10000 10000 10001 01110', 'D': '11110 10001 10001 10001 10001 10001 11110',
    'E': '11111 10000 10000 11110 10000 10000 11111', 'F': '11111 10000 10000 11110 10000 10000 10000',
    'G': '01110 10001 10000 10111 10001 10001 01110', 'H': '10001 10001 10001 11111 10001 10001 10001',
    'I': '111 010 010 010 010 010 111', 'J': '00111 00010 00010 00010 00010 10010 01100',
    'K': '10001 10010 10100 11000 10100 10010 10001', 'L': '10000 10000 10000 10000 10000 10000 11111',
    'M': '10001 11011 10101 10101 10001 10001 10001', 'N': '10001 11001 10101 10011 10001 10001 10001',
    'O': '01110 10001 10001 10001 10001 10001 01110', 'P': '11110 10001 10001 11110 10000 10000 10000',
    'Q': '01110 10001 10001 10001 10101 10010 01101', 'R': '11110 10001 10001 11110 10100 10010 10001',
    'S': '01111 10000 10000 01110 00001 00001 11110', 'T': '11111 00100 00100 00100 00100 00100 00100',
    'U': '10001 10001 10001 10001 10001 10001 01110', 'V': '10001 10001 10001 10001 10001 01010 00100',
    'W': '10001 10001 10001 10101 10101 11011 10001', 'X': '10001 10001 01010 00100 01010 10001 10001',
    'Y': '10001 10001 01010 00100 00100 00100 00100', 'Z': '11111 00001 00010 00100 01000 10000 11111',
    "'": '1 1 0 0 0 0 0', ' ': '00 00 00 00 00 00 00',
}


def _lettering(lines, width=64, height=32):
    """The texels of a few lines of capitals, centred on a field width x height: a set of (x, y)."""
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


_NAMES = (
    # lamps and fires
    ['town_lamp', 'town_lamp_wall', 'town_lamp_hang', 'brazier', 'cold_fire', 'dead_lamp', 'lamp_stump', 'candles']
    # the town's furniture
    + ['town_bench', 'stone_bench', 'notice_board', 'odds_board', 'desk', 'crystal_desk']
    + ['table_' + t for t in TABLES]
    + ['easel', 'paint_box', 'plaque', 'gable_hoist', 'statue_warden', 'finial', 'proctor_seat']
    + ['sign_' + s for s in SIGNS]
    # cloth and arms
    + ['banner_' + c for c in CLOTHS] + ['pennant_town', 'pennant_arena', 'banner_pole_watch', 'banner_pole_torn']
    + ['crest_watch', 'crest_king', 'crest_arena', 'wall_shield_red', 'wall_shield_blue', 'wall_shield_green']
    + ['board_' + b for b in BOARDS]
    # work, yard and camp
    + ['well', 'wagon', 'wagon_timber', 'wagon_hay', 'barrels', 'cargo', 'tally_post', 'stakes', 'barricade', 'lances',
       'dummy', 'ore_heap', 'coal_heap', 'dung_heap', 'sawdust_heap', 'wood_pile', 'kennel', 'coop', 'bird_house',
       'bird_cage', 'bird_bath', 'nest', 'pet_perch', 'sphere_rack', 'roll_stand', 'winch', 'scale', 'theodolite',
       'kibble', 'saw_frame', 'log_carriage', 'pit_saw', 'log_crane', 'cant_hook', 'chopping_block', 'grindstone',
       'antlers', 'millstone', 'bedroll', 'tarp', 'bunks', 'field_forge', 'road_tools', 'book_stack', 'toll_box',
       'toll_bar', 'hitch_rail', 'shield_heap', 'bucket', 'bones', 'troll_bones', 'tomb_effigy', 'offering_bowl',
       'baskets', 'pack']
    # hoists and the saw pit; the names cut in stone and painted on boards
    + ['hoist_hook', 'sling_load', 'long_saw'] + ['name_' + n for n in NAMES]
    # the life of the streets: trades' signs, awnings, lines of pennants and of washing, green in tubs, stores
    + ['sign_' + t for t in TRADES] + ['awning_' + a for a in AWNINGS]
    + ['bunting', 'laundry', 'flower_trough', 'tub_bush', 'tub_tree', 'pots', 'banner_pole_town', 'cask', 'case',
       'rope_coil']
    # the harbour's boats and work, the market stalls' wares (2026-12-17; codes 8781..8799 are the harbour's)
    + ['boat_moored', 'boat_beached', 'boat_trestles', 'lighter', 'fire_pit', 'net_poles', 'sail_spread',
       'cooper_work', 'rope_jack', 'rope_stake', 'wares_bread', 'wares_brine', 'wares_tack', 'ale_table', 'oar_rack']
)
CODES = {name: 8600 + i for i, name in enumerate(_NAMES)}
FOOT = {'town_lamp': -16, 'dead_lamp': -16, 'statue_warden': -16, 'banner_pole_watch': -16, 'banner_pole_torn': -16,
        'tarp': -16, 'log_crane': -16, 'banner_pole_town': -16, 'net_poles': -16, 'oar_rack': -16}
SEAT_TOP = 8.6


# ----------------------------------------------------------------------------------------------------- helpers
def B(x0, y0, z0, x1, y1, z1, tex, r=None, uv=None, shade=True):
    return box([x0, y0, z0], [x1, y1, z1], tex, rot=r, uv=uv, shade=shade)


def R(angle, axis, x, y, z):
    return {'angle': angle, 'axis': axis, 'origin': [x, y, z]}


_T = math.tan(math.radians(22.5))
_FACE_UV = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}
_POS = ('east', 'up', 'south')
_NEG = ('west', 'down', 'north')


def _crop(uv, along_u, f0, f1):
    u0, v0, u1, v1 = uv
    if along_u:
        return [round(u0 + (u1 - u0) * f0, 3), v0, round(u0 + (u1 - u0) * f1, 3), v1]
    return [u0, round(v0 + (v1 - v0) * f0, 3), u1, round(v0 + (v1 - v0) * f1, 3)]


def octo(e, origin, axis='y', grow=1.08):
    """A square piece becomes a true octagon round `axis`: four slabs, two of them turned by 45 degrees, whose ends
    are the eight sides. Its flats lie `grow` times the square's half width from the middle. Each side shows the
    next strip of the square's side picture, the two ends show one picture between them (the slabs' ends step in by
    a hair, so no two of them share a plane). A piece that is no square round `origin` is only doubled, turned."""
    f, t = e['from'], e['to']
    ax = 'xyz'.index(axis)
    pi, qi = [i for i in range(3) if i != ax]
    cp, cq = (f[pi] + t[pi]) / 2.0, (f[qi] + t[qi]) / 2.0
    rp, rq = (t[pi] - f[pi]) / 2.0, (t[qi] - f[qi]) / 2.0
    if 'rotation' in e or abs(rp - rq) > 0.06 or abs(cp - origin[pi]) > 0.06 or abs(cq - origin[qi]) > 0.06:
        c = dict(e, faces={k: dict(v) for k, v in e['faces'].items()})
        c['rotation'] = {'angle': 45, 'axis': axis, 'origin': list(origin)}
        return [e, c]
    a = rp * grow
    h = a * _T
    eps = min(0.05, (t[ax] - f[ax]) / 12.0)
    centre = [0.0, 0.0, 0.0]
    centre[pi], centre[qi], centre[ax] = cp, cq, (f[ax] + t[ax]) / 2.0
    share = grow * _T
    out = []
    for k, (hp, hq, turned) in enumerate(((a, h, False), (h, a, False), (a, h, True), (h, a, True))):
        frm, to = [0.0] * 3, [0.0] * 3
        frm[pi], to[pi] = cp - hp, cp + hp
        frm[qi], to[qi] = cq - hq, cq + hq
        frm[ax], to[ax] = f[ax] + k * eps, t[ax] - k * eps
        n, tang = (pi, qi) if hp > hq else (qi, pi)
        faces = {}
        for j, name in enumerate((_POS[n], _NEG[n])):
            src = e['faces'][name]
            side = (0, 2, 1, 3)[k] + 4 * j
            f0 = (side * share) % (1.0 - share)
            faces[name] = dict(src, uv=_crop(src['uv'], _FACE_UV[name][0] == tang, f0, f0 + share))
        for name in (_POS[ax], _NEG[ax]):
            src = e['faces'][name]
            uv = list(src['uv'])
            for along_u, i in ((True, _FACE_UV[name][0]), (False, _FACE_UV[name][1])):
                c0 = (cp if i == pi else cq) - a
                span = uv[2] - uv[0] if along_u else uv[3] - uv[1]
                lo, hi = (frm[i] - c0) / (2.0 * a), (to[i] - c0) / (2.0 * a)
                base = uv[0] if along_u else uv[1]
                if along_u:
                    uv[0], uv[2] = round(base + span * lo, 3), round(base + span * hi, 3)
                else:
                    uv[1], uv[3] = round(base + span * lo, 3), round(base + span * hi, 3)
            faces[name] = dict(src, uv=uv)
        el = {'from': [round(v, 3) for v in frm], 'to': [round(v, 3) for v in to], 'faces': faces}
        if turned:
            el['rotation'] = {'angle': 45, 'axis': axis, 'origin': [round(v, 3) for v in centre]}
        if 'shade' in e:
            el['shade'] = e['shade']
        out.append(el)
    return out


def ring(axis, cp, cq, a_out, a_in, lo, hi, tex, top=None):
    """An eight-sided ring round `axis` (a well's wall, a wheel's rim): eight pieces between the flats `a_in` and
    `a_out` from the middle (cp, cq in the two other axes, in x-y-z order), from lo to hi along the axis."""
    ax = 'xyz'.index(axis)
    pi, qi = [i for i in range(3) if i != ax]
    h = a_out * _T
    centre = [0.0, 0.0, 0.0]
    centre[pi], centre[qi], centre[ax] = cp, cq, (lo + hi) / 2.0
    over = {_POS[ax]: (top, None), _NEG[ax]: (top, None)} if top else None
    out = []
    for turned in (False, True):
        eps = 0.05 if turned else 0.0
        for (p0, p1, q0, q1) in ((cp + a_in, cp + a_out, cq - h, cq + h), (cp - a_out, cp - a_in, cq - h, cq + h),
                                 (cp - h, cp + h, cq + a_in, cq + a_out), (cp - h, cp + h, cq - a_out, cq - a_in)):
            frm, to = [0.0] * 3, [0.0] * 3
            frm[pi], to[pi], frm[qi], to[qi] = p0, p1, q0, q1
            frm[ax], to[ax] = lo + eps, hi - eps
            rot = {'angle': 45, 'axis': axis, 'origin': [round(v, 3) for v in centre]} if turned else None
            out.append(face_box([round(v, 3) for v in frm], [round(v, 3) for v in to], tex, over, rot=rot))
    return out


def drum(x, z, r, y0, y1, tex, top=None):
    """A drum standing upright (eight sides), its ends another texture where given."""
    over = {'up': (top, [0, 0, 16, 16]), 'down': (top, [0, 0, 16, 16])} if top else None
    return octo(face_box([x - r, y0, z - r], [x + r, y1, z + r], tex, over), [x, y0, z])


def lying(x0, x1, y, z, r, tex, end):
    """A log or a cask lying along x: eight sides, its ends another texture."""
    over = {'east': (end, [0, 0, 16, 16]), 'west': (end, [0, 0, 16, 16])}
    return octo(face_box([x0, y - r, z - r], [x1, y + r, z + r], tex, over), [x0, y, z], 'x')


def lying_z(z0, z1, x, y, r, tex, end):
    """The same along z."""
    over = {'south': (end, [0, 0, 16, 16]), 'north': (end, [0, 0, 16, 16])}
    return octo(face_box([x - r, y - r, z0], [x + r, y + r, z1], tex, over), [x, y, z0], 'z')


def wheel(x0, x1, y, z, r, tex='#w', hub='#i'):
    """A cart wheel on an axle along x: a felloe of eight pieces, eight spokes, an iron nave. A small one is a
    plain disc."""
    if r < 3.6:
        return octo(B(x0, y - r, z - r, x1, y + r, z + r, tex), [x0, y, z], 'x', grow=1.0) + [
            B(x0 - 0.3, y - 0.9, z - 0.9, x1 + 0.3, y + 0.9, z + 0.9, hub)]
    fel = max(1.1, r * 0.2)
    els = ring('x', y, z, r, r - fel, x0, x1, tex)
    mid = (x0 + x1) / 2.0
    for turned in (False, True):
        rot = R(45, 'x', mid, y, z) if turned else None
        els += [B(x0 + 0.35, y - r + 0.5, z - 0.55, x1 - 0.35, y + r - 0.5, z + 0.55, tex, r=rot),
                B(x0 + 0.35, y - 0.55, z - r + 0.5, x1 - 0.35, y + 0.55, z + r - 0.5, tex, r=rot)]
    els.append(B(x0 - 0.4, y - 1.3, z - 1.3, x1 + 0.4, y + 1.3, z + 1.3, hub))
    return els


def cask(x, z, r, y0, h, stave='#p', hoop='#i', head='#t'):
    """A cask standing: staves, two hoops, its head."""
    els = drum(x, z, r, y0, y0 + h, stave, head)
    for y in (y0 + h * 0.16, y0 + h * 0.74):
        els += octo(B(x - r - 0.3, y, z - r - 0.3, x + r + 0.3, y + h * 0.09, z + r + 0.3, hoop), [x, y, z])
    return els


def crate(x0, y0, z0, sx, sy, sz, plank='#p', frame='#d', r=None):
    """A packing case: boards, a frame at every upright edge and round the top."""
    x1, y1, z1 = x0 + sx, y0 + sy, z0 + sz
    els = [B(x0, y0, z0, x1, y1, z1, plank)]
    for (x, z) in ((x0 - 0.3, z0 - 0.3), (x1 - 0.9, z0 - 0.3), (x0 - 0.3, z1 - 0.9), (x1 - 0.9, z1 - 0.9)):
        els.append(B(x, y0, z, x + 1.2, y1 + 0.2, z + 1.2, frame))
    els += [B(x0 - 0.3, y1 - 1.0, z0 - 0.3, x1 + 0.3, y1 + 0.2, z0 + 0.9, frame),
            B(x0 - 0.3, y1 - 1.0, z1 - 0.9, x1 + 0.3, y1 + 0.2, z1 + 0.3, frame)]
    if r:
        tilt(els, r)
    return els


def flat(x0, z0, x1, z1, y0, y1, tex, edge, span):
    """A flat piece lying in the x-z plane whose top shows its part of a picture (see plate)."""
    sx0, sz0, sx1, sz1 = span
    u0, u1 = (x0 - sx0) / (sx1 - sx0) * 16.0, (x1 - sx0) / (sx1 - sx0) * 16.0
    v0, v1 = (z0 - sz0) / (sz1 - sz0) * 16.0, (z1 - sz0) / (sz1 - sz0) * 16.0
    e = face_box([x0, y0, z0], [x1, y1, z1], edge)
    e['faces']['up'] = {'texture': tex, 'uv': [u0, v0, u1, v1]}
    return e


def round_flat(cx, cz, r, y0, y1, tex, edge, r_tilt=None):
    """A round shield lying flat: three pieces cut from one picture."""
    span = (cx - r, cz - r, cx + r, cz + r)
    k = r * 0.55
    els = [flat(cx - k, cz - r, cx + k, cz + r, y0, y1, tex, edge, span),
           flat(cx - r, cz - k, cx + r, cz + k, y0, y1, tex, edge, span),
           flat(cx - r * 0.82, cz - r * 0.82, cx + r * 0.82, cz + r * 0.82, y0, y1 + 0.05, tex, edge, span)]
    if r_tilt:
        tilt(els, r_tilt)
    return els


def plate(x0, y0, x1, y1, z0, z1, tex, edge, span=(0, 0, 16, 16), flip=False):
    """A flat piece standing in the x-y plane whose front and back show the part of a picture that lies where the
    piece lies in the picture's frame `span` (x0, y0, x1, y1 in px of the model): pieces of one shield or one cloth
    cut from the same picture. The rim is `edge`."""
    sx0, sy0, sx1, sy1 = span
    u0, u1 = (x0 - sx0) / (sx1 - sx0) * 16.0, (x1 - sx0) / (sx1 - sx0) * 16.0
    v0, v1 = 16.0 - (y1 - sy0) / (sy1 - sy0) * 16.0, 16.0 - (y0 - sy0) / (sy1 - sy0) * 16.0
    e = face_box([x0, y0, z0], [x1, y1, z1], edge)
    e['faces']['south'] = {'texture': tex, 'uv': [u0, v0, u1, v1]}
    e['faces']['north'] = {'texture': edge if flip else tex, 'uv': [u1, v0, u0, v1]}
    return e


def sprite_x(z0, y0, z1, y1, x, tex):
    """A flat picture standing in the z-y plane (it shows to the model's left and right) at x."""
    e = face_box([x - 0.05, y0, z0], [x + 0.05, y1, z1], tex)
    for f in ('north', 'south', 'up', 'down'):
        del e['faces'][f]
    e['faces']['east']['uv'] = [16, 0, 0, 16]
    e['faces']['west']['uv'] = [0, 0, 16, 16]
    e['shade'] = False
    return e


def sprite_z(x0, y0, x1, y1, z, tex, uv=None):
    """A flat picture standing in the x-y plane (it shows to the front and the back) at z."""
    e = face_box([x0, y0, z - 0.05], [x1, y1, z + 0.05], tex)
    for f in ('east', 'west', 'up', 'down'):
        del e['faces'][f]
    u0, v0, u1, v1 = uv or (0, 0, 16, 16)
    e['faces']['south']['uv'] = [u0, v0, u1, v1]
    e['faces']['north']['uv'] = [u1, v0, u0, v1]
    e['shade'] = False
    return e


def tilt(els, r):
    """The same rotation on every element that has none (a whole part leaning as one)."""
    for e in els:
        if 'rotation' not in e:
            e['rotation'] = dict(r)
    return els


# ---------------------------------------------------------------------------------------------------- textures
def _device(rows):
    return [(x, y) for y, row in enumerate(rows) for x, ch in enumerate(row) if ch == 'X']


DEVICES = {
    # the picture on a cloth or a crest, as rows of a small grid (drawn two px per cell on the cloths)
    'town': ['...XX...', '..XXXX..', '..XXXX..', '.XXXXXX.', '.XXXXXX.', '.XXXXXX.', 'XXXXXXXX', '...XX...'],   # a bell
    'watch': ['X.XX.XX.X', 'XXXXXXXXX', '.XXXXXXX.', '.XX.X.XX.', '.XX.X.XX.', '.XX.X.XX.', '.XXXXXXX.'],        # a gate
    'king': ['X..XX..X', 'XX.XX.XX', 'XXXXXXXX', 'XXXXXXXX', '.XXXXXX.'],                                         # a crown
    'mining': ['.XXXXX..', 'X...XXX.', '....XXX.', '...X.XX.', '..X...X.', '.X......', 'X.......'],                # a pick
    'farming': ['..X.X.X.', '.X.X.X..', '..XXXXX.', '...XXX..', '...XXX..', '..XXXXX.', '.XX.X.XX'],              # a sheaf
    'fishing': ['........', '.XXX...X', 'XXXXX.XX', 'XXXXXXXX', 'XXXXX.XX', '.XXX...X', '........'],               # a fish
    'forage': ['..XXXX..', '.XXXXXX.', 'XXXXXXXX', 'XXXXXXXX', '...XX...', '...XX...', '..XXXX..'],                # a cap
    'arena': ['..XXXX..', '.XX..XX.', 'XX....XX', 'XX....XX', 'XX....XX', '.XX..XX.', '..XXXX..'],                 # a ring
}
FIELDS = {
    # cloth: (field, a darker fold, the device and the border)
    'town': ((38, 58, 118), (30, 46, 96), (222, 180, 78)),
    'watch': ((128, 36, 34), (104, 28, 28), (224, 214, 196)),
    'king': ((92, 64, 116), (74, 50, 96), (214, 174, 80)),
    'mining': ((72, 78, 92), (58, 64, 76), (226, 138, 58)),
    'farming': ((62, 110, 52), (50, 92, 42), (232, 200, 92)),
    'fishing': ((44, 98, 152), (36, 82, 130), (232, 236, 240)),
    'forage': ((112, 86, 46), (94, 70, 36), (206, 222, 150)),
    'arena': ((176, 142, 62), (150, 118, 48), (52, 36, 30)),
}


def paint(G):
    """The family's own textures: the cloths (a banner's left half of a 32 px sheet), the crests, slate, embers,
    ash, a painter's canvas, a tablet's lines, a chart."""
    for name in CLOTHS:
        field, fold, gold = FIELDS[name]
        cells = set(_device(DEVICES[name]))
        w = max(x for x, _ in cells) + 1

        def cloth(x, y, field=field, fold=fold, gold=gold, cells=cells, w=w, name=name):
            # the left half of a 64 px sheet: 32 x 64 texels on a cloth 10 x 30 px, so a device cell of 3 x 2
            # texels is square on the banner
            if x >= 32:
                return None
            if y >= 56 and abs(x - 15.5) < (y - 55) * 1.9:                # the swallow tail
                return None
            if x < 2 or x > 29 or y < 2 or (y >= 54 and abs(abs(x - 15.5) - (y - 55) * 1.9) < 2.6):
                return gold
            if name == 'king' and ((x * 7 + y * 13) % 29 == 0 or (y > 40 and (x // 2 + y // 2) % 5 == 0)):
                return None                                               # moth and weather
            dx, dy = x - (32 - w * 3) // 2, y - 16
            if dx >= 0 and dy >= 0 and (dx // 3, dy // 2) in cells:
                return gold
            if y in (7, 8, 46, 47):
                return gold
            return fold if x % 8 in (3, 4) else field
        G._paint('cloth_' + name, 8600 + CLOTHS.index(name), 4, cloth, size=64)

        def crest(x, y, field=field, fold=fold, gold=gold, cells=cells, w=w):
            dx, dy = x - (16 - w) // 2, y - 4
            if dx >= 0 and dy >= 0 and (dx, dy) in cells:
                return gold
            if x in (0, 15) or y in (0, 15):
                return gold
            return fold if (x * 3 + y) % 7 == 0 else field
        if name in ('watch', 'king', 'arena'):
            G._paint('crest_' + name, 8620 + CLOTHS.index(name), 4, crest)

        def streamer(x, y, field=field, fold=fold, gold=gold):
            if y in (2, 3, 12, 13):
                return gold
            return fold if (x + y // 4) % 5 == 0 else field
        if name in ('town', 'arena'):
            G._paint('pennant_' + name, 8650 + CLOTHS.index(name), 4, streamer)
    cream = (226, 214, 190)
    for i, (name, colour) in enumerate(AWNINGS.items()):
        def canvas_stripes(x, y, colour=colour):
            # stripes down the slope; the last four rows are the valance's scallops (one to a stripe)
            if y == 14 and x % 4 in (0, 3):
                return None
            if y == 15 and x % 4 != 1 and x % 4 != 2:
                return None
            c = colour if x % 8 < 4 else cream
            return tuple(int(v * 0.9) for v in c) if y in (11, 12) else c
        G._paint('awning_' + name, 8760 + i, 3, canvas_stripes)

    def pennants(x, y):
        # four small flags side by side, each 8 x 12 texels of a 32 px sheet, pointing down
        if y >= 12:
            return None
        k, dx = x // 8, x % 8
        if abs(dx - 3.5) > 4.0 - y / 3.0:
            return None
        c = ((166, 48, 40), cream, (46, 78, 134), (212, 168, 66))[k]
        return tuple(int(v * 0.86) for v in c) if y == 0 else c
    G._paint('bunting', 8770, 3, pennants, size=32)

    def washing(x, y):
        # a sheet, a shirt, a pair of breeches (top row), a striped towel and a smock (bottom row) on a 32 px sheet
        row, yy = y // 16, y % 16
        if row == 0:
            if x < 10:
                return (232, 226, 210) if (x % 5) else (214, 208, 192)
            if x < 22:
                dx = x - 10
                if yy < 2 and dx in (5, 6):
                    return None
                if yy >= 6 and (dx < 2 or dx > 9):
                    return None
                return (152, 62, 52) if yy not in (5, 15) else (128, 50, 42)
            dx = x - 22
            if yy >= 4 and dx in (4, 5):
                return None
            return (72, 88, 122) if yy > 1 else (58, 70, 100)
        if x < 10:
            return (58, 104, 100) if yy % 4 < 2 else (226, 220, 204)
        if x < 22:
            dx = x - 10
            if abs(dx - 5.5) > 2.5 + yy * 0.22:
                return None
            return (198, 150, 60) if yy not in (0, 15) else (170, 126, 48)
        return None
    G._paint('laundry', 8771, 3, washing, size=32)

    def slate(x, y):
        if x in (0, 15) or y in (0, 15):
            return (96, 70, 44)
        chalk = (y in (3, 6, 9, 12) and 2 <= x <= 13 and (x * 5 + y) % 4 != 0) or (x in (5, 10) and 2 <= y <= 13 and y % 3 == 0)
        return (222, 222, 214) if chalk else (44, 50, 54)
    G._paint('slate', 8630, 3, slate)

    def embers(x, y):
        hot = (x * 7 + y * 11) % 5
        return ((255, 196, 84), (242, 128, 40), (206, 72, 26), (120, 40, 24), (54, 32, 30))[hot]
    G._paint('embers', 8631, 10, embers)
    G._paint('ash', 8632, 8, lambda x, y: (112, 108, 104) if (x * 3 + y * 5) % 7 else (64, 60, 58))

    def canvas(x, y):
        if x in (0, 15) or y in (0, 15):
            return (226, 216, 190)
        if y < 7:
            return (150, 190, 222) if (x + y) % 5 else (236, 240, 244)            # sky and a cloud
        if y < 9:
            return (70, 110, 84) if 4 < x < 12 else (90, 150, 190)                  # a far shore
        if y < 13:
            return (52, 112, 170) if (x + y * 2) % 6 else (120, 170, 210)           # the bay
        return (196, 176, 120)                                                     # the quay, unfinished
    G._paint('canvas', 8633, 4, canvas)

    def tablet(x, y):
        if x in (0, 15) or y in (0, 15):
            return (150, 110, 58)
        if y in (4, 7, 10) and 3 <= x <= 12 and (x + y) % 5 != 0:
            return (58, 44, 30)
        return (128, 92, 50) if (x * 5 + y * 3) % 9 else (112, 80, 44)
    G._paint('tablet', 8634, 5, tablet)

    def chart(x, y):
        if x in (0, 15) or y in (0, 15):
            return (206, 186, 140)
        land = ((x - 6) ** 2 + (y - 8) ** 2 < 14) or ((x - 11) ** 2 + (y - 5) ** 2 < 5)
        if land:
            return (150, 168, 104) if (x + y) % 3 else (126, 144, 88)
        if (x == y) or (x + y == 15):
            return (196, 160, 110)
        return (222, 206, 164)
    G._paint('chart', 8635, 4, chart)

    G._paint('tollbar', 8636, 4, lambda x, y: (176, 44, 40) if (x // 4) % 2 == 0 else (228, 222, 210))
    G._paint('canvas_sheet', 8637, 5, lambda x, y: (176, 160, 124) if (x % 8 and (y + x // 8) % 7) else (150, 134, 100))
    G._paint('bone_face', 8638, 4, lambda x, y: (38, 34, 30) if ((x in (3, 4, 5, 10, 11, 12) and y in (5, 6, 7, 8))
                                                               or (x in (7, 8) and y in (9, 10))
                                                               or (y == 13 and 4 <= x <= 11 and x % 2 == 0))
             else (222, 214, 190) if (x + y * 3) % 11 else (200, 190, 164))

    for key, (lines, style) in NAMES.items():
        cells = _lettering(lines)

        def name(x, y, cells=cells, style=style):
            # the upper half of a 64 px sheet: 64 x 32 texels on a plate 16 x 8 px
            if y >= 32:
                return None
            if style == 'stone':
                if (x, y) in cells:
                    return (62, 58, 56)
                if (x - 1, y - 1) in cells:
                    return (206, 202, 192)                                # the cut's lit edge
                if x in (0, 63) or y in (0, 31):
                    return (120, 116, 110)
                return (168, 164, 154) if (x * 7 + y * 3) % 13 else (150, 146, 138)
            if (x, y) in cells:
                return (236, 214, 138)
            if (x - 1, y - 1) in cells:
                return (58, 40, 24)
            if x in (0, 1, 62, 63) or y in (0, 1, 30, 31):
                return (70, 48, 28)
            return (118, 84, 48) if y % 8 else (96, 68, 38)
        G._paint('name_' + key, 8660 + list(NAMES).index(key), 3, name, size=64)

    def shield(x, y, a, b):
        d = (x - 7.5) ** 2 + (y - 7.5) ** 2
        if d < 4.5:
            return (150, 150, 156)                                         # the boss
        if d > 46:
            return (62, 62, 68)                                            # the iron rim
        return a if (x < 8) == (y < 8) else b
    for i, (name, a, b) in enumerate((('red', (150, 40, 36), (224, 214, 196)), ('blue', (40, 62, 124), (222, 180, 78)),
                                      ('green', (58, 104, 50), (232, 200, 92)))):
        G._paint('shield_' + name, 8640 + i, 4, lambda x, y, a=a, b=b: shield(x, y, a, b))


# ------------------------------------------------------------------------------------------------ lamps, fires
def town_lamp(G):
    """Lullvane's street lamp: an eight-sided stone foot, a slender black iron standard with brass collars, a
    lamplighter's ladder bar, and a lantern standing on its head under a brass cap. Three blocks high (foot at
    y = -16); the island stands it at 1.2 like the other lamps."""
    S, I, A = '#s', '#i', '#b'
    els = octo(B(4.0, -16.0, 4.0, 12.0, -13.6, 12.0, S), [8.0, -16.0, 8.0])
    els += [B(5.0, -13.6, 5.0, 11.0, -12.2, 11.0, S), B(5.8, -12.2, 5.8, 10.2, -8.6, 10.2, I),
            B(6.3, -8.6, 6.3, 9.7, -7.4, 9.7, A)]
    els += tiled([6.9, -7.4, 6.9], [9.1, 16.4, 9.1], I)
    els += [B(6.3, 2.0, 6.3, 9.7, 3.2, 9.7, A), B(6.3, 11.0, 6.3, 9.7, 12.2, 9.7, A),
            B(3.4, 13.6, 7.5, 12.6, 14.6, 8.5, I), B(2.8, 13.3, 7.2, 3.8, 14.9, 8.8, A),
            B(12.2, 13.3, 7.2, 13.2, 14.9, 8.8, A),
            # four stays swelling out to carry the lantern's seat
            B(7.5, 14.6, 4.6, 8.5, 18.2, 5.6, I, r=R(-22.5, 'x', 8.0, 16.4, 5.1)),
            B(7.5, 14.6, 10.4, 8.5, 18.2, 11.4, I, r=R(22.5, 'x', 8.0, 16.4, 10.9)),
            B(4.6, 14.6, 7.5, 5.6, 18.2, 8.5, I, r=R(22.5, 'z', 5.1, 16.4, 8.0)),
            B(10.4, 14.6, 7.5, 11.4, 18.2, 8.5, I, r=R(-22.5, 'z', 10.9, 16.4, 8.0)),
            B(4.4, 17.6, 4.4, 11.6, 18.6, 11.6, I)]
    lan, centre = G.lantern(8.0, 8.0, 18.6, k=1.1, hang=False)
    els += lan
    els += [B(3.6, 26.6, 3.6, 12.4, 27.3, 12.4, A)]                       # the cap's brass rim
    return G.model({'s': ANDESITE, 'i': IRON, 'b': G.BRASS, 'g': G.GLASS}, els, particle=IRON), [centre]


def town_lamp_wall(G):
    """Lullvane's house lamp: a brass rose on the wall (z = 0), a wrought arm with a scroll under it, the lantern
    hanging from the arm's end. Its cell is the air in front of the wall."""
    I, A = '#i', '#b'
    els = [B(5.6, 4.0, 0.0, 10.4, 14.0, 0.8, I), B(6.6, 6.0, 0.8, 9.4, 12.0, 1.4, A),
           B(7.4, 12.4, 0.8, 8.6, 13.6, 12.4, I), B(7.0, 12.0, 11.6, 9.0, 14.0, 13.0, A),
           B(7.5, 6.6, 0.2, 8.5, 7.6, 9.4, I, r=R(-45, 'x', 8.0, 7.1, 4.8)),
           B(7.5, 9.6, 5.6, 8.5, 12.4, 6.6, I), B(7.6, 9.8, 11.8, 8.4, 12.0, 12.6, I)]
    lan, centre = G.lantern(8.0, 12.2, 9.8, k=0.84)
    els += lan
    return G.model({'i': IRON, 'b': G.BRASS, 'g': G.GLASS}, els, particle=IRON), [centre]


def town_lamp_hang(G):
    """Lullvane's lantern on three links of chain: it hangs in its cell from an arch, a beam or a vault."""
    I, A = '#i', '#b'
    els = [B(7.5, 13.4, 7.5, 8.5, 16.0, 8.5, I), B(6.8, 12.6, 6.8, 9.2, 13.4, 9.2, A)]
    lan, centre = G.lantern(8.0, 8.0, 12.6, k=0.95)
    els += lan
    return G.model({'i': IRON, 'b': G.BRASS, 'g': G.GLASS}, els, particle=IRON), [centre]


def brazier(G):
    """The Watch's fire basket: three splayed iron legs, a ring, a basket of bars with glowing coals heaped in it.
    A light stands over it. A block and a quarter high."""
    I, E = '#i', '#e'
    els = [B(7.3, 0.0, 2.0, 8.7, 11.0, 3.4, I, r=R(-22.5, 'x', 8.0, 11.0, 2.7)),
           B(2.0, 0.0, 10.2, 3.4, 11.0, 11.6, I, r=R(-22.5, 'z', 2.7, 11.0, 10.9)),
           B(12.6, 0.0, 10.2, 14.0, 11.0, 11.6, I, r=R(22.5, 'z', 13.3, 11.0, 10.9))]
    els.append(B(5.2, 4.6, 5.2, 10.8, 5.4, 10.8, I))                     # an ash pan between the legs
    els += octo(B(3.4, 10.6, 3.4, 12.6, 11.6, 12.6, I), [8.0, 10.6, 8.0])
    for k in range(4):                                                    # the basket's bars
        a = 3.0 + k * 3.0
        els += [B(a, 11.6, 2.8, a + 1.0, 17.0, 3.8, I), B(a, 11.6, 12.2, a + 1.0, 17.0, 13.2, I),
                B(2.8, 11.6, a, 3.8, 17.0, a + 1.0, I), B(12.2, 11.6, a, 13.2, 17.0, a + 1.0, I)]
    els += [B(2.6, 17.0, 2.6, 13.4, 18.0, 3.8, I), B(2.6, 17.0, 12.2, 13.4, 18.0, 13.4, I),
            B(2.6, 17.0, 3.8, 3.8, 18.0, 12.2, I), B(12.2, 17.0, 3.8, 13.4, 18.0, 12.2, I)]
    els.append(B(3.8, 11.6, 3.8, 12.2, 15.0, 12.2, E, shade=False))
    rng = random.Random(8603)
    coals = G._lumps(rng, 3.8, 12.2, 3.8, 12.2, 15.0, 19.0, 12, (E, E, '#c'), size=(2.0, 3.2))
    for e in coals:
        e['shade'] = False
    els += coals
    return G.model({'i': IRON, 'e': G.NS + 'embers', 'c': COAL}, els, particle=IRON), [(8.0, 18.0, 8.0)]


def cold_fire(G):
    """A camp fire gone cold: a ring of field stones, charred ends of three logs, ash. No light."""
    rng = random.Random(8604)
    els = [B(3.0, 0.0, 3.0, 13.0, 0.6, 13.0, '#a')]
    for k in range(8):
        a = k * 0.785
        x, z = 8.0 + 6.4 * __import__('math').cos(a), 8.0 + 6.4 * __import__('math').sin(a)
        s = rng.uniform(1.4, 2.0)
        els.append(B(round(x - s, 2), 0.0, round(z - s, 2), round(x + s, 2), round(rng.uniform(1.8, 3.0), 2),
                     round(z + s, 2), rng.choice(('#s', '#s', '#m')), r=R(rng.choice((0, 22.5, 45)), 'y', round(x, 2), 0.0, round(z, 2))))
    els += [B(3.6, 0.6, 7.0, 12.4, 2.6, 9.0, '#c', r=R(22.5, 'y', 8.0, 0.6, 8.0)),
            B(4.0, 0.8, 7.2, 12.0, 2.8, 9.2, '#c', r=R(-45, 'y', 8.0, 0.8, 8.0)),
            B(7.0, 1.6, 4.2, 9.0, 3.4, 11.8, '#c'),
            B(5.6, 0.6, 5.6, 10.4, 1.4, 10.4, '#a')]
    return G.model({'s': COBBLE, 'm': MOSSY, 'c': COAL, 'a': G.NS + 'ash'}, els, particle=COBBLE)


def dead_lamp(G):
    """A road lamp of the old kingdom, long dark: its post leans, the arm hangs, the lantern's glass is gone. No
    light. (Foot at y = -16.)"""
    S, P, I = '#s', '#p', '#i'
    els = [B(4.0, -16.0, 4.0, 12.0, -13.0, 12.0, S), B(3.4, -16.0, 9.0, 6.4, -14.4, 13.0, S, r=R(22.5, 'y', 5.0, -16.0, 11.0))]
    lean = R(22.5, 'z', 8.0, -13.0, 8.0)
    post = tiled([6.6, -13.0, 6.6], [9.4, 20.0, 9.4], P)
    post += [B(6.0, -2.0, 6.0, 10.0, -0.8, 10.0, I), B(6.0, 14.0, 6.0, 10.0, 15.2, 10.0, I),
             B(-1.0, 17.4, 7.2, 6.6, 19.0, 8.8, P), B(-1.4, 13.6, 7.6, -0.6, 17.4, 8.4, I)]
    lan, _ = G.lantern(-1.0, 8.0, 13.6, k=0.9)
    cage = [e for e in lan if e['faces']['north']['texture'] != '#g']       # the iron, without the glass
    els += tilt(post + cage, lean)
    return G.model({'s': MOSSY, 'p': TAR, 'i': IRON}, els, particle=TAR)


def lamp_stump(G):
    """What is left of one: the stone, a splintered stub of the post, its iron band. No light."""
    S, P, I = '#s', '#p', '#i'
    els = [B(4.0, 0.0, 4.0, 12.0, 3.0, 12.0, S), B(6.6, 3.0, 6.6, 9.4, 9.0, 9.4, P), B(6.0, 5.0, 6.0, 10.0, 6.2, 10.0, I),
           B(6.6, 9.0, 6.6, 7.8, 12.4, 7.6, P), B(8.2, 9.0, 8.0, 9.4, 11.0, 9.4, P), B(7.4, 9.0, 8.4, 8.2, 13.6, 9.2, P),
           B(10.6, 0.0, 11.0, 15.4, 1.6, 12.6, P, r=R(22.5, 'y', 13.0, 0.0, 11.8))]
    return G.model({'s': MOSSY, 'p': TAR, 'i': IRON}, els, particle=TAR)


def candles(G):
    """Votive candles on a stone dish: five of them burnt to different lengths, their flames small. A dim light."""
    W, F = '#w', '#f'
    els = octo(B(3.4, 0.0, 3.4, 12.6, 1.0, 12.6, '#s'), [8.0, 0.0, 8.0])
    centre = None
    for (x, z, h, r) in ((8.0, 8.0, 9.0, 1.2), (5.2, 6.6, 5.4, 1.0), (10.6, 6.2, 6.6, 1.0), (6.0, 10.6, 3.6, 1.1),
                         (10.4, 10.4, 4.6, 0.9)):
        els += [B(x - r, 1.0, z - r, x + r, 1.0 + h, z + r, W),
                B(x - r - 0.3, 1.0, z - r - 0.3, x + r + 0.3, 1.6, z + r + 0.3, W),
                B(x - 0.2, 1.0 + h, z - 0.2, x + 0.2, 1.6 + h, z + 0.2, '#k'),
                B(x - 0.5, 1.6 + h, z - 0.5, x + 0.5, 3.0 + h, z + 0.5, F, shade=False)]
    return G.model({'s': SMOOTH, 'w': CREAM, 'f': G.GLASS, 'k': COAL}, els, particle=CREAM), [(8.0, 9.0, 8.0)]


# ------------------------------------------------------------------------------------------ the town's furniture
def town_bench(G):
    """Lullvane's bench: oak slats on two black iron ends with curled arm rests, a slatted back with a rounded top
    rail, a brass boss on each end. Two blocks wide (x -7..23); two sit on it."""
    P, I, A = '#p', '#i', '#b'
    els = []
    for x in (-6.6, 20.6):
        els += [B(x, 0.0, 3.6, x + 2.0, 7.4, 5.2, I), B(x, 0.0, 11.2, x + 2.0, 7.4, 12.8, I),
                B(x, 6.2, 3.6, x + 2.0, 7.4, 12.8, I), B(x, 0.0, 3.2, x + 2.0, 1.0, 13.4, I),
                B(x, 7.4, 2.0, x + 2.0, 18.6, 3.4, I), B(x, 11.6, 3.4, x + 2.0, 12.8, 12.0, I),
                B(x, 8.6, 11.0, x + 2.0, 12.8, 12.4, I), B(x - 0.3, 11.2, 11.6, x + 2.3, 13.2, 13.4, I),
                B(x - 0.4, 14.6, 1.7, x + 2.4, 16.6, 2.1, A)]
    for (z0, z1) in ((3.8, 6.4), (6.8, 9.4), (9.8, 12.4)):
        els += tiled([-7.0, 7.4, z0], [23.0, SEAT_TOP, z1], P)
    for (y0, y1) in ((10.4, 12.4), (13.2, 15.2)):
        els += tiled([-6.4, y0, 2.2], [22.4, y1, 3.0], P)
    els += tiled([-7.0, 16.0, 1.8], [23.0, 18.2, 3.2], P)
    els.append(B(-3.0, 18.2, 2.0, 19.0, 19.0, 3.0, P))
    return G.model({'p': OAK_PLANK, 'i': IRON, 'b': G.BRASS}, els, particle=OAK_PLANK)


def stone_bench(G):
    """A bench of the old masons: a worn slab on two carved blocks, moss in the joints. Two blocks wide; two sit."""
    S, M = '#s', '#m'
    els = []
    for x in (-5.0, 16.6):
        els += [B(x, 0.0, 4.4, x + 4.4, 6.4, 11.6, S), B(x - 0.4, 0.0, 4.0, x + 4.8, 1.4, 12.0, M),
                B(x - 0.4, 5.4, 4.0, x + 4.8, 6.4, 12.0, S)]
    els += tiled([-7.0, 6.4, 3.4], [23.0, SEAT_TOP, 12.6], '#t')
    els += [B(-7.0, 6.2, 3.2, -2.0, 6.6, 6.0, M), B(14.0, 6.2, 10.4, 21.0, 6.6, 12.8, M)]
    return G.model({'s': STONE, 'm': MOSSY, 't': ANDESITE}, els, particle=STONE)


def notice_board(G):
    """The Registry's notice board: two oak posts, a boarded panel under a small shingled roof, notices pinned to
    it. Two blocks wide (x -8..24), a block and three quarters high."""
    W, P, D = '#w', '#p', '#d'
    els = [B(-7.0, 0.0, 7.0, -4.6, 26.0, 9.4, W), B(20.6, 0.0, 7.0, 23.0, 26.0, 9.4, W)]
    els += tiled([-4.6, 8.0, 7.6], [20.6, 24.0, 8.8], P)
    els += [B(-5.0, 7.0, 7.3, 21.0, 8.0, 9.1, W), B(-5.0, 24.0, 7.3, 21.0, 25.0, 9.1, W)]
    els += tiled([-8.0, 26.0, 5.6], [24.0, 27.2, 10.8], D)
    els += tiled([-7.0, 27.2, 6.6], [23.0, 28.2, 9.8], D)
    for (x0, y0, x1, y1, a) in ((-3.0, 15.0, 2.6, 22.6, 0), (4.0, 13.0, 9.0, 19.6, 0), (4.4, 20.2, 8.4, 23.4, 0),
                                (10.6, 15.6, 16.0, 22.8, 0), (16.8, 10.0, 19.8, 14.4, 0), (-2.4, 9.4, 2.0, 13.8, 0)):
        e = face_box([x0, y0, 8.8], [x1, y1, 9.0], '#n')
        e['faces']['south']['uv'] = [0, 0, 16, 16]
        els.append(e)
        els.append(B((x0 + x1) / 2 - 0.3, y1 - 1.0, 9.0, (x0 + x1) / 2 + 0.3, y1 - 0.4, 9.3, '#b'))
    return G.model({'w': OAK, 'p': OAK_PLANK, 'd': DARK, 'n': G.NS + 'note', 'b': G.BRASS}, els, particle=OAK_PLANK)


def odds_board(G):
    """The bookie's board: a slate in an oak frame on a folding stand, the day's odds chalked on it, a rag and a
    stub of chalk on the ledge."""
    W = '#w'
    els = [B(2.0, 0.0, 9.6, 3.6, 24.0, 11.2, W, r=R(-22.5, 'x', 2.8, 24.0, 10.4)),
           B(12.4, 0.0, 9.6, 14.0, 24.0, 11.2, W, r=R(-22.5, 'x', 13.2, 24.0, 10.4)),
           B(7.2, 0.0, 9.2, 8.8, 23.0, 10.6, W, r=R(22.5, 'x', 8.0, 23.0, 9.9))]
    slate = face_box([1.0, 7.0, 10.0], [15.0, 23.0, 11.0], W)
    slate['faces']['south'] = {'texture': '#s', 'uv': [0, 0, 16, 16]}
    slate['rotation'] = R(-22.5, 'x', 8.0, 24.0, 10.4)
    els.append(slate)
    els += [B(1.0, 6.0, 10.0, 15.0, 7.0, 13.0, W, r=R(-22.5, 'x', 8.0, 24.0, 10.4)),
            B(3.0, 7.0, 11.2, 6.0, 7.8, 12.6, '#r', r=R(-22.5, 'x', 8.0, 24.0, 10.4)),
            B(10.0, 7.0, 11.4, 11.6, 7.5, 12.0, '#c', r=R(-22.5, 'x', 8.0, 24.0, 10.4))]
    return G.model({'w': OAK, 's': G.NS + 'slate', 'r': RED, 'c': CREAM}, els, particle=OAK)


def _desk(G, crystal=False):
    P, W, A = '#p', '#w', '#b'
    els = tiled([-5.0, 11.0, 2.0], [21.0, 12.6, 14.0], P)
    els += [B(-4.0, 0.0, 3.0, 4.0, 11.0, 13.0, W), B(18.6, 0.0, 3.0, 20.2, 11.0, 4.6, W),
            B(18.6, 0.0, 11.4, 20.2, 11.0, 13.0, W), B(4.0, 7.6, 3.4, 18.6, 11.0, 4.4, W)]
    for y in (1.4, 4.6, 7.8):                                             # three drawers with brass pulls
        els += [B(-3.4, y, 12.9, 3.4, y + 2.6, 13.3, P), B(-0.6, y + 1.0, 13.3, 0.6, y + 1.6, 13.8, A)]
    # a ledger open on the top, an ink pot, a pounce pot, a stack of slips
    els += [B(3.0, 12.6, 6.0, 12.0, 13.2, 12.0, '#l'), B(3.4, 13.2, 6.4, 7.3, 13.6, 11.6, '#n'),
            B(7.7, 13.2, 6.4, 11.6, 13.6, 11.6, '#n'), B(14.4, 12.6, 9.4, 16.4, 14.4, 11.4, '#i'),
            B(14.9, 14.4, 9.9, 15.9, 14.8, 10.9, A), B(17.2, 12.6, 6.0, 19.6, 13.8, 9.0, '#n'),
            B(15.0, 14.4, 10.2, 15.4, 19.0, 10.6, '#q', r=R(22.5, 'z', 15.2, 14.4, 10.4))]
    tex = {'p': OAK_PLANK, 'w': DARK, 'b': G.BRASS, 'l': LEATHER, 'n': G.NS + 'note', 'i': IRON, 'q': CREAM}
    if crystal:
        # the Liquidator's: a brass tripod with a cut crystal in it, a tray of shards, coin in two piles
        els += [B(-2.6, 12.6, 5.4, 1.4, 13.2, 9.4, A), B(-1.6, 13.2, 6.4, 0.4, 15.4, 8.4, A),
                B(-1.9, 15.0, 6.1, 0.7, 20.4, 8.7, '#c', r=R(45, 'y', -0.6, 15.0, 7.4)),
                B(-1.3, 20.4, 6.7, 0.1, 22.4, 8.1, '#c', r=R(45, 'y', -0.6, 20.4, 7.4)),
                B(-3.4, 12.6, 10.4, 0.6, 13.4, 13.0, W), B(-2.8, 13.4, 10.9, -1.6, 14.6, 12.1, '#c'),
                B(-1.0, 13.4, 11.2, 0.0, 14.2, 12.4, '#c', r=R(22.5, 'y', -0.5, 13.4, 11.8)),
                B(13.0, 12.6, 4.0, 15.0, 14.6, 6.0, '#g'), B(15.6, 12.6, 4.4, 17.6, 13.8, 6.4, '#g')]
        tex.update({'c': CRYSTAL, 'g': G.NS + 'gilt'})
    return G.model(tex, els, particle=OAK_PLANK)


def desk(G):
    """A clerk's desk: an oak top on a pedestal of three drawers and two legs, a ledger open on it, ink and a
    quill. A block and a half wide (x -5..21), three quarters of a block high."""
    return _desk(G)


def crystal_desk(G):
    """The Liquidator's desk: the clerk's desk with a cut crystal in a brass stand, a tray of shards and coin."""
    return _desk(G, crystal=True)


def table(G, dress='plain'):
    """A trestle table (x -7..23, three quarters of a block high) and what lies on it: nothing; a joiner's tools;
    the morning's catch; a chart; the assayer's balance; honey; hooks and line; ore to sort."""
    P, W = '#p', '#w'
    els = tiled([-7.0, 10.6, 2.4], [23.0, 12.0, 13.6], P)
    for x in (-4.0, 18.4):
        els += [B(x, 0.0, 3.0, x + 1.6, 10.8, 4.6, W, r=R(22.5, 'x', x + 0.8, 10.6, 5.6)),
                B(x, 0.0, 11.4, x + 1.6, 10.8, 13.0, W, r=R(-22.5, 'x', x + 0.8, 10.6, 10.4)),
                B(x - 0.2, 9.6, 4.0, x + 1.8, 10.6, 12.0, W)]
    els.append(B(-2.4, 4.6, 7.4, 18.4, 5.8, 8.6, W))
    tex = {'p': PLANK, 'w': SPRUCE}
    T = 12.0
    if dress == 'work':
        els += [B(-5.0, T, 9.6, -1.0, T + 3.0, 13.0, '#i'), B(-4.0, T + 3.0, 10.4, -2.0, T + 4.0, 12.2, '#i'),   # a vice
                B(2.0, T, 4.0, 10.0, T + 1.6, 6.4, '#w'), B(4.4, T + 1.6, 4.4, 7.6, T + 3.0, 6.0, '#w'),       # a plane
                B(12.0, T, 8.6, 20.6, T + 0.5, 11.4, '#s', r=R(22.5, 'y', 16.0, T, 10.0)),                  # a saw's blade
                B(11.0, T, 9.0, 13.4, T + 1.4, 11.0, '#w', r=R(22.5, 'y', 16.0, T, 10.0)),
                B(13.0, T, 3.6, 14.2, T + 1.2, 8.0, '#w'), B(12.2, T + 0.2, 3.0, 15.0, T + 1.8, 4.6, '#i'),    # a mallet
                B(17.0, T, 4.0, 21.0, T + 2.2, 7.0, '#p')]                                                # an offcut
        tex.update({'i': IRON, 's': STEEL})
    elif dress == 'fish':
        for (x, z, a) in ((-3.0, 5.0, 0), (3.0, 8.4, 22.5), (9.4, 4.6, -22.5)):
            els += [B(x, T, z, x + 6.0, T + 1.4, z + 2.4, '#f', r=R(a, 'y', x + 3.0, T, z + 1.2)),
                    B(x + 6.0, T + 0.2, z + 0.4, x + 7.6, T + 1.2, z + 2.0, '#g', r=R(a, 'y', x + 3.0, T, z + 1.2))]
        els += [B(14.0, T, 9.0, 19.0, T + 0.4, 10.2, '#s'), B(19.0, T, 9.2, 21.4, T + 0.8, 10.0, '#w'),        # a knife
                B(15.0, T, 3.4, 21.0, T + 3.4, 8.0, '#k'), B(15.6, T + 3.0, 4.0, 20.4, T + 3.6, 7.4, '#f')]    # a creel
        tex.update({'f': G.NS + 'smoked_fish', 'g': 'minecraft:block/light_gray_terracotta', 's': STEEL,
                    'k': G.NS + 'wicker'})
    elif dress == 'map':
        m = face_box([-4.0, T, 3.6], [14.0, T + 0.3, 12.4], '#n')
        m['faces']['up'] = {'texture': '#m', 'uv': [0, 0, 16, 16]}
        els += [m, B(-5.0, T, 3.0, -3.6, T + 1.4, 13.0, '#n'),                                             # a rolled edge
                B(2.0, T + 0.3, 6.0, 3.4, T + 2.4, 7.4, '#r'), B(8.0, T + 0.3, 9.0, 9.4, T + 2.0, 10.4, '#i'),   # markers
                B(15.6, T, 4.0, 21.0, T + 1.6, 6.4, '#l'), B(16.0, T + 1.6, 4.2, 20.6, T + 2.8, 6.2, '#l'),    # books
                B(17.0, T, 9.0, 19.4, T + 3.6, 11.4, '#b'), B(17.6, T + 3.6, 9.6, 18.8, T + 6.6, 10.8, '#c')]  # a candle
        tex.update({'n': G.NS + 'note', 'm': G.NS + 'chart', 'r': RED, 'i': IRON, 'l': LEATHER, 'b': G.BRASS,
                    'c': CREAM})
    elif dress == 'assay':
        els += [B(6.6, T, 7.0, 9.4, T + 0.8, 9.0, '#b'), B(7.6, T + 0.8, 7.6, 8.4, T + 9.0, 8.4, '#b'),        # a balance
                B(1.0, T + 8.4, 7.7, 15.0, T + 9.2, 8.3, '#b'),
                B(1.6, T + 3.0, 7.9, 1.9, T + 8.4, 8.1, '#i'), B(14.1, T + 3.0, 7.9, 14.4, T + 8.4, 8.1, '#i'),
                B(-0.4, T + 2.4, 6.0, 3.8, T + 3.0, 10.0, '#b'), B(12.2, T + 2.4, 6.0, 16.4, T + 3.0, 10.0, '#b'),
                B(12.8, T + 3.0, 6.8, 15.6, T + 4.8, 9.2, '#o'),
                B(-5.0, T, 3.4, -1.0, T + 2.6, 6.4, '#o'), B(-4.4, T, 9.6, -1.6, T + 2.0, 12.0, '#u'),         # samples
                B(18.0, T, 4.0, 21.4, T + 3.0, 7.4, '#i'), B(18.6, T + 3.0, 4.6, 20.8, T + 3.4, 6.8, '#e', shade=False),
                B(17.0, T, 10.0, 21.0, T + 0.6, 12.6, '#n')]
        tex.update({'b': G.BRASS, 'i': IRON, 'o': RAW_IRON, 'u': RAW_COPPER, 'e': G.NS + 'embers', 'n': G.NS + 'note'})
    elif dress == 'honey':
        for (x, z, h) in ((-4.0, 4.0, 4.6), (0.6, 5.0, 3.6), (-3.0, 9.0, 3.6), (16.0, 9.0, 4.6)):
            els += [B(x, T, z, x + 3.4, T + h, z + 3.4, '#h'), B(x + 0.4, T + h, z + 0.4, x + 3.0, T + h + 0.8, z + 3.0, '#c')]
        els += [B(6.0, T, 4.0, 13.0, T + 1.0, 12.0, '#p'), B(6.6, T + 1.0, 4.6, 12.4, T + 2.4, 7.4, '#o'),     # comb on a board
                B(7.0, T + 1.0, 8.4, 12.0, T + 2.0, 11.4, '#o'),
                B(17.0, T, 4.0, 20.0, T + 2.6, 7.0, '#k'), B(15.0, T + 0.2, 5.0, 17.2, T + 0.8, 5.8, '#w')]    # a dipper
        tex.update({'h': HONEY, 'c': CREAM, 'o': 'minecraft:block/honeycomb_block', 'k': G.NS + 'wicker'})
    elif dress == 'hook':
        els += octo(B(-4.6, T, 4.6, 1.4, T + 1.8, 10.6, '#r', uv=[0, 0, 16, 16]), [-1.6, T, 7.6])              # a coil of line
        for (x, z, a) in ((5.0, 4.6, 0), (10.0, 7.4, 22.5), (14.6, 4.2, -22.5)):                              # three hooks
            els += [B(x, T, z, x + 1.0, T + 0.8, z + 5.0, '#i', r=R(a, 'y', x + 0.5, T, z + 2.5)),
                    B(x - 1.6, T, z + 4.2, x + 2.6, T + 0.8, z + 5.2, '#i', r=R(a, 'y', x + 0.5, T, z + 2.5)),
                    B(x - 1.6, T, z + 2.6, x - 0.8, T + 0.8, z + 4.2, '#i', r=R(a, 'y', x + 0.5, T, z + 2.5)),
                    B(x + 1.8, T, z + 2.6, x + 2.6, T + 0.8, z + 4.2, '#i', r=R(a, 'y', x + 0.5, T, z + 2.5))]
        els += [B(17.6, T, 9.0, 21.6, T + 2.4, 12.6, '#s'), B(18.0, T + 2.4, 9.4, 21.2, T + 3.2, 12.2, '#i')]   # a whetstone, a file box
        tex.update({'r': G.ROPE, 'i': IRON, 's': TUFF})
    elif dress == 'sort':
        rng = random.Random(8617)
        els += [B(-6.0, T, 3.0, 8.0, T + 0.8, 13.0, '#w'), B(-6.0, T + 0.8, 3.0, -5.2, T + 2.6, 13.0, '#w'),
                B(7.2, T + 0.8, 3.0, 8.0, T + 2.6, 13.0, '#w'), B(-5.2, T + 0.8, 12.2, 7.2, T + 2.6, 13.0, '#w'),
                B(-5.2, T + 0.8, 3.0, 7.2, T + 2.6, 3.8, '#w')]
        els += G._lumps(rng, -5.0, 7.0, 3.8, 12.2, T + 0.8, T + 4.2, 12, ('#o', '#o', '#u', '#s'), size=(2.0, 3.2))
        els += G._lumps(rng, 11.0, 21.0, 4.0, 12.0, T, T + 3.0, 7, ('#s', '#s', '#o'), size=(1.8, 2.8))
        els += [B(9.6, T, 9.4, 10.8, T + 1.2, 13.0, '#w'), B(9.0, T + 0.2, 8.0, 11.4, T + 1.6, 9.6, '#i')]      # a cobbing hammer
        tex.update({'o': RAW_IRON, 'u': RAW_COPPER, 's': TUFF, 'i': IRON})
    return G.model(tex, els, particle=PLANK)


def easel(G):
    """The painter's easel: three legs, a ledge, a canvas with the bay half done on it."""
    W = '#w'
    lean = R(-22.5, 'x', 8.0, 0.0, 9.0)
    els = [B(2.6, 0.0, 8.4, 4.0, 27.0, 9.6, W, r=lean), B(12.0, 0.0, 8.4, 13.4, 27.0, 9.6, W, r=lean),
           B(7.4, 0.0, 3.0, 8.6, 25.0, 4.2, W, r=R(22.5, 'x', 8.0, 25.0, 3.6)),
           B(2.0, 8.6, 9.4, 14.0, 9.8, 11.6, W, r=lean), B(4.0, 23.0, 8.8, 12.0, 24.0, 9.8, W, r=lean)]
    c = face_box([1.6, 9.8, 9.6], [14.4, 23.0, 10.4], '#e')
    c['faces']['south'] = {'texture': '#c', 'uv': [0, 0, 16, 16]}
    c['rotation'] = lean
    els.append(c)
    return G.model({'w': OAK, 'c': G.NS + 'canvas', 'e': CREAM}, els, particle=OAK)


def paint_box(G):
    """A painter's box, open: pots of colour in a row, brushes in a jar, a rag over the lid."""
    W = '#w'
    els = [B(2.0, 0.0, 4.0, 14.0, 3.0, 11.0, W), B(2.0, 3.0, 10.2, 14.0, 9.6, 11.0, W, r=R(22.5, 'x', 8.0, 3.0, 10.6)),
           B(2.6, 3.0, 4.6, 13.4, 3.4, 10.0, '#d')]
    for i, t in enumerate(('minecraft:block/blue_concrete', 'minecraft:block/red_concrete',
                           'minecraft:block/yellow_concrete', 'minecraft:block/green_concrete')):
        els.append(B(3.0 + i * 2.6, 3.4, 5.0, 5.0 + i * 2.6, 4.8, 7.0, '#c%d' % i))
    els += [B(10.6, 3.4, 7.6, 12.8, 6.4, 9.6, '#j'), B(11.0, 6.4, 8.0, 11.4, 10.6, 8.4, W, r=R(22.5, 'z', 11.2, 6.4, 8.2)),
            B(11.8, 6.4, 8.6, 12.2, 9.8, 9.0, W, r=R(-22.5, 'x', 12.0, 6.4, 8.8)),
            B(3.0, 3.4, 7.8, 9.0, 4.0, 9.6, '#r')]
    tex = {'w': OAK, 'd': DARK, 'j': CREAM, 'r': RED}
    tex.update({'c%d' % i: t for i, t in enumerate(('minecraft:block/blue_concrete', 'minecraft:block/red_concrete',
                                                    'minecraft:block/yellow_concrete', 'minecraft:block/green_concrete'))})
    return G.model(tex, els, particle=OAK)


def plaque(G):
    """A bronze tablet let into a wall or a parapet (the wall behind it at z = 0): a moulded rim, three lines cut
    into it, a boss in each corner. What it says is the place's own business (a name, a dedication)."""
    e = face_box([1.6, 3.6, 0.0], [14.4, 12.4, 0.9], '#b')
    e['faces']['south'] = {'texture': '#t', 'uv': [0, 0, 16, 16]}
    els = [B(1.0, 3.0, 0.0, 15.0, 13.0, 0.5, '#b'), e]
    for (x, y) in ((1.8, 3.8), (13.2, 3.8), (1.8, 11.2), (13.2, 11.2)):
        els.append(B(x, y, 0.9, x + 1.0, y + 1.0, 1.3, '#g'))
    return G.model({'b': G.BRONZE, 't': G.NS + 'tablet', 'g': G.BRASS}, els, particle=G.BRONZE)


def well(G):
    """A village well, all of it: a ring of field stone a block and a half across with water standing in it, two
    oak posts, the windlass with its rope and crank, a bucket set down on the rim, a shingled roof. Two blocks high."""
    W, D, S = '#w', '#d', '#s'
    els = ring('y', 8.0, 8.0, 12.6, 8.8, 0.0, 9.0, S)
    els += octo(B(-1.0, 5.6, -1.0, 17.0, 6.2, 17.0, '#a', uv=[0, 0, 16, 16]), [8.0, 5.6, 8.0])
    els += octo(B(-4.9, 8.4, 2.6, -0.6, 9.5, 13.4, '#m'), [8.0, 8.4, 8.0])       # moss on two of the eight stones
    for x in (-4.6, 18.2):
        els += tiled([x, 9.0, 6.8], [x + 2.4, 27.6, 9.2], W)
    els += lying(-2.2, 18.2, 19.0, 8.0, 1.6, '#l', '#t')
    els += [B(3.0, 17.0, 6.0, 13.0, 21.0, 10.0, '#r', uv=[0, 0, 16, 8]), B(7.6, 6.2, 7.6, 8.4, 17.0, 8.4, '#r'),
            B(20.6, 18.4, 7.4, 23.0, 19.6, 8.6, '#i'), B(22.0, 13.6, 7.4, 23.0, 19.6, 8.6, '#i'),
            B(22.0, 13.2, 7.2, 26.0, 14.4, 8.8, W)]
    els += cask(15.4, 0.6, 2.5, 9.0, 5.2, '#p', '#i', '#a')
    els += [B(12.5, 14.2, 0.3, 13.1, 17.0, 0.9, '#i'), B(17.7, 14.2, 0.3, 18.3, 17.0, 0.9, '#i'),
            B(12.5, 16.6, 0.3, 18.3, 17.2, 0.9, '#i')]
    els += tiled([-8.0, 29.9, 8.0], [24.0, 31.3, 18.4], D, rot=R(22.5, 'x', 8.0, 30.6, 8.0))
    els += tiled([-8.0, 29.9, -2.4], [24.0, 31.3, 8.0], D, rot=R(-22.5, 'x', 8.0, 30.6, 8.0))
    els += tiled([-7.0, 27.6, 7.0], [23.0, 29.4, 9.0], W)
    return G.model({'w': OAK, 'd': DARK, 's': COBBLE, 'm': MOSSY, 'l': OAK_LOG, 't': OAK_TOP, 'r': G.ROPE, 'p': PLANK,
                    'i': IRON, 'a': G.NS + 'trough_water'}, els, particle=OAK)


def gable_hoist(G):
    """A warehouse's hoist: a beam out of the gable (the wall behind it at z = 0) with an iron strap and a brace, a
    block, the fall hanging two blocks down to a hook with a sack on it."""
    W, I = '#w', '#i'
    els = tiled([6.4, 11.0, 0.0], [9.6, 14.4, 15.0], W)
    els += [B(6.0, 10.6, 12.4, 10.0, 14.8, 13.6, I), B(6.0, 10.6, 3.0, 10.0, 14.8, 4.0, I),
            B(7.2, 2.0, 0.0, 8.8, 3.6, 11.0, W, r=R(-45, 'x', 8.0, 2.8, 0.8)),
            B(7.4, 8.0, 12.4, 8.6, 10.6, 13.6, I), B(6.8, 5.6, 11.6, 9.2, 8.2, 14.4, W),
            B(6.4, 6.4, 12.6, 9.6, 7.4, 13.4, I),
            B(7.7, -9.0, 12.7, 8.3, 5.6, 13.3, '#r'), B(7.3, -10.6, 12.3, 8.7, -9.0, 13.7, I),
            B(7.6, -12.4, 12.6, 8.4, -10.6, 13.4, I), B(7.6, -12.4, 11.4, 8.4, -11.6, 12.6, I),
            B(5.4, -16.0, 10.4, 10.6, -12.0, 15.6, '#b'), B(6.4, -12.0, 11.6, 9.6, -11.0, 14.4, '#b')]
    return G.model({'w': TAR, 'i': IRON, 'r': G.ROPE, 'b': G.NS + 'burlap'}, els, particle=TAR)


def statue_warden(G):
    """A Warden of the Watch in stone: helm with a ridge, cloak, a kite shield grounded before him, a spear at his
    side. Two blocks and three quarters at scale 1 (foot at y = -16); the Colosseum stands them bigger."""
    S, D = '#s', '#d'
    els = [B(1.6, -16.0, 2.6, 14.4, -14.0, 13.4, D), B(2.6, -14.0, 3.6, 13.4, -13.0, 12.4, D),
           B(4.4, -13.0, 6.0, 7.4, -1.0, 10.0, S), B(8.6, -13.0, 6.0, 11.6, -1.0, 10.0, S),
           B(4.0, -13.0, 5.6, 7.8, -11.4, 11.4, S), B(8.2, -13.0, 5.6, 12.0, -11.4, 11.4, S),      # boots
           B(3.8, -3.0, 5.4, 12.2, 4.0, 10.6, S), B(3.4, 2.4, 5.2, 12.6, 3.6, 10.8, D),            # skirt, belt
           B(3.6, 4.0, 5.6, 12.4, 14.6, 10.4, S), B(5.6, 6.0, 10.4, 10.4, 12.0, 10.9, D),          # torso, a plate
           B(1.2, 11.6, 5.0, 4.6, 15.6, 11.0, S), B(11.4, 11.6, 5.0, 14.8, 15.6, 11.0, S),         # pauldrons
           B(1.6, 2.6, 6.0, 4.2, 11.6, 10.0, S), B(11.8, 2.6, 6.0, 14.4, 11.6, 10.0, S),           # arms
           B(11.6, 1.0, 5.8, 14.6, 3.2, 10.2, S),                                               # the spear hand
           B(6.4, 14.6, 6.4, 9.6, 16.0, 9.6, S),                                                # neck
           B(5.2, 16.0, 5.4, 10.8, 21.6, 10.6, S), B(4.8, 19.4, 5.0, 11.2, 20.4, 11.0, D),         # head, the helm's rim
           B(7.4, 21.6, 4.8, 8.6, 23.6, 11.2, D), B(6.4, 16.0, 10.6, 9.6, 19.0, 11.0, D),          # ridge, the face's guard
           B(3.2, -8.0, 3.8, 12.8, 14.0, 5.2, S), B(2.6, -12.0, 3.4, 13.4, -8.0, 5.0, S),          # cloak
           B(4.6, -9.0, 10.6, 11.4, 6.0, 11.8, D), B(5.6, -13.0, 10.6, 10.4, -9.0, 11.8, D),       # the shield
           B(7.0, -3.0, 11.8, 9.0, -1.0, 12.6, S),
           B(13.0, -13.0, 7.4, 14.2, 28.0, 8.6, D), B(12.4, 27.0, 7.2, 14.8, 29.0, 8.8, D),        # the spear
           B(13.0, 29.0, 7.6, 14.2, 32.0, 8.4, D)]
    return G.model({'s': ANDESITE, 'd': SMOOTH}, els, particle=ANDESITE)


def finial(G):
    """The gilt finial on the Proctor's box: a ball on a stem, a spike."""
    els = drum(8.0, 8.0, 2.4, 0.0, 1.6, '#g') + [B(7.2, 1.6, 7.2, 8.8, 5.0, 8.8, '#g')]
    els += octo(B(5.4, 5.0, 5.4, 10.6, 10.2, 10.6, '#g', uv=[0, 0, 16, 16]), [8.0, 5.0, 8.0])
    els += [B(7.0, 10.2, 7.0, 9.0, 12.0, 9.0, '#g'), B(7.5, 12.0, 7.5, 8.5, 17.0, 8.5, '#g')]
    return G.model({'g': G.NS + 'gilt'}, els, particle=G.NS + 'gilt')


def proctor_seat(G):
    """The Proctor's chair: dark oak, a tall back with a gilt bell let into it, red leather on the seat and arms."""
    W, C, A = '#w', '#c', '#g'
    els = [B(2.0, 0.0, 3.0, 4.0, 13.0, 5.0, W), B(12.0, 0.0, 3.0, 14.0, 13.0, 5.0, W),
           B(2.0, 0.0, 11.0, 4.0, 13.0, 13.0, W), B(12.0, 0.0, 11.0, 14.0, 13.0, 13.0, W),
           B(2.0, 6.6, 3.0, 14.0, 7.8, 13.0, W), B(3.0, 7.8, 4.4, 13.0, SEAT_TOP, 12.6, C),
           B(2.0, 7.8, 2.0, 14.0, 28.0, 3.6, W), B(3.4, 10.0, 3.6, 12.6, 24.0, 4.0, C),
           B(1.4, 28.0, 1.6, 14.6, 29.6, 4.0, W), B(6.6, 29.6, 2.0, 9.4, 31.6, 3.6, A),
           B(1.6, 12.4, 3.0, 4.4, 13.6, 13.4, W), B(11.6, 12.4, 3.0, 14.4, 13.6, 13.4, W),
           B(2.0, 13.6, 4.0, 4.0, 14.2, 12.6, C), B(12.0, 13.6, 4.0, 14.0, 14.2, 12.6, C),
           B(6.8, 25.0, 3.6, 9.2, 27.4, 4.1, A)]
    return G.model({'w': DARK, 'c': RED, 'g': G.NS + 'gilt'}, els, particle=DARK)


def shop_sign(G):
    """A shop's sign (the base model; one child per trade swaps the picture): a wrought bracket out of the wall
    (z = 0), a board hanging from it on two links, the trade's picture on both of its faces."""
    I, W = '#i', '#w'
    els = [B(6.8, 8.0, 0.0, 9.2, 16.0, 0.8, I), B(7.4, 13.6, 0.8, 8.6, 14.8, 15.0, I),
           B(7.5, 9.0, 0.4, 8.5, 10.0, 7.0, I, r=R(-45, 'x', 8.0, 9.5, 3.6)),
           B(7.2, 13.2, 14.4, 8.8, 15.2, 15.6, '#b'),
           B(7.7, 11.6, 3.6, 8.3, 13.6, 4.2, I), B(7.7, 11.6, 12.0, 8.3, 13.6, 12.6, I)]
    board = face_box([7.3, 1.0, 2.6], [8.7, 11.6, 13.6], W)
    els += [board, B(7.1, 0.6, 2.2, 8.9, 1.4, 14.0, '#d'), B(7.1, 11.2, 2.2, 8.9, 12.0, 14.0, '#d')]
    els += [sprite_x(4.0, 2.2, 12.2, 10.4, 8.78, '#icon'), sprite_x(4.0, 2.2, 12.2, 10.4, 7.22, '#icon')]
    return G.model({'i': IRON, 'w': OAK_PLANK, 'd': DARK, 'b': G.BRASS, 'icon': SIGNS['ladle']}, els, particle=OAK_PLANK)


# -------------------------------------------------------------------------------------------- cloth and arms
def banner(G):
    """A banner on a wall (z = 0): a rod with gilt ends on two iron hooks, the cloth hanging from it with a swallow
    tail. The base model; a child per cloth swaps the picture."""
    els = [B(1.0, 13.4, 0.8, 15.0, 14.8, 2.2, '#w'), B(0.2, 13.0, 0.4, 1.4, 15.2, 2.6, '#g'),
           B(14.6, 13.0, 0.4, 15.8, 15.2, 2.6, '#g'), B(3.4, 13.0, 0.0, 4.4, 15.4, 0.8, '#i'),
           B(11.6, 13.0, 0.0, 12.6, 15.4, 0.8, '#i')]
    c = face_box([3.0, -16.0, 1.3], [13.0, 14.0, 1.6], '#c')
    for f in ('north', 'south'):
        c['faces'][f] = {'texture': '#c', 'uv': [0, 0, 8, 16] if f == 'south' else [8, 0, 0, 16]}
    for f in ('east', 'west', 'up', 'down'):
        del c['faces'][f]
    els.append(c)
    return G.model({'w': DARK, 'g': G.NS + 'gilt', 'i': IRON, 'c': G.NS + 'cloth_town'}, els, particle=DARK)


def pennant(G, cloth):
    """A pennant on a short staff, to stand on a roof's ridge, a turret or a gate: the staff with a gilt knob, the
    cloth streaming to the model's right (+x)."""
    els = tiled([7.3, 0.0, 7.3], [8.7, 29.0, 8.7], '#w') + drum(8.0, 8.0, 1.3, 29.0, 31.0, '#g')
    c = face_box([8.7, 17.0, 7.85], [26.0, 28.0, 8.15], '#c')
    for f in ('north', 'south'):
        c['faces'][f] = {'texture': '#c', 'uv': [0, 0, 12, 16] if f == 'south' else [12, 0, 0, 16]}
    els.append(c)
    # the fly: two tongues
    for (y0, y1, v0, v1) in ((23.6, 28.0, 0, 6.4), (17.0, 21.4, 9.6, 16)):
        t = face_box([26.0, y0, 7.85], [31.0, y1, 8.15], '#c')
        for f in ('north', 'south'):
            t['faces'][f] = {'texture': '#c', 'uv': [12, v0, 16, v1] if f == 'south' else [16, v0, 12, v1]}
        els.append(t)
    return G.model({'w': DARK, 'g': G.NS + 'gilt', 'c': G.NS + 'pennant_' + cloth}, els, particle=DARK)


def banner_pole(G, torn=False, cloth='watch'):
    """A standard on its pole: a spear-headed staff (foot at y = -16), a cross bar, the cloth hanging from it. Torn:
    the King's, left where it fell."""
    els = tiled([7.2, -16.0, 7.2], [8.8, 28.0, 8.8], '#w')
    els += [B(7.4, 28.0, 7.4, 8.6, 32.0, 8.6, '#i'), B(1.0, 24.6, 7.3, 15.0, 26.0, 8.7, '#w'),
            B(0.4, 24.2, 7.0, 1.6, 26.4, 9.0, '#g'), B(14.4, 24.2, 7.0, 15.6, 26.4, 9.0, '#g')]
    c = face_box([2.6, -2.0, 8.7], [13.4, 25.0, 9.0], '#c')
    for f in ('north', 'south'):
        c['faces'][f] = {'texture': '#c', 'uv': [0, 0, 8, 16] if f == 'south' else [8, 0, 0, 16]}
    for f in ('east', 'west', 'up', 'down'):
        del c['faces'][f]
    els.append(c)
    return G.model({'w': TAR, 'i': IRON, 'g': G.NS + ('bronze' if torn else 'gilt'),
                    'c': G.NS + ('cloth_king' if torn else 'cloth_' + cloth)}, els, particle=TAR)


def crest(G, name):
    """A crest on a wall (z = 0): a heater shield in three courses with a raised rim, its device painted on."""
    span = (2.0, 1.0, 14.0, 15.0)
    t, e = G.NS + 'crest_' + name, '#e'
    els = [plate(2.0, 8.0, 14.0, 15.0, 0.0, 1.2, '#c', e, span, flip=True),
           plate(2.8, 5.4, 13.2, 8.0, 0.0, 1.2, '#c', e, span, flip=True),
           plate(4.2, 3.0, 11.8, 5.4, 0.0, 1.2, '#c', e, span, flip=True),
           plate(6.2, 1.0, 9.8, 3.0, 0.0, 1.2, '#c', e, span, flip=True),
           B(1.4, 14.4, 0.0, 14.6, 15.6, 1.6, e), B(1.4, 7.6, 0.0, 2.6, 14.4, 1.6, e), B(13.4, 7.6, 0.0, 14.6, 14.4, 1.6, e)]
    return G.model({'c': t, 'e': G.BRONZE if name == 'king' else G.NS + 'gilt'}, els, particle=t)


def wall_shield(G, colour):
    """A round shield hung on a wall (z = 0): quartered, an iron rim and a boss."""
    t = G.NS + 'shield_' + colour
    span = (2.0, 2.0, 14.0, 14.0)
    els = [plate(4.6, 2.0, 11.4, 14.0, 0.0, 1.2, '#c', '#i', span, flip=True),
           plate(2.0, 4.6, 14.0, 11.4, 0.0, 1.2, '#c', '#i', span, flip=True),
           plate(3.0, 3.0, 13.0, 13.0, 0.0, 1.25, '#c', '#i', span, flip=True)]
    els += octo(B(6.4, 6.4, 1.2, 9.6, 9.6, 2.4, '#i'), [8.0, 8.0, 1.2], 'z')
    return G.model({'c': t, 'i': IRON}, els, particle=IRON)


# ------------------------------------------------------------------------------------------- carts and stores
def wagon(G, load=None):
    """A four-wheeled wagon, its pole in front (+z): a boarded bed with stake sides on two axles. Empty, loaded with
    saw logs under a chain, or with hay. A block wide, three long at scale 1; the island stands it bigger."""
    P, W, I = '#p', '#w', '#i'
    els = tiled([0.6, 9.0, -16.0], [15.4, 10.4, 20.0], P)
    tex = {'p': PLANK, 'w': SPRUCE, 'i': IRON}
    if load != 'timber':
        els += tiled([0.6, 10.4, -16.0], [1.8, 14.6, 20.0], P) + tiled([14.2, 10.4, -16.0], [15.4, 14.6, 20.0], P)
        els += [B(1.8, 10.4, -16.0, 14.2, 14.6, -14.8, P), B(1.8, 10.4, 18.8, 14.2, 13.0, 20.0, P)]
    for z in (-12.0, 1.0, 14.0):
        els += [B(0.0, 8.4, z, 0.8, 17.0, z + 1.4, W), B(15.2, 8.4, z, 16.0, 17.0, z + 1.4, W)]
    for z in (-9.0, 13.0):
        els += [B(-1.0, 5.4, z - 0.8, 17.0, 7.0, z + 0.8, I), B(2.0, 7.0, z - 1.4, 14.0, 9.0, z + 1.4, W)]
        for x in (-2.6, 16.6):
            els += wheel(x, x + 2.0, 6.2, z, 6.2)
    els += tiled([7.2, 6.4, 20.0], [8.8, 7.8, 32.0], W)
    els += [B(3.0, 6.2, 28.6, 13.0, 7.4, 29.8, W), B(6.6, 7.0, 14.0, 9.4, 8.2, 20.0, W)]
    if load == 'timber':
        for (x, y) in ((3.4, 12.8), (8.0, 12.8), (12.6, 12.8), (5.7, 16.9), (10.3, 16.9)):
            els += lying_z(-16.0, 23.0, x, y, 2.3, '#l', '#t')
        for z in (-10.0, 12.0):
            els += [B(0.6, 10.4, z, 1.2, 18.6, z + 0.8, I), B(14.8, 10.4, z, 15.4, 18.6, z + 0.8, I),
                    B(0.6, 18.6, z, 15.4, 19.4, z + 0.8, I)]
        tex.update({'l': LOG, 't': LOG_TOP})
    elif load == 'hay':
        els += [B(1.0, 10.4, -15.4, 15.0, 18.0, 19.4, '#s'), B(0.2, 14.0, -14.0, 15.8, 19.0, 17.6, '#s'),
                B(1.8, 18.0, -13.0, 14.2, 21.6, 16.6, '#s'), B(3.6, 21.6, -10.4, 12.4, 23.6, 13.6, '#s'),
                B(7.4, 20.0, 2.0, 8.4, 31.0, 3.0, W, r=R(22.5, 'x', 7.9, 20.0, 2.5)),
                B(6.2, 29.4, 2.0, 9.6, 30.2, 3.0, I, r=R(22.5, 'x', 7.9, 20.0, 2.5))]
        tex.update({'s': G.NS + 'straw'})
    return G.model(tex, els, particle=PLANK)


def barrels(G):
    """Three casks: two standing, one on its side on a chock. Two blocks wide."""
    els = cask(-1.4, 7.0, 4.8, 0.0, 12.6) + cask(8.6, 10.2, 4.4, 0.0, 11.4)
    els += lying(13.0, 25.6, 4.9, 5.4, 4.6, '#p', '#t')
    for x in (15.0, 22.4):
        els += octo(B(x, 0.0, 0.5, x + 1.1, 9.8, 10.3, '#i'), [x + 0.55, 4.9, 5.4], 'x')
    els += [B(13.6, 0.0, 9.6, 25.0, 1.6, 11.0, '#w'), B(13.6, 0.0, -0.2, 25.0, 1.6, 1.2, '#w'),
            B(-2.2, 12.6, 6.2, -0.6, 13.4, 7.8, '#w')]                                       # a bung
    return G.model({'p': PLANK, 'i': IRON, 't': 'minecraft:block/barrel_top', 'w': SPRUCE}, els, particle=PLANK)


def cargo(G):
    """A consignment set down: two cases, a third on top askew, a sack against them, a small cask, a rope over
    the lot. Two blocks wide."""
    els = crate(-6.4, 0.0, 2.0, 12.0, 10.6, 11.0) + crate(7.6, 0.0, 4.0, 11.0, 8.6, 10.4)
    els += crate(-2.0, 10.8, 3.4, 10.0, 7.6, 9.0, r=R(22.5, 'y', 3.0, 10.8, 8.0))
    els += [B(15.0, 8.8, 5.0, 22.0, 13.0, 13.0, '#b'), B(16.0, 13.0, 6.0, 21.0, 14.2, 12.0, '#b'),
            B(17.6, 14.2, 8.2, 19.4, 15.6, 9.8, '#r'),
            B(-6.9, 5.0, 1.5, 6.1, 5.8, 13.5, '#r'), B(-0.4, 0.0, 1.5, 0.4, 10.8, 13.5, '#r')]
    els += cask(20.4, 1.6, 2.6, 0.0, 7.0, '#p', '#i', '#t')
    return G.model({'p': PLANK, 'd': DARK, 'b': G.NS + 'burlap', 'r': G.ROPE, 'i': IRON,
                    't': 'minecraft:block/barrel_top'}, els, particle=PLANK)


def tally_post(G):
    """A tally post of the timber yard: a squared post notched for every load, a slate hung on it, a hatchet mark
    daubed in red on its head."""
    els = [B(6.8, 0.0, 6.8, 9.2, 22.0, 9.2, '#w'), B(6.4, 22.0, 6.4, 9.6, 23.4, 9.6, '#r')]
    for y in (4.0, 6.4, 8.8, 11.2, 13.6):
        els.append(B(6.6, y, 9.2, 9.4, y + 0.6, 9.5, '#k'))
    e = face_box([4.0, 14.6, 9.5], [12.0, 21.0, 10.1], '#w')
    e['faces']['south'] = {'texture': '#s', 'uv': [0, 0, 16, 16]}
    els += [e, B(7.6, 21.0, 9.5, 8.4, 22.4, 9.9, '#i')]
    return G.model({'w': SPRUCE, 'r': RED, 'k': COAL, 's': G.NS + 'slate', 'i': IRON}, els, particle=SPRUCE)


def stakes(G):
    """A run of sharpened stakes leaning outward (+z), lashed to a rail: the camp's hedge. Two blocks wide."""
    els = []
    for i, x in enumerate((-5.0, 2.6, 10.6, 18.6)):
        lean = R(22.5, 'x', x, 0.0, 7.0)
        h = 21.0 + (i % 2) * 2.4
        els += [B(x - 1.3, 0.0, 5.7, x + 1.3, h, 8.3, '#l', r=lean), B(x - 0.7, h, 6.3, x + 0.7, h + 3.0, 7.7, '#t', r=lean)]
    els += [B(-8.0, 6.0, 10.2, 24.0, 8.0, 12.2, '#l'), B(-8.0, 13.0, 13.2, 24.0, 14.6, 14.8, '#l')]
    for x in (-5.0, 2.6, 10.6, 18.6):
        els.append(B(x - 1.6, 5.6, 9.2, x + 1.6, 8.4, 12.6, '#r'))
    return G.model({'l': LOG, 't': SPRUCE, 'r': G.ROPE}, els, particle=LOG)


def barricade(G):
    """A cheval de frise across a way: a log with crossed stakes through it. Three blocks wide."""
    els = lying(-15.0, 31.0, 8.0, 8.0, 2.4, '#l', '#e')
    for i, x in enumerate((-11.0, -3.0, 5.0, 13.0, 21.0, 28.0)):
        a = 45 if i % 2 == 0 else -45
        els += [B(x - 1.0, -3.0, 7.0, x + 1.0, 19.0, 9.0, '#t', r=R(a, 'x', x, 8.0, 8.0)),
                B(x - 0.5, 19.0, 7.5, x + 0.5, 21.6, 8.5, '#t', r=R(a, 'x', x, 8.0, 8.0))]
    return G.model({'l': LOG, 'e': LOG_TOP, 't': SPRUCE}, els, particle=LOG)


def lances(G):
    """Three lances left planted in the field, one with what is left of its pennon."""
    els = []
    for (x, z, r, h) in ((4.0, 6.0, R(22.5, 'z', 4.5, 0.0, 6.5), 27.0), (11.0, 5.0, R(-22.5, 'x', 11.5, 0.0, 5.5), 24.0),
                         (8.0, 11.0, None, 29.0)):
        part = [B(x, 0.0, z, x + 1.0, h, z + 1.0, '#w'), B(x - 0.3, h, z - 0.3, x + 1.3, h + 1.0, z + 1.3, '#i'),
                B(x + 0.2, h + 1.0, z + 0.2, x + 0.8, h + 3.0, z + 0.8, '#i')]
        if r is None:
            part.append(B(x + 1.0, h - 6.0, z + 0.35, x + 7.0, h - 1.0, z + 0.65, '#c', uv=[2, 20 / 4.0, 6, 9]))
        els += tilt(part, r) if r else part
    return G.model({'w': SPRUCE, 'i': IRON, 'c': RED}, els, particle=SPRUCE)


def dummy(G):
    """A pell for sword drill: a post on crossed feet, a straw man in sacking with a pot helm, an old shield on
    one arm, a ring daubed on his chest."""
    span = (-5.0, 11.0, 5.0, 21.0)
    els = [B(7.0, 0.0, 7.0, 9.0, 22.0, 9.0, '#w'), B(0.0, 0.0, 7.0, 16.0, 1.6, 9.0, '#w'), B(7.0, 0.0, 0.0, 9.0, 1.6, 16.0, '#w'),
           B(3.4, 10.0, 5.2, 12.6, 22.0, 10.8, '#b'), B(3.0, 12.6, 4.8, 13.0, 13.8, 11.2, '#r'),
           B(-3.0, 18.4, 7.1, 19.0, 20.0, 8.9, '#w'), B(-3.6, 17.8, 6.5, -2.0, 20.6, 9.5, '#b'),
           B(17.4, 17.8, 6.5, 19.0, 20.6, 9.5, '#b'),
           B(5.2, 22.0, 5.4, 10.8, 27.0, 10.6, '#b'), B(4.8, 24.6, 5.0, 11.2, 29.0, 11.0, '#i'),
           B(5.6, 29.0, 5.8, 10.4, 30.0, 10.2, '#i'), B(6.0, 25.6, 11.0, 10.0, 26.2, 11.2, '#k'),
           B(6.4, 14.6, 10.8, 9.6, 17.8, 11.0, '#c'), B(7.2, 15.4, 11.0, 8.8, 17.0, 11.1, '#b'),
           plate(-3.0, 11.0, 3.0, 21.0, 9.6, 10.8, '#s', '#i', span, flip=True),
           plate(-5.0, 13.0, 5.0, 19.0, 9.6, 10.8, '#s', '#i', span, flip=True)]
    return G.model({'w': SPRUCE, 'b': G.NS + 'burlap', 'r': G.ROPE, 'i': IRON, 'k': COAL, 'c': RED,
                    's': G.NS + 'shield_red'}, els, particle=SPRUCE)


def heap(G, texes, seed, peak=11.0, n=26, base=None, size=(2.8, 4.6)):
    """A heap tipped on the ground: lumps over a low mound. Two blocks wide."""
    rng = random.Random(seed)
    els = [B(-4.0, 0.0, 2.6, 20.0, 2.6, 13.4, '#a'), B(-1.0, 2.6, 4.0, 17.0, 5.2, 12.0, '#a')]
    names = ['#a', '#a', '#b', '#c'][:max(2, len(texes) + 1)]
    els += G._lumps(rng, -5.0, 21.0, 1.6, 14.4, 2.2, peak, n, tuple(names), size=size)
    tex = {'a': texes[0], 'b': texes[1 % len(texes)], 'c': texes[2 % len(texes)]}
    return G.model(tex, els, particle=texes[0])


def wood_pile(G):
    """Split firewood stacked between two stakes: four rows of billets, every one its own length and thickness, their
    pale cut ends showing in front, bark between; a few thrown on top."""
    els = [B(-7.8, 0.0, 6.8, -6.2, 17.0, 9.2, '#w'), B(22.2, 0.0, 6.8, 23.8, 17.0, 9.2, '#w'),
           B(-8.0, 0.0, 3.0, 24.0, 0.8, 4.2, '#w'), B(-8.0, 0.0, 11.8, 24.0, 0.8, 13.0, '#w')]
    rng = random.Random(8703)
    y = 0.8
    for row in range(4):
        x = -6.0 + rng.uniform(0.0, 0.6)
        tall = rng.choice((3.2, 3.6))
        while x < 21.4:
            wdt = min(rng.choice((2.6, 3.0, 3.4, 3.8)), 22.0 - x)
            if wdt < 1.6:
                break
            hgt = tall - rng.choice((0.0, 0.0, 0.4, 0.7))
            z0 = 2.2 + rng.uniform(0.0, 1.5)
            z1 = 13.4 + rng.uniform(-1.4, 0.4)
            end = ('#t', [3, 3, 13, 13]) if rng.random() < 0.72 else ('#s', [2, 2, 14, 14])
            els.append(face_box([round(x, 2), round(y, 2), round(z0, 2)],
                                [round(x + wdt - 0.25, 2), round(y + hgt, 2), round(z1, 2)],
                                '#l', {'south': end, 'north': end}))
            x += wdt
        y += tall
    for (x, z0, turn) in ((-1.0, 3.6, 22.5), (8.4, 2.8, 0.0), (14.6, 4.2, -22.5)):
        els.append(face_box([x, y, z0], [x + 3.2, y + 3.0, z0 + 9.0], '#l',
                            {'south': ('#t', [3, 3, 13, 13]), 'north': ('#t', [3, 3, 13, 13])},
                            rot=R(turn, 'y', x + 1.6, y, z0 + 4.5) if turn else None))
    return G.model({'w': SPRUCE, 'l': LOG, 't': 'minecraft:block/stripped_oak_log_top',
                    's': 'minecraft:block/stripped_spruce_log_top'}, els, particle=LOG)


def _pitched(x0, x1, z0, z1, eave, tex, origin_y=None):
    """Two slopes over x0..x1 with the ridge along z in the middle: a small roof of boards at 22.5 degrees."""
    mid = (x0 + x1) / 2.0
    y = eave + (mid - x0) * 0.414
    return [B(x0 - 1.0, y - 1.2, z0, mid + 0.2, y, z1, tex, r=R(22.5, 'z', mid, y, (z0 + z1) / 2.0)),
            B(mid - 0.2, y - 1.2, z0, x1 + 1.0, y, z1, tex, r=R(-22.5, 'z', mid, y, (z0 + z1) / 2.0))]


def kennel(G):
    """A dog's house: boards, a pitched roof, a dark door hole with a worn sill, a name board, a bone left out."""
    els = [B(1.6, 0.0, 1.0, 14.4, 9.6, 14.0, '#p'), B(3.4, 9.6, 1.0, 12.6, 11.4, 14.0, '#p'),
           B(5.6, 11.4, 1.0, 10.4, 12.6, 14.0, '#p'),
           B(5.2, 0.0, 14.0, 10.8, 6.6, 14.15, '#k'), B(6.0, 6.6, 14.0, 10.0, 7.6, 14.15, '#k'),
           B(4.6, 0.0, 14.0, 11.4, 0.8, 15.0, '#d'), B(5.6, 8.4, 14.0, 10.4, 9.6, 14.4, '#d'),
           B(1.6, 0.0, 16.2, 5.6, 1.0, 17.2, '#b'), B(1.0, 0.0, 15.8, 2.2, 1.4, 17.6, '#b'),
           B(5.0, 0.0, 15.8, 6.2, 1.4, 17.6, '#b')]
    els += _pitched(0.6, 15.4, 0.0, 15.2, 9.8, '#d')
    return G.model({'p': PLANK, 'd': DARK, 'k': 'minecraft:block/black_concrete', 'b': BONE}, els, particle=PLANK)


def coop(G):
    """A hen house on four legs: boards, a pitched roof, a pop hole with its ramp of cleats, a nest box on the
    side with a lifting lid."""
    els = [B(1.6, 0.0, 1.6, 3.0, 6.0, 3.0, '#w'), B(13.0, 0.0, 1.6, 14.4, 6.0, 3.0, '#w'),
           B(1.6, 0.0, 11.0, 3.0, 6.0, 12.4, '#w'), B(13.0, 0.0, 11.0, 14.4, 6.0, 12.4, '#w'),
           B(1.0, 6.0, 1.0, 15.0, 15.0, 13.0, '#p'), B(3.0, 15.0, 1.0, 13.0, 16.8, 13.0, '#p'),
           B(5.4, 16.8, 1.0, 10.6, 18.0, 13.0, '#p'),
           B(6.0, 6.6, 13.0, 10.0, 11.6, 13.15, '#k'), B(5.6, 11.6, 13.0, 10.4, 12.4, 13.4, '#d'),
           B(6.4, 5.4, 13.0, 9.6, 6.0, 29.0, '#p', r=R(22.5, 'x', 8.0, 6.0, 13.0)),
           B(15.0, 7.0, 3.0, 19.0, 11.0, 11.0, '#p'), B(14.8, 11.0, 2.6, 19.6, 11.8, 11.4, '#d')]
    for z in (16.0, 19.6, 23.2, 26.8):
        els.append(B(6.4, 6.0, z, 9.6, 6.5, z + 0.8, '#d', r=R(22.5, 'x', 8.0, 6.0, 13.0)))
    els += _pitched(0.0, 16.0, 0.0, 14.2, 15.2, '#d')
    return G.model({'p': PLANK, 'd': DARK, 'w': SPRUCE, 'k': 'minecraft:block/black_concrete'}, els, particle=PLANK)


def bird_house(G):
    """A nesting box on a post: birch boards, a round hole, a peg under it, a mossy little roof."""
    els = [B(7.2, 0.0, 7.2, 8.8, 18.0, 8.8, '#w'), B(4.4, 18.0, 4.6, 11.6, 24.6, 11.4, '#p'),
           B(6.2, 24.6, 4.6, 9.8, 25.8, 11.4, '#p'),
           B(7.0, 20.4, 11.4, 9.0, 22.4, 11.55, '#k'), B(7.6, 19.2, 11.4, 8.4, 19.8, 13.0, '#w'),
           B(6.4, 16.6, 6.4, 9.6, 18.0, 9.6, '#w')]
    els += _pitched(3.6, 12.4, 3.8, 12.4, 24.6, '#m')
    return G.model({'w': SPRUCE, 'p': 'minecraft:block/birch_planks', 'k': 'minecraft:block/black_concrete',
                    'm': 'minecraft:block/moss_block'}, els, particle=SPRUCE)


def bird_cage(G):
    """A brass cage on a turned stand with a yellow finch on its perch: the pet shop's shop sign in the flesh."""
    A = '#b'
    els = drum(8.0, 8.0, 3.6, 0.0, 1.2, '#w') + drum(8.0, 8.0, 1.2, 1.2, 10.0, '#w')
    els += [B(3.4, 10.0, 3.4, 12.6, 11.0, 12.6, A), B(3.4, 21.0, 3.4, 12.6, 22.0, 12.6, A),
            B(5.0, 22.0, 5.0, 11.0, 23.2, 11.0, A), B(7.4, 23.2, 7.6, 8.6, 25.2, 8.4, A)]
    for (x, z) in ((3.5, 3.5), (12.0, 3.5), (3.5, 12.0), (12.0, 12.0), (7.75, 3.5), (7.75, 12.0), (3.5, 7.75), (12.0, 7.75),
                   (5.6, 3.5), (9.9, 3.5), (5.6, 12.0), (9.9, 12.0), (3.5, 5.6), (3.5, 9.9), (12.0, 5.6), (12.0, 9.9)):
        els.append(B(x, 11.0, z, x + 0.5, 21.0, z + 0.5, A))
    els += [B(3.9, 13.6, 7.7, 12.1, 14.1, 8.3, '#w'),
            B(6.6, 14.1, 6.6, 9.4, 16.4, 9.6, '#y'), B(7.0, 16.4, 8.4, 9.0, 18.0, 10.0, '#y'),
            B(7.6, 16.8, 10.0, 8.4, 17.4, 10.7, '#o'), B(7.2, 14.4, 5.2, 8.8, 15.2, 6.6, '#y')]
    return G.model({'b': G.BRASS, 'w': DARK, 'y': 'minecraft:block/yellow_wool', 'o': 'minecraft:block/orange_wool'},
                   els, particle=G.BRASS)


def bird_bath(G):
    """A stone bird bath: a moulded foot, a stem, a shallow bowl with water in it and moss on the rim."""
    els = drum(8.0, 8.0, 3.8, 0.0, 1.6, '#s') + drum(8.0, 8.0, 1.9, 1.6, 9.0, '#s')
    els += octo(B(2.4, 9.0, 2.4, 13.6, 11.8, 13.6, '#s'), [8.0, 9.0, 8.0])
    els += octo(B(3.6, 11.4, 3.6, 12.4, 11.9, 12.4, '#a', uv=[0, 0, 16, 16]), [8.0, 11.4, 8.0])
    els += [B(2.4, 11.8, 5.0, 3.6, 12.4, 9.0, '#m'), B(9.0, 11.8, 12.4, 12.4, 12.4, 13.6, '#m')]
    return G.model({'s': ANDESITE, 'a': G.NS + 'trough_water', 'm': 'minecraft:block/moss_block'}, els, particle=ANDESITE)


def nest(G):
    """The gull's nest and its hoard: sticks, two eggs, a brass button, a coin, a bit of blue glass, a spoon."""
    els = octo(B(3.0, 0.0, 3.0, 13.0, 2.2, 13.0, '#t'), [8.0, 0.0, 8.0])
    for (x0, z0, x1, z1, a) in ((2.4, 2.4, 13.6, 4.2, 0), (2.4, 11.8, 13.6, 13.6, 0), (2.4, 4.2, 4.2, 11.8, 0),
                                (11.8, 4.2, 13.6, 11.8, 0), (2.0, 6.8, 14.0, 8.4, 45), (2.0, 7.6, 14.0, 9.2, -45)):
        els.append(B(x0, 2.2, z0, x1, 3.8, z1, '#t', r=R(a, 'y', 8.0, 2.2, 8.0) if a else None))
    els += [B(5.6, 2.2, 5.8, 7.6, 4.6, 7.8, '#e'), B(8.0, 2.2, 6.6, 9.8, 4.4, 8.4, '#e'),
            B(6.2, 2.2, 9.0, 7.6, 2.8, 10.4, '#b'), B(9.0, 2.2, 9.4, 10.6, 2.7, 11.0, '#g'),
            B(10.0, 2.2, 5.6, 11.2, 3.4, 6.8, '#l'), B(4.6, 2.2, 9.6, 5.2, 2.6, 13.6, '#s')]
    return G.model({'t': TAR, 'e': CREAM, 'b': G.BRASS, 'g': G.NS + 'gilt', 'l': 'minecraft:block/blue_stained_glass',
                    's': STEEL}, els, particle=TAR)


def pet_perch(G):
    """A perch for a companion: a turned post on a round foot, a cross bar of bark, a seed cup at one end, a ring
    to play with on a cord."""
    els = drum(8.0, 8.0, 3.8, 0.0, 1.2, '#w') + [B(7.3, 1.2, 7.3, 8.7, 22.0, 8.7, '#w')]
    els += lying(0.6, 15.4, 22.6, 8.0, 1.1, '#l', '#t')
    els += [B(0.2, 23.2, 6.6, 3.0, 25.0, 9.4, '#b'), B(0.6, 24.6, 7.0, 2.6, 25.2, 9.0, '#s'),
            B(12.6, 16.8, 7.9, 12.9, 21.6, 8.1, '#r'), B(11.4, 14.0, 7.7, 14.2, 16.8, 8.3, '#b'),
            B(12.2, 14.8, 7.6, 13.4, 16.0, 8.4, '#k')]
    return G.model({'w': DARK, 'l': LOG, 't': LOG_TOP, 'b': G.BRASS, 's': 'minecraft:block/hay_block_top', 'r': G.ROPE,
                    'k': 'minecraft:block/black_concrete'}, els, particle=DARK)


def sphere_rack(G):
    """The sphere proctor's rack: two shelves of capture spheres, each banded in brass, a pair of gloves on top."""
    els = [B(-3.0, 0.0, 4.6, -1.4, 22.0, 11.4, '#w'), B(17.4, 0.0, 4.6, 19.0, 22.0, 11.4, '#w'),
           B(-3.4, 22.0, 4.2, 19.4, 23.2, 11.8, '#w'), B(-1.4, 0.6, 5.0, 17.4, 1.6, 11.0, '#w')]
    for sy in (7.0, 15.0):
        els.append(B(-1.4, sy, 5.0, 17.4, sy + 1.0, 11.0, '#w'))
        for i, x in enumerate((-0.4, 4.2, 8.8, 13.4)):
            t = '#a' if (i + int(sy)) % 3 else '#c'
            els += octo(B(x, sy + 1.0, 6.3, x + 3.4, sy + 4.4, 9.7, t), [x + 1.7, sy + 1.0, 8.0])
            els.append(B(x - 0.2, sy + 2.4, 6.1, x + 3.6, sy + 3.0, 9.9, '#b'))
    els += [B(2.0, 23.2, 5.6, 6.0, 24.2, 10.0, '#l'), B(7.0, 23.2, 6.4, 11.0, 24.0, 10.6, '#l')]
    return G.model({'w': DARK, 'a': 'minecraft:block/light_blue_concrete', 'c': 'minecraft:block/red_concrete',
                    'b': G.BRASS, 'l': LEATHER}, els, particle=DARK)


def roll_stand(G):
    """The arena proctor's roll: a lectern on a square foot, the roll of names open on its slope, a brass ink pot."""
    slope = R(22.5, 'x', 8.0, 16.0, 8.0)
    els = [B(3.0, 0.0, 4.0, 13.0, 1.4, 12.0, '#w'), B(4.4, 1.4, 5.4, 11.6, 2.4, 10.6, '#w'),
           B(6.8, 2.4, 6.8, 9.2, 15.0, 9.2, '#w'),
           B(2.0, 15.4, 3.6, 14.0, 16.8, 12.6, '#w', r=slope), B(2.0, 16.8, 11.8, 14.0, 17.8, 12.6, '#w', r=slope)]
    n = face_box([3.6, 16.8, 4.4], [12.4, 17.0, 11.6], '#n')
    n['faces']['up'] = {'texture': '#n', 'uv': [0, 0, 16, 16]}
    n['rotation'] = slope
    els += [n, B(3.0, 16.8, 3.6, 13.0, 18.2, 4.8, '#n', r=slope), B(2.4, 17.0, 3.8, 3.0, 18.0, 4.6, '#b', r=slope),
            B(13.0, 17.0, 3.8, 13.6, 18.0, 4.6, '#b', r=slope), B(12.4, 16.8, 9.6, 13.8, 18.4, 11.0, '#b', r=slope)]
    return G.model({'w': DARK, 'n': G.NS + 'note', 'b': G.BRASS}, els, particle=DARK)


# --------------------------------------------------------------------------------------------- the mine's gear
def winch(G):
    """A hand windlass: two cheeks on sills, a barrel with its turns of rope, a crank at each end, a pawl."""
    els = [B(-5.0, 0.0, 2.0, -2.6, 1.8, 14.0, '#w'), B(18.6, 0.0, 2.0, 21.0, 1.8, 14.0, '#w'),
           B(-4.8, 1.8, 5.6, -2.8, 14.0, 10.4, '#w'), B(18.8, 1.8, 5.6, 20.8, 14.0, 10.4, '#w'),
           B(-4.8, 1.8, 2.6, -2.8, 12.0, 4.2, '#w', r=R(22.5, 'x', -3.8, 1.8, 3.4)),
           B(18.8, 1.8, 2.6, 20.8, 12.0, 4.2, '#w', r=R(22.5, 'x', 19.8, 1.8, 3.4)),
           B(-2.6, 0.4, 7.2, 18.6, 1.8, 8.8, '#w')]
    els += lying(-2.8, 18.8, 10.6, 8.0, 2.8, '#l', '#t')
    els += [B(2.0, 7.4, 4.8, 14.0, 13.8, 11.2, '#r', uv=[0, 0, 16, 8]), B(7.6, 0.0, 4.2, 8.4, 7.4, 5.0, '#r'),
            B(-8.0, 10.0, 7.4, -4.8, 11.2, 8.6, '#i'), B(-8.0, 5.0, 7.4, -7.0, 11.2, 8.6, '#i'),
            B(-11.0, 4.6, 7.2, -7.0, 5.8, 8.8, '#w'),
            B(20.8, 10.0, 7.4, 24.0, 11.2, 8.6, '#i'), B(23.0, 10.0, 7.4, 24.0, 16.2, 8.6, '#i'),
            B(23.0, 15.4, 7.2, 27.0, 16.6, 8.8, '#w'), B(16.0, 12.8, 9.4, 18.8, 13.6, 10.2, '#i')]
    return G.model({'w': SPRUCE, 'l': LOG, 't': LOG_TOP, 'r': G.ROPE, 'i': IRON}, els, particle=SPRUCE)


def scale(G):
    """The weigh house's balance: an iron standard on a stone foot, a brass beam, two pans on chains, ore in one,
    the weights in the other. Three blocks wide."""
    rng = random.Random(8712)
    els = [B(2.0, 0.0, 4.0, 14.0, 2.0, 12.0, '#s'), B(4.0, 2.0, 5.6, 12.0, 3.2, 10.4, '#s'),
           B(7.0, 3.2, 7.0, 9.0, 25.0, 9.0, '#i'), B(6.2, 25.0, 7.2, 9.8, 27.6, 8.8, '#i'),
           B(-13.0, 24.4, 7.5, 29.0, 25.8, 8.5, '#b'), B(7.75, 25.8, 7.9, 8.25, 31.0, 8.1, '#b')]
    for cx in (-10.0, 26.0):
        for (dx, dz) in ((-3.4, 0.0), (3.4, 0.0), (0.0, -3.4), (0.0, 3.4)):
            els.append(B(cx + dx * 0.5 - 0.2, 11.0, 8.0 + dz * 0.5 - 0.2, cx + dx * 0.5 + 0.2, 24.4, 8.0 + dz * 0.5 + 0.2, '#i'))
        els += octo(B(cx - 4.4, 10.0, 3.6, cx + 4.4, 11.0, 12.4, '#b', uv=[0, 0, 16, 16]), [cx, 10.0, 8.0])
    els += G._lumps(rng, -13.6, -6.4, 4.4, 11.6, 11.0, 14.6, 7, ('#o', '#o', '#u'), size=(2.0, 3.0))
    for (x, z, r, h) in ((24.0, 7.0, 1.6, 4.0), (27.4, 9.0, 1.2, 3.0), (25.6, 10.4, 0.9, 2.2)):
        els += drum(x, z, r, 11.0, 11.0 + h, '#i')
    return G.model({'s': STONE, 'i': IRON, 'b': G.BRASS, 'o': RAW_IRON, 'u': RAW_COPPER}, els, particle=IRON)


def theodolite(G):
    """The surveyor's instrument on its tripod: brass circle, a sighting tube in its fork, a plumb bob hanging."""
    els = [B(7.3, 0.0, 7.3, 8.7, 19.6, 8.7, '#w', r=R(22.5, 'x', 8.0, 19.0, 8.0)),
           B(7.3, 0.0, 8.0, 8.7, 19.6, 9.4, '#w', r=R(-22.5, 'z', 8.0, 19.0, 8.7)),
           B(7.3, 0.0, 8.0, 8.7, 19.6, 9.4, '#w', r=R(22.5, 'z', 8.0, 19.0, 8.7)),
           B(7.9, 5.0, 7.9, 8.1, 18.6, 8.1, '#r'), B(7.5, 3.0, 7.5, 8.5, 5.0, 8.5, '#b')]
    els += drum(8.0, 8.0, 3.0, 18.6, 19.8, '#b')
    els += [B(5.8, 19.8, 7.2, 6.8, 24.4, 8.8, '#b'), B(9.2, 19.8, 7.2, 10.2, 24.4, 8.8, '#b'),
            B(7.1, 22.2, 2.4, 8.9, 24.0, 13.6, '#b'), B(6.7, 21.8, 12.8, 9.3, 24.4, 14.0, '#i'),
            B(7.3, 22.4, 1.6, 8.7, 23.8, 2.4, '#i'), B(6.8, 22.6, 7.6, 9.2, 23.6, 8.4, '#i')]
    return G.model({'w': OAK, 'r': G.ROPE, 'b': G.BRASS, 'i': IRON}, els, particle=G.BRASS)


def kibble(G):
    """A kibble on its chain: the mine's iron-bound hoisting bucket, ore to the brim. The chain runs a block up."""
    rng = random.Random(8714)
    els = drum(8.0, 8.0, 4.6, 0.0, 5.0, '#p') + drum(8.0, 8.0, 5.3, 5.0, 10.6, '#p')
    els += octo(B(2.9, 1.0, 2.9, 13.1, 2.0, 13.1, '#i'), [8.0, 1.0, 8.0]) + octo(B(2.3, 9.2, 2.3, 13.7, 10.6, 13.7, '#i'), [8.0, 9.2, 8.0])
    els += G._lumps(rng, 4.0, 12.0, 4.0, 12.0, 9.6, 12.6, 7, ('#o', '#s'), size=(2.0, 3.0))
    els += [B(2.4, 10.6, 7.5, 3.2, 17.0, 8.5, '#i'), B(12.8, 10.6, 7.5, 13.6, 17.0, 8.5, '#i'),
            B(2.4, 16.4, 7.5, 13.6, 17.2, 8.5, '#i'), B(7.3, 17.2, 7.3, 8.7, 18.8, 8.7, '#i')]
    els += tiled([7.6, 18.8, 7.6], [8.4, 32.0, 8.4], '#i')
    return G.model({'p': PLANK, 'i': IRON, 'o': RAW_IRON, 's': TUFF}, els, particle=IRON)


# ---------------------------------------------------------------------------------------- the sawyers' gear
def saw_frame(G):
    """The sawmill's frame saw: two posts and a head beam, the sash with its two blades hung between them, the
    pitman down to the wheel's crank. A block and a half wide, two high."""
    els = [B(-3.0, 0.0, 2.0, -0.4, 2.2, 14.0, '#w'), B(16.4, 0.0, 2.0, 19.0, 2.2, 14.0, '#w')]
    els += tiled([-2.9, 2.2, 6.6], [-0.5, 29.0, 9.4], '#w') + tiled([16.5, 2.2, 6.6], [18.9, 29.0, 9.4], '#w')
    els += tiled([-4.0, 29.0, 6.0], [20.0, 31.6, 10.0], '#w')
    els += [B(0.6, 7.0, 7.3, 1.8, 26.0, 8.7, '#d'), B(14.2, 7.0, 7.3, 15.4, 26.0, 8.7, '#d'),
            B(0.6, 24.8, 7.3, 15.4, 26.0, 8.7, '#d'), B(0.6, 7.0, 7.3, 15.4, 8.2, 8.7, '#d'),
            B(5.3, 8.2, 6.2, 5.6, 24.8, 9.8, '#s'), B(10.4, 8.2, 6.2, 10.7, 24.8, 9.8, '#s'),
            B(7.4, 0.0, 7.4, 8.6, 7.0, 8.6, '#i'), B(-0.5, 12.0, 6.2, 0.6, 13.4, 9.8, '#i'),
            B(15.4, 12.0, 6.2, 16.5, 13.4, 9.8, '#i'), B(-0.5, 20.0, 6.2, 0.6, 21.4, 9.8, '#i'),
            B(15.4, 20.0, 6.2, 16.5, 21.4, 9.8, '#i')]
    return G.model({'w': SPRUCE, 'd': DARK, 's': STEEL, 'i': IRON}, els, particle=SPRUCE)


def log_carriage(G):
    """The saw's carriage: a log dogged down on a truck of two beams and four small wheels, half way through the
    cut. Three blocks long (along z)."""
    els = tiled([1.0, 2.6, -15.0], [3.4, 5.0, 31.0], '#w') + tiled([12.6, 2.6, -15.0], [15.0, 5.0, 31.0], '#w')
    for z in (-10.0, 8.0, 26.0):
        els.append(B(1.0, 5.0, z, 15.0, 6.6, z + 2.0, '#w'))
    for z in (-8.0, 24.0):
        for x in (-0.4, 14.8):
            els += wheel(x, x + 1.6, 2.4, z, 2.4)
    els += lying_z(-13.0, 29.0, 8.0, 10.8, 4.3, '#l', '#t')
    els += [B(7.85, 10.8, 6.0, 8.15, 15.3, 29.2, '#k'),                                        # the kerf
            B(2.6, 6.6, -6.0, 3.8, 12.0, -4.8, '#i'), B(12.2, 6.6, 20.0, 13.4, 12.0, 21.2, '#i'),
            B(2.6, 11.2, -6.0, 5.4, 12.2, -4.8, '#i'), B(10.6, 11.2, 20.0, 13.4, 12.2, 21.2, '#i')]
    return G.model({'w': SPRUCE, 'l': LOG, 't': LOG_TOP, 'i': IRON, 'k': 'minecraft:block/black_concrete'}, els,
                   particle=SPRUCE)


def pit_saw(G):
    """The pit saw at work: a log across two bearers, the long saw standing in its kerf, the tiller above and the
    box handle a block down in the pit. Three blocks wide."""
    els = lying(-15.0, 31.0, 6.6, 8.0, 4.2, '#l', '#t')
    els += [B(-10.0, 0.0, -3.0, -7.6, 2.4, 19.0, '#w'), B(23.6, 0.0, -3.0, 26.0, 2.4, 19.0, '#w'),
            B(7.85, -14.0, 6.0, 8.15, 24.0, 10.0, '#s'),
            B(4.6, 24.0, 7.4, 11.4, 25.2, 8.6, '#w'), B(7.4, 22.0, 7.2, 8.6, 24.0, 8.8, '#i'),
            B(5.2, -15.6, 7.4, 10.8, -14.4, 8.6, '#w'),
            B(8.15, 10.0, 7.7, 30.0, 10.9, 8.3, '#k'), B(15.0, 10.0, 7.2, 17.0, 12.4, 8.8, '#w'),   # the kerf, a wedge
            B(-13.0, 10.4, 5.0, -5.0, 10.8, 5.3, '#c')]                                       # the chalk line
    return G.model({'l': OAK_LOG, 't': OAK_TOP, 'w': SPRUCE, 's': STEEL, 'i': IRON, 'c': CREAM,
                    'k': 'minecraft:block/black_concrete'}, els, particle=OAK_LOG)


def log_crane(G):
    """The yard's derrick (foot at y = -16): a mast on crossed sills with two stays, a jib, the fall with its tongs
    biting a log, a crab winch at the mast's foot. The jib reaches two blocks to the front."""
    els = tiled([6.6, -16.0, -12.0], [9.4, 28.0, -9.2], '#w')
    els += [B(-6.0, -16.0, -12.2, 22.0, -13.8, -9.0, '#w'), B(6.4, -16.0, -16.0, 9.6, -13.8, 6.0, '#w'),
            B(-5.0, -14.0, -11.4, -3.4, 10.0, -9.8, '#w', r=R(-22.5, 'z', -4.2, -14.0, -10.6)),
            B(19.4, -14.0, -11.4, 21.0, 10.0, -9.8, '#w', r=R(22.5, 'z', 20.2, -14.0, -10.6))]
    els += tilt(tiled([7.0, -13.0, -9.2], [9.0, -11.0, 30.0], '#w'), R(-45, 'x', 8.0, -12.0, -9.2))
    els += tilt(tiled([7.7, 26.9, -9.2], [8.3, 27.5, 20.8], '#r'), R(22.5, 'x', 8.0, 27.2, -9.2))
    els += [B(7.0, 15.0, 17.6, 9.0, 17.6, 19.8, '#i'), B(7.7, -4.0, 18.3, 8.3, 15.0, 18.9, '#r'),
            B(5.6, -5.4, 18.0, 10.4, -4.0, 19.2, '#i'), B(5.6, -8.6, 18.0, 6.4, -5.4, 19.2, '#i'),
            B(9.6, -8.6, 18.0, 10.4, -5.4, 19.2, '#i')]
    els += lying(-8.0, 24.0, -10.2, 18.6, 3.0, '#l', '#t')
    els += lying(4.6, 11.4, -8.6, -6.2, 2.0, '#l', '#t')
    els += [B(3.4, -11.0, -8.6, 4.6, -6.2, -3.8, '#w'), B(11.4, -11.0, -8.6, 12.6, -6.2, -3.8, '#w'),
            B(12.6, -9.2, -6.8, 15.0, -8.0, -5.6, '#i'), B(14.0, -9.2, -6.8, 15.0, -4.0, -5.6, '#i')]
    return G.model({'w': SPRUCE, 'r': G.ROPE, 'i': IRON, 'l': LOG, 't': LOG_TOP}, els, particle=SPRUCE)


def cant_hook(G):
    """A cant hook stood against a log, a peavey lying beside it: the yard men's levers."""
    lean = R(22.5, 'z', 8.0, 0.0, 8.0)
    els = tilt([B(7.3, 0.0, 7.3, 8.7, 28.0, 8.7, '#w'), B(8.7, 17.0, 7.6, 13.0, 18.0, 8.4, '#i'),
                B(12.2, 12.0, 7.6, 13.0, 17.0, 8.4, '#i'), B(7.0, 16.4, 7.0, 9.0, 18.6, 9.0, '#i')], lean)
    els += [B(-6.0, 0.0, 11.0, 18.0, 1.4, 12.4, '#w'), B(18.0, 0.2, 11.2, 22.0, 1.2, 12.2, '#i'),
            B(12.0, 0.0, 12.4, 13.0, 1.0, 15.0, '#i')]
    return G.model({'w': OAK, 'i': IRON}, els, particle=OAK)


def chopping_block(G):
    """A chopping block with the axe left in it, split billets and chips lying round."""
    els = drum(8.0, 8.0, 5.2, 0.0, 8.6, '#l', '#t')
    els += [B(5.0, 8.2, 7.3, 9.6, 11.6, 8.7, '#s'), B(4.4, 8.6, 7.1, 5.4, 11.2, 8.9, '#s'),
            B(8.4, 9.6, 7.4, 9.6, 25.0, 8.6, '#w', r=R(-22.5, 'z', 9.0, 9.6, 8.0)),
            face_box([-5.0, 0.0, 11.0], [3.0, 2.6, 13.8], '#l', {'east': ('#t', [3, 3, 13, 13])}, rot=R(22.5, 'y', -1.0, 0.0, 12.4)),
            face_box([13.0, 0.0, 1.0], [21.0, 2.8, 3.8], '#l', {'west': ('#t', [3, 3, 13, 13])}, rot=R(-22.5, 'y', 17.0, 0.0, 2.4)),
            face_box([14.0, 0.0, 10.0], [16.8, 2.4, 17.0], '#p', None),
            B(1.0, 0.0, 2.0, 2.4, 0.5, 3.0, '#p'), B(12.0, 0.0, 14.4, 13.0, 0.5, 15.8, '#p'), B(3.0, 0.0, 14.0, 4.6, 0.5, 14.8, '#p')]
    return G.model({'l': OAK_LOG, 't': OAK_TOP, 's': STEEL, 'w': SPRUCE, 'p': OAK_PLANK}, els, particle=OAK_LOG)


def grindstone(G):
    """A grindstone in its frame: the wheel over a water trough, a crank, a foot board."""
    els = octo(B(6.6, 4.2, 2.2, 9.4, 15.8, 13.8, '#s'), [8.0, 10.0, 8.0], 'x')
    els += [B(1.0, 9.4, 7.4, 15.0, 10.6, 8.6, '#i'), B(15.0, 9.4, 7.4, 16.0, 14.4, 8.6, '#i'),
            B(16.0, 13.4, 7.4, 19.4, 14.6, 8.6, '#w'),
            B(1.0, 8.8, 1.0, 2.8, 10.4, 15.0, '#w'), B(13.2, 8.8, 1.0, 15.0, 10.4, 15.0, '#w'),
            B(1.0, 0.0, 1.4, 2.8, 9.4, 3.0, '#w', r=R(22.5, 'x', 1.9, 9.4, 3.6)),
            B(13.2, 0.0, 1.4, 15.0, 9.4, 3.0, '#w', r=R(22.5, 'x', 14.1, 9.4, 3.6)),
            B(1.0, 0.0, 13.0, 2.8, 9.4, 14.6, '#w', r=R(-22.5, 'x', 1.9, 9.4, 12.4)),
            B(13.2, 0.0, 13.0, 15.0, 9.4, 14.6, '#w', r=R(-22.5, 'x', 14.1, 9.4, 12.4)),
            B(4.4, 2.0, 3.0, 11.6, 4.8, 13.0, '#p'), B(5.2, 4.4, 3.8, 10.8, 4.9, 12.2, '#a', uv=[0, 0, 16, 16])]
    return G.model({'s': 'minecraft:block/sandstone_top', 'i': IRON, 'w': SPRUCE, 'p': PLANK,
                    'a': G.NS + 'trough_water'}, els, particle=SPRUCE)


def antlers(G):
    """A stag's antlers on an oak shield, for a wall (z = 0)."""
    els = [B(4.4, 2.0, 0.0, 11.6, 9.6, 1.2, '#w'), B(5.8, 0.4, 0.0, 10.2, 2.0, 1.2, '#w'),
           B(6.2, 5.6, 1.2, 9.8, 9.4, 3.6, '#b'), B(6.8, 3.6, 1.2, 9.2, 5.6, 3.0, '#b')]
    for sgn in (-1, 1):
        x = 8.0 + sgn * 1.9
        a = 22.5 * -sgn
        root = [x, 9.0, 2.4]
        els += [B(x - 0.6, 9.0, 1.8, x + 0.6, 19.0, 3.0, '#b', r=R(a, 'z', *root)),
                B(x - 0.5, 12.0, 3.0, x + 0.5, 13.0, 7.0, '#b', r=R(a, 'z', *root)),
                B(x - 0.5, 16.0, 3.0, x + 0.5, 17.0, 6.0, '#b', r=R(a, 'z', *root)),
                B(x + sgn * 4.0 - 0.5, 15.0, 1.9, x + sgn * 4.0 + 0.5, 22.0, 2.9, '#b', r=R(a * 2, 'z', x + sgn * 4.0, 15.0, 2.4)),
                B(x + sgn * 4.4 - 0.5, 16.4, 1.9, x + sgn * 4.4 + 0.5, 21.0, 2.9, '#b')]
    return G.model({'w': OAK_PLANK, 'b': BONE}, els, particle=BONE)


def millstone(G):
    """A pair of millstones laid by for dressing: the bedstone, the runner on it with its iron rynd, a mill bill
    and a sack beside them."""
    els = drum(8.0, 8.0, 7.4, 0.0, 4.0, '#s', '#t') + drum(8.6, 7.6, 6.8, 4.0, 8.0, '#s', '#t')
    els += [B(7.2, 8.0, 6.2, 10.0, 8.12, 9.0, '#k'), B(4.6, 8.0, 7.0, 12.6, 8.5, 8.2, '#i'), B(8.0, 8.0, 3.6, 9.2, 8.5, 11.6, '#i'),
            B(17.0, 0.0, 3.0, 23.0, 7.0, 10.0, '#b'), B(18.0, 7.0, 4.0, 22.0, 8.4, 9.0, '#b'),
            B(16.4, 0.0, 12.0, 17.4, 10.0, 13.0, '#w', r=R(-22.5, 'z', 16.9, 0.0, 12.5)),
            B(15.0, 8.6, 11.8, 18.8, 10.0, 13.2, '#i', r=R(-22.5, 'z', 16.9, 0.0, 12.5))]
    return G.model({'s': 'minecraft:block/smooth_stone_slab_side', 't': SMOOTH, 'i': IRON, 'b': G.NS + 'burlap',
                    'w': SPRUCE, 'k': 'minecraft:block/black_concrete'}, els, particle=SMOOTH)


# ------------------------------------------------------------------------------------------------- the camps
def bedroll(G):
    """A soldier's bed on the ground: a ground sheet, a blanket thrown back, a pack for a pillow, a tin mug."""
    els = [B(1.0, 0.0, -8.0, 13.0, 1.0, 22.0, '#s'), B(1.4, 1.0, 2.0, 12.6, 2.2, 21.4, '#b'),
           B(1.4, 2.2, 2.0, 12.6, 3.2, 6.0, '#b'), B(2.4, 1.0, -7.4, 11.6, 4.4, -1.6, '#p'),
           B(3.4, 4.4, -6.4, 10.6, 5.2, -2.6, '#p'), B(6.4, 2.0, -1.6, 7.6, 3.6, -1.0, '#l'),
           B(14.4, 0.0, 0.0, 16.6, 2.4, 2.2, '#i'), B(16.6, 0.8, 0.8, 17.4, 1.8, 1.4, '#i')]
    return G.model({'s': G.NS + 'canvas_sheet', 'b': 'minecraft:block/brown_wool', 'p': G.NS + 'burlap', 'l': LEATHER,
                    'i': STEEL}, els, particle=G.NS + 'burlap')


def tarp(G):
    """A sheet rigged as a shelter (foot at y = -16): the back half flat under the rock, the front half sloping
    down to two poles, guy lines to pegs. Three blocks by three."""
    T = '#s'
    els = tiled([-16.0, 28.0, -16.0], [32.0, 28.5, 8.0], T)
    els += tilt(tiled([-16.0, 28.0, 8.0], [32.0, 28.5, 32.0], T), R(22.5, 'x', 8.0, 28.25, 8.0))
    for x in (-14.6, 29.0):
        els += tiled([x, -16.0, 28.4], [x + 1.6, 19.6, 30.0], '#w')
        els.append(B(x + 0.5, -16.0, 30.0, x + 1.1, 19.0, 30.6, '#r', r=R(22.5, 'x', x + 0.8, 19.0, 30.0)))
    els += [B(-15.0, 17.4, 28.0, 31.0, 18.6, 29.4, '#w')]
    return G.model({'s': G.NS + 'canvas_sheet', 'w': TAR, 'r': G.ROPE}, els, particle=G.NS + 'canvas_sheet')


def bunks(G):
    """Barrack bunks, two high: posts and rails, straw ticks, a grey blanket on each, a ladder at the foot, a kit
    bag under. Two blocks long."""
    els = []
    for (x, z) in ((-8.0, 1.0), (22.0, 1.0), (-8.0, 13.0), (22.0, 13.0)):
        els += tiled([x, 0.0, z], [x + 2.0, 30.0, z + 2.0], '#w')
    for y in (5.0, 19.0):
        els += tiled([-6.0, y, 1.6], [22.0, y + 1.4, 14.4], '#p')
        els += [B(-5.4, y + 1.4, 2.2, 21.4, y + 3.2, 13.8, '#s'), B(2.0, y + 3.2, 2.0, 21.6, y + 3.9, 14.0, '#b'),
                B(-5.0, y + 3.2, 4.0, -0.4, y + 4.8, 12.0, '#k'),
                B(-6.0, y + 2.0, 0.8, 22.0, y + 4.4, 1.8, '#w'), B(-6.0, y + 2.0, 14.2, 22.0, y + 4.4, 15.2, '#w')]
    for z in (4.0, 10.6):
        els.append(B(24.0, 0.0, z, 25.0, 28.0, z + 1.0, '#w'))
    for y in (4.0, 9.0, 14.0, 19.0, 24.0):
        els.append(B(24.0, y, 5.0, 25.0, y + 0.8, 10.6, '#w'))
    els += [B(0.0, 0.0, 4.0, 8.0, 4.0, 11.0, '#k'), B(8.0, 1.0, 6.0, 9.4, 3.0, 9.0, '#r')]
    return G.model({'w': SPRUCE, 'p': PLANK, 's': G.NS + 'straw', 'b': 'minecraft:block/gray_wool', 'k': G.NS + 'burlap',
                    'r': G.ROPE}, els, particle=SPRUCE)


def field_forge(G):
    """A field forge gone cold: a stone hearth on an iron stand with dead coals, the bellows beside it, an anvil
    on its block with the hammer left lying."""
    els = [B(-7.0, 0.0, 2.0, -5.6, 8.0, 3.4, '#i'), B(7.6, 0.0, 2.0, 9.0, 8.0, 3.4, '#i'),
           B(-7.0, 0.0, 12.6, -5.6, 8.0, 14.0, '#i'), B(7.6, 0.0, 12.6, 9.0, 8.0, 14.0, '#i'),
           B(-8.0, 8.0, 1.0, 10.0, 12.0, 15.0, '#s'), B(-6.0, 11.6, 3.0, 8.0, 12.4, 13.0, '#c'),
           B(-3.0, 12.4, 5.0, 5.0, 13.6, 11.0, '#c'), B(-1.0, 12.4, 6.4, 2.0, 14.2, 9.0, '#a'),
           B(10.0, 9.4, 3.4, 12.0, 10.8, 4.8, '#i'),                                          # the tuyere
           B(12.0, 8.4, 1.4, 22.0, 9.4, 7.0, '#w'), B(12.0, 9.4, 1.8, 21.0, 12.4, 6.6, '#l'),
           B(12.0, 12.4, 1.4, 22.0, 13.4, 7.0, '#w', r=R(22.5, 'z', 12.0, 12.4, 4.2)),
           B(22.0, 12.0, 3.6, 27.0, 13.0, 4.8, '#w'), B(15.0, 0.0, 3.4, 16.4, 8.4, 4.8, '#w'),
           B(-5.0, 4.0, 15.0, -4.2, 11.0, 15.6, '#i'), B(-3.4, 4.0, 15.0, -2.6, 11.0, 15.6, '#i')]   # tongs
    els += drum(22.0, 12.4, 3.4, 0.0, 6.6, '#g', '#t')
    els += [B(19.0, 6.6, 10.6, 25.0, 7.8, 14.2, '#i'), B(20.4, 7.8, 11.4, 23.6, 9.6, 13.4, '#i'),
            B(17.6, 9.6, 10.8, 26.0, 11.6, 14.0, '#i'), B(26.0, 10.0, 11.6, 29.0, 11.2, 13.2, '#i'),
            B(20.0, 11.6, 11.8, 21.0, 12.4, 15.0, '#w'), B(19.2, 11.6, 11.0, 21.8, 13.0, 12.4, '#i')]
    return G.model({'i': IRON, 's': COBBLE, 'c': COAL, 'a': G.NS + 'ash', 'w': SPRUCE, 'l': LEATHER, 'g': LOG,
                    't': LOG_TOP}, els, particle=IRON)


def road_tools(G):
    """The road mender's tools stacked like arms: a shovel, a pick and a rake leaning head to head, a rammer
    standing by, a little heap of setts."""
    els = tilt([B(1.4, 0.0, 7.4, 2.6, 23.0, 8.6, '#w'), B(0.4, 22.0, 6.6, 3.6, 27.0, 9.4, '#i')], R(-22.5, 'z', 2.0, 0.0, 8.0))
    els += tilt([B(13.4, 0.0, 7.4, 14.6, 24.0, 8.6, '#w'), B(10.0, 23.0, 7.4, 18.0, 24.4, 8.6, '#i')], R(22.5, 'z', 14.0, 0.0, 8.0))
    els += tilt([B(7.4, 0.0, 13.4, 8.6, 24.0, 14.6, '#w'), B(4.0, 23.4, 13.4, 12.0, 24.4, 14.6, '#w'),
                 B(4.4, 21.6, 13.6, 5.0, 23.4, 14.4, '#i'), B(7.7, 21.6, 13.6, 8.3, 23.4, 14.4, '#i'),
                 B(11.0, 21.6, 13.6, 11.6, 23.4, 14.4, '#i')], R(-22.5, 'x', 8.0, 0.0, 14.0))
    els += drum(19.0, 3.0, 2.2, 0.0, 4.0, '#i') + [B(18.4, 4.0, 2.4, 19.6, 15.0, 3.6, '#w'), B(16.6, 13.0, 2.6, 21.4, 14.0, 3.4, '#w')]
    for (x, y, z) in ((16.0, 0.0, 9.0), (19.4, 0.0, 9.6), (17.0, 0.0, 12.6), (20.4, 0.0, 13.0), (17.6, 3.0, 10.6), (19.6, 3.0, 12.0)):
        els.append(B(x, y, z, x + 3.0, y + 3.0, z + 3.0, '#s'))
    return G.model({'w': SPRUCE, 'i': IRON, 's': ANDESITE}, els, particle=SPRUCE)


def book_stack(G):
    """Books in two stacks on the ground, a scroll across one, a candle stub in a dish: a hermit's library."""
    els = []
    y = 0.0
    for i, (t, dx, a) in enumerate((('#a', 0.0, 0), ('#b', 0.6, 22.5), ('#c', -0.4, 0), ('#a', 0.4, -22.5), ('#d', 0.0, 0))):
        h = 1.6 + (i % 2) * 0.4
        r = R(a, 'y', 6.0, y, 8.0) if a else None
        els += [B(1.6 + dx, y, 4.0, 10.4 + dx, y + h, 12.0, t, r=r), B(2.0 + dx, y + 0.3, 4.2, 10.6 + dx, y + h - 0.3, 11.8, '#p', r=r)]
        y += h
    els += [B(11.6, 0.0, 2.0, 19.0, 1.8, 9.0, '#c'), B(11.8, 1.8, 2.4, 18.6, 3.4, 8.6, '#b'),
            B(11.0, 3.4, 3.0, 19.6, 4.6, 4.6, '#n'), B(10.6, 3.5, 3.2, 11.0, 4.5, 4.4, '#w'), B(19.6, 3.5, 3.2, 20.0, 4.5, 4.4, '#w')]
    els += drum(15.0, 12.6, 2.2, 0.0, 0.8, '#g') + [B(14.2, 0.8, 11.8, 15.8, 3.0, 13.4, '#p'), B(14.8, 3.0, 12.4, 15.2, 3.5, 12.8, '#k')]
    return G.model({'a': LEATHER, 'b': 'minecraft:block/green_terracotta', 'c': 'minecraft:block/red_terracotta',
                    'd': 'minecraft:block/blue_terracotta', 'p': CREAM, 'n': G.NS + 'note', 'w': DARK, 'g': G.BRASS,
                    'k': COAL}, els, particle=LEATHER)


def toll_box(G):
    """The toll keeper's box on its post: dark oak bound with iron, a slot in the lid, a brass padlock, the
    tariff on a tablet under it."""
    els = [B(6.6, 0.0, 6.6, 9.4, 12.0, 9.4, '#w'), B(5.6, 0.0, 5.6, 10.4, 1.4, 10.4, '#s'),
           B(3.6, 12.0, 4.4, 12.4, 19.0, 11.6, '#d'), B(4.0, 19.0, 4.8, 12.0, 20.0, 11.2, '#d'),
           B(3.4, 12.0, 5.6, 12.6, 20.2, 6.6, '#i'), B(3.4, 12.0, 9.4, 12.6, 20.2, 10.4, '#i'),
           B(6.0, 20.0, 7.7, 10.0, 20.12, 8.3, '#k'), B(7.2, 14.2, 11.6, 8.8, 16.4, 12.4, '#b'),
           B(7.6, 16.4, 11.7, 8.4, 17.4, 12.1, '#i')]
    t = face_box([5.0, 4.6, 9.4], [11.0, 10.0, 9.9], '#w')
    t['faces']['south'] = {'texture': '#t', 'uv': [0, 0, 16, 16]}
    els.append(t)
    return G.model({'w': OAK, 's': COBBLE, 'd': DARK, 'i': IRON, 'b': G.BRASS, 't': G.NS + 'tablet',
                    'k': 'minecraft:block/black_concrete'}, els, particle=DARK)


def toll_bar(G):
    """The turnpike at the Tarn Bridge, standing open: a pivot post with two cheeks, the bar in red and white swung
    up, its stone counterweight down, the rest post across the way. Three blocks wide."""
    up = R(45, 'z', -12.4, 14.4, 8.0)
    els = [B(-14.4, 0.0, 5.6, -10.4, 1.6, 10.4, '#s'), B(-14.0, 1.6, 5.8, -10.8, 18.0, 6.9, '#w'),
           B(-14.0, 1.6, 9.1, -10.8, 18.0, 10.2, '#w'), B(-13.0, 13.8, 5.4, -11.8, 15.0, 10.6, '#i')]
    bar = tiled([-16.0, 13.4, 7.1], [32.0, 15.4, 8.9], '#b')
    for e in bar:
        for f in ('north', 'south', 'up', 'down'):
            e['faces'][f]['uv'] = [0, 0, 16, 16]
    els += tilt(bar + [B(-16.0, 9.6, 6.4, -13.6, 13.4, 9.6, '#s'), B(30.0, 9.0, 7.7, 30.6, 13.4, 8.3, '#r')], up)
    els += [B(27.6, 0.0, 6.8, 30.0, 12.0, 9.2, '#w'), B(27.2, 12.0, 6.4, 28.2, 15.0, 9.6, '#w'),
            B(29.4, 12.0, 6.4, 30.4, 15.0, 9.6, '#w'), B(27.0, 0.0, 6.2, 30.6, 1.4, 9.8, '#s')]
    return G.model({'w': OAK, 's': COBBLE, 'i': IRON, 'b': G.NS + 'tollbar', 'r': G.ROPE}, els, particle=OAK)


def hitch_rail(G):
    """A hitching rail: two posts, a worn rail, a halter rope tied off, a pail of water at its foot. Two blocks."""
    els = [B(-7.0, 0.0, 6.8, -4.6, 13.0, 9.2, '#w'), B(20.6, 0.0, 6.8, 23.0, 13.0, 9.2, '#w')]
    els += lying(-8.0, 24.0, 11.2, 8.0, 1.3, '#l', '#t')
    els += [B(3.6, 9.6, 6.4, 5.6, 12.8, 9.6, '#r'), B(4.2, 2.0, 9.4, 5.0, 10.0, 10.0, '#r')]
    els += cask(15.0, 12.0, 2.6, 0.0, 5.4, '#p', '#i', '#a')
    return G.model({'w': SPRUCE, 'l': LOG, 't': LOG_TOP, 'r': G.ROPE, 'p': PLANK, 'i': IRON,
                    'a': G.NS + 'trough_water'}, els, particle=SPRUCE)


def shield_heap(G):
    """Shields thrown down where the line broke: three round ones and a kite shield, a snapped spear across them."""
    els = round_flat(2.0, 8.0, 6.0, 0.0, 1.2, '#a', '#i')
    els += round_flat(13.0, 5.0, 5.6, 0.6, 1.8, '#b', '#i', R(22.5, 'z', 13.0, 0.6, 5.0))
    els += round_flat(9.0, 13.6, 5.4, 1.0, 2.2, '#c', '#i', R(-22.5, 'x', 9.0, 1.0, 13.6))
    k = flat(16.0, 9.0, 23.0, 21.0, 0.0, 1.0, '#k', '#i', (16.0, 9.0, 23.0, 21.0))
    k['rotation'] = R(22.5, 'y', 19.5, 0.0, 15.0)
    els += [k, B(-6.0, 2.2, 9.0, 16.0, 3.2, 10.0, '#w', r=R(22.5, 'y', 5.0, 2.2, 9.5)),
            B(18.0, 0.0, 2.0, 26.0, 1.0, 3.0, '#w', r=R(-22.5, 'y', 22.0, 0.0, 2.5)), B(25.4, 0.0, 1.6, 28.4, 0.8, 3.2, '#i')]
    return G.model({'a': G.NS + 'shield_red', 'b': G.NS + 'shield_blue', 'c': G.NS + 'shield_green',
                    'k': G.NS + 'crest_king', 'i': IRON, 'w': SPRUCE}, els, particle=IRON)


def bucket(G):
    """A wooden pail, its rope coiled beside it."""
    els = cask(7.0, 8.0, 3.2, 0.0, 6.6, '#p', '#i', '#a')
    els += [B(3.6, 6.6, 7.7, 4.2, 10.4, 8.3, '#i'), B(9.8, 6.6, 7.7, 10.4, 10.4, 8.3, '#i'), B(3.6, 10.0, 7.7, 10.4, 10.6, 8.3, '#i')]
    els += octo(B(11.0, 0.0, 9.6, 15.4, 1.6, 14.0, '#r', uv=[0, 0, 16, 16]), [13.2, 0.0, 11.8])
    return G.model({'p': PLANK, 'i': IRON, 'a': G.NS + 'trough_water', 'r': G.ROPE}, els, particle=PLANK)


# -------------------------------------------------------------------------------------- the Crypt and old things
def bones(G):
    """An ossuary's stack: long bones laid end out in two courses, a row of skulls on them, more bones, a skull on
    top. Two blocks wide."""
    els = []
    for row in range(2):
        for i in range(10):
            x = -7.0 + i * 3.0 + (row % 2) * 1.4
            if x + 2.6 > 23.6:
                continue
            els.append(face_box([x, row * 2.8, 3.0], [x + 2.6, row * 2.8 + 2.6, 12.6], '#b', {'south': ('#e', [4, 4, 12, 12])}))
    for i, x in enumerate((-6.0, -0.4, 5.2, 10.8, 16.4)):
        els.append(face_box([x, 5.6, 6.4], [x + 4.6, 10.2, 12.2], '#b', {'south': ('#f', [0, 0, 16, 16])}))
    for i in range(8):
        x = -6.0 + i * 3.4
        els.append(face_box([x, 10.2, 4.0], [x + 2.4, 12.4, 12.0], '#b', {'south': ('#e', [4, 4, 12, 12])}))
    els.append(face_box([5.6, 12.4, 6.0], [10.4, 17.0, 11.8], '#b', {'south': ('#f', [0, 0, 16, 16])}))
    return G.model({'b': BONE, 'e': 'minecraft:block/bone_block_top', 'f': G.NS + 'bone_face'}, els, particle=BONE)


def troll_bones(G):
    """What the Bridge Troll left of the last one: a great skull with its tusks, a spine, five ribs standing out of
    the moss. Three blocks long (along x)."""
    els = [face_box([-14.0, 0.0, 2.0], [-1.0, 11.0, 14.0], '#b', {'west': ('#f', [0, 0, 16, 16])}),
           B(-15.0, 7.4, 1.6, -11.0, 9.4, 14.4, '#b'), B(-16.0, 0.0, 3.6, -13.0, 3.0, 12.4, '#b'),
           B(-16.0, 2.0, 3.0, -14.8, 7.0, 4.2, '#b', r=R(22.5, 'z', -15.4, 2.0, 3.6)),
           B(-16.0, 2.0, 11.8, -14.8, 7.0, 13.0, '#b', r=R(22.5, 'z', -15.4, 2.0, 12.4)),
           B(-1.0, 8.0, 6.6, 31.0, 10.6, 9.4, '#b'), B(-8.0, 0.0, 1.0, 2.0, 1.6, 4.0, '#m'), B(10.0, 0.0, 12.0, 22.0, 1.4, 15.6, '#m')]
    for i, x in enumerate((3.0, 9.0, 15.0, 21.0, 27.0)):
        h = 12.0 - i * 1.4
        els += [B(x, 0.0, 1.6, x + 1.8, h, 3.4, '#b'), B(x, h - 1.8, 1.6, x + 1.8, h, 8.0, '#b'),
                B(x, 0.0, 12.6, x + 1.8, h - (3.0 if i % 2 else 0.0), 14.4, '#b')]
        if i % 2 == 0:
            els.append(B(x, h - 1.8, 8.0, x + 1.8, h, 14.4, '#b'))
    return G.model({'b': BONE, 'f': G.NS + 'bone_face', 'm': 'minecraft:block/moss_block'}, els, particle=BONE)


def tomb_effigy(G):
    """The King on his tomb: a figure in stone lying along x, head to the left on a pillow, hands on the hilt of
    his sword, a tarnished crown. Three blocks long."""
    S, D = '#s', '#d'
    els = tiled([-15.0, 0.0, 2.0], [31.0, 1.4, 14.0], D)
    els += [B(-14.0, 1.4, 3.4, -4.0, 3.2, 12.6, D), B(-11.4, 3.2, 5.2, -5.4, 7.6, 10.8, S),
            B(-12.0, 5.4, 4.8, -9.8, 8.6, 11.2, '#g'), B(-5.4, 1.4, 5.6, -3.6, 5.0, 10.4, S),
            B(-3.6, 1.4, 3.4, 12.0, 6.0, 12.6, S), B(12.0, 1.4, 4.0, 24.0, 5.2, 12.0, S),
            B(24.0, 1.4, 4.6, 28.0, 4.4, 11.4, S), B(27.0, 1.4, 5.0, 29.4, 7.0, 11.0, S),
            B(2.6, 6.0, 6.2, 6.6, 7.2, 9.8, S), B(-2.0, 4.4, 2.6, 5.0, 6.4, 4.2, S), B(-2.0, 4.4, 11.8, 5.0, 6.4, 13.4, S),
            B(6.6, 6.0, 7.5, 26.0, 6.6, 8.5, D), B(5.4, 6.0, 5.4, 6.6, 7.0, 10.6, D), B(1.4, 6.2, 7.3, 2.6, 7.2, 8.7, '#g'),
            B(29.4, 1.4, 4.6, 31.0, 5.6, 11.4, D)]
    return G.model({'s': ANDESITE, 'd': SMOOTH, 'g': G.BRONZE}, els, particle=ANDESITE)


def offering_bowl(G):
    """An offering bowl of stone: a foot, a shallow bowl, coin in it, a flower, a stub of candle, a little water."""
    els = drum(8.0, 8.0, 3.2, 0.0, 1.4, '#s') + drum(8.0, 8.0, 1.8, 1.4, 3.0, '#s')
    els += octo(B(2.6, 3.0, 2.6, 13.4, 6.0, 13.4, '#s'), [8.0, 3.0, 8.0])
    els += octo(B(3.8, 5.6, 3.8, 12.2, 6.1, 12.2, '#a', uv=[0, 0, 16, 16]), [8.0, 5.6, 8.0])
    els += [B(5.0, 6.1, 5.4, 6.6, 6.5, 7.0, '#g'), B(6.4, 6.1, 6.6, 8.0, 6.7, 8.2, '#g'), B(9.4, 6.1, 9.6, 10.8, 6.5, 11.0, '#g'),
            B(9.0, 6.1, 5.0, 10.4, 8.4, 6.4, '#c'), B(9.5, 8.4, 5.5, 9.9, 8.9, 5.9, '#k'),
            B(4.6, 6.1, 9.4, 7.6, 6.5, 10.0, '#l'), B(4.0, 6.1, 8.8, 5.6, 7.3, 10.4, '#r')]
    return G.model({'s': ANDESITE, 'a': G.NS + 'trough_water', 'g': G.NS + 'gilt', 'c': CREAM, 'k': COAL,
                    'l': 'minecraft:block/moss_block', 'r': RED}, els, particle=ANDESITE)


def baskets(G):
    """The forager's baskets: two full of caps, red and brown, a third tipped with its mushrooms rolled out."""
    els = octo(B(-5.0, 0.0, 3.6, 4.0, 6.6, 12.6, '#k', uv=[0, 0, 16, 12]), [-0.5, 0.0, 8.1])
    els += octo(B(6.6, 0.0, 5.0, 14.2, 5.6, 12.6, '#k', uv=[0, 0, 16, 12]), [10.4, 0.0, 8.8])
    for (x, z, s, t) in ((-3.6, 5.4, 3.4, '#r'), (-0.4, 8.4, 3.0, '#b'), (-3.0, 9.0, 2.6, '#r'), (0.4, 5.0, 2.4, '#b')):
        els += [B(x, 6.6, z, x + s, 8.2, z + s, t), B(x + s / 2 - 0.5, 6.0, z + s / 2 - 0.5, x + s / 2 + 0.5, 6.6, z + s / 2 + 0.5, '#c')]
    for (x, z, s, t) in ((7.6, 6.2, 3.2, '#b'), (10.4, 8.8, 2.8, '#b'), (8.2, 9.6, 2.2, '#r')):
        els += [B(x, 5.6, z, x + s, 7.0, z + s, t)]
    els += octo(B(16.0, 0.0, 2.0, 22.6, 5.0, 8.6, '#k', uv=[0, 0, 16, 12], r=None), [19.3, 0.0, 5.3])
    for (x, z, s, t) in ((17.0, 10.0, 3.0, '#r'), (21.0, 12.0, 2.6, '#b'), (14.6, 12.6, 2.2, '#r')):
        els += [B(x, 1.0, z, x + s, 2.4, z + s, t), B(x + s / 2 - 0.5, 0.0, z + s / 2 - 0.5, x + s / 2 + 0.5, 1.0, z + s / 2 + 0.5, '#c')]
    return G.model({'k': G.NS + 'wicker', 'r': 'minecraft:block/red_mushroom_block', 'b': 'minecraft:block/brown_mushroom_block',
                    'c': 'minecraft:block/mushroom_stem'}, els, particle=G.NS + 'wicker')


def pack(G):
    """A forager's pack set down: a frame of sticks, the sack strapped to it, a blanket roll on top, a black pot
    hung on the side, the staff leaning against it."""
    els = [B(3.0, 0.0, 5.6, 4.2, 19.0, 6.8, '#w'), B(11.8, 0.0, 5.6, 13.0, 19.0, 6.8, '#w'),
           B(3.0, 4.0, 5.4, 13.0, 5.0, 6.6, '#w'), B(3.0, 15.0, 5.4, 13.0, 16.0, 6.6, '#w'),
           B(3.6, 1.0, 6.8, 12.4, 14.6, 12.6, '#b'), B(4.6, 14.6, 7.4, 11.4, 16.0, 12.0, '#b'),
           B(3.2, 6.0, 6.6, 12.8, 7.0, 12.8, '#l'), B(3.2, 11.0, 6.6, 12.8, 12.0, 12.8, '#l'),
           B(13.0, 5.0, 8.0, 16.4, 8.6, 11.4, '#i'), B(13.6, 8.6, 8.6, 15.8, 9.2, 10.8, '#i'),
           B(14.4, 9.2, 9.5, 15.0, 11.6, 9.9, '#i'),
           B(-0.6, 0.0, 3.0, 0.6, 27.0, 4.2, '#w', r=R(-22.5, 'z', 0.0, 0.0, 3.6))]
    els += lying(2.0, 14.0, 18.4, 9.4, 2.4, '#r', '#r')
    return G.model({'w': SPRUCE, 'b': G.NS + 'burlap', 'l': LEATHER, 'i': IRON, 'r': 'minecraft:block/green_wool'}, els,
                   particle=G.NS + 'burlap')


# -------------------------------------------------------------------------------------------------------- build
def name_plate(G, style):
    """A name on the island (the base models; a child per name swaps the lettering). Stone: a tablet let into a wall
    or a parapet (the wall behind it at z = 0) between two moulded ledges. Board: an oak board with an iron-bound
    frame hanging on two chains from what is over its cell, lettered on both faces. Plank: the same board standing
    on two pegs on a timber bridge's rail. A block wide, half a block high."""
    if style == 'plank':
        e = face_box([0.0, 2.0, 7.2], [16.0, 10.0, 8.8], '#w')
        e['faces']['south'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
        e['faces']['north'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
        els = [e, B(-0.5, 10.0, 6.9, 16.5, 11.0, 9.1, '#w'), B(2.4, 0.0, 7.3, 3.8, 2.0, 8.7, '#w'),
               B(12.2, 0.0, 7.3, 13.6, 2.0, 8.7, '#w'), B(-0.3, 1.4, 7.0, 16.3, 2.0, 9.0, '#w')]
        return G.model({'w': DARK, 't': G.NS + 'name_bridge_tarn'}, els, particle=DARK)
    if style == 'stone':
        e = face_box([0.0, 4.0, 0.0], [16.0, 12.0, 1.0], '#s')
        e['faces']['south'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
        els = [e, B(-0.5, 12.0, 0.0, 16.5, 13.0, 1.5, '#s'), B(-0.5, 3.0, 0.0, 16.5, 4.0, 1.5, '#s'),
               B(-0.2, 2.4, 0.0, 16.2, 3.0, 1.0, '#s')]
        return G.model({'s': SMOOTH, 't': G.NS + 'name_watch'}, els, particle=SMOOTH)
    e = face_box([0.0, 2.6, 7.3], [16.0, 10.6, 8.7], '#w')
    e['faces']['south'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
    e['faces']['north'] = {'texture': '#t', 'uv': [0, 0, 16, 8]}
    els = [e, B(-0.4, 10.6, 7.1, 16.4, 11.4, 8.9, '#i'), B(-0.4, 1.8, 7.1, 16.4, 2.6, 8.9, '#i'),
           B(2.2, 11.4, 7.6, 3.0, 16.0, 8.4, '#i'), B(13.0, 11.4, 7.6, 13.8, 16.0, 8.4, '#i'),
           B(1.9, 12.6, 7.3, 3.3, 13.4, 8.7, '#i'), B(12.7, 12.6, 7.3, 14.1, 13.4, 8.7, '#i')]
    return G.model({'w': DARK, 'i': IRON, 't': G.NS + 'name_leap_miner'}, els, particle=DARK)


def hoist_hook(G):
    """What hangs on a hoist's chain when nothing is on it: a strapped wooden block and its iron hook."""
    I = '#i'
    els = [B(7.5, 13.0, 7.5, 8.5, 16.0, 8.5, I), B(6.2, 8.6, 6.8, 9.8, 13.0, 9.2, '#w'),
           B(5.9, 10.2, 6.5, 10.1, 11.4, 9.5, I), B(7.5, 5.0, 7.5, 8.5, 8.6, 8.5, I),
           B(7.5, 2.6, 7.5, 8.5, 5.0, 8.5, I), B(7.5, 1.6, 7.5, 10.6, 2.6, 8.5, I),
           B(9.6, 2.6, 7.5, 10.6, 4.6, 8.5, I)]
    return G.model({'w': TAR, 'i': IRON}, els, particle=IRON)


def sling_load(G):
    """A case going up on the hoist: the hook, two falls of rope down to a sling round a packing case a block
    below, a sack roped on top of it."""
    I = '#i'
    els = [B(7.5, 12.0, 7.5, 8.5, 16.0, 8.5, I), B(6.6, 9.8, 7.0, 9.4, 12.0, 9.0, I)]
    els += crate(2.0, -9.0, 2.6, 12.0, 9.6, 10.8)
    els += [B(3.8, -9.3, 2.2, 4.6, 0.9, 13.8, '#r'), B(11.4, -9.3, 2.2, 12.2, 0.9, 13.8, '#r'),
            B(7.6, 0.4, 7.6, 8.4, 10.4, 8.4, '#r', r=R(22.5, 'z', 8.0, 10.4, 8.0)),
            B(7.6, 0.4, 7.6, 8.4, 10.4, 8.4, '#r', r=R(-22.5, 'z', 8.0, 10.4, 8.0)),
            B(5.2, 0.6, 4.2, 10.8, 3.4, 9.4, '#b')]
    return G.model({'p': PLANK, 'd': DARK, 'i': IRON, 'r': G.ROPE, 'b': G.NS + 'burlap'}, els, particle=PLANK)


def long_saw(G):
    """The pit saw alone, for a log built of blocks: the blade standing in the kerf through the log's cell (the log
    runs along x), the tiller a block over it, the box handle a block down in the pit, a wedge in the cut."""
    els = [B(6.0, -14.0, 7.85, 10.0, 30.0, 8.15, '#s'),
           B(7.4, 30.0, 4.6, 8.6, 31.2, 11.4, '#w'), B(7.5, 28.0, 7.4, 8.5, 30.0, 8.6, '#i'),
           B(7.4, -15.4, 5.2, 8.6, -14.2, 10.8, '#w'),
           B(12.0, 16.0, 7.2, 14.4, 18.0, 8.8, '#w', r=R(22.5, 'z', 13.2, 16.0, 8.0))]
    return G.model({'s': STEEL, 'w': SPRUCE, 'i': IRON}, els, particle=STEEL)


# ------------------------------------------------------------------------------------ the life of the streets
def awning(G):
    """A shop's awning (the base model; a child per cloth): striped canvas on a rod along the wall (z = 0), sloping
    out over the window on two iron stays, a scalloped valance at its outer edge. Three blocks wide."""
    els = tiled([-16.0, 13.2, 0.0], [32.0, 14.4, 1.2], '#w')
    rot = R(22.5, 'x', 8.0, 13.8, 0.6)
    for x0 in (-16.0, 0.0, 16.0):
        c = face_box([x0, 13.6, 0.6], [x0 + 16.0, 14.0, 18.2], '#c', rot=rot)
        for f in ('up', 'down'):
            c['faces'][f] = {'texture': '#c', 'uv': [0, 0, 16, 12]}
        for f in ('north', 'south', 'east', 'west'):
            c['faces'][f] = {'texture': '#c', 'uv': [0, 0, 16, 0.5] if f in ('north', 'south') else [0, 0, 0.5, 12]}
        els.append(c)
        v = sprite_z(x0, 3.9, x0 + 16.0, 7.4, 16.9, '#c', uv=(0, 11, 16, 16))
        v['shade'] = True
        els.append(v)
    for x in (-15.6, 30.9):
        els += [B(x, 6.6, 0.0, x + 0.7, 7.3, 16.8, '#i'), B(x, 6.6, 0.0, x + 0.7, 13.4, 0.7, '#i')]
    return G.model({'w': DARK, 'i': IRON, 'c': G.NS + 'awning_red'}, els, particle=DARK)


def _line(sag=3.0):
    """A line hung between two walls, three blocks long along x and sagging in the middle: (rope pieces, y at x)."""
    def y_at(x):
        return 14.0 - sag * (1.0 - ((x - 8.0) / 24.0) ** 2)
    els = []
    for k in range(8):
        x0 = -16.0 + k * 6.0
        y = y_at(x0 + 3.0)
        els.append(B(x0, y - 0.3, 7.7, x0 + 6.0, y + 0.3, 8.3, '#r'))
    return els, y_at


def bunting(G):
    """A line of pennants across a street: twelve small flags in the town's four colours. Three blocks long along
    x; hung between two houses and scaled to the street's width."""
    els, y_at = _line()
    for k in range(12):
        x = -14.0 + k * 4.0
        y = y_at(x) - 0.3
        c = k % 4
        els.append(sprite_z(x - 1.7, y - 5.0, x + 1.7, y, 8.0, '#c', uv=(c * 4, 0, c * 4 + 4, 6)))
    return G.model({'r': G.ROPE, 'c': G.NS + 'bunting'}, els, particle=G.ROPE)


def laundry(G):
    """A washing line across a lane: a sheet, a shirt, breeches, a towel, a smock. Three blocks long along x."""
    els, y_at = _line(2.4)
    for (x0, x1, drop, uv) in ((-14.0, -5.0, 9.5, (0, 0, 5, 8)), (-3.0, 4.0, 7.5, (5, 0, 11, 8)),
                               (6.0, 12.0, 8.5, (11, 0, 16, 8)), (14.0, 20.5, 7.0, (0, 8, 5, 16)),
                               (22.5, 30.5, 9.0, (5, 8, 11, 16))):
        y = min(y_at(x0), y_at(x1)) - 0.2
        els.append(sprite_z(x0, y - drop, x1, y, 8.0, '#c', uv=uv))
    return G.model({'r': G.ROPE, 'c': G.NS + 'laundry'}, els, particle=G.ROPE)


def _blooms(spots, y, size=6.0):
    els = []
    for (x, z, tex) in spots:
        els += [sprite_z(x - size / 2, y, x + size / 2, y + size, z, tex),
                sprite_x(z - size / 2, y, z + size / 2, y + size, x, tex)]
    return els


def flower_trough(G):
    """A stone trough of flowers before a house: cut stone with a rim, earth, a row of blooms and a little green.
    Two blocks wide."""
    els = [B(-6.0, 0.0, 3.4, 22.0, 5.0, 12.6, '#s'), B(-6.6, 5.0, 2.8, 22.6, 6.2, 4.2, '#s'),
           B(-6.6, 5.0, 11.8, 22.6, 6.2, 13.2, '#s'), B(-6.6, 5.0, 4.2, -5.2, 6.2, 11.8, '#s'),
           B(21.2, 5.0, 4.2, 22.6, 6.2, 11.8, '#s'), B(-5.2, 5.0, 4.2, 21.2, 5.7, 11.8, '#e'),
           B(-7.0, 0.0, 2.6, -4.6, 1.4, 13.4, '#k'), B(20.6, 0.0, 2.6, 23.0, 1.4, 13.4, '#k')]
    els += [B(-3.0, 5.7, 5.2, 2.0, 8.2, 10.6, '#l'), B(13.0, 5.7, 5.6, 18.6, 7.8, 10.4, '#l'),
            B(5.0, 5.7, 5.8, 9.6, 7.2, 10.2, '#l')]
    els += _blooms(((-3.2, 8.2, '#a'), (1.4, 7.4, '#b'), (5.6, 8.6, '#c'), (10.2, 7.6, '#a'), (14.6, 8.4, '#d'),
                    (19.0, 7.6, '#b')), 6.4)
    return G.model({'s': ANDESITE, 'k': STONE, 'e': 'minecraft:block/dirt', 'l': 'minecraft:block/azalea_leaves',
                    'a': 'minecraft:block/poppy', 'b': 'minecraft:block/cornflower',
                    'c': 'minecraft:block/oxeye_daisy', 'd': 'minecraft:block/dandelion'}, els, particle=ANDESITE)


def _tub(x, z, r=5.4, h=6.4):
    els = drum(x, z, r, 0.0, h, '#p', '#e')
    for y in (0.8, h - 1.8):
        els += octo(B(x - r - 0.3, y, z - r - 0.3, x + r + 0.3, y + 0.9, z + r + 0.3, '#i'), [x, y, z])
    return els


def tub_bush(G):
    """A wooden tub with a flowering shrub, clipped round."""
    els = _tub(8.0, 8.0)
    els += [B(2.6, 6.4, 2.6, 13.4, 13.0, 13.4, '#l'), B(4.2, 13.0, 4.2, 11.8, 16.6, 11.8, '#l'),
            B(1.4, 8.2, 4.4, 14.6, 11.6, 11.6, '#l'), B(4.4, 8.2, 1.4, 11.6, 11.6, 14.6, '#l')]
    return G.model({'p': PLANK, 'i': IRON, 'e': 'minecraft:block/dirt',
                    'l': 'minecraft:block/flowering_azalea_leaves'}, els, particle=PLANK)


def tub_tree(G):
    """A wooden tub with a small clipped tree: a bare stem and a round head. The pride of a doorway."""
    els = _tub(8.0, 8.0, 5.0, 6.0)
    els += [B(7.2, 6.0, 7.2, 8.8, 16.0, 8.8, '#t')]
    els += [B(3.0, 15.0, 3.0, 13.0, 26.0, 13.0, '#l'), B(4.6, 26.0, 4.6, 11.4, 28.6, 11.4, '#l'),
            B(1.6, 17.4, 4.6, 14.4, 23.6, 11.4, '#l'), B(4.6, 17.4, 1.6, 11.4, 23.6, 14.4, '#l'),
            B(4.4, 13.6, 4.4, 11.6, 15.0, 11.6, '#l')]
    return G.model({'p': PLANK, 'i': IRON, 'e': 'minecraft:block/dirt', 't': LOG,
                    'l': 'minecraft:block/azalea_leaves'}, els, particle=PLANK)


def pots(G):
    """A potter's ware set down: a tall jar, a wide crock with its lid, a small jug."""
    els = drum(1.0, 8.6, 4.2, 0.0, 9.6, '#a') + drum(1.0, 8.6, 2.4, 9.6, 12.0, '#a') + drum(1.0, 8.6, 3.0, 12.0, 13.0, '#a')
    els += drum(11.4, 6.0, 4.8, 0.0, 6.6, '#b') + drum(11.4, 6.0, 5.2, 6.6, 7.6, '#c') + [B(10.6, 7.6, 5.2, 12.2, 8.6, 6.8, '#c')]
    els += drum(9.0, 13.6, 2.6, 0.0, 5.2, '#c') + drum(9.0, 13.6, 1.5, 5.2, 6.8, '#c') + [
        B(11.2, 2.0, 13.1, 12.6, 5.6, 14.1, '#c')]
    return G.model({'a': 'minecraft:block/terracotta', 'b': 'minecraft:block/brown_terracotta',
                    'c': 'minecraft:block/white_terracotta'}, els, particle='minecraft:block/terracotta')


def one_cask(G):
    """One cask standing by a door, its bung in and a dipper on its head."""
    els = cask(8.0, 8.0, 5.2, 0.0, 13.4)
    els += [B(6.0, 13.4, 9.0, 11.6, 14.2, 10.2, '#w'), B(10.2, 13.4, 8.4, 12.2, 15.4, 10.8, '#w'),
            B(7.2, 6.0, 13.0, 8.8, 7.6, 14.6, '#w')]
    return G.model({'p': PLANK, 'i': IRON, 't': 'minecraft:block/barrel_top', 'w': SPRUCE}, els, particle=PLANK)


def one_case(G):
    """One packing case with a smaller one on it askew and a sack leaning against it."""
    els = crate(0.0, 0.0, 2.6, 12.0, 10.4, 11.0)
    els += crate(1.6, 10.6, 4.0, 8.0, 6.4, 7.6, r=R(22.5, 'y', 5.6, 10.6, 7.8))
    els += [B(12.4, 0.0, 4.6, 17.6, 7.4, 11.4, '#b', r=R(-22.5, 'z', 12.4, 0.0, 8.0)),
            B(10.9, 7.0, 6.6, 12.9, 8.6, 9.4, '#r')]
    return G.model({'p': PLANK, 'd': DARK, 'b': G.NS + 'burlap', 'r': G.ROPE}, els, particle=PLANK)


def rope_coil(G):
    """A hawser coiled down on the quay: three turns and its end."""
    els = ring('y', 8.0, 8.0, 6.6, 4.4, 0.0, 2.2, '#r') + ring('y', 8.0, 8.0, 6.0, 3.8, 2.2, 4.3, '#r')
    els += ring('y', 8.0, 8.0, 5.4, 3.4, 4.3, 6.2, '#r')
    els += [B(13.4, 0.0, 9.0, 20.0, 1.8, 10.8, '#r', r=R(22.5, 'y', 13.4, 0.0, 9.9))]
    return G.model({'r': G.ROPE}, els, particle=G.ROPE)


# --------------------------------------------------------------------------------------------- the harbour's own
# (2026-12-17) Robb on the bay: the block-built dinghies go, "durch props wenn dann ersetzen"; and the harbour's
# houses and stalls want a use you can see. So: one hull drawn three ways (moored, pulled up and being caulked,
# upside down on trestles), the lighter under the Great Crane, the fishers' fire, nets on poles, the sail loft's,
# the cooper's and the ropewalk's work, the three market stalls' wares, a table in the tavern's yard, a rack of oars.
def _mirror(els):
    """The same pieces on the other side of a boat's middle (x -> 16 - x)."""
    out = []
    for e in els:
        f, t = e['from'], e['to']
        m = {'from': [round(16.0 - t[0], 3), f[1], f[2]], 'to': [round(16.0 - f[0], 3), t[1], t[2]],
             'faces': {{'east': 'west', 'west': 'east'}.get(k, k): dict(v) for k, v in e['faces'].items()}}
        if 'rotation' in e:
            r, o = e['rotation'], e['rotation']['origin']
            m['rotation'] = {'angle': -r['angle'] if r['axis'] in ('y', 'z') else r['angle'], 'axis': r['axis'],
                             'origin': [round(16.0 - o[0], 3), o[1], o[2]]}
        if 'shade' in e:
            m['shade'] = e['shade']
        out.append(m)
    return out


def _shift(els, dy):
    """The same pieces raised by dy."""
    for e in els:
        e['from'][1] = round(e['from'][1] + dy, 3)
        e['to'][1] = round(e['to'][1] + dy, 3)
        if 'rotation' in e:
            e['rotation'] = dict(e['rotation'], origin=[e['rotation']['origin'][0],
                                                        round(e['rotation']['origin'][1] + dy, 3),
                                                        e['rotation']['origin'][2]])
    return els


def _upturn(els, h):
    """The same pieces turned upside down about the height h / 2 (y -> h - y): a boat keel up."""
    out = []
    for e in els:
        f, t = e['from'], e['to']
        m = {'from': [f[0], round(h - t[1], 3), f[2]], 'to': [t[0], round(h - f[1], 3), t[2]], 'faces': {}}
        for k, v in e['faces'].items():
            v = dict(v)
            if k not in ('up', 'down'):
                u0, v0, u1, v1 = v['uv']
                v['uv'] = [u0, v1, u1, v0]
            m['faces'][{'up': 'down', 'down': 'up'}.get(k, k)] = v
        if 'rotation' in e:
            r, o = e['rotation'], e['rotation']['origin']
            m['rotation'] = {'angle': -r['angle'] if r['axis'] in ('x', 'z') else r['angle'], 'axis': r['axis'],
                             'origin': [o[0], round(h - o[1], 3), o[2]]}
        if 'shade' in e:
            m['shade'] = e['shade']
        out.append(m)
    return out


def _hull(kind='moored'):
    """A clinker-built rowing boat, bow to +z, the foot of its keel at y = -1, about 2.6 blocks long and 0.85 wide at
    scale 1: two strakes a side, the upper lapping over the lower, a dark gunwale whose sheer rises in steps to the
    raked stem and the small wineglass transom. kind 'moored': ribs, floor, thwarts, the oars shipped, the painter
    coiled; 'beached': ribs, floor and thwarts, a new plank let into the lower strake; 'bare': thwarts only (a boat
    keel up shows no more). Textures: #s lower strakes, #b upper strake and transom (the boat's colour), #g gunwale,
    keel and stem, #w ribs and bottom, #f floor, #t thwarts, #o oars, #r rope, #n the new plank."""
    l2, l1, ls = 14.1, 11.0, 8.66
    bow2, bow1 = R(22.5, 'y', 1.6, 5.4, 16.0), R(22.5, 'y', 2.8, 2.3, 16.0)
    st2, st1 = R(-22.5, 'y', 1.6, 5.4, -2.0), R(-22.5, 'y', 2.8, 2.3, -2.0)
    zb, zc, ze = 16.0 + 0.45 * l2, 16.0 + 0.75 * l2, 16.0 + l2
    za, zm = -2.0 - ls, -2.0 - 0.5 * ls
    side = tiled([2.8, 0.4, -2.0], [4.0, 4.2, 16.0], '#s') + tiled([1.6, 3.8, -2.0], [2.8, 7.0, 16.0], '#b')
    side += tiled([1.2, 7.0, -2.0], [3.0, 7.8, 16.0], '#g')
    side += [B(1.6, 3.8, 16.0, 2.8, 7.0, ze, '#b', r=bow2), B(1.6, 7.0, zb, 2.8, 7.9, zc, '#b', r=bow2),
             B(1.6, 7.0, zc, 2.8, 8.9, ze, '#b', r=bow2), B(1.2, 7.0, 16.0, 3.0, 7.8, zb, '#g', r=bow2),
             B(1.2, 7.9, zb, 3.0, 8.7, zc, '#g', r=bow2), B(1.2, 8.9, zc, 3.0, 9.7, ze, '#g', r=bow2),
             B(2.8, 0.4, 16.0, 4.0, 4.2, 16.0 + l1, '#s', r=bow1)]
    side += [B(1.6, 3.8, za, 2.8, 7.0, -2.0, '#b', r=st2), B(1.6, 7.0, za, 2.8, 7.8, zm, '#b', r=st2),
             B(1.2, 7.0, zm, 3.0, 7.8, -2.0, '#g', r=st2), B(1.2, 7.8, za, 3.0, 8.6, zm, '#g', r=st2),
             B(2.8, 0.4, za, 4.0, 4.2, -2.0, '#s', r=st1)]
    if kind != 'bare':
        for z in (0.2, 7.4, 14.6):                                    # ribs
            side += [B(4.0, 1.0, z, 4.6, 4.2, z + 0.7, '#w'), B(2.8, 4.2, z, 3.4, 7.0, z + 0.7, '#w')]
    if kind == 'moored':
        side += [B(1.8, 7.8, 6.2, 2.4, 9.4, 6.8, '#g'), B(1.8, 7.8, 8.6, 2.4, 9.4, 9.2, '#g')]   # thole pins
    els = side + _mirror(side)
    if kind == 'beached':
        els[0]['faces'] = {k: dict(v, texture='#n') for k, v in els[0]['faces'].items()}
    # the bottom: midships, two halves turning in at each end (a hair apart in height), the gaps between them
    els += tiled([4.0, 0.0, -2.0], [12.0, 1.0, 16.0], '#w')
    els += [B(4.0, 0.0, 16.0, 6.4, 1.0, 23.8, '#w', r=R(22.5, 'y', 4.0, 0.5, 16.0)),
            B(9.6, 0.03, 16.0, 12.0, 0.97, 23.8, '#w', r=R(-22.5, 'y', 12.0, 0.5, 16.0)),
            B(4.0, 0.0, za, 6.0, 1.0, -2.0, '#w', r=R(-22.5, 'y', 4.0, 0.5, -2.0)),
            B(10.0, 0.03, za, 12.0, 0.97, -2.0, '#w', r=R(22.5, 'y', 12.0, 0.5, -2.0)),
            B(6.4, 0.06, 15.0, 9.6, 0.94, 19.6, '#w'), B(5.8, 0.06, -6.8, 10.2, 0.94, -1.2, '#w')]
    # keel, forefoot and the raked stem; the transom, its cap and the heel
    els += tiled([7.2, -1.0, -8.6], [8.8, 0.0, 21.6], '#g')
    els += [B(7.1, -1.0, 21.6, 8.9, 1.4, 26.6, '#g'), B(7.0, 0.0, 25.0, 9.0, 11.4, 27.0, '#g', r=R(22.5, 'x', 8.0, 0.0, 26.0)),
            B(5.8, 0.4, -10.4, 10.2, 3.8, -9.4, '#s'), B(4.6, 3.8, -10.4, 11.4, 8.6, -9.4, '#b'),
            B(4.4, 8.6, -10.6, 11.6, 9.2, -9.2, '#g'), B(7.0, -1.0, -10.6, 9.0, 0.4, -8.6, '#g')]
    # thwarts, the stern sheets and the little seat in the bow
    els += [B(2.8, 4.2, 3.4, 13.2, 5.0, 5.6, '#t'), B(2.8, 4.2, 10.8, 13.2, 5.0, 13.0, '#t')]
    if kind == 'bare':
        return els
    els += [B(4.6, 4.2, -7.2, 11.4, 5.0, -3.0, '#t'), B(5.8, 6.0, 22.0, 10.2, 6.8, 24.6, '#t')]
    els += (tiled([4.8, 1.0, -5.0], [6.8, 1.4, 18.0], '#f') + tiled([6.95, 1.0, -6.4], [9.05, 1.4, 19.4], '#f')
            + tiled([9.2, 1.0, -5.0], [11.2, 1.4, 18.0], '#f'))
    if kind == 'moored':
        for (x0, x1, b0, b1) in ((5.0, 5.8, 4.4, 6.4), (10.2, 11.0, 9.6, 11.6)):
            els += tiled([x0, 5.0, -6.0], [x1, 5.8, 13.0], '#o') + [B(b0, 5.1, 13.0, b1, 5.7, 17.0, '#o'),
                                                                     B(b0, 5.1, 17.0, b1, 5.7, 20.4, '#b')]
        els += drum(8.0, 20.4, 1.9, 1.02, 2.4, '#r')
    return els


BOAT_TEX = {'g': DARK, 'w': SPRUCE, 'f': OAK_PLANK, 't': OAK, 'o': OAK, 'i': IRON}


def boat_moored(G):
    """A rowing boat lying at her painter by the quay steps or the jetty: blue upper strake, the oars shipped along
    the thwarts, the painter coiled in the bow. Drawn about 2.6 blocks long; the harbour shows her at 1.5, her
    waterline at y = 3."""
    tex = dict(BOAT_TEX, s=PLANK, b=G.NS + 'boat_blue', r=G.ROPE)
    return G.model(tex, _hull('moored'), particle=PLANK)


def boat_beached(G):
    """A rowing boat pulled up on the shingle and being caulked: her bottom fresh tarred, a new plank let in, set up
    on chocks; the tar pot on its fire beside her, mallet and iron on the thwart, a hank of oakum over the gunwale."""
    els = _shift(_hull('beached'), 2.4)
    els += [B(1.8, 0.0, -0.6, 5.2, 2.9, 2.0, '#c'), B(10.8, 0.0, -0.6, 14.2, 2.9, 2.0, '#c'),
            B(1.8, 0.0, 11.4, 5.2, 2.9, 14.0, '#c'), B(10.8, 0.0, 11.4, 14.2, 2.9, 14.0, '#c'),
            B(6.2, 0.0, 4.6, 9.8, 1.4, 7.6, '#c')]
    # the tar pot on three stones over a few embers, its brush; a bucket
    els += [B(-9.0, 0.0, 4.4, -6.6, 2.2, 6.8, '#m'), B(-3.4, 0.0, 4.0, -1.0, 2.0, 6.4, '#m'),
            B(-6.6, 0.0, 9.6, -3.8, 2.4, 12.0, '#m'), B(-7.8, 0.0, 5.8, -2.4, 0.7, 10.8, '#e')]
    els += drum(-5.2, 8.0, 2.6, 2.0, 6.2, '#i', '#k') + [
        B(-4.6, 4.2, 7.4, -3.8, 10.4, 8.2, '#o', r=R(-22.5, 'z', -4.2, 4.2, 7.8))]
    els += drum(19.6, 3.0, 2.0, 0.0, 4.2, '#w', '#k')
    # mallet and caulking iron on the forward thwart, oakum over the gunwale
    els += [B(7.0, 7.4, 11.4, 10.0, 9.2, 12.8, '#o'), B(10.0, 7.9, 11.8, 14.0, 8.5, 12.4, '#o'),
            B(4.6, 7.4, 11.6, 6.8, 7.8, 12.2, '#i'), B(0.8, 10.2, 5.8, 3.6, 11.0, 8.8, '#h'),
            B(0.4, 6.2, 6.0, 1.2, 10.4, 8.6, '#h')]
    tex = dict(BOAT_TEX, s=G.NS + 'boat_tar', b=PLANK, n='minecraft:block/stripped_birch_log', c=LOG,
               k=G.NS + 'boat_tar', m=COBBLE, e=G.NS + 'embers', h=G.NS + 'hawser')
    return G.model(tex, els, particle=PLANK)


def boat_trestles(G):
    """A rowing boat keel up on two trestles, her bottom new painted red and her upper strake white: the spring
    work of a fishing hamlet. A paint pot and its brush on the ground."""
    h = 20.8                                                         # her gunwale rests at y = 13
    els = _upturn(_hull('bare'), h)
    for z in (-1.4, 13.0):
        els += [B(-2.0, 11.6, z, 18.0, 13.0, z + 1.6, '#k'),
                B(-1.2, -1.0, z + 0.2, 0.4, 12.0, z + 1.4, '#k', r=R(-22.5, 'z', -0.4, 12.0, z + 0.8)),
                B(15.6, -1.0, z + 0.2, 17.2, 12.0, z + 1.4, '#k', r=R(22.5, 'z', 16.4, 12.0, z + 0.8))]
    els += drum(21.0, 4.0, 1.8, 0.0, 3.4, '#i', '#p') + [B(20.6, 3.0, 3.6, 21.4, 7.8, 4.4, '#o', r=R(22.5, 'x', 21.0, 3.0, 4.0))]
    tex = dict(BOAT_TEX, s=G.NS + 'boat_red', b=G.NS + 'boat_white', w=G.NS + 'boat_red', k=SPRUCE,
               p=G.NS + 'boat_red')
    return G.model(tex, els, particle=G.NS + 'boat_red')


def lighter(G):
    """A harbour lighter: the flat, beamy open barge that carries the cargo between the ships in the roads and the
    quay, her ends raked, a load of crates, casks and sacks in her hold, the bitts on her foredeck, a sweep along
    her side. Drawn about 2.8 blocks long; the harbour shows her at 2.2, her waterline at y = 3."""
    half = []
    half += tiled([0.0, 3.2, -13.0], [1.0, 8.0, 31.0], '#s')                  # upper strake, the whole length
    half += tiled([0.0, 0.0, -9.0], [1.0, 3.2, 24.0], '#s')                   # lower strake, to the swims
    half += [B(0.05, 0.0, 24.0, 0.95, 3.2, 31.3, '#s', r=R(-22.5, 'x', 0.5, 0.5, 24.0)),
             B(0.05, 0.0, -13.6, 0.95, 3.2, -9.0, '#s', r=R(22.5, 'x', 0.5, 0.5, -9.0))]
    half += tiled([-0.4, 8.0, -13.4], [1.4, 8.8, 31.6], '#g')                 # gunwale
    half += tiled([-0.8, 5.0, -12.0], [0.0, 6.2, 30.0], '#g')                 # rubbing strake
    els = half + _mirror(half)
    els += tiled([0.6, 0.0, -9.0], [15.4, 1.0, 24.0], '#w')
    els += [B(0.6, 0.0, 24.0, 15.4, 1.0, 31.3, '#w', r=R(-22.5, 'x', 8.0, 0.5, 24.0)),
            B(0.6, 0.0, -13.6, 15.4, 1.0, -9.0, '#w', r=R(22.5, 'x', 8.0, 0.5, -9.0)),
            B(0.0, 3.0, 30.4, 16.0, 8.0, 31.4, '#s'), B(0.0, 2.0, -13.6, 16.0, 8.0, -12.6, '#s')]
    els += tiled([1.0, 1.0, -8.0], [15.0, 1.4, 24.0], '#f')                   # the hold's ceiling
    els += [B(1.0, 6.4, 24.6, 15.0, 7.2, 30.4, '#d'), B(1.0, 6.4, -12.6, 15.0, 7.2, -8.6, '#d'),
            B(4.6, 7.2, 26.6, 6.2, 10.6, 28.2, '#g'), B(9.8, 7.2, 26.6, 11.4, 10.6, 28.2, '#g'),
            B(4.2, 9.0, 27.0, 11.8, 9.8, 27.8, '#g')]
    # the sweep along her port gunwale and over the stern deck
    els += tiled([0.1, 8.8, -12.0], [0.9, 9.6, 22.0], '#o') + [B(-0.4, 8.9, 22.0, 1.4, 9.5, 29.0, '#o')]
    # the load: two casks aft, cases amidships, sacks forward, a coil of rope on the foredeck
    for x in (4.6, 11.4):
        els += drum(x, -4.4, 3.0, 1.4, 9.0, '#c', '#t')
        els += octo(B(x - 3.3, 6.6, -7.7, x + 3.3, 7.4, -1.1, '#i'), [x, 6.6, -4.4])
    els += crate(2.0, 1.4, 1.4, 12.0, 6.0, 8.0) + crate(4.4, 7.4, 2.6, 6.4, 4.4, 5.2, r=R(22.5, 'y', 7.6, 7.4, 5.2))
    els += [B(1.8, 1.4, 12.6, 7.4, 5.4, 18.4, '#b'), B(8.4, 1.4, 12.2, 14.2, 5.2, 18.0, '#b'),
            B(4.0, 5.4, 14.0, 9.6, 8.6, 19.8, '#b', r=R(22.5, 'y', 6.8, 5.4, 16.9)), B(1.6, 1.4, 18.8, 7.2, 4.8, 23.4, '#b')]
    els += drum(8.0, -10.6, 1.9, 7.2, 8.6, '#r')
    tex = {'s': PLANK, 'g': TAR, 'w': SPRUCE, 'f': OAK_PLANK, 'd': DARK, 'o': OAK, 'c': PLANK, 't': 'minecraft:block/barrel_top',
           'i': IRON, 'p': PLANK, 'b': G.NS + 'burlap', 'r': G.ROPE}
    return G.model(tex, els, particle=PLANK)


def fire_pit(G):
    """The fishers' fire on the shingle: a ring of beach stones, two logs burning down, a kettle hung from a tripod
    of driftwood. It glows at night (its light in the middle)."""
    els = []
    for k in range(8):
        a = k * math.pi / 4.0 + 0.2
        cx, cz = 8.0 + 6.4 * math.cos(a), 8.0 + 6.4 * math.sin(a)
        s = 1.5 + (k % 3) * 0.3
        els.append(B(round(cx - s, 2), 0.0, round(cz - s, 2), round(cx + s, 2), 1.8 + (k % 2) * 0.8, round(cz + s, 2),
                     '#m' if k % 3 == 1 else '#s'))
    els += [B(3.4, 0.0, 3.4, 12.6, 0.6, 12.6, '#a'), B(4.6, 0.6, 4.6, 11.4, 1.1, 11.4, '#e')]
    els += lying(3.4, 12.6, 1.9, 7.0, 0.9, '#l', '#c') + lying_z(3.6, 12.4, 9.0, 2.8, 0.8, '#l', '#c')
    els += [sprite_z(4.4, 1.0, 11.6, 10.0, 8.0, '#f'), sprite_x(4.4, 1.0, 11.6, 10.0, 8.0, '#f')]
    els += [B(7.4, -2.0, 7.4, 8.6, 19.5, 8.6, '#w', r=R(-22.5, 'z', 8.0, 18.0, 8.0)),
            B(7.4, -2.0, 7.4, 8.6, 19.5, 8.6, '#w', r=R(22.5, 'z', 8.0, 18.0, 8.0)),
            B(7.4, -2.0, 7.4, 8.6, 19.5, 8.6, '#w', r=R(-22.5, 'x', 8.0, 18.0, 8.0)),
            B(7.75, 12.0, 7.75, 8.25, 18.0, 8.25, '#i')]
    els += drum(8.0, 8.0, 2.4, 8.6, 12.0, '#i', '#k') + [B(6.4, 12.0, 6.4, 9.6, 12.6, 9.6, '#i')]
    tex = {'s': COBBLE, 'm': MOSSY, 'a': G.NS + 'ash', 'e': G.NS + 'embers', 'l': 'minecraft:block/oak_log',
           'c': OAK_TOP, 'f': 'minecraft:block/campfire_fire', 'w': 'minecraft:block/stripped_birch_log', 'i': IRON,
           'k': COAL}
    return G.model(tex, els, particle=COBBLE), [(8.0, 4.0, 8.0)]


def net_poles(G):
    """A seine hung to dry between three driftwood poles: the net over its head rope in two swags, its corks
    along the rope, a basket of floats at the middle pole's foot. About three blocks long, foot at y = -16."""
    els = []
    for x in (-13.0, 7.2, 27.4):
        els += tiled([x, -16.0, 7.2], [x + 1.6, 22.0, 8.8], '#l')
    els += tiled([-12.0, 19.0, 7.7], [28.0, 19.6, 8.3], '#r')
    for (x0, x1, lows) in ((-11.4, 7.2, (-6.0, -9.0)), (8.8, 27.4, (-8.0, -5.0))):
        w = (x1 - x0) / 2.0
        for i, low in enumerate(lows):
            xa, xb = x0 + i * w, x0 + (i + 1) * w
            z = 7.6 if i == 0 else 8.4
            mid = (19.0 + low) / 2.0
            els += [sprite_z(xa, mid, xb, 19.0, z, '#n', uv=(0, 0, round(w, 2), round(19.0 - mid, 2))),
                    sprite_z(xa, low, xb, mid, z, '#n', uv=(0, 0, round(w, 2), round(mid - low, 2)))]
    for k in range(10):
        x = -10.4 + k * 4.0
        if abs(x - 8.0) < 1.4:
            continue
        els.append(B(x, 18.4, 7.4, x + 1.4, 20.2, 8.6, '#c'))
    els += drum(12.0, 12.0, 3.0, -16.0, -10.6, '#k') + [B(10.6, -10.6, 10.8, 12.4, -9.4, 12.6, '#c'),
                                                         B(12.2, -10.6, 11.2, 13.6, -9.6, 13.0, '#c')]
    tex = {'l': 'minecraft:block/stripped_spruce_log', 'r': G.ROPE, 'n': G.NS + 'fish_net',
           'c': 'minecraft:block/stripped_acacia_log', 'k': G.NS + 'wicker'}
    return G.model(tex, els, particle='minecraft:block/stripped_spruce_log')


def sail_spread(G):
    """A sail spread on the ground before the sail loft, half sewn: its cloths and seams, a fold of it turned
    back, the bolt rope along its luff, a roll of new canvas, the sailmaker's low bench with palm, fid and twine."""
    els = []
    for (x0, x1) in ((-12.0, 2.0), (2.0, 16.0)):
        for (z0, z1) in ((-10.0, 2.0), (2.0, 14.0)):
            e = B(x0, 0.0, z0, x1, 0.3, z1, '#c')
            e['faces']['up']['uv'] = [0, 0, 16, 16]
            els.append(e)
    els += [B(16.0, 0.0, -10.0, 20.0, 0.3, 6.0, '#c'), B(20.0, 0.0, -10.0, 23.0, 0.3, -2.0, '#c'),
            ] + tiled([-12.0, 0.3, 11.0], [16.0, 2.0, 14.6], '#c')
    els += tiled([-12.8, 0.0, -10.4], [-12.0, 0.8, 14.6], '#r')
    els += lying(-10.0, 12.0, 2.4, -13.4, 2.4, '#v', '#v')
    els += [B(22.0, 4.6, 0.0, 30.0, 5.6, 13.0, '#p')]
    for (x, z) in ((22.4, 0.4), (28.4, 0.4), (22.4, 11.4), (28.4, 11.4)):
        els.append(B(x, 0.0, z, x + 1.2, 4.6, z + 1.2, '#p'))
    els += [B(23.0, 5.6, 2.0, 25.4, 6.4, 4.2, '#k'), B(26.0, 5.6, 4.6, 26.8, 6.4, 10.4, '#o'),
            B(23.4, 5.6, 8.0, 25.0, 7.2, 9.6, '#t')]
    tex = {'c': G.NS + 'sail', 'r': G.ROPE, 'v': G.NS + 'canvas_sheet', 'p': OAK_PLANK, 'k': LEATHER, 'o': OAK,
           't': 'minecraft:block/white_wool'}
    return G.model(tex, els, particle=G.NS + 'sail')


def cooper_work(G):
    """The cooper's work in his yard: a cask on its cradle being hooped, a new one raised in its truss hoop, two
    staves leaning on it, a hoop on the ground and the shaving horse with a stave clamped in it."""
    els = lying(-6.0, 8.0, 5.4, 3.0, 4.4, '#p', '#t')
    for x in (-4.6, 5.8):
        els += octo(B(x, 0.7, -1.7, x + 0.8, 10.1, 7.7, '#i'), [x, 5.4, 3.0], 'x')
    els += [B(-5.0, 0.0, -1.6, -3.0, 2.0, 7.6, '#w'), B(4.4, 0.0, -1.6, 6.4, 2.0, 7.6, '#w')]
    els += drum(19.0, 5.0, 4.9, 0.0, 5.0, '#p') + drum(19.0, 5.0, 4.4, 5.0, 12.0, '#p', '#d')
    els += octo(B(14.3, 10.0, 0.3, 23.7, 11.2, 9.7, '#i'), [19.0, 10.0, 5.0])
    els += [B(27.4, 0.0, 1.0, 28.6, 12.0, 3.4, '#p', r=R(22.5, 'z', 28.0, 0.0, 2.2)),
            B(27.0, 0.0, 6.4, 28.2, 11.0, 8.8, '#p', r=R(22.5, 'z', 27.6, 0.0, 7.6))]
    els += ring('y', 6.0, 18.0, 4.6, 3.8, 0.0, 0.8, '#i')
    els += [B(-13.0, 4.0, 12.4, 1.0, 5.2, 15.6, '#w'), B(-12.0, 0.0, 12.8, -10.8, 4.0, 15.2, '#w'),
            B(-0.6, 0.0, 12.8, 0.6, 4.0, 15.2, '#w'),
            B(-8.0, 5.2, 12.8, 0.0, 6.0, 15.2, '#w', r=R(-22.5, 'z', -8.0, 5.2, 14.0)),
            B(-6.6, 6.0, 13.4, 1.0, 6.6, 14.6, '#p', r=R(-22.5, 'z', -8.0, 5.2, 14.0))]
    tex = {'p': PLANK, 't': 'minecraft:block/barrel_top', 'i': IRON, 'w': SPRUCE, 'd': DARK}
    return G.model(tex, els, particle=PLANK)


def rope_jack(G):
    """The ropewalk's jack at the head of the walk: the head board on two posts with three whirl hooks, the great
    wheel behind that turns them by its belt, its crank. Three strands leave the hooks along the walk (+z) at the
    stakes' height."""
    els = tiled([0.0, 0.0, 2.0], [1.8, 24.0, 3.8], '#w') + tiled([14.2, 0.0, 2.0], [16.0, 24.0, 3.8], '#w')
    els += [B(0.0, 12.0, 2.4, 16.0, 21.0, 3.4, '#p'), B(-0.4, 24.0, 1.6, 16.4, 25.2, 4.2, '#w')]
    for x in (3.0, 8.0, 13.0):
        els += [B(x - 0.4, 16.3, 3.4, x + 0.4, 17.1, 6.0, '#i'), B(x - 0.4, 17.1, 5.4, x + 0.4, 18.2, 6.0, '#i'),
                B(x - 1.4, 15.3, 0.6, x + 1.4, 18.1, 2.4, '#i')]
        els += tiled([x - 0.3, 16.4, 6.0], [x + 0.3, 17.0, 32.0], '#r')
    els += wheel(7.4, 8.6, 12.6, -6.4, 8.4)
    els += [B(4.6, 0.0, -7.4, 6.0, 13.6, -5.4, '#w'), B(10.0, 0.0, -7.4, 11.4, 13.6, -5.4, '#w'),
            B(4.6, 12.0, -7.0, 12.6, 13.2, -5.8, '#i'), B(11.4, 12.2, -6.8, 12.6, 17.4, -6.0, '#i'),
            B(12.6, 16.4, -7.0, 15.0, 17.6, -5.8, '#w'),
            B(7.7, 20.7, -6.4, 8.3, 21.3, 3.0, '#r', r=R(22.5, 'x', 8.0, 21.0, -6.4))]
    tex = {'w': SPRUCE, 'p': PLANK, 'i': IRON, 'r': G.ROPE}
    return G.model(tex, els, particle=PLANK)


def rope_stake(G):
    """A stake of the ropewalk, its crosspiece and pegs. Three strands lie over it the length of a stake's spacing
    (z -16..32, three blocks), so stakes set three blocks apart along a walk make one unbroken run of strands."""
    els = tiled([7.1, 0.0, 7.1], [8.9, 16.4, 8.9], '#w') + [B(1.0, 15.2, 7.2, 15.0, 16.4, 8.8, '#w')]
    for x in (1.4, 5.5, 10.5, 14.6):
        els.append(B(x - 0.4, 16.4, 7.6, x + 0.4, 18.4, 8.4, '#w'))
    for x in (3.0, 8.0, 13.0):
        els += tiled([x - 0.3, 16.4, -16.0], [x + 0.3, 17.0, 32.0], '#r')
    return G.model({'w': SPRUCE, 'r': G.ROPE}, els, particle=SPRUCE)


def wares_bread(G):
    """The baker's wares set out beside a stall: a two-tier rack of loaves and round cobs, a tall basket of long
    loaves, a sack of flour."""
    els = []
    for (x, z) in ((0.4, 3.4), (14.4, 3.4), (0.4, 11.8), (14.4, 11.8)):
        els.append(B(x, 0.0, z, x + 1.2, 13.6 if z > 10 else 6.0, z + 1.2, '#p'))
    els += [B(0.0, 5.0, 3.0, 16.0, 6.0, 13.0, '#p'), B(0.0, 10.6, 7.6, 16.0, 11.6, 13.0, '#p')]
    for i in range(3):
        x = 1.4 + i * 4.8
        for z in (3.8, 7.6):
            els += [B(x, 6.0, z, x + 4.0, 8.0, z + 3.0, '#c'), B(x + 0.4, 8.0, z + 0.4, x + 3.6, 8.7, z + 2.6, '#c')]
    for x in (3.0, 8.0, 13.0):
        els += drum(x, 10.4, 2.0, 11.6, 14.0, '#c')
    els += drum(21.6, 8.0, 3.0, 0.0, 6.0, '#k')
    for (dx, dz, a, ax) in ((-1.0, -0.8, 22.5, 'z'), (1.0, 0.6, -22.5, 'z'), (0.2, 1.2, 22.5, 'x'), (-0.4, -1.6, 0, None)):
        r = R(a, ax, 21.6 + dx, 4.0, 8.0 + dz) if ax else None
        els.append(B(21.0 + dx, 4.0, 7.4 + dz, 22.2 + dx, 14.0, 8.6 + dz, '#c', r=r))
    els += [B(-7.0, 0.0, 4.0, -1.4, 6.4, 10.4, '#b'), B(-5.2, 6.4, 6.0, -3.2, 7.6, 8.4, '#r')]
    tex = {'p': PLANK, 'c': G.NS + 'crust', 'k': G.NS + 'wicker', 'b': G.NS + 'burlap', 'r': G.ROPE}
    return G.model(tex, els, particle=G.NS + 'crust')


def wares_brine(G):
    """Sela's brine and salt beside her stall: two kegs of brine with their heads out, a tub heaped with white sea
    salt and its scoop, a row of spice jars on a box, a string of dried fish on a little rack."""
    els = []
    for (x, z) in ((2.0, 4.0), (8.6, 9.6)):
        els += drum(x, z, 3.2, 0.0, 9.0, '#p', '#q')
        els += octo(B(x - 3.5, 6.6, z - 3.5, x + 3.5, 7.6, z + 3.5, '#i'), [x, 6.6, z])
    els += drum(15.0, 3.6, 3.6, 0.0, 4.4, '#p', '#t') + drum(15.0, 3.6, 3.0, 4.4, 5.8, '#s') + [
        B(13.6, 5.8, 2.2, 16.4, 6.6, 5.0, '#s'), B(15.6, 5.4, 4.0, 19.4, 6.0, 5.0, '#w')]
    els += [B(-9.0, 0.0, 8.0, -1.0, 4.0, 14.0, '#p')]
    for i, t in enumerate(('#a', '#b', '#c', '#a')):
        x = -8.4 + i * 1.9
        els += [B(x, 4.0, 9.6, x + 1.5, 6.6, 11.6, t), B(x + 0.2, 6.6, 9.8, x + 1.3, 7.2, 11.4, '#w')]
    els += [B(22.6, 0.0, 7.4, 23.8, 14.0, 8.6, '#w'), B(17.0, 13.0, 7.6, 24.4, 14.0, 8.4, '#w'),
            sprite_z(17.2, 6.6, 20.2, 13.0, 8.0, '#f'), sprite_z(19.6, 7.4, 22.4, 13.0, 8.3, '#f')]
    tex = {'p': PLANK, 'q': G.NS + 'trough_water', 'i': IRON, 't': 'minecraft:block/barrel_top',
           's': 'minecraft:block/white_concrete_powder', 'w': SPRUCE, 'a': 'minecraft:block/terracotta',
           'b': 'minecraft:block/white_terracotta', 'c': 'minecraft:block/brown_terracotta', 'f': G.NS + 'smoked_fish'}
    return G.model(tex, els, particle=PLANK)


def wares_tack(G):
    """Tack's chandlery wares beside his stall: a pegboard on its trestle feet hung with hooks, buckles and
    shackles and two hanks of line, a keg of nails, a coil of hawser on the ground."""
    els = tiled([-0.6, 0.0, 7.0], [0.8, 22.0, 8.4], '#w') + tiled([15.2, 0.0, 7.0], [16.6, 22.0, 8.4], '#w')
    els += [B(-1.0, 0.0, 3.6, 1.2, 1.2, 11.8, '#w'), B(14.8, 0.0, 3.6, 17.0, 1.2, 11.8, '#w'),
            B(0.8, 4.0, 7.2, 15.2, 20.0, 8.0, '#p'), B(-1.0, 20.0, 6.8, 17.0, 21.2, 8.6, '#w')]
    for x in (2.0, 5.0, 8.0):
        els += [B(x, 17.0, 8.0, x + 0.6, 17.6, 9.6, '#i'), B(x, 15.4, 9.0, x + 0.6, 17.0, 9.6, '#i')]
    for (x, y) in ((10.4, 16.0), (13.0, 16.4)):
        els += [B(x, y, 8.0, x + 2.0, y + 0.5, 8.5, '#y'), B(x, y - 2.0, 8.0, x + 2.0, y - 1.5, 8.5, '#y'),
                B(x, y - 1.5, 8.0, x + 0.5, y, 8.5, '#y'), B(x + 1.5, y - 1.5, 8.0, x + 2.0, y, 8.5, '#y')]
    els += octo(B(1.4, 6.0, 8.0, 7.4, 12.0, 9.4, '#r'), [4.4, 9.0, 8.0], 'z')
    els += ring('z', 11.6, 8.6, 3.0, 1.8, 8.0, 9.6, '#h')
    els += drum(-5.4, 4.0, 3.0, 0.0, 7.0, '#p', '#n') + octo(B(-8.7, 5.0, 0.7, -2.1, 5.8, 7.3, '#i'), [-5.4, 5.0, 4.0])
    els += ring('y', 22.0, 6.0, 4.6, 2.6, 0.0, 1.6, '#h') + drum(22.0, 6.0, 3.8, 1.6, 2.8, '#h')
    tex = {'w': SPRUCE, 'p': OAK_PLANK, 'i': IRON, 'y': G.BRASS, 'r': G.ROPE, 'h': G.NS + 'hawser',
           'n': 'minecraft:block/gravel'}
    return G.model(tex, els, particle=OAK_PLANK)


def ale_table(G):
    """A table in the tavern's yard: a trestle table and its two benches, four tankards, a jug and a board with
    bread and a smoked fish. Two blocks long."""
    els = tiled([-8.0, 11.0, 3.0], [24.0, 12.4, 13.0], '#p')
    for x in (-5.0, 21.0):
        els += [B(x - 0.7, 0.0, 4.0, x + 0.7, 11.0, 5.4, '#w'), B(x - 0.7, 0.0, 10.6, x + 0.7, 11.0, 12.0, '#w'),
                B(x - 0.7, 0.0, 3.0, x + 0.7, 1.2, 13.0, '#w')]
    els.append(B(-5.0, 4.0, 7.4, 21.0, 5.2, 8.6, '#w'))
    for (z0, z1) in ((-3.0, 1.0), (15.0, 19.0)):
        els += tiled([-8.0, 6.4, z0], [24.0, 7.6, z1], '#p')
        for x in (-6.0, 20.6):
            els.append(B(x, 0.0, z0 + 0.6, x + 1.4, 6.4, z1 - 0.6, '#w'))
    for (x, z) in ((-4.0, 5.0), (2.4, 10.6), (13.6, 5.4), (19.6, 10.2)):
        e = B(x - 1.1, 12.4, z - 1.1, x + 1.1, 15.2, z + 1.1, '#k')
        e['faces']['up'] = {'texture': '#a', 'uv': [6, 6, 8, 8]}
        els += [e, B(x + 1.1, 13.0, z - 0.3, x + 1.9, 14.8, z + 0.3, '#k')]
    els += drum(8.0, 8.0, 1.8, 12.4, 16.4, '#j') + [B(7.4, 16.4, 7.4, 8.6, 17.4, 8.6, '#j')]
    els += [B(9.6, 12.4, 3.6, 16.0, 12.9, 7.4, '#w'), B(10.2, 12.9, 4.0, 13.2, 14.4, 6.2, '#c'),
            B(13.4, 12.9, 4.2, 15.6, 13.6, 7.0, '#f')]
    tex = {'p': OAK_PLANK, 'w': OAK, 'k': 'minecraft:block/stripped_dark_oak_log', 'a': HONEY,
           'j': 'minecraft:block/terracotta', 'c': G.NS + 'crust', 'f': G.NS + 'smoked_fish'}
    return G.model(tex, els, particle=OAK_PLANK)


def oar_rack(G):
    """Oars and a boathook stood in their rack against a wall of the boathouse or the net loft (the wall at z = 0):
    a slotted foot board, a top rail on two brackets, the oars' blade tips painted. Foot at y = -16."""
    els = [B(-2.0, -16.0, 0.0, 18.0, -14.0, 4.0, '#d'), B(-2.0, 12.0, 0.0, 18.0, 13.6, 3.2, '#d'),
           B(-1.6, 9.0, 0.0, -0.4, 12.0, 2.8, '#d'), B(16.4, 9.0, 0.0, 17.6, 12.0, 2.8, '#d')]
    for x in (0.6, 4.4, 8.2, 12.0):
        els += tiled([x, -14.0, 1.4], [x + 1.0, 14.0, 2.4], '#o')
        els += [B(x - 0.7, 14.0, 1.5, x + 1.7, 24.0, 2.3, '#o'), B(x - 0.7, 24.0, 1.5, x + 1.7, 28.0, 2.3, '#b')]
    els += tiled([15.4, -14.0, 1.4], [16.2, 26.0, 2.2], '#o') + [B(15.3, 26.0, 1.3, 16.3, 29.0, 2.3, '#i'),
                                                                 B(16.3, 27.6, 1.3, 17.6, 28.4, 2.3, '#i')]
    tex = {'d': DARK, 'o': OAK, 'b': G.NS + 'boat_blue', 'i': IRON}
    return G.model(tex, els, particle=OAK)


def paint_harbour(G):
    """The harbour's own textures: the boats' paint and tar, a loaf's crust."""
    def painted(base, seed):
        def fn(x, y):
            if (x * 7 + y * 13 + seed) % 23 == 0 or ((x + seed) % 11 == 0 and y in (5, 6)):
                return (122, 94, 64)                                  # the wood where the paint has worn
            return tuple(int(v * 0.88) for v in base) if y % 4 == 3 else base
        return fn
    G._paint('boat_blue', 8781, 6, painted((58, 98, 142), 3))
    G._paint('boat_red', 8782, 6, painted((138, 48, 38), 5))
    G._paint('boat_white', 8783, 5, painted((222, 216, 200), 7))

    def tar(x, y):
        if (x * 5 + y * 3) % 17 == 0:
            return (84, 76, 66)                                       # a gloss where the light catches it
        return (34, 30, 28) if y % 4 else (24, 22, 20)
    G._paint('boat_tar', 8784, 4, tar)

    def crust(x, y):
        if (x + y * 3) % 9 == 0:
            return (232, 220, 196)                                    # flour
        if (x - y) % 6 == 0:
            return (126, 74, 30)                                      # the scoring
        return (184, 120, 54) if (x * 3 + y) % 5 else (164, 104, 44)
    G._paint('crust', 8785, 6, crust)


def build(G):
    """(built models, their light centres, base models). Called by gen_world_props.main()."""
    paint(G)
    paint_harbour(G)
    built, lights = {}, {}
    for name, fn in (('town_lamp', town_lamp), ('town_lamp_wall', town_lamp_wall), ('town_lamp_hang', town_lamp_hang),
                     ('brazier', brazier), ('candles', candles), ('fire_pit', fire_pit)):
        m, centres = fn(G)
        built[name] = m
        lights[name] = [[round(v, 2) for v in c] for c in centres]
    built.update({
        'cold_fire': cold_fire(G), 'dead_lamp': dead_lamp(G), 'lamp_stump': lamp_stump(G),
        'town_bench': town_bench(G), 'stone_bench': stone_bench(G), 'notice_board': notice_board(G),
        'odds_board': odds_board(G), 'desk': desk(G), 'crystal_desk': crystal_desk(G),
        'easel': easel(G), 'paint_box': paint_box(G), 'plaque': plaque(G), 'well': well(G),
        'gable_hoist': gable_hoist(G), 'statue_warden': statue_warden(G), 'finial': finial(G),
        'proctor_seat': proctor_seat(G),
        'pennant_town': pennant(G, 'town'), 'pennant_arena': pennant(G, 'arena'),
        'banner_pole_watch': banner_pole(G), 'banner_pole_torn': banner_pole(G, True),
        'crest_watch': crest(G, 'watch'), 'crest_king': crest(G, 'king'), 'crest_arena': crest(G, 'arena'),
        'wall_shield_red': wall_shield(G, 'red'), 'wall_shield_blue': wall_shield(G, 'blue'),
        'wall_shield_green': wall_shield(G, 'green'),
    })
    for t in TABLES:
        built['table_' + t] = table(G, t)
    built.update({
        'wagon': wagon(G), 'wagon_timber': wagon(G, 'timber'), 'wagon_hay': wagon(G, 'hay'), 'barrels': barrels(G),
        'cargo': cargo(G), 'tally_post': tally_post(G), 'stakes': stakes(G), 'barricade': barricade(G),
        'lances': lances(G), 'dummy': dummy(G),
        'ore_heap': heap(G, (RAW_IRON, TUFF, RAW_COPPER), 8699),
        'coal_heap': heap(G, (COAL, COAL, 'minecraft:block/coal_ore'), 8700),
        'dung_heap': heap(G, (MUD, 'minecraft:block/coarse_dirt', G.NS + 'straw'), 8701, peak=8.0, n=18),
        'sawdust_heap': heap(G, ('minecraft:block/stripped_birch_log', 'minecraft:block/birch_planks',
                                 'minecraft:block/stripped_birch_log'), 8702, peak=7.0, n=16, size=(3.0, 5.0)),
        'wood_pile': wood_pile(G), 'kennel': kennel(G), 'coop': coop(G), 'bird_house': bird_house(G),
        'bird_cage': bird_cage(G), 'bird_bath': bird_bath(G), 'nest': nest(G), 'pet_perch': pet_perch(G),
        'sphere_rack': sphere_rack(G), 'roll_stand': roll_stand(G), 'winch': winch(G), 'scale': scale(G),
        'theodolite': theodolite(G), 'kibble': kibble(G), 'saw_frame': saw_frame(G), 'log_carriage': log_carriage(G),
        'pit_saw': pit_saw(G), 'log_crane': log_crane(G), 'cant_hook': cant_hook(G),
        'chopping_block': chopping_block(G), 'grindstone': grindstone(G), 'antlers': antlers(G),
        'millstone': millstone(G), 'bedroll': bedroll(G), 'tarp': tarp(G), 'bunks': bunks(G),
        'field_forge': field_forge(G), 'road_tools': road_tools(G), 'book_stack': book_stack(G),
        'toll_box': toll_box(G), 'toll_bar': toll_bar(G), 'hitch_rail': hitch_rail(G), 'shield_heap': shield_heap(G),
        'bucket': bucket(G), 'bones': bones(G), 'troll_bones': troll_bones(G), 'tomb_effigy': tomb_effigy(G),
        'offering_bowl': offering_bowl(G), 'baskets': baskets(G), 'pack': pack(G),
    })
    built.update({'hoist_hook': hoist_hook(G), 'sling_load': sling_load(G), 'long_saw': long_saw(G)})
    built.update({'bunting': bunting(G), 'laundry': laundry(G), 'flower_trough': flower_trough(G), 'tub_bush': tub_bush(G),
                  'tub_tree': tub_tree(G), 'pots': pots(G), 'banner_pole_town': banner_pole(G, cloth='town'),
                  'cask': one_cask(G), 'case': one_case(G), 'rope_coil': rope_coil(G)})
    built.update({'boat_moored': boat_moored(G), 'boat_beached': boat_beached(G), 'boat_trestles': boat_trestles(G),
                  'lighter': lighter(G), 'net_poles': net_poles(G), 'sail_spread': sail_spread(G),
                  'cooper_work': cooper_work(G), 'rope_jack': rope_jack(G), 'rope_stake': rope_stake(G),
                  'wares_bread': wares_bread(G), 'wares_brine': wares_brine(G), 'wares_tack': wares_tack(G),
                  'ale_table': ale_table(G), 'oar_rack': oar_rack(G)})
    bases = {'shop_sign': shop_sign(G), 'banner': banner(G), 'name_stone': name_plate(G, 'stone'),
             'name_board': name_plate(G, 'board'), 'name_plank': name_plate(G, 'plank'), 'awning': awning(G)}
    for t, icon in TRADES.items():
        built['sign_' + t] = G.child(bases['shop_sign']['elements'], G.NS + 'shop_sign', {'icon': icon})
    for a in AWNINGS:
        built['awning_' + a] = G.child(bases['awning']['elements'], G.NS + 'awning', {'c': G.NS + 'awning_' + a})
    for n, (_, style) in NAMES.items():
        built['name_' + n] = G.child(bases['name_' + style]['elements'], G.NS + 'name_' + style,
                                     {'t': G.NS + 'name_' + n})
    for s, icon in SIGNS.items():
        built['sign_' + s] = G.child(bases['shop_sign']['elements'], G.NS + 'shop_sign', {'icon': icon})
    for c in CLOTHS:
        built['banner_' + c] = G.child(bases['banner']['elements'], G.NS + 'banner', {'c': G.NS + 'cloth_' + c})
    board = G.board()
    for b, icon in BOARDS.items():
        built['board_' + b] = G.child(board['elements'], G.NS + 'board', {'icon': icon})
    return built, lights, bases
