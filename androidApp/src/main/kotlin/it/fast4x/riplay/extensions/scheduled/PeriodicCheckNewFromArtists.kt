package it.fast4x.riplay.extensions.scheduled

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import it.fast4x.riplay.extensions.scheduled.workers.NewFromArtistsWorker
import it.fast4x.riplay.ui.screens.events.workNameNewRelease
import it.fast4x.riplay.ui.screens.events.workNameNewReleaseNow
import java.util.concurrent.TimeUnit

private fun newReleasesConstraints() = Constraints.Builder()
    .setRequiredNetworkType(NetworkType.CONNECTED)
    .build()

fun periodicCheckNewFromArtists(context: Context, weeklyOrDaily: Boolean = false) {
    val workRequest = PeriodicWorkRequestBuilder<NewFromArtistsWorker>(
        if (!weeklyOrDaily) 24 else 7,
        if (!weeklyOrDaily) TimeUnit.HOURS else TimeUnit.DAYS
    )
        .setInitialDelay(
            initialDelayForPeriodicWork(
                weekly = weeklyOrDaily,
                hour = 9,
                minute = 0
            ),
            TimeUnit.MILLISECONDS
        )
        .setConstraints(newReleasesConstraints())
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        workNameNewRelease,
        ExistingPeriodicWorkPolicy.REPLACE,
        workRequest
    )
}

/**
 * Esegue subito un controllo delle nuove uscite, senza attendere la
 * pianificazione periodica (pulsante "Check now").
 */
fun runNewReleasesCheckNow(context: Context) {
    val workRequest = OneTimeWorkRequestBuilder<NewFromArtistsWorker>()
        .setConstraints(newReleasesConstraints())
        .build()

    WorkManager.getInstance(context).enqueueUniqueWork(
        workNameNewReleaseNow,
        ExistingWorkPolicy.REPLACE,
        workRequest
    )
}
