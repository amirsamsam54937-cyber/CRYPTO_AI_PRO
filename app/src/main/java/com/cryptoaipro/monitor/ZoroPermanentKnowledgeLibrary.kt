package com.cryptoaipro.monitor

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject

/**
 * Permanent, append-only local knowledge journal.
 * No retention cap or automatic pruning: every accepted lesson/outcome/decision is preserved.
 * This is a local library, not cloud backup; uninstalling app or clearing app data removes it.
 */
internal object ZoroPermanentKnowledgeLibrary {
    private const val DB_NAME = "tenaxis_permanent_knowledge.db"
    private const val DB_VERSION = 1
    private const val TABLE = "knowledge_events"

    @Volatile private var databaseHelper: Helper? = null

    private fun helper(context: Context): Helper =
        databaseHelper ?: synchronized(this) {
            databaseHelper ?: Helper(context.applicationContext).also { databaseHelper = it }
        }

    private class Helper(context: Context) : SQLiteOpenHelper(
        context.applicationContext, DB_NAME, null, DB_VERSION
    ) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE $TABLE (" +
                    "id TEXT PRIMARY KEY NOT NULL," +
                    "kind TEXT NOT NULL," +
                    "created_at INTEGER NOT NULL," +
                    "symbol TEXT NOT NULL DEFAULT ''," +
                    "timeframe TEXT NOT NULL DEFAULT ''," +
                    "payload TEXT NOT NULL)"
            )
            db.execSQL("CREATE INDEX idx_knowledge_kind_time ON $TABLE(kind, created_at)")
            db.execSQL("CREATE INDEX idx_knowledge_symbol_time ON $TABLE(symbol, created_at)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Future schema migrations must preserve existing rows.
        }
    }

    data class Status(val total: Long, val lessons: Long, val outcomes: Long, val decisions: Long)

    @Synchronized
    fun append(
        context: Context,
        id: String,
        kind: String,
        payload: JSONObject,
        createdAt: Long = System.currentTimeMillis()
    ): Boolean {
        require(id.isNotBlank() && kind.isNotBlank())
        val db = helper(context).writableDatabase
        val values = ContentValues().apply {
            put("id", id)
            put("kind", kind)
            put("created_at", createdAt)
            put("symbol", payload.optString("symbol", ""))
            put("timeframe", payload.optString("timeframe", ""))
            put("payload", payload.toString())
        }
        return db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1L
    }

    fun status(context: Context): Status {
        val db = helper(context).readableDatabase
        fun count(where: String = "1=1"): Long =
            db.rawQuery("SELECT COUNT(*) FROM $TABLE WHERE $where", null).use {
                if (it.moveToFirst()) it.getLong(0) else 0L
            }
        return Status(count(), count("kind='chart_lesson'"), count("kind='chart_outcome'"),
            count("kind='signal_observation'"))
    }

    fun recent(context: Context, limit: Int = 100, kind: String? = null): List<JSONObject> {
        val safeLimit = limit.coerceIn(1, 1000)
        val db = Helper(context).readableDatabase
        val sql = if (kind.isNullOrBlank())
            "SELECT payload FROM $TABLE ORDER BY created_at DESC LIMIT ?"
        else "SELECT payload FROM $TABLE WHERE kind=? ORDER BY created_at DESC LIMIT ?"
        val args = if (kind.isNullOrBlank()) arrayOf(safeLimit.toString())
            else arrayOf(kind, safeLimit.toString())
        return db.rawQuery(sql, args).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    runCatching { JSONObject(cursor.getString(0)) }.getOrNull()?.let(::add)
                }
            }
        }
    }
}
