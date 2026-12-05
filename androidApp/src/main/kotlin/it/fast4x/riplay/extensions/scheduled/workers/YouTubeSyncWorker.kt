package it.fast4x.riplay.extensions.scheduled.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import it.fast4x.riplay.utils.YouTubeSyncQueue
import timber.log.Timber

/**
 * Worker che dà una possibilità in background alla coda di sincronizzazione
 * YouTube Music di svuotarsi (ad esempio se la connessione torna mentre l'app
 * non è in primo piano). Non fa nulla se l'utente non è loggato o la
 * sincronizzazione è disattivata: la decisione è presa da
 * [YouTubeSyncQueue.process].
 */
class YouTubeSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            Timber.d("YouTubeSyncWorker: start")
            YouTubeSyncQueue.process()
            Result.success()
        } catch (e: Exception) {
            Timber.e(e, "YouTubeSyncWorker: error")
            Result.retry()
        }
    }
}
