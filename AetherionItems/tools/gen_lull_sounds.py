#!/usr/bin/env python3
"""Turn the ElevenLabs recordings (one MP3 per manifest id, ``boss.appear.mp3``) into the pack's sound files.

    python gen_lull_sounds.py <folder with the mp3s> <sounds_manifest.json>

Writes resourcepack/assets/aetherion/sounds/<a>/<b>.ogg (id a.b) and sounds_lullvane.json, which
build_served_pack.py merges last, so a recording replaces the stand-in an event had. Needs numpy and soundfile.
Everything is mono (a sound then sits where it is played), silence before the sound is cut off, and the level is
evened out. The sounds are recordings, never synthesized in code (Robb's rule).
"""
import json
import os
import sys

import numpy as np
import soundfile as sf

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack', 'assets', 'aetherion'))
# A click has to be far shorter than the half second it was generated with.
CUT = {'npc.talk_page': 0.3, 'ui.click': 0.25}
# The NPC voice is key strokes since round islewalk (2026-12-18): gen_npc_voice.py writes its events into
# sounds_lullvane.json too. A run of this script keeps them and does not bring the old talk blips back.
VOICE = {'npc.talk_warm', 'npc.talk_gruff', 'npc.talk_bright', 'npc.talk_old'}


def db(x):
    return 10.0 ** (x / 20.0)


def prepare(data, rate, sound_id, length, loop):
    mono = data.mean(axis=1) if data.ndim > 1 else data
    peak = float(np.abs(mono).max()) or 1.0
    if not loop:
        loud = np.nonzero(np.abs(mono) > peak * db(-40))[0]
        if len(loud):
            start = max(0, loud[0] - int(0.004 * rate))
            end = min(len(mono), loud[-1] + int(0.12 * rate))
            mono = mono[start:end]
        limit = CUT.get(sound_id) or (length if length < 0.5 else None)
        if limit:
            mono = mono[:int(limit * rate)]
    mono = mono.copy()
    # level: the loud half of the sound at the target, never clipping
    block = max(1, int(0.05 * rate))
    rms = np.array([np.sqrt(np.mean(mono[i:i + block] ** 2)) for i in range(0, len(mono), block)])
    active = rms[rms > rms.max() * db(-20)]
    level = float(np.sqrt(np.mean(active ** 2))) if len(active) else 0.0
    target = db(-27) if loop and sound_id.startswith('amb.') else db(-17)
    if level > 0:
        mono *= min(target / level, db(-1) / (float(np.abs(mono).max()) or 1.0))
    fade_in = int((0.6 if sound_id.startswith('amb.') else 0.002) * rate)
    fade_out = int((0.8 if sound_id.startswith('amb.') else 0.03) * rate)
    fade_in, fade_out = min(fade_in, len(mono) // 3), min(fade_out, len(mono) // 3)
    mono[:fade_in] *= np.linspace(0.0, 1.0, fade_in)
    mono[len(mono) - fade_out:] *= np.linspace(1.0, 0.0, fade_out)
    return mono.astype(np.float32)


def main(source, manifest):
    with open(manifest, encoding='utf-8') as f:
        rows = {r['id']: r for r in json.load(f)}
    events = {}
    done = 0
    for name in sorted(os.listdir(source)):
        if not name.endswith('.mp3'):
            continue
        sound_id = name[:-4]
        if sound_id in VOICE:
            continue
        row = rows[sound_id]
        rel = sound_id.replace('.', '/')
        out = os.path.join(PACK, 'sounds', rel + '.ogg')
        os.makedirs(os.path.dirname(out), exist_ok=True)
        data, rate = sf.read(os.path.join(source, name), dtype='float32')
        mono = prepare(data, rate, sound_id, row['length_s'], row.get('loop', False))
        with sf.SoundFile(out, 'w', rate, 1, format='OGG', subtype='VORBIS') as ogg:
            for i in range(0, len(mono), 8192):
                ogg.write(mono[i:i + 8192])
        entry = {'name': 'aetherion:' + rel}
        if len(mono) / rate > 6:
            entry['stream'] = True
        event = row['event'].split(':', 1)[1]
        events.setdefault(event, {'sounds': []})['sounds'].append(entry)
        done += 1
    path = os.path.join(PACK, 'sounds_lullvane.json')
    if os.path.exists(path):
        with open(path, encoding='utf-8') as f:
            for event, entry in json.load(f).items():
                if event.startswith('npc.key.') or event in VOICE:
                    events[event] = entry
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(events, f, indent=2, sort_keys=True)
        f.write('\n')
    print('%d sound files, %d events' % (done, len(events)))


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
