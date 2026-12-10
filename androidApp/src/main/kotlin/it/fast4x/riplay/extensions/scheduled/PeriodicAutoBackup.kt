package it.fast4x.riplay.extensions.scheduled

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import it.fast4x.riplay.extensions.scheduled.workers.AutoBackupWorker
import it.fast4x.riplay.ui.screens.events.workNameAutoBackup
import it.fast4x.riplay.ui.screens.events.workNameAutoBackupNow
import java.util.concurrent.TimeUnit

private fun autoBackupConstraints() = Constraints.Builder()
    .setRequiredNetworkType(NetworkType.CONNECTED)
    .build()

/**
 * Pianifica il backup automatico (giornaliero o settimanale).
 *
 * L'orario di partenza viene calcolato da [initialDelayForPeriodicWork]: prima
 * il calcolo era errato e la pianificazione settimanale poteva cadere in un
 * giorno diverso dal lunedi'.
 */
fun periodicAutoBackup(context: Context, weeklyOrDaily: Boolean = false) {
    val workRequest = PeriodicWorkRequestBuilder<AutoBackupWorker>(
        if (!weeklyOrDaily) 24 else 7,
        if (!weeklyOrDaily) TimeUnit.HOURS else TimeUnit.DAYS
    )
        .setInitialDelay(
            initialDelayForPeriodicWork(
                weekly = weeklyOrDaily,
                hour = 9,
                // orari diversi per non far partire tutti i worker insieme
                minute = if (weeklyOrDaily) 10 else 20
            ),
            TimeUnit.MILLISECONDS
        )
        .setConstraints(autoBackupConstraints())
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        workNameAutoBackup,
        ExistingPeriodicWorkPolicy.REPLACE,
        workRequest
    )
}

/**
 * Esegue subito un backup una tantum, senza modificare la pianificazione
 * periodica. Usato dal pulsante "Backup now".
 *
 * Il vincolo di rete qui NON serve: la cartella scelta e' quasi sempre locale e
 * il backup deve partire subito. Se la cartella e' su un provider cloud offline
 * il worker fallira' mostrando una notifica.
 */
fun runAutoBackupNow(context: Context) {
    val workRequest = OneTimeWorkRequestBuilder<AutoBackupWorker>()
        .build()

    WorkManager.getInstance(context).enqueueUniqueWork(
        workNameAutoBackupNow,
        ExistingWorkPolicy.REPLACE,
        workRequest
    )
}
