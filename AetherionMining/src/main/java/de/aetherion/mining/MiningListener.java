package de.aetherion.mining;

import de.aetherion.mining.veins.VeinsWorld;

import com.sk89q.worldguard.bukkit.event.block.BreakBlockEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import static org.bukkit.event.Event.Result.ALLOW;

/**
 * Sole {@code MiningListener}: WorldGuard allow, farm-isle mining off,
 * ore seal/regen. Fortune, XP, break-speed, and tool gates live in Items
 * {@code HarvestListener} via {@link de.aetherion.core.api.HarvestAccess}.
 */
public class MiningListener implements Listener {

    /*
     * =========================================================
     * WORLDGUARD-ÜBERNAHME
     * =========================================================
     *
     * Nur unsere Mining-Blöcke werden von WorldGuard erlaubt.
     * Alle anderen Blöcke bleiben ganz normal geschützt.
     */

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onWorldGuardBreak(BreakBlockEvent event) {
        if (veinsEvent(event)) {
            event.setResult(ALLOW);
            return;
        }
        if (allowsMining(event.getCause().getFirstBlock())) {
            event.setResult(ALLOW);
            return;
        }
        for (Block block : event.getBlocks()) {
            if (allowsMining(block)) {
                event.setResult(ALLOW);
                return;
            }
        }
    }


    /*
     * =========================================================
     * NORMALES MINECRAFT-MINING
     * =========================================================
     */

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = false)
    public void onBlockBreak(
            org.bukkit.event.block.BlockBreakEvent event
    ) {
        Block block = event.getBlock();
        if (isFarmIsland(block)) {
            if (allowsMining(block)) {
                event.setCancelled(true);
                event.setDropItems(false);
                event.getPlayer().sendMessage("§7Mining is off on the Farming Isle.");
            }
            return;
        }
        // Personal/guild islands: normal break, no seal-regen.
        if (isBuildWorld(block) || isDungeon(block) || veins(block) || !allowsMining(block)) {
            return;
        }
        event.setCancelled(false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMiningSeal(org.bukkit.event.block.BlockBreakEvent event) {
        Block block = event.getBlock();
        if (isFarmIsland(block) || isDungeon(block) || isBuildWorld(block)) {
            return;
        }
        Material material = block.getType();
        if (!MiningBlocks.allows(block)) {
            return;
        }
        if (veins(block) || block.hasMetadata("aetherion_spread_break")) {
            return;
        }
        // Seal cancels the break for regen — notify quests explicitly so First Shift still counts.
        de.aetherion.core.api.QuestProgressAccess quests = de.aetherion.core.api.AetherServices.quests();
        if (quests != null) {
            quests.noteBroken(event.getPlayer(), material, 1);
        }
        BlockData original = block.getBlockData().clone();
        seal(event.getPlayer(), block, original, MiningRespawnTimes.seconds(material));
        event.setCancelled(true);
    }


    /*
     * Ore becomes bedrock in this tick. Cancelling stops vanilla AIR.
     * If Paper still writes air, the next-tick fallback covers it.
     */
    private static void seal(org.bukkit.entity.Player player, Block block, BlockData original, long respawnSeconds) {
        // The Lullveins are the daily vein (2026-12-09): ore mined there is gone until the morning's refill. The cell
        // turns to the rock it lay in, and nothing grows back by the clock.
        de.aetherion.mining.lullveins.Lullveins lullveins = AetherionMining.getInstance().getLullveins();
        BlockData gone = lullveins == null ? null : lullveins.minedOut(block);
        if (gone != null) {
            block.setBlockData(gone, false);
            if (player != null && player.isOnline()) {
                player.sendBlockChange(block.getLocation(), gone);
            }
            Bukkit.getScheduler().runTask(AetherionMining.getInstance(), () -> {
                Material now = block.getType();
                if (now == Material.AIR || now == original.getMaterial()) {
                    block.setBlockData(gone, false);
                }
            });
            return;
        }
        org.bukkit.block.data.BlockData bedrock = Material.BEDROCK.createBlockData();
        block.setBlockData(bedrock, false);
        if (player != null && player.isOnline()) {
            player.sendBlockChange(block.getLocation(), bedrock);
        }
        Bukkit.getScheduler().runTask(AetherionMining.getInstance(), () -> {
            Material now = block.getType();
            if (now == Material.AIR || now == original.getMaterial()) {
                block.setBlockData(bedrock, false);
            }
        });
        SealLedger.note(block, original);
        Bukkit.getScheduler().runTaskLater(
                AetherionMining.getInstance(),
                () -> {
                    SealLedger.done(block);
                    if (block.getType() == Material.BEDROCK) {
                        block.setBlockData(original, false);
                    }
                },
                20L * Math.max(1L, respawnSeconds)
        );
    }

    /**
     * External harvest (Vein Siphon vacuum, etc.): seal + schedule restore.
     * Do not fire {@link org.bukkit.event.block.BlockBreakEvent} (would double-payout).
     * Open-mine / veins callers should set AIR themselves instead of calling this.
     */
    public static void sealForVacuum(Block block, BlockData original) {
        sealForVacuum(null, block, original);
    }

    public static void sealForVacuum(org.bukkit.entity.Player player, Block block, BlockData original) {
        if (block == null || original == null) {
            return;
        }
        if (SharedWorldGuard.isBuildWorld(block.getWorld())) {
            return;
        }
        if (AetherionMining.getInstance() == null) {
            return;
        }
        seal(player, block, original.clone(), MiningRespawnTimes.seconds(original.getMaterial()));
        // in the Lullveins the Siphon's ore sings too (voices for the Resonance Run)
        de.aetherion.mining.lullveins.Lullveins lull = AetherionMining.getInstance().getLullveins();
        if (player != null && lull != null) {
            lull.siphoned(player, block, original.getMaterial());
        }
    }

    private static boolean veinsEvent(BreakBlockEvent event) {
        if (veins(event.getCause().getFirstBlock())) {
            return true;
        }
        for (Block block : event.getBlocks()) {
            if (veins(block)) {
                return true;
            }
        }
        return false;
    }

    private static boolean veins(Block block) {
        if (block == null) {
            return false;
        }
        AetherionMining plugin = AetherionMining.getInstance();
        VeinsWorld veins = plugin == null ? null : plugin.getVeins();
        return veins != null && veins.isVeins(block.getWorld())
                || de.aetherion.mining.titan.TitanWorld.isTitanWorld(block.getWorld());
    }

    private static boolean allowsMining(Block block) {
        return block != null && MiningBlocks.allows(block);
    }

    private static boolean isFarmIsland(Block block) {
        if (block == null || block.getWorld() == null) {
            return false;
        }
        String name = block.getWorld().getName().toLowerCase(java.util.Locale.ROOT);
        return name.equals("aether_farm_island") || name.startsWith("aether_farm_");
    }

    private static boolean isDungeon(Block block) {
        if (block == null || block.getWorld() == null) {
            return false;
        }
        String name = block.getWorld().getName().toLowerCase(java.util.Locale.ROOT);
        return name.startsWith("aedun_") || name.startsWith("ae_dun");
    }

    private static boolean isBuildWorld(Block block) {
        return block != null && SharedWorldGuard.isBuildWorld(block.getWorld());
    }
}