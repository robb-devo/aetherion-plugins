package de.aetherion.mining.lullveins;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.core.npc.FancyBody;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Who and what you click in Lullveins. Three NPCs on the Kernring (FancyNpcs bodies with their own skins, Quests
 * badges, the talk bubble): Ysolde at the Heart's console runs the Resonance Run, Master Gorm keeps the Core Forge,
 * Kurbel-Kalle cranks the chain lift. Plus the props: the lane signs at each stop and the six clickable pillars.
 */
final class LullCast implements Listener {

    static final String BODY_PREFIX = "lull_";

    enum Npc {
        YSOLDE("ysolde", "Ysolde", "§d", "lull_ysolde", true, Material.AMETHYST_SHARD, "liquidator",
                21.5, 0.5, 90f),
        GORM("gorm", "Master Gorm", "§6", "lull_gorm", false, Material.NETHERITE_PICKAXE, "eldervale_upgrade",
                0.5, 21.5, 180f),
        // at his crank, left of the lift as you step off it, on the way round to Ysolde (Robb 2026-12-09: "evt
        // stellen wir kalle links neben den aufzug hin. an die art kurbel? dann spricht man natürlich aufm weg zu
        // ysolde mit ihm"); he turns to whoever comes near, at rest he looks at the crank
        KALLE("kalle", "Crank Kalle", "§e", "lull_kalle", false, Material.CHAIN, "isle_hand",
                5.5, -16.8, 90f);

        final String id;
        final String display;
        final String color;
        final String castId;
        final boolean slim;
        final Material hand;
        final String voice;
        final double x;
        final double z;
        final float yaw;

        Npc(String id, String display, String color, String castId, boolean slim, Material hand, String voice,
            double x, double z, float yaw) {
            this.id = id;
            this.display = display;
            this.color = color;
            this.castId = castId;
            this.slim = slim;
            this.hand = hand;
            this.voice = voice;
            this.x = x;
            this.z = z;
            this.yaw = yaw;
        }

        String body() {
            return BODY_PREFIX + id;
        }

        /**
         * The name in a line written for one player. {@link #display} is the English one everybody sees over the
         * head (the badge and the talk field are shared), so an English reader never meets "Meister" or "Kurbel".
         */
        String name(Player player) {
            if (!LullText.de(player)) {
                return display;
            }
            return switch (this) {
                case GORM -> "Meister Gorm";
                case KALLE -> "Kurbel-Kalle";
                default -> display;
            };
        }

        String speaker() {
            return "lullveins_" + id;
        }

        Location at(World world) {
            return new Location(world, x, LullShape.RING_Y + 1, z, yaw, 0f);
        }
    }

    private final Lullveins lv;
    private final NamespacedKey propKey;
    /** Set once Kalle has told this player what to do down here. */
    private final NamespacedKey introKey;
    private final Map<Npc, Boolean> badges = new HashMap<>();
    /** Prop groups by place ("ring", "heaven", "hell", "pillar0".."pillar5"), each respawned on its own. */
    private final Map<String, List<Entity>> groups = new HashMap<>();
    private List<Entity> props = new ArrayList<>();
    /** Set while a group spawns when one of its parts sat in an unloaded chunk: the group is taken down and retried. */
    private boolean partial;
    private boolean routed;
    private boolean warned;
    private ItemDisplay crank;
    private boolean cranking;
    private float crankAngle;
    private long ticks;

    LullCast(Lullveins lv) {
        this.lv = lv;
        this.propKey = new NamespacedKey(lv.plugin(), "lull_prop");
        this.introKey = new NamespacedKey(lv.plugin(), "lull_intro");
        this.metYsoldeKey = new NamespacedKey(lv.plugin(), "lull_met_ysolde");
    }

    // ── The way to Ysolde (Robb 2026-12-04: "in den veins, auf ysolde zeigen ... mit pfeilen oder und oben rechts") ──

    /** Set once the player has talked to Ysolde (or rung the Heart): no more arrows to her. */
    private final NamespacedKey metYsoldeKey;
    private final Map<UUID, org.bukkit.boss.BossBar> ysoldeBars = new ConcurrentHashMap<>();
    /** The way a player walks to her, as it was laid (and its number, so the arrows are laid anew with it). */
    private record YsoldeWay(List<double[]> points, de.aetherion.core.api.WayFinder.Way way, int serial) {
    }

    private final Map<UUID, YsoldeWay> ysoldeRoutes = new ConcurrentHashMap<>();
    private int ysoldeSerial;
    private int ysoldePulse;
    private static final String[] COMPASS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private boolean needsYsolde(Player player) {
        return !player.getPersistentDataContainer().has(metYsoldeKey, PersistentDataType.BYTE)
                && lv.run().done(player) == 0;
    }

