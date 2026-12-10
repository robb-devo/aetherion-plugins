import { Check, Copy, ExternalLink, Search, Star, X } from "lucide-react";
import { Fragment, useEffect, useMemo, useRef, useState } from "react";
import { go, href } from "../lib/router";
import { AREA_ORDER, STATUS_ORDER, SERVERS, statusSlug, isOpen, useCockpit, type Cmd, type Cockpit, type ListItem, type ListKey } from "../lib/cockpit";
import { marks, tokens, norm } from "../lib/search";
import { Badge, Empty, PageHead, Segmented, Skeleton, useDebounced } from "../components/ui";
import { cx } from "../components/ui";

export type CockpitTab = "beta" | "befehle" | ListKey;

const PLACEHOLDER: Record<CockpitTab, string> = {
  befehle: "Suchen: morningbell, wipe, kamera, boss, pit event, npc …",
  beta: "Suchen im Weg zur Beta …",
  robb: "Suchen in deiner Liste …",
  feedback: "Suchen im Feedback …",
  befunde: "Suchen in den Befunden …",
  ideen: "Suchen in den Ideen …",
};
const REPO = "https://github.com/robb-devo/aetherion-plugins/blob/";

/** Text with the search hits marked. */
function Hl({ text, ts }: { text?: string; ts: string[] }) {
  const s = text ?? "";
  if (!ts.length || !s) return <>{s}</>;
  const m = marks(s, ts);
  const parts: { t: string; on: boolean }[] = [];
  for (let i = 0; i < s.length; i++) {
    const last = parts[parts.length - 1];
    if (last && last.on === m[i]) last.t += s[i];
    else parts.push({ t: s[i], on: m[i] });
  }
  return (
    <>
      {parts.map((p, i) => (p.on ? <mark key={i}>{p.t}</mark> : <Fragment key={i}>{p.t}</Fragment>))}
    </>
  );
}

function CopyBtn({ text, label }: { text: string; label: string }) {
  const [ok, setOk] = useState(false);
  return (
    <button
      type="button"
      className={cx("ck-copy", ok && "ok")}
      aria-label={label}
      onClick={async () => {
        try {
          await navigator.clipboard.writeText(text);
          setOk(true);
          setTimeout(() => setOk(false), 1300);
        } catch {
          // clipboard blocked: the text stays selectable
        }
      }}
    >
      {ok ? <Check size={14} /> : <Copy size={14} />}
      {ok ? "Kopiert" : "Kopieren"}
    </button>
  );
}

function whoTone(w: string) {
  if (w === "Spieler") return "green";
  if (w === "OP/Admin") return "orange";
  if (w === "Nur Konsole") return "red";
  return undefined;
}

function CmdRow({ r, ts, flat, commit, query }: { r: Cmd; ts: string[]; flat: boolean; commit?: string; query: string }) {
  const meta: [string, React.ReactNode][] = [];
  if (r.aliases) meta.push(["Aliase", r.aliases]);
  if (r.plugin) meta.push(["Plugin", r.plugin]);
  if (r.permission) meta.push(["Recht", r.permission]);
  if (r.where) meta.push(["Wo", <Hl text={r.where} ts={ts} />]);
  if (r.server_note) meta.push(["Server", r.server_note]);
  if (r.notes_de) meta.push(["Hinweise", <Hl text={r.notes_de} ts={ts} />]);
  if (r.source) {
    const m = String(r.source).match(/^([^:\s]+?)(?::(\d+))?(?:[-–,].*)?$/);
    meta.push([
      "Code",
      m ? (
        <a href={`${REPO}${commit || "main"}/${m[1]}${m[2] ? "#L" + m[2] : ""}`} target="_blank" rel="noopener noreferrer">
          {r.source} <ExternalLink size={11} />
        </a>
      ) : (
        r.source
      ),
    ]);
  }
  const qt = tokens(query);
  const vis = norm(`${r.syntax} ${r.what_de} ${r.example}`);
  const autoOpen = flat && !!r.notes_de && qt.some((t) => t.length > 2 && !vis.includes(t) && norm(r.notes_de).includes(t));
  return (
    <div className={cx("ck-row", r.kind !== "Befehl" && "sub")}>
      <div className="ck-cmd">
        <div className="ck-syn">
          <code>
            <Hl text={r.syntax} ts={ts} />
          </code>
          <CopyBtn text={r.copy || r.syntax} label="Befehl kopieren" />
        </div>
        <div className="ck-badges">
          {r.test_shortcut && (
            <Badge tone="accent" icon={<Star size={11} />}>
              Test
            </Badge>
          )}
          <Badge tone={whoTone(r.who)} outline={!whoTone(r.who)}>
            {r.who === "Intern (vom System benutzt)" ? "Intern" : r.who}
          </Badge>
          {r.kind !== "Befehl" && <Badge outline>{r.kind}</Badge>}
          {flat && <Badge outline>{r.area}</Badge>}
          {(r.servers || []).map((s) => (
            <span key={s} className="ck-srv">
              {s}
            </span>
          ))}
        </div>
      </div>
      <div className="ck-info">
        <p className="ck-what">
          <Hl text={r.what_de} ts={ts} />
        </p>
        {r.example && (
          <div className="ck-ex">
            <span className="eyebrow">Beispiel</span>
            <code>
              <Hl text={r.example} ts={ts} />
            </code>
            <CopyBtn text={r.example} label="Beispiel kopieren" />
          </div>
        )}
        {meta.length > 0 && (
          <details open={autoOpen}>
            <summary>Details</summary>
            <dl className="ck-meta">
              {meta.map(([k, v]) => (
                <Fragment key={k}>
                  <dt>{k}</dt>
                  <dd>{v}</dd>
                </Fragment>
              ))}
            </dl>
          </details>
        )}
      </div>
    </div>
  );
}

