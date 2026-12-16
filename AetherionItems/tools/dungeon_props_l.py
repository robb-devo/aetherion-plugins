"""The dungeons' props, part l: the large rooms, the Warden's hall and the boss arena of Floor 1. Codes 9120..9159 (see dungeon_props.py: PARTS).

One function per name in _NAMES, each returning G.model(textures, elements, particle=...) or, for a lamp,
(model, [centre of the flame]). The helpers and textures of dungeon_props.py are there to use through D() (the
base module imports this one, so import it late).
"""
BASE = 9120
ROOM = 40
_NAMES = (
)
FOOT = {}


def D():
    import dungeon_props
    return dungeon_props