    /** Every half second while players are down here: arrows on the ground and the card top right, toward her. */
    private void guideToYsolde(World world) {
        ysoldePulse++;
        Location her = Npc.YSOLDE.at(world);
        for (Player player : world.getPlayers()) {
            if (!needsYsolde(player)) {
                dropYsoldeGuide(player);
                continue;
            }
            Location at = player.getLocation();
            double dx = her.getX() - at.getX();
            double dz = her.getZ() - at.getZ();
            double dist = Math.hypot(dx, dz);
            boolean ringLevel = Math.abs(at.getY() - her.getY()) < 6.0;
            org.bukkit.boss.BossBar bar = ysoldeBars.computeIfAbsent(player.getUniqueId(), id -> {
                org.bukkit.boss.BossBar made = Bukkit.createBossBar("", org.bukkit.boss.BarColor.PINK,
                        org.bukkit.boss.BarStyle.SOLID);
                made.setProgress(1.0);
                return made;
            });
            boolean german = LullText.de(player);
            String label = german ? "Ysolde · an der Konsole des Herzens" : "Ysolde · at the Heart's console";
            String title;
            if (dist <= 4.0) {
                title = BarChrome.legacy(BarChrome.Family.HINT, BarChrome.Icon.HINT_HERE,
                        "§7" + (german ? "Hinweis" : "Hint") + " §8• §a" + label);
            } else {
                double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
                double diff = targetYaw - at.getYaw();
                diff = ((diff % 360.0) + 540.0) % 360.0 - 180.0;
                int index = Math.floorMod((int) Math.round(diff / 45.0), 8);
                title = BarChrome.legacy(BarChrome.Family.HINT, BarChrome.Icon.HINT,
                        "§7" + (german ? "Hinweis" : "Hint") + " §8• §f" + label + " §8• §e" + COMPASS[index] + " §7"
                                + Math.round(dist) + "m");
            }
            bar.setTitle(title);
            try {
                de.aetherion.core.api.HudTop.show(player, bar, de.aetherion.core.api.HudTop.Tier.HINT);
            } catch (LinkageError | RuntimeException older) {
                bar.addPlayer(player);
            }
            try {
                String current = de.aetherion.core.api.GroundArrows.current(player);
                boolean ours = current == null || current.startsWith("lull:ysolde");
                if (ours && ringLevel && dist > 5.0 && !player.isInsideVehicle()) {
                    // The way round the ring as one walks it (Robb: "Pfeile bitte immer sehr clean ... nich 1 straight
                    // linie, auch durch sachen durch"); it stays put while the player walks it and is laid anew
                    // when they stray 5 blocks off it or come to the end of a way that did not reach her.
                    YsoldeWay route = ysoldeRoutes.get(player.getUniqueId());
                    double along = 0.0;
                    if (route != null && route.way() != null) {
                        along = route.way().along(at.getX(), at.getZ());
                        if (route.way().off(at.getX(), at.getZ()) > 5.0
                                || (!route.way().complete() && along > route.way().length() - 8.0)) {
                            route = null;
                        }
                    } else if (route != null) {
                        double[] start = route.points().get(0);
                        double len = Math.max(0.001, Math.hypot(her.getX() - start[0], her.getZ() - start[1]));
                        double ux = (her.getX() - start[0]) / len;
                        double uz = (her.getZ() - start[1]) / len;
                        along = (at.getX() - start[0]) * ux + (at.getZ() - start[1]) * uz;
                        double off = Math.abs((at.getX() - start[0]) * uz - (at.getZ() - start[1]) * ux);
                        if (off > 5.0 || along < -3.0) {
                            route = null;
                        }
                    }
                    if (route == null) {
                        de.aetherion.core.api.WayFinder.Way way = null;
                        try {
                            way = de.aetherion.core.api.WayFinder.find(at, her);
                        } catch (RuntimeException failed) {
                            // a block read failed: the straight line
                        }
                        route = way != null && way.points().size() >= 2
                                ? new YsoldeWay(way.points(), way, ++ysoldeSerial)
                                : new YsoldeWay(List.of(new double[] {at.getX(), at.getZ()},
                                        new double[] {her.getX(), her.getZ()}), null, ++ysoldeSerial);
                        ysoldeRoutes.put(player.getUniqueId(), route);
                        along = 0.0;
                    }
                    de.aetherion.core.api.GroundArrows.lead(lv.plugin(), player, "lull:ysolde#" + route.serial(),
                            route.points(), Math.max(0.0, along), ysoldePulse);
                } else if (ours && current != null) {
                    de.aetherion.core.api.GroundArrows.clear(player);
                }
            } catch (LinkageError older) {
                // an older Core: the card alone
            }
        }
    }

    private void dropYsoldeGuide(Player player) {
        ysoldeRoutes.remove(player.getUniqueId());
        org.bukkit.boss.BossBar bar = ysoldeBars.remove(player.getUniqueId());
        if (bar == null) {
            return;
        }
        try {
            de.aetherion.core.api.HudTop.hideAll(bar);
        } catch (LinkageError | RuntimeException older) {
            // nothing more to take down
        }
        bar.removeAll();
        try {
            String current = de.aetherion.core.api.GroundArrows.current(player);
            if (current != null && current.startsWith("lull:ysolde")) {
                de.aetherion.core.api.GroundArrows.clear(player);
            }
        } catch (LinkageError older) {
            // none drawn
        }
    }

    /** The player left the Lullveins: the card and the arrows go. */
    void leftWorld(Player player) {
        dropYsoldeGuide(player);
    }

    // ── Upkeep ───────────────────────────────────────────────────────────────────────────────────────────────

    void tick() {
        ticks++;
        World world = lv.world();
        if (world == null) {
            return;
        }
        if (cranking && ticks % 3 == 0) {
            turnCrank();
        }
        if (ticks % 10 == 0 && !world.getPlayers().isEmpty()) {
            guideToYsolde(world);
        }
        if (ticks % 40 != 0) {
            return;
        }
        if (world.getPlayers().isEmpty()) {
            return;
        }
        for (Npc npc : Npc.values()) {
            ensure(world, npc);
        }
        for (String group : GROUPS) {
            List<Entity> live = groups.get(group);
            if (live != null && !live.isEmpty() && live.stream().allMatch(Entity::isValid)) {
                continue;
            }
            Location anchor = anchor(world, group);
            if (!world.isChunkLoaded(anchor.getBlockX() >> 4, anchor.getBlockZ() >> 4)) {
                continue;
            }
            if (live != null) {
                live.forEach(Entity::remove);
            }
            partial = false;
            props = new ArrayList<>();
            spawnGroup(world, group);
            if (partial) {
                // A board or label would be missing for good: take the group down and try again in two seconds.
                props.forEach(Entity::remove);
                groups.remove(group);
                continue;
            }
            groups.put(group, props);
        }
        if (cranking && ticks % 200 == 0) {
            bark(Npc.KALLE, world, "Zieh, Kette, zieh!", "Pull, chain, pull!");
        }
    }

    private void ensure(World world, Npc npc) {
        if (!FancyBody.available()) {
            if (!warned) {
                warned = true;
                lv.plugin().getLogger().warning("FancyNpcs missing: the Lullveins cast is not placed (no villager stand-ins).");
            }
            return;
        }
        route();
        if (FancyBody.exists(npc.body())) {
            return;
        }
        FancyBody.Spec spec = new FancyBody.Spec(lv.plugin(), npc.body(), npc.at(world))
                .skin(npc.castId, npc.slim)
                .hand(npc == Npc.GORM ? LullItems.drillLook(new ItemStack(npc.hand)) : new ItemStack(npc.hand))
                .turnToPlayer(true, 7)
                .visibility(48);
        if (!FancyBody.spawn(spec)) {
            return;
        }
        badges.put(npc, LullBadge.claim(npc.speaker(), npc.display, npc.color, npc.hand, () -> FancyBody.location(npc.body())));
    }

    private void route() {
        if (routed) {
            return;
        }
        routed = true;
        FancyBody.onClick(lv.plugin(), BODY_PREFIX, (player, name, left) -> {
            if (left) {
                return;
            }
            for (Npc npc : Npc.values()) {
                if (npc.body().equalsIgnoreCase(name)) {
                    click(player, npc);
                    return;
                }
            }
        });
    }

    void shutdown() {
        for (Npc npc : Npc.values()) {
            LullBadge.release(npc.speaker());
            try {
                TalkAccess talk = AetherServices.talk();
                if (talk != null) {
                    talk.unregisterSpeaker(npc.speaker());
                }
            } catch (RuntimeException | LinkageError ignored) {
                // Core gone first
            }
        }
        FancyBody.removeAll(BODY_PREFIX);
        removeProps();
    }

    private static final String[] GROUPS = {"ring", "scaffold", "heaven", "hell", "pillar0", "pillar1", "pillar2", "pillar3", "pillar4", "pillar5"};

