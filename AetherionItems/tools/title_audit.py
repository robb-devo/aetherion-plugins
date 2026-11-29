#!/usr/bin/env python3
"""Screen titles that do not fit a small GUI screen (2026-11-29).

    python title_audit.py [repo root] [--all]

The client draws a title at four times and a subtitle at two times the GUI scale and never fits them: with the
default "Auto" scale on a 1708 x 960 window the virtual screen is about 427 px wide, so a title wider than about
106 font px or a subtitle wider than about 213 px runs off both sides. This finds the sendTitle / showTitle /
Title.title calls in every module and measures the string literals in their first two arguments with the
vanilla advances (AetherionCore/src/main/resources/font/advances-1.21.1.bin; bold adds one px per letter).

Literals that are alternatives (EN/DE pairs, a ? b : c) are measured one by one; a concatenation of literals is
measured as a whole. Variables count as nothing, so a dynamic title is reported only by what is fixed in it.
Exit code 1 when something is too wide.
"""
import os
import re
import sys

SCREEN = 427.0
LIMIT = {'title': SCREEN / 4.0, 'subtitle': SCREEN / 2.0}
HERE = os.path.dirname(os.path.abspath(__file__))


def load_advances(root):
    path = os.path.join(root, 'AetherionCore', 'src', 'main', 'resources', 'font', 'advances-1.21.1.bin')
    with open(path, 'rb') as f:
        return f.read()


def unescape(lit):
    out = []
    i = 0
    while i < len(lit):
        c = lit[i]
        if c == '\\' and i + 1 < len(lit):
            n = lit[i + 1]
            if n == 'u':
                out.append(chr(int(lit[i + 2:i + 6], 16)))
                i += 6
                continue
            out.append({'n': '\n', 't': '\t', '"': '"', "'": "'", '\\': '\\'}.get(n, n))
            i += 2
            continue
        out.append(c)
        i += 1
    return ''.join(out)


def width(text, adv):
    """vanilla width of a legacy string: section codes are free, bold adds 1 px per glyph"""
    text = re.sub(r'</?[a-z_#:0-9]+(?::[^>]*)?>', '', text)           # MiniMessage tags
    if re.search(r'&[0-9a-fk-or]', text):                              # '&' codes (BossEngine, SamuraiBoss)
        text = re.sub(r'&([0-9a-fk-orA-FK-OR])', '§\\1', text)
    w = 0
    bold = False
    i = 0
    while i < len(text):
        c = text[i]
        if c == '§' and i + 1 < len(text):
            code = text[i + 1].lower()
            if code == 'l':
                bold = True
            elif code in '0123456789abcdefr' or code == 'x':
                bold = False
            i += 2
            continue
        a = adv[ord(c)] if ord(c) < len(adv) else 0
        if a == 0:
            a = 9 if ord(c) >= 0xE000 else 6
        w += a + (1 if bold and c != ' ' else 0)
        i += 1
    return w


def split_args(src, start):
    """the top-level arguments of the call whose '(' is at src[start]"""
    depth = 0
    args = []
    cur = []
    i = start
    while i < len(src):
        c = src[i]
        if c == '"':
            j = i + 1
            while j < len(src) and src[j] != '"':
                j += 2 if src[j] == '\\' else 1
            cur.append(src[i:j + 1])
            i = j + 1
            continue
        if c == "'":
            j = i + 1
            while j < len(src) and src[j] != "'":
                j += 2 if src[j] == '\\' else 1
            cur.append(src[i:j + 1])
            i = j + 1
            continue
        if c in '([{':
            depth += 1
            if depth > 1:
                cur.append(c)
        elif c in ')]}':
            depth -= 1
            if depth == 0:
                args.append(''.join(cur).strip())
                return args, i
            cur.append(c)
        elif c == ',' and depth == 1:
            args.append(''.join(cur).strip())
            cur = []
        else:
            cur.append(c)
        i += 1
    return args, i


LIT = re.compile(r'"((?:[^"\\]|\\.)*)"')
CALL = re.compile(r'\b(sendTitle|showTitle|Title\.title)\s*\(')
# The plugins' own title helpers (they pass their arguments on to sendTitle / Title.title): the first two
# arguments that carry text are the title and the subtitle.
WRAPPERS = re.compile(r'(?<![\w.])((?:[A-Za-z_][\w]*\.)*)(title|subtitle|titleNear|fanfare|actCard|placeCard|bigTitle|'
                      r'flashTitle|showStage|stageTitle)\s*\(')


TRANSLATIONS = {}


def load_translations(root):
    """BossEngine keeps its German screen titles in a table keyed by the English line (BossTitlesDe)"""
    path = os.path.join(root, 'BossEngine', 'src', 'main', 'java', 'de', 'aetherion', 'bossengine', 'util',
                        'BossTitlesDe.java')
    if os.path.exists(path):
        with open(path, encoding='utf-8') as f:
            src = f.read()
        for m in re.finditer(r'Map\.entry\(\s*"((?:[^"\\]|\\.)*)"\s*,\s*"((?:[^"\\]|\\.)*)"\s*\)', src):
            TRANSLATIONS[unescape(m.group(1))] = unescape(m.group(2))


