package de.aetherion.mining.isle;

import de.aetherion.core.npc.FancyBody;
import de.aetherion.core.npc.FancyNpcFacade;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Spawns and runs the Mining Eldervale cast. Placements live in {@code mine-cast.yml}. Every NPC is a
 * person-shaped FancyNpcs body ({@link FancyBody}, {@code ae_mine_<role>}) in its own painted skin; no
 * villagers (without FancyNpcs nobody is placed). Bodies are packet NPCs placed again on every start;
 * the nameplates are NOT persistent and come back whenever their chunk loads, so restarts and reloads
 * never stack duplicates. Right-click opens the NPC's board. Walk past one and you get a line. On first
 * start, every role with a preset is placed automatically, so a fresh server has a cast.
 */
public final class MineCast implements Listener {

    /** FancyNpcs name prefix of the cast's bodies: {@code ae_mine_<role id>}. */
    private static final String BODY_PREFIX = "ae_mine_";
    private static final int TURN_RANGE = 7;
    private static final double BARK_RANGE = 4.5d;
    private static final long BARK_COOLDOWN_MS = 5L * 60_000L;

    /** A standing NPC: its FancyNpcs body, the nameplate over it (null while its chunk is unloaded), Quests badge or not. */
    private record Spawned(String body, UUID hologram, boolean badge) {
    }

    private final MineIsle isle;
    private final NamespacedKey npcKey;
    private final NamespacedKey anchorKey;
    private final File file;
    private final Map<MineRole, Location> placed = new EnumMap<>(MineRole.class);
    /** Saved spots whose world wasn't loaded yet: kept (and re-saved) until it is. */
    private final Map<MineRole, ConfigurationSection> pending = new EnumMap<>(MineRole.class);
    private final Map<MineRole, Spawned> live = new EnumMap<>(MineRole.class);
    private final Map<String, Long> barked = new ConcurrentHashMap<>();
    private final Map<UUID, Long> clickCool = new ConcurrentHashMap<>();
    private boolean seeded;
    /** Brann already moved up to the one forge (see {@link #moveBrannUp()}). */
    private boolean forgeUp;
    /** Old Wick already took Maren's spot at the landing (see {@link #moveWickToLanding()}). */
    private boolean wickLanding;
    private boolean routed;
    private boolean warnedNoFancy;
    private BukkitTask task;
    private final TalkDesk wickDesk;
    /** Every NPC of the cast talks in the bubble (Robb 2026-12-04: no chat dialog anywhere, no straight-to-menu). */
    private final Map<MineRole, TalkDesk> desks = new EnumMap<>(MineRole.class);
    private final CastIdle idle;

    MineCast(MineIsle isle) {
        this.isle = isle;
        this.npcKey = new NamespacedKey(isle.plugin(), "mine_npc");
        this.anchorKey = new NamespacedKey(isle.plugin(), "mine_npc_anchor");
        this.file = new File(isle.plugin().getDataFolder(), "mine-cast.yml");
        this.wickDesk = wickDesk();
        desks.put(MineRole.LAMPWARDEN, wickDesk);
        for (MineRole role : MineRole.values()) {
            if (role != MineRole.LAMPWARDEN) {
                desks.put(role, desk(role));
            }
        }
        this.idle = new CastIdle(isle);
        load();
    }

