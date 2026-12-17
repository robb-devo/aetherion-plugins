package de.aetherion.items.menu.dev;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BossSpawnAccess;
import de.aetherion.core.api.HubAccess;
import de.aetherion.core.exile.ExileVials;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.world.BorderlandsRiteService;
import de.aetherion.items.world.TestArenaService;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * DEV › Bosses: one card for every boss of the game (where it lives, its key, what it drops; spawn, key, drops and
 * travel from the card), the test arena and the dungeon floors. Keys and vials also give from Items › Keys.
 *
 * <p>Boss homes and keys follow {@code docs/BOSS_SUMMONING_HANDOFF.md}; drops follow the boss YAMLs
 * ({@code BossEngine/src/main/resources/bosses}).
 */
final class DevBossPages {

    /** Where a boss lives: a camp of the spawn menu, or a spot in a world (null parts when it has no place). */
    record Home(String camp, String world, double x, double y, double z) {
        static Home camp(String id) {
            return new Home(id, null, 0, 0, 0);
        }

        static Home at(String world, double x, double y, double z) {
            return new Home(null, world, x, y, z);
        }
    }

    /**
     * One boss card. {@code id} is its BossEngine template ({@code spawnCommand} set for bosses of other plugins);
     * {@code key} is the action that gives what summons it; {@code drops} are item ids; {@code set} a set grid id.
     */
    record Boss(String id, String name, Material icon, String server, String where, String key, String keyName,
                List<String> drops, String set, Home home, String spawnCommand) {
    }

    private static final String EXILE = "aetherion_exile";

