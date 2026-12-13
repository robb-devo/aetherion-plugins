"""World VFX glyphs + the ui/combat/boss sound events. The HUD (frame, radar, its shaders) is gen_carrier.py.

Usage: python gen_panel.py [art]   ("art" skips the sounds.json)

Writes into AetherionItems/resourcepack:
  assets/aetherion/font/vfx.json, textures/font/vfx/*
  assets/aetherion/sounds.json                         (events naming the game's own recorded sounds; no files)
"""
import json
import math
import os
import re
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from gen_gui_chrome import hx  # noqa: E402
import gen_panel_art as art  # noqa: E402

PACK = os.path.join(HERE, '..', 'resourcepack')

NEG_SPACE, POS_SPACE = 0xF801, 0xF821


def out(*parts):
    p = os.path.join(PACK, *parts)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p


def img(w, h):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


def spaces():
    adv = {}
    for i in range(8):
        adv[chr(NEG_SPACE + i)] = -(1 << i)
        adv[chr(POS_SPACE + i)] = 1 << i
    return {'type': 'space', 'advances': adv}


# ----------------------------------------------------------------------------- vfx art (white, tinted in game)

def vfx(kind, n=128):
    im = img(n, n)
    px = im.load()
    c = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            dx, dy = x - c, y - c
            d = math.hypot(dx, dy) / c
            ang = math.atan2(dy, dx)
            a = 0.0
            if kind == 'slash':
                # crescent: band between two offset circles, thick in the middle, fading to the tips
                d2 = math.hypot(dx, dy + c * 0.35) / c
                if d < 0.95 and d2 > 0.92 and dy < c * 0.15:
                    t = max(0.0, 1.0 - abs(dx) / (c * 0.95))
                    a = min(1.0, t * 1.6) * (1.0 - max(0.0, d - 0.85) / 0.1)
            elif kind == 'ring':
                a = max(0.0, 1.0 - abs(d - 0.88) / 0.07)
            elif kind == 'rune':
                ring = max(0.0, 1.0 - abs(d - 0.9) / 0.04) + max(0.0, 1.0 - abs(d - 0.7) / 0.03)
                ticks = 0.0
                if 0.72 < d < 0.88:
                    seg = (ang / (2 * math.pi) * 24) % 1.0
                    ticks = 1.0 if seg < 0.18 else 0.0
                    if int((ang / (2 * math.pi) * 24) + 24) % 3 == 0 and seg < 0.5:
                        ticks = 0.8
                star = 0.0
                for k in range(6):
                    t = k * math.pi / 3
                    ux, uy = math.cos(t), math.sin(t)
                    vx, vy = math.cos(t + 2 * math.pi / 3), math.sin(t + 2 * math.pi / 3)
                    # line from u*0.7 to v*0.7
                    ax, ay, bx, by = ux * 0.7 * c, uy * 0.7 * c, vx * 0.7 * c, vy * 0.7 * c
                    ex, ey = bx - ax, by - ay
                    tt = max(0.0, min(1.0, ((dx - ax) * ex + (dy - ay) * ey) / (ex * ex + ey * ey)))
                    dist = math.hypot(dx - ax - ex * tt, dy - ay - ey * tt)
                    star = max(star, 1.0 - dist / 1.6)
                a = min(1.0, ring + ticks + max(0.0, star))
            elif kind == 'tele_edge':
                band = max(0.0, 1.0 - abs(d - 0.93) / 0.05)
                dash = 1.0 if ((ang / (2 * math.pi) * 32) % 1.0) < 0.6 else 0.35
                a = band * dash
            elif kind == 'tele_fill':
                a = 0.0 if d > 0.95 else 0.25 + 0.45 * d * d
            if a > 0.01:
                px[x, y] = (255, 255, 255, int(255 * min(1.0, a)))
    return im


# ----------------------------------------------------------------------------- sounds (recorded, never synthesized)

# Robb's sound rule (2026-12-09, again 2026-12-13): never synthesize sounds. Until our own recorded files exist
# (the ElevenLabs list, /mnt/project-files/sounds/), every event names a sound the game itself recorded, with its own
# pitch and volume ("type": "event": the game's sound with its own range). No audio of the game is copied.
RECORDED = {
    # menus: the journal and the book screens are paper and wood
    'ui.click': ('block.wooden_button.click_on', 0.35, 1.8),
    'ui.open': ('item.book.page_turn', 0.9, 1.0),
    'ui.confirm': ('entity.experience_orb.pickup', 0.45, 1.4),
    'ui.deny': ('block.note_block.bass', 0.7, 0.6),
    'ui.quest_ping': ('block.note_block.bell', 0.6, 1.2),
    'ui.levelup': ('entity.player.levelup', 0.7, 1.0),
    # combat: the sword's own sweep and heavy strike, the parry's high ring
    'combat.slash': ('entity.player.attack.sweep', 0.5, 1.25),
    'combat.heavy': ('entity.player.attack.strong', 0.7, 0.7),
    'combat.ring': ('block.note_block.chime', 0.8, 1.7),
    # bosses: a charge before a big attack, its landing, a rune circle, the arrival
    'boss.telegraph': ('entity.warden.sonic_charge', 0.7, 1.2),
    'boss.impact': ('entity.generic.explode', 0.6, 0.6),
    'boss.rune': ('block.enchantment_table.use', 0.9, 0.7),
    'boss.appear': ('block.respawn_anchor.set_spawn', 0.8, 0.7),
}


def sounds():
    defs = {event: {'sounds': [{'name': 'minecraft:' + name, 'type': 'event', 'volume': volume, 'pitch': pitch}]}
            for event, (name, volume, pitch) in RECORDED.items()}
    with open(out('assets', 'aetherion', 'sounds.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(defs, f, indent=2)
        f.write('\n')


# ----------------------------------------------------------------------------- write

def main():
    vt = ('assets', 'aetherion', 'textures', 'font', 'vfx')
    vprov = []
    for i, k in enumerate(('slash', 'ring', 'rune', 'tele_edge', 'tele_fill')):
        art.vfx(k).save(out(*vt, k + '.png'))
        vprov.append({'type': 'bitmap', 'file': 'aetherion:font/vfx/%s.png' % k, 'ascent': 18, 'height': 32,
                      'chars': [chr(0xE500 + i)]})
    with open(out('assets', 'aetherion', 'font', 'vfx.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'providers': vprov}, f, indent=1)

    if 'art' in sys.argv[1:]:
        print('vfx art written (sounds skipped)')
        return
    sounds()
    print('vfx art and %d sound events written' % len(RECORDED))


if __name__ == '__main__':
    main()
