package de.aetherion.pit.hub;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.Vfx;
import de.aetherion.pit.AetherionPit;
import de.aetherion.pit.hub.HubTrails.Trail;
import de.aetherion.pit.hub.fx.HubFx;
import de.aetherion.pit.hub.fx.HubVfx;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The outfitter's stall (round 5, 2026-11-28): a shop without a chest menu. Its wares stand on the counter. Look at
 * one and a small panel tells you what it is and what it costs; click it to buy it, to put it on, or to take it
 * off. The panel has the look of the network's talk bubbles and only you see yours.
 *
 * <pre>
 * stall:
 *   world: world
 *   yaw: 0.0                                   # the wares look this way, towards the customers
 *   wares: [[x, y, z], ...]                    # where the six wares stand (on the counter top)
 * </pre>
 */
public final class HubStall implements Listener {

    public static final String TAG = "ae_hub_stall";
    private static final double REACH = 4.6;
    private static final double NEAR = 7.0;

    private final AetherionPit plugin;
    private World world;
    private float yaw;
    private final List<Ware> wares = new ArrayList<>();
    private final Map<UUID, Focus> focus = new HashMap<>();
    private final Map<UUID, Long> greeted = new HashMap<>();
    private Location middle;
    private int step;

    private final class Ware {
        final Trail trail;
        final Location at;            // on the counter top
        final List<Entity> parts = new ArrayList<>();
        Interaction hit;
        Display icon;

        Ware(Trail trail, Location at) {
            this.trail = trail;
            this.at = at;
        }

        boolean alive() {
            if (hit == null || !hit.isValid() || parts.isEmpty()) {
                return false;
            }
            for (Entity e : parts) {
                if (!e.isValid()) {
                    return false;
                }
            }
            return true;
        }

        void remove() {
            for (Entity e : parts) {
                if (e.isValid()) {
                    e.remove();
                }
            }
            parts.clear();
            if (hit != null && hit.isValid()) {
                hit.remove();
            }
            hit = null;
            icon = null;
        }

        Location centre() {
            return at.clone().add(0, 0.42, 0);
        }

