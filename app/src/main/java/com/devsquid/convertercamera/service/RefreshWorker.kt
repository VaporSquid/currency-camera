package com.devsquid.convertercamera.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.devsquid.convertercamera.data.remote.FetchCurrencyDataTask
import org.koin.java.KoinJavaComponent.inject

/**
 * Worker class that fetches currency data from Open Exchange Rates API.
 * Saves received data to database
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val fetchCurrencyDataTask: FetchCurrencyDataTask by inject(FetchCurrencyDataTask::class.java)

    /**
     * Waits for the fetch to finish, so the process isn't stopped part way through. A failure is
     * retried with WorkManager's backoff a few times; after that the next daily run tries again.
     */
    override suspend fun doWork(): Result = when {
        fetchCurrencyDataTask.refresh() -> Result.success()
        runAttemptCount < MAX_RETRIES -> Result.retry()
        else -> Result.failure()
    }

    companion object {
        private const val MAX_RETRIES = 3
    }
}
