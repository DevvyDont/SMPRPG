package xyz.devvydont.smprpg

import xyz.devvydont.smprpg.gui.items.search.ItemSearchQuery
import xyz.devvydont.smprpg.gui.items.search.SearchField
import xyz.devvydont.smprpg.gui.items.search.SearchNormalizer
import xyz.devvydont.smprpg.gui.items.search.SearchableText
import kotlin.test.Test
import kotlin.test.assertEquals

class ItemSearchQueryTest {

    private val steelSword = item("Steel Sword", "Deals critical damage", "RARE", "SWORD weapon")
    private val cursedBow = item("Cursed Bow", "Sets you on fire", "LEGENDARY", "BOW weapon bow")
    private val ironHelmet = item("Iron Helmet", "Steel lining, damage reduction", "COMMON", "HELMET armor")
    private val items = listOf(steelSword, cursedBow, ironHelmet)

    private fun item(name: String, lore: String, rarity: String, classification: String): SearchableText {
        val fields = mapOf(
            SearchField.NAME to name,
            SearchField.TOOLTIP to "$name\n$lore",
            SearchField.RARITY to rarity,
            SearchField.CLASSIFICATION to classification,
        )
        return SearchableText { field -> SearchNormalizer.normalize(field, fields.getValue(field)) }
    }

    private fun expectMatches(query: String, vararg expected: SearchableText) =
        assertEquals(expected.toList(), items.filter(ItemSearchQuery.parse(query)::matches), "results for '$query'")

    @Test
    fun `an empty query matches everything`() {
        for (query in listOf("", "   ", "|", "-", "\"\"", "#"))
            expectMatches(query, steelSword, cursedBow, ironHelmet)
    }

    @Test
    fun `plain text searches names and ignores case and spacing`() {
        expectMatches("STEEL", steelSword)
        expectMatches("steel_sword", steelSword)
        expectMatches("\"steel sword\"", steelSword)
    }

    @Test
    fun `every word must match`() {
        expectMatches("steel sword", steelSword)
        expectMatches("steel bow")
    }

    @Test
    fun `a bar means either side may match`() = expectMatches("sword|helmet", steelSword, ironHelmet)

    @Test
    fun `a dash excludes matches`() = expectMatches("-bow", steelSword, ironHelmet)

    @Test
    fun `prefixes search other fields`() {
        expectMatches("#steel", steelSword, ironHelmet)
        expectMatches("@legendary", cursedBow)
        expectMatches("\$weapon", steelSword, cursedBow)
    }

    @Test
    fun `quoted phrases keep their spaces and bars`() {
        expectMatches("#\"critical damage\"", steelSword)
        expectMatches("#\"damage critical\"")
        expectMatches("\"sword|helmet\"")
    }

    @Test
    fun `everything can be combined`() = expectMatches("\$weapon -#critical | @common", cursedBow, ironHelmet)
}
