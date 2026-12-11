package de.aetherion.items.menu.dev;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.HubAccess;
import de.aetherion.core.network.ServerNames;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.menu.dev.DevMenu.Page;
import de.aetherion.items.world.AnimalZoneService;
import de.aetherion.items.world.AreaService;
import de.aetherion.items.world.AreaType;
import de.aetherion.items.world.BuildingBannerKind;
import de.aetherion.items.world.BuildingBannerService;
import de.aetherion.items.world.CryptHologramService;
import de.aetherion.items.world.MobZoneService;
import de.aetherion.items.world.NpcRemoverListener;
import de.aetherion.items.world.PetHabitatKind;
import de.aetherion.items.world.PetHabitatZoneService;
import de.aetherion.items.world.WorldMapService;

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
import java.util.function.Supplier;

/**
 * DEV › World: teleports (servers, camps, the Exile's sites), Morningbell, Lullveins, the isles' weather and the
 * world builder's shelves (NPCs, spawns, areas, pet habitats, props, boss lairs). The Mining, Farm and Fishing Isle
 * pages live in their own classes.
 */
final class DevWorldPages {

    /** Exile sites on mmo-c's {@code aetherion_exile} (docs/BOSS_SUMMONING_HANDOFF.md). */
    private record Site(String id, String name, Material icon, double x, double y, double z) {
    }

    private static final List<Site> EXILE_SITES = List.of(
            new Site("crater", "§6Caedmon's sword (crater)", Material.NETHERITE_SWORD, 96.5, 99, -111.5),
            new Site("theatre", "§dThe music box (Little Theatre)", Material.JUKEBOX, -35.5, 146, 69.5),
            new Site("observatory", "§eThe star ring (Observatory)", Material.SPYGLASS, -126.5, 157, -165.5),
            new Site("maw", "§2The Maw (Root-Ground)", Material.SCULK, -127.5, 135, 86.5),
            new Site("doors", "§5The Great Doors", Material.CRYING_OBSIDIAN, -1.5, 143, 0.5));

    /** Server hops: {@code /aetransfer go}, the character backends only. */
    private record Hop(String server, String name, Material icon, String what) {
    }

    private static final List<Hop> HOPS = List.of(
            new Hop(ServerNames.MAIN, "§aMain world", Material.GRASS_BLOCK, "Capital, Borderlands, Colosseum, isles"),
            new Hop(ServerNames.EXILE, "§6Exile", Material.CRYING_OBSIDIAN, "The Exile island, its bosses, Aetherion"),
            new Hop(ServerNames.DUNGEON, "§5Dungeons", Material.DEEPSLATE_BRICKS, "Dungeon floors 1 to 3"),
            new Hop(ServerNames.ISLANDS, "§bIslands", Material.OAK_SAPLING, "Private islands"),
            new Hop(ServerNames.MINES, "§7Mines", Material.IRON_PICKAXE, "The mines server"),
            new Hop(ServerNames.TUTORIAL, "§eMorningbell", Material.BELL, "The tutorial island"));

    private final DevMenu menu;
    private final AnimalZoneService animalZones;
    private final MobZoneService mobZones;
    private final PetHabitatZoneService petHabitats;
    private final AreaService areas;
    private final WorldMapService worldMaps;
    private final CryptHologramService cryptHolograms;
    private final BuildingBannerService buildingBanners;

    DevWorldPages(DevMenu menu, AnimalZoneService animalZones, MobZoneService mobZones,
                  PetHabitatZoneService petHabitats, AreaService areas, WorldMapService worldMaps,
                  CryptHologramService cryptHolograms, BuildingBannerService buildingBanners) {
        this.menu = menu;
        this.animalZones = animalZones;
        this.mobZones = mobZones;
        this.petHabitats = petHabitats;
        this.areas = areas;
        this.worldMaps = worldMaps;
        this.cryptHolograms = cryptHolograms;
        this.buildingBanners = buildingBanners;
    }

    // ------------------------------------------------------------------ teleports

