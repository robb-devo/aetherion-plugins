package de.aetherion.mining.isle;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.Vfx;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The missing miner (2026-12-09, the plan: "ein vermisster Kumpel zum Finden"). Jost went down after a vein and did
 * not come up. What he left behind lies on the way down, each piece against a wall, deeper than the one before: a
 * note nailed up by the Galleries' station hut, his snap tin on the Haul Road, his pick at the door of the Great
 * Works, his helmet with the lamp burnt dry further down the road, and a last note in a dark corner of the floor,
 * where something knocks in the rock. Nobody tells a player about him: one finds a piece, reads it, and knows there
 * are five.
 *
 * <p>A piece glints for whoever has not read it yet and stands within ten blocks; a right click reads it (a note
 * of the HUD, in the player's language) and counts it once (marks {@code jost_1..5} on the mine profile). It can be
 * read again any time. All five: the rock knocks back three times, and coins and Mining EXP are paid once.
 *
 * <p>The pieces are our own props (world pack, minecraft:turtle_scute 8477..8480), up only while somebody is near.
 * The spots are the isle's (found in the generator's dump: free cells at a wall); {@code mine-scenes.miner.spots}
 * ("x y z yaw" each) replaces them, {@code /mineisle dev scene:jost:<n>} puts one where the player stands. Only
 * where the pillar isle stands ({@link MineWorld#pillarIsle}); a spot whose cell is not a free place on a floor
 * shows nothing.
 */
final class LostMiner {

    static final String TAG = "ae_mine_jost";
    private static final int NOTE = 8477, TIN = 8478, PICK = 8479, HELMET = 8480;
    private static final double SHOW = 28.0;
    private static final double HINT = 10.0;
    private static final double KNOCK = 14.0;

    /** A piece: its model, and what it says (English and German rows). */
    private record Piece(int cmd, String[] en, String[] de) {
        boolean note() {
            return cmd == NOTE;
        }
    }

    private static final Piece[] PIECES = {
        new Piece(NOTE, new String[] {"\"Gone after the vein, further down.", "Don't wait with supper. Jost\""},
                new String[] {"\"Bin der Ader nach, tiefer runter.", "Wartet nicht mit dem Essen. Jost\""}),
        new Piece(TIN, new String[] {"Jost's snap tin, still full.", "He meant to be back soon."},
                new String[] {"Josts Henkelmann, noch voll.", "Er wollte gleich zurück sein."}),
        new Piece(PICK, new String[] {"Jost's pick, leant on the wall.", "He never went far without it."},
                new String[] {"Josts Hacke, an die Wand gelehnt.", "Ohne sie ging er nie weit."}),
        new Piece(HELMET, new String[] {"Jost's helmet. The lamp is dry.", "From here he went without light."},
                new String[] {"Josts Helm. Die Lampe ist leer.", "Von hier ging er ohne Licht."}),
        new Piece(NOTE, new String[] {"\"After the knocking. The little one", "in the red cap shows the way.\""},
                new String[] {"\"Dem Klopfen nach. Der Kleine mit", "der roten Mütze zeigt den Weg.\""}),
    };

    /** Where the pieces lie on the isle as it is built: x, y (feet), z, the way the piece faces (its back to the wall). */
    private static final String[] SPOTS = {
        "88 10 557 90", "33 -20 583 -90", "23 -35 579 90", "63 -60 532 90", "27 -210 585 -90",
    };

    private final MineIsle isle;
    private final List<Location> spots = new ArrayList<>();
    private final List<Entity[]> shown = new ArrayList<>();
    private int age;

    LostMiner(MineIsle isle) {
        this.isle = isle;
    }

    void load() {
        removeAll();
        spots.clear();
        shown.clear();
        List<String> raw = isle.plugin().getConfig().getStringList("mine-scenes.miner.spots");
        if (!isle.plugin().getConfig().getBoolean("mine-scenes.miner.enabled", true) || !MineWorld.pillarIsle(isle.plugin())) {
            return;
        }
        for (int i = 0; i < PIECES.length; i++) {
            Location at = MineWorld.point(isle.plugin(), i < raw.size() ? raw.get(i) : SPOTS[i]);
            if (at == null) {
                spots.clear();
                shown.clear();
                return;
            }
            spots.add(at);
            shown.add(null);
        }
    }

    int size() {
        return spots.size();
    }

    static String mark(int index) {
        return "jost_" + (index + 1);
    }

    /** A free place on a floor: nothing at the feet and the head, something to stand on. */
    private static boolean stands(Location at) {
        Block feet = at.getBlock();
        return feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                && feet.getRelative(0, -1, 0).getType().isSolid();
    }

    /** Every 20 ticks. */
    void tick() {
        age++;
        for (int i = 0; i < spots.size(); i++) {
            Location at = spots.get(i);
            Entity[] piece = shown.get(i);
            boolean near = false;
            List<Player> hint = new ArrayList<>();
            List<Player> knock = new ArrayList<>();
            for (Player player : at.getWorld().getPlayers()) {
                double d = player.getLocation().distanceSquared(at);
                if (d > SHOW * SHOW) {
                    continue;
                }
                near = true;
                MineProfiles.Profile profile = isle.profiles().of(player);
                if (d <= HINT * HINT && profile.mark(mark(i)) == 0) {
                    hint.add(player);
                }
                if (i == PIECES.length - 1 && d <= KNOCK * KNOCK && found(profile) < PIECES.length) {
                    knock.add(player);
                }
            }
            if (!near || !at.isChunkLoaded() || !stands(at)) {
                if (piece != null) {
                    remove(piece);
                    shown.set(i, null);
                }
                continue;
            }
            if (piece == null || !piece[0].isValid()) {
                if (piece != null) {
                    remove(piece);
                }
                piece = spawn(i, at);
                shown.set(i, piece);
            }
            if (age % 2 == 0) {
                Location glow = centre(at).add(0, PIECES[i].note() ? 1.55 : 0.35, 0);
                for (Player player : hint) {
                    Vfx.only(player, () -> Vfx.motes(glow, Vfx.GOLD, 2, 0.2, new Vector(0, 0.7, 0), 22));
                    if (age % 6 == 0) {
                        player.playSound(glow, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.AMBIENT, 0.3f, 1.7f);
                    }
                }
            }
            if (age % 9 == 0 && !knock.isEmpty()) {
                knocks(at, knock, 0.45f);
            }
        }
    }

    private static Location centre(Location cell) {
        return new Location(cell.getWorld(), cell.getBlockX() + 0.5, cell.getBlockY(), cell.getBlockZ() + 0.5);
    }

    /** Three knocks from inside the rock behind the piece, for these players alone. */
    private void knocks(Location at, List<Player> hear, float volume) {
        // the wall is behind the piece: against the way it faces
        double yaw = Math.toRadians(at.getYaw());
        Location inRock = centre(at).add(Math.sin(yaw) * 1.6, 0.8, -Math.cos(yaw) * 1.6);
        for (int n = 0; n < 3; n++) {
            Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
                for (Player player : hear) {
                    if (player.isOnline() && player.getWorld().equals(inRock.getWorld())) {
                        player.playSound(inRock, Sound.BLOCK_DEEPSLATE_HIT, SoundCategory.AMBIENT, volume, 0.55f);
                    }
                }
            }, n * 7L);
        }
    }

    private Entity[] spawn(int index, Location cell) {
        Piece piece = PIECES[index];
        Location mid = centre(cell);
        World world = cell.getWorld();
        ItemDisplay prop = world.spawn(mid.clone().add(0, 0.5, 0), ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
            item.editMeta(meta -> meta.setCustomModelData(piece.cmd()));
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(new Vector3f(),
                    new Quaternionf().rotateY((float) Math.toRadians(-cell.getYaw())), new Vector3f(1f, 1f, 1f), new Quaternionf()));
            d.setViewRange(0.6f);
            d.setShadowRadius(0f);
            d.setBrightness(new Display.Brightness(9, 9));
        });
        // a note hangs at eye height on the wall behind the cell's middle, the other pieces lie on the floor
        double yaw = Math.toRadians(cell.getYaw());
        Location hit = piece.note() ? mid.clone().add(Math.sin(yaw) * 0.3, 1.2, -Math.cos(yaw) * 0.3) : mid;
        Interaction box = world.spawn(hit, Interaction.class, i -> {
            i.setPersistent(false);
            i.addScoreboardTag(TAG);
            i.addScoreboardTag(TAG + "_" + index);
            i.setInteractionWidth(piece.note() ? 0.7f : 0.9f);
            i.setInteractionHeight(piece.note() ? 0.8f : 0.7f);
            i.setResponsive(true);
        });
        return new Entity[] {prop, box};
    }

    private static void remove(Entity[] piece) {
        for (Entity e : piece) {
            if (e != null) {
                e.remove();
            }
        }
    }

    void removeAll() {
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i) != null) {
                remove(shown.get(i));
                shown.set(i, null);
            }
        }
    }

    /** Right-click on a piece's box. True when it was one. */
    boolean click(Player player, Interaction clicked) {
        if (!clicked.getScoreboardTags().contains(TAG)) {
            return false;
        }
        int index = -1;
        for (String tag : clicked.getScoreboardTags()) {
            if (tag.startsWith(TAG + "_")) {
                try {
                    index = Integer.parseInt(tag.substring(TAG.length() + 1));
                } catch (NumberFormatException ignored) {
                    // not ours
                }
            }
        }
        if (index < 0 || index >= spots.size()) {
            return true;
        }
        MineProfiles.Profile profile = isle.profiles().of(player);
        boolean fresh = profile.claimMark(mark(index));
        if (fresh) {
            isle.profiles().markDirty();
        }
        int count = found(profile);
        int total = PIECES.length;
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        Piece piece = PIECES[index];
        player.playSound(clicked.getLocation(), piece.note() ? Sound.ITEM_BOOK_PAGE_TURN : Sound.ITEM_ARMOR_EQUIP_LEATHER,
                SoundCategory.PLAYERS, 0.8f, 0.9f);
        note(player, (german ? "Josts Spur " : "Jost's trail ") + count + "/" + total, german ? piece.de() : piece.en(), 240);
        if (!fresh || count < total) {
            return true;
        }
        // the last piece: the rock answers, a little later, so that the piece's own words are read first
        long coins = Math.max(0L, isle.plugin().getConfig().getLong("mine-scenes.miner.reward-coins", 400L));
        int xp = Math.max(0, isle.plugin().getConfig().getInt("mine-scenes.miner.reward-xp", 300));
        Location last = spots.get(total - 1);
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            if (!player.isOnline()) {
                return;
            }
            knocks(last, List.of(player), 0.9f);
        }, 70L);
        Bukkit.getScheduler().runTaskLater(isle.plugin(), () -> {
            if (!player.isOnline()) {
                return;
            }
            MineSkills.coins(player, coins);
            MineSkills.bonus(player, xp);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.6f, 1.2f);
            note(player, german ? "Es klopft zurück" : "Something knocks back", german
                    ? new String[] {"Dreimal, tief im Fels: Jost lebt.", "§6+" + coins + " Münzen §8· §b+" + xp + " Mining-EXP"}
                    : new String[] {"Three times, deep in the rock.", "Jost lives. §6+" + coins + " coins §8· §b+" + xp + " EXP"}, 260);
        }, 110L);
        return true;
    }

    /** A note of the HUD; the line over the hotbar where the pack's HUD is off. */
    private static void note(Player player, String title, String[] rows, int ticks) {
        boolean shown = false;
        try {
            LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();
            List<Component> lines = new ArrayList<>();
            for (String row : rows) {
                lines.add(legacy.deserialize("§7" + row));
            }
            shown = HudNotes.show(player, BarChrome.Icon.EYE, legacy.deserialize(title), NamedTextColor.GOLD, lines, ticks);
        } catch (RuntimeException | LinkageError ignored) {
            // an older Core: the line
        }
        if (!shown) {
            MineText.bar(player, "§6" + title + " §8· §7" + String.join(" ", rows));
        }
    }

    private int found(MineProfiles.Profile profile) {
        int n = 0;
        for (int i = 0; i < PIECES.length; i++) {
            if (profile.mark(mark(i)) > 0) {
                n++;
            }
        }
        return n;
    }

    /** DEV: put piece {@code n} (1-based) where the player stands, facing the way the player looks. */
    String place(Player player, int n) {
        if (n < 1 || n > PIECES.length) {
            return "§cPiece 1.." + PIECES.length + ".";
        }
        List<String> raw = new ArrayList<>(isle.plugin().getConfig().getStringList("mine-scenes.miner.spots"));
        while (raw.size() < PIECES.length) {
            raw.add(SPOTS[raw.size()]);
        }
        Location at = player.getLocation();
        int yaw = Math.round(at.getYaw() / 90f) * 90;
        String spot = at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ() + " " + yaw;
        raw.set(n - 1, spot);
        isle.plugin().getConfig().set("mine-scenes.miner.spots", raw);
        isle.plugin().saveConfig();
        load();
        return "§aJost's piece " + n + " §7at §f" + spot + "§7.";
    }

    String status(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        StringBuilder out = new StringBuilder("§7Jost's trail: §f" + found(profile) + "/" + PIECES.length + " §8(yours)");
        for (int i = 0; i < spots.size(); i++) {
            Location at = spots.get(i);
            out.append("\n§8 ").append(i + 1).append(". §f").append(at.getBlockX()).append(' ').append(at.getBlockY())
                    .append(' ').append(at.getBlockZ()).append(profile.mark(mark(i)) > 0 ? " §a✔" : " §7·")
                    .append(shown.get(i) != null ? " §8(up)" : "")
                    .append(at.isChunkLoaded() && !stands(at) ? " §cno free floor here" : "");
        }
        return out.toString();
    }
}
