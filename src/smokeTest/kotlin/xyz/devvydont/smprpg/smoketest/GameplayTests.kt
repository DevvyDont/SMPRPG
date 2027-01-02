package xyz.devvydont.smprpg.smoketest

import com.sk89q.worldedit.bukkit.BukkitAdapter
import com.sk89q.worldedit.math.BlockVector3
import com.sk89q.worldguard.WorldGuard
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks
import net.momirealms.craftengine.core.util.Key
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.damage.DamageSource
import org.bukkit.damage.DamageType
import org.bukkit.entity.EntityType
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent.DamageCause
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.entity.CustomEntityType
import xyz.devvydont.smprpg.entity.MobType
import xyz.devvydont.smprpg.events.CustomEntityDamageByEntityEvent
import xyz.devvydont.smprpg.hooks.RegionProtection
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.items.blueprints.economy.CustomItemCoin
import xyz.devvydont.smprpg.market.MarketService
import xyz.devvydont.smprpg.market.auction.Auction
import xyz.devvydont.smprpg.market.auction.AuctionCategory
import xyz.devvydont.smprpg.market.auction.AuctionType
import xyz.devvydont.smprpg.recipe.CraftingRecipeMatcher
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.EnchantmentService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.attributes.AttributeUtil
import java.io.File

/** Combat, progression and trading follow their own rules. */
class GameplayTests {

    fun all() = listOf(
        criticalHitsAlwaysDealCriticalDamage(),
        enchantmentsOnOneItemAddUp(),
        netherMobsAreStrongerThanOverworldMobs(),
        silverfishAndEndermitesAreArthropods(),
        mobsKeepTheirLevel(),
        customIngredientsCanBeCrafted(),
        pluginItemsDoNotCountAsTheirVanillaMaterial(),
        choppingTreesRespectsTheLimit(),
        choppingTreesRespectsRegions(),
        oldRecipeFilesAreReplaced(),
        slayerBossesWithoutAQuestGiveNoExperience(),
        expiredAuctionsCannotBeBought(),
        reloadingTheBazaarKeepsAuctions(),
        coinsAreNotSoldOnTheBazaar(),
    )

    private fun criticalHitsAlwaysDealCriticalDamage() = SmokeTest("critical hits always deal critical damage") {
        val player = TestPlayer.fresh().bukkit
        val target = spawn(Bukkit.getWorlds().first())
        val source = DamageSource.builder(DamageType.PLAYER_ATTACK).withDirectEntity(player).withCausingEntity(player).build()
        repeat(CRITICAL_HITS) {
            @Suppress("DEPRECATION", "UnstableApiUsage") // Servers create this event the same way.
            val damage = EntityDamageByEntityEvent(player, target, DamageCause.ENTITY_ATTACK, source, 1.0)
            val hit = CustomEntityDamageByEntityEvent(damage, target, player, null)
            hit.isCritical = true
            hit.callEvent()
            expect(hit.criticalTier >= 1) { "a critical hit got no critical damage" }
        }
        target.remove()
    }

    private fun enchantmentsOnOneItemAddUp() = SmokeTest("enchantments for the same stat add up") {
        val pickaxe = ItemService.generate(CustomItemType.ADAMANTIUM_PICKAXE)
        pickaxe.addUnsafeEnchantment(EnchantmentService.EFFICIENCY.enchantment, 1)
        pickaxe.addUnsafeEnchantment(EnchantmentService.VIGOROUS.enchantment, 1)
        val modifiers = AttributeUtil.queryExpectedAttributeModifiers(ItemService.blueprint(pickaxe), pickaxe)
        val keys = modifiers.get(AttributeWrapper.MINING_SPEED).map { it.key }
        expect(keys.size >= 2) { "expected both enchantments to change mining speed, but got $keys" }
        expectEquals(keys.size, keys.toSet().size, "different keys among $keys")
    }

    private fun netherMobsAreStrongerThanOverworldMobs() = SmokeTest("nether mobs are stronger than overworld mobs") {
        val nether = Bukkit.getWorlds().first { it.environment == World.Environment.NETHER }
        val zombie = spawn(nether)
        val level = levelOf(zombie)
        zombie.remove()
        expect(level >= LOWEST_NETHER_LEVEL) { "a zombie in the nether is level $level" }
    }

    private fun silverfishAndEndermitesAreArthropods() = SmokeTest("silverfish and endermites count as arthropods") {
        for (type in listOf(EntityType.SILVERFISH, EntityType.ENDERMITE)) {
            val mob = spawn(Bukkit.getWorlds().first(), type)
            val mobTypes = SMPRPG.getService(EntityService::class.java).getEntityInstance(mob).mobTypes
            mob.remove()
            expect(MobType.ARTHROPOD in mobTypes) { "the types of $type are $mobTypes" }
        }
    }

