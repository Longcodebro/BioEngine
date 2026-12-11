package com.bioengine.core.db

import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Types

/**
 * Pure JVM SQLite implementation backed by `org.xerial:sqlite-jdbc` for `:core` tests.
 */
class JvmSqliteDatabase(
    jdbcUrl: String = "jdbc:sqlite::memory:"
) : SqlDatabase {

    private val connection: Connection = DriverManager.getConnection(jdbcUrl).apply {
        createStatement().use { stmt ->
            stmt.execute("PRAGMA foreign_keys = ON;")
        }
    }

    private var txDepth: Int = 0

    override fun execute(sql: String, args: List<Any?>) {
        connection.prepareStatement(sql).use { stmt ->
            bindArgs(stmt, args)
            stmt.execute()
        }
    }

    override fun insertAndReturnRowId(sql: String, args: List<Any?>): Long {
        connection.prepareStatement(sql).use { stmt ->
            bindArgs(stmt, args)
            stmt.executeUpdate()
        }
        return queryOne("SELECT last_insert_rowid()") { it.getLong(0) } ?: -1L
    }

    override fun <T> query(
        sql: String,
        args: List<Any?>,
        mapper: (SqlCursor) -> T
    ): List<T> {
        val results = mutableListOf<T>()
        connection.prepareStatement(sql).use { stmt ->
            bindArgs(stmt, args)
            stmt.executeQuery().use { rs ->
                val cursor = JdbcSqlCursor(rs)
                while (rs.next()) {
                    results.add(mapper(cursor))
                }
            }
        }
        return results
    }

    override fun <T> queryOne(
        sql: String,
        args: List<Any?>,
        mapper: (SqlCursor) -> T
    ): T? {
        connection.prepareStatement(sql).use { stmt ->
            bindArgs(stmt, args)
            stmt.executeQuery().use { rs ->
                if (!rs.next()) return null
                return mapper(JdbcSqlCursor(rs))
            }
        }
    }

    override fun <T> inTransaction(block: () -> T): T {
        val isOuter = txDepth == 0
        if (isOuter) {
            connection.createStatement().use { it.execute("BEGIN IMMEDIATE") }
        }
        txDepth++
        var committed = false
        try {
            val result = block()
            if (isOuter) {
                connection.createStatement().use { it.execute("COMMIT") }
                committed = true
            }
            return result
        } finally {
            txDepth--
            if (isOuter && !committed) {
                runCatching {
                    connection.createStatement().use { it.execute("ROLLBACK") }
                }
            }
        }
    }

    override fun close() {
        if (!connection.isClosed) {
            connection.close()
        }
    }

    private fun bindArgs(stmt: PreparedStatement, args: List<Any?>) {
        args.forEachIndexed { idx, value ->
            val paramIndex = idx + 1
            when (value) {
                null -> stmt.setNull(paramIndex, Types.NULL)
                is String -> stmt.setString(paramIndex, value)
                is Int -> stmt.setInt(paramIndex, value)
                is Long -> stmt.setLong(paramIndex, value)
                is Double -> stmt.setDouble(paramIndex, value)
                is Float -> stmt.setDouble(paramIndex, value.toDouble())
                is Boolean -> stmt.setInt(paramIndex, if (value) 1 else 0)
                else -> throw IllegalArgumentException("Unsupported SQL bind type: ${value::class.java}")
            }
        }
    }

    private class JdbcSqlCursor(private val rs: ResultSet) : SqlCursor {
        override fun getString(index: Int): String = rs.getString(index + 1)
        override fun getStringOrNull(index: Int): String? = rs.getString(index + 1)
        override fun getInt(index: Int): Int = rs.getInt(index + 1)
        override fun getIntOrNull(index: Int): Int? {
            val value = rs.getInt(index + 1)
            return if (rs.wasNull()) null else value
        }
        override fun getLong(index: Int): Long = rs.getLong(index + 1)
        override fun getLongOrNull(index: Int): Long? {
            val value = rs.getLong(index + 1)
            return if (rs.wasNull()) null else value
        }
        override fun getDouble(index: Int): Double = rs.getDouble(index + 1)
        override fun getDoubleOrNull(index: Int): Double? {
            val value = rs.getDouble(index + 1)
            return if (rs.wasNull()) null else value
        }
        override fun isNull(index: Int): Boolean = rs.getObject(index + 1) == null
    }
}