        void spawn() {
            remove();
            World w = at.getWorld();
            Quaternionf face = HubModels.face(yaw);
            // a little stone foot
            BlockDisplay foot = w.spawn(at, BlockDisplay.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setBlock(Material.POLISHED_ANDESITE.createBlockData());
                d.setViewRange(0.6f);
                d.setTransformation(new Transformation(new Vector3f(-0.17f, 0f, -0.17f), new Quaternionf(),
                        new Vector3f(0.34f, 0.07f, 0.34f), new Quaternionf()));
            });
            parts.add(foot);
            if (trail == Trail.DUCKLING) {
                ItemDisplay duck = w.spawn(at, ItemDisplay.class, d -> {
                    d.setPersistent(false);
                    d.addScoreboardTag(TAG);
                    d.setItemStack(HubModels.item(HubModels.DUCKLING));
                    d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                    d.setBrightness(new Display.Brightness(14, 15));
                    d.setViewRange(0.6f);
                    d.setTransformation(new Transformation(new Vector3f(0, 0.07f + 0.3f, 0), HubDecor.yawQ(yaw),
                            new Vector3f(0.6f, 0.6f, 0.6f), HubModels.flip()));
                });
                parts.add(duck);
                icon = duck;
            } else {
                // a sprite card, the same on both sides, standing still
                float s = 0.5f / HubVfx.GLYPH;
                for (int side = 0; side < 2; side++) {
                    Quaternionf rot = new Quaternionf(face).mul(side == 0 ? new Quaternionf() : new Quaternionf().rotateY((float) Math.PI));
                    TextDisplay card = HubFx.vfx() == null ? null : HubFx.vfx().hold(at, trail.glyph, trail.color(),
                            Display.Billboard.FIXED, new Transformation(new Vector3f(0, 0.14f + 0.25f - HubVfx.CENTRE_Y * s, 0), rot,
                                    new Vector3f(s, s, s), new Quaternionf()), 0.6f);
                    if (card != null) {
                        card.addScoreboardTag(TAG);
                        parts.add(card);
                        if (side == 0) {
                            icon = card;
                        }
                    }
                }
            }
            hit = w.spawn(at, Interaction.class, d -> {
                d.setPersistent(false);
                d.addScoreboardTag(TAG);
                d.setInteractionWidth(0.6f);
                d.setInteractionHeight(0.85f);
                d.setResponsive(true);
            });
        }
    }

    private static final class Focus {
        Ware ware;
        HubPanel panel;
    }

    public HubStall(AetherionPit plugin) {
        this.plugin = plugin;
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) {
                if (e.getScoreboardTags().contains(TAG) || e.getScoreboardTags().contains(HubPanel.TAG)) {
                    e.remove();
                }
            }
        }
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("stall");
        if (c == null) {
            return;
        }
        world = Bukkit.getWorld(c.getString("world", "world"));
        yaw = (float) c.getDouble("yaw", 0);
        List<?> spots = c.getList("wares");
        if (world == null || spots == null) {
            return;
        }
        Trail[] all = Trail.values();
        double sx = 0, sy = 0, sz = 0;
        for (int i = 0; i < spots.size() && i < all.length; i++) {
            if (spots.get(i) instanceof List<?> p && p.size() >= 3) {
                Location at = new Location(world, ((Number) p.get(0)).doubleValue(), ((Number) p.get(1)).doubleValue(),
                        ((Number) p.get(2)).doubleValue());
                wares.add(new Ware(all[i], at));
                sx += at.getX();
                sy += at.getY();
                sz += at.getZ();
            }
        }
        if (wares.isEmpty()) {
            return;
        }
        middle = new Location(world, sx / wares.size(), sy / wares.size(), sz / wares.size());
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 3L);
    }

    public boolean enabled() {
        return middle != null;
    }

    public Location middle() {
        return middle;
    }

    // ------------------------------------------------------------------ looking at the wares

    private void tick() {
        step++;
        if (!world.isChunkLoaded(middle.getBlockX() >> 4, middle.getBlockZ() >> 4)) {
            return;
        }
        if (step % 13 == 0) {
            for (Ware w : wares) {
                if (!w.alive()) {
                    w.spawn();
                }
            }
        }
        long now = System.currentTimeMillis();
        for (Player p : world.getPlayers()) {
            UUID id = p.getUniqueId();
            double d2 = p.getLocation().distanceSquared(middle);
            if (d2 > NEAR * NEAR) {
                drop(id);
                continue;
            }
            Long last = greeted.get(id);
            if (last == null || now - last > 90_000L) {
                greeted.put(id, now);
                boolean de = HubHolograms.german(p);
                int feathers = plugin.trails() == null ? 0 : plugin.trails().feathers(p);
                ActionBarLane.show(p, Component.text(de ? "Ausstatter  " : "Outfitter  ", HubPanel.GOLD, TextDecoration.BOLD)
                        .append(Component.text(de ? "Schau eine Ware an und klick sie an.  " : "Look at a ware and click it.  ",
                                TextColor.color(0xC9C2D6)))
                        .append(Component.text("✦ " + feathers, HubPanel.GOLD)));
            }
            Ware seen = lookedAt(p);
            Focus f = focus.get(id);
            if (seen == null) {
                if (f != null) {
                    drop(id);
                }
                continue;
            }
            if (f == null || f.ware != seen || f.panel == null || !f.panel.valid()) {
                drop(id);
                Focus nf = new Focus();
                nf.ware = seen;
                nf.panel = HubPanel.open(plugin, p, seen.at.clone().add(0, 1.0, 0), lines(p, seen.trail), accent(seen.trail), 0.5f);
                focus.put(id, nf);
                p.playSound(seen.at, Vfx.UI_CLICK, org.bukkit.SoundCategory.MASTER, 0.35f, 1.3f);
            }
        }
        // the wares breathe a little, so the counter does not look frozen
        if (step % 10 == 0) {
            for (int i = 0; i < wares.size(); i++) {
                Ware w = wares.get(i);
                if (w.alive() && step / 10 % wares.size() == i) {
                    HubFx.twinkle(w.centre().add(0, 0.2, 0), w.trail.color(), 1, 0.15);
                }
            }
        }
    }

    private Ware lookedAt(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        Ware best = null;
        double bestAngle = 0.17;
        for (Ware w : wares) {
            Vector to = w.centre().toVector().subtract(eye.toVector());
            double dist = to.length();
            if (dist > REACH || dist < 0.2) {
                continue;
            }
            double angle = dir.angle(to);
            // closer wares are bigger in view: allow a wider cone there
            double allowed = Math.min(0.42, 0.17 + 0.32 / dist);
            if (angle < allowed && angle < bestAngle + (allowed - 0.17)) {
                bestAngle = angle;
                best = w;
            }
        }
        return best;
    }

    private static TextColor accent(Trail t) {
        return TextColor.color(t.rgb);
    }

    private List<Component> lines(Player p, Trail t) {
        boolean de = HubHolograms.german(p);
        HubTrails trails = plugin.trails();
        boolean owned = trails.owns(p, t);
        boolean worn = trails.active(p) == t;
        int feathers = trails.feathers(p);
        List<Component> out = new ArrayList<>();
        out.add(Component.text(" " + t.name(de) + " ", accent(t), TextDecoration.BOLD));
        out.add(Component.text(" " + t.lore(de) + " ", HubPanel.MUTED));
        if (worn) {
            out.add(Component.text(de ? " ✔ Du trägst sie " : " ✔ You wear it ", HubPanel.READY));
            out.add(Component.text(de ? " Klick: ablegen " : " Click: take it off ", HubPanel.TEXT));
        } else if (owned) {
            out.add(Component.text(de ? " Gehört dir " : " Yours ", HubPanel.READY));
            out.add(Component.text(de ? " Klick: anlegen " : " Click: put it on ", HubPanel.TEXT));
        } else if (feathers >= t.price) {
            out.add(Component.text(" ✦ " + t.price + (de ? " Federn " : " feathers "), HubPanel.GOLD));
            out.add(Component.text(de ? " Klick: kaufen " : " Click: buy ", HubPanel.TEXT));
        } else {
            out.add(Component.text(" ✦ " + t.price + (de ? " Federn " : " feathers "), HubPanel.GOLD));
            out.add(Component.text(de ? " Dir fehlen noch " + (t.price - feathers) + " " : " " + (t.price - feathers) + " more to go ",
                    HubPanel.WARN));
        }
        out.add(Component.text(de ? " Du hast " + feathers + " Federn " : " You have " + feathers + " feathers ", HubPanel.FAINT));
        return out;
    }

    private void drop(UUID id) {
        Focus f = focus.remove(id);
        if (f != null && f.panel != null) {
            f.panel.close();
        }
    }

    // ------------------------------------------------------------------ clicking a ware

    private Ware byHit(Entity e) {
        for (Ware w : wares) {
            if (w.hit != null && w.hit.equals(e)) {
                return w;
            }
        }
        return null;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent event) {
        Ware w = byHit(event.getRightClicked());
        if (w != null) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND) {
                use(event.getPlayer(), w);
            }
        }
    }

    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent event) {
        Ware w = byHit(event.getAttacked());
        if (w != null) {
            event.setCancelled(true);
            use(event.getPlayer(), w);
        }
    }

    private void use(Player p, Ware w) {
        HubTrails trails = plugin.trails();
        if (trails == null) {
            return;
        }
        boolean de = HubHolograms.german(p);
        Trail t = w.trail;
        Location c = w.centre();
        if (trails.active(p) == t) {
            trails.wear(p, null);
            p.playSound(c, Vfx.UI_CLICK, org.bukkit.SoundCategory.MASTER, 0.6f, 0.9f);
        } else if (trails.owns(p, t)) {
            trails.wear(p, t);
            p.playSound(c, Vfx.UI_CONFIRM, org.bukkit.SoundCategory.MASTER, 0.7f, 1.1f);
            Vfx.burst(c, t.color(), 1.0, 10);
        } else if (trails.buy(p, t)) {
            trails.wear(p, t);
            p.playSound(c, Vfx.UI_CONFIRM, org.bukkit.SoundCategory.MASTER, 0.9f, 1.0f);
            HubFx.sound(p, c, HubFx.CHIME, 0.8f, 1.1f);
            Vfx.burst(c, t.color(), 1.6, 12);
            HubFx.stars(c, 5, HubFx.GOLD, 0.4);
            p.sendMessage(Component.text(" ✦ ", HubPanel.GOLD).append(Component.text((de ? "Gekauft und angelegt: " : "Bought and put on: ")
                    + t.name(de), TextColor.color(0xC9C2D6))));
        } else {
            p.playSound(c, Vfx.UI_DENY, org.bukkit.SoundCategory.MASTER, 0.7f, 1.0f);
            ActionBarLane.show(p, Component.text(de ? "Dafür fehlen dir noch " + (t.price - trails.feathers(p))
                    + " Federn. Der Himmelspfad und die Küken bringen welche."
                    : "You need " + (t.price - trails.feathers(p)) + " more feathers. The Sky Path and the ducklings pay them.",
                    HubPanel.WARN));
        }
        Focus f = focus.get(p.getUniqueId());
        if (f != null && f.panel != null && f.panel.valid() && f.ware == w) {
            f.panel.content(lines(p, t));
            f.panel.nudge();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        drop(event.getPlayer().getUniqueId());
        greeted.remove(event.getPlayer().getUniqueId());
    }

    public void removeAll() {
        for (UUID id : new ArrayList<>(focus.keySet())) {
            Focus f = focus.remove(id);
            if (f != null && f.panel != null) {
                f.panel.close();
            }
        }
        wares.forEach(Ware::remove);
    }
}
