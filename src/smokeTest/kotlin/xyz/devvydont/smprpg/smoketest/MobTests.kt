package xyz.devvydont.smprpg.smoketest

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeInstance
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.Entity
import org.bukkit.entity.EntityType
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Mob
import org.bukkit.entity.Wolf
import org.bukkit.entity.Zombie
import org.bukkit.entity.ZombieVillager
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityTargetEvent
import org.bukkit.event.entity.EntityTargetLivingEntityEvent
import org.bukkit.event.server.ServerCommandEvent
import org.bukkit.persistence.PersistentDataType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.entity.CustomEntityType
import xyz.devvydont.smprpg.entity.MobEventDispatcher
import xyz.devvydont.smprpg.entity.MobType
import xyz.devvydont.smprpg.entity.base.VanillaEntity
import xyz.devvydont.smprpg.entity.slayer.shambling.ShamblingAbominationBrutal
import xyz.devvydont.smprpg.entity.spawning.SpawnableEntity
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService
import java.util.UUID

/** Mobs are only set up from scratch when they spawn. Loading one again brings it back the way it was. */
class MobTests {

    fun all() = listOf(
        everyMobCanSpawn(),
        slayerBossesAreNeverZombieLeaders(),
        levelsKeepTheShareOfHealth(),
        mobsAreOnlySetUpOnce(),
        staysTheSame("a vanilla mob") { spawn(EntityType.ZOMBIE, it) },
        staysTheSame("an armed mob") { location ->
            spawn(EntityType.ZOMBIE, location).also {
                it.equipment!!.setItemInMainHand(ItemService.generate(Material.IRON_SHOVEL))
                letTick(it)
                val strength = it.getAttribute(Attribute.ATTACK_DAMAGE)!!
                expect(strength.value > strength.baseValue) { "the shovel adds no strength" }
            }
        },
        staysTheSame("a skeleton") { spawn(EntityType.SKELETON, it) },
        staysTheSame("a custom mob") { spawn(CustomEntityType.UNDEAD_ARCHER, it) },
        staysTheSame("a mob in armor that adds health", healthPercentage = FULL_PERCENTAGE) { location ->
            spawn(EntityType.ZOMBIE, location).also {
                it.equipment!!.setChestplate(ItemService.generate(CustomItemType.INFERNO_CHESTPLATE))
                letTick(it)
                expect(maxHealthOf(it).value > maxHealthOf(it).baseValue) { "the armor adds no health" }
                expect((defenseOf(it) ?: 0.0) > 0.0) { "the armor adds no defense" }
            }
        },
        staysTheSame("a boss", level = null) { spawn(CustomEntityType.SHAMBLING_ABOMINATION_1, it) },
        staysTheSame("a pet whose owner is offline") { location ->
            spawn(EntityType.WOLF, location).also { (it as Wolf).owner = Bukkit.getOfflinePlayer(UUID.randomUUID()) }
        },
        gearCountsAfterAChunkWasInactive(),
        removedMobsHaveNoStats(),
        castleDwellersKeepTheirLooks(),
        moreMobsDoNotMeanMoreListeners(),
        mobsReactToTheirOwnEvents(),
        brokenMobsDoNotKeepEventsFromOthers(),
    )

    fun preparation() = listOf(
        SmokeTest("prepare hurt mobs for the restart") {
            val location = arena(RESTART_CHUNK)
            for (mob in listOf(spawn(EntityType.ZOMBIE, location), spawn(CustomEntityType.UNDEAD_ARCHER, location))) {
                mob.addScoreboardTag(RESTART_TAG)
                service.getEntityInstance(mob).level = UNUSUAL_LEVEL
                hurt(mob)
            }
        }
    )

