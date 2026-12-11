#!/usr/bin/env python3
"""Downloads the newest Paper build of a Minecraft version, checked against its sha256 (UI probe, CI only).

    fetch_paper.py <version> <out.jar>

Asks PaperMC's Fill API (v3) first and the older v2 API if that fails.
"""
import hashlib
import json
import sys
import time
import urllib.request

UA = {'User-Agent': 'aetherion-ui-probe-ci'}


def get(url, binary=False):
    for attempt in range(4):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                data = r.read()
            return data if binary else json.loads(data)
        except Exception as e:  # noqa: BLE001 - retried, then raised
            print('  %s: %s (attempt %d)' % (url, e, attempt + 1), flush=True)
            time.sleep(2 * (attempt + 1))
    raise SystemExit('could not fetch ' + url)


def v3(version):
    build = get('https://fill.papermc.io/v3/projects/paper/versions/%s/builds/latest' % version)
    dl = build['downloads']['server:default']
    return build['id'], dl['url'], dl['checksums']['sha256']


def v2(version):
    builds = get('https://api.papermc.io/v2/projects/paper/versions/%s/builds' % version)['builds']
    b = builds[-1]
    app = b['downloads']['application']
    url = 'https://api.papermc.io/v2/projects/paper/versions/%s/builds/%d/downloads/%s' % (version, b['build'], app['name'])
    return b['build'], url, app['sha256']


def main():
    version, out = sys.argv[1], sys.argv[2]
    try:
        build, url, sha = v3(version)
    except SystemExit:
        build, url, sha = v2(version)
    data = get(url, binary=True)
    if hashlib.sha256(data).hexdigest() != sha:
        raise SystemExit('sha256 mismatch for ' + url)
    with open(out, 'wb') as f:
        f.write(data)
    print('paper %s build %s (%d bytes)' % (version, build, len(data)))


if __name__ == '__main__':
    main()
