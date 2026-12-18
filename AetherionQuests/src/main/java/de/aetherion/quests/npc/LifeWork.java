package de.aetherion.quests.npc;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.SceneAccess;
import de.aetherion.core.api.Vfx;
import de.aetherion.core.npc.FancyNpcFacade;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The work the island's people do at their posts (2026-12-17, Robb: "paar blöcke bewegen, mal kurz so ausschauen, als
 * würde man was abbauen, oder sneaken, sind absolut 0 sonderbar bzw einzigartig. das muss MASSIV elevated werden").
 * <p>
 * Every work is a short scene with the trade's own gear in hand (life_props.py: broom, hammer, saw, knife, net, ledger,
 * lute, lighting pole, ...): a crate carried to the stack and fetched back another time, a net hauled in with a fish
 * coming up, a line cast and a bite, seeds thrown and the hens of the pen coming for them, a lamp lit at dusk and put
 * out at dawn, a song on the lute, a talk at the tavern table. Our own sprites and recorded sounds only (Vfx), and
 * nothing where no sound fits (a broom, a saw). No crouching, no make-believe mining.
 */
final class LifeWork {

    /** One work in progress: steps at ticks of its own clock (the clock stands while it walks). */
    static final class Job {
        final String act;
        int length;
        final List<Step> steps = new ArrayList<>();
        int next;
        int clock;
        /** Walking to its stack or back: the clock waits for the walk. */
        boolean waiting;
        /** Off its post's spot: the work is finished before it goes anywhere else. */
        boolean away;
        boolean using;
        /** Something put in its left hand for this work (the caulking iron): emptied when the work ends. */
        boolean offhand;
        final List<Entity> temp = new ArrayList<>();

        Job(String act, int length) {
            this.act = act;
            this.length = length;
        }

        /** A player stepping close may stop it (never a crate halfway to the stack). */
        boolean calm() {
            return !away && !waiting;
        }

        boolean leaveable() {
            return !away && !waiting;
        }
    }

    record Step(int at, Runnable run) {
    }

    private interface Beat {
        void run(int k);
    }

    private static final Color WOOD = Color.fromRGB(0xC8A26B);
    private static final Color DUST = Color.fromRGB(0xB8A88A);
    private static final Color FISHY = Color.fromRGB(0xA9CED0);
    private static final Color CRUMB = Color.fromRGB(0xC89B5A);
    private static final Color SEED = Color.fromRGB(0xE8C766);
    private static final Color[] PAINT = {Color.fromRGB(0xD8584A), Color.fromRGB(0x4A8AD8), Color.fromRGB(0xE8C04A),
            Color.fromRGB(0x5AB86A), Color.fromRGB(0xB86AD8)};
    private static final BlockData PLANKS = Material.OAK_PLANKS.createBlockData();
    private static final BlockData LOG = Material.OAK_LOG.createBlockData();
    private static final Color TAR = Color.fromRGB(0x2A2420);
    private static final String[] VOICES = {"npc.talk_warm", "npc.talk_gruff", "npc.talk_bright", "npc.talk_old"};
    private static final float[][] TUNES = {
            {0.75f, 0.94f, 1.12f, 0.94f, 0.84f, 0.75f, 0.63f, 0.75f},
            {1.0f, 1.12f, 1.26f, 1.5f, 1.26f, 1.12f, 1.0f, 0.84f, 1.0f},
            {0.63f, 0.75f, 0.84f, 0.75f, 0.63f, 0.56f, 0.63f, 0.75f, 0.94f, 0.84f}
    };
    private static final String[][] CRIES = {
            {"Hear ye! Fair winds over the bay today!", "Hört, hört! Guter Wind über der Bucht heute!"},
            {"Fresh bread at the market, fresh news from me!", "Frisches Brot auf dem Markt, frische Neuigkeiten von mir!"},
            {"Mind the cobbles by the quay, they're slick with brine!", "Vorsicht am Kai, das Pflaster ist glatt vom Salz!"},
            {"The boats are in, the nets are dry, all's well on Lullvane!", "Die Boote sind drin, die Netze trocken, alles gut auf Lullvane!"},
            {"Lost something? Ask at the Ledger's Court!", "Etwas verloren? Frag am Ledger's Court!"}
    };

    private final LifeDirector d;
    private final Map<String, Long> cried = new HashMap<>();
    /** The work being made right now (its facing: {@link LifePlan.Post#workFacing}). */
    private String making;

    LifeWork(LifeDirector d) {
        this.d = d;
    }

    /* ------------------------------------------------------------------ the loop */

