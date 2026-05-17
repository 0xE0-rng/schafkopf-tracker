package eu.neondrift.schafkopf.di

import eu.neondrift.schafkopf.data.AndroidDatabaseDriverFactory
import eu.neondrift.schafkopf.data.DatabaseDriverFactory
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val androidModule = module {
    single<DatabaseDriverFactory> {
        AndroidDatabaseDriverFactory(androidContext())
    }
}
