#!/usr/bin/env python3
"""Build the served resource pack: the live zip plus the HUD and menu art from AetherionItems/resourcepack.

    python build_served_pack.py <live.zip> <out.zip> <vanilla 1.21.1 client jar>

AetherionItems/resourcepack is only the source of the HUD and GUI art; its item models and textures are
stale, so they are never copied. This takes the zip that is live now, swaps in exactly the paths in COPY,
drops the ones in DROP, merges the menu icon overrides into the item models (merge_gui_overrides.py), makes
it safe for clients newer than 1.21.1 (newer_clients.py) and writes a deterministic zip. Then: upload it over
the served zip, ``aepack reload`` + ``aepack push`` on the proxy. The backends advertise no pack; the proxy sends it once per session.
"""
import hashlib
import json
import os
import shutil
import sys
import tempfile
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
REPO_PACK = os.path.normpath(os.path.join(HERE, '..', 'resourcepack'))
sys.path.insert(0, HERE)
import gen_gui_chrome  # noqa: E402
import merge_gui_overrides  # noqa: E402
import newer_clients  # noqa: E402
import zfight  # noqa: E402

# Owned by the generators in this folder (gen_carrier.py, gen_gui_icons.py, gen_gui_chrome.py).
COPY = (
    'assets/aetherion/font/carrier.json',
    'assets/aetherion/textures/font/carrier',
    # The minimap inside the compass (gen_minimap.py): the tile font and its sheets.
    'assets/aetherion/font/map.json',
    'assets/aetherion/textures/font/map',
    'assets/minecraft/shaders/core/rendertype_text.vsh',
    'assets/minecraft/shaders/core/rendertype_text.json',
    # The tab list's frame and row fills (2026-12-13, gen_tab_art.py write_shader): the three frame fills become ONE
    # panel in ink and brass, drawn per pixel by the fragment shader, the rows draw nothing. And every tooltip in
    # the Journal's make, dark ink and a brass line (gen_tooltip.py): this shader for 1.21.1, the two sprites for the
    # clients from 1.21.2 on.
    'assets/minecraft/shaders/core/rendertype_gui.vsh',
    'assets/minecraft/shaders/core/rendertype_gui.fsh',
    # Cloth that waves (round islewalk, 2026-12-18, cloth_props.py): the item displays' two shaders (Fast/Fancy and
    # Fabulous) move the flags' cloth by the data in their sprites; everything else they draw as the game does.
    'assets/minecraft/shaders/core/rendertype_entity_translucent_cull.vsh',
    'assets/minecraft/shaders/core/rendertype_entity_translucent_cull.json',
    'assets/minecraft/shaders/core/rendertype_item_entity_translucent_cull.vsh',
    'assets/minecraft/shaders/core/rendertype_item_entity_translucent_cull.json',
    'assets/minecraft/textures/gui/sprites/tooltip',
    # The tab list's info rows carry no ping bars: TAB sends them latency -1 (empty-slot-ping-value), the client
    # draws "unknown" for that, and this draws it as nothing. Real players always have a latency of 0 or more.
    'assets/minecraft/textures/gui/sprites/icon/ping_unknown.png',
    # The player list's own rows (gen_tab_art.py tab_row): headings, stat icons, the ornament.
    'assets/aetherion/font/tab_row.json',
    'assets/minecraft/textures/gui/sprites/boss_bar/blue_background.png',
    'assets/aetherion/textures/item/gui',
    'assets/aetherion/models/item/gui',
    # The modelled boss bodies (BossEngine/tools/bossforge): a model a part, an atlas a boss, and the model that
    # shows nothing for what a hidden boss holds. Their CustomModelData rows are in gui_icons.json.
    'assets/aetherion/textures/item/boss',
    'assets/aetherion/models/item/boss',
    # The boss weapons in the hand (BossEngine/tools/bossforge/weapons.py); their codes are in gui_icons.json and
    # in de.aetherion.items.item.BossWeaponLook.
    'assets/aetherion/textures/item/weapon',
    'assets/aetherion/models/item/weapon',
    # The props of the boss fights and the grappling hook (BossEngine/tools/bossforge/props.py): what a boss
    # throws, stands on and leaves behind, the hook's head, line and the hook in the hand. Their codes are in
    # gui_icons.json (music_disc_relic from 9301, fishing_rod 9007).
    'assets/aetherion/textures/item/prop',
    'assets/aetherion/models/item/prop',
    # The Exile bosses' own matter (BossEngine tools/bossforge/exile.py, BossBlocks): every piece of their bodies
    # and everything they throw, in place of the scaled vanilla blocks they were built of.
    'assets/aetherion/textures/item/exile',
    'assets/aetherion/models/item/exile',
    # The story props (tools/storyforge, StoryProps): the Exile's lamps, the Faded and what they left, the wrecks
    # of the lost patrol and the King's Road. Their codes are in gui_icons.json (nautilus_shell from 8901).
    'assets/aetherion/textures/item/story',
    'assets/aetherion/models/item/story',
    # The Manager's book pages (every gui_aetherion_*.png, see PAGE_TEXTURES) and their caption fonts
    # (gen_gui_chrome.py: render + write_caption_fonts).
    'assets/aetherion/font/mgr_caption_1.json',
    'assets/aetherion/font/mgr_caption_2.json',
    'assets/aetherion/font/mgr_caption_3.json',
    # Worn armor: one trim texture per set for 1.21.1 and 1.21.2+ clients, and their atlas (gen_armor_trims.py).
    'assets/aetherion/textures/trims',
    'assets/minecraft/atlases/armor_trims.json',
    # Display-effect glyphs (gen_vfx_art.py), drawn by DisplayVfx.
    'assets/aetherion/font/vfx.json',
    'assets/aetherion/textures/font/vfx',
    # Rank and level badges (gen_rank_badges.py); minecraft:default references them, see add_badge_reference.
    'assets/aetherion/font/badges.json',
    'assets/aetherion/textures/font/badges',
    # NPC name capsules, quest coins and role emblems over every NPC (gen_npc_badges.py; Quests' NpcBadge).
    'assets/aetherion/font/npc.json',
    'assets/aetherion/textures/font/npc',
    # The book-page kit (gen_gui_kit.py): frames, parchment, pockets, seals, plates and caps that ChromePage lays out
    # in any chest menu's title; minecraft:default references it, see add_font_references.
    'assets/aetherion/font/kit.json',
    'assets/aetherion/textures/font/kit',
    # The Aether Journal's line texts (gen_journal_art.write_line_fonts): vanilla letters moved onto rows 1..4,
    # named by JournalPage. Its spread, ribbons and strong line are kit glyphs (0xE400..0xE443) above.
    'assets/aetherion/font/jrn_line_0.json',
    'assets/aetherion/font/jrn_line_1.json',
    'assets/aetherion/font/jrn_line_2.json',
    'assets/aetherion/font/jrn_line_3.json',
    'assets/aetherion/font/jrn_line_4.json',
    'assets/aetherion/font/jrn_hi_1.json',
    'assets/aetherion/font/jrn_lo_1.json',
    'assets/aetherion/font/jrn_hi_2.json',
    'assets/aetherion/font/jrn_lo_2.json',
    'assets/aetherion/font/jrn_hi_3.json',
    'assets/aetherion/font/jrn_lo_3.json',
    'assets/aetherion/font/jrn_hi_4.json',
    'assets/aetherion/font/jrn_lo_4.json',
    # The breadcrumb strip under every sub-page (gen_journal_art.write_crumb_fonts, 2026-12-12): jrn_crumb_<rows>.json,
    # added below with every other jrn_*.json the generator wrote.
    # Hub lobby glyphs (gen_hub_glyphs.py): emblem, station icons, drawn by AetherionPit on the hub.
    'assets/aetherion/font/hub.json',
    'assets/aetherion/textures/font/hub',
    # The tab list's header and footer (gen_tab_art.py): wordmark, the server's name between rules, online and ping;
    # sent as text in these fonts by Core's TabFrame on every backend.
    'assets/aetherion/font/tab.json',
    'assets/aetherion/font/tab_name.json',
    'assets/aetherion/font/tab_stat.json',
    'assets/aetherion/textures/font/tab',
    # Hub props (gen_hub_props.py): scrolls, lamps, signposts, ducklings, crystals; item displays on the hub.
    'assets/aetherion/models/item/hub',
    'assets/aetherion/textures/item/hub',
    # Pet bodies (Aethermobs/tools/petforge): one folder of part models and one atlas per species; their codes on
    # minecraft:phantom_membrane come from gui_icons.json like the hub props.
    'assets/aetherion/models/item/pet',
    'assets/aetherion/textures/item/pet',
    # Island props and the delivery airship (gen_isle_props.py): item displays on the islands, the Dock Marks
    # shop's decorations; their codes on minecraft:armadillo_scute come from gui_icons.json.
    'assets/aetherion/models/item/isle',
    'assets/aetherion/textures/item/isle',
    # World props (gen_world_props.py): lamps, the quarry's track and cart, finger posts, boats; item displays that
    # WorldDecor shows from a world's decor.json (Morningbell first); their codes on minecraft:turtle_scute.
    'assets/aetherion/models/item/world',
    'assets/aetherion/textures/item/world',
    # Our doors (door_props.py, 2026-12-19): oak, spruce, dark oak and warped doors wear the cottage, townhouse, keep
    # and harbour designs (blockstates and block models); the leaves Core's DoorSwing glides are item models whose
    # codes on minecraft:turtle_scute come from gui_icons.json.
    'assets/minecraft/blockstates/oak_door.json',
    'assets/minecraft/blockstates/spruce_door.json',
    'assets/minecraft/blockstates/dark_oak_door.json',
    'assets/minecraft/blockstates/warped_door.json',
    'assets/aetherion/models/block/door',
    'assets/aetherion/models/item/door',
    # Lullveins items with their own look (gen_lull_items.py): the Lull Drill, a flat handheld sprite; its code on
    # minecraft:netherite_pickaxe comes from gui_icons.json.
    'assets/aetherion/models/item/lull',
    'assets/aetherion/textures/item/lull',
    # Quest items with their own look (gen_quest_items.py): Temper's Iron Horseshoes; the code on
    # minecraft:iron_nugget comes from gui_icons.json.
    'assets/aetherion/models/item/quest',
    'assets/aetherion/textures/item/quest',
    # The Deep's item pictures (gen_deep_items.py): dungeon armour, sigils, the Tally, Core shards. Their codes
    # (10500 to 10599 on the armour materials and minecraft:prismarine_shard) come from gui_icons.json; the Deep's
    # weapons are models in item/weapon.
    'assets/aetherion/models/item/deep',
    'assets/aetherion/textures/item/deep',
    # Hub sounds (gen_hub_sounds.py): the duck's quack, the wind bell, the sky ship's horn. Their events are merged
    # into the pack's sounds.json from sounds_hub.json, see merge_sounds.
    'assets/aetherion/sounds/hub',
    # The Tiny Ore Troll's body (gen_mob_models.py; its codes on minecraft:popped_chorus_fruit come from
    # gui_icons.json). The mobs' voices have no files of ours: sounds_mob.json points their events at the game's own
    # recorded sounds (2026-12-09; the synthesized troll voice is gone), see merge_sounds and drop_gone.
    'assets/aetherion/models/item/mob',
    'assets/aetherion/textures/item/mob',
    # The vanilla XP bar's two sprites, clear (2026-12-06: the level and its EXP live in the status frame top left;
    # Items' AetherionXpBarSync holds the vanilla bar at level 0). The mount's jump bar keeps its own sprites.
    'assets/minecraft/textures/gui/sprites/hud/experience_bar_background.png',
    'assets/minecraft/textures/gui/sprites/hud/experience_bar_progress.png',
    # The overlay the game draws for a carved pumpkin on the own head, in the films' white (2026-12-06): Core's
    # CineCam tells a joining client it wears one until the film's lens has its eyes, so the first moment of an
    # arrival film is white and not a free look round the bay. Nobody wears pumpkins here otherwise.
    'assets/minecraft/textures/misc/pumpkinblur.png',
    # A real beacon's beam in our own look (gen_beacon_beam.py, 2026-12-09): moon light with fine threads winding
    # up it. The game draws that beam itself, the pack can only paint it; our own markers use Core's LightPillar.
    'assets/minecraft/textures/entity/beacon_beam.png',
    # The burning overlay on the own screen (gen_fire_overlay.py, 2026-12-09): low soft flames along the bottom edge
    # instead of the vanilla wall of fire; the game draws it from this strip of block/fire_1.
    'assets/minecraft/textures/block/fire_1.png',
    'assets/minecraft/textures/block/fire_1.png.mcmeta',
    # The particles the client still draws by itself (gen_particle_skins.py, 2026-12-13): the own crit stars, torch
    # flames and smoke, real campfire smoke, painted in our vfx pixel language. Everything the server draws is ours.
    'assets/minecraft/textures/particle',
    # Vanilla screens as pages of the book: parchment, pockets, leather wells (gen_book_screens.py, UI pass
    # 2026-12-12), the sprites the client lays over them, the written book's page, and our recipe-book button
    # (gen_vanilla_gui.py).
    'assets/minecraft/textures/gui/container',
    'assets/minecraft/textures/gui/sprites/container',
    'assets/minecraft/textures/gui/sprites/widget',
    'assets/minecraft/textures/gui/sprites/toast',
    'assets/minecraft/textures/gui/sprites/hud/hotbar.png',
    'assets/minecraft/textures/gui/sprites/hud/hotbar_selection.png',
    'assets/minecraft/textures/gui/sprites/hud/hotbar_offhand_left.png',
    'assets/minecraft/textures/gui/sprites/hud/hotbar_offhand_right.png',
    'assets/minecraft/textures/gui/recipe_book.png',
    'assets/minecraft/textures/gui/sprites/recipe_book',
    'assets/minecraft/textures/gui/book.png',
    # The live Oak (Crit Damage) Booster texture is fully transparent; this is the repo's art without its frame.
    'assets/minecraft/textures/item/oak_booster.png',
    # The Canopy Cleaver's blueprint drew the axe itself (its model pointed at canopy_cleaver.png); now a parchment
    # with the axe on it like the other five blueprints (Robb 2026-12-04).
    'assets/minecraft/textures/item/blueprint_canopy_cleaver.png',
    'assets/minecraft/models/item/blueprint_canopy_cleaver.json',
    # The Pocket Press charm (gen_charm_press.py); press_charm() hangs it on the piston at CMD 3203.
    'assets/minecraft/textures/item/charm_press.png',
    'assets/minecraft/models/item/charm_press.json',
    # The Pet Biscuit (gen_pet_biscuit.py); item_override() hangs it on the cookie at CMD 3210.
    'assets/minecraft/textures/item/pet_biscuit.png',
    'assets/minecraft/models/item/pet_biscuit.json',
    # The combat glyphs (gen_combat_glyphs.py), a quarter of their old size since 2026-12-10 (Robb: "das is ziemlich
    # groß und in kämpfen teils störend").
    'assets/aetherion/font/combat.json',
    # The game's attack indicator in the HUD's hand (gen_attack_indicator.py, 2026-12-10); our swing ring is gone.
    'assets/minecraft/textures/gui/sprites/hud/crosshair_attack_indicator_background.png',
    'assets/minecraft/textures/gui/sprites/hud/crosshair_attack_indicator_progress.png',
    'assets/minecraft/textures/gui/sprites/hud/crosshair_attack_indicator_full.png',
    'assets/minecraft/textures/gui/sprites/hud/hotbar_attack_indicator_background.png',
    'assets/minecraft/textures/gui/sprites/hud/hotbar_attack_indicator_progress.png',
    # The 3D tools (BossEngine/tools/bossforge/tools3d.py): their models and atlases, and the old model names
    # of the seven pickaxe tiers, which only point at them now (the live material files keep their
    # CustomModelData rows). Check the live cit folders for a pickaxe rule before the first build (DROP it).
    'assets/aetherion/models/item/tool',
    'assets/aetherion/textures/item/tool',
    'assets/minecraft/models/item/beginner_pickaxe.json',
    'assets/minecraft/models/item/simple_pickaxe.json',
    'assets/minecraft/models/item/mining_pickaxe.json',
    'assets/minecraft/models/item/mining_pickaxe_2.json',
    'assets/minecraft/models/item/mining_pickaxe_3.json',
    'assets/minecraft/models/item/mining_pickaxe_4.json',
    'assets/minecraft/models/item/mining_pickaxe_5.json',
    # the six swords of the same line (same generator, same rule)
    'assets/minecraft/models/item/simple_sword.json',
    'assets/minecraft/models/item/combat_sword.json',
    'assets/minecraft/models/item/combat_sword_2.json',
    'assets/minecraft/models/item/combat_sword_3.json',
    'assets/minecraft/models/item/combat_sword_4.json',
    'assets/minecraft/models/item/combat_sword_5.json',
    # the six axes of the same line
    'assets/minecraft/models/item/simple_axe.json',
    'assets/minecraft/models/item/foraging_axe.json',
    'assets/minecraft/models/item/foraging_axe_2.json',
    'assets/minecraft/models/item/foraging_axe_3.json',
    'assets/minecraft/models/item/foraging_axe_4.json',
    'assets/minecraft/models/item/foraging_axe_5.json',
    # the six hoes, shown as scythes (the gaffs, the Bounty Hoe, the maul and the other scythes on hoe materials
    # keep their own models)
    'assets/minecraft/models/item/simple_hoe.json',
    'assets/minecraft/models/item/farming_hoe.json',
    'assets/minecraft/models/item/farming_hoe_2.json',
    'assets/minecraft/models/item/farming_hoe_3.json',
    'assets/minecraft/models/item/farming_hoe_4.json',
    'assets/minecraft/models/item/farming_hoe_5.json',
    # the five fishing rods: the names the live fishing_rod file maps CustomModelData 2905..2925 to (2601, the
    # Wooden Rod wand, shows t1 as well). The grappling hook (9007) keeps its own model.
    'assets/minecraft/models/item/fishing_rod_t1.json',
    'assets/minecraft/models/item/fishing_rod_t2.json',
    'assets/minecraft/models/item/fishing_rod_t3.json',
    'assets/minecraft/models/item/fishing_rod_t4.json',
    'assets/minecraft/models/item/fishing_rod_t5.json',
    # the blueprint tools of the ore trolls and the Surveyor (same generator, same rule; Robb 2026-12-19)
    'assets/minecraft/models/item/vein_siphon.json',
    'assets/minecraft/models/item/canopy_cleaver.json',
    'assets/minecraft/models/item/bounty_hoe.json',
    'assets/minecraft/models/item/tide_latch.json',
    'assets/minecraft/models/item/resonance_scythe.json',
)
# The skill pages (gen_skill_tree_art.py, 2026-12-11): the art font and its atlases, and the vanilla text moved to
# the pages' rows (skt_<y>.json, one per row height the generator uses).
COPY += ('assets/aetherion/font/skilltree.json', 'assets/aetherion/textures/font/skilltree')
COPY += tuple(sorted('assets/aetherion/font/' + name
                     for name in os.listdir(os.path.join(REPO_PACK, 'assets', 'aetherion', 'font'))
                     if name.startswith('skt_') and name.endswith('.json')))
