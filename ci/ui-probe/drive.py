#!/usr/bin/env python3
"""Moves and clicks the test client's mouse through the skill pages (CI only, called by run.sh).

    drive.py <width> <height> <gui scale> <out dir> <server log> [gallery|anim]

gallery: the probe opens every sample page by itself. The mouse waits in a corner (no slot highlight), F1 hides the
HUD and the hand before the first page, and once a page has settled F2 takes the client's own screenshot of it
(shots.txt: one line "<index> <name>" per screenshot, in order; run.sh names the files after it).
anim: the transition test, clicking through the list and two trees.

Every step waits for the probe's log line of the page it expects (with a timeout), then acts; actions.txt gets one
line per action: wall-clock time, what, and the screen position.
"""
import math
import os
import re
import subprocess
import sys
import time

W, H, SCALE = int(sys.argv[1]), int(sys.argv[2]), int(sys.argv[3])
OUT, SERVER_LOG = sys.argv[4], sys.argv[5]
MODE = sys.argv[6] if len(sys.argv) > 6 else 'gallery'
GUI_W, GUI_H = math.ceil(W / SCALE), math.ceil(H / SCALE)
LEFT, TOP = (GUI_W - 176) // 2, (GUI_H - 222) // 2
LOG = open(os.path.join(OUT, 'actions.txt'), 'a', encoding='utf-8')


def note(what, x=None, y=None):
    line = '%.3f %s%s' % (time.time(), what, '' if x is None else ' %d,%d' % (x, y))
    LOG.write(line + '\n')
    LOG.flush()
    print(line, flush=True)


def slot(c, r):
    """Screen pixel at the middle of slot (column, row) of the 6-row chest."""
    gx = LEFT + 8 + 18 * c + 8
    gy = TOP + 18 + 18 * r + 8
    return gx * SCALE + SCALE // 2, gy * SCALE + SCALE // 2


def xdo(*args):
    subprocess.run(['xdotool'] + [str(a) for a in args], check=False)


def move(c, r, what):
    x, y = slot(c, r)
    xdo('mousemove', x, y)
    note('move ' + what, x, y)


def click(what):
    xdo('click', 1)
    note('click ' + what)


def wait_log(needle, after, timeout=20.0):
    """Waits until the server log has a line with ``needle`` past byte offset ``after``; returns the new offset."""
    end = time.time() + timeout
    while time.time() < end:
        with open(SERVER_LOG, encoding='utf-8', errors='replace') as f:
            f.seek(after)
            text = f.read()
        if needle in text:
            note('saw ' + needle)
            return after + len(text.encode('utf-8'))
        time.sleep(0.05)
    note('TIMEOUT waiting for ' + needle)
    return after


def offset():
    return os.path.getsize(SERVER_LOG)


PAGE = re.compile(r'\[probe\] gallery (\d+) (\S+)')
SETTLE = 1.2   # seconds from the probe's log line to the screenshot (a page stays open 2.5 s)


def gallery():
    note('start gallery gui %dx%d left %d top %d' % (GUI_W, GUI_H, LEFT, TOP))
    xdo('mousemove', 2, H - 2)
    note('move corner', 2, H - 2)
    xdo('key', 'F1')
    note('key F1 (no HUD, no hand)')
    shots = open(os.path.join(OUT, 'shots.txt'), 'w', encoding='utf-8')
    done = set()
    end = time.time() + 240.0
    while time.time() < end:
        with open(SERVER_LOG, encoding='utf-8', errors='replace') as f:
            text = f.read()
        fresh = [(int(m.group(1)), m.group(2)) for m in PAGE.finditer(text) if int(m.group(1)) not in done]
        if fresh:
            index, name = fresh[0]
            done.add(index)
            note('saw page %d %s' % (index, name))
            time.sleep(SETTLE)
            xdo('key', 'F2')
            note('key F2 page %d %s' % (index, name))
            shots.write('%d %s\n' % (index, name))
            shots.flush()
            continue
        if '[probe] gallery done' in text:
            break
        time.sleep(0.05)
    else:
        note('TIMEOUT in the gallery')
    shots.close()
    time.sleep(1.0)
    note('done')


def main():
    if MODE != 'anim':
        gallery()
        return
    note('start gui %dx%d left %d top %d' % (GUI_W, GUI_H, LEFT, TOP))
    xdo('mousemove', W // 2, H // 2)
    time.sleep(1.5)
    # the list: hover Mining's row (its tooltip), then open its tree
    move(3, 0, 'list row 0')
    time.sleep(1.2)
    at = offset()
    click('row 0')
    at = wait_log('[probe] open tree 0', at)
    time.sleep(1.6)
    move(2, 1, 'tree node (2,1)')
    time.sleep(1.2)
    move(0, 5, 'back')
    time.sleep(0.4)
    at = offset()
    click('back')
    at = wait_log('[probe] open list from 0', at)
    time.sleep(1.6)
    # a second skill, from a lower row
    move(4, 3, 'list row 3')
    time.sleep(0.5)
    at = offset()
    click('row 3')
    at = wait_log('[probe] open tree 3', at)
    time.sleep(1.6)
    move(0, 5, 'back')
    time.sleep(0.4)
    at = offset()
    click('back')
    wait_log('[probe] open list from 3', at)
    time.sleep(1.6)
    note('done')


if __name__ == '__main__':
    main()
