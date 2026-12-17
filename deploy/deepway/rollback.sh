#!/bin/bash
# Undo round deepway by hand (go.sh undoes a backend that does not come up right on its own). Only on Robb's word.
#   bash rollback.sh --server <alias>   that backend's old jars (as before the round), all together; one restart
#   bash rollback.sh --all              every backend the round touched (in the round's order)
# The round changed no pack and no config file, so there is nothing else to take back. Old and new jars must not mix
# on one server (Core, Quests and Dungeons lean on each other), so a backend always gets ALL its old jars back at once.
# A restart happens at once, players or not, after one line in the chat (Robb 2026-12-11). The barriers the new
# Dungeons set across the three floor doors of the Undercroft stay; the old code takes a party down 3 blocks before
# them, so they change nothing for it.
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
case "${1:-}" in
  --server) [ -n "${2:-}" ] || { echo "usage: rollback.sh --server <alias>"; exit 2; }; back_server "$2" ;;
  --all) for a in $ORDER; do [ -d "$BK/$a" ] && back_server "$a"; done ;;
  *) sed -n '2,4p' "$0"; exit 2 ;;
esac
