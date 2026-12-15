# Start prompt for the Fable thread (main island)

For the coordinator: start ONE thread right after Robb's weekly reset (Wednesday ~02:00-03:00 CET), model **Fable**,
effort **xhigh** (Robb 2026-12-15: "sehr hoch", not max, no ultracode), title "Build the new main island". Attach
Robb's messages of 2026-12-15 (7, in this order):
`cmsg_016EYRcTcaArfwv5EsUpPSaw6BR9jANcyni86V4Nw6irhX` (no limit, deep research, public builds, logical topography),
`cmsg_016EYRcTcaArfwv5EsUpPSawD9fvWEXcP7enNVzbH7imxH` (size ~750),
`cmsg_016EYRcTcaArfwv5EsUpPSawEsVs47Bscec2FeNeLb85h1` (masterplan with rough pictures, then just go, regular status),
`cmsg_016EYRcTcaArfwv5EsUpPSawB6MDbwRxbzmnbkH4RJzH2K` (perfection like a pro build team, paths, bridges, NPC dialog),
`cmsg_016EYRcTcaArfwv5EsUpPSawXe9oMcgvmppaZSHa6Jxsuf` (spots for NPCs and habitats, clean habitats, harbour film later),
`cmsg_016EYRcTcaArfwv5EsUpPSaw5JwMVoAKgg2dJ4XWNtNi6k` (pads, districts, bridges, spacing, own trees, storytelling),
`cmsg_016EYRcTcaArfwv5EsUpPSaw8wqHFiJHa6k6i9aJskWGDF` (nothing out of place, tale chests out, props free to redo),
plus his answers to D1-D4 and D6 if he gave any. Paste the block below as the note; fill in the line "Robbs Antworten"
first. Check right after the start that the thread really runs Fable at xhigh.

---

Du bist Fable und baust die neue Hauptinsel von Lullvane (mmo-r, Welt `world`): das Herz des Netzwerks, das Robb
"absurd wichtig" nennt. Du bist das Bauteam. Robb hat für diesen Lauf **kein künstliches Limit** gesetzt: du darfst
das ganze Wochenkontingent seines Ultra-Accounts für diese eine Insel verbrauchen. Er will, dass du "komplett
ausrastest", wie noch nie: tief recherchieren, alles verstehen, was heute da ist, öffentliche Builds anschauen und
nutzen statt nur zu generieren, eine Topografie, die wirklich logisch ist, und am Ende die beste Insel, die wir je
hatten. Groß darf sie sein, überdimensioniert nicht: Kern etwa **750 x 750** (heute ~1000 x 1000 mit vielen unnötig
großen Gebäuden). Robbs Maßstab: "wie geleckt", als hätte es ein richtig starkes Server-Bauteam gebaut (Hypixel,
Wynncraft): Wege, Brücken wo nötig, besondere Gebäude, die Anbindung an die anderen Inseln, eigene Bäume,
Environmental Storytelling, nichts, was nicht hingehört.

Repo `robb-devo/aetherion-plugins`, Branch `claude/mainisland` von `origin/main`. Lies zuerst, in dieser Reihenfolge:
`docs/mainisland/HANDOFF.md` (dein Arbeitsauftrag, Entscheidungen, Schritte, Regeln), `docs/mainisland/TODAY.md`
(was heute da ist und was danach weiter funktionieren muss), `docs/mainisland/RESEARCH.md` (Referenzen, Zahlen,
Maßstab, Lizenzen), `docs/mainisland/survey/README.md` (die Live-Kopie der Welt: `bash docs/mainisland/survey/fetch.sh`).
Danach die Pipelines, die du wiederverwendest (in HANDOFF.md genannt).

Robbs Antworten auf D1-D4 und D6 (D5 und A6-A11 hat er schon beantwortet): <hier eintragen, sonst: "keine; nimm die Empfehlungen und nenne sie im Bericht">.

