#!/bin/bash
# Round deepsplit goes live (2026-12-17, Robb's typed go): each floor of the Deep on a server of its own.
#   host:   Takem Titans leaves (service, folders, firewall rule, user, panel entry); ae-lib.sh learns mmod1..3 and
#           every server's heap (Robb: mmo-r 12, floors 4 each, mmo-c 5, mmo-i 5, mmo-m 4, mmo-t 3, mmo-d 3, hub 3,
#           proxy 2; survival keeps its 4 and is not touched).
#   floors: three new backends mmod1..3 (Velocity mmo-d1..3), copied from mmo-d's folder while it is down (no
#           worlds, no logs), each on free ports, a void main world 'deep' with mmo-d's datapacks, role floor.
#   jars:   every plugin jar of the reactor built from one main; each server gets exactly those it already loads, the
#           floors what mmo-d loads. Before anything is touched: every live jar must still be one that a recent round
#           deployed (PREVS in lib.sh) and, held against its new one, may miss only what main removed
#           (expected_missing.txt) and renumbered inner classes.
#   config: mmo-d's Dungeons config names the three floor servers; the proxy's velocity.toml gets them; the Bridge
#           panel (helm.json, helm-ctl) shows and drives them.
# One clickable chat line on every server first, then each server restarts at once, players or not (Robb
# 2026-12-11): mmo-d first, then the three floors start, then mmo-r ... the hub, then the proxy. A backend that does
# not come up right gets its old jars (mmo-d also its old Dungeons config) back on its own and the backends after it
# are left as they are. Backups: backups/<name>.
#   bash go.sh --dry      preflight only, nothing touched
#   bash go.sh            the round (stage.sh starts it in the background, go.log)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}

# ------------------------------------------------------------------ preflight: nothing is touched unless all pass
fail=0
need() { echo "!! $1"; fail=1; }
echo "round $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || need "bundle files damaged (SHA256SUMS)"
n_all=$(echo $ALL_PLUGINS | wc -w)
if [ -f "$ST/jars.sha256" ]; then
  [ "$(grep -c . "$ST/jars.sha256")" = "$n_all" ] || need "jars.sha256 should name $n_all jars"
  ( cd "$ST/jars" 2>/dev/null && sha256sum -c --quiet ../jars.sha256 ) || need "a staged jar differs from the PC build"
else
  need "jars.sha256 missing"
fi
declare -A NEW
for pl in $ALL_PLUGINS; do
  j=$(new_jar "$pl")
  [ "$(plugname "$j")" = "$pl" ] || { need "jars/$pl.jar: plugin.yml name is '$(plugname "$j")'"; continue; }
  NEW[$pl]=$(short "$j")
done
has_class() { unzip -l "$1" 2>/dev/null | grep -qF " $2"; }
has_file() { unzip -l "$1" 2>/dev/null | awk '{print $4}' | grep -qxF "$2"; }
names() { unzip -p "$1" "$2" 2>/dev/null | grep -aqF "$3"; }
J() { new_jar "$1"; }
# live since earlier rounds: must still be in (or still be out)
has_class "$(J AetherionMining)" 'de/aetherion/mining/MinesPassThrough.class' || need "the Mining jar has no MinesPassThrough (older than PR 436)"
[ "$(unzip -l "$(J AetherionCore)" font/advances-1.21.1.bin 2>/dev/null | awk '$4=="font/advances-1.21.1.bin"{print $1}')" = 65536 ] \
  || need "the Core jar's font/advances-1.21.1.bin is not 65,536 bytes (deploy clone checked out before PR 425? delete it, git checkout it, build again)"
has_class "$(J BossEngine)" 'de/aetherion/bossengine/hush/HushModule.class' && need "the BossEngine jar still has The Hush (older than PR 448)"
unzip -l "$(J BossEngine)" 2>/dev/null | grep -qE ' hush\.yml$' && need "the BossEngine jar still carries hush.yml (stale target/ - build with mvn clean install)"
has_class "$(J AetherionItems)" 'de/aetherion/items/item/CombatCurve.class' || need "the Items jar has no CombatCurve (older than PR 462)"
names "$(J AetherionItems)" 'de/aetherion/items/world/MobZoneService.class' 'containsBorderlands' || need "the Items jar does not know the new island's Borderlands (older than round mainisle)"
names "$(J AetherionFishing)" 'de/aetherion/fishing/FishingController.class' 'SPECTATOR' || need "the Fishing jar still refuses casts outside Survival (older than the fishing fix)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/DeepAccess.class' || need "the Core jar has no DeepAccess (older than PR 469, round deep)"
has_class "$(J BossEngine)" 'de/aetherion/bossengine/instance/deep/SovereignScript.class' || need "the BossEngine jar has no SovereignScript (older than PR 469)"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/bridge/HubPortalBridge.class' && need "the Dungeons jar still has HubPortalBridge (the old engine)"
for f in 1 2 3; do
  has_file "$(J AetherionDungeons)" "structures/floor$f/pool.yml" || need "the Dungeons jar has no structures/floor$f/pool.yml"
