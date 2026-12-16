"""The wall map of the main world (Robb 2026-12-06: "wir brauchen eine art coole world map. wie hypixel skyblock.
welche an die wand, neben dem casino soll").

It is drawn from the real world: a top-down table of the highest block of every column (a json head with x0, x1,
z0, z1 and the palette, then a uint16 palette index and an int16 height per column, row by row; written by
AetherionHub/tools/mainisle/worldtable.py from a world folder, the main island's roads stamped in). This tool
turns that table into a painted sheet: parchment, the land in a few quiet colours with a little relief, a dark
coast line, the roads, the places' names (the main island's districts as the place plate names them, the four
isles and the Veil Quay), a compass rose, the title, and a pin where the map hangs.

    python gen_world_map.py <map_mmor.bin.gz> [pin_x pin_z]

writes resourcepack/assets/aetherion/textures/item/world/world_map.png: 1024 x 1024, all of it the sheet (the
model `world_map` of gen_world_props.py shows it on a square board). Since the main island was rebuilt
(2026-12-16) the board hangs in Lullvane on the wall of Ledger's Court (the generator's note `wallmap`, 7 x 7
blocks), which is where the pin points. Needs Pillow. Run it again after the world changed (the Foraging Isle is
next); the picture is checked in.
"""
import array
import gzip
import json
import math
import os
import random
import struct
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion', 'textures', 'item', 'world', 'world_map.png')

SIZE = 1024                    # the texture
SHEET_W, SHEET_H = 1024, 1024  # the sheet: the whole texture, square (it hangs on Vince's 7 x 7 lantern wall)
MARGIN = 46                    # parchment round the land

PARCH = (226, 208, 166)
INK = (70, 46, 26)
SEA = (150, 178, 186)
LAND = (150, 172, 104)
WOOD = (96, 132, 74)
ROCK = (160, 152, 140)
SNOW = (232, 230, 220)
SAND = (212, 192, 132)
ROAD = (198, 182, 150)
ROOF = (128, 70, 52)
CROP = (206, 176, 82)
EARTH = (150, 112, 78)
BLOOM = (214, 164, 170)

TIMBER = (112, 96, 72)
TRACK = (214, 198, 160)

# first match wins
KINDS = [
    (('road',), ROAD),
    (('footpath',), TRACK),
    (('water', 'kelp', 'seagrass', 'lily_pad', 'ice'), SEA),
    (('cherry', 'pink', 'azalea_leaves_flower', 'flowering'), BLOOM),
    (('leaves', 'moss', 'vine', 'fern', 'azalea', 'bush', 'bamboo'), WOOD),
    (('grass_block', 'short_grass', 'tall_grass'), LAND),
    (('wheat', 'hay', 'carrot', 'potato', 'beetroot', 'pumpkin', 'melon', 'yellow', 'honey'), CROP),
    (('farmland', 'coarse_dirt', 'rooted_dirt', 'dirt_path', 'podzol', 'mud', 'brown', 'packed', 'granite'), EARTH),
    # trunks and dead trees are no roofs
    (('_log', '_wood', 'mushroom_stem'), TIMBER),
    (('gravel', 'path', 'light_gray', 'cobble', 'stone_brick', 'polished'), ROAD),
    (('planks', 'stairs', 'slab', 'trapdoor', 'fence', 'brick', 'blackstone', 'deepslate_tile', 'roof', 'red_',
      'terracotta', 'spruce', 'dark_oak', 'oak', 'acacia', 'mangrove', 'wool', 'carpet', 'banner', 'copper', 'nether'), ROOF),
    (('snow', 'calcite', 'quartz', 'diorite', 'white', 'bone'), SNOW),
    (('sand',), SAND),
    (('stone', 'andesite', 'tuff', 'deepslate', 'basalt', 'ore', 'gray'), ROCK),
    (('grass', 'green', 'lime', 'flower', 'dandelion', 'poppy', 'tulip', 'daisy', 'allium', 'bluet', 'petals', 'clover'), LAND),
]

PLACES = [
    # name, x, z, size, dx, dy (label offset in px), a dot on the spot
    ('Lullvane', 14, -158, 24, 0, 62, False),
    ('Anker Bay', 36, -390, 15, 0, 0, False),
    ('Whisperwood', -262, -372, 15, 0, 0, False),
    ('Mount Skyreach', -262, -104, 15, 0, -34, False),
    ('Clucksworth', -206, 122, 15, -18, 30, True),
    ('Southridge', 30, 100, 15, 0, -18, True),
    ('The Colosseum', 89, 196, 13, -62, 22, True),
    ('The Borderlands', 244, 120, 16, 0, 0, False),
    ("King's Causeway", 520, 321, 12, -74, 22, False),
    ('Eastwood', 262, -230, 15, 0, 0, False),
    ('Mirror Mere', 236, -100, 12, 52, 14, False),
    ('Bloomfield', 200, -356, 13, 44, -16, True),
    ('Mining Isle', 48, 560, 17, 0, 96, False),
    ('Farming Isle', -304, 600, 17, 0, 104, False),
    ('Fishing Isle', -392, -880, 17, 0, 100, False),
    ('Foraging Isle', 790, -250, 17, 0, 150, False),
    ('Veil Quay', 608, 322, 13, 30, 24, False),
]


