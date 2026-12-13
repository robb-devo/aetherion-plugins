#!/bin/bash
# Round codeclean goes live (2026-12-13, Robb's card "Alles in einer Runde" and his typed Go):
#   pack:    the served pack built on the PC from the live one and the same main (PR 432: the tab list as one
#            ink-and-brass panel, the pixel wordmark; 25 files, 3 old tab files may leave). The new Core draws the
#            header in glyphs only this pack has, so it goes first. pack.path names the served zip, the proxy's url
#            must serve exactly that file, live.sha1 is the sha1 of the zip the PC built from.
#   jars:    every plugin jar of the reactor built from one main (the cleanup PRs 425-435; 435 took out the Exile
#            one-shot tools), each server gets exactly those it already loads. Before anything is touched, every
#            live jar is held against its new one: what it holds and the new one does not must be one of the 41
#            lines of the audit doc (section 3), or removed from main earlier (explained.txt), else the round stops.
#   files:   while each backend is down: TAB's layout colours warm (patch_tab_style.py), The Hush off on the
#            BossEngine servers (hush.yml enabled: false), the new forwarding secret in config/paper-global.yml.
#   proxy:   stopped first (one restart for the whole network), started last with the new secret in its secret
#            file and the brand's server-list icon and MOTD first line (proxy_brand.py).
# One clickable chat line on every server first, then the network restarts at once, players or not (Robb
# 2026-12-11). mmo-r first, the hub last. A backend that does not come up right gets its old jars and files back on
# its own (it keeps the new secret) and the other backends then only get the secret, TAB and hush. Backups:
# backups/<name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
need() { echo "!! $1"; fail=1; }
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || need "bundle files damaged (SHA256SUMS)"
n_all=$(echo $ALL_PLUGINS | wc -w)
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = "$n_all" ] || need "jars.sha256 should name $n_all jars"
  ( cd "$ST/jars" 2>/dev/null && sha256sum -c --quiet ../jars.sha256 ) || need "a staged jar differs from the PC build"
else
  need "jars.sha256 missing"
fi
declare -A NEW
for pl in $ALL_PLUGINS; do
  j=$(new_jar "$pl")
  [ "$(plugname "$j")" = "$pl" ] || { need "jars/$pl.jar: plugin.yml name is '$(plugname "$j")'"; continue; }
  NEW[$pl]=$(short "$j")
done
# the jars must be this main's (the cleanup is in, the tab panel is in) and hold what is live since the rounds before
has_class() { unzip -l "$1" 2>/dev/null | grep -qF " $2"; }
names() { unzip -p "$1" "$2" 2>/dev/null | grep -aqF "$3"; }
J() { new_jar "$1"; }
has_class "$(J AetherionCore)" 'de/aetherion/core/exile/ExileGateCut.class' && need "the Core jar still has ExileGateCut (older than PR 435)"
has_class "$(J AetherionCore)" 'de/aetherion/core/command/ExileCommand.class' || need "the Core jar has no ExileCommand"
names "$(J AetherionCore)" 'de/aetherion/core/command/ExileCommand.class' 'gatecut' && need "the Core jar's /exile still knows gatecut (older than PR 435)"
names "$(J AetherionCore)" 'de/aetherion/core/tab/TabFrame.class' 'RULE_LEFT' || need "the Core jar's TabFrame is not the tab panel's (older than PR 432)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/ClientHotspots.class' || need "the Core jar has no ClientHotspots (older than PR 427)"
[ "$(unzip -l "$(J AetherionCore)" font/advances-1.21.1.bin 2>/dev/null | awk '$4=="font/advances-1.21.1.bin"{print $1}')" = 65536 ] \
  || need "the Core jar's font/advances-1.21.1.bin is not 65,536 bytes (deploy clone checked out before PR 425? delete it, git checkout it, build again)"