done
has_class "$(J AetherionQuests)" 'de/aetherion/quests/npc/LifeDirector.class' || need "the Quests jar has no LifeDirector (older than PR 471, round islepolish)"
has_class "$(J AetherionForaging)" 'de/aetherion/foraging/isle/ForageGates.class' || need "the Foraging jar has no ForageGates (older than PR 473, round forageisle)"
has_class "$(J AetherionCore)" 'de/aetherion/core/api/HudMap.class' || need "the Core jar has no HudMap (older than PR 475, round deeppolish)"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/ui/Desk.class' || need "the Dungeons jar has no Desk (older than PR 475)"
# round deepway (PR 477, live since 2026-12-17 15:04)
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/hub/HubDoor.class' || need "the Dungeons jar has no HubDoor (older than PR 477, round deepway)"
names "$(J AetherionDungeons)" 'config.yml' 'door-hold-seconds: 300' || need "the Dungeons jar's config.yml has no hub.door-hold-seconds: 300"
names "$(J AetherionQuests)" 'de/aetherion/quests/ui/HintTrail.class' 'unpin' || need "the Quests jar's HintTrail has no unpin (older than PR 477)"
# this round: the floor servers
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/floors/FloorHost.class' || need "the Dungeons jar has no FloorHost (not this round's main)"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/floors/FloorLinks.class' || need "the Dungeons jar has no FloorLinks"
has_class "$(J AetherionDungeons)" 'de/aetherion/dungeons/floors/DeepFolder.class' || need "the Dungeons jar has no DeepFolder"
names "$(J AetherionDungeons)" 'config.yml' 'stale-seconds' || need "the Dungeons jar's config.yml has no floors.stale-seconds"
names "$(J AetherionCore)" 'de/aetherion/core/network/ServerNames.class' 'mmo-d3' || need "the Core jar's ServerNames does not know mmo-d3"
names "$(J AetherionCore)" 'de/aetherion/core/network/CharacterHost.class' 'beforeSend' || need "the Core jar's CharacterHost has no beforeSend"
names "$(J AetherionItems)" 'de/aetherion/items/social/PartyService.class' 'form' || need "the Items jar's PartyService cannot form a party"
# the round's own files
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/surface.py" "$ST/hostfix.py" \
  || need "a bundle script is broken"
for f in lib.sh go.sh rollback.sh stage.sh prep.sh waitdone.sh; do bash -n "$ST/$f" || need "$f is broken"; done
[ -s "$ST/expected_missing.txt" ] || need "expected_missing.txt is empty"
[ -n "$(prev_sums)" ] || need "no jars.sha256 of the rounds $PREVS found (staging/<round> or backups/<round>) - cannot tell what is live"
[ -e "$BK/go.started" ] && [ "$MODE" != --dry ] && need "$BK/go.started exists (the round ran before?)"

# ---- the host: where the floors go, the proxy, ae-lib.sh, the panel, Takem
DD=$(dir_of mmod); ROOT=$(dirname "${DD:-/nonexistent}"); PXD=$(dir_of proxy)
[ -n "$DD" ] && [ -d "$DD/plugins/AetherionDungeons" ] || need "mmod: no server folder with AetherionDungeons"
grep -q "round deepsplit" "$OPS/ae-lib.sh" && need "ae-lib.sh already has this round's block (the round ran before?)"
for f in $FLOORS; do
  [ -e "$ROOT/$f" ] && need "$ROOT/$f exists already (the round ran before?)"
  [ -e "$ROOT/.$f.deepsplit" ] && need "a half-made copy .$f.deepsplit lies in the servers folder - look first"
