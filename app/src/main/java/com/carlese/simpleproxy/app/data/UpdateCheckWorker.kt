package com.carlese.simpleproxy.app.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.carlese.simpleproxy.app.ui.stringsFor
import java.util.concurrent.TimeUnit

/**
 * Background update check: without this, the app only checked on cold start and
 * could go days without noticing a new release (the VPN service keeps the process alive).
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsRepository.getInstance(applicationContext).settings.value
        if (!settings.autoCheckUpdates) return Result.success()
        val strings = stringsFor(settings.language)
        return try {
            AppUpdateManager.checkAndNotifyIfAvailable(
                context = applicationContext,
                title = strings.updateAvailableTitle,
                channelName = strings.updateNotificationChannel
            )
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }
}

object UpdateCheckScheduler {
    private const val UNIQUE_WORK = "simple_proxy_update_check"

    fun sync(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
