package eu.neondrift.schafkopf

import androidx.compose.ui.window.ComposeUIViewController
import eu.neondrift.schafkopf.data.IosDatabaseDriverFactory
import eu.neondrift.schafkopf.data.DatabaseDriverFactory
import eu.neondrift.schafkopf.di.appModule
import eu.neondrift.schafkopf.ui.SchafkopfNavHost
import eu.neondrift.schafkopf.ui.theme.SchafkopfTheme
import org.koin.core.context.startKoin
import org.koin.dsl.module

fun MainViewController() = ComposeUIViewController {
    SchafkopfTheme {
        SchafkopfNavHost()
    }
}

fun initKoinIos() {
    startKoin {
        modules(
            module {
                single<DatabaseDriverFactory> { IosDatabaseDriverFactory() }
            },
            appModule,
        )
    }
}
