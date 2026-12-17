package de.aetherion.dungeons.run.loot;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.DeepAccess;
import de.aetherion.core.api.Stash;
import de.aetherion.core.exile.Say;
import de.aetherion.dungeons.config.Sounds;
import de.aetherion.dungeons.config.Tune;
import de.aetherion.dungeons.run.world.Props;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.ui.Notes;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * Caskets and Reliquaries: a body and a lid as props that rise out of the floor; opened, the lid lifts and tilts
 * and every find rises out of it for its owner alone, goes to the bag (or the counter) and is named on the Feed.
 * Never a vanilla chest, never chat.
 *
 * <p>Every casket has one owner and only its owner sees it (Robb and Nicki's run, 2026-12-17: "jeder sieht eine
 * Chest und die Chest ist einzeln ... kriegt seinen eigenen Loot raus. Punkt."). A room's casket stands once per
 * member of the run in the same spot; each sees their own, opens it for themselves and gets their own finds. Until
 * then the first to open a room's casket paid everyone, wherever they stood, and a shade got nothing.
 */
public final class Caskets {

    /** One casket standing in a run, seen and opened by its owner alone. */
    public final class Casket {
        final LootTables.Kind kind;
        final Location at;
        final float yaw;
        final float scale;
        final UUID owner;
        final Function<Player, List<LootTables.Draw>> draws;
        final ItemDisplay body;
        final ItemDisplay lid;
        final Interaction click;
        final Set<UUID> paid = new HashSet<>();
        /** Who sees the body's glowing twin instead of the body (Chest Sight). */
        final Set<UUID> lit = new HashSet<>();
        ItemDisplay glow;
        boolean risen;
        boolean open;

        Casket(LootTables.Kind kind, Location at, float yaw, UUID owner, Function<Player, List<LootTables.Draw>> draws) {
            this.kind = kind;
            this.at = at;
            this.yaw = yaw;
            this.owner = owner;
            this.draws = draws;
            String path = "casket.kinds." + kind.key();
            this.scale = (float) tune.d(path + ".scale");
            float sink = -1.2f * scale;
            this.body = Props.spawn(at, Props.item(tune.i(path + ".body")), yaw, scale, 0.5f * scale + sink,
                    PropRow.DEFAULT_VIEW);
            this.lid = Props.spawn(at, Props.item(tune.i(path + ".lid")), yaw, scale, 0.5f * scale + sink,
                    PropRow.DEFAULT_VIEW);
            this.click = at.getWorld().spawn(at, Interaction.class, i -> {
                i.setPersistent(false);
                i.setVisibleByDefault(false);
                i.setInteractionWidth(1.4f * scale);
                i.setInteractionHeight(1.2f * scale);
                i.setResponsive(true);
            });
            body.setBrightness(new Display.Brightness(tune.i("casket.light-level"), tune.i("casket.light-level")));
            lid.setBrightness(new Display.Brightness(tune.i("casket.light-level"), tune.i("casket.light-level")));
            // spawned this tick, so nobody has been sent them yet: from now on only the owner is
            body.setVisibleByDefault(false);
            lid.setVisibleByDefault(false);
            showTo(Bukkit.getPlayer(owner));
            int rise = tune.i("casket.rise-ticks");
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Props.glide(body, Props.pose(yaw, scale, 0.5f * scale, 0f), rise);
                Props.glide(lid, Props.pose(yaw, scale, 0.5f * scale, 0f), rise);
                Player who = Bukkit.getPlayer(owner);
                if (who != null && who.getWorld() == at.getWorld()) {
                    sounds.to(who, "casket-rise");
                }
            }, 2L);
            Bukkit.getScheduler().runTaskLater(plugin, () -> risen = true, 3L + rise);
        }

        /** It still holds something for this player: shut, theirs and not yet paid out. */
        boolean waiting(Player player) {
            return risen && !open && !paid.contains(player.getUniqueId()) && owner.equals(player.getUniqueId());
        }

        /** Its owner sees it again (after a rejoin: hidden entities are shown per connection). */
        void showTo(Player player) {
            if (player == null || !player.getUniqueId().equals(owner)) {
                return;
            }
            boolean twin = lit.contains(owner) && glow != null && glow.isValid();
            if (twin) {
                player.showEntity(plugin, glow);
            } else if (body.isValid()) {
                player.showEntity(plugin, body);
            }
            if (lid.isValid()) {
                player.showEntity(plugin, lid);
            }
            if (click.isValid()) {
                player.showEntity(plugin, click);
            }
        }

        /** Shows this player the glowing twin (on) or the plain body (off). */
        void light(Player player, boolean on) {
            UUID id = player.getUniqueId();
            if (on == lit.contains(id) || !body.isValid()) {
                return;
            }
            if (on) {
                if (glow == null || !glow.isValid()) {
                    glow = twin();
                }
                lit.add(id);
                player.showEntity(plugin, glow);
                player.hideEntity(plugin, body);
            } else {
                lit.remove(id);
                player.showEntity(plugin, body);
                if (glow != null && glow.isValid()) {
                    player.hideEntity(plugin, glow);
                }
            }
        }

        private ItemDisplay twin() {
            return at.getWorld().spawn(body.getLocation(), ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.setItemStack(body.getItemStack());
                d.setItemDisplayTransform(body.getItemDisplayTransform());
                d.setViewRange(body.getViewRange());
                d.setShadowRadius(0f);
                d.setBillboard(Display.Billboard.FIXED);
                d.setBrightness(body.getBrightness());
                d.setTransformation(Props.pose(yaw, scale, 0.5f * scale, 0f));
                d.setGlowing(true);
                d.setGlowColorOverride(Color.fromRGB(tune.i("casket.sight-glow-rgb")));
            });
        }

        public Location at() {
            return at.clone();
        }

        public boolean opened() {
            return open;
        }

        /** Whose casket this is. */
        public UUID owner() {
            return owner;
        }
    }

    private final Plugin plugin;
    private final Tune tune;
    private final Sounds sounds;
    private final int floor;
    private final Function<Player, Double> tallyFactor;
    private final Map<UUID, Casket> byClick = new HashMap<>();
    private final Random rng = new Random();

    public Caskets(Plugin plugin, Tune tune, Sounds sounds, int floor, Function<Player, Double> tallyFactor) {
        this.plugin = plugin;
        this.tune = tune;
        this.sounds = sounds;
        this.floor = floor;
        this.tallyFactor = tallyFactor;
    }

    public Casket place(LootTables.Kind kind, Location at, float yaw, UUID owner,
                        Function<Player, List<LootTables.Draw>> draws) {
        if (owner == null) {
            return null;
        }
        Casket casket = new Casket(kind, at, yaw, owner, draws);
        byClick.put(casket.click.getUniqueId(), casket);
        return casket;
    }

    /** One casket for each of {@code owners} in the same spot: each sees their own, opens it and is paid alone. */
    public void placeEach(LootTables.Kind kind, Location at, float yaw, java.util.Collection<UUID> owners,
                          Function<Player, List<LootTables.Draw>> draws) {
        for (UUID owner : new ArrayList<>(owners)) {
            place(kind, at, yaw, owner, draws);
        }
    }

    /** A member came (back) into the run's world: their own caskets show again. */
    public void showOwn(Player player) {
        for (Casket casket : byClick.values()) {
            casket.showTo(player);
        }
    }

    public List<Casket> all() {
        return new ArrayList<>(byClick.values());
    }

    /**
     * The Dungeon tree's Chest Sight ("Reliquaries within {v} glow"; until 2026-12-17 only the words on the node, and
     * Robb's first run asked for chests that show: "nich markieren. wir haben ja den skill dafür"): a casket that still
     * holds something for a player glows for them, through walls, while it lies within their node's reach
     * ({@code reach}, blocks; 0 without the node). Everyone else sees the plain casket.
     */
    public void sight(List<Player> players, ToDoubleFunction<Player> reach) {
        if (byClick.isEmpty() || players.isEmpty()) {
            return;
        }
        double[] far = new double[players.size()];
        for (int i = 0; i < far.length; i++) {
            far[i] = Math.max(0.0, reach.applyAsDouble(players.get(i)));
        }
        for (Casket casket : byClick.values()) {
            for (int i = 0; i < far.length; i++) {
                Player player = players.get(i);
                boolean on = far[i] > 0.0 && casket.waiting(player) && player.getWorld() == casket.at.getWorld()
                        && player.getLocation().distanceSquared(casket.at) <= far[i] * far[i];
                casket.light(player, on);
            }
        }
    }

    /** A click on something in the run: true when it was a casket. */
    public boolean click(Player player, Entity clicked) {
        Casket casket = byClick.get(clicked.getUniqueId());
        if (casket == null) {
            return false;
        }
        if (!casket.owner.equals(player.getUniqueId())) {
            // somebody else's: they cannot see it, so the click was meant for whatever stands behind it
            return true;
        }
        if (player.getLocation().distanceSquared(casket.at) > tune.d("casket.reach") * tune.d("casket.reach")) {
            return true;
        }
        if (!casket.open) {
            casket.open = true;
            float tilt = (float) Math.toRadians(tune.d("casket.lid-tilt-degrees"));
            Props.glide(casket.lid, new Transformation(
                    new Vector3f(0f, 0.5f * casket.scale + (float) tune.d("casket.lid-lift") * casket.scale, 0f),
                    new Quaternionf().rotateY((float) Math.toRadians(-casket.yaw)).rotateX(-tilt),
                    new Vector3f(casket.scale, casket.scale, casket.scale),
                    new Quaternionf().rotateY((float) Math.PI)), tune.i("casket.lid-ticks"));
            sounds.to(player, "casket-open");
        }
        if (casket.paid.add(player.getUniqueId())) {
            pay(casket, player);
        }
        return true;
    }

    private void pay(Casket casket, Player player) {
        List<LootTables.Draw> draws = casket.draws.apply(player);
        List<String> rows = new ArrayList<>();
        int delay = tune.i("casket.lid-ticks");
        for (LootTables.Draw draw : draws) {
            Found found = make(player, draw);
            if (found == null) {
                continue;
            }
            rows.add(found.line());
            int at = delay;
            Bukkit.getScheduler().runTaskLater(plugin, () -> show(casket, player, found), at);
            delay += tune.i("casket.find-gap-ticks");
        }
        if (rows.isEmpty()) {
            return;
        }
        String title = switch (casket.kind) {
            case RELIQUARY -> Say.t(player, "Reliquary", "Reliquiar");
            case WARDEN -> Say.t(player, "The Warden's casket", "Schatulle des Wärters");
            case SECRET -> Say.t(player, "Hidden casket", "Verborgene Schatulle");
            default -> Say.t(player, "Casket", "Schatulle");
        };
        Bukkit.getScheduler().runTaskLater(plugin,
                () -> Notes.feed(player, BarChrome.Icon.STAR, title, Notes.GOLD, rows, tune.i("casket.note-ticks")),
                delay);
    }

    /** What a find is for a player: the thing shown rising and the line on the Feed; given at once. */
    private record Found(ItemStack shown, String line) {
    }

    private Found make(Player player, LootTables.Draw draw) {
        DeepAccess deep = AetherServices.deep();
        if (deep == null) {
            return null;
        }
        try {
            switch (draw.what()) {
                case TALLIES -> {
                    long amount = Math.max(1L, Math.round(draw.amount() * tallyFactor.apply(player)));
                    deep.addTallies(player, amount);
                    // a counter, no item: the line says where it went, so nobody looks for it in the bag
                    return new Found(deep.icon("tally"), "§a+" + amount + " §7" + Say.t(player, "Tallies", "Kerben")
                            + " §8(" + Say.t(player, "now ", "jetzt ") + deep.tallies(player) + ")");
                }
                case SHARDS -> {
                    deep.addShards(player, floor, draw.amount());
                    return new Found(deep.icon("shard_" + floor), "§a+" + draw.amount() + " §7"
                            + Say.t(player, "Core shards", "Kernsplitter") + " §8(" + Say.t(player, "now ", "jetzt ")
                            + deep.shards(player, floor) + ")");
                }
                default -> {
                    ItemStack item = switch (draw.what()) {
                        case CORE -> deep.core(floor);
                        case SIGNATURE -> deep.signature(floor);
                        default -> deep.rollGear(player, floor, rng);
                    };
                    if (item == null) {
                        return null;
                    }
                    boolean room = player.getInventory().firstEmpty() >= 0;
                    Stash.give(player, item.clone());
                    plugin.getLogger().info("[Loot] " + player.getName() + " floor " + floor + ": " + draw.what()
                            + " " + item.getType() + (room ? " into the bag" : " into the Stash (bag full)"));
                    return new Found(item, name(item) + (room ? "" : Say.t(player, " §8· bag full: in your Stash (/stash)",
                            " §8· Tasche voll: im Vorrat (/stash)")));
                }
            }
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().warning("A find could not be made (" + draw.what() + "): " + e);
            return null;
        }
    }

    private static String name(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            var shown = meta.displayName();
            return shown == null ? meta.getDisplayName() : LegacyComponentSerializer.legacySection().serialize(shown);
        }
        String type = item.getType().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return "§f" + Character.toUpperCase(type.charAt(0)) + type.substring(1);
    }

    /** The find rises out of the casket, for its owner alone. */
    private void show(Casket casket, Player player, Found found) {
        if (!player.isOnline() || player.getWorld() != casket.at.getWorld() || found.shown() == null) {
            return;
        }
        float scale = (float) tune.d("casket.find-scale");
        Location from = casket.at.clone().add(0, 0.6 * casket.scale, 0);
        ItemDisplay display = from.getWorld().spawn(from, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.setItemStack(found.shown());
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setShadowRadius(0f);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale),
                    new Quaternionf()));
        });
        player.showEntity(plugin, display);
        sounds.to(player, "find");
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (display.isValid()) {
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(tune.i("casket.find-rise-ticks"));
                display.setTransformation(new Transformation(new Vector3f(0f, (float) tune.d("casket.find-height"), 0f),
                        new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
            }
        }, 2L);
        Bukkit.getScheduler().runTaskLater(plugin, display::remove,
                2L + tune.i("casket.find-rise-ticks") + tune.i("casket.find-hold-ticks"));
    }
}
