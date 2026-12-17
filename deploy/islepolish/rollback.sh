#!/bin/bash
# Undo round islepolish by hand (go.sh undoes a backend that does not come up right on its own). Only on Robb's word.
#   bash rollback.sh --server <alias>   that backend's old jars (as before the round), all together, one restart; on
#                                       mmo-r also the island before the polish: whoever would wake up in one of its
#                                       blocks goes to the spawn first (nobody's player file is put back), the config
#                                       leaves the round set get their old values (other edits since stay), then the
#                                       old region files and decor.json (whatever was built on them since is gone)
#   bash rollback.sh --pack             the served pack from before (only while the served zip is still this round's)
#   bash rollback.sh --all              every backend the round touched (in the round's order), then the pack
# The editor NPCs (like "Jist") do not come back: Robb wanted them gone without a backup. Old jars with the new pack
# are fine (the old code shows none of the new props). Old and new jars must not mix on one server (Core, Items and
# Quests lean on each other), so a backend always gets ALL its old jars back at once. On mmo-r the old jars and the
# old island go together: the old IsleCast's seats and NPC spots belong to the old island. A restart happens at once,
# players or not, after one line in the chat (Robb 2026-12-11).
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
NOTICED=0
NOTICE='tellraw @a {"text":"Network restart: a quick fix. Back in a minute.","color":"gold","clickEvent":{"action":"copy_to_clipboard","value":"Restart"}}'
back_server() { # back_server <alias>
  local a=$1 d s jars isle=0
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$BK/$a" ] || { echo "!! $a: no server dir or no backup $BK/$a"; return 1; }
  jars=("$BK/$a"/*.jar)
  [ "$a" = "$ISLE" ] && { [ -f "$BK/graft-$ISLE/swap-backup.json" ] || [ -e "$BK/$ISLE/cfg/.taken" ]; } && isle=1
  if [ "${#jars[@]}" = 0 ] && [ "$isle" = 0 ]; then
    echo "$a: no jar and no island in the backup (the round changed nothing there but its editor NPCs)"; return 0
  fi
  clear_of_midnight "$a"
  notice "$a"; [ "$NOTICED" = 0 ] || sleep 5
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running - nothing put back"; return 1; }
  [ "${#jars[@]}" -gt 0 ] && restore_server "$a" "$d"
  [ "$isle" = 1 ] && { island_back "$d" || echo "!! $a: the island could not go back fully - look before the next start"; }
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
  *) sed -n '2,9p' "$0"; exit 2 ;;
esac
