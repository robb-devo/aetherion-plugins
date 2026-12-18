"""The shipwrights' own tools (round islewalk, 2026-12-18): what Rivet and his apprentice hold at the slip in Anker
Harbour while the boat grows on the stocks (scenes.py's "slip"), and the few other hand things the walk found missing.

Robb, 2026-12-18, about the two boat builders at the slip: "geb denen passende tools. keine pickaxe oder so." A
shipwright shapes the keel and the frames with an adze, smooths the planks with a plane, bores the trenail holes with
an auger, drives the oakum into the seams with a caulking iron and a mallet, and the apprentice tars the seams from a
pitch pot; a drawknife takes the bark off a spar. The lines man at the cog's berth makes her fast with a coil of rope
(life_props had no rope: `prop:rope` of the ship chandler held nothing), the auctioneer knocks down a lot with a gavel.

AetherionQuests' LifeWork puts them in hands (quests-life.json carries their codes: life.py's prop_codes() reads them
from here, nothing to change in Java when they move). gen_world_props.py builds them with the rest (codes 9690..9699
on minecraft:turtle_scute, reserved for this round's NPC work) and checks them with the same rules; this file only holds
their shapes. Drawn like life_props.py: TOOLS like a vanilla tool sprite (the handle low left, the head high right),
held with the vanilla handheld transform; GOODS like a small block item. Every face names a texture variable (#t0,
#t1 ...); the textures are vanilla block textures and the pack's own rope.
"""
from gen_hub_props import box

OAK = 'minecraft:block/stripped_oak_log'
SPRUCE = 'minecraft:block/stripped_spruce_log'
DARK = 'minecraft:block/dark_oak_planks'
DARK_LOG = 'minecraft:block/stripped_dark_oak_log'
BEECH = 'minecraft:block/stripped_birch_log'
IRON = 'minecraft:block/iron_block'
BLACK = 'minecraft:block/polished_blackstone'
GOLD = 'minecraft:block/gold_block'
PITCH = 'minecraft:block/black_concrete'
POT = 'minecraft:block/anvil'
HAIR = 'minecraft:block/brown_wool'

_NAMES = (
    # tools, held like a vanilla tool
    'mallet', 'adze', 'caulking_iron', 'auger', 'gavel',
    # goods, held like a block
    'plane', 'drawknife', 'rope', 'pitch_pot',
)
CODES = {name: 9690 + i for i, name in enumerate(_NAMES)}
assert 9690 <= min(CODES.values()) and max(CODES.values()) <= 9699
TOOLS = set(_NAMES[:5])

# vanilla's item/handheld, as life_props.HANDHELD: the handle in the hand, the head up and out
HANDHELD = {
    'thirdperson_righthand': {'rotation': [0, -90, 55], 'translation': [0, 4.0, 0.5], 'scale': [0.85, 0.85, 0.85]},
    'thirdperson_lefthand': {'rotation': [0, 90, -55], 'translation': [0, 4.0, 0.5], 'scale': [0.85, 0.85, 0.85]},
    'firstperson_righthand': {'rotation': [0, -90, 25], 'translation': [1.13, 3.2, 1.13], 'scale': [0.68, 0.68, 0.68]},
    'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [1.13, 3.2, 1.13], 'scale': [0.68, 0.68, 0.68]},
}


def B(x0, y0, z0, x1, y1, z1, tex):
    return box([x0, y0, z0], [x1, y1, z1], tex)


def along(parts, lo=-2.0, angle=-45):
    """As life_props.along: a tool laid out upright (y from `lo` up, centred on x = z = 8), turned onto the sprite's
    diagonal; each part (y0, y1, half width, half depth, texture[, dx])."""
    els = []
    for p in parts:
        y0, y1, hw, hd, tex = p[:5]
        dx = p[5] if len(p) > 5 else 0.0
        e = B(8 - hw + dx, lo + y0, 8 - hd, 8 + hw + dx, lo + y1, 8 + hd, tex)
        e['rotation'] = {'angle': angle, 'axis': 'z', 'origin': [8, 8, 8]}
        els.append(e)
    return els


# ------------------------------------------------------------------------------------------------------ tools
def mallet():
    """The caulking mallet: a long beech head bound with an iron ring at each end (it drives the caulking iron, the
    rings keep the head from splitting), on a short ash handle."""
    return along([(0, 11.5, 0.5, 0.5, SPRUCE),
                  (11, 14.6, 3.1, 1.35, BEECH),
                  (10.8, 14.8, 0.35, 1.5, IRON, 2.6), (10.8, 14.8, 0.35, 1.5, IRON, -2.6)], lo=0)


