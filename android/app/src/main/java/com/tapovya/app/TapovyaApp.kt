package com.tapovya.app

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.tapovya.app.core.ai.CoachService
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.data.db.TapovyaDatabase
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.core.data.sync.SyncWorker
import com.tapovya.app.core.util.Notifications
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.context.startKoin
import org.koin.core.context.GlobalContext
import org.koin.dsl.module
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

val appModule = module {
    single { TapovyaDatabase.get(androidContext()) }
    single { SettingsStore(androidContext()) }
    single { AppRepository(androidContext(), get(), get()) }
    single { CoachService(get(), get(), get()) }
    viewModel { com.tapovya.app.feature.products.ProductEntryViewModel(get(), get()) }
}

class TapovyaApp : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@TapovyaApp)
            modules(appModule)
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            GlobalContext.get().get<SettingsStore>().migrateLegacyToken()
        }
        Notifications.ensureChannel(this)
        // Periodic background sync (no-op unless a server is configured in Settings).
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            SyncWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).build(),
        )
    }
}
