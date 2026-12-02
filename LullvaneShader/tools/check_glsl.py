#!/usr/bin/env python3
"""Compiles and links every program of the built pack (dist/LullvaneShader/shaders) on the local OpenGL driver, the way
Iris would feed it: #includes expanded, option values of a preset applied, Iris' environment defines added after the
#version line. Catches syntax, type and link errors before a slow in-game run. Needs an X display with GLX (Xvfb is
started when DISPLAY is not set) and a driver that offers a 4.5 compatibility context (Mesa llvmpipe does).

    check_glsl.py [--profile Lullvane_Perf] [--set NAME=VALUE ...] [--set !NAME ...] [--worlds world0,world_isle]

Exit code 1 when anything fails; the first lines of each driver error are printed.
"""
import argparse
import ctypes
import os
import re
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
SHADERS = os.path.join(os.path.dirname(HERE), "dist", "LullvaneShader", "shaders")

ENV = """#define MC_VERSION 12101
#define MC_GL_VERSION 450
#define MC_GLSL_VERSION 450
#define MC_OS_LINUX
#define MC_GL_VENDOR_MESA
#define MC_GL_RENDERER_LLVMPIPE
#define IRIS_VERSION 10808
#define IS_IRIS
#define IRIS_FEATURE_CUSTOM_IMAGES
#define IRIS_FEATURE_COMPUTE_SHADERS
#define IRIS_FEATURE_SEPARATE_HARDWARE_SAMPLERS
#define IRIS_FEATURE_BLOCK_EMISSION_ATTRIBUTE
#define IRIS_FEATURE_ENTITY_TRANSLUCENT
#define IRIS_FEATURE_PER_BUFFER_BLENDING
#define MC_RENDER_QUALITY 1.0
#define MC_SHADOW_QUALITY 1.0
#define MC_HAND_DEPTH 0.125
"""
STAGES = ["NONE", "SKY", "SUNSET", "CUSTOM_SKY", "SUN", "MOON", "STARS", "VOID", "TERRAIN_SOLID", "TERRAIN_CUTOUT_MIPPED",
          "TERRAIN_CUTOUT", "ENTITIES", "BLOCK_ENTITIES", "DESTROYED_BLOCKS", "OUTLINE", "DEBUG", "HAND_SOLID",
          "TERRAIN_TRANSLUCENT", "TRIPWIRE", "PARTICLES", "CLOUDS", "RAIN_SNOW", "WORLD_BORDER", "HAND_TRANSLUCENT"]
ENV += "".join("#define MC_RENDER_STAGE_%s %d\n" % (n, i) for i, n in enumerate(STAGES))