done
DCFG="$DD/plugins/AetherionDungeons/config.yml"
grep -qE '^role: *"?dungeon' "$DCFG" || need "mmod's Dungeons config does not say role: dungeon"
grep -qE '^floors:' "$DCFG" && echo "  NOTE mmod's Dungeons config already has a floors: block (its servers line is set)"
TRANSFER=$(sed -n 's/^  shared-dir: *"\{0,1\}\([^"#]*\)"\{0,1\}.*/\1/p' "$DCFG" | head -1 | sed 's/ *$//')
[ -n "$TRANSFER" ] && [ -d "$TRANSFER" ] || need "mmod's Dungeons remote-transfer.shared-dir is not a folder"
DEEP="$(dirname "${TRANSFER:-/nonexistent}")/deep"
LVL=$(grep -aE '^level-name=' "$DD/server.properties" | head -1 | cut -d= -f2- | tr -d '\r')
[ -n "$LVL" ] && [ -d "$DD/$LVL" ] || need "mmod: its main world folder is not there"
[ -n "$PXD" ] && [ -f "$PXD/velocity.toml" ] || need "proxy: no velocity.toml"
grep -qE '^\s*"?mmo-d"?\s*=' "$PXD/velocity.toml" || need "velocity.toml has no mmo-d entry"
grep -qE '^\s*"?mmo-d[123]"?\s*=' "$PXD/velocity.toml" && need "velocity.toml already names a floor server"
[ -f "$HELM_APP/helm.json" ] || need "no $HELM_APP/helm.json"
grep -qE '^POWER_IDS=\(.*\bmmod\b' "$HELM_APP/bin/helm-ctl" || need "helm-ctl has no POWER_IDS line with mmod"
# every server.properties the ports must stay clear of
PROPS=$(ls "$ROOT"/*/server.properties /var/opt/minecraft/*/server.properties 2>/dev/null | sort -u)
PORTS=$(python3 "$ST/hostfix.py" ports 3 "$PXD/velocity.toml" $PROPS) || need "no free ports found: $PORTS"
echo "$PORTS" | grep -qE '^[0-9]+ [0-9]+$' || need "ports: $PORTS"
# ae-lib.sh with this round's block, tried in a shell of its own
TRY=$(mktemp)
cat "$OPS/ae-lib.sh" > "$TRY"; aelib_block "$ROOT" >> "$TRY"
echo "ae-lib.sh with this round's block:"
aelib_check "$TRY" "$ROOT" | nodir || need "ae-lib.sh with the new block is not right (AELIB_BAD above)"
rm -f "$TRY"
echo "what mmod's floor copies get (its worlds and logs stay out):"
WORLDS=""
for w in "$DD"/*/; do w=${w%/}; [ -f "$w/level.dat" ] || [ -d "$w/region" ] && WORLDS="$WORLDS $(basename "$w")"; done
COPY_MB=$(( $(mb "$DD") - $(for w in $WORLDS logs crash-reports; do mb "$DD/$w"; done | awk '{s+=$1} END {print s+0}') ))
echo "  worlds left out:$WORLDS; about $COPY_MB MB per floor; datapacks: $(ls "$DD/$LVL/datapacks" 2>/dev/null | tr '\n' ' ')"
FREE_MB=$(df -Pm "$ROOT" | awk 'NR==2{print $4}')
[ "${FREE_MB:-0}" -gt $(( COPY_MB * 3 + 4096 )) ] || need "only ${FREE_MB:-?} MB free on the servers' disk"
echo "  disk free ${FREE_MB} MB; memory: $(free -m | awk '/^Mem:/{print "total "$2" MB, available "$7" MB"}')"
echo "Takem Titans (goes):"
[ -f "$TK_UNIT" ] && echo "  unit $(basename "$TK_UNIT"): $(systemctl is-active "$(basename "$TK_UNIT")" 2>/dev/null) / $(systemctl is-enabled "$(basename "$TK_UNIT")" 2>/dev/null)"
for t in $TK_DIRS; do [ -e "$t" ] && echo "  $t $(mb "$t") MB"; done
command -v ufw > /dev/null && ufw status 2>/dev/null | grep -i takem | san | sed 's/^/  firewall: /'
id takem > /dev/null 2>&1 && echo "  user takem (home $(getent passwd takem | cut -d: -f6))"
grep -q '"takemtitans"' "$HELM_APP/helm.json" && echo "  panel entry takemtitans"
pgrep -u takem > /dev/null 2>&1 && need "user takem still runs processes"
echo "lists of servers in the ops scripts (the floors join where mmor and mmod stand together):"
for s in ae-watchdog.sh ae-health.sh; do [ -f "$OPS/$s" ] && python3 "$ST/hostfix.py" lists "$OPS/$s" | san; done
grep -q 'server.properties' "$OPS/ae-rcon.py" && echo "ae-rcon.py reads server.properties (reaches the floors)" || echo "  NOTE ae-rcon.py does not read server.properties: rcon may not reach the floors (a stop then waits and kills)"
echo "not touched: survival $(for x in $(java_all "$(dir_of survival)"); do heap "$x"; done)| surv-stage $(for x in $(java_all "$(dir_of surv-stage)"); do heap "$x"; done)"

# ---- every backend that exists: running, each of the round's jars it loads exactly once and still a recent round's
declare -A LIVE TODO PLS SURF
SURF_TXT=$(mktemp)
for a in $ORDER; do
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$d/plugins" ] || { need "$a server dir not resolved"; continue; }
  n=$(java_all "$d" | grep -c .)
  [ "$n" = 1 ] || need "$a: $n java processes (expected 1)"
  PLS[$a]=$(plugins_of "$a")
  [ -n "$(jars_named "$d" AetherionCore)" ] || need "$a loads no AetherionCore"
  TODO[$a]=0
  for pl in ${PLS[$a]}; do
    js=$(jars_named "$d" "$pl")
    c=$(printf '%s' "$js" | grep -c .)
    [ "$c" = 1 ] || { need "$a has $c $pl jars ($(echo $js))"; continue; }
    LIVE[$a.$pl]=$js
    s=$(short "$d/plugins/$js")
    if [ "$s" != "${NEW[$pl]:-}" ]; then
      TODO[$a]=1
      prev_round "$pl" "$(full "$d/plugins/$js")" > /dev/null \
        || need "$a $pl live $s is not a jar any recent round deployed ($PREVS) - changed by hand? look first"
    fi
    k="$pl.$s"
    if [ -z "${SURF[$k]:-}" ]; then
      SURF[$k]=1
      out=$(python3 "$ST/surface.py" "$d/plugins/$js" "$(new_jar "$pl")" "$ST/expected_missing.txt" 2>&1)
      first=$(echo "$out" | head -1)
      echo "  surface $pl live $s: $first" >> "$SURF_TXT"
      echo "$out" | grep '^!!' | sed "s/^!! /!! $pl live $s: /" >> "$SURF_TXT"
      if [ "$s" != "${NEW[$pl]:-}" ]; then
        re="^MISSING [0-9]+ = [0-9]+ expected \+ 0 removed earlier in main \+ [0-9]+ anonymous;"
        [[ "$first" =~ $re ]] || echo "!! $pl live $s: expected \"MISSING <n> = <k> expected + 0 removed earlier in main + <m> anonymous;\"" >> "$SURF_TXT"
      fi
    fi
  done
  for j in "$d"/plugins/*.jar; do
    pn=$(plugname "$j")
    [[ " $ALL_PLUGINS " == *" $pn "* ]] && continue
    for dep in $(plugdeps "$j"); do
      [[ " $ALL_PLUGINS " == *" $dep "* ]] && need "$a: $pn ($(basename "$j")) leans on $dep and is not built in this round"
    done
  done
done
TODO[mmod]=1
grep -q '^!!' "$SURF_TXT" && fail=1
busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|brand\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
  | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$(readlink -f "$ST")" ] || [ "$pid" = "$$" ] || echo "$pid $rest"; done)
[ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
cat "$SURF_TXT"; rm -f "$SURF_TXT"
[ "$fail" = 0 ] || { echo "!! preflight failed - nothing touched"; exit 1; }
echo "preflight ok $(date +%T)"
for pl in $ALL_PLUGINS; do echo "  new $pl ${NEW[$pl]}"; done
for a in $ORDER; do
  d=$(dir_of "$a"); line=""
  for pl in ${PLS[$a]}; do line="$line ${pl#Aetherion}=$(short "$d/plugins/${LIVE[$a.$pl]}")"; done
  x=$(java_of "$d"); echo "  $a:$line | heap now $(heap "$x")-> $(ram_of "$a" | sed 's/^/-Xms/; s/ / -Xmx/') | $(players "$a")"
done
i=0; for f in $FLOORS; do i=$((i + 1)); set -- $(echo "$PORTS" | sed -n "${i}p"); echo "  new $f ($(vname "$f")): ports picked, heap $(ram_of "$f" | sed 's/^/-Xms/; s/ / -Xmx/')"; done
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

mkdir -p "$BK/host"; cp "$ST/SHA256SUMS" "$ST/jars.sha256" "$BK/"; date '+%F %T' > "$BK/go.started"
cp -p "$OPS/ae-lib.sh" "$PXD/velocity.toml" "$HELM_APP/helm.json" "$HELM_APP/bin/helm-ctl" "$BK/host/"
for s in ae-watchdog.sh ae-health.sh; do [ -f "$OPS/$s" ] && cp -p "$OPS/$s" "$BK/host/"; done
mkdir -p "$BK/mmod-config"; cp -p "$DCFG" "$BK/mmod-config/dungeons-config.yml"
declare -A RESULT ERRS

# ------------------------------------------------------------------ 1. one chat line on every server
NOTICED=0
echo "=== chat notice on every server $(date +%T)"
for a in $ORDER; do notice "$a"; done
[ "$NOTICED" = 0 ] || sleep 5

# ------------------------------------------------------------------ 2. Takem Titans leaves the host
echo "=== Takem Titans $(date +%T)"
U=$(basename "$TK_UNIT")
if [ -f "$TK_UNIT" ]; then
  systemctl stop "$U" 2>&1 | head -2; systemctl disable "$U" 2>&1 | head -2
  rm -f "$TK_UNIT"; systemctl daemon-reload 2>&1 | head -2
  echo "  service $U stopped, disabled, unit file deleted"
fi
if command -v ufw > /dev/null; then
  for n in $(ufw status numbered 2>/dev/null | grep -i takem | sed -n 's/^\[ *\([0-9]*\)\].*/\1/p' | sort -rn); do
    ufw --force delete "$n" > /dev/null 2>&1 && echo "  firewall rule $n (Takem Titans) deleted"
  done