    fun afterRestart() = listOf(
        SmokeTest("hurt mobs keep their level and health through a restart") {
            val chunk = arena(RESTART_CHUNK).chunk
            waitUntil("the mobs load") { chunk.entities.count { RESTART_TAG in it.scoreboardTags } == 2 }
            yield(SETTLING_TICKS)
            for (mob in chunk.entities.filter { RESTART_TAG in it.scoreboardTags }.map { it as LivingEntity }) {
                expectEquals(UNUSUAL_LEVEL, service.getEntityInstance(mob).level, "the level of ${mob.type}")
                expectEquals(HURT_PERCENTAGE, percentageOf(mob), "the health percentage of ${mob.type}")
            }
        }
    )

    /** Leaves out the ender dragon, because removing it starts its death. */
    private fun everyMobCanSpawn() = SmokeTest("every mob is tracked and has full health when it spawns") {
        val vanilla = EntityType.entries.filter { it.isAlive && it.isSpawnable && it != EntityType.ENDER_DRAGON }.map(SpawnableEntity::of)
        val custom = CustomEntityType.entries.filter { it.Type.isAlive && it.Type != EntityType.ENDER_DRAGON }.map(SpawnableEntity::of)
        expect(vanilla.isNotEmpty() && custom.isNotEmpty()) { "there are ${vanilla.size} vanilla and ${custom.size} custom mobs" }
        val problems = (vanilla + custom).mapNotNull { mob -> problemWith(mob)?.let { "${mob.toKey()}: $it" } }
        expect(problems.isEmpty()) { "${problems.size} mobs have a problem: $problems" }
    }

    private fun problemWith(type: SpawnableEntity): String? {
        val location = arena(SPAWN_CHUNK)
        try {
            val wrapper = type.spawn(service, location, 0) ?: return "did not spawn"
            val mob = wrapper.entity as LivingEntity
            return when {
                !service.isTracking(mob) -> "is not tracked"
                wrapper.javaClass == VanillaEntity::class.java && mob.type !in WITHOUT_CLASS -> "does not use its own class"
                percentageOf(mob) != FULL_PERCENTAGE -> "has ${percentageOf(mob)}% health"
                wrapper.mobTypes.toSet().size != wrapper.mobTypes.size -> "has duplicate types ${wrapper.mobTypes}"
                else -> null
            }
        } catch (failure: Exception) { // Any of the mob classes could fail in its own way.
            return failure.toString()
        } finally {
            location.chunk.entities.forEach(Entity::remove)
        }
    }

    /** Vanilla gives some zombies several times more health. */
    private fun slayerBossesAreNeverZombieLeaders() = SmokeTest("slayer bosses never get the health bonus of zombie leaders") {
        val type = CustomEntityType.SHAMBLING_ABOMINATION_5
        val bonus = AttributeModifier(NamespacedKey.minecraft("leader_zombie_bonus"), 3.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1)
        val location = arena(SPAWN_CHUNK)
        val boss = location.world.spawn(location, Zombie::class.java) {
            it.persistentDataContainer.set(EntityService.classNamespacedKey, PersistentDataType.STRING, type.key())
            maxHealthOf(it).addModifier(bonus)
        }
        val wrapper = service.getEntityInstance(boss).javaClass.simpleName
        val health = boss.health
        boss.remove()
        expectEquals(ShamblingAbominationBrutal::class.java.simpleName, wrapper, "the wrapper")
        expectEquals(type.hp.toDouble(), health, "the health")
    }

    private fun levelsKeepTheShareOfHealth() = SmokeTest("changing a mob's level keeps its share of health") {
        val mob = spawn(EntityType.ZOMBIE, arena(SPAWN_CHUNK))
        hurt(mob)
        service.getEntityInstance(mob).level = UNUSUAL_LEVEL
        val percentage = percentageOf(mob)
        mob.remove()
        expectEquals(HURT_PERCENTAGE, percentage, "the health percentage")
    }

