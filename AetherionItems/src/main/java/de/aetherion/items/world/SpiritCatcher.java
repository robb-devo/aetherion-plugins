package de.aetherion.items.world;

import de.aetherion.core.AetherEntities;
import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudCanvas;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.Stash;
import de.aetherion.items.AetherionItems;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Vial farming (Robb 2026-12-09: "dann macht man quasi phiolen farming für einen der t1 bosse"). Until now a spirit
 * vial was luck, one kill in twenty, and nobody saw it coming: forty in a hundred players finished twenty kills
 * without one. Now the Rite Warden ties a spirit catcher to whoever takes his job, and from then on every monster
 * killed in the Borderlands leaves essence in it. Fifteen fill a vial (a Sturdy one counts two, a Brute four, and
 * now and then a restless one counts double); the count shows top right with every kill. Down in the Crypt the same
 * catcher fills with the deeper essence, ten for a Crypt Spirit.
 *
 * <p>A full vial is tuned to a rite boss this player has not beaten yet, in the order the Borderlands teach them:
 * Bridge Troll, McNugget, Skuldugery, Hollow Lurker. With all four in the Codex it is one of the four by chance.
 * The Warden re-tunes a vial for a few coins ({@code RiteTuning} in Quests), so the choice stays the player's.
 *
 * <p>The counts live on the player (persistent data): the catcher's mark, the essence, the Crypt essence, and the
 * Sturdy and Brute kills the road past the altar line counts.
 */
public final class SpiritCatcher implements Listener {

    /** Essence a Borderlands Spirit takes. */
    public static final int VIAL = 15;
    /** Crypt essence a Crypt Spirit takes. */
    public static final int CRYPT_VIAL = 10;
    /** A restless one: this share of kills counts double. */
    static final double RESTLESS = 0.12;
    /** The order the four rites are taught in. */
    public static final List<String> ORDER = List.of("bridge_troll", "mcnugget", "skuldugery", "hollow_lurker");

    private static final TextColor ESSENCE = TextColor.color(0xD86BFF);
    private static final TextColor DEEP = TextColor.color(0xFFB347);

    private static volatile SpiritCatcher instance;

    private final JavaPlugin plugin;
    private final MobZoneService mobZones;
    private final NamespacedKey armed;
    private final NamespacedKey essence;
    private final NamespacedKey cryptEssence;
    private final NamespacedKey hardKills;

