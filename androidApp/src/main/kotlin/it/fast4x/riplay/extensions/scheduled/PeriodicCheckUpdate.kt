package it.fast4x.riplay.extensions.scheduled

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import it.fast4x.riplay.extensions.scheduled.workers.CheckUpdateWorker
import it.fast4x.riplay.ui.screens.events.workNameCheckUpdate
import java.util.concurrent.TimeUnit

fun periodicCheckUpdate(context: Context, weeklyOrDaily: Boolean = false) {
    val workRequest = PeriodicWorkRequestBuilder<CheckUpdateWorker>(
        if (!weeklyOrDaily) 24 else 7,
        if (!weeklyOrDaily) TimeUnit.HOURS else TimeUnit.DAYS
    )
        .setInitialDelay(
            initialDelayForPeriodicWork(
                weekly = weeklyOrDaily,
                hour = 9,
                minute = 10
            ),
            TimeUnit.MILLISECONDS
        )
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        )
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        workNameCheckUpdate,
        ExistingPeriodicWorkPolicy.REPLACE,
        workRequest
    )
}
