package de.aetherion.fishing.isle;

import de.aetherion.core.api.BarChrome;
import de.aetherion.fishing.Feed;
import de.aetherion.fishing.FishingSkills;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.economy.CompressedResource;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Fishing strand on the isle (Skywater, 2026-12-12): straight out across the lake, ring by ring, never back to the
 * mainland (Robb's straight-road rule). Each ring opens at a Fishing level at its gate ({@link FishGates}); between
 * the gates the isle asks for one thing at a time and pays for it:
 * <pre>
 *   FI3 Into the Reeds (5)   reeds         8 fish in Reedwater or Boathouse Reach, 3 of them on a gold strike
 *                            (Ripple Rod)  crafted, Quests reads the bag
 *                            cod_delivery  3 Compressed Cod for the Smoker, from Fishing 10 (was the Dock Scaler's)
 *   FI4 The Long Pier (12)   pier          12 fish in Mirror Reach or Westwater, one of them rare
 *   FI5 The Rim (12)         rim           one fish from each crag water (their gates open at 12)
 *   FI6 The Deep (20)        deep          10 fish in South Deep or Bellwater, 3 fights won there
 *                            trophy_delivery  a Trophy Fish for the Smoker's wall (was the Dock Scaler's)
 *                            (The Keelhaul) crafted
 *   FI7 The Sky Eye (30)     eye           a legendary landed in the Sky Eye
 *                            isle_done     a fish from every water, shown to Maren
 * </pre>
 * Amounts and pay in {@code fish-strand} (one table). Every note goes under the compass, NPC words to their bubble.
 */
public final class FishStrand {

    public static final String REEDS = "reeds";
    public static final String COD = "cod_delivery";
    public static final String PIER = "pier";
    public static final String RIM = "rim";
    public static final String DEEP = "deep";
    public static final String TROPHY = "trophy_delivery";
    public static final String EYE = "eye";
    public static final String DONE = "isle_done";
    /** One step per water a fish was landed in: {@code caught_<water>}. */
    static final String CAUGHT = "caught_";
    private static final long ASK_AGAIN_MS = 45_000L;

    private final FishIsle isle;
    private final Map<String, Long> asked = new ConcurrentHashMap<>();

    FishStrand(FishIsle isle) {
        this.isle = isle;
    }

    ConfigurationSection cfg(String key) {
        ConfigurationSection root = isle.plugin().getConfig().getConfigurationSection("fish-strand." + key);
        return root == null ? new MemoryConfiguration() : root;
    }

    private List<String> waters(String key, List<String> fallback) {
        List<String> list = cfg(key).getStringList("waters");
        return list.isEmpty() ? fallback : list;
    }

    List<String> reedWaters() {
        return waters("reeds", List.of("reedwater", "boathouse_reach"));
    }

    List<String> pierWaters() {
        return waters("pier", List.of("mirror_reach", "westwater"));
    }

    List<String> rimWaters() {
        return waters("rim", List.of("westcliff_pools", "eastridge_tarns", "tower_pools"));
    }

    List<String> deepWaters() {
        return waters("deep", List.of("south_deep", "bellwater_cove"));
    }

    String eyeWater() {
        return cfg("eye").getString("water", "sky_eye");
    }

    /** How many a step wants ({@code reeds_fish}, {@code reeds_gold}, {@code pier_fish}, {@code cod} ...); 0 unknown. */
    public int wanted(String key) {
        if (key == null) {
            return 0;
        }
        return switch (key.toLowerCase(Locale.ROOT)) {
            case "reeds_fish" -> Math.max(1, cfg("reeds").getInt("fish", 8));
            case "reeds_gold" -> Math.max(0, cfg("reeds").getInt("gold", 3));
            case "pier_fish" -> Math.max(1, cfg("pier").getInt("fish", 12));
            case "pier_rare" -> Math.max(0, cfg("pier").getInt("rare", 1));
            case "deep_fish" -> Math.max(1, cfg("deep").getInt("fish", 10));
            case "deep_fights" -> Math.max(0, cfg("deep").getInt("fights", 3));
            case "cod", COD -> Math.max(1, cfg("cod-delivery").getInt("amount", 3));
            case "cod_level" -> Math.max(0, cfg("cod-delivery").getInt("level", 10));
            case "trophy_level" -> Math.max(0, cfg("trophy-delivery").getInt("level", 20));
            case "rim" -> rimWaters().size();
            case "waters" -> isle.gates().all().size();
            default -> 0;
        };
    }

    /**
     * A running tally for the strand's label: the profile's counters, plus {@code cod_carried}, {@code trophies_carried},
     * {@code rim_done} (crag waters fished) and {@code waters_caught} (waters a fish was landed in).
     */
    public int count(Player player, String key) {
        if (player == null || key == null) {
            return 0;
        }
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        return switch (key.toLowerCase(Locale.ROOT)) {
            case "cod_carried" -> codCarried(player);
            case "trophies_carried" -> trophiesCarried(player);
            case "rim_done" -> (int) rimWaters().stream().filter(w -> profile.did(CAUGHT + w)).count();
            case "waters_caught" -> (int) isle.gates().all().stream().filter(l -> profile.did(CAUGHT + l.water())).count();
            default -> profile.count(key.toLowerCase(Locale.ROOT));
        };
    }

    /** The first crag water this player has not landed a fish in yet (the arrow's next target), or null. */
    public String nextRim(Player player) {
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        for (String water : rimWaters()) {
            if (!profile.did(CAUGHT + water)) {
                return water;
            }
        }
        return null;
    }

    /** The first water this player has not landed a fish in yet (deepest last), or null. */
    public String nextWater(Player player) {
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        for (FishGates.Lock lock : isle.gates().all()) {
            if (!profile.did(CAUGHT + lock.water())) {
                return lock.water();
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ the catch

    /** A fish was landed on the isle (TheLine, after the Log): the strand's tallies move. */
    void landed(Player player, String water, Species species, boolean perfect, boolean fought) {
        if (player == null || water == null || species == null) {
            return;
        }
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        boolean changed = profile.steps.add(CAUGHT + water);
        if (!profile.did(REEDS) && reedWaters().contains(water)) {
            bump(profile, "reeds_fish");
            if (perfect) {
                bump(profile, "reeds_gold");
            }
            changed = true;
            if (profile.count("reeds_fish") >= wanted("reeds_fish") && profile.count("reeds_gold") >= wanted("reeds_gold")) {
                finish(player, REEDS, LakeRole.LAKEWATCHER,
                        Feed.t(player, "§6Into the Reeds", "§6Ins Schilf"),
                        Feed.t(player, "Pike and gold strikes. You've got the reeds' measure now. Out on the Long Pier the water's deeper; "
                                        + "see the Pier Warden at Fishing " + isle.gates().levelOf("mirror_reach") + ".",
                                "Hechte und goldene Bisse. Das Schilf hast du jetzt im Griff. Draußen am Langen Steg ist das Wasser tiefer; "
                                        + "geh ab Fishing " + isle.gates().levelOf("mirror_reach") + " zum Stegwart."));
            } else {
                tally(player, Feed.t(player, "§6Into the Reeds", "§6Ins Schilf"),
                        Feed.t(player, "§fFish §e" + Math.min(profile.count("reeds_fish"), wanted("reeds_fish")) + "/" + wanted("reeds_fish")
                                        + " §8· §fgold §e" + Math.min(profile.count("reeds_gold"), wanted("reeds_gold")) + "/" + wanted("reeds_gold"),
                                "§fFische §e" + Math.min(profile.count("reeds_fish"), wanted("reeds_fish")) + "/" + wanted("reeds_fish")
                                        + " §8· §fgold §e" + Math.min(profile.count("reeds_gold"), wanted("reeds_gold")) + "/" + wanted("reeds_gold")));
            }
        }
        if (!profile.did(PIER) && pierWaters().contains(water)) {
            bump(profile, "pier_fish");
            boolean rare = species.rarity() == Species.Rarity.RARE || species.rarity() == Species.Rarity.LEGENDARY;
            if (rare) {
                bump(profile, "pier_rare");
            }
            changed = true;
            if (profile.count("pier_fish") >= wanted("pier_fish") && profile.count("pier_rare") >= wanted("pier_rare")) {
                finish(player, PIER, LakeRole.PIER_WARDEN,
                        Feed.t(player, "§6The Long Pier", "§6Der Lange Steg"),
                        Feed.t(player, "That's the pier's water fished proper. Up on the crags three cold pools wait; one fish from each and the rim is yours.",
                                "Das Wasser am Steg ist ordentlich befischt. Oben auf den Felsen warten drei kalte Becken; ein Fisch aus jedem, dann gehört dir der Rand."));
            } else {
                tally(player, Feed.t(player, "§6The Long Pier", "§6Der Lange Steg"),
                        Feed.t(player, "§fFish §e" + Math.min(profile.count("pier_fish"), wanted("pier_fish")) + "/" + wanted("pier_fish")
                                        + " §8· §9rare §e" + Math.min(profile.count("pier_rare"), wanted("pier_rare")) + "/" + wanted("pier_rare"),
                                "§fFische §e" + Math.min(profile.count("pier_fish"), wanted("pier_fish")) + "/" + wanted("pier_fish")
                                        + " §8· §9selten §e" + Math.min(profile.count("pier_rare"), wanted("pier_rare")) + "/" + wanted("pier_rare")));
            }
        }
        if (!profile.did(RIM) && rimWaters().contains(water)) {
            int done = count(player, "rim_done");
            if (done >= rimWaters().size()) {
                finish(player, RIM, LakeRole.PIER_WARDEN,
                        Feed.t(player, "§6The Rim", "§6Der Rand"),
                        Feed.t(player, "Westcliff, Eastridge, the Tower Pools. The whole rim. At Fishing " + isle.gates().levelOf("south_deep")
                                        + " the gate to Bell Rock opens; the Deep is under it.",
                                "Westcliff, Eastridge, die Turmbecken. Der ganze Rand. Ab Fishing " + isle.gates().levelOf("south_deep")
                                        + " öffnet das Tor zum Glockenfels; darunter liegt die Tiefe."));
            } else {
                tally(player, Feed.t(player, "§6The Rim", "§6Der Rand"),
                        Feed.t(player, "§fCrag waters §e" + done + "/" + rimWaters().size(), "§fFelsgewässer §e" + done + "/" + rimWaters().size()));
            }
        }
        if (!profile.did(DEEP) && deepWaters().contains(water)) {
            bump(profile, "deep_fish");
            if (fought) {
                bump(profile, "deep_fights");
            }
            changed = true;
            if (profile.count("deep_fish") >= wanted("deep_fish") && profile.count("deep_fights") >= wanted("deep_fights")) {
                finish(player, DEEP, LakeRole.PIER_WARDEN,
                        Feed.t(player, "§6The Deep", "§6Die Tiefe"),
                        Feed.t(player, "You held the deep ones. The Smoker wants a Trophy Fish for his wall; bring him your best.",
                                "Du hast die Tiefen gehalten. Der Räucherer will einen Trophäenfisch für seine Wand; bring ihm deinen besten."));
            } else {
                tally(player, Feed.t(player, "§6The Deep", "§6Die Tiefe"),
                        Feed.t(player, "§fFish §e" + Math.min(profile.count("deep_fish"), wanted("deep_fish")) + "/" + wanted("deep_fish")
                                        + " §8· §cfights §e" + Math.min(profile.count("deep_fights"), wanted("deep_fights")) + "/" + wanted("deep_fights"),
                                "§fFische §e" + Math.min(profile.count("deep_fish"), wanted("deep_fish")) + "/" + wanted("deep_fish")
                                        + " §8· §cKämpfe §e" + Math.min(profile.count("deep_fights"), wanted("deep_fights")) + "/" + wanted("deep_fights")));
            }
        }
        if (!profile.did(EYE) && eyeWater().equals(water) && species.rarity() == Species.Rarity.LEGENDARY) {
            finish(player, EYE, LakeRole.HARBOURMASTER,
                    Feed.t(player, "§6The Sky Eye", "§6Das Himmelsauge"),
                    Feed.t(player, "A legend out of the Eye itself. Now show me a fish from every water on this isle, and it's yours.",
                            "Eine Legende aus dem Auge selbst. Jetzt zeig mir einen Fisch aus jedem Gewässer der Insel, dann gehört sie dir."));
        }
        if (changed) {
            isle.profiles().markDirty();
        }
    }

    /** A gate swung open (FishGates): the strand's arrow moves on by itself; nothing else to do here. */
    void gateOpened(Player player, String water) {
        isle.profiles().markDirty();
    }

    private static void bump(AnglerProfiles.Profile profile, String key) {
        profile.counts.merge(key, 1, Integer::sum);
    }

    private void tally(Player player, String title, String row) {
        Feed.tally(player, "fish_strand", BarChrome.Icon.QUEST, NamedTextColor.GOLD, Feed.TICKS, title, row);
    }

    private void finish(Player player, String step, LakeRole speaker, String title, String line) {
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        if (!profile.steps.add(step)) {
            return;
        }
        isle.profiles().markDirty();
        ConfigurationSection pay = cfg(step.replace('_', '-'));
        long coins = Math.max(0L, pay.getLong("coins", 0L));
        int xp = Math.max(0, pay.getInt("xp", 0));
        FishingSkills.coins(player, coins);
        FishingSkills.bonus(player, xp);
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.6f, 1.2f);
        Feed.note(player, BarChrome.Icon.QUEST_READY, NamedTextColor.GOLD, Feed.LONG_TICKS, title,
                coins > 0 || xp > 0 ? "§6+" + LakeText.coins(coins) + Feed.t(player, " coins", " Münzen") + " §8· §a+" + xp + " Fishing EXP" : null);
        if (speaker != null && line != null) {
            isle.cast().say(player, speaker, line);
        }
    }

    // ------------------------------------------------------------------ the Smoker's deliveries

    /** The delivery waits for this player: their level reached, the step before it done, not handed in yet. */
    public boolean pending(Player player, String step) {
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        if (profile.did(step)) {
            return false;
        }
        if (COD.equals(step)) {
            return profile.did(REEDS) && FishingSkills.level(player) >= wanted("cod_level");
        }
        if (TROPHY.equals(step)) {
            return profile.did(DEEP) && FishingSkills.level(player) >= wanted("trophy_level");
        }
        return false;
    }

    int codCarried(Player player) {
        return countById(player.getInventory(), codId());
    }

    int trophiesCarried(Player player) {
        int n = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack != null && isle.trophies().speciesOf(stack) != null) {
                n += stack.getAmount();
            }
        }
        return n;
    }

    /**
     * A click on the Smoker or Maren. True when it was handled here (handed in, or the NPC asked for it); false: their
     * desk opens as always.
     */
    boolean onClick(Player player, LakeRole role) {
        if (role == LakeRole.HARBOURMASTER) {
            return maren(player);
        }
        if (role != LakeRole.SMOKER) {
            return false;
        }
        String step = pending(player, COD) ? COD : pending(player, TROPHY) ? TROPHY : null;
        if (step == null) {
            return false;
        }
        boolean ready = COD.equals(step) ? codCarried(player) >= wanted("cod") : trophiesCarried(player) > 0;
        if (ready) {
            handIn(player, step);
            return true;
        }
        if (!askNow(player, step)) {
            return false;
        }
        if (COD.equals(step)) {
            isle.cast().say(player, LakeRole.SMOKER, Feed.t(player,
                    "My racks want " + wanted("cod") + " Compressed Cod. You've got " + codCarried(player)
                            + ". Press your cod in the Recipe Book and come back.",
                    "Meine Gestelle wollen " + wanted("cod") + " Compressed Cod. Du hast " + codCarried(player)
                            + ". Press deinen Kabeljau im Rezeptbuch und komm wieder."));
        } else {
            isle.cast().say(player, LakeRole.SMOKER, Feed.t(player,
                    "One Trophy Fish for my wall, that's all. A heavy one, or any rare: they come off the hook as trophies.",
                    "Ein Trophäenfisch für meine Wand, mehr nicht. Ein schwerer oder ein seltener: die kommen als Trophäe vom Haken."));
        }
        return true;
    }

    private boolean askNow(Player player, String step) {
        String key = player.getUniqueId() + ":" + step;
        long now = System.currentTimeMillis();
        Long last = asked.get(key);
        if (last != null && now - last < ASK_AGAIN_MS) {
            return false;
        }
        asked.put(key, now);
        return true;
    }

    private void handIn(Player player, String step) {
        PlayerInventory inventory = player.getInventory();
        if (COD.equals(step)) {
            takeById(inventory, codId(), wanted("cod"));
        } else {
            ItemStack[] contents = inventory.getStorageContents();
            boolean took = false;
            for (int slot = 0; slot < contents.length && !took; slot++) {
                ItemStack stack = contents[slot];
                if (stack != null && isle.trophies().speciesOf(stack) != null) {
                    stack.setAmount(stack.getAmount() - 1);
                    contents[slot] = stack.getAmount() <= 0 ? null : stack;
                    took = true;
                }
            }
            if (!took) {
                return;
            }
            inventory.setStorageContents(contents);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.PLAYERS, 0.9f, 1.0f);
        finish(player, step, LakeRole.SMOKER,
                COD.equals(step) ? Feed.t(player, "§6The Smoke House is fed", "§6Die Räucherei ist satt")
                        : Feed.t(player, "§6On the Smoker's wall", "§6An der Wand des Räucherers"),
                COD.equals(step) ? Feed.t(player, "That's proper cod. The racks will smoke all night. The Long Pier's gate is up the harbour; Fishing "
                                + isle.gates().levelOf("mirror_reach") + " and it opens for you.",
                        "Das ist ordentlicher Kabeljau. Die Gestelle räuchern die ganze Nacht. Das Tor zum Langen Steg ist oben am Hafen; ab Fishing "
                                + isle.gates().levelOf("mirror_reach") + " geht es für dich auf.")
                        : Feed.t(player, "That one goes up over the door. Out at the Eye they bite like nothing else; Fishing "
                                + isle.gates().levelOf(eyeWater()) + ", and mind the fall.",
                        "Der kommt über die Tür. Draußen am Auge beißen sie wie nirgends sonst; Fishing "
                                + isle.gates().levelOf(eyeWater()) + ", und pass auf den Fall auf."));
    }

    /** Maren closes the strand: a legend from the Eye and a fish from every water. */
    private boolean maren(Player player) {
        AnglerProfiles.Profile profile = isle.profiles().of(player);
        if (!profile.did(EYE) || profile.did(DONE)) {
            return false;
        }
        String missing = nextWater(player);
        if (missing == null) {
            finish(player, DONE, LakeRole.HARBOURMASTER,
                    Feed.t(player, "§6Skywater is yours", "§6Skywater gehört dir"),
                    Feed.t(player, "Every water, and a legend from the Eye. There's no angler on this isle I'd sooner hand the harbour to. "
                                    + "The grotto under the fall stays shut for now. Not for long.",
                            "Jedes Gewässer und eine Legende aus dem Auge. Keinem Angler hier würde ich den Hafen lieber geben. "
                                    + "Die Grotte unter dem Fall bleibt vorerst zu. Nicht mehr lange."));
            return true;
        }
        if (!askNow(player, DONE)) {
            return false;
        }
        Waters.Water water = isle.waters().byId(missing);
        String name = water == null ? missing : water.name();
        isle.cast().say(player, LakeRole.HARBOURMASTER, Feed.t(player,
                "A fish from every water, that was the deal. " + name + " is still missing from your card.",
                "Ein Fisch aus jedem Gewässer, so war es abgemacht. " + name + " fehlt noch auf deiner Karte."));
        return true;
    }

    void forget(UUID id) {
        String prefix = id.toString();
        asked.keySet().removeIf(key -> key.startsWith(prefix));
    }

    // ------------------------------------------------------------------ items

    private static String codId() {
        try {
            return CompressedResource.COD.compressedId();
        } catch (LinkageError ex) {
            return "compressed_cod";
        }
    }

    private static String itemId(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        try {
            return stack.getItemMeta().getPersistentDataContainer().get(ItemKeys.item(), PersistentDataType.STRING);
        } catch (LinkageError ex) {
            return null;
        }
    }

    private static int countById(PlayerInventory inventory, String id) {
        int total = 0;
        for (ItemStack stack : inventory.getStorageContents()) {
            if (id != null && id.equals(itemId(stack))) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private static void takeById(PlayerInventory inventory, String id, int amount) {
        int left = amount;
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length && left > 0; slot++) {
            ItemStack stack = contents[slot];
            if (stack == null || !id.equals(itemId(stack))) {
                continue;
            }
            int take = Math.min(left, stack.getAmount());
            left -= take;
            stack.setAmount(stack.getAmount() - take);
            contents[slot] = stack.getAmount() <= 0 ? null : stack;
        }
        inventory.setStorageContents(contents);
    }
}