fi
for t in $TK_DIRS; do [ -e "$t" ] && rm -rf "${t:?}" && echo "  $t deleted"; done
if id takem > /dev/null 2>&1; then
  h=$(getent passwd takem | cut -d: -f6)
  case "$h" in /opt/takemtitans*|/nonexistent|"") userdel takem 2>&1 | head -1; echo "  user takem deleted" ;;
    *) echo "  NOTE user takem has home $h - left" ;; esac
fi
rm -f "$OPS/state/takemtitans.stopped" "$OPS/state/takemtitans.restarts"

# ------------------------------------------------------------------ 3. ae-lib.sh: the floors and the heap
echo "=== ae-lib.sh $(date +%T)"
for f in $FLOORS; do mkdir -p "$OPS/state"; touch "$OPS/state/$f.stopped"; done
aelib_block "$ROOT" >> "$OPS/ae-lib.sh"
if ! aelib_check "$OPS/ae-lib.sh" "$ROOT" | nodir; then
  cp -p "$BK/host/ae-lib.sh" "$OPS/ae-lib.sh"
  echo "!! ae-lib.sh with the block is not right - the old one is back; no server touched (Takem is gone)"
  echo "ALL DONE $(date +%T)"; exit 1
fi
. "$OPS/ae-lib.sh"

