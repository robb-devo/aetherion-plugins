#!/usr/bin/env python3
"""Our own doors (2026-12-19, Robb: "eigene Türen ... die wie normale Türen funktionieren, aber smooth sich öffnen").

    python door_props.py

Four designs, each the look of one vanilla wooden door type, so every such door on the network wears it without a
block being changed:

    oak_door       -> cottage    oak boards, Z-brace, black iron straps, ring pull
    spruce_door    -> townhouse  spruce frame and panels, four-pane window, brass knob
    dark_oak_door  -> keep       dark oak, three iron bands with studs, barred peep hatch, ring knocker
    warped_door    -> harbour    teal Dutch door, birch trim, brass porthole, ledge

The door stays a vanilla door (click, redstone, villagers, hinge side, double-door pairing, its hitbox); only its
look changes. Writes, under AetherionItems/resourcepack/assets:

  minecraft/blockstates/<type>_door.json   the lower half wears the whole two-block leaf (block models may reach
                                           y 32), the upper half an empty model; half=upper on a LOWER block is
                                           what Core's DoorSwing sends a client while the leaf swings (invisible,
                                           same hitbox)
  aetherion/models/block/door/*.json       per design: left, left_open, right, right_open in the facing=east frame
                                           (the blockstate turns them like vanilla: east 0, south 90, west 180,
                                           north 270), and empty.json
  aetherion/models/item/door/*.json        per design the left and right leaf with its hinge axis at the model
                                           middle (8, y, 8): Core's DoorSwing shows one as an item display and
                                           glides it about that axis
and the leaves' CustomModelData rows on minecraft:turtle_scute (9760 on, see CODES) into gui_icons.json, under
item/door so gen_world_props.py keeps them. build_served_pack.py copies all three folders.

Leaf space: x 0..16 (the hinge at x 0), y 0..32, the leaf's body z 0..3, its show side to +z. The right leaf is the
left one mirrored (hinge at x 16), so a pair opens to both jambs and leaves the full two blocks to walk through.
Preview without a client: door_preview.py (needs the 1.21.1 client jar, like prop_preview.py).
"""
import json
import math
import os

V = 'minecraft:block/'
BRASS = 'aetherion:item/world/brass'


def _uv(frm, to, face):
    def span(a, b):
        base = math.floor(min(a, b) / 16.0) * 16.0
        lo, hi = a - base, b - base
        if hi > 16:
            lo, hi = 0.0, min(16.0, b - a)
        return round(lo, 3), round(hi, 3)
    x0, x1 = span(frm[0], to[0])
    y0, y1 = span(frm[1], to[1])
    z0, z1 = span(frm[2], to[2])
    return {
        'north': [16 - x1, 16 - y1, 16 - x0, 16 - y0], 'south': [x0, 16 - y1, x1, 16 - y0],
        'east': [16 - z1, 16 - y1, 16 - z0, 16 - y0], 'west': [z0, 16 - y1, z1, 16 - y0],
        'up': [x0, z0, x1, z1], 'down': [x0, 16 - z1, x1, 16 - z0],
    }[face]


def box(frm, to, tex, rot=None, uv=None):
    faces = {d: {'texture': tex, 'uv': list(uv) if uv else _uv(frm, to, d)}
             for d in ('north', 'south', 'east', 'west', 'up', 'down')}
    e = {'from': [round(v, 3) for v in frm], 'to': [round(v, 3) for v in to], 'faces': faces}
    if rot:
        e['rotation'] = rot
    return e


def boards(x_cuts, y0, y1, z0, z1, tex, relief=0.0):
    """Vertical boards side by side; every other board stands `relief` px proud, so the seams read."""
    out = []
    for i in range(len(x_cuts) - 1):
        a, b = x_cuts[i], x_cuts[i + 1]
        top = z1 + (relief if i % 2 else 0.0)
        for ya, yb in ((y0, min(y1, 16.0)), (max(y0, 16.0), y1)):
            if yb > ya:
                out.append(box([a, ya, z0], [b, yb, top], tex))
    return out


