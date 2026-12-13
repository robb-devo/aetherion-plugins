#!/bin/bash
# Round lullmove goes live (2026-12-13, PR 440 + PR 442: the Lullveins move to mmo-m; Robb's typed go needed).
#   jars:  every plugin jar of the reactor built from one main (PR 440 + PR 437). Each server gets exactly those it
#          already loads. Before anything is touched: every live jar must still be one that round playtestfix1 or
#          jawout deployed (nothing changed since) and, held against its new one, may miss nothing at all.
#   files: on mmo-m only, while it is down: WorldGuard's worlds/lullveins from mmo-r when mmo-m has none, spigot.yml's
#          entity-tracking-range display like mmo-r's (old file kept in the backup). The pack, the proxy, every
#          lullveins.yml stay as they are (host: auto there already means mmo-m with the new Mining jar).
# One clickable chat line on every server first, then each backend restarts at once, players or not (Robb
# 2026-12-11): mmo-m first (the new host), then mmo-r, the hub last; the proxy keeps running. A backend that does not come up right gets its old
# jars back on its own and the backends after it are left as they are. Backups: backups/<name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
N_EXPECTED=0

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
# the jars must be this main's (PR 436 is in) and hold what is live since the rounds before
has_class() { unzip -l "$1" 2>/dev/null | grep -qF " $2"; }
names() { unzip -p "$1" "$2" 2>/dev/null | grep -aqF "$3"; }
J() { new_jar "$1"; }
has_class "$(J AetherionMining)" 'de/aetherion/mining/MinesPassThrough.class' || need "the Mining jar has no MinesPassThrough (older than PR 436)"
has_class "$(J AetherionMining)" 'de/aetherion/mining/RetiredNpcs.class' || need "the Mining jar has no RetiredNpcs (older than PR 436)"
has_class "$(J AetherionMining)" 'de/aetherion/mining/titan/TitanWorld.class' && need "the Mining jar still has TitanWorld (older than PR 436)"
has_class "$(J AetherionMining)" 'de/aetherion/mining/veins/VeinsWorld.class' && need "the Mining jar still has VeinsWorld (older than PR 436)"
names "$(J AetherionCore)" 'de/aetherion/core/api/MiningAccess.class' 'enterAmethystMine' && need "the Core jar's MiningAccess still has enterAmethystMine (older than PR 436)"
names "$(J AetherionCore)" 'de/aetherion/core/api/ItemFactoryAccess.class' 'addBoneGraft' && need "the Core jar's ItemFactoryAccess still has addBoneGraft (older than PR 436)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/BoosterSocketMenu.class' 'Heartforge' && need "the Items jar's booster menu still names the Heartforge (older than PR 436)"
names "$(J AetherionQuests)" 'lang/de.yml' 'amethyst_mines_guide' && need "the Quests jar still has the Crystal Guide's lines (older than PR 436)"
has_class "$(J AetherionCore)" 'de/aetherion/core/exile/ExileGateCut.class' && need "the Core jar still has ExileGateCut (older than PR 435)"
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
# PR 437 (rides along if round playtestfix1 has not run): boss account XP, one Pufferfish, no isle diamonds, no fall perks, Crypt Spirit, English default
has_class "$(J BossEngine)" 'de/aetherion/bossengine/loot/BossAccountXp.class' || need "the BossEngine jar has no BossAccountXp (older than PR 437)"
names "$(J AetherionItems)" 'de/aetherion/items/progress/PathLadder.class' 'Quarry recipes' || need "the Items jar's path ladder is not PR 437's"
names "$(J AetherionItems)" 'de/aetherion/items/recipe/RecipeRegistry.class' 'registerLadderMixLeanTop' || need "the Items jar has no one-Pufferfish ladder (older than PR 437)"
names "$(J AetherionForaging)" 'de/aetherion/foraging/isle/Woodwright.class' 'The canopy always catches you' && need "the Foraging jar's Wind Step still catches falls (older than PR 437)"
names "$(J AetherionForaging)" 'de/aetherion/foraging/isle/Woodwright.class' 'Half fall damage' && need "the Foraging jar's Wind Step still halves falls (older than PR 437)"
names "$(J AetherionQuests)" 'lang/de.yml' 'Crypt-Phiole' && need "the Quests jar still says Crypt-Phiole (older than PR 437)"
names "$(J AetherionQuests)" 'lang/de.yml' 'Soil Sense' && need "the Quests jar still names Soil Sense (older than PR 437)"
# PR 440 (this round): the lull_* marks travel, the sphere on the mine server, the shaft hands the rider across
has_class "$(J AetherionCore)" 'de/aetherion/core/network/CarriedTags.class' || need "the Core jar has no CarriedTags (older than PR 440)"
names "$(J AetherionCore)" 'de/aetherion/core/network/CharacterStore.class' 'carried-tags' || need "the Core jar's CharacterStore does not carry the marks (older than PR 440)"
names "$(J AetherionMining)" 'de/aetherion/mining/lullveins/Lullveins.class' 'lullveins arrive' || need "the Mining jar's Lullveins do not hand over (older than PR 440)"
names "$(J AetherionMining)" 'de/aetherion/mining/lullveins/LullShaft.class' 'The chain is stuck down there' || need "the Mining jar's shaft does not hand over (older than PR 440)"
names "$(J AetherionMining)" 'lullveins.yml' 'auto = the mine server' || need "the Mining jar's lullveins.yml is older than PR 440"
# PR 442: a partial snapshot never wipes the Lullveins state; the way back up waits until the character is free
names "$(J AetherionCore)" 'de/aetherion/core/network/CarriedTags.class' 'carried-tags-whole' || need "the Core jar's CarriedTags has no whole/partial rule (older than PR 442)"
names "$(J AetherionCore)" 'de/aetherion/core/network/CarriedTags.class' 'aetherioncore:carried_whole' || need "the Core jar's CarriedTags has no whole marker (older than PR 442)"
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/surface.py" "$ST/spigot_display.py" || need "a bundle script is broken"
[ "$(grep -c . "$ST/expected_missing.txt")" = "$N_EXPECTED" ] || need "expected_missing.txt does not name $N_EXPECTED lines"
[ -n "$(prev_sums)" ] || need "round $PREV's jars.sha256 not found (staging/$PREV or backups/$PREV) - cannot tell what is live"
[ -e "$BK/go.started" ] && [ "$MODE" != --dry ] && need "$BK/go.started exists (the round ran before?)"
# every backend: running, each of the round's jars it loads exactly once and still round jawout's, no other plugin
# there leans on them; then the surface check once per live jar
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
    if [ "$s" != "${NEW[$pl]:-}" ]; then
      TODO[$a]=1
      prev_hash "$pl" | grep -qx "$(full "$d/plugins/$js")" \
        || need "$a $pl live $s is not a jar round $PREV deployed - changed since? look first"
    fi
    k="$pl.$s"
    if [ -z "${SURF[$k]:-}" ]; then
      SURF[$k]=1
      out=$(python3 "$ST/surface.py" "$d/plugins/$js" "$(new_jar "$pl")" "$ST/expected_missing.txt" 2>&1)
      first=$(echo "$out" | head -1)
      echo "  surface $pl live $s: $first" >> "$SURF_TXT"
      echo "$out" | grep '^!!' | sed "s/^!! /!! $pl live $s: /" >> "$SURF_TXT"
      if [ "$s" != "${NEW[$pl]:-}" ]; then
        want="MISSING 0 = 0 expected + 0 removed earlier in main + 0 anonymous;"
        [[ "$first" == "$want"* ]] || echo "!! $pl live $s: expected \"$want\"" >> "$SURF_TXT"
      fi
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
# ---- the Lullveins' new home: what mmo-m has and what it will be given (report; a hard gap stops the round)
LV_TXT=$(mktemp)
dm=$(dir_of mmom); dr=$(dir_of mmor)
lv_line() { # lv_line <alias>: the lullveins.yml switches of that server
  local f; f="$(dir_of "$1")/plugins/AetherionMining/lullveins.yml"
  [ -f "$f" ] || { echo "no lullveins.yml"; return; }
  echo "$(grep -E '^(enabled|host|open|world|min-mining-level):' "$f" | tr -d '\r' | tr '\n' ' ')"
}
for a in mmom mmor mmot mmoc; do
  [ -n "$(dir_of "$a")" ] || continue
  l=$(lv_line "$a")
  echo "  lullveins.yml $a: $l" >> "$LV_TXT"
  h=$(echo "$l" | grep -oE 'host: *[^ ]+' | sed -E 's/host: *//; s/[\x27\x22]//g')
  case "${h:-auto}" in auto|"") ;; *) echo "!! $a lullveins.yml says host: $h - the sphere would not go to mmo-m there (look first)" >> "$LV_TXT" ;; esac
