# Lullvane UI system: where things go on the screen

Robb, 2026-12-09: "wir müssen hier wirklich mal ein einheitliches und absurd cleanes UI erstellen und festlegen."
This file is that rule. It names the zones of the screen, what may stand in each, and the code that draws it. A new
display picks a zone here; it does not invent a place of its own. Models looked at: The Witcher 3 (one tracked
quest under the minimap, everything else off screen until asked for) and Borderlands 4 (compass + one objective on
the right, loot and XP as a short feed on the left, nothing in the middle outside a fight).

## The zones

| Zone | Place | What stands there | Drawn by |
|---|---|---|---|
| Status | top left | level, health, EXP, coins and the two counters; cooldown rows under it | Items `StatusPanel` |
| Feed | under Status, the same width | what just happened to you: loot, skill ups, payments, a place's short word. One plate per note, at most four lines, it leaves by itself | Core `HudNotes` -> Items `HudSlots.notes` |
| Compass | top right | the compass ring with the minimap in it (where a map exists), markers on its band | Items `RadarHud`, `MiniMap` |
| Place | under the Compass | the name of where you are | Items `RadarHud` (place plate) |
| Goal | under Place | ONE bar: the thing to do now, with its distance. It is the biggest plate on the right | Core `HudTop` |
| Side | under Goal, the Goal's width | at most three quiet cards: what else is running (orders, an isle's state, a boss's phase) | Items `HudSlots.cards` |
| Focus | under the crosshair | one timing moment (strike rhythm, cast, catch window). Nothing else ever | Core `HudFocus` |
| Lane | over the hotbar | one short line for the hand: what the item in it does, a refusal, a key | Core `ActionBarLane` |
| Talk | in the world | an NPC's words in its bubble, its choices as chips, long text on its card | Quests `TalkUx` |
| Card | middle, on request | a place card or a caption plate: arrival, a film's line. Never vanilla title text | Core place card / caption |

## The rules

1. **Two columns, two widths.** Everything in the left column is as wide as the Status tile (`HudPen.PLATE_W`);
   everything in the right column under the Compass is as wide as the Goal bar. No plate is wider than the head of
   its column.
2. **One goal.** The Goal bar is the only large plate on the right. What is not the goal is a Side card (smaller,
   quiet) or not on screen.
3. **What happened goes left, what to do goes right.** A reward, a find, a level, a payment is a Feed note. A task,
   an order, a timer is Goal or Side. Nothing is both.
4. **Chat belongs to players.** No NPC line, quest status, craft result or system hint is written to chat.
5. **No vanilla title, subtitle or boss bar look.** Text on screen comes from our plates; the vanilla XP bar is
   clear, its numbers live in Status.
6. **The middle stays empty** outside Focus and a Card. Nothing permanent sits under the crosshair.
7. **One language per player.** Every line has its German and its English form (`Say.t`, `Txt`, two-language
   displays); a display never mixes them.
8. **The HUD has its own size.** Plates are drawn by the text shader at the art's scale and do not grow with the
   GUI scale.
9. **A display says it once.** The same fact never stands in two zones at the same time (a goal in the Goal bar is
   not repeated as a Side card or over the hotbar).

## Checking a change without a client

`AetherionItems/tools/hud_preview.py` draws whole HUD screens the way the 1.21.1 client and the pack's text shader
do: `HudSceneSamplesTest` (run with `-Dhud.scenes=<file>`) writes the real painter's titles for a set of scenes, the
tool turns them into pictures. A change to `rendertype_text.vsh` (gen_carrier.py) must be mirrored in the tool's
`place`.

## Minimap

Server-side, no mod: painted maps of places our generators build (`tools/gen_minimap.py`: the Mining Isle's town
from above and a floor plan per station), cut into 8 px tiles of font `aetherion:map`; the text shader turns them
about the compass's middle. A sheet carries proof blocks, so the map shows only on the server whose world holds the
place. Places without a painted map keep the plain compass. A live map of any terrain needs the client mod.
