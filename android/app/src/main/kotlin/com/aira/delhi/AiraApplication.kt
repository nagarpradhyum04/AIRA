package com.aira.delhi

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.aira.delhi.worker.AlertSyncWorker
import dagger.hilt.android.HiltAndroidApp
import org.osmdroid.config.Configuration as OsmConfig
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class AiraApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // OSMDroid requires a distinct user agent for OpenStreetMap tile requests
        OsmConfig.getInstance().userAgentValue = packageName
        schedulePeriodicAlertSync()
    }

    private fun schedulePeriodicAlertSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val work = PeriodicWorkRequestBuilder<AlertSyncWorker>(30, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "aira_periodic_alerts",
            ExistingPeriodicWorkPolicy.KEEP,
            work,
        )
    }
}
