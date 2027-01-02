package xyz.devvydont.smprpg.smoketest

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.EntityType
import org.bukkit.entity.LivingEntity
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeCategory
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.gui.player.InterfaceStats
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.skills.SkillType
import xyz.devvydont.smprpg.snapshot.EntitySnapshot
import xyz.devvydont.smprpg.snapshot.PlayerSnapshot

/** Snapshots stay the way they were taken, and the stats menus show one. */
class SnapshotTests {

    fun all() = listOf(
        snapshotsDoNotChange(),
        lookingAddsNoStats(),
        defenseCountsEffects(),
        statsMenusOpen("a player") { TestPlayer.fresh().bukkit },
        statsMenusOpen("a mob") { location -> location.world.spawnEntity(location, EntityType.ZOMBIE) as LivingEntity },
        goingBackRefreshesTheStats(),
        targetsWhoLeftStayGone(),
    )

    private fun snapshotsDoNotChange() = SmokeTest("a snapshot doesn't change with the player") {
        val player = TestPlayer.join("SnapFrozen").also { it.reset(); it.tick() }
        player.bukkit.inventory.setHelmet(ItemService.generate(CustomItemType.INFERNO_HELMET))
        player.bukkit.inventory.setItem(STACK_SLOT, ItemStack.of(Material.STONE, 2))
        player.bukkit.enderChest.setItem(STACK_SLOT, ItemStack.of(Material.DIRT, 2))
        player.bukkit.inventory.setItemInMainHand(ItemStack.of(Material.STICK, 2))
        player.tick()

        val snapshot = PlayerSnapshot.of(player.bukkit)
        val before = describe(snapshot)

        addModifier(player.bukkit, AttributeWrapper.DEFENSE, 100.0)
        addModifier(player.bukkit, AttributeWrapper.HEALTH, 100.0)
        player.bukkit.inventory.setHelmet(null)
        player.bukkit.inventory.getItem(STACK_SLOT)!!.amount = 1
        player.bukkit.enderChest.getItem(STACK_SLOT)!!.amount = 1
        player.bukkit.inventory.itemInMainHand.amount = 1
        val leveled = entityService.getPlayerInstance(player.bukkit)
        leveled.getCombatSkill().experience += 1000
        leveled.refillMana()
        SMPRPG.getService(EconomyService::class.java).addMoney(player.bukkit, 5.0)
        player.tick()

        val after = describe(snapshot)
        val current = describe(PlayerSnapshot.of(player.bukkit))
        player.quit()
        expectEquals(before, after, "the snapshot")
        val unnoticed = before.keys.filter { before[it] == current[it] }
        expect(unnoticed.isEmpty()) { "a new snapshot doesn't show the changed $unnoticed" }
    }

    /** Everything that the test above changes. Items are copied, because shared ones would hide a change. */
    private fun describe(snapshot: PlayerSnapshot): Map<String, Any?> = mapOf(
        "stats" to snapshot.entity.stats.mapValues { (_, stat) -> Triple(stat.baseValue, stat.value, stat.modifiers.toSet()) },
        "defense" to snapshot.entity.defense,
        "health" to snapshot.entity.health,
        "power rating" to snapshot.entity.powerRating,
        "equipment" to snapshot.entity.equipment.mapValues { it.value.clone() },
        "inventory" to snapshot.inventory.map { it?.clone() },
        "ender chest" to snapshot.enderChest.map { it?.clone() },
        "combat experience" to snapshot.skills.first { it.type == SkillType.COMBAT }.experience,
        "mana" to snapshot.mana,
        "balance" to snapshot.balance,
    )

    private fun lookingAddsNoStats() = SmokeTest("a snapshot doesn't give a mob new stats") {
        val zombie = spawnZombie()
        val existing = AttributeWrapper.entries.filter { AttributeService.instance.getAttribute(zombie, it) != null }.toSet()
        val shown = EntitySnapshot.of(zombie).stats.keys
        zombie.remove()
        expectEquals(existing, shown, "the stats")
    }

    private fun defenseCountsEffects() = SmokeTest("a snapshot's defense counts Resistance") {
        val zombie = spawnZombie()
        val before = EntitySnapshot.of(zombie)
        zombie.addPotionEffect(PotionEffect(PotionEffectType.RESISTANCE, PotionEffect.INFINITE_DURATION, 0))
        val after = EntitySnapshot.of(zombie)
        zombie.remove()
        expect(after.defense > before.defense) { "the defense stays ${before.defense}" }
    }

