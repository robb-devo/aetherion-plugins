package de.aetherion.dungeons.run.feature;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.JournalBook;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.core.exile.Say;
import de.aetherion.dungeons.run.Run;
import de.aetherion.dungeons.run.world.Props;
import de.aetherion.dungeons.run.plan.PlacedRoom;
import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.ui.Chips;
import de.aetherion.dungeons.ui.Leaf;
import de.aetherion.dungeons.ui.Notes;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * The shrine of a run (at most one, in a branch room): each player takes one of three oaths, the same three for
 * the whole party, for the rest of the run.
 */
public final class Shrine {

    private final Run run;
    private final String speaker;
    private final NamespacedKey healthKey;
    private final NamespacedKey speedKey;
    private final List<Oath> offered = new ArrayList<>();
    private final Map<UUID, Oath> sworn = new HashMap<>();
    private Location at;
    private Interaction click;

    public Shrine(Run run) {
        this.run = run;
        this.speaker = "deep_shrine_" + run.built.world.getName();
        this.healthKey = new NamespacedKey(run.plugin, "oath_health");
        this.speedKey = new NamespacedKey(run.plugin, "oath_speed");
        for (PlacedRoom room : run.built.plan.rooms) {
            Mark mark = room.room.mark("shrine");
            if (mark == null) {
                continue;
            }
            at = run.built.at(room, mark);
            float scale = (float) run.tune.d("shrine.prop.scale");
            Props.spawn(at, Props.item(run.tune.i("shrine.prop.cmd")), at.getYaw(), scale,
                    (float) run.tune.d("shrine.prop.lift") * scale, PropRow.DEFAULT_VIEW);
            click = at.getWorld().spawn(at, Interaction.class, i -> {
                i.setPersistent(false);
                i.setInteractionWidth(1.6f * scale);
                i.setInteractionHeight(2.2f * scale);
                i.setResponsive(true);
            });
            List<Oath> all = Oath.all(run.tune.section("shrine.oaths"));
            Collections.shuffle(all, new Random(run.built.plan.seed * 31L + 7L));
            offered.addAll(all.subList(0, Math.min(all.size(), Math.max(1, run.tune.i("shrine.choices")))));
            Location anchor = at.clone();
            Chips.speaker(speaker, "The Unstruck Name", "Der ungestrichene Name", "§d", () -> anchor);
            break;
        }
    }

    public Oath of(Player player) {
        return sworn.get(player.getUniqueId());
    }

    /** An effect of the player's oath as a share (0 without one). */
    public double effect(Player player, String key) {
        Oath oath = player == null ? null : sworn.get(player.getUniqueId());
        return oath == null ? 0.0 : oath.effect(key);
    }

    public boolean click(Player player, Entity clicked) {
        if (click == null || !clicked.getUniqueId().equals(click.getUniqueId())) {
            return false;
        }
        if (player.getLocation().distanceSquared(at) > run.tune.d("shrine.reach") * run.tune.d("shrine.reach") * 4) {
            return true;
        }
        Oath mine = of(player);
        if (mine != null) {
            Notes.lane(player, Say.t(player, "§7You have sworn: §f", "§7Du hast geschworen: §f") + mine.name(player));
            return true;
        }
        run.sounds.to(player, "shrine");
        List<String> lines = new ArrayList<>();
        List<TalkAccess.Reply> replies = new ArrayList<>();
        lines.add(Say.t(player, "One oath for this descent. It holds until you leave.",
                "Ein Eid für diesen Abstieg. Er gilt, bis du gehst."));
        for (Oath oath : offered) {
            lines.add(oath.name(player) + ": " + oath.text(player));
            replies.add(TalkAccess.Reply.of(oath.name(player), NamedTextColor.LIGHT_PURPLE, () -> swear(player, oath)));
        }
        replies.add(TalkAccess.Reply.of(Say.t(player, "Not now", "Nicht jetzt"), NamedTextColor.DARK_GRAY, () -> { }));
        if (!Chips.ask(player, speaker, lines, replies)) {
            leaf(player);
        }
        return true;
    }

    private void leaf(Player player) {
        boolean german = Say.german(player);
        JournalBook book = JournalBook.of(JournalPage.Chapter.ATLAS, german ? "Die Tiefe · Schrein" : "The Deep · Shrine");
        Leaf leaf = new Leaf();
        int row = 0;
        for (Oath oath : offered) {
            int[] slots = book.line(row++, false, Leaf.icon(Material.PAPER, "§d" + oath.name(player),
                    List.of("§7" + oath.text(player), "", german ? "§eKlick §7schwören" : "§eClick §7to swear")),
                    oath.name(player), JournalPage.Ink.INK);
            leaf.bind(slots, clicker -> {
                clicker.closeInventory();
                swear(clicker, oath);
            });
        }
        leaf.open(player, book);
    }

    private void swear(Player player, Oath oath) {
        if (of(player) != null || run.closed() || player.getWorld() != run.built.world) {
            return;
        }
        sworn.put(player.getUniqueId(), oath);
        modify(player, Attribute.GENERIC_MAX_HEALTH, healthKey, oath.effect("max-health"));
        modify(player, Attribute.GENERIC_MOVEMENT_SPEED, speedKey, oath.effect("speed"));
        AttributeInstance max = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (max != null && player.getHealth() > max.getValue()) {
            player.setHealth(max.getValue());
        }
        run.sounds.at(at, "oath");
        Notes.feed(player, BarChrome.Icon.SIGIL, oath.name(player), Notes.PALE, List.of("§7" + oath.text(player)), 100);
    }

    private static void modify(Player player, Attribute attribute, NamespacedKey key, double share) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        strip(instance, key);
        if (share != 0.0) {
            instance.addModifier(new AttributeModifier(key, share, AttributeModifier.Operation.MULTIPLY_SCALAR_1,
                    EquipmentSlotGroup.ANY));
        }
    }

    private static void strip(AttributeInstance instance, NamespacedKey key) {
        for (AttributeModifier modifier : new ArrayList<>(instance.getModifiers())) {
            if (key.equals(modifier.getKey())) {
                instance.removeModifier(modifier);
            }
        }
    }

    /** The player leaves the run: the oath ends. */
    public void release(Player player) {
        sworn.remove(player.getUniqueId());
        for (Attribute attribute : List.of(Attribute.GENERIC_MAX_HEALTH, Attribute.GENERIC_MOVEMENT_SPEED)) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null) {
                strip(instance, healthKey);
                strip(instance, speedKey);
            }
        }
    }

    public void close() {
        Chips.drop(speaker);
    }
}