const WHO = [
  { value: "", label: "Alle" },
  { value: "Spieler", label: "Spieler" },
  { value: "OP/Admin", label: "OP/Admin" },
  { value: "Nur Konsole", label: "Konsole" },
];

function Commands({ ck, q }: { ck: Cockpit; q: string }) {
  const data = ck.cmds!;
  const [who, setWho] = useState("");
  const [srv, setSrv] = useState("");
  const [test, setTest] = useState(false);
  const [areas, setAreas] = useState<Set<string>>(new Set());

  const counts = useMemo(() => {
    const c: Record<string, number> = {};
    data.rows.forEach((r) => (c[r.area] = (c[r.area] || 0) + 1));
    return c;
  }, [data]);
  const areaList = AREA_ORDER.filter((a) => counts[a]).concat(Object.keys(counts).filter((a) => !AREA_ORDER.includes(a)));
  const filtered = !!(q.trim() || who || srv || test || areas.size);

  const pass = (r: Cmd) =>
    (!who || r.who === who) && (!test || r.test_shortcut) && (!srv || (r.servers || []).includes(srv)) && (!areas.size || areas.has(r.area));
  const base = data.rows.filter(pass);
  const res = q.trim() ? ck.cmdIndex!.search(q) : null;
  const ts = res ? res.hl : [];
  const hits = res ? res.list.filter((r) => pass(r)) : base;

  const groups = useMemo(() => {
    if (res) return null;
    const by = new Map<string, Cmd[]>();
    base.forEach((r) => by.set(r.area, [...(by.get(r.area) || []), r]));
    return AREA_ORDER.filter((a) => by.has(a)).concat([...by.keys()].filter((a) => !AREA_ORDER.includes(a))).map((a) => [a, by.get(a)!] as const);
  }, [res, who, srv, test, areas, data]);

  return (
    <>
      <div className="ck-filters">
        <Segmented size="sm" value={who} options={WHO} onChange={setWho} />
        <select className="input ck-select" value={srv} onChange={(e) => setSrv(e.target.value)} aria-label="Server">
          <option value="">Alle Server</option>
          {SERVERS.map((s) => (
            <option key={s}>{s}</option>
          ))}
        </select>
        <button type="button" className="ck-chip" aria-pressed={test} onClick={() => setTest(!test)}>
          <Star size={12} /> Test-Abkürzungen
        </button>
        {filtered && (
          <button
            type="button"
            className="ck-chip ghost"
            onClick={() => {
              setWho("");
              setSrv("");
              setTest(false);
              setAreas(new Set());
            }}
          >
            <X size={12} /> Filter löschen
          </button>
        )}
      </div>
      <div className="ck-chips">
        {areaList.map((a) => (
          <button
            key={a}
            type="button"
            className="ck-chip"
            aria-pressed={areas.has(a)}
            onClick={() => {
              const n = new Set(areas);
              n.has(a) ? n.delete(a) : n.add(a);
              setAreas(n);
            }}
          >
            {a}
            <span className="n">{counts[a]}</span>
          </button>
        ))}
      </div>
      <div className="ck-count tiny faint">
        {hits.length} von {data.rows.length} Befehlen · Code-Stand {(data.commit || "").slice(0, 7)}
      </div>
      {!filtered && (data.quick || []).length > 0 && (
        <div className="ck-quick">
          <div className="eyebrow">Die wichtigsten Test-Abkürzungen</div>
          <ul>
            {data.quick!.map((x) => (
              <li key={x.cmd}>
                <code>{x.cmd}</code>
                <CopyBtn text={x.cmd} label="Kopieren" />
                <span className="muted small">{x.what}</span>
              </li>
            ))}
          </ul>
        </div>
      )}
      {!hits.length && <Empty icon={<Search />} title="Nichts gefunden" text="Versuch ein anderes Wort oder setz die Filter zurück." />}
      {res && hits.length > 0 && (
        <section className="ck-group">
          <h2>
            {res.loose ? "Keine exakten Treffer, ähnliche Einträge" : "Beste Treffer zuerst"} <span className="n">{hits.length}</span>
          </h2>
          <div className="ck-list">
            {hits.map((r, i) => (
              <CmdRow key={r.syntax + i} r={r} ts={ts} flat commit={data.commit} query={q} />
            ))}
          </div>
        </section>
      )}
      {groups?.map(([a, rows]) => (
        <section className="ck-group" key={a}>
          <h2>
            {a} <span className="n">{rows.length}</span>
          </h2>
          <div className="ck-list">
            {rows.map((r, i) => (
              <CmdRow key={r.syntax + i} r={r} ts={ts} flat={false} commit={data.commit} query={q} />
            ))}
          </div>
        </section>
      ))}
    </>
  );
}

