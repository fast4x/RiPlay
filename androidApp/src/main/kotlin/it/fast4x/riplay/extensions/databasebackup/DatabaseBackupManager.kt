package it.fast4x.riplay.extensions.databasebackup

import android.content.Context
import android.net.Uri
import android.database.Cursor
import android.database.Cursor.FIELD_TYPE_BLOB
import android.database.Cursor.FIELD_TYPE_FLOAT
import android.database.Cursor.FIELD_TYPE_INTEGER
import android.database.Cursor.FIELD_TYPE_NULL
import android.database.Cursor.FIELD_TYPE_STRING
import android.database.sqlite.SQLiteDatabase
import androidx.room.Transactor
import androidx.room.immediateTransaction
import androidx.room.execSQL
import androidx.room.useWriterConnection
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.DatabaseInitializer
import it.fast4x.riplay.data.getDatabaseInitializer
import it.fast4x.riplay.enums.RestoreMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Backup/restore del database riscritto con la driver API KMP di Room 2.8
 * (SQLiteConnection/SQLiteStatement/usePrepared) al posto di SupportSQLiteDatabase,
 * che non è più disponibile nel target KMP.
 */
class DatabaseBackupManager(
    private val context: Context,
    private val database: Database
) {

    /**
     * Copia il database verso [backupUri].
     *
     * @return dimensione in byte del backup scritto.
     */
    suspend fun backupDatabase(backupUri: Uri): Long = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "riplay-backup-${System.currentTimeMillis()}.db")
        temp.delete()
        deleteSidecars(temp)

        try {
            // 1. Snapshot CONSISTENTE del database vivo.
            //    Copiare direttamente il file .db dopo un checkpoint best-effort non è sicuro:
            //    se il checkpoint è occupato (lettori attivi) o un auto-checkpoint parte
            //    durante la copia, il file risultante può essere un mix di pagine di
            //    transazioni diverse -> "database disk image is malformed" al restore.
            //    VACUUM INTO crea invece uno snapshot atomico e autonomo (journal DELETE,
            //    nessuna dipendenza da -wal/-shm). La sintassi con path letterale funziona
            //    anche sulle versioni di SQLite Android più vecchie dove il bind ? non è
            //    accettato in VACUUM INTO.
            val createdWithVacuumInto = try {
                getDatabaseInitializer().useWriterConnection { conn ->
                    val literalPath = temp.absolutePath.replace("'", "''")
                    conn.execSQL("VACUUM INTO '$literalPath'")
                }
                true
            } catch (e: Exception) {
                Timber.w(e, "backupDatabase: VACUUM INTO fallito, provo la copia consistente")
                temp.delete()
                deleteSidecars(temp)
                false
            }

            if (!createdWithVacuumInto) {
                createConsistentFileCopy(temp)
            }

            // 2. Controlla che lo snapshot sia leggibile e integro prima di consegnarlo.
            verifySnapshot(temp)

            // 3. Copia verso la destinazione scelta dall'utente (SAF)
            context.contentResolver.openOutputStream(backupUri)?.use { out ->
                temp.inputStream().use { it.copyTo(out) }
            } ?: error("backupDatabase: Impossibile aprire la destinazione")

            temp.length()

        } finally {
            temp.delete()
            deleteSidecars(temp)
        }
    }

    /**
     * Fallback per dispositivi con SQLite < 3.27 (senza VACUUM INTO).
     *
     * Esegue un checkpoint WAL completo e verificato (busy == 0) e poi copia il file
     * principale tenendo aperta una transazione IMMEDIATE sul writer di Room: in questo
     * modo nessun altro writer può modificare/checkpointare il file durante la copia.
     */
    private suspend fun createConsistentFileCopy(destination: File) {
        val dbFile = context.getDatabasePath(DatabaseInitializer.DB_NAME)
        getDatabaseInitializer().useWriterConnection { conn ->
            var busy = -1L
            for (attempt in 0 until 10) {
                conn.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { stmt ->
                    busy = if (stmt.step()) stmt.getLong(0) else 0L
                }
                if (busy == 0L) break
                delay(100)
            }
            check(busy == 0L) {
                "Impossibile completare il checkpoint WAL (busy=$busy)"
            }

            conn.immediateTransaction {
                dbFile.inputStream().use { input ->
                    destination.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
        }
    }

    /**
     * Normalizza lo snapshot in modalità journal DELETE e verifica l'integrità.
     * Apre una copia temporanea in cache, quindi non tocca mai il database vivo.
     */
    private fun verifySnapshot(file: File) {
        check(file.isFile && file.length() > 0L) { "Snapshot del database vuoto" }
        var snapshotDb: SQLiteDatabase? = null
        try {
            val db = SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )
            snapshotDb = db
            // Un backup autonomo non deve dichiarare WAL: al restore verrebbe aperto
            // senza i suoi sidecar e su alcuni dispositivi questo dà errore.
            runCatching { db.execSQL("PRAGMA journal_mode=DELETE") }
            val ok = db.readStringOrNull("PRAGMA integrity_check") == "ok"
            if (!ok) throw IllegalStateException("Snapshot del database corrotto")
        } finally {
            snapshotDb?.close()
            deleteSidecars(file)
        }
    }

    private fun deleteSidecars(dbFile: File) {
        File(dbFile.absolutePath + "-wal").delete()
        File(dbFile.absolutePath + "-shm").delete()
        File(dbFile.absolutePath + "-journal").delete()
    }

    /*
    suspend fun backupDatabase(backupUri: Uri) = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "riplay-backup-${System.currentTimeMillis()}.db")
        temp.delete()   // VACUUM INTO fallisce se il file di destinazione esiste già: temp sempre fresca

        try {
            // 1. Checkpoint WAL best-effort (mai bloccante): libera il WAL prima della copia.
            //    Non serve per la correttezza: VACUUM INTO legge uno snapshot coerente
            //    che include anche il contenuto del WAL.
            runCatching {
                getDatabaseInitializer().useWriterConnection { conn ->
                    conn.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { it.step() }
                }
            }.onFailure {
                Timber.w("backupDatabase: wal_checkpoint saltato: ${it.message}")
            }

            // 2. VACUUM INTO su connessione DEDICATA (mai sulla writer di Room):
            val dbFile = context.getDatabasePath(DatabaseInitializer.DB_NAME)
            val source = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE
            )
            try {
                source.rawQuery("PRAGMA busy_timeout = 5000", null).use { it.moveToFirst() }
                source.execSQL("VACUUM INTO ?", arrayOf(temp.absolutePath))
            } finally {
                source.close()
            }

            // 3. Copia il file verso la destinazione scelta dall'utente (SAF)
            context.contentResolver.openOutputStream(backupUri)?.use { out ->
                temp.inputStream().use { it.copyTo(out) }
            } ?: error("Impossibile aprire la destinazione")

        } finally {
            temp.delete()
        }
    }

     */

    // classic restore
    suspend fun restoreDatabase(restoreUri: Uri) {
        withContext(Dispatchers.IO) {
            val temp = File(context.cacheDir, "riplay-restore-${System.currentTimeMillis()}.db")
            temp.delete()
            deleteSidecars(temp)
            try {
                // 1. Copia e VALIDA il backup in cache PRIMA di toccare il db corrente.
                context.applicationContext.contentResolver.openInputStream(restoreUri)
                    ?.use { inputStream ->
                        FileOutputStream(temp).use { outputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    } ?: error("Impossibile leggere il file di backup")
                verifySnapshot(temp)

                val dbFile = context.getDatabasePath(DatabaseInitializer.DB_NAME)
                // 2. Checkpoint e chiusura controllata del DB prima della sovrascrittura
                runCatching {
                    getDatabaseInitializer().useWriterConnection { conn ->
                        conn.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { it.step() }
                    }
                }.onFailure {
                    Timber.w("restoreDatabase: wal_checkpoint saltato: ${it.message}")
                }
                getDatabaseInitializer().close()

                // 3. Sostituisce il database e rimuove i sidecar del vecchio DB.
                //    Lasciare -wal/-shm del db precedente accanto al nuovo file fa
                //    riapplicare vecchie pagine e corrompe il db alla prima apertura.
                temp.copyTo(dbFile, overwrite = true)
                deleteSidecars(dbFile)
            } finally {
                temp.delete()
                deleteSidecars(temp)
            }
        }
    }

    suspend fun smartRestoreDatabase(restoreUri: Uri, mode: RestoreMode) {
        withContext(Dispatchers.IO) {
            // 1. Copia il backup in cache — il DB resta VIVO e operativo
            val internalBackupFile = File(context.cacheDir, "temp_restore_${System.currentTimeMillis()}.db")
            try {
                context.contentResolver.openInputStream(restoreUri)?.use { input ->
                    FileOutputStream(internalBackupFile).use { input.copyTo(it) }
                } ?: error("Impossibile leggere il file di backup: $restoreUri")
            } catch (e: Exception) {
                Timber.e("smartRestore: copia fallita: ${e.message}")
                internalBackupFile.delete()
                deleteSidecars(internalBackupFile)
                // Propaga l'errore invece di tornare in silenzio: altrimenti il chiamante
                // vede un restore "riuscito" e riavvia l'app senza aver ripristinato nulla.
                throw IllegalStateException("smartRestore: copia del backup non riuscita", e)
            }

            // 1b. Guardia anti file vuoto/troncato: un file da 0 byte supererebbe
            //     l'integrity check (SQLite lo tratta come DB valido senza tabelle)
            //     e il restore terminerebbe "con successo" senza importare nulla.
            if (internalBackupFile.length() == 0L) {
                internalBackupFile.delete()
                deleteSidecars(internalBackupFile)
                throw IllegalStateException("Il file di backup è vuoto o la copia non è completa")
            }

            var backupDb: SQLiteDatabase? = null
            try {
                // 2. Apre la copia temporanea del backup in lettura/scrittura: è un file
                //    nostro in cache e anche se il backup dichiara journal_mode=WAL
                //    SQLite può creare/gestire i sidecar senza i limiti della read-only.
                backupDb = SQLiteDatabase.openDatabase(
                    internalBackupFile.absolutePath,
                    null,
                    SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
                )
                val backup = checkNotNull(backupDb)

                // 3. Integrity check sulla connessione dedicata
                val ok = backup.readStringOrNull("PRAGMA integrity_check") == "ok"
                if (!ok) throw IllegalStateException("Backup corrotto")

                // 4. Elenco tabelle dal backup
                val tables = backup.readStringList(
                    "SELECT name FROM sqlite_master WHERE type='table' " +
                            "AND name NOT LIKE 'sqlite_%' " +
                            "AND name != 'room_master_table'"
                )

                // 5. Travaso in transazione: lettura righe dal backup
                getDatabaseInitializer().useWriterConnection { db ->
                    db.execSQL("PRAGMA foreign_keys = OFF")
                    try {
                        db.immediateTransaction {
                            for (table in tables) importTableData(db, backup, table, mode)
                        }
                    } finally {
                        db.execSQL("PRAGMA foreign_keys = ON")
                    }

                    // 6. Consolida subito il WAL nel file principale. L'app viene
                    //    riavviata con Runtime.exit(0) subito dopo il restore: senza
                    //    questo checkpoint il db ripristinato resta solo nel -wal e
                    //    l'arresto brusco può lasciarlo in uno stato non recuperabile
                    //    su alcuni dispositivi.
                    runCatching {
                        db.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { it.step() }
                    }.onFailure {
                        Timber.w("smartRestore: wal_checkpoint finale saltato: ${it.message}")
                    }
                }
                Timber.d("smartRestore: travaso completato")
            } catch (e: Exception) {
                Timber.e("smartRestore fallito (rollback automatico): ${e.message}")
                throw e
            } finally {
                backupDb?.close()
                internalBackupFile.delete()
                deleteSidecars(internalBackupFile)
            }

        }
    }

    private suspend fun importTableData(
        db: Transactor,
        backupDb: SQLiteDatabase,
        tableName: String,
        mode: RestoreMode
    ) {
        if (!tableName.matches(Regex("[A-Za-z0-9_]+"))) return    // whitelist

        val exists = db.usePrepared("SELECT name FROM sqlite_master WHERE type='table' AND name='$tableName'") {
            it.step()
        }
        if (!exists) return

        if (mode == RestoreMode.REPLACE) {
            try {
                db.usePrepared("DELETE FROM `$tableName`") { it.step() }
                runCatching { db.usePrepared("DELETE FROM sqlite_sequence WHERE name='$tableName'") { it.step() } }
                Timber.d("REPLACE: svuotata $tableName")
            } catch (e: Exception) {
                throw IllegalStateException("Impossibile svuotare $tableName", e)
            }
        }


        val currentColumns = getColumnNames(db, tableName)
        val backupColumns = getBackupColumnNames(backupDb, tableName)
        val commonColumns = currentColumns.intersect(backupColumns).toList()

        if (currentColumns.isEmpty() || backupColumns.isEmpty()) {
            Timber.w("Schema non leggibile per $tableName (main=${currentColumns.size}, backup=${backupColumns.size}), skip")
            return
        }

        if (commonColumns.isEmpty()) {
            Timber.d("Nessuna colonna in comune per $tableName, skip")
            return
        }

        val columnsStr = commonColumns.joinToString(",") { "`$it`" }
        val placeholders = commonColumns.joinToString(",") { "?" }
        val insertSql = "INSERT INTO `$tableName` ($columnsStr) VALUES ($placeholders)"

        var imported = 0
        backupDb.rawQuery("SELECT $columnsStr FROM `$tableName`", null).use { cursor ->
            db.usePrepared(insertSql) { stmt ->
                while (cursor.moveToNext()) {
                    for (i in commonColumns.indices) {
                        when (cursor.getType(i)) {
                            FIELD_TYPE_NULL -> stmt.bindNull(i + 1)
                            FIELD_TYPE_INTEGER -> stmt.bindLong(i + 1, cursor.getLong(i))
                            FIELD_TYPE_FLOAT -> stmt.bindDouble(i + 1, cursor.getDouble(i))
                            FIELD_TYPE_STRING -> stmt.bindText(i + 1, cursor.getString(i))
                            FIELD_TYPE_BLOB -> stmt.bindBlob(i + 1, cursor.getBlob(i))
                            else -> stmt.bindNull(i + 1)
                        }
                    }
                    stmt.step()
                    stmt.reset()
                    stmt.clearBindings()
                    imported++
                }
            }
        }
        Timber.d("Import OK [$tableName] -> $imported righe importate")
    }

    private suspend fun getColumnNames(db: Transactor, tableName: String): List<String> =
        runCatching {
            db.usePrepared("PRAGMA table_info(`$tableName`)") { stmt ->
                buildList {
                    while (stmt.step()) add(stmt.getText(1))
                }
            }
        }.getOrElse { emptyList() }

    private fun getBackupColumnNames(backupDb: SQLiteDatabase, tableName: String): List<String> =
        runCatching {
            backupDb.rawQuery("PRAGMA table_info(`$tableName`)", null).use { c ->
                buildList {
                    while (c.moveToNext()) add(c.getString(1))
                }
            }
        }.getOrElse { emptyList() }

    /** Prima riga, prima colonna (es. "ok" per PRAGMA integrity_check). */
    private fun SQLiteDatabase.readStringOrNull(sql: String): String? =
        rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getString(0) else null }

    /** Prima colonna di tutte le righe (es. elenco tabelle da sqlite_master). */
    private fun SQLiteDatabase.readStringList(sql: String): List<String> =
        rawQuery(sql, null).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }

}
