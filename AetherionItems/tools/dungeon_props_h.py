"""The dungeons' props, part h: the hub (the Undercroft), gates, doors and Reliquaries. Codes 9160..9219 (see dungeon_props.py: PARTS).

One function per name in _NAMES, each returning G.model(textures, elements, particle=...) or, for a lamp,
(model, [centre of the flame]). The helpers and textures of dungeon_props.py are there to use through D() (the
base module imports this one, so import it late).
"""
BASE = 9160
ROOM = 60
_NAMES = (
)
FOOT = {}


def D():
    import dungeon_props
    return dungeon_props
