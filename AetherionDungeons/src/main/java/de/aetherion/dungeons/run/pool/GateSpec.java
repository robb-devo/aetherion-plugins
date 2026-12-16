package de.aetherion.dungeons.run.pool;

/**
 * A door prop of the pool: the shut door of a sealed mouth ({@code door}) or the gate of a used one ({@code gate},
 * which rises {@code rise} blocks over {@code ticks} ticks to open).
 */
public record GateSpec(int cmd, float scale, float lift, float rise, int ticks) {
}
