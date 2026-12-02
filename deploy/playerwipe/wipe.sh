#!/bin/bash
# wipe.sh <name|uuid>: "devmenu wipe <name|uuid>" on every mmo backend, mmo-t first: the DEV menu's Full Player Wipe
# without the menu. Each backend clears what it holds of the player (RAM and disk) and kicks them if they are on it;
# the files named after them in the shared folder and on every backend go on the first one already. Ranks stay.
# A backend that never saw the name says so (then give the UUID). No backup, no confirm.
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
[[ "${1:-}" =~ ^[A-Za-z0-9_-]{1,36}$ ]] || { echo "usage: wipe.sh <name|uuid>"; exit 2; }
for a in $ORDER; do
  echo "$a: $(rcon "$a" "devmenu wipe $1" | head -1 | san | cut -c1-400)"
done
echo "WIPE DONE $(date +%T)"
