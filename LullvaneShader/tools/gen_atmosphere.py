#!/usr/bin/env python3
"""Generates the Aetherion Atmosphere Controller (custom uniforms) for shaders.properties.

Every district of the live Origin hub (origin.yml circles), the Ankerhold hub proposal, the four
Eldervale skill isles and the seven forage groves is mapped to an *archetype* (HARBOUR, CAPITAL,
CRAGS ...). Each archetype is a row of look parameters. Iris evaluates the blend every frame on
the CPU from the camera position, so the GPU only ever reads ~25 ready-made uniforms.

Edit the tables below, run:  python gen_atmosphere.py > ../shaders/atmosphere.properties.inc
and paste (or let build_pack.py splice) the output into shaders.properties.
"""
import math
import sys

# ----------------------------------------------------------------------------------- archetypes
SCALARS = ["fogDensity", "fogHeight", "fogFalloff", "haze", "sat", "contrast", "bloom", "glow",
           "wet", "wind", "heat", "snowCover", "cave", "perf"]
VEC3 = ["fogTint", "gain", "lift", "waterAbsorb", "waterScatter", "skyTint"]
VEC4 = ["motesA", "motesB"]  # A = petals spores fireflies ash   B = snow embers pollen wisps

GENERIC = dict(
    fogDensity=0.0016, fogHeight=70.0, fogFalloff=0.035, haze=0.35, sat=1.0, contrast=1.0,
    bloom=1.0, glow=1.0, wet=0.0, wind=0.45, heat=0.0, snowCover=0.0, cave=0.5, perf=1.0,
    fogTint=(1.0, 1.0, 1.0), gain=(1.0, 1.0, 1.0), lift=(0.0, 0.0, 0.0),
    waterAbsorb=(0.30, 0.075, 0.050), waterScatter=(0.010, 0.032, 0.040), skyTint=(1.0, 1.0, 1.0),
    motesA=(0.0, 0.0, 0.0, 0.0), motesB=(0.0, 0.0, 0.0, 0.0),
)

HARBOUR_WATER = dict(waterAbsorb=(0.26, 0.060, 0.045), waterScatter=(0.012, 0.050, 0.055))

