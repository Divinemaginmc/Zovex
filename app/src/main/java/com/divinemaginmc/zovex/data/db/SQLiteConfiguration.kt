package com.divinemaginmc.zovex.data.db

import android.content.Context
import io.requery.android.database.sqlite.RequerySQLiteOpenHelperFactory
import io.requery.android.database.sqlite.SQLiteDatabaseConfiguration

/** Shared open-helper configuration for the live database and backup validation. */
internal object SQLiteConfiguration {
    const val DATABASE_NAME = "zovex"


    fun openHelperFactory(context: Context) = RequerySQLiteOpenHelperFactory(
        listOf(RequerySQLiteOpenHelperFactory.ConfigurationOptions { configure(context, it) })
    )
}
