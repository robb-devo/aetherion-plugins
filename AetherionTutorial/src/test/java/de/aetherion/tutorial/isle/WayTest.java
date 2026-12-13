package de.aetherion.tutorial.isle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The arrows' way over the island's net (Morningbell v2, 2026-12-13): the lessons are walked in a new order, and the
 * way must still be the short one. The trail is the generator's (tools/isle, layout.TRAIL) as of that day, the link
 * is the plugin's own isle/links.json.
 */
class WayTest {

    private static List<List<double[]>> read(String resource, String key) throws Exception {
        try (InputStreamReader in = new InputStreamReader(WayTest.class.getResourceAsStream(resource), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
            JsonArray outer = root.getAsJsonArray(key);
            List<List<double[]>> out = new ArrayList<>();
            boolean flat = outer.size() > 0 && outer.get(0).getAsJsonArray().get(0).isJsonPrimitive();
            if (flat) {
                out.add(points(outer));
            } else {
                for (JsonElement way : outer) {
                    out.add(points(way.getAsJsonArray()));
                }
            }
            return out;
        }
    }

    private static List<double[]> points(JsonArray array) {
        List<double[]> out = new ArrayList<>();
        for (JsonElement point : array) {
            out.add(new double[] {point.getAsJsonArray().get(0).getAsDouble(), point.getAsJsonArray().get(1).getAsDouble()});
        }
        return out;
    }

    private static Way net() throws Exception {
        List<double[]> trail = read("/isle/trail-2026-12-13.json", "trail").get(0);
        return Way.build(trail, read("/isle/links.json", "links"));
    }

    private static double length(Way way, int[] path) {
        double sum = 0.0;
        for (int i = 1; i < path.length; i++) {
            double[] a = way.point(path[i - 1]);
            double[] b = way.point(path[i]);
            sum += Math.hypot(a[0] - b[0], a[1] - b[1]);
        }
        return sum;
    }

    private static boolean passes(Way way, int[] path, double x, double z, double reach) {
        for (int node : path) {
            double[] p = way.point(node);
            if (Math.hypot(p[0] - x, p[1] - z) <= reach) {
                return true;
            }
        }
        return false;
    }

    private static int[] way(Way way, double fx, double fz, double tx, double tz) {
        int[] path = way.path(way.nearest(fx, fz), way.nearest(tx, tz));
        assertNotNull(path, "no way from " + fx + "," + fz + " to " + tx + "," + tz);
        return path;
    }

    @Test
    void hobToThePierTakesTheHarbourRoad() throws Exception {
        Way way = net();
        int[] path = way(way, -9, 48, 26, 84);
        assertTrue(passes(way, path, 31, 62, 2.0), "the harbour road");
        assertTrue(!passes(way, path, 74, 30, 8.0), "not over the Old Watch");
        assertTrue(!passes(way, path, 72, 91, 8.0), "not over the Flat");
        assertTrue(length(way, path) < 110.0, "short: " + length(way, path));
    }

    @Test
    void forgeToHildeSkipsTheSpurs() throws Exception {
        Way way = net();
        int[] path = way(way, 14, 22, 74, 30);
        assertTrue(!passes(way, path, -9, 48, 6.0), "not down Hob's lane");
        assertTrue(!passes(way, path, 51, 22, 3.0), "not up to Wren's fold");
        assertTrue(length(way, path) < 110.0, "short: " + length(way, path));
    }

    @Test
    void graveyardToWrenAndWrenToHob() throws Exception {
        Way way = net();
        int[] down = way(way, 84, 2.5, 51, 22);
        assertTrue(!passes(way, down, 72, 91, 10.0), "not over the Flat");
        int[] across = way(way, 51, 22, -9, 48);
        assertTrue(passes(way, across, 35, 43, 3.0), "through the village square");
        assertTrue(!passes(way, across, 74, 30, 8.0), "not over the Old Watch");
    }

    @Test
    void pierToTheFlatAlongTheShore() throws Exception {
        Way way = net();
        int[] path = way(way, 26, 84, 60, 85);
        assertTrue(passes(way, path, 44, 81, 2.5), "the shore lane");
        assertTrue(!passes(way, path, 35, 43, 6.0), "not up through the village");
    }

    @Test
    void theFirstStretchStaysTheTrail() throws Exception {
        Way way = net();
        List<double[]> trail = read("/isle/trail-2026-12-13.json", "trail").get(0);
        int burr = way.nearest(21, -61);
        int[] path = way.path(0, burr);
        assertNotNull(path);
        // no shortcut on the way down from the Landing: the way is the trail itself, point by point
        for (int i = 0; i < path.length; i++) {
            assertTrue(path[i] == i && path[i] < trail.size(), "the trail's own order at " + i);
        }
    }
}
