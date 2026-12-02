/**
 * The home page's pictures. Every one is a real screenshot from the game: a vanilla 1.21.1 client with the
 * server's own resource pack, standing in a private copy of the live world (HUD off, no shaders). The files
 * live in public/shots as <name>-480.webp, -960.webp and -1600.webp (16:9); the hero also has -1920.webp.
 * A stop's first picture is its postcard; the rest open in the gallery. Captions say where you stand.
 */
import { asset } from './lib/asset.js'

export const SHOT_W = [480, 960, 1600]

export const shotSrc = (name, w = 960) => asset(`shots/${name}-${w}.webp`)
export const shotSet = (name, widths = SHOT_W) => widths.map((w) => `${shotSrc(name, w)} ${w}w`).join(', ')

export const HERO = {
  name: 'mb_hero',
  widths: [960, 1600, 1920],
  place: { en: 'Morningbell, where everyone starts', de: 'Morningbell, wo alle anfangen' },
}

/** The lobby's moon gate at dusk, behind the three steps to join. */
export const JOIN_SHOT = 'hub_dusk'

export const STOPS = {
  lobby: [
    ['hub_gate', 'The plaza before the moon gate', 'Der Platz vor dem Mondtor'],
    ['hub_wide', 'The lobby isle', 'Die Lobby-Insel'],
    ['hub_south', 'The south side of the isle', 'Die Südseite der Insel'],
    ['hub_north', 'The north side, with its old pillars', 'Die Nordseite mit ihren alten Säulen'],
    ['hub_high', 'The moon gate from above', 'Das Mondtor von oben'],
  ],
  morningbell: [
    ['mb_church', 'The church with the great bell, where everyone arrives', 'Die Kirche mit der großen Glocke, wo alle ankommen'],
    ['mb_village', 'The village', 'Das Dorf'],
    ['mb_harbour', 'The beach and the cog Frieda', 'Der Strand und die Kogge Frieda'],
    ['mb_mill', 'The mill and the fields', 'Die Mühle und die Felder'],
    ['mb_falls', 'The falls by the quarry', 'Der Wasserfall am Steinbruch'],
    ['mb_quarry', 'The quarry', 'Der Steinbruch'],
    ['mb_hero2', 'Morningbell from the water', 'Morningbell vom Wasser aus'],
    ['mb_top', 'The whole island from above', 'Die ganze Insel von oben'],
  ],
  mainland: [
    ['r_harbour_d', 'Anker Harbour', 'Anker Harbour'],
    ['r_harbour_sunset', 'Anker Harbour at sunset, from Seawatch Point', 'Anker Harbour bei Sonnenuntergang, von Seawatch Point aus'],
    ['r_skyreach', 'Towards Mount Skyreach', 'Richtung Mount Skyreach'],
    ['r_harbour_a', 'The bay of Anker Harbour', 'Die Bucht von Anker Harbour'],
    ['r_harbour_c', 'The docks', 'Die Docks'],
    ['r_capital_b', 'Over Southwood, towards the Capital', 'Über Southwood, Richtung Hauptstadt'],
    ['r_whisperwood', 'Whisperwood Wilds', 'Whisperwood Wilds'],
    ['r_colosseum', 'On the way to the Colosseum', 'Auf dem Weg zum Kolosseum'],
    ['r_borderlands', 'The Borderlands', 'Die Borderlands'],
  ],
  isles: [
    ['r_isle_farming', 'The farming isle', 'Die Farming-Insel'],
    ['r_isle_mining', 'The mining isle', 'Die Mining-Insel'],
    ['r_isle_fishing', 'The fishing isle', 'Die Fishing-Insel'],
  ],
}

/** The three islands you can start your own from, rendered from the game's building files (transparent). */
export const STARTERS = [
  {
    id: 'grove',
    name: 'Grove Camp',
    en: 'A mossy woodland isle under a big old oak.',
    de: 'Eine moosige Waldinsel unter einer großen alten Eiche.',
  },
  {
    id: 'quarry',
    name: 'Quarry Outpost',
    en: 'A rocky isle with ore in the stone and a mine mouth.',
    de: 'Eine felsige Insel mit Erz im Stein und einem Stolleneingang.',
  },
  {
    id: 'tide',
    name: 'Tide Dock',
    en: 'A sandy isle round a lagoon, a rowboat waiting.',
    de: 'Eine Sandinsel um eine Lagune, ein Ruderboot wartet.',
  },
]
export const starterSrc = (id) => asset(`shots/starter-${id}.webp`)

/** Further on: pictures that were already on the site, also taken in the game. */
export const LATER = {
  dungeons: 'world/throne-of-ashes.jpg',
  exile: 'world/exile-hofstadt.jpg',
}
