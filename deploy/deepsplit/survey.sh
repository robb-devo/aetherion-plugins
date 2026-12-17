#!/bin/bash
# survey.sh (round deepsplit): READ ONLY. What the floor servers round needs to know about the host before it is
# written: memory, every server's heap, how servers are named, started and watched, the proxy's server list, mmo-d's
# folder (the floor servers are copies of it), the shared folders, Takem Titans, the survival server's start, the
# Bridge's server list. Nothing is changed, nothing started or stopped. Ports, addresses, urls, ids and secrets are
# masked in everything it prints.
set +e
OPS=/root/aetherion-ops
. "$OPS/ae-lib.sh" 2>/dev/null
san() {
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)"]*#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#([:=" ])[0-9]{4,5}([^0-9.]|$)#\1<port>\2#g;
          s#((secret|password|pass|token|key|forwarding)[a-z_-]*[" ]*[:=][ "]*)[^ ,"]+#\1<masked>#Ig'
}
h() { printf '\n===== %s\n' "$*"; }

h "host"
uptime | san; nproc; free -m; df -h / | tail -1
java -version 2>&1 | head -1

h "java processes (cwd, user, rss MB, heap flags)"
for p in $(pgrep -x java); do
  cwd=$(readlink -f /proc/$p/cwd)
  rss=$(awk '/VmRSS/{print int($2/1024)}' /proc/$p/status)
  user=$(ps -o user= -p $p)
  flags=$(tr '\0' ' ' < /proc/$p/cmdline | grep -oE -- '-X(ms|mx)[0-9]+[GgMm]|-jar [^ ]+' | tr '\n' ' ')
  up=$(ps -o etime= -p $p | tr -d ' ')
  echo "$p | $cwd | $user | ${rss}MB | $flags | up $up"
done

h "ae-lib.sh"
san < "$OPS/ae-lib.sh"
h "ae-start.sh"
san < "$OPS/ae-start.sh"
h "ae-stop.sh"
san < "$OPS/ae-stop.sh" | head -80
h "ops folder"
ls -la "$OPS" | san
ls "$OPS/state" 2>/dev/null | head -40
ls -t "$OPS/staging" 2>/dev/null | head -12

h "aliases -> folders, heap"
for a in proxy hub mmot mmor mmod mmoc mmoi mmom mmod1 mmod2 mmod3 survival vanilla takem; do
  d=$(ae_resolve "$a" 2>/dev/null)
  f=$(ae_java_flags "$a" 2>/dev/null | grep -oE -- '-X(ms|mx)[0-9]+[GgMm]' | tr '\n' ' ')
  echo "$a -> ${d:-?} | $f"
done
type ae_java_flags 2>/dev/null | san | head -60

h "cron"
ls -la /etc/cron.d | san
for f in /etc/cron.d/*; do echo "--- $f"; san < "$f" | grep -v '^#' | grep -v '^$'; done
crontab -l 2>/dev/null | grep -v '^#' | san
h "systemd units (minecraft-ish)"
systemctl list-units --all --no-pager 2>/dev/null | grep -iE 'mc|minecraft|takem|vanilla|survival|aether|helm|paper|velocity' | san
systemctl list-unit-files --no-pager 2>/dev/null | grep -iE 'takem|vanilla|survival|minecraft' | san
for u in takemtitans; do
  echo "--- $u: enabled=$(systemctl is-enabled $u 2>&1) active=$(systemctl is-active $u 2>&1)"
  systemctl cat $u 2>/dev/null | san | head -30
done
du -sh /opt/takemtitans 2>/dev/null
ls /opt 2>/dev/null

h "survival server: how it starts"
SV=/var/opt/minecraft/Vanilla
ls -la "$SV" 2>/dev/null | san | head -40
grep -lE -- '-Xmx' "$SV"/*.sh "$SV"/*.txt "$SV"/start* /usr/local/bin/* /root/*.sh "$OPS"/*.sh 2>/dev/null
for f in $(grep -lE -- '-Xmx' "$SV"/*.sh "$SV"/start* /usr/local/bin/* /root/*.sh 2>/dev/null); do echo "--- $f"; grep -nE -- '-Xm[sx]|java ' "$f" | san; done
command -v vanilla-befehl && san < "$(command -v vanilla-befehl)" | head -30

h "proxy"
PX=$(ae_resolve proxy 2>/dev/null)
echo "dir $PX"
ls "$PX" | head -30
sed -n '/^\[servers\]/,/^\[forced-hosts\]/p' "$PX/velocity.toml" | san
sed -n '/^\[forced-hosts\]/,/^\[/p' "$PX/velocity.toml" | san | head -12
grep -nE '^(player-info-forwarding-mode|bind|online-mode|forwarding-secret-file)' "$PX/velocity.toml" | san
ls "$PX/plugins" | san
ls -la "$PX"/*.sh 2>/dev/null | san; for f in "$PX"/*.sh; do echo "--- $f"; san < "$f" | head -30; done

h "mmo-d folder"
D=$(ae_resolve mmod 2>/dev/null)
echo "dir $D owner $(stat -c %U:%G "$D")"
ls -la "$D" | san
du -sh "$D" 2>/dev/null
for w in "$D"/*/; do [ -f "$w/level.dat" ] && echo "world $(basename "$w") $(du -sm "$w" | cut -f1) MB"; done
echo "--- plugins"
ls -la "$D/plugins" | san
echo "--- server.properties"
grep -vE '^#' "$D/server.properties" | sed -E 's/^(rcon\.password|server-ip|server-port|rcon\.port|query\.port)=.+$/\1=<masked>/' | san
echo "--- bukkit.yml worlds/settings"
sed -n '/^settings:/,/^[a-z]/p' "$D/bukkit.yml" | head -20 | san
sed -n '/^worlds:/,$p' "$D/bukkit.yml" | san
echo "--- paper-global proxies"
sed -n '/^proxies:/,/^[a-z]/p' "$D/config/paper-global.yml" 2>/dev/null | san
echo "--- spigot.yml bungeecord / settings"
grep -nE 'bungeecord|restart-on-crash|restart-script' "$D/spigot.yml" | san
echo "--- Multiverse worlds"
for f in "$D"/plugins/Multiverse-Core/worlds*.yml; do echo "$f"; grep -E "^  [A-Za-z0-9_'-]+:$|^[A-Za-z0-9_'-]+:$" "$f" | head -20; done
echo "--- files that name mmo-d / mmod (configs only)"
grep -rIlE --include=*.yml --include=*.yaml --include=*.properties --include=*.toml --include=*.json --include=*.conf --include=*.txt \
  -e 'mmo-d' -e 'mmod' "$D" 2>/dev/null | grep -vE '/(logs|world[^/]*|deep_[^/]*|aedun_[^/]*|cache|libraries|versions)/' | head -40
