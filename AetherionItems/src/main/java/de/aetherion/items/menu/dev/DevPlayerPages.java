package de.aetherion.items.menu.dev;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.QuestProgressAccess;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.menu.dev.DevMenu.Page;
import de.aetherion.items.progress.ProgressionService;
import de.aetherion.items.skill.AetherSkill;
import de.aetherion.items.skill.SkillProgression;
import de.aetherion.items.skill.SkillService;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * DEV › Player: skills (every skill, any level, and the skill trees once they are loaded), quests, unlocks and pets,
 * plus the self resets the Danger page lists. Everything here acts on the staff member who clicks.
 */
final class DevPlayerPages {

    /** Where the level jumps land: the skill trees' tiers (10, 25, 50, 100) and both ends. */
    static final int[] MILESTONES = {1, 10, 25, 50, 100, SkillProgression.MAX_LEVEL};

    /** Columns of the six skills on the Skills page; column 8 holds "every skill". */
    /** One column per skill, on both pages of the book; the row under them acts on all six. */
    private static final int[] SKILL_COLUMNS = DevLook.COLUMNS;
    private static final int ALL_ROW = 36;

    private final DevMenu menu;

    DevPlayerPages(DevMenu menu) {
        this.menu = menu;
    }

    // ------------------------------------------------------------------ skills

    void drawSkills(Inventory inventory, DevLook.Sheet sheet, Player player) {
        SkillService skills = skills();
        if (skills == null) {
            inventory.setItem(22, DevItems.button(Material.GRAY_DYE, "§7Skills are not loaded here", "noop"));
            return;
        }
        DevSkillTreeTools trees = DevSkillTreeTools.get();
        AetherSkill.Category[] leveled = AetherSkill.Category.LEVELED;
        for (int i = 0; i < leveled.length && i < SKILL_COLUMNS.length; i++) {
            AetherSkill.Category skill = leveled[i];
            int col = SKILL_COLUMNS[i];
            int level = skills.skillLevel(player, skill);
            int xp = skills.skillXp(player, skill);
            List<String> lore = new ArrayList<>();
            lore.add("§7Level §f" + level + "§7 of §f" + SkillProgression.MAX_LEVEL);
            lore.add("§7XP into this level §f" + xp + "§7 / §f" + SkillProgression.xpToNext(level));
            if (trees != null) {
                lore.add("§7Tree §f" + safe(() -> trees.summary(player, skill.key())));
            }
            ItemStack head = DevItems.button(skill.icon(), skill.title() + " §8· §fLv " + level, "noop",
                    lore.toArray(String[]::new));
            head.setAmount(Math.max(1, Math.min(64, level)));
            inventory.setItem(col, head);
            inventory.setItem(9 + col, DevItems.button(Material.LIME_DYE, "§a▲ " + skill.plain() + " §8/ §c▼",
                    "skill:step:" + skill.key(),
                    "§eClick §7+1 level   §eShift-click §7+10",
                    "§eRight-click §7-1   §eShift-right §7-10",
                    "§8XP in the level starts at 0."));
            inventory.setItem(18 + col, DevItems.button(Material.CLOCK, "§e" + skill.plain() + " §8· §fjump",
                    "skill:jump:" + skill.key(),
                    "§eClick §7to the next tier: §f10 · 25 · 50 · 100 · 150",
                    "§eRight-click §7back one tier, down to §f1",
                    "§8The tree tiers open at these levels."));
            if (trees != null) {
                inventory.setItem(27 + col, DevItems.button(Material.OAK_SAPLING, "§2" + skill.plain() + " §8· §ftree",
                        "skill:tree:" + skill.key(),
                        "§7" + safe(() -> trees.summary(player, skill.key())),
                        "",
                        "§eClick §7spend the free points",
                        "§eRight-click §7reset the tree (free)",
                        "§eShift-click §7every node at its top rank"));
            }
        }
        inventory.setItem(ALL_ROW + 1, DevItems.button(Material.NETHER_STAR, "§dEvery skill", "noop",
                "§7The buttons on this row act on all six skills."));
        inventory.setItem(ALL_ROW + 2, DevItems.button(Material.EXPERIENCE_BOTTLE, "§aEvery skill to " + SkillProgression.MAX_LEVEL,
                "skills:all-max", "§7Every skill at the top level."));
        inventory.setItem(ALL_ROW + 3, DevItems.button(Material.GLASS_BOTTLE, "§eEvery skill to 1", "skills:all-one",
                "§7Levels back to 1. Trees follow their", "§7points; XP in the level goes to 0."));
        if (trees != null) {
            inventory.setItem(ALL_ROW + 5, DevItems.button(Material.FLOWERING_AZALEA, "§2Every tree full",
                    "skills:trees-max", "§7Every node of every tree at its top rank."));
        } else {
            inventory.setItem(ALL_ROW + 5, DevItems.button(Material.GRAY_DYE, "§7Skill trees: not on this build yet", "noop",
                    "§8Their buttons appear here once the", "§8skill trees are live."));
        }
        sheet.pockets = true;
    }

