import java.util.Random;
import java.util.stream.IntStream;

/**
 * Works out the weapon damage that the planned balance in docs/power-rating.md needs, and plays out fights with it.
 * The plugin does not use these numbers yet. Critical hits count towards the damage a player is expected to deal.
 * Needs Java 22 or newer. Run with: java tools/statcalculator/src/PowerRatingSimulation.java > tools/statcalculator/POWER_RATING.md
 */
public class PowerRatingSimulation {

    /** What combat level gives, per level. Woodcutting gives as much critical damage as combat does. */
    private record CombatSkill(String name, double strength, double criticalChance, double criticalDamage) {

        /** The average multiplier on a hit, with every skill at this level. */
        double damage(double level) {
            double tiers = criticalChance * level;
            return (1 + strength * level) * (1 + (BASE_CRITICAL_DAMAGE + 2 * criticalDamage * level) * tiers);
        }
    }

    private static final CombatSkill TODAY = new CombatSkill("Today", 0.05, 0.03, 0.01);
    private static final CombatSkill PLANNED = new CombatSkill("Planned", 0.02, 0.01, 0.01);

    private static final double BASE_CRITICAL_DAMAGE = 0.5;
    private static final double JUMP_MULTIPLIER = 1.15;
    /** Players deal this much without a weapon. */
    private static final double FIST_DAMAGE = 5;

    private static final double RATING_PER_LEVEL = 20;
    private static final double GEAR_RATING_PER_LEVEL = 13;
    private static final double WEAPON_RATING_PER_LEVEL = 3;
    private static final double SKILLS = 7;
    private static final double RATING_DAMAGE_DIVISOR = 1000;

    /** The levels of the swords players go through, from ToolStats. */
    private static final int[] SWORD_LEVELS = {2, 3, 4, 5, 6, 7, 10, 11, 12, 13, 15, 18, 24, 30, 40, 45};
    private static final int LAST_EARLY_LEVEL = 10;
    private static final double MIN_EARLY_WEAPON_GROWTH = 1.35;
    private static final double MIN_UPGRADE_PER_LEVEL = 0.025;
    /** Skills may win by this much, because whole numbers hide the first upgrades. */
    private static final double ROUNDING_TOLERANCE = 1.02;

    private static final int TICKS_PER_SECOND = 20;
    private static final double SWORD_SWINGS_PER_SECOND = 1.6;
    private static final int MOB_TICKS_PER_HIT = 20;
    /** Minecraft ignores hits during the first half of a player's 20 ticks. */
    private static final int SHARED_INVULNERABILITY_TICKS = 10;
    private static final int FIGHTS = 4000;
    private static final int[] FIGHT_LEVELS = {1, 5, 10, 25, 50, 75, 100, 110, 120};
    private static final int[] SWARMS = {1, 3, 5};

    /** How much health live bosses have compared to a normal mob of their level: 189x to 300x. */
    private static final double BOSS_HEALTH = 250;
    /** How hard live bosses hit, compared to a normal mob of their level. */
    private static final double WEAKEST_BOSS_DAMAGE = 1.1;
    private static final double STRONGEST_BOSS_DAMAGE = 1.8;
    private static final double BOSS_UPTIME = 0.75;
    private static final double RAID_GROUP = 4;
    private static final double BOSS_SECONDS = 5 * 60;
    private static final double ENRAGE_SECONDS = 2 * 60;
    private static final int[] RAID_LEVELS = {100, 105, 110, 115};

    private static final int SECONDS_PER_KILL = 10;
    private static final int SECONDS_PER_HOUR = 3600;
    private static final int[] PACE_LEVELS = {10, 25, 50, 75, 100};

    static double ratingMultiplier(double rating) {
        return 1 + rating / RATING_DAMAGE_DIVISOR;
    }

    /** The damage a weapon of this level must add, so that an on-level hit deals what the curve expects. */
    static long weaponDamage(CombatSkill skill, int level) {
        double needed = PowerRatingCurve.effectiveHealth(level) / PowerRatingCurve.PLAYER_HITS_TO_KILL_MOB;
        return Math.round(needed / skill.damage(level) / ratingMultiplier(RATING_PER_LEVEL * level) - FIST_DAMAGE);
    }