# ------------------------------------------------------------------ 4. mmo-d down, the floors copied from it, mmo-d up
# proof <alias> <dir> <inode> <lines>: what this start itself says (only printed, never a rollback)
proof() {
  local a=$1 d=$2 B pl
  B=$(mktemp)
  boot_log "$d" "$3" "$4" > "$B"
  for pl in $(plugins_of "$a"); do
    case "$pl" in
      AetherionDungeons)
        grep -E 'Dungeon role=|Floor [0-9]+: [0-9]+ rooms|Floor [0-9]+ runs on its own server|Floor [0-9]+ is hosted here|Floor [0-9]+ has no pool|The Undercroft (stands|was pasted)' "$B" \
          | sed 's/^\[[0-9:]* //' | nodir | san | cut -c1-220 | head -8 | sed 's/^/  proof: /' ;;
    esac
  done
  rm -f "$B"
}
# swap_jars <alias> <dir>: the round's jars in place of those it loads, the old ones into the backup
swap_jars() {
  local a=$1 p="$2/plugins" pl live
  mkdir -p "$BK/$a"
  for pl in ${PLS[$a]}; do
    live=${LIVE[$a.$pl]}
    if [ "$(short "$p/$live")" = "${NEW[$pl]}" ]; then echo "  $pl already ${NEW[$pl]}"; continue; fi
    [ -e "$BK/$a/$live" ] || cp -p "$p/$live" "$BK/$a/$live"
    cp "$(new_jar "$pl")" "$p/$live.$NAME-tmp" && chown --reference="$BK/$a/$live" "$p/$live.$NAME-tmp" \
      && chmod --reference="$BK/$a/$live" "$p/$live.$NAME-tmp" && mv -f "$p/$live.$NAME-tmp" "$p/$live"
    rm -f "$p/.paper-remapped/$live"
    echo "  $pl $(short "$BK/$a/$live") -> $(short "$p/$live")"
  done
}
# make_floor <alias> <n> <server port> <rcon port>: the copy of mmo-d's folder (mmo-d is down), set up as floor n
make_floor() {
  local f=$1 n=$2 gp=$3 rp=$4 T="$ROOT/.$1.deepsplit" F="$ROOT/$1" ex w pl j
  ex=(--exclude=./logs --exclude=./crash-reports --exclude=./debug --exclude='./*.log' --exclude='./*.log.gz'
      --exclude='./*/session.lock' --exclude=./plugins/spark/tmp --exclude=./plugins/spark/tmp-client
      --exclude=./plugins/FastAsyncWorldEdit/history --exclude=./plugins/FastAsyncWorldEdit/sessions
      --exclude=./plugins/FastAsyncWorldEdit/clipboard)
  for w in $WORLDS; do ex+=(--exclude="./$w"); done
  mkdir "$T" && chown --reference="$DD" "$T" && chmod --reference="$DD" "$T" || return 1
  ( cd "$DD" && tar -cf - "${ex[@]}" . ) | ( cd "$T" && tar -xpf - ) || { echo "!! $f: the copy failed"; return 1; }
  # a logs folder of its own (ae-start.sh writes the console into logs/latest.log)
  mkdir -p "$T/logs" && chown --reference="$DD/logs" "$T/logs" 2>/dev/null || chown --reference="$DD" "$T/logs"
  # and the log file itself, owned by the server's user: ae-start.sh writes its "=== START" line as root first, and a
  # latest.log root made keeps the server's java (run as that user) from writing it - it then never starts (2026-12-17)
  touch "$T/logs/latest.log" && chown --reference="$T/logs" "$T/logs/latest.log"
  # the main world: empty, void, mmo-d's datapacks (armour trims) in it
  mkdir -p "$T/deep" && chown --reference="$DD" "$T/deep"
  [ -d "$DD/$LVL/datapacks" ] && cp -a "$DD/$LVL/datapacks" "$T/deep/" && echo "  $f: datapacks $(ls "$T/deep/datapacks" | wc -l)"
  python3 "$ST/hostfix.py" props "$T/server.properties" "server-port=$gp" "query.port=$gp" "rcon.port=$rp" \
    "level-name=deep" "allow-nether=false" "motd=Aetherion Deep Floor $n" || return 1
  python3 "$ST/hostfix.py" bukkit "$T/bukkit.yml" deep || return 1
  for w in "$T"/plugins/Multiverse-Core/worlds*.yml; do python3 "$ST/hostfix.py" mvdrop "$w" $WORLDS || return 1; done
  [ -f "$T/plugins/Multiverse-Core/config.yml" ] && { python3 "$ST/hostfix.py" mvfirst "$T/plugins/Multiverse-Core/config.yml" deep || return 1; }
  # the plugins: Dungeons runs floor n, Core and the panel's agent know the server's name
  python3 "$ST/hostfix.py" yset "$T/plugins/AetherionDungeons/config.yml" role floor || return 1
  python3 "$ST/hostfix.py" yset "$T/plugins/AetherionDungeons/config.yml" floor.number "$n" || return 1
  python3 "$ST/hostfix.py" yset "$T/plugins/AetherionDungeons/config.yml" remote-transfer.this-server "\"$(vname "$f")\"" || return 1
  python3 "$ST/hostfix.py" yset "$T/plugins/AetherionCore/config.yml" network.this-server "\"$(vname "$f")\"" || return 1
  [ -f "$T/plugins/AetherionHelm/config.yml" ] && { python3 "$ST/hostfix.py" yset "$T/plugins/AetherionHelm/config.yml" server "'$f'" || return 1; }
  # Dungeons' own files from mmo-d that belong to the Undercroft: the records live in the shared folder now
  rm -f "$T/plugins/AetherionDungeons/records.yml"
  # the round's jars in place of mmo-d's old ones (the floors load what mmo-d loads)
  for pl in ${PLS[mmod]}; do
    j=${LIVE[mmod.$pl]}
    cp "$(new_jar "$pl")" "$T/plugins/$j" && chown --reference="$DD/plugins" "$T/plugins/$j" && rm -f "$T/plugins/.paper-remapped/$j"
  done
  chown -R --reference="$DD" "$T/deep"
  mv "$T" "$F" || return 1
  echo "  $f: $(mb "$F") MB, $(ls "$F/plugins" | grep -c '\.jar$') plugin jars, main world deep"
}