def font(size, bold=True):
    for path in ('/usr/share/fonts/truetype/freefont/FreeSerifBold.ttf' if bold else '/usr/share/fonts/truetype/freefont/FreeSerif.ttf',
                 '/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf', '/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf'):
        if os.path.isfile(path):
            return ImageFont.truetype(path, size)
    return ImageFont.load_default()


def read(path):
    raw = gzip.open(path, 'rb').read()
    n = struct.unpack_from('<I', raw, 0)[0]
    head = json.loads(raw[4:4 + n].decode())
    w = head['x1'] - head['x0'] + 1
    h = head['z1'] - head['z0'] + 1
    idx = array.array('H')
    idx.frombytes(raw[4 + n:4 + n + 2 * w * h])
    ys = array.array('h')
    ys.frombytes(raw[4 + n + 2 * w * h:4 + n + 4 * w * h])
    if sys.byteorder != 'little':
        idx.byteswap()
        ys.byteswap()
    return head, w, h, idx, ys


def kind(name):
    for keys, colour in KINDS:
        for k in keys:
            if k in name:
                return colour
    return LAND


def label(draw, text, x, y, size, fill=INK, halo=PARCH, anchor='mm', spread=0):
    f = font(size)
    if spread:
        text = (' ' * spread).join(text)
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            if dx or dy:
                draw.text((x + dx, y + dy), text, font=f, fill=halo, anchor=anchor)
    draw.text((x, y), text, font=f, fill=fill, anchor=anchor)


