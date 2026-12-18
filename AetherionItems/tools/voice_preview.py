#!/usr/bin/env python3
"""Mix an NPC's key strokes into a listening file, as a player hears them a few blocks from the speaker.

    python voice_preview.py <keys folder> <rows.tsv> <out.wav> [--distance 3] [--range 10] [--gain-db 0]

<rows.tsv> is what NpcVoicePreview (AetherionQuests test sources) prints: tick, sound event, volume, pitch per stroke.
<keys folder> holds the key files by name (npc.key.cherry -> cherry.ogg), e.g. the pack's sounds/npc/key or a
folder written by gen_npc_voice.py --out. Played like the client does: pitch by resampling (2 = twice as fast, an
octave up), the volume as gain, the linear fade with distance (attenuation_distance --range). For listening only.
"""
import argparse
import os

import numpy as np
import soundfile as sf

RATE = 48000
TICK = 0.05


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('keys')
    ap.add_argument('rows')
    ap.add_argument('out')
    ap.add_argument('--distance', type=float, default=3.0)
    ap.add_argument('--range', type=float, default=10.0)
    ap.add_argument('--gain-db', type=float, default=0.0)
    ap.add_argument('--lead', type=float, default=0.3, help='silence before the first stroke (s)')
    args = ap.parse_args()
    rows = []
    with open(args.rows, encoding='utf-8') as f:
        for line in f:
            parts = line.strip().split('\t')
            if len(parts) == 4:
                rows.append((int(parts[0]), parts[1], float(parts[2]), float(parts[3])))
    cache = {}
    end = (max(r[0] for r in rows) * TICK + args.lead + 1.0) if rows else 1.0
    mix = np.zeros(int(end * RATE))
    near = max(0.0, 1.0 - args.distance / args.range)
    for tick, event, volume, pitch in rows:
        name = event.split('.')[-1]
        if name not in cache:
            data, rate = sf.read(os.path.join(args.keys, name + '.ogg'), always_2d=True)
            assert rate == RATE, rate
            cache[name] = data.mean(axis=1)
        x = cache[name]
        idx = np.arange(0, len(x) - 1, pitch)
        y = np.interp(idx, np.arange(len(x)), x) * min(volume, 1.0) * near
        at = int((args.lead + tick * TICK) * RATE)
        mix[at:at + len(y)] += y[:len(mix) - at]
    mix *= 10 ** (args.gain_db / 20.0)
    sf.write(args.out, mix.astype(np.float32), RATE, subtype='FLOAT')
    print('%s: %d strokes, %.1f s, peak %.1f dBFS' % (args.out, len(rows), len(mix) / RATE,
                                                     20 * np.log10(np.abs(mix).max() + 1e-12)))


if __name__ == '__main__':
    main()