    private void skillStep(Player player, String key, ClickType click, boolean jump) {
        SkillService skills = skills();
        AetherSkill.Category skill = AetherSkill.Category.byKey(key);
        if (skills == null || skill == null || !skill.leveled()) {
            DevSay.tell(player, "§cUnknown skill " + key + ".");
            return;
        }
        int from = skills.skillLevel(player, skill);
        int to;
        if (jump) {
            to = click.isRightClick() ? previousMilestone(from) : nextMilestone(from);
        } else {
            int step = click.isShiftClick() ? 10 : 1;
            to = from + (click.isRightClick() ? -step : step);
        }
        to = SkillProgression.clampLevel(to);
        if (to == from) {
            DevSay.tell(player, "§7" + skill.plain() + " is already at §f" + from + "§7.");
            return;
        }
        skills.setSkillLevel(player, skill, to);
        DevSay.tell(player, skill.title() + " §7" + from + " §8» §f" + to);
        player.playSound(player.getLocation(), to > from ? Sound.ENTITY_PLAYER_LEVELUP : Sound.BLOCK_NOTE_BLOCK_BASS,
                0.6f, to > from ? 1.3f : 0.8f);
        menu.refresh(player);
    }

    static int nextMilestone(int level) {
        for (int milestone : MILESTONES) {
            if (milestone > level) {
                return milestone;
            }
        }
        return SkillProgression.MAX_LEVEL;
    }

    static int previousMilestone(int level) {
        int previous = 1;
        for (int milestone : MILESTONES) {
            if (milestone >= level) {
                break;
            }
            previous = milestone;
        }
        return previous;
    }

    private void skillTree(Player player, String key, ClickType click) {
        DevSkillTreeTools trees = DevSkillTreeTools.get();
        AetherSkill.Category skill = AetherSkill.Category.byKey(key);
        if (trees == null || skill == null) {
            DevSay.tell(player, "§cSkill trees are not on this build.");
            return;
        }
        try {
            if (click.isShiftClick() && !click.isRightClick()) {
                trees.maxTree(player, skill.key());
                DevSay.tell(player, skill.title() + " §7tree: every node at its top rank.");
            } else if (click.isRightClick()) {
                trees.resetTree(player, skill.key());
                DevSay.tell(player, skill.title() + " §7tree emptied, the points are back.");
            } else {
                int learned = trees.learnAll(player, skill.key());
                DevSay.tell(player, skill.title() + " §7tree: §f" + learned + " §7rank" + (learned == 1 ? "" : "s")
                        + " learned.");
            }
        } catch (RuntimeException error) {
            DevSay.tell(player, "§cThe tree refused: " + error.getClass().getSimpleName());
            return;
        }
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
        menu.refresh(player);
    }

    // ------------------------------------------------------------------ quests

    void drawQuests(Inventory inventory, DevLook.Sheet sheet, Player player, int index) {
        QuestProgressAccess quests = AetherServices.quests();
        List<QuestProgressAccess.JournalQuest> list = quests == null ? List.of() : quests.journalQuests(player);
        int[] slots = DevLook.SHELF;
        int pages = Math.max(1, (list.size() + slots.length - 1) / slots.length);
        index = Math.min(Math.max(0, index), pages - 1);
        int start = index * slots.length;
        int end = Math.min(list.size(), start + slots.length);
        for (int i = start; i < end; i++) {
            QuestProgressAccess.JournalQuest quest = list.get(i);
            List<String> lore = new ArrayList<>();
            lore.add("§8" + quest.id());
            if (quest.step() != null && !quest.step().isBlank()) {
                lore.add("§7Now: §f" + quest.step());
            }
            if (quest.where() != null && !quest.where().isBlank()) {
                lore.add("§7Where: §f" + quest.where());
            }
            if (quest.detail() != null && !quest.detail().isBlank()) {
                lore.addAll(DevSay.wrap("§7" + quest.detail()));
            }
            lore.add("");
            lore.add("§eClick §7complete it   §eRight-click §7reset it");
            inventory.setItem(slots[i - start], DevItems.button(
                    quest.ready() ? Material.WRITTEN_BOOK : quest.tracked() ? Material.WRITABLE_BOOK : Material.BOOK,
                    (quest.ready() ? "§a✔ " : quest.tracked() ? "§e▶ " : "§f") + quest.title(),
                    "quest:" + quest.id(), lore.toArray(String[]::new)));
        }
        if (list.isEmpty()) {
            inventory.setItem(22, DevItems.button(Material.GRAY_DYE,
                    quests == null ? "§7Quests are not on this server" : "§7No active quest", "noop",
                    "§8Every quest you run shows here: complete", "§8or reset it with one click."));
        }
        menu.pager(inventory, Page.QUESTS, index, pages);
        inventory.setItem(DevLook.GIVE_ALL, DevItems.button(Material.MAP, "§dChoose your road", "cmd:aquest strand menu",
                "§7Miss Ledger's road chooser: mine, farm,", "§7forage, fish, or none."));
    }

