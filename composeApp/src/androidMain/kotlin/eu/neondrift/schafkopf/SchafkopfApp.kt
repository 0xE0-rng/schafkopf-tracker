package eu.neondrift.schafkopf

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class SchafkopfApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@SchafkopfApp)
            // modules(appModule)
        }
    }
}