ARCH = {
    # salt air, sea fog hugging the water (thickest at dawn), wet piers, cool grade
    "HARBOUR": dict(fogDensity="0.0032 * (1.0 + 2.6 * ae_morning + 0.6 * ae_night)", fogHeight=67.0, fogFalloff=0.07,
                    haze=0.65, fogTint=(0.92, 0.97, 1.0), gain=(0.97, 1.0, 1.04), lift=(0.0, 0.004, 0.010),
                    sat=0.97, contrast=1.02, bloom=1.05, glow="1.15 + 0.35 * ae_night", wet=0.35, wind=0.7,
                    skyTint=(0.96, 1.0, 1.04), perf=0.9, **HARBOUR_WATER),
    "SEAWATCH": dict(fogDensity="0.0025 * (1.0 + 1.5 * ae_morning)", fogHeight=63.0, fogFalloff=0.06, haze=0.55,
                     fogTint=(0.93, 0.97, 1.0), gain=(0.98, 1.0, 1.03), wet=0.2, wind=0.95, perf=1.0, **HARBOUR_WATER),
    # clean daylight, warm stone, lanterns at dusk, cherry petals by day
    "CAPITAL": dict(fogDensity=0.0016, fogHeight=72.0, fogFalloff=0.04, haze=0.2, gain=(1.04, 1.0, 0.95),
                    lift=(0.006, 0.003, 0.0), sat=1.04, contrast=1.03, glow="1.05 + 0.45 * ae_dusk + 0.25 * ae_night",
                    motesA=(0.22, 0.0, 0.0, 0.0), motesB=(0.0, 0.0, 0.10, 0.0), wind=0.4, perf=0.6),
    "SKYREACH": dict(fogDensity=0.0010, fogHeight=95.0, haze=0.15, gain=(0.98, 1.0, 1.03), sat=1.02, contrast=1.05,
                     wind=1.0, skyTint=(0.95, 1.0, 1.06), perf=1.0),
    "ORE_RIDGE": dict(fogDensity=0.0040, fogHeight=82.0, haze=0.5, fogTint=(1.0, 0.92, 0.82), gain=(1.03, 0.99, 0.94),
                      contrast=1.06, glow=1.25, motesA=(0.0, 0.0, 0.0, 0.15), motesB=(0.0, 0.12, 0.0, 0.0), cave=0.8,
                      heat=0.08, perf=0.9),
    # soft green canopy, cool fog pockets, fireflies dusk -> night
    "WOODS": dict(fogDensity=0.0035, fogHeight=76.0, fogFalloff=0.045, haze=0.7, fogTint=(0.88, 1.0, 0.92),
                  gain=(0.97, 1.02, 0.96), lift=(0.0, 0.005, 0.002), sat=1.03, glow=1.1,
                  motesA=(0.0, 0.0, 0.85, 0.0), motesB=(0.0, 0.0, 0.15, 0.12), wind=0.5, perf=0.8),
    "MEADOW": dict(fogDensity=0.0022, fogHeight=70.0, haze=0.3, gain=(1.04, 1.02, 0.95), lift=(0.004, 0.003, 0.0),
                   sat=1.06, contrast=0.98, bloom=1.1, motesA=(0.25, 0.0, 0.35, 0.0), motesB=(0.0, 0.0, 0.40, 0.0),
                   wind=0.55),
    "BLOOM": dict(fogDensity=0.0022, fogHeight=70.0, haze=0.3, gain=(1.05, 1.0, 1.0), lift=(0.008, 0.004, 0.006),
                  sat=1.07, bloom=1.1, motesA=(0.85, 0.0, 0.25, 0.0), motesB=(0.0, 0.0, 0.30, 0.0), wind=0.7,
                  skyTint=(1.03, 0.99, 1.02)),
    # bioluminescent night: cyan glow, spores in the air - a festival after dark
    "CRAGS": dict(fogDensity="0.0045 + 0.0030 * ae_night", fogHeight=125.0, fogFalloff=0.03, haze=0.6,
                  fogTint=(0.75, 0.95, 1.0), gain=(0.96, 1.0, 1.06), lift=(0.0, 0.006, 0.012), sat=1.10,
                  contrast=1.06, bloom="1.2 + 0.45 * ae_night", glow="1.3 + 1.0 * ae_night",
                  motesA=(0.0, 0.9, 0.2, 0.0), motesB=(0.0, 0.0, 0.0, 0.15), skyTint=(0.95, 1.0, 1.08), cave=0.6),
    # dry haze, bone dust, sickly grade - hostile. Rite beams (magenta -> cyan) bloom through it
    "WASTES": dict(fogDensity=0.0045, fogHeight=96.0, fogFalloff=0.02, haze=0.55, fogTint=(1.0, 0.93, 0.78),
                   gain=(1.02, 1.0, 0.86), lift=(0.012, 0.010, 0.0), sat=0.86, contrast=1.08, bloom=1.15, glow=1.2,
                   motesA=(0.0, 0.0, 0.0, 0.7), heat=0.2, wind=0.6, skyTint=(1.04, 1.0, 0.88), perf=0.9),
    "ARENA": dict(fogDensity=0.0030, fogHeight=76.0, haze=0.4, fogTint=(1.0, 0.95, 0.85), gain=(1.05, 1.0, 0.94),
                  sat=1.04, contrast=1.06, motesA=(0.0, 0.0, 0.0, 0.25), glow=1.1, heat=0.1),
    # ---- Foraging Eldervale groves
    "FROSTPINE": dict(fogDensity=0.0040, fogHeight=150.0, fogFalloff=0.03, haze=0.5, fogTint=(0.9, 0.95, 1.0),
                      gain=(0.95, 1.0, 1.06), lift=(0.005, 0.008, 0.014), sat=0.92, contrast=1.03,
                      motesB=(0.70, 0.0, 0.0, 0.0), snowCover=0.8, wind=0.7, skyTint=(0.94, 0.98, 1.06), perf=0.6),
    "BLOSSOM": dict(fogDensity=0.0025, fogHeight=240.0, haze=0.3, gain=(1.05, 1.0, 1.0), lift=(0.008, 0.004, 0.006),
                    sat=1.07, bloom=1.1, motesA=(1.0, 0.0, 0.0, 0.0), motesB=(0.0, 0.0, 0.3, 0.0), wind=1.1,
                    skyTint=(1.03, 0.99, 1.02), perf=0.6),
    "SUNSCAR": dict(fogDensity=0.0018, fogHeight=200.0, haze=0.25, fogTint=(1.0, 0.9, 0.75), gain=(1.07, 1.0, 0.88),
                    lift=(0.01, 0.006, 0.0), sat=1.05, contrast=1.06, heat=0.6, motesA=(0.0, 0.0, 0.0, 0.2),
                    wind=0.6, skyTint=(1.04, 1.0, 0.92), perf=0.7),
    "ELDERWOOD": dict(fogDensity=0.0040, fogHeight=106.0, haze=0.5, gain=(0.99, 1.02, 0.98), sat=1.02,
                      motesA=(0.0, 0.0, 0.5, 0.0), motesB=(0.0, 0.0, 0.25, 0.0), wet=0.15, wind=0.5, perf=0.6),
    "GLOAMWOOD": dict(fogDensity=0.0110, fogHeight=118.0, fogFalloff=0.05, haze=0.8, fogTint=(0.80, 0.90, 0.86),
                      gain=(0.94, 1.0, 1.0), lift=(0.004, 0.008, 0.008), sat=0.92, contrast=1.05, bloom=1.2, glow=1.35,
                      motesA=(0.0, 0.2, 0.6, 0.0), motesB=(0.0, 0.0, 0.0, 0.7), cave=0.7, perf=0.5),
    "BRINEFALL": dict(fogDensity=0.0075, fogHeight=235.0, fogFalloff=0.03, haze=0.7, fogTint=(0.85, 0.97, 0.92),
                      gain=(0.96, 1.02, 0.99), sat=1.02, wet=0.6, motesA=(0.0, 0.0, 0.3, 0.0),
                      motesB=(0.0, 0.0, 0.0, 0.2), waterAbsorb=(0.28, 0.12, 0.18), waterScatter=(0.03, 0.05, 0.025),
                      wind=0.4, perf=0.5),
    "CANOPY": dict(fogDensity=0.0060, fogHeight=300.0, haze=0.6, fogTint=(0.88, 1.0, 0.88), gain=(0.97, 1.03, 0.95),
                   sat=1.08, wet=0.3, motesA=(0.0, 0.0, 0.35, 0.0), motesB=(0.0, 0.0, 0.25, 0.0), wind=0.6, perf=0.5),
    # ---- other Eldervale isles
    "MINE_ISLE": dict(fogDensity=0.0035, fogHeight=96.0, haze=0.45, fogTint=(1.0, 0.94, 0.86), gain=(1.02, 1.0, 0.96),
                      contrast=1.05, glow=1.25, motesA=(0.0, 0.0, 0.0, 0.25), cave=1.0, perf=0.8),
    "EMBERSEAM": dict(fogDensity=0.0060, fogHeight=70.0, haze=0.6, fogTint=(1.0, 0.70, 0.45), gain=(1.10, 0.98, 0.85),
                      lift=(0.015, 0.004, 0.0), contrast=1.10, bloom=1.35, glow=1.6, heat=0.8,
                      motesA=(0.0, 0.0, 0.0, 0.3), motesB=(0.0, 0.9, 0.0, 0.0), cave=1.0, perf=0.8),
    "FISHING": dict(fogDensity="0.0040 + 0.0030 * ae_night", fogHeight=96.0, fogFalloff=0.05, haze=0.5,
                    fogTint=(0.9, 0.97, 1.0), gain=(0.98, 1.0, 1.03), sat=1.05, bloom=1.1, glow=1.15, wet=0.3,
                    waterAbsorb=(0.34, 0.10, 0.07), waterScatter=(0.008, 0.022, 0.036),
                    motesA=(0.0, 0.0, 0.25, 0.0), motesB=(0.0, 0.0, 0.0, 0.15), perf=0.9),
    "FARM_ISLE": dict(fogDensity=0.0022, fogHeight=96.0, haze=0.3, gain=(1.04, 1.02, 0.95), sat=1.06, contrast=0.98,
                      bloom=1.1, motesA=(0.2, 0.0, 0.35, 0.0), motesB=(0.0, 0.0, 0.45, 0.0), wind=0.55),
}

