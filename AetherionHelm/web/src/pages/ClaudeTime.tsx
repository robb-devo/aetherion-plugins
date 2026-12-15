// "Claude Time": how many hours Robb spends with Claude on this PC, and the Discord status "Working in Claude".
// The numbers come from the Windows app (desktop/usage): it counts from the day it was installed, and estimates the
// days before from time stamps in local files. The page only shows them; nothing here leaves the PC.
import { useCallback, useEffect, useMemo, useState } from "react";
import { Clock, Gamepad2, History, Info, Laptop, RefreshCw } from "lucide-react";
import { Badge, Banner, Button, Card, CardHead, Empty, Field, PageHead, Segmented, Skeleton, Stat, Switch, cx } from "../components/ui";
import { day, dayShort, wday } from "../lib/format";
import { toast } from "../lib/toast";
import "../styles/claude-time.css";

interface DaySeconds {
  [day: string]: number;
}
interface Spread {
  days: DaySeconds;
  first: number | null;
  last: number | null;
}
interface Stats {
  now: number;
  tracked: { since: number; days: Record<string, { open: number; used: number }> };
  history: null | { app: Spread; code: Spread; scannedAt: number | null; files: { app: number; code: number } };
  scanning: null | { done: number; total: number };
  live: { open: boolean; front: boolean; away: boolean; startedAt: number; at: number };
  counting?: { ok: boolean; error: string };
  discord: { state: "off" | "searching" | "connected"; user: string | null; showing: boolean; on: boolean; appId: string; defaultApp: boolean };
}
interface UsageApi {
  stats: () => Promise<Stats | null>;
  rescan: () => Promise<unknown>;
  set: (s: { discord?: boolean; appId?: string }) => Promise<unknown>;
}

const usageApi = (): UsageApi | undefined => (window as unknown as { lullvaneAI?: { usage?: UsageApi } }).lullvaneAI?.usage;
const hasBridge = () => !!(window as unknown as { lullvaneAI?: unknown }).lullvaneAI;

const keyOf = (ms: number) => {
  const d = new Date(ms);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};
const DAY = 86_400_000;

/** 4500 → "1 h 15 min", 1200 → "20 min" */
export function hours(sec: number) {
  const m = Math.round(sec / 60);
  if (m < 1) return "0 min";
  const h = Math.floor(m / 60);
  return h ? `${h} h${m % 60 ? ` ${m % 60} min` : ""}` : `${m} min`;
}
const hoursShort = (sec: number) => (sec >= 36_000 ? `${Math.round(sec / 3600)} h` : sec >= 3600 ? `${(sec / 3600).toFixed(1)} h` : `${Math.round(sec / 60)} min`);

interface DayRow {
  key: string;
  ms: number;
  sec: number;
  kind: "measured" | "estimated" | "none";
  open: number;
  code: number;
}

/** one row per day: counted by the Bridge where it ran, estimated from the logs before that */
function buildDays(s: Stats, count: number): DayRow[] {
  const sinceKey = keyOf(s.tracked.since);
  const rows: DayRow[] = [];
  const today = new Date(s.now);
  today.setHours(12, 0, 0, 0);
  for (let i = count - 1; i >= 0; i--) {
    const ms = today.getTime() - i * DAY;
    const k = keyOf(ms);
    const t = s.tracked.days[k];
    const est = s.history?.app.days[k] ?? 0;
    const code = s.history?.code.days[k] ?? 0;
    let row: DayRow;
    if (k > sinceKey) row = { key: k, ms, sec: t?.used ?? 0, kind: t ? "measured" : "none", open: t?.open ?? 0, code };
    else if (k === sinceKey) {
      // the install day: the logs may know the hours before the Bridge started counting
      const used = t?.used ?? 0;
      row = est > used ? { key: k, ms, sec: est, kind: "estimated", open: t?.open ?? 0, code } : { key: k, ms, sec: used, kind: t ? "measured" : "none", open: t?.open ?? 0, code };
    } else row = { key: k, ms, sec: est, kind: est ? "estimated" : "none", open: 0, code };
    rows.push(row);
  }
  return rows;
}

function sum(rows: DayRow[]) {
  return rows.reduce((a, r) => a + r.sec, 0);
}

