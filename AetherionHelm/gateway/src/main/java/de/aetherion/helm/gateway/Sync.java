package de.aetherion.helm.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps Robb's AI chats the same on his PC and his phone, and carries commands from the phone to the Agent running on the
 * PC (start, answer a permission question, stop) and the Agent's events back.
 * <p>
 * No login: the Windows app makes up one session code (8 letters/digits, e.g. K7M2-QX9A) and shows it; the phone types it
 * once. Every code is its own little space (chats, command queue, event ring), kept in data/sync/CODE/. Chats are stored
 * as opaque JSON per kind ("ai", "agent"); the pages merge them by chat id.
 */
public final class Sync {
    private static final Set<String> KINDS = Set.of("ai", "agent");
    private static final int MAX_BLOB = 6_000_000;
    private static final int MAX_EVENTS = 600;
    private static final int MAX_SPACES = 24; // in memory; older ones are dropped (their chats stay on disk)
    /** Same alphabet the Windows app uses: no 0/O, 1/I/L, so a code read off the screen types right. */
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    private final Path dir;
    private final Map<String, Space> spaces = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Space> e) {
            return size() > MAX_SPACES;
        }
    };

    public Sync(Config cfg) {
        this.dir = Path.of(cfg.dataDir).resolve("sync");
    }

    /** "k7m2 qx9a", "K7M2-QX9A" -> "K7M2QX9A"; anything else is refused. */
    static String normalize(String code) {
        if (code == null) return null;
        String c = code.toUpperCase(java.util.Locale.ROOT).replaceAll("[\\s-]", "");
        if (c.length() != 8) return null;
        for (int i = 0; i < c.length(); i++) if (ALPHABET.indexOf(c.charAt(i)) < 0) return null;
        return c;
    }

    /** The space for this session code; throws Fail when there is no code or it has the wrong shape. */
    public Space space(String code) {
        String c = normalize(code);
        if (c == null) throw new Api.Fail(401, "Kein gültiger Code. Den Code zeigt die Bridge auf deinem PC (Seite Agent).");
        synchronized (spaces) {
            return spaces.computeIfAbsent(c, k -> new Space(dir.resolve(k)));
        }
    }

    public static final class Space {
        private final Path dir;
        private final Map<String, String> blobs = new HashMap<>();
        private final Deque<String> cmds = new ArrayDeque<>();
        private final List<long[]> index = new ArrayList<>(); // [seq]
        private final List<String> events = new ArrayList<>();
        private long seq;
        private volatile long hostSeen;
        private volatile boolean hostBusy;

        Space(Path dir) {
            this.dir = dir;
        }

        // ------------------------------------------------------------ chats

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
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("sync-" + k + ".json"), json, StandardCharsets.UTF_8);
            } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger("helm.sync").warn("could not save chats: {}", e.toString());
            }
        }

        // ------------------------------------------------------------ phone -> PC commands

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

        // ------------------------------------------------------------ PC -> phone events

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
}
