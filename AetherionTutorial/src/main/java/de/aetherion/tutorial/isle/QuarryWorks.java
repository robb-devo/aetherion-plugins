package de.aetherion.tutorial.isle;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.tutorial.TutorialPlugin;
import de.aetherion.tutorial.Txt;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The quarry at work (Robb, 2026-12-01: "ein Custom-Prop-Modell für die Mine ... was sich vielleicht irgendwie cool
 * bewegt, vielleicht mit einem NPC, der da ein bisschen Arbeit vollbringt ... Vielleicht ist das auch eine kleine
 * Sidequest"). Dobb the miner hacks at the coal face deep in the adit, heaps the load into his tub, pushes it out
 * along the island's own track (the line {@code cart} in isle.json, laid by tools/isle/site_quarry.py), tips it into
 * the bunker under the crane and pulls the empty tub back in by its bar.
 *
 * <p>The tub sticks at the bend now and then. Somebody standing near can give it a shove (a click on it): it rolls on,
 * Dobb thanks them, and the first time he pays a few coins for it. If nobody helps, he puts his shoulder to it.
 *
 * <p>The tub and its load are item displays of the world props (pack: minecraft:turtle_scute 8412 / 8413), moved a
 * little every other tick with the client smoothing the way between (teleport interpolation); tipping is a
 * transformation the client turns smoothly. Nothing here exists unless somebody is near enough to see it, nothing is
 * saved with the world, and nothing changes a block.
 */
final class QuarryWorks implements Listener {

    static final String TAG = "ae_morningbell_works";
    private static final String LINE = "cart";
    private static final int CMD_CART = 8412;
    private static final int CMD_LOAD = 8413;
    private static final double SEE = 64.0;
    /** Blocks per tick: pushed full, pulled empty, rolling on after a shove. */
    private static final double PUSH = 0.075;
    private static final double PULL = 0.095;
    private static final double ROLL = 0.14;
    /** Along the line from the tub's middle to Dobb's feet, behind it (towards the adit). */
    private static final double GAP = 1.05;
    /** Where the tub waits to be loaded, measured along the line from the face. */
    private static final double LOAD_AT = 1.45;
    private static final int DIG_TICKS = 20 * 7;
    private static final int LOAD_TICKS = 20 * 3;
    private static final int TIP_TICKS = 36;
    private static final int STUCK_TICKS = 20 * 7;
    /** One loop in so many sticks at the bend (only when somebody is near). */
    private static final int STICK_EVERY = 3;
    /** The tub's front axle in model blocks from the model's middle: it tips about it. */
    private static final Vector3f PIVOT = new Vector3f(0f, (5.8f - 8f) / 16f, (12.4f - 8f) / 16f);
    private static final float TIP_ANGLE = (float) Math.toRadians(38.0);

    private enum Phase { DIG, LOAD, PUSH, STUCK, ROLL, TIP, PULL }

    private final TutorialPlugin plugin;
    private final Isle isle;
    private final List<double[]> line = new ArrayList<>();
    private final double[] along;
    private final double length;
    private final double stickAt;
    private final Set<UUID> thanked = new HashSet<>();

    private ItemDisplay tub;
    private ItemDisplay load;
    private Interaction handle;
    private Phase phase = Phase.DIG;
    private int timer = DIG_TICKS;
    private double at = LOAD_AT;
    private boolean stuckThisRound;
    private int loops;
    private int age;
    private UUID helper;

    QuarryWorks(TutorialPlugin plugin, Isle isle) {
        this.plugin = plugin;
        this.isle = isle;
        sweep();
        line.addAll(isle.marks().line(LINE));
        along = new double[line.size()];
        double run = 0.0;
        for (int i = 1; i < line.size(); i++) {
            run += Math.hypot(line.get(i)[0] - line.get(i - 1)[0], line.get(i)[2] - line.get(i - 1)[2]);
            along[i] = run;
        }
        length = run;
        // the middle of the bend: where the heading has turned half way
        double stick = length * 0.5;
        for (int i = 1; i < line.size() - 1; i++) {
            double[] a = line.get(i - 1);
            double[] b = line.get(i + 1);
            if (Math.abs(b[0] - a[0]) > 0.01 && Math.abs(b[2] - a[2]) > 0.01
                    && Math.abs(Math.abs(b[0] - a[0]) - Math.abs(b[2] - a[2])) < 0.08) {
                stick = along[i];
                break;
            }
        }
        stickAt = stick;
        if (line.size() < 8) {
            plugin.getLogger().info("The quarry has no cart line on this island (isle.json lines.cart): no works.");
        }
    }

    /** Leftovers of a crash or a reload: nothing of ours stands about ownerless. */
    private void sweep() {
        for (Entity entity : isle.world().getEntities()) {
            if (entity.getScoreboardTags().contains(TAG)) {
                entity.remove();
            }
        }
    }

    // ------------------------------------------------------------------ the line

    /** {x, y, z, dx, dz}: the point `s` blocks along the line and the way it runs there. */
    private double[] point(double s) {
        double t = Math.max(0.0, Math.min(length, s));
        int lo = 0;
        int hi = line.size() - 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (along[mid] <= t) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        double[] a = line.get(lo);
        double[] b = line.get(hi);
        double seg = Math.max(1e-6, along[hi] - along[lo]);
        double k = (t - along[lo]) / seg;
        double dx = (b[0] - a[0]) / seg;
        double dz = (b[2] - a[2]) / seg;
        return new double[] {a[0] + (b[0] - a[0]) * k, a[1], a[2] + (b[2] - a[2]) * k, dx, dz};
    }

    private Location place(double s, boolean facingOn) {
        double[] p = point(s);
        float yaw = (float) Math.toDegrees(Math.atan2(-p[3], p[4]));
        if (!facingOn) {
            yaw += 180f;
        }
        return new Location(isle.world(), p[0], p[1], p[2], yaw, 0f);
    }

    private double end() {
        return length - 0.3;
    }

    // ------------------------------------------------------------------ every tick

    void tick() {
        if (line.size() < 8 || !plugin.getConfig().getBoolean("isle.quarry-works", true)) {
            return;
        }
        age++;
        if (age % 20 == 1 || tub == null) {
            if (!watched()) {
                remove();
                return;
            }
        }
        if (tub == null || !tub.isValid()) {
            if (!spawn()) {
                return;
            }
        }
        switch (phase) {
            case DIG -> dig();
            case LOAD -> loadUp();
            case PUSH -> roll(PUSH, true);
            case STUCK -> stuck();
            case ROLL -> roll(ROLL, true);
            case TIP -> tip();
            case PULL -> roll(-PULL, false);
        }
    }

    private boolean watched() {
        Location middle = place(length * 0.5, true);
        if (!middle.isChunkLoaded()) {
            return false;
        }
        for (Player player : isle.world().getPlayers()) {
            if (player.getLocation().distanceSquared(middle) <= SEE * SEE) {
                return true;
            }
        }
        return false;
    }

    private void dig() {
        Location feet = place(at - GAP, false);
        boolean swing = timer % 14 == 0;
        if (age % 2 == 0 || swing) {
            isle.cast().move(Cast.DOBB, feet, swing);
        }
        if (swing) {
            World world = isle.world();
            Location face = feet.clone().add(feet.getDirection().multiply(1.1)).add(0, 1.0, 0);
            world.playSound(face, Sound.BLOCK_STONE_HIT, SoundCategory.BLOCKS, 0.7f, 0.75f + (timer % 3) * 0.1f);
            de.aetherion.core.api.Vfx.particle(world, Particle.BLOCK, face, 10, 0.25, 0.3, 0.1, 0.0, Material.COAL_ORE.createBlockData());
        }
        if (--timer <= 0) {
            phase = Phase.LOAD;
            timer = LOAD_TICKS;
            // he turns round to the tub
            isle.cast().move(Cast.DOBB, place(at - GAP, true), false);
        }
    }

    private void loadUp() {
        if (timer % 20 == 0) {
            isle.cast().move(Cast.DOBB, place(at - GAP, true), true);
            Location in = tub.getLocation().add(0, 0.9, 0);
            isle.world().playSound(in, Sound.BLOCK_GRAVEL_PLACE, SoundCategory.BLOCKS, 0.6f, 0.7f);
            de.aetherion.core.api.Vfx.particle(isle.world(), Particle.BLOCK, in, 8, 0.25, 0.1, 0.25, 0.0, Material.COAL_BLOCK.createBlockData());
        }
        if (--timer <= 0) {
            showLoad(true);
            phase = Phase.PUSH;
            stuckThisRound = false;
            loops++;
        }
    }

    /** Moves the tub `speed` blocks along the line (back when negative), Dobb behind it or ahead pulling. */
    private void roll(double speed, boolean out) {
        double before = at;
        if (out && phase == Phase.PUSH && !stuckThisRound && before < stickAt && before + speed >= stickAt
                && loops % Math.max(1, plugin.getConfig().getInt("isle.dobb-stick-every", STICK_EVERY)) == 0
                && somebodyFreeNear(tub.getLocation(), 12.0)) {
            at = stickAt;
            stuckThisRound = true;
            phase = Phase.STUCK;
            timer = STUCK_TICKS;
            helper = null;
            moveTub();
            plugin.getLogger().fine("[Morningbell] Dobb's cart sticks at the bend (loop " + loops + ")");
            isle.world().playSound(tub.getLocation(), Sound.BLOCK_CHAIN_HIT, SoundCategory.BLOCKS, 0.9f, 0.6f);
            bark("Stuck again! Give her a shove, would you? (Right-click the cart)",
                    "Klemmt schon wieder! Schieb mal mit an, ja? (Rechtsklick auf die Lore)");
            notice();
            return;
        }
        at = Math.max(LOAD_AT, Math.min(end(), at + speed));
        if (age % 2 == 0) {
            moveTub();
            isle.cast().move(Cast.DOBB, place(at - GAP, out), false);
            // the badge follows on the same beat as the body (its glide is two ticks long): every sixth tick it
            // jumped after him (Robb, 2026-12-01: Dobb's name tag stutters)
            isle.cast().rebadge(Cast.DOBB);
        }
        // the clack of the wheels over the joints
        if ((int) (before * 1.0) != (int) (at * 1.0)) {
            isle.world().playSound(tub.getLocation(), Sound.BLOCK_CHAIN_STEP, SoundCategory.BLOCKS, 0.35f,
                    out ? 0.7f : 0.9f);
        }
        if (out && at >= end()) {
            phase = Phase.TIP;
            timer = TIP_TICKS;
            moveTub();
            isle.cast().move(Cast.DOBB, place(at - GAP, true), true);
            isle.world().playSound(tub.getLocation(), Sound.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 0.8f, 0.6f);
        } else if (!out && at <= LOAD_AT) {
            phase = Phase.DIG;
            timer = DIG_TICKS;
            isle.cast().move(Cast.DOBB, place(at - GAP, false), false);
            isle.cast().rebadge(Cast.DOBB);
        }
    }

    private void stuck() {
        if (age % 10 == 0) {
            isle.cast().move(Cast.DOBB, place(at - GAP, true), age % 20 == 0);
        }
        if (helper != null) {
            phase = Phase.ROLL;
            return;
        }
        if (--timer <= 0) {
            // nobody came: he puts his shoulder to it himself
            isle.cast().move(Cast.DOBB, place(at - GAP, true), true);
            isle.world().playSound(tub.getLocation(), Sound.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 0.9f, 0.5f);
            phase = Phase.PUSH;
        }
    }

    private void tip() {
        if (timer == TIP_TICKS) {
            tilt(TIP_ANGLE, 10);
        } else if (timer == TIP_TICKS - 12) {
            // the load goes over the end into the bunker
            showLoad(false);
            Location spill = tub.getLocation().add(tub.getLocation().getDirection().multiply(0.9)).add(0, 0.6, 0);
            World world = isle.world();
            world.playSound(spill, Sound.BLOCK_GRAVEL_BREAK, SoundCategory.BLOCKS, 0.9f, 0.6f);
            world.playSound(spill, Sound.BLOCK_STONE_BREAK, SoundCategory.BLOCKS, 0.6f, 0.7f);
            de.aetherion.core.api.Vfx.particle(world, Particle.BLOCK, spill, 40, 0.35, 0.25, 0.35, 0.0, Material.COAL_BLOCK.createBlockData());
            de.aetherion.core.api.Vfx.particle(world, Particle.DUST_PLUME, spill, 6, 0.3, 0.1, 0.3, 0.01);
        } else if (timer == TIP_TICKS - 22) {
            tilt(0f, 10);
        }
        if (--timer <= 0) {
            phase = Phase.PULL;
            if (helper != null) {
                reward(helper);
                helper = null;
            }
        }
    }

    // ------------------------------------------------------------------ the shove

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onClick(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Interaction clicked) || !clicked.getScoreboardTags().contains(TAG)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (phase == Phase.STUCK && helper == null) {
            helper = player.getUniqueId();
            plugin.getLogger().info("[Morningbell] " + player.getName() + " gives Dobb's cart a shove");
            isle.world().playSound(tub.getLocation(), Sound.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 1.0f, 0.55f);
            isle.world().playSound(tub.getLocation(), Sound.BLOCK_CHAIN_BREAK, SoundCategory.BLOCKS, 0.6f, 0.8f);
            say(player, Txt.t(player, "Ha! There she goes. Thank you, {player}!",
                    "Ha! Da rollt sie. Danke dir, {player}!"));
            return;
        }
        if (phase == Phase.PUSH || phase == Phase.PULL || phase == Phase.ROLL) {
            player.sendActionBar(Txt.t(player, "§7Dobb's got her. §8(She only sticks at the bend.)",
                    "§7Dobb hat sie im Griff. §8(Sie klemmt nur an der Kurve.)"));
        }
    }

    private void reward(UUID who) {
        Player player = org.bukkit.Bukkit.getPlayer(who);
        if (player == null || !player.isOnline()) {
            return;
        }
        // once per player: in the tutorial file for those in the lessons, for this run of the server for visitors
        if (!thanked.add(who)) {
            return;
        }
        de.aetherion.tutorial.TutorialStore.Entry entry = isle.director().free(player) ? null
                : plugin.store().get(player.getUniqueId());
        if (entry != null) {
            if (!entry.flags.add("dobb:shove")) {
                return;
            }
            plugin.store().save(player.getUniqueId(), entry);
        }
        CoinAccess coins = AetherServices.coins();
        int pay = Math.max(0, plugin.getConfig().getInt("isle.dobb-thanks-coins", 25));
        plugin.getLogger().info("[Morningbell] Dobb thanks " + player.getName() + (coins == null ? " (no coins here)" : ": " + pay + " coins"));
        if (coins != null && pay > 0) {
            try {
                coins.add(player, pay);
            } catch (RuntimeException ignored) {
                // no coins on this server: the thanks stay words
            }
            Txt.actionBar(player, Txt.t(player, "§6+" + pay + " coins §7from Dobb, for the shove",
                    "§6+" + pay + " Coins §7von Dobb, fürs Anschieben"));
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.1f);
    }

    private void say(Player player, String line) {
        TalkAccess talk = AetherServices.talk();
        if (talk != null) {
            try {
                talk.say(player, "morningbell_" + Cast.DOBB, line);
                return;
            } catch (RuntimeException ignored) {
                // falls back to chat
            }
        }
        Spoken.line(player, "§fDobb§7: " + line);
    }

    /** Something to do at Dobb: the gold "!" beside his name and the soft call from where he stands. */
    private void notice() {
        TalkAccess talk = AetherServices.talk();
        if (talk == null) {
            return;
        }
        List<Player> near = new ArrayList<>();
        for (Player player : isle.world().getPlayers()) {
            if (player.getLocation().distanceSquared(tub.getLocation()) <= 32 * 32) {
                near.add(player);
            }
        }
        try {
            talk.notice("morningbell_" + Cast.DOBB, near);
        } catch (RuntimeException | LinkageError ignored) {
            // an older Quests: the bark alone
        }
    }

    /** A call over his shoulder to everybody near enough to hear it, in their language. */
    private void bark(String en, String de) {
        TalkAccess talk = AetherServices.talk();
        List<Player> near = new ArrayList<>();
        for (Player player : isle.world().getPlayers()) {
            if (player.getLocation().distanceSquared(tub.getLocation()) <= 14 * 14) {
                near.add(player);
            }
        }
        for (Player player : near) {
            String line = Txt.t(player, en, de);
            if (talk != null) {
                try {
                    talk.bark("morningbell_" + Cast.DOBB, line, List.of(player), 80);
                    continue;
                } catch (RuntimeException ex) {
                    // the caption plate then
                }
            }
            // never "Dobb: line" in the action bar: the caption plate sets the name as its label
            Spoken.line(player, "§fDobb", line);
        }
    }

    /**
     * Somebody close who has a hand free for the cart: a newcomer in the middle of Grett's lesson is not asked (the
     * stuck cart pulled the eye away from the pit and the iron; the review of 2026-12-13, V16).
     */
    private boolean somebodyFreeNear(Location at, double reach) {
        for (Player player : isle.world().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= reach * reach && !isle.director().quarryBusy(player)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ the tub

    private static ItemStack model(int cmd) {
        ItemStack item = new ItemStack(Material.TURTLE_SCUTE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            item.setItemMeta(meta);
        }
        return item;
    }

    private Transformation pose(float angle) {
        // turned forward about the front axle: the translation keeps the axle where it was
        Quaternionf tipQ = new Quaternionf().rotateX(angle);
        Vector3f moved = tipQ.transform(new Vector3f(PIVOT));
        Vector3f shift = new Vector3f(PIVOT).sub(moved).add(0f, 0.5f, 0f);
        Quaternionf flip = new Quaternionf().rotateY((float) Math.PI);
        return new Transformation(shift, tipQ, new Vector3f(1f, 1f, 1f), flip);
    }

    private boolean spawn() {
        Location at0 = place(at, true);
        if (!at0.isChunkLoaded()) {
            return false;
        }
        try {
            tub = isle.world().spawn(at0, ItemDisplay.class, d -> dress(d, CMD_CART));
            load = isle.world().spawn(at0, ItemDisplay.class, d -> dress(d, CMD_LOAD));
            handle = isle.world().spawn(at0.clone().add(0, 0.05, 0), Interaction.class, i -> {
                i.setPersistent(false);
                i.addScoreboardTag(TAG);
                i.addScoreboardTag("NPC");
                i.setInteractionWidth(1.1f);
                i.setInteractionHeight(1.0f);
                i.setResponsive(true);
            });
        } catch (RuntimeException ex) {
            remove();
            return false;
        }
        boolean full = phase == Phase.PUSH || phase == Phase.STUCK || phase == Phase.ROLL
                || (phase == Phase.TIP && timer > TIP_TICKS - 12);
        showLoad(full);
        isle.cast().turnToPlayers(Cast.DOBB, false);
        return true;
    }

    private void dress(ItemDisplay d, int cmd) {
        d.setPersistent(false);
        d.addScoreboardTag(TAG);
        d.setItemStack(model(cmd));
        d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
        d.setBillboard(Display.Billboard.FIXED);
        d.setViewRange(1.2f);
        d.setShadowRadius(0.45f);
        d.setShadowStrength(0.6f);
        d.setTeleportDuration(2);
        d.setTransformation(pose(0f));
    }

    private void showLoad(boolean full) {
        if (load != null && load.isValid()) {
            load.setItemStack(full ? model(CMD_LOAD) : new ItemStack(Material.AIR));
        }
    }

    private void moveTub() {
        Location to = place(at, true);
        for (ItemDisplay d : new ItemDisplay[] {tub, load}) {
            if (d != null && d.isValid()) {
                d.teleport(to);
            }
        }
        if (handle != null && handle.isValid()) {
            handle.teleport(to.clone().add(0, 0.05, 0));
        }
    }

    private void tilt(float angle, int ticks) {
        for (ItemDisplay d : new ItemDisplay[] {tub, load}) {
            if (d != null && d.isValid()) {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(ticks);
                d.setTransformation(pose(angle));
            }
        }
    }

    private void remove() {
        for (Entity e : new Entity[] {tub, load, handle}) {
            if (e != null) {
                e.remove();
            }
        }
        tub = null;
        load = null;
        handle = null;
    }

    void clear() {
        remove();
        sweep();
    }
}