# ----------------------------------------------------------------------------------- geography
# live Origin hub (AetherionHub origin.yml districts: circles "x z r", min-y / max-y)
ORIGIN = [
    ("skyreach", "SKYREACH", ["-30 -300 115", "80 -335 55", "-150 -285 50", "0 -225 40"], {"min_y": 92}),
    ("ore_ridge", "ORE_RIDGE", ["125 -300 42", "75 -345 32"], {}),
    ("anker_harbour", "HARBOUR", ["290 -425 62", "215 -440 55", "210 -360 45", "270 -318 40", "185 -500 38"], {}),
    ("seawatch", "SEAWATCH", ["410 -410 55", "420 -520 55", "360 -565 48"], {}),
    ("capital", "CAPITAL", ["0 -55 110", "0 -192 26", "-60 70 75", "-95 140 25", "40 80 60", "-135 -40 48", "95 -110 40", "-160 20 30"], {"max_y": 120}),
    ("whisperwood", "WOODS", ["-420 -475 136", "-290 -420 95", "-175 -520 70", "-440 -300 80", "-255 -285 45"], {}),
    ("bloomfield", "BLOOM", ["-60 -540 95", "80 -570 58", "-30 -440 45"], {}),
    ("colosseum", "ARENA", ["-355 -125 64", "-288 -155 20"], {}),
    ("glowcap_crags", "CRAGS", ["-430 60 95", "-440 180 85", "-420 272 55", "-470 -60 42"], {}),
    ("clucksworth", "MEADOW", ["-230 150 88", "-275 235 52", "-165 205 48"], {}),
    ("southwood", "WOODS", ["10 235 105", "-100 272 62", "110 285 48"], {}),
    ("borderlands", "WASTES", ["280 205 165", "160 120 58", "400 300 72", "180 300 62"], {}),
    ("eastwood", "WOODS", ["385 -245 88", "360 -320 42", "400 -100 78", "330 -10 58"], {}),
]
# Ankerhold proposal (HUB_ANKERHOLD.md / ankerhold_anchors_v2.yml design coordinates)
ANKERHOLD = [
    ("harbour", "HARBOUR", ["120 10 60", "150 -20 45", "95 30 40", "168 -40 25"], {}),
    ("capital", "CAPITAL", ["-8 0 62", "10 -25 40"], {"max_y": 115}),
    ("whisperwood", "WOODS", ["90 -65 45", "120 -95 35"], {}),
    ("ore_ridge", "ORE_RIDGE", ["60 100 45", "40 150 40", "90 88 30"], {}),
    ("clucksworth", "MEADOW", ["-90 90 50", "-120 130 35", "-55 95 30"], {}),
    ("skyreach", "SKYREACH", ["-25 -95 55", "-49 -117 30"], {"min_y": 88}),
    ("borderlands", "WASTES", ["-115 -15 45", "-136 -24 30"], {}),
    ("colosseum", "ARENA", ["-161 -142 32"], {}),
]
# Eldervale isles pasted into the same `world`
FORAGE_BOX = (508, 1068, -490, 21)
GROVES = {  # grove -> anchors (x, y, z); y-aware because the Blossom Shelf sits over Gloamwood
    "FROSTPINE": [(846.5, 113, -161.5), (766.5, 112, -146.5), (820, 130, -175)],
    "BLOSSOM": [(693.5, 200, -243.5), (732.5, 199, -318.5), (700, 225, -280)],
    "SUNSCAR": [(857.5, 151, -347.5), (907.5, 151, -270.5), (880, 175, -320)],
    "ELDERWOOD": [(559.5, 90, -207.5), (698.5, 91, -132.5), (763.5, 92, -44.5)],
    "GLOAMWOOD": [(634.5, 98, -255.5), (690, 100, -285)],
    "BRINEFALL": [(921.5, 113, -186.5), (1015.5, 146, -149.5), (970.5, 120, -120)],
    "CANOPY": [(778.5, 205, -317.5), (800, 250, -420), (730, 240, -400)],
}
MINE_BOX = (-98, 192, 417, 703)
EMBERSEAM = [(56, 15, 505), (13, 14, 648), (-30, 13, 603)]
FISH_BOX = (-775, -415, -805, -455)
FARM_BOX = (-481, -107, 420, 782)
EXILE_SPAWN = (162.5, 6.5)

