package de.aetherion.quests.npc;

import de.aetherion.core.npc.FancyNpcFacade;
import de.aetherion.quests.AetherionQuests;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Packet NPCs via FancyNpcs — player model, turn-to-player (short range), no glow.
 */
public final class LivingNpcService {

    private static final String FANCY_PREFIX = "ae_living_";
    private static final int LOOK_RADIUS = 5;
    /** Packet visibility — high enough that hub pop-in mostly disappears. */
    private static final int DEFAULT_VISIBILITY_DISTANCE = 96;

    private final Map<String, UUID> sentinels = new ConcurrentHashMap<>();
    private final Map<String, String> fancyNames = new ConcurrentHashMap<>();
    /**
     * Unspawned living NPCs (unplaced cast, other servers' cast) used to cost a reflective scan of
     * every FancyNpc on each social tick. A miss is remembered for a few seconds; the cheap by-name
     * lookups still run, so a freshly spawned NPC is found on the next pass.
     */
    private final Map<String, Long> fancyMiss = new ConcurrentHashMap<>();
    /** Living NPCs currently mid-escort / scripted walk — do not snap home. */
    private final Set<String> movementLocked = ConcurrentHashMap.newKeySet();
    private final AetherionQuests plugin;

    public LivingNpcService(AetherionQuests plugin) {
        this.plugin = plugin;
        extractBundledSkins();
    }

    public static boolean isLiving(String npcId) {
        return LivingNpcProfile.isLiving(npcId);
    }

    public boolean available() {
        return FancyNpcFacade.isAvailable();
    }

    /** Hub living hosts stay far-visible; do not lower this toward forage defaults. */
    public int visibilityDistance() {
        return Math.max(16, plugin.getConfig().getInt("living-npc-visibility-distance", DEFAULT_VISIBILITY_DISTANCE));
    }

    public boolean isSpawned(String npcId) {
        return findFancy(npcId) != null;
    }

    /** While locked, guards must not teleport this NPC back to npcs.yml. */
    public void setMovementLocked(String npcId, boolean locked) {
        if (npcId == null || npcId.isBlank()) {
            return;
        }
        String key = npcId.toLowerCase(Locale.ROOT);
        if (locked) {
            movementLocked.add(key);
        } else {
            movementLocked.remove(key);
        }
    }

    public boolean isMovementLocked(String npcId) {
        return npcId != null && movementLocked.contains(npcId.toLowerCase(Locale.ROOT));
    }

    public Location locationOf(String npcId) {
        if (!isLiving(npcId) || !available()) {
            return null;
        }
        Object npc = findFancy(npcId);
        if (npc == null) {
            return null;
        }
        try {
            return FancyNpcFacade.locationOf(npc);
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Living NPC location failed: " + ex.getMessage());
            return null;
        }
    }

    /** Instantly move a living FancyNPC (used for interpolated walks). */
    public boolean moveTo(String npcId, Location location) {
        if (location == null || location.getWorld() == null || !isLiving(npcId) || !available()) {
            return false;
        }
        Object npc = findFancy(npcId);
        if (npc == null) {
            return false;
        }
        try {
            Object data = FancyNpcFacade.data(npc);
            if (data == null) {
                return false;
            }
            FancyNpcFacade.setLocation(data, location.clone());
            // CRITICAL: moveForAll() without args uses isSwingArmOnUpdate() → bottle spam.
            // Always pass false so the NPC walks without punching.
            pushMove(npc, false);
            return true;
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Living NPC moveTo failed: " + ex.getMessage());
            return false;
        }
    }

