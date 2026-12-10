package it.fast4x.riplay.extensions.scheduled.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.R
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.extensions.databasebackup.DatabaseBackupManager
import it.fast4x.riplay.utils.appContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Backup automatico del database nella cartella scelta dall'utente tramite SAF.
 *
 * Le impostazioni (AppSettings, AppearanceSettings e preset di aspetto) sono
 * oggi salvate DENTRO il database (`app_settings`, `appearance_presets`),
 * quindi il solo file `.db` contiene tutto: non serve piu' alcun file
 * separato di impostazioni.
 *
 * Ottimizzazioni rispetto alla versione precedente:
 *  - un solo timestamp per il nome del file di backup;
 *  - niente CSV di ~80 chiavi legacy lette da SharedPreferences (ormai
 *    disallineate rispetto ad AppSettings e non ripristinabili);
 *  - retention: mantiene solo gli ultimi [MAX_BACKUPS_TO_KEEP] backup
 *    (inclusi quelli creati dalle versioni precedenti) e rimuove gli output
 *    obsoleti (CSV di impostazioni) rimasti in cartella;
 *  - notifica solo a backup completato, senza suono/vibrazione (non e'
 *    un evento urgente) e con verifica del permesso notifiche;
 *  - in caso di cartella non piu' accessibile viene mostrata una notifica
 *    esplicativa invece di fallire in silenzio;
 *  - nessun retry infinito in caso di errore.
 */
class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    companion object {
        const val CHANNEL_ID = "autobackup"

        // 3 per non collidere con CheckUpdateWorker (id 2)
        const val NOTIFICATION_ID = 3

        private const val MAX_RETRIES = 2

        /** Numero di backup mantenuti nella cartella scelta dall'utente. */
        const val MAX_BACKUPS_TO_KEEP = 5

        private const val FILE_TIMESTAMP_PATTERN = "yyyyMMdd_HHmmss"
        private const val DB_FILE_PREFIX = "riplay_backup_"
        // Prefisso usato dalle versioni precedenti: riplay_<timestamp>.db
        private const val LEGACY_DB_FILE_PREFIX = "riplay_"
        // Output obsoleti delle versioni precedenti (CSV impostazioni).
        private const val LEGACY_APPEARANCE_FILE_PREFIX = "riplay_appearance_"