    private void quest(Player player, String id, ClickType click) {
        String verb = click.isRightClick() ? "reset" : "complete";
        player.closeInventory();
        if (!player.performCommand("aquest " + verb + " " + id)) {
            DevSay.tell(player, "§cQuests are not on this server.");
        }
    }

    // ------------------------------------------------------------------ unlocks

    void drawUnlocks(Inventory inventory, DevLook.Sheet sheet, Player player) {
        DevLook.line(inventory, sheet, 0, "Recipes", DevItems.button(Material.CRAFTING_TABLE, "§aEvery recipe",
                "unlock:recipes-all", "§7Every recipe and resource counts as", "§7found; recipe gates are ignored."));
        DevLook.line(inventory, sheet, 1, "Blueprints", DevItems.button(Material.FILLED_MAP, "§bEvery blueprint",
                "unlock:blueprint-all", "§7Every skill blueprint counts as found."));
        DevLook.line(inventory, sheet, 2, "Camps", DevItems.button(Material.LODESTONE, "§eEvery camp",
                "unlock:spawns-all", "§7Every camp of the spawn menu, without", "§7running its boss quest."));
        DevLook.line(inventory, sheet, 3, "Journal", DevItems.button(Material.BOOK, "§dEvery Journal page",
                "unlock:journal", "§7Workbench, skills, anvil, pets and stash", "§7pages of the Aether Journal."));
        DevLook.line(inventory, sheet, 5, "Everything", DevItems.glow(DevItems.button(Material.NETHER_STAR,
                "§6Unlock everything", "unlock:all", "§7All four at once, plus the Aetherlex", "§7(one of every pet).")));
    }

    private int unlockRecipes(Player player) {
        var unlocks = AetherionItems.getInstance() == null ? null : AetherionItems.getInstance().recipeUnlocks();
        return unlocks == null ? -1 : unlocks.unlockAll(player);
    }

    private int unlockBlueprints(Player player) {
        var unlocks = AetherionItems.getInstance() == null ? null : AetherionItems.getInstance().blueprintUnlocks();
        if (unlocks == null) {
            return -1;
        }
        int unlocked = 0;
        for (de.aetherion.items.blueprint.BlueprintKind kind : de.aetherion.items.blueprint.BlueprintKind.values()) {
            if (unlocks.unlock(player, kind.id())) {
                unlocked++;
            }
        }
        return unlocked;
    }

