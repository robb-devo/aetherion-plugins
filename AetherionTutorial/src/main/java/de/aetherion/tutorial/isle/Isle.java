package de.aetherion.tutorial.isle;

import de.aetherion.core.api.Spoken;

import de.aetherion.tutorial.Marks;
import de.aetherion.tutorial.TutorialPlugin;

import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;

/**
 * The isle role: everything that only exists on the backend that carries the world {@code morningbell}. Puts up the
 * cast, listens in on the gameplay plugins ({@link Notes}), runs the lessons ({@link Director}) and keeps the house
 * rules ({@link IsleRules}).
 */
public final class Isle {

    private final TutorialPlugin plugin;
    private final World world;
    private final Marks marks;
    private final Skins skins;
    private final Cast cast;
    private final Director director;
    private final IsleRules rules;
    private final Scenes scenes;
    private final Boss boss;
    private final BoosterGift boosters;
    private final Places places;
    private final Ambient ambient;
    private final Wildlife wildlife;
    private final IsleProps props;
    private final QuarryWorks cart;
    private final MorningBell bell;
    private final HiddenChests secrets;
    private final Graveyard graveyard;
    private final Birds birds;
    private Notes notes;
    private BukkitTask slow;
    private BukkitTask fast;
    private BukkitTask life;

    private Isle(TutorialPlugin plugin, World world, Marks marks) {
        this.plugin = plugin;
        this.world = world;
        this.marks = marks;
        this.skins = new Skins(plugin);
        this.cast = new Cast(plugin, this);
        this.director = new Director(plugin, this);
        this.rules = new IsleRules(plugin, this);
        this.scenes = new Scenes(plugin, this);
        this.boss = new Boss(plugin, this);
        this.boosters = new BoosterGift(plugin, this);
        this.places = new Places(this);
        this.ambient = new Ambient(plugin, this);
        this.wildlife = new Wildlife(plugin, this);
        this.props = new IsleProps(plugin, this);
        this.cart = new QuarryWorks(plugin, this);
        this.bell = new MorningBell(plugin, this);
        this.secrets = new HiddenChests(plugin, this);
        this.graveyard = new Graveyard(plugin, this);
        this.birds = new Birds(plugin, this);
    }

