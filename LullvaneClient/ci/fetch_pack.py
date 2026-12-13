#!/usr/bin/env python3
"""Installs the Lullvane modpack (modpack/modrinth.index.json + overrides) into a game directory, for the CI screenshot
run. Every download is checked against the sha512 in the index.

    fetch_pack.py <modpack dir> <game dir>
"""
import hashlib
import json
import os
import shutil
import sys
import time
import urllib.request


def download(url, dest, sha512, size):
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "lullvane-client-ci"})
            with urllib.request.urlopen(req, timeout=60) as r:
                data = r.read()
            if size and len(data) != size:
                raise IOError(f"size {len(data)} != {size}")
            if hashlib.sha512(data).hexdigest() != sha512:
                raise IOError("sha512 mismatch")
            os.makedirs(os.path.dirname(dest), exist_ok=True)
            with open(dest, "wb") as f:
                f.write(data)
            return
        except Exception as e:  # noqa: BLE001 - retried, then reported
            print(f"  {url}: {e} (attempt {attempt + 1})", flush=True)
            time.sleep(2 * (attempt + 1))
    raise SystemExit(f"could not download {url}")


def main():
    pack, game = sys.argv[1], sys.argv[2]
    index = json.load(open(os.path.join(pack, "modrinth.index.json"), encoding="utf-8"))
    for f in index["files"]:
        if f.get("env", {}).get("client") == "unsupported":
            continue
        path = os.path.normpath(f["path"])
        if path.startswith("..") or os.path.isabs(path):
            raise SystemExit(f"bad path in index: {f['path']}")
        dest = os.path.join(game, path)
        print(f"{path}", flush=True)
        download(f["downloads"][0], dest, f["hashes"]["sha512"], f.get("fileSize"))
    overrides = os.path.join(pack, "overrides")
    if os.path.isdir(overrides):
        shutil.copytree(overrides, game, dirs_exist_ok=True)
    print(json.dumps(index.get("dependencies", {})))


if __name__ == "__main__":
    main()
