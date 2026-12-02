/**
 * The home page's words. The page walks the way a new player goes, one stop at a time, most with a real
 * screenshot from the game (public/shots, see shots.js). Depth lives in the wiki.
 * Numbers here are the game's own (docs/PROJECT_STATE.md). Texts a ten-year-old understands.
 */
const en = {
  hero: {
    pitch: 'A whole MMO, built inside Minecraft.',
    versionLine: 'Java Edition {version} · free to play',
    scroll: 'Take a look around',
  },
  about: {
    title: 'Nothing here is off the shelf.',
    body: 'You still chop, mine, fish and fight with your own two hands. Around that stands a world written from nothing: skills, quests, dungeons, bosses, a player economy and a story that takes its time.',
    facts: ['Sixty skills', 'Fourteen districts', 'Seventy creatures to catch', 'Nothing for sale that makes you stronger'],
  },
  journey: {
    title: 'Your way through Lullvane',
    lead: 'The pictures below are real screenshots from the game. Click one to see more of the place.',
    more: 'More pictures',
    photos: '{n} pictures',
    close: 'Close',
    prev: 'Previous picture',
    next: 'Next picture',
    shot: 'In-game screenshot',
    stops: {
      lobby: {
        place: 'The lobby',
        title: 'It starts above the clouds.',
        body: 'You land on a small isle in the sky. A dragon circles, a ship sails past, and the moon gate takes you on. Pick your language once: it holds for the whole network.',
      },
      morningbell: {
        place: 'Morningbell',
        title: 'Your first morning.',
        body: 'Every new player starts on this little island, just before sunrise. Ring the bell and the sun comes up. Then the islanders show you one thing at a time: fell a tree, dig stone, put on armour, cut wheat, catch your first pet. On the Flat, Old Clanger is waiting: a hermit crab wearing the harbour bell.',
        more: 'How to get started',
      },
      mainland: {
        place: 'Anker Harbour and the Capital',
        title: 'One island. You will know it by heart.',
        body: 'Captain Wim takes you across on the cog Frieda. On the main island wait the Capital, the market and Temper’s forge. Fourteen districts, fifty-four landmarks, seven bells you can ring and giant mushrooms that double as fast travel. Some evenings the island does something on its own: a Lantern Festival, an Aurora, a Starfall you can wish on.',
        chart: 'The main island, as charted',
        more: 'Open the chart',
      },
      isles: {
        place: 'The skill isles',
        title: 'Every job is a small game.',
        body: 'Mining, farming, foraging and fishing each have an island of their own, with their own people, events and records. A tree has a rhythm here. So does a wheat field, a fishing line and a vein of ore. You get good, your tools get better, and the rare stuff starts to show up.',
        more: 'All the skills',
      },
      pets: {
        place: 'Pets',
        title: 'More than seventy things that will follow you home.',
        body: 'Throw a sphere. Pets level up, fight next to you and feed your stats, from a wolf to a sack of potatoes. One catch in 4,096 is shiny.',
        // entries of the in-game Aetherlex, word for word (src/data/pets.js)
        cards: [
          { name: 'Farm Rabbit', note: 'Employee of the carrot. HR is a scarecrow.', rarity: 'common' },
          { name: 'Wolf', note: 'Loyalty with teeth. The pack invoice is itemized.', rarity: 'legendary' },
          { name: 'Sack of Potatoes', note: 'A burlap conspiracy. Contains potatoes, denial, and a union pamphlet.', rarity: 'mythic' },
        ],
        more: 'The whole Aetherlex',
      },
      island: {
        place: 'Your own island',
        title: 'At level 20, you get your own island.',
        body: 'At the Isle Dock you walk through one of three gates, and the island behind it is yours: quarries with minions, mills, forges and belts that carry it all. At level 75 a guild can raise a hall and a beacon of its own.',
        note: 'The three starting islands, rendered from the game’s own building files.',
        more: 'How your island works',
      },
    },
  },
  later: {
    title: 'Further on',
    dungeons: {
      title: 'Under the clouds, the Warden’s Prison.',
      body: 'Instanced floors, you and your friends, nobody else. Every run deals its rooms from a deck of set pieces. Boss weapons drop from bosses, and only from bosses.',
      more: 'How dungeons work',
    },
    exile: {
      title: 'Past the fog, there is a city.',
      body: 'Most people will not see this city for a long time. The windows are lit. Nobody will tell you why.',
      more: 'Read the rumours',
    },
  },
  join: {
    title: 'Three steps to the first bell.',
    steps: [
      { title: 'Just Minecraft', body: 'Lullvane needs no mods: Java {version} from the official launcher is all it takes. Our modpack is optional, for more FPS and the AetherionLight shader.' },
      { title: 'Add the server', body: 'Multiplayer, Add Server, then paste the address.' },
      { title: 'Ring the bell', body: 'The moon gate in the lobby takes you to Morningbell. Ring the bell there. Everything after that is up to you.' },
    ],
    more: 'Also here',
    vanilla: 'A plain vanilla server, for when you want one.',
    playground: 'Your own free server, in a minute.',
    wiki: 'The wiki: questions, skills, rumours.',
    discord: 'Discord, where the bugs and the jokes go.',
    support: 'How support works, and why it buys nothing.',
  },
  finale: {
    title: 'See you at the bell.',
  },
}