    /** The average hit of a player whose skills, armor and weapon can have different levels. */
    static double hit(CombatSkill skill, int skillLevel, int armorLevel, int weaponLevel) {
        double rating = SKILLS * skillLevel + (GEAR_RATING_PER_LEVEL - WEAPON_RATING_PER_LEVEL) * armorLevel
                + WEAPON_RATING_PER_LEVEL * weaponLevel;
        return (FIST_DAMAGE + weaponDamage(skill, weaponLevel)) * skill.damage(skillLevel) * ratingMultiplier(rating);
    }

    /** The smallest gain per level from swapping to the next sword. Nothing else about the player changes. */
    static double smallestUpgrade(CombatSkill skill) {
        return IntStream.range(1, SWORD_LEVELS.length).mapToDouble(i -> {
            int from = SWORD_LEVELS[i - 1];
            int to = SWORD_LEVELS[i];
            return Math.pow(hit(skill, from, from, to) / hit(skill, from, from, from), 1.0 / (to - from)) - 1;
        }).min().orElseThrow();
    }

    /** The damage of someone with only skills, compared to someone with only gear, at the level where that is highest. */
    static double skillsAgainstGear(CombatSkill skill) {
        return IntStream.rangeClosed(2, PowerRatingCurve.MAX_LEVEL).mapToDouble(level -> {
            // Only combat and gear count towards the gap.
            double skillsGap = level - (SKILLS * level + GEAR_RATING_PER_LEVEL) / RATING_PER_LEVEL;
            double gearGap = level - GEAR_RATING_PER_LEVEL * level / RATING_PER_LEVEL;
            double skills = hit(skill, level, 1, 1) * (1 - PowerRatingCurve.gapPenalty((int) Math.round(skillsGap)));
            double gear = hit(skill, 0, level, level) * (1 - PowerRatingCurve.gapPenalty((int) Math.round(gearGap)));
            return skills / gear;
        }).max().orElseThrow();
    }

    private static double hitsToKill(int playerLevel, int mobLevel) {
        double dealt = hit(PLANNED, playerLevel, playerLevel, playerLevel) * (1 - PowerRatingCurve.gapPenalty(mobLevel - playerLevel));
        return PowerRatingCurve.effectiveHealth(mobLevel) / dealt;
    }

    private static double hitsToDie(int playerLevel, int mobLevel) {
        double effective = PowerRatingCurve.playerHealth(playerLevel) * (1 + PowerRatingCurve.playerDefense(playerLevel) / PowerRatingCurve.DEFENSE_FACTOR);
        double taken = PowerRatingCurve.effectiveHealth(mobLevel) / PowerRatingCurve.MOB_HITS_TO_KILL_PLAYER * (1 + PowerRatingCurve.gapPenalty(mobLevel - playerLevel));
        return effective / taken;
    }

    /** The share of fights a player wins standing still against mobs that all attack at once, without healing. */
    static double winRate(int playerLevel, int mobLevel, int mobs, boolean sharedInvulnerability) {
        Random random = new Random(1);
        int wins = 0;
        for (int i = 0; i < FIGHTS; i++)
            if (winsFight(playerLevel, mobLevel, mobs, sharedInvulnerability, random))
                wins++;
        return (double) wins / FIGHTS;
    }

    private static boolean winsFight(int playerLevel, int mobLevel, int mobs, boolean sharedInvulnerability, Random random) {
        double criticalChance = PLANNED.criticalChance * playerLevel;
        double criticalMultiplier = 1 + BASE_CRITICAL_DAMAGE + 2 * PLANNED.criticalDamage * playerLevel;
        double averageMultiplier = 1 + criticalChance * (criticalMultiplier - 1);
        double normalHit = 1 / hitsToKill(playerLevel, mobLevel) / averageMultiplier;
        double hitTaken = 1 / hitsToDie(playerLevel, mobLevel);

        int[] nextAttack = IntStream.range(0, mobs).map(ignored -> random.nextInt(MOB_TICKS_PER_HIT)).toArray();
        double playerHealth = 1;
        double mobHealth = 1;
        int defeated = 0;
        double nextSwing = 0;
        int protectedUntil = 0;
        for (int tick = 0; ; tick++) {
            if (tick >= nextSwing) {
                nextSwing += TICKS_PER_SECOND / SWORD_SWINGS_PER_SECOND;
                mobHealth -= random.nextDouble() < criticalChance ? normalHit * criticalMultiplier : normalHit;
                if (mobHealth <= 0) {
                    mobHealth = 1;
                    defeated++;
                }
                if (defeated == mobs)
                    return true;
            }
            for (int mob = defeated; mob < mobs; mob++) {
                if (tick < nextAttack[mob])
                    continue;
                nextAttack[mob] += MOB_TICKS_PER_HIT;
                if (sharedInvulnerability && tick < protectedUntil)
                    continue;
                protectedUntil = tick + SHARED_INVULNERABILITY_TICKS;
                playerHealth -= hitTaken;
                if (playerHealth <= 0)
                    return false;
            }
        }
    }

