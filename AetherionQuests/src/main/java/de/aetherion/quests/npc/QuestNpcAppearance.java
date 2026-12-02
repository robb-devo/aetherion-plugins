package de.aetherion.quests.npc;

import de.aetherion.core.AetherKeys;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * Tags and cleanup for quest NPC entities. Every quest NPC is a living FancyNpcs person
 * ({@link LivingNpcService}); entities tagged here are only holograms and the villager hosts
 * of older builds, which are silenced and removed — no villager is ever spawned.
 */
public final class QuestNpcAppearance {

    private QuestNpcAppearance() {
    }

    public static NamespacedKey npcKey() {
        return AetherKeys.QUEST_NPC;
    }

    public static NamespacedKey visualKey() {
        return new NamespacedKey(plugin(), "quest_npc_visual");
    }

    public static boolean isVisual(Entity entity) {
        return entity != null
                && entity.getPersistentDataContainer().has(visualKey(), PersistentDataType.BYTE);
    }

    public static String npcId(Entity entity) {
        if (entity == null) {
            return null;
        }
        return entity.getPersistentDataContainer().get(npcKey(), PersistentDataType.STRING);
    }

    public static void silenceLiving(LivingEntity living) {
        if (living == null) {
            return;
        }
        living.setSilent(true);
        living.setInvulnerable(true);
        living.setCollidable(false);
        living.setCanPickupItems(false);
        living.setCustomNameVisible(false);
        NpcNametags.hide(living);
        if (living instanceof Mob mob) {
            mob.setAware(false);
            mob.setAI(false);
        }
    }

    public static void tagNpc(Entity entity, String npcId) {
        if (entity == null || npcId == null || npcId.isBlank()) {
            return;
        }
        entity.getPersistentDataContainer().set(npcKey(), PersistentDataType.STRING, npcId.toLowerCase());
    }

    public static void removeTree(Entity entity) {
        if (entity == null) {
            return;
        }
        for (Entity passenger : List.copyOf(entity.getPassengers())) {
            removeTree(passenger);
        }
        Entity vehicle = entity.getVehicle();
        if (vehicle != null) {
            vehicle.removePassenger(entity);
        }
        entity.remove();
    }

    private static JavaPlugin plugin() {
        return JavaPlugin.getProvidingPlugin(QuestNpcAppearance.class);
    }
}
