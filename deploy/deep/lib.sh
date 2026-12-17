# Round deep (2026-12-17): PR 469, the Deep (the dungeons rebuilt: the Undercroft, three floors, three scripted
# bosses, the dungeon gear ladder). JARS + the SERVED PACK + the Deep's config on mmo-r and mmo-d. Every plugin jar of
# the reactor built from one main (PR 469 on top of the new main island, round mainisle, and the fishing fix). Really
# new: Core (DeepAccess, bar plates), Items (items/dungeon: ladder, callings, Reliquary Bench; the old dungeon gear
# gone), BossEngine (instance/deep: the Sentinel, the Frostbound, the Ashen Sovereign), Dungeons (written new),
# Quests and AetherMobs (small follow-ups); the others are rebuilt from the same main. Robb's go 2026-12-17 00:50 CET.
# What go.sh, rollback.sh, stage.sh, prep.sh and waitdone.sh share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# mmo-d first: it runs the Deep itself (the new Dungeons engine, the Undercroft, the floors, the bosses) on the new
# Core, Items and BossEngine; if it does not come up right, no other server has its jars swapped. Then mmo-r (the gate
# and the most plugins), mmo-c, the others, the hub last.
ORDER="${ORDER:-mmod mmor mmoc mmot mmoi mmom hub}"
# every plugin jar of the reactor that runs anywhere (StressBots runs nowhere; the Helm agent and the proxy plugins are
# not built here and do not use Core). A server gets exactly those it already loads, never a plugin it does not run.
ALL_PLUGINS="AetherionCore AetherionItems AetherionQuests AetherMobs BossEngine AetherionMining AetherionForaging AetherionFarming AetherionFishing AetherionDungeons AetherionBeta AetherionHub AetherionPit AetherionGuilds AetherionTutorial SamuraiBoss AetherionGnomon"
# the one chat line every server shows before it restarts (Robb 2026-12-11: restart at once, players or not, after
# one short line; Core's ChatGate keeps clickable lines in the chat)
NOTICE='tellraw @a {"text":"Neustart des Netzwerks: Die Tiefe öffnet sich, die Dungeons sind neu. In ein paar Minuten wieder da.","color":"gold","clickEvent":{"action":"copy_to_clipboard","value":"Neustart"}}'
# the rounds before this one, newest first: every live jar must still be one of their jars (a hash in their
# jars.sha256), so nothing deployed since by another hand is overwritten unseen. mainisle (2026-12-16) put the new
# main island's jars on every backend; the fishing fix after it has its own folder. After these, every other round's
# *.sha256 on the host counts too (newest first).
PREVS="mainisle curvestash smoothbody mbfix"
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
# prev_round <plugin> <full sha256>: the newest round that deployed exactly this jar (nothing when none did). The
# hash alone decides: rounds name their jars "<Plugin>.jar" or by the build's file name, and a sha256 names one file.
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

# ---- the Deep's config (OPUS.md section 3): mmo-r holds the gate (role hub), mmo-d the Undercroft and the runs (role
# dungeon). The old plugin's config.yml has another shape, so the new jar's file goes in with the live values carried
# over (dungeons_cfg.py: remote-transfer, hub-portal = the Deepgate, home-arrival = the old return-portal.arrival); the
# old file and the old run-metrics.csv wait in backups/<round>/<alias>/AetherionDungeons. floors.yml and loot.yml are
# new: the plugin writes the jar's own on its first start.
DGN_SERVERS="mmor mmod"
dgn_dir() { echo "$(dir_of "$1")/plugins/AetherionDungeons"; }
dgn_role() { case "$1" in mmor) echo hub ;; mmod) echo dungeon ;; esac; }
# dgn_plan <alias>: what the new config.yml carries (the dry run prints it; "!!" lines stop the round)
dgn_plan() { python3 "$ST/dungeons_cfg.py" plan "$(dgn_dir "$1")/config.yml" "$(new_jar AetherionDungeons)" "$(dgn_role "$1")"; }
# dgn_apply <alias>: server down. The live files into the backup (once), the new config.yml in place.
dgn_apply() {
  local a=$1 p f b
  p=$(dgn_dir "$a"); b="$BK/$a/AetherionDungeons"
  [ -f "$p/config.yml" ] || { echo "!! $a: no live AetherionDungeons/config.yml"; return 1; }
  mkdir -p "$b"
  if [ ! -e "$b/.taken" ]; then
    for f in config.yml run-metrics.csv floors.yml loot.yml; do [ -e "$p/$f" ] && cp -p "$p/$f" "$b/$f"; done
    date '+%F %T' > "$b/.taken"
  fi
  python3 "$ST/dungeons_cfg.py" write "$b/config.yml" "$(new_jar AetherionDungeons)" "$(dgn_role "$a")" "$p/config.yml.$NAME-tmp" \
    || { rm -f "$p/config.yml.$NAME-tmp"; echo "!! $a: the new config.yml could not be written"; return 1; }
  chown --reference="$b/config.yml" "$p/config.yml.$NAME-tmp" && chmod --reference="$b/config.yml" "$p/config.yml.$NAME-tmp" \
    && mv -f "$p/config.yml.$NAME-tmp" "$p/config.yml" || { echo "!! $a: the new config.yml could not be put in place"; return 1; }
  for f in run-metrics.csv floors.yml loot.yml; do [ -e "$b/$f" ] && rm -f "$p/$f"; done
  echo "  AetherionDungeons/config.yml: the Deep's ($(dgn_role "$a")), the old one in the backup"
}
# dgn_restore <alias>: server down. The old files back, the new plugin's own files out.
dgn_restore() {
  local a=$1 p f b
  p=$(dgn_dir "$a"); b="$BK/$a/AetherionDungeons"
  [ -e "$b/.taken" ] || return 0
  for f in floors.yml loot.yml; do [ -e "$b/$f" ] || rm -f "$p/$f"; done
  for f in config.yml run-metrics.csv floors.yml loot.yml; do [ -e "$b/$f" ] && cp -p "$b/$f" "$p/$f"; done
  echo "  $a: AetherionDungeons/config.yml back (the old plugin's)"
}
