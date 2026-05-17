package eu.neondrift.schafkopf

import android.app.Application
import eu.neondrift.schafkopf.di.androidModule
import eu.neondrift.schafkopf.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class SchafkopfApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@SchafkopfApp)
            modules(androidModule, appModule)
        }
    }
}
