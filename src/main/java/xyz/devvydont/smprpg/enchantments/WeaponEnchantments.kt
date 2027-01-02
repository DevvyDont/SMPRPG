package xyz.devvydont.smprpg.enchantments

import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.inventory.EquipmentSlotGroup
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.damage.DamageStage
import xyz.devvydont.smprpg.entity.MobType
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.services.EntityService
import kotlin.math.max

/** The level of this enchantment on the weapon an entity attacks with, or 0 if the weapon is broken or too advanced for it. */
fun CustomEnchantment.weaponLevel(attacker: Entity?, slots: EquipmentSlotGroup = EquipmentSlotGroup.HAND): Int {
    if (attacker !is LivingEntity || !canUseWeapon(attacker))
        return 0
    return EnchantmentUtil.getHoldingEnchantLevel(enchantment, slots, attacker.equipment)
}

/** Like [weaponLevel], but the same enchantment in both hands doesn't add up. */
fun CustomEnchantment.strongestWeaponLevel(attacker: Entity?): Int =
    max(weaponLevel(attacker, EquipmentSlotGroup.MAINHAND), weaponLevel(attacker, EquipmentSlotGroup.OFFHAND))

/** Increases the damage of a hit by a percentage. */
fun DamageCalculationEvent.boostByEnchantment(percent: Double) =
    multiplyDamage(DamageStage.ENCHANTMENTS, 1 + percent / 100)

/** Increases the damage of a hit if the target is the right type of mob and the weapon has the enchantment. */
fun DamageCalculationEvent.boostAgainst(type: MobType, enchantment: CustomEnchantment, percentPerLevel: (Int) -> Int) {
    val level = enchantment.weaponLevel(dealer)
    if (level <= 0)
        return
    if (type in SMPRPG.getService(EntityService::class.java).getEntityInstance(damaged).mobTypes)
        boostByEnchantment(percentPerLevel(level).toDouble())
}

private fun CustomEnchantment.canUseWeapon(attacker: LivingEntity): Boolean {
    if (attacker !is Player)
        return true
    val leveled = SMPRPG.getService(EntityService::class.java).getPlayerInstance(attacker)
    return isEnchantmentActive(attacker.inventory.itemInMainHand, leveled)
}
