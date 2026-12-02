package com.aira.delhi.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aira.delhi.R
import com.aira.delhi.data.local.TokenManager
import com.aira.delhi.data.repository.AiraRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class AlertSyncWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val repository: AiraRepository,
    private val tokenManager: TokenManager,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val alertsResult = repository.getAlerts(activeOnly = true)
            val threshold = if (tokenManager.isLoggedIn()) {
                runCatching { repository.getAlertSettings().effectiveThreshold }.getOrDefault(200)
            } else {
                200
            }
            val topAlert = alertsResult.data.firstOrNull { (it.aqiValue ?: 0) >= threshold }
            if (topAlert != null) {
                showLocalNotification(topAlert.title, "${topAlert.message}\n${topAlert.precautionText}")
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun showLocalNotification(title: String, message: String) {
        val channelId = "aira_alerts_channel"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            channelId,
            "AIRA Pollution Alerts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Severe AQI and ML forecast early-warning alerts for Delhi-NCR"
        }
        manager.createNotificationChannel(channel)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(1001, notification)
    }
}

@HiltWorker
class ReportSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: AiraRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            repository.syncPendingReports()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
