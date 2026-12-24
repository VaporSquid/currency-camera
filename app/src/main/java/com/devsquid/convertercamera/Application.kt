package com.devsquid.convertercamera

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.devsquid.convertercamera.di.appModule
import com.devsquid.convertercamera.di.ocrModule
import com.devsquid.convertercamera.di.roomModule
import com.devsquid.convertercamera.service.RefreshWorker
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext.startKoin
import java.util.concurrent.TimeUnit

class Application : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(applicationContext)
            modules(roomModule, appModule, ocrModule)
        }

        val workManager = WorkManager.getInstance(this)
        workManager.cancelAllWorkByTag(LEGACY_REFRESH_WORKER_TAG)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val refreshWorkRequest = PeriodicWorkRequestBuilder<RefreshWorker>(1, TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()
        // Unique work so relaunching the app doesn't reset the schedule or add duplicates.
        workManager.enqueueUniquePeriodicWork(
            REFRESH_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            refreshWorkRequest
        )
    }

    companion object {
        const val REFRESH_WORK_NAME = "CurrencyRateRefresh"
        private const val LEGACY_REFRESH_WORKER_TAG = "NetworkRefresh"
    }
}