    private fun mobsAreOnlySetUpOnce() = SmokeTest("mobs are only set up once") {
        val zombie = SpawnableEntity.of(EntityType.ZOMBIE).spawn(service, arena(SPAWN_CHUNK), UNUSUAL_LEVEL)!!
        val types = zombie.mobTypes.toList()
        zombie.entity.remove()
        expectEquals(listOf(MobType.UNDEAD, MobType.HUMANOID), types, "the mob types")
    }

    /** Hurts a mob, unloads its chunk, loads it again and compares. A null level leaves the level as it is. */
    private fun staysTheSame(mobName: String, level: Int? = UNUSUAL_LEVEL, healthPercentage: Int = HURT_PERCENTAGE, spawn: suspend SequenceScope<Long>.(Location) -> LivingEntity) =
        SmokeTest("$mobName is unchanged when its chunk loads again") {
            val mob = spawn(arena(RELOADING_CHUNK))
            if (level != null)
                service.getEntityInstance(mob).level = level
            letTick(mob)
            hurt(mob, healthPercentage)
            val before = Condition.of(mob)
            val reloaded = reload(mob)
            val after = Condition.of(reloaded)
            reloaded.remove()
            expectEquals(before, after, "the mob")
        }

    /** Minecraft only announces the gear of a mob when it is new or was loaded again. */
    private fun gearCountsAfterAChunkWasInactive() = SmokeTest("armor still counts after a chunk was inactive") {
        val mob = spawn(EntityType.ZOMBIE, arena(SPAWN_CHUNK))
        val bare = defenseOf(mob) ?: 0.0
        mob.equipment!!.setChestplate(ItemService.generate(CustomItemType.INFERNO_CHESTPLATE))
        letTick(mob)
        val armored = defenseOf(mob) ?: 0.0
        EntityRemoveFromWorldEvent(mob, mob.world).callEvent()
        EntityAddToWorldEvent(mob, mob.world).callEvent()
        val returned = defenseOf(mob)
        mob.equipment!!.setChestplate(null)
        letTick(mob)
        val bareAgain = defenseOf(mob)
        mob.remove()
        expect(armored > bare) { "the armor adds no defense" }
        expectEquals(armored, returned, "the defense with armor")
        expectEquals(bare, bareAgain, "the defense without armor")
    }

    private fun removedMobsHaveNoStats() = SmokeTest("stats of mobs are forgotten when they are removed") {
        val mob = spawn(EntityType.ZOMBIE, arena(SPAWN_CHUNK))
        mob.equipment!!.setChestplate(ItemService.generate(CustomItemType.INFERNO_CHESTPLATE))
        letTick(mob)
        val before = defenseOf(mob)
        mob.remove()
        yield(SETTLING_TICKS)
        expect(before != null) { "the mob has no defense" }
        expectEquals(null, defenseOf(mob), "the defense")
    }

    private fun castleDwellersKeepTheirLooks() = SmokeTest("castle dwellers keep their profession and gear") {
        val dwellers = List(DWELLERS) { spawn(CustomEntityType.CASTLE_DWELLER, arena(RELOADING_CHUNK)) as ZombieVillager }
        letTick(dwellers.last())
        val before = dwellers.map(::looksOf)
        reload(dwellers.first())
        val reloaded = dwellers.map { Bukkit.getEntity(it.uniqueId) as ZombieVillager }
        val after = reloaded.map(::looksOf)
        reloaded.forEach(Entity::remove)
        expectEquals(before, after, "the professions and gear")
    }

    private fun moreMobsDoNotMeanMoreListeners() = SmokeTest("more mobs don't register more listeners") {
        val location = arena(SPAWN_CHUNK)
        val mobs = mutableListOf(spawn(CustomEntityType.PROTOCOL_SENTINEL, location))
        val before = HandlerList.getRegisteredListeners(SMPRPG.plugin).size
        repeat(SENTINELS) { mobs += spawn(CustomEntityType.PROTOCOL_SENTINEL, location) }
        val after = HandlerList.getRegisteredListeners(SMPRPG.plugin).size
        mobs.forEach(Entity::remove)
        expectEquals(before, after, "the registered listeners")
    }

