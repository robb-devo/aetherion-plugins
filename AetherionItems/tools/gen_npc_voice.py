#!/usr/bin/env python3
"""The NPCs' typing voice (round islewalk, 2026-12-18): soft key strokes cut from the game's own recordings.

    python gen_npc_voice.py <the game's sounds folder> [--set crisp] [--out <folder>]

<the game's sounds folder> is assets/minecraft/sounds of the 1.21.1 assets (the .ogg files the client has anyway).

Robb, 2026-12-18: "der aktuelle, is voll animal crossing like. gibts irgendwo / irgendwie nich nen brutal cleanen
sound? als würde man eine abartig pervers hochwertige geile tastatur drücken oder sowas? ... man soll dem immer gern
zuhören können." So an NPC now types instead of babbling: every key is a short recording of the game (the cherry
wood button, the bamboo button, the wooden button, a book slid into a chiseled bookshelf), with the knock of a cherry
or crimson plank under some of them for the deep, round "thock" of a heavy keyboard. The only processing is light:
trimmed, faded, a gentle low-pass that takes the hard click off the top, and levelled. Nothing is synthesized (Robb's
rule since 2026-12-09): every sample is a recording, and these come from the client's own sound files.

Writes resourcepack/assets/aetherion/sounds/npc/key/<key>.ogg (mono, about 0.1 s each) and its events into
sounds_lullvane.json, the file build_served_pack.py merges last; the other events there stay as they are:
  npc.key.<key>     one event per key; NpcVoice (AetherionQuests) picks the key, its pitch and the rhythm.
  npc.talk_<voice>  the old voice events (warm, bright, gruff, old) keep their names for the plain murmur of NPCs
                    talking among themselves (LifeWork); each is now the keys of its voice, picked by the client.
All of them carry attenuation_distance VOICE_RANGE (a voice is heard near the speaker only), and the keys preload: the
first stroke of the first line must not wait for its file.

--set crisp writes the alternative that was rendered for Robb's comparison (no plank under the keys, less low-pass:
a lighter, clackier board) under the same names, so trying it is this script and a pack swap, no code.
"""
import argparse
import json
import os

import numpy as np
import soundfile as sf
from scipy import signal

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
RATE = 48000
# Blocks: past this the client plays nothing (Minecraft fades a sound linearly to zero at this distance). The talk
# field opens a few blocks from the speaker; NpcPresence.VOICE_RANGE sends no stroke from farther away.
VOICE_RANGE = 10

# A key: its layers, each (game sound, gain in dB, low-pass of that layer in Hz or None, start: 'onset' or
# milliseconds before the loudest moment), then the whole key's high-pass, low-pass, length and fade-out (ms).
# The first layer is the key cap's hit; a second, low-passed one is the plank knock that gives the body.
CHERRY = 'block/cherrywood_button/cherrywood_click'
BAMBOO = 'block/bamboo_wood_button/bamboo_wood_button'
OAK = 'random/wood_click'
CHERRY_PLANK = 'block/cherry_wood/step2'
CRIMSON_PLANK = 'block/nether_wood/step1'
BOOK = 'block/chiseled_bookshelf/insert1'

SETS = {
    # The board that ships: deep, soft, round.
    'thock': {
        'cherry': dict(layers=[(CHERRY, 0, None, 'onset'), (CHERRY_PLANK, -9, 1100, 'onset')],
                       hp=90, lp=4200, length=95, fade=55),
        'felt': dict(layers=[(CHERRY, 0, None, 'onset'), (CRIMSON_PLANK, -8, 1000, 'onset')],
                     hp=90, lp=2700, length=100, fade=60),
        'bamboo': dict(layers=[(BAMBOO, 0, None, 'onset'), (CHERRY_PLANK, -13, 1100, 'onset')],
                       hp=110, lp=3800, length=85, fade=50),
        'oak': dict(layers=[(OAK, 0, None, 'onset'), (CRIMSON_PLANK, -11, 1000, 'onset')],
                    hp=120, lp=4600, length=75, fade=45),
        # the space bar: a plank knock with the cherry key on top; a phrase ends on it
        'space': dict(layers=[(CRIMSON_PLANK, 0, None, 'onset'), (CHERRY, -8, None, 'onset')],
                      hp=70, lp=2800, length=95, fade=60),
        # a book slid home: the softest key, for the old voices
        'book': dict(layers=[(BOOK, 0, None, 4.0)], hp=80, lp=2400, length=95, fade=60),
    },
    # The alternative for the comparison: the same keys without the plank and with a brighter top.
    'crisp': {
        'cherry': dict(layers=[(CHERRY, 0, None, 'onset')], hp=140, lp=8000, length=80, fade=45),
        'felt': dict(layers=[(CHERRY, 0, None, 'onset')], hp=140, lp=5500, length=85, fade=50),
        'bamboo': dict(layers=[(BAMBOO, 0, None, 'onset')], hp=150, lp=7000, length=80, fade=45),
        'oak': dict(layers=[(OAK, 0, None, 'onset')], hp=160, lp=8000, length=65, fade=40),
        'space': dict(layers=[(BAMBOO, 0, None, 'onset')], hp=100, lp=5000, length=100, fade=60),
        'book': dict(layers=[(BOOK, 0, None, 4.0)], hp=120, lp=5000, length=90, fade=55),
    },
}
# The level every key is brought to (A-weighted RMS of its first 40 ms, so a deep key is as loud to the ear as a
# bright one), and the ceiling for its peak. NpcVoice sets the loudness in the game.
TARGET_DBA = -20.0
CEILING_DB = -1.0
# The crisp keys lack the plank's low end, which the ear (and LUFS) weighs more than A-weighting does: this brings the
# rendered lines of both sets to the same loudness (-36 LUFS three blocks away).
LEVEL_DB = {'thock': 0.0, 'crisp': 1.3}