# Every Journal font the generator wrote (jrn_line_*, jrn_hi_*, jrn_lo_*, jrn_crumb_*): a new one must never be left
# out of the served pack (the breadcrumb fonts were, until 2026-12-12).
COPY += tuple(sorted(set('assets/aetherion/font/' + name
                         for name in os.listdir(os.path.join(REPO_PACK, 'assets', 'aetherion', 'font'))
                         if name.startswith('jrn_') and name.endswith('.json')) - set(COPY)))
# The pages' transitions need their own fragment shader (gen_carrier.WITH_ANIM, off for now).
if os.path.exists(os.path.join(REPO_PACK, 'assets', 'minecraft', 'shaders', 'core', 'rendertype_text.fsh')):
    COPY += ('assets/minecraft/shaders/core/rendertype_text.fsh',)
# Every menu page of gen_gui_chrome.THEMES: copied, and registered in minecraft:default by add_page_glyphs.
# Our own recordings (gen_lull_sounds.py, 2026-12-13): every folder under sounds/; the synthesized files the live
# pack once had are dropped first (DROP), these come back in their place. Events: sounds_lullvane.json.
COPY += tuple(sorted(set('assets/aetherion/sounds/' + name
                         for name in os.listdir(os.path.join(REPO_PACK, 'assets', 'aetherion', 'sounds'))) - set(COPY)))
