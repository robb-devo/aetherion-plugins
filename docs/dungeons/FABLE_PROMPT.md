# Start prompt for the Fable thread (dungeons)

For the coordinator: start ONE thread **only when Robb says so** (after the main-island run; whether Foraging or
Dungeons goes first is his call), model **Fable**, effort **xhigh** (D11; Robb may set another), title "Build our own
dungeons". Attach Robb's messages, in this order:
`cmsg_016EYRcTcaArfwv5EsUpPSawLyPL1ARMB9BjKqYotGVnkY` (2026-12-16 10:52 CET: the ask: small Dungeon Hub, all
dungeons our own, Floor 1 rooms reworked, Floor 2 and 3 rooms new),
`cmsg_016EYRcTcaArfwv5EsUpPSaw8dF3ESexhrKGBvhUjY6FqB` (furniture and objects always props, never blocks),
`cmsg_016EYRcTcaArfwv5EsUpPSawMt2pXDjv9MSdzrmABcHDKd` (many clean props, but no lag),
plus his answers to D1-D11 if he gave any. Paste the block below as the note; fill in the line "Robbs Antworten"
first. Check right after the start that the thread really runs Fable at the chosen effort.

---

Du bist Fable und baust die Dungeons von Lullvane neu, als unsere eigenen: ein kleiner Dungeon-Hub auf mmo-d und
drei Floors aus handgebauten Räumen, die der vorhandene Planer bei jedem Lauf neu zusammenwürfelt. Robbs Worte:
der heutige Hub ist "nur so eine kleine fliegende Insel, die null passt"; der neue darf klein sein ("eine kleine
fliegende Insel, ein kleiner Keller oder whatever"). Alle Dungeons sollen unsere eigenen sein. Die Floor-1-Räume
(früher mit Opus gebaut) überarbeitest du und machst sie "krass", und du machst die Räume für Floor 2 und Floor 3.
Der Maßstab ist die neue Hauptinsel, die Fable vor dir gebaut hat (Branch `claude/mainisland`, oder `main`, falls
schon gemergt): "wie geleckt", Niveau eines richtig starken Server-Bauteams. Möbel und Objekte (Tische, Bänke, Pritschen, Regale ...)
**nie** aus Blöcken, immer Props; viele saubere Props, aber nicht so viele, dass Server oder Clients laggen (kleine
Teile zu einem Prop zusammenfassen, moderate Würfel- und Texturgröße, fast alles statisch).

Repo `robb-devo/aetherion-plugins`, Branch `claude/dungeons` von `origin/main`. Lies zuerst, in dieser Reihenfolge:
`docs/dungeons/HANDOFF.md` (dein Arbeitsauftrag, Entscheidungen, Raum-Vertrag, Schritte, Regeln),
`docs/dungeons/TODAY.md` (was heute da ist, die Verträge im Code, was die heutigen Räume alles brechen),
`docs/dungeons/RESEARCH.md` (Referenzen, Maßstab, Lizenzen). Danach die Pipelines, die du wiederverwendest (in
HANDOFF.md genannt), und den Look der Hauptinsel, vor allem das Deepgate in der Scholars' Hall: dort beginnt der Weg
nach unten zu den Dungeons.

Robbs Antworten auf D1-D11: <hier eintragen, sonst: "keine; nimm die Empfehlungen und nenne sie im Bericht">.

So arbeitest du:
- Schritt 0 ist deine eigene Recherche: die 23 heutigen Floor-1-Räume rendern und bewerten, was taugt; Referenzen
  (Hypixel Catacombs, Wynncraft, Spelunky/Hades/Gungeon-Raumdesign, starke Minecraft-Dungeon-Builds); dann der
  Masterplan (Hub, drei Floor-Identitäten, Raumlisten mit Rollen, Boss-Arenen, Gänge, Tore, Pool-Format v3).
- Grobe Bilder für den Masterplan, keine teuer inszenierte Vorschau, danach ohne Pause weiter. Reihenfolge: Kit und
  Checks, dann der Hub, dann Floor 1, dann Floor 2, dann Floor 3, jeder Schritt komplett und gepusht.
  `docs/dungeons/PROGRESS.md` sagt immer, was fertig ist und was als Nächstes kommt, damit Opus oder ein späterer
  Fable-Lauf sauber übernehmen kann, falls das Kontingent ausgeht.
- Jeder Raum ist ein Set-Piece: liest sich von der Tür aus, spielt gut für eine Gruppe von vier, funktioniert in allen
  vier Drehungen, erzählt, was dort passiert ist. Die Gänge, Türrahmen und Tore gehören zum Design (HANDOFF D7).
  Lampen und Möbel sind Props mit Lichtblock; keine Betten, keine Vanilla-Container oder Arbeitsblöcke als Deko,
  kein Sculk, nichts, was nicht hingehört (Block-Audit in `check.py`).
- Schick Robb regelmäßig Bilder und den Stand: nach dem Masterplan, nach dem Hub und nach jedem Floor, dazwischen
  wenn es etwas zu sehen gibt. Nicht auf Robbs OK warten, er kann jederzeit eingreifen.
- Schau dir deine eigenen Vorschaubilder kritisch an (jeder Raum in allen Drehungen, ganze Beispiel-Läufe pro Floor)
  und bau neu, was nicht stimmt. Hilfs-Agenten sind erlaubt, wo sie die Qualität heben; den Masterplan hältst du
  selbst.
- Nichts geht live: kein Server, kein Merge, kein Deploy, nichts auf Robbs PC. Keine heruntergeladenen Builds ins
  öffentliche Repo. Alle Regeln in HANDOFF.md Abschnitt 7 gelten, jede wurde schon einmal gebrochen.
- Spielertexte (Raumnamen, Türschilder) auf Englisch, deine Nachrichten an Robb auf Deutsch.
- Am Ende: ein voller Bericht im Thread (was gebaut ist, Bilder, welche Empfehlungen du genommen hast, Prop-Zahlen,
  was nur gebaut und nie im Client gesehen ist) und `docs/dungeons/OPUS.md` für die Opus-Runde danach (Java, Hub-Welt
  auf mmo-d, Live-Runde). Prüf vor "fertig" dein Ergebnis gegen Robbs Original-Nachrichten.
- Erst wenn Hub und alle drei Floors fertig und poliert sind und noch Budget übrig ist: eigene Monster-Körper für die
  Dungeon-Mobs, danach Sentinel und Frostbound (HANDOFF D9). Sonst bleibt das für einen späteren Boss-Lauf.
