package com.bioengine.app.db

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.bioengine.core.db.SchemaV1
import com.bioengine.core.db.SqlCursor
import com.bioengine.core.db.SqlDatabase

/**
 * Pure SQLite Android implementation using [SQLiteOpenHelper] with WAL mode
 * and foreign key constraints enabled.
 */
class AndroidSqlDatabase(
    context: Context,
    databaseName: String? = "bioengine.db"
) : SqlDatabase {

    private val helper = object : SQLiteOpenHelper(context, databaseName, null, SchemaV1.VERSION) {
        override fun onConfigure(db: SQLiteDatabase) {
            super.onConfigure(db)
            db.setForeignKeyConstraintsEnabled(true)
            db.enableWriteAheadLogging()
        }

        override fun onCreate(db: SQLiteDatabase) {
            SchemaV1.ddlStatements.forEach { sql -> db.execSQL(sql) }
            db.execSQL(SchemaV1.seedUserStateSql)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Schema v1 initial release; future migrations go here cleanly.
            onCreate(db)
        }
    }

    override fun execute(sql: String, args: List<Any?>) {
        val db = helper.writableDatabase
        if (args.isEmpty()) {
            db.execSQL(sql)
        } else {
            db.compileStatement(sql).use { stmt ->
                bindStatementArgs(stmt, args)
                stmt.execute()
            }
        }
    }

    override fun insertAndReturnRowId(sql: String, args: List<Any?>): Long {
        val db = helper.writableDatabase
        return db.compileStatement(sql).use { stmt ->
            bindStatementArgs(stmt, args)
            stmt.executeInsert()
        }
    }

    override fun <T> query(
        sql: String,
        args: List<Any?>,
        mapper: (SqlCursor) -> T
    ): List<T> {
        val db = helper.readableDatabase
        val selectionArgs = args.map { argToSelectionString(it) }.toTypedArray()
        val results = mutableListOf<T>()
        db.rawQuery(sql, selectionArgs).use { cursor ->
            val adapter = AndroidSqlCursor(cursor)
            while (cursor.moveToNext()) {
                results.add(mapper(adapter))
            }
        }
        return results
    }

    override fun <T> queryOne(
        sql: String,
        args: List<Any?>,
        mapper: (SqlCursor) -> T
    ): T? {
        val db = helper.readableDatabase
        val selectionArgs = args.map { argToSelectionString(it) }.toTypedArray()
        db.rawQuery(sql, selectionArgs).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return mapper(AndroidSqlCursor(cursor))
        }
    }

    override fun <T> inTransaction(block: () -> T): T {
        val db = helper.writableDatabase
        // In WAL mode, beginTransactionNonExclusive executes BEGIN IMMEDIATE
        db.beginTransactionNonExclusive()
        return try {
            val result = block()
            db.setTransactionSuccessful()
            result
        } finally {
            db.endTransaction()
        }
    }

    override fun close() {
        helper.close()
    }

    private fun bindStatementArgs(stmt: android.database.sqlite.SQLiteStatement, args: List<Any?>) {
        args.forEachIndexed { idx, value ->
            val bindIndex = idx + 1
            when (value) {
                null -> stmt.bindNull(bindIndex)
                is String -> stmt.bindString(bindIndex, value)
                is Int -> stmt.bindLong(bindIndex, value.toLong())
                is Long -> stmt.bindLong(bindIndex, value)
                is Double -> stmt.bindDouble(bindIndex, value)
                is Float -> stmt.bindDouble(bindIndex, value.toDouble())
                is Boolean -> stmt.bindLong(bindIndex, if (value) 1L else 0L)
                else -> throw IllegalArgumentException("Unsupported SQL bind type: ${value::class.java}")
            }
        }
    }

    private fun argToSelectionString(value: Any?): String = when (value) {
        null -> ""
        is Boolean -> if (value) "1" else "0"
        else -> value.toString()
    }

    private class AndroidSqlCursor(private val cursor: Cursor) : SqlCursor {
        override fun getString(index: Int): String = cursor.getString(index)
        override fun getStringOrNull(index: Int): String? =
            if (cursor.isNull(index)) null else cursor.getString(index)
        override fun getInt(index: Int): Int = cursor.getInt(index)
        override fun getIntOrNull(index: Int): Int? =
            if (cursor.isNull(index)) null else cursor.getInt(index)
        override fun getLong(index: Int): Long = cursor.getLong(index)
        override fun getLongOrNull(index: Int): Long? =
            if (cursor.isNull(index)) null else cursor.getLong(index)
        override fun getDouble(index: Int): Double = cursor.getDouble(index)
        override fun getDoubleOrNull(index: Int): Double? =
            if (cursor.isNull(index)) null else cursor.getDouble(index)
        override fun isNull(index: Int): Boolean = cursor.isNull(index)
    }
}
