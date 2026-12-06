package de.aetherion.quests.reward;

public class Reward {

    private final String name;
    private final int amount;


    public Reward(String name, int amount) {
        this.name = name;
        this.amount = amount;
    }


    public String getName() {
        return name;
    }


    public int getAmount() {
        return amount;
    }

    /**
     * The name as a player reads it (Robb 2026-12-06: the Shaft Foreman's offer said "IRON_INGOT"; and the level's
     * points are called EXP everywhere). {@link #getName()} stays the key the reward code matches on.
     */
    public String label() {
        return label(name);
    }

    /** {@code IRON_INGOT} becomes "Iron Ingot", any spelling of the level's points becomes "EXP". */
    public static String label(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String text = raw.trim();
        if (QuestAetherXp.isXpReward(text)) {
            return "EXP";
        }
        boolean id = text.indexOf(' ') < 0 && (text.indexOf('_') >= 0 || text.equals(text.toUpperCase(java.util.Locale.ROOT)));
        if (!id) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length());
        for (String word : text.toLowerCase(java.util.Locale.ROOT).split("_+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length());
        }
        return out.toString();
    }

}
