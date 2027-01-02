package xyz.devvydont.smprpg.smoketest

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.attribute.Attribute
import org.bukkit.damage.DamageSource
import org.bukkit.damage.DamageType
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Arrow
import org.bukkit.entity.ElderGuardian
import org.bukkit.entity.EnderPearl
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.entity.Shulker
import org.bukkit.entity.Zombie
import org.bukkit.event.EventPriority
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.util.Vector
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.damage.DamageFormulas
import xyz.devvydont.smprpg.damage.projectileDamage
import xyz.devvydont.smprpg.enchantments.definitions.vanilla.overrides.FireProtectionEnchantment
import xyz.devvydont.smprpg.enchantments.definitions.vanilla.overrides.SmiteEnchantment
import xyz.devvydont.smprpg.entity.CustomEntityType
import xyz.devvydont.smprpg.entity.base.BossInstance
import xyz.devvydont.smprpg.events.damage.DamageDealtEvent
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.items.blueprints.sets.warlock.WarlockArmorSet
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.DifficultyService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.services.SpecialEffectService
import xyz.devvydont.smprpg.entity.player.ProfileDifficulty
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Hits real entities and measures the health they lose. Each script runs within one tick, so freshly spawned mobs hang
 * still in the air and nothing else can hit them.
 */
class DamageTests {

    fun all() = listOf(
        vanillaArmorDoesNothing(),
        strengthEnchantmentsAndDefenseMultiply(),
        criticalHitsMultiply(),
        arrowsUseTheDamageTheyWereShotWith(),
        environmentalDamageIgnoresDefense(),
        shulkerShellsOnlyStopAttacks(),
        enderPearlsDealAShareOfHealth(),
        difficultyChangesDamageTaken(),
        playersDealLessDamageToPlayers(),
        absorptionTakesTheHit(),
        implosionsIgnoreEverythingBefore(),
        bossesHaveADamageCap(),
        warlockArmorProtectsFromWarlocks(),
        reactionsOnlyFollowRealHits(),
    )

    private fun vanillaArmorDoesNothing() = SmokeTest("vanilla armor doesn't reduce damage") {
        val target = target()
        target.getAttribute(Attribute.ARMOR)!!.baseValue = FULL_ARMOR
        target.addPotionEffect(PotionEffect(PotionEffectType.FIRE_RESISTANCE, EFFECT_TICKS, 0))
        expectDamage(ATTACK, target.hitBy(attacker()))
    }

    private fun strengthEnchantmentsAndDefenseMultiply() = SmokeTest("strength, enchantments and defense multiply") {
        val target = target(defense = EVEN_DEFENSE)
        val attacker = attacker()
        attacker.addPotionEffect(PotionEffect(PotionEffectType.STRENGTH, EFFECT_TICKS, 0))
        attacker.equipment.setItemInMainHand(item(Material.STICK).apply { addUnsafeEnchantment(Enchantment.SMITE, 1) })

        val smite = 1 + SmiteEnchantment.getPercentageIncrease(1) / 100.0
        expectDamage((ATTACK + VANILLA_STRENGTH) * STRENGTH_ONE * smite / 2, target.hitBy(attacker))
    }

    private fun criticalHitsMultiply() = SmokeTest("critical hits multiply damage") {
        val attacker = attacker()
        set(attacker, AttributeWrapper.CRITICAL_CHANCE, 100.0)
        set(attacker, AttributeWrapper.CRITICAL_DAMAGE, 50.0)
        expect(!attacker.isOnGround) { "the attacker should still be in the air" }
        expectDamage(ATTACK * 1.5 * JUMP_ATTACK, target().hitBy(attacker))
    }

    private fun arrowsUseTheDamageTheyWereShotWith() = SmokeTest("arrows use the damage they were shot with") {
        expectDamage(ATTACK / 2, target(defense = EVEN_DEFENSE).hitBy(attacker(), DamageType.ARROW, arrow(attacker())))
    }

    private fun environmentalDamageIgnoresDefense() = SmokeTest("fire ignores defense but not fire protection") {
        val target = target(defense = EVEN_DEFENSE)
        expectDamage(HEALTH / HALF_HEARTS, target.hitBy(null, DamageType.ON_FIRE))

        target.equipment!!.setHelmet(item(Material.IRON_HELMET).apply { addUnsafeEnchantment(Enchantment.FIRE_PROTECTION, 1) })
        val protection = 1 - FireProtectionEnchantment.getFireResistancePercent(1) / 100.0
        expectDamage(HEALTH / HALF_HEARTS * protection, target.hitBy(null, DamageType.ON_FIRE))
    }

