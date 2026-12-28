package com.vaporsquid.currencycamera

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker.Result
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.vaporsquid.currencycamera.data.remote.FetchCurrencyDataTask
import com.vaporsquid.currencycamera.service.RefreshWorker
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class RefreshWorkerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val fetchTask = mockk<FetchCurrencyDataTask>()
    private lateinit var realFetchTask: FetchCurrencyDataTask

    @Before
    fun setUp() {
        // The worker gets the task from the Koin graph the app started; swap in the fake.
        realFetchTask = GlobalContext.get().get()
        loadKoinModules(module { single { fetchTask } })
    }

    @After
    fun tearDown() {
        loadKoinModules(module { single { realFetchTask } })
    }

    private fun runWorker(attempt: Int): Result = runBlocking {
        TestListenableWorkerBuilder<RefreshWorker>(context)
            .setRunAttemptCount(attempt)
            .build()
            .doWork()
    }

    @Test
    fun succeedsWhenTheRefreshWorks() {
        coEvery { fetchTask.refresh() } returns true
        assertEquals(Result.success(), runWorker(attempt = 0))
    }

    @Test
    fun retriesAFailedRefreshUntilTheLastAttempt() {
        coEvery { fetchTask.refresh() } returns false
        for (attempt in 0 until RefreshWorker.MAX_RETRIES) {
            assertEquals("attempt $attempt", Result.retry(), runWorker(attempt))
        }
    }

    @Test
    fun givesUpAfterTheLastAttempt() {
        coEvery { fetchTask.refresh() } returns false
        assertEquals(Result.failure(), runWorker(attempt = RefreshWorker.MAX_RETRIES))
    }

    @Test
    fun scheduleKeepsASingleDailyJobAcrossLaunches() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        )
        val workManager = WorkManager.getInstance(context)

        RefreshWorker.schedule(workManager)
        val first = workManager.getWorkInfosForUniqueWork(RefreshWorker.REFRESH_WORK_NAME).get().single()

        // A second app launch schedules again.
        RefreshWorker.schedule(workManager)
        val infos = workManager.getWorkInfosForUniqueWork(RefreshWorker.REFRESH_WORK_NAME).get()

        val job = infos.single()
        assertEquals("the existing job is kept, not replaced", first.id, job.id)
        assertEquals(WorkInfo.State.ENQUEUED, job.state)
        assertEquals(NetworkType.CONNECTED, job.constraints.requiredNetworkType)
        assertEquals(TimeUnit.DAYS.toMillis(1), job.periodicityInfo?.repeatIntervalMillis)
    }
}
