#!/usr/bin/env python3
"""World props (2026-12-01): item models for the props a world lists in its decor.json (AetherionCore's WorldDecor
shows them as item displays) and for the ones a plugin moves (the Morningbell quarry cart and its load). Made for
Morningbell, the tutorial isle, first; any world can list them.

    python gen_world_props.py

Writes assets/aetherion/models/item/world/*.json and assets/aetherion/textures/item/world/*.png under
AetherionItems/resourcepack, and the CustomModelData entries for minecraft:turtle_scute into gui_icons.json
(build_served_pack.py copies both folders and merges the codes into the served pack). The world generator that
places them mirrors the codes (AetherionTutorial/tools/isle/decor.py), and so does the quarry cart
(de.aetherion.tutorial.isle.QuarryWorks).

Robb, 2026-12-01: "Custom Props, nicht einfach nur diese normalen Blöcke ... was zu dieser Tutorial Map passt" and
"ein Custom-Prop-Modell für die Mine, beziehungsweise für das Kart und die Schienen". So: a family of lamps in the
island's own timber, stone and black iron (a street lamp, a twin one for squares, a wall lantern for doors, a low
one for bridges and steps, a quay lamp on a mooring pile), the quarry's track, its buffer, a mine tub with its load,
the coal bunker it tips into, the miners' tool rack, a pallet of dressed stone, a wheelbarrow, and finger posts
whose boards show where a way goes by a picture (the game's own item icons), not by a word.

Model space: 16 px = 1 block, every coordinate inside -16..32, rotations of elements only by -45/-22.5/0/22.5/45
(main() checks both). Tall props stand with their foot at y = -16 (lift 1.5 blocks), low ones at y = 0 (lift 0.5);
FOOT below says which, and decor.py reads the same numbers. A prop faces +z (its front, the way it looks or
points) and reaches out to +x (the lamps' arm, the boards' tip).
"""
import json
import math
import os
import random
import sys

from PIL import Image

import dungeon_props
import fade_props
import farm_props
import fish_props
import forage_props
import interior_props
import life_props
import main_props
import capital_props
import mine_props
import scene_props
import secret_props
import walk_props
import ship_tools
import cloth_props
from gen_hub_props import box, face_box, tiled
from gen_isle_props import display_for, check

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
MODELS = os.path.join(PACK, 'models', 'item', 'world')
TEX = os.path.join(PACK, 'textures', 'item', 'world')
MATERIAL = 'turtle_scute'
NS = 'aetherion:item/world/'

CODES = {
    # the lamps
    'lamp': 8401,
    'lamp_twin': 8402,
    'lamp_wall': 8403,
    'lamp_low': 8404,
    'lamp_quay': 8405,
    'lantern_top': 8406,
    # the quarry
    'rail': 8410,
    'rail_buffer': 8411,
    'cart': 8412,
    'cart_load': 8413,
    'ore_bin': 8414,
    'tool_rack': 8415,
    'stone_pallet': 8416,
    'wheelbarrow': 8417,
    # finger posts: the post, and one board per destination (the picture says where it goes)
    'signpost': 8420,
    'board_bell': 8421,
    'board_harbour': 8422,
    'board_quarry': 8423,
    'board_forge': 8424,
    'board_village': 8425,
    'board_farm': 8426,
    'board_fold': 8427,
    'board_watch': 8428,
    'board_light': 8429,
    'board_flat': 8430,
    'board_camp': 8431,
    # by the water
    'rowboat': 8435,
    'fish_rack': 8436,
    'creels': 8437,
    'sacks': 8438,
    # the Old Watch
    'weapon_rack': 8440,
    # the summit: the bell every newcomer rings (the frame stands in decor.json, the bell is the tutorial's display)
    'bell_frame': 8445,
    'morning_bell': 8446,
    # the Mining Isle (2026-12-04): pit lamps for the mine and the station bell of the lift
    'pit_lamp': 8450,
    'pit_lamp_twin': 8451,
    'pit_lamp_wall': 8452,
    'station_bell': 8453,
    # second round (2026-12-05): the miner's lamp on a hook and standing (every lantern on the isle is one of
    # ours), the sheave of the Headframe and its hoist rope
    'pit_lamp_hang': 8454,
    'pit_lamp_stand': 8455,
    'pit_lamp_stand_soul': 8456,
    'sheave_wheel': 8457,
    'hoist_rope': 8458,
    # third run (2026-12-05, Robb: "custom seil prop mit so ner art teil ... schiffe im hafen"): the bollard a ship is
    # made fast to, a length of mooring line, and the name plate over a chest (Quests' exploration chests)
    'bollard': 8460,
    'mooring_rope': 8461,
    'chest_plate': 8462,
    # fourth run (2026-12-06, Robb: "eine art coole world map. wie hypixel skyblock ... an die wand, neben dem
    # casino"): the wall map, a framed sheet painted from the real world by gen_world_map.py
    'world_map': 8463,
    # fourth run, round 2 (2026-12-06, Robb: "kleine vögel props ... die treppen runter ... das die dann los
    # fliegen"): a small bird sitting, and the same bird in flight with its wings up and down (two frames)
    'bird_sit': 8464,
    'bird_fly_up': 8465,
    'bird_fly_down': 8466,
    # last polish (2026-12-09, Robb: "echte Bänke ... passend zu ner Mine ... Stühle ... Tische", "prop drill"): the
    # mine's own furniture, the tunnelling crew's rock drill, a stack of pit props and a tub that left the rails
    'mine_bench': 8470,
    'mine_chair': 8471,
    'mine_table': 8472,
    'rock_drill': 8473,
    'timber_stack': 8474,
    'cart_tipped': 8475,
    # a marker's column of light (Core LightPillar): the skyways of Origin; our own, no particles, no beacon
    'light_pillar': 8476,
    # the last mining run (2026-12-09, the plan: "ein vermisster Kumpel zum Finden"): what Jost left behind on his
    # way down (AetherionMining LostMiner): a note nailed to a wall, his snap tin, his pick, his helmet
    'lost_note': 8477,
    'lost_tin': 8478,
    'lost_pick': 8479,
    'lost_helmet': 8480,
}

# the farm family (2026-12-12, the Farming Isle): shapes and textures in farm_props.py, codes 8481..8503
CODES.update(farm_props.CODES)
# the fishing family (2026-12-12, the cast's lure fish and the Fishing Isle): fish_props.py, codes from 8504
CODES.update(fish_props.CODES)
# the main island's family (2026-12-16, the rebuilt mmo-r main island): main_props.py, codes from 8600
CODES.update(main_props.CODES)
# the Shabby Mine's and the summit's family (2026-12-17, the main island's polish): mine_props.py, codes 8900..8939
CODES.update(mine_props.CODES)
# the dungeon family (2026-12-16, the rebuilt dungeons: hub, rooms, gates): dungeon_props.py, codes from 9000
CODES.update(dungeon_props.CODES)
# the capital's family (2026-12-17, Lullvane's polish: the market's other stalls, the shops' wares): capital_props.py,
# codes 8940..8969
CODES.update(capital_props.CODES)
# the interiors' family (2026-12-17, the main island's furnished rooms): interior_props.py, codes 8800..8899
CODES.update(interior_props.CODES)
# the island people's working gear (2026-12-17, the life round: AetherionQuests' LifeWork): life_props.py, 8970..8999
CODES.update(life_props.CODES)
# the Foraging Isle's family (2026-12-17, the rebuilt Foraging Isle): forage_props.py, codes from 9400 (9467 today)
CODES.update(forage_props.CODES)
# the main island's scenes and its lamps by the hour (2026-12-17, round islelife: AetherionCore world.scene):
# scene_props.py, codes 9500..9599 (the street lamps' unlit twins, the cog, the smack, the beam ...)
assert not set(forage_props.CODES.values()) & set(scene_props.CODES.values()), 'forage and scene codes overlap'
CODES.update(scene_props.CODES)
# walk_props.py, codes 9600..9659 (round islewalk: the crane's slewing head, the waving flags, ...)
assert not set(CODES.values()) & set(walk_props.CODES.values()), 'walk codes overlap'
CODES.update(walk_props.CODES)
# secret_props.py, codes 9620..9649 (round islewalk: the Hollow under Skyreach's west rim, mainisle/secret.py)
assert not set(CODES.values()) & set(secret_props.CODES.values()), 'secret codes overlap'
CODES.update(secret_props.CODES)
# fade_props.py, codes 9660..9679 (round islewalk: the street lamps' dim twins, shown while a lamp fades)
assert not set(CODES.values()) & set(fade_props.CODES.values()), 'fade codes overlap'
CODES.update(fade_props.CODES)
# ship_tools.py, codes 9690..9699 (round islewalk: the shipwrights' tools at the slip, the lines man's rope, the gavel)
assert not set(CODES.values()) & set(ship_tools.CODES.values()), 'ship tool codes overlap'
CODES.update(ship_tools.CODES)
assert len(set(CODES.values())) == len(CODES), 'two models share a code'

# Where the model's foot is (px): -16 for the tall props, 0 for the low ones. decor.py lifts a prop by
# (8 - foot) / 16 blocks (times its scale) so the foot stands on the floor of its cell.
FOOT = {name: -16 for name in ('lamp', 'lamp_twin', 'lamp_quay', 'signpost', 'bell_frame', 'morning_bell',
                                'pit_lamp', 'pit_lamp_twin')}

WOOD = 'minecraft:block/stripped_dark_oak_log'
SPRUCE = 'minecraft:block/stripped_spruce_log'
PLANK = 'minecraft:block/spruce_planks'
PLANK_D = 'minecraft:block/dark_oak_planks'
IRON = 'minecraft:block/polished_blackstone'
STONE = 'minecraft:block/stone_bricks'
MOSSY = 'minecraft:block/mossy_stone_bricks'
ROPE = NS + 'rope'
GOLD = 'minecraft:block/gold_block'
COAL = 'minecraft:block/coal_block'
GLASS = NS + 'lantern_glass'
GLASS_SOUL = NS + 'lantern_glass_soul'
BRASS = NS + 'brass'
BRONZE = NS + 'bronze'
LIGHT = NS + 'light_pillar'
LIGHT_RING = NS + 'light_ring'


# ----------------------------------------------------------------------------- textures

FOOT.update(farm_props.FOOT)
FOOT.update(fish_props.FOOT)
FOOT.update(main_props.FOOT)
FOOT.update(mine_props.FOOT)
FOOT.update(dungeon_props.FOOT)
FOOT.update(capital_props.FOOT)
FOOT.update(interior_props.FOOT)
FOOT.update(life_props.FOOT)
FOOT.update(forage_props.FOOT)


def _save(img, name):
    os.makedirs(TEX, exist_ok=True)
    img.save(os.path.join(TEX, name + '.png'))


