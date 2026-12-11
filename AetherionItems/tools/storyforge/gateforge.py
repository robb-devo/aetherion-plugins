"""The Exile's gates as our own props (2026-12-11; Robb: "warum sind das vanilla gates? das sieht mega unclean aus.
bau doch eigene props die quasi als tor/gate dienen. genau so, bei dem observatorium. auch hollow suns arena").

Every gate of the island that ExileDoors lets people through is drawn here and moves when it opens (Items
story/ExileGates swaps the map's bars and doors for barrier blocks and lays these over them):

    gates/crater_portcullis      the Iron Ring before the Hollow Sun's crater: a black portcullis with the hollow
                                 sun on it, lifted into the wall
    gates/obs_grille             the observatory's outer grille, brass with a star chart, lifted on its chains
    gatework/obs_door_a, _b      the observatory's copper doors with half an orrery each, swung inward
    gates/theater_a_low .. _b_up the Little Theatre's grand grille, two tall gilt leaves (each in a lower and an upper
                                 half that move as one), swung inward
    gates/theater_crown_a, _b    the fan over the theatre's leaves, Seraphine's mask in it (it stays)
    gatework/garden_a_low .. _up the Root-Ground's garden gate, wrought iron the roots took over, swung inward
    gatework/garden_crown        the iron arch on the garden wall, the Last Seed in it (it stays)

A leaf has its hinge at the origin: leaf a reaches toward +X, leaf b toward -X; +Z is the side people come from.
"""
from bossforge import Boss, speckle, edge, glow  # noqa: F401
from forge import ramp


def _ramps(b, *cols, noise_=0.04):
    return [b.ramp(ramp(c, noise=noise_)) for c in cols]


def _set(sid, ppb):
    b = Boss(sid, ppb=ppb)
    b.root = b.bone("root", None, (0, 0, 0))
    return b


def _prop(b, name, bright=False):
    return b.part(name, b.root, bright=bright)