    void start(LifeDirector.Actor a, LifePlan.Post post) {
        List<String> acts = post.acts();
        if (acts.isEmpty()) {
            a.nextWork = d.now + 400;
            return;
        }
        List<Location> back = d.backToPost(a, post);
        if (!back.isEmpty()) {
            // stopped at its work spot (a talk): onto its post's spot first, then the next work
            Job j = new Job("look", 8);
            at(j, 0, () -> {
                j.away = true;
                walk(a, j, back);
            });
            at(j, 2, () -> {
                j.away = false;
                d.turn(a, post.faces(), 0f, 5);
            });
            a.job = j;
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String act = acts.get(Math.floorMod(a.act++, acts.size()));
        if (acts.size() > 2 && r.nextInt(4) == 0) {
            act = acts.get(r.nextInt(acts.size()));
        }
        Job j;
        making = act;
        try {
            j = make(a, post, act);
        } catch (RuntimeException ex) {
            j = null;
        } finally {
            making = null;
        }
        if (j == null) {
            a.nextWork = d.now + 200;
            return;
        }
        j.steps.sort(Comparator.comparingInt(Step::at));
        List<LifePlan.Point> spot = post.workWay(act);
        if (act.equals(j.act) && !spot.isEmpty()) {
            toSpot(a, j, spot, post.workFacing(act), post.faces());
        }
        a.job = j;
        d.turnToPlayer(a, false);
    }

    /**
     * Round islewalk (Robb, 2026-12-18: "wenn sie schon ne handlung machen, dann soll auch dort die aktion, position
     * und alles sinn machen"): a work whose thing stands a few steps off the post (life.py work_spot) is done there:
     * the NPC walks over, its last step along the work's facing, takes the tool up there, works, and walks back to
     * its post. The work's own steps wait for the walk (the clock stands while it walks).
     */
    private void toSpot(LifeDirector.Actor a, Job j, List<LifePlan.Point> way, float facing, float home) {
        List<Location> out = new ArrayList<>();
        for (int i = 1; i < way.size(); i++) {
            out.add(d.loc(way.get(i), 0f));
        }
        List<Location> back = new ArrayList<>();
        for (int i = way.size() - 2; i >= 0; i--) {
            back.add(d.loc(way.get(i), 0f));
        }
        int go = 2;
        List<Step> work = new ArrayList<>(j.steps);
        j.steps.clear();
        j.steps.add(new Step(0, () -> {
            j.away = true;
            d.squareOnto(a, out, facing);
            walk(a, j, out);
        }));
        for (Step st : work) {
            j.steps.add(new Step(st.at() + go, st.run()));
        }
        int done = j.length + go;
        j.steps.add(new Step(done, () -> {
            hold(a, null);
            d.squareOnto(a, back, home);
            walk(a, j, back);
        }));
        j.steps.add(new Step(done + 2, () -> {
            j.away = false;
            d.turn(a, home, 0f, 5);
        }));
        j.length = done + 10;
    }

    void tick(LifeDirector.Actor a) {
        Job j = a.job;
        if (j == null || j.waiting) {
            return;
        }
        j.clock += (int) LifeDirector.PERIOD;
        while (j.next < j.steps.size() && j.steps.get(j.next).at() <= j.clock) {
            Step s = j.steps.get(j.next++);
            try {
                s.run().run();
            } catch (RuntimeException ex) {
                d.plugin.getLogger().fine("NPC work " + j.act + " of " + a.id + ": " + ex.getMessage());
            }
            if (a.job != j || j.waiting) {
                return;
            }
        }
        if (j.clock >= j.length && j.next >= j.steps.size()) {
            end(a, true);
        }
    }

    /** Stops the work now: what it set out for the work goes, the hand gets its usual thing back. */
    void stop(LifeDirector.Actor a) {
        if (a.job != null) {
            end(a, false);
        }
    }

    private void end(LifeDirector.Actor a, boolean done) {
        Job j = a.job;
        a.job = null;
        for (Entity e : j.temp) {
            if (e.isValid()) {
                e.remove();
            }
        }
        if (j.using) {
            attribute(a.id, "use_item", "none");
        }
        if (j.offhand) {
            LivingNpcService living = d.plugin.getLivingNpcService();
            if (living != null) {
                living.setOffHand(a.id, null);
            }
        }
        if (j.waiting || j.away) {
            // stopped halfway along its own walk (an escort, a shutdown): the walk ends here
            a.way = null;
            a.arrive = null;
        }
        d.hand(a, d.rest(a), "rest");
        LifePlan.Post p = a.post();
        if (p != null && a.way == null) {
            d.turn(a, p.faces(), 0f, 6);
        }
        d.turnToPlayer(a, true);
        a.nextWork = d.now + (long) ((60 + ThreadLocalRandom.current().nextInt(170)) / d.pace);
        if (done) {
            a.worksHere++;
        }
    }

    /* ------------------------------------------------------------------ the works */

    private Job make(LifeDirector.Actor a, LifePlan.Post post, String act) {
        return switch (act) {
            case "ledger" -> beats(a, act, "prop:ledger", 0f, 35f, 4, 30, 12, k -> {
                swing(a);
                if (k % 2 == 0) {
                    sound(a, "ui.journal_page", 0.16f, 1.1f + 0.1f * k);
                }
            });
            case "read" -> beats(a, act, "item:BOOK", 0f, 40f, 3, 50, 24,
                    k -> sound(a, "ui.journal_page", 0.14f, 1.25f));
            case "count" -> beats(a, act, "prop:coin_purse", 0f, 30f, 4, 18, 10, k -> {
                swing(a);
                sound(a, "mine.satchel", 0.13f, 1.7f);
                sprite(Vfx.Sprite.MOTE, hands(a), Vfx.GOLD, 2, 0.08, 0.08, up(0.02), 12);
            });
            case "serve" -> serve(a, post);
            case "arrange" -> arrange(a);
            case "carry" -> carry(a, post, "prop:crate", false);
            case "sack" -> carry(a, post, "prop:sack", true);
            case "sweep" -> sweep(a);
            case "hammer" -> hammer(a);
            case "saw" -> beats(a, act, "prop:saw", 0f, 35f, 10, 8, 10, k -> {
                swing(a);
                if (k % 2 == 0) {
                    sprite(Vfx.Sprite.MOTE, front(a, 0.7, 0.7), WOOD, 2, 0.1, 0.06, up(-0.03), 18);
                }
            });
            case "mend_sail" -> beats(a, act, "prop:needle", 0f, 40f, 8, 16, 10, k -> {
                swing(a);
                sprite(Vfx.Sprite.MOTE, hands(a), Vfx.PALE, 1, 0.05, 0.05, null, 10);
            });
            case "mend_net" -> beats(a, act, "prop:net", 0f, 35f, 6, 22, 10, k -> {
                swing(a);
                if (k % 2 == 1) {
                    sound(a, "hook.pull", 0.12f, 1.5f);
                }
                if (k == 3) {
                    sprite(Vfx.Sprite.DROP, hands(a), Vfx.WATER, 2, 0.15, 0.06, up(-0.05), 16);
                }
            });
            case "haul_net" -> haul(a);
            case "gut_fish" -> beats(a, act, "prop:knife", 0f, 45f, 5, 18, 12, k -> {
                swing(a);
                if (k == 0) {
                    sound(a, "fish.nibble", 0.2f, 1.2f);
                }
                sprite(Vfx.Sprite.DROP, front(a, 0.6, 0.9), FISHY, 1, 0.08, 0.06, up(-0.04), 12);
            });
            case "fish_line" -> fishLine(a);
            case "light_lamp" -> lamp(a, post);
            case "ring_bell" -> beats(a, act, "prop:handbell", 0f, -10f, 3, 14, 8, k -> {
                swing(a);
                sound(a, "npc.talk.bell", 0.45f, k == 1 ? 1.25f : 1.5f);
                sprite(Vfx.Sprite.NOTE, head(a), Vfx.GOLD, 1, 0.2, 0.12, up(0.05), 20);
            });
            case "announce" -> announce(a);
            case "feed_hens" -> feed(a);
            case "spyglass" -> spyglass(a);
            case "paint" -> beats(a, act, "prop:brush", 0f, 8f, 8, 14, 10, k -> {
                swing(a);
                sprite(Vfx.Sprite.MOTE, front(a, 0.8, 1.3), PAINT[k % PAINT.length], 1, 0.12, 0.07, null, 16);
            });
            case "chop" -> beats(a, act, "item:IRON_AXE", 0f, 25f, 4, 18, 12, k -> {
                swing(a);
                sound(a, "weapon.axe_lodge", 0.28f, 0.95f + 0.05f * k);
                Vfx.chips(front(a, 0.9, 0.4), LOG, 4, 0.2);
            });
            case "weigh" -> beats(a, act, "item:RAW_IRON", 0f, 35f, 2, 30, 14, k -> {
                swing(a);
                sound(a, "mine.satchel", 0.2f, 1.2f);
                sprite(Vfx.Sprite.STAR, front(a, 0.6, 1.0), Vfx.GOLD, 1, 0.05, 0.08, up(0.02), 14);
            });
            case "smoke_bees" -> beats(a, act, "prop:smoker", 0f, 15f, 5, 14, 10, k -> {
                swing(a);
                sprite(Vfx.Sprite.SMOKE, front(a, 0.9, 1.1), Vfx.SMOKE, 2, 0.12, 0.25, up(0.03), 30);
            });
            case "forage" -> beats(a, act, "prop:basket", 0f, 50f, 3, 26, 14, k -> {
                swing(a);
                sprite(Vfx.Sprite.LEAF, front(a, 0.8, 0.2), Vfx.LIFE, 2, 0.15, 0.1, up(0.03), 18);
            });
            case "eat" -> beats(a, act, "item:BREAD", 0f, 15f, 3, 22, 10, k -> {
                swing(a);
                sprite(Vfx.Sprite.MOTE, head(a), CRUMB, 1, 0.08, 0.05, up(-0.04), 10);
            });
            case "drink" -> drink(a);
            case "draw" -> draw(a);
            case "chat" -> chat(a);
            case "music" -> music(a);
            case "sharpen" -> beats(a, act, "prop:blade", 0f, 35f, 6, 10, 10, k -> {
                swing(a);
                Vfx.spark(front(a, 0.55, 0.95), Vfx.SPARK, 0.08);
            });
            case "polish" -> polish(a);
            // round islewalk: the lines man at the cog's berth, the shipwrights at the slip (ship_tools.py)
            case "make_fast" -> makeFast(a);
            case "caulk" -> caulk(a);
            case "adze" -> adze(a);
            case "plane" -> beats(a, act, "prop:plane", 0f, 45f, 6, 16, 10, k -> {
                swing(a);
                if (k % 2 == 0) {
                    sprite(Vfx.Sprite.MOTE, front(a, 0.7, 0.85), WOOD, 2, 0.1, 0.06, up(-0.02), 18);
                }
            });
            case "bore" -> beats(a, act, "prop:auger", 0f, 50f, 4, 22, 12, k -> {
                swing(a);
                sprite(Vfx.Sprite.MOTE, front(a, 0.6, 0.6), WOOD, 1, 0.05, 0.05, up(-0.02), 14);
            });
            case "tar" -> beats(a, act, "prop:pitch_pot", 0f, 35f, 5, 18, 12, k -> {
                swing(a);
                sprite(Vfx.Sprite.DROP, front(a, 0.7, 0.8), TAR, 1, 0.08, 0.05, up(-0.03), 14);
            });
            // the recruits at the drill post: the wooden sword at the dummy, cut and thrust (people.py's drill)
            case "drill" -> beats(a, act, "item:WOODEN_SWORD", 0f, 10f, 6, 14, 10, k -> {
                swing(a);
                if (k % 2 == 0) {
                    sound(a, "weapon.axe_lodge", 0.16f, 1.5f + 0.05f * k);
                    Vfx.chips(front(a, 0.9, 1.1), PLANKS, 2, 0.1);
                }
            });
            default -> gaze(a);
        };
    }

    /** Holds {@code hand}, looks at the work and does {@code beats} beats {@code gap} ticks apart. */
    private Job beats(LifeDirector.Actor a, String act, String hand, float dyaw, float pitch, int beats, int gap,
                      int first, Beat beat) {
        float yaw = base(a);
        Job j = new Job(act, first + beats * gap + 16);
        at(j, 0, () -> {
            hold(a, hand);
            d.turn(a, yaw + dyaw, pitch, 4);
        });
        for (int i = 0; i < beats; i++) {
            final int k = i;
            at(j, first + i * gap, () -> beat.run(k));
        }
        at(j, first + beats * gap + 4, () -> d.turn(a, yaw, 0f, 5));
        return j;
    }

    /** Hands something over the counter: to the player nearest, else to an imagined customer at the side. */
    private Job serve(LifeDirector.Actor a, LifePlan.Post post) {
        float base = base(a);
        List<Player> near = d.playersNear(a.pos, 7.0);
        float to = base + (ThreadLocalRandom.current().nextBoolean() ? 35f : -35f);
        if (!near.isEmpty()) {
            Location p = near.get(0).getLocation();
            float want = LifeDirector.yawTo(a.pos, p.getX(), p.getZ());
            float off = LifeDirector.wrap(want - base);
            to = base + Math.max(-70f, Math.min(70f, off));
        }
        final float face = to;
        String hand = "evening".equals(post.kind()) || "evening".equals(post.key()) ? "prop:mug" : null;
        Job j = new Job("serve", 80);
        at(j, 0, () -> {
            hold(a, hand);
            d.turn(a, face, 10f, 4);
        });
        at(j, 14, () -> swing(a));
        at(j, 40, () -> {
            swing(a);
            sound(a, "mine.satchel", 0.1f, 1.5f);
        });
        at(j, 60, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    /** Sets out the goods: a hand to the left of the counter, to the right, the middle. */
    private Job arrange(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("arrange", 96);
        at(j, 0, () -> d.turn(a, base - 30f, 35f, 4));
        at(j, 12, () -> swing(a));
        at(j, 34, () -> d.turn(a, base + 30f, 35f, 5));
        at(j, 46, () -> swing(a));
        at(j, 66, () -> d.turn(a, base, 40f, 4));
        at(j, 76, () -> swing(a));
        at(j, 88, () -> d.turn(a, base, 0f, 4));
        return j;
    }

    /**
     * A crate (or a sack) from its post to the stack a few steps off, set down there; the next time it is fetched back
     * and taken in. The thing set down stays until then (an item display, never saved).
     */
    private Job carry(LifeDirector.Actor a, LifePlan.Post post, String hand, boolean sack) {
        LifePlan.Aux aux = post.aux();
        if (aux == null || aux.way().size() < 2) {
            return gaze(a); // round islewalk: nothing to carry to: it looks about rather than arranging thin air
        }
        List<Location> out = new ArrayList<>();
        for (int i = 1; i < aux.way().size(); i++) {
            out.add(d.loc(aux.way().get(i), 0f));
        }
        List<LifePlan.Point> backPts = new ArrayList<>(aux.way());
        Collections.reverse(backPts);
        List<Location> back = new ArrayList<>();
        for (int i = 1; i < backPts.size(); i++) {
            back.add(d.loc(backPts.get(i), 0f));
        }
        float base = base(a);
        boolean fetch = a.setDown != null && a.setDown.isValid();
        ItemStack goods = d.item(hand);
        if (goods == null) {
            return gaze(a);
        }
        Location spot = d.loc(aux.at(), aux.yaw());
        double r = Math.toRadians(aux.yaw());
        Location drop = spot.clone().add(-Math.sin(r) * 0.75, 0.0, Math.cos(r) * 0.75);
        Job j = new Job(sack ? "sack" : "carry", 60);
        at(j, 0, () -> hold(a, fetch ? "empty" : hand));
        at(j, 6, () -> {
            j.away = true;
            walk(a, j, out);
        });
        at(j, 8, () -> d.turn(a, aux.yaw(), 45f, 3));
        at(j, 16, () -> {
            swing(a);
            if (fetch) {
                if (a.setDown != null) {
                    a.setDown.remove();
                    a.setDown = null;
                }
                hold(a, hand);
            } else {
                if (a.setDown != null) {
                    a.setDown.remove();
                }
                a.setDown = show(null, goods, drop.clone().add(0.0, 0.3, 0.0), aux.yaw(), 0.6f, false);
                hold(a, "empty");
            }
            if (sack) {
                sound(a, "mine.satchel", 0.25f, 0.8f);
            } else {
                Vfx.chips(drop.clone().add(0.0, 0.1, 0.0), PLANKS, 3, 0.1);
            }
        });
        at(j, 28, () -> d.turn(a, aux.yaw(), 0f, 3));
        at(j, 34, () -> walk(a, j, back));
        at(j, 36, () -> {
            j.away = false;
            d.turn(a, base, 0f, 4);
        });
        at(j, 44, () -> {
            if (fetch) {
                swing(a);
                hold(a, null);
            }
        });
        return j;
    }

    private void walk(LifeDirector.Actor a, Job j, List<Location> way) {
        if (way.isEmpty()) {
            return;
        }
        j.waiting = true;
        d.walk(a, new ArrayList<>(way), List.of(), d.speed(false), () -> j.waiting = false);
    }

    private Job sweep(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("sweep", 124);
        at(j, 0, () -> {
            hold(a, "prop:broom");
            d.turn(a, base - 25f, 45f, 4);
        });
        for (int i = 0; i < 6; i++) {
            final int k = i;
            at(j, 12 + i * 16, () -> {
                float side = k % 2 == 0 ? 25f : -25f;
                d.turn(a, base + side, 45f, 5);
                swing(a);
                double rr = Math.toRadians(base + side);
                sprite(Vfx.Sprite.SMOKE, front(a, 0.9, 0.15), DUST, 2, 0.2, 0.18,
                        new Vector(-Math.cos(rr) * 0.02 * Math.signum(side), 0.01, -Math.sin(rr) * 0.02 * Math.signum(side)), 20);
            });
        }
        at(j, 112, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    private Job hammer(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("hammer", 118);
        at(j, 0, () -> {
            hold(a, "prop:hammer");
            d.turn(a, base, 35f, 4);
        });
        int[] strikes = {10, 20, 30, 64, 74, 84};
        for (int i = 0; i < strikes.length; i++) {
            final int k = i;
            at(j, strikes[i], () -> {
                swing(a);
                sound(a, "mine.forge_hammer", 0.2f, 1.2f + (k % 3) * 0.08f);
                Vfx.chips(front(a, 0.7, 0.6), PLANKS, 3, 0.12);
            });
        }
        at(j, 44, () -> d.turn(a, base + 12f, 12f, 5));
        at(j, 56, () -> d.turn(a, base, 35f, 4));
        at(j, 100, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    /** Heaves the net in over four pulls; a fish comes up with it and flaps on the boards for a moment. */
    private Job haul(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("haul_net", 150);
        at(j, 0, () -> {
            hold(a, "prop:net");
            d.turn(a, base, 25f, 4);
        });
        for (int i = 0; i < 4; i++) {
            at(j, 12 + i * 25, () -> {
                swing(a);
                sound(a, "hook.pull", 0.24f, 0.9f);
                sprite(Vfx.Sprite.DROP, front(a, 1.4, -0.4), Vfx.WATER, 3, 0.3, 0.08, up(0.04), 18);
            });
        }
        at(j, 106, () -> {
            sound(a, "fish.land", 0.3f, 1.0f);
            show(j, new ItemStack(ThreadLocalRandom.current().nextBoolean() ? Material.COD : Material.SALMON),
                    front(a, 0.8, 0.04), base + 30f, 0.5f, true);
            sprite(Vfx.Sprite.DROP, front(a, 0.8, 0.2), Vfx.WATER, 2, 0.15, 0.06, up(0.04), 14);
        });
        at(j, 116, () -> d.turn(a, base, 45f, 4));
        at(j, 140, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    /** Casts out over the water, waits on the bobber, a bite, reels in; one time in three there is a fish. */
    private Job fishLine(LifeDirector.Actor a) {
        float base = base(a);
        Location bob = front(a, 3.0, -0.85);
        boolean caught = ThreadLocalRandom.current().nextInt(3) == 0;
        Job j = new Job("fish_line", 190);
        at(j, 0, () -> {
            hold(a, "item:FISHING_ROD");
            d.turn(a, base, 15f, 4);
        });
        at(j, 10, () -> {
            swing(a);
            sound(a, "fishing.cast", 0.32f, 1.0f);
        });
        at(j, 18, () -> sprite(Vfx.Sprite.DROP, bob, Vfx.WATER, 3, 0.15, 0.08, up(0.04), 16));
        at(j, 50, () -> sprite(Vfx.Sprite.BUBBLE, bob, Vfx.WATER, 1, 0.1, 0.06, up(0.02), 20));
        at(j, 80, () -> {
            sprite(Vfx.Sprite.BUBBLE, bob, Vfx.WATER, 1, 0.1, 0.06, up(0.02), 20);
            sound(a, "fish.nibble", 0.14f, 1.1f);
        });
        at(j, 115, () -> {
            sound(a, "fish.bite", 0.28f, 1.0f);
            sprite(Vfx.Sprite.DROP, bob, Vfx.WATER, 4, 0.2, 0.09, up(0.06), 18);
        });
        at(j, 122, () -> {
            swing(a);
            d.turn(a, base, 0f, 3);
        });
        if (caught) {
            at(j, 135, () -> {
                sound(a, "fish.land", 0.3f, 1.1f);
                show(j, new ItemStack(Material.COD), front(a, 0.8, 0.04), base - 20f, 0.5f, true);
            });
            at(j, 140, () -> d.turn(a, base, 45f, 4));
        }
        at(j, 172, () -> d.turn(a, base, 0f, 4));
        return j;
    }

    /**
     * Lights the lamp of this post with the pole, or puts it out: as the post says ({@code lamp_on}, plan version 2),
     * else by the hour (lit by evening, put out by dawn). The lamp itself (its light block and its model) is Core's
     * scene engine's: told through SceneAccess; nothing more where scenes are off.
     */
    private Job lamp(LifeDirector.Actor a, LifePlan.Post post) {
        if (post.lamp() == null) {
            return gaze(a);
        }
        Location lamp = d.loc(post.lamp(), 0f);
        float base = base(a);
        float yaw = LifeDirector.yawTo(a.pos, lamp.getX(), lamp.getZ());
        double dx = lamp.getX() - a.pos.getX();
        double dz = lamp.getZ() - a.pos.getZ();
        double h = lamp.getY() - (a.pos.getY() + 1.6);
        float pitch = (float) -Math.toDegrees(Math.atan2(h, Math.max(0.5, Math.sqrt(dx * dx + dz * dz))));
        boolean lit = LifePlan.lampLit(post.lampOn(), LifePlan.dayTick(d.world.getFullTime()));
        Job j = new Job("light_lamp", 80);
        at(j, 0, () -> {
            hold(a, "prop:lighting_pole");
            d.turn(a, yaw, pitch, 5);
        });
        at(j, 14, () -> swing(a));
        at(j, 22, () -> {
            if (lit) {
                Vfx.flame(lamp, Vfx.FIRE, 0.2, 30);
                Vfx.spark(lamp, Vfx.SPARK, 0.12);
            } else {
                sprite(Vfx.Sprite.SMOKE, lamp, Vfx.SMOKE, 2, 0.08, 0.15, up(0.03), 30);
            }
            light(post.lamp(), lit);
        });
        at(j, 30, () -> swing(a));
        at(j, 54, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    /**
     * Tells Core's scene engine the lamp is lit or out. The plan's lamp point names the lamp's light block (its corner
     * or its middle); a point one cell off (the flame over it, the post under it) finds it too.
     */
    private void light(LifePlan.Point at, boolean lit) {
        try {
            SceneAccess scenes = AetherServices.scenes();
            if (scenes == null || d.world == null) {
                return;
            }
            int x = (int) Math.floor(at.x());
            int y = (int) Math.floor(at.y());
            int z = (int) Math.floor(at.z());
            if (!scenes.lamp(d.world, x, y, z, lit) && !scenes.lamp(d.world, x, y - 1, z, lit)) {
                scenes.lamp(d.world, x, y + 1, z, lit);
            }
        } catch (LinkageError | RuntimeException ex) {
            // a Core without scenes: the flame and the smoke are all there is
        }
    }

    /** The crier unrolls the scroll, looks over the square and calls out (a bubble for the players near). */
    private Job announce(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("announce", 128);
        at(j, 0, () -> {
            hold(a, "prop:scroll");
            sound(a, "ui.scroll_open", 0.35f, 1.0f);
            d.turn(a, base, 10f, 4);
        });
        at(j, 20, () -> d.turn(a, base - 30f, -5f, 6));
        at(j, 30, () -> swing(a));
        at(j, 48, () -> cry(a));
        at(j, 60, () -> d.turn(a, base + 30f, -5f, 8));
        at(j, 72, () -> swing(a));
        at(j, 104, () -> d.turn(a, base, 0f, 6));
        return j;
    }

    private void cry(LifeDirector.Actor a) {
        Long last = cried.get(a.id);
        if (last != null && d.now - last < 1800) {
            return;
        }
        List<Player> ears = d.playersNear(a.pos, 20.0);
        if (ears.isEmpty()) {
            return;
        }
        cried.put(a.id, d.now);
        String[] line = CRIES[ThreadLocalRandom.current().nextInt(CRIES.length)];
        d.cast.bark(a, ears, line[0], line[1], 90);
    }

    /** Throws seed from the scoop; the hens of the pen near come running for it. */
    private Job feed(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("feed_hens", 120);
        at(j, 0, () -> {
            hold(a, "prop:feed_scoop");
            d.turn(a, base, 30f, 4);
        });
        for (int i = 0; i < 4; i++) {
            final int k = i;
            at(j, 14 + i * 22, () -> {
                swing(a);
                Location spot = front(a, 1.3 + 0.3 * k, 0.1);
                sprite(Vfx.Sprite.MOTE, spot, SEED, 4, 0.4, 0.06, up(-0.02), 16);
                if (k == 0) {
                    callHens(spot);
                }
                if (k % 2 == 1) {
                    sound(a, "boss.nugget.cluck", 0.16f, 1.6f + ThreadLocalRandom.current().nextFloat() * 0.3f);
                }
            });
        }
        at(j, 106, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    private void callHens(Location spot) {
        int n = 0;
        for (Chicken c : spot.getWorld().getNearbyEntitiesByType(Chicken.class, spot, 7.0)) {
            if (c.getScoreboardTags().contains(LifeDirector.TAG) || n >= 3) {
                continue;
            }
            n++;
            try {
                c.getPathfinder().moveTo(spot, 1.1);
            } catch (RuntimeException ignored) {
                // a hen that cannot get there stays where it is
            }
        }
    }

    private Job spyglass(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("spyglass", 100);
        at(j, 0, () -> {
            hold(a, "item:SPYGLASS");
            d.turn(a, base, -4f, 4);
        });
        at(j, 8, () -> j.using = attribute(a.id, "use_item", "main_hand"));
        at(j, 20, () -> d.turn(a, base - 25f, -6f, 12));
        at(j, 48, () -> d.turn(a, base + 20f, -3f, 14));
        at(j, 80, () -> {
            attribute(a.id, "use_item", "none");
            j.using = false;
        });
        at(j, 84, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    private Job drink(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("drink", 90);
        at(j, 0, () -> {
            hold(a, "prop:mug");
            d.turn(a, base, 5f, 4);
        });
        at(j, 16, () -> {
            swing(a);
            d.turn(a, base, -35f, 3);
        });
        at(j, 36, () -> d.turn(a, base, 5f, 3));
        at(j, 56, () -> {
            swing(a);
            d.turn(a, base, -35f, 3);
        });
        at(j, 72, () -> d.turn(a, base, 0f, 4));
        return j;
    }

    /** The water carrier draws a bucket at the fountain: down, a splash, up full. */
    private Job draw(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("draw", 90);
        at(j, 0, () -> {
            hold(a, "item:BUCKET");
            d.turn(a, base, 40f, 4);
        });
        at(j, 16, () -> swing(a));
        at(j, 22, () -> {
            sprite(Vfx.Sprite.DROP, front(a, 1.0, 0.5), Vfx.WATER, 4, 0.2, 0.09, up(0.05), 18);
            sprite(Vfx.Sprite.BUBBLE, front(a, 1.0, 0.4), Vfx.WATER, 2, 0.15, 0.06, up(0.02), 16);
        });
        at(j, 34, () -> {
            swing(a);
            hold(a, "item:WATER_BUCKET");
            d.turn(a, base, 10f, 4);
        });
        at(j, 70, () -> d.turn(a, base, 0f, 4));
        return j;
    }

    /** Talks with whoever stands near (at the tavern table, on the bench): murmurs and hands. */
    private Job chat(LifeDirector.Actor a) {
        float base = base(a);
        LifeDirector.Actor other = null;
        double best = 4.5 * 4.5;
        for (LifeDirector.Actor o : d.actors.values()) {
            if (o == a || o.pos == null || o.walking() || !o.pos.getWorld().equals(a.pos.getWorld())) {
                continue;
            }
            double dd = o.pos.distanceSquared(a.pos);
            if (dd < best) {
                best = dd;
                other = o;
            }
        }
        if (other == null) {
            // round islewalk (Robb: no "random" act): nobody to talk with, so no murmuring at the air
            return gaze(a);
        }
        float to = LifeDirector.yawTo(a.pos, other.pos.getX(), other.pos.getZ());
        String voice = VOICES[Math.floorMod(a.id.hashCode(), VOICES.length)];
        if (a.ambient) {
            LifePlan.Cast c = d.plan.cast().get(a.id);
            if (c != null) {
                voice = "npc.talk_" + c.voice();
            }
        }
        final String said = voice;
        Job j = new Job("chat", 160);
        at(j, 0, () -> d.turn(a, to, 0f, 5));
        int[] at = {10, 40, 75, 110, 140};
        for (int i = 0; i < at.length; i++) {
            final int k = i;
            at(j, at[i], () -> {
                sound(a, said, 0.15f, 0.9f + ThreadLocalRandom.current().nextFloat() * 0.3f);
                if (k % 2 == 0) {
                    swing(a);
                }
            });
        }
        at(j, 152, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    /** A tune on the lute: notes rising over the player's head, a strum on every other one. */
    private Job music(LifeDirector.Actor a) {
        float base = base(a);
        float[] tune = TUNES[ThreadLocalRandom.current().nextInt(TUNES.length)];
        Job j = new Job("music", 16 + tune.length * 12);
        at(j, 0, () -> {
            hold(a, "prop:lute");
            d.turn(a, base, 10f, 4);
        });
        for (int i = 0; i < tune.length; i++) {
            final int k = i;
            final float note = tune[i];
            at(j, 8 + i * 12, () -> {
                if (k % 2 == 0) {
                    swing(a);
                }
                sound(a, "npc.talk.guitar", 0.4f, note);
                sprite(Vfx.Sprite.NOTE, head(a).add(0.0, 0.3, 0.0), Vfx.GOLD, 1, 0.25, 0.12, up(0.05), 24);
            });
        }
        at(j, 12 + tune.length * 12, () -> d.turn(a, base, 0f, 4));
        return j;
    }

    private Job polish(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("polish", 96);
        at(j, 0, () -> {
            hold(a, "prop:rag");
            d.turn(a, base, 30f, 4);
        });
        for (int i = 0; i < 5; i++) {
            final int k = i;
            at(j, 10 + i * 12, () -> {
                swing(a);
                d.turn(a, base + (k % 2 == 0 ? 8f : -8f), 30f, 3);
            });
        }
        at(j, 70, () -> sprite(Vfx.Sprite.STAR, front(a, 0.6, 1.0), Vfx.SPARK, 1, 0.05, 0.1, null, 14));
        at(j, 80, () -> d.turn(a, base, 0f, 4));
        return j;
    }

    /**
     * Makes the cog fast at her berth (round islewalk: the lines man mended a net there): the coil in hand, three heaves
     * on the line as it comes in, then down to the bollard at his side and two turns round it.
     */
    private Job makeFast(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("make_fast", 132);
        at(j, 0, () -> {
            hold(a, "prop:rope");
            d.turn(a, base, 12f, 4);
        });
        for (int i = 0; i < 3; i++) {
            final int k = i;
            at(j, 12 + i * 24, () -> {
                swing(a);
                sound(a, "hook.pull", 0.22f, 0.82f + 0.06f * k);
            });
            at(j, 20 + i * 24, () -> d.turn(a, base, 20f, 4));
        }
        at(j, 86, () -> d.turn(a, base + 35f, 55f, 6));
        at(j, 98, () -> {
            swing(a);
            sound(a, "hook.pull", 0.16f, 1.2f);
        });
        at(j, 108, () -> swing(a));
        at(j, 118, () -> d.turn(a, base, 0f, 6));
        return j;
    }

    /**
     * Caulks a seam of the hull: the caulking iron in the left hand on the seam, the mallet in the right; three blows
     * and the iron moves a hand along the seam, four times over (a blow each half second, as a caulker works).
     */
    private Job caulk(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("caulk", 186);
        at(j, 0, () -> {
            hold(a, "prop:mallet");
            ItemStack iron = d.item("prop:caulking_iron");
            LivingNpcService living = d.plugin.getLivingNpcService();
            if (iron != null && living != null) {
                living.setOffHand(a.id, iron);
                j.offhand = true;
            }
            d.turn(a, base - 12f, 32f, 4);
        });
        int t = 14;
        for (int set = 0; set < 4; set++) {
            final float along = base - 12f + set * 8f;
            if (set > 0) {
                at(j, t - 8, () -> d.turn(a, along, 32f, 3));
            }
            for (int k = 0; k < 3; k++) {
                final int kk = k;
                at(j, t, () -> {
                    swing(a);
                    sound(a, "mine.forge_hammer", 0.11f, 1.55f + 0.05f * kk);
                });
                t += 10;
            }
            t += 10;
        }
        at(j, t + 2, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    /** Dresses a timber with the adze: slow, heavy strokes toward its feet, a chip off each, a step along it. */
    private Job adze(LifeDirector.Actor a) {
        float base = base(a);
        Job j = new Job("adze", 134);
        at(j, 0, () -> {
            hold(a, "prop:adze");
            d.turn(a, base, 52f, 5);
        });
        int[] strokes = {14, 32, 50, 82, 100};
        for (int i = 0; i < strokes.length; i++) {
            final int k = i;
            at(j, strokes[i], () -> {
                swing(a);
                sound(a, "weapon.axe_lodge", 0.15f, 1.15f + 0.04f * k);
                Vfx.chips(front(a, 0.8, 0.3), PLANKS, 2, 0.1);
            });
        }
        at(j, 64, () -> d.turn(a, base + 10f, 48f, 6));
        at(j, 116, () -> d.turn(a, base, 0f, 5));
        return j;
    }

    /** Looks about: two slow glances, then back to the post's way. */
    private Job gaze(LifeDirector.Actor a) {
        float base = base(a);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float g1 = base + (float) r.nextDouble(-60, 60);
        float g2 = base + (float) r.nextDouble(-60, 60);
        Job j = new Job("look", 120);
        at(j, 0, () -> d.turn(a, g1, (float) r.nextDouble(-6, 8), 10));
        at(j, 45, () -> d.turn(a, g2, (float) r.nextDouble(-6, 8), 12));
        at(j, 95, () -> d.turn(a, base, 0f, 10));
        return j;
    }

    /* ------------------------------------------------------------------ helpers */

    private static void at(Job j, int tick, Runnable r) {
        j.steps.add(new Step(tick, r));
    }

    /**
     * The way the work at hand is done: toward the thing it is done at (the post's work facing, life.py/acts.py), the
     * post's own facing for everything else. Read while a work is made and while it runs (its sprites).
     */
    private float base(LifeDirector.Actor a) {
        LifePlan.Post p = a.post();
        if (p == null) {
            return a.pos.getYaw();
        }
        String act = making != null ? making : a.job != null ? a.job.act : null;
        return p.workFacing(act);
    }

    /** {@code prop:<name>}, {@code item:<MATERIAL>}, "empty" (nothing) or null (its usual thing). */
    private void hold(LifeDirector.Actor a, String spec) {
        if (spec == null) {
            d.hand(a, d.rest(a), "rest");
            return;
        }
        if ("empty".equals(spec)) {
            d.hand(a, null, "empty");
            return;
        }
        ItemStack item = d.item(spec);
        if (item == null) {
            d.hand(a, d.rest(a), "rest");
        } else {
            d.hand(a, item, spec);
        }
    }

    /** One arm swing (never more than one each 8 ticks: no flailing). */
    void swing(LifeDirector.Actor a) {
        if (d.now - a.swungAt < 8) {
            return;
        }
        a.swungAt = d.now;
        LivingNpcService living = d.plugin.getLivingNpcService();
        if (living != null && !living.swingArm(a.id)) {
            Object npc = living.fancy(a.id);
            if (npc != null) {
                FancyNpcFacade.updateForAll(npc, true);
            }
        }
    }

    private static void sound(LifeDirector.Actor a, String id, float volume, float pitch) {
        Vfx.own(a.pos.clone().add(0.0, 1.2, 0.0), id, volume, pitch);
    }

    private static void sprite(Vfx.Sprite kind, Location at, Color color, int count, double spread, double size,
                               Vector drift, int ticks) {
        Vfx.sprites(kind, at, color, count, spread, size, drift, ticks);
    }

    private static Vector up(double v) {
        return new Vector(0.0, v, 0.0);
    }

    private Location front(LifeDirector.Actor a, double dist, double rise) {
        double r = Math.toRadians(base(a));
        return a.pos.clone().add(-Math.sin(r) * dist, rise, Math.cos(r) * dist);
    }

    /** In front of the right hand, at the height of a counter. */
    private Location hands(LifeDirector.Actor a) {
        double r = Math.toRadians(a.pos.getYaw());
        double fx = -Math.sin(r);
        double fz = Math.cos(r);
        return a.pos.clone().add(fx * 0.45 - fz * 0.3, 1.0, fz * 0.45 + fx * 0.3);
    }

    private static Location head(LifeDirector.Actor a) {
        return a.pos.clone().add(0.0, 2.0, 0.0);
    }

    /**
     * Something set down for a while: an item display (never saved), lying flat ({@code flat}) or standing on its
     * bottom; with a job it goes when the work ends, without one the caller keeps it.
     */
    ItemDisplay show(Job j, ItemStack item, Location at, float yaw, float scale, boolean flat) {
        Location where = at.clone();
        where.setYaw(yaw);
        where.setPitch(0f);
        ItemDisplay e = where.getWorld().spawn(where, ItemDisplay.class, x -> {
            x.setPersistent(false);
            x.addScoreboardTag(LifeDirector.TAG);
            x.setItemStack(item);
            x.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            Quaternionf left = flat ? new Quaternionf().rotateX((float) (Math.PI / 2)) : new Quaternionf();
            x.setTransformation(new Transformation(new Vector3f(), left, new Vector3f(scale, scale, scale),
                    new Quaternionf()));
            x.setViewRange(0.6f);
        });
        if (j != null) {
            j.temp.add(e);
        }
        return e;
    }

    /** A FancyNpcs attribute (use_item) on the NPC, pushed to its viewers. */
    static boolean attribute(String npcId, String name, String value) {
        de.aetherion.quests.AetherionQuests plugin = de.aetherion.quests.AetherionQuests.getInstance();
        LivingNpcService living = plugin == null ? null : plugin.getLivingNpcService();
        Object npc = living == null ? null : living.fancy(npcId);
        if (npc == null) {
            return false;
        }
        try {
            Object api = FancyNpcFacade.plugin();
            Object attributes = api.getClass().getMethod("getAttributeManager").invoke(api);
            Object attr = attributes.getClass()
                    .getMethod("getAttributeByName", EntityType.class, String.class)
                    .invoke(attributes, EntityType.PLAYER, name);
            if (attr == null) {
                return false;
            }
            Object data = FancyNpcFacade.data(npc);
            Class<?> attrClass = Class.forName("de.oliver.fancynpcs.api.NpcAttribute");
            data.getClass().getMethod("addAttribute", attrClass, String.class).invoke(data, attr, value);
            attr.getClass().getMethod("apply", FancyNpcFacade.npcClass(), String.class).invoke(attr, npc, value);
            FancyNpcFacade.updateForAll(npc, false);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return false;
        }
    }
}
