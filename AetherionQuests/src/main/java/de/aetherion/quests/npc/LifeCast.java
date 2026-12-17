package de.aetherion.quests.npc;

import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.talk.TalkUx;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/**
 * The island's ambient cast (2026-12-17, Robb at the harbour market: "die sehen mega aus. aber, wozu ? kein händler ?"):
 * keepers for the market stalls that had none, a net mender, a gutter and an angler at Gullrest, porters on the quay and
 * in the market, a watchman and a water carrier at Ledger's Court. life.py names them (stage notes without a live NPC,
 * stalls without a keeper) and writes their names, skins, gear and a few lines of their own (English, German).
 * <p>
 * They give no quest: a click gets a line of theirs in the bubble over their head (never the chat), so they need no
 * talk field's room. They are not saved in npcs.yml; they come with the plan and go with it.
 */
final class LifeCast {

    /** Their voices are borrowed from the cast: the recorded voice and pitch of an NPC of the same kind. */
    private static final Map<String, String> VOICE_OF = Map.of(
            "warm", "trader", "bright", "lark", "old", "lamp_lighter", "gruff", "fisher");
    private static final String[][] STEP_BACK = {
            {"Walk with me, I'll be at my post in a moment.", "Komm mit, ich bin gleich an meinem Platz."},
            {"Not here, friend. Come along to my post.", "Nicht hier. Komm mit zu meinem Platz."},
            {"A moment, I'm heading back to my post.", "Einen Moment, ich gehe zurück an meinen Platz."}
    };
    private static final String LEGACY = "0123456789abcdef";
    private static final List<NamedTextColor> ORDER = List.of(NamedTextColor.BLACK, NamedTextColor.DARK_BLUE,
            NamedTextColor.DARK_GREEN, NamedTextColor.DARK_AQUA, NamedTextColor.DARK_RED, NamedTextColor.DARK_PURPLE,
            NamedTextColor.GOLD, NamedTextColor.GRAY, NamedTextColor.DARK_GRAY, NamedTextColor.BLUE,
            NamedTextColor.GREEN, NamedTextColor.AQUA, NamedTextColor.RED, NamedTextColor.LIGHT_PURPLE,
            NamedTextColor.YELLOW, NamedTextColor.WHITE);

    private final LifeDirector d;
    private final Set<String> ids = new LinkedHashSet<>();
    private final Map<UUID, Map<String, Integer>> told = new HashMap<>();

    LifeCast(LifeDirector d) {
        this.d = d;
    }

    int size() {
        return ids.size();
    }

    boolean has(String id) {
        return id != null && ids.contains(id.toLowerCase(Locale.ROOT));
    }

    /** Makes them known (registry, living profile, skin, voice) before the saved NPCs come back. */
    void register() {
        for (LifePlan.Cast c : d.plan.cast().values()) {
            String id = c.id();
            if (d.plan.npc(id) == null) {
                continue;
            }
            if (QuestNPCRegistry.getNPC(id) != null || LivingNpcProfile.isLiving(id)) {
                d.plugin.getLogger().info("NPC days: " + id + " is an NPC of its own already, not one of the ambient cast.");
                continue;
            }
            NamedTextColor colour = NamedTextColor.NAMES.value(c.colour().toLowerCase(Locale.ROOT));
            if (colour == null) {
                colour = NamedTextColor.GOLD;
            }
            Material icon = Material.matchMaterial(c.icon());
            if (icon == null || !icon.isItem()) {
                icon = Material.PAPER;
            }
            int rgb = colour.value();
            Color leather = Color.fromRGB(((rgb >> 16) & 0xFF) * 3 / 5, ((rgb >> 8) & 0xFF) * 3 / 5, (rgb & 0xFF) * 3 / 5);
            int idx = ORDER.indexOf(colour);
            String chat = "§" + (idx < 0 ? '6' : LEGACY.charAt(idx));
            LivingNpcProfile.registerAmbient(id, c.title(), colour, chat, icon, leather, c.slim());
            if (c.skin() != null) {
                LivingNpcSkins.alias(id, c.skin());
            }
            String borrowed = VOICE_OF.get(c.voice());
            if (borrowed != null) {
                NpcPresence.voiceAlias(id, borrowed);
            }
            QuestNPCRegistry.registerNPC(new QuestNPC(id, c.name(), NPCType.FLAVOR, "", "", ""));
            ids.add(id);
        }
    }

    /** The plan is not for this island after all: they were never here. */
    void unregister() {
        for (String id : ids) {
            QuestNPCRegistry.getAll().remove(id);
            LivingNpcProfile.unregisterAmbient(id);
            LivingNpcSkins.alias(id, null);
            NpcPresence.voiceAlias(id, null);
        }
        ids.clear();
    }

    /** Puts every one of them where its day has it now. */
    void spawn(LivingNpcService living, Function<String, Location> where) {
        int placed = 0;
        for (String id : ids) {
            QuestNPC npc = QuestNPCRegistry.getNPC(id);
            Location at = where.apply(id);
            if (npc == null || at == null || at.getWorld() == null) {
                continue;
            }
            if (living.spawn(npc, at, false) != null) {
                placed++;
            }
        }
        if (!ids.isEmpty()) {
            d.plugin.getLogger().info("NPC days: the ambient cast is out (" + placed + " of " + ids.size() + ").");
        }
    }

    void despawn(LivingNpcService living) {
        for (String id : ids) {
            living.remove(id);
        }
    }

    /** A click: one of its lines in the bubble, turned to the player (the next line the next time). */
    void talk(Player player, LifeDirector.Actor a) {
        LifePlan.Cast c = d.plan.cast().get(a.id);
        TalkUx talk = TalkUx.get();
        if (c == null || talk == null) {
            return;
        }
        boolean german = LangPack.german(player);
        List<String> lines = german && !c.de().isEmpty() ? c.de() : c.en();
        if (lines.isEmpty()) {
            return;
        }
        Map<String, Integer> mine = told.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
        int last = mine.getOrDefault(a.id, ThreadLocalRandom.current().nextInt(lines.size()) - 1);
        int i = Math.floorMod(last + 1, lines.size());
        mine.put(a.id, i);
        Location p = player.getLocation();
        d.turn(a, LifeDirector.yawTo(a.pos, p.getX(), p.getZ()), 0f, 4);
        d.work.swing(a);
        talk.bark(a.id, c.name(), lines.get(i), List.of(player), 110);
        a.nextWork = Math.max(a.nextWork, d.now + 160);
    }

    /** A quest NPC away from its main post says it walks back there for the talk. */
    void stepBack(Player player, LifeDirector.Actor a) {
        String[] line = STEP_BACK[ThreadLocalRandom.current().nextInt(STEP_BACK.length)];
        bark(a, List.of(player), line[0], line[1], 70);
    }

    /** A line over its head for these players: German when every one of them reads German, else English. */
    void bark(LifeDirector.Actor a, Collection<Player> ears, String en, String de, int ticks) {
        TalkUx talk = TalkUx.get();
        if (talk == null || ears == null || ears.isEmpty()) {
            return;
        }
        boolean german = de != null;
        for (Player p : ears) {
            german &= LangPack.german(p);
        }
        talk.bark(a.id, name(a), german ? de : en, ears, ticks);
    }

    String name(LifeDirector.Actor a) {
        QuestNPC npc = QuestNPCRegistry.getNPC(a.id);
        if (npc != null && npc.getName() != null) {
            return npc.getName();
        }
        LifePlan.Cast c = d.plan.cast().get(a.id);
        return c != null ? c.name() : a.id;
    }
}