def ring(cx, cy, z, r, t, tex):
    """A small square-ish ring handle in the xy plane (four bars)."""
    return [box([cx - r, cy - r, z], [cx + r, cy - r + t, z + t], tex),
            box([cx - r, cy + r - t, z], [cx + r, cy + r, z + t], tex),
            box([cx - r, cy - r + t, z], [cx - r + t, cy + r - t, z + t], tex),
            box([cx + r - t, cy - r + t, z], [cx + r, cy + r - t, z + t], tex)]


# --- 1. Cottage: oak boards, Z-brace, black strap hinges, ring pull ---------------------------------------------------
def cottage():
    T = {'b': V + 'stripped_oak_log', 'r': V + 'oak_planks', 'i': V + 'polished_blackstone', 'm': BRASS}
    els = boards([0, 4, 8, 12, 16], 0, 32, 0, 2.6, '#b', relief=0.3)
    els += [box([0.8, 4, 2.6], [15.2, 7, 3.4], '#r'), box([0.8, 25, 2.6], [15.2, 28, 3.4], '#r')]
    # the diagonal brace, low on the hinge side up to the free side (22.5 deg, the steepest the game allows besides 45)
    els.append(box([-1.5, 14.4, 2.6], [17.5, 16.8, 3.3], '#r', rot={'angle': 45, 'axis': 'z', 'origin': [8, 15.6, 3]}))
    for y in (5, 26):
        els += [box([0, y, 3.4], [10, y + 1.2, 3.8], '#i'), box([8.6, y - 0.6, 3.4], [10.2, y + 1.8, 3.9], '#i')]
    els += [box([12.6, 15.4, 2.6], [13.8, 16.6, 4.0], '#i')] + ring(13.2, 13.8, 4.0, 1.6, 0.5, '#m')
    return T, els


# --- 2. Townhouse: spruce frame and panels, four-pane window, brass knob -----------------------------------------------
def townhouse():
    T = {'f': V + 'spruce_planks', 'p': V + 'stripped_spruce_log', 'g': V + 'glass', 'm': BRASS}
    F, P = '#f', '#p'
    els = [box([0, 0, 0], [2.5, 16, 3], F), box([0, 16, 0], [2.5, 32, 3], F),
           box([13.5, 0, 0], [16, 16, 3], F), box([13.5, 16, 0], [16, 32, 3], F),
           box([2.5, 0, 0], [13.5, 2.5, 3], F), box([2.5, 14.5, 0], [13.5, 17.5, 3], F),
           box([2.5, 29.5, 0], [13.5, 32, 3], F), box([7.2, 2.5, 0], [8.8, 14.5, 3], F)]
    # raised lower panels
    for a, b in ((2.5, 7.2), (8.8, 13.5)):
        els += [box([a, 2.5, 0.8], [b, 14.5, 2.0], P), box([a + 1, 3.6, 2.0], [b - 1, 13.4, 2.5], P)]
    # window: glass and a cross of glazing bars
    els += [box([2.5, 17.5, 1.4], [13.5, 29.5, 1.6], '#g', uv=[0, 0, 16, 16]),
            box([7.4, 17.5, 0.8], [8.6, 29.5, 2.4], F), box([2.5, 22.9, 0.8], [13.5, 24.1, 2.4], F)]
    els += [box([12.0, 13.2, 3.0], [13.4, 14.6, 3.8], '#m'), box([12.2, 15.6, 3.0], [13.2, 16.4, 4.4], '#m')]
    return T, els


