#!/bin/bash
# Round veilfix (2026-12-11, PR 401 + 402, main 15e6da20): AetherionCore with the InventoryVeil fix (shallow clones; a
# deep clone of the open packet broke its MenuType and kicked the player when a skill page changed in place) and
# AetherionItems (the Lullbreaker on the dev menu's ranged shelf). Every server loads Core, so every server restarts:
# at once, players or not, after one chat line. No pack. A server that does not come
# up right gets its old jar back on its own and the run stops. Backups: backups/<name>.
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
has_class() { unzip -l "$1" 2>/dev/null | grep -qF "$2"; }
need() { echo "!! $1"; fail=1; }
CJ=$(new_jar AetherionCore)
has_class "$CJ" 'de/aetherion/core/api/FlightLease.class' || need "the Core jar is older than PR 399"
has_class "$CJ" 'de/aetherion/core/exile/ExileGateLook.class' || need "the Core jar is older than PR 387"
python3 - "$CJ" <<'PY2' || need "the Core jar's InventoryVeil still deep-clones packets (not PR 401)"
import sys, zipfile
z = zipfile.ZipFile(sys.argv[1])
blob = b"".join(z.read(n) for n in z.namelist() if n.startswith("de/aetherion/core/api/InventoryVeil") and n.endswith(".class"))
sys.exit(0 if b"shallowClone" in blob and b"deepClone" not in blob else 1)
PY2
IJ=$(new_jar AetherionItems)
has_class "$IJ" 'de/aetherion/items/gun/GunService.class' || need "the Items jar has no GunService (older than PR 400)"
has_class "$IJ" 'de/aetherion/items/skill/tree/TreeNode.class' || need "the Items jar has no TreeNode (older than PR 399)"
unzip -p "$IJ" 'de/aetherion/items/menu/dev/DevHubs.class' 2>/dev/null | grep -aqF 'Every bow, and the Lullbreaker.' || need "the Items jar's dev menu has no Lullbreaker shelf (not PR 402)"
PACK_TODO=0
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

PACK_RESULT="not part of this round"

# ------------------------------------------------------------------ 2. the backends
declare -A RESULT ERRS
proof() {
  local a=$1 d=$2 B
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  grep -aq "Inventory veil on" "$B" && echo "  proof $a: Inventory veil on" || echo "  note $a: no 'Inventory veil on' line (no ProtocolLib there?)"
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
for a in $ORDER; do [ -n "${PLS[$a]}" ] && notice "$a"; done

for a in $ORDER; do
  [ "$stopped" = 1 ] && { RESULT[$a]="not touched (the run stopped earlier)"; continue; }
  if [ -z "${PLS[$a]}" ]; then RESULT[$a]="not part of this round"; continue; fi
  if [ "${TODO[$a]}" != 1 ]; then RESULT[$a]="already this round's"; echo "=== $a: already this round's"; continue; fi
  notice "$a"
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