def rose(draw, cx, cy, r):
    for k in range(8):
        a = k * math.pi / 4
        long = r if k % 2 == 0 else r * 0.55
        tip = (cx + math.sin(a) * long, cy - math.cos(a) * long)
        left = (cx + math.sin(a - 0.5) * r * 0.22, cy - math.cos(a - 0.5) * r * 0.22)
        right = (cx + math.sin(a + 0.5) * r * 0.22, cy - math.cos(a + 0.5) * r * 0.22)
        draw.polygon([tip, left, (cx, cy)], fill=INK)
        draw.polygon([tip, right, (cx, cy)], fill=(196, 150, 70), outline=INK)
    draw.ellipse([cx - r * 0.14, cy - r * 0.14, cx + r * 0.14, cy + r * 0.14], fill=PARCH, outline=INK)
    label(draw, 'N', cx, cy - r - 12, 20)


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    head, w, h, idx, ys = read(sys.argv[1])
    pin = (float(sys.argv[2]), float(sys.argv[3])) if len(sys.argv) >= 4 else (23.0, -124.0)
    pal = head['palette']
    colours = [kind(n) for n in pal]
    empty = [n == '' for n in pal]
    sea = [c == SEA for c in colours]

    # 1. one pixel a block: the colour of its kind with a little relief, and what is land at all
    flat = Image.new('RGB', (w, h), PARCH)
    mask = Image.new('L', (w, h), 0)
    water = Image.new('L', (w, h), 0)
    fp, mp, wp = flat.load(), mask.load(), water.load()
    for z in range(h):
        row = z * w
        for x in range(w):
            i = idx[row + x]
            if empty[i]:
                continue
            mp[x, z] = 255
            c = colours[i]
            if sea[i]:
                wp[x, z] = 255
                fp[x, z] = c
                continue
            # light from the north-west: a column higher than its neighbour there is lit, a lower one shaded
            d = 0
            if x > 0 and z > 0 and not empty[idx[row - w + x - 1]]:
                d = ys[row + x] - ys[row - w + x - 1]
            f = 1.0 + max(-0.22, min(0.18, d * 0.05))
            fp[x, z] = (min(255, int(c[0] * f)), min(255, int(c[1] * f)), min(255, int(c[2] * f)))

    # 2. to the sheet's size (the whole table fits inside the margins), softened like paint
    scale = min((SHEET_W - 2 * MARGIN) / w, (SHEET_H - 2 * MARGIN - 40) / h)
    tw, th = int(round(w * scale)), int(round(h * scale))
    ox, oy = (SHEET_W - tw) // 2, MARGIN + 44 + (SHEET_H - 2 * MARGIN - 44 - th) // 2
    land = flat.resize((tw, th), Image.LANCZOS).filter(ImageFilter.MedianFilter(3))
    m = mask.resize((tw, th), Image.LANCZOS)
    wm = water.resize((tw, th), Image.LANCZOS)

    def at(x, z):
        return ox + (x - head['x0']) * scale, oy + (z - head['z0']) * scale

    # 3. the parchment: warm, a little cloudy, darker towards the edge
    rng = random.Random(1206)
    sheet = Image.new('RGB', (SHEET_W, SHEET_H), PARCH)
    cloud = Image.new('L', (SHEET_W // 16 + 2, SHEET_H // 16 + 2))
    cloud.putdata([rng.randint(96, 160) for _ in range(cloud.size[0] * cloud.size[1])])
    cloud = cloud.resize((SHEET_W, SHEET_H), Image.BICUBIC)
    sheet = Image.composite(Image.new('RGB', sheet.size, (236, 220, 180)), Image.new('RGB', sheet.size, (212, 190, 146)), cloud)
    vig = Image.new('L', (SHEET_W, SHEET_H), 0)
    vd = ImageDraw.Draw(vig)
    for k in range(40):
        vd.rectangle([k, k, SHEET_W - 1 - k, SHEET_H - 1 - k], outline=int(120 * (1 - k / 40.0) ** 2))
    sheet = Image.composite(Image.new('RGB', sheet.size, (150, 116, 72)), sheet, vig)

    # 4. the sea round the land as a pale wash that fades out, then the land, then the coast in ink
    grow = m.filter(ImageFilter.GaussianBlur(14)).point(lambda v: min(255, int(v * 1.6)))
    wash = Image.new('L', (SHEET_W, SHEET_H), 0)
    wash.paste(grow, (ox, oy))
    sheet = Image.composite(Image.new('RGB', sheet.size, (188, 196, 178)), sheet, wash.point(lambda v: int(v * 0.55)))
    full = Image.new('L', (SHEET_W, SHEET_H), 0)
    full.paste(m, (ox, oy))
    paint = Image.new('RGB', (SHEET_W, SHEET_H), PARCH)
    paint.paste(land, (ox, oy))
    # the colours sit on the parchment like wash, not like print
    paint = Image.blend(paint, sheet, 0.16)
    sheet = Image.composite(paint, sheet, full)
    solid = full.point(lambda v: 255 if v > 110 else 0)
    edge = ImageChops.subtract(solid.filter(ImageFilter.MaxFilter(3)), solid.filter(ImageFilter.MinFilter(3)))
    sheet = Image.composite(Image.new('RGB', sheet.size, INK), sheet, edge.filter(ImageFilter.GaussianBlur(0.6)))
    # inland water gets a thin ink shore too
    wfull = Image.new('L', (SHEET_W, SHEET_H), 0)
    wfull.paste(wm, (ox, oy))
    wsolid = wfull.point(lambda v: 255 if v > 128 else 0)
    wedge = ImageChops.subtract(wsolid.filter(ImageFilter.MaxFilter(3)), wsolid)
    sheet = Image.composite(Image.new('RGB', sheet.size, (60, 84, 96)), sheet, wedge.point(lambda v: int(v * 0.6)))

    draw = ImageDraw.Draw(sheet)
    # 5. a double rule round the sheet, the title in a band, the rose
    for inset, width in ((14, 3), (22, 1)):
        draw.rectangle([inset, inset, SHEET_W - 1 - inset, SHEET_H - 1 - inset], outline=INK, width=width)
    label(draw, 'LULLVANE', SHEET_W // 2, 58, 44, spread=1)
    draw.line([SHEET_W // 2 - 190, 86, SHEET_W // 2 + 190, 86], fill=INK, width=2)
    draw.polygon([(SHEET_W // 2, 80), (SHEET_W // 2 + 7, 86), (SHEET_W // 2, 92), (SHEET_W // 2 - 7, 86)], fill=(196, 150, 70),
                 outline=INK)
    rose(draw, SHEET_W - 104, SHEET_H - 150, 46)

    # 6. the names
    for name, x, z, size, dx, dy, dot in PLACES:
        px, py = at(x, z)
        if dot:
            draw.ellipse([px - 3, py - 3, px + 3, py + 3], fill=INK)
        label(draw, name, px + dx, py + dy, size + 6)

    # a painted sheet needs no more than a couple of hundred colours (a smaller file); the pin's red comes after
    sheet = sheet.quantize(colors=240, method=Image.MEDIANCUT, dither=Image.NONE).convert('RGB')
    draw = ImageDraw.Draw(sheet)

    # 7. where the map hangs: a red pin and its words
    px, py = at(*pin)
    draw.polygon([(px, py), (px - 8, py - 20), (px + 8, py - 20)], fill=(170, 34, 30), outline=INK)
    draw.ellipse([px - 10, py - 34, px + 10, py - 14], fill=(196, 44, 38), outline=INK, width=2)
    draw.ellipse([px - 3, py - 27, px + 3, py - 21], fill=PARCH)
    label(draw, 'You are here', px + 60, py - 22, 16, fill=(140, 28, 24))

    out = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    out.paste(sheet, (0, 0))
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    out.save(OUT, optimize=True)
    print('wrote %s: sheet %d x %d, %.3f px a block, land at %d,%d size %d x %d' % (os.path.normpath(OUT), SHEET_W, SHEET_H,
                                                                               scale, ox, oy, tw, th))


if __name__ == '__main__':
    main()
