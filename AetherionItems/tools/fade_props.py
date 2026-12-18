"""The street lamps as they light and go out (round islewalk; Robb, 2026-12-18: "die laternen, die an und aus gehen.
kann das iwie smooth sein? nich einfach an-aus. wäre cool."): every street lamp's dim twin, the same lamp with its
glass half lit, a small flame low behind smoky glass. AetherionCore's scene engine (world.scene.LampFade) shows it in
the middle of the few seconds a lamp takes to light or to go out, while the light block under it steps through the
levels: unlit, dim, lit, and the same way back.

gen_world_props.py builds them with the rest (codes 9660..9679 on minecraft:turtle_scute) and checks them with the
same rules. The codes follow the unlit twins of scene_props.py: the dim twin of unlit code 9500 + i is 9660 + i, for
the first twenty lamps of scene_props.LAMPS (Core's LampFade.dim reads them by that rule); the twenty-first, the
lighthouse's lamp, fades by its light alone.
"""
import scene_props

LAMPS = scene_props.LAMPS[:20]
CODES = {name + '_dim': 9660 + i for i, name in enumerate(LAMPS)}
assert 9660 <= min(CODES.values()) and max(CODES.values()) <= 9679
assert all(CODES[n + '_dim'] == scene_props.CODES[n + '_unlit'] + 160 for n in LAMPS), 'dim = unlit + 160'
FOOT = {}


def paint(G):
    def glass_dim(x, y):
        """the pane as the wick catches, or burns down: a small flame low in the middle, a warm cast round it, the
        glass above still smoky and sooted at the top"""
        smoke = G._mix((64, 66, 70), (96, 104, 114), max(0.0, 1.0 - y / 11.0) * 0.6)
        base = G._mix(smoke, (128, 86, 52), 0.3)
        dx = (x - 7.5) / 6.0
        dy = (y - 11.0) / 6.5
        glow = max(0.0, 1.0 - (dx * dx * 1.6 + dy * dy))
        base = G._mix(base, (198, 112, 44), min(1.0, glow * 1.1))
        if glow > 0.62:
            base = G._mix(base, (252, 206, 128), (glow - 0.62) / 0.38)       # the flame's heart
        if y <= 2:
            base = G._mix(base, (28, 24, 20), 0.55 if y == 0 else 0.3)
        if x in (0, 15):
            base = G._mix(base, (52, 40, 30), 0.3)
        return base
    G._paint('lantern_glass_dim', 9660, 3, glass_dim)


def build(G, built):
    """(built models, their light centres, base models); called by gen_world_props.main() with the models built so
    far (the dim twins are children of the lit lamps, like the unlit ones)."""
    paint(G)
    out = {}
    for name in LAMPS:
        out[name + '_dim'] = G.child(built[name]['elements'], G.NS + name, {'g': G.NS + 'lantern_glass_dim'})
        FOOT[name + '_dim'] = G.FOOT.get(name, 0)
    return out, {name: [] for name in out}, {}