    /**
     * One arm swing seen by the players the NPC is spawned for: FancyNpcs' own move (a teleport to where it stands, its
     * head, the swing), three small packets. {@code updateForAll(true)} did the same with the whole NPC sent again
     * (team, equipment, metadata) at every stroke of a hammer.
     */
    public boolean swingArm(String npcId) {
        Object npc = fancy(npcId);
        if (npc == null) {
            return false;
        }
        try {
            pushMove(npc, true);
            return true;
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }

    /**
     * Round islewalk (2026-12-18, Robb: "Efficient: only for players in range"): FancyNpcs' {@code moveForAll} sends
     * the teleport and the head rotation to every player online, in any world and at any distance, at every step of a
     * walk. Only the players it is spawned for (FancyNpcs' own visibility map, filled by its visibility distance) get
     * them now; a player who comes near later is sent the NPC where it then stands by FancyNpcs' spawn. A FancyNpcs
     * without the map or the per-player move falls back to {@code moveForAll}.
     */
    private void pushMove(Object npc, boolean swing) throws ReflectiveOperationException {
        Map<?, ?> seen = visibleTo(npc);
        Method move = seen == null ? null : moveMethod(npc.getClass());
        if (seen == null || move == null) {
            FancyNpcFacade.moveForAll(npc, swing);
            return;
        }
        for (Map.Entry<?, ?> e : seen.entrySet()) {
            if (!(e.getKey() instanceof UUID id) || !Boolean.TRUE.equals(e.getValue())) {
                continue;
            }
            org.bukkit.entity.Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                move.invoke(npc, p, swing);
            }
        }
    }

    private static final Map<Class<?>, Method> MOVES = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> SEEN = new ConcurrentHashMap<>();
    private static final Method NONE;

    static {
        try {
            NONE = Object.class.getMethod("hashCode");
        } catch (NoSuchMethodException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static Method moveMethod(Class<?> type) {
        Method m = MOVES.computeIfAbsent(type, t -> {
            try {
                return t.getMethod("move", org.bukkit.entity.Player.class, boolean.class);
            } catch (NoSuchMethodException ex) {
                return NONE;
            }
        });
        return m == NONE ? null : m;
    }

    private static Map<?, ?> visibleTo(Object npc) {
        Method m = SEEN.computeIfAbsent(npc.getClass(), t -> {
            try {
                return t.getMethod("getIsVisibleForPlayer");
            } catch (NoSuchMethodException ex) {
                return NONE;
            }
        });
        if (m == NONE) {
            return null;
        }
        try {
            return m.invoke(npc) instanceof Map<?, ?> map ? map : null;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    /**
     * Scripted ground walk for FancyNPC (direct — no cross-plugin reflection).
     * Empty hand + no arm swing. Calls {@code onArrive} at the target, then returns home
     * after {@code homeDelayTicks}.
     */
    public boolean scriptWalk(String npcId, Location target, double speed, long homeDelayTicks, Runnable onArrive) {
        return target != null && scriptWalk(npcId, java.util.List.of(target), speed, homeDelayTicks, onArrive);
    }

    /** The same walk along a way of several points (round a wall, through a gate); the last one is where it ends. */
    public boolean scriptWalk(String npcId, java.util.List<Location> way, double speed, long homeDelayTicks, Runnable onArrive) {
        if (npcId == null || way == null || way.isEmpty() || way.get(0).getWorld() == null || onArrive == null) {
            return false;
        }
        final java.util.Deque<Location> ahead = new java.util.ArrayDeque<>(way);
        if (!isLiving(npcId) || !available() || findFancy(npcId) == null) {
            plugin.getLogger().warning("scriptWalk: FancyNPC missing for " + npcId);
            return false;
        }
        Location start = locationOf(npcId);
        if (start == null) {
            start = way.get(way.size() - 1).clone();
        }
        setMovementLocked(npcId, true);
        setTurnToPlayer(npcId, false);
        setMainHand(npcId, null);

        final Location home = start.clone();
        final Location[] leg = { ahead.poll().clone() };
        final Location[] cursor = { plantFeet(start.clone(), start.getY()) };
        moveTo(npcId, cursor[0]);
        followName(npcId, cursor[0]);

        double arrive = 1.8;
        long homeDelay = Math.max(40L, homeDelayTicks);
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            Location now = cursor[0];
            Location goal = leg[0];
            double dx = goal.getX() - now.getX();
            double dz = goal.getZ() - now.getZ();
            if (!ahead.isEmpty() && dx * dx + dz * dz <= 0.36) {
                leg[0] = ahead.poll().clone();
                return;
            }
            if (ahead.isEmpty() && dx * dx + dz * dz <= arrive * arrive) {
                Location at = plantFeet(goal, goal.getY());
                at.setYaw(yawTo(now, goal));
                at.setPitch(0f);
                moveTo(npcId, at);
                followName(npcId, at);
                task.cancel();
                try {
                    onArrive.run();
                } finally {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        moveTo(npcId, plantFeet(home, home.getY()));
                        followName(npcId, home);
                        setMainHand(npcId, new ItemStack(org.bukkit.Material.GLASS_BOTTLE));
                        setTurnToPlayer(npcId, true);
                        setMovementLocked(npcId, false);
                    }, homeDelay);
                }
                return;
            }
            double len = Math.sqrt(dx * dx + dz * dz);
            Location next = now.clone().add((dx / len) * speed, 0, (dz / len) * speed);
            next = plantFeet(next, now.getY());
            next.setYaw(yawTo(now, goal));
            next.setPitch(0f);
            cursor[0] = next;
            if (!moveTo(npcId, next)) {
                plugin.getLogger().warning("scriptWalk moveTo failed for " + npcId);
            } else {
                followName(npcId, next);
            }
        }, 1L, 1L);
        return true;
    }

