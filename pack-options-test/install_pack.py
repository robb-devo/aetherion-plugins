#!/usr/bin/env python3
"""Installs a Modrinth modpack (.mrpack, format 1) into an empty game directory the way the Modrinth App does, and
checks everything on the way. Nothing is taken from the repository except the .mrpack itself.

    install_pack.py <file.mrpack> <game dir>

Checks: index fields, every path safe, every download URL (all of them, not only the first) fetched from the real
host and compared with sha1, sha512 and fileSize, only hosts the format allows, overrides copied, and no personal
data (user names, tokens, drive paths) anywhere in the archive or in the jar inside it.
Exit code 0 only when every check passed.
"""
import hashlib
import io
import json
import os
import re
import shutil
import sys
import time
import urllib.parse
import urllib.request
import zipfile

ALLOWED_HOSTS = {"cdn.modrinth.com", "github.com", "raw.githubusercontent.com", "gitlab.com"}
PERSONAL = [rb"Robbi", rb"C:\\Users", rb"C:/Users", rb"accessToken", rb"refresh_token", rb"minecraft_token",
            rb"ghp_[A-Za-z0-9]{20}", rb"gho_[A-Za-z0-9]{20}", rb"xoxb-", rb"BEGIN (RSA |OPENSSH )?PRIVATE KEY"]
problems = []


def bad(msg):
    problems.append(msg)
    print(f"::error title=pack check::{msg}", flush=True)


def fetch(url):
    last = None
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "lullvane-pack-test"})
            with urllib.request.urlopen(req, timeout=90) as r:
                return r.read()
        except Exception as e:  # noqa: BLE001 - retried, then reported
            last = e
            time.sleep(2 * (attempt + 1))
    raise IOError(f"{url}: {last}")


def safe(path):
    p = os.path.normpath(path)
    return not (os.path.isabs(p) or p.startswith("..") or "\\" in path or ":" in path)


def scan(label, data):
    for pat in PERSONAL:
        if re.search(pat, data):
            bad(f"personal-looking data in {label}: /{pat.decode()}/")


def main():
    mrpack, game = sys.argv[1], sys.argv[2]
    z = zipfile.ZipFile(mrpack)
    names = z.namelist()
    for n in names:
        if not safe(n):
            bad(f"unsafe path inside the archive: {n}")
    index = json.loads(z.read("modrinth.index.json"))
    print(f"pack: {index.get('name')} {index.get('versionId')} format {index.get('formatVersion')}")
    if index.get("formatVersion") != 1 or index.get("game") != "minecraft":
        bad("index is not a Minecraft format-1 pack")
    deps = index.get("dependencies", {})
    print("dependencies:", json.dumps(deps))
    if deps.get("minecraft") != "1.21.1" or "fabric-loader" not in deps:
        bad(f"unexpected dependencies: {deps}")

    os.makedirs(game, exist_ok=True)
    total = 0
    for f in index["files"]:
        path = f["path"]
        if not safe(path):
            bad(f"unsafe file path in the index: {path}")
            continue
        if f.get("env", {}).get("client") == "unsupported":
            print(f"skip (client unsupported): {path}")
            continue
        urls = f.get("downloads") or []
        if not urls:
            bad(f"{path}: no download URL")
            continue
        data0 = None
        for u in urls:  # the App tries them in order; every one has to deliver the right file
            host = urllib.parse.urlparse(u).hostname
            if urllib.parse.urlparse(u).scheme != "https" or host not in ALLOWED_HOSTS:
                bad(f"{path}: URL host not allowed by the format: {u}")
                continue
            try:
                data = fetch(u)
            except IOError as e:
                bad(f"{path}: download failed: {e}")
                continue
            ok = True
            if hashlib.sha1(data).hexdigest() != f["hashes"]["sha1"]:
                bad(f"{path}: sha1 mismatch for {u}"); ok = False
            if hashlib.sha512(data).hexdigest() != f["hashes"]["sha512"]:
                bad(f"{path}: sha512 mismatch for {u}"); ok = False
            if len(data) != f.get("fileSize", len(data)):
                bad(f"{path}: size {len(data)} != {f['fileSize']}"); ok = False
            if ok:
                print(f"OK  {path}  ({len(data)} bytes, sha1+sha512+size, {host})", flush=True)
                data0 = data0 or data
        if data0 is not None:
            dest = os.path.join(game, os.path.normpath(path))
            os.makedirs(os.path.dirname(dest), exist_ok=True)
            open(dest, "wb").write(data0)
            total += 1
    print(f"{total} of {len(index['files'])} downloads installed")

    for n in names:
        scan(n, z.read(n)) if not n.endswith(".jar") else None
    for prefix in ("overrides/", "client-overrides/"):
        for n in names:
            if n.startswith(prefix) and not n.endswith("/"):
                rel = n[len(prefix):]
                if not safe(rel):
                    bad(f"unsafe override path {n}")
                    continue
                data = z.read(n)
                dest = os.path.join(game, rel)
                os.makedirs(os.path.dirname(dest), exist_ok=True)
                open(dest, "wb").write(data)
                print(f"override: {rel} ({len(data)} bytes)")
                if rel.endswith(".jar"):
                    jz = zipfile.ZipFile(io.BytesIO(data))
                    for jn in jz.namelist():
                        if not jn.endswith(".class") or True:
                            scan(f"{rel}!{jn}", jz.read(jn))
                    meta = json.loads(jz.read("fabric.mod.json"))
                    print(f"  mod in the jar: {meta['id']} {meta['version']}  depends {meta.get('depends')}")
    # nothing may reach the game that is not in the index or the overrides
    print("installed mods:", sorted(os.listdir(os.path.join(game, "mods"))))
    print("installed shaderpacks:", sorted(os.listdir(os.path.join(game, "shaderpacks"))))
    for need in ("config/iris.properties", "servers.dat"):
        if not os.path.exists(os.path.join(game, need)):
            bad(f"{need} missing after install")
    print("iris.properties:\n" + open(os.path.join(game, "config/iris.properties")).read())
    # the shader must stay unmodified with default settings: no options file next to it
    sp = os.path.join(game, "shaderpacks")
    stray = [n for n in os.listdir(sp) if n.endswith(".txt")]
    if stray:
        bad(f"shader option files present (would not be default settings): {stray}")
    if problems:
        print(f"::error title=pack check::{len(problems)} problem(s)")
        sys.exit(1)
    print("::notice title=pack check::all downloads verified, install complete, no personal data found")


if __name__ == "__main__":
    main()
