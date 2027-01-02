package xyz.devvydont.smprpg

import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import xyz.devvydont.smprpg.economy.BalanceStore
import java.io.File
import java.sql.SQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BalanceStoreTest {

    @TempDir
    lateinit var folder: File

    private val databaseFile get() = File(folder, "economy.db")
    private val alice = UUID(0, 1)
    private val bob = UUID(0, 2)

    @Test
    fun `a player without a saved balance has none`() {
        BalanceStore(databaseFile).use { assertNull(it[alice]) }
    }

    @Test
    fun `balances survive reopening the database`() {
        BalanceStore(databaseFile).use {
            it.save(mapOf(alice to 100L))
            it.save(mapOf(alice to LARGE_BALANCE, bob to 0L))
        }
        BalanceStore(databaseFile).use {
            assertEquals(LARGE_BALANCE, it[alice])
            assertEquals(0L, it[bob])
        }
    }

    @Test
    fun `a transfer with an invalid side changes neither player`() {
        BalanceStore(databaseFile).use {
            it.save(mapOf(alice to 100L, bob to 50L))
            assertThrows<SQLException> { it.save(linkedMapOf(alice to 200L, bob to -50L)) }
            assertEquals(100L, it[alice])
            assertEquals(50L, it[bob])
            it.save(mapOf(bob to 60L))
        }
        BalanceStore(databaseFile).use {
            assertEquals(100L, it[alice])
            assertEquals(60L, it[bob])
        }
    }

    @Test
    fun `a damaged database is not silently replaced`() {
        databaseFile.writeText("this is not a database, and it is longer than one header".repeat(50))
        assertThrows<SQLException> { BalanceStore(databaseFile) }
    }

    private companion object {
        /** More than fits in an Int. */
        const val LARGE_BALANCE = 5_000_000_000L
    }
}