echo "=== mmod stop $(date +%T)"
D=$DD
clear_of_midnight mmod
stop_server mmod "$D" || { echo "!! mmod java still running after the stop - nothing changed there"; RESULT[mmod]="NOT TOUCHED (did not stop)"; echo "ALL DONE $(date +%T)"; exit 1; }
FLOORS_MADE=""
i=0
for f in $FLOORS; do
  i=$((i + 1)); set -- $(echo "$PORTS" | sed -n "${i}p")
  echo "=== $f made from mmod $(date +%T)"
  if make_floor "$f" "$i" "$1" "$2"; then FLOORS_MADE="$FLOORS_MADE $f"; else echo "!! $f could not be made - left out"; RESULT[$f]="NOT MADE"; rm -rf "${ROOT:?}/.$f.deepsplit"; fi
done
swap_jars mmod "$D"
# the Undercroft's server names the floors' servers (only those that were made; the others it runs itself)
SV=""; i=0; for f in $FLOORS; do i=$((i + 1)); [[ " $FLOORS_MADE " == *" $f "* ]] && SV="$SV${SV:+, }$i: \"$(vname "$f")\"" || SV="$SV${SV:+, }$i: \"\""; done
python3 "$ST/hostfix.py" yset "$DCFG" floors.servers "{$SV}"
mkdir -p "$DEEP" && chown --reference="$TRANSFER" "$DEEP" && chmod --reference="$TRANSFER" "$DEEP"
s=$(snap "$D")
echo "=== mmod start $(date +%T)"
start_server mmod "$D" || echo "!! no java for mmod after the start"
boot_check mmod "$D" $s
ERRS[mmod]=${BOOT_ERRS:-?}
if [ "$BOOT_OK" = 1 ]; then
  proof mmod "$D" $s; RESULT[mmod]=OK; echo "mmod OK $(date +%T)"