    private fun mobsReactToTheirOwnEvents() = SmokeTest("mobs react to events until they are removed") {
        val location = arena(SPAWN_CHUNK)
        val sentinels = List(SENTINELS) { spawn(CustomEntityType.PROTOCOL_SENTINEL, location) }
        val zombie = spawn(EntityType.ZOMBIE, location)
        val ignoring = sentinels.count { !canTarget(it, zombie) }
        val zombieCanTarget = canTarget(zombie, sentinels.first())
        sentinels.forEach(Entity::remove)
        zombie.remove()
        expectEquals(SENTINELS, ignoring, "the sentinels that only target players")
        expect(zombieCanTarget) { "the sentinels also changed what a zombie targets" }
        expectEquals(SENTINELS, sentinels.count { canTarget(it, zombie) }, "the sentinels that stopped reacting once removed")
    }

    private fun canTarget(mob: LivingEntity, target: LivingEntity) =
        EntityTargetLivingEntityEvent(mob, target, EntityTargetEvent.TargetReason.CLOSEST_ENTITY).callEvent()

    private fun brokenMobsDoNotKeepEventsFromOthers() = SmokeTest("mobs get events in order, even if one of them fails") {
        val dispatcher = MobEventDispatcher(SMPRPG.plugin)
        val calls = mutableListOf<String>()
        val removed = Recorder("removed", calls)
        val mobs = listOf(
            BrokenRecorder(),
            Recorder("first", calls) { dispatcher.remove(removed) },
            Recorder("canceling", calls) { it.isCancelled = true },
            Recorder("last", calls),
        )
        mobs.forEach(dispatcher::add)
        dispatcher.add(removed)
        val fired = ServerCommandEvent(Bukkit.getConsoleSender(), "smoke")
        fired.callEvent()
        val firstCalls = calls.toList()
        calls.clear()
        fired.isCancelled = false
        fired.callEvent()
        HandlerList.unregisterAll(dispatcher)
        expectEquals(listOf("first", "canceling", "last canceled", "removed canceled"), firstCalls, "the mobs called first")
        expectEquals(listOf("first", "canceling", "last canceled"), calls, "the mobs called after one was removed")
    }

    private class BrokenRecorder : Listener {
        @EventHandler
        @Suppress("unused")
        fun onCommand(event: ServerCommandEvent): Unit = error("This failure is part of a test: ${event.command}")
    }

    private class Recorder(
        private val name: String,
        private val calls: MutableList<String>,
        private val action: (ServerCommandEvent) -> Unit = {},
    ) : Listener {
        @EventHandler
        @Suppress("unused")
        private fun onCommand(event: ServerCommandEvent) {
            calls += if (event.isCancelled) "$name canceled" else name
            action(event)
        }

        @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
        @Suppress("unused")
        fun onUncanceledCommand(event: ServerCommandEvent) {
            calls += "$name got a canceled event: ${event.command}"
        }
    }

    private fun looksOf(mob: ZombieVillager) =
        listOf(mob.villagerProfession.key, mob.equipment.itemInMainHand.type, mob.equipment.chestplate.type)

    private suspend fun SequenceScope<Long>.reload(mob: LivingEntity): LivingEntity {
        val id = mob.uniqueId
        val chunk = mob.chunk
        chunk.removePluginChunkTicket(SMPRPG.plugin)
        waitUntil("the mob unloads") { Bukkit.getEntity(id) == null }
        chunk.world.addPluginChunkTicket(chunk.x, chunk.z, SMPRPG.plugin)
        waitUntil("the mob loads") { Bukkit.getEntity(id) != null }
        return (Bukkit.getEntity(id) as LivingEntity).also { letTick(it) }
    }

