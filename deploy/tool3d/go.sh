#!/bin/bash
# Round tool3d goes live (2026-12-13): the tools in the hand are 3D models (PR 423), the Journal's bookmarks carry
# their names on the left (PR 421) and the HUD's status tile grows into the top-left screen corner (PR 424).
#   pack:   the served pack built on the PC from the live one (served.zip): 30 tool models and their textures under
#           aetherion:item/tool, the 30 item models the live material files already name for those CustomModelData
#           (they now only point at the tool models), the Journal's name font jrn_y22, the status tile's four plates
#           and the carrier font (in v1_21_1/ and the ae_hud_* overlays). Every row of the live pack
#           must still be there (the farm and fish props, the gun's 4 echo_shard rows and 26 sound events), no CIT
#           rule may cover the tools, no overlay may hide them. pack.path names the served zip, the proxy's url must
#           serve exactly that file, live.sha1 is the sha1 of the zip the PC built from. It goes first.
#   jars:   AetherionCore (every server) and AetherionItems (the servers that already load it), under their live names.
# One clickable chat line on every server first, then each server restarts at once, players or not (Robb
# 2026-12-11). mmo-r first, the hub last. A server that does not come up right gets its old jars back on its own and
# the run stops (rollback.sh does the same by hand). Backups: backups/<name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
new_jar() { echo "$ST/jars/$1.jar"; }

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || { echo "!! bundle files damaged (SHA256SUMS)"; fail=1; }
n_all=$(echo $ALL_PLUGINS | wc -w)
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = "$n_all" ] || { echo "!! jars.sha256 should name $n_all jars"; fail=1; }
  ( cd "$ST/jars" 2>/dev/null && sha256sum -c --quiet ../jars.sha256 ) || { echo "!! a staged jar differs from the PC build"; fail=1; }
else
  echo "!! jars.sha256 missing"; fail=1
fi
declare -A NEW
for pl in $ALL_PLUGINS; do
  j=$(new_jar "$pl")
  [ "$(plugname "$j")" = "$pl" ] || { echo "!! jars/$pl.jar: plugin.yml name is '$(plugname "$j")'"; fail=1; continue; }
  NEW[$pl]=$(short "$j")
done
# the jars must carry what this round is about (else they came from another tree), and what is live since the rounds
# before (PR 399-419)
has_class() { unzip -l "$1" 2>/dev/null | grep -qF "$2"; }
names() { unzip -p "$1" "$2" 2>/dev/null | grep -aqF "$3"; }
need() { echo "!! $1"; fail=1; }
J() { new_jar "$1"; }
has_class "$(J AetherionItems)" 'de/aetherion/items/gun/GunService.class' || need "the Items jar has no GunService (older than PR 400)"
names "$(J AetherionItems)" 'de/aetherion/items/gun/GunState.class' 'triggerBlocked' || need "the Items jar has no Lullbreaker trigger fix (older than PR 403)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/dev/DevHubs.class' 'Every bow, and the Lullbreaker.' || need "the Items jar's dev menu has no Lullbreaker shelf (older than PR 402)"
has_text() { unzip -p "$1" '*.class' 2>/dev/null | grep -aqF "$2"; }
has_class "$(J AetherionItems)" 'de/aetherion/items/skill/tree/TreeNode.class' || need "the Items jar has no skill trees (older than PR 399)"
has_text "$(J AetherionItems)" 'What you carry' || need "the Items jar is not the UI pass's (PR 411)"
has_class "$(J AetherionItems)" 'de/aetherion/items/hud/ScreenArt$ScrollLines.class' || need "the Items jar has no ScrollLines (older than PR 412)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/ChromeBack.class' || need "the Core jar has no ChromeBack (older than PR 411)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/JournalBook.class' || need "the Core jar has no JournalBook (older than PR 411)"
names "$(J AetherionCore)" 'de/aetherion/core/api/HudStage.class' 'SCROLL_MAX_LINES' || need "the Core jar's HudStage has no SCROLL_MAX_LINES (older than PR 412)"
# the Farming and Fishing isles (PR 413, PR 416) and the turning mill (PR 419), all live
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'brightwater' || need "the Items jar's Journal has no Farming Isle book (older than PR 413)"
unzip -p "$(J AetherionItems)" minimaps.json 2>/dev/null | grep -q '"farm_top"' || need "the Items jar's minimaps.json has no farm_top sheet (older than PR 413)"
names "$(J AetherionCore)" 'de/aetherion/core/api/FarmAccess.class' 'farmIsleSpot' || need "the Core jar's FarmAccess has no farmIsleSpot (older than PR 413)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'skywater' || need "the Items jar's Journal has no Fishing Isle book (older than PR 416)"
names "$(J AetherionItems)" 'de/aetherion/items/economy/FishShopService.class' 'Fischh' || need "the Items jar's fish shop is not German (older than PR 416)"
unzip -p "$(J AetherionItems)" minimaps.json 2>/dev/null | grep -q '"fish_top"' || need "the Items jar's minimaps.json has no fish_top sheet (older than PR 416)"
names "$(J AetherionCore)" 'de/aetherion/core/api/FishAccess.class' 'fishIsleSpot' || need "the Core jar's FishAccess has no fishIsleSpot (older than PR 416)"
has_class "$(J AetherionCore)" 'de/aetherion/core/world/PropSpin.class' || need "the Core jar has no PropSpin (older than PR 419: the mill would stop turning)"
# this round (PR 421): the Journal's home page takes the bookmarks' names, and the Items jar hands them over
names "$(J AetherionCore)" 'de/aetherion/core/api/JournalPage.class' 'Ljava/util/Map;Ljava/util/Map;II' || need "the Core jar's JournalPage takes no bookmark names (not this round's, PR 421)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'Ljava/util/Map;Ljava/util/Map;II' || need "the Items jar's Journal hands over no bookmark names (not this round's, PR 421)"
# and PR 424: the status tile's plate starts left of the tile and is wider (HudPen.PLATE_X, PLATE_ADVANCE)
names "$(J AetherionItems)" 'de/aetherion/items/hud/HudPen.class' 'PLATE_ADVANCE' || need "the Items jar's status tile does not reach into the corner (not this round's, PR 424)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/PageMotion.class' || need "the Core jar has no PageMotion (PR 404)"
python3 - "$(J AetherionCore)" <<'PY2' || need "the Core jar still deep-clones packets (InventoryVeil or PageMotion)"
import sys, zipfile
z = zipfile.ZipFile(sys.argv[1])
for name in ("InventoryVeil", "PageMotion"):
    blob = b"".join(z.read(n) for n in z.namelist() if n.startswith("de/aetherion/core/api/" + name) and n.endswith(".class"))
    if b"shallowClone" not in blob or b"deepClone" in blob:
        sys.exit(1)
