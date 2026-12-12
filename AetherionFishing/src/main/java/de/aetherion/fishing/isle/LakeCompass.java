package de.aetherion.fishing.isle;

import de.aetherion.core.api.HudStage;

import de.aetherion.fishing.FishingSkills;

import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Walking Fishing Eldervale: names the water you step up to, pays a small discovery reward the
 * first time, pays Waterfinder when every water is found — and, on request, points an action-bar
 * arrow at an NPC, a water or the shoal until you arrive.
 */
public final class LakeCompass {

    private static final int DISCOVERY_XP = 25;
    private static final long WATERFINDER_COINS = 2_500L;
    private static final int WATERFINDER_XP = 400;
    private static final long GUIDE_MS = 120_000L;
    private static final double ARRIVE_DISTANCE = 6.0d;
    /** How long a small place's discovery line stays before the guide arrow takes the bar back. */
    private static final long DISCOVERY_LINE_MS = 2_500L;

    private record Guide(String label, Location target, long until) {
    }

    private final FishIsle isle;
    private final Map<UUID, String> lastWater = new ConcurrentHashMap<>();
    private final Map<UUID, Guide> guides = new ConcurrentHashMap<>();
    private final Map<UUID, Long> barHeld = new ConcurrentHashMap<>();
    private BukkitTask task;

    LakeCompass(FishIsle isle) {
        this.isle = isle;
    }

    void start() {
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 20L, 10L);
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        lastWater.clear();
        guides.clear();
        barHeld.clear();
    }

    void forget(UUID id) {
        lastWater.remove(id);
        guides.remove(id);
        barHeld.remove(id);
    }

    public void guide(Player player, String label, Location target) {
        if (target == null || target.getWorld() == null) {
            LakeText.bar(player, de.aetherion.fishing.Feed.t(player, "§cThat spot is not set up yet.",
                    "§cDieser Ort ist noch nicht eingerichtet."));
            return;
        }
        guides.put(player.getUniqueId(), new Guide(label, target.clone(), System.currentTimeMillis() + GUIDE_MS));
        player.playSound(player.getLocation(), Sound.ITEM_LODESTONE_COMPASS_LOCK, SoundCategory.PLAYERS, 0.8f, 1.2f);
    }

    public void stopGuide(Player player) {
        guides.remove(player.getUniqueId());
    }

    private void tick() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            Guide guide = guides.get(id);
            if (guide != null && !isle.casting(player) && isle.line().quiet(id)) {
                tickGuide(player, guide, now);
            }
            if (Bukkit.getCurrentTick() % 20 >= 10) {
                continue;
            }
            if (!LakeWorld.onIsle(player)) {
                lastWater.remove(id);
                continue;
            }
            Waters.Water water = isle.waters().at(player.getLocation());
            String waterId = water == null ? null : water.id();
            String before = lastWater.get(id);
            if (waterId == null) {
                lastWater.remove(id);
                continue;
            }
            if (waterId.equals(before)) {
                continue;
            }
            lastWater.put(id, waterId);
            enter(player, water, guide == null && !isle.casting(player));
        }
    }

    private void tickGuide(Player player, Guide guide, long now) {
        if (now > guide.until() || !player.getWorld().equals(guide.target().getWorld())) {
            guides.remove(player.getUniqueId());
            return;
        }
        double distance = player.getLocation().distance(guide.target());
        if (distance <= ARRIVE_DISTANCE) {
            guides.remove(player.getUniqueId());
            LakeText.bar(player, de.aetherion.fishing.Feed.t(player, "§aYou've reached §f" + guide.label() + "§a.",
                    "§aDu bist bei §f" + guide.label() + "§a."));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, SoundCategory.PLAYERS, 0.7f, 1.5f);
            return;
        }
        Long held = barHeld.get(player.getUniqueId());
        if (held == null || now >= held) {
            barHeld.remove(player.getUniqueId());
            LakeText.bar(player, "§e" + LakeText.arrow(player, guide.target()) + " §f" + guide.label()
                    + " §8· §7" + (int) Math.round(distance) + "m");
        }
        if (Bukkit.getCurrentTick() % 40 < 10) {
            Location from = player.getLocation().add(0, 1.2, 0);
            var step = guide.target().toVector().subtract(from.toVector()).normalize().multiply(2.2);
            Location mark = from.add(step);
            de.aetherion.core.api.Vfx.only(player, () -> de.aetherion.core.api.Vfx.motes(mark,
                    de.aetherion.core.api.Vfx.WATER, 3, 0.15, new org.bukkit.util.Vector(0.0d, -0.04d, 0.0d), 14));
        }
    }

    private void enter(Player player, Waters.Water water, boolean announce) {
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        if (profile.waters.add(water.id())) {
            isle.profiles().markDirty();
            int found = countKnown(profile);
            int total = isle.waters().size();
            if (water.major()) {
                HudStage.title(player, Title.title(
                        LakeText.legacy(water.colored()),
                        LakeText.legacy(de.aetherion.fishing.Feed.t(player, "§7Discovered", "§7Entdeckt") + " §8· §f" + found
                                + "§7/§f" + total + (water.blurb(player).isBlank() ? "" : " §8· §7" + water.blurb(player))),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1800), Duration.ofMillis(400))
                ));
                player.playSound(player.getLocation(), Sound.UI_TOAST_IN, SoundCategory.PLAYERS, 0.9f, 1.1f);
            } else {
                // Small places: one short line, no screen title.
                LakeText.bar(player, "§e✦ " + water.colored()
                        + (water.blurb(player).isBlank() ? "" : " §8· §7" + water.blurb(player))
                        + " §8· §f" + found + "§7/§f" + total);
                barHeld.put(player.getUniqueId(), System.currentTimeMillis() + DISCOVERY_LINE_MS);
            }
            player.playSound(player.getLocation(), Sound.ENTITY_FISH_SWIM, SoundCategory.PLAYERS, 0.8f, 1.4f);
            FishingSkills.bonus(player, DISCOVERY_XP);
            if (found >= total && !profile.waterfinder && player.getGameMode() == GameMode.SURVIVAL) {
                profile.waterfinder = true;
                FishingSkills.coins(player, WATERFINDER_COINS);
                FishingSkills.bonus(player, WATERFINDER_XP);
                de.aetherion.fishing.Feed.note(player, de.aetherion.core.api.BarChrome.Icon.STAR,
                        net.kyori.adventure.text.format.NamedTextColor.GOLD, de.aetherion.fishing.Feed.LONG_TICKS,
                        de.aetherion.fishing.Feed.t(player, "§6✦ Waterfinder", "§6✦ Wasserfinder"),
                        de.aetherion.fishing.Feed.t(player, "§7You've seen every water on Skywater.",
                                "§7Du kennst jedes Gewässer auf Skywater."),
                        "§6+" + LakeText.coins(WATERFINDER_COINS) + de.aetherion.fishing.Feed.t(player, " coins", " Münzen")
                                + " §8· §a+" + WATERFINDER_XP + " Fishing EXP");
                player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.8f, 1.0f);
            }
            return;
        }
        if (announce) {
            LakeText.bar(player, water.colored() + (water.blurb(player).isBlank() ? "" : " §8· §7" + water.blurb(player)));
        }
    }


    public int countKnown(AnglerProfiles.Profile profile) {
        int count = 0;
        for (Waters.Water water : isle.waters().all()) {
            if (profile.waters.contains(water.id())) {
                count++;
            }
        }
        return count;
    }
}
