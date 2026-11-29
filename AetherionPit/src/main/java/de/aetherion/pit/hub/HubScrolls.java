package de.aetherion.pit.hub;

import de.aetherion.core.api.TextWidth;
import de.aetherion.pit.hub.fx.HubFx;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLocaleChangeEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The hub's written signs (round 5, 2026-11-28): a parchment scroll hanging in a stand of two slim posts and a
 * cross bar, and small name plaques on a stake. Nothing turns with the player any more: every sign has a fixed
 * direction and carries its text on both sides, one copy per language.
 *
 * <p>A scroll hangs from its top roller. From afar it shows its title only; it unrolls when somebody comes close
 * and rolls back up to the title when everybody has left. It sways a little, like cloth in a light wind.
 */
public final class HubScrolls implements Listener {

    public static final String TAG = "ae_hub_scroll";

    /** Title plus body lines. Plain colours only; the body may use other fonts (runes). */
    public record Text(Component title, List<Component> lines) {
    }

    private static final float TITLE_SCALE = 1.0f;
    private static final float BODY_SCALE = 0.7f;
    private static final float LINE = 0.25f;          // one text line at scale 1, in blocks
    private static final float PX = 0.025f;           // one font pixel at scale 1
    /** From the parchment's inked border to the widest line. */
    private static final float PAD_X = 0.16f;
    /**
     * The parchment's inked border runs 6 of its 64 texels in from each side (gen_hub_props.parchment) and scales
     * with the paper: the text has to stay inside it (2026-11-29, Robb: the German lines ran over it).
     */
    private static final float BORDER = 6f / 64f;
    private static final float PAD_TOP = 0.13f;
    private static final float GAP = 0.07f;
    private static final float PAD_BOTTOM = 0.15f;
    private static final float ROLLER_S = 1.25f;
    private static final float ROLL = 0.047f * ROLLER_S;   // roller radius
    private static final float POST_S = 1.32f;
    private static final float BAR_Y = 2.50f;         // the cross bar above the ground
    private static final float HANG = 0.30f;          // bar axis down to the top roller's axis
    private static final float TEXT_Z = 0.03f;
    private static final int OPEN_TICKS = 14;
    private static final int CLOSE_TICKS = 22;
    private static final double OPEN_RADIUS = 10;
    private static final double CLOSE_RADIUS = 14;

    private final Plugin plugin;
    private final Map<String, Scroll> scrolls = new LinkedHashMap<>();
    private final Map<String, Plaque> plaques = new LinkedHashMap<>();
    private long tick;

    // ------------------------------------------------------------------ the scroll in its stand

    private final class Scroll {
        final Location at;            // on the ground, in the middle between the posts
        final float yaw;              // the front side looks this way
        Text en;
        Text de;
        float width;
        float height;
        float titleH;
        float bodyH;
        ItemDisplay postL;
        ItemDisplay postR;
        ItemDisplay bar;
        ItemDisplay top;
        ItemDisplay paper;
        ItemDisplay bottom;
        /** [language 0 = en, 1 = de][side 0 = front, 1 = back] */
        final TextDisplay[][] titles = new TextDisplay[2][2];
        final TextDisplay[][] bodies = new TextDisplay[2][2];
        boolean open;
        long busyUntil;
        int swaySign = 1;

        Scroll(Location at, float yaw, Text en, Text de) {
            this.at = at.clone();
            this.at.setYaw(0f);
            this.at.setPitch(0f);
            this.yaw = yaw;
            this.en = en;
            this.de = de;
            layout();
        }

        void layout() {
            int titlePx = Math.max(px(en.title()), px(de.title()));
            int bodyPx = 0;
            int lines = Math.max(en.lines().size(), de.lines().size());
            for (Component c : en.lines()) {
                bodyPx = Math.max(bodyPx, px(c));
            }
            for (Component c : de.lines()) {
                bodyPx = Math.max(bodyPx, px(c));
            }
            float tw = titlePx * PX * TITLE_SCALE;
            float bw = bodyPx * PX * BODY_SCALE;
            width = Math.max(1.3f, (Math.max(tw, bw) + 2 * PAD_X) / (1f - 2 * BORDER));
            titleH = LINE * TITLE_SCALE;
            bodyH = lines * LINE * BODY_SCALE;
            height = PAD_TOP + titleH + (lines > 0 ? GAP + bodyH : 0) + PAD_BOTTOM;
        }

