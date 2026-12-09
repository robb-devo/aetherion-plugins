package de.aetherion.mining.isle;

import de.aetherion.core.api.Vfx;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Old Wick's lost lamps: seven of his lanterns went missing in the last rockfall and lie about the isle on their side
 * in quiet corners (the North Pit, Crown Lookout, Tinker's End, Sunder Cut, West Hollow, by the Hearth, down by the
 * Last Lamp). Come within a dozen blocks of one you haven't found and it glints for you alone; right-click it and it
 * counts (marks {@code lamp_1..7} on the mine profile). All seven: coins and a word from Wick. The lamps are display
 * props (pack lantern, minecraft:turtle_scute 8406), up only while somebody is near; spots in
 * {@code mine-scenes.lamps.spots}.
 */
final class LostLamps {

    static final String TAG = "ae_mine_lostlamp";
    private static final int CMD_LANTERN = 8406;
    private static final double SHOW = 28.0;
    private static final double HINT = 12.0;

    private final MineIsle isle;
    private final List<Location> spots = new ArrayList<>();
    private final List<Entity[]> shown = new ArrayList<>();
    private int age;

    LostLamps(MineIsle isle) {
        this.isle = isle;
    }

    void load() {
        removeAll();
        spots.clear();
        shown.clear();
        for (String raw : isle.plugin().getConfig().getStringList("mine-scenes.lamps.spots")) {
            Location at = MineWorld.point(isle.plugin(), raw);
            if (at != null) {
                spots.add(at);
                shown.add(null);
            }
        }
    }

    int size() {
        return spots.size();
    }

    static String mark(int index) {
        return "lamp_" + (index + 1);
    }

    /** Every 20 ticks. */
    void tick() {
        age++;
        for (int i = 0; i < spots.size(); i++) {
            Location at = spots.get(i);
            Entity[] lamp = shown.get(i);
            boolean near = false;
            List<Player> hint = new ArrayList<>();
            for (Player player : at.getWorld().getPlayers()) {
                double d = player.getLocation().distanceSquared(at);
                if (d <= SHOW * SHOW) {
                    near = true;
                    if (d <= HINT * HINT && isle.profiles().of(player).mark(mark(i)) == 0) {
                        hint.add(player);
                    }
                }
            }
            if (!near) {
                if (lamp != null) {
                    remove(lamp);
                    shown.set(i, null);
                }
                continue;
            }
            if (lamp == null || !lamp[0].isValid()) {
                if (lamp != null) {
                    remove(lamp);
                }
                lamp = spawn(i, at);
                shown.set(i, lamp);
                if (lamp == null) {
                    continue;
                }
            }
            if (age % 2 == 0) {
                Location glow = at.clone().add(0.5, 0.35, 0.5);
                for (Player player : hint) {
                    Vfx.only(player, () -> Vfx.motes(glow, Vfx.GOLD, 2, 0.2, new Vector(0, 0.7, 0), 22));
                    if (age % 6 == 0) {
                        player.playSound(glow, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.AMBIENT, 0.3f, 1.7f);
                    }
                }
            }
        }
    }

