package it.fast4x.riplay.enums

enum class MusicVaultState {
    NONE,
    QUEUED,
    RUNNING,
    DOWNLOADING, // Aggiunto manualmente ma solo per retrocompatibilità, è stato sotituito da RUNNING
    COMPLETED,
    FAILED,
    FILE_MISSING
}
