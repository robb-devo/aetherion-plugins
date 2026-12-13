#!/bin/bash
# Round oldworlds: bash oldworlds.sh          = what would go, nothing changed
#                  bash oldworlds.sh --go     = do it (Robb's yes 2026-12-13 13:36 CET: "ja weg damit, datenmuell")
# mmo-m: the world folders jawcamp, aether_veins, swallowed_isles (+ their _nether/_the_end) go. jawcamp is mmo-m's
#   default world, so mmo-m gets a new, empty default world 'mines' (void, AetherionCore's generator, no nether/end);
#   nobody stands there: every joiner is put into the Lullveins. mmo-m restarts once, after one chat line.
# mmo-c: aether_veins goes only when mmo-c does not have it loaded; mmo-c is not restarted (the same junk, Robb 13:36).
# Only after round lullmove: mmo-m's log must say the Lullveins are ready there, else nothing happens.
# No world backups (Robb: data junk). server.properties, bukkit.yml and Multiverse's worlds.yml are kept in backups.
set -u
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/lib.sh"
GO=0; [ "${1:-}" = --go ] && GO=1
OLD_M="jawcamp aether_veins swallowed_isles"
OLD_C="aether_veins"
VOID=mines
KEEP="lullveins"
NOTICED=0
FAIL=0

# family <dir> <world>: the world's folders that exist (world, world_nether, world_the_end)
family() { local s; for s in "" _nether _the_end; do [ -d "$1/$2$s" ] && echo "$2$s"; done; }
mb() { du -sm "$1" 2>/dev/null | cut -f1; }
# loaded <dir> <folder>: the running server holds a file in it open (a loaded world keeps its session.lock open)
loaded() {
  local p; p=$(java_of "$1") || return 1
  ls -l /proc/"$p"/fd 2>/dev/null | grep -q -- "$1/$2/"
}
mvconf() { local f; for f in "$1"/plugins/Multiverse-Core/worlds*.yml; do echo "$f"; done; }
in_mv() { local f; for f in $(mvconf "$1"); do grep -qE "^ *'?$2'?:" "$f" && return 0; done; return 1; }
# refs <dir> <names...>: config files that still name one of them (worlds and logs left out)
refs() {
  local d=$1; shift
  local re; re="\\b($(echo "$@" | tr ' ' '|'))\\b"
  grep -lE "$re" "$d"/*.yml "$d"/*.properties "$d"/plugins/*/*.yml "$d"/plugins/*/*/*.yml 2>/dev/null \
    | sed "s#^$d/##" | head -12
}

echo "== round oldworlds $([ $GO = 1 ] && echo GO || echo 'dry run, nothing changes')"
DM=$(dir_of mmom); DC=$(dir_of mmoc)
[ -n "$DM" ] && [ -d "$DM" ] || { echo "!! mmom: no server folder"; exit 1; }
LOG="$DM/logs/latest.log"
grep -qE "Lullveins ready in world|the Lullveins are hosted here" "$LOG" 2>/dev/null \
  || { echo "!! mmom: its log does not say the Lullveins are hosted there - round lullmove first. Nothing done."; exit 1; }
