package de.aetherion.dungeons.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * The plugin's three files of numbers: {@code config.yml} (the run, the hub, shades, secrets, the shrine, the
 * grade, caskets, the map, sounds), {@code floors.yml} (monsters and waves) and {@code loot.yml}. Every read
 * goes without a default in code: a key missing from the server's file falls back to the file in the jar, so
 * the jar's files are the one place the defaults stand.
 */
public final class Tune {

    private final FileConfiguration main;
    private final FileConfiguration floors;
    private final FileConfiguration loot;

    private Tune(FileConfiguration main, FileConfiguration floors, FileConfiguration loot) {
        this.main = main;
        this.floors = floors;
        this.loot = loot;
    }

    public static Tune load(JavaPlugin plugin) {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        return new Tune(plugin.getConfig(), file(plugin, "floors.yml"), file(plugin, "loot.yml"));
    }

    /** The jar's own files, for tests. */
    public static Tune defaults(ClassLoader loader) {
        return new Tune(resource(loader, "config.yml"), resource(loader, "floors.yml"), resource(loader, "loot.yml"));
    }

    private static FileConfiguration file(JavaPlugin plugin, String name) {
        File file = new File(plugin.getDataFolder(), name);
        if (!file.isFile()) {
            plugin.saveResource(name, false);
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource(name)) {
            if (in != null) {
                yaml.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            }
        } catch (java.io.IOException e) {
            plugin.getLogger().warning("Could not read the jar's " + name + ": " + e.getMessage());
        }
        return yaml;
    }

    private static FileConfiguration resource(ClassLoader loader, String name) {
        try (InputStream in = loader.getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("no " + name + " on the class path");
            }
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            return yaml;
        } catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException e) {
            throw new IllegalStateException(name + ": " + e.getMessage(), e);
        }
    }

    public FileConfiguration main() {
        return main;
    }

    public FileConfiguration floors() {
        return floors;
    }

    public FileConfiguration loot() {
        return loot;
    }

    public int i(String path) {
        return main.getInt(path);
    }

    public double d(String path) {
        return main.getDouble(path);
    }

    public boolean b(String path) {
        return main.getBoolean(path);
    }

    public String s(String path) {
        String value = main.getString(path);
        return value == null ? "" : value;
    }

    public ConfigurationSection section(String path) {
        return main.getConfigurationSection(path);
    }

    /** Seconds from the config as ticks. */
    public int ticks(String secondsPath) {
        return (int) Math.round(main.getDouble(secondsPath) * 20.0);
    }
}