    /**
     * Old Wick by the landing lamp: the isle's front desk in the talk bubble — where to dig, how deep it
     * goes, who's who, what bites; his map board stays one chip away. First visit belongs to {@link MineLesson}.
     */
    private TalkDesk wickDesk() {
        MineRole wick = MineRole.LAMPWARDEN;
        return new TalkDesk(isle.plugin(), "mine_isle_lampwarden", wick.display(), wick.color(), "isle_hand",
                () -> liveLocation(wick), () -> liveHologram(wick),
                player -> MineLesson.t(player, "Lamp's lit, {player}. Ask — or go make the rock sing.",
                        "Die Lampe brennt, {player}. Frag ruhig — oder bring den Fels zum Singen."),
                List.of(
                        TalkDesk.Topic.of("Where do I dig?", net.kyori.adventure.text.format.NamedTextColor.GOLD,
                                "Where should I dig?",
                                "Any rock feeds the rhythm, ore feeds it double. Seven quarries — the Terraces east keep an ore depot.",
                                "Check your pick's ⛏ before you swing at a vein. Too soft and the rock just laughs.")
                                .de("Wo grab ich?", "Wo soll ich graben?",
                                        "Jeder Fels füttert den Rhythmus, Erz doppelt. Sieben Steinbrüche, im Osten ein Erzlager.",
                                        "Schau vorher aufs ⛏ deiner Spitzhacke. Ist sie zu weich, lacht der Fels nur."),
                        TalkDesk.Topic.of("How deep?", net.kyori.adventure.text.format.NamedTextColor.YELLOW,
                                "How deep does it go?",
                                "Galleries, Deep Works, then the Undercroft. Deeper rock, more Fortune.",
                                "First time in a band you get a card and some EXP. Mind the heat in the Emberseam.")
                                .de("Wie tief?", "Wie tief geht's runter?",
                                        "Galleries, Deep Works, dann die Undercroft. Tieferer Fels, mehr Fortune.",
                                        "Beim ersten Mal in einer Schicht gibt's eine Karte und EXP. Vorsicht, Hitze im Emberseam."),
                        TalkDesk.Topic.of("Who's who?", net.kyori.adventure.text.format.NamedTextColor.AQUA,
                                "Who runs this rock?",
                                "§6Otto§f hands out contracts. §6Nan§f at the Hearth feeds you — in ore.",
                                "§dIlse§f buys specimens up at the Assay Office. §6Brann§f runs the forge up here: tools, marks, wares.")
                                .de("Wer ist wer?", "Wer hat hier das Sagen?",
                                        "§6Otto§f verteilt Aufträge. §6Nan§f am Herd füttert dich — mit Erz.",
                                        "§dIlse§f kauft Fundstücke oben im Assay Office. §6Brann§f führt die Schmiede hier oben: Werkzeuge, Marken, Waren."),
                        TalkDesk.Topic.of("Anything bite?", net.kyori.adventure.text.format.NamedTextColor.RED,
                                "What should I watch for?",
                                "Strain the rock and it caves in. You'll hear it first — move.",
                                "Stonejaws guard the rich seams. Sixteen good hits and they pay.")
                                .de("Beißt hier was?", "Worauf muss ich achten?",
                                        "Überlastest du den Fels, stürzt er ein. Du hörst es vorher — dann weg da.",
                                        "Stonejaws bewachen die reichen Adern. Sechzehn gute Treffer, dann zahlen sie.")
                ),
                "Map…", player -> isle.menus().open(player, MineRole.LAMPWARDEN),
                "Mind your lamp.")
                .german("Karte…", "Pass auf deine Lampe auf.");
    }

    private static TalkDesk.Topic topic(String label, net.kyori.adventure.text.format.NamedTextColor color, String echo,
                                        String labelDe, String echoDe, List<String> en, List<String> de) {
        return TalkDesk.Topic.of(label, color, echo, en.toArray(String[]::new))
                .de(labelDe, echoDe, de.toArray(String[]::new));
    }