    void drawTeleports(Inventory inventory, DevLook.Sheet sheet, Player player) {
        List<ItemStack> tiles = new ArrayList<>();
        String here = here();
        for (Hop hop : HOPS) {
            boolean current = hop.server().equals(here);
            ItemStack tile = DevItems.button(hop.icon(), hop.name() + " §8· §7" + hop.server(),
                    current ? "noop" : "cmd:aetransfer go " + hop.server(),
                    "§7" + hop.what(), "", current ? "§aYou are here." : "§eClick §7to hop there.");
            tiles.add(current ? DevItems.glow(tile) : tile);
        }
        pad(tiles);
        HubAccess hub = AetherServices.hub();
        if (hub != null) {
            for (DevBridges.NamedItem camp : DevBridges.spawnMarkers()) {
                if (hub.location(camp.id()) != null) {
                    tiles.add(DevItems.button(Material.LODESTONE, camp.name(), "tp:camp:" + camp.id(),
                            "§7A camp of the spawn menu on this server.", "§eClick §7to go."));
                }
            }
            pad(tiles);
        }
        World exile = Bukkit.getWorld("aetherion_exile");
        for (Site site : EXILE_SITES) {
            tiles.add(DevItems.button(site.icon(), site.name(), "tp:exile:" + site.id(),
                    exile == null ? "§7On mmo-c: hop to the Exile first." : "§eClick §7to go.",
                    String.format("§8%.1f %.1f %.1f", site.x(), site.y(), site.z())));
        }
        menu.drawShelf(inventory, sheet, Page.TELEPORTS, 0, tiles);
    }

    private static String here() {
        try {
            AetherionCore core = AetherionCore.get();
            return core == null || core.router() == null ? "" : core.router().here();
        } catch (RuntimeException | LinkageError error) {
            return "";
        }
    }

