package de.aetherion.core.exile;

/**
 * How an Exile gate looks while it opens. AetherionItems' modelled gates ({@code story/ExileGates}) register one;
 * without it the gate is whatever the map has there and {@link ExileDoors} lets people through on its own beat.
 */
public interface ExileGateLook {

    /**
     * Plays the opening of {@code gateId} ({@code crater}, {@code observatory}, {@code theater}, {@code garden}) for
     * everyone near it, closing again by itself.
     *
     * @return ticks until the way stands open (the pass waits that long), or a negative number when this gate has no
     *         modelled look (the pass keeps its old beat)
     */
    int open(String gateId);
}
