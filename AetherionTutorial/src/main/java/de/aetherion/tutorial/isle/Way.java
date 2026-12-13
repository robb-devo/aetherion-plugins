package de.aetherion.tutorial.isle;

import de.aetherion.tutorial.Marks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * The island's ways as one net: the lesson trail and the links that join it (the harbour road).
 *
 * <p>The trail is a single line in the old lesson order, out and back along the spurs to Hob, Wren and the graveyard.
 * Since Morningbell v2 (2026-12-13) the lessons are walked in another order (Hilde right after the sword, the pets
 * after the fighting, Captain Wim before the Flat), so following the line would send a player round every spur and,
 * from Hob's field to the pier, over the Old Watch and the Flat. Here the way is the shortest one over the net: where
 * the trail passes the same ground twice (a spur's way out and back) the two passes are one, and the links add the
 * roads the trail never walked.
 */
final class Way {

    /** Two passes of the trail this close are the same ground ... */
    private static final double MERGE = 2.5;
    /** ... when they lie at least this many points apart along it (a spur's way out and back, not a bend). */
    private static final int MERGE_SPAN = 8;
    /** A link's end meets the trail points this close to it. */
    private static final double JOIN = 3.0;

    private static Way cached;
    private static List<double[]> cachedTrail;
    private static int cachedSize = -1;
    private static int cachedLinks = -1;

    private final List<double[]> nodes = new ArrayList<>();
    private final List<List<Integer>> next = new ArrayList<>();
    private final List<List<Double>> cost = new ArrayList<>();
    /** goal node -> for every node, the neighbour one step closer to the goal (-1: none, or the goal itself) */
    private final Map<Integer, int[]> towards = new HashMap<>();

    private Way() {
    }

    /** The net for this island's marks (built once; rebuilt only if the trail or its links changed). */
    static synchronized Way of(Marks marks) {
        List<double[]> trail = marks.trail();
        int links = marks.links().size();
        if (cached == null || cachedTrail != trail || cachedSize != trail.size() || cachedLinks != links) {
            cached = build(trail, marks.links());
            cachedTrail = trail;
            cachedSize = trail.size();
            cachedLinks = links;
        }
        return cached;
    }

    static Way build(List<double[]> trail, List<List<double[]>> links) {
        Way way = new Way();
        for (double[] point : trail) {
            way.add(point);
        }
        for (int i = 0; i + 1 < trail.size(); i++) {
            way.join(i, i + 1);
        }
        for (int i = 0; i < trail.size(); i++) {
            for (int j = i + MERGE_SPAN; j < trail.size(); j++) {
                if (dist(trail.get(i), trail.get(j)) < MERGE) {
                    way.join(i, j);
                }
            }
        }
        for (List<double[]> link : links) {
            if (link.size() < 2) {
                continue;
            }
            int first = way.nodes.size();
            for (double[] point : link) {
                way.add(point);
            }
            for (int k = first; k + 1 < way.nodes.size(); k++) {
                way.join(k, k + 1);
            }
            way.meet(first, trail.size());
            way.meet(way.nodes.size() - 1, trail.size());
        }
        return way;
    }

    private void add(double[] point) {
        nodes.add(new double[] {point[0], point[1]});
        next.add(new ArrayList<>());
        cost.add(new ArrayList<>());
    }

    private void join(int a, int b) {
        if (a == b) {
            return;
        }
        double d = Math.max(0.01, dist(nodes.get(a), nodes.get(b)));
        next.get(a).add(b);
        cost.get(a).add(d);
        next.get(b).add(a);
        cost.get(b).add(d);
    }

    /** A link's end meets the trail: every trail point within {@link #JOIN}, or at least the nearest. */
    private void meet(int end, int trailSize) {
        double[] at = nodes.get(end);
        int best = -1;
        double bestD = Double.MAX_VALUE;
        boolean met = false;
        for (int i = 0; i < trailSize; i++) {
            double d = dist(at, nodes.get(i));
            if (d < JOIN) {
                join(end, i);
                met = true;
            }
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        if (!met && best >= 0 && bestD < 8.0) {
            join(end, best);
        }
    }

    int size() {
        return nodes.size();
    }

    double[] point(int node) {
        return nodes.get(node);
    }

    /** The node nearest to (x, z). */
    int nearest(double x, double z) {
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < nodes.size(); i++) {
            double d = Math.hypot(nodes.get(i)[0] - x, nodes.get(i)[1] - z);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** The shortest way from {@code from} to {@code goal} as nodes in walking order, or null when none joins them. */
    synchronized int[] path(int from, int goal) {
        int[] step = towards.computeIfAbsent(goal, this::search);
        List<Integer> out = new ArrayList<>();
        int at = from;
        out.add(at);
        while (at != goal) {
            at = step[at];
            if (at < 0 || out.size() > nodes.size()) {
                return null;
            }
            out.add(at);
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Dijkstra from the goal: for every node the neighbour one step closer to it. */
    private int[] search(int goal) {
        int n = nodes.size();
        double[] best = new double[n];
        int[] step = new int[n];
        Arrays.fill(best, Double.MAX_VALUE);
        Arrays.fill(step, -1);
        best[goal] = 0.0;
        PriorityQueue<double[]> open = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
        open.add(new double[] {0.0, goal});
        while (!open.isEmpty()) {
            double[] top = open.poll();
            int u = (int) top[1];
            if (top[0] > best[u]) {
                continue;
            }
            List<Integer> around = next.get(u);
            List<Double> costs = cost.get(u);
            for (int k = 0; k < around.size(); k++) {
                int v = around.get(k);
                double d = best[u] + costs.get(k);
                if (d < best[v] - 1.0e-9) {
                    best[v] = d;
                    step[v] = u;
                    open.add(new double[] {d, v});
                }
            }
        }
        return step;
    }

    private static double dist(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }
}