# --- 3. Harbour: teal Dutch door, white trim, brass porthole, little ledge ----------------------------------------------
def harbour():
    T = {'b': V + 'warped_planks', 'w': V + 'birch_planks', 'g': V + 'glass', 'm': BRASS, 'l': V + 'spruce_planks'}
    els = boards([0, 4, 8, 12, 16], 0, 15.4, 0, 2.6, '#b', relief=0.25)
    els += boards([0, 4, 8, 12, 16], 16.6, 32, 0, 2.6, '#b', relief=0.25)
    els += [box([0, 15.4, 0], [16, 16.6, 2.2], '#l'), box([-0.2, 15.6, 2.2], [16.2, 17.0, 5.0], '#l')]   # split + ledge
    # white trim around each half
    for y0, y1 in ((0.6, 14.8), (17.6, 31.4)):
        els += [box([0.6, y0, 2.8], [15.4, y0 + 1, 3.2], '#w'), box([0.6, y1 - 1, 2.8], [15.4, y1, 3.2], '#w'),
                box([0.6, y0 + 1, 2.8], [1.6, y1 - 1, 3.2], '#w'), box([14.4, y0 + 1, 2.8], [15.4, y1 - 1, 3.2], '#w')]
    # porthole: an octagon of brass around glass (8 bars), centred (8, 24.5)
    cx, cy, R = 8.0, 24.5, 4.2
    els.append(box([cx - 3.2, cy - 3.2, 1.2], [cx + 3.2, cy + 3.2, 1.4], '#g', uv=[0, 0, 16, 16]))
    for dx, dy in ((R, 0), (-R, 0)):
        els.append(box([cx + dx - 0.6, cy - 1.8, 2.6], [cx + dx + 0.6, cy + 1.8, 3.6], '#m'))
    for dy in (R, -R):
        els.append(box([cx - 1.8, cy + dy - 0.6, 2.6], [cx + 1.8, cy + dy + 0.6, 3.6], '#m'))
    d = R * 0.72
    for sx in (1, -1):
        for sy in (1, -1):
            px, py = cx + sx * d, cy + sy * d
            els.append(box([px - 1.9, py - 0.6, 2.6], [px + 1.9, py + 0.6, 3.6], '#m',
                           rot={'angle': -45 if sx * sy > 0 else 45, 'axis': 'z', 'origin': [px, py, 3.1]}))
    els += [box([12.4, 9.2, 2.6], [13.6, 12.6, 3.6], '#m'), box([12.0, 11.8, 3.6], [14.0, 12.6, 4.4], '#m')]
    return T, els


# --- 4. Keep: dark oak, three iron bands with studs, barred peep hatch, ring knocker ------------------------------------
def keep():
    T = {'b': V + 'stripped_dark_oak_log', 'i': V + 'polished_blackstone', 'g': V + 'iron_bars', 'm': BRASS}
    els = boards([0, 3.2, 6.4, 9.6, 12.8, 16], 0, 32, 0, 2.8, '#b', relief=0.3)
    for y in (3.5, 14.5, 26.5):
        els.append(box([0, y, 3.1], [16, y + 1.8, 3.6], '#i'))
        for x in (1.6, 4.8, 8.0, 11.2, 14.4):
            els.append(box([x - 0.5, y + 0.4, 3.6], [x + 0.5, y + 1.4, 4.1], '#i'))
    # peep hatch: an iron frame, three bars, dark behind
    els += [box([5, 19.5, 3.1], [11, 20.3, 3.7], '#i'), box([5, 24.7, 3.1], [11, 25.5, 3.7], '#i'),
            box([5, 20.3, 3.1], [5.8, 24.7, 3.7], '#i'), box([10.2, 20.3, 3.1], [11, 24.7, 3.7], '#i')]
    for x in (6.9, 8.0, 9.1):
        els.append(box([x - 0.3, 20.3, 3.2], [x + 0.3, 24.7, 3.5], '#i'))
    els += [box([12.6, 11.2, 3.1], [13.8, 12.4, 4.3], '#m')] + ring(13.2, 9.6, 4.3, 1.8, 0.55, '#m')
    return T, els