const de = {
  hero: {
    pitch: 'Ein ganzes MMO, gebaut in Minecraft.',
    versionLine: 'Java Edition {version} · kostenlos',
    scroll: 'Schau dich um',
  },
  about: {
    title: 'Nichts hier ist von der Stange.',
    body: 'Du hackst, gräbst, angelst und kämpfst weiter mit deinen eigenen zwei Händen. Drumherum steht eine Welt, die von null an geschrieben wurde: Skills, Quests, Dungeons, Bosse, eine Spielerwirtschaft und eine Geschichte, die sich Zeit lässt.',
    facts: ['Sechzig Skills', 'Vierzehn Bezirke', 'Siebzig Kreaturen zum Fangen', 'Nichts zu kaufen, was dich stärker macht'],
  },
  journey: {
    title: 'Dein Weg durch Lullvane',
    lead: 'Die Bilder hier sind echte Screenshots aus dem Spiel. Klick auf eins, dann siehst du mehr von dem Ort.',
    more: 'Mehr Bilder',
    photos: '{n} Bilder',
    close: 'Schließen',
    prev: 'Vorheriges Bild',
    next: 'Nächstes Bild',
    shot: 'Screenshot aus dem Spiel',
    stops: {
      lobby: {
        place: 'Die Lobby',
        title: 'Es fängt über den Wolken an.',
        body: 'Du landest auf einer kleinen Insel im Himmel. Ein Drache zieht Kreise, ein Schiff segelt vorbei, und das Mondtor bringt dich weiter. Deine Sprache wählst du einmal: Sie gilt im ganzen Netzwerk.',
      },
      morningbell: {
        place: 'Morningbell',
        title: 'Dein erster Morgen.',
        body: 'Jeder neue Spieler fängt auf dieser kleinen Insel an, kurz vor Sonnenaufgang. Läute die Glocke, und die Sonne geht auf. Dann zeigen dir die Inselleute eins nach dem anderen: einen Baum fällen, Stein abbauen, eine Rüstung anziehen, Weizen schneiden, dein erstes Pet fangen. Auf dem Watt wartet Old Clanger: ein Einsiedlerkrebs, der die Hafenglocke als Haus trägt.',
        more: 'So fängst du an',
      },
      mainland: {
        place: 'Anker Harbour und die Hauptstadt',
        title: 'Eine Insel. Du wirst sie auswendig kennen.',
        body: 'Kapitän Wim bringt dich mit der Kogge Frieda hinüber. Auf der Hauptinsel warten die Hauptstadt, der Markt und Tempers Schmiede. Vierzehn Bezirke, vierundfünfzig Wahrzeichen, sieben Glocken zum Läuten und Riesenpilze, die zugleich Schnellreise sind. Manche Abende macht die Insel etwas von selbst: ein Laternenfest, eine Aurora, ein Sternenfall, bei dem du dir etwas wünschen kannst.',
        chart: 'Die Hauptinsel, wie sie vermessen wurde',
        more: 'Die Karte öffnen',
      },
      isles: {
        place: 'Die Skill-Inseln',
        title: 'Jeder Job ist ein kleines Spiel.',
        body: 'Mining, Farming, Foraging und Fishing haben jeweils eine eigene Insel, mit eigenen Leuten, Events und Rekorden. Ein Baum hat hier einen Rhythmus. Ein Weizenfeld auch, eine Angelschnur und eine Erzader ebenso. Du wirst besser, dein Werkzeug wird besser, und dann tauchen die seltenen Sachen auf.',
        more: 'Alle Skills',
      },
      pets: {
        place: 'Pets',
        title: 'Mehr als siebzig Dinge, die dir nach Hause folgen.',
        body: 'Wirf eine Sphäre. Pets leveln, kämpfen neben dir und füttern deine Werte, vom Wolf bis zum Kartoffelsack. Einer von 4.096 Fängen ist shiny.',
        cards: [
          { name: 'Feldhase', note: 'Mitarbeiter der Karotte. Die Personalabteilung ist eine Vogelscheuche.', rarity: 'common' },
          { name: 'Wolf', note: 'Treue mit Zähnen. Die Rudel-Rechnung ist aufgeschlüsselt.', rarity: 'legendary' },
          { name: 'Kartoffelsack', note: 'Eine Verschwörung aus Jute. Enthält Kartoffeln, Verdrängung und ein Gewerkschaftsflugblatt.', rarity: 'mythic' },
        ],
        more: 'Der ganze Aetherlex',
      },
      island: {
        place: 'Deine eigene Insel',
        title: 'Ab Level 20 gehört dir eine eigene Insel.',
        body: 'Am Isle Dock gehst du durch eines von drei Toren, und die Insel dahinter gehört dir: Steinbrüche mit Minions, Mühlen, Schmieden und Förderbänder, die alles verbinden. Ab Level 75 kann eine Gilde ihre eigene Halle und ihr eigenes Leuchtfeuer errichten.',
        note: 'Die drei Start-Inseln, gerendert aus den Baudateien des Spiels.',
        more: 'So funktioniert deine Insel',
      },
    },
  },
  later: {
    title: 'Was danach kommt',
    dungeons: {
      title: 'Unter den Wolken liegt das Gefängnis des Wärters.',
      body: 'Instanzierte Etagen, du und deine Freunde, sonst niemand. Jeder Run teilt seine Räume aus einem Deck von Versatzstücken aus. Boss-Waffen droppen von Bossen, und nur von Bossen.',
      more: 'So funktionieren Dungeons',
    },
    exile: {
      title: 'Hinter dem Nebel liegt eine Stadt.',
      body: 'Die meisten werden diese Stadt lange nicht zu sehen bekommen. In den Fenstern brennt Licht. Niemand wird dir sagen, warum.',
      more: 'Die Gerüchte lesen',
    },
  },
  join: {
    title: 'Drei Schritte bis zur ersten Glocke.',
    steps: [
      { title: 'Einfach Minecraft', body: 'Lullvane braucht keine Mods: Java {version} aus dem offiziellen Launcher reicht. Unser Modpack ist freiwillig, für mehr FPS und den AetherionLight-Shader.' },
      { title: 'Server hinzufügen', body: 'Multiplayer, Server hinzufügen, dann die Adresse einfügen.' },
      { title: 'Die Glocke läuten', body: 'Das Mondtor in der Lobby bringt dich nach Morningbell. Läute dort die Glocke. Alles danach liegt an dir.' },
    ],
    more: 'Außerdem hier',
    vanilla: 'Ein normaler Vanilla-Server, wenn dir danach ist.',
    playground: 'Dein eigener Gratis-Server, in einer Minute.',
    wiki: 'Das Wiki: Fragen, Skills, Gerüchte.',
    discord: 'Discord, da landen die Bugs und die Witze.',
    support: 'Wie Support funktioniert und warum er nichts kauft.',
  },
  finale: {
    title: 'Wir sehen uns an der Glocke.',
  },
}

export const HOME = { en, de }