function Item({ it, ts, road }: { it: ListItem; ts: string[]; road: boolean }) {
  const cls = road ? (it.status === "erledigt" ? "done" : it.status === "als Nächstes" || it.status === "läuft" ? "now" : "") : "";
  const metas = [it.area, it.who, it.date ? "Stand " + it.date : "", it.source].filter(Boolean) as string[];
  // long notes start folded so the list stays scannable; a search opens them, because the hit may be further down
  const long = (it.detail?.length ?? 0) > 280 && !ts.length;
  const [open, setOpen] = useState(false);
  return (
    <div className={cx("ck-item", cls, !road && "flat")}>
      <span className={cx("ck-st", "s-" + statusSlug(it.status))}>{it.status}</span>
      <div>
        <h3>
          <Hl text={it.title} ts={ts} />
        </h3>
        {it.detail && (
          <p className={cx(long && !open && "clamp")}>
            <Hl text={it.detail} ts={ts} />
          </p>
        )}
        {long && (
          <button type="button" className="ck-more" onClick={() => setOpen(!open)}>
            {open ? "Weniger" : "Mehr anzeigen"}
          </button>
        )}
        {metas.length > 0 && (
          <div className="ck-meta2">
            {metas.map((m) => (
              <span key={m} className="ck-tag">
                <Hl text={m} ts={ts} />
              </span>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

function ListView({ ck, tab, q }: { ck: Cockpit; tab: ListKey; q: string }) {
  const sec = ck.lists!.sections[tab];
  const [st, setSt] = useState<Set<string>>(new Set());
  useEffect(() => setSt(new Set()), [tab]);
  const counts: Record<string, number> = {};
  sec.items.forEach((it) => (counts[it.status] = (counts[it.status] || 0) + 1));
  const sts = STATUS_ORDER.filter((s) => counts[s]).concat(Object.keys(counts).filter((s) => !STATUS_ORDER.includes(s)));
  const res = q.trim() ? ck.listIndex[tab]!.search(q) : null;
  const ts = res ? res.hl : [];
  const hits = (res ? res.list : sec.items).filter((it) => !st.size || st.has(it.status));
  const by = new Map<string, ListItem[]>();
  hits.forEach((it) => by.set(it.status, [...(by.get(it.status) || []), it]));
  const order = STATUS_ORDER.filter((s) => by.has(s)).concat([...by.keys()].filter((s) => !STATUS_ORDER.includes(s)));
  return (
    <>
      <div className="ck-chips">
        {sts.map((s) => (
          <button
            key={s}
            type="button"
            className="ck-chip"
            aria-pressed={st.has(s)}
            onClick={() => {
              const n = new Set(st);
              n.has(s) ? n.delete(s) : n.add(s);
              setSt(n);
            }}
          >
            {s}
            <span className="n">{counts[s]}</span>
          </button>
        ))}
      </div>
      <div className="ck-count tiny faint">
        {hits.length} von {sec.items.length} Punkten · Stand {ck.lists!.updated}
      </div>
      {!hits.length ? (
        <Empty icon={<Search />} title="Nichts gefunden" />
      ) : tab === "beta" ? (
        <div className="ck-items road">
          {hits.map((it, i) => (
            <Item key={it.title + i} it={it} ts={ts} road />
          ))}
        </div>
      ) : (
        order.map((s) => (
          <div className="ck-sub" key={s}>
            <h3 className="ck-gh">
              <span className={cx("ck-st", "s-" + statusSlug(s))}>{s}</span>
              <span className="n">{by.get(s)!.length}</span>
              {ck.lists!.statuses[s] ? <small>{ck.lists!.statuses[s]}</small> : null}
            </h3>
            <div className="ck-items">
              {by.get(s)!.map((it, i) => (
                <Item key={it.title + i} it={it} ts={ts} road={false} />
              ))}
            </div>
          </div>
        ))
      )}
    </>
  );
}

/** What needs Robb right now, across all lists: the overview strip on top of "Weg zur Beta". */
function Pulse({ ck }: { ck: Cockpit }) {
  const sections = ck.lists!.sections;
  const waiting = Object.values(sections).flatMap((s) => s.items).filter((it) => it.status === "wartet auf dich");
  const running = Object.values(sections).flatMap((s) => s.items).filter((it) => it.status === "läuft");
  const next = sections.beta?.items.filter((it) => it.status === "als Nächstes") ?? [];
  const done = sections.beta?.items.filter((it) => it.status === "erledigt").length ?? 0;
  const total = sections.beta?.items.length ?? 0;
  return (
    <div className="ck-pulse">
      <div className="ck-tile" onClick={() => go("robb")} role="link" tabIndex={0}>
        <b className={waiting.length ? "hot" : ""}>{waiting.length}</b>
        <span>warten auf dich</span>
      </div>
      <div className="ck-tile">
        <b>{running.length}</b>
        <span>laufen gerade</span>
      </div>
      <div className="ck-tile">
        <b>{next.length}</b>
        <span>kommen als Nächstes</span>
      </div>
      <div className="ck-tile wide">
        <b>
          {done}/{total}
        </b>
        <span>Beta-Schritte fertig</span>
        <div className="ck-bar">
          <i style={{ width: `${total ? (done / total) * 100 : 0}%` }} />
        </div>
      </div>
    </div>
  );
}

const TITLES: Record<CockpitTab, string> = {
  beta: "Weg zur Beta",
  befehle: "Befehle",
  robb: "Robbs Liste",
  feedback: "Feedback von anderen",
  befunde: "Claudes Befunde",
  ideen: "Ideen-Parkplatz",
};

export function Cockpit({ tab }: { tab: CockpitTab }) {
  const ck = useCockpit();
  const [raw, setRaw] = useState("");
  const q = useDebounced(raw, 90);
  const input = useRef<HTMLInputElement>(null);
  useEffect(() => setRaw(""), [tab]);
  useEffect(() => {
    const k = (e: KeyboardEvent) => {
      const tag = (document.activeElement as HTMLElement | null)?.tagName;
      if (e.key === "/" && tag !== "INPUT" && tag !== "TEXTAREA" && tag !== "SELECT") {
        e.preventDefault();
        input.current?.focus();
      }
      if (e.key === "Escape" && document.activeElement === input.current) setRaw("");
    };
    window.addEventListener("keydown", k);
    return () => window.removeEventListener("keydown", k);
  }, []);

  const isCmd = tab === "befehle";
  const sec = !isCmd && ck?.lists?.sections[tab];
  return (
    <div className="page ck">
      <PageHead title={TITLES[tab]} sub={isCmd ? "Alle Befehle des Netzwerks, geprüft gegen den Code. Tippfehler sind okay, Deutsch und Englisch auch." : sec ? sec.intro : undefined} />
      <div className="ck-search input-icon">
        <Search />
        <input
          ref={input}
          className="input lg"
          type="search"
          value={raw}
          placeholder={PLACEHOLDER[tab]}
          onChange={(e) => setRaw(e.target.value)}
          autoComplete="off"
          autoCapitalize="off"
          spellCheck={false}
          aria-label="Suche"
        />
        <kbd className="ck-kbd">/</kbd>
      </div>
      {!ck ? (
        <div className="col" style={{ gap: 10, marginTop: 16 }}>
          <Skeleton h={64} r={16} />
          <Skeleton h={64} r={16} />
          <Skeleton h={64} r={16} />
        </div>
      ) : isCmd ? (
        ck.cmds ? (
          <Commands ck={ck} q={q} />
        ) : (
          <Empty title="Befehle nicht gefunden" text="commands.json fehlt im App-Build." />
        )
      ) : ck.lists && ck.lists.sections[tab] ? (
        <>
          {tab === "beta" && !q.trim() && <Pulse ck={ck} />}
          <ListView ck={ck} tab={tab} q={q} />
        </>
      ) : (
        <Empty title="Listen nicht verfügbar" text={`${ck.listsError ?? "Die Listen fehlen."} Die Befehle gehen trotzdem.`} action={<a className="btn sm" href={href("befehle")}>Zu den Befehlen</a>} />
      )}
    </div>
  );
}

export { isOpen };
