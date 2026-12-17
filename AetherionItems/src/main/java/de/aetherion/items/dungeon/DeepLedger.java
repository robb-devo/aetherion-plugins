package de.aetherion.items.dungeon;

import de.aetherion.core.api.PlayerDataPart;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * What a player owns of the Deep that is no item: Tallies (the Deep's coin) and the Core shards of each floor.
 * Counters on the player, one small file each, carried between backends as the {@link PlayerDataPart} {@code deep}.
 */
public final class DeepLedger implements PlayerDataPart {

    public static final String PART_ID = "deep";

    private static final class Account {
        private long tallies;
        private final int[] shards = new int[DungeonLadder.RUNGS];
    }

    private final File folder;
    private final Logger log;
    private final Map<UUID, Account> accounts = new ConcurrentHashMap<>();

    public DeepLedger(File folder, Logger log) {
        this.folder = folder;
        this.log = log;
    }

    public long tallies(UUID player) {
        return player == null ? 0L : account(player).tallies;
    }

    /** Adds (or with a negative amount takes) Tallies; never below zero. */
    public void addTallies(UUID player, long amount) {
        if (player == null || amount == 0L) {
            return;
        }
        Account account = account(player);
        synchronized (account) {
            account.tallies = Math.max(0L, account.tallies + amount);
        }
        save(player, account);
    }

    /** Takes the price if the player has it. */
    public boolean pay(UUID player, long price) {
        if (player == null || price < 0L) {
            return false;
        }
        Account account = account(player);
        synchronized (account) {
            if (account.tallies < price) {
                return false;
            }
            account.tallies -= price;
        }
        save(player, account);
        return true;
    }

    public int shards(UUID player, int floor) {
        if (player == null || floor < 1 || floor > DungeonLadder.RUNGS) {
            return 0;
        }
        return account(player).shards[floor - 1];
    }

    public void addShards(UUID player, int floor, int amount) {
        if (player == null || amount == 0 || floor < 1 || floor > DungeonLadder.RUNGS) {
            return;
        }
        Account account = account(player);
        synchronized (account) {
            account.shards[floor - 1] = Math.max(0, account.shards[floor - 1] + amount);
        }
        save(player, account);
    }

    /** Takes {@link DungeonLadder#SHARDS_PER_CORE} shards of a floor if they are there. */
    public boolean takeCoreShards(UUID player, int floor) {
        if (player == null || floor < 1 || floor > DungeonLadder.RUNGS) {
            return false;
        }
        Account account = account(player);
        synchronized (account) {
            if (account.shards[floor - 1] < DungeonLadder.SHARDS_PER_CORE) {
                return false;
            }
            account.shards[floor - 1] -= DungeonLadder.SHARDS_PER_CORE;
        }
        save(player, account);
        return true;
    }

    /** Drops the copy in memory (the player left); the file stays. */
    public void forget(UUID player) {
        if (player != null) {
            accounts.remove(player);
        }
    }

    // ------------------------------------------------------------------ between backends

    @Override
    public String id() {
        return PART_ID;
    }

    @Override
    public String export(UUID player) {
        // never blank: the other backend's copy must follow an emptied one too
        return write(account(player)).saveToString();
    }

    @Override
    public void importData(UUID player, String yaml) {
        YamlConfiguration in = new YamlConfiguration();
        if (yaml != null && !yaml.isBlank()) {
            try {
                in.loadFromString(yaml);
            } catch (InvalidConfigurationException unreadable) {
                log.warning("Deep ledger of " + player + " arrived unreadable, the local one stays.");
                return;
            }
        }
        Account account = read(in);
        accounts.put(player, account);
        save(player, account);
    }

    // ------------------------------------------------------------------ files

    private Account account(UUID player) {
        return accounts.computeIfAbsent(player, id -> {
            File file = file(id);
            return file.isFile() ? read(YamlConfiguration.loadConfiguration(file)) : new Account();
        });
    }

    private static Account read(YamlConfiguration yaml) {
        Account account = new Account();
        account.tallies = Math.max(0L, yaml.getLong("tallies", 0L));
        for (int floor = 1; floor <= DungeonLadder.RUNGS; floor++) {
            account.shards[floor - 1] = Math.max(0, yaml.getInt("shards." + floor, 0));
        }
        return account;
    }

    private static YamlConfiguration write(Account account) {
        YamlConfiguration out = new YamlConfiguration();
        out.set("v", 1);
        synchronized (account) {
            out.set("tallies", account.tallies);
            for (int floor = 1; floor <= DungeonLadder.RUNGS; floor++) {
                out.set("shards." + floor, account.shards[floor - 1]);
            }
        }
        return out;
    }

    private void save(UUID player, Account account) {
        if (folder == null) {
            return;
        }
        try {
            if (!folder.isDirectory() && !folder.mkdirs()) {
                throw new IOException("cannot create " + folder.getName());
            }
            write(account).save(file(player));
        } catch (IOException failed) {
            log.warning("Deep ledger of " + player + " could not be saved: " + failed.getMessage());
        }
    }

    private File file(UUID player) {
        return new File(folder, player + ".yml");
    }
}
