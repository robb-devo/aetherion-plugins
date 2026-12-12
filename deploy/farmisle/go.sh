#!/bin/bash
# Round farmisle goes live (2026-12-12): the Farming Isle Brightwater Steps (PR 413). A terraced valley over the
# mainland west of the Mining Isle, four terraces gated by Farming 5 / 12 / 20 / 30, the Farming strand FA3..FA7 on the
# isle, the cast of ten, the Atlas book /brightwater, the compass minimap.
#   pack:   the served pack built on the PC from the live one (served.zip): the 23 farm props (item/world models and
#           textures, CustomModelData 8481-8503 on turtle_scute) and the minimap sheet (font/map.json, farm_top.png).
#           The gun's 4 echo_shard rows and 26 sound events must still be there. pack.path names the served zip, the
#           proxy's url must serve exactly that file, live.sha1 is the sha1 of the zip the PC built from. It goes first.
#   world:  mmo-r's main world gets the isle inside its 552 chunks (farm/stage, graft.py; the mainland below the cut,
#           the Mining Isle and everything outside stay byte for byte). farm/survey.py first tells the mainland (joined
#           to the ground) from the old isle (hanging free) and finds the cut between them, in the dry run and again
#           with the server stopped. mmo-c loads Farming but its world never held the isle: jars only.
#   config: the isle's sections of AetherionFarming's config.yml (farm/sections.yml = the merged jar's own, patched
#           in with apply_config.py; farm-island and every other section stay) where the world was grafted.
#   jars:   AetherionCore (every server), AetherionItems, AetherionQuests, AetherionFarming, each on the servers that
#           already load it, under its live name.
# One clickable chat line on every server first, then each server restarts at once, players or not (Robb
# 2026-12-11). mmo-r first, the hub last. A server that does not come up right gets its old jars, world and config
# back on its own and the run stops (rollback.sh does the same by hand). Backups: backups/<name>.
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
# before (monsterforge/monsterlook, PR 387-396)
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
has_class "$(J AetherionItems)" 'de/aetherion/items/hud/ScreenArt$ScrollLines.class' || need "the Items jar has no ScrollLines (not this round's)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/ChromeBack.class' || need "the Core jar has no ChromeBack (not PR 411)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/JournalBook.class' || need "the Core jar has no JournalBook (not PR 411)"
names "$(J AetherionCore)" 'de/aetherion/core/api/HudStage.class' 'SCROLL_MAX_LINES' || need "the Core jar's HudStage has no SCROLL_MAX_LINES (not this round's)"
has_text "$(J AetherionQuests)" 'hud-cards.scroll' || need "the Quests jar has no scroll cards (not PR 411)"
names "$(J AetherionQuests)" 'de/aetherion/quests/talk/HudCards.class' 'endsSentence' || need "the Quests jar's HudCards has no endsSentence (older than PR 412)"
# this round's own (PR 413)
has_class "$(J AetherionFarming)" 'de/aetherion/farming/isle/Terraces.class' || need "the Farming jar has no Terraces (not this round's)"
has_class "$(J AetherionFarming)" 'de/aetherion/farming/isle/IsleDeliveries.class' || need "the Farming jar has no IsleDeliveries (not this round's)"
unzip -p "$(J AetherionFarming)" config.yml 2>/dev/null | grep -q '^  layout: brightwater-1' || need "the Farming jar's config.yml is not Brightwater Steps'"
unzip -l "$(J AetherionFarming)" 2>/dev/null | grep -qF 'skins/cast/farm_miller.png' || need "the Farming jar has no skin for the miller"
names "$(J AetherionQuests)" 'de/aetherion/quests/listener/Strands.class' 'strand.status.fa4' || need "the Quests jar's Strands has no FA4 (not this round's)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'brightwater' || need "the Items jar's Journal has no Farming Isle book (not this round's)"
unzip -p "$(J AetherionItems)" minimaps.json 2>/dev/null | grep -q '"farm_top"' || need "the Items jar's minimaps.json has no farm_top sheet"
names "$(J AetherionCore)" 'de/aetherion/core/api/FarmAccess.class' 'farmIsleSpot' || need "the Core jar's FarmAccess has no farmIsleSpot (not this round's)"
# farm/sections.yml must be exactly the merged jar's own sections (the live patch is what the jar itself carries)
unzip -p "$(J AetherionFarming)" config.yml > "$ST/jar-config.yml" 2>/dev/null
python3 - "$ST/jar-config.yml" "$ST/farm/sections.yml" "$ST/farm" <<'PY3' || need "farm/sections.yml is not the Farming jar's config (built from another tree?)"
import sys
sys.path.insert(0, sys.argv[3])
import apply_config as A
def norm(lines):
    lines = list(lines)
    while lines and not lines[-1].strip():
        lines.pop()
    return lines