    static final List<Boss> BOSSES = List.of(
            // mmo-r: the Borderlands altar's rite bosses, the Colosseum, Sakuragi's dojo
            new Boss("bridge_troll", "§2Bridge Troll", Material.MOSSY_COBBLESTONE, "mmo-r",
                    "Borderlands altar (grey powder)", "give:spirit:bridge_troll", "Borderlands Spirit",
                    List.of("bridged_axe", "dash_dagger", "insolvent_ledger"), null, Home.camp("borderlands"), null),
            new Boss("mcnugget", "§6McNugget", Material.COOKED_CHICKEN, "mmo-r",
                    "Borderlands altar (grey powder)", "give:spirit:mcnugget", "Borderlands Spirit",
                    List.of("parity_gauntlets", "compressed_coal", "staff_of_technical_difficulties"), null,
                    Home.camp("borderlands"), null),
            new Boss("skuldugery", "§cSkuldugery", Material.SKELETON_SKULL, "mmo-r",
                    "Borderlands altar (grey powder)", "give:spirit:skuldugery", "Borderlands Spirit",
                    List.of("skuldugery_shortbow", "cascade_shortbow", "catch_sphere_epic"), null,
                    Home.camp("borderlands"), null),
            new Boss("hollow_lurker", "§4Hollow Lurker", Material.INK_SAC, "mmo-r",
                    "Borderlands altar (grey powder)", "give:spirit:hollow_lurker", "Borderlands Spirit",
                    List.of("warped_blade", "squids_boot", "deepsong_conch", "hollow_longbow"), null,
                    Home.camp("borderlands"), null),
            new Boss("pathwarden", "§cPathwarden", Material.IRON_BARS, "mmo-r",
                    "Colosseum ring (show the Proctor)", "give:crypt-spirit:pathwarden", "Crypt Spirit",
                    List.of("gravwell_cleaver", "judgment_staff"), null, Home.camp("colosseum"), null),
            new Boss("sakuragi", "§dSakuragi Jinsai", Material.CHERRY_LEAVES, "mmo-r",
                    "His dojo (SamuraiBoss, not built yet)", null, null,
                    List.of("ashen_katana"), null, null, "samuraiboss spawn"),
            // mmo-c: the Exile's four sites and the Great Doors
            new Boss("hollow_sun", "§6The Hollow Sun", Material.WITHER_SKELETON_SKULL, "mmo-c",
                    "Caedmon's sword in the crater", "give:vial:hollow_sun", "Exile vial",
                    List.of("meteor_mace", "stormcaller_maul", "thermal_core", "spectacle_star"), "hollow_sun",
                    Home.at(EXILE, 96.5, 99, -111.5), null),
            new Boss("hanging_saint", "§dSeraphine", Material.PINK_DYE, "mmo-c",
                    "The music box in the Little Theatre", "give:vial:hanging_saint", "Exile vial",
                    List.of("seraphine_needle", "vesper_bell"), "seraphine", Home.at(EXILE, -35.5, 146, 69.5), null),
            new Boss("helios_herald", "§6The Herald", Material.GOLDEN_HELMET, "mmo-c",
                    "Star ring in the Observatory (before Helios)", "give:vial:helios", "Exile vial",
                    List.of(), null, Home.at(EXILE, -126.5, 157, -165.5), null),
            new Boss("helios_requiem", "§eHelios", Material.SUNFLOWER, "mmo-c",
                    "Star ring in the Observatory", "give:vial:helios", "Exile vial",
                    List.of("helios_solstice", "cataclysm_rod", "cyclone_rod", "spectacle_star"), "helios",
                    Home.at(EXILE, -126.5, 157, -165.5), null),
            new Boss("world_eater_unbroken", "§2The Unbroken", Material.MOSSY_STONE_BRICKS, "mmo-c",
                    "The Maw, then the Last Seed's plaza", "give:vial:world_eater", "Exile vial",
                    List.of("echo_blade", "pickaxe_core_of_the_burrower"), null, Home.at(EXILE, -127.5, 135, 86.5),
                    null),
            new Boss("world_eater", "§5Nihil", Material.SCULK, "mmo-c",
                    "The Last Seed's island, after the Unbroken", "give:vial:world_eater", "Exile vial",
                    List.of("worldbite", "world_splitter", "spectacle_star"), "worldhide",
                    Home.at(EXILE, -127.5, 135, 86.5), null),
            new Boss("dungeon_aetherion", "§5Aetherion", Material.DRAGON_HEAD, "mmo-c",
                    "Through the Great Doors (ashen_void)", "give:vial:aetherion", "Finale vial or Summons",
                    List.of("aetherblade", "aetherion_void_stick"), null, Home.at(EXILE, -1.5, 143, 0.5), null),
            // dungeons and the rest
            new Boss("dungeon_sentinel", "§7The Sentinel", Material.OBSERVER, "mmo-d",
                    "Dungeon floor 1 (the Warden's Prison)", null, null, List.of(), null, null, null),
            new Boss("dungeon_frostbound", "§bThe Frostbound", Material.PACKED_ICE, "mmo-d",
                    "Dungeon floor 2 (the Frozen Garrison)", null, null, List.of(), null, null, null),
            new Boss("dungeon_sovereign", "§6The Ashen Sovereign", Material.BLAZE_POWDER, "mmo-d",
                    "Dungeon floor 3 (the Throne of Ashes)", null, null, List.of(), null, null, null),
            new Boss("ashen_chainwarden", "§7The Chainwarden", Material.CHAIN, "mmo-d",
                    "Old Floor 3 elite (not in the Deep)", null, null, List.of(), null, null, null),
            new Boss("cinder_herald", "§6Cinder Herald", Material.BLAZE_POWDER, "mmo-d",
                    "Old Floor 3 elite (not in the Deep)", null, null, List.of(), null, null, null)
    );

    private final DevMenu menu;

    DevBossPages(DevMenu menu) {
        this.menu = menu;
    }

    // ------------------------------------------------------------------ pages

    void drawBosses(Inventory inventory, DevLook.Sheet sheet, int index) {
        List<ItemStack> cards = new ArrayList<>();
        String group = null;
        for (Boss boss : BOSSES) {
            String next = boss.server();
            if (group != null && !group.equals(next) && !"any".equals(next)) {
                while (cards.size() % DevLook.COLUMNS.length != 0) {
                    cards.add(null);
                }
            }
            group = next;
            cards.add(card(boss));
        }
        menu.drawShelf(inventory, sheet, DevMenu.Page.BOSSES, index, cards);
        inventory.setItem(DevLook.GIVE_ALL, DevItems.button(Material.TNT, "§cRemove every boss", "boss:kill-all",
                "§7Every BossEngine boss alive on this", "§7server goes. Asks first."));
    }

    private ItemStack card(Boss boss) {
        List<String> lore = new ArrayList<>();
        lore.add("§8" + boss.id() + " §8· §7" + boss.server());
        lore.add("§7Where: §f" + boss.where());
        lore.add("§7Key: §f" + (boss.keyName() == null ? "none" : boss.keyName()));
        if (!boss.drops().isEmpty() || boss.set() != null) {
            lore.add("§7Drops:");
            for (String drop : boss.drops()) {
                lore.add("§8 · §f" + dropName(drop));
            }
            if (boss.set() != null) {
                lore.add("§8 · §fits armour set");
            }
        }
        lore.add("");
        lore.add("§eClick §7fight it in the test arena");
        lore.add("§eShift-click §7spawn it where you stand");
        if (boss.key() != null) {
            lore.add("§eRight-click §7its key");
        }
        if (!boss.drops().isEmpty() || boss.set() != null) {
            lore.add("§eShift-right §7everything it drops");
        }
        if (boss.home() != null) {
            lore.add("§eQ §7travel to its home");
        }
        return DevItems.button(boss.icon(), boss.name(), "bosscard:" + boss.id(), lore.toArray(String[]::new));
    }

