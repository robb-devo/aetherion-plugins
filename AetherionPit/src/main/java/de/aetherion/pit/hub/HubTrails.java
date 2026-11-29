package de.aetherion.pit.hub;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.Vfx;
import de.aetherion.pit.AetherionPit;
import de.aetherion.pit.hub.fx.HubFx;
import de.aetherion.pit.hub.fx.HubVfx;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Feathers and trails (round 5, 2026-11-28). Feathers are the hub's small currency: the Sky Path and the lost
 * ducklings pay them. The outfitter ({@link HubStall}) trades them for trails: something that follows you around
 * the hub (petals, star dust, notes, hearts, two butterflies, a duckling). One trail is worn at a time.
 * Kept in plugins/AetherionPit/trails.yml.
 */
public final class HubTrails implements Listener {

    public static final String TAG = "ae_hub_trail";

    public enum Trail {
        PETALS(10, HubVfx.PETAL, 0xF8BBD0, "Blossom Trail", "Blütenspur",
                "Cherry petals fall where you walk.", "Kirschblüten fallen, wo du gehst."),
        STARDUST(20, HubVfx.STAR, 0xFFD86B, "Star Dust", "Sternenstaub",
                "Little stars twinkle behind you.", "Kleine Sterne funkeln hinter dir."),
        NOTES(30, HubVfx.NOTE, 0x8FD3FF, "Melody", "Melodie",
                "Notes rise from your steps.", "Aus deinen Schritten steigen Noten."),
        HEARTS(30, HubVfx.HEART, 0xFF7A9A, "Hearts", "Herzchen",
                "A heart now and then.", "Hin und wieder ein Herz."),
        BUTTERFLIES(45, HubVfx.BUTTERFLY, 0xC9A0FF, "Butterflies", "Schmetterlinge",
                "Two butterflies keep you company.", "Zwei Schmetterlinge begleiten dich."),
        DUCKLING(60, HubVfx.HEART, 0xFFD83B, "Duckling", "Entenküken",
                "A duckling waddles after you.", "Ein Küken watschelt dir hinterher.");

        public final int price;
        public final char glyph;
        public final int rgb;
        public final String en;
        public final String de;
        public final String loreEn;
        public final String loreDe;

        Trail(int price, char glyph, int rgb, String en, String de, String loreEn, String loreDe) {
            this.price = price;
            this.glyph = glyph;
            this.rgb = rgb;
            this.en = en;
            this.de = de;
            this.loreEn = loreEn;
            this.loreDe = loreDe;
        }

        public String name(boolean german) {
            return german ? de : en;
        }

        public String lore(boolean german) {
            return german ? loreDe : loreEn;
        }

        public Color color() {
            return Color.fromRGB(rgb);
        }
    }

    private static final class Account {
        String name = "?";
        int feathers;
        final Set<String> owned = new LinkedHashSet<>();
        String active = "";
    }

    private static final class Follow {
        Location last;
        int step;
        final List<Display> parts = new ArrayList<>();
        Trail kind;
    }

    private static final TextColor GOLD = TextColor.color(0xFFD86B);
    private static final TextColor SOFT = TextColor.color(0xC9C2D6);

    private final AetherionPit plugin;
    private final File file;
    private final Map<UUID, Account> accounts = new HashMap<>();
    private final Map<UUID, Follow> follows = new HashMap<>();
    private boolean dirty;