done
if [ -n "$dm" ]; then
  fancy=""; for j in "$dm"/plugins/*.jar; do [ "$(plugname "$j")" = FancyNpcs ] && fancy=$(basename "$j"); done
  [ -n "$fancy" ] && echo "  mmom FancyNpcs: $fancy (the Lullveins cast stands there)" >> "$LV_TXT" \
    || echo "!! mmom has no FancyNpcs - Ysolde, Gorm and Kalle could not stand in the Lullveins there" >> "$LV_TXT"
  miss=""; for j in "$dr"/plugins/*.jar; do pn=$(plugname "$j"); [ -n "$pn" ] || continue
    found=0; for k in "$dm"/plugins/*.jar; do [ "$(plugname "$k")" = "$pn" ] && { found=1; break; }; done
    [ "$found" = 0 ] && miss="$miss $pn"; done
  echo "  plugins on mmor but not on mmom (info):${miss:- none}" >> "$LV_TXT"
  for a in mmor mmom; do
    x=$(java_of "$(dir_of "$a")"); xm=$( [ -n "$x" ] && tr '\0' '\n' < /proc/$x/cmdline | grep -E '^-Xm[sx]' | tr '\n' ' ')
    echo "  $a java memory: ${xm:-?}" >> "$LV_TXT"
  done
  for a in mmor mmom; do
    w="$(dir_of "$a")/lullveins"
    echo "  $a world folder lullveins: $( [ -d "$w" ] && echo "$(du -sh "$w" | cut -f1), shape $(cat "$w/lullveins-shape.txt" 2>/dev/null || echo '?')" || echo none)" >> "$LV_TXT"
  done
  for a in mmor mmom; do
    g="$(dir_of "$a")/plugins/WorldGuard/worlds/lullveins"
    echo "  $a WorldGuard worlds/lullveins: $( [ -d "$g" ] && ls "$g" | tr '\n' ' ' || echo none)" >> "$LV_TXT"
    echo "  $a spigot.yml display tracking: $(python3 "$ST/spigot_display.py" get "$(dir_of "$a")/spigot.yml" 2>&1 | head -1)" >> "$LV_TXT"
    grep -lsi 'lullveins' "$(dir_of "$a")/bukkit.yml" "$(dir_of "$a")"/plugins/Multiverse-Core/worlds.yml 2>/dev/null \
      | sed "s#$(dir_of "$a")/##; s#^#  $a names lullveins in: #" >> "$LV_TXT"
  done
  [ -n "$(java_of "$dm")" ] || echo "!! mmom is not running" >> "$LV_TXT"
fi
cat "$LV_TXT"
grep -q '^!!' "$LV_TXT" && fail=1
rm -f "$LV_TXT"
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|brand\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
cat "$SURF_TXT"
rm -f "$SURF_TXT"
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "jars already this round's" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"; date '+%F %T' > "$BK/go.started"

# ------------------------------------------------------------------ 1. one chat line on every server
NOTICED=0
echo "=== chat notice on every server $(date +%T)"
for a in $ORDER; do [ "${TODO[$a]}" = 1 ] && notice "$a"; done
[ "$NOTICED" = 0 ] || sleep 5

# ------------------------------------------------------------------ 2. the backends, one after the other
declare -A RESULT ERRS
# proof <alias> <dir> <inode> <lines>: what this start itself says about the round
proof() {
  local a=$1 d=$2 i
  case "$a" in
    mmom)
      for i in $(seq 1 90); do boot_log "$d" "$3" "$4" | grep -q "Lullveins ready in world" && break; sleep 1; done
      boot_log "$d" "$3" "$4" | grep -E "Lullveins ready in world|Lullveins: the shape|Mine server:|Lullveins is hosted|FancyNpcs missing|Lullveins: the world could not" \
        | sed 's/^\[[0-9:]* //' | san | cut -c1-160 | head -6
      boot_log "$d" "$3" "$4" | grep -q "Lullveins ready in world" \
        || echo "!! mmom: no 'Lullveins ready' within 90 s after Done (the sphere is not up there; host: main in every lullveins.yml + restart puts it back on mmo-r)"
      ;;
    mmor|mmot|mmoc)
      boot_log "$d" "$3" "$4" | grep -E "Lullveins is hosted|Lullveins ready in world" | sed 's/^\[[0-9:]* //' | san | cut -c1-160 | head -2
      ;;
  esac
}
# prep_mmom <dir>: mmo-m is down: WorldGuard's per-world folder and the display tracking range like mmo-r's
prep_mmom() {
  local d=$1 dr g r
  dr=$(dir_of mmor)
  g="$d/plugins/WorldGuard/worlds/lullveins"
  if [ -d "$dr/plugins/WorldGuard/worlds/lullveins" ] && [ ! -e "$g" ]; then
    if mkdir -p "$(dirname "$g")" && cp -rp "$dr/plugins/WorldGuard/worlds/lullveins" "$g"; then
      chown -R --reference="$d/plugins/WorldGuard" "$(dirname "$g")" 2>/dev/null
      echo "  WorldGuard worlds/lullveins copied from mmor ($(ls "$g" | tr '\n' ' '))"
    else
      echo "!! WorldGuard worlds/lullveins could not be copied to mmom (the sphere still comes up; WorldGuard uses its defaults there)"
    fi
  else
    echo "  WorldGuard worlds/lullveins: $( [ -e "$g" ] && echo 'mmom has one, kept' || echo 'mmor has none, nothing to copy')"
  fi
  [ -e "$BK/mmom/spigot.yml" ] || cp -p "$d/spigot.yml" "$BK/mmom/spigot.yml" 2>/dev/null
  r=$(python3 "$ST/spigot_display.py" get "$dr/spigot.yml" 2>/dev/null | head -1)
  if [[ "$r" =~ ^[0-9]+$ ]]; then
    echo "  spigot.yml display tracking: $(python3 "$ST/spigot_display.py" set "$d/spigot.yml" "$r" 2>&1 | head -1)"
  else
    echo "  spigot.yml display tracking: mmor reads '$r' - mmom left as it is"
  fi
}
# deploy_one <alias>: stop, jars, start, check; back to the old jars when the start is not right
deploy_one() {
  local a=$1 d p pl live s
  d=$(dir_of "$a"); p="$d/plugins"
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running after the stop - nothing changed there"; RESULT[$a]="NOT TOUCHED (did not stop)"; return 1; }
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
  [ "$a" = mmom ] && prep_mmom "$d"
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  ERRS[$a]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then
    proof "$a" "$d" $s
    RESULT[$a]=OK
    echo "$a OK $(date +%T)"; return 0
  fi
  echo "!! $a did not come up right - its old jars go back"
  stop_server "$a" "$d" || echo "!! $a java still running"
  restore_server "$a" "$d"
  [ -f "$BK/$a/spigot.yml" ] && cp -p "$BK/$a/spigot.yml" "$d/spigot.yml" && echo "  $a/spigot.yml back"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jars run)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}

jars_on=1
for a in $ORDER; do
  if [ "${TODO[$a]}" != 1 ]; then echo "=== $a: jars already this round's"; RESULT[$a]="jars already this round's"; continue; fi
  if [ "$jars_on" = 0 ]; then echo "=== $a: left as it was (a backend before it did not come up right)"; RESULT[$a]="NOT TOUCHED (old jars, still running)"; continue; fi
  deploy_one "$a" || jars_on=0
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
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