    private String dropName(String id) {
        ItemStack item = drop(id);
        return item == null ? id : DevIndex.plainName(item);
    }

    private ItemStack drop(String id) {
        if ("catch_sphere_epic".equals(id)) {
            return DevBridges.catchSphere("epic");
        }
        return menu.shelves.resolveItem(id);
    }

    void drawArena(Inventory inventory, DevLook.Sheet sheet, int index) {
        DevLook.line(inventory, sheet, 0, "Go to arena", DevItems.button(Material.ENDER_PEARL, "§aGo to the test arena",
                "test:goto", "§7Void world §f" + TestArenaService.WORLD_NAME + "§7, a big flat pad.",
                "§7Creates the world when it is missing."));
        DevLook.line(inventory, sheet, 1, "Leave", DevItems.button(Material.OAK_DOOR, "§eLeave the arena",
                "test:leave", "§7Back to where you entered."));
        DevLook.line(inventory, sheet, 2, "Rebuild pad", DevItems.button(Material.SMOOTH_STONE, "§bRebuild the pad",
                "test:rebuild", "§7Lays the smooth-stone platform again."));
        DevLook.line(inventory, sheet, 3, "Test mobs", DevItems.button(Material.ZOMBIE_HEAD, "§aSpawn test mobs",
                "test:spawn-dummies", "§7Eight zombies and skeletons around you."));
        DevLook.line(inventory, sheet, 5, "All bosses", DevItems.button(Material.WITHER_SKELETON_SKULL,
                "§cEvery boss", "page:BOSSES", "§7Click a boss card to fight it here."));
        DevLook.line(inventory, sheet, 6, "Prototypes", DevItems.button(Material.NETHERITE_CHESTPLATE,
                "§dPrototypes", "page:TEST_GEAR", "§7The gear built for the arena."));
        DevLook.line(inventory, sheet, 7, "Kill bosses", DevItems.button(Material.SKELETON_SKULL, "§cClear the bosses",
                "test:clear-bosses", "§7Every boss fight in the arena world."));
        DevLook.line(inventory, sheet, 8, "Clear mobs", DevItems.button(Material.BARRIER, "§cClear every mob",
                "test:clear-mobs", "§7Everything that is not a player."));
    }

    void drawDungeons(Inventory inventory, DevLook.Sheet sheet) {
        DevLook.line(inventory, sheet, 0, "Floor 1", DevItems.button(Material.DEEPSLATE_BRICKS, "§dFloor 1 §8· §ffull run",
                "dungeon:floor1", "§7The Warden's Prison: cells, chains,", "§7the Sentinel at the end."));
        DevLook.line(inventory, sheet, 1, "Floor 2", DevItems.button(Material.PACKED_ICE, "§bFloor 2 §8· §ffull run",
                "dungeon:floor2", "§7The frozen garrison; clear it, then", "§7the Frostbound."));
        DevLook.line(inventory, sheet, 2, "Floor 3", DevItems.button(Material.END_STONE_BRICKS, "§5Floor 3 §8· §ffull run",
                "dungeon:floor3", "§7The Throne of Ashes: the burnt court,", "§7the Cinder Herald, then the Sovereign."));
        DevLook.line(inventory, sheet, 5, "Boss 1", DevItems.button(Material.OBSERVER, "§dFloor 1 §8· §fboss only",
                "dungeon:floor1-boss", "§7Straight into the boss room."));
        DevLook.line(inventory, sheet, 6, "Boss 2", DevItems.button(Material.BLUE_ICE, "§bFloor 2 §8· §fboss only",
                "dungeon:floor2-boss", "§7Straight into the boss room."));
        DevLook.line(inventory, sheet, 7, "Boss 3", DevItems.button(Material.DRAGON_HEAD, "§5Floor 3 §8· §fboss only",
                "dungeon:floor3-boss", "§7Straight into the boss room."));
        DevLook.line(inventory, sheet, 4, "How it works", DevItems.button(Material.KNOWLEDGE_BOOK, "§7A real instance",
                "noop", "§7A party leader takes the party along;", "§7at most four, more players scale the mobs.",
                "§8Dungeons run on mmo-d."));
    }