LVL=$(grep -E '^level-name=' "$DM/server.properties" | head -1 | cut -d= -f2- | tr -d '\r')
echo "mmom: default world '$LVL'; worlds on disk:"
for w in "$DM"/*/; do [ -f "$w/level.dat" ] && echo "  $(basename "$w") $(mb "$w") MB"; done
TM=""; for w in $OLD_M; do TM="$TM $(family "$DM" "$w")"; done; TM=$(echo $TM)
for w in $TM; do [ "$w" = "$KEEP" ] && { echo "!! $KEEP is in the list - stop"; exit 1; }; done
[ -d "$DM/$KEEP" ] || echo "!! mmom: no $KEEP folder (the Lullveins world) - stop"
[ -d "$DM/$KEEP" ] || exit 1
SUM=0; for w in $TM; do SUM=$((SUM + $(mb "$DM/$w"))); done
echo "mmom goes: ${TM:-nothing} ($SUM MB)"
NEWDEF=0
for w in $TM; do [ "$w" = "$LVL" ] && NEWDEF=1; done
[ $NEWDEF = 1 ] && echo "mmom: '$LVL' is the default world -> new empty default world '$VOID' (void, no nether/end); its datapacks, playerdata, advancements, stats and data move along"
[ $NEWDEF = 1 ] && ls "$DM/$LVL/datapacks" 2>/dev/null | sed 's/^/    datapack: /' | head -10
R=$(refs "$DM" $OLD_M); [ -n "$R" ] && { echo "mmom: config files that still name them:"; echo "$R" | sed 's/^/  /'; }
for w in $OLD_M; do in_mv "$DM" "$w" && echo "  mmom: Multiverse lists $w"; done
WGM=""; for w in $TM; do [ -d "$DM/plugins/WorldGuard/worlds/$w" ] && WGM="$WGM $w"; done
[ -n "$WGM" ] && echo "mmom: WorldGuard folders that go:$WGM"

TC=""
if [ -n "$DC" ] && [ -d "$DC" ]; then
  for w in $(family "$DC" "$OLD_C"); do
    if loaded "$DC" "$w"; then echo "!! mmoc: $w is loaded right now - it stays"; else TC="$TC $w"; fi
  done
  TC=$(echo $TC)
  CS=0; for w in $TC; do CS=$((CS + $(mb "$DC/$w"))); done
  echo "mmoc goes: ${TC:-nothing} ($CS MB, no restart)"
  for w in $OLD_C; do in_mv "$DC" "$w" && echo "  mmoc: Multiverse lists $w"; done
  for w in $TC; do [ -d "$DC/plugins/WorldGuard/worlds/$w" ] && echo "mmoc: WorldGuard folder that goes: $w"; done
  R=$(refs "$DC" $OLD_C); [ -n "$R" ] && { echo "mmoc: config files that still name it:"; echo "$R" | sed 's/^/  /'; }
fi
[ $GO = 1 ] || { echo "== dry run done"; exit 0; }

mkdir -p "$BK/mmom" "$BK/mmoc"
# ---- mmo-c: not loaded, so out of Multiverse's list and off the disk while it runs
for f in $(mvconf "$DC"); do cp -p "$f" "$BK/mmoc/" 2>/dev/null; done
for w in $TC; do
  if in_mv "$DC" "$w"; then echo "  mmoc mv remove $w: $(rcon mmoc "mv remove $w" | tr -d '\r' | head -1 | cut -c1-100)"; fi
  rm -rf "${DC:?}/$w" && echo "  mmoc: $w deleted"
  in_mv "$DC" "$w" && echo "  mmoc: Multiverse still lists $w (its folder is gone; it is skipped at the next start)"
  [ -d "$DC/plugins/WorldGuard/worlds/$w" ] && rm -rf "${DC:?}/plugins/WorldGuard/worlds/$w" && echo "  mmoc: WorldGuard worlds/$w deleted"
done

# ---- mmo-m: down, configs (Multiverse's list too: it writes it on shutdown, so it is edited while mmo-m is down),
# folders, up
cp -p "$DM/server.properties" "$DM/bukkit.yml" "$BK/mmom/" 2>/dev/null
for f in $(mvconf "$DM"); do cp -p "$f" "$BK/mmom/"; done
notice mmom
set -- $(snap "$DM"); INO=$1; LN=$2
stop_server mmom "$DM" || { echo "!! mmom did not stop within 90 s - nothing deleted there"; exit 1; }
if [ $NEWDEF = 1 ]; then
  python3 "$ST/edit_cfg.py" props "$DM/server.properties" "$VOID"
  python3 "$ST/edit_cfg.py" bukkit "$DM/bukkit.yml" "$VOID"
fi
if [ $NEWDEF = 1 ]; then
  # what lives in the default world but belongs to the server: the datapacks (armour trim patterns), the players'
  # vanilla files (their marks on this server), advancements, stats, maps/scoreboards - into the new default world
  mkdir -p "$DM/$VOID"
  for s in datapacks playerdata advancements stats data; do
    if [ -d "$DM/$LVL/$s" ]; then
      if cp -a "$DM/$LVL/$s" "$DM/$VOID/" && [ -d "$DM/$VOID/$s" ]; then
        echo "  mmom: $LVL/$s -> $VOID/$s ($(find "$DM/$VOID/$s" -type f | wc -l) files)"
      else
        echo "!! mmom: could not copy $LVL/$s - nothing deleted, configs back"
        cp -p "$BK/mmom/server.properties" "$BK/mmom/bukkit.yml" "$DM/"
        start_server mmom "$DM"
        exit 1
      fi
    fi
  done
  ls "$DM/$VOID/datapacks" 2>/dev/null | sed 's/^/    datapack: /' | head -10
fi
for w in $TM; do rm -rf "${DM:?}/$w" && echo "  mmom: $w deleted"; done
for w in $WGM; do rm -rf "${DM:?}/plugins/WorldGuard/worlds/$w" && echo "  mmom: WorldGuard worlds/$w deleted"; done
for f in $(mvconf "$DM"); do python3 "$ST/edit_cfg.py" mvdrop "$f" $TM; done
for f in $(mvconf "$DM"); do for w in $OLD_M; do grep -qE "^ *'?$w'?:" "$f" && echo "!! mmom: $(basename "$f") still names $w"; done; done
start_server mmom "$DM" || { echo "!! mmom: no java after start"; FAIL=1; }
boot_check mmom "$DM" "$INO" "$LN"
for i in $(seq 1 90); do boot_log "$DM" "$INO" "$LN" | grep -q "Lullveins ready in world" && break; sleep 1; done
boot_log "$DM" "$INO" "$LN" | grep -E "Lullveins ready in world|Mine server:|Preparing level|$VOID" | sed 's/^\[[0-9:]* //' | san | cut -c1-160 | head -5
boot_log "$DM" "$INO" "$LN" | grep -q "Lullveins ready in world" || { echo "!! mmom: no 'Lullveins ready' within 90 s"; FAIL=1; }
[ "${BOOT_OK:-0}" = 1 ] || FAIL=1
echo "mmom worlds on disk now:"
for w in "$DM"/*/; do [ -f "$w/level.dat" ] && echo "  $(basename "$w") $(mb "$w") MB"; done
if [ $FAIL = 1 ]; then
  echo "!! mmom did not come up clean. Configs back: bash $ST/oldworlds.sh is not a rollback - copy $BK/mmom/server.properties and bukkit.yml back and restart mmom (the old worlds are gone either way)."
  exit 1
fi
echo "== ALL DONE (freed about $((SUM + ${CS:-0})) MB; $NOTICED player(s) online at the notice)"
