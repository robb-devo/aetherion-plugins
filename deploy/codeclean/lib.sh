# Round codeclean (2026-12-13): the codebase cleanup goes live with the tab-list look. Every plugin jar built from one
# main (PRs #425-#435 took dead code out, no game logic changed; #428 took methods out of Core's API, so no server may
# keep an older plugin jar next to the new Core), the served pack with the tab list as one ink-and-brass panel and the
# pixel wordmark (PR #432), TAB's layout colours warm, The Hush switched off, a new Velocity forwarding secret on the
# proxy and on all seven backends (the old one is in the public git history), the proxy's server-list icon and MOTD.
# What go.sh, rollback.sh, stage.sh, prep.sh and waitdone.sh share. Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
# mmo-r first (it loads the most plugins), then mmo-c, the others, the hub last: if the first does not come up right,
# no other server has its jars swapped.
ORDER="${ORDER:-mmor mmoc mmot mmod mmoi mmom hub}"
# every plugin jar of the reactor that runs anywhere (StressBots runs nowhere; the Helm agent and the proxy plugins are
# not built here and do not use Core). A server gets exactly those it already loads, never a plugin it does not run.
ALL_PLUGINS="AetherionCore AetherionItems AetherionQuests AetherMobs BossEngine AetherionMining AetherionForaging AetherionFarming AetherionFishing AetherionDungeons AetherionBeta AetherionHub AetherionPit AetherionGuilds AetherionTutorial SamuraiBoss AetherionGnomon"
# the one chat line every server shows before the network restarts (Robb 2026-12-11: restart at once, players or not,
# after one short line; Core's ChatGate keeps clickable lines in the chat)
NOTICE='tellraw @a {"text":"Neustart des ganzen Netzwerks: Aufräum-Update und neue Tab-Liste. In ein paar Minuten wieder da.","color":"gold","clickEvent":{"action":"copy_to_clipboard","value":"Neustart"}}'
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

# ---- what a backend keeps from before the round, in backups/<round>/<alias>/
#   *.jar      the live jars this round replaced
#   files/     the config files the round patched (TAB, hush.yml); created.txt names files the round made anew
#   secret/    paper-global.yml (the proxy: its secret file), kept apart: a backend that gets its old jars back keeps
#              the new secret, or the proxy could not reach it
TAB_DIR=plugins/TAB
HUSH=plugins/BossEngine/hush.yml
# keep_file <alias> <dir> <path under the server dir>: one copy from before the round (the first copy wins)
keep_file() {
  local to="$BK/$1/files/$3"
  [ -f "$2/$3" ] || return 1
  [ -e "$to" ] && return 0
  mkdir -p "$(dirname "$to")" && cp -p "$2/$3" "$to"
}
# files_restore <alias> <dir>: every file of that backend the round patched, back as it was; made ones removed
files_restore() {
  local a=$1 d=$2 rel
  if [ -d "$BK/$a/files" ]; then
    ( cd "$BK/$a/files" && find . -type f | sed 's#^\./##' ) | while read -r rel; do
      cp -p "$BK/$a/files/$rel" "$d/$rel" && echo "  $a $rel back"
    done
  fi
  if [ -f "$BK/$a/created.txt" ]; then
    while read -r rel; do [ -n "$rel" ] && rm -f "$d/$rel" && echo "  $a $rel removed (the round made it)"; done < "$BK/$a/created.txt"
  fi
}
# secret_restore <alias> <dir>: the old secret back (only rollback.sh --all does this)
secret_restore() {
  local a=$1 d=$2 rel
  [ -d "$BK/$a/secret" ] || return 0
  ( cd "$BK/$a/secret" && find . -type f | sed 's#^\./##' ) | while read -r rel; do
    cp -p "$BK/$a/secret/$rel" "$d/$rel" && echo "  $a: the old forwarding secret back"
  done
}
# restore_server <alias> <dir>: the jars and patched files from the backup back in place (server down; secret stays)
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
  files_restore "$a" "$d"
  return 0
}

