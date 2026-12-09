package de.aetherion.items.hud;

import de.aetherion.core.api.HudCanvas;
import de.aetherion.core.api.HudTop;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

/**
 * One invisible boss bar per player whose title is the whole HUD (status frame, radar, the cards under it and the
 * focus element under the crosshair).
 *
 * <p>Why a boss bar: the client fades an ActionBar two seconds after the last packet and any other
 * ActionBar replaces it, so a HUD on it blinks on lag and whenever something else talks. A boss bar title
 * stays until it is changed. The bar is BLUE with no progress; the pack's BLUE background is clear (no other
 * bar on the network is BLUE) and the text shader moves the title's glyphs into place (rendertype_text.vsh). It has to
 * be the player's first bar: it is shown on join before anything else, and Core's {@link HudTop} (which decides
 * the one real bar under it) puts that bar back behind the carrier whenever the carrier is created anew.
 */
public final class HudCarrier implements Listener {

    private final Map<UUID, BossBar> bars = new ConcurrentHashMap<>();
    private final Map<UUID, Component> shown = new ConcurrentHashMap<>();
    private final BooleanSupplier enabled;

    public HudCarrier(BooleanSupplier enabled) {
        this.enabled = enabled;
    }

    /** Puts {@code title} on the player's carrier (creating it if needed); a repeat title sends nothing. */
    public void show(Player player, Component title) {
        UUID id = player.getUniqueId();
        BossBar bar = bars.get(id);
        if (bar == null) {
            bar = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
            bars.put(id, bar);
            shown.remove(id);
            // shown first, the top bar (if any) goes back behind it; no redraw from inside this one
            boolean mine = HudCanvas.beginPaint();
            try {
                HudTop.carrier(player, bar);
            } finally {
                if (mine) {
                    HudCanvas.endPaint();
                }
            }
        }
        Component last = shown.put(id, title);
        if (!title.equals(last)) {
            bar.name(title);
        }
    }

    /** True while this player has a carrier on screen. */
    public boolean up(Player player) {
        return player != null && bars.containsKey(player.getUniqueId());
    }

    public void hide(Player player) {
        UUID id = player.getUniqueId();
        shown.remove(id);
        BossBar bar = bars.remove(id);
        if (bar != null) {
            player.hideBossBar(bar);
            HudTop.carrierGone(player, bar);
        }
    }

    public void forget(UUID playerId) {
        bars.remove(playerId);
        shown.remove(playerId);
    }

    /** Plugin disable: take every carrier off its player so a reload starts clean. */
    public void shutdown() {
        for (Map.Entry<UUID, BossBar> entry : bars.entrySet()) {
            Player player = org.bukkit.Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                player.hideBossBar(entry.getValue());
                HudTop.carrierGone(player, entry.getValue());
            }
        }
        bars.clear();
        shown.clear();
    }

    /** First thing on join, so the carrier is the top bar and every other bar stacks below it. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        if (enabled.getAsBoolean()) {
            show(event.getPlayer(), Component.empty());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        forget(event.getPlayer().getUniqueId());
    }
}
