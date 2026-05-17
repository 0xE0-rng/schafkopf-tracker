package eu.neondrift.schafkopf.data

import app.cash.sqldelight.db.SqlDriver

// TODO: implement WebWorkerDriver for wasmJs
class WasmDatabaseDriverFactory : DatabaseDriverFactory {
    override fun create(): SqlDriver {
        throw UnsupportedOperationException("WebWorkerDriver not yet implemented for wasmJs")
    }
}
