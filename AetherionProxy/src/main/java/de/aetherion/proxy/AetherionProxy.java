package de.aetherion.proxy;

import com.google.inject.Inject;
import com.velocitypowered.api.event.ResultedEvent;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.player.PlayerResourcePackStatusEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.event.player.ServerResourcePackSendEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;

import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * The network's one resource pack, sent by the proxy when a player first lands on a backend.
 *
 * <p>Backends advertise no pack. A pack pushed by a backend makes the client reload all its resources on
 * every server switch, even when it is the same pack; sent once from here, it stays applied while the
 * player moves between hub, mmo-r, mmo-d, mmo-c and mmo-i. The SHA-1 is read from the served zip and checked
 * every minute, so a pack swap is just: replace the zip. Players online get the new pack within a minute.
 *
 * <p>Since 2026-12-01 the backend a player stands on hears how far the pack is ({@link PackStatus}): the hub
 * greets when the pack is in.
 */
@Plugin(id = "aetherion-proxy", name = "AetherionProxy", version = "1.0.0",
        description = "Sends the Aetherion resource pack once per session; lets the test bots in.", authors = {"Robb"})
public final class AetherionProxy {

    private final ProxyServer proxy;
    private final ResourcePack pack;
    private final PackStatus status = new PackStatus();
    private final Logger logger;
    /** The ops scripts touch this file ({@code ae-proxy-reload.sh}): there is no RCON on Velocity and no Crafty any more. */
    private final Path reloadRequest;
    private final TestBotDoor botDoor;

    @Inject
    public AetherionProxy(ProxyServer proxy, Logger logger, @DataDirectory Path dataDirectory) {
        this.proxy = proxy;
        this.logger = logger;
        this.pack = new ResourcePack(this, proxy, logger, dataDirectory, status);
        this.reloadRequest = dataDirectory.resolve("reload.request");
        this.botDoor = new TestBotDoor(logger, dataDirectory);
    }

    @Subscribe
    public void onInitialize(ProxyInitializeEvent event) {
        // registered so that PluginMessageEvent is raised for it: nobody but the proxy speaks on this channel
        proxy.getChannelRegistrar().register(PackStatus.CHANNEL);
        logger.info("Pack status: the backend a player stands on hears how far the pack is ({})", PackStatus.CHANNEL.getId());
        pack.reload(null);
        botDoor.reload();
        proxy.getEventManager().register(this, botDoor);
        proxy.getScheduler().buildTask(this, () -> pack.reload(null))
                .delay(1, TimeUnit.MINUTES)
                .repeat(1, TimeUnit.MINUTES)
                .schedule();
        proxy.getCommandManager().register(
                proxy.getCommandManager().metaBuilder("aepack").plugin(this).build(), new PackCommand(pack));
        proxy.getScheduler().buildTask(this, this::checkReloadRequest)
                .delay(5, TimeUnit.SECONDS)
                .repeat(5, TimeUnit.SECONDS)
                .schedule();
    }

    /** A {@code reload.request} file in the plugin folder runs {@code velocity reload} once, then goes away. */
    private void checkReloadRequest() {
        botDoor.reload();
        try {
            if (!java.nio.file.Files.deleteIfExists(reloadRequest)) {
                return;
            }
        } catch (java.io.IOException ex) {
            logger.warn("Could not clear {}: {}", reloadRequest, ex.getMessage());
            return;
        }
        logger.info("reload.request found: running velocity reload");
        proxy.getCommandManager().executeAsync(proxy.getConsoleCommandSource(), "velocity reload")
                .thenAccept(ok -> logger.info("velocity reload {}", ok ? "done" : "failed"));
    }

    /** First backend of the session only; later switches keep the pack the client already has. */
    @Subscribe
    public void onServerConnected(ServerPostConnectEvent event) {
        if (event.getPreviousServer() == null) {
            pack.offer(event.getPlayer());
        } else {
            status.repeat(event.getPlayer());
        }
    }

    /** The client's answers to our pack go on to the backend the player stands on. */
    @Subscribe
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        if (!pack.isOurs(event.getPackId())) {
            return;
        }
        String word = PackStatus.word(event.getStatus().name());
        if (word != null) {
            status.say(event.getPlayer(), word);
        }
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        status.forget(event.getPlayer());
    }

    /** A client (or a backend) that speaks on the pack channel is not passed on: only the proxy knows. */
    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (PackStatus.CHANNEL.equals(event.getIdentifier())) {
            event.setResult(PluginMessageEvent.ForwardResult.handled());
        }
    }

    /** A backend that still advertises our zip would re-push it on every switch: the proxy owns it. */
    @Subscribe
    public void onBackendPack(ServerResourcePackSendEvent event) {
        if (pack.isOurs(event.getReceivedResourcePack().getUrl())) {
            event.setResult(ResultedEvent.GenericResult.denied());
        }
    }
}