jar = {k: norm(b) for k, b in A.blocks(open(sys.argv[1], encoding="utf-8").read().splitlines()) if k}
ours = {k: norm(b) for k, b in A.blocks(open(sys.argv[2], encoding="utf-8").read().splitlines()) if k}
bad = [k for k in ours if jar.get(k) != ours[k]]
if bad or len(ours) != 9:
    print("sections differ: %s (%d sections)" % (", ".join(bad), len(ours)))
    sys.exit(1)
PY3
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
FS="$ST/farm/stage"
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/pack_check.py" "$ST/farm/survey.py" \
  "$ST/farm/apply_config.py" "$FS/graft.py" "$FS/swap.py" || need "a bundle script is broken"
python3 -c 'import json,sys; sys.exit(0 if len(json.load(open(sys.argv[1]))) == 27 else 1)' "$ST/overrides.json" || need "overrides.json does not name 27 rows"
[ "$(python3 -c 'import json,sys; m=json.load(open(sys.argv[1])); print(m.get("isle"), m.get("cut"), len(m["regions"]), m["props"])' "$FS/manifest.json" 2>/dev/null)" = "farming 66 2 190" ] \
  || need "farm/stage/manifest.json is not the Farming Isle's (farming, cut 66, 2 region files, 190 props)"
for f in $(python3 -c 'import json,sys; print(" ".join(json.load(open(sys.argv[1]))["regions"]))' "$FS/manifest.json" 2>/dev/null); do
  [ -s "$FS/region/$f" ] || need "farm/stage/region/$f is missing"
