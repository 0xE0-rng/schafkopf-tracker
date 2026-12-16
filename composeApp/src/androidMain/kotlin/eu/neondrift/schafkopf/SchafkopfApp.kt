package eu.neondrift.schafkopf

import android.app.Application
import android.content.pm.ApplicationInfo
import eu.neondrift.schafkopf.di.androidModule
import eu.neondrift.schafkopf.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class SchafkopfApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        startKoin {
            if (isDebuggable) androidLogger()
            androidContext(this@SchafkopfApp)
            modules(androidModule, appModule)
        }
    }
}
