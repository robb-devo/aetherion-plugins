#!/bin/bash
# Undo round curvestash by hand (go.sh undoes a backend that does not come up right on its own). Only on Robb's word.
#   bash rollback.sh --server <alias>   that backend's old jars (the ones live before curvestash), all of them together, one restart
#   bash rollback.sh --all              every backend the round touched, mmo-r first, the hub last
# A restart happens at once, players or not, after one line in the chat (Robb 2026-12-11). Old and new jars must not
# mix on one server (Items and Tutorial lean on each other), so a backend always gets ALL its old jars back at once.
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
NOTICED=0
back_server() { # back_server <alias>
  local a=$1 d s jars
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$BK/$a" ] || { echo "!! $a: no server dir or no backup $BK/$a"; return 1; }
  jars=("$BK/$a"/*.jar)
  [ "${#jars[@]}" -gt 0 ] || { echo "$a: no jar in the backup (the round swapped none there)"; return 0; }
  clear_of_midnight "$a"
  notice "$a"; [ "$NOTICED" = 0 ] || sleep 5
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running - nothing put back"; return 1; }
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  if wait_boot "$d" $s 240; then echo "$a up again $(date +%T)"; else echo "!! $a: no Done ( within 240 s"; fi
}
case "${1:-}" in
  --server) [ -n "${2:-}" ] || { echo "usage: rollback.sh --server <alias>"; exit 2; }; back_server "$2" ;;
  --all) for a in $ORDER; do [ -d "$BK/$a" ] && back_server "$a"; done ;;
  *) sed -n '2,6p' "$0"; exit 2 ;;
esac
