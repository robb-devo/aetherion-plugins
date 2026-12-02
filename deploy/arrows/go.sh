#!/bin/bash
# Cleaner ground arrows and Wendell's "!" (2026-12-02, PR #230) go live:
#   AetherionCore on the six mmo backends and the hub (GroundArrows lies on even ground; the hub moves from its older
#   Core to main's), AetherionPit on the hub (the gold "!" on Wendell's badge). No pack, data pack or config change.
# One server after the other (the game servers first, the hub last), each restarted once it has been empty for a
# minute (players still there after WAIT_MINUTES: ae-stop's countdown). A server that does not come up right gets its
# old jars back on its own and the round stops there (rollback.sh does the same by hand). A server that is not
# running is left alone. Old jars: backups/<this folder's name>/<alias>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
WAIT_MINUTES=5
# what runs now (sha256, first 8): no other build is replaced
CORE_WAS_HUB=1a534949
CORE_WAS_MMO=c4e3f8b5
PIT_WAS=5c252c78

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

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = 2 ] || { echo "!! jars.sha256 should name 2 jars"; fail=1; }
  while read -r sum name; do
    j="$ST/jars/$name"
    [ -f "$j" ] || { echo "!! $name missing"; fail=1; continue; }
    [ "$(sha256sum < "$j" | cut -c1-64)" = "$sum" ] || { echo "!! $name sha256 differs from the PC build"; fail=1; }
  done < "$ST/jars.sha256"
else
  echo "!! jars.sha256 missing"; fail=1
fi
[ "$(plugname "$ST/jars/$CORE_JAR")" = AetherionCore ] || { echo "!! $CORE_JAR: plugin.yml name is not AetherionCore"; fail=1; }
[ "$(plugname "$ST/jars/$PIT_JAR")" = AetherionPit ] || { echo "!! $PIT_JAR: plugin.yml name is not AetherionPit"; fail=1; }
TODO=""
for a in $NET; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { echo "!! $a: server folder not found"; fail=1; continue; }
  n=$(java_all "$d" | grep -c .)
  if [ "$n" = 0 ]; then echo "   $a: not running - left alone"; continue; fi
  [ "$n" = 1 ] || { echo "!! $a: $n java processes (expected 1)"; fail=1; }
  c=$(jar_of "$d" AetherionCore)
  if [ -z "$c" ]; then
    echo "!! $a: $(jar_count "$d" AetherionCore) AetherionCore jars (expected 1)"; fail=1
  else
    want=$CORE_WAS_MMO; [ "$a" = hub ] && want=$CORE_WAS_HUB
    [ "$(short "$d/plugins/$c")" = "$want" ] || { echo "!! $a: AetherionCore $(short "$d/plugins/$c") runs, not $want - changed since? nothing replaced"; fail=1; }
  fi
  if [ "$a" = hub ]; then
    p=$(jar_of "$d" AetherionPit)
    if [ -z "$p" ]; then
      echo "!! hub: $(jar_count "$d" AetherionPit) AetherionPit jars (expected 1)"; fail=1
    else
      [ "$(short "$d/plugins/$p")" = "$PIT_WAS" ] || { echo "!! hub: AetherionPit $(short "$d/plugins/$p") runs, not $PIT_WAS - changed since? nothing replaced"; fail=1; }
    fi
  fi
  [ -e "$BK/$a" ] && { echo "!! $BK/$a exists already (go.sh ran before?)"; fail=1; }
  TODO="$TODO $a"
done
[ -n "$TODO" ] || { echo "!! no server to do"; fail=1; }
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
echo "   Core -> $(short "$ST/jars/$CORE_JAR"), Pit (hub) -> $(short "$ST/jars/$PIT_JAR")"
for a in $TODO; do echo "   $a: $(players "$a")"; done
[ "$MODE" = --dry ] && { echo "DRY RUN OK $(date +%T) - nothing touched"; exit 0; }
[ -z "$MODE" ] || { echo "!! unknown mode $MODE - nothing touched"; exit 2; }
mkdir -p "$BK"
cp "$ST/jars.sha256" "$BK/"