    // ------------------------------------------------------------------ clicks

    boolean handle(Player player, String action, ClickType click) {
        if (action.startsWith("bosscard:")) {
            card(player, action.substring("bosscard:".length()), click);
            return true;
        }
        if (action.equals("boss:kill-all")) {
            killAll(player);
            return true;
        }
        if (action.startsWith("boss:")) {
            String id = action.substring("boss:".length());
            for (boolean anchors : new boolean[]{false, true}) {
                for (DevBridges.NamedItem entry : DevBridges.bossItems(anchors)) {
                    if (entry.id().equalsIgnoreCase(id)) {
                        menu.give(player, entry.icon().clone());
                        return true;
                    }
                }
            }
            DevSay.tell(player, "§cBossEngine does not know " + id + " here.");
            return true;
        }
        if (action.startsWith("give:") && giveKey(player, action.substring("give:".length()))) {
            return true;
        }
        if (action.startsWith("test:")) {
            arena(player, action.substring("test:".length()));
            return true;
        }
        if (action.startsWith("dungeon:")) {
            String spec = action.substring("dungeon:".length());
            boolean bossOnly = spec.endsWith("-boss");
            int floor = spec.startsWith("floor3") ? 3 : spec.startsWith("floor2") ? 2 : 1;
            player.closeInventory();
            if (!DevBridges.startDungeon(player, bossOnly, floor)) {
                DevSay.tell(player, "§cDungeons run on mmo-d: hop there under World › Teleports.");
            }
            return true;
        }
        return false;
    }

    private void card(Player player, String id, ClickType click) {
        Boss boss = null;
        for (Boss candidate : BOSSES) {
            if (candidate.id().equals(id)) {
                boss = candidate;
            }
        }
        if (boss == null) {
            DevSay.tell(player, "§cUnknown boss.");
            return;
        }
        if (click == ClickType.DROP || click == ClickType.CONTROL_DROP) {
            travel(player, boss);
        } else if (click == ClickType.SHIFT_RIGHT) {
            giveDrops(player, boss);
        } else if (click.isRightClick()) {
            if (boss.key() == null) {
                DevSay.tell(player, "§7" + boss.name() + " §7needs no key.");
            } else {
                giveKey(player, boss.key().substring("give:".length()));
            }
        } else if (click.isShiftClick()) {
            spawnHere(player, boss);
        } else {
            spawnInArena(player, boss);
        }
    }

    private void spawnInArena(Player player, Boss boss) {
        if (boss.spawnCommand() != null) {
            spawnHere(player, boss);
            return;
        }
        TestArenaService arena = AetherionItems.getInstance() == null ? null : AetherionItems.getInstance().testArena();
        player.closeInventory();
        if (arena == null || !arena.spawnBoss(player, boss.id())) {
            DevSay.tell(player, "§cThe test arena could not take " + boss.name() + "§c.");
        }
    }

    private void spawnHere(Player player, Boss boss) {
        player.closeInventory();
        if (boss.spawnCommand() != null) {
            if (!player.performCommand(boss.spawnCommand())) {
                DevSay.tell(player, "§c" + boss.name() + " §clives in another plugin that is not here.");
            }
            return;
        }
        BossSpawnAccess bosses = AetherServices.bosses();
        if (bosses == null) {
            DevSay.tell(player, "§cBossEngine is not on this server.");
            return;
        }
        if (!bosses.spawn(boss.id(), player.getLocation(), player)) {
            DevSay.tell(player, "§c" + boss.name() + " §cdid not spawn here §8(limit, or the boss keeps its own world)§c.");
            return;
        }
        DevSay.tell(player, boss.name() + " §7is here.");
    }

    private void giveDrops(Player player, Boss boss) {
        List<ItemStack> items = new ArrayList<>();
        for (String id : boss.drops()) {
            ItemStack item = drop(id);
            if (item != null) {
                items.add(item);
            }
        }
        if (boss.set() != null) {
            for (DevShelves.SetColumn column : menu.shelves.columns(DevMenu.Page.SETS)) {
                if (column.setId().equals(boss.set())) {
                    items.addAll(java.util.Arrays.asList(column.armour()));
                }
            }
        }
        menu.giveAll(player, items, boss.name());
    }

