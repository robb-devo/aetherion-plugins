#!/bin/bash
# Round fishisle goes live (2026-12-12): the Fishing overhaul (PR 416). Fable's cast (nibbles, the Focus track, the
# tug), the new isle Skywater in place of the old bought one (a crater lake in the sky, fished outward ring by ring),
# pier gates per water (nothing bites below a water's level or before its gate), the strand FI3..FI7 on the isle, the
# cast of six, the boards in German, the Angler's Log as a species book, the Eldermaw's own body, the minimap.
#   pack:   the served pack built on the PC from the live one (served.zip): the harbour props (item/world models and
#           textures, CustomModelData 8504-8525 on turtle_scute), the 36 fish icons (item/gui/fish, 8530-8547 and
#           8550-8567) and the minimap sheet (font/map.json, fish_top.png). The gun's 4 echo_shard rows, the farm
#           props' 23 rows and the gun's 26 sound events must still be there. It goes first.
#   world:  mmo-r's main world gets the isle inside its 506 chunks (fish/stage, graft.py; everything outside stays byte
#           for byte). fish/survey.py first reads the box (whole box when nothing touches its edges, else one flat cut
#           over the mainland), in the dry run and again with the server stopped. Other servers: jars and config only.
#   config: the round's 10 sections of AetherionFishing's config.yml (fish/sections.yml = the merged jar's own, patched
#           in with apply_config.py) wherever Fishing is loaded; on mmo-r the Hub's fishing pads and the Teleports
#           entry (fish/hubpads.py: the return pad onto the isle's baked slime pad, the landing).
#   pads:   once mmo-r is up, the isle's return pad is proven slime and the Farming Isle's return pad gets its slime
#           back (gone since round farmisle replaced the old Farming isle), over rcon.
#   jars:   AetherionCore (every server), AetherionItems, AetherionQuests, AetherionFishing, each on the servers that
#           already load it, under its live name.
# One clickable chat line on every server first, then each server restarts at once, players or not (Robb
# 2026-12-11). mmo-r first, the hub last. A server that does not come up right gets its old jars, world and configs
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
# live since round farmisle (PR 413): still in the merged tree
names "$(J AetherionQuests)" 'de/aetherion/quests/listener/Strands.class' 'strand.status.fa4' || need "the Quests jar's Strands has no FA4 (older than PR 413)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'brightwater' || need "the Items jar's Journal has no Farming Isle book (older than PR 413)"
unzip -p "$(J AetherionItems)" minimaps.json 2>/dev/null | grep -q '"farm_top"' || need "the Items jar's minimaps.json has no farm_top sheet (older than PR 413)"
names "$(J AetherionCore)" 'de/aetherion/core/api/FarmAccess.class' 'farmIsleSpot' || need "the Core jar's FarmAccess has no farmIsleSpot (older than PR 413)"
# this round's own (PR 416)
has_class "$(J AetherionFishing)" 'de/aetherion/fishing/isle/FishGates.class' || need "the Fishing jar has no FishGates (not this round's)"
has_class "$(J AetherionFishing)" 'de/aetherion/fishing/isle/FishStrand.class' || need "the Fishing jar has no FishStrand (not this round's)"
has_class "$(J AetherionFishing)" 'de/aetherion/fishing/isle/FishIcons.class' || need "the Fishing jar has no FishIcons (not this round's)"
names "$(J AetherionFishing)" 'de/aetherion/fishing/isle/LakeEvents.class' 'lake-events.eldermaw.scale' || need "the Fishing jar's Eldermaw has no body of its own (not this round's)"
unzip -p "$(J AetherionFishing)" config.yml 2>/dev/null | grep -q '^  layout: skywater-1' || need "the Fishing jar's config.yml is not Skywater's"
for sk in lake_warden lake_smoker; do
  unzip -l "$(J AetherionFishing)" 2>/dev/null | grep -qF "skins/cast/$sk.png" || need "the Fishing jar has no skin $sk"