    private fun mobsKeepTheirLevel() = SmokeTest("mobs keep their level when their chunk loads again") {
        val zombie = spawn(Bukkit.getWorlds().first())
        SMPRPG.getService(EntityService::class.java).getEntityInstance(zombie).level = UNUSUAL_LEVEL
        val reloaded = SMPRPG.getService(EntityService::class.java).getNewVanillaEntityInstance(zombie)
        zombie.remove()
        expectEquals(UNUSUAL_LEVEL, reloaded.level, "the level")
    }

    private fun customIngredientsCanBeCrafted() = SmokeTest("block recipes accept custom ingredients") {
        val grid = MutableList(GRID_CELLS) { ItemService.generate(CustomItemType.SILVER_NUGGET) }
        val match = CraftingRecipeMatcher.match(grid, Bukkit.getWorlds().first())
        val itemService = SMPRPG.getService(ItemService::class.java)
        expectEquals("smprpg:silver_ingot", match?.let { itemService.getIdentifier(it.result) }, "the result of nine silver nuggets")
        expectEquals(GRID_CELLS, match?.consumption?.size, "nuggets used")
    }

    private fun pluginItemsDoNotCountAsTheirVanillaMaterial() = SmokeTest("enchanted items can't replace vanilla ingredients") {
        val grid = List(GRID_CELLS) { if (it == 0) ItemService.generate(CustomItemType.ENCHANTED_PUMPKIN) else null }
        val result = CraftingRecipeMatcher.match(grid, Bukkit.getWorlds().first())?.result
        expect(result?.type != Material.PUMPKIN_SEEDS) { "an enchanted pumpkin was turned into seeds" }
    }

    private fun choppingTreesRespectsTheLimit() = SmokeTest("chopping a tree stops at the limit") {
        for (log in listOf(OAK_LOG, SKYROOT_LOG)) {
            val logs = placeLogs(log)
            val chopped = chopFirst(logs)
            expectEquals(EXTRA_LOGS, chopped, "extra logs of $log chopped")
        }
    }

    private fun choppingTreesRespectsRegions() = SmokeTest("chopping a tree leaves protected regions alone") {
        val logs = placeLogs(OAK_LOG)
        val regions = WorldGuard.getInstance().platform.regionContainer.get(BukkitAdapter.adapt(logs.first().world))!!
        val neighbor = logs[1]
        val corner = BlockVector3.at(neighbor.x, neighbor.y, neighbor.z)
        regions.addRegion(ProtectedCuboidRegion(REGION, corner, corner.add(LOG_PILE_SIDE, 0, LOG_PILE_SIDE)))
        val isProtected = !RegionProtection.canBreak(neighbor, TestPlayer.fresh().bukkit)
        chopFirst(logs, EXTRA_LOGS * LOG_PILE_SIDE) { expect(neighbor.type == Material.OAK_LOG) { "a protected log was chopped" } }
        regions.removeRegion(REGION)
        expect(isProtected) { "the region doesn't protect its blocks" }
    }

    /** Breaks the first log like a player would, then counts how many of the others were chopped too. */
    private suspend fun SequenceScope<Long>.chopFirst(logs: List<Block>, limit: Int = EXTRA_LOGS, check: () -> Unit = {}): Int {
        val player = TestPlayer.fresh().bukkit
        setLumbering(player, limit)
        player.breakBlock(logs.first())
        yield(CHOPPING_TICKS)
        setLumbering(player, 0)
        val chopped = logs.drop(1).count { it.isEmpty }
        try {
            check()
        } finally {
            logs.forEach { it.type = Material.AIR }
        }
        return chopped
    }

    private fun setLumbering(player: Player, extraLogs: Int) {
        val attribute = AttributeService.instance.getOrCreateAttribute(player, AttributeWrapper.LUMBERING)
        attribute.baseValue = extraLogs.toDouble()
        attribute.save(player, AttributeWrapper.LUMBERING)
    }

    /** The test server starts with the recipe file of an older version, like a server that was updated. */
    private fun oldRecipeFilesAreReplaced() = SmokeTest("recipe files from older versions are replaced") {
        val recipe = File(SMPRPG.plugin.dataFolder, "recipes/crafting_table/cobalt_hoe.yml").readText()
        expect("smprpg:cobalt_ingot" in recipe.substringBefore("result:")) { "the cobalt hoe still uses its old recipe" }
    }

