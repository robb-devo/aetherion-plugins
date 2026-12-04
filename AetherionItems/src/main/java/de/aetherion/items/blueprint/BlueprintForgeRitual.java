package de.aetherion.items.blueprint;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.core.ItemKeys;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Blueprint upgrade ritual: a timer under the crosshair + the drop hammer striking Brann's anvil.
 */
public final class BlueprintForgeRitual implements Listener {

    /** The rite's timer sits under the crosshair (Core HudFocus), not at the top. */
    private static final String FOCUS = "blueprint-forge";

    private static final String PENDING_FILE = "blueprint-forge-pending.yml";

    private final AetherionItems plugin;
    private final BlueprintForgeStation station;
    private final Map<UUID, Session> active = new ConcurrentHashMap<>();
    private volatile boolean busy;

    public BlueprintForgeRitual(AetherionItems plugin, BlueprintForgeStation station) {
        this.plugin = plugin;
        this.station = station;
    }

    public boolean isBusy() {
        return busy;
    }

    public boolean isForging(UUID playerId) {
        return playerId != null && active.containsKey(playerId);
    }

    public static int durationSecondsForTier(int resultTier) {
        return switch (Math.max(1, Math.min(4, resultTier))) {
            case 2 -> 10;
            case 3 -> 20;
            case 4 -> 30;
            default -> 10;
        };
    }

