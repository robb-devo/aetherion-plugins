package de.aetherion.fishing.isle;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudStage;
import de.aetherion.core.api.Vfx;

import de.aetherion.fishing.CastHooks;
import de.aetherion.fishing.CastSession;
import de.aetherion.fishing.Feed;
import de.aetherion.fishing.FishingSkills;
import de.aetherion.fishing.LureHead;
import de.aetherion.fishing.LureLook;
import de.aetherion.items.util.InventoryDrops;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The cast on Fishing Eldervale — the same strike bar as the harbour, with stakes:
 * <ul>
 *   <li><b>What's on the line</b> is decided at the bite. Commons show their name; rares arrive as
 *   "something heavy" with a narrower window; a legendary goes quiet and the marker runs fast.</li>
 *   <li><b>Heat</b>: the clean-catch streak warms the water — Warm 3, Hot 5, Boiling 10,
 *   Whirlpool 20 — and each step pulls rarer fish. One miss and it's gone.</li>
 *   <li><b>Perfect chains</b>: back-to-back gold reels climb a scale and weigh the fish again —
 *   perfect fishing lands heavier fish.</li>
 *   <li><b>Second chance</b>: lose a rare and it keeps circling that water for 40 seconds.</li>
 * </ul>
 */
public final class TheLine {

