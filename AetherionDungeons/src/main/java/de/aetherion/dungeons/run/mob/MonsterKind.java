package de.aetherion.dungeons.run.mob;

import java.util.List;

/**
 * One kind of monster as floors.yml writes it. {@code entity} is the vanilla carrier (silent, bare, never burning),
 * {@code body} the modelled body it is dressed in ({@code mob_<id>}), {@code blows} the blows that kill a player
 * standing on the floor's step, {@code moves} what it does beside its plain blow, in rotation.
 */
public record MonsterKind(String id, String name, Role role, String entity, double health, double blows, double speed,
                          double scale, double knockbackResist, String body, List<String> moves) {

    public enum Role {
        GRUNT("⚔", "§7"), PACK("⚔", "§7"), RANGED("➶", "§7"), BRUTE("☠", "§6"), CASTER("✦", "§d"),
        WARDEN("♛", "§c");

        /** What the kind does, as the overworld's plates show it. */
        public final String icon;
        public final String color;

        Role(String icon, String color) {
            this.icon = icon;
            this.color = color;
        }
    }

    public boolean warden() {
        return role == Role.WARDEN;
    }
}
