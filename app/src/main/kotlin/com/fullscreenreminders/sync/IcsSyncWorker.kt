package com.fullscreenreminders.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fullscreenreminders.AppContainer
import com.fullscreenreminders.domain.SyncSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

class IcsSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        syncAllFeedsAndCalendars(applicationContext)
        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "fsr_ics_periodic_sync"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<IcsSyncWorker>(2, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req,
            )
        }

        suspend fun syncAllFeedsAndCalendars(context: Context): SyncSummary = withContext(Dispatchers.IO) {
            val repo = AppContainer.repository(context)
            var created = 0
            var updated = 0
            var removed = 0

            for (feed in repo.listIcsFeeds()) {
                if (!feed.enabled) continue
                val body = fetchUrlText(feed.url) ?: continue
                val sum = repo.importIcsContent(feed.id, body)
                created += sum.createdCount
                updated += sum.updatedCount
                removed += sum.removedCount
            }

            val discovered = DeviceCalendarReader.discoverCalendars(context)
            if (discovered.isNotEmpty()) {
                repo.mergeDiscoveredDeviceCalendars(discovered)
                val configs = repo.listDeviceCalendars()
                val events = DeviceCalendarReader.readUpcomingEvents(context, configs)
                val devSum = repo.syncDeviceCalendarEvents(events)
                created += devSum.createdCount
                updated += devSum.updatedCount
                removed += devSum.removedCount
            }

            AppContainer.alarmScheduler(context).syncAlarms(repo.listReminders())
            SyncSummary(created, updated, removed)
        }

        suspend fun syncSingleFeed(context: Context, feedId: String): kotlin.Result<SyncSummary> =
            withContext(Dispatchers.IO) {
                val repo = AppContainer.repository(context)
                val feed = repo.listIcsFeeds().firstOrNull { it.id == feedId }
                    ?: return@withContext kotlin.Result.failure(IllegalArgumentException("Feed not found"))
                val text = fetchUrlText(feed.url)
                    ?: return@withContext kotlin.Result.failure(IllegalStateException("Could not download .ics feed"))
                val sum = repo.importIcsContent(feed.id, text)
                AppContainer.alarmScheduler(context).syncAlarms(repo.listReminders())
                kotlin.Result.success(sum)
            }

        private fun fetchUrlText(rawUrl: String): String? = runCatching {
            val normalized = rawUrl.trim().let {
                if (it.startsWith("webcal://", ignoreCase = true)) {
                    "https://" + it.substring("webcal://".length)
                } else {
                    it
                }
            }
            val conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "FullScreenReminders/1.0")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        }.getOrNull()
    }
}
