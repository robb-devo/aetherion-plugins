package de.aetherion.mining.isle;

import de.aetherion.core.api.Spoken;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.TalkAccess;
import de.aetherion.core.npc.FancyBody;
import de.aetherion.core.npc.FancyNpcFacade;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * One working NPC of the isle's scenes (Kip on the ore line, the crew at the faces): a FancyNpcs body in its own
 * painted skin ({@code ae_minescene_<id>}, never a villager), the Quests badge over its head, a guest voice on the
 * talk bubble. The scene moves it every few ticks; a swing is the arm animation that comes with a move.
 */
final class SceneBody {

    static final String PREFIX = "ae_minescene_";

    private final MineIsle isle;
    private final String id;
    private final String name;
    private final String color;
    private final String skin;
    private final boolean slim;
    private final Material icon;
    private final String voice;
    private Location at;
    private boolean up;
    private boolean badge;
    private boolean turning;
    private TalkAccess registeredWith;

    SceneBody(MineIsle isle, String id, String name, String color, String skin, boolean slim, Material icon, String voice) {
        this.isle = isle;
        this.id = id;
        this.name = name;
        this.color = color;
        this.skin = skin;
        this.slim = slim;
        this.icon = icon;
        this.voice = voice;
    }

    String id() {
        return id;
    }

    String name() {
        return name;
    }

    String body() {
        return PREFIX + id;
    }

    private String speaker() {
        return "mine_scene_" + id;
    }

    Location at() {
        return at == null ? null : at.clone();
    }

    boolean up() {
        return up;
    }

    /** Puts the body up at {@code spot} unless it already stands. False without FancyNpcs. */
    boolean ensure(Location spot, ItemStack hand) {
        if (spot == null || spot.getWorld() == null || !FancyBody.available()) {
            return false;
        }
        if (up && standing()) {
            return true;
        }
        FancyBody.remove(body());
        at = spot.clone();
        FancyBody.Spec spec = new FancyBody.Spec(isle.plugin(), body(), at)
                .skin(skin, slim)
                .turnToPlayer(false, 6)
                .visibility(64);
        if (hand != null) {
            spec.hand(hand);
        }
        if (!FancyBody.spawn(spec)) {
            return false;
        }
        turning = false;
        badge = QuestBadge.claim(speaker(), name, color, icon, this::at);
        up = true;
        return true;
    }

    private boolean standing() {
        if (FancyBody.exists(body())) {
            return true;
        }
        // FancyBody queues a body while FancyNpcs is still loading: that counts as standing
        try {
            Object manager = FancyNpcFacade.manager();
            return manager == null || !FancyNpcFacade.isManagerLoaded(manager);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** Moves the body (the client glides it there); {@code swing} plays the arm swing with it. */
    void move(Location to, boolean swing) {
        if (to == null) {
            return;
        }
        at = to.clone();
        if (!up) {
            return;
        }
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), body());
            if (npc == null) {
                return;
            }
            FancyNpcFacade.setLocation(FancyNpcFacade.data(npc), at.clone());
            FancyNpcFacade.moveForAll(npc, swing);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // FancyNpcs went away: the body stays where it was
        }
    }

    void swing() {
        move(at, true);
    }

    /** Turns on the spot to look along {@code yaw}. */
    void face(float yaw) {
        if (at != null) {
            Location to = at.clone();
            to.setYaw(yaw);
            move(to, false);
        }
    }

    /** Looks at the player (a short word in between the work). */
    void lookAt(Player player) {
        if (at == null || player == null) {
            return;
        }
        double dx = player.getLocation().getX() - at.getX();
        double dz = player.getLocation().getZ() - at.getZ();
        face((float) Math.toDegrees(Math.atan2(-dx, dz)));
    }

    /** The badge over a moved body catches up (Quests redraws it where the body stands now). */
    void rebadge() {
        if (badge) {
            QuestBadge.claim(speaker(), name, color, icon, this::at);
        }
    }

    void hand(ItemStack item) {
        if (up) {
            FancyBody.wear(body(), "MAINHAND", item);
        }
    }

    /** Whether FancyNpcs turns the head to whoever comes near (a worker looks at the work instead). */
    void turnToPlayers(boolean on) {
        if (!up || turning == on) {
            return;
        }
        turning = on;
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), body());
            if (npc != null) {
                FancyNpcFacade.invokeQuiet(FancyNpcFacade.data(npc), "setTurnToPlayer", boolean.class, on);
                FancyNpcFacade.updateForAll(npc);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // stays as it was
        }
    }

    void remove() {
        QuestBadge.release(speaker());
        FancyBody.remove(body());
        TalkAccess talk = registeredWith;
        if (talk != null) {
            try {
                talk.unregisterSpeaker(speaker());
            } catch (RuntimeException ignored) {
                // Quests went first
            }
        }
        registeredWith = null;
        up = false;
    }

    private TalkAccess talk() {
        TalkAccess talk = AetherServices.talk();
        if (talk != null && talk != registeredWith) {
            try {
                talk.registerSpeaker(new TalkAccess.Speaker(speaker(), name, color, voice, this::at));
                registeredWith = talk;
            } catch (RuntimeException ex) {
                return null;
            }
        }
        return talk;
    }

    /** A spoken line in the talk bubble (chat when the bubble can't open). {@code {player}} is the player's name. */
    void say(Player player, String en, String de) {
        if (player == null) {
            return;
        }
        String line = MineLesson.t(player, en, de).replace("{player}", player.getName());
        TalkAccess talk = talk();
        if (talk != null) {
            try {
                if (talk.say(player, speaker(), line)) {
                    return;
                }
            } catch (RuntimeException ignored) {
                // chat then
            }
        }
        Spoken.line(player, color + name + " §8» §f" + line);
    }

    /** A call over the shoulder to these players, each in their language. */
    void bark(Collection<? extends Player> viewers, String en, String de) {
        TalkAccess talk = talk();
        for (Player player : viewers) {
            String line = MineLesson.t(player, en, de).replace("{player}", player.getName());
            if (talk != null) {
                try {
                    talk.bark(speaker(), line, List.of(player), 70);
                    continue;
                } catch (RuntimeException ignored) {
                    // the caption plate then
                }
            }
            // never "Name: line" in the action bar (NPC talk only in our own displays): the plate labels the name
            Spoken.line(player, color + name, line);
        }
    }

    /** Something to do at this body right now: the gold "!" beside the name and the soft call (TalkAccess.notice). */
    void notice(Collection<? extends Player> viewers) {
        TalkAccess talk = talk();
        if (talk == null || viewers == null || viewers.isEmpty()) {
            return;
        }
        try {
            talk.notice(speaker(), viewers);
        } catch (RuntimeException | LinkageError ignored) {
            // an older Quests: the bark alone
        }
    }

    @Override
    public String toString() {
        return name.toLowerCase(Locale.ROOT);
    }
}
