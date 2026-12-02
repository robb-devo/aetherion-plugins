// Search engine of the cockpit: typo tolerant (Damerau distance), German/English synonym groups, best hit first.
// Ported 1:1 from the original lullvane-befehle.html so both behave the same.

export const norm = (s: unknown): string =>
  String(s ?? "").toLowerCase().replace(/ä/g, "ae").replace(/ö/g, "oe").replace(/ü/g, "ue").replace(/ß/g, "ss");

const SYN: string[][] = [
    'boss bosse bosses endgegner bosskampf bossfight clanger helios hush samuraiboss gnomon worldeater',
    'wipe wipen loeschen zuruecksetzen reset resetten restart',
    'tutorial morningbell mbell lektion lektionen anfaenger einstieg',
    'schritt schritte step steps next naechster springen sprung jump skip ueberspringen',
    'film filme kamera kameraflug kamerafahrt camera cinematic cutscene szene filmszene flug orbit ferry ankunftsfilm',
    'npc npcs dialog dialoge gespraech talk reden sprechen poke aethernpc questnpc',
    'tp teleport teleportiert teleportieren warp warps reisen travel',
    'give geben gib gibt bekommen grant schenken schenkt item items gegenstand',
    'level lvl stufe stufen setlevel xp erfahrung',
    'pet pets haustier haustiere sphere fangkugel kugel fangen catch aetherlex',
    'mount mounts reittier reittiere pferd horse aemount',
    'insel inseln island isle',
    'gilde gilden guild',
    'spawn spawnen erscheinen beschwoeren summon',
    'event events himmel sky moment momente',
    'drache drachen dragon',
    'sterne stars sternschnuppen starfall',
    'laternen lanterns lantern laternenfest',
    'set setzen setze setzt',
    'geld coins muenzen shards crystals kristalle money',
    'sprache language deutsch englisch german english',
    'menue menu gui oberflaeche',
    'dev devmenu debug entwickler',
    'quest quests aquest aufgabe auftrag auftraege',
    'start starten beginnen begin',
    'stop stoppen abbrechen abort beenden cancel',
    'hilfe help guide handbuch handbook',
    'kampf combat parieren parry dodge ausweichen rolle roll dash',
    'konsole console rcon',
    'recht rechte permission op admin',
    'dungeon dungeons verlies dhub',
    'exil exile',
    'handel bazaar auktion auction ah markt shop kaufen verkaufen trades',
    'hub lobby pit',
    'hp leben health',
    'kill toeten killen besiegen',
    'pack resourcepack ressourcenpaket texturen aepack',
    'hud anzeige leiste bossbar popup popups',
    'skill skills talent talente',
    'mine mining bergbau erz erze abbauen',
    'farm farming ernten weizen landwirtschaft',
    'forage foraging holz baum faellen grove',
    'fish fishing angeln fischen'
  ].map((g) => g.split(" "));

export function tokens(text: unknown): string[] {
  const out: string[] = [];
  norm(text).split(/[^a-z0-9_]+/).forEach((w) => {
    if (!w) return;
    out.push(w);
    if (w.includes("_")) w.split("_").forEach((p) => p && out.push(p));
  });
  return out;
}

function dist(a: string, b: string, max: number): number {
  if (Math.abs(a.length - b.length) > max) return max + 1;
  const d: number[][] = [];
  for (let i = 0; i <= a.length; i++) d[i] = [i];
  for (let j = 1; j <= b.length; j++) d[0][j] = j;
  for (let i = 1; i <= a.length; i++) {
    let rowMin = Infinity;
    for (let j = 1; j <= b.length; j++) {
      const c = a[i - 1] === b[j - 1] ? 0 : 1;
      let v = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + c);
      if (i > 1 && j > 1 && a[i - 1] === b[j - 2] && a[i - 2] === b[j - 1]) v = Math.min(v, d[i - 2][j - 2] + 1);
      d[i][j] = v;
      if (v < rowMin) rowMin = v;
    }
    if (rowMin > max) return max + 1;
  }
  return d[a.length][b.length];
}

/** How well does the query token t match the vocabulary word w (0 = not at all). */
function wordScore(t: string, w: string): number {
  if (w === t) return 1;
  if (t.length >= 2 && w.startsWith(t)) return 0.8;
  if (t.length >= 4 && w.includes(t)) return 0.55;
  if (t.length >= 4) {
    const max = t.length >= 8 ? 2 : 1;
    if (dist(t, w, max) <= max) return 0.5;
    if (w.length > t.length && dist(t, w.slice(0, t.length), max) <= max) return 0.42;
  }
  return 0;
}

