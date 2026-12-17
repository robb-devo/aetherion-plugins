"""The working gear of the main island's people (2026-12-17, the life round): what an NPC holds while it works at its
post (a broom, a hammer, a ledger, a lighting pole, a net, a crate on the way to the hoist) and the few things it sets
down for a moment (a crate on the quay, fish on the table, a mug on the counter). AetherionQuests' LifeWork puts them
in hands and on the ground; quests-life.json (AetherionHub/tools/mainisle/life.py) carries their codes, so the jar
has none of its own. gen_world_props.py builds them with the rest (codes 8970..8999 on minecraft:turtle_scute) and
checks them with the same rules; this file only holds their shapes.

Two kinds: TOOLS are drawn like a vanilla tool sprite (the handle low left, the head high right, a pixel or two
thick) and held with the vanilla handheld transform; GOODS are small solid things held like a block item. Textures are
vanilla block textures only: nothing to paint.

Robb, 2026-12-17: "paar blöcke bewegen, mal kurz so ausschauen, als würde man was abbauen, oder sneaken, sind absolut 0
sonderbar bzw einzigartig. das muss MASSIV elevated werden." So the work is done with the thing it is done with.
"""
from gen_hub_props import box

OAK = 'minecraft:block/stripped_oak_log'
OAK_PLANK = 'minecraft:block/oak_planks'
SPRUCE = 'minecraft:block/stripped_spruce_log'
PLANK = 'minecraft:block/spruce_planks'
DARK = 'minecraft:block/dark_oak_planks'
IRON = 'minecraft:block/iron_block'
BLACK = 'minecraft:block/polished_blackstone'
GOLD = 'minecraft:block/gold_block'
COPPER = 'minecraft:block/cut_copper'
HAY = 'minecraft:block/hay_block_side'
HAY_TOP = 'minecraft:block/hay_block_top'
WOOL = 'minecraft:block/white_wool'
CREAM = 'minecraft:block/calcite'
LEATHER = 'minecraft:block/brown_terracotta'
RED = 'minecraft:block/red_wool'
BLUE = 'minecraft:block/blue_wool'
GLOW = 'minecraft:block/shroomlight'
NET = 'minecraft:block/cobweb'
STRING = 'minecraft:block/white_wool'
BREAD = 'minecraft:block/stripped_birch_log'
CRUST = 'minecraft:block/orange_terracotta'
FISH = 'minecraft:block/light_gray_terracotta'
FISH_BACK = 'minecraft:block/cyan_terracotta'
RAW = 'minecraft:block/raw_iron_block'
GRASS = 'minecraft:block/moss_block'
TALLOW = 'minecraft:block/white_terracotta'
CLAY = 'minecraft:block/terracotta'
GLASS = 'minecraft:block/glass'

_NAMES = (
    # tools, held like a vanilla tool
    'broom', 'hammer', 'saw', 'knife', 'needle', 'lighting_pole', 'handbell', 'feed_scoop', 'brush', 'smoker',
    'lute', 'blade', 'quill', 'lantern_pole',
    # goods, held like a block
    'ledger', 'coin_purse', 'mug', 'crate', 'sack', 'net', 'scroll', 'rag', 'basket', 'bread_tray', 'cloth_bolt',
    'spice_jar', 'jug', 'herb_bundle', 'candle_box', 'fish_pair',
)
CODES = {name: 8970 + i for i, name in enumerate(_NAMES)}
assert max(CODES.values()) <= 8999
FOOT = {}
TOOLS = set(_NAMES[:14])

# vanilla's item/handheld: a tool sprite's handle in the hand, its head up and out
HANDHELD = {
    'thirdperson_righthand': {'rotation': [0, -90, 55], 'translation': [0, 4.0, 0.5], 'scale': [0.85, 0.85, 0.85]},
    'thirdperson_lefthand': {'rotation': [0, 90, -55], 'translation': [0, 4.0, 0.5], 'scale': [0.85, 0.85, 0.85]},
    'firstperson_righthand': {'rotation': [0, -90, 25], 'translation': [1.13, 3.2, 1.13], 'scale': [0.68, 0.68, 0.68]},
    'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [1.13, 3.2, 1.13], 'scale': [0.68, 0.68, 0.68]},
}


def B(x0, y0, z0, x1, y1, z1, tex):
    return box([x0, y0, z0], [x1, y1, z1], tex)


