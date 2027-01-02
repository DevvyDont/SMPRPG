/**
 * Prints and checks the planned stat curve from docs/power-rating.md. The plugin does not use this curve yet;
 * {@link StatCalculator} still models the live one.
 * Run with: java tools/statcalculator/src/PowerRatingCurve.java
 */
public class PowerRatingCurve {

    private static final int MAX_LEVEL = 100;

    private static final double STARTING_HEALTH = 100;
    /** Growth in health per level at level 1. It falls evenly to {@link #END_GROWTH} at {@link #MAX_LEVEL}, then stays there. */
    private static final double START_GROWTH = 0.085;
    private static final double END_GROWTH = 0.04;

    private static final double SKILL_HP_PER_LEVEL = 14;
    private static final double ARMOR_HP_PER_LEVEL = 20;
    private static final int ARMOR_HP_START_LEVEL = 50;
    private static final double MIN_DEFENSE_PER_LEVEL = 4;
    private static final double DEFENSE_FACTOR = 100;

    private static final double MOB_HITS_TO_KILL_PLAYER = 18;
    private static final double PLAYER_HITS_TO_KILL_MOB = 4;

    private static final int GAP_DEAD_ZONE_LEVELS = 2;
    private static final double GAP_PENALTY_PER_LEVEL = 0.01;
    private static final double GAP_PENALTY_CAP = 0.5;

    private static final double LIVE_GROWTH = 1.0964782;
    private static final int COMPARED_GAP = 10;
    private static final double MAX_ENDGAME_DIFFICULTY = 3;
    private static final int[] SHOWN_LEVELS = {1, 5, 10, 20, 30, 40, 50, 60, 75, 90, 100, 110, 120};
    private static final int[] SHOWN_GAPS = {2, 5, 10, 20, 30, 52};

    static double effectiveHealth(int level) {
        double steps = Math.min(level, MAX_LEVEL) - 1;
        double slowdown = (START_GROWTH - END_GROWTH) / (2 * (MAX_LEVEL - 1));
        double beyondMax = Math.max(0, level - MAX_LEVEL);
        return STARTING_HEALTH * Math.exp(START_GROWTH * steps - slowdown * steps * steps + END_GROWTH * beyondMax);
    }

    static double playerHealth(int level) {
        return STARTING_HEALTH + SKILL_HP_PER_LEVEL * (level - 1)
                + ARMOR_HP_PER_LEVEL * Math.max(0, level - ARMOR_HP_START_LEVEL);
    }

    /** Whatever defense makes up the difference between raw and effective health, with a minimum so early armor matters. */
    static double playerDefense(int level) {
        double needed = DEFENSE_FACTOR * (effectiveHealth(level) / playerHealth(level) - 1);
        return Math.max(MIN_DEFENSE_PER_LEVEL * (level - 1), needed);
    }

    static double gapPenalty(int gap) {
        return Math.min(GAP_PENALTY_CAP, GAP_PENALTY_PER_LEVEL * Math.max(0, gap - GAP_DEAD_ZONE_LEVELS));
    }

    /** How much harder a mob is than an on-level one: the increase in its health times the increase in its damage. */
    static double difficulty(int playerLevel, int mobLevel) {
        double growth = effectiveHealth(mobLevel) / effectiveHealth(playerLevel);
        double penalty = gapPenalty(mobLevel - playerLevel);
        return growth * growth * (1 + penalty) / (1 - penalty);
    }

    private static void check(boolean passed, String description) {
        System.out.println((passed ? "PASS  " : "FAIL  ") + description);
        if (!passed)
            System.exit(1);
    }

    public static void main(String[] args) {
        System.out.println("| Level | Mob health | Mob hit | Player hit needed | Player health | Player defense | 10 levels up |");
        System.out.println("|---|---|---|---|---|---|---|");
        for (int level : SHOWN_LEVELS) {
            double health = effectiveHealth(level);
            System.out.printf("| %d | %,.0f | %,.0f | %,.0f |", level, health, health / MOB_HITS_TO_KILL_PLAYER, health / PLAYER_HITS_TO_KILL_MOB);
            if (level <= MAX_LEVEL)
                System.out.printf(" %,.0f | %,.0f | %.1fx |%n", playerHealth(level), playerDefense(level), difficulty(level, level + COMPARED_GAP));
            else
                System.out.println(" | | |");
        }

        System.out.println("\n| Under by | Dealt | Taken | Total at 10 | Total at 50 | Total at 90 |");
        System.out.println("|---|---|---|---|---|---|");
        for (int gap : SHOWN_GAPS)
            System.out.printf("| %d | %.0f%% | %.0f%% | %.1fx | %.1fx | %.1fx |%n", gap, 100 * (1 - gapPenalty(gap)),
                    100 * (1 + gapPenalty(gap)), difficulty(10, 10 + gap), difficulty(50, 50 + gap), difficulty(90, 90 + gap));

        double liveDifficulty = Math.pow(LIVE_GROWTH, 2 * COMPARED_GAP);
        boolean neverSteeper = true;
        boolean alwaysEasing = true;
        boolean alwaysGrowing = true;
        double largestSurplus = 0;
        for (int level = 1; level <= MAX_LEVEL; level++) {
            neverSteeper &= difficulty(level, level + COMPARED_GAP) <= liveDifficulty;
            double surplus = playerHealth(level) * (1 + playerDefense(level) / DEFENSE_FACTOR) / effectiveHealth(level);
            largestSurplus = Math.max(largestSurplus, surplus);
            if (level == 1)
                continue;
            alwaysEasing &= difficulty(level, level + COMPARED_GAP) <= difficulty(level - 1, level - 1 + COMPARED_GAP);
            alwaysGrowing &= playerHealth(level) > playerHealth(level - 1) && playerDefense(level) > playerDefense(level - 1);
        }

        System.out.printf("%nLive curve, 10 levels up: %.1fx. Largest on-level player surplus: %.2fx.%n", liveDifficulty, largestSurplus);
        check(effectiveHealth(1) == STARTING_HEALTH && playerHealth(1) == STARTING_HEALTH, "level 1 has exactly 100 health");
        check(neverSteeper, "10 levels up is never harder than on the live curve, levels 1-100");
        check(alwaysEasing, "10 levels up gets easier as levels rise");
        check(alwaysGrowing, "player health and defense rise at every level");
        check(difficulty(MAX_LEVEL, MAX_LEVEL + COMPARED_GAP) <= MAX_ENDGAME_DIFFICULTY, "a level 110 raid is at most 3x harder at level 100");
    }
}