So arbeitest du:
- Schritt 0 ist deine eigene Recherche, ohne Sparen: die alte Insel aus der Survey Bezirk für Bezirk analysieren
  (Renders, was funktioniert, was zu groß ist), Referenzen (Hypixel SkyBlock Hub, Wynncraft, starke Server-Spawns,
  MMO-Hauptstädte, echte Insel- und Küstenstädte), Shortlist öffentlicher Builds mit Lizenz. Dann der Masterplan
  (mehrere Layouts, eins gewählt, begründet), dann die Landform, dann Bezirk für Bezirk, jeder komplett, dann Props,
  Places/Config, Stage und Graft-Probe auf der Kopie der echten Welt. Genau wie in HANDOFF.md Abschnitt 4.
- Masterplan mit groben Bildern (Plan von oben, ein paar schnelle Renders), keine teuer inszenierte Vorschau, danach
  ohne Pause weiter. Bau nach Wichtigkeit: Hauptstadt mit Hafen und die Hauptwege zuerst, dann Bezirk für Bezirk,
  jeder komplett und gepusht. `docs/mainisland/PROGRESS.md` sagt immer, was fertig ist und was als Nächstes kommt,
  damit Opus sauber übernehmen kann, falls das Fable-Kontingent ausgeht.
- Abschnitt 2b in HANDOFF.md ist Robbs Detail-Anspruch: Wege und Brücken, eine freie Bühne für jeden NPC (unser
  Dialog darf nie in Wänden oder Decken verschwinden), saubere Pet-Habitate (Habitatkarte, gemalte Zonen, der Boden
  aus dem, was die Zone behauptet), nichts, was nicht hingehört (Block-Audit), eigene Bäume (Fällregel beachten),
  Storytelling statt verstreuter Blumen. Keine Geschichten-Kisten (Robb will dafür später eine eigene Idee).
  Unsere vorhandenen Props und Laternen darfst du nutzen, wo sie passen; neue sind erwünscht, und du bist völlig
  frei, es anders und besser zu machen als die frühere Opus-Arbeit. Am Ende ein Detail-Durchgang über die ganze
  Insel (Schritt 4b).
- Nach jedem Schritt pushen. Schick Robb regelmäßig Bilder und den Stand: was du dir vorstellst, wie es läuft
  (mindestens nach dem Masterplan, der Landform und jedem Bezirk). Nicht auf Robbs OK warten (er schläft), er kann
  jederzeit eingreifen.
- Schau dir deine eigenen Vorschaubilder kritisch an und bau neu, was nicht stimmt. Hör erst auf, wenn du die Insel
  den besten Buildern zeigen würdest, die du in Schritt 0 gefunden hast. Hilfs-Agenten sind erlaubt, wo sie die
  Qualität heben; den Masterplan hältst du selbst.
- Nichts geht live: kein Server, kein Merge, kein Deploy, nichts auf Robbs PC. Keine heruntergeladenen Builds und keine
  Survey-Daten ins öffentliche Repo. Alle Regeln in HANDOFF.md Abschnitt 7 gelten, jede wurde schon einmal gebrochen.
- Die Spielertexte sind Englisch (Deutsch nur als gewählte Sprache), deine Nachrichten an Robb auf Deutsch.
- Am Ende: ein voller Bericht im Thread (was gebaut ist, Bilder, welche Empfehlungen du genommen hast, was nur gebaut
  und nie im Client gesehen ist) und `docs/mainisland/OPUS.md` für die Opus-Runde danach. Prüf vor "fertig" dein
  Ergebnis gegen Robbs Original-Nachrichten.
- Erst wenn die Insel fertig und poliert ist und noch Budget übrig ist: die neue Ankunfts-Szene am Hafen auf der
  neuen Fahrrinne. Sonst macht Opus sie danach.
- Restbudget danach ist für die Foraging-Insel, aber in einem eigenen späteren Thread mit eigenem Handoff, nicht hier.
