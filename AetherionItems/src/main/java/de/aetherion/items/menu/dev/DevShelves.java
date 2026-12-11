package de.aetherion.items.menu.dev;

import de.aetherion.core.exile.ExileVials;
import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.dungeon.DungeonGearTier;
import de.aetherion.items.dungeon.DungeonPiece;
import de.aetherion.items.economy.CompressedResource;
import de.aetherion.items.economy.IsleHeartwood;
import de.aetherion.items.economy.QuarryItems;
import de.aetherion.items.economy.Signatures;
import de.aetherion.items.item.AccessoryItems;
import de.aetherion.items.item.CustomItem;
import de.aetherion.items.lore.StoryLore;
import de.aetherion.items.menu.dev.DevMenu.Page;
import de.aetherion.items.shop.AetherBloodVial;
import de.aetherion.items.storage.AetherionStorage;
import de.aetherion.items.storage.SackItems;
import de.aetherion.items.storage.SackType;
import de.aetherion.items.storage.SkillSack;
import de.aetherion.items.world.BorderlandsRiteService;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Every item shelf of the dev menu, one home per item: weapons by where they come from, armour as set grids, skill
 * gear, tools, boosters, charms, resources, keys, blueprints, lore, and the kits. Shelves hold the real items
 * (the same factories the bosses, crafts and shops use), tagged {@code item:<id>}.
 *
 * <p>2026-12-11 (Robb: "nichts doppelt ... Blossom Blade ... eine komplett eigene Kategorie"): no shelf with one
 * thing, no item on two shelves. A set grid's bottom button gives the whole set with its weapon or tool; the weapon
 * or tool on its own lives on its shelf.
 */
final class DevShelves {

    /** Prototype ids that have a real home on a weapon or tool shelf, so Prototypes does not show them twice. */
    static final Set<String> HOMED_PROTOTYPES = Set.of(
            "echo_blade", "parity_gauntlets", "stormcaller_maul", "meteor_mace", "resonance_scythe", "judgment_staff",
            "dash_dagger", "cyclone_rod", "cascade_shortbow", "cataclysm_rod", "world_splitter", "vesper_bell",
            "deepsong_conch", "portal_gun", "grappling_hook", "skyreaver_spools");

    /** A named batch of real items, built from the same factories the shelves use. */
    record Kit(String id, Material icon, String name, String blurb, Supplier<List<ItemStack>> items) {
    }

    /** One column of a set grid: four armour pieces (top to bottom) and what the set button adds. */
    record SetColumn(String label, String setId, Material icon, ItemStack[] armour, List<ItemStack> extras) {
    }

    private final CustomItem ci;
    private final AetherionStorage storage;

    DevShelves(CustomItem customItem, AetherionStorage storage) {
        this.ci = customItem;
        this.storage = storage;
    }

    // ------------------------------------------------------------------ shelves