DESIGNS = {'cottage': cottage, 'townhouse': townhouse, 'harbour': harbour, 'keep': keep}
TYPES = {'oak_door': 'cottage', 'spruce_door': 'townhouse', 'dark_oak_door': 'keep', 'warped_door': 'harbour'}
# Core's DoorSwing mirrors these (de.aetherion.core.world.DoorSwing#CODES); 9760.. is clear of gen_world_props.py
CODES = {'cottage_l': 9760, 'cottage_r': 9761, 'townhouse_l': 9762, 'townhouse_r': 9763,
         'harbour_l': 9764, 'harbour_r': 9765, 'keep_l': 9766, 'keep_r': 9767}
FACING_Y = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets'))
PIVOT = (1.5, 1.5)          # leaf-space x, z of the hinge axis (the vanilla door's corner)


def mirrored(els):
    """The same leaf for the other side of a pair: x -> 16 - x (hinge at x=16)."""
    out = []
    for e in els:
        e = json.loads(json.dumps(e))
        f, t = e['from'], e['to']
        f[0], t[0] = round(16 - t[0], 3), round(16 - f[0], 3)
        fc = e['faces']
        fc['east'], fc['west'] = fc['west'], fc['east']
        for d in fc.values():
            u1, v1, u2, v2 = d['uv']
            d['uv'] = [u2, v1, u1, v2]
        r = e.get('rotation')
        if r:
            r['origin'][0] = round(16 - r['origin'][0], 3)
            if r['axis'] in ('y', 'z'):
                r['angle'] = -r['angle']
        out.append(e)
    return out


def leaf(name, right=False):
    T, els = DESIGNS[name]()
    return T, (mirrored(els) if right else els)


