#!/usr/bin/env python3
"""Hub sounds (2026-11-28): the duck quacks, the wind bell at the end of the Sky Path, the sky ship's horn.

    python gen_hub_sounds.py            # needs numpy + soundfile (pip install soundfile)
    python gen_hub_sounds.py duck       # only the duck's two sounds (and the events)
    python gen_hub_sounds.py music      # only the hub music (and the events)

Synthesized here, original audio, mono 44.1 kHz Ogg Vorbis (mono so the game places them in the world). The duck
is the exception: Robb's own rubber-duck recording (sounds_src/rubber_duck.mp3, 2026-11-29), cut and levelled.
The hub music is Robb's track "Hall of Realms" (sounds_src/hall_of_realms.mp3, 2026-12-01), stereo like all music.
Writes ../resourcepack/assets/aetherion/sounds/hub/*.ogg and ../resourcepack/assets/aetherion/sounds_hub.json
(the events; build_served_pack.py merges them into the pack's sounds.json). Deterministic input, but the Vorbis
encoder may write different bytes on another machine: only re-run when a sound changes.

Events (namespace aetherion):
    hub.quack     the giant duck squeezed: Robb's rubber duck
    hub.quack2    two squeezes in a row (every 7th squeeze, a duckling found)
    hub.bell      the wind bell at the Sky Path finish
    hub.chime     a small glassy chime (checkpoints, scrolls)
    hub.horn      the sky ship's horn, far away
    hub.music     the hub's music: Hall of Realms. The game plays it by itself as the music of the hub's biomes
                  (AetherionPit/tools/skyisle/hub_music_datapack.py), on the Music slider, like its own music.
"""
import json
import math
import os

import numpy as np
import soundfile as sf

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
OUT = os.path.join(PACK, 'sounds', 'hub')
SRC = os.path.join(HERE, 'sounds_src')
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


def a_weighted(y):
    """RMS as the ear weighs it (A-weighting): a squeak near 7 kHz sounds louder than its plain RMS says"""
    f = np.fft.rfftfreq(len(y), 1 / SR)
    f2 = f * f
    ra = (12194.0 ** 2 * f2 * f2) / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2))
                                     * (f2 + 12194.0 ** 2))
    w = np.fft.irfft(np.fft.rfft(y) * ra, len(y))
    return float(np.sqrt(np.mean(w ** 2)))


def rubber_duck():
    """The duck's squeeze (2026-11-29, Robb sent a real rubber-duck recording: use it when the duck is pressed).
    His recording as it is: mono, the silence cut off both ends, a 3 ms fade in and a short fade out. It is levelled
    to sound a touch softer than the old quack did, never louder than 0.92. Returns (squeeze, double squeeze)."""
    y, sr = sf.read(os.path.join(SRC, 'rubber_duck.mp3'), always_2d=True)
    assert sr == SR, sr
    m = y.mean(axis=1)
    w = int(SR * 0.005)
    rms = np.array([np.sqrt(np.mean(m[i:i + w] ** 2)) for i in range(0, len(m) - w, w)])
    loud = np.nonzero(rms > rms.max() * 0.03)[0]
    start = max(0, int(loud[0]) * w - int(SR * 0.004))
    end = min(len(m), (int(loud[-1]) + 1) * w + int(SR * 0.03))
    one = m[start:end].copy()
    fade_in = int(SR * 0.003)
    one[:fade_in] *= np.linspace(0.0, 1.0, fade_in)
    fade_out = int(SR * 0.025)
    one[-fade_out:] *= np.cos(np.linspace(0.0, math.pi / 2, fade_out)) ** 2
    old = quack(430, 330, 0.23, 1.0, 1)
    old = old / np.abs(old).max() * 0.92
    gain = min(0.9 * a_weighted(old) / a_weighted(one), 0.92 / np.abs(one).max())
    one = one * gain
    double = np.concatenate([one, silence(0.035), one * 0.9])
    return one, double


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


