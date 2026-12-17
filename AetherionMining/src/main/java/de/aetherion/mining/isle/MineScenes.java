package de.aetherion.mining.isle;

import de.aetherion.core.npc.FancyBody;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * The isle at work (Robb, 2026-12-03: the Mining Isle should be as nice as the tutorial, "gern, noch besser", with
 * characters like Dobb). Owns the scenes that are not part of the menus and loops: Kip's ore line ({@link KipLine}),
 * the crew at the faces ({@link MineCrew}), the missing miner's trail ({@link LostMiner}), the rats
 * ({@link MineRats}) and the sounds of the place (drips in the cistern, the forge crackling,
 * somebody's pick far off in the Great Works). Everything here is config ({@code mine-scenes}), switched off with
 * {@code mine-scenes.enabled: false}, and moved in-game with {@code /mineisle dev scene:<id>:here}.
 */
final class MineScenes implements Listener {

    private record Emitter(Location at, String sound, float volume, double radius, int every, float pitch) {
    }

    private final MineIsle isle;
    private final SceneBody kipBody;
    private final KipLine kip;
    private final MineCrew crew;
    private final TunnelCrew tunnel;
    private final LostLamps lamps;
    private final LostMiner miner;
    private final MineRats rats;
    private final List<Emitter> emitters = new ArrayList<>();
    private final List<Integer> nextSound = new ArrayList<>();
    private final Set<String> failed = new HashSet<>();
    private boolean routed;
    private boolean on;
    private BukkitTask task;
    private int age;

    MineScenes(MineIsle isle) {
        this.isle = isle;
        this.kipBody = new SceneBody(isle, "kip", "Kip", "§6", "mine_kip", false, Material.MINECART, "root_cellar");
        this.kip = new KipLine(isle, kipBody);
        this.crew = new MineCrew(isle);
        this.tunnel = new TunnelCrew(isle);
        this.lamps = new LostLamps(isle);
        this.miner = new LostMiner(isle);
        this.rats = new MineRats(isle);
    }

    void start() {
        sweep();
        FancyBody.removeAll(SceneBody.PREFIX);
        load();
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 60L, 1L);
    }

    private void load() {
        on = isle.plugin().getConfig().getBoolean("mine-scenes.enabled", true) && MineWorld.world(isle.plugin()) != null;
        failed.clear();
        kip.removeAll();
        boolean line = on && kip.load();
        if (!line) {
            kipBody.remove();
        }
        crew.load();
        if (on) {
            tunnel.load();
        } else {
            tunnel.shutdown();
        }
        lamps.load();
        miner.load();
        rats.load();
        if (on) {
            // read by the deploy's start check: what of the deep mine's small life stands on this server
            isle.plugin().getLogger().info("[Proof] mine scenes: Jost's trail " + miner.size() + " pieces, rats at "
                    + rats.size() + " places" + (MineWorld.pillarIsle(isle.plugin()) ? "" : " (no pillar isle here)"));
        }
        emitters.clear();
        nextSound.clear();
        if (!on) {
            crew.shutdown();
            lamps.removeAll();
            miner.removeAll();
            rats.removeAll();
            return;
        }
        for (String raw : isle.plugin().getConfig().getStringList("mine-scenes.ambience")) {
            String[] part = raw.trim().split("\\s+");
            if (part.length < 7) {
                continue;
            }
            Location at = MineWorld.point(isle.plugin(), part[0] + " " + part[1] + " " + part[2]);
            try {
                if (at != null) {
                    emitters.add(new Emitter(at, part[3], Float.parseFloat(part[4]), Double.parseDouble(part[5]),
                            Math.max(1, Integer.parseInt(part[6])), part.length > 7 ? Float.parseFloat(part[7]) : 1.0f));
                    nextSound.add(ThreadLocalRandom.current().nextInt(1, 10));
                }
            } catch (NumberFormatException ignored) {
                // a bad line never blocks the rest
            }
        }
    }

    void reload() {
        load();
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        kip.removeAll();
        lamps.removeAll();
        miner.removeAll();
        rats.removeAll();
        sweep();
        kipBody.remove();
        crew.shutdown();
        tunnel.shutdown();
    }

    /** Leftovers of a crash or a reload: nothing of ours stands about ownerless. */
    private void sweep() {
        World world = MineWorld.world(isle.plugin());
        if (world == null) {
            return;
        }
        for (org.bukkit.entity.Entity entity : world.getEntities()) {
            if (entity.getScoreboardTags().contains(KipLine.TAG) || entity.getScoreboardTags().contains(LostLamps.TAG)
                    || entity.getScoreboardTags().contains(TunnelCrew.TAG) || entity.getScoreboardTags().contains(LostMiner.TAG)
                    || entity.getScoreboardTags().contains(MineRats.TAG) || entity.getScoreboardTags().contains(MineCrew.TAG)) {
                entity.remove();
            }
        }
    }

    private void tick() {
        if (!on) {
            return;
        }
        age++;
        if (age % 100 == 1) {
            safely("bodies", this::ensureBodies);
        }
        safely("kip", kip::tick);
        if (age % 2 == 0) {
            safely("crew", crew::tick);
        } else {
            safely("rats", rats::tick);
        }
        if (age % 20 == 15) {
            safely("miner", miner::tick);
        }
        if (age % 20 == 0) {
            safely("ambience", this::ambience);
        }
        if (age % 20 == 10) {
            safely("lamps", lamps::tick);
        }
        if (age % 20 == 5) {
            safely("tunnel", tunnel::tick);
        }
    }

    /** One scene that throws never stops the others, and the log hears about it once, not every tick. */
    private void safely(String step, Runnable run) {
        try {
            run.run();
        } catch (RuntimeException | LinkageError error) {
            if (failed.add(step)) {
                isle.plugin().getLogger().log(Level.WARNING, "Mine scenes: " + step + " failed (logged once until reload)", error);
            }
        }
    }

    private void ensureBodies() {
        if (!FancyBody.available()) {
            return;
        }
        if (!routed) {
            FancyBody.onClick(isle.plugin(), SceneBody.PREFIX, (player, name, left) -> {
                if (!left) {
                    click(player, name);
                }
            });
            routed = true;
        }
        Location home = kip.home();
        if (home != null) {
            kipBody.ensure(home, new org.bukkit.inventory.ItemStack(Material.IRON_PICKAXE));
        }
        crew.ensure();
    }

    private void click(Player player, String body) {
        if (player == null || body == null) {
            return;
        }
        if (kipBody.body().equalsIgnoreCase(body)) {
            kip.talk(player);
            return;
        }
        if (!crew.click(player, body)) {
            tunnel.click(player, body);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Interaction clicked)) {
            return;
        }
        boolean line = clicked.getScoreboardTags().contains(KipLine.TAG);
        boolean lamp = clicked.getScoreboardTags().contains(LostLamps.TAG);
        boolean jost = clicked.getScoreboardTags().contains(LostMiner.TAG);
        if (!line && !lamp && !jost) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (line) {
            kip.click(event.getPlayer(), clicked);
        } else if (jost) {
            miner.click(event.getPlayer(), clicked);
        } else {
            lamps.click(event.getPlayer(), clicked);
        }
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player player
                && event.getDismounted().getScoreboardTags().contains(KipLine.TAG)) {
            kip.leftSeat(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        kip.forget(event.getPlayer().getUniqueId());
        crew.forget(event.getPlayer().getUniqueId());
    }

    /** Once a second: each sound of the place plays now and then for whoever is near it. */
    private void ambience() {
        for (int i = 0; i < emitters.size(); i++) {
            int left = nextSound.get(i) - 1;
            Emitter emitter = emitters.get(i);
            if (left > 0) {
                nextSound.set(i, left);
                continue;
            }
            ThreadLocalRandom random = ThreadLocalRandom.current();
            nextSound.set(i, Math.max(1, (int) Math.round(emitter.every() * random.nextDouble(0.6, 1.4))));
            World world = emitter.at().getWorld();
            boolean heard = false;
            for (Player player : world.getPlayers()) {
                if (player.getLocation().distanceSquared(emitter.at()) <= emitter.radius() * emitter.radius()) {
                    heard = true;
                    break;
                }
            }
            if (!heard) {
                continue;
            }
            Location at = emitter.at().clone().add(random.nextDouble(-2.5, 2.5), random.nextDouble(-1.0, 1.5),
                    random.nextDouble(-2.5, 2.5));
            world.playSound(at, emitter.sound(), SoundCategory.AMBIENT, emitter.volume(),
                    emitter.pitch() + (float) random.nextDouble(-0.08, 0.08));
        }
    }

    // ------------------------------------------------------------------ DEV

    /**
     * {@code scene:status}, {@code scene:reload}, {@code scene:<kip|bors|edda|jory|pip|marta|hanne|...>:here} (where you
     * stand), {@code scene:<id>:run} (the far end of a hauler's run, the cart a shoveller fills), {@code
     * scene:lamp:<n>:here}, {@code scene:jost:<n>}.
     */
    String dev(Player player, String verb, String arg) {
        if (verb == null || verb.isBlank() || verb.equals("status")) {
            return "§7Scenes: " + (on ? "§aon" : "§coff") + "\n" + kip.status() + "\n" + crew.status()
                    + "\n" + tunnel.dev("status", null) + "\n§7Sounds: §f" + emitters.size() + "\n" + lamps.status(player)
                    + "\n" + miner.status(player) + "\n" + rats.status();
        }
        if (verb.equals("jost")) {
            try {
                return miner.place(player, Integer.parseInt(arg.split(":")[0]));
            } catch (NumberFormatException | NullPointerException ex) {
                return "§7/mineisle dev scene:jost:<n> §8(puts piece n of Jost's trail where you stand, facing your way)";
            }
        }
        if (verb.equals("lamp")) {
            String[] part = arg.split(":");
            try {
                return lamps.place(player, Integer.parseInt(part[0]));
            } catch (NumberFormatException ex) {
                return "§7/mineisle dev scene:lamp:<n>:here §8(puts lost lamp n where you stand)";
            }
        }
        if (verb.equals("crew")) {
            String[] part = arg == null ? new String[0] : arg.split(":");
            return tunnel.dev(part.length > 0 ? part[0] : "status", part.length > 1 ? part[1] : null);
        }
        if (verb.equals("reload")) {
            isle.plugin().reloadConfig();
            load();
            return "§aScenes reloaded from config.";
        }
        String id = verb.toLowerCase(Locale.ROOT);
        boolean run = "run".equals(arg) && MineCrew.isMember(id);
        if (!"here".equals(arg) && !run) {
            return "§7/mineisle dev scene:<kip|" + MineCrew.ids() + ">:here §8(sets their spot where you stand, facing your way)"
                    + "\n§7/mineisle dev scene:<id>:run §8(a hauler's far end, or the cart a shoveller fills: where you stand)";
        }
        Location at = player.getLocation();
        String spot = MineText.num(Math.round(at.getX() * 10) / 10.0) + " " + MineText.num(Math.round(at.getY() * 10) / 10.0)
                + " " + MineText.num(Math.round(at.getZ() * 10) / 10.0) + " " + Math.round(at.getYaw());
        String path;
        if (run) {
            path = "mine-scenes.crew-run." + id;
        } else if (id.equals("kip")) {
            path = "mine-scenes.kip.dig";
        } else if (MineCrew.isMember(id)) {
            path = "mine-scenes.crew." + id;
        } else {
            return "§cNo scene NPC called " + verb + ".";
        }
        isle.plugin().getConfig().set(path, spot);
        isle.plugin().saveConfig();
        load();
        return "§a" + path + " §7= §f" + spot + (id.equals("kip") ? " §8(the track stays where it is)" : "");
    }
}
