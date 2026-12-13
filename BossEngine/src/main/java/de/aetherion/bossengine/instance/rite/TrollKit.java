package de.aetherion.bossengine.instance.rite;

import de.aetherion.bossengine.combat.BossHits;
import de.aetherion.bossengine.instance.BossInstance;
import de.aetherion.core.api.Vfx;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Bridge Troll, the rich one, "Keeper of the Toll". Everything is money: he leaks coins when he walks, swings a
 * fan of gold, rolls a coin as tall as a man down the road at you and in the storm rides a vortex of his own
 * fortune. Gold, chain and toll wood; nothing glows blue, nothing burns.
 *
 * <p>Everything he shows is his own: the toll gate he comes down through, the chains, the chest of takings, every
 * coin and the heaps that bury him are modelled props ({@code troll/...}), from the rite at the altar to the last
 * coin on his grave. No stretched block, no item sprite, no outline.
 */
final class TrollKit extends RiteKit {

    private static final Color GOLD = Color.fromRGB(255, 204, 64);
    private static final Color AMBER = Color.fromRGB(214, 150, 40);
    private static final Color PALE = Color.fromRGB(255, 238, 176);
    private static final String COIN = "troll/coin";
    private static final String TOLL = "troll/toll";

    /** The gate's size: 4.3 blocks between the outsides of its posts, 3.9 high. */
    private static final float GATE = 3.0f;
    private static final float POST_X = 19.25f / 32f * GATE;
    private static final float POST_TOP = 42f / 32f * GATE;
    private static final float BAR_Y = 25.25f / 32f * GATE;
    private static final float CHEST = 2.0f;
    private static final float CHEST_Z = 2.4f;
    private static final float LINK = 2.0f;
    private static final int LINKS = 6;
    private static final int MAX_COINS = 34;

    private final List<ItemDisplay> coinsOnFloor = new ArrayList<>();
    private Location lastCoin;
    private int casts;
    private Move move = Move.NONE;
    private double sweepYaw;
    private Location rollFrom;
    private Vector rollDir;
    private Coin coin;
    private Vortex vortex;
    private SlamRing slamRing;

    private enum Move { NONE, SWEEP, SPIN, ROLL }

    TrollKit(BossInstance instance) {
        super(instance);
    }

    /** He fights on a bridge: a stuck-hop could carry him over the rail. */
    @Override
    protected boolean hops() {
        return false;
    }

    /** He is heavy and he knows it: a third more time between his leaps than his file gives him. */
    @Override
    public double pace() {
        return 1.5;
    }

    /* ================================================================== coins */

    private static Quaternionf lying(double yaw) {
        return new Quaternionf().rotateY((float) yaw).rotateX((float) (Math.PI / 2));
    }

    /** A coin (or the big toll) with its middle on {@code centre}, whichever way it is turned. */
    private static Matrix4f disc(String key, Vector3f centre, Quaternionf rot, float size) {
        float half = (TOLL.equals(key) ? 22f : 7f) / 32f * size;
        Vector3f foot = rot.transform(new Vector3f(0f, half, 0f));
        return Stage.prop(key, new Vector3f(centre).sub(foot), rot, size);
    }

    /** A coin thrown from {@code start} (measured from {@code floor}): it flies, lands on its face and lies a while. */
    private static Stage.Toss throwCoin(Stage stage, Location floor, Vector3f start, Vector3f vel, float size, int rest) {
        ItemDisplay d = stage.prop(floor, COIN, null, 15);
        if (d == null) {
            return null;
        }
        return fling(stage, d, start, vel, size, rest);
    }

    /** Sends a coin that is already there on its way. */
    private static Stage.Toss fling(Stage stage, ItemDisplay d, Vector3f start, Vector3f vel, float size, int rest) {
        Stage.Toss toss = stage.tossProp(d, COIN, size, start, vel);
        toss.lie = new Quaternionf().rotateX((float) (Math.PI / 2));
        toss.rest = rest;
        toss.spin = 0.55f;
        return toss;
    }

