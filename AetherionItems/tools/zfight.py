#!/usr/bin/env python3
"""Z-fighting inside the world props' models (round walk2, 2026-12-19, Robb: "einige props haben manchmal so ne art
flackern"). Two elements of one model that have a face on the same plane, looking the same way, over the same area, are
drawn at one depth: the client picks one or the other per pixel and the prop shimmers when the view moves. Our props are
boxes stacked on boxes (a board on a post, a label on a crate), so 350 of the models have some.

The fix is the one every modeller does by hand: the face that is meant to lie on top stands out a hair (0.02 of a
model unit, a thousandth of a block). Order within a plane: the bigger face is the bottom, a smaller one lies on it,
equal ones in the order the model lists its elements. Only elements that are not turned are touched, and only the side
that fights. At the edge of the model box (-16..32) the lower faces sink in instead, and a model with any coordinate
outside the box stops the run.

    python3 zfight.py <folder of model json>        # rewrites the models that fight, prints the counts
"""
import collections
import json
import os
import sys

EPS = 0.02
MIN_COORD, MAX_COORD = -16, 32                       # the client's model box; one value outside drops the model
MIN_OVERLAP = 0.05


def faces(element):
    (x1, y1, z1), (x2, y2, z2) = element["from"], element["to"]
    out = []
    for name in element.get("faces", {}):
        if name == "north":
            out.append((name, z1, (x1, x2), (y1, y2)))
        elif name == "south":
            out.append((name, z2, (x1, x2), (y1, y2)))
        elif name == "west":
            out.append((name, x1, (z1, z2), (y1, y2)))
        elif name == "east":
            out.append((name, x2, (z1, z2), (y1, y2)))
        elif name == "down":
            out.append((name, y1, (x1, x2), (z1, z2)))
        elif name == "up":
            out.append((name, y2, (x1, x2), (z1, z2)))
    return out


def overlap(a, b):
    ox = min(max(a[0]), max(b[0])) - max(min(a[0]), min(b[0]))
    oy = min(max(a[1]), max(b[1])) - max(min(a[1]), min(b[1]))
    return ox > MIN_OVERLAP and oy > MIN_OVERLAP


def fix(model):
    """Raises the fighting faces in place; returns how many were raised."""
    elements = model.get("elements", [])
    groups = collections.defaultdict(list)
    for i, el in enumerate(elements):
        rot = el.get("rotation")
        if rot and rot.get("angle", 0) != 0:
            continue
        for name, plane, ra, rb in faces(el):
            groups[(name, round(plane, 3))].append((i, name, ra, rb))
    raised = 0
    for (name, plane), members in groups.items():
        if len(members) < 2:
            continue
        members.sort(key=lambda m: (-(abs(m[2][1] - m[2][0]) * abs(m[3][1] - m[3][0])), m[0]))
        level = []
        for k, m in enumerate(members):
            up = 0
            for j in range(k):
                if members[j][0] != m[0] and overlap((m[2], m[3]), (members[j][2], members[j][3])):
                    up = max(up, level[j] + 1)
            level.append(up)
        top = max(level)
        if top <= 0:
            continue
        axis = {"north": 2, "south": 2, "west": 0, "east": 0, "down": 1, "up": 1}[name]
        out = -1 if name in ("north", "west", "down") else 1      # the face's outward direction on its axis
        # Raised outward the top face may leave the model box (-16..32): the client then drops the whole model and
        # draws the missing-model cube (walk2, 2026-12-19: 27 props black and purple). At the box's edge the top face
        # stays on the plane and the lower ones sink in instead.
        shift = 0 if MIN_COORD <= plane + out * top * EPS <= MAX_COORD else top
        for m, lv in zip(members, level):
            off = (lv - shift) * EPS
            if off == 0:
                continue
            el = elements[m[0]]
            key = "from" if out < 0 else "to"
            value = round(el[key][axis] + out * off, 4)
            other = el["to" if out < 0 else "from"][axis]
            if (out < 0 and value > other) or (out > 0 and value < other):
                continue                                    # too thin to sink: leave it on the plane
            el[key][axis] = value
            raised += 1
    return raised


def out_of_box(model):
    """Coordinates the client refuses (outside -16..32); the model must have none."""
    return [v for el in model.get("elements", []) for k in ("from", "to") for v in el[k]
            if v < MIN_COORD or v > MAX_COORD]


def main(folder):
    touched = total = 0
    for name in sorted(os.listdir(folder)):
        if not name.endswith(".json"):
            continue
        path = os.path.join(folder, name)
        with open(path, encoding="utf-8") as fh:
            model = json.load(fh)
        n = 0
        for _ in range(4):                                  # a raised face can land on another plane's: until none fight
            step = fix(model)
            n += step
            if not step:
                break
        bad = out_of_box(model)
        if bad:
            raise SystemExit("zfight: %s leaves the model box -16..32 (%s); the client would draw it black and purple"
                             % (name, bad[:3]))
        if n:
            with open(path, "w", encoding="utf-8", newline="\n") as fh:
                json.dump(model, fh, indent=2)
            touched += 1
            total += n
    print("zfight: %d faces raised in %d models of %s" % (total, touched, folder))
    return touched, total


if __name__ == "__main__":
    main(sys.argv[1])
