package eu.neondrift.schafkopf.di

import eu.neondrift.schafkopf.data.DatabaseDriverFactory
import eu.neondrift.schafkopf.data.SessionImportService
import eu.neondrift.schafkopf.data.repository.ModifierRepository
import eu.neondrift.schafkopf.data.repository.PlayerRepository
import eu.neondrift.schafkopf.data.repository.RoundRepository
import eu.neondrift.schafkopf.data.repository.RulesetRepository
import eu.neondrift.schafkopf.data.repository.SessionRepository
import eu.neondrift.schafkopf.data.repository.SettingsRepository
import eu.neondrift.schafkopf.db.SchafkopfDatabase
import eu.neondrift.schafkopf.ui.viewmodel.PlayerDetailViewModel
import eu.neondrift.schafkopf.ui.viewmodel.PlayerListViewModel
import eu.neondrift.schafkopf.ui.viewmodel.RecordRoundViewModel
import eu.neondrift.schafkopf.ui.viewmodel.RulesetEditorViewModel
import eu.neondrift.schafkopf.ui.viewmodel.SessionDetailViewModel
import eu.neondrift.schafkopf.ui.viewmodel.SessionEditViewModel
import eu.neondrift.schafkopf.ui.viewmodel.SessionListViewModel
import eu.neondrift.schafkopf.ui.viewmodel.SettingsViewModel
import eu.neondrift.schafkopf.ui.viewmodel.SyncViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single<SchafkopfDatabase> {
        val driver = get<DatabaseDriverFactory>().create()
        SchafkopfDatabase(driver)
    }

    single { PlayerRepository(get()) }
    single { ModifierRepository(get()) }
    single { SessionRepository(get()) }
    single { RoundRepository(get()) }
    single {
        SettingsRepository(get()).also { repo ->
            CoroutineScope(Dispatchers.Default).launch { repo.init() }
        }
    }
    single {
        RulesetRepository(get(), get()).also { repo ->
            CoroutineScope(Dispatchers.Default).launch {
                repo.seedDefaultIfEmpty()
            }
        }
    }
    single { SessionImportService(get(), get(), get(), get(), get()) }

    viewModel { SessionListViewModel(get(), get()) }
    viewModel { params -> SessionDetailViewModel(params.get(), get(), get(), get(), get()) }
    viewModel { params -> RecordRoundViewModel(params.get(), get(), get(), get(), get()) }
    viewModel { PlayerListViewModel(get()) }
    viewModel { params -> PlayerDetailViewModel(params.get(), get()) }
    viewModel { params -> RulesetEditorViewModel(params.get(), get(), get()) }
    viewModel { params -> SessionEditViewModel(params.get(), get(), get()) }
    viewModel { SettingsViewModel(get(), get()) }
    viewModel { SyncViewModel(get(), get(), get()) }
}
