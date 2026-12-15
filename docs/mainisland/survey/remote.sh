#!/bin/bash
# Runs ON THE SERVER, started by pull.sh through one ssh call (`ssh <host> bash -s -- <mmo-r folder> [<mmo-d folder>]`).
# Reads only, changes nothing, may run while the servers are up. Writes one gzip tar to stdout:
#   world/level.dat, world/decor.json, world/datapacks/   the main world's head, props and data packs
#   world/region/r.X.Z.mca                                the main island and every isle around it (X -2..2, Z -3..1)
#   plugins/<plugin>/*.yml|*.json (depth 2, no per-player files, secrets redacted)
#   info.txt                                              view distance, data version, region sizes, mmo-d's world
# The region files are copied from the running server: a chunk saved in the very second of the copy can read as
# broken; the reader skips such a chunk and says so. Nothing here is a reason to stop a server.
set -eu
SRV=${1:?server folder of mmo-r}
DSRV=${2:-}
cd "$SRV"
W=world
[ -d "$W/region" ] || { echo "no $SRV/$W/region" >&2; exit 2; }
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

LIST="$TMP/list.txt"
: > "$LIST"
for f in "$W/level.dat" "$W/decor.json" "$W/isle.json"; do [ -f "$f" ] && echo "$f" >> "$LIST"; done
[ -d "$W/datapacks" ] && echo "$W/datapacks" >> "$LIST"
for x in -2 -1 0 1 2; do
  for z in -3 -2 -1 0 1; do
    f="$W/region/r.$x.$z.mca"
    [ -f "$f" ] && echo "$f" >> "$LIST"
  done
done

# plugin configs: whole files are fine here (the bundle is encrypted), but keys and hooks are blanked anyway
UUID='[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}'
for p in AetherionHub AetherionQuests AetherionItems AetherionCore AetherionMining AetherionFarming AetherionFishing \
         AetherionForaging AetherionDungeons AetherionTutorial AetherionGuilds BossEngine Aethermobs FancyNpcs \
         AetherionGnomon SamuraiBoss WorldGuard; do
  [ -d "plugins/$p" ] || continue
  find "plugins/$p" -maxdepth 2 -regextype posix-extended -type f \( -name '*.yml' -o -name '*.yaml' -o -name '*.json' \) -size -20M \
       ! -regex ".*$UUID.*" | while IFS= read -r f; do
    mkdir -p "$TMP/cfg/$(dirname "$f")"
    sed -E 's/^([[:space:]]*[A-Za-z0-9_.-]*(webhook|token|password|passwd|secret|api[-_]?key|apikey)[A-Za-z0-9_.-]*[[:space:]]*:).*/\1 "<redacted>"/I' \
      "$f" > "$TMP/cfg/$f"
  done
done

{
  echo "survey of $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "--- server.properties (view and simulation distance, spawn protection)"
  grep -E '^(view-distance|simulation-distance|spawn-protection|level-name)=' server.properties 2>/dev/null || true
  echo "--- region files of $W (all, with sizes)"
  ls -l "$W/region" 2>/dev/null | awk '{print $5, $9}'
  echo "--- worlds in this server folder"
  for d in */; do [ -f "$d/level.dat" ] && echo "$d"; done
  if [ -n "$DSRV" ] && [ -d "$DSRV/world/region" ]; then
    echo "--- mmo-d: its world/region (is it a copy of mmo-r's main world?)"
    ls -l "$DSRV/world/region" | awk '{print $5, $9}'
    for f in r.0.0.mca r.-1.-1.mca r.0.-1.mca; do
      a=$(sha256sum "$W/region/$f" 2>/dev/null | cut -c1-16)
      b=$(sha256sum "$DSRV/world/region/$f" 2>/dev/null | cut -c1-16)
      echo "$f mmo-r $a mmo-d $b"
    done
  fi
  echo "--- plugin jars on this server (who else may own places or protect the world)"
  ls plugins/*.jar 2>/dev/null | sed 's#.*/##'
  echo "--- island pad arcs the server picked at its last start"
  grep -h -E 'pad [A-Za-z0-9_]+: arc' logs/latest.log 2>/dev/null | sed -E 's/^.*(pad [A-Za-z0-9_]+: arc.*)$/\1/' | tail -n 20
} > "$TMP/info.txt" 2>&1

tar czf - -T "$LIST" -C "$TMP" info.txt $( [ -d "$TMP/cfg/plugins" ] && echo "-C $TMP/cfg plugins" )
