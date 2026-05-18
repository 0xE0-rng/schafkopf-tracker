package eu.neondrift.schafkopf.data.repository

import eu.neondrift.schafkopf.db.SchafkopfDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class SettingsRepository(private val db: SchafkopfDatabase) {

    private val _defaultCentsPerPoint = MutableStateFlow(1)
    val defaultCentsPerPoint: StateFlow<Int> = _defaultCentsPerPoint.asStateFlow()

    private val _displayInCents = MutableStateFlow(false)
    val displayInCents: StateFlow<Boolean> = _displayInCents.asStateFlow()

    suspend fun init() = withContext(Dispatchers.IO) {
        _defaultCentsPerPoint.value = db.schafkopfQueries
            .getAppSetting("default_cents_per_point").executeAsOneOrNull()?.toIntOrNull() ?: 1
        _displayInCents.value = db.schafkopfQueries
            .getAppSetting("display_in_cents").executeAsOneOrNull() == "true"
    }

    suspend fun getDefaultCentsPerPoint(): Int = _defaultCentsPerPoint.value

    suspend fun setDefaultCentsPerPoint(value: Int) = withContext(Dispatchers.IO) {
        _defaultCentsPerPoint.value = value
        db.schafkopfQueries.deleteAppSetting("default_cents_per_point")
        db.schafkopfQueries.insertAppSetting("default_cents_per_point", value.toString())
    }

    suspend fun setDisplayInCents(value: Boolean) = withContext(Dispatchers.IO) {
        _displayInCents.value = value
        db.schafkopfQueries.deleteAppSetting("display_in_cents")
        db.schafkopfQueries.insertAppSetting("display_in_cents", value.toString())
    }
}
