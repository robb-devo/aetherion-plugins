package de.aetherion.items.gun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * gun.yml is the one place the Lullbreaker's numbers live: the file in the jar and the fallbacks in the code say
 * the same, and the few sums the code makes of them hold.
 */
class GunConfigTest {

    private static GunConfig shipped() throws Exception {
        try (Reader in = new InputStreamReader(GunConfigTest.class.getResourceAsStream("/gun.yml"), StandardCharsets.UTF_8)) {
            return new GunConfig(YamlConfiguration.loadConfiguration(in));
        }
    }

    @Test
    void theFileInTheJarAndTheFallbacksAgree() throws Exception {
        GunConfig file = shipped();
        GunConfig bare = new GunConfig(new YamlConfiguration());
        for (java.lang.reflect.Field field : GunConfig.class.getFields()) {
            assertEquals(field.get(bare), field.get(file), field.getName());
        }
    }

    @Test
    void pelletsLoseDamageWithDistanceButNeverAll() throws Exception {
        GunConfig c = shipped();
        assertEquals(1.0, c.falloff(0.0), 1.0E-9);
        assertEquals(1.0, c.falloff(c.falloffFrom), 1.0E-9);
        assertEquals(c.falloffFloor, c.falloff(c.scatterRange), 1.0E-9);
        assertEquals(c.falloffFloor, c.falloff(c.scatterRange * 3), 1.0E-9);
        assertTrue(c.falloff((c.falloffFrom + c.scatterRange) / 2.0) < 1.0);
    }

    /** With the hidden Haste (half again as fast) the hip gun's swing recharges in exactly the pump's time. */
    @Test
    void theHipGunsSwingIsThePump() throws Exception {
        GunConfig c = shipped();
        double haste = c.hideSwing ? 1.5 : 1.0;
        double perSecond = (4.0 + GunLook.attackSpeed(GunLook.Variant.HIP, c)) * haste;
        assertEquals(c.scatterCooldown, 20.0 / perSecond, 1.0E-6);
        // at the eye and open the swing is back within a tick: the gun never dips there
        assertTrue((4.0 + GunLook.attackSpeed(GunLook.Variant.AIM, c)) * haste >= 20.0);
        assertTrue((4.0 + GunLook.attackSpeed(GunLook.Variant.OPEN, c)) * haste >= 20.0);
    }

    /** The whole cone at arm's length is worth more than a rifle shot's half and less than a locked one. */
    @Test
    void theTwoBarrelsKeepTheirPlaces() throws Exception {
        GunConfig c = shipped();
        double cone = c.pellets * c.pelletShare;
        assertTrue(cone > c.rifleShare * 0.5 && cone < c.rifleShare * (1.0 + c.critDamage / 100.0));
        assertTrue(c.scatterRange < c.rifleRange);
        assertTrue(c.scatterCooldown < c.rifleCooldown);
    }

    @Test
    void theZoomIsWhatTheClientMakesOfTheTwoSpeeds() {
        for (double zoom : new double[] {1.5, 2.0, 3.0, 4.0, 6.0}) {
            for (double speed : new double[] {0.1, 0.055, 0.136}) {
                float walking = GunZoom.walkingSpeed(speed, zoom);
                assertEquals(1.0 / zoom, GunZoom.factor(speed, walking), 0.002, "zoom " + zoom + " at speed " + speed);
            }
        }
    }
}