    private void removeProps() {
        for (List<Entity> list : groups.values()) {
            list.forEach(Entity::remove);
        }
        groups.clear();
        props = new ArrayList<>();
        crank = null;
    }

    private static Location anchor(World world, String group) {
        return switch (group) {
            case "ring" -> new Location(world, 0.5, LullShape.RING_Y + 1, LullShape.GATE_Z_RING + 0.5);
            case "scaffold" -> new Location(world, 0.5, LullShape.RING_Y + 1, LullShape.LIFT_Z + 0.5);
            case "heaven" -> new Location(world, 0.5, LullShape.HEAVEN_TOP + 1, LullShape.GATE_Z_DISTRICT + 0.5);
            case "hell" -> new Location(world, 0.5, LullShape.HELL_TOP + 1, LullShape.GATE_Z_DISTRICT + 0.5);
            default -> {
                int p = group.charAt(group.length() - 1) - '0';
                double[] foot = LullShape.pillarFoot(p % 3, p < 3);
                yield new Location(world, foot[0], foot[1], foot[2]);
            }
        };
    }

    // ── Props: lift boards, pillars, the forge and console dressing, Kalle's winch ────────────────────────────

    private void spawnGroup(World world, String group) {
        switch (group) {
            case "heaven" -> {
                lanes(world, LullShape.GATE_Z_DISTRICT + 0.5, LullShape.HEAVEN_TOP + 2, false, true);
                label(new Location(world, 0.5, LullShape.HEAVEN_TOP + 3.3, LullShape.GATE_Z_DISTRICT + 0.5), "§e§lKalle's Lift", "§e§lKalles Aufzug", 0.4f);
            }
            case "hell" -> {
                lanes(world, LullShape.GATE_Z_DISTRICT + 0.5, LullShape.HELL_TOP + 2, true, false);
                label(new Location(world, 0.5, LullShape.HELL_TOP + 3.3, LullShape.GATE_Z_DISTRICT + 0.5), "§e§lKalle's Lift", "§e§lKalles Aufzug", 0.4f);
            }
            case "ring" -> spawnRing(world);
            case "scaffold" -> spawnScaffold(world);
            default -> {
                int p = group.charAt(group.length() - 1) - '0';
                boolean heaven = p < 3;
                Location at = anchor(world, group);
                // wider than the plinth, so a click lands on it from every side
                interaction(at, 7.6f, 3.2f, "pillar:" + p);
                // The label stands in front of the pillar (towards the Heart), not inside it.
                double len = Math.hypot(at.getX() - LullShape.CX, at.getZ() - LullShape.CZ);
                double ox = len < 0.01 ? 0 : (LullShape.CX - at.getX()) / len * 4.3;
                double oz = len < 0.01 ? 0 : (LullShape.CZ - at.getZ()) / len * 4.3;
                label(at.clone().add(ox, 2.4, oz), (heaven ? "§b" : "§6") + "§lResonance Pillar\n§8[click]",
                        (heaven ? "§b" : "§6") + "§lResonanzsäule\n§8[Klick]", 0.45f);
            }
        }
    }

