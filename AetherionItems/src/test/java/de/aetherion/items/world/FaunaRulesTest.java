package de.aetherion.items.world;

import com.google.gson.JsonObject;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The island's herds (round islewalk; Robb 2026-12-18: "ein PAAR tiere ... koordiniert und passend. ICH WILL KEIN KAMEL
 * SEHEN XD"): what the {@code fauna} section of island.json may ask for, where an animal may be set down, when a
 * player sees a spot and when an animal has left its circle.
 */
class FaunaRulesTest {

    private static JsonObject sample() throws IOException {
        try (InputStream in = FaunaRulesTest.class.getResourceAsStream("/island/island-casino-fauna.json")) {
            return IslandFile.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void theGoodHerdsComeAsTheFileWantsThem() throws IOException {
        FaunaRules.Parsed parsed = FaunaRules.parse(sample());
        assertEquals(List.of("clucksworth_hens", "meadow_sheep", "stable_horses", "harbour_cats", "fox_den",
                        "pond_frogs", "skyreach_goats", "bad_variant"),
                parsed.herds().stream().map(FaunaRules.Herd::id).toList());
        FaunaRules.Herd hens = parsed.herds().get(0);
        assertEquals(EntityType.CHICKEN, hens.kind());
        assertEquals(4, hens.count());
        assertEquals(1, hens.babies());
        assertEquals(7.0, hens.radius());
        assertEquals(-196.5, hens.x());
        assertNull(hens.variantFor(0), "null leaves vanilla's pick");
        // a list is given out in turn; the kind is read in any case
        FaunaRules.Herd sheep = parsed.herds().get(1);
        assertEquals(EntityType.SHEEP, sheep.kind());
        assertEquals(List.of("white", "white", "gray", "brown"), sheep.variants());
        assertEquals("brown", sheep.variantFor(3));
        assertEquals("white", sheep.variantFor(4));
        assertEquals("chestnut/white_dots", parsed.herds().get(2).variantFor(0));
        assertEquals("british_shorthair", parsed.herds().get(3).variantFor(0));
        // no frog is born a frog: the file's young are dropped, the herd stays
        assertEquals(0, parsed.herds().get(5).babies());
        assertEquals(0, parsed.herds().get(6).babies(), "a missing baby count is none");
        // a wrong variant drops out and vanilla picks, the wolves still come
        assertTrue(parsed.herds().get(7).variants().isEmpty());
    }

    @Test
    void noCamelNoLlamaNoMonsterNoVillagerNoFlock() throws IOException {
        List<String> problems = FaunaRules.parse(sample()).problems();
        assertEquals(8, problems.size(), String.join("\n", problems));
        assertTrue(problems.get(0).contains("'pond_frogs'") && problems.get(0).contains("young"));
        assertTrue(problems.get(1).contains("'dune_camels'") && problems.get(1).contains("CAMEL"));
        assertTrue(problems.get(2).contains("'llamas'") && problems.get(2).contains("LLAMA"));
        assertTrue(problems.get(3).contains("'zombies'") && problems.get(3).contains("not a herd animal"));
        assertTrue(problems.get(4).contains("'villagers'") && problems.get(4).contains("not a herd animal"));
        assertTrue(problems.get(5).contains("'too_many'") && problems.get(5).contains("count"));
        assertTrue(problems.get(6).contains("'bad_variant'") && problems.get(6).contains("purple"));
        assertTrue(problems.get(7).contains("'meadow_sheep'") && problems.get(7).contains("twice"));
        for (EntityType never : FaunaRules.NEVER) {
            assertFalse(FaunaRules.KINDS.contains(never), never.name());
        }
    }

    @Test
    void noFileOrNoSectionMeansNoHerds() {
        assertTrue(FaunaRules.parse(null).herds().isEmpty());
        assertTrue(FaunaRules.parse(IslandFile.parse("{\"version\": 1}")).problems().isEmpty());
        assertEquals(1, FaunaRules.parse(IslandFile.parse("{\"fauna\": 3}")).problems().size());
        // a herd needs its circle: no radius, no herd; a huge one is refused too
        JsonObject noRadius = IslandFile.parse("{\"fauna\": [{\"id\": \"a\", \"kind\": \"COW\", \"count\": 2,"
                + " \"at\": [0, 64, 0]}, {\"id\": \"b\", \"kind\": \"COW\", \"count\": 2, \"at\": [0, 64, 0],"
                + " \"radius\": 60}, {\"id\": \"c\", \"kind\": \"COW\", \"count\": 2.5, \"at\": [0, 64, 0],"
                + " \"radius\": 6}, {\"id\": \"d\", \"kind\": \"COW\", \"count\": 2, \"at\": [0, 64],"
                + " \"radius\": 6}, {\"id\": \"e\", \"kind\": \"COW\", \"count\": 3, \"at\": [0, 64, 0],"
                + " \"radius\": 6, \"baby\": 5}]}");
        FaunaRules.Parsed parsed = FaunaRules.parse(noRadius);
        assertEquals(List.of("e"), parsed.herds().stream().map(FaunaRules.Herd::id).toList());
        assertEquals(3, parsed.herds().get(0).babies(), "more young than animals: all young");
        assertEquals(5, parsed.problems().size(), String.join("\n", parsed.problems()));
    }

    @Test
    void variantsAreTheGamesOwn() {
        assertNull(FaunaRules.variantProblem(EntityType.SHEEP, "Light_Gray"));
        assertNull(FaunaRules.variantProblem(EntityType.CAT, "all_black"));
        assertNull(FaunaRules.variantProblem(EntityType.HORSE, "dark_brown"));
        assertNull(FaunaRules.variantProblem(EntityType.HORSE, "white/black_dots"));
        assertNull(FaunaRules.variantProblem(EntityType.FOX, "snow"));
        assertNull(FaunaRules.variantProblem(EntityType.FROG, "cold"));
        assertNull(FaunaRules.variantProblem(EntityType.RABBIT, "salt_and_pepper"));
        assertNull(FaunaRules.variantProblem(EntityType.PARROT, "cyan"));
        assertNull(FaunaRules.variantProblem(EntityType.WOLF, "ashen"));
        assertNull(FaunaRules.variantProblem(EntityType.MOOSHROOM, "brown"));
        // the killer bunny is a monster; a horse has one colour and one set of markings
        assertTrue(FaunaRules.variantProblem(EntityType.RABBIT, "the_killer_bunny") != null);
        assertTrue(FaunaRules.variantProblem(EntityType.HORSE, "white/black_dots/extra") != null);
        assertTrue(FaunaRules.variantProblem(EntityType.HORSE, "spotted") != null);
        assertTrue(FaunaRules.variantProblem(EntityType.COW, "brown") != null, "no cow variants in 1.21.1");
        assertTrue(FaunaRules.variantProblem(EntityType.CAT, "tiger") != null);
    }

    /** A column of cells for the spot finder: what is where, what is solid, what is wet. */
    private static FaunaRules.Column column(Map<Integer, Material> types, Set<Integer> wet) {
        return new FaunaRules.Column() {
            @Override
            public Material type(int y) {
                return types.getOrDefault(y, Material.AIR);
            }

            @Override
            public boolean solid(int y) {
                Material type = type(y);
                return type != Material.AIR && type != Material.SHORT_GRASS && type != Material.WATER
                        && type != Material.SWEET_BERRY_BUSH && type != Material.POPPY && type != Material.LIGHT;
            }

            @Override
            public boolean wet(int y) {
                return wet.contains(y) || type(y) == Material.WATER;
            }
        };
    }

    @Test
    void animalsStandOnFirmDryGroundInTheOpenNeverInWaterOrBlocks() {
        Map<Integer, Material> meadow = new HashMap<>(Map.of(64, Material.GRASS_BLOCK, 65, Material.SHORT_GRASS));
        assertTrue(FaunaRules.standsAt(column(meadow, Set.of()), 65), "grass round the legs is fine");
        assertFalse(FaunaRules.standsAt(column(meadow, Set.of()), 64), "inside the ground");
        assertFalse(FaunaRules.standsAt(column(meadow, Set.of()), 66), "in the air over the grass");

        Map<Integer, Material> pond = Map.of(62, Material.SAND, 63, Material.WATER, 64, Material.WATER);
        assertFalse(FaunaRules.standsAt(column(pond, Set.of()), 63), "never in water");
        assertFalse(FaunaRules.standsAt(column(pond, Set.of()), 65), "never on water");
        assertFalse(FaunaRules.standsAt(column(Map.of(64, Material.OAK_SLAB), Set.of(64)), 65),
                "not on a waterlogged slab at the water's edge");

        assertFalse(FaunaRules.standsAt(column(Map.of(64, Material.OAK_LEAVES), Set.of()), 65), "not on a tree top");
        assertFalse(FaunaRules.standsAt(column(Map.of(64, Material.OAK_FENCE), Set.of()), 65), "not on a fence");
        assertFalse(FaunaRules.standsAt(column(Map.of(64, Material.GLASS), Set.of()), 65), "not on glass");
        assertFalse(FaunaRules.standsAt(column(Map.of(64, Material.FARMLAND), Set.of()), 65), "not on a field");
        assertFalse(FaunaRules.standsAt(column(Map.of(64, Material.GRASS_BLOCK, 65, Material.SWEET_BERRY_BUSH),
                Set.of()), 65), "not in a berry bush");
        assertFalse(FaunaRules.standsAt(column(Map.of(64, Material.GRASS_BLOCK, 66, Material.OAK_PLANKS),
                Set.of()), 65), "two free cells: not under a low beam");
        assertTrue(FaunaRules.standsAt(column(Map.of(64, Material.COARSE_DIRT, 65, Material.LIGHT), Set.of()), 65),
                "a light block is air to an animal");
        assertTrue(FaunaRules.standsAt(column(Map.of(120, Material.STONE, 121, Material.SNOW), Set.of()), 121),
                "a goat stands in a layer of snow");
        assertTrue(FaunaRules.hazard(Material.STONE_PRESSURE_PLATE));
        assertTrue(FaunaRules.hazard(Material.RED_CARPET));
        assertFalse(FaunaRules.hazard(Material.POPPY));
    }

    @Test
    void aSpotIsSeenNearbyOrInTheFieldOfView() {
        double range = 48;
        // looking north (-z): a spot 20 ahead is seen, 20 behind is not, 4 behind is (they hear and turn)
        assertTrue(FaunaRules.inView(0, 0, -20, 0, 0, -1, range));
        assertFalse(FaunaRules.inView(0, 0, 20, 0, 0, -1, range));
        assertTrue(FaunaRules.inView(0, 0, 4, 0, 0, -1, range));
        // beside them at 60 degrees is in view, at 90 not
        assertTrue(FaunaRules.inView(Math.sin(Math.toRadians(60)) * 20, 0, -Math.cos(Math.toRadians(60)) * 20,
                0, 0, -1, range));
        assertFalse(FaunaRules.inView(20, 0, 0, 0, 0, -1, range));
        // beyond the sight range nothing is seen (an animal is not even sent that far)
        assertFalse(FaunaRules.inView(0, 0, -60, 0, 0, -1, range));
    }

    @Test
    void aHerdTakesHoldNearAndLetsGoOnlyFartherOut() {
        // nobody near: nothing; a player comes within 96: hold; walks to 110: still held; past 120: let go
        assertEquals(FaunaRules.Phase.RELEASE, FaunaRules.phase(true, false, false, Double.MAX_VALUE, 96, 24));
        assertEquals(FaunaRules.Phase.WAIT, FaunaRules.phase(true, false, false, 110, 96, 24));
        assertEquals(FaunaRules.Phase.HOLD, FaunaRules.phase(true, false, false, 90, 96, 24));
        assertEquals(FaunaRules.Phase.HOLD, FaunaRules.phase(true, false, true, 110, 96, 24));
        assertEquals(FaunaRules.Phase.RELEASE, FaunaRules.phase(true, false, true, 121, 96, 24));
        // switched off or refused (a home in the Borderlands): never held
        assertEquals(FaunaRules.Phase.RELEASE, FaunaRules.phase(false, false, true, 5, 96, 24));
        assertEquals(FaunaRules.Phase.RELEASE, FaunaRules.phase(true, true, true, 5, 96, 24));
    }

    @Test
    void theCircleHoldsStraysAreWalkedBackTheLostPutBack() {
        assertEquals(FaunaRules.Leash.HOME, FaunaRules.leash(3, 0, 4, 7));
        assertEquals(FaunaRules.Leash.STRAYED, FaunaRules.leash(6, 0, 6, 7));
        assertEquals(FaunaRules.Leash.LOST, FaunaRules.leash(20, 0, 0, 7));
        assertEquals(FaunaRules.Leash.LOST, FaunaRules.leash(1, -9, 1, 7), "fell off the cliff");
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            double[] point = FaunaRules.inDisk(7, Math.random(), Math.random());
            assertTrue(Math.hypot(point[0], point[1]) <= 7 + 1e-9);
            seen.add((point[0] < 0 ? "W" : "E") + (point[1] < 0 ? "N" : "S"));
        }
        assertEquals(4, seen.size(), "spread over the whole circle");
        assertEquals(0.0, FaunaRules.inDisk(7, 0, 0.3)[0], 1e-9);
    }
}
