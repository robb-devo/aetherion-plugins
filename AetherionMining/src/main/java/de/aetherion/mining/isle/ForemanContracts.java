package de.aetherion.mining.isle;

import de.aetherion.items.economy.CompressedResource;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Foreman Contracts at the Contract Office — three rotating jobs per miner, paid well above
 * trader value plus Mining XP. Two kinds are hand-ins (raw ore, compressed ore, a specimen);
 * two are <b>shifts</b> that fill while you work: a Deep shift (mine below the Deep Works line on
 * the isle) and a Veins shift (mine in The Veins — the annex pays the island's bills).
 * A finished slot restocks after a short break; the board rerolls free every half hour.
 * Contract Pay (Mining tree) raises the coin payout.
 */
public final class ForemanContracts {

    public enum Form {
        RAW,
        COMPRESSED,
        SPECIMEN,
        DEEP,
        VEINS;

        boolean shift() {
            return this == DEEP || this == VEINS;
        }
    }

    public record Contract(IsleOre ore, Form form, int amount, long coins, int xp, String client) {

        public String want() {
            return switch (form) {
                case RAW -> amount + " " + ore.display();
                case COMPRESSED -> amount + " Compressed " + ore.display();
                case SPECIMEN -> "1 " + ore.crystalName() + " §8(any grade)";
                case DEEP -> "Mine " + amount + " " + ore.display() + " below the Deep Works line";
                case VEINS -> "Mine " + amount + " ore in The Veins";
            };
        }

        Material icon() {
            return switch (form) {
                case SPECIMEN -> ore.showcase();
                case DEEP -> Material.LANTERN;
                case VEINS -> Material.CHAIN;
                default -> ore.resource();
            };
        }

        void write(ConfigurationSection section) {
            section.set("ore", ore.id());
            section.set("form", form.name());
            section.set("amount", amount);
            section.set("coins", coins);
            section.set("xp", xp);
            section.set("client", client);
        }

        static Contract read(ConfigurationSection section) {
            if (section == null) {
                return null;
            }
            IsleOre ore = IsleOre.byId(section.getString("ore"));
            Form form;
            try {
                form = Form.valueOf(section.getString("form", "RAW").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return null;
            }
            if (ore == null || form == Form.VEINS || ore == IsleOre.AMETHYST) {
                return null; // Amethyst Mine leftovers: the slot restocks with a job that can be done
            }
            return new Contract(ore, form, Math.max(1, section.getInt("amount", 1)), Math.max(0L, section.getLong("coins")),
                    Math.max(0, section.getInt("xp")), section.getString("client", "The Foreman"));
        }
    }

    private static final long RESTOCK_MS = 3L * 60_000L;
    private static final long FREE_REROLL_MS = 30L * 60_000L;
    private static final long REROLL_COST = 400L;
    private static final String[] CLIENTS = {
            "The Smelter",
            "Harbour Forge",
            "The Assay Office",
            "The Lamplighters",
            "A hub blacksmith",
            "The Veins Foreman",
            "Cart Crew",
            "The Eldervale Mint",
            "Old Wick's lantern works",
            "A nervous jeweller",
            "The Hearth",
            "Somebody's uncle (paid in advance)"
    };

    private final MineIsle isle;
    /** Each miner's order card under the compass (one bar object per player, claimed as a status card). */
    private final java.util.Map<java.util.UUID, net.kyori.adventure.bossbar.BossBar> cards = new java.util.HashMap<>();
    private org.bukkit.scheduler.BukkitTask cardTask;

    ForemanContracts(MineIsle isle) {
        this.isle = isle;
    }

    // ------------------------------------------------------------------ the order card under the compass

    /*
     * 2026-12-06 (Robb's fourth run: "nachdem man mit otto gesprochen hat ... solange man auf der mining island
     * is, die aufträge mitsamt progress oben rechts beim compass adden"): once Otto's board has been opened (the
     * slots hold orders), a miner on the isle sees them as ONE card under the compass: "Otto: Copper 12/32 ·
     * Iron 0/16 · Coal ✔", its strip the share done. It leaves with the miner; nothing else is told about it.
     */
    void start() {
        cardTask = org.bukkit.Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::paintCards, 40L, 20L);
    }

    void shutdown() {
        if (cardTask != null) {
            cardTask.cancel();
            cardTask = null;
        }
        for (java.util.UUID id : java.util.List.copyOf(cards.keySet())) {
            hideCard(id);
        }
    }

    private void hideCard(java.util.UUID id) {
        net.kyori.adventure.bossbar.BossBar bar = cards.remove(id);
        if (bar != null) {
            de.aetherion.core.api.HudTop.hide(id, bar);
        }
    }

    /*
     * 2026-12-09 (Robb's run: "bei ottos contract anzeige rechts, dachte ich eher, das dann ... oben mission is oder
     * so, und dann 3 zeilen mit je 1 auftrag. damit, falls man einen erledigt, man die anderen weiterhin noch
     * sieht"): one row per slot. A slot whose order is filled says so (and where Otto is), a slot Otto is restocking
     * says when he has the next one, the others count. Until the first order is paid, and whenever one is ready,
     * the card is the mission; otherwise it sits under the mission as a status card.
     */
    private void paintCards() {
        if (!isle.plugin().getConfig().getBoolean("contracts.card-under-compass", true)) {
            return;
        }
        java.util.Set<java.util.UUID> here = new java.util.HashSet<>();
        for (Player player : MineWorld.visitors(isle.plugin())) {
            java.util.List<String> rows = new java.util.ArrayList<>();
            double done = 0.0d;
            int orders = 0;
            int ready = 0;
            for (int slot = 0; slot < MineProfiles.CONTRACT_SLOTS; slot++) {
                Contract contract = contract(player, slot);
                if (contract == null) {
                    long wait = restockSeconds(player, slot);
                    rows.add(wait > 0
                            ? MineLesson.t(player, "§8Next order in ", "§8Nächster Auftrag in ") + clock(wait)
                            : MineLesson.t(player, "§8A new order at Otto's", "§8Neuer Auftrag bei Otto"));
                    continue;
                }
                int have = Math.min(contract.amount(), have(player, slot));
                orders++;
                done += have / (double) Math.max(1, contract.amount());
                String ore = oreName(player, contract.ore());
                String what = switch (contract.form()) {
                    case COMPRESSED -> MineLesson.t(player, "Pressed ", "Gepresst: ") + ore;
                    case SPECIMEN -> contract.ore().crystalName();
                    case DEEP -> ore + MineLesson.t(player, " (deep)", " (tief)");
                    default -> ore;
                };
                if (have >= contract.amount()) {
                    ready++;
                    rows.add("§a" + what + " ✔ §7" + MineLesson.t(player, "hand in: /otto", "abgeben: /otto"));
                } else {
                    rows.add("§f" + what + " §7" + have + "/" + contract.amount());
                }
            }
            if (orders == 0) {
                continue;
            }
            here.add(player.getUniqueId());
            // 2026-12-06 (Theo read no task anywhere after Otto): until the first order is paid the orders ARE the
            // mission, and an order that is ready always says so with the way back to Otto.
            boolean mission = ready > 0 || isle.profiles().of(player).contractsDone == 0;
            org.bukkit.Location goal = null;
            if (ready > 0) {
                // a filled order goes in with /otto from anywhere; the arrow still points to his desk
                goal = isle.cast().whereabouts(MineRole.CLERK);
            } else if (mission && done <= 0.0d) {
                goal = isle.lesson().pit(); // nothing dug yet: the way into the open pit
            }
            String way = "";
            if (goal != null && goal.getWorld() == player.getWorld()
                    && goal.distanceSquared(player.getLocation()) > 12.0d * 12.0d) {
                double dx = goal.getX() - player.getLocation().getX();
                double dz = goal.getZ() - player.getLocation().getZ();
                way = " §8· §e" + MineText.arrow(player, goal) + " §7" + Math.round(Math.sqrt(dx * dx + dz * dz)) + "m";
            }
            // the card holds three rows, one per order (never more, whatever is added above)
            while (rows.size() > MineProfiles.CONTRACT_SLOTS) {
                int drop = rows.size() - 1;
                for (int i = rows.size() - 1; i > 0; i--) {
                    if (!rows.get(i).startsWith("§a")) {
                        drop = i;
                        break;
                    }
                }
                rows.remove(drop);
            }
            if (!mission && !rows.isEmpty()) {
                rows.set(0, "§6Otto §8· " + rows.get(0));
            }
            // " ¦ " parts the rows: the pack HUD draws each on its own line, a plain boss bar reads it as it is
            String text = String.join(" §8¦ ", rows) + way;
            net.kyori.adventure.text.Component name = MineText.legacy(de.aetherion.core.api.BarChrome.legacy(
                    de.aetherion.core.api.BarChrome.Family.QUEST, de.aetherion.core.api.BarChrome.Icon.PICK, text));
            de.aetherion.core.api.HudTop.Tier tier = mission ? de.aetherion.core.api.HudTop.Tier.PROGRESS
                    : de.aetherion.core.api.HudTop.Tier.STATUS;
            float progress = (float) Math.max(0.0d, Math.min(1.0d, done / orders));
            net.kyori.adventure.bossbar.BossBar bar = cards.get(player.getUniqueId());
            if (bar == null) {
                bar = net.kyori.adventure.bossbar.BossBar.bossBar(name, progress,
                        net.kyori.adventure.bossbar.BossBar.Color.YELLOW, net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS);
                cards.put(player.getUniqueId(), bar);
            } else {
                bar.name(name);
                bar.progress(progress);
            }
            de.aetherion.core.api.HudTop.show(player, bar, tier);
        }
        for (java.util.UUID id : java.util.List.copyOf(cards.keySet())) {
            if (!here.contains(id)) {
                hideCard(id);
            }
        }
    }

    /** "3:12" / "45s" for a restock timer. */
    private static String clock(long seconds) {
        if (seconds >= 60L) {
            return (seconds / 60L) + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60L);
        }
        return seconds + "s";
    }

    /** The ore in the player's language, as the order card and the board name it. */
    static String oreName(Player player, IsleOre ore) {
        return switch (ore) {
            case COAL -> MineLesson.t(player, "Coal", "Kohle");
            case COPPER -> MineLesson.t(player, "Copper", "Kupfer");
            case IRON -> MineLesson.t(player, "Iron", "Eisen");
            default -> ore.display();
        };
    }

    /** What an order asks for, as one plain sentence. */
    String task(Player player, Contract contract) {
        String ore = oreName(player, contract.ore());
        int n = contract.amount();
        return switch (contract.form()) {
            case RAW -> MineLesson.t(player, "Bring me " + n + " " + ore, "Bring mir " + n + " " + ore);
            case COMPRESSED -> MineLesson.t(player, "Bring me " + n + " Compressed " + ore + " (128 each)",
                    "Bring mir " + n + " Compressed " + ore + " (je 128)");
            case SPECIMEN -> MineLesson.t(player, "Bring me 1 " + contract.ore().crystalName(), "Bring mir 1 " + contract.ore().crystalName());
            case DEEP -> MineLesson.t(player, "Mine " + n + " " + ore + " from the Deep Works down",
                    "Bau " + n + " " + ore + " ab den Deep Works abwärts ab");
            case VEINS -> contract.want();
        };
    }

    /** Fills empty, restocked slots. Call before showing the board. */
    public void refresh(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (int slot = 0; slot < MineProfiles.CONTRACT_SLOTS; slot++) {
            if (profile.contracts[slot] == null && profile.slotReadyAt[slot] <= now) {
                profile.contracts[slot] = profile.contractsDone < FIRST_ORDERS ? first(slot) : generate(player);
                profile.slotReadyAt[slot] = 0L;
                profile.progress[slot] = 0;
                changed = true;
            }
        }
        if (changed) {
            isle.profiles().markDirty();
        }
    }

    public Contract contract(Player player, int slot) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        return slot < 0 || slot >= MineProfiles.CONTRACT_SLOTS ? null : profile.contracts[slot];
    }

    public long restockSeconds(Player player, int slot) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        return Math.max(0L, (profile.slotReadyAt[slot] - System.currentTimeMillis()) / 1000L);
    }

    public long freeRerollSeconds(Player player) {
        return Math.max(0L, (isle.profiles().of(player).freeRerollAt - System.currentTimeMillis()) / 1000L);
    }

    public int readyCount(Player player) {
        int ready = 0;
        for (int slot = 0; slot < MineProfiles.CONTRACT_SLOTS; slot++) {
            Contract contract = contract(player, slot);
            if (contract != null && have(player, slot) >= contract.amount()) {
                ready++;
            }
        }
        return ready;
    }

    /** Goods carried (hand-ins) or blocks mined so far (shifts). */
    public int have(Player player, int slot) {
        Contract contract = contract(player, slot);
        if (contract == null) {
            return 0;
        }
        if (contract.form().shift()) {
            return isle.profiles().of(player).progress[slot];
        }
        PlayerInventory inventory = player.getInventory();
        return switch (contract.form()) {
            case RAW -> MineItems.countPlain(inventory, contract.ore().resource());
            case COMPRESSED -> {
                String id = compressedId(contract.ore());
                yield id == null ? 0 : MineItems.countById(inventory, id);
            }
            case SPECIMEN -> MineItems.countSpecimens(inventory, isle.crystals(), contract.ore());
            default -> 0;
        };
    }

    public long payout(Player player, Contract contract) {
        // Contract Pay (Mining tree): +15/30/45% coins
        double extra = MineSkills.treeShare(player, "mining_contract_pay");
        return Math.round(contract.coins() * (1.0d + extra));
    }

    /** A block was mined somewhere — shifts count it. */
    void onMined(Player player, IsleOre ore, boolean veins, MineDistricts.Band band) {
        if (ore == null || ore == IsleOre.STONE) {
            return;
        }
        MineProfiles.Profile profile = isle.profiles().of(player);
        for (int slot = 0; slot < MineProfiles.CONTRACT_SLOTS; slot++) {
            Contract contract = profile.contracts[slot];
            if (contract == null || !contract.form().shift() || profile.progress[slot] >= contract.amount()) {
                continue;
            }
            boolean counts = contract.form() == Form.VEINS
                    ? veins
                    : !veins && band.deep() && contract.ore() == ore;
            if (!counts) {
                continue;
            }
            profile.progress[slot]++;
            isle.profiles().markDirty();
            if (profile.progress[slot] >= contract.amount()) {
                MineText.bar(player, MineLesson.t(player, "§6✔ Contract done: §f" + contract.want() + " §7— hand it in with Otto.", "§6✔ Auftrag erledigt: §f" + contract.want() + " §7— gib ihn bei Otto ab."));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.7f, 1.6f);
            } else if (profile.progress[slot] % 25 == 0) {
                MineText.bar(player, MineLesson.t(player, "§7Contract §f", "§7Auftrag §f") + profile.progress[slot] + "§7/§f" + contract.amount() + " §8· " + contract.want());
            }
        }
    }

    public boolean deliver(Player player, int slot) {
        Contract contract = contract(player, slot);
        if (contract == null) {
            return false;
        }
        int have = have(player, slot);
        if (have < contract.amount()) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, SoundCategory.PLAYERS, 0.6f, 0.7f);
            MineText.bar(player, MineLesson.t(player, "§cNot yet §8· §7", "§cNoch nicht §8· §7") + have + "/" + contract.amount() + " §8· " + contract.want());
            return false;
        }
        PlayerInventory inventory = player.getInventory();
        switch (contract.form()) {
            case RAW -> MineItems.takePlain(inventory, contract.ore().resource(), contract.amount());
            case COMPRESSED -> MineItems.takeById(inventory, compressedId(contract.ore()), contract.amount());
            case SPECIMEN -> MineItems.takeSpecimen(inventory, isle.crystals(), contract.ore());
            default -> {
            }
        }
        long coins = payout(player, contract);
        MineSkills.coins(player, coins);
        MineSkills.bonus(player, contract.xp());
        MineProfiles.Profile profile = isle.profiles().of(player);
        profile.contracts[slot] = null;
        profile.progress[slot] = 0;
        profile.slotReadyAt[slot] = System.currentTimeMillis() + RESTOCK_MS;
        profile.contractsDone++;
        isle.profiles().markDirty();
        isle.lesson().onPaid(player);
        isle.forge().addRep(player, contract.form().shift() ? 12L : 8L, "Contract for " + contract.client());
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.PLAYERS, 0.7f, 1.0f);
        player.playSound(player.getLocation(), Sound.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 0.8f, 1.2f);
        String bonus = coins > contract.coins() ? " §8(Contract Pay +" + MineText.coins(coins - contract.coins()) + ")" : "";
        isle.cast().say(player, MineRole.CLERK, "Stamped and filed for " + contract.client() + ". §6+"
                + MineText.coins(coins) + " coins" + bonus + " §8· §a+" + contract.xp() + " Mining EXP");
        return true;
    }

    /** Free every 30 min, otherwise 400 coins. */
    public boolean reroll(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        long now = System.currentTimeMillis();
        boolean free = profile.freeRerollAt <= now;
        if (!free && !MineSkills.takeCoins(player, REROLL_COST)) {
            MineText.bar(player, MineLesson.t(player, "§cA fresh board costs §6" + REROLL_COST + " coins §cuntil the free reroll.", "§cEin neues Brett kostet §6" + REROLL_COST + " Münzen §cbis zum freien Neuwurf."));
            return false;
        }
        if (free) {
            profile.freeRerollAt = now + FREE_REROLL_MS;
        }
        for (int slot = 0; slot < MineProfiles.CONTRACT_SLOTS; slot++) {
            profile.contracts[slot] = profile.contractsDone < FIRST_ORDERS ? first(slot) : generate(player);
            profile.slotReadyAt[slot] = 0L;
            profile.progress[slot] = 0;
        }
        isle.profiles().markDirty();
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.8f, 1.0f);
        MineText.bar(player, free ? "§aFresh contracts pinned up." : "§aFresh contracts pinned up §8(-" + REROLL_COST + " coins)");
        return true;
    }

    /** DEV: clear cooldowns and roll a new board. */
    void resetBoard(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        profile.freeRerollAt = 0L;
        for (int slot = 0; slot < MineProfiles.CONTRACT_SLOTS; slot++) {
            profile.contracts[slot] = null;
            profile.slotReadyAt[slot] = 0L;
            profile.progress[slot] = 0;
        }
        refresh(player);
    }

    /** DEV: complete every shift on the board. */
    void fillShifts(Player player) {
        MineProfiles.Profile profile = isle.profiles().of(player);
        for (int slot = 0; slot < MineProfiles.CONTRACT_SLOTS; slot++) {
            Contract contract = profile.contracts[slot];
            if (contract != null && contract.form().shift()) {
                profile.progress[slot] = contract.amount();
            }
        }
        isle.profiles().markDirty();
    }

    /**
     * Sells specimens at the Assayer's price. {@code everything} false sells Rough ones only: Flawless and better are
     * what Brann's stones and marks and the Mining-20 Assayer ask for, so one careless click never sells those
     * (2026-12-04 code check). Selling those too needs the confirmed shift-click in the menu.
     */
    public long sellSpecimens(Player player, boolean everything) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getStorageContents();
        long total = 0L;
        int sold = 0;
        for (int slot = 0; slot < contents.length; slot++) {
            long value = isle.crystals().valueOf(contents[slot]);
            if (value <= 0L) {
                continue;
            }
            Grade grade = isle.crystals().gradeOf(contents[slot]);
            if (!everything && grade != null && grade.ordinal() > Grade.ROUGH.ordinal()) {
                continue;
            }
            total += value;
            sold += contents[slot].getAmount();
            contents[slot] = null;
        }
        // The Specimen Satchel sells the same way (Robb 2026-12-04).
        java.util.List<ItemStack> satchel = isle.satchel().of(player);
        for (java.util.Iterator<ItemStack> it = satchel.iterator(); it.hasNext(); ) {
            ItemStack stack = it.next();
            long value = isle.crystals().valueOf(stack);
            if (value <= 0L) {
                continue;
            }
            Grade grade = isle.crystals().gradeOf(stack);
            if (!everything && grade != null && grade.ordinal() > Grade.ROUGH.ordinal()) {
                continue;
            }
            total += value;
            sold += stack.getAmount();
            it.remove();
            isle.profiles().markDirty();
        }
        if (sold == 0) {
            MineText.bar(player, everything ? "§7No specimens to sell." : "§7No Rough specimens to sell.");
            return 0L;
        }
        inventory.setStorageContents(contents);
        MineSkills.coins(player, total);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.8f, 1.1f);
        isle.cast().say(player, MineRole.ASSAYER, "Weighed, logged, paid: " + sold + " specimen" + (sold == 1 ? "" : "s")
                + " for §6" + MineText.coins(total) + " coins§f. The cabinet keeps its record either way.");
        return total;
    }

    // ------------------------------------------------------------------ generation

    /** A miner's first orders are three small, plain ones (2026-12-06): one ore each, out of the bag. */
    private static final int FIRST_ORDERS = 3;

    private static Contract first(int slot) {
        return switch (slot % 3) {
            case 0 -> new Contract(IsleOre.COAL, Form.RAW, 32, 160L, 24, "The Smelter");
            case 1 -> new Contract(IsleOre.COPPER, Form.RAW, 32, 160L, 24, "Harbour Forge");
            default -> new Contract(IsleOre.IRON, Form.RAW, 24, 200L, 24, "Harbour Forge");
        };
    }

    Contract generate(Player player) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int level = MineSkills.level(player);
        List<IsleOre> pool = new ArrayList<>(List.of(IsleOre.COAL, IsleOre.COPPER, IsleOre.IRON));
        if (level >= 15) {
            pool.addAll(List.of(IsleOre.REDSTONE, IsleOre.LAPIS));
        }
        if (level >= 25) {
            pool.add(IsleOre.GOLD);
        }
        if (level >= 40) {
            pool.add(IsleOre.DIAMOND);
        }
        if (level >= 60) {
            pool.add(IsleOre.EMERALD);
        }
        IsleOre ore = pool.get(rng.nextInt(pool.size()));
        double scale = 1.0d + Math.min(2.0d, level / 50.0d);
        double roll = rng.nextDouble();
        Form form;
        if (roll < 0.10d && level >= 15) {
            form = Form.SPECIMEN;
        } else if (roll < 0.40d) {
            // no Veins shifts: the Amethyst Mine is gone (Robb 2026-12-04)
            form = Form.DEEP;
        } else if (roll < 0.63d && compressedId(ore) != null) {
            form = Form.COMPRESSED;
        } else {
            form = Form.RAW;
        }
        String client = CLIENTS[rng.nextInt(CLIENTS.length)];
        long unit = Math.max(1L, ore.unitValue());
        return switch (form) {
            case RAW -> {
                int base = ore.rare() ? 8 + rng.nextInt(25) : 64 + rng.nextInt(193);
                int amount = Math.max(ore.rare() ? 8 : 32, (int) Math.round(base * scale / 8.0d) * 8);
                long coins = Math.round(amount * unit * (2.0d + rng.nextDouble() * 0.6d));
                yield new Contract(ore, form, amount, coins, Math.max(12, amount / (ore.rare() ? 1 : 3)), client);
            }
            case COMPRESSED -> {
                int amount = Math.max(1, (int) Math.round((1 + rng.nextInt(3)) * scale));
                long coins = Math.round(amount * unit * 179L * (1.8d + rng.nextDouble() * 0.4d));
                yield new Contract(ore, form, amount, coins, 60 * amount, client);
            }
            case SPECIMEN -> {
                IsleOre crystal = ore.hasCrystal() ? ore : IsleOre.IRON;
                long coins = CrystalFinds.value(crystal, Grade.ROUGH, (crystal.minCarat() + crystal.maxCarat()) / 2.0d) * 2L
                        + 400L + rng.nextInt(301);
                yield new Contract(crystal, form, 1, coins, 180, client);
            }
            case DEEP -> {
                int base = ore.rare() ? 10 + rng.nextInt(20) : 60 + rng.nextInt(90);
                int amount = Math.max(ore.rare() ? 8 : 40, (int) Math.round(base * scale / 5.0d) * 5);
                long coins = Math.round(amount * Math.max(2L, unit) * (2.8d + rng.nextDouble() * 0.6d));
                yield new Contract(ore, form, amount, coins, amount * 2, client);
            }
            case VEINS -> {
                int amount = Math.max(80, (int) Math.round((100 + rng.nextInt(151)) * scale / 10.0d) * 10);
                long coins = Math.round(amount * (6.0d + rng.nextDouble() * 2.0d));
                yield new Contract(ore, form, amount, coins, amount * 2, "The Veins Foreman");
            }
        };
    }

    static String compressedId(IsleOre ore) {
        if (ore == null || ore.compressedKey() == null) {
            return null;
        }
        try {
            return CompressedResource.valueOf(ore.compressedKey().toUpperCase(Locale.ROOT)).compressedId();
        } catch (IllegalArgumentException | LinkageError ignored) {
            return null;
        }
    }
}