    private void travel(Player player, Boss boss) {
        Home home = boss.home();
        if (home == null) {
            DevSay.tell(player, "§7" + boss.name() + " §7has no home to travel to.");
            return;
        }
        Location target = null;
        if (home.camp() != null) {
            HubAccess hub = AetherServices.hub();
            target = hub == null ? null : hub.location(home.camp());
        } else {
            World world = Bukkit.getWorld(home.world());
            target = world == null ? null : new Location(world, home.x(), home.y(), home.z());
        }
        if (target == null) {
            DevSay.tell(player, "§e" + boss.name() + " §elives on §f" + boss.server()
                    + "§e: hop there under World › Teleports.");
            return;
        }
        player.closeInventory();
        player.teleport(target);
        player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1.2f);
    }

    private void killAll(Player player) {
        BossSpawnAccess bosses = AetherServices.bosses();
        if (bosses == null) {
            DevSay.tell(player, "§cBossEngine is not on this server.");
            return;
        }
        for (World world : Bukkit.getWorlds()) {
            bosses.despawnInWorld(world);
        }
        DevSay.tell(player, "§aEvery boss on this server is gone.");
    }

    /** Keys and vials: {@code spirit-all}, {@code spirit:<boss>}, {@code crypt-spirit...}, {@code vial:}, {@code echo:}. */
    private boolean giveKey(Player player, String spec) {
        if (spec.equals("spirit-all")) {
            List<ItemStack> items = new ArrayList<>();
            BorderlandsRiteService.T1.forEach(boss -> items.add(BorderlandsRiteService.createSpirit(boss)));
            menu.giveAll(player, items, "§cBorderlands spirits");
            return true;
        }
        if (spec.equals("crypt-spirit-all")) {
            List<ItemStack> items = new ArrayList<>();
            BorderlandsRiteService.T2.forEach(boss -> items.add(BorderlandsRiteService.createCryptSpirit(boss)));
            menu.giveAll(player, items, "§6Crypt spirits");
            return true;
        }
        if (spec.startsWith("crypt-spirit:")) {
            giveOrSay(player, BorderlandsRiteService.createCryptSpirit(spec.substring("crypt-spirit:".length())),
                    "§cUnknown Crypt spirit.");
            return true;
        }
        if (spec.startsWith("spirit:")) {
            giveOrSay(player, BorderlandsRiteService.createSpirit(spec.substring("spirit:".length())),
                    "§cUnknown spirit.");
            return true;
        }
        if (spec.startsWith("vial:")) {
            ExileVials.Vial vial = ExileVials.byBoss(spec.substring("vial:".length()));
            giveOrSay(player, vial == null ? null : ExileVials.create(vial, 1, false), "§cUnknown Exile vial.");
            return true;
        }
        if (spec.startsWith("echo:")) {
            ExileVials.Vial vial = ExileVials.byBoss(spec.substring("echo:".length()));
            giveOrSay(player, vial == null ? null : ExileVials.createEcho(vial, 1, false), "§cUnknown echo.");
            return true;
        }
        return false;
    }

    private void giveOrSay(Player player, ItemStack item, String missing) {
        if (item == null) {
            DevSay.tell(player, missing);
            return;
        }
        menu.give(player, item);
    }

    private void arena(Player player, String what) {
        TestArenaService arena = AetherionItems.getInstance() == null ? null : AetherionItems.getInstance().testArena();
        if (arena == null) {
            DevSay.tell(player, "§cThe test arena is not loaded.");
            return;
        }
        switch (what) {
            case "goto" -> {
                player.closeInventory();
                if (!arena.enter(player)) {
                    DevSay.tell(player, "§cCould not open the test arena.");
                }
            }
            case "leave" -> {
                player.closeInventory();
                if (!arena.leave(player)) {
                    DevSay.tell(player, "§cYou are not in the test arena.");
                }
            }
            case "rebuild" -> {
                arena.rebuildPlatform(player);
                DevSay.tell(player, "§aThe pad is laid again.");
            }
            case "clear-bosses" -> DevSay.tell(player, "§aRemoved §f" + arena.clearBosses(player) + " §7boss fights.");
            case "clear-mobs" -> DevSay.tell(player, "§aRemoved §f" + arena.clearMobs(player) + " §7mobs.");
            case "spawn-dummies" -> DevSay.tell(player, "§aSpawned §f" + arena.spawnDummyMobs(player, 8) + " §7test mobs.");
            default -> DevSay.tell(player, "§cUnknown arena button.");
        }
    }
}
