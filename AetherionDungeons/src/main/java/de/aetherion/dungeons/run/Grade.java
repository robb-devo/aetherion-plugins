package de.aetherion.dungeons.run;

import org.bukkit.configuration.ConfigurationSection;

/**
 * A run's grade from the four things a party can see while it runs: the clock against the floor's par, deaths,
 * secrets found, branch rooms cleared (DESIGN.md section 4). A run collects points for what went wrong; the best
 * grade whose limit the points stay under counts. All numbers from config.yml {@code grade}.
 */
public enum Grade {
    S, A, B, C, D;

    /** The thresholds of config.yml {@code grade}. */
    public record Rules(int overParPerTenth, int perDeath, int perMissedSecret, int perMissedBranch, int limitS,
                        int limitA, int limitB, int limitC) {

        public static Rules of(ConfigurationSection section) {
            return new Rules(section.getInt("over-par-per-tenth"), section.getInt("per-death"),
                    section.getInt("per-missed-secret"), section.getInt("per-missed-branch"),
                    section.getInt("limits.S"), section.getInt("limits.A"), section.getInt("limits.B"),
                    section.getInt("limits.C"));
        }
    }

    /** What a run did. */
    public record Tally(int seconds, int parSeconds, int deaths, int secretsFound, int secrets, int branchesCleared,
                        int branches) {
    }

    public static int points(Tally run, Rules rules) {
        int points = 0;
        if (run.parSeconds() > 0 && run.seconds() > run.parSeconds()) {
            double over = (run.seconds() - run.parSeconds()) / (double) run.parSeconds();
            points += (int) Math.ceil(over * 10.0 - 1e-9) * rules.overParPerTenth();
        }
        points += run.deaths() * rules.perDeath();
        points += Math.max(0, run.secrets() - run.secretsFound()) * rules.perMissedSecret();
        points += Math.max(0, run.branches() - run.branchesCleared()) * rules.perMissedBranch();
        return points;
    }

    public static Grade of(Tally run, Rules rules) {
        int points = points(run, rules);
        if (points <= rules.limitS()) {
            return S;
        }
        if (points <= rules.limitA()) {
            return A;
        }
        if (points <= rules.limitB()) {
            return B;
        }
        if (points <= rules.limitC()) {
            return C;
        }
        return D;
    }

    public boolean atLeast(Grade other) {
        return ordinal() <= other.ordinal();
    }

    public static Grade parse(String name) {
        if (name == null) {
            return null;
        }
        try {
            return valueOf(name.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** m:ss */
    public static String clock(int seconds) {
        int s = Math.max(0, seconds);
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }
}
