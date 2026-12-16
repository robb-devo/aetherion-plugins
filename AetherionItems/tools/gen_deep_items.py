#!/usr/bin/env python3
"""The Deep's item pictures: the 60 armour icons, the five sigils, the Tally and the three Core shards.

    python gen_deep_items.py [preview.png]

Writes assets/aetherion/textures/item/deep/*.png and assets/aetherion/models/item/deep/*.json under
AetherionItems/resourcepack and the CustomModelData rows into gui_icons.json (build_served_pack.py merges them
into the served pack's item models; the code block 10500 to 10599 is the Deep's alone, see
de.aetherion.items.dungeon.DungeonCalling#MODEL_BASE). The weapons are models, not pictures:
BossEngine/tools/bossforge/deep_weapons.py.

The armour is drawn in gen_armor_art.py's language (16x16 templates in colour ramps, the game's own size and
shading), so it sits beside every other set. A calling has its cut, a rung has its matter:

    Bulwark     closed helm with rivets, cuirass, plate legs and boots          (iron)
    Shade       hood, shirt with a strap, wraps, soft boots                     (leather)
    Vanguard    crested helm, mail cuirass, plate legs and boots                (chainmail)
    Sanctuary   cowl with a brow stone, vestment with a cross, robes, sandals   (gold)
    Spiritbind  circlet hood, mantle with a talisman, wraps, soft boots         (leather)

    rung 1  the Warden's Prison    cell-door iron, rust, rag, tallow
    rung 2  the Frostbound         rimed steel, white cloth, ice
    rung 3  the Throne of Ashes    charred plate, soot, embers; a stone on chest and belt

Leather pieces: the game tints a leather item's first layer with its dye, so their picture is the second layer
over an empty first one.
"""
import json
import math
import os
import sys

from PIL import Image

import gen_armor_art as art
from gen_armor_art import D, E, at, grid, over, swap, paint, tones

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
MODELS = os.path.join(PACK, 'models', 'item', 'deep')
TEX = os.path.join(PACK, 'textures', 'item', 'deep')
NS = 'aetherion:item/deep/'
BASE = 10500
CALLINGS = ('bulwark', 'shade', 'vanguard', 'sanctuary', 'spiritbind')
PIECES = ('helmet', 'chestplate', 'leggings', 'boots')
ARMOUR = {'bulwark': 'iron', 'shade': 'leather', 'vanguard': 'chainmail', 'sanctuary': 'golden',
          'spiritbind': 'leather'}
TOKEN = 'prismarine_shard'

