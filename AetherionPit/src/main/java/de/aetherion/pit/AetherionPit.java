package de.aetherion.pit;

import de.aetherion.pit.command.PitCommand;
import de.aetherion.pit.data.PitDataStore;
import de.aetherion.pit.hub.HubAmbient;
import de.aetherion.pit.hub.HubChest;
import de.aetherion.pit.hub.HubDecor;
import de.aetherion.pit.hub.HubEvents;
import de.aetherion.pit.hub.HubGate;
import de.aetherion.pit.hub.HubGuide;
import de.aetherion.pit.hub.HubHolograms;
import de.aetherion.pit.hub.HubOwl;
import de.aetherion.pit.hub.HubParkour;
import de.aetherion.pit.hub.HubPortals;
import de.aetherion.pit.hub.HubSeats;
import de.aetherion.pit.hub.HubSecrets;
import de.aetherion.pit.hub.HubStall;
import de.aetherion.pit.hub.HubTrails;
import de.aetherion.pit.hub.fx.HubFx;
import de.aetherion.pit.hud.PitXpBarHud;
import de.aetherion.pit.listener.HubRulesListener;
import de.aetherion.pit.listener.PitZoneListener;
import de.aetherion.pit.menu.HubDevMenu;
import de.aetherion.pit.npc.HubNpcFancyListener;
import de.aetherion.pit.npc.HubNpcService;
import de.aetherion.pit.placeholder.PitPlaceholders;
import de.aetherion.pit.service.PitLevelService;
import de.aetherion.pit.service.SafeZoneService;
import de.aetherion.pit.service.TransferBridge;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * The hub (the plugin keeps the name of the old Pit). Since round 5 (2026-11-28) the hub is the island and nothing
 * else: the moon gate to Aetherion, the owl (Discord), the tinkerer's chest (modpack), the duck and its ducklings,
 * the Sky Path, the outfitter's stall, benches, and things that happen in the sky.
 */
public final class AetherionPit extends JavaPlugin {

