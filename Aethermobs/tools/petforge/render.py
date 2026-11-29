"""Preview renderer for PetForge bodies: a small z-buffer rasteriser, good enough to judge a model before it is
looked at in the game. Orthographic view, nearest texels, the side shading Minecraft would add.

    img = render(body, yaw=-35, pitch=18, px=8)      -> PIL image (RGBA)

``yaw`` turns the creature about its own up axis (0 = it looks at the camera, negative = it turns its face to the
camera's left), ``pitch`` tilts the camera down on it, ``px`` is screen pixels per pet pixel.
"""
import math

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from forge import DIRS, NORMAL, euler


def _view(yaw, pitch):
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=float)
    rx = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]], dtype=float)
    return rx @ ry


def _face_corners(cub, d):
    """Top-left, top-right, bottom-left of the face as seen from outside (cuboid space)."""
    x0, y0, z0, x1, y1, z1 = cub.box
    g = cub.inflate
    x0, y0, z0, x1, y1, z1 = x0 - g, y0 - g, z0 - g, x1 + g, y1 + g, z1 + g
    if d == "south":
        return (x0, y1, z1), (x1, y1, z1), (x0, y0, z1)
    if d == "north":
        return (x1, y1, z0), (x0, y1, z0), (x1, y0, z0)
    if d == "east":
        return (x1, y1, z1), (x1, y1, z0), (x1, y0, z1)
    if d == "west":
        return (x0, y1, z0), (x0, y1, z1), (x0, y0, z0)
    if d == "up":
        return (x0, y1, z0), (x1, y1, z0), (x0, y1, z1)
    return (x0, y0, z1), (x1, y0, z1), (x0, y0, z0)