EMBER = (0xb95a14, 0xf08a2c, 0xfcc588)
RAG = (0x57534a, 0x857f70, 0xaaa493)
# calling -> rung -> ramps M (the matter), S (bands and hems), T (the calling's colour)
RAMPS = {
    'bulwark': (
        {'M': (0x3e434c, 0x666c77, 0x9aa1ae), 'S': (0x5a3a28, 0x7a5238, 0xa87a56), 'T': (0x3a4a5e, 0x586f8a, 0x8fa8c4)},
        {'M': (0x5d7388, 0x93b2c8, 0xd3e8f2), 'S': (0x3f5a78, 0x5f86ac, 0xa5cdea), 'T': (0x4f9cc8, 0x8fd4f4, 0xdff6ff)},
        {'M': (0x2c2628, 0x443b3d, 0x6a5e5f), 'S': EMBER, 'T': (0xc8401a, 0xff7a2a, 0xffd08a)}),
    'shade': (
        {'M': (0x2a2233, 0x40354d, 0x5d506b), 'S': RAG, 'T': (0x4a2a6e, 0x7347a6, 0xa67ad6)},
        {'M': (0x8e99a6, 0xc3ccd6, 0xeef3f7), 'S': (0x5a6a7c, 0x8496aa, 0xb7c6d4), 'T': (0x6a58b0, 0x9a8ae0, 0xd0c8ff)},
        {'M': (0x1c181c, 0x2e282c, 0x4a4246), 'S': (0x3a3034, 0x5a4a4e, 0x7e6c6e), 'T': (0xa03a2a, 0xe8662e, 0xffb070)}),
    'vanguard': (
        {'M': (0x4a4f58, 0x767c88, 0xa6adb8), 'S': (0x2b2d33, 0x4b4f57, 0x7a7f89), 'T': (0x6a1c1c, 0x9a2e2a, 0xc8524a)},
        {'M': (0x62788c, 0x98b4c8, 0xd0e4ee), 'S': (0x3c546e, 0x5c80a4, 0x9cc4e2), 'T': (0x8a2430, 0xc23a44, 0xee7a7e)},
        {'M': (0x2c2628, 0x463c3e, 0x6c6061), 'S': EMBER, 'T': (0xb02a1a, 0xf0502a, 0xffa070)}),
    'sanctuary': (
        {'M': (0x7a705c, 0xa69a80, 0xcfc4aa), 'S': (0x6e5320, 0xa07c34, 0xd0ac58), 'T': (0xc87a1a, 0xffb44a, 0xfff0c4)},
        {'M': (0x9aa8b6, 0xd0dae4, 0xf6fafc), 'S': (0x9a7c3a, 0xd4b464, 0xf4e2a4), 'T': (0x7fb8d8, 0xc4e8f8, 0xffffff)},
        {'M': (0x3a3436, 0x595052, 0x847a7a), 'S': (0xac7501, 0xe2b13c, 0xedca74), 'T': (0xc8501a, 0xff8a2a, 0xffe0a0)}),
    'spiritbind': (
        {'M': (0x1e4a48, 0x2f6e6a, 0x4e9892), 'S': RAG, 'T': (0x1c9a90, 0x4fd8c8, 0xb8fff2)},
        {'M': (0x4f8f9c, 0x8cc8d2, 0xd2f2f4), 'S': (0x3c6a80, 0x5f9ab4, 0xa4d4e6), 'T': (0x2ab8c8, 0x7ae8f0, 0xe4ffff)},
        {'M': (0x1e2a2c, 0x2f4244, 0x4c6466), 'S': EMBER, 'T': (0x1cb0a0, 0x5ff0d8, 0xd8fff4)}),
}

STRAP = at(4, '           c    ', '          c     ', '         c      ', '        c       ', '       c        ',
           '      c         ', '     c          ')
CROSS = at(5, '       ee       ', '       ed       ', '     eeddc      ', '     dccbb      ', '       dc       ',
           '       cb       ')
BROW = at(5, '       st       ', '       rs       ')
BELT = at(2, '       st       ', '       rq       ')
BARS = at(7, '     0  0  0    ', '     0  0  0    ')


def robes():
    """Leggings as a robe: one skirt to the hem, a fold down its middle."""
    return grid([
        D,
        '..000000000000..',
        '..AdeddccccbbA..',
        '..034443333220..',
        '..034433333220..',
        '..034433332220..',
        '..034432332220..',
        '..034432332220..',
        '..034332322220..',
        '..033332322210..',
        '..033332222210..',
        '..033322222110..',
        '..AddccccccbbA..',
        '..000000000000..',
        D, D])


def templates(calling, rung):
    """{piece: 16 rows} of one calling on one rung."""
    late = rung >= 3
    if calling == 'bulwark':
        helm = over(art.plate_helm(), BARS, at(5, '    5      4    '))
        chest = over(art.plate_chest(), art.RIVETS)
        legs, boots = art.plate_legs(), art.plate_boots()
    elif calling == 'vanguard':
        helm = over(art.plate_helm(), art.CREST)
        chest = over(art.plate_chest(), at(5, '          b     ', '         b      ', E, E, '      b         ',
                                           '     b          '))
        legs, boots = art.plate_legs(), art.plate_boots()
    elif calling == 'shade':
        helm = art.hood_helm()
        chest = over(art.shirt_chest(), STRAP)
        legs, boots = swap(art.plate_legs(), art.T2M), swap(art.plate_boots(), art.T2M)
    elif calling == 'sanctuary':
        helm = over(art.hood_helm(), BROW)
        chest = over(art.shirt_chest(), CROSS)
        legs, boots = robes(), swap(art.plate_boots(), art.T2S)
    else:
        helm = over(swap(art.hood_helm(), art.S2T), BROW)
        chest = over(art.shirt_chest(), art.GEM)
        legs, boots = swap(art.plate_legs(), art.T2M), over(swap(art.plate_boots(), art.T2M), at(3, '    st    st    '))
    if late:
        if calling not in ('sanctuary', 'spiritbind'):
            chest = over(chest, art.GEM)
        if calling != 'sanctuary':
            legs = over(legs, BELT)
    return {'helmet': helm, 'chestplate': chest, 'leggings': legs, 'boots': boots}


