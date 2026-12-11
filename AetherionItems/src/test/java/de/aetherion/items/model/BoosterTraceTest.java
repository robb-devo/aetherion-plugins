package de.aetherion.items.model;

import de.aetherion.items.core.ItemKeys;
import de.aetherion.items.manager.ItemManager;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/** Trace: one booster into one piece, through the real BoosterApplier, then what the item says and holds. */
class BoosterTraceTest {

    static final class State {
        final Map<NamespacedKey, Object> pdc = new HashMap<>();
        List<String> lore;
        String name;
        State copy() {
            State s = new State();
            s.pdc.putAll(pdc);
            s.lore = lore == null ? null : new ArrayList<>(lore);
            s.name = name;
            return s;
        }
    }

    static PersistentDataContainer pdc(State st) {
        return (PersistentDataContainer) Proxy.newProxyInstance(BoosterTraceTest.class.getClassLoader(),
                new Class<?>[]{PersistentDataContainer.class}, (p, m, a) -> switch (m.getName()) {
                    case "set" -> { st.pdc.put((NamespacedKey) a[0], a[2]); yield null; }
                    case "get" -> st.pdc.get(a[0]);
                    case "getOrDefault" -> st.pdc.getOrDefault(a[0], a[2]);
                    case "has" -> st.pdc.containsKey(a[0]);
                    case "remove" -> { st.pdc.remove(a[0]); yield null; }
                    case "isEmpty" -> st.pdc.isEmpty();
                    case "getKeys" -> st.pdc.keySet();
                    case "hashCode" -> System.identityHashCode(p);
                    case "equals" -> p == a[0];
                    default -> null;
                });
    }

    static ItemMeta meta(State st) {
        ItemMeta made = (ItemMeta) Proxy.newProxyInstance(BoosterTraceTest.class.getClassLoader(),
                new Class<?>[]{ItemMeta.class}, (p, m, a) -> switch (m.getName()) {
                    case "getPersistentDataContainer" -> pdc(st);
                    case "getLore" -> st.lore == null ? null : new ArrayList<>(st.lore);
                    case "setLore" -> { st.lore = a[0] == null ? null : new ArrayList<>((List<String>) a[0]); yield null; }
                    case "hasLore" -> st.lore != null && !st.lore.isEmpty();
                    case "getDisplayName" -> st.name;
                    case "setDisplayName" -> { st.name = (String) a[0]; yield null; }
                    case "hasDisplayName" -> st.name != null;
                    case "clone" -> meta(st.copy());
                    case "hashCode" -> System.identityHashCode(p);
                    case "equals" -> p == a[0];
                    case "toString" -> "meta";
                    default -> zero(m.getReturnType());
                });
        STATES.put(made, st);
        return made;
    }

    static final Map<Object, State> STATES = new java.util.IdentityHashMap<>();

    static Object zero(Class<?> r) {
        if (r == boolean.class) {
            return false;
        }
        if (r == int.class) {
            return 0;
        }
        if (r == float.class) {
            return 0f;
        }
        if (r == double.class) {
            return 0d;
        }
        if (r == long.class) {
            return 0L;
        }
        return null;
    }

    static ItemStack stack(Material material, State[] holder) {
        ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(material);
        when(item.hasItemMeta()).thenReturn(true);
        when(item.getAmount()).thenReturn(1);
        when(item.getItemMeta()).thenAnswer(inv -> meta(holder[0].copy()));
        when(item.setItemMeta(any())).thenAnswer(inv -> {
            holder[0] = STATES.get(inv.getArgument(0)).copy();
            return true;
        });
        return item;
    }

    static ItemStack piece(String id, Material material, double health, double defense, State[] holder) {
        State st = new State();
        st.pdc.put(ItemKeys.item(), id);
        st.pdc.put(ItemKeys.rarity(), "RARE");
        st.pdc.put(ItemKeys.health(), health);
        st.pdc.put(ItemKeys.defense(), defense);
        st.lore = new ArrayList<>(List.of("§7🛡 Defense: §f+" + defense, "§7❤ Health: §f+" + health, "",
                "§8Boosters §f0§8/14", "§8Fits: §7Coal · Iron · Gold · Diamond · Redstone · Lapis"));
        holder[0] = st;
        return stack(material, holder);
    }

    static void loadGerman() throws Exception {
        org.bukkit.plugin.java.JavaPlugin plugin = mock(org.bukkit.plugin.java.JavaPlugin.class);
        when(plugin.getResource(org.mockito.ArgumentMatchers.anyString())).thenAnswer(inv ->
                BoosterTraceTest.class.getClassLoader().getResourceAsStream(inv.getArgument(0)));
        when(plugin.getLogger()).thenReturn(java.util.logging.Logger.getLogger("trace"));
        de.aetherion.items.item.LoreLocale.load(plugin);
        System.out.println("german tables ready=" + de.aetherion.items.item.LoreLocale.ready());
    }

