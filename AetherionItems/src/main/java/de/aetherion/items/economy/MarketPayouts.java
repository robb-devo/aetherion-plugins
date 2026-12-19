package de.aetherion.items.economy;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CharacterTransport;
import de.aetherion.core.api.Spoken;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Bazaar and auction proceeds for sellers who are not settled on this backend when their listing sells.
 *
 * <p>Before this, {@code MarketService.buy} booked the coins straight into this JVM's memory. When the seller had
 * logged out on another backend, their next arrival imported that backend's coin snapshot with a plain put and the
 * sale was gone (night playtest 2026-12-19, reproduced twice: buyer paid 64, seller stayed at 464).
 *
 * <p>Now each such sale is one small file in {@code <shared>/market-payouts}. The backend where the seller is
 * settled (character applied, not mid-hop) claims it with an atomic move, so exactly one server books it, and only
 * after the transfer import that would otherwise overwrite it.
 */
final class MarketPayouts {

    private static final String SUFFIX = ".yml";
    private static final long SCAN_TICKS = 60L;

    private final JavaPlugin plugin;
    private final CoinService coins;
    private final File dir;
    private final File claimedDir;
    private final boolean networkShared;

    MarketPayouts(JavaPlugin plugin, CoinService coins) {
        this.plugin = plugin;
        this.coins = coins;
        File shared = sharedRoot();
        this.networkShared = shared != null;
        this.dir = new File(shared != null ? shared : plugin.getDataFolder(), "market-payouts");
        this.claimedDir = new File(dir, "claiming");
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::scan, SCAN_TICKS, SCAN_TICKS);
    }

    /** True when coins added to this JVM's memory right now will travel with the player. */
    boolean canCreditHere(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) {
            return false;
        }
        CharacterTransport transport = AetherServices.transport();
        if (transport == null) {
            // No character transport on this backend (the hub): its wallet does not travel. Only a stand-alone
            // server without a shared folder books locally.
            return !networkShared;
        }
        return !transport.isHeld(playerId) && !transport.isArriving(playerId);
    }

    void queue(UUID seller, long amount, String note) {
        if (seller == null || amount <= 0L) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("player", seller.toString());
        yaml.set("amount", amount);
        yaml.set("note", note == null ? "" : note);
        yaml.set("created", System.currentTimeMillis());
        String name = seller + "~" + System.currentTimeMillis() + "-"
                + Long.toHexString(ThreadLocalRandom.current().nextLong());
        try {
            if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
                throw new IOException("cannot create " + dir);
            }
            File temp = new File(dir, name + ".tmp");
            Files.writeString(temp.toPath(), yaml.saveToString(), StandardCharsets.UTF_8);
            Files.move(temp.toPath(), new File(dir, name + SUFFIX).toPath(), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException ex) {
            // Last resort: never lose the coins. Book them here; the import may still overwrite them, as before.
            plugin.getLogger().severe("Market payout file for " + seller + " (" + amount + " coins) failed, booking in memory: "
                    + ex.getMessage());
            coins.addTransfer(seller, amount, true);
        }
    }

    private void scan() {
        if (!dir.isDirectory() || Bukkit.getOnlinePlayers().isEmpty()) {
            return;
        }
        String[] names = dir.list((d, n) -> n.endsWith(SUFFIX));
        if (names == null || names.length == 0) {
            return;
        }
        for (String name : names) {
            int cut = name.indexOf('~');
            if (cut <= 0) {
                continue;
            }
            UUID id;
            try {
                id = UUID.fromString(name.substring(0, cut));
            } catch (IllegalArgumentException ex) {
                continue;
            }
            if (canCreditHere(id)) {
                claim(id, name);
            }
        }
    }

    private void claim(UUID id, String name) {
        File source = new File(dir, name);
        File claimed = new File(claimedDir, name);
        try {
            if (!claimedDir.isDirectory() && !claimedDir.mkdirs() && !claimedDir.isDirectory()) {
                return;
            }
            Files.move(source.toPath(), claimed.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } catch (NoSuchFileException gone) {
            return; // another backend claimed it first
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().warning("Could not claim market payout " + name + ": " + ex.getMessage());
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(claimed);
        long amount = yaml.getLong("amount", 0L);
        if (amount > 0L) {
            coins.addTransfer(id, amount, true);
            coins.save();
        }
        try {
            Files.deleteIfExists(claimed.toPath());
        } catch (IOException ex) {
            plugin.getLogger().warning("Booked market payout " + name + " but could not delete it: " + ex.getMessage());
        }
        plugin.getLogger().info("[Market] payout " + amount + " coins to " + id + " (" + name + ")");
        Player player = Bukkit.getPlayer(id);
        if (player != null && amount > 0L) {
            String note = yaml.getString("note", "");
            Spoken.line(player, note == null || note.isBlank()
                    ? "§6Bazaar §8» §a+" + String.format(java.util.Locale.US, "%,d", amount) + " coins §7· sold while you were away"
                    : note);
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.5f);
        }
    }

    private File sharedRoot() {
        try {
            File transfer = de.aetherion.core.network.ServerNames.snapshotDir(
                    Bukkit.getPluginManager().getPlugin("AetherionCore"));
            File shared = transfer == null ? null : transfer.getParentFile();
            if (shared != null && shared.isDirectory()) {
                return shared;
            }
        } catch (Throwable ignored) {
            // no Core or no shared folder
        }
        plugin.getLogger().info("Market payouts stay on this server: no shared folder.");
        return null;
    }
}
