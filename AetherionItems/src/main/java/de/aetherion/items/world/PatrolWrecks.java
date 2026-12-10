package de.aetherion.items.world;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.Spoken;
import de.aetherion.core.api.Vfx;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.story.StoryProps;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The wrecks of the lost patrol: eight places inside the Borderlands wall where the patrol that never came back
 * left something. What happened to it is told by what lies there, not by anyone: a cart with a broken axle close to
 * the gate, a camp with one bedroll too many, a skull on a spear that faces the wall.
 *
 * <p>A wreck is one sculpted model ({@link StoryProps}, set {@code patrol}) and one invisible click box. Searching it (right click) gives old
 * iron, the iron the combat road's blades and Combat II are forged from, and one thing more drawn at random from
 * what a patrol carried ({@link Find}: silk, a barb, cooked beef, arrows, gold, bones, now and then an emerald), once
 * every {@link #COOLDOWN_MS} per player and wreck; the first search of each wreck shows its line on the caption plate and counts it (n/8), and
 * the eighth pays a last handful. Nothing here is chat, nothing a vanilla particle.
 *
 * <p>The sites come from the survey of the main world (flat ground, well inside the wall, away from Vex's yard and
 * the rite places); the height is taken from the world when a wreck is built, so a changed floor does not leave
 * one in the air. A wreck exists only while a player is near, and only on the server that has the Borderlands.
 */
public final class PatrolWrecks implements Listener {

    static final long COOLDOWN_MS = 15 * 60 * 1000L;
    private static final int IRON_MIN = 6;
    private static final int IRON_SPREAD = 5;
    private static final int IRON_ALL_FOUND = 24;
    private static final double BUILD_RANGE = 56.0;
    private static final double DROP_RANGE = 80.0;
    private static final double HINT_RANGE = 3.6;
    private static final Color RUST = Color.fromRGB(0xC9834A);
    private static final TextColor ACCENT = TextColor.color(0xC9834A);

    /** One thing a search can turn up besides the iron: the pool of what a patrol carried (weights add up freely). */
    private enum Find {
        SILK(22, "Borderland Silk", "Grenzland-Seide", "§f"),
        BARB(12, "Raider's Barb", "Plünderer-Widerhaken", "§6"),
        RATIONS(20, "Cooked Beef", "Gebratenes Rindfleisch", "§e"),
        ARROWS(18, "Arrows", "Pfeile", "§f"),
        GOLD(14, "Gold Nuggets", "Goldnuggets", "§6"),
        BONES(14, "Bones", "Knochen", "§f"),
        COIN(5, "Emeralds", "Smaragde", "§a"),
        ;

        final int weight;
        final String en;
        final String de;
        final String color;

        Find(int weight, String en, String de, String color) {
            this.weight = weight;
            this.en = en;
            this.de = de;
            this.color = color;
        }
    }

    private enum Kind { CART, SHIELD, TALLY, SKULL, CAMP, BANNER, FORGE, BLADE }

    private record Site(int id, int x, int y, int z, float yaw, Kind kind, String en, String de) {
    }

    /** x, surveyed floor y, z; the order is the order a walk from Vex's gate finds them in. */
    private static final List<Site> SITES = List.of(
            new Site(0, 194, 58, 107, 20f, Kind.CART,
                    "A supply cart. The axle broke two hundred steps from the gate.",
                    "Ein Versorgungskarren. Die Achse brach zweihundert Schritte vor dem Tor."),
            new Site(1, 118, 58, 150, 110f, Kind.SHIELD,
                    "A shield, split down the middle. Whatever struck it did not stop there.",
                    "Ein Schild, in der Mitte gespalten. Was ihn traf, hielt dort nicht an."),
            new Site(2, 268, 59, 156, -40f, Kind.CAMP,
                    "Three bedrolls round a cold fire. Only two were slept in.",
                    "Drei Schlafrollen um ein kaltes Feuer. Nur in zweien hat jemand gelegen."),
            new Site(3, 178, 61, 221, 75f, Kind.TALLY,
                    "Tally marks on a plank: nine nights. The tenth is only a scratch.",
                    "Striche auf einem Brett: neun Nächte. Der zehnte ist nur ein Kratzer."),
            new Site(4, 293, 57, 221, 160f, Kind.SKULL,
                    "A skull on a spear, turned to face the wall. Someone wanted to be found.",
                    "Ein Schädel auf einem Speer, zur Mauer gedreht. Jemand wollte gefunden werden."),
            new Site(5, 346, 61, 177, -120f, Kind.FORGE,
                    "A field forge, half built. They meant to hold out here.",
                    "Eine Feldschmiede, halb gebaut. Sie wollten hier aushalten."),
            new Site(6, 418, 57, 168, 45f, Kind.BANNER,
                    "The patrol's banner, trodden into the ground. Its gate still points home.",
                    "Das Banner der Patrouille, in den Boden getreten. Sein Tor zeigt noch nach Hause."),
            new Site(7, 423, 54, 302, -75f, Kind.BLADE,
                    "A broken blade with the gate's crest. This is as far as any of them came.",
                    "Eine zerbrochene Klinge mit dem Wappen des Tors. Weiter kam keiner von ihnen."));

    private static final class Scene {
        final Location at;
        final List<Entity> entities = new ArrayList<>();

        Scene(Location at) {
            this.at = at;
        }
    }

    private final AetherionItems plugin;
    private final MobZoneService mobZones;
    private final NamespacedKey wreckKey;
    private final NamespacedKey foundKey;
    private final Map<Integer, Scene> scenes = new HashMap<>();
    private final Map<UUID, long[]> searched = new HashMap<>();
    private int beat;

    public PatrolWrecks(AetherionItems plugin, MobZoneService mobZones) {
        this.plugin = plugin;
        this.mobZones = mobZones;
        this.wreckKey = new NamespacedKey(plugin, "patrol_wreck");
        this.foundKey = new NamespacedKey(plugin, "patrol_wrecks_found");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 100L, 40L);
        plugin.getServer().getScheduler().runTaskLater(plugin, this::proof, 40L);
    }

    /** One line in the start-up log: a deploy reads it to see that the wrecks stand on this server's Borderlands. */
    private void proof() {
        World world = borderWorld();
        if (world == null) {
            plugin.getLogger().info("[Proof] Patrol wrecks: no Borderlands on this server, none placed.");
            return;
        }
        int onGround = 0;
        for (Site site : SITES) {
            Location probe = new Location(world, site.x() + 0.5, site.y() + 1, site.z() + 0.5);
            if (mobZones.containsBorderlands(probe) && BorderlandsGround.inside(probe)) {
                onGround++;
            }
        }
        plugin.getLogger().info("[Proof] Patrol wrecks: " + onGround + " of " + SITES.size()
                + " sites lie on Borderlands ground in " + world.getName() + ".");
    }

    /** Plugin stop: the displays are not persistent, but a reload must not leave a second set. */
    public void clear() {
        for (Scene scene : scenes.values()) {
            drop(scene);
        }
        scenes.clear();
    }

    /* ================================================================== life of a wreck */

    private void tick() {
        beat++;
        World world = borderWorld();
        if (world == null) {
            if (!scenes.isEmpty()) {
                clear();
            }
            return;
        }
        List<Player> players = world.getPlayers();
        for (Site site : SITES) {
            Scene scene = scenes.get(site.id());
            double nearest = Double.MAX_VALUE;
            for (Player player : players) {
                double dx = player.getLocation().getX() - (site.x() + 0.5);
                double dz = player.getLocation().getZ() - (site.z() + 0.5);
                nearest = Math.min(nearest, dx * dx + dz * dz);
            }
            if (scene == null) {
                if (nearest <= BUILD_RANGE * BUILD_RANGE && world.isChunkLoaded(site.x() >> 4, site.z() >> 4)) {
                    Scene built = build(world, site);
                    if (built != null) {
                        scenes.put(site.id(), built);
                    }
                }
                continue;
            }
            if (nearest > DROP_RANGE * DROP_RANGE || !alive(scene)) {
                drop(scene);
                scenes.remove(site.id());
                continue;
            }
            for (Player player : players) {
                if (ready(player, site.id())) {
                    double d = player.getLocation().distanceSquared(scene.at);
                    if (d <= HINT_RANGE * HINT_RANGE) {
                        ActionBarLane.show(player, Component.text(AetherServices.german(player)
                                ? "§6Wrack der Patrouille §8· §7Rechtsklick: durchsuchen"
                                : "§6Wreck of the patrol §8· §7right click: search"));
                    } else if (d <= 24 * 24 && beat % 2 == 0) {
                        // a glint over a wreck that still holds something, for the one it holds it for
                        Location over = scene.at.clone().add(0, 1.1, 0);
                        Vfx.only(player, () -> Vfx.spark(over, RUST, 0.5));
                    }
                }
            }
        }
    }

    /** The world the Borderlands are in on this server, or null (every server but the one that has them). */
    private World borderWorld() {
        // one question for the wrecks and the quiet place: the zone covers the first site (BorderlandsGround.landHere)
        if (!BorderlandsGround.landHere(mobZones)) {
            return null;
        }
        for (World world : plugin.getServer().getWorlds()) {
            if (BorderlandsGround.active(world)) {
                return world;
            }
        }
        return null;
    }

    private static boolean alive(Scene scene) {
        for (Entity entity : scene.entities) {
            if (!entity.isValid()) {
                return false;
            }
        }
        return !scene.entities.isEmpty();
    }

    private static void drop(Scene scene) {
        for (Entity entity : scene.entities) {
            entity.remove();
        }
        scene.entities.clear();
    }

    private Scene build(World world, Site site) {
        int floor = world.getHighestBlockYAt(site.x(), site.z(), HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (Math.abs(floor - site.y()) > 4) {
            floor = site.y();       // something was built over it: keep to the floor the survey saw
        }
        Location at = new Location(world, site.x() + 0.5, floor + 1.0, site.z() + 0.5);
        if (!BorderlandsGround.inside(at)) {
            return null;
        }
        Scene scene = new Scene(at);
        // one sculpted model a wreck (tools/storyforge, set "patrol"); they were handfuls of scaled vanilla blocks
        ItemDisplay wreck = StoryProps.stand(at, "patrol/" + site.kind().name().toLowerCase(java.util.Locale.ROOT),
                site.yaw(), 1f, -1, 1.0f);
        if (wreck == null) {
            return null;
        }
        scene.entities.add(wreck);
        Interaction click = world.spawn(at, Interaction.class, i -> {
            i.setPersistent(false);
            i.setInteractionWidth(2.2f);
            i.setInteractionHeight(1.6f);
            i.setResponsive(true);
            i.getPersistentDataContainer().set(wreckKey, PersistentDataType.INTEGER, site.id());
        });
        scene.entities.add(click);
        return scene;
    }

    /* ================================================================== searching one */

    private boolean ready(Player player, int site) {
        long[] times = searched.get(player.getUniqueId());
        return times == null || System.currentTimeMillis() - times[site] >= COOLDOWN_MS;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSearch(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !(event.getRightClicked() instanceof Interaction box)) {
            return;
        }
        Integer id = box.getPersistentDataContainer().get(wreckKey, PersistentDataType.INTEGER);
        if (id == null || id < 0 || id >= SITES.size()) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        Site site = SITES.get(id);
        boolean german = AetherServices.german(player);
        long now = System.currentTimeMillis();
        long[] times = searched.computeIfAbsent(player.getUniqueId(), k -> new long[SITES.size()]);
        long left = COOLDOWN_MS - (now - times[id]);
        if (left > 0) {
            long minutes = Math.max(1, (left + 59_999L) / 60_000L);
            ActionBarLane.show(player, Component.text(german
                    ? "§7Hier liegt nichts mehr. §8In " + minutes + " min wieder."
                    : "§7Nothing left here. §8Again in " + minutes + " min."));
            player.playSound(player.getLocation(), Sound.BLOCK_GRAVEL_HIT, SoundCategory.PLAYERS, 0.6f, 0.7f);
            return;
        }
        times[id] = now;
        int iron = IRON_MIN + ThreadLocalRandom.current().nextInt(IRON_SPREAD);
        Location at = box.getLocation().add(0, 0.5, 0);
        int found = player.getPersistentDataContainer().getOrDefault(foundKey, PersistentDataType.INTEGER, 0);
        boolean first = (found & (1 << id)) == 0;
        if (first) {
            found |= 1 << id;
            player.getPersistentDataContainer().set(foundKey, PersistentDataType.INTEGER, found);
        }
        int count = Integer.bitCount(found);
        boolean last = first && count == SITES.size();
        if (last) {
            iron += IRON_ALL_FOUND;
        }
        give(player, new ItemStack(Material.IRON_INGOT, iron), at);
        // and one thing more from the patrol's pack, drawn at random (Robb 2026-12-09: the old remains may give something)
        ItemStack extra = null;
        Find find = rollFind();
        if (find != null) {
            extra = stackOf(find);
            if (extra != null) {
                give(player, extra.clone(), at);
            }
        }
        player.playSound(at, Sound.ITEM_ARMOR_EQUIP_IRON, SoundCategory.PLAYERS, 0.9f, 0.8f);
        player.playSound(at, Sound.BLOCK_GRAVEL_BREAK, SoundCategory.PLAYERS, 0.7f, 0.8f);
        if (!Vfx.chips(at, Material.IRON_BLOCK.createBlockData(), 8, 0.5)) {
            Vfx.spark(at, RUST, 0.8);
        }
        String line = "§a+" + iron + (german ? " §7Altes Eisen" : " §7Old Iron");
        if (extra != null && find != null) {
            line += " §8· §a+" + extra.getAmount() + " " + find.color + (german ? find.de : find.en);
        }
        ActionBarLane.show(player, Component.text(line));
        if (first) {
            Spoken.line(player, "§7" + (german ? site.de() : site.en()));
            List<Component> rows = new ArrayList<>();
            rows.add(Component.text((german ? "§7Wracks gefunden: §f" : "§7Wrecks found: §f") + count + "§8/§f" + SITES.size()));
            if (last) {
                rows.add(Component.text(german ? "§7Keiner von ihnen kam zurück." : "§7None of them came back."));
                rows.add(Component.text("§a+" + IRON_ALL_FOUND + (german ? " §7Altes Eisen" : " §7Old Iron")));
            }
            HudNotes.tally(player, "patrol_wrecks", BarChrome.Icon.FLAG,
                    Component.text(german ? "Verschollene Patrouille" : "The Lost Patrol"), ACCENT, rows, last ? 160 : 100);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // the count of found wrecks stays on the player; the cooldowns are only kept while the server runs
        long[] times = searched.get(event.getPlayer().getUniqueId());
        if (times == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (long t : times) {
            if (now - t < COOLDOWN_MS) {
                return;
            }
        }
        searched.remove(event.getPlayer().getUniqueId());
    }

    /** A weighted draw from {@link Find}. */
    static Find rollFind() {
        int total = 0;
        for (Find find : Find.values()) {
            total += find.weight;
        }
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (Find find : Find.values()) {
            roll -= find.weight;
            if (roll < 0) {
                return find;
            }
        }
        return null;
    }

    private ItemStack stackOf(Find find) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        switch (find) {
            case SILK, BARB -> {
                if (plugin.getItemManager() == null) {
                    return null;
                }
                de.aetherion.items.item.CustomItem make = new de.aetherion.items.item.CustomItem(plugin.getItemManager());
                ItemStack stack = find == Find.SILK ? make.createBorderlandSilk() : make.createRaiderBarb();
                if (stack != null && find == Find.SILK) {
                    stack.setAmount(1 + random.nextInt(2));
                }
                return stack;
            }
            case RATIONS -> {
                return new ItemStack(Material.COOKED_BEEF, 3 + random.nextInt(3));
            }
            case ARROWS -> {
                return new ItemStack(Material.ARROW, 8 + random.nextInt(9));
            }
            case GOLD -> {
                return new ItemStack(Material.GOLD_NUGGET, 4 + random.nextInt(6));
            }
            case BONES -> {
                return new ItemStack(Material.BONE, 4 + random.nextInt(5));
            }
            case COIN -> {
                return new ItemStack(Material.EMERALD, 1 + random.nextInt(2));
            }
            default -> {
                return null;
            }
        }
    }

    private static void give(Player player, ItemStack stack, Location at) {
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(stack);
        for (ItemStack rest : overflow.values()) {
            at.getWorld().dropItemNaturally(at, rest);
        }
    }
}