def render(body, yaw=-35.0, pitch=18.0, px=8, pose=None, pad=6, show_alt=None, rarity="MYTHIC", bg=None,
           frame=None):
    """pose: {bone name: (pitch, yaw, roll)} added to the rest pose. show_alt: kind of alternative parts to show
    instead of their originals ("blink"). frame: (lo, hi) bounds to use instead of the body's own (same scale for
    a row of pictures)."""
    order = ["COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "AETHERED"]
    view = _view(yaw, pitch)
    quads = []
    replaced = set()
    if show_alt:
        for p in body.parts:
            if p.alt_of and p.alt_of[1] == show_alt:
                replaced.add(p.alt_of[0])
    for part in body.parts:
        if part.alt_of and (not show_alt or part.alt_of[1] != show_alt):
            continue
        if part.name in replaced:
            continue
        if part.min_rarity and order.index(part.min_rarity) > order.index(rarity):
            continue
        m = _posed(part.bone, pose)
        for cub in part.cuboids:
            ml = m @ cub.local()
            for d in DIRS:
                if d not in cub.faces:
                    continue
                face = cub.faces[d]
                n = view @ (ml[:3, :3] @ np.array(NORMAL[d], dtype=float))
                if n[2] <= 1e-6:
                    continue
                pts = []
                for c in _face_corners(cub, d):
                    v = (ml @ np.array([c[0], c[1], c[2], 1.0]))[:3]
                    pts.append(view @ v)
                nw = ml[:3, :3] @ np.array(NORMAL[d], dtype=float)
                nw = nw / max(1e-9, np.linalg.norm(nw))
                lit = nw[1] ** 2 * (1.0 if nw[1] > 0 else 0.5) + nw[2] ** 2 * 0.8 + nw[0] ** 2 * 0.6
                if part.bright:
                    lit = 1.0
                quads.append((pts, face, lit))
    if not quads:
        return Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    if frame is None:
        allp = np.array([p for q in quads for p in q[0]] + [q[0][1] + q[0][2] - q[0][0] for q in quads])
        lo, hi = allp.min(axis=0), allp.max(axis=0)
    else:
        lo, hi = frame
    w = int(math.ceil((hi[0] - lo[0]) * px)) + 2 * pad
    h = int(math.ceil((hi[1] - lo[1]) * px)) + 2 * pad
    colour = np.zeros((h, w, 4), dtype=np.float32)
    depth = np.full((h, w), -1e9, dtype=np.float32)
    for pts, face, lit in quads:
        p00, p10, p01 = pts
        a = np.array([(p00[0] - lo[0]) * px + pad, (hi[1] - p00[1]) * px + pad])
        e1 = np.array([(p10[0] - p00[0]) * px, -(p10[1] - p00[1]) * px])
        e2 = np.array([(p01[0] - p00[0]) * px, -(p01[1] - p00[1]) * px])
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-9:
            continue
        cs = np.array([a, a + e1, a + e2, a + e1 + e2])
        x0, y0 = np.floor(cs.min(axis=0)).astype(int)
        x1, y1 = np.ceil(cs.max(axis=0)).astype(int)
        x0, y0, x1, y1 = max(x0, 0), max(y0, 0), min(x1, w), min(y1, h)
        if x1 <= x0 or y1 <= y0:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        rx, ry = gx - a[0], gy - a[1]
        s = (rx * e2[1] - ry * e2[0]) / det
        t = (e1[0] * ry - e1[1] * rx) / det
        inside = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
        if not inside.any():
            continue
        u = np.clip((s * face.w).astype(int), 0, face.w - 1)
        v = np.clip((t * face.h).astype(int), 0, face.h - 1)
        tex = face.img[v, u].astype(np.float32)
        z = p00[2] + s * (p10[2] - p00[2]) + t * (p01[2] - p00[2])
        alpha = tex[..., 3] / 255.0
        sub_d = depth[y0:y1, x0:x1]
        sub_c = colour[y0:y1, x0:x1]
        draw = inside & (alpha > 0.05) & (z > sub_d)
        solid = draw & (alpha > 0.95)
        soft = draw & ~solid
        rgb = tex[..., :3] * lit
        sub_c[solid, :3] = rgb[solid]
        sub_c[solid, 3] = 255.0
        sub_d[solid] = z[solid]
        if soft.any():
            al = alpha[soft][:, None]
            under = sub_c[soft]
            mixed = under.copy()
            mixed[:, :3] = rgb[soft] * al + under[:, :3] * (1 - al)
            mixed[:, 3] = np.maximum(under[:, 3], al[:, 0] * 255.0)
            sub_c[soft] = mixed
    out = Image.fromarray(np.clip(colour, 0, 255).astype(np.uint8), "RGBA")
    if bg is not None:
        base = Image.new("RGBA", out.size, bg)
        base.alpha_composite(out)
        out = base
    return out


def _posed(bone, pose):
    if not pose:
        return bone.matrix()
    m = np.eye(4)
    if bone.parent is not None:
        m = _posed(bone.parent, pose)
    t = np.eye(4)
    t[:3, 3] = bone.pivot
    m = m @ t @ euler(*bone.rest)
    if bone.name in pose:
        m = m @ euler(*pose[bone.name])
    return m


def sheet(bodies, views=((-35, 16), (-90, 10), (150, 16)), px=8, cols=None, bg=(46, 52, 64, 255), label=True,
          rarity="MYTHIC", cell=None):
    """One row per body (or a grid when ``cols`` is given): the same creature from a few sides."""
    tiles = []
    for b in bodies:
        row = [render(b, yaw=y, pitch=p, px=px, rarity=rarity) for (y, p) in views]
        tiles.append((b.id, row))
    cw = cell[0] if cell else max(im.width for _, row in tiles for im in row) + 8
    chh = cell[1] if cell else max(im.height for _, row in tiles for im in row) + (22 if label else 8)
    per = len(views)
    cols = cols or 1
    rows = int(math.ceil(len(tiles) / cols))
    out = Image.new("RGBA", (cols * per * cw, rows * chh), bg)
    draw = ImageDraw.Draw(out)
    try:
        font = ImageFont.truetype("arial.ttf", 14)
    except OSError:
        font = ImageFont.load_default()
    for i, (name, row) in enumerate(tiles):
        ox, oy = (i % cols) * per * cw, (i // cols) * chh
        for k, im in enumerate(row):
            x = ox + k * cw + (cw - im.width) // 2
            y = oy + (chh - (18 if label else 0) - im.height)
            out.alpha_composite(im, (max(0, x), max(0, y)))
        if label:
            draw.text((ox + 6, oy + 2), name, fill=(235, 235, 235, 255), font=font)
    return out
