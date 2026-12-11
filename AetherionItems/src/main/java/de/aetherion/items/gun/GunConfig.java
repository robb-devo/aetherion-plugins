package de.aetherion.items.gun;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * {@code gun.yml}: every number of the Lullbreaker in one place (Robb: rough balance now, the big pass later, so the
 * numbers must not be scattered through the code). Read once per start; keys missing from the server's copy fall
 * back to the defaults in the jar.
 */
public final class GunConfig {

    static final String FILE = "gun.yml";

    private static volatile GunConfig current = new GunConfig(new YamlConfiguration());

    public final boolean enabled;

    public final double damage;
    public final double attackSpread;
    public final double critChance;
    public final double critDamage;

    public final int chambers;

    public final int pellets;
    public final double coneDegrees;
    public final double pelletShare;
    public final double scatterRange;
    public final double falloffFrom;
    public final double falloffFloor;
    public final int scatterCooldown;
    public final double knockback;

    public final double rifleShare;
    public final double rifleRange;
    public final int rifleCooldown;
    public final double headshotMult;
    public final double headshotFrom;
    public final int pierce;
    public final double pierceKeep;
    public final boolean killRefund;

    public final int holdTicks;
    public final double zoom;
    public final double slow;
    public final int steadyTicks;
    public final double moveTolerance;

    public final int reloadTicks;

    public final boolean hideSwing;
    public final boolean kick;
    public final float scatterVolume;
    public final float rifleVolume;

    GunConfig(YamlConfiguration y) {
        enabled = y.getBoolean("enabled", true);

        ConfigurationSection st = section(y, "stats");
        damage = Math.max(1.0, st.getDouble("damage", 66));
        attackSpread = Math.max(0.0, st.getDouble("attack-spread", 10));
        critChance = clamp(st.getDouble("crit-chance", 10), 0.0, 100.0);
        critDamage = Math.max(0.0, st.getDouble("crit-damage", 75));

        chambers = clampInt(y.getInt("chambers", 6), 1, 6);

        ConfigurationSection sc = section(y, "scatter");
        pellets = clampInt(sc.getInt("pellets", 9), 1, 16);
        coneDegrees = clamp(sc.getDouble("cone-degrees", 10), 0.0, 45.0);
        pelletShare = clamp(sc.getDouble("pellet-share", 0.14), 0.0, 5.0);
        scatterRange = clamp(sc.getDouble("range", 16), 2.0, 48.0);
        falloffFrom = clamp(sc.getDouble("falloff-from", 6), 0.0, scatterRange);
        falloffFloor = clamp(sc.getDouble("falloff-floor", 0.35), 0.0, 1.0);
        scatterCooldown = clampInt(sc.getInt("cooldown-ticks", 15), 4, 100);
        knockback = clamp(sc.getDouble("knockback", 0.55), 0.0, 2.0);

        ConfigurationSection r = section(y, "rifle");
        rifleShare = clamp(r.getDouble("share", 2.0), 0.0, 20.0);
        rifleRange = clamp(r.getDouble("range", 72), 8.0, 120.0);
        rifleCooldown = clampInt(r.getInt("cooldown-ticks", 24), 4, 200);
        headshotMult = clamp(r.getDouble("headshot-mult", 1.3), 1.0, 5.0);
        headshotFrom = clamp(r.getDouble("headshot-from", 0.72), 0.5, 0.95);
        pierce = clampInt(r.getInt("pierce", 3), 1, 8);
        pierceKeep = clamp(r.getDouble("pierce-keep", 0.7), 0.0, 1.0);
        killRefund = r.getBoolean("kill-refund", true);

        ConfigurationSection a = section(y, "aim");
        holdTicks = clampInt(a.getInt("hold-ticks", 6), 5, 20);
        zoom = clamp(a.getDouble("zoom", 3.0), 1.0, 8.0);
        slow = clamp(a.getDouble("slow", 0.45), 0.0, 0.9);
        steadyTicks = clampInt(a.getInt("steady-ticks", 16), 1, 200);
        moveTolerance = clamp(a.getDouble("move-tolerance", 0.03), 0.001, 1.0);

        reloadTicks = clampInt(section(y, "reload").getInt("ticks", 44), 24, 400);

        ConfigurationSection f = section(y, "feel");
        hideSwing = f.getBoolean("hide-swing", true);
        kick = f.getBoolean("kick", true);
        scatterVolume = (float) clamp(f.getDouble("scatter-volume", 1.8), 0.1, 6.0);
        rifleVolume = (float) clamp(f.getDouble("rifle-volume", 2.6), 0.1, 6.0);
    }

    /** The server's copy over the jar's defaults; writes the default file on the first start. */
    public static GunConfig load(JavaPlugin plugin) {
        File file = new File(plugin.getDataFolder(), FILE);
        if (!file.exists()) {
            plugin.saveResource(FILE, false);
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource(FILE)) {
            if (in != null) {
                yaml.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("gun.yml defaults unreadable: " + ex.getMessage());
        }
        GunConfig loaded = new GunConfig(yaml);
        current = loaded;
        return loaded;
    }

    /** The numbers in force (the defaults until {@link #load} has run: the item factory may be asked earlier). */
    public static GunConfig current() {
        return current;
    }

    /** How much of a pellet's damage is left {@code distance} blocks out. */
    public double falloff(double distance) {
        if (distance <= falloffFrom || scatterRange <= falloffFrom) {
            return 1.0;
        }
        double t = Math.min(1.0, (distance - falloffFrom) / (scatterRange - falloffFrom));
        return 1.0 - t * (1.0 - falloffFloor);
    }

    private static ConfigurationSection section(YamlConfiguration y, String path) {
        ConfigurationSection s = y.getConfigurationSection(path);
        return s != null ? s : y.createSection(path);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int clampInt(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