    /** How long a group of level 100 players needs to defeat a boss. */
    static double raidSeconds(int bossLevel, double players) {
        return BOSS_HEALTH * hitsToKill(PowerRatingCurve.MAX_LEVEL, bossLevel) / (SWORD_SWINGS_PER_SECOND * BOSS_UPTIME * players);
    }

    /** The same cost as SkillGlobals, without its rounding. */
    private static double experienceForLevel(int level) {
        return Math.pow(level + 1, 3) + 92;
    }

    private static double killsToReach(int level) {
        return IntStream.rangeClosed(1, level).mapToDouble(reached -> experienceForLevel(reached) / (2.0 * Math.max(1, reached - 1))).sum();
    }

    private static void printWeapons() {
        System.out.println("## Sword damage\n\n| Level | Today's combat skill | Planned | Upgrade over the last one |\n|---|---|---|---|");
        for (int i = 0; i < SWORD_LEVELS.length; i++) {
            int level = SWORD_LEVELS[i];
            int previous = SWORD_LEVELS[Math.max(0, i - 1)];
            System.out.printf("| %d | %d | %d | %+.0f%% |%n", level, weaponDamage(TODAY, level), weaponDamage(PLANNED, level),
                    100 * (hit(PLANNED, previous, previous, level) / hit(PLANNED, previous, previous, previous) - 1));
        }
        for (int level : new int[]{60, 75, 100})
            System.out.printf("| %d | %d | %d | |%n", level, weaponDamage(TODAY, level), weaponDamage(PLANNED, level));
    }

    private static void printSkills() {
        System.out.println("\n## Combat skill\n\n| | Damage at 10 | Damage at 100 | Weapon growth, 1 to 10 | Smallest upgrade per level | Only skills, compared to only gear |\n|---|---|---|---|---|---|");
        for (CombatSkill skill : new CombatSkill[]{TODAY, PLANNED})
            System.out.printf("| %s | %.1fx | %.1fx | %.2fx | %.1f%% | %.2fx |%n", skill.name, skill.damage(10), skill.damage(100),
                    weaponGrowth(skill), 100 * smallestUpgrade(skill), skillsAgainstGear(skill));
    }

    private static double weaponGrowth(CombatSkill skill) {
        return (FIST_DAMAGE + weaponDamage(skill, LAST_EARLY_LEVEL)) / (FIST_DAMAGE + weaponDamage(skill, 1));
    }

    private static void printFights() {
        System.out.println("\n## Fights\n\nPlayers stop at level 100. Hits are averages, and the last columns are the share of fights won without moving or healing.\n");
        System.out.println("| Mob | Player | Hits to kill | With jump attacks | Hits to die | vs 1 | vs 3 | vs 5 | vs 5, shared invulnerability |\n|---|---|---|---|---|---|---|---|---|");
        for (int mob : FIGHT_LEVELS) {
            int player = Math.min(mob, PowerRatingCurve.MAX_LEVEL);
            double average = 1 + PLANNED.criticalChance * player * (BASE_CRITICAL_DAMAGE + 2 * PLANNED.criticalDamage * player);
            double jump = (1 + BASE_CRITICAL_DAMAGE + 2 * PLANNED.criticalDamage * player) * JUMP_MULTIPLIER;
            System.out.printf("| %d | %d | %.1f | %.1f | %.1f |", mob, player, hitsToKill(player, mob), hitsToKill(player, mob) * average / jump, hitsToDie(player, mob));
            for (int mobs : SWARMS)
                System.out.printf(" %.0f%% |", 100 * winRate(player, mob, mobs, false));
            System.out.printf(" %.0f%% |%n", 100 * winRate(player, mob, 5, true));
        }
    }

