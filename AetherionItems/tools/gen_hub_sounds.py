#!/usr/bin/env python3
"""Hub sounds (2026-11-28): the duck quacks, the wind bell at the end of the Sky Path, the sky ship's horn.

    python gen_hub_sounds.py            # needs numpy + soundfile (pip install soundfile)

Synthesized here, original audio, mono 44.1 kHz Ogg Vorbis (mono so the game places them in the world).
Writes ../resourcepack/assets/aetherion/sounds/hub/*.ogg and ../resourcepack/assets/aetherion/sounds_hub.json
(the events; build_served_pack.py merges them into the pack's sounds.json). Deterministic input, but the Vorbis
encoder may write different bytes on another machine: only re-run when a sound changes.

Events (namespace aetherion):
    hub.quack     the giant duck: one of four quacks
    hub.quack2    two quick quacks (stepping on the duck, a duckling found)
    hub.bell      the wind bell at the Sky Path finish
    hub.chime     a small glassy chime (checkpoints, scrolls)
    hub.horn      the sky ship's horn, far away
"""
import json
import math
import os

import numpy as np
import soundfile as sf

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
OUT = os.path.join(PACK, 'sounds', 'hub')
SR = 44100


def resonator(x, freq, bw):
    """two-pole resonator with a per-sample centre frequency (array) and bandwidth (Hz)"""
    y = np.zeros_like(x)
    r = np.exp(-math.pi * bw / SR)
    c = 2 * r * np.cos(2 * math.pi * freq / SR)
    g = (1 - r) * np.sqrt(1 - 2 * r * np.cos(4 * math.pi * freq / SR) + r * r)
    y1 = y2 = 0.0
    for i in range(len(x)):
        v = g[i] * x[i] + c[i] * y1 - r * r * y2
        y2, y1 = y1, v
        y[i] = v
    return y


def saw(f0):
    """band-limited-ish sawtooth from a per-sample frequency: sum of harmonics below 9 kHz"""
    phase = 2 * math.pi * np.cumsum(f0) / SR
    out = np.zeros_like(phase)
    k = 1
    while k * f0.max() < 9000:
        amp = 1.0 / k
        out += amp * np.sin(k * phase) * (k * f0 < 9000)
        k += 1
    return out


def env(n, attack, release, hold=1.0, curve=2.0):
    t = np.arange(n) / SR
    dur = n / SR
    a = np.clip(t / attack, 0, 1) ** 0.7
    r = np.clip((dur - t) / release, 0, 1) ** curve
    return a * r * hold


def glottal(f0, jitter, shimmer, rng, oq=0.62):
    """a voice-like source: one smooth Rosenberg pulse per period (open, then a quick close), not a buzzing saw.
    The quick closure is what makes it sound like a throat; jitter and shimmer keep it from sounding like a toy."""
    n = len(f0)
    out = np.zeros(n)
    phase = 0.0
    amp = 1.0
    period_f = f0[0]
    for i in range(n):
        if phase >= 1.0:
            phase -= 1.0
            period_f = f0[i] * (1.0 + jitter * rng.standard_normal())
            amp = 1.0 + shimmer * rng.standard_normal()
        p = phase
        if p < oq * 0.66:
            v = 0.5 * (1 - math.cos(math.pi * p / (oq * 0.66)))
        elif p < oq:
            v = math.cos(0.5 * math.pi * (p - oq * 0.66) / (oq * 0.34))
        else:
            v = 0.0
        out[i] = v * amp
        phase += period_f / SR
    # the ear hears the flow's slope: the derivative, softly
    d = np.diff(out, prepend=0.0)
    return d / (np.abs(d).max() + 1e-9)


def quack(f_peak=430.0, f_end=330.0, dur=0.23, nasal=1.0, seed=1):
    """one quack (2026-11-29, Robb: 'sounds weird, make it a normal nice quack'): a short nasal 'kwaak'. The pitch
    jumps up in the first 25 ms and slides down; the mouth (formants) opens from 'w' to 'aa' and narrows again at
    the end, where the voice goes a little creaky; a nasal band near 1.1 kHz is damped, 1.6-2.6 kHz is bright."""
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    t = np.arange(n) / SR
    u = t / dur
    rise = np.clip(t / 0.025, 0, 1)
    f0 = (f_peak * 0.82) + (f_peak - f_peak * 0.82) * rise
    f0 = f0 - (f_peak - f_end) * np.clip((u - 0.15) / 0.85, 0, 1) ** 1.3
    src = glottal(f0, 0.012, 0.06, rng)
    # creak at the end: every other pulse weaker (a soft subharmonic) in the last fifth only
    tail = np.clip((u - 0.78) / 0.22, 0, 1)
    src *= 1.0 - 0.35 * tail * (0.5 + 0.5 * np.sign(np.sin(math.pi * np.cumsum(f0) / SR)))
    src += 0.025 * rng.standard_normal(n) * (0.4 + 0.6 * (1 - u))
    # the mouth: w (narrow) -> aa (open) -> a little narrower at the end
    open_k = np.clip(t / 0.04, 0, 1) ** 0.7
    close_k = np.clip((u - 0.7) / 0.3, 0, 1)
    shape = open_k * (1.0 - 0.35 * close_k)
    f1 = 420 + 480 * shape
    f2 = 1050 + 650 * shape
    f3 = 2400 + 300 * shape
    f4 = np.full(n, 3500.0)
    y = (1.0 * resonator(src, f1, 140) + 0.95 * resonator(src, f2, 170) + 0.55 * resonator(src, f3, 260)
         + 0.25 * resonator(src, f4, 380))
    # the nose: take some energy out round 1.1 kHz (an anti-resonance by subtraction)
    y -= 0.35 * nasal * resonator(y, np.full(n, 1100.0), 220)
    # no rumble: one-pole high-pass around 220 Hz
    a = math.exp(-2 * math.pi * 220 / SR)
    low = np.zeros(n)
    acc = 0.0
    for i in range(n):
        acc = a * acc + (1 - a) * y[i]
        low[i] = acc
    y = y - low
    y *= env(n, 0.008, 0.06, curve=1.3)
    y /= np.abs(y).max() + 1e-9
    # a soft knee, not a clip
    y = np.tanh(1.3 * y) / math.tanh(1.3)
    return y