    public HubTrails(AetherionPit plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "trails.yml");
        load();
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 3L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::saveIfDirty, 600L, 600L);
    }

    // ------------------------------------------------------------------ feathers and ownership

    private Account of(Player player) {
        Account a = accounts.computeIfAbsent(player.getUniqueId(), id -> new Account());
        a.name = player.getName();
        return a;
    }

    public int feathers(Player player) {
        return of(player).feathers;
    }

    /** Pay feathers and say so above the hotbar. */
    public void earn(Player player, int amount, String reason) {
        if (amount <= 0) {
            return;
        }
        Account a = of(player);
        a.feathers += amount;
        dirty = true;
        boolean de = HubHolograms.german(player);
        ActionBarLane.show(player, Component.text("+" + amount + " ", GOLD, TextDecoration.BOLD)
                .append(Component.text(de ? (amount == 1 ? "Feder" : "Federn") : (amount == 1 ? "feather" : "feathers"), GOLD))
                .append(Component.text(de ? "  ·  beim Ausstatter gibt es Spuren dafür" : "  ·  the outfitter trades them for trails", SOFT)));
        HubFx.feathers(player.getLocation().add(0, 1.9, 0), Math.min(4, amount), HubFx.GOLD);
    }

    public void grant(Player player, int amount) {
        of(player).feathers = Math.max(0, of(player).feathers + amount);
        dirty = true;
    }

    public boolean owns(Player player, Trail trail) {
        return of(player).owned.contains(trail.name());
    }

    public Trail active(Player player) {
        String id = of(player).active;
        if (id == null || id.isEmpty()) {
            return null;
        }
        try {
            return Trail.valueOf(id);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** false when the feathers do not reach */
    public boolean buy(Player player, Trail trail) {
        Account a = of(player);
        if (a.owned.contains(trail.name())) {
            return true;
        }
        if (a.feathers < trail.price) {
            return false;
        }
        a.feathers -= trail.price;
        a.owned.add(trail.name());
        dirty = true;
        return true;
    }

    public void wear(Player player, Trail trail) {
        of(player).active = trail == null ? "" : trail.name();
        dirty = true;
        dropFollow(player.getUniqueId());
    }

    // ------------------------------------------------------------------ drawing the trails

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.safeZone().isPitWorld(p.getWorld())) {
                dropFollow(p.getUniqueId());
                continue;
            }
            Trail trail = accounts.containsKey(p.getUniqueId()) ? active(p) : null;
            if (trail == null) {
                continue;
            }
            Follow f = follows.computeIfAbsent(p.getUniqueId(), id -> new Follow());
            f.step++;
            boolean hidden = p.getGameMode() == GameMode.SPECTATOR || p.isInsideVehicle() || p.isInvisible();
            Location l = p.getLocation();
            boolean moved = f.last != null && f.last.getWorld() == l.getWorld() && f.last.distanceSquared(l) > 0.09;
            f.last = l;
            if (trail == Trail.BUTTERFLIES || trail == Trail.DUCKLING) {
                if (hidden) {
                    clear(f);
                } else {
                    follow(p, f, trail);
                }
                continue;
            }
            if (hidden || !moved) {
                continue;
            }
            HubVfx vfx = HubFx.vfx();
            if (vfx == null) {
                continue;
            }
            ThreadLocalRandom r = ThreadLocalRandom.current();
            Location at = l.clone().add(r.nextGaussian() * 0.25, 0.2 + r.nextDouble() * 0.3, r.nextGaussian() * 0.25);
            switch (trail) {
                case PETALS -> vfx.sprite(at.add(0, 0.5, 0), HubVfx.PETAL, r.nextInt(3) == 0 ? HubFx.BLOSSOM_DEEP : HubFx.BLOSSOM,
                        0.2, new Vector(r.nextGaussian() * 0.3, -0.55, r.nextGaussian() * 0.3), 26, 3f);
                case STARDUST -> {
                    if (f.step % 2 == 0) {
                        vfx.sprite(at, HubVfx.STAR, r.nextBoolean() ? HubFx.GOLD : HubFx.PALE, 0.2,
                                new Vector(0, 0.5, 0), 20, 2f);
                    } else {
                        Vfx.spark(at, HubFx.GOLD, 0.28);
                    }
                }
                case NOTES -> {
                    if (f.step % 3 == 0) {
                        Color c = pastel((f.step % 60) / 60f);
                        vfx.sprite(at.add(0, 0.6, 0), HubVfx.NOTE, c, 0.3, new Vector(r.nextGaussian() * 0.2, 0.9, r.nextGaussian() * 0.2),
                                26, 0.6f);
                    }
                }
                case HEARTS -> {
                    if (f.step % 5 == 0) {
                        vfx.sprite(at.add(0, 1.0, 0), HubVfx.HEART, trail.color(), 0.24, new Vector(0, 0.8, 0), 26, 0.4f);
                    }
                }
                default -> {
                }
            }
        }
    }

    private void follow(Player p, Follow f, Trail trail) {
        if (f.kind != trail) {
            clear(f);
            f.kind = trail;
        }
        f.parts.removeIf(d -> !d.isValid());
        World w = p.getWorld();
        Location l = p.getLocation();
        if (trail == Trail.BUTTERFLIES) {
            while (f.parts.size() < 2) {
                int i = f.parts.size();
                Color c = i == 0 ? Color.fromRGB(0xC9A0FF) : Color.fromRGB(0xFFC46B);
                TextDisplay d = HubFx.vfx() == null ? null : HubFx.vfx().hold(l.clone().add(0, 1.5, 0), HubVfx.BUTTERFLY, c,
                        Display.Billboard.CENTER, sprite(0.26f), 0.6f);
                if (d == null) {
                    return;
                }
                d.addScoreboardTag(TAG);
                d.setTeleportDuration(4);
                f.parts.add(d);
            }
            for (int i = 0; i < f.parts.size(); i++) {
                TextDisplay d = (TextDisplay) f.parts.get(i);
                double a = f.step * 0.16 + i * Math.PI;
                double rad = 0.85 + 0.25 * Math.sin(f.step * 0.07 + i);
                Location to = l.clone().add(Math.cos(a) * rad, 1.25 + 0.35 * Math.sin(f.step * 0.11 + i * 2), Math.sin(a) * rad);
                to.setYaw(0f);
                to.setPitch(0f);
                d.teleport(to);
                Color c = i == 0 ? Color.fromRGB(0xC9A0FF) : Color.fromRGB(0xFFC46B);
                HubVfx.recolor(d, (f.step + i) % 2 == 0 ? HubVfx.BUTTERFLY : HubVfx.BUTTERFLY_SHUT, c);
            }
            return;
        }
        // the duckling: a step and a half behind, turned the way you go, waddling
        if (f.parts.isEmpty()) {
            ItemDisplay d = w.spawn(l, ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.addScoreboardTag(TAG);
                e.setItemStack(HubModels.item(HubModels.DUCKLING));
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBrightness(new Display.Brightness(13, 15));
                e.setViewRange(0.6f);
                e.setTeleportDuration(4);
            });
            f.parts.add(d);
        }
        ItemDisplay d = (ItemDisplay) f.parts.get(0);
        Vector back = l.getDirection().setY(0);
        if (back.lengthSquared() < 1e-4) {
            back = new Vector(0, 0, 1);
        }
        back.normalize().multiply(-1.25);
        Location to = l.clone().add(back);
        to.setYaw(0f);
        to.setPitch(0f);
        d.teleport(to);
        float waddle = f.step % 2 == 0 ? 9f : -9f;
        // the duckling model looks along -x; HubDecor.yawQ turns that to a Minecraft yaw
        Quaternionf q = HubDecor.yawQ(l.getYaw()).rotateX((float) Math.toRadians(waddle));
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(3);
        d.setTransformation(new Transformation(new Vector3f(0, 0.26f + (f.step % 2 == 0 ? 0.04f : 0f), 0), q,
                new Vector3f(0.5f, 0.5f, 0.5f), HubModels.flip()));
    }

    /** a soft colour of the given hue (0..1) */
    private static Color pastel(float hue) {
        float h = (hue % 1f) * 6f;
        float x = 1f - Math.abs(h % 2f - 1f);
        float[] rgb = h < 1 ? new float[]{1, x, 0} : h < 2 ? new float[]{x, 1, 0} : h < 3 ? new float[]{0, 1, x}
                : h < 4 ? new float[]{0, x, 1} : h < 5 ? new float[]{x, 0, 1} : new float[]{1, 0, x};
        float sat = 0.45f;
        return Color.fromRGB((int) (255 * (1 - sat + sat * rgb[0])), (int) (255 * (1 - sat + sat * rgb[1])),
                (int) (255 * (1 - sat + sat * rgb[2])));
    }

    private static Transformation sprite(float size) {
        float s = size / HubVfx.GLYPH;
        return new Transformation(new Vector3f(0, -HubVfx.CENTRE_Y * s, 0), new Quaternionf(), new Vector3f(s, s, s),
                new Quaternionf());
    }

    private void clear(Follow f) {
        for (Display d : f.parts) {
            if (d.isValid()) {
                d.remove();
            }
        }
        f.parts.clear();
        f.kind = null;
    }

    private void dropFollow(UUID id) {
        Follow f = follows.remove(id);
        if (f != null) {
            clear(f);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        dropFollow(event.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ file

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = y.getConfigurationSection("players");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                ConfigurationSection c = root.getConfigurationSection(key);
                if (c == null) {
                    continue;
                }
                Account a = new Account();
                a.name = c.getString("name", "?");
                a.feathers = c.getInt("feathers");
                a.owned.addAll(c.getStringList("owned"));
                a.active = c.getString("active", "");
                accounts.put(id, a);
            } catch (IllegalArgumentException ignored) {
                // not a uuid
            }
        }
    }

    private void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Account> e : accounts.entrySet()) {
            Account a = e.getValue();
            if (a.feathers == 0 && a.owned.isEmpty()) {
                continue;
            }
            String k = "players." + e.getKey();
            y.set(k + ".name", a.name);
            y.set(k + ".feathers", a.feathers);
            y.set(k + ".owned", new ArrayList<>(a.owned));
            y.set(k + ".active", a.active);
        }
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            de.aetherion.core.persist.AtomicYaml.save(y, file);
            dirty = false;
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save trails.yml: " + ex.getMessage());
        }
    }

    public void shutdown() {
        for (Follow f : follows.values()) {
            clear(f);
        }
        follows.clear();
        save();
    }
}