    /** A list page's entries in order; {@code null} entries keep a slot free so rows line up. */
    List<ItemStack> shelf(Page page) {
        List<ItemStack> out = new ArrayList<>();
        switch (page) {
            case WEAPONS_STARTER -> add(out,
                    ci.createSimpleSword(), ci.createSplinterGlaive(), ci.createAshenCleaver(), ci.createBoneKnife(),
                    ci.createVenomDagger(), ci.createRottenCleaver(), ci.createWebweaveFang(),
                    ci.createWoodenRod(), ci.createCopperRod(), ci.createFrostShard(), ci.createMenderStaff(),
                    ci.createEmberRod(), ci.createObsidianMaul());
            case WEAPONS_BOWS -> {
                add(out, ci.createSimpleLongbow(), ci.createIronLongbow(), ci.createSimpleShortbow(),
                        ci.createReinforcedShortbow(), ci.createHunterCrossbow());
                // the one firearm (gun/GunService), on its own row
                pad(out);
                add(out, ci.createLullbreaker());
            }
            case WEAPONS_SWORDS -> {
                add(out, ci.progression().createCopperSword(), ci.progression().createCompressedGoldSword(),
                        ci.progression().createCompactedMidasDagger(), ci.progression().createCompactedDiamondSword(),
                        ci.progression().createCompactedEmeraldScythe());
                pad(out);
                add(out, ci.createCombatSword(), ci.createCombatSword2(), ci.createCombatSword3(),
                        ci.createCombatSword4(), ci.createCombatSword5());
            }
            case WEAPONS_BORDERLANDS -> {
                // Rite bosses at the Borderlands altar, then the Colosseum, then Sakuragi's blade.
                add(out, ci.createBridgedAxe(), ci.createDashDagger(), ci.createInsolventLedger(),
                        ci.createParityGauntlets(), ci.createStaffOfTechnicalDifficulties(),
                        ci.createSkuldugeryShortbow(), ci.createCascadeShortbow());
                add(out, ci.createWarpedBlade(), ci.createHollowLongbow(), ci.createSquidsBoot(),
                        ci.createDeepsongConch(), ci.createGravwellCleaver(), ci.createJudgmentStaff(),
                        ci.createAshenKatana());
            }
            case WEAPONS_EXILE -> {
                add(out, ci.createMeteorMace(), ci.createStormcallerMaul(), ci.createThermalCore(),
                        ci.createSeraphineNeedle(), ci.createVesperBell(), ci.createSpectacleStar());
                pad(out);
                add(out, ci.createHeliosSolstice(), ci.createCataclysmRod(), ci.createCycloneRod(),
                        ci.createWorldbite(), ci.createWorldSplitter(), ci.createEchoBlade(),
                        ci.createPickaxeCoreOfTheBurrower());
                add(out, ci.createAetherblade(), ci.createAetherionVoidStick());
            }
            case WEAPONS_DUNGEON -> add(out,
                    ci.createVoidVacuumCharm(), ci.createDungeonCore(), ci.createDungeonCore2(), ci.createDungeonCore3(),
                    ci.createDungeonWeaponRelic(DungeonGearTier.T2), ci.createDungeonWeaponRelic(DungeonGearTier.T3),
                    ci.createWeaponSchematic(), ci.createDungeonWeaponSchematic(1));
            case WEAPONS_TRAVERSAL -> add(out, ci.createGrapplingHook(), ci.createPortalGun(), ci.createSkyreaverSpools());
            case TEST_GEAR -> {
                for (ItemStack flagship : TestGear.flagships()) {
                    out.add(DevItems.tag(flagship.clone(), "testgear:" + TestGear.idOf(flagship)));
                }
                pad(out);
                for (ItemStack gear : TestGear.all()) {
                    String id = TestGear.idOf(gear);
                    if (id != null && !HOMED_PROTOTYPES.contains(id)) {
                        out.add(DevItems.tag(gear.clone(), "testgear:" + id));
                    }
                }
            }
            case CRAFTED -> add(out,
                    ci.progression().createCompressedOakChestplate(), ci.progression().createCompressedCoalRing(),
                    ci.progression().createLapisPendant(), ci.progression().createRedstoneInfusedBoots(),
                    ci.progression().createEmeraldCrown(), ci.progression().createCompactedDiamondChestplate());
            case TOOLS -> tools(out);
            case BOOSTERS -> {
                add(out, ci.createCoalBooster(), ci.createIronBooster(), ci.createGoldBooster(), ci.createDiamondBooster(),
                        ci.createEmeraldBooster(), ci.createRedstoneBooster(), ci.createLapisBooster());
                add(out, ci.createGlowstoneBooster(), ci.createWheatBooster(), ci.createCarrotBooster(),
                        ci.createOakBooster(), ci.createBirchBooster());
                pad(out);
                out.add(DevItems.button(Material.ANVIL, "§dBooster Lab", "page:BOOSTER_LAB",
                        "§7Put a piece of gear in the well and", "§7press boosters onto it, at its rarity.",
                        "§8Shift-click a booster: five at once."));
            }
            case CHARMS -> {
                for (AccessoryItems.Charm charm : AccessoryItems.Charm.values()) {
                    for (int tier = 1; tier <= 3; tier++) {
                        add(out, ci.accessories().charm(charm, tier));
                    }
                }
                add(out, ci.accessories().shinyCharm(), ci.accessories().pressCharm(), ci.accessories().forgeCharm(),
                        ci.accessories().estateCharm());
            }
            case RESOURCES -> resources(out);
            case KEYS -> keys(out);
            case BLUEPRINTS -> {
                add(out, ci.createBlueprintUpgradeStone2(), ci.createBlueprintUpgradeStone3(),
                        ci.createBlueprintUpgradeStone4());
                out.add(null);
                out.add(DevItems.button(Material.ANVIL, "§bOpen the Blueprint Forge", "open:blueprint-forge",
                        "§7The same forge Brann and the Forgehand open."));
                pad(out);
                add(out, ci.createBlueprintVeinSiphon(), ci.createBlueprintCanopyCleaver(), ci.createBlueprintBountyHoe(),
                        ci.createBlueprintWildSight(), ci.createBlueprintTideLatch(), ci.createBlueprintResonanceScythe());
                pad(out);
                add(out, ci.createVeinSiphon(), ci.createCanopyCleaver(), ci.createBountyHoe(), ci.createWildSight(),
                        ci.createTideLatch(), ci.createResonanceScythe(false));
            }
            case LORE -> {
                for (StoryLore lore : StoryLore.values()) {
                    out.add(DevItems.tag(lore.create().clone(), "item:" + lore.itemId()));
                }
            }
            default -> {
                return Collections.emptyList();
            }
        }
        return out;
    }