PY2
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/pack_check.py" || need "a bundle script is broken"
python3 -c 'import json,sys; sys.exit(0 if len(json.load(open(sys.argv[1]))) == 116 else 1)' "$ST/overrides.json" || need "overrides.json does not name 116 rows"
[ -n "$PX" ] && [ -d "$PX/plugins" ] || need "proxy: server folder not found (the pack url is read there)"
# the served pack: pack.path must be the file the proxy's url serves, and the PC built from exactly that zip
PACK=$(pack_file); U=$(pack_url); PACK_TODO=1
if [ -z "$PACK" ] || [ ! -f "$PACK" ]; then
  echo "!! pack: pack.path is missing or names no file"; fail=1
elif [ -z "$U" ]; then
  echo "!! pack: no url in the proxy's pack.properties"; fail=1
elif [ ! -s "$ST/served.zip" ]; then
  echo "!! pack: served.zip is missing"; fail=1
else
  us=$(url_sha1 "$U"); fs=$(sha1_of "$PACK"); ls=$(live_sha1); ns=$(sha1_of "$ST/served.zip")
  [ "$us" = "$fs" ] || { echo "!! pack: the url serves ${us:0:8}, pack.path holds ${fs:0:8} - not the served file"; fail=1; }
  if [ "$fs" = "$ns" ]; then
    echo "pack: the served zip is this round's already (${ns:0:8})"; PACK_TODO=0
  elif [ -z "$ls" ]; then
    echo "!! pack: live.sha1 (the served zip the PC built from) is missing"; fail=1
  elif [ "$fs" != "$ls" ]; then
    echo "!! pack: the served zip is ${fs:0:8}, the PC built from ${ls:0:8} - swapped since? build again"; fail=1
  else
    python3 "$ST/pack_check.py" "$PACK" "$ST/served.zip" "$ST/expected.sha256" "$ST/overrides.json" > "$ST/pack-check.txt" 2>&1 \
      || { echo "!! served pack:"; cat "$ST/pack-check.txt"; fail=1; }
  fi
fi
[ "$PACK_TODO" = 1 ] && [ -e "$BK/pack" ] && { echo "!! $BK/pack exists already (the pack part ran before?)"; fail=1; }
# every server: running, each of the round's jars it loads exactly once; one that loads none of them is left alone
declare -A LIVE TODO PLS
for a in $ORDER; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { echo "!! $a server dir not resolved"; fail=1; continue; }
  n=$(java_all "$d" | grep -c .)
  [ "$n" = 1 ] || { echo "!! $a: $n java processes (expected 1)"; fail=1; }
  PLS[$a]=$(plugins_of "$a")
  [ -n "$(jars_named "$d" AetherionCore)" ] || { echo "!! $a loads no AetherionCore"; fail=1; }
  TODO[$a]=0
  for pl in ${PLS[$a]}; do
    js=$(jars_named "$d" "$pl")
    c=$(printf '%s' "$js" | grep -c .)
    [ "$c" = 1 ] || { echo "!! $a has $c $pl jars ($(echo $js))"; fail=1; continue; }
    LIVE[$a.$pl]=$js
    [ "$(short "$d/plugins/$js")" = "${NEW[$pl]:-}" ] || TODO[$a]=1
  done