def along(parts, lo=-2.0, angle=-45):
    """A tool laid out upright (y from `lo` up, centred on x = z = 8), turned onto the sprite's diagonal: each part
    (y0, y1, half width, half depth, texture[, dx]) becomes one element turned by `angle` round the model's middle."""
    els = []
    for p in parts:
        y0, y1, hw, hd, tex = p[:5]
        dx = p[5] if len(p) > 5 else 0.0
        e = B(8 - hw + dx, lo + y0, 8 - hd, 8 + hw + dx, lo + y1, 8 + hd, tex)
        e['rotation'] = {'angle': angle, 'axis': 'z', 'origin': [8, 8, 8]}
        els.append(e)
    return els


# ------------------------------------------------------------------------------------------------------ tools
def broom():
    return along([(0, 17, 0.5, 0.5, SPRUCE), (16, 18, 1.6, 1.0, LEATHER), (18, 24, 2.4, 1.2, HAY),
                  (24, 25.5, 2.0, 1.0, HAY_TOP)], lo=-6)


def hammer():
    return along([(0, 11, 0.55, 0.55, OAK), (10, 13, 2.6, 1.1, BLACK), (10.4, 12.6, 3.2, 0.9, IRON)], lo=1)


def saw():
    return along([(0, 4, 0.9, 0.6, DARK), (4, 5, 1.3, 0.7, DARK), (5, 17, 1.4, 0.15, IRON, 0.6),
                  (5, 17, 0.4, 0.3, IRON, -0.8)], lo=-1)


def knife():
    return along([(0, 4, 0.55, 0.5, DARK), (4, 4.6, 0.9, 0.6, IRON), (4.6, 10, 0.8, 0.12, IRON)], lo=2)


def needle():
    # a sailmaker's needle and a hank of twine (the needle alone would vanish in a hand)
    els = along([(0, 7, 0.25, 0.25, IRON)], lo=5)
    els += [B(5.5, 5.5, 7.0, 9.5, 8.5, 9.0, STRING), B(6.5, 4.5, 7.5, 8.5, 9.5, 8.5, STRING)]
    return els


def lighting_pole():
    return along([(0, 34, 0.5, 0.5, SPRUCE), (34, 35, 0.9, 0.9, COPPER), (35, 37.5, 0.35, 0.35, COPPER),
                  (37.5, 39, 0.7, 0.7, GLOW)], lo=-14)


def lantern_pole():
    els = along([(0, 30, 0.55, 0.55, DARK), (30, 31, 1.6, 0.4, BLACK)], lo=-12)
    # the lantern hangs from the pole's hook, upright
    els += [B(18.5, 13.5, 6.5, 21.5, 17.5, 9.5, GLASS), B(18.0, 17.5, 6.0, 22.0, 18.5, 10.0, BLACK),
            B(18.0, 12.5, 6.0, 22.0, 13.5, 10.0, BLACK), B(19.4, 14.4, 7.4, 20.6, 16.6, 8.6, GLOW)]
    return els


def handbell():
    return along([(0, 6, 0.6, 0.6, DARK), (6, 7, 1.0, 1.0, GOLD), (7, 9, 1.8, 1.8, GOLD), (9, 12, 2.6, 2.6, GOLD),
                  (12, 12.8, 3.1, 3.1, GOLD), (12.3, 13.6, 0.6, 0.6, BLACK)], lo=0)


def feed_scoop():
    return along([(0, 6, 0.5, 0.5, OAK), (6, 7, 2.2, 2.2, OAK_PLANK), (7, 11, 2.4, 2.4, OAK_PLANK),
                  (10.4, 11.2, 1.9, 1.9, HAY_TOP)], lo=0)


def brush():
    return along([(0, 10, 0.4, 0.4, DARK), (10, 11, 0.6, 0.6, COPPER), (11, 13.5, 0.7, 0.5, BLUE)], lo=1)


def smoker():
    els = along([(0, 6, 1.6, 1.0, LEATHER), (6, 7, 2.2, 2.2, IRON), (7, 13, 2.2, 2.2, IRON),
                 (13, 15, 1.0, 1.0, IRON), (15, 16.5, 0.45, 0.45, BLACK)], lo=-1)
    return els


def lute():
    return along([(0, 2, 3.2, 1.6, PLANK), (2, 7, 4.0, 1.8, PLANK), (7, 9, 3.0, 1.6, PLANK),
                  (9, 19, 0.7, 0.6, DARK), (19, 22, 1.0, 0.7, DARK), (2, 18, 0.25, 1.9, STRING, 0.0)], lo=-4)


def blade():
    return along([(0, 4, 0.6, 0.6, LEATHER), (4, 4.8, 2.2, 0.7, IRON), (4.8, 15, 1.0, 0.2, IRON),
                  (15, 16, 0.5, 0.2, IRON)], lo=-1)


