// Data of the cockpit (roadmap, lists, commands). Files live in public/cockpit/ and ship with the web app.
import { useEffect, useMemo, useState } from "react";
import { api, ApiError } from "./api";
import { makeIndex, norm } from "./search";
import { lang } from "./i18n";

export interface Cmd {
  kind: string;
  base?: string;
  syntax: string;
  aliases?: string;
  plugin?: string;
  area: string;
  who: string;
  permission?: string;
  where?: string;
  server_note?: string;
  what_de: string;
  /** English text (shown by default); the German fields stay as the source and for the German switch. */
  what_en?: string;
  example?: string;
  copy?: string;
  test_shortcut?: boolean;
  notes_de?: string;
  notes_en?: string;
  where_en?: string;
  server_note_en?: string;
  source?: string;
  servers?: string[];
}
export interface CmdData {
  generated: string;
  commit?: string;
  rows: Cmd[];
  quick?: { cmd: string; what: string; what_en?: string }[];
  suggestions?: { title_de: string; why_de: string; hook_de: string }[];
}
export interface ListItem {
  title: string;
  status: string;
  area?: string;
  detail?: string;
  date?: string;
  who?: string;
  source?: string;
}
export interface Section {
  title: string;
  intro?: string;
  items: ListItem[];
}
export interface Lists {
  updated: string;
  statuses: Record<string, string>;
  sections: Record<string, Section>;
}

export const AREA_ORDER = [
  "Tutorial (Morningbell)", "Dev/Test", "Quests & NPCs", "Hub & Lobby", "Reisen & Hauptwelt", "Skills & Sammeln",
  "Kampf & Bosse", "Pets & Reittiere", "Inseln & Gilden", "Dungeons & Exil", "Handel & Wirtschaft",
  "Admin & Moderation", "Netzwerk & Technik",
];
export const STATUS_ORDER = ["wartet auf dich", "läuft", "als Nächstes", "offen", "prüfen", "später", "geparkt", "Info", "Regel", "erledigt"];
// The data files (commands.json, the sealed lists) keep their German words for areas, statuses, audiences and kinds, so
// filters and colours stay stable. These maps only change what is shown; unknown values show as they are.
const EN: Record<string, string> = {
  // statuses
  "wartet auf dich": "waiting on you", "läuft": "running", "als Nächstes": "up next", "offen": "open", "prüfen": "to check",
  "später": "later", "geparkt": "parked", "Regel": "Rule", "erledigt": "done",
  // areas
  "Reisen & Hauptwelt": "Travel & Main World", "Skills & Sammeln": "Skills & Gathering", "Kampf & Bosse": "Combat & Bosses",
  "Pets & Reittiere": "Pets & Mounts", "Inseln & Gilden": "Islands & Guilds", "Dungeons & Exil": "Dungeons & Exile",
  "Handel & Wirtschaft": "Trade & Economy", "Netzwerk & Technik": "Network & Tech",
  // audiences and kinds
  "Spieler": "Players", "Nur Konsole": "Console only", "Intern (vom System benutzt)": "Internal (used by the system)", "Intern": "Internal",
  "Konsole": "Console", "Unterbefehl": "Subcommand", "Menü-Knopf": "Menu button", "Befehl": "Command",
};
/** A German data value as it is shown in the current language. */
export const show = (s: string): string => (lang === "de" ? s : EN[s] ?? s);
const pick = (en?: string, de?: string) => (lang === "de" ? de : en ?? de);
export const whatOf = (r: Cmd) => pick(r.what_en, r.what_de) ?? "";
export const notesOf = (r: Cmd) => pick(r.notes_en, r.notes_de);
export const whereOf = (r: Cmd) => pick(r.where_en, r.where);
export const serverNoteOf = (r: Cmd) => pick(r.server_note_en, r.server_note);

export const SERVERS = ["hub", "mmo-t", "mmo-r", "mmo-i", "mmo-d", "mmo-c", "mmo-m", "proxy"];
export const LIST_KEYS = ["beta", "robb", "feedback", "befunde", "ideen"] as const;
export type ListKey = (typeof LIST_KEYS)[number];

export const statusSlug = (s: string) => norm(s).replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");

export interface Cockpit {
  cmds: CmdData | null;
  lists: Lists | null;
  /** Why the private lists are missing (not set up on the server, no permission, offline). */
  listsError: string | null;
  cmdIndex: ReturnType<typeof makeIndex<Cmd>> | null;
  listIndex: Partial<Record<string, ReturnType<typeof makeIndex<ListItem>>>>;
}

const base = import.meta.env.BASE_URL || "/";
const get = <T,>(f: string): Promise<T> =>
  fetch(`${base}cockpit/${f}`, { cache: "no-cache" }).then((r) => {
    if (!r.ok) throw new Error(`${f} ${r.status}`);
    return r.json();
  });

// Commands are public (they come from the code) and ship with the app. The lists are private: the panel serves them to
// signed-in owners only. The preview build has no panel and reads the sample file instead.
type Raw = { cmds: CmdData | null; lists: Lists | null; listsError: string | null };
let cache: Promise<Raw> | null = null;
function load(): Promise<Raw> {
  cache ??= Promise.all([
    get<CmdData>("commands.json").catch(() => null),
    (__DEMO__ ? get<Lists>("cockpit.json") : api<Lists>("/api/cockpit/lists")).then(
      (lists) => ({ lists, listsError: null as string | null }),
      (e: unknown) => ({ lists: null, listsError: e instanceof ApiError ? e.message : "The lists could not be loaded." }),
    ),
  ]).then(([cmds, l]) => ({ cmds, ...l }));
  return cache;
}

export function useCockpit(): Cockpit | null {
  const [raw, setRaw] = useState<Raw | null>(null);
  useEffect(() => {
    load().then(setRaw);
  }, []);
  return useMemo(() => {
    if (!raw) return null;
    const { cmds, lists } = raw;
    cmds?.rows.forEach((r) => {
      r.copy = (r.copy || r.syntax || "").replace(/\s+\[.*$/, "");
    });
    const cmdIndex = cmds
      ? makeIndex<Cmd>(
          cmds.rows,
          (r) => [[r.syntax, 10], [r.base, 8], [r.aliases, 8], [r.what_en, 5], [r.what_de, 4], [r.example, 4], [r.area, 3], [r.plugin, 2], [r.notes_en, 2], [r.notes_de, 2], [r.where_en, 1], [r.where, 1], [r.permission, 1], [r.who, 1], [(r.servers || []).join(" "), 1]],
          (r) => (r.test_shortcut ? 0.5 : 0) + (r.kind === "Befehl" ? 0.3 : 0),
          (r) => norm((r.syntax || "").replace(/^\//, "")),
        )
      : null;
    const listIndex: Cockpit["listIndex"] = {};
    if (lists)
      Object.keys(lists.sections).forEach((k) => {
        listIndex[k] = makeIndex<ListItem>(lists.sections[k].items, (it) => [[it.title, 10], [it.detail, 4], [it.area, 3], [it.status, 3], [show(it.status), 3], [it.who, 2], [it.date, 1], [it.source, 1]]);
      });
    return { cmds, lists, listsError: raw.listsError, cmdIndex, listIndex };
  }, [raw]);
}

/** Items that still need attention (everything that is not finished, a rule or plain info). */
export const isOpen = (it: ListItem) => !["erledigt", "Regel", "Info"].includes(it.status);