    /** Coins flung out in a ring from a point over {@code floor}. */
    private static void coinBurst(Stage stage, Location floor, Vector3f from, int count, double speed, double lift, int rest) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count + rng.nextDouble(-0.1, 0.1);
            double s = speed * rng.nextDouble(0.7, 1.3);
            throwCoin(stage, floor, from, Stage.v(Math.cos(a) * s, lift * rng.nextDouble(0.7, 1.2), Math.sin(a) * s),
                    (float) rng.nextDouble(0.9, 1.3), rest);
        }
        Fx.burst(floor.clone().add(from.x, from.y, from.z), Fx.Bit.COIN, GOLD, Math.max(3, count / 3), speed * 0.8, 0.4, 16);
    }

    private void coinBurst(Location floor, int count, double speed, double lift) {
        coinBurst(stage, floor, Stage.v(0, 0.5, 0), count, speed, lift, 26);
    }

    /* ================================================================== look */

    /** Only the bare mob of a server without bodies is dressed: gold armour, nothing hung on him. */
    @Override
    protected void dress(LivingEntity boss) {
        EntityEquipment eq = boss.getEquipment();
        if (eq != null) {
            eq.setHelmet(rich(Material.GOLDEN_HELMET, TrimPattern.SNOUT));
            eq.setChestplate(rich(Material.GOLDEN_CHESTPLATE, TrimPattern.SNOUT));
            eq.setBoots(rich(Material.GOLDEN_BOOTS, TrimPattern.RIB));
            eq.setHelmetDropChance(0f);
            eq.setChestplateDropChance(0f);
            eq.setBootsDropChance(0f);
        }
    }

    private static ItemStack rich(Material material, TrimPattern pattern) {
        ItemStack stack = new ItemStack(material);
        if (stack.getItemMeta() instanceof ArmorMeta meta) {
            meta.setTrim(new ArmorTrim(TrimMaterial.EMERALD, pattern));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @Override
    protected void ambient(LivingEntity boss, int age) {
        Location feet = boss.getLocation();
        if (age % 12 == 0 && (lastCoin == null || lastCoin.getWorld() != feet.getWorld()
                || lastCoin.distanceSquared(feet) > 1.0)) {
            lastCoin = feet.clone();
            leakCoin(boss);
        }
    }

    /** He leaks money where he walks: a coin drops off the sack, bounces, lies there a while. */
    private void leakCoin(LivingEntity boss) {
        coinsOnFloor.removeIf(d -> !Stage.alive(d));
        if (coinsOnFloor.size() > 9) {
            return;
        }
        Location floor = Stage.ground(boss.getLocation());
        Location hip = bodyPoint(bodyFeet(boss), 0.2, 0, -0.4);
        Vector3f start = Stage.offset(floor, hip).add(0, (float) (boss.getHeight() * 0.45), 0);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Stage.Toss toss = throwCoin(stage, floor, start,
                Stage.v(rng.nextDouble(-0.08, 0.08), 0.12, rng.nextDouble(-0.08, 0.08)), 0.95f, 70);
        if (toss != null) {
            coinsOnFloor.add((ItemDisplay) toss.d);
            toss.onLand = () -> Stage.sound(floor, Sound.ITEM_ARMOR_EQUIP_GOLD, 0.35f, 1.7f);
        }
    }

    /* ================================================================== the toll gate (rite and arrival) */

    /** Where the {@code i}-th coin of the rain comes to lie: a loose spiral round the gate. */
    private static Vector3f coinSpot(int i) {
        double a = i * 2.39996;
        double r = 1.3 + (i % 7) * 0.45;
        return Stage.v(Math.cos(a) * r, 0.03, Math.sin(a) * r);
    }

    /**
     * The toll gate, its chains, the chest of takings and the heaps beside it: what stands at the altar while the
     * toll is rung, and what he comes down through.
     */
    private static final class TollSet {
        private static final float[][] PILE_AT = {{-2.6f, 1.5f}, {2.8f, -1.3f}};
        final Stage stage;
        final Location floor;
        final ItemDisplay[] posts = new ItemDisplay[2];
        final ItemDisplay[] piles = new ItemDisplay[2];
        final List<ItemDisplay> chains = new ArrayList<>();
        final List<ItemDisplay> coins = new ArrayList<>();
        ItemDisplay bar;
        ItemDisplay chest;
        float gateY;

        TollSet(Stage stage, Location floor) {
            this.stage = stage;
            this.floor = floor;
        }

        /**
         * The gate {@code sink} blocks under the floor (0: it stands), hauled {@code lift} off the ground by its
         * chains and its posts pulled {@code lean} inward.
         */
        void gate(float sink, float lift, float lean, int interp) {
            gateY = lift - sink;
            for (int i = 0; i < 2; i++) {
                float side = i == 0 ? 1f : -1f;
                Matrix4f m = Stage.prop("troll/post", Stage.v(side * POST_X, gateY, 0),
                        new Quaternionf().rotateZ(side * lean), GATE);
                if (posts[i] == null) {
                    posts[i] = stage.prop(floor, "troll/post", m, 12);
                } else {
                    Stage.push(posts[i], m, interp);
                }
            }
            Matrix4f m = Stage.prop("troll/bar", Stage.v(0, BAR_Y + gateY, 0), new Quaternionf(), GATE);
            if (bar == null) {
                bar = stage.prop(floor, "troll/bar", m, 12);
            } else {
                Stage.push(bar, m, interp);
            }
        }

        /** The chains on the post tops, {@code drop} blocks above where they bite; {@code jitter}: how hard they shake. */
        void chains(float drop, float jitter, int interp) {
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            boolean fresh = chains.isEmpty();
            for (int i = 0; i < 2 * LINKS; i++) {
                float side = i < LINKS ? 1f : -1f;
                int n = i % LINKS;
                float jx = jitter <= 0 ? 0f : (float) rng.nextDouble(-jitter, jitter) * (n + 1) / LINKS;
                float jz = jitter <= 0 ? 0f : (float) rng.nextDouble(-jitter, jitter) * (n + 1) / LINKS;
                Matrix4f m = Stage.prop("troll/chain",
                        Stage.v(side * POST_X + jx, POST_TOP + gateY + LINK * (n + 1) - 0.1f + drop, jz),
                        Stage.yaw(n % 2 == 0 ? 0 : Math.PI / 2), LINK);
                if (fresh) {
                    chains.add(stage.prop(floor, "troll/chain", m, 12));
                } else {
                    Stage.push(chains.get(i), m, interp);
                }
            }
        }

        /** The chest before the gate, {@code y} over the floor, pressed to {@code squash} of its height. */
        void chest(float y, float squash, int interp) {
            Matrix4f m = Stage.prop("troll/chest", Stage.v(0, y, CHEST_Z), new Quaternionf(),
                    CHEST * (1f + (1f - squash) * 0.4f), CHEST * squash, CHEST * (1f + (1f - squash) * 0.4f));
            if (chest == null) {
                chest = stage.prop(floor, "troll/chest", m, 13);
            } else {
                Stage.push(chest, m, interp);
            }
        }

        void pile(int i, float size, int interp) {
            Matrix4f m = Stage.prop("troll/pile", Stage.v(PILE_AT[i][0], 0, PILE_AT[i][1]), Stage.yaw(i * 1.1), size);
            if (piles[i] == null) {
                piles[i] = stage.prop(floor, "troll/pile", m, 15);
            } else {
                Stage.push(piles[i], m, interp);
            }
        }

        /** The {@code i}-th coin of the rain, already lying where it fell. */
        void lay(int i) {
            coins.add(stage.prop(floor, COIN, disc(COIN, coinSpot(i), lying(i * 1.3), 1.1f), 15));
        }

        /** The {@code i}-th coin of the rain comes down out of the sky and stays. */
        void rain(int i, int stay) {
            Vector3f spot = coinSpot(i);
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            Stage.Toss toss = throwCoin(stage, floor, Stage.v(spot.x, rng.nextDouble(9, 12), spot.z), Stage.v(0, -0.15, 0),
                    1.1f, stay);
            if (toss != null) {
                coins.add((ItemDisplay) toss.d);
                if (i % 2 == 0) {
                    toss.onLand = () -> Stage.sound(floor, Sound.ITEM_ARMOR_EQUIP_GOLD, 0.45f,
                            1.5f + (float) rng.nextDouble(0.4));
                }
            }
        }

        void drop(ItemDisplay d) {
            if (d != null) {
                stage.remove(d);
            }
        }

        void clear() {
            drop(posts[0]);
            drop(posts[1]);
            drop(bar);
            drop(chest);
            drop(piles[0]);
            drop(piles[1]);
            posts[0] = null;
            posts[1] = null;
            bar = null;
            chest = null;
            piles[0] = null;
            piles[1] = null;
            for (ItemDisplay d : chains) {
                drop(d);
            }
            chains.clear();
            for (ItemDisplay d : coins) {
                drop(d);
            }
            coins.clear();
        }
    }

    /**
     * The rite at the altar, before he is there: the toll is rung. His gate comes up out of the ground, chains run
     * down out of the dusk onto its posts, the chest of takings drops in front of it, and then it rains money, a
     * coin at a time and then by the handful, until something very heavy is on the chains and hauls the whole gate
     * a hand's breadth off the ground.
     */
    static Stage.Anim rite(Stage stage, Location altar, int total) {
        Location floor = Stage.ground(altar);
        TollSet set = new TollSet(stage, floor);
        int chainsAt = (int) (total * 0.22);
        int chestAt = (int) (total * 0.34);
        int hauledAt = (int) (total * 0.8);
        return new Stage.Anim() {
            private int coins;
            private Fx.Zone zone;
            private final float[] pile = new float[2];

            @Override
            public boolean tick(int t) {
                double u = t / (double) total;
                if (t == 1) {
                    set.gate(4.4f, 0f, 0f, 0);
                    Stage.sound(floor, Sound.BLOCK_BELL_USE, 1.6f, 0.5f);
                    Stage.sound(floor, Sound.BLOCK_BELL_RESONATE, 1.2f, 0.5f);
                }
                if (t == 3) {
                    set.gate(0f, 0f, 0f, 34);
                    Stage.sound(floor, Sound.BLOCK_PISTON_EXTEND, 1.2f, 0.5f);
                }
                if (t > 3 && t < 38 && t % 6 == 0) {
                    for (int side = -1; side <= 1; side += 2) {
                        Location foot = floor.clone().add(side * POST_X, 0.2, 0);
                        Vfx.chips(foot, Stage.floor(floor), 6, 0.3);
                        Stage.sound(foot, Sound.BLOCK_GRAVEL_BREAK, 0.9f, 0.6f);
                    }
                }
                if (t == 38) {
                    Stage.sound(floor, Sound.BLOCK_WOOD_PLACE, 1.4f, 0.5f);
                    Stage.sound(floor, Sound.ENTITY_IRON_GOLEM_STEP, 1.2f, 0.5f);
                    Fx.shock(floor.clone().add(0, 0.06, 0), AMBER, 0.6, 3.4, 9);
                }
                if (t == chainsAt) {
                    set.chains(14f, 0f, 0);
                }
                if (t == chainsAt + 2) {
                    set.chains(0f, 0f, 9);
                    Stage.sound(floor.clone().add(0, 8, 0), Sound.BLOCK_CHAIN_PLACE, 1.6f, 0.5f);
                }
                if (t == chainsAt + 11) {
                    for (int side = -1; side <= 1; side += 2) {
                        Location top = floor.clone().add(side * POST_X, POST_TOP, 0);
                        Stage.sound(top, Sound.BLOCK_CHAIN_BREAK, 1.2f, 0.5f);
                        Fx.burst(top, Fx.Bit.SPARK, PALE, 5, 0.16, 0.35, 10);
                    }
                    Stage.sound(floor, Sound.BLOCK_ANVIL_PLACE, 0.8f, 0.6f);
                }
                if (t == chestAt) {
                    set.chest(9f, 1f, 0);
                }
                if (t == chestAt + 1) {
                    set.chest(0f, 1f, 6);
                }
                if (t == chestAt + 7) {
                    set.chest(0f, 0.82f, 2);
                    Location here = floor.clone().add(0, 0, CHEST_Z);
                    Stage.sound(here, Sound.BLOCK_CHEST_CLOSE, 1.4f, 0.5f);
                    Stage.sound(here, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.3f, 0.6f);
                    coinBurst(stage, floor, Stage.v(0, 0.9, CHEST_Z), 6, 0.14, 0.32, 40);
                    Fx.shock(here.clone().add(0, 0.06, 0), GOLD, 0.3, 1.8, 7);
                }
                if (t == chestAt + 9) {
                    set.chest(0f, 1f, 3);
                }
                if (u >= 0.4 && t <= total && coins < MAX_COINS) {
                    int gap = u < 0.6 ? 7 : u < 0.8 ? 4 : 2;
                    if (t % gap == 0) {
                        set.rain(coins++, total + 80);
                    }
                }
                for (int i = 0; i < 2; i++) {
                    int from = (int) (total * (i == 0 ? 0.5 : 0.64));
                    if (t >= from && t <= total && (t - from) % 16 == 0 && pile[i] < (i == 0 ? 1.6f : 1.2f)) {
                        boolean first = pile[i] == 0f;
                        pile[i] = first ? 0.45f : pile[i] + 0.28f;
                        if (first) {
                            set.pile(i, 0.05f, 0);
                        }
                        set.pile(i, pile[i], 8);
                        Stage.sound(floor, Sound.ITEM_ARMOR_EQUIP_GOLD, 0.6f, 0.8f + pile[i] * 0.3f);
                    }
                }
                if (t % 40 == 0 && t <= total) {
                    // the toll bell, a little louder every time
                    Stage.sound(floor, Sound.BLOCK_BELL_USE, (float) (1.4 + u * 0.8), 0.5f);
                    Fx.shock(floor.clone().add(0, 0.05, 0), AMBER, 0.5, 3.0 + u * 2.5, 10);
                }
                if (u >= 0.62 && t < hauledAt && t % 3 == 0 && !set.chains.isEmpty()) {
                    set.chains(0f, (float) (0.03 + (u - 0.62) * 0.6), 3);
                    if (t % 9 == 0) {
                        Stage.sound(floor.clone().add(0, 7, 0), Sound.BLOCK_CHAIN_STEP, 1.4f, (float) (0.5 + (u - 0.62) * 1.5));
                    }
                }
                if (t == hauledAt) {
                    // something very heavy is on the chains now: they go taut and the gate comes off the ground
                    set.gate(0f, 0.25f, 0.07f, 8);
                    set.chains(0f, 0f, 8);
                    Stage.sound(floor, Sound.BLOCK_CHAIN_PLACE, 1.8f, 0.5f);
                    Stage.sound(floor, Sound.BLOCK_WOODEN_DOOR_OPEN, 1.4f, 0.5f);
                    zone = Fx.zone(floor.clone().add(0, 0.05, 0), 3.2, GOLD);
                }
                if (zone != null) {
                    zone.tick();
                }
                if (t >= (int) (total * 0.9) && t <= total && t % 6 == 0) {
                    Stage.sound(floor.clone().add(0, 10, 0), Sound.ENTITY_RAVAGER_STEP, 1.8f, 0.5f);
                }
                return false;
            }

            @Override
            public void end() {
                if (zone != null) {
                    zone.end();
                }
            }
        };
    }

    /* ================================================================== arrival: the toll is due */

    /** The tick he lets go of the chains, and the tick he comes down through his gate. */
    private static final int DROP = 20;
    private static final int LAND = DROP + 9;

    private TollSet set;
    private Fx.Zone landing;

    /** The sun goes down over his bridge: golden while he counts, burning once he rages. */
    @Override
    protected long skyHour(boolean late) {
        return late ? 12_950L : 12_300L;
    }

    @Override
    protected int arrivalTicks() {
        return LAND + 52;
    }

    /**
     * The rite has put up his gate and rung the toll; something heavy hangs on the chains. The bell tolls once
     * more, the chains scream, money comes down ahead of him, and then he does: straight through his own gate. The
     * posts go over, the bar bursts, the chest goes flat under him. He kneels in what is left, stands up out of
     * it, hoists the axe and bellows.
     */
    @Override
    protected void arrivalStart(LivingEntity boss, Location at) {
        de.aetherion.core.api.Vfx.own(at, "boss.troll.arrive", 2.5f, 1.0f);
        boolean staged = RitePrelude.take(at);
        place(boss, at.clone().add(0, 26, 0));
        // he hangs far over the bridge until he drops: nobody sees him wait up there
        bodyPresence(0.01);
        move("fall", 20);
        Location floor = Stage.ground(at);
        set = new TollSet(stage, floor);
        if (staged) {
            set.gate(0f, 0.25f, 0.07f, 0);
            set.chains(0f, 0f, 0);
            set.chest(0f, 1f, 0);
            set.pile(0, 1.6f, 0);
            set.pile(1, 1.2f, 0);
            for (int i = 0; i < MAX_COINS; i++) {
                set.lay(i);
            }
        } else {
            // called without a rite: the gate shoots up, the chains and the chest are simply there
            set.gate(4.4f, 0f, 0f, 0);
            set.chains(0f, 0f, 0);
            set.chest(0f, 1f, 0);
            set.pile(0, 1.2f, 0);
            set.pile(1, 0.9f, 0);
            for (int i = 0; i < 14; i++) {
                set.lay(i);
            }
        }
        landing = Fx.zone(floor.clone().add(0, 0.05, 0), 3.2, GOLD);
        Stage.sound(floor, Sound.BLOCK_BELL_USE, 2.0f, 0.5f);
        Stage.sound(floor, Sound.BLOCK_BELL_RESONATE, 1.6f, 0.5f);
    }

    @Override
    protected void arrivalTick(LivingEntity boss, Location at, int t) {
        Location floor = Stage.ground(at);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (landing != null) {
            landing.tick();
        }
        if (set != null && t == 2) {
            set.gate(0f, 0.3f, 0.08f, 6);
            set.chains(0f, 0f, 6);
        }
        if (set != null && t > 8 && t < DROP + 4 && t % 2 == 0) {
            // he is coming down the chains hand over hand: they shake harder with every yard
            set.chains(0f, 0.05f + t * 0.008f, 2);
        }
        if (set != null && t == 10) {
            set.gate(0f, 0.5f, 0.16f, 8);
            Stage.sound(floor, Sound.BLOCK_WOODEN_DOOR_OPEN, 1.5f, 0.5f);
        }
        if (t < DROP) {
            if (t % 2 == 0) {
                // money comes down ahead of him
                double a = rng.nextDouble(Math.PI * 2);
                double r = rng.nextDouble(0.4, 3.4);
                throwCoin(stage, floor, Stage.v(Math.cos(a) * r, rng.nextDouble(9, 13), Math.sin(a) * r),
                        Stage.v(0, -0.25, 0), 1.1f, LAND - t + 4);
                if (t % 4 == 0) {
                    Stage.sound(floor, Sound.ITEM_ARMOR_EQUIP_GOLD, 0.45f, 1.5f + (float) rng.nextDouble(0.4));
                }
            }
            if (t % 3 == 0) {
                Stage.sound(floor.clone().add(0, 8, 0), Sound.BLOCK_CHAIN_STEP, 1.6f, 0.5f + t * 0.04f);
            }
        }
        if (t == DROP - 2) {
            bodyPresence(1.0);
        }
        if (t == DROP) {
            Stage.sound(floor, Sound.ENTITY_PIGLIN_BRUTE_ANGRY, 1.6f, 0.5f);
            if (landing != null) {
                landing.flash();
            }
        }
        if (t >= DROP && t < LAND) {
            double u = Stage.easeIn((t - DROP) / (double) (LAND - DROP - 1));
            place(boss, at.clone().add(0, 26 * (1.0 - u), 0));
        }
        if (t == LAND) {
            place(boss, at);
            move("land", 36);
            if (landing != null) {
                landing.end();
                landing = null;
            }
            Stage.sound(floor, Sound.BLOCK_ANVIL_LAND, 1.5f, 0.5f);
            Stage.sound(floor, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.8f);
            Stage.sound(floor, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.4f, 0.6f);
            Stage.sound(floor, Sound.BLOCK_BELL_RESONATE, 1.6f, 0.5f);
            Stage.sound(floor, Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1.2f, 0.6f);
            crashThrough(floor);
            impact(floor, GOLD, 7.0);
            cracks(floor, 9, 5.5, 80);
        }
        if (set != null && t == LAND + 3) {
            set.drop(set.chest);
            set.chest = null;
        }
        if (set != null && t == LAND + 9) {
            for (ItemDisplay d : set.chains) {
                set.drop(d);
            }
            set.chains.clear();
        }
        if (t > LAND && t < LAND + 22 && t % 5 == 0) {
            // dust hangs over the wreck while he kneels in it
            Vfx.mist(floor.clone().add(rng.nextDouble(-1.5, 1.5), 0.5, rng.nextDouble(-1.5, 1.5)), Vfx.ASH, 1.6,
                    new Vector(0, 0.03, 0), 30);
        }
        if (t == LAND + 18) {
            Stage.sound(floor, Sound.ENTITY_PIGLIN_BRUTE_AMBIENT, 1.4f, 0.5f);
            Stage.sound(floor, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.2f, 0.6f);
        }
        if (t == LAND + 36) {
            // up comes the axe
            move("hoist", 10);
            Stage.sound(floor, Sound.ITEM_ARMOR_EQUIP_CHAIN, 1.4f, 0.5f);
            Stage.sound(floor, Sound.ITEM_TRIDENT_RETURN, 1.0f, 0.5f);
        }
        if (set != null && t == LAND + 40) {
            // what is left of the gate goes back into the ground it came out of
            for (int i = 0; i < 2; i++) {
                float side = i == 0 ? 1f : -1f;
                Stage.push(set.posts[i], Stage.prop("troll/post", Stage.v(side * (POST_X + 0.3f), -0.9f, 0),
                        new Quaternionf().rotateZ(-side * 1.45f), GATE), 10);
            }
        }
        if (t == LAND + 46) {
            Location axe = modelPoint(boss, "weapon", 1.3);
            Fx.stamp(axe, Fx.Mark.POP, PALE, 1.1, 8);
            Fx.burst(axe, Fx.Bit.SPARK, GOLD, 8, 0.2, 0.4, 12);
            Stage.sound(axe, Sound.BLOCK_ANVIL_USE, 1.2f, 1.4f);
        }
    }

    /** He comes down through his own gate: posts over, bar in splinters, chest flat, chains torn up into the sky. */
    private void crashThrough(Location floor) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (set == null) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? 1f : -1f;
            Stage.push(set.posts[i], Stage.prop("troll/post", Stage.v(side * (POST_X + 0.3f), 0.25f, 0),
                    new Quaternionf().rotateZ(-side * 1.45f), GATE), 5);
            Location foot = floor.clone().add(side * POST_X, 0.3, 0);
            Vfx.chips(foot, Stage.floor(floor), 10, 0.5);
        }
        set.drop(set.bar);
        set.bar = null;
        for (int i = 0; i < 10; i++) {
            ItemDisplay splinter = stage.prop(floor, "troll/splinter", null, 12);
            if (splinter == null) {
                continue;
            }
            double a = rng.nextDouble(Math.PI * 2);
            double s = rng.nextDouble(0.2, 0.42);
            Stage.Toss toss = stage.tossProp(splinter, "troll/splinter", (float) rng.nextDouble(1.6, 2.6),
                    Stage.v(rng.nextDouble(-1.4, 1.4), BAR_Y, 0), Stage.v(Math.cos(a) * s, rng.nextDouble(0.25, 0.5), Math.sin(a) * s));
            toss.lie = new Quaternionf().rotateZ((float) (Math.PI / 2));
            toss.rest = 44;
        }
        // the chains tear loose and whip back up into the sky
        for (int i = 0; i < set.chains.size(); i++) {
            float side = i < LINKS ? 1f : -1f;
            int n = i % LINKS;
            Stage.push(set.chains.get(i), Stage.prop("troll/chain",
                    Stage.v(side * (POST_X + 1.5f), POST_TOP + LINK * (n + 1) + 30f, 0), Stage.yaw(n * 0.9), LINK), 8);
        }
        set.chest(0f, 0.12f, 2);
        coinBurst(stage, floor, Stage.v(0, 0.4, CHEST_Z), 14, 0.36, 0.55, 30);
        for (int i = 0; i < 2; i++) {
            if (set.piles[i] != null) {
                Stage.push(set.piles[i], Stage.prop("troll/pile", Stage.v(TollSet.PILE_AT[i][0] * 1.5f, 0, TollSet.PILE_AT[i][1] * 1.5f),
                        Stage.yaw(i * 1.1 + 1.0), 2.2f, 0.05f, 2.2f), 6);
            }
        }
        // every coin that lay there jumps
        for (int i = 0; i < set.coins.size(); i++) {
            ItemDisplay d = set.coins.get(i);
            if (!Stage.alive(d)) {
                continue;
            }
            Vector3f spot = coinSpot(i);
            double len = Math.max(0.3, Math.sqrt(spot.x * spot.x + spot.z * spot.z));
            double s = rng.nextDouble(0.2, 0.42);
            fling(stage, d, spot, Stage.v(spot.x / len * s, rng.nextDouble(0.3, 0.6), spot.z / len * s), 1.1f, 30);
        }
        set.coins.clear();
        Fx.fling(floor.clone().add(0, 0.5, 0), Fx.Bit.COIN, GOLD, 14, Fx.UP, 0.9, 0.42, 0.04, 0.45, 22);
    }

    @Override
    protected void arrivalEnd(LivingEntity boss, Location at) {
        bodyPresence(1.0);
        if (landing != null) {
            landing.end();
            landing = null;
        }
        if (set != null) {
            set.clear();
            set = null;
        }
        titleCard(boss, "&6&lBridge Troll", "Keeper of the Toll", "Hüter des Zolls");
        Location floor = Stage.ground(at);
        Stage.sound(floor, Sound.ENTITY_PIGLIN_BRUTE_ANGRY, 1.8f, 0.4f);
        Stage.sound(floor, Sound.ENTITY_RAVAGER_ROAR, 1.2f, 0.6f);
        Fx.shock(floor.clone().add(0, 0.12, 0), GOLD, 1.0, 9.0, 14);
        Vfx.wave(floor.clone().add(0, 0.15, 0), GOLD, 9.0, 16);
        coinBurst(floor, 14, 0.3, 0.6);
    }

    /** The axe comes down out of the air into a bellow, arms wide. */
    @Override
    protected void arrived(LivingEntity boss) {
        move("roar", 44);
    }

    /* ================================================================== signature: sweep / spin / the rolling coin */

    /** A coin laid on the floor as part of a tell: where it lies and how it is turned. */
    private record Laid(ItemDisplay d, Vector3f at, double yaw) {
    }

    private final List<Laid> fan = new ArrayList<>();
    private final List<Laid> road = new ArrayList<>();
    private Location tellFloor;
    private Fx.Zone ring;

    @Override
    protected int cooldown(boolean late) {
        return late ? 250 : 320;
    }

    @Override
    protected int begin(LivingEntity boss, List<Player> near, boolean late) {
        Location at = boss.getLocation();
        casts++;
        if (casts % 3 == 0) {
            return beginRoll(boss, near, late);
        }
        Player target = near.stream()
                .min(Comparator.comparingDouble((Player p) -> p.getLocation().distanceSquared(at))).orElse(near.get(0));
        Vector to = target.getLocation().toVector().subtract(at.toVector()).setY(0);
        if (to.lengthSquared() < 0.01) {
            to = at.getDirection().setY(0);
        }
        sweepYaw = Math.atan2(to.getZ(), to.getX());
        Stage.sound(at, Sound.ENTITY_PIGLIN_BRUTE_ANGRY, 1.3f, 0.5f);
        Stage.sound(at, Sound.BLOCK_CHAIN_PLACE, 1.0f, 0.5f);
        if (late) {
            move = Move.SPIN;
            layRing(Stage.ground(at), 5.0);
            cue(near, "&6Gold Rush &7· get out of his reach", "&6Goldrausch &7· raus aus seiner Reichweite");
            return 20;
        }
        move = Move.SWEEP;
        layFan(Stage.ground(at));
        cue(near, "&6Toll Sweep &7· don't stand in front of him", "&6Zollhieb &7· nicht vor ihm stehen");
        return 24;
    }

    @Override
    protected void charge(LivingEntity boss, int left, boolean late) {
        if (ring != null) {
            ring.tick();
        }
        if (move == Move.ROLL && coin != null && left % 6 == 0) {
            Stage.sound(rollFrom, Sound.BLOCK_GRINDSTONE_USE, 0.5f, 0.6f);
        }
    }

    /** "White means move": the ring goes white, the coins of a fan or a road jump, and the swing shows once in white. */
    @Override
    protected void flash(LivingEntity boss) {
        if (ring != null) {
            ring.flash();
        }
        hop(fan);
        hop(road);
        if (move == Move.SWEEP && tellFloor != null) {
            Fx.sweepFlat(tellFloor.clone().add(0, 0.25, 0), sweepYaw - Math.PI / 2, WHITE, 6.4, -62, 62, FLASH);
        }
        if (move == Move.ROLL && rollFrom != null && rollDir != null) {
            Location end = rollFrom.clone().add(rollDir.clone().multiply(ROLL_LENGTH));
            Fx.trail(rollFrom.clone().add(0, 0.12, 0), end.clone().add(0, 0.12, 0), WHITE, 2.6, FLASH + 2);
        }
        Stage.sound(boss.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, 1.9f);
    }

    private void hop(List<Laid> coins) {
        for (Laid coin : coins) {
            Stage.push(coin.d(), disc(COIN, new Vector3f(coin.at()).add(0, 0.3f, 0), lying(coin.yaw()), 1.4f), 3);
            stage.play(t -> {
                if (t == 4) {
                    Stage.push(coin.d(), disc(COIN, coin.at(), lying(coin.yaw()), 1.25f), 3);
                }
                return t >= 4;
            });
        }
    }

    @Override
    protected void strike(LivingEntity boss, boolean late) {
        switch (move) {
            case SWEEP -> sweep(boss);
            case SPIN -> spin(boss, true);
            case ROLL -> roll(boss);
            default -> {
            }
        }
        move = Move.NONE;
    }

    @Override
    protected void cancelMove() {
        clearTells();
        if (coin != null) {
            coin.done = true;
            coin = null;
        }
        move = Move.NONE;
    }

    private void clearTells() {
        for (Laid coin : fan) {
            stage.remove(coin.d());
        }
        fan.clear();
        for (Laid coin : road) {
            stage.remove(coin.d());
        }
        road.clear();
        if (ring != null) {
            ring.end();
            ring = null;
        }
        tellFloor = null;
    }

    /**
     * Five rows of his coins thrown out over the ground he is about to swing through: where gold lies, the axe
     * comes. The swing itself runs over it once, slowly, as a pale wake.
     */
    private void layFan(Location floor) {
        clearTells();
        tellFloor = floor.clone();
        for (int i = 0; i < 5; i++) {
            double a = sweepYaw + Math.toRadians(-56 + i * 28);
            for (int k = 0; k < 5; k++) {
                double r = 1.7 + k * 1.15;
                Vector3f p = Stage.v(Math.cos(a) * r, 0.05, Math.sin(a) * r);
                double yaw = (i * 5 + k) * 0.7;
                ItemDisplay d = stage.prop(floor, COIN, disc(COIN, p, lying(yaw), 0.05f), 15);
                if (d == null) {
                    continue;
                }
                fan.add(new Laid(d, p, yaw));
                int delay = 1 + k + Math.abs(i - 2);
                stage.play(t -> {
                    if (t == delay) {
                        Stage.push(d, disc(COIN, p, lying(yaw), 1.25f), 4);
                    }
                    return t >= delay;
                });
            }
        }
        Fx.sweepFlat(floor.clone().add(0, 0.2, 0), sweepYaw - Math.PI / 2, AMBER, 6.2, -60, 60, 16);
        Stage.sound(floor, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.0f, 0.9f);
    }

    /** The ground of the Gold Rush: the fight's own ring round him. */
    private void layRing(Location floor, double radius) {
        clearTells();
        tellFloor = floor.clone();
        ring = Fx.zone(floor.clone().add(0, 0.05, 0), radius, GOLD);
    }

    private static double wrap(double a) {
        while (a > Math.PI) {
            a -= Math.PI * 2;
        }
        while (a < -Math.PI) {
            a += Math.PI * 2;
        }
        return a;
    }

    private void sweep(LivingEntity boss) {
        de.aetherion.core.api.Vfx.own(boss.getLocation(), "boss.troll.gold", 2.0f, 1.0f);
        Location at = boss.getLocation();
        Location floor = Stage.ground(at);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        // the swing: two wakes through the cone, and every coin of the fan goes with the axe
        Location pivot = at.clone().add(0, boss.getHeight() * 0.5, 0);
        double yaw = sweepYaw - Math.PI / 2;
        Fx.sweepFlat(pivot, yaw, GOLD, 4.6, -72, 72, 5);
        Fx.sweepFlat(pivot.clone().add(0, -0.4, 0), yaw, PALE, 6.2, -64, 64, 6);
        Location base = tellFloor != null ? tellFloor : floor;
        for (Laid coin : fan) {
            ItemDisplay d = coin.d();
            if (!Stage.alive(d)) {
                continue;
            }
            Vector3f p = coin.at();
            double len = Math.max(0.3, Math.sqrt(p.x * p.x + p.z * p.z));
            double s = rng.nextDouble(0.3, 0.5);
            // swept sideways, the way the axe goes
            double a = Math.atan2(p.z, p.x) + 0.9;
            fling(stage, d, p, Stage.v(Math.cos(a) * s + p.x / len * 0.1, rng.nextDouble(0.2, 0.42), Math.sin(a) * s + p.z / len * 0.1),
                    1.25f, 30);
        }
        fan.clear();
        clearTells();
        Vector front = new Vector(Math.cos(sweepYaw), 0, Math.sin(sweepYaw));
        Location hit = base.clone().add(front.clone().multiply(3.2));
        Fx.fling(hit.clone().add(0, 0.6, 0), Fx.Bit.COIN, GOLD, 10, front, 0.8, 0.4, 0.04, 0.45, 18);
        Fx.crack(hit.clone().add(0, 0.04, 0), AMBER, 2.6, 30);
        Vfx.chips(hit.clone().add(0, 0.25, 0), Stage.floor(hit), 14, 0.5);
        Stage.sound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.5f, 0.5f);
        Stage.sound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.0f, 0.8f);
        Stage.sound(at, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.2f, 0.7f);
        for (Player p : near(boss, 8.0)) {
            Vector to = p.getLocation().toVector().subtract(at.toVector());
            double dy = to.getY();
            to.setY(0);
            double d = to.length();
            if (Math.abs(dy) > 3.0 || d > 6.6) {
                continue;
            }
            // the gold lay in a fan: only who stands in it (or right against him) is in the swing
            if (d > 1.6 && Math.abs(wrap(Math.atan2(to.getZ(), to.getX()) - sweepYaw)) > Math.toRadians(64)) {
                continue;
            }
            toll(boss, p, 22, true);
        }
    }

    /** Gold Rush: the full circle, then a second swing a beat later. */
    private void spin(LivingEntity boss, boolean first) {
        if (first) {
            de.aetherion.core.api.Vfx.own(boss.getLocation(), "boss.troll.storm", 2.5f, 1.0f);
        }
        Location at = boss.getLocation();
        Location floor = Stage.ground(at);
        clearTells();
        Location pivot = at.clone().add(0, boss.getHeight() * 0.5, 0);
        double yaw = sweepYaw - Math.PI / 2 + (first ? 0 : Math.PI);
        Fx.sweepFlat(pivot, yaw, GOLD, 4.8, 0, first ? 360 : -360, 7);
        Fx.sweepFlat(pivot.clone().add(0, -0.5, 0), yaw + 0.6, PALE, 5.2, 0, first ? 360 : -360, 8);
        Fx.shock(floor.clone().add(0, 0.1, 0), GOLD, 1.0, 5.0, 8);
        coinBurst(stage, floor, Stage.v(0, (float) (boss.getHeight() * 0.5), 0), 16, 0.44, 0.2, 28);
        Vfx.chips(floor.clone().add(0, 0.25, 0), Stage.floor(floor), 16, 2.4);
        Stage.sound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
        Stage.sound(at, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.2f, 0.5f);
        Stage.sound(at, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.2f, 0.6f);
        for (Player p : near(boss, 5.0)) {
            toll(boss, p, 26, false);
        }
        if (!first) {
            return;
        }
        // the ring is laid again, white from the start: the backswing comes at once
        layRing(floor, 5.0);
        if (ring != null) {
            ring.flash();
        }
        stage.play(t -> {
            LivingEntity body = instance.getEntity();
            if (body == null || !body.isValid() || instance.isTransitioning() || !instance.isAlive()) {
                clearTells();
                return true;
            }
            if (ring != null) {
                ring.tick();
            }
            if (t == 7) {
                bodyMove("windup", 7);
            }
            if (t >= 15) {
                bodyMove("strike", 14);
                spin(body, false);
                return true;
            }
            return false;
        });
    }

    /** Toll Sweep is one swing and can be parried; Gold Rush is a full circle, roll out of it. */
    private void toll(LivingEntity boss, Player p, double power, boolean sweep) {
        if (sweep) {
            BossHits.hurt(p, boss, instance.scaleDamage(power));
            if (de.aetherion.bossengine.combat.Parries.avoided(p)) {
                instance.guard().parriedBy(p);
                return;
            }
        } else {
            BossHits.peril(p, boss, instance.scaleDamage(power));
            if (de.aetherion.bossengine.combat.Parries.avoided(p)) {
                return;
            }
        }
        Vector push = p.getLocation().toVector().subtract(boss.getLocation().toVector()).setY(0);
        if (push.lengthSquared() > 0.01) {
            p.setVelocity(push.normalize().multiply(1.2).setY(0.45));
        }
    }

    @Override
    protected boolean parryable() {
        return move == Move.SWEEP;
    }

    /* ------------------------------------------------------------------ the rolling coin */

    private static final double ROLL_LENGTH = 18.0;
    private static final double COIN_R = 1.4;
    /** The toll's size for a coin {@link #COIN_R} in radius (the model is 44 pixels across). */
    private static final float TOLL_SIZE = (float) (COIN_R * 2 * 32 / 44);

    private int beginRoll(LivingEntity boss, List<Player> near, boolean late) {
        move = Move.ROLL;
        Location at = boss.getLocation();
        Player target = near.get(ThreadLocalRandom.current().nextInt(near.size()));
        Vector dir = target.getLocation().toVector().subtract(at.toVector()).setY(0);
        if (dir.lengthSquared() < 0.01) {
            dir = at.getDirection().setY(0);
        }
        rollDir = dir.normalize();
        rollFrom = Stage.ground(at.clone().add(rollDir.clone().multiply(1.6)));
        clearTells();
        layRoad();
        coin = new Coin(rollFrom, rollDir);
        stage.play(coin);
        Stage.sound(at, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.4f, 0.5f);
        Stage.sound(at, Sound.ENTITY_PIGLIN_BRUTE_AMBIENT, 1.2f, 0.5f);
        cue(near, "&6Pay the Toll &7· step off the gold road", "&6Zoll fällig &7· runter von der Goldstraße");
        return late ? 22 : 26;
    }

    /** The gold road: a kerb of coins down both sides of where the toll will roll, laid out ahead of it like a fuse. */
    private void layRoad() {
        Vector side = new Vector(-rollDir.getZ(), 0, rollDir.getX());
        Location from = rollFrom.clone();
        int rows = (int) (ROLL_LENGTH / 1.5);
        for (int k = 0; k <= rows; k++) {
            for (int s = -1; s <= 1; s += 2) {
                double along = k * 1.5;
                Vector3f p = Stage.v(rollDir.getX() * along + side.getX() * s * 1.55, 0.05,
                        rollDir.getZ() * along + side.getZ() * s * 1.55);
                double yaw = k * 0.9 + s;
                ItemDisplay d = stage.prop(from, COIN, disc(COIN, p, lying(yaw), 0.05f), 15);
                if (d == null) {
                    continue;
                }
                road.add(new Laid(d, p, yaw));
                int delay = 1 + k;
                stage.play(t -> {
                    if (t == delay) {
                        Stage.push(d, disc(COIN, p, lying(yaw), 1.2f), 3);
                    }
                    return t >= delay;
                });
            }
        }
        Location end = from.clone().add(rollDir.clone().multiply(ROLL_LENGTH));
        Fx.trail(from.clone().add(0, 0.1, 0), end.clone().add(0, 0.1, 0), AMBER, 2.2, 18);
    }

    private void roll(LivingEntity boss) {
        // the kerb stays until the toll has passed, then goes
        List<Laid> kerb = new ArrayList<>(road);
        road.clear();
        stage.play(t -> {
            if (t == 30) {
                for (Laid coin : kerb) {
                    Stage.push(coin.d(), disc(COIN, coin.at(), lying(coin.yaw()), 0.02f), 8);
                }
            }
            if (t >= 39) {
                for (Laid coin : kerb) {
                    stage.remove(coin.d());
                }
                return true;
            }
            return false;
        });
        if (coin != null) {
            coin.go(boss);
            coin = null;
        }
        Stage.sound(rollFrom, Sound.BLOCK_ANVIL_LAND, 1.0f, 0.6f);
    }

    /**
     * The toll: his coin, as tall as a man, his tusk struck into it. It stands up out of the ground during the
     * tell, rolls on go(), and at the end of the road it falls over and rings itself still.
     */
    private final class Coin implements Stage.Anim {
        final Location from;
        final Vector dir;
        final Quaternionf face;
        final Set<UUID> hit = new HashSet<>();
        ItemDisplay toll;
        LivingEntity roller;
        int goAt = -1;
        int t;
        boolean done;

        Coin(Location from, Vector dir) {
            this.from = from.clone();
            this.dir = dir.clone();
            this.face = Stage.yaw(Math.atan2(-dir.getZ(), dir.getX()));
        }

        void go(LivingEntity boss) {
            roller = boss;
            goAt = t;
        }

        @Override
        public boolean tick(int tick) {
            t = tick;
            if (done) {
                return true;
            }
            if (tick == 1) {
                toll = stage.prop(from, TOLL, pose(0, 0.05), 15);
                return toll == null;
            }
            if (goAt < 0) {
                if (tick == 2) {
                    Stage.push(toll, pose(0, 1.0), 10);
                    Vfx.chips(from.clone().add(0, 0.2, 0), Stage.floor(from), 10, 0.5);
                } else if (tick > 12 && tick % 4 == 0) {
                    // it rocks on the spot, straining at the road
                    Stage.push(toll, pose(tick % 8 == 0 ? 0.12 : -0.12, 1.0), 4);
                }
                return tick > 80;
            }
            int s = tick - goAt;
            double dist = s * 0.62;
            if (dist <= ROLL_LENGTH) {
                Stage.push(toll, pose(dist, 1.0), 1);
                Location centre = from.clone().add(dir.clone().multiply(dist));
                if (s % 2 == 0) {
                    Vfx.chips(centre.clone().add(0, 0.15, 0), Stage.floor(centre), 4, 0.4);
                }
                if (s % 3 == 0) {
                    Fx.fling(centre.clone().add(0, 0.3, 0), Fx.Bit.COIN, GOLD, 2, dir.clone().multiply(-1), 0.6, 0.2, 0.04, 0.35, 12);
                    Fx.trail(centre.clone().add(0, 0.1, 0), centre.clone().subtract(dir.clone().multiply(1.9)).add(0, 0.1, 0),
                            AMBER, 1.6, 10);
                }
                if (s % 4 == 0) {
                    Stage.sound(centre, Sound.BLOCK_GRINDSTONE_USE, 0.8f, 0.5f);
                }
                if (roller != null) {
                    hitAlong(centre);
                }
                return false;
            }
            int after = s - (int) Math.ceil(ROLL_LENGTH / 0.62);
            Location end = from.clone().add(dir.clone().multiply(ROLL_LENGTH));
            if (after == 1) {
                // it runs out of road: tips, falls on its face
                Stage.push(toll, lie(0.0f, 0.3f), 7);
            } else if (after == 8) {
                Stage.sound(end, Sound.BLOCK_ANVIL_LAND, 1.0f, 0.9f);
                Stage.sound(end, Sound.BLOCK_BELL_USE, 1.0f, 1.6f);
                Fx.shock(end.clone().add(0, 0.08, 0), GOLD, 0.6, 3.0, 8);
                Vfx.chips(end.clone().add(0, 0.2, 0), Stage.floor(end), 10, 1.0);
            } else if (after > 8 && after < 24 && after % 3 == 2) {
                // ... and rings itself still the way a dropped coin does, lower every time
                float left = (24 - after) / 16f;
                Stage.push(toll, lie((after / 3) * 2.1f, 0.22f * left), 3);
                if (after % 6 == 2) {
                    Stage.sound(end, Sound.ITEM_ARMOR_EQUIP_GOLD, 0.9f * left + 0.2f, 1.2f + (1f - left) * 0.6f);
                }
            } else if (after == 24) {
                Stage.push(toll, lie(0f, 0f), 3);
            } else if (after == 34) {
                Stage.push(toll, Stage.gone(Stage.offset(from, end)), 8);
            }
            return after >= 43;
        }

        /** Standing on its rim {@code dist} down the road, risen {@code rise} of the way out of the ground. */
        private Matrix4f pose(double dist, double rise) {
            Vector3f c = Stage.v(dir.getX() * dist, COIN_R * (2 * rise - 1), dir.getZ() * dist);
            Quaternionf q = new Quaternionf(face).rotateZ((float) (-dist / COIN_R));
            return disc(TOLL, c, q, TOLL_SIZE);
        }

        /** On its face at the end of the road, tipped {@code tilt} up on one side that runs round with {@code turn}. */
        private Matrix4f lie(float turn, float tilt) {
            Vector3f c = Stage.v(dir.getX() * ROLL_LENGTH, 0.12 + Math.abs(Math.sin(tilt)) * COIN_R, dir.getZ() * ROLL_LENGTH);
            Quaternionf q = new Quaternionf(face).rotateY(turn).rotateX((float) (Math.PI / 2) - tilt);
            return disc(TOLL, c, q, TOLL_SIZE);
        }

        private void hitAlong(Location centre) {
            for (Player p : near(roller, ROLL_LENGTH + 6)) {
                if (hit.contains(p.getUniqueId())) {
                    continue;
                }
                Location l = p.getLocation();
                double dx = l.getX() - centre.getX();
                double dz = l.getZ() - centre.getZ();
                if (dx * dx + dz * dz > (COIN_R + 0.3) * (COIN_R + 0.3) || Math.abs(l.getY() - centre.getY()) > 3.0) {
                    continue;
                }
                hit.add(p.getUniqueId());
                Vector side = new Vector(-dir.getZ(), 0, dir.getX());
                if (side.dot(new Vector(dx, 0, dz)) < 0) {
                    side.multiply(-1);
                }
                p.setVelocity(side.multiply(1.1).add(dir.clone().multiply(0.5)).setY(0.5));
                BossHits.peril(p, roller, instance.scaleDamage(22));
                Stage.sound(l, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.2f, 0.6f);
                Fx.stamp(l.clone().add(0, 1.0, 0), Fx.Mark.POP, GOLD, 1.0, 7);
            }
        }

        @Override
        public void end() {
            stage.remove(toll);
        }
    }

    /* ================================================================== SLAM_LEAP */

    @Override
    public void leapOff(Location feet) {
        de.aetherion.core.api.Vfx.own(feet, "boss.troll.stomp", 1.5f, 1.2f);
        Location floor = Stage.ground(feet);
        Vfx.chips(floor.clone().add(0, 0.2, 0), Stage.floor(floor), 12, 0.8);
        Fx.shock(floor.clone().add(0, 0.08, 0), AMBER, 0.5, 2.6, 7);
        coinBurst(floor, 6, 0.18, 0.35);
        Stage.sound(floor, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.0f, 0.8f);
    }

    @Override
    public void slamTell(Location centre, double radius) {
        if (slamRing == null || slamRing.dead) {
            slamRing = new SlamRing(Stage.ground(centre), radius);
            stage.play(slamRing);
        } else {
            slamRing.retarget(Stage.ground(centre));
        }
    }

    /** He comes down: the ring goes, the ground breaks, gold flies, and he needs a breath to get the axe back out. */
    @Override
    public void slam(Location centre, double radius) {
        de.aetherion.core.api.Vfx.own(centre, "boss.troll.stomp", 2.5f, 1.0f);
        Location floor = Stage.ground(centre);
        if (slamRing != null) {
            slamRing.dead = true;
            slamRing = null;
        }
        coinBurst(floor, 14, 0.3, 0.55);
        Fx.shock(floor.clone().add(0, 0.1, 0), GOLD, radius * 0.2, radius, 9);
        Fx.shock(floor.clone().add(0, 0.14, 0), WHITE, radius * 0.1, radius * 0.6, 6);
        Fx.crack(floor.clone().add(0, 0.04, 0), AMBER, radius * 0.8, 36);
        Vfx.chips(floor.clone().add(0, 0.25, 0), Stage.floor(floor), 22, radius * 0.4);
        Stage.sound(floor, Sound.BLOCK_ANVIL_LAND, 1.0f, 0.5f);
        Stage.sound(floor, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.0f, 0.7f);
        LivingEntity boss = instance.getEntity();
        if (boss != null) {
            recover(boss, 16);
        }
    }

    /** Where he comes down: the fight's ring on the floor, following the spot until he lands on it. */
    private final class SlamRing implements Stage.Anim {
        final Fx.Zone zone;
        boolean dead;

        SlamRing(Location floor, double radius) {
            this.zone = Fx.zone(floor.clone().add(0, 0.05, 0), radius, GOLD);
        }

        void retarget(Location to) {
            zone.move(to.clone().add(0, 0.05, 0));
        }

        @Override
        public boolean tick(int t) {
            zone.tick();
            if (t == 12) {
                zone.flash();
            }
            return dead || t > 90;
        }

        @Override
        public void end() {
            zone.end();
            dead = true;
        }
    }

    /* ================================================================== storm: a vortex of his own fortune */

    private Fx.Zone under;
    private int underAge;

    /** The floor of the arena straight under {@code at} (he hangs five blocks over it in his storm). */
    private Location arenaFloor(Location at) {
        Location below = at.clone();
        Location arena = instance.getSpawnLocation();
        if (arena != null && arena.getWorld() == at.getWorld()) {
            below.setY(Math.min(at.getY(), arena.getY() + 0.5));
        }
        return Stage.ground(below);
    }

    /** Half his fortune gone: he beats his chest, one fist after the other, before the storm takes him up. */
    @Override
    protected String turnMove() {
        return "rage";
    }

    @Override
    protected int turnMoveTicks() {
        return 44;
    }

    @Override
    public void transitionStart(Location at) {
        Location floor = Stage.ground(at);
        Stage.sound(floor, Sound.ENTITY_PIGLIN_BRUTE_ANGRY, 1.5f, 0.45f);
        Stage.sound(floor, Sound.ENTITY_RAVAGER_ROAR, 1.1f, 0.6f);
        Stage.sound(floor, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.4f, 0.5f);
        Stage.sound(floor, Sound.BLOCK_BELL_USE, 1.8f, 0.45f);
        Fx.shock(floor.clone().add(0, 0.1, 0), GOLD, 0.8, 6.0, 12);
        Vfx.wave(floor.clone().add(0, 0.15, 0), GOLD, 6.0, 12);
        // every fist on his chest is a drum the whole bridge hears
        stage.play(t -> {
            if (t == 5 || t == 13 || t == 21 || t == 29) {
                Stage.sound(floor, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.3f, 0.5f);
                Stage.sound(floor, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 1.6f, 0.5f);
                LivingEntity boss = instance.getEntity();
                if (boss != null && boss.isValid()) {
                    Location chest = boss.getLocation().add(0, boss.getHeight() * 0.6, 0);
                    Fx.stamp(chest, Fx.Mark.SHOCK, PALE, 1.4, 6);
                    Fx.burst(chest, Fx.Bit.COIN, GOLD, 4, 0.22, 0.4, 12);
                }
            }
            return t >= 30;
        });
        coinBurst(floor, 18, 0.22, 0.7);
        if (vortex != null) {
            vortex.dead = true;
        }
        vortex = new Vortex();
        stage.play(vortex);
    }

    @Override
    public void stormWalk(Location feet, int tick) {
        if (tick % 3 == 0) {
            Location floor = Stage.ground(feet);
            Vfx.chips(floor.clone().add(0, 0.2, 0), Stage.floor(floor), 5, 0.5);
        }
        if (tick % 6 == 0) {
            Location floor = Stage.ground(feet);
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            throwCoin(stage, floor, Stage.v(0, 1.2, 0),
                    Stage.v(rng.nextDouble(-0.14, 0.14), 0.2, rng.nextDouble(-0.14, 0.14)), 1.0f, 24);
        }
    }

    @Override
    public void transitionTick(Location at, int tick, int duration) {
        double progress = tick / (double) Math.max(1, duration);
        if (vortex != null) {
            vortex.progress = progress;
        }
        if (tick % 10 == 0) {
            Stage.sound(at, Sound.BLOCK_CHAIN_PLACE, 0.5f, 0.5f + (float) progress * 0.4f);
        }
        // while he hangs in his storm the ground under him is where it comes down: the fight's ring shows it
        boolean hovering = progress > 0.34 && progress < 0.82;
        if (hovering && under == null) {
            under = Fx.zone(arenaFloor(at).add(0, 0.05, 0), 5.0, GOLD);
            underAge = 0;
        }
        if (under != null) {
            if (hovering && ++underAge < 180) {
                under.tick();
            } else {
                under.end();
                under = null;
            }
        }
    }

    /** No lightning: a column of his own gold comes down like a hammer. */
    @Override
    public void stormStrike(Location at) {
        Location floor = arenaFloor(at);
        Location top = at.clone().add(0, 14, 0);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < 8; i++) {
            Vector3f sky = Stage.v(rng.nextDouble(-0.5, 0.5), top.getY() - floor.getY() + i * 1.3, rng.nextDouble(-0.5, 0.5));
            Vector3f land = Stage.v(rng.nextDouble(-0.6, 0.6), 0.2, rng.nextDouble(-0.6, 0.6));
            ItemDisplay d = stage.prop(floor, COIN, disc(COIN, sky, Stage.rot(rng.nextDouble(6), 0.3, 0.8), 1.5f), 15);
            if (d == null) {
                continue;
            }
            int delay = i / 2;
            stage.play(t -> {
                if (t == 2 + delay) {
                    Stage.push(d, disc(COIN, land, Stage.rot(1.0 + delay, 1.2, 0.4), 1.5f), 4);
                }
                if (t == 7 + delay) {
                    double a = rng.nextDouble(Math.PI * 2);
                    fling(stage, d, land, Stage.v(Math.cos(a) * 0.3, 0.4, Math.sin(a) * 0.3), 1.5f, 20);
                    return true;
                }
                return false;
            });
        }
        Fx.trail(top, floor.clone().add(0, 0.3, 0), PALE, 1.1, 9);
        // it goes through him on its way down: he lights up with it
        bodyFlash(6);
        Fx.stamp(at.clone().add(0, 1.0, 0), Fx.Mark.SHOCK, GOLD, 2.0, 7);
        stage.play(t -> {
            if (t == 6) {
                Fx.stamp(floor.clone().add(0, 1.0, 0), Fx.Mark.POP, PALE, 2.2, 7);
                Fx.shock(floor.clone().add(0, 0.1, 0), GOLD, 0.5, 4.0, 8);
                Fx.crack(floor.clone().add(0, 0.04, 0), AMBER, 2.4, 30);
                Fx.burst(floor.clone().add(0, 0.6, 0), Fx.Bit.COIN, GOLD, 10, 0.34, 0.45, 16);
                Stage.sound(floor, Sound.BLOCK_ANVIL_LAND, 0.9f, 1.2f);
                Stage.sound(floor, Sound.ITEM_MACE_SMASH_GROUND, 1.0f, 0.8f);
            }
            return t >= 6;
        });
        Stage.sound(top, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.2f, 0.5f);
        Stage.sound(top, Sound.BLOCK_CHAIN_BREAK, 1.2f, 0.6f);
    }

    @Override
    public void transitionEnd(Location at) {
        if (vortex != null) {
            vortex.scatter();
            vortex = null;
        }
        if (under != null) {
            under.end();
            under = null;
        }
        Location floor = Stage.ground(at);
        cracks(floor, 7, 4.5, 60);
        Stage.sound(floor, Sound.ENTITY_PIGLIN_BRUTE_ANGRY, 1.6f, 0.4f);
    }

    @Override
    public void transitionBlast(Location centre, double radius) {
        Location floor = Stage.ground(centre);
        coinBurst(floor, 26, 0.55, 0.45);
        Stage.sound(floor, Sound.BLOCK_ANVIL_LAND, 1.6f, 0.4f);
        Stage.sound(floor, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.6f);
        Stage.sound(floor, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.4f, 0.5f);
        double reach = Math.min(radius, 16.0);
        Location low = floor.clone().add(0, 0.1, 0);
        Fx.shock(low, WHITE, 1.0, reach * 0.5, 6);
        Fx.shock(low, GOLD, 1.5, reach, 12);
        Fx.seal(low.clone().add(0, 0.04, 0), Fx.Mark.WAVE, AMBER, 1.5, reach * 0.9, 14);
        Fx.crack(floor.clone().add(0, 0.04, 0), AMBER, Math.min(8.0, reach * 0.5), 50);
        Fx.fling(floor.clone().add(0, 0.5, 0), Fx.Bit.COIN, GOLD, 16, Fx.UP, 1.0, 0.5, 0.04, 0.45, 22);
    }

    /** Two tilted rings of his coins and a crown of them over his head, orbiting him for the whole storm. */
    private final class Vortex implements Stage.Anim {
        final List<ItemDisplay> coins = new ArrayList<>();
        double progress;
        boolean dead;

        @Override
        public boolean tick(int t) {
            LivingEntity boss = instance.getEntity();
            if (dead || boss == null || !boss.isValid()) {
                return true;
            }
            Location anchor = boss.getLocation();
            if (t == 1) {
                for (int i = 0; i < 26; i++) {
                    coins.add(stage.prop(anchor, COIN, null, 15));
                }
            }
            double hover = progress > 0.38 && progress < 0.82 ? 1.0 : progress >= 0.82 ? 0.3 : 0.6;
            double h = boss.getHeight();
            for (int i = 0; i < coins.size(); i++) {
                ItemDisplay d = coins.get(i);
                double a;
                double r;
                double y;
                double tilt;
                if (i < 10) {
                    a = t * 0.22 + i * Math.PI * 2 / 10;
                    r = 2.3 + hover * 0.9;
                    y = h * 0.35;
                    tilt = 0.35;
                } else if (i < 20) {
                    a = -t * 0.18 + i * Math.PI * 2 / 10;
                    r = 3.0 + hover * 1.1;
                    y = h * 0.7;
                    tilt = -0.3;
                } else {
                    a = t * 0.1 + i * Math.PI * 2 / 6;
                    r = 0.8;
                    y = h + 0.55 + 0.12 * Math.sin(t * 0.3 + i);
                    tilt = 0;
                }
                double cy = y + Math.sin(a) * r * tilt;
                Vector3f p = Stage.v(Math.cos(a) * r, cy, Math.sin(a) * r);
                // each coin faces the way it flies and turns over as it goes
                Quaternionf q = new Quaternionf().rotateY((float) -a).rotateX((float) (t * 0.3 + i));
                Stage.move(d, anchor, 2);
                Stage.push(d, disc(COIN, p, q, i < 20 ? 1.35f : 1.1f), 2);
            }
            if (t % 5 == 0) {
                Fx.rise(boss.getLocation().add(0, h * 0.3, 0), Fx.Bit.COIN, GOLD, 2, 2.0, 0.35, 16);
            }
            return false;
        }

        void scatter() {
            dead = true;
            LivingEntity boss = instance.getEntity();
            Location floor = Stage.ground(boss != null ? boss.getLocation() : instance.getSpawnLocation());
            coinBurst(floor, 20, 0.4, 0.5);
        }

        @Override
        public void end() {
            for (ItemDisplay d : coins) {
                stage.remove(d);
            }
            coins.clear();
        }
    }

    /* ================================================================== death: buried in his own gold */

    private static final float[][] HEAP_AT = {{-1.9f, 1.3f, 2.4f}, {2.1f, 0.9f, 2.0f}, {0.2f, -2.2f, 2.7f}};
    /** The tick the last heap comes down on him, and the tick the last coin has rung itself still. */
    private static final int BURIED = 58;
    private static final int STILL = 108;
    /** Where a coin stands on the big heap: the top of its last full course. */
    private static final float HEAP_TOP = 11.2f / 32f * 4.6f + 0.04f;

    private final ItemDisplay[] heaps = new ItemDisplay[3];
    private ItemDisplay grave;
    private ItemDisplay last;
    private Vector3f lastAt = new Vector3f(0f, HEAP_TOP, 0f);
    private Location deathAt;

    @Override
    public void clear() {
        if (landing != null) {
            landing.end();
            landing = null;
        }
        if (ring != null) {
            ring.end();
            ring = null;
        }
        if (under != null) {
            under.end();
            under = null;
        }
        super.clear();
    }

    /** He does not kneel: he is still on his feet, bent double over the money that is running out of him. */
    @Override
    protected String deathMove() {
        return "stagger";
    }

    @Override
    protected int deathMoveTicks(int duration) {
        return 12;
    }

    @Override
    protected void deathStart(Location core, LivingEntity body) {
        de.aetherion.core.api.Vfx.own(core, "boss.troll.death", 2.5f, 1.0f);
        deathAt = Stage.ground(body != null ? body.getLocation() : core);
        clearTells();
        if (under != null) {
            under.end();
            under = null;
        }
        if (body != null && body.getEquipment() != null) {
            body.getEquipment().setHelmet(new ItemStack(Material.AIR));
        }
        // the axe goes first: it slides out of his hand and rings on the bridge
        if (bodyShed("axe", 9)) {
            Location here = deathAt.clone();
            stage.play(t -> {
                if (t == 9) {
                    Stage.sound(here, Sound.ITEM_TRIDENT_HIT_GROUND, 1.4f, 0.5f);
                    Stage.sound(here, Sound.BLOCK_ANVIL_PLACE, 0.9f, 1.2f);
                }
                return t >= 9;
            });
        }
        Stage.sound(deathAt, Sound.ENTITY_PIGLIN_BRUTE_DEATH, 1.6f, 0.5f);
        Stage.sound(deathAt, Sound.BLOCK_BELL_USE, 1.8f, 0.4f);
    }

    /**
     * The toll takes its keeper. The money runs out of him and he goes down on his hands after it, scrabbling it
     * back together. The bell tolls; his hoard answers: it comes down round him in heaps, and when he looks up the
     * last and biggest comes down on him. One arm is left sticking out of the gold, the hand open. A last coin
     * drops into it. The arm goes under; the coin stays on the heap, spins, and rings itself still.
     */
    @Override
    protected void deathTick(Location core, LivingEntity body, int tick, int duration, double startScale) {
        if (deathAt == null) {
            return;
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Vector3f chest = Stage.offset(deathAt, core);
        if (tick < 44 && tick % 2 == 0) {
            // it runs out of him
            double a = rng.nextDouble(Math.PI * 2);
            throwCoin(stage, deathAt, chest, Stage.v(Math.cos(a) * 0.22, 0.28, Math.sin(a) * 0.22), 1.1f, STILL - tick);
            if (tick % 6 == 0) {
                Stage.sound(core, Sound.ENTITY_PIGLIN_BRUTE_AMBIENT, 0.6f, 0.7f);
                Stage.sound(core, Sound.ITEM_ARMOR_EQUIP_GOLD, 0.6f, 1.4f);
            }
        }
        if (tick == 14) {
            // down on his hands, raking it back together
            move("claw", 14);
            Stage.sound(deathAt, Sound.ENTITY_PIGLIN_BRUTE_ANGRY, 1.0f, 0.7f);
        }
        if (tick > 16 && tick < 44 && tick % 5 == 0 && body != null) {
            Location rake = Stage.ground(bodyPoint(bodyFeet(body), tick % 10 == 0 ? 0.7 : -0.7, 0.3, 1.5));
            Fx.gash(rake.clone().add(0, 0.12, 0), AMBER, 1.3, 0f, 10);
            Fx.burst(rake.clone().add(0, 0.2, 0), Fx.Bit.COIN, GOLD, 3, 0.14, 0.35, 10);
            Stage.sound(rake, Sound.ITEM_ARMOR_EQUIP_GOLD, 0.8f, 1.1f);
        }
        if (tick == 30) {
            // the toll bell, for him this time; and his hoard answers
            Stage.sound(deathAt, Sound.BLOCK_BELL_USE, 2.0f, 0.4f);
            Stage.sound(deathAt, Sound.BLOCK_BELL_RESONATE, 1.6f, 0.5f);
            Fx.shock(deathAt.clone().add(0, 0.08, 0), AMBER, 0.6, 6.0, 12);
        }
        for (int i = 0; i < 3; i++) {
            int at = 32 + i * 5;
            if (tick == at) {
                float[] h = HEAP_AT[i];
                heaps[i] = stage.prop(deathAt, "troll/pile",
                        Stage.prop("troll/pile", Stage.v(h[0], 9.0, h[1]), Stage.yaw(i * 1.3), h[2] * 0.7f), 15);
            }
            if (tick == at + 1 && Stage.alive(heaps[i])) {
                float[] h = HEAP_AT[i];
                Stage.push(heaps[i], Stage.prop("troll/pile", Stage.v(h[0], 0, h[1]), Stage.yaw(i * 1.3), h[2]), 6);
            }
            if (tick == at + 7) {
                float[] h = HEAP_AT[i];
                Location here = deathAt.clone().add(h[0], 0, h[1]);
                Stage.sound(here, Sound.BLOCK_ANVIL_LAND, 0.8f, 0.8f + i * 0.1f);
                Stage.sound(here, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.3f, 0.6f);
                Fx.shock(here.clone().add(0, 0.08, 0), GOLD, 0.4, 2.6, 7);
                coinBurst(stage, deathAt, Stage.v(h[0], 0.5, h[1]), 6, 0.2, 0.4, STILL - tick);
            }
        }
        if (tick == 46) {
            // he looks up
            move("seized", 8);
            Stage.sound(deathAt, Sound.ENTITY_PIGLIN_BRUTE_HURT, 1.4f, 0.5f);
            grave = stage.prop(deathAt, "troll/pile",
                    Stage.prop("troll/pile", Stage.v(0, 14.0, 0), Stage.yaw(0.4), 3.6f), 15);
        }
        if (tick == BURIED - 6 && Stage.alive(grave)) {
            Stage.push(grave, Stage.prop("troll/pile", Stage.v(0, 0, 0), Stage.yaw(0.4), 5.2f, 4.6f, 5.2f), 6);
        }
        if (tick == BURIED) {
            // buried: all that is left of him above the gold is one arm
            move("lastgrasp", 5);
            impact(deathAt, GOLD, 6.0);
            cracks(deathAt, 8, 4.5, Math.max(20, duration - 70));
            coinBurst(stage, deathAt, Stage.v(0, 1.2, 0), 22, 0.34, 0.5, STILL - tick - 10);
            Fx.fling(deathAt.clone().add(0, 1.4, 0), Fx.Bit.COIN, GOLD, 16, Fx.UP, 1.0, 0.44, 0.04, 0.45, 22);
            Stage.sound(deathAt, Sound.BLOCK_ANVIL_LAND, 1.6f, 0.4f);
            Stage.sound(deathAt, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 0.8f);
            Stage.sound(deathAt, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.6f, 0.5f);
        }
        if (tick >= BURIED && tick <= BURIED + 6) {
            bodySink(-1.0 * Stage.ease((tick - BURIED) / 6.0));
        }
        if (tick == BURIED + 10) {
            // the last coin he will ever take comes down into his open hand
            Location hand = bodyPointOrNull("hand_r");
            Vector3f palm = hand != null ? Stage.offset(deathAt, hand) : Stage.v(0, 3.4, 0);
            last = stage.prop(deathAt, COIN, disc(COIN, new Vector3f(palm).add(0, 9f, 0), Stage.rot(0.3, 0.4, 0), 1.6f), 15);
            Stage.push(last, disc(COIN, palm, Stage.rot(2.4, 0.2, 0), 1.6f), 8);
            lastAt = palm;
        }
        if (tick == BURIED + 18) {
            Location here = deathAt.clone().add(lastAt.x, lastAt.y, lastAt.z);
            Stage.sound(here, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.4f, 1.6f);
            Stage.sound(here, Sound.BLOCK_NOTE_BLOCK_BELL, 1.0f, 1.4f);
            Fx.stamp(here, Fx.Mark.POP, PALE, 0.9, 7);
        }
        if (tick > BURIED + 22 && tick <= BURIED + 30) {
            // the arm goes under
            bodySink(-1.0 - 2.6 * Stage.easeIn((tick - BURIED - 22) / 8.0));
        }
        if (tick == BURIED + 23 && Stage.alive(last)) {
            // ... and leaves the coin standing on the heap, spinning
            lastAt = Stage.v(0.1, HEAP_TOP, 0.1);
            Stage.push(last, disc(COIN, new Vector3f(lastAt).add(0, 0.36f, 0), Stage.rot(0, 0, 0), 1.6f), 6);
        }
        if (tick == BURIED + 31) {
            bodyGone();
        }
        int spun = tick - (BURIED + 29);
        if (spun >= 0 && tick < STILL - 8 && Stage.alive(last)) {
            // spinning on its rim, slower and lower as it runs down
            double left = 1.0 - spun / (double) (STILL - 8 - BURIED - 29);
            if (spun % 2 == 0) {
                Quaternionf q = new Quaternionf().rotateY((float) (spun * (0.5 + left * 0.9)))
                        .rotateX((float) ((1.0 - left) * 1.1));
                Stage.push(last, disc(COIN, new Vector3f(lastAt).add(0, (float) (0.1 + 0.26 * left), 0), q, 1.6f), 2);
            }
            if (spun % 6 == 0) {
                Stage.sound(deathAt, Sound.ITEM_ARMOR_EQUIP_GOLD, (float) (0.3 + left * 0.5), (float) (1.9 - left * 0.6));
            }
        }
        if (tick == STILL - 8 && Stage.alive(last)) {
            Stage.push(last, disc(COIN, new Vector3f(lastAt).add(0, 0.06f, 0), lying(0.8), 1.6f), 4);
        }
        if (tick == STILL - 4) {
            // still. The bell, once more.
            Stage.sound(deathAt, Sound.ITEM_ARMOR_EQUIP_GOLD, 1.0f, 0.9f);
            Stage.sound(deathAt, Sound.BLOCK_BELL_USE, 1.6f, 0.4f);
            Stage.sound(deathAt, Sound.BLOCK_BELL_RESONATE, 1.2f, 0.5f);
            Fx.shock(deathAt.clone().add(0, 0.08, 0), AMBER, 0.6, 5.0, 12);
        }
        if (tick == duration - 12) {
            for (int i = 0; i < 3; i++) {
                if (Stage.alive(heaps[i])) {
                    float[] h = HEAP_AT[i];
                    Stage.push(heaps[i], Stage.prop("troll/pile", Stage.v(h[0], -0.2, h[1]), Stage.yaw(i * 1.3), h[2], 0.02f, h[2]), 10);
                }
            }
            if (Stage.alive(grave)) {
                Stage.push(grave, Stage.prop("troll/pile", Stage.v(0, -0.2, 0), Stage.yaw(0.4), 5.2f, 0.02f, 5.2f), 10);
            }
            if (Stage.alive(last)) {
                Stage.push(last, disc(COIN, Stage.v(lastAt.x, 0.06, lastAt.z), lying(0.8), 0.05f), 10);
            }
        }
    }
}