done
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
[ "$PACK_TODO" = 1 ] && sed 's/^/  /' "$ST/pack-check.txt"
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  [ -n "${PLS[$a]}" ] || { echo "  $a: loads none of this round's plugins - left alone"; continue; }
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "already this round's" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"

# ------------------------------------------------------------------ 1. the pack
PACK_RESULT="already this round's"
if [ "$PACK_TODO" = 1 ]; then
  echo "=== pack swap $(date +%T)"
  if [ "$(sha1_of "$PACK")" != "$(live_sha1)" ]; then
    echo "!! the served zip changed since the PC built from it (another swap?) - not swapped, no backend touched"
    PACK_RESULT="NOT SWAPPED (the served zip changed since the build)"
  else
    mkdir -p "$BK/pack"
    PACK_OLD=$(sha1_of "$PACK")
    if cp -p "$PACK" "$BK/pack/"; then
      t="$PACK.$NAME-tmp"
      if cp "$ST/served.zip" "$t" && chown --reference="$PACK" "$t" && chmod --reference="$PACK" "$t" && mv -f "$t" "$PACK"; then
        want=$(sha1_of "$ST/served.zip")
        for i in 1 2 3 4 5; do got=$(url_sha1 "$(pack_url)"); [ "$got" = "$want" ] && break; sleep 3; done
        echo "  served zip now sha1 ${want:0:8}, the url serves ${got:0:8} (old ${PACK_OLD:0:8}); the proxy reads the hash within a minute"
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

# ------------------------------------------------------------------ 2. the backends
declare -A RESULT ERRS
# proof <alias> <dir> <inode> <lines>: what this start itself says about the round (the look shows in a client only).
# A line that is wrong where it belongs is named with "!!" (the server itself runs, so nothing is rolled back).
proof() {
  local a=$1 d=$2 B
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  grep -aE "Lullbreaker: " "$B" | sed -E 's/^\[[0-9:]+ [A-Z]+\]: //' | san | cut -c1-200 | head -2 | sed "s/^/  proof $a: /"
  if [[ " ${PLS[$a]} " == *" AetherionItems "* ]]; then
    grep -aq "Lullbreaker: on, 6 chambers" "$B" || echo "!! $a: no 'Lullbreaker: on, 6 chambers' line in this start"
  fi
  grep -aq "Inventory veil on" "$B" && echo "  proof $a: Inventory veil on" || echo "  note $a: no 'Inventory veil on' line (no ProtocolLib there?)"
  grep -aq "Page motion on" "$B" && echo "  proof $a: Page motion on" || echo "  note $a: no 'Page motion on' line (no ProtocolLib there?)"
  rm -f "$B"
}
deploy_one() { # deploy_one <alias> <why>
  local a=$1 why=$2 d p pl live s
  d=$(dir_of "$a"); p="$d/plugins"
  echo "=== $a stop $(date +%T) ($why)"
  stop_server "$a" "$d" || { echo "!! $a java still running after the stop - nothing swapped"; RESULT[$a]="NOT SWAPPED (did not stop)"; return 1; }
  mkdir -p "$BK/$a"
  for pl in ${PLS[$a]}; do
    live=${LIVE[$a.$pl]}
    if [ "$(short "$p/$live")" = "${NEW[$pl]}" ]; then echo "  $pl already ${NEW[$pl]}"; continue; fi
    [ -e "$BK/$a/$live" ] || cp -p "$p/$live" "$BK/$a/$live"
    cp "$(new_jar "$pl")" "$p/$live.$NAME-tmp" && chown --reference="$BK/$a/$live" "$p/$live.$NAME-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.$NAME-tmp" && mv -f "$p/$live.$NAME-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  ERRS[$a]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then
    proof "$a" "$d" $s
    RESULT[$a]=OK; echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jars go back"
  stop_server "$a" "$d" || echo "!! $a java still running"
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jars run)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}

stopped=0
case "$PACK_RESULT" in OK*|"already this round's") ;; *) stopped=1; echo "!! the pack is not this round's - no backend touched" ;; esac
if [ "$stopped" = 0 ]; then
  echo "=== chat notice on every server $(date +%T)"
  for a in $ORDER; do [ -n "${PLS[$a]}" ] && [ "${TODO[$a]}" = 1 ] && notice "$a"; done
fi
for a in $ORDER; do
  [ "$stopped" = 1 ] && { RESULT[$a]="not touched (the run stopped earlier)"; continue; }
  if [ -z "${PLS[$a]}" ]; then RESULT[$a]="not part of this round"; continue; fi
  if [ "${TODO[$a]}" != 1 ]; then RESULT[$a]="already this round's"; echo "=== $a: already this round's"; continue; fi
  deploy_one "$a" "at once: $(players "$a")" || stopped=1
done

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
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
