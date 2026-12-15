#!/bin/bash
# Round curvestash goes live (2026-12-15, PRs 460 Borderlands monsters, 461 Stash, 462 combat curve, Robb's typed
# go): JARS ONLY.
#   jars:  every plugin jar of the reactor built from one main (the three PRs on top of round smoothbody's main). Each
#          server gets exactly those it already loads. Before anything is touched: every live jar must still be one
#          that a recent round deployed (PREVS in lib.sh: nothing changed by hand since) and, held against its new one,
#          may miss nothing at all.
#   files: none. The pack, the configs, the worlds and the proxy stay as they are.
# One clickable chat line on every server first, then each backend restarts at once, players or not (Robb
# 2026-12-11): mmo-r first, the hub last; the proxy keeps running. A backend that does not come up right gets its old
# jars back on its own and the backends after it are left as they are. Backups: backups/<name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
N_EXPECTED=20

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
# the jars must be this main's (PRs 460, 461 and 462 are in) and hold what is live since the rounds before
has_class() { unzip -l "$1" 2>/dev/null | grep -qF " $2"; }
names() { unzip -p "$1" "$2" 2>/dev/null | grep -aqF "$3"; }
J() { new_jar "$1"; }
# live since earlier rounds: must still be in (or still be out)
has_class "$(J AetherionMining)" 'de/aetherion/mining/MinesPassThrough.class' || need "the Mining jar has no MinesPassThrough (older than PR 436)"
has_class "$(J AetherionMining)" 'de/aetherion/mining/titan/TitanWorld.class' && need "the Mining jar still has TitanWorld (older than PR 436)"
has_class "$(J AetherionCore)" 'de/aetherion/core/world/PropSpin.class' || need "the Core jar has no PropSpin (older than PR 419)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/ClientHotspots.class' || need "the Core jar has no ClientHotspots (older than PR 427)"
[ "$(unzip -l "$(J AetherionCore)" font/advances-1.21.1.bin 2>/dev/null | awk '$4=="font/advances-1.21.1.bin"{print $1}')" = 65536 ] \
  || need "the Core jar's font/advances-1.21.1.bin is not 65,536 bytes (deploy clone checked out before PR 425? delete it, git checkout it, build again)"
