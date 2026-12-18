package de.aetherion.items.dungeon;

import de.aetherion.items.item.CombatCurve;
import de.aetherion.items.manager.EquippedGear;
import de.aetherion.items.model.ItemCapability;
import de.aetherion.items.model.ItemStats;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * The dungeon ladder: every number of the Deep's own gear progression, and nothing else holds one.
 *
 * <p>Five rules (docs/dungeons/DESIGN.md 2.1, docs/COMBAT_CURVE.md "The ladder beside the curve"):
 * <ol>
 * <li>No caps and no debuffs (Robb 2026-12-18): every piece counts as it is inside a run, surface gear too; only
 * dungeon gear is buffed in the Deep (see rule 3 and {@link #DUNGEON_ITEM_BUFF}).</li>
 * <li>Dungeon gear has three rungs, one per floor, each about one curve step (toughness x1.7, damage x1.65) over
 * the one before.</li>
 * <li>A dungeon piece's own stats are its outside stats ({@link #OUTSIDE_SHARE} of the table); inside a run the Deep
 * buffs it to the table's full value (x1.67), which is the dungeon bonus, not a penalty outside.</li>
 * <li>A Core lifts every stat of a piece by {@link #coreLift}.</li>
 * <li>The Dungeon skill adds {@link #SKILL_DEFENSE_PER_LEVEL} Defense and {@link #SKILL_HEALTH_PER_LEVEL} Health
 * per level inside a run.</li>
 * </ol>
 *
 * <p>The rung tables are not typed in piece by piece. They follow from a handful of numbers: what a full set with
 * its weapon is worth on each rung ({@link #REF_TOUGHNESS}, {@link #REF_DAMAGE}), how a calling shifts that
 * ({@link Shape}), and how a set splits over its pieces ({@link #SLOT_SHARE}). Toughness is the curve's:
 * (20 + Health) x (100 + Defense) / 100.
 */
public final class DungeonLadder {

    public static final int RUNGS = 3;

    /** Rule 3: what dungeon gear counts outside a run. */
    public static final double OUTSIDE_SHARE = 0.60;

    /** Rule 4: the lift of Core 0, I, II, III on every stat of the piece. */
    private static final double[] CORE_LIFT = {0.0, 0.08, 0.16, 0.25};
    public static final int MAX_CORE = 3;

    /** Rule 5: the Dungeon skill inside a run, per level. */
    public static final double SKILL_DEFENSE_PER_LEVEL = 0.5;
    public static final double SKILL_HEALTH_PER_LEVEL = 0.5;

    /**
     * A boss weapon or piece that took a Dungeon Core is a "Dungeon Item": inside the Deep every stat of it is lifted
     * by this share, by Core tier 0..3 (Robb 2026-12-18, a la Hypixel Skyblock). Outside nothing changes.
     */
    private static final double[] DUNGEON_ITEM_BUFF = {0.0, 0.20, 0.35, 0.50};

    public static double dungeonItemBuff(int coreTier) {
        return DUNGEON_ITEM_BUFF[Math.max(0, Math.min(MAX_CORE, coreTier))];
    }

    /** One piece in eight drops marked; a marked piece counts its trait this many times. */
    public static final double MARK_CHANCE = 1.0 / 8.0;
    public static final double MARK_TRAIT_FACTOR = 2.0;

    /** A roll takes the calling the player wears this often (any calling otherwise, and when none is worn). */
    public static final double ROLL_WORN_CALLING = 0.70;
    /** One roll in six is the calling's weapon instead of armour. */
    public static final double ROLL_WEAPON = 1.0 / 6.0;
    /** An armour slot the player lacks on that rung weighs this much against one they have. */
    public static final double ROLL_LACKING_WEIGHT = 3.0;

    /** Core shards of a floor that join into that floor's Core at the gear station. */
    public static final int SHARDS_PER_CORE = 10;
    /** Tallies to recast a piece to another calling, by rung. */
    private static final long[] RECAST_PRICE = {40, 90, 180};
    /** Tallies for a new trait, by rung; every earlier roll on the piece adds {@link #REROLL_STEP} of it. */
    private static final long[] REROLL_PRICE = {15, 35, 70};
    private static final double REROLL_STEP = 0.20;
    private static final double REROLL_CEILING = 3.0;

    /** A floor's signature weapon over the plain weapon of its kind and rung (Damage only). */
    public static final double SIGNATURE_DAMAGE = 1.15;

    /** All trait cooldown cuts together never take more than this off the calling ability. */
    public static final double ECHO_CAP = 0.30;

    // ------------------------------------------------------------------ what a full set is worth

    /**
     * Toughness of a full set on rung 1, 2, 3 for the even calling (Vanguard), inside a run without Core or boosters.
     * 2026-12-18, Robb's ladder (no caps any more: surface gear counts in full): Floor 1 asks for Combat II-III, Floor 2
     * for Combat IV-V, Floor 3 for the Deep's own Floor 2 gear with Cores. So rung 1 (Floor 1's drops) stands on
     * Combat IV bare, rung 2 (Floor 2's) on Combat V bare and, with Core III and boosters, past a fully boosted Combat
     * V; rung 3 one step further. Was 150 / 255 / 435 (built against the old entry line of about 93).
     */
    private static final double[] REF_TOUGHNESS = {395, 660, 1120};
    /** Damage of a full set with its weapon (Combat IV 93, Combat V 144). Was 41 / 68 / 112. */
    private static final double[] REF_DAMAGE = {93, 145, 230};
    private static final double[] REF_CRIT_CHANCE = {20, 27, 34};
    private static final double[] REF_CRIT_DAMAGE = {140, 185, 230};
    private static final double[] REF_ATTACK_SPREAD = {18, 28, 42};

    /** Helmet, chestplate, leggings, boots: their share of the set. */
    private static final double[] SLOT_SHARE = {0.20, 0.34, 0.26, 0.20};
    /** Speed sits mostly in the boots. */
    private static final double[] SLOT_SPEED_SHARE = {0.20, 0.20, 0.20, 0.40};
    /** The weapon's share of the calling's crit and attack spread. */
    private static final double WEAPON_CRIT_SHARE = 0.50;
    private static final double WEAPON_SPREAD_SHARE = 0.30;
    /** Speed a bow carries on rung 1, 2, 3. */
    private static final double[] BOW_SPEED = {3, 4, 5};

    /**
     * How a calling shifts the reference set: toughness and damage factor (DESIGN 2.2: a Bulwark has toughness x1.3
     * and damage x0.75, a Shade the other way round), Health per point of Defense, its share of crit and attack
     * spread, the Speed of its set per rung, and how much of its Damage the weapon carries.
     */
    private record Shape(double toughness, double damage, double healthPerDefense, double critChance,
                         double critDamage, double attackSpread, double[] speed, double weaponDamageShare) {
    }

    private static final Map<DungeonCalling, Shape> SHAPES = new EnumMap<>(DungeonCalling.class);

    static {
        SHAPES.put(DungeonCalling.BULWARK, new Shape(1.30, 0.75, 1.0, 0.6, 0.7, 0.6, new double[]{0, 0, 0}, 0.80));
        SHAPES.put(DungeonCalling.SHADE, new Shape(0.75, 1.30, 1.2, 1.4, 1.3, 0.4, new double[]{8, 10, 12}, 0.55));
        SHAPES.put(DungeonCalling.VANGUARD, new Shape(1.00, 1.00, 1.2, 1.0, 1.0, 1.3, new double[]{0, 0, 0}, 0.72));
        SHAPES.put(DungeonCalling.SANCTUARY, new Shape(1.15, 0.85, 2.4, 0.6, 0.7, 0.5, new double[]{4, 5, 6}, 0.85));
        SHAPES.put(DungeonCalling.SPIRITBIND, new Shape(0.90, 1.10, 1.6, 0.9, 0.9, 1.3, new double[]{5, 6, 8}, 0.70));
    }

    // ------------------------------------------------------------------ traits

    /** Size of a trait on a piece of rung 1, 2, 3. Stat traits add the stat; Echo and Leech are percent. */
    private static final Map<DeepTrait, double[]> TRAIT_SIZE = new EnumMap<>(DeepTrait.class);

    static {
        TRAIT_SIZE.put(DeepTrait.VIGOR, new double[]{2, 3, 4});
        TRAIT_SIZE.put(DeepTrait.GUARD, new double[]{4, 5, 6});
        TRAIT_SIZE.put(DeepTrait.EDGE, new double[]{1, 1.75, 2.75});
        TRAIT_SIZE.put(DeepTrait.KEEN, new double[]{1.5, 2, 2.5});
        TRAIT_SIZE.put(DeepTrait.CRUEL, new double[]{6, 8, 10});
        TRAIT_SIZE.put(DeepTrait.SWIFT, new double[]{2, 2.5, 3});
        TRAIT_SIZE.put(DeepTrait.ECHO, new double[]{2, 2.5, 3});
        TRAIT_SIZE.put(DeepTrait.LEECH, new double[]{0.5, 0.75, 1});
    }

    // ------------------------------------------------------------------ a line of stats

    /** The combat stats of one piece, or of a set. */
    public record Line(double damage, double defense, double health, double attackSpread, double critChance,
                       double critDamage, double speed) {

        public static final Line NONE = new Line(0, 0, 0, 0, 0, 0, 0);

        public double get(ItemCapability stat) {
            if (stat == null) {
                return 0.0;
            }
            return switch (stat) {
                case DAMAGE -> damage;
                case DEFENSE -> defense;
                case HEALTH -> health;
                case ATTACK_SPREAD -> attackSpread;
                case CRIT_CHANCE -> critChance;
                case CRIT_DAMAGE -> critDamage;
                case SPEED -> speed;
                default -> 0.0;
            };
        }

        public Line plus(Line other) {
            return other == null ? this : new Line(damage + other.damage, defense + other.defense,
                    health + other.health, attackSpread + other.attackSpread, critChance + other.critChance,
                    critDamage + other.critDamage, speed + other.speed);
        }

        public Line times(double factor) {
            return new Line(damage * factor, defense * factor, health * factor, attackSpread * factor,
                    critChance * factor, critDamage * factor, speed * factor);
        }

        /** The curve's toughness: (20 + Health) x (100 + Defense) / 100. */
        public double toughness() {
            return (20.0 + health) * (100.0 + defense) / 100.0;
        }
    }

    private static final Line[] ENTRY = new Line[EquippedGear.Slot.values().length];
    private static final Line[][][] ARMOUR = new Line[DungeonCalling.values().length][DungeonPiece.values().length][RUNGS];
    private static final Line[][] WEAPON = new Line[DungeonWeaponKind.values().length][RUNGS];

    static {
        ENTRY[EquippedGear.Slot.HELMET.ordinal()] = entryPiece("combat_helmet", false);
        ENTRY[EquippedGear.Slot.CHESTPLATE.ordinal()] = entryPiece("combat_chestplate", false);
        ENTRY[EquippedGear.Slot.LEGGINGS.ordinal()] = entryPiece("combat_leggings", false);
        ENTRY[EquippedGear.Slot.BOOTS.ordinal()] = entryPiece("combat_boots", false);
        ENTRY[EquippedGear.Slot.MAIN_HAND.ordinal()] = entryPiece("combat_sword", true);
        // Nothing on the first step of the surface ladder sits in the off hand: a surface charm counts nothing here.
        ENTRY[EquippedGear.Slot.OFF_HAND.ordinal()] = Line.NONE;

        for (DungeonCalling calling : DungeonCalling.values()) {
            Shape shape = SHAPES.get(calling);
            for (int r = 0; r < RUNGS; r++) {
                double defense = setDefense(REF_TOUGHNESS[r] * shape.toughness(), shape.healthPerDefense());
                double health = defense * shape.healthPerDefense();
                double damage = REF_DAMAGE[r] * shape.damage();
                double critChance = REF_CRIT_CHANCE[r] * shape.critChance();
                double critDamage = REF_CRIT_DAMAGE[r] * shape.critDamage();
                double spread = REF_ATTACK_SPREAD[r] * shape.attackSpread();
                for (DungeonPiece piece : DungeonPiece.values()) {
                    double share = SLOT_SHARE[piece.ordinal()];
                    ARMOUR[calling.ordinal()][piece.ordinal()][r] = new Line(
                            step(damage * (1.0 - shape.weaponDamageShare()) * share),
                            step(defense * share),
                            step(health * share),
                            step(spread * (1.0 - WEAPON_SPREAD_SHARE) * share),
                            step(critChance * (1.0 - WEAPON_CRIT_SHARE) * share),
                            step(critDamage * (1.0 - WEAPON_CRIT_SHARE) * share),
                            step(shape.speed()[r] * SLOT_SPEED_SHARE[piece.ordinal()]));
                }
                DungeonWeaponKind kind = calling.weapon();
                WEAPON[kind.ordinal()][r] = new Line(
                        step(damage * shape.weaponDamageShare()),
                        0.0,
                        0.0,
                        step(spread * WEAPON_SPREAD_SHARE),
                        step(critChance * WEAPON_CRIT_SHARE),
                        step(critDamage * WEAPON_CRIT_SHARE),
                        kind == DungeonWeaponKind.BOW ? BOW_SPEED[r] : 0.0);
            }
        }
    }

    private DungeonLadder() {
    }

    // ------------------------------------------------------------------ rule 1: the entry line

    /** The entry line of a slot: the Combat I piece of that slot with the fullest load the curve allows. */
    public static Line entry(EquippedGear.Slot slot) {
        return slot == null ? Line.NONE : ENTRY[slot.ordinal()];
    }

    /** The whole entry line: four pieces and the sword. */
    public static Line entryTotal() {
        Line sum = Line.NONE;
        for (Line line : ENTRY) {
            sum = sum.plus(line);
        }
        return sum;
    }

    /** The stats the entry line levels. Gathering stats are no business of a run and stay as they are. */
    public static boolean capped(ItemCapability stat) {
        if (stat == null) {
            return false;
        }
        return switch (stat) {
            case DAMAGE, DEFENSE, HEALTH, ATTACK_SPREAD, CRIT_CHANCE, CRIT_DAMAGE, SPEED, UNDEAD_DAMAGE,
                 UNDEAD_RESIST -> true;
            default -> false;
        };
    }

    /** What a stat of a surface piece counts inside a run: itself, at most the entry line of its slot. */
    public static double capInside(EquippedGear.Slot slot, ItemCapability stat, double value) {
        if (!capped(stat)) {
            return value;
        }
        return Math.min(value, entry(slot).get(stat));
    }

    /**
     * Surface items that are dungeon drops by story and count like dungeon gear of their floor: never capped
     * inside, never cut outside. Only the Ashen Katana, Floor 3's signature, which keeps its id and its own stats.
     */
    public static boolean countsInFull(String itemId) {
        return itemId != null && itemId.equalsIgnoreCase(DeepGear.ASHEN_KATANA);
    }

    // ------------------------------------------------------------------ rule 2: the rungs

    /** A rung, held to 1..3. */
    public static int rung(int rung) {
        return Math.max(1, Math.min(RUNGS, rung));
    }

    /** The rung a floor drops. */
    public static int rungOfFloor(int floor) {
        return rung(floor);
    }

    public static Line armour(DungeonCalling calling, DungeonPiece piece, int rung) {
        if (calling == null || piece == null) {
            return Line.NONE;
        }
        return ARMOUR[calling.ordinal()][piece.ordinal()][rung(rung) - 1];
    }

    public static Line weapon(DungeonWeaponKind kind, int rung) {
        if (kind == null) {
            return Line.NONE;
        }
        return WEAPON[kind.ordinal()][rung(rung) - 1];
    }

    /** A signature weapon: the plain weapon of its kind and rung with {@link #SIGNATURE_DAMAGE} on its Damage. */
    public static Line signature(DungeonWeaponKind kind, int rung) {
        Line plain = weapon(kind, rung);
        return new Line(step(plain.damage() * SIGNATURE_DAMAGE), plain.defense(), plain.health(),
                plain.attackSpread(), plain.critChance(), plain.critDamage(), plain.speed());
    }

    /** The bare stats of a piece of dungeon gear by id, inside a run; null for anything else. */
    public static Line base(String itemId) {
        DeepGear.Kind kind = DeepGear.parse(itemId);
        if (kind == null || kind.sigil()) {
            return null;
        }
        if (kind.piece() != null) {
            return armour(kind.calling(), kind.piece(), kind.rung());
        }
        return kind.signature() ? signature(kind.weapon(), kind.rung()) : weapon(kind.weapon(), kind.rung());
    }

    /** Four pieces of one calling and its weapon, bare, inside a run. */
    public static Line fullSet(DungeonCalling calling, int rung) {
        Line sum = weapon(calling.weapon(), rung);
        for (DungeonPiece piece : DungeonPiece.values()) {
            sum = sum.plus(armour(calling, piece, rung));
        }
        return sum;
    }

    // ------------------------------------------------------------------ rules 3 and 4, traits

    public static double coreLift(int core) {
        return CORE_LIFT[Math.max(0, Math.min(MAX_CORE, core))];
    }

    public static double traitSize(DeepTrait trait, int rung) {
        double[] sizes = trait == null ? null : TRAIT_SIZE.get(trait);
        return sizes == null ? 0.0 : sizes[rung(rung) - 1];
    }

    /** A trait's size on this piece: doubled when the piece is marked. */
    public static double traitSize(DeepTrait trait, int rung, boolean marked) {
        return traitSize(trait, rung) * (marked ? MARK_TRAIT_FACTOR : 1.0);
    }

    /**
     * What one stat of a piece of dungeon gear counts: (bare x Core lift + trait) in full inside a run,
     * x {@link #OUTSIDE_SHARE} outside.
     */
    public static double counted(Line base, ItemCapability stat, int rung, int core, DeepTrait trait, boolean marked,
                                 boolean inside) {
        if (base == null || stat == null) {
            return 0.0;
        }
        double value = base.get(stat) * (1.0 + coreLift(core));
        if (trait != null && trait.stat() == stat) {
            value += traitSize(trait, rung, marked);
        }
        return inside ? value : value * OUTSIDE_SHARE;
    }

    // ------------------------------------------------------------------ the gear station's prices

    public static long recastPrice(int rung) {
        return RECAST_PRICE[rung(rung) - 1];
    }

    /** Tallies for a new trait on a piece that was rolled again {@code rolls} times before. */
    public static long rerollPrice(int rung, int rolls) {
        double factor = Math.min(REROLL_CEILING, 1.0 + REROLL_STEP * Math.max(0, rolls));
        return Math.round(REROLL_PRICE[rung(rung) - 1] * factor);
    }

    // ------------------------------------------------------------------ how the tables are made

    /**
     * Defense of a set that reaches {@code toughness} with {@code ratio} Health per point of Defense: the positive
     * root of ratio x d^2 + (100 x ratio + 20) x d + 2000 - 100 x toughness = 0.
     */
    private static double setDefense(double toughness, double ratio) {
        double b = 100.0 * ratio + 20.0;
        double c = 2000.0 - 100.0 * toughness;
        return (-b + Math.sqrt(b * b - 4.0 * ratio * c)) / (2.0 * ratio);
    }

    /** Whole numbers from 10 up, halves below: what a tooltip can show without a tail. */
    private static double step(double value) {
        if (value <= 0.0) {
            return 0.0;
        }
        return value >= 10.0 ? Math.round(value) : Math.round(value * 2.0) / 2.0;
    }

    /**
     * A Combat I piece with a full load: thirteen Lapis and one Diamond on armour (the toughest build the curve's
     * own table lists), fourteen Diamond on the sword.
     */
    private static Line entryPiece(String itemId, boolean weapon) {
        ItemStats base = CombatCurve.exactBase(itemId);
        if (base == null) {
            throw new IllegalStateException("no curve base for " + itemId.toLowerCase(Locale.ROOT));
        }
        ItemStats full = new ItemStats();
        if (weapon) {
            full.setDiamondBoosters(14);
        } else {
            full.setLapisBoosters(13);
            full.setDiamondBoosters(1);
        }
        CombatCurve.applyTo(full, base);
        return new Line(full.getDamage(), full.getDefense(), full.getHealth(), full.getAttackSpread(),
                full.getCritChance(), full.getCritDamage(), 0.0);
    }
}
