package com.divinemaginmc.zovex.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.divinemaginmc.zovex.data.db.migrations.Migration_6_7
import com.divinemaginmc.zovex.data.db.migrations.Migration_11_12
import com.divinemaginmc.zovex.data.db.migrations.Migration_13_14
import com.divinemaginmc.zovex.data.db.migrations.Migration_14_15
import com.divinemaginmc.zovex.data.db.migrations.Migration_15_16
import com.divinemaginmc.zovex.data.db.migrations.Migration_23_24
import com.divinemaginmc.zovex.data.db.migrations.Migration_30_31

/** Shared schema, migrations and extensions for the app and staged backup validation. */
internal object AppDatabaseFactory {
    fun create(context: Context, name: String = SQLiteConfiguration.DATABASE_NAME): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, name)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addMigrations(Migration_6_7, Migration_11_12, Migration_13_14, Migration_14_15, Migration_15_16, Migration_23_24, Migration_30_31)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    // Best-effort FTS setup: a failure here (FTS5 module unavailable) must
                    // degrade search, not crash every single app launch by throwing out of
                    // onOpen and failing the whole database open.
                    try {
                        migrateLegacyFtsTokenizer(db)
                        db.execSQL(com.divinemaginmc.zovex.data.db.fts.MESSAGE_FTS_CREATE_SQL.trimIndent())
                    } catch (e: Exception) {
                        android.util.Log.e("DataSourceModule", "onOpen: message_fts setup failed", e)
                    }
                }
            })
            .openHelperFactory(SQLiteConfiguration.openHelperFactory(context))
            .build()

    /**
     * One-time migration: builds before the jieba/libsimple removal created message_fts with
     * `tokenize = 'simple'`, which only the now-deleted native extension can service. Detect
     * that stored DDL, drop the table, and recreate it with the current tokenizer — the index
     * is repopulated lazily by [com.divinemaginmc.zovex.data.repository.ConversationRepository.ensureIndexed]
     * when the search screen opens.
     */
    private fun migrateLegacyFtsTokenizer(db: SupportSQLiteDatabase) {
        db.query("SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'message_fts'").use { cursor ->
            if (!cursor.moveToFirst()) return
            val stored = cursor.getString(0) ?: return
            if (!stored.contains("tokenize")) return
        }
        db.execSQL("DROP TABLE IF EXISTS message_fts")
        android.util.Log.i("DataSourceModule", "message_fts rebuilt with default tokenizer (legacy 'simple' removed)")
    }
}
