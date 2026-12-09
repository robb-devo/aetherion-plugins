#!/usr/bin/env python3
"""Mob sounds (2026-12-05): the Tiny Ore Troll's own voice.

    python gen_mob_sounds.py            # needs numpy + soundfile, like gen_hub_sounds.py

Robb, second full run: "ore troll, auch evt custom machen. also, eigenes model / evt sounds?" The troll was a baby
zombie that sounded like one. These are synthesized here, original audio, mono 44.1 kHz Ogg Vorbis: a small,
gravelly throat (a rough pulse through three formants) and stone (short bursts of filtered noise: pebbles, a crack,
a low rumble). Writes ../resourcepack/assets/aetherion/sounds/mob/*.ogg and ../resourcepack/assets/aetherion/
sounds_mob.json (the events; build_served_pack.py merges them into the pack's sounds.json). Deterministic input,
but the Vorbis encoder may write different bytes on another machine: only re-run when a sound changes.

Events (namespace aetherion), played by de.aetherion.items.mining.OreTrollLook:
    mob.troll.spawn    the vein cracks, pebbles fall, a pleased little chuckle
    mob.troll.idle     a grumble, or a quick chitter with a pebble or two (the game picks one)
    mob.troll.attack   a short "hah" and the thud of a stone fist
    mob.troll.hurt     a yelp with a clink of stone
    mob.troll.death    a sinking groan while it crumbles to gravel
"""
import json
import math
import os

import numpy as np
import soundfile as sf

from gen_hub_sounds import SR, env, glottal, resonator, silence

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
OUT = os.path.join(PACK, 'sounds', 'mob')

# a small creature's "uh" and "eh": first three formants (Hz, bandwidth, gain), scaled up for a short throat
UH = ((760.0, 110.0, 1.0), (1500.0, 140.0, 0.55), (3300.0, 220.0, 0.22))
EH = ((880.0, 110.0, 1.0), (2300.0, 160.0, 0.6), (3600.0, 240.0, 0.25))
EE = ((560.0, 90.0, 1.0), (2900.0, 180.0, 0.7), (3900.0, 260.0, 0.3))


def curve(points, n):
    """a per-sample line through (position 0..1, value) points"""
    xs = [p[0] * (n - 1) for p in points]
    ys = [p[1] for p in points]
    return np.interp(np.arange(n), xs, ys)


def voice(pitch, dur, formants, rough=38.0, depth=0.55, breath=0.06, seed=1, attack=0.015, release=0.08):
    """one syllable: a throat pulse at ``pitch`` (a list of (position, Hz)), made gravelly by a slow flutter that
    chops it ``rough`` times a second, through the formants"""
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    t = np.arange(n) / SR
    src = glottal(curve(pitch, n), 0.035, 0.14, rng)
    flutter = 1.0 - depth * (0.5 + 0.5 * np.sin(2 * math.pi * rough * t + rng.uniform(0, 6.28))) ** 2
    src = src * flutter + breath * rng.standard_normal(n)
    y = np.zeros(n)
    for freq, bw, gain in formants:
        y += gain * resonator(src, np.full(n, freq), bw)
    return y * env(n, attack, release)


def pebbles(dur, count, seed, lo=900.0, hi=3400.0, decay=0.010, thin=1.0):
    """``count`` little stones: short bursts of noise, each ringing at its own pitch; ``thin`` > 1 puts most of
    them early (a crumble that dies away)"""
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    y = np.zeros(n)
    for _ in range(count):
        at = int((rng.uniform(0, 1) ** thin) * (n - int(0.05 * SR)))
        length = int(rng.uniform(0.02, 0.05) * SR)
        burst = rng.standard_normal(length) * np.exp(-np.arange(length) / (decay * SR * rng.uniform(0.6, 1.6)))
        ring = resonator(burst, np.full(length, rng.uniform(lo, hi)), 500.0)
        y[at:at + length] += ring[:n - at] * rng.uniform(0.4, 1.0)
    return y


def rumble(dur, seed, freq=95.0):
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    y = resonator(rng.standard_normal(n), np.full(n, freq), 70.0)
    return y * env(n, 0.03, dur * 0.7)


def norm(y, peak=1.0):
    m = np.abs(y).max()
    return y / m * peak if m > 0 else y


def place(total, *parts):
    """mixes (start seconds, samples, gain) parts into one sound of ``total`` seconds"""
    n = int(total * SR)
    y = np.zeros(n)
    for start, part, gain in parts:
        a = int(start * SR)
        part = norm(part)[:n - a]
        y[a:a + len(part)] += part * gain
    return y


