#!/bin/bash
# Undo the armour round by hand: the served pack from before goes back (the old icons, the old worn look and the
# old CIT armour rules come with it). Only while the served zip is still this round's; if another round swapped
# the pack since, it is left alone. No server is stopped or started.
#   bash rollback.sh --pack      (--all does the same: the pack is all this round changed)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
back_pack() {
  local live
  live=$(pack_file)
  [ -n "$live" ] || { echo "!! no pack.path"; return 1; }
  if [ "$(sha1_of "$live")" != "$(sha1_of "$ST/served.zip")" ]; then
    echo "!! the served zip is not this round's any more (another swap since?) - left alone"; return 1
  fi
  pack_restore
}
case "${1:-}" in
  --pack|--all) back_pack ;;
  *) sed -n '2,5p' "$0"; exit 2 ;;
esac