    /** Keep the TextDisplay nametag glued to the FancyNPC during scripted walks. */
    void followName(String npcId, Location feet) {
        if (feet == null) {
            return;
        }
        try {
            de.aetherion.quests.ui.QuestMarkerManager markers = plugin.getMarkerManager();
            if (markers != null) {
                markers.followLivingName(npcId, feet);
            }
        } catch (RuntimeException ignored) {
        }
    }

    static Location plantFeet(Location at, double preferY) {
        org.bukkit.World world = at.getWorld();
        if (world == null) {
            return at.clone();
        }
        int x = at.getBlockX();
        int z = at.getBlockZ();
        int prefer = (int) Math.floor(preferY);
        int min = Math.max(world.getMinHeight() + 1, prefer - 8);
        int maxSolid = Math.min(world.getMaxHeight() - 3, prefer);
        Double bestFeet = null;
        double bestDelta = Double.MAX_VALUE;
        for (int solidY = maxSolid; solidY >= min; solidY--) {
            if (!world.getBlockAt(x, solidY, z).getType().isSolid()) {
                continue;
            }
            org.bukkit.Material a = world.getBlockAt(x, solidY + 1, z).getType();
            org.bukkit.Material b = world.getBlockAt(x, solidY + 2, z).getType();
            if (a.isSolid() || b.isSolid()) {
                continue;
            }
            double feet = solidY + 1.0;
            if (feet - preferY > 1.05) {
                continue;
            }
            double delta = Math.abs(feet - preferY);
            if (delta < bestDelta) {
                bestDelta = delta;
                bestFeet = feet;
            }
        }
        Location out = at.clone();
        out.setY(bestFeet != null ? bestFeet : preferY);
        out.setPitch(0f);
        return out;
    }