    /** A live piece: German tag, English spine in lore_cache, German lore on display. */
    static ItemStack germanPiece(String id, Material material, double health, double defense, State[] holder) {
        ItemStack item = piece(id, material, health, defense, holder);
        ItemMeta meta = item.getItemMeta();
        de.aetherion.items.item.LoreLocale.setTag(meta, true);
        meta.setLore(de.aetherion.items.item.LoreLocale.present(meta, id, meta.getLore()));
        item.setItemMeta(meta);
        return item;
    }

    @Test
    void lapisIntoGermanCombatHelmet() throws Exception {
        loadGerman();
        ItemManager items = new ItemManager(null);
        for (BoosterType type : new BoosterType[]{BoosterType.GOLD, BoosterType.REDSTONE, BoosterType.LAPIS}) {
            State[] h = new State[1];
            ItemStack helmet = germanPiece("combat_helmet", Material.CHAINMAIL_HELMET, 8.0, 4.0, h);
            System.out.println("before (DE) " + h[0].lore);
            BoosterApplier.Status status = BoosterApplier.apply(items, helmet, type);
            ItemStats after = items.getItemStats(helmet);
            System.out.println("DE combat_helmet + " + type + ": status=" + status
                    + " health=" + after.getHealth() + " count=" + after.boosterCount(type)
                    + "\n   shown=" + h[0].lore
                    + "\n   cache=" + String.valueOf(h[0].pdc.get(ItemKeys.loreCache())).replace('\u001e', '|'));
        }
    }

    /**
     * Every profile x every booster, English and German item: what the menu offers (fits) is what goes in (APPLIED),
     * the stat behind it rises on the item, and the tooltip (shown + cached English) carries the new booster row.
     */
    @Test
    void everyBoosterEveryProfileShownEqualsApplied() throws Exception {
        loadGerman();
        ItemManager items = new ItemManager(null);
        List<String> problems = new ArrayList<>();
        int checked = 0;
        for (boolean german : new boolean[]{false, true}) {
            for (ItemProfile profile : ItemProfile.values()) {
                if (profile == ItemProfile.UNKNOWN) {
                    continue;
                }
                for (BoosterType type : BoosterType.values()) {
                    State[] h = new State[1];
                    ItemStack piece = german
                            ? germanPiece(profile.getItemId(), Material.IRON_HELMET, 8.0, 4.0, h)
                            : piece(profile.getItemId(), Material.IRON_HELMET, 8.0, 4.0, h);
                    boolean fits = BoosterApplier.fits(items, piece, type);
                    ItemStats before = items.getItemStats(piece);
                    BoosterApplier.Status status = BoosterApplier.apply(items, piece, type);
                    ItemStats after = items.getItemStats(piece);
                    checked++;
                    String where = (german ? "DE " : "EN ") + profile.getItemId() + " + " + type;
                    if (fits != (status == BoosterApplier.Status.APPLIED)) {
                        problems.add(where + ": offered=" + fits + " but " + status);
                        continue;
                    }
                    if (!fits) {
                        continue;
                    }
                    if (after.boosterCount(type) != 1) {
                        problems.add(where + ": count " + after.boosterCount(type));
                    }
                    if (type.isSpecial()) {
                        ItemCapability cap = type.getSpecialCapability();
                        if (!(items.getStat(piece, cap) > 0.0) || !profile.hasCapability(cap)) {
                            problems.add(where + ": " + cap + " not on the item or not counted");
                        }
                    } else if (after.getMiningPower() + after.getFortune() + after.getDamage() + after.getDefense()
                            <= before.getMiningPower() + before.getFortune() + before.getDamage() + before.getDefense()) {
                        problems.add(where + ": no core stat rose");
                    }
                    String cache = String.valueOf(h[0].pdc.get(ItemKeys.loreCache())).replaceAll("§.", "");
                    if (!cache.contains("● " + type.displayName() + " x1")) {
                        problems.add(where + ": tooltip has no booster row -> " + cache.replace('\u001e', '|'));
                    }
                    String shown = String.join("|", h[0].lore).replaceAll("§.", "");
                    if (!shown.matches(".*● [^|]+ x1.*")) {
                        problems.add(where + ": shown lore has no booster row -> " + shown);
                    }
                }
            }
        }
        System.out.println("checked " + checked + " profile x booster x language cases, problems " + problems.size());
        problems.stream().limit(40).forEach(System.out::println);
        org.junit.jupiter.api.Assertions.assertTrue(problems.isEmpty(), problems.size() + " mismatches");
    }

    @Test
    void lapisIntoCombatHelmet() {
        ItemManager items = new ItemManager(null);
        for (BoosterType type : BoosterType.values()) {
            State[] h = new State[1];
            ItemStack helmet = piece("combat_helmet", Material.CHAINMAIL_HELMET, 8.0, 4.0, h);
            boolean fits = BoosterApplier.fits(items, helmet, type);
            BoosterApplier.Status status = BoosterApplier.apply(items, helmet, type);
            ItemStats after = items.getItemStats(helmet);
            System.out.println("combat_helmet + " + type + ": fits=" + fits + " status=" + status
                    + " health=" + after.getHealth() + " count=" + after.boosterCount(type)
                    + " lore=" + h[0].lore);
        }
    }
}
