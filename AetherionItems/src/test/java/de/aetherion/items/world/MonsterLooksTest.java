package de.aetherion.items.world;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Who wears which body (Robb 2026-12-11: every monster in the style of the bosses), and that every body named here
 * is in BossEngine's catalog within the budget of parts a monster may cost.
 */
class MonsterLooksTest {

    private static final byte T1 = WildlifeLooks.TIER_NORMAL;
    private static final byte T2 = WildlifeLooks.TIER_STURDY;
    private static final byte T3 = WildlifeLooks.TIER_BRUTE;
    private static final byte T4 = WildlifeLooks.TIER_CRYPT;

    @Test
    void theBorderlandsFrontWearsTheWallsPatrol() {
        assertEquals("mob_hollow_patrolman", MonsterLooks.bodyFor(EntityType.ZOMBIE, MonsterLooks.Place.FRONT, T1));
        assertEquals("mob_hollow_patrolman", MonsterLooks.bodyFor(EntityType.HUSK, MonsterLooks.Place.FRONT, T1));
        assertEquals("mob_toll_slinger", MonsterLooks.bodyFor(EntityType.SKELETON, MonsterLooks.Place.FRONT, T1));
        assertEquals("mob_toll_slinger", MonsterLooks.bodyFor(EntityType.STRAY, MonsterLooks.Place.FRONT, T1));
        assertEquals("mob_wall_crawler", MonsterLooks.bodyFor(EntityType.SPIDER, MonsterLooks.Place.FRONT, T1));
        assertEquals("mob_lampwretch", MonsterLooks.bodyFor(EntityType.CREEPER, MonsterLooks.Place.FRONT, T1));
        assertEquals("mob_veil_choir", MonsterLooks.bodyFor(EntityType.WITCH, MonsterLooks.Place.FRONT, T1));
    }

