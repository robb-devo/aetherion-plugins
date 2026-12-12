package de.aetherion.farming.isle;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.Vfx;
import de.aetherion.farming.FarmingSkills;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The terraces of the Farming Isle (Brightwater Steps, 2026-12-12). The isle climbs in four steps above the landing;
 * the Steps Road goes up each wall by one flight of stairs, and that flight is the only way up (the generator's
 * {@code check.py} proves it). A terrace opens at a Farming level ({@code farm-terraces.terraces.<id>.level}, one
 * table, written from the generator): below it the flight sends the player back to its foot with a note under the
 * compass, from it on the flight is free, and arriving at its head opens the terrace's sluice for that player once
 * (the water runs into its ditches, the strand's step is done).
 *
 * <p>Everything here reads the section {@code farm-terraces} that {@code AetherionFarming/tools/isle/places.py}
 * writes from the isle's marks; nothing is measured by hand. A terrace is a height band ({@code min-y}..{@code max-y})
 * inside its box: the terraces overlap on the map (they are horseshoes), never in height. Staff in creative or
 * spectator walk where they like. Fall damage stays vanilla: the walls hurt, the edge kills.
 */
public final class Terraces implements Listener {

    /** Steps on the profile: {@code gate_<terrace>} once its sluice was opened. */
    static final String GATE = "gate_";
    /** How close to the head of the flight (or the sluice) the sluice opens. */
    private static final double OPEN_REACH = 4.5d;
    /** A refusal note at most this often per player. */
    private static final long NOTE_COOLDOWN_MS = 6_000L;

    record Box(double x1, double y1, double z1, double x2, double y2, double z2) {
        boolean contains(Location at, double pad) {
            return at.getX() >= x1 - pad && at.getX() < x2 + 1 + pad
                    && at.getY() >= y1 - pad && at.getY() < y2 + 1 + pad
                    && at.getZ() >= z1 - pad && at.getZ() < z2 + 1 + pad;
        }
    }

    /** One terrace: its band, its box on the map, the flight up to it and the sluice at its head. */
    public record Terrace(String id, String name, int level, List<String> crops, int minY, int maxY,
                          double minX, double minZ, double maxX, double maxZ,
                          Location gate, Location foot, Box flight, Location sluice, Location water) {

        boolean onIt(Location at) {
            return at.getY() >= minY - 0.5 && at.getY() <= maxY + 0.5
                    && at.getX() >= minX && at.getX() < maxX + 1 && at.getZ() >= minZ && at.getZ() < maxZ + 1;
        }

        /** Gated: the landing (level 0) is always open. */
        boolean gated() {
            return level > 0 && foot != null && flight != null;
        }
    }

    private final FarmIsle isle;
    private final List<Terrace> terraces = new ArrayList<>();
    private final Map<String, Location> marks = new HashMap<>();
    private final Map<String, Long> noted = new ConcurrentHashMap<>();
    private final Set<String> toldReady = ConcurrentHashMap.newKeySet();
    private BukkitTask task;

    Terraces(FarmIsle isle) {
        this.isle = isle;
        reload();
    }

    void start() {
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 30L, 5L);
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    /** Re-read {@code farm-terraces} (start, config reload). */
    void reload() {
        terraces.clear();
        marks.clear();
        ConfigurationSection root = isle.plugin().getConfig().getConfigurationSection("farm-terraces");
        if (root == null) {
            return;
        }
        World world = Bukkit.getWorld(root.getString("world", "world"));
        if (world == null) {
            return;
        }
        ConfigurationSection markSection = root.getConfigurationSection("marks");
        if (markSection != null) {
            for (String key : markSection.getKeys(false)) {
                Location at = point(world, markSection.getString(key));
                if (at != null) {
                    marks.put(key.toLowerCase(Locale.ROOT), at);
                }
            }
        }
        ConfigurationSection list = root.getConfigurationSection("terraces");
        if (list == null) {
            return;
        }
        for (String id : list.getKeys(false)) {
            ConfigurationSection t = list.getConfigurationSection(id);
            if (t == null) {
                continue;
            }
            double[] box = numbers(t.getString("box"), 4);
            double[] flight = numbers(t.getString("flight"), 6);
            terraces.add(new Terrace(id.toLowerCase(Locale.ROOT), t.getString("name", id), t.getInt("level", 0),
                    List.copyOf(t.getStringList("crops")), t.getInt("min-y", 0), t.getInt("max-y", 320),
                    box == null ? 0 : box[0], box == null ? 0 : box[1], box == null ? 0 : box[2], box == null ? 0 : box[3],
                    point(world, t.getString("gate")), point(world, t.getString("foot")),
                    flight == null ? null : new Box(flight[0], flight[1], flight[2], flight[3], flight[4], flight[5]),
                    point(world, t.getString("sluice")), point(world, t.getString("water"))));
        }
        terraces.sort((a, b) -> Integer.compare(a.level(), b.level()));
        StringBuilder line = new StringBuilder();
        for (Terrace t : terraces) {
            line.append(line.length() == 0 ? "" : ", ").append(t.name()).append(' ').append(t.level());
        }
        isle.plugin().getLogger().info("Farming Isle terraces: " + terraces.size() + " (" + line + "), " + marks.size() + " marks.");
    }

    // ------------------------------------------------------------------ reads

    public List<Terrace> all() {
        return List.copyOf(terraces);
    }

    public Terrace byId(String id) {
        if (id == null) {
            return null;
        }
        for (Terrace t : terraces) {
            if (t.id().equalsIgnoreCase(id)) {
                return t;
            }
        }
        return null;
    }

    /** The Farming level a terrace opens at, 0 when there is no such terrace. */
    public int levelOf(String id) {
        Terrace t = byId(id);
        return t == null ? 0 : t.level();
    }

    /** The terrace this spot lies on (by its height band), or null (the landing, the sky, under the isle). */
    public Terrace at(Location at) {
        if (at == null || !IsleWorld.onIsle(isle.plugin(), at)) {
            return null;
        }
        Terrace best = null;
        for (Terrace t : terraces) {
            if (t.onIt(at) && (best == null || t.level() > best.level())) {
                best = t;
            }
        }
        return best;
    }

    /** The highest terrace whose sluice this player has opened (the landing when none). */
    public Terrace highestOpen(Player player) {
        Terrace best = terraces.isEmpty() ? null : terraces.get(0);
        for (Terrace t : terraces) {
            if (!t.gated() || opened(player, t)) {
                best = t;
            }
        }
        return best;
    }

    public boolean opened(Player player, Terrace terrace) {
        return terrace != null && (!terrace.gated() || isle.profiles().of(player).did(GATE + terrace.id()));
    }

    /** True when the player may climb to this terrace now (their Farming level), staff always. */
    public boolean mayClimb(Player player, Terrace terrace) {
        return terrace == null || !terrace.gated() || staff(player) || FarmingSkills.level(player) >= terrace.level();
    }

    /** Crops this player can reach on the isle (the terraces they opened): Hattie asks only for these. */
    public Set<IsleCrop> reachable(Player player) {
        Set<IsleCrop> out = java.util.EnumSet.noneOf(IsleCrop.class);
        for (Terrace t : terraces) {
            if (opened(player, t)) {
                for (String crop : t.crops()) {
                    IsleCrop c = IsleCrop.byId(crop);
                    if (c != null) {
                        out.add(c);
                    }
                }
                if (t.id().equals(cellarTerrace())) {
                    out.add(IsleCrop.NETHER_WART);
                }
            }
        }
        return out;
    }

    private String cellarTerrace() {
        return isle.plugin().getConfig().getString("farm-terraces.cellar.terrace", "canewater");
    }

    /**
     * A spot for the strand's arrow ({@code FarmAccess#farmIsleSpot}): {@code gate_<id>}, {@code foot_<id>},
     * {@code sluice_<id>}, {@code mark_<mark>}; null when unknown.
     */
    public Location spot(String key) {
        if (key == null) {
            return null;
        }
        String k = key.toLowerCase(Locale.ROOT);
        if (k.startsWith("mark_")) {
            Location at = marks.get(k.substring(5));
            return at == null ? null : at.clone().add(0.5, 0, 0.5);
        }
        int cut = k.indexOf('_');
        if (cut < 0) {
            return null;
        }
        Terrace t = byId(k.substring(cut + 1));
        if (t == null) {
            return null;
        }
        Location at = switch (k.substring(0, cut)) {
            case "gate" -> t.gate();
            case "foot" -> t.foot();
            case "sluice" -> t.sluice();
            default -> null;
        };
        return at == null ? null : at.clone().add(0.5, 0, 0.5);
    }

    // ------------------------------------------------------------------ the gate

    private static boolean staff(Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR;
    }

    /** The flight: stepping onto it below the terrace's level sends the player back to its foot at once. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location to = event.getTo();
        Location from = event.getFrom();
        if (to == null || (to.getBlockX() == from.getBlockX() && to.getBlockY() == from.getBlockY()
                && to.getBlockZ() == from.getBlockZ())) {
            return;
        }
        Player player = event.getPlayer();
        if (staff(player) || !IsleWorld.onIsle(isle.plugin(), to)) {
            return;
        }
        for (Terrace t : terraces) {
            if (t.gated() && t.flight().contains(to, 0.3d) && !mayClimb(player, t)) {
                event.setTo(back(t, to));
                refuse(player, t);
                return;
            }
        }
    }

    /** Grappling hooks, pearls, a ride: landing on a terrace that is shut for the player sends them to its foot. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Location to = event.getTo();
        Player player = event.getPlayer();
        if (to == null || staff(player) || event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN
                || event.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND) {
            return;
        }
        Terrace t = at(to);
        if (t != null && t.gated() && !mayClimb(player, t)) {
            event.setTo(back(t, to));
            refuse(player, t);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        String id = event.getPlayer().getUniqueId().toString();
        noted.keySet().removeIf(key -> key.startsWith(id));
    }

    private void tick() {
        for (Player player : IsleWorld.visitors(isle.plugin())) {
            if (staff(player)) {
                continue;
            }
            Location here = player.getLocation();
            boolean told = false;
            for (Terrace t : terraces) {
                if (!t.gated()) {
                    continue;
                }
                if (!mayClimb(player, t)) {
                    // up there without the level (a hook over the wall, a jump pad, a lag): back to the foot
                    if (t.onIt(here) && player.isOnGround()) {
                        player.teleport(back(t, here), PlayerTeleportEvent.TeleportCause.PLUGIN);
                        refuse(player, t);
                    }
                    continue;
                }
                if (!opened(player, t)) {
                    if (near(here, t.gate(), OPEN_REACH) || near(here, t.sluice(), OPEN_REACH)) {
                        open(player, t);
                    } else if (told) {
                        continue;
                    } else if (toldReady.add(player.getUniqueId() + ":" + t.id())) {
                        IsleText.note(player, BarChrome.Icon.GATE_OPEN, "§6" + t.name() + " §7· Farming " + t.level(),
                                NamedTextColor.GOLD, 140,
                                FieldLesson.t(player, "§fYou may climb to it now.", "§fDu darfst jetzt hinauf."),
                                FieldLesson.t(player, "§7Take the steps by the stream; the sluice at the top opens for you.",
                                        "§7Nimm die Treppe am Bach; die Schleuse oben öffnet sich für dich."));
                    }
                    // one "you may climb" at a time: the lowest shut terrace first
                    told = true;
                }
            }
        }
    }

    private static boolean near(Location here, Location spot, double reach) {
        return spot != null && spot.getWorld() != null && spot.getWorld().equals(here.getWorld())
                && here.distanceSquared(spot.clone().add(0.5, 0.5, 0.5)) <= reach * reach;
    }

    /** The foot of the flight, facing the way the player came from (looking at the steps). */
    private Location back(Terrace t, Location was) {
        Location foot = t.foot().clone().add(0.5, 0.0, 0.5);
        foot.setYaw(was.getYaw());
        foot.setPitch(was.getPitch());
        return foot;
    }

    private void refuse(Player player, Terrace t) {
        String key = player.getUniqueId() + ":" + t.id();
        long now = System.currentTimeMillis();
        Long last = noted.get(key);
        if (last != null && now - last < NOTE_COOLDOWN_MS) {
            return;
        }
        noted.put(key, now);
        int have = FarmingSkills.level(player);
        player.playSound(player.getLocation(), Sound.BLOCK_WOODEN_TRAPDOOR_CLOSE, SoundCategory.PLAYERS, 0.7f, 0.8f);
        IsleText.note(player, BarChrome.Icon.GATE, "§6" + t.name(), NamedTextColor.GOLD, 120,
                FieldLesson.t(player, "§fOpens at Farming " + t.level() + " §7· you: " + have,
                        "§fÖffnet bei Farming " + t.level() + " §7· du: " + have),
                FieldLesson.t(player, "§7Every ripe crop below brings you closer.",
                        "§7Jede reife Ernte hier unten bringt dich näher."));
    }

    /** The player reached the head of the flight: the sluice opens for them, once. */
    void open(Player player, Terrace t) {
        IsleProfiles.Profile profile = isle.profiles().of(player);
        if (!profile.steps.add(GATE + t.id())) {
            return;
        }
        isle.profiles().markDirty();
        Location water = t.water() != null ? t.water() : t.sluice() != null ? t.sluice() : t.gate();
        player.playSound(player.getLocation(), Sound.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.PLAYERS, 0.8f, 0.7f);
        player.playSound(player.getLocation(), Sound.ITEM_BUCKET_EMPTY, SoundCategory.PLAYERS, 0.9f, 0.9f);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.5f, 1.3f);
        if (water != null) {
            Location centre = water.clone().add(0.5, 1.0, 0.5);
            Vfx.only(player, () -> {
                Vfx.wave(centre, Color.fromRGB(0x5EC8F0), 3.5d, 30);
                Vfx.ring(centre, Color.fromRGB(0xF0D060), 2.0d, 24);
            });
        }
        List<String> crops = new ArrayList<>();
        for (String crop : t.crops()) {
            IsleCrop c = IsleCrop.byId(crop);
            crops.add(c == null ? crop : c.display());
        }
        if (t.id().equals(cellarTerrace())) {
            crops.add(FieldLesson.t(player, "Nether Wart in the Granary's cellar", "Netherwarzen im Keller der Kornkammer"));
        }
        IsleText.note(player, BarChrome.Icon.GATE_OPEN,
                FieldLesson.t(player, "§a" + t.name() + " is open", "§a" + t.name() + " ist offen"), NamedTextColor.GREEN, 160,
                "§f" + String.join("§7, §f", crops),
                FieldLesson.t(player, "§7The sluice runs: these fields are yours now.",
                        "§7Die Schleuse läuft: Diese Felder gehören jetzt dir."));
    }

    /** DEV: open every sluice for this player, or shut them all again. */
    String dev(Player player, boolean openAll) {
        IsleProfiles.Profile profile = isle.profiles().of(player);
        for (Terrace t : terraces) {
            if (openAll) {
                profile.steps.add(GATE + t.id());
            } else {
                profile.steps.remove(GATE + t.id());
            }
        }
        toldReady.removeIf(key -> key.startsWith(player.getUniqueId().toString()));
        isle.profiles().markDirty();
        return openAll ? "§aEvery terrace sluice open for you (the levels still count)." : "§eEvery terrace sluice shut for you.";
    }

    // ------------------------------------------------------------------ parsing

    static Location point(World world, String raw) {
        double[] xyz = numbers(raw, 3);
        return xyz == null ? null : new Location(world, xyz[0], xyz[1], xyz[2]);
    }

    static double[] numbers(String raw, int want) {
        if (raw == null) {
            return null;
        }
        String[] parts = raw.trim().split("[\\s,]+");
        if (parts.length < want) {
            return null;
        }
        double[] out = new double[want];
        try {
            for (int i = 0; i < want; i++) {
                out[i] = Double.parseDouble(parts[i]);
            }
        } catch (NumberFormatException ex) {
            return null;
        }
        return out;
    }
}