has_class "$(J BossEngine)" 'de/aetherion/bossengine/loot/BossAccountXp.class' || need "the BossEngine jar has no BossAccountXp (older than PR 437)"
names "$(J AetherionQuests)" 'lang/de.yml' 'Crypt-Phiole' && need "the Quests jar still says Crypt-Phiole (older than PR 437)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/ParticleDiet.class' || need "the Core jar has no ParticleDiet (older than PR 441)"
has_class "$(J BossEngine)" 'de/aetherion/bossengine/hush/HushModule.class' && need "the BossEngine jar still has The Hush (older than PR 448)"
unzip -l "$(J BossEngine)" 2>/dev/null | grep -qE ' hush\.yml$' && need "the BossEngine jar still carries hush.yml (stale target/ - build with mvn clean install)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/TestBotView.class' && need "the Core jar still has the test bot API (older than PR 449)"
has_class "$(J SamuraiBoss)" 'net/aetherion/samuraiboss/render/fx/Telegraph$Shape.class' && need "the SamuraiBoss jar still has Telegraph\$Shape (older than PR 428)"
# PR 451 (round mbv2): Morningbell v2 (new order, arrows on a net of ways), quiet levels on the island
has_class "$(J AetherionTutorial)" 'de/aetherion/tutorial/isle/Way.class' || need "the Tutorial jar has no Way (older than PR 451)"
unzip -l "$(J AetherionTutorial)" 2>/dev/null | grep -qE ' isle/links\.json$' || need "the Tutorial jar has no isle/links.json (older than PR 451)"
names "$(J AetherionTutorial)" 'de/aetherion/tutorial/isle/Director.class' 'order-v2' || need "the Tutorial jar's Director has no order-v2 flag (older than PR 451)"
names "$(J AetherionTutorial)" 'de/aetherion/tutorial/isle/Step.class' 'DRILL_DASH' && need "the Tutorial jar still has the dash drill (older than PR 451)"
names "$(J AetherionItems)" 'de/aetherion/items/skill/SkillService.class' 'hushed' || need "the Items jar's SkillService cannot keep levels quiet (older than PR 451)"
# PR 453 (the sound round): the recorded sounds are hooked in
names "$(J AetherMobs)" 'de/aetherion/aethermobs/listener/PetCatchListener.class' 'pet.catch_success' || need "the AetherMobs jar plays no own catch sound (older than PR 453)"
# PR 454 (round mbfix): no dodge with a felling axe, popups never cut, whole sentences on the plate, pet sent out by hand
names "$(J AetherionItems)" 'de/aetherion/items/combat/system/CombatSystem.class' 'gatheringTool' || need "the Items jar still lets a felling axe dodge (older than PR 454)"
names "$(J AetherionCore)" 'de/aetherion/core/api/HudStage.class' 'scrollPaged' || need "the Core jar's scroll still cuts its text (older than PR 454)"
names "$(J AetherionCore)" 'de/aetherion/core/api/Spoken.class' 'pieces' || need "the Core jar's plate still cuts lines after 84 characters (older than PR 454)"
names "$(J AetherionQuests)" 'de/aetherion/quests/talk/HudCards.class' 'scrollPaged' || need "the Quests jar's cards do not turn scroll pages (older than PR 454)"
names "$(J AetherionTutorial)" 'de/aetherion/tutorial/isle/Step.class' 'EQUIP_PET' || need "the Tutorial jar has no send-out step at Wren (older than PR 454)"
names "$(J AetherMobs)" 'de/aetherion/aethermobs/listener/PetCatchListener.class' 'sendOutFirst' && need "the AetherMobs jar still sends the first pet out by itself (older than PR 454)"
# PR 455 (round smoothbody): a body faces by its parts' own yaw
names "$(J BossEngine)" 'de/aetherion/bossengine/body/BossBody.class' 'shownHeading' || need "the BossEngine jar's bodies still turn inside the matrix (older than PR 455)"
# PR 460 (this round): Borderlands monsters near a player or hunting one are never tidied away
names "$(J AetherionItems)" 'de/aetherion/items/world/MobZoneService.class' 'inSight' || need "the Items jar still tidies monsters away in front of players (older than PR 460)"
# PR 461 (this round): the Stash replaces the sacks
has_class "$(J AetherionItems)" 'de/aetherion/items/stash/StashService.class' || need "the Items jar has no StashService (older than PR 461)"
unzip -l "$(J AetherionItems)" 2>/dev/null | grep -qE ' stash\.yml$' || need "the Items jar has no stash.yml (older than PR 461)"
has_class "$(J AetherionItems)" 'de/aetherion/items/storage/SkillSack.class' && need "the Items jar still has the skill sacks (older than PR 461)"
has_class "$(J AetherionItems)" 'de/aetherion/items/listener/SackListener.class' && need "the Items jar still has SackListener (older than PR 461)"
names "$(J AetherionCore)" 'de/aetherion/core/api/Stash$Backend.class' '(Lorg/bukkit/entity/Player;Ljava/lang/String;I)I' || need "the Core jar's Stash cannot take resources (older than PR 461)"
has_class "$(J AetherionQuests)" 'de/aetherion/quests/listener/StashDesk.class' || need "the Quests jar has no StashDesk (older than PR 461)"
# PR 462 (this round): one combat curve for gear, boosters and bosses
has_class "$(J AetherionItems)" 'de/aetherion/items/item/CombatCurve.class' || need "the Items jar has no CombatCurve (older than PR 462)"
has_class "$(J BossEngine)" 'de/aetherion/bossengine/combat/BossCurve.class' || need "the BossEngine jar has no BossCurve (older than PR 462)"
names "$(J AetherionTutorial)" 'de/aetherion/tutorial/isle/BoosterGift.class' 'de/aetherion/items/model/BoosterApplier' || need "the Tutorial jar's booster shelf does not ask the anvil's rule (older than PR 462)"
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/surface.py" || need "a bundle script is broken"
[ "$(grep -c . "$ST/expected_missing.txt")" = "$N_EXPECTED" ] || need "expected_missing.txt does not name $N_EXPECTED lines"
[ -n "$(prev_sums)" ] || need "no jars.sha256 of the rounds $PREVS found (staging/<round> or backups/<round>) - cannot tell what is live"
[ -e "$BK/go.started" ] && [ "$MODE" != --dry ] && need "$BK/go.started exists (the round ran before?)"
# every backend: running, each of the round's jars it loads exactly once and still a recent round's, no other plugin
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
      prev_round "$pl" "$(full "$d/plugins/$js")" > /dev/null \
        || need "$a $pl live $s is not a jar any recent round deployed ($PREVS) - changed by hand? look first"
    fi
    k="$pl.$s"
    if [ -z "${SURF[$k]:-}" ]; then
      SURF[$k]=1
      out=$(python3 "$ST/surface.py" "$d/plugins/$js" "$(new_jar "$pl")" "$ST/expected_missing.txt" 2>&1)
      first=$(echo "$out" | head -1)
      echo "  surface $pl live $s: $first" >> "$SURF_TXT"
      echo "$out" | grep '^!!' | sed "s/^!! /!! $pl live $s: /" >> "$SURF_TXT"
      if [ "$s" != "${NEW[$pl]:-}" ]; then
        # this round removes only the old sack classes from Items (expected_missing.txt, PR 461); every other jar
        # may miss nothing but numbered inner classes (Outer$1), which javac numbers anew when the outer changes
        if [ "$pl" = AetherionItems ]; then
          want="MISSING <n> = $N_EXPECTED expected + 0 removed earlier in main + <n> anonymous;"
          re="^MISSING [0-9]+ = $N_EXPECTED expected \+ 0 removed earlier in main \+ [0-9]+ anonymous;"
        else
          want="MISSING <n> = 0 expected + 0 removed earlier in main + <n> anonymous;"
          re="^MISSING [0-9]+ = 0 expected \+ 0 removed earlier in main \+ [0-9]+ anonymous;"
        fi
        [[ "$first" =~ $re ]] || echo "!! $pl live $s: expected \"$want\"" >> "$SURF_TXT"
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
# proof <alias> <dir> <inode> <lines>: what this start itself says about the round (only printed, never a rollback):
# Items' Stash line (and, on its first start, the old sack data it deleted), BossEngine's curve and damage lines
# (a NOTE when an override in the live config.yml keeps a boss off the new numbers)
proof() {
  local a=$1 d=$2 B pl
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  for pl in $(plugins_of "$a"); do
    case "$pl" in
      AetherionItems)
        grep -E 'Stash on: |Stash: the old sack data is gone' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | head -3 | sed 's/^/  proof: /'
        grep -q 'Stash on: ' "$B" || echo "  NOTE $a: no \"Stash on:\" line in this start" ;;
      BossEngine)
        grep -E '\[Proof\] Boss (curve|damage):' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-260 | head -2 | sed 's/^/  proof: /'
        grep -qE '\[Proof\] Boss curve: .*hollow_sun 70000' "$B" \
          || echo "  NOTE $a: the boss curve line does not say hollow_sun 70000 (curve.health override in config.yml?)"
        grep -qE '\[Proof\] Boss damage: .*hollow_sun 350' "$B" \
          || echo "  NOTE $a: the boss damage line does not say hollow_sun 350 (damage.reference-health override in config.yml?)" ;;
    esac
  done
  rm -f "$B"
}
# deploy_one <alias>: stop, jars, start, check; back to the old jars when the start is not right
deploy_one() {
  local a=$1 d p pl live s
  d=$(dir_of "$a"); p="$d/plugins"
  clear_of_midnight "$a"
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
