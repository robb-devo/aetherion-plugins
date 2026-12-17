#!/bin/bash
# Undo round hubmap by hand (go.sh undoes the hub when it does not come up right on its own). Only on Robb's word.
#   bash rollback.sh --server hub       the hub's old jars (as before the round), all together; one restart
#   bash rollback.sh --pack             the served pack from before (only while the served zip is still this round's)
#   bash rollback.sh --all              the hub, then the pack
# Old Pit with the new pack is fine (it never draws the map's glyphs); the new Pit with the old pack draws empty
# boxes where the map should be: take the pack back only with the hub (--all) or after it. A restart happens at once,
# players or not, after one line in the chat (Robb 2026-12-11).
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
NOTICED=0
back_server() { # back_server <alias>
  local a=$1 d s jars
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$BK/$a" ] || { echo "!! $a: no server dir or no backup $BK/$a"; return 1; }
  jars=("$BK/$a"/*.jar)
  if [ "${#jars[@]}" = 0 ]; then
    echo "$a: no jar in the backup (the round changed nothing there)"; return 0
  fi
  clear_of_midnight "$a"
  notice "$a"; [ "$NOTICED" = 0 ] || sleep 5
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running - nothing put back"; return 1; }
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  if wait_boot "$d" $s 240; then echo "$a up again $(date +%T)"; else echo "!! $a: no Done ( within 240 s"; fi
}
back_pack() {
  local live
  [ -d "$BK/pack" ] || { echo "pack: no backup (the pack was not swapped in this round)"; return 0; }
  live=$(pack_file)
  [ -n "$live" ] || { echo "!! no pack.path"; return 1; }
  if [ "$(sha1_of "$live")" != "$(sha1_of "$ST/served.zip")" ]; then
    echo "!! the served zip is not this round's any more (another swap since?) - left alone"; return 1
  fi
  pack_restore
}
case "${1:-}" in
  --server) [ -n "${2:-}" ] || { echo "usage: rollback.sh --server <alias>"; exit 2; }; back_server "$2" ;;
  --pack) back_pack ;;
  --all) for a in $ORDER; do [ -d "$BK/$a" ] && back_server "$a"; done; back_pack ;;
  *) sed -n '2,7p' "$0"; exit 2 ;;
esac
