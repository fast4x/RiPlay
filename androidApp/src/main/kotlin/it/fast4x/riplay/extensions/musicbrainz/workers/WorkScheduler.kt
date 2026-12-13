package it.fast4x.riplay.extensions.musicbrainz.workers

import android.content.Context
import androidx.work.*
import it.fast4x.riplay.extensions.preferences.PreferenceKey
import it.fast4x.riplay.extensions.preferences.preferences
import it.fast4x.riplay.utils.appContext
import java.util.Calendar
import java.util.concurrent.TimeUnit
import androidx.core.content.edit
import it.fast4x.riplay.MainApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

object WorkScheduler {

    private const val INITIAL_SETUP_WORK_NAME = "initial_setup"
    private const val PROFILE_REBUILD_WORK_NAME = "profile_rebuild"
    private const val MB_ALBUMS_WORK_NAME = "mb_albums_fetch"
    private const val ARTIST_RELATIONS_WORK_NAME = "artist_relations_fetch"
    private const val SONG_ARTIST_BACKFILL_WORK_NAME = "song_artist_backfill"

    private const val NEW_RELEASES_FETCH = "new_releases_fetch"

    /**
     * Registra tutti i job periodici. Da chiamare in Application.onCreate.
     * Idempotente: chiamate successive non duplicano i job.
     */
    fun scheduleAll(context: Context) {
        val workManager = WorkManager.getInstance(context)

        // === Initial Setup (one-shot, solo prima installazione) ===
        scheduleInitialSetupIfNeeded(workManager)

        // === Profile Rebuild (giornaliero, notte) ===
        val profileWork = PeriodicWorkRequestBuilder<ProfileRebuildWorker>(
            1, TimeUnit.DAYS
        ).setBackoffCriteria(
            BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS
        ).setConstraints(
            Constraints.Builder()
                .setRequiresDeviceIdle(true)
                .setRequiresBatteryNotLow(true)
                .build()
        ).setInitialDelay(
            calculateDelayUntilNight(),
            TimeUnit.MILLISECONDS
        ).build()
        workManager.enqueueUniquePeriodicWork(
            PROFILE_REBUILD_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            profileWork
        )

        // === MB Albums Fetch (settimanale, WiFi + charging) ===
        val mbAlbumsWork = PeriodicWorkRequestBuilder<MBAlbumsFetcherWorker>(
            7, TimeUnit.DAYS
        ).setBackoffCriteria(
            BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS
        ).setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresCharging(true)
                .build()
        ).build()
        workManager.enqueueUniquePeriodicWork(
            MB_ALBUMS_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            mbAlbumsWork
        )

        // === Artist Relations Fetch (settimanale, WiFi + charging) ===
        val relationsWork = PeriodicWorkRequestBuilder<ArtistRelationFetcherWorker>(
            7, TimeUnit.DAYS
        ).setBackoffCriteria(
            BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS
        ).setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresCharging(true)
                .build()
        ).build()
        workManager.enqueueUniquePeriodicWork(
            ARTIST_RELATIONS_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            relationsWork
        )

        // === SongArtist Backfill (mensile, qualsiasi rete) ===
        val backfillWork = PeriodicWorkRequestBuilder<SongArtistBackfillWorker>(
            30, TimeUnit.DAYS
        ).setBackoffCriteria(
            BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS
        ).setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        ).build()
        workManager.enqueueUniquePeriodicWork(
            SONG_ARTIST_BACKFILL_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            backfillWork
        )

        // === New Releases Fetch (giornaliero, WiFi) ===
        val newReleasesWork = PeriodicWorkRequestBuilder<NewReleasesFetcherWorker>(
            1, TimeUnit.DAYS
        ).setBackoffCriteria(
            BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS
        ).setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build()
        ).setInitialDelay(
            calculateDelayUntilMorning(),  // alle 8 AM, quando l'utente si sveglia
            TimeUnit.MILLISECONDS
        ).build()
        workManager.enqueueUniquePeriodicWork(
            NEW_RELEASES_FETCH,
            ExistingPeriodicWorkPolicy.KEEP,
            newReleasesWork
        )


    }

    /**
     * Annulla tutti i job periodici della pipeline MusicBrainz/profilo.
     * WorkManager PERSISTE i job nel proprio database (sopravvivono a
     * riavvii e aggiornamenti dell'app), quindi quando la pipeline va
     * spenta (modalità TV oppure impostazione MusicBrainz disattivata)
     * i job vanno annullati esplicitamente.
     */
    fun cancelAll(context: Context, reason: String = "pipeline disattivata") {
        val workManager = try {
            WorkManager.getInstance(context)
        } catch (e: Exception) {
            Timber.e("WorkScheduler.cancelAll($reason): WorkManager non disponibile: $e")
            return
        }
        listOf(
            INITIAL_SETUP_WORK_NAME,
            PROFILE_REBUILD_WORK_NAME,
            MB_ALBUMS_WORK_NAME,
            ARTIST_RELATIONS_WORK_NAME,
            SONG_ARTIST_BACKFILL_WORK_NAME,
            NEW_RELEASES_FETCH,
            "force_profile_rebuild"
        ).forEach { name ->
            try {
                workManager.cancelUniqueWork(name)
                Timber.i("WorkScheduler: job '$name' annullato ($reason)")
            } catch (e: Exception) {
                Timber.e("WorkScheduler: annullamento '$name' fallito ($reason): $e")
            }
        }
    }

    /**
     * Modalità TV: la pipeline MusicBrainz/profilo resta disattivata.
     * Chiamato da MainApplication.onCreate al posto di scheduleAll.
     */
    fun cancelAllForTv(context: Context) = cancelAll(context, reason = "modalità TV")

    private fun calculateDelayUntilMorning(): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_MONTH, 1)
        }
        return target.timeInMillis - now.timeInMillis
    }
    /**
     * Lancia il setup iniziale solo se non è mai stato eseguito.
     * Usa SharedPreferences per tracciare lo stato.
     */
    private fun scheduleInitialSetupIfNeeded(workManager: WorkManager) {
        //val prefs = appContext().preferences
        val appSettingsManager = (appContext() as MainApplication).appSettingsManager

        //if (prefs.getBoolean(PreferenceKey.INITIAL_SETUP_WORKER_DONE.key, false)) {
        if (appSettingsManager.activeSettings.value.initialSetupWorkerDone) {
            return
        }

        val initialWork = OneTimeWorkRequestBuilder<InitialSetupWorker>()
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        workManager.enqueueUniqueWork(
            INITIAL_SETUP_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            initialWork
        )

        // FIX (Fase 1): il flag NON viene più segnato all'accodamento:
        // il Worker lo segna quando il setup è davvero completato
        // (InitialSetupWorker.onSuccess). Se il primo run viene interrotto,
        // il setup ora si ri-propone invece di restare "done" per sempre.
    }

    /**
     * Calcola i millisecondi fino alle 3 AM di notte.
     */
    private fun calculateDelayUntilNight(): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 3)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        return target.timeInMillis - now.timeInMillis
    }

    /**
     * Forza il rebuild del profilo (utile dopo pull-to-refresh o settings change).
     */
    fun forceProfileRebuild(context: Context) {
        val workManager = WorkManager.getInstance(context)
        val work = OneTimeWorkRequestBuilder<ProfileRebuildWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        workManager.enqueueUniqueWork(
            "force_profile_rebuild",
            ExistingWorkPolicy.REPLACE,
            work
        )
    }
}