done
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
# the world: mmo-r's takes the isle. farm/survey.py reads the isle's 552 chunks and tells the mainland (every block
# joined to the ground) from the old isle (every piece hanging free); the graft cuts at the lowest free block (at
# most y 66, the new isle's lowest), so the mainland stays block for block and every free piece goes. It runs again
# with the server stopped right before the graft. mmo-c loads Farming too but its world never held the isle: jars only.
declare -A GRAFT CFGP CUTY
survey_cut() { # survey_cut <alias> <world> <tag>: runs survey.py into survey-<alias>-<tag>.txt, prints the cut or nothing
  local f="$ST/survey-$1-$3.txt"
  python3 -I "$ST/farm/survey.py" "$2" "$FS" > "$f" 2>&1
  grep -E '^CUT: FIT y -?[0-9]+ ' "$f" | tail -1 | grep -oE 'y -?[0-9]+' | head -1 | cut -c3-
}
survey_lines() { # the survey's summary lines (no per-height rows, no maps)
  grep -E '^survey: [0-9]+ (of|runs)|^survey: blocks on the box|^survey: pieces by size|^survey: ground highest|^survey: new isle|^survey: commonest|^CUT:' "$1" | san | cut -c1-240
}
for a in mmor mmoc; do
  GRAFT[$a]=0; CFGP[$a]=0
  if [[ " ${PLS[$a]:-} " != *" AetherionFarming "* ]]; then
    [ "$a" = mmor ] && need "mmor loads no AetherionFarming"
    continue
  fi
  d=$(dir_of "$a"); CFG="$d/plugins/AetherionFarming/config.yml"
  W="$d/$(world_name "$d")"
  if [ "$a" = mmoc ]; then
    echo "  note mmoc: its world ($(world_name "$d")) never held the Farming Isle - only its jars change"; continue
  fi
  [ -f "$W/level.dat" ] || { need "mmor: no level.dat in its world folder"; continue; }
  if [ -e "$W/.farmisle-grafted" ]; then
    echo "  mmor: world grafted in an earlier run of this round (.farmisle-grafted) - no graft again"; CFGP[$a]=1
  else
    c=$(survey_cut mmor "$W" dry)
    survey_lines "$ST/survey-mmor-dry.txt" | sed "s/^/  mmor /"
    if [ -n "$c" ]; then
      # the graft's own dry run on the live files (reads only): every chunk must be safe to graft
      python3 -I "$FS/graft.py" --world "$W" --stage "$FS" --backup "$ST/graft-dry-backup" --cut "$c" > "$ST/graft-dry-mmor.txt" 2>&1
      grep -E '^region/|^decor.json' "$ST/graft-dry-mmor.txt" | san | cut -c1-200 | sed 's/^/  mmor graft (dry): /'
      if grep -q '^dry run: nothing was changed' "$ST/graft-dry-mmor.txt"; then
        GRAFT[$a]=1; CFGP[$a]=1; CUTY[$a]=$c
        echo "  mmor: the graft cuts at y $c (the survey runs again with the server stopped)"
      else
        need "mmor: the graft's dry run refuses: $(tail -1 "$ST/graft-dry-mmor.txt" | san | cut -c1-200)"
      fi
    else
      need "mmor: no flat cut parts the mainland from the old isle - nothing is grafted (all of it: survey-mmor-dry.txt)"
    fi
  fi
  if [ "${CFGP[$a]}" = 1 ]; then
    [ -f "$CFG" ] || { need "$a: no live AetherionFarming/config.yml"; continue; }
    python3 "$ST/farm/apply_config.py" "$CFG" "$ST/farm/sections.yml" --dry > "$ST/cfg-$a.txt" 2>&1 \
      || need "$a: apply_config.py --dry failed: $(tail -1 "$ST/cfg-$a.txt")"
    echo "  $a config (dry): $(tr '\n' ',' < "$ST/cfg-$a.txt" | sed 's/,$//')"
  fi
  [ "${GRAFT[$a]}" = 1 ] && [ -e "$BK/graft-$a" ] && need "$BK/graft-$a exists already (the graft ran before?)"