    /** The rest of the cast: an opener, two questions, their board one chip away, goodbye. */
    private TalkDesk desk(MineRole role) {
        var gold = net.kyori.adventure.text.format.NamedTextColor.GOLD;
        var yellow = net.kyori.adventure.text.format.NamedTextColor.YELLOW;
        String en;
        String de;
        List<TalkDesk.Topic> topics;
        String board;
        String boardDe;
        String bye;
        String byeDe;
        switch (role) {
            case CLERK -> {
                en = "I pay coins for ore, {player}. Three orders hang on my board: mine what they ask for, bring it here, get paid.";
                de = "Ich zahl Münzen für Erz, {player}. An meinem Brett hängen drei Aufträge: abbauen, herbringen, Geld kassieren.";
                topics = List.of(
                        topic("Where do I mine?", gold, "Where do I find the ore?", "Wo bau ich ab?", "Wo find ich das Erz?",
                                List.of("Down in the Terraces, the open pit below the rim. Coal, copper and iron are in its walls.",
                                        "Your orders stand under your compass. When one is done, it says so and points back to me."),
                                List.of("Unten in den Terraces, der offenen Grube unterm Rand. Kohle, Kupfer und Eisen sind in den Wänden.",
                                        "Deine Aufträge stehen unter deinem Kompass. Ist einer fertig, steht es da und der Pfeil führt zu mir.")),
                        topic("What pays best?", yellow, "What pays best?", "Was zahlt am besten?", "Was zahlt am besten?",
                                List.of("Compressed ore, far above trader price. Press 128 into one in the Recipe Book, or hold a Pocket Press in your off hand and it presses while you dig.",
                                        "Deep shifts pay better. Deep shifts also have fewer ceilings."),
                                List.of("Komprimiertes Erz, weit über Händlerpreis. 128 werden im Rezeptbuch zu einem, oder eine Pocket Press in der Nebenhand presst beim Graben.",
                                        "Tiefe Schichten zahlen besser. Tiefe Schichten haben auch weniger Decke.")));
                board = "Show me the orders";
                boardDe = "Zeig mir die Aufträge";
                bye = "Sign here. Next!";
                byeDe = "Hier unterschreiben. Der Nächste!";
            }
            case FORGEMASTER -> {
                en = "Ore's just rock that hasn't met me yet. What'll it be, {player}?";
                de = "Erz ist nur Fels, der mich noch nicht kennt. Was darf's sein, {player}?";
                topics = List.of(
                        topic("Blueprint tools?", gold, "Can you raise my blueprint tool?", "Bauplan-Werkzeuge?", "Kannst du mein Bauplan-Werkzeug verbessern?",
                                List.of("Bring the tool and the matching Upgrade Stone. I raise it a tier, I to IV. Boosters stay on it.",
                                        "Stones are on my Wares page: compressed ore and coins, higher up a good specimen."),
                                List.of("Bring das Werkzeug und den passenden Upgrade Stone. Ich heb es eine Stufe, I bis IV. Booster bleiben drauf.",
                                        "Steine gibt's auf meiner Waren-Seite: komprimiertes Erz und Münzen, weiter oben ein gutes Fundstück.")),
                        topic("Forge Marks?", yellow, "What's a Forge Mark?", "Schmiedemarken?", "Was ist eine Schmiedemarke?",
                                List.of("A Mark is hammered into you, not the steel. It stays with you for every pick you swing.",
                                        "The top ones want Compressed Diamond. Diamonds only grow down in the Lullveins: Kalle's shaft on Lantern Row."),
                                List.of("Eine Marke schlag ich in dich, nicht in den Stahl. Sie bleibt bei dir, egal welche Hacke du schwingst.",
                                        "Die obersten wollen Komprimierten Diamant. Diamanten wachsen nur unten in den Lullveins: Kalles Schacht am Lantern Row.")));
                board = "Forge…";
                boardDe = "Schmiede…";
                bye = "Temper the head, trust the swing.";
                byeDe = "Härte den Kopf, vertrau dem Schwung.";
            }
            case COOK -> {
                en = "Eat before you go down, {player}. Nobody mines well hungry.";
                de = "Iss, bevor du runtergehst, {player}. Hungrig gräbt keiner gut.";
                topics = List.of(
                        topic("What do you cook?", gold, "What do you cook?", "Was kochst du?", "Was kochst du?",
                                List.of("Rations that only work on the rock: a pasty for the long haul, coffee for the rhythm, broth for bragging.",
                                        "One at a time, love. Your stomach's not a sack."),
                                List.of("Rationen, die nur am Fels wirken: Pastete für lange Schichten, Kaffee für den Takt, Brühe zum Angeben.",
                                        "Eine nach der anderen, Liebes. Dein Magen ist kein Sack.")),
                        topic("How do I pay?", yellow, "How do I pay?", "Wie bezahl ich?", "Wie bezahl ich?",
                                List.of("In ore. Coins taste of pockets."),
                                List.of("Mit Erz. Münzen schmecken nach Hosentasche.")));
                board = "Kitchen…";
                boardDe = "Küche…";
                bye = "Mind you eat, love.";
                byeDe = "Und denk ans Essen, Liebes.";
            }
            case ASSAYER -> {
                en = "Carats don't lie, {player}. Put it on the scale.";
                de = "Karat lügen nicht, {player}. Leg's auf die Waage.";
                topics = List.of(
                        topic("Specimens?", gold, "What are specimens?", "Fundstücke?", "Was sind Fundstücke?",
                                List.of("When your Strike Rhythm ends, the rock sometimes grows a geode. Crack it: that's a specimen, Rough to Perfect.",
                                        "Every new one fills a slot in your Specimen Cabinet. A full row makes the whole seam pay you respect."),
                                List.of("Wenn dein Schlagrhythmus endet, wächst manchmal eine Geode aus dem Fels. Knack sie: das ist ein Fundstück, Rough bis Perfect.",
                                        "Jedes neue füllt einen Platz in deinem Fundstück-Kabinett. Eine volle Reihe bringt der ganzen Ader Respekt bei.")),
                        topic("Should I sell?", yellow, "Should I sell mine?", "Soll ich verkaufen?", "Soll ich meine verkaufen?",
                                List.of("Rough ones, gladly. Keep your Flawless and Perfect: Brann's stones and marks ask for them.",
                                        "And at Mining twenty the Assayer on Ore Ridge wants one Crystal Find. Keep that one too."),
                                List.of("Rough-Stücke, gern. Flawless und Perfect behältst du: Branns Steine und Marken wollen die.",
                                        "Und bei Mining 20 will der Assayer auf dem Ore Ridge einen Kristallfund. Den behältst du auch.")));
                board = "Cabinet…";
                boardDe = "Kabinett…";
                bye = "Mind the carats.";
                byeDe = "Achte auf die Karat.";
            }
            default -> { // HERMIT
                en = "You made it down, {player}. Most turn back at the Fangs.";
                de = "Du hast es runter geschafft, {player}. Die meisten drehen an den Fangs um.";
                topics = List.of(
                        topic("What's down here?", gold, "What's down here?", "Was gibt's hier unten?", "Was gibt's hier unten?",
                                List.of("The Undercroft. Lit by nothing, pays best. Heartstones only grow this deep.",
                                        "Stonejaws wake after deep seam bursts. Bring me a jaw and I pay."),
                                List.of("Die Undercroft. Kein Licht, beste Bezahlung. Heartstones wachsen nur so tief.",
                                        "Stonejaws wachen nach tiefen Aderstößen auf. Bring mir einen Kiefer, ich zahl.")),
                        topic("What do you trade?", yellow, "What do you trade?", "Was handelst du?", "Was handelst du?",
                                List.of("Flares and canaries, fair price, paid in ore. Nobody down here takes coins seriously."),
                                List.of("Leuchtfeuer und Kanarienvögel, fairer Preis, bezahlt in Erz. Hier unten nimmt keiner Münzen ernst.")));
                board = "Last Lamp…";
                boardDe = "Letzte Lampe…";
                bye = "Keep a light on.";
                byeDe = "Lass ein Licht an.";
            }
        }
        String opener = en;
        String openerDe = de;
        TalkDesk desk = new TalkDesk(isle.plugin(), "mine_isle_" + role.id(), role.display(), role.color(), "isle_hand",
                () -> liveLocation(role), () -> liveHologram(role),
                player -> MineLesson.t(player, opener, openerDe), topics,
                board, player -> isle.menus().open(player, role), bye)
                .german(boardDe, byeDe);
        return role == MineRole.CLERK ? desk.boardFirst() : desk;
    }

