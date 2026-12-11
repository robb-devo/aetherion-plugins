package de.aetherion.items.menu.dev;

import de.aetherion.core.api.ChromePage;
import de.aetherion.items.menu.dev.DevMenu.Page;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The dev menu's map: five categories plus Danger, every page's category, name and parent (Back and the breadcrumb
 * follow it). How a page looks lives in {@link DevLook}; what is on it in the page classes.
 *
 * <p>2026-12-11 (Robb: "einfach gucken, was wir haben, in ein logisches Dev-Menü packen, clean machen"): one home per
 * thing, no page with a single entry, no thing twice.
 */
final class DevTheme {

    enum Cat {
        DASH("Dev", "§5", Material.NETHER_STAR, ChromePage.Theme.AETHER,
                "Everything staff needs, two clicks deep"),
        ITEMS("Items", "§6", Material.NETHERITE_SWORD, ChromePage.Theme.FORGE,
                "Weapons, armour, tools, boosters, keys"),
        PLAYER("Player", "§e", Material.PLAYER_HEAD, ChromePage.Theme.QUEST,
                "Your skills, quests, unlocks and pets"),
        BOSSES("Bosses", "§c", Material.WITHER_SKELETON_SKULL, ChromePage.Theme.DUNGEON,
                "Every boss, the test arena, dungeons"),
        WORLD("World", "§a", Material.FILLED_MAP, ChromePage.Theme.ISLAND,
                "Teleports, the isles, world builder"),
        SERVER("Server", "§9", Material.COMPARATOR, ChromePage.Theme.BETA,
                "Status, ranks, bots, NPC studio, resets"),
        DANGER("Danger", "§c", Material.TNT, ChromePage.Theme.ROULETTE,
                "Wipes and resets, each asks first"),
        KIT("Content Kit", "§a", Material.JUNGLE_SAPLING, ChromePage.Theme.FORAGE,
                "Monkey and Homie tools");

        final String label;
        final String accent;
        final Material icon;
        final ChromePage.Theme theme;
        final String tagline;

        Cat(String label, String accent, Material icon, ChromePage.Theme theme, String tagline) {
            this.label = label;
            this.accent = accent;
            this.icon = icon;
            this.theme = theme;
            this.tagline = tagline;
        }
    }

    record Info(Cat cat, String title, Page parent) {
    }

    private DevTheme() {
    }