    private void tools(List<ItemStack> out) {
        add(out, ci.create(), ci.createSimplePickaxe(), ci.createSimpleAxe(), ci.createSimpleHoe(),
                ci.createReinforcedPickaxe());
        pad(out);
        add(out, ci.createMiningPickaxe(), ci.createMiningPickaxe2(), ci.createMiningPickaxe3(), ci.createMiningPickaxe4(),
                ci.createMiningPickaxe5());
        pad(out);
        add(out, ci.progression().createCompressedStonePickaxe(), ci.progression().createCompactedCobbleHammer(),
                ci.progression().createCompactedIronPickaxe(), ci.progression().createCompactedDiamondPickaxe(),
                ci.progression().createVoided455(), ci.progression().createCompactedTimberAxe());
        pad(out);
        for (int tier = 1; tier <= 5; tier++) {
            add(out, ci.farming().hoe(tier));
        }
        pad(out);
        for (int tier = 1; tier <= 5; tier++) {
            add(out, ci.foraging().axe(tier));
        }
        pad(out);
        for (int tier = 1; tier <= 5; tier++) {
            add(out, ci.fishing().rod(tier));
        }
        pad(out);
        for (int tier = 1; tier <= 3; tier++) {
            add(out, ci.catcher().gaff(tier));
        }
        pad(out);
        // what a player carries besides tools
        out.add(DevItems.tag(storage.createStorage(), "item:storage"));
        out.add(DevItems.tag(SackItems.create(SackType.RESOURCE), "item:resource_sack"));
        out.add(DevItems.tag(SackItems.create(SackType.BOOSTER), "item:booster_sack"));
        add(out, ci.createRecipeBook());
        out.add(DevItems.tag(AetherBloodVial.create(), "item:" + AetherBloodVial.ID));
        pad(out);
        for (SkillSack.Skill skill : SkillSack.Skill.values()) {
            for (SkillSack.Tier tier : SkillSack.Tier.values()) {
                out.add(DevItems.tag(SkillSack.create(skill, tier), "item:" + SkillSack.itemId(skill, tier)));
            }
        }
    }

    private void resources(List<ItemStack> out) {
        add(out, QuarryItems.shard(), QuarryItems.core(), QuarryItems.compressor(), QuarryItems.compactor());
        pad(out);
        for (CompressedResource resource : CompressedResource.contentOrdered()) {
            out.add(DevItems.tag(resource.compressed(), "item:" + resource.compressedId()));
            out.add(DevItems.tag(resource.compacted(), "item:" + resource.compactedId()));
            if (resource.hasQuarry()) {
                out.add(DevItems.tag(QuarryItems.quarry(resource), "item:" + resource.quarryItemId()));
            }
        }
        pad(out);
        for (IsleHeartwood heart : IsleHeartwood.contentOrdered()) {
            out.add(DevItems.tag(heart.create(), "item:" + heart.itemId()));
        }
        // Signature finds as recipe samples (no grade or weight, no isle-NPC value).
        for (String signature : new String[]{Signatures.CRYSTAL_FIND, Signatures.PRIZE_CROP, Signatures.FISH_TROPHY}) {
            ItemStack shown = Signatures.display(signature);
            if (shown != null) {
                out.add(DevItems.tag(shown, "item:" + signature));
            }
        }
    }

