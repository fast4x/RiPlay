package it.fast4x.riplay.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import it.fast4x.riplay.data.models.YouTubeSyncOperation
import kotlinx.coroutines.flow.Flow

/**
 * Accesso alla coda persistente delle operazioni di sincronizzazione YT.
 * L'ordinamento è per [YouTubeSyncOperation.id] crescente: le operazioni
 * vengono consumate nello stesso ordine in cui sono state accodate.
 */
@Dao
interface YouTubeSyncOperationDao {

    @Query("SELECT * FROM youtube_sync_operation ORDER BY id ASC")
    suspend fun getAll(): List<YouTubeSyncOperation>

    @Query("SELECT * FROM youtube_sync_operation WHERE dedupeKey = :dedupeKey ORDER BY id ASC")
    suspend fun getByDedupeKey(dedupeKey: String): List<YouTubeSyncOperation>

    @Query("DELETE FROM youtube_sync_operation WHERE dedupeKey = :dedupeKey AND ownerKey IS :ownerKey")
    suspend fun deleteByOwnerAndDedupeKey(ownerKey: String?, dedupeKey: String)

    @Query("DELETE FROM youtube_sync_operation WHERE ownerKey IS :ownerKey")
    suspend fun clearForOwner(ownerKey: String?)

    @Query("DELETE FROM youtube_sync_operation WHERE targetId = :targetId")
    suspend fun deleteByTargetId(targetId: String)

    @Insert
    suspend fun insert(operation: YouTubeSyncOperation): Long

    @Delete
    suspend fun delete(operation: YouTubeSyncOperation)

    @Query("DELETE FROM youtube_sync_operation WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM youtube_sync_operation")
    suspend fun clear()

    @Query("UPDATE youtube_sync_operation SET attempts = attempts + 1, lastError = :error, updatedAt = :timestamp WHERE id = :id")
    suspend fun markFailed(id: Long, error: String?, timestamp: Long)

    @Query("SELECT COUNT(*) FROM youtube_sync_operation WHERE ownerKey IS :ownerKey")
    fun countForOwner(ownerKey: String?): Flow<Int>

    @Query("SELECT * FROM youtube_sync_operation WHERE ownerKey IS :ownerKey ORDER BY updatedAt DESC, id DESC LIMIT 1")
    fun observeLatestForOwner(ownerKey: String?): Flow<YouTubeSyncOperation?>
}
