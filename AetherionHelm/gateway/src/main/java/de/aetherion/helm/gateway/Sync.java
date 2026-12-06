package de.aetherion.helm.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps Robb's AI chats the same on his PC and his phone, and carries commands from the phone to the Agent running on the
 * PC (start, answer a permission question, stop) and the Agent's events back. The login is one line "user:password" in
 * sync-login.txt in the data folder (never in the repo); without that file everything here answers "not set up".
 * Chats are stored as opaque JSON per kind ("ai", "agent"); the pages merge them by chat id.
 */
public final class Sync {
    private static final Set<String> KINDS = Set.of("ai", "agent");
    private static final int MAX_BLOB = 6_000_000;
    private static final int MAX_EVENTS = 600;

    private final Path dir;
    private final Path loginFile;
    private final Map<String, String> blobs = new HashMap<>();
    private final Deque<String> cmds = new ArrayDeque<>();
    private final List<long[]> index = new ArrayList<>(); // [seq]
    private final List<String> events = new ArrayList<>();
    private long seq;
    private volatile long hostSeen;
    private volatile boolean hostBusy;
    private final Map<String, long[]> fails = new HashMap<>(); // ip -> [count, windowStart]

    public Sync(Config cfg) {
        this.dir = Path.of(cfg.dataDir);
        this.loginFile = dir.resolve("sync-login.txt");
    }

    private String login() {
        try {
            if (!Files.exists(loginFile)) return null;
            String s = Files.readString(loginFile, StandardCharsets.UTF_8).strip();
            return s.contains(":") ? s : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** Throws Fail unless the request carries the right login. */
    public void check(String user, String pass, String ip) {
        String want = login();
        if (want == null) throw new Api.Fail(503, "Der Sync ist auf dem Server noch nicht eingerichtet.");
        synchronized (fails) {
            long[] f = fails.get(ip);
            long now = System.currentTimeMillis();
            if (f != null && now - f[1] > 600_000) f = null;
            if (f != null && f[0] >= 10) throw new Api.Fail(429, "Zu viele falsche Versuche. Warte 10 Minuten.");
        }
        String got = (user == null ? "" : user) + ":" + (pass == null ? "" : pass);
        boolean ok = MessageDigest.isEqual(got.getBytes(StandardCharsets.UTF_8), want.getBytes(StandardCharsets.UTF_8));
        synchronized (fails) {
            if (ok) fails.remove(ip);
            else {
                long now = System.currentTimeMillis();
                long[] f = fails.get(ip);
                if (f == null || now - f[1] > 600_000) fails.put(ip, new long[]{1, now});
                else f[0]++;
            }
        }
        if (!ok) throw new Api.Fail(401, "Name oder Passwort stimmt nicht.");
    }

    // ---------------------------------------------------------------- chats

    private static String kind(String k) {
        if (!KINDS.contains(k)) throw new Api.Fail(404, "Unbekannte Art.");
        return k;
    }

    public synchronized String chats(String k) {
        kind(k);
        String v = blobs.get(k);
        if (v == null) {
            try {
                Path f = dir.resolve("sync-" + k + ".json");
                v = Files.exists(f) ? Files.readString(f, StandardCharsets.UTF_8) : "[]";
            } catch (Exception e) {
                v = "[]";
            }
            blobs.put(k, v);
        }
        return v;
    }

    public synchronized void putChats(String k, String json) {
        kind(k);
        if (json.length() > MAX_BLOB) throw new Api.Fail(413, "Zu viele Chats auf einmal.");
        JsonNode n = Json.read(json);
        if (n == null || !n.isArray()) throw new Api.Fail(400, "Erwarte eine Liste.");
        blobs.put(k, json);
        try {
            Files.writeString(dir.resolve("sync-" + k + ".json"), json, StandardCharsets.UTF_8);
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger("helm.sync").warn("could not save chats: {}", e.toString());
        }
    }

    // ---------------------------------------------------------------- phone -> PC commands

    public void pushCmd(String json) {
        synchronized (cmds) {
            if (cmds.size() >= 50) cmds.pollFirst();
            cmds.addLast(json);
            cmds.notifyAll();
        }
    }

    /** The PC asks for commands; waits up to waitSec for one. Also marks the PC as online. */
    public List<String> takeCmds(int waitSec) throws InterruptedException {
        hostSeen = System.currentTimeMillis();
        long end = System.currentTimeMillis() + waitSec * 1000L;
        synchronized (cmds) {
            while (cmds.isEmpty()) {
                long left = end - System.currentTimeMillis();
                if (left <= 0) break;
                cmds.wait(Math.min(left, 5000));
                hostSeen = System.currentTimeMillis();
            }
            List<String> out = new ArrayList<>(cmds);
            cmds.clear();
            return out;
        }
    }

    // ---------------------------------------------------------------- PC -> phone events

    public void pushEvents(ArrayNode list, boolean busy) {
        hostSeen = System.currentTimeMillis();
        hostBusy = busy;
        synchronized (events) {
            for (JsonNode e : list) {
                seq++;
                ObjectNode o = Json.obj();
                o.put("s", seq);
                o.set("e", e);
                events.add(Json.write(o));
                index.add(new long[]{seq});
                if (events.size() > MAX_EVENTS) {
                    events.remove(0);
                    index.remove(0);
                }
            }
            events.notifyAll();
        }
    }

    public ObjectNode readEvents(long after, int waitSec) throws InterruptedException {
        long end = System.currentTimeMillis() + waitSec * 1000L;
        synchronized (events) {
            while (seq <= after) {
                long left = end - System.currentTimeMillis();
                if (left <= 0) break;
                events.wait(Math.min(left, 5000));
            }
            ObjectNode o = Json.obj();
            ArrayNode a = Json.arr();
            // a phone that is far behind (or after a gateway restart) just gets what is still in the ring
            for (int i = 0; i < events.size(); i++) if (index.get(i)[0] > after) a.add(Json.read(events.get(i)));
            o.set("events", a);
            o.put("seq", seq);
            o.put("hostOnline", System.currentTimeMillis() - hostSeen < 45_000);
            o.put("busy", hostBusy);
            return o;
        }
    }

    public ObjectNode state() {
        ObjectNode o = Json.obj();
        o.put("hostOnline", System.currentTimeMillis() - hostSeen < 45_000);
        o.put("busy", hostBusy);
        o.put("seq", seq);
        return o;
    }
}
