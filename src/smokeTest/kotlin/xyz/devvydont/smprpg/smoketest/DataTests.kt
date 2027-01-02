package xyz.devvydont.smprpg.smoketest

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.papermc.paper.datacomponent.DataComponentTypes
import net.kyori.adventure.key.Key
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.recipe.core.CustomRecipe
import xyz.devvydont.smprpg.recipe.core.RecipeLoader
import xyz.devvydont.smprpg.recipe.core.RecipeRegistry
import xyz.devvydont.smprpg.recipe.core.RecipeStationType
import xyz.devvydont.smprpg.recipe.core.ShapedRecipe
import xyz.devvydont.smprpg.recipe.core.ShapelessRecipe
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.services.RecipeService
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** The shipped recipes, items and resource pack agree with each other. */
class DataTests {

    fun all() = listOf(
        everyRecipeLoads(),
        everyCraftingRecipeIsReachable(),
        everyItemHasAModel(),
    )

    private fun everyRecipeLoads() = SmokeTest("every recipe loads") {
        val registry = RecipeRegistry()
        val itemService = SMPRPG.getService(ItemService::class.java)
        val failures = RecipeLoader.recipeFiles().flatMap { RecipeLoader.loadFileInto(it, registry, itemService) }
        expect(registry.size > 0) { "no recipes were loaded" }
        expectNone(failures, "recipes failed to load")
    }

    private fun everyCraftingRecipeIsReachable() = SmokeTest("no two crafting recipes share a pattern") {
        val recipes = SMPRPG.getService(RecipeService::class.java).getRegistry().byStation(RecipeStationType.CRAFTING_TABLE)
        val clashes = recipes.groupBy(::gridLayout).values
            .filter { it.size > 1 }
            .map { clash -> clash.joinToString(" = ") { it.key.key } }
        expectNone(clashes, "groups of recipes share a pattern")
    }

    private fun everyItemHasAModel() = SmokeTest("every item has a model") {
        PACK_FILE.delete()
        val generation = CompletableFuture.runAsync { BukkitCraftEngine.instance().packManager().runWorkflow(PACK_WORKFLOW) }
        var waited = 0L
        while (!generation.isDone && waited < PACK_TIMEOUT_TICKS) {
            yield(PACK_POLL_TICKS)
            waited += PACK_POLL_TICKS
        }
        expect(generation.isDone) { "CraftEngine is still generating the resource pack" }
        generation.join()
        expect(PACK_FILE.exists()) { "CraftEngine did not generate a resource pack" }

        val pack = readResourcePack()
        val broken = CustomItemType.entries.mapNotNull { type ->
            val missing = missingFiles(ItemService.generate(type), pack)
            if (missing.isEmpty()) null else "$type (${missing.joinToString()})"
        }
        expectNone(broken, "items have a missing model")
    }

    private fun expectNone(problems: List<String>, what: String) =
        expect(problems.isEmpty()) { "${problems.size} $what: ${problems.joinToString("; ")}" }

    /** Everything that decides whether a grid matches. A shaped recipe also matches when mirrored. */
    private fun gridLayout(recipe: CustomRecipe): Any = when (recipe) {
        is ShapedRecipe -> {
            val rows = recipe.pattern.dropWhile(String::isBlank).dropLastWhile(String::isBlank)
            val filledColumns = rows.flatMap { row -> row.indices.filter { row[it] != ' ' } }
            val cells = rows.map { row -> (filledColumns.min()..filledColumns.max()).map { recipe.keyMap[row.getOrElse(it) { ' ' }] } }
            setOf(cells, cells.map { it.reversed() })
        }
        is ShapelessRecipe -> recipe.ingredients.groupingBy { it }.eachCount()
        else -> recipe.key
    }

    private fun readResourcePack(): Map<String, ByteArray> = ZipFile(PACK_FILE).use { zip ->
        zip.entries().asSequence().filterNot(ZipEntry::isDirectory).associate { it.name to zip.getInputStream(it).readAllBytes() }
    }

    /** Follows an item to the models it shows. Files in the minecraft namespace are part of the game, so they always exist. */
    private fun missingFiles(item: ItemStack, pack: Map<String, ByteArray>): List<String> {
        val itemModel = item.getData(DataComponentTypes.ITEM_MODEL) ?: return emptyList()
        val definitionPath = "assets/${itemModel.namespace()}/items/${itemModel.value()}.json"
        val definition = pack[definitionPath]
            ?: return if (itemModel.namespace() == Key.MINECRAFT_NAMESPACE) emptyList() else listOf(definitionPath)

        val customId = item.getData(DataComponentTypes.CUSTOM_MODEL_DATA)?.strings()?.firstOrNull()
        return shownModels(JsonParser.parseString(definition.decodeToString()), customId)
            .distinct()
            .map { Key.key(it) }
            .filter { it.namespace() != Key.MINECRAFT_NAMESPACE }
            .map { "assets/${it.namespace()}/models/${it.value()}.json" }
            .filter { it !in pack }
    }

    private fun shownModels(element: JsonElement, customId: String?): List<String> = when (element) {
        is JsonArray -> element.flatMap { shownModels(it, customId) }
        is JsonObject -> {
            val model = element["model"]
            val property = element["property"]?.asString?.removePrefix("minecraft:")
            when {
                model != null && model.isJsonPrimitive -> listOf(model.asString)
                property == CUSTOM_MODEL_DATA && element.has("cases") -> shownModels(selectCase(element, customId), customId)
                else -> element.entrySet().flatMap { shownModels(it.value, customId) }
            }
        }
        else -> emptyList()
    }

    private fun selectCase(select: JsonObject, customId: String?): JsonElement {
        val match = select.getAsJsonArray("cases").map { it.asJsonObject }.firstOrNull { case ->
            val condition = case["when"]
            if (condition.isJsonArray) condition.asJsonArray.any { it.asString == customId } else condition.asString == customId
        }
        return match?.get("model") ?: select["fallback"] ?: JsonObject()
    }

    private companion object {
        /** Our resource pack merged with everything that CraftEngine adds for its own blocks and items. */
        val PACK_FILE = File("plugins/CraftEngine/generated/resource_pack.zip")
        const val PACK_WORKFLOW = "default"
        const val PACK_POLL_TICKS = 20L
        const val PACK_TIMEOUT_TICKS = 1200L

        const val CUSTOM_MODEL_DATA = "custom_model_data"
    }
}