else
  echo "!! mmod did not come up right - its old jars and Dungeons config go back, the floors stay down"
  stop_server mmod "$D" || echo "!! mmod java still running"
  restore_server mmod "$D"; cp -p "$BK/mmod-config/dungeons-config.yml" "$DCFG"
  s=$(snap "$D"); start_server mmod "$D" || echo "!! no java for mmod after the rollback start"
  if wait_boot "$D" $s 240; then RESULT[mmod]="ROLLED BACK (old jars, floors on mmod)"; else RESULT[mmod]="DOWN - needs a hand"; fi
  for a in $ORDER; do echo "  $a: ${RESULT[$a]:-NOT TOUCHED (old jars, still running)}"; done
  echo "ALL DONE $(date +%T)"; exit 1
fi

# ------------------------------------------------------------------ 5. the floor servers start
for f in $FLOORS_MADE; do
  F="$ROOT/$f"; PLS[$f]=${PLS[mmod]}
  s=$(snap "$F")
  echo "=== $f start $(date +%T)"
  start_server "$f" "$F" || echo "!! no java for $f after the start"
  boot_check "$f" "$F" $s
  ERRS[$f]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then
    proof "$f" "$F" $s
    boot_log "$F" $s | grep -q "Dungeon role=floor floor=${f#mmod}" || echo "  NOTE $f: no \"Dungeon role=floor floor=${f#mmod}\" line"
    RESULT[$f]=OK; echo "$f OK $(date +%T)"
  else
    echo "!! $f did not come up right - it is stopped (the Undercroft shows its door as closed)"
    stop_server "$f" "$F" || echo "!! $f java still running"
    RESULT[$f]="DOWN (stopped; its door stays closed)"
  fi
done

# ------------------------------------------------------------------ 6. the other backends, one after the other
deploy_one() {
  local a=$1 d s
  d=$(dir_of "$a")
  clear_of_midnight "$a"
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running after the stop - nothing changed there"; RESULT[$a]="NOT TOUCHED (did not stop)"; return 1; }
  swap_jars "$a" "$d"
  s=$(snap "$d")
  echo "=== $a start $(date +%T)"
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  boot_check "$a" "$d" $s
  ERRS[$a]=${BOOT_ERRS:-?}
  if [ "$BOOT_OK" = 1 ]; then RESULT[$a]=OK; echo "$a OK $(date +%T)"; return 0; fi
  echo "!! $a did not come up right - its old jars go back"
  stop_server "$a" "$d" || echo "!! $a java still running"
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the rollback start"
  if wait_boot "$d" $s 240; then RESULT[$a]="ROLLED BACK (the old jars run)"; else RESULT[$a]="DOWN - needs a hand"; fi
  return 1
}
jars_on=1
for a in $ORDER; do
  [ "$a" = mmod ] && continue
  if [ "$jars_on" = 0 ]; then echo "=== $a: left as it was (a backend before it did not come up right)"; RESULT[$a]="NOT TOUCHED (old jars, still running)"; continue; fi
  deploy_one "$a" || jars_on=0
done

# ------------------------------------------------------------------ 7. the proxy learns the floors (restart)
echo "=== proxy $(date +%T)"
VP=""; i=0
for f in $FLOORS; do i=$((i + 1)); [[ " $FLOORS_MADE " == *" $f "* ]] || continue; set -- $(echo "$PORTS" | sed -n "${i}p"); VP="$VP $(vname "$f")=$1"; done
[ -n "$VP" ] && python3 "$ST/hostfix.py" velocity "$PXD/velocity.toml" mmo-d $VP | san
old=$(java_of "$PXD"); s=$(snap "$PXD")
if [ -n "$old" ]; then
  kill -15 "$old"
  for i in $(seq 1 60); do kill -0 "$old" 2>/dev/null || break; sleep 1; done
  kill -0 "$old" 2>/dev/null && { echo "!! the proxy did not stop within 60 s - kill -9"; kill -9 "$old"; sleep 2; }
