package com.bioengine.core.db

/**
 * Pure Kotlin abstraction over local SQLite storage.
 * Column indices in [SqlCursor] are strictly 0-based across all implementations.
 */
interface SqlCursor {
    fun getString(index: Int): String
    fun getStringOrNull(index: Int): String?
    fun getInt(index: Int): Int
    fun getIntOrNull(index: Int): Int?
    fun getLong(index: Int): Long
    fun getLongOrNull(index: Int): Long?
    fun getDouble(index: Int): Double
    fun getDoubleOrNull(index: Int): Double?
    fun isNull(index: Int): Boolean
}

interface SqlDatabase : AutoCloseable {
    fun execute(sql: String, args: List<Any?> = emptyList())

    fun insertAndReturnRowId(sql: String, args: List<Any?> = emptyList()): Long

    fun <T> query(
        sql: String,
        args: List<Any?> = emptyList(),
        mapper: (SqlCursor) -> T
    ): List<T>

    fun <T> queryOne(
        sql: String,
        args: List<Any?> = emptyList(),
        mapper: (SqlCursor) -> T
    ): T?

    /**
     * Executes [block] inside an ACID transaction (`BEGIN IMMEDIATE`) with automatic
     * rollback in `try/finally` if an exception is thrown. Supports re-entrant nesting.
     */
    fun <T> inTransaction(block: () -> T): T
}
