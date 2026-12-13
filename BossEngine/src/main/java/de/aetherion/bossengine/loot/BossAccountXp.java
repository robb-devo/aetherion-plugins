package de.aetherion.bossengine.loot;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Boss wins feed the Aetherion Level (2026-12-13, Robb: "first kill a lot, every repeat a little, not ultra much").
 * Before this the recap showed the vanilla XP of the loot table ("+22,000 XP"), which the XP-bar sync zeroes, so a
 * boss never moved the level. AetherionItems is reached by reflection (soft link, like the other bridges).
 */
final class BossAccountXp {

    /** First win of a boss: 250 .. 500 account XP. */
    static final int FIRST_MIN = 250;
    static final int FIRST_MAX = 500;
    /** Every later win: a fifth of the first one, 50 .. 100. */
    static final int REPEAT_MAX = FIRST_MAX / 5;

    private BossAccountXp() {
    }

    /**
     * Scales the old vanilla {@code experience} of a boss into the first-win amount: a bigger boss pays more, within
     * 250..500, rounded to tens. A boss with no old value (dungeon bosses, heralds) pays the minimum.
     */
    static int firstKill(int legacyExperience) {
        int raw = Math.round(Math.max(0, legacyExperience) / 60.0f);
        int clamped = Math.max(FIRST_MIN, Math.min(FIRST_MAX, raw));
        return (clamped + 5) / 10 * 10;
    }

    static int repeatKill(int legacyExperience) {
        return firstKill(legacyExperience) / 5;
    }

    /**
     * Pays one player for one win and returns the amount (0 when the skills are not reachable).
     * The Codex counts the win at MONITOR when the death event fires, before the loot is paid, so the count is 1 on
     * the first win.
     */
    static int award(Player player, String bossId, int legacyExperience) {
        Plugin items = Bukkit.getPluginManager().getPlugin("AetherionItems");
        if (items == null || !items.isEnabled() || bossId == null) {
            return 0;
        }
        try {
            long wins = 0L;
            Object codex = items.getClass().getMethod("getCodex").invoke(items);
            if (codex != null) {
                Object count = codex.getClass().getMethod("bossKills", Player.class, String.class).invoke(codex, player, bossId);
                wins = count instanceof Number n ? n.longValue() : 0L;
            }
            int amount = wins <= 1L ? firstKill(legacyExperience) : repeatKill(legacyExperience);
            Object skills = items.getClass().getMethod("getSkills").invoke(items);
            skills.getClass().getMethod("addBonusXp", Player.class, long.class).invoke(skills, player, (long) amount);
            return amount;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 0;
        }
    }
}
