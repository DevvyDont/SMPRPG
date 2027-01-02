package xyz.devvydont.smprpg.util.persistence

import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.HexFormat
import java.util.Properties
import java.util.jar.JarFile
import java.util.logging.Level

/**
 * The YAML files that the plugin ships in one [folder] of its jar, and their editable copies in the data folder.
 *
 * Files that an admin has edited or deleted are left alone. To recognise those, [versionsFileName] remembers the contents of
 * each file as last copied. Without that file, edits can't be told apart from old versions, so everything is copied once.
 */
class BundledFiles(private val plugin: JavaPlugin, private val folder: String, versionsFileName: String) {

    private val versionsFile = File(plugin.dataFolder, versionsFileName)

    /** Copies new and changed files into the data folder. Returns how many were written. */
    fun copyUpdated(): Int = copy(overwrite = false)

    /** Copies every file, which overwrites edited files and restores deleted ones. Returns how many were written. */
    fun copyAll(): Int = copy(overwrite = true)

    /** The contents of every file as shipped, by its path in the jar. */
    fun readShipped(): Map<String, String> = readJar().mapValues { it.value.decodeToString() }

    /** Every copy in the data folder, sorted so that they always load in the same order. */
    fun copies(): List<File> = filesIn(plugin, folder)

    private fun copy(overwrite: Boolean): Int {
        val copiedVersions = Properties()
        val copyAll = overwrite || !versionsFile.exists()
        var count = 0
        try {
            if (versionsFile.exists())
                versionsFile.reader().use(copiedVersions::load)

            for ((path, contents) in readJar()) {
                val version = hash(contents)
                val file = File(plugin.dataFolder, path)
                if (copyAll || shouldCopy(file, copiedVersions.getProperty(path), version)) {
                    plugin.saveResource(path, true)
                    count++
                }

                if (file.exists() && hash(file.readBytes()) == version)
                    copiedVersions.setProperty(path, version)
            }
            versionsFile.writer().use { copiedVersions.store(it, "Used to update files that were not edited. Do not change.") }
        } catch (e: IOException) {
            plugin.logger.log(Level.WARNING, "Could not copy the bundled files in $folder", e)
        }
        return count
    }

    private fun readJar(): Map<String, ByteArray> {
        val jar = File(plugin.javaClass.protectionDomain.codeSource.location.toURI())
        return JarFile(jar).use { jarFile ->
            jarFile.entries().asSequence()
                .filter { it.name.startsWith("$folder/") && isYaml(File(it.name)) }
                .associate { entry -> entry.name to jarFile.getInputStream(entry).use { it.readBytes() } }
        }
    }

    /** Whether a bundled file is new, or has changed while the admin's copy was never edited. */
    private fun shouldCopy(file: File, copiedVersion: String?, bundledVersion: String): Boolean {
        if (!file.exists())
            return copiedVersion == null

        return copiedVersion != null && copiedVersion != bundledVersion && hash(file.readBytes()) == copiedVersion
    }

    private fun hash(contents: ByteArray): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contents))

    companion object {
        private val YAML_EXTENSIONS = setOf("yml", "yaml")

        /** Every YAML file in a folder of the plugin's data folder and its subfolders, sorted by path. */
        fun filesIn(plugin: JavaPlugin, folder: String): List<File> =
            File(plugin.dataFolder, folder).walkTopDown()
                .filter { it.isFile && isYaml(it) }
                .sortedBy { it.path }
                .toList()

        private fun isYaml(file: File): Boolean = file.extension.lowercase() in YAML_EXTENSIONS
    }
}