def adze():
    """The shipwright's adze: a long handle, the eye, the blade out to one side and its edge turned down toward the
    work (the keel and the frames are shaped with it)."""
    return along([(0, 14, 0.5, 0.5, OAK),
                  (12.4, 14.6, 0.8, 0.8, BLACK),
                  (12.8, 14.2, 2.0, 0.45, IRON, 2.2),
                  (10.0, 13.4, 0.45, 1.25, IRON, 4.0)], lo=-0.5)


def caulking_iron():
    """A caulking iron: a short flat chisel with a broad, blunt blade that packs oakum into a seam, its head
    mushroomed from the mallet."""
    return along([(0, 2.2, 0.8, 0.8, BLACK), (2.2, 8.5, 0.45, 0.45, IRON), (8.5, 11.5, 1.3, 0.2, IRON)], lo=2)


def auger():
    """A T-handled auger that bores the holes for the trenails: the cross handle, the iron shank, the screw tip."""
    return along([(0, 2.0, 0.3, 0.3, BLACK), (2.0, 12.0, 0.45, 0.45, IRON), (12.0, 13.6, 3.6, 0.7, OAK),
                  (11.6, 12.0, 0.7, 0.7, BLACK)], lo=0)


def gavel():
    """The auctioneer's gavel: a dark turned head banded in brass on a slim handle."""
    return along([(0, 10.5, 0.45, 0.45, DARK_LOG), (10, 13.4, 2.3, 1.25, DARK),
                  (9.9, 13.5, 0.3, 1.35, GOLD, 1.4), (9.9, 13.5, 0.3, 1.35, GOLD, -1.4)], lo=1)


# ------------------------------------------------------------------------------------------------------ goods
def plane():
    """A jack plane: the stock, its iron sole, the tote behind, the knob in front and the iron's wedge."""
    return [B(3, 3.4, 6.6, 13, 4.0, 9.4, BLACK), B(3, 4.0, 6.6, 13, 7.0, 9.4, BEECH),
            B(4.2, 7.0, 7.4, 6.2, 10.0, 8.6, DARK), B(10.6, 7.0, 7.3, 12.0, 8.6, 8.7, DARK),
            B(7.6, 7.0, 7.2, 8.8, 9.2, 8.8, IRON)]


def drawknife():
    """A drawknife: a straight blade between two handles turned toward the body (it takes the bark off a spar)."""
    return [B(2.6, 8.6, 7.6, 13.4, 9.6, 8.4, IRON), B(3.0, 9.6, 7.8, 13.0, 9.9, 8.2, BLACK),
            B(1.2, 4.0, 7.3, 2.8, 9.8, 8.7, OAK), B(13.2, 4.0, 7.3, 14.8, 9.8, 8.7, OAK)]


def rope(R):
    """A coil of rope: four laps on top of each other, the end hanging off."""
    els = []
    for i, (a, b) in enumerate(((3.0, 13.0), (3.6, 12.4), (3.2, 12.8), (3.8, 12.2))):
        y = 3.0 + i * 1.4
        els += [B(a, y, a, b, y + 1.4, a + 1.6, R), B(a, y, b - 1.6, b, y + 1.4, b, R),
                B(a, y, a + 1.6, a + 1.6, y + 1.4, b - 1.6, R), B(b - 1.6, y, a + 1.6, b, y + 1.4, b - 1.6, R)]
    els.append(B(11.6, 1.0, 7.4, 12.8, 3.0, 8.6, R))
    return els


def pitch_pot():
    """A pitch pot: an iron pot of hot tar, a bail over it and the tar brush standing in it."""
    return [B(4, 2, 4, 12, 8, 12, POT), B(4.6, 7.4, 4.6, 11.4, 7.9, 11.4, PITCH),
            B(3.6, 7.6, 7.6, 4.0, 11.0, 8.4, BLACK), B(12.0, 7.6, 7.6, 12.4, 11.0, 8.4, BLACK),
            B(3.6, 11.0, 7.6, 12.4, 11.4, 8.4, BLACK),
            B(8.6, 7.0, 6.4, 9.4, 14.5, 7.2, OAK), B(8.2, 6.6, 6.0, 9.8, 8.4, 7.6, HAIR)]


def build(G, built=None):
    """(built models, their light centres, base models); called by gen_world_props.main()."""
    fns = {
        'mallet': mallet, 'adze': adze, 'caulking_iron': caulking_iron, 'auger': auger, 'gavel': gavel,
        'plane': plane, 'drawknife': drawknife, 'rope': lambda: rope(G.ROPE), 'pitch_pot': pitch_pot,
    }
    assert set(fns) == set(CODES), sorted(set(fns) ^ set(CODES))
    out, lights = {}, {}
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
        out[name] = m
        lights[name] = []
    return out, lights, {}