export interface SearchResult<T> {
  list: T[];
  hl: string[];
  loose: boolean;
}

/** `prime` is the normalised main text of an item (for commands: the syntax); a phrase match in it ranks first. */
export function makeIndex<T>(items: T[], fieldsOf: (it: T) => [unknown, number][], bonus?: (it: T) => number, prime?: (it: T) => string) {
  const vocab = new Map<string, Map<number, number>>();
  items.forEach((it, i) => {
    fieldsOf(it).forEach(([text, wt]) => {
      tokens(text).forEach((w) => {
        let m = vocab.get(w);
        if (!m) vocab.set(w, (m = new Map()));
        if ((m.get(i) || 0) < wt) m.set(i, wt);
      });
    });
  });
  const words = [...vocab.keys()];
  const primes = prime ? items.map(prime) : null;
  return {
    search(q: string): SearchResult<T> | null {
      const qt = [...new Set(tokens(q.replace(/^\s*\//, "")))];
      if (!qt.length) return null;
      const hlWords = new Set<string>();
      const perToken = qt.map((t) => {
        const alts = new Map<string, number>();
        const add = (w: string, s: number) => {
          if ((alts.get(w) || 0) < s) alts.set(w, s);
        };
        words.forEach((w) => {
          const s = wordScore(t, w);
          if (s) add(w, s);
        });
        SYN.forEach((g) => {
          if (!g.some((gw) => gw === t || (t.length >= 3 && gw.startsWith(t)) || (t.length >= 5 && dist(t, gw, 1) <= 1))) return;
          g.forEach((gw) =>
            words.forEach((w) => {
              if (w === gw) add(w, 0.7);
              else if (gw.length >= 3 && w.startsWith(gw)) add(w, 0.5);
            }),
          );
        });
        const rowBest = new Map<number, number>();
        alts.forEach((s, w) => {
          vocab.get(w)!.forEach((wt, i) => {
            const v = s * wt;
            if ((rowBest.get(i) || 0) < v) rowBest.set(i, v);
          });
          if (s >= 0.5 && w.length >= 2) hlWords.add(w);
        });
        return rowBest;
      });
      const total = new Map<number, number>();
      const hits = new Map<number, number>();
      perToken.forEach((rb) =>
        rb.forEach((v, i) => {
          total.set(i, (total.get(i) || 0) + v);
          hits.set(i, (hits.get(i) || 0) + 1);
        }),
      );
      const need = qt.length;
      let res = [...total.keys()].filter((i) => hits.get(i) === need);
      let loose = false;
      if (!res.length && need > 1) {
        loose = true;
        res = [...total.keys()].filter((i) => (hits.get(i) || 0) >= Math.ceil(need / 2));
      }
      const phrase = norm(q).replace(/^\s*\//, "").trim();
      const scored = res
        .map((i) => {
          let s = total.get(i)!;
          const p = primes?.[i];
          if (p) {
            if (p.startsWith(phrase)) s += 25;
            else if (p.includes(phrase)) s += 10;
          }
          if (bonus) s += bonus(items[i]);
          return { it: items[i], s, i };
        })
        .sort((a, b) => b.s - a.s || a.i - b.i);
      return { list: scored.map((x) => x.it), hl: [...hlWords].sort((a, b) => b.length - a.length).slice(0, 60), loose };
    },
  };
}

/** Highlight ranges for a text: indexes into the original string that match one of the words (word starts only). */
export function marks(text: string, ts: string[]): boolean[] {
  const flags = new Array<boolean>(text.length).fill(false);
  if (!ts.length) return flags;
  let n = "";
  const map: number[] = [];
  for (let i = 0; i < text.length; i++) {
    const c = norm(text[i]);
    for (let k = 0; k < c.length; k++) {
      n += c[k];
      map.push(i);
    }
  }
  ts.forEach((t) => {
    let i = n.indexOf(t);
    while (i !== -1 && t) {
      const before = i === 0 || !/[a-z0-9]/.test(n[i - 1]);
      if (before) for (let k = i; k < i + t.length; k++) flags[map[k]] = true;
      i = n.indexOf(t, i + t.length);
    }
  });
  return flags;
}
