package de.aetherion.foraging.isle;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.Vfx;
import de.aetherion.foraging.AetherionForaging;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The four gates of the Foraging Isle (2026-12-17, "The Old Heart"): the Ranger's Gate (Frostpine), the Let-Down
 * Bridge (Canopy Crown and Sunscar), the Ember Lift (Gloamwood and Brinefall) and the Root Arch (Blossom Shelf and
 * the summit). The road climbs from forest to forest and passes each gate; the ground walk is sealed by the build
 * ({@code tools/isle/check.py} "ways"). Each gate opens at a Foraging level ({@code isle-layout.gates}, one table,
 * written by {@code tools/isle/places.py} from the built isle; the levels are DESIGN.md's central table).
 *
 * <p>Two checks keep the order: walking into a gate's box below its level sends the player back to its
 * {@code turn-back} spot at once, with a note under the compass (never the chat); and because a player can swim up
 * a fall or ride a pearl past any gate, a <b>district check</b>: whoever stands deep inside a forest that a gate above
 * their level opens (five samples round them, {@code DEEP} blocks apart, and no lower than the forest's
 * {@code floors} height) goes back to the turn-back of the lowest gate they cannot pass yet. Walking through a gate
 * with the level opens it on the profile ({@code gate_<id>}, the strand's step) with a note, once.
 *
 * <p>Staff in creative or spectator walk where they like. Fall damage stays vanilla.
 */
public final class ForageGates implements Listener {

    /** Steps on the profile: {@code gate_<id>} once the player passed it with the level. */
    public static final String GATE = "gate_";
    /** A refusal note at most this often per player and gate. */
    private static final long NOTE_COOLDOWN_MS = 6_000L;
    /** The district check samples the forest this far round the player (the grid's cells are 8 blocks). */
    private static final double DEEP = 6.0d;
    private static final double[][] AROUND = {{0, 0}, {DEEP, 0}, {-DEEP, 0}, {0, DEEP}, {0, -DEEP}};
    /** The summit has no forest of its own in the grid: a gate that opens "heart" opens the Old Heart's place. */
    private static final String HEART = "heart";
    private static final String HEART_PLACE = "old_heart";

    /** A block box, both corners inside (as {@code places.py} writes them). */
    record Box(double x1, double y1, double z1, double x2, double y2, double z2) {
        boolean contains(Location at, double pad) {
            return at.getX() >= x1 - pad && at.getX() < x2 + 1 + pad
                    && at.getY() >= y1 - pad && at.getY() < y2 + 1 + pad
                    && at.getZ() >= z1 - pad && at.getZ() < z2 + 1 + pad;
        }

        Location centre(World world) {
            return new Location(world, (x1 + x2 + 1) / 2.0d, y1, (z1 + z2 + 1) / 2.0d);
        }
    }

    /** One gate: its box on the road, the level, the forests it opens and where a refused player stands. */
    public record Gate(String id, String name, int level, String kind, List<String> opens, Box box, Location turnBack) {
    }

    private final ForageIsle isle;
    private final List<Gate> gates = new ArrayList<>();
    private final Map<String, Integer> floors = new HashMap<>();
    private final Map<String, Long> noted = new ConcurrentHashMap<>();
    private final Set<String> toldReady = ConcurrentHashMap.newKeySet();
    private Box heart;

    ForageGates(ForageIsle isle) {
        this.isle = isle;
        reload();
    }

    /** Re-read {@code isle-layout.gates} and {@code floors} (start, reload). */
    void reload() {
        gates.clear();
        floors.clear();
        heart = null;
        World world = isle.isleWorld();
        ConfigurationSection layout = layout(isle.plugin());
        if (layout == null || world == null) {
            isle.plugin().getLogger().warning("Foraging Isle: no isle-layout in config.yml, the gates are open.");
            return;
        }
        ConfigurationSection list = layout.getConfigurationSection("gates");
        if (list != null) {
            for (String id : list.getKeys(false)) {
                ConfigurationSection g = list.getConfigurationSection(id);
                if (g == null) {
                    continue;
                }
                Location min = point(world, g.getConfigurationSection("min"));
                Location max = point(world, g.getConfigurationSection("max"));
                Location back = point(world, g.getConfigurationSection("turn-back"));
                if (min == null || max == null || back == null) {
                    continue;
                }
                List<String> opens = new ArrayList<>();
                for (String o : g.getStringList("opens")) {
                    opens.add(o.toLowerCase(Locale.ROOT));
                }
                gates.add(new Gate(id.toLowerCase(Locale.ROOT), g.getString("display", ForageText.pretty(id)),
                        Math.max(0, g.getInt("level", 0)), g.getString("kind", "gate"), List.copyOf(opens),
                        new Box(Math.min(min.getX(), max.getX()), Math.min(min.getY(), max.getY()),
                                Math.min(min.getZ(), max.getZ()), Math.max(min.getX(), max.getX()),
                                Math.max(min.getY(), max.getY()), Math.max(min.getZ(), max.getZ())),
                        back));
            }
        }
        gates.sort((a, b) -> Integer.compare(a.level(), b.level()));
        ConfigurationSection f = layout.getConfigurationSection("floors");
        if (f != null) {
            for (String id : f.getKeys(false)) {
                floors.put(id.toLowerCase(Locale.ROOT), f.getInt(id));
            }
        }
        Landmark top = isle.config().landmark(HEART_PLACE);
        if (top != null) {
            heart = new Box(top.minX(), top.minY(), top.minZ(), top.maxX(), top.maxY(), top.maxZ());
        }
        StringBuilder line = new StringBuilder();
        for (Gate g : gates) {
            line.append(line.length() == 0 ? "" : ", ").append(g.name()).append(' ').append(g.level());
        }
        isle.plugin().getLogger().info("Foraging Isle gates: " + gates.size() + " (" + line + "), "
                + floors.size() + " forest floors.");
    }

    /**
     * {@code isle-layout} from the live config.yml, or from the jar's own copy while the live file has none yet (a
     * deep patch adds it; until then the jar's numbers are the isle's).
     */
    static ConfigurationSection layout(AetherionForaging plugin) {
        ConfigurationSection live = plugin.getConfig().getConfigurationSection("isle-layout");
        if (live != null && !live.getKeys(false).isEmpty()) {
            return live;
        }
        try (InputStream in = plugin.getResource("config.yml")) {
            if (in == null) {
                return null;
            }
            YamlConfiguration jar = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            return jar.getConfigurationSection("isle-layout");
        } catch (IOException ex) {
            return null;
        }
    }

    static Location point(World world, ConfigurationSection sec) {
        if (sec == null || !sec.isSet("x") || !sec.isSet("y") || !sec.isSet("z")) {
            return null;
        }
        return new Location(world, sec.getDouble("x"), sec.getDouble("y"), sec.getDouble("z"));
    }

    // ------------------------------------------------------------------ reads

    public List<Gate> all() {
        return List.copyOf(gates);
    }

    public Gate byId(String id) {
        if (id == null) {
            return null;
        }
        for (Gate g : gates) {
            if (g.id().equalsIgnoreCase(id)) {
                return g;
            }
        }
        return null;
    }

    /** The Foraging level a gate opens at; 0 when there is no such gate. */
    public int levelOf(String id) {
        Gate g = byId(id);
        return g == null ? 0 : g.level();
    }

    static boolean staff(Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR;
    }

    /** True when the player may pass this gate now (their Foraging level), staff always. */
    public boolean mayPass(Player player, Gate gate) {
        return gate == null || gate.level() <= 0 || staff(player) || ForageBridge.level(player) >= gate.level();
    }

    /** True once the player walked through the gate with the level (the strand's step). */
    public boolean opened(Player player, Gate gate) {
        return gate == null || gate.level() <= 0 || isle.profiles().get(player).flags.contains(GATE + gate.id());
    }

    /** The forests (and the summit) a gate opens, by name. */
    public List<String> opensNames(Gate gate) {
        List<String> out = new ArrayList<>();
        for (String id : gate.opens()) {
            if (HEART.equals(id)) {
                Landmark top = isle.config().landmark(HEART_PLACE);
                out.add(top == null ? "The Old Heart" : top.display());
                continue;
            }
            Grove grove = Grove.byId(id);
            out.add(grove == null ? ForageText.pretty(id) : grove.display());
        }
        return out;
    }

    /**
     * The gate whose ground this spot is: its own box, a forest it opens (from one block under that forest's floor
     * up) or the summit. The highest such gate wins; null in the Vale and off the isle.
     */
    public Gate guarding(Location at) {
        if (gates.isEmpty() || !isle.onIsle(at)) {
            return null;
        }
        Grove grove = isle.grove(at);
        Gate best = null;
        for (Gate g : gates) {
            boolean here = g.box().contains(at, 0.0d);
            if (!here && grove != null && g.opens().contains(grove.id())) {
                Integer floor = floors.get(grove.id());
                here = floor == null || at.getY() >= floor - 1;
            }
            if (!here && heart != null && g.opens().contains(HEART)) {
                here = heart.contains(at, 0.0d);
            }
            if (here && (best == null || g.level() > best.level())) {
                best = g;
            }
        }
        return best;
    }

    /**
     * Where this player may not stand: deep inside the ground of a gate above their level (every sample round them
     * says so). Returns the lowest gate they cannot pass (its turn-back is where they go), or null.
     */
    Gate shutFor(Player player, Location at) {
        for (double[] d : AROUND) {
            Gate g = guarding(at.clone().add(d[0], 0.0d, d[1]));
            if (g == null || mayPass(player, g)) {
                return null;
            }
        }
        for (Gate g : gates) {
            if (!mayPass(player, g)) {
                return g;
            }
        }
        return null;
    }

    /**
     * A spot for the strand's arrow ({@code ForageAccess#forageIsleSpot}): {@code gate_<id>} (the middle of the gate's
     * box, on its floor) or {@code back_<id>} (where a refused player stands); null when unknown.
     */
    public Location spot(String key) {
        if (key == null) {
            return null;
        }
        String k = key.toLowerCase(Locale.ROOT);
        int cut = k.indexOf('_');
        if (cut < 0) {
            return null;
        }
        Gate g = byId(k.substring(cut + 1));
        World world = isle.isleWorld();
        if (g == null || world == null) {
            return null;
        }
        return switch (k.substring(0, cut)) {
            case "gate" -> g.box().centre(world);
            case "back" -> g.turnBack().clone();
            default -> null;
        };
    }

    // ------------------------------------------------------------------ the checks

    /** The gate's box: stepping in below its level sends the player back at once; with the level it opens. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location to = event.getTo();
        Location from = event.getFrom();
        if (gates.isEmpty() || to == null || (to.getBlockX() == from.getBlockX() && to.getBlockY() == from.getBlockY()
                && to.getBlockZ() == from.getBlockZ())) {
            return;
        }
        Player player = event.getPlayer();
        if (staff(player) || !isle.onIsle(to)) {
            return;
        }
        for (Gate g : gates) {
            if (!g.box().contains(to, 0.3d)) {
                continue;
            }
            if (!mayPass(player, g)) {
                event.setTo(back(g, to));
                refuse(player, g);
                return;
            }
            if (!opened(player, g)) {
                open(player, g);
            }
        }
    }

    /** Pearls, a ride, a hook: landing deep in a forest that is shut for the player sends them back. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Location to = event.getTo();
        Player player = event.getPlayer();
        if (gates.isEmpty() || to == null || staff(player) || event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN
                || event.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND || !isle.onIsle(to)) {
            return;
        }
        Gate shut = shutFor(player, to);
        if (shut != null) {
            event.setTo(back(shut, to));
            refuse(player, shut);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        String id = event.getPlayer().getUniqueId().toString();
        noted.keySet().removeIf(key -> key.startsWith(id));
        toldReady.removeIf(key -> key.startsWith(id));
    }

    /** Twice a second (ForageIsle): the district check, and one "you may pass now" per gate and visit. */
    void tick(List<Player> onIsle) {
        if (gates.isEmpty()) {
            return;
        }
        for (Player player : onIsle) {
            if (staff(player) || player.isInsideVehicle() || player.isDead()) {
                continue;
            }
            Location here = player.getLocation();
            if (player.isOnGround() || player.isInWater()) {
                Gate shut = shutFor(player, here);
                if (shut != null) {
                    player.teleport(back(shut, here), PlayerTeleportEvent.TeleportCause.PLUGIN);
                    refuse(player, shut);
                    continue;
                }
            }
            for (Gate g : gates) {
                if (opened(player, g)) {
                    continue;
                }
                if (mayPass(player, g) && toldReady.add(player.getUniqueId() + ":" + g.id())) {
                    ForageText.note(player, BarChrome.Icon.GATE_OPEN, "§6" + g.name() + " §7· Foraging " + g.level(),
                            NamedTextColor.GOLD, 140,
                            ForageText.t(player, "§fYou may pass now.", "§fDu darfst jetzt hindurch."),
                            "§7" + String.join(", ", opensNames(g)) + ForageText.t(player, " §7wait beyond it.",
                                    " §7warten dahinter."));
                }
                // one gate at a time: the lowest one not passed yet
                break;
            }
        }
    }

    /** The turn-back spot, facing the way the player looked (back towards the gate). */
    private Location back(Gate g, Location was) {
        Location spot = g.turnBack().clone();
        spot.setYaw(was.getYaw());
        spot.setPitch(was.getPitch());
        return spot;
    }

    private void refuse(Player player, Gate g) {
        String key = player.getUniqueId() + ":" + g.id();
        long now = System.currentTimeMillis();
        Long last = noted.get(key);
        if (last != null && now - last < NOTE_COOLDOWN_MS) {
            return;
        }
        noted.put(key, now);
        int have = ForageBridge.level(player);
        player.playSound(player.getLocation(), Sound.BLOCK_WOODEN_TRAPDOOR_CLOSE, SoundCategory.PLAYERS, 0.7f, 0.8f);
        ForageText.note(player, BarChrome.Icon.GATE, "§6" + g.name(), NamedTextColor.GOLD, 120,
                ForageText.t(player, "§fOpens at Foraging " + g.level() + " §7· you: " + have,
                        "§fÖffnet bei Foraging " + g.level() + " §7· du: " + have),
                ForageText.t(player, "§7Every tree you fell on the isle brings you closer.",
                        "§7Jeder Baum, den du auf der Insel fällst, bringt dich näher."));
    }

    /** The player passed the gate with the level: it opens for them, once. */
    void open(Player player, Gate g) {
        ForageProfile profile = isle.profiles().get(player);
        if (!profile.flags.add(GATE + g.id())) {
            return;
        }
        profile.dirty = true;
        player.playSound(player.getLocation(), Sound.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.PLAYERS, 0.8f, 0.7f);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.5f, 1.3f);
        World world = isle.isleWorld();
        if (world != null) {
            Location centre = g.box().centre(world).add(0.0d, 0.2d, 0.0d);
            Vfx.only(player, () -> Vfx.ring(centre, Color.fromRGB(0x8FD16A), 2.5d, 26));
        }
        ForageText.note(player, BarChrome.Icon.GATE_OPEN,
                ForageText.t(player, "§a" + g.name() + " is open", "§a" + g.name() + " ist offen"), NamedTextColor.GREEN, 160,
                "§f" + String.join("§7, §f", opensNames(g)),
                ForageText.t(player, "§7These woods are yours now.", "§7Diese Wälder gehören jetzt dir."));
    }

    /** DEV: open every gate for this player, or shut them all again (the levels still count). */
    String dev(Player player, boolean openAll) {
        ForageProfile profile = isle.profiles().get(player);
        for (Gate g : gates) {
            if (openAll) {
                profile.flags.add(GATE + g.id());
            } else {
                profile.flags.remove(GATE + g.id());
            }
        }
        toldReady.removeIf(key -> key.startsWith(player.getUniqueId().toString()));
        profile.dirty = true;
        return openAll ? "§aEvery gate open for you (the levels still count)." : "§eEvery gate shut for you.";
    }
}
