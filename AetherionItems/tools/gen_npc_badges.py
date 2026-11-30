#!/usr/bin/env python3
"""NPC badges: the name capsule right over every NPC's head, its quest coins and the role emblems
(de.aetherion.quests.talk.NpcBadge builds the strings).

Usage: python gen_npc_badges.py [preview_dir]

Font ``aetherion:npc`` (code points mirrored in NpcBadge.java):

  U+EC00         space, advance -1 (joins the capsule pieces)
  U+EC01         space, advance 2 (emblem -> name)
  U+EC10..EC12   quest coins: offer "!", hand-in "?", in progress "?"
  U+EC40 + i     role emblems: the vanilla icon of what the NPC holds (EMBLEMS order), 8 px
  U+ED00..ED08   capsule: left cap, right cap, then fills of 1, 2, 4, 8, 16, 32, 64 px

The capsule is drawn in greys only. Text colour multiplies a glyph, so the display's colour (the NPC's accent)
tints it: one set of pieces serves every NPC, the rim in the accent, the body a dark glass of the same hue.
Art is 2 texels per GUI px like the HUD and the rank badges. On a one-line TextDisplay the capsule (13 px,
ascent 10) runs from the box bottom to 2 px over the line, centred on the capital letters (3..10 px); the coins
(11 px, ascent 9) share that centre, the emblems (8 px, ascent 7) sit on the letters' box.

Emblems point at vanilla textures (``minecraft:item/...``): nothing is copied into the pack, and the icon is the
one players know from the NPC's hand. Leather pieces are grey in vanilla (tinted at runtime): NpcBadge colours
those glyphs leather brown.

Writes into AetherionItems/resourcepack:
  assets/aetherion/font/npc.json
  assets/aetherion/textures/font/npc/*.png
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from px_art import ASH, EMERALD, GOLD, mix  # noqa: E402

PACK = os.path.join(HERE, '..', 'resourcepack')
TEX = ('assets', 'aetherion', 'textures', 'font', 'npc')
REF = 'aetherion:font/npc/'

S = 2                 # texels per GUI px
H = 26                # capsule texture height (13 px)
CAP = 14              # cap width in texels (7 px)
R = 13.0              # cap radius in texels
CAPSULE_ASCENT = 10
COIN = 22             # coin texture size (11 px)
COIN_ASCENT = 9

NEG = 0xEC00
GAP = 0xEC01
COINS = 0xEC10
EMBLEM_BASE = 0xEC40
CAPSULE = 0xED00
FILLS = (1, 2, 4, 8, 16, 32, 64)

# Material name (as NpcBadge.EMBLEMS lists it) -> vanilla texture. Order = code point order; append only.
EMBLEMS = [
    ('IRON_SWORD', 'minecraft:item/iron_sword'),
    ('IRON_PICKAXE', 'minecraft:item/iron_pickaxe'),
    ('IRON_AXE', 'minecraft:item/iron_axe'),
    ('IRON_HOE', 'minecraft:item/iron_hoe'),
    ('IRON_CHESTPLATE', 'minecraft:item/iron_chestplate'),
    ('IRON_NUGGET', 'minecraft:item/iron_nugget'),
    ('IRON_DOOR', 'minecraft:item/iron_door'),
    ('GOLDEN_SWORD', 'minecraft:item/golden_sword'),
    ('GOLDEN_AXE', 'minecraft:item/golden_axe'),
    ('GOLD_NUGGET', 'minecraft:item/gold_nugget'),
    ('MACE', 'minecraft:item/mace'),
    ('BOW', 'minecraft:item/bow'),
    ('FISHING_ROD', 'minecraft:item/fishing_rod'),
    ('SHEARS', 'minecraft:item/shears'),
    ('BRUSH', 'minecraft:item/brush'),
    ('FLINT_AND_STEEL', 'minecraft:item/flint_and_steel'),
    ('SPYGLASS', 'minecraft:item/spyglass'),
    ('CLOCK', 'minecraft:item/clock_00'),
    ('LANTERN', 'minecraft:item/lantern'),
    ('CANDLE', 'minecraft:item/candle'),
    ('BELL', 'minecraft:item/bell'),
    ('CHAIN', 'minecraft:item/chain'),
    ('LEAD', 'minecraft:item/lead'),
    ('BOOK', 'minecraft:item/book'),
    ('WRITABLE_BOOK', 'minecraft:item/writable_book'),
    ('WRITTEN_BOOK', 'minecraft:item/written_book'),
    ('PAPER', 'minecraft:item/paper'),
    ('MAP', 'minecraft:item/map'),
    ('FILLED_MAP', 'minecraft:item/filled_map'),
    ('PAINTING', 'minecraft:item/painting'),
    ('GOAT_HORN', 'minecraft:item/goat_horn'),
    ('STICK', 'minecraft:item/stick'),
    ('BONE', 'minecraft:item/bone'),
    ('BONE_MEAL', 'minecraft:item/bone_meal'),
    ('INK_SAC', 'minecraft:item/ink_sac'),
    ('HONEYCOMB', 'minecraft:item/honeycomb'),
    ('SNOWBALL', 'minecraft:item/snowball'),
    ('EGG', 'minecraft:item/egg'),
    ('ENDER_PEARL', 'minecraft:item/ender_pearl'),
    ('EXPERIENCE_BOTTLE', 'minecraft:item/experience_bottle'),
    ('GLASS_BOTTLE', 'minecraft:item/glass_bottle'),
    ('POTION', 'minecraft:item/potion'),
    ('EMERALD', 'minecraft:item/emerald'),
    ('AMETHYST_SHARD', 'minecraft:item/amethyst_shard'),
    ('AMETHYST_CLUSTER', 'minecraft:block/amethyst_cluster'),
    ('RAW_IRON', 'minecraft:item/raw_iron'),
    ('COAL', 'minecraft:item/coal'),
    ('NAUTILUS_SHELL', 'minecraft:item/nautilus_shell'),
    ('COD', 'minecraft:item/cod'),
    ('KELP', 'minecraft:item/kelp'),
    ('OAK_BOAT', 'minecraft:item/oak_boat'),
    ('BREAD', 'minecraft:item/bread'),
    ('APPLE', 'minecraft:item/apple'),
    ('CARROT', 'minecraft:item/carrot'),
    ('WHEAT', 'minecraft:item/wheat'),
    ('COOKED_CHICKEN', 'minecraft:item/cooked_chicken'),
    ('RED_MUSHROOM', 'minecraft:block/red_mushroom'),
    ('OAK_SAPLING', 'minecraft:block/oak_sapling'),
    ('SPRUCE_SAPLING', 'minecraft:block/spruce_sapling'),
    ('OAK_LOG', 'minecraft:block/oak_log_top'),
    ('SPRUCE_LOG', 'minecraft:block/spruce_log_top'),
    ('COBBLESTONE', 'minecraft:block/cobblestone'),
    ('GRAVEL', 'minecraft:block/gravel'),
    ('ANVIL', 'minecraft:item/iron_ingot'),        # the anvil has no flat icon
    ('LEATHER_BOOTS', 'minecraft:item/leather_boots'),
    ('LEATHER_LEGGINGS', 'minecraft:item/leather_leggings'),
    ('LEATHER_CHESTPLATE', 'minecraft:item/leather_chestplate'),
]


def grey(v, a=255):
    v = max(0, min(255, int(round(v))))
    return (v, v, v, a)


# ----------------------------------------------------------------------------- capsule

def body_grey(y):
    """Dark glass, a touch lighter at the top: texel row y of the body (3..22)."""
    t = (y - 3) / (H - 7)
    return 62 - 22 * max(0.0, min(1.0, t))


def capsule_texel(d, y):
    """Colour of a capsule texel at distance d from the centre line / cap centre (texel units), row y."""
    upper = y + 0.5 < H / 2
    if d > R:
        return None
    if d > R - 2.0:
        return grey(255 if upper else 178)          # the rim (1 px, so it holds up at a distance): lit from above
    if d > R - 3.0:
        return grey(128) if upper else grey(30)     # inner sheen at the top, inner shade at the bottom
    return grey(body_grey(y))


def capsule_piece(kind, width=0):
    """kind 'l' / 'r' cap (CAP texels) or 'f' fill of ``width`` texels."""
    w = CAP if kind in ('l', 'r') else width
    im = Image.new('RGBA', (w, H), (0, 0, 0, 0))
    cy = H / 2.0
    for x in range(w):
        for y in range(H):
            py = y + 0.5
            if kind == 'f':
                d = abs(py - cy)
            else:
                px = x + 0.5 if kind == 'l' else w - (x + 0.5)
                cx = R
                d = math.hypot(px - cx, py - cy) if px < cx else abs(py - cy)
            c = capsule_texel(d, y)
            if c is not None:
                im.putpixel((x, y), c)
    return im


# ----------------------------------------------------------------------------- coins

BANG = ["##", "##", "##", "##", "##", "..", "##"]
ASK = [".###.", "##.##", "...##", "..##.", "..#..", ".....", "..#.."]


def coin(r, rows):
    """A coin in ramp ``r`` with a glyph engraved in its middle (glyph px = 2 texels)."""
    im = Image.new('RGBA', (COIN, COIN), (0, 0, 0, 0))
    c = COIN / 2.0
    rad = COIN / 2.0
    for x in range(COIN):
        for y in range(COIN):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            d = math.hypot(dx, dy)
            if d > rad:
                continue
            if d > rad - 1.2:
                col = r[0]
            elif d > rad - 2.4:
                # bevel: bright toward the top left, dark toward the bottom right
                t = (-(dx + dy) / (rad * 1.4) + 1) / 2
                col = mix(r[2], r[5], max(0.0, min(1.0, t)))
            else:
                t = (dy + dx * 0.4) / rad          # -1 top .. 1 bottom
                col = mix(r[4], r[3], max(0.0, min(1.0, (t + 1) / 2 * 1.2)))
                if t > 0.55:
                    col = mix(col, r[2], 0.5)
            im.putpixel((x, y), tuple(col) + (255,))
    gw = len(rows[0]) * S
    gh = len(rows) * S
    ox = (COIN - gw) // 2
    oy = (COIN - gh) // 2
    ink = mix(r[0], r[1], 0.35)
    lift = r[5]
    for gy, row in enumerate(rows):
        for gx, ch in enumerate(row):
            if ch != '#':
                continue
            for sy in range(S):
                for sx in range(S):
                    x, y = ox + gx * S + sx, oy + gy * S + sy
                    # a lit edge under the engraving
                    if y + 1 < COIN and im.getpixel((x, y + 1))[3] and rows_at(rows, gx, gy, sx, sy):
                        im.putpixel((x, y + 1), tuple(lift) + (255,))
    for gy, row in enumerate(rows):
        for gx, ch in enumerate(row):
            if ch != '#':
                continue
            for sy in range(S):
                for sx in range(S):
                    im.putpixel((ox + gx * S + sx, oy + gy * S + sy), tuple(ink) + (255,))
    return im


def rows_at(rows, gx, gy, sx, sy):
    """True when the texel below (gx, gy, sx, sy) is outside the glyph (only then it gets the lit edge)."""
    if sy < S - 1:
        return False
    below = gy + 1
    return below >= len(rows) or rows[below][gx] != '#'


# ----------------------------------------------------------------------------- font

def main(preview=None):
    tex = os.path.join(PACK, *TEX)
    os.makedirs(tex, exist_ok=True)
    for old in os.listdir(tex):
        if old.endswith('.png'):
            os.remove(os.path.join(tex, old))
    providers = [{'type': 'space', 'advances': {chr(NEG): -1, chr(GAP): 2}}]
    pieces = {}

    def add(name, im, code, ascent, height):
        im.save(os.path.join(tex, name + '.png'))
        providers.append({'type': 'bitmap', 'file': REF + name + '.png', 'ascent': ascent, 'height': height,
                          'chars': [chr(code)]})
        pieces[name] = im

    add('cap_left', capsule_piece('l'), CAPSULE, CAPSULE_ASCENT, H // S)
    add('cap_right', capsule_piece('r'), CAPSULE + 1, CAPSULE_ASCENT, H // S)
    for i, px in enumerate(FILLS):
        add('fill_%d' % px, capsule_piece('f', px * S), CAPSULE + 2 + i, CAPSULE_ASCENT, H // S)
    add('coin_offer', coin(GOLD, BANG), COINS, COIN_ASCENT, COIN // S)
    add('coin_ready', coin(EMERALD, ASK), COINS + 1, COIN_ASCENT, COIN // S)
    add('coin_pending', coin(ASH, ASK), COINS + 2, COIN_ASCENT, COIN // S)
    for i, (_material, texture) in enumerate(EMBLEMS):
        providers.append({'type': 'bitmap', 'file': texture + '.png', 'ascent': 7, 'height': 8,
                          'chars': [chr(EMBLEM_BASE + i)]})
    font = os.path.join(PACK, 'assets', 'aetherion', 'font', 'npc.json')
    with open(font, 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'providers': providers}, f, indent=1)
    print('npc badges: %d capsule pieces, 3 coins, %d emblems' % (2 + len(FILLS), len(EMBLEMS)))
    if preview:
        write_preview(pieces, preview)


# ----------------------------------------------------------------------------- preview

def tint(im, rgb):
    out = im.copy()
    px = out.load()
    for x in range(out.width):
        for y in range(out.height):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (r * rgb[0] // 255, g * rgb[1] // 255, b * rgb[2] // 255, a)
    return out


def capsule_image(pieces, width_px, rgb):
    """The capsule for a badge ``width_px`` wide, as NpcBadge composes it."""
    w = width_px * S
    im = Image.new('RGBA', (w, H), (0, 0, 0, 0))
    im.alpha_composite(pieces['cap_left'], (0, 0))
    x = CAP
    rest = width_px - 2 * CAP // S
    for px in reversed(FILLS):
        while rest >= px:
            im.alpha_composite(pieces['fill_%d' % px], (x, 0))
            x += px * S
            rest -= px
    im.alpha_composite(pieces['cap_right'], (x, 0))
    return tint(im, rgb)


def write_preview(pieces, out_dir):
    """Mock-up at 2 texels per px (badge scale ~0.7 at 3 blocks), names in a stand-in font."""
    accents = [('Egon', (0x6F, 0xE3, 0x8A), 'offer'), ('Miss Ledger', (0xE0, 0x8C, 0xF2), 'ready'),
               ('Vex', (0xF0, 0x70, 0x70), None), ('Harbourmaster Quill', (0x3B, 0xBA, 0xC3), 'pending'),
               ('Tolly', (0x64, 0xD8, 0xEA), 'offer'), ('Burr', (0xF2, 0xB4, 0x4A), None),
               ('Grett', (0xC0, 0xC4, 0xD0), None), ('Wren', (0xF3, 0xDD, 0x70), 'ready')]
    rows = []
    for name, rgb, mark in accents:
        name_w = int(len(name) * 5.6)
        width_px = max(14, 8 + 9 + 2 + name_w)
        cap = capsule_image(pieces, width_px, rgb)
        rows.append((name, rgb, mark, cap, width_px))
    W = 420
    Ht = 34 * len(rows) + 200
    sheet = Image.new('RGBA', (W, Ht), (120, 150, 190, 255))
    d = ImageDraw.Draw(sheet)
    for y in range(Ht):
        c = mix((92, 132, 186), (170, 196, 222), y / Ht)
        d.line([(0, y), (W, y)], fill=tuple(c) + (255,))
    y = 10
    for name, rgb, mark, cap, width_px in rows:
        x = 60
        sheet.alpha_composite(cap, (x, y))
        # emblem stand-in: a small item-ish square
        d.rectangle([x + 8, y + 5, x + 8 + 15, y + 5 + 15], fill=(200, 200, 210, 255), outline=(60, 60, 70, 255))
        name_rgb = mix(rgb, (255, 255, 255), 0.62)
        d.text((x + 8 + 16 + 4, y + 7), name, fill=tuple(name_rgb) + (255,))
        if mark:
            coin_im = pieces['coin_' + mark]
            sheet.alpha_composite(coin_im, (x - COIN + 6, y + 2))
        y += 34
    # a talk field growing out of the third badge
    name, rgb, mark, cap, width_px = rows[1]
    fx, fw, fh = 30, 340, 120
    fy = y + 40
    d.rectangle([fx + 4, fy + 4, fx + fw + 4, fy + fh + 4], fill=(0, 0, 0, 70))
    d.rectangle([fx, fy, fx + fw, fy + fh], fill=tuple(mix(rgb, (0, 0, 0), 0.25)) + (230,))
    d.rectangle([fx + 2, fy + 2, fx + fw - 2, fy + fh - 2], fill=(16, 16, 24, 236))
    d.line([(fx + 2, fy + 3), (fx + fw - 2, fy + 3)], fill=tuple(mix(rgb, (16, 16, 24), 0.55)) + (255,))
    for i, line in enumerate(["Welcome to Anker Harbour, traveller.", "The ferry put you down right on time.",
                              "Come, the clerk has your papers."]):
        d.text((fx + 14, fy + 14 + i * 20), line, fill=(242, 242, 247, 255))
    d.text((fx + fw - 18, fy + fh - 40), "v", fill=tuple(rgb) + (255,))
    bx = fx + fw // 2 - cap.width // 2
    by = fy + fh - H // 2
    sheet.alpha_composite(cap, (bx, by))
    d.rectangle([bx + 8, by + 5, bx + 8 + 15, by + 5 + 15], fill=(200, 200, 210, 255), outline=(60, 60, 70, 255))
    d.text((bx + 8 + 16 + 4, by + 7), name, fill=tuple(mix(rgb, (255, 255, 255), 0.62)) + (255,))
    sheet = sheet.resize((W * 2, Ht * 2), Image.NEAREST)
    os.makedirs(out_dir, exist_ok=True)
    path = os.path.join(out_dir, 'npc_badges_preview.png')
    sheet.save(path)
    print('preview:', path)


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else None)
