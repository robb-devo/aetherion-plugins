# Round deepsplit (2026-12-17): each floor of the Deep on a server of its own. The Undercroft stays on mmo-d; Floor 1, 2
# and 3 run on three new small backends mmo-d1, mmo-d2, mmo-d3 (ops aliases mmod1..3), copies of mmo-d's folder
# without its worlds, each with an empty void main world 'deep' and one warm run world of its floor. A party crosses
# to its floor's server through the Undercroft's door and comes back up to the Undercroft after the run (PR: the Deep
# on floor servers). With it, the heap of every network server as Robb set it (2026-12-17 14:24 CET), and Takem
# Titans (stopped since 2026-11-22) leaves the host for good (Robb: "takem kann raus").
# What go.sh, rollback.sh, stage.sh, prep.sh and waitdone.sh share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# the backends that exist before the round, in the order they restart: mmo-d first (its jars and its config change
# with the floors, the floor servers are copied from it while it is down), then mmo-r, ..., the hub last; the proxy
# after all of them (it learns the three new servers only on a restart)
ORDER="${ORDER:-mmod mmor mmoc mmot mmoi mmom hub}"
FLOORS="mmod1 mmod2 mmod3"
# Velocity name of a floor alias
vname() { echo "mmo-d${1#mmod}"; }
# the heap of each server (Robb 2026-12-17: mmo-r 12, each floor 4, mmo-c 5, mmo-i 5, mmo-m 4, survival 4, mmo-t 3,
# mmo-d 3, hub 3, proxy 2 = 53 GB of 62). The start heap (Xms) is what the server holds from the first second. The
# survival server already runs with 4 GB and starts its own way: it is not touched.
ram_of() {
  case "$1" in
    mmor) echo "4G 12G" ;;
    mmod1|mmod2|mmod3) echo "1G 4G" ;;
    mmoc|mmoi) echo "2G 5G" ;;
    mmom) echo "2G 4G" ;;
    mmot|mmod|hub) echo "1G 3G" ;;
    proxy) echo "1G 2G" ;;
  esac
}
RAM_ALIASES="mmor mmod mmod1 mmod2 mmod3 mmoc mmoi mmom mmot hub proxy"
# every plugin jar of the reactor that runs anywhere (StressBots runs nowhere; the Helm agent and the proxy plugins are
# not built here and do not use Core). A server gets exactly those it already loads, never a plugin it does not run;
# the floor servers load what mmo-d loads.
ALL_PLUGINS="AetherionCore AetherionItems AetherionQuests AetherMobs BossEngine AetherionMining AetherionForaging AetherionFarming AetherionFishing AetherionDungeons AetherionBeta AetherionHub AetherionPit AetherionGuilds AetherionTutorial SamuraiBoss AetherionGnomon"
# the one chat line every server shows before it restarts (Robb 2026-12-11: restart at once, players or not, after
# one short line; Core's ChatGate keeps clickable lines in the chat; game text is English)
NOTICE='tellraw @a {"text":"Network restart: every floor of the Deep gets a server of its own. Back in a few minutes.","color":"gold","clickEvent":{"action":"copy_to_clipboard","value":"Restart"}}'
# the rounds before this one, newest first: every live jar must still be one of their jars (a hash in their
# jars.sha256), so nothing deployed since by another hand is overwritten unseen. deepway (2026-12-17 14:58) put all
# 17 jars of main 010b417c on every backend.
PREVS="deepway deeppolish forageisle islepolish deep mainisle curvestash"
# Takem Titans: what is left of it on the host (Robb 2026-12-17: "takem kann raus")
TK_UNIT=${TK_UNIT:-/etc/systemd/system/takemtitans.service}
TK_DIRS=${TK_DIRS:-"/opt/takemtitans /opt/takemtitans-backup-2.0.0"}
HELM_APP=${HELM_APP:-/opt/aetherion-helm}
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
snap() { local L="$1/logs/latest.log"; echo "$(stat -c %i "$L" 2>/dev/null || echo 0) $(wc -l 2>/dev/null < "$L" || echo 0)"; }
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

