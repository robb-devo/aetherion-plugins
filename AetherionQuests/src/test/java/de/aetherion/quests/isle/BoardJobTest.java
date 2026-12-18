package de.aetherion.quests.isle;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The notice board's jobs.yml against the repository (round islewalk): every item, recipe, NPC, monster and place is
 * real, the texts fit the board, the pay is modest. Run from the module folder.
 */
class BoardJobTest {

    private static final Path ROOT = Path.of("..");

    private static String read(String path) throws Exception {
        return Files.readString(ROOT.resolve(path));
    }

    private static Set<String> found(String text, String regex) {
        Set<String> out = new HashSet<>();
        Matcher m = Pattern.compile(regex).matcher(text);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    /** The island's places table (places.md): its rows by id, "x y z". */
    private static String placesMd() throws Exception {
        return read("AetherionHub/tools/mainisle/out/config/places.md");
    }

    /** The repository as the checks' registry: items, recipes, NPCs placed on the island with a living body. */
    private static BoardJob.Registry repo() throws Exception {
        Set<String> items = found(read("AetherionItems/src/main/java/de/aetherion/items/item/CustomItem.java"),
                "setItemId\\(meta, \"([a-z0-9_]+)\"\\)");
        Set<String> recipes = found(read("AetherionItems/src/main/java/de/aetherion/items/recipe/RecipeRegistry.java"),
                "register\\w*\\(\\s*\"([a-z0-9_]+)\"");
        Set<String> living = found(read("AetherionQuests/src/main/java/de/aetherion/quests/npc/LivingNpcProfile.java"),
                "\\bp\\(\"([a-z0-9_]+)\"");
        Set<String> registered = found(
                read("AetherionQuests/src/main/java/de/aetherion/quests/npc/QuestNPCRegistry.java"),
                "new QuestNPC\\(\"([a-z0-9_]+)\"");
        String npcTable = placesMd().split("## npc")[1].split("\n## ")[0];
        Set<String> placed = found(npcTable, "(?m)^\\| ([a-z0-9_]+) \\|");
        assertFalse(items.isEmpty() || recipes.isEmpty() || living.isEmpty() || placed.isEmpty(), "sources moved?");
        return new BoardJob.Registry() {
            @Override
            public boolean item(String id) {
                return BoardJob.vanilla(id) ? org.bukkit.Material.getMaterial(id) != null : items.contains(id);
            }

            @Override
            public boolean npc(String id) {
                return living.contains(id) && registered.contains(id) && placed.contains(id);
            }

            @Override
            public boolean recipe(String id) {
                return recipes.contains(id);
            }

            @Override
            public boolean mob(String type) {
                return Set.of("ZOMBIE", "HUSK", "SKELETON", "STRAY", "SPIDER", "CREEPER", "WITCH", "PILLAGER",
                        "VINDICATOR").contains(type);
            }
        };
    }

    private static List<BoardJob> jobs() throws Exception {
        return BoardJob.parse(Files.readString(Path.of("src/main/resources/board/jobs.yml")));
    }

    @Test
    void everyJobIsRealAndFitsTheBoard() throws Exception {
        BoardJob.Registry registry = repo();
        List<String> problems = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (BoardJob job : jobs()) {
            problems.addAll(job.problems(registry));
            assertTrue(ids.add(job.id()), "id twice: " + job.id());
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void lullvaneHasTwelveToTwentyJobsOfEveryKind() throws Exception {
        Map<String, BoardJob> pool = BoardJob.pool(jobs(), "lullvane");
        assertTrue(pool.size() >= 12 && pool.size() <= 20, "jobs: " + pool.size());
        Set<BoardJob.Kind> kinds = EnumSet.noneOf(BoardJob.Kind.class);
        for (BoardJob job : pool.values()) {
            kinds.add(job.kind());
        }
        assertEquals(EnumSet.allOf(BoardJob.Kind.class), kinds);
    }

    @Test
    void killJobsAskForMonstersOfTheBorderlandsMix() throws Exception {
        // the monsters the Borderlands spawn (AetherionItems MobZoneService BORDERLANDS_MIX)
        String zones = read("AetherionItems/src/main/java/de/aetherion/items/world/MobZoneService.java");
        Set<String> mix = found(zones, "BORDERLANDS_MIX\\.put\\(EntityType\\.([A-Z_]+)");
        for (BoardJob job : jobs()) {
            if (job.kind() == BoardJob.Kind.KILL) {
                assertFalse(job.mobs().isEmpty(), job + " names its monsters");
                assertTrue(mix.containsAll(job.mobs()), job + ": " + job.mobs() + " not all in " + mix);
            }
        }
    }

    @Test
    void placesAreTheIslandsNamedPlaces() throws Exception {
        String md = placesMd();
        for (BoardJob job : jobs()) {
            BoardJob.Place p = job.place();
            if (p == null) {
                assertTrue(job.kind() != BoardJob.Kind.FIND, job + " has no place");
                continue;
            }
            Matcher m = Pattern.compile("(?m)^\\| [a-z0-9_]+ \\| ([-\\d.]+) ([-\\d.]+) ([-\\d.]+) \\| [^|]*\\| "
                    + Pattern.quote(p.name()) + " \\|").matcher(md);
            assertTrue(m.find(), job + ": \"" + p.name() + "\" is no place of places.md");
            double dx = Double.parseDouble(m.group(1)) - p.x();
            double dz = Double.parseDouble(m.group(3)) - p.z();
            double dy = Double.parseDouble(m.group(2)) - p.y();
            assertTrue(Math.abs(dx) < 1.01 && Math.abs(dz) < 1.01 && Math.abs(dy) < 2.01,
                    job + " is not where places.md has " + p.name());
        }
    }

    @Test
    void theChecksCatchBadJobs() throws Exception {
        String yaml = """
                p:
                  bad_kind: {kind: dance, title: T, hook: H, info: I, done: D, pays: {coins: 10}}
                  rich: {kind: gather, title: T, hook: H, info: I, done: D, item: WHEAT, amount: 4, pays: {coins: 900}}
                  no_item: {kind: gather, title: T, hook: H, info: I, done: D, item: NOT_A_THING, amount: 4, pays: {coins: 9}}
                  long_hook: {kind: find, title: T, hook: "%s", info: I, done: D, place: {name: X, x: 0, y: 0, z: 0}, pays: {coins: 9}}
                  no_npc: {kind: deliver, title: T, hook: H, info: I, done: D, item: WHEAT, amount: 1, npc: nobody, pays: {coins: 9}}
                  no_recipe: {kind: craft, title: T, hook: H, info: I, done: D, recipe: magic_wand, amount: 1, pays: {coins: 9}}
                  far_zone: {kind: kill, title: T, hook: H, info: I, done: D, amount: 3, zone: moon, pays: {coins: 9}}
                """.formatted("x".repeat(BoardJob.HOOK_MAX + 1));
        BoardJob.Registry registry = repo();
        for (BoardJob job : BoardJob.parse(yaml)) {
            assertFalse(job.problems(registry).isEmpty(), job + " should not pass");
        }
        assertEquals(7, BoardJob.parse(yaml).size());
    }

    @Test
    void whatAJobAsksReadsShort() throws Exception {
        Map<String, BoardJob> pool = BoardJob.pool(jobs(), "lullvane");
        assertEquals("32 Oak Logs", pool.get("timber_for_the_stalls").asks());
        assertEquals("6 Cod", pool.get("fresh_cod").asks());
        assertEquals("The Veil", pool.get("behind_the_veil").asks());
        assertEquals("Bring 6 Cod · 75 coins", BoardMenu.askRow(pool.get("fresh_cod"), -1));
        assertEquals("Defeat 6 Wall Crawlers (2/6) · 110 coins",
                BoardMenu.askRow(pool.get("crawlers_on_the_wall"), 2));
        assertEquals("Hand over to Fenna", BoardMenu.endsRow(pool.get("blue_for_fenna"), "Fenna"));
        assertEquals("75 coins · 40 EXP", BoardMenu.pays(pool.get("fresh_cod")));
        assertEquals("New jobs at dawn, in 5h 12m", BoardMenu.untilNext(java.time.Duration.ofMinutes(312)));
        assertEquals("New jobs at dawn, in 1m", BoardMenu.untilNext(java.time.Duration.ofSeconds(5)));
    }
}