    private static void printRaids() {
        System.out.printf("%n## Raid boss at level 100%n%nThe boss has %.0fx the health of a normal mob, like live ones, and players attack %.0f%% of the time. It enrages after %.0f:00 and dooms everyone after %.0f:00. "
                        + "The limit on single hits, 5%% of its health, is far out of reach.%n%n",
                BOSS_HEALTH, 100 * BOSS_UPTIME, BOSS_SECONDS / 60, (BOSS_SECONDS + ENRAGE_SECONDS) / 60);
        System.out.println("| Boss level | Health | 1 player | 4 players | Boss hits to kill a player |\n|---|---|---|---|---|");
        for (int level : RAID_LEVELS)
            System.out.printf("| %d | %.1fM | %s | %s | %.0f to %.0f |%n", level, BOSS_HEALTH * PowerRatingCurve.effectiveHealth(level) / 1e6,
                    time(raidSeconds(level, 1)), time(raidSeconds(level, RAID_GROUP)),
                    hitsToDie(PowerRatingCurve.MAX_LEVEL, level) / STRONGEST_BOSS_DAMAGE, hitsToDie(PowerRatingCurve.MAX_LEVEL, level) / WEAKEST_BOSS_DAMAGE);
    }

    private static String time(double seconds) {
        return "%d:%02d".formatted((int) seconds / 60, (int) seconds % 60);
    }

    private static void printPace() {
        System.out.printf("%n## Skill pace%n%nAssumes one on-level kill every %d seconds. The last column is what other skills must earn to keep up with combat.%n%n", SECONDS_PER_KILL);
        System.out.println("| Level | Kills to get here | Hours | XP per hour |\n|---|---|---|---|");
        for (int level : PACE_LEVELS)
            System.out.printf("| %d | %,.0f | %,.0f | %,d |%n", level, killsToReach(level), killsToReach(level) * SECONDS_PER_KILL / SECONDS_PER_HOUR,
                    2 * level * SECONDS_PER_HOUR / SECONDS_PER_KILL);
    }

    private static void check(boolean passed, String description) {
        System.out.println((passed ? "- PASS: " : "- FAIL: ") + description);
        if (!passed)
            System.exit(1);
    }

    private static void printChecks() {
        System.out.println("\n## Checks\n");
        check(weaponGrowth(PLANNED) >= MIN_EARLY_WEAPON_GROWTH, "weapons carry a real share of early damage growth");
        check(smallestUpgrade(PLANNED) >= MIN_UPGRADE_PER_LEVEL, "every sword up to level 45 adds at least 2.5% damage per level");
        check(skillsAgainstGear(PLANNED) <= ROUNDING_TOLERANCE, "skills alone never beat gear alone by more than 2%");
        check(IntStream.rangeClosed(1, PowerRatingCurve.MAX_LEVEL).allMatch(level -> Math.abs(hitsToKill(level, level) - 4) < 0.15), "an on-level mob takes 4 average hits at every level");
        check(IntStream.rangeClosed(1, PowerRatingCurve.MAX_LEVEL).allMatch(level -> hitsToDie(level, level) >= 17.9), "an on-level mob needs at least 18 hits at every level");
        check(raidSeconds(110, RAID_GROUP) <= BOSS_SECONDS + ENRAGE_SECONDS, "four level 100 players deal enough damage to defeat a level 110 boss in time");
        check(raidSeconds(110, 1) > BOSS_SECONDS + ENRAGE_SECONDS, "one level 100 player doesn't");
    }

    public static void main(String[] args) {
        System.out.println("# Power rating simulation\n\nPrinted by `PowerRatingSimulation.java`. Don't edit. Only swords are covered, without strength or critical damage from armor.\n");
        printWeapons();
        printSkills();
        printFights();
        printRaids();
        printPace();
        printChecks();
    }
}
