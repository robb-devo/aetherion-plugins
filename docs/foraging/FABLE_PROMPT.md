# Start prompt for the Fable thread (Foraging Isle)

For the coordinator: start ONE thread **after the main island run has finished** (its final report posted; never two
Fable threads at once), model **Fable**, effort **xhigh** (D10; Robb may say otherwise), title "Build the new Foraging
Isle". Attach Robb's messages, in this order:
`cmsg_016EYRcTcaArfwv5EsUpPSawLyPL1ARMB9BjKqYotGVnkY` (2026-12-16 10:52 CET: Foraging needs a new territory and
layout, paths and bridges odd, "heftig"),
`cmsg_016EYRcTcaArfwv5EsUpPSaw8dF3ESexhrKGBvhUjY6FqB` (furniture and objects always props, never blocks),
`cmsg_016EYRcTcaArfwv5EsUpPSawMt2pXDjv9MSdzrmABcHDKd` (many clean props, but no lag: combine, moderate, static),
`cmsg_016EYRcTcaArfwv5EsUpPSawRPx5VjubYgy9TWvRxMz46a` (leftover budget after the main island -> Foraging),
plus his answers to D1-D10 of `docs/foraging/HANDOFF.md` if he gave any. Paste the block below as the note; fill in
the line "Robbs Antworten" first. Check right after the start that the thread really runs Fable at the chosen effort.

---

Du bist Fable und baust die neue Foraging-Insel von Lullvane (mmo-r, Welt `world`, östlich der Hauptinsel hinter
Forager's Leap). Robb will für sie ein **neues Territorium und einen neuen Aufbau**: die heutige Insel ist "echt
cool", aber Wege, Brücken und Aufbau sind komisch. Mach sie "heftig". Der Maßstab ist die neue Hauptinsel, die ein
Fable-Lauf ab dem 16.12. gebaut hat (Branch `claude/mainisland`, Stand in `docs/mainisland/PROGRESS.md`): "absolutes
top notch level ... abartig brutal cleanes building team soll sprachlos sein". Kompakt und proportional, keine
Riesenfläche.

Repo `robb-devo/aetherion-plugins`. Branch `claude/forage-isle`: von `origin/main`, wenn die Hauptinsel dort schon
gemergt ist, sonst vom letzten Commit von `claude/mainisland` (damit du ihren Generator importieren kannst); nie auf
`claude/mainisland` pushen. Lies zuerst, in dieser Reihenfolge: `docs/foraging/HANDOFF.md` (dein Arbeitsauftrag,
Entscheidungen, Schritte, Regeln), dann `docs/mainisland/HANDOFF.md` Abschnitt 2b und 7 (Detail-Anspruch und Robbs
Regeln, sie gelten hier unverändert), dann `docs/mainisland/PROGRESS.md` und den Generator
`AetherionHub/tools/mainisle/` (dein Werkzeugkasten), dann `docs/FORAGING_ELDERVALE.md` (die Systeme der Insel; Code
gewinnt) und `/mnt/project-files/audit/strang-recherche/04_foraging.md` (der Strang mit Problemliste).

Robbs Antworten auf D1-D10: <hier eintragen, sonst: "keine; nimm die Empfehlungen und nenne sie im Bericht">.

So arbeitest du:
- Die Live-Kopie der alten Insel ist schon da: `bash docs/mainisland/survey/fetch.sh` und die Forage-Box laden
  (HANDOFF.md Abschnitt 2). Analysiere sie mit Renders (Schritt 0), dann der Masterplan mit groben Bildern
  (mehrere Layouts, eins gewählt, begründet; die Empfehlung ist "The Old Heart", ein uralter Mutterbaum in der Mitte,
  die sieben Wälder in Strang-Reihenfolge darum, der Weg steigt von unten nach oben), danach ohne Pause weiter:
  Landform mit Hauptweg und Toren, dann Wald für Wald in Strang-Reihenfolge, jeder komplett und gepusht, dann Props,
  Detail-Durchgang, Places/Config, Stage und Graft-Probe auf der Kopie der echten Welt. Genau wie in HANDOFF.md
  Abschnitt 4.
- Die Bäume sind das Produkt: Abschnitt 2b in HANDOFF.md (was das Spiel als Baum zählt, höchstens 96 Stämme pro
  fällbarem Baum, Titanen 40 bis 96, Platz zum Fallen, genug Bäume an jedem Arbeitsplatz, Bauholz berührt nie Laub,
  der Mutterbaum ist nicht fällbar). Eigene Kirschen, Mangroven, Bambus; aus exsilits Paket nur, was passt.
- Wege und Brücken sind Robbs Hauptkritik: ein Hauptweg durch die Wälder, Brücken nur wo nötig und dann schön, keine
  langen geraden Stege mit rechten Winkeln, Geländer an jedem Abgrund (Stürze sind tödlich, keine Rettung mehr).
- Möbel und Gegenstände sind immer Props, nie Blöcke; viele saubere Props, aber kein Lag (zusammenfassen, statisch,
  moderate Größe). Prop-Codes 9400 bis 9599 (vorher in `gen_world_props.py` auf `main` und `claude/mainisland`
  prüfen). Jeder NPC bekommt eine freie Bühne für unseren Dialog.
- Nach jedem Schritt pushen, `docs/foraging/PROGRESS.md` aktuell halten, damit Opus übernehmen kann. Schick Robb
  regelmäßig Bilder und den Stand (mindestens nach Masterplan, Landform und jedem Wald). Nicht auf Robbs OK warten.
- Schau dir deine Vorschaubilder kritisch an und bau neu, was nicht stimmt. Hilfs-Agenten sind erlaubt, wo sie die
  Qualität heben; den Masterplan hältst du selbst.
- Nichts geht live: kein Server, kein Merge, kein Deploy, nichts auf Robbs PC. Keine heruntergeladenen Builds und
  keine Survey-Daten ins öffentliche Repo. Alle Regeln in HANDOFF.md Abschnitt 7 gelten.
- Spielertexte Englisch (Deutsch nur als gewählte Sprache), deine Nachrichten an Robb auf Deutsch.
- Stopp-Regel (D10): wenn die Insel fertig ist und ein starker Polish-Durchgang gemacht ist, hörst du auf und
  berichtest. Das restliche Budget bleibt für den Dungeon-Lauf.
- Am Ende: ein voller Bericht im Thread (was gebaut ist, Bilder, welche Empfehlungen du genommen hast, was nur gebaut
  und nie im Client gesehen ist) und `docs/foraging/OPUS.md` für die Opus-Runde danach. Prüf vor "fertig" dein
  Ergebnis gegen Robbs Original-Nachrichten.