    public SpiritCatcher(JavaPlugin plugin, MobZoneService mobZones) {
        this.plugin = plugin;
        this.mobZones = mobZones;
        this.armed = new NamespacedKey(plugin, "rite_catcher");
        this.essence = new NamespacedKey(plugin, "rite_essence");
        this.cryptEssence = new NamespacedKey(plugin, "rite_crypt_essence");
        this.hardKills = new NamespacedKey(plugin, "rite_hard_kills");
        instance = this;
        de.aetherion.items.hud.PlaceChip.source(this::chip);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    // ------------------------------------------------------------------ what Quests asks

    /** The Warden tied the catcher to this player. */
    public static boolean armed(Player player) {
        SpiritCatcher catcher = instance;
        return catcher != null && player != null
                && player.getPersistentDataContainer().has(catcher.armed, PersistentDataType.BYTE);
    }

    /** Ties the catcher (the Warden's job taken). True when it was new. */
    public static boolean arm(Player player) {
        SpiritCatcher catcher = instance;
        if (catcher == null || player == null || armed(player)) {
            return false;
        }
        player.getPersistentDataContainer().set(catcher.armed, PersistentDataType.BYTE, (byte) 1);
        return true;
    }

    /** Essence in the catcher, 0 to {@link #VIAL} - 1. */
    public static int essence(Player player) {
        SpiritCatcher catcher = instance;
        return catcher == null || player == null ? 0 : catcher.read(player, catcher.essence);
    }

    /** Crypt essence in the catcher, 0 to {@link #CRYPT_VIAL} - 1. */
    public static int cryptEssence(Player player) {
        SpiritCatcher catcher = instance;
        return catcher == null || player == null ? 0 : catcher.read(player, catcher.cryptEssence);
    }

    /** Sturdy, Brute and Crypt monsters this player has killed in the Borderlands. */
    public static int hardKills(Player player) {
        SpiritCatcher catcher = instance;
        return catcher == null || player == null ? 0 : catcher.read(player, catcher.hardKills);
    }

    /** The rite boss a new vial is tuned to for this player (see the class comment). */
    public static String nextBoss(Player player) {
        List<String> open = new ArrayList<>();
        for (String id : ORDER) {
            if (!beaten(player, id) && !holds(player, id)) {
                open.add(id);
            }
        }
        if (!open.isEmpty()) {
            return open.get(0);
        }
        return ORDER.get(ThreadLocalRandom.current().nextInt(ORDER.size()));
    }

    /** What a kill of this tier leaves in the catcher on the surface. */
    static int worth(byte tier) {
        if (tier == WildlifeLooks.TIER_BRUTE) {
            return 4;
        }
        return tier == WildlifeLooks.TIER_STURDY ? 2 : 1;
    }

    private static boolean beaten(Player player, String bossId) {
        try {
            AetherionItems items = AetherionItems.getInstance();
            return items != null && items.getCodex() != null && items.getCodex().bossKills(player, bossId) > 0L;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static boolean holds(Player player, String bossId) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && BorderlandsRiteService.isSpirit(item)
                    && bossId.equalsIgnoreCase(BorderlandsRiteService.spiritBossId(item))) {
                return true;
            }
        }
        return false;
    }

    private int read(Player player, NamespacedKey key) {
        Integer value = player.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        return value == null ? 0 : Math.max(0, value);
    }