# The old voice events: the keys of each voice with its base pitch (NpcVoice.Kind keeps the same keys and pitch).
VOICES = {
    'warm': (('cherry', 'felt', 'bamboo'), 1.0),
    'bright': (('cherry', 'oak', 'bamboo'), 1.2),
    'gruff': (('felt', 'space', 'bamboo'), 0.8),
    'old': (('felt', 'book', 'cherry'), 0.9),
}


def db(x):
    return 10.0 ** (x / 20.0)


def load(folder, name):
    data, rate = sf.read(os.path.join(folder, name + '.ogg'), dtype='float64', always_2d=True)
    mono = data.mean(axis=1)
    if rate != RATE:
        g = np.gcd(rate, RATE)
        mono = signal.resample_poly(mono, RATE // g, rate // g)
    return mono


def start_of(x, start):
    """Onset (first sample within 36 dB of the peak), or a set time before the loudest moment."""
    peak = np.abs(x).max() or 1.0
    if start == 'onset':
        return max(0, int(np.nonzero(np.abs(x) > peak * db(-36))[0][0]) - int(0.0005 * RATE))
    return max(0, int(np.argmax(np.abs(x))) - int(start / 1000.0 * RATE))


def lowpass(x, hz, order=2):
    return signal.sosfilt(signal.butter(order, hz, 'low', fs=RATE, output='sos'), x)


def highpass(x, hz, order=2):
    return signal.sosfilt(signal.butter(order, hz, 'high', fs=RATE, output='sos'), x)


def key(folder, spec, level_db=0.0):
    n = int(spec['length'] / 1000.0 * RATE)
    out = np.zeros(n)
    for name, gain, lp, start in spec['layers']:
        x = load(folder, name)
        x = x[start_of(x, start):]
        x = x / (np.abs(x).max() or 1.0)
        if lp:
            x = lowpass(x, lp)
        part = x[:n] * db(gain)
        out[:len(part)] += part
    out = lowpass(highpass(out, spec['hp']), spec['lp'])
    fade_in = int(0.0006 * RATE)
    out[:fade_in] *= np.linspace(0.0, 1.0, fade_in)
    fade = int(spec['fade'] / 1000.0 * RATE)
    out[n - fade:] *= 0.5 * (1.0 + np.cos(np.linspace(0.0, np.pi, fade)))
    out *= min(db(TARGET_DBA + level_db) / (a_level(out[:int(0.04 * RATE)]) or 1.0),
               db(CEILING_DB) / (float(np.abs(out).max()) or 1.0))
    return out.astype(np.float32)


def a_level(x):
    """RMS after the A-weighting curve (IEC 61672), how loud a short sound is to the ear rather than to a meter."""
    f = np.maximum(np.fft.rfftfreq(len(x), 1.0 / RATE), 1.0)
    f2 = f * f
    ra = (12194.0 ** 2 * f2 ** 2) / ((f2 + 20.6 ** 2) * np.sqrt((f2 + 107.7 ** 2) * (f2 + 737.9 ** 2)) * (f2 + 12194.0 ** 2))
    spec = np.fft.rfft(x) * ra / 0.7943
    return float(np.sqrt(np.sum(np.abs(np.fft.irfft(spec, n=len(x))) ** 2) / len(x)))


def write_ogg(path, mono):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with sf.SoundFile(path, 'w', RATE, 1, format='OGG', subtype='VORBIS') as ogg:
        ogg.write(mono)


def events(keys):
    out = {}
    for name in keys:
        out['npc.key.' + name] = {'sounds': [
            {'name': 'aetherion:npc/key/' + name, 'attenuation_distance': VOICE_RANGE, 'preload': True}]}
    for voice, (names, pitch) in VOICES.items():
        out['npc.talk_' + voice] = {'sounds': [
            {'name': 'aetherion:npc/key/' + name, 'pitch': pitch, 'attenuation_distance': VOICE_RANGE}
            for name in names]}
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('sounds', help="the game's assets/minecraft/sounds folder")
    ap.add_argument('--set', default='thock', choices=sorted(SETS))
    ap.add_argument('--out', default=None, help='write the keys here instead of the pack (no events then)')
    args = ap.parse_args()
    keys = SETS[args.set]
    folder = args.out or os.path.join(PACK, 'sounds', 'npc', 'key')
    for name, spec in keys.items():
        write_ogg(os.path.join(folder, name + '.ogg'), key(args.sounds, spec, LEVEL_DB[args.set]))
    if args.out:
        print('%d keys (%s) in %s' % (len(keys), args.set, folder))
        return
    path = os.path.join(PACK, 'sounds_lullvane.json')
    with open(path, encoding='utf-8') as f:
        merged = json.load(f)
    merged.update(events(keys))
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(merged, f, indent=2, sort_keys=True)
        f.write('\n')
    print('%d keys (%s), %d events' % (len(keys), args.set, len(events(keys))))


if __name__ == '__main__':
    main()