    /** Every page's category, short name and parent. A page without one does not compile (switch is exhaustive). */
    static Info info(Page page) {
        return switch (page) {
            case ROOT -> new Info(Cat.DASH, null, null);
            case SEARCH -> new Info(Cat.DASH, "Search", Page.ROOT);
            case KITS -> new Info(Cat.DASH, "Kits", Page.ROOT);
            case CONTENT_KIT -> new Info(Cat.KIT, null, Page.CAT_SERVER);

            // ITEMS
            case CAT_ITEMS -> new Info(Cat.ITEMS, null, Page.ROOT);
            case WEAPONS -> new Info(Cat.ITEMS, "Weapons", Page.CAT_ITEMS);
            case WEAPONS_STARTER -> new Info(Cat.ITEMS, "Starter", Page.WEAPONS);
            case WEAPONS_BOWS -> new Info(Cat.ITEMS, "Ranged", Page.WEAPONS);
            case WEAPONS_SWORDS -> new Info(Cat.ITEMS, "Swords", Page.WEAPONS);
            case WEAPONS_BORDERLANDS -> new Info(Cat.ITEMS, "Mainland", Page.WEAPONS);
            case WEAPONS_EXILE -> new Info(Cat.ITEMS, "Exile", Page.WEAPONS);
            case WEAPONS_DUNGEON -> new Info(Cat.ITEMS, "Dungeon", Page.WEAPONS);
            case WEAPONS_TRAVERSAL -> new Info(Cat.ITEMS, "Movement", Page.WEAPONS);
            case TEST_GEAR -> new Info(Cat.ITEMS, "Prototypes", Page.WEAPONS);
            case ARMOUR -> new Info(Cat.ITEMS, "Armour", Page.CAT_ITEMS);
            case COMBAT -> new Info(Cat.ITEMS, "Combat Sets", Page.ARMOUR);
            case SETS -> new Info(Cat.ITEMS, "Boss Sets", Page.ARMOUR);
            case CRAFTED -> new Info(Cat.ITEMS, "Crafted", Page.ARMOUR);
            case SKILL_GEAR -> new Info(Cat.ITEMS, "Skill Gear", Page.CAT_ITEMS);
            case MINING -> new Info(Cat.ITEMS, "Mining Sets", Page.SKILL_GEAR);
            case FARMING -> new Info(Cat.ITEMS, "Farming Sets", Page.SKILL_GEAR);
            case FORAGING -> new Info(Cat.ITEMS, "Foraging Sets", Page.SKILL_GEAR);
            case FISHING -> new Info(Cat.ITEMS, "Fishing Sets", Page.SKILL_GEAR);
            case CATCHER -> new Info(Cat.ITEMS, "Catcher Sets", Page.SKILL_GEAR);
            case TOOLS -> new Info(Cat.ITEMS, "Tools", Page.CAT_ITEMS);
            case BOOSTERS -> new Info(Cat.ITEMS, "Boosters", Page.CAT_ITEMS);
            case BOOSTER_LAB -> new Info(Cat.ITEMS, "Booster Lab", Page.BOOSTERS);
            case CHARMS -> new Info(Cat.ITEMS, "Charms", Page.CAT_ITEMS);
            case RESOURCES -> new Info(Cat.ITEMS, "Resources", Page.CAT_ITEMS);
            case KEYS -> new Info(Cat.ITEMS, "Keys & Vials", Page.CAT_ITEMS);
            case BLUEPRINTS -> new Info(Cat.ITEMS, "Blueprints", Page.CAT_ITEMS);
            case LORE -> new Info(Cat.ITEMS, "Lore", Page.CAT_ITEMS);

            // PLAYER
            case CAT_PLAYER -> new Info(Cat.PLAYER, null, Page.ROOT);
            case SKILLS -> new Info(Cat.PLAYER, "Skills", Page.CAT_PLAYER);
            case QUESTS -> new Info(Cat.PLAYER, "Quests", Page.CAT_PLAYER);
            case UNLOCKS -> new Info(Cat.PLAYER, "Unlocks", Page.CAT_PLAYER);
            case PETS -> new Info(Cat.PLAYER, "Pets", Page.CAT_PLAYER);
            case SHARDS -> new Info(Cat.PLAYER, "Shards", Page.CAT_PLAYER);

            // BOSSES
            case CAT_BOSSES -> new Info(Cat.BOSSES, null, Page.ROOT);
            case BOSSES -> new Info(Cat.BOSSES, "All Bosses", Page.CAT_BOSSES);
            case TEST_ARENA -> new Info(Cat.BOSSES, "Test Arena", Page.CAT_BOSSES);
            case DUNGEONS -> new Info(Cat.BOSSES, "Dungeons", Page.CAT_BOSSES);

            // WORLD
            case CAT_WORLD -> new Info(Cat.WORLD, null, Page.ROOT);
            case TELEPORTS -> new Info(Cat.WORLD, "Teleports", Page.CAT_WORLD);
            case MORNINGBELL -> new Info(Cat.WORLD, "Morningbell", Page.CAT_WORLD);
            case MINE_ISLE -> new Info(Cat.WORLD, "Mining Isle", Page.CAT_WORLD);
            case MINE_ISLE_SPOTS -> new Info(Cat.WORLD, "Mine Teleports", Page.MINE_ISLE);
            case MINE_ISLE_NPCS -> new Info(Cat.WORLD, "Mine Cast", Page.MINE_ISLE);
            case MINE_ISLE_EVENTS -> new Info(Cat.WORLD, "Mine Events", Page.MINE_ISLE);
            case MINE_ISLE_PROGRESS -> new Info(Cat.WORLD, "Mine Progress", Page.MINE_ISLE);
            case LULLVEINS -> new Info(Cat.WORLD, "Lullveins", Page.MINE_ISLE);
            case FARM_ISLE -> new Info(Cat.WORLD, "Farm Isle", Page.CAT_WORLD);
            case FARM_ISLE_SPOTS -> new Info(Cat.WORLD, "Farm Teleports", Page.FARM_ISLE);
            case FARM_ISLE_NPCS -> new Info(Cat.WORLD, "Farm Cast", Page.FARM_ISLE);
            case FARM_ISLE_PROPS -> new Info(Cat.WORLD, "Farm Props", Page.FARM_ISLE);
            case FARM_ISLE_EVENTS -> new Info(Cat.WORLD, "Farm Events", Page.FARM_ISLE);
            case FARM_ISLE_PROGRESS -> new Info(Cat.WORLD, "Farm Progress", Page.FARM_ISLE);
            case FISH_ISLE -> new Info(Cat.WORLD, "Fishing Isle", Page.CAT_WORLD);
            case FISH_ISLE_SPOTS -> new Info(Cat.WORLD, "Fish Teleports", Page.FISH_ISLE);
            case FISH_ISLE_NPCS -> new Info(Cat.WORLD, "Fish Cast", Page.FISH_ISLE);
            case FISH_ISLE_EVENTS -> new Info(Cat.WORLD, "Fish Events", Page.FISH_ISLE);
            case FISH_ISLE_PROGRESS -> new Info(Cat.WORLD, "Fish Progress", Page.FISH_ISLE);
            case ISLE_WEATHER -> new Info(Cat.WORLD, "Isle Weather", Page.CAT_WORLD);
            case BUILDER -> new Info(Cat.WORLD, "World Builder", Page.CAT_WORLD);
            case NPCS -> new Info(Cat.WORLD, "NPCs", Page.BUILDER);
            case NPCS_STARTER -> new Info(Cat.WORLD, "Starter NPCs", Page.NPCS);
            case NPCS_BOSSES -> new Info(Cat.WORLD, "Boss Givers", Page.NPCS);
            case NPCS_WORLD -> new Info(Cat.WORLD, "World NPCs", Page.NPCS);
            case NPCS_SERVICES -> new Info(Cat.WORLD, "Services", Page.NPCS);
            case SPAWN_MARKERS -> new Info(Cat.WORLD, "Spawns", Page.BUILDER);
            case AREAS -> new Info(Cat.WORLD, "Areas", Page.BUILDER);
            case PET_HABITATS -> new Info(Cat.WORLD, "Pet Habitats", Page.BUILDER);
            case AMBIENT -> new Info(Cat.WORLD, "Props", Page.BUILDER);
            case BOSS_ANCHORS -> new Info(Cat.WORLD, "Boss Lairs", Page.BUILDER);

            // SERVER
            case CAT_SERVER -> new Info(Cat.SERVER, null, Page.ROOT);
            case STATUS -> new Info(Cat.SERVER, "Status", Page.CAT_SERVER);
            case RANKS -> new Info(Cat.SERVER, "Ranks", Page.CAT_SERVER);
            case TESTBOTS -> new Info(Cat.SERVER, "Testbots", Page.CAT_SERVER);
            case TESTBOTS_LIST -> new Info(Cat.SERVER, "Bot List", Page.TESTBOTS);

            // DANGER
            case CAT_DANGER -> new Info(Cat.DANGER, null, Page.CAT_SERVER);
            case PLAYER_WIPE -> new Info(Cat.DANGER, "Player Wipe", Page.CAT_DANGER);
            case CONFIRM -> new Info(Cat.DANGER, "Confirm", Page.CAT_DANGER);
        };
    }

