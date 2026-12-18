"""The minimap inside the compass (Robb 2026-12-09: "in den kompass ne wirkliche minimap einbauen? ohne mod?").

A live map like a client mod's cannot be drawn from the server. What can: a painted map of a place that our own
generators build (the Mining Isle), cut into 8 x 8 px tiles. Each tile is one glyph of the font ``aetherion:map``;
the HUD (Java ``de.aetherion.items.hud.MiniMap``) writes the tiles round the player into the carrier title and the
text shader (gen_carrier.py, colour 80..82) turns them about the compass's middle, so the map turns with the
player's view like the compass did. The compass ring is drawn over the tiles and hides their ragged edge.

    python gen_minimap.py --isle <dir>      <dir> = the output of AetherionMining/tools/isle/pillar.py (dump/, isle.json)
    python gen_minimap.py --farm <dir>      <dir> = the output of AetherionFarming/tools/isle/isle.py (one farm_top sheet)
    python gen_minimap.py --fish <dir>      <dir> = the output of AetherionFishing/tools/isle/isle.py (one fish_top sheet)
    python gen_minimap.py --main <dir>      <dir> = the output of AetherionHub/tools/mainisle/isle.py (six main_* sheets)
    python gen_minimap.py --forage <dir>    <dir> = the output of AetherionForaging/tools/isle/isle.py (forage_top)
    python gen_minimap.py --hub <region>    <region> = the lobby hub's world/region from a survey (hub_top; its entry
                                            is copied to AetherionPit's hubmap.json too: the hub has no Items)
                          [--preview <dir>] also writes every sheet at 4x there, for looking at
    python gen_minimap.py --deep            the Undercroft (the Deep's hub) from inside: its floor plan from the
                                            Dungeons hub template (deep_hall, 1 block a px: the sheet's own scale)
    python gen_minimap.py --font            only writes the font again (the swatches below), the sheets stay

Scale: 1 px = 2 blocks, a tile = 16 x 16 blocks. A place is one or more sheets; a sheet belongs to a band of
heights (the rim town from above, then one floor plan per station of the mine), so the map follows the player down.

Writes
  resourcepack/assets/aetherion/textures/font/map/<id>.png     the sheets
  resourcepack/assets/aetherion/font/map.json                  one bitmap provider per sheet
  src/main/resources/minimaps.json                             the registry MiniMap reads (bounds, bands, glyphs,
                                                               which tiles exist, the blocks that prove the place)
Sheets from other sources stay: a run only replaces the sheets it makes (``--isle`` = every ``mine_*``).

Swatches (2026-12-17, the Deep): where no sheet can be painted ahead (a run's rooms are shuffled), a plugin hands the
HUD a plan of flat boxes (Core ``HudMap``) and the HUD lays each box out of plain squares of one colour, 1 to 8 px,
from the font's slot 63: paint p at size s is ``SWATCH_BASE + 8 p + s - 1`` (Java ``MiniMap.SWATCH_BASE``, the paints
in the order of ``HudMap.Paint``). They are written with every font run, as textures/font/map/swatch_<s>.png.
"""
import argparse
import json
import math
import os

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.join(HERE, '..', 'resourcepack')
TEX = os.path.join(PACK, 'assets', 'aetherion', 'textures', 'font', 'map')
FONT = os.path.join(PACK, 'assets', 'aetherion', 'font', 'map.json')
REGISTRY = os.path.join(HERE, '..', 'src', 'main', 'resources', 'minimaps.json')
HUB_REGISTRY = os.path.join(HERE, '..', '..', 'AetherionPit', 'src', 'main', 'resources', 'hubmap.json')
HUB_TOOLS = os.path.join(HERE, '..', '..', 'AetherionPit', 'tools', 'skyisle')

SCALE = 2            # blocks per pixel
TILE = 8             # px
BLOCKS = SCALE * TILE
CP_BASE = 0x100000   # + 1024 * sheet slot + tile index (row * cols + col); cols, rows <= 32
SLOT_SIZE = 1024
NEG_SPACE, POS_SPACE = 0xF801, 0xF821      # as in gen_carrier.py
SWATCH_SLOT = 63                           # the last slot: sheets take the first free ones from 0
SWATCH_BASE = CP_BASE + SLOT_SIZE * SWATCH_SLOT
SWATCH_SIZES = 8
# the plan paints, in the order of Core HudMap.Paint: quiet on the dark compass, the way on and a fight the clearest
SWATCHES = (
    ('dark', (64, 56, 48)),          # a room nobody has opened yet
    ('open', (138, 116, 84)),        # a room whose door stands open: the way on
    ('fight', (196, 84, 58)),        # a room that is fighting now
    ('cleared', (96, 138, 82)),      # a room that is done
    ('warden', (140, 48, 44)),       # the guardian's hall
    ('boss', (206, 158, 58)),        # the boss's arena
    ('exit', (64, 150, 160)),        # the way out
    ('path', (112, 98, 80)),         # a passage that stands open
    ('path_dark', (48, 42, 37)),     # a passage still shut
    ('mark', (255, 214, 90)),        # a mark over a room (a secret still hidden)
)

# The map's own few colours: quiet on the dark compass, so the markers stay the brightest thing in it.
LAND = (74, 104, 66)
TREE = (48, 78, 50)
PATH = (150, 139, 118)
PAVE = (176, 170, 160)
ROCK = (92, 90, 104)
ROOF_SLATE = (70, 78, 98)
ROOF_WOOD = (122, 84, 56)
ROOF_COPPER = (84, 150, 132)
WOOD = (142, 108, 72)
WATER = (62, 128, 186)
LAVA = (224, 120, 44)
ORE = (120, 112, 124)
FLOOR = (128, 124, 138)
WALL_INK = (16, 14, 22)

AIRY = {'air', 'cave_air', 'void_air', 'light', 'barrier'}
# what a player walks through or over without it being ground
THIN = {'short_grass', 'fern', 'dandelion', 'azure_bluet', 'cornflower', 'oxeye_daisy', 'lantern', 'soul_lantern',
        'chain', 'iron_bars', 'glass_pane', 'lightning_rod', 'flower_pot', 'campfire', 'bell',
        'spruce_pressure_plate', 'dark_oak_wall_sign', 'spruce_door', 'dark_oak_fence_gate', 'spruce_trapdoor',
        'dark_oak_trapdoor', 'decorated_pot', 'large_amethyst_bud', 'medium_amethyst_bud'}


