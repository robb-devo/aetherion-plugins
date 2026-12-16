package de.aetherion.dungeons.run.mob;

import java.util.Map;

/** A move's numbers from floors.yml ({@code moves.<id>}); a number that is not written reads as 0. */
public record MoveSpec(String id, Map<String, Double> numbers) {

    public double d(String key) {
        Double value = numbers.get(key);
        return value == null ? 0.0 : value;
    }

    public int i(String key) {
        return (int) Math.round(d(key));
    }

    public int cooldown() {
        return Math.max(1, i("cooldown"));
    }

    public int windup() {
        return Math.max(0, i("windup"));
    }

    public double power() {
        return d("power");
    }

    public boolean inRange(double distance) {
        return distance >= d("min-range") && distance <= d("max-range");
    }
}