def quill():
    return along([(0, 2, 0.15, 0.15, BLACK), (2, 6, 0.3, 0.3, CREAM), (6, 13, 1.6, 0.2, WOOL)], lo=2)


# ------------------------------------------------------------------------------------------------------ goods
def ledger():
    """An open ledger: two boards in brown, the pages in cream, a red ribbon."""
    return [B(2, 0, 3, 8, 1, 13, LEATHER), B(8, 0, 3, 14, 1, 13, LEATHER),
            B(2.5, 1, 3.5, 7.8, 2.2, 12.5, CREAM), B(8.2, 1, 3.5, 13.5, 2.2, 12.5, CREAM),
            B(7.6, 0.6, 3, 8.4, 2.4, 13, LEATHER), B(7.8, 2.2, 6, 8.2, 2.3, 14.5, RED)]


def coin_purse():
    return [B(4, 0, 4, 12, 6, 12, LEATHER), B(5, 6, 5, 11, 8, 11, LEATHER), B(6.5, 8, 6.5, 9.5, 9, 9.5, BLACK),
            B(11, 1, 6, 13, 1.6, 8, GOLD), B(10.5, 0, 9, 12.5, 0.6, 11, GOLD)]


def mug():
    return [B(4, 0, 4, 11, 9, 11, PLANK), B(3.8, 2, 3.8, 11.2, 3, 11.2, BLACK), B(3.8, 6.5, 3.8, 11.2, 7.5, 11.2, BLACK),
            B(4.5, 9, 4.5, 10.5, 10.4, 10.5, WOOL), B(11, 2.5, 6.5, 13.5, 7.5, 8.5, DARK)]


def crate():
    return [B(2, 0, 3, 14, 9, 13, OAK_PLANK), B(1.6, 0, 2.6, 2.6, 9, 3.6, DARK), B(13.4, 0, 2.6, 14.4, 9, 3.6, DARK),
            B(1.6, 0, 12.4, 2.6, 9, 13.4, DARK), B(13.4, 0, 12.4, 14.4, 9, 13.4, DARK),
            B(2, 8.6, 7.4, 14, 9.6, 8.6, DARK), B(4, 9, 7.6, 12, 11, 8.4, LEATHER)]


def sack():
    return [B(3, 0, 4, 13, 8, 12, HAY), B(4, 8, 5, 12, 11, 11, HAY), B(6, 11, 6.5, 10, 12, 9.5, LEATHER),
            B(6.5, 12, 7, 9.5, 13.5, 9, HAY)]


def net():
    return [B(2, 0, 3, 14, 5, 13, NET), B(3, 5, 4, 13, 7, 12, NET), B(2, 1.8, 2.8, 14, 2.6, 13.2, LEATHER),
            B(5, 6.5, 5, 7, 8, 7, CREAM), B(10, 5.5, 9, 12, 7, 11, CREAM)]


def scroll():
    return [B(3, 0, 7, 13, 2, 9, CREAM), B(2.4, -0.2, 6.6, 3.4, 2.2, 9.4, DARK), B(12.6, -0.2, 6.6, 13.6, 2.2, 9.4, DARK),
            B(5, 0.6, 8.8, 11, 1.4, 10.5, CREAM), B(7.5, 1.6, 6.5, 8.5, 2.3, 9.5, RED)]


def rag():
    return [B(4, 0, 5, 12, 1.2, 11, WOOL), B(5, 1.2, 6, 10, 2.2, 10, WOOL), B(9, 0, 10, 12, 1.6, 13, WOOL)]


def basket():
    return [B(3, 0, 4, 13, 6, 12, HAY), B(3.6, 6, 4.6, 12.4, 6.8, 11.4, OAK), B(7.4, 6, 4.5, 8.6, 12, 5.5, OAK),
            B(7.4, 6, 10.5, 8.6, 12, 11.5, OAK), B(7.4, 11, 4.5, 8.6, 12, 11.5, OAK),
            B(4.5, 5, 5.5, 8, 7.5, 9, RED), B(8.5, 5, 6.5, 11.5, 7.2, 10, GRASS)]


def bread_tray():
    return [B(1, 0, 3, 15, 1.2, 13, OAK_PLANK), B(1, 1.2, 3, 15, 2.4, 3.8, OAK_PLANK),
            B(1, 1.2, 12.2, 15, 2.4, 13, OAK_PLANK), B(2.5, 1.2, 5, 7, 4.6, 11, CRUST), B(8.5, 1.2, 4.5, 13.5, 4.2, 8, CRUST),
            B(8.5, 1.2, 8.5, 13, 3.8, 11.5, BREAD)]