    private fun shulkerShellsOnlyStopAttacks() = SmokeTest("closed shulkers still starve") {
        val shulker = Bukkit.getWorlds().first().spawn(spawnPoint(), Shulker::class.java)
        prepare(shulker)
        val damage = shulker.hitBy(null, DamageType.STARVE)
        shulker.remove()
        expectDamage(HEALTH / HALF_HEARTS, damage)
    }

    private fun enderPearlsDealAShareOfHealth() = SmokeTest("ender pearls deal a share of health") {
        val target = target(defense = EVEN_DEFENSE)
        val pearl = target.world.spawn(target.location, EnderPearl::class.java)
        val damage = target.hitBy(null, DamageType.ENDER_PEARL, pearl)
        pearl.remove()
        expectDamage(HEALTH / HALF_HEARTS * 3, damage)
    }

    private fun difficultyChangesDamageTaken() = SmokeTest("difficulty changes the damage players take") {
        val player = player()
        val difficulties = SMPRPG.getService(DifficultyService::class.java)
        val original = difficulties.getDifficulty(player)
        val taken = ProfileDifficulty.entries.associateWith {
            difficulties.setDifficulty(player, it)
            prepare(player)
            player.hitBy(attacker()) / defenseMultiplier(player)
        }
        difficulties.setDifficulty(player, original)
        for ((difficulty, damage) in taken)
            expectDamage(ATTACK * DifficultyService.getDamageMultiplier(difficulty), damage)
    }

    private fun playersDealLessDamageToPlayers() = SmokeTest("players deal less damage to players") {
        val player = player()
        expectDamage(ATTACK * PVP * defenseMultiplier(player), player.hitBy(player, DamageType.ARROW, arrow(player)))
    }

    private fun absorptionTakesTheHit() = SmokeTest("absorption takes the hit") {
        val target = target()
        target.getAttribute(Attribute.MAX_ABSORPTION)!!.baseValue = ABSORPTION_HALF_HEARTS
        target.absorptionAmount = ABSORPTION_HALF_HEARTS
        val leveled = SMPRPG.getService(EntityService::class.java).getEntityInstance(target)
        val before = leveled.absorptionHealth
        expectDamage(0.0, target.hitBy(attacker()))
        expectDamage(ATTACK, before - leveled.absorptionHealth)
    }

    private fun implosionsIgnoreEverythingBefore() = SmokeTest("implosions ignore the boss's strength") {
        val boss = SMPRPG.getService(EntityService::class.java).spawnCustomEntity(CustomEntityType.SHAMBLING_ABOMINATION_1, spawnPoint())
        val damage = target().hitBy(boss.entity as LivingEntity, DamageType.EXPLOSION)
        boss.entity.remove()
        expectDamage(IMPLOSION, damage)
    }

    private fun bossesHaveADamageCap() = SmokeTest("bosses have a damage cap that counts defense") {
        val world = Bukkit.getWorlds().first()
        val boss = world.spawn(spawnPoint(), ElderGuardian::class.java)
        val leveled = SMPRPG.getService(EntityService::class.java).getEntityInstance(boss)
        expect(leveled is BossInstance<*>) { "an elder guardian is a ${leveled.javaClass.simpleName}" }
        prepare(boss)
        set(boss, AttributeWrapper.DEFENSE, EVEN_DEFENSE)
        val cap = leveled.halfHeartValue
        val attacker = attacker(HUGE_ATTACK)
        val damage = boss.hitBy(attacker)
        boss.remove()
        expectDamage(cap + sqrt(HUGE_ATTACK / 2 - cap), damage)
    }

    private fun warlockArmorProtectsFromWarlocks() = SmokeTest("warlock armor protects against warlocks") {
        val warlock = SMPRPG.getService(EntityService::class.java).spawnCustomEntity(CustomEntityType.ILLAGER_WARLOCK_1, spawnPoint()).entity as LivingEntity
        val target = target()
        val withoutArmor = target.hitBy(warlock, DamageType.MAGIC)
        prepare(target)
        target.equipment!!.setHelmet(ItemService.generate(CustomItemType.WARLOCK_HOOD))
        target.equipment!!.setChestplate(ItemService.generate(CustomItemType.WARLOCK_ROBES))
        val withArmor = target.hitBy(warlock, DamageType.MAGIC)
        warlock.remove()
        expectDamage(withoutArmor * WarlockArmorSet.BOSS_DAMAGE_REDUCTION.pow(2), withArmor)
    }

