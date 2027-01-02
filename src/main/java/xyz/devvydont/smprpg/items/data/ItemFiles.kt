package xyz.devvydont.smprpg.items.data

import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.util.persistence.BundledFiles

/** Loads the item files in the plugin's `items/` folder. */
object ItemFiles {

    private const val FOLDER = "items"
    private const val VERSIONS_FILE = "bundled-item-versions.properties"

    /**
     * Updates the files and reads them. Unlike a recipe, a missing item would break everything that uses it, so an item that
     * is invalid or missing in the data folder uses the version that the plugin shipped with.
     */
    fun load(): ParsedItems {
        val files = BundledFiles(SMPRPG.plugin, FOLDER, VERSIONS_FILE)
        files.copyUpdated()

        val shipped = ItemFileParser.parse(files.readShipped())
        val edited = ItemFileParser.parse(files.copies().associate { it.relativeTo(SMPRPG.plugin.dataFolder).invariantSeparatorsPath to it.readText() })
        val problems = (shipped.problems.map { "$it (in the plugin itself)" } + edited.problems).distinct()
        return ParsedItems(shipped.definitions + edited.definitions, problems)
    }
}
