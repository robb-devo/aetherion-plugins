#!/bin/bash
# stage.sh [--go] (round playtestfix1)
# jars.sha256 (written on the PC from the built jars: "<sha256>  <Plugin>.jar", one line per plugin of ALL_PLUGINS)
# is tidied (line ends, a byte order mark, upper case), then go.sh --dry checks the staged jars against it. With
# --go and a clean dry run, go.sh starts in the background (go.log; it keeps running if this connection drops) and
# waitdone.sh follows it.
set -u
ST=$(cd "$(dirname "$0")" && pwd)
cd "$ST" || exit 1
. "$ST/lib.sh"
GO=0
for arg in "$@"; do
  case "$arg" in
    --go) GO=1 ;;
    *) echo "usage: stage.sh [--go]"; exit 2 ;;
  esac
done
if [ -f "$ST/jars.sha256" ]; then
  python3 - "$ST/jars.sha256" <<'PY'
import re, sys
p = sys.argv[1]
raw = open(p, "rb").read()
for bom in (b"\xef\xbb\xbf", b"\xff\xfe", b"\xfe\xff"):
    if raw.startswith(bom):
        raw = raw[len(bom):]
text = raw.replace(b"\x00", b"").decode("ascii", "replace")
out = []
for line in text.splitlines():
    m = re.match(r"\s*([0-9A-Fa-f]{64})\s+\*?(\S+\.jar)\s*$", line)
    if m:
        out.append("%s  %s" % (m.group(1).lower(), m.group(2).replace("\\", "/").rsplit("/", 1)[-1]))
open(p, "w", newline="\n").write("\n".join(out) + ("\n" if out else ""))
PY
fi
bash "$ST/go.sh" --dry 2>&1 | san
[ "${PIPESTATUS[0]}" = 0 ] || { echo "STAGE: the dry run failed - nothing started"; exit 1; }
[ "$GO" = 1 ] || { echo "STAGE: dry run only"; exit 0; }
[ -e "$ST/go.log" ] && { echo "STAGE: go.log exists already (go.sh ran before?) - nothing started"; exit 1; }
setsid nohup bash "$ST/go.sh" > "$ST/go.log" 2>&1 < /dev/null &
echo "STAGE: go.sh started $(date +%T)"
exec bash "$ST/waitdone.sh" 3000