MUSIC_FILE = 'hall_of_realms'
# The file is mastered loud (-10.9 LUFS integrated, true peak -0.2 dBFS). 3 dB down gives the Vorbis encoder
# headroom (no clipped overs when the client decodes it); the event's volume below sets the level in game.
MUSIC_GAIN_DB = -3.0
# It starts at full level on the first beat. The game starts music by itself, at any moment, so it swells in.
MUSIC_FADE_IN = 2.0
# sounds.json volume: about -17 LUFS in game, close to the game's own music and under the hub's sounds. Louder:
# up to 1.0 (then about -14 LUFS), a pack rebuild only.
MUSIC_VOLUME = 0.7
# Vorbis quality 0.5 (q5, about 160 kbit/s stereo): a third of the served pack's size for 90 seconds of music.
MUSIC_QUALITY = 0.5


def music():
    """Hall of Realms (2026-12-01): Robb's track, as he sent it, 3 dB down, a 2 s swell at the start and a 0.3 s
    fade at the very end (it already rings out there). Stereo: music plays without a place in the world."""
    y, sr = sf.read(os.path.join(SRC, MUSIC_FILE + '.mp3'), always_2d=True)
    assert sr == SR, sr
    y = y * 10 ** (MUSIC_GAIN_DB / 20)
    n = int(SR * MUSIC_FADE_IN)
    y[:n] *= (np.sin(np.linspace(0.0, math.pi / 2, n)) ** 2)[:, None]
    n = int(SR * 0.3)
    y[-n:] *= (np.cos(np.linspace(0.0, math.pi / 2, n)) ** 2)[:, None]
    os.makedirs(OUT, exist_ok=True)
    # in pieces: one write of 4 million frames crashes libsndfile's Vorbis encoder (it puts the block on the stack)
    with sf.SoundFile(os.path.join(OUT, MUSIC_FILE + '.ogg'), 'w', SR, y.shape[1], format='OGG', subtype='VORBIS',
                      compression_level=1.0 - MUSIC_QUALITY) as f:
        for i in range(0, len(y), 8192):
            f.write(y[i:i + 8192].astype(np.float32))
    return len(y) / SR


def write(name, y, level=True):
    os.makedirs(OUT, exist_ok=True)
    y = np.concatenate([y, silence(0.03)])
    peak = np.abs(y).max()
    if level and peak > 0:
        y = y / peak * 0.92
    sf.write(os.path.join(OUT, name + '.ogg'), y.astype(np.float32), SR, format='OGG', subtype='VORBIS')
    return len(y) / SR


def main(only=None):
    made = {}
    if only in (None, 'duck'):
        squeeze, double = rubber_duck()
        made['squeeze'] = write('squeeze', squeeze, level=False)
        made['squeeze_double'] = write('squeeze_double', double, level=False)
    if only is None:
        made['bell'] = write('bell', bell())
        made['chime'] = write('chime', chime())
        made['horn'] = write('horn', horn())
    if only in (None, 'music'):
        made[MUSIC_FILE] = music()
    events = {
        'hub.quack': {'sounds': [{'name': 'aetherion:hub/squeeze'}]},
        'hub.quack2': {'sounds': [{'name': 'aetherion:hub/squeeze_double'}]},
        'hub.bell': {'sounds': [{'name': 'aetherion:hub/bell'}]},
        'hub.chime': {'sounds': [{'name': 'aetherion:hub/chime'}]},
        'hub.horn': {'sounds': [{'name': 'aetherion:hub/horn', 'attenuation_distance': 160}]},
        # streamed: 90 seconds of stereo are 16 MB once decoded, the game reads it in pieces instead
        'hub.music': {'sounds': [{'name': 'aetherion:hub/' + MUSIC_FILE, 'stream': True, 'volume': MUSIC_VOLUME}]},
    }
    with open(os.path.join(PACK, 'sounds_hub.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(events, f, indent=2)
        f.write('\n')
    print('hub sounds:', ', '.join('%s %.2fs' % kv for kv in made.items()))


if __name__ == '__main__':
    import sys
    arg = sys.argv[1:]
    if arg not in ([], ['duck'], ['music']):
        raise SystemExit(__doc__)
    main(only=arg[0] if arg else None)