LANG_UI = {}


def load_lang(root):
    """AetherionQuests' German overlay: ui.<key> values replace the English fallback of LangPack.ui(...)"""
    path = os.path.join(root, 'AetherionQuests', 'src', 'main', 'resources', 'lang', 'de.yml')
    if not os.path.exists(path):
        return
    section = None
    with open(path, encoding='utf-8') as f:
        for line in f:
            top = re.match(r'^(\w+):\s*$', line)
            if top:
                section = top.group(1)
                continue
            m = re.match(r'^  (\w+):\s*"((?:[^"\\]|\\.)*)"\s*$', line)
            if m and section == 'ui':
                LANG_UI[m.group(1)] = unescape(m.group(2))


def measure(expr, adv):
    """widest reading of an argument: alternatives one by one, plain concatenations as a whole"""
    lits = [unescape(m.group(1)) for m in LIT.finditer(expr)]
    if len(lits) == 1 and lits[0] in TRANSLATIONS:
        lits.append(TRANSLATIONS[lits[0]])
        expr = expr + ' ? :'
    key = re.search(r'\.ui\s*\(\s*\w+\s*,\s*"(\w+)"', expr)
    if key and key.group(1) in LANG_UI:
        lits.append(LANG_UI[key.group(1)])
        expr = expr + ' ? :'
    # translation keys ("find_egon_title") are not shown; their fallback text is
    lits = [s for s in lits if not re.fullmatch(r'[a-z0-9]+(?:[_.-][a-z0-9]+)+', s)]
    if 'BOLD' in expr:
        lits = ['§l' + s for s in lits]
    if not lits:
        return 0, ''
    alternative = '?' in expr or re.search(r'\bt\s*\(|\btr\s*\(|\bde\s*\(|\.t\s*\(|lang|german', expr) is not None
    if alternative:
        best = max(lits, key=lambda s: width(s, adv))
        return width(best, adv), best
    joined = ''.join(lits)
    return width(joined, adv), joined


def scan(root, show_all=False):
    adv = load_advances(root)
    load_translations(root)
    load_lang(root)
    hits = []
    for module in sorted(os.listdir(root)):
        src_root = os.path.join(root, module, 'src', 'main', 'java')
        if not os.path.isdir(src_root):
            continue
        for base, _, names in os.walk(src_root):
            for name in names:
                if not name.endswith('.java'):
                    continue
                path = os.path.join(base, name)
                with open(path, encoding='utf-8') as f:
                    src = f.read()
                calls = [(m, False) for m in CALL.finditer(src)] + [(m, True) for m in WRAPPERS.finditer(src)]
                for m, wrapper in calls:
                    args, _ = split_args(src, m.end() - 1)
                    line = src.count('\n', 0, m.start()) + 1
                    # sendTitle(title, subtitle, ...) on a player; showTitle(Title) has the title inside
                    if m.group(1) == 'showTitle' and args and re.search(r'\btitle\s*\(', args[0]):
                        continue
                    if wrapper:
                        # a helper: skip its definition, boss bars and calls without text; the texts are its first
                        # two text args
                        qualifier, name = m.group(1), m.group(2)
                        if any(k in qualifier.lower() for k in ('bar', 'chrome', 'menu', 'page')):
                            continue        # boss bars and menu titles are drawn at the normal GUI scale
                        if qualifier.endswith('Title.'):
                            continue        # Title.title is read with its argument positions above
                        before = src[max(0, m.start() - 40):m.start()]
                        if re.search(r'(void|String|boolean|Component|static)\s+$', before):
                            continue
                        args = [a for a in args if LIT.search(a)][:2]
                        if len(args) == 1 and name == 'subtitle':
                            args = ['', args[0]]
                    for kind, expr in zip(('title', 'subtitle'), args[:2]):
                        w, text = measure(expr, adv)
                        if w == 0:
                            continue
                        over = w > LIMIT[kind]
                        if over or show_all:
                            hits.append((module, os.path.relpath(path, root).replace(os.sep, '/'), line, kind, w,
                                         LIMIT[kind], text, over))
    return hits


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    root = os.path.abspath(args[0]) if args else os.path.normpath(os.path.join(HERE, '..', '..'))
    hits = scan(root, '--all' in sys.argv)
    seen = set()
    unique = []
    for h in hits:
        if (h[1], h[2], h[3]) not in seen and '/hud/' not in h[1]:
            seen.add((h[1], h[2], h[3]))
            unique.append(h)
    hits = unique
    over = [h for h in hits if h[7]]
    for module, path, line, kind, w, limit, text, bad in hits:
        clean = re.sub('§.', '', text).replace('\n', ' ')
        print('%s %s:%d %-8s %3d/%3d px  %s' % ('!!' if bad else '  ', path, line, kind, w, limit, clean[:90]))
    print('%d too wide' % len(over))
    return 1 if over else 0


if __name__ == '__main__':
    sys.exit(main())