done
names "$(J AetherionQuests)" 'de/aetherion/quests/listener/Strands.class' 'strand.status.fi3' || need "the Quests jar's Strands has no FI3 (not this round's)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'skywater' || need "the Items jar's Journal has no Fishing Isle book (not this round's)"
names "$(J AetherionItems)" 'de/aetherion/items/economy/FishShopService.class' 'Fischh' || need "the Items jar's fish shop is not German (not this round's)"
unzip -p "$(J AetherionItems)" minimaps.json 2>/dev/null | grep -q '"fish_top"' || need "the Items jar's minimaps.json has no fish_top sheet"
names "$(J AetherionCore)" 'de/aetherion/core/api/FishAccess.class' 'fishIsleSpot' || need "the Core jar's FishAccess has no fishIsleSpot (not this round's)"
# fish/sections.yml must be exactly the merged jar's own sections (the live patch is what the jar itself carries)
unzip -p "$(J AetherionFishing)" config.yml > "$ST/jar-config.yml" 2>/dev/null
python3 - "$ST/jar-config.yml" "$ST/fish/sections.yml" "$ST/fish" <<'PY3' || need "fish/sections.yml is not the Fishing jar's config (built from another tree?)"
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
if bad or len(ours) != 10:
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
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/pack_check.py" "$ST/fish/survey.py" \
  "$ST/fish/apply_config.py" "$ST/fish/hubpads.py" "$FS/graft.py" "$FS/swap.py" || need "a bundle script is broken"
python3 -c 'import json,sys; sys.exit(0 if len(json.load(open(sys.argv[1]))) == 85 else 1)' "$ST/overrides.json" || need "overrides.json does not name 85 rows"
[ "$(python3 -c 'import json,sys; m=json.load(open(sys.argv[1])); print(m.get("isle"), m.get("cut"), len(m["regions"]), m["props"])' "$FS/manifest.json" 2>/dev/null)" = "fishing 46 4 64" ] \
  || need "fish/stage/manifest.json is not the Fishing Isle's (fishing, cut 46, 4 region files, 64 props)"
