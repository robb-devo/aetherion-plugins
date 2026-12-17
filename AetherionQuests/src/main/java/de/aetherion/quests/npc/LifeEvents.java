package de.aetherion.quests.npc;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.Vfx;
import de.aetherion.items.AetherionItems;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.talk.TalkUx;
import de.aetherion.quests.ui.QuestNote;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Small things that happen on the island (2026-12-17, Robb: "kleine interaktive ereignisse oder so"): short, rare and
 * optional, each with a clean end, said in the NPCs' own bubbles and our notes (never the chat).
 * <ul>
 *   <li><b>dropped_crate</b>: a crate slips off the dock hand's shoulder; who lifts it (a click) gets his thanks and
 *   a few coins; nobody comes: he heaves it up himself.</li>
 *   <li><b>runaway_hen</b>: a hen gets out at Clucksworth and runs about; who catches it (a click) brings it back;
 *   nobody does: it wanders home on its own.</li>
 *   <li><b>catch_in</b>: at first light the boats are in (a horn), the fishwife calls the catch, people come to look;
 *   a player who comes by gets a cooked fish, once a day.</li>
 *   <li><b>street_song</b>: the busker strikes up a song, people come and stand round; who stays to the end and claps
 *   (a click) gets a share of the hat.</li>
 *   <li><b>crier_news</b>: the crier rings the bell and cries the island's real news: who came ashore today, how many
 *   are about, the weather, the hour.</li>
 * </ul>
 * The plan (life.py) gives each its NPC, post, hours, how often, its spots (where a hen runs, where the crowd stands).
 */
final class LifeEvents implements Listener {

    /** The keeper tag of the runaway hen: listed in AetherionItems' LandAnimals.KEEPERS, so the island lets her live. */
    static final org.bukkit.NamespacedKey HEN_KEY = new org.bukkit.NamespacedKey("aetherionquests", "life_hen");

    /** A reward of the same event at most every 20 minutes for one player. */
    private static final long PAY_GAP_MS = 20L * 60L * 1000L;

    private final LifeDirector d;
    private final Map<String, Long> nextAt = new HashMap<>();
    private final Map<String, Long> doneDay = new HashMap<>();
    private final Map<String, Running> live = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Long>> paid = new HashMap<>();
    private boolean listening;

    LifeEvents(LifeDirector d) {
        this.d = d;
    }

    /* ------------------------------------------------------------------ the loop (every 10 ticks) */

    void tick(int day) {
        if (!listening) {
            Bukkit.getPluginManager().registerEvents(this, d.plugin);
            listening = true;
        }
        long dayNo = d.world.getFullTime() / LifePlan.DAY;
        for (LifePlan.Event e : d.plan.events()) {
            Running run = live.get(e.id());
            if (run != null) {
                run.t += 10;
                boolean going;
                try {
                    going = run.step();
                } catch (RuntimeException ex) {
                    d.plugin.getLogger().fine("NPC event " + e.id() + ": " + ex.getMessage());
                    going = false;
                }
                if (!going) {
                    run.end();
                    live.remove(e.id());
                    nextAt.put(e.id(), d.now + jitter(e.every()));
                }
                continue;
            }
            if (!e.open(day)) {
                continue;
            }
            long next = nextAt.computeIfAbsent(e.id(), k -> d.now + 600 + ThreadLocalRandom.current().nextInt(1800));
            if (d.now < next) {
                continue;
            }
            boolean daily = e.every() >= LifePlan.DAY;
            if (daily && doneDay.getOrDefault(e.id(), -1L) == dayNo) {
                continue;
            }
            LifeDirector.Actor host = d.actors.get(e.actor());
            if (!ready(e, host)) {
                nextAt.put(e.id(), d.now + 200);
                continue;
            }
            d.work.stop(host);
            Running started = begin(e, host);
            if (started == null) {
                nextAt.put(e.id(), d.now + jitter(e.every()));
                continue;
            }
            host.event = e.id();
            live.put(e.id(), started);
            if (daily) {
                doneDay.put(e.id(), dayNo);
            }
        }
    }

