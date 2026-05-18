package eu.neondrift.schafkopf.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import eu.neondrift.schafkopf.db.SchafkopfDatabase

class AndroidDatabaseDriverFactory(private val context: Context) : DatabaseDriverFactory {
    override fun create(): SqlDriver {
        return AndroidSqliteDriver(
            schema = SchafkopfDatabase.Schema.synchronous(),
            context = context,
            name = "schafkopf.db",
            callback = object : AndroidSqliteDriver.Callback(SchafkopfDatabase.Schema.synchronous()) {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    db.execSQL("PRAGMA foreign_keys = ON")
                }
            },
        )
    }
}
