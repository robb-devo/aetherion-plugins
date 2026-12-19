package de.aetherion.items.world;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * No land animal on the main island but ours (Robb 2026-12-17): which kinds count, what a spawn's reason lets
 * through, and the {@code land-animals} block with its defaults.
 */
class LandAnimalsTest {

    private static final LandAnimals.Settings DEFAULTS = LandAnimals.Settings.read(null, null);

    @Test
    void landAnimalsAreTheAnimalsOutOfTheWater() {
        for (EntityType land : List.of(EntityType.COW, EntityType.SHEEP, EntityType.PIG, EntityType.CHICKEN,
                EntityType.RABBIT, EntityType.HORSE, EntityType.GOAT, EntityType.FOX, EntityType.BEE,
                EntityType.TURTLE, EntityType.FROG, EntityType.PARROT, EntityType.TRADER_LLAMA, EntityType.CAMEL)) {
            assertTrue(LandAnimals.Rules.landAnimal(land, DEFAULTS.waterKinds()), land.name());
        }
        // the sea's creatures stay vanilla; monsters, villagers and bats are someone else's business
        for (EntityType other : List.of(EntityType.AXOLOTL, EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.COD,
                EntityType.SALMON, EntityType.DOLPHIN, EntityType.TADPOLE, EntityType.ZOMBIE, EntityType.SPIDER,
                EntityType.VILLAGER, EntityType.WANDERING_TRADER, EntityType.BAT, EntityType.PLAYER)) {
            assertFalse(LandAnimals.Rules.landAnimal(other, DEFAULTS.waterKinds()), other.name());
        }
    }

    @Test
    void vanillaNeverBringsOneAndOurOwnCodeMustTagIt() {
        for (SpawnReason reason : List.of(SpawnReason.NATURAL, SpawnReason.CHUNK_GEN, SpawnReason.BREEDING,
                SpawnReason.EGG, SpawnReason.DISPENSE_EGG, SpawnReason.BEEHIVE, SpawnReason.JOCKEY,
                SpawnReason.SPAWNER, SpawnReason.SHEARED, SpawnReason.TRIAL_SPAWNER)) {
            assertEquals(LandAnimals.Rules.Gate.CANCEL, LandAnimals.Rules.gate(reason, false, false), reason.name());
        }
        assertEquals(LandAnimals.Rules.Gate.LATER, LandAnimals.Rules.gate(SpawnReason.CUSTOM, false, false));
        assertEquals(LandAnimals.Rules.Gate.LATER, LandAnimals.Rules.gate(SpawnReason.DEFAULT, false, false));
        assertEquals(LandAnimals.Rules.Gate.STAFF, LandAnimals.Rules.gate(SpawnReason.COMMAND, false, false));
        assertEquals(LandAnimals.Rules.Gate.STAFF, LandAnimals.Rules.gate(SpawnReason.SPAWNER_EGG, false, false));
    }

    @Test
    void oursAlwaysComeAndAZoneLetsOnlyVanillaSpawnsOfItsKinds() {
        for (SpawnReason reason : SpawnReason.values()) {
            assertEquals(LandAnimals.Rules.Gate.ALLOW, LandAnimals.Rules.gate(reason, true, false), reason.name());
        }
        assertEquals(LandAnimals.Rules.Gate.ALLOW, LandAnimals.Rules.gate(SpawnReason.NATURAL, false, true));
        assertEquals(LandAnimals.Rules.Gate.ALLOW, LandAnimals.Rules.gate(SpawnReason.CHUNK_GEN, false, true));
        assertEquals(LandAnimals.Rules.Gate.CANCEL, LandAnimals.Rules.gate(SpawnReason.BREEDING, false, true));
    }

    @Test
    void theTraderAndVillagesStayAway() {
        assertTrue(LandAnimals.Rules.vanillaVillager(EntityType.WANDERING_TRADER, SpawnReason.NATURAL));
        assertTrue(LandAnimals.Rules.vanillaVillager(EntityType.VILLAGER, SpawnReason.CHUNK_GEN));
        assertTrue(LandAnimals.Rules.vanillaVillager(EntityType.VILLAGER, SpawnReason.BREEDING));
        assertFalse(LandAnimals.Rules.vanillaVillager(EntityType.VILLAGER, SpawnReason.CUSTOM));
        assertFalse(LandAnimals.Rules.vanillaVillager(EntityType.COW, SpawnReason.NATURAL));
    }