    public boolean start(Player player, ItemStack result) {
        if (player == null || result == null || result.getType().isAir()) {
            return false;
        }
        if (busy) {
            player.sendMessage(de.aetherion.core.exile.Say.t(player,
                    "§cThe anvil is busy. Wait for the current strike.", "§cDer Amboss ist besetzt. Warte auf den Schlag davor."));
            return false;
        }
        station.ensureResolved();
        if (!station.isResolved()) {
            player.sendMessage("§cBrann's anvil is not set up here.");
            return false;
        }
        Location itemAt = station.anvilCenter();
        Location rest = station.hammerRest();
        Location slam = station.hammerSlam();
        World world = station.world();
        if (itemAt == null || rest == null || slam == null || world == null) {
            return false;
        }

        ItemStack held = result.clone();
        int tier = BlueprintUpgrade.tier(held);
        int seconds = durationSecondsForTier(tier);

        BlockDisplay hammer = station.hammerEntity();
        BlockDisplay chain = station.chainEntity();
        BlockDisplay chainTop = station.chainTopEntity();
        if (hammer == null || !hammer.isValid()) {
            station.ensureProps();
            hammer = station.hammerEntity();
            chain = station.chainEntity();
            chainTop = station.chainTopEntity();
        }
        if (hammer == null) {
            player.sendMessage("§cForge hammer missing — try again.");
            return false;
        }

        ItemDisplay toolDisplay = world.spawn(itemAt, ItemDisplay.class, display -> {
            display.setItemStack(held.clone());
            display.setGravity(false);
            display.setPersistent(false);
            display.setInvulnerable(true);
            display.setBillboard(Display.Billboard.FIXED);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);
            display.setTransformation(new Transformation(
                    new Vector3f(0f, 0.05f, 0f),
                    new AxisAngle4f(0f, 0f, 1f, 0f),
                    new Vector3f(0.85f, 0.85f, 0.85f),
                    new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
            display.setTeleportDuration(4);
            display.getPersistentDataContainer().set(ItemKeys.blueprintForgeProp(), PersistentDataType.BYTE, (byte) 1);
        });

        BossBar bar = BossBar.bossBar(
                BarChrome.component(BarChrome.Family.RITUAL, BarChrome.Icon.ANVIL,
                        Component.text("Forging Tier " + BlueprintUpgrade.roman(tier), NamedTextColor.GOLD, TextDecoration.BOLD)),
                1.0f,
                BossBar.Color.YELLOW,
                BossBar.Overlay.PROGRESS
        );
        HudFocus.show(player, FOCUS, BarChrome.Icon.ANVIL, bar, 40);

        busy = true;
        long endTick = Bukkit.getCurrentTick() + seconds * 20L;
        Session session = new Session(player.getUniqueId(), held, tier, seconds, endTick, hammer, chain, chainTop, toolDisplay, bar, rest, slam);
        active.put(player.getUniqueId(), session);
        savePending(player.getUniqueId(), held);

        player.closeInventory();
        brannSay(player, "Onto the anvil. Keep an eye on it.", "Auf den Amboss. Behalt es im Auge.");
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.7f, 0.9f);
        world.playSound(itemAt, Sound.BLOCK_ANVIL_PLACE, 0.8f, 0.85f);

        session.animTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> tickAnim(session), 0L, 28L);
        session.timerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> tickTimer(session), 0L, 10L);
        de.aetherion.items.mining.MineIsleHook.forgeStart(player, tier, itemAt);
        return true;
    }

    private void tickAnim(Session session) {
        if (session.done || session.hammer == null || !session.hammer.isValid()) {
            return;
        }
        session.down = !session.down;
        Location target = session.down ? session.slam : session.rest;
        station.moveHammer(session.hammer, session.chain, session.chainTop, target);
        World world = target.getWorld();
        if (world == null) {
            return;
        }
        if (session.down) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (session.done) {
                    return;
                }
                world.playSound(session.slam, Sound.BLOCK_ANVIL_LAND, 0.55f, 0.85f);
                de.aetherion.core.api.Vfx.puff(session.slam.clone().add(0, -0.2, 0), Particle.LAVA, 4, Math.max(0.15, 0.15), null);
                de.aetherion.core.api.Vfx.puff(session.slam.clone().add(0, -0.15, 0), Particle.FLAME, 8, Math.max(0.2, 0.2), null);
                de.aetherion.core.api.Vfx.puff(session.slam, Particle.CRIT, 10, Math.max(0.25, 0.25), null);
                if (session.toolDisplay != null && session.toolDisplay.isValid()) {
                    session.toolDisplay.teleport(session.toolDisplay.getLocation().add(0, 0.04, 0));
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (session.toolDisplay != null && session.toolDisplay.isValid()) {
                            session.toolDisplay.teleport(session.toolDisplay.getLocation().add(0, -0.04, 0));
                        }
                    }, 3L);
                }
            }, 10L);
        } else {
            de.aetherion.core.api.Vfx.puff(session.rest.clone().add(0, -0.2, 0), Particle.SMOKE, 3, Math.max(0.1, 0.1), null);
        }
    }

    private void tickTimer(Session session) {
        if (session.done) {
            return;
        }
        long leftTicks = Math.max(0L, session.endTick - Bukkit.getCurrentTick());
        int leftSec = (int) Math.ceil(leftTicks / 20.0);
        float progress = session.totalSeconds <= 0
                ? 0f
                : Math.max(0f, Math.min(1f, leftTicks / (float) (session.totalSeconds * 20L)));
        session.bar.progress(progress);
        session.bar.name(BarChrome.component(BarChrome.Family.RITUAL, BarChrome.Icon.ANVIL, Component.text(
                "Forging Tier " + BlueprintUpgrade.roman(session.tier) + " · " + Math.max(0, leftSec) + "s",
                NamedTextColor.GOLD,
                TextDecoration.BOLD
        )));
        Player player = Bukkit.getPlayer(session.playerId);
        if (player != null && player.isOnline()) {
            HudFocus.show(player, FOCUS, BarChrome.Icon.ANVIL, session.bar, 40);
        }
        Location at = station.anvilCenter();
        if (at != null && at.getWorld() != null && leftSec % 2 == 0) {
            de.aetherion.core.api.Vfx.puff(at, Particle.FLAME, 3, Math.max(0.2, 0.2), null);
            de.aetherion.core.api.Vfx.puff(at.clone().add(0, 0.3, 0), Particle.SMOKE, 2, Math.max(0.15, 0.15), null);
        }
        if (leftTicks <= 0) {
            complete(session);
        }
    }

    private void complete(Session session) {
        if (session.done) {
            return;
        }
        session.done = true;
        cancelTasks(session);
        active.remove(session.playerId);
        busy = false;

        if (session.toolDisplay != null && session.toolDisplay.isValid()) {
            session.toolDisplay.remove();
        }
        if (session.hammer != null && session.hammer.isValid()) {
            station.moveHammer(session.hammer, session.chain, session.chainTop, session.rest);
        }

        Player player = Bukkit.getPlayer(session.playerId);
        if (player != null && player.isOnline()) {
            HudFocus.clear(player, FOCUS);
            give(player, session.result);
            clearPending(session.playerId);
            brannSay(player, "Done. Tier " + BlueprintUpgrade.roman(session.tier) + ", hot off the anvil.",
                    "Fertig. Stufe " + BlueprintUpgrade.roman(session.tier) + ", frisch vom Amboss.");
            de.aetherion.items.mining.MineIsleHook.forged(player, session.tier, station.anvilCenter());
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.85f, 1.15f);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.45f, 1.35f);
            Location at = station.anvilCenter();
            if (at != null && at.getWorld() != null) {
                de.aetherion.core.api.Vfx.puff(at.clone().add(0, 0.4, 0), Particle.TOTEM_OF_UNDYING, 18, Math.max(0.3, 0.3), null);
                at.getWorld().playSound(at, Sound.BLOCK_ANVIL_USE, 0.9f, 1.2f);
            }
        } else {
            // Keep pending YAML for join delivery.
            savePending(session.playerId, session.result);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        ItemStack pending = loadPending(player.getUniqueId());
        if (pending == null) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            // Still forging online session?
            if (active.containsKey(player.getUniqueId())) {
                return;
            }
            give(player, pending);
            clearPending(player.getUniqueId());
            String tier = BlueprintUpgrade.roman(BlueprintUpgrade.tier(pending));
            brannSay(player, "There you are. Tier " + tier + " was finished while you were gone.",
                    "Da bist du ja. Stufe " + tier + " wurde fertig, während du weg warst.");
        }, 40L);
    }

    public void shutdown() {
        for (Session session : active.values()) {
            cancelTasks(session);
            if (session.toolDisplay != null && session.toolDisplay.isValid()) {
                session.toolDisplay.remove();
            }
            Player player = Bukkit.getPlayer(session.playerId);
            if (player != null) {
                HudFocus.clear(player, FOCUS);
            }
            savePending(session.playerId, session.result);
        }
        active.clear();
        busy = false;
    }

    private static void cancelTasks(Session session) {
        if (session.animTask != null) {
            session.animTask.cancel();
        }
        if (session.timerTask != null) {
            session.timerTask.cancel();
        }
    }

    private static void give(Player player, ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return;
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
        for (ItemStack drop : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
    }

    /** Brann works the anvil since the isle has one forge (2026-12-04); before, the Forgehand spoke here. */
    /** Brann's rite lines go through the isle cast (his bubble, Robb: no NPC chat); chat only off the isle. */
    private static void brannSay(Player player, String english, String german) {
        String line = de.aetherion.core.exile.Say.t(player, english, german);
        if (de.aetherion.items.mining.MineIsleHook.forgeSay(player, line)) {
            return;
        }
        player.sendMessage("§6Brann §8» §f" + line);
    }

    private void savePending(UUID id, ItemStack item) {
        File file = new File(plugin.getDataFolder(), PENDING_FILE);
        YamlConfiguration config = file.exists()
                ? YamlConfiguration.loadConfiguration(file)
                : new YamlConfiguration();
        config.set("pending." + id, Base64.getEncoder().encodeToString(item.serializeAsBytes()));
        try {
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save forge pending: " + ex.getMessage());
        }
    }

    private ItemStack loadPending(UUID id) {
        File file = new File(plugin.getDataFolder(), PENDING_FILE);
        if (!file.exists()) {
            return null;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        String raw = config.getString("pending." + id);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return ItemStack.deserializeBytes(Base64.getDecoder().decode(raw));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void clearPending(UUID id) {
        File file = new File(plugin.getDataFolder(), PENDING_FILE);
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        config.set("pending." + id, null);
        try {
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException ignored) {
        }
    }

    private static final class Session {
        final UUID playerId;
        final ItemStack result;
        final int tier;
        final int totalSeconds;
        final long endTick;
        final BlockDisplay hammer;
        final BlockDisplay chain;
        final BlockDisplay chainTop;
        final ItemDisplay toolDisplay;
        final BossBar bar;
        final Location rest;
        final Location slam;
        boolean down;
        boolean done;
        BukkitTask animTask;
        BukkitTask timerTask;

        Session(
                UUID playerId,
                ItemStack result,
                int tier,
                int seconds,
                long endTick,
                BlockDisplay hammer,
                BlockDisplay chain,
                BlockDisplay chainTop,
                ItemDisplay toolDisplay,
                BossBar bar,
                Location rest,
                Location slam
        ) {
            this.playerId = playerId;
            this.result = result;
            this.tier = tier;
            this.totalSeconds = seconds;
            this.endTick = endTick;
            this.hammer = hammer;
            this.chain = chain;
            this.chainTop = chainTop;
            this.toolDisplay = toolDisplay;
            this.bar = bar;
            this.rest = rest.clone();
            this.slam = slam.clone();
        }
    }
}