for f in $(python3 -c 'import json,sys; print(" ".join(json.load(open(sys.argv[1]))["regions"]))' "$FS/manifest.json" 2>/dev/null); do
  [ -s "$FS/region/$f" ] || need "fish/stage/region/$f is missing"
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
# the world: mmo-r's takes the isle. fish/survey.py reads the isle's 506 chunks: when nothing touches the box's four
# edges and nothing but the old isle is big in it, the whole box goes (cut at the world's bottom, as in round
# farmisle); else one flat cut over the mainland, or "NO FIT" and nothing is grafted. It runs again with the server
# stopped right before the graft. Every server that loads Fishing gets the round's config sections; only mmo-r's world
# holds the isle (mmo-c's world is the Exile's).
declare -A GRAFT CFGP CUTY
survey_cut() { # survey_cut <alias> <world> <tag>: runs survey.py into survey-<alias>-<tag>.txt, prints the cut or nothing
  local f="$ST/survey-$1-$3.txt"
  python3 -I "$ST/fish/survey.py" "$2" "$FS" > "$f" 2>&1
  grep -E '^CUT: FIT y -?[0-9]+ ' "$f" | tail -1 | grep -oE 'y -?[0-9]+' | head -1 | cut -c3-
}
survey_lines() { # the survey's summary lines (no per-height rows, no maps)
  grep -E '^survey: [0-9]+ (of|runs)|^survey: blocks on the box|^survey: pieces by size|^survey: ground highest|^survey: new isle|^survey: commonest|^CUT:' "$1" | san | cut -c1-240
}
HUBD=0
for a in $ORDER; do
  GRAFT[$a]=0; CFGP[$a]=0
  if [[ " ${PLS[$a]:-} " != *" AetherionFishing "* ]]; then
    [ "$a" = mmor ] && need "mmor loads no AetherionFishing"
    continue
  fi
  d=$(dir_of "$a"); CFG="$d/plugins/AetherionFishing/config.yml"
  W="$d/$(world_name "$d")"
  CFGP[$a]=1
  if [ "$a" = mmor ]; then
    if [ ! -f "$W/level.dat" ]; then
      need "mmor: no level.dat in its world folder"
    elif [ -e "$W/.fishisle-grafted" ]; then
      echo "  mmor: world grafted in an earlier run of this round (.fishisle-grafted) - no graft again"
    else
      c=$(survey_cut mmor "$W" dry)
      survey_lines "$ST/survey-mmor-dry.txt" | sed "s/^/  mmor /"
      if [ -n "$c" ]; then
        # the graft's own dry run on the live files (reads only): every chunk must be safe to graft
        python3 -I "$FS/graft.py" --world "$W" --stage "$FS" --backup "$ST/graft-dry-backup" --cut "$c" > "$ST/graft-dry-mmor.txt" 2>&1
        grep -E '^region/|^decor.json' "$ST/graft-dry-mmor.txt" | san | cut -c1-200 | sed 's/^/  mmor graft (dry): /'
        if grep -q '^dry run: nothing was changed' "$ST/graft-dry-mmor.txt"; then
          GRAFT[$a]=1; CUTY[$a]=$c
          echo "  mmor: the graft cuts at y $c (the survey runs again with the server stopped)"
        else
          need "mmor: the graft's dry run refuses: $(tail -1 "$ST/graft-dry-mmor.txt" | san | cut -c1-200)"
        fi
      else
        need "mmor: no cut keeps the mainland and takes the old isle - nothing is grafted (all of it: survey-mmor-dry.txt)"
      fi
    fi
    HUB="$d/plugins/AetherionHub/config.yml"
    if [ -f "$HUB" ]; then
      python3 "$ST/fish/hubpads.py" "$HUB" --dry > "$ST/hub-mmor.txt" 2>&1 && HUBD=1 \
        || need "mmor: hubpads.py --dry failed: $(grep -m1 '!!' "$ST/hub-mmor.txt" | san | cut -c1-200)"
      grep -vE '^FISHPAD|^FARMPAD' "$ST/hub-mmor.txt" | san | cut -c1-220 | sed 's/^/  mmor hub (dry): /'
    else
      need "mmor: no live AetherionHub/config.yml (the pads live there)"
    fi
  elif [ "$a" = mmoc ]; then
    echo "  note mmoc: its world ($(world_name "$d")) never held the Fishing Isle - jars and config only"
  fi
  if [ -f "$CFG" ]; then
    python3 "$ST/fish/apply_config.py" "$CFG" "$ST/fish/sections.yml" --dry > "$ST/cfg-$a.txt" 2>&1 \
      || need "$a: apply_config.py --dry failed: $(tail -1 "$ST/cfg-$a.txt")"
    echo "  $a config (dry): $(tr '\n' ',' < "$ST/cfg-$a.txt" | sed 's/,$//')"
  else
    echo "  note $a: no live AetherionFishing/config.yml yet (the jar writes its own on the first start)"; CFGP[$a]=0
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
  grep -aE "Lullbreaker: |Fishing Isle|WorldDecor: [0-9]+ props in 'world'" "$B" | sed -E 's/^\[[0-9:]+ [A-Z]+\]: //' \
    | san | cut -c1-200 | head -10 | sed "s/^/  proof $a: /"
  if [[ " ${PLS[$a]} " == *" AetherionItems "* ]]; then
    grep -aq "Lullbreaker: on, 6 chambers" "$B" || echo "!! $a: no 'Lullbreaker: on, 6 chambers' line in this start"
  fi
  if [ "$a" = mmor ]; then
    grep -aq "Fishing Isle gates: 13 waters with a level, 11 gates" "$B" \
      || echo "!! $a: no 'Fishing Isle gates: 13 waters with a level, 11 gates' line in this start"
    grep -aq "Fishing Isle: 13 waters, 24 shoal spots, 6 NPCs placed" "$B" \
      || echo "!! $a: no 'Fishing Isle: 13 waters, 24 shoal spots, 6 NPCs placed' line in this start"
  fi
  grep -aq "Inventory veil on" "$B" && echo "  proof $a: Inventory veil on" || echo "  note $a: no 'Inventory veil on' line (no ProtocolLib there?)"
  grep -aq "Page motion on" "$B" && echo "  proof $a: Page motion on" || echo "  note $a: no 'Page motion on' line (no ProtocolLib there?)"
  rm -f "$B"
}
# world_in <alias>: the isle into the world (graft.py --apply), the round's sections into the Fishing config, on mmo-r
# the Hub's fishing pads. Returns 1 when the graft did not apply (graft.py writes nothing unless every chunk grafts).
world_in() {
  local a=$1 d W CFG HUB rc
  d=$(dir_of "$a"); W="$d/$(world_name "$d")"; CFG="$d/plugins/AetherionFishing/config.yml"; HUB="$d/plugins/AetherionHub/config.yml"
  if [ "${GRAFT[$a]:-0}" = 1 ]; then
    echo "  graft: survey again, server stopped $(date +%T)"
    c=$(survey_cut "$a" "$W" stopped)
    survey_lines "$ST/survey-$a-stopped.txt" | sed 's/^/    /'
    [ -n "$c" ] || { echo "!! $a: with the server stopped the survey finds no cut - nothing grafted"; return 1; }
    echo "  graft: the Fishing Isle into $a's world, cut y $c $(date +%T)"
    python3 -I "$FS/graft.py" --world "$W" --stage "$FS" --backup "$BK/graft-$a" --cut "$c" --apply > "$BK/graft-$a.log" 2>&1
    rc=$?
    san < "$BK/graft-$a.log" | cut -c1-200 | tail -n 14 | sed 's/^/    /'
    if [ "$rc" != 0 ] || ! grep -q '^APPLIED:' "$BK/graft-$a.log"; then
      echo "!! $a: the graft did not apply (exit $rc)"; return 1
    fi
    touch "$W/.fishisle-grafted" && chown --reference="$W/level.dat" "$W/.fishisle-grafted"
    echo "  graft: done $(date +%T)"
  fi
  if [ "${CFGP[$a]:-0}" = 1 ]; then
    [ -e "$BK/$a-fishing-config.yml" ] || cp -p "$CFG" "$BK/$a-fishing-config.yml"
    python3 "$ST/fish/apply_config.py" "$CFG" "$ST/fish/sections.yml" 2>&1 | sed "s/^/  config $a: /"
    chown --reference="$BK/$a-fishing-config.yml" "$CFG"; chmod --reference="$BK/$a-fishing-config.yml" "$CFG"
  fi
  if [ "$a" = mmor ] && [ "$HUBD" = 1 ]; then
    [ -e "$BK/$a-hub-config.yml" ] || cp -p "$HUB" "$BK/$a-hub-config.yml"
    python3 "$ST/fish/hubpads.py" "$HUB" > "$BK/hub-$a.log" 2>&1 || echo "!! $a: hubpads.py failed - the Hub config stays as it was"
    grep -vE '^FISHPAD|^FARMPAD' "$BK/hub-$a.log" | san | cut -c1-220 | sed "s/^/  hub $a: /"
    chown --reference="$BK/$a-hub-config.yml" "$HUB"; chmod --reference="$BK/$a-hub-config.yml" "$HUB"
  fi
  return 0
}
# slime <alias> <x1 y1 z1 x2 y2 z2>: "<slime> <all> <air over>" for a pad's box, read over rcon (chunks force-loaded
# for the reading)
slime() {
  local a=$1 x y z n=0 t=0 up=0 r was
  # a chunk someone force-loaded before stays force-loaded afterwards
  was=$(rcon "$a" "forceload query $2 $4" | grep -ci "is marked")
  rcon "$a" "forceload add $2 $4 $5 $7" > /dev/null
  sleep 3
  for x in $(seq "$2" "$5"); do for z in $(seq "$4" "$7"); do
    for y in $(seq "$3" "$6"); do
      t=$((t + 1))
      r=$(rcon "$a" "execute if block $x $y $z minecraft:slime_block")
      echo "$r" | grep -qi "passed" && n=$((n + 1))
    done
    r=$(rcon "$a" "execute if block $x $(( $6 + 1 )) $z minecraft:air")
    echo "$r" | grep -qi "passed" && up=$((up + 1))
  done; done
  [ "$was" = 0 ] && rcon "$a" "forceload remove $2 $4 $5 $7" > /dev/null
  echo "$n $t $up"
}
# pads_on <alias>: the isle's return pad must be slime (the graft baked it in); the Farming Isle's return pad gets its
# slime back where the live config has its box and nothing stands over it
pads_on() {
  local a=$1 fp fa n t up cols was
  echo "=== the return pads on $a $(date +%T)"
  fp=$(grep -m1 '^FISHPAD ' "$BK/hub-$a.log" 2>/dev/null | cut -d' ' -f2-)
  fa=$(grep -m1 '^FARMPAD ' "$BK/hub-$a.log" 2>/dev/null | cut -d' ' -f2-)
  if [ -n "$fp" ]; then
    read -r n t up <<< "$(slime "$a" $fp)"
    if [ "$n" = "$t" ] && [ "$t" -gt 0 ]; then echo "  fishing_to_origin: $n of $t blocks slime - ok"
    else echo "!! $a: fishing_to_origin's box holds $n slime of $t blocks (the graft should have baked them in)"; fi
  else
    echo "!! $a: no FISHPAD line from hubpads.py - the isle's return pad not checked"
  fi
  if [ -n "$fa" ] && [ "$fa" != none ]; then
    set -- $fa
    cols=$(( ($4 - $1 + 1) * ($6 - $3 + 1) ))
    read -r n t up <<< "$(slime "$a" "$@")"
    if [ "$n" = "$t" ]; then
      echo "  farming_to_origin: $n of $t blocks slime already - left alone"
    elif [ "$up" = "$cols" ] && [ "$t" -le 64 ]; then
      was=$(rcon "$a" "forceload query $1 $3" | grep -ci "is marked")
      rcon "$a" "forceload add $1 $3 $4 $6" > /dev/null
      sleep 3
      echo "  farming_to_origin: $n of $t blocks slime, air over all $cols columns - slime back: $(rcon "$a" "fill $1 $2 $3 $4 $5 $6 minecraft:slime_block" | head -1 | cut -c1-80)"
      [ "$was" = 0 ] && rcon "$a" "forceload remove $1 $3 $4 $6" > /dev/null
      read -r n t up <<< "$(slime "$a" "$@")"
      echo "  farming_to_origin: now $n of $t blocks slime"
    else
      echo "  note: farming_to_origin's box ($fa) holds $n slime of $t, air over $up of $cols columns - not filled (read by hand)"
    fi
  else
    echo "  note: no farming_to_origin in mmo-r's Hub config - nothing to fix"
  fi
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
    RESULT[$a]=OK; [ "${GRAFT[$a]:-0}" = 1 ] && RESULT[$a]="OK (isle grafted)"; echo "$a OK $(date +%T)"
    [ "$a" = mmor ] && pads_on "$a"
    return 0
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
# the pads to and from the isles measure their arcs once the worlds stand (Hub IslandLaunchPads): their lines on mmo-r
if [ -n "${RESULT[mmor]:-}" ] && [[ "${RESULT[mmor]}" == OK* ]]; then
  L="$(dir_of mmor)/logs/latest.log"
  echo "=== the fishing and farm pads on mmor (arcs against the new isles)"
  grep -aiE "pad [a-z_]*(fish|farm)[a-z_]*|Return slime pad|no arc clears|Island launch pads loaded" "$L" 2>/dev/null \
    | sed -E 's/^\[[0-9:]+ [A-Z]+\]: //' | san | cut -c1-200 | tail -n 14 | sed 's/^/  /'
fi
echo "=== summary $(date +%T)"
echo "  pack: $PACK_RESULT"
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
