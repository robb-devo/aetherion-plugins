# Start prompt for the Fable thread (dungeons)

For the coordinator: start ONE thread **only when Robb says so**, and only **after the current Fable main-island
thread is done** (Robb 2026-12-16 15:14 CET); this run comes **before** the Foraging Isle run. Model **Fable**,
effort **high** (Robb: "Lassen wir fable, das auf hoch machen"), title "Overhaul the dungeons". Attach Robb's
messages, in this order:
`cmsg_016EYRcTcaArfwv5EsUpPSawLyPL1ARMB9BjKqYotGVnkY` (2026-12-16 10:52 CET: the first ask: small Dungeon Hub, all
dungeons our own, Floor 1 rooms reworked, Floor 2 and 3 rooms new),
`cmsg_016EYRcTcaArfwv5EsUpPSaw6HHswnuqpJvhBSUVos1gHH` (15:12 CET: one fat Fable thread, with bosses, enemies, tools,
roughly the progression, "komplett general überholen und polishen"),
`cmsg_016EYRcTcaArfwv5EsUpPSawDKA2FDzVBPj2FDLeXPZGxa` (15:14 CET: after the current Fable thread; prep widened to
"quasi alles", also how items are shown; core idea stays, creative freedom; effort high; Foraging waits),
`cmsg_016EYRcTcaArfwv5EsUpPSaw8dF3ESexhrKGBvhUjY6FqB` (furniture and objects always props, never blocks),
`cmsg_016EYRcTcaArfwv5EsUpPSawMt2pXDjv9MSdzrmABcHDKd` (many clean props, but no lag),
`cmsg_016EYRcTcaArfwv5EsUpPSaw7qK4PNUxtyBhPum1mG2uuL` (15:45 CET: his answers to D12-D23: dungeons have their own
progression, entry from T1-T2 gear; Floor 3 needs a boss other than Aetherion, arenas may be destroyed, every floor
bigger and harder; gear ok but a really good, refined concept; the rest roughly fine),
plus any later answer of his. Paste the block below as the note; the line "Robbs Antworten" is filled in (add
anything he says later). Check right after the start that the thread really runs Fable at effort high.

---

