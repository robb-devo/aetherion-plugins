# Round islepolish (2026-12-17): the polished main island after Robb's walk (PR <the polish PR>): the island itself on
# mmo-r (the stage, graft.py), four config files on mmo-r patched value by value (cfg.py), players who would wake up in
# a new wall sent to the spawn (rescue.py), EVERY editor NPC deleted on every server (editor-npcs.yml and its copies,
# no backup: Robb 2026-12-17 01:03 CET), all 17 jars from one main and the SERVED PACK (the island's new props, the
# minimap sheets, the wall map). What go.sh, rollback.sh, stage.sh, prep.sh and waitdone.sh share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# mmo-r first: it holds the island (world, NPCs, configs); if it does not come up right, it gets everything back and no
# other server is touched. Then the others, the hub last.
ORDER="${ORDER:-mmor mmod mmoc mmot mmoi mmom hub}"
ISLE=mmor
# every plugin jar of the reactor that runs anywhere (StressBots runs nowhere; the Helm agent and the proxy plugins are
# not built here and do not use Core). A server gets exactly those it already loads, never a plugin it does not run.
ALL_PLUGINS="AetherionCore AetherionItems AetherionQuests AetherMobs BossEngine AetherionMining AetherionForaging AetherionFarming AetherionFishing AetherionDungeons AetherionBeta AetherionHub AetherionPit AetherionGuilds AetherionTutorial SamuraiBoss AetherionGnomon"
# the one chat line every server shows before it restarts (Robb 2026-12-11: restart at once, players or not, after
# one short line; Core's ChatGate keeps clickable lines in the chat; game text is English)
NOTICE='tellraw @a {"text":"Network restart: the main island gets its polish. Back in a few minutes.","color":"gold","clickEvent":{"action":"copy_to_clipboard","value":"Restart"}}'
# the rounds before this one, newest first: every live jar must still be one of their jars (a hash in their
# jars.sha256), so nothing deployed since by another hand is overwritten unseen. deep (2026-12-17 01:41) put all 17
# jars on every backend. After these, every other round's *.sha256 on the host counts too (newest first).
PREVS="deep mainisle curvestash smoothbody"
# where a player who would wake up in a block goes: the capital's spawn (Hub start-spawn "capital")
SPAWN="19.5 78 -163.5"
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
# plugdeps <jar>: the names in its plugin.yml depend / softdepend / loadbefore, one line
plugdeps() {
  python3 -c '
import sys, zipfile, re
try:
    t = zipfile.ZipFile(sys.argv[1]).read("plugin.yml").decode("utf-8", "replace")
except Exception:
    sys.exit(0)
out = []
for key in ("depend", "softdepend", "loadbefore"):
    m = re.search(r"^%s:\s*\[(.*?)\]" % key, t, re.M | re.S)
    if m:
        out += [x.strip(" \x27\x22\r\n\t") for x in m.group(1).split(",")]
        continue
    m = re.search(r"^%s:\s*\r?\n((?:\s+-.*\r?\n?)+)" % key, t, re.M)
    if m:
        out += [l.strip().lstrip("-").strip(" \x27\x22") for l in m.group(1).splitlines() if l.strip()]
print(" ".join(x for x in out if x))' "$1"
}
# jars_named <server dir> <plugin>: the jars directly in its plugins folder whose plugin.yml has that name
jars_named() { local j; for j in "$1"/plugins/*.jar; do [ "$(plugname "$j")" = "$2" ] && basename "$j"; done; }
short() { sha256sum < "$1" | cut -c1-8; }
full() { sha256sum < "$1" | cut -c1-64; }
sha1_of() { sha1sum < "$1" | cut -c1-40; }
rcon() { timeout 15 python3 "$OPS/ae-rcon.py" "$1" "$2" 2>&1 | sed 's/\xc2\xa7.//g; s/§.//g'; }
players() { rcon "$1" list | head -1 | cut -c1-120; }
count() { players "$1" | grep -oE '[0-9]+' | head -1; }
# notice <alias>: the one chat line, always, with what the server answered
notice() {
  local n r; n=$(count "$1"); n=${n:-0}
  r=$(rcon "$1" "$NOTICE" | tr -d '\r' | head -1 | cut -c1-80)
  echo "  $1: $n online - chat notice sent${r:+ ($r)}"
  NOTICED=$((NOTICED + n))
}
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
  for x in $(pgrep -f 'java.*(paper|velocity)\.jar'); do
    [ "$(readlink -f /proc/$x/cwd 2>/dev/null)" = "$d" ] && [ "$(ps -o comm= -p "$x")" != java ] \
      && { echo "  kill stale $x ($(ps -o comm= -p "$x"))"; kill "$x"; }
  done
  sleep 2
  bash "$OPS/ae-start.sh" "$a" 2>&1 | tail -1 | nodir
  for i in $(seq 1 20); do java_of "$d" >/dev/null && return 0; sleep 1; done
  return 1
}
# clear_of_midnight: Paper turns latest.log over at midnight, and a boot that runs across it hides its first half
# from the start check (round mbfix: a false alarm rolled mmo-i back at 00:00). A backend whose stop would fall
# between 23:52 and 00:01 waits until 00:01 first (a stop, the swap and a boot take at most about 6 minutes).
clear_of_midnight() {
  local now
  now=$(( 10#$(date +%H) * 3600 + 10#$(date +%M) * 60 + 10#$(date +%S) ))
  if (( now >= 23 * 3600 + 52 * 60 )); then
    echo "  waiting for midnight to pass before $1 ($(date +%T))"; sleep $(( 86400 - now + 60 ))
  elif (( now < 60 )); then
    echo "  waiting for 00:01 before $1 ($(date +%T))"; sleep $(( 60 - now ))
  fi
}
# stop_server <alias> <dir>: ae-stop.sh (rcon stop), then no java within 90 s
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
  BOOT_ERRS="$(grep -cE '(ERROR|SEVERE)\]:' "$B") ERROR/SEVERE, $(grep -cE 'at (de|net)\.aetherion\.' "$B") stack lines at aetherion (this start only)"
  echo "  $BOOT_ERRS"
  grep -E '(ERROR|SEVERE)\]:' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -6
  grep -E 'at (de|net)\.aetherion\.' "$B" | san | cut -c1-200 | head -4
  BOOT_OK=1
  grep -q 'Done (' "$B" || BOOT_OK=0
  grep -qE "Error occurred while enabling|Could not load '?plugins/" "$B" && { echo "!! $a: a plugin could not load or enable"; BOOT_OK=0; }
  grep -q "Enabling AetherionCore v" "$B" || { echo "!! $a: AetherionCore was not enabled"; BOOT_OK=0; }
  grep -qE "NoSuchMethodError|NoSuchFieldError|NoClassDefFoundError|AbstractMethodError|IncompatibleClassChangeError" "$B" \
    && { echo "!! $a: a linkage error in the boot"; BOOT_OK=0; }
  for pl in $(plugins_of "$a"); do
    grep -qE "Enabling $pl v" "$B" || { echo "!! $a: $pl was not enabled"; BOOT_OK=0; }
    grep -qE "Disabling $pl v" "$B" && { echo "!! $a: $pl disabled itself"; BOOT_OK=0; }
  done
  rm -f "$B"
}

# ---- what a backend keeps from before the round: backups/<round>/<alias>/*.jar, the live jars it replaced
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
  return 0
}

new_jar() { echo "$ST/jars/$1.jar"; }

# prev_sums: the jars.sha256 of the rounds in PREVS that are on disk (staging folder, else the copy in the backup),
# then those of every other round on the host, newest first (never this round's own)
prev_sums() {
  local r f
  for r in $PREVS; do
    for f in "$OPS/staging/$r/jars.sha256" "$OPS/backups/$r/jars.sha256"; do [ -s "$f" ] && { echo "$f"; break; }; done
  done
  ls -t "$OPS"/staging/*/*.sha256 "$OPS"/backups/*/*.sha256 2>/dev/null \
    | grep -v -e "/staging/$NAME/" -e "/backups/$NAME/" -e "/staging/$NAME\.up-" | head -120
}
# prev_round <plugin> <full sha256>: the newest round that deployed exactly this jar (nothing when none did)
prev_round() {
  local f
  for f in $(prev_sums); do
    tr -d '\r' < "$f" | awk -v h="$2" 'tolower($1)==h {found=1} END {exit !found}' \
      && { basename "$(dirname "$f")"; return 0; }
  done
  return 1
}

# ---- the served pack: its file on disk (pack.path, from the PC's ops docs) and the url the proxy hands out
PX=$(dir_of proxy)
pack_file() { [ -s "$ST/pack.path" ] && readlink -f "$(head -1 "$ST/pack.path" | tr -d '\r')"; }
pack_url() {
  local f; f=$(ls "$PX"/plugins/*/pack.properties 2>/dev/null | head -1)
  [ -n "$f" ] && grep -E '^url=' "$f" | head -1 | cut -d= -f2- | sed 's/\\//g' | tr -d '\r'
}
# the sha1 of the served zip the PC built served.zip from (live.sha1): a swap only over exactly that zip
live_sha1() { [ -s "$ST/live.sha1" ] && head -1 "$ST/live.sha1" | tr -d '\r\n ' | tr 'A-F' 'a-f' | cut -c1-40; }
url_sha1() { curl -sfL -m 40 "$1" 2>/dev/null | sha1sum | cut -c1-40; }
# pack_restore: the served pack from before this round back over the served zip (the proxy notices within a minute)
pack_restore() {
  local f t live
  live=$(pack_file)
  f=$(cd "$BK/pack" 2>/dev/null && ls *.zip 2>/dev/null | head -1)
  [ -n "$f" ] && [ -n "$live" ] || { echo "!! no pack backup in $BK/pack or no pack.path"; return 1; }
  t="$live.$NAME-tmp"
  cp -p "$BK/pack/$f" "$t" && mv -f "$t" "$live" || { echo "!! the old pack could not be put back"; return 1; }
  echo "  served pack back: sha1 $(sha1_of "$live" | cut -c1-8)"
}

