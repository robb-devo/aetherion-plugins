"""Draws a few species in the middle of their gait, with the same bone turns Gaits.java gives them, to check that a
new body plan holds together when it moves (legs swing about the hips, wings about the shoulders, tails bend the
right way). No server needed.

    python posecheck.py <out.png> [px]
"""
import sys

from PIL import Image

import forge
import render
import build


def poses():
    out = []
    out.append(("zombie", "walk", {"leg_l": (30, 0, 0), "leg_r": (-30, 0, 0), "arm_l": (-24, 0, 0), "arm_r": (24, 0, 0),
                                   "body": (0, 4, 0)}))
    out.append(("iron_golem", "walk", {"leg_l": (22, 0, 0), "leg_r": (-22, 0, 0), "arm_l": (-24, 0, -4), "arm_r": (24, 0, 4),
                                       "body": (0, 7, 0)}))
    spider = {}
    for i in range(4):
        for s, name in ((0, "l"), (1, "r")):
            up = ((i + s) % 2) == 0
            sign = 1 if s == 0 else -1
            spider["leg_%s%d" % (name, i)] = (0, 24 if up else -24, sign * (12 if up else 0))
    out.append(("cave_spider", "scuttle", spider))
    out.append(("turtle", "crawl", {"leg_fl": (26, 15, 0), "leg_br": (26, 15, 0), "leg_fr": (-26, 15, 0), "leg_bl": (-26, 15, 0)}))
    out.append(("shroomling", "waddle", {"leg_l": (22, 0, 0), "leg_r": (-22, 0, 0), "arm_l": (-24, 0, -12), "arm_r": (24, 0, 12),
                                         "head": (0, 0, -6)}))
    out.append(("forest_spirit", "drift", {"wisp0": (-28, 0, 8), "wisp1": (-12, 0, -4), "wisp2": (-20, 0, 6),
                                           "arm_l": (38, 0, -8), "arm_r": (32, 0, 8)}))
    out.append(("hawk", "soar up", {"wing_l": (0, -4, 32), "wing_r": (0, 4, -32), "wing_l2": (0, 0, 16), "wing_r2": (0, 0, -16)}))
    out.append(("hawk", "soar down", {"wing_l": (0, -4, -20), "wing_r": (0, 4, 20), "wing_l2": (0, 0, -14), "wing_r2": (0, 0, 14)}))
    out.append(("allay", "flutter", {"wing_l": (0, 0, 55), "wing_r": (0, 0, -55)}))
    out.append(("dolphin", "porpoise", {"tail0": (22, 0, 0), "tail1": (16, 0, 0), "tailfin": (-12, 0, 0)}))
    out.append(("cod", "swim", {"tail0": (0, 24, 0), "tailfin": (0, 30, 0), "body": (0, -4, 0)}))
    fly = {"wing_l": (0, 0, 46), "wing_r": (0, 0, -46), "wing_l2": (0, -4, 26), "wing_r2": (0, 4, -26),
           "neck0": (-16, 0, 0), "neck1": (10, 0, 0), "jaw": (-20, 0, 0)}
    for leg in ("leg_fl", "leg_fr", "leg_bl", "leg_br"):
        fly[leg] = (-62, 0, 0)
    for i in range(5):
        fly["tail%d" % i] = (5, 8 if i % 2 else -6, 0)
    out.append(("fire_dragon", "flying, stroke up", fly))
    down = dict(fly)
    down.update({"wing_l": (0, -10, -34), "wing_r": (0, 10, 34), "wing_l2": (0, -4, -24), "wing_r2": (0, 4, 24)})
    out.append(("fire_dragon", "flying, stroke down", down))
    fold = {"wing_l": (0, 92, 30), "wing_r": (0, -92, -30), "wing_l2": (0, 150, -20), "wing_r2": (0, -150, 20),
            "leg_fl": (20, 0, 0), "leg_br": (20, 0, 0), "leg_fr": (-20, 0, 0), "leg_bl": (-20, 0, 0)}
    out.append(("fire_dragon", "walking, wings folded", fold))
    wave = {}
    for i in range(11):
        k = 0.4 + i / 11.0
        import math
        ph = 1.0 - i * 0.62
        wave["seg%d" % i] = (math.cos(ph * 0.5 + 0.7) * 10 * k, math.cos(ph) * 22 * k, 0)
    wave["jaw"] = (-25, 0, 0)
    out.append(("aetherion", "wave", wave))
    return out


def main():
    path = sys.argv[1]
    px = int(sys.argv[2]) if len(sys.argv) > 2 else 6
    wanted = poses()
    bodies = {b.id: b for b in build.bodies({w[0] for w in wanted})}
    for b in bodies.values():
        forge.shade(b)
    rows = []
    for sid, label, pose in wanted:
        b = bodies[sid]
        a = render.render(b, yaw=-35.0, pitch=16.0, px=px, pose=pose)
        c = render.render(b, yaw=-90.0, pitch=8.0, px=px, pose=pose)
        d = render.render(b, yaw=0.0, pitch=10.0, px=px, pose=pose)
        rows.append((sid + ": " + label, [a, c, d]))
    w = max(sum(i.size[0] for i in imgs) + 20 * len(imgs) for _, imgs in rows)
    h = sum(max(i.size[1] for i in imgs) + 14 for _, imgs in rows)
    sheet = Image.new("RGBA", (w, h), (46, 52, 64, 255))
    from PIL import ImageDraw
    draw = ImageDraw.Draw(sheet)
    y = 0
    for label, imgs in rows:
        x = 0
        rh = max(i.size[1] for i in imgs)
        for i in imgs:
            sheet.alpha_composite(i.convert("RGBA"), (x, y + 12))
            x += i.size[0] + 20
        draw.text((4, y), label, fill=(230, 230, 230, 255))
        y += rh + 14
    sheet.save(path)
    print(path, sheet.size)


if __name__ == "__main__":
    main()