# ================================================================================================ big gates (8 a block)
def gates():
    b = _set("gates", 8)
    iron, iron_hi, gold, rust, brass, brass_dk, star, gilt, crimson, porcelain, soot = _ramps(
        b, "#2b2d31", "#55595f", "#b8923e", "#6e4128", "#b48a3c", "#6b5226", "#f3e3a0", "#d9b24a", "#7e1f2a",
        "#ece6da", "#141518")

    # ---- the Iron Ring: 5 blocks wide, 5 high; spikes at the foot, three riveted straps, the hollow sun on top
    p = _prop(b, "crater_portcullis")
    for i in range(9):
        x = -18 + i * 4.5
        p.add("bar%d" % i, (x - 0.8, 2, -0.8, x + 0.8, 40, 0.8), mat=iron, tag="bar")
        p.add("tip%d" % i, (x - 0.4, 0, -0.4, x + 0.4, 2, 0.4), mat=iron_hi, tag="tip")
    for j, y in enumerate((7, 19, 31)):
        p.add("strap%d" % j, (-20, y, 0.8, 20, y + 1.6, 2.0), mat=iron, tag="strap")
        p.add("strap%d_b" % j, (-20, y, -2.0, 20, y + 1.6, -0.8), mat=iron, tag="strap")
    p.add("beam", (-20, 37.5, -2.2, 20, 40, 2.2), mat=iron, tag="beam")
    p.add("beam_gold", (-20, 38.2, 2.2, 20, 39.2, 2.6), mat=gold, tag="gold")
    # the hollow sun: a ring with nothing in it, eight rays
    p.add("sun_top", (-2.6, 28, 2.0, 2.6, 29.6, 3.2), mat=gold, tag="gold")
    p.add("sun_bot", (-2.6, 19.4, 2.0, 2.6, 21, 3.2), mat=gold, tag="gold")
    p.add("sun_l", (3.4, 21.9, 2.0, 5, 27.1, 3.2), mat=gold, tag="gold")
    p.add("sun_r", (-5, 21.9, 2.0, -3.4, 27.1, 3.2), mat=gold, tag="gold")
    for k, (sx, sy) in enumerate(((1, 1), (-1, 1), (1, -1), (-1, -1))):
        cx, cy = sx * 3.3, 24.5 + sy * 3.3
        p.add("sun_d%d" % k, (cx - 2.2, cy - 0.8, 2.0, cx + 2.2, cy + 0.8, 3.2), mat=gold, tag="gold",
              rot=("z", -45 * sx * sy, (cx, cy, 2.6)))
    p.add("sun_hollow", (-3.4, 21, 1.4, 3.4, 28, 2.0), mat=soot, tag="hollow")
    p.add("ray_n", (-0.6, 29.6, 2.2, 0.6, 33, 3.0), mat=gold, tag="gold")
    p.add("ray_s", (-0.6, 16, 2.2, 0.6, 19.4, 3.0), mat=gold, tag="gold")
    p.add("ray_e", (5, 23.9, 2.2, 8.4, 25.1, 3.0), mat=gold, tag="gold")
    p.add("ray_w", (-8.4, 23.9, 2.2, -5, 25.1, 3.0), mat=gold, tag="gold")
    for k, (sx, sy) in enumerate(((1, 1), (-1, 1), (1, -1), (-1, -1))):
        cx, cy = sx * 5.6, 24.5 + sy * 5.6
        p.add("ray_d%d" % k, (cx - 0.6, cy - 1.7, 2.2, cx + 0.6, cy + 1.7, 3.0), mat=gold, tag="gold",
              rot=("z", -45 * sx * sy, (cx, cy, 2.6)))
    speckle(b, rust, 0.14, 11, tags=("bar", "strap", "beam"))
    edge(b, iron_hi, ("strap", "beam"), rows=1, where="top")

    # ---- the observatory's outer grille: 4 wide, 3 high, brass, the night sky drawn in it
    p = _prop(b, "obs_grille")
    p.add("frame_b", (-16, 0, -1, 16, 1.6, 1), mat=brass_dk, tag="brass")
    p.add("frame_t", (-16, 22.4, -1, 16, 24, 1), mat=brass_dk, tag="brass")
    p.add("frame_l", (14.4, 0, -1, 16, 24, 1), mat=brass_dk, tag="brass")
    p.add("frame_r", (-16, 0, -1, -14.4, 24, 1), mat=brass_dk, tag="brass")
    for i in range(7):
        x = -12 + i * 4
        p.add("bar%d" % i, (x - 0.5, 1.6, -0.5, x + 0.5, 22.4, 0.5), mat=brass, tag="brass")
    p.add("rail", (-14.4, 11.4, -0.6, 14.4, 12.6, 0.6), mat=brass, tag="brass")
    # the orbit: a ring and a tilted ring about the middle, the sun and two worlds on them
    p.add("orbit_t", (-7, 18, 0.6, 7, 19.2, 1.4), mat=gilt, tag="gilt")
    p.add("orbit_b", (-7, 4.8, 0.6, 7, 6, 1.4), mat=gilt, tag="gilt")
    p.add("orbit_l", (5.8, 6, 0.6, 7, 18, 1.4), mat=gilt, tag="gilt")
    p.add("orbit_r", (-7, 6, 0.6, -5.8, 18, 1.4), mat=gilt, tag="gilt")
    p.add("orbit_x", (-9, 11.4, 1.4, 9, 12.6, 2.0), mat=gilt, tag="gilt", rot=("z", 22.5, (0, 12, 1.7)))
    p.add("sun", (-1.6, 10.4, 1.4, 1.6, 13.6, 2.4), mat=star, tag="star")
    p.add("world_a", (7.6, 13.6, 1.4, 9.4, 15.4, 2.2), mat=star, tag="star")
    p.add("world_b", (-10.4, 8.0, 1.4, -8.8, 9.6, 2.2), mat=star, tag="star")
    for k, (x, y) in enumerate(((-12, 20), (-9, 2.6), (11, 3.2), (12, 20.2), (3, 21), (-3, 2.8))):
        p.add("star%d" % k, (x - 0.6, y - 0.6, 0.6, x + 0.6, y + 0.6, 1.2), mat=star, tag="star")
    p.add("hook_l", (12.6, 24, -0.4, 13.4, 25.6, 0.4), mat=brass_dk, tag="brass")
    p.add("hook_r", (-13.4, 24, -0.4, -12.6, 25.6, 0.4), mat=brass_dk, tag="brass")
    glow(b, ("star",), 0.35)
    speckle(b, brass_dk, 0.1, 13, tags=("brass",))

    # ---- the Little Theatre: two leaves 4.5 wide and 9 high, each in two halves (4.5 high) that move as one
    def leaf(part, side, low):
        """One half of a theatre leaf, hinge at the origin, reaching toward side*X."""
        def X(a, c):
            return (a, c) if side > 0 else (-c, -a)

        y0 = 0 if low else 36
        y1 = y0 + 36
        x0, x1 = X(0, 36)
        part.add("stile_h", X(0, 2.4)[:1] + (y0, -1.2) + X(0, 2.4)[1:] + (y1, 1.2), mat=iron, tag="frame")
        part.add("stile_f", X(33.6, 36)[:1] + (y0, -1.2) + X(33.6, 36)[1:] + (y1, 1.2), mat=iron, tag="frame")
        for i in range(6):
            a, c = X(5.6 + i * 5.2, 6.8 + i * 5.2)
            part.add("bar%d" % i, (a, y0, -0.6, c, y1, 0.6), mat=iron, tag="bar")
        rails = (0, 34) if low else (34, 69.6)
        for j, ry in enumerate(rails):
            ry = max(y0, min(y1 - 2.4, ry))
            part.add("rail%d" % j, (x0, ry, -1.2, x1, ry + 2.4, 1.2), mat=iron, tag="frame")
            for i in range(4):
                a, c = X(3.6 + i * 9.6, 6.4 + i * 9.6)
                part.add("rose%d_%d" % (j, i), (a, ry - 0.2, 1.2, c, ry + 2.6, 2.0), mat=gilt, tag="gilt")
        if low:
            # the kick plate: crimson, gilt-edged, a gilt scroll
            part.add("plate", (x0 + (2.4 if side > 0 else 2.4), 2.4, -0.8, x1 - 2.4, 12, 0.8), mat=crimson, tag="plate")
            part.add("plate_rim", (x0 + 2.4, 12, -1.0, x1 - 2.4, 13.2, 1.0), mat=gilt, tag="gilt")
            a, c = X(10, 26)
            part.add("scroll", (a, 6, 0.8, c, 7.6, 1.4), mat=gilt, tag="gilt")
            a, c = X(16.4, 19.6)
            part.add("scroll_knot", (a, 4.8, 0.8, c, 8.8, 1.6), mat=gilt, tag="gilt")
        else:
            # spear tips over the top rail, and the leaf's half of the star where both meet
            for i in range(6):
                a, c = X(5.4 + i * 5.2, 7.0 + i * 5.2)
                part.add("spear%d" % i, (a, y1 - 0.4, -0.5, c, y1 + 2.6, 0.5), mat=gilt, tag="gilt")
            a, c = X(31, 36)
            part.add("star_half", (a, 50, 1.2, c, 58, 2.2), mat=gilt, tag="gilt")
            part.add("star_core", (a + (2.0 if side > 0 else 0), 52.5, 2.2, c - (0 if side > 0 else 2.0), 55.5, 2.8),
                     mat=star, tag="star")

    for name, side, low in (("theater_a_low", 1, True), ("theater_a_up", 1, False),
                            ("theater_b_low", -1, True), ("theater_b_up", -1, False)):
        leaf(_prop(b, name), side, low)

    # the fan over the leaves (stays): each half from the middle out, a mask in the middle of both
    def crown(part, side):
        def X(a, c):
            return (a, c) if side > 0 else (-c, -a)

        a, c = X(0, 28)
        part.add("sill", (a, 0, -1.2, c, 2.4, 1.2), mat=iron, tag="frame")
        for k, ang in enumerate((0, 22.5, 45)):
            if ang == 0 and side < 0:
                continue        # the middle ray belongs to one half only (two would flicker in each other)
            r = ("z", -ang * side, (0, 1.2, 0)) if ang else None
            kw = {"rot": r} if r else {}
            part.add("ray%d" % k, (-0.7, 1.2, -0.5, 0.7, 30, 0.5), mat=gilt, tag="gilt", **kw)
        part.add("ray3", X(1.2, 28) [:1] + (1.0, -0.5) + X(1.2, 28)[1:] + (2.4, 0.5), mat=gilt, tag="gilt",
                 rot=("z", 22.5 * side, (0, 1.2, 0)))
        # the stepped arch the leaves stand under, drawn as gilt bands
        for k, (x_from, x_to, y, y_low) in enumerate(((0, 28, 15, 0), (0, 20, 23, 15), (0, 12, 31, 23))):
            a, c = X(x_from, x_to)
            part.add("arch%d" % k, (a, y, -0.8, c, y + 1.4, 0.8), mat=iron, tag="frame")
            a, c = X(x_to - 1.4, x_to)
            part.add("jamb%d" % k, (a, y_low, -0.8, c, y + 1.4, 0.8), mat=iron, tag="frame")
        # Seraphine's mask, half of it on each side of the middle
        a, c = X(0, 5)
        part.add("mask", (a, 4, 1.0, c, 12, 2.2), mat=porcelain, tag="mask")
        a, c = X(1.6, 3.6)
        part.add("eye", (a, 8.4, 2.2, c, 9.4, 2.4), mat=soot, tag="eye")
        a, c = X(0, 2.2)
        part.add("lip", (a, 5.2, 2.2, c, 5.8, 2.4), mat=crimson, tag="plate")
        a, c = X(4, 7)
        part.add("ribbon", (a, 3, 0.6, c, 4.4, 1.6), mat=crimson, tag="plate")

    crown(_prop(b, "theater_crown_a"), 1)
    crown(_prop(b, "theater_crown_b"), -1)
    glow(b, ("gilt", "star"), 0.12)
    speckle(b, soot, 0.08, 17, tags=("frame", "bar"))
    return b


