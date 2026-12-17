#!/bin/bash
# Undo round deepsplit by hand (go.sh undoes a backend that does not come up right on its own). Only on Robb's word.
#   bash rollback.sh --server <alias>   that backend's old jars (as before the round), all together; one restart.
#                                       mmod also gets its old Dungeons config: it runs all three floors itself again
#   bash rollback.sh --split            the floors back on mmod (its old Dungeons config, one restart, its NEW jars
#                                       stay) and the three floor servers stopped (their folders stay)
#   bash rollback.sh --ram              ae-lib.sh as before the round (the old heap; it counts at each next restart;
#                                       the floor servers then have no name there - run --split first)
#   bash rollback.sh --all              --split, then every backend's old jars, then --ram
# Takem Titans does not come back (deleted on Robb's word). The proxy keeps the floors in its list: a stopped server
# there harms nothing. A restart happens at once, players or not, after one line in the chat (Robb 2026-12-11).
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
NOTICED=0
DCFG="$(dir_of mmod)/plugins/AetherionDungeons/config.yml"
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
  [ "$a" = mmod ] && cp -p "$BK/mmod-config/dungeons-config.yml" "$DCFG" && echo "  mmod: old Dungeons config back"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  if wait_boot "$d" $s 240; then echo "$a up again $(date +%T)"; else echo "!! $a: no Done ( within 240 s"; fi
}
split_back() {
  local d f s
  d=$(dir_of mmod)
  [ -f "$BK/mmod-config/dungeons-config.yml" ] || { echo "!! no backup of mmod's Dungeons config"; return 1; }
  for f in $FLOORS; do
    s=$(dir_of "$f"); [ -n "$s" ] && [ -d "$s" ] || continue
    notice "$f"
    stop_server "$f" "$s" && echo "  $f stopped (folder kept, marked stopped)" || echo "!! $f java still running"
  done
  notice mmod; [ "$NOTICED" = 0 ] || sleep 5
  stop_server mmod "$d" || { echo "!! mmod java still running - config not put back"; return 1; }
  cp -p "$BK/mmod-config/dungeons-config.yml" "$DCFG" && echo "  mmod: old Dungeons config back (it runs the floors itself)"
  s=$(snap "$d")
  start_server mmod "$d" || echo "!! no java for mmod after the start"
  if wait_boot "$d" $s 240; then echo "mmod up again $(date +%T)"; else echo "!! mmod: no Done ( within 240 s"; fi
}
ram_back() {
  [ -f "$BK/host/ae-lib.sh" ] || { echo "!! no backup of ae-lib.sh"; return 1; }
  cp -p "$BK/host/ae-lib.sh" "$OPS/ae-lib.sh" && echo "ae-lib.sh as before the round (the old heap from each next restart)"
}
case "${1:-}" in
  --server) [ -n "${2:-}" ] || { echo "usage: rollback.sh --server <alias>"; exit 2; }; back_server "$2" ;;
  --split) split_back ;;
  --ram) ram_back ;;
  --all) split_back; for a in $ORDER; do [ -d "$BK/$a" ] && back_server "$a"; done; ram_back ;;
  *) sed -n '2,10p' "$0"; exit 2 ;;
esac