    /** Keys and vials, one row per road: T1 rite spirits, the Colosseum's, the Exile's vials and echoes, BossEngine's. */
    private void keys(List<ItemStack> out) {
        out.add(DevItems.button(Material.CHEST, "§cEvery Borderlands spirit", "give:spirit-all",
                "§7One spirit for each rite boss at the", "§7Borderlands altar (grey powder)."));
        for (BorderlandsRiteService.SpiritBoss boss : BorderlandsRiteService.T1) {
            out.add(DevItems.tag(DevItems.named(BorderlandsRiteService.createSpirit(boss), "§cSpirit §8· §f" + boss.display()),
                    "give:spirit:" + boss.id()));
        }
        pad(out);
        for (BorderlandsRiteService.SpiritBoss boss : BorderlandsRiteService.T2) {
            out.add(DevItems.tag(DevItems.named(BorderlandsRiteService.createCryptSpirit(boss),
                    "§6Crypt Spirit §8· §f" + boss.display()), "give:crypt-spirit:" + boss.id()));
        }
        pad(out);
        for (ExileVials.Vial vial : ExileVials.ALL) {
            out.add(DevItems.tag(ExileVials.create(vial, 1, false), "give:vial:" + vial.boss()));
        }
        out.add(DevItems.tag(ci.createAetherionSummons(), "item:aetherion_summons"));
        pad(out);
        for (ExileVials.Vial vial : ExileVials.echoBosses()) {
            out.add(DevItems.tag(ExileVials.createEcho(vial, 1, false), "give:echo:" + vial.boss()));
        }
        pad(out);
        for (DevBridges.NamedItem entry : DevBridges.bossItems(false)) {
            out.add(DevItems.tag(entry.icon().clone(), "boss:" + entry.id()));
        }
    }

    // ------------------------------------------------------------------ set grids

    boolean isGrid(Page page) {
        return switch (page) {
            case COMBAT, SETS, MINING, FARMING, FORAGING, FISHING, CATCHER -> true;
            default -> false;
        };
    }