    /** Where the NPC actually stands right now (its FancyNpcs body), else its placed spot. */
    private Location liveLocation(MineRole role) {
        Spawned spawned = live.get(role);
        Location body = spawned == null ? null : FancyBody.location(spawned.body());
        return body != null ? body : location(role);
    }

    private Entity liveHologram(MineRole role) {
        Spawned spawned = live.get(role);
        return spawned == null || spawned.hologram() == null ? null : Bukkit.getEntity(spawned.hologram());
    }

    /** Lesson click pre-check on Wick's bubble (see {@link TalkDesk#busy}). */
    boolean teacherBusy(Player player) {
        return wickDesk.busy(player);
    }

    /** A scripted lesson beat in Wick's bubble. False when it can't open (classic chat, too far). */
    boolean teacherScript(Player player, List<String> lines, List<de.aetherion.core.api.TalkAccess.Reply> replies) {
        return wickDesk.script(player, lines, replies);
    }

    void start() {
        purgeStrays();
        for (MineRole role : List.copyOf(pending.keySet())) {
            Location at = MineWorld.location(pending.get(role));
            if (at != null) {
                placed.put(role, at);
                pending.remove(role);
            }
        }
        if (!seeded && isle.plugin().getConfig().getBoolean("mine-cast.auto-place", true)) {
            for (MineRole role : MineRole.values()) {
                if (!placed.containsKey(role) && preset(role) != null) {
                    placed.put(role, preset(role));
                }
            }
            seeded = true;
            save();
        }
        moveBrannUp();
        moveWickToLanding();
        if (!wickLanding) {
            Bukkit.getScheduler().runTaskLater(isle.plugin(), this::moveWickToLanding, 200L);
        }
        if (!forgeUp) {
            // Quests may write the Forgehand's spot a moment after us
            Bukkit.getScheduler().runTaskLater(isle.plugin(), this::moveBrannUp, 200L);
        }
        ensureAll();
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 40L, 10L);
    }

    /**
     * One forge on the isle (Robb 2026-12-03): Brann leaves the pit floor and works at the anvil up top, on the spot
     * where the Forgehand stood. Once per server. The spot comes from Quests: its hand-over file, or the Forgehand's
     * row while it is still there. A server that never had a Forgehand keeps Brann where he is.
     */
    private void moveBrannUp() {
        if (forgeUp) {
            return;
        }
        Location site = forgehandSpot();
        if (site == null || site.getWorld() == null) {
            return;
        }
        forgeUp = true;
        isle.plugin().getLogger().info("One forge: Brann moves up to the anvil at "
                + site.getBlockX() + " " + site.getBlockY() + " " + site.getBlockZ() + ".");
        place(MineRole.FORGEMASTER, site);
    }

    /**
     * One front desk at the landing (Robb 2026-12-04): Maren (Quests {@code eldervale_welcome}) said the same as Old
     * Wick a few steps away, and Wick stood behind a pillar next to the jump pad that cut his bubble. Wick takes
     * Maren's spot once per server; Quests then lets Maren go (it waits for {@code wick-landing: true} here).
     */
    private void moveWickToLanding() {
        if (wickLanding) {
            return;
        }
        String guide = isle.plugin().getConfig().getString("mine-guide.maren");
        if (guide != null && !guide.isBlank()) {
            // Maren is back as the isle's guide on her own spot: Wick keeps his place by the landing
            return;
        }
        Location site = spot(new File(new File(Bukkit.getPluginsFolder(), "AetherionQuests"), "npcs.yml"), "npcs.eldervale_welcome");
        if (site == null || site.getWorld() == null) {
            return;
        }
        wickLanding = true;
        isle.plugin().getLogger().info("One front desk: Old Wick moves to Maren's spot at the landing, "
                + site.getBlockX() + " " + site.getBlockY() + " " + site.getBlockZ() + ".");
        place(MineRole.LAMPWARDEN, site);
    }

    private static Location forgehandSpot() {
        File quests = new File(Bukkit.getPluginsFolder(), "AetherionQuests");
        Location handed = spot(new File(quests, "forge-site.yml"), "site");
        return handed != null ? handed : spot(new File(quests, "npcs.yml"), "npcs.eldervale_upgrade");
    }

    private static Location spot(File file, String path) {
        try {
            if (!file.isFile()) {
                return null;
            }
            YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
            if (!config.contains(path + ".x")) {
                return null;
            }
            org.bukkit.World world = Bukkit.getWorld(config.getString(path + ".world", "world"));
            if (world == null) {
                return null;
            }
            return new Location(world, config.getDouble(path + ".x"), config.getDouble(path + ".y"), config.getDouble(path + ".z"),
                    (float) config.getDouble(path + ".yaw", 0.0d), 0.0f);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (TalkDesk desk : desks.values()) {
            desk.shutdown();
        }
        for (MineRole role : MineRole.values()) {
            despawn(role);
        }
    }

    // ------------------------------------------------------------------ placement

    public boolean isPlaced(MineRole role) {
        return placed.containsKey(role);
    }

    public int placedCount() {
        return placed.size();
    }

    public Location location(MineRole role) {
        Location at = placed.get(role);
        return at == null ? null : at.clone();
    }

    /** Configured preset spot for {@code role} (config {@code mine-cast.presets.<role>}: "x y z yaw"). */
    public Location preset(MineRole role) {
        String raw = isle.plugin().getConfig().getString("mine-cast.presets." + role.id());
        return raw == null ? null : MineWorld.point(isle.plugin(), raw);
    }

    /** Placed spot, else preset: where the compass points for this NPC. */
    public Location whereabouts(MineRole role) {
        Location at = location(role);
        return at != null ? at : preset(role);
    }

    public String place(MineRole role, Location at) {
        if (at == null || at.getWorld() == null) {
            return "§cNo location for " + role.display() + ".";
        }
        pending.remove(role);
        despawn(role);
        placed.put(role, at.clone());
        save();
        ensure(role);
        return "§a" + role.display() + " §7placed at §f" + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + "§7.";
    }

    public String placePreset(MineRole role) {
        Location preset = preset(role);
        if (preset == null) {
            return "§cNo preset for " + role.display() + " (mine-cast.presets." + role.id() + ").";
        }
        return place(role, preset);
    }

    public String placeAllPresets() {
        int count = 0;
        for (MineRole role : MineRole.values()) {
            if (preset(role) != null) {
                placePreset(role);
                count++;
            }
        }
        return "§aPlaced §f" + count + "§a Mining Isle NPCs on their presets.";
    }

    public String remove(MineRole role) {
        pending.remove(role);
        despawn(role);
        boolean had = placed.remove(role) != null;
        save();
        return had ? "§e" + role.display() + " §7removed." : "§7" + role.display() + " was not placed.";
    }

    public String removeAll() {
        for (MineRole role : MineRole.values()) {
            despawn(role);
        }
        int count = placed.size();
        placed.clear();
        pending.clear();
        save();
        return "§eRemoved §f" + count + "§e Mining Isle NPCs.";
    }

    // ------------------------------------------------------------------ anchors

    public ItemStack anchor(MineRole role) {
        ItemStack item = new ItemStack(role.icon());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(role.color() + role.display() + " §8(" + role.title() + ")");
            meta.setLore(List.of(
                    "§7DEV · Mining Isle NPC anchor.",
                    "§7" + role.role(),
                    "",
                    "§eRight-click a block §7to place here.",
                    "§eSneak + right-click §7removes them.",
                    "§8Presets: DEV → Mining Island → NPC Cast"
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(anchorKey, PersistentDataType.STRING, role.id());
            item.setItemMeta(meta);
        }
        return item;
    }

    private MineRole anchorRole(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return MineRole.byId(item.getItemMeta().getPersistentDataContainer().get(anchorKey, PersistentDataType.STRING));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnchor(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        MineRole role = anchorRole(player.getInventory().getItemInMainHand());
        if (role == null || event.getClickedBlock() == null) {
            return;
        }
        event.setCancelled(true);
        if (!player.hasPermission("aetherion.dev") && !player.isOp()) {
            return;
        }
        if (player.isSneaking()) {
            player.sendMessage(remove(role));
            return;
        }
        Block clicked = event.getClickedBlock();
        Location at = clicked.getRelative(BlockFace.UP).getLocation().add(0.5, 0.0, 0.5);
        at.setYaw(player.getLocation().getYaw() + 180.0f);
        player.sendMessage(place(role, at));
        player.playSound(at, Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.7f, 1.1f);
    }

    // ------------------------------------------------------------------ bodies

    private static String bodyName(MineRole role) {
        return BODY_PREFIX + role.id();
    }

    private static MineRole roleOfBody(String name) {
        if (name == null || !name.startsWith(BODY_PREFIX)) {
            return null;
        }
        return MineRole.byId(name.substring(BODY_PREFIX.length()));
    }

    private void ensureAll() {
        for (MineRole role : placed.keySet()) {
            ensure(role);
        }
    }

    private boolean alive(MineRole role) {
        Spawned spawned = live.get(role);
        if (spawned == null) {
            return false;
        }
        if (FancyBody.exists(spawned.body())) {
            return true;
        }
        // FancyBody queues the body while FancyNpcs is still loading its NPCs: that counts as standing
        try {
            Object manager = FancyNpcFacade.manager();
            return manager == null || !FancyNpcFacade.isManagerLoaded(manager);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Puts the NPC's body up wherever its spot is known (a packet NPC needs no loaded chunk) and its nameplate
     * once the chunk is loaded.
     */
    private void ensure(MineRole role) {
        Location at = placed.get(role);
        if (at == null || at.getWorld() == null) {
            return;
        }
        if (!FancyBody.available()) {
            // no villager stand-ins: without FancyNpcs the cast is simply not placed
            // (start() runs before FancyNpcs may have enabled: warn from the tick on)
            if (!warnedNoFancy && task != null) {
                warnedNoFancy = true;
                isle.plugin().getLogger().warning("FancyNpcs missing: the Mining Isle cast is not placed (no villager stand-ins).");
            }
            return;
        }
        routeClicks();
        if (!alive(role)) {
            despawn(role);
            String name = bodyName(role);
            FancyBody.Spec spec = new FancyBody.Spec(isle.plugin(), name, at)
                    .skin(role.castId(), role.slim())
                    .hand(new ItemStack(role.icon()))
                    .turnToPlayer(true, TURN_RANGE)
                    .visibility(48);
            if (!FancyBody.spawn(spec)) {
                return;
            }
            // Quests draws the badge every NPC wears (capsule, icon, name) right over the head: the hologram stays empty.
            boolean badge = QuestBadge.claim("mine_isle_" + role.id(), role.display(), role.color(), role.icon(),
                    () -> liveLocation(role));
            live.put(role, new Spawned(name, null, badge));
        }
        plate(role, at);
    }

    /** The nameplate over the body; non-persistent, so it comes back on chunk load. */
    private void plate(MineRole role, Location at) {
        Spawned spawned = live.get(role);
        if (spawned == null || liveHologram(role) instanceof TextDisplay standing && standing.isValid()) {
            return;
        }
        if (!at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return;
        }
        TextDisplay hologram = at.getWorld().spawn(at.clone().add(0, 2.35, 0), TextDisplay.class, text -> {
            text.text(MineText.legacy(role.color() + "§l" + role.display() + "\n§7" + role.title()
                    + "\n§e▸ §7" + role.role()));
            text.setBillboard(Display.Billboard.CENTER);
            text.setAlignment(TextDisplay.TextAlignment.CENTER);
            text.setShadowed(true);
            text.setSeeThrough(false);
            text.setDefaultBackground(false);
            text.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            text.setViewRange(0.35f);
            text.setPersistent(false);
            text.getPersistentDataContainer().set(npcKey, PersistentDataType.STRING, role.id());
        });
        if (spawned.badge()) {
            hologram.text(Component.empty());
        }
        live.put(role, new Spawned(spawned.body(), hologram.getUniqueId(), spawned.badge()));
    }

    private void despawn(MineRole role) {
        Spawned spawned = live.remove(role);
        if (spawned == null) {
            return;
        }
        QuestBadge.release("mine_isle_" + role.id());
        if (spawned.hologram() != null) {
            Entity hologram = Bukkit.getEntity(spawned.hologram());
            if (hologram != null) {
                hologram.remove();
            }
        }
        FancyBody.remove(spawned.body());
    }

    /** Leftover tagged entities (nameplates; villager bodies of older builds) and leftover FancyNpcs bodies. */
    private void purgeStrays() {
        FancyBody.removeAll(BODY_PREFIX);
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getPersistentDataContainer().has(npcKey, PersistentDataType.STRING)) {
                    entity.remove();
                }
            }
        }
        live.clear();
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        for (Map.Entry<MineRole, Location> entry : placed.entrySet()) {
            Location at = entry.getValue();
            if (at.getWorld() != null && at.getWorld().equals(chunk.getWorld())
                    && (at.getBlockX() >> 4) == chunk.getX() && (at.getBlockZ() >> 4) == chunk.getZ()) {
                MineRole role = entry.getKey();
                Bukkit.getScheduler().runTask(isle.plugin(), () -> ensure(role));
            }
        }
    }

    /** Clicks on the cast's bodies come here (once FancyNpcs is up; it may enable after Mining). */
    private void routeClicks() {
        if (routed || !FancyBody.available()) {
            return;
        }
        FancyBody.onClick(isle.plugin(), BODY_PREFIX, (player, name, left) -> {
            // right-click talks, as before; a punch (swinging a pick next to them) does nothing
            if (!left) {
                handleClick(player, roleOfBody(name));
            }
        });
        routed = true;
    }

    private void handleClick(Player player, MineRole role) {
        if (player == null || role == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long cool = clickCool.get(player.getUniqueId());
        if (cool != null && cool > now) {
            return;
        }
        clickCool.put(player.getUniqueId(), now + 400L);
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.NEUTRAL, 0.7f, 1.1f);
        // First visit: Old Wick runs the isle lesson; the rest of the crew send you back to him.
        if (role == MineRole.LAMPWARDEN && isle.lesson().onTeacher(player)) {
            return;
        }
        if (role != MineRole.LAMPWARDEN && isle.lesson().deferring(player)) {
            say(player, role, MineLesson.t(player,
                    "Old Wick's lesson first. The card under your compass shows the way. Then come see me.",
                    "Erst Old Wicks Lektion. Die Karte unter deinem Kompass zeigt den Weg. Dann komm zu mir."));
            return;
        }
        isle.compass().met(player, role);
        isle.lesson().onMet(player, role);
        // Everyone talks first (bubble + chips); the board sits one chip away. Classic chat players get the board.
        TalkDesk desk = desks.get(role);
        if (desk != null && desk.click(player)) {
            return;
        }
        isle.menus().open(player, role);
    }

    void forget(UUID id) {
        clickCool.remove(id);
        String prefix = id + ":";
        barked.keySet().removeIf(key -> key.startsWith(prefix));
    }

    /** Calls the player over: a bubble over this NPC's head, for this player only (no chat). */
    void call(Player player, MineRole role, String line) {
        TalkDesk desk = desks.get(role);
        if (desk != null && player != null) {
            barked.put(player.getUniqueId() + ":" + role.id(), System.currentTimeMillis());
            desk.bark(player, line);
        }
    }

    /** A line from this NPC: in their bubble when the player stands near, else one chat line. */
    public void say(Player player, MineRole role, String line) {
        if (player == null) {
            return;
        }
        TalkDesk desk = desks.get(role);
        Location at = liveLocation(role);
        boolean near = at != null && at.getWorld() != null && at.getWorld().equals(player.getWorld())
                && at.distanceSquared(player.getLocation()) < 8.0d * 8.0d;
        if (near && desk != null && desk.sayLine(player, line)) {
            return;
        }
        far(player, role, line);
    }

    /** A line the bubble could not carry: over the hotbar for bubble players (Robb: no chat), chat for classic chat. */
    void far(Player player, MineRole role, String line) {
        String text = role.color() + role.shortName() + " §8» §f" + line.replace("{player}", player.getName());
        de.aetherion.core.api.TalkAccess talk = de.aetherion.core.api.AetherServices.talk();
        boolean bubbles;
        try {
            bubbles = talk != null && talk.bubbles(player);
        } catch (LinkageError | RuntimeException ex) {
            bubbles = false;
        }
        if (bubbles) {
            de.aetherion.core.api.ActionBarLane.show(player, text, 100);
        } else {
            player.sendMessage(text);
        }
    }

    /** Little flourish at an NPC (forge sparks, hearth smoke) for menu moments. */
    void flourish(MineRole role, Particle particle, int count) {
        Location at = location(role);
        if (at == null || at.getWorld() == null) {
            return;
        }
        de.aetherion.core.api.Vfx.puff(at.clone().add(0, 1.2, 0), particle, count, Math.max(0.3, 0.3), null);
    }

    private void tick() {
        for (TalkDesk desk : desks.values()) {
            desk.tick();
        }
        if (Bukkit.getCurrentTick() % 100 < 10) {
            ensureAll();
        }
        // FancyNpcs turns the bodies to nearby players itself; here they only bark.
        Map<MineRole, Location> standing = new EnumMap<>(MineRole.class);
        for (MineRole role : live.keySet()) {
            Location at = liveLocation(role);
            if (at != null && at.getWorld() != null) {
                standing.put(role, at);
            }
        }
        if (standing.isEmpty()) {
            return;
        }
        idle.tick(standing);
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!MineWorld.onIsle(isle.plugin(), player)) {
                continue;
            }
            for (Map.Entry<MineRole, Location> entry : standing.entrySet()) {
                Location at = entry.getValue();
                if (!at.getWorld().equals(player.getWorld())) {
                    continue;
                }
                double distance = at.distance(player.getLocation());
                if (distance <= BARK_RANGE) {
                    String key = player.getUniqueId() + ":" + entry.getKey().id();
                    Long last = barked.get(key);
                    if (last == null || now - last > BARK_COOLDOWN_MS) {
                        barked.put(key, now);
                        List<String> barks = entry.getKey().barks();
                        TalkDesk desk = desks.get(entry.getKey());
                        // a bubble over their head, never chat (Robb 2026-12-04: "warum hat Brann Chat-Dialog")
                        if (desk != null && !isle.lesson().deferring(player)) {
                            desk.bark(player, barks.get(ThreadLocalRandom.current().nextInt(barks.size())));
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ persistence

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        seeded = config.getBoolean("seeded", false);
        forgeUp = config.getBoolean("forge-up", false);
        wickLanding = config.getBoolean("wick-landing", false);
        ConfigurationSection roles = config.getConfigurationSection("roles");
        if (roles == null) {
            return;
        }
        for (String key : roles.getKeys(false)) {
            MineRole role = MineRole.byId(key);
            ConfigurationSection section = roles.getConfigurationSection(key);
            if (role == null || section == null) {
                continue;
            }
            Location at = MineWorld.location(section);
            if (at != null) {
                placed.put(role, at);
            } else {
                pending.put(role, section);
            }
        }
    }

    private void save() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("seeded", seeded);
        config.set("forge-up", forgeUp);
        config.set("wick-landing", wickLanding);
        pending.forEach((role, section) -> {
            if (!placed.containsKey(role)) {
                config.createSection("roles." + role.id(), section.getValues(false));
            }
        });
        placed.forEach((role, at) -> {
            String path = "roles." + role.id();
            config.set(path + ".world", at.getWorld() == null ? "world" : at.getWorld().getName());
            config.set(path + ".x", at.getX());
            config.set(path + ".y", at.getY());
            config.set(path + ".z", at.getZ());
            config.set(path + ".yaw", at.getYaw());
        });
        try {
            if (!isle.plugin().getDataFolder().exists()) {
                isle.plugin().getDataFolder().mkdirs();
            }
            de.aetherion.core.persist.AtomicYaml.save(config, file);
        } catch (IOException exception) {
            isle.plugin().getLogger().warning("Could not save mine-cast.yml: " + exception.getMessage());
        }
    }
}