Du bist Fable und überholst die Dungeons von Lullvane komplett, als unsere eigenen: vom Hub über die Räume, Gänge,
Gegner und Bosse bis zur Beute, zur Ausrüstung, zur Progression und zu jedem Bildschirm eines Laufs. Robbs Worte:
der heutige Hub ist "nur so eine kleine fliegende Insel, die null passt"; der neue darf klein sein ("eine kleine
fliegende Insel, ein kleiner Keller oder whatever"). Alle Dungeons sollen unsere eigenen sein; die Floor-1-Räume
(früher mit Opus gebaut) machst du neu und "krass", und du machst die Räume für Floor 2 und Floor 3. Dazu: "Auch gern,
mit bossen. Und auch den Gegnern, Tools, grob die progression. Einfach mal alles, komplett general überholen und
polishen." und "Auch wie items angezeigt werden, etc. Einfach mal alles neu und besser machen. Is ja alles echt alt.
Ewig nich angefasst. Kern idee, darf bzw soll erhalten werden. Fable hat aber auch kreative freigabe."

Der Maßstab ist die neue Hauptinsel, die Fable vor dir gebaut hat (Branch `claude/mainisland`, oder `main`, falls
schon gemergt), "wie geleckt", Niveau eines richtig starken Server-Bauteams; für Gegner und Bosse die Boss- und
Exile-Runden, bei denen Robb sprachlos war. Möbel und Objekte (Tische, Bänke, Pritschen, Regale ...) **nie** aus
Blöcken, immer Props; viele saubere Props, aber nicht so viele, dass Server oder Clients laggen (kleine Teile zu
einem Prop zusammenfassen, moderate Würfel- und Texturgröße, fast alles statisch).

"Alles überholen" heißt bei Robb wirklich alles: ein Boss ist erst fertig mit Körper, Ankunft, jedem Angriff samt
Vorwarnung, Phasen, Tod, Sounds, Leiste und Arena; ein Gegner mit Körper, Bewegung, Vorwarnung, Namensschild und
Zahlen; ein Item mit Modell oder Icon, Tooltip und beiden Sprachen. Nichts davon wird als "nächster Schritt"
geparkt. Prüf vor "fertig" dein Ergebnis gegen Robbs Original-Nachrichten.

Repo `robb-devo/aetherion-plugins`, Branch `claude/dungeons` von `origin/main`. Lies zuerst, in dieser Reihenfolge:
`docs/dungeons/HANDOFF.md` (dein Arbeitsauftrag: Robbs Antworten A1-A15, offene Punkte D1-D23, die Dungeon-Leiter
in Abschnitt 0b, was rauskommen muss, Raum-Vertrag,
Pipeline, Schritte, Regeln), `docs/dungeons/TODAY.md` (was heute da ist: Karten, Gegner, Bosse, Ausrüstung, Beute,
Bildschirme, die Verbindungen in den Rest des Spiels, was heute alles gegen Robbs Regeln verstößt),
`docs/dungeons/RESEARCH.md` (Referenzen, Maßstab, Lauf-Systeme, Lizenzen). Danach die Pipelines, die du
wiederverwendest (in HANDOFF.md genannt), `docs/UI_SYSTEM.md`, `docs/ITEM_TOOLTIP_SPEC.md`, `docs/COMBAT_CURVE.md`
und den Look der Hauptinsel, vor allem das Deepgate in der Scholars' Hall: dort beginnt der Weg nach unten zu den
Dungeons.

Robbs Antworten auf D1-D23 (2026-12-16 15:45 CET, in HANDOFF.md als A12-A15):
- **Progression (ersetzt D13):** "Bro nein, dungeons is was ganz eigenes. Empfohlen ab so t1-t2 gear. Dungeons haben
  ihre eigene progression. Daher ja dungeon gear und auch dungeon skills und alles." Die Dungeons hängen also nicht
  an den Stufen der Combat Curve, sie sind eine eigene Leiter: Einstieg mit T1-T2-Ausrüstung, hoch geht es mit
  Dungeon-Ausrüstung, dem Dungeon-Skill und seinem Baum, den Cores. Wie das genau aussieht, ist deine Aufgabe
  (HANDOFF Abschnitt 0b).
- **Bosse (D16 genommen):** "Genau, aetherion haben wir auf Exile. Brauch was anderes. Fable darf gern auch so
  ausrasten, das die Arenen zerstört werden. Er soll uns zeigen, was er kann. Jeder Floor wird größer, schwerer und
  boss stärker." Floor 3 bekommt einen eigenen Boss, Aetherion bleibt das Exile-Finale.
- **Ausrüstung (D17/D18 genommen):** "Joa mit Ausrüstung is ok. Er soll da aber nen wirklich gutes Konzept machen bzw
  das mies verfeinern das es bockt und passt." Das Konzept wird mit Zahlen bewiesen (Rechner wie
  `CombatCurveReportTest`, Bench-Läufe), bevor die Ausrüstung gebaut wird.
- **Der Rest:** "Jo klingt gut." und "Rest passt so schon grob ja." D12, D14, D15 und D19-D23 wie empfohlen; D1-D11 hat
  Robb nicht einzeln beantwortet, dort gelten die Empfehlungen. Nenne im Bericht, wo du ihnen gefolgt bist und wo du
  eine bessere Lösung genommen hast.

So arbeitest du:
- Der Kern bleibt (D12), alles andere darfst du neu denken. Die Dungeons sind ein eigener Zweig mit eigener
  Progression (A12); jeder Floor größer, schwerer, mit stärkerem Boss; bei den Bossen und Arenen darfst du ausrasten
  (A13). Wo du eine bessere Lösung als eine Empfehlung findest,
  nimm sie und begründe sie im Masterplan.
- Schritt 0 ist deine eigene Recherche: die 23 heutigen Floor-1-Räume rendern und bewerten; den heutigen Lauf im Code
  durchgehen (Planer, Gegner, Bosse, Beute, Ausrüstungs-Schleife, Bildschirme) und aufschreiben, was ein Spieler sieht
  und fühlt; Referenzen (Hypixel Catacombs, Wynncraft, RuneScape Dungeoneering, Spelunky/Hades/Gungeon-Raumdesign,
  starke Minecraft-Dungeon-Builds). Dann der Masterplan für alles (HANDOFF Abschnitt 4, Schritt 1).
