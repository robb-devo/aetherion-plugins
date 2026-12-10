#!/bin/bash
# Read-only survey for the Exile area polish (2026-12-10): copies the region files of the Exile world (mmo-c) and of
# the Borderlands' region of the main world (mmo-r) into one tar under staging/exilesurvey, plus three small text
# extracts (positions only). Changes nothing on any server but asks both for a plain "save-all" first.
set -u
. /root/aetherion-ops/ae-lib.sh
OPS=/root/aetherion-ops
OUT=$OPS/staging/exilesurvey
rm -rf "$OUT"; mkdir -p "$OUT/data"
dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
C=$(dir_of mmoc); R=$(dir_of mmor)
[ -d "$C" ] && [ -d "$R" ] || { echo "!! server dirs not found"; exit 1; }
for a in mmoc mmor; do timeout 15 python3 "$OPS/ae-rcon.py" "$a" "save-all" >/dev/null 2>&1; done
sleep 8
level() { grep -E '^level-name=' "$1/server.properties" | cut -d= -f2- | tr -d '\r'; }
EX="$C/aetherion_exile"
[ -d "$EX/region" ] || EX=$(ls -d "$C"/*/ 2>/dev/null | grep -i exile | head -1); EX=${EX%/}
MW="$R/$(level "$R")"
echo "exile world: $(basename "$EX")   main world: $(basename "$MW")"
mkdir -p "$OUT/data/mmoc/region" "$OUT/data/mmoc/entities" "$OUT/data/mmor/region" "$OUT/data/mmor/entities"
echo "exile region files:"; ls -l "$EX/region" | awk '{print "  " $5, $9}'
for f in "$EX"/region/r.*.mca; do
  b=$(basename "$f"); x=$(echo "$b" | cut -d. -f2); z=$(echo "$b" | cut -d. -f3)
  if [ "$x" -ge -2 ] && [ "$x" -le 1 ] && [ "$z" -ge -2 ] && [ "$z" -le 1 ] && [ -s "$f" ]; then
    cp "$f" "$OUT/data/mmoc/region/"; [ -s "$EX/entities/$b" ] && cp "$EX/entities/$b" "$OUT/data/mmoc/entities/"
  fi
done
cp "$MW/region/r.0.0.mca" "$OUT/data/mmor/region/" 2>/dev/null
[ -s "$MW/entities/r.0.0.mca" ] && cp "$MW/entities/r.0.0.mca" "$OUT/data/mmor/entities/"
python3 - "$C" "$R" "$OUT/data" <<'PY'
import os, re, sys, glob
c, r, out = sys.argv[1:4]
BAD = re.compile(r'(?i)secret|pass|token|key|host|port|url|address|webhook|://|\b\d{1,3}(\.\d{1,3}){3}\b')
def block(path, tops):
    """the named top-level blocks of a yaml file, lines that could carry access data dropped"""
    res, on = [], False
    try:
        for line in open(path, encoding='utf-8', errors='replace'):
            if line[:1] not in (' ', '\t', '#', '\n', '\r', '-'):
                on = line.split(':')[0].strip() in tops
            if on and not BAD.search(line):
                res.append(line.rstrip('\n'))
    except OSError as e:
        res.append('# missing: %s' % e.__class__.__name__)
    return res
def npcs(path):
    keep = re.compile(r'^\s*(name|displayName|type|world|x|y|z|yaw|pitch):')
    res = []
    try:
        for line in open(path, encoding='utf-8', errors='replace'):
            if keep.match(line) or re.match(r'^\s{0,4}[^\s#][^:]*:\s*$', line):
                if len(line) < 200 and not BAD.search(line):
                    res.append(line.rstrip('\n'))
    except OSError as e:
        res.append('# missing: %s' % e.__class__.__name__)
    return res
for alias, d in (('mmoc', c), ('mmor', r)):
    with open(os.path.join(out, alias, 'extract.txt'), 'w', encoding='utf-8') as f:
        f.write('## AetherionCore config: exile, places\n')
        f.write('\n'.join(block(os.path.join(d, 'plugins/AetherionCore/config.yml'), ('exile', 'places'))) + '\n')
        f.write('## AetherionItems config: exile-rifts, borderlands\n')
        f.write('\n'.join(block(os.path.join(d, 'plugins/AetherionItems/config.yml'),
                                ('exile-rifts', 'borderlands', 'borderlands-ground', 'patrol-wrecks', 'mob-zones'))) + '\n')
        for p in sorted(glob.glob(os.path.join(d, 'plugins/*/places.yml'))):
            f.write('## %s\n' % os.path.relpath(p, d))
            f.write('\n'.join(l.rstrip('\n') for l in open(p, encoding='utf-8', errors='replace') if not BAD.search(l)) + '\n')
        f.write('## FancyNpcs: names and places only\n')
        f.write('\n'.join(npcs(os.path.join(d, 'plugins/FancyNpcs/npcs.yml'))) + '\n')
PY
tar cf "$OUT/exile-survey.tar" -C "$OUT/data" .
rm -rf "$OUT/data"
echo "files in the tar:"; tar tvf "$OUT/exile-survey.tar" | awk '{print "  " $3, $6}'
echo "SURVEY READY $(stat -c %s "$OUT/exile-survey.tar") bytes: $OUT/exile-survey.tar"
