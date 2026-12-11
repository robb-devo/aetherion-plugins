package de.aetherion.items.gun;

import de.aetherion.core.AetherKeys;

import org.bukkit.entity.Animals;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/**
 * What a shot may hit: the same rule the boss weapons' abilities use (listener.TestPrototypeAbilities#isCombatTarget):
 * mobs and bosses, never players, pets, quest or dungeon NPCs or a set's minions.
 */
final class GunTargets {

    private GunTargets() {
    }

    static boolean is(Entity entity) {
        if (!(entity instanceof LivingEntity living) || entity instanceof Player || entity instanceof ArmorStand
                || living.isDead() || !living.isValid()) {
            return false;
        }
        var data = entity.getPersistentDataContainer();
        if (data.has(AetherKeys.PET_ENTITY, PersistentDataType.BYTE) || data.has(AetherKeys.QUEST_NPC)
                || data.has(AetherKeys.DUNGEON_NPC) || data.has(AetherKeys.SET_MINION, PersistentDataType.BYTE)) {
            return false;
        }
        if (data.has(AetherKeys.BOSS_ID, PersistentDataType.STRING)
                || data.has(AetherKeys.BOSS_MINION, PersistentDataType.STRING)) {
            return true;
        }
        return entity instanceof Animals || entity instanceof Enemy || entity instanceof Mob;
    }
}