        private const val DB_FILE_SUFFIX = ".db"
        private const val DB_MIME_TYPE = "application/octet-stream"
    }

    override suspend fun doWork(): Result {
        val context = applicationContext

        return try {
            withContext(Dispatchers.IO) { performBackup(context) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            // Permesso SAF revocato dall'utente: inutile riprovare a oltranza,
            // ma va segnalato perche' i backup silenziosamente non avvengono.
            Timber.e(e, "AutoBackupWorker: permission to the backup folder was revoked")
            postNotification(
                context = context,
                title = context.getString(R.string.event_auto_backup),
                text = context.getString(R.string.event_backup_failed_permission)
            )
            Result.failure()
        } catch (e: Exception) {
            Timber.e(e, "AutoBackupWorker: error generic: ${e.message}")
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    private suspend fun performBackup(context: Context): Result {
        val app = appContext() as MainApplication
        val appSettings = app.appSettingsManager.waitForInitialization()

        val folderUri = appSettings.autoBackupFolder
        if (folderUri.isBlank()) {
            Timber.w("AutoBackupWorker: no backup folder configured")
            postNotification(
                context = context,
                title = context.getString(R.string.event_auto_backup),
                text = context.getString(R.string.event_backup_failed_no_folder)
            )
            return Result.failure()
        }

        val folder = DocumentFile.fromTreeUri(context, folderUri.toUri())
        // Non usiamo canWrite(): alcuni DocumentProvider non espongono i flag
        // del documento radice e restituirebbero false anche su cartelle
        // scrivibili. Eventuali problemi di scrittura emergono da createFile o
        // dalla copia, gestiti piu' sotto.
        if (folder == null || !folder.exists()) {
            Timber.e("AutoBackupWorker: folder not available or not writable")
            postNotification(
                context = context,
                title = context.getString(R.string.event_auto_backup),
                text = context.getString(R.string.event_backup_failed_folder_not_available)
            )
            return Result.failure()
        }

        val timestamp = SimpleDateFormat(FILE_TIMESTAMP_PATTERN, Locale.US).format(Date())

        val dbFile = folder.createFile(DB_MIME_TYPE, "$DB_FILE_PREFIX$timestamp$DB_FILE_SUFFIX")
        if (dbFile == null) {
            Timber.e("AutoBackupWorker: unable to create the database backup file")
            postNotification(
                context = context,
                title = context.getString(R.string.event_auto_backup),
                text = context.getString(R.string.event_backup_failed_create_file)
            )
            return Result.failure()
        }

        val backupManager = DatabaseBackupManager(context, Database)
        val sizeBytes = try {
            backupManager.backupDatabase(dbFile.uri)
        } catch (e: Exception) {
            // Non lasciare in cartella un file parziale/corrotto.
            runCatching { dbFile.delete() }
            throw e
        }
        Timber.d("AutoBackupWorker: database backup completed ($sizeBytes bytes)")

        val removed = runCatching { pruneOldBackups(folder) }
            .onFailure { Timber.w(it, "AutoBackupWorker: unable to prune old backups") }
            .getOrDefault(0)
        if (removed > 0) Timber.d("AutoBackupWorker: removed $removed obsolete backup files")

        postNotification(
            context = context,
            title = context.getString(R.string.event_auto_backup),
            text = context.getString(R.string.event_backup_completed_size, formatSize(sizeBytes))
        )

        return Result.success()
    }

    /**
     * Mantiene solo gli ultimi [MAX_BACKUPS_TO_KEEP] backup del database
     * (considerando anche i nomi usati dalle versioni precedenti) e rimuove i
     * file obsoleti che l'app non produce piu' (CSV delle impostazioni).
     * Restituisce quanti file ha rimosso.
     */
    private fun pruneOldBackups(folder: DocumentFile): Int {
        val documents = folder.listFiles()

        val databaseBackups = documents.mapNotNull { document ->
            val timestamp = backupTimestampOf(document.name) ?: return@mapNotNull null
            timestamp to document
        }

        val retained = databaseBackups
            .sortedByDescending { it.first }
            .take(MAX_BACKUPS_TO_KEEP)
            .mapTo(HashSet()) { it.first }

        var removed = 0

        for ((timestamp, document) in databaseBackups) {
            if (timestamp in retained) continue
            if (document.delete()) removed++
        }

        // Il CSV con le impostazioni non viene piu' creato (le impostazioni
        // sono dentro il database): eliminiamo quelli lasciati dalle vecchie
        // versioni.
        for (document in documents) {
            val name = document.name ?: continue
            if (name.startsWith(LEGACY_APPEARANCE_FILE_PREFIX) && document.delete()) {
                removed++
            }
        }

        return removed
    }

    /**
     * Estrae il timestamp (normalizzato senza underscore) dal nome di un
     * backup del database, supportando sia il formato attuale
     * `riplay_backup_yyyyMMdd_HHmmss.db` sia quello legacy
     * `riplay_yyyyMMddHHmmss.db`.
     */
    private fun backupTimestampOf(name: String?): String? {
        if (name == null || !name.endsWith(DB_FILE_SUFFIX)) return null

        val base = name.removeSuffix(DB_FILE_SUFFIX)
        val raw = when {
            base.startsWith(DB_FILE_PREFIX) -> base.removePrefix(DB_FILE_PREFIX)
            base.startsWith(LEGACY_DB_FILE_PREFIX) -> base.removePrefix(LEGACY_DB_FILE_PREFIX)
            else -> return null
        }.replace("_", "")

        return raw.takeIf { it.length == 14 && it.all(Char::isDigit) }
    }

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }


    private fun postNotification(context: Context, title: String, text: String) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            Timber.w("AutoBackupWorker: notifications disabled, skipping.")
            return
        }

        createChannel(context)

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.app_icon)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }.onFailure {
            Timber.e(it, "AutoBackupWorker: unable to post notification")
        }
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.event_auto_backup),
            // Un backup non e' un evento urgente: niente heads-up.
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(
                R.string.event_a_full_backup_of_the_database_and_settings_is_performed_even_if_the_app_is_closed
            )
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}

