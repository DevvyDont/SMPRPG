package xyz.devvydont.smprpg.smoketest

import io.papermc.paper.datacomponent.DataComponentTypes
import org.bukkit.Material
import org.bukkit.block.data.Ageable
import org.bukkit.event.block.BlockBreakEvent
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.items.data.ItemFileParser
import xyz.devvydont.smprpg.items.data.ItemFiles
import xyz.devvydont.smprpg.items.interfaces.IAttributeItem
import xyz.devvydont.smprpg.services.ItemService
import java.io.File

/** Items that are defined in files instead of classes. */
class ItemFileTests {

    fun all() = listOf(
        SmokeTest("every item file is valid") {
            val items = ItemFiles.load()
            expect(items.problems.isEmpty()) { items.problems.joinToString("; ") }

            val expected = CustomItemType.entries.filter { it.Handler == null }.map { it.key }.toSet()
            expect(expected.isNotEmpty()) { "no items are defined in files, so this checks nothing" }
            expectEquals(expected, items.definitions.keys, "items defined in files")

            val unknownMaterials = items.definitions.values.flatMap { it.repairWith }.filter { it.resolve() == null }
            expect(unknownMaterials.isEmpty()) { "items are repaired with unknown items: ${unknownMaterials.distinct()}" }
        },
        SmokeTest("a valid item file is accepted") {
            val items = ItemFileParser.parse(mapOf("test.yml" to VALID))
            expectEquals(emptyList(), items.problems, "problems")
            val sword = items.definitions.getValue("test_sword")
            expectEquals(5, sword.powerRating, "power rating from the defaults")
            expectEquals(20, sword.durability, "durability, which the item sets itself")
        },
        SmokeTest("mistakes in item files are reported") {
            for ((mistake, change) in MISTAKES) {
                val items = ItemFileParser.parse(mapOf("test.yml" to change(VALID)))
                expectEquals(1, items.problems.size, "problems with $mistake")
                expect("test_sword" !in items.definitions) { "an item with $mistake was accepted" }
            }
        },
        SmokeTest("one invalid item doesn't affect the others") {
            val items = ItemFileParser.parse(mapOf("test.yml" to "$VALID\n  broken: { type: nothing }", "again.yml" to VALID))
            expectEquals(setOf("test_sword"), items.definitions.keys, "valid items")
            expectEquals(2, items.problems.size, "problems (an invalid item and a repeated id)")
        },
        SmokeTest("harvesting crops wears out hoes but not swords") {
            expectEquals(1, damageFromHarvest(CustomItemType.COBALT_HOE), "damage to a hoe defined in a file")
            expectEquals(1, damageFromHarvest(CustomItemType.DRAGONSTEEL_HOE), "damage to a hoe defined in a class")
            expectEquals(0, damageFromHarvest(CustomItemType.COBALT_SWORD), "damage to a sword")
        },
    )

    fun preparation() = SmokeTest("prepare an edited item file for the restart") {
        val text = EDITED_FILE.readLines().joinToString("\n")
        expect(SHIPPED_STRENGTH in text && SHIPPED_AXE in text) { "the cobalt set changed, so update this test" }
        EDITED_FILE.writeText(text.replace(SHIPPED_STRENGTH, EDITED_STRENGTH).replace(SHIPPED_AXE, INVALID_AXE))
    }

    fun afterRestart() = listOf(
        SmokeTest("editing an item file changes the item") {
            expectEquals(NEW_STRENGTH, strengthOf(CustomItemType.COBALT_SWORD), "strength of the edited sword")
        },
        SmokeTest("an invalid edit keeps the shipped item") {
            expectEquals(1, ItemFiles.load().problems.size, "problems")
            expectEquals(AXE_STRENGTH, strengthOf(CustomItemType.COBALT_AXE), "strength of the axe")
        },
    )

    private fun strengthOf(type: CustomItemType): Double? {
        val blueprint = ItemService.blueprint(type) as IAttributeItem
        return blueprint.getAttributeModifiers(ItemService.generate(type)).find { it.attribute == AttributeWrapper.STRENGTH }?.amount
    }

    private fun damageFromHarvest(tool: CustomItemType): Int? {
        val player = TestPlayer.fresh().bukkit
        val crop = Stations.at(CROP_POSITION).block
        crop.setBlockData(Material.WHEAT.createBlockData { (it as Ageable).age = it.maximumAge }, false)
        player.inventory.setItemInMainHand(ItemService.generate(tool))
        BlockBreakEvent(crop, player).callEvent()
        crop.setType(Material.AIR, false)
        return player.inventory.itemInMainHand.getData(DataComponentTypes.DAMAGE)
    }

    private companion object {
        const val CROP_POSITION = 5

        val EDITED_FILE = File(SMPRPG.plugin.dataFolder, "items/sets/cobalt.yml")
        const val SHIPPED_STRENGTH = "strength: 40\n      attack_speed"
        const val EDITED_STRENGTH = "strength: 41.5\n      attack_speed"
        const val NEW_STRENGTH = 41.5
        const val SHIPPED_AXE = "type: axe"
        const val INVALID_AXE = "type: chainsaw"
        const val AXE_STRENGTH = 55.0

        val VALID = """
            defaults:
              rarity: rare
              power_rating: 5
              durability: 10
              repair_with: [minecraft:iron_ingot, smprpg:steel_ingot]
            items:
              test_sword:
                name: Test Sword
                type: sword
                material: iron_sword
                durability: 20
                requirements: { combat: 3 }
                stats:
                  strength: 10
                  attack_speed: { multiply: -0.5 }
        """.trimIndent()

        val MISTAKES: Map<String, (String) -> String> = mapOf(
            "a misspelled field" to { it.replace("durability: 20", "durabilty: 20") },
            "a missing name" to { it.replace("name: Test Sword", "glow: false") },
            "an unknown type" to { it.replace("type: sword", "type: blade") },
            "a type that files don't support" to { it.replace("type: sword", "type: charm") },
            "an unknown material" to { it.replace("iron_sword", "irn_sword") },
            "an unknown rarity" to { it.replace("rarity: rare", "rarity: shiny") },
            "an unknown stat" to { it.replace("strength: 10", "strenght: 10") },
            "a stat that isn't a number" to { it.replace("strength: 10", "strength: lots") },
            "an unknown way to change a stat" to { it.replace("multiply", "divide") },
            "a stat of 0" to { it.replace("strength: 10", "strength: 0") },
            "a stat that is multiplied away" to { it.replace("multiply: -0.5", "multiply: -1") },
            "an unknown skill" to { it.replace("combat: 3", "combta: 3") },
            "no durability" to { it.replace("durability: 20", "durability: 0") },
            "an invalid model" to { it.replace("name: Test Sword", "name: Test Sword\n    model: 'Not A Key'") },
            "a spear without charge settings" to { it.replace("type: sword", "type: spear") },
            "broken YAML" to { it.replace("name: Test Sword", "name: [") },
        )
    }
}
