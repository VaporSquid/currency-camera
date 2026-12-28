package com.devsquid.convertercamera

import android.app.Application
import androidx.work.WorkManager
import com.devsquid.convertercamera.di.appModules
import com.devsquid.convertercamera.service.RefreshWorker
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
