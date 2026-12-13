# Code-Audit 2026-12-12: Aufräumen in sieben Teilen und was offen bleibt

Stand: 13.12.2026, nach den Aufräum-PRs #425, #428, #429, #430, #433, #435 und #436. Alles live: bis #435 seit 13.12.
04:52 (Runde `codeclean`), #436 seit 13.12. 12:50 (Runde `jawout`).
Die Inventur lief über `main` @ `7d18b51` (12.12.); die Fundstellen in Abschnitt 4 und 5
sind am Code von `3b1391f` nachgelesen, nur zwei Handoff-Dokus und ein Journal-Fix später. Dieses Dokument ersetzt
`docs/CODE_AUDIT_2026-11-10.md` als Einstieg. Das alte bleibt als Verlauf liegen; was aus seinen Punkten wurde, steht
in Abschnitt 7.

**So lesen.** "(geprüft)" heißt: am Code von `3b1391f` mit Datei:Zeile nachgelesen. "(vermutet)" heißt: aus dem
Code geschlossen oder aus der Inventur übernommen, aber nicht live bestätigt. Kürzel wie T2, I1 oder G5 stammen aus
den Inventur-Berichten. Die liegen nicht im Repo, deshalb steht jede Zeile hier für sich.

**Regeln für jeden Punkt**
- Vor der Beta wird gewipt, nicht migriert. Alt-Daten-Code darf gehen, sobald ein Wipe ihn überflüssig macht.
- Tutorial-Inhalt ist eingefroren. Auch tote Reste dort bleiben, z. B. `Director.SPINE` mit `welcome_aboard` und
  `gather_wood` (`Director.java:2838`).
- Gnomon ist ein Testboss und bekommt keine Arbeit.
- Gesperrt, nur mit Robbs ausdrücklichem OK: TalkUx-Shell, Blossom Blade, Gravwell Cleaver, Boosters,
  Anvil/BoosterSockets, Ränge, ShutdownCountdown, Borderlands.
- `main` ist live. Live-YAMLs werden gepatcht, nie überschrieben.

## 1. Kurzfassung

- **Raus, ohne Änderung im Spiel.** #425 entfernt 72 Dateien (6,7 MB), die nichts baut, ausliefert oder liest.
  #428 löscht 1.307 nie aufgerufene Deklarationen (572 Dateien, 9.867 Zeilen). #429 nimmt Alt-Daten-Code heraus, der
  nie laufen kann (700 Zeilen), #430 legt doppelte Helfer in je einem Plugin zusammen (netto −271 Zeilen). #433
  nimmt fünf kleine Reste ohne Leser heraus (R7, R24, R26, R29, R30; −249 Zeilen).
- **Raus nach Robbs Wahl.** #435 entfernt die zehn Exile-Einmalwerkzeuge mit ihren Staff-Befehlen und den Schnitt
  beim Start von mmo-c (R1; −2.603 Zeilen). Spieler merken nichts. #436 nimmt Jawcamp/Titan und die Amethyst
  Mine heraus, samt den Booster-Texten, die dorthin zeigen (R3; Mining `titan/`, `veins/`, `isle/AmethystMine`,
  8.199 Zeilen). mmo-m beherbergt nichts mehr und schickt jeden Ankömmling auf die Hauptwelt weiter.
- **Bewiesen.** #425: alle 17 Jars aus `main` und Branch sind in jeder Klasse und Ressource gleich. #428: ProGuard
  über das ganze Netz, jede Reflexions- und Textstelle extra geprüft, Handler und Befehle vorher wie nachher.
  #429/#430: jede Bedingung und jede Kopie einzeln nachgewiesen. #433: Jars Eintrag für Eintrag verglichen, die
  geänderten Klassen per `javap`; #435 und #436 genauso. Alle Tests grün (271 seit #432), jede PR mit grüner CI.
- **Robb entscheidet (Abschnitt 4).** Alt-Daten-Wege vor dem Beta-Wipe, 61 offene PRs und 532 Branches. The Hush ist
  nach Robbs Wahl nur ausgeschaltet (live seit 13.12.), der Code bleibt.