PAGE_TEXTURES = tuple(
    ('gui_aetherion_manager.png' if key == 'manager' else 'gui_aetherion_%s.png' % key, glyph)
    for key, _label, _accent, _sigil, _rows, glyph in gen_gui_chrome.THEMES)
COPY += tuple('assets/minecraft/textures/font/' + name for name, _glyph in PAGE_TEXTURES)
# The boss plates (gen_boss_plates.py, called by gen_bars.py): a top bar of its own for each boss that has one. Only
# these three images are copied; the older bar art (frames, icons) stays the live pack's. add_plate_glyphs puts
# their providers into every minecraft:default.
PLATE_FILES = ('plates.png', 'plates_exile.png', 'plates_deep.png', 'plate_fill.png', 'plate_pip.png')
PLATE_OWN = 'aetherion:font/bar/'
COPY += tuple('assets/aetherion/textures/font/bar/' + name for name in PLATE_FILES)
# The armour icons (gen_armor_art.py, 2026-12-10): every armour piece redrawn in 16x16 like the game's own items;
# the live item models keep naming minecraft:item/<icon>, only these pictures are swapped under them.
with open(os.path.join(HERE, 'armor_icons.txt'), encoding='utf-8') as _f:
    COPY += tuple(line.strip() for line in _f if line.strip())