done
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|graft\.py|survey\.py|apply_config\.py|wipe\.sh" | grep -v grep \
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
  grep -aE "Lullbreaker: |Farming Isle|WorldDecor: [0-9]+ props in 'world'" "$B" | sed -E 's/^\[[0-9:]+ [A-Z]+\]: //' \
    | san | cut -c1-200 | head -8 | sed "s/^/  proof $a: /"
  if [[ " ${PLS[$a]} " == *" AetherionItems "* ]]; then
    grep -aq "Lullbreaker: on, 6 chambers" "$B" || echo "!! $a: no 'Lullbreaker: on, 6 chambers' line in this start"
  fi
  if [ "${CFGP[$a]:-0}" = 1 ]; then
    grep -aq "Farming Isle terraces: 5 (" "$B" || echo "!! $a: no 'Farming Isle terraces: 5' line in this start"
    grep -aq "Farming Isle (Brightwater Steps): 25 plots, 10 NPCs placed" "$B" \
      || echo "!! $a: no 'Farming Isle (Brightwater Steps): 25 plots, 10 NPCs placed' line in this start"
  fi
  grep -aq "Inventory veil on" "$B" && echo "  proof $a: Inventory veil on" || echo "  note $a: no 'Inventory veil on' line (no ProtocolLib there?)"
  grep -aq "Page motion on" "$B" && echo "  proof $a: Page motion on" || echo "  note $a: no 'Page motion on' line (no ProtocolLib there?)"
  rm -f "$B"
}
# world_in <alias>: the isle into the world (graft.py --apply) and the isle's sections into the Farming config.
# Returns 1 when the graft did not apply (graft.py writes nothing unless every chunk grafts).
world_in() {
  local a=$1 d W CFG rc
  d=$(dir_of "$a"); W="$d/$(world_name "$d")"; CFG="$d/plugins/AetherionFarming/config.yml"
  if [ "${GRAFT[$a]:-0}" = 1 ]; then
    echo "  graft: survey again, server stopped $(date +%T)"
    c=$(survey_cut "$a" "$W" stopped)
    survey_lines "$ST/survey-$a-stopped.txt" | sed 's/^/    /'
    [ -n "$c" ] || { echo "!! $a: with the server stopped the survey finds no flat cut - nothing grafted"; return 1; }
    echo "  graft: the Farming Isle into $a's world, cut y $c $(date +%T)"
    python3 -I "$FS/graft.py" --world "$W" --stage "$FS" --backup "$BK/graft-$a" --cut "$c" --apply > "$BK/graft-$a.log" 2>&1
    rc=$?
    san < "$BK/graft-$a.log" | cut -c1-200 | tail -n 14 | sed 's/^/    /'
    if [ "$rc" != 0 ] || ! grep -q '^APPLIED:' "$BK/graft-$a.log"; then
      echo "!! $a: the graft did not apply (exit $rc)"; return 1
    fi
    touch "$W/.farmisle-grafted" && chown --reference="$W/level.dat" "$W/.farmisle-grafted"
    echo "  graft: done $(date +%T)"
  fi
  if [ "${CFGP[$a]:-0}" = 1 ]; then
    [ -e "$BK/$a-farming-config.yml" ] || cp -p "$CFG" "$BK/$a-farming-config.yml"
    python3 "$ST/farm/apply_config.py" "$CFG" "$ST/farm/sections.yml" 2>&1 | sed "s/^/  config $a: /"
    chown --reference="$BK/$a-farming-config.yml" "$CFG"; chmod --reference="$BK/$a-farming-config.yml" "$CFG"
  fi
  return 0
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
  if ! world_in "$a"; then
    echo "!! $a: its old jars go back, the world was not changed"
    world_back "$a"
    restore_server "$a" "$d"
    s=$(snap "$d")
    start_server "$a" "$d" || echo "!! no java for $a after the start"
    if wait_boot "$d" $s 240; then RESULT[$a]="NOT SWAPPED (the graft failed; the old jars run)"; else RESULT[$a]="DOWN - needs a hand"; fi
    return 1
  fi
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  ERRS[$a]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then
    proof "$a" "$d" $s
    RESULT[$a]=OK; [ "${GRAFT[$a]:-0}" = 1 ] && RESULT[$a]="OK (isle grafted)"; echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jars, world and config go back"
  stop_server "$a" "$d" || echo "!! $a java still running"
  world_back "$a"
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jars and world run)"; else RESULT[$a]="DOWN - needs a hand"; fi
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
# the pads to and from the isle measure their arcs once the worlds stand (Hub IslandLaunchPads): their lines on mmo-r
if [ "${GRAFT[mmor]:-0}" = 1 ]; then
  L="$(dir_of mmor)/logs/latest.log"
  echo "=== the farm pads on mmor (arcs against the new isle)"
  grep -aiE "pad [a-z_]*farm[a-z_]*|Return slime pad|no arc clears|Island launch pads loaded" "$L" 2>/dev/null \
    | sed -E 's/^\[[0-9:]+ [A-Z]+\]: //' | san | cut -c1-200 | tail -n 12 | sed 's/^/  /'
fi
echo "=== summary $(date +%T)"
echo "  pack: $PACK_RESULT"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
