package de.aetherion.core.api;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.WrappedParticle;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Particles are accents, not the effect: one filter on every particle packet a player receives, from any plugin
 * (bosses, skills, weapons, world ambience). Bursts are cut to {@code scale} of their count (at least 1, at most
 * {@code max-per-burst}), each player gets at most {@code budget-per-tick} particles a tick (the rest is dropped),
 * and nothing is forced past the vanilla 32-block range unless {@code long-range} is on. Shapes drawn from single
 * particles (rings, lines) keep every point until the budget runs out; display entities and the pack carry the look.
 *
 * <p>Independent of the diet, vanilla's damage hearts (one per two health a melee hit takes, so hundreds on a crit
 * against a big mob) are capped at {@code damage-hearts-max} a hit: they covered the screen.
 *
 * <p>Quiet places: inside a place a plugin names with {@link #quiet} (a rectangle of whole columns, or only the
 * columns of it a table marks) no server-sent particle reaches a player
 * at all (Robb 2026-12-09 about the Borderlands: "diese drecks vanilla partikel ... so ein rotz soll weg"). What
 * happens there is drawn by our own displays; the filter is the net under it for everything that was missed
 * (vanilla mobs, hit sparks, old weapon code). {@code particles.none-servers} does the same for a whole server.
 *
 * <p>Since 2026-12-13 the whole network is such a place (Robb: vanilla particles "müssen natürlich weg ... was
 * Custom Eigenes passt besser"): every plugin draws through Core's {@link Vfx#particle}, which never spawns a vanilla
 * particle, so with {@code particles.vanilla} false (the default, also when the key is missing) every server-sent
 * particle is dropped on every server, and so are the entity events that make the client spray its own vanilla
 * particles for a mob (the death puff, the spawn puff, love and taming hearts, teleport swirls) and other players'
 * critical-hit stars. {@code particles.vanilla: true} brings back the old behaviour (quiet places, none-servers, diet).
 *
 * <p>Needs ProtocolLib; the only class that touches it, so Core runs without it.
 */
public final class ParticleDiet {

    /**
     * A rectangle of a world (whole columns) where every server-sent particle is dropped; with a {@code mask} (one
     * entry a column, row by row along x, first row at minZ) only in the columns it marks. The mask is never
     * changed after it was handed over: packets are filtered on more than one thread.
     */
    record Zone(String name, String world, int minX, int minZ, int maxX, int maxZ, boolean[] mask) {
        boolean holds(String inWorld, double x, double z) {
            if (!world.equalsIgnoreCase(inWorld) || x < minX || x >= maxX + 1.0 || z < minZ || z >= maxZ + 1.0) {
                return false;
            }
            if (mask == null) {
                return true;
            }
            int i = (int) Math.floor(x) - minX;
            int j = (int) Math.floor(z) - minZ;
            return mask[j * (maxX - minX + 1) + i];
        }

        int columns() {
            if (mask == null) {
                return (maxX - minX + 1) * (maxZ - minZ + 1);
            }
            int n = 0;
            for (boolean b : mask) {
                if (b) {
                    n++;
                }
            }
            return n;
        }
    }

    private static final java.util.List<Zone> QUIET = new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * Names a quiet place (a second call with the same name replaces the first). Safe to call before the filter is
     * installed and on a server without ProtocolLib (then nothing is filtered and no proof line is printed).
     */
    public static void quiet(String name, String world, int minX, int minZ, int maxX, int maxZ) {
        if (name == null || world == null) {
            return;
        }
        QUIET.removeIf(zone -> zone.name().equals(name));
        QUIET.add(new Zone(name, world, Math.min(minX, maxX), Math.min(minZ, maxZ), Math.max(minX, maxX),
                Math.max(minZ, maxZ), null));
    }

    /**
     * Names a quiet place by its columns: {@code columns} holds one entry a column, row by row along x ({@code width}
     * a row), the first row at {@code minZ}. Only marked columns are quiet. The array is copied.
     */
    public static void quiet(String name, String world, int minX, int minZ, int width, boolean[] columns) {
        if (name == null || world == null || columns == null || width <= 0 || columns.length == 0
                || columns.length % width != 0) {
            return;
        }
        QUIET.removeIf(zone -> zone.name().equals(name));
        QUIET.add(new Zone(name, world, minX, minZ, minX + width - 1, minZ + columns.length / width - 1,
                columns.clone()));
    }

    /** Takes a quiet place away again (its plugin shuts down). */
    public static void loud(String name) {
        if (name != null) {
            QUIET.removeIf(zone -> zone.name().equals(name));
        }
    }

    /** True when a particle at this spot would be dropped because of a quiet place. */
    public static boolean quietAt(String world, double x, double z) {
        if (world == null) {
            return false;
        }
        for (Zone zone : QUIET) {
            if (zone.holds(world, x, z)) {
                return true;
            }
        }
        return false;
    }

    private final double scale;
    private final int maxPerBurst;
    private final int budget;
    private final boolean longRange;
    private final boolean diet;
    private final int heartCap;
    /** No server-sent particle reaches a player here: our own displays carry every look (Robb's house rule). */
    private final boolean none;
    /** Per player: {tick, particles sent this tick}. Packets go out on more than one thread. */
    private final Map<UUID, long[]> spent = new ConcurrentHashMap<>();

    private ParticleDiet(ConfigurationSection cfg, boolean diet, boolean none) {
        this.diet = diet;
        this.none = none;
        this.heartCap = Math.max(0, cfg == null ? 3 : cfg.getInt("damage-hearts-max", 3));
        this.scale = Math.max(0.05, Math.min(1.0, cfg == null ? 0.35 : cfg.getDouble("scale", 0.35)));
        this.maxPerBurst = Math.max(1, cfg == null ? 10 : cfg.getInt("max-per-burst", 10));
        this.budget = Math.max(1, cfg == null ? 60 : cfg.getInt("budget-per-tick", 60));
        this.longRange = cfg != null && cfg.getBoolean("long-range", false);
    }

    /** Registers the filter (heart cap always, the diet only when {@code diet}). Call once ProtocolLib is enabled. */
    /**
     * Entity events after which the client sprays vanilla particles of its own: 6/7 taming smoke and hearts, 12-14
     * villager hearts and clouds, 15 witch magic, 18 love hearts, 20 a mob's spawn puff, 42 villager sweat,
     * 46 teleport swirls, 60 the death puff. Their sounds (if any) are separate packets and stay.
     */
    static final java.util.Set<Byte> PARTICLE_EVENTS = java.util.Set.of(
            (byte) 6, (byte) 7, (byte) 12, (byte) 13, (byte) 14, (byte) 15, (byte) 18, (byte) 20, (byte) 42,
            (byte) 46, (byte) 60);
    /** Animate actions that are only particles: 4 a critical hit's stars, 5 the enchanted-hit stars. */
    static final java.util.Set<Integer> PARTICLE_ANIMATIONS = java.util.Set.of(4, 5);

    public static void install(JavaPlugin plugin, ConfigurationSection cfg, boolean diet) {
        // Robb 2026-12-09: no vanilla particles in the Borderlands. That place is named by AetherionItems through
        // quiet(); a whole server can be listed in particles.none-servers (default: none, because elsewhere fire,
        // smoke and many effects are still drawn with them and would simply be missing).
        String here = de.aetherion.core.network.ServerNames.resolve(
                plugin.getConfig().getString("network.this-server", ""), Bukkit.getPort(), null);
        java.util.List<String> noneServers = cfg != null && cfg.isList("none-servers")
                ? cfg.getStringList("none-servers") : java.util.List.of();
        boolean none = false;
        for (String name : noneServers) {
            if (name != null && name.trim().equalsIgnoreCase(here)) {
                none = true;
            }
        }
        boolean vanilla = cfg != null && cfg.getBoolean("vanilla", false);
        if (!vanilla) {
            none = true;
            installEventNet(plugin);
        }
        ParticleDiet filter = new ParticleDiet(cfg, diet, none);
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(plugin, ListenerPriority.HIGH,
                PacketType.Play.Server.WORLD_PARTICLES) {
            @Override
            public void onPacketSending(PacketEvent event) {
                filter.filter(event);
            }
        });
        plugin.getLogger().info("Damage hearts capped at " + filter.heartCap + " a hit.");
        if (!vanilla) {
            plugin.getLogger().info("[Proof] Vanilla particles OFF network-wide on " + here + ": every server-sent "
                    + "particle and particle entity event is dropped; our effects come from Vfx (own pack art).");
        } else if (none) {
            plugin.getLogger().info("[Proof] Vanilla particles OFF on " + here + ": every server-sent particle is dropped.");
        } else if (QUIET.isEmpty()) {
            plugin.getLogger().info("[Proof] Vanilla particles: no quiet place on this server (" + here + ").");
        }
        for (Zone zone : QUIET) {
            plugin.getLogger().info("[Proof] Vanilla particles OFF in " + zone.name() + " (" + zone.world() + ", x "
                    + zone.minX() + ".." + zone.maxX() + ", z " + zone.minZ() + ".." + zone.maxZ() + ", "
                    + zone.columns() + " columns): every server-sent particle there is dropped.");
        }
        if (diet) {
            plugin.getLogger().info("Particle diet on: x" + filter.scale + ", max " + filter.maxPerBurst + " a burst, "
                    + filter.budget + " a tick per player" + (filter.longRange ? "" : ", 32-block range"));
        }
    }

    /** Drops the entity events and animate actions that only make the client spray vanilla particles. */
    private static void installEventNet(JavaPlugin plugin) {
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(plugin, ListenerPriority.HIGH,
                PacketType.Play.Server.ENTITY_STATUS, PacketType.Play.Server.ANIMATION) {
            @Override
            public void onPacketSending(PacketEvent event) {
                try {
                    PacketContainer packet = event.getPacket();
                    if (event.getPacketType() == PacketType.Play.Server.ENTITY_STATUS) {
                        Byte status = packet.getBytes().readSafely(0);
                        if (status != null && PARTICLE_EVENTS.contains(status)) {
                            event.setCancelled(true);
                        }
                    } else {
                        Integer action = packet.getIntegers().readSafely(1);
                        if (action != null && PARTICLE_ANIMATIONS.contains(action)) {
                            event.setCancelled(true);
                        }
                    }
                } catch (RuntimeException | LinkageError ignored) {
                    // a layout we do not know: let the packet through
                }
            }
        });
    }

    private void filter(PacketEvent event) {
        if (event.getPlayer() == null) {
            return;
        }
        if (none) {
            event.setCancelled(true);
            return;
        }
        PacketContainer packet = event.getPacket();
        if (!QUIET.isEmpty() && inQuietPlace(event, packet)) {
            event.setCancelled(true);
            return;
        }
        int count = packet.getIntegers().read(0);
        if (heartCap > 0 && count > heartCap && damageHearts(packet)) {
            packet.getIntegers().write(0, heartCap);
            count = heartCap;
        }
        if (!diet) {
            return;
        }
        // count 0 is one particle whose offsets are its velocity: leave it as it is.
        int cut = count <= 0 ? 0 : Math.max(1, Math.min(maxPerBurst, (int) Math.round(count * scale)));
        long tick = Bukkit.getCurrentTick();
        long[] used = spent.computeIfAbsent(event.getPlayer().getUniqueId(), id -> new long[] {tick, 0L});
        synchronized (used) {
            if (used[0] != tick) {
                used[0] = tick;
                used[1] = 0L;
            }
            int cost = Math.max(1, cut);
            if (used[1] + cost > budget) {
                event.setCancelled(true);
                return;
            }
            used[1] += cost;
        }
        if (cut != count) {
            packet.getIntegers().write(0, cut);
        }
        if (!longRange && packet.getBooleans().size() > 0 && packet.getBooleans().read(0)) {
            packet.getBooleans().write(0, false);
        }
    }

    /** The particle's own spot decides, in the world the receiving player is in. Never throws: a packet goes on. */
    private static boolean inQuietPlace(PacketEvent event, PacketContainer packet) {
        try {
            String world = event.getPlayer().getWorld().getName();
            return quietAt(world, packet.getDoubles().read(0), packet.getDoubles().read(2));
        } catch (RuntimeException | LinkageError ignored) {
            return false;       // a player still logging in, or a packet layout that is not the one we know
        }
    }

    private static boolean damageHearts(PacketContainer packet) {
        try {
            WrappedParticle<?> particle = packet.getNewParticles().readSafely(0);
            return particle != null && particle.getParticle() == Particle.DAMAGE_INDICATOR;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