    private static float yawTo(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** Temporarily clear / restore mainhand (stops bottle swing during walks). */
    public void setMainHand(String npcId, ItemStack item) {
        setHand(npcId, "MAINHAND", item);
    }

    /** What it holds in its left hand (a caulking iron under the mallet); null empties it. */
    public void setOffHand(String npcId, ItemStack item) {
        setHand(npcId, "OFFHAND", item);
    }

    private void setHand(String npcId, String hand, ItemStack item) {
        if (!isLiving(npcId) || !available()) {
            return;
        }
        Object npc = findFancy(npcId);
        if (npc == null) {
            return;
        }
        try {
            Object data = FancyNpcFacade.data(npc);
            if (data == null) {
                return;
            }
            Class<?> slotClass = FancyNpcFacade.equipmentSlotClass();
            Object slot = FancyNpcFacade.equipmentSlot(hand);
            ItemStack use = item == null ? new ItemStack(org.bukkit.Material.AIR) : item.clone();
            data.getClass().getMethod("addEquipment", slotClass, ItemStack.class).invoke(data, slot, use);
            FancyNpcFacade.updateForAll(npc, false);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            plugin.getLogger().warning("Living NPC " + hand + " failed: " + ex.getMessage());
        }
    }

    public void setTurnToPlayer(String npcId, boolean enabled) {
        if (!isLiving(npcId) || !available()) {
            return;
        }
        Object npc = findFancy(npcId);
        if (npc == null) {
            return;
        }
        try {
            Object data = FancyNpcFacade.data(npc);
            if (data == null) {
                return;
            }
            FancyNpcFacade.invoke(data, "setTurnToPlayer", boolean.class, enabled);
            FancyNpcFacade.invokeQuiet(npc, "updateForAll", boolean.class, false);
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Living NPC turnToPlayer failed: " + ex.getMessage());
        }
    }

    public UUID sentinelId(String npcId) {
        if (npcId == null || npcId.isBlank()) {
            return null;
        }
        String key = npcId.toLowerCase(Locale.ROOT);
        return sentinels.computeIfAbsent(
                key,
                id -> UUID.nameUUIDFromBytes(("aetherion-living:" + id).getBytes())
        );
    }

    /**
     * @param force when false, skip recreate if already present near {@code location}
     */
    public QuestNPC spawn(QuestNPC questNpc, Location location, boolean force) {
        if (questNpc == null || location == null || location.getWorld() == null) {
            return null;
        }
        if (!isLiving(questNpc.getId())) {
            return null;
        }
        if (!available()) {
            plugin.getLogger().warning("FancyNpcs missing — cannot spawn living NPC: " + questNpc.getId());
            return null;
        }

        String key = questNpc.getId().toLowerCase(Locale.ROOT);
        if (isMovementLocked(key)) {
            // Escort / scripted walk in progress — leave the FancyNPC alone.
            questNpc.setEntityId(sentinelId(key));
            QuestNPCRegistry.registerNPC(questNpc);
            return questNpc;
        }
        if (!force && isSpawned(key)) {
            Location current = locationOf(key);
            if (current != null
                    && current.getWorld() != null
                    && current.getWorld().equals(location.getWorld())
                    && current.distanceSquared(location) <= 0.25) {
                questNpc.setEntityId(sentinelId(key));
                QuestNPCRegistry.registerNPC(questNpc);
                LivingNpcAtmosphere.onSpawned(questNpc.getId(), location.clone());
                LivingNpcLife.onSpawned(questNpc.getId(), location.clone());
                Object existing = findFancy(key);
                if (existing != null) {
                    refreshCastSkin(existing, key);
                    scheduleMojangSkin(existing, key);
                }
                return questNpc;
            }
        }

        remove(questNpc.getId());

        try {
            String fancyName = fancyName(questNpc.getId());
            UUID creator = new UUID(0L, 0L);

            Object data = FancyNpcFacade.createNpcData(fancyName, creator, location.clone());

            FancyNpcFacade.invoke(data, "setDisplayName", String.class, "<empty>");
            FancyNpcFacade.invoke(data, "setType", EntityType.class, EntityType.PLAYER);
            FancyNpcFacade.invoke(data, "setShowInTab", boolean.class, false);
            FancyNpcFacade.invoke(data, "setCollidable", boolean.class, false);
            FancyNpcFacade.invoke(data, "setGlowing", boolean.class, false);
            FancyNpcFacade.invoke(data, "setTurnToPlayer", boolean.class, true);
            FancyNpcFacade.invoke(data, "setTurnToPlayerDistance", int.class, LOOK_RADIUS);
            FancyNpcFacade.applyVisibility(data, visibilityDistance());
            FancyNpcFacade.invoke(data, "setInteractionCooldown", float.class, 0.5f);
            FancyNpcFacade.invoke(data, "setSpawnEntity", boolean.class, true);
            // Anonymous cast skin (painted for Aetherion, signed via FancyNpcs/MineSkin, cached).
            // Until it is signed the NPC keeps the dyed-leather outfit on a default body.
            boolean skinned = applyCastSkin(data, questNpc.getId());
            applyGear(data, questNpc.getId(), skinned);

            Object fancy = FancyNpcFacade.adapt(data);
            FancyNpcFacade.setSaveToFile(fancy, false);
            FancyNpcFacade.create(fancy);

            Object manager = FancyNpcFacade.manager();
            FancyNpcFacade.register(manager, fancy);
            FancyNpcFacade.spawnForAll(fancy);

            scheduleMojangSkin(fancy, questNpc.getId());

            fancyNames.put(key, fancyName);
            questNpc.setEntityId(sentinelId(questNpc.getId()));
            QuestNPCRegistry.registerNPC(questNpc);
            LivingNpcAtmosphere.onSpawned(questNpc.getId(), location.clone());
            LivingNpcLife.onSpawned(questNpc.getId(), location.clone());
            return questNpc;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            Throwable root = ex;
            while (root.getCause() != null && root.getCause() != root) {
                root = root.getCause();
            }
            plugin.getLogger().severe(
                    "Failed to spawn living NPC " + questNpc.getId() + ": "
                            + root.getClass().getSimpleName() + " — " + root.getMessage()
            );
            root.printStackTrace();
            return null;
        }
    }

    public boolean remove(String npcId) {
        if (npcId == null || npcId.isBlank() || !available()) {
            return false;
        }
        String key = npcId.toLowerCase(Locale.ROOT);
        Object existing = findFancy(npcId);
        boolean removed = false;
        try {
            if (existing != null) {
                FancyNpcFacade.removeForAll(existing);
                Object manager = FancyNpcFacade.manager();
                FancyNpcFacade.unregister(manager, existing);
                removed = true;
            }
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Living NPC remove failed: " + ex.getMessage());
        }
        fancyNames.remove(key);
        LivingNpcAtmosphere.onRemoved(npcId);
        LivingNpcLife.onRemoved(npcId);
        QuestNPC questNpc = QuestNPCRegistry.getNPC(npcId);
        if (questNpc != null && isLiving(npcId)) {
            questNpc.setEntityId(null);
        }
        return removed;
    }

    public String questIdFromFancyName(String fancyName) {
        if (fancyName == null || !fancyName.startsWith(FANCY_PREFIX)) {
            return null;
        }
        String id = fancyName.substring(FANCY_PREFIX.length());
        return isLiving(id) ? id : null;
    }

    private static final java.util.concurrent.atomic.AtomicInteger SKIN_SLOT =
            new java.util.concurrent.atomic.AtomicInteger();

    /**
     * Fetch Mojang textures ourselves (async) — FancyNpcs username path uses a dead API URL
     * and blocks the server thread during boot restore.
     */
    private void scheduleMojangSkin(Object fancy, String npcId) {
        if (fancy == null || npcId == null) {
            return;
        }
        LivingNpcProfile profile = LivingNpcProfile.of(npcId);
        if (profile == null) {
            return;
        }
        String username = profile.skinUsername();
        if (username == null || username.isBlank()) {
            return;
        }
        // Stagger so Mojang isn't hammered during mass restore.
        long delay = 5L + (SKIN_SLOT.getAndIncrement() % 40) * 8L;
        Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            MojangSkinFetcher.Textures textures = MojangSkinFetcher.fetch(username);
            if (textures == null) {
                plugin.getLogger().fine("No Mojang skin for " + npcId + " (" + username + ")");
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> applyTextures(fancy, npcId, username, textures, profile));
        }, delay);
    }

    private void applyTextures(
            Object fancy,
            String npcId,
            String username,
            MojangSkinFetcher.Textures textures,
            LivingNpcProfile profile
    ) {
        try {
            Class<?> variantClass = Class.forName("de.oliver.fancynpcs.api.skins.SkinData$SkinVariant");
            Object variant = Enum.valueOf(variantClass.asSubclass(Enum.class), "AUTO");
            if (profile.slim()) {
                try {
                    variant = Enum.valueOf(variantClass.asSubclass(Enum.class), "SLIM");
                } catch (IllegalArgumentException ignored) {
                }
            }
            Class<?> skinDataClass = Class.forName("de.oliver.fancynpcs.api.skins.SkinData");
            Object skinData = skinDataClass
                    .getConstructor(String.class, variantClass, String.class, String.class)
                    .newInstance(username, variant, textures.value(), textures.signature());
            Object data = FancyNpcFacade.data(fancy);
            data.getClass().getMethod("setSkinData", skinDataClass).invoke(data, skinData);
            FancyNpcFacade.updateForAll(fancy);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            plugin.getLogger().fine("Skin apply failed for " + npcId + ": " + ex.getMessage());
        }
    }

    private void applyGear(Object data, String npcId, boolean castSkinned) throws ReflectiveOperationException {
        LivingNpcProfile profile = LivingNpcProfile.of(npcId);
        if (profile == null) {
            return;
        }
        Class<?> slotClass = FancyNpcFacade.equipmentSlotClass();
        Method add = data.getClass().getMethod("addEquipment", slotClass, ItemStack.class);

        ItemStack hand = profile.handItem();
        if (hand != null) {
            add.invoke(data, FancyNpcFacade.equipmentSlot("MAINHAND"), hand);
        }
        if (castSkinned) {
            // The painted outfit is the costume — no leather over it.
            return;
        }
        ItemStack chest = profile.chestItem();
        if (chest != null) {
            add.invoke(data, FancyNpcFacade.equipmentSlot("CHEST"), chest);
        }
        ItemStack legs = profile.legsItem();
        if (legs != null) {
            add.invoke(data, FancyNpcFacade.equipmentSlot("LEGS"), legs);
        }
        ItemStack boots = profile.bootsItem();
        if (boots != null) {
            add.invoke(data, FancyNpcFacade.equipmentSlot("FEET"), boots);
        }
    }

    /** FancyNPC handle for a living id (null when not spawned). */
    public Object fancy(String npcId) {
        if (npcId == null || !isLiving(npcId) || !available()) {
            return null;
        }
        return findFancy(npcId);
    }

    private boolean applyCastSkin(Object data, String npcId) {
        LivingNpcSkins skins = LivingNpcSkins.get();
        if (skins == null || !LivingNpcSkins.hasCastSkin(npcId)) {
            return false;
        }
        return skins.apply(data, npcId);
    }

    /** Re-used FancyNPC from an earlier boot: pick up a skin that was signed since. */
    private void refreshCastSkin(Object fancy, String npcId) {
        LivingNpcSkins skins = LivingNpcSkins.get();
        if (skins == null || !LivingNpcSkins.hasCastSkin(npcId)) {
            return;
        }
        try {
            Object data = FancyNpcFacade.data(fancy);
            if (data == null) {
                return;
            }
            Object current = data.getClass().getMethod("getSkinData").invoke(data);
            String ident = current == null ? null
                    : String.valueOf(current.getClass().getMethod("getIdentifier").invoke(current));
            boolean ours = ident != null && ident.toLowerCase(Locale.ROOT).endsWith("/" + LivingNpcSkins.skinOf(npcId) + ".png");
            boolean hasTexture = current != null
                    && Boolean.TRUE.equals(current.getClass().getMethod("hasTexture").invoke(current));
            if (ours && hasTexture) {
                return;
            }
            // Wrong skin (e.g. an old build's borrowed face) or unsigned: switch to the cast skin.
            boolean signed = skins.apply(data, npcId);
            if (signed) {
                onCastSkinSigned(npcId);
            } else if (!ours) {
                FancyNpcFacade.removeFromPlayersQuiet(fancy);
                FancyNpcFacade.spawnForAll(fancy);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    /**
     * A cast skin just got signed: drop the placeholder leather (hand item stays) and
     * re-send the NPC so every viewer sees the new body.
     */
    public void onCastSkinSigned(String npcId) {
        Object npc = fancy(npcId);
        if (npc == null) {
            return;
        }
        try {
            Object data = FancyNpcFacade.data(npc);
            Class<?> slotClass = FancyNpcFacade.equipmentSlotClass();
            Method add = data.getClass().getMethod("addEquipment", slotClass, ItemStack.class);
            ItemStack air = new ItemStack(org.bukkit.Material.AIR);
            add.invoke(data, FancyNpcFacade.equipmentSlot("CHEST"), air);
            add.invoke(data, FancyNpcFacade.equipmentSlot("LEGS"), air);
            add.invoke(data, FancyNpcFacade.equipmentSlot("FEET"), air);
            FancyNpcFacade.removeFromPlayersQuiet(npc);
            FancyNpcFacade.spawnForAll(npc);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            plugin.getLogger().fine("Cast skin refresh failed for " + npcId + ": " + ex.getMessage());
        }
    }

    private void extractBundledSkins() {
        File dir = new File(plugin.getDataFolder(), "skins");
        if (!dir.exists() && !dir.mkdirs()) {
            return;
        }
        String[] names = {
                "alex.png", "alex_slim.png", "farmer.png", "guard.png", "miner.png",
                "mystic.png", "rogue.png", "sailor.png", "scholar.png", "scout.png",
                "testskin.png", "worker.png"
        };
        for (String name : names) {
            File out = new File(dir, name);
            try (InputStream in = plugin.getResource("skins/" + name)) {
                if (in == null) {
                    continue;
                }
                // Always refresh bundled skins so bad caches (old alex.png) get replaced.
                Files.copy(in, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ex) {
                plugin.getLogger().warning("Could not extract skin " + name + ": " + ex.getMessage());
            }
        }
    }

    private Object findFancy(String npcId) {
        if (!available()) {
            return null;
        }
        try {
            Object manager = FancyNpcFacade.manager();
            String expected = fancyName(npcId);
            String known = fancyNames.getOrDefault(npcId.toLowerCase(Locale.ROOT), expected);

            Object found = FancyNpcFacade.tryGetNpc(manager, known);
            if (found != null) {
                return found;
            }
            if (!known.equals(expected)) {
                found = FancyNpcFacade.tryGetNpc(manager, expected);
                if (found != null) {
                    return found;
                }
            }
            String missKey = npcId.toLowerCase(Locale.ROOT);
            Long missUntil = fancyMiss.get(missKey);
            long nowMs = System.currentTimeMillis();
            if (missUntil != null && nowMs < missUntil) {
                return null;
            }
            fancyMiss.put(missKey, nowMs + 8_000L);

            for (Object npc : FancyNpcFacade.allNpcs(manager)) {
                Object data = FancyNpcFacade.data(npc);
                if (data == null) {
                    continue;
                }
                Object name = data.getClass().getMethod("getName").invoke(data);
                Object id = data.getClass().getMethod("getId").invoke(data);
                if (expected.equalsIgnoreCase(String.valueOf(name))
                        || expected.equalsIgnoreCase(String.valueOf(id))) {
                    fancyMiss.remove(missKey);
                    fancyNames.put(missKey, String.valueOf(name));
                    return npc;
                }
            }
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Living NPC lookup failed: " + ex.getMessage());
        }
        return null;
    }

    private static String fancyName(String npcId) {
        return FANCY_PREFIX + npcId.toLowerCase(Locale.ROOT);
    }
}
