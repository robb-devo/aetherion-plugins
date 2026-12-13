#!/bin/bash
# Round bookmarksilent goes live (2026-12-13): the Journal's bookmarks carry no tooltip any more (PR 426); their names
# stand on the left since PR 421 (live since round tool3d).
#   jar:   AetherionItems on the servers that already load it (the six MMO backends), under its live name. The hub
#          loads no Items and is left alone. No pack, no Core, no world patch, no config.
# One clickable chat line on every server first, then each server restarts at once, players or not (Robb
# 2026-12-11). mmo-r first. A server that does not come up right gets its old jar back on its own and the run stops
# (rollback.sh does the same by hand). Backups: backups/<name>.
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
has_text() { unzip -p "$1" '*.class' 2>/dev/null | grep -aqF "$2"; }
# the jar must carry what is live since the rounds before (PR 399-424), else it came from an older tree
has_class "$(J AetherionItems)" 'de/aetherion/items/gun/GunService.class' || need "the Items jar has no GunService (older than PR 400)"
names "$(J AetherionItems)" 'de/aetherion/items/gun/GunState.class' 'triggerBlocked' || need "the Items jar has no Lullbreaker trigger fix (older than PR 403)"
has_class "$(J AetherionItems)" 'de/aetherion/items/skill/tree/TreeNode.class' || need "the Items jar has no skill trees (older than PR 399)"
has_text "$(J AetherionItems)" 'What you carry' || need "the Items jar is not the UI pass's (PR 411)"
has_class "$(J AetherionItems)" 'de/aetherion/items/hud/ScreenArt$ScrollLines.class' || need "the Items jar has no ScrollLines (older than PR 412)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'brightwater' || need "the Items jar's Journal has no Farming Isle book (older than PR 413)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'skywater' || need "the Items jar's Journal has no Fishing Isle book (older than PR 416)"
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'Ljava/util/Map;Ljava/util/Map;II' || need "the Items jar's Journal hands over no bookmark names (older than PR 421)"
names "$(J AetherionItems)" 'de/aetherion/items/hud/HudPen.class' 'PLATE_ADVANCE' || need "the Items jar's status tile does not reach into the corner (older than PR 424)"
# this round (PR 426): the bookmarks' tooltip text is gone from the Journal
names "$(J AetherionItems)" 'de/aetherion/items/menu/JournalMenu.class' 'The next chapter to open.' && need "the Items jar's bookmarks still carry their tooltip (not this round's, PR 426)"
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
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  [ -n "${PLS[$a]}" ] || { echo "  $a: loads none of this round's plugins - left alone"; continue; }
  echo "  $a:$line | $( [ "${TODO[$a]}" = 1 ] && echo todo || echo "already this round's" ) | $(players "$a")"
done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"

# ------------------------------------------------------------------ the backends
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
echo "=== chat notice on every server $(date +%T)"
for a in $ORDER; do [ -n "${PLS[$a]}" ] && [ "${TODO[$a]}" = 1 ] && notice "$a"; done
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
for a in $ORDER; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
