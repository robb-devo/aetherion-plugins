package de.aetherion.dungeons.run.plan;

import de.aetherion.dungeons.run.pool.Side;

/**
 * Two rooms joined through door mouths that face each other across the gap: room {@code from} leaves through
 * {@code side}, room {@code to} is entered through the opposite side. The corridor piece ({@code corridor}, null
 * when the pool has none) lies with its middle cell at (cx, cz); it runs north-south and is turned once
 * ({@code corridorRot} = 1) for a link that runs east-west.
 */
public record Link(int from, Side side, int to, String corridor, int corridorRot, int cx, int cz, int half) {

    public int minX() {
        return cx - half;
    }

    public int minZ() {
        return cz - half;
    }

    public int maxX() {
        return cx + half;
    }

    public int maxZ() {
        return cz + half;
    }
}