    List<SetColumn> columns(Page page) {
        List<SetColumn> columns = new ArrayList<>();
        switch (page) {
            case COMBAT -> {
                columns.add(column("§fSimple", "simple", Material.LEATHER_CHESTPLATE, ci.createSimpleHelmet(),
                        ci.createSimpleChestplate(), ci.createSimpleLeggings(), ci.createSimpleBoots()));
                columns.add(column("§fCombat I", "combat1", Material.LEATHER_CHESTPLATE, ci.createCombatHelmet(),
                        ci.createCombatChestplate(), ci.createCombatLeggings(), ci.createCombatBoots(), ci.createCombatSword()));
                columns.add(column("§fCombat II", "combat2", Material.IRON_CHESTPLATE, ci.createCombatHelmet2(),
                        ci.createCombatChestplate2(), ci.createCombatLeggings2(), ci.createCombatBoots2(), ci.createCombatSword2()));
                columns.add(column("§6Combat III", "combat3", Material.GOLDEN_CHESTPLATE, ci.createCombatHelmet3(),
                        ci.createCombatChestplate3(), ci.createCombatLeggings3(), ci.createCombatBoots3(), ci.createCombatSword3()));
                columns.add(column("§bCombat IV", "combat4", Material.DIAMOND_CHESTPLATE, ci.createCombatHelmet4(),
                        ci.createCombatChestplate4(), ci.createCombatLeggings4(), ci.createCombatBoots4(), ci.createCombatSword4()));
                columns.add(column("§5Combat V", "combat5", Material.NETHERITE_CHESTPLATE, ci.createCombatHelmet5(),
                        ci.createCombatChestplate5(), ci.createCombatLeggings5(), ci.createCombatBoots5(), ci.createCombatSword5()));
            }
            case SETS -> {
                columns.add(column("§6Hollow Sun", "hollow_sun", Material.NETHERITE_CHESTPLATE, ci.createHollowSunHelmet(),
                        ci.createHollowSunChestplate(), ci.createHollowSunLeggings(), ci.createHollowSunBoots()));
                columns.add(column("§dSeraphine", "seraphine", Material.PINK_DYE, ci.createSeraphineVeil(),
                        ci.createSeraphineBodice(), ci.createSeraphineBellSkirt(), ci.createSeraphinePointeSlippers(),
                        ci.createSeraphineNeedle()));
                columns.add(column("§eDawnbearer", "helios", Material.SUNFLOWER, ci.createHeliosCrown(),
                        ci.createHeliosHeartplate(), ci.createHeliosOrbitGreaves(), ci.createHeliosDawnTreads(),
                        ci.createHeliosSolstice()));
                columns.add(column("§5Worldhide", "worldhide", Material.NETHERITE_HELMET, ci.createWorldhideHelmet(),
                        ci.createWorldhideChestplate(), ci.createWorldhideLeggings(), ci.createWorldhideBoots(),
                        ci.createWorldbite()));
                columns.add(column("§dAetherion", "aetherion", Material.DRAGON_EGG, ci.createAetherionHelmet(),
                        ci.createAetherionChestplate(), ci.createAetherionLeggings(), ci.createAetherionBoots()));
                columns.add(column("§7Dungeon Vestige", "dungeon_vestige", Material.LEATHER_CHESTPLATE,
                        ci.createDungeonVestigeHelmet(), ci.createDungeonVestigeChestplate(),
                        ci.createDungeonVestigeLeggings(), ci.createDungeonVestigeBoots()));
                columns.add(relicColumn("§5Unidentified II", "dungeon_relic_t2", DungeonGearTier.T2));
                columns.add(relicColumn("§6Unidentified III", "dungeon_relic_t3", DungeonGearTier.T3));
                columns.add(column("§2Rotten", "rotten", Material.ROTTEN_FLESH, ci.createRottenHelmet(),
                        ci.createRottenChestplate(), ci.createRottenLeggings(), ci.createRottenBoots()));
                columns.add(column("§fBone", "bone", Material.BONE, ci.createBoneHelmet(), ci.createBoneChestplate(),
                        ci.createBoneLeggings(), ci.createBoneBoots()));
                columns.add(column("§fWebweave", "webweave", Material.COBWEB, ci.createWebweaveHelmet(),
                        ci.createWebweaveChestplate(), ci.createWebweaveLeggings(), ci.createWebweaveBoots()));
                columns.add(column("§5Ironhide", "ironhide", Material.IRON_CHESTPLATE, ci.createIronhideHelmet(),
                        ci.createIronhideChestplate(), ci.createIronhideLeggings(), ci.createIronhideBoots(),
                        ci.createObsidianMaul()));
                columns.add(column("§aHealer", "healer", Material.GLISTERING_MELON_SLICE, ci.createHealerHelmet(),
                        ci.createHealerChestplate(), ci.createHealerLeggings(), ci.createHealerBoots(),
                        ci.createMenderStaff()));
            }
            case MINING -> {
                columns.add(column("§fMining I", "mining1", Material.WOODEN_PICKAXE, ci.createMiningHelmet(),
                        ci.createMiningChestplate(), ci.createMiningLeggings(), ci.createMiningBoots(), ci.createMiningPickaxe()));
                columns.add(column("§fMining II", "mining2", Material.STONE_PICKAXE, ci.createMiningHelmet2(),
                        ci.createMiningChestplate2(), ci.createMiningLeggings2(), ci.createMiningBoots2(), ci.createMiningPickaxe2()));
                columns.add(column("§fMining III", "mining3", Material.IRON_PICKAXE, ci.createMiningHelmet3(),
                        ci.createMiningChestplate3(), ci.createMiningLeggings3(), ci.createMiningBoots3(), ci.createMiningPickaxe3()));
                columns.add(column("§bMining IV", "mining4", Material.DIAMOND_PICKAXE, ci.createMiningHelmet4(),
                        ci.createMiningChestplate4(), ci.createMiningLeggings4(), ci.createMiningBoots4(), ci.createMiningPickaxe4()));
                columns.add(column("§5Mining V", "mining5", Material.NETHERITE_PICKAXE, ci.createMiningHelmet5(),
                        ci.createMiningChestplate5(), ci.createMiningLeggings5(), ci.createMiningBoots5(), ci.createMiningPickaxe5()));
            }
            case FARMING -> {
                String[] names = {"§aFurrow I", "§bBarnstorm II", "§dHaymaker III", "§6Threshlord IV", "§5Verdant V"};
                Material[] icons = {Material.WOODEN_HOE, Material.STONE_HOE, Material.IRON_HOE, Material.DIAMOND_HOE,
                        Material.NETHERITE_HOE};
                for (int tier = 1; tier <= 5; tier++) {
                    columns.add(column(names[tier - 1], "farming" + tier, icons[tier - 1], ci.farming().helmet(tier),
                            ci.farming().chestplate(tier), ci.farming().leggings(tier), ci.farming().boots(tier),
                            ci.farming().hoe(tier)));
                }
            }
            case FORAGING -> {
                String[] names = {"§aKindling I", "§2Windfall II", "§aHeartwood III", "§2Canopy IV", "§5Worldroot V"};
                Material[] icons = {Material.WOODEN_AXE, Material.STONE_AXE, Material.IRON_AXE, Material.DIAMOND_AXE,
                        Material.NETHERITE_AXE};
                for (int tier = 1; tier <= 5; tier++) {
                    columns.add(column(names[tier - 1], "foraging" + tier, icons[tier - 1], ci.foraging().helmet(tier),
                            ci.foraging().chestplate(tier), ci.foraging().leggings(tier), ci.foraging().boots(tier),
                            ci.foraging().axe(tier)));
                }
            }
            case FISHING -> {
                String[] names = {"§bNibble I", "§3Ripple II", "§9Keelhaul III", "§3Abyssal IV", "§5Leviathan V"};
                for (int tier = 1; tier <= 5; tier++) {
                    columns.add(column(names[tier - 1], "fishing" + tier, Material.FISHING_ROD, ci.fishing().helmet(tier),
                            ci.fishing().chestplate(tier), ci.fishing().leggings(tier), ci.fishing().boots(tier),
                            ci.fishing().rod(tier)));
                }
                columns.add(column("§3Tideglass", "diving", Material.TURTLE_HELMET, ci.fishing().divingHelmet(),
                        ci.fishing().divingChestplate(), ci.fishing().divingLeggings(), ci.fishing().divingBoots()));
            }
            case CATCHER -> {
                String[] names = {"§eCatcher I", "§bSnare II", "§6Menagerie III"};
                for (int tier = 1; tier <= 3; tier++) {
                    columns.add(column(names[tier - 1], "catcher" + tier, Material.LEAD, ci.catcher().helmet(tier),
                            ci.catcher().chestplate(tier), ci.catcher().leggings(tier), ci.catcher().boots(tier),
                            ci.catcher().gaff(tier)));
                }
            }
            default -> {
            }
        }
        return columns;
    }