# Fonts every minecraft:default references, with the code points they own there.
REFERENCES = (
    ('aetherion:badges', (0xEA00, 0xEAFF)),
    ('aetherion:kit', (0xE100, 0xE5FF)),
)
# The ActionBar status panel the carrier replaced.
DROP = (
    'assets/aetherion/font/panel.json',
    'assets/aetherion/textures/font/panel',
    # The Tiny Ore Troll's synthesized voice (2026-12-09: Robb heard it and it had to go). The mob events in
    # sounds_mob.json name the game's own recorded sounds now, so no file of ours is left to ship.
    'assets/aetherion/sounds/mob',
    # The synthesized ui / combat / boss sounds (gen_panel.py's ffmpeg tones, 2026-12-13: Robb's rule is never
    # synthesize). sounds.json (merged below) points those events at the game's own recorded sounds.
    'assets/aetherion/sounds/ui',
    'assets/aetherion/sounds/combat',
    'assets/aetherion/sounds/boss',
    # The carrier's bar is hidden by a clear BLUE background alone since 2026-12-04; the shader that dropped it
    # at the top slot is gone (it stopped working after a pack push in the middle of a session).
    'assets/minecraft/shaders/core/position_tex.vsh',
    'assets/minecraft/shaders/core/position_tex.fsh',
    'v1_21_1/assets/minecraft/shaders/core/position_tex.vsh',
    'v1_21_1/assets/minecraft/shaders/core/position_tex.fsh',
    # The first pack's CIT armour (2026-12-10): rules that hang an own layer texture per piece on clients with CIT
    # Resewn / OptiFine (Robb's modpack). Worn armour is the set's trim since ArmorLooks, painted over the whole
    # piece; these layers reached further than the game's own (long sleeves, full legs) and showed their old art
    # beside the trim. Every client gets the same worn look now.
    'assets/minecraft/citresewn/cit/aetherion_armor',
    'assets/minecraft/optifine/cit/aetherion_armor',
    # Old CIT rules from the first pack: clients with CIT Resewn / OptiFine (Robb's modpack) matched the name
    # "... Catch Sphere" and drew the old flat sprite over the whole-sphere model (snowball CMD 3601..3605) in the
    # hand and the bag. The models decide alone now (2026-11-29).
) + tuple('assets/minecraft/%s/cit/aetherion_items/catch_sphere_%s.properties' % (kind, tier)
          for kind in ('citresewn', 'optifine') for tier in ('common', 'rare', 'epic', 'legendary'))