    private fun statsMenusOpen(what: String, target: (Location) -> LivingEntity) = SmokeTest("the stats menus work for $what") {
        val viewer = TestPlayer.fresh()
        val entity = target(viewer.bukkit.location)
        addModifier(entity, AttributeWrapper.DEFENSE, 12.0)
        addModifier(entity, AttributeWrapper.HEALTH, -5.0)
        InterfaceStats(viewer.bukkit, entity).openMenu()
        yield(MENU_TICKS)
        val overview = textOf(viewer.menu.getItem(STATS_SLOT))

        viewer.leftClick(STATS_SLOT)
        yield(MENU_TICKS)
        val categorySlot = FIRST_CATEGORY_SLOT + AttributeCategory.SURVIVABILITY.ordinal
        val category = textOf(viewer.menu.getItem(categorySlot))

        viewer.leftClick(categorySlot)
        yield(MENU_TICKS)
        val details = viewer.menu.contents.filterNotNull().joinToString("\n", transform = ::textOf)

        viewer.reset()
        listOf(AttributeWrapper.DEFENSE, AttributeWrapper.HEALTH).forEach { AttributeService.instance.getAttribute(entity, it)?.removeModifier(MODIFIER_KEY) }
        if (entity != viewer.bukkit)
            entity.remove()

        expect("Effective Health" in overview) { "the overview shows: $overview" }
        expect("Defense: " in category) { "the category shows: $category" }
        expect("+12 " in details) { "the added defense is missing: $details" }
        expect(" -5 " in details) { "the removed health is missing: $details" }
    }

    private fun goingBackRefreshesTheStats() = SmokeTest("going back in the stats menus shows new gear") {
        val viewer = TestPlayer.fresh()
        InterfaceStats(viewer.bukkit, viewer.bukkit).openMenu()
        yield(MENU_TICKS)
        viewer.leftClick(STATS_SLOT)
        yield(MENU_TICKS)
        viewer.bukkit.inventory.setHelmet(ItemService.generate(CustomItemType.INFERNO_HELMET))
        viewer.leftClick(BACK_SLOT)
        yield(MENU_TICKS)
        val shown = viewer.menu.getItem(HELMET_SLOT)
        val worn = viewer.bukkit.inventory.helmet
        viewer.reset()
        expectEquals(worn.type, shown?.type, "the helmet in the menu")
    }

    private fun targetsWhoLeftStayGone() = SmokeTest("viewing the stats of a player who left shows their last ones") {
        val viewer = TestPlayer.fresh()
        val target = TestPlayer.join("SnapLeaver").also { it.reset(); it.tick() }
        target.bukkit.inventory.setHelmet(ItemService.generate(CustomItemType.INFERNO_HELMET))
        val helmet = target.bukkit.inventory.helmet.type
        InterfaceStats(viewer.bukkit, target.bukkit).openMenu()
        yield(MENU_TICKS)
        viewer.leftClick(STATS_SLOT)
        yield(MENU_TICKS)
        target.quit()
        yield(MENU_TICKS)
        viewer.leftClick(BACK_SLOT)
        yield(MENU_TICKS)
        val shown = viewer.menu.getItem(HELMET_SLOT)?.type
        viewer.reset()
        expectEquals(helmet, shown, "the helmet in the menu")
        expect(!entityService.isTracking(target.bukkit)) { "the player who left is tracked again" }
    }

    private fun spawnZombie(): LivingEntity {
        val location = TestPlayer.fresh().bukkit.location
        return location.world.spawnEntity(location, EntityType.ZOMBIE) as LivingEntity
    }

    private fun addModifier(entity: LivingEntity, attribute: AttributeWrapper, amount: Double) =
        AttributeService.instance.getOrCreateAttribute(entity, attribute)
            .addModifier(AttributeModifier(MODIFIER_KEY, amount, AttributeModifier.Operation.ADD_NUMBER))

    private fun textOf(item: ItemStack?): String =
        item?.lore().orEmpty().joinToString("\n", transform = PlainTextComponentSerializer.plainText()::serialize)

    private val entityService get() = SMPRPG.getService(EntityService::class.java)

    private companion object {
        val MODIFIER_KEY = NamespacedKey("smprpg", "snapshot_test")
        const val STACK_SLOT = 10
        const val STATS_SLOT = 20
        const val HELMET_SLOT = 15
        const val FIRST_CATEGORY_SLOT = 10
        const val BACK_SLOT = 22
    }
}