    /** Mobs in a chunk that was just loaded only start ticking after a while, and only then does Minecraft notice their gear. */
    private suspend fun SequenceScope<Long>.letTick(mob: LivingEntity) {
        val settled = mob.ticksLived + SETTLING_TICKS
        waitUntil("the mob has settled") { mob.ticksLived >= settled }
    }

    private suspend fun SequenceScope<Long>.waitUntil(what: String, condition: () -> Boolean) {
        repeat(WAITING_ATTEMPTS) {
            if (condition())
                return
            yield(WAITING_TICKS)
        }
        expect(condition()) { "timed out while waiting until $what" }
    }

    /** A spot far from players, in a chunk that stays loaded until its ticket is removed. It is night, so nothing burns. */
    private fun arena(chunk: Int): Location {
        val world = Bukkit.getWorlds().first()
        world.time = MIDNIGHT
        world.addPluginChunkTicket(chunk, chunk, SMPRPG.plugin)
        return world.getChunkAt(chunk, chunk).getBlock(CHUNK_CENTER, ARENA_HEIGHT, CHUNK_CENTER).location
    }

    private fun spawn(type: EntityType, location: Location) =
        keepStill(location.world.spawnEntity(location, type) as LivingEntity)

    private fun spawn(type: CustomEntityType, location: Location) =
        keepStill(service.spawnCustomEntity(type, location).entity as LivingEntity)

    private fun keepStill(mob: LivingEntity) = mob.apply {
        setAI(false)
        setGravity(false)
        isCollidable = false
        (this as Mob).isPersistenceRequired = true
    }

    private fun hurt(mob: LivingEntity, percentage: Int = HURT_PERCENTAGE) {
        mob.health = maxHealthOf(mob).value * percentage / FULL_PERCENTAGE
    }

    /** Everything about a mob that loading it again must not change. */
    private data class Condition(
        val wrapper: String,
        val mobTypes: List<MobType>,
        val level: Int,
        val healthPercentage: Int,
        val maxHealth: Double,
        val strength: Double?,
        val defense: Double?,
    ) {
        companion object {
            fun of(mob: LivingEntity): Condition {
                val wrapper = service.getEntityInstance(mob)
                return Condition(
                    wrapper.javaClass.simpleName,
                    wrapper.mobTypes.toList(),
                    wrapper.level,
                    percentageOf(mob),
                    maxHealthOf(mob).value,
                    mob.getAttribute(Attribute.ATTACK_DAMAGE)?.value,
                    defenseOf(mob),
                )
            }
        }
    }

    private companion object {
        val service: EntityService get() = SMPRPG.getService(EntityService::class.java)

        fun defenseOf(mob: LivingEntity): Double? = AttributeService.instance.getAttribute(mob, AttributeWrapper.DEFENSE)?.value

        fun maxHealthOf(mob: LivingEntity): AttributeInstance = mob.getAttribute(Attribute.MAX_HEALTH)!!

        fun percentageOf(mob: LivingEntity) = Math.round(mob.health / maxHealthOf(mob).value * FULL_PERCENTAGE).toInt()

        /** Nobody has made a class for these yet, so they have no mob types or drops of ours. */
        val WITHOUT_CLASS = setOf(EntityType.FROSTBITE, EntityType.GIANT, EntityType.SHULKER, EntityType.SULFUR_CUBE)

        const val UNUSUAL_LEVEL = 27
        const val FULL_PERCENTAGE = 100
        const val HURT_PERCENTAGE = 40
        const val DWELLERS = 8
        const val SENTINELS = 3

        const val SPAWN_CHUNK = 200
        const val RELOADING_CHUNK = 220
        const val RESTART_CHUNK = 240
        const val RESTART_TAG = "smoke-restart"
        const val CHUNK_CENTER = 8
        const val ARENA_HEIGHT = 250
        const val MIDNIGHT = 18_000L

        const val SETTLING_TICKS = 10L
        const val WAITING_TICKS = 10L
        const val WAITING_ATTEMPTS = 60
    }
}