        /** how far the scroll is unrolled when nobody is near: just the title */
        float rolled() {
            return Math.min(1f, (PAD_TOP + titleH + 0.07f) / height);
        }

        List<Entity> all() {
            List<Entity> out = new ArrayList<>(List.of());
            for (Entity e : new Entity[]{postL, postR, bar, top, paper, bottom}) {
                out.add(e);
            }
            for (int l = 0; l < 2; l++) {
                for (int s = 0; s < 2; s++) {
                    out.add(titles[l][s]);
                    out.add(bodies[l][s]);
                }
            }
            return out;
        }

        boolean alive() {
            for (Entity e : all()) {
                if (!valid(e)) {
                    return false;
                }
            }
            return true;
        }

        void remove() {
            for (Entity e : all()) {
                if (e != null && e.isValid()) {
                    e.remove();
                }
            }
            postL = postR = bar = top = paper = bottom = null;
            for (int l = 0; l < 2; l++) {
                for (int s = 0; s < 2; s++) {
                    titles[l][s] = null;
                    bodies[l][s] = null;
                }
            }
        }

        void spawn() {
            remove();
            World w = at.getWorld();
            Quaternionf face = HubModels.face(yaw);
            float half = width / 2f + 0.3f;
            postL = model(w, at, HubModels.SCROLL_POST);
            postR = model(w, at, HubModels.SCROLL_POST);
            set(postL, new Vector3f(-half, 0.5f * POST_S, 0).rotate(face), face, new Vector3f(POST_S, POST_S, POST_S), 0, true);
            set(postR, new Vector3f(half, 0.5f * POST_S, 0).rotate(face), face, new Vector3f(POST_S, POST_S, POST_S), 0, true);
            bar = model(w, at, HubModels.SCROLL_BAR);
            set(bar, new Vector3f(0, BAR_Y, 0), face, new Vector3f(half * 2f + 0.16f, 1.15f, 1.15f), 0, true);
            top = model(w, at, HubModels.SCROLL_ROLLER_TOP);
            paper = model(w, at, HubModels.SCROLL_PAPER);
            bottom = model(w, at, HubModels.SCROLL_ROLLER);
            for (int lang = 0; lang < 2; lang++) {
                Text t = lang == 0 ? en : de;
                for (int side = 0; side < 2; side++) {
                    titles[lang][side] = text(w, t.title(), lang == 1);
                    bodies[lang][side] = text(w, joinLines(t.lines()), lang == 1);
                }
            }
            open = false;
            apply(rolled(), false, 0, 0f);
        }

        /**
         * k = how far unrolled (0..1), body = whether the body text shows, sway in degrees about the top roller.
         */
        void apply(float k, boolean body, int duration, float swayDeg) {
            Quaternionf face = HubModels.face(yaw);
            Quaternionf swing = new Quaternionf().rotateX((float) Math.toRadians(swayDeg));
            Quaternionf rot = new Quaternionf(face).mul(swing);
            float axis = BAR_Y - HANG;                      // the top roller's axis
            float h = Math.max(0.03f, height * k);
            Vector3f pivot = new Vector3f(0, axis, 0);
            set(top, pivot, face, new Vector3f(width, ROLLER_S, ROLLER_S), duration, true);
            place(paper, pivot, new Vector3f(0, -ROLL * 0.4f - h / 2f, 0), swing, face, rot, new Vector3f(width, h, 1), duration, true);
            place(bottom, pivot, new Vector3f(0, -ROLL * 0.4f - h - ROLL * 0.7f, 0), swing, face, rot,
                    new Vector3f(width, ROLLER_S, ROLLER_S), duration, true);
            float paperTop = -ROLL * 0.4f;
            float titleBottom = paperTop - (PAD_TOP + titleH) * Math.min(1f, k / Math.max(0.001f, rolled()));
            float bodyBottom = paperTop - (PAD_TOP + titleH + GAP + bodyH) * k;
            float bk = body ? 1f : 0.001f;
            Vector3f ts = new Vector3f(TITLE_SCALE, TITLE_SCALE, TITLE_SCALE);
            Vector3f bs = new Vector3f(BODY_SCALE, BODY_SCALE * bk, BODY_SCALE);
            for (int side = 0; side < 2; side++) {
                float z = side == 0 ? TEXT_Z : -TEXT_Z;
                Quaternionf turn = side == 0 ? new Quaternionf() : new Quaternionf().rotateY((float) Math.PI);
                Quaternionf tr = new Quaternionf(rot).mul(turn);
                for (int lang = 0; lang < 2; lang++) {
                    place(titles[lang][side], pivot, new Vector3f(0, titleBottom, z), swing, face, tr, ts, duration, false);
                    place(bodies[lang][side], pivot, new Vector3f(0, body ? bodyBottom : titleBottom, z), swing, face, tr, bs,
                            duration, false);
                }
            }
        }