    private void spawnRing(World world) {
        // Lift boards on the Kernring rail.
        lanes(world, LullShape.GATE_Z_RING + 0.5, LullShape.RING_Y + 2, true, true);
        label(new Location(world, 0.5, LullShape.RING_Y + 3.3, LullShape.GATE_Z_RING + 0.5), "§e§lKalle's Lift", "§e§lKalles Aufzug", 0.4f);
        // Gorm's forge: anvil, a lit blast furnace, a smithing table and a crucible of glow.
        prop(world, Material.ANVIL.createBlockData(), 2.0, LullShape.RING_Y + 1, 23.0, 1f);
        prop(world, Bukkit.createBlockData("minecraft:blast_furnace[lit=true,facing=north]"), -2.0, LullShape.RING_Y + 1, 24.0, 1f);
        prop(world, Material.SMITHING_TABLE.createBlockData(), -1.0, LullShape.RING_Y + 1, 24.0, 1f);
        prop(world, Material.SHROOMLIGHT.createBlockData(), 1.0, LullShape.RING_Y + 1, 24.5, 0.8f);
        label(new Location(world, 0.5, LullShape.RING_Y + 3.4, 25.0), "§6§lCore Forge", "§6§lKernschmiede", 0.4f);
        // Ysolde's console: a lodestone plinth with a crystal on top, facing the Heart.
        prop(world, Material.LODESTONE.createBlockData(), 19.0, LullShape.RING_Y + 1, 0.0, 1f);
        prop(world, Bukkit.createBlockData("minecraft:amethyst_cluster[facing=up]"), 19.0, LullShape.RING_Y + 2, 0.0, 1f);
        label(new Location(world, 19.5, LullShape.RING_Y + 3.6, 0.5), "§d§lHeart's Console", "§d§lHerz-Pult", 0.4f);
        // Kalle's winch: a drum on its side and a crank that turns while the cage runs.
        BlockDisplay drum = prop(world, Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=x]"), 3.0, LullShape.RING_Y + 1, -18.0, 1f);
        if (drum != null) {
            drum.setTransformation(new Transformation(new Vector3f(0f, 0.1f, 0.1f), new Quaternionf(), new Vector3f(1f, 0.8f, 0.8f), new Quaternionf()));
        }
        crank = world.spawn(new Location(world, 4.25, LullShape.RING_Y + 1.5, -17.5), ItemDisplay.class, d -> {
            mark(d, "crank");
            d.setItemStack(new ItemStack(Material.LEVER));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY((float) Math.toRadians(90)),
                    new Vector3f(0.9f), new Quaternionf()));
        });
        props.add(crank);
    }

    /**
     * Kalle's shaft gets a timber frame of its own from Hell to Heaven (Robb 2026-12-04: "ne art eigenes custom
     * gerüst ... nich nur stumpf, ne art kette"): a post on each corner round both cages, a frame every six blocks,
     * a brace across each side panel in a zigzag, and a lantern now and then. Display blocks like every set piece
     * down here, so the generated world stays as it is. Nothing crosses a way in: the front (Kernring) and back
     * (jetties) panels leave every stop open, and nothing is drawn where the rock is solid.
     */
    private void spawnScaffold(World world) {
        BlockData post = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=y]");
        BlockData beamX = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=x]");
        BlockData beamZ = Bukkit.createBlockData("minecraft:stripped_dark_oak_log[axis=z]");
        BlockData brace = Bukkit.createBlockData("minecraft:stripped_spruce_log[axis=y]");
        BlockData plate = Material.WAXED_CUT_COPPER.createBlockData();
        double west = LullShape.CX + 0.5 - (LullShape.LIFT_WIDE + 1.6);
        double east = LullShape.CX + 0.5 + (LullShape.LIFT_WIDE + 1.6);
        double north = LullShape.LIFT_Z + 0.5 - 2.1;
        double south = LullShape.LIFT_Z + 0.5 + 2.1;
        int bottom = LullShape.HELL_TOP + 1;
        int top = LullShape.HEAVEN_TOP + 4;
        int[] stops = {LullShape.HELL_TOP + 1, LullShape.RING_Y + 1, LullShape.HEAVEN_TOP + 1};
        float t = 0.3f;
        // the corner posts, in lengths of four
        for (int y = bottom; y < top; y += 4) {
            for (double x : new double[] {west, east}) {
                for (double z : new double[] {north, south}) {
                    piece(world, post, x, y + 2.0, z, -t / 2, -2.0f, -t / 2, t, 4.0f, t, null);
                }
            }
        }
        // Their feet: every post stands on Hell's ground (the crater falls away under the shaft, so until shape 5
        // the frame hung a block or two over it; Robb: "die schwebt minimal unten"), on a copper shoe.
        for (double x : new double[] {west, east}) {
            for (double z : new double[] {north, south}) {
                Location foot = new Location(world, x, bottom - 1, z);
                if (!world.isChunkLoaded(foot.getBlockX() >> 4, foot.getBlockZ() >> 4)) {
                    partial = true;
                    continue;
                }
                int ground = bottom;
                while (ground > bottom - 10 && world.getBlockAt(foot.getBlockX(), ground - 1, foot.getBlockZ()).isPassable()) {
                    ground--;
                }
                float drop = bottom - ground;
                if (drop > 0) {
                    piece(world, post, x, bottom - 0.5, z, -t / 2, -drop + 0.5f, -t / 2, t, drop, t, null);
                }
                piece(world, plate, x, ground + 0.5, z, -0.24f, -0.5f, -0.24f, 0.48f, 0.2f, 0.48f, null);
            }
        }
        // The winding house over Heaven's stop is blocks of the world (LullShape.liftEnd); the frame carries it. One
        // of our lamps under two of its corners.
        lamp(world, west + 0.45, top + 0.5, south - 0.45);
        lamp(world, east - 0.45, top + 0.5, north + 0.45);
        int level = 0;
        for (int y = bottom + 3; y < top; y += 6, level++) {
            boolean clearOfStops = true;
            for (int stop : stops) {
                if (y >= stop - 1 && y <= stop + 4) {
                    clearOfStops = false;
                }
            }
            float b = 0.22f;
            // the side panels (west, east) are never a way in: a frame beam at every level
            piece(world, beamZ, west, y, (north + south) / 2, -b / 2, -b / 2, (float) (north - (north + south) / 2), b, b, (float) (south - north), null);
            piece(world, beamZ, east, y, (north + south) / 2, -b / 2, -b / 2, (float) (north - (north + south) / 2), b, b, (float) (south - north), null);
            if (clearOfStops) {
                piece(world, beamX, (west + east) / 2, y, north, (float) (west - (west + east) / 2), -b / 2, -b / 2, (float) (east - west), b, b, null);
                piece(world, beamX, (west + east) / 2, y, south, (float) (west - (west + east) / 2), -b / 2, -b / 2, (float) (east - west), b, b, null);
            }
            // copper shoes where the beams meet the posts, every other frame
            for (double x : level % 2 == 0 ? new double[] {west, east} : new double[0]) {
                for (double z : new double[] {north, south}) {
                    piece(world, plate, x, y, z, -0.21f, -0.16f, -0.21f, 0.42f, 0.32f, 0.42f, null);
                }
            }
            // a brace across each side panel, up to the next frame, leaning the other way each level
            if (y + 6 < top) {
                double rise = 6.0;
                double run = south - north;
                float length = (float) Math.hypot(rise, run);
                float angle = (float) Math.atan2(run, rise) * (level % 2 == 0 ? 1f : -1f);
                double startZ = level % 2 == 0 ? north : south;
                for (double x : new double[] {west, east}) {
                    piece(world, brace, x, y + 3.0, (north + south) / 2, -0.08f, 0f, -0.08f, 0.16f, length, 0.16f,
                            new Quaternionf().rotateX(angle), (float) (startZ - (north + south) / 2), -3.0f);
                }
            }
            if (level % 2 == 1) {
                // under the frame beam, its hook on the beam's underside
                lamp(world, west, y - 0.11 - 0.5, south - 0.45);
                lamp(world, east, y - 0.11 - 0.5, north + 0.45);
            }
        }
    }

    /** One of our lamps (the miner's lamp on a hook, no vanilla lantern), the middle of its cell at (x, y, z). */
    private void lamp(World world, double x, double y, double z) {
        Location at = new Location(world, x, y, z);
        if (!world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            partial = true;
            return;
        }
        ItemDisplay lamp = world.spawn(at, ItemDisplay.class, i -> {
            mark(i, "scaffold");
            i.setItemStack(LullLift.lampItem());
            i.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            i.setViewRange(2.0f);
            i.setBrightness(new Display.Brightness(15, 15));
            i.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.2f), new Quaternionf()));
        });
        props.add(lamp);
    }

    /** One scaffold part at (x, y, z) (where it is checked for rock), its box from {@code (ox, oy, oz)}, size w h d. */
    private void piece(World world, BlockData data, double x, double y, double z, float ox, float oy, float oz,
                       float w, float h, float d, Quaternionf turn) {
        piece(world, data, x, y, z, ox, oy, oz, w, h, d, turn, 0f, 0f);
    }

    /**
     * As above; a turned part ({@code turn} round its own low corner) starts {@code (0, startY, startZ)} from the
     * spot instead, so a brace can run from one corner of a panel to the other.
     */
    private void piece(World world, BlockData data, double x, double y, double z, float ox, float oy, float oz,
                       float w, float h, float d, Quaternionf turn, float startZ, float startY) {
        Location at = new Location(world, x, y, z);
        if (!world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            partial = true;
            return;
        }
        if (!at.getBlock().isPassable()) {
            return;
        }
        Vector3f translation = turn == null ? new Vector3f(ox, oy, oz) : new Vector3f(ox, startY, startZ + oz);
        Quaternionf rotation = turn == null ? new Quaternionf() : turn;
        BlockDisplay piece = world.spawn(at, BlockDisplay.class, b -> {
            mark(b, "scaffold");
            b.setBlock(data);
            b.setViewRange(2.0f);
            b.setBrightness(new Display.Brightness(11, 15));
            b.setTransformation(new Transformation(translation, rotation, new Vector3f(w, h, d), new Quaternionf()));
        });
        props.add(piece);
    }

    /**
     * The signs over the two openings in a stop's rail: the west lane goes up, the east lane down. A lane that
     * only sets down at this stop (up at Heaven, down at Hell) says so instead of inviting anybody on.
     */
    private void lanes(World world, double z, double y, boolean up, boolean down) {
        label(new Location(world, LullShape.CX + 0.5 - 1.25, y + 0.9, z),
                up ? "§a§l▲ Up\n§8step on" : "§8▲ ends here", up ? "§a§l▲ Rauf\n§8einsteigen" : "§8▲ endet hier", 0.3f);
        label(new Location(world, LullShape.CX + 0.5 + 1.25, y + 0.9, z),
                down ? "§c§l▼ Down\n§8step on" : "§8▼ ends here", down ? "§c§l▼ Runter\n§8einsteigen" : "§8▼ endet hier", 0.3f);
    }

    private void interaction(Location at, float width, float height, String id) {
        Interaction hit = at.getWorld().spawn(at, Interaction.class, i -> {
            mark(i, id);
            i.setInteractionWidth(width);
            i.setInteractionHeight(height);
            i.setResponsive(true);
        });
        props.add(hit);
    }

    /** A sign in both languages: two copies, each shown only to the players who read it ({@link LullLabels}). */
    private void label(Location at, String en, String de, float range) {
        if (!at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            partial = true;
            return;
        }
        for (boolean german : new boolean[]{false, true}) {
            TextDisplay label = at.getWorld().spawn(at, TextDisplay.class, t -> {
                mark(t, "label");
                t.setVisibleByDefault(false);
                t.text(LullText.c(german ? de : en));
                t.setBillboard(Display.Billboard.CENTER);
                t.setAlignment(TextDisplay.TextAlignment.CENTER);
                t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                t.setShadowed(true);
                t.setSeeThrough(false);
                t.setViewRange(range);
            });
            LullLabels.add(lv.plugin(), label, german);
            props.add(label);
        }
    }

    private BlockDisplay prop(World world, BlockData data, double x, double y, double z, float scale) {
        Location at = new Location(world, x, y, z);
        if (!world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            partial = true;
            return null;
        }
        BlockDisplay d = world.spawn(at, BlockDisplay.class, b -> {
            mark(b, "prop");
            b.setBlock(data);
            b.setViewRange(1.5f);
            float off = (1f - scale) / 2f;
            b.setTransformation(new Transformation(new Vector3f(off, 0f, off), new Quaternionf(), new Vector3f(scale), new Quaternionf()));
        });
        props.add(d);
        return d;
    }

    private void mark(Entity e, String id) {
        e.setPersistent(false);
        e.addScoreboardTag(Lullveins.PROP_TAG);
        e.getPersistentDataContainer().set(propKey, PersistentDataType.STRING, id);
    }

    /** The winch turns while any cage is on the chains. */
    void crank(boolean on) {
        cranking = on;
    }

    private void turnCrank() {
        if (crank == null || !crank.isValid()) {
            return;
        }
        crankAngle += 40f;
        crank.setInterpolationDelay(0);
        crank.setInterpolationDuration(3);
        crank.setTransformation(new Transformation(new Vector3f(),
                new Quaternionf().rotateY((float) Math.toRadians(90)).rotateZ((float) Math.toRadians(crankAngle)),
                new Vector3f(0.9f), new Quaternionf()));
        if (ticks % 12 == 0) {
            World world = lv.world();
            if (world != null) {
                world.playSound(crank.getLocation(), Sound.BLOCK_WOODEN_TRAPDOOR_CLOSE, SoundCategory.BLOCKS, 0.4f, 0.6f);
            }
        }
    }

    // ── Clicks ───────────────────────────────────────────────────────────────────────────────────────────────

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        Entity clicked = event.getRightClicked();
        String id = clicked.getPersistentDataContainer().get(propKey, PersistentDataType.STRING);
        if (id == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (id.startsWith("pillar:")) {
            lv.run().tune(player, Integer.parseInt(id.substring(7)));
        }
    }

    /** What an NPC says first and the chips under it, for this player right now. */
    private record Menu(String opener, List<TalkAccess.Reply> replies) {
    }

    /** One question chip: answers in a line or three, then the menu comes back without it. */
    private record Topic(String key, String en, String de, NamedTextColor color, boolean again,
                         List<String> linesEn, List<String> linesDe) {
    }

    /** Topics a player already asked in the current talk, as "npc:key". */
    private final Map<UUID, Set<String>> asked = new ConcurrentHashMap<>();

    private void click(Player player, Npc npc) {
        if (npc == Npc.YSOLDE) {
            player.getPersistentDataContainer().set(metYsoldeKey, PersistentDataType.BYTE, (byte) 1);
            dropYsoldeGuide(player);
        }
        if (npc == Npc.YSOLDE && lv.run().ringing(player)) {
            return;
        }
        // Before the menu is built, so a fresh talk offers every topic again.
        freshTalk(player, npc);
        Menu menu = menu(player, npc);
        if (open(player, npc, menu.opener(), menu.replies())) {
            return;
        }
        // No bubble (classic chat, too far, talk off): the NPC still does its job.
        switch (npc) {
            case YSOLDE -> {
                LullRun run = lv.run();
                if (run.complete(player)) {
                    ring(player);
                } else if (!run.active(player)) {
                    startRun(player);
                } else {
                    Spoken.line(player, LullText.c(npc.color + npc.name(player) + " §8» §7" + menu.opener()));
                }
            }
            case GORM -> lv.forge().open(player);
            case KALLE -> {
                // without the bubbles he still gives his task (the only place it can start)
                LullFinds finds = lv.finds();
                if (finds != null && finds.kalleCares(player) && finds.crew(player) < LullFinds.CREW_ACTIVE) {
                    for (String line : finds.kalle(player)) {
                        Spoken.line(player, LullText.c(npc.color + npc.name(player) + " §8» §7" + line));
                    }
                } else {
                    Spoken.line(player, LullText.c(npc.color + npc.name(player) + " §8» §7"
                            + (LullText.de(player) ? LullLift.kalleLineDe() : LullLift.kalleLineEn())));
                }
            }
        }
    }

    private Menu menu(Player player, Npc npc) {
        return switch (npc) {
            case YSOLDE -> ysolde(player);
            case GORM -> gorm(player);
            case KALLE -> kalle(player);
        };
    }

    /** Builds the chips: actions first, then the topics not asked yet, then goodbye. At most five. */
    private List<TalkAccess.Reply> chips(Player player, Npc npc, List<TalkAccess.Reply> actions, List<Topic> topics,
                                         String byeEn, String byeDe) {
        boolean de = LullText.de(player);
        Set<String> done = asked.computeIfAbsent(player.getUniqueId(), k -> ConcurrentHashMap.newKeySet());
        List<TalkAccess.Reply> out = new ArrayList<>(actions);
        for (Topic topic : topics) {
            if (out.size() >= 4) {
                break;
            }
            if (done.contains(npc.id + ":" + topic.key())) {
                continue;
            }
            String label = de ? topic.de() : topic.en();
            out.add(new TalkAccess.Reply(label, topic.color(), () -> {
                if (!topic.again()) {
                    done.add(npc.id + ":" + topic.key());
                }
                sayAll(player, npc, de ? topic.linesDe() : topic.linesEn());
                reoffer(player, npc);
            }, label));
        }
        if (byeEn != null) {
            String bye = de ? "Tschüss." : "Bye.";
            out.add(new TalkAccess.Reply(bye, NamedTextColor.DARK_GRAY, () -> say(player, npc, de ? byeDe : byeEn), bye));
        }
        return out;
    }

    /** After an answer: the same NPC's chips again (they may have changed). */
    private void reoffer(Player player, Npc npc) {
        try {
            TalkAccess talk = AetherServices.talk();
            if (talk != null && player.isOnline()) {
                List<TalkAccess.Reply> replies = menu(player, npc).replies();
                if (!replies.isEmpty()) {
                    talk.replies(player, npc.speaker(), replies);
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // the talk simply ends
        }
    }

    // ── Ysolde: the Resonance Run ────────────────────────────────────────────────────────────────────────────

    private Menu ysolde(Player player) {
        LullRun run = lv.run();
        boolean de = LullText.de(player);
        int need = run.perPillar();
        Topic how = new Topic("how", "How does the run work?", "Wie geht der Lauf?", NamedTextColor.AQUA, false,
                List.of("Mine ore, collect voices. Up in Heaven: lapis, diamond, emerald. Down in Hell: gold, quartz, debris.",
                        "The rarer the ore, the louder the voice. Diamond and netherite blocks always sing.",
                        "Each pillar takes " + need + " voices from its half. Kalle's lift takes you up and down."),
                List.of("Erz abbauen, Stimmen sammeln. Oben im Himmel Lapis, Diamant, Smaragd. Unten Gold, Quarz, Schrott.",
                        "Je seltener das Erz, desto lauter die Stimme. Diamant- und Netheritblöcke singen immer.",
                        "Jede Säule nimmt " + need + " Stimmen aus ihrer Hälfte. Kalles Aufzug bringt dich hoch und runter."));
        Topic what = new Topic("what", "What is Lullveins?", "Was ist Lullveins?", NamedTextColor.AQUA, false,
                List.of("A sphere under the world. Heaven above, Hell below, and in the middle the Lullheart.",
                        "It sleeps and dreams in crystal. Sing to it, and it sheds splinters.",
                        "Gorm turns the splinters into drills. I make sure the Heart keeps beating."),
                List.of("Eine Kugel unter der Welt. Oben der Himmel, unten die Hölle, und in der Mitte das Lullherz.",
                        "Es schläft und träumt in Kristall. Wenn man ihm vorsingt, wirft es Splitter ab.",
                        "Gorm macht aus den Splittern Bohrer. Ich sorge dafür, dass das Herz weiterschlägt."));
        TalkAccess.Reply leave = new TalkAccess.Reply(de ? "Zurück nach oben" : "Back to the surface", NamedTextColor.GRAY,
                () -> lv.leave(player), null);
        if (run.complete(player)) {
            String opener = de ? "Alle sechs. Ich spür's bis in die Zähne. Bereit?" : "All six. I can feel it in my teeth. Ready?";
            List<TalkAccess.Reply> actions = List.of(
                    new TalkAccess.Reply(de ? "Das Herz anstimmen!" : "Let the Heart ring!", NamedTextColor.LIGHT_PURPLE,
                            () -> ring(player), de ? "Lass es klingen." : "Let it ring."),
                    TalkAccess.Reply.of(de ? "Gleich." : "In a moment.", NamedTextColor.GRAY,
                            () -> say(player, Npc.YSOLDE, de ? "Ich warte. Das Herz auch." : "I'll wait. So will the Heart.")));
            return new Menu(opener, actions);
        }
        if (run.active(player)) {
            int count = Integer.bitCount(run.pillars(player) & 0b111111);
            String opener = de ? count + " von 6 Säulen singen. Das Herz hört zu." : count + " of 6 pillars sing. The Heart is listening.";
            List<TalkAccess.Reply> actions = new ArrayList<>();
            actions.add(TalkAccess.Reply.of(de ? "Lauf abbrechen" : "Cancel the run", NamedTextColor.RED, () -> {
                run.reset(player);
                say(player, Npc.YSOLDE, de ? "Schon gut. Das Herz wartet. Es hat Zeit." : "That's fine. The Heart waits. It has time.");
            }));
            actions.add(leave);
            List<TalkAccess.Reply> replies = chips(player, Npc.YSOLDE, actions, List.of(how),
                    "Sing them something.", "Sing ihnen was vor.");
            return new Menu(opener, replies);
        }
        String opener = run.done(player) == 0
                ? (de ? "Hörst du es? Das Herz schlägt langsamer, wenn keiner singt." : "Hear that? The Heart beats slower when nobody sings.")
                : (de ? "Du schon wieder. Das Herz erinnert sich an dich." : "You again. The Heart remembers you.");
        List<TalkAccess.Reply> actions = new ArrayList<>();
        actions.add(new TalkAccess.Reply(de ? "Resonanzlauf beginnen" : "Start a Resonance Run", NamedTextColor.LIGHT_PURPLE,
                () -> startRun(player), de ? "Ich bin bereit." : "I'm ready."));
        List<TalkAccess.Reply> replies = chips(player, Npc.YSOLDE, actions, List.of(what, how), null, null);
        if (replies.size() < 5) {
            replies.add(leave);
        }
        if (replies.size() < 5) {
            String bye = de ? "Tschüss." : "Bye.";
            replies.add(new TalkAccess.Reply(bye, NamedTextColor.DARK_GRAY,
                    () -> say(player, Npc.YSOLDE, de ? "Lausch dem Herz. Es lügt nie." : "Listen to the Heart. It never lies."), bye));
        }
        return new Menu(opener, replies);
    }

    private void startRun(Player player) {
        boolean de = LullText.de(player);
        lv.run().start(player);
        int need = lv.run().perPillar();
        sayAll(player, Npc.YSOLDE, de
                ? List.of("Gut. Ab jetzt hört das Erz dir zu.",
                "Bau Erz ab. Manchmal springt eine Stimme heraus: oben Himmelsstimmen, unten Glutstimmen.",
                "Jede Säule will " + need + " Stimmen aus ihrer Hälfte. Drei oben, drei unten. Klick sie an.",
                "Wenn alle sechs singen, komm zurück. Dann lassen wir das Herz klingen.")
                : List.of("Good. From now on the ore listens to you.",
                "Mine ore. Now and then a voice jumps out: Sky Voices up top, Ember Voices down below.",
                "Each pillar wants " + need + " voices from its half. Three up, three down. Click them.",
                "When all six sing, come back. Then we let the Heart ring."));
    }

    private void ring(Player player) {
        if (!lv.run().ring(player)) {
            return;
        }
        boolean de = LullText.de(player);
        try {
            TalkAccess talk = AetherServices.talk();
            if (talk != null && talk.talkingWith(player, Npc.YSOLDE.speaker())) {
                talk.say(player, Npc.YSOLDE.speaker(), de ? "Hör hin..." : "Listen...");
            }
        } catch (RuntimeException | LinkageError ignored) {
            // the show goes on without the bubble
        }
    }

    // ── Gorm: the Core Forge ─────────────────────────────────────────────────────────────────────────────────

    private Menu gorm(Player player) {
        boolean de = LullText.de(player);
        boolean hasDrill = false;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (lv.items().isDrill(item)) {
                hasDrill = true;
                break;
            }
        }
        String opener = hasDrill
                ? (de ? "Zeig her. Der Kopf ist noch zu stumpf, aber das ändern wir." : "Let's see it. The head's still dull, but we'll fix that.")
                : (de ? "Ein Bohrer. Einer. Der wächst mit dir, oder er taugt nichts." : "One drill. Just one. It grows with you, or it's worthless.");
        List<Topic> topics = List.of(
                new Topic("drill", "What can the drill do?", "Was kann der Bohrer?", NamedTextColor.AQUA, false,
                        List.of("The head gives power. Without Head V no netherite block will crack.",
                                "The motor makes it faster. The tank gathers Resonance when you mine ore down here.",
                                "Sneak and right-click an ore: Vein Burst. Then the whole vein sings at once."),
                        List.of("Der Kopf gibt Kraft. Ohne Kopf V kriegst du keinen Netheritblock klein.",
                                "Der Motor macht ihn schneller. Der Tank sammelt Resonanz, wenn du hier unten Erz abbaust.",
                                "Schleichen und Rechtsklick auf Erz: Aderstoß. Dann singt die ganze Ader auf einmal.")),
                new Topic("splinters", "Where do I get splinters?", "Woher krieg ich Splitter?", NamedTextColor.AQUA, false,
                        List.of("From the Heart. Ask Ysolde about the Resonance Run. I just forge."),
                        List.of("Vom Herz. Frag Ysolde nach dem Resonanzlauf. Ich schmiede nur.")),
                new Topic("cost", "What does it cost?", "Was kostet das?", NamedTextColor.AQUA, false,
                        List.of("The first head: 24 splinters and 32 diamonds. After that lapis, emeralds, and at the end netherite.",
                                "Motor and tank want what Hell gives: quartz, gold, netherite."),
                        List.of("Der erste Kopf: 24 Splitter und 32 Diamanten. Danach Lapis, Smaragde und am Ende Netherit.",
                                "Motor und Tank wollen, was die Hölle hergibt: Quarz, Gold, Netherit.")));
        List<TalkAccess.Reply> actions = List.of(new TalkAccess.Reply(de ? "Kernschmiede öffnen" : "Open the Core Forge",
                NamedTextColor.GOLD, () -> lv.forge().open(player), null));
        return new Menu(opener, chips(player, Npc.GORM, actions, topics, "And don't drop the drill.", "Und lass den Bohrer nicht fallen."));
    }

    void gormBark(Player player, String line) {
        say(player, Npc.GORM, line);
    }

    // ── Kalle: the lift ──────────────────────────────────────────────────────────────────────────────────────

    /**
     * What to do in Lullveins, in three sentences (2026-12-03, Robb and David stood on the Core Ring and did not know
     * where to start): pillars, Heart, splinters to Gorm. Kalle says it on the first arrival, and again when asked;
     * the same three steps are the Lullveins page of the Journal ({@link LullJournal}).
     */
    private static List<String> loop(boolean german, boolean first) {
        return german
                ? List.of((first ? "Neues Gesicht! " : "") + "Kurzfassung: Bau Erz ab. Die Stimmen daraus bringen die sechs Säulen zum Klingen, drei oben im Himmel, drei unten in der Hölle.",
                "Singen alle sechs, läutet Ysolde das Herz, und es wirft Lullsplitter ab.",
                "Die Splitter bringst du zu Meister Gorm. Er baut dir einen Bohrer und macht ihn Stück für Stück stärker. Fang bei Ysolde an, im Osten auf dem Ring.")
                : List.of((first ? "New face! " : "") + "Short version: mine ore. The voices in it make the six pillars sing, three up in Heaven, three down in Hell.",
                "When all six sing, Ysolde rings the Heart, and it sheds Lull Splinters.",
                "Take the splinters to Master Gorm. He builds you one drill and makes it stronger piece by piece. Start with Ysolde, east on the ring.");
    }

    /** The first arrival: Kalle, who stands right behind the landing, says the loop once. */
    void welcome(Player player) {
        if (player.getPersistentDataContainer().has(introKey, PersistentDataType.BYTE)) {
            return;
        }
        if (lv.run().done(player) > 0) {
            // Rang the Heart before this lesson existed: they know.
            player.getPersistentDataContainer().set(introKey, PersistentDataType.BYTE, (byte) 1);
            return;
        }
        Bukkit.getScheduler().runTaskLater(lv.plugin(), () -> {
            if (player.isConnected() && lv.isLull(player.getWorld())
                    && !player.getPersistentDataContainer().has(introKey, PersistentDataType.BYTE)) {
                greet(player);
            }
        }, 70L);
    }

    /** Kalle's three sentences and the note that points at the Journal page (also the admin's "intro" test). */
    void greet(Player player) {
        player.getPersistentDataContainer().set(introKey, PersistentDataType.BYTE, (byte) 1);
        boolean german = LullText.de(player);
        List<String> lines = new ArrayList<>(loop(german, true));
        // Robb 2026-12-04: Kalle says on arrival how one gets back to him
        lines.add(german ? "Und wenn du dich verläufst: §d/lullveins§f, und du stehst wieder hier bei mir auf dem Ring."
                : "And if you get lost: §d/lullveins§f, and you stand here with me on the ring again.");
        sayAll(player, Npc.KALLE, lines);
        try {
            HudNotes.show(player, BarChrome.Icon.CRYSTAL, LullText.c("§dLullveins"), NamedTextColor.LIGHT_PURPLE,
                    List.of(LullText.c(german ? "§7Steht auch im Journal:" : "§7It is in your Journal too:"),
                            LullText.c("§fAtlas §8› §fLullveins")), 240);
        } catch (RuntimeException | LinkageError ignored) {
            // no note without the pack-drawn HUD: Kalle answers the question any time
        }
    }

    private Menu kalle(Player player) {
        boolean de = LullText.de(player);
        // not his own name first (the badge carries it): who comes first at the cage, in his order
        String opener = de ? "Ich, die Kurbel, die Kette. In der Reihenfolge."
                : "Me, the crank, the chain. In that order.";
        List<Topic> topics = List.of(
                new Topic("todo", "What do I do down here?", "Was mach ich hier unten?", NamedTextColor.YELLOW, true,
                        loop(false, false), loop(true, false)),
                new Topic("ride", "How do I ride?", "Wie fahr ich?", NamedTextColor.YELLOW, false,
                        List.of("The cages never stop for long. Left goes up, right goes down: step on when one waits at the rail.",
                                "Sneak at a stop to get off. At the last stop it sets you down itself. The crank does the rest. And me."),
                        List.of("Die Körbe halten nie lang. Links geht's rauf, rechts runter: steig ein, wenn einer am Geländer wartet.",
                                "Schleichen an einer Station, dann steigst du aus. An der letzten setzt er dich selbst ab. Den Rest macht die Kurbel. Und ich.")),
                new Topic("story", "Tell me something.", "Erzähl was.", NamedTextColor.YELLOW, true,
                        List.of(LullLift.kalleLineEn()), List.of(LullLift.kalleLineDe())),
                new Topic("back", "How do I get back here?", "Wie komm ich hierher zurück?", NamedTextColor.YELLOW, false,
                        List.of("§d/lullveins§f. From anywhere down here, straight back to my crank. §d/lullveins leave§f takes you up to the isle."),
                        List.of("§d/lullveins§f. Von überall hier unten direkt zurück an meine Kurbel. §d/lullveins leave§f bringt dich hoch auf die Insel.")),
                new Topic("fall", "And if I fall?", "Und wenn ich falle?", NamedTextColor.YELLOW, false,
                        List.of("Then you fall slowly. The Heart catches everyone down here. Just not your dignity."),
                        List.of("Dann fällst du langsam. Das Herz fängt hier jeden auf. Nur die Würde nicht.")));
        // His old crew's things in the Stollen (LullFinds): the task once the player owns a drill, then its state.
        List<TalkAccess.Reply> actions = new ArrayList<>();
        LullFinds finds = lv.finds();
        if (finds != null && lv.cfg().getBoolean("finds.enabled", true) && finds.kalleCares(player)) {
            int stage = finds.crew(player);
            String label;
            if (stage < LullFinds.CREW_ACTIVE) {
                opener = de ? "Moment mal. Der Bohrer da!" : "Hold on. That drill!";
                label = de ? "Was ist mit dem Bohrer?" : "What about the drill?";
            } else {
                label = de ? "Deine alte Truppe" : "Your old crew";
            }
            actions.add(new TalkAccess.Reply(label, NamedTextColor.LIGHT_PURPLE, () -> {
                sayAll(player, Npc.KALLE, finds.kalle(player));
                reoffer(player, Npc.KALLE);
            }, label));
        }
        // The daily hunt (LullHunt): where today's geode nest sings.
        LullHunt hunt = lv.hunt();
        String huntLine = hunt == null ? null : hunt.kalle(player);
        if (huntLine != null) {
            String label = de ? "Die Tagesjagd" : "The daily hunt";
            actions.add(new TalkAccess.Reply(label, NamedTextColor.LIGHT_PURPLE, () -> {
                String line = lv.hunt().kalle(player);
                if (line != null) {
                    sayAll(player, Npc.KALLE, List.of(line));
                }
                reoffer(player, Npc.KALLE);
            }, label));
        }
        return new Menu(opener, chips(player, Npc.KALLE, actions, topics, "Don't forget to hold on!", "Festhalten nicht vergessen!"));
    }

    // ── Talk helpers ─────────────────────────────────────────────────────────────────────────────────────────

    private TalkAccess.Speaker speaker(Npc npc) {
        Supplier<Location> anchor = () -> FancyBody.location(npc.body());
        return new TalkAccess.Speaker(npc.speaker(), npc.display, npc.color, npc.voice, anchor);
    }

    /** No talk running with this NPC: every topic may be asked again. */
    private void freshTalk(Player player, Npc npc) {
        try {
            TalkAccess talk = AetherServices.talk();
            if (talk != null && talk.talkingWith(player, npc.speaker())) {
                return;
            }
        } catch (RuntimeException | LinkageError ignored) {
            // no talk: nothing to remember either
        }
        Set<String> done = asked.get(player.getUniqueId());
        if (done != null) {
            done.removeIf(k -> k.startsWith(npc.id + ":"));
        }
    }

    /** Opens the bubble with a line and chips. False when there is no bubble for this player. */
    private boolean open(Player player, Npc npc, String line, List<TalkAccess.Reply> replies) {
        try {
            TalkAccess talk = AetherServices.talk();
            if (talk == null || !talk.bubbles(player)) {
                return false;
            }
            talk.registerSpeaker(speaker(npc));
            if (talk.recentlyPicked(player)) {
                return true;
            }
            if (talk.hasReplies(player, npc.speaker())) {
                talk.pulse(player);
                return true;
            }
            if (!talk.say(player, npc.speaker(), line)) {
                return false;
            }
            if (!replies.isEmpty()) {
                talk.replies(player, npc.speaker(), replies);
            }
            return true;
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    private void say(Player player, Npc npc, String line) {
        sayAll(player, npc, List.of(line));
    }

    private void sayAll(Player player, Npc npc, List<String> lines) {
        try {
            TalkAccess talk = AetherServices.talk();
            if (talk != null && talk.bubbles(player)) {
                talk.registerSpeaker(speaker(npc));
                boolean ok = true;
                for (String line : lines) {
                    ok &= talk.say(player, npc.speaker(), line);
                }
                if (ok) {
                    return;
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // fall back to chat
        }
        for (String line : lines) {
            Spoken.line(player, LullText.c(npc.color + npc.name(player) + " §8» §7" + line));
        }
    }

    private void bark(Npc npc, World world, String de, String en) {
        Location at = FancyBody.location(npc.body());
        if (at == null) {
            return;
        }
        List<Player> near = new ArrayList<>();
        for (Player p : world.getPlayers()) {
            if (p.getLocation().distanceSquared(at) < 24 * 24) {
                near.add(p);
            }
        }
        if (near.isEmpty()) {
            return;
        }
        try {
            TalkAccess talk = AetherServices.talk();
            if (talk != null) {
                talk.registerSpeaker(speaker(npc));
                List<Player> german = near.stream().filter(LullText::de).toList();
                List<Player> english = near.stream().filter(p -> !LullText.de(p)).toList();
                if (!german.isEmpty()) {
                    talk.bark(npc.speaker(), de, german, 60);
                }
                if (!english.isEmpty()) {
                    talk.bark(npc.speaker(), en, english, 60);
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // no bark without Core talk
        }
    }

}