- **Live (Abschnitt 3).** Runde `codeclean` am 13.12., 04:43 bis 04:52: alle 17 Jars aus `3f21e74` auf allen sieben
  Servern, nur erwartete oder erklärte MISSING-Zeilen, kein Link-Fehler beim Start. Runde `jawout` am 13.12., 12:44
  bis 12:50: alle 17 Jars aus `afe3d3c2` (#436), genau die 58 MISSING-Zeilen im Mining-Jar und sonst keine, kein
  Link-Fehler beim Start.
- **Performance, ohne Profil.** Item-Kopien pro Spieler und Tick, Boss-Scans jede Sekunde, gemeinsame Spielerdateien
  bei jedem Logout. Erst Spark, dann umbauen.

## 2. Erledigt

### 2.1 #425, Teil 1: Müll, Doku, Hygiene, CI (gemergt; nichts zu deployen)

- **Raus, 72 Dateien, 6,7 MB:** `AetherionQuests/libs/` (FancyNpcs-2.9.2-Jar und daraus entpackte Klassen, 6,5 MB;
  Quests baut gegen FancyNpcs aus Maven), 59 alte Agenten-Prompts in `docs/prompts/` und ein Prompt in
  `BossEngine/docs/`, das ungenutzte Sound-Gerüst `BossEngine/resourcepack-helios/`, eine byte-gleiche Kopie von
  `balkan_bump.nbs` in `docs/`.
- **Bewusst behalten:** `docs/prompts/texturepack_briefing/` (Schnappschuss des Live-Packs, den
  `docs/items/TOOL3D_HANDOFF.md` nutzt) und `docs/_scout_raw/` (Eingabe von drei Progressions-Dokus).
- **Doku:** `CLAUDE.md` sagt jetzt, dass das Repo öffentlich ist. `README.md` nennt alle 17 Module plus SamuraiBoss,
  AetherionProxy, AetherionHelm, website und UI-Probe, dazu die drei Build-Befehle. `SETUP.md`, `ARCHITECTURE.md` und
  `docs/PROJECT_STATE.md` (Testzahl, CI-Umfang) sind nachgezogen.
- **Hygiene:** BOMs aus 12 poms und `.gitignore` entfernt. `.gitattributes` markiert webp, gif, ico, mp3, woff2 und
  `*.bin` als binär; `gradlew` behält LF.
- **Warum `*.bin` zählt:** Git hielt Cores `font/advances-1.21.1.bin` (65.536 Bytes) für Text. Ein Windows-Checkout
  mit `core.autocrlf=true` macht aus seinen 182 LF-Bytes CRLF. Dann stimmt die Größe nicht, `TextWidth` verwirft die
  Tabelle, und jede Breite ist UNKNOWN (15 Klassen nutzen `TextWidth`). Ein schon umgewandelter Checkout bleibt
  kaputt, bis die Datei neu ausgecheckt wird (Abschnitt 3, Schritt 2).
- **CI:** Der Test-Job läuft über den ganzen Reactor, 268 Tests (Core 84, Items 117, BossEngine 28, Farming 12,
  Fishing 27). Vorher liefen nur Core, Farming und Fishing. Items bekommt ProtocolLib als Test-Abhängigkeit (für
  `BorderlandsGroundTest`); `rank/**` bleibt ausgeschlossen (`CelestialDyeTest`, R33). Die UI-Probe wird
  mitkompiliert, eine entfernte API, die sie nutzt, fällt also schon hier auf.
- **Wie bewiesen:** Alle 17 Reactor-Jars aus `main` (`3b1391f`) und aus dem Branch gebaut, jeder Eintrag per CRC
  verglichen. Jede Klasse und jede Ressource ist gleich. Anders ist nur die mitkopierte `pom.xml` unter
  `META-INF/maven/` (12 Jars: BOM, bei Items die Test-Abhängigkeit). `mvn -B verify` offline grün, SamuraiBoss und
  UI-Probe kompilieren, der Check des deutschen Overlays ist OK. `git grep` findet keinen pom, keinen Workflow und
  kein Skript, das einen entfernten Pfad liest.

### 2.2 #428, Teil 2: toter Code (gemergt)

- **Raus:** 1.307 Deklarationen, nur unter `*/src/main/java`. 14 Klassen, davon 5 ganze Dateien (`FarmPortalAPI`,
  `BlueprintUnlockRequirement`, `DockShopPass`, `OpenRoads`, BossEngine `helios/core/Lang`); 1.209 Methoden, darunter
  13 Konstruktoren; 84 Felder und Konstanten. 572 Dateien, +12/−9.867 Zeilen.
- **Nach Modul:** Items 295, BossEngine 284, SamuraiBoss 121, Quests 97, Core 94, Foraging 69, Dungeons 59,
  Guilds 54, Mining 50, AetherMobs 49, Pit 29, Hub 27, Farming 26, StressBots 20, Fishing 19, Tutorial 8, Beta 6.
- **Core-API:** Ein eigener Commit nimmt 63 Methoden heraus, die niemand aufruft: 26 in Core und ihre 37 Umsetzungen
  in 8 Plugins (Farming 10, Foraging 8, Quests 8, Hub 3, Items 3, Tutorial 3, Guilds 1, AetherMobs 1). Deshalb müssen
  alle Jars zusammen live gehen (Abschnitt 3).
- **Bewusst behalten:** AetherionGnomon, gesperrte Systeme, Tests, Ressourcen. Dazu drei dokumentierte Haken, die
  noch niemand aufruft: `BossInstance.suppressesContactHits`, `DisplayBudget.density`, SamuraiBoss `Shockwave.radius`.
- **Wie bewiesen:** ProGuard 7.6.1 schrumpft alle 17 Module, SamuraiBoss und die UI-Probe als ein Programm.
  Keep-Regeln: Plugin-Hauptklassen, `@EventHandler`-Methoden, `getHandlerList`, Enum-`values`/`valueOf`,
  (Configuration)Serializable, Overrides von Bibliotheksmethoden. Jeder Kandidat wurde zusätzlich gegen Reflexion
  geprüft (wörtliche und berechnete Namen, z. B. `CustomItem.create<Id>()` und BossEngines `AetherItemHook`), gegen
  alle String-Literale in Code, YAML und JSON und, für Konstanten, die javac einsetzt, gegen den Quelltext. Zwei
  Runden (1.283 und 24 Deklarationen). Voller Reactor-Build mit 270 Tests grün; SamuraiBoss und UI-Probe kompilieren.
  Vorher wie nachher: 1.346 Event-Handler, 62 Befehls-Executors, 101 plugin.yml-Befehle; alle 67 Klassennamen in
  String-Konstanten lösen weiter auf.
- **Volle Liste:** `docs/cleanup-2026-12/deleted-declarations.tsv`, eine Zeile pro Deklaration (Modul, Art, Klasse,
  Member, Parameter, Datei).

### 2.3 #429, Teil 3: Alt-Daten-Code, der nie laufen kann

- **I4 Items:** die alte Kopier-Ansicht `LoadoutGUI` und `LoadoutManager.canCaptureWornSet`. Einziger Weg hinein war
  der else-Zweig von `StorageListener` Fall 15; er greift nur, wenn `getLoadoutListener()` null ist. Den
  `LoadoutListener` baut `registerStorageAndLoadout()` aber im selben `onEnable` direkt nach dem `StorageListener`.
- **H2 Hub `PlayerHubStorage.read()`:** die Umbenennungen `ruins` → `mines` und `spawn` → `harbour` für
  freigeschaltete Spawns. Das `removeIf` direkt davor lässt nur Origin-IDs übrig.
- **H3 Hub `HubService.retireSpawns()`:** die `RETIRED_SPAWN_IDS`-Schleife. Die Schleife davor entfernt schon jeden
  Nicht-Origin-Schlüssel.
- **G2 Guilds `StructureService`, `LogisticsService`:** `file`-Felder, die gesetzt und nie gelesen werden.
- Schon mit Teil 2 weg: T1 `MainWorldLink.handoff` und `SkillService.carried()`.
- Zahlen: 7 Dateien, −700 Zeilen, nichts hinzugefügt (`LoadoutGUI` allein 616).
- Wie bewiesen: jede Bedingung an den genannten Zeilen von Hand verfolgt; keine String- oder Reflexions-Suche nach
  einem entfernten Namen; Build mit 270 Tests grün, SamuraiBoss und UI-Probe kompilieren.
- Zusätzliche MISSING-Zeile: `items.storage.LoadoutGUI`.
- Nicht dabei, weil sie eine Lese-Prüfung live oder Robbs OK brauchen: R11 bis R15.

### 2.4 #430, Teil 4: doppelte Helfer innerhalb je eines Plugins

- BossEngine `BossHits` ruft Core `IncomingHits.beginRaw()`/`endRaw()` direkt statt per Reflexion über die
  Items-Fassade. Es bleibt derselbe ThreadLocal; BossEngine hängt ohnehin von Core ab.
- Items `ItemManager.getItemStats(item)` wird `statsFromMeta(metaOf(item))`; beide hatten dieselben 29 Setter.
- AetherMobs liest die Item-ID über `AetherKeys.ITEM_ID` statt fünfmal über `new NamespacedKey("aetherion", "item")`.
- Foraging `ForageText`: die nur geschriebene `HOLD`-Map fällt weg (`held()` ging schon mit Teil 2). Hubs
  `OriginText.HOLD` wird gelesen und bleibt.
- Items: ein `ease(...)` in `items/util/DisplayFx` statt 13 gleicher Kopien, ein `mix(...)` statt 7. Es bleiben:
  `TerminusEdge.ease` (begrenzt die Ticks), `DisplayVfx.mix` (rundet), `CycloneRodTempest.mix` (anderer Text) und
  `TestPrototypeAbilities.mix`, das zur gesperrten Gravwell Cleaver gehört. Die `spawn()`-Methoden mit ihren eigenen
  `LIVE`-Mengen bleiben unberührt.
- Farming: `HayWagonProp` und `ScarecrowProp` teilen ihre 69 gleichen Zeilen in `PropPieces`; der Teile-Schlüssel
  (`hay_wagon_part`, `scarecrow_part`) wird Parameter.
- Items: `MillstoneWindmill` und `MillstoneCabinet` teilen `piece`, `look`, `right` und `yawOf` in `MillstonePieces`;
  `fits()` unterscheidet sich inzwischen und bleibt in beiden.
- Nicht dabei: Mining `LullBadge` (bewusst getrennt, erst fragen), BossEngine `ShapeFx`-Farben, `ItemKeys.item()` in
  den Insel-Plugins (setzt Items auf demselben Server voraus).
- Zahlen: 30 Dateien, +373/−644 (netto −271), ein Commit pro Punkt.
- Wie bewiesen: jede alte Kopie aus dem Stand davor gezogen und nach Normalisieren (Leerraum, Kommentare,
  Parameternamen) mit der gemeinsamen Fassung verglichen; jede Datei ist die alte minus Helfer plus Import und
  Präfix. `getItemStats` zusätzlich von Hand gegen `statsFromMeta` gelegt, weil Booster und Sockel diese Werte lesen.
  Keine Datei eines gesperrten Systems angefasst. Build mit 270 Tests grün.
- Jar-Oberfläche: neu `items.util.DisplayFx`, `items.farm.MillstonePieces`, `farming.dev.PropPieces`. Vier
  Switch-Hilfsklassen von javac wandern mit: MISSING `farming.dev.HayWagonProp$1`, `farming.dev.ScarecrowProp$1`,
  `items.farm.MillstoneCabinet$1`, `items.farm.MillstoneWindmill$1`.

### 2.5 #433, Teil 5: kleine Reste ohne Leser

- Items `CodexGui` (R30, 133 Zeilen): einziger Nutzer war `DungeonJournalGUI.BACK_SLOT = CodexGui.BACK_SLOT`, also
  `ManagerNav.SLOT` (45). Die Zeile liest jetzt `ManagerNav.SLOT`, die Klasse ist weg.
- Quests `StoryState` (R29): lädt `story-flags.yml` nicht mehr; seit Teil 2 las das niemand. Die Datei bleibt liegen.
- Quests `lang/de.yml` (R26): die 12 Schlüssel ohne Leser aus 4.4.
- Mining `MineProps` (R7): Bau, Tick-Block und drei Felder der Deep Forge, die seit 04.12. nie liefen
  (`ensure()` kehrt vorher zurück, `live` enthält `DEEP_FORGE` nie). Das Stück `DEEP_FORGE` selbst bleibt
  (Dev-Befehl `prop:deep_forge`, Config-Zeile `forge-prop.deep`); Filter und Texte bleiben offen.
- Core `config.yml` (R24): `"on":` gequotet. Der Wert gleicht dem eingebauten Standard, und bei `everywhere: true`
  zählt die Liste nicht. Live-Server behalten ihre eigene `config.yml`; kein Patch nötig.
- Zahlen: 6 Dateien, +7/−249.
- Wie bewiesen: jeder Name in allen Modulen, Configs und Tools gesucht; für die Texte jeder LangPack-Aufruf mit
  berechnetem Schlüssel aufgelistet (nur `tip.*`, `talk_ux.*`, `tip.vex_armour`, `boss.*`). Alle 17 Jars aus
  `49a221b` und Branch Eintrag für Eintrag verglichen: 13 gleich; Core nur `config.yml`, Quests nur `StoryState` und
  `de.yml`; `DungeonJournalGUI` und `MineProps$Piece` mit gleichen Befehlen (`javap -c`, nur Zeilennummern anders);
  in `MineProps` fehlen genau die Deep-Forge-Teile. Build mit 270 Tests grün, UI-Probe kompiliert, Deutsch-Check OK.
- Zusätzliche MISSING-Zeile: `items.codex.CodexGui`.

### 2.6 #435, Teil 6: die Exile-Einmalwerkzeuge (R1, nach Robbs Wahl)

- Core `exile/`: `ExileQuayTurn`, `ExileCauseway`, `ExileMapRestore`, `ExileQuayPaste`, `ExileGateCut`,
  `ExileMapPaste`, `ExileFaweUndo`, `ExileQuayRepair`, `ExileSaintClear`, `ExileTidy` (2.449 Zeilen) mit ihren
  Staff-Befehlen `/exile paste`, `quayundo`, `clearsaint`, `restoremap`, `cleararena`, `repairquay`, `turnquay`,
  `tidy`, `gatecut`, `causeway`, `placequay` (samt Aliassen).
- Der Schnitt beim Start von mmo-c (`ExileHost.bootstrap`) fällt weg; die Config-Zeile `exile.crater-gate.cut` wird
  damit wirkungslos.
- `ExileQuay.landHere` liest `exile.quay.causeway` selbst, mit demselben Test wie vorher `ExileCauseway.laid()`.
- `/exile` behält go, return, replay, stop, where, landing, setquay und vial; Usage, Admin-Hinweis und Tab-Liste
  zeigen nur noch diese.
- Zahlen: 15 Dateien, +9/−2.603.
- Wie bewiesen: kein anderes Plugin, keine Config, kein Tool und kein Skript nennt die Klassen oder Befehle (nur der
  datierte Bridge-Schnappschuss `commands.json` vom 02.12.). Alle 17 Jars aus `03617a4` und Branch verglichen: nur
  Core anders; im Bytecode ändern sich nur `ExileHost.bootstrap` (ein Aufruf weniger), `ExileQuay.landHere` und
  `ExileCommand`. Build mit 271 Tests grün.
- Zusätzliche MISSING-Zeilen: 18, alle in Core (Tabelle in Abschnitt 3).

### 2.7 #436, Teil 7: Jawcamp/Titan und die Amethyst Mine (R3, nach Robbs Wahl)

Robbs Wahl (Karte): "Jawcamp/Titan and the Amethyst Mine go, incl. the Booster texts that point to them". Sonst ändert
sich nichts im Spiel: die Mining-Insel, die Lullveins, Crystal Finds und Heartstones (Undercroft), die Aufträge auf
der Insel, die Meisterschaft und die Booster-Mechanik spielen wie vorher.

- Mining: `titan/` (12 Dateien, 4.322 Zeilen), `veins/` (11 Dateien, 3.543 Zeilen) und `isle/AmethystMine` (334
  Zeilen: Resonance, Shardlings, Geode Hearts) mit den Befehlen `/amethyst` (`/veins`), `/deepmines`, `/jawcamp`
  (`/camp`) und `/titan`, den Config-Blöcken `veins:`, `titan:`, `amethyst-mine:` und
  `crystal-finds.veins-multiplier`, den Skins `jaw_brann`, `jaw_keeper`, `jaw_grafter` und `veins_foreman`.
  `AmethystMine.counts`/`oreOf` stehen jetzt in `IsleOre`, im Bytecode gleich.
- Was nur in den Veins- oder Titan-Welten lief, ist raus; was auch anderswo lief, bleibt: `MineIsle`,
  `MiningListener`, `SharedWorldGuard`, `CrystalFinds` (der Wurf pro Schlag), `ForgeWorks`, `MineDev`,
  `MineProfiles` (Veins-Zähler, Resonance, Shards; ohne Migration), `ForemanContracts` (keine Form VEINS mehr; ein
  alter gespeicherter Veins-Auftrag wird wie vorher neu besetzt), `MineCritters` (der Shardling; nur die Resonance
  und der DEV-Befehl riefen ihn).
- Core-API: `MiningAccess.veinsForemanAnchor`, `veinsWorldName`, `isVeinsWorld`, `enterAmethystMine`;
  `ItemFactoryAccess.boneGrafts`, `addBoneGraft`. Items: `HarvestRules.openMine` und seine Zweige in
  `HarvestListener`, `EmeraldSpreadListener` und `VeinSiphonListener`; DEV-Knöpfe für den Veins-Foreman-Anker, den
  Amethyst-Spawn-Anker und den Shardling. Quests: Dialog, Sätze und 7 deutsche Schlüssel des Crystal Guide (seit
  04.12. stillgelegt; `RetiredNpcs` und sein Profil bleiben, damit ein noch stehender Körper beim Start weggeht).
  Helm: `commands.json` ohne die vier Befehle und den alten Amethyst-Anker.
- mmo-m: `MinesPassThrough` schickt jeden, der dort landet, 2 s nach dem Join mit
  `router.travel(..., "mines-exit")` auf die Hauptwelt, danach alle 10 s erneut, solange er noch da ist. Ob ein
  Server der Minen-Server ist, entscheidet nur der Router (`network.mines-server` ist `here()`, und es ist nicht die
  Hauptwelt). Die Netz-Konstanten für mmo-m in Core bleiben.
- Stillgelegt: das gespeicherte Namensschild des Veins Foreman (`TextDisplay`, Tag `veins_foreman`) geht weg, sobald
  seine Welt lädt (`mining/RetiredNpcs`). Die FancyNpcs-Körper und die Jawcamp-Schilder wurden nie gespeichert.
- Booster (gesperrt, Robbs OK nur dafür, eigener Commit): Der Amboss zeigt die vier Bonegraft-Plätze und den
  Hinweis dazwischen nur noch, wenn das Teil auf dem Siegel schon Grafts hat; sonst liegen dort die normalen Füller,
  ein Klick tut nichts. Kein Heartforge-, Jawcamp- oder Titan-Wort mehr in diesen Texten (EN und DE). Die Mechanik
  bleibt (`ItemStats.boneGrafts`, `BoosterLimits.MAX_GRAFTS`, `ItemKeys.boneGrafts`, `ItemManager`, Socket-Array).
- Zahlen: 75 Dateien, +285/−8.990 (ohne die Dokus).
- Wie bewiesen: kein anderes Plugin, keine Config und kein Tool nennt die Klassen oder Befehle (nur `commands.json`,
  die Website-Texte und datierte Dokus). Alle 17 Jars aus `3f21e74` und Branch verglichen: anders nur Core, Items,
  Mining und Quests. Mining verliert 47 Klassen, 4 Befehle, 3 Config-Blöcke und 4 Skins und bekommt
  `MinesPassThrough` und `RetiredNpcs`; Core, Items und Quests verlieren keine Klasse. Build mit 271 Tests grün,
  Deutsch-Check OK.
- Zusätzliche MISSING-Zeilen: 58, alle im Mining-Jar (Tabelle in Abschnitt 3).
- Nach dem Deploy tot (live patchen, nie überschreiben; stehen lassen schadet nicht): Mining-Config `veins.*`,
  `titan.*`, `amethyst-mine.*`, `crystal-finds.veins-multiplier`; Mining-Daten `veins.yml`, `npcs.yml` (der
  Veins-Eingang), `veins-dig-snapshot.bin.gz`, `titan.yml`, `titan-relics.yml`; die Welten `aether_veins` und
  `swallowed_isles` (live geprüft: kein Multiverse- oder bukkit.yml-Eintrag lädt sie). Titan-Runen und Titan-Items
  wirken nicht mehr; der Beta-Wipe nimmt sie mit.

### 2.8 Teil 8: tote Inhalte (Robb 13.12.: "wir brauchen und wollen keinen alten Müll")

- **The Hush (R2):** BossEngine `hush/` (10 Klassen), `hush.yml`, `bosses/the_hush.yml`, `/hush` mit den Rechten
  `hush.*`, der Codex-Filter `UNREACHABLE_BOSSES` und der Eintrag in `DevBossPages`. Kein Spieler konnte ihn je
  betreten.
- **Bloodstone-Arena (R5):** `BloodstoneArena`, `BloodstoneArenaCommand`, `/bloodstonearena` (mit `bloodstone`,
  `hollowsunarena`, `hsarena`), die Hub-Spawn-ID `bloodstone` und ihr Dev-Menü-Eintrag. Die Welt liegt auf keinem
  Server mehr; die Hollow Sun kämpft in der Exile. `/ashenvoid` bleibt (Finale-Welt auf mmo-c).
- **Bosse ohne Vorlage:** Sparky, Squidward, Aether Colossus, Sir Balthazar, Baron von Wurm, Insolvent Wither, The
  Lobby Cleaner und das alte Open-World-Aetherion haben seit dem 28.10. keine BossEngine-Vorlage. Raus: ihre Effekte
  in `CombatTheatrics` (und die dadurch ungenutzten Helfer), ihre Codex-Zeilen und die sieben Quest-NPCs, die nur
  zu ihnen schickten (`colossus_scholar`, `veil_priest`, `patch_intern`, `void_janitor`, `fuse`, `claims_adjuster`,
  `repo_agent`: Registry, Dialoge, Profile, Dev-Menü). Live stand keiner dieser NPCs in einer `npcs.yml`
  (geprüft auf allen sieben Servern). Dazu die deutschen Texte der zwölf Boss-Quests, die es seit Oktober nicht mehr
  gibt, und ihre Zeilen in `QuestAetherXp.LEGACY`.
- **Kleinkram:** `ShabbyMinePrep` mit `/hubadmin shabbymine` (R6); Pits tote Aliase `lobby` und `spawn` und die
  alten Pit-Texte (R19, R20); der Mining-Isle-Text im Spawn-Menü nennt die Deep Forge nicht mehr (R20); in den
  Schmiede-Aufträgen schickt nicht mehr "The Veins Foreman" Bestellungen; `commands.json` der Bridge ohne die
  entfernten Befehle.
- **Bleibt:** Samurai und Gnomon (Robb: Test-Bosse), alle 16 benutzten Boss-Vorlagen, die Rite-Bosse McNugget,
  Hollow Lurker, Bridge Troll, Skuldugery, Pathwarden; `RetiredNpcs`-Sweeps (R17) bis zum Beta-Wipe.

## 3. Live-Runden

**Runde `codeclean`, live seit 13.12.2026 04:52.** #425, #428, #429, #430, #433 und #435 aus `main` @ `3f21e74`: alle
17 Jars auf jeden Server, der sie lädt (Gnomon aus demselben `main`), alle sieben sofort neu gestartet. Vorher je Jar
der Abgleich mit dem Live-Jar: jede MISSING-Zeile war eine der 41 aus #428 bis #435 (Tabelle unten), schon früher aus
`main` entfernt (die Live-Jars waren älter) oder eine nummerierte innere Klasse. Die Schrift-Tabelle im Core-Jar hatte
65.536 Bytes. Beim Start kein `NoSuchMethodError`, `NoClassDefFoundError` oder `AbstractMethodError`, nur die bekannte
Essentials-Zeile.

**Runde `jawout` (#436), live seit 13.12.2026 12:50.** Kein Spielverhalten ändert sich außer durch R3 (Robbs Wahl,
Abschnitt 2.7). #436 nimmt aber Methoden aus der Core-API (`MiningAccess`, `ItemFactoryAccess`). Ein altes Jar neben
einem neuen kann beim ersten Aufruf mit `NoSuchMethodError` oder `AbstractMethodError` scheitern. Deshalb lief die
Runde so:

1. **Einmal bauen**, aus dem sauberen Deploy-Klon von `main` (CLAUDE.md): `mvn -B install` und
   `mvn -B -f SamuraiBoss/pom.xml package`. AetherionProxy ändert sich nicht; bei AetherionHelm nur die Befehlsliste
   der Web-App (`commands.json`).
2. **Jedes Jar auf jeden Server, der es lädt** (Tabelle unten), genau ein Jar pro Plugin und Server. Neuen Code haben
   nur Core, Items, Mining und Quests; die übrigen Jars gehen trotzdem mit, damit alles aus einem `main` stammt.
3. **Vor dem Tausch** je Jar `docs/tools/jar-surface-diff.ps1 -Old <live> -New <neu>`. Erwartet: genau die 58
   MISSING-Zeilen aus #436, alle im Mining-Jar (Tabelle unten), in keinem anderen Jar eine. Gegen Jars aus `3f21e74`
   nachgezählt: Mining 58, alle anderen 0; neu sind nur `MinesPassThrough`, `MinesPassThrough$1` und `RetiredNpcs`.
   Das Skript endet bei jedem MISSING mit Exit-Code 1, es zählt also der Abgleich mit dieser Liste. Jede andere
   MISSING-Zeile stoppt die Runde.
4. **Sofort neu starten**, jeden betroffenen Server, mit einer kurzen Ansage im Spiel.
5. **Danach die Logs** aller Server auf `NoSuchMethodError`, `NoClassDefFoundError` und `AbstractMethodError` prüfen.
   Auf mmo-m steht nach dem Start `Mine server: no place is hosted here; joiners go on to the main world.`
6. **Tote Reste** (Abschnitt 2.7, letzter Punkt): Config-Blöcke nur per Patch aus den Live-YAMLs nehmen, nie
   überschreiben; stehen lassen schadet nicht.

Ergebnis: alle sieben Server OK, mmo-r zuerst, der hub zuletzt, der Proxy lief durch. Vorher war jedes Live-Jar noch
das aus `codeclean`; das Mining-Jar vermisste genau die 58 Zeilen, kein anderes Jar eine. Beim Start nur die bekannte
Essentials-Zeile, auf mmo-m die Zeile `Mine server: ...`. Die Weltordner bleiben liegen (mmo-m: Standardwelt
`jawcamp`, dazu `aether_veins` und `swallowed_isles`; mmo-c: `aether_veins`); kein Multiverse- oder bukkit.yml-Eintrag
nennt die beiden alten Minenwelten, also lädt sie niemand. Löschen oder mmo-m abschalten entscheidet Robb.

| Jar | Server (laut PROJECT_STATE; vor der Runde mit den Plugin-Ordnern abgleichen) |
|---|---|
| Core | alle 7: hub, mmo-r, mmo-d, mmo-c, mmo-i, mmo-m, mmo-t |
| Items, Quests, AetherMobs | die 6 MMO-Backends (nicht hub) |
| BossEngine | hub, mmo-t, mmo-r, mmo-d, mmo-c |
| Mining | mmo-t, mmo-r, mmo-c, mmo-m |
| Foraging | mmo-t, mmo-r, mmo-c, mmo-i |
| Farming, Fishing | mmo-r, mmo-c |
| Dungeons, Beta | mmo-r, mmo-d |
| Hub | mmo-r, hub |
| Pit | hub |
| Guilds | mmo-i |
| SamuraiBoss, Gnomon | mmo-r |
| Tutorial | mmo-t (das Jar liegt auch auf mmo-r) |
| StressBots | nirgends |

MISSING-Zeilen (Präfix `de.aetherion.`, bei SamuraiBoss `net.aetherion.`). Runde `codeclean`: die 41 aus #428 bis
#435, alle Zeilen außer Mining, geprüft und live. Runde `jawout`: die 58 aus #436 in der Zeile Mining, geprüft und
live.

| Jar | MISSING |
|---|---|
| Core | aus #435, alle `core.exile.`: `ExileCauseway`, `ExileCauseway$Hit`, `ExileCauseway$Leg`, `ExileCauseway$Plan`, `ExileFaweUndo`, `ExileGateCut`, `ExileGateCut$Change`, `ExileMapPaste`, `ExileMapRestore`, `ExileQuayPaste`, `ExileQuayRepair`, `ExileQuayTurn`, `ExileQuayTurn$Pose`, `ExileQuayTurn$Rel`, `ExileQuayTurn$Scored`, `ExileSaintClear`, `ExileTidy`, `ExileTidy$Cell` |
| Farming | `farming.portal.FarmPortalAPI`; aus #430: `farming.dev.HayWagonProp$1`, `farming.dev.ScarecrowProp$1` |
| Foraging | `foraging.ForagerChopDemo$1` |
| Guilds | `guilds.menu.BuildMenu$Away`, `guilds.menu.IslandMenu$Holder` |
| Items | `items.listener.PortalGunPortals$Aim`, `items.recipe.BlueprintUnlockRequirement`, `items.skill.SkillProgression$1`, `items.skill.SkillProgression$Stage`; aus #429: `items.storage.LoadoutGUI`; aus #430: `items.farm.MillstoneCabinet$1`, `items.farm.MillstoneWindmill$1`; aus #433: `items.codex.CodexGui` |
| Mining | aus #436 (58). Klassen (47): `mining.isle.AmethystMine`, `AmethystMine$Stage`, `AmethystMine$State`; in `mining.titan.`: `Heartforge`, `Heartforge$Holder`, `IsleBuilder`, `Jawcamp`, `MineGate`, `TitanCommand`, `TitanGenerator`, `TitanGenerator$1`, `TitanGenerator$2`, `TitanItems`, `TitanItems$Kind`, `TitanListener`, `TitanListener$1`, `TitanRelics`, `TitanRunes`, `TitanRunes$Rune`, `TitanRunes$Slot`, `TitanShape`, `TitanShape$Isle`, `TitanShape$Palette`, `TitanShape$Updraft`, `TitanShape$Zone`, `TitanWorld`; in `mining.veins.`: `AmethystPaste`, `MinesHost`, `VeinsChunkGenerator`, `VeinsChunkGenerator$1`, `VeinsChunkGenerator$Band`, `VeinsChunkGenerator$Shaft`, `VeinsChunkGenerator$VeinStyle`, `VeinsChunkGenerator$VeinsBiomes`, `VeinsCommand`, `VeinsDigSnapshot`, `VeinsDigSnapshot$Entry`, `VeinsDigZones`, `VeinsDigZones$1`, `VeinsDigZones$Style`, `VeinsGuard`, `VeinsHub`, `VeinsListener`, `VeinsListener$1`, `VeinsNpcs`, `VeinsWorld`, `VeinsWorld$1`. Befehle (4): `amethyst`, `deepmines`, `jawcamp`, `titan`. Config-Schlüssel (3): `amethyst-mine`, `titan`, `veins`. Ressourcen (4): `skins/cast/jaw_brann.png`, `skins/cast/jaw_grafter.png`, `skins/cast/jaw_keeper.png`, `skins/cast/veins_foreman.png` |
| Pit | `pit.data.PitDataStore$Ranked` |
| Quests | `quests.item.DockShopPass`, `quests.util.OpenRoads`, `quests.util.OpenRoads$Road` |
| BossEngine | `bossengine.helios.core.Lang`, `bossengine.instance.rite.Fx$Tail`, `bossengine.instance.saint.SaintProps$Shard`, `bossengine.instance.worldeater.WeProps$Beam` |
| SamuraiBoss | `samuraiboss.render.fx.Telegraph$Shape` |

`BuildMenu$Away`, `IslandMenu$Holder` und `PortalGunPortals$Aim` waren leere Platzhalter, die nur für diese Prüfung
im Jar standen.

## 4. Entscheidungen für Robb

Jede Zeile: was, Größe, Risiko, Empfehlung. Umgesetzt ist nur, was die Spalte Stand als erledigt oder live nennt.
Die Live-Prüfungen stehen gesammelt in 4.8.

### 4.1 Inhalte und Staff-Werkzeuge

| Nr | Was | Größe | Risiko | Empfehlung | Stand |
|---|---|---|---|---|---|
| R1 | Exile-Einmalwerkzeuge: 10 Klassen in Core `exile/` (`ExileQuayTurn`, `ExileCauseway`, `ExileMapRestore`, `ExileQuayPaste`, `ExileGateCut`, `ExileMapPaste`, `ExileFaweUndo`, `ExileQuayRepair`, `ExileSaintClear`, `ExileTidy`) mit ihren `/exile`-Unterbefehlen, mit Core auf allen 7 Servern | 2.453 Zeilen | hoch: `/exile gatecut undo` schreibt die alten Blöcke zurück (`ExileGateCut.java:97-135`); sein Kasten (`:30-37`) überdeckt den Hof aus `AetherionCore/tools/exileforge/ironring.py`, und die Gitter-Prüfung (`:39`) greift weiter, weil der Umbau die Gitter behielt. Beim Start von mmo-c schneidet `ExileHost.java:153`, sobald `exile-crater-gate.yml` im Core-Datenordner fehlt. `/exile paste` und `/exile tidy apply` verbietet schon `AetherionCore/tools/exileforge/README.md:125-130` | alle zehn raus, auch der Start-Aufruf; `ExileCauseway.laid()` behalten (`ExileQuay.java:1142` liest es). Sofort, ohne Code: `exile.crater-gate.cut: false` in die Live-Core-Config von mmo-c patchen (Standard true, `ExileGateCut.java:50`) | erledigt in #435 |
| R2 | The Hush: BossEngine `hush/` (10 Dateien), `hush.yml` (`enabled: true`), `bosses/the_hush.yml`; war nie live | 4.408 Zeilen | gering: kein Spieler sieht den Boss (Codex: UNREACHABLE, `CodexCatalog.java:657`). Kostet auf hub, mmo-t, mmo-r, mmo-d, mmo-c einen 1-Tick-Task (`HushModule.java:81`) und jede Sekunde einen Entity-Scan für die Vorlage (Abschnitt 6, Nr. 2) | raus, mit Codex- und `DevBossPages`-Einträgen; `vesper_bell` bleibt (auch in `hanging_saint.yml`). Sofort: live `hush.yml` auf `enabled: false` patchen, das stoppt den Task (`:75-81`). `the_hush.yml` legt BossEngine bei jedem Start neu an (`BossEngine.java:77`), die geht erst mit dem Code | erledigt in Teil 8 (Robb 13.12.: unbenutzte Bosse raus, nur Samurai und Gnomon bleiben) |
| R3 | Jawcamp/Titan und Amethyst Mine (Veins): `titan/` 4.352, `veins/` 3.616, `isle/AmethystMine` 340 Zeilen. Runen, Titan-Items, Veins-NPCs und Veins starten auf jedem Mining-Server (`AetherionMining.java:33-37`), der volle Inhalt nur auf dem Minen-Server (`:39-56`) | 8.308 Zeilen | Inhaltsentscheidung. Gesperrte Booster hängen dran: Texte "Heartforge (Jawcamp)" in `BoosterSocketMenu` (`:565-566`, `:687-693`, `:870-873`), `BoosterLimits.MAX_GRAFTS`, dazu `ItemFactoryAccessImpl.java:72`, `ItemKeys.java:316`. Täglicher Weltwechsel auf mmo-m | Robb entscheidet: behalten oder raus. Wenn raus: eigener PR, Booster-Texte nur mit ausdrücklichem OK | erledigt in #436 |
| R4 | StressBots: eigenes Modul, `testbots.enabled: false` (`config.yml:49-50`) | 3.619 Zeilen | keins: läuft laut PROJECT_STATE auf keinem Server | behalten oder löschen; beim Löschen auch PR #153 und die Testbots-Seiten im DevMenu | erledigt in Teil 9 (Robb 13.12.: "Mach alles go"): Modul, Core-API `TestBots*`, Dev-Menü-Seiten, Dokus; auf dem Host Runner und Dienste weg |
| R5 | Bloodstone-Arena: `BloodstoneArena` (140) und `BloodstoneArenaCommand` (80), nur Staff. Schreibt bei jedem Start `bloodstone-arena.yml` (`BloodstoneArena.java:35-41`, `:135`). Die Welt `bloodstone` steht in Core `exile.retire-worlds` (`config.yml:79`) | 220 Zeilen | gering | raus, wenn die Welt auf mmo-r nicht mehr gebraucht wird (alte F4) | erledigt in Teil 8 (die Welt `bloodstone` gibt es auf keinem Server mehr) |
| R6 | `ShabbyMinePrep`: Einmal-Vorbereitung der Shabby Mine, per `Class.forName` aus Hub `HubAdminCommand.java:304` geladen; die Mine selbst ist live | 403 Zeilen | gering (Staff) | raus mit dem Hub-Aufruf, wenn Robb sie nicht mehr braucht | erledigt in Teil 8 |
| R7 | Deep Forge (seit 04.12. weg): Bau und Tick in `MineProps` sind unerreichbar (`:168-171` kehrt früh zurück). Noch aktiv: Distrikt-Filter `MineDistricts.RETIRED` (`:123`), `forge-prop.deep` in `CastIdle`, Dev-Befehl `prop:deep_forge` | ~80 unerreichbar | keins für den unerreichbaren Teil | unerreichbaren Teil löschen (neutral); den Filter erst, nachdem der Distrikt aus der Live-Config gepatcht ist (er steht dort vermutlich noch); Texte: R20 | unerreichbarer Teil erledigt in #433; Filter und Texte offen |
| R8 | Pit-Kampfreste auf dem hub: die toten Teile gingen mit Teil 2. Es bleiben die Gold- und XP-Knöpfe im `HubDevMenu`, die `%pit_*%`-Platzhalter und `PitZoneListener.stripPitStarter` (`:58`, `:73`) | klein | gering; die Platzhalter könnten in Live-Configs stehen (vermutet) | nach einem Blick in die Live-Configs (4.8) raus | (geprüft) |
| R9 | Quest `dock_pass` (alter Hafen-Zugang zum Angeln): Pass-Item und Übergabe gingen mit Teil 2. Die Quest ist noch registriert (`QuestRegistry.java:432`), der Fischer schließt eine hängende still ab (`NpcListener.java:405-415`), dazu Kompass-, XP- und Sprach-Einträge | ~120 Zeilen | gering | raus, wenn live kein NPC sie anbietet und keine Spielerdatei sie aktiv hat (4.8) | (geprüft) |
| R10 | Alte Farm-Insel: `FarmIslandService` ist ein Stub; `FarmPortalService` (431), `FarmPortalListener` (62) und `FarmPortalToolListener` (54) sind registriert (`AetherionFarming.java:56-59`) und handeln nur bei `farm-island.enabled: true`. Code-Standard ist true (`FarmPortalService.java:46`), die mitgelieferte Config sagt false (`config.yml:96-97`) | ~550 Zeilen | steht live noch true, behandelt der Portal-Code `world` als Insel-Welt (vermutet) | Live-Wert prüfen, dann Portal-Code raus; die Tier-Regel aus `FarmIslandAmbience` vorher erhalten (Abschnitt 5) | (geprüft; live vermutet) |

### 4.2 Alte Daten vor dem Beta-Wipe

| Nr | Was | Größe | Risiko | Empfehlung | Stand |
|---|---|---|---|---|---|
| R11 | I1 Stat-Revisionen: `ItemManager.migrateProgressionStats` (`:382-418`, Aufruf `:361`) läuft bei jedem Lore-Refresh (Join, Inventar) durch sieben `migrate`/`apply`-Wege. Alle REV-Konstanten sind seit dem Wipe-Commit `12f0bb64` unverändert, für Items seit dem Wipe kehrt also jeder Weg früh zurück | ~60 Zeilen Mechanik, ~550 Zeilen Alt-Tabellen (z. B. `StarterSetBalance` `resolveOldBase` `:62`, `rev5Base` `:379`, `legacyBase` `:532`) | Items, die der Wipe nicht traf (Kisten, Rahmen, Shops der Hauptwelt), behalten dann alte Werte | Alt-Tabellen mit dem Beta-Wipe löschen; die Mechanik nur behalten, wenn künftige Balance-Änderungen auf vorhandene Items wirken sollen | (geprüft) |
| R12 | I2 Loadout-Modell 3: `LoadoutListener.java:85` `MODEL = 3`; `migrate` (`:518-528`) löscht beim Join Loadout-Dateien mit Modell unter 3 | ~15 Zeilen | Dateien vom 29.11. bis 04.12. werden noch gelöscht, wenn ihr Besitzer den Server seitdem nicht betrat | live prüfen (4.8) oder diese Dateien löschen, dann die Prüfung raus | (geprüft) |
| R13 | T2 v5-Transfer: `TransferSnapshotStore` wird auf jedem Server gebaut (`AetherionCore.java:120`). Geschrieben wird er noch von `/exile return` auf dem hub, der keinen `CharacterHost` hat (`ExileCommand.java:273-283` → `ExileLink.java:106`, `:125`). Das Recht `aetherion.exile` (Core `plugin.yml:62`, default true) prüft niemand | 790 Zeilen plus Lesewege | mittel: Transferpfad | wie alte B2 Schritt 3: `/exile return` auf dem hub über den Router schicken oder dort ablehnen, den Transfer-Ordner direkt an `CharacterHost` und `RouteBook` geben, dann v5 raus; eigener PR mit Test-Sprüngen | (geprüft) |
| R14 | T3 bis T5, alte Transfer-Formate: v4-Pfad `Policy.applyLegacy` (`CharacterStore.java:70-78`), `processLegacy` (`:661`), `parkSupersededLegacy` (`:706`), `shouldOmitInventory` (`:725`); alte `yaml:`/`file:`-Schlüssel (`NetworkDataKeys.java:46`, `:55`, `:74`; `repairLegacyKeys` `:1092`); `adoptLeftovers` (`:1027`) | T4 ~45, T5 ~60 Zeilen, T3 steckt in T2 | mittel; tot nur, wenn kein Altformat mehr im Transfer-Ordner liegt | nach R13 und der Live-Prüfung (4.8) raus | (vermutet tot, Wipe 29.11.) |

**R15. Alt-Formate, die der Wipe vom 29.11. erledigt haben sollte.** Löschen ist neutral, sobald die Prüfung auf allen 6
MMO-Backends passt (G5: Guilds auf mmo-i). Ein PR für alle sechs. Fundstellen (geprüft):

| Kürzel | Was, wo | Größe | Live-Prüfung |
|---|---|---|---|
| I3 | alte YAML-Stacks in Loadouts, `LoadoutManager.java:276`, `:660`, `:688` | ~30 | `grep -rl "==: org.bukkit.inventory.ItemStack" loadouts/` findet nichts |
| I5 | dasselbe im Lager, `StorageInventory.java:463-498` | ~15 | derselbe Grep in `storage/` findet nichts |
| I6 | Booster-Sack `contents` → `counts`, `BoosterSackMenu.java:154`, `:265-266`; gehört vermutlich zum gesperrten System Boosters, also nur mit OK | ~16 | keine Sack-Datei mit `contents:` |
| I7 | `SkillService.legacyPool` (`:168`, `:987`, `:1650`, `:1773`) | ~10 | `grep -c "legacyPool: [1-9]" skills.yml` ergibt 0 |
| I9 | `HarvestListener.stripLegacyEfficiency` (`:54`, `:86`, `:424`, `:720`, `:725`) | ~16 | keiner möglich: kein Code setzt den Modifier, die Spielerdateien wurden am 29.11. gewipt |
| G5 | `IslandGuide` lädt v<3 und v<4 um (`:4133`, `:4161`; `SAVE_VERSION = 4` `:165`) | ~40 | `grep "^version" island_guide.yml` ergibt 4 |

| Nr | Was | Größe | Risiko | Empfehlung | Stand |
|---|---|---|---|---|---|
| R16 | BetaWipe lässt Guilds-Dateien liegen: `BetaWipe.java:206-210` nennt nur `guilds.yml`, `personal_islands.yml`, `friends.yml` und `islands/`. Es fehlen `island_guide.yml` (`IslandGuide.java:312`), `guild_projects.yml` (`GuildProjectService.java:125`) und `isle-dock.yml` (`IsleDock.java:51`); Guilds hat keinen PlayerWipes-Haken. Dazu G1: alte `island_structures.yml`, `island_logistics.yml`, `island_goals.yml` würden nach einem Wipe wieder in `islands/` aufgeteilt (`IslandFiles.java:101`, `:112`) | 3 Dateinamen; G1 ~110 Zeilen | nach dem Beta-Wipe bleiben Tour-Stand, Gildenprojekte und Dock-Plätze stehen (Folge beim Dock vermutet) | die drei Dateien vor dem Beta-Wipe in die Liste; alte `island_*.yml` live löschen, dann G1 raus | (geprüft) |
| R17 | Sweeps für stillgelegte IDs bei jedem Start: `RetiredNpcs` (38 Zeilen), `ForgeMerge.retireForgehand` (`AetherionQuests.java:435`, `:454`), `IsleCast.RETIRED`, `GraduateLanding.RETIRED` (`:34`), `MineDistricts.RETIRED` (`:123`), `TemplateLibrary.RETIRED` (`:46`), Guilds `OVERFLOW` (`StructureType.java:67`) | ~300 Zeilen | sie verstecken alte Zeilen in Live-Daten; früh entfernt kommen alte NPCs, Distrikte, Spawns oder Aufträge zurück | mit dem Beta-Wipe: erst wipen, dann löschen | (geprüft) |

**R18. Weitere kleine Alt-Daten-Wege.** Je ein Live-Blick (4.8), dann in einem PR raus; was live noch Treffer hat,
bleibt bis zum Beta-Wipe. Fundstellen (geprüft):

| Kürzel | Was, wo | Größe |
|---|---|---|
| I10 | Economy-Upgrades v3 → v4 → v5, `ItemValueService.java:54-131` | ~70 |
| I11 | Branns altes Steingerüst: `BlueprintForgeStation.clearOldFrame` (`:296`) und `writeFrameSurvey` (`:132`), bei jedem Start und jedem Schmiede-Ritual (`:120-122`) | ~80 |
| I14 | `WeaponTempo.announce` (`:70`): Lore-Refresh für Waffen von vor dem Tempo (vermutet tot) | ~20 |
| H1, Q1 | Aufteilung alter `players.yml` in Hub (`PlayerHubStorage.java:180-210`) und Quests (`PlayerQuestStorage.java:227`) | ~75 |
| H4 | `OriginCast` entfernt beim Start `aetherion_origin_*`-NPCs (`:63`, `:356`) | 2 |
| Q2, Q4, Q5, Q8 | Quests: alte `claimed`-Liste (`MerchantChestService.java:322`), Explore-Chest-Blöcke (`ExploreChestService.java:79`), `QuestAetherXp.LEGACY` (`:18`), `dock_pass`-Abschluss (`NpcListener.java:405-415`, siehe R9) | ~100 |
| G3, G5b | Guilds: alte Gebäude werden zu Props (`StructureService.migrateToProps`, `:1670`), alte Tour-Schritte PRESS, FORGE, COMPACT (`IslandGuide.java:130`) | ~220 |
| M2, M5, O1, O3 | `schematic-host`-Standard (`VeinsWorld.java:899`; mit R3 weg), `ForageIsle.migrateConfig` (`:136`), Pet-ID `poison_dragon` (`PetRegistry.java:35`), Beta-Meilenstein als Boolean (`BetaStore.java:117`) | ~17 |
| O8 | Casino: alte Rüstungsständer-Automaten (`CasinoCabinet.java:202-260`, `:623`), Villager-Hosts, `ServiceNpcs.legacyId` (`:78`) | ~250 |
| – | `SealLedger.sweepStuck` mit `stuck-bedrock.txt` (77 Zeilen), beim Mining-Start (`AetherionMining.java:142`) | 57 |

### 4.3 Befehle, Rechte, Konfiguration

| Nr | Was | Größe | Risiko | Empfehlung | Stand |
|---|---|---|---|---|---|
| R19 | `/hub` und `/spawn` auf dem hub: Pit meldet `hub` mit den Aliasen `lobby` und `spawn` an (Pit `plugin.yml:22-25`), Hub meldet `spawn` mit dem Alias `hub` an (Hub `plugin.yml:18-21`). Ein Befehlsname schlägt einen Alias: `/hub` = Pit, `/spawn` = Hub, `/lobby` = DeluxeHub (`PROJECT_STATE.md:673`) | 2 Aliase | keins | Pits Aliase `spawn` und `lobby` streichen, sie greifen nie; Hubs Alias `hub` bleibt (wirkt auf mmo-r, vermutet) | erledigt in Teil 8 |
| R20 | Veraltete Texte: Hub `HubService.java:92`, `:131` und Hub `config.yml:80` beschreiben die Mining-Isle noch mit "the Deep Forge" (Spieler sehen das); Pit `plugin.yml:6` "Hypixel-Pit-lite combat"; die `/pit`-Usage nennt `stats` (`plugin.yml:14`), den Fall gibt es in `PitCommand` nicht | wenige Zeilen | keins | Texte anpassen; den Hub-Text zusätzlich live in die Hub-Config patchen | Hub- und Pit-Texte erledigt in Teil 8 (der Hub schreibt seinen Text beim Start selbst in die Config); Mining-Texte offen |
| R21 | Rechte, die niemand prüft: `aetherion.exile` (Core `plugin.yml:62`), `aetherion.guild.use` (Guilds `plugin.yml:32`), `aetherion.pit.use` (Pit `plugin.yml:42`), alle default true | 3 Einträge | keins | streichen oder an den Befehl hängen; `aetherion.exile` zusammen mit R13 | (geprüft) |
| R22 | `aetherion.items.dev` (`ColosseumGateService.java:140`, Staff-Umgehung des Colosseum-Tors) ist nirgends deklariert. Wer nur `aetherion.dev` hat, kommt nicht durch; OPs schon (Bukkit-Standard für unbekannte Rechte) | 1 Zeile | gering | auf `aetherion.dev` ändern; Tippfehler vermutet | (geprüft; Absicht vermutet) |
| R23 | ~45 Standard-Config-Schlüssel in 13 Dateien, die kein Code liest, z. B. Foraging `hotspots.interval-seconds` und `hotspots.duration-seconds`, Guilds `max-quarry-level` und `guide.factory-belt-tiles`, BossEngine `prefix`, `announce-death` und `defaults:`, Mining `mine:` (`config.yml:4-19`, "Cleared 2026-09-11"), Items `manager.hotbar-enabled`, `skills.persist`, `skills.sync-from`, Pit `pit-entrance.*` und `pit-board.*`, Hub `messages.teleported`, `.selected`, `.locked` | ~45 Schlüssel | keins: nur die mitgelieferten Standards ändern sich, Live-YAMLs nicht | in einem PR aus den Standard-Dateien löschen; `ranks.*` (gesperrt), Tutorial und Gnomon nicht anfassen. jar-surface-diff meldet entfernte Top-Level-Schlüssel (`mine`, `prefix`, `defaults`, `announce-death`) als MISSING | (Stichproben geprüft, Rest laut Inventur) |
| R24 | Core `config.yml:39`: `on: [mmo-c, mmo-i]` unter `network.routed-commands`. YAML 1.1 macht aus dem Schlüssel `on` den Boolean `true` (mit SnakeYAML 2.2 nachgestellt). `NetworkRouter.java:55-58` findet ihn nie und nimmt den gleichen eingebauten Standard (Exile, Inseln). Die Liste zählt nur bei `everywhere: false` (heute true) | 1 Zeile | heute keins; eine Änderung an der Liste wirkt nicht | Schlüssel quoten (`"on":`), im Repo und live gepatcht | erledigt in #433 (Repo; live gleich, kein Patch nötig) |

### 4.4 Ressourcen und Resource-Pack

| Nr | Was | Größe | Risiko | Empfehlung | Stand |
|---|---|---|---|---|---|
| R25 | Tote Ressourcen: Farming `structures/tiny-farming-island.schem` (224.949 Bytes; nur die Konstante `FarmIslandService.RESOURCE_PATH` `:16`, nie gelesen), Farming `structures/oak.schem` (3.321 Bytes, keine Referenz), Dungeons `structures/lerfing/sao_brick_dungeon1..8.nbt` (zusammen 220.729 Bytes; `LerfingTestBuilder` baut nur die Stile `prison` und `ice`) | 449 KB | keins im Spiel; jar-surface-diff meldet jede Datei als MISSING | löschen, mit diesen MISSING-Zeilen als erwartet | (geprüft) |
| R26 | 12 Schlüssel in Quests `lang/de.yml` ohne Leser: `ui.decline_chat`, `quest_complete_banner`, `objectives_complete`, `npc_list`, `npc_appear`, `npc_dialogue`, `npc_confirm`, `npc_help`, `roads_open_subtitle` (Zeilen 39 bis 67), `msg.tutorial_blocked`, `language_saved_de`, `language_saved_en` (545 bis 547). Berechnete Schlüssel gibt es nur mit `talk_ux.` (`TalkUx.java:1311`) und `tip.` (`StoryFlow.java:439`) | 12 Zeilen | keins | löschen; `progress.exile.road.*` bleibt (Abschnitt 5) | erledigt in #433 |
| R27 | CMDs unter 5000 ohne sichtbares Modell: 20 im Code benutzte Werte (z. B. 1008 in `CustomItem.java:1426`, 3013 in `BoosterItems.java:89`, 3100 in `AccessoryItems.java:250`, 3200 in `BlueprintUpgrade.java:134`) stehen weder in `gui_icons.json` noch im Pack-Schnappschuss vom Oktober. Umgekehrt gibt es 21 CMDs nur im Schnappschuss, ohne Code | 20 und 21 Werte | keins, solange niemand "repariert" | einmal gegen das Live-Zip prüfen; die Modelle liegen wohl nur dort | (vermutet) |
| R28 | Das Live-Pack-Zip ist die einzige Quelle der Item-Modelle unter CMD 5000 (Booster, Rüstung, Werkzeuge, Charms, Sphären): `build_served_pack.py` nimmt es als Basis und legt das Repo nur darüber | eine Datei | geht das Zip verloren, sind diese Modelle weg | Live-Zip versioniert und privat sichern (wie alte D5) | (geprüft am Build-Skript) |

### 4.5 Kleiner toter oder halb toter Code

| Nr | Was | Größe | Risiko | Empfehlung | Stand |
|---|---|---|---|---|---|
| R29 | Quests `StoryState` lädt beim Start `story-flags.yml` (`StoryState.java:76-77`). Mit Teil 2 gehen `flag()` und `setFlag()` (`:121-137`, ohne Aufrufer) und `StoryAccess.flag`/`setFlag`/`stage` aus der Core-API; das Laden bleibt ohne Leser | wenige Zeilen | keins | Laden und Feld streichen (neutral) | erledigt in #433 |
| R30 | Items `CodexGui` lebt nur für `DungeonJournalGUI.java:21` (`BACK_SLOT = CodexGui.BACK_SLOT`, gleich `ManagerNav.SLOT`) | 133 Zeilen | keins | die Zeile auf `ManagerNav.SLOT` umstellen, Klasse löschen (neutral) | erledigt in #433 |
| R31 | Quests `EditorQuestHook` steht nur als `implements` an `DialogueRuntime.java:42`; laut Javadoc ein Haken für einen späteren visuellen Quest-Editor | 19 Zeilen | keins | Robb: kommt der Editor? Sonst weg | (geprüft) |
| R32 | Items `MillstoneGUI` wird nie geöffnet: `open(Player, MillstoneRitual, UUID)` (`:43`) hat keinen Aufrufer, die reflektiven `getMethod("open", Player.class)`-Aufrufe passen nicht zu dieser Signatur. `MillstoneListener` (registriert `AetherionItems.java:474`) behandelt nur dieses Menü | 144 + 105 Zeilen | keins | beide raus, wenn die DEV-Mühle so bleibt; sonst verdrahten | (geprüft) |
| R33 | Gesperrte Bereiche: `rank.TabScoreboardRebind` ist nicht verdrahtet, nur `TabScoreboardRebindTest` nutzt es. `CelestialDyeTest` testet eine Rang-Änderung, die nie kam (9 Compile-Fehler, per `rank/**` aus dem Build genommen). `core.BoosterLimits` ist nicht tot: 10 Dateien lesen seine Konstanten; javac setzt sie beim Bauen ein, deshalb sah ProGuard die Klasse als tot | 210 Zeilen + Test | keins | Ränge: unfertiger Fix oder weg, Test reparieren oder löschen; `BoosterLimits` bleibt | (geprüft) |

### 4.6 Doppelter Code über Plugin-Grenzen

| Nr | Was | Größe | Risiko | Empfehlung | Stand |
|---|---|---|---|---|---|
| R34 | `TalkDesk` viermal: Farming, Fishing, Foraging je 304 Zeilen, ohne `package`-Zeile byte-gleich; Mining 319 (Obermenge mit `boardFirst`) | ~912 Zeilen weniger | als Core-API wächst Core (gegen alte E3); sonst geteiltes Quell-Modul | warten, bis die am 12.12. neu gebauten Farming- und Fishing-Inseln ruhig sind (`PROJECT_STATE.md:5596`, `:5647`), dann geteiltes Quell-Modul | (geprüft) |
| R35 | `QuestBadge` fünfmal (Farming, Fishing, Foraging, Guilds, Mining, je 46 Zeilen, gleich) plus Mining `LullBadge` (44): Reflexions-Brücke zu Quests `NpcBadges` | ~184 Zeilen | gering, wenn `null` weiter "kein Badge" heißt | typisierter Core-Dienst (z. B. `AetherServices.badges()`), von Quests registriert | (geprüft) |
| R36 | `FaweQueue` zweimal (Mining, Foraging, je 104 Zeilen, gleich) | 104 Zeilen | Core soll WorldEdit nur per Reflexion kennen; eine Core-Klasse mit WorldEdit ändert die Ladereihenfolge | zusammen mit einem gemeinsamen Paste-Helfer (alte D1), nicht allein | (geprüft) |
| R37 | Insel-Casts: Farming `IsleCast` 655, Fishing `LakeCast` 630, Mining `MineCast` 884, Foraging `ForageCast` 587, Hub `OriginCast` 774 Zeilen. Isle und Lake sind zu 76 % gleich; in der Insel-Familie liegen außer den drei Dateien oben 1.607 exakt doppelte Zeilen | groß | PDC-Schlüssel, Body-Präfixe und der Plugin-Besitz müssen gleich bleiben, sonst sind NPCs weg | gemeinsame Basis erst, wenn die nächste Insel ohnehin angefasst wird (alte D2) | (geprüft: Zeilen; Ähnlichkeit laut Inventur) |

### 4.7 GitHub, Doku, Repo

| Nr | Was | Größe | Risiko | Empfehlung | Stand |
|---|---|---|---|---|---|
| R38 | 61 offene PRs (Stand 13.12., 41 Entwürfe); 49 davon sind #4 bis #67 aus September und Anfang Oktober | 61 | keins | die Aufräum-PRs #425, #428, #429, #430, #433, #435 sind gemergt. Robb entscheidet: #224 (Lullvane-Client-Mod, zuletzt 09.12.), #340 (Bridge: Karte-Seite), #332 (Rang-Pille durch den Wipe; Ränge gesperrt). Live-Notizen erst in PROJECT_STATE übernehmen, dann schließen: #249, #256, #260 (Strang 1 und Lullveins live; `PROJECT_STATE.md:2575`, `:2609`, `:2653` sagen noch "NOT live") und #397 (monsterlook live). Schließen: #4 bis #67, #114 und #116 (Website, Oktober), #145 (Exile, 02.11.; die Exile wurde am 10.12. neu gebaut), #153 (StressBots, mit R4) | (geprüft; "überholt" bei #114, #116, #145 vermutet) |
| R39 | 532 Branches: 429 `claude/*`, 63 `cursor/*`, 25 `backup/*`, wenige andere | 532 | keins | alle ohne offenen PR löschen, nach Robbs Go (alte A6) | (geprüft) |
| R40 | `docs/PROJECT_STATE.md`: 5.658 Zeilen, 542 KB, 117 `##`-Abschnitte, fast alles datierte Runden-Logs; CLAUDE.md sagt "zuerst lesen". Die Cleanup-Runden 1 bis 4 heißen noch "not deployed yet" (`:937` bis `:1013`), obwohl ihr Code auf `main` steht | 542 KB | Sitzungen lesen Veraltetes oder gar nicht | kurze Stand-Seite (unter 300 Zeilen), Themen-Seiten, Archiv des Runden-Logs; CLAUDE.md zeigt dann auf die kurze Seite | (geprüft) |
| R41 | Gnomon `tools/stalemate.wav` und `tools/transcribe_stalemate.py` (5 Zeilen, nur `sys.exit`): nichts liest sie | 7,4 MB | keins | nur auf Robbs Wort (Gnomon bekommt keine Arbeit) | (geprüft) |
| R42 | Weiteres Repo-Gewicht: `docs/skilltree/` (4,2 MB Mocks), Bilder in `docs/farming/` und `docs/fishing/` (3,7 MB), alte Handoff-Dokus. Löschen verkleinert den Klon nicht (Historie) | ~8 MB | keins | einzeln mit Robb durchgehen oder lassen | (geprüft) |
| R43 | CI-Lücken nach #425: der Helm-Workflow läuft nur bei Pushes auf `main` und zwei Branches, nicht bei PRs; `website/` hat keinen Build-Job; kein Lint für Python-Werkzeuge und YAML | – | Fehler fallen erst nach dem Merge auf | kleiner CI-PR | (geprüft) |

### 4.8 Eine Live-Prüfrunde, nur lesend

Eine Runde mit Server-Zugang klärt die meisten Punkte oben. Dateinamen gelten im Datenordner des jeweiligen Plugins.

1. Entfällt: mmo-c schneidet seit #435 beim Start nicht mehr (R1).
2. Gemeinsamer Transfer-Ordner mit Outbox und Quarantäne: keine Nicht-v6-Dateien, keine mit `version: 4`,
   `grep -rl "yaml:"` leer (R13, R14). Core-Logs von mmo-r und mmo-d seit 29.11.: keine `[Transfer] ADOPT`-Zeile mit
   einer Zahl über 0 (R14).
3. Items auf allen 6 MMO-Backends: keine `loadouts/*.yml` ohne `model: 3` (R12); die Greps aus R15;
   `economy-version: 5` in `economy.yml` (I10); auf mmo-r ist `blueprint-forge-frame-removed.yml` vorhanden (I11).
4. Guilds auf mmo-i: `island_guide.yml` hat Version 4 und keine Schritte PRESS, FORGE oder COMPACT (G5, G5b); keine
   `island_*.yml` mehr (R16); `grep -l "template: s[mt]_\|frameless: true" islands/*.yml` leer (G3).
5. Hub und Quests: kein `players.yml` (H1, Q1); `grep -c "^claimed" merchant-chest.yml` ergibt 0 (Q2); keine
   Quest-Datei mit aktivem `dock_pass` (R9); auf dem hub keine FancyNpcs-NPCs `aetherion_origin_*` (H4).
6. Configs: Items `world.natural-animals` (Abschnitt 5, `FarmIslandAmbience`); Farming `farm-island.enabled` (R10);
   Vorkommen von `%pit_` in den Live-Configs des hub (R8).
7. Mining: die Log-Zeile von `SealLedger.sweepStuck` beim Start (R18); M2 entfällt mit R3.
   Pets: kein `poison_dragon` in den Pet-Dateien (O1).
8. Pro Server: Commit oder sha256 jedes Plugin-Jars (Abschnitt 3); Mühlen- und Casino-Entities zählen (Abschnitt 6,
   Nr. 4).

Sicherheits-Hinweise (Zugangs- und Hostdaten im Repo) gehen privat an Robb, nicht in dieses Dokument.

## 5. Sieht tot aus, ist es aber nicht

Diese Stellen bitte nicht "aufräumen". Alle (geprüft), wo nicht anders gesagt.

| Was | Was es heute noch erreicht |
|---|---|
| `AshenVoidArena` (Items, 223 Zeilen) | Die Welt `ashen_void` (`AshenVoidArena.java:37`) ist die Finale-Welt auf mmo-c (`ExileHost.java:158`, `:164`). Die Handler (`:125-195`) regeln dort Tod und Respawn; gebaut in `AetherionItems.java:612-613`. |
| `FarmIslandAmbience.onCreatureSpawn` (`:132-155`) | Bricht in der Welt `world` Spawns von Monstern und Phantomen ab (außer CUSTOM, COMMAND, SPAWNER_EGG) und natürliche Tier-Spawns (NATURAL, CHUNK_GEN, DEFAULT); `start()` läuft auf Farming-Servern immer (`AetherionFarming.java:57-58`). `NaturalSpawnGuard` lässt Tiere standardmäßig zu (`world.natural-animals`, `:421`). Dass dies live die einzige Tier-Sperre ist, ist vermutet (Live-Items-Config). |
| v5-`TransferSnapshotStore` (Core) | `/exile return` auf dem hub schreibt noch v5-Dateien (R13). |
| `Signatures.stampLegacy` (`Signatures.java:183-212`) | `SignatureListener` stempelt bei jedem Join und jedem geöffneten Inventar (`:32-44`). Fishing `Trophies.java:76` und weitere Funde stempeln nur `if (items != null)`, ungestempelte Items entstehen also weiter. |
| Colosseum `taught.addAll(unlocked)` (`ColosseumGateService.java:194-195`) | `ColosseumEscortService` schaltet frei (`:138`) und setzt `markTaught` erst danach (`:143`); "frei, aber nicht gelernt" kann entstehen. |
| Maren | `LandingMerge.retireMaren` (`AetherionQuests.java:437`, `:455`) setzt sie als Guide der Mining-Isle (`isleSpot("maren")`, `LandingMerge.java:46`). Trotz des Namens kein Sweep. |
| Talent-IDs | Tutorial `Director` (`case TALENT`, `:327`, `:472`, `:813`, `:1821`), `Strands.java:1609` (`FOREMAN_TALENT`), LangPack `foreman.talent_*`. |
| Vex-Schritt | Zog sauber nach `FightRoad` um: Stage-Enum in `Strands.java:443`, `FightRoad` nutzt `Strands.FIELD`, `ALTAR`, `FAR_FIELD` (`:130-287`). |
| Oda und Tolly | Morningbell-Besetzung, Tutorial `Cast.java:75-76`. |
| Schiffs-Ankunftsfilm | `FerryArrival` (`TutorialPlugin.java:63`), `MainArrival.java:74`. |
| Portal Gun, `vesper_bell` | `PortalGunPortals` ist registriert (`AetherionItems.java:364`); die Beute steht in der Live-`dungeon_aetherion.yml` auf mmo-c, die Repo-Kopie ist leer (`PROJECT_STATE.md:669-671`). `vesper_bell` ist auch Beute in `hanging_saint.yml`. |
| `exile.quay.causeway` (Core-Config) | `ExileQuay.landHere` liest den Wert seit #435 selbst (vorher `ExileCauseway.laid()`); er bestimmt Blickrichtung und Heimweg-Zeile am Kai. |
| `CodexCatalog.legacyBoss` (`:126-131`) | 5 IDs (`mcnugget`, `hollow_lurker`, `pathwarden`, `bridge_troll`, `skuldugery`) sind echte Boss-Vorlagen und bekommen hier ihre Kategorie. Die 8 anderen sind vermutet tot (Codex-Entscheidung). |
| 17 Schlüssel `progress.exile.road.*` (Quests `de.yml`) | Werden per Verkettung gebaut, `ExileRoad.java:110-126`. |
| `chainAnchorY` (`BlueprintForgeStation.java:336-355`) | Der Kommentar spricht vom alten Gerüst, die Methode hängt aber den Hammer der neuen Schmiede auf. |
| Befehle ohne plugin.yml-Eintrag | `/combat` (`CombatCommand.java`), Core-`IslandLink`-Shims (`/island`, `/guild`, `/friend`), Core `MainCommandRouter` (Brigadier), Dungeons `registerHomeFallbacks` (`AetherionDungeons.java:112`, `:131`). `/aethercore` bedient die Hauptklasse (`AetherionCore.java:323`). |
| Guilds `HostService.legacyRadius` (`:160`) | Teil der heutigen Bauzone: `inBuildZone` (`:196-200`), `LandService.seedLegacy` (`:81`). |
| 218 Repo-Pack-Dateien, die nie ins Live-Pack kopiert werden | Trotzdem Eingaben: `build_served_pack.py:426-456` braucht `minecraft/font/default.json`, `ci/ui-probe/make_pack.py:18`, `:29` kopiert das ganze Repo-Pack, und die `ui`-, `boss`- und `combat`-Sounds sind die einzige Repo-Kopie von Live-Sounds (z. B. `aetherion:ui.click`, Core `Vfx.java:23`). |

## 6. Performance

Es gibt kein Spark-Profil. Die Reihenfolge schätzt Häufigkeit × Spieler × Server, mit mmo-r als vollstem Server.
Pfade und Takte sind am Code geprüft, die Kosten nicht gemessen. "neutral" heißt: gleiches Ergebnis mit weniger
Arbeit. "OK" heißt: ändert Timing oder Threads und braucht Robbs OK.

| Nr | Was | Wo | Takt, Server | Kosten (Inventur) | Fix | Art |
|---|---|---|---|---|---|---|
| 1 | Das gehaltene Item wird mehrmals pro Tick als volle `ItemMeta` kopiert | `CombatSystem.java:90` → `WeaponTempo`; `EstateLiquidatorListener.java:58` (`stopSpyglass`); `SkyreaverSpoolsListener.java:130` | 1 bis 2 Ticks pro Spieler, 6 Server | schwer: etwa 8 Kopien pro Spieler und Tick mit Aetherion-Item in der Hand | erst die billige Typ-Prüfung; WeaponTempo über `EquippedGear` | Estate neutral, Skyreaver neutral nach einem Check, WeaponTempo nach Review |
| 2 | Boss-Obergrenzen: ein voller Scan lebender Entities pro Boss-Vorlage, alle im selben Tick | `BossManager.enforceAllCaps` (`:894-906`, aus `:825`) | jede Sekunde, 5 Server | schwer: mindestens 17 Scans pro Sekunde (17 Vorlagen) | ein gemeinsamer Scan pro Durchlauf; `the_hush.yml` geht mit R2 | OK + Spark |
| 3 | Geteilte Spieler-YAMLs werden bei Quit, Kick und Serverwechsel neu geschrieben; ein Wechsel parst etwa 10 solche Dateien | `PersistenceFlushListener` (`blueprintUnlocks().save()` `:66`, `getMarket().save()` `:72`, beide ohne Dirty-Check), `SkillService`, `NetworkPlayerDataSync` | jedes Quit, Kick, Wechsel; 6 Server | schwere Spitzen, wachsen mit jedem registrierten Spieler | eine Datei pro Spieler oder asynchron schreiben (alte B3) | OK |
| 4 | DEV-Mühlen-Props durchsuchen alle Entities, etwa 14-mal pro Sekunde | `MillstoneWindmill.java:52-53` (2 und 10 Ticks), `MillstoneCabinet.java:62` (10 Ticks) | 6 Server | mittel bis schwer; reine Last, wo keine Mühle steht | nur starten, wo eine steht | neutral nach Live-Check |
| 5 | Spawn-Wächter: 4 bis 6 große Box-Scans pro Spieler im selben Tick | `NaturalSpawnGuard.java:37` (`run`) | 100 Ticks, 6 Server | mittel bis schwer | ein Scan pro Spieler | neutral (gleichwertiger Umbau, Review) |
| 6 | Raid-Roster: YAML mit Skin-Daten schreiben, die Roster aller anderen Server parsen | Core `RaidRoster.java:68` | 40 Ticks, 7 Server | mittel, wächst mit Spielern im Netz | IO und Parsen asynchron | OK |
| 7 | 18 Staff- und DEV-Handler kopieren die Main-Hand-Meta vor der Aktions-Prüfung | 18 Items-Listener | jeder Main-Hand-Klick, 6 Server | mittel: 18 Kopien pro Klick | erst das Material prüfen | neutral nach Check |
| 8 | Quest-Marker: Refresh pro Spieler und NPC plus Scan aller TextDisplays | `QuestMarkerManager.java:113` | alle 2 s, 6 Server | mittel (geschätzt) | messen, unveränderte Arbeit überspringen | Spark zuerst |
| 9 | Mini-Aetherion-Waisen: jede Entity, 3 PDC-Lesungen und ein Name | `AetherionSetListener.purgeOrphanMinions` (Task `:66`, jedes 20. Mal `:230`) | 40 Ticks, 6 Server | mittel | erst den Entity-Typ prüfen | neutral; ereignisgesteuert: OK |
| 10 | NPC-Wächter: voller Scan aller Welten, Listen-Kopie, PDC pro Entity | Quests `NpcGuardListener.java:28` (`sweep`) | 100 Ticks, 6 Server | mittel | auf den vorhandenen Chunk-Load-Handler verlassen | OK |

Ohne Profil machbar: Nr. 1 (Estate, Skyreaver), 5 und 9 (Typ zuerst); nach je einem Check Nr. 4 und 7; WeaponTempo
nach Review. Erst mit Profil und OK: Nr. 2, 3, 6, 8, 10. Messplan: Spark auf mmo-r zur Spitzenzeit, dazu mmo-d und
hub, je 10 Minuten mit `--thread *`. Titans täglicher Weltwechsel auf mmo-m ist mit R3 weg; der Hush-Task steht seit 13.12. (R2, live `enabled: false`).

## 7. Stand des Audits vom 2026-11-10

| Punkt | Stand | Notiz |
|---|---|---|
| A1 `.gitattributes` | erledigt | Grundliste war da; #425 ergänzt webp, gif, ico, mp3, woff2 und `*.bin` (geprüft) |
| A2 Void-Trim | erledigt | keine Referenz auf `ExileVoidTrim` mehr (geprüft) |
| A3 sicheres Speichern | teilweise | `AtomicYaml` in 91 Dateien. Direkt gespeichert werden noch Spielerdaten in Items `OverflowStash.java:411`, Pit `HubParkour.java:1099` und `HubSecrets.java:263`, Mining `LullHunt.java:178`. `StorageInventory.java:651` und `LoadoutManager.java:583` löschen das Ziel vor dem Umbenennen (kurz keine Datei). Vor dem Umstellen live auf Symlinks und geteilte Schreiber prüfen (geprüft) |
| A4 ehrliche CI | erledigt mit #425 | alle Reactor-Tests (270 am 13.12.), UI-Probe; den SamuraiBoss-Job gab es schon, `helios-jars.yml` ist weg. Offen: `CelestialDyeTest` (R33) (geprüft) |
| A5 Doku | teilweise | #425 zieht die Einstiegs-Dokus nach; PROJECT_STATE: R40 |
| A6 GitHub | offen | 61 offene PRs, 532 Branches (R38, R39) |
| A7 Arena-Befehle | erledigt | `BloodstoneArenaCommand.java:33`, `:46`, `:59` und `AshenVoidCommand.java:31`, `:44` verlangen OP oder `aetherion.dev` (geprüft) |
| B1 Start-Schutz | erledigt für Items | `startSafely` 21-mal in `AetherionItems.java` (geprüft) |
| B2 Transfer dreimal | teilweise | Schritte 1 und 2 erledigt: nur Core hat noch `NetworkPlayerDataSync`, `TransferSnapshotStore`, `CharacterStore`. Schritt 3 (v5 abschalten): R13 (geprüft) |
| B3 gemeinsame Spielerdateien | teilweise | `SaveSlot` versetzt die Minuten-Saves; Quit und Kick schreiben weiter ganze Dateien (Abschnitt 6, Nr. 3) |
| B4 Exile-Werkzeuge | offen | inzwischen gefährlich: R1 |
| B5 Text-Aufrufe | teilweise | `AetherServices` in 229 Dateien (war 123); 93 `Class.forName("de.aetherion…")`-Stellen (geprüft) |
| C1 Ausrüstungswerte | erledigt | `EquippedGear`; drei Tick-Pfade umgehen es noch (Abschnitt 6, Nr. 1) |
| C2 Rechtsklick-Handler | offen | 52 in Items (Inventur); billiger Teil: Abschnitt 6, Nr. 7 |
| C3 Teleports | teilweise | 8 `teleportAsync`, rund 470 `teleport(`; Ankunfts-Teleports bewusst synchron (geprüft) |
| C4 Wächter-Tasks | offen | Mühle (alle 2 Ticks, nicht alle 10 s) und Casino/Roulette; Abschnitt 6, Nr. 4 |
| C5 Endless synchron | offen, klein | `EndlessSchemBuilder` ist da und wird von 6 Dungeons-Klassen benutzt; er fügt nur ein, wenn die Basiswelt fehlt (Inventur) |
| D1 Schematic-Einfügen | offen | `EldervalePaste` ist weg, `FaweQueue` weiter doppelt (R36) |
| D2 Insel-Gerüst | offen | R34 bis R37 |
| D3 Dev-Werkzeug in Live-Jars | offen | StressBots: R4 |
| D4 ActionBar | erledigt | 11 direkte Aufrufe (laut Inventur alle begründet), `ActionBarLane` in rund 210 Dateien (geprüft) |
| D5 Repo-Hygiene | teilweise | #425: FancyNpcs-Jar, Prompts, helios-Gerüst, `.nbs`-Kopie. Bleiben: Gnomon-WAV (R41), die zwei Pack-Zips in `texturepack_briefing` (bewusst). Das Live-Pack-Zip ist weiter nicht gesichert (R28) |
| D6 Kleinkram | teilweise | tote Klassen weg bis auf `TabScoreboardRebind` (R33); `/hub` und `/spawn`: R19 |
| E1 ein Spielstand für alle Server | offen | |
| E2 Items entflechten | offen | 164.354 Zeilen (war 146.000) (geprüft) |
| E3 Core verschlanken | offen | Exile-Paket im Core 7.645 Zeilen, davon 2.453 Einmal-Werkzeuge (geprüft) |
| F1 Spark-Profil | offen | Abschnitt 6 |
| F2 Dateigrößen für B3 | offen | nur live |
| F3 alte v5-Dateien | offen | R13, R14, 4.8 |
| F4 Welten `bloodstone` und Ashen Void | teilweise | `ashen_void` ist heute die Finale-Welt auf mmo-c (Abschnitt 5); `bloodstone`: R5 |
| F5 PR #145 | offen | noch offen; die Exile wurde am 10.12. neu gebaut (R38) |
| F6 `/hub` und `/spawn` | erledigt | `PROJECT_STATE.md:673` sagt, wer gewinnt (R19) |

## 8. Methode und Grenzen

- **Inventur:** sieben Berichte, nur lesend, über `main` @ `7d18b51` (12.12.): Reste stillgelegter Funktionen;
  Alt-Daten und Migrationen (Anker: der geloggte Wipe vom 29.11., Commit `12f0bb64`); doppelter Code (CPD aus
  PMD 7.7.0 mit 120 Tokens, dazu difflib-Ähnlichkeit); Befehle, Rechte, Config-Schlüssel und Ressourcen (plugin.yml
  und YAML geparst, jeder Schlüssel gegen alle String-Literale); Resource-Pack (Referenzgraph über 5.316 Dateien);
  Hygiene, Doku, CI; Performance (417 Timer-Stellen und 1.346 Event-Handler gelesen).
- **Toter Code:** ProGuard wie in 2.2.
- **Dieses Dokument:** jede Fundstelle in Abschnitt 4 und 5 am Code von `3b1391f` nachgelesen, wo nicht anders
  markiert. Dazu: `on:` mit SnakeYAML 2.2 nachgestellt; die REV-Konstanten gegen die Dateien des Wipe-Commits
  verglichen; `StoryState` auf dem Branch von Teil 2 gelesen; offene PRs und Branches über die GitHub-REST-API
  gezählt (13.12., nur lesend). Zahlen mit "~" sind Schätzungen der Inventur.
- **Aus der Cloud nicht prüfbar:** Live-Configs, das Live-Pack-Zip, welche Jar-Version auf welchem Server liegt,
  Live-Datenordner (Transfer, Loadouts, Skills, Inselstände), LuckPerms, Welten, Logs. Es gibt kein Spark-Profil.
  Die Inventur hatte nur einen Commit Historie, Altersangaben fehlen deshalb.
- **Nicht bewertet:** gesperrte Systeme und Gnomon. CPD findet nur exakte Kopien; umgebaute Duplikate zeigt nur die
  difflib-Ähnlichkeit.
