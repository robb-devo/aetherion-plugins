# Chain shaft round (2026-12-04, PR #279 with #281): what go.sh, rollback.sh, stage.sh and waitdone.sh share.
# Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# the four backends that load AetherionMining
ORDER="${ORDER:-mmot mmor mmoc mmom}"
# every jar of this round; a backend gets exactly those it already loads (never a plugin it does not run)
ALL_PLUGINS="AetherionMining"
shopt -s nullglob

dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
# plugins_of <alias>: the round's plugins this backend already loads
plugins_of() {
  local d pl out=""
  d=$(dir_of "$1"); [ -n "$d" ] || return 0
  for pl in $ALL_PLUGINS; do
    [ -n "$(jars_named "$d" "$pl")" ] && out="$out $pl"
  done
  echo $out
}
# every java process whose working directory is $1
java_all() {
  local x
  for x in $(pgrep -x java); do [ "$(readlink -f /proc/$x/cwd 2>/dev/null)" = "$1" ] && echo "$x"; done
}
java_of() { local x; x=$(java_all "$1" | head -1); [ -n "$x" ] && echo "$x"; }
plugname() {
  python3 -c '
import sys, zipfile, re
try:
    t = zipfile.ZipFile(sys.argv[1]).read("plugin.yml").decode("utf-8", "replace")
    m = re.search(r"^name:\s*[\x27\x22]?([^\x27\x22\s]+)", t, re.M)
    print(m.group(1) if m else "")
except Exception:
    print("")' "$1"
}
# jars_named <server dir> <plugin>: the jars directly in its plugins folder whose plugin.yml has that name
jars_named() { local j; for j in "$1"/plugins/*.jar; do [ "$(plugname "$j")" = "$2" ] && basename "$j"; done; }
short() { sha256sum < "$1" | cut -c1-8; }
full() { sha256sum < "$1" | cut -c1-64; }
sha1_of() { sha1sum < "$1" | cut -c1-40; }
rcon() { timeout 15 python3 "$OPS/ae-rcon.py" "$1" "$2" 2>&1 | sed 's/\xc2\xa7.//g; s/§.//g'; }
players() { rcon "$1" list | head -1 | cut -c1-120; }
count() { players "$1" | grep -oE '[0-9]+' | head -1; }
nodir() { sed -E 's#dir=[^ ]+ ?##'; }
# what may leave the server in a report: no server ids, urls, addresses or ports
san() {
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)]*[^ ,):]#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#:[0-9]{4,5}([^0-9]|$)#:<port>\1#g'
}

# snap <dir>: "<inode> <lines>" of its latest.log, taken before a start
snap() { local L="$1/logs/latest.log"; echo "$(stat -c %i "$L" 2>/dev/null || echo 0) $(wc -l < "$L" 2>/dev/null || echo 0)"; }
# boot_log <dir> <inode> <lines>: what the log got since that snap (all of it when the log was rotated)
boot_log() {
  local L="$1/logs/latest.log"
  [ -f "$L" ] || return 0
  # a new inode, or the same inode (reused) with fewer lines than at the snap: a new log, all of it
  if [ "$(stat -c %i "$L")" != "$2" ] || [ "$(wc -l < "$L")" -lt "$3" ]; then cat "$L"; else tail -n +"$(( $3 + 1 ))" "$L"; fi
}
# wait_boot <dir> <inode> <lines> <seconds>: the boot since that snap logged Done
wait_boot() {
  local end=$((SECONDS + $4))
  while (( SECONDS < end )); do
    boot_log "$1" "$2" "$3" | grep -q 'Done (' && return 0
    sleep 1
  done
  return 1
}
# start_server <alias> <dir>: ae-start.sh, then its java within 20 s (a stale bash wrapper is removed once)
start_server() {
  local a=$1 d=$2 i x
  bash "$OPS/ae-start.sh" "$a" 2>&1 | tail -1 | nodir
  for i in $(seq 1 20); do java_of "$d" >/dev/null && return 0; sleep 1; done
  echo "no java for $a after 20 s - removing a stale wrapper, starting again"
  for x in $(pgrep -f 'java.*paper\.jar'); do
    [ "$(readlink -f /proc/$x/cwd 2>/dev/null)" = "$d" ] && [ "$(ps -o comm= -p "$x")" != java ] \
      && { echo "  kill stale $x ($(ps -o comm= -p "$x"))"; kill "$x"; }
  done
  sleep 2
  bash "$OPS/ae-start.sh" "$a" 2>&1 | tail -1 | nodir
  for i in $(seq 1 20); do java_of "$d" >/dev/null && return 0; sleep 1; done
  return 1
}
# stop_server <alias> <dir>: ae-stop.sh (rcon stop; with players its countdown), then no java within 90 s
stop_server() {
  local i
  bash "$OPS/ae-stop.sh" "$1" 2>&1 | tail -1 | nodir
  for i in $(seq 1 90); do java_of "$2" >/dev/null || return 0; sleep 1; done
  return 1
}

# boot_check <alias> <dir> <inode> <lines>: BOOT_OK=1 when this boot came up with every plugin of the round
boot_check() {
  local a=$1 d=$2 B pl
  BOOT_OK=0
  wait_boot "$d" "$3" "$4" 240 || { echo "!! $a: no Done ( within 240 s"; return 0; }
  sleep 8
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  grep -E "Done \(|Error occurred while enabling|Could not load" "$B" \
    | sed 's/^\[[0-9:]* //' | san | cut -c1-160 | head -10
  BOOT_ERRS="$(grep -cE '(ERROR|SEVERE)\]:' "$B") ERROR/SEVERE, $(grep -cE 'at de\.aetherion\.' "$B") stack lines at de.aetherion (this start only)"
  echo "  $BOOT_ERRS"
  grep -E '(ERROR|SEVERE)\]:' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -6
  grep -E 'at de\.aetherion\.' "$B" | san | cut -c1-200 | head -4
  BOOT_OK=1
  grep -q 'Done (' "$B" || BOOT_OK=0
  grep -qE "Error occurred while enabling|Could not load '?plugins/Aether" "$B" && BOOT_OK=0
  grep -q "Enabling AetherionCore v" "$B" || { echo "!! $a: AetherionCore was not enabled"; BOOT_OK=0; }
  grep -qE "NoSuchMethodError|NoClassDefFoundError|IncompatibleClassChangeError" "$B" && { echo "!! $a: a linkage error in the boot"; BOOT_OK=0; }
  for pl in $(plugins_of "$a"); do
    grep -qE "Enabling $pl v" "$B" || { echo "!! $a: $pl was not enabled"; BOOT_OK=0; }
    grep -qE "Disabling $pl v" "$B" && { echo "!! $a: $pl disabled itself"; BOOT_OK=0; }
  done
  if [ "$a" = mmor ]; then
    grep -iE "lullveins" "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -4
  fi
  rm -f "$B"
}

# restore_server <alias> <dir>: the jars from the backup back in place (server down)
restore_server() {
  local a=$1 d=$2 p="$2/plugins" f pl j
  [ -d "$BK/$a" ] || { echo "!! no backup $BK/$a"; return 1; }
  for f in "$BK/$a"/*.jar; do
    pl=$(plugname "$f")
    [ -n "$pl" ] || { echo "!! $(basename "$f"): no plugin.yml name"; continue; }
    for j in $(jars_named "$d" "$pl"); do rm -f "$p/$j" "$p/.paper-remapped/$j"; done
    cp -p "$f" "$p/$(basename "$f")"
    rm -f "$p/.paper-remapped/$(basename "$f")"
    echo "  $a/$(basename "$f") back ($(short "$p/$(basename "$f")"))"
  done
}

# ------------------------------------------------------------------ the shaft's spot on the Mining Isle (mmo-r), read only
# shaft-isle in lullveins.yml: 18.5 90 590.5, Lantern Row's square. The field round it: x 15..21, z 587..593, ground y 89.
SPOT_X=18; SPOT_Y=90; SPOT_Z=590
FIELD="15 587 21 593"
# dim_of <server dir> <world>: the dimension id of that world on this server
dim_of() {
  local lv
  lv=$(grep -E '^level-name=' "$1/server.properties" 2>/dev/null | head -1 | cut -d= -f2- | tr -d '\r')
  if [ "$lv" = "$2" ]; then echo minecraft:overworld; else echo "minecraft:$2"; fi
}
rq() { rcon mmor "$1" < /dev/null | head -1; }
# spot_probe <server dir>: the field's ground, the air over it, what stands near it. Sets SPOT_BAD=1 when the field is
# not as the survey saw it. The chunks are force-loaded for the look and released again.
spot_probe() {
  local d=$1 D x z r paved=0 other=0 notloaded=0 air ents ours
  SPOT_BAD=0
  D=$(dim_of "$d" world)
  rq "execute in $D run forceload add $FIELD" > /dev/null
  sleep 4
  for x in 15 16 17 18 19 20 21; do
    for z in 587 588 589 590 591 592 593; do
      r=$(rq "execute in $D if block $x 89 $z minecraft:dead_brain_coral_block")
      case "$r" in
        *"Test passed"*) paved=$((paved + 1)); continue ;;
        *"not loaded"*) notloaded=$((notloaded + 1)); continue ;;
      esac
      if rq "execute in $D if block $x 89 $z minecraft:tuff" | grep -q 'Test passed' \
        || rq "execute in $D if block $x 89 $z minecraft:cobblestone" | grep -q 'Test passed'; then paved=$((paved + 1))
      else other=$((other + 1)); echo "    $x 89 $z is not the square's paving"; fi
    done
  done
  # the 7 x 7 x 8 over the field against the same field high in the sky (all air): equal = nothing stands there
  air=$(rq "execute in $D if blocks 15 90 587 21 97 593 15 300 587 all" | cut -c1-60)
  ents=$(rq "execute in $D positioned $SPOT_X.5 $SPOT_Y $SPOT_Z.5 if entity @e[type=!minecraft:player,distance=..7]" | cut -c1-60)
  ours=$(rq "execute in $D positioned $SPOT_X.5 $SPOT_Y $SPOT_Z.5 if entity @e[tag=lull_shaft,distance=..9]" | cut -c1-60)
  rq "execute in $D run forceload remove $FIELD" > /dev/null
  echo "  spot ($D): paving $paved of 49, something else $other, not loaded $notloaded | air over it: $air | entities within 7: $ents | shaft parts: $ours"
  [ "$paved" = 49 ] || SPOT_BAD=1
  case "$air" in *"Test passed"*) ;; *) SPOT_BAD=1 ;; esac
  SPOT_PARTS=$ours
}
# npcs_near <server dir>: names of the NPCs and saved spots within 9 blocks of the shaft (FancyNpcs' npcs.yml and the
# Mining plugin's own yml files), one per line; nothing = nobody stands there
npcs_near() {
  python3 - "$1" "$SPOT_X" "$SPOT_Z" <<'PY'
import glob, os, re, sys
root, sx, sz = sys.argv[1], float(sys.argv[2]) + 0.5, float(sys.argv[3]) + 0.5
files = glob.glob(os.path.join(root, 'plugins', 'FancyNpcs', '*.yml')) + glob.glob(os.path.join(root, 'plugins', 'AetherionMining', '*.yml'))
num = r'(-?\d+(?:\.\d+)?)'
seen = set()
for f in files:
    try:
        lines = open(f, encoding='utf-8', errors='replace').read().split('\n')
    except OSError:
        continue
    base = os.path.basename(f)
    if base == 'lullveins.yml':
        continue
    name = '?'
    x = None
    for line in lines:
        m = re.match(r'^\s{0,4}([A-Za-z0-9_\-]+):\s*$', line)
        if m:
            name = m.group(1)
        m = re.match(r'^\s*name:\s*(.+)$', line)
        if m:
            name = m.group(1).strip().strip('\'"')
        m = re.match(r'^\s*x:\s*' + num, line)
        if m:
            x = float(m.group(1))
        m = re.match(r'^\s*z:\s*' + num, line)
        if m and x is not None:
            z = float(m.group(1))
            if abs(x - sx) <= 9 and abs(z - sz) <= 9:
                seen.add('%s: %s at x %.0f z %.0f' % (base, name[:40], x, z))
            x = None
        # "x y z [yaw]" strings (the Mining plugin's presets and props)
        for m in re.finditer(r'["\']' + num + r'\s+' + num + r'\s+' + num + r'(?:\s+' + num + r')?["\']', line):
            px, py, pz = float(m.group(1)), float(m.group(2)), float(m.group(3))
            if abs(px - sx) <= 9 and abs(pz - sz) <= 9 and 80 <= py <= 100:
                key = line.split(':', 1)[0].strip()[:40]
                seen.add('%s: %s at x %.0f z %.0f' % (base, key, px, pz))
for s in sorted(seen):
    print(s)
PY
}