# forage weather tables (AetherionForaging IsleWeatherService defaults), per phase M D E N
WEATHER = {
    "BRINEFALL": [[("FOG", 50), ("CLEAR", 30), ("DRIZZLE", 20)], [("FOG", 25), ("CLEAR", 40), ("DRIZZLE", 25), ("RAIN", 10)],
                  [("FOG", 40), ("DRIZZLE", 30), ("CLEAR", 30)], [("FOG", 45), ("CLEAR", 35), ("RAIN", 20)]],
    "FROSTPINE": [[("SNOW", 60), ("CLEAR", 25), ("WINDY", 15)], [("SNOW", 60), ("CLEAR", 30), ("WINDY", 10)],
                  [("SNOW", 60), ("CLEAR", 20), ("WINDY", 20)], [("SNOW", 65), ("CLEAR", 20), ("WINDY", 15)]],
    "SUNSCAR": [[("CLEAR", 70), ("WINDY", 25), ("DRIZZLE", 5)], [("CLEAR", 75), ("WINDY", 25)],
                [("CLEAR", 60), ("WINDY", 35), ("DRIZZLE", 5)], [("CLEAR", 70), ("WINDY", 30)]],
    "ELDERWOOD": [[("CLEAR", 60), ("FOG", 20), ("DRIZZLE", 20)], [("CLEAR", 70), ("DRIZZLE", 20), ("RAIN", 10)],
                  [("CLEAR", 45), ("FOG", 35), ("DRIZZLE", 20)], [("CLEAR", 55), ("FOG", 30), ("RAIN", 15)]],
    "BLOSSOM": [[("CLEAR", 65), ("FOG", 20), ("DRIZZLE", 15)], [("CLEAR", 75), ("DRIZZLE", 20), ("RAIN", 5)],
                [("CLEAR", 50), ("FOG", 35), ("DRIZZLE", 15)], [("CLEAR", 60), ("FOG", 30), ("DRIZZLE", 10)]],
    "CANOPY": [[("DRIZZLE", 35), ("FOG", 25), ("CLEAR", 25), ("RAIN", 15)], [("CLEAR", 40), ("DRIZZLE", 30), ("RAIN", 20), ("FOG", 10)],
               [("RAIN", 30), ("DRIZZLE", 30), ("FOG", 25), ("CLEAR", 15)], [("RAIN", 25), ("FOG", 35), ("DRIZZLE", 25), ("CLEAR", 15)]],
    "GLOAMWOOD": [[("FOG", 40), ("CLEAR", 40), ("DRIZZLE", 20)], [("CLEAR", 50), ("FOG", 30), ("DRIZZLE", 20)],
                  [("FOG", 50), ("CLEAR", 30), ("RAIN", 20)], [("FOG", 55), ("CLEAR", 25), ("RAIN", 20)]],
}
SIGNATURE = {  # GROVE_WEATHER = 1: a fixed, cheap mood per grove (fog, rain, snow, wind)
    "FROSTPINE": (0.0, 0.0, 0.6, 0.3), "BLOSSOM": (0.0, 0.0, 0.0, 1.0), "SUNSCAR": (0.0, 0.0, 0.0, 0.4),
    "ELDERWOOD": (0.15, 0.20, 0.0, 0.0), "GLOAMWOOD": (1.0, 0.0, 0.0, 0.0), "BRINEFALL": (0.45, 0.35, 0.0, 0.0),
    "CANOPY": (0.2, 0.35, 0.0, 0.0),
}