- Grobe Bilder für den Masterplan, keine teuer inszenierte Vorschau, danach ohne Pause weiter. Reihenfolge als
  vertikaler Schnitt (D23): Kit und Checks, der Hub, dann **Floor 1 komplett als ganzes Erlebnis** (Räume, Gänge, Tor,
  Gegner, Wächter, Boss, Beute, Ausrüstung, Bildschirme, Java mit Tests), dann Floor 2, dann Floor 3, dann das, was
  alle Floors teilt (Ausrüstungs-Station, Cores, Zahlen-Tabelle, Floor-Freischaltung), dann der Detail-Durchgang.
  Jeder Schritt komplett und gepusht. `docs/dungeons/PROGRESS.md` sagt immer, was fertig ist und was als Nächstes
  kommt, damit Opus oder ein späterer Fable-Lauf sauber übernehmen kann, falls das Wochen-Kontingent ausgeht.
- Du schreibst auch das Java (D23): Dungeons, Items (Dungeon-Ausrüstung), BossEngine (Bosse, Gegner), Core nur wo ein
  gemeinsamer Baukasten eine kleine Ergänzung braucht. Kompilieren und Tests grün (CI `compile.yml` läuft bei jedem
  Push). Im Cloud-Container erreicht Maven die Paper- und EngineHub-Repositories nicht: das fertige Archiv
  `/mnt/project-files/cloud-build/m2-noncentral-20261204.tgz` nach `~/.m2` entpacken, Maven Central geht. Einen
  Paper-Server gibt es in der Cloud nicht; der UI-Probe-Workflow (`[probe]` in der Commit-Nachricht) zeigt Menüs und
  HUD in einem echten Client.
- Jeder Raum ist ein Set-Piece: liest sich von der Tür aus, spielt gut für eine Gruppe von vier, funktioniert in allen
  vier Drehungen, erzählt, was dort passiert ist. Jeder Gegner hat eine lesbare Bewegung mit Vorwarnung; jeder Boss das
  ganze Paket; Schaden nach Ausrüstung (Robbs Regel, `BossHits.byGear`), alle Zahlen in einer Tabelle mit
  Tests (die Dungeon-Leiter, HANDOFF 0b, neben der Combat Curve). Lampen und Möbel sind Props mit Lichtblock; keine Betten, keine Vanilla-Container oder
  Arbeitsblöcke als Deko, kein Sculk, keine Vanilla-Partikel, nichts im Chat, keine Vanilla-Titel, keine leuchtenden
  Umrisse, jede Zeile auf Englisch und Deutsch.
- Schick Robb regelmäßig Bilder und den Stand: nach dem Masterplan, nach dem Hub und nach jedem Floor, dazwischen
  wenn es etwas zu sehen gibt. Nicht auf Robbs OK warten, er kann jederzeit eingreifen.
- Schau dir deine eigenen Vorschaubilder kritisch an (jeder Raum in allen Drehungen, ganze Beispiel-Läufe pro Floor,
  jeder Gegner und Boss aus Spieler-Entfernung, jeder Tooltip und Bildschirm in beiden Sprachen) und bau neu, was
  nicht stimmt. Hilfs-Agenten sind erlaubt, wo sie die Qualität heben; den Masterplan hältst du selbst.
- Nichts geht live: kein Server, kein Merge, kein Deploy, nichts auf Robbs PC. Keine heruntergeladenen Builds ins
  öffentliche Repo. Alle Regeln in HANDOFF.md Abschnitt 7 gelten, jede wurde schon einmal gebrochen.
- Deine Nachrichten an Robb auf Deutsch.
- Am Ende: ein voller Bericht im Thread (was gebaut ist, Bilder, welche Empfehlungen du genommen hast und wo du
  abgewichen bist, Prop-Zahlen, was nur gebaut und nie im Client gesehen ist), `docs/dungeons/SOUNDS.md` für den
  nächsten Sound-Lauf und `docs/dungeons/OPUS.md` für die Live-Runde danach.