# ------------------------------------------------------------------ GL context (GLX through ctypes)
def gl_context():
    if not os.environ.get("DISPLAY"):
        subprocess.Popen(["Xvfb", ":77", "-screen", "0", "64x64x24", "-nolisten", "tcp"],
                         stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        os.environ["DISPLAY"] = ":77"
        time.sleep(1.5)
    os.environ.setdefault("LIBGL_ALWAYS_SOFTWARE", "1")
    os.environ.setdefault("MESA_GL_VERSION_OVERRIDE", "4.5COMPAT")
    os.environ.setdefault("MESA_GLSL_VERSION_OVERRIDE", "450")
    x11 = ctypes.CDLL("libX11.so.6")
    gl = ctypes.CDLL("libGL.so.1")
    x11.XOpenDisplay.restype = ctypes.c_void_p
    x11.XOpenDisplay.argtypes = [ctypes.c_char_p]
    dpy = x11.XOpenDisplay(None)
    if not dpy:
        raise SystemExit("no X display")
    attrs = (ctypes.c_int * 11)(4, 8, 1, 9, 1, 10, 1, 5, 12, 24, 0)  # GLX_RGBA, R/G/B 1, DOUBLEBUFFER, DEPTH 24
    gl.glXChooseVisual.restype = ctypes.c_void_p
    gl.glXChooseVisual.argtypes = [ctypes.c_void_p, ctypes.c_int, ctypes.c_void_p]
    x11.XDefaultScreen.argtypes = [ctypes.c_void_p]
    vi = gl.glXChooseVisual(dpy, x11.XDefaultScreen(dpy), attrs)
    if not vi:
        raise SystemExit("no GLX visual")
    gl.glXCreateContext.restype = ctypes.c_void_p
    gl.glXCreateContext.argtypes = [ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p, ctypes.c_int]
    ctx = gl.glXCreateContext(dpy, vi, None, 1)
    x11.XRootWindow.restype = ctypes.c_ulong
    x11.XRootWindow.argtypes = [ctypes.c_void_p, ctypes.c_int]
    x11.XCreateSimpleWindow.restype = ctypes.c_ulong
    x11.XCreateSimpleWindow.argtypes = [ctypes.c_void_p, ctypes.c_ulong] + [ctypes.c_int] * 4 + [ctypes.c_uint, ctypes.c_ulong, ctypes.c_ulong]
    win = x11.XCreateSimpleWindow(dpy, x11.XRootWindow(dpy, x11.XDefaultScreen(dpy)), 0, 0, 16, 16, 0, 0, 0)
    gl.glXMakeCurrent.argtypes = [ctypes.c_void_p, ctypes.c_ulong, ctypes.c_void_p]
    if not gl.glXMakeCurrent(dpy, win, ctx):
        raise SystemExit("glXMakeCurrent failed")
    gl.glXGetProcAddressARB.restype = ctypes.c_void_p
    gl.glXGetProcAddressARB.argtypes = [ctypes.c_char_p]

    def fn(name, res, *args):
        return ctypes.CFUNCTYPE(res, *args)(gl.glXGetProcAddressARB(name.encode()))

    gl.glGetString.restype = ctypes.c_char_p
    api = {
        "version": gl.glGetString(0x1F02).decode(),
        "renderer": gl.glGetString(0x1F01).decode(),
        "create": fn("glCreateShader", ctypes.c_uint, ctypes.c_uint),
        "source": fn("glShaderSource", None, ctypes.c_uint, ctypes.c_int, ctypes.POINTER(ctypes.c_char_p), ctypes.c_void_p),
        "compile": fn("glCompileShader", None, ctypes.c_uint),
        "shaderiv": fn("glGetShaderiv", None, ctypes.c_uint, ctypes.c_uint, ctypes.POINTER(ctypes.c_int)),
        "shaderlog": fn("glGetShaderInfoLog", None, ctypes.c_uint, ctypes.c_int, ctypes.c_void_p, ctypes.c_char_p),
        "delshader": fn("glDeleteShader", None, ctypes.c_uint),
        "program": fn("glCreateProgram", ctypes.c_uint),
        "attach": fn("glAttachShader", None, ctypes.c_uint, ctypes.c_uint),
        "link": fn("glLinkProgram", None, ctypes.c_uint),
        "programiv": fn("glGetProgramiv", None, ctypes.c_uint, ctypes.c_uint, ctypes.POINTER(ctypes.c_int)),
        "programlog": fn("glGetProgramInfoLog", None, ctypes.c_uint, ctypes.c_int, ctypes.c_void_p, ctypes.c_char_p),
        "delprogram": fn("glDeleteProgram", None, ctypes.c_uint),
    }
    return api


def compile_shader(api, kind, src):
    sh = api["create"](kind)
    arr = (ctypes.c_char_p * 1)(src.encode())
    api["source"](sh, 1, arr, None)
    api["compile"](sh)
    ok = ctypes.c_int()
    api["shaderiv"](sh, 0x8B81, ctypes.byref(ok))
    log = ctypes.create_string_buffer(65536)
    api["shaderlog"](sh, 65536, None, log)
    return sh, bool(ok.value), log.value.decode(errors="replace")


def link(api, shaders):
    p = api["program"]()
    for s in shaders:
        api["attach"](p, s)
    api["link"](p)
    ok = ctypes.c_int()
    api["programiv"](p, 0x8B82, ctypes.byref(ok))
    log = ctypes.create_string_buffer(65536)
    api["programlog"](p, 65536, None, log)
    api["delprogram"](p)
    return bool(ok.value), log.value.decode(errors="replace")


# ------------------------------------------------------------------ preprocessing like Iris
def expand(path, seen=None):
    out = []
    for line in open(path, encoding="utf-8").read().split("\n"):
        m = re.match(r'\s*#include\s+"([^"]+)"', line)
        if m:
            inc = m.group(1)
            target = os.path.join(SHADERS, inc.lstrip("/")) if inc.startswith("/") else os.path.join(os.path.dirname(path), inc)
            out.append(expand(os.path.normpath(target)))
        else:
            out.append(line)
    return "\n".join(out)


def apply_options(src, opts):
    """opts: NAME -> value string, or NAME -> True/False for toggles (like Iris rewriting the #define lines)."""
    def repl(m):
        indent, comment, name, value, rest = m.group(1), m.group(2), m.group(3), m.group(4), m.group(5)
        if name not in opts:
            return m.group(0)
        v = opts[name]
        if v is True:
            return "%s#define %s%s%s" % (indent, name, " " + value if value else "", rest)
        if v is False:
            return "%s//#define %s%s%s" % (indent, name, " " + value if value else "", rest)
        return "%s#define %s %s%s" % (indent, name, v, rest)
    src = re.sub(r"(?m)^(\s*)(//)?\s*#define\s+([A-Za-z_]\w*)(?:\s+([^\s/]+))?(.*)$", repl, src)

    def crepl(m):
        name = m.group(3)
        if name in opts and opts[name] not in (True, False):
            return "%sconst %s %s = %s;%s" % (m.group(1), m.group(2), name, opts[name], m.group(5))
        return m.group(0)
    return re.sub(r"(?m)^(\s*)const\s+(int|float|bool)\s+(\w+)\s*=\s*([^;]+);(.*)$", crepl, src)


def with_env(src):
    lines = src.split("\n")
    i = 0
    while i < len(lines) and (lines[i].startswith("#version") or lines[i].startswith("#extension") or not lines[i].strip()):
        i += 1
    return "\n".join(lines[:i] + [ENV] + lines[i:])


def profile_options(name):
    props = open(os.path.join(SHADERS, "shaders.properties"), encoding="utf-8").read()
    m = re.search(r"(?m)^profile\.%s\s*=\s*(.*)$" % re.escape(name), props)
    if not m:
        raise SystemExit("no profile " + name)
    return parse_sets(m.group(1).split())


def parse_sets(items):
    opts = {}
    for it in items:
        if it.startswith("!"):
            opts[it[1:]] = False
        elif "=" in it:
            k, v = it.split("=", 1)
            opts[k] = v
        else:
            opts[it] = True
    return opts


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--profile")
    ap.add_argument("--set", action="append", default=[])
    ap.add_argument("--worlds")
    ap.add_argument("--programs")
    a = ap.parse_args()
    opts = profile_options(a.profile) if a.profile else {}
    opts.update(parse_sets(a.set))
    api = gl_context()
    print("driver:", api["renderer"], "|", api["version"])
    worlds = a.worlds.split(",") if a.worlds else sorted(d for d in os.listdir(SHADERS) if d.startswith("world"))
    want = a.programs.split(",") if a.programs else None
    fails = 0
    total = 0
    cache = {}
    for w in worlds:
        folder = os.path.join(SHADERS, w)
        progs = sorted({f.rsplit(".", 1)[0] for f in os.listdir(folder)})
        for p in progs:
            if want and p not in want:
                continue
            stages = []
            for ext, kind in (("vsh", 0x8B31), ("fsh", 0x8B30), ("csh", 0x91B9)):
                f = os.path.join(folder, p + "." + ext)
                if os.path.exists(f):
                    stages.append((ext, kind, with_env(apply_options(expand(f), opts))))
            key = tuple(s[2] for s in stages)
            total += 1
            if key in cache:
                continue
            compiled = []
            bad = False
            for ext, kind, src in stages:
                sh, ok, log = compile_shader(api, kind, src)
                compiled.append(sh)
                if not ok:
                    bad = True
                    fails += 1
                    print("FAIL compile %s/%s.%s" % (w, p, ext))
                    for line in log.strip().split("\n")[:8]:
                        print("   ", line[:300])
            if not bad:
                ok, log = link(api, compiled)
                if not ok:
                    fails += 1
                    print("FAIL link %s/%s" % (w, p))
                    for line in log.strip().split("\n")[:8]:
                        print("   ", line[:300])
            for sh in compiled:
                api["delshader"](sh)
            cache[key] = bad
    print("%d programs, %d unique, %d failures" % (total, len(cache), fails))
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