# ---- this round's own helpers
mb() { du -sm "$1" 2>/dev/null | cut -f1; }
# heap <pid>: "-Xms.. -Xmx.." of a running java
heap() { tr '\0' ' ' < /proc/$1/cmdline 2>/dev/null | grep -oE -- '-X(ms|mx)[0-9]+[GgMm]' | tr '\n' ' '; }
rss() { awk '/VmRSS/{print int($2/1024)}' /proc/$1/status 2>/dev/null; }
# aelib_block <servers root>: what this round appends to ae-lib.sh. It knows the three floor servers by name and puts
# Robb's heap into the java flags of every network server; the flags themselves (whatever else ae-lib.sh puts in
# them) stay as they were, only -Xms and -Xmx are swapped. Appended, so the lines above stay untouched and taking the
# backup back undoes it.
aelib_block() {
  local root=$1 a
  echo ""
  echo "# ---- round deepsplit $(date '+%F %H:%M'): the Deep's floor servers (mmod1..3 = Velocity mmo-d1..3) and the heap"
  echo "# of every network server (Robb 2026-12-17). Undo: backups/deepsplit/ae-lib.sh back."
  echo "AE_DEEPSPLIT_ROOT='$root'"
  echo 'eval "$(declare -f ae_resolve | sed '"'"'1s/^ae_resolve /_ae_resolve_pre_deepsplit /'"'"')"'
  echo 'ae_resolve() {'
  echo '  case "$1" in'
  for a in $FLOORS; do echo "    $a|$(vname "$a")) echo \"\$AE_DEEPSPLIT_ROOT/$a\" ;;"; done
  echo '    *) _ae_resolve_pre_deepsplit "$@" ;;'
  echo '  esac'
  echo '}'
  echo 'eval "$(declare -f ae_java_flags | sed '"'"'1s/^ae_java_flags /_ae_java_flags_pre_deepsplit /'"'"')"'
  echo '_ae_deepsplit_key() {'
  echo '  local d a'
  echo '  d=$(readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null); [ -n "$d" ] || return 0'
  echo "  for a in $RAM_ALIASES; do"
  echo '    [ "$d" = "$(readlink -f "$(ae_resolve "$a" 2>/dev/null)" 2>/dev/null)" ] && { echo "$a"; return 0; }'
  echo '  done'
  echo '}'
  echo 'ae_java_flags() {'
  echo '  local out k ram'
  echo '  out=$(_ae_java_flags_pre_deepsplit "$@")'
  echo '  k=$(_ae_deepsplit_key "$1")'
  echo '  case "$k" in'
  for a in $RAM_ALIASES; do echo "    $a) ram=\"$(ram_of "$a")\" ;;"; done
  echo '    *) ram="" ;;'
  echo '  esac'
  echo '  [ -n "$ram" ] || { echo "$out"; return 0; }'
  echo '  set -- $ram'
  echo '  echo "$out" | sed -E "s/-Xms[0-9]+[GgMm]/-Xms$1/; s/-Xmx[0-9]+[GgMm]/-Xmx$2/"'
  echo '}'
}
# aelib_check <ae-lib file> <servers root>: in a shell of its own, the file must name every floor and give every
# server its heap; prints one line per server, AELIB_BAD on a miss
aelib_check() {
  bash -c '
    . "$1" || { echo "AELIB_BAD: does not load"; exit 1; }
    root=$2; shift 2
    bad=0
    for f in mmod1 mmod2 mmod3; do
      d=$(ae_resolve "$f" 2>/dev/null)
      [ "$d" = "$root/$f" ] || { echo "AELIB_BAD: ae_resolve $f -> ${d:-nothing}"; bad=1; }
      d=$(ae_resolve "mmo-d${f#mmod}" 2>/dev/null)
      [ "$d" = "$root/$f" ] || { echo "AELIB_BAD: ae_resolve mmo-d${f#mmod} -> ${d:-nothing}"; bad=1; }
    done
    while [ $# -gt 0 ]; do
      a=$1; xs=$2; xm=$3; shift 3
      fl=$(ae_java_flags "$a" 2>/dev/null)
      got=$(echo "$fl" | grep -oE -- "-X(ms|mx)[0-9]+[GgMm]" | tr "\n" " ")
      echo "  $a: ${got:-no heap flags}"
      echo "$fl" | grep -q -- "-Xmx$xm" && echo "$fl" | grep -q -- "-Xms$xs" || { echo "AELIB_BAD: $a wants -Xms$xs -Xmx$xm"; bad=1; }
      d=$(ae_resolve "$a" 2>/dev/null); b=$(basename "$d")
      if [ -n "$d" ] && [ -d "$d" ]; then
        fl=$(ae_java_flags "$b" 2>/dev/null)
        echo "$fl" | grep -q -- "-Xmx$xm" || { echo "AELIB_BAD: $a by its folder name gets ${fl:-nothing}"; bad=1; }
      fi
    done
    exit $bad' _ "$1" "$2" $(for a in $RAM_ALIASES; do echo "$a $(ram_of "$a")"; done)
}
