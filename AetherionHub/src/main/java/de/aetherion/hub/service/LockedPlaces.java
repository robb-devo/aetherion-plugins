package de.aetherion.hub.service;

import de.aetherion.hub.AetherionHub;
import de.aetherion.hub.model.HubSpawn;
import de.aetherion.hub.pad.IslandLaunchPads;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a locked teleport says (Robb 2026-12-19, after the night playtest: "/mining", "/farm", "/forage", "/fishing"
 * only flashed "Not discovered yet" for a second and "/mines" seemed to do nothing; the Exile's ferryman, who says
 * what it takes and where to go, is the model).
 *
 * <p>One note under the status tile, two rows: how the place opens, and where to go for it. Asking again within
 * {@link #OFFER_MS} takes the offer: the spot goes on the compass ({@link de.aetherion.core.api.CompassGoal}, drawn
 * while no quest has a mark) and the network's ground arrows lead the first stretch. The mark goes when the player
 * gets there or after {@link #GOAL_MS}. Nothing in chat.
 */
public final class LockedPlaces {

    /** How long a second "/farm" counts as taking the offer. */
    private static final long OFFER_MS = 30_000L;
    /** How long a compass mark from here holds at most. */
    private static final long GOAL_MS = 10L * 60_000L;
    /** Arrows for this many steps of 4 ticks (about 20 s), like the journal's "show the way". */
    private static final int ARROW_STEPS = 100;
    private static final double ARRIVED = 8.0;
    private static final int NOTE_TICKS = 160;

    /** Where a locked place sends the player, and what to tell them. */
    record Lead(String how, String where, Location at) {
    }

    private static final Map<UUID, Offer> OFFERS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> GOALS = new ConcurrentHashMap<>();

    private record Offer(String spawnId, long until) {
    }

    private LockedPlaces() {
    }

    /** The locked answer for {@code /farm}, a click on a locked Teleports line, … */
    public static void refuse(HubService hub, Player player, HubSpawn spawn) {
        if (player == null || spawn == null) {
            return;
        }
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        Lead lead = lead(hub, player, spawn, german);
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        Offer offer = OFFERS.get(id);
        if (offer != null && offer.spawnId().equals(spawn.id()) && offer.until() >= now && lead.at() != null
                && lead.at().getWorld() != null && lead.at().getWorld().equals(player.getWorld())) {
            OFFERS.remove(id);
            guide(player, lead);
            return;
        }
        String title = HubService.placeName(spawn, german) + (german ? " · gesperrt" : " · locked");
        String second = null;
        String command = de.aetherion.hub.menu.SpawnMenu.command(spawn.id());
        if (command != null && lead.at() != null && lead.at().getWorld() != null && lead.at().getWorld().equals(player.getWorld())) {
            second = german ? command + " nochmal: der Weg" : command + " again: the way";
            OFFERS.put(id, new Offer(spawn.id(), now + OFFER_MS));
        }
        note(player, title, lead.how(), second);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.8f, 1f);
    }

    /** How the place opens (one short sentence, it wraps in the note), where to go for it and that spot. */
    static Lead lead(HubService hub, Player player, HubSpawn spawn, boolean german) {
        String id = spawn.id().toLowerCase(Locale.ROOT);
        String name = HubService.placeName(spawn, german);
        Location camp = hub.resolveLocation(spawn);
        return switch (id) {
            case "eldervale" -> island(hub, player, "origin_to_mining", german,
                    "Take Miner's Leap to the isle once.", "Einmal mit Miner's Leap rüber.");
            case "forage_isle" -> island(hub, player, "origin_to_forage", german,
                    "Forager's Leap, then Miss Canopy's lesson.", "Forager's Leap, dann Miss Canopys Lektion.");
            case "fishing_eldervale" -> island(hub, player, "origin_to_fishing", german,
                    "Angler's Leap, then the isle's lesson.", "Angler's Leap, dann die Lektion der Insel.");
            case "farm_isle" -> island(hub, player, "origin_to_farming", german,
                    "Farmer's Leap, then the isle's lesson.", "Farmer's Leap, dann die Lektion der Insel.");
            case "colosseum" -> new Lead(german ? "Der Proctor öffnet dir den Ring." : "The Proctor opens the ring for you.",
                    german ? "Kolosseum" : "The Colosseum", camp);
            case "borderlands" -> new Lead(german ? "Einmal durch Vex' Tor gehen." : "Walk through Vex's gate once.",
                    "The Borderlands", camp);
            case "mines" -> new Lead(german ? "Einmal nach Southridge laufen." : "Walk to Southridge once.",
                    "The Shabby Mine", camp);
            default -> new Lead(german ? "Einmal nach " + name + " laufen." : "Walk to " + name + " once.", name, camp);
        };
    }

    /**
     * An isle opens from its Leap on the mainland. A Leap that is still sealed (Mining's road is not walked yet)
     * sends the player to the Shabby Mine first, where that road starts.
     */
    private static Lead island(HubService hub, Player player, String padId, boolean german, String howEn, String howDe) {
        AetherionHub plugin = AetherionHub.getInstance();
        IslandLaunchPads pads = plugin == null ? null : plugin.getLaunchPads();
        if (pads != null && !pads.openFor(player, padId)) {
            HubSpawn mines = hub.spawn("mines");
            return new Lead(german ? "Erst die erste Schicht in der Shabby Mine." : "First a shift at the Shabby Mine.",
                    "The Shabby Mine", mines == null ? null : hub.resolveLocation(mines));
        }
        return new Lead(german ? howDe : howEn, de.aetherion.hub.place.MainlandNames.padName(padId), padSpot(pads, padId));
    }

    private static Location padSpot(IslandLaunchPads pads, String padId) {
        if (pads == null) {
            return null;
        }
        for (IslandLaunchPads.PadInfo pad : pads.padInfo()) {
            if (!pad.id().equalsIgnoreCase(padId)) {
                continue;
            }
            World world = org.bukkit.Bukkit.getWorld(pad.world());
            if (world == null) {
                return null;
            }
            return new Location(world, (pad.minX() + pad.maxX() + 1) / 2.0, pad.maxY() + 1.0, (pad.minZ() + pad.maxZ() + 1) / 2.0);
        }
        return null;
    }

    /** The offer taken: the spot on the compass, arrows for the first stretch, a short line under the tile. */
    private static void guide(Player player, Lead lead) {
        AetherionHub plugin = AetherionHub.getInstance();
        if (plugin == null) {
            return;
        }
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        Location target = lead.at().clone();
        de.aetherion.core.api.CompassGoal.set(player, target);
        long until = System.currentTimeMillis() + GOAL_MS;
        GOALS.put(player.getUniqueId(), until);
        note(player, lead.where(), (german ? "Auf dem Kompass · " : "On your compass · ")
                + metres(player, target) + " m " + compassWord(player.getLocation(), target), null);
        player.playSound(player.getLocation(), Sound.ITEM_LODESTONE_COMPASS_LOCK, SoundCategory.PLAYERS, 0.7f, 1.3f);

        de.aetherion.core.api.WayFinder.Way way = de.aetherion.core.api.WayFinder.find(player.getLocation(), target);
        boolean arrows = way != null && way.points().size() >= 2 && de.aetherion.core.api.GroundArrows.current(player) == null;
        String key = "hub:locked:" + System.nanoTime();
        new BukkitRunnable() {
            private int step;

            @Override
            public void run() {
                UUID id = player.getUniqueId();
                Long mine = GOALS.get(id);
                boolean ours = mine != null && mine == until;
                boolean here = player.isOnline() && target.getWorld().equals(player.getWorld())
                        && player.getLocation().distanceSquared(target) <= ARRIVED * ARRIVED;
                if (!player.isOnline() || !ours || here || System.currentTimeMillis() > until
                        || !target.getWorld().equals(player.getWorld())) {
                    if (ours) {
                        GOALS.remove(id);
                        Location now = de.aetherion.core.api.CompassGoal.of(player);
                        if (now == null || now.distanceSquared(target) < 1.0) {
                            de.aetherion.core.api.CompassGoal.clear(player);
                        }
                    }
                    if (key.equals(de.aetherion.core.api.GroundArrows.current(player))) {
                        de.aetherion.core.api.GroundArrows.clear(player);
                    }
                    cancel();
                    return;
                }
                if (arrows && step <= ARROW_STEPS) {
                    String drawn = de.aetherion.core.api.GroundArrows.current(player);
                    if (step == 0 ? drawn == null : key.equals(drawn)) {
                        Location at = player.getLocation();
                        de.aetherion.core.api.GroundArrows.lead(plugin, player, key, way.points(),
                                way.along(at.getX(), at.getZ()), step);
                    }
                } else if (step == ARROW_STEPS + 1 && key.equals(de.aetherion.core.api.GroundArrows.current(player))) {
                    de.aetherion.core.api.GroundArrows.clear(player);
                }
                step++;
            }
        }.runTaskTimer(plugin, 2L, 4L);
    }

    public static void forget(UUID id) {
        OFFERS.remove(id);
        GOALS.remove(id);
    }

    private static void note(Player player, String title, String first, String second) {
        try {
            if (de.aetherion.core.api.HudNotes.show(player, de.aetherion.core.api.BarChrome.Icon.COMPASS,
                    net.kyori.adventure.text.Component.text(title, net.kyori.adventure.text.format.NamedTextColor.WHITE),
                    net.kyori.adventure.text.format.TextColor.color(0x7FD3FF),
                    rows(first, second), NOTE_TICKS)) {
                return;
            }
            de.aetherion.core.api.ActionBarLane.show(player, net.kyori.adventure.text.Component.text(
                    title + " · " + first + (second == null ? "" : " · " + second), net.kyori.adventure.text.format.NamedTextColor.GRAY), 100);
        } catch (LinkageError older) {
            player.sendMessage("§7" + title + " §8· §7" + first + (second == null ? "" : " §8· §e" + second));
        }
    }

    private static java.util.List<net.kyori.adventure.text.Component> rows(String first, String second) {
        net.kyori.adventure.text.Component how = net.kyori.adventure.text.Component.text(first,
                net.kyori.adventure.text.format.NamedTextColor.GRAY);
        if (second == null) {
            return java.util.List.of(how);
        }
        return java.util.List.of(how, net.kyori.adventure.text.Component.text(second,
                net.kyori.adventure.text.format.NamedTextColor.YELLOW));
    }

    private static long metres(Player player, Location at) {
        Location feet = player.getLocation();
        return Math.round(Math.hypot(at.getX() - feet.getX(), at.getZ() - feet.getZ()));
    }

    /** "north-east" etc. from {@code from} towards {@code to} (Minecraft: -z is north). */
    static String compassWord(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        if (angle < 0) {
            angle += 360.0;
        }
        String[] words = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
        return words[(int) Math.round(angle / 45.0) % 8];
    }
}