SMOOTH = 25  # Iris smooth() fade "time": half-life = 0.1 * value seconds


def f(x):
    if isinstance(x, str):
        return "(" + x + ")"
    s = ("%.6f" % float(x)).rstrip("0")
    if s.endswith("."):
        s += "0"
    if s.startswith("-"):
        return "(" + s + ")"
    return s


def mx(items):
    items = list(items)
    if len(items) == 1:
        return items[0]
    return "max(%s, %s)" % (items[0], mx(items[1:]))


def circle(x, z, r, fade=22.0):
    return "clamp((%s - sqrt((ae_px - %s) * (ae_px - %s) + (ae_pz - %s) * (ae_pz - %s))) / %s + 0.5, 0.0, 1.0)" % (
        f(r), f(x), f(x), f(z), f(z), f(fade))


def soft_box(x0, x1, z0, z1, fade=30.0):
    return ("clamp((ae_px - %s) / %s, 0.0, 1.0) * clamp((%s - ae_px) / %s, 0.0, 1.0) * "
            "clamp((ae_pz - %s) / %s, 0.0, 1.0) * clamp((%s - ae_pz) / %s, 0.0, 1.0)") % (
        f(x0 - fade * 0.5), f(fade), f(x1 + fade * 0.5), f(fade), f(z0 - fade * 0.5), f(fade), f(z1 + fade * 0.5), f(fade))


