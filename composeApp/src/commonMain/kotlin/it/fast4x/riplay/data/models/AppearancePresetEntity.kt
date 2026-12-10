package it.fast4x.riplay.data.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "appearance_presets")
data class AppearancePresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val author: String?,
    val imageUrl: String?,
    val localImageRes: Int?,
    val isBuiltIn: Boolean = false,
    val settingsJson: String,
    // --- Metadati P1 (migrazione 72 -> 73) ---
    val description: String? = null,
    val authorUrl: String? = null,
    @ColumnInfo(defaultValue = "1.0.0") val version: String = "1.0.0",
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0L,
    @ColumnInfo(defaultValue = "1") val installed: Boolean = true,
    val tags: String? = null,
    val checksum: String? = null,
    @ColumnInfo(defaultValue = "IMPORTED") val source: String = "IMPORTED"
)