def _paint(name, seed, vary, fn, size=16):
    rng = random.Random(seed)
    img = Image.new('RGBA', (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            c = fn(x, y)
            if c is None:
                px[x, y] = (0, 0, 0, 0)
                continue
            n = rng.randint(-vary, vary)
            px[x, y] = tuple(max(0, min(255, v + n)) for v in c[:3]) + (c[3] if len(c) > 3 else 255,)
    _save(img, name)


def _mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


def paint_textures():
    def glass(x, y):
        """a pane of lantern glass with the flame behind it: warm, brightest low in the middle, sooted at the top"""
        dx = (x - 7.5) / 8.0
        dy = (y - 9.5) / 9.0
        glow = max(0.0, 1.0 - (dx * dx * 1.6 + dy * dy))
        base = _mix((214, 120, 44), (255, 226, 140), glow)
        if glow > 0.72:
            base = _mix(base, (255, 248, 214), (glow - 0.72) / 0.28)
        if y <= 1:
            base = _mix(base, (70, 46, 30), 0.45 if y == 0 else 0.2)
        if x in (0, 15):
            base = _mix(base, (96, 62, 34), 0.25)
        return base
    _paint('lantern_glass', 811, 3, glass)

    def feather(x, y):
        # a sparrow's back: warm brown with darker streaks and a lighter edge to every feather row
        base = (122, 86, 52)
        if (x + y * 2) % 5 == 0:
            base = (84, 58, 34)
        if y % 4 == 3:
            base = (158, 122, 80)
        return base
    _paint('bird_feather', 6401, 6, feather)
    _paint('bird_belly', 6402, 6, lambda x, y: (214, 196, 162) if y > 3 else (176, 150, 112))
    _paint('bird_misc', 6403, 2, lambda x, y: (40, 30, 24) if x < 8 else (214, 160, 60))

    def glass_soul(x, y):
        """the same pane over a soul flame: the cold blue of the lamps on the cavern floor"""
        dx = (x - 7.5) / 8.0
        dy = (y - 9.5) / 9.0
        glow = max(0.0, 1.0 - (dx * dx * 1.6 + dy * dy))
        base = _mix((28, 110, 132), (120, 226, 236), glow)
        if glow > 0.72:
            base = _mix(base, (222, 252, 255), (glow - 0.72) / 0.28)
        if y <= 1:
            base = _mix(base, (24, 40, 52), 0.45 if y == 0 else 0.2)
        if x in (0, 15):
            base = _mix(base, (30, 62, 78), 0.25)
        return base
    _paint('lantern_glass_soul', 820, 3, glass_soul)

    def rail_top(x, y):
        """the running face of a rail: polished by the wheels, a little rust at the edges"""
        if x in (0, 15):
            return (122, 98, 84)
        return (196, 196, 202) if (x + y * 3) % 7 else (176, 176, 184)
    _paint('rail_top', 812, 6, rail_top)

    def rail_side(x, y):
        """the web of a rail: dark iron, streaks of rust running down"""
        rust = (x * 5 + y) % 11 == 0 or (x * 3 + 2) % 13 == 0
        return (120, 74, 48) if rust else (62, 60, 64)
    _paint('rail_side', 813, 7, rail_side)

    def burlap(x, y):
        """sackcloth: a loose weave of pale jute"""
        warp = (x % 2 == 0)
        weft = (y % 2 == 0)
        c = (196, 170, 120)
        if warp and weft:
            c = (214, 190, 140)
        elif not warp and not weft:
            c = (170, 144, 98)
        return c
    _paint('burlap', 814, 6, burlap)

    def board(x, y):
        """a finger board: weathered planks, a darker rim, the grain running along the board"""
        if y in (0, 15) or x in (0, 15):
            return (92, 62, 38)
        c = (176, 132, 84) if (y // 5) % 2 == 0 else (164, 122, 76)
        if (x * 7 + y * 3) % 17 == 0:
            c = _mix(c, (90, 60, 36), 0.4)
        return c
    _paint('board', 815, 6, board)

    def rope(x, y):
        """hemp rope: three strands twisted, the lay running across the rope"""
        k = (x + y) % 6
        if k in (0, 1):
            return (124, 94, 58)
        if k in (2, 3):
            return (178, 146, 98)
        return (158, 126, 82)
    _paint('rope', 817, 5, rope)

    def note(x, y):
        """a sheet torn from a shift book: cream paper, a few lines of pencil, a dog-ear, a stain"""
        if x + (15 - y) < 3:
            return None
        c = (226, 212, 176)
        if y in (3, 5, 7, 9, 11) and 2 <= x <= (13, 12, 13, 9, 11)[(y - 3) // 2] and (x * 5 + y) % 7 != 0:
            c = (74, 66, 58)
        if y == 13 and 8 <= x <= 12:
            c = (74, 66, 58)
        if (x - 11) ** 2 + (y - 12) ** 2 < 5 and c[0] > 200:
            c = (206, 186, 142)
        if x in (0, 15) or y in (0, 15):
            c = _mix(c, (150, 128, 92), 0.5)
        return c
    _paint('note', 819, 3, note)

    def hawser(x, y):
        """a ship's mooring line: thick tarred hemp, three strands laid right-handed, dark in the lay"""
        k = (x + y * 2) % 6
        if k == 0:
            return (74, 58, 36)
        if k in (1, 5):
            return (128, 102, 64)
        if k == 3:
            return (176, 148, 100)
        return (154, 126, 82)
    _paint('hawser', 821, 5, hawser)

    def gilt(x, y):
        """old gilding on a carved frame: warm gold, a bright edge above, worn dark in the hollows"""
        c = (206, 160, 62)
        if y % 8 == 0:
            c = (244, 212, 120)
        elif y % 8 == 7:
            c = (132, 92, 34)
        elif (x * 3 + y) % 11 == 0:
            c = (176, 130, 48)
        return c
    _paint('gilt', 822, 5, gilt)

    def plate_panel(x, y):
        """the plate's panel: night-blue lacquer, a little lighter towards the middle"""
        d = abs(y - 7.5) / 7.5
        return _mix((30, 34, 62), (16, 18, 36), d)
    _paint('plate_panel', 823, 2, plate_panel)

    def plate_cloth(x, y):
        """a pennant: royal blue cloth with a fine weave"""
        return (44, 64, 148) if (x + y) % 3 else (34, 50, 124)
    _paint('plate_cloth', 824, 4, plate_cloth)

    def wicker(x, y):
        """a creel: willow wands woven round, the ribs showing through"""
        if x % 4 == 0:
            return (110, 84, 52)
        if (x // 2 + y) % 2 == 0:
            return (178, 146, 96)
        return None
    _paint('wicker', 816, 6, wicker)

    def brass(x, y):
        """a miner's lamp: worn brass, a bright streak where hands polish it, dull in the seams"""
        c = (186, 142, 58)
        if x in (5, 6):
            c = (232, 196, 104)
        elif x in (4, 7):
            c = (208, 166, 78)
        if y % 5 == 4:
            c = _mix(c, (104, 74, 30), 0.45)
        if x in (0, 15):
            c = _mix(c, (104, 74, 30), 0.3)
        return c
    _paint('brass', 818, 5, brass)

    def bronze(x, y):
        """a bell cast in bronze: brown and warm, green where the damp of the shaft got at it"""
        c = (138, 96, 54)
        if x in (4, 5):
            c = (172, 126, 74)
        if (x * 5 + y * 3) % 13 == 0 and y > 8:
            c = _mix(c, (84, 132, 110), 0.55)
        if y in (0, 15):
            c = _mix(c, (70, 46, 26), 0.4)
        return c
    _paint('bronze', 819, 5, bronze)
    paint_light()


def paint_light():
    """The marker's column of light: pale moon blue, strongest at the foot and gone at the top, with a few soft
    threads running up it; and the ring that lies round its foot. Both are see-through, drawn full bright."""
    size = 64
    rng = random.Random(8476)
    threads = [(rng.uniform(0, size), rng.uniform(1.2, 3.0), rng.uniform(0.35, 0.8)) for _ in range(7)]
    img = Image.new('RGBA', (size, size))
    px = img.load()
    for y in range(size):
        up = 1.0 - y / (size - 1.0)                       # 0 at the foot (bottom row), 1 at the top
        fade = (1.0 - up) ** 1.3
        for x in range(size):
            edge = 1.0 - abs((x + 0.5) / size * 2.0 - 1.0) ** 2.2      # softer towards the tube's corners
            t = 0.0
            for cx, wd, strength in threads:
                d = min(abs(x - cx), size - abs(x - cx))
                t = max(t, strength * max(0.0, 1.0 - d / wd))
            a = (0.32 + 0.50 * t) * edge * fade + 0.12 * fade * fade
            c = _mix((150, 214, 255), (244, 252, 255), min(1.0, 0.25 + t + 0.4 * (1.0 - up) ** 3))
            px[x, y] = c + (max(0, min(255, int(a * 255))),)
    _save(img, 'light_pillar')
    ring = Image.new('RGBA', (size, size))
    px = ring.load()
    for y in range(size):
        for x in range(size):
            dx, dy = (x + 0.5) / size * 2.0 - 1.0, (y + 0.5) / size * 2.0 - 1.0
            r = math.hypot(dx, dy)
            band = max(0.0, 1.0 - abs(r - 0.84) / 0.07)              # the ring itself
            glow = max(0.0, 1.0 - r / 0.84) ** 2 * 0.22               # a faint pool inside it
            ang = (math.degrees(math.atan2(dy, dx)) + 360.0) % 45.0   # eight short gaps: a dial, not a hoop
            gap = 0.25 if ang < 5.0 and band > 0 else 1.0
            a = min(1.0, band * 0.85 * gap + glow)
            c = _mix((150, 214, 255), (244, 252, 255), band)
            px[x, y] = c + (int(a * 255),)
    _save(ring, 'light_ring')


# ----------------------------------------------------------------------------- pieces

def _face_full(e, faces, tex):
    for f in faces:
        e['faces'][f] = {'texture': tex, 'uv': [0, 0, 16, 16]}
    return e


def lantern(cx, cz, top, k=1.0, hang=True):
    """A lantern of black iron and warm glass, centred on (cx, cz), its ring at `top` (hanging) or its foot at
    `top` (hang=False: standing). k scales it. Returns (elements, centre of the glass)."""
    I = '#i'
    w = 7.0 * k
    h = 6.2 * k
    plate, band, roof, ring = 0.9 * k, 0.8 * k, 1.0 * k, 1.2 * k
    total = plate + h + band + 2 * roof + 0.9 * k + ring
    y0 = top - total if hang else top
    els = []
    if hang:
        els.append(box([cx - 0.9 * k, y0 - 1.0 * k, cz - 0.9 * k], [cx + 0.9 * k, y0, cz + 0.9 * k], I))
    a, b = w / 2.0, w / 2.0 + 0.4 * k
    els.append(box([cx - b, y0, cz - b], [cx + b, y0 + plate, cz + b], I))
    g0, g1 = y0 + plate, y0 + plate + h
    g = face_box([cx - a + 0.3 * k, g0, cz - a + 0.3 * k], [cx + a - 0.3 * k, g1, cz + a - 0.3 * k], I)
    _face_full(g, ('north', 'south', 'east', 'west'), '#g')
    g['shade'] = False
    els.append(g)
    p = 0.55 * k
    for sx in (-1, 1):
        for sz in (-1, 1):
            x, z = cx + sx * (a - p / 2), cz + sz * (a - p / 2)
            els.append(box([x - p, g0, z - p], [x + p, g1, z + p], I))
    if k >= 0.75:
        # a mullion down the middle of each pane
        m = 0.3 * k
        for (x0, z0, x1, z1) in ((cx - m, cz + a - 0.35 * k, cx + m, cz + a - 0.05 * k),
                                 (cx - m, cz - a + 0.05 * k, cx + m, cz - a + 0.35 * k),
                                 (cx + a - 0.35 * k, cz - m, cx + a - 0.05 * k, cz + m),
                                 (cx - a + 0.05 * k, cz - m, cx - a + 0.35 * k, cz + m)):
            els.append(box([x0, g0, z0], [x1, g1, z1], I))
    els.append(box([cx - b, g1, cz - b], [cx + b, g1 + band, cz + b], I))
    r0 = g1 + band
    els.append(box([cx - a, r0, cz - a], [cx + a, r0 + roof, cz + a], I))
    c = a - 1.4 * k
    els.append(box([cx - c, r0 + roof, cz - c], [cx + c, r0 + 2 * roof, cz + c], I))
    d = 0.9 * k
    els.append(box([cx - d, r0 + 2 * roof, cz - d], [cx + d, r0 + 2 * roof + 0.9 * k, cz + d], I))
    t = r0 + 2 * roof + 0.9 * k
    els.append(box([cx - 0.7 * k, t, cz - 0.25 * k], [cx + 0.7 * k, t + ring, cz + 0.25 * k], I))
    return els, (cx, (g0 + g1) / 2.0, cz)


def texture_vars(m):
    """A face may only name a texture variable ('#x'): the client looks a bare path up as a variable name, finds
    none and draws the missing texture (the harbour's cog and the shipwright's boat were magenta and black,
    2026-12-17). Every bare path a face names becomes a variable of the model's own."""
    tx = m.setdefault('textures', {}) if any(not f.get('texture', '#').startswith('#')
                                             for e in m.get('elements', ()) for f in e.get('faces', {}).values()) \
        else m.get('textures', {})
    names = {v: k for k, v in tx.items() if k != 'particle'}
    for e in m.get('elements', ()):
        for f in e.get('faces', {}).values():
            t = f.get('texture', '#')
            if t.startswith('#'):
                continue
            if t not in names:
                k = 'v%d' % len(names)
                while k in tx:
                    k += '_'
                tx[k] = t
                names[t] = k
            f['texture'] = '#' + names[t]
    return m


def model(textures, elements, particle=None):
    tx = dict(textures)
    tx['particle'] = particle or next(iter(textures.values()))
    return {'textures': tx, 'elements': elements, 'display': display_for(elements)}


def child(parent_elements, parent_ref, textures=None):
    out = {'parent': parent_ref, 'display': display_for(parent_elements)}
    if textures:
        out['textures'] = dict(textures)
    return out


# ----------------------------------------------------------------------------- the lamps

def lamp(arms=(1,)):
    """The Morningbell street lamp: a stepped stone plinth gone mossy at the foot, a dark timber post (thicker
    below), black iron bands, a finial; an arm with an iron brace, and a lantern hanging from it on a short chain.
    Drawn three blocks high (foot at y = -16); decor.py stands it a little bigger."""
    S, M, W, I = '#s', '#m', '#w', '#i'
    els = [
        box([3.0, -16.0, 3.0], [13.0, -14.4, 13.0], M),
        box([4.0, -14.4, 4.0], [12.0, -12.6, 12.0], S),
        box([4.6, -12.6, 4.6], [11.4, -11.6, 11.4], I),
    ]
    els += tiled([5.0, -11.6, 5.0], [11.0, -4.0, 11.0], W)
    els.append(box([4.6, -4.6, 4.6], [11.4, -3.6, 11.4], I))
    els += tiled([6.0, -3.6, 6.0], [10.0, 25.0, 10.0], W)
    els += [
        box([5.6, 9.0, 5.6], [10.4, 10.0, 10.4], I),
        box([5.2, 25.0, 5.2], [10.8, 26.4, 10.8], I),
        box([6.2, 26.4, 6.2], [9.8, 27.6, 9.8], W),
        box([6.8, 27.6, 6.8], [9.2, 29.4, 9.2], I),
        box([7.4, 29.4, 7.4], [8.6, 30.8, 8.6], '#t'),
    ]
    lights = []
    for d in arms:
        if d > 0:
            els += [
                box([10.0, 21.4, 7.2], [27.4, 22.8, 8.8], W, uv=[0, 7, 16, 9]),
                box([27.4, 21.0, 6.9], [28.6, 23.2, 9.1], I),
                box([8.9, 16.8, 7.5], [18.3, 18.0, 8.5], I, rot={'angle': 45, 'axis': 'z', 'origin': [13.6, 17.4, 8.0]}),
                box([24.5, 19.2, 7.5], [25.5, 21.4, 8.5], I),
                box([10.0, 20.6, 6.9], [11.6, 23.6, 9.1], I),
            ]
            lx = 25.0
        else:
            els += [
                box([-11.4, 21.4, 7.2], [6.0, 22.8, 8.8], W, uv=[0, 7, 16, 9]),
                box([-12.6, 21.0, 6.9], [-11.4, 23.2, 9.1], I),
                box([-2.3, 16.8, 7.5], [7.1, 18.0, 8.5], I, rot={'angle': -45, 'axis': 'z', 'origin': [2.4, 17.4, 8.0]}),
                box([-9.5, 19.2, 7.5], [-8.5, 21.4, 8.5], I),
                box([4.4, 20.6, 6.9], [6.0, 23.6, 9.1], I),
            ]
            lx = -9.0
        lan, centre = lantern(lx, 8.0, 19.2)
        els += lan
        lights.append(centre)
    tex = {'s': STONE, 'm': MOSSY, 'w': WOOD, 'i': IRON, 'g': GLASS, 't': GOLD}
    return model(tex, els, particle=WOOD), lights


def lamp_wall():
    """A lantern on a wrought bracket for a house wall: the rose against the wall (the model's back, z = 0), the
    arm out to the front, the lantern hanging below it. Its cell is the air in front of the wall, about head high
    and a half; the lantern hangs into the cell below."""
    I = '#i'
    els = [
        box([5.2, 2.0, 0.0], [10.8, 12.0, 1.0], I),
        box([6.6, 0.6, 0.0], [9.4, 2.0, 1.0], I),
        box([6.6, 12.0, 0.0], [9.4, 13.6, 1.0], I),
        box([7.3, 9.4, 1.0], [8.7, 10.6, 12.0], I),
        box([7.0, 10.0, 11.4], [9.0, 12.2, 12.6], I),
        box([7.5, 5.7, -0.3], [8.5, 6.7, 8.7], I, rot={'angle': -45, 'axis': 'x', 'origin': [8.0, 6.2, 4.2]}),
        box([7.5, 7.0, 9.4], [8.5, 9.4, 10.4], I),
    ]
    lan, centre = lantern(8.0, 9.9, 7.0, k=0.82)
    els += lan
    return model({'i': IRON, 'g': GLASS}, els, particle=IRON), [centre]


def lamp_low():
    """A low lantern for bridges, steps and quays: a stone pillar a block high and a lantern standing on it."""
    S, M, I = '#s', '#m', '#i'
    els = [
        box([3.4, 0.0, 3.4], [12.6, 1.6, 12.6], M),
        box([4.4, 1.6, 4.4], [11.6, 3.0, 11.6], S),
        box([5.2, 3.0, 5.2], [10.8, 12.6, 10.8], S),
        box([4.2, 12.6, 4.2], [11.8, 14.2, 11.8], S),
        box([5.2, 14.2, 5.2], [10.8, 15.0, 10.8], I),
    ]
    lan, centre = lantern(8.0, 8.0, 15.0, k=0.9, hang=False)
    els += lan
    return model({'s': STONE, 'm': MOSSY, 'i': IRON, 'g': GLASS}, els, particle=STONE), [centre]


def lantern_top():
    """Just the lantern, standing on a black iron seat: for the head of a post, a pier or a parapet."""
    I = '#i'
    els = [box([4.0, 0.0, 4.0], [12.0, 0.8, 12.0], I), box([5.0, 0.8, 5.0], [11.0, 1.4, 11.0], I)]
    lan, centre = lantern(8.0, 8.0, 1.4, k=1.0, hang=False)
    els += lan
    return model({'i': IRON, 'g': GLASS}, els, particle=IRON), [centre]


def lamp_quay():
    """A mooring pile with a ship's lantern on its head: weathered timber, iron bands, a coil of rope."""
    P, I, R, D = '#p', '#i', '#r', '#d'
    els = tiled([4.4, -16.0, 4.4], [11.6, 6.0, 11.6], P)
    for y in (-8.6, 2.2):
        els.append(box([4.0, y, 4.0], [12.0, y + 1.0, 12.0], I))
    for (y0, r) in ((-13.6, 4.4), (-12.4, 4.3)):
        els += [
            box([8 - r, y0, 8 + r - 1.1], [8 + r, y0 + 1.1, 8 + r], R),
            box([8 - r, y0, 8 - r], [8 + r, y0 + 1.1, 8 - r + 1.1], R),
            box([8 - r, y0, 8 - r + 1.1], [8 - r + 1.1, y0 + 1.1, 8 + r - 1.1], R),
            box([8 + r - 1.1, y0, 8 - r + 1.1], [8 + r, y0 + 1.1, 8 + r - 1.1], R),
        ]
    els.append(box([4.0, 6.0, 4.0], [12.0, 7.2, 12.0], D))
    lan, centre = lantern(8.0, 8.0, 7.2, k=1.0, hang=False)
    els += lan
    # a carrying handle over the lantern
    els += [
        box([3.6, 14.4, 7.6], [4.4, 21.8, 8.4], I),
        box([11.6, 14.4, 7.6], [12.4, 21.8, 8.4], I),
        box([3.6, 21.8, 7.6], [12.4, 22.6, 8.4], I),
    ]
    tex = {'p': 'minecraft:block/stripped_oak_log', 'i': IRON, 'r': ROPE, 'd': PLANK_D, 'g': GLASS}
    return model(tex, els, particle=tex['p']), [centre]


# ----------------------------------------------------------------------------- the quarry

RAIL_X = (3.0, 11.4)        # the rails' inner edges; each is 1.6 wide, their middles 8.4 apart
RAIL_TOP = 3.0              # the cart's wheels run here


def rail():
    """A block of track: two sleepers, two rails on their flanges, the spikes; laid end to end (and turned a few
    degrees a block through the bends) they make the line. Foot at y = 0."""
    els = []
    for z0 in (2.0, 10.0):
        els.append(box([0.6, 0.0, z0], [15.4, 1.4, z0 + 3.6], '#t'))
    for x0 in RAIL_X:
        els.append(box([x0 - 0.5, 1.4, -0.2], [x0 + 2.1, 1.9, 16.2], '#rs'))
        els.append(face_box([x0, 1.9, -0.2], [x0 + 1.6, RAIL_TOP, 16.2], '#rs', {'up': ('#rt', None)}))
        for z0 in (2.0, 10.0):
            els.append(box([x0 - 1.0, 1.4, z0 + 1.2], [x0 - 0.4, 2.1, z0 + 2.4], '#i'))
            els.append(box([x0 + 2.0, 1.4, z0 + 1.2], [x0 + 2.6, 2.1, z0 + 2.4], '#i'))
    return model({'t': PLANK, 'rs': NS + 'rail_side', 'rt': NS + 'rail_top', 'i': IRON}, els, particle=PLANK)


def rail_buffer():
    """The buffer at the end of the line: a baulk across the rails on two posts, struts behind, iron pads where a
    cart strikes it (front = -z, towards the line; the line ends at the cell's middle)."""
    W, I = '#w', '#i'
    els = []
    for x0 in (1.4, 11.4):
        # a post on each side, and a strut from its head down to the ground behind it
        els.append(box([x0, 0.0, 8.6], [x0 + 3.2, 11.0, 11.8], W))
        els.append(box([x0 + 0.5, 3.4, 9.3], [x0 + 2.7, 5.0, 20.7], W,
                       rot={'angle': 45, 'axis': 'x', 'origin': [x0 + 1.6, 4.2, 15.0]}))
        els.append(box([x0 - 0.2, 0.0, 17.6], [x0 + 3.4, 1.0, 21.2], W))
    els.append(tiled([-0.4, 5.4, 7.0], [16.4, 9.8, 10.6], W)[0])
    els.append(box([-0.6, 9.8, 6.8], [16.6, 10.6, 10.8], I))
    for x0 in RAIL_X:
        # the buffers a cart strikes: round iron heads on short stems
        xc = x0 + 0.8
        els.append(box([xc - 0.6, 7.0, 5.4], [xc + 0.6, 8.2, 7.0], I))
        els.append(box([xc - 1.6, 6.0, 4.4], [xc + 1.6, 9.2, 5.4], I))
        els.append(box([xc - 1.6, 6.0, 4.4], [xc + 1.6, 9.2, 5.4], I,
                       rot={'angle': 45, 'axis': 'z', 'origin': [xc, 7.6, 4.9]}))
    return model({'w': WOOD, 'i': IRON}, els, particle=WOOD)


AXLES = (3.6, 12.4)         # z of the cart's axles; the front one is the pivot it tips about
AXLE_Y = 5.8


def cart():
    """The mine tub: a planked box with iron rim and straps on a dark chassis, four iron wheels on the rails (their
    feet at RAIL_TOP), a push bar at the back (-z). Its load is a model of its own (cart_load) in the same space."""
    P, D, I, H = '#p', '#d', '#i', '#h'
    els = [
        box([3.2, 6.2, 0.4], [4.6, 8.0, 15.6], D),
        box([11.4, 6.2, 0.4], [12.8, 8.0, 15.6], D),
        box([2.6, 6.2, 1.0], [13.4, 7.6, 2.4], D),
        box([2.6, 6.2, 13.6], [13.4, 7.6, 15.0], D),
    ]
    body = face_box([1.6, 8.0, 0.8], [14.4, 15.2, 15.2], P, {'up': ('#in', [0, 0, 16, 16])})
    els.append(body)
    els += [
        box([1.2, 14.6, 0.4], [14.8, 15.8, 1.0], I),
        box([1.2, 14.6, 15.0], [14.8, 15.8, 15.6], I),
        box([1.2, 14.6, 1.0], [1.8, 15.8, 15.0], I),
        box([14.2, 14.6, 1.0], [14.8, 15.8, 15.0], I),
        box([1.3, 10.6, 0.5], [14.7, 11.4, 15.5], I),
    ]
    for (x, z) in ((1.3, 0.5), (13.7, 0.5), (1.3, 14.5), (13.7, 14.5)):
        els.append(box([x, 8.0, z], [x + 1.0, 14.6, z + 1.0], I))
    for zc in AXLES:
        els.append(box([2.4, AXLE_Y - 0.5, zc - 0.5], [13.6, AXLE_Y + 0.5, zc + 0.5], I))
        for x0 in RAIL_X:
            r = AXLE_Y - RAIL_TOP
            els.append(box([x0, AXLE_Y - r, zc - r], [x0 + 1.6, AXLE_Y + r, zc + r], H))
            els.append(box([x0, AXLE_Y - r, zc - r], [x0 + 1.6, AXLE_Y + r, zc + r], H,
                           rot={'angle': 45, 'axis': 'x', 'origin': [x0 + 0.8, AXLE_Y, zc]}))
            hub = x0 - 0.5 if x0 < 8 else x0 + 1.2
            els.append(box([hub, AXLE_Y - 0.7, zc - 0.7], [hub + 0.9, AXLE_Y + 0.7, zc + 0.7], I))
    els += [
        box([3.0, 12.6, -2.6], [4.0, 13.6, 0.8], I),
        box([12.0, 12.6, -2.6], [13.0, 13.6, 0.8], I),
        box([2.6, 12.4, -3.8], [13.4, 13.8, -2.6], D),
        box([7.2, 6.8, -1.2], [8.8, 8.0, 0.4], I),
        box([7.2, 6.8, 15.6], [8.8, 8.0, 17.2], I),
    ]
    tex = {'p': PLANK, 'd': PLANK_D, 'i': IRON, 'h': 'minecraft:block/anvil', 'in': 'minecraft:block/dark_oak_planks'}
    return model(tex, els, particle=PLANK)


def _lumps(rng, x0, x1, z0, z1, base, peak, n, texes, size=(2.4, 4.0)):
    """A heap of lumps: boxes a little turned, higher in the middle."""
    out = []
    cx, cz = (x0 + x1) / 2.0, (z0 + z1) / 2.0
    hx, hz = (x1 - x0) / 2.0, (z1 - z0) / 2.0
    for _ in range(n):
        x = rng.uniform(x0 + 1.0, x1 - 1.0)
        z = rng.uniform(z0 + 1.0, z1 - 1.0)
        s = rng.uniform(*size)
        d = min(1.0, ((x - cx) / hx) ** 2 + ((z - cz) / hz) ** 2)
        top = base + (peak - base) * (1.0 - d) + rng.uniform(-0.4, 0.4)
        y0 = max(base - 0.6, top - s)
        rot = rng.choice((0, 22.5, -22.5, 45))
        e = box([round(x - s / 2, 2), round(y0, 2), round(z - s / 2, 2)],
                [round(x + s / 2, 2), round(y0 + s, 2), round(z + s / 2, 2)], rng.choice(texes))
        if rot:
            e['rotation'] = {'angle': rot, 'axis': 'y', 'origin': [round(x, 2), round(y0, 2), round(z, 2)]}
        out.append(e)
    return out


def cart_load():
    """A load of coal heaped in the tub, a lump of stone and one of iron ore in it; same model space as the cart."""
    rng = random.Random(4113)
    els = [box([2.2, 14.0, 1.4], [13.8, 15.4, 14.6], '#c')]
    els += _lumps(rng, 2.2, 13.8, 1.4, 14.6, 15.2, 19.2, 16, ('#c', '#c', '#c', '#o', '#s'))
    return model({'c': COAL, 'o': 'minecraft:block/coal_ore', 's': 'minecraft:block/stone'}, els, particle=COAL)


def ore_bin():
    """The coal bunker at the end of the line: a timber bin two blocks wide with a low lip towards the track (-z)
    and a heap of coal inside. Foot at y = 0; it reaches from z = 0 to 30 and x = -8 to 24."""
    P, W = '#p', '#w'
    els = []
    for (x, z) in ((-8.0, 0.0), (21.6, 0.0), (-8.0, 28.0), (21.6, 28.0), (-8.0, 14.0), (21.6, 14.0)):
        els.append(box([x, 0.0, z], [x + 2.4, 14.0, z + 2.4], W))
    els += tiled([-7.4, 0.0, 2.4], [-6.0, 12.0, 28.0], P)
    els += tiled([22.0, 0.0, 2.4], [23.4, 12.0, 28.0], P)
    els += tiled([-5.6, 0.0, 28.4], [21.6, 12.0, 29.8], P)
    els += tiled([-5.6, 0.0, 0.4], [21.6, 4.6, 1.8], P)
    els.append(box([-8.2, 12.0, 27.8], [24.2, 13.0, 30.6], W))
    rng = random.Random(4114)
    els += tiled([-6.0, 0.0, 1.8], [22.0, 6.0, 28.4], '#c')
    els += _lumps(rng, -6.0, 22.0, 2.0, 28.0, 6.0, 13.0, 26, ('#c', '#c', '#c', '#o'), size=(2.8, 4.6))
    return model({'p': PLANK, 'w': WOOD, 'c': COAL, 'o': 'minecraft:block/coal_ore'}, els, particle=PLANK)


def _sprite(x0, y0, x1, y1, z, tex, rot=None, mirror=False):
    """A flat picture (an item icon) facing both ways at depth z."""
    e = face_box([x0, y0, z - 0.05], [x1, y1, z + 0.05], tex)
    for f in ('east', 'west', 'up', 'down'):
        del e['faces'][f]
    e['faces']['south']['uv'] = [16, 0, 0, 16] if mirror else [0, 0, 16, 16]
    e['faces']['north']['uv'] = [0, 0, 16, 16] if mirror else [16, 0, 0, 16]
    if rot is not None:
        e['rotation'] = {'angle': rot, 'axis': 'z', 'origin': [(x0 + x1) / 2.0, (y0 + y1) / 2.0, z]}
    e['shade'] = False
    return e


def tool_rack():
    """A rack against a wall (its back at z = 0): two posts and two rails, a pickaxe and a shovel hanging from pegs,
    a coil of rope, a small lantern on a nail."""
    W, I = '#w', '#i'
    els = [
        box([0.8, 0.0, 0.6], [2.8, 22.0, 2.6], W),
        box([13.2, 0.0, 0.6], [15.2, 22.0, 2.6], W),
        box([0.2, 17.6, 1.0], [15.8, 19.2, 2.6], W),
        box([0.2, 6.6, 1.0], [15.8, 8.2, 2.6], W),
    ]
    for x in (5.0, 10.4):
        els.append(box([x, 16.6, 2.6], [x + 1.0, 17.6, 4.4], I))
    els.append(_sprite(1.6, 8.6, 10.6, 17.6, 3.6, '#pk', rot=22.5))
    els.append(_sprite(6.4, 8.0, 15.4, 17.0, 4.1, '#sh', rot=-22.5, mirror=True))
    # a coil of rope on a peg of the lower rail
    for (cx, cy, cz, r) in ((12.0, 4.2, 3.4, 2.6), (12.4, 3.8, 3.9, 2.2)):
        els += [
            box([cx - r, cy + r - 0.8, cz - 0.4], [cx + r, cy + r, cz + 0.4], '#r'),
            box([cx - r, cy - r, cz - 0.4], [cx + r, cy - r + 0.8, cz + 0.4], '#r'),
            box([cx - r, cy - r + 0.8, cz - 0.4], [cx - r + 0.8, cy + r - 0.8, cz + 0.4], '#r'),
            box([cx + r - 0.8, cy - r + 0.8, cz - 0.4], [cx + r, cy + r - 0.8, cz + 0.4], '#r'),
        ]
    els.append(box([11.6, 6.0, 2.6], [12.6, 7.0, 4.4], I))
    lan, centre = lantern(14.2, 5.4, 21.0, k=0.55)
    els += lan
    els.append(box([13.8, 21.0, 2.6], [14.6, 21.8, 5.8], I))
    tex = {'w': WOOD, 'i': IRON, 'pk': 'minecraft:item/iron_pickaxe', 'sh': 'minecraft:item/iron_shovel', 'r': ROPE,
           'g': GLASS}
    return model(tex, els, particle=WOOD), [centre]


def stone_pallet():
    """Dressed stone waiting to be fetched: four blocks on a pallet, the top one set askew, a rope round the lot."""
    P, W = '#p', '#w'
    els = [
        box([1.0, 0.0, 1.0], [3.0, 1.6, 15.0], W),
        box([7.0, 0.0, 1.0], [9.0, 1.6, 15.0], W),
        box([13.0, 0.0, 1.0], [15.0, 1.6, 15.0], W),
    ]
    els += tiled([0.4, 1.6, 0.6], [15.6, 2.4, 15.4], P)
    els += [
        box([1.0, 2.4, 1.2], [8.0, 9.2, 8.0], '#a'),
        box([8.2, 2.4, 1.2], [15.0, 9.2, 8.0], '#b'),
        box([1.0, 2.4, 8.2], [8.0, 9.2, 15.0], '#b'),
        box([8.2, 2.4, 8.2], [15.0, 9.2, 15.0], '#a'),
        box([4.4, 9.2, 4.4], [11.6, 16.0, 11.6], '#c', rot={'angle': 22.5, 'axis': 'y', 'origin': [8, 9.2, 8]}),
        box([7.4, 2.4, 0.8], [8.6, 9.6, 15.4], '#r'),
        box([7.4, 9.2, 0.8], [8.6, 9.6, 15.4], '#r'),
    ]
    tex = {'p': PLANK, 'w': WOOD, 'a': 'minecraft:block/smooth_stone', 'b': STONE,
           'c': 'minecraft:block/chiseled_stone_bricks', 'r': ROPE}
    return model(tex, els, particle=STONE)


def wheelbarrow():
    """A wheelbarrow with a load of rubble: the wheel at the front (+z), handles and legs at the back."""
    P, W, I = '#p', '#w', '#i'
    els = [
        box([3.4, 6.0, 1.0], [12.6, 7.0, 12.6], P),
        box([2.6, 7.0, 1.0], [3.6, 11.0, 12.6], P),
        box([12.4, 7.0, 1.0], [13.4, 11.0, 12.6], P),
        box([3.4, 7.0, 0.4], [12.6, 10.0, 1.4], P),
        box([3.4, 7.0, 12.2], [12.6, 11.4, 13.4], P, rot={'angle': 22.5, 'axis': 'x', 'origin': [8, 7, 12.8]}),
        box([3.6, 0.0, 2.0], [4.8, 6.0, 3.2], W),
        box([11.2, 0.0, 2.0], [12.4, 6.0, 3.2], W),
        box([3.4, 7.2, -9.0], [4.6, 8.4, 14.4], W),
        box([11.4, 7.2, -9.0], [12.6, 8.4, 14.4], W),
        box([3.2, 7.0, -10.4], [4.8, 8.6, -9.0], I),
        box([11.2, 7.0, -10.4], [12.8, 8.6, -9.0], I),
    ]
    r, zc, yc = 3.6, 16.2, 3.6
    els.append(box([7.2, yc - r, zc - r], [8.8, yc + r, zc + r], W))
    els.append(box([7.2, yc - r, zc - r], [8.8, yc + r, zc + r], W,
                   rot={'angle': 45, 'axis': 'x', 'origin': [8.0, yc, zc]}))
    els.append(box([6.6, yc - 0.8, zc - 0.8], [9.4, yc + 0.8, zc + 0.8], I))
    els.append(box([4.6, yc - 0.5, 13.4], [11.4, yc + 0.5, zc], W))
    rng = random.Random(4117)
    els += _lumps(rng, 3.6, 12.4, 1.4, 12.2, 9.6, 12.8, 9, ('#g', '#c', '#s'), size=(2.2, 3.4))
    tex = {'p': PLANK, 'w': WOOD, 'i': IRON, 'g': 'minecraft:block/gravel', 'c': 'minecraft:block/cobblestone',
           's': 'minecraft:block/andesite'}
    return model(tex, els, particle=PLANK)


# ----------------------------------------------------------------------------- finger posts

BOARDS = {
    # destination: the picture on its board (a vanilla item icon)
    'bell': 'minecraft:item/bell',
    'harbour': 'minecraft:item/oak_boat',
    'quarry': 'minecraft:item/iron_pickaxe',
    'forge': 'minecraft:item/iron_chestplate',
    'village': 'minecraft:item/oak_door',
    'farm': 'minecraft:item/wheat',
    'fold': 'minecraft:item/shears',
    'watch': 'minecraft:item/iron_sword',
    'light': 'minecraft:item/lantern',
    'flat': 'minecraft:item/trident',
    'camp': 'minecraft:item/iron_axe',
}
BOARD_HEIGHTS = (21.0, 14.0, 7.0)       # where the 1st, 2nd and 3rd board of a post sit (their lower edge, px)


def signpost():
    """The post of a finger post: a squared timber on a stone, a little roof over the top. Its boards are models of
    their own (board_*), each turned towards where it points; decor.py hangs them at BOARD_HEIGHTS."""
    W, S = '#w', '#s'
    els = [
        box([4.4, -16.0, 4.4], [11.6, -13.6, 11.6], S),
        box([5.4, -13.6, 5.4], [10.6, -12.4, 10.6], S),
    ]
    els += tiled([6.6, -12.4, 6.6], [9.4, 29.0, 9.4], W)
    els += [
        box([5.2, 29.0, 5.2], [10.8, 30.0, 10.8], '#d'),
        box([6.0, 30.0, 4.4], [10.0, 31.2, 11.6], '#d', rot={'angle': 22.5, 'axis': 'x', 'origin': [8, 30, 8]}),
    ]
    return model({'w': SPRUCE, 's': MOSSY, 'd': PLANK_D}, els, particle=SPRUCE)


def board():
    """A finger board pointing to +x: planks with a pointed end, the destination's picture on both faces. The board
    sits at y 0..8 of its model; decor.py lifts each one to its height on the post.

    2026-12-02 (Robb: "das wegweiser in mmo-t teils auch noch dieses flakkern haben"): the pointed end had the board's
    own front and back planes where it overlaps the board, and the pictures sat 0.15 px off the faces, so both
    flickered from a few blocks away. Now the point is a little thinner than the board and the pictures stand clear."""
    B = '#b'
    els = [face_box([9.0, 0.0, 7.3], [26.0, 8.0, 8.7], B)]
    tip = box([23.2, 1.2, 7.45], [28.8, 6.8, 8.55], B, rot={'angle': 45, 'axis': 'z', 'origin': [26.0, 4.0, 8.0]})
    els.append(tip)
    for e in els:
        for f in ('north', 'south'):
            e['faces'][f]['uv'] = [0, 0, 16, 16] if f == 'south' else [16, 0, 0, 16]
    els.append(box([8.4, 0.6, 7.0], [9.6, 7.4, 9.0], '#i'))
    for z, mirror in ((9.1, False), (6.9, True)):
        els.append(_sprite(14.0, 0.8, 20.4, 7.2, z, '#icon', mirror=mirror))
    return model({'b': NS + 'board', 'i': IRON, 'icon': BOARDS['bell']}, els, particle=NS + 'board')


# ----------------------------------------------------------------------------- by the water

def rowboat():
    """A rowing boat drawn up on the shore: clinker planks, two thwarts, the oars laid inside, a painter rope at
    the bow (+z). About two and a half blocks long, foot at y = 0."""
    P, D, R = '#p', '#d', '#r'
    els = [
        box([3.0, 0.0, -9.0], [13.0, 1.4, 21.0], D),
        box([0.6, 1.0, -8.0], [2.2, 7.0, 19.0], P),
        box([13.8, 1.0, -8.0], [15.4, 7.0, 19.0], P),
        box([0.4, 6.6, -8.0], [2.4, 7.6, 19.0], D),
        box([13.6, 6.6, -8.0], [15.6, 7.6, 19.0], D),
        box([1.2, 1.0, -10.4], [14.8, 7.4, -8.8], P),
        box([0.8, 6.8, -10.8], [15.2, 7.8, -8.6], D),
        # the bow: two sides closing to a stem
        box([1.4, 1.0, 17.0], [3.0, 7.2, 28.0], P, rot={'angle': 22.5, 'axis': 'y', 'origin': [2.2, 4, 18.0]}),
        box([13.0, 1.0, 17.0], [14.6, 7.2, 28.0], P, rot={'angle': -22.5, 'axis': 'y', 'origin': [13.8, 4, 18.0]}),
        box([7.0, 0.4, 25.0], [9.0, 8.6, 27.6], D),
        box([3.4, 0.4, 20.0], [12.6, 1.6, 25.2], D),
        # thwarts
        box([2.2, 4.8, 0.0], [13.8, 5.8, 3.0], D),
        box([2.2, 4.8, 10.0], [13.8, 5.8, 13.0], D),
        # oars
        box([4.6, 1.6, -9.6], [5.6, 2.6, 22.0], '#o'),
        box([3.8, 1.4, 16.0], [6.4, 2.0, 22.4], '#o'),
        box([10.4, 1.6, -9.6], [11.4, 2.6, 22.0], '#o'),
        box([9.6, 1.4, 16.0], [12.2, 2.0, 22.4], '#o'),
        # the painter
        box([7.4, 7.0, 27.4], [8.6, 7.8, 31.6], R),
        box([6.0, 0.0, 29.6], [10.0, 0.8, 31.8], R),
    ]
    tex = {'p': 'minecraft:block/oak_planks', 'd': PLANK, 'r': ROPE, 'o': 'minecraft:block/stripped_oak_log'}
    return model(tex, els, particle=tex['p'])


def fish_rack():
    """A drying rack for the catch: two A-frames, a pole between them, fish hung head down."""
    W = '#w'
    els = []
    # an A-frame at each end (its legs spread front and back), the pole along x between their heads
    for x in (-3.0, 17.6):
        els.append(box([x, 0.0, 2.0], [x + 1.4, 16.4, 3.4], W, rot={'angle': 22.5, 'axis': 'x', 'origin': [x, 0, 2.7]}))
        els.append(box([x, 0.0, 12.6], [x + 1.4, 16.4, 14.0], W, rot={'angle': -22.5, 'axis': 'x', 'origin': [x, 0, 13.3]}))
    els.append(box([-4.2, 14.6, 7.2], [20.8, 16.2, 8.8], W))
    fish = ('#c', '#s', '#c', '#s', '#c', '#s')
    for i, t in enumerate(fish):
        x = -1.4 + i * 3.6
        els.append(box([x + 1.2, 12.4, 7.6], [x + 1.8, 14.6, 8.4], '#r'))
        els.append(_sprite(x - 1.6, 4.4, x + 4.6, 12.6, 8.0, t, rot=45))
    tex = {'w': WOOD, 'c': 'minecraft:item/cod', 's': 'minecraft:item/salmon', 'r': ROPE}
    return model(tex, els, particle=WOOD)


def creels():
    """Lobster pots stacked by the quay: three wicker cages with wooden bases, a coil of rope, a red float."""
    K, B = '#k', '#b'
    els = []
    for (x0, y0, z0, rot) in ((0.6, 0.0, 1.0, 0), (8.2, 0.0, 2.0, 22.5), (3.4, 7.0, 3.0, -22.5)):
        frm, to = [x0, y0, z0], [x0 + 7.0, y0 + 6.6, z0 + 10.0]
        base = box([x0, y0, z0], [x0 + 7.0, y0 + 1.0, z0 + 10.0], B)
        cage = face_box([x0 + 0.3, y0 + 1.0, z0 + 0.3], [x0 + 6.7, y0 + 6.6, z0 + 9.7], K)
        for f in cage['faces']:
            cage['faces'][f]['uv'] = [0, 0, 16, 16]
        for e in (base, cage):
            if rot:
                e['rotation'] = {'angle': rot, 'axis': 'y', 'origin': [x0 + 3.5, y0, z0 + 5.0]}
        els += [base, cage]
    els += [
        box([10.6, 7.0, 10.2], [14.6, 10.6, 14.2], '#f'),
        box([11.4, 10.6, 11.0], [13.8, 11.6, 13.4], '#w'),
        box([12.2, 11.6, 11.8], [13.0, 14.0, 12.6], '#d'),
    ]
    tex = {'k': NS + 'wicker', 'b': PLANK, 'f': 'minecraft:block/red_concrete', 'w': 'minecraft:block/white_concrete',
           'd': WOOD}
    return model(tex, els, particle=PLANK)


def sacks():
    """Three sacks of grain: two standing, one lying across in front, their necks tied with cord."""
    S, C = '#s', '#c'
    els = []
    for (x0, z0, rot) in ((0.8, 1.0, 0), (8.0, 1.6, 22.5)):
        els += [
            box([x0, 0.0, z0], [x0 + 7.0, 9.0, z0 + 6.6], S),
            box([x0 + 0.6, 9.0, z0 + 0.6], [x0 + 6.4, 11.0, z0 + 6.0], S),
            box([x0 + 2.2, 11.0, z0 + 2.0], [x0 + 4.8, 12.0, z0 + 4.6], C),
            box([x0 + 2.6, 12.0, z0 + 2.4], [x0 + 4.4, 14.0, z0 + 4.2], S),
        ]
        if rot:
            for e in els[-4:]:
                e['rotation'] = {'angle': rot, 'axis': 'y', 'origin': [x0 + 3.5, 0, z0 + 3.3]}
    els += [
        box([1.0, 0.0, 9.0], [13.0, 5.6, 15.0], S),
        box([13.0, 0.6, 10.0], [14.6, 4.8, 14.0], C),
        box([14.6, 1.2, 10.6], [16.4, 4.2, 13.4], S),
    ]
    return model({'s': NS + 'burlap', 'c': ROPE}, els, particle=NS + 'burlap')


def weapon_rack():
    """The guards' rack at the Old Watch: a base beam and a rail on two posts, four practice weapons leaning in it
    (blades up), a round wooden shield hung on the end post.

    2026-12-02 (Robb: "textures z-fight/clip"): no two faces share a plane any more. The weapons crossed each other
    at one depth, the shield's square and its turned twin had the same front and back, the posts' sides ran on in
    the base beam's ends. Now each weapon has its own depth, the twin sits a little inside the square, the posts
    stand on the beam and the shield hangs clear of the post."""
    W, D, I = '#w', '#d', '#i'
    els = [
        box([-6.0, 0.0, 5.0], [22.0, 2.0, 11.0], D),
        box([-5.8, 2.0, 6.6], [-3.6, 20.0, 9.4], W),
        box([19.6, 2.0, 6.6], [21.8, 20.0, 9.4], W),
        box([-6.4, 13.0, 6.2], [22.4, 14.6, 9.8], W),
        box([-6.4, 20.0, 6.2], [22.4, 21.2, 9.8], D),
    ]
    for i, (tex, x, z) in enumerate((('#s1', -1.6, 7.1), ('#s2', 3.4, 8.9), ('#s3', 8.4, 7.7), ('#s4', 13.4, 8.3))):
        # an item icon draws its weapon corner to corner: turned 45 degrees it stands blade up
        els.append(_sprite(x - 2.0, 3.0, x + 8.0, 13.0 + 3.0, z, tex, rot=-45 if i % 2 == 0 else 45))
    for x in (-1.0, 4.0, 9.0, 14.0, 19.0):
        els.append(box([x, 13.4, 5.6], [x + 0.8, 14.2, 10.4], I))
    # the shield: a disc (a square and its twin, the twin a hair thinner) hung just clear of the end post
    els.append(box([16.0, 6.0, 9.6], [26.0, 16.0, 10.8], '#sh'))
    els.append(box([16.0, 6.0, 9.7], [26.0, 16.0, 10.7], '#sh', rot={'angle': 45, 'axis': 'z', 'origin': [21, 11, 10.2]}))
    els.append(box([19.8, 9.8, 10.8], [22.2, 12.2, 11.6], I))
    tex = {'w': SPRUCE, 'd': PLANK_D, 'i': IRON, 's1': 'minecraft:item/iron_sword', 's2': 'minecraft:item/wooden_sword',
           's3': 'minecraft:item/stone_axe', 's4': 'minecraft:item/iron_sword', 'sh': 'minecraft:block/stripped_oak_log'}
    return model(tex, els, particle=SPRUCE)


# ----------------------------------------------------------------------------- the morning bell

# Robb, 2026-12-02: his brother did not recognise the bell on the summit (a game bell in a block frame, half a block
# small, in the dark before sunrise) - "ne eigene art prop bauen ... minimal markieren". So the summit has a bell of
# its own: a sturdy timber frame with a little roof, and under its beam a gold bell three times the game's, with a
# pull rope and a red grip hanging to hand height. Both share one model space (foot at y = -16) and stand at the same
# point with the same scale (decor.py: 1.25, the posts then stand exactly one block either side of the bell); the
# tutorial swings the bell about its hinge, the point where its yoke meets the beam.

BELL_POST_DX = 12.8                     # the posts' centres from the middle (px): one block at scale 1.25
BELL_HINGE = (8.0, 18.0, 8.0)           # where the bell hangs (the beam's underside); the tutorial mirrors it


def bell_frame():
    """The frame: two dark timber posts on mossy stone plinths with iron bands, a crossbeam with iron caps and knee
    braces, and over it a little gabled roof of dark planks on a king post, its gable to the front (a small bell house,
    not a gate). A lantern hangs from an iron arm on the east post, at head height, and lights the bell before
    sunrise. Front +z, the beam along x."""
    S, M, W, I, P = '#s', '#m', '#w', '#i', '#p'
    els = []
    for sx in (-1, 1):
        cx = 8.0 + sx * BELL_POST_DX
        els += [
            box([cx - 4.0, -16.0, 4.0], [cx + 4.0, -14.4, 12.0], M),
            box([cx - 3.4, -14.4, 4.6], [cx + 3.4, -11.6, 11.4], S),
        ]
        els += tiled([cx - 2.3, -11.6, 5.7], [cx + 2.3, 18.0, 10.3], W)
        els += [
            box([cx - 2.7, -11.6, 5.3], [cx + 2.7, -10.6, 10.7], I),
            box([cx - 2.7, 15.6, 5.3], [cx + 2.7, 16.6, 10.7], I),
        ]
        # a knee brace from the post's inner face up to the beam
        inner = cx - sx * 2.3
        mx = inner - sx * 2.5
        els.append(box([mx - 3.54, 14.7, 7.2], [mx + 3.54, 16.3, 8.8], W,
                       rot={'angle': -45.0 * sx, 'axis': 'z', 'origin': [mx, 15.5, 8.0]}))
    els += tiled([-9.5, 18.0, 5.4], [25.5, 23.0, 10.6], W)
    els += [
        box([-9.9, 17.6, 5.0], [-8.3, 23.4, 11.0], I),
        box([24.3, 17.6, 5.0], [25.9, 23.4, 11.0], I),
        box([6.4, 23.0, 6.6], [9.6, 30.0, 9.4], W),
    ]
    # the roof: two plank slopes falling to the sides from a ridge that runs front to back, a timber ridge piece
    # over the seam; the eaves come down onto the beam's ends
    ridge = [8.0, 30.6, 8.0]
    els += tiled([8.0, 29.4, -1.0], [26.0, 30.6, 17.0], P, rot={'angle': -22.5, 'axis': 'z', 'origin': ridge})
    els += tiled([-10.0, 29.4, -1.0], [8.0, 30.6, 17.0], P, rot={'angle': 22.5, 'axis': 'z', 'origin': ridge})
    els.append(box([6.9, 30.0, -1.4], [9.1, 31.4, 17.4], W))
    # barge boards along the gable's edges, front and back, so its outline reads from the Landing
    for (z0, z1) in ((-1.6, -0.6), (16.6, 17.6)):
        els.append(box([8.0, 28.4, z0], [26.4, 30.6, z1], W, rot={'angle': -22.5, 'axis': 'z', 'origin': ridge}))
        els.append(box([-10.4, 28.4, z0], [8.0, 30.6, z1], W, rot={'angle': 22.5, 'axis': 'z', 'origin': ridge}))
    # the lantern's arm out of the east post, with a stay under it
    post = 8.0 + BELL_POST_DX + 2.3
    els += [
        box([post, 13.4, 7.4], [post + 6.4, 14.6, 8.6], I),
        box([post - 0.2, 9.8, 7.55], [post + 4.6, 10.6, 8.45], I, rot={'angle': 45.0, 'axis': 'z', 'origin': [post, 10.2, 8.0]}),
    ]
    lan, centre = lantern(post + 4.3, 8.0, 13.4, k=0.7)
    els += lan
    tex = {'s': STONE, 'm': MOSSY, 'w': WOOD, 'i': IRON, 'p': PLANK_D, 'g': GLASS}
    return model(tex, els, particle=WOOD), [centre]


def morning_bell():
    """The bell itself, in the frame's model space: a yoke under the beam, a gold bell with a rounded head, a tall
    waist with two copper bands and a wide flaring lip, the dark mouth, the iron clapper, and a pull rope with a red
    grip at hand height."""
    G, C, W, I = '#b', '#c', '#w', '#i'

    def tier(y0, y1, half, tex):
        return box([8.0 - half, y0, 8.0 - half], [8.0 + half, y1, 8.0 + half], tex)
    els = [
        box([4.2, 16.2, 6.4], [11.8, 18.0, 9.6], W),             # yoke
        box([3.8, 16.0, 6.1], [4.6, 18.0, 9.9], I),
        box([11.4, 16.0, 6.1], [12.2, 18.0, 9.9], I),
        tier(15.4, 16.2, 2.6, G),                                # head
        tier(14.0, 15.4, 3.6, G),
        tier(11.0, 14.0, 3.9, G),                                # waist
        tier(12.6, 13.2, 4.2, C),
        tier(7.6, 11.0, 4.3, G),
        tier(8.4, 9.0, 4.6, C),
        tier(5.6, 7.6, 5.2, G),                                  # flare
        tier(4.0, 5.6, 6.1, G),                                  # sound bow
        tier(3.0, 4.0, 6.6, G),                                  # lip
        tier(2.75, 3.0, 5.5, '#d'),                              # the dark mouth, seen from below
        box([7.5, 0.4, 7.5], [8.5, 3.0, 8.5], I),                # clapper
        box([6.6, -1.6, 6.6], [9.4, 0.8, 9.4], I),
        box([7.6, -8.0, 7.6], [8.4, -1.4, 8.4], '#r'),           # the pull rope
        box([7.3, -8.0, 7.3], [8.7, -7.2, 8.7], '#t'),
        box([7.0, -10.4, 7.0], [9.0, -8.0, 9.0], '#t'),          # its grip
    ]
    tex = {'b': GOLD, 'c': 'minecraft:block/copper_block', 'w': WOOD, 'i': IRON,
           'd': 'minecraft:block/black_concrete', 'r': ROPE, 't': 'minecraft:block/red_wool'}
    return model(tex, els, particle=GOLD)


# ----------------------------------------------------------------------------- the mine

def pit_lantern(cx, cz, top, k=1.0):
    """A miner's safety lamp hanging by its ring at `top`: a brass bonnet, the dark gauze chimney, a brass band,
    the glass behind four guard rods, the oil font. Not a street lantern: narrow, tall, made to be carried.
    Returns (elements, centre of the glass)."""
    B, I = '#b', '#i'
    els = [box([cx - 0.9 * k, top - 1.6 * k, cz - 0.3 * k], [cx + 0.9 * k, top, cz + 0.3 * k], I)]
    y = top - 1.6 * k

    def tier(h, half, tex):
        nonlocal y
        e = box([cx - half * k, y - h * k, cz - half * k], [cx + half * k, y, cz + half * k], tex)
        y -= h * k
        return e
    els.append(tier(0.7, 1.2, B))
    els.append(tier(0.8, 2.2, B))
    els.append(tier(3.0, 1.8, I))
    els.append(tier(0.7, 2.4, B))
    g1 = y
    g0 = y - 3.4 * k
    g = face_box([cx - 1.7 * k, g0, cz - 1.7 * k], [cx + 1.7 * k, g1, cz + 1.7 * k], I)
    _face_full(g, ('north', 'south', 'east', 'west'), '#g')
    g['shade'] = False
    els.append(g)
    for sx in (-1, 1):
        for sz in (-1, 1):
            x, z = cx + sx * 2.1 * k, cz + sz * 2.1 * k
            els.append(box([x - 0.25 * k, g0, z - 0.25 * k], [x + 0.25 * k, g1, z + 0.25 * k], I))
    y = g0
    els.append(tier(0.6, 2.4, B))
    els.append(tier(1.6, 2.8, B))
    els.append(tier(0.5, 2.2, I))
    return els, (cx, (g0 + g1) / 2.0, cz)


def pit_lamp(arms=(1,)):
    """The pit lamp of the Mining Isle: a raw spruce prop on two crossed sleepers, wedged, lashed with rope, an
    iron band under the cap; an arm with a strut, and a miner's lamp hanging from its hook. A tally board is nailed
    to the front, a coil of rope hangs at the back. Same size and reach as the Morningbell street lamp, so the two
    stand on the same spots (foot at y = -16)."""
    S, W, I, R, P = '#s', '#w', '#i', '#r', '#p'
    els = [
        box([1.5, -16.0, 5.5], [14.5, -13.6, 10.5], W),
        box([5.5, -16.0, 1.5], [10.5, -13.6, 14.5], W),
        box([10.0, -13.6, 6.8], [11.8, -11.0, 9.2], W),
        box([4.2, -13.6, 6.8], [6.0, -11.0, 9.2], W),
    ]
    els += tiled([6.0, -13.6, 6.0], [10.0, 29.0, 10.0], S)
    els += [
        box([5.6, 6.0, 5.6], [10.4, 8.4, 10.4], R),
        box([5.6, 26.0, 5.6], [10.4, 27.0, 10.4], I),
        box([5.2, 29.0, 5.2], [10.8, 30.4, 10.8], W),
        box([5.4, -2.0, 10.0], [10.6, 3.0, 10.8], P),
        box([7.4, 1.6, 4.6], [8.6, 2.6, 6.0], I),
        box([6.2, -3.6, 4.2], [9.8, 1.6, 5.0], R),
    ]
    lights = []
    for d in arms:
        if d > 0:
            els += [
                box([10.0, 24.4, 7.1], [23.6, 26.2, 8.9], S, uv=[0, 7, 16, 9]),
                box([23.6, 24.0, 6.8], [24.6, 26.6, 9.2], I),
                box([8.9, 19.8, 7.5], [18.3, 21.0, 8.5], W, rot={'angle': 45, 'axis': 'z', 'origin': [13.6, 20.4, 8.0]}),
                box([20.7, 23.6, 7.5], [21.7, 24.4, 8.5], I),
            ]
            lx = 21.2
        else:
            els += [
                box([-7.6, 24.4, 7.1], [6.0, 26.2, 8.9], S, uv=[0, 7, 16, 9]),
                box([-8.6, 24.0, 6.8], [-7.6, 26.6, 9.2], I),
                box([-2.3, 19.8, 7.5], [7.1, 21.0, 8.5], W, rot={'angle': -45, 'axis': 'z', 'origin': [2.4, 20.4, 8.0]}),
                box([-5.7, 23.6, 7.5], [-4.7, 24.4, 8.5], I),
            ]
            lx = -5.2
        lan, centre = pit_lantern(lx, 8.0, 23.6, k=1.3)
        els += lan
        lights.append(centre)
    tex = {'s': SPRUCE, 'w': WOOD, 'i': IRON, 'r': ROPE, 'p': PLANK, 'b': BRASS, 'g': GLASS}
    return model(tex, els, particle=SPRUCE), lights


def pit_lamp_wall():
    """A miner's lamp on the rock: a timber plug driven into the face, an iron spike with a stay, the lamp on its
    hook. The model's back (z = 0) is the rock; the lamp hangs a little into the cell below, like the house lantern
    it replaces underground."""
    W, I = '#w', '#i'
    els = [
        box([5.4, 7.4, 0.0], [10.6, 12.6, 1.6], W),
        box([6.4, 8.4, 1.6], [9.6, 11.6, 2.2], I),
        box([7.3, 9.4, 2.2], [8.7, 10.6, 11.4], I),
        box([7.3, 10.6, 10.2], [8.7, 11.6, 11.4], I),
        box([7.5, 5.7, -0.3], [8.5, 6.7, 8.7], I, rot={'angle': -45, 'axis': 'x', 'origin': [8.0, 6.2, 4.2]}),
        box([7.6, 8.6, 9.6], [8.4, 9.4, 10.4], I),
    ]
    lan, centre = pit_lantern(8.0, 10.0, 8.6, k=0.95)
    els += lan
    return model({'w': WOOD, 'i': IRON, 'b': BRASS, 'g': GLASS}, els, particle=IRON), [centre]


def pit_lamp_hang():
    """A miner's lamp on a hook: it hangs in its cell from the beam, the chain or the roof above it."""
    I = '#i'
    els = [box([7.6, 13.3, 7.6], [8.4, 16.0, 8.4], I),
           box([6.9, 12.8, 7.7], [9.1, 13.4, 8.3], I)]
    lan, centre = pit_lantern(8.0, 8.0, 13.3, k=1.0)
    return model({'i': IRON, 'b': BRASS, 'g': GLASS}, els + lan, particle=BRASS), [centre]


def pit_lamp_stand(soul=False):
    """A miner's lamp set down on a wall head, a post or a shelf: it stands on the floor of its cell. The soul
    one burns blue (the cavern floor, by Kalle's shaft)."""
    k = 1.1
    lan, centre = pit_lantern(8.0, 8.0, 12.9 * k, k=k)
    return model({'i': IRON, 'b': BRASS, 'g': GLASS_SOUL if soul else GLASS}, lan, particle=BRASS), [centre]


def sheave_wheel():
    """The sheave of the Headframe: an iron rim on eight timber spokes, a brass hub on an iron axle. It stands in
    the plane of the rope (the model's y and z), its middle at the model's middle, 2.75 blocks across at scale 1."""
    I, W, B = '#i', '#w', '#b'
    c = 8.0
    r, t, x0, x1 = 21.0, 2.2, 6.8, 9.2
    seg = 2.0 * r * math.tan(math.pi / 16.0) + 0.5
    els = []
    for i in range(16):
        phi = i * 22.5
        cy, cz = c + r * math.sin(math.radians(phi)), c + r * math.cos(math.radians(phi))
        a = ((90.0 - phi + 90.0) % 180.0) - 90.0
        if -45.0 <= a <= 45.0:                  # a piece lying along z, turned
            els.append(box([x0, round(cy - t / 2, 3), round(cz - seg / 2, 3)], [x1, round(cy + t / 2, 3), round(cz + seg / 2, 3)],
                           I, rot={'angle': a, 'axis': 'x', 'origin': [8.0, round(cy, 3), round(cz, 3)]}))
        else:                                   # a piece standing along y, turned
            b_ = a - 90.0 if a > 45.0 else a + 90.0
            els.append(box([x0, round(cy - seg / 2, 3), round(cz - t / 2, 3)], [x1, round(cy + seg / 2, 3), round(cz + t / 2, 3)],
                           I, rot={'angle': b_, 'axis': 'x', 'origin': [8.0, round(cy, 3), round(cz, 3)]}))
    for a in (0, 45, -45):
        els.append(box([7.3, 7.2, c - 20.0], [8.7, 8.8, c + 20.0], W, rot={'angle': a, 'axis': 'x', 'origin': [8.0, 8.0, 8.0]}))
    els.append(box([7.3, c - 20.0, 7.2], [8.7, c + 20.0, 8.8], W))
    els += [
        box([6.2, 5.4, 5.4], [9.8, 10.6, 10.6], B),
        box([5.9, 6.2, 6.2], [10.1, 9.8, 9.8], B, rot={'angle': 45, 'axis': 'x', 'origin': [8.0, 8.0, 8.0]}),
        box([2.0, 7.0, 7.0], [14.0, 9.0, 9.0], I),
    ]
    return model({'i': IRON, 'w': WOOD, 'b': BRASS}, els, particle=IRON)


def hoist_rope():
    """A length of the hoist rope, running up at 45 degrees towards the model's front (+z): from the winding house
    up to the sheave. 2.12 blocks along and up at scale 1; the lengths are set end to end."""
    els = [box([7.3, 7.3, -16.0], [8.7, 8.7, 32.0], '#r', rot={'angle': -45, 'axis': 'x', 'origin': [8.0, 8.0, 8.0]})]
    return model({'r': ROPE}, els, particle=ROPE)


def bollard():
    """A quay's mooring bollard: a stout cast-iron post with a mushroom head and a cross pin, bolted to an iron
    plate, a ship's line laid round it in three turns with the bight hanging off the front (+z, towards the water).
    About 0.8 block tall, foot at y = 0. The line to the ship leaves at ROPE_EYE."""
    I, R, B = '#i', '#r', '#b'
    els = [
        box([3.0, 0.0, 3.0], [13.0, 1.0, 13.0], I),                         # the plate
        box([5.2, 1.0, 5.2], [10.8, 2.2, 10.8], I),                         # the foot's swell
        box([6.0, 2.2, 6.0], [10.0, 10.2, 10.0], I),                        # the post
        box([4.8, 10.2, 4.8], [11.2, 11.8, 11.2], I),                       # the head
        box([5.6, 11.8, 5.6], [10.4, 12.6, 10.4], I),
        box([2.4, 7.6, 7.2], [13.6, 9.2, 8.8], I),                          # the cross pin
        box([2.0, 7.3, 6.9], [2.8, 9.5, 9.1], B), box([13.2, 7.3, 6.9], [14.0, 9.5, 9.1], B),
    ]
    for (x, z) in ((3.6, 3.6), (11.4, 3.6), (3.6, 11.4), (11.4, 11.4)):     # the bolts
        els.append(box([x, 1.0, z], [x + 1.0, 1.5, z + 1.0], B))
    for i, y0 in enumerate((2.4, 3.7, 5.0)):                                # three turns of the line, snug on the post
        r = 3.0
        t = 1.0
        els += [
            box([8 - r, y0, 8 + r - t], [8 + r, y0 + 1.2, 8 + r], R),
            box([8 - r, y0, 8 - r], [8 + r, y0 + 1.2, 8 - r + t], R),
            box([8 - r, y0, 8 - r + t], [8 - r + t, y0 + 1.2, 8 + r - t], R),
            box([8 + r - t, y0, 8 - r + t], [8 + r, y0 + 1.2, 8 + r - t], R),
        ]
    # the line's end: a short tail lying on the plate
    els.append(box([10.4, 1.0, 11.0], [11.8, 2.2, 14.6], R, rot={'angle': 22.5, 'axis': 'y', 'origin': [11.0, 1.6, 11.0]}))
    return model({'i': IRON, 'r': NS + 'hawser', 'b': BRONZE}, els, particle=IRON)


# where the line to the ship leaves a bollard: (right, up, front) in px of the model, at scale 1
ROPE_EYE = (8.0, 5.6, 11.0)


def mooring_rope():
    """One block of mooring line, lying along the model's front axis (z 0..16), 2.6 px thick, its middle at the
    model's centre. WorldDecor lays lengths of it end to end along a sagging curve ("ropes" in decor.json)."""
    els = [box([6.7, 6.7, 0.0], [9.3, 9.3, 16.0], '#r')]
    return model({'r': NS + 'hawser'}, els, particle=NS + 'hawser')


def bird(wings):
    """A small bird (a sparrow of the island), front = +z, its middle at the model's middle, feet at y = 4.
    ``wings``: 'sit' (folded along its sides), 'up' or 'down' (spread in flight). Drawn a little big; it stands at
    scale 0.5 or so."""
    F, B, M = '#f', '#b', '#m'
    dark = {f: (M, [1, 1, 6, 6]) for f in ('north', 'south', 'east', 'west', 'up', 'down')}
    gold = {f: (M, [10, 1, 15, 6]) for f in ('north', 'south', 'east', 'west', 'up', 'down')}
    els = [
        face_box([6, 5, 5], [10, 9, 11], F, {'down': (B, None), 'south': (B, None)}),     # body
        face_box([6.5, 8, 9.5], [9.5, 11, 12.5], F, {'south': (B, None)}),                # head
        face_box([7.4, 9, 12.5], [8.6, 9.8, 13.8], M, gold),                              # beak
        face_box([6.45, 9.6, 11.2], [6.55, 10.4, 12.0], M, dark),                         # eyes
        face_box([9.45, 9.6, 11.2], [9.55, 10.4, 12.0], M, dark),
    ]
    if wings == 'sit':
        els += [
            face_box([6.8, 6.5, 2.2], [9.2, 7.3, 5.4], F, rot={'angle': 22.5, 'axis': 'x', 'origin': [8, 7, 5]}),  # tail
            face_box([5.6, 5.8, 5.4], [6.2, 8.6, 10.4], F),                                # folded wings
            face_box([9.8, 5.8, 5.4], [10.4, 8.6, 10.4], F),
            face_box([7, 4, 7.5], [7.5, 5, 8], M, dark),                                   # legs
            face_box([8.5, 4, 7.5], [9, 5, 8], M, dark),
        ]
    else:
        angle = 22.5 if wings == 'up' else -22.5
        els += [
            face_box([6.8, 6.5, 2.2], [9.2, 7.3, 5.4], F),                                 # tail, straight back
            face_box([0.5, 7.6, 5.8], [6, 8.2, 10.2], F, {'down': (B, None)},
                     rot={'angle': -angle, 'axis': 'z', 'origin': [6, 8, 8]}),             # left wing
            face_box([10, 7.6, 5.8], [15.5, 8.2, 10.2], F, {'down': (B, None)},
                     rot={'angle': angle, 'axis': 'z', 'origin': [10, 8, 8]}),             # right wing
        ]
    return model({'f': NS + 'bird_feather', 'b': NS + 'bird_belly', 'm': NS + 'bird_misc'}, els,
                 particle=NS + 'bird_feather')


def world_map():
    """The wall map: a square sheet in a dark timber frame with gilded corners, 2 x 2 blocks at scale 1 (it hangs at
    scale 3.5 over Vince's 7 x 7 lantern wall), front = +z, its middle at the model's middle. The sheet is all of
    world_map.png (gen_world_map.py)."""
    F, G, M = '#f', '#g', '#m'
    x0, x1, y0, y1 = -8.0, 24.0, -8.0, 24.0
    inx, iny = 1.0, 1.0
    sheet = face_box([x0 + inx, y0 + iny, 7.5], [x1 - inx, y1 - iny, 8.3], F,
                     {'south': (M, [0, 0, 16, 16])})
    sheet['shade'] = False
    els = [sheet]
    # the frame: four timbers standing a little proud of the sheet
    els += tiled([x0, y1 - iny, 7.2], [x1, y1, 8.9], F)
    els += tiled([x0, y0, 7.2], [x1, y0 + iny, 8.9], F)
    els += tiled([x0, y0 + iny, 7.2], [x0 + inx, y1 - iny, 8.9], F)
    els += tiled([x1 - inx, y0 + iny, 7.2], [x1, y1 - iny, 8.9], F)
    # gilded corner plates
    for cx in (x0, x1 - 1.8):
        for cy in (y0, y1 - 1.8):
            els.append(box([cx, cy, 8.9], [cx + 1.8, cy + 1.8, 9.2], G))
    return model({'f': WOOD, 'g': BRASS, 'm': NS + 'world_map'}, els, particle=WOOD)


def chest_plate():
    """The name plate that hangs over an exploration chest (Robb 2026-12-05: "den text darüber passender und im
    fantasy style", his sketch: a dark panel in a gilded frame, pennants at the ends, a gem on top). Two blocks wide
    (x -8..24), about half a block tall, 1.2 px thick, front = +z; the name is a text display in front of the panel
    and the gem is the chest's own (a small lit block display set on the crest). Both faces are finished."""
    G, P, N = '#g', '#p', '#n'
    z0, z1 = 7.4, 8.6
    els = []
    els += tiled([-5.4, 3.2, z0 + 0.2], [21.4, 10.4, z1 - 0.2], P)          # the panel
    els += tiled([-6.2, 10.4, z0], [22.2, 11.6, z1], G)                     # top rail
    els += tiled([-6.2, 2.0, z0], [22.2, 3.2, z1], G)                       # bottom rail
    for x0 in (-6.4, 21.2):                                                 # the posts
        els.append(box([x0, 1.4, z0 - 0.1], [x0 + 1.2, 12.2, z1 + 0.1], G))
    # the crest: a stepped gable that carries the gem
    els += [
        box([4.0, 11.6, z0], [12.0, 12.6, z1], G),
        box([5.4, 12.6, z0], [10.6, 13.6, z1], G),
        box([6.6, 13.6, z0 - 0.1], [9.4, 14.4, z1 + 0.1], G),
    ]
    # horns that sweep out from the top corners
    for (x, a) in ((-6.0, 22.5), (22.0, -22.5)):
        els.append(box([x - 2.6, 11.2, z0 + 0.1], [x + 2.6, 12.2, z1 - 0.1], G,
                       rot={'angle': a, 'axis': 'z', 'origin': [x, 11.7, 8.0]}))
    # the drop under the middle
    els += [
        box([6.4, 1.0, z0], [9.6, 2.0, z1], G),
        box([7.2, 0.0, z0], [8.8, 1.0, z1], G),
    ]
    # pennants at both ends: cloth in the frame's blue, a gold bar across, a forked foot
    for x0 in (-8.0, 22.8):
        els += [
            box([x0, 2.4, z0 + 0.3], [x0 + 1.2, 11.2, z1 - 0.3], N),
            box([x0 - 0.2, 10.2, z0 + 0.2], [x0 + 1.4, 11.2, z1 - 0.2], G),
            box([x0, 0.8, z0 + 0.3], [x0 + 0.5, 2.4, z1 - 0.3], N),
            box([x0 + 0.7, 0.8, z0 + 0.3], [x0 + 1.2, 2.4, z1 - 0.3], N),
        ]
    # studs along the rails
    for x in (-3.0, 2.0, 14.0, 19.0):
        els.append(box([x - 0.4, 10.7, z0 - 0.15], [x + 0.4, 11.3, z1 + 0.15], '#s'))
        els.append(box([x - 0.4, 2.3, z0 - 0.15], [x + 0.4, 2.9, z1 + 0.15], '#s'))
    return model({'g': NS + 'gilt', 'p': NS + 'plate_panel', 'n': NS + 'plate_cloth', 's': BRASS}, els,
                 particle=NS + 'gilt')


def station_bell():
    """The bell of a lift station: cast bronze under a timber yoke with iron straps, an iron band round the waist,
    the clapper, and a short rope with a red grip. It hangs in the cell under the arm of its post (the shackle
    reaches the chain above); the grip is at waist height."""
    B, W, I = '#b', '#w', '#i'

    def tier(y0, y1, half, tex):
        return box([8.0 - half, y0, 8.0 - half], [8.0 + half, y1, 8.0 + half], tex)
    els = [
        box([7.2, 13.6, 7.2], [8.8, 16.0, 8.8], I),
        box([4.6, 12.4, 6.6], [11.4, 13.6, 9.4], W),
        box([4.2, 12.2, 6.3], [5.0, 13.8, 9.7], I),
        box([11.0, 12.2, 6.3], [11.8, 13.8, 9.7], I),
        tier(11.6, 12.4, 2.2, B),
        tier(10.6, 11.6, 3.0, B),
        tier(7.2, 10.6, 3.3, B),
        tier(9.2, 9.7, 3.5, I),
        tier(5.6, 7.2, 4.0, B),
        tier(4.4, 5.6, 4.8, B),
        tier(3.6, 4.4, 5.3, B),
        tier(3.4, 3.6, 4.4, '#d'),
        box([7.5, 1.8, 7.5], [8.5, 3.6, 8.5], I),
        box([7.0, 0.6, 7.0], [9.0, 2.2, 9.0], I),
        box([7.6, -1.6, 7.6], [8.4, 0.6, 8.4], '#r'),
        box([7.1, -4.2, 7.1], [8.9, -1.6, 8.9], '#t'),
    ]
    tex = {'b': BRONZE, 'w': WOOD, 'i': IRON, 'd': 'minecraft:block/black_concrete', 'r': ROPE,
           't': 'minecraft:block/red_wool'}
    return model(tex, els, particle=BRONZE)


# ----------------------------------------------------------------------------- main

# ----------------------------------------------------------------------------- the mine's own furniture and plant
# Last polish (2026-12-09, Robb: "die Bänke dort durch echte Bänke ersetzen ... passend zu ner Mine ... Stühle ...
# Tische" and "ne art kleine mining gruppe, die tatsächlich neue art tunnel baut ... prop drill"). All stand with
# their foot at y = 0 and face +z (the way a sitter looks, the way the drill bores).

LOG = 'minecraft:block/spruce_log'
LOG_TOP = 'minecraft:block/spruce_log_top'
SEAT_TOP = 8.6      # the top of a seat, px above the floor (WorldSeats sits a player here; decor.py mirrors it)


def _round(x, z, r, y0, y1, tex, top=None):
    """A drum standing upright: a square and the same square turned by 45 degrees (an octagon from above)."""
    over = {'up': (top, [0, 0, 16, 16]), 'down': (top, [0, 0, 16, 16])} if top else None
    a = face_box([x - r, y0, z - r], [x + r, y1, z + r], tex, over)
    b = face_box([x - r, y0, z - r], [x + r, y1, z + r], tex, over,
                 rot={'angle': 45, 'axis': 'y', 'origin': [x, y0, z]})
    return [a, b]


def _log(x0, x1, y, z, r=2.0):
    """A pit prop lying along x: bark all round, the cut wood at both ends."""
    return face_box([x0, y - r, z - r], [x1, y + r, z + r], '#l',
                    {'east': ('#t', [4, 4, 12, 12]), 'west': ('#t', [4, 4, 12, 12])})


def mine_bench():
    """The miners' bench: two thick planks on two sawn pit props, a back board on two stakes, iron straps, and a
    snap tin left on one end. Two blocks wide (x -7..23); two sit on it."""
    els = []
    for x in (-3.0, 19.0):
        els += _round(x, 8.0, 2.8, 0.0, 7.0, '#l', '#t')
    els += tiled([-7.0, 7.0, 3.6], [23.0, SEAT_TOP, 8.0], '#p')
    els += tiled([-7.0, 7.0, 8.3], [23.0, SEAT_TOP, 12.8], '#p')
    for x in (-5.6, 20.0):
        els.append(box([x, 0.0, 1.6], [x + 1.6, 17.0, 3.2], '#w'))
        els.append(box([x - 0.3, 6.6, 1.4], [x + 1.9, 7.4, 13.0], '#i'))
    els += tiled([-7.0, 11.6, 2.0], [23.0, 15.6, 3.0], '#p')
    # the snap tin and a tin mug beside it
    els.append(box([17.0, SEAT_TOP, 5.0], [21.0, SEAT_TOP + 2.6, 8.0], '#i'))
    els.append(box([18.2, SEAT_TOP + 2.6, 6.0], [19.8, SEAT_TOP + 3.2, 7.0], '#b'))
    els.append(box([14.4, SEAT_TOP, 9.6], [15.8, SEAT_TOP + 1.8, 11.0], '#b'))
    tex = {'p': PLANK, 'w': WOOD, 'l': LOG, 't': LOG_TOP, 'i': IRON, 'b': BRASS}
    return model(tex, els, particle=PLANK)


def mine_chair():
    """A stool the men knocked together: a sawn round of a pit prop, a plank seat, a short back of two stakes and a
    slat."""
    els = _round(8.0, 8.0, 3.0, 0.0, 7.0, '#l', '#t')
    els += [
        box([2.6, 7.0, 3.0], [13.4, SEAT_TOP, 13.4], '#p'),
        box([3.0, 0.0, 1.6], [4.6, 17.6, 3.2], '#w'),
        box([11.4, 0.0, 1.6], [13.0, 17.6, 3.2], '#w'),
        box([2.6, 12.6, 2.0], [13.4, 16.4, 3.0], '#p'),
        box([2.4, 6.6, 1.4], [13.6, 7.2, 3.4], '#i'),
    ]
    tex = {'p': PLANK, 'w': WOOD, 'l': LOG, 't': LOG_TOP, 'i': IRON}
    return model(tex, els, particle=PLANK)


def mine_table():
    """The table of a mine yard: an empty cable drum on its side. On it a miner's lamp is NOT part of the model (a
    pit lamp stands on it where the world wants light); a hand of cards, two tin mugs and a lump of ore are."""
    els = _round(8.0, 8.0, 8.6, 0.0, 1.6, '#p', '#p')
    els += _round(8.0, 8.0, 4.2, 1.6, 10.4, '#l', '#t')
    els += _round(8.0, 8.0, 10.4, 10.4, 12.2, '#p', '#p')
    for (x, z) in ((2.0, 8.0), (14.0, 8.0), (8.0, 2.0), (8.0, 14.0)):
        els.append(box([x - 0.6, 1.6, z - 0.6], [x + 0.6, 10.4, z + 0.6], '#i'))
    els.append(box([6.6, 12.2, 6.6], [9.4, 12.8, 9.4], '#i'))          # the hub plate with its bolt
    els.append(box([7.4, 12.8, 7.4], [8.6, 13.6, 8.6], '#i'))
    top = 12.2
    els += [
        box([1.2, top, 10.6], [2.8, top + 2.0, 12.2], '#b'),
        box([12.6, top, 3.0], [14.2, top + 2.0, 4.6], '#b'),
        box([10.6, top, 10.4], [13.4, top + 2.2, 13.0], '#o', rot={'angle': 22.5, 'axis': 'y', 'origin': [12, top, 11.7]}),
        box([2.6, top, 3.4], [5.0, top + 0.2, 6.8], '#c', rot={'angle': 22.5, 'axis': 'y', 'origin': [3.8, top, 5.1]}),
        box([4.2, top, 2.6], [6.6, top + 0.3, 6.0], '#c', rot={'angle': -22.5, 'axis': 'y', 'origin': [5.4, top, 4.3]}),
    ]
    tex = {'p': PLANK, 'l': LOG, 't': LOG_TOP, 'i': IRON, 'b': BRASS, 'o': 'minecraft:block/raw_iron_block',
           'c': 'minecraft:block/birch_planks'}
    return model(tex, els, particle=PLANK)


def rock_drill():
    """The crew's rock drill: a heavy drill on a column that is wedged between two skids, its steel reaching out to
    the face (+z, to z = 31), a crank at the back, the air receiver on the skids behind it and a hose between the
    two. The tunnelling crew of the Mining Isle moves it forward with the heading."""
    I, A, C, W = '#i', '#a', '#c', '#w'
    els = [
        # skids and their cross timbers
        box([2.0, 0.0, -12.0], [4.4, 2.0, 12.0], W),
        box([11.6, 0.0, -12.0], [14.0, 2.0, 12.0], W),
        box([1.0, 2.0, -11.0], [15.0, 3.6, -9.0], W),
        box([1.0, 2.0, 1.0], [15.0, 3.6, 3.4], W),
        box([1.0, 2.0, 9.0], [15.0, 3.6, 11.0], W),
        # the column with its jack head and foot plate
        box([6.6, 3.6, 1.0], [9.4, 4.6, 3.4], I),
        box([7.1, 4.6, 1.3], [8.9, 23.0, 3.1], I),
        box([6.4, 23.0, 0.8], [9.6, 24.2, 3.6], I),
        box([7.4, 24.2, 1.6], [8.6, 26.0, 2.8], A),
        # the clamp and the cradle the drill slides in
        box([6.2, 12.6, 0.6], [9.8, 15.4, 3.8], A),
        box([6.0, 11.4, 3.8], [10.0, 12.6, 14.0], I),
        # the drill: cylinder, valve chest, chuck
        box([5.6, 12.6, 2.0], [10.4, 17.4, 12.0], A),
        box([5.6, 12.6, 2.0], [10.4, 17.4, 12.0], A, rot={'angle': 45, 'axis': 'z', 'origin': [8.0, 15.0, 7.0]}),
        box([6.4, 17.2, 4.0], [9.6, 19.0, 8.0], C),
        box([6.6, 13.6, 12.0], [9.4, 16.4, 15.0], I),
        box([7.0, 14.0, 15.0], [9.0, 16.0, 17.0], C),
        # the steel
        box([7.5, 14.5, 17.0], [8.5, 15.5, 31.0], '#s'),
        box([7.2, 14.2, 29.6], [8.8, 15.8, 31.6], '#s', rot={'angle': 45, 'axis': 'z', 'origin': [8.0, 15.0, 30.6]}),
        # feed screw and crank at the back
        box([7.5, 14.5, -3.0], [8.5, 15.5, 2.0], I),
        box([5.0, 14.6, -3.8], [11.0, 15.4, -3.0], I),
        box([7.6, 12.0, -3.8], [8.4, 18.0, -3.0], I),
        box([10.6, 14.2, -5.4], [11.6, 15.8, -3.8], W),
        # the air receiver lying on the skids, banded, with its gauge
        box([5.0, 3.6, -10.6], [11.0, 9.6, -1.0], C),
        box([5.8, 3.0, -10.2], [10.2, 10.2, -1.4], C),
        box([4.4, 4.4, -10.2], [11.6, 8.8, -1.4], C),
        box([4.2, 2.8, -9.4], [11.8, 10.4, -8.6], I),
        box([4.2, 2.8, -3.2], [11.8, 10.4, -2.4], I),
        box([7.2, 10.2, -6.6], [8.8, 12.0, -5.0], '#b'),
        # the hose from the receiver up to the valve chest
        box([9.6, 9.0, -1.4], [10.6, 10.0, 4.6], '#h'),
        box([9.6, 10.0, 3.6], [10.6, 17.6, 4.6], '#h'),
        box([8.6, 17.4, 4.4], [10.6, 18.4, 5.4], '#h'),
    ]
    tex = {'i': IRON, 'a': 'minecraft:block/anvil', 'c': 'minecraft:block/cut_copper', 'w': WOOD,
           's': 'minecraft:block/iron_block', 'b': BRASS, 'h': 'minecraft:block/black_wool'}
    return model(tex, els, particle='minecraft:block/anvil')


def timber_stack():
    """Pit props waiting to go underground: six sawn logs between four stakes, a seventh leaning against them."""
    els = []
    for (x, z) in ((-3.0, 1.0), (18.0, 1.0), (-3.0, 13.4), (18.0, 13.4)):
        els.append(box([x, 0.0, z], [x + 1.6, 14.0, z + 1.6], '#w'))
    for (y, zs) in ((2.2, (4.2, 8.2, 12.0)), (6.0, (6.2, 10.2)), (9.8, (8.2,))):
        for i, z in enumerate(zs):
            off = (0.0, 1.2, -0.8)[i]
            els.append(_log(-7.0 + off, 23.0 + off, y, z))
    els.append(face_box([19.4, 0.0, -4.0], [23.4, 4.0, 22.0], '#l',
                        {'north': ('#t', [4, 4, 12, 12]), 'south': ('#t', [4, 4, 12, 12])},
                        rot={'angle': 22.5, 'axis': 'y', 'origin': [21.4, 0.0, 9.0]}))
    tex = {'l': LOG, 't': LOG_TOP, 'w': WOOD}
    return model(tex, els, particle=LOG)


def cart_tipped():
    """A tub that left the rails and lies on its side (its open top towards +x), its load spilled before it: the
    mine tub rolled over, piece by piece, and a fan of rubble on the floor."""
    def roll(e):
        (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
        # roll about z: what was up now points to +x; the tub's side (x = 1.2) comes to lie on the floor
        f = [round(y0 - 6.2, 3), round(x0 - 1.2, 3), z0]
        t = [round(y1 - 6.2, 3), round(x1 - 1.2, 3), z1]
        turned = {'up': 'east', 'down': 'west', 'east': 'up', 'west': 'down', 'north': 'north', 'south': 'south'}
        faces = {turned[k]: dict(v) for k, v in e['faces'].items()}
        for k in ('north', 'south'):
            faces[k]['rotation'] = 90
        out = {'from': f, 'to': t, 'faces': faces}
        rot = e.get('rotation')
        if rot:
            ox, oy, oz = rot['origin']
            axis = {'x': 'y', 'y': 'x', 'z': 'z'}[rot['axis']]
            out['rotation'] = {'angle': rot['angle'], 'axis': axis, 'origin': [round(oy - 6.2, 3), round(ox - 1.2, 3), oz]}
        return out
    tub = cart()
    els = [roll(e) for e in tub['elements']]
    rng = random.Random(4131)
    els += _lumps(rng, 9.0, 27.0, -2.0, 18.0, 0.6, 5.2, 18, ('#c', '#c', '#o', '#s'), size=(2.4, 4.2))
    tex = dict(tub['textures'])
    tex.pop('particle', None)
    tex.update({'c': COAL, 'o': 'minecraft:block/coal_ore', 's': 'minecraft:block/stone'})
    return model(tex, els, particle=PLANK)


# what Jost left behind (AetherionMining LostMiner). Each stands against a wall: the model's back is z = 0.

LEATHER = 'minecraft:block/brown_mushroom_block'
CLOTH = 'minecraft:block/white_wool'


def lost_note():
    """A sheet nailed to the wall at a man's eye height (the cell's floor is y 0, the sheet hangs at 21..30)."""
    sheet = face_box([4.6, 21.0, 0.15], [11.4, 30.0, 0.35], '#n', {'south': ('#n', [0, 0, 16, 16])})
    sheet['shade'] = False
    els = [sheet, box([7.6, 28.6, 0.2], [8.4, 29.4, 0.7], '#i')]
    return model({'n': NS + 'note', 'i': IRON}, els, particle=NS + 'note')


def lost_tin():
    """A snap tin on the floor, shut, its carrying handle up; the mug beside it lies on its side, a cloth under
    both."""
    els = [
        box([2.6, 0.0, 3.4], [13.0, 0.3, 11.0], '#c', rot={'angle': 22.5, 'axis': 'y', 'origin': [8.0, 0.0, 7.0]}),
        box([5.0, 0.3, 4.2], [11.0, 5.0, 8.2], '#i'),                                   # the tin
        box([4.8, 5.0, 4.0], [11.2, 5.8, 8.4], '#b'),                                   # its lid's rim
        box([5.4, 5.8, 5.9], [5.9, 8.2, 6.5], '#b'),                                    # the handle
        box([10.1, 5.8, 5.9], [10.6, 8.2, 6.5], '#b'),
        box([5.4, 7.8, 5.9], [10.6, 8.3, 6.5], '#b'),
        box([7.5, 2.2, 8.2], [8.5, 3.4, 8.6], '#b'),                                    # the clasp
        box([11.6, 0.3, 8.6], [14.4, 2.1, 10.4], '#b'),                                 # the mug, on its side
        box([14.4, 0.6, 9.0], [14.7, 1.8, 10.0], '#i'),                                 # ... its dark mouth
    ]
    return model({'i': IRON, 'b': BRASS, 'c': CLOTH}, els, particle=IRON)


def lost_pick():
    """A pick leaning against the wall, head up, a rag tied round the helve, a little fallen rock at its foot."""
    lean = {'angle': -22.5, 'axis': 'x', 'origin': [8.0, 0.0, 8.4]}
    els = [
        box([7.4, 0.0, 7.8], [8.6, 21.0, 9.0], '#w', rot=dict(lean)),                   # the helve
        box([2.6, 19.4, 7.6], [13.4, 21.0, 9.2], '#i', rot=dict(lean)),                 # the head
        box([2.6, 17.8, 7.8], [4.0, 19.4, 9.0], '#i', rot=dict(lean)),                  # its two points, turned down
        box([12.0, 17.8, 7.8], [13.4, 19.4, 9.0], '#i', rot=dict(lean)),
        box([7.1, 11.0, 7.5], [8.9, 13.0, 9.3], '#c', rot=dict(lean)),                  # the rag
        box([8.9, 9.4, 8.0], [9.5, 12.0, 8.8], '#c', rot=dict(lean)),
    ]
    els += _lumps(random.Random(8479), 1.0, 15.0, 1.0, 12.0, 0.3, 2.6, 7, ('#s', '#s', '#d'), size=(1.8, 3.2))
    tex = {'w': WOOD, 'i': IRON, 'c': 'minecraft:block/red_wool', 's': 'minecraft:block/deepslate',
           'd': 'minecraft:block/cobbled_deepslate'}
    return model(tex, els, particle=WOOD)


def lost_helmet():
    """A miner's leather helmet on the floor, crown up, its lamp on the front gone dark."""
    els = [
        box([3.4, 0.0, 3.4], [12.6, 0.8, 12.6], '#l'),                                  # the brim
        box([4.4, 0.8, 4.4], [11.6, 4.4, 11.6], '#l'),                                  # the crown
        box([5.4, 4.4, 5.4], [10.6, 5.6, 10.6], '#l'),
        box([7.5, 0.8, 4.0], [8.5, 5.9, 12.0], '#i'),                                   # the comb over the crown
        box([6.9, 1.4, 11.6], [9.1, 3.8, 13.2], '#b'),                                  # the lamp
        box([7.3, 1.8, 13.2], [8.7, 3.4, 13.5], '#i'),                                  # ... its glass, sooted black
        box([7.6, 3.8, 12.0], [8.4, 4.6, 12.8], '#b'),
    ]
    return model({'l': LEATHER, 'i': IRON, 'b': BRASS}, els, particle=LEATHER)


def light_pillar():
    """A marker's column of light, 1.5 blocks tall at scale 1 from the display's own height up (LightPillar
    stretches it): two square tubes of see-through light, one inside the other and turned 45 degrees, and a flat
    ring round the foot. No top, no bottom, no shading."""
    L, R = '#l', '#r'
    side = {'texture': L, 'uv': [0, 0, 16, 16]}
    els = []
    for half, rot in ((5.0, None), (3.0, {'angle': 45, 'axis': 'y', 'origin': [8.0, 8.0, 8.0]})):
        e = {'from': [8.0 - half, 8.0, 8.0 - half], 'to': [8.0 + half, 32.0, 8.0 + half], 'shade': False,
             'faces': {d: dict(side) for d in ('north', 'south', 'east', 'west')}}
        if rot:
            e['rotation'] = rot
        els.append(e)
    els.append({'from': [-12.0, 8.2, -12.0], 'to': [28.0, 8.2, 28.0], 'shade': False,
                'faces': {'up': {'texture': R, 'uv': [0, 0, 16, 16]}, 'down': {'texture': R, 'uv': [0, 0, 16, 16]}}})
    return model({'l': LIGHT, 'r': LIGHT_RING}, els, particle=LIGHT)


def main():
    os.makedirs(MODELS, exist_ok=True)
    paint_textures()
    lights = {}
    built = {}
    for name, fn in (('lamp', lambda: lamp((1,))), ('lamp_twin', lambda: lamp((1, -1))), ('lamp_wall', lamp_wall),
                     ('lamp_low', lamp_low), ('lamp_quay', lamp_quay), ('lantern_top', lantern_top),
                     ('tool_rack', tool_rack), ('bell_frame', bell_frame),
                     ('pit_lamp', lambda: pit_lamp((1,))), ('pit_lamp_twin', lambda: pit_lamp((1, -1))),
                     ('pit_lamp_wall', pit_lamp_wall), ('pit_lamp_hang', pit_lamp_hang),
                     ('pit_lamp_stand', pit_lamp_stand), ('pit_lamp_stand_soul', lambda: pit_lamp_stand(True))):
        m, centres = fn()
        built[name] = m
        lights[name] = [[round(v, 2) for v in c] for c in centres]
    built.update({
        'rail': rail(), 'rail_buffer': rail_buffer(), 'cart': cart(), 'cart_load': cart_load(), 'ore_bin': ore_bin(),
        'stone_pallet': stone_pallet(), 'wheelbarrow': wheelbarrow(), 'signpost': signpost(),
        'rowboat': rowboat(), 'fish_rack': fish_rack(), 'creels': creels(), 'sacks': sacks(),
        'weapon_rack': weapon_rack(), 'morning_bell': morning_bell(), 'station_bell': station_bell(),
        'sheave_wheel': sheave_wheel(), 'hoist_rope': hoist_rope(),
        'bollard': bollard(), 'mooring_rope': mooring_rope(), 'chest_plate': chest_plate(),
        'world_map': world_map(),
        'bird_sit': bird('sit'), 'bird_fly_up': bird('up'), 'bird_fly_down': bird('down'),
        'mine_bench': mine_bench(), 'mine_chair': mine_chair(), 'mine_table': mine_table(),
        'rock_drill': rock_drill(), 'timber_stack': timber_stack(), 'cart_tipped': cart_tipped(),
        'light_pillar': light_pillar(),
        'lost_note': lost_note(), 'lost_tin': lost_tin(), 'lost_pick': lost_pick(), 'lost_helmet': lost_helmet(),
    })
    farm, farm_lights, farm_bases = farm_props.build(sys.modules[__name__])
    built.update(farm)
    lights.update(farm_lights)
    bases = {'board': board()}
    bases.update(farm_bases)
    fish, fish_lights, fish_bases = fish_props.build(sys.modules[__name__])
    built.update(fish)
    lights.update(fish_lights)
    bases.update(fish_bases)
    isle, isle_lights, isle_bases = main_props.build(sys.modules[__name__])
    built.update(isle)
    lights.update(isle_lights)
    bases.update(isle_bases)
    mine, mine_lights, mine_bases = mine_props.build(sys.modules[__name__])
    built.update(mine)
    lights.update(mine_lights)
    bases.update(mine_bases)
    dgn, dgn_lights, dgn_bases = dungeon_props.build(sys.modules[__name__])
    built.update(dgn)
    lights.update(dgn_lights)
    bases.update(dgn_bases)
    cap, cap_lights, cap_bases = capital_props.build(sys.modules[__name__])
    built.update(cap)
    lights.update(cap_lights)
    bases.update(cap_bases)
    inner, inner_lights, inner_bases = interior_props.build(sys.modules[__name__])
    built.update(inner)
    lights.update(inner_lights)
    bases.update(inner_bases)
    gear, gear_lights, gear_bases = life_props.build(sys.modules[__name__])
    built.update(gear)
    lights.update(gear_lights)
    bases.update(gear_bases)
    fo, fo_lights, fo_bases = forage_props.build(sys.modules[__name__])
    built.update(fo)
    lights.update(fo_lights)
    bases.update(fo_bases)
    sc, sc_lights, sc_bases = scene_props.build(sys.modules[__name__], built)
    built.update(sc)
    lights.update(sc_lights)
    bases.update(sc_bases)
    FOOT.update(scene_props.FOOT)
    wk, wk_lights, wk_bases = walk_props.build(sys.modules[__name__], built)
    built.update(wk)
    lights.update(wk_lights)
    bases.update(wk_bases)
    FOOT.update(walk_props.FOOT)
    se, se_lights, se_bases = secret_props.build(sys.modules[__name__], built)
    built.update(se)
    lights.update(se_lights)
    bases.update(se_bases)
    FOOT.update(secret_props.FOOT)
    fd, fd_lights, fd_bases = fade_props.build(sys.modules[__name__], built)
    built.update(fd)
    lights.update(fd_lights)
    bases.update(fd_bases)
    FOOT.update(fade_props.FOOT)
    st, st_lights, st_bases = ship_tools.build(sys.modules[__name__], built)
    built.update(st)
    lights.update(st_lights)
    bases.update(st_bases)
    cloth_props.build(sys.modules[__name__], built, bases)    # round islewalk: waving cloth, its sprites and shaders
    for dest, icon in BOARDS.items():
        built['board_' + dest] = child(bases['board']['elements'], NS + 'board', {'icon': icon})
    for name, m in list(built.items()) + list(bases.items()):
        check(name, m)
    assert set(built) == set(CODES), sorted(set(built) ^ set(CODES))
    out = dict(built)
    out.update(bases)
    for name, m in out.items():
        texture_vars(m)
        with open(os.path.join(MODELS, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump(m, f, indent=1)
            f.write('\n')
    icons_path = os.path.join(HERE, 'gui_icons.json')
    with open(icons_path, encoding='utf-8') as f:
        icons = json.load(f)
    # rows of other generators on the same material stay (gen_fish_icons.py: the Angler's Log's fish from 8530)
    keep = [list(e) for e in icons.get(MATERIAL, []) if not str(e[1]).startswith(NS)]
    icons[MATERIAL] = sorted(keep + [[code, NS + name] for name, code in CODES.items()], key=lambda e: e[0])
    with open(icons_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(icons, f, indent=2, sort_keys=True)
        f.write('\n')
    # what the world generator needs to know about each model: its code, its foot, where it glows
    meta = {name: {'cmd': CODES[name], 'foot': FOOT.get(name, 0), 'lights': lights.get(name, [])}
            for name in sorted(CODES)}
    meta['_board_heights'] = list(BOARD_HEIGHTS)
    meta['bollard']['rope_eye'] = list(ROPE_EYE)
    with open(os.path.join(HERE, 'world_props.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(meta, f, indent=1, sort_keys=True)
        f.write('\n')
    print('wrote %d models (%d bases), %d codes on %s' % (len(out), len(bases), len(CODES), MATERIAL))


if __name__ == '__main__':
    main()
