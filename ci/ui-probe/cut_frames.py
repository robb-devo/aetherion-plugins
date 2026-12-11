#!/usr/bin/env python3
"""Cuts the transitions out of the probe's recording (CI only, called by run.sh).

    cut_frames.py <video> <record-start.txt> <actions.txt> <out dir>

The recording runs at a fixed 60 frames a second. For every page named move_* (actions.txt: "saw page <index> <name>",
written by drive.py once it has read the probe's log line, which is about half a second after the page opened) the
frames from 1.3 s before that line to 0.7 s after it are looked at; each one that differs from the frame before it is
saved, cropped to the menu, as <index>_<name>/<milliseconds after the line>.png. <index>_<name>.png shows 18 of them
side by side: the last frame of the page before, then what followed from the first frame in which a real part of the
picture changed (a breathing halo alone does not count). index.txt lists what was saved and how much changed.
"""
import os
import re
import subprocess
import sys

import numpy as np
from PIL import Image

FPS = 60
BEFORE, AFTER = 1.3, 0.7
JUMP = 0.006    # share of the menu's pixels that has to change for a frame to count as the page turning
CROP_W = 640
SHEET = 18


def size(video):
    out = subprocess.run(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-show_entries', 'stream=width,height',
                          '-of', 'csv=p=0', video], capture_output=True, text=True, check=True).stdout.strip()
    w, h = out.split(',')[:2]
    return int(w), int(h)


def main():
    video, start_file, actions_file, out = sys.argv[1:5]
    os.makedirs(out, exist_ok=True)
    start = float(open(start_file).read().strip())
    windows = []
    if os.path.exists(actions_file):
        for line in open(actions_file, encoding='utf-8'):
            m = re.match(r'([\d.]+) saw page (\d+) (move_\S+)', line.strip())
            if m:
                at = float(m.group(1)) - start
                windows.append((at - BEFORE, at + AFTER, at, '%02d_%s' % (int(m.group(2)), m.group(3))))
    w, h = size(video)
    x0 = max(0, (w - CROP_W) // 2)
    frame_bytes = w * h * 3
    proc = subprocess.Popen(['ffmpeg', '-nostdin', '-v', 'error', '-i', video, '-f', 'rawvideo', '-pix_fmt', 'rgb24',
                             '-'], stdout=subprocess.PIPE)
    prev = None
    kept = {}
    k = -1
    index = open(os.path.join(out, 'index.txt'), 'w', encoding='utf-8')
    while True:
        buf = proc.stdout.read(frame_bytes)
        if len(buf) < frame_bytes:
            break
        k += 1
        frame = np.frombuffer(buf, dtype=np.uint8).reshape(h, w, 3)[:, x0:x0 + CROP_W]
        t = k / FPS
        share = 1.0 if prev is None else float(np.mean(np.any(frame != prev, axis=2)))
        if share > 0:
            for lo, hi, at, name in windows:
                if lo <= t <= hi:
                    os.makedirs(os.path.join(out, name), exist_ok=True)
                    ms = int(round((t - at) * 1000))
                    file = os.path.join(out, name, '%+05d.png' % ms)
                    Image.fromarray(frame).save(file, compress_level=6)
                    kept.setdefault(name, []).append((ms, file, share))
                    index.write('%s %+d ms %.4f\n' % (name, ms, share))
                    break
        prev = frame.copy()
    proc.wait()
    index.close()
    for name, frames in kept.items():
        # the page before, then the transition: the frame before the first real change, then what followed
        calm = float(np.median([f[2] for f in frames[1:]])) if len(frames) > 1 else 0.0
        late = next((i for i, f in enumerate(frames) if i > 0 and f[0] >= -500), 1)
        turn = next((i for i, f in enumerate(frames) if i > 0 and f[2] >= max(JUMP, 4 * calm)), late)
        picks = frames[max(0, turn - 1):][:SHEET]
        tiles = [Image.open(f[1]).resize((CROP_W // 2, h // 2), Image.NEAREST) for f in picks]
        cols = 6
        rows = (len(tiles) + cols - 1) // cols
        sheet = Image.new('RGB', (cols * (CROP_W // 2), rows * (h // 2)), (20, 20, 22))
        for i, tile in enumerate(tiles):
            sheet.paste(tile, ((i % cols) * (CROP_W // 2), (i // cols) * (h // 2)))
        sheet.save(os.path.join(out, name + '.png'))
    print('%d frames read, %s' % (k + 1, ', '.join('%s: %d' % (n, len(f)) for n, f in kept.items()) or 'no transitions'))


if __name__ == '__main__':
    main()
