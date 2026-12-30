package com.example.n1readinglock.scheduler

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.n1readinglock.N1ReadingLockApp
import com.example.n1readinglock.data.ContentSource
import java.util.concurrent.TimeUnit

class PrefetchWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? N1ReadingLockApp ?: return Result.failure()
        return try {
            app.repository.cleanupOldSessions()
            val loadResult = app.repository.prefetchNextSession()
            if (loadResult.source == ContentSource.FALLBACK && app.repository.hasApiKey) {
                Result.retry()
            } else {
                Result.success()
            }
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_PERIODIC_NAME = "n1_prefetch_periodic"
        private const val UNIQUE_IMMEDIATE_NAME = "n1_prefetch_now"

        fun schedulePeriodicAndImmediate(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workManager = WorkManager.getInstance(context)

            val immediateRequest = OneTimeWorkRequestBuilder<PrefetchWorker>()
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniqueWork(
                UNIQUE_IMMEDIATE_NAME,
                ExistingWorkPolicy.KEEP,
                immediateRequest
            )

            val periodicRequest = PeriodicWorkRequestBuilder<PrefetchWorker>(
                6,
                TimeUnit.HOURS
            )
                .setInitialDelay(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
        }
    }
}
