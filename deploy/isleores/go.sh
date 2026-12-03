#!/bin/bash
# Mining Isle ore rework (2026-12-03, Robb): on mmo-r's main world the isle's ore veins are thinned ~15 % and layered by
# depth (surface coal/copper, galleries iron, deep works redstone/gold/lapis, undercroft gold/lapis + rare emerald);
# no diamond, no netherite in the rock. Only ore blocks (and diamond/netherite blocks in the rock) change; every other
# block stays byte for byte (isle_ores.py checks this after writing). The four region files are backed up first.
#   bash go.sh --dry   read-only: preflight + the plan on the live files (nothing stopped, nothing written)
#   bash go.sh         mmo-r waits to be empty (2 min; else 6 more, then ae-stop's countdown), stops, backup, rework,
#                      check, start. A failed rework puts the backup back before the start.
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
FIRST_WAIT_MINUTES=2
LAST_WAIT_MINUTES=6
fail=0
echo "isle ores $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || { echo "!! bundle files damaged (SHA256SUMS)"; fail=1; }
D=$(dir_of $A)
[ -n "$D" ] && [ -d "$D/plugins" ] || { echo "!! mmor server dir not resolved"; exit 1; }
W=$(world_of "$D")
RD="$D/$W/region"
echo "world: $W"
[ "$W" = world ] || { echo "!! level-name is '$W', expected world"; fail=1; }
for r in $REGIONS; do [ -f "$RD/$r" ] || { echo "!! $r missing"; fail=1; }; done
n=$(java_all "$D" | grep -c .)
[ "$n" = 1 ] || { echo "!! mmor: $n java processes (expected 1)"; fail=1; }
[ -e "$D/$W/$MARK" ] && { echo "!! this rework already ran ($(cat "$D/$W/$MARK")) - a second run would thin again"; fail=1; }
need=$(du -cb $(for r in $REGIONS; do echo "$RD/$r"; done) 2>/dev/null | tail -1 | cut -f1)
free=$(df -B1 --output=avail "$D" | tail -1)
[ "${free:-0}" -gt $(( ${need:-0} * 4 )) ] || { echo "!! not enough free disk ($free, need $(( ${need:-0} * 4 )))"; fail=1; }
command -v python3 >/dev/null || { echo "!! no python3"; fail=1; }
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.sh|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T) | $(players $A)"
for r in $REGIONS; do echo "  $r $(du -h "$RD/$r" | cut -f1) $(short "$RD/$r")"; done

if [ "$MODE" = --dry ]; then
  echo "=== plan on the live files (they may lag the running server a little)"
  nice -n 10 python3 "$ST/isle_ores.py" "$D/$W" --report "$ST/dry.txt" || { echo "!! plan failed"; exit 1; }
  echo "dry run, nothing touched"
  exit 0
fi

if wait_empty $A $FIRST_WAIT_MINUTES; then why="empty for a minute"
elif wait_empty $A $LAST_WAIT_MINUTES; then why="empty for a minute"
else why="players online, ae-stop's countdown"; fi
echo "=== mmor stop $(date +%T) ($why)"
stop_server $A "$D" || { echo "!! mmor java still running after the stop - nothing touched"; echo "ALL DONE $(date +%T)"; exit 1; }
mkdir -p "$BK/region"
for r in $REGIONS; do
  cp -p "$RD/$r" "$BK/region/$r" && cmp -s "$RD/$r" "$BK/region/$r" || { echo "!! backup of $r failed - nothing touched"; fail=1; }
done
if [ "$fail" = 0 ]; then
  echo "backup ok: backups/$NAME/region"
  python3 "$ST/isle_ores.py" "$D/$W" --apply --backup "$BK/py" --report "$ST/apply.txt"
  rc=$?
  if [ "$rc" = 0 ]; then
    echo "$NAME $(date '+%F %T')" > "$D/$W/$MARK"
    RESULT="ores reworked"
  else
    echo "!! rework failed (rc $rc) - the backup goes back"
    for r in $REGIONS; do cp -p "$BK/region/$r" "$RD/$r"; done
    RESULT="NOT CHANGED (rework failed, backup restored)"
  fi
else
  RESULT="NOT CHANGED (backup failed)"
fi
s=$(snap "$D")
echo "=== mmor start $(date +%T)"
start_server $A "$D" || echo "!! no java for mmor after the start"
boot_check "$D" $s
[ "$BOOT_OK" = 1 ] && echo "mmor up $(date +%T)" || echo "!! mmor did not come up right - rollback.sh puts the old region files back"
echo "=== summary: $RESULT, boot $([ "$BOOT_OK" = 1 ] && echo OK || echo 'NOT OK')"
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