    /** Null when the world has no {@code isle.json} (the island was not built by tools/isle). */
    public static Isle open(TutorialPlugin plugin, World world) {
        File file = new File(world.getWorldFolder(), "isle.json");
        if (!file.isFile()) {
            plugin.getLogger().severe("The world '" + world.getName() + "' has no isle.json: no lessons here. "
                    + "Build the island with AetherionTutorial/tools/isle and copy isle.json into the world folder.");
            return null;
        }
        Marks marks;
        try {
            marks = Marks.load(file);
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().severe("Could not read " + file.getPath() + ": " + ex);
            return null;
        }
        // places the plugin carries itself, for an island that was built before they were (see Marks.adopt)
        try (java.io.InputStream in = plugin.getResource("isle/graveyard.json")) {
            if (in != null && marks.adopt("graveyard", new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))) {
                plugin.getLogger().info("[Morningbell] isle.json does not know the old graveyard yet: its marks and the "
                        + "way to it come from the plugin.");
            }
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().warning("Could not read the graveyard's marks: " + ex);
        }
        try (java.io.InputStream in = plugin.getResource("isle/links.json")) {
            if (in != null && marks.adoptLinks(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))) {
                plugin.getLogger().info("[Morningbell] the ways that join the trail (the harbour road) come from the plugin.");
            }
        } catch (IOException | RuntimeException ex) {
            plugin.getLogger().warning("Could not read the trail's links: " + ex);
        }
        Isle isle = new Isle(plugin, world, marks);
        isle.start();
        return isle;
    }

    private void start() {
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_FIRE_TICK, false);
        world.setGameRule(GameRule.KEEP_INVENTORY, true);
        world.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRule.SHOW_DEATH_MESSAGES, false);
        world.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        // a still world: no crop grows, no leaf decays, no grass creeps (what must grow back, the plugins put back)
        world.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRule.SPAWN_RADIUS, 0);
        world.setGameRule(GameRule.DO_INSOMNIA, false);
        world.setGameRule(GameRule.DO_PATROL_SPAWNING, false);
        world.setGameRule(GameRule.DO_TRADER_SPAWNING, false);
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(plugin.getConfig().getLong("isle.morning-time", 450L));
        org.bukkit.Location arrival = marks.at(world, "arrival");
        if (arrival != null) {
            world.setSpawnLocation(arrival);
        }
        places.register();
        try {
            // Items puts huntable wildlife around every player in an overworld: not here, nothing wanders into a lesson
            de.aetherion.items.world.WildlifeLooks.quietWorld(world.getName());
        } catch (LinkageError ignored) {
            // an Items build without the switch: the animals are a nuisance, not a danger
        }
        try {
            // Items keeps the daylight cycle running in every overworld: here it is always this one morning
            de.aetherion.items.world.WorldRulesListener.exempt(world.getName());
        } catch (LinkageError ignored) {
            // an Items build without the switch: the morning is put back below, every ten seconds
        }
        skins.onSigned(cast::redress);
        Bukkit.getPluginManager().registerEvents(rules, plugin);
        Bukkit.getPluginManager().registerEvents(ambient, plugin);
        Bukkit.getPluginManager().registerEvents(new SignMend(plugin, world), plugin);
        // the isle is part of the network: a visitor travels by command and by the Journal like anywhere else;
        // somebody in the lessons stays until Captain Wim takes them over (the commands they type: IsleRules)
        try {
            de.aetherion.core.network.NetworkRouter.hold(
                    player -> player.getWorld() == world() && !player.hasPermission(de.aetherion.tutorial.TutorialPlugin.ADMIN)
                            && !director.free(player),
                    player -> Spoken.line(player, de.aetherion.tutorial.Txt.t(player,
                            "§e✦ §7That works on the mainland. §fThe island first§7: the bar at the top shows your next step.",
                            "§e✦ §7Das geht auf dem Festland. §fErst die Insel§7: Die Leiste oben zeigt deinen nächsten Schritt.")));
        } catch (LinkageError ignored) {
            // an older Core without the hold: its menus open their local pages, as before
        }
        Bukkit.getPluginManager().registerEvents(boss, plugin);
        Bukkit.getPluginManager().registerEvents(boosters, plugin);
        Bukkit.getPluginManager().registerEvents(cart, plugin);
        Bukkit.getPluginManager().registerEvents(bell, plugin);
        Bukkit.getPluginManager().registerEvents(secrets, plugin);
        Bukkit.getPluginManager().registerEvents(props, plugin);
        Bukkit.getPluginManager().registerEvents(graveyard, plugin);
        // one tick later: Quests registers its progress service in its own onEnable, FancyNpcs loads its bodies late
        Bukkit.getScheduler().runTask(plugin, () -> {
            notes = Notes.install(director);
            if (notes == null) {
                plugin.getLogger().warning("AetherionQuests is not here: the lessons cannot see what players do.");
            }
            cast.spawnAll();
            secrets.seed();
            for (Player player : world.getPlayers()) {
                rules.admit(player, false);
            }
        });
        slow = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            // Quests registers its service again when it reloads: the listener goes back in front of it
            if (!(de.aetherion.core.api.AetherServices.quests() instanceof Notes)) {
                notes = Notes.install(director);
            }
            director.heartbeat();
            props.tick();
        }, 20L, 10L);
        life = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            ambient.tend();
            wildlife.tend();
            morning();
        }, 100L, 200L);
        fast = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            scenes.tick();
            boss.tick();
            cart.tick();
            bell.tick();
            graveyard.tick(Bukkit.getCurrentTick());
            birds.tick();
        }, 20L, 1L);
        plugin.getLogger().info("Morningbell is open: " + marks.keys().size() + " named spots, world '" + world.getName() + "'.");
    }

    /** The island's sky never moves on: whoever has no lesson (staff, visitors' world time) sees the morning too. */
    private void morning() {
        if (Boolean.TRUE.equals(world.getGameRuleValue(GameRule.DO_DAYLIGHT_CYCLE))) {
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        }
        if (Boolean.TRUE.equals(world.getGameRuleValue(GameRule.DO_MOB_SPAWNING))) {
            world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        }
        long morning = plugin.getConfig().getLong("isle.morning-time", 450L);
        if (Math.abs(world.getTime() - morning) > 40L) {
            world.setTime(morning);
        }
    }

    public void close() {
        if (slow != null) {
            slow.cancel();
        }
        if (fast != null) {
            fast.cancel();
        }
        if (life != null) {
            life.cancel();
        }
        ambient.clear();
        wildlife.clear();
        birds.clear();
        graveyard.close();
        props.clear();
        cart.clear();
        bell.clear();
        places.unregister();
        boss.shutdown();
        scenes.shutdown();
        director.shutdown();
        SkyArrow.clearAll();
        Outline.clearAll();
        if (notes != null) {
            notes.uninstall();
            notes = null;
        }
        cast.removeAll();
    }

    TutorialPlugin plugin() {
        return plugin;
    }

    public World world() {
        return world;
    }

    public Marks marks() {
        return marks;
    }

    Skins skins() {
        return skins;
    }

    Cast cast() {
        return cast;
    }

    public Director director() {
        return director;
    }

    IsleRules rules() {
        return rules;
    }

    Scenes scenes() {
        return scenes;
    }

    Graveyard graveyard() {
        return graveyard;
    }

    Boss boss() {
        return boss;
    }

    IsleProps props() {
        return props;
    }

    BoosterGift boosters() {
        return boosters;
    }

    MorningBell bell() {
        return bell;
    }
}