    private fun slayerBossesWithoutAQuestGiveNoExperience() = SmokeTest("slayer bosses without a quest give no experience") {
        val boss = SMPRPG.getService(EntityService::class.java)
            .spawnCustomEntity(CustomEntityType.SHAMBLING_ABOMINATION_1, Bukkit.getWorlds().first().spawnLocation)
        val reward = boss.generateSkillExperienceReward()
        boss.entity.remove()
        expect(reward.isEmpty) { "a boss without a quest gives experience" }
    }

    private fun expiredAuctionsCannotBeBought() = SmokeTest("expired auctions can't be bought") {
        val player = TestPlayer.fresh()
        val auctions = SMPRPG.getService(MarketService::class.java).auctionManager
        val error = auctions.buyItNow(player.bukkit, auction(price = 0, expiresAt = System.currentTimeMillis() - 1))
        expect(error != null) { "the purchase went through" }
        expectEquals(0, player.count(item(Material.DIAMOND)), "diamonds received")
    }

    private fun reloadingTheBazaarKeepsAuctions() = SmokeTest("reloading the bazaar keeps the auctions in open menus") {
        val seller = TestPlayer.fresh().bukkit
        val market = SMPRPG.getService(MarketService::class.java)
        SMPRPG.getService(EconomyService::class.java).addMoney(seller, AUCTION_PRICE.toDouble())
        val error = market.auctionManager.createAuction(seller, item(Material.DIAMOND), AuctionType.BUY_IT_NOW, AUCTION_PRICE, LONG_AUCTION_MS)
        expectEquals(null, error, "the error when listing an auction")

        val listed = market.auctionManager.getActiveAuctions().last()
        market.bazaarManager.reloadStructure()
        expect(market.auctionManager.getActiveAuctions().any { it === listed }) { "the auction was replaced" }
    }

    private fun coinsAreNotSoldOnTheBazaar() = SmokeTest("coins aren't sold on the bazaar") {
        val itemService = SMPRPG.getService(ItemService::class.java)
        val coins = CustomItemType.entries.filter { itemService.getBlueprint(it) is CustomItemCoin }.map { it.key }
        val sold = SMPRPG.getService(MarketService::class.java).bazaarManager.getAllItems().map { it.key }
        expect(coins.isNotEmpty() && sold.isNotEmpty()) { "there are ${coins.size} coins and ${sold.size} bazaar items" }
        expectEquals(emptyList<String>(), coins.filter { it in sold }, "coins for sale")
    }

    private fun spawn(world: World, type: EntityType = EntityType.ZOMBIE): LivingEntity {
        val location = world.spawnLocation
        location.chunk.load()
        return world.spawnEntity(location, type) as LivingEntity
    }

    private fun levelOf(entity: LivingEntity): Int =
        SMPRPG.getService(EntityService::class.java).getEntityInstance(entity).level

    /** A solid block of logs, so a limit per branch would chop far more than a limit for the whole tree. */
    private fun placeLogs(log: Key): List<Block> {
        val corner = Stations.at(LOG_POSITION).block
        corner.chunk.load()
        val side = 0 until LOG_PILE_SIDE
        val blocks = side.flatMap { x -> side.flatMap { y -> side.map { z -> corner.getRelative(x, y, z) } } }
        for (block in blocks) {
            if (log == OAK_LOG)
                block.type = Material.OAK_LOG
            else
                expect(CraftEngineBlocks.place(block.location, log, false)) { "could not place $log" }
        }
        return blocks
    }

    private fun auction(price: Long, expiresAt: Long): Auction {
        val diamond = item(Material.DIAMOND)
        return Auction(
            sellerUUID = "00000000-0000-0000-0000-000000000001",
            sellerName = "Seller",
            itemData = Auction.serializeItem(diamond),
            itemDisplayName = "Diamond",
            itemKey = "diamond",
            category = AuctionCategory.entries.first(),
            type = AuctionType.BUY_IT_NOW,
            startingPrice = price,
            currentBid = price,
            expiresAt = expiresAt,
        )
    }

    private companion object {
        val OAK_LOG: Key = Key.of("minecraft:oak_log")
        val SKYROOT_LOG: Key = Key.of("smprpg:skyroot_log")
        const val REGION = "smoke-test"
        const val CRITICAL_HITS = 50
        const val LOWEST_NETHER_LEVEL = 17
        const val UNUSUAL_LEVEL = 73
        const val GRID_CELLS = 9
        const val LOG_POSITION = 6
        const val LOG_PILE_SIDE = 4
        const val EXTRA_LOGS = 5
        const val CHOPPING_TICKS = 100L
        const val AUCTION_PRICE = 1000L
        const val LONG_AUCTION_MS = 1_000_000L
    }
}