    public static final int WARM = 3;
    public static final int HOT = 5;
    public static final int BOILING = 10;
    public static final int WHIRLPOOL = 20;
    private static final long SECOND_CHANCE_MS = 40_000L;
    private static final int[] PENTATONIC = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24};
    /** Isle catches before the bite card stops explaining the bar. */
    private static final long TUTORIAL_CATCHES = 15L;

    /** What took the bait, parked on the cast. */
    record Bite(Species species, String water, boolean shoal, Bait bait, int heat, boolean returning) {
    }

    private record Chance(Species species, String water, long until) {
    }

    private final FishIsle isle;
    private final Map<UUID, Integer> chains = new ConcurrentHashMap<>();
    private final Map<UUID, Chance> chances = new ConcurrentHashMap<>();
    private final Map<UUID, Species> forced = new ConcurrentHashMap<>();
    private final Map<UUID, Long> fountainCoins = new ConcurrentHashMap<>();
    /** Last catch / miss line per player — ambient action-bar hints wait until it has been read. */
    private final Map<UUID, Long> lastBeat = new ConcurrentHashMap<>();

    TheLine(FishIsle isle) {
        this.isle = isle;
    }

    void forget(UUID id) {
        chains.remove(id);
        chances.remove(id);
        forced.remove(id);
        fountainCoins.remove(id);
        lastBeat.remove(id);
    }

    /** True when no catch / miss line went up in the last few seconds. */
    boolean quiet(UUID id) {
        Long last = lastBeat.get(id);
        return last == null || System.currentTimeMillis() - last > 3_500L;
    }

    // ------------------------------------------------------------------ heat

    public static int heat(int streak) {
        if (streak >= WHIRLPOOL) {
            return 4;
        }
        if (streak >= BOILING) {
            return 3;
        }
        if (streak >= HOT) {
            return 2;
        }
        return streak >= WARM ? 1 : 0;
    }

    public static String heatName(int heat, boolean german) {
        if (!german) {
            return heatName(heat);
        }
        return switch (heat) {
            case 1 -> "§eWarm";
            case 2 -> "§6Heißes Wasser";
            case 3 -> "§cKochend";
            case 4 -> "§dStrudel";
            default -> "";
        };
    }

    public static String heatName(int heat) {
        return switch (heat) {
            case 1 -> "§eWarm";
            case 2 -> "§6Hot Water";
            case 3 -> "§cBoiling";
            case 4 -> "§dWhirlpool";
            default -> "";
        };
    }

    int chain(UUID id) {
        return chains.getOrDefault(id, 0);
    }

    /** DEV: the next bite on the isle is this species. */
    public void force(Player player, Species species) {
        forced.put(player.getUniqueId(), species);
    }

    /** A forced bite is still waiting for this player's next cast. */
    boolean forced(UUID id) {
        return forced.containsKey(id);
    }

    // ------------------------------------------------------------------ hooks

    double settle(Player player, Location hook) {
        double factor = 1.0d;
        if (isle.shoals().inShoal(hook)) {
            factor *= isle.shoals().waitFactor(player);
        }
        if (isle.events().runActive() && LakeWorld.lakeLevel(hook.getY())) {
            factor *= LakeEvents.RUN_WAIT;
        }
        Bait bait = isle.profiles().of(player).activeBait();
        if (bait == Bait.BREADCRUMB) {
            factor *= 0.8d;
        }
        return Math.max(0.2d, factor);
    }

    int extraLures(Location hook) {
        return isle.shoals().inShoal(hook) ? 1 : 0;
    }

    String waitTag(Player player, Location hook, int streak) {
        StringBuilder tag = new StringBuilder();
        Waters.Water water = isle.waters().at(hook);
        tag.append(water == null ? "§3open water" : water.colored());
        int heat = heat(streak);
        if (heat > 0) {
            tag.append(" §8· ").append(heatName(heat));
        }
        if (isle.shoals().inShoal(hook)) {
            tag.append(" §8· §b≋ Shoal");
        }
        Chance chance = chances.get(player.getUniqueId());
        if (chance != null && water != null && water.id().equals(chance.water())) {
            long left = (chance.until() - System.currentTimeMillis()) / 1000L;
            if (left > 0L) {
                tag.append(" §8· §5circling ").append(left).append("s");
            }
        }
        Bait bait = isle.profiles().of(player).activeBait();
        if (bait != null) {
            tag.append(" §8· §7").append(bait.display());
        }
        return tag.toString();
    }

    /** What swims in was rolled before the bite, so the fish under the float can show it. */
    private record Coming(Species species) {
    }

    /**
     * A fish starts to swim in: roll it now and say how it looks. The bite takes this fish (unless a forced bite or
     * a returning one takes its place).
     */
    LureLook biter(Player player, CastSession session, Location hook, int streak) {
        Species species = forced.get(player.getUniqueId());
        if (species == null) {
            AnglerProfiles.Profile profile = isle.profiles().of(player);
            species = roll(player, isle.waters().at(hook), hook, isle.shoals().inShoal(hook), profile.activeBait(),
                    heat(streak));
            session.tag(new Coming(species));
        }
        return look(species);
    }

    static LureLook look(Species species) {
        return switch (species.rarity()) {
            case LEGENDARY -> species == Species.PALE_GHOST ? LureLook.PALE : LureLook.GOLD;
            case RARE -> LureLook.HEAVY;
            case RUN -> LureLook.SILVER;
            case UNCOMMON -> species.look() == LureHead.Look.TROPICAL ? LureLook.BREAM : LureLook.PERCH;
            default -> species.look() == LureHead.Look.SALMON ? LureLook.PERCH : LureLook.DACE;
        };
    }

    CastHooks.BiteCue bite(Player player, CastSession session, Location hook, int streak) {
        UUID id = player.getUniqueId();
        Waters.Water water = isle.waters().at(hook);
        String waterId = water == null ? null : water.id();
        boolean shoal = isle.shoals().inShoal(hook);
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        Bait bait = profile.activeBait();
        int heat = heat(streak);

        Species species = forced.remove(id);
        boolean returning = false;
        Chance chance = chances.get(id);
        if (species == null && chance != null) {
            if (chance.until() < System.currentTimeMillis()) {
                chances.remove(id);
            } else if (waterId != null && waterId.equals(chance.water())) {
                chances.remove(id);
                double odds = chance.species().rarity() == Species.Rarity.LEGENDARY ? 0.5d : 0.6d;
                if (ThreadLocalRandom.current().nextDouble() < odds) {
                    species = chance.species();
                    returning = true;
                }
            }
        }
        if (species == null && session.tag() instanceof Coming coming) {
            species = coming.species();
        }
        if (species == null) {
            species = roll(player, water, hook, shoal, bait, heat);
        }
        if (bait != null) {
            spendBait(player, profile, bait);
        }
        session.tag(new Bite(species, waterId, shoal, bait, heat, returning));

        Species.Rarity rarity = species.rarity();
        if (rarity == Species.Rarity.RARE) {
            session.resizeZone(-1);
            session.pull(CastSession.Pull.HEAVY);
        } else if (rarity == Species.Rarity.LEGENDARY) {
            session.resizeZone(-1);
            session.fastMarker(true);
            session.pull(CastSession.Pull.GIANT);
        }

        String hint = profile.catches() < TUTORIAL_CATCHES ? "§7reel on green §8· §6gold is perfect" : null;
        if (returning) {
            return new CastHooks.BiteCue(Feed.t(player, "§5It's back!", "§5Er ist zurück!"), "§7The " + species.colored() + " §7took it again",
                    Sound.BLOCK_BELL_RESONATE, 1.2f);
        }
        return switch (rarity) {
            case LEGENDARY -> {
                if (player.getWorld() != null) {
                    player.getWorld().playSound(hook, Sound.BLOCK_BELL_RESONATE, SoundCategory.PLAYERS, 1.0f, 0.5f);
                }
                yield new CastHooks.BiteCue(Feed.t(player, "§6Something enormous!", "§6Etwas Riesiges!"), "§eThe water goes still… §8· §ffast line", Sound.BLOCK_BEACON_POWER_SELECT, 0.6f);
            }
            case RARE -> new CastHooks.BiteCue(Feed.t(player, "§9Something heavy!", "§9Etwas Schweres!"), "§7It's pulling hard §8· §fnarrow window",
                    Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 0.8f);
            case RUN -> new CastHooks.BiteCue(Feed.t(player, "§fSilver!", "§fSilber!"), hint != null ? hint : "§7Herring on the line",
                    Sound.BLOCK_NOTE_BLOCK_CHIME, 1.8f);
            default -> new CastHooks.BiteCue(Feed.t(player, "§bBite!", "§bBiss!"), hint != null ? hint : species.colored() + " §8· §7on the line",
                    Sound.BLOCK_NOTE_BLOCK_CHIME, 1.6f);
        };
    }

    String landed(Player player, CastSession session, Location hook, boolean perfect, int streak) {
        if (!(session.tag() instanceof Bite bite)) {
            return null;
        }
        UUID id = player.getUniqueId();
        lastBeat.put(id, System.currentTimeMillis());
        chances.remove(id);
        int chain = perfect ? chains.merge(id, 1, Integer::sum) : 0;
        if (!perfect) {
            chains.remove(id);
        } else {
            int step = PENTATONIC[Math.min(PENTATONIC.length - 1, chain - 1)];
            float pitch = (float) Math.pow(2.0d, (step - 12) / 12.0d);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, SoundCategory.PLAYERS, 0.5f, pitch);
        }
        Species species = bite.species();
        double kg = weigh(player, species, bite.bait(), perfect ? Math.min(3, chain) : 0);
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        profile.catches++;
        profile.bestStreak = Math.max(profile.bestStreak, streak);
        AnglerProfiles.Entry entry = profile.log.computeIfAbsent(species, ignored -> new AnglerProfiles.Entry());
        boolean first = entry.count == 0;
        int tierBefore = first ? -1 : Trophies.tier(species, entry.bestKg);
        boolean pb = !first && kg > entry.bestKg;
        entry.count++;
        if (kg > entry.bestKg) {
            entry.bestKg = kg;
        }
        isle.profiles().markDirty();

        boolean trophy = Trophies.isTrophy(species, kg);
        if (trophy) {
            profile.trophies++;
            InventoryDrops.give(player, isle.trophies().item(species, kg));
            de.aetherion.core.api.ItemFactoryAccess signatures = de.aetherion.core.api.AetherServices.items();
            if (signatures != null) {
                signatures.noteSignature(player, "fish_trophy");
            }
        }
        if (first) {
            newSpecies(player, species, kg, profile);
        } else if (trophy) {
            trophyBeat(player, species, kg);
        }
        if (pb && Trophies.tier(species, kg) > tierBefore && Trophies.tier(species, kg) >= 1) {
            Feed.note(player, BarChrome.Icon.FISH, NamedTextColor.GREEN, Feed.TICKS,
                    Feed.t(player, "§a▲ New best ", "§a▲ Neue Bestmarke ") + species.colored() + " §f" + LakeText.kg(kg),
                    weightWord(Trophies.tier(species, kg)) + Feed.t(player, " §8· more Log points", " §8· mehr Log-Punkte"));
        }
        // Only brag about records worth hearing: every rare / legendary, heavy uncommons, very heavy commons.
        boolean notable = switch (species.rarity()) {
            case RARE, LEGENDARY -> true;
            case UNCOMMON -> species.share(kg) >= 0.6d;
            default -> species.share(kg) >= 0.75d;
        };
        if (isle.profiles().offerRecord(species, player, kg) && notable) {
            for (Player visitor : LakeWorld.visitors()) {
                Feed.note(visitor, BarChrome.Icon.CROWN, NamedTextColor.GOLD, Feed.LONG_TICKS,
                        Feed.t(visitor, "§6Isle record", "§6Inselrekord") + " §8· §f" + player.getName(),
                        species.colored() + " §f" + LakeText.kg(kg),
                        Feed.t(visitor, "§7The heaviest on the isle", "§7Der schwerste der Insel"));
            }
        }
        if (species.rarity() == Species.Rarity.LEGENDARY) {
            legendary(player, species, kg);
        }
        if (bite.shoal()) {
            isle.shoals().onCatch(player);
        }
        String event = isle.events().onCatch(player, hook, perfect, streak, bite.water());
        String fountain = "wishing_fountain".equals(bite.water()) ? fountainCoin(player) : null;
        heatBeat(player, streak);
        isle.log().settleRank(player);
        isle.lesson().onCatch(player, species, isle.waters().at(hook));
        isle.strand().landed(player, bite.water(), species, perfect, session.pull() != CastSession.Pull.NONE);

        StringBuilder out = new StringBuilder(species.colored()).append(" §f").append(LakeText.kg(kg));
        if (first) {
            out.append(" §e★ new");
        } else if (pb) {
            out.append(" §a▲ PB");
        }
        if (trophy) {
            out.append(" §6✦");
        }
        if (chain >= 2) {
            out.append(" §6✧").append(chain);
        }
        if (event != null) {
            out.append(" §8· ").append(event);
        }
        if (fountain != null) {
            out.append(" §8· ").append(fountain);
        }
        return out.toString();
    }

    boolean missed(Player player, CastSession session, Location hook, boolean timeout, int streak) {
        UUID id = player.getUniqueId();
        lastBeat.put(id, System.currentTimeMillis());
        chains.remove(id);
        isle.lesson().onMiss(player, session.tag() instanceof Bite bite ? bite.species() : null);
        if (session.tag() instanceof Bite bite) {
            Species species = bite.species();
            if (species.rarity() == Species.Rarity.RARE || species.rarity() == Species.Rarity.LEGENDARY) {
                if (bite.water() != null) {
                    chances.put(id, new Chance(species, bite.water(), System.currentTimeMillis() + SECOND_CHANCE_MS));
                }
                boolean giant = species.rarity() == Species.Rarity.LEGENDARY;
                Feed.note(player, BarChrome.Icon.FISH, NamedTextColor.LIGHT_PURPLE, Feed.LONG_TICKS,
                        giant ? Feed.t(player, "§6Something enormous got away", "§6Etwas Riesiges ist entkommen")
                                : Feed.t(player, "§9Something heavy got away", "§9Etwas Schweres ist entkommen"),
                        bite.water() == null ? Feed.t(player, "§8Gone.", "§8Weg.")
                                : Feed.t(player, "§5It is still circling", "§5Er kreist noch hier"),
                        bite.water() == null ? null
                                : Feed.t(player, "§fCast here again within 40 s", "§fWirf hier in 40 s noch einmal aus"));
                player.playSound(player.getLocation(), Sound.ENTITY_FISH_SWIM, SoundCategory.PLAYERS, 1.0f, 0.5f);
            }
        }
        if (streak <= 0) {
            return false;
        }
        if (isle.events().forgive(player)) {
            LakeText.bar(player, de.aetherion.fishing.Feed.t(player, "§fThe run forgives one. §7Streak kept.",
                    "§fDer Silberzug verzeiht einen. §7Serie bleibt."));
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ rolls

    private Species roll(Player player, Waters.Water water, Location hook, boolean shoal, Bait bait, int heat) {
        World world = hook.getWorld();
        long time = world == null ? 6000L : world.getTime();
        boolean night = time >= 13_000L && time <= 23_000L;
        boolean rain = world != null && world.hasStorm();
        boolean lakeLevel = LakeWorld.lakeLevel(hook.getY());
        if (water == null && !lakeLevel) {
            return Species.BROOK_TROUT;
        }
        double[] uMul = {1.0d, 1.1d, 1.2d, 1.25d, 1.3d};
        double[] rMul = {1.0d, 1.0d, 1.25d, 1.5d, 2.0d};
        double[] lMul = {1.0d, 1.0d, 1.0d, 1.5d, 2.5d};
        double u = uMul[heat];
        double r = rMul[heat];
        double l = lMul[heat];
        double catchStat = isle.stats().catchBonus(player);
        r *= 1.0d + Math.min(0.6d, catchStat / 300.0d);
        l *= 1.0d + Math.min(0.5d, catchStat / 400.0d);
        if (shoal) {
            u *= 1.3d;
            r *= 1.6d;
            l *= 2.0d;
        }
        r *= 1.0d + FishingSkills.treeShare(player, "fishing_rare_bites");
        l *= 1.0d + FishingSkills.treeShare(player, "fishing_legendary_bites");
        if (bait == Bait.SILVER_SPINNER) {
            r *= 1.5d;
        } else if (bait == Bait.EMPERORS_FEAST) {
            r *= 1.3d;
            l *= 3.0d;
        } else if (bait == Bait.GLOW_GRUBS && night) {
            r *= 1.3d;
        }
        boolean emperorGate = heat >= 3 || shoal || bait == Bait.EMPERORS_FEAST;

        Species[] all = Species.values();
        double[] weights = new double[all.length];
        double total = 0.0d;
        for (int i = 0; i < all.length; i++) {
            Species species = all[i];
            if (species == Species.SILVERRUN_HERRING) {
                continue;
            }
            double home = species.home(water);
            if (home <= 0.0d) {
                continue;
            }
            double w = species.rarity().weight() * home * species.when(night, rain);
            if (w <= 0.0d) {
                continue;
            }
            switch (species.rarity()) {
                case UNCOMMON -> w *= u;
                case RARE -> w *= r;
                case LEGENDARY -> {
                    if (species == Species.GOLDSCALE_EMPEROR && !emperorGate) {
                        w = 0.0d;
                    }
                    w *= l;
                }
                default -> {
                }
            }
            if (bait == Bait.GLOW_GRUBS && species.when(true, false) >= 2.0d) {
                w *= 2.0d;
            }
            if (bait == Bait.HEAVY_SINKER && (species == Species.DEEPWATER_GAR
                    || species == Species.MIRRORBACK_STURGEON || species == Species.OLD_WHISKERS)) {
                w *= 1.6d;
            }
            weights[i] = w;
            total += w;
        }
        if (isle.events().runActive() && lakeLevel && (water == null || water.kind() == Waters.Kind.LAKE)) {
            double run = total * 0.8d;
            weights[Species.SILVERRUN_HERRING.ordinal()] = run;
            total += run;
        }
        if (total <= 0.0d) {
            return water != null && water.kind() == Waters.Kind.TARN ? Species.BROOK_TROUT : Species.SILVER_PERCH;
        }
        double pick = ThreadLocalRandom.current().nextDouble() * total;
        for (int i = 0; i < all.length; i++) {
            pick -= weights[i];
            if (pick < 0.0d && weights[i] > 0.0d) {
                return all[i];
            }
        }
        return Species.SILVER_PERCH;
    }

    /** Skewed light; every extra roll keeps the heaviest; Heavier Fish adds its share on top. */
    private double weigh(Player player, Species species, Bait bait, int chainRolls) {
        int rolls = 1 + chainRolls;
        if (bait == Bait.HEAVY_SINKER) {
            rolls++;
        }
        double best = 0.0d;
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < rolls; i++) {
            best = Math.max(best, rng.nextDouble());
        }
        double kg = species.minKg() + (species.maxKg() - species.minKg()) * Math.pow(best, 2.2d);
        // Heavier Fish (Fishing tree), never past the species' top weight the Angler's Log shows
        kg = Math.min(species.maxKg(), kg * (1.0d + FishingSkills.treeShare(player, "fishing_heavier")));
        return Math.round(kg * 100.0d) / 100.0d;
    }

    private void spendBait(Player player, AnglerProfiles.Profile profile, Bait bait) {
        int left = Math.max(0, profile.charges(bait) - 1);
        profile.bait.put(bait, left);
        isle.profiles().markDirty();
        if (left == 0) {
            profile.activeBait = null;
            Feed.note(player, BarChrome.Icon.BOBBER, NamedTextColor.GRAY, Feed.TICKS,
                    Feed.t(player, "§7Last §f", "§7Letzter Köder: §f") + bait.display() + Feed.t(player, " §7used", ""),
                    Feed.t(player, "§8Tilly at the Bait Shack makes more", "§8Tilly in der Köderhütte macht neue"));
        }
    }

    // ------------------------------------------------------------------ beats

    private void newSpecies(Player player, Species species, double kg, AnglerProfiles.Profile profile) {
        int xp = species.rarity().firstXp();
        FishingSkills.bonus(player, xp);
        int known = profile.speciesCount();
        Feed.note(player, BarChrome.Icon.STAR, NamedTextColor.AQUA, Feed.LONG_TICKS,
                Feed.t(player, "§bNew species: ", "§bNeue Art: ") + species.colored(),
                "§f" + LakeText.kg(kg) + " §8· §7" + species.rarity().label() + " §8· §7Log " + known + "/" + Species.values().length,
                "§a+" + xp + Feed.t(player, " Fishing EXP", " Angel-EP"));
        player.playSound(player.getLocation(), Sound.UI_TOAST_IN, SoundCategory.PLAYERS, 1.0f, 1.2f);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.4f, 1.6f);
        if (Trophies.isTrophy(species, kg)) {
            trophyBeat(player, species, kg);
        }
    }

    private void trophyBeat(Player player, Species species, double kg) {
        Feed.note(player, BarChrome.Icon.CROWN, NamedTextColor.GOLD, Feed.LONG_TICKS,
                Feed.t(player, "§6Trophy: ", "§6Trophäe: ") + species.colored() + " §f" + LakeText.kg(kg),
                Feed.t(player, "§7Worth about §6", "§7Etwa §6") + LakeText.coins(Trophies.value(species, kg))
                        + Feed.t(player, " coins §7at the Trophy House", " Münzen §7im Trophäenhaus"));
        player.playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, SoundCategory.PLAYERS, 0.6f, 1.3f);
        Location at = player.getLocation().add(0, 1.2, 0);
        Vfx.burst(at, Vfx.GOLD, 0.8d, 12);
    }

    private void legendary(Player player, Species species, double kg) {
        for (Player visitor : LakeWorld.visitors()) {
            if (!visitor.equals(player)) {
                Feed.note(visitor, BarChrome.Icon.CROWN, NamedTextColor.GOLD, Feed.LONG_TICKS,
                        Feed.t(visitor, "§6Legendary catch", "§6Legendärer Fang") + " §8· §f" + player.getName(),
                        species.colored() + " §f" + LakeText.kg(kg));
            }
            visitor.playSound(visitor.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.8f, 0.7f);
        }
        // the one big moment of the lake: the banner with the ring, and light over the angler
        HudStage.burst(player, species.display(), LakeText.kg(kg) + Feed.t(player, " · the lake will talk about this",
                " · davon spricht der ganze See"));
        Location feet = player.getLocation();
        Vfx.pillar(feet, Vfx.GOLD, 0.9d, 6.0d, 50);
        Vfx.wave(feet.clone().add(0, 0.1, 0), Vfx.GOLD, 4.0d, 24);
        Vfx.burst(feet.clone().add(0, 1.6, 0), Vfx.SPARK, 1.4d, 16);
    }

    /** Heat steps are news for the Feed; a Whirlpool is news for the whole isle. */
    private void heatBeat(Player player, int streak) {
        if (streak == BOILING) {
            Feed.note(player, BarChrome.Icon.STAR, NamedTextColor.RED, Feed.LONG_TICKS,
                    Feed.t(player, "§cBoiling ✦10", "§cKochend ✦10"),
                    Feed.t(player, "§7Ten clean in a row", "§7Zehn sauber in Folge"),
                    Feed.t(player, "§7Rare fish are paying attention", "§7Seltene Fische werden aufmerksam"));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, SoundCategory.PLAYERS, 0.8f, 1.2f);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, SoundCategory.PLAYERS, 0.8f, 1.5f);
        } else if (streak == WHIRLPOOL) {
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1.0f, 1.0f);
            for (Player visitor : LakeWorld.visitors()) {
                boolean self = visitor.equals(player);
                Feed.note(visitor, BarChrome.Icon.STAR, NamedTextColor.LIGHT_PURPLE, Feed.LONG_TICKS,
                        self ? Feed.t(visitor, "§dWhirlpool ✦20", "§dStrudel ✦20")
                                : "§f" + player.getName() + Feed.t(visitor, " §7is in a §dWhirlpool", " §7ist im §dStrudel"),
                        Feed.t(visitor, "§7Twenty clean in a row", "§7Zwanzig sauber in Folge"),
                        self ? Feed.t(visitor, "§7The royalty of the lake listens", "§7Die Könige des Sees hören zu") : null);
            }
        }
    }

    /** The Wishing Fountain gives back a coin now and then. */
    private String fountainCoin(Player player) {
        long now = System.currentTimeMillis();
        Long last = fountainCoins.get(player.getUniqueId());
        if (last != null && now - last < 20_000L) {
            return null;
        }
        fountainCoins.put(player.getUniqueId(), now);
        long coins = 3L + ThreadLocalRandom.current().nextInt(10);
        FishingSkills.coins(player, coins);
        return "§eA wished-on coin §6+" + coins;
    }

    static String weightWord(int tier, boolean german) {
        if (!german) {
            return weightWord(tier);
        }
        return switch (tier) {
            case 3 -> "§6Rekordklasse";
            case 2 -> "§eGoldgewicht";
            case 1 -> "§fSilbergewicht";
            default -> "§7Bronzegewicht";
        };
    }

    static String weightWord(int tier) {
        return switch (tier) {
            case 3 -> "§6record class";
            case 2 -> "§egold weight";
            case 1 -> "§fsilver weight";
            default -> "§7bronze weight";
        };
    }
}