has_class "$(J AetherionCore)" 'de/aetherion/core/world/PropSpin.class' || need "the Core jar has no PropSpin (older than PR 419)"
names "$(J AetherionCore)" 'de/aetherion/core/api/JournalPage.class' 'Ljava/util/Map;Ljava/util/Map;II' || need "the Core jar's JournalPage takes no bookmark names (older than PR 421)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'ClientHotspots' || need "the Items jar's Journal sends no hot spots (older than PR 427)"
names "$(J AetherionItems)" 'de/aetherion/items/hud/HudPen.class' 'PLATE_ADVANCE' || need "the Items jar's status tile does not reach the corner (older than PR 424)"
has_class "$(J AetherionItems)" 'de/aetherion/items/codex/CodexGui.class' && need "the Items jar still has CodexGui (older than PR 433)"
has_class "$(J AetherionItems)" 'de/aetherion/items/storage/LoadoutGUI.class' && need "the Items jar still has LoadoutGUI (older than PR 429)"
has_class "$(J AetherionQuests)" 'de/aetherion/quests/util/OpenRoads.class' && need "the Quests jar still has OpenRoads (older than PR 428)"
names "$(J AetherionMining)" 'de/aetherion/mining/isle/MineProps.class' 'buildDeepForge' && need "the Mining jar still builds the Deep Forge (older than PR 433)"
names "$(J BossEngine)" 'de/aetherion/bossengine/hush/HushModule.class' 'Disabled in hush.yml' || need "the BossEngine jar's Hush has no off switch"
has_class "$(J SamuraiBoss)" 'net/aetherion/samuraiboss/render/fx/Telegraph$Shape.class' && need "the SamuraiBoss jar still has Telegraph\$Shape (older than PR 428)"
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/pack_check.py" "$ST/surface.py" \
  "$ST/secret.py" "$ST/files.py" "$ST/patch_tab_style.py" "$ST/proxy_brand.py" || need "a bundle script is broken"
[ "$(grep -c . "$ST/expected_missing.txt")" = 41 ] || need "expected_missing.txt does not name 41 lines"
[ -n "$PX" ] && [ -d "$PX/plugins" ] || need "proxy: server folder not found"
# the served pack: pack.path must be the file the proxy's url serves, and the PC built from exactly that zip
PACK=$(pack_file); U=$(pack_url); PACK_TODO=1
if [ -z "$PACK" ] || [ ! -f "$PACK" ]; then
  need "pack: pack.path is missing or names no file"
elif [ -z "$U" ]; then
  need "pack: no url in the proxy's pack.properties"
elif [ ! -s "$ST/served.zip" ]; then
  need "pack: served.zip is missing"
else
  us=$(url_sha1 "$U"); fs=$(sha1_of "$PACK"); ls=$(live_sha1); ns=$(sha1_of "$ST/served.zip")
  [ "$us" = "$fs" ] || need "pack: the url serves ${us:0:8}, pack.path holds ${fs:0:8} - not the served file"
  if [ "$fs" = "$ns" ]; then
    echo "pack: the served zip is this round's already (${ns:0:8})"; PACK_TODO=0
  elif [ -z "$ls" ]; then
    need "pack: live.sha1 (the served zip the PC built from) is missing"
  elif [ "$fs" != "$ls" ]; then
    need "pack: the served zip is ${fs:0:8}, the PC built from ${ls:0:8} - swapped since? build again"
  else
    python3 "$ST/pack_check.py" "$PACK" "$ST/served.zip" "$ST/expected.sha256" "$ST/gone.txt" > "$ST/pack-check.txt" 2>&1 \
      || { echo "!! served pack:"; cat "$ST/pack-check.txt"; fail=1; }
  fi