def district_lines(districts, prefix):
    out = []
    for name, arch, circles, opts in districts:
        terms = []
        for c in circles:
            x, z, r = [float(v) for v in c.split()]
            terms.append(circle(x, z, r))
        expr = mx(terms)
        if "min_y" in opts:
            expr = "%s * clamp((ae_py - %s) / 12.0 + 0.5, 0.0, 1.0)" % (expr, f(opts["min_y"]))
        if "max_y" in opts:
            expr = "%s * clamp((%s - ae_py) / 12.0 + 0.5, 0.0, 1.0)" % (expr, f(opts["max_y"]))
        out.append(("%s_%s" % (prefix, name), arch, expr))
    return out


def emit():
    L = []
    A = L.append
    A("# ===================================================================== AETHERION ATMOSPHERE CONTROLLER")
    A("# generated by tools/gen_atmosphere.py - edit the tables there, not here")
    A("variable.float.ae_px = cameraPosition.x")
    A("variable.float.ae_py = cameraPosition.y")
    A("variable.float.ae_pz = cameraPosition.z")
    A("variable.float.ae_sunH = sin(sunAngle * 6.2831853)")
    A("variable.float.ae_sunC = cos(sunAngle * 6.2831853)")
    A("variable.float.ae_night = clamp(0.15 - ae_sunH * 4.0, 0.0, 1.0)")
    A("variable.float.ae_band = clamp(1.0 - abs(ae_sunH) * 5.0, 0.0, 1.0)")
    A("variable.float.ae_dusk = ae_band * clamp(-ae_sunC * 2.0, 0.0, 1.0)")
    A("variable.float.ae_morning = clamp(1.0 - abs(ae_sunH - 0.3) * 2.5, 0.0, 1.0) * clamp(ae_sunC * 3.0, 0.0, 1.0)")

    hub = {0: district_lines(ORIGIN, "o"), 1: district_lines(ANKERHOLD, "k")}
    isle = []
    forage = soft_box(*FORAGE_BOX)
    A("variable.float.ae_forage = " + forage)
    # groves: gaussian falloff from the nearest anchor of each grove (y counts double), normalised
    for g, anchors in GROVES.items():
        ds = ["((ae_px - %s) * (ae_px - %s) + 4.0 * (ae_py - %s) * (ae_py - %s) + (ae_pz - %s) * (ae_pz - %s))" % (
            f(x), f(x), f(y), f(y), f(z), f(z)) for x, y, z in anchors]
        dmin = _minall(ds)
        A("variable.float.g_%s = exp(-0.5 * %s / 2500.0) + 0.00001" % (g.lower(), dmin))
    A("variable.float.g_sum = " + " + ".join("g_" + g.lower() for g in GROVES))
    for g in GROVES:
        isle.append(("i_" + g.lower(), g, "ae_forage * g_%s / g_sum" % g.lower()))
    mine = soft_box(*MINE_BOX)
    A("variable.float.ae_mine = " + mine)
    ember = mx(["clamp((24.0 - sqrt((ae_px - %s) * (ae_px - %s) + 1.8 * (ae_py - %s) * (ae_py - %s) + (ae_pz - %s) * (ae_pz - %s))) / 10.0, 0.0, 1.0)" % (
        f(x), f(x), f(y), f(y), f(z), f(z)) for x, y, z in EMBERSEAM])
    A("variable.float.ae_ember = ae_mine * " + ember)
    isle.append(("i_mine", "MINE_ISLE", "ae_mine * (1.0 - ae_ember)"))
    isle.append(("i_ember", "EMBERSEAM", "ae_ember"))
    isle.append(("i_fish", "FISHING", soft_box(*FISH_BOX)))
    isle.append(("i_farm", "FARM_ISLE", soft_box(*FARM_BOX)))

    archs = list(ARCH)
    A("#if HUB_LAYOUT == 1")
    _emit_districts(A, hub[1])
    A("#else")
    _emit_districts(A, hub[0])
    A("#endif")
    for name, arch, expr in isle:
        A("variable.float.%s = %s" % (name, expr))

    # archetype weights
    for a in archs:
        members = [n for n, ar, _ in hub[0] if ar == a]
        members_k = [n for n, ar, _ in hub[1] if ar == a]
        members_i = [n for n, ar, _ in isle if ar == a]
        hub_o = mx(members) if members else "0.0"
        hub_k = mx(members_k) if members_k else "0.0"
        terms = []
        A("#if HUB_LAYOUT == 1")
        A("variable.float.w_%s = %s" % (a.lower(), mx([hub_k] + members_i) if members_i else hub_k))
        A("#else")
        A("variable.float.w_%s = %s" % (a.lower(), mx([hub_o] + members_i) if members_i else hub_o))
        A("#endif")
    A("variable.float.w_sum = " + " + ".join("w_" + a.lower() for a in archs))
    A("variable.float.w_gen = clamp(1.0 - w_sum, 0.0, 1.0)")
    A("variable.float.w_tot = w_sum + w_gen + 0.0001")

    # grove weather simulation
    _emit_weather(A)

    def blended(param, comp=None):
        def val(row):
            v = row.get(param, GENERIC[param])
            if comp is not None:
                v = v[comp]
            return v
        terms = ["w_%s * %s" % (a.lower(), f(val(ARCH[a]))) for a in archs]
        terms.append("w_gen * %s" % f(val(GENERIC)))
        return "(%s) / w_tot" % " + ".join(terms)

    for p in SCALARS:
        A("variable.float.p_%s = %s" % (p, blended(p)))
    for p in VEC3:
        for i, c in enumerate("xyz"):
            A("variable.float.p_%s_%s = %s" % (p, c, blended(p, i)))
    for p in VEC4:
        for i, c in enumerate("xyzw"):
            A("variable.float.p_%s_%s = %s" % (p, c, blended(p, i)))

    S = SMOOTH
    sm = lambda e: "smooth(%s, %d, %d)" % (e, S, S)
    A("uniform.float.aeFogDensity = " + sm("p_fogDensity + 0.010 * ae_wFog + 0.003 * ae_wRain"))
    A("uniform.float.aeFogHeight = " + sm("p_fogHeight"))
    A("uniform.float.aeFogFalloff = " + sm("p_fogFalloff"))
    A("uniform.float.aeHaze = " + sm("clamp(p_haze + 0.3 * ae_wFog, 0.0, 1.0)"))
    A("uniform.vec3.aeFogTint = vec3(%s, %s, %s)" % tuple(sm("p_fogTint_" + c) for c in "xyz"))
    A("uniform.vec3.aeGradeGain = vec3(%s, %s, %s)" % tuple(sm("p_gain_" + c) for c in "xyz"))
    A("uniform.vec3.aeGradeLift = vec3(%s, %s, %s)" % tuple(sm("p_lift_" + c) for c in "xyz"))
    A("uniform.float.aeGradeSat = " + sm("p_sat"))
    A("uniform.float.aeGradeContrast = " + sm("p_contrast"))
    A("uniform.float.aeBloom = " + sm("p_bloom"))
    A("uniform.float.aeGlow = " + sm("p_glow"))
    A("uniform.vec4.aeMotesA = vec4(%s, %s, %s, %s)" % tuple(sm("p_motesA_" + c) for c in "xyzw"))
    A("uniform.vec4.aeMotesB = vec4(%s, %s, %s, %s)" % tuple(sm("p_motesB_" + c) for c in "xyzw"))
    A("uniform.float.aeWet = " + sm("clamp(p_wet + 0.6 * ae_wRain, 0.0, 1.0)"))
    A("uniform.float.aeWind = " + sm("p_wind + 0.8 * ae_wWind"))
    A("uniform.float.aeHeat = " + sm("p_heat"))
    A("uniform.float.aeSnowCover = " + sm("clamp(p_snowCover + 0.3 * ae_wSnow, 0.0, 1.0)"))
    A("uniform.vec3.aeWaterAbsorb = vec3(%s, %s, %s)" % tuple(sm("p_waterAbsorb_" + c) for c in "xyz"))
    A("uniform.vec3.aeWaterScatter = vec3(%s, %s, %s)" % tuple(sm("p_waterScatter_" + c) for c in "xyz"))
    A("uniform.float.aeCave = " + sm("p_cave"))
    A("uniform.vec3.aeSkyTint = vec3(%s, %s, %s)" % tuple(sm("p_skyTint_" + c) for c in "xyz"))
    A("uniform.float.aePerf = " + sm("p_perf"))
    A("uniform.float.aeRainSim = smooth(ae_wRain, 60, 60)")
    A("uniform.float.aeSnowSim = smooth(ae_wSnow, 60, 60)")
    # after real rain (world or grove weather) a rainbow may show: builds while it rains, fades over minutes after
    A("uniform.float.aeRainbow = smooth(if(max(rainStrength, ae_wRain) > 0.5, 1.0, 0.0), 25, 70)")
    # the server froze this player's clock (setPlayerTime(t, false)): boss stages, mines, exile
    A("variable.float.ae_tSm = smooth(worldTime * 1.0, 10, 10)")
    A("uniform.float.aeTimeFrozen = smooth(if(abs(worldTime * 1.0 - ae_tSm) < 3.0, 1.0, 0.0), 20, 5)")
    # optional exact look codes: setPlayerTime((900000 + 8k) * 24000 + t, false)
    A("uniform.float.aeLookCode = if(worldDay >= 900000 && worldDay < 900072, floor((worldDay - 900000) / 8.0), -1.0)")
    A("variable.float.ae_exD = sqrt((ae_px - %s) * (ae_px - %s) + (ae_pz - %s) * (ae_pz - %s))" % (
        f(EXILE_SPAWN[0]), f(EXILE_SPAWN[0]), f(EXILE_SPAWN[1]), f(EXILE_SPAWN[1])))
    A("uniform.float.aeExileVeil = smooth(clamp((ae_exD - 45.0) / 160.0, 0.0, 1.0), 40, 40)")
    return "\n".join(L) + "\n"