    static String pageName(Page page) {
        Info info = info(page);
        return info.title() != null ? info.title() : info.cat().label;
    }

    /** "Items › Weapons › Exile"; the dashboard is "Dev". */
    static String breadcrumb(Page page) {
        List<String> chain = new ArrayList<>();
        Page cursor = page;
        int guard = 0;
        while (cursor != null && cursor != Page.ROOT && guard++ < 8) {
            chain.add(0, pageName(cursor));
            cursor = info(cursor).parent();
        }
        return chain.isEmpty() ? "Dev" : String.join(" › ", chain);
    }

    /** The plate's caps: "DEV · WEAPONS" (ChromePage keeps the part after the last dot when it runs too long). */
    static String plate(Page page, String suffix) {
        String name = page == Page.ROOT ? "DEV" : "DEV · " + pageName(page);
        if (suffix != null && !suffix.isBlank()) {
            name += " · " + suffix;
        }
        return name.toUpperCase(Locale.ROOT);
    }

    /** The category hub of a category. */
    static Page hub(Cat cat) {
        return switch (cat) {
            case ITEMS -> Page.CAT_ITEMS;
            case PLAYER -> Page.CAT_PLAYER;
            case BOSSES -> Page.CAT_BOSSES;
            case WORLD -> Page.CAT_WORLD;
            case SERVER -> Page.CAT_SERVER;
            case DANGER -> Page.CAT_DANGER;
            case KIT -> Page.CONTENT_KIT;
            case DASH -> Page.ROOT;
        };
    }

    static List<String> controls() {
        return List.of(
                "§8▸ §7Click §8· §fgive or open",
                "§8▸ §7Shift-click §8· §fa full stack",
                "§8▸ §7Press §eF §8· §fpin it to the dashboard");
    }
}