# ================================================================================================ small gates (16 a block)
def gatework():
    b = _set("gatework", 16)
    copper, verdigris, brass, gilt, star, dark, iron, iron_hi, root, root_dk, leaf_, leaf_dk, petal, amber, stone = _ramps(
        b, "#a0623e", "#4f9a84", "#b48a3c", "#d9b24a", "#f6ebb5", "#23262a", "#1f2a24", "#3c4a43", "#6b4a2e",
        "#3f2b1b", "#4f8a3c", "#2f5a2a", "#efe4ee", "#e09a2e", "#8f8a80")

    # ---- the observatory's doors: copper gone green, brass bound, half an orrery on each
    def door(part, side):
        def X(a, c):
            return (a, c) if side > 0 else (-c, -a)

        a, c = X(0, 16)
        part.add("leaf", (a, 0, -1.2, c, 32, 1.2), mat=verdigris, tag="copper")
        a2, c2 = X(0, 1.6)
        part.add("stile", (a2, 0, -1.6, c2, 32, 1.6), mat=brass, tag="brass")
        a2, c2 = X(14.4, 16)
        part.add("meet", (a2, 0, -1.6, c2, 32, 1.6), mat=brass, tag="brass")
        for j, y in enumerate((0, 15.2, 30.4)):
            part.add("band%d" % j, (a, y, -1.6, c, y + 1.6, 1.6), mat=brass, tag="brass")
        # half an orrery: a half ring about the meeting edge, a planet on it, the sun's half at the edge
        a2, c2 = X(8, 15.4)
        part.add("ring_t", (a2, 25, 1.6, c2, 26.2, 2.2), mat=gilt, tag="gilt")
        part.add("ring_b", (a2, 18, 1.6, c2, 19.2, 2.2), mat=gilt, tag="gilt")
        a2, c2 = X(7, 8.2)
        part.add("ring_s", (a2, 18, 1.6, c2, 26.2, 2.2), mat=gilt, tag="gilt")
        a2, c2 = X(13.6, 16)
        part.add("sun", (a2, 20.4, 1.6, c2, 23.8, 2.6), mat=star, tag="star")
        a2, c2 = X(9.6, 11.6)
        part.add("planet", (a2, 24.6, 2.2, c2, 26.6, 3.0), mat=star, tag="star")
        a2, c2 = X(10.4, 13.2)
        part.add("handle", (a2, 12, 1.6, c2, 13.4, 2.8), mat=brass, tag="brass")
        for k, (x, y) in enumerate(((4, 6), (6, 28), (11, 8))):
            a2, c2 = X(x - 0.6, x + 0.6)
            part.add("stud%d" % k, (a2, y - 0.6, 1.6, c2, y + 0.6, 2.2), mat=gilt, tag="gilt")

    door(_prop(b, "obs_door_a"), 1)
    door(_prop(b, "obs_door_b"), -1)
    speckle(b, copper, 0.18, 21, tags=("copper",))

    # ---- the garden gate: wrought iron the roots took, leaves in it, a pale flower or two
    def garden(part, side, low):
        def X(a, c):
            return (a, c) if side > 0 else (-c, -a)

        y0, y1 = (0, 40) if low else (40, 80)
        a, c = X(0, 1.8)
        part.add("stile_h", (a, y0, -1.0, c, y1, 1.0), mat=iron, tag="iron")
        a, c = X(22.2, 24)
        part.add("stile_f", (a, y0, -1.0, c, y1, 1.0), mat=iron, tag="iron")
        for i in range(4):
            a, c = X(5.4 + i * 4.6, 6.6 + i * 4.6)
            part.add("bar%d" % i, (a, y0, -0.6, c, y1, 0.6), mat=iron, tag="iron")
        a, c = X(0, 24)
        if low:
            part.add("rail_b", (a, 0, -1.0, c, 1.8, 1.0), mat=iron, tag="iron")
            part.add("rail_m", (a, 26, -1.0, c, 27.6, 1.0), mat=iron, tag="iron")
            # a root climbing from the ground, thick at its foot
            a, c = X(3, 6.4)
            part.add("root_foot", (a, 0, 0.6, c, 9, 2.4), mat=root_dk, tag="root")
            a, c = X(4.4, 6.2)
            part.add("root_a", (a, 8, 0.8, c, 22, 2.2), mat=root, tag="root", rot=("z", -22.5 * side, (5.3 if side > 0 else -5.3, 8, 1.5)))
            a, c = X(8, 18)
            part.add("root_b", (a, 18, 0.8, c, 19.6, 2.0), mat=root, tag="root", rot=("z", 22.5 * side, (8 if side > 0 else -8, 18.8, 1.4)))
            for k, (x, y) in enumerate(((7, 12), (12, 21), (17, 15), (3, 30))):
                a, c = X(x - 1.4, x + 1.4)
                part.add("leaf%d" % k, (a, y - 1.0, 1.0, c, y + 1.0, 2.4), mat=leaf_ if k % 2 else leaf_dk, tag="leaf")
        else:
            part.add("rail_t", (a, 76.4, -1.0, c, 78.2, 1.0), mat=iron, tag="iron")
            for i in range(4):
                a, c = X(5.0 + i * 4.6, 7.0 + i * 4.6)
                part.add("finial%d" % i, (a, 78.2, -0.6, c, 80, 0.6), mat=iron_hi, tag="iron")
            # the curl at the meeting edge, half of the seed medallion in it
            a, c = X(16, 24)
            part.add("curl_t", (a, 60, -0.8, c, 61.4, 0.8), mat=iron, tag="iron")
            part.add("curl_b", (a, 48, -0.8, c, 49.4, 0.8), mat=iron, tag="iron")
            a, c = X(16, 17.4)
            part.add("curl_s", (a, 48, -0.8, c, 61.4, 0.8), mat=iron, tag="iron")
            a, c = X(20.4, 24)
            part.add("seed", (a, 51.6, 0.8, c, 57.8, 2.4), mat=amber, tag="seed")
            # the root's top: it reached the rail and went on
            a, c = X(2.4, 4.2)
            part.add("root_c", (a, 40, 0.8, c, 58, 2.2), mat=root, tag="root", rot=("z", -22.5 * side, (3.3 if side > 0 else -3.3, 40, 1.5)))
            a, c = X(6, 14)
            part.add("root_d", (a, 64, 0.8, c, 65.6, 2.0), mat=root, tag="root", rot=("z", -22.5 * side, (10 if side > 0 else -10, 64.8, 1.4)))
            for k, (x, y) in enumerate(((8, 45), (4, 60), (12, 68), (9, 74), (14, 63))):
                a, c = X(x - 1.4, x + 1.4)
                part.add("leaf%d" % k, (a, y - 1.0, 1.0, c, y + 1.0, 2.4), mat=leaf_dk if k % 2 else leaf_, tag="leaf")
            a, c = X(11.2, 12.8)
            part.add("flower", (a, 70.2, 2.2, c, 71.8, 3.0), mat=petal, tag="petal")

    for name, side, low in (("garden_a_low", 1, True), ("garden_a_up", 1, False),
                            ("garden_b_low", -1, True), ("garden_b_up", -1, False)):
        garden(_prop(b, name), side, low)

    # ---- the arch on the garden wall: the Last Seed in an iron ring, a root holding it
    c_ = _prop(b, "garden_crown")
    c_.add("foot_l", (14, 0, -1.4, 18, 1.6, 1.4), mat=stone, tag="stone")
    c_.add("foot_r", (-18, 0, -1.4, -14, 1.6, 1.4), mat=stone, tag="stone")
    c_.add("post_l", (15.2, 1.6, -0.8, 16.8, 15.6, 0.8), mat=iron, tag="iron")
    c_.add("post_r", (-16.8, 1.6, -0.8, -15.2, 15.6, 0.8), mat=iron, tag="iron")
    c_.add("bar", (-16.8, 14, -0.8, 16.8, 15.6, 0.8), mat=iron, tag="iron")
    c_.add("step_a", (-12, 15.6, -0.8, 12, 17.2, 0.8), mat=iron, tag="iron")
    c_.add("step_b", (-8, 17.2, -0.8, 8, 18.8, 0.8), mat=iron, tag="iron")
    c_.add("step_c", (-4, 18.8, -0.8, 4, 20.4, 0.8), mat=iron, tag="iron")
    for k, x in enumerate((-15.2 + 4.2 * i for i in range(8))):
        if abs(x + 0.8) > 5.5:
            c_.add("pick%d" % k, (x + 0.2, 15.6, -0.4, x + 1.4, 17.4 if abs(x) > 11 else 19, 0.4), mat=iron_hi, tag="iron")
    # the medallion hangs under the bar, the Last Seed in it, a root reaching for it from the left post
    c_.add("ring_t", (-4, 12.6, -0.8, 4, 14, 0.8), mat=iron_hi, tag="iron")
    c_.add("ring_b", (-4, 4, -0.8, 4, 5.4, 0.8), mat=iron_hi, tag="iron")
    c_.add("ring_l", (2.6, 5.4, -0.8, 4, 12.6, 0.8), mat=iron_hi, tag="iron")
    c_.add("ring_r", (-4, 5.4, -0.8, -2.6, 12.6, 0.8), mat=iron_hi, tag="iron")
    c_.add("seed", (-2, 6.2, -1.2, 2, 11.8, 1.2), mat=amber, tag="seed")
    c_.add("root", (4, 7.6, -0.6, 15.2, 9, 0.6), mat=root, tag="root")
    c_.add("root_up", (11, 9, -0.6, 12.4, 14, 0.6), mat=root, tag="root")
    c_.add("leaf_a", (6, 9, -0.4, 8.6, 10.6, 1.6), mat=leaf_, tag="leaf")
    c_.add("leaf_b", (12.4, 12, -0.4, 15, 13.4, 1.6), mat=leaf_dk, tag="leaf")
    c_.add("leaf_c", (-9, 15.6, -0.4, -6.4, 17, 1.6), mat=leaf_, tag="leaf")
    c_.add("flower", (-14, 15.6, 0.6, -12.6, 17, 1.6), mat=petal, tag="petal")
    glow(b, ("seed", "star"), 0.3)
    speckle(b, iron_hi, 0.08, 23, tags=("iron",))
    speckle(b, root_dk, 0.2, 25, tags=("root",))
    return b


def all_gates():
    return [gates(), gatework()]
