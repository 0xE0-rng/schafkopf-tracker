package eu.neondrift.schafkopf.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import eu.neondrift.schafkopf.db.SchafkopfDatabase

class IosDatabaseDriverFactory : DatabaseDriverFactory {
    override fun create(): SqlDriver {
        return NativeSqliteDriver(SchafkopfDatabase.Schema, "schafkopf.db")
    }
}
