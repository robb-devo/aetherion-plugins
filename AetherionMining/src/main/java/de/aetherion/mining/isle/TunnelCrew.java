package de.aetherion.mining.isle;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.Orientable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * The tunnelling crew (2026-12-09, Robb: "ne art kleine mining gruppe, die tatsächlich neue art tunnel baut. sehr
 * langsam ... prop drill ... evt kann man denen auch helfen"): three miners and their rock drill drive a new heading
 * out of Station 1's ring into the rock, in real time, a block every couple of hours, towards a closed pocket of
 * better ore the isle's generator left there. One sees it grow from day to day: the face moves on, a timber set
 * goes up every fourth block, a lamp every eighth, the drill and the crew stand at the face. Whoever brings pit
 * props (logs) or coal for the lamps to the driller pushes the heading on a little and is paid for it.
 *
 * <p>The spot comes from the isle ({@code tunnel-crew} in the config, written by {@code places.py} from the marks
 * {@code crew_heading} and {@code crew_pocket}). The crew only works where the mouth really stands (two timber
 * posts beside an open cell): the same jar runs on servers whose world has no Mining Isle, and nothing is dug there.
 * Progress lives in {@code tunnel-crew.yml}; the dug blocks are the world's own, and a world that was put back
 * (an isle swap) is dug again up to the progress on the next look.
 */
final class TunnelCrew {

    static final String TAG = "ae_tunnel_crew";
    private static final int MOUTH = 3;                       // blocks the generator opened
    private static final int DRILL_CMD = 8473;
    private static final int LAMP_CMD = 8454;
    private static final double NEAR = 28.0;
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");

    private final MineIsle isle;
    private final SceneBody driller;
    private final SceneBody timberer;
    private final SceneBody mucker;
    private final NamespacedKey helpKey;
    private final File file;

    private World world;
    private int mx, my, mz, dx, dz, length;
    private boolean ready;
    private boolean warned;
    private double progress;                                  // blocks driven beyond the mouth, 0..length
    private long updated;
    private int dug = -1;                                     // blocks dug in the world as far as this run knows
    private int stood = -1;                                   // the face the crew stands at
    private ItemDisplay drill;
    private final List<ItemDisplay> lamps = new ArrayList<>();
    private int beat;
    private int talkTurn;

    TunnelCrew(MineIsle isle) {
        this.isle = isle;
        this.driller = new SceneBody(isle, "varek", "Varek", "§6", "mine_varek", false, Material.IRON_PICKAXE, "eldervale_upgrade");
        this.timberer = new SceneBody(isle, "lisbet", "Lisbet", "§e", "mine_lisbet", true, Material.IRON_AXE, "surveyor");
        this.mucker = new SceneBody(isle, "odo", "Odo", "§a", "mine_odo", false, Material.IRON_SHOVEL, "root_cellar");
        this.helpKey = new NamespacedKey(isle.plugin(), "tunnel_crew_help");
        this.file = new File(isle.plugin().getDataFolder(), "tunnel-crew.yml");
    }

    List<SceneBody> bodies() {
        return List.of(driller, timberer, mucker);
    }

    // ------------------------------------------------------------------ load / save

    void load() {
        removeAll();
        ready = false;
        ConfigurationSection cfg = isle.plugin().getConfig().getConfigurationSection("tunnel-crew");
        world = MineWorld.world(isle.plugin());
        if (cfg == null || world == null || !cfg.getBoolean("enabled", true)) {
            return;
        }
        String[] mouth = cfg.getString("mouth", "").trim().split("\\s+");
        if (mouth.length < 3) {
            return;
        }
        try {
            mx = Integer.parseInt(mouth[0]);
            my = Integer.parseInt(mouth[1]);
            mz = Integer.parseInt(mouth[2]);
        } catch (NumberFormatException e) {
            return;
        }
        switch (cfg.getString("facing", "south")) {
            case "east" -> { dx = 1; dz = 0; }
            case "west" -> { dx = -1; dz = 0; }
            case "north" -> { dx = 0; dz = -1; }
            default -> { dx = 0; dz = 1; }
        }
        length = Math.max(4, cfg.getInt("length", 30));
        YamlConfiguration state = YamlConfiguration.loadConfiguration(file);
        progress = Math.max(0.0, Math.min(length, state.getDouble("progress", 0.0)));
        updated = state.getLong("updated", System.currentTimeMillis());
        dug = -1;
        stood = -1;
        ready = true;
    }

    private void save() {
        YamlConfiguration state = new YamlConfiguration();
        state.set("progress", progress);
        state.set("updated", updated);
        try {
            state.save(file);
        } catch (IOException e) {
            isle.plugin().getLogger().log(Level.WARNING, "Tunnel crew: could not save " + file, e);
        }
    }

    void shutdown() {
        if (ready) {
            save();
        }
        removeAll();
    }

    private void removeAll() {
        driller.remove();
        timberer.remove();
        mucker.remove();
        if (drill != null && drill.isValid()) {
            drill.remove();
        }
        drill = null;
        lamps.forEach(l -> {
            if (l.isValid()) {
                l.remove();
            }
        });
        lamps.clear();
    }

    // ------------------------------------------------------------------ geometry

    /** The cell {@code i} blocks into the heading from the mouth's first cell, {@code a} across, {@code up} above its floor course. */
    private Block cell(int i, int a, int up) {
        return world.getBlockAt(mx + dx * i - dz * a, my + up, mz + dz * i + dx * a);
    }

    private Location stand(double i, double a, float yaw) {
        return new Location(world, mx + 0.5 + dx * i - dz * a, my, mz + 0.5 + dz * i + dx * a, yaw, 0f);
    }

    private float yawAhead() {
        return dx == 1 ? -90f : dx == -1 ? 90f : dz == 1 ? 0f : 180f;
    }

    private boolean loaded() {
        int far = MOUTH + length + 2;
        return world.isChunkLoaded(mx >> 4, mz >> 4) && world.isChunkLoaded((mx + dx * far) >> 4, (mz + dz * far) >> 4);
    }

    /** The mouth the generator built: the first cell open, a timber post either side of it. */
    private boolean mouthStands() {
        return cell(0, 0, 0).getType().isAir() && Tag.LOGS.isTagged(cell(0, 2, 0).getType())
                && Tag.LOGS.isTagged(cell(0, -2, 0).getType());
    }

    private int face() {
        return (int) Math.floor(progress + 1e-9);
    }

    boolean done() {
        return ready && progress >= length;
    }

    // ------------------------------------------------------------------ the work

    /** Once a second (from MineScenes). */
    void tick() {
        if (!ready) {
            return;
        }
        long now = System.currentTimeMillis();
        long perBlock = Math.max(1L, isle.plugin().getConfig().getLong("tunnel-crew.minutes-per-block", 120L)) * 60_000L;
        if (progress < length && now > updated) {
            double before = progress;
            progress = Math.min(length, progress + (now - updated) / (double) perBlock);
            if ((int) before != (int) progress || progress >= length) {
                save();
            }
        }
        updated = now;
        if (!loaded()) {
            return;
        }
        if (!mouthStands()) {
            if (!warned) {
                warned = true;
                isle.plugin().getLogger().info("Tunnel crew: no heading mouth at " + mx + " " + my + " " + mz
                        + " in '" + world.getName() + "', the crew stays away.");
            }
            return;
        }
        int face = face();
        if (dug != face) {
            dig(face);
            dug = face;
        }
        place(face);
        noise(face);
    }

    /** Opens the heading up to {@code face} blocks beyond the mouth; what is open already is left alone. */
    private void dig(int face) {
        boolean through = face >= length;
        int last = MOUTH - 1 + face + (through ? 3 : 0);
        BlockData post = Material.DARK_OAK_LOG.createBlockData();
        BlockData cap = Material.DARK_OAK_LOG.createBlockData();
        if (cap instanceof Orientable o) {
            o.setAxis(dx != 0 ? org.bukkit.Axis.Z : org.bukkit.Axis.X);
        }
        for (int i = MOUTH; i <= last; i++) {
            for (int a = -1; a <= 1; a++) {
                for (int up = 0; up <= 2; up++) {
                    Block b = cell(i, a, up);
                    if (!b.getType().isAir() && b.getType() != Material.LIGHT) {
                        b.setType(Material.AIR, false);
                    }
                }
                Block floor = cell(i, a, -1);
                if (floor.getType() != Material.GRAVEL && floor.getType() != Material.COBBLESTONE) {
                    floor.setType(((i * 31 + a * 17) & 3) == 0 ? Material.COBBLESTONE : Material.GRAVEL, false);
                }
            }
            if (i % 4 == 0 && i <= MOUTH - 1 + length) {                 // a timber set, flush in the walls
                for (int side = -2; side <= 2; side += 4) {
                    for (int up = 0; up <= 2; up++) {
                        cell(i, side, up).setBlockData(post, false);
                    }
                }
                for (int a = -2; a <= 2; a++) {
                    cell(i, a, 3).setBlockData(cap, false);
                }
                if (i % 8 == 0) {
                    Block lamp = cell(i, 0, 2);
                    lamp.setType(Material.LIGHT, false);
                    if (lamp.getBlockData() instanceof Levelled l) {
                        l.setLevel(12);
                        lamp.setBlockData(l, false);
                    }
                }
            }
        }
    }

    /** The drill, the lamps and the three at the face (only moved when the face moved or something is missing). */
    private void place(int face) {
        boolean through = face >= length;
        int head = MOUTH - 1 + face;                               // the last open cell before the face
        float ahead = yawAhead();
        boolean moved = stood != face;
        stood = face;
        // the lamps under every second set
        lamps.removeIf(l -> !l.isValid());
        int want = 0;
        for (int i = 8; i <= head && i <= MOUTH - 1 + length; i += 8) {
            want++;
        }
        if (lamps.size() != want) {
            lamps.forEach(ItemDisplay::remove);
            lamps.clear();
            for (int i = 8; i <= head && i <= MOUTH - 1 + length; i += 8) {
                lamps.add(prop(stand(i, 0, ahead).add(0, 2.5, 0), LAMP_CMD, 1.0f));
            }
        }
        Location drillAt = through ? stand(head + 1, 1, ahead + 35f) : stand(head, 0, ahead);
        if (drill == null || !drill.isValid()) {
            drill = prop(drillAt.clone().add(0, 0.5, 0), DRILL_CMD, 1.0f);
        } else if (moved) {
            drill.teleport(drillAt.clone().add(0, 0.5, 0));
        }
        Location a = through ? stand(head + 4, -1, ahead + 180f) : stand(Math.max(-2, head - 1), 0, ahead);
        Location b = through ? stand(head + 5, 1.5, ahead + 150f) : stand(Math.max(-3, head - 3), -1, ahead + 90f);
        Location c = through ? stand(head + 3, 0.5, ahead + 200f) : stand(Math.max(-4, head - 5), 1, ahead);
        seat(driller, a, new ItemStack(Material.IRON_PICKAXE), moved);
        seat(timberer, b, new ItemStack(Material.IRON_AXE), moved);
        seat(mucker, c, new ItemStack(Material.IRON_SHOVEL), moved);
    }

    private static void seat(SceneBody body, Location at, ItemStack hand, boolean moved) {
        if (!body.up()) {
            body.ensure(at, hand);
        } else if (moved) {
            body.move(at, false);
            body.rebadge();
        }
    }

    private ItemDisplay prop(Location at, int cmd, float scale) {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(cmd);
        item.setItemMeta(meta);
        float yaw = at.getYaw();
        Location spot = at.clone();
        spot.setYaw(0f);
        spot.setPitch(0f);
        return world.spawn(spot, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY((float) Math.toRadians(-yaw)),
                    new Vector3f(scale, scale, scale), new Quaternionf()));
            d.setViewRange(1.2f);
            d.setBrightness(new Display.Brightness(12, 12));
        });
    }

    /** The drill hammers in bursts while somebody is near; the others work to it. */
    private void noise(int face) {
        if (face >= length || drill == null) {
            return;
        }
        Location at = drill.getLocation();
        boolean heard = false;
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= NEAR * NEAR) {
                heard = true;
                break;
            }
        }
        if (!heard) {
            return;
        }
        beat++;
        int phase = beat % 14;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (phase < 6) {                                            // six seconds of drilling
            world.playSound(at, Sound.BLOCK_GRINDSTONE_USE, SoundCategory.AMBIENT, 0.55f, 0.55f + random.nextFloat() * 0.1f);
            world.playSound(at, Sound.BLOCK_DEEPSLATE_HIT, SoundCategory.AMBIENT, 0.5f, 0.6f);
            driller.swing();
        } else if (phase == 8) {
            timberer.swing();
            world.playSound(timberer.at(), Sound.BLOCK_WOOD_HIT, SoundCategory.AMBIENT, 0.6f, 0.8f);
        } else if (phase == 11) {
            mucker.swing();
            world.playSound(mucker.at(), Sound.BLOCK_GRAVEL_BREAK, SoundCategory.AMBIENT, 0.6f, 0.8f);
        }
    }

    // ------------------------------------------------------------------ talking and helping

    /** Right-click on one of the three. True when it was one of them. */
    boolean click(Player player, String body) {
        if (!ready) {
            return false;
        }
        if (driller.body().equalsIgnoreCase(body)) {
            driller.lookAt(player);
            if (!help(player)) {
                talk(player);
            }
            return true;
        }
        if (timberer.body().equalsIgnoreCase(body)) {
            timberer.lookAt(player);
            timberer.say(player, done()
                    ? "Thirty blocks, eight sets, not one of them crooked. Go and look at what was behind it."
                    : "A set every fourth block, or the roof comes to visit. Bring Varek logs and I have something to build with.",
                    done()
                    ? "Dreißig Blöcke, acht Türstöcke, keiner davon schief. Geh und schau, was dahinter lag."
                    : "Alle vier Blöcke ein Türstock, sonst kommt uns das Dach besuchen. Bring Varek Stämme, dann habe ich was zum Bauen.");
            return true;
        }
        if (mucker.body().equalsIgnoreCase(body)) {
            mucker.lookAt(player);
            mucker.say(player, done()
                    ? "Every shovel of it went through my hands. The ore in there is yours as much as anyone's."
                    : "They drill, I shovel. Coal for the lamps helps too. Hand it to Varek, he keeps the tally.",
                    done()
                    ? "Jede Schaufel davon ging durch meine Hände. Das Erz da drin gehört dir so gut wie jedem."
                    : "Die bohren, ich schaufle. Kohle für die Lampen hilft auch. Gib sie Varek, der führt die Liste.");
            return true;
        }
        return false;
    }

    private void talk(Player player) {
        int left = (int) Math.ceil(length - progress);
        if (done()) {
            driller.say(player, "We are through. The New Cut is open: iron, redstone, a little gold. Mind the fresh rock.",
                    "Wir sind durch. Der Neue Stollen ist offen: Eisen, Redstone, ein wenig Gold. Pass auf den frischen Fels auf.");
            return;
        }
        String[][] lines = {
                {"We are driving a new heading. " + left + " blocks to go until the pocket the surveyor promised.",
                        "Wir treiben einen neuen Stollen vor. Noch " + left + " Blöcke bis zu der Ader, die der Markscheider versprochen hat."},
                {"Slow work. A block every couple of hours, if the steel holds. Come back tomorrow and you will see it.",
                        "Langsame Arbeit. Alle paar Stunden ein Block, wenn der Bohrstahl hält. Komm morgen wieder, dann siehst du es."},
                {"You want to help? Eight logs for the sets or eight coal for the lamps. I pay for both.",
                        "Du willst helfen? Acht Stämme für die Türstöcke oder acht Kohle für die Lampen. Ich zahle für beides."}
        };
        String[] line = lines[Math.floorMod(talkTurn++, lines.length)];
        driller.say(player, line[0], line[1]);
    }

    /** Takes eight logs or eight coal from the hand, at most three times a day per player. False: nothing to hand over. */
    private boolean help(Player player) {
        if (done()) {
            return false;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        boolean logs = Tag.LOGS.isTagged(hand.getType());
        boolean coal = hand.getType() == Material.COAL || hand.getType() == Material.CHARCOAL;
        ConfigurationSection cfg = isle.plugin().getConfig().getConfigurationSection("tunnel-crew");
        int need = cfg == null ? 8 : Math.max(1, cfg.getInt("help-amount", 8));
        if (!(logs || coal) || hand.getAmount() < need || hand.hasItemMeta()) {
            return false;
        }
        int perDay = cfg == null ? 3 : cfg.getInt("help-per-day", 3);
        String today = LocalDate.now(ZONE).toString();
        String raw = player.getPersistentDataContainer().get(helpKey, PersistentDataType.STRING);
        int given = 0;
        if (raw != null && raw.startsWith(today + ":")) {
            try {
                given = Integer.parseInt(raw.substring(today.length() + 1));
            } catch (NumberFormatException ignored) {
                // counts as none
            }
        }
        if (given >= perDay) {
            driller.say(player, "That is enough from you for today, {player}. The rock is not going anywhere.",
                    "Das reicht für heute von dir, {player}. Der Fels läuft uns nicht weg.");
            return true;
        }
        hand.setAmount(hand.getAmount() - need);
        player.getPersistentDataContainer().set(helpKey, PersistentDataType.STRING, today + ":" + (given + 1));
        double push = cfg == null ? 0.25 : cfg.getDouble("help-blocks", 0.25);
        progress = Math.min(length, progress + push);
        save();
        long coins = cfg == null ? 30 : cfg.getLong("help-coins", 30);
        int xp = cfg == null ? 40 : cfg.getInt("help-xp", 40);
        MineSkills.coins(player, coins);
        MineSkills.bonus(player, xp);
        player.playSound(player.getLocation(), Sound.BLOCK_WOOD_PLACE, SoundCategory.PLAYERS, 0.8f, 0.9f);
        int left = (int) Math.ceil(length - progress);
        driller.say(player,
                (logs ? "Good timber. " : "That keeps the lamps burning. ") + "Here, " + coins + " coins. " + left + " blocks to go.",
                (logs ? "Gutes Holz. " : "Damit brennen die Lampen weiter. ") + "Hier, " + coins + " Münzen. Noch " + left + " Blöcke.");
        return true;
    }

    // ------------------------------------------------------------------ DEV

    /** {@code crew:status}, {@code crew:set:<blocks>}, {@code crew:reset}. */
    String dev(String verb, String arg) {
        if (!ready) {
            return "§7Tunnel crew: §cno spot (tunnel-crew.mouth)";
        }
        if ("set".equals(verb) || "reset".equals(verb)) {
            double to = 0.0;
            if ("set".equals(verb)) {
                try {
                    to = Double.parseDouble(arg);
                } catch (NumberFormatException | NullPointerException e) {
                    return "§7/mineisle dev crew:set:<blocks 0.." + length + ">";
                }
            }
            progress = Math.max(0.0, Math.min(length, to));
            updated = System.currentTimeMillis();
            save();
            dug = -1;
            stood = -1;
            return "§7Tunnel crew: progress §f" + String.format(java.util.Locale.ROOT, "%.2f", progress) + "§7/" + length
                    + " §8(blocks already dug stay open)";
        }
        return "§7Tunnel crew: §f" + String.format(java.util.Locale.ROOT, "%.2f", progress) + "§7/" + length + " blocks, mouth "
                + mx + " " + my + " " + mz + (loaded() ? (mouthStands() ? " §a✔" : " §cno mouth here") : " §8(not loaded)")
                + " §7bodies " + (driller.up() ? "§a✔" : "§c✘");
    }

    static void sweep(World world) {
        for (org.bukkit.entity.Entity entity : world.getEntities()) {
            if (entity.getScoreboardTags().contains(TAG)) {
                entity.remove();
            }
        }
    }
}