def kind_top(name):
    """Colour of a column seen from above, by its highest block."""
    n = name
    if n in ('water',):
        return WATER
    if n == 'lava' or n == 'magma_block':
        return LAVA
    if 'leaves' in n:
        return TREE
    if n in ('grass_block', 'short_grass', 'fern', 'dandelion', 'azure_bluet', 'cornflower', 'oxeye_daisy',
             'mossy_cobblestone', 'mossy_stone_bricks') or n.startswith('potted'):
        return LAND
    if n in ('gravel', 'coarse_dirt', 'dirt', 'rooted_dirt', 'dirt_path', 'mud_bricks'):
        return PATH
    if 'copper' in n and 'ore' not in n and 'raw' not in n:
        return ROOF_COPPER
    if n.startswith('deepslate_tile') or n.startswith('deepslate_brick') or n.startswith('cobbled_deepslate_') \
            or n.startswith('polished_deepslate'):
        return ROOF_SLATE
    if n.endswith('_stairs') and ('oak' in n or 'spruce' in n):
        return ROOF_WOOD
    if 'oak' in n or 'spruce' in n or n in ('bookshelf', 'chiseled_bookshelf'):
        return WOOD
    if n in ('stone_bricks', 'cracked_stone_bricks', 'stone_brick_slab', 'stone_brick_stairs', 'stone_brick_wall',
             'polished_andesite', 'chiseled_stone_bricks', 'cobblestone_slab', 'cobblestone_wall', 'bricks',
             'brick_stairs', 'tuff_bricks', 'polished_tuff', 'polished_blackstone'):
        return PAVE
    if n.endswith('_ore') or n.startswith('raw_') or n in ('coal_block', 'redstone_block', 'lapis_block',
                                                           'amethyst_block'):
        return ORE
    return ROCK


def kind_floor(name):
    """Colour of a floor a player stands on underground, by the block under their feet."""
    n = name
    if n == 'water':
        return WATER
    if n in ('lava', 'magma_block'):
        return LAVA
    if 'oak' in n or 'spruce' in n:
        return WOOD
    if n.startswith('deepslate_tile') or n.startswith('deepslate_brick') or n.startswith('polished') \
            or 'stone_brick' in n or n in ('tuff_bricks', 'bricks', 'chiseled_stone_bricks'):
        return PAVE
    if n in ('gravel', 'coarse_dirt', 'dirt', 'rooted_dirt'):
        return PATH
    return FLOOR


class Dump:
    def __init__(self, folder):
        meta = json.load(open(os.path.join(folder, 'meta.json'), encoding='utf-8'))
        self.meta = meta
        self.x0, self.y0, self.z0 = meta['x0'], meta['y0'], meta['z0']
        self.sx, self.sy, self.sz = meta['sx'], meta['sy'], meta['sz']
        self.blocks = np.fromfile(os.path.join(folder, 'blocks.u16'), dtype=np.uint16).reshape(self.sy, self.sz, self.sx)
        self.names = [p.split('[')[0].replace('minecraft:', '') for p in meta['palette']]
        self.states = meta['palette']
        names = np.array(self.names)
        self.airy = np.isin(names, list(AIRY))
        self.thin = np.isin(names, list(THIN)) | self.airy
        self.water = names == 'water'

    def block(self, x, y, z):
        return self.states[self.blocks[y - self.y0, z - self.z0, x - self.x0]]


def shade(rgb, f):
    return tuple(int(max(0, min(255, round(c * f)))) for c in rgb)


def sheet_top(dump, y_min, rim):
    """The place from above: the highest block of every column at or above y_min, coloured by kind, darker the
    deeper it lies under the rim (so the pit reads as a hole), with a little relief from the north-west."""
    b = dump.blocks
    solid = ~dump.airy[b]
    lo = y_min - dump.y0
    solid[:lo] = False
    any_col = solid.any(axis=0)
    top = np.where(any_col, dump.sy - 1 - np.argmax(solid[::-1], axis=0), -1)     # index of the highest block
    h, w = dump.sz, dump.sx
    rgb = np.zeros((h, w, 3), dtype=np.float32)
    alpha = np.zeros((h, w), dtype=np.float32)
    lut = np.array([kind_top(n) for n in dump.names], dtype=np.float32)
    zz, xx = np.nonzero(any_col)
    ids = b[top[zz, xx], zz, xx]
    rgb[zz, xx] = lut[ids]
    alpha[zz, xx] = 1.0
    height = (top + dump.y0).astype(np.float32)
    depth = np.clip((rim - height) / 46.0, 0.0, 1.0)                    # 0 on the rim .. 1 at the pit's foot
    lift = np.clip((height - rim) / 14.0, 0.0, 1.0)                     # roofs and tree tops, a touch lighter
    f = 1.0 - 0.52 * depth + 0.10 * lift
    nw = np.roll(np.roll(height, 1, axis=0), 1, axis=1)
    relief = np.clip((height - nw) * 0.05, -0.16, 0.16)
    relief[0, :] = 0
    relief[:, 0] = 0
    f = f + np.where(any_col, relief, 0)
    rgb *= f[..., None]
    return rgb, alpha


def sheet_floor(dump, y_min, y_max, level, axis):
    """A floor plan for players between y_min and y_max: per column the floor nearest to ``level`` a player can
    stand on (two free cells over a block), coloured by that block; rock stays clear (the compass's dark face).
    Ledges on the pillar's outer face (no roof, far from the shaft) are no place: they are left out."""
    b = dump.blocks
    lo, hi = max(1, y_min - dump.y0), min(dump.sy - 2, y_max - dump.y0)
    free = dump.thin[b]
    ground = ~free | dump.water[b]
    h, w = dump.sz, dump.sx
    best = np.full((h, w), -1, dtype=np.int32)
    best_d = np.full((h, w), 10 ** 6, dtype=np.int32)
    for y in range(lo, hi):
        stand = ground[y - 1] & free[y] & free[y + 1]
        d = abs((y + dump.y0) - level)
        better = stand & (d < best_d)
        best[better] = y
        best_d[better] = d
    ok = best >= 0
    solid = ~dump.airy[b]
    roofed = np.zeros((h, w), dtype=bool)
    zz, xx = np.nonzero(ok)
    for z, x in zip(zz, xx):
        roofed[z, x] = solid[best[z, x] + 2:, z, x].any()
    gx = dump.x0 + np.arange(w)[None, :] + 0.5 - axis[0]
    gz = dump.z0 + np.arange(h)[:, None] + 0.5 - axis[1]
    near = np.hypot(gx, gz) < 46.0
    ok &= roofed | near
    # only what hangs together with the shaft: a walk from the ring through a doorway into a hall
    seen = ok & near
    todo = list(zip(*np.nonzero(seen)))
    while todo:
        z, x = todo.pop()
        for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nz, nx = z + dz, x + dx
            if 0 <= nz < h and 0 <= nx < w and ok[nz, nx] and not seen[nz, nx] \
                    and abs(int(best[nz, nx]) - int(best[z, x])) <= 3:
                seen[nz, nx] = True
                todo.append((nz, nx))
    ok = seen
    rgb = np.zeros((h, w, 3), dtype=np.float32)
    alpha = np.zeros((h, w), dtype=np.float32)
    lut = np.array([kind_floor(n) for n in dump.names], dtype=np.float32)
    zz, xx = np.nonzero(ok)
    ids = b[best[zz, xx] - 1, zz, xx]
    rgb[zz, xx] = lut[ids]
    alpha[zz, xx] = 1.0
    # ways that climb or drop away from the station's level fade a little: the level itself is the clearest
    off = np.clip(np.abs(best + dump.y0 - level) / 40.0, 0.0, 1.0)
    rgb *= (1.0 - 0.35 * off)[..., None]
    return rgb, alpha