def cloth_bolt():
    return [B(1, 0, 5, 15, 5, 11, BLUE), B(1, 5, 5.5, 15, 6, 10.5, BLUE), B(0.4, 1, 6.5, 1, 4.5, 9.5, DARK),
            B(15, 1, 6.5, 15.6, 4.5, 9.5, DARK), B(4, 0, 4.6, 6, 6.2, 11.4, RED)]


def spice_jar():
    return [B(5, 0, 5, 11, 7, 11, CLAY), B(5.5, 7, 5.5, 10.5, 8, 10.5, CLAY), B(6, 8, 6, 10, 10, 10, CRUST),
            B(5.2, 10, 5.2, 10.8, 11, 10.8, LEATHER)]


def jug():
    return [B(4.5, 0, 4.5, 11.5, 8, 11.5, CLAY), B(5.5, 8, 5.5, 10.5, 11, 10.5, CLAY), B(6.5, 11, 6.5, 9.5, 13, 9.5, CLAY),
            B(11.5, 3, 7, 13.2, 10, 9, CLAY), B(6, 13, 6, 10, 13.6, 10, DARK)]


def herb_bundle():
    return [B(7, 0, 7, 9, 6, 9, OAK), B(5, 6, 5, 11, 12, 11, GRASS), B(4, 9, 6, 7, 14, 9, GRASS),
            B(9, 8, 7, 12, 13, 10, GRASS), B(6.5, 5.4, 6.5, 9.5, 6.4, 9.5, STRING)]


def candle_box():
    return [B(2, 0, 4, 14, 4, 12, OAK_PLANK), B(3, 4, 5, 5, 10, 7, TALLOW), B(6, 4, 5, 8, 11, 7, TALLOW),
            B(9, 4, 5, 11, 9, 7, TALLOW), B(3, 4, 8.5, 5, 9, 10.5, TALLOW), B(6, 4, 8.5, 8, 10, 10.5, TALLOW),
            B(9, 4, 8.5, 11, 11, 10.5, TALLOW), B(12, 4, 6, 13, 8, 10, TALLOW)]


def fish_pair():
    """Two fish on a cord: a catch carried home, a fish laid on the table."""
    return [B(3, 2, 7, 12, 5, 9, FISH), B(3, 4.4, 7.2, 12, 5.4, 8.8, FISH_BACK), B(12, 2.5, 7.4, 14.5, 4.5, 8.6, FISH),
            B(1, 1.8, 7.6, 3, 5.2, 8.4, FISH_BACK), B(4, 5.5, 9.2, 12, 8.5, 11.2, FISH),
            B(4, 7.9, 9.4, 12, 8.9, 11, FISH_BACK), B(7.5, 5, 8, 8.5, 12, 9, STRING)]


def build(G):
    """(built models, their light centres, base models). Called by gen_world_props.main()."""
    fns = {
        'broom': broom, 'hammer': hammer, 'saw': saw, 'knife': knife, 'needle': needle,
        'lighting_pole': lighting_pole, 'handbell': handbell, 'feed_scoop': feed_scoop, 'brush': brush,
        'smoker': smoker, 'lute': lute, 'blade': blade, 'quill': quill, 'lantern_pole': lantern_pole,
        'ledger': ledger, 'coin_purse': coin_purse, 'mug': mug, 'crate': crate, 'sack': sack, 'net': net,
        'scroll': scroll, 'rag': rag, 'basket': basket, 'bread_tray': bread_tray, 'cloth_bolt': cloth_bolt,
        'spice_jar': spice_jar, 'jug': jug, 'herb_bundle': herb_bundle, 'candle_box': candle_box,
        'fish_pair': fish_pair,
    }
    assert set(fns) == set(CODES), sorted(set(fns) ^ set(CODES))
    built, lights = {}, {}
    for name, fn in fns.items():
        els = fn()
        texs = sorted({f['texture'] for e in els for f in e['faces'].values()})
        keys = {t: 't%d' % i for i, t in enumerate(texs)}
        for e in els:
            for f in e['faces'].values():
                f['texture'] = '#' + keys[f['texture']]
        m = G.model({k: t for t, k in keys.items()}, els)
        if name in TOOLS:
            m['display'].update(HANDHELD)
        built[name] = m
        lights[name] = [[8.0, 8.0, 8.0]] if name in ('lighting_pole', 'lantern_pole') else []
    return built, lights, {}