export function ClaudeTime() {
  const api = usageApi();
  const [s, setS] = useState<Stats | null>(null);
  const [range, setRange] = useState<"30" | "90">("30");
  const load = useCallback(() => api?.stats().then((v) => v && setS(v)).catch(() => {}), [api]);
  useEffect(() => {
    load();
    const t = setInterval(load, 15_000);
    return () => clearInterval(t);
  }, [load]);

  if (!api) {
    return (
      <div className="page">
        <PageHead title="Claude Time" sub="How many hours you spend with Claude on this PC." />
        <Card>
          <Empty
            icon={<Laptop />}
            title={hasBridge() ? "Needs the new Bridge app" : "Only in the Windows app"}
            text={hasBridge() ? "This page needs the latest Bridge app on your PC. It counts there, so it appears after the next app update." : "Claude Time is counted by the Bridge app on your PC. Open this page there."}
          />
        </Card>
      </div>
    );
  }
  if (!s) {
    return (
      <div className="page">
        <PageHead title="Claude Time" sub="How many hours you spend with Claude on this PC." />
        <div className="grid g4">{[0, 1, 2, 3].map((i) => <Card key={i}><Skeleton h={70} /></Card>)}</div>
      </div>
    );
  }
  return <Loaded s={s} api={api} range={range} setRange={setRange} reload={load} />;
}