    private long jitter(int every) {
        if (every >= LifePlan.DAY) {
            return 1200L;
        }
        return (long) (every * (0.8 + ThreadLocalRandom.current().nextDouble() * 0.4));
    }

    private boolean ready(LifePlan.Event e, LifeDirector.Actor a) {
        if (a == null || a.pos == null || a.walking() || a.event != null || a.frozen || a.locked || a.talkFor != null
                || a.asleep() || a.riding() || a.resumeTo != null) {
            return false;
        }
        if (!e.post().equals(a.at) || (a.job != null && !a.job.leaveable())) {
            return false;
        }
        TalkUx talk = TalkUx.get();
        if (talk != null && talk.isBusy(a.id)) {
            return false;
        }
        double ear = "crier_news".equals(e.id()) || "catch_in".equals(e.id()) ? 24.0 : 16.0;
        return !d.playersNear(a.pos, ear).isEmpty();
    }

    private Running begin(LifePlan.Event e, LifeDirector.Actor host) {
        return switch (e.id()) {
            case "dropped_crate" -> new Crate(e, host);
            case "runaway_hen" -> new Hen(e, host);
            case "catch_in" -> new Catch(e, host);
            case "street_song" -> new Song(e, host);
            case "crier_news" -> new News(e, host);
            default -> null;
        };
    }

    /** A click on an NPC while one of its events runs (the busker's hat); true when the event took it. */
    boolean click(Player player, LifeDirector.Actor a) {
        for (Running r : List.copyOf(live.values())) {
            if (r.clickNpc(player, a)) {
                return true;
            }
        }
        return false;
    }

    /** The NPC is no longer driven (removed, moved by hand): its event ends, it leaves any crowd. */
    void release(LifeDirector.Actor a) {
        for (Map.Entry<String, Running> en : List.copyOf(live.entrySet())) {
            Running r = en.getValue();
            if (r.host == a) {
                r.end();
                live.remove(en.getKey());
            } else if (r.crowd.remove(a)) {
                a.event = null;
                a.eventHome = null;
            }
        }
    }

    void shutdown() {
        for (Running r : List.copyOf(live.values())) {
            try {
                r.end();
            } catch (RuntimeException ignored) {
                // going down anyway
            }
        }
        live.clear();
        if (listening) {
            HandlerList.unregisterAll(this);
            listening = false;
        }
    }

