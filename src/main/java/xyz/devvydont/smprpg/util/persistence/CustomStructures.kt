package xyz.devvydont.smprpg.util.persistence

import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import org.bukkit.NamespacedKey
import org.bukkit.generator.structure.Structure

/**
 * Structures that are added by our datapack.
 *
 * These are kept out of [KeyStore] on purpose. Enchantments use [KeyStore] while the server is still loading its
 * registries in parallel, and looking up a structure at that point either crashes startup or finds nothing.
 * Only use this after the server has finished loading its registries.
 */
object CustomStructures {

    private const val NAMESPACE = "smprpg"

    @JvmField
    val CASTLE_DWELLING: Structure = structure("castle_dwelling")

    private fun structure(name: String): Structure {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.STRUCTURE).getOrThrow(NamespacedKey(NAMESPACE, name))
    }
}