# ---- the island on mmo-r (the stage unpacked by prep.sh into $ST/stage: region files, decor.json, manifest.json,
# graft.py with farmgraft.py and swap.py). Order with the server stopped: rescue (reads the old island), graft, config.
SG="$ST/stage"
world_of() { # world_of <server dir>: its main world folder (level-name)
  local n; n=$(grep -E '^level-name=' "$1/server.properties" 2>/dev/null | head -1 | cut -d= -f2- | tr -d '\r')
  echo "$1/${n:-world}"
}
GRAFTED_MARK=.islepolish-grafted
graft_dry() { python3 -I "$SG/graft.py" --world "$1" --stage "$SG" --backup "$ST/graft-dry-backup"; }
# graft_lines <file>: the dry run's or the apply's summary (no per-region lines)
graft_lines() { grep -E '^(chunks:|shared chunks:|decor.json:|dry run:|APPLIED:)|cannot be grafted' "$1" | san | cut -c1-220; }
rescue_run() { # rescue_run <server dir> <world> [--apply]
  local extra=""; [ "${3:-}" = --apply ] && extra="--apply --backup $BK/rescue-$ISLE"
  python3 -I "$ST/rescue.py" --world "$2" --stage "$SG" --to $SPAWN --names "$1/usercache.json" $extra
}
# island_in <server dir>: server down. Players out of new walls, the island in, the config values; ISLAND_OK=1 when
# all three went in. When one fails, it returns at once and deploy_one takes back what went in (island_out).
island_in() {
  local d=$1 W out
  W=$(world_of "$d"); ISLAND_OK=0
  if [ -e "$W/$GRAFTED_MARK" ]; then
    echo "  island: grafted in an earlier run of this round ($GRAFTED_MARK) - not again"
  else
    echo "  rescue $(date +%T)"
    rescue_run "$d" "$W" --apply 2>&1 | san | sed 's/^/    /'
    [ "${PIPESTATUS[0]}" = 0 ] || { echo "!! rescue failed"; return 1; }
    echo "  graft $(date +%T)"
    out="$ST/graft-apply.txt"
    python3 -I "$SG/graft.py" --world "$W" --stage "$SG" --backup "$BK/graft-$ISLE" --apply > "$out" 2>&1
    graft_lines "$out" | sed 's/^/    /'
    grep -q '^APPLIED:' "$out" || { echo "!! the graft did not apply: $(tail -1 "$out" | san | cut -c1-200)"; return 1; }
    date '+%F %T' > "$W/$GRAFTED_MARK"
  fi
  echo "  config $(date +%T)"
  python3 "$ST/cfg.py" apply "$d" "$BK/$ISLE" 2>&1 | san | sed 's/^/    /'
  [ "${PIPESTATUS[0]}" = 0 ] || { echo "!! the config values could not be written"; return 1; }
  ISLAND_OK=1
}
# island_out <server dir>: server down, right after a start that was not right (go.sh; nobody has played on it):
# config files, world and player files exactly as before the round.
island_out() {
  local d=$1 W
  W=$(world_of "$d")
  python3 "$ST/cfg.py" restore "$d" "$BK/$ISLE" 2>&1 | san | sed 's/^/  /'
  if [ -f "$BK/graft-$ISLE/swap-backup.json" ]; then
    python3 -I "$SG/graft.py" --world "$W" --backup "$BK/graft-$ISLE" --rollback 2>&1 | tail -1 | san | sed 's/^/  graft: /'
  fi
  rm -f "$W/$GRAFTED_MARK"
  [ -d "$BK/rescue-$ISLE/playerdata" ] && python3 -I "$ST/rescue.py" --world "$W" --backup "$BK/rescue-$ISLE" --rollback 2>&1 | san | sed 's/^/  /'
  return 0
}
# island_back <server dir>: server down, by hand later (rollback.sh): who would wake up in a block of the island that
# comes back goes to the spawn (nobody's file is put back: what they did since stays), the config leaves the round set
# get their old values (what changed in the files since stays), then the old island's region files and decor.json
# (whatever was built on those region files since is gone with them).
island_back() {
  local d=$1 W
  W=$(world_of "$d")
  [ -f "$BK/graft-$ISLE/swap-backup.json" ] || { echo "  island: no graft backup (the island did not go in) - config only"; }
  if [ -f "$BK/graft-$ISLE/swap-backup.json" ]; then
    python3 -I "$ST/rescue.py" --world "$W" --stage "$SG" --back "$BK/graft-$ISLE" --to $SPAWN \
      --names "$d/usercache.json" --apply --backup "$BK/rescue-back-$ISLE" 2>&1 | san | sed 's/^/  /'
    [ "${PIPESTATUS[0]}" = 0 ] || { echo "!! the rescue before the island goes back failed - the island stays"; return 1; }
  fi
  python3 "$ST/cfg.py" back "$d" "$BK/$ISLE" 2>&1 | san | sed 's/^/  /'
  if [ -f "$BK/graft-$ISLE/swap-backup.json" ]; then
    python3 -I "$SG/graft.py" --world "$W" --backup "$BK/graft-$ISLE" --rollback 2>&1 | tail -1 | san | sed 's/^/  graft: /'
    [ "${PIPESTATUS[0]}" = 0 ] || { echo "!! the graft's rollback failed"; return 1; }
  fi
  rm -f "$W/$GRAFTED_MARK"
  return 0
}
# light_pass <alias>: every chunk of the island's box loaded once for its light (the graft leaves light to the server):
# forceload in batches of 16 x 16 chunks, each held 8 s, then let go. Skipped when the world holds force loaded
# chunks of its own (they must not be let go by this).
light_pass() {
  local a=$1 q cx cz x2 z2 n=0 c=0 r
  read -r CX1 CX2 CZ1 CZ2 <<< "$(python3 -c 'import json,sys; m=json.load(open(sys.argv[1])); print(*m["chunks"]["x"], *m["chunks"]["z"])' "$SG/manifest.json")"
  q=$(rcon "$a" "forceload query" | tr -d '\r' | head -1)
  case "$q" in
    *"No force loaded chunks"*) ;;
    *) echo "  NOTE light pass skipped: the world answers \"$(echo "$q" | cut -c1-90)\""; return 0 ;;
  esac
  for ((cx = CX1; cx <= CX2; cx += 16)); do
    for ((cz = CZ1; cz <= CZ2; cz += 16)); do
      x2=$(( cx + 15 > CX2 ? CX2 : cx + 15 )); z2=$(( cz + 15 > CZ2 ? CZ2 : cz + 15 ))
      r=$(rcon "$a" "forceload add $((cx * 16)) $((cz * 16)) $((x2 * 16 + 15)) $((z2 * 16 + 15))" | tr -d '\r' | head -1)
      case "$r" in *Marked*|*marked*) ;; *) echo "  NOTE light batch $cx $cz: $(echo "$r" | cut -c1-90)" ;; esac
      sleep "${LIGHT_HOLD:-8}"
      rcon "$a" "forceload remove $((cx * 16)) $((cz * 16)) $((x2 * 16 + 15)) $((z2 * 16 + 15))" > /dev/null
      n=$((n + 1)); c=$((c + (x2 - cx + 1) * (z2 - cz + 1)))
    done
  done
  echo "  light: $c chunks of the island loaded once ($n batches), $(rcon "$a" "forceload query" | tr -d '\r' | head -1 | cut -c1-80)"
}

