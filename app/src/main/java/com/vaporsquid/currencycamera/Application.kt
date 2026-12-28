package com.vaporsquid.currencycamera

import android.app.Application
import androidx.work.WorkManager
import com.vaporsquid.currencycamera.di.appModules
import com.vaporsquid.currencycamera.service.RefreshWorker
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext.startKoin

class Application : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(applicationContext)
            modules(appModules)
        }

        RefreshWorker.schedule(WorkManager.getInstance(this))
    }
}