    private fun reactionsOnlyFollowRealHits() = SmokeTest("cancelled hits cause no reactions") {
        val reactions = mutableListOf<Double>()
        val listener = object : Listener {}
        val plugins = Bukkit.getPluginManager()
        val plugin = SMPRPG.plugin
        plugins.registerEvent(DamageDealtEvent::class.java, listener, EventPriority.NORMAL, { _, event -> reactions += (event as DamageDealtEvent).damage }, plugin)
        target().hitBy(attacker())
        plugins.registerEvent(EntityDamageEvent::class.java, listener, EventPriority.HIGHEST, { _, event -> (event as EntityDamageEvent).isCancelled = true }, plugin)
        val cancelledDamage = target().hitBy(attacker())
        HandlerList.unregisterAll(listener)
        expectDamage(0.0, cancelledDamage)
        expectEquals(listOf(ATTACK), reactions, "the hits with reactions")
    }

    private fun player(): Player {
        val player = TestPlayer.fresh().also { it.finishLoading() }.bukkit
        // Players are shrouded when they join, which blocks all damage until they attack.
        SMPRPG.getService(SpecialEffectService::class.java).removeEffect(player)
        prepare(player)
        set(player, AttributeWrapper.DEFENSE, 0.0)
        return player
    }

    private fun target(defense: Double = 0.0): LivingEntity {
        val target = zombie()
        prepare(target)
        set(target, AttributeWrapper.DEFENSE, defense)
        return target
    }

    private fun prepare(entity: LivingEntity) {
        entity.getAttribute(Attribute.MAX_HEALTH)!!.baseValue = HEALTH
        entity.absorptionAmount = 0.0
        entity.health = entity.getAttribute(Attribute.MAX_HEALTH)!!.value
    }

    private fun attacker(attack: Double = ATTACK): Zombie {
        val attacker = zombie()
        attacker.getAttribute(Attribute.ATTACK_DAMAGE)!!.baseValue = attack
        set(attacker, AttributeWrapper.CRITICAL_CHANCE, 0.0)
        return attacker
    }

    /** Without vanilla's random extras. Taking a weapon away later leaves its strength behind until the next tick. */
    private fun zombie(): Zombie {
        val zombie = Bukkit.getWorlds().first().spawn(spawnPoint(), Zombie::class.java, false) {}
        Bukkit.getScheduler().runTask(SMPRPG.plugin, Runnable { zombie.remove() })
        return zombie
    }

    private fun arrow(shooter: LivingEntity): Arrow {
        val arrow = shooter.world.spawn(spawnPoint(), Arrow::class.java)
        arrow.shooter = shooter
        arrow.velocity = Vector(FULL_ARROW_SPEED, 0.0, 0.0)
        arrow.projectileDamage = ATTACK
        Bukkit.getScheduler().runTask(SMPRPG.plugin, Runnable { arrow.remove() })
        return arrow
    }

    private fun spawnPoint() = Bukkit.getWorlds().first().spawnLocation.add(0.0, SPAWN_HEIGHT, 0.0).also { it.chunk.load() }

    private fun set(entity: LivingEntity, attribute: AttributeWrapper, value: Double) {
        val instance = AttributeService.instance.getOrCreateAttribute(entity, attribute)
        instance.baseValue = value
        instance.save(entity, attribute)
    }

    /** Deals one hit and returns the health it took. The plugin decides the amount, so what we pass shouldn't matter. */
    private fun LivingEntity.hitBy(attacker: LivingEntity?, type: DamageType = DamageType.MOB_ATTACK, direct: Entity? = attacker): Double {
        val source = DamageSource.builder(type)
        if (attacker != null)
            source.withCausingEntity(attacker)
        if (direct != null)
            source.withDirectEntity(direct)
        noDamageTicks = 0
        val before = health
        damage(1.0, source.build())
        return before - health
    }

    /** Players have some defense of their own, even without gear. */
    private fun defenseMultiplier(player: Player): Double {
        val defense = SMPRPG.getService(EntityService::class.java).getPlayerInstance(player).defense
        return DamageFormulas.calculateDefenseDamageMultiplier(defense.toDouble())
    }

    private fun expectDamage(expected: Double, actual: Double) =
        expect(abs(expected - actual) <= maxOf(expected, 1.0) * TOLERANCE) { "the damage should be $expected but was $actual" }

    private companion object {
        const val HEALTH = 1000.0
        const val HALF_HEARTS = 20
        const val ATTACK = 100.0
        const val HUGE_ATTACK = 2_000.0
        const val EVEN_DEFENSE = 100.0
        const val FULL_ARMOR = 20.0
        const val STRENGTH_ONE = 1.3

        /** Vanilla adds this to the attack damage attribute on top of our percentage. */
        const val VANILLA_STRENGTH = 3.0
        const val JUMP_ATTACK = 1.15
        const val PVP = 0.2
        const val IMPLOSION = 500.0
        const val ABSORPTION_HALF_HEARTS = 4.0
        const val FULL_ARROW_SPEED = 3.0
        const val SPAWN_HEIGHT = 20.0
        const val EFFECT_TICKS = 100
        const val TOLERANCE = 0.001
    }
}
