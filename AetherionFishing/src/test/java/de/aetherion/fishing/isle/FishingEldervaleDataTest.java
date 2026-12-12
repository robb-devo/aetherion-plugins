package de.aetherion.fishing.isle;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Data-layer checks against the shipped config.yml: waters, levels and gates, species homes, shoal spots, presets,
 * Eldermaw circuits, rank curve, trophy values. Coordinates come from the isle generator (Skywater, 2026-12-12:
 * AetherionFishing/tools/isle, places.py writes the sections).
 */
class FishingEldervaleDataTest {

    private static YamlConfiguration config;
    private static List<Waters.Water> waters;
    private static double minX;
    private static double maxX;
    private static double minZ;
    private static double maxZ;

    @BeforeAll
    static void load() throws Exception {
        try (var in = FishingEldervaleDataTest.class.getClassLoader().getResourceAsStream("config.yml")) {
            assertNotNull(in, "config.yml on the classpath");
            config = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        java.util.Map<String, Integer> levels = new java.util.HashMap<>();
        ConfigurationSection gates = config.getConfigurationSection("fish-waters-gates.waters");
        assertNotNull(gates, "fish-waters-gates.waters");
        for (String id : gates.getKeys(false)) {
            levels.put(id, gates.getInt(id + ".level"));
        }
        waters = Waters.parse(config.getConfigurationSection("waters"), null, levels);
        ConfigurationSection box = config.getConfigurationSection("fish-isle.footprint");
        assertNotNull(box);
        minX = box.getDouble("min-x");
        maxX = box.getDouble("max-x");
        minZ = box.getDouble("min-z");
        maxZ = box.getDouble("max-z");
    }

    private static boolean inFootprint(double x, double z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    private static Waters.Water water(String id) {
        for (Waters.Water water : waters) {
            if (water.id().equals(id)) {
                return water;
            }
        }
        return null;
    }

    @Test
    void onlyTheMainWatersGetABigTitle() {
        List<String> majors = waters.stream().filter(Waters.Water::major).map(Waters.Water::id).sorted().toList();
        assertEquals(List.of("mirror_reach", "sky_eye", "south_deep", "wishing_fountain"), majors);
        for (String id : Waters.MAJOR_PLACES) {
            assertNotNull(water(id), id + " exists in config");
        }
    }

    @Test
    void thirteenWatersParse() {
        assertEquals(13, waters.size());
        assertEquals(8, waters.stream().filter(w -> w.kind() == Waters.Kind.LAKE).count());
        assertEquals(4, waters.stream().filter(w -> w.kind() == Waters.Kind.TARN).count());
        assertEquals(1, waters.stream().filter(w -> w.kind() == Waters.Kind.FOUNTAIN).count());
        for (Waters.Water water : waters) {
            assertFalse(water.circles().isEmpty(), water.id());
            assertFalse(water.name().isBlank(), water.id());
            for (Waters.Circle circle : water.circles()) {
                assertTrue(inFootprint(circle.x() - circle.radius(), circle.z() - circle.radius())
                        && inFootprint(circle.x() + circle.radius(), circle.z() + circle.radius()), water.id() + " inside footprint");
            }
        }
    }

    @Test
    void lookupOrderIsFountainTarnLake() {
        int last = -1;
        for (Waters.Water water : waters) {
            int rank = water.kind().ordinal();
            assertTrue(rank >= last, "sorted by kind");
            last = rank;
        }
    }

    @Test
    void everySpeciesLivesSomewhere() {
        Set<String> ids = new HashSet<>();
        for (Waters.Water water : waters) {
            ids.add(water.id());
        }
        for (Species species : Species.values()) {
            boolean anywhere = false;
            for (Waters.Water water : waters) {
                if (species.home(water) > 0.0d) {
                    anywhere = true;
                }
            }
            assertTrue(anywhere, species.id() + " has a home water");
            assertTrue(species.minKg() > 0.0d && species.maxKg() > species.minKg(), species.id() + " weight range");
            for (String home : species.homeIds()) {
                assertTrue(home.equals("LAKE") || home.equals("TARN") || ids.contains(home),
                        species.id() + " home '" + home + "' is a configured water");
            }
        }
    }

    @Test
    void speciesMixPerKind() {
        long legendary = java.util.Arrays.stream(Species.values()).filter(s -> s.rarity() == Species.Rarity.LEGENDARY).count();
        long rare = java.util.Arrays.stream(Species.values()).filter(s -> s.rarity() == Species.Rarity.RARE).count();
        assertEquals(18, Species.values().length);
        assertEquals(2, legendary);
        assertEquals(5, rare);
        // The Pale Ghost only on rainy nights; night-only species say so.
        assertEquals(0.0d, Species.PALE_GHOST.when(false, true));
        assertEquals(0.0d, Species.PALE_GHOST.when(true, false));
        assertTrue(Species.PALE_GHOST.when(true, true) > 0.0d);
        assertTrue(Species.LANTERN_EEL.when(true, false) > Species.LANTERN_EEL.when(false, false));
    }

    @Test
    void shoalSpotsSitOnLakeWaters() {
        ConfigurationSection spots = config.getConfigurationSection("shoals.spots");
        assertNotNull(spots);
        int total = 0;
        for (String id : spots.getKeys(false)) {
            Waters.Water water = water(id);
            assertNotNull(water, "shoal water " + id);
            assertEquals(Waters.Kind.LAKE, water.kind(), id);
            for (String raw : spots.getStringList(id)) {
                double[] v = LakeText.numbers(raw, 3);
                assertNotNull(v, raw);
                assertTrue(inFootprint(v[0], v[2]), raw);
                assertEquals(89.0d, v[1], raw);
                total++;
            }
        }
        assertEquals(24, total);
    }

    @Test
    void everyWaterHasALevelAndEveryGateStandsInFrontOfItsDeck() {
        ConfigurationSection gates = config.getConfigurationSection("fish-waters-gates.waters");
        assertNotNull(gates);
        for (Waters.Water water : waters) {
            ConfigurationSection lock = gates.getConfigurationSection(water.id());
            assertNotNull(lock, "level for " + water.id());
            int level = lock.getInt("level");
            assertTrue(level == 0 || level == 5 || level == 12 || level == 20 || level == 30, water.id() + " level " + level);
            if (level == 0) {
                continue;
            }
            double[] gate = LakeText.numbers(lock.getString("gate"), 3);
            double[] front = LakeText.numbers(lock.getString("front"), 3);
            double[] box = LakeText.numbers(lock.getString("box"), 4);
            assertNotNull(gate, water.id() + " gate");
            assertNotNull(front, water.id() + " front");
            assertNotNull(box, water.id() + " box");
            assertTrue(inFootprint(gate[0], gate[2]) && inFootprint(front[0], front[2]), water.id() + " gate in footprint");
            boolean frontInBox = front[0] >= box[0] && front[0] < box[2] + 1 && front[2] >= box[1] && front[2] < box[3] + 1;
            assertFalse(frontInBox, water.id() + ": the player is sent back outside the deck");
        }
        assertEquals("skywater-1", config.getString("fish-waters-gates.layout"));
    }

    @Test
    void theHigherLevelWinsWhereCirclesOverlap() {
        // the Sky Eye's circle reaches into the South Deep's: a cast there is the Eye's (level 30 over 20)
        Waters.Water eye = water("sky_eye");
        Waters.Water deep = water("south_deep");
        assertNotNull(eye);
        assertNotNull(deep);
        assertTrue(waters.indexOf(eye) < waters.indexOf(deep), "the Eye is looked up before the South Deep");
    }

    @Test
    void everyWaterHasFishAndTheLegendsLiveInTheEye() {
        for (Waters.Water water : waters) {
            boolean any = false;
            for (Species species : Species.values()) {
                any |= species.home(water) > 0.0d;
            }
            assertTrue(any, water.id() + " has fish");
        }
        Waters.Water eye = water("sky_eye");
        assertTrue(Species.GOLDSCALE_EMPEROR.home(eye) > 1.0d);
        assertTrue(Species.PALE_GHOST.home(eye) > 1.0d);
        assertEquals(0.0d, Species.GOLDSCALE_EMPEROR.home(water("lantern_cove")), "no legend in the harbour");
        assertEquals(0.0d, Species.GOLDSCALE_EMPEROR.home(null), "no legend in the open lake");
    }

    @Test
    void theStrandTableNamesRealWaters() {
        ConfigurationSection strand = config.getConfigurationSection("fish-strand");
        assertNotNull(strand);
        for (String step : List.of("reeds", "pier", "rim", "deep")) {
            for (String id : strand.getStringList(step + ".waters")) {
                assertNotNull(water(id), "fish-strand." + step + " water " + id);
            }
        }
        assertNotNull(water(strand.getString("eye.water")));
        for (String step : List.of("reeds", "cod-delivery", "pier", "rim", "deep", "trophy-delivery", "eye", "isle-done")) {
            assertTrue(strand.getInt(step + ".coins") > 0 && strand.getInt(step + ".xp") > 0, step + " pays");
        }
    }

    @Test
    void presetsLandingAndCircuitsInsideFootprint() {
        for (LakeRole role : LakeRole.values()) {
            ConfigurationSection preset = config.getConfigurationSection("isle-cast.presets." + role.id());
            assertNotNull(preset, "preset " + role.id());
            assertTrue(inFootprint(preset.getDouble("x"), preset.getDouble("z")), role.id());
        }
        ConfigurationSection landing = config.getConfigurationSection("fish-isle.landing");
        assertNotNull(landing);
        assertTrue(inFootprint(landing.getDouble("x"), landing.getDouble("z")));
        List<String> circuits = config.getStringList("lake-events.eldermaw.circuits");
        assertEquals(3, circuits.size());
        for (String raw : circuits) {
            double[] v = LakeText.numbers(raw, 3);
            assertNotNull(v);
            assertTrue(inFootprint(v[0] - v[2], v[1] - v[2]) && inFootprint(v[0] + v[2], v[1] + v[2]), raw);
        }
        assertEquals(6, config.getStringList("lake-events.bells").size());
    }

    @Test
    void rankCurveIsReachable() {
        for (int i = 1; i < AnglerLog.RANK_POINTS.length; i++) {
            assertTrue(AnglerLog.RANK_POINTS[i] > AnglerLog.RANK_POINTS[i - 1]);
        }
        assertTrue(AnglerLog.RANK_POINTS[AnglerLog.MAX_RANK] <= AnglerLog.maxPoints());
        assertEquals(0, AnglerLog.rankFor(0));
        assertEquals(AnglerLog.MAX_RANK, AnglerLog.rankFor(AnglerLog.maxPoints()));
    }

    @Test
    void trophyValuesClimbWithWeightAndRarity() {
        Species perch = Species.SILVER_PERCH;
        assertTrue(Trophies.value(perch, perch.maxKg()) > Trophies.value(perch, perch.minKg()));
        assertTrue(Trophies.value(Species.GOLDSCALE_EMPEROR, 25.0d) > Trophies.value(Species.MIRRORBACK_STURGEON, 70.0d));
        assertTrue(Trophies.isTrophy(Species.MIRRORBACK_STURGEON, 15.0d), "rares are always trophies");
        assertFalse(Trophies.isTrophy(perch, perch.minKg()));
        assertTrue(Trophies.isTrophy(perch, perch.maxKg()));
    }

    @Test
    void baitRecipesMakeSomething() {
        for (Bait bait : Bait.values()) {
            assertTrue(bait.charges() > 0, bait.id());
            assertFalse(bait.plain().isEmpty() && bait.custom().isEmpty(), bait.id() + " has ingredients");
            assertFalse(bait.effect().isEmpty(), bait.id());
        }
    }

}