function Loaded({ s, api, range, setRange, reload }: { s: Stats; api: UsageApi; range: "30" | "90"; setRange: (v: "30" | "90") => void; reload: () => void }) {
  const all = useMemo(() => {
    const first = Math.min(s.tracked.since, s.history?.app.first ?? Infinity, s.history?.code.first ?? Infinity);
    const n = Math.max(1, Math.ceil((s.now - first) / DAY) + 1);
    return buildDays(s, Math.min(n, 3650));
  }, [s]);
  const last = (n: number) => all.slice(-n);
  const today = all[all.length - 1];
  const week = last(7);
  const month = last(30);
  const anyEstimated = (rows: DayRow[]) => rows.some((r) => r.kind === "estimated" && r.sec > 0);
  const tag = (rows: DayRow[]) => (anyEstimated(rows) ? <Badge tone="orange" outline>partly estimated</Badge> : <Badge tone="green" outline>measured</Badge>);
  const oldest = all.find((r) => r.sec > 0);
  const [busy, setBusy] = useState(false);

  const rescan = async () => {
    setBusy(true);
    try {
      await api.rescan();
      await reload();
      toast("Logs read again");
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="page claude-time">
      <PageHead
        title="Claude Time"
        sub="How many hours you spend with Claude on this PC."
        actions={
          <Button icon={<RefreshCw />} busy={busy || !!s.scanning} onClick={rescan}>
            Read logs again
          </Button>
        }
      />

      <LiveLine s={s} />

      <div className="grid g4" style={{ marginTop: 16 }}>
        <Card>
          <Stat icon={<Clock />} label="Today" value={hours(today.sec)} hint={tag([today])} />
        </Card>
        <Card>
          <Stat label="Last 7 days" value={hours(sum(week))} hint={tag(week)} />
        </Card>
        <Card>
          <Stat label="Last 30 days" value={hours(sum(month))} hint={tag(month)} />
        </Card>
        <Card>
          <Stat label="All on this PC" value={hours(sum(all))} hint={oldest ? <span className="small muted">since {day(oldest.ms)}</span> : <span className="small muted">nothing yet</span>} />
        </Card>
      </div>

      <Card style={{ marginTop: 16 }}>
        <CardHead
          title="Hours per day"
          icon={<History />}
          right={<Segmented size="sm" value={range} onChange={setRange} options={[{ value: "30", label: "30 days" }, { value: "90", label: "90 days" }]} />}
        />
        <DayBars rows={last(Number(range))} />
      </Card>

      <div className="grid g2" style={{ marginTop: 16 }}>
        <DiscordCard s={s} api={api} reload={reload} today={today.sec} />
        <HowCard s={s} all={all} />
      </div>
    </div>
  );
}

function LiveLine({ s }: { s: Stats }) {
  const [, tick] = useState(0);
  useEffect(() => {
    const t = setInterval(() => tick((n) => n + 1), 1000);
    return () => clearInterval(t);
  }, []);
  const l = s.live;
  const fresh = l.at && Date.now() - l.at < 90_000;
  let text = "Waiting for the first check…";
  let tone = "";
  if (s.counting && !s.counting.ok) {
    text = "Counting does not work in this app build. Only the estimate from the logs is shown.";
    tone = "red";
  } else if (fresh && l.open) {
    const since = l.startedAt ? hours((Date.now() - l.startedAt) / 1000) : "";
    text = l.front && !l.away ? `Claude is open and in front${since ? ` · open for ${since}` : ""}. Counting.` : `Claude is open${since ? ` (${since})` : ""}, ${l.away ? "but nobody is at the PC" : "but another window is in front"}. Not counted as use right now.`;
    tone = l.front && !l.away ? "green" : "orange";
  } else if (fresh) text = "Claude is closed.";
  return (
    <div className="ct-live">
      <span className={cx("dot", tone)} />
      <span>{text}</span>
    </div>
  );
}

function DayBars({ rows }: { rows: DayRow[] }) {
  const [hover, setHover] = useState<number | null>(null);
  const max = Math.max(3600, ...rows.map((r) => r.sec));
  const stepH = max > 10 * 3600 ? 4 : max > 4 * 3600 ? 2 : 1;
  const top = Math.ceil(max / 3600 / stepH) * stepH;
  const ticks = Array.from({ length: top / stepH + 1 }, (_, i) => i * stepH);
  const labelEvery = rows.length > 40 ? 14 : 7;
  const h = hover != null ? rows[hover] : null;
  if (!rows.some((r) => r.sec > 0)) return <Empty icon={<History />} title="No hours yet" text="Counting started. Hours show up here as you use Claude." />;
  return (
    <div className="ct-chart">
      <div className="ct-legend">
        <span><i className="sw measured" /> Measured by the Bridge</span>
        <span><i className="sw estimated" /> Estimated from the Claude app's logs</span>
      </div>
      <div className="ct-plot">
        <div className="ct-y">
          {ticks.map((t) => (
            <span key={t} style={{ bottom: `${(t / top) * 100}%` }}>{t} h</span>
          ))}
        </div>
        <div className="ct-area" onMouseLeave={() => setHover(null)}>
          {ticks.map((t) => (
            <div key={t} className="ct-grid" style={{ bottom: `${(t / top) * 100}%` }} />
          ))}
          <div className="ct-bars">
            {rows.map((r, i) => (
              <div key={r.key} className={cx("ct-col", hover === i && "hot")} onMouseEnter={() => setHover(i)}>
                {r.sec > 0 && <div className={cx("ct-bar", r.kind)} style={{ height: `${Math.max(1.5, (r.sec / 3600 / top) * 100)}%` }} />}
              </div>
            ))}
          </div>
          {h && (
            <div className="ct-tip" style={{ left: `${Math.min(86, Math.max(14, ((hover! + 0.5) / rows.length) * 100))}%` }}>
              <b>{wday(h.ms)}, {day(h.ms)}</b>
              <span>{h.sec ? hours(h.sec) : "no use"}{h.sec ? (h.kind === "estimated" ? " · estimated" : " · measured") : ""}</span>
              {h.kind === "measured" && h.open > h.sec + 60 && <span className="muted">open {hours(h.open)} in total</span>}
              {h.code > 0 && <span className="muted">Claude Code ran {hours(h.code)} on this PC</span>}
            </div>
          )}
        </div>
      </div>
      <div className="ct-x">
        {rows.map((r, i) => (
          <span key={r.key}>{(rows.length - 1 - i) % labelEvery === 0 ? dayShort(r.ms) : ""}</span>
        ))}
      </div>
      <table className="sr-only">
        <caption>Hours with Claude per day</caption>
        <tbody>
          {rows.map((r) => (
            <tr key={r.key}>
              <td>{day(r.ms)}</td>
              <td>{hours(r.sec)}</td>
              <td>{r.kind}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function DiscordCard({ s, api, reload, today }: { s: Stats; api: UsageApi; reload: () => void; today: number }) {
  const d = s.discord;
  const [appId, setAppId] = useState(d.appId);
  const [, tick] = useState(0);
  useEffect(() => {
    const t = setInterval(() => tick((n) => n + 1), 1000);
    return () => clearInterval(t);
  }, []);
  const set = async (v: { discord?: boolean; appId?: string }) => {
    await api.set(v);
    reload();
  };
  const status = !d.on
    ? { tone: "", text: "Off. Discord shows nothing." }
    : d.state === "connected"
      ? d.showing
        ? { tone: "green", text: `Showing on Discord${d.user ? ` for ${d.user}` : ""}.` }
        : { tone: "green", text: `Connected to Discord${d.user ? ` (${d.user})` : ""}. Shows as soon as Claude is open.` }
      : { tone: "orange", text: "Discord is not running on this PC. The status appears as soon as it is." };
  const el = s.live.open && s.live.startedAt ? Math.max(0, Math.floor((Date.now() - s.live.startedAt) / 1000)) : 0;
  const clock = `${Math.floor(el / 3600) ? Math.floor(el / 3600) + ":" : ""}${String(Math.floor((el % 3600) / 60)).padStart(2, "0")}:${String(el % 60).padStart(2, "0")}`;
  const mins = Math.floor(today / 300) * 5;
  return (
    <Card>
      <CardHead title="Discord status" icon={<Gamepad2 />} right={<Switch on={d.on} onChange={(v) => set({ discord: v })} label="Discord status" />} />
      <div className="ct-live" style={{ marginBottom: 14 }}>
        <span className={cx("dot", status.tone)} />
        <span>{status.text}</span>
      </div>
      <div className={cx("ct-discord", !d.on && "off")} aria-label="What your friends see">
        <img src="/presence-claude.png" alt="" />
        <div>
          <b>{d.defaultApp ? "Claude Code" : "Your Discord app"}</b>
          <span>Working in Claude</span>
          <span>{mins >= 5 ? `${hours(mins * 60)} today` : "Just started"}</span>
          <span className="muted">{s.live.open ? `${clock} elapsed` : "while Claude is open"}</span>
        </div>
      </div>
      <p className="small muted" style={{ marginTop: 12 }}>
        Shows while the Claude app is open on this PC, with the time since you opened it. Discord's top line is the name of the Discord app behind the status{d.defaultApp ? ' ("Claude Code", a public app made for this)' : ""}.
      </p>
      <details className="ct-more">
        <summary>Use your own Discord app (other top line)</summary>
        <p className="small muted">Create an application at discord.com/developers named the way it should read (for example "Claude"), copy its Application ID and paste it here. Empty = the public one.</p>
        <Field label="Application ID">
          <div className="row" style={{ gap: 8 }}>
            <input className="input grow" inputMode="numeric" placeholder="e.g. 1234567890123456789" value={appId} onChange={(e) => setAppId(e.target.value.replace(/\D/g, ""))} />
            <Button size="sm" onClick={() => set({ appId }).then(() => toast(appId ? "Own Discord app saved" : "Back to the public app"))}>Save</Button>
          </div>
        </Field>
      </details>
    </Card>
  );
}

function HowCard({ s, all }: { s: Stats; all: DayRow[] }) {
  const code = all.reduce((a, r) => a + r.code, 0);
  const firstLog = s.history?.app.first;
  return (
    <Card>
      <CardHead title="How this is counted" icon={<Info />} />
      <ul className="ct-how">
        <li>
          <b>Measured</b> (from {day(s.tracked.since)} on): every 15 seconds the Bridge checks whether the Claude app is open and in front. It counts as use only while someone is at the PC (no mouse or keyboard for 5 minutes = away).
        </li>
        <li>
          <b>Estimated</b> (days before that): read from the time stamps in the Claude app's own log files on this PC. Sittings with gaps under 15 minutes count as one. The app deletes old logs, so this reaches back only to {firstLog ? day(firstLog) : "the oldest log still there"}.
        </li>
        <li>
          <b>Not included:</b> claude.ai in a browser, the phone and the old PC. They leave nothing on this PC. Claude itself shows no hours anywhere (Settings › Usage shows only percent of your limits).
        </li>
        <li>
          Only times are read, never what is in a chat. Everything stays on this PC.
        </li>
      </ul>
      {code > 0 && (
        <Banner tone="accent" icon={<Laptop />}>
          Apart from that, Claude Code ran about {hoursShort(code)} on this PC (Remote Control and Agent runs). That is Claude working, not you, so it is not in the hours above.
        </Banner>
      )}
      {s.scanning && <p className="small muted">Reading logs… {s.scanning.done} of {s.scanning.total || "?"} files</p>}
      {!s.scanning && s.history?.scannedAt && <p className="tiny faint" style={{ marginTop: 8 }}>Logs read {new Date(s.history.scannedAt).toLocaleString("en-GB", { dateStyle: "medium", timeStyle: "short" })} · {s.history.files.app} app logs, {s.history.files.code} Claude Code sessions</p>}
    </Card>
  );
}
