package de.aetherion.beta.listener;

import de.aetherion.beta.AetherionBeta;
import de.aetherion.beta.BetaJournal;
import de.aetherion.beta.Milestone;
import de.aetherion.beta.data.BetaPlayerData;
import de.aetherion.core.AetherEntities;
import de.aetherion.core.AetherKeys;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;

public final class SessionListener implements Listener {

    private final AetherionBeta plugin;

    public SessionListener(AetherionBeta plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        BetaPlayerData data = plugin.store().get(player.getUniqueId());
        data.setName(player.getName());
        data.startSession();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            plugin.npcs().hideNewNpcFromOthers(player);
            plugin.npcs().ensureFor(player);
        }, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        BetaPlayerData data = plugin.store().get(player.getUniqueId());
        data.endSession();
        plugin.npcs().despawnFor(player);
        plugin.store().unload(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onNpc(PlayerInteractEntityEvent event) {
        // The Patch Courier is a FancyNpcs body now: its clicks route through FancyBody, not this event.
        Entity entity = event.getRightClicked();
        if (AetherEntities.isQuestNpc(entity)) {
            BetaJournal.progress(plugin, event.getPlayer(), Milestone.QUESTS);
        }
        if (entity.getPersistentDataContainer().has(AetherKeys.PET_ENTITY, PersistentDataType.BYTE)) {
            BetaJournal.progress(plugin, event.getPlayer(), Milestone.PET);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onGatherBreak(BlockBreakEvent event) {
        if (!isGatherMaterial(event.getBlock().getType())) {
            return;
        }
        BetaJournal.progress(plugin, event.getPlayer(), Milestone.GATHER);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
            return;
        }
        BetaJournal.progress(plugin, event.getPlayer(), Milestone.GATHER);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBoss(EntityDeathEvent event) {
        if (!event.getEntity().getPersistentDataContainer().has(AetherKeys.BOSS_ID, PersistentDataType.STRING)) {
            return;
        }
        // A floor's boss in the Deep is a dungeon, not a world boss (Ben 2026-12-17: the Sentinel ticked "Bring down
        // a world boss"): it counts for the dungeon step instead.
        Milestone step = inDeep(event.getEntity().getWorld().getName()) ? Milestone.DUNGEON : Milestone.BOSS;
        Player killer = event.getEntity().getKiller();
        if (killer != null) {
            BetaJournal.progress(plugin, killer, step);
        }
        for (Player player : event.getEntity().getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(event.getEntity().getLocation()) <= 48 * 48) {
                BetaJournal.progress(plugin, player, step);
            }
        }
    }

    /** The Deep's records say this player beat a floor (the milestone may have been earned on another server). */
    private static boolean clearedAFloor(Player player) {
        try {
            de.aetherion.core.api.DungeonAccess deep = de.aetherion.core.api.AetherServices.dungeons();
            if (deep == null) {
                return false;
            }
            for (int floor = 1; floor <= 3; floor++) {
                if (deep.cleared(player.getUniqueId(), floor)) {
                    return true;
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // no Deep on this server
        }
        return false;
    }

    /** A run world of the Deep (on mmo-d or a floor server of its own). */
    private static boolean inDeep(String world) {
        String name = world == null ? "" : world.toLowerCase(java.util.Locale.ROOT);
        return name.startsWith("aedun_");
    }

    /** A floor server puts the party straight into the run's world: no world change, so the join counts too. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoinDeep(org.bukkit.event.player.PlayerJoinEvent event) {
        Player player = event.getPlayer();
        org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (inDeep(player.getWorld().getName()) || clearedAFloor(player)) {
                BetaJournal.progress(plugin, player, Milestone.DUNGEON);
            }
        }, 40L);
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        String name = event.getPlayer().getWorld().getName().toLowerCase();
        if (name.startsWith("aedun_")) {
            BetaJournal.progress(plugin, event.getPlayer(), Milestone.DUNGEON);
        }
        if (name.equals("aether_islands") || name.equals("aether_guilds")) {
            BetaJournal.progress(plugin, event.getPlayer(), Milestone.ISLAND);
        }
    }

    private static boolean isGatherMaterial(Material material) {
        if (material == null) {
            return false;
        }
        if (Tag.LOGS.isTagged(material)
                || Tag.LEAVES.isTagged(material)
                || Tag.CROPS.isTagged(material)
                || Tag.COAL_ORES.isTagged(material)
                || Tag.COPPER_ORES.isTagged(material)
                || Tag.IRON_ORES.isTagged(material)
                || Tag.GOLD_ORES.isTagged(material)
                || Tag.DIAMOND_ORES.isTagged(material)
                || Tag.EMERALD_ORES.isTagged(material)
                || Tag.LAPIS_ORES.isTagged(material)
                || Tag.REDSTONE_ORES.isTagged(material)) {
            return true;
        }
        return switch (material) {
            case STONE, DEEPSLATE, NETHERRACK, BLACKSTONE, BASALT,
                    COBBLESTONE, COBBLED_DEEPSLATE,
                    WHEAT, CARROTS, POTATOES, BEETROOTS, NETHER_WART,
                    SUGAR_CANE, BAMBOO, CACTUS, PUMPKIN, MELON,
                    SWEET_BERRY_BUSH, COCOA, GLOW_BERRIES,
                    ANCIENT_DEBRIS, NETHER_QUARTZ_ORE, NETHER_GOLD_ORE -> true;
            default -> false;
        };
    }
}
