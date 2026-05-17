package eu.neondrift.schafkopf.data

import android.content.Context
import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import eu.neondrift.schafkopf.db.SchafkopfDatabase

class AndroidDatabaseDriverFactory(private val context: Context) : DatabaseDriverFactory {
    override fun create(): SqlDriver {
        return AndroidSqliteDriver(SchafkopfDatabase.Schema.synchronous(), context, "schafkopf.db")
    }
}
