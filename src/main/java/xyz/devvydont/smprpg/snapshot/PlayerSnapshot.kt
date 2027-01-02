package xyz.devvydont.smprpg.snapshot

import com.destroystokyo.paper.profile.PlayerProfile
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.entity.player.ProfileDifficulty
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.skills.SkillInstance
import xyz.devvydont.smprpg.skills.SkillType
import xyz.devvydont.smprpg.util.tasks.PlaytimeTracker

/** What an online player had at one moment. The rules of [EntitySnapshot] apply here too. */
class PlayerSnapshot private constructor(
    /** Their ID, name and skin. */
    val profile: PlayerProfile,
    val entity: EntitySnapshot,
    val difficulty: ProfileDifficulty,
    val skills: List<SkillSnapshot>,
    val averageSkillLevel: Double,
    val mana: Double,
    val balance: Long,
    val playtimeMinutes: Int,
    /** In milliseconds, like [System.currentTimeMillis]. */
    val firstSeen: Long,
    /** One entry per slot, including armor and the off hand. Empty slots are null. */
    val inventory: List<ItemStack?>,
    val enderChest: List<ItemStack?>,
) {

    companion object {

        /** Only works on the main thread. */
        fun of(player: Player): PlayerSnapshot {
            val entity = EntitySnapshot.of(player)
            val leveled = SMPRPG.getService(EntityService::class.java).getPlayerInstance(player)
            return PlayerSnapshot(
                profile = player.playerProfile.clone(),
                entity = entity,
                difficulty = leveled.difficulty,
                skills = leveled.skills.map(::SkillSnapshot),
                averageSkillLevel = leveled.averageSkillLevel,
                mana = leveled.mana,
                balance = SMPRPG.getService(EconomyService::class.java).getMoney(player),
                playtimeMinutes = PlaytimeTracker.getPlaytime(player),
                firstSeen = PlaytimeTracker.getFirstSeen(player),
                inventory = copyOf(player.inventory),
                enderChest = copyOf(player.enderChest),
            )
        }

        private fun copyOf(inventory: Inventory): List<ItemStack?> = inventory.contents.map { it?.clone() }
    }
}

/** One skill of a [PlayerSnapshot]. */
class SkillSnapshot(skill: SkillInstance) {
    val type: SkillType = skill.type
    val level: Int = skill.level

    /** All experience ever earned in this skill. */
    val experience: Int = skill.experience

    /** Experience earned since reaching [level]. */
    val experienceProgress: Int = skill.experienceProgress

    /** Experience that the next level takes in total, counted from [level]. */
    val experienceToLevelUp: Int = skill.nextExperienceThreshold
}
