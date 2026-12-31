package it.fast4x.riplay.musicvault

/**
 * Contratto del protocollo "MusicVault" v1 per il desktop.
 *
 * Stessi campi logici del contratto Android ([VaultPluginContract]), ma il
 * trasporto e' NDJSON su stdin/stdout del processo sidecar invece di
 * Intent/BroadcastReceiver/FileProvider.
 */
object DesktopMusicVaultContract {
    const val PROTOCOL_VERSION = 1
    const val MIN_PROTOCOL_VERSION = 1

    const val OP_ENQUEUE = "enqueue"
    const val OP_CANCEL = "cancel"

    const val EVENT_STARTED = "started"
    const val EVENT_PROGRESS = "progress"
    const val EVENT_COMPLETED = "completed"
    const val EVENT_FAILED = "failed"

    const val KEY_OP = "op"
    const val KEY_EVENT = "event"
    const val KEY_PROTOCOL_VERSION = "protocol_version"
    const val KEY_REQUEST_ID = "request_id"
    const val KEY_SONG_ID = "song_id"
    const val KEY_URL = "url"
    const val KEY_TITLE = "title"
    const val KEY_ARTIST = "artist"
    const val KEY_OUTPUT_DIR = "output_dir"
    const val KEY_TARGET_DIR = "target_dir"
    const val KEY_DELIVERY = "delivery"
    const val KEY_CALLBACK_PACKAGE = "callback_package"

    const val DELIVERY_HANDOFF = "handoff"
    const val CALLBACK_PACKAGE = "riplay-desktop"

    const val KEY_PROGRESS = "progress"
    const val KEY_RESULT_TITLE = "result_title"
    const val KEY_RESULT_ARTIST = "result_artist"
    const val KEY_DURATION_SECONDS = "duration_seconds"
    const val KEY_FILE_PATH = "file_path"
    const val KEY_FILE_NAME = "file_name"
    const val KEY_THUMBNAIL_PATH = "thumbnail_path"
    const val KEY_THUMBNAIL_FILE_NAME = "thumbnail_file_name"
    const val KEY_ERROR_MESSAGE = "error_message"
}