    private static ItemStack lantern() {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(CMD_LANTERN);
            item.setItemMeta(meta);
        }
        return item;
    }

    private Entity[] spawn(int index, Location cell) {
        if (!cell.isChunkLoaded()) {
            return null;
        }
        Location mid = new Location(cell.getWorld(), cell.getBlockX() + 0.5, cell.getY(), cell.getBlockZ() + 0.5,
                (index * 47) % 360, 0f);
        try {
            // fallen on its side in the rubble
            Quaternionf lie = new Quaternionf().rotateZ((float) Math.toRadians(78));
            ItemDisplay lamp = cell.getWorld().spawn(mid, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setItemStack(lantern());
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setBillboard(Display.Billboard.FIXED);
                d.setViewRange(0.6f);
                d.setShadowRadius(0f);
                d.setTransformation(new Transformation(new Vector3f(0f, 0.24f, 0f), lie,
                        new Vector3f(0.75f, 0.75f, 0.75f), new Quaternionf().rotateY((float) Math.PI)));
            });
            Interaction box = cell.getWorld().spawn(mid, Interaction.class, i -> {
                i.setPersistent(false);
                i.addScoreboardTag(TAG);
                i.addScoreboardTag(TAG + "_" + index);
                i.setInteractionWidth(0.8f);
                i.setInteractionHeight(0.6f);
                i.setResponsive(true);
            });
            return new Entity[] {lamp, box};
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static void remove(Entity[] lamp) {
        for (Entity e : lamp) {
            if (e != null) {
                e.remove();
            }
        }
    }

    void removeAll() {
        for (Entity[] lamp : shown) {
            if (lamp != null) {
                remove(lamp);
            }
        }
        for (int i = 0; i < shown.size(); i++) {
            shown.set(i, null);
        }
    }

    /** Right-click on a lamp's box. True when it was one. */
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
        int total = spots.size();
        if (!profile.claimMark(mark(index))) {
            MineText.bar(player, MineLesson.t(player, "§7You found this one already. §8(" + found(profile) + "/" + total + ")",
                    "§7Die hast du schon gefunden. §8(" + found(profile) + "/" + total + ")"));
            return true;
        }
        isle.profiles().markDirty();
        int count = found(profile);
        Location at = clicked.getLocation().add(0, 0.3, 0);
        player.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.8f, 1.2f);
        player.playSound(at, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.6f, 1.0f);
        Vfx.only(player, () -> Vfx.burst(at, Vfx.GOLD, 0.9, 12));
        if (count < total) {
            MineText.bar(player, MineLesson.t(player,
                    "§eOld Wick's lost lamp §f" + count + "/" + total + " §8· §7he lost " + total + " in the last rockfall",
                    "§eOld Wicks verlorene Lampe §f" + count + "/" + total + " §8· §7er hat " + total + " beim letzten Steinschlag verloren"));
            return true;
        }
        long coins = Math.max(0L, isle.plugin().getConfig().getLong("mine-scenes.lamps.reward-coins", 150L));
        MineSkills.coins(player, coins);
        MineText.bar(player, MineLesson.t(player, "§eAll " + total + " of Old Wick's lamps! §6+" + coins + " coins",
                "§eAlle " + total + " Lampen von Old Wick! §6+" + coins + " Münzen"));
        isle.cast().say(player, MineRole.LAMPWARDEN, MineLesson.t(player,
                "Every one of my lamps, back in the light. You've a lampwarden's eye, " + player.getName() + ".",
                "Jede einzelne meiner Lampen, wieder im Licht. Du hast das Auge eines Lampenwärters, " + player.getName() + "."));
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.6f, 1.2f);
        return true;
    }

    private int found(MineProfiles.Profile profile) {
        int n = 0;
        for (int i = 0; i < spots.size(); i++) {
            if (profile.mark(mark(i)) > 0) {
                n++;
            }
        }
        return n;
    }

    /** DEV: put lamp {@code n} (1-based) where the player stands. */
    String place(Player player, int n) {
        List<String> raw = new ArrayList<>(isle.plugin().getConfig().getStringList("mine-scenes.lamps.spots"));
        if (n < 1 || n > raw.size() + 1) {
            return "§cLamp 1.." + (raw.size() + 1) + ".";
        }
        Location at = player.getLocation();
        String spot = at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ();
        if (n == raw.size() + 1) {
            raw.add(spot);
        } else {
            raw.set(n - 1, spot);
        }
        isle.plugin().getConfig().set("mine-scenes.lamps.spots", raw);
        isle.plugin().saveConfig();
        load();
        return "§aLamp " + n + " §7at §f" + spot + "§7.";
    }

    String status(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        StringBuilder out = new StringBuilder("§7Lost lamps: §f" + found(profile) + "/" + spots.size() + " §8(yours)");
        for (int i = 0; i < spots.size(); i++) {
            Location at = spots.get(i);
            out.append("\n§8 ").append(i + 1).append(". §f").append(at.getBlockX()).append(' ').append(at.getBlockY())
                    .append(' ').append(at.getBlockZ()).append(profile.mark(mark(i)) > 0 ? " §a✔" : " §7·")
                    .append(shown.get(i) != null ? " §8(up)" : "");
        }
        return out.toString();
    }
}