def pack_model(name, right=False):
    """The leaf as a pack item model, hinge pivot moved to the model middle (8, y, 8)."""
    T, els = leaf(name, right)
    px = 16 - PIVOT[0] if right else PIVOT[0]
    dx, dz = 8 - px, 8 - PIVOT[1]
    out = []
    for e in els:
        e = json.loads(json.dumps(e))
        e['from'] = [round(e['from'][0] + dx, 3), e['from'][1], round(e['from'][2] + dz, 3)]
        e['to'] = [round(e['to'][0] + dx, 3), e['to'][1], round(e['to'][2] + dz, 3)]
        if 'rotation' in e:
            o = e['rotation']['origin']
            e['rotation']['origin'] = [round(o[0] + dx, 3), o[1], round(o[2] + dz, 3)]
        for c in e['from'] + e['to']:
            assert -16 <= c <= 32, (name, c)
        out.append(e)
    tx = dict(T)
    tx['particle'] = next(iter(T.values()))
    return {'textures': tx, 'elements': out,
            'display': {'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]}}}


def turned(els, quarter):
    """Leaf space into the block's facing=east frame, about the y axis: quarter 1 = (x, z) -> (3 - z, x), the leaf
    shut against the block's west face; 2 = (x, z) -> (16 - x, 16 - z). Side faces keep their uv (a proper turn),
    top and bottom get theirs from the new box."""
    def pt(x, z):
        return (3 - z, x) if quarter == 1 else (16 - x, 16 - z)
    faces_to = ({'east': 'south', 'south': 'west', 'west': 'north', 'north': 'east'} if quarter == 1
                else {'east': 'west', 'west': 'east', 'north': 'south', 'south': 'north'})
    out = []
    for e in els:
        f, t = e['from'], e['to']
        a, b = pt(f[0], f[2]), pt(t[0], t[2])
        frm = [round(min(a[0], b[0]), 3), f[1], round(min(a[1], b[1]), 3)]
        to = [round(max(a[0], b[0]), 3), t[1], round(max(a[1], b[1]), 3)]
        faces = {}
        for d, fc in e['faces'].items():
            nd = faces_to.get(d, d)
            fc = dict(fc)
            if nd in ('up', 'down'):
                fc['uv'] = _uv(frm, to, nd)
            faces[nd] = fc
        n = {'from': frm, 'to': to, 'faces': faces}
        r = e.get('rotation')
        if r:
            o = pt(r['origin'][0], r['origin'][2])
            origin = [round(o[0], 3), r['origin'][1], round(o[1], 3)]
            axis, ang = r['axis'], r['angle']
            if quarter == 1:            # z -> -x, x -> +z
                axis, ang = {'z': ('x', -ang), 'x': ('z', ang), 'y': ('y', ang)}[axis]
            elif axis in ('x', 'z'):    # both turn round
                ang = -ang
            n['rotation'] = {'angle': ang, 'axis': axis, 'origin': origin}
        out.append(n)
    return out


def block_models(name):
    """left, left_open, right, right_open in the facing=east frame (see turned)."""
    T, left = leaf(name)
    _, right = leaf(name, True)
    return T, {'left': turned(left, 1), 'left_open': json.loads(json.dumps(left)),
               'right': turned(right, 1), 'right_open': turned(right, 2)}


def _model(textures, elements):
    tx = dict(textures)
    tx['particle'] = next(iter(textures.values()))
    return {'ambientocclusion': False, 'textures': tx, 'elements': elements}


def blockstate(design):
    v = {}
    for facing, y in FACING_Y.items():
        for hinge in ('left', 'right'):
            for is_open in (False, True):
                key = 'facing=%s,half=%%s,hinge=%s,open=%s' % (facing, hinge, str(is_open).lower())
                lower = {'model': 'aetherion:block/door/%s_%s%s' % (design, hinge, '_open' if is_open else '')}
                if y:
                    lower['y'] = y
                v[key % 'lower'] = lower
                v[key % 'upper'] = {'model': 'aetherion:block/door/empty'}
    return {'variants': v}


def _write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(data, f, indent=1)
        f.write('\n')


def check(name, els):
    for e in els:
        for c in e['from'] + e['to']:
            assert -16 <= c <= 32, (name, c)
        r = e.get('rotation')
        if r:
            assert r['angle'] in (-45, -22.5, 0, 22.5, 45), (name, r)


def main():
    blocks = os.path.join(ASSETS, 'aetherion', 'models', 'block', 'door')
    items = os.path.join(ASSETS, 'aetherion', 'models', 'item', 'door')
    _write(os.path.join(blocks, 'empty.json'), {'textures': {'particle': V + 'oak_planks'}, 'elements': []})
    for name in DESIGNS:
        T, models = block_models(name)
        for key, els in models.items():
            check(name + '_' + key, els)
            _write(os.path.join(blocks, '%s_%s.json' % (name, key)), _model(T, els))
        for right in (False, True):
            m = pack_model(name, right)
            check(name, m['elements'])
            _write(os.path.join(items, '%s_%s.json' % (name, 'r' if right else 'l')), m)
    for door, design in TYPES.items():
        _write(os.path.join(ASSETS, 'minecraft', 'blockstates', door + '.json'), blockstate(design))
    icons_path = os.path.join(HERE, 'gui_icons.json')
    with open(icons_path, encoding='utf-8') as f:
        icons = json.load(f)
    ns = 'aetherion:item/door/'
    keep = [list(e) for e in icons.get('turtle_scute', []) if not str(e[1]).startswith(ns)]
    taken = {e[0] for e in keep}
    assert not taken & set(CODES.values()), sorted(taken & set(CODES.values()))
    icons['turtle_scute'] = sorted(keep + [[c, ns + n] for n, c in CODES.items()], key=lambda e: e[0])
    with open(icons_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(icons, f, indent=2, sort_keys=True)
        f.write('\n')
    print('wrote %d designs, %d door types, %d codes' % (len(DESIGNS), len(TYPES), len(CODES)))


if __name__ == '__main__':
    main()
