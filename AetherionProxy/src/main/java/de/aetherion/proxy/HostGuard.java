package de.aetherion.proxy;

import com.velocitypowered.api.event.ResultedEvent;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.event.proxy.ProxyPingEvent;
import com.velocitypowered.api.proxy.InboundConnection;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.net.InetSocketAddress;
import java.util.Locale;

/**
 * Only lullvane.com leads here. A client names the address it was told to open in its handshake; any other
 * name that still points at this host (an old domain, the bare IP) gets no server-list answer and no login.
 * Connections from this machine itself (status checks, test bots) are let through under any name.
 */
final class HostGuard {

    private static final String DOMAIN = "lullvane.com";
    private static final Component WRONG_ADDRESS = MiniMessage.miniMessage().deserialize(
            "<gradient:#F2C46B:#C99BFF><b>Lullvane</b></gradient>\n\n"
                    + "<gray>This address is gone. Join with</gray> <white>play.lullvane.com</white>\n"
                    + "<gray>Diese Adresse gibt es nicht mehr. Komm über</gray> <white>play.lullvane.com</white>");

    static boolean allowed(String host) {
        if (host == null) {
            return false;
        }
        String name = host.toLowerCase(Locale.ROOT);
        while (name.endsWith(".")) {
            name = name.substring(0, name.length() - 1);
        }
        return name.equals(DOMAIN) || name.endsWith("." + DOMAIN);
    }

    private static boolean allowed(InboundConnection connection) {
        InetSocketAddress from = connection.getRemoteAddress();
        if (from != null && from.getAddress() != null && from.getAddress().isLoopbackAddress()) {
            return true;
        }
        return allowed(connection.getVirtualHost().map(InetSocketAddress::getHostString).orElse(null));
    }

    @Subscribe
    public void onPing(ProxyPingEvent event) {
        if (!allowed(event.getConnection())) {
            event.setResult(ResultedEvent.GenericResult.denied());
        }
    }

    @Subscribe
    public void onLogin(PreLoginEvent event) {
        if (!allowed(event.getConnection())) {
            event.setResult(PreLoginEvent.PreLoginComponentResult.denied(WRONG_ADDRESS));
        }
    }
}