fi
# a start loop around the proxy may bring it back by itself; else it is started here
for i in $(seq 1 15); do java_of "$PXD" > /dev/null && break; sleep 1; done
java_of "$PXD" > /dev/null || start_server proxy "$PXD" || echo "!! no java for the proxy"
if wait_boot "$PXD" $s 120; then
  RESULT[proxy]=OK; echo "proxy OK $(date +%T)"
  boot_log "$PXD" $s | grep -E '(ERROR|WARN)\]' | grep -iE 'server|toml|config' | san | cut -c1-200 | head -4
else
  RESULT[proxy]="no Done ( within 120 s - look"; echo "!! the proxy logged no Done ( within 120 s"
fi

# ------------------------------------------------------------------ 8. the Bridge panel and the watchdog lists
echo "=== Bridge panel $(date +%T)"
FT=$(mktemp); XT=$(mktemp)
i=0; for f in $FLOORS_MADE; do
  n=${f#mmod}; gp=$(sed -n 's/^server-port=\([0-9]*\).*/\1/p' "$ROOT/$f/server.properties" | head -1)
  printf '%s\tMMO-D%s\tDungeon-Ebene %s\t%s\t%s\t%s\n' "$f" "$n" "$n" "$gp" "$(ram_of "$f" | cut -d' ' -f2)" "$ROOT/$f" >> "$FT"
done
for a in $RAM_ALIASES; do echo "$a $(ram_of "$a" | cut -d' ' -f2)" >> "$XT"; done
python3 "$ST/hostfix.py" helm "$HELM_APP/helm.json" "$FT" "$XT" takemtitans | san
rm -f "$FT" "$XT"
sed -i -E '/^POWER_IDS=\(/{/mmod1/!s/(\(|[[:space:]])mmod([[:space:]]|\))/\1mmod mmod1 mmod2 mmod3\2/}' "$HELM_APP/bin/helm-ctl"
grep -E '^POWER_IDS=' "$HELM_APP/bin/helm-ctl" | sed 's/^/  helm-ctl /'
bash -n "$HELM_APP/bin/helm-ctl" || { cp -p "$BK/host/helm-ctl" "$HELM_APP/bin/helm-ctl"; echo "!! helm-ctl broken by the edit - old one back"; }
systemctl restart aetherion-helm 2>&1 | head -2
for i in $(seq 1 40); do curl -fsS http://127.0.0.1:8787/api/health > /dev/null 2>&1 && break; sleep 0.5; done
if curl -fsS http://127.0.0.1:8787/api/health > /dev/null 2>&1; then RESULT[panel]=OK; echo "  panel answers"; else RESULT[panel]="does not answer - look"; echo "!! the panel does not answer"; fi
for sc in ae-watchdog.sh ae-health.sh; do
  [ -f "$OPS/$sc" ] || continue
  python3 "$ST/hostfix.py" lists "$OPS/$sc" --write | san
  bash -n "$OPS/$sc" || { cp -p "$BK/host/$sc" "$OPS/$sc"; echo "!! $sc broken by the edit - old one back"; }
done

# ------------------------------------------------------------------ 9. what runs now
echo "=== after the round $(date +%T)"
for a in $ORDER $FLOORS_MADE; do
  d=$(dir_of "$a"); line=""
  for pl in $ALL_PLUGINS; do
    for j in $(jars_named "$d" "$pl"); do line="$line ${pl#Aetherion}=$(short "$d/plugins/$j")"; done
  done
  echo "--- $a:$line | ${ERRS[$a]:-not restarted}"
done
echo "=== heap and memory $(date +%T)"
for a in $ORDER $FLOORS_MADE proxy survival surv-stage; do
  d=$(dir_of "$a"); [ -n "$d" ] || continue
  for x in $(java_all "$d"); do echo "  $a: $(heap "$x")rss $(rss "$x") MB"; done
done
free -m | awk '/^Mem:/{print "  memory: total "$2" MB, used "$3" MB, available "$7" MB"}'
for n in 1 2 3; do [ -f "$DEEP/floors/floor$n.yml" ] && echo "  floor $n state: $(tr '\n' ' ' < "$DEEP/floors/floor$n.yml" | cut -c1-160)"; done
echo "=== summary $(date +%T)"
echo "  pack: unchanged (not part of this round)"
for a in $ORDER $FLOORS proxy panel; do echo "  $a: ${RESULT[$a]:-?}"; done
echo "backup: $(du -sh "$BK" 2>/dev/null | cut -f1) in backups/$NAME"
echo "ALL DONE $(date +%T)"