    private SetColumn column(String label, String setId, Material icon, ItemStack helmet, ItemStack chest,
                             ItemStack legs, ItemStack boots, ItemStack... extras) {
        return new SetColumn(label, setId, icon, new ItemStack[]{helmet, chest, legs, boots}, Arrays.asList(extras));
    }

    private SetColumn relicColumn(String label, String setId, DungeonGearTier tier) {
        return column(label, setId, Material.ECHO_SHARD,
                ci.createDungeonRelic(tier, DungeonPiece.HELMET), ci.createDungeonRelic(tier, DungeonPiece.CHESTPLATE),
                ci.createDungeonRelic(tier, DungeonPiece.LEGGINGS), ci.createDungeonRelic(tier, DungeonPiece.BOOTS),
                ci.createDungeonWeaponRelic(tier));
    }

    /** Seven sets a page: one column each, helmet to boots in rows 0..3, the set button in row 4. */
    void drawGrid(DevMenu menu, Inventory inventory, DevLook.Sheet sheet, Page page, int index) {
        List<SetColumn> columns = columns(page);
        final int perPage = DevLook.COLUMNS.length;
        int pages = Math.max(1, (columns.size() + perPage - 1) / perPage);
        index = Math.min(Math.max(0, index), pages - 1);
        int start = index * perPage;
        int end = Math.min(columns.size(), start + perPage);
        // centre a short page: three sets sit in the middle, not squeezed to the left
        int offset = (perPage - (end - start)) / 2;
        for (int i = start; i < end; i++) {
            SetColumn column = columns.get(i);
            int col = DevLook.COLUMNS[offset + i - start];
            for (int row = 0; row < 4; row++) {
                ItemStack piece = column.armour()[row];
                if (piece != null) {
                    inventory.setItem(row * 9 + col, piece(piece));
                }
            }
            inventory.setItem(36 + col, setButton(column));
        }
        sheet.pockets = true;
        menu.pager(inventory, page, index, pages);
        if (end - start > 1) {
            inventory.setItem(DevLook.GIVE_ALL, DevItems.button(Material.HOPPER, "§aGive the whole page", "give-page",
                    "§7Every piece shown here, in one click.", "§8Set weapons and tools come with their set button."));
        }
    }