def armour(calling, rung):
    """{piece: image} of one calling on one rung."""
    pal = {ramp: tones(v) for ramp, v in RAMPS[calling][rung - 1].items()}
    out = {}
    for piece, t in templates(calling, rung).items():
        cells = [list(r) for r in t]
        if calling == 'vanguard':
            art.FX['chain'](cells)
        out[piece] = paint(cells, pal)
    return out


# ----------------------------------------------------------------------------------------------- the tokens
EMBLEM = {
    'bulwark': ['.ssssss.', '.strrqs.', '.strrqs.', '.srrrqs.', '.srrqqs.', '..srqs..', '...ss...', '........'],
    'shade': ['........', '..ssss..', '.s....s.', 's..tt..s', 's..tt..s', '.r....r.', '..rrrr..', '........'],
    'vanguard': ['...tt...', '...ts...', '...ss...', '...sr...', '...sr...', '.rssrrq.', '...rq...', '...qq...'],
    'sanctuary': ['...ss...', '...st...', '.sssttr.', '.srrrrq.', '...sr...', '...sr...', '...rq...', '........'],
    'spiritbind': ['..ssss..', '.s....r.', '.s.tt.r.', '.s.t..r.', '.s.ssrr.', '.s......', '..ssssr.', '........'],
}
SIGIL_FIELD = {'bulwark': (0x1c2430, 0x2a3646, 0x3c4c60), 'shade': (0x160c22, 0x24163a, 0x382456),
               'vanguard': (0x2a0e0e, 0x461818, 0x662424), 'sanctuary': (0x3a2c10, 0x5a4418, 0x7c6024),
               'spiritbind': (0x0c2826, 0x143e3a, 0x1e5a54)}
SIGIL_SIGN = {'bulwark': (0x586f8a, 0x8fb4dc, 0xe0f0ff), 'shade': (0x7347a6, 0xb07af0, 0xecd9ff),
              'vanguard': (0x9a2e2a, 0xe8504a, 0xffc0b0), 'sanctuary': (0xc8901a, 0xffd04a, 0xfff6c4),
              'spiritbind': (0x1c9a90, 0x4fe8d8, 0xd0fff6)}
IRON = (0x3e434c, 0x666c77, 0x9aa1ae)


