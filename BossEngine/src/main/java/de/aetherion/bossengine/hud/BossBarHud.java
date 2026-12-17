package de.aetherion.bossengine.hud;

import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.bossengine.model.BossPhase;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.BarSync;
import de.aetherion.core.api.HudTop;
import de.aetherion.bossengine.util.TextUtil;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One bar per player, only while they are at the fight: the boss's own plate where it has one (the rite bosses and
 * the Pathwarden, {@link BarChrome.Plate}), else the yellow bar in the boss frame (medallion + skull).
 * Leaves on world-change, death, or 15s without hits once they walk off. Claimed through Core's {@link HudTop}
 * as a boss bar: it takes the top, whatever was there waits as a card under the compass.
 */
public class BossBarHud {

    private static final double VIEW_RADIUS = 32.0;
    private static final long COMBAT_MEMORY_MS = 15_000L;

    /** The bosses with a plate of their own (pack art; the rest keep the gold boss frame). */
    private static final Map<String, BarChrome.Plate> PLATES = Map.ofEntries(
            Map.entry("bridge_troll", BarChrome.Plate.TROLL),
            Map.entry("hollow_lurker", BarChrome.Plate.LURKER),
            Map.entry("mcnugget", BarChrome.Plate.NUGGET),
            Map.entry("skuldugery", BarChrome.Plate.ARCHER),
            Map.entry("pathwarden", BarChrome.Plate.WARDEN),
            // the Exile
            Map.entry("hollow_sun", BarChrome.Plate.SUN),
            Map.entry("hanging_saint", BarChrome.Plate.SAINT),
            Map.entry("helios_herald", BarChrome.Plate.HERALD),
            Map.entry("helios_requiem", BarChrome.Plate.HELIOS),
            Map.entry("world_eater_unbroken", BarChrome.Plate.UNBROKEN),
            Map.entry("world_eater", BarChrome.Plate.NIHIL),
            Map.entry("dungeon_aetherion", BarChrome.Plate.AETHERION),
            Map.entry("dungeon_sentinel", BarChrome.Plate.SENTINEL),
            Map.entry("dungeon_frostbound", BarChrome.Plate.FROSTBOUND),
            Map.entry("dungeon_sovereign", BarChrome.Plate.SOVEREIGN));
    /** How long the health takes to sweep in once the boss stands. */
    private static final long REVEAL_MS = 1_100L;
    /** How long what a hit took stays lit, and how fast it drains after that (share of the bar per ms). */
    private static final long PALE_HOLD_MS = 450L;
    private static final double PALE_DRAIN_PER_MS = 0.0006;
    private static final double[] NO_PIPS = new double[0];

    /** What a plate remembers between two paints. */
    private static final class PlateState {
        long revealAt;
        long paintedAt;
        long holdUntil;
        double pale;
        double last;

        PlateState(long now) {
            this.revealAt = now;
            this.paintedAt = now;
        }
    }

    private final Map<UUID, BossBar> bars = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> viewers = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> shownForPlayer = new ConcurrentHashMap<>();
    private final Map<UUID, PlateState> plates = new ConcurrentHashMap<>();

    public void tick(Collection<BossInstance> active) {
        Set<UUID> living = new HashSet<>();
        Map<UUID, BossInstance> byId = new HashMap<>();
        for (BossInstance instance : active) {
            if (instance.getEntity() == null || !instance.isEncounterActive()) {
                continue;
            }
            living.add(instance.getInstanceId());
            byId.put(instance.getInstanceId(), instance);
            paint(instance);
            dropStaleAggro(instance);
        }
        bars.entrySet().removeIf(entry -> {
            if (living.contains(entry.getKey())) {
                return false;
            }
            hide(entry.getKey(), entry.getValue());
            return true;
        });

        Map<UUID, BossInstance> pick = new HashMap<>();
        for (BossInstance instance : byId.values()) {
            LivingEntity entity = instance.getEntity();
            if (entity == null || entity.getWorld() == null) {
                continue;
            }
            for (Player player : entity.getWorld().getPlayers()) {
                if (!eligible(player, instance)) {
                    continue;
                }
                BossInstance current = pick.get(player.getUniqueId());
                if (current == null || better(player, instance, current)) {
                    pick.put(player.getUniqueId(), instance);
                }
            }
        }

        Set<UUID> claimed = new HashSet<>(pick.keySet());
        shownForPlayer.entrySet().removeIf(entry -> {
            if (claimed.contains(entry.getKey())) {
                return false;
            }
            detach(entry.getKey(), entry.getValue());
            return true;
        });

        for (Map.Entry<UUID, BossInstance> entry : pick.entrySet()) {
            showOnly(entry.getKey(), entry.getValue());
        }
    }