    private ItemStack setButton(SetColumn column) {
        List<String> lore = new ArrayList<>();
        lore.add("§7The whole set: four pieces"
                + (column.extras().isEmpty() ? "." : ", and"));
        for (ItemStack extra : column.extras()) {
            lore.add("§f  " + DevIndex.plainName(extra));
        }
        lore.add("");
        lore.add("§eClick §7to receive it.");
        return DevItems.button(column.icon(), column.label() + " §8· §7full set", "set:" + column.setId(),
                lore.toArray(String[]::new));
    }

    /** Gives a set and its weapon or tool. False when no grid knows {@code setId}. */
    boolean giveSet(DevMenu menu, Player player, String setId) {
        for (Page page : new Page[]{Page.COMBAT, Page.SETS, Page.MINING, Page.FARMING, Page.FORAGING, Page.FISHING,
                Page.CATCHER}) {
            for (SetColumn column : columns(page)) {
                if (!column.setId().equals(setId)) {
                    continue;
                }
                List<ItemStack> items = new ArrayList<>(Arrays.asList(column.armour()));
                items.addAll(column.extras());
                menu.giveAll(player, items, column.label());
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ kits

    List<Kit> kits() {
        List<Kit> list = new ArrayList<>();
        list.add(new Kit("combat-starter", Material.DIAMOND_SWORD, "§bCombat Lab",
                "Combat V and its sword, two mainland blades, a bow.",
                () -> List.of(ci.createCombatHelmet5(), ci.createCombatChestplate5(), ci.createCombatLeggings5(),
                        ci.createCombatBoots5(), ci.createCombatSword5(), ci.createWarpedBlade(), ci.createBridgedAxe(),
                        ci.createSkuldugeryShortbow())));
        list.add(new Kit("mainland", Material.WITHER_SKELETON_SKULL, "§cMainland Boss Drops",
                "Every drop of the mmo-r bosses.", () -> given(shelf(Page.WEAPONS_BORDERLANDS))));
        list.add(new Kit("exile", Material.NETHER_STAR, "§6Exile Boss Drops",
                "Every drop of the Exile's bosses and Aetherion.", () -> given(shelf(Page.WEAPONS_EXILE))));
        list.add(new Kit("endgame", Material.SUNFLOWER, "§eEndgame Showcase",
                "Dawnbearer and Solstice, Worldhide and Worldbite, Terminus.",
                () -> {
                    List<ItemStack> items = new ArrayList<>(List.of(ci.createHeliosCrown(), ci.createHeliosHeartplate(),
                            ci.createHeliosOrbitGreaves(), ci.createHeliosDawnTreads(), ci.createHeliosSolstice(),
                            ci.createWorldhideHelmet(), ci.createWorldhideChestplate(), ci.createWorldhideLeggings(),
                            ci.createWorldhideBoots(), ci.createWorldbite()));
                    items.addAll(TestGear.flagships());
                    return items;
                }));
        list.add(new Kit("prototypes", Material.NETHERITE_CHESTPLATE, "§dPrototype Rack",
                "Terminus and every test-arena prototype.", () -> given(shelf(Page.TEST_GEAR))));
        list.add(new Kit("gatherer", Material.NETHERITE_PICKAXE, "§aGatherer T5",
                "The best tool of every skill: pick, hoe, axe, rod, gaff.",
                () -> List.of(ci.createMiningPickaxe5(), ci.farming().hoe(5), ci.foraging().axe(5), ci.fishing().rod(5),
                        ci.catcher().gaff(3))));
        list.add(new Kit("blueprint-tools", Material.FILLED_MAP, "§bBlueprint Tools",
                "All six finished blueprint tools.",
                () -> List.of(ci.createVeinSiphon(), ci.createCanopyCleaver(), ci.createBountyHoe(), ci.createWildSight(),
                        ci.createTideLatch(), ci.createResonanceScythe(false))));
        list.add(new Kit("dungeon", Material.HEART_OF_THE_SEA, "§3Dungeon Relic Run",
                "Relic II and III sets with weapons, cores I to III.",
                () -> {
                    List<ItemStack> items = new ArrayList<>();
                    for (DungeonGearTier tier : new DungeonGearTier[]{DungeonGearTier.T2, DungeonGearTier.T3}) {
                        for (DungeonPiece piece : new DungeonPiece[]{DungeonPiece.HELMET, DungeonPiece.CHESTPLATE,
                                DungeonPiece.LEGGINGS, DungeonPiece.BOOTS}) {
                            items.add(ci.createDungeonRelic(tier, piece));
                        }
                        items.add(ci.createDungeonWeaponRelic(tier));
                    }
                    items.add(ci.createDungeonCore());
                    items.add(ci.createDungeonCore2());
                    items.add(ci.createDungeonCore3());
                    return items;
                }));
        list.add(new Kit("boosters", Material.EMERALD, "§2Booster Crate", "One of every booster.",
                () -> given(shelf(Page.BOOSTERS))));
        list.add(new Kit("charms", Material.MAGMA_CREAM, "§dCharm Case", "Every charm in every tier.",
                () -> given(shelf(Page.CHARMS))));
        list.add(new Kit("keys", Material.POTION, "§5Every Key",
                "Every spirit, Exile vial and the Summons.",
                () -> {
                    List<ItemStack> items = new ArrayList<>();
                    BorderlandsRiteService.T1.forEach(boss -> items.add(BorderlandsRiteService.createSpirit(boss)));
                    BorderlandsRiteService.T2.forEach(boss -> items.add(BorderlandsRiteService.createCryptSpirit(boss)));
                    ExileVials.ALL.forEach(vial -> items.add(ExileVials.create(vial, 1, false)));
                    items.add(ci.createAetherionSummons());
                    return items;
                }));
        list.add(new Kit("qol", Material.ENDER_CHEST, "§eStorage and Sacks",
                "Storage, recipe book, both sacks, blood vial, dragon vial.",
                () -> List.of(storage.createStorage(), ci.createRecipeBook(), SackItems.create(SackType.RESOURCE),
                        SackItems.create(SackType.BOOSTER), AetherBloodVial.create(), ci.createDragonAscensionVial())));
        return list;
    }

    /** The real items of a shelf: what gives, with the DEV tag off. */
    private static List<ItemStack> given(List<ItemStack> shelf) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack shown : shelf) {
            String action = DevItems.actionOf(shown);
            if (shown != null && action != null && (action.startsWith("item:") || action.startsWith("testgear:"))) {
                out.add(DevMenu.clean(shown));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ ids

    /** Item id to a fresh stack: backs pins whose icon is not cached yet after a restart. */
    ItemStack resolveItem(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        switch (id) {
            case "storage" -> {
                return storage.createStorage();
            }
            case "resource_sack" -> {
                return SackItems.create(SackType.RESOURCE);
            }
            case "booster_sack" -> {
                return SackItems.create(SackType.BOOSTER);
            }
            case "beginner_pickaxe" -> {
                return ci.create();
            }
            default -> {
            }
        }
        if (AetherBloodVial.ID.equals(id)) {
            return AetherBloodVial.create();
        }
        ItemStack found = SkillSack.fromId(id);
        if (found == null) {
            found = StoryLore.create(id);
        }
        if (found == null) {
            found = ci.createById(id);
        }
        if (found == null) {
            found = CompressedResource.fromId(id);
        }
        if (found == null) {
            found = IsleHeartwood.fromItemId(id);
        }
        if (found == null) {
            found = Signatures.display(id);
        }
        return found != null ? found : QuarryItems.fromId(id);
    }

    // ------------------------------------------------------------------ helpers

    /** Adds real items as {@code item:<their id>}; nulls (a factory that is gone) are skipped. */
    private static void add(List<ItemStack> out, ItemStack... items) {
        for (ItemStack item : items) {
            if (item != null) {
                out.add(DevItems.tag(item.clone(), "item:" + idOf(item)));
            }
        }
    }

    /** Pads the list to the start of the next shelf row (seven a row), so groups start on their own row. */
    private static void pad(List<ItemStack> out) {
        while (!out.isEmpty() && out.size() % DevLook.COLUMNS.length != 0) {
            out.add(null);
        }
    }

    private static ItemStack piece(ItemStack item) {
        return DevItems.tag(item.clone(), "item:" + idOf(item));
    }

    static String idOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return "unknown";
        }
        String id = item.getItemMeta().getPersistentDataContainer().get(ItemKeys.item(), PersistentDataType.STRING);
        return id != null ? id : "unknown";
    }
}
