package com.lullvane.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The Lullvane server: live status for the main menu and the one-click join. */
public final class LvServer {
    public static final String NAME = "Lullvane";
    public static final String ADDRESS = "play.lullvane.com";
    public static final String WEBSITE = "https://lullvane.com";
    public static final String DISCORD = "https://discord.gg/7BWHJaZChb";

    public enum Status { UNKNOWN, PINGING, ONLINE, OFFLINE }

    private static final long REFRESH_MS = 30_000L;
    private static final long TIMEOUT_MS = 10_000L;
    private static final ServerStatusPinger PINGER = new ServerStatusPinger();
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Lullvane server status");
        t.setDaemon(true);
        return t;
    });

    private static volatile Status status = Status.UNKNOWN;
    /** A ping is running. The status keeps the last result meanwhile, so the menu does not blink every 30 s. */
    private static volatile boolean inFlight;
    private static volatile int online = -1;
    private static volatile int max = -1;
    private static volatile long pingMs = -1;
    private static volatile ServerData probe;
    private static long startedAt = -1;

    private LvServer() {
    }

    public static Status status() {
        return status;
    }

    public static int online() {
        return online;
    }

    public static int max() {
        return max;
    }

    public static long pingMs() {
        return pingMs;
    }

    /** Client tick: drives the ping connection and gives up on a ping that hangs. */
    public static void tick() {
        PINGER.tick();
        if (inFlight) {
            ServerData d = probe;
            if (d != null && isCannotConnect(d.motd)) {
                finish(d, Status.OFFLINE);
            } else if (Util.getMillis() - startedAt > TIMEOUT_MS) {
                PINGER.removeAll();
                finish(d, Status.OFFLINE);
            }
        }
    }

    /** The result of the ping for {@code d}; ignored when a newer ping has started since. */
    private static void finish(ServerData d, Status result) {
        if (d != probe) {
            return;
        }
        status = result;
        inFlight = false;
    }

    /** Pings the server unless a ping is running or ran in the last 30 s. */
    public static void refresh(boolean force) {
        long now = Util.getMillis();
        if (inFlight) {
            return;
        }
        if (!force && startedAt >= 0 && now - startedAt < REFRESH_MS) {
            return;
        }
        startedAt = now;
        ServerData d = new ServerData(NAME, ADDRESS, ServerData.Type.OTHER);
        probe = d;
        inFlight = true;
        if (status == Status.UNKNOWN) {
            status = Status.PINGING; // only the first time: later pings keep showing the last result
        }
        EXEC.execute(() -> {
            try {
                PINGER.pingServer(d, () -> {
                }, () -> {
                    if (d != probe) {
                        return;
                    }
                    if (d.players != null) {
                        online = d.players.online();
                        max = d.players.max();
                    }
                    pingMs = d.ping;
                    finish(d, Status.ONLINE);
                });
                if (isCannotConnect(d.motd)) {
                    finish(d, Status.OFFLINE);
                }
            } catch (Exception e) {
                LullvaneClient.LOG.debug("Lullvane status ping failed", e);
                finish(d, Status.OFFLINE);
            }
        });
    }

    private static boolean isCannotConnect(Component motd) {
        return motd != null && motd.getContents() instanceof TranslatableContents tc
            && "multiplayer.status.cannot_connect".equals(tc.getKey());
    }

    /** One line for the main menu, in the player's language. */
    public static String statusLine() {
        return switch (status) {
            case ONLINE -> online >= 0 ? L.f("title.status.online", online) + " · " + ADDRESS : ADDRESS;
            case OFFLINE -> L.t("title.status.offline");
            default -> L.t("title.status.pinging");
        };
    }

    /**
     * Connects to Lullvane. Uses the player's server list entry when there is one (so their resource pack choice is
     * kept); otherwise a fresh entry that accepts the server pack, which is what the modpack promises.
     */
    public static void join(Screen parent) {
        Minecraft mc = Minecraft.getInstance();
        ServerData data = null;
        try {
            ServerList list = new ServerList(mc);
            list.load();
            for (int i = 0; i < list.size(); i++) {
                ServerData d = list.get(i);
                if (d != null && isLullvane(d.ip)) {
                    data = d;
                    break;
                }
            }
        } catch (Exception e) {
            LullvaneClient.LOG.warn("Could not read the server list", e);
        }
        if (data == null) {
            data = new ServerData(NAME, ADDRESS, ServerData.Type.OTHER);
            data.setResourcePackStatus(ServerData.ServerPackStatus.ENABLED);
        }
        ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(data.ip), data, false, null);
    }

    public static boolean isLullvane(String ip) {
        if (ip == null) {
            return false;
        }
        String s = ip.trim().toLowerCase(Locale.ROOT);
        int colon = s.lastIndexOf(':');
        if (colon > 0 && s.indexOf(':') == colon) {
            s = s.substring(0, colon);
        }
        return s.equals(ADDRESS) || s.equals("lullvane.com");
    }
}
