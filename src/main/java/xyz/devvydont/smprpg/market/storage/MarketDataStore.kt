package xyz.devvydont.smprpg.market.storage

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.logging.Level

/**
 * Handles JSON file load/save for all market data (auctions + bazaar).
 * Data is stored in plugins/SMPRPG/market/ as human-readable JSON files.
 */
class MarketDataStore(dataFolder: File) {

    private val marketDir = File(dataFolder, MARKET_DIRECTORY)
    private val auctionFile = File(marketDir, AUCTION_FILE_NAME)
    private val bazaarStructureFile = File(marketDir, BAZAAR_STRUCTURE_FILE_NAME)
    private val bazaarDataFile = File(marketDir, BAZAAR_DATA_FILE_NAME)
    private val settingsFile = File(marketDir, SETTINGS_FILE_NAME)

    private val gson: Gson = GsonBuilder()
        .registerTypeAdapter(ItemStack::class.java, ItemStackSerializer())
        .setPrettyPrinting()
        .create()

    var auctionData = AuctionDataFile()
        private set

    var bazaarStructure = BazaarStructureFile()
        private set

    var bazaarData = BazaarDataFile()
        private set

    var marketSettings = MarketSettings()
        private set

    fun load() {
        marketDir.mkdirs()

        auctionData = loadFile(auctionFile, AuctionDataFile::class.java) ?: AuctionDataFile()
        loadBazaar()

        SMPRPG.plugin.logger.info("Market data loaded (${auctionData.auctions.size} auctions, ${bazaarStructure.items.size} bazaar items)")
    }

    /** Reads only the bazaar and settings again. Open menus hold on to auctions, so those must not be replaced. */
    fun loadBazaar() {
        bazaarStructure = loadFile(bazaarStructureFile, BazaarStructureFile::class.java) ?: BazaarStructureFile()
        bazaarData = loadFile(bazaarDataFile, BazaarDataFile::class.java) ?: BazaarDataFile()
        marketSettings = loadFile(settingsFile, MarketSettings::class.java) ?: MarketSettings()
    }

    /**
     * Saves frequently-changing market state: auctions and bazaar stock.
     * Deliberately does NOT write the bazaar structure file so hand-edits survive autosaves.
     */
    fun save() {
        marketDir.mkdirs()

        saveFile(auctionFile, auctionData)
        saveFile(bazaarDataFile, bazaarData)

        SMPRPG.plugin.logger.fine("Market data saved")
    }

    fun saveAuctions() {
        marketDir.mkdirs()
        saveFile(auctionFile, auctionData)
    }

    fun saveBazaarStructure() {
        marketDir.mkdirs()
        saveFile(bazaarStructureFile, bazaarStructure)
    }

    fun saveBazaarData() {
        marketDir.mkdirs()
        saveFile(bazaarDataFile, bazaarData)
    }

    fun saveSettings() {
        marketDir.mkdirs()
        saveFile(settingsFile, marketSettings)
    }

    /**
     * An unreadable file is set aside instead of being treated as empty, since the next save would overwrite it.
     */
    private fun <T> loadFile(file: File, clazz: Class<T>): T? {
        if (!file.exists())
            return null

        return try {
            gson.fromJson(file.readText(), clazz)
        } catch (exception: JsonParseException) {
            setAside(file, exception)
            null
        } catch (exception: IllegalArgumentException) {
            setAside(file, exception)
            null
        }
    }

    private fun setAside(file: File, cause: Exception) {
        val backup = File(marketDir, "${file.name}.$CORRUPT_SUFFIX-${System.currentTimeMillis()}")
        Files.move(file.toPath(), backup.toPath())
        SMPRPG.plugin.logger.log(Level.SEVERE, "Could not read ${file.name}, it was kept as ${backup.name}", cause)
    }

    /**
     * Replaces the file in one step, so a crash while saving can't leave a half written file behind.
     */
    private fun saveFile(file: File, data: Any) {
        val temporary = File(marketDir, "${file.name}.$TEMPORARY_SUFFIX")
        try {
            temporary.writeText(gson.toJson(data))
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (exception: IOException) {
            SMPRPG.plugin.logger.log(Level.SEVERE, "Failed to save market data to ${file.name}", exception)
        }
    }

    companion object {
        private const val MARKET_DIRECTORY = "market"
        private const val AUCTION_FILE_NAME = "auctions.json"
        private const val BAZAAR_STRUCTURE_FILE_NAME = "bazaar_structure.json"
        private const val BAZAAR_DATA_FILE_NAME = "bazaar_data.json"
        private const val SETTINGS_FILE_NAME = "settings.json"
        private const val CORRUPT_SUFFIX = "corrupt"
        private const val TEMPORARY_SUFFIX = "tmp"
    }
}