# The first pack's CIT rules for three blueprint tools (the tool's name -> a flat sprite): on Robb's modpack they would
# draw the old sprite over the 3D models of 2026-12-19. The Resonance Scythe's rule names paper (its page), it stays.
DROP += tuple('assets/minecraft/%s/cit/aetherion_items/tool_%s.properties' % (kind, tool)
              for kind in ('citresewn', 'optifine') for tool in ('vein_siphon', 'bounty_hoe', 'tide_latch'))
STAMP = (2026, 1, 1, 0, 0, 0)


def main(live, out, vanilla):
    work = tempfile.mkdtemp(prefix='aepack-')
    try:
        with zipfile.ZipFile(live) as z:
            z.extractall(work)
        for rel in DROP:
            path = os.path.join(work, rel)
            if os.path.isdir(path):
                shutil.rmtree(path)
            elif os.path.exists(path):
                os.remove(path)
        for rel in COPY:
            src = os.path.join(REPO_PACK, rel)
            dst = os.path.join(work, rel)
            if os.path.isdir(src):
                shutil.rmtree(dst, ignore_errors=True)
                shutil.copytree(src, dst)
            else:
                os.makedirs(os.path.dirname(dst), exist_ok=True)
                shutil.copyfile(src, dst)
        # props that shimmered: faces of one model on one plane (round walk2, zfight.py)
        zfight.main(os.path.join(work, 'assets', 'aetherion', 'models', 'item', 'world'))
        sphere_in_hand(work)
        press_charm(work, vanilla)
        # the Pet Biscuit (PetExpTreat#biscuit: cookie, CMD 3210)
        item_override(work, vanilla, 'cookie', BISCUIT_CMD, 'minecraft:item/pet_biscuit', flat=True)
        charms_in_hand(work)
        add_font_references(work)
        add_page_glyphs(work)
        add_plate_glyphs(work)
        merge_sounds(work)
        merge_gui_overrides.main(work, vanilla)
        newer_clients.main(work)
        files = []
        for root, _, names in os.walk(work):
            for name in names:
                full = os.path.join(root, name)
                files.append(os.path.relpath(full, work).replace(os.sep, '/'))
        with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
            for rel in sorted(files):
                info = zipfile.ZipInfo(rel, STAMP)
                info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = 0o644 << 16
                with open(os.path.join(work, rel), 'rb') as f:
                    z.writestr(info, f.read())
    finally:
        shutil.rmtree(work, ignore_errors=True)
    with open(out, 'rb') as f:
        sha1 = hashlib.sha1(f.read()).hexdigest()
    print('%s  %d files  sha1 %s' % (out, len(files), sha1))


