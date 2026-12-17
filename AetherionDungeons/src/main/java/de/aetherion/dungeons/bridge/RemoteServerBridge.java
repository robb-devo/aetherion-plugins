package de.aetherion.dungeons.bridge;

import de.aetherion.core.network.CharacterHost;
import de.aetherion.core.network.CharacterStore;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The Dungeon Gate's side of the network: role, target and return server, and the gate wording.
 * <p>
 * The character itself moves through Core's {@link CharacterHost}, the same host mmo-c / mmo-i run, built here
 * from this plugin's {@code remote-transfer} config with {@link CharacterStore.Policy#gate}. Portal,
 * {@code /dungeon hub}, {@code /dhub}, the Dev Menu floor buttons and the pending-floor auto-enter all end in
 * {@link #send}: pack the character once, freeze, Connect. The local copy is only emptied
 * when the player really leaves; if the proxy never moves them, the untouched snapshot is taken back.
 *
 * <p>Since 2026-12-17 the floors can run on servers of their own ({@code floors.servers} on the Undercroft's server,
 * {@code role: floor} with {@code floor.number} on each floor server): a party crosses from the Undercroft to its
 * floor's server for the run and comes back up after it. On a floor server {@code target-server} is the Undercroft's.
 */
public final class RemoteServerBridge {

    private final CharacterHost host;
    private final boolean enabled;
    private final String targetServer;
    private final String returnServer;
    private final boolean dungeonRole;
    private final boolean floorRole;
    private final int floorNumber;
    private final Map<Integer, String> floorServers = new TreeMap<>();
    private final File deepDir;

    public RemoteServerBridge(Plugin plugin) {
        plugin.saveDefaultConfig();
        var config = plugin.getConfig();
        String role = config.getString("role", "hub");
        this.dungeonRole = "dungeon".equalsIgnoreCase(role);
        this.floorRole = "floor".equalsIgnoreCase(role);
        this.floorNumber = floorRole ? Math.max(1, config.getInt("floor.number", 1)) : 0;
        this.enabled = config.getBoolean("remote-transfer.enabled", false);
        this.targetServer = config.getString("remote-transfer.target-server", "mmo-d");
        this.returnServer = config.getString("remote-transfer.return-server", "mmo-r");
        var servers = config.getConfigurationSection("floors.servers");
        if (servers != null && enabled) {
            for (String key : servers.getKeys(false)) {
                String name = servers.getString(key, "");
                try {
                    if (name != null && !name.isBlank()) {
                        floorServers.put(Integer.parseInt(key.trim()), name.trim().toLowerCase(Locale.ROOT));
                    }
                } catch (NumberFormatException ignored) {
                    plugin.getLogger().warning("floors.servers: '" + key + "' is not a floor number.");
                }
            }
        }
        File transfer = transferDir(plugin);
        this.deepDir = deepDir(plugin, transfer);

        List<String> peers = new ArrayList<>(List.of(targetServer, returnServer));
        peers.addAll(floorServers.values());
        CharacterStore store = new CharacterStore(plugin, transfer, thisServer(plugin, role),
                CharacterStore.Policy.gate(role));
        this.host = new CharacterHost(plugin, store, new CharacterHost.Settings(
                enabled && config.getBoolean("remote-transfer.character-sync", true),
                config.getLong("remote-transfer.arrival-wait-ms", 6000L),
                config.getLong("remote-transfer.connect-timeout-ms", 8000L),
                false,
                peers));
        plugin.getLogger().info("Dungeon role=" + role
                + (floorRole ? " floor=" + floorNumber : "")
                + (floorServers.isEmpty() ? "" : " floors=" + floorServers)
                + " remoteTransfer=" + enabled
                + " target=" + targetServer
                + " here=" + store.serverName()
                + " transfer=v" + CharacterStore.CHAR_VERSION
                + " character-sync=" + host.settings().sync()
                + " dir=" + store.directory().getAbsolutePath());
    }

    /** {@code remote-transfer.shared-dir}: absolute, or relative to the plugin folder; blank = own folder. */
    private static File transferDir(Plugin plugin) {
        String configured = plugin.getConfig().getString("remote-transfer.shared-dir", "");
        if (configured == null || configured.isBlank()) {
            return new File(plugin.getDataFolder(), "transfer-snapshots");
        }
        File candidate = new File(configured);
        return candidate.isAbsolute() ? candidate : new File(plugin.getDataFolder(), configured);
    }

    /**
     * The Deep's folder all its servers share ({@code floors.shared-dir}): blank = beside the shared character folder
     * ({@code <shared>/../deep}), or this plugin's own {@code deep} folder when the characters do not travel through
     * a shared one.
     */
    private static File deepDir(Plugin plugin, File transfer) {
        String configured = plugin.getConfig().getString("floors.shared-dir", "");
        if (configured != null && !configured.isBlank()) {
            File candidate = new File(configured.trim());
            return candidate.isAbsolute() ? candidate : new File(plugin.getDataFolder(), configured.trim());
        }
        String shared = plugin.getConfig().getString("remote-transfer.shared-dir", "");
        if (shared == null || shared.isBlank() || transfer.getAbsoluteFile().getParentFile() == null) {
            return new File(plugin.getDataFolder(), "deep");
        }
        return new File(transfer.getAbsoluteFile().getParentFile(), "deep");
    }

    /** Velocity name of this backend: {@code remote-transfer.this-server}, else target (dungeon) / return (hub). */
    private static String thisServer(Plugin plugin, String role) {
        var config = plugin.getConfig();
        String configured = config.getString("remote-transfer.this-server", "");
        String fallback;
        if ("floor".equalsIgnoreCase(role)) {
            // a floor's server is never the Undercroft's nor the main world's: mmo-d<N> unless named
            fallback = "mmo-d" + Math.max(1, config.getInt("floor.number", 1));
        } else if ("dungeon".equalsIgnoreCase(role)) {
            fallback = config.getString("remote-transfer.target-server", "mmo-d");
        } else {
            fallback = config.getString("remote-transfer.return-server", "mmo-r");
        }
        String resolved = configured == null || configured.isBlank() ? fallback : configured;
        return resolved == null || resolved.isBlank() ? role : resolved.trim().toLowerCase(Locale.ROOT);
    }

    /** The character host of this backend (pack, apply, freeze, ledger). */
    public CharacterHost host() {
        return host;
    }

    public boolean isDungeonRole() {
        return dungeonRole;
    }

    /** The main world's server: only the gate stands there. */
    public boolean isHubRole() {
        return !dungeonRole && !floorRole;
    }

    /** A server that runs one floor of the Deep, and nothing else. */
    public boolean isFloorRole() {
        return floorRole;
    }

    /** The floor a floor server runs (0 elsewhere). */
    public int floorNumber() {
        return floorNumber;
    }

    /** The server that runs a floor, or null when this server runs it itself. */
    public String floorServer(int floor) {
        return floorServers.get(floor);
    }

    public Map<Integer, String> floorServers() {
        return Map.copyOf(floorServers);
    }

    /** The Deep's shared folder (tickets, the floors' state, records). */
    public File deepDir() {
        return deepDir;
    }

    public boolean enabled() {
        return enabled;
    }

    /** Hub with remote-transfer: every dungeon floor runs on mmo-d. */
    public boolean remoteDungeonsEnabled() {
        return enabled && isHubRole();
    }

    public String targetServer() {
        return targetServer;
    }

    public String returnServer() {
        return returnServer;
    }

    public boolean transferToDungeon(Player player) {
        return transferToDungeon(player, 0, false);
    }

    /**
     * @param pendingFloor 0 = land in dungeon hub only; 1–3 / 6 = auto-enter that floor on mmo-d
     */
    public boolean transferToDungeon(Player player, int pendingFloor, boolean bossOnly) {
        return send(player, targetServer, pendingFloor, bossOnly, pendingFloor > 0 ? "floor" : "dungeon-hub");
    }

    public boolean transferHome(Player player) {
        return send(player, returnServer, 0, false, "home");
    }

    /** Undercroft to a floor's server, for the run of the party's ticket. */
    public boolean transferToFloor(Player player, int floor) {
        String server = floorServer(floor);
        return server != null && send(player, server, floor, false, "floor");
    }

    /** A floor's server back up to the Undercroft. */
    public boolean transferToUndercroft(Player player) {
        return send(player, targetServer, 0, false, "deep-up");
    }

    /**
     * The single hop: pack once, freeze, Connect. Returns false when nothing left this server.
     *
     * @param pendingFloor dungeon floor to open on arrival (0 = none)
     */
    public boolean send(Player player, String server, int pendingFloor, boolean bossOnly, String reason) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        if (!enabled || server == null || server.isBlank()) {
            return false;
        }
        // blank: Core says nothing in chat on departure; the gate's own sound and the arrival card say it
        return host.send(player, server, reason, "", pendingFloor, bossOnly);
    }
}