    @Test
    void byDefaultEveryWorldButTheFreeOnesIsLockedAndOnlyThePensAndFarmingEventsKeepAnimals() {
        // Robb 2026-12-19: "keine tiere, NETZWERKWEIT. außer morningbell und / oder, spezifisch festgelegte areas"
        assertTrue(DEFAULTS.locks("world", true));
        assertTrue(DEFAULTS.locks("World", true));
        assertTrue(DEFAULTS.locks("world", false));
        assertTrue(DEFAULTS.locks("deep_undercroft", false));
        assertTrue(DEFAULTS.locks("aether_farm_island", false));
        assertFalse(DEFAULTS.locks("morningbell", true));
        assertFalse(DEFAULTS.locks("aether_islands", false));
        assertFalse(DEFAULTS.locks("aether_guilds", false));
        assertFalse(DEFAULTS.locks("isles_lobby", false));
        assertFalse(DEFAULTS.locks("aether_test_2", true));
        assertFalse(DEFAULTS.locks("aedun_f1_7", false));
        assertFalse(DEFAULTS.anchorZones(true));
        assertTrue(DEFAULTS.anchorZones(false));
        assertTrue(DEFAULTS.zones().isEmpty());
        assertTrue(DEFAULTS.keepers().contains(NamespacedKey.fromString("aetherionitems:pen")));
        assertEquals(LandAnimals.KEEPERS.size(), DEFAULTS.keepers().size());
    }

    @Test
    void theConfigNamesItsWorldsKeepersAndZones() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("land-animals.locked-worlds", List.of("World", "aether_farm_isle"));
        yaml.set("land-animals.keepers", List.of("aetherionitems:pen", "not a key"));
        yaml.set("land-animals.anchor-zones", true);
        yaml.set("land-animals.water-kinds", List.of("axolotl", "turtle"));
        yaml.set("land-animals.zones.meadow.world", "world");
        yaml.set("land-animals.zones.meadow.x", 10.0);
        yaml.set("land-animals.zones.meadow.z", -20.0);
        yaml.set("land-animals.zones.meadow.radius", 30.0);
        yaml.set("land-animals.zones.meadow.kinds", List.of("RABBIT", "no_such_animal"));
        yaml.set("land-animals.zones.broken.world", "world");
        LandAnimals.Settings settings = LandAnimals.Settings.read(yaml.getConfigurationSection("land-animals"), null);

        assertTrue(settings.locks("world", false));
        assertTrue(settings.locks("aether_farm_isle", false));
        assertFalse(settings.locks("aether_islands", true));
        assertEquals(List.of(NamespacedKey.fromString("aetherionitems:pen")), settings.keepers());
        assertTrue(settings.anchorZones(true));
        assertFalse(LandAnimals.Rules.landAnimal(EntityType.TURTLE, settings.waterKinds()));
        assertEquals(1, settings.zones().size());
        assertTrue(settings.zoneAllows("world", 10.0 + 29.0, -20.0, EntityType.RABBIT));
        assertFalse(settings.zoneAllows("world", 10.0 + 31.0, -20.0, EntityType.RABBIT));
        assertFalse(settings.zoneAllows("world", 10.0, -20.0, EntityType.COW));
        assertFalse(settings.zoneAllows("aether_islands", 10.0, -20.0, EntityType.RABBIT));

        YamlConfiguration none = new YamlConfiguration();
        none.set("land-animals.locked-worlds", List.of());
        assertFalse(LandAnimals.Settings.read(none.getConfigurationSection("land-animals"), null).locks("world", true));

        YamlConfiguration freed = new YamlConfiguration();
        freed.set("land-animals.free-worlds", List.of("Petting_Zoo"));
        LandAnimals.Settings withFree = LandAnimals.Settings.read(freed.getConfigurationSection("land-animals"), null);
        assertFalse(withFree.locks("petting_zoo", true));
        assertFalse(withFree.locks("morningbell", true));
        assertTrue(withFree.locks("world", true));
    }
}