fi
[ "$PACK_TODO" = 1 ] && [ -e "$BK/pack" ] && need "$BK/pack exists already (the pack part ran before?)"
[ -e "$BK" ] && [ "$MODE" != --dry ] && [ -e "$BK/go.started" ] && need "$BK/go.started exists (the round ran before?)"
# every backend: running, each of the round's jars it loads exactly once, no other plugin there leans on them
declare -A LIVE TODO PLS SURF
SURF_TXT=$(mktemp)
for a in $ORDER; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { need "$a server dir not resolved"; continue; }
  n=$(java_all "$d" | grep -c .)
  [ "$n" = 1 ] || need "$a: $n java processes (expected 1)"
  PLS[$a]=$(plugins_of "$a")
  [ -n "$(jars_named "$d" AetherionCore)" ] || need "$a loads no AetherionCore"
  TODO[$a]=0
  for pl in ${PLS[$a]}; do
    js=$(jars_named "$d" "$pl")
    c=$(printf '%s' "$js" | grep -c .)
    [ "$c" = 1 ] || { need "$a has $c $pl jars ($(echo $js))"; continue; }
    LIVE[$a.$pl]=$js
    s=$(short "$d/plugins/$js")
    [ "$s" = "${NEW[$pl]:-}" ] || TODO[$a]=1
    # the surface check, once per live jar
    k="$pl.$s"
    if [ -z "${SURF[$k]:-}" ]; then
      out=$(python3 "$ST/surface.py" "$d/plugins/$js" "$(new_jar "$pl")" "$ST/expected_missing.txt" "$ST/explained.txt" 2>&1)
      SURF[$k]=1
      echo "  surface $pl live $s: $(echo "$out" | head -1)" >> "$SURF_TXT"
      echo "$out" | grep '^!!' | sed "s/^!! /!! $pl live $s: /" >> "$SURF_TXT"
    fi
  done
  for j in "$d"/plugins/*.jar; do
    pn=$(plugname "$j")
    [[ " $ALL_PLUGINS " == *" $pn "* ]] && continue
    for dep in $(plugdeps "$j"); do
      [[ " $ALL_PLUGINS " == *" $dep "* ]] && need "$a: $pn ($(basename "$j")) leans on $dep and is not built in this round"
    done
  done
done
grep -q '^!!' "$SURF_TXT" && fail=1
# the files the round patches, read only (the same looks are taken again once each server is down)
FILES_TXT=$(mktemp)
for a in $ORDER; do
  d=$(dir_of "$a"); [ -n "$d" ] || continue
  out=$(python3 "$ST/secret.py" backend-look "$d" 2>&1 | tail -1)
  echo "  $a secret: $out" >> "$FILES_TXT"
  case "$out" in OK*) ;; *) fail=1 ;; esac
  [ -f "$d/$TAB_DIR/config.yml" ] && echo "  $a tab: $(tab_look "$a" "$d")" >> "$FILES_TXT"
  if [[ " ${PLS[$a]:-} " == *" BossEngine "* ]]; then
    echo "  $a $(python3 "$ST/files.py" hush "$d" "$(new_jar BossEngine)" --check 2>&1 | tail -1)" >> "$FILES_TXT"
  fi
done
grep -q '^  [a-z]* hush: !!\|^  [a-z]* !!' "$FILES_TXT" && fail=1
if [ -n "$PX" ]; then
  ppid=$(java_of "$PX")
  [ -n "$ppid" ] || need "proxy: not running"
  out=$(python3 "$ST/secret.py" proxy-look "$PX" $ppid 2>&1 | tail -1)
  echo "  proxy secret: $out" >> "$FILES_TXT"
  case "$out" in OK*) ;; *) fail=1 ;; esac
  out=$(python3 "$ST/secret.py" same "$PX" $(all_pairs) 2>&1 | tail -1)
  echo "  forwarding secret: $out" >> "$FILES_TXT"
  case "$out" in OK*) ;; *) fail=1 ;; esac
  out=$(python3 "$ST/secret.py" servers "$PX" $(all_pairs) 2>&1)
  echo "$out" | sed 's/^/  proxy servers: /' >> "$FILES_TXT"
  case "$(echo "$out" | tail -1)" in OK*) ;; *) fail=1 ;; esac
  python3 "$ST/proxy_brand.py" "$PX" "$ST/server-icon.png" --check 2>&1 | grep -E '^(proxy plugins|icon|motd|!!)' \
    | sed 's/^/  proxy brand: /' >> "$FILES_TXT"
  grep -q 'proxy brand: !!' "$FILES_TXT" && fail=1
fi
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
cat "$SURF_TXT" "$FILES_TXT"
rm -f "$SURF_TXT" "$FILES_TXT"
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
[ "$PACK_TODO" = 1 ] && sed 's/^/  /' "$ST/pack-check.txt"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "jars already this round's" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"; date '+%F %T' > "$BK/go.started"

# ------------------------------------------------------------------ 0. the new secret (never printed)
out=$(python3 "$ST/secret.py" gen "$SECRET_NEW" 2>&1 | tail -1); echo "=== forwarding secret: $out"
case "$out" in DONE*|ALREADY*) ;; *) echo "!! no new secret - nothing touched"; echo "ALL DONE $(date +%T)"; exit 1 ;; esac

# ------------------------------------------------------------------ 1. the pack
PACK_RESULT="already this round's"
if [ "$PACK_TODO" = 1 ]; then
  echo "=== pack swap $(date +%T)"
  if [ "$(sha1_of "$PACK")" != "$(live_sha1)" ]; then
    echo "!! the served zip changed since the PC built from it (another swap?) - not swapped, no server touched"
    PACK_RESULT="NOT SWAPPED (the served zip changed since the build)"
  else
    mkdir -p "$BK/pack"
    PACK_OLD=$(sha1_of "$PACK")
    if cp -p "$PACK" "$BK/pack/"; then
      t="$PACK.$NAME-tmp"
      if cp "$ST/served.zip" "$t" && chown --reference="$PACK" "$t" && chmod --reference="$PACK" "$t" && mv -f "$t" "$PACK"; then
        want=$(sha1_of "$ST/served.zip")
        for i in 1 2 3 4 5; do got=$(url_sha1 "$(pack_url)"); [ "$got" = "$want" ] && break; sleep 3; done
        echo "  served zip now sha1 ${want:0:8}, the url serves ${got:0:8} (old ${PACK_OLD:0:8}); the proxy reads the hash at its start"
        if [ "$got" = "$want" ]; then PACK_RESULT="OK (sha1 ${want:0:8}, was ${PACK_OLD:0:8})"
        else echo "!! the url does not serve the new pack - the old one goes back"; pack_restore; PACK_RESULT="ROLLED BACK (the url did not serve it)"; fi
      else
        rm -f "$t"; echo "!! the new pack could not be put in place - the old one stays"; PACK_RESULT="NOT SWAPPED (copy failed)"
      fi
    else
      rmdir "$BK/pack" 2>/dev/null
      echo "!! no backup of the served pack - not swapped"; PACK_RESULT="NOT SWAPPED (no backup)"
    fi
  fi
fi
case "$PACK_RESULT" in
  OK*|"already this round's") ;;
  *) echo "!! the pack is not this round's - no server touched"
     echo "=== summary $(date +%T)"; echo "  pack: $PACK_RESULT"; echo "ALL DONE $(date +%T)"; exit 1 ;;
esac

# ------------------------------------------------------------------ 2. chat line, then the proxy goes down
NOTICED=0
echo "=== chat notice on every server $(date +%T)"
for a in $ORDER; do notice "$a"; done
[ "$NOTICED" = 0 ] || sleep 5
echo "=== proxy stop $(date +%T)"
if ! stop_proxy; then
  echo "!! the proxy did not stop within 30 s - no backend touched, the old pack goes back (the old Core stays)"
  [ "$PACK_TODO" = 1 ] && [ -d "$BK/pack" ] && pack_restore
  echo "=== summary $(date +%T)"; echo "  pack: put back"; echo "  proxy: did not stop"; echo "ALL DONE $(date +%T)"; exit 1
fi
echo "  proxy down"

# ------------------------------------------------------------------ 3. the backends
declare -A RESULT ERRS
# proof <alias> <dir> <inode> <lines>: what this start itself says about the round (the look shows in a client only)
proof() {
  local a=$1 d=$2 B
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  grep -aE "Tab frame: |\[Hush\] |\[TAB\] (Enabled|Disabled)" "$B" | sed -E 's/^\[[0-9:]+ [A-Z]+\]: //' \
    | san | cut -c1-200 | head -6 | sed "s/^/  proof $a: /"
  if [[ " ${PLS[$a]} " == *" BossEngine "* ]]; then
    grep -aq "\[Hush\] Disabled in hush.yml" "$B" || echo "!! $a: no '[Hush] Disabled in hush.yml.' line in this start"
  fi
  grep -aq "Tab frame: on" "$B" || echo "  note $a: no 'Tab frame: on' line in this start"
  rm -f "$B"
}
# secret_patch <alias> <dir>: the new secret into paper-global.yml (copy in $BK/<alias>/secret first)
secret_patch() {
  local out
  out=$(python3 "$ST/secret.py" backend-patch "$2" "$SECRET_NEW" "$BK/$1/secret" 2>&1 | tail -1)
  echo "  secret: $out"
  case "$out" in DONE*|ALREADY*) return 0 ;; *) SECRET_BAD="$SECRET_BAD $1"; return 1 ;; esac
}
# deploy_one <alias> <jars|secret>: stop, (jars,) secret, TAB, hush, start, check
deploy_one() {
  local a=$1 what=$2 d p pl live s
  d=$(dir_of "$a"); p="$d/plugins"
  echo "=== $a stop $(date +%T) ($what)"
  stop_server "$a" "$d" || { echo "!! $a java still running after the stop - nothing changed there"; RESULT[$a]="NOT TOUCHED (did not stop) - old secret, the proxy cannot reach it"; return 1; }
  mkdir -p "$BK/$a"
  if [ "$what" = jars ]; then
    for pl in ${PLS[$a]}; do
      live=${LIVE[$a.$pl]}
      if [ "$(short "$p/$live")" = "${NEW[$pl]}" ]; then echo "  $pl already ${NEW[$pl]}"; continue; fi
      [ -e "$BK/$a/$live" ] || cp -p "$p/$live" "$BK/$a/$live"
      cp "$(new_jar "$pl")" "$p/$live.$NAME-tmp" && chown --reference="$BK/$a/$live" "$p/$live.$NAME-tmp" \
        && chmod --reference="$BK/$a/$live" "$p/$live.$NAME-tmp" && mv -f "$p/$live.$NAME-tmp" "$p/$live"
      rm -f "$p/.paper-remapped/$live"
      echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
    done
  fi
  secret_patch "$a" "$d"
  tab_patch "$a" "$d"
  hush_patch "$a" "$d"
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  ERRS[$a]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then
    proof "$a" "$d" $s
    if [ "$what" = jars ]; then RESULT[$a]=OK
    elif [ "${TODO[$a]}" = 1 ]; then RESULT[$a]="new secret, TAB, hush; OLD jars (the jar run stopped earlier)"
    else RESULT[$a]="OK (jars were this round's already; new secret, TAB, hush)"; fi
    echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jars and files go back (the new secret stays)"
  stop_server "$a" "$d" || echo "!! $a java still running"
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jars run, new secret)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}

SECRET_BAD=""
jars_on=1
for a in $ORDER; do
  if [ "$jars_on" = 1 ] && [ "${TODO[$a]}" = 1 ]; then
    deploy_one "$a" jars || jars_on=0
  else
    [ "${TODO[$a]}" = 1 ] || echo "=== $a: jars already this round's"
    deploy_one "$a" secret || true
  fi
done
any_new=0
for a in $ORDER; do
  d=$(dir_of "$a")
  for j in $(jars_named "$d" AetherionCore); do [ "$(short "$d/plugins/$j")" = "${NEW[AetherionCore]}" ] && any_new=1; done
done
if [ "$any_new" = 0 ] && [ "$PACK_TODO" = 1 ] && [ -d "$BK/pack" ]; then
  echo "!! no backend runs the new Core - the old pack goes back"
  pack_restore && PACK_RESULT="PUT BACK (no backend runs the new Core)"
fi

# ------------------------------------------------------------------ 4. the proxy: new secret, brand, start
echo "=== proxy files $(date +%T)"
PX_RESULT="?"
out=$(python3 "$ST/secret.py" proxy-patch "$PX" "$SECRET_NEW" "$BK/proxy/secret" 2>&1 | tail -1)
echo "  secret: $out"
case "$out" in DONE*|ALREADY*) ;; *) SECRET_BAD="$SECRET_BAD proxy" ;; esac
BRAND=0
if keep_file proxy "$PX" velocity.toml && { [ ! -f "$PX/server-icon.png" ] || keep_file proxy "$PX" server-icon.png; }; then
  [ -f "$PX/server-icon.png" ] || { mkdir -p "$BK/proxy"; echo server-icon.png >> "$BK/proxy/created.txt"; }
  python3 "$ST/proxy_brand.py" "$PX" "$ST/server-icon.png" --apply 2>&1 | grep -E '^(icon|motd|!!)' | sed 's/^/  brand: /'
  BRAND=1
  toml_ok "$PX/velocity.toml" || { echo "!! velocity.toml does not parse after the brand - it goes back"; files_restore proxy "$PX"; BRAND=0; }
else
  echo "  brand: no copy of velocity.toml / server-icon.png could be made - left out"
fi
if proxy_up; then
  proxy_lines
  PX_RESULT="OK (new secret$( [ "$BRAND" = 1 ] && echo ", icon and MOTD"))"
else
  proxy_lines
  if [ "$BRAND" = 1 ]; then
    echo "!! the proxy did not come up within 90 s - icon and MOTD go back, one more start"
    stop_proxy || echo "!! proxy java still running"
    files_restore proxy "$PX"
    if proxy_up; then proxy_lines; PX_RESULT="OK without the brand (new secret; icon and MOTD put back)"; else PX_RESULT="DOWN - needs a hand"; fi
  else
    PX_RESULT="DOWN - needs a hand"
  fi
fi
echo "=== forwarding secret $(date +%T)"
SECRET_RESULT=$(python3 "$ST/secret.py" match "$SECRET_NEW" "$PX" $(all_pairs) 2>&1 | tail -1)
echo "  $SECRET_RESULT"

echo "=== after the round $(date +%T)"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in $ALL_PLUGINS; do
    for j in $(jars_named "$d" "$pl"); do line="$line ${pl#Aetherion}=$(short "$d/plugins/$j")"; done
  done
  echo "--- $a:$line | ${ERRS[$a]:-not restarted}"
done
echo "=== summary $(date +%T)"
echo "  pack: $PACK_RESULT"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "  proxy: $PX_RESULT"
echo "  forwarding secret: $SECRET_RESULT${SECRET_BAD:+ (not written at:$SECRET_BAD)}"
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
