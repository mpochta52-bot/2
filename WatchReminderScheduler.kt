package com.example.twelvewatchtracker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class WatchCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        val watchName = inputData.getString(KEY_WATCH_NAME) ?: "часов"
        showNotification(applicationContext, watchName)
        return Result.success()
    }

    private fun showNotification(context: Context, watchName: String) {
        val channelId = "watch_check_channel"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Напоминания о проверке хода",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Время проверить ход часов")
            .setContentText("Сделайте замер на 3, 6, 9 или 12 часов для «$watchName».")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(watchName.hashCode(), notification)
        } catch (_: SecurityException) {
        }
    }

    companion object {
        const val KEY_WATCH_NAME = "watch_name"
    }
}

object WatchReminderScheduler {
    private fun workNameForWatch(watchId: String) = "watch_check_reminder_$watchId"

    fun scheduleReminder(
        context: Context,
        watchId: String,
        watchName: String,
        intervalValue: Int,
        unit: String
    ) {
        val safeValue = intervalValue.coerceAtLeast(1)
        val intervalHours = if (unit == "DAYS") safeValue * 24 else safeValue

        val data = Data.Builder()
            .putString(WatchCheckWorker.KEY_WATCH_NAME, watchName)
            .build()

        val request = PeriodicWorkRequestBuilder<WatchCheckWorker>(
            intervalHours.toLong(),
            TimeUnit.HOURS
        )
            .setInputData(data)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            workNameForWatch(watchId),
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancelReminder(context: Context, watchId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workNameForWatch(watchId))
    }
}