# tab_look / tab_patch <alias> <dir>: TAB's layout colours warm (repo's patch_tab_style.py, round 4 of the tab list;
# a second run changes nothing; the hub has no layout block). A file it does not understand is left alone.
tab_look() { python3 "$ST/patch_tab_style.py" "$1" "$2/$TAB_DIR" --check 2>&1 | tail -3 | tr '\n' ' '; echo; }
tab_patch() {
  local a=$1 d=$2 out
  [ -f "$d/$TAB_DIR/config.yml" ] || { echo "  tab: no $TAB_DIR/config.yml on $a - left out"; return 0; }
  out=$(python3 "$ST/patch_tab_style.py" "$a" "$d/$TAB_DIR" --check 2>&1)
  if echo "$out" | grep -q '^!!'; then echo "  tab: $(echo "$out" | tr '\n' ' ') - left out"; return 0; fi
  keep_file "$a" "$d" "$TAB_DIR/config.yml" && keep_file "$a" "$d" "$TAB_DIR/animations.yml" \
    || { echo "  tab: no copy could be made - left out"; return 0; }
  python3 "$ST/patch_tab_style.py" "$a" "$d/$TAB_DIR" --apply 2>&1 | head -1 | sed 's/^/  tab: /'
}
# hush_patch <alias> <dir>: The Hush off where BossEngine runs (files.py hush), with the copy from before
hush_patch() {
  local a=$1 d=$2 out
  [[ " $(plugins_of "$a") " == *" BossEngine "* ]] || return 0
  out=$(python3 "$ST/files.py" hush "$d" "$(new_jar BossEngine)" --check 2>&1 | tail -1)
  case "$out" in
    "hush TODO no hush.yml"*)
      mkdir -p "$BK/$a"; echo "$HUSH" >> "$BK/$a/created.txt" ;;
    "hush TODO"*)
      keep_file "$a" "$d" "$HUSH" || { echo "  hush: no copy could be made - left out"; return 0; } ;;
    *) echo "  $out"; return 0 ;;
  esac
  python3 "$ST/files.py" hush "$d" "$(new_jar BossEngine)" --apply 2>&1 | tail -1 | sed 's/^/  /'
}
new_jar() { echo "$ST/jars/$1.jar"; }

# ---- the forwarding secret (secret.py never prints one)
SECRET_NEW=$BK/secret.new
# all_pairs: "<alias>=<dir>" of every backend in ORDER
all_pairs() { local a; for a in $ORDER; do echo "$a=$(dir_of "$a")"; done; }

# ---- the proxy
PX=$(dir_of proxy)
# stop_proxy: SIGTERM to every proxy java, then none left within 30 s
stop_proxy() {
  local i x
  for x in $(java_all "$PX"); do kill -15 "$x"; done
  for i in $(seq 1 30); do java_of "$PX" >/dev/null || return 0; sleep 1; done
  return 1
}
# proxy_up: starts the proxy, then (at most 90 s) Done in the new boot's log
proxy_up() {
  local i
  PX_SNAP=$(snap "$PX")
  echo "=== proxy start $(date +%T)"
  start_server proxy "$PX" || { echo "!! no proxy java after the start"; return 1; }
  for i in $(seq 1 45); do
    boot_log "$PX" $PX_SNAP | grep -q 'Done (' && return 0
    sleep 2
  done
  return 1
}
proxy_lines() {
  boot_log "$PX" $PX_SNAP | grep -E 'Booting up|Done \(|forwarding|secret|ERROR|SEVERE|Exception|Caused by' \
    | grep -viE 'secret[^ ]* *[:=] *[A-Za-z0-9_-]{12,}' | san | cut -c1-200 | head -14
}
# toml_ok <file>: velocity.toml still parses (python 3.11+; older: not checked)
toml_ok() {
  python3 -c '
import sys
try:
    import tomllib
except ImportError:
    sys.exit(0)
tomllib.loads(open(sys.argv[1], encoding="utf-8").read())' "$1" 2>/dev/null
}

# ---- the served pack: its file on disk (pack.path, from the PC's ops docs) and the url the proxy hands out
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
