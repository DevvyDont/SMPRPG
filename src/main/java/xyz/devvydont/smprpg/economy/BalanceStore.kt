package xyz.devvydont.smprpg.economy

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Persists player balances in a SQLite database.
 *
 * Every balance is held in memory, so reads are safe and cheap from any thread. Writes reach the database before they
 * become visible in memory, so a crash can never leave the server showing money that was not saved.
 *
 * Opening a damaged database throws instead of starting empty, which would silently wipe every balance.
 */
class BalanceStore(databaseFile: File) : AutoCloseable {

    private val connection: Connection = DriverManager.getConnection("jdbc:sqlite:${databaseFile.path}")
    private val balances = ConcurrentHashMap<UUID, Long>()

    init {
        try {
            prepareDatabase()
            loadBalances()
        } catch (exception: SQLException) {
            connection.close()
            throw exception
        }
    }

    /**
     * @return The stored balance, or null if this player's balance has never changed.
     */
    operator fun get(player: UUID): Long? {
        return balances[player]
    }

    /**
     * Saves new balances in a single transaction: either all of them are stored, or none are.
     *
     * @throws SQLException When the database rejected the change. No balance is modified in that case.
     */
    @Synchronized
    @Throws(SQLException::class)
    fun save(changes: Map<UUID, Long>) {
        try {
            connection.prepareStatement(UPSERT_BALANCE).use { statement ->
                for ((player, balance) in changes) {
                    statement.setString(1, player.toString())
                    statement.setLong(2, balance)
                    statement.addBatch()
                }
                statement.executeBatch()
            }
            connection.commit()
        } catch (exception: SQLException) {
            connection.rollback()
            throw exception
        }
        balances.putAll(changes)
    }

    @Synchronized
    override fun close() {
        connection.close()
    }

    private fun prepareDatabase() {
        connection.createStatement().use { statement ->
            statement.execute("PRAGMA journal_mode = WAL")
            statement.execute("PRAGMA synchronous = NORMAL")
            statement.execute(CREATE_TABLE)
        }
        connection.autoCommit = false
    }

    private fun loadBalances() {
        connection.createStatement().use { statement ->
            statement.executeQuery(SELECT_BALANCES).use { rows ->
                while (rows.next())
                    balances[UUID.fromString(rows.getString(1))] = rows.getLong(2)
            }
        }
        connection.commit()
    }

    private companion object {
        const val CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS balances (player TEXT PRIMARY KEY NOT NULL, coins INTEGER NOT NULL CHECK (coins >= 0))"
        const val SELECT_BALANCES = "SELECT player, coins FROM balances"
        const val UPSERT_BALANCE =
            "INSERT INTO balances (player, coins) VALUES (?, ?) ON CONFLICT (player) DO UPDATE SET coins = excluded.coins"
    }
}