# ---- every editor NPC (the in-game NPC editor's, like "Jist"), on every server: gone with its file, no backup
# (Robb 2026-12-17 01:03 CET: "KEIN Backup. Löschen. NUR die jedoch. Und NICHT das tool."). editor-npcs.yml,
# its start-up copy .bak and a .tmp of an unfinished save; editor-quests.yml and the tool stay.
editor_files() { local f; for f in "$1"/plugins/AetherionQuests/editor-npcs.yml*; do [ -e "$f" ] && echo "$f"; done; return 0; }
editor_count() { # editor_count <server dir>: the NPC ids in editor-npcs.yml
  local f="$1/plugins/AetherionQuests/editor-npcs.yml"
  [ -f "$f" ] || { echo 0; return 0; }
  python3 -c '
import re, sys
n, inside = 0, False
for line in open(sys.argv[1], encoding="utf-8", errors="replace"):
    if re.match(r"^npcs:", line):
        inside = not re.match(r"^npcs:\s*\{\s*\}", line)
        continue
    if inside and re.match(r"^\S", line) and not line.startswith("#"):
        inside = False
    if inside and re.match(r"^  [^\s#-][^:]*:\s*$", line):
        n += 1
print(n)' "$f"
}
# editor_wipe <alias> <dir>: server down
editor_wipe() {
  local n f k=0
  n=$(editor_count "$2")
  for f in $(editor_files "$2"); do rm -f "$f" && k=$((k + 1)); done
  if [ "$k" = 0 ]; then echo "  editor NPCs: none on $1"; else echo "  editor NPCs: $n deleted on $1 ($k files, no backup)"; fi
}