def downscale(rgb, alpha):
    """2 x 2 blocks -> one pixel: the mean of the columns that exist; a pixel exists with two or more of them."""
    h, w = alpha.shape
    a4 = alpha.reshape(h // SCALE, SCALE, w // SCALE, SCALE)
    c4 = (rgb * alpha[..., None]).reshape(h // SCALE, SCALE, w // SCALE, SCALE, 3)
    n = a4.sum(axis=(1, 3))
    col = c4.sum(axis=(1, 3)) / np.maximum(n, 1)[..., None]
    return col, n >= 2


def ink_edges(col, on):
    """A dark rim where the drawn part ends: the pillar's outline from above, a hall's walls below."""
    out = col.copy()
    pad = np.pad(on, 1)
    edge = on & ~(pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:])
    out[edge] = out[edge] * 0.45 + np.array(WALL_INK, dtype=np.float32) * 0.55
    return out


def to_image(col, on):
    h, w = on.shape
    px = np.zeros((h, w, 4), dtype=np.uint8)
    px[..., :3] = np.clip(np.round(col), 0, 255).astype(np.uint8)
    px[..., 3] = np.where(on, 255, 0)
    return px


def pin_tiles(px):
    """A tile with anything in it gets its last column pinned (alpha 1, dropped by the client), so every tile
    advances by 9 whatever it shows; returns which tiles exist."""
    rows, cols = px.shape[0] // TILE, px.shape[1] // TILE
    mask = np.zeros((rows, cols), dtype=bool)
    for r in range(rows):
        for c in range(cols):
            t = px[r * TILE:(r + 1) * TILE, c * TILE:(c + 1) * TILE]
            if t[..., 3].max() == 0:
                continue
            mask[r, c] = True
            if t[:, -1, 3].max() == 0:
                t[TILE // 2, -1] = (0, 0, 0, 1)
    return mask


def isle_sheets(isle_dir):
    dump = Dump(os.path.join(isle_dir, 'dump'))
    isle = json.load(open(os.path.join(isle_dir, 'isle.json'), encoding='utf-8'))
    assert dump.sx % BLOCKS == 0 and dump.sz % BLOCKS == 0, 'the dump must be whole tiles'
    assert dump.x0 % BLOCKS == 0 and dump.z0 % BLOCKS == 0
    rim = isle['rim']
    stations = [s + 1 for s in isle['stations']]          # the y players stand on
    floor = isle['floor'] + 1
    marks = dump.meta['marks']
    # blocks that prove this world holds the isle (another server's `world` has other things there): the cell under
    # three marks that no player can break
    probes = []
    for name in ('landing', 's2_lift', 'floor_lift'):
        if name in marks:
            m = marks[name]
            for dy in (1, 2, 3):
                state = dump.block(m['x'], m['y'] - dy, m['z'])
                short = state.split('[')[0]
                if short.replace('minecraft:', '') not in AIRY | THIN:
                    probes.append({'x': m['x'], 'y': m['y'] - dy, 'z': m['z'], 'block': short})
                    break
    levels = [rim + 1] + stations + [floor]
    cuts = [(levels[i] + levels[i + 1]) // 2 for i in range(len(levels) - 1)]
    sheets = []
    # the rim town and the open pit, from above: for everybody above the first station's roof
    top_min = stations[0] + 6
    rgb, alpha = sheet_top(dump, top_min - 40, rim)
    sheets.append(('mine_top', top_min, 400, rgb, alpha, True))
    names = ['mine_s1', 'mine_s2', 'mine_s3', 'mine_s4', 'mine_floor']
    lows = cuts[1:] + [dump.y0]
    highs = [top_min] + cuts[1:]
    for name, level, lo, hi in zip(names, stations + [floor], lows, highs):
        rgb, alpha = sheet_floor(dump, lo - 2, hi + 2, level, isle['axis'])
        sheets.append((name, lo, hi, rgb, alpha, False))
    out = []
    for name, lo, hi, rgb, alpha, outline in sheets:
        col, on = downscale(rgb, alpha)
        col = ink_edges(col, on)
        px = to_image(col, on)
        mask = pin_tiles(px)
        out.append({'id': name, 'world': 'world', 'x0': dump.x0, 'z0': dump.z0, 'yMin': lo, 'yMax': hi,
                    'cols': px.shape[1] // TILE, 'rows': px.shape[0] // TILE, 'probe': probes,
                    '_px': px, '_mask': mask})
    return out


def farm_sheets(farm_dir):
    """The Farming Isle (Brightwater Steps, AetherionFarming/tools/isle/isle.py): one sheet from above for the whole
    isle; the four terraces climb north with the water, so the lower ones lie a touch darker than the spring."""
    dump = Dump(os.path.join(farm_dir, 'dump'))
    isle = json.load(open(os.path.join(farm_dir, 'isle.json'), encoding='utf-8'))
    assert dump.sx % BLOCKS == 0 and dump.sz % BLOCKS == 0, 'the dump must be whole tiles'
    assert dump.x0 % BLOCKS == 0 and dump.z0 % BLOCKS == 0
    marks = dump.meta['marks']
    probes = []
    for name in ('landing', 'well', 'spring'):
        if name in marks:
            m = marks[name]
            for dy in (1, 2, 3):
                state = dump.block(m['x'], m['y'] - dy, m['z'])
                short = state.split('[')[0]
                if short.replace('minecraft:', '') not in AIRY | THIN:
                    probes.append({'x': m['x'], 'y': m['y'] - dy, 'z': m['z'], 'block': short})
                    break
    rim = isle['landing'][1] + 13
    rgb, alpha = sheet_top(dump, dump.y0 + 1, rim)
    col, on = downscale(rgb, alpha)
    col = ink_edges(col, on)
    px = to_image(col, on)
    mask = pin_tiles(px)
    # from the isle's underside (farm-isle-footprint min-y) up: the mainland under it keeps no sheet
    return [{'id': 'farm_top', 'world': 'world', 'x0': dump.x0, 'z0': dump.z0, 'yMin': 66, 'yMax': 400,
             'cols': px.shape[1] // TILE, 'rows': px.shape[0] // TILE, 'probe': probes, '_px': px, '_mask': mask}]


def fish_sheets(fish_dir):
    """The Fishing Isle (Skywater, AetherionFishing/tools/isle/isle.py): one sheet from above for the whole crater,
    the lake a touch darker than the harbour town on its rim. Proven by the slime of the pad home, the landing's
    ground and the Wishing Fountain."""
    dump = Dump(os.path.join(fish_dir, 'dump'))
    isle = json.load(open(os.path.join(fish_dir, 'isle.json'), encoding='utf-8'))
    assert dump.sx % BLOCKS == 0 and dump.sz % BLOCKS == 0, 'the dump must be whole tiles'
    assert dump.x0 % BLOCKS == 0 and dump.z0 % BLOCKS == 0
    marks = dump.meta['marks']
    probes = []
    pad = marks.get('return_pad')
    if pad and 'box' in pad:
        x1, y1, z1, x2, y2, z2 = pad['box']
        state = dump.block((x1 + x2) // 2, y1, (z1 + z2) // 2).split('[')[0]
        if state == 'minecraft:slime_block':
            probes.append({'x': (x1 + x2) // 2, 'y': y1, 'z': (z1 + z2) // 2, 'block': state})
    for name in ('landing', 'wishing_fountain'):
        if name in marks:
            m = marks[name]
            for dy in (1, 2, 3):
                state = dump.block(m['x'], m['y'] - dy, m['z'])
                short = state.split('[')[0]
                if short.replace('minecraft:', '') not in AIRY | THIN:
                    probes.append({'x': m['x'], 'y': m['y'] - dy, 'z': m['z'], 'block': short})
                    break
    rim = isle['landing'][1] + 6
    rgb, alpha = sheet_top(dump, isle['min_y'] - 6, rim)
    col, on = downscale(rgb, alpha)
    col = ink_edges(col, on)
    px = to_image(col, on)
    mask = pin_tiles(px)
    # from under the hanging pool up: nothing else lies in the isle's box after the graft
    return [{'id': 'fish_top', 'world': 'world', 'x0': dump.x0, 'z0': dump.z0, 'yMin': isle['min_y'] - 16, 'yMax': 400,
             'cols': px.shape[1] // TILE, 'rows': px.shape[0] // TILE, 'probe': probes, '_px': px, '_mask': mask}]


# The main island's own colours on top of the isles' (it has beaches, snow, fields, brick roofs, the waste).
SAND = (168, 156, 116)
SNOW = (196, 198, 206)
EARTH = (108, 88, 68)
CROP = (166, 144, 76)
ROOF_TILE = (146, 80, 62)
BLOOM = (150, 110, 126)
TRUNK = (88, 70, 52)
MAIN_STARTS = ((-464, -208, 64), (-528, -176))    # the sheets' west and north edges: 512 blocks each, overlapping


def kind_main(name):
    """Colour of a column of the main island seen from above, by its highest block."""
    n = name
    if n in ('road', 'footpath'):
        return PAVE if n == 'road' else PATH
    if n in ('water', 'lily_pad', 'seagrass', 'tall_seagrass', 'kelp', 'kelp_plant'):
        return WATER
    if n in ('lava', 'magma_block'):
        return LAVA
    if 'cherry' in n or n == 'pink_petals':
        return BLOOM
    if 'leaves' in n or n.endswith('mushroom_block'):
        return TREE
    if n.endswith(('_log', '_wood')) or n == 'mushroom_stem':
        return TRUNK
    if n in ('wheat', 'hay_block', 'carrots', 'potatoes', 'beetroots', 'pumpkin', 'melon', 'farmland'):
        return CROP
    if n in ('sand', 'sandstone', 'smooth_sandstone', 'cut_sandstone', 'sandstone_slab', 'sandstone_stairs'):
        return SAND
    if n in ('snow_block', 'snow', 'powder_snow', 'calcite', 'diorite', 'white_concrete_powder', 'bone_block'):
        return SNOW
    if n in ('coarse_dirt', 'rooted_dirt', 'podzol', 'packed_mud', 'mud', 'dirt', 'soul_soil', 'brown_mushroom'):
        return EARTH
    if n in ('gravel', 'dirt_path', 'mud_bricks'):
        return PATH
    if 'copper' in n and 'ore' not in n and 'raw' not in n:
        return ROOF_COPPER
    if n.startswith(('deepslate_tile', 'deepslate_brick', 'cobbled_deepslate', 'polished_deepslate')):
        return ROOF_SLATE
    if n.startswith(('brick', 'granite', 'polished_granite', 'red_nether_brick')) or 'terracotta' in n:
        return ROOF_TILE
    if n.endswith(('_stairs', '_slab')) and ('oak' in n or 'spruce' in n or 'birch' in n or 'jungle' in n):
        return ROOF_WOOD
    if 'oak' in n or 'spruce' in n or 'birch' in n or 'jungle' in n or 'acacia' in n or 'mangrove' in n \
            or n in ('bookshelf', 'barrel', 'composter'):
        return WOOD
    if n.startswith(('stone_brick', 'cracked_stone_brick', 'mossy_stone_brick', 'chiseled_stone_brick', 'polished_',
                     'tuff_brick', 'chiseled_tuff', 'smooth_stone', 'cobblestone_', 'andesite_', 'mossy_cobblestone_')):
        return PAVE
    if n in ('grass_block', 'short_grass', 'tall_grass', 'fern', 'large_fern', 'moss_block', 'moss_carpet',
             'azalea', 'flowering_azalea', 'sweet_berry_bush', 'sugar_cane') or n.startswith('potted') \
            or n in ('dandelion', 'poppy', 'blue_orchid', 'allium', 'azure_bluet', 'oxeye_daisy', 'cornflower',
                     'lily_of_the_valley', 'sunflower', 'lilac', 'rose_bush', 'peony') or n.endswith('_tulip'):
        return LAND
    return ROCK


def main_sheets(main_dir):
    """The main island (Lullvane, AetherionHub/tools/mainisle/isle.py) from above. A sheet holds 512 x 512 blocks
    at most and the island is 1040 x 864, so it is six sheets, three by two, that overlap by 160 to 256 blocks:
    wherever a player stands, one sheet holds the whole window round them (36 blocks), as long as MiniMap.sheetAt
    takes the sheet they stand deepest in and not the first that covers them. Roads come from the generator's own
    plan (fields.npz), so a road under trees still shows. Proven by the slime of the four Leaps' pads."""
    dump = Dump(os.path.join(main_dir, 'dump'))
    isle = json.load(open(os.path.join(main_dir, 'isle.json'), encoding='utf-8'))
    assert dump.x0 % BLOCKS == 0 and dump.z0 % BLOCKS == 0
    b = dump.blocks
    solid = ~dump.airy[b]
    any_col = solid.any(axis=0)
    top = np.where(any_col, dump.sy - 1 - np.argmax(solid[::-1], axis=0), 0)
    zz, xx = np.nonzero(any_col)
    names = list(dump.names) + ['road', 'footpath']
    ids = np.zeros((dump.sz, dump.sx), dtype=np.int64)
    ids[zz, xx] = b[top[zz, xx], zz, xx]
    use = np.load(os.path.join(main_dir, 'fields.npz'))['use']
    # land.py: ROAD 1, STREET 2, PATH 3, RUINROAD 4, BRIDGE 11
    ids[np.isin(use, (1, 2, 4, 11)) & any_col] = len(names) - 2
    ids[(use == 3) & any_col] = len(names) - 1
    lut = np.array([kind_main(n) for n in names], dtype=np.float32)
    rgb = np.zeros((dump.sz, dump.sx, 3), dtype=np.float32)
    rgb[zz, xx] = lut[ids[zz, xx]]
    alpha = any_col.astype(np.float32)
    height = (top + dump.y0).astype(np.float32)
    nw = np.roll(np.roll(height, 1, axis=0), 1, axis=1)
    relief = np.clip((height - nw) * 0.045, -0.16, 0.14)
    relief[0, :] = 0
    relief[:, 0] = 0
    water = lut[ids].sum(axis=2) == sum(WATER)
    f = 1.0 + np.where(any_col & ~water, relief, 0) + np.clip((height - 70.0) / 600.0, -0.04, 0.2)
    rgb *= f[..., None]
    # the town's bells first: from Lullvane no Leap is in view distance, and a sheet only shows once a proof block
    # was seen in a loaded chunk
    probes = [{'x': int(math.floor(x)), 'y': int(y), 'z': int(math.floor(z)), 'block': 'minecraft:bell'}
              for x, y, z in (isle['marks'][n] for n in (
        'bell_hall', 'bell_wharf', 'bell_summit', 'bell_shrine'))]
    for name in ('leap_mining', 'leap_farming', 'leap_fishing', 'leap_forage'):
        x1, y1, z1, x2, y2, z2 = isle['marks'][name]['pad']
        x, z = (x1 + x2) // 2, (z1 + z2) // 2
        state = dump.block(x, y1, z).split('[')[0]
        assert state == 'minecraft:slime_block', (name, state)
        probes.append({'x': x, 'y': y1, 'z': z, 'block': state})
    out = []
    for r, z0 in enumerate(MAIN_STARTS[1]):
        for c, x0 in enumerate(MAIN_STARTS[0]):
            lx, lz = x0 - dump.x0, z0 - dump.z0
            assert lx >= 0 and lz >= 0 and lx + 512 <= dump.sx and lz + 512 <= dump.sz and x0 % BLOCKS == 0 \
                and z0 % BLOCKS == 0
            col, on = downscale(rgb[lz:lz + 512, lx:lx + 512], alpha[lz:lz + 512, lx:lx + 512])
            # the island's rim in ink; a sheet's own cut edge is no rim
            pad = np.pad(on, 1, mode='edge')
            edge = on & ~(pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:])
            col = col.copy()
            col[edge] = col[edge] * 0.45 + np.array(WALL_INK, dtype=np.float32) * 0.55
            px = to_image(col, on)
            mask = pin_tiles(px)
            out.append({'id': 'main_%s%s' % ('ns'[r], 'wme'[c]), 'world': 'world', 'x0': x0, 'z0': z0,
                        'yMin': -256, 'yMax': 400, 'cols': px.shape[1] // TILE, 'rows': px.shape[0] // TILE,
                        'probe': probes, '_px': px, '_mask': mask})
    return out


FORAGE_SHEET = (528, -432)      # the Foraging Isle's sheet: its west and north edges (the isle: x 528..980, z -421..12)


def forage_sheets(forage_dir):
    """The Foraging Isle (The Old Heart, AetherionForaging/tools/isle/isle.py) from above: one sheet, the whole isle,
    coloured like the main island (it is built with the same tools: snow on Frostpine, terracotta on Sunscar,
    blossom on the Blossom Shelf). Roads from the generator's plan (fields.npz), so the road under the crowns shows.
    The main island's main_ne reaches over the isle's west edge: MiniMap.sheetAt takes the sheet with ground painted
    under the player first. Proven by the slime of the pad home and the landing's ground."""
    dump = Dump(os.path.join(forage_dir, 'dump'))
    isle = json.load(open(os.path.join(forage_dir, 'isle.json'), encoding='utf-8'))
    assert dump.x0 % BLOCKS == 0 and dump.z0 % BLOCKS == 0
    b = dump.blocks
    solid = ~dump.airy[b]
    any_col = solid.any(axis=0)
    top = np.where(any_col, dump.sy - 1 - np.argmax(solid[::-1], axis=0), 0)
    zz, xx = np.nonzero(any_col)
    names = list(dump.names) + ['road', 'footpath']
    ids = np.zeros((dump.sz, dump.sx), dtype=np.int64)
    ids[zz, xx] = b[top[zz, xx], zz, xx]
    use = np.load(os.path.join(forage_dir, 'fields.npz'))['use']
    # land.py: ROAD 1, STREET 2, PATH 3, RUINROAD 4, BRIDGE 11 (the main island's codes)
    ids[np.isin(use, (1, 2, 4, 11)) & any_col] = len(names) - 2
    ids[(use == 3) & any_col] = len(names) - 1
    lut = np.array([kind_main(n) for n in names], dtype=np.float32)
    rgb = np.zeros((dump.sz, dump.sx, 3), dtype=np.float32)
    rgb[zz, xx] = lut[ids[zz, xx]]
    alpha = any_col.astype(np.float32)
    height = (top + dump.y0).astype(np.float32)
    nw = np.roll(np.roll(height, 1, axis=0), 1, axis=1)
    relief = np.clip((height - nw) * 0.045, -0.16, 0.14)
    relief[0, :] = 0
    relief[:, 0] = 0
    water = lut[ids].sum(axis=2) == sum(WATER)
    # the rings climb from 90 to 240: a gentler height tint than the main island's
    f = 1.0 + np.where(any_col & ~water, relief, 0) + np.clip((height - 110.0) / 900.0, -0.04, 0.16)
    rgb *= f[..., None]
    probes = []
    x1, y1, z1, x2, y2, z2 = isle['marks']['leap_return']['pad']
    x, z = (x1 + x2) // 2, (z1 + z2) // 2
    state = dump.block(x, y1, z).split('[')[0]
    assert state == 'minecraft:slime_block', state
    probes.append({'x': x, 'y': y1, 'z': z, 'block': state})
    m = isle['marks']['landing']
    lx, ly, lz = int(math.floor(m['x'])), int(m['y']), int(math.floor(m['z']))
    for dy in (1, 2, 3):
        short = dump.block(lx, ly - dy, lz).split('[')[0]
        if short.replace('minecraft:', '') not in AIRY | THIN:
            probes.append({'x': lx, 'y': ly - dy, 'z': lz, 'block': short})
            break
    x0, z0 = FORAGE_SHEET
    sx = min(512, dump.x0 + dump.sx - x0) // BLOCKS * BLOCKS
    sz = min(512, dump.z0 + dump.sz - z0) // BLOCKS * BLOCKS
    ox, oz = x0 - dump.x0, z0 - dump.z0
    assert ox >= 0 and oz >= 0 and x0 % BLOCKS == 0 and z0 % BLOCKS == 0
    col, on = downscale(rgb[oz:oz + sz, ox:ox + sx], alpha[oz:oz + sz, ox:ox + sx])
    col = ink_edges(col, on)
    px = to_image(col, on)
    mask = pin_tiles(px)
    # from far under the isle up: the isle's underside hangs to y -50, and nothing else lies in its box
    return [{'id': 'forage_top', 'world': 'world', 'x0': x0, 'z0': z0, 'yMin': -64, 'yMax': 400,
             'cols': px.shape[1] // TILE, 'rows': px.shape[0] // TILE, 'probe': probes, '_px': px, '_mask': mask}]


HUB_BOX = (-256, 256, -256, 256)     # x0, x1, z0, z1 searched for the hub island (it lies round 0 0)
HUB_WORLD = '@hub'                     # no game server has a world of this name: AetherionItems never shows it


def hub_columns(region_dir, box):
    """The highest block of every column in ``box`` from the region files: (names, top id [z, x], top y [z, x],
    any [z, x]). Read chunk by chunk, sections from the top down, so the whole world never sits in memory."""
    import sys
    sys.path.insert(0, HUB_TOOLS)
    import anvil
    x0, x1, z0, z1 = box
    w, h = x1 - x0, z1 - z0
    names, index = [], {}
    top_id = np.zeros((h, w), dtype=np.int32)
    top_y = np.full((h, w), -10_000, dtype=np.int32)
    for fn in sorted(os.listdir(region_dir)):
        if not fn.endswith('.mca'):
            continue
        for root in anvil._chunks(os.path.join(region_dir, fn)):
            bx, bz = root['xPos'] * 16, root['zPos'] * 16
            if bx + 15 < x0 or bx >= x1 or bz + 15 < z0 or bz >= z1:
                continue
            if root.get('Status', 'minecraft:full') not in ('minecraft:full', 'full'):
                continue
            secs = sorted(root.get('sections', []), key=lambda sec: -sec['Y'])
            got = np.zeros((16, 16), dtype=bool)                     # [z, x] of this chunk
            cid = np.zeros((16, 16), dtype=np.int32)
            cy = np.full((16, 16), -10_000, dtype=np.int32)
            for sec in secs:
                bs = sec.get('block_states')
                if not bs:
                    continue
                pal = [anvil.state_name(e).split('[')[0] for e in bs['palette']]
                if all(n in AIRY for n in pal):
                    continue
                if len(pal) == 1:
                    idx = np.zeros(4096, np.int32)
                else:
                    bits = max(4, math.ceil(math.log2(len(pal))))
                    per = 64 // bits
                    longs = np.array(bs['data'], dtype=np.int64).astype(np.uint64)
                    mask = np.uint64((1 << bits) - 1)
                    idx = np.zeros(per * len(longs), np.int32)
                    for k in range(per):
                        idx[k::per] = ((longs >> np.uint64(k * bits)) & mask).astype(np.int32)
                    idx = idx[:4096]
                ids = []
                for n in pal:
                    if n not in index:
                        index[n] = len(names)
                        names.append(n)
                    ids.append(index[n])
                ids = np.array(ids, np.int32)
                airy = np.array([n in AIRY for n in pal])
                cube = idx.reshape(16, 16, 16)                              # [y, z, x]
                solid = ~airy[cube]
                for ly in range(15, -1, -1):
                    new = solid[ly] & ~got
                    if new.any():
                        cid[new] = ids[cube[ly][new]]
                        cy[new] = sec['Y'] * 16 + ly
                        got |= new
                if got.all():
                    break
            zs = slice(max(bz, z0) - z0, min(bz + 16, z1) - z0)
            xs = slice(max(bx, x0) - x0, min(bx + 16, x1) - x0)
            czs = slice(max(bz, z0) - bz, min(bz + 16, z1) - bz)
            cxs = slice(max(bx, x0) - bx, min(bx + 16, x1) - bx)
            top_id[zs, xs] = cid[czs, cxs]
            top_y[zs, xs] = cy[czs, cxs]
    return names, top_id, top_y, top_y > -10_000


def hub_sheets(region_dir):
    """The lobby hub (AetherionPit's sky island) from above: one sheet over everything built round the spawn, coloured
    like the main island. Read from a survey of the live world (docs/mainisland/survey/pull.sh with the hub's
    folder): the hub was built from templates and patched live, no generator holds it whole. The sheet stands under
    a world no game server has (the hub has no AetherionItems; AetherionPit reads the copy in hubmap.json), so it
    needs no proof blocks."""
    names, top_id, top_y, any_col = hub_columns(region_dir, HUB_BOX)
    x0b, _, z0b, _ = HUB_BOX
    zz, xx = np.nonzero(any_col)
    assert len(zz), 'no blocks in the hub survey'
    # the sheet: everything built, on whole tiles, at most 512 x 512 blocks
    sx0 = (xx.min() + x0b) // BLOCKS * BLOCKS
    sz0 = (zz.min() + z0b) // BLOCKS * BLOCKS
    sx1 = -(-(xx.max() + x0b + 1) // BLOCKS) * BLOCKS
    sz1 = -(-(zz.max() + z0b + 1) // BLOCKS) * BLOCKS
    assert sx1 - sx0 <= 512 and sz1 - sz0 <= 512, ('hub too wide for one sheet', sx0, sx1, sz0, sz1)
    ox, oz = sx0 - x0b, sz0 - z0b
    w, h = sx1 - sx0, sz1 - sz0
    ids = top_id[oz:oz + h, ox:ox + w]
    on = any_col[oz:oz + h, ox:ox + w]
    height = top_y[oz:oz + h, ox:ox + w].astype(np.float32)
    lut = np.array([kind_main(n) for n in names], dtype=np.float32)
    rgb = np.zeros((h, w, 3), dtype=np.float32)
    rgb[on] = lut[ids[on]]
    alpha = on.astype(np.float32)
    base = float(np.median(height[on]))
    nw = np.roll(np.roll(height, 1, axis=0), 1, axis=1)
    relief = np.clip((height - nw) * 0.045, -0.16, 0.14)
    relief[0, :] = 0
    relief[:, 0] = 0
    water = (lut[ids].sum(axis=2) == sum(WATER)) & on
    f = 1.0 + np.where(on & ~water, relief, 0) + np.clip((height - base) / 300.0, -0.1, 0.16)
    rgb *= f[..., None]
    col, px_on = downscale(rgb, alpha)
    col = ink_edges(col, px_on)
    px = to_image(col, px_on)
    mask = pin_tiles(px)
    print('hub: sheet x %d..%d z %d..%d, ground at y %.0f (median), %d columns' % (sx0, sx1, sz0, sz1, base, on.sum()))
    return [{'id': 'hub_top', 'world': HUB_WORLD, 'x0': int(sx0), 'z0': int(sz0), 'yMin': -64, 'yMax': 400,
             'cols': px.shape[1] // TILE, 'rows': px.shape[0] // TILE, 'probe': [], '_px': px, '_mask': mask}]


DEEP_STRUCT = os.path.join(HERE, '..', '..', 'AetherionDungeons', 'src', 'main', 'resources', 'structures', 'hub')
DEEP_TOOLS = os.path.join(HERE, '..', '..', 'AetherionDungeons', 'tools', 'dungeon')
DEEP_WORLD = 'deep_undercroft'      # AetherionDungeons config hub.world
DEEP_ORIGIN = (0, 64, 0)            # hub.origin (x, floor row y, z): the template's min corner
DEEP_SCALE = 1                      # 1 block a px: the Undercroft is one room, at 2 it would be a stamp
# the Undercroft's own stones, seen from above: the swept hall pale, the aisle and each floor's door in its look
DEEP_KINDS = (
    (('packed_ice', 'blue_ice', 'ice'), (126, 176, 212)),
    (('snow_block', 'snow', 'powder_snow', 'calcite', 'diorite', 'polished_diorite'), (196, 202, 210)),
    (('blackstone', 'polished_blackstone', 'polished_blackstone_bricks', 'cracked_polished_blackstone_bricks',
      'gilded_blackstone', 'smooth_basalt', 'basalt'), (66, 58, 62)),
    (('magma_block', 'lava'), LAVA),
    (('deepslate_tiles', 'cracked_deepslate_tiles', 'polished_deepslate', 'deepslate_bricks',
      'cracked_deepslate_bricks', 'cobbled_deepslate', 'chiseled_deepslate'), (88, 90, 102)),
    (('polished_tuff', 'tuff_bricks', 'tuff', 'chiseled_tuff_bricks', 'chiseled_tuff'), (150, 146, 136)),
)


def kind_deep(name):
    n = name.split('[')[0].replace('minecraft:', '')
    for names, rgb in DEEP_KINDS:
        if n in names or any(n.startswith(k + '_') and ('slab' in n or 'stairs' in n) for k in names):
            return rgb
    if 'oak' in n or 'spruce' in n or 'carpet' in n or 'wool' in n:
        return WOOD
    return kind_floor(n)


def deep_sheets():
    """The Undercroft (the Deep's hub, AetherionDungeons/tools/dungeon/hub.py) from the inside (Robb 2026-12-18: "die
    map, oben rechts, soll gern vom inneren des dungeon hubs sein"): it lies under rock in a world of its own, so the
    map is its floor plan, read from the template the plugin pastes. Per column the floor a player stands on (the
    stair climbs south, lighter as it rises), walls and rock left clear with a dark rim, the big furniture (tables,
    fire baskets, the bench) a shade darker, so the bays read. One block a pixel (the sheet's own scale)."""
    import sys
    sys.path.insert(0, DEEP_TOOLS)
    import core
    pool = open(os.path.join(DEEP_STRUCT, 'pool.yml'), encoding='utf-8').read()
    base = int(pool.split('base:')[1].split()[0])
    (sx, sy, sz), pal, arr = core.read_structure(os.path.join(DEEP_STRUCT, 'undercroft.nbt'))
    names = ['air'] + [p.split('[')[0].replace('minecraft:', '') for p in pal]
    lookup = np.array(names)
    airy = np.isin(lookup, list(AIRY)) | np.isin(lookup, list(THIN))
    free = airy[arr]
    ground = ~free | (lookup == 'water')[arr]
    best = np.full((sz, sx), -1, dtype=np.int32)
    for y in range(base + 1, sy - 1):
        stand = ground[y - 1] & free[y] & free[y + 1]
        # the lowest place to stand: the hall's floor, and on the stair each step
        best[stand & (best < 0)] = y
    on = best >= 0
    # only what hangs together with the arrival (no cavity in a wall or over the vault)
    arrival = (44, 29)
    seen = np.zeros_like(on)
    todo = [arrival] if on[arrival] else []
    for t in todo:
        seen[t] = True
    while todo:
        z, x = todo.pop()
        for dz, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nz, nx = z + dz, x + dx
            if 0 <= nz < sz and 0 <= nx < sx and on[nz, nx] and not seen[nz, nx] \
                    and abs(int(best[nz, nx]) - int(best[z, x])) <= 1:
                seen[nz, nx] = True
                todo.append((nz, nx))
    on = seen
    assert on.sum() > 600, ('the Undercroft plan found too little floor', int(on.sum()))
    lut = np.array([kind_deep(n) for n in names], dtype=np.float32)
    rgb = np.zeros((sz, sx, 3), dtype=np.float32)
    zz, xx = np.nonzero(on)
    rgb[zz, xx] = lut[arr[best[zz, xx] - 1, zz, xx]]
    rise = np.clip((best - (base + 1)) / 10.0, 0.0, 1.0)
    rgb *= (1.0 + 0.22 * rise)[..., None]
    props = json.load(open(os.path.join(DEEP_STRUCT, 'undercroft.props.json'), encoding='utf-8'))['props']
    for p in props:
        if p.get('scale', 1.0) < 1.0 or p.get('y', 0) > base + 4:
            continue                       # small things and what hangs on walls or from the vault
        x, z = int(math.floor(p['x'])), int(math.floor(p['z']))
        if 0 <= x < sx and 0 <= z < sz and on[z, x]:
            rgb[z, x] *= 0.62
    # whole tiles: the room padded to 8-block tiles
    w = -(-sx // TILE) * TILE
    h = -(-sz // TILE) * TILE
    col = np.zeros((h, w, 3), dtype=np.float32)
    px_on = np.zeros((h, w), dtype=bool)
    col[:sz, :sx] = rgb
    px_on[:sz, :sx] = on
    col = ink_edges(col, px_on)
    px = to_image(col, px_on)
    mask = pin_tiles(px)
    ox, oy, oz = DEEP_ORIGIN
    print('deep: %d x %d blocks, %d floor columns, %d props marked' % (sx, sz, on.sum(), len(props)))
    # no proof blocks: no other server has a world of this name
    return [{'id': 'deep_hall', 'world': DEEP_WORLD, 'x0': ox, 'z0': oz, 'yMin': oy - 24, 'yMax': oy + 60,
             'scale': DEEP_SCALE, 'cols': px.shape[1] // TILE, 'rows': px.shape[0] // TILE, 'probe': [],
             '_px': px, '_mask': mask}]


def write_hub_copy():
    """AetherionPit's hubmap.json: the hub's sheets out of the registry (the same fields and glyphs)."""
    registry = json.load(open(REGISTRY, encoding='utf-8'))
    hub = {'scale': registry['scale'], 'tile': registry['tile'], 'base': registry['base'],
           'slotSize': registry['slotSize'], 'maps': [m for m in registry['maps'] if m['world'] == HUB_WORLD]}
    with open(HUB_REGISTRY, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(hub, f, indent=1)
        f.write('\n')


def write(sheets, prefix, preview=None):
    os.makedirs(TEX, exist_ok=True)
    os.makedirs(os.path.dirname(REGISTRY), exist_ok=True)
    registry = {'scale': SCALE, 'tile': TILE, 'maps': []}
    if os.path.exists(REGISTRY):
        registry = json.load(open(REGISTRY, encoding='utf-8'))
    kept = [m for m in registry.get('maps', []) if not m['id'].startswith(prefix)]
    used = {m['slot'] for m in kept} | {SWATCH_SLOT}
    maps = list(kept)
    for s in sheets:
        slot = 0
        while slot in used:
            slot += 1
        used.add(slot)
        px, mask = s.pop('_px'), s.pop('_mask')
        assert s['cols'] <= 32 and s['rows'] <= 32, 'a sheet is at most 32 x 32 tiles'
        Image.fromarray(px, 'RGBA').save(os.path.join(TEX, s['id'] + '.png'))
        if preview:
            os.makedirs(preview, exist_ok=True)
            big = Image.new('RGBA', (px.shape[1], px.shape[0]), (20, 18, 27, 255))
            big.alpha_composite(Image.fromarray(px, 'RGBA'))
            big.resize((px.shape[1] * 4, px.shape[0] * 4), Image.NEAREST).save(os.path.join(preview, s['id'] + '.png'))
        s['slot'] = slot
        s['tiles'] = ''.join('1' if v else '0' for v in mask.reshape(-1))
        maps.append(s)
    maps.sort(key=lambda m: m['slot'])
    registry = {'scale': SCALE, 'tile': TILE, 'base': CP_BASE, 'slotSize': SLOT_SIZE, 'maps': maps}
    with open(REGISTRY, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(registry, f, indent=1)
        f.write('\n')
    write_font(maps)
    print('minimap: %d sheets, %d tiles' % (len(maps), sum(m['tiles'].count('1') for m in maps)))


def swatch_providers():
    """The swatches: one strip per size, a square of every paint side by side (see the module's doc)."""
    providers = []
    for size in range(1, SWATCH_SIZES + 1):
        strip = Image.new('RGBA', (size * len(SWATCHES), size), (0, 0, 0, 0))
        for i, (_, rgb) in enumerate(SWATCHES):
            strip.paste(Image.new('RGBA', (size, size), rgb + (255,)), (i * size, 0))
        strip.save(os.path.join(TEX, 'swatch_%d.png' % size))
        chars = ''.join(chr(SWATCH_BASE + SWATCH_SIZES * i + size - 1) for i in range(len(SWATCHES)))
        providers.append({'type': 'bitmap', 'file': 'aetherion:font/map/swatch_%d.png' % size, 'ascent': 0,
                          'height': size, 'chars': [chars]})
    return providers


def write_font(maps):
    """map.json: the shift glyphs, one provider per sheet, the swatches."""
    os.makedirs(TEX, exist_ok=True)
    # the same shift glyphs as the carrier font, so a row of tiles is one run of text in this font
    advances = {}
    for i in range(8):
        advances[chr(NEG_SPACE + i)] = -(1 << i)
        advances[chr(POS_SPACE + i)] = 1 << i
    providers = [{'type': 'space', 'advances': advances}]
    for m in maps:
        rows = []
        for r in range(m['rows']):
            row = ''
            for c in range(m['cols']):
                on = m['tiles'][r * m['cols'] + c] == '1'
                row += chr(CP_BASE + SLOT_SIZE * m['slot'] + r * m['cols'] + c) if on else '\u0000'
            rows.append(row)
        providers.append({'type': 'bitmap', 'file': 'aetherion:font/map/%s.png' % m['id'], 'ascent': 0,
                          'height': TILE, 'chars': rows})
    providers.extend(swatch_providers())
    with open(FONT, 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'providers': providers}, f, indent=1)
        f.write('\n')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--isle')
    ap.add_argument('--farm', help='the output of AetherionFarming/tools/isle/isle.py (dump/, isle.json)')
    ap.add_argument('--fish', help='the output of AetherionFishing/tools/isle/isle.py (dump/, isle.json)')
    ap.add_argument('--main', help='the output of AetherionHub/tools/mainisle/isle.py (dump/, isle.json, fields.npz)')
    ap.add_argument('--forage', help='the output of AetherionForaging/tools/isle/isle.py (dump/, isle.json, fields.npz)')
    ap.add_argument('--hub', help="the lobby hub's world/region folder from a survey (pull.sh with the hub's folder)")
    ap.add_argument('--deep', action='store_true', help="the Undercroft's floor plan from the Dungeons hub template")
    ap.add_argument('--preview')
    ap.add_argument('--font', action='store_true', help='only write the font again (sheets from the registry)')
    args = ap.parse_args()
    if args.font:
        write_font(json.load(open(REGISTRY, encoding='utf-8'))['maps'])
    if args.isle:
        write(isle_sheets(args.isle), 'mine_', args.preview)
    if args.farm:
        write(farm_sheets(args.farm), 'farm_', args.preview)
    if args.fish:
        write(fish_sheets(args.fish), 'fish_', args.preview)
    if args.main:
        write(main_sheets(args.main), 'main_', args.preview)
    if args.forage:
        write(forage_sheets(args.forage), 'forage_', args.preview)
    if args.deep:
        write(deep_sheets(), 'deep_', args.preview)
    if args.hub:
        write(hub_sheets(args.hub), 'hub_', args.preview)
        write_hub_copy()


if __name__ == '__main__':
    main()
