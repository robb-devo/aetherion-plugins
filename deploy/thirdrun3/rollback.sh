#!/bin/bash
# Undo round 3 of the third run by hand (go.sh undoes a backend that does not come up right on its own, and the
# hub's gate step if its check does not hold).
#   bash rollback.sh --server <alias>   that backend's old jars, one restart (the hub: also ProtocolLib away, and
#                                       its world and Pit config as before the gate step)
#   bash rollback.sh --all              every backend this round touched
#   bash rollback.sh --gate             only the hub's moon gate: world and Pit config as before, jars stay
# A restart waits for the backend to be empty for a minute; after WAIT minutes it goes ahead with ae-stop's countdown.
# A server's jars only go back together (the new plugins need the new Core).
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
WAIT=${WAIT:-5}
wait_empty() {
  local empty=0 i n
  for i in $(seq 1 $(($2 * 3))); do
    n=$(count "$1"); n=${n:-x}
    if [ "$n" = 0 ]; then empty=$((empty + 1)); else empty=0; fi
    [ "$empty" -ge 3 ] && return 0
    sleep 20
  done
  return 1
}
back_server() { # back_server <alias> [gate-only]
  local a=$1 only=${2:-} d s
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$BK/$a" ] || { echo "!! $a: no server dir or no backup $BK/$a"; return 1; }
  wait_empty "$a" "$WAIT" || echo "$a has players ($(players "$a")) - ae-stop's countdown"
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running - nothing put back"; return 1; }
  if [ "$only" = gate ]; then
    gate_restore "$d"
  else
    restore_server "$a" "$d"
    [ "$a" = hub ] && hub_extra_back "$d"
  fi
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  if wait_boot "$d" $s 240; then echo "$a up again $(date +%T)"; else echo "!! $a: no Done ( within 240 s"; fi
}
case "${1:-}" in
  --server) [ -n "${2:-}" ] || { echo "usage: rollback.sh --server <alias>"; exit 2; }; back_server "$2" ;;
  --all) for a in $ORDER; do [ -d "$BK/$a" ] && back_server "$a"; done ;;
  --gate) back_server hub gate ;;
  *) sed -n '2,9p' "$0"; exit 2 ;;
esac
