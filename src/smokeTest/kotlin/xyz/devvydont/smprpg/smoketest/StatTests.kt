package xyz.devvydont.smprpg.smoketest

import org.bukkit.Bukkit
import org.bukkit.World
import org.bukkit.attribute.AttributeModifier
import org.bukkit.event.player.PlayerItemConsumeEvent
import org.bukkit.inventory.EquipmentSlot
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.items.blueprints.resources.slayer.drops.UndigestedBrains
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.DifficultyService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.services.SkillService
import xyz.devvydont.smprpg.entity.player.ProfileDifficulty
import xyz.devvydont.smprpg.skills.SkillGlobals
import xyz.devvydont.smprpg.util.persistence.KeyStore

/** Stats come from skills, difficulty, food and gear. A player has the same ones after anything that reloads them. */
class StatTests {

    fun all() = listOf(
        everySourceCounts(),
        keepsStats("changing worlds") { player ->
            visitNether(player)
            player
        },
        keepsStats("dying") { player ->
            player.bukkit.health = 0.0
            player.tick()
            player.respawn()
            player
        },
        keepsStats("rejoining") { player ->
            player.quit()
            TestPlayer.join(player.bukkit.name)
        },
        temporaryBonusesEnd(),
        playersStartWithSomeMana(),
        changingWorldsKeepsMana(),
        dyingCostsMana(),
    )

    private fun everySourceCounts() = SmokeTest("skills, difficulty, food and gear all add stats") {
        val player = join("StatSources")
        val standard = statsOf(player)
        SMPRPG.getService(DifficultyService::class.java).setDifficulty(player.bukkit, ProfileDifficulty.HARD)
        val bare = statsOf(player)
        gainStats(player)
        val skilled = statsOf(player)
        wearGear(player)
        val geared = statsOf(player)
        player.quit()
        expect(bare.getValue(AttributeWrapper.LUCK) > standard.getValue(AttributeWrapper.LUCK)) { "the difficulty adds no luck" }
        expect(skilled.getValue(AttributeWrapper.CRITICAL_CHANCE) > bare.getValue(AttributeWrapper.CRITICAL_CHANCE)) { "skills add nothing" }
        expect(skilled.getValue(AttributeWrapper.INTELLIGENCE) >= bare.getValue(AttributeWrapper.INTELLIGENCE) + EATEN_BRAINS) { "brains add nothing" }
        expect(geared.getValue(AttributeWrapper.DEFENSE) > skilled.getValue(AttributeWrapper.DEFENSE)) { "gear adds nothing" }
    }

    /** Compares every stat with and without gear, because gear must neither be lost nor leave anything behind. */
    private fun keepsStats(cause: String, reload: (TestPlayer) -> TestPlayer) = SmokeTest("$cause doesn't change a player's stats") {
        val player = join("Stats" + cause.substringBefore(' '))
        gainStats(player)
        val withoutGear = statsOf(player)
        wearGear(player)
        val withGear = statsOf(player)

        val reloaded = reload(player)
        yield(SETTLING_TICKS)
        reloaded.tick()
        if (reloaded.bukkit.inventory.getItem(EquipmentSlot.HEAD).isEmpty) {
            expectSame(withoutGear, statsOf(reloaded), "after losing the gear")
            wearGear(reloaded)
        }
        expectSame(withGear, statsOf(reloaded), "with gear")

        reloaded.bukkit.inventory.setHelmet(null)
        reloaded.tick()
        expectSame(withoutGear, statsOf(reloaded), "without gear")
        reloaded.quit()
    }

    private fun temporaryBonusesEnd() = SmokeTest("temporary bonuses don't survive rejoining") {
        val player = join("StatBonus")
        val before = statsOf(player)
        AttributeService.instance.getOrCreateAttribute(player.bukkit, AttributeWrapper.FISHING_SPEED)
            .addModifier(AttributeModifier(KeyStore.FISHING_THUNDERSTORM_BONUS, 1.0, AttributeModifier.Operation.ADD_NUMBER))
        expect(statsOf(player) != before) { "the bonus does nothing" }
        player.quit()
        val rejoined = TestPlayer.join(player.bukkit.name)
        val after = statsOf(rejoined)
        rejoined.quit()
        expectSame(before, after, "after rejoining")
    }