def _minall(items):
    if len(items) == 1:
        return items[0]
    return "min(%s, %s)" % (items[0], _minall(items[1:]))


def _emit_districts(A, lines):
    for name, arch, expr in lines:
        A("variable.float.%s = %s" % (name, expr))


def _emit_weather(A):
    A("#if GROVE_WEATHER == 2")
    A("variable.float.ae_phase = if(worldTime < 2000, 0.0, worldTime < 10000, 1.0, worldTime < 13000, 2.0, 3.0)")
    A("variable.float.ae_bucket = worldDay * 10.0 + floor(worldTime / 2400.0)")
    A("variable.float.ae_roll = frac(sin(ae_bucket * 12.9898 + 4.1414) * 43758.5453)")
    kinds = ["FOG", "RAIN", "DRIZZLE", "SNOW", "WINDY"]
    for g, phases in WEATHER.items():
        for k in kinds:
            per_phase = []
            for table in phases:
                total = float(sum(w for _, w in table))
                acc = 0.0
                rng = None
                for kind, w in table:
                    a, b = acc / total, (acc + w) / total
                    if kind == k:
                        rng = (a, b)
                    acc += w
                per_phase.append("0.0" if rng is None else "if(ae_roll >= %s && ae_roll < %s, 1.0, 0.0)" % (f(rng[0]), f(rng[1])))
            A("variable.float.k_%s_%s = if(ae_phase < 0.5, %s, ae_phase < 1.5, %s, ae_phase < 2.5, %s, %s)" % (
                g.lower(), k.lower(), *per_phase))
    gw = lambda g: "i_" + g.lower()
    A("variable.float.ae_wFog = " + " + ".join("%s * k_%s_fog" % (gw(g), g.lower()) for g in WEATHER))
    A("variable.float.ae_wRain = " + " + ".join("%s * (k_%s_rain + 0.45 * k_%s_drizzle)" % (gw(g), g.lower(), g.lower()) for g in WEATHER))
    A("variable.float.ae_wSnow = " + " + ".join("%s * k_%s_snow" % (gw(g), g.lower()) for g in WEATHER))
    A("variable.float.ae_wWind = " + " + ".join("%s * k_%s_windy" % (gw(g), g.lower()) for g in WEATHER))
    A("#elif GROVE_WEATHER == 1")
    for i, name in enumerate(["ae_wFog", "ae_wRain", "ae_wSnow", "ae_wWind"]):
        A("variable.float.%s = %s" % (name, " + ".join("%s * %s" % (gw(g), f(v[i])) for g, v in SIGNATURE.items())))
    A("#else")
    for name in ["ae_wFog", "ae_wRain", "ae_wSnow", "ae_wWind"]:
        A("variable.float.%s = 0.0" % name)
    A("#endif")


if __name__ == "__main__":
    sys.stdout.write(emit())