    @Test
    void theDeepWasteBelongsToTheWardens() {
        for (EntityType melee : List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.VINDICATOR)) {
            assertEquals("mob_ash_warden", MonsterLooks.bodyFor(melee, MonsterLooks.Place.WASTE, T2));
            assertEquals("mob_ash_warden_t3", MonsterLooks.bodyFor(melee, MonsterLooks.Place.WASTE, T3));
        }
        for (EntityType ranged : List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.PILLAGER)) {
            assertEquals("mob_ash_warden", MonsterLooks.bodyFor(ranged, MonsterLooks.Place.WASTE, T2));
            assertEquals("mob_ash_warden_t3", MonsterLooks.bodyFor(ranged, MonsterLooks.Place.WASTE, T3));
        }
        assertEquals("mob_veil_choir", MonsterLooks.bodyFor(EntityType.WITCH, MonsterLooks.Place.WASTE, T2));
        assertEquals("mob_wall_crawler", MonsterLooks.bodyFor(EntityType.SPIDER, MonsterLooks.Place.WASTE, T3));
    }

    @Test
    void theCryptTheMineTheSeaAndTheGraveHaveTheirOwn() {
        assertEquals("mob_crypt_sexton", MonsterLooks.bodyFor(EntityType.ZOMBIE, MonsterLooks.Place.CRYPT, T4));
        assertEquals("mob_bone_reliquary", MonsterLooks.bodyFor(EntityType.SKELETON, MonsterLooks.Place.CRYPT, T4));
        assertEquals("mob_bone_reliquary", MonsterLooks.bodyFor(EntityType.WITCH, MonsterLooks.Place.CRYPT, T4));
        assertEquals("mob_lost_collier", MonsterLooks.bodyFor(EntityType.ZOMBIE, MonsterLooks.Place.MINE, T1));
        assertEquals("mob_lost_collier", MonsterLooks.bodyFor(EntityType.HUSK, MonsterLooks.Place.MINE, T1));
        assertEquals("mob_slag_tosser", MonsterLooks.bodyFor(EntityType.SKELETON, MonsterLooks.Place.MINE, T1));
        assertEquals("mob_dock_dredger", MonsterLooks.bodyFor(EntityType.DROWNED, MonsterLooks.Place.SEA, T1));
        assertEquals("mob_dock_dredger_deep", MonsterLooks.bodyFor(EntityType.DROWNED, MonsterLooks.Place.SEA_DEEP, T1));
        assertEquals("mob_current_wretch", MonsterLooks.bodyFor(EntityType.GUARDIAN, MonsterLooks.Place.SEA, T1));
        assertEquals("mob_restless_sleeper", MonsterLooks.bodyFor(EntityType.ZOMBIE, MonsterLooks.Place.GRAVE, T1));
    }

    @Test
    void animalsKeepTheirLook() {
        for (EntityType animal : List.of(EntityType.COW, EntityType.SHEEP, EntityType.WOLF, EntityType.CHICKEN)) {
            assertNull(MonsterLooks.bodyFor(animal, MonsterLooks.Place.FRONT, T1), animal.name());
        }
    }

    @Test
    void theRangedThrowTheirOwnShot() {
        assertEquals("mob_shot_stone", MonsterLooks.shotOf("mob_toll_slinger"));
        assertEquals("mob_shot_spike", MonsterLooks.shotOf("mob_ash_warden"));
        assertEquals("mob_shot_spike", MonsterLooks.shotOf("mob_ash_warden_t3"));
        assertEquals("mob_shot_bone", MonsterLooks.shotOf("mob_bone_reliquary"));
        assertEquals("mob_shot_slag", MonsterLooks.shotOf("mob_slag_tosser"));
        assertEquals("mob_shot_lure", MonsterLooks.shotOf("mob_current_wretch"));
        assertEquals("mob_shot_orb", MonsterLooks.shotOf("mob_veil_choir"));
    }

    @Test
    void thePlateSaysTheBodysName() {
        assertEquals("§7Hollow Patrolman", MonsterLooks.title("mob_hollow_patrolman", T1));
        assertEquals("§6Sturdy Ash Warden", MonsterLooks.title("mob_ash_warden", T2));
        assertEquals("§cAsh Warden Captain", MonsterLooks.title("mob_ash_warden_t3", T3));
        assertEquals("§5Crypt Sexton", MonsterLooks.title("mob_crypt_sexton", T4));
        assertNull(MonsterLooks.title("mob_shot_stone", T1));
    }

    @Test
    void everyBodyIsInTheCatalogAndCheap() throws Exception {
        Path catalog = Path.of("..", "BossEngine", "src", "main", "resources", "boss-bodies.json");
        JsonObject bodies;
        try (Reader in = Files.newBufferedReader(catalog, StandardCharsets.UTF_8)) {
            bodies = JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("bodies");
        }
        List<String> monsters = List.of("mob_hollow_patrolman", "mob_toll_slinger", "mob_wall_crawler", "mob_lampwretch",
                "mob_ash_warden", "mob_ash_warden_t3", "mob_veil_choir", "mob_crypt_sexton", "mob_bone_reliquary",
                "mob_lost_collier", "mob_slag_tosser", "mob_dock_dredger", "mob_dock_dredger_deep", "mob_current_wretch",
                "mob_restless_sleeper");
        for (String id : monsters) {
            JsonObject body = bodies.getAsJsonObject(id);
            assertNotNull(body, id + " is not in boss-bodies.json");
            int parts = body.getAsJsonArray("parts").size();
            assertTrue(parts >= 3 && parts <= 9, id + " has " + parts + " parts (a monster may cost 9)");
            assertNotNull(MonsterLooks.title(id, T1), id + " has no name for its plate");
        }
        for (String shot : List.of("mob_shot_stone", "mob_shot_orb", "mob_shot_bone", "mob_shot_slag", "mob_shot_spike",
                "mob_shot_lure")) {
            JsonObject body = bodies.getAsJsonObject(shot);
            assertNotNull(body, shot + " is not in boss-bodies.json");
            assertEquals(1, body.getAsJsonArray("parts").size(), shot);
            assertEquals("shot", body.getAsJsonArray("parts").get(0).getAsJsonObject().get("n").getAsString(), shot);
            int cmd = body.getAsJsonArray("parts").get(0).getAsJsonObject().get("cmd").getAsInt();
            assertTrue(cmd >= 12001 && cmd <= 12600, shot + " code " + cmd + " is outside the monsters' range");
        }
    }
}
