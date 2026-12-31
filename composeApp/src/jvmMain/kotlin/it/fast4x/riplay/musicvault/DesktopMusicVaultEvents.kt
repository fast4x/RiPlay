package it.fast4x.riplay.musicvault

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object DesktopMusicVaultEvents {
    private val _events = MutableSharedFlow<DesktopMusicVaultEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<DesktopMusicVaultEvent> = _events.asSharedFlow()

    fun emit(event: DesktopMusicVaultEvent) {
        _events.tryEmit(event)
    }
}

sealed class DesktopMusicVaultEvent {
    data class Completed(
        val songId: String,
        val fileName: String,
        val thumbnailFileName: String
    ) : DesktopMusicVaultEvent()

    data class Removed(val songId: String) : DesktopMusicVaultEvent()

    data class Failed(val songId: String, val message: String) : DesktopMusicVaultEvent()
}
