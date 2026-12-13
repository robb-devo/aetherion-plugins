#!/usr/bin/env python3
"""Works the test client while the probe shows its pages (CI only, called by run.sh).

    drive.py <width> <height> <gui scale> <out dir> <server log>

The probe opens every sample page by itself. The mouse waits in a corner (no tooltip), F1 hides the HUD and the hand
before the first page, and once a page has settled F2 takes the client's own screenshot of it (shots.txt: one line
"<index> <name>" per screenshot, in order; run.sh names the files after it). On a page named tip_* the mouse goes to
slot (4, 2) first, where the probe put an item with a tooltip. A page named hud_* is a HUD scene on a boss bar: F1
shows the HUD for its screenshot and hides it again after. A page named screen_* is a vanilla screen: the probe
opens it, but screen_inventory (the player's own, key E) and the way out of screen_book (Escape) are the client's.
A page named tab_* is the tab list: F1 shows the HUD and Tab is held down for its screenshot.

actions.txt gets one line per action: wall-clock time, what, and the screen position ("saw page <index> <name>" is
where cut_frames.py starts cutting a move_* page's transition out of the recording).
"""
import math
import os
import re
import subprocess
import sys
import time

W, H, SCALE = int(sys.argv[1]), int(sys.argv[2]), int(sys.argv[3])
OUT, SERVER_LOG = sys.argv[4], sys.argv[5]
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


PAGE = re.compile(r'\[probe\] gallery (\d+) (\S+)')
SETTLE = 1.2   # seconds from the probe's log line to the screenshot (a page stays open 2.5 s)


def main():
    note('start gallery gui %dx%d left %d top %d' % (GUI_W, GUI_H, LEFT, TOP))
    xdo('mousemove', 2, H - 2)
    note('move corner', 2, H - 2)
    xdo('key', 'F1')
    note('key F1 (no HUD, no hand)')
    shots = open(os.path.join(OUT, 'shots.txt'), 'w', encoding='utf-8')
    done = set()
    end = time.time() + 1100.0   # 2.5 s a page: room for some 400 pages
    while time.time() < end:
        with open(SERVER_LOG, encoding='utf-8', errors='replace') as f:
            text = f.read()
        fresh = [(int(m.group(1)), m.group(2)) for m in PAGE.finditer(text) if int(m.group(1)) not in done]
        if fresh:
            index, name = fresh[0]
            done.add(index)
            note('saw page %d %s' % (index, name))
            tip = name.startswith('tip_')
            if tip:
                x, y = slot(4, 2)
                xdo('mousemove', x, y)
                note('move tooltip slot', x, y)
            hud = name.startswith('hud_') or name.startswith('tab_')
            if hud:
                time.sleep(0.3)
                xdo('key', 'F1')
                note('key F1 (HUD on for a HUD scene)')
            own = name == 'screen_inventory'
            if own:
                time.sleep(0.3)
                xdo('key', 'e')
                note('key e (the own inventory)')
            pause = name == 'screen_pause'
            if pause:
                time.sleep(0.3)
                xdo('key', 'Escape')
                note('key Escape (the game menu: the client buttons)')
            if name.startswith('click_') and name.endswith('_back'):
                # the kit menu of the page before is still open: a left click on its folded corner (slot 45)
                time.sleep(0.4)
                x, y = slot(0, 5)
                xdo('mousemove', x, y)
                time.sleep(0.2)
                xdo('click', 1)
                note('click the folded corner', x, y)
                time.sleep(0.3)
                xdo('mousemove', 2, H - 2)
                note('move corner', 2, H - 2)
            held = name.startswith('tab_')
            if held:
                xdo('keydown', 'Tab')
                note('key Tab down (the player list)')
            time.sleep(SETTLE)
            xdo('key', 'F2')
            note('key F2 page %d %s' % (index, name))
            if held:
                time.sleep(0.2)
                xdo('keyup', 'Tab')
                note('key Tab up')
            shots.write('%d %s\n' % (index, name))
            shots.flush()
            if hud:
                time.sleep(0.2)
                xdo('key', 'F1')
                note('key F1 (HUD off again)')
            if own or pause or name == 'screen_book':
                time.sleep(0.2)
                xdo('key', 'Escape')
                note('key Escape (a screen only the client closes)')
            if tip:
                time.sleep(0.3)
                xdo('mousemove', 2, H - 2)
                note('move corner', 2, H - 2)
            continue
        if '[probe] gallery done' in text:
            break
        time.sleep(0.02)
    else:
        note('TIMEOUT in the gallery')
    shots.close()
    time.sleep(1.0)
    note('done')


if __name__ == '__main__':
    main()
