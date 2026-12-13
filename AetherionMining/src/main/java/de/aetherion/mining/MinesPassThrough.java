package de.aetherion.mining;

import de.aetherion.core.AetherionCore;
import de.aetherion.core.network.NetworkRouter;
import de.aetherion.core.network.RouteBook;
import de.aetherion.core.network.ServerNames;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * The mine server (mmo-m) lost Jawcamp and the old mines in the 2026-12 cleanup (audit row R3). Since 2026-12-13 it
 * hosts the Lullveins (Robb: the load goes over the network); then this pass-through stands aside and the Lullveins
 * take everyone who joins. Only when the sphere is not hosted here (lullveins.yml {@code host: main} or off) a
 * character whose ledger still names it lands there once and is sent on to the main world: a short wait after the
 * join (the arrival settles first), then again every few seconds while the player is still here.
 */
final class MinesPassThrough implements Listener {

    private static final String DEPART_UP = "§e✦ §7The cage hauls you back up to daylight…";
    private static final long FIRST_TRY_TICKS = 40L;
    private static final long RETRY_TICKS = 200L;

    private final AetherionMining plugin;

    MinesPassThrough(AetherionMining plugin) {
        this.plugin = plugin;
    }

    /** This backend is the network's mine server, and not the main world. */
    static boolean mineServer() {
        NetworkRouter router = router();
        return router != null && router.serverFor("mines").equalsIgnoreCase(router.here())
                && !ServerNames.isMain(router.here());
    }

    /** The Lullveins live on this server: whoever joins is theirs. */
    private boolean lullveinsHere() {
        de.aetherion.mining.lullveins.Lullveins lull = plugin.getLullveins();
        return lull != null && lull.hostedHere();
    }

    private static NetworkRouter router() {
        AetherionCore core = AetherionCore.get();
        return core == null ? null : core.router();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (lullveinsHere()) {
            return;
        }
        Player player = event.getPlayer();
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }
                if (lullveinsHere()) {
                    cancel();
                    return;
                }
                NetworkRouter router = router();
                if (router == null || !router.canTravel()) {
                    return;
                }
                router.travel(player, router.serverFor("main"), RouteBook.Kind.NONE, "", DEPART_UP, "mines-exit");
            }
        }.runTaskTimer(plugin, FIRST_TRY_TICKS, RETRY_TICKS);
    }
}
