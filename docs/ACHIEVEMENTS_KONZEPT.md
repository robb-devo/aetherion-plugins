# Achievements statt Codex — Konzept

Stand 2026-12-06. Nur Konzept: kein Code, kein Deploy. Grundlage: der Codex-Code
(`AetherionItems/.../items/codex/*`, 26 Dateien), `docs/CODEX_SKILLS_OVERHAUL.md`, `docs/PROJECT_STATE.md`
und die Fortschrittssysteme Skills (`skill/*`), Mastery (Ore/Crop/Grove, Angler's Log, Assay Ledger), Pets
(Aetherlex), Strands (`quests/listener/Strands`), Lullveins (`mining/lullveins/*`) und `progress/PathLadder`.
In PROJECT_STATE steht seit dem vierten Durchlauf: „Achievements replacing the Codex are parked (his word, earliest
Wednesday)“. Dieses Papier ist die Vorlage für diesen Mittwoch.

Arbeitsname im Spiel: **Taten** (EN **Deeds**). Robb kann ihn ändern (siehe „Offene Entscheidungen“). Im Text unten
steht „Tat“ für ein Achievement.

---

## 1. Regeln (gelten für jede Zeile unten)

1. **Nichts im Chat.** Keine Zeile beim Erreichen, kein `[CLAIM]`-Knopf, keine Sammelmeldung. Der Chat ist für
   Menschen (Regel vom 2026-12-05).
2. **Keine Vanilla-Anzeigen.** Kein `showTitle`/`sendTitle`, keine Vanilla-Advancements, keine Vanilla-Toasts, kein
   Bossbar-Missbrauch. Die Vanilla-Advancements werden abgeschaltet (spigot.yml `advancements.disabled` bzw.
   `disable-saving`, Gamerule `announceAdvancements false`); die Toasts filtert Core schon für Rezepte
   (`RecipeToasts`), das wird auf Advancement-Toasts erweitert. Vor dem Bau auf dem Test-Server prüfen, welcher Weg
   in Paper 1.21.1 sauber greift.
3. **Nur eigene Anzeigen:** Notiz unter dem Kompass (`HudNotes`), das Banner der Status-Kachel oben links (wie beim
   Level-up), die Journal-Seite. Sonst nichts.
4. **Kein Spam** (genaue Regeln in Abschnitt 6): kleine Stufen sind leise, mehrere Taten kurz nacheinander werden zu
   einer Notiz, nichts während Film, Bosskampf oder Gespräch, Neulinge auf Morningbell bekommen eine
   Zusammenfassung am Ende statt Einzelmeldungen.
5. **Sparsame Belohnung.** Die meisten Taten geben nur Punkte. Etwas Greifbares gibt es nur bei der letzten Stufe
   wichtiger Taten und bei wenigen einzelnen Meilensteinen. Kein Abholen: was eine Tat gibt, kommt sofort.
6. **Keine doppelte Bezahlung.** Systeme, die schon selbst zahlen (Ore/Crop/Grove Mastery, Angler's Log, Assay
   Ledger, Aetherlex-Kugeln, Lullveins-Fundstücke, Morningbell-EXP, Strand-Schritte), bekommen in den Taten **nur
   Punkte**. Die Tat würdigt, das System zahlt.

---

## 2. Was es heute gibt (kurz)

| System | Was es zählt / tut | Wo |
|---|---|---|
| **Codex: Collection** | 76 Einträge (Erze, Stein, Holz, Erde, Feldfrüchte, Fänge, Nether, Sonstiges), je 9 Stufen I–IX, zahlt Münzen + EXP + Scherben beim Abholen | `CodexService` (`codex.yml` → `blocks`), `CodexTiers`, `CodexRewards` |
| **Codex: Bestiary** | ~110 Mobs (Borderlands, Nether, End, Tiere, Wasser, 10 Meereswesen, Dungeon) + alle BossEngine-Bosse live, Varianten Sturdy/Brute/Crypt | `codex.yml` → `kills`, `bosses`, `variants` |
| **Codex: Meilensteine** | alle 10 Stufen eines Buchs: Collection +1 Fortune, Bestiary +1 Damage +2 Health (dauerhaft) | `CodexPerks`, `CodexMilestonesGUI` |
| **Codex: Boss Journal** | Bossliste, Kills, Beute sichtbar ab dem ersten Kill | `DungeonJournalGUI`, `BossJournal` |
| **Codex: Chronik** | Story-Fundstücke als Buchseiten | `ChronicleGUI` (liest Quests `StoryAccess`) |
| **Codex: Skill-Siegel** | erste Seltenheit eines Skills (Level 30/60/90/120/150) zahlt Münzen + Scherben | `SkillSeals` (Schlüssel `s:<skill>` im Codex) |
| **Codex: Meldungen** | Chat-Zeile mit `[CLAIM]` als Rückfall, Karte, Titel bei IX und Meilenstein | `CodexNotices` |
| Skills | Combat, Mining, Foraging, Farming, Fishing, Dungeon: Level 1–150, Seltenheit alle 30 Level, Talente | `AetherSkill`, `SkillProgression` |
| Aetherion Level | Kontostufe, Talentplätze bei 1/5/10/20/35/50/75 | `SkillService`, `AetherionLevel` |
| Mastery | Ore I–VII, Crop I–VI, Grove I–VII je Sorte, Angler's Log 10 Ränge, Assay Ledger (Meilensteine, Sammlerrang, Probenschrank) | Isle-Plugins |
| Pets | 75 Arten, Seltenheiten, Shiny, Pet-Level, Aetherlex mit Kugel-Belohnung alle 3 Arten | Aethermobs |
| Strands | eine Straße hält den Pfeil (Mining voll, die anderen bis zur Insellektion) | `Strands` |
| Lullveins | Resonanzlauf, 6 Säulen, 16 Fundstücke, Lullbohrer Kopf I–V / Motor I–IV / Tank I–III | `mining/lullveins` |
| Pfad | 9 Meilensteine, nur Anzeige | `PathLadder` |

**Wichtig für den Umbau:** Die *Zähler* des Codex (`kills`, `blocks`, `bosses`, `variants`, `found`) werden von
anderen Systemen gelesen: Assay Ledger und `MineSkills` (Mining), `ForageBridge` (Foraging), `Strands` und
`StoryState` (Quests), `PathLadder`, `ProgressionService`, `FenceService`, `SamuraiVictoryRewards`. Diese Zähler
**bleiben** (als „Zählwerk“), nur Oberfläche, Abholen, Meldungen und Codex-Perks gehen.

---

## 3. Aufbau des Systems

- **Tat** = eine Bedingung. Entweder **einzeln** (einmal erreicht, fertig) oder **gestuft** (I bis höchstens V).
- **Punkte**: einzeln 10 (schwer 25, geheim 15); gestuft I 5 · II 10 · III 15 · IV 25 · V 40.
- **Tatenrang** 1–10 aus der Punktesumme über alle Kategorien. Rang 10 liegt bei etwa 75 % aller Punkte (genaue
  Schwellen werden beim Bau ausgezählt, Vorschlag: 20 · 60 · 120 · 220 · 380 · 600 · 900 · 1.300 · 2.000 · 75 %).
- **Kategorie-Siegel**: wer in einer Kategorie die Hälfte bzw. alle Punkte hat, bekommt ihr Siegel in Bronze bzw.
  Gold (nur Anzeige auf der Profil- und Übersichtsseite).
- **Geheime Taten** (◆): Name und Bedingung stehen erst nach dem Erreichen da; vorher „???“ mit einem kleinen Hinweis.
- **Rückwirkend**: Beim Start wird aus Zählwerk, Skill-Leveln, Quest-Marken und PDC-Flags berechnet, was jemand schon
  hat. Das gibt Punkte, aber **keine** Einzelmeldungen und keine nachträglichen Sachbelohnungen außer den
  Codex-Ausgleich (Abschnitt 8).

### Belohnungsarten (sparsam)

| Art | Wann | Beispiel |
|---|---|---|
| nur Punkte | Normalfall (~75 % aller Stufen) | — |
| Scherben | letzte Stufe wichtiger Taten | 40–150 Scherben |
| EXP (Konto) | wenige frühe Meilensteine, klein | 25–60 EXP |
| ein Gegenstand, der passt | sehr selten | 1 Seltene Fangkugel |
| **Wappenrand** (kosmetisch) | jeder zweite Tatenrang | der Rand um das Level-Wappen oben links wechselt: Eisen → Kupfer → Silber → Gold → Aether |
| dauerhafter Bonus | ersetzt die Codex-Perks, siehe 3.1 | +2 Fortune |

### 3.1 Ersatz für die Codex-Perks

Heute: Collection je 10 Stufen +1 Fortune, Bestiary je 10 Stufen +1 Damage +2 Health, ohne Obergrenze.
Neu, mit Deckel:

- Bergbau, Holz & Hain, Feld & Hof, Angeln: bei Bronze-Siegel +1 Fortune, bei Gold-Siegel +1 weitere → höchstens
  **+8 Fortune**.
- Kampf & Jagd, Bosse & Dungeons: Bronze +1 Damage +2 Health, Gold noch einmal → höchstens **+4 Damage +8 Health**.

Schalter wie heute (`codex-perks` wird zu `deeds.perks`). Zahlen sind ein Vorschlag, Robb entscheidet.

---

## 4. Kategorien und Taten

Zwölf Kategorien (passen als 2 × 6 Kacheln auf die Übersichtsseite). Spalten: Bedingung, Stufen, Belohnung
(„—“ = nur Punkte). Zahlen in Klammern sind die Stufen-Schwellen.

### 4.1 Weg & Charakter (13)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| W01 | Erste Glocke | erste Lektion auf Morningbell geschafft | einzeln | — |
| W02 | Morningbell gemeistert | alle Lektionen der Insel | einzeln | — |
| W03 | Gestempelt | Miss Ledgers Stempel | einzeln | — |
| W04 | Sattelfest | das erste eigene Pferd von Temper | einzeln | — |
| W05 | Eine Straße gewählt | einen Strand bei Ledger gewählt | einzeln | — |
| W06 | Straße zu Ende | einen Strand ganz abgeschlossen | einzeln, schwer | 60 EXP |
| W07 | Aetherion Level | Kontostufe (5 · 10 · 20 · 50 · 75) | I–V | V: 100 Scherben |
| W08 | Volle Hand | alle freien Talentplätze belegt | einzeln | — |
| W09 | Garderobe | drei Loadouts gespeichert | einzeln | — |
| W10 | Allrounder | alle sechs Skills mindestens auf (10 · 30 · 60) | I–III | III: 50 Scherben |
| W11 | Der Pfad | Pfad-Meilensteine erreicht (3 · 6 · 9) | I–III | — |
| W12 | Treue | an verschiedenen Tagen eingeloggt (7 · 30 · 100) | I–III | — |
| W13 ◆ | Noch einmal von vorn | `/tutorial replay` ganz durchgespielt | einzeln | — |

### 4.2 Kampf & Jagd (16)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| K01 | Hildes Schülerin/Schüler | Hildes Kampflektion geschafft | einzeln | — |
| K02 | Erste Parade | saubere Parade gegen einen echten Gegner (nicht der Strohmann) | einzeln | — |
| K03 | Gelb heißt Schild | saubere Paraden (25 · 250 · 1.000) | I–III | — |
| K04 | Rot heißt Rolle | Rollen durch einen roten Angriff (10 · 100 · 500) | I–III | — |
| K05 | Grenzgänger | Kills in den Borderlands (100 · 1.000 · 5.000 · 20.000 · 50.000) | I–V | V: 100 Scherben |
| K06 | Drei Gesichter | je eine Sturdy-, Brute- und Crypt-Variante besiegt | einzeln | — |
| K07 | Variantenjäger | Varianten-Kills (50 · 250 · 1.000) | I–III | — |
| K08 | Trollbezwinger | Erztrolle besiegt (1 · 10 · 50 · 200) | I–IV | — |
| K09 | Bestiarium | verschiedene Monsterarten besiegt (10 · 25 · 40 · 60) | I–IV | IV: 60 Scherben |
| K10 | Nether-Kenner | verschiedene Nether-Arten (5 · alle 11) | I–II | — |
| K11 | Am Ende der Welt | Endermite, Shulker und Enderdrache besiegt | einzeln, schwer | — |
| K12 | Seltene Gegner | Warden, Elder Guardian, Evoker und Ravager je einmal | einzeln, schwer | — |
| K13 | Ungebrochen | Kills am Stück ohne Tod (50 · 200 · 1.000) | I–III | — |
| K14 | Mit Stahl | das Iron Combat Sword geschmiedet | einzeln | — |
| K15 | Kampfkunst | Combat-Skill (30 · 60 · 90 · 120 · 150) | I–V | III: 40 · V: 150 Scherben |
| K16 ◆ | Faustrecht | einen „Tough“-Gegner ohne Waffe in der Hand besiegt | einzeln | — |

### 4.3 Bosse & Dungeons (18)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| B01 | Die Krabbe | die Krabbe auf Morningbell besiegt | einzeln | — |
| B02 | Old Clanger | Old Clanger besiegt | einzeln | — |
| B03 | Der erste Ritus | einen Ritus-Boss am Altar besiegt | einzeln | — |
| B04 | Die Vier vom Altar | Hollow Lurker, McNugget, Bridge Troll und Skuldugery je einmal | einzeln, schwer | 50 Scherben |
| B05 | Bossjäger | Bosskills gesamt (5 · 25 · 100 · 250 · 500) | I–V | — |
| B06 | Bossbuch | verschiedene Bosse besiegt (3 · 8 · 15 · 25 · alle) | I–V | V: 150 Scherben |
| B07 | Erste Etage | Prototype Sentinel (Etage 1) besiegt | einzeln | — |
| B08 | Kammerwächter | Chamber Warden besiegt (1 · 10 · 50) | I–III | — |
| B09 | Etagenläufer | Dungeon-Etagen abgeschlossen (1 · 10 · 50 · 150) | I–IV | — |
| B10 | Asche | die Ashes-Etage abgeschlossen | einzeln | — |
| B11 | Endlos | Endless: Welle erreicht (10 · 25 · 50) | I–III | — |
| B12 | Pathwarden | Pathwarden besiegt | einzeln, schwer | — |
| B13 | Helios | Helios besiegt | einzeln, schwer | — |
| B14 | World Eater | World Eater besiegt | einzeln, schwer | — |
| B15 | Samurai | den Samurai besiegt | einzeln, schwer | — |
| B16 | Aetherion | den Aetherion-Endboss besiegt | einzeln, schwer | 250 Scherben |
| B17 | Dungeon-Kunde | Dungeon-Skill (30 · 60 · 90 · 120 · 150) | I–V | III: 40 · V: 150 Scherben |
| B18 ◆ | Unberührt | einen Boss besiegt, ohne Schaden zu nehmen | einzeln | — |

### 4.4 Bergbau (21)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| M01 | Erste Schicht | die erste Schicht beim Foreman | einzeln | — |
| M02 | Bergmannskluft | Mining-Rüstung aus Kupfer komplett + Survey Token | einzeln | — |
| M03 | Gestempelt vom Vermesser | Stempel des Surveyors | einzeln | — |
| M04 | Old Wicks Lektion | Wicks Lektion auf der Mining Isle | einzeln | — |
| M05 | Im Takt | perfekte Steady-Pick-Serien (1 · 25 · 100) | I–III | — |
| M06 | Diamantspitze | die Diamond Mining Pickaxe | einzeln | — |
| M07 | Erzader | Erz insgesamt abgebaut (500 · 5.000 · 25.000 · 100.000 · 500.000) | I–V | V: 100 Scherben |
| M08 | Erzmeister | höchste Ore Mastery in einer Familie (IV · VII) | I–II | — |
| M09 | Breiter Fels | Ore Mastery I in allen Erzfamilien | einzeln | — |
| M10 | Probenschrank | Proben im Schrank (5 · 15 · alle) | I–III | — |
| M11 | Herzstein | der erste Heartstone | einzeln | — |
| M12 | Sammlerrang | Assay-Sammlerrang (1 · 3 · 5) | I–III | — |
| M13 | Ottos Aufträge | Foreman Contracts erledigt (1 · 10 · 50 · 200) | I–IV | — |
| M14 | Ganz unten | mit dem Lift die unterste Station erreicht | einzeln | — |
| M15 | Alle Reviere | Bezirke der Mining Isle betreten (11 · alle 22) | I–II | — |
| M16 | Wicks Lampen | alle verlorenen Lampen gefunden | einzeln | — |
| M17 | Kips Bahn | einmal mit Kips Erzbahn gefahren | einzeln | — |
| M18 | Verdichtet | den ersten Compacted-Block hergestellt | einzeln | — |
| M19 | Branns Steine | Upgrade Stone geschmiedet (II · III · IV) | I–III | — |
| M20 | Bergbau-Kunde | Mining-Skill (30 · 60 · 90 · 120 · 150) | I–V | III: 40 · V: 150 Scherben |
| M21 ◆ | Glück im Unglück | eine Grubengefahr überlebt | einzeln | — |

### 4.5 Lullveins (13)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| L01 | Hinab | zum ersten Mal in den Lullveins | einzeln | — |
| L02 | Kalles Kette | mit dem Kettenlift einmal von der Hölle bis in den Himmel | einzeln | — |
| L03 | Stimmen | Himmels- und Glutstimmen gesammelt (25 · 250 · 1.000) | I–III | — |
| L04 | Das Herz klingt | Resonanzläufe beendet (1 · 10 · 50 · 100) | I–IV | — |
| L05 | Himmelsfunde | alle 8 Fundstücke im Himmel | einzeln | — |
| L06 | Höllenfunde | alle 8 Fundstücke in der Hölle | einzeln | — |
| L07 | Die Lullknappen | alle 16 Fundstücke | einzeln, schwer | — |
| L08 | Bohrkopf | Lullbohrer-Kopf (III · V) | I–II | — |
| L09 | Volle Maschine | Motor IV und Tank III | einzeln, schwer | — |
| L10 | Aderstoß | Erze per Vein Burst (100 · 1.000) | I–II | — |
| L11 | Splitter | Lull-Splitter gesammelt (100 · 1.000) | I–II | — |
| L12 | Stollengänger | alle drei Sohlen beider Hälften betreten | einzeln | — |
| L13 ◆ | Schwarzes Herz | einen Netherite-Block in der Hölle abgebaut | einzeln | — |

### 4.6 Holz & Hain (13)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| H01 | Erster Baum | den ersten Baum gefällt (Kerbe und Schläge) | einzeln | — |
| H02 | Goldener Punkt | den Goldpunkt getroffen (10 · 100 · 1.000) | I–III | — |
| H03 | Axt im Takt | perfekte Axt-Serien (1 · 25 · 100) | I–III | — |
| H04 | Holzfäller | Bäume gefällt (50 · 500 · 2.500 · 10.000 · 25.000) | I–V | V: 100 Scherben |
| H05 | Holzkenner | verschiedene Holzarten gefällt (4 · 8 · alle) | I–III | — |
| H06 | Hainmeister | höchste Grove Mastery in einer Holzart (IV · VII) | I–II | — |
| H07 | Hüter dreier Haine | Grove Mastery VII in drei Holzarten | einzeln, schwer | — |
| H08 | Titan | den ersten Titan-Baum gefällt | einzeln | — |
| H09 | Kernholz | das erste Heartwood | einzeln | — |
| H10 | Kronfund | Crown Finds (1 · 25 · 100) | I–III | — |
| H11 | Hainlektion | die Lektion auf der Foraging-Insel | einzeln | — |
| H12 | Wetterfest | bei jeder Forage-Wetterlage einen Baum gefällt | einzeln | — |
| H13 | Foraging-Kunde | Foraging-Skill (30 · 60 · 90 · 120 · 150) | I–V | III: 40 · V: 150 Scherben |

### 4.7 Feld & Hof (13)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| F01 | Erste Ernte | die erste reife Pflanze geerntet | einzeln | — |
| F02 | Erntehelfer | reife Ernte (500 · 5.000 · 25.000 · 100.000 · 250.000) | I–V | V: 100 Scherben |
| F03 | Fruchtfolge | verschiedene Feldfrüchte geerntet (5 · 10 · alle) | I–III | — |
| F04 | Feldmeister | höchste Crop Mastery in einer Frucht (IV · VI) | I–II | — |
| F05 | Breites Feld | Crop Mastery I in allen Früchten | einzeln | — |
| F06 | Vogelscheuche | Vogel- oder Krähenüberfall abgewehrt (1 · 10 · 50) | I–III | — |
| F07 | Ernteaufträge | Harvest Orders erledigt (1 · 10 · 50 · 200) | I–IV | — |
| F08 | Backstube | im Bakehouse gebacken (1 · 100 · 1.000) | I–III | — |
| F09 | Marktstand | Waren am eigenen Marktstand verkauft (1 · 100 · 1.000) | I–III | — |
| F10 | Tierpflege | Tiere in den Gehegen gefüttert (10 · 100 · 500) | I–III | — |
| F11 | Reifer Glanz | den Reife-Glanz getroffen (10 · 100) | I–II | — |
| F12 | Feldlektion | die Lektion auf der Farming-Insel | einzeln | — |
| F13 | Farming-Kunde | Farming-Skill (30 · 60 · 90 · 120 · 150) | I–V | III: 40 · V: 150 Scherben |

### 4.8 Angeln (13)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| A01 | Erster Fang | den ersten Fisch gelandet | einzeln | — |
| A02 | Angler | Fänge (50 · 500 · 2.500 · 10.000) | I–IV | IV: 100 Scherben |
| A03 | Artenbuch | verschiedene Arten im Angler's Log (5 · 15 · 30 · alle) | I–IV | — |
| A04 | Trophäe | erste Trophäe in Silber · Gold · Rekord | I–III | — |
| A05 | Anglerrang | Rang im Angler's Log (3 · 6 · 10) | I–III | — |
| A06 | Etwas Schweres | das erste Meereswesen gelandet | einzeln | — |
| A07 | Meereswesen | verschiedene Meereswesen (3 · 6 · alle 10) | I–III | — |
| A08 | Schatz | Schätze geangelt (1 · 25 · 100) | I–III | — |
| A09 | Sauberer Anschlag | perfekte Anschläge (10 · 100 · 500) | I–III | — |
| A10 | Seelektion | die Lektion auf der Fishing-Insel | einzeln | — |
| A11 | See-Ereignis | beim See-Ereignis mitgemacht (1 · 10) | I–II | — |
| A12 | Fishing-Kunde | Fishing-Skill (30 · 60 · 90 · 120 · 150) | I–V | III: 40 · V: 150 Scherben |
| A13 ◆ | Alter Stiefel | 100 Mal Kram geangelt | einzeln | — |

### 4.9 Gefährten (12)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| G01 | Erster Gefährte | das erste Pet gefangen | einzeln | — |
| G02 | Aetherlex | Arten im Aetherlex (5 · 15 · 30 · 50 · 75) | I–V | V: 1 Seltene Fangkugel |
| G03 | Seltene Funde | erstes Pet der Seltenheit Rare · Epic · Legendary | I–III | — |
| G04 | Schimmer | das erste Shiny | einzeln, schwer | — |
| G05 | Fänger | gefangene Pets (10 · 100 · 500) | I–III | — |
| G06 | Goldenes Fenster | Fang im besten Fenster (25 · 250) | I–II | — |
| G07 | Morningbells Wildnis | alle 13 wilden Arten von Morningbell gefangen | einzeln | — |
| G08 | Lebensräume | Habitate entdeckt (5 · 15 · alle) | I–III | — |
| G09 | Ausgewachsen | ein Pet auf seiner Höchststufe | einzeln | — |
| G10 | Galopp | Blöcke im Galopp (1.000 · 10.000 · 50.000) | I–III | — |
| G11 | Karawane | auf einem Kamel geritten | einzeln | — |
| G12 ◆ | Aufstieg | einen Drachen aufsteigen lassen (Dragon Ascension) | einzeln | — |

### 4.10 Handwerk & Handel (12)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| C01 | Erstes Werk | den ersten Gegenstand hergestellt | einzeln | — |
| C02 | Rezeptbuch | verschiedene Rezepte hergestellt (10 · 50 · 150 · alle) | I–IV | IV: 100 Scherben |
| C03 | Feine Arbeit | erstes Werk der Seltenheit Rare · Epic · Legendary · Mythic | I–IV | — |
| C04 | Gesockelt | den ersten Booster am Amboss eingesetzt | einzeln | — |
| C05 | Aufwertung | Upgrade-Rituale am Amboss (1 · 10 · 50) | I–III | — |
| C06 | Knochenpfropf | den ersten Bonegraft gesetzt | einzeln | — |
| C07 | Basar | erster Kauf und erster Verkauf im Basar | einzeln | — |
| C08 | Zuschlag | eine Auktion gewonnen | einzeln | — |
| C09 | Händlerseele | Münzen verdient, Lebenszeit (10.000 · 100.000 · 1 Mio · 10 Mio) | I–IV | — |
| C10 | Hammerschläge | Forge Marks bei Brann gekauft (1 · 5 · alle) | I–III | — |
| C11 | Volle Taschen | das Lager über drei Seiten genutzt | einzeln | — |
| C12 ◆ | Fließband | mit Shift auf einmal 576 Stück hergestellt | einzeln | — |

### 4.11 Insel & Gilde (13)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| I01 | Eigenes Land | die eigene Insel betreten | einzeln | — |
| I02 | Corins Rundgang | Corins Tour ganz | einzeln | — |
| I03 | Erste Linie | die erste Produktionslinie läuft | einzeln | — |
| I04 | Steinbrüche | Steinbrüche gebaut (1 · 5 · 15) | I–III | — |
| I05 | Förderband | Bandstücke verlegt (10 · 50 · 200) | I–III | — |
| I06 | Fabrikziele | Fabrikziele erreicht (1 · 5 · alle) | I–III | — |
| I07 | Inselaufträge | Inselaufträge erledigt (1 · 10 · 50) | I–III | — |
| I08 | Landbesitzer | Land gekauft (1 · 5 · alles) | I–III | — |
| I09 | Dock Marks | die erste Dekoration für Dock Marks | einzeln | — |
| I10 | Luftschiff | mit dem Luftschiff gereist | einzeln | — |
| I11 | Gilde | einer Gilde beigetreten oder eine gegründet | einzeln | — |
| I12 | Gildeninsel | auf der Gildeninsel mitgebaut | einzeln | — |
| I13 | Nachbarn | fremde Inseln besucht (1 · 10) | I–II | — |

### 4.12 Entdecker (13)

| # | Tat | Bedingung | Stufen | Belohnung |
|---|---|---|---|---|
| E01 | Ortskunde | benannte Orte betreten (10 · 25 · 50 · alle) | I–IV | IV: 100 Scherben |
| E02 | Das Festland | alle zehn Festland-Orte (Capital, Harbour, Farm, Timber Yard, beide Ore Ridges, Borderlands, Shabby Mine, Skyreach Summit, Whisperwood Shrine) | einzeln | — |
| E03 | Gipfel | Skyreach Summit erreicht | einzeln | — |
| E04 | Sechs Truhen | alle versteckten Truhen auf Morningbell | einzeln | — |
| E05 | Gipfelglocke | die Glocke auf Morningbells Gipfel geläutet | einzeln | — |
| E06 | Kuriositäten | Kuriositäten gefunden (5 · 10 · alle 20) | I–III | — |
| E07 | Grüfte | Krypten entdeckt (1 · 5 · alle) | I–III | — |
| E08 | Chronik | Story-Fundstücke (1 · 5 · alle) | I–III | — |
| E09 | Exil | zum ersten Mal im Exil angekommen | einzeln | — |
| E10 | Himmelspfad | den Sky Path im Hub geschafft · unter der Bestzeit-Marke | I–II | — |
| E11 | Entenfamilie | alle Entenküken im Hub gefunden | einzeln | — |
| E12 | Mondtor | zum ersten Mal durch das Mondtor | einzeln | — |
| E13 ◆ | Quietsch | Robbs Gummiente auf Morningbell gefunden | einzeln | — |

**Summe: 170 Taten** (davon 9 geheim) in 12 Kategorien, jede zwischen 12 und 21.

---

## 5. Pop-up im HUD-Stil

Platz: **unter dem Kompass, oben rechts** — dort, wo heute schon `HudNotes` die kleinen Hinweise zeigt (Robb,
2026-12-02: „wirklich nur so subtile kleine Pop-up-Infos rein. Große Sachen weiterhin über die Mitte“). Die Mitte
oben bleibt nur für Boss/Event (`HudTop`), die Mitte des Bildschirms für Gespräch und große Karten.

### 5.1 Tat-Notiz (normale Tat, letzte Stufe, einzelne Tat)

Eine eigene Notiz-Art mit eigener Platte, gleiche Breite wie die Karten (bis 168 px), höchstens drei Zeilen.

```
                                         ┌─ Kompass ───────────────┐
                                         │      N  ·  ·  E  ·      │
                                         └─────────────────────────┘
                                           Mining Isle · Ore Ridge     ← Ortsplatte (wie heute)
                                         ┌──┬──────────────────────┐
                                         │⛏ │ TAT · ERZMEISTER II   │  ← Titel in Gold, Kategorie-Symbol im Sockel
                                         │  │ Ore Mastery VII: Eisen │  ← was erreicht wurde
                                         │  │ +25 Punkte            │  ← Belohnung, nur wenn es eine gibt
                                         ├──┴──────────────────────┤
                                         │▓▓▓▓▓▓▓▓▓▓▓▓▓▓░░░░░░░░░░░│  ← Zeitstreifen läuft ab (wie bei Notizen)
                                         └─────────────────────────┘
```

- Rahmen: die Notiz-Platte aus `gen_carrier.py` mit **goldenem Akzent links** (Notizen haben ihre Farbe als Akzent;
  Gold ist für Taten reserviert). Das Kategorie-Symbol sitzt in einem Sockel wie bei den Karten.
- Kommt mit **einem Lichtpuls** herein, Streifen läuft 6 s ab, wird dunkler und geht (gleiches Verhalten wie
  `HudNotes`). Eigener Klang statt Notiz-Glöckchen: Ereignis `aetherion:ui.deed` in `sounds_ui.json` (Robb nimmt
  ihn mit ElevenLabs auf, wie die Level-up-Klänge). Bis dahin: Amethyst-Glocke tiefer gestimmt.
- Text immer in der Sprache des Spielers (eine Sprache pro Spieler, wie überall).

### 5.2 Kurz-Notiz (Zwischenstufe I–IV)

Eine Zeile, 3 s, **kein Klang**, kein Puls:

```
                                         ┌──┬──────────────────────┐
                                         │🌾│ Erntehelfer III  +15  │
                                         └──┴──────────────────────┘
```

### 5.3 Sammel-Notiz

Drei oder mehr Taten innerhalb von 20 s werden **eine** Notiz:

```
                                         ┌──┬──────────────────────┐
                                         │✦ │ 3 TATEN               │
                                         │  │ Erster Baum · Titan · │
                                         │  │ Kernholz      +30     │
                                         └──┴──────────────────────┘
```

### 5.4 Großer Moment: Tatenrang oder Gold-Siegel

Nur dann geht es über die **Status-Kachel oben links**, genau wie das Level-up-Banner des vierten Durchlaufs (Banner
mit Ring und eigenem Klang), nie als Vanilla-Titel:

```
┌────────────────────────────────┐
│ (◆12)  ████████████░░  HP      │  ← Wappen bekommt kurz einen Ring, danach den neuen Rand
│        ███████        Ausdauer │
│        EXP ▓▓▓▓▓░░░            │
├────────────────────────────────┤
│  TATENRANG 4 · Kupferrand      │  ← Banner fährt unter der Kachel aus, 3 s, dann weg
└────────────────────────────────┘
```

Der neue Wappenrand bleibt danach dauerhaft um das Level-Wappen. Das ist die einzige dauerhafte Spur der Taten
auf dem Bildschirm: keine Zahl, kein Zähler, nichts Neues im HUD.

### 5.5 Ohne Pack-HUD

Klassisches HUD oder Pack aus: Hinweis kurz über der Hotbar (`ActionBarLane`, niedrige Priorität), sonst nichts.
Kein Chat-Rückfall (heute fällt `CodexNotices` auf den Chat zurück, das entfällt).

---

## 6. Gegen Spam

| Regel | Wert |
|---|---|
| Höchstens eine Tat-Notiz gleichzeitig sichtbar | die andere wartet in der `HudNotes`-Schlange |
| Abstand zwischen zwei Tat-Notizen | mindestens 8 s |
| Sammeln | 3+ Taten in 20 s → eine Sammel-Notiz |
| Zwischenstufen | Kurz-Notiz ohne Klang (5.2) |
| Stille Momente | während Film (`CineCam`), Bosskampf (HudTop-Stufe BOSS aktiv), offenem Gespräch/großer Karte, offener Journal-Seite und 5 s nach Schaden: warten, danach zeigen |
| Neulinge | auf Morningbell (mmo-t, Lektion läuft) wird gar nichts gezeigt; am Ende der Insel **eine** Karte „Taten auf Morningbell: 6“ beim Abschied, danach normal |
| Rückwirkende Taten | keine Einzelmeldung; einmal eine leise Notiz „Deine bisherigen Leistungen: 58 Taten übertragen“ |
| Einstellung | Journal › Settings › Taten-Hinweise: **alle** / **nur große** / **aus** (Standard: alle) |
| Journal-Buch | statt Meldung ein kleiner Glanz auf der Taten-Kachel im Journal, bis die Seite einmal offen war |

---

## 7. GUI im Journal

Das Kapitel **Codex** im Journal wird zum Kapitel **Taten** (gleicher Platz, `CODEX_SLOT`, gleiche Ribbon-Farbe
oder eine neue in Gold). Alle Seiten sind Journal-Seiten (`JournalPage.leaf`, Leder, Papier, Falz, Plakette mit
Pfad), 6 Reihen. `/taten` (EN `/deeds`) öffnet die Übersicht.

### 7.1 Übersicht — `TATEN`

```
Reihe 0  [Profil+Rang]  ·  Tatenrang 4 · 312 Punkte · nächster Rang bei 380 (Streifen)       [?]
Reihe 1  [Weg]  [Kampf]  [Bosse]  [Bergbau]  [Lullveins]  [Holz]
Reihe 2  [Feld] [Angeln] [Gefährten] [Handwerk] [Insel] [Entdecker]
Reihe 3  Fast geschafft →  [ ][ ][ ][ ][ ]    (die fünf Taten mit dem kleinsten Rest)
Reihe 4  Zuletzt →  [ ][ ][ ]                  [Ranglisten]   [Siegel]
Reihe 5  [Zurück]                                [Hinweise: alle]
```

- Kategorie-Kachel: Symbol, Name, darunter „9/21 · Bronze“ und ein dünner Streifen. Gesperrte Kategorien (z. B.
  Lullveins vor dem ersten Besuch) zeigen ein Schloss und den Hinweis, wie man hinkommt.
- „Fast geschafft“: Klick zeigt den Weg, wo es einen gibt (der Lichtkomet aus dem Journal), sonst die Detailseite.

### 7.2 Kategorie — `TATEN · BERGBAU`

```
Reihe 0  [Kategorie-Siegel]  9/21 · 185/420 Punkte · Bronze ✓ · Gold bei 420        [Filter: alle]
Reihe 1  [M01][M02][M03][M04][M05][M06][M07]
Reihe 2  [M08][M09][M10][M11][M12][M13][M14]
Reihe 3  [M15][M16][M17][M18][M19][M20][M21]
Reihe 4  (frei für bis zu 25)
Reihe 5  [Zurück]                [Sortieren]                         [Nächste Kategorie →]
```

Karte einer Tat (Gegenstand mit Text):
- **Erreicht**: farbiges Symbol mit Glanz, Name in Gold, Datum.
- **Gestuft, in Arbeit**: Symbol farbig, Stufen-Punkte `● ● ○ ○ ○`, Streifen „1.240 / 5.000“, was die nächste
  Stufe gibt.
- **Offen**: Symbol grau, Name, Bedingung.
- **Geheim** ◆: graues Fragezeichen-Symbol, „???“ und ein Satz als Hinweis.
- Filter: alle · offen · erreicht · fast geschafft. Sortieren: Reihenfolge · Rest · Name.

### 7.3 Detail — `TATEN · BERGBAU · ERZADER`

```
Reihe 0  [Tat groß]  Erzader · Erz insgesamt abgebaut · 7.812
Reihe 2  [I ✓][II ✓][III ○][IV ○][V ○]     (Leiter wie heute im Codex, Belohnung pro Stufe)
Reihe 3  Erzfamilien: [Kohle 2.1k][Kupfer 1.9k][Eisen 2.4k][Gold 610][Lapis 402][Redstone 380][...]
Reihe 4  Dein Platz auf dem Server: 3.   [Bestenliste]
Reihe 5  [Zurück]   [◄]                                                [►]
```

Die Zahlen je Erz, je Mob, je Holz kommen aus dem Zählwerk — das ist der Teil der alten Collection/Bestiary, der
als Information erhalten bleibt (siehe 8).

### 7.4 Ranglisten und Siegel

- **Ranglisten**: Top 10 Tatenpunkte gesamt und je Kategorie; dazu die bisherigen Codex-Bestenlisten je Zähler
  (meistes Eisen, meiste Erztrolle …), erreichbar über die Detailseiten.
- **Siegel**: die 12 Kategorie-Siegel (leer / Bronze / Gold), die Wappenränder mit dem Rang, ab dem sie kommen, und
  welche dauerhaften Boni (3.1) man hält.

---

## 8. Was aus dem Codex wohin wandert

| Heute im Codex | Neu | Anmerkung |
|---|---|---|
| Zähler `kills`, `blocks`, `bosses`, `variants`, `found` in `codex.yml` | bleiben als **Zählwerk** (gleiche Datei, gleiche Schlüssel) | Mining, Foraging, Quests, PathLadder, FenceService lesen sie weiter; Umbenennen erst später, nicht nötig |
| Collection-Leitern (76 × IX) | Taten M07, H04, F02, A02 + Detailseiten mit den Zahlen je Sorte | keine Leiter mehr pro Block |
| Bestiary-Leitern (~110 × IX) | Taten K05–K13, A06–A07 | keine Leiter pro Mob; Wildtiere und Wassertiere fallen weg (Tiere töten ist keine Tat) |
| Boss-Leitern + Boss Journal (Beute, Kills) | Taten B03–B18; **Bossbuch** als Info-Seite unter Journal › Journey (Bossliste, Kills, Beute ab dem ersten Kill) | Beute-Info ist nützlich, bleibt |
| Chronik (Story-Seiten) | Journal › Journey › **Chronik** (unverändert) + Tat E08 | ist Geschichte, kein Fortschritt |
| Meilensteine + Perks (Fortune / Damage + Health) | Kategorie-Siegel + gedeckelte Boni (3.1) | Schalter `deeds.perks` |
| Skill-Siegel (`s:<skill>`) | Taten K15, B17, M20, H13, F13, A12 (Stufen = Seltenheiten) | weniger Münzen, Scherben nur bei III und V |
| Abholen (`[CLAIM]`, Claim All, `claims` in `codex.yml`) | **entfällt**, Belohnung kommt sofort | `claims` bleibt in der Datei liegen, wird nur noch für den Ausgleich gelesen |
| `CodexNotices` (Karte, Chat-Rückfall, Titel bei IX) | Tat-Notiz (5.1–5.4) | kein Chat, kein Titel |
| Codex-Score im Profil | Tatenrang + Punkte | |
| `/codex`, `/collection`, `/bestiary` | öffnen eine Zeit lang die passende Taten-Seite, dann entfernen | |
| Journal-Kapitel Codex, Zeile „Codex rewards to claim“ auf Today | Kapitel Taten; Today zeigt höchstens „Fast geschafft: …“ als letzte Zeile | |
| Journal-Texte, die „Journal › Codex“ nennen | `JournalText` schreibt sie auf „Journal › Taten“ um | Strand B3 sagt „in the Codex“ → „im Bossbuch“ |
| Assay Ledger (Mining) | bleibt beim Assayer, Taten M10–M12 zählen nur mit | keine doppelte Zahlung |
| Wipe (`PlayerWipeService`, `PlayerWipes.register`) | löscht Taten mit | neue Datei dort eintragen |

**Ausgleich beim Umstieg:** Wer im Codex noch nicht abgeholte Stufen hat, bekommt sie beim ersten Login einmal
ausgezahlt (still, eine Notiz mit der Summe). Abgeholtes bleibt. Die alten Codex-Perks fallen weg; wer dadurch
Fortune/Damage/Health verliert, sieht das einmal in derselben Notiz. Vor dem Umstieg auf mmo-r nachsehen, wie hoch
die Perks echter Spieler sind (nach den Wipes vermutlich klein).

---

## 9. Technische Leitplanken (für den späteren Bau, kein Code hier)

- **Ein Eingang:** Core-API `Deeds.report(player, key, amount)` bzw. `Deeds.mark(player, key)`, damit Mining,
  Foraging, Farming, Fishing, Quests, AetherMobs, Guilds, Hub/Pit und Tutorial ohne Abhängigkeit auf Items melden
  können. Items führt den Dienst (`deeds.yml` bei den Spielerdaten, wandert mit dem Transfer wie `codex.yml`
  über `overlayPlayerFromDisk`).
- **Quellen, die es schon gibt:** `CodexService.touched` (alle Zähler), `SkillService` (Skill- und Kontolevel),
  Quest-Marken (`mark:tutorial_graduation`, `mark:stable_first_mount`, `mark:cinder_hook` …), `Strands`-Schritte,
  Mastery-Stufen der Isle-Plugins, Aetherlex-Einträge, Lullveins-PDC (`lull_finds`, Lauf), `FirstCraft`,
  `HabitatDiscovery`, `CryptDiscoverListener`, `HubSecrets`/`HubParkour`, `PlaceMap`/`AreaService`.
- **Die Liste ist Daten:** alle Taten in einer YAML im Jar (Schlüssel, Kategorie, Stufen, Punkte, Belohnung, Texte
  EN/DE, geheim ja/nein), damit Zahlen ohne Code geändert werden können.
- **Pack:** Notiz-Platte mit Goldakzent, 12 Kategorie-Symbole für Sockel und Kacheln, 5 Wappenränder, Klang
  `ui.deed` — alles über `build_served_pack.py`, ein Pack-Tausch.
- **Prüfen ohne Client:** wie beim Journal (`ManagerChromeTest` + `render_title.py`) und `/aehud demo` um eine
  Art `deed` erweitern.

## 10. Reihenfolge beim Bau (Vorschlag)

1. Zählwerk vom Codex trennen (nur umhängen, Verhalten gleich), Vanilla-Advancements aus.
2. Taten-Dienst + YAML + Rückwirkung, noch ohne Anzeige (Log-Zeile `[Proof] deed …`).
3. Notizen und Banner im HUD, Spam-Regeln, Einstellung.
4. Journal-Kapitel Taten, Bossbuch und Chronik unter Journey, Codex-Seiten raus, Befehle umleiten.
5. Ausgleich, Perks umstellen, Wipe eintragen. Dann ein Testlauf mit Robb.

## 11. Offene Entscheidungen für Robb

1. **Name:** „Taten / Deeds“, „Errungenschaften / Achievements“ oder ein eigener Lore-Name?
2. **Dauerhafte Boni:** gedeckelte Fortune/Damage/Health wie in 3.1, oder ganz ohne Kampfwerte (nur Kosmetik)?
3. **Wappenrand** als einzige sichtbare Belohnung oben links — passt das, oder lieber gar nichts im HUD?
4. **Bestenlisten** der alten Codex-Zähler behalten oder streichen?
5. **Geheime Taten:** die 9 vorgeschlagenen, mehr oder keine?