    public void refresh(BossInstance instance) {
        if (instance == null) {
            return;
        }
        paint(instance);
    }

    public void hidePlayer(Player player) {
        if (player == null) {
            return;
        }
        UUID playerId = player.getUniqueId();
        UUID instanceId = shownForPlayer.remove(playerId);
        if (instanceId != null) {
            detach(playerId, instanceId);
        }
        for (BossBar bar : bars.values()) {
            HudTop.hide(player, bar);
        }
    }

    public void hideAll() {
        bars.forEach(this::hide);
        bars.clear();
        viewers.clear();
        shownForPlayer.clear();
        plates.clear();
    }

    public void hide(BossInstance instance) {
        if (instance == null) {
            return;
        }
        BossBar bar = bars.remove(instance.getInstanceId());
        if (bar != null) {
            hide(instance.getInstanceId(), bar);
        }
    }

    private void paint(BossInstance instance) {
        if (instance.getEntity() == null) {
            return;
        }
        BossBar bar = bars.computeIfAbsent(instance.getInstanceId(), id ->
                Bukkit.createBossBar("", BarColor.YELLOW, BarStyle.SEGMENTED_20)
        );
        float progress = (float) Math.max(0, Math.min(1, instance.healthPercent() / 100.0));
        String title = TextUtil.color(instance.replacePlaceholders(
                instance.getTemplate().getDisplayName()
                        + " &8• &f{health}&8/&f{max-health}"
                        + (instance.isTransitioning() ? " &e✦" : "")
        ));
        BarChrome.Plate plate = PLATES.get(instance.getTemplate().getId().toLowerCase(java.util.Locale.ROOT));
        if (plate != null && paintPlate(instance, bar, plate, title, progress)) {
            return;
        }
        plates.remove(instance.getInstanceId());
        HudTop.look(bar, 0, null);
        BarSync.style(bar, BarStyle.SEGMENTED_20);
        BarSync.progress(bar, progress);
        BarSync.title(bar, BarChrome.legacy(BarChrome.Family.BOSS, BarChrome.Icon.SKULL, title));
        if (instance.isTransitioning() || instance.isCinematicDying()) {
            BarSync.color(bar, BarColor.WHITE);
        } else if (progress <= 0.5f) {
            BarSync.color(bar, BarColor.RED);
        } else {
            BarSync.color(bar, BarColor.YELLOW);
        }
        BarSync.visible(bar, true);
    }

    /**
     * The boss's own plate: everything is painted by the title on the clear bar. While the boss makes its entrance
     * the plate hangs empty; the moment it stands, its health sweeps in. What a hit takes stays lit pale for a beat
     * and then drains, and the fill changes colour once the fight has turned. False when the plate cannot be drawn.
     */
    private boolean paintPlate(BossInstance instance, BossBar bar, BarChrome.Plate plate, String title, double health) {
        long now = System.currentTimeMillis();
        PlateState state = plates.computeIfAbsent(instance.getInstanceId(), id -> new PlateState(now));
        boolean arriving = instance.isArriving();
        if (arriving) {
            state.revealAt = now;
        }
        double reveal = arriving ? 0.0 : Math.min(1.0, (now - state.revealAt) / (double) REVEAL_MS);
        double shown = health;
        if (reveal < 1.0) {
            double rest = 1.0 - reveal;
            shown = health * (1.0 - rest * rest * rest);
            state.pale = shown;
        } else {
            if (health < state.last - 1.0e-9) {
                state.holdUntil = now + PALE_HOLD_MS;
            }
            if (state.pale < health) {
                state.pale = health;
            } else if (now >= state.holdUntil) {
                state.pale = Math.max(health, state.pale - (now - state.paintedAt) * PALE_DRAIN_PER_MS);
            }
        }
        state.last = health;
        state.paintedAt = now;

        boolean turning = instance.isTransitioning() || instance.isCinematicDying();
        boolean late = late(instance, health);
        int rgb = turning && (now / 150L) % 2L == 0L ? 0xFFFFFF : plate.rgb(late || turning);
        String painted = BarChrome.plate(plate, title, shown, state.pale, rgb, pips(instance, health));
        if (painted == null) {
            return false;
        }
        BarSync.style(bar, BarStyle.SOLID);
        BarSync.color(bar, BarColor.BLUE);
        BarSync.progress(bar, 0.0);
        BarSync.title(bar, painted);
        HudTop.look(bar, health, late
                ? net.kyori.adventure.bossbar.BossBar.Color.RED
                : net.kyori.adventure.bossbar.BossBar.Color.YELLOW);
        BarSync.visible(bar, true);
        return true;
    }

