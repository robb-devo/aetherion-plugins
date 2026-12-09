package de.aetherion.quests.service;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.data.NPCDataStorage;
import de.aetherion.quests.npc.LivingNpcService;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.npc.QuestNPCRegistry;
import de.aetherion.quests.npc.QuestNpcAppearance;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class QuestNPCSpawnService {

    public QuestNPC spawnNPC(String npcId, Location location) {
        if (npcId == null || npcId.isEmpty() || location == null || location.getWorld() == null) {
            return null;
        }
        if (QuestNPCRegistry.getNPC(npcId) == null) {
            return null;
        }
        if (LivingNpcService.isLiving(npcId)) {
            return spawnLiving(npcId, location);
        }
        // Every quest NPC is a living FancyNpcs person: no profile means no body (never a villager).
        ensureUnique(npcId, location);
        return null;
    }

    private QuestNPC spawnLiving(String npcId, Location location) {
        return spawnLiving(npcId, location, true);
    }

    private QuestNPC spawnLiving(String npcId, Location location, boolean force) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        LivingNpcService living = plugin == null ? null : plugin.getLivingNpcService();
        QuestNPC npc = QuestNPCRegistry.getNPC(npcId);
        if (living == null || npc == null) {
            return null;
        }
        if (!living.available()) {
            if (plugin != null) {
                plugin.getLogger().warning("Cannot spawn living NPC without FancyNpcs: " + npcId);
            }
            return null;
        }
        // Living hosts are Fancy packet NPCs — always strip leftover villager copies.
        removeAllTagged(npcId);
        QuestNPC spawned = living.spawn(npc, location, force);
        if (spawned == null) {
            return null;
        }
        persist(spawned, location);
        refreshMarkers(npcId);
        return spawned;
    }

    /**
     * Remove the live entity only. Saved position in {@code npcs.yml} stays for reboot
     * restore. Mid-session, {@link #ensureAllUnique()} will not bring them back —
     * only {@link #restoreAllNPCs()} / place / death-guard does.
     */
    public boolean despawn(String npcId) {
        return unload(npcId);
    }

    /** Remove entity and wipe the saved position (forget this NPC placement). */
    public boolean forget(String npcId) {
        boolean removed = unload(npcId);
        AetherionQuests plugin = AetherionQuests.getInstance();
        boolean deleted = false;
        if (plugin != null && plugin.getNpcDataStorage() != null && npcId != null) {
            deleted = plugin.getNpcDataStorage().hasSavedNPC(npcId);
            plugin.getNpcDataStorage().deleteNPC(npcId);
        }
        return removed || deleted;
    }

    public boolean unload(String npcId) {
        if (npcId == null || npcId.isEmpty()) {
            return false;
        }
        QuestNPC npc = QuestNPCRegistry.getNPC(npcId);
        boolean removed = false;
        if (LivingNpcService.isLiving(npcId)) {
            AetherionQuests plugin = AetherionQuests.getInstance();
            LivingNpcService living = plugin == null ? null : plugin.getLivingNpcService();
            if (living != null) {
                removed = living.remove(npcId);
            }
        }
        removed = removeAllTagged(npcId) || removed;
        if (npc != null) {
            npc.setEntityId(null);
        }
        refreshMarkers(npcId);
        return npc != null || removed;
    }

    public boolean despawnEntity(Entity entity) {
        if (entity == null) {
            return false;
        }
        String npcId = QuestNpcAppearance.npcId(entity);
        if (npcId == null || npcId.isEmpty()) {
            QuestNPC npc = QuestNPCRegistry.getNPCByEntityId(entity.getUniqueId().toString());
            if (npc != null) {
                npcId = npc.getId();
            }
        }
        if (npcId == null || npcId.isEmpty()) {
            AetherionQuests plugin = AetherionQuests.getInstance();
            if (plugin != null && plugin.getMarkerManager() != null) {
                npcId = plugin.getMarkerManager().getNpcId(entity);
            }
        }
        if (npcId == null || npcId.isEmpty()) {
            return false;
        }
        return unload(npcId);
    }

    public QuestNPC restoreNPC(String npcId) {
        QuestNPC npc = QuestNPCRegistry.getNPC(npcId);
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (npc == null || plugin == null || plugin.getNpcDataStorage() == null) {
            return null;
        }
        Location location = plugin.getNpcDataStorage().getSavedLocation(npcId);
        if (location == null || location.getWorld() == null) {
            return null;
        }
        loadChunksAround(location);
        if (LivingNpcService.isLiving(npcId)) {
            return spawnLiving(npcId, location, false);
        }
        ensureUnique(npcId, location);
        return null;
    }

    public void restoreAllNPCs() {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null || plugin.getNpcDataStorage() == null) {
            return;
        }
        restoreMissingHubPositions(plugin.getNpcDataStorage());
        stripLeftoverVisuals();

        NPCDataStorage storage = plugin.getNpcDataStorage();
        LivingNpcService livingService = plugin.getLivingNpcService();
        if (livingService != null && !livingService.available()) {
            // no FancyNpcs here: no quest NPC can stand (never a villager host), so one line instead of two per NPC
            plugin.getLogger().info("Quest NPCs: FancyNpcs is not on this server, the saved NPCs stay unplaced.");
            return;
        }
        // NPCs saved in a world this server does not load (mmo-m carries a copy of the capital's list): one line,
        // not one warning each (2026-12-09 log read: ~60 "Could not restore" lines on every mmo-m start)
        java.util.Map<String, Integer> elsewhere = new java.util.TreeMap<>();
        for (QuestNPC npc : List.copyOf(QuestNPCRegistry.getAll().values())) {
            if (npc == null || npc.getId() == null || npc.getId().isEmpty()) {
                continue;
            }
            if (!storage.hasSavedNPC(npc.getId())) {
                continue;
            }
            String savedWorld = storage.getSavedWorldName(npc.getId());
            if (savedWorld != null && Bukkit.getWorld(savedWorld) == null) {
                elsewhere.merge(savedWorld, 1, Integer::sum);
                continue;
            }
            // Living FancyNpcs: never re-spawn if already visible (entityId sentinel is not enough).
            if (LivingNpcService.isLiving(npc.getId())) {
                LivingNpcService living = plugin.getLivingNpcService();
                if (living != null && living.isSpawned(npc.getId())) {
                    continue;
                }
            } else if (npc.getEntityId() != null) {
                Entity existing = Bukkit.getEntity(npc.getEntityId());
                if (existing != null && existing.isValid()) {
                    continue;
                }
            }
            npc.setEntityId(null);
            QuestNPC restored = restoreNPC(npc.getId());
            if (restored == null) {
                plugin.getLogger().warning("Could not restore quest NPC: " + npc.getId());
            } else {
                plugin.getLogger().info("Restored quest NPC: " + npc.getId());
            }
        }
        if (!elsewhere.isEmpty()) {
            plugin.getLogger().info("Quest NPCs saved in worlds this server does not load (left alone): " + elsewhere);
        }
    }

    public Entity ensureUnique(String npcId, Location target) {
        if (LivingNpcService.isLiving(npcId)) {
            AetherionQuests plugin = AetherionQuests.getInstance();
            LivingNpcService living = plugin == null ? null : plugin.getLivingNpcService();
            if (living != null && living.isMovementLocked(npcId)) {
                return null;
            }
            // Already visible — never recreate at npcs.yml home (that killed escorts).
            if (living != null && living.isSpawned(npcId)) {
                return null;
            }
            Location dest = target;
            if (dest == null || dest.getWorld() == null) {
                if (plugin != null && plugin.getNpcDataStorage() != null) {
                    dest = plugin.getNpcDataStorage().getSavedLocation(npcId);
                }
            }
            spawnLiving(npcId, dest, false);
            return null;
        }
        QuestNPC npc = QuestNPCRegistry.getNPC(npcId);
        if (npc == null) {
            return null;
        }
        // No living profile: never spawn a villager host (zero villagers). Old tagged bodies of this NPC go away.
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (removeAllTagged(npc.getId()) && plugin != null) {
            plugin.getLogger().warning("Removed the old villager body of quest NPC " + npc.getId()
                    + " (no living profile, so no person is placed).");
        }
        npc.setEntityId(null);
        return null;
    }

    /**
     * Deduplicate live entities only. Does <b>not</b> spawn missing NPCs from
     * {@code npcs.yml} — that is {@link #restoreAllNPCs()} on boot / explicit restore.
     * Otherwise {@code /questnpc remove} and mid-session unload would instantly come back.
     */
    public int ensureAllUnique() {
        Set<String> ids = new HashSet<>();
        AetherionQuests plugin = AetherionQuests.getInstance();
        LivingNpcService living = plugin == null ? null : plugin.getLivingNpcService();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : List.copyOf(world.getEntities())) {
                String id = QuestNpcAppearance.npcId(entity);
                if (id != null && QuestNPCRegistry.getNPC(id) != null) {
                    ids.add(QuestNPCRegistry.getNPC(id).getId());
                }
            }
        }
        if (living != null && living.available()) {
            for (QuestNPC npc : List.copyOf(QuestNPCRegistry.getAll().values())) {
                if (npc == null || npc.getId() == null || !LivingNpcService.isLiving(npc.getId())) {
                    continue;
                }
                if (living.isSpawned(npc.getId())) {
                    ids.add(npc.getId());
                }
            }
        }
        int kept = 0;
        for (String id : ids) {
            if (LivingNpcService.isLiving(id)) {
                ensureUnique(id, null);
                if (living != null && living.isSpawned(id)) {
                    kept++;
                }
                continue;
            }
            if (ensureUnique(id, null) != null) {
                kept++;
            }
        }
        return kept;
    }

    private void restoreMissingHubPositions(NPCDataStorage storage) {
        // Origin map: do not invent megamap coordinates. Place NPCs via /aquest npc …
        // npcs.yml is the source of truth after migrate.
    }

    private void saveIfMissing(NPCDataStorage storage, World world, String id, double x, double y, double z, float yaw) {
        QuestNPC npc = QuestNPCRegistry.getNPC(id);
        if (npc == null || storage.hasSavedNPC(id)) {
            return;
        }
        storage.saveNPC(npc, new Location(world, x, y, z, yaw, 0f));
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null) {
            plugin.getLogger().info("Seeded spawn position for quest NPC: " + id);
        }
    }

    private void stripLeftoverVisuals() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : List.copyOf(world.getEntities())) {
                if (entity instanceof ArmorStand && QuestNpcAppearance.npcId(entity) != null) {
                    QuestNpcAppearance.removeTree(entity);
                }
            }
        }
    }

    private boolean removeAllTagged(String npcId) {
        if (npcId == null || npcId.isEmpty()) {
            return false;
        }
        boolean removed = false;
        String id = npcId.toLowerCase(Locale.ROOT);
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : List.copyOf(world.getEntities())) {
                if (entity == null || entity.isDead()) {
                    continue;
                }
                String stored = QuestNpcAppearance.npcId(entity);
                if (stored != null && id.equalsIgnoreCase(stored)) {
                    QuestNpcAppearance.removeTree(entity);
                    removed = true;
                }
            }
        }
        return removed;
    }

    private void loadChunksAround(Location location) {
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        int chunkX = location.getBlockX() >> 4;
        int chunkZ = location.getBlockZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.getChunkAt(chunkX + dx, chunkZ + dz).load(true);
            }
        }
    }

    private void persist(QuestNPC npc, Location location) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin == null || plugin.getNpcDataStorage() == null || npc == null || location == null) {
            return;
        }
        plugin.getNpcDataStorage().saveNPC(npc, location);
    }

    private void refreshMarkers(String npcId) {
        AetherionQuests plugin = AetherionQuests.getInstance();
        if (plugin != null && plugin.getMarkerManager() != null) {
            plugin.getMarkerManager().refreshNpc(npcId);
        }
    }
}
