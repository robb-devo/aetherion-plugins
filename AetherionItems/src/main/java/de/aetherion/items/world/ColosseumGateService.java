package de.aetherion.items.world;


import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Soft-eject gate for the Colosseum until a player has started the Proctor escort.
 * Also draws a light pad marker at the arena center.
 */
public final class ColosseumGateService implements Listener, Runnable {

    private static final Particle.DustOptions PAD_RING =
            new Particle.DustOptions(Color.fromRGB(60, 230, 255), 1.05f);
    private static final Particle.DustOptions PAD_GLOW =
            new Particle.DustOptions(Color.fromRGB(255, 150, 80), 1.15f);

    private final JavaPlugin plugin;
    private final File file;
    private final Set<UUID> unlocked = new HashSet<>();
    /** Finished the one-time Proctor walk — may self-summon at the pad. */
    private final Set<UUID> taught = new HashSet<>();
    private final Set<UUID> ejectCooldown = new HashSet<>();

    private static volatile ColosseumGateService instance;

    public ColosseumGateService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "colosseum-unlock.yml");
        instance = this;
        load();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this, 30L, 8L);
    }

    public static ColosseumGateService get() {
        return instance;
    }

    public boolean isUnlocked(Player player) {
        return player != null && unlocked.contains(player.getUniqueId());
    }

    public boolean isTaught(Player player) {
        return player != null && taught.contains(player.getUniqueId());
    }

    public void unlock(Player player) {
        if (player == null) {
            return;
        }
        if (unlocked.add(player.getUniqueId())) {
            save();
        }
        unlockHubTeleport(player);
    }

    /** Call once the Proctor spill demo finishes — enables self-altar. */
    public void markTaught(Player player) {
        if (player == null) {
            return;
        }
        boolean changed = unlocked.add(player.getUniqueId());
        changed |= taught.add(player.getUniqueId());
        if (changed) {
            save();
        }
        unlockHubTeleport(player);
    }

    /** Soft gate + Hub teleport unlock when the Proctor opens the ring. */
    private void unlockHubTeleport(Player player) {
        de.aetherion.core.api.HubAccess hub = de.aetherion.core.api.AetherServices.hub();
        if (hub == null || player == null) {
            return;
        }
        if (hub.unlockNew(player.getUniqueId(), "colosseum")) {
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.15f);
            // a note under the compass, never the chat (2026-12-17, standing rule)
            ColosseumEscortService.ring(player, "§b✦ §eNew teleport: §fColosseum§7. "
                            + de.aetherion.core.api.JournalText.t("Open Aetherion Manager → Teleports to return to the ring."),
                    "§b✦ §eNeuer Teleport: §fColosseum§7. "
                            + de.aetherion.core.api.JournalText.t("Aetherion Manager → Teleports bringt dich zum Ring zurück."));
        }
    }

    @Override
    public void run() {
        World world = Bukkit.getWorld(ColosseumArena.WORLD);
        if (world == null) {
            return;
        }
        Location pad = ColosseumArena.pad(world).add(0, 0.05, 0);
        double spin = (System.currentTimeMillis() % 3000L) / 3000.0 * Math.PI * 2.0;
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(pad) > 48 * 48) {
                continue;
            }
            for (int i = 0; i < 5; i++) {
                double ang = spin + (Math.PI * 2.0 * i / 5.0);
                Location rim = pad.clone().add(Math.cos(ang) * 0.48, 0.02, Math.sin(ang) * 0.48);
                de.aetherion.core.api.Vfx.particle(player, Particle.DUST, rim, 1, 0, 0, 0, 0, PAD_RING, true);
            }
            de.aetherion.core.api.Vfx.particle(player, Particle.DUST, pad, 1, 0.12, 0.04, 0.12, 0, PAD_GLOW, true);
            if (System.currentTimeMillis() % 1600L < 80L) {
                de.aetherion.core.api.Vfx.particle(player, Particle.SOUL_FIRE_FLAME, pad, 1, 0.15, 0.06, 0.15, 0.002, null, true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location to = event.getTo();
        Location from = event.getFrom();
        if (to == null || from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (player.hasPermission("aetherion.items.dev")) {
            return;
        }
        if (isUnlocked(player)) {
            return;
        }
        if (!ColosseumArena.contains(to)) {
            return;
        }
        // Already inside from previous tick without unlock — still eject.
        Location eject = ejectPoint(to);
        event.setTo(eject);
        UUID id = player.getUniqueId();
        if (ejectCooldown.add(id)) {
            ColosseumEscortService.ring(player, "The ring stays closed until the §6Proctor §7studies a Crypt Spirit with you.",
                    "Der Ring bleibt zu, bis der §6Proctor §7mit dir einen Krypta-Geist studiert.");
            player.playSound(player.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 0.45f, 0.7f);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> ejectCooldown.remove(id), 40L);
        }
    }

    private static Location ejectPoint(Location inside) {
        double dx = inside.getX() - ColosseumArena.PAD_X;
        double dz = inside.getZ() - ColosseumArena.PAD_Z;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.001) {
            dx = 1;
            dz = 0;
            len = 1;
        }
        double scale = (ColosseumArena.RADIUS + 2.5) / len;
        Location out = inside.clone();
        out.setX(ColosseumArena.PAD_X + dx * scale);
        out.setZ(ColosseumArena.PAD_Z + dz * scale);
        out.setY(Math.max(inside.getY(), ColosseumArena.APRON_Y));
        return out;
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        for (String raw : config.getStringList("unlocked")) {
            try {
                unlocked.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
            }
        }
        for (String raw : config.getStringList("taught")) {
            try {
                taught.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
            }
        }
        // Legacy: anyone already unlocked before "taught" existed keeps self-summon.
        taught.addAll(unlocked);
    }

    private void save() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("unlocked", unlocked.stream().map(UUID::toString).sorted().toList());
        config.set("taught", taught.stream().map(UUID::toString).sorted().toList());
        try {
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save colosseum-unlock.yml: " + exception.getMessage());
        }
    }


    /** Revoke Colosseum unlock + taught flags for one player. */
    public void wipePlayer(UUID playerId) {
        if (playerId == null) {
            return;
        }
        unlocked.remove(playerId);
        taught.remove(playerId);
        save();
    }

    /**
     * Transfer import: merge membership flags for one player (UUID lists on disk, not players.&lt;uuid&gt;).
     */
    public void applyTransferFlags(UUID playerId, boolean wasUnlocked, boolean wasTaught) {
        if (playerId == null || (!wasUnlocked && !wasTaught)) {
            return;
        }
        boolean changed = false;
        if (wasUnlocked) {
            changed |= unlocked.add(playerId);
        }
        if (wasTaught || wasUnlocked) {
            changed |= taught.add(playerId);
        }
        if (changed) {
            save();
        }
    }

    /** True when this UUID is on the unlocked list (for transfer export). */
    public boolean transferUnlocked(UUID playerId) {
        return playerId != null && unlocked.contains(playerId);
    }

    /** True when this UUID is on the taught list (for transfer export). */
    public boolean transferTaught(UUID playerId) {
        return playerId != null && taught.contains(playerId);
    }

}