    // ------------------------------------------------------------------ the kills

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead instanceof Monster)) {
            return;
        }
        Player killer = dead.getKiller();
        if (killer == null || AetherEntities.isBoss(dead) || AetherEntities.isSystemOwned(dead)) {
            return;
        }
        Location at = dead.getLocation();
        if (mobZones == null || !mobZones.containsBorderlands(at)) {
            return;
        }
        byte tier = WildlifeLooks.tierOf(dead);
        PersistentDataContainer data = killer.getPersistentDataContainer();
        if (tier != WildlifeLooks.TIER_NORMAL) {
            data.set(hardKills, PersistentDataType.INTEGER, read(killer, hardKills) + 1);
        }
        if (!armed(killer)) {
            return;
        }
        boolean german = AetherServices.german(killer);
        if (tier == WildlifeLooks.TIER_CRYPT) {
            int cryptGain = withEssenceNode(killer, 1);
            int now = read(killer, cryptEssence) + cryptGain;
            if (now >= CRYPT_VIAL) {
                data.set(cryptEssence, PersistentDataType.INTEGER, now - CRYPT_VIAL);
                ItemStack vial = BorderlandsRiteService.createCryptSpirit(BorderlandsRiteService.T2.get(0));
                hand(killer, vial, at);
                full(killer, german ? "Krypta-Geist" : "Crypt Spirit", BorderlandsRiteService.T2.get(0).display(),
                        german ? "Der Proctor am Colosseum weiß, was man damit tut." : "The Proctor at the Colosseum knows what to do with it.",
                        DEEP, 0.55f);
                pointAtProctor(killer);
                return;
            }
            data.set(cryptEssence, PersistentDataType.INTEGER, now);
            count(killer, "rite_crypt_essence", german ? "Krypta-Essenz " : "Crypt essence ", now, CRYPT_VIAL, cryptGain, DEEP);
            return;
        }
        int gain = worth(tier);
        if (ThreadLocalRandom.current().nextDouble() < RESTLESS) {
            gain *= 2;
        }
        gain = withEssenceNode(killer, gain);
        int now = read(killer, essence) + gain;
        if (now >= VIAL) {
            data.set(essence, PersistentDataType.INTEGER, Math.min(VIAL - 1, now - VIAL));
            BorderlandsRiteService.SpiritBoss boss = BorderlandsRiteService.spiritBoss(nextBoss(killer));
            ItemStack vial = BorderlandsRiteService.createSpirit(boss);
            if (vial == null) {
                return;
            }
            hand(killer, vial, at);
            full(killer, german ? "Borderlands-Geist" : "Borderlands Spirit", boss.display(),
                    german ? "Rechtsklick aufs graue Pulver am Altar." : "Right-click the grey powder at the altar.",
                    ESSENCE, 0.7f);
            return;
        }
        data.set(essence, PersistentDataType.INTEGER, now);
        count(killer, "rite_essence", german ? "Geisteressenz " : "Spirit essence ", now, VIAL, gain, ESSENCE);
    }

    /** Spirit Essence (Combat tree): a kill's essence times the node; the fraction is paid by chance. */
    private static int withEssenceNode(Player killer, int gain) {
        de.aetherion.items.AetherionItems items = de.aetherion.items.AetherionItems.getInstance();
        de.aetherion.items.skill.SkillService skills = items == null ? null : items.getSkills();
        if (skills == null) {
            return gain;
        }
        double raised = gain * skills.essenceFactor(killer);
        int whole = (int) raised;
        if (ThreadLocalRandom.current().nextDouble() < raised - whole) {
            whole++;
        }
        return whole;
    }

    private void hand(Player player, ItemStack vial, Location at) {
        if (vial == null) {
            return;
        }
        try {
            Stash.overflow(player, player.getInventory().addItem(vial).values());
        } catch (LinkageError | RuntimeException older) {
            for (ItemStack rest : player.getInventory().addItem(vial).values()) {
                at.getWorld().dropItemNaturally(at, rest);
            }
        }
    }

    /**
     * The running count, one small line on the chip under the place plate, top right (Robb 2026-12-19: the essence
     * count is not a note, the quest card carries the quest's progress and this line is the extra, like the
     * Lullveins finds). Without the pack-drawn HUD it stays the quiet action-bar line.
     */
    private void count(Player player, String key, String label, int now, int of, int gain, TextColor colour) {
        if (HudCanvas.draws(player)) {
            return;   // the chip line is read by the HUD's own next paint
        }
        ActionBarLane.show(player, Component.text(label + now + "/" + of, colour), 40);
    }

    /** The chip line while a tied catcher is out in the Borderlands: spirit essence, or the Crypt's when it holds some. */
    private String chip(Player player) {
        if (player == null || !armed(player) || mobZones == null || !mobZones.containsBorderlands(player.getLocation())) {
            return "";
        }
        boolean german = AetherServices.german(player);
        int crypt = read(player, cryptEssence);
        if (crypt > 0) {
            return (german ? "KRYPTA " : "CRYPT ") + crypt + "/" + CRYPT_VIAL;
        }
        return (german ? "ESSENZ " : "ESSENCE ") + read(player, essence) + "/" + VIAL;
    }

    /** A vial is full: a note that stays a moment, and the brewing stand's own sound. */
    private void full(Player player, String kind, String boss, String how, TextColor colour, float pitch) {
        Component title = Component.text(kind + " · " + boss, colour);
        if (!HudNotes.show(player, BarChrome.Icon.SIGIL, title, colour,
                List.of(Component.text(how, NamedTextColor.GRAY)), 140)) {
            ActionBarLane.show(player, title, 80, 5);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, SoundCategory.PLAYERS, 0.75f, pitch);
    }

    private void pointAtProctor(Player player) {
        try {
            Class.forName("de.aetherion.quests.ui.QuestHint")
                    .getMethod("show", Player.class, String.class, String.class)
                    .invoke(null, player, "arena_proctor", "Proctor");
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Quests missing: the note already names him
        }
    }
}