# check <alias> <dir> <inode> <lines>: the boot since that snap; prints its lines, OK=1 when nothing of ours broke
check() {
  local a=$1 d=$2 B bad=0 c p
  B=$(mktemp); boot_log "$d" "$3" "$4" > "$B"
  echo "--- $a check $(date +%T)"
  echo "-- $(grep -m1 -E 'Done \(' "$B" | sed 's/^.*INFO\]: //')"
  echo "-- enabled: $(grep -oE 'Enabling [A-Za-z]+ v' "$B" | awk '{print $2}' | grep -E '^(Aetherion[A-Za-z]*|BossEngine|AetherMobs|Aethermobs)$' | sort | tr '\n' ' ')"
  echo "-- enable errors / linkage:"
  grep -E "Error occurred while enabling|Disabling (Aetherion[A-Za-z]*|BossEngine) v|NoSuchMethodError|NoClassDefFoundError|NoSuchFieldError|AbstractMethodError|IncompatibleClassChangeError|LinkageError|Could not load" "$B" \
    | sed 's/^.*\]: //' | san | cut -c1-220 | head -10
  echo "-- ERROR/SEVERE lines: $(grep -cE '(ERROR|SEVERE)\]:' "$B")"
  grep -E '(ERROR|SEVERE)\]:' "$B" | sed 's/^\[[0-9:]* //' | san | cut -c1-200 | sort | uniq -c | sort -rn | head -6
  echo "-- stack lines at de.aetherion: $(grep -cE 'at de\.aetherion\.' "$B")"
  grep -E 'at de\.aetherion\.' "$B" | sort | uniq -c | sort -rn | head -6
  c=$(jar_of "$d" AetherionCore); p=""
  [ "$a" = hub ] && p=$(jar_of "$d" AetherionPit)
  echo "-- Core jar ${c:-?} $( [ -n "$c" ] && short "$d/plugins/$c")$( [ "$a" = hub ] && echo ", Pit jar ${p:-?} $( [ -n "$p" ] && short "$d/plugins/$p")")"
  echo "-- mspt: $(rcon "$a" mspt | grep -v '^$' | head -3 | tr '\n' ' ')"
  echo "-- players: $(players "$a")"
  grep -q 'Done (' "$B" || { echo "!! no Done"; bad=1; }
  grep -q 'Enabling AetherionCore v' "$B" || { echo "!! AetherionCore did not enable"; bad=1; }
  grep -qE 'Error occurred while enabling (Aetherion[A-Za-z]*|BossEngine)|Disabling AetherionCore v' "$B" && { echo "!! one of ours failed to enable"; bad=1; }
  grep -qE 'at de\.aetherion\.' "$B" && { echo "!! a stack trace in our code"; bad=1; }
  [ -n "$c" ] && [ "$(short "$d/plugins/$c")" = "$(short "$ST/jars/$CORE_JAR")" ] || { echo "!! the Core jar is not the new build"; bad=1; }
  if [ "$a" = hub ]; then
    grep -q 'Enabling AetherionPit v' "$B" || { echo "!! AetherionPit did not enable"; bad=1; }
    [ -n "$p" ] && [ "$(short "$d/plugins/$p")" = "$(short "$ST/jars/$PIT_JAR")" ] || { echo "!! the Pit jar is not the new build"; bad=1; }
    case "$(rcon hub 'datapack list enabled' | head -3 | tr '\n' ' ')" in
      *aetherion_hub_music*) echo "-- the hub music data pack is enabled" ;;
      *) echo "!! the hub music data pack is not enabled - not this round's doing, kept" ;;
    esac
  fi
  rm -f "$B"
  if [ "$bad" = 0 ]; then OK=1; else OK=0; fi
}
# back <alias> <dir>: its old jars back, one restart
back() {
  local s
  echo "=== $1 stop $(date +%T) (back to the old jars)"
  stop_server "$1" "$2" || { echo "!! $1 did not stop - rollback.sh $1 by hand"; RESULTS="$RESULTS $1=BROKEN"; return 1; }
  restore "$1" "$2" || { RESULTS="$RESULTS $1=BROKEN"; return 1; }
  s=$(snap "$2")
  start_server "$1" "$2" || echo "!! no java for $1 after the start"
  if wait_boot "$2" $s 180; then RESULTS="$RESULTS $1=ROLLED-BACK"; else RESULTS="$RESULTS $1=ROLLED-BACK-NO-DONE"; fi
}
# one <alias>: the new jars onto one server
one() {
  local a=$1 d p f r s why
  d=$(dir_of "$a"); p="$d/plugins"
  if wait_empty "$a" "$WAIT_MINUTES"; then why="empty for a minute"; else why="players online ($(players "$a")): ae-stop's countdown"; fi
  echo "=== $a stop $(date +%T) ($why)"
  stop_server "$a" "$d" || { echo "!! $a still running after the stop - nothing changed there"; RESULTS="$RESULTS $a=NOT-CHANGED"; return 1; }
  mkdir -p "$BK/$a"
  for pair in "AetherionCore:$CORE_JAR" "AetherionPit:$PIT_JAR"; do
    [ "${pair%%:*}" = AetherionPit ] && [ "$a" != hub ] && continue
    f=$(jar_of "$d" "${pair%%:*}")
    echo "  backup $a/$f ($(short "$p/$f"))"
    mv -f "$p/$f" "$BK/$a/$f"
    r=$(bash "$OPS/ae-deploy-jar.sh" "$a" "$ST/jars/${pair#*:}" "$f" 2>&1 < /dev/null | grep -E "DEPLOYED|cleared|missing" | nodir | san | tr '\n' ' ')
    echo "  $r-> now $a/$f $(short "$p/$f")"
    [ "$(jar_count "$d" "${pair%%:*}")" = 1 ] || echo "  !! ${pair%%:*} jars on $a now: $(jar_count "$d" "${pair%%:*}")"
  done
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  if wait_boot "$d" $s 180; then echo "$a Done $(date +%T)"; else echo "!! $a: no Done within 180 s"; fi
  sleep 20
  check "$a" "$d" $s
  if [ "$OK" = 1 ]; then RESULTS="$RESULTS $a=OK"; return 0; fi
  echo "!! $a did not come up right - its old jars go back, the round stops here"
  back "$a" "$d"
  return 1
}
RESULTS=""
for a in $TODO; do
  one "$a" || { echo "=== round stopped at $a"; break; }
done
echo "RESULT$RESULTS"
echo "ALL DONE $(date +%T)"