# The Catch Sphere is held as its own model since 2026-11-29 (AetherMobs BetaSphereManager sets snowball CMD
# 3601..3605 on the item). The whole-sphere models were made for the throw; in the first-person hand they filled a
# quarter of the screen. This is the transform they are held with; the left hand mirrors it.
SPHERE_HAND = {'rotation': [0, -25, 0], 'translation': [0.2, 3.7, 0.5], 'scale': [0.27, 0.27, 0.27]}
SPHERE_TIERS = ('common', 'rare', 'epic', 'legendary', 'beta')


def sphere_in_hand(work):
    """Set the first-person transform of the five whole-sphere models (they stay the live files otherwise)."""
    for tier in SPHERE_TIERS:
        path = os.path.join(work, 'assets', 'minecraft', 'models', 'item', 'aether_sphere_%s.json' % tier)
        if not os.path.exists(path):
            continue
        with open(path, encoding='utf-8') as f:
            model = json.load(f)
        display = model.setdefault('display', {})
        display['firstperson_righthand'] = dict(SPHERE_HAND)
        display.pop('firstperson_lefthand', None)
        with open(path, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(model, f, separators=(',', ':'))


# Off-hand charms (AccessoryItems: charm_* models) were held at the full size of item/generated and covered a big
# piece of the screen. Robb 2026-12-04: "die talismane, für die offhand, einfach kleiner". Both hands use these
# (the left hand mirrors the right); the inventory and the ground keep their look.
CHARM_FIRST = {'rotation': [0, -90, 25], 'translation': [1.13, 2.6, 1.13], 'scale': [0.4, 0.4, 0.4]}
CHARM_THIRD = {'rotation': [0, 0, 0], 'translation': [0, 2.2, 0.8], 'scale': [0.34, 0.34, 0.34]}


PRESS_CMD = 3203


BISCUIT_CMD = 3210


def press_charm(work, vanilla):
    """The Pocket Press (AccessoryItems#pressCharm: piston, CMD 3203) shows its own medallion."""
    item_override(work, vanilla, 'piston', PRESS_CMD, 'minecraft:item/charm_press')


def item_override(work, vanilla, base, cmd, target, flat=False):
    """Hangs the model `target` on the vanilla item `base` at one custom_model_data, keeping what is there."""
    path = os.path.join(work, 'assets', 'minecraft', 'models', 'item', base + '.json')
    if os.path.exists(path):
        with open(path, encoding='utf-8-sig') as f:
            model = json.load(f)
    else:
        try:
            model = merge_gui_overrides.vanilla_model(vanilla, base)
        except (SystemExit, KeyError):
            if not flat:
                raise
            # a flat item not in the vanilla source at hand: every one of them is this model
            model = {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'minecraft:item/' + base}}
    kept = [o for o in model.get('overrides', []) if o.get('predicate', {}).get('custom_model_data') != cmd]
    kept.append({'predicate': {'custom_model_data': cmd}, 'model': target})
    kept.sort(key=lambda o: o.get('predicate', {}).get('custom_model_data', 0))
    model['overrides'] = kept
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(model, f, separators=(',', ':'))