    private static AetherionPit instance;
    private SafeZoneService safeZone;
    private PitDataStore data;
    private PitLevelService levels;
    private TransferBridge transfer;
    private HubNpcService hubNpcs;
    private HubGuide guide;
    private PitXpBarHud xpHud;
    private HubPortals portals;
    private HubGate gateFx;
    private HubDecor decor;
    private HubParkour parkour;
    private HubSecrets secrets;
    private HubOwl owl;
    private HubChest chest;
    private HubSeats seats;
    private HubTrails trails;
    private HubStall stall;
    private HubAmbient ambient;
    private HubEvents events;
    private de.aetherion.pit.hub.HubGreeter greeter;
    private de.aetherion.pit.hub.HubWay way;
    private de.aetherion.pit.hub.HubCompass compass;
    private de.aetherion.pit.hub.HubArrival arrival;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        mergeNewConfigDefaults();
        HubFx.init(this);
        safeZone = new SafeZoneService(this);
        data = new PitDataStore(this);
        levels = new PitLevelService(this, data);
        transfer = new TransferBridge(this);
        hubNpcs = new HubNpcService(this);
        guide = new HubGuide(this);
        portals = new HubPortals(this);
        gateFx = new HubGate(this);
        decor = new HubDecor(this);
        parkour = new HubParkour(this);
        trails = new HubTrails(this);
        secrets = new HubSecrets(this);
        // a wipe on any backend reaches the lobby's own small stores too (best time, ducklings)
        de.aetherion.core.wipe.PlayerWipes.register("lobby", id -> {
            if (parkour != null) {
                parkour.forget(id);
            }
            if (secrets != null) {
                secrets.forget(id);
            }
        });
        owl = new HubOwl(this);
        chest = new HubChest(this);
        seats = new HubSeats(this);
        stall = new HubStall(this);
        ambient = new HubAmbient(this);
        events = new HubEvents(this);
        greeter = new de.aetherion.pit.hub.HubGreeter(this);
        greeter.start();
        way = new de.aetherion.pit.hub.HubWay(this);
        arrival = new de.aetherion.pit.hub.HubArrival(this);
        compass = new de.aetherion.pit.hub.HubCompass(this);
        xpHud = new PitXpBarHud(this);
        getServer().getPluginManager().registerEvents(new PitZoneListener(this), this);
        getServer().getPluginManager().registerEvents(new HubRulesListener(this), this);
        new HubDevMenu(this);
        HubNpcFancyListener.register(this, hubNpcs);
        hubNpcs.start();
        guide.start();
        PitPlaceholders.tryRegister(this);
        de.aetherion.pit.placeholder.HubBadges.tryRegister(this);
        PitCommand cmd = new PitCommand(this);
        var pit = getCommand("pit");
        if (pit != null) {
            pit.setExecutor(cmd);
            pit.setTabCompleter(cmd);
        }
        var ae = getCommand("aetherion");
        if (ae != null) {
            ae.setExecutor((sender, c, l, a) -> {
                if (sender instanceof Player player) {
                    transfer.toAetherion(player);
                }
                return true;
            });
        }
        var tutorial = getCommand("tutorial");
        if (tutorial != null) {
            tutorial.setExecutor((sender, c, l, a) -> {
                if (sender instanceof Player player) {
                    boolean replay = a.length > 0 && (a[0].equalsIgnoreCase("replay") || a[0].equalsIgnoreCase("nochmal"));
                    transfer.toTutorial(player, replay);
                }
                return true;
            });
        }
        var hub = getCommand("hub");
        if (hub != null) {
            hub.setExecutor((sender, c, l, a) -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Players only.");
                    return true;
                }
                org.bukkit.Location spawn = safeZone.spawn();
                if (spawn == null) {
                    player.sendMessage("§cSpawn not configured.");
                    return true;
                }
                player.teleport(spawn);
                return true;
            });
        }
        // /language and /sprache on the hub too (2026-11-29, Robb): the network's picker, or straight to en/de
        var language = getCommand("language");
        if (language != null) {
            language.setExecutor((sender, c, l, a) -> {
                if (sender instanceof Player player) {
                    language(player, a.length > 0 ? a[0] : null);
                }
                return true;
            });
        }
        // a new choice shows the hub's own texts (scrolls, plaques, signs) in that language right away
        de.aetherion.core.api.AetherServices.addLangListener(p -> Bukkit.getScheduler().runTask(this, () -> {
            if (guide != null) {
                guide.languageChanged(p);
            }
        }));
        var modpack = getCommand("modpack");
        if (modpack != null) {
            modpack.setExecutor((sender, c, l, a) -> {
                if (sender instanceof Player player) {
                    guide.modpackCard(player);
                }
                return true;
            });
        }
        var dev = getCommand("dev");
        if (dev != null) {
            dev.setExecutor((sender, c, l, a) -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Players only.");
                    return true;
                }
                if (!player.hasPermission("aetherion.pit.admin")) {
                    player.sendMessage("§cNo permission.");
                    return true;
                }
                HubDevMenu.open(player);
                return true;
            });
        }
        betaNotice();
        getLogger().info("AetherionPit enabled: the hub island, safe box " + safeZone.describe() + ".");
        de.aetherion.pit.world.HubSchemPaster.maybePaste(this);
    }

    /**
     * One quiet line now and then that the network is in beta (it replaces the lobby plugin's test announcements).
     * {@code beta-notice.minutes: 0} switches it off.
     */
    private void betaNotice() {
        int minutes = getConfig().getInt("beta-notice.minutes", 0);
        if (minutes <= 0) {
            return;
        }
        long period = minutes * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                boolean de = HubHolograms.german(p);
                p.sendMessage(Component.text(" ✦ ", TextColor.color(0xB06CFF)).append(Component.text(de
                        ? "Lullvane ist in der Beta. Fehler gefunden? Die Posteule bringt dich zu unserem Discord."
                        : "Lullvane is in beta. Found a bug? The owl takes you to our Discord.", TextColor.color(0xC9C2D6))));
            }
        }, period, period);
    }

    /** Keep live hub configs updated when new keys appear in the jar default. */
    private void mergeNewConfigDefaults() {
        boolean dirty = false;
        if (!getConfig().contains("safe-zone.min-x")) {
            getConfig().set("safe-zone.min-x", -78.0);
            getConfig().set("safe-zone.max-x", 42.0);
            getConfig().set("safe-zone.min-z", -60.0);
            getConfig().set("safe-zone.max-z", 60.0);
            dirty = true;
        }
        if (!getConfig().contains("force-spawn-on-join")) {
            getConfig().set("force-spawn-on-join", true);
            dirty = true;
        }
        if (!getConfig().contains("npcs.aetherion")) {
            getConfig().set("npcs.aetherion.world", "world");
            getConfig().set("npcs.aetherion.x", 4.5);
            getConfig().set("npcs.aetherion.y", 64.0);
            getConfig().set("npcs.aetherion.z", 3.5);
            getConfig().set("npcs.aetherion.yaw", 180.0);
            getConfig().set("npcs.discord.world", "world");
            getConfig().set("npcs.discord.x", -4.5);
            getConfig().set("npcs.discord.y", 64.0);
            getConfig().set("npcs.discord.z", 3.5);
            getConfig().set("npcs.discord.yaw", 180.0);
            getConfig().set("npcs.shop.world", "world");
            getConfig().set("npcs.shop.x", 0.5);
            getConfig().set("npcs.shop.y", 64.0);
            getConfig().set("npcs.shop.z", 5.5);
            getConfig().set("npcs.shop.yaw", 180.0);
            dirty = true;
        }
        if (!getConfig().contains("discord-invite")) {
            getConfig().set("discord-invite", "");
            dirty = true;
        }
        dirty |= hubDefaults();
        if (!getConfig().contains("npc-visibility-distance")) {
            getConfig().set("npc-visibility-distance", 72);
            dirty = true;
        }
        if (!getConfig().contains("spawn.x", true)) {
            getConfig().set("spawn.x", 0.0);
            getConfig().set("spawn.y", 64.0);
            getConfig().set("spawn.z", 0.0);
            getConfig().set("spawn.yaw", 90.0);
            getConfig().set("spawn.pitch", 0.0);
            dirty = true;
        }
        if (dirty) {
            saveConfig();
        }
    }

    /** Keys of the old lobby with station NPCs; only missing ones are written. */
    private boolean hubDefaults() {
        boolean dirty = false;
        dirty |= place("npcs.modpack", -33.5, 65.0, -2.5, -90.0);
        dirty |= place("npcs.pit", -33.5, 65.0, 3.5, -90.0);
        dirty |= place("welcome-board", -9.5, 66.6, 0.5, 90.0);
        for (String key : new String[]{"modrinth", "curseforge", "shader"}) {
            if (!getConfig().contains("modpack." + key, true)) {
                getConfig().set("modpack." + key, "");
                dirty = true;
            }
        }
        if (!getConfig().contains("modpack.github", true)) {
            getConfig().set("modpack.github", "https://github.com/robb-devo/aetherion-launcher/releases/latest");
            dirty = true;
        }
        return dirty;
    }

    private boolean place(String path, double x, double y, double z, double yaw) {
        if (getConfig().contains(path + ".x", true)) {
            return false;
        }
        getConfig().set(path + ".world", "world");
        getConfig().set(path + ".x", x);
        getConfig().set(path + ".y", y);
        getConfig().set(path + ".z", z);
        getConfig().set(path + ".yaw", yaw);
        getConfig().set(path + ".pitch", 0.0);
        return true;
    }

    @Override
    public void onDisable() {
        if (arrival != null) {
            arrival.shutdown();
        }
        if (way != null) {
            way.stopAll();
        }
        if (compass != null) {
            compass.stopAll();
        }
        if (events != null) {
            events.shutdown();
        }
        if (greeter != null) {
            greeter.remove();
        }
        if (guide != null) {
            guide.stop();
        }
        if (portals != null) {
            portals.saveFun();
            portals.removeFloaters();
        }
        if (gateFx != null) {
            gateFx.remove();
        }
        if (decor != null) {
            decor.removeAll();
        }
        if (parkour != null) {
            parkour.shutdown();
        }
        if (secrets != null) {
            secrets.removeAll();
        }
        if (owl != null) {
            owl.remove();
        }
        if (chest != null) {
            chest.remove();
        }
        if (seats != null) {
            seats.removeAll();
        }
        if (stall != null) {
            stall.removeAll();
        }
        if (ambient != null) {
            ambient.removeAll();
        }
        if (trails != null) {
            trails.shutdown();
        }
        if (data != null) {
            data.saveAll();
        }
        HubFx.shutdown();
        instance = null;
    }

    public static AetherionPit getInstance() {
        return instance;
    }

    public SafeZoneService safeZone() {
        return safeZone;
    }

    public PitDataStore data() {
        return data;
    }

    public PitLevelService levels() {
        return levels;
    }

    public TransferBridge transfer() {
        return transfer;
    }

    public HubNpcService hubNpcs() {
        return hubNpcs;
    }

    public HubGuide guide() {
        return guide;
    }

    public PitXpBarHud xpHud() {
        return xpHud;
    }

    public HubPortals portals() {
        return portals;
    }

    public HubGate gateFx() {
        return gateFx;
    }

    public HubParkour parkour() {
        return parkour;
    }

    public HubSecrets secrets() {
        return secrets;
    }

    public HubOwl owl() {
        return owl;
    }

    public HubChest chest() {
        return chest;
    }

    public HubTrails trails() {
        return trails;
    }

    public HubStall stall() {
        return stall;
    }

    public HubAmbient ambient() {
        return ambient;
    }

    private void language(Player player, String arg) {
        if (!de.aetherion.core.network.NetworkLang.available()) {
            player.sendMessage("§7The language can only be changed on the game servers right now.");
            return;
        }
        String code = arg == null ? null : switch (arg.toLowerCase(java.util.Locale.ROOT)) {
            case "de", "deutsch", "german" -> "de";
            case "en", "english", "englisch" -> "en";
            default -> null;
        };
        if (code == null) {
            if (arrival != null) {
                arrival.openPicker(player);
            } else {
                de.aetherion.core.network.LanguagePicker.open(player);
            }
            return;
        }
        de.aetherion.core.network.NetworkLang.set(player.getUniqueId(), code);
        player.playSound(player.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.55f, 1.4f);
        player.sendMessage("de".equals(code) ? "§6✦ §eSprache: §fDeutsch §8· §7gilt im ganzen Netzwerk"
                : "§6✦ §eLanguage: §fEnglish §8· §7for the whole network");
        de.aetherion.core.api.AetherServices.notifyLangChanged(player);
    }

    public HubEvents events() {
        return events;
    }

    public HubSeats seats() {
        return seats;
    }

    public de.aetherion.pit.hub.HubGreeter greeter() {
        return greeter;
    }

    /** The arrows that lead somebody new to the moon gate. */
    public de.aetherion.pit.hub.HubWay way() {
        return way;
    }

    /** Pack, language, welcome: in that order. */
    public de.aetherion.pit.hub.HubArrival arrival() {
        return arrival;
    }
}
