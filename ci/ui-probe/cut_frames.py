#!/usr/bin/env python3
"""Keeps the frames of the probe's recording where the screen changed (CI only, called by run.sh).

    cut_frames.py <video> <record-start.txt> <actions.txt> <out dir>

The recording runs at a fixed 60 frames a second; a frame that differs from the one before it is saved as
<seconds since the recording started>.png (cursor moves, tooltips, the transitions), and so is the frame one second
after each burst of changes (the settled page). index.txt lists them with the nearest action of drive.py.
"""
import hashlib
import os
import subprocess
import sys

import numpy as np
from PIL import Image

FPS = 60
MAX_FRAMES = 900


def size(video):
    out = subprocess.run(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-show_entries', 'stream=width,height',
                          '-of', 'csv=p=0', video], capture_output=True, text=True, check=True).stdout.strip()
    w, h = out.split(',')[:2]
    return int(w), int(h)


def main():
    video, start_file, actions_file, out = sys.argv[1:5]
    os.makedirs(out, exist_ok=True)
    start = float(open(start_file).read().strip())
    actions = []
    if os.path.exists(actions_file):
        for line in open(actions_file, encoding='utf-8'):
            t, _, what = line.strip().partition(' ')
            actions.append((float(t) - start, what))
    w, h = size(video)
    frame_bytes = w * h * 3
    proc = subprocess.Popen(['ffmpeg', '-nostdin', '-v', 'error', '-i', video, '-f', 'rawvideo', '-pix_fmt', 'rgb24',
                             '-'], stdout=subprocess.PIPE)
    prev = None
    saved = []
    quiet_since = None
    k = -1
    index = open(os.path.join(out, 'index.txt'), 'w', encoding='utf-8')
    while True:
        buf = proc.stdout.read(frame_bytes)
        if len(buf) < frame_bytes:
            break
        k += 1
        frame = np.frombuffer(buf, dtype=np.uint8).reshape(h, w, 3)
        t = k / FPS
        if k % FPS == 0:
            print('frame %d t %.1f md5 %s' % (k, t, hashlib.md5(buf).hexdigest()[:10]), flush=True)
        changed = prev is None or np.any(frame != prev)
        keep = changed
        if not changed and quiet_since is not None and k - quiet_since == FPS:
            keep = True   # one second after the last change: the settled page
        if changed:
            quiet_since = k
        if keep and len(saved) < MAX_FRAMES:
            name = '%07.3f.png' % t
            Image.fromarray(frame).save(os.path.join(out, name), optimize=False, compress_level=3)
            near = min(actions, key=lambda a: abs(a[0] - t)) if actions else (0.0, '')
            diff = 0 if prev is None else int(np.count_nonzero(np.any(frame != prev, axis=2)))
            index.write('%s changed_px=%d near=%+.2fs %s\n' % (name, diff, t - near[0], near[1]))
            saved.append(name)
        prev = frame
    proc.wait()
    index.close()
    print('%d frames read, %d saved' % (k + 1, len(saved)))


if __name__ == '__main__':
    main()