    private fun playersStartWithSomeMana() = SmokeTest("players join with a fifth of their mana") {
        val player = join("StatMana")
        gainStats(player)
        wearGear(player)
        player.quit()
        val rejoined = TestPlayer.join(player.bukkit.name)
        val leveled = leveled(rejoined)
        val mana = leveled.mana
        rejoined.tick()
        val maxMana = leveled.maxMana
        rejoined.quit()
        expectEquals(maxMana / 5, mana, "the mana")
    }

    private fun changingWorldsKeepsMana() = SmokeTest("changing worlds doesn't change a player's mana") {
        val player = join("StatManaWorlds")
        wearGear(player)
        leveled(player).refillMana()
        leveled(player).useMana(1)
        val mana = leveled(player).mana
        visitNether(player)
        val manaInNether = leveled(player).mana
        player.quit()
        expectEquals(mana, manaInNether, "the mana")
    }

    private fun dyingCostsMana() = SmokeTest("players respawn with a fifth of their mana") {
        val player = join("StatManaDeath")
        leveled(player).refillMana()
        player.bukkit.health = 0.0
        player.tick()
        player.respawn()
        val mana = leveled(player).mana
        val maxMana = leveled(player).maxMana
        player.quit()
        expectEquals(maxMana / 5, mana, "the mana")
    }

    private fun visitNether(player: TestPlayer) {
        val nether = Bukkit.getWorlds().first { it.environment == World.Environment.NETHER }
        expect(player.bukkit.teleport(nether.spawnLocation)) { "the player can't go to the Nether" }
    }

    private fun leveled(player: TestPlayer) = SMPRPG.getService(EntityService::class.java).getPlayerInstance(player.bukkit)

    private fun join(name: String) = TestPlayer.join(name).also { it.reset(); it.tick() }

    private fun gainStats(player: TestPlayer) {
        SMPRPG.getService(DifficultyService::class.java).setDifficulty(player.bukkit, ProfileDifficulty.HARD)
        val leveled = leveled(player)
        for (skill in leveled.skills)
            skill.experience = SkillGlobals.getCumulativeExperienceForLevel(SkillGlobals.maxSkillLevel)
        SMPRPG.getService(SkillService::class.java).syncSkillAttributes(leveled)
        repeat(BRAINS) {
            PlayerItemConsumeEvent(player.bukkit, ItemService.generate(CustomItemType.UNDIGESTED_BRAINS), EquipmentSlot.HAND).callEvent()
        }
    }

    private fun wearGear(player: TestPlayer) {
        player.bukkit.inventory.setHelmet(ItemService.generate(CustomItemType.INFERNO_HELMET))
        player.tick()
    }

    /** Leaves out the stats that players get for a moment after they respawn. */
    private fun statsOf(player: TestPlayer): Map<AttributeWrapper, Double> =
        (AttributeWrapper.entries - SHROUDED_STATS).associateWith { AttributeService.instance.getAttribute(player.bukkit, it)?.value ?: 0.0 }

    private fun expectSame(expected: Map<AttributeWrapper, Double>, actual: Map<AttributeWrapper, Double>, moment: String) {
        val changes = expected.filter { (stat, value) -> actual[stat] != value }.map { (stat, value) -> "$stat $value -> ${actual[stat]}" }
        expect(changes.isEmpty()) { "these stats changed $moment: $changes" }
    }

    private companion object {
        val SHROUDED_STATS = setOf(AttributeWrapper.MOVEMENT_SPEED, AttributeWrapper.ABSORPTION)
        const val BRAINS = 2
        const val EATEN_BRAINS = BRAINS * UndigestedBrains.INTELLIGENCE_BONUS
        const val SETTLING_TICKS = 5L
    }
}