def silence(sec):
    return np.zeros(int(sec * SR))


def bell(base=1046.5, dur=2.6, seed=3):
    """a small bright bell: inharmonic partials, the high ones die first, a soft second strike of the wind"""
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    t = np.arange(n) / SR
    partials = [(0.5, 0.25, 2.2), (1.0, 1.0, 1.9), (1.183, 0.5, 1.5), (1.506, 0.42, 1.2), (2.0, 0.6, 1.0),
                (2.514, 0.3, 0.7), (2.662, 0.22, 0.6), (3.011, 0.25, 0.5), (4.166, 0.16, 0.32), (5.433, 0.1, 0.22)]
    y = np.zeros(n)
    for ratio, amp, decay in partials:
        f = base * ratio * (1 + 0.0007 * rng.standard_normal())
        y += amp * np.sin(2 * math.pi * f * t + rng.uniform(0, 6.28)) * np.exp(-t / (decay * 0.55))
    strike = np.exp(-t / 0.004) * rng.standard_normal(n) * 0.5
    y = y + resonator(strike, np.full(n, base * 2.7), 900)
    y *= np.clip(t / 0.002, 0, 1)
    y *= np.clip((dur - t) / 0.3, 0, 1)
    return y / np.abs(y).max() * 0.9


def chime(notes=(1568.0, 2093.0, 2637.0), gap=0.07, dur=1.1):
    n = int((dur + gap * len(notes)) * SR)
    y = np.zeros(n)
    for i, f in enumerate(notes):
        m = int(dur * SR)
        t = np.arange(m) / SR
        v = (np.sin(2 * math.pi * f * t) + 0.35 * np.sin(2 * math.pi * f * 2.76 * t) * np.exp(-t / 0.08)
             + 0.2 * np.sin(2 * math.pi * f * 5.4 * t) * np.exp(-t / 0.04)) * np.exp(-t / 0.28)
        v *= np.clip(t / 0.003, 0, 1)
        s = int(i * gap * SR)
        y[s:s + m] += v * (0.9 - 0.12 * i)
    return y / np.abs(y).max() * 0.8


def horn(f=146.8, dur=3.4):
    """a far ship's horn: two reeds a fifth apart, slow swell, soft top"""
    n = int(dur * SR)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for base, amp in ((f, 1.0), (f * 1.4983, 0.55)):
        vib = 1 + 0.004 * np.sin(2 * math.pi * 4.6 * t)
        ph = 2 * math.pi * np.cumsum(np.full(n, base) * vib) / SR
        for k in range(1, 9):
            y += amp * (1.0 / k ** 1.5) * np.sin(k * ph + 0.3 * k)
    swell = np.clip(t / 0.5, 0, 1) ** 1.5 * np.clip((dur - t) / 1.1, 0, 1) ** 1.3
    y = resonator(y, np.full(n, 520.0), 900) + 0.35 * y
    y *= swell
    return y / np.abs(y).max() * 0.85


def write(name, y):
    os.makedirs(OUT, exist_ok=True)
    y = np.concatenate([y, silence(0.03)])
    peak = np.abs(y).max()
    if peak > 0:
        y = y / peak * 0.92
    sf.write(os.path.join(OUT, name + '.ogg'), y.astype(np.float32), SR, format='OGG', subtype='VORBIS')
    return len(y) / SR


def main():
    made = {}
    made['quack1'] = write('quack1', quack(430, 330, 0.23, 1.0, 1))
    made['quack2'] = write('quack2', quack(455, 345, 0.21, 1.1, 2))
    made['quack3'] = write('quack3', quack(410, 315, 0.25, 0.9, 3))
    made['quack4'] = write('quack4', quack(470, 360, 0.19, 1.0, 4))
    double = np.concatenate([quack(450, 360, 0.16, 1.0, 5), silence(0.05), quack(425, 325, 0.21, 1.0, 6) * 0.9])
    made['quack_double'] = write('quack_double', double)
    made['bell'] = write('bell', bell())
    made['chime'] = write('chime', chime())
    made['horn'] = write('horn', horn())
    events = {
        'hub.quack': {'sounds': [{'name': 'aetherion:hub/quack%d' % i} for i in (1, 2, 3, 4)]},
        'hub.quack2': {'sounds': [{'name': 'aetherion:hub/quack_double'}]},
        'hub.bell': {'sounds': [{'name': 'aetherion:hub/bell'}]},
        'hub.chime': {'sounds': [{'name': 'aetherion:hub/chime'}]},
        'hub.horn': {'sounds': [{'name': 'aetherion:hub/horn', 'attenuation_distance': 160}]},
    }
    with open(os.path.join(PACK, 'sounds_hub.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(events, f, indent=2)
        f.write('\n')
    print('hub sounds:', ', '.join('%s %.2fs' % kv for kv in made.items()))


if __name__ == '__main__':
    main()