def charms_in_hand(work):
    """Smaller hand transforms for every charm model (models/item/charm_*.json and the Void Vacuum charm)."""
    folder = os.path.join(work, 'assets', 'minecraft', 'models', 'item')
    if not os.path.isdir(folder):
        return
    for name in sorted(os.listdir(folder)):
        if not name.endswith('.json') or not (name.startswith('charm_') or name == 'void_vacuum_charm.json'):
            continue
        path = os.path.join(folder, name)
        with open(path, encoding='utf-8-sig') as f:
            model = json.load(f)
        display = model.setdefault('display', {})
        display['firstperson_righthand'] = dict(CHARM_FIRST)
        display['thirdperson_righthand'] = dict(CHARM_THIRD)
        display.pop('firstperson_lefthand', None)
        display.pop('thirdperson_lefthand', None)
        with open(path, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(model, f, separators=(',', ':'))


def merge_sounds(work):
    """Add our own sound events (sounds.json, sounds_hub.json, sounds_mob.json, sounds_ui.json) to the pack's
    sounds.json; the other events stay as they are. sounds.json (gen_panel.py, 2026-12-13) holds the ui / combat /
    boss events, every one a recorded sound of the game (their synthesized files are dropped, see DROP). sounds_mob.json is written by hand: every mob voice is an entry of type "event"
    that names a recorded sound of the game with its own pitch and volume (never a synthesized file). sounds_ui.json (2026-12-06) holds the level-up, skill-up and NPC voice events;
    until the recorded files are in the pack they point at the vanilla sounds that played there before.
    sounds_gun.json (2026-12-11) is the Lullbreaker's voice, written the same way: recorded sounds of the game, several
    events to a shot (the plugin plays them together)."""
    ours = {}
    # sounds_lullvane.json last: a recording of ours replaces the stand-in an event had
    for name in ('sounds.json', 'sounds_hub.json', 'sounds_mob.json', 'sounds_ui.json', 'sounds_gun.json',
                 'sounds_lullvane.json'):
        src = os.path.join(REPO_PACK, 'assets', 'aetherion', name)
        if os.path.exists(src):
            with open(src, encoding='utf-8') as f:
                ours.update(json.load(f))
    if not ours:
        return
    path = os.path.join(work, 'assets', 'aetherion', 'sounds.json')
    events = {}
    if os.path.exists(path):
        with open(path, encoding='utf-8-sig') as f:
            events = json.load(f)
    events.update(ours)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(events, f, indent=2)
        f.write('\n')


def add_font_references(work):
    """Point every minecraft:default font in the pack (base and overlays) at the REFERENCES fonts.

    Rank prefixes and kit titles are legacy strings, which cannot name a font, so their characters have to resolve
    in the default font. Refuses to build when another provider there already uses a reference's code points.
    """
    for root, _, names in os.walk(work):
        if 'default.json' not in names or not root.replace(os.sep, '/').endswith('assets/minecraft/font'):
            continue
        path = os.path.join(root, 'default.json')
        with open(path, encoding='utf-8') as f:
            font = json.load(f)
        providers = font.setdefault('providers', [])
        changed = False
        for ref, (lo, hi) in REFERENCES:
            for p in providers:
                chars = ''.join(p.get('chars', [])) + ''.join(p.get('advances', {}))
                clash = sorted({hex(ord(c)) for c in chars if lo <= ord(c) <= hi})
                if clash:
                    raise SystemExit('%s: %s already uses %s' % (path, p.get('file', p.get('type')),
                                                                 ', '.join(clash[:5])))
            if not any(p.get('type') == 'reference' and p.get('id') == ref for p in providers):
                providers.append({'type': 'reference', 'id': ref})
                changed = True
        if changed:
            with open(path, 'w', encoding='utf-8', newline='\n') as f:
                json.dump(font, f, indent=2)
                f.write('\n')


def add_page_glyphs(work):
    """Make sure every Manager page glyph resolves in every minecraft:default font of the pack (base and overlays).

    Pages the live pack already maps to the same texture stay as they are; new ones are appended. Refuses to build
    when a page's character is already taken by another provider.
    """
    for root, _, names in os.walk(work):
        if 'default.json' not in names or not root.replace(os.sep, '/').endswith('assets/minecraft/font'):
            continue
        path = os.path.join(root, 'default.json')
        with open(path, encoding='utf-8') as f:
            font = json.load(f)
        providers = font.setdefault('providers', [])
        taken = {}
        for p in providers:
            for c in ''.join(p.get('chars', [])) + ''.join(p.get('advances', {})):
                taken.setdefault(c, p)
        added = 0
        for name, glyph in PAGE_TEXTURES:
            texture = 'minecraft:font/' + name
            owner = taken.get(glyph)
            if owner is None:
                providers.append({'type': 'bitmap', 'file': texture, 'ascent': 23, 'height': 256, 'chars': [glyph]})
                added += 1
            elif owner.get('file') != texture:
                raise SystemExit('%s: %s is already %s, not %s' % (path, hex(ord(glyph)), owner.get('file'), texture))
        if added:
            with open(path, 'w', encoding='utf-8', newline='\n') as f:
                json.dump(font, f, indent=2)
                f.write('\n')


def add_plate_glyphs(work):
    """Put the boss plates' providers into every minecraft:default font of the pack (base and overlays).

    The providers are the ones gen_bars.py wrote into the repo pack's default.json (file aetherion:font/bar/plate*).
    One the pack already has for the same image is replaced (the art may have changed); a new one is appended.
    The plates are placed with the bar's shift glyphs (E980.., E990..): one a font lacks is added with the repo's
    advance. Refuses to build when a plate's or a missing shift's character is taken by another provider.
    """
    with open(os.path.join(REPO_PACK, 'assets', 'minecraft', 'font', 'default.json'), encoding='utf-8') as f:
        repo = json.load(f)['providers']
    ours = [p for p in repo if p.get('type') == 'bitmap' and p.get('file', '').startswith(PLATE_OWN + 'plate')]
    need = {}
    for p in repo:
        if p.get('type') == 'space':
            need.update({c: v for c, v in p.get('advances', {}).items() if 0xE980 <= ord(c) <= 0xE99F})
    if len(need) != 18:
        raise SystemExit('the repo pack\'s default.json does not hold the bar\'s 18 shift glyphs (run gen_bars.py)')
    if sorted(p['file'] for p in ours) != sorted(PLATE_OWN + name for name in PLATE_FILES):
        raise SystemExit('the repo pack\'s default.json does not name the three plate images (run gen_bars.py)')
    fonts = 0
    for root, _, names in os.walk(work):
        if 'default.json' not in names or not root.replace(os.sep, '/').endswith('assets/minecraft/font'):
            continue
        path = os.path.join(root, 'default.json')
        with open(path, encoding='utf-8') as f:
            font = json.load(f)
        providers = font.setdefault('providers', [])
        kept = [p for p in providers if p.get('file') not in {o['file'] for o in ours}]
        taken = {}
        for p in kept:
            for c in ''.join(p.get('chars', [])) + ''.join(p.get('advances', {})):
                taken.setdefault(c, p)
        shifts = {}
        for p in kept:
            if p.get('type') == 'space':
                shifts.update(p.get('advances', {}))
        wrong = sorted(hex(ord(c)) for c, v in need.items() if c in shifts and shifts[c] != v)
        if wrong:
            raise SystemExit('%s: the shift glyphs %s have another advance than the plates are built for'
                             % (path, ', '.join(wrong[:4])))
        missing = {c: v for c, v in need.items() if c not in shifts}
        for o in ours + ([{'file': 'the bar\'s shift glyphs', 'chars': [''.join(missing)]}] if missing else []):
            clash = sorted({hex(ord(c)) for c in ''.join(o['chars']) if c in taken})
            if clash:
                raise SystemExit('%s: %s (%s) is already taken by %s'
                                 % (path, ', '.join(clash[:5]), o['file'],
                                    taken[chr(int(clash[0], 16))].get('file', taken[chr(int(clash[0], 16))].get('type'))))
        if missing:
            kept.append({'type': 'space', 'advances': missing})
        font['providers'] = kept + ours
        with open(path, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(font, f, indent=2)
            f.write('\n')
        fonts += 1
    if not fonts:
        raise SystemExit('no minecraft:default font in the pack: the boss plates have nowhere to go')


if __name__ == '__main__':
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2], sys.argv[3])