for f in $(grep -rIlE --include=*.yml --include=*.properties --include=*.toml --include=*.json -e 'mmo-d' -e 'mmod' "$D" 2>/dev/null \
    | grep -vE '/(logs|world[^/]*|deep_[^/]*|aedun_[^/]*|cache|libraries|versions|playerdata|transfer[^/]*)/' | head -25); do
  echo "--- $f"; grep -nE 'mmo-d|mmod' "$f" | head -6 | san
done
echo "--- AetherionDungeons config (role, remote-transfer, floors)"
sed -n '1,40p' "$D/plugins/AetherionDungeons/config.yml" | grep -vE '^\s*#' | san
echo "--- AetherionCore network/wipe keys"
grep -nE '^\s*(network|this-server|shared-dir|dungeon-server|main-server|wipe|servers|character|host):?' "$D/plugins/AetherionCore/config.yml" | san | head -30
sed -n '/^network:/,/^[a-z]/p' "$D/plugins/AetherionCore/config.yml" | san | head -40
sed -n '/^wipe:/,/^[a-z]/p' "$D/plugins/AetherionCore/config.yml" | san | head -20
echo "--- data folders of the plugins (size)"
du -sh "$D"/plugins/*/ 2>/dev/null | sort -h | tail -30
echo "--- where the characters travel (shared transfer folder)"
SH=$(grep -E '^\s*shared-dir:' "$D/plugins/AetherionDungeons/config.yml" | head -1 | sed -E 's/.*shared-dir:\s*//; s/"//g')
echo "dungeons shared-dir: $SH"
[ -n "$SH" ] && ls -la "$(dirname "$SH")" | san && stat -c '%U:%G %a' "$SH"
echo "--- start script of mmo-d (if any)"
ls "$D"/*.sh 2>/dev/null; for f in "$D"/*.sh; do echo "--- $f"; san < "$f" | head -20; done

h "other servers' folders (siblings)"
ls -la "$(dirname "$D")" | san

h "every backend's listen address kind and server.properties port key present"
for a in hub mmot mmor mmod mmoc mmoi mmom; do
  d=$(ae_resolve "$a" 2>/dev/null); [ -n "$d" ] || continue
  ip=$(grep -E '^server-ip=' "$d/server.properties" | cut -d= -f2-)
  echo "$a server-ip=$( [ -z "$ip" ] && echo '(empty = all)' || echo '<set>') rcon=$(grep -E '^enable-rcon=' "$d/server.properties" | cut -d= -f2-)"
done
h "firewall"
(command -v ufw >/dev/null && ufw status verbose 2>/dev/null | san | head -40) || true
iptables -S 2>/dev/null | san | head -40
nft list ruleset 2>/dev/null | san | head -60
h "listening java sockets (address kind only)"
ss -ltnp 2>/dev/null | grep java | awk '{print $4, $6}' | sed -E 's#^(0\.0\.0\.0|\*|\[::\]):[0-9]+#ANY#; s#^127\.0\.0\.1:[0-9]+#LOCAL#' | sed -E 's/pid=([0-9]+)/pid=\1/' | san

h "Bridge (Helm) server list"
python3 - <<'PY'
import json
try:
    c = json.load(open("/opt/aetherion-helm/helm.json"))
except Exception as e:
    print("no helm.json:", e); raise SystemExit
for s in c.get("servers", []):
    print(s.get("id"), "|", s.get("name"), "|", s.get("role"), "|", s.get("kind"), "| xmx", s.get("xmx"), "|", s.get("dir"))
print("keys:", sorted(k for k in c.keys()))
PY
grep -n 'POWER_IDS' /opt/aetherion-helm/bin/helm-ctl 2>/dev/null
systemctl is-active aetherion-helm

h "backups"
ls /var/backups/aetherion 2>/dev/null | head; ls /var/backups/aetherion/snapshots 2>/dev/null | tail -3
grep -rlE 'snapshots|backup' /etc/cron.d "$OPS"/*.sh 2>/dev/null | head
h "end"
