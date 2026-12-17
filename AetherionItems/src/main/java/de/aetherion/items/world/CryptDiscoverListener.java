package de.aetherion.items.world;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.HudStage;

import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * First time a player enters the Borderlands Crypt (Y ≤ 55): the place's banner as a moment, under the top bar.
 *
 * <p>2026-12-17 (standing rule: hints never in the chat, never as a vanilla title, never over the hotbar): the
 * discovery said itself four times (a big title, a line over the hotbar, two chat lines) and then put "Crypt ·
 * Danger" over the hotbar every three seconds for as long as one stayed down there. Now it is one banner, in the
 * reader's language; the place plate top right names the Crypt while one is in it.
 */
public final class CryptDiscoverListener implements Listener, Runnable {

    private final JavaPlugin plugin;
    private final MobZoneService mobZones;
    private final File file;
    private final Set<UUID> discovered = new HashSet<>();

    public CryptDiscoverListener(JavaPlugin plugin, MobZoneService mobZones) {
        this.plugin = plugin;
        this.mobZones = mobZones;
        this.file = new File(plugin.getDataFolder(), "crypt-discover.yml");
        load();
        de.aetherion.core.wipe.PlayerWipes.register("crypt", this::forget);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this, 40L, 20L);
    }

    @Override
    public void run() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player == null || !player.isOnline()) {
                continue;
            }
            if (mobZones == null || !mobZones.inCrypt(player.getLocation())) {
                continue;
            }
            if (discovered.add(player.getUniqueId())) {
                save();
                announce(player);
            }
        }
    }

    private void announce(Player player) {
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.85f);
        player.playSound(player.getLocation(), Sound.AMBIENT_CAVE, 0.55f, 0.7f);
        boolean german = AetherServices.german(player);
        HudStage.burst(player, german ? "Die Krypta" : "The Crypt", german
                ? "Neues Gebiet · Stärkeres lauert in der Tiefe"
                : "New area · something stronger waits in the dark");
    }

    /** A player wipe: the crypt is undiscovered again for this player. */
    public void forget(UUID id) {
        if (id != null && discovered.remove(id)) {
            save();
        }
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        for (String raw : config.getStringList("discovered")) {
            try {
                discovered.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void save() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("discovered", discovered.stream().map(UUID::toString).sorted().toList());
        try {
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not save crypt-discover.yml: " + exception.getMessage());
        }
    }
}