def sigil(calling):
    """An iron seal, the calling's sign cut into its dark field and lit."""
    cells = [['.'] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            lit = (x + y - 15) / 15.0           # -1 top left .. 1 bottom right
            if r <= 5.0:
                cells[y][x] = '3' if lit < -0.25 else '2' if lit < 0.35 else '1'
            elif r <= 6.4:
                cells[y][x] = 'e' if lit < -0.45 else 'd' if lit < -0.1 else 'c' if lit < 0.3 else 'b'
            elif r <= 7.4:
                cells[y][x] = 'A'
    for dy, row in enumerate(EMBLEM[calling]):
        for dx, ch in enumerate(row):
            if ch != '.':
                cells[4 + dy][4 + dx] = ch
    pal = {'M': tones(SIGIL_FIELD[calling]), 'S': tones(IRON), 'T': tones(SIGIL_SIGN[calling])}
    return paint(cells, pal)


def tally():
    """A slate tag off the Counting Hall's wall: four strokes and the one across."""
    cells = grid([
        D, D,
        '....00000000....',
        '...0344443320...',
        '..034k44433220..',
        '..034443333220..',
        '..03s3s3s3s220..',
        '..03s3s3ss3220..',
        '..03s3ss3s3220..',
        '..03ss3s3s3210..',
        '..033333322210..',
        '...0222221110...',
        '....00000000....',
        D, D, D])
    return paint(cells, {'M': tones((0x3a3d46, 0x5a5e6a, 0x858a96)), 'T': tones((0xb8b4a6, 0xe6e2d4, 0xffffff))})


SHARD = {1: ((0x4b4f57, 0x7a7f89, 0xb4bac4), (0xc87a1a, 0xffb44a, 0xfff0c4)),
         2: ((0x4f9cc8, 0x8fd4f4, 0xdff6ff), (0x8fd4f4, 0xdff6ff, 0xffffff)),
         3: ((0x7a1c14, 0xd0481e, 0xff9a4a), (0xf08a2c, 0xffd08a, 0xffffff))}


def shard(rung):
    """A splinter of a floor's Core: prison iron with tallow in it, ice, a live coal."""
    cells = grid([
        D,
        '.......00.......',
        '......0540......',
        '......05430.....',
        '.....054320.....',
        '.....05t3200....',
        '....054s3210....',
        '....05433210....',
        '...054332210....',
        '...05432s10.....',
        '....0432210.....',
        '....043210......',
        '.....03210......',
        '.....0210.......',
        '......00........',
        D])
    body, spark = SHARD[rung]
    return paint(cells, {'M': tones(body), 'T': tones(spark)})


# ----------------------------------------------------------------------------------------------- writing
def everything():
    """[(name, material, code, image, leather)] of every picture."""
    rows = []
    for c, calling in enumerate(CALLINGS):
        for rung in (1, 2, 3):
            images = armour(calling, rung)
            for p, piece in enumerate(PIECES):
                rows.append(('%s_%s_%d' % (calling, piece, rung), '%s_%s' % (ARMOUR[calling], piece),
                             BASE + c * 12 + (rung - 1) * 4 + p, images[piece], ARMOUR[calling] == 'leather'))
    for c, calling in enumerate(CALLINGS):
        rows.append(('sigil_%s' % calling, TOKEN, BASE + 80 + c, sigil(calling), False))
    rows.append(('tally', TOKEN, BASE + 85, tally(), False))
    for rung in (1, 2, 3):
        rows.append(('shard_%d' % rung, TOKEN, BASE + 85 + rung, shard(rung), False))
    return rows


def main(preview=None):
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEX, exist_ok=True)
    rows = everything()
    assert len({(m, code) for _n, m, code, _i, _l in rows}) == len(rows)
    Image.new('RGBA', (16, 16), (0, 0, 0, 0)).save(os.path.join(TEX, 'blank.png'), optimize=True)
    for name, _material, _code, image, leather in rows:
        image.save(os.path.join(TEX, name + '.png'), optimize=True)
        textures = {'layer0': NS + 'blank', 'layer1': NS + name} if leather else {'layer0': NS + name}
        with open(os.path.join(MODELS, name + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'parent': 'minecraft:item/generated', 'textures': textures}, f, indent=2)
            f.write('\n')
    icons_path = os.path.join(HERE, 'gui_icons.json')
    with open(icons_path, encoding='utf-8') as f:
        icons = json.load(f)
    ours = {code for _n, _m, code, _i, _l in rows}
    for material in {m for _n, m, _c, _i, _l in rows}:
        icons[material] = [row for row in icons.get(material, []) if row[0] not in ours]
    for name, material, code, _image, _leather in rows:
        icons[material].append([code, NS + name])
    for material in {m for _n, m, _c, _i, _l in rows}:
        icons[material] = sorted(icons[material])
    with open(icons_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(icons, f, indent=2, sort_keys=True)
        f.write('\n')
    if preview:
        k, cell = 6, 20
        sheet = Image.new('RGBA', (12 * cell * k, 7 * cell * k), (44, 42, 55, 255))
        slot = Image.new('RGBA', (18 * k, 18 * k), (139, 139, 139, 255))
        for i, (name, _m, _c, image, _l) in enumerate(rows):
            if i < 60:
                col, row = (i % 12), i // 12
            else:
                col, row = (i - 60), 5.5
            x, y = int(col * cell * k + k), int(row * cell * k + k)
            sheet.alpha_composite(slot, (x, y))
            sheet.alpha_composite(image.resize((16 * k, 16 * k), Image.NEAREST), (x + k, y + k))
        sheet.save(preview)
    print('wrote %d pictures on %d materials, codes %d to %d' % (
        len(rows), len({m for _n, m, _c, _i, _l in rows}), min(ours), max(ours)))


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else None)