    /* ------------------------------------------------------------------ clicks on what an event put out */

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEntityEvent ev) {
        Entity thing = ev.getRightClicked();
        if (!thing.getScoreboardTags().contains(LifeDirector.TAG)) {
            return;
        }
        ev.setCancelled(true);
        if (ev.getHand() != EquipmentSlot.HAND) {
            return;
        }
        for (Running r : List.copyOf(live.values())) {
            if (r.clickThing(ev.getPlayer(), thing)) {
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onHit(EntityDamageByEntityEvent ev) {
        if (!ev.getEntity().getScoreboardTags().contains(LifeDirector.TAG)) {
            return;
        }
        ev.setCancelled(true);
        if (ev.getDamager() instanceof Player player) {
            for (Running r : List.copyOf(live.values())) {
                if (r.clickThing(player, ev.getEntity())) {
                    return;
                }
            }
        }
    }

    /* ------------------------------------------------------------------ one running event */

    private abstract class Running {
        final LifePlan.Event e;
        final LifeDirector.Actor host;
        /** Ticks since it began (in steps of 10). */
        int t;
        final List<Entity> things = new ArrayList<>();
        final List<LifeDirector.Actor> crowd = new ArrayList<>();
        final Map<LifeDirector.Actor, String> crowdPost = new HashMap<>();
        final List<LifeDirector.Actor> turned = new ArrayList<>();

        Running(LifePlan.Event e, LifeDirector.Actor host) {
            this.e = e;
            this.host = host;
        }

        /** One step (t has grown by 10); false: it is over. */
        abstract boolean step();

        boolean clickNpc(Player player, LifeDirector.Actor a) {
            return false;
        }

        boolean clickThing(Player player, Entity thing) {
            return false;
        }

        void end() {
            for (Entity x : things) {
                if (x.isValid()) {
                    x.remove();
                }
            }
            things.clear();
            releaseCrowd(this);
            for (LifeDirector.Actor o : turned) {
                LifePlan.Post p = o.post();
                if (p != null && o.event == null && !o.walking() && o.job == null) {
                    d.turn(o, p.faces(), 0f, 8);
                }
            }
            turned.clear();
            host.event = null;
            d.hand(host, d.rest(host), "rest");
            LifePlan.Post p = host.post();
            if (p != null) {
                d.turn(host, p.yaw(), 0f, 6);
            }
            host.nextWork = d.now + 120;
        }

        List<Player> near(double r) {
            return d.playersNear(host.pos, r);
        }

        void say(List<Player> ears, String en, String de, int ticks) {
            if (!ears.isEmpty()) {
                d.cast.bark(host, ears, en, de, ticks);
            }
        }

        Location front(double dist, double rise) {
            double r = Math.toRadians(host.pos.getYaw());
            return host.pos.clone().add(-Math.sin(r) * dist, rise, Math.cos(r) * dist);
        }

        void face(Location at, float pitch, int steps) {
            d.turn(host, LifeDirector.yawTo(host.pos, at.getX(), at.getZ()), pitch, steps);
        }
    }

    /* ------------------------------------------------------------------ dropped crate */

    private final class Crate extends Running {
        private ItemDisplay crate;
        private Interaction box;
        private int phase;
        private int waitUntil;
        private int doneAt;

        Crate(LifePlan.Event e, LifeDirector.Actor host) {
            super(e, host);
        }

        @Override
        boolean step() {
            switch (phase) {
                case 0 -> {
                    if (t == 10) {
                        d.hand(host, d.item("prop:crate"), "prop:crate");
                        d.work.swing(host);
                    }
                    if (t >= 30) {
                        drop();
                        phase = 1;
                        waitUntil = t + 600;
                    }
                }
                case 1 -> {
                    if (t >= waitUntil) {
                        say(near(16.0), "Fine. I'll manage on my own.", "Schon gut, ich schaff's allein.", 70);
                        face(crate.getLocation(), 50f, 3);
                        phase = 2;
                        doneAt = t;
                    }
                }
                default -> {
                    if (t == doneAt + 10) {
                        things.forEach(Entity::remove);
                        things.clear();
                        d.hand(host, d.item("prop:crate"), "prop:crate");
                        d.work.swing(host);
                        LifePlan.Post p = host.post();
                        d.turn(host, p == null ? host.pos.getYaw() : p.yaw(), 0f, 5);
                    }
                    return t < doneAt + 60;
                }
            }
            return true;
        }

        private void drop() {
            ItemStack goods = d.item("prop:crate");
            if (goods == null) {
                goods = new ItemStack(Material.BARREL);
            }
            d.hand(host, null, "empty");
            Location from = front(0.6, 1.1);
            Location floor = front(1.2, 0.0);
            double fy = d.floorY(floor.getX(), floor.getZ(), host.pos.getY());
            floor.setY(Double.isNaN(fy) ? host.pos.getY() : fy);
            crate = d.work.show(null, goods, from, host.pos.getYaw() + 25f, 0.6f, false);
            things.add(crate);
            Location rest = floor.clone().add(0.0, 0.3, 0.0);
            rest.setYaw(host.pos.getYaw() + 25f);
            Bukkit.getScheduler().runTaskLater(d.plugin, () -> {
                if (crate.isValid()) {
                    crate.setTeleportDuration(5);
                    crate.teleport(rest);
                }
            }, 2L);
            Bukkit.getScheduler().runTaskLater(d.plugin, () -> {
                Vfx.chips(rest, Material.OAK_PLANKS.createBlockData(), 4, 0.15);
                Vfx.own(rest, "mine.satchel", 0.4f, 0.6f);
            }, 7L);
            box = floor.getWorld().spawn(floor, Interaction.class, i -> {
                i.setPersistent(false);
                i.addScoreboardTag(LifeDirector.TAG);
                i.setInteractionWidth(0.9f);
                i.setInteractionHeight(0.8f);
                i.setResponsive(true);
            });
            things.add(box);
            face(floor, 40f, 4);
            say(near(16.0), "Blast! Would you give me a hand with that?", "Mist! Hilfst du mir mal damit?", 90);
        }

        @Override
        boolean clickThing(Player player, Entity thing) {
            if (thing != box || phase != 1) {
                return false;
            }
            phase = 2;
            doneAt = t;
            if (crate.isValid()) {
                Location up = front(0.5, 1.1);
                up.setYaw(host.pos.getYaw());
                crate.setTeleportDuration(6);
                crate.teleport(up);
            }
            boolean got = pay(player, e.id(), e.reward());
            say(List.of(player), got ? "Thanks, {player}! Here, for your trouble." : "Thanks again, {player}!",
                    got ? "Danke, {player}! Hier, für die Mühe." : "Nochmals danke, {player}!", 90);
            if (got) {
                note(player, BarChrome.Icon.STAR, "A hand at the quay", "Mit angepackt", e.reward());
            }
            return true;
        }
    }

    /* ------------------------------------------------------------------ runaway hen */

    private final class Hen extends Running {
        private Chicken hen;
        private Location home;
        private int phase;
        private int until;
        private int doneAt;
        private int leg;

        Hen(LifePlan.Event e, LifeDirector.Actor host) {
            super(e, host);
        }

        @Override
        boolean step() {
            if (phase == 0) {
                home = e.at() != null ? d.loc(e.at(), 0f) : front(2.0, 0.0);
                hen = home.getWorld().spawn(home, Chicken.class, c -> {
                    c.setPersistent(false);
                    c.addScoreboardTag(LifeDirector.TAG);
                    // a keeper's animal for AetherionItems' LandAnimals (only ours live on the main world)
                    c.getPersistentDataContainer().set(HEN_KEY, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
                    c.setInvulnerable(true);
                    c.setSilent(true);
                    c.setAdult();
                    c.setRemoveWhenFarAway(false);
                    c.setCanPickupItems(false);
                });
                things.add(hen);
                Vfx.own(home, "boss.nugget.panic", 0.35f, 1.3f);
                say(near(20.0), "My hen! She's out again, catch her!", "Mein Huhn! Sie ist schon wieder raus, fang sie!", 90);
                face(home, 0f, 4);
                run();
                phase = 1;
                until = t + 900;
                return true;
            }
            if (hen == null || !hen.isValid()) {
                return phase == 2 && t < doneAt + 40;
            }
            if (phase == 1) {
                if (t % 60 == 0) {
                    run();
                }
                if (t % 120 == 0) {
                    Vfx.own(hen.getLocation(), "boss.nugget.panic", 0.3f, 1.2f + ThreadLocalRandom.current().nextFloat() * 0.3f);
                    Vfx.sprites(Vfx.Sprite.FEATHER, hen.getLocation().add(0.0, 0.4, 0.0), Vfx.PALE, 2, 0.2, 0.1,
                            new Vector(0.0, 0.03, 0.0), 20);
                }
                if (t % 20 == 0) {
                    face(hen.getLocation(), 0f, 3);
                }
                if (t >= until) {
                    phase = 3;
                    doneAt = t;
                    hen.getPathfinder().moveTo(home, 1.0);
                    say(near(20.0), "There she goes, home on her own. Silly bird.",
                            "Da geht sie, ganz von allein heim. Dummes Huhn.", 80);
                }
                return true;
            }
            if (phase == 3) {
                return t < doneAt + 160 && hen.getLocation().distanceSquared(home) > 1.5;
            }
            return t < doneAt + 40;
        }

        private void run() {
            List<LifePlan.Point> spots = e.run();
            if (spots.isEmpty() || hen == null || !hen.isValid()) {
                return;
            }
            leg = (leg + 1 + ThreadLocalRandom.current().nextInt(Math.max(1, spots.size() - 1))) % spots.size();
            hen.getPathfinder().moveTo(d.loc(spots.get(leg), 0f), 1.5);
        }

        @Override
        boolean clickThing(Player player, Entity thing) {
            if (thing != hen || phase != 1) {
                return false;
            }
            Location at = hen.getLocation().add(0.0, 0.4, 0.0);
            hen.remove();
            things.remove(hen);
            Vfx.sprites(Vfx.Sprite.FEATHER, at, Vfx.PALE, 4, 0.3, 0.12, new Vector(0.0, 0.04, 0.0), 24);
            Vfx.sprites(Vfx.Sprite.HEART, at.clone().add(0.0, 0.4, 0.0), Vfx.HEART, 1, 0.1, 0.15, new Vector(0.0, 0.03, 0.0), 24);
            Vfx.own(player, "pet.catch_success", 0.6f, 1.2f);
            boolean got = pay(player, e.id(), e.reward());
            say(List.of(player), "You caught her! Bless you, {player}.", "Du hast sie! Danke dir, {player}.", 90);
            if (got) {
                note(player, BarChrome.Icon.BIRD, "Hen caught", "Huhn gefangen", e.reward());
            }
            phase = 2;
            doneAt = t;
            return true;
        }
    }

    /* ------------------------------------------------------------------ the catch comes in */

    private final class Catch extends Running {
        private final Set<UUID> gifted = new HashSet<>();

        Catch(LifePlan.Event e, LifeDirector.Actor host) {
            super(e, host);
        }

        @Override
        boolean step() {
            if (t == 10) {
                Vfx.own(host.pos.clone().add(0.0, 2.0, 0.0), "hub.horn", 1.4f, 1.0f);
            }
            if (t == 30) {
                d.hand(host, d.item("prop:fish_pair"), "prop:fish_pair");
                d.work.swing(host);
                say(near(24.0), "The catch is in! Fresh from the boats!", "Der Fang ist da! Frisch von den Booten!", 100);
                for (LifePlan.Point p : e.tables()) {
                    Location top = d.loc(p, 0f).add(0.0, 1.03, 0.0);
                    things.add(d.work.show(null, new ItemStack(Material.COD), top, 20f, 0.5f, true));
                    things.add(d.work.show(null, new ItemStack(Material.SALMON), top.clone().add(0.25, 0.01, 0.2), -35f, 0.5f, true));
                }
                gather(this, host.pos, e.crowd(), e.crowdYaw(), 4);
            }
            if (t > 30 && t % 20 == 0) {
                for (Player p : d.playersNear(host.pos, 8.0)) {
                    gift(p);
                }
                if (t % 60 == 0) {
                    d.work.swing(host);
                }
            }
            if (t == 300) {
                say(near(16.0), "Cod, mackerel, a gurnard or two! Who's first?",
                        "Kabeljau, Makrele, ein, zwei Knurrhähne! Wer ist zuerst dran?", 90);
            }
            return t < 600;
        }

        private void gift(Player player) {
            if (gifted.contains(player.getUniqueId()) || player.getInventory().firstEmpty() < 0) {
                return;
            }
            gifted.add(player.getUniqueId());
            if (!payOnce(player, e.id())) {
                return;
            }
            Material m = e.gift() == null ? null : Material.matchMaterial(e.gift());
            player.getInventory().addItem(new ItemStack(m == null || !m.isItem() ? Material.COOKED_COD : m));
            String name = d.cast.name(host);
            say(List.of(player), "Here, {player}, one for your supper!", "Hier, {player}, einer fürs Abendbrot!", 80);
            boolean german = LangPack.german(player);
            QuestNote.show(player, BarChrome.Icon.FISH, "§6" + (german ? "Frischer Fang" : "Fresh catch"),
                    NamedTextColor.GOLD, List.of(german ? "§fEin Fisch von " + name : "§fA fish from " + name), 90);
        }
    }

    /* ------------------------------------------------------------------ the busker's song */

    private final class Song extends Running {
        private final float[] tune = {0.75f, 0.84f, 0.94f, 1.12f, 0.94f, 0.84f, 0.75f, 0.63f, 0.75f, 0.94f,
                1.12f, 1.26f, 1.12f, 0.94f, 0.84f, 0.94f, 0.75f, 0.63f, 0.56f, 0.63f};
        private final Set<UUID> listened = new HashSet<>();
        private final Set<UUID> clapped = new HashSet<>();
        private int hatUntil = -1;
        private int encoreAt = -1;

        Song(LifePlan.Event e, LifeDirector.Actor host) {
            super(e, host);
        }

        @Override
        boolean step() {
            if (t == 10) {
                d.hand(host, d.item("prop:lute"), "prop:lute");
                LifePlan.Post p = host.post();
                d.turn(host, p == null ? host.pos.getYaw() : p.yaw(), 10f, 4);
                gather(this, host.pos, e.crowd(), e.crowdYaw(), 3);
            }
            int k = t / 10 - 3;
            if (k >= 0 && k < tune.length) {
                strum(k, tune[k]);
                if (k == tune.length - 1) {
                    for (Player p : near(10.0)) {
                        listened.add(p.getUniqueId());
                    }
                }
            }
            if (k == tune.length + 1) {
                hatUntil = t + 300;
                List<Player> ears = near(12.0);
                say(ears, "Thank you, thank you! Anyone for the hat?", "Danke, danke! Jemand was für den Hut?", 100);
            }
            if (encoreAt >= 0) {
                int n = (t - encoreAt) / 10;
                if (n >= 0 && n < 5) {
                    strum(n, tune[tune.length - 5 + n] * 1.12f);
                }
            }
            return hatUntil < 0 || t < hatUntil;
        }

        private void strum(int k, float pitch) {
            if (k % 2 == 0) {
                d.work.swing(host);
            }
            Location head = host.pos.clone().add(0.0, 2.2, 0.0);
            Vfx.own(head, "npc.talk.guitar", 0.5f, pitch);
            Vfx.sprites(Vfx.Sprite.NOTE, head, Vfx.GOLD, 1, 0.3, 0.13, new Vector(0.0, 0.05, 0.0), 26);
        }

        @Override
        boolean clickNpc(Player player, LifeDirector.Actor a) {
            if (a != host || hatUntil < 0) {
                return false;
            }
            if (!listened.contains(player.getUniqueId()) || !clapped.add(player.getUniqueId())) {
                say(List.of(player), "Catch the next one from the start, {player}!",
                        "Hör beim nächsten Mal von Anfang an zu, {player}!", 70);
                return true;
            }
            boolean got = pay(player, e.id(), e.reward());
            say(List.of(player), got ? "Ha, a listener! The hat's been kind today, {player}: a share for you."
                            : "Much obliged, {player}! One more, just for you.",
                    got ? "Ha, ein Zuhörer! Der Hut war heute gnädig, {player}: ein Anteil für dich."
                            : "Sehr verbunden, {player}! Noch eins, nur für dich.", 100);
            if (got) {
                note(player, BarChrome.Icon.STAR, "A song by the quay", "Ein Lied am Kai", e.reward());
            }
            encoreAt = t + 10;
            hatUntil = Math.max(hatUntil, t + 80);
            return true;
        }
    }

    /* ------------------------------------------------------------------ the crier's news */

    private final class News extends Running {
        private List<String[]> lines = List.of();

        News(LifePlan.Event e, LifeDirector.Actor host) {
            super(e, host);
        }

        @Override
        boolean step() {
            if (t == 10) {
                d.hand(host, d.item("prop:handbell"), "prop:handbell");
                lines = news();
            }
            if (t == 10 || t == 20 || t == 30) {
                d.work.swing(host);
                Location head = host.pos.clone().add(0.0, 2.1, 0.0);
                Vfx.own(head, "npc.talk.bell", 0.6f, t == 20 ? 1.25f : 1.5f);
                Vfx.sprites(Vfx.Sprite.NOTE, head, Vfx.GOLD, 1, 0.2, 0.12, new Vector(0.0, 0.05, 0.0), 20);
            }
            if (t >= 40 && (t - 40) % 80 == 0) {
                int i = (t - 40) / 80;
                if (i < lines.size()) {
                    if (i == 0) {
                        d.hand(host, d.item("prop:scroll"), "prop:scroll");
                    }
                    d.work.swing(host);
                    say(near(24.0), lines.get(i)[0], lines.get(i)[1], 80);
                }
            }
            return t < 40 + lines.size() * 80 + 10;
        }

        /** The island's real news of this hour. */
        private List<String[]> news() {
            List<String[]> out = new ArrayList<>();
            Player newest = null;
            long dayMs = 24L * 3600L * 1000L;
            long nowMs = System.currentTimeMillis();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (nowMs - p.getFirstPlayed() < dayMs && (newest == null || p.getFirstPlayed() > newest.getFirstPlayed())) {
                    newest = p;
                }
            }
            if (newest != null) {
                out.add(new String[] {"Hear ye! " + newest.getName() + " came ashore today. Make them welcome!",
                        "Hört, hört! " + newest.getName() + " ist heute an Land gekommen. Ein herzliches Willkommen!"});
            }
            int n = d.world.getPlayers().size();
            out.add(n <= 1
                    ? new String[] {"Hear ye! One soul about on Lullvane this hour, and that soul is you!",
                            "Hört, hört! Eine Seele ist gerade auf Lullvane unterwegs, und das bist du!"}
                    : new String[] {"Hear ye! " + n + " souls about on Lullvane this hour!",
                            "Hört, hört! " + n + " Seelen sind gerade auf Lullvane unterwegs!"});
            if (d.world.isThundering()) {
                out.add(new String[] {"Thunder over the bay! Keep off the jetties!", "Gewitter über der Bucht! Runter von den Stegen!"});
            } else if (d.world.hasStorm()) {
                out.add(new String[] {"Rain over the bay. Mind the cobbles!", "Regen über der Bucht. Vorsicht auf dem Pflaster!"});
            } else {
                int hour = (LifePlan.dayTick(d.world.getFullTime()) / 1000 + 6) % 24;
                out.add(new String[] {"It's " + hour + " o'clock, clear skies, and all's well!",
                        "Es ist " + hour + " Uhr, klarer Himmel, und alles ist gut!"});
            }
            return out;
        }
    }

    /* ------------------------------------------------------------------ the crowd */

    /** People near come to look: a few walk to the event's spots (a clear straight line only), the rest turn. */
    private void gather(Running r, Location centre, List<LifePlan.Point> spots, List<Float> yaws, int most) {
        Set<Integer> taken = new HashSet<>();
        for (LifeDirector.Actor o : List.copyOf(d.actors.values())) {
            if (o == r.host || o.pos == null || !o.pos.getWorld().equals(centre.getWorld())) {
                continue;
            }
            double dd = o.pos.distanceSquared(centre);
            if (dd > 16 * 16 || o.walking() || o.event != null || o.at == null || o.frozen || o.locked
                    || o.talkFor != null || o.business || o.asleep() || o.riding() || o.resumeTo != null
                    || (o.job != null && !o.job.leaveable())) {
                continue;
            }
            int best = -1;
            if (r.crowd.size() < most && !o.npc.stay() && dd <= 14 * 14) {
                double bd = Double.MAX_VALUE;
                for (int i = 0; i < spots.size(); i++) {
                    if (taken.contains(i)) {
                        continue;
                    }
                    Location s = d.loc(spots.get(i), 0f);
                    double sd = s.distanceSquared(o.pos);
                    if (sd < bd && clear(o.pos, s)) {
                        bd = sd;
                        best = i;
                    }
                }
            }
            d.work.stop(o);
            if (best < 0) {
                o.nextWork = d.now + 400;
                d.turn(o, LifeDirector.yawTo(o.pos, centre.getX(), centre.getZ()), 0f, 8);
                r.turned.add(o);
                continue;
            }
            taken.add(best);
            o.event = r.e.id();
            r.crowd.add(o);
            r.crowdPost.put(o, o.at);
            o.eventHome = o.pos.clone();
            o.at = null;
            Location spot = d.loc(spots.get(best), best < yaws.size() ? yaws.get(best) : 0f);
            final LifeDirector.Actor who = o;
            d.walk(o, new ArrayList<>(List.of(spot)), List.of(), d.speed(false),
                    () -> d.turn(who, LifeDirector.yawTo(who.pos, centre.getX(), centre.getZ()), 0f, 5));
        }
    }

    private void releaseCrowd(Running r) {
        for (LifeDirector.Actor o : List.copyOf(r.crowd)) {
            String key = r.crowdPost.get(o);
            Location home = o.eventHome;
            o.eventHome = null;
            o.way = null;
            o.arrive = null;
            Runnable back = () -> {
                o.at = key;
                o.event = null;
                LifePlan.Post p = o.npc.post(key);
                if (p != null) {
                    d.turn(o, p.yaw(), 0f, 5);
                }
            };
            if (home != null && o.pos != null && o.pos.distanceSquared(home) > 0.04) {
                d.walk(o, new ArrayList<>(List.of(home)), List.of(), d.speed(false), back);
            } else {
                back.run();
            }
        }
        r.crowd.clear();
        r.crowdPost.clear();
    }

    /** A straight walk without a wall, a ledge, a step too high or one of the island's props on the way. */
    private boolean clear(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len > 14.0 || len < 0.5) {
            return false;
        }
        int n = (int) Math.ceil(len / 0.4);
        double y = from.getY();
        for (int i = 1; i <= n; i++) {
            double fy = d.floorY(from.getX() + dx * i / n, from.getZ() + dz * i / n, y);
            if (Double.isNaN(fy) || Math.abs(fy - y) > 1.05) {
                return false;
            }
            y = fy;
        }
        if (Math.abs(y - to.getY()) > 0.6) {
            return false;
        }
        BoundingBox box = BoundingBox.of(from, to).expand(1.0, 1.5, 1.0);
        for (Entity x : from.getWorld().getNearbyEntities(box,
                x -> x instanceof ItemDisplay && !x.getScoreboardTags().contains(LifeDirector.TAG))) {
            Location l = x.getLocation();
            if (l.getY() < Math.min(from.getY(), to.getY()) - 0.6 || l.getY() > Math.max(from.getY(), to.getY()) + 2.0) {
                continue;
            }
            if (segment(from, to, l) < 0.6) {
                return false;
            }
        }
        return true;
    }

    private static double segment(Location a, Location b, Location p) {
        double vx = b.getX() - a.getX();
        double vz = b.getZ() - a.getZ();
        double wx = p.getX() - a.getX();
        double wz = p.getZ() - a.getZ();
        double l2 = vx * vx + vz * vz;
        double s = l2 <= 0 ? 0 : Math.max(0, Math.min(1, (wx * vx + wz * vz) / l2));
        double cx = a.getX() + vx * s - p.getX();
        double cz = a.getZ() + vz * s - p.getZ();
        return Math.sqrt(cx * cx + cz * cz);
    }

    /* ------------------------------------------------------------------ rewards */

    /** Coins for a hand lent, at most every 20 minutes per event and player. */
    private boolean pay(Player player, String event, int coins) {
        if (coins <= 0) {
            return false;
        }
        Map<String, Long> mine = paid.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
        long nowMs = System.currentTimeMillis();
        Long last = mine.get(event);
        if (last != null && nowMs - last < PAY_GAP_MS) {
            return false;
        }
        AetherionItems items = AetherionItems.getInstance();
        if (items == null || items.getCoins() == null) {
            return false;
        }
        items.getCoins().add(player, coins);
        mine.put(event, nowMs);
        return true;
    }

    /** Once a Minecraft day per player (the catch's fish). */
    private boolean payOnce(Player player, String event) {
        Map<String, Long> mine = paid.computeIfAbsent(player.getUniqueId(), k -> new HashMap<>());
        long dayNo = d.world.getFullTime() / LifePlan.DAY;
        Long last = mine.get(event + "@day");
        if (last != null && last == dayNo) {
            return false;
        }
        mine.put(event + "@day", dayNo);
        return true;
    }

    private void note(Player player, BarChrome.Icon icon, String en, String de, int coins) {
        boolean german = LangPack.german(player);
        QuestNote.show(player, icon, "§6" + (german ? de : en), NamedTextColor.GOLD,
                List.of("§6+" + coins + (german ? " §fMünzen" : " §fcoins")), 90);
        Vfx.own(player, "ui.reward", 0.5f, 1.2f);
    }
}