    private void teleport(Player player, String spec) {
        Location target = null;
        if (spec.startsWith("camp:")) {
            HubAccess hub = AetherServices.hub();
            target = hub == null ? null : hub.location(spec.substring("camp:".length()));
        } else if (spec.startsWith("exile:")) {
            World exile = Bukkit.getWorld("aetherion_exile");
            String id = spec.substring("exile:".length());
            for (Site site : EXILE_SITES) {
                if (site.id().equals(id) && exile != null) {
                    target = new Location(exile, site.x(), site.y(), site.z());
                }
            }
            if (exile == null) {
                DevSay.tell(player, "§eThe Exile is on mmo-c: hop there first.");
                return;
            }
        }
        if (target == null) {
            DevSay.tell(player, "§cThat place is not on this server.");
            return;
        }
        player.closeInventory();
        player.teleport(target);
        player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1.2f);
    }

    // ------------------------------------------------------------------ Morningbell · Lullveins · weather

    void drawMorningbell(Inventory inventory, DevLook.Sheet sheet, Player player) {
        DevLook.line(inventory, sheet, 0, "Status", DevItems.button(Material.BELL, "§eWhere am I in Morningbell",
                "cmd:morningbell status", "§7Your step and the island's state."));
        DevLook.line(inventory, sheet, 1, "Next step", DevItems.button(Material.ARROW, "§aNext step",
                "cmd:morningbell next", "§7Moves your lesson one step on."));
        DevLook.line(inventory, sheet, 2, "Skip talk", DevItems.button(Material.FEATHER, "§aSkip to Wim",
                "cmd:morningbell skip", "§7Jumps the opening talk."));
        DevLook.line(inventory, sheet, 3, "To the boss", DevItems.button(Material.IRON_SWORD, "§cStraight to the boss",
                "cmd:morningbell boss", "§7Your lesson at the boss fight."));
        DevLook.line(inventory, sheet, 4, "Start over", DevItems.button(Material.CLOCK, "§eLesson from the start",
                "cmd:morningbell reset", "§7Your lesson back to the arrival.", "§8Keeps your character: the full",
                "§8restart is under Server › Danger."));
        DevLook.line(inventory, sheet, 5, "Done", DevItems.glow(DevItems.button(Material.WRITTEN_BOOK,
                "§aMorningbell done", "quests:tutorial-done", "§7Your Morningbell counts as finished and",
                "§7the Journal's pages open, on any server.")));
        DevLook.line(inventory, sheet, 6, "Walk freely", DevItems.button(Material.LEATHER_BOOTS, "§bWalk as a visitor",
                "cmd:morningbell free", "§7The island without a lesson."));
        DevLook.line(inventory, sheet, 7, "Visit ticket", DevItems.button(Material.PAPER, "§bA visitor's ticket",
                "cmd:morningbell visit", "§7Sends you over as a visitor."));
        DevLook.line(inventory, sheet, 8, "Ferry", DevItems.button(Material.OAK_BOAT, "§bThe ferry",
                "cmd:morningbell ferry", "§7The ferry ride off the island."));
        DevLook.line(inventory, sheet, 9, "Spots", DevItems.button(Material.MAP, "§7The island's spots",
                "cmd:morningbell marks", "§7Names for §f/morningbell tp <spot>§7."));
    }

    void drawLullveins(Inventory inventory, DevLook.Sheet sheet) {
        List<ItemStack> tiles = new ArrayList<>();
        tiles.add(lull(Material.SPYGLASS, "§eStatus", "status", "Open or closed, who is inside."));
        tiles.add(lull(Material.LIME_DYE, "§aOpen for players", "open", "Everyone may go down."));
        tiles.add(lull(Material.RED_DYE, "§cAdmins only", "close", "Only admins go down."));
        tiles.add(lull(Material.CLOCK, "§eToday's vein and hunt", "daily", "The daily vein and the hunt."));
        tiles.add(lull(Material.REDSTONE_ORE, "§6Paint today's veins", "refill", "The ore layer anew, now."));
        tiles.add(lull(Material.HEART_OF_THE_SEA, "§bRespawn the heart", "respawn", "Heart, NPCs and props again."));
        tiles.add(DevItems.button(Material.TNT, "§cReset my run", "lull:reset", "§7Your Lullveins run from zero.",
                "§8Asks first."));
        String[][] stops = {{"heaven", "§fHeaven", "QUARTZ_BLOCK"}, {"hell", "§cHell", "NETHERRACK"},
                {"city", "§eThe city", "LANTERN"}, {"stollen", "§7Stollen", "RAIL"}, {"hallen", "§7Hallen", "DEEPSLATE"},
                {"tiefe", "§8Tiefe", "SCULK"}};
        for (String[] stop : stops) {
            tiles.add(DevItems.button(Material.valueOf(stop[2]), stop[1], "cmd:lullveins admin tp " + stop[0],
                    "§eClick §7to go."));
        }
        pad(tiles);
        tiles.add(lull(Material.IRON_PICKAXE, "§bA Lull Drill", "drill", "Drill I into your bag."));
        tiles.add(lull(Material.AMETHYST_SHARD, "§dSplinters", "splinters 64", "64 splinters."));
        for (String module : new String[]{"glutkern", "himmelslinse", "kompressor", "funkenfaenger"}) {
            tiles.add(lull(Material.COMPARATOR, "§6Module §8· §f" + module, "module " + module, "One drill module."));
        }
        tiles.add(lull(Material.BEACON, "§dEvery pillar sings", "fill", "All six pillars full: talk to Ysolde."));
        tiles.add(lull(Material.WRITABLE_BOOK, "§eKalle's intro again", "intro", "Stand in Lullveins for this."));
        tiles.add(lull(Material.CHEST, "§eMy finds", "finds", "Heaven and Hell finds so far."));
        tiles.add(lull(Material.BARREL, "§eReset my finds", "finds reset", "Your finds from zero."));
        menu.drawShelf(inventory, sheet, Page.LULLVEINS, 0, tiles);
    }

    private static ItemStack lull(Material icon, String name, String args, String line) {
        return DevItems.button(icon, name, "cmd:lullveins admin " + args, "§7" + line,
                "§8/lullveins admin " + args);
    }

    void drawWeather(Inventory inventory, DevLook.Sheet sheet, Player player) {
        String[][] kinds = {{"CLEAR", "Clear", "SUNFLOWER", "Sun, no fog."}, {"FOG", "Fog", "GRAY_DYE", "Fog."},
                {"RAIN", "Rain", "WATER_BUCKET", "Rain."}, {"DRIZZLE", "Drizzle", "POTION", "Light rain."},
                {"SNOW", "Snow", "SNOWBALL", "Snow."}, {"WINDY", "Windy", "FEATHER", "Clear sky, wind."}};
        for (int i = 0; i < kinds.length; i++) {
            String[] kind = kinds[i];
            DevLook.line(inventory, sheet, i, kind[1], DevItems.button(Material.valueOf(kind[2]), "§b" + kind[1],
                    "isle-weather:" + kind[0], "§7" + kind[3], "§eClick §7for about 75 s, for you only."));
        }
        DevLook.line(inventory, sheet, 6, "Normal", DevItems.button(Material.BARRIER, "§cBack to normal",
                "isle-weather:clear-override", "§7Ends the forced weather now."));
        DevLook.line(inventory, sheet, 9, "Now", DevItems.button(Material.COMPASS, "§7Weather now", "noop",
                DevBridges.isleWeatherStatus(player), "§8The forage isle's weather."));
    }

    // ------------------------------------------------------------------ builder shelves

    /** The world builder's shelves, or null for every other page. */
    List<ItemStack> shelf(Page page) {
        return switch (page) {
            case NPCS_STARTER -> npcs(DevBridges.NpcBucket.STARTER);
            case NPCS_BOSSES -> npcs(DevBridges.NpcBucket.BOSS);
            case NPCS_WORLD -> npcs(DevBridges.NpcBucket.WORLD);
            case NPCS_SERVICES -> services();
            case SPAWN_MARKERS -> spawnAnchors();
            case AREAS -> areas();
            case PET_HABITATS -> habitats();
            case AMBIENT -> props();
            case BOSS_ANCHORS -> {
                List<ItemStack> items = new ArrayList<>();
                DevBridges.bossItems(true).forEach(entry -> items.add(DevItems.tag(entry.icon().clone(), "boss:" + entry.id())));
                yield items;
            }
            default -> null;
        };
    }

    private static List<ItemStack> npcs(DevBridges.NpcBucket bucket) {
        List<ItemStack> items = new ArrayList<>();
        for (DevBridges.NamedItem entry : DevBridges.npcs(bucket)) {
            items.add(DevItems.tag(DevItems.named(entry.icon().clone(), entry.name()), "npc:" + entry.id()));
        }
        return items;
    }

    private static List<ItemStack> services() {
        List<ItemStack> items = new ArrayList<>();
        items.add(DevItems.button(Material.BONE, "§cNPC Remover", "give:npcremover",
                "§7Right-click a quest NPC, trader,", "§7bazaar or auction house to remove it."));
        items.add(DevItems.button(Material.ENDER_CHEST, "§6Merchant sample chest", "give:merchant-chest",
                "§7Beside the merchant: one random", "§7booster per player during Open Up."));
        items.add(DevItems.button(Material.CHEST, "§bRare chest", "give:explore-chest:rare",
                "§7Exploration crate, 12 h per player.", "§7Coins, compressed mats, T1 gear."));
        items.add(DevItems.button(Material.TRAPPED_CHEST, "§5Epic chest", "give:explore-chest:epic",
                "§7Exploration crate, 12 h per player.", "§7Compacted mats, T2 to T3 gear."));
        items.add(DevItems.button(Material.ENDER_CHEST, "§6Legendary chest", "give:explore-chest:legendary",
                "§7Exploration crate, 12 h per player.", "§7T4 gear, Upgrade Stone II."));
        items.add(DevItems.button(Material.PURPLE_SHULKER_BOX, "§dMythic chest", "give:explore-chest:mythic",
                "§7Exploration crate, 12 h per player.", "§7T5 gear, uniques, many coins."));
        pad(items);
        items.addAll(npcs(DevBridges.NpcBucket.SERVICE));
        return items;
    }

    private static List<ItemStack> spawnAnchors() {
        List<ItemStack> items = new ArrayList<>();
        List<DevBridges.NamedItem> markers = DevBridges.spawnMarkers();
        if (markers.isEmpty()) {
            return items;
        }
        items.add(DevItems.button(Material.CHEST, "§aEvery spawn anchor", "give:homestead-all",
                "§7One lodestone per camp. Place them,", "§7sneak-click to keep the item."));
        pad(items);
        for (DevBridges.NamedItem entry : markers) {
            items.add(DevItems.tag(DevItems.named(entry.icon().clone(), entry.name()), "give:homestead:" + entry.id()));
        }
        return items;
    }

    private List<ItemStack> areas() {
        List<ItemStack> items = new ArrayList<>();
        items.add(DevItems.button(Material.HAY_BLOCK, "§aAnimal anchor", "give:animal", "§7Animals around it."));
        items.add(DevItems.button(Material.ROTTEN_FLESH, "§cMob anchor", "give:mob", "§7Hostiles, the same radius."));
        items.add(DevItems.button(Material.COARSE_DIRT, "§6Borderlands marker", "give:borderlands",
                "§7Combat waste and its TAB name.", "§eLeft-click §7cycles the radius."));
        items.add(DevItems.button(Material.MOSS_BLOCK, "§2Eldervale mobs", "give:eldervale-mobs",
                "§7The isles' night mobs, radius " + MobZoneService.ELDERVALE_DEFAULT_RADIUS + "."));
        items.add(DevItems.button(Material.FILLED_MAP, "§6World map", "give:worldmap",
                "§7A large biome map of about 1000 blocks", "§7round spawn. §eClick a block §7to hang it,",
                "§esneak-click §7removes it."));
        items.add(DevItems.button(Material.AMETHYST_SHARD, "§5Crypt hologram", "give:crypt-holo",
                "§7The floating Crypt warning.", "§eRight-click §7a block to place it."));
        pad(items);
        for (BuildingBannerKind kind : BuildingBannerKind.values()) {
            items.add(DevItems.button(kind.icon(), kind.displayName(), "give:banner:" + kind.id(),
                    "§7Image banner, 1 high and 7 wide.", "§7" + kind.title(),
                    "§eRight-click §7a wall to place it."));
        }
        pad(items);
        for (AreaType type : AreaType.values()) {
            items.add(DevItems.button(type.icon(), "§e" + type.display(), "give:area:" + type.id(),
                    "§7Marks about " + type.defaultRadius() + " blocks round the click", "§7as §f" + type.display() + "§7.",
                    "§eSneak-click §7removes nearby."));
        }
        return items;
    }

    private static List<ItemStack> habitats() {
        List<ItemStack> items = new ArrayList<>();
        for (PetHabitatKind kind : PetHabitatKind.values()) {
            items.add(DevItems.button(kind.icon(), kind.coloredName() + " §8stick", "give:pet-habitat:" + kind.id(),
                    "§7Paints §f" + kind.display() + " §7for wild pets.",
                    "§7Radius §f" + PetHabitatZoneService.DEFAULT_RADIUS + "§7; §eleft-click §7cycles 30/50/80/120.",
                    "§eSneak-click §7removes nearby.", "§8Farm, village and shore stay automatic."));
        }
        return items;
    }

    private static List<ItemStack> props() {
        List<ItemStack> items = new ArrayList<>();
        items.add(tool(DevBridges::scarecrowTool, Material.CARVED_PUMPKIN, "§6Scarecrow", "farmtool:scarecrow"));
        items.add(tool(DevBridges::hayWagonTool, Material.HAY_BLOCK, "§6Hay wagon", "farmtool:haywagon"));
        var ambient = AetherionItems.getInstance() == null ? null : AetherionItems.getInstance().ambientProps();
        if (ambient != null) {
            for (de.aetherion.items.dev.prop.AmbientProp prop : ambient.all()) {
                items.add(DevItems.tag(prop.create().clone(), "ambient:" + prop.id()));
            }
        }
        return items;
    }

    private static ItemStack tool(Supplier<ItemStack> factory, Material fallback, String name, String action) {
        ItemStack made = null;
        try {
            made = factory.get();
        } catch (RuntimeException | LinkageError ignored) {
            // plugin offline
        }
        return made != null ? DevItems.tag(DevItems.named(made.clone(), name), action)
                : DevItems.stub(fallback, name, action, "§cIts plugin is not on this server.");
    }

    // ------------------------------------------------------------------ clicks

    boolean handle(Player player, String action, ClickType click) {
        if (action.startsWith("tp:")) {
            teleport(player, action.substring("tp:".length()));
            return true;
        }
        if (action.startsWith("npc:")) {
            String id = action.substring("npc:".length());
            for (DevBridges.NamedItem entry : DevBridges.npcs()) {
                if (entry.id().equalsIgnoreCase(id)) {
                    menu.give(player, entry.icon().clone());
                    return true;
                }
            }
            DevSay.tell(player, "§cNo NPC " + id + " on this server.");
            return true;
        }
        if (action.startsWith("ambient:")) {
            var items = AetherionItems.getInstance();
            ItemStack tool = items == null || items.ambientProps() == null ? null
                    : items.ambientProps().tool(action.substring("ambient:".length()));
            giveOr(player, tool, "§cUnknown prop.");
            return true;
        }
        if (action.startsWith("isle-weather:")) {
            weather(player, action.substring("isle-weather:".length()));
            return true;
        }
        if (action.startsWith("farmtool:")) {
            farmTool(player, action.substring("farmtool:".length()));
            return true;
        }
        if (action.startsWith("give:")) {
            return giveTool(player, action.substring("give:".length()));
        }
        switch (action) {
            case "lull:reset" -> {
                player.closeInventory();
                if (!player.performCommand("lullveins admin reset")) {
                    DevSay.tell(player, "§cLullveins is not on this server.");
                }
                return true;
            }
            case "open:blueprint-forge" -> {
                var plugin = AetherionItems.getInstance();
                if (plugin == null || plugin.getItemManager() == null) {
                    DevSay.tell(player, "§cThe item manager is not loaded.");
                } else {
                    de.aetherion.items.blueprint.BlueprintForgeGUI.open(player, plugin.getItemManager());
                }
                return true;
            }
            case "spawn:ore-troll" -> {
                var plugin = AetherionItems.getInstance();
                if (plugin == null || plugin.getOreTrollListener() == null) {
                    DevSay.tell(player, "§cThe Ore Troll is not ready here.");
                    return true;
                }
                player.closeInventory();
                plugin.getOreTrollListener().spawn(player.getLocation(), player);
                return true;
            }
            case "spawn:kobold" -> {
                var plugin = AetherionItems.getInstance();
                if (plugin == null || plugin.getKoboldListener() == null) {
                    DevSay.tell(player, "§cThe Kobold is not ready here.");
                    return true;
                }
                player.closeInventory();
                // two blocks ahead, so that it has room to climb out and run
                Location ahead = player.getLocation().add(player.getLocation().getDirection().setY(0).normalize()
                        .multiply(2.0));
                plugin.getKoboldListener().spawn(ahead, player, Material.IRON_ORE);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void weather(Player player, String kind) {
        if (kind.equalsIgnoreCase("clear-override")) {
            DevSay.tell(player, DevBridges.isleWeatherClear(player)
                    ? "§aIsle weather back to normal." : "§cAetherionForaging is not on this server.");
        } else if (DevBridges.isleWeatherForce(player, kind, 75)) {
            DevSay.tell(player, "§aForced §f" + kind.toLowerCase(java.util.Locale.ROOT) + " §7for about 75 s, for you only.");
            player.playSound(player.getLocation(), Sound.WEATHER_RAIN, 0.4f, 1.4f);
        } else {
            DevSay.tell(player, "§cCould not force " + kind.toLowerCase(java.util.Locale.ROOT)
                    + ". §7Stand on the forage isle.");
            return;
        }
        menu.refresh(player);
    }

    private void farmTool(Player player, String what) {
        switch (what) {
            case "scarecrow" -> giveOr(player, DevBridges.scarecrowTool(), "§cAetherionFarming is not here.");
            case "haywagon" -> giveOr(player, DevBridges.hayWagonTool(), "§cAetherionFarming is not here.");
            default -> DevSay.tell(player, "§cUnknown farm tool.");
        }
    }

    /** {@code give:<tool>} for the builder's tools; false when the spec is not one of them. */
    private boolean giveTool(Player player, String spec) {
        switch (spec) {
            case "animal" -> menu.give(player, animalZones.createAnchor());
            case "mob" -> menu.give(player, mobZones.createAnchor());
            case "borderlands" -> menu.give(player, mobZones.createBorderlandsAnchor());
            case "eldervale-mobs" -> menu.give(player, mobZones.createEldervaleAnchor());
            case "worldmap" -> giveOr(player, worldMaps == null ? null : worldMaps.createTool(), "§cThe world map is not loaded.");
            case "crypt-holo" -> giveOr(player, cryptHolograms == null ? null : cryptHolograms.createTool(),
                    "§cThe crypt hologram is not loaded.");
            case "npcremover" -> menu.give(player, NpcRemoverListener.create());
            case "merchant-chest" -> giveOr(player, DevBridges.merchantChest(), "§cAetherionQuests is not here.");
            case "homestead-all" -> {
                List<ItemStack> anchors = new ArrayList<>();
                for (DevBridges.NamedItem entry : DevBridges.spawnMarkers()) {
                    ItemStack anchor = DevBridges.spawnAnchor(entry.id());
                    if (anchor != null) {
                        anchors.add(anchor);
                    }
                }
                if (anchors.isEmpty()) {
                    DevSay.tell(player, "§cAetherionHub is not on this server.");
                } else {
                    menu.giveAll(player, anchors, "§aSpawn anchors");
                }
            }
            default -> {
                if (spec.startsWith("homestead:")) {
                    giveOr(player, DevBridges.spawnAnchor(spec.substring("homestead:".length())),
                            "§cAetherionHub is not on this server.");
                } else if (spec.startsWith("explore-chest:")) {
                    giveOr(player, DevBridges.exploreChest(spec.substring("explore-chest:".length())),
                            "§cAetherionQuests is not here.");
                } else if (spec.startsWith("pet-habitat:")) {
                    PetHabitatKind kind = PetHabitatKind.fromId(spec.substring("pet-habitat:".length()));
                    giveOr(player, kind == null || petHabitats == null ? null : petHabitats.createAnchor(kind),
                            "§cUnknown pet habitat.");
                } else if (spec.startsWith("area:")) {
                    AreaType type = AreaType.fromId(spec.substring("area:".length()));
                    giveOr(player, type == null || areas == null ? null : areas.createTool(type), "§cUnknown area.");
                } else if (spec.startsWith("banner:")) {
                    BuildingBannerKind kind = BuildingBannerKind.fromId(spec.substring("banner:".length()));
                    giveOr(player, kind == null || buildingBanners == null ? null : buildingBanners.createTool(kind),
                            "§cUnknown banner.");
                } else {
                    return false;
                }
            }
        }
        return true;
    }

    private void giveOr(Player player, ItemStack item, String missing) {
        if (item == null) {
            DevSay.tell(player, missing);
        } else {
            menu.give(player, item);
        }
    }

    private static void pad(List<ItemStack> items) {
        while (!items.isEmpty() && items.size() % DevLook.COLUMNS.length != 0) {
            items.add(null);
        }
    }
}