    private boolean unlockJournal(Player player) {
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin == null || plugin.progress() == null) {
            return false;
        }
        ProgressionService progress = plugin.progress();
        progress.unlock(player, ProgressionService.Flag.WORKBENCH);
        progress.unlock(player, ProgressionService.Flag.SKILLS);
        progress.unlock(player, ProgressionService.Flag.ANVIL);
        progress.unlock(player, ProgressionService.Flag.PETS);
        progress.unlock(player, ProgressionService.Flag.STASH);
        return true;
    }

    private void unlock(Player player, String what) {
        switch (what) {
            case "recipes-all" -> {
                int added = unlockRecipes(player);
                DevSay.tell(player, added < 0 ? "§cRecipe unlocks are not ready."
                        : added == 0 ? "§7Every recipe was open already."
                        : "§aEvery recipe open §8· §f" + added + " §7new. Recipe gates are ignored for you now.");
            }
            case "blueprint-all" -> {
                int added = unlockBlueprints(player);
                DevSay.tell(player, added < 0 ? "§cBlueprint unlocks are not ready."
                        : added == 0 ? "§7Every blueprint was found already."
                        : "§aUnlocked §f" + added + " §7skill blueprint" + (added == 1 ? "" : "s") + ".");
            }
            case "spawns-all" -> {
                int added = DevBridges.unlockAllSpawns(player);
                DevSay.tell(player, added < 0 ? "§cCamps live in AetherionHub, which is not here."
                        : added == 0 ? "§7You had every camp already."
                        : "§aUnlocked §f" + added + " §7camp" + (added == 1 ? "" : "s") + ".");
            }
            case "journal" -> DevSay.tell(player, unlockJournal(player)
                    ? "§aEvery Journal page is open." : "§cProgression is not loaded.");
            case "all" -> {
                int recipes = unlockRecipes(player);
                int blueprints = unlockBlueprints(player);
                int camps = DevBridges.unlockAllSpawns(player);
                unlockJournal(player);
                int pets = DevBridges.unlockAllPets(player);
                DevSay.tell(player, "§aEverything unlocked §8· §f" + Math.max(0, recipes) + " §7recipes, §f"
                        + Math.max(0, blueprints) + " §7blueprints, §f" + Math.max(0, camps) + " §7camps, §f"
                        + Math.max(0, pets) + " §7pets, every Journal page.");
            }
            default -> {
                DevSay.tell(player, "§cUnknown unlock.");
                return;
            }
        }
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.35f);
    }

    // ------------------------------------------------------------------ pets

    /** The Pets shelf, or null for every other page. */
    List<ItemStack> shelf(Page page) {
        if (page != Page.PETS) {
            return null;
        }
        List<ItemStack> items = new ArrayList<>();
        items.add(DevItems.button(Material.BOOK, "§dFill the Aetherlex", "pets:unlock-all",
                "§7One of every pet you do not have yet,", "§7with its first-catch XP §8(+90 each)§7."));
        items.add(DevItems.tag(menu.customItem().createDragonAscensionVial(), "item:dragon_ascension_vial"));
        items.add(sphere("common", Material.SNOWBALL, "§fCommon Sphere"));
        items.add(sphere("rare", Material.ENDER_PEARL, "§9Rare Sphere"));
        items.add(sphere("epic", Material.HEART_OF_THE_SEA, "§5Epic Sphere"));
        items.add(sphere("legendary", Material.GOLD_NUGGET, "§6Legendary Sphere"));
        items.add(sphere("beta", Material.NETHER_STAR, "§dBeta Sphere"));
        for (int tier = 1; tier <= 3; tier++) {
            ItemStack treat = DevBridges.petExpTreat(tier);
            if (treat != null) {
                items.add(DevItems.tag(treat.clone(), "item:pet_exp_treat_" + tier));
            }
        }
        while (items.size() % DevLook.COLUMNS.length != 0) {
            items.add(null);
        }
        for (DevBridges.NamedItem pet : DevBridges.pets()) {
            ItemStack icon = pet.icon().clone();
            var meta = icon.getItemMeta();
            if (meta != null) {
                List<String> lore = meta.hasLore() && meta.getLore() != null ? new ArrayList<>(meta.getLore())
                        : new ArrayList<>();
                lore.add("");
                lore.add("§eClick §7spawn it   §eRight-click §7add it");
                meta.setLore(lore);
                icon.setItemMeta(meta);
            }
            items.add(DevItems.tag(icon, "pet:" + pet.id()));
        }
        return items;
    }

    private static ItemStack sphere(String id, Material fallback, String name) {
        ItemStack sphere = DevBridges.catchSphere(id);
        if (sphere == null) {
            return DevItems.stub(fallback, name, "sphere:" + id, "§cAetherMobs is not here.");
        }
        return DevItems.tag(DevItems.named(sphere.clone(), name), "sphere:" + id);
    }

    // ------------------------------------------------------------------ clicks

    boolean handle(Player player, String action, ClickType click) {
        if (action.startsWith("skill:step:")) {
            skillStep(player, action.substring("skill:step:".length()), click, false);
            return true;
        }
        if (action.startsWith("skill:jump:")) {
            skillStep(player, action.substring("skill:jump:".length()), click, true);
            return true;
        }
        if (action.startsWith("skill:tree:")) {
            skillTree(player, action.substring("skill:tree:".length()), click);
            return true;
        }
        if (action.startsWith("quest:")) {
            quest(player, action.substring("quest:".length()), click);
            return true;
        }
        if (action.startsWith("unlock:")) {
            unlock(player, action.substring("unlock:".length()));
            return true;
        }
        if (action.startsWith("pet:")) {
            String id = action.substring("pet:".length());
            boolean add = click.isRightClick();
            if (!(add ? DevBridges.givePet(player, id) : DevBridges.spawnPet(player, id))) {
                DevSay.tell(player, add ? "§cCould not add that pet." : "§cCould not spawn that pet.");
            }
            return true;
        }
        if (action.startsWith("sphere:")) {
            ItemStack sphere = DevBridges.catchSphere(action.substring("sphere:".length()));
            if (sphere == null) {
                DevSay.tell(player, "§cAetherMobs is not on this server.");
            } else {
                menu.give(player, sphere);
            }
            return true;
        }
        switch (action) {
            case "skills:all-max", "skills:all-one" -> {
                SkillService skills = skills();
                if (skills == null) {
                    DevSay.tell(player, "§cSkills are not loaded.");
                    return true;
                }
                int level = action.endsWith("max") ? SkillProgression.MAX_LEVEL : 1;
                skills.setLevelAll(player, level);
                DevSay.tell(player, "§aEvery skill at level §f" + level + "§a.");
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, level > 1 ? 1.2f : 0.7f);
                menu.refresh(player);
                return true;
            }
            case "skills:trees-max" -> {
                DevSkillTreeTools trees = DevSkillTreeTools.get();
                if (trees == null) {
                    DevSay.tell(player, "§cSkill trees are not on this build.");
                    return true;
                }
                for (AetherSkill.Category skill : AetherSkill.Category.LEVELED) {
                    try {
                        trees.maxTree(player, skill.key());
                    } catch (RuntimeException ignored) {
                        // one tree that refuses must not stop the others
                    }
                }
                DevSay.tell(player, "§aEvery tree full.");
                menu.refresh(player);
                return true;
            }
            case "skills:wipe" -> {
                SkillService skills = skills();
                if (skills == null) {
                    DevSay.tell(player, "§cSkills are not loaded.");
                    return true;
                }
                skills.wipeProgress(player);
                DevSay.tell(player, "§eEvery skill back to level 1, XP and trees gone.");
                player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.7f, 0.8f);
                return true;
            }
            case "pets:unlock-all" -> {
                int added = DevBridges.unlockAllPets(player);
                DevSay.tell(player, added < 0 ? "§cAetherMobs is not on this server."
                        : "§dAetherlex filled §8· §a+" + added + " §7pets, first-catch XP paid.");
                menu.refresh(player);
                return true;
            }
            case "quests:reset-all" -> {
                player.closeInventory();
                if (!player.performCommand("aquest reset all")) {
                    DevSay.tell(player, "§cQuests are not on this server.");
                }
                return true;
            }
            case "quests:tutorial-done" -> {
                tutorialDone(player);
                return true;
            }
            case "tutorial:reset" -> {
                // Morningbell takes newcomers only: the whole character goes, the next Play lands on the first bell
                player.closeInventory();
                AetherionItems plugin = AetherionItems.getInstance();
                if (plugin == null) {
                    DevSay.tell(player, "§cAetherionItems is not loaded.");
                    return true;
                }
                PlayerWipeService.wipe(plugin, player.getUniqueId(), player);
                return true;
            }
            case "island:wipe" -> {
                player.closeInventory();
                // private islands live in AetherionGuilds (the island server); its own admin wipe does the work
                if (Bukkit.getPluginManager().getPlugin("AetherionGuilds") == null
                        || !player.performCommand("island admin wipe")) {
                    DevSay.tell(player, "§cIslands live on the island server (mmo-i): reset it there.");
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Finishes your Morningbell (AetherionTutorial's /morningbell done) and opens the Journal's pages. */
    void tutorialDone(Player player) {
        player.closeInventory();
        unlockJournal(player);
        org.bukkit.plugin.Plugin tutorial = Bukkit.getPluginManager().getPlugin("AetherionTutorial");
        if (tutorial == null || !tutorial.isEnabled()) {
            DevSay.tell(player, "§eJournal pages open. §7Morningbell itself lives on mmo-t: press §fDone §7there.");
            return;
        }
        if (!player.performCommand("morningbell done")) {
            DevSay.tell(player, "§cMorningbell did not answer. Try /morningbell done.");
            return;
        }
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.1f);
    }

    private static SkillService skills() {
        AetherionItems plugin = AetherionItems.getInstance();
        return plugin == null ? null : plugin.getSkills();
    }

    private static String safe(java.util.function.Supplier<String> line) {
        try {
            String text = line.get();
            return text == null ? "" : text;
        } catch (RuntimeException error) {
            return "§c" + error.getClass().getSimpleName();
        }
    }
}