    /** The fight has turned: a later phase than the first, or little health left. */
    private static boolean late(BossInstance instance, double health) {
        BossPhase phase = instance.getCurrentPhase();
        return health <= 0.3 || (phase != null && phase.getHealthPercent() < 100.0);
    }

    /** Where the phases still ahead begin, as shares of the bar. */
    private static double[] pips(BossInstance instance, double health) {
        List<BossPhase> phases = instance.getTemplate().getPhases();
        if (phases == null || phases.isEmpty()) {
            return NO_PIPS;
        }
        double[] out = new double[phases.size()];
        int n = 0;
        for (BossPhase phase : phases) {
            double share = phase.getHealthPercent() / 100.0;
            if (share > 0.0 && share < 1.0 && share < health) {
                out[n++] = share;
            }
        }
        return n == out.length ? out : java.util.Arrays.copyOf(out, n);
    }

    private void showOnly(UUID playerId, BossInstance instance) {
        UUID previous = shownForPlayer.put(playerId, instance.getInstanceId());
        if (previous != null && !previous.equals(instance.getInstanceId())) {
            detach(playerId, previous);
        }
        BossBar bar = bars.get(instance.getInstanceId());
        Player player = Bukkit.getPlayer(playerId);
        if (bar == null || player == null) {
            return;
        }
        Set<UUID> current = viewers.computeIfAbsent(instance.getInstanceId(), id -> ConcurrentHashMap.newKeySet());
        if (current.add(playerId)) {
            // the boss owns the top; the quest (or event) bar steps down to a card under the compass
            HudTop.show(player, bar, HudTop.Tier.BOSS);
        }
    }

    private void detach(UUID playerId, UUID instanceId) {
        Set<UUID> current = viewers.get(instanceId);
        if (current != null) {
            current.remove(playerId);
        }
        BossBar bar = bars.get(instanceId);
        if (bar != null) {
            HudTop.hide(playerId, bar);
        }
    }

    private boolean eligible(Player player, BossInstance instance) {
        LivingEntity entity = instance.getEntity();
        if (player == null || entity == null || !player.isValid() || player.isDead()) {
            return false;
        }
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        if (!player.getWorld().equals(entity.getWorld())) {
            return false;
        }
        if (instance.script() != null && instance.script().ownsBossBar()) {
            return false;
        }
        // Last Seed: whole dedicated world is the arena — always show boss HP, never quest HUD.
        String id = instance.getTemplate().getId();
        if ("world_eater".equalsIgnoreCase(id) || "world_eater_unbroken".equalsIgnoreCase(id)) {
            de.aetherion.bossengine.instance.worldeater.WorldEaterSite site =
                    de.aetherion.bossengine.instance.worldeater.WorldEaterSite.get();
            if (site != null && site.isSiteWorld(player.getWorld())) {
                return true;
            }
        }
        double distSq = player.getLocation().distanceSquared(entity.getLocation());
        boolean nearby = distSq <= VIEW_RADIUS * VIEW_RADIUS;
        boolean recent = instance.getDamageTracker().hitRecently(player.getUniqueId(), COMBAT_MEMORY_MS);
        return nearby || recent;
    }

    private boolean better(Player player, BossInstance candidate, BossInstance current) {
        long hitA = candidate.getDamageTracker().lastHitMillis(player.getUniqueId());
        long hitB = current.getDamageTracker().lastHitMillis(player.getUniqueId());
        if (hitA != hitB) {
            return hitA > hitB;
        }
        LivingEntity a = candidate.getEntity();
        LivingEntity b = current.getEntity();
        if (a == null || b == null) {
            return false;
        }
        return player.getLocation().distanceSquared(a.getLocation())
                < player.getLocation().distanceSquared(b.getLocation());
    }

    private void dropStaleAggro(BossInstance instance) {
        if (!(instance.getEntity() instanceof Mob mob)) {
            return;
        }
        if (!(mob.getTarget() instanceof Player player)) {
            return;
        }
        if (eligible(player, instance)) {
            return;
        }
        mob.setTarget(null);
    }

    private void hide(UUID instanceId, BossBar bar) {
        shownForPlayer.entrySet().removeIf(entry -> instanceId.equals(entry.getValue()));
        viewers.remove(instanceId);
        plates.remove(instanceId);
        if (bar != null) {
            HudTop.hideAll(bar);
            bar.removeAll();
            bar.setVisible(false);
        }
    }
}
