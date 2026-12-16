"""A test street for the building kit: a row of sample houses on a flat stage, with close-up pictures.

  python demo.py <out dir> [shots]

The kit's looks are judged here before a district is built with it.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLKIT = os.environ.get("ISLE_TOOLKIT") or os.path.normpath(
    os.path.join(HERE, "..", "..", "..", "AetherionTutorial", "tools", "isle"))
sys.path.insert(0, TOOLKIT)
sys.path.insert(0, HERE)

from world import World          # noqa: E402
from build import Canvas, Mix, mix_set     # noqa: E402
import kit                       # noqa: E402
from kit import Building, STYLES  # noqa: E402

GY = 64
FRONT = 38


def stage():
    w = World(0, 0, 208, 80, 56, 72)
    w.fill(0, 56, 0, 207, GY - 1, 79, "dirt")
    w.fill(0, GY, 0, 207, GY, 79, "grass_block")
    street = Mix([("cobblestone", 4), ("andesite", 3), ("gravel", 1.2), ("stone_bricks", 1.5)], scale=2.2, seed=5)
    c = Canvas(w, 0, 0, 0)
    for x in range(0, 208):
        for z in range(FRONT + 1, FRONT + 8):
            mix_set(c, x, GY, z, street)
    return w


def at(w, x, d, rot=0):
    """A canvas for a building whose local rectangle starts at x 0 and whose front wall (z = d - 1) is on FRONT."""
    return Canvas(w, x, GY, FRONT - (d - 1), rot)


def street(w):
    x = 4
    # 1 the burgher's house: eaves to the street, the upper storey steps out, a wall dormer, a chimney
    b = Building(at(w, x, 9), STYLES["burgher"], seed=1)
    b.wing(0, 0, 10, 8, floors=2, axis="x", jetty={"south": 1}, prof="plain")
    b.door().dormer(at=5).chimney(2, 3)
    b.build()
    x += 15
    # 2 the merchant's: gable to the street, three storeys, the flared roof
    b = Building(at(w, x, 11), STYLES["merchant"], seed=2)
    b.wing(0, 0, 8, 10, floors=3, axis="z", jetty={"south": 1}, prof="flare", cap=2)
    b.door().chimney(4, 2)
    b.build()
    x += 13
    # 3 the craftsman's: an L, the wing's gable looks at the street
    b = Building(at(w, x, 13), STYLES["craft"], seed=3)
    b.wing(0, 0, 14, 8, floors=2, axis="x", prof="plain")
    b.wing(8, 2, 14, 12, floors=2, axis="z", prof="plain", jetty={"south": 1})
    b.door(wing=1).chimney(3, 4)
    b.build()
    x += 19
    # 4 a guild house: tall storeys, the steep teal roof, two dormers, an oriel
    b = Building(at(w, x, 11), STYLES["guild"].but(roof=kit.TEAL.but(eave=True, ridge="dark_oak")), seed=4)
    b.wing(0, 0, 14, 10, floors=2, axis="x", prof="tall", jetty={"south": 1})
    b.door(wide=2, arch=True).dormer(at=3).dormer(at=11).oriel()
    b.chimney(12, 5)
    b.build()
    x += 19
    # 5 three houses in a row, wall to wall
    b = Building(at(w, x, 9), STYLES["redwood"], seed=5)
    b.wing(0, 0, 6, 8, floors=2, axis="z", party=("east",), jetty={"south": 1}, prof="plain")
    b.door()
    b.build()
    b = Building(at(w, x + 7, 9), STYLES["burgher"].but(plaster=kit.CREAM), seed=6)
    b.wing(0, 0, 8, 8, floors=3, axis="x", party=("west", "east"), jetty={"south": 1}, prof="plain")
    b.door().dormer()
    b.build()
    b = Building(at(w, x + 16, 9), STYLES["merchant"], seed=7)
    b.wing(0, 0, 6, 8, floors=2, axis="z", party=("west",), jetty={"south": 1}, prof="flare")
    b.door()
    b.build()
    x += 27
    # 6 a harbour shed of boards under a low roof
    b = Building(at(w, x, 9), STYLES["boards"], seed=8, ground=4)
    b.wing(0, 0, 12, 8, floors=1, stone=0, axis="x", prof="soft")
    b.door(wide=2)
    b.build()
    x += 17
    # 7 a half-hipped farmhouse
    b = Building(at(w, x, 9), STYLES["craft"].but(plaster=kit.DAUB), seed=9)
    b.wing(0, 0, 12, 8, floors=2, axis="x", prof="plain", roof="half", hh=2)
    b.door().chimney(6, 4)
    b.build()
    return w


SHOTS = {
    "a": ((30, 76, 62), (22, 70, 36), 70),
    "b": ((62, 76, 62), (52, 70, 36), 70),
    "c": ((100, 78, 64), (90, 70, 36), 70),
    "d": ((140, 76, 62), (128, 70, 36), 70),
    "front1": ((9, 68, 50), (9, 70, 38), 80),
    "front4": ((58, 68, 52), (58, 71, 38), 80),
    "air": ((70, 110, 90), (80, 68, 34), 75),
    "back": ((60, 80, 0), (70, 68, 34), 80),
}

if __name__ == "__main__":
    out = sys.argv[1]
    os.makedirs(out, exist_ok=True)
    w = street(stage())
    w.finalize()
    w.dump(os.path.join(out, "dump"))
    import views
    names = sys.argv[2:] or list(SHOTS)
    shots = os.path.join(out, "shots")
    os.makedirs(shots, exist_ok=True)
    paths = []
    for n in names:
        cam, target, fov = SHOTS[n]
        paths.append(views.look(os.path.join(out, "dump"), os.path.join(shots, n + ".png"), cam, target, fov))
    print("\n".join(paths))
