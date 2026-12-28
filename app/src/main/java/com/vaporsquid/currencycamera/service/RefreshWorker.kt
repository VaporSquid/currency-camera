package com.vaporsquid.currencycamera.service

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vaporsquid.currencycamera.data.remote.FetchCurrencyDataTask
import org.koin.java.KoinJavaComponent.inject
import java.util.concurrent.TimeUnit

/**
 * Background job that downloads the latest exchange rates from the app's backend and saves them
 * to the database. Scheduled to run daily by [schedule].
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val fetchCurrencyDataTask: FetchCurrencyDataTask by inject(FetchCurrencyDataTask::class.java)

    /**
     * Waits for the fetch to finish, so the process isn't stopped part way through. A failure is
     * retried with WorkManager's backoff a few times; after that the next daily run tries again.
     *
     * @return success if new rates were stored, retry for the first [MAX_RETRIES] failures,
     *         failure after that.
     */
    override suspend fun doWork(): Result = when {
        fetchCurrencyDataTask.refresh() -> Result.success()
        runAttemptCount < MAX_RETRIES -> Result.retry()
        else -> Result.failure()
    }

    companion object {
        const val MAX_RETRIES = 3
        const val REFRESH_WORK_NAME = "CurrencyRateRefresh"
        private const val LEGACY_REFRESH_WORKER_TAG = "NetworkRefresh"

        /**
         * Schedules the daily refresh as unique work, so calling this on every app launch doesn't
         * reset the schedule or add duplicates. Runs only with a network connection, and also
         * cancels the job older app versions scheduled under a tag.
         *
         * @param workManager The WorkManager to schedule with.
         */
        fun schedule(workManager: WorkManager) {
            workManager.cancelAllWorkByTag(LEGACY_REFRESH_WORKER_TAG)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val refreshWorkRequest = PeriodicWorkRequestBuilder<RefreshWorker>(1, TimeUnit.DAYS)
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniquePeriodicWork(
                REFRESH_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                refreshWorkRequest
            )
        }
    }
}
