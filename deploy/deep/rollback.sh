#!/bin/bash
# Undo round deep by hand (go.sh undoes a backend that does not come up right on its own). Only on Robb's word.
#   bash rollback.sh --server <alias>   that backend's old jars (as before the round), all together, and on mmo-r and
#                                       mmo-d the old Dungeons config.yml (and run-metrics.csv); one restart
#   bash rollback.sh --pack             the served pack from before (only while the served zip is still this round's)
#   bash rollback.sh --all              every backend the round touched (in the round's order), then the pack
# Old jars with the new pack are fine (the old code simply does not show the Deep's models). The new jars with the old
# pack show the Deep without its models and plates: take the pack back only with the backends (--all) or after them.
# Old and new jars must not mix on one server (Core, Items, BossEngine and Dungeons lean on each other), so a backend
# always gets ALL its old jars back at once. A restart happens at once, players or not, after one line in the chat
# (Robb 2026-12-11). The new plugin's own files on mmo-d (hub-state.yml, players/, records.yml, its worlds) stay; the
# old plugin does not read them.
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
NOTICED=0
back_server() { # back_server <alias>
  local a=$1 d s jars
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$BK/$a" ] || { echo "!! $a: no server dir or no backup $BK/$a"; return 1; }
  jars=("$BK/$a"/*.jar)
  if [ "${#jars[@]}" = 0 ] && [ ! -e "$BK/$a/AetherionDungeons/.taken" ]; then
    echo "$a: no jar and no config in the backup (the round changed nothing there)"; return 0
  fi
  clear_of_midnight "$a"
  notice "$a"; [ "$NOTICED" = 0 ] || sleep 5
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running - nothing put back"; return 1; }
  [ "${#jars[@]}" -gt 0 ] && restore_server "$a" "$d"
  dgn_restore "$a"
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
  *) sed -n '2,8p' "$0"; exit 2 ;;
esac
