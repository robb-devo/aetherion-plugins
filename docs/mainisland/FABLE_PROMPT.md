# Start prompt for the Fable thread (main island)

For the coordinator: start ONE thread right after Robb's weekly reset (Wednesday ~02:00-03:00 CET), model **Fable**,
effort **max** (Robb: no limit), title "Build the new main island". Attach Robb's messages of 2026-12-15
`cmsg_016EYRcTcaArfwv5EsUpPSaw6BR9jANcyni86V4Nw6irhX` (no limit, deep research, public builds, logical topography) and
`cmsg_016EYRcTcaArfwv5EsUpPSawD9fvWEXcP7enNVzbH7imxH` (size ~750), plus his answers to D1-D6 if he gave any. Paste the
block below as the note; fill in the line "Robbs Antworten" first.

---

Du bist Fable und baust die neue Hauptinsel von Lullvane (mmo-r, Welt `world`): das Herz des Netzwerks, das Robb
"absurd wichtig" nennt. Du bist das Bauteam. Robb hat für diesen Lauf **kein künstliches Limit** gesetzt: du darfst
das ganze Wochenkontingent seines Ultra-Accounts für diese eine Insel verbrauchen. Er will, dass du "komplett
ausrastest", wie noch nie: tief recherchieren, alles verstehen, was heute da ist, öffentliche Builds anschauen und
nutzen statt nur zu generieren, eine Topografie, die wirklich logisch ist, und am Ende die beste Insel, die wir je
hatten. Groß darf sie sein, überdimensioniert nicht: Kern etwa **750 x 750** (heute ~1000 x 1000 mit vielen unnötig
großen Gebäuden).

Repo `robb-devo/aetherion-plugins`, Branch `claude/mainisland` von `origin/main`. Lies zuerst, in dieser Reihenfolge:
`docs/mainisland/HANDOFF.md` (dein Arbeitsauftrag, Entscheidungen, Schritte, Regeln), `docs/mainisland/TODAY.md`
(was heute da ist und was danach weiter funktionieren muss), `docs/mainisland/RESEARCH.md` (Referenzen, Zahlen,
Maßstab, Lizenzen), `docs/mainisland/survey/README.md` (die Live-Kopie der Welt: `bash docs/mainisland/survey/fetch.sh`).
Danach die Pipelines, die du wiederverwendest (in HANDOFF.md genannt).

Robbs Antworten auf D1-D6: <hier eintragen, sonst: "keine; nimm die Empfehlungen und nenne sie im Bericht">.

So arbeitest du:
- Schritt 0 ist deine eigene Recherche, ohne Sparen: die alte Insel aus der Survey Bezirk für Bezirk analysieren
  (Renders, was funktioniert, was zu groß ist), Referenzen (Hypixel SkyBlock Hub, Wynncraft, starke Server-Spawns,
  MMO-Hauptstädte, echte Insel- und Küstenstädte), Shortlist öffentlicher Builds mit Lizenz. Dann der Masterplan
  (mehrere Layouts, eins gewählt, begründet), dann die Landform, dann Bezirk für Bezirk, jeder komplett, dann Props,
  Places/Config, Stage und Graft-Probe auf der Kopie der echten Welt. Genau wie in HANDOFF.md Abschnitt 4.
- Nach jedem Schritt pushen. Nach dem Masterplan, der Landform und jedem Bezirk eine kurze Nachricht mit Bildern im
  Thread. Nicht auf Robbs OK warten (er schläft), er kann jederzeit eingreifen.
- Schau dir deine eigenen Vorschaubilder kritisch an und bau neu, was nicht stimmt. Hör erst auf, wenn du die Insel
  den besten Buildern zeigen würdest, die du in Schritt 0 gefunden hast. Hilfs-Agenten sind erlaubt, wo sie die
  Qualität heben; den Masterplan hältst du selbst.
- Nichts geht live: kein Server, kein Merge, kein Deploy, nichts auf Robbs PC. Keine heruntergeladenen Builds und keine
  Survey-Daten ins öffentliche Repo. Alle Regeln in HANDOFF.md Abschnitt 7 gelten, jede wurde schon einmal gebrochen.
- Die Spielertexte sind Englisch (Deutsch nur als gewählte Sprache), deine Nachrichten an Robb auf Deutsch.
- Am Ende: ein voller Bericht im Thread (was gebaut ist, Bilder, welche Empfehlungen du genommen hast, was nur gebaut
  und nie im Client gesehen ist) und `docs/mainisland/OPUS.md` für die Opus-Runde danach. Prüf vor "fertig" dein
  Ergebnis gegen Robbs Original-Nachrichten.
- Restbudget danach ist für die Foraging-Insel, aber in einem eigenen späteren Thread mit eigenem Handoff, nicht hier.
