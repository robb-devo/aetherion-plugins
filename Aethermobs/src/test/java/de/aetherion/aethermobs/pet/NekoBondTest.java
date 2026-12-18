package de.aetherion.aethermobs.pet;

import de.aetherion.aethermobs.model.PetVariant;
import de.aetherion.items.model.Rarity;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Neko exists for Robb and Nicki only, is in no list, and gives a sane bonus on all stats. */
class NekoBondTest {

    /** The real two ids live only as hashes; the test checks a stranger is refused and the hashing is stable. */

    private static PetInstance neko() {
        PetDefinition definition = new PetFactory().createNeko();
        PetInstance pet = new PetInstance(definition, NekoBond.RARITY, PetVariant.NORMAL);
        pet.getStats().setCoreValue(12.3);
        return pet;
    }

    @Test
    void strangersAreNotBound() {
        for (int i = 0; i < 50; i++) {
            assertFalse(NekoBond.allowed(UUID.randomUUID()));
        }
        assertFalse(NekoBond.allowed((UUID) null));
        UUID any = UUID.fromString("00000000-0000-0000-0000-000000000001");
        assertEquals(64, NekoBond.hash(any).length());
        assertEquals(NekoBond.hash(any), NekoBond.hash(UUID.fromString(any.toString())));
    }

    @Test
    void nobodyElseCanHoldOrEquipHer() {
        PlayerPetCollection stranger = new PlayerPetCollection(UUID.randomUUID());
        PetInstance pet = neko();
        stranger.addPet(pet);
        assertFalse(stranger.contains(pet));
        assertFalse(stranger.equipPet(pet));

        PetInstance cat = new PetInstance(new PetFactory().createCat(), Rarity.COMMON, PetVariant.NORMAL);
        stranger.addPet(cat);
        assertTrue(stranger.contains(cat));
    }

    @Test
    void sheLoadsButIsInNoList() {
        PetRegistry registry = new PetRegistry();
        PetFactory factory = new PetFactory();
        registry.register(factory.createCat());
        PetDefinition definition = factory.createNeko();
        registry.registerHidden(definition);
        assertSame(definition, registry.get("neko"));
        assertSame(definition, registry.get("NEKO"));
        assertFalse(registry.getAll().contains(definition));
        assertEquals(1, registry.getAll().size());
    }

    @Test
    void sheIsNekoNotACat() {
        PetInstance pet = neko();
        assertEquals("Neko", pet.getDefinition().getDisplayName());
        assertEquals("Neko", NekoBond.label(pet, "Mythic"));
        assertEquals("Mythic", NekoBond.label(null, "Mythic"));
        assertEquals(Rarity.MYTHIC, pet.getRarity());
        assertTrue(pet.getDefinition().isEverywhereAura());
        assertFalse(pet.getDefinition().isDungeonPet());
        assertEquals(0.0, pet.getDefinition().getSpawnWeight());
    }

    @Test
    void auraIsAboutTwelveToTwentyFivePercent() {
        PetInstance pet = neko();
        PetRarityConfig band = pet.getDefinition().getRarityConfig(NekoBond.RARITY);
        assertNotNull(band);
        assertTrue(band.getCoreMin() >= 10.0 && band.getCoreMax() <= 13.0, band.getCoreMin() + ".." + band.getCoreMax());
        double atOne = pet.getStats().getScaledCoreValue(1);
        double atHundred = pet.getStats().getScaledCoreValue(100);
        assertTrue(atOne >= 10.0 && atOne <= 13.0, "L1 " + atOne);
        assertTrue(atHundred >= 22.0 && atHundred <= 25.5, "L100 " + atHundred);
    }
}
