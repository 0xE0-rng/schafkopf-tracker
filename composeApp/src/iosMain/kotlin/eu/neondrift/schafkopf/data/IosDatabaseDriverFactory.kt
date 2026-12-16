package eu.neondrift.schafkopf.data

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseConfiguration
import eu.neondrift.schafkopf.db.SchafkopfDatabase

class IosDatabaseDriverFactory : DatabaseDriverFactory {
    override fun create(): SqlDriver {
        return NativeSqliteDriver(
            schema = SchafkopfDatabase.Schema.synchronous(),
            name = "schafkopf.db",
            onConfiguration = { config ->
                config.copy(
                    extendedConfig = DatabaseConfiguration.Extended(foreignKeyConstraints = true),
                )
            },
        )
    }
}