def spawn():
    crack = pebbles(0.16, 5, 11, lo=1400.0, hi=4200.0, decay=0.006)
    fall = pebbles(0.45, 9, 12, thin=2.0)
    heh1 = voice(((0, 250), (0.3, 300), (1, 240)), 0.13, EH, seed=13, release=0.05)
    heh2 = voice(((0, 240), (0.3, 280), (1, 220)), 0.12, EH, seed=14, release=0.05)
    heh3 = voice(((0, 225), (0.3, 260), (1, 190)), 0.17, UH, seed=15, release=0.09)
    return place(1.0, (0.0, crack, 0.9), (0.02, rumble(0.4, 16), 0.7), (0.12, fall, 0.55),
                 (0.42, heh1, 0.8), (0.58, heh2, 0.75), (0.73, heh3, 0.8))


def idle_grumble():
    hrrm = voice(((0, 185), (0.4, 170), (1, 150)), 0.42, UH, rough=31.0, depth=0.75, seed=21, attack=0.04, release=0.18)
    return place(0.5, (0.0, hrrm, 0.9), (0.3, pebbles(0.15, 2, 22), 0.25))


def idle_chitter():
    ik1 = voice(((0, 320), (0.5, 360), (1, 300)), 0.07, EE, rough=55.0, depth=0.4, seed=23, attack=0.008, release=0.03)
    ik2 = voice(((0, 340), (0.5, 390), (1, 310)), 0.07, EE, rough=55.0, depth=0.4, seed=24, attack=0.008, release=0.03)
    uh = voice(((0, 240), (1, 205)), 0.14, UH, seed=25, release=0.07)
    return place(0.55, (0.0, ik1, 0.8), (0.11, ik2, 0.8), (0.24, uh, 0.7), (0.05, pebbles(0.3, 3, 26), 0.3))


def attack():
    hah = voice(((0, 290), (0.25, 330), (1, 230)), 0.16, EH, rough=44.0, depth=0.6, breath=0.12, seed=31, attack=0.01,
                release=0.07)
    thud = rumble(0.14, 32, freq=120.0)
    return place(0.34, (0.0, hah, 0.9), (0.14, thud, 0.8), (0.15, pebbles(0.12, 3, 33, lo=700.0, hi=1800.0), 0.45))


def hurt():
    eek = voice(((0, 340), (0.2, 450), (1, 300)), 0.2, EE, rough=60.0, depth=0.35, seed=41, attack=0.006, release=0.1)
    clink = pebbles(0.08, 3, 42, lo=2200.0, hi=5200.0, decay=0.005)
    return place(0.3, (0.0, clink, 0.7), (0.02, eek, 0.9))


def death():
    groan = voice(((0, 250), (0.25, 215), (1, 105)), 0.75, UH, rough=27.0, depth=0.8, breath=0.1, seed=51, attack=0.02,
                  release=0.45)
    crumble = pebbles(0.95, 26, 52, lo=600.0, hi=3000.0, decay=0.012, thin=1.6)
    return place(1.1, (0.0, groan, 0.85), (0.1, crumble, 0.7), (0.2, rumble(0.7, 53, freq=80.0), 0.6))


SOUNDS = {
    'troll_spawn': spawn, 'troll_idle1': idle_grumble, 'troll_idle2': idle_chitter, 'troll_attack': attack,
    'troll_hurt': hurt, 'troll_death': death,
}

EVENTS = {
    'mob.troll.spawn': {'sounds': [{'name': 'aetherion:mob/troll_spawn'}]},
    'mob.troll.idle': {'sounds': [{'name': 'aetherion:mob/troll_idle1'}, {'name': 'aetherion:mob/troll_idle2'}]},
    'mob.troll.attack': {'sounds': [{'name': 'aetherion:mob/troll_attack'}]},
    'mob.troll.hurt': {'sounds': [{'name': 'aetherion:mob/troll_hurt'}]},
    'mob.troll.death': {'sounds': [{'name': 'aetherion:mob/troll_death'}]},
}


def main():
    os.makedirs(OUT, exist_ok=True)
    made = {}
    for name, fn in SOUNDS.items():
        y = np.concatenate([norm(fn(), 0.9), silence(0.03)])
        sf.write(os.path.join(OUT, name + '.ogg'), y.astype(np.float32), SR, format='OGG', subtype='VORBIS')
        made[name] = len(y) / SR
    with open(os.path.join(PACK, 'sounds_mob.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(EVENTS, f, indent=2)
        f.write('\n')
    print('mob sounds:', ', '.join('%s %.2fs' % kv for kv in made.items()))


if __name__ == '__main__':
    main()