        /** a part hanging below the pivot: offset swings about it, then everything turns to the stand's yaw */
        private void place(Display d, Vector3f pivot, Vector3f offset, Quaternionf swing, Quaternionf face, Quaternionf rot,
                           Vector3f scale, int duration, boolean model) {
            Vector3f local = new Vector3f(offset).rotate(swing).add(pivot);
            setRaw(d, local.rotate(face), rot, scale, duration, model);
        }

        private void set(Display d, Vector3f t, Quaternionf rot, Vector3f scale, int duration, boolean model) {
            Vector3f rt = new Vector3f(t);
            if (d == top || d == bar) {
                rt.rotate(rot);
            }
            setRaw(d, rt, rot, scale, duration, model);
        }

        private void setRaw(Display d, Vector3f t, Quaternionf rot, Vector3f scale, int duration, boolean model) {
            if (d == null || !d.isValid()) {
                return;
            }
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(duration);
            d.setTransformation(new Transformation(t, new Quaternionf(rot), scale, model ? HubModels.flip() : new Quaternionf()));
        }

        private TextDisplay text(World w, Component c, boolean germanCopy) {
            TextDisplay display = w.spawn(at, TextDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.addScoreboardTag(TAG);
                d.text(c);
                d.setBillboard(Display.Billboard.FIXED);
                d.setAlignment(TextDisplay.TextAlignment.CENTER);
                d.setLineWidth(1000);
                d.setShadowed(false);
                d.setSeeThrough(false);
                d.setDefaultBackground(false);
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setBrightness(new Display.Brightness(15, 15));
                d.setViewRange(0.7f);
            });
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (HubHolograms.german(player) == germanCopy) {
                    player.showEntity(plugin, display);
                }
            }
            return display;
        }
    }

    // ------------------------------------------------------------------ the name plaque on a stake

    private final class Plaque {
        final Location at;
        final float yaw;
        final Component[] names;      // en, de
        final Component[] hints;
        ItemDisplay board;
        final TextDisplay[][] nameText = new TextDisplay[2][2];
        final TextDisplay[][] hintText = new TextDisplay[2][2];

        Plaque(Location at, float yaw, Component nameEn, Component nameDe, Component hintEn, Component hintDe) {
            this.at = at.clone();
            this.at.setYaw(0f);
            this.at.setPitch(0f);
            this.yaw = yaw;
            this.names = new Component[]{nameEn, nameDe};
            this.hints = new Component[]{hintEn, hintDe};
        }

        boolean alive() {
            if (!valid(board)) {
                return false;
            }
            for (int l = 0; l < 2; l++) {
                for (int s = 0; s < 2; s++) {
                    if (!valid(nameText[l][s]) || !valid(hintText[l][s])) {
                        return false;
                    }
                }
            }
            return true;
        }

        void remove() {
            if (board != null && board.isValid()) {
                board.remove();
            }
            board = null;
            for (int l = 0; l < 2; l++) {
                for (int s = 0; s < 2; s++) {
                    for (TextDisplay[][] set : new TextDisplay[][][]{nameText, hintText}) {
                        if (set[l][s] != null && set[l][s].isValid()) {
                            set[l][s].remove();
                        }
                        set[l][s] = null;
                    }
                }
            }
        }

        void spawn() {
            remove();
            World w = at.getWorld();
            Quaternionf face = HubModels.face(yaw);
            board = model(w, at, HubModels.PLAQUE);
            board.setTransformation(new Transformation(new Vector3f(0, 0.5f, 0), face, new Vector3f(1, 1, 1), HubModels.flip()));
            // the board: 20 x 8 px, its middle 17 px up, faces 0.6 px off the middle plane
            float mid = 17f / 16f;
            float nameS = 0.52f;
            float hintS = 0.36f;
            for (int lang = 0; lang < 2; lang++) {
                int nw = px(names[lang]);
                float ns = Math.min(nameS, 1.12f / Math.max(1f, nw * PX));       // keep long names on the board
                int hw = px(hints[lang]);
                float hs = Math.min(hintS, 1.14f / Math.max(1f, hw * PX));
                for (int side = 0; side < 2; side++) {
                    float z = (side == 0 ? 1 : -1) * (0.6f / 16f + 0.012f);
                    Quaternionf rot = new Quaternionf(face).mul(side == 0 ? new Quaternionf() : new Quaternionf().rotateY((float) Math.PI));
                    nameText[lang][side] = plain(w, names[lang], lang == 1);
                    nameText[lang][side].setTransformation(new Transformation(new Vector3f(0, mid + 0.015f, z).rotate(face), rot,
                            new Vector3f(ns, ns, ns), new Quaternionf()));
                    hintText[lang][side] = plain(w, hints[lang], lang == 1);
                    hintText[lang][side].setTransformation(new Transformation(new Vector3f(0, mid - 0.17f, z).rotate(face), rot,
                            new Vector3f(hs, hs, hs), new Quaternionf()));
                }
            }
        }

        private TextDisplay plain(World w, Component c, boolean germanCopy) {
            TextDisplay display = w.spawn(at, TextDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.addScoreboardTag(TAG);
                d.text(c);
                d.setBillboard(Display.Billboard.FIXED);
                d.setAlignment(TextDisplay.TextAlignment.CENTER);
                d.setLineWidth(1000);
                d.setShadowed(true);
                d.setSeeThrough(false);
                d.setDefaultBackground(false);
                d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                d.setBrightness(new Display.Brightness(15, 15));
                d.setViewRange(0.5f);
            });
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (HubHolograms.german(player) == germanCopy) {
                    player.showEntity(plugin, display);
                }
            }
            return display;
        }
    }

    // ------------------------------------------------------------------ public

    public HubScrolls(Plugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (World world : Bukkit.getWorlds()) {
            for (Entity e : world.getEntities()) {
                if (e.getScoreboardTags().contains(TAG)) {
                    e.remove();
                }
            }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 5L);
    }

    /** A scroll in its stand at {@code at} (ground level, between the posts); {@code at}'s yaw is where its front looks. */
    public void put(String id, Location at, Text en, Text de) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        Scroll old = scrolls.remove(id);
        if (old != null) {
            old.remove();
        }
        scrolls.put(id, new Scroll(at, at.getYaw(), en, de));
    }

    public void plaque(String id, Location at, Component nameEn, Component nameDe, Component hintEn, Component hintDe) {
        if (at == null || at.getWorld() == null) {
            return;
        }
        Plaque old = plaques.remove(id);
        if (old != null) {
            old.remove();
        }
        plaques.put(id, new Plaque(at, at.getYaw(), nameEn, nameDe, hintEn, hintDe));
    }

    public boolean has(String id) {
        return scrolls.containsKey(id);
    }

    public void text(String id, Text en, Text de) {
        Scroll s = scrolls.get(id);
        if (s == null || (s.en.equals(en) && s.de.equals(de))) {
            return;
        }
        float before = s.width;
        s.en = en;
        s.de = de;
        s.layout();
        if (!s.alive()) {
            return;
        }
        if (Math.abs(before - s.width) > 0.01f) {
            s.spawn();                      // the stand has to move its posts: build it again
            return;
        }
        for (int side = 0; side < 2; side++) {
            s.titles[0][side].text(en.title());
            s.bodies[0][side].text(joinLines(en.lines()));
            s.titles[1][side].text(de.title());
            s.bodies[1][side].text(joinLines(de.lines()));
        }
        s.apply(s.open ? 1f : s.rolled(), s.open, 6, 0f);
    }

    public void removeAll() {
        scrolls.values().forEach(Scroll::remove);
        scrolls.clear();
        plaques.values().forEach(Plaque::remove);
        plaques.clear();
    }

    private void tick() {
        tick += 5;
        for (Scroll s : scrolls.values()) {
            World w = s.at.getWorld();
            if (w == null || !w.isChunkLoaded(s.at.getBlockX() >> 4, s.at.getBlockZ() >> 4)) {
                continue;
            }
            if (!s.alive()) {
                s.spawn();
            }
            Location mid = s.at.clone().add(0, 1.6, 0);
            double near = nearest(mid);
            if (!s.open && near < OPEN_RADIUS * OPEN_RADIUS) {
                s.open = true;
                s.busyUntil = tick + OPEN_TICKS + 2;
                s.apply(1f, true, OPEN_TICKS, 0f);
                w.playSound(mid, Sound.ITEM_BOOK_PAGE_TURN, 0.5f, 0.85f);
                HubFx.twinkle(mid, HubFx.GOLD, 2, 0.5);
            } else if (s.open && near > CLOSE_RADIUS * CLOSE_RADIUS) {
                s.open = false;
                s.busyUntil = tick + CLOSE_TICKS + 2;
                s.apply(s.rolled(), false, CLOSE_TICKS, 0f);
            } else if (tick >= s.busyUntil && tick % 60 == 0) {
                s.swaySign = -s.swaySign;
                s.apply(s.open ? 1f : s.rolled(), s.open, 60, 1.4f * s.swaySign);
            }
        }
        if (tick % 40 == 0) {
            for (Plaque p : plaques.values()) {
                World w = p.at.getWorld();
                if (w != null && w.isChunkLoaded(p.at.getBlockX() >> 4, p.at.getBlockZ() >> 4) && !p.alive()) {
                    p.spawn();
                }
            }
        }
    }

    private static double nearest(Location at) {
        double best = Double.MAX_VALUE;
        for (Player p : at.getWorld().getPlayers()) {
            best = Math.min(best, p.getLocation().distanceSquared(at));
        }
        return best;
    }

    private void refresh(Player player) {
        if (!player.isOnline()) {
            return;
        }
        boolean de = HubHolograms.german(player);
        for (Scroll s : scrolls.values()) {
            for (int side = 0; side < 2; side++) {
                show(player, s.titles[0][side], !de);
                show(player, s.bodies[0][side], !de);
                show(player, s.titles[1][side], de);
                show(player, s.bodies[1][side], de);
            }
        }
        for (Plaque p : plaques.values()) {
            for (int side = 0; side < 2; side++) {
                show(player, p.nameText[0][side], !de);
                show(player, p.hintText[0][side], !de);
                show(player, p.nameText[1][side], de);
                show(player, p.hintText[1][side], de);
            }
        }
    }

    private void show(Player player, Entity e, boolean visible) {
        if (!valid(e)) {
            return;
        }
        if (visible) {
            player.showEntity(plugin, e);
        } else {
            player.hideEntity(plugin, e);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> refresh(player), 5L);
    }

    @EventHandler
    public void onLocale(PlayerLocaleChangeEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> refresh(player));
    }

    // ------------------------------------------------------------------ helpers

    private static ItemDisplay model(World w, Location at, int code) {
        return w.spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(TAG);
            d.setItemStack(HubModels.item(code));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBrightness(new Display.Brightness(14, 15));
            d.setViewRange(1.0f);
        });
    }

    private static boolean valid(Entity e) {
        return e != null && e.isValid();
    }

    static Component joinLines(List<Component> lines) {
        Component out = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out = out.append(Component.newline());
            }
            out = out.append(lines.get(i));
        }
        return out;
    }

    /** Pixel width of one line: exact for the default font (Core's table), an estimate for anything else (runes). */
    static int px(Component c) {
        int exact = TextWidth.of(c);
        if (exact != TextWidth.UNKNOWN) {
            return exact;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(c);
        boolean bold = c.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE;
        int best = 0;
        for (String line : plain.split("\n")) {
            int w = 0;
            for (char ch : line.toCharArray()) {
                int cw = TextWidth.advance(ch);
                w += (cw == TextWidth.UNKNOWN ? 6 : cw) + (bold ? 1 : 0);
            }
            best = Math.max(best, w);
        }
        return best;
    }

    /** All scroll ids, for /dev. */
    public List<String> ids() {
        return new ArrayList<>(scrolls.keySet());
    }

    @SuppressWarnings("unused")
    private static TextColor unused() {
        return null;
    }
}
